package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.newworld.CloudFall;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldAdmin;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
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
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * A real crossing into a real new world: the clouds, the gap and the town in it, the fall, what they are told as they get
 * up and the tracker; then the first town itself: from the air, its streets and its way out, the lab room by room, the
 * rooms under it (opened for the photographs, and shut again), the kitchen wall broken and patched, Peter's shop, the
 * barn, and the lamp by night from near and far. {@code -Ponly=fall,town,lab,below,store,barn,night} takes only those, and
 * {@code -Ponly=story} (never by itself) what tells a player where the story is: the tracker in the wild and in the town,
 * the Journal's page of it and its objectives, and the console's row;
 * {@code -Pseed=...} makes another world; {@code -Pdistance=N} sees N chunks. Run:
 * {@code ./gradlew runClient --init-script tools/first-town-preview.init.gradle}; photographs in
 * {@code build/first-town-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FirstTownPreview {
    private static final Set<String> ONLY = Set.of(System.getProperty("heroes.preview.only", "fall,town,lab,below,store,barn,night").split(","));
    /** Ticks into the clouds that are photographed. */
    private static final int[] CLOUDS = {2, 7, 13, 18, 22, 26, 29, 32, 36, 41, 46, 51, 57, 63};

    private interface Step { boolean run(Minecraft mc, ServerPlayer p); }
    private record Shot(String name) {}

    private static final List<Object> SCRIPT = new ArrayList<>();
    private static final AtomicInteger STATE = new AtomicInteger();   // 0 idle, 1 running, 2 done, 3 not yet
    private static boolean started, built, fell;
    private static int ticks, age, index, waitUntil, retries, clouds, falling;
    private static String pending;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.firsttown"); }
    private static boolean wants(String part) { return ONLY.contains(part); }

    // ------------------------------------------------------------------
    // Where to look from
    // ------------------------------------------------------------------

    /** A point in a drawing's own cells (whole numbers are the middles of blocks), in the world. */
    private static Vec3 in(BlockPos first, net.minecraft.world.level.block.Rotation turn, double x, double y, double z) {
        Vec3 r = switch (turn) { case CLOCKWISE_90 -> new Vec3(-z, y, x); case CLOCKWISE_180 -> new Vec3(-x, y, -z); case COUNTERCLOCKWISE_90 -> new Vec3(z, y, -x); default -> new Vec3(x, y, z); };
        return Vec3.atCenterOf(first).add(r);
    }
    private static Vec3 lot(ServerLevel w, TownPlan.Design design, double x, double y, double z) {
        TownPlan plan = FirstTown.plan(w);
        TownPlan.Lot lot = plan.lot(design);
        return in(plan.origin(lot), plan.turn(lot), x, y, z);
    }
    private static Vec3 lab(ServerLevel w, double x, double y, double z) { return lot(w, TownPlan.LAB, x, y, z); }
    private static Vec3 town(ServerLevel w, double u, double up, double v) {
        TownPlan plan = FirstTown.plan(w);
        BlockPos at = plan.at((int) Math.round(u), (int) Math.round(v));
        return new Vec3(at.getX() + .5, plan.lots().getFirst().ground() + 1 + up, at.getZ() + .5);
    }
    private static Vec3 lamp(ServerLevel w) { return lab(w, LabGeometry.LAMP[0], LabGeometry.LAMP[1], LabGeometry.LAMP[2]); }
    /** {@code off} blocks from the lamp toward {@code angle}, {@code up} over the ground there. */
    private static Vec3 afar(ServerLevel w, double off, double angle, double up) {
        Vec3 l = lamp(w);
        int x = (int) (l.x + Math.cos(angle) * off), z = (int) (l.z + Math.sin(angle) * off);
        w.getChunk(x >> 4, z >> 4);
        return new Vec3(x + .5, Math.max(w.getSeaLevel(), w.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z)) + up, z + .5);
    }

    // ------------------------------------------------------------------
    // The script
    // ------------------------------------------------------------------

    private static void build() {
        if (wants("fall")) {
            step(p -> { PreviewQuiet.report("FIRST_TOWN " + NewWorldAdmin.crossNow(p)); return true; });
            // The rest of the fall is photographed as it goes (render), until it is over.
            SCRIPT.add((Step) (mc, p) -> { fell |= Landfall.falling(p); return fell && !Landfall.falling(p); });
            SCRIPT.add(30);
            SCRIPT.add(new Shot("a-fall-tracker"));
        }
        step(p -> {
            ServerLevel w = NewWorld.world(p.getServer());
            if (!FirstTown.ready(w)) return false;
            PreviewQuiet.check("FIRST_TOWN_CHOSEN", FirstTown.plan(w) != null, FirstTownAdmin.status(p.getServer()));
            p.setGameMode(GameType.SPECTATOR);
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().options.hideGui = true;
                Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            });
            return true;
        });
        time(3000);
        if (wants("story")) story();
        if (wants("town")) {
            shot("b-town-1-air", 260, w -> town(w, 70, 70, 60), w -> town(w, 0, 0, -6));
            shot("b-town-2-above", 60, w -> town(w, 1, 150, 0), w -> town(w, 0, 0, 0));
            shot("b-town-3-green", 60, w -> town(w, 15, 9, 1), w -> town(w, 0, 6, -24));
            shot("b-town-4-lab-from-street", 80, w -> lab(w, 10, 8, -34), w -> lab(w, 10, 9, 12));
            shot("b-town-5-lab-front", 40, w -> lab(w, 10, 2, -13), w -> lab(w, 10, 7, 6));
            shot("b-town-6-lab-back", 40, w -> lab(w, 0, 13, 58), w -> lab(w, 10, 7, 22));
            shot("b-town-7-lab-side", 40, w -> lab(w, 44, 22, 34), w -> lab(w, 10, 6, 18));
            shot("b-town-8-way-out", 60, FirstTownPreview::start, FirstTownPreview::out);
            shot("b-town-9-last-lamp", 60, w -> out(w).add(back(w).scale(13)).add(0, 1, 0), w -> out(w).add(0, 2, 0));
            shot("b-town-a-back-from-lamp", 60, w -> out(w).add(back(w).scale(-12)).add(0, 4, 0), w -> start(w).add(0, 1, 0));
            shot("b-town-b-hall", 60, w -> town(w, -16, 12, 1), w -> town(w, 2, 7, -26));
        }
        if (wants("lab")) {
            shot("c-lab-1-map-room", 60, w -> lab(w, 7, 3.2, 12.5), w -> lab(w, 14.5, 1, 4.5));
            shot("c-lab-2-map-room-clocks", 30, w -> lab(w, 12.4, 2.4, 8), w -> lab(w, 10, 2.2, 17));
            shot("c-lab-3-telescope", 30, w -> lab(w, 5, 7.4, 13), w -> lab(w, 12, 8, 7));
            shot("c-lab-4-kitchen", 30, w -> lab(w, 12.7, 3.6, 20.6), w -> lab(w, 5, .9, 27));
            shot("c-lab-5-kitchen-back", 30, w -> lab(w, 12.4, 3.4, 29.6), w -> lab(w, 4, 1, 22));
            shot("c-lab-6-kitchen-his-wall", 30, w -> lab(w, 7, 2.6, 20.6), w -> lab(w, 7, 2, 31));
            shot("c-lab-7-scullery", 30, w -> lab(w, 15.3, 3.4, 20.6), w -> lab(w, 16.7, 1, 29));
            shot("c-lab-8-his-room", 30, w -> lab(w, 6.4, 8.2, 23), w -> lab(w, 4, 6, 29));
            shot("c-lab-9-lilys-room", 30, w -> lab(w, 10.3, 8, 29.4), w -> lab(w, 17, 6.8, 24));
            shot("c-lab-a-lilys-room-back", 30, w -> lab(w, 13.4, 8, 23.4), w -> lab(w, 15, 6.6, 30));
            shot("c-lab-b-lilys-room-bed", 30, w -> lab(w, 10.4, 8, 23.6), w -> lab(w, 18, 6.4, 29));
            shot("c-lab-c-passage", 30, w -> lab(w, 3, 7.8, 20.5), w -> lab(w, 16, 6.8, 20.5));
            wall(4);
            shot("c-lab-d-hole-inside", 30, w -> lab(w, 7, 2.8, 21), w -> lab(w, 7, 2.6, 31));
            shot("c-lab-e-hole-outside", 40, w -> lab(w, 11, 3.6, 42), w -> lab(w, 7, 3, 31));
            wall(5);
            shot("c-lab-f-patched-outside", 40, w -> lab(w, 11, 3.6, 42), w -> lab(w, 7, 3, 31));
            shot("c-lab-g-patched-inside", 30, w -> lab(w, 7, 2.8, 21), w -> lab(w, 7, 2.6, 31));
            wall(6);
        }
        if (wants("below")) {
            // What a player's own game is told is down there while it is hidden: rock.
            shot("d-below-0-hidden", 60, w -> below(w, 16.4, 3.8, 4.6), w -> below(w, 6, 1.4, 14));
            step(p -> { FirstTownAdmin.start(p.getServer(), p, 2); return true; });
            shot("d-below-1-first-room", 80, w -> below(w, 16.4, 3.9, 4.6), w -> below(w, 6, 1.2, 14));
            shot("d-below-2-wall-of-people", 30, w -> below(w, 10, 2.6, 6), w -> below(w, 10, 2.2, 17));
            shot("d-below-3-plans", 30, w -> below(w, 10.5, 3, 7.5), w -> below(w, 3, 2, 11));
            shot("d-below-4-second-room", 30, w -> below(w, 15.6, 3.8, 19.6), w -> below(w, 8, 1, 27));
            shot("d-below-5-chair", 30, w -> below(w, 10.4, 2.4, 19.6), w -> below(w, 10, 1.2, 25));
            shot("d-below-6-way-up", 30, w -> below(w, 10, 1.8, 7.5), w -> below(w, 14.4, 3, 6));
            step(p -> { FirstTownAdmin.start(p.getServer(), p, 3); return true; });
        }
        if (wants("store")) {
            shot("e-store-1-front", 60, w -> store(w, 3, 4, -11), w -> store(w, 7, 4, 3));
            shot("e-store-2-door-bench", 30, w -> store(w, 15, 2.6, -4.5), w -> store(w, 9, 1.4, 1));
            shot("e-store-3-counter", 30, w -> store(w, 12.4, 3.3, 4), w -> store(w, 3, 1.2, 7));
            shot("e-store-4-shelves", 30, w -> store(w, 2.4, 3.2, 4.2), w -> store(w, 12, 1.4, 7));
            shot("e-store-5-fallen-shelf", 30, w -> store(w, 9, 3, 7), w -> store(w, 9, 2, 2.6));
            shot("e-store-6-back-room", 30, w -> store(w, 9.4, 3.3, 10.3), w -> store(w, 2, 1, 13.6));
            shot("e-store-7-sitting-room", 30, w -> store(w, 2, 8, 3.4), w -> store(w, 11, 6.4, 7));
            shot("e-store-8-bedroom", 30, w -> store(w, 6.2, 8, 10.4), w -> store(w, 1.8, 6.4, 13.6));
            shot("e-store-9-from-his-door", 40, w -> store(w, 12, 2.2, .6), FirstTownPreview::site);
            shot("e-store-a-lot-and-shop", 40, w -> site(w).add(back(w).scale(-22)).add(0, 6, 0).add(street(w).scale(16)), w -> store(w, 9, 2, 1));
        }
        if (wants("barn")) {
            // Going there is what makes its land; it goes up once all of that is there.
            step(p -> { ServerLevel w = NewWorld.world(p.getServer()); return FirstTown.barn(w) == null || FirstTown.Data.of(w).barnUp; });
            shot("f-barn-1-from-the-wheat", 200, w -> barn(w, 22, 6, -26), w -> barn(w, 7, 4, 8));
            shot("f-barn-2-town-from-the-door", 60, w -> barn(w, 7.5, 2.4, 1), w -> lamp(w));
            shot("f-barn-3-look-back", 60, w -> barn(w, 7, 1, -25).add(0, 1.4, 0), w -> lamp(w));
            shot("f-barn-4-drawings", 40, w -> barn(w, 11.6, 3, 9.5), w -> barn(w, 2, 2.4, 10.5));
            shot("f-barn-5-table", 30, w -> barn(w, 4, 3.4, 12.5), w -> barn(w, 10, 1, 7));
            shot("f-barn-6-beds", 30, w -> barn(w, 7.5, 2.8, 9), w -> barn(w, 7.5, 1.4, 19));
            shot("f-barn-7-loft", 30, w -> barn(w, 6, 7.2, 12.8), w -> barn(w, 9, 5.6, 20));
            shot("f-barn-8-the-way", 100, w -> out(w).add(back(w).scale(6)).add(0, 3, 0), w -> bend(w));
            shot("f-barn-9-on-the-way", 80, w -> bend(w).add(0, 2, 0), w -> barn(w, 7, 2, 0));
            shot("f-barn-a-air", 160, w -> barn(w, 60, 46, -60), w -> barn(w, 7, 0, -14));
        }
        if (wants("night")) {
            time(18000);
            shot("g-night-1-town", 160, w -> town(w, 70, 60, 60), w -> town(w, 0, 6, -6));
            shot("g-night-2-lab", 60, w -> lab(w, 10, 5, -30), w -> lab(w, 10, 13, 12));
            for (int i = 0; i < 3; i++) { SCRIPT.add(70); SCRIPT.add(new Shot("g-night-3-lab-turn-" + i)); }
            step(p -> { p.setGameMode(GameType.CREATIVE); p.getAbilities().flying = true; p.onUpdateAbilities(); return true; });   // the cat comes for no spectator
            shot("g-night-4-boards", 60, w -> lab(w, 10.4, 3.4, 9.4), w -> lab(w, 14, .4, 5.8));
            shot("g-night-5-cat", 40, w -> lab(w, 12.4, 2.4, 8.4), w -> lab(w, 12.6, .9, 5));
            step(p -> { p.setGameMode(GameType.SPECTATOR); return true; });
            shot("g-night-6-bench-sky", 40, w -> store(w, 9, 1.4, 1.2), w -> store(w, 16, 9, -10));
            shot("g-night-7-from-180", 200, w -> afar(w, 180, 2.2, 9), w -> lamp(w));
            shot("g-night-8-from-550", 260, w -> afar(w, 550, 2.6, 3), w -> lamp(w));
            for (int i = 0; i < 3; i++) { SCRIPT.add(70); SCRIPT.add(new Shot("g-night-8-from-550-" + i)); }
            shot("g-night-9-from-1300", 260, w -> afar(w, 1300, .7, 26), w -> lamp(w));
            if (wants("barn")) shot("g-night-a-barn", 160, w -> barn(w, 7.5, 2.4, 1), w -> lamp(w));
        }
    }

    /** Somebody who has just crossed: what they are told, by everything that tells them. */
    private static void story() {
        step(p -> {
            PreviewQuiet.report("FIRST_TOWN " + NewWorldAdmin.crossNow(p));
            p.getServer().getCommands().performPrefixedCommand(p.getServer().createCommandSourceStack(), "heroesevolved newworld land");
            return true;
        });
        SCRIPT.add((Step) (mc, p) -> !Landfall.falling(p) && p.level() == NewWorld.world(p.getServer()));
        step(p -> {
            p.setGameMode(GameType.CREATIVE);
            com.jayptucker.heroesevolved.journal.Objectives.reset(p);
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), 90, -8);
            Minecraft.getInstance().execute(() -> { Minecraft.getInstance().options.hideGui = false; Minecraft.getInstance().options.guiScale().set(3); Minecraft.getInstance().resizeDisplay(); });
            return true;
        });
        SCRIPT.add(260);
        step(p -> {
            String lead = com.jayptucker.heroesevolved.story.StoryLead.next(p);
            PreviewQuiet.check("STORY_LEAD", lead.contains("white dome"), lead);
            PreviewQuiet.check("STORY_TRACK", com.jayptucker.heroesevolved.reborn.Reborn.track(p).to().isPresent(), String.valueOf(com.jayptucker.heroesevolved.reborn.Reborn.track(p)));
            return true;
        });
        SCRIPT.add(new Shot("h-story-1-in-the-wild"));
        page(0, "h-story-2-objectives");
        page(1, "h-story-3-reborn");
        // Into the town by its street, as anybody comes in.
        step(p -> {
            Vec3 at = start(NewWorld.world(p.getServer()));
            NewWorld.moving(p, () -> p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0));
            com.jayptucker.heroesevolved.guidance.GuidanceService.apply(p, 1, 0);
            return true;
        });
        SCRIPT.add(300);
        SCRIPT.add(new Shot("h-story-4-in-the-town"));
        page(0, "h-story-5-objectives-in-the-town");
        page(1, "h-story-6-reborn-in-the-town");
        step(p -> {
            Minecraft.getInstance().execute(() -> com.jayptucker.heroesevolved.gui.screen.AdminScreen.showStory(com.jayptucker.heroesevolved.reborn.RebornAdmin.ROW));
            com.jayptucker.heroesevolved.admin.AdminService.open(p);
            return true;
        });
        SCRIPT.add(40);
        SCRIPT.add(new Shot("h-story-7-console"));
        step(p -> {
            p.setGameMode(GameType.SPECTATOR);
            Minecraft.getInstance().execute(() -> { Minecraft.getInstance().setScreen(null); Minecraft.getInstance().options.hideGui = true; });
            return true;
        });
    }
    /** The Journal, open on {@code chapter}. */
    private static void page(int chapter, String name) {
        step(p -> {
            Minecraft.getInstance().execute(() -> {
                com.jayptucker.heroesevolved.gui.screen.JournalScreen.openAt(chapter);
                com.jayptucker.heroesevolved.gui.screen.JournalScreen.open(null);
            });
            return true;
        });
        SCRIPT.add(25);
        SCRIPT.add(new Shot(name));
        step(p -> { Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null)); return true; });
        SCRIPT.add(5);
    }

    private static Vec3 below(ServerLevel w, double x, double y, double z) {
        Downstairs.Rooms r = Downstairs.under(FirstTown.plan(w));
        return in(r.origin(), r.turn(), x, y, z);
    }
    private static Vec3 store(ServerLevel w, double x, double y, double z) { return lot(w, TownPlan.STORE, x, y, z); }
    private static Vec3 barn(ServerLevel w, double x, double y, double z) {
        Barn.Spot s = FirstTown.barn(w);
        return s == null ? lamp(w) : in(s.origin(), s.turn(), x, y, z);
    }
    /** Where the way to the barn turns for it, past the last lamp. */
    private static Vec3 bend(ServerLevel w) {
        Barn.Spot s = FirstTown.barn(w);
        if (s == null) return out(w).add(back(w).scale(-18));
        int x = s.bend().getX(), z = s.bend().getZ();
        w.getChunk(x >> 4, z >> 4);
        return new Vec3(x + .5, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1.6, z + .5);
    }
    /** The middle of the lot kept for the building site. */
    private static Vec3 site(ServerLevel w) {
        var box = FirstTown.plan(w).held(TownPlan.SITE).box();
        return Vec3.atCenterOf(box.getCenter().atY(box.minY())).add(0, 2, 0);
    }
    /** The last lamp, at a walker's height; the way back into town from it; and the street in front of the kept lot. */
    private static Vec3 out(ServerLevel w) { return Vec3.atCenterOf(FirstTown.plan(w).edge().at()).add(0, 2, 0); }
    private static Vec3 back(ServerLevel w) { Direction o = FirstTown.plan(w).edge().out(); return new Vec3(-o.getStepX(), 0, -o.getStepZ()); }
    private static Vec3 street(ServerLevel w) {
        Vec3 to = store(w, 7, 0, -10).subtract(store(w, 7, 0, 0));
        return new Vec3(to.x, 0, to.z).normalize();
    }
    private static Vec3 start(ServerLevel w) { return site(w).add(street(w).scale(13)).add(0, 1.5, 0); }

    private static void step(java.util.function.Predicate<ServerPlayer> what) { SCRIPT.add((Step) (mc, p) -> what.test(p)); }
    private static void time(int at) { step(p -> { p.getServer().overworld().setDayTime(at); return true; }); SCRIPT.add(10); }
    private static void wall(int variant) { step(p -> { PreviewQuiet.report("FIRST_TOWN " + FirstTownAdmin.start(p.getServer(), p, variant)); return true; }); }
    private static void shot(String name, int wait, Function<ServerLevel, Vec3> from, Function<ServerLevel, Vec3> to) {
        SCRIPT.add((Step) (mc, p) -> {
            ServerLevel w = NewWorld.world(p.getServer());
            Vec3 at = from.apply(w), look = to.apply(w);
            NewWorld.moving(p, () -> p.teleportTo(w, at.x, at.y - 1.6, at.z, 0, 0));
            mc.execute(() -> TempestCamera.fix(at, look));
            return true;
        });
        SCRIPT.add(wait);
        SCRIPT.add(new Shot(name));
    }

    // ------------------------------------------------------------------
    // Running it
    // ------------------------------------------------------------------

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(Integer.getInteger("heroes.preview.distance", 12));
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            mc.options.fov().set(70);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("FirstTown-" + System.currentTimeMillis(),
                    new LevelSettings("First town preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(Long.getLong("heroes.preview.seed", 20261222L), true, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        ++age;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (age == 104) { server.execute(() -> PrologueService.skip(server.getPlayerList().getPlayer(id))); return; }
        if (age == 110) {
            server.execute(() -> PreviewQuiet.guard("start", () -> {
                CryoChamberService.release(server.getPlayerList().getPlayer(id));
                com.jayptucker.heroesevolved.guidance.GuidanceService.apply(server.getPlayerList().getPlayer(id), 1, 0);   // no field notes over the tracker
                server.overworld().setDayTime(3_000);
                server.overworld().setWeatherParameters(240000, 0, false, false);
            }));
            return;
        }
        if (age < 200) return;
        if (!built) { build(); built = true; }
        if (falling >= 0 && wants("fall") && index <= 1) { mc.options.hideGui = false; if (fell) falling++; }
        else mc.getToasts().clear();
        if (age < waitUntil || pending != null) return;
        if (index == Integer.MAX_VALUE) return;
        if (index >= SCRIPT.size()) {
            index = Integer.MAX_VALUE;
            PreviewQuiet.quit();
            return;
        }
        Object item = SCRIPT.get(index);
        if (item instanceof Integer n) { waitUntil = age + n; index++; return; }
        if (item instanceof Shot s) { pending = s.name() + ".png"; index++; return; }
        Step step = (Step) item;
        switch (STATE.get()) {
            case 0 -> {
                STATE.set(1);
                server.execute(() -> {
                    try { STATE.set(step.run(mc, server.getPlayerList().getPlayer(id)) ? 2 : 3); }
                    catch (RuntimeException error) { error.printStackTrace(); PreviewQuiet.report("FIRST_TOWN FAIL step " + index + " threw " + error); STATE.set(2); }
                });
            }
            case 2 -> { STATE.set(0); retries = 0; index++; }
            case 3 -> {
                STATE.set(0);
                waitUntil = age + 5;
                if (++retries > 600) { PreviewQuiet.report("FIRST_TOWN FAIL timed out at step " + index); retries = 0; index++; }
            }
            default -> { }
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (!on()) return;
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        // The clouds and the fall go by on their own clock.
        if (CloudFall.on() && clouds < CLOUDS.length && CloudFall.age(partial) >= CLOUDS[clouds]) {
            take(String.format(Locale.ROOT, "a-clouds-%02d.png", CLOUDS[clouds]));
            if (++clouds == CLOUDS.length) PreviewQuiet.report("FIRST_TOWN clouds: " + CloudFall.frames() + " frames");
        } else if (!CloudFall.on() && clouds > 0 && falling >= 0 && falling % 20 == 0 && index <= 1) {
            take(String.format(Locale.ROOT, "a-fall-%04d.png", falling));
            falling++;
        }
        if (pending == null) return;
        take(pending);
        pending = null;
        waitUntil = age + 4;
    }

    private static void take(String name) {
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var file = mc.gameDirectory.toPath().resolve("screenshots").resolve(name);
            Files.createDirectories(file.getParent());
            image.writeToFile(file);
        } catch (Exception error) { PreviewQuiet.report("FIRST_TOWN FAIL no photograph " + name + ": " + error); }
    }
}
