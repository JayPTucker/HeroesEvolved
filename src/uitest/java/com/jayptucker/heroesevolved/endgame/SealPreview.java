package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.jayptucker.heroesevolved.endgame.SealGeometry.Move;

/**
 * Photographs the Living Seal: the Dragon in each phase, every move it has with a real player in front of it, its brood
 * close to, its chains coming off, and its fall and the change into Sylar. {@code -PsealOnly=sweep,undertow} takes only
 * those. Test driver, never ships.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SealPreview {
    private static final String TAG = "SEAL";
    /** Where the player stands: open ground off the axes the altars stand on. */
    private static final Vec3 STAGE = new Vec3(13.5, 0, 13.5);
    private static boolean started;
    private static int startup, age;
    private static String capture;

    /** Where from: beside the line from the player to the Dragon, {@code along} of the way; {@code lift} is how high it looks. */
    private record Cam(double side, double up, double along, double lift, View of) {
        Cam(double side, double up, double along, double lift) { this(side, up, along, lift, View.LINE); }
    }
    /** Beside the line between them; far enough to the side to see them both, one of them up in the air; on the Dragon's own flank; beside the nearest Riftwing; a place on the island; or the first linked pillar's flat top, {@code along} turns round from the island's side of it. */
    private enum View { LINE, BOTH, FLANK, WING, ISLAND, ALTAR, SPIRE }
    private interface Act { void run(EndBattle.Encounter e, ServerPlayer p); }
    private record Shot(String id, int phase, Cam cam, boolean follows, Act start, int... at) {}
    private static final Cam NEAR = new Cam(17, 4, .55, 3), WIDE = new Cam(26, 9, .5, 4), SKY = new Cam(20, 2, 0, 0, View.BOTH);

    private static Shot move(String id, int phase, Move move, Cam cam, int... at) {
        return new Shot(id, phase, cam, false, (e, p) -> {
            String said = e.seal.operator(SealFight.OPERATOR.indexOf(move), p);
            PreviewQuiet.report("SEAL_" + id + " " + said + " windup " + e.seal.windup);
        }, at);
    }
    /** Four of them in charged suits: it bites one and drinks from the suit, and a loose piece of its hide comes down on each of the others. */
    private static void loose(EndBattle.Encounter e, ServerPlayer p) {
        List<Vec3> places = new ArrayList<>();
        for (double[] off : new double[][]{{7, -8}, {-8, 7}, {6, 6}}) places.add(new Vec3(STAGE.x + off[0], e.seal.ground(STAGE.x + off[0], STAGE.z + off[1]), STAGE.z + off[1]));
        InheritancePreview.friends(e, p, places);
        PreviewQuiet.report("SEAL_loose " + e.seal.operator(SealFight.OPERATOR.indexOf(Move.BITE), p));
    }
    /** Four of them, chained two by two: one pair pulls apart (at {@code APART}), and the other's chain shuts. */
    private static final int APART = 60;
    private static void shackles(EndBattle.Encounter e, ServerPlayer p) {
        List<Vec3> places = new ArrayList<>();
        for (double[] off : new double[][]{{5, -4}, {-8, 6}, {-3, 10}}) places.add(new Vec3(STAGE.x + off[0], e.seal.ground(STAGE.x + off[0], STAGE.z + off[1]), STAGE.z + off[1]));
        InheritancePreview.friends(e, p, places);
        at(e, p, 17);
        e.seal.shackles.clear();
        PreviewQuiet.report("SEAL_shackles " + e.seal.shackles.begin() + " chains: " + e.seal.shackles.status());
    }
    private static final Act NOTHING = (e, p) -> {};
    /** On the first linked pillar, {@code far} from its crystal on the side the way up comes in by, looking at it. */
    private static void up(EndBattle.Encounter e, ServerPlayer p, double far) {
        SealSpires.Spire s = e.seal.spires.spires.getFirst();
        Vec3 way = s.foot.subtract(s.top).multiply(1, 0, 1).normalize(), at = s.top.add(way.scale(far));
        p.teleportTo(p.serverLevel(), at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(way.x, -way.z)), 4);
        p.setDeltaMovement(Vec3.ZERO);
    }
    /** An arrow from the island's side, into the dome. */
    private static void arrow(EndBattle.Encounter e, ServerPlayer p) {
        SealSpires.Spire s = e.seal.spires.spires.getFirst();
        var arrow = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, p.serverLevel());
        Vec3 way = s.foot.subtract(s.top).multiply(1, 0, 1).normalize();
        arrow.setOwner(p);
        arrow.setPos(s.top.add(way.scale(17)).add(0, 3, 0));
        arrow.setDeltaMovement(way.scale(-1.6));
        p.serverLevel().addFreshEntity(arrow);
    }
    private static void hand(EndBattle.Encounter e, ServerPlayer p, int i) {
        SealSpires.Spire s = e.seal.spires.spires.get(i);
        p.teleportTo(p.serverLevel(), s.top.x + 2.5, s.top.y, s.top.z, 90, 0);
        s.crystal.hurt(p.damageSources().playerAttack(p), 1);
        // (As a party has it: someone alone has longer.)
        e.seal.spires.window = SpireGeometry.TOGETHER;
        e.seal.spires.formsAt = e.now() + SpireGeometry.TOGETHER;
        e.broadcast();
    }
    private static final List<Shot> SHOTS = new ArrayList<>(List.of(
            new Shot("perch", 1, new Cam(20, 3, 0, 0, View.FLANK), true, NOTHING, 20, 40),
            new Shot("island", 1, new Cam(62, 34, 0, 14, View.ISLAND), false, NOTHING, 20),
            new Shot("altar", 1, new Cam(11, 3, 0, 1, View.ALTAR), false, NOTHING, 20),
            move("sweep", 1, Move.SWEEP, new Cam(27, 13, .8, 1), 14, 27, 34, 42, 50, 64, 74, 82, 90, 100),
            move("bite", 1, Move.BITE, NEAR, 6, 10, 13),
            move("tail", 1, Move.TAIL, NEAR, 10, 16, 19, 24),
            new Shot("loose", 1, new Cam(24, 11, .45, 2), false, SealPreview::loose, 3, 8, 12, 16, 22, 26, 30, 36),
            new Shot("shackles", 1, new Cam(15, 6.5, .2, 1), false, SealPreview::shackles, 3, 8, 14, 20, 24, 28, 40, APART + 2, APART + 5, APART + 9, 120, 160, 172, 175, 178, 184),
            new Shot("shackles_near", 1, new Cam(7, 2.6, .05, 1), false, SealPreview::shackles, 6, 16, 26, 40, 100),
            move("buffet", 1, Move.BUFFET, NEAR, 12, 18, 22, 28, 34),
            move("scorch", 1, Move.SCORCH, NEAR, 14, 22, 27, 34),
            move("rush", 1, Move.RUSH, WIDE, 14, 21, 27, 33),
            move("harpoon", 1, Move.HARPOON, SKY, 8, 14, 18, 28),
            move("riftdive", 1, Move.RIFTDIVE, SKY, 16, 26, 33, 38, 46),
            move("starfall", 1, Move.STARFALL, SKY, 14, 26, 32, 38, 46),
            // The tower crystals (endgame/SealSpires), in the order they have to go: the domes are up until spire_falls.
            new Shot("spires", 1, new Cam(70, 46, 0, 14, View.ISLAND), false, NOTHING, 30, 70),
            new Shot("spire_dome", 1, new Cam(24, 9, .12, 1, View.SPIRE), false, NOTHING, 40, 70),
            new Shot("spire_lift", 1, new Cam(30, 6, .06, -8, View.SPIRE), false, (e, p) -> { Vec3 foot = e.seal.spires.spires.getFirst().foot; p.teleportTo(p.serverLevel(), foot.x, foot.y, foot.z, 0, 0); }, 20),
            new Shot("spire_guards", 1, new Cam(11, 5, .1, 1, View.SPIRE), false, (e, p) -> up(e, p, 5.5), 20, 30, 40, 50),
            new Shot("spire_shot", 1, new Cam(16, 5, .15, 2, View.SPIRE), false, SealPreview::arrow, 5, 7, 9, 12),
            new Shot("spire_swoop", 1, new Cam(26, 12, .2, 1, View.SPIRE), false, (e, p) -> { up(e, p, 5); PreviewQuiet.report("SEAL_swoop " + e.seal.operator(SealFight.OPERATOR.indexOf(Move.SWOOP), p)); }, 8, 18, 28, 34, 40, 44, 48, 54),
            new Shot("spire_bar", 1, new Cam(20, 7, .1, 6, View.SPIRE), false, (e, p) -> up(e, p, 6), 30, 45),
            new Shot("spire_falls", 1, new Cam(20, 8, .12, 1, View.SPIRE), false, (e, p) -> { up(e, p, 6); e.seal.spires.operatorOpen(); }, 4, 8, 12, 16, 24),
            new Shot("spire_one", 1, new Cam(18, 6, .12, 2, View.SPIRE), false, (e, p) -> hand(e, p, 0), 2, 5, 9, 16),
            new Shot("spire_fuse", 1, new Cam(74, 40, 0, 18, View.ISLAND), false, (e, p) -> { if (e.seal.spires.formsAt < 0) hand(e, p, 0); }, 10, 60, 120, 150),
            new Shot("spire_again", 1, new Cam(18, 6, .12, 2, View.SPIRE), false, (e, p) -> { if (e.seal.spires.formsAt < 0) hand(e, p, 0); e.seal.spires.formsAt = e.now() + 12; }, 6, 11, 14, 18, 30),
            new Shot("knot", 1, new Cam(20, 5, 0, 2, View.FLANK), true, (e, p) -> { for (SealKnot k : e.seal.knots) if (k != null && k.state() == SealView.WARDING) { k.take(k.getHealth() + 1, p); break; } }, 3, 9, 20, 40),
            new Shot("shatter", 1, new Cam(40, 14, .5, 10), false, (e, p) -> e.seal.operatorBreak(), 4, 14, 24, 32, 50),
            new Shot("change2", 2, new Cam(28, 8, 0, 4, View.FLANK), true, null, 10, 24, 34, 46, 70),
            new Shot("body2", 2, new Cam(20, 3, 0, 0, View.FLANK), true, NOTHING, 20),
            move("undertow", 2, Move.UNDERTOW, WIDE, 12, 24, 30, 38, 60, 78, 86, 92, 98, 106, 124),
            new Shot("brood", 2, new Cam(20, 5, 0, 3, View.FLANK), false, (e, p) -> { at(e, p, 14); e.seal.start(Move.BROOD); }, 14, 24, 32, 40),
            new Shot("wing", 2, new Cam(4.2, 1.2, 0, .2, View.WING), true, (e, p) -> e.seal.brood.spewNow(), 60, 80, 100, 104, 108, 112, 116, 124),
            move("breath", 2, Move.BREATH, SKY, 20, 32, 40, 48, 60, 90),
            move("snatch", 2, Move.SNATCH, WIDE, 16, 28, 36, 46),
            move("roar", 2, Move.ROAR, WIDE, 14, 26, 32, 40),
            move("leap", 2, Move.LEAP, WIDE, 12, 22, 32, 38, 46),
            new Shot("change3", 3, new Cam(28, 8, 0, 4, View.FLANK), true, null, 10, 24, 34, 46, 70),
            new Shot("body3", 3, new Cam(20, 3, 0, 0, View.FLANK), true, NOTHING, 20),
            move("maelstrom", 3, Move.MAELSTROM, new Cam(34, 18, 0, 3), 16, 30, 46, 66, 90),
            move("gale", 3, Move.GALE, WIDE, 14, 24, 34, 48),
            move("unmaking", 3, Move.UNMAKING, new Cam(66, 40, 0, 6, View.ISLAND), 30, 60, 76, 100, 140, 200, 260, 318),
            new Shot("fall", 3, new Cam(16, 6, 0, -3, View.FLANK), true, (e, p) -> { bare(); e.dragonDown(p.damageSources().playerAttack(p)); }, 10, 40, 70, 120, 160),
            new Shot("change", 3, new Cam(15, 3, 0, 2, View.ISLAND), false, (e, p) -> e.startChange(), 20, 45, 60, 75, 84, 92, 104, 118, 160, 300)
    ));
    private static int shot = -1, clock, last;

    /** The fall and the change as the fight plays them by itself, from this driver's own cameras (the cutscene is tools/reveal-film.init.gradle's). */
    private static void bare() { com.jayptucker.heroesevolved.cutscene.CutsceneSettings.set(com.jayptucker.heroesevolved.cutscene.Cutscene.REVEAL, false); }
    private static void at(EndBattle.Encounter e, ServerPlayer p, double off) {
        Vec3 way = new Vec3(-1, 0, -1).normalize(), at = p.position().add(way.scale(off));
        e.seal.landAt(new Vec3(at.x, e.seal.ground(at.x, at.z), at.z), SealGeometry.yaw(way.scale(-1)));
    }
    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard("age " + age + " shot " + shot, () -> task.accept(server.getPlayerList().getPlayer(id))));
    }
    private static EnderDragon dragon() {
        return Minecraft.getInstance().level.getEntity(EndClientState.view().dragon()) instanceof EnderDragon d ? d : null;
    }
    /** Whichever side of {@code look} sees it clear: a camera beside a tower sees a black wall. */
    private static void see(Vec3 look, Vec3 side, double far, double up) {
        var mc = Minecraft.getInstance();
        Vec3 from = null;
        for (double k : new double[]{1, -1, .75, -.75, .5, -.5}) {
            Vec3 at = over(look.add(side.scale(far * k)).add(0, up, 0), 1.6);
            var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(at, over(look, 2), net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) { from = at; break; }
        }
        if (from == null) from = look.add(side.scale(far * .5)).add(0, far, 0);
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(from, look);
    }
    /** {@code at}, lifted to {@code least} off the ground there: a camera may look at a spot under it (to keep the dialogue box off its subject), never from there. */
    private static Vec3 over(Vec3 at, double least) {
        double ground = com.jayptucker.heroesevolved.endgame.EndGeometry.waveHeight(Minecraft.getInstance().level, at.x, at.z, at.y - least);
        return ground > at.y + 12 ? at : new Vec3(at.x, Math.max(at.y, ground + least), at.z);
    }
    private static void look(Cam c) {
        var mc = Minecraft.getInstance();
        EnderDragon d = dragon();
        Vec3 me = mc.player.position(), it = d == null ? new Vec3(.5, me.y, .5) : d.position();
        switch (c.of) {
            case LINE -> {
                Vec3 way = it.subtract(me).multiply(1, 0, 1);
                way = way.lengthSqr() < 1 ? new Vec3(-1, 0, -1).normalize() : way.normalize();
                double apart = Math.min(16, it.subtract(me).horizontalDistance());
                see(me.add(way.scale(apart * c.along)).add(0, c.lift, 0), new Vec3(-way.z, 0, way.x), c.side, c.up);
            }
            case BOTH -> {
                Vec3 across = it.subtract(me), way = across.multiply(1, 0, 1);
                way = way.lengthSqr() < 1 ? new Vec3(-1, 0, -1).normalize() : way.normalize();
                see(me.add(across.scale(.5)), new Vec3(-way.z, 0, way.x), Math.max(c.side, across.length() * 1.05), c.up);
            }
            case FLANK -> {
                if (d == null) return;
                Vec3 ahead = SealGeometry.forward(d.getYRot());
                see(SealGeometry.chest(d).add(0, c.lift, 0), new Vec3(-ahead.z, 0, ahead.x).add(ahead.scale(.45)).normalize(), c.side, c.up);
            }
            case WING -> {
                Riftwing best = null;
                for (Riftwing w : Riftwing.client()) if (best == null || w.distanceToSqr(me) < best.distanceToSqr(me)) best = w;
                if (best == null) return;
                Vec3 ahead = Vec3.directionFromRotation(0, best.getYRot());
                see(best.position().add(0, c.lift, 0), new Vec3(-ahead.z, 0, ahead.x).add(ahead.scale(.4)).normalize(), c.side, c.up);
            }
            case ISLAND -> see(new Vec3(.5, me.y + c.lift, .5), new Vec3(1, 0, -1).normalize(), c.side, c.up);
            case SPIRE -> {
                Vec3 top = EndClientState.view().spires().tops().getFirst(), in = new Vec3(.5 - top.x, 0, .5 - top.z).normalize();
                double turn = Math.atan2(in.z, in.x) + c.along * Math.PI * 2;
                see(top.add(0, c.lift, 0), new Vec3(Math.cos(turn), 0, Math.sin(turn)), c.side, c.up);
            }
            case ALTAR -> see(EndClientState.view().anchors().getFirst().add(0, c.lift, 0), new Vec3(.5, 0, 1).normalize(), c.side, c.up);
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.seal")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(10);
            mc.options.fov().set(70);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Seal-" + System.currentTimeMillis(),
                    new LevelSettings("Seal Preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false), a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == 104) server(PrologueService::skip);
        if (age == 110) {
            mc.options.hideGui = true;
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            String only = System.getProperty("heroes.preview.seal.only", "");
            if (!only.isBlank()) {
                var wanted = List.of(only.split(","));
                int needs = SHOTS.stream().filter(s -> wanted.contains(s.id)).mapToInt(Shot::phase).max().orElse(1);
                SHOTS.removeIf(s -> !wanted.contains(s.id) && !(s.start == null && s.phase <= needs) && !(s.id.equals("fall") && wanted.contains("change")));
            }
            server(SealPreview::stage);
        }
        if (age >= 230) run();
    }

    private static void run() {
        if (shot < 0 || clock > last + 12) {
            shot++;
            clock = 0;
            if (shot >= SHOTS.size()) { PreviewQuiet.quit(); return; }
            Shot s = SHOTS.get(shot);
            last = 0;
            for (int at : s.at) last = Math.max(last, at);
            server(p -> prepare(EndBattle.current(), p, s));
            return;
        }
        clock++;
        Shot s = SHOTS.get(shot);
        if (clock == 8) server(p -> {
            var e = EndBattle.current();
            if (s.start != null) s.start.run(e, p);
            else { e.boss().setHealth(e.boss().getMaxHealth() * (s.phase == 2 ? .6F : .25F)); e.phaseChange(); }
        });
        if (clock == 7 || clock == 13 || s.follows) look(s.cam);
        if (clock == 7) Minecraft.getInstance().options.hideGui = !s.id.equals("spire_bar");
        if (s.id.equals("shackles") && clock == 8 + APART) server(p -> {
            var e = EndBattle.current();
            for (var c : e.seal.shackles.chains) if (!c.holds(p)) { Vec3 to = c.a.position().add(c.a.position().subtract(c.b.position()).multiply(1, 0, 1).normalize().scale(SealGeometry.SHACKLE_SNAPS)); c.a.setPos(to.x, e.seal.ground(to.x, to.z), to.z); }
        });
        for (int at : s.at) if (clock == 8 + at) capture = String.format("%02d-%s-p%d-%03d.png", shot, s.id, s.phase, at);
        if (clock % 5 == 0) server(p -> { p.setHealth(p.getMaxHealth()); p.clearFire(); aside(p); });
    }
    /** The last scene put away: the Dragon back over the middle, the player on the stage. */
    private static void prepare(EndBattle.Encounter e, ServerPlayer p, Shot s) {
        if (!s.id.equals("change")) {
            e.seal.interrupt();
            e.seal.clear();
            e.transition = 0;
            if (!s.id.equals("change2") && !s.id.equals("change3")) e.seal.liftTo(new Vec3(.5, e.data.floor + 25, .5));
        }
        p.removeAllEffects();
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        p.teleportTo(p.serverLevel(), STAGE.x, e.seal.ground(STAGE.x, STAGE.z), STAGE.z, 135, 0);
        p.setDeltaMovement(Vec3.ZERO);
        e.still(true);
        e.broadcast();
    }
    private static void stage(ServerPlayer p) {
        CryoChamberService.release(p);
        com.jayptucker.heroesevolved.story.claire.ClaireData.get(p.getServer()).freedOffstage();
        EndBattle.reset(p.getServer(), false);
        p.removeAllEffects();
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.TELEKINESIS_ID));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TELEKINESIS_ID));
        PlayerProgressionService.setPowerLevel(p, 20);
        PlayerPowerSyncService.sync(p);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
        p.setHealth(400);
        p.getInventory().setItem(0, new ItemStack(Items.NETHERITE_SWORD));
        p.getInventory().selected = 0;
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        var level = p.getServer().getLevel(Level.END);
        EndScenery.hold(level);
        p.teleportTo(level, 17, 72, 21, 0, 0);
        p.setGameMode(GameType.SURVIVAL);
        var fight = level.getDragonFight();
        var access = (EndFightAccess) fight;
        access.heroes$needsScan(false);
        access.heroes$dragonKilled(false);
        for (Entity entity : java.util.stream.StreamSupport.stream(level.getAllEntities().spliterator(), false).toList()) if (entity instanceof EnderDragon) entity.discard();
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(level);
        dragon.setPos(.5, 89, .5);
        dragon.setDragonFight(fight);
        access.heroes$dragonUUID(dragon.getUUID());
        level.addFreshEntity(dragon);
        var e = EndBattle.begin(dragon, List.of(p));
        e.still(true);
        e.holdOff(1_000_000);
        p.teleportTo(level, STAGE.x, e.seal.ground(STAGE.x, STAGE.z), STAGE.z, 135, 0);
        PreviewQuiet.report("SEAL_STAGE " + p.position() + " altars " + e.data.anchors + " " + EndBattle.dragonStatus());
    }
    /** Peter and Claire fight on, but out of the picture. */
    private static void aside(ServerPlayer p) {
        for (var c : p.serverLevel().getEntitiesOfClass(com.jayptucker.heroesevolved.story.companion.CompanionEntity.class, p.getBoundingBox().inflate(120)))
            c.teleportTo(-34.5, EndBattle.current().seal == null ? c.getY() : EndBattle.current().seal.ground(-34.5, 34.5), 34.5);
    }
    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var file = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(file.getParent());
            shot.writeToFile(file);
        } catch (Exception e) { throw new RuntimeException(e); }
        capture = null;
    }
}
