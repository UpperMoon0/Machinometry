package com.nstut.machinometry.tooltip;

import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.api.ProbeBlockEntity;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** Discovered by Jade. Uses the already synchronized client value. */
@WailaPlugin
public final class ProbeJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Value.INSTANCE, ProbeBlock.class);
    }

    private enum Value implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation ID = ResourceLocation.tryParse("machinometry:reading");

        @Override public ResourceLocation getUid() { return ID; }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (accessor.getBlockEntity() instanceof ProbeBlockEntity probe)
                tooltip.add(probe.display());
        }
    }
}
