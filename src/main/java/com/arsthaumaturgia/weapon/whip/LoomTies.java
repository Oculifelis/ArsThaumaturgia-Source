package com.arsthaumaturgia.weapon.whip;

import com.arsthaumaturgia.item.SpellboundGear;
import com.arsthaumaturgia.piece.PieceData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The threads the Loom Whip ties between the creatures it hit. When one of them is hurt, the others feel part of it. */
public final class LoomTies {
    /** How often the threads are sent again, for players who came near after they were tied. */
    private static final int RESEND = 20;

    private static final class Web {
        final ServerPlayer owner;
        /** Each tied creature and the server tick its thread lets go at, oldest first. */
        final Map<LivingEntity, Integer> ties = new LinkedHashMap<>();

        Web(ServerPlayer owner) {
            this.owner = owner;
        }
    }

    private static final Map<UUID, Web> WEBS = new HashMap<>();
    /** Set while shared damage is dealt, so it is not shared again. */
    private static boolean sharing;

    private LoomTies() {}

    static void init(IEventBus gameBus) {
        gameBus.addListener(LoomTies::hurt);
        gameBus.addListener(LoomTies::tick);
        gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> WEBS.remove(event.getEntity().getUUID()));
        gameBus.addListener((ServerStoppedEvent event) -> WEBS.clear());
    }

    /** Ties a creature in with the others this player has tied. The oldest thread lets go when there are too many. */
    public static void tie(ServerPlayer player, LivingEntity target) {
        int ticks = PieceData.whole("threadbinder.tie_ticks");
        if (ticks <= 0 || sharing || !target.isAlive()) return;
        Web web = WEBS.get(player.getUUID());
        if (web == null || web.owner != player) WEBS.put(player.getUUID(), web = new Web(player));
        web.ties.remove(target);
        web.ties.put(target, player.server.getTickCount() + ticks);
        while (web.ties.size() > PieceData.whole("threadbinder.max_ties")) web.ties.remove(web.ties.keySet().iterator().next());
        send(web);
    }

    /** The creatures this player has tied right now. */
    public static List<LivingEntity> tied(ServerPlayer player) {
        Web web = WEBS.get(player.getUUID());
        return web == null ? List.of() : List.copyOf(web.ties.keySet());
    }

    private static boolean holds(Web web, LivingEntity target, int until, int now) {
        double range = PieceData.number("threadbinder.tie_range");
        return now < until && target.isAlive() && !target.isRemoved() && target.level() == web.owner.level()
                && target.distanceToSqr(web.owner) <= range * range;
    }

    private static void tick(ServerTickEvent.Post event) {
        if (WEBS.isEmpty()) return;
        int now = event.getServer().getTickCount();
        WEBS.values().removeIf(web -> {
            boolean over = web.owner.isRemoved() || !web.owner.isAlive();
            boolean changed = web.ties.entrySet().removeIf(tie -> over || !holds(web, tie.getKey(), tie.getValue(), now));
            if (changed || now % RESEND == 0) send(web);
            return web.ties.isEmpty();
        });
    }

    private static void hurt(LivingDamageEvent.Post event) {
        float dealt = event.getNewDamage();
        if (sharing || WEBS.isEmpty() || dealt <= 0 || event.getEntity().level().isClientSide) return;
        float part = dealt * (float) PieceData.number("threadbinder.share");
        if (part <= 0) return;
        sharing = true;
        try {
            for (Web web : List.copyOf(WEBS.values())) {
                if (!web.ties.containsKey(event.getEntity())) continue;
                int now = web.owner.server.getTickCount();
                for (Map.Entry<LivingEntity, Integer> tie : new ArrayList<>(web.ties.entrySet())) {
                    LivingEntity other = tie.getKey();
                    if (other == event.getEntity() || !holds(web, other, tie.getValue(), now)) continue;
                    // A creature the same swing also hit would shrug the thread's damage off.
                    var window = SpellboundGear.HurtWindow.lift(other);
                    try {
                        other.hurt(other.damageSources().indirectMagic(web.owner, web.owner), part);
                    } finally {
                        window.restore();
                    }
                }
            }
        } finally {
            sharing = false;
        }
    }

    private static void send(Web web) {
        int[] ids = web.ties.keySet().stream().mapToInt(LivingEntity::getId).toArray();
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(web.owner, new LoomTiesPayload(web.owner.getId(), ids));
    }
}
