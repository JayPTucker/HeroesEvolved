package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.cryo.CryoMoves.Move;
import com.jayptucker.heroesevolved.cryo.CryoPreviewLink;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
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

/** Cryokinesis's scenes for {@link NewPowersPreview} ({@code -Ppower=cryokinesis}): each of the five moves by each way it can be pressed. */
final class CryoScenes {
    private CryoScenes() {}

    private static final boolean[] BOTH = {false, true};

    private static Scene ice(String name, Lens lens, Move move, Press how, int until) {
        return new Scene(name, lens).with(20).at(0, p -> { if (!CryoPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }).at(until, p -> CryoPreviewLink.release(p, move));
    }
    private static LivingEntity actor(int i) { return (LivingEntity) ACTORS.get(i); }
    private static Vec3 from(double x, double y, double z) { return anchor.add(x, y, z); }
    /** Two foes with somebody to go for, so there is something in them to stop. */
    private static void two(ServerPlayer p) { foe(p, -1.6, 6, false); foe(p, 1.8, 7.5, false); cross(p); }
    private static void cross(ServerPlayer p) { for (var e : ACTORS) if (e instanceof Mob m) m.setTarget(p); }
    /** Three arrows, a blow and a foe: one of each, held round them. */
    private static void every(ServerPlayer p) {
        foe(p, -2.2, 5, false); foe(p, 2.4, 6, false); cross(p);
        CryoPreviewLink.stop(p, actor(0));
        CryoPreviewLink.swing(p, actor(1), 7);
        for (int i = 0; i < 3; i++) CryoPreviewLink.arrow(p, from(-1.2 + i * 1.3, 1.5 + i * .25, 3.4), new Vec3(0, 0, -1));
    }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> FightingStyles.dodge(p, way); }
    private static Consumer<ServerPlayer> arrow(double x, double y, double z) { return p -> CryoPreviewLink.shoot(p, ACTORS.isEmpty() ? null : actor(0), from(x, y, z)); }
    /** One foe stopped mid-run, looked at. */
    private static void stopped(ServerPlayer p) { foe(p, 0, 5, false); foe(p, .3, 9, false); cross(p); CryoPreviewLink.stop(p, actor(0)); look(p, 0, 1, 5); }
    private static int when(boolean night) { return night ? NIGHT : NOON; }

