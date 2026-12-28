package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.radiation.RadiationMoves.Move;
import com.jayptucker.heroesevolved.radiation.RadiationPreviewLink;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;
import static com.jayptucker.heroesevolved.uitest.RemadeScenes.*;

/** Induced Radioactivity's scenes for {@link NewPowersPreview} ({@code -Ppower=radiation}): each of the five moves by each way it can be pressed. */
final class RadiationScenes {
    private RadiationScenes() {}

    private static final boolean[] BOTH = {false, true};

    private static Scene out(String name, Lens lens, Move move, Press how, int until) {
        return new Scene(name, lens).with(20).at(0, p -> { if (!RadiationPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }).at(until, p -> RadiationPreviewLink.release(p, move));
    }
    private static LivingEntity actor(int i) { return (LivingEntity) ACTORS.get(i); }
    private static Consumer<ServerPlayer> core(double amount) { return p -> RadiationPreviewLink.core(p, amount); }
    private static void cross(ServerPlayer p) { for (var e : ACTORS) if (e instanceof Mob m) m.setTarget(p); }
    private static void three(ServerPlayer p) { foe(p, 0, 5, false); foe(p, 1.9, 6, false); foe(p, -1.8, 6.4, false); cross(p); }
    private static void one(ServerPlayer p) { foe(p, 0, 2.6, false); cross(p); }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> { FightingStyles.dodge(p, way); Press.dodge(p, actor(0)); }; }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static int when(boolean night) { return night ? NIGHT : NOON; }
    private static void wall(ServerPlayer p, int z, int high) { for (int x = -3; x <= 3; x++) for (int y = 0; y < high; y++) block(p, x, y, z, Blocks.STONE_BRICKS.defaultBlockState()); }

