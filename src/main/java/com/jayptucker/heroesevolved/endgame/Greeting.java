package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endgame.SealGeometry.Move;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.jayptucker.heroesevolved.endportal.PlungeGeometry.*;

/**
 * The Dragon speaks to whoever was just spat out onto its island (docs/the-living-seal.md, "The Dragon speaks"; the user,
 * December 22, 2026): after the titles ({@code endportal/ChapterGeometry}) it comes down out of the dark before them, bows its head to look at them, says what it has to say,
 * rears and roars, and goes up; then the fight is on. The fight's first stage ({@link EndBattle#GREETING}) is this, and
 * the console shows it on its own with a stand-in ({@code endportal/GreetingRehearsal}). Beats are {@code PlungeGeometry}'s;
 * its body's language is {@link DragonPose}'s, from the {@link SealView} this hands out.
 *
 * <p><b>Nothing here may give away who it is.</b> Nobody knows until the reveal: no name, no laugh, nothing of the
 * powers it holds or of having met them.</p>
 */
public final class Greeting {
    public static final int LINES = 4;
    private static final String LINE = "endgame.heroesevolved.greeting.";
    public static final Component NAME = Component.translatable("endgame.heroesevolved.greeting.name").withStyle(ChatFormatting.LIGHT_PURPLE);
    /** How low it speaks (a hundredth of the box's own pitch), and the breath between two lines (ticks). */
    private static final int VOICE = 50, GAP = 10;

    /** The one the console is showing someone: it breaks nothing and hurts nobody, as the real one in its fight. */
    private static EnderDragon standIn;

    private final ServerLevel level;
    private final EnderDragon dragon;
    private final Vec3 in, stand;
    private final Supplier<List<ServerPlayer>> people;
    private final List<Integer> words = spoken();
    /** When it has done speaking: what is left is counted from here. */
    private int last = words.getLast();
    private int t;
    private boolean begun, hushed, over, changed;
    private String was = "";

    /** @param at the ground they are standing on, {@code in} the way from there to the island's middle */
    public Greeting(ServerLevel level, EnderDragon dragon, Vec3 at, Vec3 in, Supplier<List<ServerPlayer>> people) {
        this.level = level;
        this.dragon = dragon;
        this.in = in;
        this.people = people;
        Vec3 before = stands(at, in);
        stand = new Vec3(before.x, EndGeometry.waveHeight(level, before.x, before.z, at.y + .1) - .1, before.z);
        hold();
    }

    /** When it says each line and, last, when it has done, as long as nobody cuts it short: its music is written to these ({@code endportal/GreetingScore}). */
    static List<Integer> spoken() {
        List<Integer> at = new ArrayList<>(List.of(SPEAKS));
        for (int i = 0; i < LINES; i++) at.add(at.getLast() + Speech.ticks(line(i)) + GAP);
        return at;
    }

    public static Component line(int i) { return Component.translatable(LINE + i); }
    /** When each line begins and, last, when it has done: for the film. */
    public List<Integer> words() { return List.copyOf(words); }
    /** The ground it lands on. */
    public Vec3 stand() { return stand; }
    /** How long the whole of it is. */
    public int length() { return last + FIGHTS; }
    public int t() { return t; }
    public boolean speaking() { return begun && !over; }
    /** (The console's.) */
    public static boolean standIn(EnderDragon dragon) { return standIn != null && standIn == dragon; }
    public static void standIn(EnderDragon dragon, boolean now) { if (now) standIn = dragon; else if (standIn == dragon) standIn = null; }

    /** They are all down: the titles, and here it comes. */
    public void begin() { begun = changed = true; }

    /** Everyone has seen enough: it says no more, and goes up now. */
    public void skip() {
        if (over) return;
        hush();
        // Still on its way down, it never lands.
        if (!begun || t < LANDS) over = true;
        else if (t < last + LEAVES - Move.TAKEOFF.windup) { last = t - LEAVES + Move.TAKEOFF.windup; changed = true; }
    }

    /** What it is saying leaves the box. */
    public void hush() {
        hushed = true;
        // (Nobody else says anything to them while it does.)
        if (t >= SPEAKS) for (ServerPlayer p : people.get()) {
            Dialogue.Talk talk = Dialogue.of(p);
            if (talk != null && talk.passing()) Dialogue.end(talk);
        }
    }

    /** Whether what clients should show of it has changed since this was last asked. */
    public boolean changed() {
        SealView now = view(SealView.EMPTY);
        String is = now.action() + "/" + now.flags();
        boolean out = changed || !is.equals(was);
        was = is;
        changed = false;
        return out;
    }

