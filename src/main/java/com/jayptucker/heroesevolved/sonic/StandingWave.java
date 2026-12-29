package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Standing Wave (Sonic Resonance, Resonant Breaker signature): a column of sound up to 24 blocks away, and for {@link #BEATS} seconds
 * everything in it stands still. It's a note, so its own ring crosses theirs; and where two rings cross inside it they don't go by, they
 * stay, as bars, and hit whoever's on one every {@link #PERIOD} ticks. Whoever isn't is drawn in. On the fifth beat, or a second press,
 * it breaks: 6 + tier to everyone in it, thrown out. {@code SonicArt.standing} and {@code SonicArt.breakWave} read these numbers.
 */
public final class StandingWave {
    public static final String ID = "standing_wave";
    public static final int PERIOD = 20, BEATS = 5;
    public static final double RADIUS = 6, HEIGHT = 6;
    /** How near a bar somebody has to be, and how many of them stay. */
    public static final double BAR = 1.3;
    private static final int BARS = 14;

    private StandingWave() {}

    public static boolean canUse(ServerPlayer p) { return !Notes.NOTES.spent(p) && !p.isUnderWater(); }

    public static boolean activate(ServerPlayer p, int tier) {
        BlockPos aim = ExpansionSkills.aim(p);
        Vec3 base = new Vec3(aim.getX() + .5, aim.getY() + 1, aim.getZ() + .5);
        if (!p.serverLevel().hasChunkAt(aim) || base.distanceToSqr(p.position()) > 24 * 24) return false;
        Run run = new Run(p, tier, base);
        if (!Signatures.start(ID, run)) return false;
        run.show(0);
        Note mid = new Note(p, Note.Kind.ECHO, base.add(0, 1, 0), PERIOD * BEATS);
        mid.way = SonicGeometry.BACK; mid.reach = RADIUS;
        Notes.put(mid);
        run.mid = mid;
        ArmPosePayload.show(p, ArmPose.SONIC_SING, PERIOD);
        run.level.playSound(null, aim, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 2, .7F);
        return true;
    }

    static final class Run extends Signatures.Run {
        final Vec3 base;
        /** Where rings have crossed in here: they've stayed. */
        final List<Vec3> bars = new ArrayList<>();
        Note mid;
        int beat;
        boolean broken;

        Run(ServerPlayer player, int tier, Vec3 base) { super(player, tier); this.base = base; }

        void show(int beat) { SetPiecePayload.sendSeeded(level, Piece.SONIC_STANDING, base, base.add(0, HEIGHT, 0), (float) RADIUS, null, 0, beat); }

        private boolean inside(LivingEntity t) {
            double dx = t.getX() - base.x, dz = t.getZ() - base.z;
            return dx * dx + dz * dz <= RADIUS * RADIUS && t.getY() > base.y - 2 && t.getY() < base.y + HEIGHT;
        }
        private List<LivingEntity> caught() { return Signatures.foes(player, base.add(0, HEIGHT / 2, 0), RADIUS + HEIGHT, false).stream().filter(this::inside).toList(); }

        /** Wherever two of theirs have met in here, that's a bar now. */
        private void stay() {
            List<Note> mine = Notes.theirs(player);
            double[] at = new double[4];
            for (int a = 0; a < mine.size(); a++) for (int b = a + 1; b < mine.size(); b++) {
                Note n = mine.get(a), m = mine.get(b);
                for (int i = 0; i < n.out; i++) for (int j = 0; j < m.out; j++) {
                    if (!SonicGeometry.meet(n.base.x, n.base.z, n.radii[i], m.base.x, m.base.z, m.radii[j], at)) continue;
                    for (int k = 0; k < 4; k += 2) {
                        Vec3 bar = new Vec3(at[k], base.y, at[k + 1]);
                        if (bars.size() >= BARS || bar.subtract(base).horizontalDistance() > RADIUS || bars.stream().anyMatch(q -> q.distanceToSqr(bar) < 1.7 * 1.7)) continue;
                        bars.add(bar);
                        SonicGeometry.show(level, Piece.NOTE_BAR, bar, bar.add(0, 2.4, 0), (PERIOD * BEATS - age) / 2.0, null);
                        level.playSound(null, BlockPos.containing(bar), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.4F);
                    }
                }
            }
        }

        @Override protected boolean tick() {
            if (age % 2 == 0) stay();
            if (age % PERIOD != 0) return true;
            beat++;
            if (beat >= BEATS) { shatter(); return false; }
            pulse();
            show(beat);
            if (beat % 2 == 0) ArmPosePayload.show(player, ArmPose.SONIC_SING, PERIOD * 2);
            return true;
        }

        @Override protected boolean press() {
            if (broken) return false;
            shatter();
            Signatures.end(ID, player);
            return true;
        }

        /** One beat: whoever's on a bar is on a crossing; whoever isn't is drawn in, and it hurts. */
        private void pulse() {
            float damage = 1 + tier / 4F;
            for (LivingEntity foe : caught()) {
                if (bars.stream().anyMatch(q -> q.subtract(foe.position()).horizontalDistance() < BAR + foe.getBbWidth() / 2)) { Notes.cross(player, foe, 2); continue; }
                Signatures.hit(foe, PowerDamage.of(player), damage);
                Vec3 in = base.subtract(foe.position()).multiply(1, 0, 1);
                if (in.lengthSqr() > .5) Signatures.fling(foe, foe.getDeltaMovement().scale(.3).add(in.normalize().scale(.3 + .06 * beat)));
            }
            level.playSound(null, BlockPos.containing(base), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 2, .5F + beat * .15F);
            level.playSound(null, BlockPos.containing(base), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2, .6F + beat * .2F);
        }

        /** The note breaks: everyone in the column is hurt and thrown out. */
        void shatter() {
            if (broken) return;
            broken = true;
            if (mid != null) Notes.end(mid, true);
            float damage = 6 + tier;
            for (LivingEntity foe : caught()) {
                Signatures.hit(foe, PowerDamage.of(player), damage);
                SonicDaze.expose(foe, SonicDaze.exposure(damage));
                Vec3 out = foe.position().subtract(base).multiply(1, 0, 1);
                Signatures.fling(foe, (out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize()).scale(1.1).add(0, .45, 0));
            }
            SetPiecePayload.sendSeeded(level, Piece.SONIC_STANDING_BREAK, base, base.add(0, HEIGHT, 0), (float) RADIUS, null, 0, beat);
            level.playSound(null, BlockPos.containing(base), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2.5F, .6F);
            level.playSound(null, BlockPos.containing(base), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.2F, 1.3F);
            CameraShakePayload.sendAround(level, base, RADIUS * 3, 1, 10);
            ArmPosePayload.show(player, ArmPose.SONIC_RELEASE, 12);
        }
    }

    /** For tests: how many beats this caster's wave has sounded (-1 when none is running), and how many bars stand in it. */
    public static int beat(ServerPlayer p) { Run run = Signatures.get(ID, p); return run == null ? -1 : run.beat; }
    static int bars(ServerPlayer p) { Run run = Signatures.get(ID, p); return run == null ? 0 : run.bars.size(); }
}
