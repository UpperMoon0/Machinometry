package com.nstut.machinometry.tooltip;

import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.api.ProbeBlockEntity;
import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientPlugin;

/** WTHIT instantiates this class only on clients with its plugin loader. */
public final class ProbeWthitPlugin implements IWailaClientPlugin, IBlockComponentProvider {
    @Override
    public void register(IClientRegistrar registration) {
        registration.body(this, ProbeBlock.class);
    }

    @Override
    public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
        if (accessor.getBlockEntity() instanceof ProbeBlockEntity probe)
            tooltip.addLine(probe.display());
    }
}
