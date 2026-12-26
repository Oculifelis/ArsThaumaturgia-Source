package com.arsthaumaturgia.client;

import com.arsthaumaturgia.weapon.SourcewoodLanceItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Client side of the weapons. */
public final class ATWeaponClient {
    private ATWeaponClient() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener(ATWeaponClient::extensions);
        gameBus.addListener(LanceMotion::onRenderPlayer);
    }

    private static void extensions(RegisterClientExtensionsEvent event) {
        BuiltInRegistries.ITEM.stream().filter(SourcewoodLanceItem.class::isInstance)
                .forEach(item -> event.registerItem(LanceMotion.FIRST_PERSON, item));
    }
}
