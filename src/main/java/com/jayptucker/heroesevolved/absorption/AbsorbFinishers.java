package com.jayptucker.heroesevolved.absorption;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Takedowns;
import com.jayptucker.heroesevolved.combat.Takedowns.Run;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * Power Absorption's finishers (with nothing held; holding a power, you finish with that power's). All three end with
 * the same reward: the wait before taking another power is over, and the absorber heals a little.
 *
 * <ul>
 *   <li><b>Heart Rip</b> (its signature): a palm driven into the foe's chest, the fingers close on its heart, and the
 *   light of it is torn out and drawn into yours.</li>
 *   <li><b>Drawn Out</b>: the hand held out and the foe held up on the thread while everything it is runs out of it, the
 *   colour going from it with it; then the last of it snaps free.</li>
 *   <li><b>Hollow</b>: the far hand closes, and the foe goes grey from the chest outward and crumbles to ash.</li>
 * </ul>
 *
 * <p>{@code AbsorbArt} draws them: bound to the foe, origin its feet, target yours, scale its height, your id in the seed.</p>
 */
public final class AbsorbFinishers {
    /** Heart Rip: the palm in by {@code IN}, the fingers closed by {@code CLOSED}, torn out on {@code LAND}. */
    public static final int RIP_IN = 5, RIP_CLOSED = 12, RIP_LAND = 20, RIP_TICKS = 30;
    /** Drawn Out: lifted by {@code LIFTED}; it drains until {@code LAND}. */
    public static final int DRAWN_LIFTED = 8, DRAWN_LAND = 30, DRAWN_TICKS = 38;
    /** Hollow: the hand closes by {@code CLOSED}; grey spreads until {@code LAND}, then it falls apart. */
    public static final int HOLLOW_CLOSED = 6, HOLLOW_LAND = 22, HOLLOW_TICKS = 34;
    /** What every finish gives back. */
    public static final float REWARD_HEAL = 4;

    private AbsorbFinishers() {}

    private static void hit(Run run) {
        ServerPlayer p = run.player;
        Takedowns.strike(run, damage -> StyleHits.hurt(run.target, p.damageSources().indirectMagic(p, p), damage));
        Takedowns.spill(run, (other, amount) -> StyleHits.hurt(other, p.damageSources().indirectMagic(p, p), amount));
    }

    private static void reward(Run run) {
        ServerPlayer p = run.player;
        CooldownService.reset(p, AbsorptionService.STEAL);
        StyleOps.heal(p, REWARD_HEAL);
    }

    public static final Takedowns.Finisher HEART_RIP = new Takedowns.Finisher() {
        @Override public ResourceLocation power() { return ModAbilities.ABSORPTION_ID; }
        @Override public String id() { return "heart_rip"; }
        @Override public int ticks() { return RIP_TICKS; }
        @Override public int landAt() { return RIP_LAND; }

        @Override public void start(Run run) {
            ServerPlayer p = run.player;
            Takedowns.show(run.level(), Piece.FINISH_HEART_RIP, run.anchor, p.position(), Math.max(.6F, run.target.getBbHeight()), run.target, p.getId());
            ArmPosePayload.show(p, ArmPose.ABSORB_PRESS, RIP_LAND);
            Takedowns.sound(run, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1F, 1.1F);
        }

        @Override public void tick(Run run) {
            int age = run.age();
            if (age == RIP_IN) {
                Takedowns.flinch(run.target);
                Takedowns.sound(run, run.anchor, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .6F);
            }
            if (age == RIP_CLOSED) Takedowns.sound(run, run.anchor, SoundEvents.WARDEN_HEARTBEAT, 1.2F, 1.6F);
            if (age == RIP_LAND) ArmPosePayload.show(run.player, ArmPose.ABSORB_TAKE, (int) AbsorbMotion.SETTLED);
        }

        @Override public void land(Run run) {
            hit(run);
            Takedowns.sound(run, run.anchor, SoundEvents.SCULK_SHRIEKER_SHRIEK, .5F, 1.4F);
            Takedowns.sound(run, run.player.position(), SoundEvents.BEACON_POWER_SELECT, 1F, .6F);
        }

        @Override public void reward(Run run) { AbsorbFinishers.reward(run); }
    };

    public static final Takedowns.Finisher DRAWN_OUT = new Takedowns.Finisher() {
        @Override public ResourceLocation power() { return ModAbilities.ABSORPTION_ID; }
        @Override public String id() { return "drawn_out"; }
        @Override public int ticks() { return DRAWN_TICKS; }
        @Override public int landAt() { return DRAWN_LAND; }

        @Override public void start(Run run) {
            ServerPlayer p = run.player;
            Takedowns.show(run.level(), Piece.FINISH_DRAWN_OUT, run.anchor, p.position(), Math.max(.6F, run.target.getBbHeight()), run.target, p.getId());
            ArmPosePayload.show(p, ArmPose.ABSORB_DRAW, 14);
            Takedowns.sound(run, run.anchor, SoundEvents.SCULK_CATALYST_BLOOM, 1F, .5F);
        }

        @Override public void tick(Run run) {
            int age = run.age();
            if (age < DRAWN_LAND && age % 10 == 0) {
                ArmPosePayload.show(run.player, ArmPose.ABSORB_DRAW, 14);
                Takedowns.sound(run, run.anchor, SoundEvents.SCULK_CATALYST_BLOOM, .8F, .6F + age / 40F);
            }
            if (age == DRAWN_LIFTED) Takedowns.flinch(run.target);
            if (age == DRAWN_LAND) ArmPosePayload.show(run.player, ArmPose.ABSORB_TAKE, (int) AbsorbMotion.SETTLED);
        }

        @Override public void land(Run run) {
            hit(run);
            Takedowns.sound(run, run.anchor, SoundEvents.BEACON_DEACTIVATE, 1F, .6F);
            CameraShakePayload.sendAround(run.level(), run.anchor, 16, .2F, 5);
        }

        @Override public void reward(Run run) { AbsorbFinishers.reward(run); }
    };

    public static final Takedowns.Finisher HOLLOW = new Takedowns.Finisher() {
        @Override public ResourceLocation power() { return ModAbilities.ABSORPTION_ID; }
        @Override public String id() { return "hollow"; }
        @Override public int ticks() { return HOLLOW_TICKS; }
        @Override public int landAt() { return HOLLOW_LAND; }
        @Override public double reach() { return 6; }

        @Override public void start(Run run) {
            ServerPlayer p = run.player;
            Takedowns.show(run.level(), Piece.FINISH_HOLLOW, run.anchor, p.position(), Math.max(.6F, run.target.getBbHeight()), run.target, p.getId());
            ArmPosePayload.show(p, ArmPose.ABSORB_GRIP, HOLLOW_LAND);
            Takedowns.sound(run, run.anchor, SoundEvents.SCULK_CATALYST_BLOOM, 1F, .4F);
        }

        @Override public void tick(Run run) {
            if (run.age() == HOLLOW_CLOSED) {
                Takedowns.flinch(run.target);
                Takedowns.sound(run, run.anchor, SoundEvents.WARDEN_HEARTBEAT, 1.2F, .6F);
            }
        }

        @Override public void land(Run run) {
            hit(run);
            Takedowns.sound(run, run.anchor, SoundEvents.SAND_BREAK, 1.2F, .6F);
            Takedowns.sound(run, run.anchor, SoundEvents.SOUL_ESCAPE.value(), 1F, .8F);
        }

        @Override public void reward(Run run) { AbsorbFinishers.reward(run); }
    };
}
