package com.lemonty.fishinglife.item;

import net.minecraft.server.level.ServerLevel;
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
				FishingHook hook = new FishingHook(player, level, luck, Math.max(20, lureTicks - this.lureReduction));
				Projectile.spawnProjectile(hook, serverLevel, stack);
			}
		}
		player.awardStat(Stats.ITEM_USED.get(this));
		stack.causeUseVibration(player, GameEvent.ITEM_INTERACT_START);
		return InteractionResult.SUCCESS;
	}
}
