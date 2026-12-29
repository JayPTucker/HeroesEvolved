package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sonic.Note;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Move;
import com.jayptucker.heroesevolved.sonic.SonicPreviewLink;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;
import static com.jayptucker.heroesevolved.uitest.RemadeScenes.*;

/** Sonic Resonance's scenes for {@link NewPowersPreview} ({@code -Ppower=sonic_resonance}): the rings and where they cross, and each of the five keys by each way it can be pressed. */
final class SonicScenes {
    private SonicScenes() {}

    private static final boolean[] BOTH = {false, true};

    private static Scene out(String name, Lens lens, Move move, Press how, int until) {
        return new Scene(name, lens).with(20).at(0, p -> { if (!SonicPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }).at(until, p -> SonicPreviewLink.release(p, move));
    }
    private static LivingEntity actor(int i) { return (LivingEntity) ACTORS.get(i); }
    private static void one(ServerPlayer p) { foe(p, 0, 2.6, false); }
    private static void far(ServerPlayer p) { foe(p, 0, 7, false); }
    private static void three(ServerPlayer p) { foe(p, 0, 5, false); foe(p, 2.2, 6, false); foe(p, -2, 6.6, false); }
    private static void hunting(ServerPlayer p) { three(p); for (var e : ACTORS) if (e instanceof Mob m) m.setTarget(p); }
    /** Two of them, up already: three blocks each side of whoever's five ahead. */
    private static void pair(ServerPlayer p) { SonicPreviewLink.sing(p, -3.4, 5); SonicPreviewLink.sing(p, 3.4, 5); }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> { FightingStyles.dodge(p, way); Press.dodge(p, actor(0)); }; }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static int when(boolean night) { return night ? NIGHT : NOON; }
    private static String dark(boolean night) { return night ? "-night" : ""; }

