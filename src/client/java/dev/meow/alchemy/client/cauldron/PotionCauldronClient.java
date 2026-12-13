package dev.meow.alchemy.client.cauldron;

import dev.meow.alchemy.cauldron.GreatKettle;
import dev.meow.alchemy.cauldron.GreatKettleBlock;
import dev.meow.alchemy.cauldron.PotionCauldron;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Tints the liquid of the potion cauldron and the great kettle (the vanilla water cauldron models, tint index 0) in the potion's colour, and draws the ingredient in the kettle. */
public final class PotionCauldronClient {
    private PotionCauldronClient() {}

    public static void init() {
        BlockColorRegistry.register(List.of(new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return PotionCauldron.WATER_COLOR;
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return level.getBlockEntityRenderData(pos) instanceof Integer color ? 0xFF000000 | color : PotionCauldron.WATER_COLOR;
            }
        }), PotionCauldron.BLOCK);
        // The great kettle: every quarter takes the colour kept by the north-west quarter.
        BlockColorRegistry.register(List.of(new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return PotionCauldron.WATER_COLOR;
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                var master = state.getValue(GreatKettleBlock.PART).master(pos);
                return level.getBlockEntityRenderData(master) instanceof Integer color ? 0xFF000000 | color : PotionCauldron.WATER_COLOR;
            }
        }), GreatKettle.BLOCK);
        // MC 26.4 keeps block entity renderers in a client registry, under the block entity type's id.
        net.minecraft.core.Registry.register(net.minecraft.client.core.registries.BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
            net.minecraft.resources.ResourceKey.create(net.minecraft.client.core.registries.ClientRegistries.BLOCK_ENTITY_RENDERER,
                java.util.Objects.requireNonNull(net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(GreatKettle.BLOCK_ENTITY))),
            (net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<dev.meow.alchemy.cauldron.GreatKettleBlockEntity, GreatKettleRenderer.State>) GreatKettleRenderer::new);
    }
}
