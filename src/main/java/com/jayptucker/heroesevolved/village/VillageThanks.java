package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.progression.MasteryService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * What a village gives those who ended its trouble, the same for every kind of trouble (December 2026; Trello card 208:
 * "make sure they're balanced"). Before this a stopped meltdown, a calmed storm, a beaten renegade, a broken meteor and a
 * freed convoy each paid something different (Hero of the Village for 40 minutes, 20, or nothing; Mastery for a meteor
 * and a renegade only). Every trouble now ends through {@link VillageMemory#record}, which pays here by one rule:
 *
 * <ul>
 *   <li>a <b>full share</b>: the village came through (saved) and someone ended it;</li>
 *   <li>a <b>half share</b>: it came through on its own (everyone got out, nobody ended it), or it was hit and someone
 *   ended it;</li>
 *   <li>a <b>quarter share</b>: it was hit and nobody ended it;</li>
 *   <li>nothing if it fell.</li>
 * </ul>
 *
 * The one who ended it earns {@link #HERO_MASTERY} times the share, everyone else there {@link #PRESENT_MASTERY} (as a
 * great meteor broken in the sky or a boss pays); a trouble that pays Mastery its own way (a great meteor, by each
 * striker's share of the rock) passes {@code masteryPaid}. Hero of the Village: {@link #FULL_MINUTES} for a full share
 * (level II for the one who ended it), {@link #HALF_MINUTES} for a half, none below.
 */
public final class VillageThanks {
    public static final int HERO_MASTERY = 120, PRESENT_MASTERY = 60;
    public static final int FULL_MINUTES = 40, HALF_MINUTES = 20;

    private VillageThanks() {}

    /** The share of the village's thanks a trouble that ended so earns: 1, 0.5, 0.25 or 0. */
    public static float share(VillageMemory.Outcome outcome, boolean ended) {
        return switch (outcome) {
            case SAVED -> ended ? 1 : .5F;
            case HIT -> ended ? .5F : .25F;
            case FALLEN -> 0;
        };
    }

    /** Pays the hero (who ended it, or null) and everyone else there. */
    public static void pay(VillageMemory.Outcome outcome, ServerPlayer hero, Collection<ServerPlayer> present, boolean masteryPaid) {
        float share = share(outcome, hero != null);
        if (share <= 0) return;
        Set<ServerPlayer> everyone = new LinkedHashSet<>();
        if (hero != null) everyone.add(hero);
        everyone.addAll(present);
        int minutes = share >= 1 ? FULL_MINUTES : share >= .5F ? HALF_MINUTES : 0;
        for (ServerPlayer p : everyone) {
            if (p.isRemoved() || p.isSpectator()) continue;
            boolean ended = p == hero;
            com.jayptucker.heroesevolved.journal.Objectives.complete(p, com.jayptucker.heroesevolved.journal.Objectives.VILLAGE);
            if (!masteryPaid) MasteryService.awardWorldEvent(p, Math.round((ended ? HERO_MASTERY : PRESENT_MASTERY) * share));
            if (minutes > 0 && p.isAlive())
                p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 20 * 60 * minutes, ended && share >= 1 ? 1 : 0,
                        false, false, true));
        }
    }
}
