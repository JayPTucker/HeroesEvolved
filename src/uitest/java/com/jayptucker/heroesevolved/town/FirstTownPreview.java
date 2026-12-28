package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.gifted.GuardGeometry;
import com.jayptucker.heroesevolved.gifted.GuardStage;
import com.jayptucker.heroesevolved.nights.NightStage;
import net.minecraft.world.entity.EntityType;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.newworld.LoadingFall;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldAdmin;
import com.jayptucker.heroesevolved.reborn.CrashStage;
import com.jayptucker.heroesevolved.reborn.LabStage;
import com.jayptucker.heroesevolved.reborn.CallStage;
import com.jayptucker.heroesevolved.reborn.RebornStage;
import com.jayptucker.heroesevolved.reborn.NoonStage;
import com.jayptucker.heroesevolved.reborn.ShipStage;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.FilmRoll;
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
 * A real crossing into a real new world: the loading fall, the fall, what they are told as they get
 * up and the tracker; then the first town itself: from the air, its streets and its way out, the lab room by room, the
 * rooms under it (opened for the photographs, and shut again), the kitchen wall broken and patched, Peter's shop, the
 * barn, and the lamp by night from near and far. {@code -Ponly=fall,town,lab,below,store,barn,night} takes only those, and
 * {@code -Ponly=story} (never by itself) what tells a player where the story is: the tracker in the wild and in the town,
 * the Journal's page of it and its objectives, and the console's row; {@code -Ponly=people} (never by itself either) Lily at the
 * door, the kitchen table, her tour walked from stop to stop, Peter, his shop and his bench ({@code reborn/RebornStage});
 * {@code -Ponly=asks} Lily asked for her tour without the one it takes, with them, and once it is over;
 * {@code -Ponly=shopdoor} how he and a Worldwalker find out what Hiro's hilt opens, and the door itself: turned, seen through from every side, walked through, by night and in the Nether;
 * {@code -Ponly=peter} what he says of the land, the nights, the ground and the sun, a friend coming in on it, and the box each is read in;
 * {@code -Ponly=supper}, {@code quiet} and {@code under} Chapter Two at Guynorman's, one after another ({@code reborn/LabStage});
 * {@code -Ponly=girders} and {@code -Ponly=beam} the story's films, {@code -Ponly=nights} the Endborn's nights and the fallen
 * light ({@code nights/NightStage}), {@code -Ponly=guards} how gifted creatures guard themselves ({@code gifted/GuardStage}), {@code -Ponly=ship} the story at the ship ({@code reborn/ShipStage}), {@code -Ponly=noonday} the ending, {@code -Ponly=door} only the last scene of it, and with {@code ,home} what comes after ({@code reborn/NoonStage});
 * {@code -Pseed=...} makes another world; {@code -Pdistance=N} sees N chunks. Run:
 * {@code ./gradlew runClient --init-script tools/first-town-preview.init.gradle}; photographs in
 * {@code build/first-town-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FirstTownPreview {
    private static final Set<String> ONLY = Set.of(System.getProperty("heroes.preview.only", "fall,town,lab,below,store,barn,night").split(","));
    /** Ticks into the loading fall that are photographed. */
    private static final int[] LOADING = {2, 8, 14, 20, 26, 34, 40, 48, 56, 64, 80, 95};
    /** Ticks into the volume's title that are photographed: over the lettering, over them, then up to the town. */
    private static final int[] TITLED = {160, 259, 300, 330, 350, 365, 380, 395, 410, 425, 440, 455, 470, 485, 500, 515, 530, 545, 560, 574, 590};
    /** Every tick of the title from here on too, for a clip ({@code -Pframes=280}). */
    private static final int FRAMES = Integer.getInteger("heroes.preview.frames", 0);

    private interface Step { boolean run(Minecraft mc, ServerPlayer p); }
    private record Shot(String name) {}

    private static final List<Object> SCRIPT = new ArrayList<>();
    private static final AtomicInteger STATE = new AtomicInteger();   // 0 idle, 1 running, 2 done, 3 not yet
    private static boolean started, built, fell;
    private static int ticks, age, index, waitUntil, retries, loading, titled, framed, falling, girders, leaving, beams, colds, halls, doors;
    /** Ticks into "NO!" and into the run out of town that are photographed. */
    private static final int[] GIRDERS = {30, 100, 140, 147, 152, 158, 164, 172, 180, 188, 194, 200, 203, 206, 212, 220, 230, 240, 250, 254, 266, 280, 290, 298, 310, 322, 346, 398, 412, 440, 470, 490, 500, 530, 552, 566, 580, 588, 594, 600, 606, 612, 622, 636, 650},
            LEAVING = {8, 24, 50, 74, 94, 112, 146, 170, 188, 205, 220, 246, 262, 280, 300, 318, 364, 385, 415},
            BEAM = {4, 18, 30, 40, 46, 54, 62, 72, 80, 88, 96, 104, 107, 109, 112, 116, 124, 134, 146, 153, 160, 172, 190, 198, 203, 207, 212, 220, 230, 250};
    /** Ticks into Noonday's locked hall, and into its iron door and the title, that are photographed. */
    private static final int[] HALL = {4, 30, 54, 80, 104, 116, 136, 168, 196, 204, 216, 228, 240, 258, 272, 282, 300, 330, 370, 410, 450, 470, 500, 514, 522, 534, 546, 556, 566, 578},
            DOOR = {4, 30, 56, 70, 98, 138, 194, 220, 246, 258, 264, 276, 288, 294, 300, 316, 334, 342, 356, 372, 382, 406, 434, 452, 472, 480, 492, 502, 512, 524, 536, 546, 554, 562, 566, 572,
                    580, 593, 606, 612, 617, 622, 627, 632, 638, 645, 652, 660, 668, 676, 684, 692, 700, 710, 720, 730, 740, 751, 755, 757, 759, 761, 763, 767, 773, 779, 789, 799, 803, 811, 819,
                    826, 830, 832, 834, 837, 841, 845, 851, 857, 861, 867, 875, 885, 895, 901, 909, 919, 931, 945, 961, 972, 979, 991, 1007, 1019, 1025, 1041, 1055, 1069, 1099, 1139, 1171, 1179,
                    1195, 1213, 1221, 1239, 1263, 1269, 1289, 1309, 1329, 1343, 1353, 1363, 1383, 1407, 1417, 1431, 1443, 1447, 1451, 1455, 1459, 1463, 1467, 1471, 1476, 1479, 1481, 1487, 1491,
                    1495, 1501, 1503, 1509, 1513, 1517, 1521, 1529, 1537, 1542, 1545, 1547, 1549, 1553, 1559, 1565, 1575, 1589, 1598, 1603, 1609, 1617, 1625, 1633, 1637, 1643, 1651, 1661, 1671,
                    1677, 1685, 1695, 1702, 1705, 1713, 1721, 1727, 1733, 1739, 1743, 1749, 1757, 1765, 1775, 1791, 1809, 1821, 1829, 1845, 1859, 1865, 1873, 1883, 1895, 1905, 1929, 1953, 1975,
                    1995, 2015, 2029, 2041, 2053, 2067, 2083, 2103, 2124, 2139, 2155, 2167, 2171, 2175, 2181, 2186, 2191, 2197, 2204, 2211, 2219, 2227, 2235, 2243, 2251, 2259, 2265, 2268, 2271,
                    2276, 2282, 2289, 2296, 2303};
    /** Ticks into Lily being taken that are photographed. */
    private static final int[] COLD = {6, 20, 34, 44, 50, 66, 84, 100, 106, 116, 124, 130, 146, 160, 168, 196, 226, 252, 258, 272, 290, 312, 332, 337, 346, 352, 358, 364, 372, 382, 392, 398, 401, 405, 412, 424, 440, 458, 466, 476, 490, 500, 512, 521};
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

    /** How much of the land the lens sees now this game has been sent: the columns in front of it, as far as is drawn. */
    private static String sent(Minecraft mc) {
        var camera = mc.gameRenderer.getMainCamera();
        Vec3 eye = camera.getPosition(), look = new Vec3(camera.getLookVector().x, 0, camera.getLookVector().z).normalize();
        int far = mc.options.getEffectiveRenderDistance(), all = 0, here = 0;
        for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) {
            double dx = x * 16, dz = z * 16, d = Math.hypot(dx, dz);
            if (d > far * 16 - 16 || d > 24 && (dx * look.x + dz * look.z) / d < .77) continue;
            all++;
            if (mc.level.hasChunk(((int) Math.floor(eye.x) >> 4) + x, ((int) Math.floor(eye.z) >> 4) + z)) here++;
        }
        return here + " of " + all + " chunks in sight are here, the lens at " + BlockPos.containing(eye).toShortString();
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
        if (wants("people")) people();
        if (wants("asks")) asks();
        if (wants("peter")) peter();
        if (wants("shopdoor")) shopDoor();
        if (wants("crash")) crash();
        if (wants("bell")) bell();
        if (wants("mainstreet")) mainStreet();
        if (wants("nightcall")) nightCall();
        if (wants("counted")) counted();
        if (wants("supper")) supper();
        if (wants("quiet")) quiet();
        if (wants("under")) under();
        if (wants("girders")) girders();
        if (wants("girdersfilm")) girdersFilm();
        if (wants("feltfilm")) feltFilm();
        if (wants("beam")) beam();
        if (wants("nights")) nights();
        if (wants("guards")) guards();
        if (wants("ship")) ship();
        if (wants("runfilm")) runFilm();
        if (wants("handsfilm")) handsFilm();
        if (wants("knowsfilm")) knowsFilm();
        if (wants("coldfilm")) coldFilm();
        if (wants("noonday")) noonday();
        if (wants("door")) door();
        if (wants("hallfilm")) hallFilm();
        if (wants("doorfilm")) doorFilm();
        if (wants("home")) home();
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
            Minecraft.getInstance().execute(() -> com.jayptucker.heroesevolved.gui.screen.AdminScreen.showLine("town"));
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
    private static Vec3 marked(ServerLevel w, String name, double up) { return Vec3.atBottomCenterOf(RebornStage.marked(w, name, 0)).add(0, up, 0); }
    /** Their face, from {@code far} in front and a little to the side. */
    private static Function<ServerLevel, Vec3> before(java.util.function.Supplier<StoryActorEntity> who, double far, double side) {
        return w -> {
            StoryActorEntity a = who.get();
            if (a == null) { PreviewQuiet.report("FIRST_TOWN FAIL nobody to photograph"); return town(w, 0, 4, 0); }
            Vec3 f = Vec3.directionFromRotation(0, a.getYHeadRot());
            return a.getEyePosition().add(f.scale(far)).add(new Vec3(-f.z, 0, f.x).scale(side)).add(0, .1, 0);
        };
    }
    private static Function<ServerLevel, Vec3> face(java.util.function.Supplier<StoryActorEntity> who) { return w -> who.get() == null ? town(w, 0, 4, 0) : who.get().getEyePosition().add(0, -.15, 0); }
    /** Seen from {@code from} without moving the player: they are in the scene. */
    private static void see(String name, int wait, Function<ServerLevel, Vec3> from, Function<ServerLevel, Vec3> to) {
        SCRIPT.add((Step) (mc, p) -> { Vec3 at = from.apply(p.serverLevel()), look = to.apply(p.serverLevel()); mc.execute(() -> TempestCamera.fix(at, look)); return true; });
        SCRIPT.add(wait);
        SCRIPT.add(new Shot(name));
    }
    private static void until(String line, int wait) { step(p -> RebornStage.until(p, line)); SCRIPT.add(wait); }
    /** The world's clock at {@code n} times its pace, for a walk. */
    private static void pace(float n) { step(p -> { p.getServer().tickRateManager().setTickRate(20 * n); return true; }); }

    /** Everyone of Volume Two's first day, played through as one player would. */
    private static void people() {
        step(p -> {
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty()
                    .replaceWithUnlockedPower(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID));   // the one the blade broke in
            com.jayptucker.heroesevolved.story.companion.PeterStage.crossed(p.getServer());
            PreviewQuiet.report("FIRST_TOWN " + NewWorldAdmin.crossNow(p));
            p.getServer().getCommands().performPrefixedCommand(p.getServer().createCommandSourceStack(), "heroesevolved newworld land");
            return true;
        });
        SCRIPT.add((Step) (mc, p) -> !Landfall.falling(p) && p.level() == NewWorld.world(p.getServer()));
        step(p -> {
            p.setGameMode(GameType.CREATIVE);
            com.jayptucker.heroesevolved.guidance.GuidanceService.apply(p, 1, 0);
            Minecraft.getInstance().execute(() -> { Minecraft.getInstance().options.hideGui = false; Minecraft.getInstance().options.guiScale().set(3); Minecraft.getInstance().resizeDisplay(); });
            RebornStage.stand(p, "lily_waits", 0, lab(p.serverLevel(), 10, 1, -8));
            return true;
        });
        SCRIPT.add(120);
        // Lily, outside his door.
        step(p -> { Vec3 at = lab(p.serverLevel(), 12, .1, -4); p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0); return RebornStage.lily() != null; });
        SCRIPT.add(50);
        see("i-people-00-his-front", 10, w -> lab(w, 10, 12, -16), w -> lab(w, 10, 0, -1));
        see("i-people-01-lily-waits", 10, w -> lab(w, 8, 2.4, -7), w -> lab(w, 12.6, 1.4, 0));
        see("i-people-02-lily", 5, before(RebornStage::lily, 2.4, .7), face(RebornStage::lily));
        step(p -> { RebornStage.hail(p); return true; });
        SCRIPT.add(70);
        SCRIPT.add(new Shot("i-people-03-lily-talks"));
        step(p -> { RebornStage.through(p); return true; });
        // The table.
        step(p -> { PreviewQuiet.check("BLADE", com.jayptucker.heroesevolved.endgame.BladeWounds.on(p), "still in them at his door"); RebornStage.stand(p, "table_player", 0, marked(p.serverLevel(), "table_middle", 0)); return true; });
        SCRIPT.add(60);
        step(p -> { RebornStage.table(p); return true; });
        step(RebornStage::talking);
        SCRIPT.add(50);
        see("i-people-04-table", 10, w -> lab(w, 12.4, 3.5, 20.8), w -> lab(w, 6, 1.4, 25.6));
        see("i-people-05-guynorman", 5, before(RebornStage::guy, 2.6, .6), face(RebornStage::guy));
        until("One piece", 50);
        see("i-people-06-splinter", 5, w -> marked(w, "table_dish", 0).add(marked(w, "table_player", 0).subtract(marked(w, "table_dish", 0)).multiply(.45, 0, .45)).add(0, 1, 0), w -> marked(w, "table_dish", 0));
        until("Nobody saw", 60);
        see("i-people-07-any-face", 5, w -> lab(w, 12.4, 2.8, 22), w -> lab(w, 6.6, 1.6, 25));
        until("Dad. They fell", 40);
        see("i-people-08-lily-at-the-table", 5, before(RebornStage::lily, 2.6, -.7), face(RebornStage::lily));
        until("Nobody else is on it", 40);
        SCRIPT.add(new Shot("i-people-09-radios"));
        step(p -> { RebornStage.through(p); PreviewQuiet.check("PATCHED", RebornStage.at(p, com.jayptucker.heroesevolved.reborn.Beat.PATCHED) && !com.jayptucker.heroesevolved.endgame.BladeWounds.on(p), "They have a radio, and the steel is out of sight"); RebornStage.photograph(p); return true; });
        SCRIPT.add(60);
        see("i-people-10-his-photograph", 20, w -> marked(w, "photograph", .7).add(lab(w, 10, 0, 10).subtract(lab(w, 12, 0, 3)).normalize().scale(2.4)), w -> marked(w, "photograph", .4));
        // The tour, walked.
        step(p -> { Vec3 at = lab(p.serverLevel(), 12, .1, -4); p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0); return true; });
        SCRIPT.add(160);
        step(p -> { RebornStage.redshift(p, true); RebornStage.hail(p); return RebornStage.until(p, "Right. Grocer"); });
        SCRIPT.add(10);
        step(p -> { RebornStage.through(p); return true; });
        SCRIPT.add(130);
        see("i-people-11-walking", 1, before(RebornStage::lily, 4, 1.4), face(RebornStage::lily));
        String[] stops = {"grocer", "post-office", "town-hall", "diner"};
        String[] lines = {"Here. I got you", "Post office", "Town hall", "They come at night"};
        for (int i = 0; i < 4; i++) {
            pace(3); step(RebornStage::follow); pace(1);
            until(lines[i], 45);
            see("i-people-12-" + stops[i], 5, before(RebornStage::lily, 3.4, 1.2), face(RebornStage::lily));
            step(p -> { RebornStage.through(p); return true; });
            SCRIPT.add(12);
            if (i == 0) { step(RebornStage::talking); SCRIPT.add(50); SCRIPT.add(new Shot("i-people-13-her-question")); step(p -> { RebornStage.through(p); return true; }); SCRIPT.add(6); }
        }
        pace(3); step(RebornStage::follow); pace(1);
        SCRIPT.add(20);
        see("i-people-14-petrelli-and-bennet", 10, w -> store(w, 3, 3, -8), w -> store(w, 7, 3.4, 2));
        // Peter.
        step(p -> { RebornStage.stand(p, "shop_player", 0, marked(p.serverLevel(), "shop_counter", 0)); return true; });
        step(p -> RebornStage.withPeter());
        SCRIPT.add(60);
        see("i-people-15-out-of-the-back", 5, w -> store(w, 12.4, 3.2, 3.6), w -> store(w, 4, 1.4, 7.4));
        until("Look at you", 45);
        see("i-people-16-its-peter", 5, before(RebornStage::peter, 2.2, .6), face(RebornStage::peter));
        until("I had her by the arm", 60);
        see("i-people-17-forty-one-years", 5, before(RebornStage::peter, 1.9, .9), face(RebornStage::peter));
        until("There aren't any blue", 40);
        see("i-people-18-blue-candles", 5, before(RebornStage::lily, 1.7, .2), face(RebornStage::lily));
        until("And that shelf by the window", 20);
        see("i-people-19-the-shelf", 5, w -> marked(w, "fallen_shelf", 0).add(store(w, 9, 0, 6).subtract(store(w, 9, 0, 3)).normalize().scale(1.7)).add(0, 1, 0), w -> marked(w, "fallen_shelf", 0));
        step(p -> { RebornStage.through(p); return true; });
        SCRIPT.add(20);
        step(p -> { Vec3 at = store(p.serverLevel(), 7, .1, -5); p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0); return true; });
        pace(3); step(RebornStage::follow); pace(1);
        SCRIPT.add(40);
        see("i-people-20-picture-house", 5, before(RebornStage::lily, 3.4, 1.4), face(RebornStage::lily));
        step(p -> { RebornStage.through(p); return true; });
        // His shop, any other day, and his bench at dusk.
        SCRIPT.add(200);
        step(p -> { RebornStage.stand(p, "shop_player", 0, marked(p.serverLevel(), "shop_counter", 0)); return RebornStage.peter() != null; });
        SCRIPT.add(60);
        step(p -> { RebornStage.toPeter(p); return RebornStage.until(p, "What do you need") || true; });
        see("i-people-21-his-counter", 50, w -> marked(w, "shop_player", 1.6), face(RebornStage::peter));
        step(p -> { com.jayptucker.heroesevolved.story.dialogue.Dialogue.quit(p); RebornStage.shop(p); return true; });
        SCRIPT.add(20);
        SCRIPT.add(new Shot("i-people-22-his-prices"));
        step(p -> { p.closeContainer(); return true; });
        time(12_700);
        step(p -> { Vec3 at = store(p.serverLevel(), 7, .1, -5); p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0); return true; });
        step(p -> RebornStage.peter() != null && RebornStage.peter().isPassenger());
        step(p -> { RebornStage.bench(p); return true; });
        SCRIPT.add(30);
        see("i-people-23-his-bench", 10, w -> store(w, 6, 2.2, -3.4), w -> store(w, 9, 1, 1));
        see("i-people-24-his-bench-side", 10, w -> store(w, 13.6, 1.5, -.2), w -> store(w, 9, 1, 1));
        step(p -> { p.stopRiding(); p.setGameMode(GameType.SPECTATOR); Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true); return true; });
        time(3_000);
    }
    /** Lily asked for her tour with nobody there that it takes, before it and after it, and then with them. */
    private static void asks() {
        landed();
        step(p -> { PreviewQuiet.report("FIRST_TOWN " + com.jayptucker.heroesevolved.reborn.RebornAdmin.to(p.getServer(), com.jayptucker.heroesevolved.reborn.Beat.PATCHED)); return true; });
        step(p -> { RebornStage.stand(p, "lily_waits", 0, lab(p.serverLevel(), 10, 1, -8)); return RebornStage.lily() != null; });
        SCRIPT.add(60);
        step(p -> { RebornStage.redshift(p, false); RebornStage.hail(p); return true; });
        SCRIPT.add(80);
        see("k-tour-01-not-without-them", 10, before(RebornStage::lily, 2.4, .7), face(RebornStage::lily));
        step(p -> { RebornStage.through(p); return true; });
        SCRIPT.add(20);
        SCRIPT.add(new Shot("k-tour-02-why"));
        step(p -> { RebornStage.redshift(p, true); return true; });
        step(p -> { RebornStage.hail(p); return true; });
        SCRIPT.add(80);
        SCRIPT.add(new Shot("k-tour-03-with-them"));
        step(p -> { com.jayptucker.heroesevolved.story.dialogue.Dialogue.quit(p); RebornStage.redshift(p, false); RebornStage.toured(p); return true; });
        SCRIPT.add(10);
        step(p -> { RebornStage.hail(p); return true; });
        SCRIPT.add(80);
        SCRIPT.add(new Shot("k-tour-04-one-more-thing"));
    }
    /** Peter asked about the land, over his counter: every menu, and an answer or two from each, before and after they know about the sun. */
    private static void peter() {
        landed();
        step(p -> { PreviewQuiet.report("FIRST_TOWN " + com.jayptucker.heroesevolved.reborn.RebornAdmin.to(p.getServer(), com.jayptucker.heroesevolved.reborn.Beat.VISITED)); RebornStage.toldPeter(p); return true; });
        step(p -> { RebornStage.stand(p, "shop_player", 0, marked(p.serverLevel(), "shop_counter", 0)); return RebornStage.peter() != null; });
        SCRIPT.add(100);
        step(p -> { RebornStage.faces(p); RebornStage.toPeter(p); return RebornStage.until(p, "And ask me things"); });
        SCRIPT.add(150);
        SCRIPT.add(new Shot("p-peter-01-ask-me-things"));
        step(p -> { com.jayptucker.heroesevolved.story.dialogue.Dialogue.advance(p); return true; });
        SCRIPT.add(60);
        SCRIPT.add(new Shot("p-peter-02-the-counter"));
        picks("p-peter-03-four-questions", "Tell me about this place.");
        picks("p-peter-04-out-there", "What's out there?");
        picks("p-peter-05-the-sky", "What comes down out of the sky?");
        picks("p-peter-06-what-else", "");
        picks("p-peter-07-what-to-know", "Something else.", "What do I need to know?");
        picks("p-peter-08-a-night", "How do I get through a night here?");
        picks("p-peter-09-the-sun", "", "", "What's wrong with the sun?");
        picks("p-peter-10-the-ground", "", "", "Something else.", "What's in the ground?");
        picks("p-peter-11-polarite", "Polarite");
        picks("p-peter-12-what-to-make", "Something else.", "What can I make here?");
        picks("p-peter-13-to-wear", "Something to wear");
        picks("p-peter-13b-to-fight-with", "Something to fight with");
        picks("p-peter-13c-the-hammer", "");
        picks("p-peter-13d-when-hurt", "", "", "Something for when I'm hurt");
        picks("p-peter-13e-the-pod", "", "");
        picks("p-peter-13f-the-machines", "", "What do the machines run on?", "");
        step(p -> { com.jayptucker.heroesevolved.story.dialogue.Dialogue.quit(p); RebornStage.holds(p, "launch_pad"); return true; });
        SCRIPT.add(20);
        step(p -> { RebornStage.toPeter(p); return RebornStage.until(p, "What do you need"); });
        picks("p-peter-14-show-him", "Tell me about this place.");
        picks("p-peter-15-shown", "[Show him");
        // Everybody knows what is coming now, and somebody has Hiro's sword with them, what is left of it.
        step(p -> { com.jayptucker.heroesevolved.story.dialogue.Dialogue.quit(p); com.jayptucker.heroesevolved.flare.FlareWatch.found(p.getServer(), java.util.List.of(p), java.util.Set.of(), false); RebornStage.holds(p, "hiro_sword_shards"); return true; });
        SCRIPT.add(20);
        step(p -> { RebornStage.toPeter(p); return RebornStage.until(p, "What do you need"); });
        picks("p-peter-16-hiros", "Tell me about this place.", "[Show him");
        picks("p-peter-17-what-to-know-now", "", "What do I need to know?");
        picks("p-peter-18-out-in-that-sun", "How do I go out in that sun?");
        picks("p-peter-19-the-dark", "", "", "", "When does the sun go dark?", "");
        step(p -> { com.jayptucker.heroesevolved.story.dialogue.Dialogue.quit(p); return true; });
    }
    /** What the hilt opens (worldwalking/ShopDoor): the lesson, then the door far from town, from outside, from inside, and walked through. */
    private static void shopDoor() {
        landed();
        step(p -> { PreviewQuiet.report("FIRST_TOWN " + com.jayptucker.heroesevolved.reborn.RebornAdmin.to(p.getServer(), com.jayptucker.heroesevolved.reborn.Beat.VISITED)); RebornStage.toldPeter(p); p.getInventory().clearContent(); return true; });
        step(p -> { RebornStage.stand(p, "shop_player", 0, marked(p.serverLevel(), "shop_counter", 0)); return RebornStage.peter() != null; });
        SCRIPT.add(80);
        if (!wants("nolesson")) {
            step(p -> { com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.awake(p, 1); return true; });
            step(RebornStage::talking);
            step(p -> { RebornStage.faces(p); return true; });
            lesson("d-lesson-01-rattle", "Every door handle", false);
            lesson("d-lesson-02-never-known", "I've sold a lot of handles", false);
            lesson("d-lesson-03-over-there", "Go and stand over there", false);
            lesson("d-lesson-04-its-you", "It's you", false);
            lesson("d-lesson-05-show-me", "Go on, then", false);
            step(p -> { RebornStage.pick(p, "[Cut the air open]"); return true; });
            SCRIPT.add(24);
            SCRIPT.add(new Shot("d-lesson-06-cut"));
            SCRIPT.add(70);
            SCRIPT.add(new Shot("d-lesson-07-round-it"));
            lesson("d-lesson-08-you-make-doors", "So it's a door", false);
            lesson("d-lesson-09-is-this-yours", "Is this yours?", true);
            lesson("d-lesson-10-thats-a-handle", "So that's a handle", true);
            lesson("d-lesson-11-go-outside", "Go outside", false);
            step(p -> { RebornStage.through(p); Minecraft.getInstance().execute(() -> TempestCamera.fix(null, null)); return true; });
            SCRIPT.add(30);
            SCRIPT.add(new Shot("d-lesson-12-told"));
        }
        // Far from town, on a level piece of open ground.
        step(p -> {
            com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.awake(p, 20);
            com.jayptucker.heroesevolved.worldwalking.ShopDoor.teach(p, true);
            if (!com.jayptucker.heroesevolved.worldwalking.Hilt.is(p.getMainHandItem())) { p.getInventory().clearContent(); com.jayptucker.heroesevolved.worldwalking.Hilt.hand(p); }
            field = field(p.serverLevel());
            PreviewQuiet.report("FIRST_TOWN the field is at " + field);
            NewWorld.moving(p, () -> p.teleportTo(p.serverLevel(), field.x, field.y, field.z, 0, 0));
            return true;
        });
        SCRIPT.add(200);
        turned("d-door-a-side", new Vec3(-3.4, 1.9, .7), new Vec3(.1, 1.2, 1.7), true, true, 0, 3, 5, 7, 9, 11, 13, 15, 17, 19, 21, 23, 25, 27, 29, 31, 34, 37, 42, 50);
        still("d-door-b-from-behind-them", new Vec3(-1.5, 2.1, -1.9), new Vec3(.2, 1.1, 2.8));
        still("d-door-c-square-on", new Vec3(0, 1.62, .5), new Vec3(0, 1.35, 2.4));
        still("d-door-d-threshold", new Vec3(0, 1.62, 1.9), new Vec3(0, 1.4, 4.4));
        still("d-door-e-behind-it", new Vec3(1.6, 1.9, 5.6), new Vec3(0, 1.1, 2.3));
        still("d-door-f-edge-on", new Vec3(-4.2, 1.5, 2.3), new Vec3(0, 1.1, 2.3));
        still("d-door-g-in-the-land", new Vec3(-9, 4.6, -8), new Vec3(0, 1, 2));
        shut("d-door-h-shut", new Vec3(-3.4, 1.9, .7), new Vec3(.1, 1.2, 1.7));
        turned("d-door-i-first", null, null, true, true, 0, 3, 5, 7, 9, 11, 13, 15, 17, 19, 21, 23, 25, 27, 29, 31, 34, 37, 42, 60);
        // Straight in through it, and a look back at where they were.
        walked("d-door-j-walk", 0, 2, 4, 6, 8, 10, 12, 14, 16, 18, 20, 24, 30);
        step(p -> { p.setYRot(p.getYRot() + 180); p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot(), 4); return true; });
        SCRIPT.add(10);
        SCRIPT.add(new Shot("d-door-k-look-back"));
        walked("d-door-l-back", 0, 3, 6, 9, 12, 15, 18, 22, 28);
        // From inside the shop: the field in its doorway, and Peter.
        inShop();
        turned("d-door-m-inside", null, null, true, true, 5, 11, 17, 21, 25, 29, 33, 40, 60);
        step(p -> { com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.shut(p); return true; });
        // By night, where its light falls on the grass.
        time(18000);
        step(p -> { NewWorld.moving(p, () -> p.teleportTo(p.serverLevel(), field.x, field.y, field.z, 0, 0)); return true; });
        SCRIPT.add(80);
        turned("d-door-n-night", new Vec3(-3.4, 1.9, .7), new Vec3(.1, 1.2, 1.7), true, true, 5, 9, 13, 17, 19, 21, 23, 25, 27, 31, 40, 50);
        still("d-door-o-night-front", new Vec3(-1.5, 2.1, -1.9), new Vec3(.2, 1.1, 2.8));
        still("d-door-p-night-land", new Vec3(-9, 4.6, -8), new Vec3(0, 1, 2));
        step(p -> { com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.shut(p); return true; });
        time(3000);
        // From another world: its ground is levelled for the picture.
        step(p -> {
            ServerLevel nether = p.getServer().getLevel(NewWorld.NETHER);
            BlockPos at = new BlockPos(40, 70, 40);
            for (int x = -7; x <= 7; x++) for (int z = -7; z <= 9; z++) for (int y = -1; y < 7; y++)
                nether.setBlock(at.offset(x, y, z), (y < 0 ? net.minecraft.world.level.block.Blocks.NETHERRACK : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
            field = Vec3.atBottomCenterOf(at);
            NewWorld.moving(p, () -> p.teleportTo(nether, field.x, field.y, field.z, 0, 0));
            return true;
        });
        SCRIPT.add(200);
        turned("d-door-q-nether", new Vec3(-3.4, 1.9, .7), new Vec3(.1, 1.2, 1.7), true, true, 17, 21, 25, 29, 40);
        still("d-door-r-nether-front", new Vec3(-1.5, 2.1, -1.9), new Vec3(.2, 1.1, 2.8));
        walked("d-door-s-nether-walk", 0, 6, 10, 14, 18, 24, 40, 60);
        step(p -> { PreviewQuiet.check("SHOP_DOOR", p.level() == NewWorld.world(p.getServer()), "Walked out of the Nether into " + p.level().dimension().location() + " at " + p.blockPosition().toShortString()); return true; });
    }
    private static Vec3 field = Vec3.ZERO;

    /** A photograph every so many ticks of Claire's coming home ({@code ,film}: every one), the next of them, and what they are called. */
    private static final int REUNION = ONLY.contains("film") ? 1 : 14;
    private static int reunion, waited;
    private static String reunions = "f-bell";

    /** Where the light of Chapter Two came down: its smoke from the town, the furrow, the Endborn who are there first, and who is behind the tree. */
    private static void crash() {
        landed();
        step(p -> { FirstTown.arrive(NewWorld.world(p.getServer()), p.getUUID()); return CrashStage.begins(p); });
        step(p -> { p.setGameMode(GameType.SPECTATOR); Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true); return true; });
        if (!wants("nosite")) {
            // From his shop, and from the last houses.
            smokes("day");
            time(18_000);
            smokes("night");
            time(1_000);
            site("day");
            time(18_000);
            site("night");
        }
        time(3_000);
        if (wants("site")) return;
        // Those who were there first.
        step(p -> { ServerLevel w = p.serverLevel(); NewWorld.moving(p, () -> { Vec3 at = CrashStage.at(w, 52, 1, 0); p.teleportTo(w, at.x, at.y, at.z, 0, 0); }); CrashStage.look(p, CrashStage.at(w, 0, 0, 2)); return true; });
        hunted();
        step(p -> CrashStage.listening());
        SCRIPT.add(60);
        look(true);
        SCRIPT.add(10);
        SCRIPT.add(new Shot("d-crash-20-as-they-see-it"));
        clean("d-crash-21-listening", 12, w -> CrashStage.at(w, 21, -4.5, 3), w -> CrashStage.at(w, -3, .5, 1.2));
        clean("d-crash-22-one-of-them", 12, w -> CrashStage.listener(1).add(CrashStage.at(w, -9, 0, 0).subtract(CrashStage.at(w, 0, 0, 0)).multiply(1, 0, 1).normalize().scale(4.2)).add(0, 1.8, 0), w -> CrashStage.listener(1).add(0, 1.9, 0));
        clean("d-crash-23-seam", 12, w -> CrashStage.at(w, 9, -1, 2.2), w -> CrashStage.at(w, 1.6, .4, 1.8));
        // Too near.
        step(p -> { ServerLevel w = p.serverLevel(); Vec3 at = CrashStage.at(w, 13, -1, 0); NewWorld.moving(p, () -> p.teleportTo(w, at.x, at.y, at.z, 0, 0)); CrashStage.look(p, CrashStage.at(w, 0, 0, 2)); return true; });
        SCRIPT.add((Step) (mc, p) -> { Vec3 at = CrashStage.at(p.serverLevel(), 18, -3.2, 3), to = CrashStage.at(p.serverLevel(), 0, .6, 1.6); mc.execute(() -> { mc.options.hideGui = true; TempestCamera.fix(at, to); burst("d-crash-24-turn", 0, 4, 8, 12, 18, 26, 40); }); return true; });
        step(p -> CrashStage.fighting());
        SCRIPT.add((Step) (mc, p) -> BURST.isEmpty());
        look(true);
        SCRIPT.add(110);
        SCRIPT.add(new Shot("d-crash-25-fight"));
        SCRIPT.add(130);
        step(p -> { PreviewQuiet.report("CRASH after a while: " + CrashStage.fought()); CrashStage.look(p, CrashStage.at(p.serverLevel(), 1.6, .4, 1.6)); return true; });
        SCRIPT.add(4);
        SCRIPT.add(new Shot("d-crash-26-more"));
        step(p -> { CrashStage.strikes(p, .15F); return true; });
        clean("d-crash-27-worn", 6, w -> CrashStage.at(w, 8.5, -2, 2.2), w -> CrashStage.at(w, 1.6, .4, 1.6));
        SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> burst("d-crash-28-shuts", 0, 3, 6, 9, 13, 18, 26, 36)); CrashStage.strikes(p, 0); return true; });
        SCRIPT.add((Step) (mc, p) -> BURST.isEmpty());
        look(true);
        SCRIPT.add(8);
        SCRIPT.add(new Shot("d-crash-29-the-rest"));
        step(p -> { CrashStage.fall(); return true; });
        step(CrashStage::won);
        // Somebody.
        step(p -> { ServerLevel w = p.serverLevel(); Vec3 at = CrashStage.at(w, 24, 3, 0); NewWorld.moving(p, () -> p.teleportTo(w, at.x, at.y, at.z, 0, 0)); CrashStage.look(p, CrashStage.at(w, -12, 6, 1)); return true; });
        step(p -> CrashStage.claire() != null);
        SCRIPT.add(30);
        SCRIPT.add(new Shot("d-crash-30-quiet"));
        clean("d-crash-31-behind", 12, w -> CrashStage.at(w, -15.6, 11.4, 1.7), w -> CrashStage.claire().getEyePosition().add(0, -.4, 0));
        clean("d-crash-32-her-tree", 12, w -> CrashStage.at(w, -12, -1.5, 1.8), w -> CrashStage.claire().getEyePosition());
        step(p -> { ServerLevel w = p.serverLevel(); Vec3 at = CrashStage.at(w, -11.8, .6, 0); NewWorld.moving(p, () -> p.teleportTo(w, at.x, at.y, at.z, 0, 0)); CrashStage.look(p, CrashStage.at(w, -13, 3.6, 1.5)); return true; });
        step(RebornStage::talking);
        until("Stay back", 40);
        look(true);
        SCRIPT.add(4);
        SCRIPT.add(new Shot("d-crash-33-stay-back"));
        clean("d-crash-34-bat", 8, before(CrashStage::claire, 2.2, .7), face(CrashStage::claire));
        until("...Oh my God", 6);
        SCRIPT.add(new Shot("d-crash-35-drops-a"));
        SCRIPT.add(16);
        SCRIPT.add(new Shot("d-crash-35-drops-b"));
        until("How long was I", 50);
        SCRIPT.add(new Shot("d-crash-36-how-long"));
        until("Huh.", 40);
        clean("d-crash-37-hand", 8, before(CrashStage::claire, 1.7, .6), w -> CrashStage.claire().getEyePosition().add(0, -.35, 0));
        look(true);
        SCRIPT.add(4);
        SCRIPT.add(new Shot("d-crash-38-as-they-see-it"));
        step(p -> { RebornStage.through(p); return true; });
        SCRIPT.add(80);
        SCRIPT.add(new Shot("d-crash-39-told"));
        // With them, down the way she came.
        step(p -> { CrashStage.look(p, CrashStage.at(p.serverLevel(), 30, 9, 1.6)); return true; });
        SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> mc.options.keyUp.setDown(true)); return true; });
        SCRIPT.add(70);
        SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> mc.options.keyUp.setDown(false)); return true; });
        SCRIPT.add(24);
        clean("d-crash-40-with-them", 2, w -> CrashStage.claire().position().add(4.5, 2.6, 3.4), w -> CrashStage.claire().position().add(0, 1, 0));
        SCRIPT.add(70);
        step(p -> { PreviewQuiet.check("CLAIRE_FOLLOWS", CrashStage.with(p), "She is " + (CrashStage.claire() == null ? "gone" : CrashStage.claire().distanceTo(p) + " off")); CrashStage.talk(p); return true; });
        step(RebornStage::typed);
        look(true);
        SCRIPT.add(4);
        SCRIPT.add(new Shot("d-crash-41-asked"));
        step(p -> { com.jayptucker.heroesevolved.story.dialogue.Dialogue.quit(p); return true; });
    }
    /** The same as {@link #see}, with nothing over it. */
    private static void clean(String name, int wait, Function<ServerLevel, Vec3> from, Function<ServerLevel, Vec3> to) {
        step(p -> { Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true); return true; });
        see(name, wait, from, to);
    }
    private static void smokes(String when) {
        shot("d-crash-0" + (when.equals("day") ? 1 : 2) + "-lamp-" + when, 60, w -> CrashStage.lamp(w).add(CrashStage.out(w).scale(5)).add(0, .4, 1.4), CrashStage::lamp);
        shot("d-crash-03-from-the-last-lamp-" + when, 60, w -> { Vec3 to = CrashStage.smoke(w, 0).subtract(lamp(w)); return afar(w, 120, Math.atan2(to.z, to.x), 1.8); }, w -> CrashStage.smoke(w, 45));
        shot("d-crash-04-over-the-roofs-" + when, 60, w -> lamp(w).add(0, 26, 0), w -> CrashStage.smoke(w, 40));
    }
    private static void site(String when) {
        shot("d-crash-10-first-seen-" + when, 160, w -> CrashStage.at(w, 88, 4, 6), w -> CrashStage.at(w, 30, 0, 5));
        shot("d-crash-11-the-furrow-" + when, 40, w -> CrashStage.at(w, 66, 5, 5), w -> CrashStage.at(w, 28, 0, .5));
        shot("d-crash-12-on-the-way-" + when, 40, w -> CrashStage.at(w, 34, 5.5, 3), w -> CrashStage.at(w, 0, 0, .5));
        shot("d-crash-13-the-crater-" + when, 40, w -> CrashStage.at(w, 12, 6, 3.4), w -> CrashStage.at(w, -2, 0, 0));
        shot("d-crash-14-above-" + when, 60, w -> CrashStage.smoke(w, 34).add(CrashStage.at(w, 58, 30, 0).subtract(CrashStage.at(w, 0, 0, 0)).multiply(1, 0, 1)), w -> CrashStage.at(w, 20, 0, 0));
        shot("d-crash-15-from-behind-it-" + when, 60, w -> CrashStage.smoke(w, 16).add(CrashStage.at(w, -30, -10, 0).subtract(CrashStage.at(w, 0, 0, 0)).multiply(1, 0, 1)), w -> CrashStage.at(w, 12, 0, 0));
    }

    /**
     * Her coming home: through the hilt's door in the wood ({@code ,foot}: on foot, up the street), all of it, and where she is afterwards. With {@code -Plive=true}
     * and {@code -Pwave} its music is recorded to a file ({@code uitest/MusicLog} says where it should be); {@code ,skip} skips the film half a minute in.
     */
    private static void bell() {
        landed();
        if (FilmRoll.LIVE) step(p -> { Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(1D)); return true; });
        step(p -> { FirstTown.arrive(NewWorld.world(p.getServer()), p.getUUID()); return CrashStage.begins(p); });
        step(CrashStage::found);
        step(p -> {
            ServerLevel w = p.serverLevel();
            if (!wants("foot")) { com.jayptucker.heroesevolved.worldwalking.ShopDoor.teach(p, true); p.getInventory().clearContent(); com.jayptucker.heroesevolved.worldwalking.Hilt.hand(p); }
            Vec3 at = wants("foot") ? CrashStage.shop(w, 12.5, 1, -9) : CrashStage.at(w, 24, 13, 0);
            NewWorld.moving(p, () -> p.teleportTo(w, at.x, at.y, at.z, 0, 0));
            CrashStage.look(p, wants("foot") ? CrashStage.shop(w, 12.5, 2.4, 0) : CrashStage.at(w, 14, 14, 1.6));
            return true;
        });
        SCRIPT.add(80);
        step(p -> {
            String[] names = {"Robin", "Ash", "Morgan"};
            net.minecraft.world.item.Item[] worn = {net.minecraft.world.item.Items.LEATHER_CHESTPLATE, net.minecraft.world.item.Items.CHAINMAIL_CHESTPLATE, net.minecraft.world.item.Items.IRON_LEGGINGS};
            Vec3 back = Vec3.directionFromRotation(0, p.getYRot()).scale(-1.6), side = new Vec3(-back.z, 0, back.x);
            for (int i = 0; i < 3; i++) friend(p, names[i], p.position().add(back).add(side.scale(.8 * (i - 1))), worn[i]);
            return true;
        });
        step(CrashStage::with);
        SCRIPT.add(30);
        look(true);
        SCRIPT.add(6);
        SCRIPT.add(new Shot("f-bell-00-before"));
        if (wants("foot")) {
            step(p -> { CrashStage.opens(p.serverLevel()); return true; });
            SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> mc.options.keyUp.setDown(true)); return true; });
            SCRIPT.add((Step) (mc, p) -> { boolean in = CrashStage.playing() || p.position().distanceTo(CrashStage.shop(p.serverLevel(), 12.5, 1, 5)) < 1.6; if (in) mc.execute(() -> mc.options.keyUp.setDown(false)); return in; });
            // (It waits for all of them to be inside, and for Claire, who stops short of whoever she follows: they go on to the middle of the room.)
            step(p -> { Vec3 on = CrashStage.shop(p.serverLevel(), 7.5, 1, 5.5); NewWorld.moving(p, () -> p.teleportTo(p.serverLevel(), on.x, on.y, on.z, 90, 0)); for (int i = 0; i < FRIENDS.size(); i++) { Vec3 at = CrashStage.shop(p.serverLevel(), 9.5 - i, 1, 5 + i % 2); FRIENDS.get(i).teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0); } return true; });
        } else {
            SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> { burst("f-bell-01-turns", 6, 14, 22, 30, 38, 46, 60, 76); mc.options.keyUse.setDown(true); }); return true; });
            SCRIPT.add(14);
            SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> mc.options.keyUse.setDown(false)); return true; });
        }
        step(p -> CrashStage.playing());
        step(p -> { FRIENDS.forEach(q -> PreviewQuiet.report("BELL " + q.getGameProfile().getName() + " at " + q.position())); return true; });
        if (wants("skip")) {
            SCRIPT.add(600);
            SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> mc.options.keyShift.setDown(true)); return true; });
            SCRIPT.add(30);
            SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> mc.options.keyShift.setDown(false)); return true; });
        }
        step(CrashStage::home);
        SCRIPT.add(FilmRoll.LIVE ? 180 : 50);                                  // (its music goes on past the last picture)
        SCRIPT.add(new Shot("f-bell-90-after"));
        step(p -> { p.setGameMode(GameType.SPECTATOR); FRIENDS.forEach(q -> q.discard()); return true; });
        shot("f-bell-91-behind-her-window", 60, w -> CrashStage.shop(w, 12.5, 2.7, 3.2), w -> CrashStage.shop(w, 8.6, 2, 4.8));
        shot("f-bell-92-from-the-street", 40, w -> CrashStage.shop(w, 9.5, 2.8, -7), w -> CrashStage.shop(w, 9, 2.6, 2));
        time(13_000);
        // (They walk out to it: on a slow machine that is longer than any count of ticks here. Two minutes, and it isn't going to happen.)
        step(p -> CrashStage.claire() != null && CrashStage.claire().isPassenger() || ++waited > 2_400);
        shot("f-bell-93-the-bench", 60, w -> CrashStage.shop(w, 9.5, 2.6, -5), w -> CrashStage.shop(w, 9, 2, 1));
        step(p -> { PreviewQuiet.check("BENCH", CrashStage.claire() != null && CrashStage.claire().isPassenger(), "She sits on his bench at dusk"); return true; });
    }
    private static Function<ServerLevel, Vec3> his(double x, double y, double z) { return w -> LabStage.lab(w, x, y, z); }
    /** Somebody of theirs at a place in the lab's own drawing. */
    private static void at(ServerPlayer p, double x, double y, double z, double lx, double ly, double lz) {
        ServerLevel w = NewWorld.world(p.getServer());
        Vec3 at = LabStage.lab(w, x, y, z);
        NewWorld.moving(p, () -> p.teleportTo(w, at.x, at.y, at.z, 0, 0));
        CrashStage.look(p, LabStage.lab(w, lx, ly, lz));
    }
    /** The line that begins with {@code line}, once it has typed out, seen from {@code from}. */
    private static void says(String name, String line, Function<ServerLevel, Vec3> from, Function<ServerLevel, Vec3> to) {
        step(p -> RebornStage.until(p, line));
        SCRIPT.add(8);
        see(name + "-lens", 1, from, to);
        step(RebornStage::typed);
        SCRIPT.add(new Shot(name));
    }
    /** Main street as a scene along it finds it: its lamps, its doors, and each of them photographed. */
    private static void mainStreet() {
        landed();
        time(18_000);
        step(p -> { p.setGameMode(GameType.SPECTATOR); Minecraft.getInstance().options.hideGui = true; ServerLevel w = p.serverLevel(); Vec3 at = MainStreet.of(w).view.at(40, 0, 0); NewWorld.moving(p, () -> p.teleportTo(w, at.x, at.y + 30, at.z, 0, 0)); return true; });
        SCRIPT.add(200);
        step(p -> {
            MainStreet s = MainStreet.of(p.serverLevel());
            PreviewQuiet.report("STREET end " + s.view.end() + " way " + s.view.way() + " side " + s.view.side() + " mid " + s.view.at(0, 0, 0));
            for (int i = -48; i <= s.view.end(); i += 8) PreviewQuiet.report("STREET high " + i + " " + s.view.high(i));
            s.view.lamps().forEach(l -> PreviewQuiet.report("STREET lamp " + s.view.down(Vec3.atBottomCenterOf(l)) + " " + s.view.right(Vec3.atBottomCenterOf(l)) + " " + l + " " + p.serverLevel().getBlockState(l)));
            s.doors(p.serverLevel()).forEach(d -> PreviewQuiet.report("STREET door " + d.is() + " down " + d.down() + " right " + d.right() + " room " + d.room() + " up " + (d.at().getY() - s.view.high(d.down())) + " " + d.at()));
            return true;
        });
        // The lens the street is seen through at the start and at the end: how far back it can stand, and how high.
        time(21_000);
        SCRIPT.add(300);
        fov(30);
        double[][] lenses = {{2, 0, 3}, {-6, 0, 3}, {-10, 0, 3}, {-10, 1.5, 3}, {-10, -1.5, 3}, {-10, 0, 6}, {-16, 0, 3.5}};
        for (int i = 0; i < lenses.length; i++) { double[] l = lenses[i]; shot("n-street-lens-" + i, 30, w -> MainStreet.of(w).view.at(l[0], l[1], l[2]), w -> MainStreet.of(w).view.at(70, 0, 3)); }
        shot("n-street-lens-back", 30, w -> MainStreet.of(w).view.at(70, 0, 3), w -> MainStreet.of(w).view.at(-10, 0, 3));
        fov(60);
        // The first house he knocks at, from in there; Peter's door, and the way from there across to that house.
        Function<ServerLevel, MainStreet.Door> house = w -> MainStreet.of(w).doors(w).stream().filter(d -> d.is().endsWith("walkup_tan")).findFirst().orElse(MainStreet.of(w).doors(w).getFirst()),
                shop = w -> MainStreet.of(w).doors(w).stream().filter(d -> d.is().endsWith("general_store")).findFirst().orElseThrow();
        for (int i = 1; i <= 5; i++) { double in = i; shot("n-street-in-" + i, 14, w -> house.apply(w).sill().add(house.apply(w).way().scale(-in)).add(0, 1.7, 0), w -> house.apply(w).sill().add(0, 1.4, 0)); }
        shot("n-street-in-back", 14, w -> house.apply(w).sill().add(house.apply(w).way().scale(-1.2)).add(0, 1.7, 0), w -> house.apply(w).sill().add(house.apply(w).way().scale(-6)).add(0, 1.2, 0));
        shot("n-street-front", 14, w -> house.apply(w).sill().add(house.apply(w).way().scale(9)).add(0, 1, 0), w -> house.apply(w).sill().add(0, 3, 0));
        shot("n-street-side", 14, w -> house.apply(w).sill().add(house.apply(w).way().scale(1.6)).add(MainStreet.of(w).view.way().scale(-3)).add(0, 1.7, 0), w -> house.apply(w).sill().add(0, 1.6, 0));
        shot("n-street-other-side", 14, w -> house.apply(w).sill().add(house.apply(w).way().scale(1.6)).add(MainStreet.of(w).view.way().scale(3)).add(0, 1.7, 0), w -> house.apply(w).sill().add(0, 1.6, 0));
        shot("n-street-peter", 14, w -> shop.apply(w).sill().add(shop.apply(w).way().scale(5)).add(0, 1.6, 0), w -> shop.apply(w).sill().add(0, 1.5, 0));
        shot("n-street-across", 14, w -> shop.apply(w).sill().add(shop.apply(w).way().scale(1.5)).add(0, 2, 0), w -> house.apply(w).sill().add(house.apply(w).way().scale(2.9)).add(0, 2.4, 0));
        shot("n-street-across-out", 14, w -> shop.apply(w).sill().add(shop.apply(w).way().scale(-1.5)).add(0, 1.8, 0), w -> house.apply(w).sill().add(house.apply(w).way().scale(2.9)).add(0, 2.4, 0));
        shot("n-street-bell", 14, w -> Vec3.atCenterOf(MainStreet.of(w).bell(w)).add(MainStreet.of(w).view.side().scale(9)).add(MainStreet.of(w).view.way().scale(6)).add(0, 3, 0), w -> Vec3.atCenterOf(MainStreet.of(w).bell(w)));
        shot("n-street-bell-back", 14, w -> Vec3.atCenterOf(MainStreet.of(w).bell(w)).add(MainStreet.of(w).view.side().scale(-6)).add(MainStreet.of(w).view.way().scale(-3)).add(0, 3, 0), w -> Vec3.atCenterOf(MainStreet.of(w).bell(w)));
        step(p -> { PreviewQuiet.report("STREET bell " + MainStreet.of(p.serverLevel()).bell(p.serverLevel()) + " down " + MainStreet.of(p.serverLevel()).view.down(Vec3.atCenterOf(MainStreet.of(p.serverLevel()).bell(p.serverLevel())))
                + " people " + com.jayptucker.heroesevolved.village.Villages.members(p.serverLevel(), MainStreet.of(p.serverLevel()).bell(p.serverLevel())).stream().map(v -> v.getVillagerData().getProfession() + (v.isSleeping() ? " asleep" : "") + " " + v.blockPosition()).toList()); return true; });
    }
    /** The night he comes to town: both films, and a little of what is between them ({@code ,film}: every tick of them, for a video). */
    private static void nightCall() {
        landed();
        if (FilmRoll.LIVE) step(p -> { Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(1D)); return true; });
        time(21_000);
        step(CallStage::ready);
        step(p -> { ServerLevel w = p.serverLevel(); Vec3 at = MainStreet.of(w).view.at(50, 3, .2); NewWorld.moving(p, () -> p.teleportTo(w, at.x, at.y, at.z, 0, 0)); return true; });
        SCRIPT.add(160);
        step(CallStage::there);
        step(p -> {
            net.minecraft.world.item.Item[] worn = {net.minecraft.world.item.Items.LEATHER_CHESTPLATE, net.minecraft.world.item.Items.CHAINMAIL_CHESTPLATE, net.minecraft.world.item.Items.IRON_LEGGINGS};
            String[] names = {"Robin", "Ash", "Morgan"};
            for (int i = 0; i < 3; i++) friend(p, names[i], CallStage.peters(p.serverLevel(), 2.5, i - 1, .1), worn[i]);
            CallStage.sunborn(FRIENDS.get(1));
            return true;
        });
        SCRIPT.add(240);
        look(false);
        if (!wants("six")) step(p -> { List<ServerPlayer> all = new ArrayList<>(List.of(p)); all.addAll(FRIENDS); return CallStage.begins(all, true); });
        else step(p -> { List<ServerPlayer> all = new ArrayList<>(List.of(p)); all.addAll(FRIENDS); return CallStage.begins(all, false); });
        step(CallStage::round);
        if (!wants("film")) {
            look(true);
            for (int i = 0; i < 8; i++) {
                see("n-round-" + i, i == 0 ? 4 : 60, w -> CallStage.peters(w, 4.5, -3.5, 3.4), w -> CallStage.house(w, 3, 0, 2.4));
                step(p -> { PreviewQuiet.report("NIGHT " + CallStage.now(p)); return true; });
            }
            look(false);
        } else {
            // (For the video: a while of him at it.)
            see("n-round-0", 4, w -> CallStage.peters(w, 4.5, -3.5, 3.4), w -> CallStage.house(w, 3, 0, 2.4));
            step(p -> { Minecraft.getInstance().execute(() -> burst("n-play", 0, 240)); return true; });
            SCRIPT.add(250);
            look(false);
        }
        SCRIPT.add(20);
        step(CallStage::strikes);
        for (int wait : new int[] {8, 22, 70, 20}) { SCRIPT.add(wait); step(CallStage::who); }
        step(CallStage::over);
        SCRIPT.add(FilmRoll.LIVE ? 160 : 30);                                  // (its music goes on past the last picture)
        step(p -> { PreviewQuiet.report("NIGHT " + CallStage.now(p) + ", " + p.position() + ", clock " + p.getServer().overworld().getDayTime()); return true; });
        look(true);
        SCRIPT.add(new Shot("n-after"));
        step(p -> { FRIENDS.forEach(q -> q.discard()); return true; });
    }
    /** The nine from under the lighthouse come home, filmed frame by frame ({@link FilmRoll}); {@code ,nobody}: with nobody who was the tenth. */
    private static void counted() {
        landed();
        if (FilmRoll.LIVE) step(p -> { Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(1D)); return true; });
        time(23_600);
        step(CallStage::ready);
        step(p -> { ServerLevel w = p.serverLevel(); Vec3 at = MainStreet.of(w).view.at(50, 3, .2); NewWorld.moving(p, () -> p.teleportTo(w, at.x, at.y, at.z, 0, 0)); return true; });
        SCRIPT.add(160);
        step(CallStage::there);
        step(p -> {
            net.minecraft.world.item.Item[] worn = {net.minecraft.world.item.Items.LEATHER_CHESTPLATE, net.minecraft.world.item.Items.CHAINMAIL_CHESTPLATE, net.minecraft.world.item.Items.IRON_LEGGINGS};
            String[] names = {"Robin", "Ash", "Morgan"};
            for (int i = 0; i < 3; i++) friend(p, names[i], CallStage.peters(p.serverLevel(), 2.5, i - 1, .1), worn[i]);
            if (!wants("nobody")) CallStage.sunborn(FRIENDS.get(1));
            return true;
        });
        // (Whoever was the tenth has only just been given their gift for this: that has to be over.)
        SCRIPT.add(460);
        look(false);
        step(p -> { Minecraft.getInstance().execute(() -> { Minecraft.getInstance().options.guiScale().set(0); Minecraft.getInstance().resizeDisplay(); }); return true; });
        step(p -> { FilmRoll.level(p.getServer()); return true; });
        step(p -> { Minecraft.getInstance().execute(FilmRoll::clock); return true; });
        SCRIPT.add(10);
        step(p -> { List<ServerPlayer> all = new ArrayList<>(List.of(p)); all.addAll(FRIENDS); return CallStage.counts(all); });
        step(p -> { if (!com.jayptucker.heroesevolved.client.reborn.CountedFilm.playing()) return false; Minecraft.getInstance().execute(() -> { FilmRoll.roll("COUNTED"); FilmRoll.mark("counted"); }); return true; });
        step(CallStage::counted);
        if (FilmRoll.LIVE) SCRIPT.add(160);                                    // (its music goes on past the last picture)
        step(p -> { Minecraft.getInstance().execute(FilmRoll::cut); return true; });
        step(p -> { FRIENDS.forEach(q -> q.discard()); return true; });
    }

    /** Supper at Guynorman's, and how it ends ({@code ,film}: every tick of that, for a video). */
    private static void supper() {
        landed();
        if (FilmRoll.LIVE) step(p -> { Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(1D)); return true; });
        step(LabStage::home);
        time(3_000);
        step(p -> { at(p, 7.4, 1.07, 22.7, 7, 2.6, 26.6); return true; });
        SCRIPT.add(60);
        step(p -> {
            net.minecraft.world.item.Item[] worn = {net.minecraft.world.item.Items.LEATHER_CHESTPLATE, net.minecraft.world.item.Items.CHAINMAIL_CHESTPLATE, net.minecraft.world.item.Items.IRON_LEGGINGS};
            String[] names = {"Robin", "Ash", "Morgan"};
            double[][] spots = {{8.6, 22.6}, {6.1, 22.7}, {9.8, 22.9}};
            for (int i = 0; i < 3; i++) friend(p, names[i], LabStage.lab(p.serverLevel(), spots[i][0], 1.07, spots[i][1]), worn[i]);
            return true;
        });
        step(LabStage::ready);
        SCRIPT.add(20);
        see("g-supper-00-laid", 10, his(11.7, 3.4, 21.6), his(7, 1.95, 25.6));
        see("g-supper-00-her-place", 6, his(8.2, 3, 23.6), his(9.5, 2, 24.8));
        step(LabStage::begins);
        SCRIPT.add(10);
        says("g-supper-01-there-you-are", "There you are!", his(9.2, 2.8, 23.4), his(6.4, 2.4, 26.6));
        says("g-supper-02-not-mine", "Oh. Hello.", his(4.2, 3, 23.2), his(7.4, 2, 24.6));
        says("g-supper-03-sews", "There. Now then.", his(9.3, 2.9, 24.0), his(6.9, 1.9, 26.4));
        step(p -> { RebornStage.pick(p, "[Give him her scarf]"); return true; });
        SCRIPT.add(10);
        see("g-supper-04-scarf-lens", 1, his(8.4, 2.7, 24.4), his(6.3, 2.2, 26.6));
        step(RebornStage::typed);
        SCRIPT.add(new Shot("g-supper-04-scarf"));
        says("g-supper-05-no", "No. ...No", his(7.9, 2.7, 24.4), his(6.3, 2.5, 26.6));
        says("g-supper-06-pete", "You went back.", his(5.2, 2.6, 24.2), his(7.0, 2.1, 26.4));
        says("g-supper-07-mine", "Then go and get mine.", his(7.6, 2.7, 24.6), his(6.3, 2.5, 26.6));
        look(false);
        step(p -> { RebornStage.pick(p, "The sword"); return true; });
        step(p -> LabStage.playing());
        SCRIPT.add(20);
        step(p -> { FRIENDS.forEach(q -> PreviewQuiet.report("LAB " + LabStage.of(q))); return true; });
        step(LabStage::out);
        SCRIPT.add(40);
        look(true);
        SCRIPT.add(20);
        SCRIPT.add((Step) (mc, p) -> { mc.level.players().forEach(q -> PreviewQuiet.report("LAB seen: " + q.getGameProfile().getName() + " at " + q.position() + ", hidden " + q.isInvisible() + ", ticks " + q.tickCount)); return true; });
        SCRIPT.add(new Shot("g-supper-90-in-the-street"));
        step(p -> { FRIENDS.forEach(q -> PreviewQuiet.report("LAB " + LabStage.of(q))); return true; });
        step(p -> { FRIENDS.forEach(q -> q.discard()); return true; });
        see("g-supper-91-shut", 40, his(12.4, 3, -9), his(10.4, 5, 4));
    }
    /** The third evening, on Peter's bench; Tomas; and the morning after. */
    private static void quiet() {
        if (!wants("supper")) landed();
        step(p -> { PreviewQuiet.report("LAB " + LabStage.to(p, com.jayptucker.heroesevolved.reborn.Beat.QUIET)); return true; });
        step(p -> LabStage.evening(p, 2));
        step(p -> {
            Vec3 at = CrashStage.shop(p.serverLevel(), 9.5, 1, -4);
            NewWorld.moving(p, () -> p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0));
            CrashStage.look(p, CrashStage.shop(p.serverLevel(), 9, 2, 1));
            return true;
        });
        SCRIPT.add(200);
        step(p -> RebornStage.peter() != null && RebornStage.peter().isPassenger() && LabStage.claire() != null && LabStage.claire().isPassenger());
        look(true);
        step(p -> LabStage.hour(p, 250));
        for (int i = 0; i < 9; i++) { SCRIPT.add(24); SCRIPT.add(new Shot("h-quiet-0" + i + "-bench")); }
        step(LabStage::heard);
        step(p -> { at(p, 10.5, 1, -5, 10.5, 4, 2); return true; });
        step(p -> LabStage.hour(p, 14_050));
        step(LabStage::told);
        see("h-quiet-09-tomas-past-the-lamp", 30, w -> off(NightStage.tomas(), CrashStage.shop(w, 9.5, 1, -4), 3.4, 1.9, .9), w -> NightStage.tomas().add(0, 1.6, 0));
        look(true);
        step(p -> { Vec3 at = off(NightStage.tomas(), CrashStage.shop(p.serverLevel(), 9.5, 1, -4), 4, .2, 0); NewWorld.moving(p, () -> p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0)); CrashStage.look(p, NightStage.tomas().add(0, 2.4, 0)); return true; });
        for (int i = 0; i < 6; i++) { SCRIPT.add(24); SCRIPT.add(new Shot("h-quiet-1" + i + "-tomas")); }
        see("h-quiet-20-his-house-at-night", 40, his(16, 5, -16), his(10, 5, 8));
        step(p -> LabStage.hour(p, 26_000));
        step(p -> RebornStage.at(p, com.jayptucker.heroesevolved.reborn.Beat.DOWN));
    }
    /** What he left: his kitchen, and under it. */
    private static void under() {
        if (!wants("supper") && !wants("quiet")) landed();
        step(p -> { PreviewQuiet.report("LAB " + LabStage.to(p, com.jayptucker.heroesevolved.reborn.Beat.DOWN)); at(p, 10.5, 1, -5, 10.5, 3, 2); com.jayptucker.heroesevolved.reborn.Stages.radios(List.of(p)); return true; });
        time(3_000);
        step(LabStage::wrecked);
        SCRIPT.add(80);
        look(true);
        SCRIPT.add(10);
        SCRIPT.add(new Shot("i-under-00-his-door"));
        see("i-under-01-street", 20, his(13.5, 3.4, -8), his(10.4, 3, 3));
        step(p -> { p.setGameMode(GameType.SPECTATOR); return true; });
        shot("i-under-02-dome", 60, his(4.5, 3.6, 13.5), his(13, 1.4, 6));
        shot("i-under-03-dome-back", 30, his(15.5, 3.8, 6), his(8, 1.4, 16));
        shot("i-under-04-kitchen", 40, his(12.6, 3.7, 20.8), his(6, 1.2, 27));
        shot("i-under-05-kitchen-back", 30, his(3, 3.6, 29.4), his(11, 1.4, 22));
        shot("i-under-06-her-place", 30, his(7.6, 2.9, 23.2), his(9.6, 1.9, 24.8));
        shot("i-under-10-foot", 60, w -> below(w, 14.6, 3.6, 5), w -> below(w, 8, 1, 14));
        shot("i-under-11-clocks", 30, w -> LabStage.at(w, "downstairs_clocks").add(1.8, 2.3, 1.6), w -> LabStage.at(w, "downstairs_clocks").add(0, -.4, 0));
        shot("i-under-12-second-room", 30, w -> below(w, 15.6, 3.8, 19.6), w -> below(w, 9, 1, 28));
        shot("i-under-13-chair", 30, w -> below(w, 13, 2.8, 21.4), w -> below(w, 10, .8, 24.6));
        shot("i-under-14-hole", 30, w -> below(w, 11.6, 2.6, 22.4), w -> below(w, 10, 1.6, 31));
        shot("i-under-15-plan", 30, w -> below(w, 13.4, 2.6, 23), w -> below(w, 17, 2, 23));
        shot("i-under-16-labels", 30, w -> below(w, 11.6, 2.8, 23), w -> below(w, 13, 1.8, 24.6));
        // Read by somebody.
        step(p -> { p.setGameMode(GameType.SURVIVAL); Vec3 at = LabStage.at(p.serverLevel(), "downstairs_clocks"); at = at.add(-2.4, 0, 0); Vec3 to = at; NewWorld.moving(p, () -> p.teleportTo(p.serverLevel(), to.x, to.y - .4, to.z, 0, 0)); CrashStage.look(p, LabStage.at(p.serverLevel(), "downstairs_clocks")); return true; });
        look(true);
        step(p -> LabStage.read(p, "clocks"));
        for (int i = 0; i < 8; i++) { SCRIPT.add(28); SCRIPT.add(new Shot("i-under-2" + i + "-peter-on-the-clocks")); }
        step(p -> { Vec3 to = below(p.serverLevel(), 14.4, 1, 23); NewWorld.moving(p, () -> p.teleportTo(p.serverLevel(), to.x, to.y - .4, to.z, 0, 0)); CrashStage.look(p, below(p.serverLevel(), 17, 2, 23)); return true; });
        step(p -> LabStage.read(p, "plan"));
        for (int i = 0; i < 8; i++) { SCRIPT.add(36); SCRIPT.add(new Shot("i-under-3" + i + "-peter-on-the-plan")); }
        step(LabStage::done);
        SCRIPT.add(30);
        SCRIPT.add(new Shot("i-under-40-done"));
    }
    private static int supper, night;
    private static boolean nightIn;
    /** The most level dry ground three to five hundred blocks from the town and out of the desert, made quite level for the pictures. */
    private static Vec3 field(ServerLevel w) {
        // Asked of the generator first: making every piece of land that might do took minutes.
        Vec3 l = lamp(w);
        var chunks = w.getChunkSource();
        int best = Integer.MAX_VALUE, bx = 0, bz = 0;
        for (int far = 300; far < 500; far += 40) for (int i = 0; i < 24; i++) {
            int x = (int) (l.x + Math.cos(i * Math.PI / 12) * far), z = (int) (l.z + Math.sin(i * Math.PI / 12) * far), low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            for (int dx = -16; dx <= 16; dx += 8) for (int dz = -16; dz <= 16; dz += 8) {
                int y = chunks.getGenerator().getBaseHeight(x + dx, z + dz, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, w, chunks.randomState());
                low = Math.min(low, y); high = Math.max(high, y);
            }
            if (low > w.getSeaLevel() + 1 && high - low < best && w.getUncachedNoiseBiome(x >> 2, low >> 2, z >> 2).value().getBaseTemperature() < 1.5F) { best = high - low; bx = x; bz = z; }
        }
        for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) w.getChunk((bx >> 4) + cx, (bz >> 4) + cz);
        BlockPos on = new BlockPos(bx, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz), bz);
        while (w.getBlockState(on.below()).is(net.minecraft.tags.BlockTags.LOGS)) on = on.below();
        for (int dx = -11; dx <= 11; dx++) for (int dz = -11; dz <= 13; dz++) for (int dy = -3; dy <= 14; dy++)
            w.setBlock(on.offset(dx, dy, dz), (dy >= 0 ? net.minecraft.world.level.block.Blocks.AIR : dy == -1 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.DIRT).defaultBlockState(), 2 | 16);
        return Vec3.atBottomCenterOf(on);
    }
    /** One of its lines, once it has typed out: over their shoulder, or ({@code close}) on what he holds. */
    private static void lesson(String name, String line, boolean close) {
        step(p -> {
            boolean on = RebornStage.until(p, line);
            StoryActorEntity him = RebornStage.peter();
            Vec3 there = him.getEyePosition(), d = p.getEyePosition().subtract(there).multiply(1, 0, 1).normalize(), side = new Vec3(-d.z, 0, d.x);
            Vec3 at = close ? there.add(d.scale(2.5)).add(side.scale(1)) : p.getEyePosition().add(d.scale(1.6)).add(side.scale(1.3)).add(0, .35, 0);
            Minecraft.getInstance().execute(() -> { Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); TempestCamera.fix(at, there.add(0, close ? -.35 : -.2, 0)); });
            return on;
        });
        step(RebornStage::typed);
        SCRIPT.add(new Shot(name));
    }
    private static void inShop() {
        step(p -> {
            com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.shut(p);
            var shop = com.jayptucker.heroesevolved.reborn.OldPeter.front(p.getServer());
            Vec3 at = Vec3.atBottomCenterOf(shop.door()).subtract(Vec3.atLowerCornerOf(shop.out().getNormal()).scale(3));
            NewWorld.moving(p, () -> p.teleportTo(shop.world(), at.x, at.y, at.z, shop.out().toYRot(), 0));
            return true;
        });
        SCRIPT.add(60);
    }
    private static final java.util.List<Object[]> BURST = new java.util.ArrayList<>();
    private static int bursting;
    /** Photographs from now on, each at its tick after this ({@code -Ponly=...,film}: every tick up to the last, for a video at 20 a second). */
    private static void burst(String name, int... at) { BURST.clear(); for (int t : wants("film") ? java.util.stream.IntStream.rangeClosed(0, at[at.length - 1]).toArray() : at) BURST.add(new Object[] {t, String.format(Locale.ROOT, "%s-t%02d.png", name, t)}); bursting = age; }
    /** The hilt held out by the use key until it has gone round, seen from {@code from} ({@code null}: through their own eyes), offsets from the field with ahead as +z. */
    private static void turned(String name, Vec3 from, Vec3 to, boolean gui, boolean waits, int... at) {
        SCRIPT.add((Step) (mc, p) -> {
            com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.shut(p);
            mc.execute(() -> {
                mc.options.hideGui = from != null;
                mc.options.setCameraType(from == null ? net.minecraft.client.CameraType.FIRST_PERSON : net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                if (from == null) TempestCamera.fix(null, null); else TempestCamera.fix(field.add(from), field.add(to));
            });
            return true;
        });
        SCRIPT.add(12);
        SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> { burst(name, at); mc.options.keyUse.setDown(true); }); return true; });
        SCRIPT.add(14);
        SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> mc.options.keyUse.setDown(false)); return true; });
        SCRIPT.add((Step) (mc, p) -> BURST.isEmpty());
        step(p -> { PreviewQuiet.check("SHOP_DOOR", com.jayptucker.heroesevolved.worldwalking.ShopDoor.standing(p) != null, name + ": it stands"); return true; });
    }
    private static void still(String name, Vec3 from, Vec3 to) {
        SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); TempestCamera.fix(field.add(from), field.add(to)); }); return true; });
        SCRIPT.add(4);
        SCRIPT.add(new Shot(name));
    }
    private static void shut(String name, Vec3 from, Vec3 to) {
        still(name + "-before", from, to);
        SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> burst(name, 1, 3, 5, 7, 9, 12, 16, 22)); com.jayptucker.heroesevolved.worldwalking.ShopDoor.turn(p); return true; });
        SCRIPT.add((Step) (mc, p) -> BURST.isEmpty());
    }
    /** Forward by the key, through their own eyes. */
    private static void walked(String name, int... at) {
        SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); TempestCamera.fix(null, null); }); return true; });
        SCRIPT.add(6);
        SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> { burst(name, at); mc.options.keyUp.setDown(true); }); return true; });
        SCRIPT.add(20);
        SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> mc.options.keyUp.setDown(false)); return true; });
        SCRIPT.add((Step) (mc, p) -> BURST.isEmpty());
        step(p -> { PreviewQuiet.report("SHOP_DOOR " + name + ": at " + p.position() + " in " + p.level().dimension().location()); return true; });
    }

    /** Picks each of these in turn ("" clicks on), and photographs what comes of the last once it has typed out. */
    private static void picks(String name, String... what) {
        step(p -> { for (String w : what) RebornStage.pick(p, w); return true; });
        step(RebornStage::typed);
        SCRIPT.add(new Shot(name));
    }
    /** "NO!" and the way out of town, with three friends stood in it. */
    private static void girders() {
        landed();
        SCRIPT.add(60);
        step(RebornStage::waitsForTour);
        // (After the people's part she has asked "Are you coming?" already, and the scene waits for an answer.)
        step(p -> { com.jayptucker.heroesevolved.story.dialogue.Dialogue.quit(p); RebornStage.keep(); RebornStage.stand(p, "girders_player", 0, marked(p.serverLevel(), "girders_lily", 1)); return true; });
        SCRIPT.add(100);
        // The street and the house, before anything has happened. (It begins by itself once she and they are there.)
        see("j-girders-00-house", 80, w -> house(w, 14, 6, -13), w -> house(w, 8, 5, 4));
        see("j-girders-01-front", 10, w -> house(w, 1, 2.6, -5), w -> house(w, 9, 5.5, 3));
        step(p -> { Minecraft.getInstance().execute(() -> TempestCamera.fix(null, null)); return true; });
        friends();
        step(RebornStage::toTheGirders);
        step(RebornStage::filming);
        step(p -> RebornStage.talking(p) && !RebornStage.filming(p));
        SCRIPT.add(70);
        SCRIPT.add(new Shot("j-girders-90-after"));
        see("j-girders-91-lily", 10, before(RebornStage::lily, 2.3, .8), face(RebornStage::lily));
        step(p -> { Minecraft.getInstance().execute(() -> TempestCamera.fix(null, null)); return RebornStage.until(p, "They don't know what they saw"); });
        SCRIPT.add(60);
        see("j-girders-92-peter", 10, before(RebornStage::peter, 2.4, .9), face(RebornStage::peter));
        see("j-girders-93-iron", 10, w -> house(w, 14.5, 4, -6), w -> house(w, 8.5, 1.5, 2));
        step(p -> { Minecraft.getInstance().execute(() -> TempestCamera.fix(null, null)); RebornStage.through(p); return true; });
        step(RebornStage::filming);
        step(p -> !RebornStage.filming(p));
        SCRIPT.add(40);
        SCRIPT.add(new Shot("k-leaving-90-at-the-barn"));
        see("k-leaving-90b-peter", 10, before(RebornStage::peter, 2.6, .5), face(RebornStage::peter));
        step(p -> { Minecraft.getInstance().execute(() -> TempestCamera.fix(null, null)); return RebornStage.until(p, "You need to lay low"); });
        SCRIPT.add(50);
        SCRIPT.add(new Shot("k-leaving-90c-lay-low"));
        see("k-leaving-91-the-barn", 10, w -> barn(w, 14, 5, -16), w -> barn(w, 7, 3, 3));
        see("k-leaving-92-the-way-back", 10, w -> barn(w, 7.5, 3.4, -1), w -> lamp(w));
        step(p -> { Minecraft.getInstance().execute(() -> TempestCamera.fix(null, null)); return true; });
        step(p -> {
            PreviewQuiet.check("BARN", RebornStage.at(p, com.jayptucker.heroesevolved.reborn.Beat.BARN), "They are at the barn, " + p.position() + ", at " + p.level().getDayTime() % 24_000);
            FRIENDS.forEach(q -> q.discard());
            p.setGameMode(GameType.SPECTATOR);
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true);
            return true;
        });
    }
    /** The same, filmed in one go as a player sees it ({@link FilmRoll}): from Lily under the load to Peter's "lay low" at the barn. */
    private static void girdersFilm() {
        landed();
        SCRIPT.add(60);
        step(RebornStage::waitsForTour);
        step(p -> {
            com.jayptucker.heroesevolved.story.dialogue.Dialogue.quit(p);
            RebornStage.keep();
            RebornStage.stand(p, "girders_player", 0, marked(p.serverLevel(), "girders_lily", 1));
            Minecraft.getInstance().execute(() -> {
                var o = Minecraft.getInstance().options;
                o.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
                o.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FilmRoll.LIVE ? 1D : 0D);
                o.guiScale().set(0);
                Minecraft.getInstance().resizeDisplay();
            });
            return true;
        });
        SCRIPT.add(260);   // the street is built round them
        friends();
        step(p -> { FilmRoll.level(p.getServer()); return true; });
        step(p -> { Minecraft.getInstance().execute(FilmRoll::clock); return true; });
        SCRIPT.add(30);
        step(RebornStage::toTheGirders);
        step(p -> { if (!RebornStage.filming(p)) return false; Minecraft.getInstance().execute(() -> FilmRoll.roll("GIRDERS")); return true; });
        step(p -> RebornStage.talking(p) && !RebornStage.filming(p));
        scene("street");
        step(p -> RebornStage.filming(p) || RebornStage.reads(p, "") && RebornStage.filming(p));
        scene("leaving");
        step(p -> !RebornStage.filming(p));
        scene("barn");
        SCRIPT.add((Step) (mc, p) -> RebornStage.reads(p, "You need to lay low"));
        SCRIPT.add(30);
        step(p -> { Minecraft.getInstance().execute(FilmRoll::cut); return true; });
    }
    /** The First's two scenes, filmed the same way: the news of the landing, and then, at the barn on the night the first power has woken, the one that feels it, and Tomas after it. */
    private static void feltFilm() {
        landed();
        hunted();
        time(13_900);
        step(p -> { ServerLevel w = NewWorld.world(p.getServer()); if (FirstTown.barn(w) == null) return false; Vec3 at = barn(w, 7.5, 1, 3); NewWorld.moving(p, () -> p.teleportTo(w, at.x, at.y, at.z, 0, 0)); return FirstTown.Data.of(w).barnUp; });
        step(p -> {
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty()
                    .replaceWithUnlockedPower(com.jayptucker.heroesevolved.newpower.NewPowers.REDSHIFT));
            RebornStage.laysLow(p, false);
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, barn(p.serverLevel(), 7.5, 2.2, -8));
            Minecraft.getInstance().execute(() -> {
                var o = Minecraft.getInstance().options;
                o.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
                o.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FilmRoll.LIVE ? 1D : 0D);
                o.guiScale().set(0);
                Minecraft.getInstance().resizeDisplay();
            });
            return true;
        });
        SCRIPT.add(260);   // the fields are built round them
        step(p -> { FilmRoll.level(p.getServer()); return true; });
        step(p -> { Minecraft.getInstance().execute(FilmRoll::clock); return true; });
        SCRIPT.add(30);
        step(p -> { PreviewQuiet.report("FIRST_TOWN " + com.jayptucker.heroesevolved.cutscene.Cutscenes.play(p, List.of(com.jayptucker.heroesevolved.cutscene.Cutscene.THRONE))); scene = "king"; return true; });
        SCRIPT.add((Step) (mc, p) -> { if (!com.jayptucker.heroesevolved.client.newworld.ThroneFilm.playing()) return false; mc.execute(() -> FilmRoll.roll("FELT")); return true; });
        step(p -> !com.jayptucker.heroesevolved.cutscene.Cutscenes.showing(p));
        scene("barn");
        SCRIPT.add(40);
        step(p -> { RebornStage.laysLow(p, true); return true; });
        step(p -> com.jayptucker.heroesevolved.nights.Felt.watching(p));
        scene("felt");
        step(p -> !com.jayptucker.heroesevolved.nights.Felt.watching(p));
        scene("after");
        step(p -> NightStage.here());
        SCRIPT.add(10);
        // To him, as a player would go.
        SCRIPT.add((Step) (mc, p) -> { Vec3 him = NightStage.tomas().add(0, 2, 0); mc.execute(() -> toward = him); return true; });
        SCRIPT.add(30);
        SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> mc.options.keyUp.setDown(!NightStage.spoken(p))); return NightStage.spoken(p); });
        SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> { mc.options.keyUp.setDown(false); toward = null; }); return true; });
        step(p -> RebornStage.reads(p, "They know you're here."));
        SCRIPT.add(20);
        step(p -> { Minecraft.getInstance().execute(FilmRoll::cut); return true; });
    }
    /** What this player's eyes go round to, a little each tick, or null. */
    private static Vec3 toward;
    private static void turn(net.minecraft.client.player.LocalPlayer me) {
        if (toward == null) return;
        Vec3 d = toward.subtract(me.getEyePosition());
        me.setYRot(me.getYRot() + net.minecraft.util.Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-d.x, d.z)) - me.getYRot()) * .16F);
        me.setXRot(me.getXRot() + ((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())) - me.getXRot()) * .16F);
    }
    private static void scene(String name) { step(p -> { Minecraft.getInstance().execute(() -> scene = name); return true; }); }
    private static String scene = "girders";
    /** Three who are in it with them. */
    private static void friends() {
        step(p -> {
            String[] names = {"Robin", "Ash", "Morgan"};
            net.minecraft.world.item.Item[] worn = {net.minecraft.world.item.Items.LEATHER_CHESTPLATE, net.minecraft.world.item.Items.CHAINMAIL_CHESTPLATE, net.minecraft.world.item.Items.IRON_LEGGINGS};
            for (int i = 0; i < 3; i++) friend(p, names[i], marked(p.serverLevel(), "girders_player", 0).add(.4 * i, 0, .3), worn[i]);
            return true;
        });
    }
    /** They have come down, and stand at Guynorman's door. */
    private static void landed() {
        step(p -> {
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
            com.jayptucker.heroesevolved.story.companion.PeterStage.crossed(p.getServer());
            PreviewQuiet.report("FIRST_TOWN " + NewWorldAdmin.crossNow(p));
            p.getServer().getCommands().performPrefixedCommand(p.getServer().createCommandSourceStack(), "heroesevolved newworld land");
            return true;
        });
        SCRIPT.add((Step) (mc, p) -> !Landfall.falling(p) && p.level() == NewWorld.world(p.getServer()));
        step(p -> {
            p.setGameMode(GameType.SURVIVAL);
            com.jayptucker.heroesevolved.endgame.BladeWounds.over(p);
            com.jayptucker.heroesevolved.guidance.GuidanceService.apply(p, 1, 0);
            Minecraft.getInstance().execute(() -> { Minecraft.getInstance().options.hideGui = false; Minecraft.getInstance().options.guiScale().set(3); Minecraft.getInstance().resizeDisplay(); });
            RebornStage.stand(p, "lily_waits", 0, lab(p.serverLevel(), 10, 1, -8));
            return true;
        });
    }
    private static void look(boolean gui) {
        step(p -> { Minecraft.getInstance().execute(() -> { Minecraft.getInstance().options.hideGui = !gui; TempestCamera.fix(null, null); }); return true; });
    }
    /** Somebody who can be hunted, and can't be hurt. */
    private static void hunted() {
        step(p -> {
            p.getServer().setDifficulty(Difficulty.NORMAL, true);
            p.setGameMode(GameType.SURVIVAL);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 1_000_000, 4, false, false, false));
            return true;
        });
    }
    /** {@code far} blocks from {@code at} toward {@code from}, {@code up} over it, and {@code side} to the right of that line. */
    private static Vec3 off(Vec3 at, Vec3 from, double far, double up, double side) {
        Vec3 d = from.subtract(at).multiply(1, 0, 1).normalize();
        return at.add(d.scale(far)).add(-d.z * side, up, d.x * side);
    }
    /** The new world's nights: them coming out of the trees, the baker, one that only looks, an old power in a monster, and its light. */
    private static void nights() {
        hunted();
        time(18000);
        step(p -> NightStage.out(p, lamp(NewWorld.world(p.getServer()))));
        SCRIPT.add(100);
        look(false);
        step(p -> { NightStage.start(p, 0); return true; });
        SCRIPT.add(88);
        see("n-night-01-seam", 2, w -> off(NightStage.door(0), NightStage.ground(), 6, 1.9, 1.5), w -> NightStage.door(0).add(0, 1.5, 0));
        see("n-night-02-seams", 2, w -> NightStage.ground().add(0, 1.7, 0), w -> NightStage.door(0).add(0, 1.6, 0));
        see("n-night-03-out", 34, w -> off(NightStage.door(0), NightStage.ground(), 5.5, 1.7, 1.2), w -> NightStage.at(0).add(0, 1.7, 0));
        see("n-night-04-they-look", 12, w -> NightStage.ground().add(0, 1.7, 0), w -> NightStage.at(0).add(0, 1.6, 0));
        see("n-night-05-they-come", 45, w -> off(NightStage.ground(), NightStage.at(0), -5, 3, 2.5), w -> NightStage.ground().add(0, 1.4, 0));
        see("n-night-06-they-come", 30, w -> off(NightStage.ground(), NightStage.at(0), -6, 4, -3), w -> NightStage.ground().add(0, 1.4, 0));
        see("n-night-07-fight", 40, w -> off(NightStage.ground(), NightStage.at(0), 1, 6, 7), w -> NightStage.ground().add(0, 1.4, 0));
        step(p -> { NightStage.stop(p); return true; });
        SCRIPT.add(30);
        // One that only looks.
        step(p -> { NightStage.start(p, 3); return true; });
        see("n-night-10-watcher-from-here", 50, w -> NightStage.ground().add(0, 1.7, 0), w -> NightStage.watcher().add(0, 1.6, 0));
        see("n-night-11-watcher", 20, w -> off(NightStage.watcher(), NightStage.ground(), 9, 2, 2), w -> NightStage.watcher().add(0, 1.6, 0));
        step(p -> { NightStage.stop(p); return true; });
        SCRIPT.add(30);
        // Old powers in what lives here.
        var old = GuardStage.powers();
        for (int i = 0; i < 4; i++) {
            var power = old.get(i * 5);
            step(p -> { NightStage.lit(p, NightStage.ground().add(9, 0, 4), power); return true; });
            see("n-night-2" + i + "-lit-" + power.getPath(), 30, w -> off(NightStage.lit(), NightStage.ground(), 4.2, 1.7, .8), w -> NightStage.lit().add(0, 1.1, 0));
        }
        step(p -> { NightStage.lit(p, NightStage.door(0), old.get(0)); return true; });
        see("n-night-24-lit-far", 30, w -> NightStage.ground().add(0, 1.7, 0), w -> NightStage.lit().add(0, 1.1, 0));
        step(p -> { NightStage.unlit(); NightStage.piece(p, NightStage.ground().add(3, .4, 0)); return true; });
        see("n-night-25-piece", 40, w -> NightStage.ground().add(1.2, 1.2, .6), w -> NightStage.ground().add(3, .4, 0));
        step(p -> { NightStage.use(p); p.teleportTo(p.serverLevel(), NightStage.ground().x, NightStage.ground().y, NightStage.ground().z, -90, 5); return true; });
        SCRIPT.add(20);
        see("n-night-26-held", 10, w -> NightStage.ground().add(2.6, 1.5, 1), w -> NightStage.ground().add(0, 1.2, 0));
        step(p -> { NightStage.used(p); return true; });
        for (int i = 0; i < 4; i++) see("n-night-27-used-" + i, 4, w -> NightStage.ground().add(2.6, 1.5, 1), w -> NightStage.ground().add(0, 1.2, 0));
        // The baker, in the wheat outside the barn's door.
        step(p -> { ServerLevel w = NewWorld.world(p.getServer()); if (FirstTown.barn(w) == null) return true; Vec3 at = barn(w, 7.5, 1, 1); NewWorld.moving(p, () -> p.teleportTo(w, at.x, at.y, at.z, 0, 0)); return FirstTown.Data.of(w).barnUp; });
        SCRIPT.add(140);
        step(p -> { NightStage.start(p, 2); return true; });
        see("n-night-30-tomas-from-the-door", 40, w -> barn(w, 7.5, 2.7, .6), w -> NightStage.tomas().add(0, 1.6, 0));
        see("n-night-31-tomas", 10, w -> off(NightStage.tomas(), barn(w, 7.5, 1, 0), 3.4, 1.9, .9), w -> NightStage.tomas().add(0, 1.6, 0));
        look(true);
        step(p -> { Vec3 at = off(NightStage.tomas(), p.position(), 4, .2, 0); p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0); p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, NightStage.tomas().add(0, 2, 0)); return true; });
        step(p -> NightStage.spoken(p));
        SCRIPT.add(60);
        SCRIPT.add(new Shot("n-night-32-tomas-says"));
        step(p -> { RebornStage.through(p); return !NightStage.spoken(p); });
        SCRIPT.add(90);
        // Shut in, with them round the barn.
        step(p -> { NightStage.stop(p); Vec3 at = barn(p.serverLevel(), 7.5, 1, 9); p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 180, 0); NightStage.start(p, 0); return true; });
        look(false);
        SCRIPT.add(420);
        see("n-night-40-round-the-barn", 20, w -> barn(w, 26, 14, -22), w -> barn(w, 7, 2, 4));
        see("n-night-41-at-the-door", 20, w -> barn(w, 13, 4, -10), w -> barn(w, 7.5, 2, 0));
        see("n-night-42-one-of-them", 20, w -> off(NightStage.at(0), barn(w, 7.5, 1, 9), -5, 3, 2.5), w -> NightStage.at(0).add(0, 1.6, 0));
        step(p -> { NightStage.stop(p); return true; });
        time(3000);
    }
    /** What each old power does about a blow, on a lawn in the sky; and how those without a power's arms of their own cast. */
    private static void guards() {
        hunted();
        time(3000);
        look(false);
        step(p -> {
            ServerLevel w = NewWorld.world(p.getServer());
            BlockPos at = BlockPos.containing(lamp(w)).offset(0, 90, 150);
            NewWorld.moving(p, () -> p.teleportTo(w, at.getX() + .5, at.getY(), at.getZ() + 9.5, 180, 0));
            GuardStage.pad(w, at);
            return true;
        });
        SCRIPT.add(60);
        step(p -> { FRIENDS.clear(); friend(p, "Robin", GuardStage.pad().add(2.6, 0, 0), net.minecraft.world.item.Items.LEATHER_CHESTPLATE); FRIENDS.getFirst().setYRot(90); FRIENDS.getFirst().setYHeadRot(90); return true; });
        SCRIPT.add(20);
        for (var power : GuardStage.powers()) {
            var kind = GuardGeometry.kind(power);
            String name = "p-guard-" + kind.name().toLowerCase(Locale.ROOT) + "-" + power.getPath();
            step(p -> { GuardStage.put(p.serverLevel(), EntityType.ZOMBIE, power, FRIENDS.getFirst()); return true; });
            SCRIPT.add(12);
            step(p -> { GuardStage.strike(FRIENDS.getFirst(), true, 6); return true; });
            see(name + "-1", 5, w -> GuardStage.lens(kind), w -> GuardStage.pad().add(kind == GuardGeometry.Kind.ASIDE ? -.4 : .7, 1, 0));
            see(name + "-2", 4, w -> GuardStage.lens(kind), w -> GuardStage.pad().add(kind == GuardGeometry.Kind.ASIDE ? -.4 : .7, 1, 0));
            if (kind == GuardGeometry.Kind.WALL || kind == GuardGeometry.Kind.SHIELD) {
                step(p -> { GuardStage.strike(FRIENDS.getFirst(), false, 5); return true; });
                see(name + "-3-hit", 1, w -> GuardStage.lens(kind), w -> GuardStage.pad().add(kind == GuardGeometry.Kind.ASIDE ? -.4 : .7, 1, 0));
                step(p -> { for (int i = 0; i < 8; i++) GuardStage.strike(FRIENDS.getFirst(), false, 9); return true; });
                see(name + "-4-broken", 3, w -> GuardStage.lens(kind), w -> GuardStage.pad().add(kind == GuardGeometry.Kind.ASIDE ? -.4 : .7, 1, 0));
            } else see(name + "-3", 6, w -> GuardStage.lens(kind), w -> GuardStage.pad().add(kind == GuardGeometry.Kind.ASIDE ? -.4 : .7, 1, 0));
        }
        record Cast(EntityType<? extends net.minecraft.world.entity.Mob> type, String power, String move, int after) {}
        for (Cast c : List.of(new Cast(EntityType.ZOMBIE, "cryokinesis", "ice_lance", 7), new Cast(EntityType.ZOMBIE, "cryokinesis", "cold_snap", 11),
                new Cast(EntityType.SKELETON, "pyrokinesis", "fire_stream", 7), new Cast(EntityType.SKELETON, "cryokinesis", "ice_lance", 7),
                new Cast(EntityType.WITCH, "pyrokinesis", "fire_stream", 7), new Cast(EntityType.PILLAGER, "pyrokinesis", "fire_stream", 7))) {
            String name = "q-cast-" + net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(c.type).getPath() + "-" + c.move;
            step(p -> { GuardStage.put(p.serverLevel(), c.type, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", c.power), FRIENDS.getFirst()); return true; });
            SCRIPT.add(12);
            step(p -> { GuardStage.cast(c.move, FRIENDS.getFirst()); return true; });
            see(name + "-1", c.after, w -> GuardStage.pad().add(2, 1.9, 2.6), w -> GuardStage.pad().add(.2, 1.1, 0));
            see(name + "-2", 4, w -> GuardStage.pad().add(2, 1.9, 2.6), w -> GuardStage.pad().add(.2, 1.1, 0));
        }
        step(p -> { GuardStage.clear(); FRIENDS.forEach(q -> q.discard()); FRIENDS.clear(); return true; });
    }

    /** The barn's first night and dawn, what stirs in two of them, his call, the beam at his table, and the hole after it. */
    private static void beam() {
        if (!wants("girders")) landed();
        step(p -> { FRIENDS.clear(); RebornStage.barn(p); p.setGameMode(GameType.SURVIVAL); return true; });
        SCRIPT.add(120);
        step(p -> {
            Minecraft.getInstance().execute(() -> { Minecraft.getInstance().options.hideGui = false; TempestCamera.fix(null, null); });
            friend(p, "Robin", marked(p.serverLevel(), "barn_peter", 0).add(barn(p.serverLevel(), 5, 0, 9).subtract(barn(p.serverLevel(), 7, 0, 6))), net.minecraft.world.item.Items.LEATHER_CHESTPLATE);
            friend(p, "Ash", marked(p.serverLevel(), "barn_peter", 0).add(barn(p.serverLevel(), 7.4, 0, 10).subtract(barn(p.serverLevel(), 7, 0, 6))), net.minecraft.world.item.Items.CHAINMAIL_CHESTPLATE);
            RebornStage.asleep(FRIENDS.get(0), 0);
            RebornStage.asleep(FRIENDS.get(1), 1);
            // It came back for this one in the street.
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty()
                    .replaceWithUnlockedPower(com.jayptucker.heroesevolved.newpower.NewPowers.REDSHIFT));
            return true;
        });
        SCRIPT.add(20);
        // As they lay in their craters: each in turn, from over them.
        for (int i = 0; i < 2; i++) {
            int who = i;
            // (A stand-in isn't ticked, so it is told its pose as well.)
            step(p -> {
                FRIENDS.get(who).setForcedPose(net.minecraft.world.entity.Pose.SLEEPING);
                FRIENDS.get(who).setPose(net.minecraft.world.entity.Pose.SLEEPING);
                Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true);
                return true;
            });
            see("l-stir-" + (i == 0 ? "aurora" : "sunborn") + "-crater-0", 20, w -> FRIENDS.get(who).position().add(1.9, 1.7, 1.1), w -> FRIENDS.get(who).position().add(0, .2, .1));
            step(p -> { RebornStage.stir(FRIENDS.get(who), 0); return true; });
            for (int n = 1; n < 5; n++) { SCRIPT.add(n == 1 ? 10 : 6); SCRIPT.add(new Shot("l-stir-" + (i == 0 ? "aurora" : "sunborn") + "-crater-" + n)); }
            step(p -> { FRIENDS.get(who).setForcedPose(null); FRIENDS.get(who).setPose(net.minecraft.world.entity.Pose.STANDING); return true; });
        }
        // The night.
        step(p -> { Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = false); return true; });
        time(13_300);
        step(p -> { Minecraft.getInstance().execute(() -> TempestCamera.fix(null, null)); return RebornStage.withPeter() || RebornStage.peter() != null && RebornStage.peter().position().distanceToSqr(barn(p.serverLevel(), 7, 1, 1)) < 12; });
        see("l-barn-1-he-comes", 1, w -> barn(w, 5.6, 2.8, 8.5), face(RebornStage::peter));
        step(p -> RebornStage.withPeter());
        SCRIPT.add(40);
        see("l-barn-2-shes-home", 5, before(RebornStage::peter, 2.3, .7), face(RebornStage::peter));
        until("Forty-one years", 50);
        see("l-barn-3-forty-one-years", 5, before(RebornStage::peter, 1.9, -.7), face(RebornStage::peter));
        until("You stay out of sight", 40);
        see("l-barn-4-stay-out-of-sight", 5, w -> barn(w, 11.5, 3.6, 12), w -> barn(w, 6.8, 1.4, 5));
        step(p -> { RebornStage.through(p); Minecraft.getInstance().execute(() -> TempestCamera.fix(null, null)); return true; });
        SCRIPT.add(60);
        step(p -> { PreviewQuiet.check("BARN_NIGHT", RebornStage.at(p, com.jayptucker.heroesevolved.reborn.Beat.LOW), "They lay low, and he is gone: " + (RebornStage.peter() == null)); return true; });
        step(p -> RebornStage.peter() == null);
        // The dawn after it.
        time(24_050);
        step(p -> { Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true); return RebornStage.stirs(); });
        SCRIPT.add(16);
        see("l-dawn-1-aurora", 4, w -> barn(w, 7.6, 2.7, 7.2), w -> FRIENDS.get(0).position().add(0, 1, 0));
        see("l-dawn-2-sunborn", 4, w -> barn(w, 5.2, 2.7, 7.6), w -> FRIENDS.get(1).position().add(0, 1, 0));
        see("l-dawn-3-all", 4, w -> barn(w, 10.6, 3.6, 5.2), w -> barn(w, 6, 1.8, 9.2));
        step(p -> { Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = false); return RebornStage.withPeter(); });
        until("...There", 30);
        see("l-dawn-4-peter", 5, before(RebornStage::peter, 2.1, .7), face(RebornStage::peter));
        step(p -> { RebornStage.through(p); FRIENDS.forEach(q -> q.discard()); FRIENDS.clear(); return true; });
        step(p -> RebornStage.peter() == null);
        // He calls. This player has Aurora asleep in them now, and one of the others Sunborn.
        time(26_000);
        step(p -> {
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
            RebornStage.asleep(p, 0);
            Vec3 at = lab(p.serverLevel(), 10, 1, -8);
            p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0);
            RebornStage.calls(p);
            Minecraft.getInstance().execute(() -> TempestCamera.fix(null, null));
            return true;
        });
        SCRIPT.add(70);
        SCRIPT.add(new Shot("m-call-1-it-wont-go-out"));
        step(p -> { Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT)); return true; });
        SCRIPT.add(10);
        SCRIPT.add(new Shot("m-call-2-from-the-front"));
        step(p -> {
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            String[] names = {"Robin", "Ash", "Morgan"};
            net.minecraft.world.item.Item[] worn = {net.minecraft.world.item.Items.LEATHER_CHESTPLATE, net.minecraft.world.item.Items.CHAINMAIL_CHESTPLATE, net.minecraft.world.item.Items.IRON_LEGGINGS};
            RebornStage.stand(p, "table_player", 0, marked(p.serverLevel(), "table_middle", 1));
            for (int i = 0; i < 3; i++) friend(p, names[i], marked(p.serverLevel(), "table_player", 0).add(.2 * i, 0, 0), worn[i]);
            RebornStage.asleep(FRIENDS.get(0), 1);
            return true;
        });
        step(p -> RebornStage.withGuy());
        SCRIPT.add(70);
        SCRIPT.add(new Shot("m-tracker-1-you-came"));
        see("m-tracker-2-you-came", 5, before(RebornStage::guy, 2.2, .7), face(RebornStage::guy));
        until("...I put a thing in her bag", 40);
        see("m-tracker-3-on-the-table", 5, w -> RebornStage.kitchen(w, 8.6, 3.2, 23.1), w -> RebornStage.kitchen(w, 7.5, 2.1, 24.5));
        step(p -> { Minecraft.getInstance().execute(() -> TempestCamera.fix(null, null)); RebornStage.through(p); return true; });
        step(RebornStage::filming);
        step(p -> RebornStage.withGuy() && !RebornStage.filming(p));
        SCRIPT.add(60);
        SCRIPT.add(new Shot("m-tracker-4-after"));
        until("Could you do that", 40);
        see("m-tracker-5-could-you", 5, before(RebornStage::guy, 1.9, .5), face(RebornStage::guy));
        until("It was the gas", 60);
        see("m-tracker-6-the-gas", 5, w -> RebornStage.kitchen(w, 5, 3.2, 35), w -> RebornStage.kitchen(w, 7.5, 2.4, 29));
        step(p -> { Minecraft.getInstance().execute(() -> TempestCamera.fix(null, null)); RebornStage.through(p); return true; });
        SCRIPT.add(40);
        step(p -> {
            PreviewQuiet.check("TRACKER", RebornStage.at(p, com.jayptucker.heroesevolved.reborn.Beat.TRACKER) && RebornStage.both(p, FRIENDS.get(0)), "They follow it, and both are awake");
            RebornStage.holds(p, FRIENDS);
            return true;
        });
        SCRIPT.add(50);
        SCRIPT.add(new Shot("m-tracker-7-in-the-hand"));
        see("m-hole-1-outside", 40, w -> RebornStage.kitchen(w, 13, 5, 45), w -> RebornStage.kitchen(w, 7.5, 3.2, 31));
        see("m-hole-2-inside", 20, w -> RebornStage.kitchen(w, 11.6, 3.4, 21.6), w -> RebornStage.kitchen(w, 7, 2.6, 30));
        step(p -> { FRIENDS.forEach(q -> q.discard()); FRIENDS.clear(); Vec3 at = out(p.serverLevel()); p.setGameMode(GameType.SPECTATOR); p.teleportTo(p.serverLevel(), at.x, at.y + 3, at.z, 0, 0); return true; });
        SCRIPT.add(60);
        see("m-hole-3-patched", 100, w -> RebornStage.kitchen(w, 13, 5, 45), w -> RebornStage.kitchen(w, 7.5, 3.2, 31));
        step(p -> { Minecraft.getInstance().execute(() -> { TempestCamera.fix(null, null); Minecraft.getInstance().options.hideGui = true; }); return true; });
    }
    /** The ship as the story has her: the dark across her door, Tomas by it, Lily taken, True Blue, and three men out of the glass. */
    private static void ship() {
        landed();
        step(p -> {
            FRIENDS.clear();
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 1_000_000, 4, false, false, false));
            ShipStage.start(p);
            return true;
        });
        SCRIPT.add(140);
        step(ShipStage::out);
        SCRIPT.add(12);
        SCRIPT.add(new Shot("r-ship-01-turned-away"));
        look(false);
        // The two of them, first outside where she keeps people out, then in together.
        step(p -> { ShipStage.put(p, -27, 6, 11.5, -90); return true; });
        SCRIPT.add(20);
        step(p -> {
            friend(p, "Robin", p.position(), net.minecraft.world.item.Items.LEATHER_CHESTPLATE);
            ShipStage.power(FRIENDS.getFirst(), com.jayptucker.heroesevolved.newpower.NewPowers.SUNBORN);
            FRIENDS.getFirst().tickCount = 100;
            return true;
        });
        SCRIPT.add(10);
        step(p -> { ShipStage.put(FRIENDS.getFirst(), -10, 3, 14.5, -90); ShipStage.put(p, -15, 4, 10, -90); return ShipStage.tomas(); });
        see("r-ship-02-from-afar", 80, w -> ShipStage.at(-52, 26, -34), w -> ShipStage.at(40, 8, 11));
        see("r-ship-03-the-dark", 20, w -> ShipStage.at(-13, 6.4, 9.5), w -> ShipStage.at(9, 6, 11.5));
        see("r-ship-04-the-dark-close", 10, w -> ShipStage.at(3.2, 5.2, 8.6), w -> ShipStage.at(9, 5.6, 11.8));
        for (int i = 0; i < 3; i++) { SCRIPT.add(14); SCRIPT.add(new Shot("r-ship-04-the-dark-close-" + i)); }
        see("r-ship-05-tomas", 10, w -> ShipStage.him(3.6, 1.5, 1.2), w -> ShipStage.him(0, 1.0, 0));
        see("r-ship-06-tomas-and-ship", 10, w -> ShipStage.him(6.5, 4.6, -4), w -> ShipStage.him(-3, 1.4, 1));
        look(true);
        step(p -> { Vec3 at = ShipStage.him(2.4, .1, 0); p.teleportTo(p.serverLevel(), at.x, at.y, at.z, -90, 12); return true; });
        step(ShipStage::talking);
        SCRIPT.add(70);
        SCRIPT.add(new Shot("r-ship-07-he-speaks"));
        step(p -> ShipStage.until(p, "Tomas", "It says Tomas", "[Turn his collar", "Who are you?"));
        SCRIPT.add(50);
        SCRIPT.add(new Shot("r-ship-08-his-name"));
        step(p -> { for (int i = 0; i < 80 && !ShipStage.say(p, "Will you open it"); i++); return true; });
        look(false);
        step(ShipStage::opening);
        see("r-ship-10-hands-in", 12, w -> ShipStage.at(1.5, 5.4, 8.2), w -> ShipStage.at(8.4, 5, 11.6));
        for (int i = 0; i < 5; i++) { SCRIPT.add(7); SCRIPT.add(new Shot("r-ship-11-it-parts-" + i)); }
        step(ShipStage::open);
        see("r-ship-12-open", 14, w -> ShipStage.at(-7, 6, 11.5), w -> ShipStage.at(12, 5.4, 11.5));
        see("r-ship-13-from-inside", 60, w -> ShipStage.at(14, 5, 11.5), w -> ShipStage.at(-4, 4.4, 11.5));
        // Her last hold.
        step(p -> { ShipStage.won(p); ShipStage.put(p, 100, 3, 11.5, -90); return true; });
        SCRIPT.add(80);
        look(true);
        step(p -> { ShipStage.mark(FRIENDS.getFirst(), 1); ShipStage.mark(p, 0); return true; });
        step(p -> ShipStage.film() > 0);
        step(p -> ShipStage.film() == 0);
        SCRIPT.add(24);
        SCRIPT.add(new Shot("s-ship-20-after"));
        look(false);
        see("s-ship-21-hold", 10, w -> ShipStage.at(103.5, 7.4, 16), w -> ShipStage.at(118, 4, 7));
        step(p -> { ShipStage.trueBlue(p, FRIENDS.getFirst()); return true; });
        int[] waits = {18, 26, 10, 16};
        for (int i = 0; i < 4; i++) {
            step(p -> { ShipStage.aim(p); return true; });
            boolean gathers = i == 0;
            // The two of them over it first, from in front; then from over their shoulders, all the way down the hold.
            see("s-ship-22-blue-" + i, waits[i], w -> gathers ? ShipStage.at(107.2, 5.4, 14.6) : ShipStage.at(100.8, 6.3, 14.2), w -> gathers ? ShipStage.at(103.6, 4.3, 11.5) : ShipStage.at(112, 4.4, 11.4));
        }
        step(p -> { ShipStage.burst(); return true; });
        look(true);
        SCRIPT.add(50);
        SCRIPT.add(new Shot("s-ship-23-what-to-do"));
        step(p -> { ShipStage.beat(p); return true; });
        step(ShipStage::glass);
        look(false);
        // Three men out of the glass.
        see("t-glass-01-hold", 20, w -> ShipStage.at(102.5, 6.6, 12.5), w -> ShipStage.at(118, 4, 9.5));
        step(p -> { ShipStage.before(p, 0); return true; });
        look(true);
        SCRIPT.add(10);
        SCRIPT.add(new Shot("t-glass-02-frosted"));
        step(p -> { ShipStage.hands(p, 0); return true; });
        SCRIPT.add(24);
        SCRIPT.add(new Shot("t-glass-03-hands-first-person"));
        look(false);
        // (Somebody else's hands as well: a camera of its own shows nobody of whoever is watching.)
        step(p -> {
            ServerPlayer q = FRIENDS.getFirst();
            Vec3 at = ShipStage.pod(0, 1.1, 0, 0);
            q.moveTo(at.x, at.y, at.z, ShipStage.facing(0), 8);
            q.setYHeadRot(q.getYRot());
            q.setYBodyRot(q.getYRot());
            ShipStage.hands(q, 0);
            return true;
        });
        see("t-glass-04-hands", 12, w -> ShipStage.pod(0, 2.6, 2.1, 2.2), w -> ShipStage.pod(0, .5, 1.2, 0));
        see("t-glass-05-face", 14, w -> ShipStage.pod(0, 1.9, 1.7, -.7), w -> ShipStage.pod(0, 0, 1.4, 0));
        step(p -> ShipStage.freed(p) == 1);
        see("t-glass-06-out", 6, w -> ShipStage.pod(0, 3.6, 2.6, 2.6), w -> ShipStage.pod(0, .9, .6, 0));
        see("t-glass-07-up", 46, w -> ShipStage.pod(0, 4, 2, 1.8), w -> ShipStage.pod(0, 1.2, 1, 0));
        // One that nobody got to.
        step(p -> {
            if (ShipStage.folded(p)) return true;
            Vec3 from = ShipStage.pod(ShipStage.next(p), 5, 2.4, 2.4), to = ShipStage.pod(ShipStage.next(p), 0, 1.2, 0);
            Minecraft.getInstance().execute(() -> TempestCamera.fix(from, to));
            return false;
        });
        for (int i = 0; i < 6; i++) { SCRIPT.add(1); SCRIPT.add(new Shot("t-glass-08-folds-" + i)); }
        step(p -> { ShipStage.free(p); return true; });
        SCRIPT.add(20);
        step(p -> { ShipStage.free(p); return true; });
        look(true);
        step(ShipStage::talking);
        SCRIPT.add(60);
        SCRIPT.add(new Shot("t-glass-10-they-talk"));
        step(p -> { ShipStage.say(p); return true; });
        SCRIPT.add(60);
        SCRIPT.add(new Shot("t-glass-11-they-talk"));
        look(false);
        see("t-glass-12-the-three", 10, w -> ShipStage.at(110, 5.6, 11.8), w -> ShipStage.pod(ShipStage.last(), 1.6, 1, 0));
        look(true);
        step(p -> ShipStage.until(p, "That's Noonday"));
        SCRIPT.add(60);
        SCRIPT.add(new Shot("t-glass-13-noonday"));
        step(p -> ShipStage.say(p));
        SCRIPT.add(20);
        step(p -> { ShipStage.pass(p); return true; });
        SCRIPT.add(40);
        SCRIPT.add(new Shot("t-glass-14-the-pass"));
        step(p -> { FRIENDS.forEach(q -> q.discard()); FRIENDS.clear(); p.setGameMode(GameType.SPECTATOR); return true; });
        look(false);
        page(1, "t-glass-15-journal");
    }
    private static Function<ServerLevel, Vec3> noon(double x, double y, double z) { return w -> NoonStage.at(w, x, y, z); }
    /** Noonday as the story has it: the keep-out, the locked hall, the run in the dark, the iron door, the title, and the empty dome. */
    /** Only its iron door, all three of them up there at once: {@code -Ponly=door}. */
    private static void door() {
        atTheDoor();
        ironDoor();
    }
    /** The same, filmed in one go as whoever runs sees it ({@link FilmRoll}): {@code -Ponly=doorfilm}. */
    private static void doorFilm() {
        atTheDoor();
        filmed("DOOR", NoonStage::door, com.jayptucker.heroesevolved.client.reborn.DoorFilm::playing, p -> { NoonStage.aims(FRIENDS.get(1)); return !NoonStage.doorPlays(); }, FilmRoll.LIVE ? 160 : 2);
    }
    /** The locked hall, and the first of the run in the dark, filmed in one go: {@code -Ponly=hallfilm}. */
    private static void hallFilm() {
        atNoonday(NoonStage::beaten);
        step(p -> { NoonStage.put(p, 25.5, 8, 28.6, 25.5, 9, 26.5); return true; });
        SCRIPT.add(20);
        step(p -> { NoonStage.pass(p); return true; });
        step(NoonStage::opened);
        SCRIPT.add(40);
        filmed("HALL", NoonStage::hall, com.jayptucker.heroesevolved.client.reborn.HallFilm::playing, p -> !NoonStage.hallPlays(), FilmRoll.LIVE ? 180 : 136);
    }
    /** The run out of town on its own, filmed in one go: {@code -Ponly=runfilm}. */
    private static void runFilm() {
        landed();
        SCRIPT.add(60);
        step(RebornStage::waitsForTour);
        step(p -> {
            com.jayptucker.heroesevolved.story.dialogue.Dialogue.quit(p);
            RebornStage.keep();
            RebornStage.stand(p, "girders_player", 0, marked(p.serverLevel(), "girders_lily", 1));
            FRIENDS.clear();
            return true;
        });
        SCRIPT.add(260);   // the street is built round them
        friends();
        step(p -> { RebornStage.fell(p); return true; });
        SCRIPT.add(40);
        filmed("RUN", (q, i) -> { if (i == 0) RebornStage.runs(q, FRIENDS); }, com.jayptucker.heroesevolved.client.reborn.LeavingFilm::playing, p -> !RebornStage.filming(p), FilmRoll.LIVE ? 170 : 130);
    }
    /** The two hands on the tracker, and what Guynorman says after, filmed in one go: {@code -Ponly=handsfilm}. */
    private static void handsFilm() {
        landed();
        step(p -> {
            FRIENDS.clear();
            RebornStage.asleep(p, 0);
            Vec3 at = lab(p.serverLevel(), 10, 1, -8);
            p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0);
            RebornStage.calls(p);
            return true;
        });
        time(26_000);
        SCRIPT.add(70);
        step(p -> {
            String[] names = {"Robin", "Ash", "Morgan"};
            net.minecraft.world.item.Item[] worn = {net.minecraft.world.item.Items.LEATHER_CHESTPLATE, net.minecraft.world.item.Items.CHAINMAIL_CHESTPLATE, net.minecraft.world.item.Items.IRON_LEGGINGS};
            RebornStage.stand(p, "table_player", 0, marked(p.serverLevel(), "table_middle", 1));
            for (int i = 0; i < 3; i++) friend(p, names[i], marked(p.serverLevel(), "table_player", 0).add(.2 * i, 0, 0), worn[i]);
            RebornStage.asleep(FRIENDS.get(0), 1);
            return true;
        });
        step(p -> RebornStage.withGuy());
        SCRIPT.add(40);
        filmed("HANDS", (q, i) -> { if (i == 0) RebornStage.through(q); }, com.jayptucker.heroesevolved.client.reborn.BeamFilm::playing, p -> !RebornStage.filming(p), FilmRoll.LIVE ? 200 : 158);
    }
    /** The First feeling the first power wake, as the console shows it, filmed in one go: {@code -Ponly=knowsfilm}. */
    private static void knowsFilm() {
        landed();
        SCRIPT.add(260);   // the town is built round them, or the server is too busy with it to keep up with the frames
        step(p -> { FRIENDS.clear(); return true; });
        filmed("KNOWS", (q, i) -> PreviewQuiet.report("FIRST_TOWN " + com.jayptucker.heroesevolved.cutscene.Cutscenes.play(q, List.of(com.jayptucker.heroesevolved.cutscene.Cutscene.FELT))),
                com.jayptucker.heroesevolved.client.newworld.FeltFilm::playing, p -> !com.jayptucker.heroesevolved.cutscene.Cutscenes.showing(p), FilmRoll.LIVE ? 130 : 92);
    }
    /** Lily taken out of the glass, and the first of the fight, filmed in one go: {@code -Ponly=coldfilm}. */
    private static void coldFilm() {
        landed();
        step(p -> {
            FRIENDS.clear();
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 1_000_000, 4, false, false, false));
            ShipStage.start(p);
            return true;
        });
        SCRIPT.add(140);
        step(p -> { ShipStage.aboard(p); ShipStage.put(p, -15, 4, 10, -90); return true; });
        SCRIPT.add(20);
        step(p -> {
            friend(p, "Robin", p.position(), net.minecraft.world.item.Items.LEATHER_CHESTPLATE);
            friend(p, "Ash", p.position(), net.minecraft.world.item.Items.IRON_CHESTPLATE);
            ShipStage.power(FRIENDS.get(0), com.jayptucker.heroesevolved.newpower.NewPowers.SUNBORN);
            ShipStage.power(FRIENDS.get(1), com.jayptucker.heroesevolved.newpower.NewPowers.REDSHIFT);
            FRIENDS.forEach(q -> q.tickCount = 100);
            return true;
        });
        SCRIPT.add(10);
        step(p -> { ShipStage.won(p); ShipStage.put(p, 100, 3, 11.5, -90); return true; });
        SCRIPT.add(80);
        filmed("GLASS", ShipStage::mark, com.jayptucker.heroesevolved.client.reborn.ColdFilm::playing, p -> ShipStage.film() == 0, FilmRoll.LIVE ? 180 : 136);
    }
    /** A film from its first tick to {@code after} ticks past its last (its music goes on past the last picture), everyone put {@code where} it begins. */
    private static void filmed(String name, java.util.function.BiConsumer<ServerPlayer, Integer> where, java.util.function.BooleanSupplier playing, java.util.function.Predicate<ServerPlayer> over, int after) {
        step(p -> {
            Minecraft.getInstance().execute(() -> {
                var o = Minecraft.getInstance().options;
                o.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
                o.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FilmRoll.LIVE ? 1D : 0D);
                o.guiScale().set(0);
                Minecraft.getInstance().resizeDisplay();
            });
            return true;
        });
        look(true);
        step(p -> { FilmRoll.level(p.getServer()); return true; });
        step(p -> { Minecraft.getInstance().execute(FilmRoll::clock); return true; });
        SCRIPT.add(10);
        step(p -> { for (int i = 0; i < FRIENDS.size(); i++) where.accept(FRIENDS.get(i), i + 1); where.accept(p, 0); return true; });
        step(p -> { if (!playing.getAsBoolean()) return false; Minecraft.getInstance().execute(() -> { FilmRoll.roll(name); FilmRoll.mark(name.toLowerCase(java.util.Locale.ROOT)); }); return true; });
        step(over::test);
        SCRIPT.add(after);
        step(p -> { Minecraft.getInstance().execute(FilmRoll::cut); return true; });
    }
    /** All three of them in the new world, with what the door needs, and the story at the run. */
    private static void atTheDoor() { atNoonday(NoonStage::run); }
    /** All three of them outside its fence, with what it needs of them, and the story moved on by {@code to}. */
    private static void atNoonday(java.util.function.Consumer<ServerPlayer> to) {
        landed();
        step(p -> {
            FRIENDS.clear();
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 1_000_000, 4, false, false, false));
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SATURATION, 1_000_000, 0, false, false, false));
            p.getServer().setDifficulty(Difficulty.PEACEFUL, true);
            ShipStage.power(p, com.jayptucker.heroesevolved.newpower.NewPowers.REDSHIFT);
            friend(p, "Robin", p.position(), net.minecraft.world.item.Items.LEATHER_CHESTPLATE);
            friend(p, "Ash", p.position(), net.minecraft.world.item.Items.IRON_CHESTPLATE);
            ShipStage.power(FRIENDS.get(0), com.jayptucker.heroesevolved.newpower.NewPowers.AURORA);
            ShipStage.power(FRIENDS.get(1), com.jayptucker.heroesevolved.newpower.NewPowers.SUNBORN);
            FRIENDS.forEach(q -> q.tickCount = 100);
            NoonStage.start(p);
            to.accept(p);
            NoonStage.outside(p, 20.5, -40);
            return true;
        });
        SCRIPT.add(200);
        step(NoonStage::loaded);
    }
    private static void ironDoor() {
        // The door.
        step(p -> { NoonStage.door(FRIENDS.get(0), 1); NoonStage.door(FRIENDS.get(1), 2); NoonStage.door(p, 0); return true; });
        look(true);
        step(p -> NoonStage.doorPlays());
        step(p -> { NoonStage.aims(FRIENDS.get(1)); return !NoonStage.doorPlays(); });
        SCRIPT.add(20);
        SCRIPT.add(new Shot("y-after-01-scarf"));
        // The day of the flare, once the title has gone and they have had a moment.
        SCRIPT.add(110);
        SCRIPT.add(new Shot("y-after-01b-the-day"));
        step(p -> { NoonStage.after(p); return true; });
        look(false);
        see("y-after-02-the-door", 20, noon(8.8, 34.8, 57.6), noon(14, 34.6, 54));
        see("y-after-03-from-the-sky", 20, noon(46, 46, 60), noon(18, 36, 54));
        see("y-after-04-from-the-yard", 20, noon(34, 20, 90), noon(18, 37, 54));
        see("y-after-05-from-afar", 40, noon(-46, 40, -46), noon(20, 26, 40));
    }

    /** The Director, in his own yard: he comes out, what his mirrors are lit by, what he does, somebody carried out, and his end. */
    private static void yard() {
        time(4000);
        step(p -> { NoonStage.yard(p, 20.5, 6.5); NoonStage.yard(FRIENDS.get(0), 17.6, 7.4); NoonStage.yard(FRIENDS.get(1), 23.6, 7.4); return true; });
        look(true);
        step(p -> NoonStage.fights());
        SCRIPT.add(44);
        SCRIPT.add(new Shot("v-yard-01-he-comes-out"));
        look(false);
        see("v-yard-02-from-the-gate", 20, noon(20.5, 21, -3), noon(20.5, 19, 20));
        step(p -> NoonStage.fighting());
        step(p -> { NoonStage.hold(p); return true; });
        look(true);
        SCRIPT.add(30);
        SCRIPT.add(new Shot("v-yard-03-his-bar"));
        page(1, "v-yard-04-journal");
        look(false);
        see("v-yard-05-lit-by-the-tower", 16, noon(38, 27, -6), noon(17, 24, 24));
        see("v-yard-06-a-mirror", 10, noon(14, 19.4, 3), noon(8, 18.4, 12));
        see("v-yard-07-from-the-side", 10, noon(33, 20, 12), noon(18, 18.4, 13));
        step(p -> { NoonStage.cast(com.jayptucker.heroesevolved.turning.NoonMoves.Move.LINE); return true; });
        for (int i = 0; i < 5; i++) { SCRIPT.add(6); SCRIPT.add(new Shot("v-yard-08-the-line-" + i)); }
        step(p -> { NoonStage.next(p); return true; });
        SCRIPT.add(16);
        SCRIPT.add(new Shot("v-yard-09-more-mirrors"));
        SCRIPT.add(60);
        see("v-yard-10-phase-two", 10, noon(33, 24, -2), noon(18, 18.4, 14));
        look(true);
        step(p -> { NoonStage.hold(p); NoonStage.down(p); return true; });
        SCRIPT.add(20);
        SCRIPT.add(new Shot("v-yard-11-carried-out"));
        step(p -> { NoonStage.next(p); return true; });
        SCRIPT.add(60);
        step(p -> { NoonStage.next(p); return true; });
        look(false);
        see("v-yard-12-beaten", 30, noon(26, 19.4, 8), noon(20.5, 18, 14));
        step(p -> !NoonStage.fights());
        look(true);
        SCRIPT.add(20);
        SCRIPT.add(new Shot("v-yard-13-the-way-in"));
        step(p -> { NoonStage.won(p); return true; });
    }

    private static void noonday() {
        landed();
        step(p -> {
            FRIENDS.clear();
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 1_000_000, 4, false, false, false));
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SATURATION, 1_000_000, 0, false, false, false));
            ShipStage.power(p, com.jayptucker.heroesevolved.newpower.NewPowers.REDSHIFT);
            NoonStage.pose(p, "landed");
            NoonStage.start(p);
            NoonStage.outside(p, 20.5, -40);
            return true;
        });
        SCRIPT.add(100);
        step(p -> { NoonStage.pose(p, "100 on"); return true; });
        SCRIPT.add(100);
        step(p -> { NoonStage.pose(p, "200 on"); return true; });
        step(NoonStage::loaded);
        // Alone, with one of the three it takes: turned away.
        step(p -> { NoonStage.outside(p, 20.5, -18); return true; });
        SCRIPT.add(14);
        SCRIPT.add(new Shot("u-noon-01-turned-away"));
        step(p -> { PreviewQuiet.check("NOON_KEPT", NoonStage.off(p) > 20, "One of them alone is kept off: " + Math.round(NoonStage.off(p)) + " blocks away"); return true; });
        look(false);
        see("u-noon-02-from-afar", 60, noon(-46, 40, -46), noon(20, 26, 40));
        see("u-noon-03-tower", 20, noon(-16, 44, 28), noon(18, 36, 54));
        step(p -> {
            friend(p, "Robin", p.position(), net.minecraft.world.item.Items.LEATHER_CHESTPLATE);
            friend(p, "Ash", p.position(), net.minecraft.world.item.Items.IRON_CHESTPLATE);
            ShipStage.power(FRIENDS.get(0), com.jayptucker.heroesevolved.newpower.NewPowers.AURORA);
            ShipStage.power(FRIENDS.get(1), com.jayptucker.heroesevolved.newpower.NewPowers.SUNBORN);
            FRIENDS.forEach(q -> q.tickCount = 100);
            return true;
        });
        SCRIPT.add(10);
        yard();
        // In at the iron, all three.
        step(p -> {
            NoonStage.put(p, 25.5, 8, 28.6, 25.5, 9, 26.5);
            NoonStage.put(FRIENDS.get(0), 24.4, 9, 30, 25.5, 9, 26.5);
            NoonStage.put(FRIENDS.get(1), 26.6, 9, 30, 25.5, 9, 26.5);
            return true;
        });
        look(true);
        SCRIPT.add(30);
        SCRIPT.add(new Shot("u-noon-04-the-iron"));
        step(p -> { NoonStage.pass(p); return true; });
        for (int i = 0; i < 4; i++) { SCRIPT.add(12); SCRIPT.add(new Shot("u-noon-05-it-slides-" + i)); }
        step(NoonStage::opened);
        SCRIPT.add(20);
        step(p -> { NoonStage.hall(FRIENDS.get(0), 1); NoonStage.hall(FRIENDS.get(1), 2); NoonStage.hall(p, 0); return true; });
        step(p -> NoonStage.hallPlays());
        step(p -> !NoonStage.hallPlays());
        // The run.
        SCRIPT.add(10);
        SCRIPT.add(new Shot("w-run-01-dark"));
        step(p -> { NoonStage.report(p); return true; });
        look(false);
        see("w-run-02-the-shaft", 14, noon(27, 9.6, 23.4), noon(20.5, 6, 20));
        look(true);
        step(p -> { p.getServer().setDifficulty(Difficulty.NORMAL, true); NoonStage.put(p, 28.2, 17, 38.6, 28.6, 18.5, 30); return true; });
        SCRIPT.add(24);
        SCRIPT.add(new Shot("w-run-03-up"));
        step(p -> { NoonStage.put(p, 26.5, 17, 28.5, 14.5, 18.6, 29.5); return true; });
        for (int i = 0; i < 4; i++) { SCRIPT.add(10); SCRIPT.add(new Shot("w-run-04-front-hall-" + i)); }
        step(p -> { p.setDeltaMovement(-.6, .1, 0); p.hurtMarked = true; return true; });
        for (int i = 0; i < 4; i++) { SCRIPT.add(5); SCRIPT.add(new Shot("w-run-05-lamps-" + i)); }
        step(p -> { NoonStage.put(p, 19, 17, 46.4, 20.5, 24, 51); return true; });
        SCRIPT.add(30);
        SCRIPT.add(new Shot("w-run-06-tower-door"));
        look(false);
        see("w-run-06b-front-hall", 14, noon(27, 21, 27), noon(15, 18, 32));
        look(true);
        step(p -> { NoonStage.put(p, 17.5, 17, 54.4, 21, 18.4, 51.5); return true; });
        SCRIPT.add(30);
        SCRIPT.add(new Shot("w-run-07-tower-foot"));
        step(p -> { NoonStage.put(p, 17.3, 27, 52, 22.5, 28.2, 57.5); return true; });
        SCRIPT.add(24);
        SCRIPT.add(new Shot("w-run-08-watch-room"));
        look(false);
        see("w-run-09-the-stairs-outside", 20, noon(8, 36, 74), noon(20, 32, 58));
        see("w-run-10-door-from-balcony", 20, noon(8.8, 35.4, 57.5), noon(16, 34.4, 53.4));
        see("w-run-11-the-room", 20, noon(14.8, 37.4, 58.2), noon(20, 35.4, 53));
        step(p -> { p.getServer().setDifficulty(Difficulty.PEACEFUL, true); NoonStage.report(p); return true; });
        ironDoor();
        home();
    }
    /** Home, to nobody: the note on his door, and Peter, with Guynorman's notebook. ({@code -Ponly=door,home}.) */
    private static void home() {
        time(18000);
        step(p -> { FRIENDS.forEach(q -> q.discard()); FRIENDS.clear(); Vec3 at = lab(p.serverLevel(), 10, 1, -9); p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0); return true; });
        SCRIPT.add(200);
        step(NoonStage::dark);
        see("z-home-01-dark-dome", 60, w -> lab(w, 10, 5, -30), w -> lab(w, 10, 13, 12));
        see("z-home-02-the-door", 20, w -> lab(w, 10.4, 2.6, -4.4), w -> lab(w, 10.4, 2.4, 1));
        look(true);
        step(p -> { Vec3 at = lab(p.serverLevel(), 11.4, 0, -2.4); p.teleportTo(p.serverLevel(), at.x, at.y - .45, at.z, 0, 0); return true; });
        step(p -> { p.setYRot(Direction.fromYRot(0).toYRot()); Vec3 n = lab(p.serverLevel(), 11, 2, 0); p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, n); p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()); return true; });
        SCRIPT.add(30);
        SCRIPT.add(new Shot("z-home-03-the-note"));
        SCRIPT.add(40);
        step(p -> { NoonStage.done(p); return true; });
        page(1, "z-home-04-journal");
        // Peter waits up.
        step(p -> { Vec3 at = store(p.serverLevel(), 9, 0, -5); p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 0, 0); return true; });
        SCRIPT.add(100);
        step(p -> RebornStage.peter() != null);
        SCRIPT.add(60);
        look(false);
        see("z-home-05-peter-waits-up", 10, w -> store(w, 13, 2.4, -5), w -> store(w, 9, 1, 0));
        look(true);
        step(p -> { RebornStage.toPeter(p); return true; });
        SCRIPT.add(60);
        SCRIPT.add(new Shot("z-home-06-tell-me"));
        until("I said I'd take care", 50);
        SCRIPT.add(new Shot("z-home-07-i-said"));
        until("Twenty years", 50);
        SCRIPT.add(new Shot("z-home-08-no-downstairs"));
        until("I've been over his floor", 60);
        SCRIPT.add(new Shot("z-home-09-you-keep-it"));
        step(p -> { for (int i = 0; i < 20 && !ShipStage.say(p, "Goodbye"); i++); return true; });
        for (int page : new int[] {1, 3, 7}) {
            step(p -> { Minecraft.getInstance().execute(() -> {
                var book = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.jayptucker.heroesevolved.reborn.Notebook.book()));
                Minecraft.getInstance().setScreen(book);
                book.setPage(page);
            }); return true; });
            SCRIPT.add(8);
            SCRIPT.add(new Shot("z-home-10-notebook-" + page));
        }
        step(p -> { Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null)); p.setGameMode(GameType.SPECTATOR); return true; });
    }
    private static final List<ServerPlayer> FRIENDS = new ArrayList<>();
    private static void friend(ServerPlayer p, String name, Vec3 at, net.minecraft.world.item.Item worn) {
        var q = new net.neoforged.neoforge.common.util.FakePlayer(p.serverLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)), name)) {
            @Override public boolean hasDisconnected() { return false; }
        };
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        q.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(p.getServer(), connection, q, net.minecraft.server.network.CommonListenerCookie.createInitial(q.getGameProfile(), false)) {
            @Override public boolean hasChannel(net.minecraft.resources.ResourceLocation id) { return true; }
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {}
        };
        q.setGameMode(GameType.SURVIVAL);
        q.moveTo(at.x, at.y, at.z, 0, 0);
        q.setItemSlot(((net.minecraft.world.item.ArmorItem) worn).getEquipmentSlot(), new net.minecraft.world.item.ItemStack(worn));
        p.connection.send(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(q)));
        p.serverLevel().addNewPlayer(q);
        FRIENDS.add(q);
    }
    /** A point of the picture house's own drawing ({@code PictureHouse.Spot.at}). */
    private static Vec3 house(ServerLevel w, double x, double y, double z) { return PictureHouse.spot(w).at(x, y, z); }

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
    private static void fov(int high) { step(p -> { Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.fov().set(high)); return true; }); }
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
        if (FilmRoll.rolling()) FilmRoll.mark(scene);
        turn(mc.player);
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
        FilmRoll.frame();
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        // The loading fall and the fall go by on their own clock.
        if (LoadingFall.on() && loading < LOADING.length && LoadingFall.age(partial) >= LOADING[loading]) {
            take(String.format(Locale.ROOT, "a-loading-%02d.png", LOADING[loading]));
            if (++loading == LOADING.length) PreviewQuiet.report("FIRST_TOWN loading fall: " + LoadingFall.frames() + " frames");
        }
        float title = com.jayptucker.heroesevolved.client.newworld.VolumeTitle.t(partial);
        if (title >= 0 && wants("fall")) {
            if (titled < TITLED.length && title >= TITLED[titled]) {
                take(String.format(Locale.ROOT, "a-title-%03d.png", TITLED[titled]));
                PreviewQuiet.report("FIRST_TOWN title " + TITLED[titled] + ": " + sent(Minecraft.getInstance()));
                if (++titled == TITLED.length) PreviewQuiet.report("FIRST_TOWN title: " + (com.jayptucker.heroesevolved.client.newworld.VolumeTitle.town() ? "at the town" : "FAIL not at the town"));
            }
            if (FRAMES > 0 && title >= FRAMES && (int) title > framed) take(String.format(Locale.ROOT, "frames/%05d.png", framed = (int) title));
        } else if (!LoadingFall.on() && loading > 0 && falling >= 0 && falling % 20 == 0 && index <= 1) {
            take(String.format(Locale.ROOT, "a-fall-%04d.png", falling));
            falling++;
        }
        float now = com.jayptucker.heroesevolved.client.reborn.GirdersFilm.t(partial);
        if (girders < GIRDERS.length && now >= GIRDERS[girders]) take(String.format(Locale.ROOT, "j-girders-t%03d.png", GIRDERS[girders++]));
        now = com.jayptucker.heroesevolved.client.reborn.LeavingFilm.t(partial);
        if (leaving < LEAVING.length && now >= LEAVING[leaving]) take(String.format(Locale.ROOT, "k-leaving-t%03d.png", LEAVING[leaving++]));
        now = com.jayptucker.heroesevolved.client.reborn.BeamFilm.t(partial);
        if (beams < BEAM.length && now >= BEAM[beams]) take(String.format(Locale.ROOT, "m-beam-t%03d.png", BEAM[beams++]));
        now = com.jayptucker.heroesevolved.client.reborn.ColdFilm.t(partial);
        if (colds < COLD.length && now >= COLD[colds]) take(String.format(Locale.ROOT, "s-cold-t%03d.png", COLD[colds++]));
        now = com.jayptucker.heroesevolved.client.reborn.HallFilm.t(partial);
        if (halls < HALL.length && now >= HALL[halls]) take(String.format(Locale.ROOT, "v-hall-t%03d.png", HALL[halls++]));
        now = com.jayptucker.heroesevolved.client.reborn.DoorFilm.t(partial);
        if (doors < DOOR.length && now >= DOOR[doors]) { doors++; take(String.format(Locale.ROOT, "x-door-t%04d.png", (int) now)); }
        now = com.jayptucker.heroesevolved.client.reborn.ReunionFilm.t(partial);
        if (now >= 0 && now >= reunion) { take(String.format(Locale.ROOT, "%s-t%04d.png", reunions, (int) now)); reunion = (int) now + REUNION; }
        now = com.jayptucker.heroesevolved.client.reborn.SupperFilm.t(partial);
        // (A run for its sound alone, -Psound=true -Pwave=<file>: how much of it there is at each tick of the film.)
        String wave = System.getProperty("heroes.preview.wave", "");
        if (now >= 0 && !wave.isEmpty()) { if (now > supper || supper == 0) { supper = (int) now; PreviewQuiet.report("SUPPER_SOUND " + (int) now + " " + new java.io.File(wave).length()); } }
        else if (now >= 0 && now >= supper) { take(String.format(Locale.ROOT, "g-supper-film-t%04d.png", (int) now)); supper = (int) now + Math.min(REUNION, 7); }
        now = com.jayptucker.heroesevolved.client.reborn.NightFilm.t(partial);
        boolean first = com.jayptucker.heroesevolved.client.reborn.NightFilm.first();
        if (now >= 0 && first != nightIn) { nightIn = first; night = 0; }
        if (now >= 0 && !wave.isEmpty()) { if (now > night || night == 0) { night = (int) now; PreviewQuiet.report("NIGHT_SOUND " + (first ? "in " : "six ") + (int) now + " " + new java.io.File(wave).length()); } }
        else if (now >= 0 && now >= night) { take(String.format(Locale.ROOT, "n-%s-t%04d.png", first ? "in" : "six", (int) now)); night = (int) now + Math.min(REUNION, 10); }
        if (!BURST.isEmpty() && age - bursting >= (int) BURST.getFirst()[0]) take((String) BURST.removeFirst()[1]);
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
