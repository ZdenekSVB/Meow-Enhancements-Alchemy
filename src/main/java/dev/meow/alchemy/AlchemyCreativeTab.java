package dev.meow.alchemy;

import dev.meow.alchemy.pouch.PotionPouch;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

/**
 * „Meow – Alchymie“ in the creative inventory, like the other Meow mods: the mod's items, then every potion
 * of the mod as a bottle, splash, lingering potion and tipped arrow. A potion that exists only with another
 * mod (sex change with Animal Genetics) shows up only when it is registered.
 */
public final class AlchemyCreativeTab {
    public static final ResourceKey<CreativeModeTab> TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, MeowAlchemy.id("alchemy"));

    private AlchemyCreativeTab() {}

    public static void init() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB, FabricCreativeModeTab.builder()
            .title(Component.translatable("itemGroup.meow_alchemy.alchemy"))
            .icon(() -> new ItemStack(dev.meow.alchemy.flask.AlchemyFlask.ITEM))
            .displayItems((parameters, entries) -> {
                for (var plan : StandPlan.values()) entries.accept(plan.item());
                entries.accept(PotionPouch.PLAN);
                entries.accept(AlchemyNotebook.ITEM);
                entries.accept(PotionPouch.LEATHER);
                entries.accept(PotionPouch.IRON);
                entries.accept(PotionPouch.GOLD);
                entries.accept(dev.meow.alchemy.flask.AlchemyFlask.ITEM);
                entries.accept(dev.meow.alchemy.censer.Censer.ITEM);
                entries.accept(Items.BREWING_STAND);
                entries.accept(Items.CAULDRON);
                for (Item form : new Item[] {Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION, Items.TIPPED_ARROW}) {
                    BuiltInRegistries.POTION.listElements()
                        .filter(potion -> potion.key().identifier().getNamespace().equals(MeowAlchemy.MOD_ID))
                        .forEach(potion -> entries.accept(PotionContents.createItemStack(form, potion)));
                }
            }).build());
    }
}
