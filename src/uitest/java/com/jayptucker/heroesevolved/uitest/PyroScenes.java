package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.pyro.PyroMoves.Move;
import com.jayptucker.heroesevolved.pyro.PyroPreviewLink;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;
import static com.jayptucker.heroesevolved.uitest.RemadeScenes.*;

/** Pyrokinesis's scenes for {@link NewPowersPreview} ({@code -Ppower=pyrokinesis}): each of the five moves by each way it can be pressed. */
final class PyroScenes {
    private PyroScenes() {}

    private static final boolean[] BOTH = {false, true};

    private static Scene fire(String name, Lens lens, Move move, Press how, int until) {
        return new Scene(name, lens).with(20).at(0, p -> { if (!PyroPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " refused"); })
                .at(until, p -> PyroPreviewLink.release(p, move));
    }
    private static void three(ServerPlayer p) { foe(p, -2.4, 6, false); foe(p, .6, 8, true); foe(p, 3, 6.4, false); }
    private static final Consumer<ServerPlayer> BURNING = p -> { three(p); PyroPreviewLink.burning(p, ACTORS); }, DARK = p -> { three(p); PyroPreviewLink.dark(p, ACTORS); };
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }

    static List<Scene> all() {
        Move spear = Move.SPEAR, breath = Move.BREATH, storm = Move.STORM, flight = Move.FLIGHT, sun = Move.SUN;
        Lens behind = Lens.still(-2.4, 1.9, -2.6, 0, 1.15, 0), field = Lens.still(-8, 4, 1, 0, 1, 6), chest = Lens.still(-1.4, 1.6, 2.4, 0, 1.15, 0);
        List<Scene> s = new ArrayList<>();
        // The ribs, and what a dark foe looks like.
        for (boolean night : BOTH) s.add(new Scene(night ? "a02-ribs-night" : "a01-ribs", chest).time(night ? NIGHT : NOON).with(20).set(DARK).shoot(6, 14));
        s.add(new Scene("a03-ribs-hud", BACK).time(DUSK).hud().with(20).set(DARK).shoot(10));
        s.add(new Scene("a04-ribs-first", FIRST).hud().with(20).set(DARK).shoot(10));
        for (boolean night : BOTH) s.add(new Scene(night ? "a06-dark-night" : "a05-dark", Lens.still(-3.2, 2, 4.6, .4, 1.1, 7)).time(night ? NIGHT : NOON).with(20).set(DARK).shoot(4, 30, 70, 95));
        // Cinder Spear.
        for (boolean night : BOTH) s.add(fire(night ? "b02-spear-night" : "b01-spear", SIDE, spear, Press.TAP, 1).time(night ? NIGHT : NOON).set(p -> foe(p, 0, 7, false)).shoot(1, 3, 5, 7, 9, 14));
        s.add(fire("b03-spear-held", SIDE, spear, Press.TAP, 26).time(DUSK).set(p -> { foe(p, 0, 5, false); foe(p, 0, 7, false); }).shoot(6, 14, 24, 27, 29, 32, 38));
        s.add(fire("b04-spear-air", WIDE, spear, Press.AIR, 1).set(p -> { foe(p, -1.5, 3, false); foe(p, 1.5, 3, false); }).at(-5, hop(.9)).shoot(1, 3, 5, 9, 14));
        s.add(fire("b05-spear-shoulder", Lens.along(-6, 2.4, 3.4, 0, 1.1, 3.4), spear, Press.SPRINT, 1).set(p -> foe(p, 0, 14, false)).run(-8, 14).shoot(0, 2, 4, 7, 10));
        s.add(fire("b06-spear-snatch", SIDE, spear, Press.SNEAK, 1).time(DUSK).set(p -> { foe(p, 0, 6, false); PyroPreviewLink.burning(p, ACTORS); }).at(20, p -> { com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p); PyroPreviewLink.press(p, spear, Press.TAP); }).at(21, p -> PyroPreviewLink.release(p, spear)).shoot(2, 5, 8, 14, 22, 25, 28, 34));
        s.add(fire("b07-spear-point-blank", SIDE, spear, Press.DODGE, 1).set(p -> foe(p, 1, 3, false)).at(-3, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).shoot(1, 3, 6, 10));
        s.add(fire("b08-spear-first", FIRST, spear, Press.TAP, 1).hud().set(p -> foe(p, 0, 7, false)).shoot(2, 4, 6, 9, 14));
        s.add(fire("b09-spear-held-first", FIRST, spear, Press.TAP, 26).hud().set(p -> foe(p, 0, 7, false)).shoot(10, 24, 28, 32));
        // Dragon's Breath, and the chain.
        for (boolean night : BOTH) s.add(fire(night ? "c02-puff-chain-night" : "c01-puff-chain", field, breath, Press.TAP, 1).time(night ? NIGHT : NOON).set(DARK).shoot(2, 4, 6, 8, 10, 13, 16, 20, 26));
        for (boolean night : BOTH) s.add(fire(night ? "c04-breath-night" : "c03-breath", SIDE, breath, Press.TAP, 44).time(night ? NIGHT : NOON).set(p -> foe(p, 0, 6, false)).shoot(6, 14, 24, 40, 47));
        s.add(fire("c05-breath-air", WIDE, breath, Press.AIR, 1).at(-5, hop(.9)).shoot(1, 4, 8, 14));
        s.add(fire("c06-breath-run", Lens.along(-7, 3, 2, 0, 1, 2), breath, Press.SPRINT, 18).run(-8, 20).shoot(3, 8, 14, 22));
        for (boolean night : BOTH) s.add(fire(night ? "c08-breath-in-night" : "c07-breath-in", field, breath, Press.SNEAK, 30).time(night ? NIGHT : NOON).set(BURNING).shoot(3, 8, 14, 22, 32, 40));
        s.add(fire("c09-breath-round", FRONT, breath, Press.DODGE, 1).set(p -> { foe(p, 2, 2, false); foe(p, -2, 1, false); }).at(-3, p -> FightingStyles.dodge(p, FightingStyles.Dodge.RIGHT)).shoot(2, 5, 8, 12));
        s.add(fire("c10-breath-first", FIRST, breath, Press.TAP, 36).hud().set(p -> foe(p, 0, 6, false)).shoot(6, 16, 30));
        s.add(fire("c11-breath-in-first", FIRST, breath, Press.SNEAK, 30).hud().set(BURNING).shoot(6, 14, 24, 34));
        // Firestorm.
        for (boolean night : BOTH) s.add(fire(night ? "d02-storm-night" : "d01-storm", field, storm, Press.TAP, 1).time(night ? NIGHT : NOON).set(p -> { three(p); look(p, .4, .2, 6.6); }).shoot(4, 10, 16, 30, 50));
        s.add(fire("d03-storm-walls", FAR, storm, Press.TAP, 60).time(DUSK).set(p -> { three(p); look(p, .4, .2, 6.6); }).shoot(10, 24, 40, 58, 72));
        s.add(fire("d04-storm-air", WIDE, storm, Press.AIR, 1).set(p -> { foe(p, 2, 1, false); foe(p, -2, 1, false); }).at(-5, hop(.9)).shoot(2, 6, 12, 20));
        s.add(fire("d05-storm-hoop", Lens.along(-8, 3, 4, 0, 1, 4), storm, Press.SPRINT, 1).set(p -> foe(p, 0, 14, false)).run(-8, 20).shoot(3, 8, 14, 22));
        s.add(new Scene("d06-storm-lid", field).with(20).set(p -> { BURNING.accept(p); look(p, .4, .2, 7.4); }).at(0, p -> PyroPreviewLink.press(p, storm, Press.TAP)).at(1, p -> PyroPreviewLink.release(p, storm))
                .at(24, p -> { com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p); PyroPreviewLink.press(p, storm, Press.SNEAK); }).at(25, p -> PyroPreviewLink.release(p, storm)).shoot(6, 12, 20, 26, 30, 36, 46));
        s.add(fire("d07-storm-first", FIRST, storm, Press.TAP, 1).hud().set(p -> { three(p); look(p, .4, .2, 6.6); }).shoot(4, 12, 20));
        // Flame Flight.
        s.add(fire("e01-takeoff", Lens.still(-7, 3, 5, 0, 3, 0), flight, Press.TAP, 1).time(DUSK).shoot(2, 5, 9, 14, 22, 30));
        s.add(new Scene("e02-dark-jets", Lens.still(-7, 3, 5, 0, 3, 0)).time(DUSK).with(20).at(0, p -> PyroPreviewLink.press(p, flight, Press.TAP)).at(1, p -> PyroPreviewLink.release(p, flight)).at(22, p -> PyroPreviewLink.press(p, flight, Press.SNEAK)).at(23, p -> PyroPreviewLink.release(p, flight)).shoot(20, 26, 34));
        s.add(fire("e03-low-run", Lens.along(-7, 3, 2, 0, 1, 2), flight, Press.SPRINT, 1).run(-8, 24).shoot(3, 8, 14, 22));
        s.add(fire("e04-sideways", SIDE, flight, Press.DODGE, 1).set(p -> foe(p, 0, 3, false)).at(-3, p -> FightingStyles.dodge(p, FightingStyles.Dodge.RIGHT)).shoot(1, 3, 6, 10));
        s.add(new Scene("e05-meteor", WIDE).time(DUSK).with(20).set(p -> { foe(p, 2, 2, false); foe(p, -2, 3, false); }).at(-6, hop(1.4)).at(4, p -> PyroPreviewLink.press(p, flight, Press.TAP)).at(5, p -> PyroPreviewLink.release(p, flight)).at(26, p -> press(p, "e05-meteor", "pyro_backdraft")).shoot(28, 32, 36, 40, 44, 50));
        // Sunfall.
        for (boolean night : BOTH) s.add(fire(night ? "f02-sun-night" : "f01-sun", FAR, sun, Press.TAP, 1).time(night ? NIGHT : NOON).set(p -> { three(p); look(p, .6, .2, 8); }).shoot(6, 14, 20, 26, 30, 34, 42, 56));
        s.add(fire("f03-sun-drinks", FAR, sun, Press.TAP, 60).time(DUSK).set(p -> { BURNING.accept(p); look(p, .6, .2, 8); }).shoot(16, 36, 58, 66, 74, 84));
        s.add(fire("f04-sun-ridden", FAR, sun, Press.AIR, 1).set(p -> { three(p); look(p, .6, .2, 8); }).at(-5, hop(1)).shoot(3, 8, 14, 20, 28));
        s.add(fire("f05-sun-rolled", Lens.along(-9, 4, 4, 0, 1, 4), sun, Press.SPRINT, 1).set(p -> foe(p, 0, 16, false)).run(-8, 30).shoot(6, 14, 22, 32));
        for (boolean night : BOTH) s.add(fire(night ? "f07-black-sun-night" : "f06-black-sun", FAR, sun, Press.SNEAK, 50).time(night ? NIGHT : NOON).set(p -> { BURNING.accept(p); look(p, .6, .2, 8); }).each(-1, 50, p -> p.setShiftKeyDown(true)).at(51, p -> p.setShiftKeyDown(false)).shoot(8, 20, 40, 53, 58, 66));
        s.add(fire("f08-sun-first", FIRST, sun, Press.TAP, 30).hud().set(p -> { three(p); look(p, .6, .2, 8); }).shoot(10, 28, 34, 40, 50));
        // Runaway, and what it costs.
        for (boolean night : BOTH) s.add(new Scene(night ? "g02-runaway-night" : "g01-runaway", FRONT).time(night ? NIGHT : NOON).with(20).set(p -> { charge(p); foe(p, 3, 5, false); foe(p, -3, 6, false); }).at(0, p -> both(p, spear.key, breath.key)).shoot(2, 6, 12, 22, 30));
        s.add(new Scene("g03-runaway-first", FIRST).hud().with(20).set(p -> { charge(p); three(p); }).at(0, p -> both(p, spear.key, breath.key)).shoot(4, 14, 24));
        s.add(new Scene("g04-out-of-puff", FRONT).with(20).at(0, PyroPreviewLink::puffed).shoot(4, 14, 30));
        s.add(new Scene("g05-out-of-puff-first", FIRST).hud().with(20).at(0, PyroPreviewLink::puffed).shoot(6, 20));
        s.add(new Scene("g06-ride-the-blast", WIDE).with(20).set(p -> { foe(p, 0, 2.4, false); PyroPreviewLink.dark(p, ACTORS); }).at(0, p -> PyroPreviewLink.press(p, breath, Press.TAP)).at(1, p -> PyroPreviewLink.release(p, breath)).shoot(4, 7, 10, 14, 20, 28));
        // What the tree adds.
        s.add(node("h01-lash", SIDE, 20, "pyrokinesis_0_1").time(DUSK).set(p -> { foe(p, 0, 6, false); PyroPreviewLink.burning(p, ACTORS); }).shoot(3, 6, 9, 14));
        for (String[] at : new String[][] {{"h02-mine", "ember_mine"}, {"h03-flashover", "flashover"}, {"h04-shepherd", "fire_shepherd"}, {"h05-phoenix", "phoenix"}, {"h06-wingbeat", "wingbeat"}})
            s.add(node(at[0], at[1].equals("phoenix") ? FAR : field, 20, "pyrokinesis_" + at[1]).time(DUSK).set(p -> { if (at[1].equals("ember_mine")) { foe(p, 0, 3, false); look(p, 0, 0, 3); } else if (at[1].equals("fire_shepherd")) for (int[] f : new int[][] {{-3, 3}, {2, 4}, {4, 1}, {-1, 6}}) block(p, f[0], 0, f[1], Blocks.FIRE.defaultBlockState()); else { BURNING.accept(p); look(p, .6, 1.4, 8); } }).shoot(3, 6, 10, 14, 20, 28, 40, 55));
        s.add(new Scene("h07-pillar", Lens.still(3.6, 2.6, 7.4, 0, 1.8, 0)).time(DUSK).with(20, "pyrokinesis_pillar_of_flame").set(p -> { DARK.accept(p); foe(p, 2, 2, false); }).at(0, p -> { p.invulnerableTime = 0; p.hurt(p.damageSources().generic(), 500); }).shoot(3, 8, 13, 16, 20, 26, 36));
        for (String name : new String[] {"sunfall", "ember_shroud", "hearthfire"}) s.add(new Scene("i-" + name, name.equals("sunfall") ? WIDE : FRONT).time(DUSK).with(20).set(p -> { foe(p, 0, 3, true); foe(p, 3, 6, false); foe(p, -3, 6, false); })
                .at(0, p -> ultimate(p, name)).shoot(6, 16, 28, 46, 60, 78, 96));
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT));
        Scene first = new Scene("j03-style-first", FIRST).hud().with(20).set(p -> foe(p, 0, 2.6, false));
        for (int i = 0; i < 3; i++) first.at(i * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        s.add(new Scene("j04-jet-step", SIDE).with(20).set(p -> foe(p, 0, 3, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.RIGHT)).shoot(1, 3, 5, 9));
        s.add(new Scene("j05-flip-kick", SIDE).with(20).set(p -> foe(p, 0, 3, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(1, 3, 5, 9));
        s.add(new Scene("j06-torch", behind).with(20).set(p -> block(p, 1, 0, 2, Blocks.CAMPFIRE.defaultBlockState())).at(0, p -> PyroPreviewLink.press(p, breath, Press.SNEAK)).at(12, p -> PyroPreviewLink.release(p, breath)).shoot(2, 8, 20));
        for (boolean night : BOTH) s.add(new Scene(night ? "a08-awakens-night" : "a07-awakens", Lens.still(-3.4, 1.9, 5.2, 0, 1.5, 0)).time(night ? NIGHT : NOON).set(p -> { foe(p, 1.5, 5, false); foe(p, -3, 3.5, false); })
                .at(0, NewPowersPreview::awakens).shoot(4, 16, 27, 34, 41, 52, 68));
        return s;
    }
}
