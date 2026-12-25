package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.endgame.GraspGeometry.*;

/**
 * Sylar taking hold of everyone at once, on the server: the beginning of {@link LastCut} when they are all out of lives
 * ({@link GraspGeometry} has the beats and the places). Their own games lift them, as the film moves everyone in it; here
 * are their gestures, what is heard, what he says, and putting them right where a game didn't.
 */
final class Grasp {
    private final LastCut cut;
    final List<Held> held;
    /** The way he faces while he has them. */
    final Vec3 toward;
    /** Where it is, on the last cut's clock. */
    private int now = -GRASP;

    Grasp(LastCut cut, List<Held> held) {
        this.cut = cut;
        this.held = List.copyOf(held);
        this.toward = GraspGeometry.toward(held, cut.ground, cut.facing);
    }

    /** When he lets go of them, on the last cut's clock. */
    int drops() { return GraspGeometry.drops(cut.stabber != null); }

    /** Whether his hand has {@code p} off the ground now (time/Airborne: their game may not call that flying). */
    static boolean holds(ServerPlayer p) {
        LastCut cut = LastCut.now();
        if (cut == null || cut.grasp == null || !LastCut.watching(p)) return false;
        Grasp grasp = cut.grasp;
        return grasp.now > HOIST - GRASP && grasp.now < grasp.drops() + FALLS + 5 && grasp.find(p.getId()) != null;
    }

    @Nullable Held find(int who) {
        for (Held h : held) if (h.who() == who) return h;
        return null;
    }

    private List<ServerPlayer> players() {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : LastCut.scene()) if (p.level() == cut.level && p.isAlive() && !p.isSpectator() && find(p.getId()) != null) out.add(p);
        return out;
    }

    /** One tick of it, {@code t} on the last cut's clock: from below 0 until they are running to whoever the blade threw. */
    void tick(int t) {
        now = t;
        int u = t + GRASP, drops = drops();
        Vec3 him = cut.ground;
        if (u == SPEAKS) say("0");
        if (u == RAISES) sound(him, SoundEvents.BREEZE_INHALE, 2, .5F);
        if (u == SHUT) {
            // MUSIC HOOK (the user's own cue): he has all of them.
            sound(him, SoundEvents.ILLUSIONER_CAST_SPELL, 1.8F, .5F);
            for (Held h : held) sound(h.mark(), SoundEvents.WIND_CHARGE_BURST.value(), 1.1F, .55F);
            CameraShakePayload.sendAround(cut.level, him, 40, .25F, 8);
            HeroesEvolved.LOGGER.info("Sylar takes hold of all {} of them", held.size());
        }
        if (u == HOIST) for (Held h : held) sound(h.mark(), SoundEvents.BREEZE_JUMP, 1, .6F);
        if (u == ASKS) say("1");
        if (u > UP && t < drops && u % 14 == 0) sound(him, SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, .5F);
        if (t == drops) {
            cut.hush();
            sound(him, SoundEvents.GLASS_BREAK, 1.2F, .6F);
        }
        for (ServerPlayer p : players()) {
            boolean gone = p == cut.stabber && t >= LastCutGeometry.BLINK_OUT;
            if (gone) continue;
            if (u >= 1 && u < SHUT && (u - 1) % 20 == 0) ArmPosePayload.show(p, ArmPose.END_SPENT, SHUT - u + 6);
            if (u == SHUT) ArmPosePayload.show(p, ArmPose.END_HUNG, GRASP - SHUT + (p == cut.stabber ? LastCutGeometry.BLINK_IN : drops + FALLS) + 4);
            if (u == SHUT + 2) sound(p.position(), SoundEvents.PLAYER_HURT, .8F, .9F);
            p.fallDistance = 0;
            if (p == cut.stabber) continue;
            Held h = find(p.getId());
            if (t == drops + FALLS) {
                ArmPosePayload.show(p, ArmPose.END_SPENT, Math.max(24, LastCutGeometry.RUN - GETS_UP - t + 4));
                sound(h.mark(), SoundEvents.PLAYER_BIG_FALL, 1.2F, .8F);
            }
            if (t == drops + FALLS + 2 && p.position().distanceToSqr(h.mark()) > .8 * .8) EndBattle.place(p, cut.level, h.mark(), p.getYRot(), 4);
            if (t == Math.max(LastCutGeometry.RUN - GETS_UP, drops + FALLS + 24)) ArmPosePayload.show(p, ArmPose.END_SPENT_UP, GETS_UP + 4);
        }
        if (t == drops) CameraShakePayload.sendAround(cut.level, him, 40, .3F, 6);
    }

    /** It is over before its time (the console's skip): they are on the ground. */
    void end() {
        now = Integer.MAX_VALUE;
        for (ServerPlayer p : players()) {
            ArmPosePayload.clearIf(p, ArmPose.END_HUNG);
            ArmPosePayload.clearIf(p, ArmPose.END_SPENT);
            if (p != cut.stabber) EndBattle.place(p, cut.level, find(p.getId()).mark(), p.getYRot(), 4);
        }
    }

    private void say(String line) { for (ServerPlayer p : LastCut.scene()) SylarVoice.tell(p, cut.sylar, "endgame.heroesevolved.grasp." + line); }

    private void sound(Vec3 at, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        cut.level.playSound(null, at.x, at.y + 1, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }
}
