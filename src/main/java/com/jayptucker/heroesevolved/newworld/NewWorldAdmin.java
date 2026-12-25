package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.progression.PlayerProgressionData;
import com.jayptucker.heroesevolved.worldwalking.Hilt;
import com.jayptucker.heroesevolved.worldwalking.ShopDoor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The new world for admins (the console's "New world" row; {@code /heroesevolved newworld ...}): who has crossed, send
 * someone across now, bring pieces of the End down round them, visit the new world without crossing, let old powers be
 * given to those who crossed (testing), and undo someone's crossing.
 */
public final class NewWorldAdmin {
    private NewWorldAdmin() {}

    /** A line for the console. */
    public static String status(MinecraftServer server) {
        if (NewWorld.world(server) == null) return "This server has no new world (heroesevolved:new_world is missing from its data).";
        NewWorldData data = NewWorldData.get(server);
        List<String> parts = new ArrayList<>();
        parts.add(data.crossed().isEmpty() ? "Nobody has crossed yet" : data.crossed().size() + " crossed");
        parts.add(Landfall.status().replaceAll("\\.$", ""));
        parts.add(NewWorld.newcomersFall(server) ? "newcomers come down into it" : "newcomers start in the old world (the End isn't won)");
        if (data.oldPowers()) parts.add("old powers may be given to those who crossed (testing)");
        parts.add(data.podium() ? "its End's way out is set down" : "nobody has been to its End");
        parts.add(com.jayptucker.heroesevolved.worldwalking.Bearer.status(server));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (ShopDoor.left(p) > 0) parts.add(p.getGameProfile().getName() + "'s door to the shop stands for " + Math.max(1, ShopDoor.left(p) / 20) + " s yet");
        if (data.wounded() != null && server.getPlayerList().getPlayer(data.wounded()) instanceof ServerPlayer cut) parts.add(cut.getGameProfile().getName() + " still has its pieces and the blood on them");
        if (Grime.status(server) != null) parts.add(Grime.status(server));
        parts.add(NewWorldGen.summary());
        return String.join("; ", parts) + ".";
    }

    /** Each crossed player, for the console. */
    public static List<String> crossed(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        NewWorldData.get(server).crossed().forEach((id, c) -> out.add(String.format(Locale.ROOT, "%s (%s, %s, at %d %d%s)", c.name(), c.how(),
                c.power() == null ? "no power" : "left " + c.power().getPath(), c.landing().getX(), c.landing().getZ(), c.landed() ? "" : ", not down yet")));
        return out;
    }

    /** Sends {@code p} across now, as the hole would (their power torn out, the fall), from wherever they are. */
    public static String crossNow(ServerPlayer p) {
        if (NewWorld.world(p.getServer()) == null) return "This server has no new world.";
        if (NewWorld.crossed(p)) return p.getGameProfile().getName() + " has already crossed (Undo first to send them again).";
        if (BlackHole.held(p)) return BlackHole.cross(p) ? p.getGameProfile().getName() + " leaves the hole and falls into the new world." : "They couldn't cross.";
        return Crossing.cross(p, "admin", p.gameMode.getGameModeForPlayer(), true)
                ? p.getGameProfile().getName() + " crosses: their power is gone and they are falling into the new world." : "They couldn't cross.";
    }

    /** Three pieces of the End coming down round {@code p}, wherever they are. */
    public static String debris(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int i = 0; i < NewWorldGeometry.DEBRIS; i++) {
            double a = (i + level.random.nextDouble() * .6) * Math.PI * 2 / NewWorldGeometry.DEBRIS, d = 40 + level.random.nextDouble() * 40;
            int x = Mth.floor(p.getX() + Math.cos(a) * d), z = Mth.floor(p.getZ() + Math.sin(a) * d);
            level.getChunk(x >> 4, z >> 4);
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            Meteors.endChunk(level, new Vec3(x + .5, y, z + .5), 120 + i * 40);
        }
        return NewWorldGeometry.DEBRIS + " pieces of the End are coming down 40 to 80 blocks round " + p.getGameProfile().getName() + ".";
    }

    /** Takes {@code p} to the new world without crossing (nothing taken from them), to look round. */
    public static String visit(ServerPlayer p) {
        ServerLevel world = NewWorld.world(p.getServer());
        if (world == null) return "This server has no new world.";
        Vec3 at = NewWorld.ground(world, BlockPos.containing(p.getX(), 0, p.getZ()));
        NewWorld.moving(p, () -> { p.teleportTo(world, at.x, at.y, at.z, p.getYRot(), p.getXRot()); if (p.level() == world) p.absMoveTo(at.x, at.y, at.z); });
        return p.getGameProfile().getName() + " is in the new world at " + Mth.floor(at.x) + " " + Mth.floor(at.y) + " " + Mth.floor(at.z)
                + " (not crossed: their power and ender chest are untouched).";
    }

    /** Whether {@code p} knows what Hiro's hilt opens ({@code worldwalking/ShopDoor}): the other way round from now on. */
    public static String knowsDoor(ServerPlayer p) {
        boolean now = !ShopDoor.knows(p);
        ShopDoor.teach(p, now);
        String who = p.getGameProfile().getName();
        return now ? who + " knows what Hiro's hilt opens." + (NewPowers.wields(p, NewPowers.WORLDWALKING) ? "" : " It only turns for them with Worldwalking awake.")
                : who + " has never heard of the shop's door. Peter tells them the next time they are in his shop with Worldwalking awake.";
    }

    /** The one hilt there is, to {@code p}: whoever had it, hasn't. */
    public static String hilt(ServerPlayer p) {
        if (Hilt.has(p)) return p.getGameProfile().getName() + " has the hilt already.";
        Hilt.hand(p);
        return p.getGameProfile().getName() + " has the hilt. Any other there was is gone.";
    }

    public static String shutDoor(ServerPlayer p) { return p.getGameProfile().getName() + (ShopDoor.shut(p) ? "'s door to the shop is shut." : " has no door to the shop standing."); }

    /** Lets old powers be given to those who crossed, or bars them again. */
    public static String oldPowers(MinecraftServer server, boolean allowed) {
        NewWorldData.get(server).oldPowers(allowed);
        return allowed ? "Old powers may now be given to those who crossed (for testing)." : "Those who crossed can't be given old powers again.";
    }

    /**
     * Undoes {@code p}'s crossing: their ender chest and what the fall burned given back, the power they left given back if nobody holds it now
     * (with the Mastery they had), the record forgotten, and they are put at the old world's spawn.
     */
    public static String undo(ServerPlayer p) {
        NewWorldData data = NewWorldData.get(p.getServer());
        NewWorldData.Crossed c = data.crossed(p.getUUID());
        if (c == null) return p.getGameProfile().getName() + " hasn't crossed.";
        p.getEnderChestInventory().fromTag(c.enderChest(), p.registryAccess());
        Landfall.end(p);
        data.forget(p.getUUID());
        // Nor does the black hole come for them again as one who opened the End: the console has the last word.
        com.jayptucker.heroesevolved.endportal.PortalPact.get(p.getServer()).forget(p.getUUID());
        Grime.clean(p);
        // The shards a console's crossing gave them (no last cut: Hiro's sword is still whole).
        if (com.jayptucker.heroesevolved.worldwalking.Bearer.is(p) && !com.jayptucker.heroesevolved.time.TimeCrack.cracked(p.getServer())) com.jayptucker.heroesevolved.worldwalking.Bearer.undone(p);
        com.jayptucker.heroesevolved.newpower.Sleepers.undone(p);
        com.jayptucker.heroesevolved.reborn.Reborn.undone(p.getServer(), p.getUUID());
        String power = "";
        if (c.power() != null) {
            if (PlayerAbilityService.replaceWithAbility(p, c.power())) {
                p.setData(ModDataAttachments.PLAYER_PROGRESSION, new PlayerProgressionData(c.mastery()));
                PlayerPowerSyncService.sync(p);
                power = ", " + c.power().getPath() + " back";
            } else power = ", but " + c.power().getPath() + " is held by someone else now (Player page, Give awake can let both have it)";
        }
        ServerLevel overworld = p.getServer().overworld();
        DimensionTransition to = new DimensionTransition(overworld, p, DimensionTransition.DO_NOTHING);
        NewWorld.moving(p, () -> { p.changeDimension(to); if (p.level() == overworld) p.absMoveTo(to.pos().x, to.pos().y, to.pos().z); });
        int burnt = Burning.restore(p, c.burnt());
        HeroesEvolved.LOGGER.info("The console undoes {}'s crossing", p.getGameProfile().getName());
        return p.getGameProfile().getName() + "'s crossing is undone: ender chest back" + (burnt > 0 ? ", with " + burnt + " stacks the fall burned" : "") + power + ", at the old world's spawn.";
    }
}
