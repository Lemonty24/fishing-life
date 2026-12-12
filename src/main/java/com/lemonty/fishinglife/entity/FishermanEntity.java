package com.lemonty.fishinglife.entity;

import com.lemonty.fishinglife.fishing.FishermanQuest;
import com.lemonty.fishinglife.fishing.FishermanShop;
import com.lemonty.fishinglife.fishing.FishingTournamentManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

// Fisherman: villager pedagang ikan siang hari di dekat village/air.
// Profesi NITWIT wajib (NONE membuat
// GUI trade langsung tertutup), offers dibangun sekali dari FishermanShop.
public class FishermanEntity extends Villager {
	private boolean tradesBuilt;

	public FishermanEntity(final EntityType<? extends Villager> type, final Level level) {
		super(type, level);
		this.setVillagerData(this.getVillagerData().withProfession(
				BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(VillagerProfession.NITWIT)));
	}

	private void fixProfessionIfNone() {
		if (this.getVillagerData().profession().is(VillagerProfession.NONE)) {
			this.setVillagerData(this.getVillagerData().withProfession(
					BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(VillagerProfession.NITWIT)));
		}
	}

	@Override
	protected void updateTrades(final ServerLevel level) {
		if (!this.tradesBuilt) {
			this.refreshTrades();
		}
	}

	public void refreshTrades() {
		this.offers = FishermanShop.buildOffers();
		this.tradesBuilt = true;
	}

	@Override
	public MerchantOffers getOffers() {
		if (!this.tradesBuilt && (this.offers == null || this.offers.isEmpty())) {
			if (this.level() instanceof ServerLevel serverLevel) {
				this.updateTrades(serverLevel);
			} else if (this.offers == null) {
				this.offers = new MerchantOffers();
			}
		}
		return this.offers;
	}

	// Sneak + klik kanan = dialog quest (minta/cek/setor); klik biasa = trade.
	@Override
	public InteractionResult mobInteract(final Player player, final InteractionHand hand) {
		if (player.isShiftKeyDown()) {
			if (player instanceof ServerPlayer serverPlayer) {
				// Sneak + pegang joran = mulai/cek turnamen (v0.4);
				// sneak tanpa joran = quest tangkap ikan seperti sebelumnya.
				if (player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.FishingRodItem) {
					FishingTournamentManager.interact(serverPlayer);
				} else {
					FishermanQuest.interact(serverPlayer);
				}
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	@Override
	public void tick() {
		if (this.level() instanceof ServerLevel) {
			this.fixProfessionIfNone();
		}
		super.tick();
		if (!(this.level() instanceof ServerLevel serverLevel) || !this.isAlive()) {
			return;
		}
		if (!this.tradesBuilt && this.offers != null && !this.offers.isEmpty()) {
			this.tradesBuilt = true;
		}
		if (!this.tradesBuilt && (this.offers == null || this.offers.isEmpty())) {
			this.updateTrades(serverLevel);
		}
	}
}
