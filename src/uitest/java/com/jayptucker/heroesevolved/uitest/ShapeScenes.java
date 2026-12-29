package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Move;
import com.jayptucker.heroesevolved.shapeshift.ShapePreviewLink;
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

/** Shapeshifting's scenes for {@link NewPowersPreview} ({@code -Ppower=shapeshifting}): every part there is, and each of the five keys by each way it can be pressed. */
final class ShapeScenes {
    private ShapeScenes() {}

    private static final boolean[] BOTH = {false, true};
    private record Of(String name, Slot slot, EntityType<?> type) {}

    private static Scene out(String name, Lens lens, Move move, Press how, int until) {
        return new Scene(name, lens).with(20).at(0, p -> { if (!ShapePreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }).at(until, p -> ShapePreviewLink.release(p, move));
    }
    private static LivingEntity actor(int i) { return (LivingEntity) ACTORS.get(i); }
    private static void three(ServerPlayer p) { foe(p, 0, 3, false); foe(p, 1.9, 4, false); foe(p, -1.8, 4.4, false); }
    private static void one(ServerPlayer p) { foe(p, 0, 2.8, false); }
    private static void friends(ServerPlayer p, double... at) { for (int i = 0; i < at.length; i += 2) foe(p, EntityType.VILLAGER, at[i], at[i + 1], false); }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> { FightingStyles.dodge(p, way); Press.dodge(p, actor(0)); }; }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static Consumer<ServerPlayer> on(Slot slot, EntityType<?> type) { return p -> ShapePreviewLink.on(p, slot, type); }
    private static Consumer<ServerPlayer> wear(Slot slot, EntityType<?> type) { return p -> ShapePreviewLink.wear(p, slot, type, 400); }
    private static void down(ServerPlayer p) { p.setXRot(24); }
    private static int when(boolean night) { return night ? NIGHT : NOON; }

