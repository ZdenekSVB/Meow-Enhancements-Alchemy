package dev.meow.alchemy.client.compat;

import dev.meow.alchemy.cauldron.GreatKettleBlock;
import dev.meow.alchemy.cauldron.GreatKettleFireBlock;
import dev.meow.alchemy.cauldron.PotionCauldronBlock;
import dev.meow.alchemy.censer.CenserBlock;
import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.IEntityAccessor;
import mcp.mobius.waila.api.IEntityComponentProvider;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientPlugin;
import net.minecraft.world.entity.LivingEntity;

/** WTHIT (listed in waila_plugins.json): the same lines as in Jade. */
public final class WthitPlugin implements IWailaClientPlugin {
    @Override
    public void register(IClientRegistrar registrar) {
        registrar.body(Blocks.INSTANCE, GreatKettleBlock.class);
        registrar.body(Blocks.INSTANCE, GreatKettleFireBlock.class);
        registrar.body(Blocks.INSTANCE, PotionCauldronBlock.class);
        registrar.body(Blocks.INSTANCE, CenserBlock.class);
        registrar.body(Form.INSTANCE, LivingEntity.class);
    }

    enum Blocks implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            LookTooltip.block(accessor.getWorld(), accessor.getPosition(), accessor.getBlockState()).forEach(tooltip::addLine);
        }
    }

    enum Form implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IEntityAccessor accessor, IPluginConfig config) {
            LookTooltip.entity(accessor.getEntity()).forEach(tooltip::addLine);
        }
    }
}
