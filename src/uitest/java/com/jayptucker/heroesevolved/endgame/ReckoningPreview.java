package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Line;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Who;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.entity.client.StoryActorRenderer;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.claire.ClaireData;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.PeterData;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.TimeCrack;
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
import net.minecraft.world.level.*;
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
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Peter and Claire in Sylar's death (endgame/Reckoning; docs/the-living-seal.md) in a real client, straight to his last
 * hit with no fight before it: every line they say to him as the film shows it, then the hole taking Claire out of
 * Peter's hands, him after her, and the players last; then Peter alone and Claire alone. Between photographs the world's
 * tick rate is turned up, so all three take about three minutes. Casts: {@code -Pcast=both,peter,claire} (the default is
 * all three); {@code -Pfrom=hole} goes straight to the black hole,
 * {@code -Pfrom=last} to his last line, the wave and his way up, and {@code -Pfrom=burst} stops at the talk. Run:
 * {@code ./gradlew runClient --init-script tools/reckoning-preview.init.gradle}; photographs in
 * {@code build/reckoning-preview/screenshots/}, named by cast. Two more players stand in the End for the looks at them
 * (stand-ins the server doesn't tick: the hole can't drag them), and {@code strip-*} is the slow motion, every four ticks.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class ReckoningPreview {
    private static boolean started;
    private static int startup, age, run = -1, runAge;
    /** The film the last run watched: the next begins with another. */
    private static long lastStart = -1;
    private static final List<Cast> CASTS = new ArrayList<>();
    /** What happens on each tick of the film's clock, this run. */
    private static final TreeMap<Integer, Runnable> BEATS = new TreeMap<>();
    private static String capture;
    private static float rate = 20;
    /** Straight to the hole, with nothing before it photographed. */
    /** One of the others can stop time, not the player who runs him through ({@code -Pholder=friend}). */
    private static final boolean OTHER = "friend".equals(System.getProperty("heroes.preview.reckoning.holder"));
    private static final boolean HOLE = "hole".equals(System.getProperty("heroes.preview.reckoning.from")),
            BURST = "burst".equals(System.getProperty("heroes.preview.reckoning.from")), LAST = "last".equals(System.getProperty("heroes.preview.reckoning.from"));
    private static final List<ServerPlayer> FRIENDS = new ArrayList<>();

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("reckoning", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.reckoning")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            for (String c : System.getProperty("heroes.preview.reckoning.cast", "both,peter,claire").split(",")) CASTS.add(Cast.valueOf(c.trim().toUpperCase(java.util.Locale.ROOT)));
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            // Auto, as players have it: a small scale once hid that the dialogue box covered Peter's hold on Claire.
            mc.options.guiScale().set(0);
            mc.options.fov().set(70);
            mc.resizeDisplay();
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Reckoning-" + System.currentTimeMillis(),
                    new LevelSettings("Reckoning Preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == 104) server(PrologueService::skip);
        if (age == 110) {
            mc.options.hideGui = false;
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            server(p -> {
                CryoChamberService.release(p);
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.TIME_MANIPULATION_ID));
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(OTHER ? ModAbilities.PYROKINESIS_ID : ModAbilities.TIME_MANIPULATION_ID));
                PlayerProgressionService.setPowerLevel(p, 20);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
            });
            next();
        }
        if (run < 0 || run >= CASTS.size()) return;
        runAge++;
        Cast cast = CASTS.get(run);
        if (runAge == 2) server(p -> stage(p, cast));
        if (runAge == 50) server(p -> { if (FRIENDS.isEmpty()) { FRIENDS.add(friend(p, "Hana", ModAbilities.PYROKINESIS_ID)); FRIENDS.add(friend(p, "Matt", OTHER ? ModAbilities.TIME_MANIPULATION_ID : ModAbilities.TELEPATHY_ID)); if (OTHER) FRIENDS.add(friend(p, "Tracy", ModAbilities.CRYOKINESIS_ID)); } });
        if (runAge == 60) server(p -> PreviewQuiet.report("RECKONING_" + cast + " " + bring(p, cast)));
        if (runAge == 80) server(p -> PreviewQuiet.report("RECKONING_" + cast + " " + EndBattle.operatorStart(p, 8)));
        var cut = LastCutClient.cut();
        if (cut == null || runAge < 80 || cut.start() == lastStart && BEATS.isEmpty()) {
            if (runAge > 600) { PreviewQuiet.report("RECKONING_" + cast + " FAIL the film never began"); PreviewQuiet.quit(); }
            return;
        }
        if (BEATS.isEmpty()) plan(mc, cast, cut);
        // Every tick: jumping to the hole moves the film's start, and the next cast must not take this film for its own.
        lastStart = cut.start();
        int now = (int) LastCutClient.t(0);
        while (!BEATS.isEmpty() && BEATS.firstKey() <= now) BEATS.pollFirstEntry().getValue().run();
        // Fast through what isn't photographed, and at the world's own pace round each photograph (bodies and boxes settle).
        // (The burst alone is filmed at its own pace from the start.)
        float want = !BURST && capture == null && !BEATS.isEmpty() && BEATS.firstKey() - now > 11 ? 120 : 20;
        if (want != rate) { rate = want; server(p -> p.server.tickRateManager().setTickRate(want)); }
    }

    private static void next() {
        run++;
        runAge = 0;
        BEATS.clear();
        TempestCamera.fix(null, null);
    }

    /** The End as it was, and straight to Sylar on his last hit, off to one side of the portal. */
    private static void stage(ServerPlayer p, Cast cast) {
        var server = p.getServer();
        EndBattle.reset(server, false);
        BlackHole.reset(server);
        TimeCrack.mend(server);
        PeterHome.reset(server);
        ClaireStory.reset(server);
        ClaireStory.storyDone(server);
        // Peter brings her with him to the End (EndArrival) unless a hole took her already: the only way he is there alone.
        if (!cast.claire()) try {
            var data = com.jayptucker.heroesevolved.story.claire.ClaireData.get(server);
            var cross = data.getClass().getDeclaredMethod("cross");
            cross.setAccessible(true);
            cross.invoke(data);
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
        p.setGameMode(GameType.SURVIVAL);
        p.removeAllEffects();
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(ModItems.HIRO_SWORD.get()));
        p.getAbilities().invulnerable = true;
        p.onUpdateAbilities();
        var l = server.getLevel(Level.END);
        EndScenery.hold(l);
        p.teleportTo(l, 17, 72, 21, 0, 0);
        var f = l.getDragonFight();
        var a = (EndFightAccess) f;
        a.heroes$needsScan(false);
        a.heroes$dragonKilled(false);
        for (Entity entity : java.util.stream.StreamSupport.stream(l.getAllEntities().spliterator(), false).toList())
            if (entity instanceof EnderDragon) entity.discard();
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(l);
        dragon.setPos(.5, 89, .5);
        dragon.setDragonFight(f);
        a.heroes$dragonUUID(dragon.getUUID());
        l.addFreshEntity(dragon);
        var e = EndBattle.begin(dragon, List.of(p));
        e.still(true);
        e.unmasked(new Vec3(0, 64, 0));
        e.beginSylar();
        e.holdOff(10000);
        // The worst place to end it: both in the air out by a tower, the player flying (a flyer thrown back hung in the air).
        e.sylar.setPos(46, 92, 30);
        p.teleportTo(l, 41, 90, 27, 0, 0);
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
    }

    /** Another player in the End, as WayBackPreview makes one: listed, announced, on an embedded channel. */
    static ServerPlayer friend(ServerPlayer host, String name, net.minecraft.resources.ResourceLocation power) {
        var fake = new net.neoforged.neoforge.common.util.FakePlayer(host.serverLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(name.getBytes()), name));
        try {
            var channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            var connection = fake.connection.getConnection();
            if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        fake.moveTo(host.getX(), host.getY(), host.getZ(), 0, 0);
        host.connection.send(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(fake)));
        host.serverLevel().addNewPlayer(fake);
        fake.setOnGround(true);
        fake.setGameMode(GameType.SURVIVAL);
        fake.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(power));
        return fake;
    }

    private static String bring(ServerPlayer p, Cast cast) {
        return (cast.peter() ? PeterHome.summon(p) + " " : "") + (cast.claire() ? ClaireHome.summon(p) : "");
    }

    /** At {@code at} on the film's clock (after whatever else is on that tick). */
    private static void on(int at, Runnable beat) { BEATS.merge(at, beat, (a, b) -> () -> { a.run(); b.run(); }); }

    private static void shot(int at, String name) { on(at, () -> capture = name); }

    private static void lens(int at, java.util.function.Supplier<Vec3[]> where) {
        on(at, () -> { Vec3[] w = where.get(); TempestCamera.fix(w == null ? null : w[0], w == null ? null : w[1]); Minecraft.getInstance().options.hideGui = w != null; });
    }

    private static void plan(Minecraft mc, Cast cast, LastCutPayload cut) {
        String tag = cast.name().toLowerCase(java.util.Locale.ROOT) + "-";
        PreviewQuiet.check("RECKONING_CAST", cut.company().cast() == cast, "the film knows who came: " + cut.company().cast());
        if (BURST) { burst(mc, cut, tag); return; }
        if (LAST) {
            // Only his last line, the wave and his way up, and the hole taking him.
            on(12, () -> server(p -> PreviewQuiet.report("RECKONING_" + cast + " " + EndBattle.operatorStart(p, 9))));
            last(mc, cast, cut, tag);
            for (int at : new int[]{3, 8, 14, 22, 32, 50}) shot(cut.open() + at, String.format(java.util.Locale.ROOT, "%s11-it-opens-%02d.png", tag, at));
            on(cut.open() + 60, PreviewQuiet::quit);
            return;
        }
        if (HOLE) on(12, () -> server(p -> PreviewQuiet.report("RECKONING_" + cast + " " + EndBattle.operatorStart(p, 10))));
        else before(mc, cast, cut, tag);
        hole(mc, cast, cut, tag);
    }

    /** Only the blade bursting, in slow motion, the one it threw, and the others with them: a strip of it, everything on the one clock, and out. */
    private static void burst(Minecraft mc, LastCutPayload film, String tag) {
        int from = LastCutGeometry.BLAST, tend = film.tend();
        PreviewQuiet.check("RECKONING_RUNS", film.runs().size() == FRIENDS.size() && tend == LastCutGeometry.TEND, film.runs().size() + " run to them, " + tend + " ticks with them");
        for (int at : new int[]{-3, 1, 3, 6, 10, 15, 20, 26, 32, 38, 44, 49, 53, 57, 61, 65, 69, 73}) shot(from + at, String.format(java.util.Locale.ROOT, "%sburst-%02d.png", tag, at + 3));
        // The others: running in, on their knees, getting them up, and every face coming round.
        for (int at : new int[]{4, 12, 20, 30, 44, 56, 62, 68, 74, 80, 86, 91, 96, 100, 104, 108, 112, 116})
            shot(LastCutGeometry.TEND_AT + at, String.format(java.util.Locale.ROOT, "%stend-%03d.png", tag, at));
        // The two of them looking back, and him cracking.
        for (int at : new int[]{3, 9, 14, 19, 26, 40}) shot(LastCutGeometry.TEND_AT + tend + at, String.format(java.util.Locale.ROOT, "%sthen-%02d.png", tag, at));
        on(LastCutGeometry.TEND_AT + LastCutGeometry.TURN, () -> {
            for (LastCutGeometry.Run run : film.runs()) {
                var friend = mc.level.getEntity(run.who());
                Vec3 want = LastCutGeometry.running(run, film.land(), film.facing(), film.company().to(), LastCutClient.t(0));
                double off = friend == null ? 99 : friend.getPosition(0).subtract(want).horizontalDistance();
                var pose = com.jayptucker.heroesevolved.network.ClientArmPoseState.get(run.who());
                PreviewQuiet.check("RECKONING_BESIDE", off < .2 && pose == (LastCutGeometry.kneels(run.slot()) ? com.jayptucker.heroesevolved.ability.ArmPose.END_STEADY
                        : com.jayptucker.heroesevolved.ability.ArmPose.END_STAND_BY), String.format(java.util.Locale.ROOT, "place %d: %.2f off it, %s", run.slot(), off, pose));
            }
        });
        for (int at = from + 2; at <= LastCutGeometry.STOPPED; at += 6) on(at, () -> {
            var cut = LastCutClient.cut();
            float t = LastCutClient.t(0);
            // (On the arc within a tick: saving a photograph can hold a tick up, and the world's clock then steps two at once.)
            Vec3 want = null, me = mc.player.getPosition(0);
            for (int late = 0; late <= 1; late++) {
                Vec3 arc = LastCutGeometry.thrown(LastCutGeometry.front(cut.ground(), cut.facing()), cut.down(), cut.land(), t - late);
                if (want == null || arc.distanceTo(me) < want.distanceTo(me)) want = arc;
            }
            float gesture = com.jayptucker.heroesevolved.network.ClientArmPoseState.ageTicks(mc.player.getId());
            PreviewQuiet.check("RECKONING_THROWN", me.distanceTo(want) < .05 && Math.abs(gesture - LastCutGeometry.burst(t)) < 1.5,
                    String.format(java.util.Locale.ROOT, "t %.0f, %.1f ticks since the burst: %.2f off the arc, %.1f up, gesture %s %.1f ticks in", t, LastCutGeometry.burst(t),
                            me.distanceTo(want), want.y - cut.ground().y, com.jayptucker.heroesevolved.network.ClientArmPoseState.get(mc.player.getId()), gesture));
        });
        on(LastCutGeometry.CRACK + tend, () -> {
            PreviewQuiet.check("RECKONING_SLOW", LastCutClient.lag(0) == LastCutGeometry.HELD_BACK, "held back " + LastCutClient.lag(0) + " ticks");
            server(p -> PreviewQuiet.check("RECKONING_LANDED", p.position().distanceTo(LastCutClient.cut().land()) < .3, "the server has them down at " + p.position() + ", thrown to " + LastCutClient.cut().land()));
        });
        caught(film, tag);
        shot(film.over() - 4, tag + "then-90-they-come.png");
        on(film.over(), PreviewQuiet::quit);
    }

    /** Peter's hand on him: he goes for the one he threw, and is caught, and lifted, and the two of them walk up. Without Peter, him going down. */
    private static void caught(LastCutPayload film, String tag) {
        for (int at : film.company().cast().peter() ? new int[]{10, 14, 18, 21, 24, 27, 28, 30, 32, 34, 37, 40, 44, 49, 54, 60, 66, 73} : new int[]{34, 46, 54, 64, 72})
            shot(LastCutGeometry.CRACK + film.tend() + at, String.format(java.util.Locale.ROOT, "%sthen-c%02d.png", tag, at));
    }

    private static void before(Minecraft mc, Cast cast, LastCutPayload cut, String tag) {
        // (He goes down as much later as the others took with the one he threw.)
        int knelt = LastCutGeometry.KNELT + cut.tend();
        shot(5, tag + "00-gathered.png");
        shot(10, tag + "00-gathered-b.png");
        // Everyone at the heart, from over it.
        Vec3 g = cut.ground(), way = cut.facing();
        lens(22, () -> new Vec3[]{g.subtract(way.scale(7)).add(0, 9, 0), g.add(way.scale(4))});
        shot(24, tag + "00-stage-from-above.png");
        lens(26, () -> null);
        shot(LastCutGeometry.THRUST + 10, tag + "00-run-through.png");
        shot(LastCutGeometry.BLAST + 20, tag + "00-the-burst.png");
        shot(LastCutGeometry.LANDED + 3, tag + "00-thrown.png");
        shot(LastCutGeometry.TEND_AT + 40, tag + "00-they-see-to-them.png");
        shot(LastCutGeometry.TEND_AT + 114, tag + "00-they-look-round.png");
        shot(knelt - 6, tag + "00-wounded.png");
        // Their whole body from the side, on the ground (over his kneeling, which another run photographs).
        lens(knelt - 4, () -> {
            Vec3 me = mc.player.position(), off = way.cross(new Vec3(0, 1, 0)).normalize();
            return new Vec3[]{me.add(off.scale(3.4)).add(0, .9, 0), me.add(0, .7, 0)};
        });
        shot(knelt - 2, tag + "00-wounded-x-side.png");
        lens(knelt, () -> null);
        on(knelt - 5, () -> {
            var me = mc.player;
            // How far down the first thing under their middle is.
            var hit = mc.level.clip(new ClipContext(me.position().add(0, .5, 0), me.position().add(0, -20, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, me));
            double gap = me.getY() - hit.getLocation().y;
            PreviewQuiet.check("RECKONING_GROUNDED", !me.getAbilities().flying && Math.abs(gap) < .16,
                    String.format(java.util.Locale.ROOT, "wounded on the ground: %.2f over it, flying %s", gap, me.getAbilities().flying));
            double out = Math.hypot(g.x - .5, g.z - .5);
            PreviewQuiet.check("RECKONING_HEART", out < 12.5, String.format(java.util.Locale.ROOT, "he dies %.1f blocks from the island's middle", out));
        });
        caught(cut, tag);
        shot(cut.over() - 4, tag + "00c-they-come.png");
        int talk = cut.over();
        Line[] lines = ReckoningGeometry.lines(cast);
        for (int i = 0; i < lines.length; i++) {
            shot(talk + lines[i].at() + 9, tag + "0" + (i + 1) + "a-" + lines[i].key() + ".png");
            shot(talk + lines[i].at() + 62, tag + "0" + (i + 1) + "b-" + lines[i].key() + ".png");
        }
        // The whole scene from outside it, and their bodies head to foot (the lens fixed over the film's). With neither of them here nobody talks to him.
        Vec3 s = cut.ground(), f = cut.facing(), to = cut.company().to();
        if (lines.length > 1) {
            int mid = talk + lines[1].at() + 24;
            lens(mid, () -> new Vec3[]{s.add(f.scale(6.4)).add(to.scale(-.6)).add(0, 2.2, 0), s.add(f.scale(1)).add(to.scale(1.1)).add(0, .9, 0)});
            shot(mid + 2, tag + "0x-side-bodies.png");
            lens(mid + 4, () -> null);
        }
        int words = cut.words();
        shot(words + 40, tag + "10-last-words.png");
        shot(words + EndGeometry.WORD_AT[1] + 20, tag + "10a-listening.png");
        shot(words + EndGeometry.WORD_AT[2] + 20, tag + "10b-everyone.png");
        shot(words + EndGeometry.WORD_AT[3] + 40, tag + "10b-haunt-you.png");
        last(mc, cast, cut, tag);
    }

    /** What gets away from him, what he says of it, and his way up, as the film has them; and every head in the scene on him. */
    private static void last(Minecraft mc, Cast cast, LastCutPayload cut, String tag) {
        for (int at : new int[]{10, 24, 38, 52, 58, 62, 70, 80, 90, 98, 110, 130, 148, 160, 172, 190, 210, 230, 240, 254, 260, 270, 284, 290, 302, 310, 322, 330, 336, 340, 344, 352}) shot(cut.after() + at, String.format(java.util.Locale.ROOT, "%s10c-last-%03d.png", tag, at));
        for (int at : new int[]{8, EndGeometry.WAVE - 3, GripGeometry.THROWN + GripGeometry.LOOK + 2, EndGeometry.HAUNTS + 20, EndGeometry.WAVES[1] + 30, EndGeometry.HOLE_OPEN - 6}) if (!LAST || at > 10) on(cut.after() + at, () -> heads(mc, cast, cut, "a" + at));
        if (!LAST) for (Line line : ReckoningGeometry.lines(cast)) on(cut.over() + line.at() + 30, () -> heads(mc, cast, cut, line.key()));
        // Everyone at once from off to one side, as he goes: whose head faces where (the lens fixed over the film's).
        Vec3 s = cut.ground(), f = cut.facing(), to = cut.company().to();
        lens(cut.after() + 20, () -> new Vec3[]{s.add(f.scale(4)).add(to.scale(-8)).add(0, 4.5, 0), s.add(f.scale(4)).add(0, 1, 0)});
        shot(cut.after() + 22, tag + "10d-everyone-on-him.png");
        lens(cut.after() + 24, () -> null);
        lens(cut.after() + 273, () -> new Vec3[]{s.add(f.scale(7)).add(to.scale(-9)).add(0, 5, 0), s.add(f.scale(3.5)).add(0, 2.4, 0)});
        shot(cut.after() + 275, tag + "10e-everyone-up-at-him.png");
        lens(cut.after() + 276, () -> null);
    }

    /** Whether everyone in his death's scene faces him, body and head both, as drawn now. */
    private static void heads(Minecraft mc, Cast cast, LastCutPayload cut, String when) {
        Vec3 him = LastCutClient.sylar().position();
        List<Entity> all = new ArrayList<>(mc.level.players());
        for (Who who : new Who[]{Who.PETER, Who.CLAIRE}) if (LastCutClient.company(who) != null) all.add(LastCutClient.company(who));
        for (Entity e : all) {
            if (!(e instanceof net.minecraft.world.entity.LivingEntity body) || e.isSpectator()) continue;
            float to = LastCutGeometry.yaw(LastCutGeometry.facing(e.position(), him, cut.facing())), head = Math.abs(net.minecraft.util.Mth.wrapDegrees(body.yHeadRot - to)),
                    neck = Math.abs(net.minecraft.util.Mth.wrapDegrees(body.yHeadRot - body.yBodyRot)), eyes = (float) -Math.toDegrees(Math.atan2(him.y + 1.4 - e.getEyeY(), him.subtract(e.position()).horizontalDistance()));
            PreviewQuiet.check("RECKONING_HEADS", head < 14 && neck < 52 && Math.abs(e.getXRot() - Math.max(-64, eyes)) < 32,
                    String.format(java.util.Locale.ROOT, "%s, %s: head %.0f off him, %.0f round from the body, pitch %.0f where he is at %.0f", when, e.getName().getString(), head, neck, e.getXRot(), eyes));
        }
    }

    private static void hole(Minecraft mc, Cast cast, LastCutPayload cut, String tag) {
        shot(cut.open() + 10, tag + "11-it-opens.png");
        if (cast.claire()) shot(cut.inrush() + ReckoningGeometry.GASPS + 12, tag + "11-her-hands.png");
        if (cast.claire()) shot(cut.inrush() + ReckoningGeometry.HOLY + 6, tag + "11a-holy.png");
        if (cast == Cast.BOTH) for (int at = 1; at <= 11; at += 2) shot(cut.inrush() + ReckoningGeometry.LIFT + at, String.format(java.util.Locale.ROOT, "%s11b-picked-up-%02d.png", tag, at));
        int h = cut.inrush();
        Vec3 hold = cut.company().hold();
        java.util.function.Supplier<Vec3> right = () -> ReckoningGeometry.across(hold, LastCutClient.hole()).cross(new Vec3(0, 1, 0)).normalize();
        if (cast == Cast.BOTH) {
            shot(h + 8, tag + "12-hold-on.png");
            lens(h + 24, () -> new Vec3[]{hold.add(right.get().scale(4.2)).add(0, 1.6, 0), hold.add(ReckoningGeometry.across(hold, LastCutClient.hole()).scale(.7)).add(0, 1.7, 0)});
            shot(h + 27, tag + "12x-side-the-grip.png");
            on(h + 28, ReckoningPreview::palms);
            lens(h + 29, () -> null);
            shot(h + 54, tag + "12a-dont-let-go.png");
            shot(h + ReckoningGeometry.HERS + 12, tag + "12b-her-power.png");
            shot(h + ReckoningGeometry.HERS + 30, tag + "12b-her-power-b.png");
            on(h + ReckoningGeometry.HERS + 24, () -> lit(Who.CLAIRE, true));
            shot(h + ReckoningGeometry.HERS + ReckoningGeometry.HERS_FOR + 5, tag + "12b-her-power-c.png");
            shot(h + ReckoningGeometry.HIS + 20, tag + "12c-his-power.png");
            on(h + ReckoningGeometry.HIS + 28, () -> { lit(Who.PETER, true); lit(Who.CLAIRE, false); });
            shot(h + ReckoningGeometry.LOSES + 5, tag + "12c-his-power-b.png");
            shot(h + ReckoningGeometry.HIS + ReckoningGeometry.HIS_FOR + 4, tag + "12c-his-power-c.png");
            shot(h + ReckoningGeometry.SLIDE + 6, tag + "12d-their-arms.png");
            on(h + ReckoningGeometry.SLIDE + 14, ReckoningPreview::palms);
            shot(h + ReckoningGeometry.SLIDE + 20, tag + "12d-their-arms-b.png");
            shot(h + ReckoningGeometry.PLAYERS - 4, tag + "12d-their-arms-c.png");
            for (int i = 0; i < ReckoningGeometry.LOOKS; i++) {
                shot(h + ReckoningGeometry.PLAYERS + i * ReckoningGeometry.LOOK + 5, tag + "12e-player-" + i + "a.png");
                shot(h + ReckoningGeometry.PLAYERS + i * ReckoningGeometry.LOOK + 17, tag + "12e-player-" + i + "b.png");
            }
            for (int at = ReckoningGeometry.SLOW_FROM; at < ReckoningGeometry.STOP; at += 4) shot(h + at, String.format(java.util.Locale.ROOT, "%sstrip-%03d.png", tag, at));
            tries(h + ReckoningGeometry.STOP, h + ReckoningGeometry.TRY, tag);
            shot(h + ReckoningGeometry.GOES + 3, tag + "12z-she-goes.png");
            shot(h + ReckoningGeometry.GOES + 9, tag + "12z-she-goes-b.png");
            on(h + ReckoningGeometry.CRY, () -> PreviewQuiet.check("RECKONING_SLOW", Math.abs(LastCutClient.lag(0) - LastCutGeometry.HELD_BACK - 4 * com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.JOLT_EVERY) < .01,
                    "the slow motion held it back " + LastCutClient.lag(0) + " ticks, a whole number of jolts"));
            shot(h + ReckoningGeometry.CRY + 4, tag + "13-no.png");
            shot(h + ReckoningGeometry.CRY + 11, tag + "13a-no.png");
            shot(h + ReckoningGeometry.CHASE - 2, tag + "13b-she-goes-in.png");
            on(h + ReckoningGeometry.CHASE, () -> server(p -> PreviewQuiet.check("RECKONING_ORDER", !PeterData.get(p.server).crossed(), "Peter is still on the ground as she flies in")));
            shot(h + ReckoningGeometry.LEAP - 3, tag + "14-he-runs.png");
            shot(h + ReckoningGeometry.LEAP + 5, tag + "14a-he-leaps.png");
            shot(h + ReckoningGeometry.LEAP + 16, tag + "14b-after-her.png");
        } else if (cast != Cast.NONE) {
            shot(h + 10, tag + "12-the-shout.png");
            shot(h + ReckoningGeometry.ONE_TORN + 22, tag + "12a-their-power.png");
            on(h + ReckoningGeometry.ONE_TORN + 20, () -> lit(cast.peter() ? Who.PETER : Who.CLAIRE, true));
            shot(h + ReckoningGeometry.ONE_TORN + ReckoningGeometry.ONE_TORN_FOR + 4, tag + "12a-their-power-b.png");
            shot(h + ReckoningGeometry.ONE_PLAYERS + 10, tag + "12a-player-a.png");
            shot(h + ReckoningGeometry.ONE_PLAYERS + ReckoningGeometry.LOOK + 10, tag + "12a-player-b.png");
            tries(h + ReckoningGeometry.ONE_STOP, h + ReckoningGeometry.ONE_TRY, tag);
            shot(h + ReckoningGeometry.TORN + 6, tag + "12b-torn-off-their-feet.png");
            shot(h + ReckoningGeometry.TORN + 18, tag + "12c-in.png");
        }
        if (cast == Cast.NONE) halt(cut.halt(), tag);
        shot(cut.players() + 20, tag + "15-then-the-players.png");
        if (run + 1 >= CASTS.size()) for (int at : new int[]{36, 60, 80, 90}) shot(cut.players() + at, String.format(java.util.Locale.ROOT, "%s15-then-the-players-%02d.png", tag, at));
        on(cut.players() + 26, () -> server(p -> {
            PreviewQuiet.check("RECKONING_IN", (!cast.peter() || PeterData.get(p.server).crossed()) && (!cast.claire() || ClaireData.get(p.server).crossed()) && !BlackHole.held(p),
                    cast + ": whoever came is in the hole, and the player isn't yet");
        }));
        if (run + 1 < CASTS.size()) on(cut.players() + 30, ReckoningPreview::next);
        else {
            // (With somebody else who can stop time, they go first, and this client's own film has them go.)
            int own = HOLE_SWEEP + (OTHER ? com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.LEAD + com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.SWEEP_SPREAD : 0);
            if (OTHER) for (int at = HOLE_SWEEP - 12; at < HOLE_SWEEP + 30; at += 5) shot(cut.players() + at, String.format(java.util.Locale.ROOT, "%s15z-they-go-first-%03d.png", tag, at));
            shot(cut.players() + own, tag + "16-swept.png");
            on(cut.players() + own + 6, PreviewQuiet::quit);
        }
    }

    /** The shout, and what comes of it. */
    private static void tries(int stop, int tries, String tag) {
        for (int at : new int[]{4, 9, 14, 20, 25, 28, 31, 36}) shot(stop + at, String.format(java.util.Locale.ROOT, "%s12s-shout-%02d.png", tag, at));
        halt(tries, tag);
    }

    /** Whoever can stop time trying to: their clock, their power going, the clock torn up, and on their knees. */
    private static void halt(int from, String tag) {
        for (int at : new int[]{2, 5, 9, 13, 17, 21, 25, 30, 34, 39, 45, 51, 57, 63, 67, 71, 75, 80, 86}) shot(from + at, String.format(java.util.Locale.ROOT, "%s12t-halt-%02d.png", tag, at));
        on(from + 40, () -> {
            var holder = LastCutClient.holder();
            float glow = holder == null ? -1 : com.jayptucker.heroesevolved.client.effects.setpiece.TornPowerArt.glow(holder.getId(), 0);
            var pose = holder == null ? null : com.jayptucker.heroesevolved.network.ClientArmPoseState.get(holder.getId());
            PreviewQuiet.check("RECKONING_HALT", glow > 0 && pose == com.jayptucker.heroesevolved.ability.ArmPose.END_HALT, "it has their power before anything stops: " + pose + ", lit " + glow);
        });
    }

    private static final int HOLE_SWEEP = com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.SWEEP_FROM - com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.INRUSH_FROM + 8;

    /** Whether {@code who}'s body is lit by a power being torn out of it (and the wind blows). */
    private static void lit(Who who, boolean want) {
        var body = LastCutClient.company(who);
        float glow = body == null ? -1 : com.jayptucker.heroesevolved.client.effects.setpiece.TornPowerArt.glow(body.getId(), 0);
        PreviewQuiet.check("RECKONING_LIT", want ? glow > .5F && LastCutClient.wind(0) > .9F : glow == 0,
                String.format(java.util.Locale.ROOT, "%s's body lit %.2f (wanted %s), wind %.2f", who, glow, want ? "bright" : "dark", LastCutClient.wind(0)));
    }

    /** Where the drawn palms are, against where the server has their clasped hands: what CLASP_OUT, CLASP_UP and REACHED are measured from. */
    private static void palms() {
        var cut = LastCutClient.cut();
        if (cut == null || !(LastCutClient.company(Who.PETER) instanceof StoryActorEntity peter) || !(LastCutClient.company(Who.CLAIRE) instanceof StoryActorEntity claire)) return;
        Vec3 his = StoryActorRenderer.palm(peter), hers = StoryActorRenderer.palm(claire), hole = LastCutClient.hole(), hold = cut.company().hold();
        if (his == null || hers == null) { PreviewQuiet.report("RECKONING_PALMS FAIL not drawn"); return; }
        Vec3 across = ReckoningGeometry.across(hold, hole), right = across.cross(new Vec3(0, 1, 0)).normalize(), stream = ReckoningGeometry.stream(hold, hole);
        Vec3 out = hers.subtract(0, ReckoningGeometry.MIDDLE, 0);
        // His hands start up her arm and slide down it (ReckoningGeometry.slid): that far along the pull is meant.
        double slid = ReckoningGeometry.slid(LastCutClient.t(0) - cut.inrush());
        double apart = peter.position().add(his).add(stream.scale(slid)).distanceTo(claire.position().add(hers));
        PreviewQuiet.report(String.format(java.util.Locale.ROOT, "RECKONING_PALMS his: out %.3f up %.3f side %.3f; hers from her middle: along %.3f side %.3f up %.3f; stream pitch %.1f; apart %.3f",
                his.dot(across), his.y, his.dot(right), -out.dot(stream), out.dot(right), out.dot(right.cross(stream)), Math.toDegrees(Math.asin(stream.y)), apart));
        PreviewQuiet.check("RECKONING_GRIP", apart < .3, String.format(java.util.Locale.ROOT, "his palm is on her arm as drawn, %.2f along it (%.2f blocks off)", slid, apart));
    }

    @SubscribeEvent
    public static void photograph(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var to = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(to.getParent());
            shot.writeToFile(to);
            System.out.println("RECKONING_CAPTURE " + capture + " camera=" + mc.gameRenderer.getMainCamera().getPosition());
        } catch (Exception e) {
            PreviewQuiet.report("RECKONING FAIL couldn't photograph " + capture + ": " + e);
        }
        capture = null;
    }
}
