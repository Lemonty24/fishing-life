package com.lemonty.fishinglife.client;

import com.lemonty.fishinglife.FishingLife;
import com.lemonty.fishinglife.entity.ModEntities;
import com.lemonty.fishinglife.fishing.FishingCatchPayload;
import com.lemonty.fishinglife.fishing.FishingJournalPayload;
import com.lemonty.fishinglife.fishing.FishingReelPayload;
import com.lemonty.fishinglife.fishing.FishingSyncPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.renderer.entity.EntityRenderers;

public class FishingLifeClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		FishingKeys.register();
		EntityRenderers.register(ModEntities.FISHERMAN, FishermanRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(FishingSyncPayload.TYPE,
			(payload, context) -> context.client().execute(() ->
				ClientFishing.setSession(payload.progress(), payload.tension(), payload.timing(),
						payload.timingZoneMin(), payload.timingZoneMax(), payload.active(),
						payload.state(), payload.stamina01(), payload.distance01(),
						payload.drag01(), payload.timer01(), payload.bobberState(),
						payload.fishState(), payload.speciesIdx(), payload.fishTier(),
						payload.fishWeightKg(), payload.fishLengthCm())));
		ClientPlayNetworking.registerGlobalReceiver(FishingCatchPayload.TYPE,
			(payload, context) -> context.client().execute(() ->
				ClientFishing.setCatchCard(payload)));
		ClientPlayNetworking.registerGlobalReceiver(FishingJournalPayload.TYPE,
			(payload, context) -> context.client().execute(() ->
				context.client().setScreenAndShow(new FishJournalScreen(payload))));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			FishingKeys.tick(client);
			ClientFishing.tickCameraBlend();
			ClientFishing.tickFishingAnimation();
			// Reel: klik kanan vanilla ATAU keybind reel alternatif (opsional).
			boolean reeling = client.options != null && client.options.keyUse.isDown()
					|| FishingKeys.reelAltDown();
			ClientFishing.setReelingNow(ClientFishing.active() && reeling);
			if (ClientFishing.active() && client.player != null
					&& ClientPlayNetworking.canSend(FishingReelPayload.TYPE)) {
				ClientPlayNetworking.send(new FishingReelPayload(reeling, ClientFishing.drag(), ClientFishing.consumeLandingPress()));
			}
		});
		HudElementRegistry.attachElementBefore(VanillaHudElements.FOOD_BAR,
				FishingLife.id("fishing_bar"), new FishingMinigameBarElement());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientFishing.reset());
	}
}
