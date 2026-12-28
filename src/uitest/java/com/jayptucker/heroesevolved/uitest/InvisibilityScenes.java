package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.invisibility.ForceMoves.Move;
import com.jayptucker.heroesevolved.invisibility.ForcePreviewLink;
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

/** Invisibility's scenes for {@link NewPowersPreview} ({@code -Ppower=invisibility}): each of the five moves by each way it can be pressed, clear and found. */
final class InvisibilityScenes {
    private InvisibilityScenes() {}

    private static final boolean[] BOTH = {false, true};

    private static Scene out(String name, Lens lens, Move move, Press how, int until) {
        return new Scene(name, lens).with(20).at(0, p -> { if (!ForcePreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }).at(until, p -> ForcePreviewLink.release(p, move));
    }
    private static LivingEntity actor(int i) { return (LivingEntity) ACTORS.get(i); }
    private static void cross(ServerPlayer p) { for (var e : ACTORS) if (e instanceof Mob m) m.setTarget(p); }
    private static void three(ServerPlayer p) { foe(p, 0, 5, false); foe(p, 1.9, 6, false); foe(p, -1.8, 6.4, false); cross(p); }
    private static void one(ServerPlayer p) { foe(p, 0, 2.6, false); cross(p); }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> { FightingStyles.dodge(p, way); Press.dodge(p, actor(0)); }; }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static Consumer<ServerPlayer> hit(double hard, double across, double up) { return p -> ForcePreviewLink.hit(p, actor(0), hard, across, up); }
    private static int when(boolean night) { return night ? NIGHT : NOON; }

