package com.lemonty.fishinglife.item;

import com.lemonty.fishinglife.fishing.FishingMechanicsConfig;
import com.lemonty.fishinglife.fishing.FishingMinigameManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

// Joran kustom Fishing Life (4 tier):
// FishingRodItem vanilla dengan bonus permanen — luck kail dan waktu tunggu
// gigitan lebih singkat, diatur per-tier lewat konstruktor. Modelnya item JSON
// 3D biasa (parent handheld_rod), jadi rendering senar vanilla tetap benar;
// minigame memancing dikelola FishingMinigameManager di sisi server (semua joran).
public class CustomRodItem extends FishingRodItem {

	private final int luckBonus;
	private final int lureReduction;
	// Level joran: menentukan tier ikan tertinggi yang boleh muncul
	// (FishConfig.SpeciesDef.rodLevel <= level ini). Joran vanilla = 1.
	private final int rodLevel;

	public CustomRodItem(Properties properties) {
		this(properties, 2, 40, 14);
	}

	public CustomRodItem(Properties properties, int luckBonus, int lureReduction) {
		this(properties, luckBonus, lureReduction, 14);
	}

	public CustomRodItem(Properties properties, int luckBonus, int lureReduction, int rodLevel) {
		super(properties);
		this.luckBonus = luckBonus;
		this.lureReduction = lureReduction;
		this.rodLevel = Math.max(1, rodLevel);
	}

	public int rodLevel() {
		return this.rodLevel;
	}

