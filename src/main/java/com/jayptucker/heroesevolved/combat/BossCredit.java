package com.jayptucker.heroesevolved.combat;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import java.util.Collection;
import java.util.List;

/**
 * Our great fights take the place of vanilla's bosses, so their fall must read as the vanilla kill to everything that
 * waits for one: vanilla's own advancements (Monsters Hunted, Free the End), Apotheosis's world tiers (Summit needs the
 * Wither, Pinnacle the Ender Dragon) and any quest that listens to the same {@code player_killed_entity} trigger.
 * Containment Failure's Wither is our own entity type, and the Living Seal's death scene is started by the fight rather
 * than by vanilla's {@code die}, so neither credits anyone on its own. Every fighter is credited, as every fighter takes
 * the boss's prizes home.
 */
public final class BossCredit {
    private BossCredit() {}

    /**
     * Credits each fighter with killing {@code body}: a real vanilla boss, or a stand-in from {@link #standIn}. A second
     * credit for the same advancement does nothing, so it is safe beside vanilla's own. {@code countStat} also counts the
     * kill in the player's statistics; leave it off where vanilla's {@code die} may already have counted it.
     */
    public static void slain(Collection<ServerPlayer> fighters, LivingEntity body, boolean countStat) {
        if (body == null) return;
        for (ServerPlayer fighter : List.copyOf(fighters)) {
            // Someone who dropped out and came back is a new player object; the fight still holds the old one.
            ServerPlayer p = fighter.hasDisconnected() ? fighter.server.getPlayerList().getPlayer(fighter.getUUID()) : fighter;
            if (p == null) continue;
            if (countStat) p.awardStat(Stats.ENTITY_KILLED.get(body.getType()));
            CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(p, body, p.damageSources().playerAttack(p));
        }
    }

    /** A vanilla body of {@code type} standing where {@code at} fell, for advancements to look at; never added to the world. */
    public static <T extends Entity> T standIn(EntityType<T> type, Entity at) {
        T body = type.create(at.level());
        if (body != null) body.moveTo(at.getX(), at.getY(), at.getZ(), at.getYRot(), at.getXRot());
        return body;
    }
}
