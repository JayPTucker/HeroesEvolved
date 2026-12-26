package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.phasing.GeoMoves.Move;
import com.jayptucker.heroesevolved.phasing.GeoPreviewLink;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;
import static com.jayptucker.heroesevolved.uitest.RemadeScenes.*;

/** Geokinesis's scenes for {@link NewPowersPreview} ({@code -Ppower=phasing}): each of the five moves by each way it can be pressed. */
final class GeoScenes {
    private GeoScenes() {}

    private static final boolean[] BOTH = {false, true};

    private static Scene stone(String name, Lens lens, Move move, Press how, int until) {
        return new Scene(name, lens).with(20).at(0, p -> cast(p, name, move, how)).at(until, p -> GeoPreviewLink.release(p, move));
    }
    private static void cast(ServerPlayer p, String name, Move move, Press how) { if (!GeoPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }
    private static Consumer<ServerPlayer> hole(int depth, int... xz) { return p -> GeoPreviewLink.hole(p, anchor, depth, xz); }
    private static void three(ServerPlayer p) { foe(p, -2.4, 6, false); foe(p, .6, 8, true); foe(p, 3, 6.4, false); }
    /** Every hole they're allowed, in front and to the sides. */
    private static void every(ServerPlayer p) {
        int[][] at = {{-4, 3}, {4, 3}, {-5, 7}, {5, 7}, {-2, 10}, {2, 10}, {0, 13}};
        for (int[] c : at) GeoPreviewLink.hole(p, anchor, 2, c[0], c[1], c[0] + 1, c[1]);
    }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> FightingStyles.dodge(p, way); }
    private static int when(boolean night) { return night ? NIGHT : NOON; }

