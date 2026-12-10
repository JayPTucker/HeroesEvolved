package com.jayptucker.heroesevolved.absorption;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.Ultimates.Run;
import com.jayptucker.heroesevolved.combat.Ultimates.Ultimate;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.mimicry.MimicGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.List;

/** Power Absorption's three Ultimates; {@code AbsorbArt} draws them from these beats. */
public final class AbsorptionUltimates {
    private AbsorptionUltimates() {}

    public static final Ultimate OFFENSE = Ultimate.offense(HollowOut::new);
    public static final Ultimate DEFENSE = Ultimate.defense(TakeEverything::new);
    public static final Ultimate SUPPORT = Ultimate.support(Transfusion::new);

    private static final String POWER = "power_absorption";

    // ------------------------------------------------------------------
    // Offense: Hollow Out
    // ------------------------------------------------------------------

    /**
     * A hand of light closes round the foe's heart and lifts it off its feet. Five times the absorber pulls, and each
     * time a bead of what it is comes away along the thread into the absorber's chest; then one last tear, and everything
     * left in it is ripped out at once.
     */
    public static final class HollowOut extends Run {
        /** The hand closes by {@code GRIPPED}; the foe is lifted by {@code LIFTED}; pulls every {@code EVERY} from {@code FIRST}. */
        public static final int GRIPPED = 6, LIFTED = 16, FIRST = 22, EVERY = 12, PULLS = 5, RIP = 88, TICKS = 112;
        public static final double LIFT = 1.6, SPLASH = 4;
        public static final float PULL = 2, TEAR = 14, NEAR = 4;

        public HollowOut(ServerPlayer p, int tier, LivingEntity foe) { super(p, tier, POWER, "absorb_hollow", foe); }

        @Override protected int length() { return TICKS; }

        @Override protected void open() {
            face(foeCentre());
            cue();
            pose(ArmPose.ABSORB_GRIP, 20);
            piece(Piece.ABSORB_ULT_HOLLOW, origin, base, foe.getBbHeight());
            sound(foeCentre(), SoundEvents.SCULK_CATALYST_BLOOM, 1.2F, .5F);
            double d = Math.sqrt(base.subtract(origin).horizontalDistanceSqr());
            cinema(cam()
                    .key(0, -2.4, 2.0, 1.9, d, 0, 1.2)
                    .key(LIFTED, d * .5, -4.5, 2.4, d * .5, 0, 1.7)
                    .key(FIRST + EVERY * 2, d * .5, -5.2, 2.1, d * .5, 0, 1.8)
                    .key(RIP - 4, d * .5 - 1.5, 4.6, 2.2, d * .5, 0, 1.9)
                    .key(RIP + 6, -3.2, 3.2, 2.6, d * .6, 0, 1.6)
                    .until(TICKS - 10));
        }

        @Override protected void beat(int age) {
            if (age <= LIFTED) lift(LIFT * Math.min(1, age / (double) LIFTED));
            if (age == GRIPPED) sound(foeCentre(), SoundEvents.WARDEN_HEARTBEAT, 1.2F, 1.2F);
            for (int i = 0; i < PULLS; i++) {
                int at = FIRST + i * EVERY;
                if (age == at) {
                    pose(ArmPose.ABSORB_DRAW, EVERY + 4);
                    zap(foe, PULL);
                    PowerCombos.flinch(foe);
                    sound(foeCentre(), SoundEvents.WARDEN_HEARTBEAT, 1.1F, .8F + i * .1F);
                    sound(foeCentre(), SoundEvents.SCULK_CATALYST_BLOOM, .9F, .7F + i * .12F);
                }
            }
            if (age == RIP - 6) pose(ArmPose.ABSORB_DRAW, 8);
            if (age == RIP) {
                pose(ArmPose.ABSORB_TAKE, (int) AbsorbMotion.SETTLED);
                zap(foe, TEAR);
                for (LivingEntity t : others(foeAt(), SPLASH)) { zap(t, NEAR); shove(t, foeAt(), .9, .3); }
                sound(foeCentre(), SoundEvents.WARDEN_SONIC_BOOM, .8F, .6F);
                sound(player.position(), SoundEvents.BEACON_POWER_SELECT, 1.2F, .6F);
                shake(foeAt(), 20, .5F, 10);
                release();
            }
        }
    }

    // ------------------------------------------------------------------
    // Defense: Take Everything
    // ------------------------------------------------------------------

