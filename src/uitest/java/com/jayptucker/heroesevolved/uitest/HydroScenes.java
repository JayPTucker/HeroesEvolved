package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.hydro.HydroMoves.Move;
import com.jayptucker.heroesevolved.hydro.HydroPreviewLink;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;
import static com.jayptucker.heroesevolved.uitest.RemadeScenes.*;

/** Hydrokinesis's scenes for {@link NewPowersPreview} ({@code -Ppower=hydrokinesis}): each of the five moves by each way it can be pressed. */
final class HydroScenes {
    private HydroScenes() {}

    private static final boolean[] BOTH = {false, true};

    private static Scene water(String name, Lens lens, Move move, Press how, int until) {
        return new Scene(name, lens).with(20).at(0, p -> cast(p, name, move, how)).at(until, p -> HydroPreviewLink.release(p, move));
    }
    private static void cast(ServerPlayer p, String name, Move move, Press how) { if (!HydroPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }
    private static Consumer<ServerPlayer> lay(double x, double z) { return p -> HydroPreviewLink.lay(p, anchor.add(x, 0, z)); }
    private static void three(ServerPlayer p) { foe(p, -2.4, 6, false); foe(p, .6, 8, true); foe(p, 3, 6.4, false); }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> FightingStyles.dodge(p, way); }

