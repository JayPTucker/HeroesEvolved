package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.sounds.PowerSounds;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.endgame.EndGeometry.*;

/**
 * The last beat of his reveal, and only if somebody brought it on themselves (the user, December 23, 2026: "there would be
 * a check of any players with powered armor, and he would use electrokinesis and suck in their power with an electric bolt,
 * supercharging him. He'd say they're idiots for bringing him free energy").
 * <p>
 * He hears a charge running in what they wear: a ring goes out from him over the ground, and every charged suit it crosses
 * lights up. His hand goes out; a bolt stands between it and each of those suits until the suit is empty; he folds over what
 * he has, and it bursts out of him. He goes into the fight with it in him ({@link Inheritance#supercharge}) until his guard
 * is broken. With nobody wearing a charge there is no such beat, and the fight begins when it always did. A party that comes
 * back to him with their suits charged again gets it again, with other words.
 * <p>
 * Nobody is hurt by it. Someone his bolt takes out of the air comes down unhurt too ({@link SuitDrain#drawOut}). The beats are
 * {@link EndGeometry}'s, which the drawing (client/effects/setpiece/FreeEnergyArt) reads as well.
 */
final class FreeEnergy {
    private final EndBattle.Encounter e;
    /** Whose suits he heard, and whose he has had something out of. */
    private final List<UUID> heard;
    private final Set<UUID> drained = new HashSet<>();
    private int age = -1;

    private FreeEnergy(EndBattle.Encounter e, List<UUID> heard) { this.e = e; this.heard = heard; }

    /** Everyone here with any charge in what they wear, nearest him first. */
    static List<ServerPlayer> charged(EndBattle.Encounter e) {
        List<ServerPlayer> out = new ArrayList<>(e.audience());
        out.removeIf(p -> !p.isAlive() || p.isSpectator() || SuitDrain.powered(p).isEmpty());
        if (e.sylar != null) out.sort(Comparator.comparingDouble(p -> p.distanceToSqr(e.sylar)));
        return out;
    }

    /** He listens for it. Null if there is nothing to hear. */
    static @Nullable FreeEnergy listen(EndBattle.Encounter e) {
        List<UUID> heard = charged(e).stream().map(ServerPlayer::getUUID).toList();
        return heard.isEmpty() || e.sylar == null ? null : new FreeEnergy(e, heard);
    }

    int age() { return age; }
    /** How many suits he has emptied. */
    int suits() { return drained.size(); }
    /** What his blows are worth for it, from the moment it bursts out of him (1 before that). */
    float worth() { return age >= FREE_BURST && !drained.isEmpty() ? InheritanceGeometry.supercharged(drained.size()) : 1; }