    static List<Scene> all() {
        Move morph = Move.MORPH, arm = Move.ARM, legs = Move.LEGS, hide = Move.HIDE, head = Move.HEAD;
        Lens tall = Lens.still(-15, 6, 4, 0, 4, 2), field = Lens.still(-9, 4.5, 0, 0, 1.2, 4), near = Lens.still(-4.4, 2, 2.6, 0, 1.1, .8), front = Lens.still(1.6, 1.9, 3.6, 0, 1, 0), back = Lens.still(-1.8, 2.1, -3.4, 0, 1, 0), along = Lens.along(-6, 2.2, 3, 0, 1, 2);
        List<Scene> s = new ArrayList<>();
        // Every part, from front and back, and in their own view.
        List<Of> parts = List.of(new Of("golem", Slot.ARM, EntityType.IRON_GOLEM), new Of("wolf", Slot.ARM, EntityType.WOLF), new Of("squid", Slot.ARM, EntityType.SQUID), new Of("horse", Slot.LEGS, EntityType.HORSE), new Of("rabbit", Slot.LEGS, EntityType.RABBIT),
                new Of("cat", Slot.LEGS, EntityType.CAT), new Of("spider", Slot.LEGS, EntityType.SPIDER), new Of("turtle", Slot.HIDE, EntityType.TURTLE), new Of("puffer", Slot.HIDE, EntityType.PUFFERFISH), new Of("slime", Slot.HIDE, EntityType.SLIME),
                new Of("jaws", Slot.HEAD, EntityType.WOLF), new Of("goat", Slot.HEAD, EntityType.GOAT), new Of("cow", Slot.HEAD, EntityType.COW), new Of("bat", Slot.HEAD, EntityType.BAT), new Of("bunny", Slot.HEAD, EntityType.RABBIT));
        int i = 1;
        for (Of o : parts) { for (boolean behind : BOTH) s.add(new Scene(String.format("a%02d-%s%s", i, o.name, behind ? "-back" : ""), behind ? back : front).with(20).at(0, wear(o.slot, o.type)).shoot(behind ? new int[] {24} : new int[] {4, 24})); i++; }
        Consumer<ServerPlayer> each = p -> { ShapePreviewLink.wear(p, Slot.ARM, EntityType.IRON_GOLEM, 400); ShapePreviewLink.wear(p, Slot.LEGS, EntityType.HORSE, 400); ShapePreviewLink.wear(p, Slot.HIDE, EntityType.TURTLE, 400); ShapePreviewLink.wear(p, Slot.HEAD, EntityType.WOLF, 400); };
        for (boolean night : BOTH) s.add(new Scene(night ? "a17-each-night" : "a16-each", front).time(when(night)).with(20).at(0, each).shoot(26));
        for (Of o : parts.subList(0, 3)) s.add(new Scene("a18-first-" + o.name, FIRST).hud().with(20).at(0, wear(o.slot, o.type)).shoot(5, 24));
        // Morph.
        for (boolean night : BOTH) s.add(out(night ? "b02-morph-night" : "b01-morph", near, morph, Press.TAP, 40).time(when(night)).set(p -> foe(p, EntityType.WOLF, 0, 2.6, false)).at(-1, ShapeScenes::down).shoot(1, 8, 18, 28, 36, 50));
        s.add(out("b03-fly", tall, morph, Press.AIR, 1).at(-12, on(Slot.HEAD, EntityType.PARROT)).at(-9, hop(1.4)).shoot(1, 5, 10, 20, 34));
        s.add(out("b04-reflect", near, morph, Press.DODGE, 1).set(ShapeScenes::one).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 4, 8, 16, 30));
        // Arm.
        EntityType<?>[] whose = {EntityType.IRON_GOLEM, EntityType.WOLF, EntityType.SQUID};
        for (EntityType<?> t : whose) for (boolean night : BOTH) s.add(out("c0" + (java.util.Arrays.asList(whose).indexOf(t) + 1) + "-arm-" + t.toShortString() + (night ? "-night" : ""), near, arm, Press.TAP, 1).time(when(night)).set(p -> foe(p, 0, t == EntityType.SQUID ? 6 : 2.8, false)).at(-4, on(Slot.ARM, t)).shoot(1, 2, 3, 4, 5, 7, 10, 14));
        s.add(out("c04-backhand", field, arm, Press.SPRINT, 1).set(ShapeScenes::three).at(-4, on(Slot.ARM, EntityType.IRON_GOLEM)).run(-8, 6).shoot(1, 3, 5, 7, 9, 12));
        s.add(out("c05-over", near, arm, Press.DODGE, 1).set(ShapeScenes::one).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 3, 5, 7, 10, 14));
        s.add(out("c06-door", near, arm, Press.SNEAK, 1).set(p -> { var door = Blocks.IRON_DOOR.defaultBlockState(); block(p, 0, 0, 3, door); block(p, 0, 1, 3, door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)); look(p, 0, 1, 3.3); }).shoot(1, 3, 5, 7, 12));
        s.add(out("c07-keep", near, arm, Press.TAP, 60).at(-4, on(Slot.ARM, EntityType.IRON_GOLEM)).shoot(8, 20, 60));
        for (EntityType<?> t : whose) s.add(out("c1" + java.util.Arrays.asList(whose).indexOf(t) + "-arm-first-" + t.toShortString(), FIRST, arm, Press.TAP, 1).hud().set(p -> foe(p, 0, t == EntityType.SQUID ? 6 : 2.8, false)).at(-4, on(Slot.ARM, t)).shoot(1, 2, 3, 4, 5, 7, 10, 14));
        // Legs.
        for (boolean night : BOTH) s.add(out(night ? "d02-leap-night" : "d01-leap", WIDE, legs, Press.TAP, 1).time(when(night)).set(p -> foe(p, 0, 8, false)).shoot(1, 4, 7, 10, 13, 17, 22));
        s.add(out("d03-cat", tall, legs, Press.AIR, 1).at(-12, hop(1.6)).shoot(1, 5, 10, 16, 24));
        s.add(out("d04-gallop", along, legs, Press.SPRINT, 40).set(p -> foe(p, .3, 12, false)).at(-10, on(Slot.LEGS, EntityType.HORSE)).run(-8, 40).shoot(1, 5, 9, 13, 17, 24));
        s.add(out("d05-paws", near, legs, Press.SNEAK, 1).shoot(1, 6, 14));
        s.add(out("d06-kick", near, legs, Press.DODGE, 1).set(ShapeScenes::one).at(-10, on(Slot.LEGS, EntityType.HORSE)).at(-3, step(FightingStyles.Dodge.LEFT)).at(-1, p -> { Vec3 v = p.position().subtract(p.getLookAngle().multiply(2, 0, 2)); actor(0).teleportTo(v.x, v.y, v.z); }).shoot(1, 3, 5, 7, 10, 14));
        s.add(out("d07-leap-first", FIRST, legs, Press.TAP, 1).hud().set(p -> foe(p, 0, 8, false)).shoot(1, 4, 8, 12, 16));
        // Hide.
        for (boolean night : BOTH) s.add(out(night ? "e02-shut-night" : "e01-shut", near, hide, Press.TAP, 1).time(when(night)).set(ShapeScenes::one).at(8, p -> { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack(actor(0)), 6); }).shoot(1, 3, 6, 9, 11, 14, 20, 28));
        s.add(out("e03-bounce", WIDE, hide, Press.AIR, 1).set(ShapeScenes::three).at(-10, on(Slot.HIDE, EntityType.SLIME)).at(-14, hop(1.5)).shoot(1, 6, 12, 18, 24, 32));
        s.add(out("e04-through", along, hide, Press.SPRINT, 1).set(p -> { foe(p, 0, 6, false); foe(p, .6, 9, false); }).at(-10, on(Slot.HIDE, EntityType.PUFFERFISH)).run(-8, 2).shoot(1, 4, 7, 10, 14));
        s.add(out("e05-ground", near, hide, Press.SNEAK, 1).shoot(2, 8, 20, 60));
        s.add(out("e06-behind", field, hide, Press.DODGE, 1).set(ShapeScenes::one).at(-3, step(FightingStyles.Dodge.RIGHT)).shoot(1, 3, 6, 10, 16));
        s.add(out("e07-shut-first", FIRST, hide, Press.TAP, 1).hud().set(ShapeScenes::one).shoot(1, 4, 10, 20, 28));
        // Head.
        EntityType<?>[] heads = {EntityType.WOLF, EntityType.GOAT, EntityType.BAT};
        for (EntityType<?> t : heads) for (boolean night : BOTH) s.add(out("f0" + (java.util.Arrays.asList(heads).indexOf(t) + 1) + "-head-" + t.toShortString() + (night ? "-night" : ""), t == EntityType.BAT ? field : near, head, Press.TAP, 1).time(when(night)).set(t == EntityType.BAT ? ShapeScenes::three : ShapeScenes::one).at(-4, on(Slot.HEAD, t)).shoot(1, 2, 3, 4, 5, 7, 10, 14));
        s.add(out("f04-dive", tall, head, Press.AIR, 1).set(ShapeScenes::three).at(-12, hop(1.6)).shoot(1, 4, 7, 10, 13, 17));
        s.add(out("f05-ram", along, head, Press.SPRINT, 1).set(p -> foe(p, 0, 9, false)).run(-8, 2).shoot(1, 4, 7, 10, 14, 18));
        s.add(out("f06-voice", field, head, Press.SNEAK, 1).set(p -> { foe(p, EntityType.GOAT, 3, 6, false); foe(p, EntityType.GOAT, -3, 7, false); }).shoot(1, 4, 8, 14));
        s.add(out("f07-fright", field, head, Press.DODGE, 1).set(ShapeScenes::three).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 5, 12, 22, 30));
        s.add(out("f08-bite-first", FIRST, head, Press.TAP, 1).hud().set(ShapeScenes::one).at(-4, on(Slot.HEAD, EntityType.WOLF)).shoot(1, 3, 5, 9, 14));
        // Menagerie, and what comes after.
        for (boolean night : BOTH) s.add(new Scene(night ? "g02-menagerie-night" : "g01-menagerie", FRONT).time(when(night)).with(20).at(0, ShapePreviewLink::surge).at(60, ShapePreviewLink::surgeEnds).shoot(3, 10, 40, 64, 80, 110));
        s.add(new Scene("g03-menagerie-first", FIRST).hud().with(20).at(0, ShapePreviewLink::surge).at(40, ShapePreviewLink::surgeEnds).shoot(6, 30, 50));
        // What the tree adds.
        s.add(node("h01-feral", near, 20, "shapeshifting_feral_hand").set(ShapeScenes::one).shoot(1, 3, 5, 9, 14));
        s.add(node("h02-apex", Lens.still(-7, 3, 6, 0, 1.8, 0), 20, "shapeshifting_apex_form").set(ShapeScenes::three).shoot(2, 6, 12, 24, 50));
        s.add(node("h03-shed", near, 20, "shapeshifting_shed").set(ShapeScenes::one).shoot(1, 4, 8, 16));
        s.add(node("h04-face", near, 20, "shapeshifting_2_1").set(p -> { foe(p, EntityType.WOLF, 0, 2, false); look(p, 0, .4, 2); }).shoot(1, 6, 14, 30));
        s.add(node("h05-double", field, 20, "shapeshifting_doppelganger").set(p -> foe(p, 0, 8, false)).shoot(1, 8, 20, 40));
        s.add(new Scene("h06-lend", near).with(20).set(p -> friends(p, 0, 3)).at(0, p -> ShapePreviewLink.lend(p, actor(0))).shoot(1, 4, 7, 9, 12));
        s.add(node("h07-peck", field, 20, "shapeshifting_pecking_order").set(p -> foe(p, 0, 6, false)).shoot(1, 5, 10, 16, 30));
        s.add(out("h08-hedgehog", along, hide, Press.TAP, 1).with(20, "shapeshifting_hedgehog").set(p -> { foe(p, 0, 8, false); foe(p, .5, 11, false); }).run(-8, 4).shoot(1, 6, 12, 18, 26));
        s.add(new Scene("h09-wings", tall).with(20).at(-8, hop(1.6)).at(0, p -> ShapePreviewLink.wings(p, 120)).shoot(4, 12, 24));
        for (String name : new String[] {"many_hands", "plate_mail", "masquerade"}) s.add(new Scene("i-" + name, WIDE).with(20).set(p -> { three(p); if (name.equals("masquerade")) friends(p, 3, 1, -3, 1); }).at(0, p -> ultimate(p, "shapeshifting_" + name)).shoot(3, 10, 18, 26, 40, 56, 66, 76, 84, 96, 110));
        // With a friend.
        for (boolean night : BOTH) s.add(new Scene(night ? "k02-dragon-night" : "k01-dragon", field).time(when(night)).with(20).set(p -> { foe(p, 0, 6, false); foe(p, 1.2, 8, false); }).at(0, ShapePreviewLink::dragon).shoot(4, 9, 16, 30, 50, 80, 108));
        s.add(new Scene("k03-dragon-front", Lens.still(2.6, 2.6, 5, 0, 2, 0)).with(20).at(0, ShapePreviewLink::dragon).shoot(9, 26));
        s.add(new Scene("k04-dragon-first", FIRST).hud().with(20).set(p -> foe(p, 0, 7, false)).at(0, ShapePreviewLink::dragon).shoot(6, 20, 40));
        s.add(new Scene("k05-fish", near).with(20).at(0, p -> ShapePreviewLink.fish(p, 60)).at(2, hop(.9)).shoot(8, 14));
        // Fighting.
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT)); s.add(strikes("j03-style-worn", NOON).at(-2, each));
        Scene first = new Scene("j04-style-first", FIRST).hud().with(20).set(ShapeScenes::one);
        for (int n = 0; n < 3; n++) first.at(n * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        int d = 5;
        for (FightingStyles.Dodge way : FightingStyles.Dodge.values()) s.add(new Scene("j0" + d++ + "-small-" + way.name().toLowerCase(java.util.Locale.ROOT), near).with(20).set(ShapeScenes::one).at(0, step(way)).shoot(1, 4, 7, 11));
        return s;
    }
}