    /** One server tick; true once the fight is on. */
    public boolean tick() {
        if (over) return true;
        if (dragon.isRemoved() || !dragon.isAlive()) return true;
        if (!begun) {
            hold();
            return people.get().isEmpty();
        }
        // Nobody left to say it to.
        if (!hushed && people.get().isEmpty()) { skip(); if (over) return true; }
        t++;
        int after = t - last;
        carry(t < LANDS ? comes(stand, in, t) : after < LEAVES ? stand : leaves(stand, in, after - LEAVES));
        beats(after);
        return after >= FIGHTS;
    }

    private void beats(int after) {
        Vec3 head = dragon.head.position();
        if (t == COMES + 2) sound(dragon.position(), SoundEvents.ENDER_DRAGON_GROWL, 9, .6F);
        if (t >= COMES && t < LANDS && (t - COMES) % 13 == 6) sound(dragon.position(), SoundEvents.ENDER_DRAGON_FLAP, 5, .7F);
        if (t == LANDS) {
            CameraShakePayload.sendAround(level, stand, 90, .55F, 22);
            sound(stand, SoundEvents.GENERIC_EXPLODE.value(), 4, .45F);
            sound(stand, SoundEvents.WARDEN_STEP, 3, .5F);
            SetPiecePayload.sendSeeded(level, Piece.END_BATTLE_IMPACT, stand.add(0, .2, 0), stand, 6, null, 0, 0);
        }
        if (t == BOWED - 12) sound(head, SoundEvents.ENDER_DRAGON_AMBIENT, 2.5F, .5F);
        if (after < 0 && !hushed) for (int i = 0; i < LINES; i++) if (t == words.get(i)) {
            // (Under the words and under their music: at this pitch it goes on for as long as a line does.)
            sound(head, SoundEvents.ENDER_DRAGON_AMBIENT, .7F, .42F + .03F * i);
            for (ServerPlayer p : people.get()) Speech.voice(p, NAME, VOICE, line(i), false);
        }
        if (hushed && after < LEAVES - 1) return;
        if (after == REARS) sound(head, SoundEvents.ENDER_DRAGON_AMBIENT, 3, .5F);
        if (after == ROARS) {
            sound(head, SoundEvents.ENDER_DRAGON_GROWL, 9, .75F);
            sound(head, SoundEvents.RAVAGER_ROAR, 5, .5F);
            CameraShakePayload.sendAround(level, stand, 90, .6F, 34);
        }
        if (after >= LEAVES && (after - LEAVES) % 11 == 0) sound(dragon.position(), SoundEvents.ENDER_DRAGON_FLAP, 6, .75F);
    }

    /** Out past the middle, where nobody is looking, until it is time. */
    private void hold() { carry(comes(stand, in, 0)); }

    /** The body goes to {@code to}, facing them, sent to every client this tick (endgame/SealFight, "place"). */
    private void carry(Vec3 to) {
        if (dragon.getPhaseManager().getCurrentPhase().getPhase() != EnderDragonPhase.HOVERING) dragon.getPhaseManager().setPhase(EnderDragonPhase.HOVERING);
        Vec3 by = to.subtract(dragon.position());
        dragon.setPos(to);
        dragon.setDeltaMovement(by.lengthSqr() > 400 ? Vec3.ZERO : by);
        dragon.hasImpulse = true;
        float yaw = SealGeometry.yaw(in.reverse());
        dragon.setYRot(yaw);
        dragon.setYHeadRot(yaw);
        dragon.yBodyRot = yaw;
    }

    /** Whether it stands on the ground now. */
    public boolean grounded() { return begun && t >= LANDS && t - last < LEAVES; }

    /** What clients pose its body by, over {@code base} (the fight's own: its knots). */
    public SealView view(SealView base) {
        int action = -1, age = 0, windup = 0, flags = grounded() ? 0 : SealView.AIRBORNE, after = t - last;
        if (begun && t >= COMES && t < LANDS + 26) {
            // Wings held wide all the way down, thrown up as it lands.
            action = Move.DESCENT.ordinal(); age = t - COMES; windup = LANDS - COMES - 1;
        } else if (after >= LEAVES - Move.TAKEOFF.windup) {
            action = Move.TAKEOFF.ordinal(); age = after - LEAVES + Move.TAKEOFF.windup; windup = Move.TAKEOFF.windup;
        } else if (after >= REARS && !hushed) {
            action = Move.ROAR.ordinal(); age = after - REARS; windup = ROARS - REARS;
        }
        if (begun && t >= BOWED - 24 && after < REARS && !hushed) flags |= SealView.BOWED;
        if (!hushed) for (int i = 0; i < LINES; i++) if (t >= words.get(i) && t < words.get(i) + DialogueTiming.ticks(line(i).getString())) flags |= SealView.TALKING;
        return new SealView(action, age, windup, flags, 0, 0, -1, 0, base.knots(), base.health(), base.at());
    }

    private void sound(Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, Mth.clamp(pitch, .3F, 2));
    }
}
