package com.jayptucker.heroesevolved.expansion;

import com.jayptucker.heroesevolved.story.LastSignalService;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;

/**
 * A Future Unwritten's discoveries (the power reactions a player has found, kept in {@link FacilityData}) and the routing of
 * its techniques (cold, current, fracture) to The Last Signal's site. The Hourglass Annex this class once ran was retired;
 * {@link com.jayptucker.heroesevolved.story.RetiredEpisodes} brings home anyone a save still leaves there.
 */
public final class FacilityService {
    /** The discoveries that pay a point of training the first time. */
    private static final Set<String> TRAINING = Set.of("brittle_fan", "rime_circuit", "seam_chorus", "thermal_shock", "steam_veil", "firestorm");

    private FacilityService() {}

    public static void discovery(ServerPlayer p, String id) {
        FacilityData d = FacilityData.get(p.getServer());
        if (d.discover(p.getUUID(), id)) {
            if (TRAINING.contains(id)) SkillTreeService.awardTraining(p);
            p.sendSystemMessage(Component.literal("Discovery: " + id.replace('_', ' ') + ". Your journal remembers."));
        }
    }

    /** A technique aimed at {@code pos}: at The Last Signal's site it may work the relay's machinery. */
    public static void technique(ServerPlayer p, BlockPos pos, String technique) {
        if (LastSignalService.atSite(p)) LastSignalService.technique(p, pos, technique);
    }

    public static void onPowerUse(ServerPlayer p, String action) {
        if (!LastSignalService.atSite(p)) return;
        String technique = action.startsWith("cryo_") ? "cold" : action.startsWith("electro_") ? "current" : action.startsWith("quake_") ? "fracture" : "";
        if (!technique.isEmpty()) technique(p, ExpansionSkills.aim(p), technique);
    }
}
