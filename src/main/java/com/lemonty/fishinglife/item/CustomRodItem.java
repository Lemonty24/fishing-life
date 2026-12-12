package com.lemonty.fishinglife.item;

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

	public CustomRodItem(Properties properties) {
		this(properties, 2, 40);
	}

	public CustomRodItem(Properties properties, int luckBonus, int lureReduction) {
		super(properties);
		this.luckBonus = luckBonus;
		this.lureReduction = lureReduction;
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
				FishingHook hook = new FishingHook(player, level, luck + baitLuck,
						Math.max(20, lureTicks - this.lureReduction - baitLure));
				Projectile.spawnProjectile(hook, serverLevel, stack);
			}
		}
		player.awardStat(Stats.ITEM_USED.get(this));
		stack.causeUseVibration(player, GameEvent.ITEM_INTERACT_START);
		return InteractionResult.SUCCESS;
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
