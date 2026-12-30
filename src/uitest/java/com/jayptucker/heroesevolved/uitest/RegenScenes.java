package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.regeneration.BodyService;
import com.jayptucker.heroesevolved.regeneration.Growth;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Move;
import com.jayptucker.heroesevolved.regeneration.RegenPreviewLink;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;
import static com.jayptucker.heroesevolved.uitest.RemadeScenes.*;

/** Regeneration's scenes for {@link NewPowersPreview} ({@code -Ppower=regeneration}): what grows, and each of the five moves by each way it can be pressed. */
final class RegenScenes {
    private RegenScenes() {}

    private static final boolean[] BOTH = {false, true};

    private static Scene out(String name, Lens lens, Move move, Press how, int until) {
        return new Scene(name, lens).with(20).at(0, p -> { if (!RegenPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }).at(until, p -> RegenPreviewLink.release(p, move));
    }
    private static LivingEntity actor(int i) { return (LivingEntity) ACTORS.get(i); }
    private static void three(ServerPlayer p) { foe(p, 0, 3, false); foe(p, 1.9, 4, false); foe(p, -1.8, 4.4, false); }
    private static void one(ServerPlayer p) { foe(p, 0, 2.6, false); }
    private static void friends(ServerPlayer p, double... at) {
        for (int i = 0; i < at.length; i += 2) { Mob f = foe(p, EntityType.VILLAGER, at[i], at[i + 1], false); f.setHealth(6); }
    }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> { FightingStyles.dodge(p, way); Press.dodge(p, actor(0)); }; }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static Consumer<ServerPlayer> grow(Part part, Growth k) { return p -> RegenPreviewLink.grow(p, part, k); }
    private static int when(boolean night) { return night ? NIGHT : NOON; }

