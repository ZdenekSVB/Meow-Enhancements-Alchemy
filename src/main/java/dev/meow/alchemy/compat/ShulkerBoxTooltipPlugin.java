package dev.meow.alchemy.compat;

import com.misterpemodder.shulkerboxtooltip.api.PreviewContext;
import com.misterpemodder.shulkerboxtooltip.api.ShulkerBoxTooltipApi;
import com.misterpemodder.shulkerboxtooltip.api.provider.PreviewProvider;
import com.misterpemodder.shulkerboxtooltip.api.provider.PreviewProviderRegistry;
import dev.meow.alchemy.MeowAlchemy;
import dev.meow.alchemy.pouch.PotionPouch;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** Shulker Box Tooltip (POP P1-A): a potion pouch shows its bottles in the preview, the one it drinks next selected. */
public final class ShulkerBoxTooltipPlugin implements ShulkerBoxTooltipApi {
    @Override
    public void registerProviders(PreviewProviderRegistry registry) {
        registry.register(MeowAlchemy.id("potion_pouch"), new PouchProvider(), PotionPouch.LEATHER, PotionPouch.IRON, PotionPouch.GOLD);
    }

    static final class PouchProvider implements PreviewProvider {
        @Override
        public boolean shouldDisplay(PreviewContext context) {
            return getInventory(context).stream().anyMatch(stack -> !stack.isEmpty());
        }

        @Override
        public List<ItemStack> getInventory(PreviewContext context) { return PotionPouch.contents(context.stack()); }

        @Override
        public int getInventoryMaxSize(PreviewContext context) { return PotionPouch.slots(context.stack()); }

        @Override
        public int getSelectedSlot(PreviewContext context) { return PotionPouch.selected(context.stack()); }

        @Override
        public int getMaxRowSize(PreviewContext context) { return Math.min(9, PotionPouch.slots(context.stack())); }
    }
}
