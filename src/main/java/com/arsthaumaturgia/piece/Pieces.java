package com.arsthaumaturgia.piece;

import com.arsthaumaturgia.boss.giant.InkGiantContent;
import com.arsthaumaturgia.boss.golem.FourArmedGolemContent;
import com.arsthaumaturgia.boss.loom.WalkingLoomContent;
import com.arsthaumaturgia.boss.serpent.RootSerpentContent;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.summon.moth.PageMothContent;
import com.arsthaumaturgia.summon.rings.FloatingRingsContent;
import com.arsthaumaturgia.summon.scholar.PageScholarContent;
import com.arsthaumaturgia.summon.stag.StagContent;
import com.arsthaumaturgia.summon.tortoise.TortoiseContent;
import com.arsthaumaturgia.weapon.bow.AntlerBowContent;
import com.arsthaumaturgia.weapon.flail.LoomFlailContent;
import com.arsthaumaturgia.weapon.giant.GiantWeaponContent;
import com.arsthaumaturgia.weapon.golem.GolemWeaponContent;
import com.arsthaumaturgia.weapon.spare.LanceContent;
import com.arsthaumaturgia.weapon.thrown.LoomThrownContent;
import com.arsthaumaturgia.weapon.whip.LoomWhipContent;
import net.neoforged.bus.api.IEventBus;

/** Starts the bosses, the weapons they give and the summons made from their drops. */
public final class Pieces {
    private Pieces() {}

    public static boolean bosses() {
        return ATFeatures.BOSSES.on();
    }

    /** Boss weapons are made from boss drops, so they need the bosses too. */
    public static boolean bossWeapons() {
        return bosses() && ATFeatures.WEAPONS.on();
    }

    /** Summons are made from boss drops, so they need the bosses too. */
    public static boolean summons() {
        return bosses() && ATFeatures.SUMMONS.on();
    }

    public static void init(IEventBus modBus, IEventBus gameBus) {
        RootSerpentContent.init(modBus, gameBus);
        WalkingLoomContent.init(modBus, gameBus);
        FourArmedGolemContent.init(modBus, gameBus);
        InkGiantContent.init(modBus, gameBus);

        StagContent.init(modBus, gameBus);
        PageMothContent.init(modBus, gameBus);
        TortoiseContent.init(modBus, gameBus);
        PageScholarContent.init(modBus, gameBus);
        FloatingRingsContent.init(modBus, gameBus);

        AntlerBowContent.init(modBus, gameBus);
        LoomFlailContent.init(modBus, gameBus);
        LoomWhipContent.init(modBus, gameBus);
        LoomThrownContent.init(modBus, gameBus);
        GolemWeaponContent.init(modBus, gameBus);
        GiantWeaponContent.init(modBus, gameBus);
        LanceContent.init(modBus, gameBus);
    }
}