    static List<Scene> all() {
        Move whip = Move.WHIP, call = Move.CALL, wave = Move.WAVE, arms = Move.OCTOPUS, whirl = Move.WHIRL;
        Lens field = Lens.still(-8, 4, 1, 0, 1, 6), chest = Lens.still(-1.4, 1.7, 2.6, 0, 1.05, 0), low = Lens.still(-5, 1.5, 3, 0, .8, 6);
        List<Scene> s = new ArrayList<>();
        // Round the waist, at each size of body; and lying down.
        for (int level : new int[] {1, 10, 20}) s.add(new Scene("a01-waist-" + level, chest).with(level).shoot(12));
        s.add(new Scene("a02-waist-night", chest).time(NIGHT).with(20).shoot(12));
        s.add(new Scene("a03-waist-hud", BACK).hud().with(20).shoot(10));
        s.add(new Scene("a04-first", FIRST).hud().with(20).shoot(10));
        for (boolean night : BOTH) s.add(new Scene(night ? "a06-lying-night" : "a05-lying", Lens.still(-3, 1.6, 2.4, 0, .4, 5)).time(night ? NIGHT : NOON).with(20).at(0, lay(0, 5)).shoot(3, 12, 50));
        s.add(new Scene("a07-lying-first", FIRST).hud().with(20).at(0, lay(0, 5)).shoot(20));
        // Water Whip.
        for (boolean night : BOTH) s.add(water(night ? "b02-whip-night" : "b01-whip", SIDE, whip, Press.TAP, 1).time(night ? NIGHT : NOON).set(p -> foe(p, 0, 6, false)).shoot(1, 2, 3, 4, 6, 9, 14));
        s.add(water("b03-whip-behind", field, whip, Press.TAP, 1).set(p -> { foe(p, 0, 5, false); lay(1, 9).accept(p); }).shoot(1, 3, 5, 8));
        s.add(water("b04-whip-held", SIDE, whip, Press.TAP, 14).set(p -> foe(p, 0, 7, false)).shoot(5, 8, 11, 15, 20));
        s.add(water("b05-whip-fling", WIDE, whip, Press.AIR, 1).set(p -> { foe(p, 1, 6, false); lay(0, 9).accept(p); }).at(-5, hop(.9)).shoot(1, 4, 7, 10, 14, 18));
        s.add(water("b06-whip-round", FRONT, whip, Press.SPRINT, 1).set(p -> { foe(p, 2.4, 1, false); foe(p, -2, 2, false); }).shoot(2, 4, 6, 8, 11));
        s.add(water("b07-whip-trap", low, whip, Press.SNEAK, 1).set(p -> look(p, 0, 0, 5)).shoot(3, 8, 16, 26));
        s.add(water("b08-whip-behind-them", SIDE, whip, Press.DODGE, 1).set(p -> foe(p, 0, 3, false)).at(-4, step(FightingStyles.Dodge.LEFT)).shoot(1, 3, 5, 8));
        s.add(water("b09-whip-first", FIRST, whip, Press.TAP, 1).hud().set(p -> foe(p, 0, 6, false)).shoot(1, 2, 3, 5, 8));
        // Call the Tide.
        for (boolean night : BOTH) s.add(water(night ? "c02-call-night" : "c01-call", Lens.still(-8, 3.2, 5, 0, .9, 5), call, Press.TAP, 1).time(night ? NIGHT : NOON).set(p -> { foe(p, .3, 5, false); foe(p, -.4, 7.5, false); lay(0, 11).accept(p); }).shoot(4, 9, 12, 14, 16, 18, 20, 23, 27));
        s.add(water("c03-swell", field, call, Press.TAP, 40).set(p -> { foe(p, .8, 6, false); foe(p, -.6, 7.5, false); lay(0, 11).accept(p); }).shoot(8, 14, 20, 27, 34));
        s.add(water("c04-under", WIDE, call, Press.AIR, 1).set(lay(0, 8)).at(-6, hop(1.1)).shoot(2, 6, 10, 14, 20));
        s.add(water("c05-ridden", Lens.along(-7, 3, 2, 0, 1, 2), call, Press.SPRINT, 1).set(lay(0, 9)).run(-8, 50).shoot(4, 12, 20, 30, 44));
        s.add(water("c06-between-the-legs", SIDE, call, Press.DODGE, 1).set(p -> { foe(p, 0, 2.6, false); lay(0, 7).accept(p); }).at(-4, step(FightingStyles.Dodge.LEFT)).shoot(4, 8, 11, 14, 18));
        s.add(water("c07-call-first", FIRST, call, Press.TAP, 1).hud().set(p -> { foe(p, .3, 5, false); lay(0, 11).accept(p); }).shoot(4, 9, 13, 16, 19, 23));
        // Crashing Wave.
        for (boolean night : BOTH) s.add(water(night ? "d02-wave-night" : "d01-wave", Lens.still(-9, 3.6, 7, 0, 1.2, 7), wave, Press.TAP, 1).time(night ? NIGHT : NOON).set(p -> { foe(p, .6, 7, false); foe(p, -1, 9, false); }).shoot(3, 6, 9, 12, 16, 22, 28));
        s.add(water("d03-wave-held", FAR, wave, Press.TAP, 30).set(HydroScenes::three).shoot(8, 18, 29, 34, 38, 44, 52));
        s.add(water("d04-wave-air", WIDE, wave, Press.AIR, 1).set(p -> { foe(p, 2, 1, false); foe(p, -2, 1, false); }).at(-5, hop(.9)).shoot(2, 5, 8, 12, 18));
        s.add(water("d05-wave-ridden", Lens.along(-9, 3.4, 3, 0, 1.4, 3), wave, Press.SPRINT, 1).set(p -> foe(p, 0, 12, false)).run(-8, 24).shoot(3, 8, 14, 20, 26));
        for (boolean night : BOTH) s.add(water(night ? "d07-wall-night" : "d06-wall", field, wave, Press.SNEAK, 1).time(night ? NIGHT : NOON).set(lay(0, 4)).shoot(3, 8, 30, 60));
        s.add(water("d08-through", SIDE, wave, Press.DODGE, 1).set(p -> foe(p, 0, 3, false)).at(-4, step(FightingStyles.Dodge.BACK)).shoot(2, 5, 8, 12, 18));
        s.add(water("d09-wave-first", FIRST, wave, Press.TAP, 1).hud().set(HydroScenes::three).shoot(2, 5, 9, 14));
        s.add(water("d10-wave-held-first", FIRST, wave, Press.TAP, 26).hud().set(HydroScenes::three).shoot(10, 24, 29, 34));
        // Octopus Form.
        for (boolean night : BOTH) s.add(water(night ? "e02-arms-night" : "e01-arms", field, arms, Press.TAP, 1).time(night ? NIGHT : NOON).set(p -> { three(p); lay(0, 5).accept(p); }).shoot(4, 8, 12, 20, 36, 60));
        for (boolean night : BOTH) s.add(water(night ? "e04-worn-night" : "e03-worn", FRONT, arms, Press.TAP, 90).time(night ? NIGHT : NOON).set(p -> { foe(p, 2.4, 2, false); foe(p, -2.4, 1, false); }).shoot(8, 16, 26, 40, 70));
        s.add(water("e05-worn-first", FIRST, arms, Press.TAP, 60).hud().set(p -> foe(p, .6, 3, false)).shoot(10, 26, 44));
        s.add(water("e06-caught", WIDE, arms, Press.AIR, 1).at(-9, hop(1.4)).shoot(3, 7, 12, 18, 26));
        s.add(water("e07-legs", Lens.along(-6, 2.4, 2.4, 0, 1, 1), arms, Press.SPRINT, 1).run(-8, 40).shoot(5, 9, 12, 15, 18, 28));
        s.add(water("e08-all-of-them", FRONT, arms, Press.DODGE, 1).set(p -> foe(p, .4, 3, false)).at(-4, step(FightingStyles.Dodge.RIGHT)).shoot(2, 4, 7, 12, 20));
        s.add(water("e09-fetch", SIDE, arms, Press.SNEAK, 1).set(p -> { wolf(p, 0, 8); look(p, 0, .5, 8); }).shoot(3, 7, 12, 18, 26));
        // Maelstrom.
        for (boolean night : BOTH) s.add(water(night ? "f02-whirl-night" : "f01-whirl", Lens.still(-12, 6, 2, 0, .6, 7), whirl, Press.TAP, 1).time(night ? NIGHT : NOON).set(p -> { three(p); lay(0, 7).accept(p); }).shoot(6, 14, 26, 44, 60, 66, 74, 90));
        s.add(water("f03-spout", FAR, whirl, Press.TAP, 90).set(p -> { three(p); lay(0, 7).accept(p); }).shoot(12, 24, 36, 50, 70, 88));
        s.add(water("f04-top-of-it", FAR, whirl, Press.AIR, 1).set(HydroScenes::three).at(-5, hop(1)).shoot(8, 18, 30, 46));
        s.add(water("f05-pool", Lens.still(-7, 3.4, 1, 0, .3, 4), whirl, Press.SNEAK, 1).set(lay(0, 4)).shoot(5, 16, 50));
        s.add(water("f06-under", SIDE, whirl, Press.DODGE, 1).set(p -> foe(p, 0, 3, false)).at(-4, step(FightingStyles.Dodge.LEFT)).shoot(5, 12, 30, 54, 64, 72));
        s.add(water("f07-whirl-first", FIRST, whirl, Press.TAP, 1).hud().set(p -> { three(p); lay(0, 7).accept(p); }).shoot(10, 30, 62));
        // High Tide, and low.
        for (boolean night : BOTH) s.add(new Scene(night ? "g02-tide-night" : "g01-tide", Lens.still(-13, 7, -5, 0, .5, 3)).time(night ? NIGHT : NOON).with(20).set(p -> { charge(p); three(p); }).at(0, p -> both(p, whip.key, call.key)).shoot(6, 14, 24, 40));
        s.add(new Scene("g03-tide-first", FIRST).hud().with(20).set(p -> { charge(p); three(p); }).at(0, p -> both(p, whip.key, call.key)).at(34, p -> cast(p, "g03", whip, Press.TAP)).at(35, p -> HydroPreviewLink.release(p, whip)).shoot(14, 26, 38));
        s.add(new Scene("g04-low-tide", FRONT).with(20).at(0, HydroPreviewLink::ebb).shoot(4, 14, 30));
        // What the tree adds.
        s.add(node("h01-geyser", field, 20, "hydro_0_1").set(p -> { foe(p, .5, 7, false); look(p, .5, 1.2, 7); }).shoot(6, 12, 16, 19, 23, 30));
        s.add(node("h02-spout", FAR, 20, "hydro_water_spout").shoot(6, 14, 30, 50));
        s.add(node("h03-places", field, 20, "hydro_change_places").set(p -> { foe(p, 0, 3, false); lay(0, 8).accept(p); }).shoot(2, 6, 14, 30));
        s.add(node("h04-heal", FRONT, 20, "hydro_2_1").set(p -> p.setHealth(8)).shoot(4, 8, 14, 22));
        s.add(node("h05-rain", FAR, 20, "hydro_rain_call").set(HydroScenes::three).shoot(10, 30, 60));
        s.add(node("h06-leviathan", FAR, 20, "hydrokinesis_leviathan").set(p -> { three(p); lay(0, 9).accept(p); }).shoot(6, 12, 18, 25, 32, 43, 60, 72, 84));
        s.add(new Scene("h07-spirit", FRONT).with(20, "hydro_spirit_water").set(p -> foe(p, 0, 3, false)).at(0, p -> { p.invulnerableTime = 0; p.hurt(p.damageSources().generic(), 500); }).shoot(3, 8, 14, 20, 26, 34));
        s.add(water("h08-fork", SIDE, whip, Press.TAP, 1).with(20, "hydro_fork").set(HydroScenes::three).shoot(3, 5, 8));
        s.add(water("h09-knot", SIDE, whip, Press.TAP, 1).with(20, "hydro_knot").set(p -> foe(p, 0, 6, false)).shoot(5, 14, 30));
        s.add(water("h10-ink", field, arms, Press.TAP, 1).with(20, "hydro_ink").set(p -> { three(p); lay(0, 6).accept(p); }).shoot(10, 30, 60));
        s.add(water("h11-plughole", field, whirl, Press.TAP, 1).with(20, "hydro_plughole").set(p -> { three(p); lay(0, 6).accept(p); look(p, -5, 0, 3); }).shoot(40, 99, 102, 105, 112, 120));
        s.add(new Scene("h12-two", FRONT).with(20, "hydro_endless_tide").at(0, p -> { HydroPreviewLink.lay(p, 0, anchor.add(-2.5, 0, 3)); }).shoot(12, 40));
        for (String name : new String[] {"tsunami", "tidal_dome", "healing_spring"}) s.add(new Scene("i-" + name, name.equals("tsunami") ? WIDE : FAR).with(20).set(p -> { foe(p, 0, 3, true); foe(p, 3, 6, false); foe(p, -3, 6, false); })
                .at(0, p -> ultimate(p, name)).shoot(6, 16, 28, 46, 60, 78, 96, 120));
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT));
        Scene first = new Scene("j03-style-first", FIRST).hud().with(20).set(p -> foe(p, 0, 2.6, false));
        for (int i = 0; i < 3; i++) first.at(i * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        s.add(new Scene("j04-flow-step", SIDE).with(20).set(p -> foe(p, 0, 3, false)).at(0, step(FightingStyles.Dodge.RIGHT)).shoot(1, 3, 5, 9));
        s.add(new Scene("j05-vault", SIDE).with(20).set(p -> foe(p, 0, 3, false)).at(0, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10));
        s.add(new Scene("j06-tow", Lens.along(-6, 2.4, 1, 0, .9, 1)).with(20).at(0, step(FightingStyles.Dodge.FORWARD)).shoot(2, 5, 9, 13));
        s.add(new Scene("j07-frozen", field).with(20).at(0, lay(0, 5)).at(8, p -> cast(p, "j07", wave, Press.SNEAK)).at(9, p -> HydroPreviewLink.release(p, wave)).at(18, HydroPreviewLink::freeze).shoot(16, 22, 40));
        for (boolean night : BOTH) s.add(new Scene(night ? "k02-awakens-night" : "k01-awakens", Lens.still(-3.4, 1.9, 5.2, 0, 1.5, 0)).time(night ? NIGHT : NOON).set(p -> { foe(p, 1.5, 5, false); foe(p, -3, 3.5, false); })
                .at(0, NewPowersPreview::awakens).shoot(4, 16, 27, 34, 41, 52, 68));
        return s;
    }
}