    static List<Scene> all() {
        Move fade = Move.FADE, lens = Move.LENS, push = Move.PUSH, bubble = Move.BUBBLE, nova = Move.NOVA;
        Lens tall = Lens.still(-15, 6, 4, 0, 4, 2), field = Lens.still(-9, 4.5, 0, 0, 1.2, 4), near = Lens.still(-4.4, 2, 2.6, 0, 1.1, .8), ahead = Lens.still(4, 2.6, -3.4, 0, 1.2, 4);
        List<Scene> s = new ArrayList<>();
        // The panes they've got left, at each size; then found, cracked and broken.
        for (boolean night : BOTH) for (int level : new int[] {1, 10, 20}) s.add(new Scene("a01-left-" + level + (night ? "-night" : ""), CLOSE).time(when(night)).with(level).shoot(12));
        s.add(new Scene("a02-hud", BACK).hud().with(20).at(0, p -> ForcePreviewLink.pane(p, 0, 3, 2.4, 2.3)).shoot(12));
        for (boolean night : BOTH) s.add(new Scene(night ? "a04-found-night" : "a03-found", ahead).time(when(night)).with(20).set(InvisibilityScenes::three).at(0, p -> ForcePreviewLink.pane(p, 0, 3, 2.4, 2.3))
                .at(10, hit(8, -.5, .3)).at(18, hit(12, .6, -.4)).at(26, hit(40, .1, .5)).at(40, hit(5, 0, 0)).shoot(8, 12, 20, 30, 38, 42, 46));
        s.add(new Scene("a05-first", FIRST).hud().with(20).set(InvisibilityScenes::three).at(0, p -> ForcePreviewLink.pane(p, 0, 3, 2.4, 2.3)).at(10, hit(14, .3, .2)).shoot(8, 14));
        // Fade.
        for (boolean night : BOTH) s.add(out(night ? "b02-fade-night" : "b01-fade", CLOSE, fade, Press.TAP, 1).time(when(night)).shoot(1, 3, 5, 8, 14, 30));
        s.add(new Scene("b03-shown", CLOSE).with(20).at(0, p -> ForcePreviewLink.press(p, fade, Press.TAP)).at(1, p -> ForcePreviewLink.release(p, fade)).at(12, p -> ForcePreviewLink.find(p, 30)).at(24, p -> ForcePreviewLink.find(p, 40)).at(36, p -> ForcePreviewLink.find(p, 60)).shoot(10, 16, 28, 38, 42));
        s.add(out("b04-smear", Lens.along(-5, 2, 2, 0, 1.1, 0), fade, Press.SPRINT, 1).run(-8, 20).shoot(1, 4, 10, 18));
        s.add(out("b05-hide", near, fade, Press.SNEAK, 1).set(p -> { block(p, 0, 0, 2, Blocks.CHEST.defaultBlockState()); look(p, 0, .4, 2); }).shoot(1, 5, 12));
        s.add(out("b06-where-you-were", near, fade, Press.DODGE, 1).set(InvisibilityScenes::one).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 5, 12));
        s.add(out("b07-fade-first", FIRST, fade, Press.TAP, 1).hud().shoot(1, 4, 8, 20));
        // Lens Shield.
        for (boolean night : BOTH) s.add(out(night ? "c02-hold-night" : "c01-hold", SIDE, lens, Press.TAP, 60).time(when(night)).set(InvisibilityScenes::three).at(20, hit(9, -.3, .3)).at(30, hit(9, .4, -.2)).shoot(2, 6, 16, 22, 32, 44));
        s.add(out("c03-left", near, lens, Press.TAP, 2).set(InvisibilityScenes::three).shoot(1, 4, 12));
        s.add(out("c04-step", tall, lens, Press.AIR, 1).at(-9, hop(1.2)).shoot(1, 4, 9));
        s.add(out("c05-bridge", Lens.still(-14, 6, 6, 0, 2, 8), lens, Press.AIR, 20).at(-9, hop(1.2)).shoot(6, 12, 24, 40));
        s.add(out("c06-run", Lens.along(-6, 2.2, 3, 0, 1, 2), lens, Press.SPRINT, 24).set(p -> { foe(p, .5, 6, false); foe(p, -.8, 9, false); }).run(-8, 26).shoot(2, 6, 10, 16, 24));
        for (boolean night : BOTH) s.add(out(night ? "c08-wall-night" : "c07-wall", field, lens, Press.SNEAK, 1).time(when(night)).set(p -> { foe(p, 0, 9, false); look(p, 0, 0, 5); }).at(14, hit(20, -1.4, .4)).at(20, hit(16, 1.6, -.6)).shoot(2, 6, 12, 18, 26));
        s.add(out("c09-fist", near, lens, Press.DODGE, 1).set(InvisibilityScenes::one).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 3, 5, 9, 14));
        s.add(out("c10-hold-first", FIRST, lens, Press.TAP, 50).hud().set(InvisibilityScenes::three).at(20, hit(12, -.3, .3)).shoot(3, 8, 18, 24, 40));
        // Force Push.
        for (boolean night : BOTH) s.add(out(night ? "d02-plate-night" : "d01-plate", field, push, Press.TAP, 1).time(when(night)).set(p -> foe(p, 0, 7, false)).shoot(1, 3, 4, 5, 6, 8, 12));
        s.add(out("d03-lift", tall, push, Press.TAP, 60).set(InvisibilityScenes::three).shoot(8, 14, 20, 30, 48));
        s.add(out("d04-stamp", WIDE, push, Press.AIR, 1).set(InvisibilityScenes::one).at(-7, hop(1)).shoot(1, 3, 5, 9, 14));
        s.add(out("d05-shove", field, push, Press.SPRINT, 1).set(InvisibilityScenes::three).run(-8, 2).shoot(1, 3, 6, 9, 12));
        s.add(out("d06-quiet", near, push, Press.SNEAK, 1).set(InvisibilityScenes::one).shoot(1, 5, 10, 16));
        s.add(out("d07-back", near, push, Press.DODGE, 1).set(InvisibilityScenes::one).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10));
        s.add(out("d08-plate-first", FIRST, push, Press.TAP, 1).hud().set(p -> foe(p, 0, 7, false)).shoot(1, 3, 5, 8, 12));
        // Bubble.
        for (boolean night : BOTH) s.add(out(night ? "e02-bubble-night" : "e01-bubble", field, bubble, Press.TAP, 1).time(when(night)).set(p -> foe(p, 0, 5, false)).at(30, ForcePreviewLink::crush).shoot(2, 6, 20, 32, 36, 40, 46));
        s.add(out("e08-fish-tank", field, bubble, Press.TAP, 1).set(p -> foe(p, 0, 5, false)).at(6, ForcePreviewLink::tank).shoot(12, 20, 40));
        s.add(out("e03-bounce", tall, bubble, Press.AIR, 1).set(InvisibilityScenes::one).at(-9, hop(1.4)).shoot(1, 8, 16, 22, 28, 36));
        s.add(out("e04-roll", Lens.along(-7, 3, 2, 0, 1, 2), bubble, Press.SPRINT, 1).set(p -> { foe(p, 0, 7, false); foe(p, .6, 11, false); }).run(-8, 2).shoot(2, 8, 14, 22, 34));
        s.add(out("e05-round-the-fist", near, bubble, Press.DODGE, 1).set(InvisibilityScenes::one).at(-3, step(FightingStyles.Dodge.RIGHT)).shoot(1, 4, 10, 20));
        s.add(out("e06-self", CLOSE, bubble, Press.TAP, 1).set(p -> look(p, 0, 9, 1)).shoot(2, 8, 20));
        s.add(out("e07-bubble-first", FIRST, bubble, Press.TAP, 1).hud().set(p -> foe(p, 0, 5, false)).at(24, ForcePreviewLink::crush).shoot(2, 6, 14, 26, 30, 34));
        // Force Nova.
        for (boolean night : BOTH) s.add(out(night ? "f02-goes-night" : "f01-goes", WIDE, nova, Press.TAP, 1).time(when(night)).set(InvisibilityScenes::three).at(-10, p -> { ForcePreviewLink.pane(p, 0, 4, 2.4, 2.3); ForcePreviewLink.pane(p, 3, 7, 2.4, 2.3); ForcePreviewLink.pane(p, -3, 7, 2.4, 2.3); }).shoot(1, 4, 6, 7, 8, 10, 14, 20));
        s.add(out("f03-weave", WIDE, nova, Press.TAP, 60).set(InvisibilityScenes::three).shoot(4, 9, 14, 20, 28, 50));
        s.add(out("f04-parasol", Lens.still(-13, 11, 4, 0, 10.5, 0), nova, Press.AIR, 1).at(-9, hop(1.5)).shoot(1, 5, 12, 24, 40));
        s.add(out("f05-round", Lens.along(-6, 2.6, 2, 0, 1, 1), nova, Press.SPRINT, 1).set(p -> foe(p, .4, 6, false)).run(-8, 20).shoot(2, 6, 12, 20));
        s.add(out("f06-clear", field, nova, Press.SNEAK, 1).set(InvisibilityScenes::three).at(-14, p -> { ForcePreviewLink.pane(p, 1.6, 3, 2.4, 2.3); ForcePreviewLink.pane(p, -1.6, 3, 2.4, 2.3); }).at(-4, hit(24, .2, .1)).shoot(-1, 2, 5, 10));
        s.add(out("f07-face", near, nova, Press.DODGE, 1).set(InvisibilityScenes::one).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10));
        s.add(out("f08-goes-first", FIRST, nova, Press.TAP, 1).hud().set(InvisibilityScenes::three).at(-10, p -> ForcePreviewLink.pane(p, 0, 4, 2.4, 2.3)).shoot(1, 4, 7, 10, 14));
        // Nobody Here, and what comes after.
        for (boolean night : BOTH) s.add(new Scene(night ? "g02-nobody-night" : "g01-nobody", FRONT).time(when(night)).with(20).at(0, ForcePreviewLink::surge).at(50, ForcePreviewLink::surgeEnds).shoot(6, 30, 54, 70));
        s.add(new Scene("g03-nobody-first", FIRST).hud().with(20).at(0, ForcePreviewLink::surge).at(40, ForcePreviewLink::surgeEnds).shoot(6, 30, 44, 60));
        // What the tree adds.
        s.add(node("h01-disc", Lens.along(-6, 3, 1, 0, 1, 0), 20, "invisibility_pickpocket").shoot(4, 14, 30));
        s.add(node("h02-touch", near, 20, "invisibility_0_1").set(p -> foe(p, net.minecraft.world.entity.EntityType.LLAMA, 0, 3, false)).shoot(4, 14));
        s.add(node("h03-blindfold", field, 20, "invisibility_blindfold").set(InvisibilityScenes::three).shoot(4, 14, 40));
        s.add(node("h04-pinpoint", field, 20, "invisibility_2_1").set(InvisibilityScenes::three).shoot(1, 3, 6, 12));
        s.add(node("h05-mine", field, 20, "invisibility_pressure_mine").set(InvisibilityScenes::three).shoot(3, 8, 14, 18, 24));
        s.add(node("h06-squeeze", field, 20, "invisibility_squeeze").set(InvisibilityScenes::three).shoot(3, 8, 12, 14, 18));
        s.add(node("h07-hush", near, 20, "invisibility_not_a_sound").set(InvisibilityScenes::one).shoot(4, 14, 40));
        s.add(node("h08-edge", field, 20, "invisibility_on_edge").set(InvisibilityScenes::three).at(-10, p -> { ForcePreviewLink.pane(p, 2, 2, 2.4, 2.3); ForcePreviewLink.pane(p, -2, 2, 2.4, 2.3); }).shoot(1, 3, 5, 7, 10));
        s.add(node("h09-bastion", FAR, 20, "invisibility_bastion").set(InvisibilityScenes::three).shoot(6, 20, 60, 118, 124, 130));
        s.add(node("h10-squad", field, 20, "invisibility_smoke_and_mirrors").set(InvisibilityScenes::three).shoot(4, 14));
        s.add(new Scene("h11-umbrella", CLOSE).with(20).at(0, ForcePreviewLink::umbrella).shoot(6, 20));
        for (String name : new String[] {"shadow_strike", "refraction_cloak", "prism_haze"}) s.add(new Scene("i-" + name, WIDE).with(20).set(InvisibilityScenes::three).at(0, p -> ultimate(p, name)).shoot(6, 16, 28, 44, 60, 84, 100));
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT));
        Scene first = new Scene("j03-style-first", FIRST).hud().with(20).set(p -> foe(p, 0, 2.6, false));
        for (int i = 0; i < 3; i++) first.at(i * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        return s;
    }
}