    /**
     * For ten seconds the absorber drinks what hits them: every blow lands a third lighter, and the third they didn't take
     * is kept in a dark corona round them. When it ends, all of it bursts out at every foe within 6 (10 at most each).
     */
    public static final class TakeEverything extends Run {
        public static final int TICKS = 200, INTRO = 22;
        public static final double BURST = 6;
        public static final float KEEP = 1 / 3F, MOST = 10;
        private float stored;

        public TakeEverything(ServerPlayer p, int tier, LivingEntity unused) { super(p, tier, POWER, "absorb_drink", null); }

        @Override protected int length() { return TICKS; }

        /** How much it has kept so far. */
        public float stored() { return stored; }

        @Override protected void open() {
            cue();
            pose(ArmPose.ABSORB_BREATH, (int) AbsorbMotion.BREATHED + 12);
            heroShot(INTRO, .5);
            piece(Piece.ABSORB_ULT_DRINK, player.position(), player.position(), 0, player, 0);
            sound(player.position(), SoundEvents.WARDEN_SNIFF, 1, .6F);
        }

        @Override protected void beat(int age) {
            if (age % 20 == 0 && age < TICKS)
                piece(Piece.ABSORB_ULT_DRINK, player.position(), player.position(), Math.min(1, stored / MOST), player, age / 20);
        }

        /** Drinks blows. Over-exertion is the absorber's own body paying, not a blow: none of it is kept to burst out. */
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (victim != player || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                    || event.getSource().is(OverexertionService.DAMAGE) || event.getAmount() <= 0) return;
            float kept = event.getAmount() * KEEP;
            event.setAmount(event.getAmount() - kept);
            stored = Math.min(MOST * 2, stored + kept);
            Vec3 heart = MimicGeometry.heart(player, 1);
            piece(Piece.ABSORB_SIPHON, heart.add(player.getLookAngle().scale(1.2)), heart, 1, player, -1);
            sound(player.position(), SoundEvents.SCULK_CATALYST_BLOOM, .7F, 1.4F);
        }

        @Override protected void finish() {
            Vec3 at = player.position();
            pose(ArmPose.ABSORB_SHED, AbsorbGeometry.CAST_OFF_TICKS);
            piece(Piece.ABSORB_ULT_BURST, at, at, (float) BURST, player, 0);
            float each = Math.min(MOST, stored);
            if (each > 0) for (LivingEntity t : StyleOps.foes(player, at, BURST)) { zap(t, each); shove(t, at, 1.1, .4); }
            sound(at, SoundEvents.WARDEN_SONIC_BOOM, .6F, 1.2F);
            shake(at, 16, .35F, 8);
        }
    }

    // ------------------------------------------------------------------
    // Support: Transfusion
    // ------------------------------------------------------------------

    /**
     * A thread runs from the absorber's heart to every friend within 14 blocks (and they keep a share themselves). What
     * ails each is drawn out along it, grey, and warmth goes back the other way: harmful effects lifted, 6 + tier health,
     * and twelve seconds of Resistance and Regeneration.
     */
    public static final class Transfusion extends Run {
        public static final int TICKS = 40, INTRO = 20, ARRIVES = 16, BUFF = 240;
        public static final double RANGE = 14;

        public Transfusion(ServerPlayer p, int tier, LivingEntity unused) { super(p, tier, POWER, "absorb_transfusion", null); }

        @Override protected int length() { return TICKS; }

        @Override protected void open() {
            cue();
            pose(ArmPose.ABSORB_BREATH, (int) AbsorbMotion.BREATHED + 12);
            heroShot(INTRO, 1);
            Vec3 heart = MimicGeometry.heart(player, 1);
            for (LivingEntity f : friends(RANGE))
                piece(Piece.ABSORB_ULT_TRANSFUSION, heart, MimicGeometry.chest(f, 1), 1, f, f == player ? 1 : 0);
            sound(player.position(), SoundEvents.BEACON_ACTIVATE, 1, .7F);
        }

        @Override protected void beat(int age) {
            if (age != ARRIVES) return;
            pose(ArmPose.ABSORB_SHED, AbsorbGeometry.CAST_OFF_TICKS);
            List<LivingEntity> friends = friends(RANGE);
            for (LivingEntity f : friends) {
                StyleOps.cleanse(f);
                StyleOps.heal(f, 6 + tier);
                f.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, BUFF, 0));
                f.addEffect(new MobEffectInstance(MobEffects.REGENERATION, BUFF, 0));
            }
            sound(player.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, .7F);
            sound(player.position(), SoundEvents.WARDEN_HEARTBEAT, 1, 1.3F);
        }
    }
}