    static List<Scene> all() {
        Move blast = Move.BLAST, prison = Move.PRISON, sculpt = Move.SCULPT, ride = Move.RIDE, white = Move.WHITEOUT;
        Lens chest = Lens.still(-1.7, 1.8, 2.6, 0, 1.05, 0), field = Lens.still(-7, 4.5, 0, 0, .9, 5), run = Lens.along(-7, 3, 3, 0, 1, 3), near = Lens.still(-3.6, 1.9, 5.2, 0, 1.1, 3.6);
        List<Scene> s = new ArrayList<>();
        // The bands, at each size, empty and in use; and what stands there.
        for (int level : new int[] {1, 10, 20}) s.add(new Scene("a01-bands-" + level, chest).with(level).shoot(12));
        for (boolean night : BOTH) s.add(new Scene(night ? "a03-held-night" : "a02-held", chest).time(when(night)).with(20).at(0, CryoScenes::every).shoot(24));
        s.add(new Scene("a04-hud", BACK).hud().with(20).at(0, CryoScenes::every).shoot(24));
        s.add(new Scene("a05-first", FIRST).hud().with(20).at(0, CryoScenes::every).shoot(24));
        for (boolean night : BOTH) s.add(new Scene(night ? "a07-stills-night" : "a06-stills", field).time(when(night)).with(20).at(0, CryoScenes::every).shoot(2, 6, 30));
        s.add(new Scene("a08-stills-near", near).with(20).at(0, CryoScenes::every).shoot(10));
        s.add(new Scene("a09-speed", SIDE).with(20).at(0, CryoPreviewLink::speed).shoot(2, 20));
        // Ice Blast.
        for (boolean night : BOTH) s.add(ice(night ? "b02-blast-night" : "b01-blast", SIDE, blast, Press.TAP, 1).time(when(night)).set(CryoScenes::two).at(-3, arrow(.2, 1.7, 9)).shoot(1, 3, 5, 8, 14));
        s.add(ice("b03-stream", SIDE, blast, Press.TAP, 60).set(p -> { foe(p, 0, 5, false); cross(p); }).shoot(8, 20, 34, 48, 62));
        s.add(ice("b04-blast-air", WIDE, blast, Press.AIR, 1).at(-9, hop(1.1)).shoot(1, 4, 8, 14, 20));
        s.add(ice("b05-blast-run", run, blast, Press.SPRINT, 1).set(p -> { foe(p, 0, 9, false); foe(p, 2, 10, false); }).at(-2, arrow(-1, 1.7, 13)).at(-2, arrow(1.4, 1.8, 13)).run(-8, 14).shoot(1, 4, 7, 11, 18));
        s.add(ice("b06-blast-careful", SIDE, blast, Press.SNEAK, 1).set(p -> look(p, 0, 0, 4)).shoot(1, 4, 8, 16));
        s.add(ice("b07-blast-dodged", field, blast, Press.DODGE, 1).set(p -> { foe(p, 0, 2.6, false); cross(p); }).at(-4, step(FightingStyles.Dodge.BACK)).at(-3, p -> com.jayptucker.heroesevolved.newpower.Press.dodge(p, actor(0))).shoot(1, 4, 8, 14));
        s.add(ice("b08-blast-first", FIRST, blast, Press.TAP, 1).hud().set(CryoScenes::two).at(-3, arrow(.2, 1.7, 9)).shoot(1, 3, 6, 12));
        s.add(ice("b09-stream-first", FIRST, blast, Press.TAP, 40).hud().set(p -> { foe(p, 0, 5, false); cross(p); }).shoot(10, 24, 38));
        // Crystal Prison: letting it go.
        for (boolean night : BOTH) s.add(ice(night ? "c02-prison-night" : "c01-prison", SIDE, prison, Press.TAP, 1).time(when(night)).at(-10, CryoScenes::stopped).at(-6, p -> CryoPreviewLink.turn(p, from(.3, .9, 9))).shoot(-2, 2, 4, 6, 8, 11, 16));
        s.add(ice("c03-prison-turned", field, prison, Press.TAP, 24).at(-10, CryoScenes::stopped).each(4, 24, p -> look(p, .3 + 2.4, 1, 9)).shoot(-2, 8, 16, 23, 28, 32, 38));
        s.add(ice("c04-prison-drop", WIDE, prison, Press.AIR, 1).at(-12, p -> { foe(p, 0, 3, false); foe(p, 1.6, 3.6, false); cross(p); CryoPreviewLink.stop(p, actor(0)); look(p, 0, -2.6, 3); }).at(-5, hop(.8)).shoot(-1, 2, 5, 9, 14));
        s.add(ice("c05-prison-shove", run, prison, Press.SPRINT, 1).at(-6, p -> { foe(p, 0, 7, false); cross(p); CryoPreviewLink.stop(p, actor(0)); }).run(-5, 6).shoot(0, 3, 7, 12, 20));
        s.add(ice("c06-prison-melt", SIDE, prison, Press.SNEAK, 1).at(-10, CryoScenes::stopped).shoot(0, 3, 6, 10));
        s.add(ice("c07-prison-round", SIDE, prison, Press.DODGE, 1).set(p -> { foe(p, 0, 2.6, false); cross(p); }).at(-4, step(FightingStyles.Dodge.LEFT)).shoot(1, 3, 5, 8, 13));
        s.add(ice("c08-prison-first", FIRST, prison, Press.TAP, 1).hud().at(-10, CryoScenes::stopped).at(-6, p -> CryoPreviewLink.turn(p, from(.3, .9, 9))).shoot(0, 3, 5, 8, 12));
        s.add(new Scene("c09-blow", SIDE).with(20).set(p -> { foe(p, 0, 3, false); foe(p, 0, 5.4, false); cross(p); }).at(0, p -> CryoPreviewLink.swing(p, actor(0), 7)).at(12, p -> CryoPreviewLink.turn(p, from(0, 1, 5.4))).at(30, CryoPreviewLink::crack).shoot(2, 8, 16, 28, 33, 35, 38, 44));
        // Glacial Sculpt.
        for (boolean night : BOTH) s.add(ice(night ? "d02-wall-night" : "d01-wall", field, sculpt, Press.TAP, 1).time(when(night)).set(p -> look(p, 0, 0, 5)).at(20, arrow(.4, 1.7, 13)).shoot(2, 5, 9, 16, 34));
        s.add(ice("d03-wall-held", FAR, sculpt, Press.TAP, 40).set(p -> look(p, -4, 0, 5)).each(8, 40, p -> look(p, -4 + (float) 8 * .5, 0, 9)).shoot(8, 20, 34, 46));
        s.add(ice("d04-slide", WIDE, sculpt, Press.AIR, 1).at(-11, p -> look(p, 0, -4, 10)).at(-10, hop(1.2)).shoot(2, 6, 11, 17, 26));
        s.add(ice("d05-ramp", run, sculpt, Press.SPRINT, 1).run(-8, 4).shoot(2, 6, 11, 16, 24));
        s.add(ice("d06-stair", SIDE, sculpt, Press.SNEAK, 1).shoot(1, 4, 10));
        s.add(ice("d07-shut", SIDE, sculpt, Press.DODGE, 1).set(p -> { foe(p, 0, 2.6, false); cross(p); }).at(-4, step(FightingStyles.Dodge.BACK)).at(-3, p -> com.jayptucker.heroesevolved.newpower.Press.dodge(p, actor(0))).shoot(1, 4, 8, 14));
        s.add(ice("d08-wall-first", FIRST, sculpt, Press.TAP, 1).hud().set(p -> look(p, 0, 0, 5)).shoot(2, 6, 12));
        s.add(ice("d09-glass", field, sculpt, Press.TAP, 1).with(20, "cryokinesis_glass_house").set(p -> look(p, 0, 0, 5)).shoot(14));
        // Glacier Ride.
        s.add(ice("e01-glide", run, ride, Press.TAP, 1).shoot(1, 4, 7, 11, 16));
        for (boolean night : BOTH) s.add(ice(night ? "e03-ride-night" : "e02-ride", run, ride, Press.TAP, 60).time(when(night)).walk(0, 60).shoot(8, 20, 40, 58));
        s.add(ice("e04-stop-dead", SIDE, ride, Press.SNEAK, 1).at(-1, p -> CryoPreviewLink.moving(p, new Vec3(0, 0, .4))).shoot(1, 4, 12));
        s.add(ice("e05-lap", field, ride, Press.DODGE, 1).set(p -> { foe(p, 0, 2.6, false); cross(p); }).at(-4, step(FightingStyles.Dodge.RIGHT)).shoot(2, 5, 8, 12, 18));
        s.add(ice("e06-wall-ride", Lens.along(-6, 3, -3, 1, 1.4, 2), ride, Press.AIR, 26).set(p -> { for (int z = -2; z < 16; z++) for (int y = 0; y < 5; y++) block(p, 2, y, z, Blocks.STONE_BRICKS.defaultBlockState()); }).at(-4, hop(.5)).shoot(3, 10, 18, 28, 34));
        // Whiteout.
        for (boolean night : BOTH) s.add(ice(night ? "f02-white-night" : "f01-white", field, white, Press.TAP, 14).time(when(night)).set(p -> { two(p); look(p, 0, 0, 6); }).shoot(8, 18, 30, 50, 70));
        s.add(ice("f03-white-all", field, white, Press.TAP, 1).at(-12, CryoScenes::every).at(-6, p -> CryoPreviewLink.turn(p, from(1, 1, 9))).shoot(-2, 3, 5, 7, 10, 16));
        s.add(ice("f04-white-air", WIDE, white, Press.AIR, 1).set(p -> { foe(p, 2, 1.4, false); foe(p, -2, 1.4, false); cross(p); }).at(-7, hop(1.2)).shoot(1, 4, 8, 12, 18, 28));
        s.add(ice("f05-white-front", FAR, white, Press.SPRINT, 1).set(p -> { foe(p, 0, 9, false); foe(p, 1.6, 12, false); cross(p); }).run(-8, 6).shoot(2, 5, 9, 13, 18, 26));
        s.add(ice("f06-white-face", field, white, Press.SNEAK, 1).at(-12, CryoScenes::every).at(-2, p -> look(p, 2, 0, 9)).shoot(0, 4, 10));
        s.add(ice("f07-white-dodged", SIDE, white, Press.DODGE, 1).set(p -> { foe(p, 0, 2.6, false); foe(p, 1.8, 3, false); cross(p); }).at(-4, step(FightingStyles.Dodge.BACK)).at(-3, p -> com.jayptucker.heroesevolved.newpower.Press.dodge(p, actor(0))).shoot(1, 4, 8, 14));
        s.add(ice("f08-white-first", FIRST, white, Press.TAP, 14).hud().set(p -> { two(p); look(p, 0, 0, 6); }).shoot(8, 18, 34));
        // Dead Calm.
        for (boolean night : BOTH) s.add(new Scene(night ? "g02-calm-night" : "g01-calm", FAR).time(when(night)).with(20).set(p -> { foe(p, -2.4, 3, false); foe(p, 2.2, 3.4, false); foe(p, .4, 5, false); cross(p); }).at(0, CryoPreviewLink::calm).at(20, arrow(1, 1.8, 9)).at(80, CryoPreviewLink::crack).shoot(2, 6, 12, 26, 60, 84, 88));
        s.add(new Scene("g03-calm-first", FIRST).hud().with(20).set(p -> { foe(p, -1.4, 4, false); foe(p, 1.6, 4.4, false); cross(p); }).at(0, CryoPreviewLink::calm).shoot(3, 12, 40));
        // What the tree adds.
        s.add(node("h01-lance", SIDE, 20, "cryokinesis_0_1").set(p -> foe(p, 0, 6, false)).shoot(5, 9, 12, 14, 17, 22));
        s.add(node("h02-wheel", FAR, 20, "cryokinesis_frost_wheel").set(p -> { two(p); CryoPreviewLink.stop(p, actor(0)); }).shoot(5, 12, 20, 30, 44));
        s.add(node("h03-loom", FAR, 20, "cryokinesis_rime_loom").shoot(4, 12, 24, 40));
        s.add(node("h04-armor", FRONT, 20, "cryokinesis_1_1").shoot(4, 14, 30));
        s.add(node("h05-cocoon", Lens.still(-3.4, 2.2, 4.2, 0, 1.2, 0), 20, "cryokinesis_stillheart").shoot(4, 16, 40, 64));
        s.add(node("h06-floe", WIDE, 20, "cryokinesis_floe_step").shoot(2, 6, 12, 20));
        s.add(node("h07-stars", field, 20, "cryokinesis_brittle_constellation").set(p -> { two(p); foe(p, 0, 9, false); cross(p); }).at(14, p -> { CryoPreviewLink.stop(p, actor(0)); CryoPreviewLink.crack(p); }).shoot(4, 10, 18, 22));
        for (boolean night : BOTH) s.add(node(night ? "h09-zero-night" : "h08-zero", FAR, 20, "cryokinesis_absolute_zero").time(when(night)).set(p -> { two(p); foe(p, -3, 3, false); cross(p); }).shoot(6, 18, 30, 40, 60));
        for (String name : new String[] {"hailstorm", "crystal_bastion", "aurora_veil"}) s.add(new Scene("i-" + name, FAR).with(20).set(p -> { foe(p, 0, 5, true); foe(p, 3, 6, false); foe(p, -3, 6, false); cross(p); })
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
