package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.electro.ElectroMoves;
import com.jayptucker.heroesevolved.electro.ElectroPreviewLink;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.MobBolt;
import com.jayptucker.heroesevolved.gifted.MobMoves;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import com.jayptucker.heroesevolved.vibe.VibeMoves;
import com.jayptucker.heroesevolved.vibe.VibePreviewLink;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;

/**
 * The scenes of the two old powers that were made again, Electrokinesis and Vibe, for {@link NewPowersPreview}
 * ({@code -Ppower=electrokinesis} or {@code vibe}). A core move is asked for by how it was pressed, so each of its six is a
 * scene; what a tree adds is pressed with its real key.
 */
final class RemadeScenes {
    private RemadeScenes() {}

    // ------------------------------------------------------------------ Electrokinesis

    private static Scene electro(String name, Lens lens, ElectroMoves.Move move, Press how, int until) {
        return new Scene(name, lens).with(20).at(0, p -> { if (!ElectroPreviewLink.press(p, move, how)) fail(name, move); }).at(until, p -> ElectroPreviewLink.release(p, move));
    }
    /** Three foes, already on one line. */
    private static Consumer<ServerPlayer> linked(int turns) { return p -> { foe(p, -2.4, 6, false); foe(p, .6, 8, true); foe(p, 3, 6.4, false); ElectroPreviewLink.line(p, ACTORS, turns); }; }

