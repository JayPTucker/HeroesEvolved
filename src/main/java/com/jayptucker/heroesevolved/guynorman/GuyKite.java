package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.turning.Masts;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/**
 * Guynorman at the third mast (docs/guynorman.md, "He comes for the light"): to him the green light over it is the string of a kite, and Lily is
 * on the end of it. He winds it in hand over hand, and has to be made to let go, {@link GuyGeometry#GRIPS} times: by hitting him while his hands are
 * full, or by any power used at the mast's foot, which pulls it back up. In between he fights with nothing but the arm and what it does to a blow,
 * so this is where that is learnt. Left to it he winds in all of it, finds nobody, and begins again.
 * <p>
 * It is the head of a {@link GuyFight} as {@link GuyErrand} is: he can't be beaten here, only be made to let go. What it is all for is the {@link Light}'s.
 */
public final class GuyKite {
    /** Whose light it is. */
    public interface Light {
        void says(Said what);
        /** {@code p} would have died of him: they are somewhere clear of him now, and may come back in a while. */
        void carried(ServerPlayer p);
        /** He has let go of it for the last time. */
        void free();
    }
    /** What he says while he is at it. */
    public enum Said { COMES, NEARLY, ONLY_UP_THERE, NOBODY }

    private final GuyFight f;
    private final Light light;
    private final GuyFeet feet;
    /** Where he winds it in, and the mast's foot. */
    private final Vec3 stands, foot;
    /** How often he still has to be made to let go, and how far along that is this time. */
    private int grips = GuyGeometry.GRIPS;
    private float slips;
    /** When he remembers it again. */
    private int next;
    /** Whether he has said what he is here for, and whether the blow he came with has landed again. */
    private boolean told, twice;
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("guynorman.heroesevolved.kite"), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);

    GuyKite(GuyFight f, Vec3 stands, Vec3 foot, Light light) {
        this.f = f;
        feet = new GuyFeet(f);
        this.stands = stands;
        this.foot = foot;
        this.light = light;
        next = 130;
    }

    public int grips() { return grips; }
    public Vec3 foot() { return foot; }
    Light light() { return light; }
    /** Whether he has it in his hand. */
    boolean has() { return f.act == GuyAct.WINDS && f.age() >= f.windup; }
    /** How much of a hold he has on it, 1 to 0. */
    public float hold() { return Mth.clamp((grips - (has() ? slips / most() : 0)) / GuyGeometry.GRIPS, 0, 1); }
    private float most() { return GuyGeometry.GRIP * BossScaling.lockScale(f.weight); }

    // ------------------------------------------------------------------
    // What next
    // ------------------------------------------------------------------

    /** He is standing there with nothing going on. */
    void thinks(List<ServerPlayer> in) {
        if (f.rest > 0) f.rest--;
        if (f.clock >= next) { goes(in); return; }
        ServerPlayer p = in.stream().min(Comparator.comparingDouble(q -> q.distanceToSqr(f.him))).orElse(null);
        if (p == null) return;
        f.turns(p.position(), 6);
        if (f.rest > 0) return;
        // He told them so: whatever he does to anybody after it, the first thing is that it comes down again.
        if (!twice) {
            twice = true;
            if (hangs()) { GuyMoves.begin(f, GuyAct.CLOSE, p); return; }
        }
        GuyAct act = GuyMoves.choose(f, p);
        if (act != null) { GuyMoves.begin(f, act, p); return; }
        double far = GuyGeometry.flat(p.position(), f.him.position());
        if (far > 3.4) feet.steps(p.position(), Math.min(GuyGeometry.WALKS[0], far - 3.4));
    }
    /** Back to the light. Whatever still hangs he lets fall first: he needs the hand. */
    private void goes(List<ServerPlayer> in) {
        if (!in.isEmpty() && f.rest <= 0 && hangs()) { GuyMoves.begin(f, GuyAct.CLOSE, in.getFirst()); return; }
        double far = GuyGeometry.flat(stands, f.him.position());
        Vec3 to = far > .4 ? stands : foot;
        f.turns(to, 9);
        if (far > .4) { if (f.off(to) < 70) feet.steps(stands, Math.min(GuyErrand.COMES, far)); return; }
        if (f.off(foot) > 5) return;
        slips = 0;
        f.to(GuyAct.WINDS, GuyGeometry.TAKES, null);
        f.sound(f.him.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, .6F);
        for (ServerPlayer p : f.fighters()) p.displayClientMessage(Component.translatable("guynorman.heroesevolved.kite.winds").withStyle(ChatFormatting.GREEN), true);
        if (!told) { told = true; light.says(Said.COMES); }
    }

    private boolean hangs() { return !f.gone(GuyBlade.TIME) && f.things.stream().anyMatch(t -> GuyMoves.hangs(f, t)); }

    /** One tick of him with it in his hands. */
    void tick(int age) {
        f.turns(foot, 9);
        int in = age - GuyGeometry.TAKES;
        if (in == 0) f.sound(f.him.arm(), SoundEvents.CONDUIT_ACTIVATE, 1.8F, .6F);
        if (in >= 0 && in % GuyMotion.PULL == 6) f.sound(f.him.arm(), SoundEvents.LEASH_KNOT_PLACE, 2, .5F + .3F * in / GuyGeometry.WINDS);
        if (age < GuyGeometry.WINDS) return;
        // All of it, and there is nobody on the end.
        next = f.clock + GuyGeometry.FORGETS_IT;
        light.says(Said.NOBODY);
        f.sound(f.him.arm(), SoundEvents.CONDUIT_DEACTIVATE, 2, .6F);
        f.to(GuyAct.SPENT, 0, null);
    }

    // ------------------------------------------------------------------
    // Made to let go
    // ------------------------------------------------------------------

    /** A blow of {@code amount} on him; whether he has let go for it. */
    boolean struck(float amount) { return has() && slips(amount); }
    /** {@code p} has used a power that cost {@code cost}: at the foot of the mast it goes into the light, and that pulls. Whether it did. */
    boolean used(ServerPlayer p, int cost) {
        if (!has() || GuyGeometry.flat(p.position(), foot) > Masts.REACH) return false;
        slips(cost * GuyGeometry.PULLS_BACK);
        f.sound(foot, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.4F, 1 + .5F * slips / most());
        return true;
    }
    private boolean slips(float by) {
        slips += by;
        if (slips < most()) return false;
        grips--;
        slips = 0;
        next = f.clock + GuyAct.DROPPED.length + GuyGeometry.FORGETS_IT;
        f.sound(f.him.arm(), SoundEvents.CONDUIT_DEACTIVATE, 2, 1.2F);
        f.sound(f.him.arm(), SoundEvents.CROSSBOW_SHOOT, 2, .5F);
        CameraShakePayload.sendAround(f.level, f.him.position(), 32, .4F, 10);
        f.to(GuyAct.DROPPED, 0, null);
        if (grips <= 0) { light.free(); return true; }
        light.says(grips == 1 ? Said.ONLY_UP_THERE : Said.NEARLY);
        return true;
    }

    void bars(List<ServerPlayer> in) {
        bar.setProgress(hold());
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!in.contains(p)) bar.removePlayer(p);
        for (ServerPlayer p : in) bar.addPlayer(p);
    }
    void close() { bar.removeAllPlayers(); }

    /** He lets go now, whatever anybody has done (the console). */
    void lets() { slips(most()); }
}
