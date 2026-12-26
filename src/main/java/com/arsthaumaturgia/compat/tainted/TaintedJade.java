package com.arsthaumaturgia.compat.tainted;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;

/** Jade lines for the Umbral Sourcelink. */
public final class TaintedJade {
    private TaintedJade() {}

    public static void register(IWailaCommonRegistration registration, IServerDataProvider<BlockAccessor> provider) {
        registration.registerBlockDataProvider(provider, UmbralSourcelinkTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration, IBlockComponentProvider provider) {
        registration.registerBlockComponent(provider, UmbralSourcelinkBlock.class);
    }
}