	// Level joran dari stack apa pun: kustom memakai levelnya sendiri,
	// joran vanilla (FishingRodItem lain) = 1, bukan joran = 1.
	public static int rodLevelOf(net.minecraft.world.item.ItemStack stack) {
		if (stack != null && !stack.isEmpty() && stack.getItem() instanceof CustomRodItem rod) {
			return rod.rodLevel;
		}
		return 1;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.fishing != null) {
			if (!level.isClientSide()) {
				int damage = player.fishing.retrieve(stack);
				stack.hurtAndBreak(damage, player, hand.asEquipmentSlot());
			}
		} else {
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.FISHING_BOBBER_THROW, SoundSource.NEUTRAL, 0.5f,
					0.4f + level.getRandom().nextFloat() * 0.4f);
			if (level instanceof ServerLevel serverLevel) {
				castHook(serverLevel, player, hand, stack, -1.0f, 0.5f);
			}
		}
		player.awardStat(Stats.ITEM_USED.get(this));
		stack.causeUseVibration(player, GameEvent.ITEM_INTERACT_START);
		return InteractionResult.SUCCESS;
	}

	// Lemparan kuat opsional (keybind charged-cast di client): power 0–1
	// menaikkan kecepatan awal kail supaya bisa dilempar lebih jauh. Jalur
	// klik kanan vanilla di use() tetap utuh sebagai fallback — chargedCast
	// hanya jalan bila kail belum ada dan pemain memegang joran kustom.
	public static boolean chargedCast(ServerPlayer player, float power) {
		return chargedCast(player, power, 0.5f);
	}

	public static boolean chargedCast(ServerPlayer player, float power, float accuracy) {
		if (!player.isAlive() || player.fishing != null || player.isSpectator()) {
			return false;
		}
		float clamped = Math.max(0.0f, Math.min(1.0f, power));
		for (InteractionHand hand : new InteractionHand[]{InteractionHand.MAIN_HAND, InteractionHand.OFF_HAND}) {
			ItemStack stack = player.getItemInHand(hand);
			if (stack.getItem() instanceof CustomRodItem rod) {
				player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.FISHING_BOBBER_THROW, SoundSource.NEUTRAL, 0.5f,
						0.55f + clamped * 0.5f);
				// Ayunkan lengan di server juga agar pemain lain melihat lemparan
				// dan attackAnim ikut bergerak (origin senar vanilla FP/TP).
				player.swing(hand);
				rod.castHook((ServerLevel) player.level(), player, hand, stack, clamped, accuracy);
				player.awardStat(Stats.ITEM_USED.get(rod));
				return true;
			}
		}
		return false;
	}

	// Satu jalur pembuatan kail untuk klik kanan vanilla (power < 0 = kecepatan
	// bawaan kail) maupun charged-cast (power 0–1 mengganti kecepatan tembak).
	private void castHook(ServerLevel serverLevel, Player player, InteractionHand hand,
			ItemStack stack, float power, float accuracy) {
		int lureTicks = (int) (EnchantmentHelper.getFishingTimeReduction(serverLevel, stack, player) * 20.0f);
		int luck = EnchantmentHelper.getFishingLuckBonus(serverLevel, stack, player) + this.luckBonus;
		// Umpan di tangan satunya dipakai otomatis: gigitan lebih cepat,
		// luck lebih tinggi, dan sesi minigame lebih mudah (manager).
		int baitTier = consumeBait(player, hand);
		int baitLure = switch (baitTier) {
			case 1 -> 100;
			case 2 -> 180;
			case 3 -> 260;
			default -> 0;
		};
		int baitLuck = switch (baitTier) {
			case 1 -> 1;
			case 2 -> 2;
			case 3 -> 3;
			default -> 0;
		};
		if (baitTier > 0) {
			FishingMinigameManager.offerBait(player.getUUID(), baitTier);
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.sendOverlayMessage(Component.translatable(
						"message.fishing_life.bait_used").withStyle(ChatFormatting.AQUA));
			}
		}
		FishingHook hook = new FishingHook(player, player.level(), luck + baitLuck,
				Math.max(20, lureTicks - this.lureReduction - baitLure));
		if (power >= 0.0f) {
			// Gear joran (config): jarak maskimum menskalakan kecepatan tembak,
			// posisi kursor akurasi (0.5 tengah) menyimpang jadi error yaw/pitch.
			FishingMechanicsConfig.RodGear gear = FishingMechanicsConfig.gearForLevel(this.rodLevel);
			float accErr = (Math.max(0.0f, Math.min(1.0f, accuracy)) - 0.5f) * 2.0f;
			float yawErr = accErr * (float) gear.castAccuracy() * 90.0f;
			float speedScale = (float) Math.max(0.6D, Math.min(1.6D, gear.maxCastDistance() / 16.0D));
			hook.shootFromRotation(player, player.getXRot() - yawErr * 0.15f, player.getYRot() + yawErr, 0.0f,
					(0.35f + power * 0.45f) * speedScale, 1.0f);
		}
		Projectile.spawnProjectile(hook, serverLevel, stack);
	}

	// Cari umpan: tangan lawan joran dulu, lalu tangan joran. Positif =
	// tier umpan terpakai (1 cacing, 2 udang, 3 emas); 0 = tanpa umpan.
	// Creative tidak mengurangi stok tetapi tetap mendapat efeknya.
	private static int consumeBait(final Player player, final InteractionHand rodHand) {
		InteractionHand[] order = rodHand == InteractionHand.MAIN_HAND
				? new InteractionHand[]{InteractionHand.OFF_HAND, InteractionHand.MAIN_HAND}
				: new InteractionHand[]{InteractionHand.MAIN_HAND, InteractionHand.OFF_HAND};
		for (InteractionHand candidate : order) {
			ItemStack baitStack = player.getItemInHand(candidate);
			int tier = baitTierOf(baitStack);
			if (tier > 0) {
				if (!player.getAbilities().instabuild) {
					baitStack.shrink(1);
				}
				return tier;
			}
		}
		return 0;
	}

	private static int baitTierOf(final ItemStack stack) {
		if (stack.is(ModItems.WORM_BAIT)) {
			return 1;
		}
		if (stack.is(ModItems.SHRIMP_BAIT)) {
			return 2;
		}
		if (stack.is(ModItems.GOLDEN_BAIT)) {
			return 3;
		}
		return 0;
	}
}
