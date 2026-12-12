package com.lemonty.fishinglife.client;

import com.lemonty.fishinglife.FishingLife;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.resources.Identifier;

// Renderer Fisherman: model villager vanilla, tekstur fisherman.png
// (jas hujan nelayan kuning orisinal Fishing Life).
public class FishermanRenderer extends VillagerRenderer {
	private static final Identifier TEXTURE = FishingLife.id("textures/entity/fisherman.png");

	public FishermanRenderer(final EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(final VillagerRenderState state) {
		return TEXTURE;
	}
}
