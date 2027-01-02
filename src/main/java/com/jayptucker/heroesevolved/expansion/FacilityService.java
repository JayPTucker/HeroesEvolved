package com.jayptucker.heroesevolved.expansion;

import com.jayptucker.heroesevolved.skills.SkillTreeService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;

/** The power reactions each player has found ({@link PowerReactions}), kept in {@link FacilityData}. */
public final class FacilityService {
    /** The discoveries that pay a point of training the first time. */
    private static final Set<String> TRAINING = Set.of("brittle_fan", "rime_circuit", "thermal_shock", "steam_veil", "firestorm");

    private FacilityService() {}

    public static void discovery(ServerPlayer p, String id) {
        FacilityData d = FacilityData.get(p.getServer());
        if (d.discover(p.getUUID(), id)) {
            if (TRAINING.contains(id)) SkillTreeService.awardTraining(p);
            p.sendSystemMessage(Component.literal("Discovery: " + id.replace('_', ' ') + ". Your journal remembers."));
        }
    }

}
