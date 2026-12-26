package com.arsthaumaturgia.compat.bases;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;

/** Jade lines for the Thauminite Source Jar, Relay and Spell Turret. */
public final class BasesJade {
    private BasesJade() {}

    public static void register(IWailaCommonRegistration registration, IServerDataProvider<BlockAccessor> provider) {
        registration.registerBlockDataProvider(provider, ThauminiteSourceJarTile.class);
        registration.registerBlockDataProvider(provider, ThauminiteRelayTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration, IBlockComponentProvider provider) {
        registration.registerBlockComponent(provider, ThauminiteJarBlock.class);
        registration.registerBlockComponent(provider, ThauminiteRelayBlock.class);
        registration.registerBlockComponent(provider, ThauminiteTurretBlock.class);
    }
}
