package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.dungeon.DungeonAdmin;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.dungeon.Tunnel;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.uitest.FilmRoll;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The Signalman's fight as four players fight it, the seven carried out, and "Nine-fifteen", filmed in one go in a tunnel that stands in the new
 * world ({@link FilmRoll}): {@code ./gradlew runClient --init-script tools/signal-film.init.gradle}. The rules and what he does are the game's own; who
 * runs where, and when he begins what, is written down here. Places are the tunnel's own cells (into the hill, up from the floor, and across), as in
 * {@link TunnelGeometry}; times are ticks from the start of a scene.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SignalFilm {
    /** Which scenes to film, in their own order. */
    private static final String ONLY = System.getProperty("heroes.preview.signalfilm.only", "");
    private static final int SHIFT = 0, SUN = 1, AURORA = 2, WALKER = 3;
    private static final ResourceLocation[] POWERS = {NewPowers.REDSHIFT, NewPowers.SUNBORN, NewPowers.AURORA, NewPowers.WORLDWALKING};

    /** One of the four: where they are going and how fast, and whether they are in the air. */
    private static final class Fighter {
        final ServerPlayer p;
        Vec3 to;
        double speed = .25;
        Vec3 fly;
        /** Where they go once they are there. */
        final java.util.ArrayDeque<Vec3> then = new java.util.ArrayDeque<>();
        boolean low;
        Fighter(ServerPlayer p) { this.p = p; to = p.position(); }
    }
    /** Where the camera goes in a scene: from one place and one thing looked at to another. */
    private record Lens(int from, int to, Vec3 eye, Vec3 at, Vec3 eyeTo, Vec3 atTo) {}
    private static final class Scene {
        final String name;
        final int length;
        final TreeMap<Integer, List<Runnable>> acts = new TreeMap<>();
        final List<Lens> lenses = new ArrayList<>();
        int began;
        Scene(String name, int length) { this.name = name; this.length = length; }
        Scene at(int tick, Runnable act) { acts.computeIfAbsent(tick, k -> new ArrayList<>()).add(act); return this; }
        /** From {@code from} to {@code to}: eye, looked at, and the two at the end of it (east, up, south). */
        Scene lens(int from, int to, double... v) {
            lenses.add(new Lens(from, to, new Vec3(v[0], v[1], v[2]), new Vec3(v[3], v[4], v[5]), new Vec3(v[6], v[7], v[8]), new Vec3(v[9], v[10], v[11])));
            return this;
        }
    }

    private static final List<Scene> SCENES = new ArrayList<>();
    private static final List<Fighter> FOUR = new ArrayList<>();
    private static ServerLevel level;
    private static volatile Run run;
    private static boolean started, ended;
    private static int ticks, age, wait;
    private static volatile int state;   // 0 not there yet, 1 built, 2 set up, 3 about to, 4 rolling
    /** Ticks of the server since the film began. */
    private static volatile int clock = -1;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.signalfilm"); }
    private static final double MZ = TunnelGeometry.MZ;
    private static Vec3 spot(double x, double up, double z) { return run.world(x, TunnelGeometry.FEET + up, z); }
    private static float yaw(Vec3 from, Vec3 to) { return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z)); }
    private static SignalFight fight() { return SignalFight.of(run); }
    private static SignalmanEntity him() { return fight() == null ? null : fight().him(); }
    private static void warn(String what) { PreviewQuiet.report("SIGNALFILM WARN " + what + " at " + clock); }

    // ------------------------------------------------------------------
    // What they do
    // ------------------------------------------------------------------

    private static Runnable stand(int who, double x, double z) { return () -> { Fighter f = FOUR.get(who); Vec3 at = spot(x, 0, z); f.p.setPos(at); f.to = at; f.then.clear(); f.fly = null; f.low = false; f.p.setSprinting(false); f.p.setDeltaMovement(Vec3.ZERO); }; }
    /** To each of {@code xz}, one after another. */
    private static Runnable run(int who, double speed, double... xz) {
        return () -> {
            Fighter f = FOUR.get(who);
            f.then.clear();
            for (int i = 0; i < xz.length; i += 2) f.then.add(spot(xz[i], 0, xz[i + 1]));
            f.to = f.then.poll();
            f.speed = speed;
            f.p.setSprinting(speed > .2);
        };
    }
    private static Runnable jump(int who) { return () -> FOUR.get(who).fly = new Vec3(0, .46, 0); }
    private static Runnable low(int who, boolean on) { return () -> { FOUR.get(who).low = on; FOUR.get(who).p.setShiftKeyDown(on); FOUR.get(who).p.setPose(on ? net.minecraft.world.entity.Pose.CROUCHING : net.minecraft.world.entity.Pose.STANDING); }; }
    private static Runnable hit(int who, float much) { return () -> { ServerPlayer p = FOUR.get(who).p; p.swing(InteractionHand.MAIN_HAND, true); if (him() != null) { him().invulnerableTime = 0; him().hurt(p.damageSources().playerAttack(p), much); } }; }
    private static Runnable shoots(int who) {
        return () -> {
            ServerPlayer p = FOUR.get(who).p;
            var arrow = new net.minecraft.world.entity.projectile.Arrow(level, p, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOW));
            Vec3 way = him().position().add(0, 2.4, 0).subtract(p.getEyePosition());
            arrow.shoot(way.x, way.y + way.horizontalDistance() * .06, way.z, 2.2F, 2);
            level.addFreshEntity(arrow);
            p.swing(InteractionHand.MAIN_HAND, true);
        };
    }
    private static Runnable cast(SignalAct act, int at) { return () -> { if (!fight().cast(act, FOUR.get(at).p)) warn(act + " wouldn't start"); }; }
    private static Runnable says(Aspect now) { return () -> fight().says(now); }
    private static Runnable him(double x, double z, float yaw) { return () -> { fight().says(Aspect.NONE); fight().stands(x, z, yaw); }; }
    private static Runnable part(int n) { return () -> { for (int i = 0; i < 400 && (fight().part() < n || fight().act() == SignalAct.TAKES || fight().act() == SignalAct.CRACKS); i++) { fight().onward(); fight().tick(); } }; }
    private static Runnable lever() { return () -> { SignalLever l = Tunnel.lever(run, 2); for (int i : new int[] {AURORA, SUN}) l.hold(FOUR.get(i).p); }; }
    /** What he says, on this screen: the fighters are told by the fight. */
    private static Runnable line(String words) {
        return () -> {
            ServerPlayer you = level.getServer().getPlayerList().getPlayers().getFirst();
            com.jayptucker.heroesevolved.story.dialogue.Speech.cut(List.of(you));
            com.jayptucker.heroesevolved.story.dialogue.Speech.voice(you, net.minecraft.network.chat.Component.translatable("entity.heroesevolved.signalman").withStyle(c -> c.withColor(0xFF6A44)), 62, net.minecraft.network.chat.Component.literal(words), false);
        };
    }
    private static void ending() {
        ServerPlayer you = level.getServer().getPlayerList().getPlayers().getFirst();
        // (What is seen is the mouth of it now, and it is a hundred blocks from the hall.)
        Vec3 near = spot(44, 4, MZ);
        you.teleportTo(level, near.x, near.y, near.z, 90, 10);
        com.jayptucker.heroesevolved.story.dialogue.Speech.cut(List.of(you));
        com.jayptucker.heroesevolved.reborn.NineFifteen.begin(run, FOUR.stream().map(f -> f.p).toList());
        com.jayptucker.heroesevolved.reborn.NineFifteen.shows(you);
        com.jayptucker.heroesevolved.reborn.RedLampStage.watches(you);
        filming = true;
    }
    private static boolean filming;

    // ------------------------------------------------------------------
    // The film
    // ------------------------------------------------------------------

    private static Scene scene(String name, int length) { Scene s = new Scene(name, length); if (ONLY.isEmpty() || List.of(ONLY.split(",")).contains(name)) SCENES.add(s); return s; }
    /** Out of the picture, up by the mouth of the hall. */
    private static void away(Scene s, int... who) { for (int i : who) s.at(0, stand(i, 102.5, MZ + i - 1.5)); }

    private static void script() {
        double N = TunnelGeometry.lineZ(0), S = TunnelGeometry.lineZ(1);
        // Along the train, as it hangs.
        Scene held = scene("train", 130).lens(0, 130, 153, 1.6, MZ - 7, 164, 3.2, MZ, 163, 1.9, MZ - 6.2, 161.4, 3.4, MZ - 1);
        away(held, SHIFT, SUN, AURORA, WALKER);
        held.at(0, him(128, MZ, 90));
        // On his line, with his hammer; and they are on it.
        scene("him", 124).at(0, him(121.4, N, 90)).at(0, stand(SHIFT, 110.4, MZ - 1.6)).at(0, stand(SUN, 109, MZ + 3.4)).at(0, stand(AURORA, 109.4, MZ - 4.4)).at(0, stand(WALKER, 107.6, MZ - .2))
                .at(20, line("You're on the line."))
                .at(40, run(SHIFT, .1, 112.4, MZ - 1.2)).at(46, run(SUN, .1, 113.6, MZ + 3.4)).at(50, run(AURORA, .1, 111.4, MZ - 4.4)).at(84, says(Aspect.RED))
                .lens(0, 124, 107.4, 1.5, MZ + 1.4, 119, 2.1, MZ - 1.4, 113.4, 1.3, MZ + 1.2, 121.4, 2.4, MZ - 2.6);
        // On red nothing arrives: not what they throw, and not what they were a step ago. And then all of it does.
        scene("red", 170).at(0, him(125, MZ, 90)).at(0, stand(SHIFT, 113.6, MZ + 1.6)).at(0, stand(SUN, 113, MZ - 4)).at(0, stand(AURORA, 111.6, MZ - .4)).at(0, stand(WALKER, 112.4, MZ + 3))
                .at(4, says(Aspect.RED)).at(16, line("Nine-fourteen. And a second. It's always been nine-fourteen and a second."))
                .at(18, run(SHIFT, .34, 117.4, MZ - 3.2, 121.4, MZ - 1.4)).at(22, shoots(AURORA)).at(28, shoots(SUN)).at(34, shoots(AURORA)).at(42, shoots(SUN)).at(48, shoots(AURORA)).at(30, run(WALKER, .3, 117.4, MZ + 3, 121.8, MZ + 1.6))
                .at(66, hit(SHIFT, 9)).at(70, hit(WALKER, 8)).at(78, hit(SHIFT, 9)).at(82, hit(WALKER, 8)).at(90, hit(SHIFT, 9)).at(94, hit(WALKER, 8)).at(98, run(SHIFT, .34, 121.6, MZ - 5)).at(100, run(WALKER, .32, 117.6, MZ + 4.6))
                .at(128, says(Aspect.CLEAR))
                .lens(0, 90, 112.6, 2.6, MZ + 5.2, 121.4, 1.6, MZ - .6, 115.4, 2, MZ + 4.8, 123, 1.8, MZ).lens(90, 170, 116.4, 3, MZ - 5.2, 122, 1.4, MZ + .8, 117.4, 2.4, MZ - 4.6, 123, 1.6, MZ + .4);
        // Three taps, that haven't landed.
        scene("taps", 170).at(0, him(121, MZ, 90)).at(0, stand(SHIFT, 117.6, MZ + 3.4)).at(0, stand(SUN, 118, MZ - 2.6)).at(0, stand(AURORA, 113.4, MZ - 1.4)).at(0, stand(WALKER, 107, MZ - 2.6))
                .at(2, says(Aspect.RED)).at(16, cast(SignalAct.TAP, SHIFT)).at(44, cast(SignalAct.TAP, SUN)).at(72, cast(SignalAct.TAP, AURORA))
                .at(108, run(SHIFT, .3, 117.2, MZ + 5.6)).at(112, run(AURORA, .3, 110.2, MZ - 3.4)).at(114, run(SUN, .3, 115.4, MZ - 6))
                .at(136, says(Aspect.CLEAR))
                .lens(0, 170, 111.2, 2.2, MZ + 5.2, 118, 1.8, MZ - .6, 112.4, 1.9, MZ + 4.8, 117.4, 1.6, MZ - .8);
        // Level, and get your head down; low, and jump. And he has gone round too far.
        scene("neck", 200).at(0, him(118, MZ, 90)).at(0, stand(SHIFT, 115.2, MZ - 1)).at(0, stand(SUN, 116.4, MZ - 3)).at(0, stand(AURORA, 108, MZ - 3)).at(0, stand(WALKER, 107, MZ + 1))
                .at(4, cast(SignalAct.NECK, SHIFT)).at(22, low(SHIFT, true)).at(24, low(SUN, true)).at(62, low(SHIFT, false)).at(62, low(SUN, false))
                .at(72, cast(SignalAct.KNEE, SHIFT)).at(101, () -> { jump(SHIFT).run(); jump(SUN).run(); })
                .at(134, run(SHIFT, .3, 116.2, MZ - .6)).at(134, run(SUN, .3, 117.4, MZ - 1.8)).at(144, hit(SHIFT, 9)).at(150, hit(SUN, 9)).at(158, hit(SHIFT, 9)).at(166, hit(SUN, 9))
                .lens(0, 200, 112.4, 1.7, MZ + 4.2, 117.4, 1.5, MZ - .8, 112.9, 1.5, MZ + 3.6, 117.4, 1.5, MZ - .8);
        // The points. What is due comes down his line, and not theirs.
        scene("points", 230).at(0, him(124, S, 90)).at(0, () -> { Vec3 l = Tunnel.lever(run, 2).position().subtract(Vec3.atLowerCornerOf(run.corner)); double in = Math.signum(MZ - l.z); stand(AURORA, l.x - 1, l.z + in).run(); stand(SUN, l.x + 1, l.z + in).run(); })
                .at(0, stand(SHIFT, 113, MZ + 1)).at(0, stand(WALKER, 111, MZ - 2)).at(0, () -> fight().trainDue(0)).at(4, says(Aspect.RED))
                .at(120, says(Aspect.CLEAR)).at(132, line("That's not the right road. That's not the—"))
                .at(158, run(SHIFT, .36, 122, S - 1.2)).at(160, run(WALKER, .34, 122.6, S + 1.6)).at(182, hit(SHIFT, 9)).at(188, hit(WALKER, 9)).at(196, hit(SHIFT, 9)).at(204, hit(WALKER, 9)).at(212, hit(SHIFT, 9))
                .lens(0, 60, 112, 2.4, MZ + 5.2, 117.6, 1.4, MZ - 6, 113, 2.2, MZ + 5, 119.6, 1.6, MZ - 3).lens(60, 230, 114.4, 2.6, MZ - 5.4, 128, 1.9, MZ + 1.8, 115.6, 2.2, MZ - 4.6, 125, 1.4, MZ + 2.4);
        for (int t = 26; t < 120; t += 4) SCENES.getLast().at(t, SCENES.getLast().name.equals("points") ? lever() : () -> {});
        // The other arm.
        scene("arms", 150).at(0, him(126, MZ, 90)).at(0, stand(SHIFT, 116, MZ + 3)).at(0, stand(SUN, 114.4, MZ - 3)).at(0, stand(AURORA, 112, MZ)).at(0, stand(WALKER, 113, MZ + 5))
                .at(6, () -> fight().onward()).at(12, line("Both roads, then."))
                .lens(0, 150, 121.4, 1.9, MZ + 5, 126, 2.5, MZ - .2, 123.2, 1.6, MZ + 4.8, 126, 2.6, MZ);
        // The hall is cut in two.
        scene("halves", 210).at(0, part(2)).at(0, him(SignalGeometry.SEAM, MZ - 3.4, 0)).at(0, stand(SHIFT, 116.6, MZ + .8)).at(0, stand(SUN, 125.2, MZ + 1.4)).at(0, stand(AURORA, 118.2, MZ + 2.8)).at(0, stand(WALKER, 123.8, MZ + 3))
                .at(4, says(Aspect.WEST)).at(20, drops(SHIFT)).at(30, drops(AURORA)).at(38, drops(SUN)).at(44, run(SUN, .32, 127.4, MZ + 3)).at(50, run(SHIFT, .32, 118.2, MZ - 1.6)).at(56, run(AURORA, .3, 115.4, MZ + 3))
                .at(96, says(Aspect.EAST)).at(116, drops(WALKER)).at(126, drops(SUN)).at(134, drops(SHIFT)).at(140, run(SHIFT, .34, 115.6, MZ + 1)).at(146, run(WALKER, .32, 126, MZ + .6)).at(150, run(SUN, .32, 124.4, MZ + 3.4))
                .lens(0, 210, 119.8, 4.4, MZ + 6.2, 121, 1, MZ - .8, 122, 3.9, MZ + 6.2, 121, 1, MZ - .6);
        // It's going out; and every time his arm dips, all of it comes on.
        scene("cracks", 270).at(0, part(2)).at(0, him(128, MZ, 90)).at(0, stand(SHIFT, 116, MZ + 3)).at(0, stand(SUN, 114.4, MZ - 3)).at(0, stand(AURORA, 112, MZ)).at(0, stand(WALKER, 113, MZ + 5))
                .at(4, () -> fight().onward()).at(36, line("Leave it lit. Please leave it lit."))
                .at(100, says(Aspect.RED)).at(132, dips()).at(150, says(Aspect.RED)).at(176, dips()).at(196, says(Aspect.RED)).at(220, dips()).at(242, says(Aspect.RED))
                .lens(0, 100, 122, 2, MZ + 2.4, 128, 2.3, MZ, 123.4, 1.8, MZ + 1.8, 128, 2.4, MZ).lens(100, 270, 125.6, 2, MZ + 4, 133, 2.3, MZ - .6, 124.4, 1.6, MZ + 3.4, 132, 2.3, MZ - .4);
        // On one knee, and it is still up.
        scene("holds", 150).at(0, kneels(3)).at(0, stand(SHIFT, 123.4, MZ + 2)).at(0, stand(SUN, 122.2, MZ + .6)).at(0, stand(AURORA, 122.6, MZ - 4.4)).at(0, stand(WALKER, 121.6, MZ - 1.4))
                .at(14, () -> under(SUN, 1.6)).at(20, () -> under(AURORA, 3.4)).at(26, () -> under(WALKER, 2.5))
                .at(84, run(SHIFT, .7, 129, MZ + 3.6, 136, MZ + 5, 143, TunnelGeometry.CZ + 6.4, 151, TunnelGeometry.CZ + 6.4))
                .lens(0, 150, 119.8, 1.6, MZ - .4, 126, 1.8, MZ - 1, 121.2, 1.4, MZ - 1, 126.4, 1.8, MZ - 1.2);
        // Nell is the last of them.
        scene("nell", 68).at(0, () -> { ServerPlayer you = level.getServer().getPlayerList().getPlayers().getFirst(); Vec3 half = spot(94, 5, MZ); you.teleportTo(level, half.x, half.y, half.z, 90, 20); }).at(0, kneels(1)).at(0, () -> { under(SUN, 1.6); under(AURORA, 3.4); under(WALKER, 2.5); for (int i : new int[] {SUN, AURORA, WALKER}) FOUR.get(i).p.setPos(FOUR.get(i).to); })
                .at(0, stand(SHIFT, 153.6, TunnelGeometry.CZ + 5)).at(12, run(SHIFT, .45, 155.2, TunnelGeometry.CZ - 3.2)).at(46, run(SHIFT, .5, 153, TunnelGeometry.CZ + 4.6))
                .at(44, () -> { if (Integer.bitCount(fight().rescue().off()) < 7) warn("she is still aboard"); })
                .lens(0, 68, 159, 2.4, TunnelGeometry.CZ - 6, 156, 3.6, TunnelGeometry.CZ - 1.4, 158, 2, TunnelGeometry.CZ - 5.8, 154.8, 2.2, TunnelGeometry.CZ - 3);
        // All seven are out. He looks round, and lets it come down.
        scene("lets", SignalAct.LETS_GO.length + 2).at(0, kneels(0)).at(0, stand(SHIFT, 134, MZ + 4.6)).at(0, run(SHIFT, .5, 126.4, MZ + 3.8)).at(4, line("How fast are you?"))
                .at(12, run(SUN, .3, 121, MZ - 4.6)).at(14, run(AURORA, .3, 120, MZ - 5)).at(16, run(WALKER, .3, 119.4, MZ - 3))
                .lens(0, SignalAct.LETS_GO.length + 2, 120.6, 1.7, MZ + 2.6, 126, 1.9, MZ - .4, 121.8, 1.5, MZ + 1.8, 126.2, 1.9, MZ - .4);
        // (client/reborn/NineFifteenFilm has the camera.)
        scene("film", com.jayptucker.heroesevolved.reborn.NineFifteenGeometry.ENDS + (FilmRoll.LIVE ? 60 : 6)).at(0, SignalFilm::ending).lens(0, 500, 20, 2, MZ, 34, 2, MZ, 20, 2, MZ, 34, 2, MZ);
    }
    /** His arm dips, and the 9:14 comes on. */
    private static Runnable dips() { return () -> { if (!fight().dipsNow()) warn("his arm didn't dip"); }; }
    private static Runnable drops(int who) { return () -> fight().drops(FOUR.get(who).p); }
    /** He is on one knee, and all but {@code n} of the seven are out. */
    private static Runnable kneels(int n) {
        return () -> {
            part(3).run();
            if (fight() == null) return;
            if (fight().rescue() == null) { him(126, MZ, 90).run(); fight().onward(); fight().tick(); }
            if (fight().rescue() == null) warn("he isn't on his knee"); else fight().rescue().saves(n);
        };
    }
    /** Under his arm, {@code out} along it. */
    private static void under(int who, double out) {
        Vec3 a = him().position().add(new Vec3(-out, 0, 0).yRot((float) Math.toRadians(-him().facing(0))));
        Fighter f = FOUR.get(who);
        f.then.clear();
        f.to = ground(a);
        f.speed = .3;
    }

    // ------------------------------------------------------------------
    // Everybody's tick
    // ------------------------------------------------------------------

    private static Vec3 ground(Vec3 at) {
        var hit = level.clip(new ClipContext(at.add(0, 1.2, 0), at.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? at : new Vec3(at.x, hit.getLocation().y, at.z);
    }
    private static void moves(Fighter f) {
        ServerPlayer p = f.p;
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        // What threw them, throws them: nobody ticks them but this.
        Vec3 thrown = p.getDeltaMovement();
        if (thrown.lengthSqr() > .02) { f.fly = new Vec3(thrown.x, Math.max(.2, thrown.y), thrown.z); p.setDeltaMovement(Vec3.ZERO); f.to = p.position().add(thrown.x * 6, 0, thrown.z * 6); p.setSprinting(false); }
        Vec3 at = p.position(), next = at;
        if (f.fly != null) {
            next = at.add(f.fly);
            Vec3 in = next.subtract(Vec3.atLowerCornerOf(run.corner));
            next = run.world(Math.clamp(in.x, 101.6, 140), in.y, Math.clamp(in.z, MZ - 6.6, MZ + 6.6));
            f.fly = new Vec3(f.fly.x * .91, (f.fly.y - .08) * .98, f.fly.z * .91);
            Vec3 floor = ground(next);
            if (f.fly.y < 0 && next.y <= floor.y) { next = floor; f.fly = null; f.to = next; }
        } else {
            Vec3 way = f.to.subtract(at).multiply(1, 0, 1);
            double far = way.length();
            if (far > .05) next = ground(at.add(way.scale(Math.min(f.speed, far) / far)));
            else if (!f.then.isEmpty()) f.to = f.then.poll();
            else if (p.isSprinting()) p.setSprinting(false);
        }
        p.setOnGround(f.fly == null);
        p.setPos(next);
        Vec3 gone = next.subtract(at).multiply(1, 0, 1);
        if (gone.lengthSqr() > .01 && f.fly == null) { float yaw = yaw(at, next); p.setYRot(yaw); p.setYHeadRot(yaw); p.setYBodyRot(yaw); p.setXRot(0); }
        else if (him() != null) { p.lookAt(EntityAnchorArgument.Anchor.EYES, him().position().add(0, 2.6, 0)); p.setYHeadRot(p.getYRot()); p.setYBodyRot(p.getYRot()); }
        if (f.low) p.setPose(net.minecraft.world.entity.Pose.CROUCHING);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Pre e) {
        if (!on() || state != 4 || clock < 0) return;
        int now = clock;
        for (Scene s : SCENES) {
            int in = now - s.began;
            if (in < 0 || in >= s.length) continue;
            for (Runnable act : s.acts.getOrDefault(in, List.of())) try { act.run(); } catch (RuntimeException error) { warn(s.name + ": " + error); error.printStackTrace(); }
            if (in == 0) cut();
        }
        if (!filming) FOUR.forEach(SignalFilm::moves);
        if (filming && com.jayptucker.heroesevolved.reborn.NineFifteen.tick()) filming = false;
        clock = now + 1;
    }
    /** On the screen too everybody is where the new scene has them, and slides there from nowhere. */
    private static void cut() {
        record Put(int id, Vec3 at, float yaw) {}
        List<Put> all = new ArrayList<>();
        for (Fighter f : FOUR) { if (him() != null) f.p.lookAt(EntityAnchorArgument.Anchor.EYES, him().position().add(0, 2.6, 0)); all.add(new Put(f.p.getId(), f.p.position(), f.p.getYRot())); }
        if (him() != null) all.add(new Put(him().getId(), him().position(), him().getYRot()));
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.level == null) return;
            for (Put put : all) if (mc.level.getEntity(put.id) instanceof LivingEntity e) {
                e.lerpTo(put.at.x, put.at.y, put.at.z, put.yaw, 0, 1);
                e.moveTo(put.at.x, put.at.y, put.at.z, put.yaw, 0);
                e.setOldPosAndRot();
                e.hurtTime = 0;
                e.yBodyRot = e.yBodyRotO = e.yHeadRot = e.yHeadRotO = put.yaw;
            }
        });
    }
    @SubscribeEvent public static void hurt(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) {
        if (on() && e.getEntity() instanceof ServerPlayer) e.setAmount(Math.min(e.getAmount(), 4));
    }

    // ------------------------------------------------------------------
    // Getting there
    // ------------------------------------------------------------------

    private static void setUp(MinecraftServer server, UUID id) {
        ServerPlayer you = server.getPlayerList().getPlayer(id);
        String[] names = {"one", "two", "three", "four"};
        long[] looks = {2, 5, 4, 1};
        for (int i = 0; i < 4; i++) {
            Vec3 at = spot(106 + i, 0, MZ - 3 + 2 * i);
            ServerPlayer p = WorldwalkingPreviewLink.other(level, at, -90, names[i], POWERS[i], new UUID(0x5a5aL * (i + 3), looks[i] * 0x9E3779B97F4A7C15L));
            PlayerProgressionService.setPowerLevel(p, 30);
            PlayerEnergyService.restore(p, 9999);
            FOUR.add(new Fighter(p));
        }
        var board = server.getScoreboard();
        var team = board.addPlayerTeam("four");
        team.setNameTagVisibility(net.minecraft.world.scores.Team.Visibility.NEVER);
        for (Fighter f : FOUR) board.addPlayerToTeam(f.p.getScoreboardName(), team);
        you.setGameMode(GameType.SPECTATOR);
        script();
        int from = 0;
        for (Scene s : SCENES) { s.began = from; from += s.length; }
        FilmRoll.level(server);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.gamma().set(.5);
            mc.options.renderDistance().set(Integer.getInteger("heroes.preview.distance", 8));
            mc.options.fov().set(64);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FilmRoll.LIVE ? 1D : 0D);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set(FilmRoll.LIVE ? 1D : 0D); // (his ending has music: client/sound/SceneMusic)
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Signalfilm-" + System.currentTimeMillis(),
                    new LevelSettings("The Signalman's film", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || ended) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        age++;
        var server = mc.getSingleplayerServer();
        UUID id = mc.player.getUUID();
        if (age == 60) server.execute(() -> PreviewQuiet.guard("build", () -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(p);
            com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
            p.setGameMode(GameType.CREATIVE);
            p.removeAllEffects();
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            server.overworld().setDayTime(Long.getLong("heroes.preview.signalfilm.time", 6_000L));
            level = server.getLevel(NewWorld.WORLD);
            level.setWeatherParameters(24000, 0, false, false);
            p.teleportTo(level, .5, 160, .5, -90, 0);
            for (int i = 0; i < 6 && Dungeons.run(Tunnel.NAME) == null; i++) DungeonAdmin.goNow(p, Dungeons.byName(Tunnel.NAME));
            Run made = Dungeons.run(Tunnel.NAME);
            if (made == null) { PreviewQuiet.report("SIGNALFILM FAIL no tunnel"); return; }
            // The rooms before his are won.
            com.jayptucker.heroesevolved.dungeon.TunnelPreview.hall(made);
            run = made;
            p.setGameMode(GameType.SPECTATOR);
            Vec3 at = spot(136, 5, MZ);
            p.teleportTo(level, at.x, at.y, at.z, 90, 20);
            state = 1;
        }));
        if (state == 1 && age % 10 == 0) server.execute(() -> {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (!level.isPositionEntityTicking(BlockPos.containing(spot(128, 0, MZ)).offset(x * 16, 0, z * 16))) return;
            if (state == 1) { setUp(server, id); state = 2; }
        });
        if (state == 2 && !FOUR.isEmpty()) {
            mc.options.guiScale().set(2);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (wait == 40) server.execute(() -> { if (fight() == null) PreviewQuiet.report("SIGNALFILM FAIL no fight"); else { fight().stage(true); fight().wakes(); him(128, MZ, 90).run(); } });
            if (++wait == 160) FilmRoll.clock();
            if (wait == 200) { state = 3; server.execute(() -> { FilmRoll.level(server); clock = 0; state = 4; }); }
        }
        if (state == 4 && clock >= 0 && !FilmRoll.rolling()) FilmRoll.roll("SIGNALFILM");
        if (state == 4 && FilmRoll.rolling()) {
            Scene s = scene();
            if (s == null) { ended = true; FilmRoll.cut(); System.out.println("SIGNALFILM done"); PreviewQuiet.quit(); return; }
            FilmRoll.mark(s.name);
        }
    }
    private static double seconds() { return FilmRoll.rolling() ? FilmRoll.seconds() * 20 : 0; }
    /** The scene on the screen now, or null when it is over. */
    private static Scene scene() { double t = seconds(); for (Scene s : SCENES) if (t < s.began + s.length) return s; return null; }

    @SubscribeEvent public static void looks(RenderFrameEvent.Pre e) {
        if (!on() || state < 2 || SCENES.isEmpty()) return;
        // (The mouth of the tunnel is looked at before it begins: what nobody has looked at yet isn't built, and the ending opens on it.)
        if (!FilmRoll.rolling() && wait > 0 && wait < 90) { TempestCamera.fix(spot(20, 2, MZ + (wait % 30) * .1 - 1.5), spot(50 + wait % 30, 2 + wait / 45 * 3, MZ)); return; }
        Scene s = scene();
        if (s == null) return;
        // (A film of the game's own has its own.)
        if (com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing()) { TempestCamera.fix(null, null); return; }
        double in = Math.max(0, seconds() - s.began);
        Lens l = s.lenses.getLast();
        for (Lens each : s.lenses) if (in < each.to) { l = each; break; }
        double k = Math.clamp((in - l.from) / (l.to - l.from), 0, 1);
        // (Slow out of its first place and into its last, and never quite still.)
        k = k * .4 + .6 * k * k * (3 - 2 * k);
        Vec3 eye = l.eye.lerp(l.eyeTo, k), at = l.at.lerp(l.atTo, k), breath = new Vec3(.03 * Math.sin(in * .09), .025 * Math.sin(in * .13 + 1), .03 * Math.cos(in * .07));
        TempestCamera.fix(spot(eye.x, eye.y, eye.z).add(breath), spot(at.x, at.y, at.z));
    }
    @SubscribeEvent public static void render(RenderFrameEvent.Post e) { if (on() && state >= 2) FilmRoll.frame(); }
}