    private List<ServerPlayer> wearers() {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : heard) { ServerPlayer p = e.live(id); if (p != null && p.isAlive() && !p.isRemoved() && p.level() == e.level) out.add(p); }
        return out;
    }

    /** One tick of it; true once it is over. */
    boolean tick() {
        SylarEntity him = e.sylar;
        age++;
        List<ServerPlayer> wearers = wearers();
        // Nobody left to take it from: he gets on with it.
        if (wearers.isEmpty() && drained.isEmpty()) return true;
        him.setDeltaMovement(Vec3.ZERO);
        if (!wearers.isEmpty()) him.getLookControl().setLookAt(wearers.getFirst(), 30, 30);
        Vec3 chest = him.position().add(0, 1.25, 0);
        if (age == 0) {
            say(e.returning ? "again" : "heard");
            SetPiecePayload.sendSeeded(e.level, Piece.INHERIT_SUPER, him.position(), chest, 1, him, 0, wearers.size());
            for (ServerPlayer p : wearers) SetPiecePayload.sendSeeded(e.level, Piece.INHERIT_FREE, p.position().add(0, 1.1, 0), chest, 1, p, 0, him.getId());
            sound(chest, SoundEvents.CONDUIT_AMBIENT, 2, 1.6F);
        }
        // Each suit answers as the ring reaches it.
        if (age < FREE_REACH) for (ServerPlayer p : wearers) if (age == Math.min(FREE_REACH - 1, 1 + (int) (p.distanceTo(him) / FREE_SWEEP))) sound(p.position(), SoundEvents.BEACON_POWER_SELECT, 1, 1.9F);
        if (age == FREE_REACH) {
            him.swing(Swing.DRINK, FREE_BOLT - FREE_REACH);
            PowerSounds.play(e.level, chest, "electrokinesis", PowerCue.CHARGE, 2.2F);
        }
        if (age == FREE_BOLT) {
            PowerSounds.play(e.level, chest, "electrokinesis", PowerCue.HEAVY, 2.5F);
            sound(chest, SoundEvents.LIGHTNING_BOLT_THUNDER, 2, 1.5F);
            for (ServerPlayer p : wearers) {
                sound(p.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 1.4F, 1.3F);
                CameraShakePayload.sendAround(e.level, p.position(), 14, 0.5F, 14);
            }
        }
        // It goes out of them as evenly as the bolts are drawn, and every suit is empty on the same tick.
        if (age >= FREE_BOLT && age < FREE_DRY) {
            int left = FREE_DRY - age;
            for (ServerPlayer p : wearers) if (e.suits.drawOut(p, (left - 1) / (float) left, FREE_TICKS - age + SuitDrain.HOLDS)) drained.add(p.getUUID());
            if ((age - FREE_BOLT) % 9 == 4) PowerSounds.play(e.level, chest, "electrokinesis", PowerCue.IMPACT, 1.4F);
            if ((age - FREE_BOLT) % 12 == 0) CameraShakePayload.sendAround(e.level, chest, 40, 0.18F, 12);
        }
        if (age == FREE_DRY) {
            him.swing(Swing.SURGE, FREE_BURST - FREE_DRY);
            for (ServerPlayer p : wearers) { sound(p.position(), SoundEvents.BEACON_DEACTIVATE, 1.2F, 1.5F); SylarVoice.narrate(p, "endgame.heroesevolved.suit.flat"); }
        }
        if (age == FREE_BURST) {
            him.supercharged(true);
            PowerSounds.play(e.level, chest, "electrokinesis", PowerCue.HEAVY, 3);
            sound(chest, SoundEvents.TRIDENT_THUNDER.value(), 2.4F, 0.9F);
            sound(chest, SoundEvents.BEACON_ACTIVATE, 2, 1.7F);
            CameraShakePayload.sendAround(e.level, chest, 90, 0.7F, 18);
        }
        if (age == FREE_LINE) say(e.returning ? "again_taken" : "taken");
        return age >= FREE_TICKS;
    }

    /** While he says his last words: their suits are as empty when he is done as when he began, and for as long into his fight. */
    void keeps() { for (UUID id : drained) e.suits.keep(id, SuitDrain.HOLDS); }

    /** All of it in one tick, for a party that has seen enough: their suits are empty, and he has it. */
    void atOnce() {
        if (age >= FREE_BURST) return;
        for (ServerPlayer p : wearers()) if (e.suits.drawOut(p, 0, SuitDrain.HOLDS)) drained.add(p.getUUID());
        age = FREE_BURST;
        if (!drained.isEmpty() && e.sylar != null) e.sylar.supercharged(true);
    }

    private void say(String line) {
        for (ServerPlayer p : e.audience()) Speech.say(p, e.sylar, SylarVoice.NAME, SylarVoice.VOICE, Component.translatable("endgame.heroesevolved.free." + line), false, ARENA_RADIUS * 2);
    }
    private void sound(Vec3 at, SoundEvent sound, float volume, float pitch) { e.level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch); }

    /** For the admin console. */
    String status() { return "He is taking the charge out of " + heard.size() + (heard.size() == 1 ? " suit (" : " suits (") + Math.max(0, age) + " / " + FREE_TICKS + " ticks)"; }
}
