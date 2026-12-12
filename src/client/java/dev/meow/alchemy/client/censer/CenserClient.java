package dev.meow.alchemy.client.censer;

import dev.meow.alchemy.censer.Censer;
import dev.meow.alchemy.censer.CenserBlockEntity;
import java.util.List;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

/** The censer's screen, the potion colour of its top (tint index 0) and the hint on the item. */
public final class CenserClient {
    private CenserClient() {}

    public static void init() {
        dev.meow.alchemy.client.MeowAlchemyClient.registerScreen(Censer.MENU, CenserScreen::new);
        BlockColorRegistry.register(List.of(new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return 0xFF000000 | CenserBlockEntity.EMPTY_COLOR;
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return level.getBlockEntityRenderData(pos) instanceof Integer color ? 0xFF000000 | color : color(state);
            }
        }), Censer.BLOCK);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (stack.is(Censer.ITEM))
                lines.add(Component.translatable("block.meow_alchemy.censer.hint").withStyle(ChatFormatting.GRAY));
        });
    }
}