    static List<Scene> all() {
        Move cry = Move.CRY, listen = Move.LISTEN, note = Move.NOTE, wall = Move.WALL, all = Move.CRESCENDO;
        Lens field = Lens.still(-9, 5, 0, 0, .8, 5), high = Lens.still(-7, 9, -3, 0, 0, 6), near = Lens.still(-4.4, 2, 2.6, 0, 1.1, .8), along = Lens.along(-7, 2.6, 4, 0, 1, 2);
        List<Scene> s = new ArrayList<>();
        // The rings, and where two of them are the same place.
        for (boolean night : BOTH) {
            s.add(new Scene("a01-rings" + dark(night), high).time(when(night)).with(20).at(0, SonicScenes::pair).shoot(3, 6, 9, 12, 16, 22, 28, 34));
            s.add(new Scene("a02-crossing" + dark(night), field).time(when(night)).with(20).set(p -> foe(p, 0, 5, false)).at(0, SonicScenes::pair).shoot(3, 6, 8, 9, 10, 12, 15, 20));
            s.add(new Scene("a03-close" + dark(night), Lens.still(-3, 1.9, 3, 0, 1, 5)).time(when(night)).with(20).set(p -> foe(p, 0, 5, false)).at(0, SonicScenes::pair).shoot(5, 7, 8, 9, 10, 11, 13));
        }
        s.add(new Scene("a04-first", FIRST).hud().with(20).set(p -> foe(p, 0, 5, false)).at(0, SonicScenes::pair).shoot(4, 8, 10, 14, 26));
        s.add(new Scene("a05-hill", field).with(20).set(p -> { for (int x = -6; x <= 6; x++) for (int z = 7; z < 13; z++) for (int y = 0; y < (z - 5) / 2; y++) block(p, x, y, z, Blocks.GRASS_BLOCK.defaultBlockState()); }).at(0, SonicScenes::pair).shoot(8, 14, 20, 26));
        Note.Kind[] kinds = {Note.Kind.SUNG, Note.Kind.HUM, Note.Kind.CHORD, Note.Kind.BELL, Note.Kind.STUCK};
        for (boolean night : BOTH) s.add(new Scene("a06-kinds" + dark(night), Lens.still(0, 3.4, -1, 0, 1, 5)).time(when(night)).with(20).at(0, p -> { SonicPreviewLink.kind(p, Note.Kind.SUNG, -3, 1, 5); SonicPreviewLink.kind(p, Note.Kind.HUM, -1, 1, 5); SonicPreviewLink.kind(p, Note.Kind.CHORD, 1, 1, 5); SonicPreviewLink.kind(p, Note.Kind.BELL, 3, 3.6, 5); }).shoot(4, 14, 24));
        s.add(new Scene("a07-shot", field).with(20).set(p -> foe(p, 5, 11, false)).at(0, SonicScenes::pair).at(3, p -> arrow(p, 0, 11)).shoot(6, 8, 9, 10, 12, 16));
        s.add(new Scene("a08-glass", field).with(20).set(p -> { for (int x = -1; x <= 1; x++) for (int y = 0; y < 2; y++) block(p, x, y, 5, Blocks.GLASS.defaultBlockState()); }).at(0, SonicScenes::pair).shoot(6, 8, 9, 10, 12));
        // Canary Cry.
        for (boolean night : BOTH) s.add(out("b01-cry" + dark(night), SIDE, cry, Press.TAP, 1).time(when(night)).set(SonicScenes::far).shoot(1, 2, 3, 4, 6, 9, 12, 18));
        for (boolean night : BOTH) s.add(out("b02-scream" + dark(night), field, cry, Press.TAP, 50).time(when(night)).set(SonicScenes::three).at(0, p -> SonicPreviewLink.sing(p, 0, 8)).shoot(10, 16, 24, 36, 48, 56));
        s.add(out("b03-down", WIDE, cry, Press.AIR, 1).at(-6, hop(.7)).shoot(1, 2, 4, 7, 11, 16));
        s.add(out("b04-ahead", along, cry, Press.SPRINT, 1).set(p -> foe(p, .4, 12, false)).run(-8, 20).shoot(1, 3, 6, 10, 16));
        for (boolean night : BOTH) s.add(out("b05-hum" + dark(night), field, cry, Press.SNEAK, 1).time(when(night)).set(p -> { hunting(p); for (var e : ACTORS) ((Mob) e).setNoAi(false); look(p, 3, .2, 9); }).shoot(1, 6, 14, 30, 60));
        s.add(out("b06-face", near, cry, Press.DODGE, 1).set(SonicScenes::one).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 2, 3, 5, 8, 14, 24));
        s.add(out("b07-cry-first", FIRST, cry, Press.TAP, 1).hud().set(SonicScenes::far).shoot(1, 2, 3, 5, 8, 12));
        s.add(out("b08-scream-first", FIRST, cry, Press.TAP, 40).hud().set(SonicScenes::three).shoot(10, 20, 34, 44));
        // Listen.
        for (boolean night : BOTH) s.add(out("c01-listen" + dark(night), near, listen, Press.TAP, 1).time(when(night)).set(SonicScenes::hunting).shoot(1, 4, 8, 14, 22));
        s.add(out("c02-listen-first", FIRST, listen, Press.TAP, 40).hud().set(p -> { hunting(p); for (int x = -4; x <= 4; x++) for (int y = 0; y < 3; y++) block(p, x, y, 4, Blocks.STONE_BRICKS.defaultBlockState()); }).shoot(4, 14, 30));
        s.add(out("c03-ore-first", FIRST, listen, Press.TAP, 60).hud().time(NIGHT).set(p -> { for (int i = -2; i <= 2; i++) block(p, i * 2, 0, 6 + (i & 1), (i % 2 == 0 ? Blocks.DIAMOND_ORE : Blocks.GOLD_ORE).defaultBlockState()); }).at(6, p -> SonicPreviewLink.sing(p, 0, 3)).shoot(14, 20, 30, 44));
        s.add(out("c04-below", WIDE, listen, Press.AIR, 1).set(SonicScenes::three).at(-6, hop(1)).shoot(1, 5, 10, 16));
        s.add(out("c05-soft", along, listen, Press.SPRINT, 1).run(-8, 30).shoot(1, 5, 10, 18, 26));
        s.add(out("c06-next", near, listen, Press.DODGE, 1).set(SonicScenes::one).at(-3, step(FightingStyles.Dodge.LEFT)).at(14, p -> { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack(actor(0)), 4); }).shoot(1, 6, 14, 15, 17, 21));
        // Resonant Note.
        s.add(out("d01-put", SIDE, note, Press.TAP, 1).set(p -> look(p, 0, .1, 6)).shoot(1, 3, 6, 10, 16, 24));
        for (boolean night : BOTH) s.add(out("d02-in" + dark(night), field, note, Press.TAP, 1).time(when(night)).set(p -> { foe(p, 2, 6.4, false); foe(p, -2.2, 5, false); look(p, 0, 1, 6); }).at(-14, p -> SonicPreviewLink.sing(p, 0, 6)).shoot(2, 6, 12, 20, 28));
        s.add(out("d03-up", field, note, Press.TAP, 20).set(p -> { three(p); look(p, 0, 1, 6); }).at(-6, p -> SonicPreviewLink.sing(p, 0, 6)).shoot(6, 12, 20, 30, 50));
        s.add(out("d04-bell", WIDE, note, Press.AIR, 1).set(SonicScenes::three).at(-7, hop(1.1)).shoot(1, 5, 10, 16, 24, 34));
        s.add(out("d05-shoulder", along, note, Press.SPRINT, 1).at(-4, p -> SonicPreviewLink.sing(p, 1, 2)).run(-8, 30).shoot(1, 5, 10, 18, 26));
        s.add(out("d06-chord", field, note, Press.SNEAK, 1).set(p -> { foe(p, EntityType.VILLAGER, 2, 6, false); foe(p, EntityType.VILLAGER, -2, 5, false); for (var e : ACTORS) ((LivingEntity) e).setHealth(8); look(p, 0, .3, 6); }).shoot(1, 5, 9, 14, 24));
        s.add(out("d07-held", near, note, Press.DODGE, 1).set(SonicScenes::one).at(-3, step(FightingStyles.Dodge.RIGHT)).shoot(1, 2, 4, 7, 12, 18));
        s.add(out("d08-in-first", FIRST, note, Press.TAP, 1).hud().set(p -> look(p, 0, 1, 6)).at(-10, p -> SonicPreviewLink.sing(p, 0, 6)).shoot(1, 3, 6, 10, 18));
        // The Wall of Sound.
        for (boolean night : BOTH) s.add(out("e01-wall" + dark(night), near, wall, Press.TAP, 1).time(when(night)).set(p -> foe(p, 0, 9, false)).at(8, p -> arrow(p, 0, 9)).shoot(1, 3, 6, 10, 13, 16, 20, 30));
        s.add(out("e02-roll", field, wall, Press.TAP, 1).set(SonicScenes::three).at(12, SonicPreviewLink::again).shoot(8, 13, 15, 18, 22, 26, 30));
        s.add(out("e03-ahead", along, wall, Press.SPRINT, 1).set(p -> foe(p, .4, 10, false)).run(-8, 20).shoot(1, 5, 10, 16, 24));
        s.add(out("e04-floor", WIDE, wall, Press.AIR, 1).at(-7, hop(1.1)).shoot(1, 4, 9, 16, 30));
        for (boolean night : BOTH) s.add(out("e05-quiet" + dark(night), near, wall, Press.SNEAK, 1).time(when(night)).set(p -> { foe(p, 0, 8, false); ((Mob) actor(0)).setTarget(p); }).shoot(2, 8, 16, 30));
        s.add(out("e06-blow", near, wall, Press.DODGE, 1).set(p -> foe(p, 0, 2.2, false)).at(-3, step(FightingStyles.Dodge.LEFT)).at(6, p -> { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack(actor(0)), 6); }).shoot(1, 3, 6, 7, 8, 10, 14));
        s.add(out("e07-wall-first", FIRST, wall, Press.TAP, 1).hud().set(p -> foe(p, 0, 9, false)).at(8, p -> arrow(p, 0, 9)).shoot(1, 4, 12, 15, 20));
        // Crescendo.
        Consumer<ServerPlayer> notes = p -> { SonicPreviewLink.sing(p, -5, 5); SonicPreviewLink.sing(p, 5, 6); SonicPreviewLink.sing(p, 0, 10); };
        for (boolean night : BOTH) s.add(out("f01-all" + dark(night), high, all, Press.TAP, 1).time(when(night)).set(SonicScenes::three).at(-6, notes).shoot(1, 3, 5, 7, 9, 12, 16));
        for (boolean night : BOTH) s.add(out("f02-meets" + dark(night), high, all, Press.TAP, 40).time(when(night)).set(p -> { three(p); look(p, 0, .6, 6); }).at(-6, notes).shoot(12, 26, 38, 42, 44, 46, 48, 50, 54, 60));
        s.add(out("f03-slam", WIDE, all, Press.AIR, 1).set(SonicScenes::three).at(-9, notes).at(-7, hop(1.1)).shoot(1, 4, 6, 8, 10, 13, 18));
        s.add(out("f04-ride", along, all, Press.SPRINT, 1).set(p -> { foe(p, .5, 8, false); foe(p, -.4, 12, false); }).at(-9, notes).run(-8, 2).shoot(1, 4, 7, 10, 14, 20));
        for (boolean night : BOTH) s.add(out("f05-stop" + dark(night), high, all, Press.SNEAK, 1).time(when(night)).set(SonicScenes::three).at(-9, notes).shoot(1, 4, 10, 24, 44, 50));
        s.add(out("f06-through", near, all, Press.DODGE, 1).set(SonicScenes::one).at(-9, notes).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 2, 3, 5, 8, 12));
        s.add(out("f07-meets-first", FIRST, all, Press.TAP, 40).hud().set(p -> { three(p); look(p, 0, .6, 6); }).at(-6, notes).shoot(10, 24, 38, 42, 45, 48, 52));
        // Encore, and what comes after.
        for (boolean night : BOTH) s.add(new Scene("g01-encore" + dark(night), high).time(when(night)).with(20).set(SonicScenes::three).at(-6, p -> { notes.accept(p); SonicPreviewLink.sing(p, -3, 9); SonicPreviewLink.sing(p, 3, 2); SonicPreviewLink.sing(p, -4, 1); }).at(0, SonicPreviewLink::surge).at(60, SonicPreviewLink::surgeEnds).shoot(3, 10, 20, 40, 64, 80));
        s.add(new Scene("g02-encore-first", FIRST).hud().with(20).set(SonicScenes::three).at(-6, notes).at(0, SonicPreviewLink::surge).at(40, SonicPreviewLink::surgeEnds).shoot(6, 24, 38, 46, 60));
        s.add(new Scene("g03-hoarse", near).with(20).at(0, SonicPreviewLink::surge).at(8, SonicPreviewLink::surgeEnds).shoot(10, 14, 20, 30));
        // What the tree adds.
        s.add(node("h01-shriek", SIDE, 20, "sonic_resonance_0_1").set(SonicScenes::far).shoot(1, 2, 3, 5, 8));
        s.add(node("h02-howl", field, 20, "sonic_resonance_1_1").set(SonicScenes::hunting).shoot(1, 4, 8, 14, 22));
        s.add(node("h03-guard", near, 20, "sonic_resonance_2_1").set(p -> foe(p, 0, 9, false)).at(8, p -> arrow(p, 0, 8)).shoot(4, 10, 14, 17, 22, 40));
        s.add(node("h04-counterpoint", near, 20, "sonic_resonance_counterpoint").set(SonicScenes::one).at(10, p -> { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack(actor(0)), 6); }).shoot(4, 9, 11, 13, 17, 24));
        s.add(node("h05-slapback", field, 20, "sonic_resonance_slapback").set(p -> { for (int z = 2; z < 12; z++) for (int y = 0; y < 4; y++) block(p, 5, y, z, Blocks.STONE_BRICKS.defaultBlockState()); foe(p, 1, 9, false); look(p, 5, 1.6, 5); }).shoot(1, 2, 3, 4, 6, 9));
        s.add(node("h06-quiet", field, 20, "sonic_resonance_quiet_zone").set(SonicScenes::hunting).shoot(2, 10, 24, 60));
        s.add(node("h07-map-first", FIRST, 20, "sonic_resonance_echo_map").hud().time(NIGHT).set(p -> { for (int i = -2; i <= 2; i++) block(p, i * 2, 0, 7, Blocks.DIAMOND_ORE.defaultBlockState()); }).shoot(3, 12, 24));
        for (boolean night : BOTH) s.add(node("h08-standing" + dark(night), field, 20, "sonic_resonance_standing_wave").time(when(night)).set(p -> { three(p); look(p, 0, 0, 6); }).at(2, p -> { SonicPreviewLink.sing(p, -4, 6); SonicPreviewLink.sing(p, 4, 6); }).shoot(4, 14, 24, 40, 60, 80, 98, 102, 106));
        s.add(out("h09-round", near, wall, Press.TAP, 1).with(20, "sonic_resonance_in_the_round").set(SonicScenes::three).shoot(2, 8, 20));
        s.add(out("h10-braced", SIDE, cry, Press.TAP, 1).with(20, "sonic_resonance_0_0").set(SonicScenes::far).at(-1, SonicPreviewLink::crouched).shoot(1, 2, 4, 8, 14));
        s.add(out("h11-duet", field, cry, Press.TAP, 1).with(20, "sonic_resonance_duet").set(SonicScenes::far).shoot(1, 4, 8, 10, 14));
        for (String name : new String[] {"resonance_cascade", "silence_dome", "battle_hymn"}) s.add(new Scene("i-" + name, WIDE).with(20).set(p -> { if (name.equals("battle_hymn")) { foe(p, EntityType.VILLAGER, 2, 2, false); foe(p, EntityType.VILLAGER, -2.4, 3, false); foe(p, EntityType.VILLAGER, -2.6, 4.6, false); } else three(p); }).at(0, p -> ultimate(p, name)).shoot(3, 10, 18, 26, 40, 56, 66, 76, 83, 86, 96, 110));
        // Fighting.
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT));
        Scene first = new Scene("j04-style-first", FIRST).hud().with(20).set(SonicScenes::one);
        for (int n = 0; n < 3; n++) first.at(n * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        int d = 5;
        for (FightingStyles.Dodge way : FightingStyles.Dodge.values()) s.add(new Scene("j0" + d++ + "-small-" + way.name().toLowerCase(java.util.Locale.ROOT), near).with(20).set(SonicScenes::one).at(0, step(way)).shoot(1, 4, 7, 11));
        for (boolean night : BOTH) s.add(new Scene("k01-awakens" + dark(night), Lens.still(-3.4, 1.9, 5.2, 0, 1.5, 0)).time(when(night)).at(0, NewPowersPreview::awakens).shoot(4, 16, 27, 34, 41, 52, 68));
        return s;
    }
}
