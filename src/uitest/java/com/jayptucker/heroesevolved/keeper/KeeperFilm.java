package com.jayptucker.heroesevolved.keeper;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.dungeon.DungeonAdmin;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Lighthouse;
import com.jayptucker.heroesevolved.dungeon.LighthouseGeometry;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.sunborn.Daylight;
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
 * The keeper's fight as four players fight it, filmed in one go at the top of a lighthouse that stands in the new world ({@link FilmRoll}):
 * {@code ./gradlew runClient --init-script tools/keeper-film.init.gradle}. The rules, what he does and what his light touches are the
 * game's own; who runs where, and when he begins what, is written down here. Places are blocks from the middle of the lamp room (east,
 * and south), as in {@link KeeperGeometry} and the sketches; times are ticks from the start of a scene.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class KeeperFilm {
    /** Which scenes to film, in their own order. */
    private static final String ONLY = System.getProperty("heroes.preview.keeperfilm.only", "");
    private static final int SUN = 0, SHIFT = 1, WALKER = 2, HEAVY = 3;
    private static final ResourceLocation[] POWERS = {NewPowers.SUNBORN, NewPowers.REDSHIFT, NewPowers.WORLDWALKING, NewPowers.HEAVYWEIGHT};

    /** One of the four: where they are going and how fast, and whether they are in the air. */
    private static final class Fighter {
        final ServerPlayer p;
        Vec3 to;
        double speed = .25;
        Vec3 fly;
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

    private static boolean on() { return Boolean.getBoolean("heroes.preview.keeperfilm"); }
    private static Vec3 foot() { return run.world(LighthouseGeometry.MX, LighthouseGeometry.LAMP + 1., LighthouseGeometry.MZ); }
    private static Vec3 spot(double x, double up, double z) { return foot().add(x, up, z); }
    private static float yaw(Vec3 from, Vec3 to) { return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z)); }
    private static KeeperFight fight() { return KeeperFight.of(run); }
    private static KeeperEntity him() { return fight() == null ? null : fight().him(); }
    private static void warn(String what) { PreviewQuiet.report("KEEPERFILM WARN " + what + " at " + clock); }

    // ------------------------------------------------------------------
    // What they do
    // ------------------------------------------------------------------

    private static Runnable stand(int who, double x, double z) { return () -> { Fighter f = FOUR.get(who); Vec3 at = spot(x, 0, z); f.p.setPos(at); f.to = at; f.fly = null; f.p.setSprinting(false); f.p.setShiftKeyDown(false); f.p.setDeltaMovement(Vec3.ZERO); }; }
    private static Runnable run(int who, double x, double z, double speed) { return () -> { Fighter f = FOUR.get(who); f.to = spot(x, 0, z); f.speed = speed; f.p.setSprinting(speed > .2); }; }
    private static Runnable jump(int who) { return () -> FOUR.get(who).fly = new Vec3(0, .46, 0); }
    private static Runnable sneak(int who, boolean on) { return () -> { FOUR.get(who).p.setShiftKeyDown(on); FOUR.get(who).p.setPose(on ? net.minecraft.world.entity.Pose.CROUCHING : net.minecraft.world.entity.Pose.STANDING); }; }
    private static Runnable hit(int who, float much) { return () -> { ServerPlayer p = FOUR.get(who).p; p.swing(InteractionHand.MAIN_HAND, true); if (him() != null) him().hurt(p.damageSources().playerAttack(p), much); }; }
    private static Runnable cast(KeeperAct act, int at) { return () -> { if (!fight().cast(act, FOUR.get(at).p)) warn(act + " wouldn't start"); }; }
    /** He stands at {@code x, z}, turned to the middle, and the lamp looks {@code lamp} and turns {@code turns} a tick. */
    private static Runnable him(double x, double z, double lamp, double turns) { return () -> { Vec3 at = spot(x, 0, z); fight().stands(at, KeeperGeometry.angle(at, foot()), lamp, turns); }; }
    private static Runnable part(int n) { return () -> { while (fight().part() < n) { fight().nextPart(); KeeperFilm.skips(); } }; }
    /** Past his taking it out or putting it out, for a scene that begins after it. */
    private static void skips() { for (int i = 0; i < 140 && (fight().act() == KeeperAct.TAKES || fight().act() == KeeperAct.SNUFF); i++) fight().tick(); }
    private static Runnable press(int who, String move) { return () -> press(FOUR.get(who).p, move); }

    private static void press(ServerPlayer p, String move) {
        if (him() != null) p.lookAt(EntityAnchorArgument.Anchor.EYES, him().getEyePosition().add(0, -1, 0));
        com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
        PlayerEnergyService.restore(p, 9999);
        var power = com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(p).assignedPower().orElseThrow().getKey();
        String key = com.jayptucker.heroesevolved.skills.Loadout.available(p, power).stream().filter(e -> e.action().definition().id().getPath().equals(move)).map(com.jayptucker.heroesevolved.skills.Loadout.Entry::key).findFirst().orElse(move);
        var did = AbilityUseService.activateAction(p, key, false);
        if (did != AbilityUseResult.SUCCESS) warn(p.getScoreboardName() + "'s " + move + " refused: " + did);
    }

    // ------------------------------------------------------------------
    // The film
    // ------------------------------------------------------------------

    private static Scene scene(String name, int length) { Scene s = new Scene(name, length); if (ONLY.isEmpty() || List.of(ONLY.split(",")).contains(name)) SCENES.add(s); return s; }

    private static void script() {
        double slow = Math.PI * 2 / KeeperGeometry.TURN;
        // By feel, round the lamp; and then it comes round to them.
        scene("him", 150).at(0, stand(SUN, 6.6, 6.2)).at(0, stand(SHIFT, 8, 2.6)).at(0, stand(WALKER, 3, 8.4)).at(0, stand(HEAVY, 9.2, -1)).at(0, him(-3, 3.2, -2.6, slow))
                .lens(0, 150, 5.2, 1.5, 8.6, -2, 2.2, 2.6, 6.4, 1.7, 7.4, -1, 2.3, 3.4);
        // It has found somebody, and he reaches into it where he stands.
        scene("reach", 96).at(0, stand(SHIFT, 7.6, 3.4)).at(0, stand(SUN, -1.5, 7.4)).at(0, stand(WALKER, -5.6, 6.4)).at(0, stand(HEAVY, 2, -8)).at(0, him(-3.4, -2.6, -.3, .03)).at(24, cast(KeeperAct.REACH, SHIFT))
                .at(70, run(WALKER, -3.2, -1, .3)).at(82, hit(WALKER, 9))
                .lens(0, 96, 2.2, 2.6, 9.8, 2.6, 1.9, .4, 2.6, 2.2, 9.2, 3.2, 1.8, .8);
        // A post in the way of it, and he has nothing to hit.
        scene("post", 96).at(0, stand(SHIFT, 7.4, 3.2)).at(0, stand(SUN, -1.5, 7.4)).at(0, stand(WALKER, -5.6, 6.4)).at(0, stand(HEAVY, 2, -8)).at(0, him(-3.4, -2.6, .4, 0)).at(4, cast(KeeperAct.REACH, SHIFT))
                .at(18, run(SHIFT, 5.9, 5.8, .3)).at(48, run(SUN, -2.6, -.8, .32)).at(68, hit(SUN, 9)).at(80, hit(SUN, 9))
                .lens(0, 96, 1.6, 3.4, 9.6, 3, 1.6, .6, .4, 3, 9.6, 1.6, 1.7, .2);
        // Round with the lamp.
        scene("round", 176).at(0, stand(SHIFT, 5.4, -4.6)).at(0, stand(SUN, 6.8, 5)).at(0, stand(WALKER, -5.8, 5.4)).at(0, stand(HEAVY, -5, -6.8)).at(0, him(1.6, -2, -2.4, 0)).at(6, cast(KeeperAct.ROUND, SUN))
                .lens(0, 176, -1.4, 6.4, 9.8, 0, .8, 0, 1.2, 5.6, 9.8, 0, .8, 0);
        // His own light, sent back.
        scene("face", 150).at(0, him(-4.6, 3.4, 0, 0)).at(0, () -> { Vec3 m = fight().lampMirror(0).position().subtract(foot()); double a = Math.atan2(m.z, m.x); Vec3 by = m.add(Math.cos(a + 1.6) * 1.2, 0, Math.sin(a + 1.6) * 1.2); stand(HEAVY, by.x, by.z).run(); fight().stands(spot(-Math.cos(a - .5) * 5.4, 0, -Math.sin(a - .5) * 5.4), a, a - .9, .03); })
                .at(0, stand(SHIFT, -7, 6.4)).at(0, stand(SUN, -1, -8.4)).at(0, stand(WALKER, -8.4, 2)).at(22, () -> { fight().lampMirror(0).round(9); FOUR.get(HEAVY).p.swing(InteractionHand.MAIN_HAND, true); fight().stage(false); })
                .at(30, () -> fight().stage(false))
                .at(66, () -> { for (int i : new int[] {SHIFT, SUN, WALKER}) { Vec3 at = him().position().subtract(foot()); double q = i * 2.1; KeeperFilm.run(i, at.x + Math.cos(q) * 1.6, at.z + Math.sin(q) * 1.6, .3).run(); } })
                .at(90, hit(SHIFT, 9)).at(100, hit(SUN, 9)).at(108, hit(WALKER, 9)).at(118, hit(SHIFT, 9)).at(126, hit(SUN, 9)).at(149, () -> fight().stage(true))
                .lens(0, 58, 1.6, 2.6, 10, 1.2, 1.7, 0, 1, 2.4, 9.6, .4, 1.7, 0).lens(58, 150, -1.2, 2.1, 7.4, -4.2, 2, .8, -2.2, 1.9, 6, -4.6, 2, .8);
        // They find their way home by it; and don't.
        scene("home", 170).at(0, stand(SHIFT, -6.4, 4)).at(0, stand(SUN, -3.4, 7)).at(0, stand(WALKER, -8, 0)).at(0, stand(HEAVY, -2.6, 5.4)).at(0, him(-1.6, -4.2, -.2, 0)).at(4, cast(KeeperAct.HOME, SUN))
                .at(80, run(HEAVY, -1.6, 1.6, .3)).at(112, () -> { FOUR.get(HEAVY).p.swing(InteractionHand.MAIN_HAND, true); fight().lens().round(9); })
                .lens(0, 90, -6.4, 3.2, 1.4, 4, 1.8, -.8, -4.6, 2.6, 1.6, 8, 1.4, -.6).lens(90, 170, -8.2, 3.2, 2.2, 1.6, 1.6, -.2, -8.8, 3.6, 2.6, 1.6, 1.7, -.2);
        // He takes it out.
        scene("takes", 190).at(0, him(4.6, -2.6, .6, slow)).at(0, stand(SHIFT, -2.4, -6.6)).at(0, stand(SUN, -5.8, 3.6)).at(0, stand(WALKER, -7.4, -.6)).at(0, stand(HEAVY, 1, 8)).at(4, () -> fight().nextPart())
                .at(120, () -> fight().stage(false)).at(189, () -> fight().stage(true))
                .lens(0, 190, 2.6, 2.2, 8.6, .8, 2, 0, .4, 1.8, 7.4, 1.4, 2, -.6);
        // All of it, in one point.
        scene("burn", 190).at(0, part(2)).at(0, him(-4.2, -2.4, 0, 0)).at(0, stand(SHIFT, 2.4, -2)).at(0, stand(SUN, 1, 8.4)).at(0, stand(WALKER, -7, 5)).at(0, stand(HEAVY, 8.6, -4)).at(4, cast(KeeperAct.BURN, SHIFT))
                .at(26, run(SHIFT, 7.2, .6, .28)).at(50, run(SHIFT, 3.4, 4.2, .28)).at(66, run(SUN, 3, 3.2, .34)).at(74, run(SHIFT, -1.4, 7.4, .3))
                .lens(0, 190, .8, 4.6, 9.8, 1.2, .8, .8, -.4, 3.6, 9.6, .4, .9, 1.4);
        // The hook comes out of the light behind them.
        scene("pull", 116).at(0, part(2)).at(0, him(-4.4, -1.6, 0, 0)).at(0, stand(WALKER, 6.4, 2.6)).at(0, stand(SUN, 0, 8.4)).at(0, stand(SHIFT, -7, 5)).at(0, stand(HEAVY, 4, -7.6)).at(2, () -> him().face(yaw(him().position(), FOUR.get(WALKER).p.position())))
                .at(10, cast(KeeperAct.PULL, WALKER))
                .lens(0, 48, 8.4, 1.9, -2.2, 6.4, 1.4, 2.6, 7.8, 1.8, -2.6, 6.2, 1.4, 2.6).lens(48, 116, -1.6, 1.9, 6.4, -3, 1.5, -1, -1, 1.9, 6, -3, 1.4, -1);
        // Out goes the lamp. There is one light in the room now.
        scene("out", 200).at(0, part(2)).at(0, him(-3.4, -2.6, 0, 0)).at(0, () -> Daylight.DAYLIGHT.give(FOUR.get(SUN).p, 9999, true)).at(0, stand(SUN, 4.6, 3.4)).at(0, stand(SHIFT, 6.8, -3.2)).at(0, stand(WALKER, -6.8, -4.2)).at(0, stand(HEAVY, -.6, 8.4))
                .at(4, () -> fight().nextPart()).at(66, () -> fight().stage(false)).at(80, run(SUN, .6, 7.4, .12)).at(150, run(SUN, -6, 4, .2)).at(199, () -> fight().stage(true))
                .lens(0, 200, 9.2, 4.2, .8, 0, 1, 0, 9.4, 4.6, 1.8, -1, .9, 1.4);
        // Held in; and then all of it at once.
        scene("blind", 190).at(0, part(3)).at(0, him(-3.4, -1, 0, 0)).at(0, () -> Daylight.DAYLIGHT.give(FOUR.get(SUN).p, 9999, true)).at(0, stand(SUN, 3.6, 3.4)).at(0, stand(SHIFT, 6.8, -3.2)).at(0, stand(WALKER, -7.4, -2.2)).at(0, stand(HEAVY, -2.6, 7.4))
                .at(1, () -> fight().stage(false)).at(20, sneak(SUN, true)).at(72, sneak(SUN, false))
                .at(84, () -> { for (int i : new int[] {SHIFT, HEAVY, WALKER}) { Vec3 at = him().position().subtract(foot()); double q = i * 2.1; KeeperFilm.run(i, at.x + Math.cos(q) * 1.6, at.z + Math.sin(q) * 1.6, .3).run(); } })
                .at(110, hit(SHIFT, 9)).at(118, hit(HEAVY, 9)).at(126, hit(WALKER, 9)).at(136, hit(SHIFT, 9)).at(144, hit(HEAVY, 9)).at(189, () -> fight().stage(true))
                .lens(0, 190, 1.8, 3.2, 9.8, .2, 1.2, .4, -.2, 2.4, 9, -1.8, 1.6, 0);
        // It is morning (client/reborn/MorningFilm has the camera).
        scene("morning", KeeperMotion.ENDS + (FilmRoll.LIVE ? 150 : 30)).at(0, part(3)).at(0, him(3, 1, 0, 0)).at(0, stand(SUN, 1.4, 1.2)).at(0, stand(SHIFT, .6, -1.4)).at(0, stand(WALKER, -.8, 2.8)).at(0, stand(HEAVY, -1.4, -2.6)).at(4, () -> { fight().nextPart(); for (ServerPlayer p : level.players()) if (p.isSpectator()) com.jayptucker.heroesevolved.reborn.Morning.shows(p); })
                .lens(0, KeeperMotion.ENDS + 30, 5.4, 1.8, 4.2, 9, 1.4, 0, 5.8, 1.4, 3.4, 9, 1, 0);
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
            Vec3 in = next.subtract(foot());
            double r = Math.hypot(in.x, in.z);
            if (r > 9.8) next = foot().add(in.x * 9.8 / r, in.y, in.z * 9.8 / r);
            f.fly = new Vec3(f.fly.x * .91, (f.fly.y - .08) * .98, f.fly.z * .91);
            Vec3 floor = ground(next);
            if (f.fly.y < 0 && next.y <= floor.y) { next = floor; f.fly = null; f.to = next; }
        } else {
            Vec3 way = f.to.subtract(at).multiply(1, 0, 1);
            double far = way.length();
            if (far > .05) next = ground(at.add(way.scale(Math.min(f.speed, far) / far)));
            else if (p.isSprinting()) p.setSprinting(false);
        }
        p.setOnGround(f.fly == null);
        p.setPos(next);
        Vec3 gone = next.subtract(at).multiply(1, 0, 1);
        if (gone.lengthSqr() > .01 && f.fly == null) { float yaw = yaw(at, next); p.setYRot(yaw); p.setYHeadRot(yaw); p.setYBodyRot(yaw); p.setXRot(0); }
        else if (him() != null) { p.lookAt(EntityAnchorArgument.Anchor.EYES, him().position().add(0, 2.6, 0)); p.setYHeadRot(p.getYRot()); p.setYBodyRot(p.getYRot()); }
        // Over the pole, as anybody would: as the light leaves them.
        if (him() != null && fight().act() == KeeperAct.ROUND && f.fly == null && KeeperGeometry.sweeps(fight().age())) {
            double bar = him().light(0).angle() - KeeperGeometry.BEHIND, went = KeeperGeometry.round(fight().age() + 5) - KeeperGeometry.round(fight().age()), off = KeeperGeometry.wrap(KeeperGeometry.angle(foot(), p.position()) - bar);
            if (off * Math.signum(went) > 0 && Math.abs(off) < Math.abs(went)) f.fly = new Vec3(0, .46, 0);
        }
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
        FOUR.forEach(KeeperFilm::moves);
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
        long[] looks = {12, 3, 8, 5};
        for (int i = 0; i < 4; i++) {
            Vec3 at = spot(7 - i, 0, 4 + i);
            ServerPlayer p = WorldwalkingPreviewLink.other(level, at, yaw(at, foot()), names[i], POWERS[i], new UUID(0x5a5aL * (i + 3), looks[i] * 0x9E3779B97F4A7C15L));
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
            mc.createWorldOpenFlows().createFreshLevel("Keeperfilm-" + System.currentTimeMillis(),
                    new LevelSettings("The keeper's film", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(77L, false, false),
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
            server.overworld().setDayTime(Long.getLong("heroes.preview.keeperfilm.time", 18_000L));
            level = server.getLevel(NewWorld.WORLD);
            level.setWeatherParameters(24000, 0, false, false);
            p.teleportTo(level, .5, 160, .5, -90, 0);
            for (int i = 0; i < 6 && Dungeons.run(Lighthouse.NAME) == null; i++) DungeonAdmin.goNow(p, Dungeons.byName(Lighthouse.NAME));
            Run made = Dungeons.run(Lighthouse.NAME);
            if (made == null) { PreviewQuiet.report("KEEPERFILM FAIL no lighthouse"); return; }
            // The rooms under him are won.
            while (made.open() < LighthouseGeometry.TOP) DungeonAdmin.open(Dungeons.byName(Lighthouse.NAME));
            run = made;
            p.setGameMode(GameType.SPECTATOR);
            Vec3 at = spot(0, 5, 6);
            p.teleportTo(level, at.x, at.y, at.z, 180, 40);
            state = 1;
        }));
        if (state == 1 && age % 10 == 0) server.execute(() -> {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (!level.isPositionEntityTicking(BlockPos.containing(foot()).offset(x * 16, 0, z * 16))) return;
            if (state == 1) { setUp(server, id); state = 2; }
        });
        if (state == 2 && !FOUR.isEmpty()) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (wait == 40) server.execute(() -> { if (fight() == null) PreviewQuiet.report("KEEPERFILM FAIL no fight"); else { fight().stage(true); fight().wakes(); } });
            if (++wait == 160) FilmRoll.clock();
            if (wait == 200) { state = 3; server.execute(() -> { FilmRoll.level(server); clock = 0; state = 4; }); }
        }
        if (state == 4 && clock >= 0 && !FilmRoll.rolling()) FilmRoll.roll("KEEPERFILM");
        if (state == 4 && FilmRoll.rolling()) {
            Scene s = scene();
            if (s == null) { ended = true; FilmRoll.cut(); System.out.println("KEEPERFILM done"); PreviewQuiet.quit(); return; }
            FilmRoll.mark(s.name);
        }
    }
    private static double seconds() { return FilmRoll.rolling() ? FilmRoll.seconds() * 20 : 0; }
    /** The scene on the screen now, or null when it is over. */
    private static Scene scene() { double t = seconds(); for (Scene s : SCENES) if (t < s.began + s.length) return s; return null; }

    @SubscribeEvent public static void looks(RenderFrameEvent.Pre e) {
        if (!on() || state < 2 || SCENES.isEmpty()) return;
        Scene s = scene();
        if (s == null || com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing()) return;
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