    static List<Scene> electro() {
        ElectroMoves.Move chain = ElectroMoves.Move.CHAIN, ball = ElectroMoves.Move.BALL, close = ElectroMoves.Move.SHORT, ride = ElectroMoves.Move.RIDE, strike = ElectroMoves.Move.STRIKE;
        Lens behind = Lens.still(-2.4, 1.9, -2.6, 0, 1.15, 0), field = Lens.still(-8, 4, 1, 0, 1, 6);
        List<Scene> s = new ArrayList<>();
        s.add(new Scene("a01-rungs-noon", behind).with(1).shoot(10));
        s.add(new Scene("a02-rungs-night", behind).time(NIGHT).with(20).shoot(10));
        s.add(new Scene("a03-rungs-hud", BACK).time(DUSK).with(20).hud().set(p -> foe(p, 1, 6, false)).shoot(10));
        s.add(new Scene("a04-rungs-first", FIRST).with(20).hud().set(p -> foe(p, 1, 6, false)).shoot(10));
        for (boolean night : new boolean[] {false, true}) s.add(new Scene(night ? "a06-awakens-night" : "a05-awakens", Lens.still(-3.4, 1.9, 5.2, 0, 1.5, 0)).time(night ? NIGHT : NOON).set(p -> { foe(p, 1.5, 5, false); foe(p, -3, 3.5, false); })
                .at(0, NewPowersPreview::awakens).shoot(4, 16, 27, 34, 41, 52, 68));
        // Chain Lightning: how the line is laid.
        s.add(electro("b01-chain", SIDE, chain, Press.TAP, 1).set(p -> foe(p, 0, 7, false)).shoot(1, 3, 5, 7, 9, 12, 20));
        s.add(electro("b02-stream", SIDE, chain, Press.TAP, 40).time(DUSK).set(p -> foe(p, 0, 7, false)).shoot(6, 12, 24, 38, 44));
        s.add(electro("b03-chain-air", WIDE, chain, Press.AIR, 1).set(p -> { foe(p, -1.5, 7, false); foe(p, 1.5, 8, false); }).at(-5, p -> Casts.launch(p, new Vec3(0, .9, 0))).shoot(1, 3, 5, 9, 14));
        s.add(electro("b04-chain-shoulder", Lens.along(-6, 2.4, 3.4, 0, 1.1, 3.4), chain, Press.SPRINT, 1).set(p -> { foe(p, 0, 12, false); foe(p, 2, 14, false); }).run(-8, 14).shoot(0, 2, 4, 7, 10));
        s.add(electro("b05-chain-thing", SIDE, chain, Press.SNEAK, 1).set(p -> { block(p, 0, 1, 6, Blocks.IRON_BLOCK.defaultBlockState()); block(p, 0, 0, 6, Blocks.IRON_BLOCK.defaultBlockState()); foe(p, 1.4, 6, false); look(p, .5, 1.5, 6); }).shoot(2, 5, 9, 20));
        s.add(electro("b06-chain-dodged", SIDE, chain, Press.DODGE, 1).set(p -> foe(p, 0, 4, false)).at(-3, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10));
        s.add(electro("b07-chain-first", FIRST, chain, Press.TAP, 1).hud().set(p -> foe(p, 0, 7, false)).shoot(2, 4, 6, 9, 14));
        s.add(electro("b08-stream-first", FIRST, chain, Press.TAP, 40).time(DUSK).hud().set(p -> foe(p, 0, 7, false)).shoot(12, 26, 38));
        for (boolean night : new boolean[] {false, true}) s.add(new Scene(night ? "b10-line-night" : "b09-line", field).time(night ? NIGHT : NOON).with(20).set(linked(1)).shoot(4, 12));
        s.add(new Scene("b11-line-first", FIRST).with(20).hud().set(linked(1)).shoot(8));
        s.add(new Scene("b12-wound", Lens.still(-4, 2.2, 5, .4, 1.1, 7)).time(DUSK).with(20).set(p -> { foe(p, .4, 7, false); ElectroPreviewLink.line(p, ACTORS, 4); }).shoot(4, 12));
        // Ball Lightning.
        s.add(electro("c01-ball", field, ball, Press.TAP, 1).set(p -> { foe(p, -1.6, 6, false); foe(p, 1.8, 9, false); }).shoot(4, 9, 14, 20, 28, 38));
        s.add(electro("c02-ball-fed", SIDE, ball, Press.TAP, 34).time(DUSK).set(p -> { foe(p, -1.6, 6, false); foe(p, 1.8, 7, false); }).shoot(10, 20, 32, 36, 40, 46));
        s.add(electro("c03-ball-dropped", WIDE, ball, Press.AIR, 1).set(p -> { foe(p, -2, 3, false); foe(p, 2.4, 3, false); }).at(-5, p -> Casts.launch(p, new Vec3(0, .9, 0))).shoot(1, 4, 8, 13));
        s.add(electro("c04-ball-ahead", Lens.along(-6, 2.6, 4, 0, 1, 5), ball, Press.SPRINT, 1).set(p -> { foe(p, 1.5, 12, false); foe(p, -1.5, 16, false); }).run(-8, 30).shoot(3, 8, 14, 22));
        s.add(electro("c05-ball-post", SIDE, ball, Press.SNEAK, 1).time(NIGHT).set(p -> foe(p, 1, 6, false)).shoot(4, 14, 30));
        s.add(electro("c06-ball-first", FIRST, ball, Press.TAP, 24).hud().set(p -> foe(p, 0, 7, false)).shoot(4, 14, 22, 27, 32));
        // Dead Short: how it is closed.
        for (boolean night : new boolean[] {false, true}) s.add(electro(night ? "d02-short-night" : "d01-short", field, close, Press.TAP, 1).time(night ? NIGHT : NOON).set(linked(1)).shoot(2, 4, 5, 6, 7, 9, 12, 18, 26));
        s.add(electro("d03-short-held", field, close, Press.TAP, 50).time(DUSK).set(linked(1)).shoot(8, 20, 36, 48, 54));
        s.add(electro("d04-short-air", WIDE, close, Press.AIR, 1).set(linked(1)).at(-6, p -> Casts.launch(p, new Vec3(0, 1, 0))).shoot(1, 4, 7, 9, 12, 18));
        s.add(electro("d05-short-run", Lens.along(-6, 3, 1, 0, 1, 2), close, Press.SPRINT, 1).set(linked(1)).run(-8, 16).shoot(1, 3, 5, 9));
        s.add(electro("d06-drink", FRONT, close, Press.SNEAK, 1).time(DUSK).set(linked(1)).shoot(4, 8, 11, 14, 20));
        s.add(electro("d07-short-first", FIRST, close, Press.TAP, 1).hud().set(linked(1)).shoot(2, 5, 7, 10, 16));
        s.add(electro("d08-short-wound", field, close, Press.TAP, 1).set(p -> { foe(p, .4, 7, false); ElectroPreviewLink.line(p, ACTORS, 4); }).shoot(5, 6, 8, 12));
        // Ride the Lightning, and Living Lightning.
        s.add(electro("e01-ride-line", field, ride, Press.TAP, 1).set(linked(1)).shoot(1, 2, 3, 4, 5, 6, 8, 11, 16, 24));
        s.add(electro("e02-ride-ahead", Lens.still(-10, 3, 6, 0, 1.2, 6), ride, Press.TAP, 1).time(DUSK).shoot(1, 2, 3, 4, 6, 9, 14));
        Lens chase = Lens.along(-7, 2, 4, 0, 1, 1);
        for (boolean night : new boolean[] {false, true}) s.add(electro(night ? "e04-living-night" : "e03-living", chase, ride, Press.TAP, 30).time(night ? NIGHT : NOON).set(p -> look(p, 0, 1.62, 20)).shoot(2, 4, 6, 8, 10, 14, 20, 28, 31, 33, 35, 38, 44, 52));
        s.add(electro("e05-living-first", FIRST, ride, Press.TAP, 30).hud().set(p -> { trees(p); look(p, 0, 1.9, 20); }).shoot(2, 5, 8, 12, 20, 28, 31, 34, 40, 50));
        s.add(electro("e06-living-cliff", Lens.still(-22, 9, 6, 0, 9, 10), ride, Press.TAP, 20).set(p -> { cliff(p, 12, 15); look(p, 0, 17, 14.5); }).shoot(3, 8, 10, 12, 14, 17, 20, 23, 26, 30, 38, 46));
        s.add(electro("e07-living-ravine", Lens.still(-26, 14, 16, 0, 9, 16), ride, Press.TAP, 20).set(p -> { ledge(p, -4, 2, 9); ledge(p, 25, 33, 9); from(p, new Vec3(0, 9, 0), new Vec3(0, 13, 29)); }).shoot(3, 8, 12, 16, 20, 24, 27, 30, 36, 46));
        s.add(electro("e08-living-through", Lens.still(-12, 5, 12, 0, 1, 12), ride, Press.TAP, 26).time(DUSK).set(p -> { foe(p, .3, 10, false); foe(p, -.4, 15, false); foe(p, .2, 20, false); look(p, 0, 1.62, 20); }).shoot(8, 11, 13, 15, 17, 20, 28, 34));
        s.add(electro("e09-reform-close", Lens.along(-2.6, 1.5, 2.4, 0, 1, 0), ride, Press.TAP, 14).set(p -> look(p, 0, 1.62, 20)).shoot(1, 3, 5, 7, 15, 16, 17, 18, 20, 22, 25, 30));
        s.add(electro("e10-jet", Lens.still(-18, 9, 3, 0, 8, 2), ride, Press.AIR, 1).at(-5, p -> Casts.launch(p, new Vec3(0, .8, 0))).shoot(2, 5, 8, 14, 22));
        s.add(electro("e11-ride-crowd", Lens.still(-9, 3, 7, 0, 1, 8), ride, Press.SPRINT, 1).set(p -> { foe(p, .3, 5, false); foe(p, -.4, 8, false); foe(p, .2, 11, false); }).run(-6, 1).shoot(1, 2, 3, 5, 8, 14));
        s.add(new Scene("e12-high-wire", Lens.still(-12, 6, 6, 0, 4, 8)).time(DUSK).with(20).set(p -> { cliff(p, 14, 7); look(p, 0, 6.6, 14); }).at(0, ElectroPreviewLink::wire).shoot(2, 6, 12, 20, 28, 36));
        s.add(new Scene("e13-rail", Lens.along(-5, 2.2, 3, 0, 1, 1)).with(20).set(p -> { for (int z = 0; z < 26; z++) block(p, 0, 0, z, Blocks.RAIL.defaultBlockState()); look(p, 0, .4, 16); }).at(0, ElectroPreviewLink::wire).shoot(3, 8, 14, 20));
        // Thunderstrike.
        for (boolean night : new boolean[] {false, true}) s.add(electro(night ? "f02-strike-night" : "f01-strike", FAR, strike, Press.TAP, 1).time(night ? NIGHT : NOON).set(p -> { linked(1).accept(p); look(p, .6, .2, 8); }).shoot(4, 10, 15, 16, 17, 18, 20, 24, 32));
        s.add(electro("f03-surge", FAR, strike, Press.TAP, 56).time(DUSK).set(p -> { linked(1).accept(p); look(p, .6, .2, 8); }).shoot(14, 34, 54, 60, 66, 74));
        s.add(electro("f04-thrown", FAR, strike, Press.AIR, 1).set(p -> { linked(1).accept(p); look(p, .6, .2, 8); }).at(-5, p -> Casts.launch(p, new Vec3(0, .9, 0))).shoot(2, 6, 10, 14, 18, 26));
        s.add(electro("f05-walking", Lens.along(-9, 4, 2, 0, 1, -2), strike, Press.SPRINT, 1).run(-8, 34).shoot(4, 10, 16, 24, 32));
        s.add(electro("f06-on-yourself", FRONT, strike, Press.SNEAK, 1).time(DUSK).set(p -> { foe(p, 2, 2.4, false); foe(p, -2, 3, false); }).shoot(4, 10, 14, 16, 18, 24));
        s.add(electro("f07-strike-first", FIRST, strike, Press.TAP, 1).hud().set(p -> { linked(1).accept(p); look(p, .6, .2, 8); }).shoot(6, 14, 16, 18, 24));
        // Arc Flash.
        for (boolean night : new boolean[] {false, true}) s.add(new Scene(night ? "g02-flash-night" : "g01-flash", FRONT).time(night ? NIGHT : NOON).with(20).set(p -> { charge(p); foe(p, 3, 5, false); foe(p, -3, 6, false); }).at(0, p -> both(p, chain.key, ball.key)).shoot(2, 6, 12, 22, 30, 42));
        s.add(new Scene("g03-flash-first", FIRST).hud().with(20).set(p -> { charge(p); foe(p, 1, 6, false); foe(p, -2, 8, false); }).at(0, p -> both(p, chain.key, ball.key)).shoot(4, 14, 24, 32));
        s.add(new Scene("g04-fuse", FRONT).with(20).set(NewPowersPreview::charge).at(0, p -> both(p, chain.key, ball.key)).at(40, p -> { com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p); both(p, chain.key, ball.key); }).shoot(38, 42, 48, 58));
        // What the tree adds.
        s.add(node("h01-opposites", field, 20, "electrokinesis_opposites_attract").set(p -> { foe(p, -3, 8, false); foe(p, 3, 8, true); look(p, -3, 1.2, 8); }).at(14, p -> look(p, 3, 1.2, 8)).at(16, p -> again(p, "electrokinesis_opposites_attract")).shoot(4, 12, 19, 24, 28, 34));
        s.add(node("h02-breaker", FRONT, 20, "electrokinesis_circuit_breaker").set(p -> foe(p, 0, 11, false)).at(14, p -> arrow(p, 0, 9)).shoot(4, 12, 20, 24));
        s.add(node("h03-rod", field, 20, "electrokinesis_lightning_rod").set(p -> { foe(p, -2, 7, false); foe(p, 2, 8, false); look(p, 0, 0, 6); }).shoot(4, 10, 20, 34, 50));
        s.add(node("h04-blackout", FAR, 20, "electrokinesis_blackout").time(NIGHT).set(p -> { for (int i = -2; i <= 2; i++) block(p, i * 3, 2, 9, Blocks.SEA_LANTERN.defaultBlockState()); foe(p, 1, 6, false); }).shoot(4, 14, 26, 40, 56));
        s.add(node("h05-kill-switch", field, 20, "electrokinesis_kill_switch").set(p -> { block(p, 0, 0, 6, com.jayptucker.heroesevolved.registry.ModBlocks.CENTRIFUGE.get().defaultBlockState()); foe(p, 1.8, 6, false); look(p, .5, .5, 6); }).shoot(4, 10, 18));
        s.add(node("h06-jump-start", SIDE, 20, "electrokinesis_jump_start").set(p -> { block(p, 0, 0, 3, com.jayptucker.heroesevolved.registry.ModBlocks.CENTRIFUGE.get().defaultBlockState()); look(p, .5, .5, 3); }).shoot(4, 10, 13, 18, 26));
        for (String name : new String[] {"tesla_spire", "faraday_cage", "jumpstart"}) s.add(new Scene("i-" + name, FAR).time(DUSK).with(20).set(p -> { foe(p, 0, 6, true); foe(p, 3, 9, false); foe(p, -3, 10, false); })
                .at(0, p -> ultimate(p, name)).shoot(10, 28, 46, 60, 78, 96));
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT));
        s.add(new Scene("j03-arc-step", SIDE).with(20).set(p -> foe(p, 0, 3, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.RIGHT)).shoot(1, 3, 5, 9, 16));
        s.add(new Scene("j04-flashback", SIDE).with(20).set(p -> foe(p, 0, 3, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(1, 3, 5, 9));
        s.addAll(electroGifted());
        return s;
    }

    // ------------------------------------------------------------------ Vibe

    private static Scene vibe(String name, Lens lens, VibeMoves.Move move, Press how, int until) {
        return new Scene(name, lens).with(20).at(0, p -> { if (!VibePreviewLink.press(p, move, how)) fail(name, move); }).at(until, p -> VibePreviewLink.release(p, move));
    }
    private static Scene bands(Scene s, int on) { return s.set(p -> VibePreviewLink.bands(p, on, false)); }
    /** A foe whose beat is known. */
    private static Consumer<ServerPlayer> heard(double... at) { return p -> { for (int i = 0; i < at.length; i += 2) foe(p, at[i], at[i + 1], i % 4 == 2); VibePreviewLink.find(p, ACTORS); }; }

    static List<Scene> vibe() {
        VibeMoves.Move blast = VibeMoves.Move.BLAST, breach = VibeMoves.Move.BREACH, read = VibeMoves.Move.READ, guard = VibeMoves.Move.GUARD, fall = VibeMoves.Move.FALL;
        Lens field = Lens.still(-8, 4, 1, 0, 1, 6), foeward = Lens.still(-3.6, 1.8, 3.2, 0, 1.1, 5);
        List<Scene> s = new ArrayList<>();
        s.add(bands(new Scene("a01-bands-noon", CLOSE).with(1), 3).shoot(10));
        s.add(bands(new Scene("a02-bands-night", CLOSE).time(NIGHT).with(20), 7).shoot(10));
        s.add(bands(new Scene("a03-bands-hud", BACK).time(DUSK).with(20).hud(), 4).set(heard(1, 6)).shoot(10, 16));
        s.add(bands(new Scene("a04-bands-first", FIRST).with(20).hud(), 5).set(heard(0, 5)).shoot(10, 16));
        for (boolean night : new boolean[] {false, true}) s.add(new Scene(night ? "a06-awakens-night" : "a05-awakens", Lens.still(-3.4, 1.9, 5.2, 0, 1.5, 0)).time(night ? NIGHT : NOON).set(p -> { foe(p, 1.5, 5, false); foe(p, -3, 3.5, false); })
                .at(0, NewPowersPreview::awakens).shoot(4, 16, 27, 34, 41, 52, 68));
        // The beat: one whole ring closing on a foe, and three blows in time that open it.
        for (boolean night : new boolean[] {false, true}) s.add(new Scene(night ? "b02-beat-night" : "b01-beat", foeward).time(night ? NIGHT : NOON).with(20).set(heard(0, 5)).shoot(2, 6, 10, 14, 18, 22, 26));
        s.add(new Scene("b03-beat-first", FIRST).with(20).hud().set(heard(0, 5, 2, 7)).shoot(2, 6, 10, 14, 18, 22));
        for (boolean night : new boolean[] {false, true}) s.add(new Scene(night ? "b05-opened-night" : "b04-opened", foeward).time(night ? NIGHT : NOON).with(20).set(heard(0, 5)).each(0, 90, p -> VibePreviewLink.onBeat(p, ACTORS.getFirst(), q -> VibePreviewLink.press(q, blast, Press.TAP)))
                .each(1, 91, p -> { VibePreviewLink.release(p, blast); com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p); }).shoot(6, 12, 18, 24, 30, 36, 42, 48, 54, 60, 66, 72, 80, 90));
        // Missed Beat: a friend takes its second, and the ring rests closed until it has its time back.
        s.add(new Scene("b06-missed-beat", foeward).with(20).set(heard(0, 5)).at(6, p -> com.jayptucker.heroesevolved.time.TimePreviewLink.held(p, (net.minecraft.world.entity.LivingEntity) ACTORS.getFirst())).shoot(4, 10, 14, 18, 22, 28, 34, 40));
        // Vibe Blast.
        s.add(vibe("c01-blast", SIDE, blast, Press.TAP, 1).set(heard(0, 7)).shoot(1, 2, 3, 5, 7, 10));
        s.add(bands(vibe("c02-stream", SIDE, blast, Press.TAP, 44).time(DUSK), 5).set(heard(0, 7)).shoot(8, 16, 28, 40, 47));
        s.add(vibe("c03-slam", WIDE, blast, Press.AIR, 1).set(heard(-2, 3, 2.4, 3.4)).at(-6, p -> Casts.launch(p, new Vec3(0, 1, 0))).shoot(1, 4, 8, 11, 13, 16, 24, 40));
        s.add(vibe("c04-shoulder", Lens.along(-5, 2.2, 3, 0, 1.1, 2), blast, Press.SPRINT, 1).set(heard(0, 9)).run(-8, 12).shoot(0, 2, 4, 6, 9, 13));
        s.add(vibe("c05-wide", WIDE, blast, Press.SNEAK, 1).set(heard(-3, 4, 0, 5, 3, 4)).shoot(2, 4, 6, 9, 14));
        s.add(vibe("c06-point", SIDE, blast, Press.DODGE, 1).set(heard(0, 3)).at(-3, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(1, 3, 5, 8, 14));
        s.add(vibe("c07-blast-first", FIRST, blast, Press.TAP, 1).hud().set(heard(0, 6)).shoot(1, 2, 4, 7, 11));
        s.add(node("c08-kickback", SIDE, 20, "vibe_kickback").set(heard(0, 2.4)).shoot(1, 3, 5, 8, 14, 22));
        s.add(vibe("c09-left-humming", WIDE, blast, Press.TAP, 40).with(20, "vibe_left_humming").time(DUSK).set(heard(0, 8)).shoot(30, 44, 60, 90));
        s.add(vibe("c10-off-the-wall", field, blast, Press.TAP, 1).with(20, "vibe_off_the_wall").set(p -> { for (int x = -4; x <= 4; x++) for (int y = 0; y < 4; y++) block(p, x, y, 11, Blocks.STONE_BRICKS.defaultBlockState()); foe(p, 2.5, 8, false); look(p, -1, 1.4, 11); }).shoot(2, 5, 8, 11, 15));
        // Breach.
        s.add(new Scene("d01-mark", SIDE).with(20).tap(breach.key).shoot(2, 6, 12, 20));
        s.add(new Scene("d02-open", Lens.still(-10, 3.4, 1, 0, 1.6, 5)).with(20).set(p -> look(p, 5, 1, 10)).tap(breach.key).at(12, p -> look(p, 0, 1.6, 5)).at(14, p -> press(p, "d02", breach.key)).at(26, p -> release(p, breach.key)).shoot(16, 19, 22, 25, 29, 36, 50));
        s.add(new Scene("d03-open-night", Lens.still(-10, 3.4, 1, 0, 1.6, 5)).time(NIGHT).with(20).set(p -> look(p, 5, 1, 10)).tap(breach.key).at(12, p -> look(p, 0, 1.6, 5)).at(14, p -> press(p, "d03", breach.key)).at(26, p -> release(p, breach.key)).shoot(22, 36));
        s.add(new Scene("d04-open-wide", FAR).with(20, "vibe_wide_load").set(p -> look(p, 9, 1, 12)).tap(breach.key).at(12, p -> look(p, 0, 2, 8)).at(14, p -> press(p, "d04", breach.key)).at(30, p -> release(p, breach.key)).shoot(20, 26, 34, 50));
        s.add(new Scene("d05-walk-through", Lens.still(-8, 3.4, 2, 0, 1, 5)).with(20).set(p -> look(p, 5, 1, 10)).tap(breach.key).at(12, p -> look(p, 0, 1.6, 5)).at(14, p -> press(p, "d05", breach.key)).at(26, p -> release(p, breach.key)).walk(30, 70).shoot(32, 38, 42, 45, 48, 52, 58));
        s.add(new Scene("d06-walk-first", FIRST).with(20).set(p -> look(p, 5, 1, 10)).tap(breach.key).at(12, p -> look(p, 0, 1.6, 5)).at(14, p -> press(p, "d06", breach.key)).at(26, p -> release(p, breach.key)).walk(30, 70).shoot(30, 36, 40, 42, 44, 46, 48, 50, 54));
        s.add(vibe("d07-run-door", Lens.still(-10, 3, 8, 0, 1, 8), breach, Press.SPRINT, 1).run(-8, 24).shoot(0, 2, 4, 6, 8, 11, 16));
        s.add(vibe("d08-leap-door", Lens.still(-16, 6, 10, 0, 4, 9), breach, Press.AIR, 1).set(p -> { for (int x = -2; x <= 2; x++) for (int z = 0; z < 4; z++) block(p, x, 4, 13 + z, Blocks.STONE_BRICKS.defaultBlockState()); look(p, 0, 5, 14); }).at(-6, p -> Casts.launch(p, new Vec3(0, 1, 0))).shoot(1, 3, 5, 7, 10, 16));
        s.add(vibe("d09-own-fist", SIDE, breach, Press.DODGE, 1).set(p -> foe(p, 0, 2.6, false)).shoot(2, 5, 10));
        s.add(new Scene("d10-stride", Lens.along(-6, 2.6, 3, 0, 1, 4)).with(20).run(-8, 44).at(20, VibePreviewLink::stride).shoot(6, 10, 14, 18, 21, 23, 26, 32));
        s.add(new Scene("d11-stride-first", FIRST).with(20).hud().run(-8, 44).at(20, VibePreviewLink::stride).shoot(8, 12, 16, 20, 22, 25));
        s.add(new Scene("d12-floor-door", WIDE).with(20).set(p -> look(p, 5, 1, 10)).tap(breach.key).at(12, p -> look(p, 0, -1, 1.2)).at(14, p -> press(p, "d12", breach.key)).at(28, p -> release(p, breach.key)).shoot(20, 26, 30, 34, 40, 48));
        // One fast punch (Level 14), and the door that opens under a fall.
        s.add(new Scene("d13-jab", Lens.still(-5, 2.2, 1.4, 0, 1.2, 1.6)).with(20).at(0, p -> press(p, "d13", breach.key)).at(10, p -> release(p, breach.key)).shoot(1, 2, 3, 4, 5, 6, 8, 12, 20));
        s.add(new Scene("d14-jab-first", FIRST).with(20).hud().at(0, p -> press(p, "d14", breach.key)).at(10, p -> release(p, breach.key)).shoot(1, 2, 3, 4, 5, 6, 8, 12));
        Lens drop = Lens.still(-13, 9, 6, 0, 7.5, 0), slope = Lens.still(-4.6, 2, 4.4, 0, 1.2, .8);
        for (boolean night : new boolean[] {false, true}) s.add(falls(new Scene(night ? "d16-fall-night" : "d15-fall", drop).time(night ? NIGHT : NOON)).shoot(14, 15, 16, 17, 18, 19, 21, 24, 30));
        s.add(falls(new Scene("d17-fall-first", FIRST).at(0, p -> look(p, 0, -30, 14))).shoot(13, 14, 15, 16, 17, 18, 19, 20, 21, 23, 26, 32));
        s.add(falls(new Scene("d18-fall-out", slope)).shoot(15, 16, 17, 18, 19, 20, 22, 25, 30));
        s.add(falls(new Scene("d19-fall-ledge", Lens.still(-16, 12, 2, 0, 9, 5)).at(0, p -> look(p, 0, -11.3, 9.5))).set(p -> { for (int x = -2; x <= 2; x++) for (int z = 0; z < 4; z++) block(p, x, 5, 8 + z, Blocks.STONE_BRICKS.defaultBlockState()); }).shoot(14, 15, 16, 17, 18, 20, 24, 30));
        // Read the Vibe.
        s.add(vibe("e01-listen", CLOSE, read, Press.TAP, 30).set(heard(0, 7, 4, 9)).shoot(3, 8, 16, 26));
        s.add(vibe("e02-listen-first", FIRST, read, Press.TAP, 40).hud().set(p -> { foe(p, 0, 9, false); foe(p, 5, 12, false); foe(p, -6, 10, false); for (int x = -5; x <= 5; x++) for (int y = 0; y < 3; y++) block(p, x, y, 6, Blocks.STONE_BRICKS.defaultBlockState()); }).shoot(8, 18, 34));
        s.add(vibe("e03-wind", SIDE, read, Press.AIR, 1).set(heard(0, 7)).at(-5, p -> Casts.launch(p, new Vec3(0, .9, 0))).shoot(2, 6, 12));
        s.add(vibe("e04-brush", Lens.along(-5, 2.2, 3, 0, 1.1, 2), read, Press.SPRINT, 1).set(p -> { foe(p, 1.4, 7, false); foe(p, -1.4, 10, false); }).run(-6, 24).shoot(2, 8, 14, 20));
        s.add(vibe("e05-hang", SIDE, read, Press.DODGE, 1).set(p -> foe(p, 0, 3, false)).at(-3, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(2, 6, 14, 26));
        // Breach Guard.
        s.add(vibe("f01-guard", FRONT, guard, Press.TAP, 40).set(p -> foe(p, 0, 11, false)).at(12, p -> arrow(p, 0, 9)).at(18, p -> arrow(p, .3, 9)).shoot(4, 10, 18, 22, 30));
        s.add(vibe("f02-guard-first", FIRST, guard, Press.TAP, 40).hud().set(p -> foe(p, 0, 11, false)).at(12, p -> arrow(p, 0, 9)).shoot(4, 10, 20, 30));
        s.add(vibe("f03-guard-run", Lens.along(-5, 2.2, 3, 0, 1.1, 1), guard, Press.SPRINT, 1).run(-6, 34).shoot(4, 12, 24));
        s.add(vibe("f04-guard-left", FRONT, guard, Press.SNEAK, 1).time(DUSK).set(p -> foe(p, 0, 11, false)).shoot(4, 14, 30));
        s.add(vibe("f05-guard-under", WIDE, guard, Press.AIR, 1).at(-6, p -> Casts.launch(p, new Vec3(0, 1.1, 0))).shoot(2, 8, 14, 20));
        s.add(vibe("f06-guard-turn", SIDE, guard, Press.DODGE, 1).set(p -> foe(p, 0, 2.6, false)).shoot(2, 8, 16));
        s.add(vibe("f07-give-back", field, guard, Press.TAP, 60).with(20, "vibe_give_it_back_twice").set(p -> foe(p, 0, 11, false)).at(10, p -> arrow(p, 0, 9)).at(14, p -> arrow(p, .3, 9)).at(34, p -> VibePreviewLink.press(p, blast, Press.TAP)).shoot(16, 24, 36, 39, 42));
        // Rift Fall.
        for (boolean night : new boolean[] {false, true}) s.add(vibe(night ? "g02-fall-night" : "g01-fall", FAR, fall, Press.TAP, 1).time(night ? NIGHT : NOON).set(p -> { foe(p, 0, 7, false); foe(p, 1.8, 8.4, false); foe(p, -1.8, 8, true); look(p, 0, 0, 7.6); }).shoot(4, 12, 19, 22, 24, 27, 30, 33, 36, 40, 50));
        s.add(vibe("g03-fall-up", FAR, fall, Press.SNEAK, 1).set(p -> { foe(p, 0, 7, false); foe(p, 1.8, 8.4, false); look(p, 0, 0, 7.6); }).shoot(8, 20, 24, 28, 34, 42));
        s.add(vibe("g04-dive", FAR, fall, Press.AIR, 1).set(p -> { foe(p, 0, 7, false); look(p, 0, 0, 7); }).at(-6, p -> Casts.launch(p, new Vec3(0, 1.1, 0))).shoot(2, 8, 16, 22, 28, 34, 44));
        s.add(vibe("g05-run", Lens.along(-8, 4, 0, 0, 1, -1), fall, Press.SPRINT, 1).set(p -> { foe(p, 1.8, 3, false); foe(p, -1.6, 5.5, false); foe(p, 1.7, 8, false); }).run(-8, 34).shoot(4, 12, 18, 24, 32, 40, 48));
        s.add(vibe("g06-onto", SIDE, fall, Press.DODGE, 1).set(p -> foe(p, 0, 2.8, false)).shoot(2, 6, 10, 16, 24, 32));
        s.add(vibe("g07-fall-first", FIRST, fall, Press.TAP, 1).hud().set(p -> { foe(p, 0, 7, false); look(p, 0, 0, 7); }).shoot(6, 16, 22, 28, 34));
        // Feedback, and the quiet after.
        for (boolean night : new boolean[] {false, true}) s.add(new Scene(night ? "h02-feedback-night" : "h01-feedback", FRONT).time(night ? NIGHT : NOON).with(20).set(p -> { charge(p); foe(p, 3, 5, false); foe(p, -3, 6, false); }).at(0, p -> both(p, blast.key, breach.key)).shoot(2, 6, 12, 20, 26, 40));
        s.add(new Scene("h03-feedback-first", FIRST).hud().with(20).set(p -> { charge(p); foe(p, 1, 6, false); foe(p, -2, 8, false); }).at(0, p -> both(p, blast.key, breach.key)).shoot(4, 12, 20, 28));
        s.add(new Scene("h04-out-of-tune", FRONT).with(20).set(NewPowersPreview::charge).at(0, p -> both(p, blast.key, breach.key)).at(40, p -> { com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p); both(p, blast.key, breach.key); }).shoot(38, 42, 48, 58));
        // What the tree adds.
        s.add(node("i01-prism", field, 20, "vibe_prism_lock").set(p -> { heard(0, 6, 1.6, 7).accept(p); look(p, 0, 0, 6); }).shoot(4, 12, 20, 24, 30, 40, 48, 56));
        s.add(node("i02-wrong-door", field, 20, "vibe_wrong_door").set(p -> { heard(0, 6).accept(p); look(p, 0, 1.2, 6); }).at(16, p -> look(p, 3, 5, 10)).shoot(3, 8, 14, 22, 28, 34));
        s.add(node("i03-same-wavelength", field, 20, "vibe_same_wavelength").set(p -> { heard(-3, 7, 3, 7).accept(p); look(p, -3, 1.2, 7); }).at(10, p -> look(p, 3, 1.2, 7)).at(12, p -> again(p, "vibe_same_wavelength")).at(24, p -> { look(p, -3, 1.2, 7); VibePreviewLink.press(p, blast, Press.TAP); }).shoot(4, 14, 20, 27, 30, 34));
        s.add(node("i04-rift-beast", FAR, 20, "vibe_rift_beast").time(DUSK).set(p -> { heard(0, 9, 3, 10).accept(p); }).shoot(6, 16, 28, 44, 60, 80));
        s.add(node("i05-glimpse", SIDE, 20, "vibe_1_1").shoot(4, 12, 24));
        s.add(vibe("i06-plate", field, blast, Press.TAP, 1).with(20, "vibe_sand_on_a_plate").set(p -> { foe(p, 0, 5, false); foe(p, 2, 6, false); foe(p, -2, 5.6, false); look(p, 0, 0, 4.6); }).shoot(3, 8, 16, 30, 50));
        s.add(new Scene("i07-third-door", Lens.along(-13, 9, -5, 0, .5, 7)).with(20, "vibe_third_door").set(p -> look(p, 5, 0, 8)).tap(breach.key).at(12, p -> look(p, 0, 1.6, 6)).at(14, p -> press(p, "i07", breach.key)).at(26, p -> release(p, breach.key)).at(34, p -> look(p, -5, 0, 11)).at(36, p -> press(p, "i07", breach.key)).at(48, p -> release(p, breach.key)).shoot(30, 42, 45, 54));
        // Breaches walked through, measured frame by frame (BreachWalkMeter): the picture may not jump, the pace may not drop.
        s.add(walked("walk-01-straight", breach.key, p -> look(p, 0, 0, 12), 0, null));
        s.add(walked("walk-02-turned", breach.key, p -> look(p, 11, 0, .5), 0, null));
        s.add(walked("walk-03-slant", breach.key, p -> look(p, 5, 0, 10), 26, null));
        s.add(walked("walk-04-back-to-you", breach.key, p -> look(p, 2, 0, -11), 0, null));
        s.add(walked("walk-05-ledge", breach.key, p -> look(p, 0, 1, 13), 0, p -> { for (int x = -3; x <= 3; x++) for (int z = 10; z < 24; z++) block(p, x, 0, z, Blocks.STONE_BRICKS.defaultBlockState()); }));
        s.add(walked("walk-06-wall-behind", breach.key, p -> look(p, 0, 1.5, 12), 0, p -> { for (int x = -4; x <= 4; x++) for (int y = 0; y < 5; y++) block(p, x, y, 12, Blocks.STONE_BRICKS.defaultBlockState()); }));
        s.add(new Scene("walkover-nether", FIRST).with(20, "vibe_world_frequency").set(VibePreviewLink::tuneNether).run(60, 110).at(40, p -> press(p, "walkover", breach.key)).at(52, p -> release(p, breach.key)).shoot(56, 62, 64, 66, 68, 70, 72, 74, 78, 84, 92));
        s.add(new Scene("walk-07-run-key", FIRST).with(20).run(-8, 40).tap(breach.key).shoot(4, 8, 12));
        for (String name : new String[] {"crosswave", "mirror", "sanctuary"}) s.add(new Scene("j-" + name, FAR).time(DUSK).with(20).set(p -> { foe(p, 0, 6, true); foe(p, 3, 9, false); foe(p, -3, 10, false); })
                .at(0, p -> ultimate(p, "vibe_" + name)).shoot(10, 28, 46, 60, 78, 96));
        s.add(strikes("k01-style", NOON)); s.add(strikes("k02-style-night", NIGHT));
        s.add(new Scene("k03-dodge", SIDE).with(20).set(p -> foe(p, 0, 3, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.RIGHT)).shoot(1, 3, 5, 9));
        s.add(new Scene("k04-dodge-back", SIDE).with(20).set(p -> foe(p, 0, 3, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(1, 3, 5, 9));
        s.addAll(vibeGifted());
        return s;
    }

    // ------------------------------------------------------------------ in the hands of anyone who isn't a player

    /** Peter, a raider or whoever with the whole of {@code power}: the first of the actors, who casts only what the scene says. */
    private static Consumer<ServerPlayer> gifted(boolean evil, ResourceLocation power, double dx, double dz) {
        return p -> {
            Mob mob;
            if (evil) mob = foe(p, EntityType.PILLAGER, dx, dz, false);
            else {
                PeterHome.summon(p);
                mob = PeterHome.find(p.getServer());
                if (mob == null) { PreviewQuiet.report("NEW_POWERS FAIL no Peter came"); return; }
                mob.setNoAi(true);
                mob.moveTo(anchor.x + dx, anchor.y, anchor.z + dz, 0, 0);
                mob.setYHeadRot(0); mob.setYBodyRot(0);
                ACTORS.add(mob);
            }
            // Peter keeps his own gift and is told which power to reach for; a raider has the one.
            if (evil) { GiftedMobs.bestow(mob, power, Rarity.MYTHIC, true, Gift.Origin.ADMIN, null, null); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400); mob.setHealth(400); }
            GiftedMobs.of(mob).direct(true);
        };
    }
    /** The {@code who}th of the actors, from 1, is what the caster aims at. */
    private static Consumer<ServerPlayer> casts(String move, int who) {
        return p -> GiftedMobs.of((Mob) ACTORS.getFirst()).start(MobMoves.byId(move), who == 0 ? p : (LivingEntity) ACTORS.get(who));
    }
    private static void golem(ServerPlayer p, double dx, double dz) { foe(p, EntityType.IRON_GOLEM, dx, dz, false); }

    private static List<Scene> electroGifted() {
        ResourceLocation power = ModAbilities.ELECTROKINESIS_ID;
        Consumer<ServerPlayer> peter = gifted(false, power, 0, 5), raider = gifted(true, power, 0, 5);
        Lens side = Lens.still(-9, 3.4, 8.5, 0, 1.2, 9), low = Lens.still(-6.5, 2, 6.5, .5, 1.3, 7);
        List<Scene> s = new ArrayList<>();
        s.add(new Scene("m01-peter-line", side).set(peter).set(p -> { foe(p, -1.5, 12, false); foe(p, 2, 13, false); foe(p, .5, 15, false); }).at(0, casts("chain_lightning", 1)).at(40, casts("thunderstrike", 1))
                .shoot(4, 10, 13, 15, 17, 19, 30, 48, 60, 69, 71, 72, 73, 75, 80));
        s.add(new Scene("m02-peter-short", low).time(DUSK).set(peter).set(p -> { foe(p, -3, 9, false); foe(p, 1, 10, false); foe(p, 4, 7, false); }).at(0, casts("storm_surge", 1)).shoot(2, 8, 16, 24, 26, 27, 28, 29, 31, 36));
        s.add(new Scene("m03-peter-bolt", Lens.still(-20, 8, 8, 0, 6, 13)).set(peter).set(p -> { fill(p, -4, 4, 16, 24, 9); foe(p, 0, 10, false); })
                .at(0, p -> MobBolt.go(GiftedMobs.of((Mob) ACTORS.getFirst()), anchor.add(0, 9, 18), 4)).shoot(2, 5, 7, 9, 10, 11, 12, 13, 14, 16, 20, 28));
        s.add(new Scene("m04-raider-night", low).time(NIGHT).set(raider).set(p -> { golem(p, -2, 10); golem(p, 3, 9.5); }).at(0, casts("chain_lightning", 1)).at(30, casts("storm_surge", 1)).shoot(13, 16, 22, 40, 56, 58, 60));
        // The End's Sylar lays this one across his hall (SylarMoves): laid like the line, and it strikes like a closing.
        s.add(new Scene("m06-sylar-lattice", Lens.still(-7, 4, 1, 0, .8, 8)).time(NIGHT)
                .at(0, p -> lattice(p, (a, b) -> SetPiecePayload.sendSeeded(p.serverLevel(), Piece.SYLAR_LATTICE_MARK, a, b, 1, null, 0, com.jayptucker.heroesevolved.mimicry.MimicColors.index(power.getPath()))))
                .at(Piece.SYLAR_LATTICE_MARK.ticks, p -> lattice(p, (a, b) -> SetPiecePayload.send(p.serverLevel(), Piece.SYLAR_LATTICE, a, b, 1, null)))
                .shoot(4, 12, 21, 25, 26, 28, 32));
        s.add(new Scene("m05-raider-first", FIRST).hud().set(gifted(true, power, 0, 7)).at(0, casts("storm_surge", 0)).shoot(4, 14, 24, 27, 28, 29, 32));
        return s;
    }

    private static void lattice(ServerPlayer p, java.util.function.BiConsumer<Vec3, Vec3> line) {
        line.accept(anchor.add(-5, 1.6, 4), anchor.add(6, 1.6, 12));
        line.accept(anchor.add(5, 1.6, 4), anchor.add(-6, 1.6, 12));
    }

    private static List<Scene> vibeGifted() {
        ResourceLocation power = ModAbilities.VIBE_ID;
        Consumer<ServerPlayer> peter = gifted(false, power, 0, 5), raider = gifted(true, power, 0, 5);
        Lens side = Lens.still(-9, 3.4, 8.5, 0, 1.2, 9);
        List<Scene> s = new ArrayList<>();
        s.add(new Scene("m01-peter-beats", side).set(peter).set(p -> foe(p, 0, 12, false)).at(0, casts("vibe_blast", 1)).at(24, casts("breach_step", 1)).at(50, casts("vibe_blast", 1))
                .shoot(4, 9, 11, 12, 14, 26, 30, 34, 36, 38, 42, 60, 62, 64, 68));
        s.add(new Scene("m02-peter-rift", Lens.still(-15, 7, 9, 0, 6, 11)).set(peter).set(p -> { foe(p, -1, 11, false); foe(p, 1.4, 12, false); foe(p, 6, 11, false); }).at(0, casts("frequency_lock", 1))
                .shoot(2, 8, 16, 24, 27, 29, 31, 33, 35, 37, 42));
        s.add(new Scene("m03-raider-night", side).time(NIGHT).set(raider).set(p -> golem(p, 0, 12)).at(0, casts("breach_step", 1)).at(26, casts("vibe_blast", 1)).shoot(3, 6, 9, 11, 13, 16, 30, 37, 39));
        s.add(new Scene("m04-raider-rift-first", FIRST).hud().set(gifted(true, power, 0, 7)).at(0, casts("frequency_lock", 0)).shoot(6, 18, 25, 27, 29, 31, 33, 35, 38, 44));
        return s;
    }

    // ------------------------------------------------------------------ what they share

    private static void fail(String scene, Enum<?> move) { PreviewQuiet.report("NEW_POWERS FAIL " + scene + ": " + move + " was refused"); }
    /** A tree's own key, with that skill learned. */
    private static Scene node(String name, Lens lens, int level, String node) { return new Scene(name, lens).with(level, node).tap(node); }
    private static void again(ServerPlayer p, String move) { com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p); press(p, "again", move); release(p, move); }
    /** A far mouth marked, a near one opened ahead of them, then a run at it from two blocks off, {@code slant} degrees across. */
    private static Scene walked(String name, String breach, java.util.function.Consumer<ServerPlayer> mark, float slant, java.util.function.Consumer<ServerPlayer> build) {
        Scene s = new Scene(name, FIRST).with(20).run(34, 80).tap(breach).at(12, p -> p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), 0, 0))
                .at(14, p -> press(p, name, breach)).at(26, p -> release(p, breach)).at(30, p -> p.teleportTo(p.serverLevel(), p.getX() + Math.tan(Math.toRadians(slant)) * 2, p.getY(), p.getZ(), slant, 0)).shoot(32, 40, 44, 48, 52);
        return s.set(p -> { if (build != null) build.accept(p); mark.accept(p); });
    }
    private static Scene strikes(String name, int time) {
        Scene s = new Scene(name, SIDE).time(time).with(20).set(p -> foe(p, 0, 2.6, false));
        for (int i = 0; i < 6; i++) s.at(i * 10, NewPowersPreview::strike);
        return s.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26, 31, 41, 51, 56);
    }

    private static void fill(ServerPlayer p, int x0, int x1, int z0, int z1, int high) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = 0; y < high; y++) {
            BlockState made = y == high - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : y > high - 4 ? Blocks.DIRT.defaultBlockState() : (x * 7 + y * 3 + z * 5) % 6 == 0 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
            block(p, x, y, z, made);
        }
    }
    private static void cliff(ServerPlayer p, int z, int high) { fill(p, -5, 5, z, z + 9, high); }
    private static void ledge(ServerPlayer p, int z0, int z1, int high) { fill(p, -4, 4, z0, z1, high); }
    private static void trees(ServerPlayer p) { for (int[] at : new int[][] {{-4, 10}, {4, 16}, {-5, 24}, {5, 32}}) for (int y = 0; y < 6; y++) block(p, at[0], y, at[1], Blocks.OAK_LOG.defaultBlockState()); }
    /** Standing somewhere other than the stage's own floor. */
    private static void from(ServerPlayer p, Vec3 feet, Vec3 at) {
        Vec3 stand = anchor.add(feet), way = anchor.add(at).subtract(stand.add(0, p.getEyeHeight(), 0));
        p.teleportTo(p.serverLevel(), stand.x, stand.y, stand.z, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
    }

    /** Dropped from high up, and Breach pressed on the way down. */
    private static Scene falls(Scene s) { return s.with(20).at(0, p -> drop(p, 24)).at(14, p -> press(p, s.name, "vibe_breach")).at(16, p -> release(p, "vibe_breach")); }
    /** Put up in the air over where they stand, to fall. */
    private static void drop(ServerPlayer p, double high) { p.teleportTo(p.serverLevel(), p.getX(), p.getY() + high, p.getZ(), p.getYRot(), p.getXRot()); }
}
