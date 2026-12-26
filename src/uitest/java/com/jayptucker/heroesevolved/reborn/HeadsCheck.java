package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.client.reborn.GirdersFilm;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.BladeWounds;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.LandFirst;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldAdmin;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;

/**
 * For {@code uitest/MultiplayerCheckServer}'s {@code -PcheckOnly=heads} (two players): what each of them sees of the other in a
 * film. "NO!" plays for the two of them in the real street; the companion moves its mouse all through the first of it, skips it,
 * and walks off looking round. On the lead's screen it has to stand on its mark and look where the film has it look, and until it
 * skips so has the lead on the companion's.
 */
public final class HeadsCheck {
    private HeadsCheck() {}

    // ------------------------------------------------------------------ on the server

    private static int step, ticks;

    /** One tick of it; true once it is over. */
    public static boolean tick(ServerPlayer lead, List<ServerPlayer> others, Consumer<String> line, Consumer<String> fail) {
        MinecraftServer server = lead.server;
        if (others.isEmpty()) { fail.accept("heads needs a companion (-PcheckPlayers=2)"); return true; }
        if (ticks++ > 2_400) { fail.accept("heads: step " + step + " never ended, at " + Reborn.beat(server) + " in " + lead.level().dimension().location()); return true; }
        List<ServerPlayer> both = List.of(lead, others.getFirst());
        ServerLevel world = NewWorld.world(server);
        switch (step) {
            case 0 -> {
                for (ServerPlayer p : both) {
                    p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
                    line.accept(NewWorldAdmin.cross(p));
                }
                next();
            }
            case 1 -> {
                if (!both.stream().allMatch(NewWorld::crossed)) return false;
                if (ticks % 20 == 0 && both.stream().anyMatch(Landfall::falling)) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "heroesevolved newworld land");
                if (both.stream().noneMatch(p -> Landfall.falling(p) || p.level() != world) && Reborn.on(server) && ticks > 40) next();
            }
            case 2 -> {
                // (Put on land that isn't made, they stop the server until it is, and are timed out.)
                if (FirstTown.plan(world) == null || !LandFirst.made(world, List.of(spot(world, "lily_waits"), spot(world, "girders_player")), 48)) return false;
                RebornAdmin.to(server, Beat.TOUR);
                server.overworld().setDayTime(3_000);
                for (ServerPlayer p : both) {
                    p.setGameMode(GameType.SURVIVAL);
                    BladeWounds.over(p);
                    p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1_000_000, 4, false, false, false));
                    // She is only about while there is somebody near his door.
                    stand(p, "lily_waits", "table_lily");
                }
                next();
            }
            case 3 -> {
                if (ticks < 40 || !RebornStage.toTheGirders(lead)) return false;
                for (ServerPlayer p : both) stand(p, "girders_player", "girders_lily");
                line.accept("heads: they stand by the picture house, " + lead.getGameProfile().getName() + " to run");
                next();
            }
            case 4 -> {
                if (ticks < 120) return false;
                // (It may have begun by itself: they are both there.)
                if (Girders.ticks() < 0) Girders.play(world, PictureHouse.spot(world), Lily.actor(), both);
                next();
            }
            case 5 -> { if (Girders.ticks() < 0) { line.accept("heads: the film has played"); next(); } }
            case 6 -> { return ticks > 30; }
            default -> { return true; }
        }
        return false;
    }
    private static void stand(ServerPlayer p, String at, String look) {
        ServerLevel world = NewWorld.world(p.server);
        Gathering.put(p, world, Vec3.atBottomCenterOf(spot(world, at)), Vec3.atBottomCenterOf(spot(world, look)));
    }
    private static BlockPos spot(ServerLevel world, String marker) { return FirstTown.marked(world, marker).getFirst(); }
    private static void next() { step++; ticks = 0; }

    // ------------------------------------------------------------------ on a client

    /** The companion's mouse is on the move from here, it holds Sneak from here, and wanders off from here. */
    private static final int MOUSE = 60, SKIPS = GirdersGeometry.ROPE + 54, GOES = GirdersGeometry.ROPE + 78;
    /** The other one's head is looked at from here: everybody has been looking up for a while. */
    private static final int LOOKED = GirdersGeometry.LOOK + 6;

    private static int counted, off, last = -1;
    private static float worstHead, worstNeck, worstPitch;
    private static double worstAway, worstMark;
    private static Vec3 spot, from;
    private static int clock;

    /** One tick of it on a client; the name for a photograph, or null. */
    public static String watch(Minecraft mc, boolean companion) {
        int t = (int) GirdersFilm.clock(0);
        if (t < 0 || GirdersFilm.falling(0) == null && t > GirdersGeometry.ROPE || mc.player == null) return null;
        clock = t;
        if (companion) hands(mc, t);
        else if (t % 10 == 6 && t >= GirdersGeometry.RUN && t < GirdersGeometry.OUT + 10 && spot != null && t != last) System.out.printf("HEADS t=%d the runner is %.1f blocks from where they stood%n", t, mc.player.position().subtract(from).horizontalDistance());
        boolean plays = GirdersFilm.playing();
        // Whoever is on this screen besides its own player.
        Player other = mc.level.players().stream().filter(p -> p != mc.player && !p.isSpectator()).findFirst().orElse(null);
        if (!plays || other == null || t == last) return null;
        last = t;
        // (A slow machine may skip a tick.)
        if (spot == null && t >= 30 && t < 60) { spot = other.position(); from = mc.player.position(); }
        var street = GirdersFilm.falling(0);
        if (street != null && t < GirdersGeometry.RUN) worstMark = Math.max(worstMark, Marks.off(mc, other, street, companion, t));
        // (The runner looks away from it before the others do, and then runs.)
        if (street != null && spot != null && t >= LOOKED && t < (companion ? GirdersGeometry.NO - 6 : GirdersGeometry.IRON)) {
            Vec3 iron = GirdersGeometry.LOAD.add(0, -GirdersGeometry.drop(t), 0), way = street.at(iron.x, iron.y, iron.z).subtract(other.getEyePosition());
            float yaw = (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG), pitch = (float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
            float head = Math.abs(Mth.wrapDegrees(other.yHeadRot - yaw)), neck = Math.abs(Mth.wrapDegrees(other.yHeadRot - other.yBodyRot)), nod = t >= GirdersGeometry.FACES && t <= GirdersGeometry.SLOW + 4 ? 0 : Math.abs(other.getXRot() - pitch);
            double away = other.position().subtract(spot).horizontalDistance();
            counted++;
            if (head > 15 || nod > 20 || away > .6) off++;
            worstHead = Math.max(worstHead, head);
            worstNeck = Math.max(worstNeck, neck);
            worstPitch = Math.max(worstPitch, nod);
            worstAway = Math.max(worstAway, away);
            if (t % 10 == 0) System.out.printf("HEADS t=%d %s: head %.0f off what it looks at, up %.0f off, body %.0f from head, %.2f from its mark%n", t, other.getGameProfile().getName(), head, nod, neck, away);
        }
        for (int at : companion ? new int[] {30, 42} : new int[] {30, 42, 66, 102, 132}) if (t == GirdersGeometry.ROPE + at) return "multiplayer-heads-rope" + at + ".png";
        return null;
    }

    /** (Apart from the rest, which the server loads too: it has no player of its own.) */
    private static final class Marks {
        /** How far the two of them are off the marks the film gives them, on this screen: the worse of the two. */
        static double off(Minecraft mc, Player other, PictureHouse.Spot street, boolean companion, int t) {
            Vec3 mine = mc.player.position(), theirs = other.position(), one = GirdersGeometry.mark(0), two = GirdersGeometry.mark(1);
            double first = street.at(one.x, one.y, one.z).subtract(companion ? theirs : mine).horizontalDistance(), second = street.at(two.x, two.y, two.z).subtract(companion ? mine : theirs).horizontalDistance();
            if (t % 10 == 0) System.out.printf("HEADS t=%d marks: the runner %.2f off, the one beside them %.2f%n", t, first, second);
            return Math.max(first, second);
        }
    }

    /** The companion's hands: on the mouse, then on Sneak, and then off it goes. */
    private static void hands(Minecraft mc, int t) {
        if (t >= MOUSE && t < GirdersGeometry.END - 8 && !(t >= SKIPS && t < GOES)) mouse(mc, t);
        mc.options.keyShift.setDown(t >= SKIPS && t < GOES);
        mc.options.keyUp.setDown(t >= GOES + 6 && t < GOES + 30);
    }
    /** As the hand on it would (GLFW's own word never comes in a window nobody touches). */
    private static void mouse(Minecraft mc, int t) {
        try {
            var dx = MouseHandler.class.getDeclaredField("accumulatedDX");
            var dy = MouseHandler.class.getDeclaredField("accumulatedDY");
            var turn = MouseHandler.class.getDeclaredMethod("turnPlayer", double.class);
            dx.setAccessible(true);
            dy.setAccessible(true);
            turn.setAccessible(true);
            dx.setDouble(mc.mouseHandler, t % 60 < 40 ? 60 : -40);
            dy.setDouble(mc.mouseHandler, t % 30 < 15 ? 30 : -26);
            turn.invoke(mc.mouseHandler, .05);
            dx.setDouble(mc.mouseHandler, 0);
            dy.setDouble(mc.mouseHandler, 0);
        } catch (ReflectiveOperationException e) { PreviewQuiet.report("MULTIPLAYER_CHECK heads FAIL the mouse couldn't be moved: " + e); }
    }

    public static void verdict() {
        PreviewQuiet.check("MULTIPLAYER_CHECK heads", counted > 20 && off * 20 < counted && worstMark < .4, String.format("the other one looked where the film has them look, on their mark, on this screen: %d of %d ticks off it; head at most %.0f, eyes %.0f, neck %.0f degrees, %.2f blocks away; either at most %.2f off the film's own mark (last seen at %d)",
                off, counted, worstHead, worstPitch, worstNeck, worstAway, worstMark, clock));
    }
}
