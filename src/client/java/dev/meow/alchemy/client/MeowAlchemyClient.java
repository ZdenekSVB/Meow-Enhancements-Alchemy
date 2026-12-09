package dev.meow.alchemy.client;

import dev.meow.alchemy.AlchemyNotebook;
import dev.meow.alchemy.AlchemyStandMenu;
import dev.meow.alchemy.StandPlan;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.item.ItemStack;
import java.util.List;

public final class MeowAlchemyClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MenuScreens.<BrewingStandMenu, AlchemyStandScreen>register(AlchemyStandMenu.TYPE,
            (menu, inventory, title) -> new AlchemyStandScreen((AlchemyStandMenu) menu, inventory, title));
        dev.meow.alchemy.client.pouch.PouchClient.init();
        dev.meow.alchemy.client.cauldron.PotionCauldronClient.init();
        dev.meow.alchemy.client.censer.CenserClient.init();
        ClientPlayNetworking.registerGlobalReceiver(dev.meow.alchemy.book.RecipeBook.Open.TYPE, (packet, context) ->
            context.client().gui.setScreen(new dev.meow.alchemy.client.book.AlchemyBookScreen(packet.interactionHand(), packet.steps())));
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            var plan = StandPlan.of(stack);
            if (plan != null)
                lines.add(Component.translatable(plan.item().getDescriptionId() + ".hint").withStyle(ChatFormatting.GRAY));
            if (stack.is(AlchemyNotebook.ITEM)) notebookLines(stack, lines);
            coatingLine(stack, lines);
            if (dev.meow.alchemy.vapors.PotentVapors.isPotent(stack))
                lines.add(Component.translatable("item.meow_alchemy.potent_lingering.hint").withStyle(ChatFormatting.GRAY));
        });
    }

    /** A coated weapon names the potion's effects and the hits left, in the potion's colour. */
    private static void coatingLine(ItemStack stack, List<Component> lines) {
        var coating = dev.meow.alchemy.coating.WeaponCoating.coating(stack);
        if (coating == null) return;
        var names = Component.empty();
        boolean first = true;
        for (var effect : coating.potion().getAllEffects()) {
            if (!first) names.append(", ");
            first = false;
            names.append(effect.getEffect().value().getDisplayName());
            if (effect.getAmplifier() > 0) names.append(" ").append(Component.translatable("potion.potency." + effect.getAmplifier()));
        }
        lines.add(Component.translatable("item.meow_alchemy.coating", names, coating.hits(), dev.meow.alchemy.coating.WeaponCoating.MAX_HITS)
            .withColor(coating.potion().getColor()));
    }

    /** The notebook lists each potion with how many bottles were brewed and how many it needs. */
    private static void notebookLines(ItemStack notebook, List<Component> lines) {
        lines.add(Component.translatable("item.meow_alchemy.alchemist_notebook.hint").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.meow_alchemy.alchemist_notebook.open").withStyle(ChatFormatting.GRAY));
        var entries = AlchemyNotebook.log(notebook).entries();
        if (entries.isEmpty()) {
            lines.add(Component.translatable("gui.meow_alchemy.notebook.empty").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        int shown = Math.min(entries.size(), 8);
        for (int i = 0; i < shown; i++) {
            var entry = entries.get(i);
            var name = entry.stack().getHoverName();
            lines.add(entry.recorded()
                ? Component.translatable("gui.meow_alchemy.notebook.recorded", name).withStyle(ChatFormatting.GREEN)
                : Component.translatable("gui.meow_alchemy.notebook.entry", name, entry.count(), entry.needed()).withStyle(ChatFormatting.GRAY));
        }
        if (entries.size() > shown)
            lines.add(Component.translatable("gui.meow_alchemy.notebook.more", entries.size() - shown).withStyle(ChatFormatting.DARK_GRAY));
    }
}
