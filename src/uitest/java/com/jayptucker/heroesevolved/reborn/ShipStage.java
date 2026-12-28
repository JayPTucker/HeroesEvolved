package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.dungeon.DungeonAdmin;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.Freighter;
import com.jayptucker.heroesevolved.dungeon.FreighterGeometry;
import com.jayptucker.heroesevolved.dungeon.FreighterRooms;
import com.jayptucker.heroesevolved.dungeon.NavigatorEntity;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/** For {@code town/FirstTownPreview}'s {@code -Ponly=ship}: the story at the Halcyon Drift, moved along as two players would, where she really lies. */
public final class ShipStage {
    private ShipStage() {}
    private static Run run() { return Dungeons.run(Freighter.NAME); }

    public static void power(ServerPlayer p, ResourceLocation power) { p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(power)); }
    /** On the way to her with Aurora, and nobody else yet. */
    public static void start(ServerPlayer p) {
        RebornAdmin.to(p.server, Beat.TRACKER);
        power(p, NewPowers.AURORA);
        PreviewQuiet.report("SHIP " + DungeonAdmin.goNow(p, Dungeons.ALL.getFirst()));
    }
    /** Past Tomas: the dark across her door is open. */
    public static void aboard(ServerPlayer p) { PreviewQuiet.report("SHIP " + RebornAdmin.to(p.server, Beat.ABOARD)); }
    /** Back to where nobody has met Tomas: whoever is put at her door has, and then her wall counts as torn. */
    public static void unmet(ServerPlayer p) { RebornAdmin.to(p.server, Beat.TRACKER); }
    public static boolean out(ServerPlayer p) { return run() != null && Ship.off(run(), p.position()) > Ship.KEEP; }
    /** A point of the ship's own drawing, in the world. */
    public static Vec3 at(double x, double y, double z) { return run().world(x, y, z); }
    public static Vec3 in(Vec3 at) { return at(at.x, at.y, at.z); }
    /** Stands {@code p} at a point of her drawing; outside her, on the ground there, never in it. */
    public static void put(ServerPlayer p, double x, double y, double z, float yaw) {
        Vec3 at = at(x, y, z), on = x < 0 ? com.jayptucker.heroesevolved.nights.NightGround.at(run().level, at.x, at.z, at.y) : null;
        if (on != null) at = on;
        p.teleportTo(p.serverLevel(), at.x, at.y, at.z, yaw, 0); p.moveTo(at.x, at.y, at.z, yaw, 0); p.setYHeadRot(yaw);
        // (Past her gates or not: the ship would put them back at her door.)
        Dungeons.rightly(p, at);
    }

    public static boolean tomas() { return Ship.tomas() != null && Ship.tomas().act() == EndbornEntity.Act.SIT; }
    public static Vec3 him(double far, double up, double side) {
        EndbornEntity e = Ship.tomas();
        if (e == null) return at(-6, 5, 11.5);
        Vec3 f = Vec3.directionFromRotation(0, e.getYRot());
        return e.position().add(f.scale(far)).add(new Vec3(-f.z, 0, f.x).scale(side)).add(0, up, 0);
    }
    private static int waited;
    public static boolean talking(ServerPlayer p) {
        if (Dialogue.of(p) != null) { waited = 0; return true; }
        if (++waited % 200 == 0) {
            EndbornEntity e = Ship.tomas();
            PreviewQuiet.report("SHIP nobody talks yet: " + (e == null ? "no Tomas" : e.act() + " " + Math.round(e.distanceTo(p)) + " blocks off") + ", " + Reborn.beat(p.server) + ", " + (p.isAlive() ? "alive" : "DEAD") + ", hour " + com.jayptucker.heroesevolved.nights.Nights.hour(p.serverLevel())
                    + ", there: " + p.serverLevel().players().stream().map(q -> q.getGameProfile().getName() + (q.isAlive() ? "" : " DEAD") + (q.isSpectator() ? " spectating" : "") + " at " + q.position() + " " + Math.round(Ship.off(run(), q.position())) + " off with " + q.getData(ModDataAttachments.PLAYER_ABILITIES).assignedPower().map(a -> a.getKey().getPath()).orElse("nothing")).toList()
                    + " of " + p.serverLevel().players().size());
        }
        return false;
    }
    /** One thing said or picked; true once it is over. */
    public static boolean say(ServerPlayer p, String... wants) {
        Dialogue.Talk talk = Dialogue.of(p);
        if (talk == null) return true;
        if (!talk.asking()) { Dialogue.advance(talk.player); return false; }
        List<String> replies = Dialogue.replies(talk);
        for (String want : wants) for (int i = 0; i < replies.size(); i++) if (replies.get(i).startsWith(want)) { Dialogue.choose(talk.player, i); return false; }
        Dialogue.choose(talk.player, 0);
        return false;
    }
    /** On until somebody says {@code start}. */
    public static boolean until(ServerPlayer p, String start, String... wants) {
        for (int i = 0; i < 60; i++) {
            Dialogue.Talk talk = Dialogue.of(p);
            if (talk != null && talk.line().startsWith(start)) return true;
            if (say(p, wants)) break;
        }
        PreviewQuiet.report("FIRST_TOWN FAIL nobody at the ship said \"" + start + "\"");
        return true;
    }
    public static boolean opening(ServerPlayer p) { return Ship.tomas() != null && Ship.tomas().act() == EndbornEntity.Act.PART; }
    public static boolean open(ServerPlayer p) { return !Ship.shut(p.server); }

    /** Every room before her last is won. */
    public static void won(ServerPlayer p) { FreighterRooms.won(run(), FreighterGeometry.AFTER); }
    public static void mark(ServerPlayer p, int i) { Vec3 m = ShipGeometry.mark(i); put(p, m.x, m.y, m.z, -90); }
    public static int film() { return ColdRoom.playing() ? 1 : 0; }
    public static NavigatorEntity her() { return FreighterRooms.keeper(run()); }
    /** The two of them take hands in front of her, for real: it gathers, goes blue and burns its way down the hold. */
    public static void trueBlue(ServerPlayer aurora, ServerPlayer sunborn) {
        Vec3 m = ShipGeometry.mark(0);
        put(aurora, m.x + 1.5, m.y, 10.7, -90);
        put(sunborn, m.x + 1.5, m.y, 12.3, -90);
        aim(aurora);
        var pair = com.jayptucker.heroesevolved.combo.TrueBlue.match(aurora, sunborn);
        PreviewQuiet.check("SHIP_BLUE_PAIR", pair != null, "The ship teaches the two of them True Blue");
        if (pair != null) com.jayptucker.heroesevolved.combo.TrueBlue.start(pair);
    }
    public static void aim(ServerPlayer aurora) {
        if (her() == null) return;
        Vec3 to = her().position().add(0, 1.4, 0).subtract(aurora.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
        Vec3 at = aurora.position();
        aurora.teleportTo(aurora.serverLevel(), at.x, at.y, at.z, yaw, pitch);
        aurora.setYHeadRot(yaw);
    }
    public static void burst() { PreviewQuiet.check("SHIP_BLUE", her() != null && her().coilsLit() == 0, "True Blue bursts her coils"); }
    public static void beat(ServerPlayer p) { her().hurt(p.damageSources().genericKill(), 1); }
    public static boolean glass(ServerPlayer p) { return Reborn.at(p.server, Beat.GLASS); }

    public static Vec3 pod(int i, double out, double up, double along) { Vec3 at = ShipGeometry.before(i, out); return at(at.x + along, at.y + up, at.z); }
    /** Which way somebody looks to face pod {@code i}'s glass. */
    public static float facing(int i) { return ShipGeometry.podYaw(i) + 180; }
    public static void before(ServerPlayer p, int i) { Vec3 at = ShipGeometry.before(i, 1.2); put(p, at.x, at.y, at.z, ShipGeometry.podYaw(i) + 180); }
    public static void hands(ServerPlayer p, int i) {
        BlockPos c = ShipGeometry.podCell(i), pod = run().world(c.getX(), c.getY(), c.getZ());
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, pod, new BlockHitResult(Vec3.atCenterOf(pod), Direction.SOUTH, pod, false)));
    }
    public static int freed(ServerPlayer p) { return ColdRoom.freed(RebornData.get(p.server)); }
    private static int seen = -1, last;
    /** The last one opened. */
    public static int last() { return last; }
    /** The next pod to fold away. */
    public static int next(ServerPlayer p) { List<Integer> left = ColdRoom.left(RebornData.get(p.server)); return left.isEmpty() ? 0 : left.getFirst(); }
    /** True on the tick after another has gone. */
    public static boolean folded(ServerPlayer p) {
        int left = ColdRoom.left(RebornData.get(p.server)).size();
        boolean gone = seen >= 0 && left < seen;
        seen = gone ? -1 : left;
        return gone;
    }
    /** The next of them out, by a power. */
    public static void free(ServerPlayer p) { last = next(p); before(p, last); ColdRoom.power(p); ColdRoom.power(p); }
    public static void pass(ServerPlayer p) {
        PreviewQuiet.check("SHIP", Reborn.at(p.server, Beat.FAR), "They know where she is: " + Reborn.beat(p.server));
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(ModItems.SURVEY_PASS.get())) {
            var stack = p.getInventory().removeItemNoUpdate(i);
            p.getInventory().setItem(p.getInventory().selected, stack);
            return;
        }
        RebornAdmin.start(p.server, p, 19);
    }
}
