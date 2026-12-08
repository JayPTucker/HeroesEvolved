package com.jayptucker.heroesevolved.absorption;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.mimicry.MimicGeometry;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Heartstrings (Power Absorption, The Heart's signature): a string of crimson light runs from the absorber's heart into
 * every foe in sight within {@link #LINK} blocks (six at most) and hooks it by {@link #STRUNG}. For the five seconds it
 * holds, every {@link #PULSE} ticks each strung foe gives up a bead of what keeps it going: {@link #bite} damage as the
 * bead leaves it, and the absorber heals {@link #HEAL} for each ({@link #HEAL_CAP} a pulse at most) as the beads reach
 * the heart, {@link AbsorbGeometry#BEAD_TRAVEL} ticks later. A strung foe is slowed, and a foe with a power has it
 * quieted while it hangs on the string (by the absorber's own quiet, so they could still draw it out). At {@link #HOLD},
 * or on a second press, every string is torn out: {@link #tear} each, and the foe is pulled off its feet toward the
 * absorber.
 *
 * <p>The strings are the telegraph: a foe that gets {@link #SNAP} blocks away or behind a wall snaps its string and takes
 * nothing more. {@code AbsorbArt.strings} draws each string (re-sent every {@link #RESEND} ticks, so a string torn early
 * is gone within half a second) and {@code AbsorbArt.tear} the tearing or snapping; both are bound to the absorber with
 * the foe's id in the seed.</p>
 */
public final class Heartstrings {
    public static final String ID = "heartstrings";
    /** The strings hook their foes by here; the drawing shoots them out from the heart until then. */
    public static final int STRUNG = 6;
    /** A string is re-sent this often; a bead goes with every second sending. */
    public static final int RESEND = 10, PULSE = 20;
    /** Pulses land at {@code PULSE}, {@code 2 * PULSE} ... {@code 5 * PULSE}; the strings tear at {@code HOLD}. */
    public static final int PULSES = 5, HOLD = PULSE * PULSES + RESEND;
    public static final double LINK = 12, SNAP = 16;
    public static final int MOST = 6;
    public static final float HEAL = 1, HEAL_CAP = 3;
    /** How long a strung foe stays slowed and quiet after each pulse (so it lasts until the next). */
    static final int HELD = PULSE + 6;

    private Heartstrings() {}

    /** Each bead: 1 + tier / 4. */
    public static float bite(int tier) { return 1 + tier / 4F; }

    /** The tear: 4 + tier. */
    public static float tear(int tier) { return 4 + tier; }

    /** Whether this age is a pulse (a bead leaves every strung foe). */
    public static boolean pulse(int age) { return age > 0 && age % PULSE == 0 && age <= PULSE * PULSES; }

    static List<LivingEntity> strung(ServerPlayer p) {
        List<LivingEntity> out = new ArrayList<>(Signatures.foes(p, MimicGeometry.heart(p, 1), LINK, true));
        return out.size() > MOST ? new ArrayList<>(out.subList(0, MOST)) : out;
    }

    /** Refused with nobody to string; the refusal names the reach. */
    public static boolean canUse(ServerPlayer p) {
        if (!strung(p).isEmpty()) return true;
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable("absorption.heroesevolved.no_foes_near", (int) LINK), true);
        return false;
    }

    public static boolean activate(ServerPlayer p, int tier) {
        List<LivingEntity> foes = strung(p);
        if (foes.isEmpty()) return false;
        Run run = new Run(p, tier, foes);
        if (!Signatures.start(ID, run)) return false;
        run.show(2);
        ArmPosePayload.show(p, ArmPose.ABSORB_DRAW, RESEND + 4);
        sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.2F, .8F);
        sound(p, p.position(), SoundEvents.SCULK_CATALYST_BLOOM, 1, .7F);
        return true;
    }

    static final class Run extends Signatures.Run {
        final List<LivingEntity> foes;
        /** Heals still travelling to the heart. */
        final List<Due> due = new ArrayList<>();
        int pulses, torn;

        Run(ServerPlayer player, int tier, List<LivingEntity> foes) { super(player, tier); this.foes = new ArrayList<>(foes); }

        /** Sends every string: 2 the first time (they shoot out), 1 with a bead, .5 plain. */
        void show(float kind) {
            Vec3 heart = MimicGeometry.heart(player, 1);
            for (LivingEntity foe : foes)
                SetPiecePayload.sendSeeded(level, Piece.ABSORB_STRINGS, MimicGeometry.chest(foe, 1), heart, kind, player, 0, foe.getId());
        }

        @Override protected boolean tick() {
            for (LivingEntity foe : List.copyOf(foes)) {
                boolean gone = !foe.isAlive() || foe.isRemoved() || foe.level() != level;
                if (gone || foe.distanceToSqr(player) > SNAP * SNAP
                        || !Signatures.clear(level, MimicGeometry.heart(player, 1), MimicGeometry.chest(foe, 1))) {
                    foes.remove(foe);
                    if (!gone) SetPiecePayload.sendSeeded(level, Piece.ABSORB_TEAR, MimicGeometry.chest(foe, 1), MimicGeometry.heart(player, 1), .5F, player, 0, foe.getId());
                }
            }
            for (Due d : List.copyOf(due))
                if (age >= d.at()) { due.remove(d); StyleOps.heal(player, d.amount()); }
            if (age >= HOLD) { tearAll(); arrive(); return false; }
            if (foes.isEmpty()) { ArmPosePayload.clearIf(player, ArmPose.ABSORB_DRAW); return !due.isEmpty(); }
            if (age % RESEND == 0) {
                boolean bead = pulse(age);
                show(bead ? 1 : .5F);
                ArmPosePayload.show(player, ArmPose.ABSORB_DRAW, RESEND + 4);
                if (bead) beads();
            }
            return true;
        }

        /** A bead from every strung foe: bitten now, healed as the beads arrive. */
        void beads() {
            pulses++;
            float healed = 0;
            for (LivingEntity foe : foes) {
                Signatures.hit(foe, player.damageSources().indirectMagic(player, player), bite(tier));
                if (!Signatures.boss(foe)) foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, HELD, 1));
                if (com.jayptucker.heroesevolved.mimicry.MimicryService.imprintOf(player, foe) != null) Dampening.quiet(player, foe, HELD);
                healed += HEAL;
            }
            healed = Math.min(healed, HEAL_CAP);
            if (healed > 0) due.add(new Due(age + AbsorbGeometry.BEAD_TRAVEL, healed));
            sound(player, player.position(), SoundEvents.WARDEN_HEARTBEAT, .8F, 1.1F);
            if (!foes.isEmpty()) sound(player, foes.get(0).position(), SoundEvents.SCULK_CATALYST_BLOOM, .6F, 1.3F);
        }

        @Override protected boolean press() {
            if (age < STRUNG) return false;
            tearAll();
            arrive();
            Signatures.end(ID, player);
            return true;
        }

        /** The beads already on their way arrive at once. */
        void arrive() {
            for (Due d : due) StyleOps.heal(player, d.amount());
            due.clear();
        }

        /** Every string torn out at once. */
        void tearAll() {
            if (foes.isEmpty()) return;
            Vec3 heart = MimicGeometry.heart(player, 1);
            for (LivingEntity foe : foes) {
                Vec3 chest = MimicGeometry.chest(foe, 1);
                SetPiecePayload.sendSeeded(level, Piece.ABSORB_TEAR, chest, heart, 1, player, 0, foe.getId());
                Signatures.hit(foe, player.damageSources().indirectMagic(player, player), tear(tier));
                Vec3 toward = player.position().subtract(foe.position());
                Vec3 pull = toward.lengthSqr() < 1e-4 ? Vec3.ZERO : toward.normalize().scale(.7);
                Signatures.fling(foe, new Vec3(pull.x, .35, pull.z));
                torn++;
            }
            foes.clear();
            ArmPosePayload.show(player, ArmPose.ABSORB_TAKE, 18);
            sound(player, player.position(), SoundEvents.WARDEN_SONIC_CHARGE, .5F, 1.8F);
            sound(player, player.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .6F);
            CameraShakePayload.sendAround(level, player.position(), LINK, .5F, 6);
        }
    }

    /** A heal on its way to the heart: the age it lands, and how much. */
    record Due(int at, float amount) {}

    private static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) {
        p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** For tests: the foes this caster has strung (empty when none is running). */
    public static List<LivingEntity> strungOf(ServerPlayer p) {
        Run run = Signatures.get(ID, p);
        return run == null ? List.of() : List.copyOf(run.foes);
    }

    /** For tests: the pulses so far (-1 when none is running). */
    public static int pulses(ServerPlayer p) {
        Run run = Signatures.get(ID, p);
        return run == null ? -1 : run.pulses;
    }
}
