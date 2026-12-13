package dev.meow.alchemy.client.cauldron;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.meow.alchemy.cauldron.GreatKettle;
import dev.meow.alchemy.cauldron.GreatKettleBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/**
 * "Info I-B": the ingredient being brewed floats in the middle of the great kettle's surface, turning slowly and
 * shrinking as the brew goes on. Drawn by the north-west quarter, which keeps the kettle's contents. The ingredients
 * of a meal gathered on the water (P2-C, Farmer's Delight) drift round in a ring until the meal starts cooking.
 */
public final class GreatKettleRenderer implements BlockEntityRenderer<GreatKettleBlockEntity, GreatKettleRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        final ItemStackRenderState[] ring = new ItemStackRenderState[RING];
        int ringSize;
        float surface, angle, scale;

        State() {
            for (int i = 0; i < RING; i++) ring[i] = new ItemStackRenderState();
        }
    }

    private static final int RING = 6;
    private final ItemModelResolver items;

    public GreatKettleRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(GreatKettleBlockEntity kettle, State state, float partialTick, Vec3 camera,
                                   ModelFeatureRenderer.CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(kettle, state, partialTick, camera, breaking);
        state.item.clear();
        state.ringSize = 0;
        if (kettle.doses() == 0 || kettle.getLevel() == null) return;
        float time = kettle.getLevel().getGameTime() + partialTick;
        state.surface = (2 * GreatKettle.fillLevel(kettle.doses()) - 4) / 16F + 0.02F + (float) Math.sin(time / 12F) * 0.008F;
        state.angle = time * 1.5F % 360F;
        if (!kettle.brewing()) {
            var gathered = kettle.gathered();
            state.ringSize = Math.min(RING, gathered.size());
            for (int i = 0; i < state.ringSize; i++)
                items.updateForTopItem(state.ring[i], gathered.get(i), ItemDisplayContext.FIXED, kettle.getLevel(), null, (int) kettle.getBlockPos().asLong() + i);
            return;
        }
        items.updateForTopItem(state.item, kettle.ingredient(), ItemDisplayContext.FIXED, kettle.getLevel(), null, (int) kettle.getBlockPos().asLong());
        state.scale = 0.55F * (1 - 0.65F * kettle.progress());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < state.ringSize; i++) {
            if (state.ring[i].isEmpty()) continue;
            pose.pushPose();
            pose.translate(1F, state.surface, 1F);
            pose.rotateDegrees(Axis.YP, state.angle * 0.3F + i * 360F / state.ringSize);
            pose.translate(state.ringSize == 1 ? 0F : 0.45F, 0F, 0F);
            pose.rotateDegrees(Axis.XP, 90F);
            pose.scale(0.4F, 0.4F, 0.4F);
            state.ring[i].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if (state.item.isEmpty()) return;
        pose.pushPose();
        pose.translate(1F, state.surface, 1F);
        pose.rotateDegrees(Axis.YP, state.angle);
        pose.rotateDegrees(Axis.XP, 90F);
        pose.scale(state.scale, state.scale, state.scale);
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** The ingredient sits in the middle of the 2×2, outside the north-west block that draws it. */
    @Override
    public boolean shouldRenderOffScreen() { return true; }
}
