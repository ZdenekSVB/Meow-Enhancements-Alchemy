package dev.meow.alchemy.client.compat;

import dev.meow.alchemy.MeowAlchemy;
import dev.meow.alchemy.cauldron.GreatKettleBlock;
import dev.meow.alchemy.cauldron.GreatKettleFireBlock;
import dev.meow.alchemy.cauldron.PotionCauldronBlock;
import dev.meow.alchemy.censer.CenserBlock;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** Jade (entry point "jade"): the lines of {@link LookTooltip}. Everything is known on the client, so there is no server half. */
@WailaPlugin(MeowAlchemy.MOD_ID)
public final class JadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Blocks.INSTANCE, GreatKettleBlock.class);
        registration.registerBlockComponent(Blocks.INSTANCE, GreatKettleFireBlock.class);
        registration.registerBlockComponent(Blocks.INSTANCE, PotionCauldronBlock.class);
        registration.registerBlockComponent(Blocks.INSTANCE, CenserBlock.class);
        registration.registerEntityComponent(Form.INSTANCE, LivingEntity.class);
    }

    enum Blocks implements IBlockComponentProvider {
        INSTANCE;

        private static final Identifier UID = MeowAlchemy.id("brewing");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            LookTooltip.block(accessor.getLevel(), accessor.getPosition(), accessor.getBlockState()).forEach(tooltip::add);
        }

        @Override
        public Identifier getUid() {
            return UID;
        }
    }

    enum Form implements IEntityComponentProvider {
        INSTANCE;

        private static final Identifier UID = MeowAlchemy.id("animal_form");

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            LookTooltip.entity(accessor.getEntity()).forEach(tooltip::add);
        }

        @Override
        public Identifier getUid() {
            return UID;
        }
    }
}
