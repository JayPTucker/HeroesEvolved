package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Whoever else a reaction needs, for {@link NewPowersPreview}'s scenes of two powers at once: players who stand where they
 * are put and press real keys. Nothing ticks what rides them, so whoever carries something is always the real player.
 */
final class Mates {
    private static final List<ServerPlayer> HERE = new ArrayList<>();
    private Mates() {}

    static ServerPlayer join(ServerPlayer p, ResourceLocation power, Vec3 at, float yaw, boolean friend) {
        ServerPlayer mate = WorldwalkingPreviewLink.other(p.serverLevel(), at, yaw, new String[]{"Ando", "Monica", "Micah"}[HERE.size() % 3], power);
        mate.setYBodyRot(yaw); mate.yBodyRotO = yaw; mate.setOnGround(true);
        PlayerProgressionService.setPowerLevel(mate, 30);
        PlayerEnergyService.restore(mate, 9999);
        com.jayptucker.heroesevolved.overgrowth.OvergrowthPreviewLink.reset(mate);
        com.jayptucker.heroesevolved.shade.ShadePreviewLink.fill(mate);
        com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.streaks(mate, 6);
        HERE.add(mate);
        // Friends of each other always; friends of whoever is looking on unless it is them it is aimed at.
        var board = p.getServer().getScoreboard();
        String name = friend ? "preview" : "previewfoes";
        var team = board.getPlayerTeam(name) == null ? board.addPlayerTeam(name) : board.getPlayerTeam(name);
        if (friend) board.addPlayerToTeam(p.getScoreboardName(), team);
        board.addPlayerToTeam(mate.getScoreboardName(), team);
        return mate;
    }
    /** From here on the other side can be hurt, and hurts. */
    static void war(ServerPlayer p) { p.server.setPvpAllowed(true); }
    static ServerPlayer one(int i) { return HERE.get(i); }

    static void look(ServerPlayer mate, Vec3 at) { mate.lookAt(EntityAnchorArgument.Anchor.EYES, at); mate.setYBodyRot(mate.getYRot()); }
    private static String key(ServerPlayer mate, String move) {
        var power = PlayerAbilityService.getData(mate).assignedPower().orElseThrow().getKey();
        return Loadout.available(mate, power).stream().filter(e -> e.action().definition().id().getPath().equals(move)).map(Loadout.Entry::key).findFirst().orElse(move);
    }
    static void press(ServerPlayer p, int i, String move) {
        ServerPlayer mate = one(i);
        CooldownService.clearAll(mate);
        var did = AbilityUseService.activateAction(mate, key(mate, move), false);
        if (did != AbilityUseResult.SUCCESS) PreviewQuiet.report("NEW_POWERS FAIL a friend's " + move + " refused: " + did);
    }
    static void release(ServerPlayer p, int i, String move) { AbilityUseService.releaseAction(one(i), key(one(i), move)); }

    static void leave(ServerPlayer p) {
        p.server.setPvpAllowed(false);
        for (ServerPlayer mate : HERE) {
            Casts.forget(mate);
            com.jayptucker.heroesevolved.redshift.RedshiftPreviewLink.reset(mate);
            com.jayptucker.heroesevolved.shade.ShadePreviewLink.reset(mate);
            com.jayptucker.heroesevolved.overgrowth.OvergrowthPreviewLink.reset(mate);
            com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.reset(mate);
            com.jayptucker.heroesevolved.mirage.MiragePreviewLink.reset(mate);
        }
        HERE.clear();
        WorldwalkingPreviewLink.alone();
        var board = p.getServer().getScoreboard();
        for (String name : new String[]{"preview", "previewfoes"}) if (board.getPlayerTeam(name) != null) board.removePlayerTeam(board.getPlayerTeam(name));
        com.jayptucker.heroesevolved.redshift.RedshiftPreviewLink.reset(p);
        com.jayptucker.heroesevolved.heavyweight.HeavyweightPreviewLink.reset(p);
        com.jayptucker.heroesevolved.shade.ShadePreviewLink.reset(p);
        com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.reset(p);
        com.jayptucker.heroesevolved.mirage.MiragePreviewLink.reset(p);
    }
}
