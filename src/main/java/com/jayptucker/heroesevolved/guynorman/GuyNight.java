package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.combat.BossScaling;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Guynorman on the last night (docs/guynorman.md, "The last night"): the whole of his fight, and the shield over it that he can't be beaten without. Each of his parts lasts until
 * the shield has grown once more ({@link Shield#open}), and every time it does the light goes out of his arm ({@link GuyFight#dark}). In between he reaches up for one of the three ribbons that
 * come down on the big mirror, and as long as he has hold of it the shield grows that much slower ({@link #has}): he lets go when he is hit hard enough.
 * <p>
 * It is the head of a {@link GuyFight} as {@link GuyKite} is, but this time he can be beaten. What happens between his parts, and at the end, is the story's ({@code reborn/LastNight}).
 */
public final class GuyNight {
    /** What is going on over him. */
    public interface Shield {
        /** Whether it has grown as often as it has to for {@code part} of his to be over. */
        boolean open(int part);
        /** {@code p} would have died of him. */
        void carried(ServerPlayer p);
        /** He has had enough in the yard: the arm takes him up the tower. */
        void climbs();
        /** He is beaten, up there. */
        void beaten();
        /** He has let go of the ribbon, or ({@code all}) has wound all of it in. */
        void lets(boolean all);
    }

    /** How long he leaves the ribbons alone, first and after each time; and how long one he has wound in all the way stays down. */
    static final int FIRST = 20 * 32, AGAIN = 20 * 38;
    public static final int DOWN = 20 * 25;

    private final GuyFight f;
    final Shield shield;
    /** Where the ribbons come down: the big mirror. */
    private final Vec3 mirror;
    private int next = FIRST, downUntil = -1000;
    private float slips;
    /** When whoever fights him was last told what they are waiting for. */
    private int told = -1000;

    GuyNight(GuyFight f, Vec3 mirror, Shield shield) {
        this.f = f;
        this.mirror = mirror;
        this.shield = shield;
    }

    /** Whether one of the ribbons isn't pushing: he has it in his hand, or has pulled it all the way down. */
    public boolean has() { return winding() || f.clock < downUntil; }
    private boolean winding() { return f.act == GuyAct.WINDS && f.age() >= f.windup; }

    /** He goes for one if it is time: with nothing hanging, and not once he is up there with the mirror right over him. True if he has. */
    boolean goes(List<ServerPlayer> in) {
        // (On the last tick of his rest: on the one after it he is already in the middle of something else.)
        if (f.part == 3 || f.clock < next || f.rest > 1 || has()) return false;
        if (!f.gone(GuyBlade.TIME) && f.things.stream().anyMatch(t -> GuyMoves.hangs(f, t))) { GuyMoves.begin(f, GuyAct.CLOSE, in.getFirst()); return true; }
        f.turns(mirror, 9);
        if (f.off(mirror) > 6) return true;
        slips = 0;
        f.to(GuyAct.WINDS, GuyGeometry.TAKES, null);
        f.sound(f.him.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, .6F);
        for (ServerPlayer p : f.fighters()) p.displayClientMessage(Component.translatable("guynorman.heroesevolved.night.winds").withStyle(ChatFormatting.GREEN), true);
        return true;
    }
    /** One tick of him with it in his hands. */
    void tick(int age) {
        f.turns(mirror, 9);
        int in = age - GuyGeometry.TAKES;
        if (in == 0) f.sound(f.him.arm(), SoundEvents.CONDUIT_ACTIVATE, 1.8F, .6F);
        if (in >= 0 && in % GuyMotion.PULL == 6) f.sound(f.him.arm(), SoundEvents.LEASH_KNOT_PLACE, 2, .5F + .3F * in / GuyGeometry.WINDS);
        if (age < GuyGeometry.WINDS) return;
        downUntil = f.clock + DOWN;
        next = downUntil + AGAIN / 2;
        f.sound(f.him.arm(), SoundEvents.CONDUIT_DEACTIVATE, 2, .6F);
        shield.lets(true);
        f.to(GuyAct.SPENT, 0, null);
    }
    /** A blow of {@code amount} on him while he has it; whether he has let go for it. */
    boolean struck(float amount) {
        if (!winding()) return false;
        slips += amount;
        if (slips < GuyGeometry.GRIP * BossScaling.lockScale(f.weight)) return false;
        lets();
        return true;
    }
    /** It is off through his fingers. */
    void lets() {
        next = f.clock + AGAIN;
        downUntil = -1000;
        if (!winding()) return;
        f.sound(f.him.arm(), SoundEvents.CROSSBOW_SHOOT, 2, .6F);
        f.sound(mirror, SoundEvents.BEACON_ACTIVATE, 3, 1.2F);
        shield.lets(false);
        f.to(GuyAct.SPENT, 0, null);
    }
    /** How much of a hold he has on it, 1 to 0. */
    public float hold() { return winding() ? Mth.clamp(1 - slips / (GuyGeometry.GRIP * BossScaling.lockScale(f.weight)), 0, 1) : 0; }

    /** They have done all they can to him until it grows: they are told so, now and then. */
    void waits() {
        if (f.clock - told < 20 * 12) return;
        told = f.clock;
        for (ServerPlayer p : f.fighters()) p.displayClientMessage(Component.translatable("guynorman.heroesevolved.night.waits").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }
}