    static List<Scene> all() {
        Move stamp = Move.STAMP, rock = Move.ROCK, shackle = Move.SHACKLE, pillar = Move.PILLAR, mountain = Move.MOUNTAIN;
        Lens field = Lens.still(-7, 5.5, 0, 0, .4, 5.5), chest = Lens.still(-1.7, 1.8, 2.6, 0, 1.05, 0), down = Lens.still(-3.4, 4.6, 1.4, 0, -.4, 5), run = Lens.along(-7, 3, 3, 0, 1, 3);
        List<Scene> s = new ArrayList<>();
        // The plates, at each size, with holes and without; and the boots.
        for (int level : new int[] {1, 10, 20}) s.add(new Scene("a01-plates-" + level, chest).with(level).shoot(12));
        for (boolean night : BOTH) s.add(new Scene(night ? "a03-lit-night" : "a02-lit", chest).time(when(night)).with(20).at(0, GeoScenes::every).shoot(24));
        s.add(new Scene("a04-planted", Lens.still(-1.5, .9, 1.9, 0, .4, 0)).with(20).at(0, GeoPreviewLink::planted).shoot(4, 14));
        s.add(new Scene("a05-hud", BACK).hud().with(20).at(0, GeoScenes::every).at(6, GeoPreviewLink::planted).shoot(28));
        s.add(new Scene("a06-first", FIRST).hud().with(20).at(0, GeoScenes::every).shoot(28));
        for (boolean night : BOTH) s.add(new Scene(night ? "a08-holes-night" : "a07-holes", down).time(when(night)).with(20).at(0, hole(2, 0, 4, 1, 4, 0, 5, 1, 5)).at(1, hole(3, -2, 6)).shoot(3, 8, 30));
        // Rock Strike.
        for (boolean night : BOTH) s.add(stone(night ? "b02-rock-night" : "b01-rock", SIDE, rock, Press.TAP, 1).time(when(night)).set(p -> foe(p, 0, 7, false)).shoot(1, 3, 5, 7, 9, 12, 18));
        s.add(stone("b03-rock-held", SIDE, rock, Press.TAP, 26).set(p -> foe(p, 0, 7, false)).shoot(6, 14, 24, 28, 31, 36));
        s.add(stone("b04-rock-thrown", SIDE, rock, Press.TAP, 1).set(p -> foe(p, 0, 7, false)).at(8, GeoPreviewLink::next).at(16, GeoPreviewLink::next).shoot(6, 10, 14, 18, 24));
        s.add(stone("b05-rock-air", WIDE, rock, Press.AIR, 1).set(p -> foe(p, 1, 6, false)).at(-5, hop(.9)).at(-1, p -> look(p, 1, .4, 6)).shoot(2, 5, 8, 11, 15, 20));
        s.add(stone("b06-rock-run", run, rock, Press.SPRINT, 1).set(p -> foe(p, 0, 11, false)).run(-8, 14).shoot(2, 5, 8, 12, 18));
        s.add(stone("b07-rock-under", SIDE, rock, Press.SNEAK, 1).set(p -> foe(p, 0, 6, false)).shoot(3, 6, 9, 14, 20));
        s.add(stone("b08-rock-dodged", SIDE, rock, Press.DODGE, 1).set(p -> foe(p, 0, 3, false)).at(-4, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10));
        s.add(stone("b09-rock-first", FIRST, rock, Press.TAP, 1).hud().set(p -> foe(p, 0, 7, false)).shoot(1, 3, 6, 9, 14));
        // Earth Stamp.
        for (boolean night : BOTH) s.add(stone(night ? "c02-stamp-night" : "c01-stamp", field, stamp, Press.TAP, 1).time(when(night)).set(GeoScenes::three).at(-8, hole(2, -2, 5, -3, 5, -3, 6, -2, 6)).at(-7, hole(2, 0, 8)).shoot(1, 4, 7, 10, 14, 20));
        s.add(stone("c03-stamp-held", field, stamp, Press.TAP, 26).set(GeoScenes::three).at(-8, hole(2, -2, 5, -3, 5, -3, 6, -2, 6)).at(-7, hole(2, 0, 8)).at(-6, hole(2, 3, 6)).shoot(8, 24, 28, 32, 38, 46));
        s.add(stone("c04-stamp-air", WIDE, stamp, Press.AIR, 1).set(p -> { foe(p, 2, 1, false); foe(p, -2, 1, false); }).at(-6, hop(1.1)).shoot(2, 5, 8, 11, 15, 22));
        s.add(stone("c05-stamp-run", run, stamp, Press.SPRINT, 1).set(p -> foe(p, 0, 11, false)).run(-8, 20).shoot(3, 6, 10, 15, 22));
        s.add(stone("c06-put-back", down, stamp, Press.SNEAK, 1).at(-8, hole(2, 0, 4, 1, 4, 0, 5, 1, 5)).shoot(2, 5, 8, 12, 18));
        s.add(stone("c07-stamp-dodged", SIDE, stamp, Press.DODGE, 1).set(p -> foe(p, 0, 3, false)).at(-4, step(FightingStyles.Dodge.LEFT)).shoot(2, 5, 8, 14));
        s.add(stone("c08-stamp-first", FIRST, stamp, Press.TAP, 1).hud().set(p -> { three(p); look(p, 0, 0, 6); }).at(-8, hole(2, -2, 5, -3, 5)).shoot(2, 6, 10, 16));
        // Shackles.
        for (boolean night : BOTH) s.add(stone(night ? "d02-shackle-night" : "d01-shackle", SIDE, shackle, Press.TAP, 1).time(when(night)).set(p -> foe(p, 0, 6, false)).shoot(2, 5, 8, 12, 30));
        s.add(stone("d03-shackle-held", SIDE, shackle, Press.TAP, 40).set(p -> foe(p, 0, 6, false)).shoot(10, 20, 34, 42, 50));
        s.add(stone("d04-shackle-air", WIDE, shackle, Press.AIR, 1).set(p -> foe(p, 1, 5, false)).at(-5, hop(.9)).shoot(2, 5, 9, 14, 20));
        s.add(stone("d05-surf", run, shackle, Press.SPRINT, 1).run(-8, 40).shoot(4, 12, 20, 30, 40));
        s.add(stone("d06-shackle-sneak", SIDE, shackle, Press.SNEAK, 1).set(p -> foe(p, 0, 5, false)).shoot(3, 8, 14, 24));
        s.add(stone("d07-shackle-dodged", SIDE, shackle, Press.DODGE, 1).set(p -> foe(p, 0, 3, false)).at(-4, step(FightingStyles.Dodge.RIGHT)).shoot(2, 5, 9, 16));
        s.add(stone("d08-shackle-first", FIRST, shackle, Press.TAP, 1).hud().set(p -> foe(p, 0, 6, false)).shoot(2, 5, 9, 14));
        // Pillar.
        for (boolean night : BOTH) s.add(stone(night ? "e02-pillar-night" : "e01-pillar", WIDE, pillar, Press.TAP, 1).time(when(night)).set(p -> { foe(p, 0, 7, false); look(p, 0, 1, 7); }).shoot(2, 5, 8, 12, 20));
        s.add(stone("e03-pillar-held", WIDE, pillar, Press.TAP, 30).set(p -> { foe(p, 0, 7, false); look(p, 0, 1, 7); }).shoot(8, 16, 24, 32, 40));
        s.add(stone("e04-pillar-air", WIDE, pillar, Press.AIR, 1).at(-6, hop(1)).shoot(2, 5, 8, 12, 18));
        s.add(stone("e05-steps", run, pillar, Press.SPRINT, 1).run(-8, 34).shoot(4, 10, 16, 24, 34));
        s.add(stone("e06-wall", field, pillar, Press.SNEAK, 1).shoot(3, 6, 10, 20));
        s.add(stone("e07-domino", WIDE, pillar, Press.TAP, 1).with(20, "phasing_domino").set(p -> { foe(p, 0, 7, false); look(p, 0, 0, 3); }).at(24, GeoPreviewLink::kick).shoot(22, 26, 29, 33, 40));
        s.add(stone("e08-pillar-dodged", SIDE, pillar, Press.DODGE, 1).set(p -> foe(p, 0, 3, false)).at(-4, step(FightingStyles.Dodge.BACK)).shoot(2, 5, 8, 14));
        s.add(stone("e09-pillar-first", FIRST, pillar, Press.TAP, 1).hud().set(p -> { foe(p, 0, 7, false); look(p, 0, 1, 7); }).shoot(2, 6, 10, 16));
        // Move Mountains.
        for (boolean night : BOTH) s.add(stone(night ? "f02-mountain-night" : "f01-mountain", FAR, mountain, Press.TAP, 1).time(when(night)).set(GeoScenes::three).shoot(4, 10, 16, 22, 28, 36, 46));
        s.add(stone("f03-mountain-held", FAR, mountain, Press.TAP, 60).set(GeoScenes::three).shoot(14, 30, 50, 62, 70, 80));
        s.add(stone("f04-mountain-air", FAR, mountain, Press.AIR, 1).set(GeoScenes::three).at(-6, hop(1.1)).shoot(3, 8, 14, 20, 28, 40));
        s.add(stone("f05-mountain-run", FAR, mountain, Press.SPRINT, 1).set(p -> foe(p, 0, 12, false)).run(-8, 20).shoot(3, 8, 14, 22, 32));
        s.add(stone("f06-mountain-sneak", FAR, mountain, Press.SNEAK, 1).shoot(4, 10, 18, 30));
        s.add(stone("f07-mountain-dodged", WIDE, mountain, Press.DODGE, 1).set(p -> foe(p, 0, 3, false)).at(-4, step(FightingStyles.Dodge.BACK)).shoot(3, 8, 14, 22));
        s.add(stone("f08-mountain-first", FIRST, mountain, Press.TAP, 1).hud().set(GeoScenes::three).shoot(4, 12, 20, 28, 40));
        // Broken Ground, and the feet in after.
        Lens over = Lens.still(-12, 8, -4, 0, .2, 2);
        for (boolean night : BOTH) s.add(new Scene(night ? "g02-broken-night" : "g01-broken", over).time(when(night)).with(20).set(GeoScenes::three).at(0, GeoPreviewLink::broken)
                .at(16, p -> { look(p, .6, 0, 8); GeoPreviewLink.slab(p, rock); }).at(28, p -> { look(p, -2.4, 0, 6); GeoPreviewLink.slab(p, stamp); }).at(60, GeoPreviewLink::level).shoot(4, 12, 20, 34, 50, 62, 70));
        s.add(new Scene("g03-broken-first", FIRST).hud().with(20).set(GeoScenes::three).at(0, GeoPreviewLink::broken).at(16, p -> { look(p, .6, 0, 8); GeoPreviewLink.slab(p, rock); }).shoot(4, 14, 20, 30));
        // What the tree adds.
        s.add(node("h01-gauntlet", SIDE, 20, "phasing_0_1").set(p -> foe(p, 0, 3, false)).shoot(3, 7, 11, 16));
        s.add(node("h02-avalanche", FAR, 20, "phasing_phase_carry").set(GeoScenes::three).shoot(5, 12, 20, 30, 44));
        s.add(node("h03-swallow", SIDE, 20, "phasing_swallow").set(p -> foe(p, 0, 4, false)).at(-6, hole(2, 0, 4)).shoot(3, 8, 14, 24));
        s.add(node("h04-skin", FRONT, 20, "phasing_1_1").at(-6, GeoScenes::every).shoot(3, 8, 14, 30));
        s.add(node("h05-armor", Lens.still(-6, 4, 7, 0, 1.6, 0), 20, "phasing_mountain_armor").set(p -> { foe(p, 3, 2, false); foe(p, -3, 2, false); }).shoot(5, 14, 24, 40, 60));
        s.add(node("h06-foxhole", SIDE, 20, "phasing_foxhole").set(p -> { wolf(p, 0, 4); look(p, 0, .4, 4); }).shoot(3, 8, 16, 30));
        s.add(node("h07-fault", FAR, 20, "phasing_fault_line").set(GeoScenes::three).shoot(4, 9, 14, 20, 30));
        s.add(node("h08-epicenter", FAR, 20, "phasing_epicenter").set(GeoScenes::three).shoot(5, 14, 24, 34, 46, 60));
        s.add(node("h09-fang", FAR, 20, "phasing_burrowing_fang").set(p -> foe(p, 0, 9, false)).at(-6, hole(2, 2, 5)).shoot(4, 10, 16, 24));
        s.add(node("h10-quake", FAR, 20, "phasing_earthquake").set(GeoScenes::three).shoot(6, 20, 40, 60, 80));
        s.add(new Scene("h11-metal", down).with(20, "phasing_ghost_network").set(p -> { for (int x = -2; x <= 2; x++) for (int z = 3; z <= 7; z++) block(p, x, -1, z, net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState()); }).at(0, hole(2, 0, 4, 1, 4, 0, 5, 1, 5)).shoot(10));
        for (String name : new String[] {"phase_eruption", "dense_bulwark", "phase_field"}) s.add(new Scene("i-" + name, FAR).with(20).set(p -> { foe(p, 0, 5, true); foe(p, 3, 6, false); foe(p, -3, 6, false); })
                .at(0, p -> ultimate(p, name)).shoot(6, 16, 28, 46, 60, 78, 96, 120));
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT));
        Scene first = new Scene("j03-style-first", FIRST).hud().with(20).set(p -> foe(p, 0, 2.6, false));
        for (int i = 0; i < 3; i++) first.at(i * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        for (boolean night : BOTH) s.add(new Scene(night ? "k02-awakens-night" : "k01-awakens", Lens.still(-3.4, 1.9, 5.2, 0, 1.5, 0)).time(when(night)).set(p -> { foe(p, 1.5, 5, false); foe(p, -1.5, 5, false); })
                .at(0, NewPowersPreview::awakens).shoot(4, 16, 27, 34, 41, 52, 68));
        return s;
    }
}