    static List<Scene> all() {
        Move heat = Move.HEAT, leap = Move.LEAP, pulse = Move.PULSE, beam = Move.BEAM, mass = Move.MASS;
        Lens tall = Lens.still(-15, 6, 4, 0, 4, 2), field = Lens.still(-9, 4.5, 0, 0, 1.2, 4), near = Lens.still(-4.4, 2, 2.6, 0, 1.1, .8);
        List<Scene> s = new ArrayList<>();
        // What's in them, and how much of them it shows on at each size.
        for (boolean night : BOTH) for (int level : new int[] {1, 10, 20}) s.add(new Scene("a01-core-" + level + (night ? "-night" : ""), CLOSE).time(when(night)).with(level).at(0, core(75)).shoot(10));
        for (int amount : new int[] {10, 50, 95}) s.add(new Scene("a02-core-of-" + amount, CLOSE).time(NIGHT).with(20).at(0, core(amount)).shoot(10));
        s.add(new Scene("a03-hud", BACK).hud().with(20).at(0, core(70)).shoot(12));
        s.add(new Scene("a04-first", FIRST).hud().with(20).at(0, core(70)).shoot(12));
        // A dose, going round.
        for (boolean night : BOTH) s.add(new Scene(night ? "a06-dose-night" : "a05-dose", Lens.still(-5, 2.4, 2, 0, 1, 5)).time(when(night)).with(20).set(p -> { foe(p, -1.6, 5, false); foe(p, 0, 5, false); foe(p, 1.6, 5, false); }).at(0, p -> RadiationPreviewLink.sick(p, actor(0), 5)).shoot(4, 14, 22, 26, 44, 66, 90));
        s.add(new Scene("a07-geiger-first", FIRST).hud().with(20, "radiation_geiger").set(p -> { foe(p, -2, 9, false); foe(p, 2, 10, false); wall(p, 6, 4); }).at(0, p -> { RadiationPreviewLink.sick(p, actor(0), 5); RadiationPreviewLink.sick(p, actor(1), 2); }).shoot(8, 24));
        // Radiant Heat.
        for (boolean night : BOTH) s.add(out(night ? "b02-heat-night" : "b01-heat", SIDE, heat, Press.TAP, 1).time(when(night)).set(RadiationScenes::three).shoot(1, 2, 3, 5, 8, 12));
        s.add(out("b03-heat-held", SIDE, heat, Press.TAP, 44).set(RadiationScenes::three).shoot(8, 18, 30, 42, 50));
        s.add(out("b04-down", WIDE, heat, Press.AIR, 1).set(RadiationScenes::one).at(-5, hop(.9)).shoot(1, 3, 5, 9, 14));
        s.add(out("b05-front", Lens.along(-6, 2.2, 3, 0, 1, 2), heat, Press.SPRINT, 24).set(p -> { foe(p, .8, 6, false); foe(p, -.8, 9, false); }).run(-8, 26).shoot(2, 6, 10, 16, 24));
        s.add(out("b06-finger", near, heat, Press.SNEAK, 60).set(p -> { block(p, 0, 1, 3, Blocks.BLUE_ICE.defaultBlockState()); look(p, .5, 1.5, 3); }).shoot(4, 14, 26, 40));
        s.add(out("b07-print", near, heat, Press.DODGE, 1).set(RadiationScenes::one).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10));
        s.add(out("b08-heat-first", FIRST, heat, Press.TAP, 30).hud().set(RadiationScenes::three).shoot(2, 4, 8, 18, 28, 34));
        // Fission Leap.
        for (boolean night : BOTH) s.add(out(night ? "c02-leap-night" : "c01-leap", WIDE, leap, Press.TAP, 1).time(when(night)).set(p -> { foe(p, 1.4, 1, false); foe(p, -2, 2, false); }).shoot(1, 3, 4, 6, 10, 16, 24, 34));
        s.add(out("c03-leap-held", tall, leap, Press.TAP, 24).set(RadiationScenes::one).shoot(10, 22, 25, 27, 31, 38));
        for (boolean night : BOTH) s.add(out(night ? "c05-slam-night" : "c04-slam", WIDE, leap, Press.AIR, 1).time(when(night)).set(RadiationScenes::three).at(-9, hop(1.3)).shoot(1, 4, 6, 8, 9, 10, 12, 16, 24, 50));
        s.add(out("c06-long", Lens.along(-7, 3, 2, 0, 1.4, 0), leap, Press.SPRINT, 1).run(-8, 1).shoot(1, 3, 6, 10, 18));
        s.add(out("c07-let-down", near, leap, Press.SNEAK, 40).shoot(4, 14, 26, 40));
        s.add(out("c08-back", SIDE, leap, Press.DODGE, 1).set(RadiationScenes::one).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10, 16));
        s.add(out("c09-leap-first", FIRST, leap, Press.TAP, 1).hud().set(RadiationScenes::one).shoot(1, 4, 8, 14));
        // Clean Pulse.
        for (boolean night : BOTH) s.add(out(night ? "d02-pulse-night" : "d01-pulse", field, pulse, Press.TAP, 1).time(when(night)).set(p -> { foe(p, -2, 3, false); foe(p, 2, 4, false); foe(p, 0, 6, false); }).shoot(1, 3, 5, 7, 9, 12, 18));
        s.add(out("d03-kept", field, pulse, Press.TAP, 34).set(RadiationScenes::three).shoot(8, 20, 32, 35, 38, 44));
        s.add(out("d04-bell", WIDE, pulse, Press.AIR, 1).set(RadiationScenes::three).at(-6, hop(1.1)).shoot(1, 4, 7, 11, 16));
        s.add(out("d05-ahead", Lens.along(-7, 3, 2, 0, 1, 4), pulse, Press.SPRINT, 1).set(RadiationScenes::three).run(-8, 8).shoot(1, 3, 6, 10));
        s.add(out("d06-disarm", near, pulse, Press.DODGE, 1).set(RadiationScenes::one).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 3, 6, 10));
        s.add(out("d07-pulse-first", FIRST, pulse, Press.TAP, 1).hud().set(RadiationScenes::three).shoot(2, 5, 8, 12));
        // Meltdown Beam.
        for (boolean night : BOTH) s.add(out(night ? "e02-beam-night" : "e01-beam", field, beam, Press.TAP, 50).time(when(night)).set(p -> { RadiationPreviewLink.core(p, 95); foe(p, 0, 7, false); foe(p, .3, 11, false); }).shoot(3, 8, 11, 16, 30, 48, 54));
        s.add(out("e03-rise", tall, beam, Press.AIR, 40).set(RadiationScenes::one).at(-5, hop(.8)).shoot(3, 10, 20, 34));
        s.add(out("e04-sweep", Lens.still(-10, 7, -3, 0, 1, 5), beam, Press.SPRINT, 1).set(p -> { foe(p, -4, 6, false); foe(p, 0, 7, false); foe(p, 4, 6, false); }).shoot(2, 4, 6, 8, 10, 13, 18));
        s.add(out("e05-wire", field, beam, Press.SNEAK, 50).set(p -> foe(p, 0, 12, false)).shoot(4, 12, 24, 46));
        s.add(out("e06-through", near, beam, Press.DODGE, 1).set(p -> { one(p); foe(p, 0, 6, false); }).at(-3, step(FightingStyles.Dodge.RIGHT)).shoot(1, 3, 6, 10));
        s.add(out("e07-beam-first", FIRST, beam, Press.TAP, 50).hud().set(p -> { RadiationPreviewLink.core(p, 95); foe(p, 0, 9, false); }).shoot(4, 12, 30, 48));
        // Critical Mass.
        for (boolean night : BOTH) s.add(out(night ? "f02-piece-night" : "f01-piece", Lens.still(-9, 4, 2, 0, 1.4, 5), mass, Press.TAP, 1).time(when(night)).set(p -> { foe(p, 0, 9, false); foe(p, 2, 9.6, false); }).shoot(4, 8, 10, 12, 15, 18, 20, 22, 24, 27, 32));
        s.add(out("f03-dropped", tall, mass, Press.AIR, 1).set(RadiationScenes::three).at(-7, hop(1.1)).shoot(1, 4, 7, 9, 12, 18));
        s.add(out("f04-left", Lens.along(-7, 3, -2, 0, 1, -2), mass, Press.SPRINT, 1).run(-8, 26).shoot(1, 4, 12, 24, 30, 34, 38));
        s.add(out("f05-swallow", SIDE, mass, Press.SNEAK, 60).set(p -> { var t = net.minecraft.world.entity.EntityType.TNT.create(p.serverLevel()); t.setFuse(60); t.setPos(p.getX() + 1, p.getY(), p.getZ() + 4); p.serverLevel().addFreshEntity(t); }).shoot(6, 16, 21, 23, 28, 40));
        s.add(out("f06-hold-this", near, mass, Press.DODGE, 1).set(RadiationScenes::one).at(-3, step(FightingStyles.Dodge.BACK)).shoot(2, 8, 24, 38, 41, 44, 50));
        s.add(out("f07-piece-first", FIRST, mass, Press.TAP, 1).hud().set(p -> foe(p, 0, 9, false)).shoot(4, 8, 11, 15, 20, 24));
        for (boolean night : BOTH) s.add(out(night ? "f09-going-night" : "f08-going", WIDE, mass, Press.TAP, 40).time(when(night)).hud().shoot(12, 40, 90));
        // Red Line, and what comes after.
        for (boolean night : BOTH) s.add(new Scene(night ? "g02-red-line-night" : "g01-red-line", FRONT).time(when(night)).with(20).set(core(95)).at(0, RadiationPreviewLink::surge).at(50, RadiationPreviewLink::surgeEnds).shoot(2, 5, 10, 30, 60, 145, 152, 156, 170));
        s.add(new Scene("g03-red-line-first", FIRST).hud().with(20).set(core(95)).at(0, RadiationPreviewLink::surge).at(40, RadiationPreviewLink::surgeEnds).shoot(6, 30, 70, 143, 160));
        // What the tree adds.
        s.add(node("h01-lead-skin", FRONT, 20, "radiation_1_1").shoot(4, 14, 40));
        s.add(node("h02-rod", field, 20, "radiation_fuel_rod").set(RadiationScenes::three).shoot(3, 8, 20, 50));
        s.add(node("h03-steady", FRONT, 20, "radiation_steady_hands").shoot(3, 5, 7, 10, 14, 40));
        s.add(node("h04-decontaminate", FRONT, 20, "radiation_2_1").shoot(3, 8, 16));
        s.add(node("h05-path", Lens.along(-6, 3, -4, 0, .6, -3), 20, "radiation_glowing_path").time(DUSK).walk(2, 60).shoot(20, 40, 60));
        s.add(node("h06-quarantine", field, 20, "radiation_quarantine").set(RadiationScenes::three).set(p -> look(p, 0, 0, 5)).shoot(6, 20, 50));
        s.add(node("h07-carrier", field, 20, "radiation_carrier").set(RadiationScenes::three).at(-1, p -> { RadiationPreviewLink.sick(p, actor(0), 3); look(p, 0, 1.2, 5); }).shoot(3, 12, 30));
        s.add(new Scene("h08-chain", field).with(20, "radiation_clean_vent").set(RadiationScenes::three).at(-1, p -> RadiationPreviewLink.sick(p, actor(0), 5)).at(0, p -> RadiationPreviewLink.press(p, heat, Press.TAP)).at(1, p -> RadiationPreviewLink.release(p, heat)).shoot(2, 4, 7));
        s.add(new Scene("h09-cluster", field).with(20, "radiation_cluster").set(p -> { foe(p, 0, 7, false); foe(p, 2, 8, false); }).at(0, p -> RadiationPreviewLink.press(p, mass, Press.TAP)).at(1, p -> RadiationPreviewLink.release(p, mass)).shoot(15, 18, 21, 24, 27, 31, 36));
        s.add(new Scene("h10-fuse", field).time(DUSK).with(20, "radiation_fuse").at(-1, p -> look(p, 0, 0, 5)).at(0, p -> RadiationPreviewLink.press(p, mass, Press.TAP)).at(1, p -> RadiationPreviewLink.release(p, mass)).at(50, p -> RadiationPreviewLink.again(p, mass)).shoot(24, 40, 51, 54));
        s.add(new Scene("h11-slag", near).time(NIGHT).with(20).set(p -> block(p, 0, -1, 0, Blocks.STONE.defaultBlockState())).at(0, RadiationPreviewLink::slag).shoot(4, 14));
        s.add(new Scene("h12-supercritical", field).with(20, "radiation_containment").set(RadiationScenes::three).at(-1, core(90)).at(0, p -> RadiationPreviewLink.kill(p, actor(0))).shoot(2, 4, 8));
        for (String name : new String[] {"ground_zero", "containment_dome", "reactor_hearth"}) s.add(new Scene("i-" + name, FAR).with(20).set(RadiationScenes::three).at(0, p -> ultimate(p, name)).shoot(6, 16, 28, 46, 60, 78, 96, 120));
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT));
        Scene first = new Scene("j03-style-first", FIRST).hud().with(20).set(p -> foe(p, 0, 2.6, false));
        for (int i = 0; i < 3; i++) first.at(i * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        return s;
    }
}
