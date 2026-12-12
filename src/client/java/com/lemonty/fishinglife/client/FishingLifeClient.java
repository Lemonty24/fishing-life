package com.lemonty.fishinglife.client;

import com.lemonty.fishinglife.FishingLife;
import com.lemonty.fishinglife.entity.ModEntities;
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
		EntityRenderers.register(ModEntities.FISHERMAN, FishermanRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(FishingSyncPayload.TYPE,
			(payload, context) -> context.client().execute(() ->
				ClientFishing.set(payload.progress(), payload.tension(), payload.timing(),
						payload.timingZoneMin(), payload.timingZoneMax(), payload.active())));
		ClientPlayNetworking.registerGlobalReceiver(FishingJournalPayload.TYPE,
			(payload, context) -> context.client().execute(() ->
				context.client().setScreenAndShow(new FishJournalScreen(payload))));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			ClientFishing.tickCameraBlend();
			ClientFishing.tickFishingAnimation();
			if (ClientFishing.active() && client.player != null
					&& ClientPlayNetworking.canSend(FishingReelPayload.TYPE)) {
				ClientPlayNetworking.send(new FishingReelPayload(
					client.options != null && client.options.keyUse.isDown()));
			}
		});
		HudElementRegistry.attachElementBefore(VanillaHudElements.FOOD_BAR,
				FishingLife.id("fishing_bar"), new FishingMinigameBarElement());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientFishing.reset());
	}
}