    static List<Scene> all() {
        Move mend = Move.MEND, gift = Move.GIFT, strike = Move.STRIKE, bond = Move.BOND, life = Move.LIFE;
        Lens tall = Lens.still(-15, 6, 4, 0, 4, 2), field = Lens.still(-9, 4.5, 0, 0, 1.2, 4), near = Lens.still(-4.4, 2, 2.6, 0, 1.1, .8), front = Lens.still(1.6, 1.9, 3.6, 0, 1, 0), back = Lens.still(-1.8, 2.1, -3.4, 0, 1, 0);
        List<Scene> s = new ArrayList<>();
        // What grows: a kind at a time all over, one of each, and a wound shutting and shedding.
        for (Growth k : Growth.values()) for (boolean behind : BOTH) s.add(new Scene("a0" + (k.ordinal() + 1) + "-" + k.name().toLowerCase(java.util.Locale.ROOT) + (behind ? "-back" : ""), behind ? back : front).with(20).at(0, p -> RegenPreviewLink.all(p, k)).shoot(26));
        for (boolean night : BOTH) s.add(new Scene("a06-each" + (night ? "-night" : ""), front).time(when(night)).with(20).at(0, RegenPreviewLink::each).shoot(26));
        s.add(new Scene("a07-shuts", front).with(20).at(0, p -> { RegenPreviewLink.open(p, Part.RIGHT_ARM, Growth.PLATE); RegenPreviewLink.open(p, Part.BODY, Growth.CHAR); RegenPreviewLink.open(p, Part.LEFT_LEG, Growth.BONE); }).at(70, RegenPreviewLink::shed).shoot(2, 12, 24, 34, 41, 44, 50, 72, 76));
        s.add(new Scene("a08-first", FIRST).hud().with(20).at(0, p -> RegenPreviewLink.open(p, Part.RIGHT_ARM, Growth.PLATE)).shoot(4, 24, 44, 60));
        int f = 0;
        for (Growth k : new Growth[] {Growth.CHAR, Growth.BONE, Growth.BARBS, Growth.BITTER}) s.add(new Scene("a1" + f++ + "-first-" + k.name().toLowerCase(java.util.Locale.ROOT), FIRST).hud().with(20).at(0, grow(Part.RIGHT_ARM, k)).shoot(12));
        s.add(new Scene("a15-off", front).with(20).at(0, p -> RegenPreviewLink.sever(p, BodyService.Limb.LEFT_ARM)).shoot(2, 20, 60, 100, 160));
        // Rapid Mending.
        for (boolean night : BOTH) s.add(out(night ? "b02-mend-night" : "b01-mend", near, mend, Press.TAP, 50).time(when(night)).at(-6, p -> { p.setHealth(4); RegenPreviewLink.open(p, Part.BODY, Growth.PLATE); }).shoot(1, 3, 6, 10, 20, 40));
        s.add(out("b03-limp", tall, mend, Press.AIR, 1).at(-9, hop(1.3)).shoot(1, 6, 14, 22, 30));
        s.add(out("b04-loose", near, mend, Press.SPRINT, 1).set(RegenScenes::one).run(-8, 10).shoot(1, 3, 6, 10));
        s.add(out("b05-out", near, mend, Press.SNEAK, 1).set(p -> { one(p); p.setArrowCount(4); }).shoot(1, 4, 8, 12, 18));
        s.add(out("b06-knitted", near, mend, Press.DODGE, 1).set(RegenScenes::one).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 4, 8, 14));
        s.add(out("b07-mend-first", FIRST, mend, Press.TAP, 40).hud().at(-6, p -> { p.setHealth(4); RegenPreviewLink.open(p, Part.RIGHT_ARM, Growth.PLATE); }).shoot(1, 4, 8, 16, 30));
        s.add(out("b08-snap", field, mend, Press.TAP, 1).with(20, "regeneration_clean_break").set(p -> foe(p, 0, 8, false)).at(-6, p -> RegenPreviewLink.open(p, Part.RIGHT_ARM, Growth.BONE)).at(8, p -> RegenPreviewLink.follow(p, mend)).shoot(6, 10, 13, 16));
        // Blood Gift.
        for (boolean night : BOTH) s.add(out(night ? "c02-gift-night" : "c01-gift", field, gift, Press.TAP, 1).time(when(night)).set(p -> friends(p, 0, 6)).shoot(1, 3, 5, 7, 10, 16));
        s.add(out("c03-lend", field, gift, Press.TAP, 20).set(p -> friends(p, 0, 5)).at(-2, grow(Part.RIGHT_ARM, Growth.BONE)).shoot(5, 9, 14, 24));
        s.add(out("c04-rain", tall, gift, Press.AIR, 1).set(p -> friends(p, 0, 2, 1.8, 3)).at(-9, hop(1.4)).shoot(1, 4, 8, 14, 22));
        s.add(out("c05-slap", Lens.along(-6, 2.2, 3, 0, 1, 2), gift, Press.SPRINT, 1).set(p -> friends(p, .9, 6)).run(-8, 20).shoot(1, 5, 9, 14));
        s.add(out("c06-bottle", near, gift, Press.SNEAK, 1).set(p -> p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE))).shoot(1, 5, 10));
        s.add(out("c07-eyes", near, gift, Press.DODGE, 1).set(RegenScenes::one).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 12));
        s.add(out("c08-gift-first", FIRST, gift, Press.TAP, 20).hud().set(p -> friends(p, 0, 5)).at(-2, grow(Part.RIGHT_ARM, Growth.CHAR)).shoot(1, 3, 6, 9, 14, 20));
        // Hit With It.
        for (boolean night : BOTH) s.add(out(night ? "d02-strike-night" : "d01-strike", near, strike, Press.TAP, 1).time(when(night)).set(RegenScenes::one).at(-2, grow(Part.RIGHT_ARM, Growth.BONE)).shoot(1, 2, 3, 4, 6, 9, 14));
        s.add(out("d03-all", field, strike, Press.TAP, 50).set(RegenScenes::one).at(-2, RegenPreviewLink::each).shoot(3, 7, 10, 13, 16, 19, 22, 25, 28, 32));
        s.add(out("d04-slam", WIDE, strike, Press.AIR, 1).set(RegenScenes::three).at(-14, hop(1.3)).at(-2, p -> { RegenPreviewLink.grow(p, Part.RIGHT_LEG, Growth.BONE); RegenPreviewLink.grow(p, Part.LEFT_LEG, Growth.BONE); }).shoot(1, 3, 5, 7, 9, 12, 18));
        s.add(out("d05-run", Lens.along(-6, 2.2, 3, 0, 1, 2), strike, Press.SPRINT, 1).set(p -> { foe(p, 0, 6, false); foe(p, .6, 9, false); }).at(-2, grow(Part.BODY, Growth.PLATE)).run(-8, 2).shoot(1, 4, 7, 10, 14));
        s.add(out("d06-plant", field, strike, Press.SNEAK, 60).set(RegenScenes::three).at(-2, RegenPreviewLink::each).shoot(2, 6, 14, 30, 50));
        s.add(out("d07-broken", near, strike, Press.DODGE, 1).set(RegenScenes::one).at(-3, step(FightingStyles.Dodge.RIGHT)).shoot(1, 3, 6, 10));
        s.add(out("d08-strike-first", FIRST, strike, Press.TAP, 50).hud().set(RegenScenes::one).at(-2, RegenPreviewLink::each).shoot(1, 3, 5, 9, 15, 21, 27));
        // Blood Bond.
        for (boolean night : BOTH) s.add(out(night ? "e02-bond-night" : "e01-bond", field, bond, Press.TAP, 1).time(when(night)).set(p -> friends(p, 0, 4, 2.4, 3, -2.4, 3.4)).shoot(1, 6, 14, 30, 60));
        s.add(out("e03-catch", tall, bond, Press.AIR, 1).set(p -> friends(p, 0, 3)).at(-12, p -> { Mob up = (Mob) actor(0); up.setNoAi(false); up.setNoGravity(false); up.teleportTo(up.getX(), up.getY() + 11, up.getZ()); }).at(-4, hop(.5)).shoot(1, 4, 7, 10, 13, 18));
        s.add(out("e04-shoulder", Lens.along(-6, 2.2, 3, 0, 1, 2), bond, Press.SPRINT, 1).set(p -> friends(p, 0, 7)).run(-8, 2).shoot(1, 5, 10, 20, 34, 48));
        s.add(out("e05-back", field, bond, Press.SNEAK, 1).set(p -> friends(p, 0, 4, 2.4, 3, -2.4, 3.4)).at(-4, p -> RegenPreviewLink.took(p, 12)).shoot(1, 4, 8, 14));
        s.add(out("e06-same", near, bond, Press.DODGE, 1).set(RegenScenes::one).at(-6, step(FightingStyles.Dodge.BACK)).at(-3, p -> RegenPreviewLink.hit(p, actor(0), 6)).shoot(1, 3, 5, 8, 12));
        s.add(out("e07-bond-first", FIRST, bond, Press.TAP, 1).hud().set(p -> friends(p, 0, 4, 2, 5)).shoot(1, 5, 12, 30));
        // Second Life.
        for (boolean night : BOTH) s.add(out(night ? "f02-life-night" : "f01-life", near, life, Press.TAP, 1).time(when(night)).set(p -> friends(p, 0, 2.6)).shoot(1, 5, 10, 16, 24, 40));
        s.add(out("f03-skin", near, life, Press.TAP, 1).at(-2, RegenPreviewLink::each).shoot(1, 4, 8, 14, 24, 40));
        s.add(out("f04-air", tall, life, Press.AIR, 1).set(RegenScenes::one).at(-9, hop(1.3)).shoot(1, 5, 10, 20, 40));
        s.add(out("f05-run", Lens.along(-6, 2.2, 3, 0, 1, 2), life, Press.SPRINT, 1).set(RegenScenes::three).run(-8, 6).shoot(1, 5, 10, 20));
        s.add(out("f06-dead", near, life, Press.SNEAK, 1).set(RegenScenes::one).at(60, p -> RegenPreviewLink.press(p, life, Press.SNEAK)).shoot(1, 5, 12, 40, 62, 68, 76));
        s.add(out("f07-dodge", near, life, Press.DODGE, 1).set(RegenScenes::one).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 4, 8, 16, 30));
        s.add(out("f08-life-first", FIRST, life, Press.TAP, 1).hud().set(p -> friends(p, 0, 2.6)).shoot(1, 5, 10, 16, 24, 40));
        s.add(new Scene("f09-down", near).with(20).at(0, p -> RegenPreviewLink.down(p, 60)).shoot(3, 12, 40, 58, 63, 68, 76));
        // Every Scar, and what comes after.
        for (boolean night : BOTH) s.add(new Scene(night ? "g02-scars-night" : "g01-scars", FRONT).time(when(night)).with(20).at(0, RegenPreviewLink::surge).at(50, RegenPreviewLink::surgeEnds).shoot(3, 8, 30, 53, 60, 90));
        s.add(new Scene("g03-scars-first", FIRST).hud().with(20).at(0, RegenPreviewLink::surge).at(40, RegenPreviewLink::surgeEnds).shoot(6, 30, 44, 60));
        // What the tree adds.
        s.add(node("h01-rush", near, 20, "regeneration_1_1").at(-2, RegenPreviewLink::each).shoot(1, 4, 8, 14));
        s.add(node("h02-letting", field, 20, "regeneration_0_1").set(p -> { friends(p, 0, 4, 1.6, 4.4); foe(p, EntityType.ZOMBIE, -1.6, 4.4, false); }).shoot(1, 3, 5, 8, 14));
        s.add(node("h03-take", near, 20, "regeneration_take_the_wound").set(p -> friends(p, 0, 2.4)).shoot(1, 4, 8, 14, 45));
        s.add(node("h04-give", field, 20, "regeneration_give_it_here").set(p -> friends(p, 0, 4, 2.4, 3)).at(-2, p -> ACTORS.forEach(a -> a.igniteForSeconds(6))).shoot(1, 4, 8, 14));
        s.add(node("h05-lend", field, 20, "regeneration_lend_a_hand").set(p -> { block(p, 0, 0, 8, net.minecraft.world.level.block.Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)); look(p, 0, .3, 8); }).shoot(1, 4, 7, 10, 14, 20));
        s.add(node("h06-revive", near, 20, "regeneration_revive").set(p -> { friends(p, 0, 2); actor(0).setHealth(3); }).shoot(1, 6, 12, 18, 26, 40));
        s.add(node("h07-standing", WIDE, 20, "regeneration_last_one_standing").set(RegenScenes::three).at(40, p -> RegenPreviewLink.hit(p, actor(0), 6)).at(70, p -> RegenPreviewLink.hit(p, actor(1), 6)).shoot(4, 20, 44, 74, 110, 119, 122, 126, 134));
        for (String name : new String[] {"vital_burst", "undying", "lifebloom"}) s.add(new Scene("i-" + name, Lens.still(-7, 3.4, -1.5, 0, 1, 2)).with(20).set(p -> { three(p); if (name.equals("lifebloom")) { friends(p, 3, 1, -3, 1); RegenPreviewLink.each(p); } }).at(0, p -> ultimate(p, name)).shoot(6, 12, 18, 28, 44, 60, 72, 74, 84, 100, 130, 242, 248));
        s.add(strikes("j01-style", NOON).at(-2, RegenPreviewLink::each)); s.add(strikes("j02-style-night", NIGHT));
        Scene first = new Scene("j03-style-first", FIRST).hud().with(20).set(RegenScenes::one);
        for (int i = 0; i < 3; i++) first.at(i * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        int d = 4;
        for (FightingStyles.Dodge way : FightingStyles.Dodge.values()) s.add(new Scene("j0" + d++ + "-brace-" + way.name().toLowerCase(java.util.Locale.ROOT), near).with(20).set(RegenScenes::one).at(0, step(way)).at(5, p -> RegenPreviewLink.hit(p, actor(0), 6)).at(14, NewPowersPreview::strike).shoot(2, 4, 6, 9, 15, 17));
        return s;
    }
}
