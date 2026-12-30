package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.flight.FlightMoves.Move;
import com.jayptucker.heroesevolved.flight.FlightPreviewLink;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;
import static com.jayptucker.heroesevolved.uitest.RemadeScenes.*;

/** Flight's scenes for {@link NewPowersPreview} ({@code -Ppower=flight}): each of the five moves by each way it can be pressed. */
final class FlightScenes {
    private FlightScenes() {}

    private static final boolean[] BOTH = {false, true};

    private static Scene fly(String name, Lens lens, Move move, Press how, int until) {
        return new Scene(name, lens).with(20).at(0, p -> { if (!FlightPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }).at(until, p -> FlightPreviewLink.release(p, move));
    }
    private static LivingEntity actor(int i) { return (LivingEntity) ACTORS.get(i); }
    private static Vec3 from(double x, double y, double z) { return anchor.add(x, y, z); }
    /** Up there already, at a spot, as fast as {@code fallen} blocks make them. */
    private static Consumer<ServerPlayer> up(double y, double z, double fallen, Vec3 going) { return p -> FlightPreviewLink.up(p, from(0, y, z), fallen, going); }
    private static void cross(ServerPlayer p) { for (var e : ACTORS) if (e instanceof Mob m) m.setTarget(p); }
    private static void three(ServerPlayer p) { foe(p, 0, 5, false); foe(p, 1.9, 6, false); foe(p, -1.8, 6.4, false); cross(p); }
    private static Consumer<ServerPlayer> facing(float pitch) { return p -> p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), 0, pitch); }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> { FightingStyles.dodge(p, way); Press.dodge(p, actor(0)); }; }
    private static int when(boolean night) { return night ? NIGHT : NOON; }

    static List<Scene> all() {
        Move fly = Move.FLY, burst = Move.BURST, drop = Move.DROP, hook = Move.HOOK, tempest = Move.TEMPEST;
        Lens beside = Lens.along(-6, 1.6, 1.5, 0, .9, 0), behind = Lens.along(-3, 2.4, -7, 0, .8, 2), tall = Lens.still(-17, 7, 4, 0, 6, 4), field = Lens.still(-9, 4.5, 0, 0, 1.4, 5);
        List<Scene> s = new ArrayList<>();
        // What a fall looks like on them: none, some, all of it, by size.
        for (int level : new int[] {1, 10, 20}) s.add(new Scene("a0" + (level / 10 + 1) + "-cruise-" + level, beside).with(level).set(up(10, 0, 0, Vec3.ZERO)).at(0, p -> { FlightPreviewLink.fallen(p, 14); FlightPreviewLink.cruise(p, 1); }).walk(0, 40).shoot(14, 34));
        for (boolean night : BOTH) for (int fallen : new int[] {0, 8, 40}) s.add(new Scene("a04-fallen-" + fallen + (night ? "-night" : ""), behind).time(when(night)).with(20).set(up(14, 0, fallen, Vec3.ZERO)).each(0, 30, p -> FlightPreviewLink.fallen(p, fallen)).at(0, p -> FlightPreviewLink.cruise(p, 3)).walk(0, 32).shoot(8, 20, 30));
        s.add(new Scene("a05-hud", BACK).hud().with(20).set(up(14, 0, 24, Vec3.ZERO)).at(0, p -> FlightPreviewLink.cruise(p, 3)).walk(0, 32).shoot(4, 24));
        s.add(new Scene("a06-first", FIRST).hud().with(20).set(up(14, 0, 24, Vec3.ZERO)).at(0, p -> FlightPreviewLink.cruise(p, 3)).walk(0, 32).shoot(4, 24));
        s.add(new Scene("a07-dive", beside).with(20).set(up(40, 0, 0, Vec3.ZERO)).at(0, facing(70)).at(0, p -> FlightPreviewLink.cruise(p, 3)).walk(0, 22).shoot(4, 10, 16, 20));
        s.add(new Scene("a08-climb-out", beside).with(20).set(up(12, 0, 30, new Vec3(0, 0, 1))).at(0, facing(-60)).at(0, p -> FlightPreviewLink.cruise(p, 3)).walk(0, 40).shoot(6, 14, 26, 38));
        // Fly.
        s.add(fly("b01-takeoff", SIDE, fly, Press.TAP, 1).shoot(1, 3, 6, 12, 20));
        s.add(fly("b02-climb", tall, fly, Press.TAP, 26).shoot(4, 9, 13, 18, 24, 30));
        s.add(fly("b03-run-off", Lens.along(-6, 2, 2, 0, 1, 1), fly, Press.SPRINT, 1).run(-8, 24).shoot(1, 3, 6, 10, 16));
        s.add(fly("b04-fold", beside, fly, Press.AIR, 1).set(up(40, 0, 10, Vec3.ZERO)).at(-1, p -> FlightPreviewLink.moving(p, new Vec3(0, -1, 1))).shoot(2, 6, 10, 14));
        s.add(fly("b05-hang", beside, fly, Press.SNEAK, 1).set(up(8, 0, 10, Vec3.ZERO)).shoot(4, 14, 30));
        s.add(fly("b06-beat", Lens.still(-7, 2.4, .6, 0, 1.6, 0), fly, Press.DODGE, 1).set(p -> { foe(p, 0, 2.4, false); foe(p, 1.8, .6, false); cross(p); }).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10, 16));
        // Skyburst.
        for (boolean night : BOTH) s.add(fly(night ? "c02-kick-night" : "c01-kick", Lens.along(-7, 2, 0, 0, 1, 2), burst, Press.TAP, 1).time(when(night)).set(up(6, 0, 4, Vec3.ZERO)).shoot(1, 2, 4, 8, 14));
        s.add(fly("c03-kick-held", beside, burst, Press.TAP, 30).set(up(6, 0, 4, Vec3.ZERO)).shoot(8, 18, 28, 31, 33, 38));
        s.add(fly("c04-turn", beside, burst, Press.AIR, 1).set(up(30, 0, 14, Vec3.ZERO)).at(-3, p -> FlightPreviewLink.moving(p, new Vec3(0, -1.6, .6))).at(-1, facing(-10)).shoot(-1, 1, 3, 6, 10));
        s.add(fly("c05-pass", Lens.along(-7, 3, 1, 0, 1, 3), burst, Press.SPRINT, 1).set(p -> { foe(p, .9, 10, false); foe(p, -1, 13, false); }).at(-1, up(1.4, 0, 24, new Vec3(0, 0, 1.2))).shoot(1, 3, 5, 8, 12));
        s.add(fly("c06-brake", SIDE, burst, Press.SNEAK, 1).set(FlightScenes::three).at(-8, up(1.4, -6, 24, new Vec3(0, 0, 1.2))).each(-7, -1, p -> FlightPreviewLink.moving(p, new Vec3(0, 0, .8))).shoot(1, 3, 5, 9, 14));
        s.add(fly("c07-behind", field, burst, Press.DODGE, 1).set(p -> { foe(p, 0, 2.6, false); cross(p); }).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 3, 6, 10));
        s.add(fly("c08-kick-first", FIRST, burst, Press.TAP, 12).hud().set(up(6, 0, 4, Vec3.ZERO)).shoot(4, 10, 14, 18, 24));
        // Meteor Drop.
        for (boolean night : BOTH) s.add(fly(night ? "d02-drop-night" : "d01-drop", tall, drop, Press.TAP, 1).time(when(night)).set(FlightScenes::three).at(-1, up(18, 5, 6, Vec3.ZERO)).shoot(3, 8, 11, 13, 14, 15, 16, 18, 22, 30));
        s.add(fly("d03-drop-near", SIDE, drop, Press.TAP, 1).set(FlightScenes::three).at(-1, up(14, 5, 6, Vec3.ZERO)).shoot(12, 13, 14, 15, 16, 18, 22, 28));
        s.add(fly("d04-pull-out", tall, drop, Press.TAP, 1).set(FlightScenes::three).at(-1, up(20, 5, 6, Vec3.ZERO)).at(13, p -> FlightPreviewLink.press(p, drop, Press.SNEAK)).shoot(9, 12, 14, 16, 18, 21, 26, 32));
        s.add(fly("d05-drop-ground", SIDE, drop, Press.TAP, 1).set(FlightScenes::three).shoot(1, 4, 8, 12, 16, 22));
        s.add(fly("d06-line", field, drop, Press.SPRINT, 1).set(FlightScenes::three).at(-1, up(12, -6, 10, new Vec3(0, 0, 1))).shoot(4, 8, 12, 14, 17, 22));
        s.add(fly("d07-knees", tall, drop, Press.AIR, 1).set(FlightScenes::three).at(-1, up(18, 5, 10, new Vec3(0, -1, 0))).shoot(2, 5, 8, 11, 14, 20));
        s.add(fly("d08-soft", SIDE, drop, Press.SNEAK, 1).set(FlightScenes::three).at(-1, up(10, 4, 10, Vec3.ZERO)).shoot(4, 10, 16, 22, 30));
        s.add(fly("d09-stamp", SIDE, drop, Press.DODGE, 1).set(p -> { foe(p, 0, 2.6, false); cross(p); }).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10, 16));
        s.add(fly("d10-drop-first", FIRST, drop, Press.TAP, 1).hud().set(FlightScenes::three).at(-1, up(18, 5, 6, Vec3.ZERO)).at(-1, facing(70)).shoot(4, 10, 13, 15, 17, 22));
        // Skyhook.
        s.add(fly("e01-hook", SIDE, hook, Press.TAP, 1).set(p -> { foe(p, 0, 3, false); foe(p, 1.5, 7, false); }).shoot(1, 4, 10));
        s.add(fly("e02-hook-climb", tall, hook, Press.TAP, 34).set(p -> { foe(p, 0, 3, false); }).shoot(6, 14, 24, 32));
        for (boolean night : BOTH) s.add(fly(night ? "e04-throw-night" : "e03-throw", SIDE, hook, Press.TAP, 1).time(when(night)).set(p -> { foe(p, 0, 3, false); foe(p, .4, 8, false); }).at(12, p -> FlightPreviewLink.press(p, hook, Press.TAP)).shoot(11, 13, 15, 18, 22));
        s.add(fly("e05-let-go", tall, hook, Press.TAP, 1).set(p -> { foe(p, 0, 3, false); foe(p, .5, 9, false); }).at(8, up(20, 0, 16, new Vec3(0, -1.2, .8))).at(10, p -> { FlightPreviewLink.moving(p, new Vec3(0, -1.2, .8)); FlightPreviewLink.press(p, hook, Press.AIR); }).shoot(9, 11, 13, 16, 19, 24));
        s.add(fly("e06-swing", SIDE, hook, Press.DODGE, 1).set(p -> { foe(p, 0, 2.6, false); foe(p, 2, 6, false); cross(p); }).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 3, 6, 10));
        s.add(fly("e07-hook-first", FIRST, hook, Press.TAP, 1).hud().set(p -> foe(p, 0, 3, false)).at(16, p -> FlightPreviewLink.press(p, hook, Press.TAP)).shoot(3, 12, 17, 20));
        // Tempest.
        for (boolean night : BOTH) s.add(fly(night ? "f02-small-night" : "f01-small", field, tempest, Press.TAP, 1).time(when(night)).set(FlightScenes::three).shoot(3, 9, 14, 22, 36, 60));
        for (boolean night : BOTH) s.add(fly(night ? "f04-great-night" : "f03-great", FAR, tempest, Press.TAP, 80).time(when(night)).set(FlightScenes::three).shoot(12, 24, 40, 62, 76, 90));
        s.add(fly("f05-air", tall, tempest, Press.AIR, 1).set(FlightScenes::three).at(-1, up(16, 0, 10, new Vec3(0, -1, .4))).shoot(3, 8, 14, 22));
        s.add(fly("f06-string", field, tempest, Press.SPRINT, 1).at(-1, up(3, -4, 14, new Vec3(0, 0, 1))).at(0, p -> FlightPreviewLink.cruise(p, 3)).walk(0, 40).shoot(6, 16, 30));
        for (boolean night : BOTH) s.add(fly(night ? "f08-still-night" : "f07-still", Lens.still(-6, 2.4, 1, 0, 1.6, 3), tempest, Press.SNEAK, 1).time(when(night)).set(p -> foe(p, 0, 9, false)).each(6, 9, p -> FlightPreviewLink.shoot(p, actor(0), from(.5, 1.7, 9), new Vec3(0, .05, -1.5))).shoot(3, 9, 12, 20, 34));
        s.add(fly("f09-wind", field, tempest, Press.DODGE, 1).set(p -> { foe(p, 0, 2.6, false); foe(p, 2, 5, false); cross(p); }).at(-3, step(FightingStyles.Dodge.BACK)).shoot(2, 8, 16, 30));
        s.add(fly("f10-great-first", FIRST, tempest, Press.TAP, 60).hud().set(FlightScenes::three).shoot(12, 30, 56, 70));
        // Terminal Velocity, and out cold.
        for (boolean night : BOTH) s.add(new Scene(night ? "g02-terminal-night" : "g01-terminal", behind).time(when(night)).with(20).set(up(24, 0, 40, Vec3.ZERO)).at(0, FlightPreviewLink::surge).at(0, p -> FlightPreviewLink.cruise(p, 4)).walk(0, 60).at(60, FlightPreviewLink::out).shoot(3, 8, 20, 44, 62, 70, 84));
        s.add(new Scene("g03-terminal-first", FIRST).hud().with(20).set(up(24, 0, 40, Vec3.ZERO)).at(0, FlightPreviewLink::surge).at(0, p -> FlightPreviewLink.cruise(p, 4)).walk(0, 60).shoot(6, 30, 56));
        // What the tree adds.
        s.add(node("h01-loop", Lens.still(-13, 4, 1, 0, 2.6, 0), 20, "flight_loop_the_loop").set(p -> { foe(p, 0, -4, false); cross(p); }).shoot(3, 7, 11, 15, 20));
        s.add(node("h02-no-fly", FAR, 20, "flight_no_fly_zone").set(p -> { foe(p, 3, 5, false); foe(p, -2, 7, false); for (int i = 0; i < 2; i++) { actor(i).setNoGravity(true); actor(i).teleportTo(actor(i).getX(), actor(i).getY() + 9 + i * 2, actor(i).getZ()); } }).shoot(4, 10, 13, 16, 22));
        s.add(node("h03-microburst", FAR, 20, "flight_microburst").set(FlightScenes::three).set(p -> look(p, 0, 0, 6)).shoot(8, 18, 21, 24, 28, 40));
        s.add(node("h04-jetstream", field, 20, "flight_tailwind").shoot(4, 14, 30));
        s.add(node("h05-shear", SIDE, 20, "flight_wind_shear").set(FlightScenes::three).shoot(3, 6, 10, 16));
        s.add(node("h06-cutback", SIDE, 20, "flight_cutback").set(p -> foe(p, 0, 6, false)).shoot(2, 5, 9, 14, 20));
        s.add(node("h07-windbreak", FRONT, 20, "flight_windbreak").shoot(4, 14, 30));
        s.add(node("h08-lance", FAR, 20, "flight_2_1").set(FlightScenes::three).set(p -> look(p, 0, 0, 6)).shoot(4, 9, 14, 22));
        s.add(new Scene("h09-twins", field).with(20, "flight_twins").at(0, p -> FlightPreviewLink.twister(p, from(0, 0, 6), 1)).at(26, FlightPreviewLink::again).shoot(20, 29, 40));
        for (String name : new String[] {"tempest_drill", "gale_wall", "formation_flight"}) s.add(new Scene("i-" + name, FAR).with(20).set(FlightScenes::three).at(0, p -> ultimate(p, name)).shoot(6, 16, 28, 46, 60, 78, 96, 120));
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT));
        Scene first = new Scene("j03-style-first", FIRST).hud().with(20).set(p -> foe(p, 0, 2.6, false));
        for (int i = 0; i < 3; i++) first.at(i * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        for (boolean night : BOTH) s.add(new Scene(night ? "k02-awakens-night" : "k01-awakens", Lens.still(-3.4, 1.9, 5.2, 0, 1.5, 0)).time(when(night)).set(p -> { foe(p, 1.5, 5, false); foe(p, -1.5, 5, false); })
                .at(0, NewPowersPreview::awakens).shoot(4, 16, 27, 34, 41, 52, 68));
        return s;
    }
}
