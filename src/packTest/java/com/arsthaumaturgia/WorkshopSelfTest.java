package com.arsthaumaturgia;

import net.minecraft.server.MinecraftServer;

import java.util.List;

/** Rituals, machines and reactions of the mod, each used in the world the way a player uses it. */
final class WorkshopSelfTest {
    private WorkshopSelfTest() {}

    static void run(MinecraftServer server, List<String> failures) {
        RitualSelfTest.run(server, failures);
        MachineSelfTest.run(server, failures);
        AltarSelfTest.run(server, failures);
        AddonMachineSelfTest.run(server, failures);
        WorldSelfTest.run(server, failures);
        ReactionSelfTest.run(server, failures);
        PageClaimsSelfTest.run(server, failures);
    }
}
