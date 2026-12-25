package com.jayptucker.heroesevolved.absorption;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.mimicry.MimicGeometry;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Power Absorption's skill tree (December 2026): three lanes of what an absorber does besides taking. <b>The Hand</b>
 * reaches into a foe from afar (Heart Grip, Siphon) and holds the draw (Steady Hand, Firm Hold, Iron Will). <b>The
 * Taken</b> spends what is held (Unleash, Cast Off) and profits from taking (Overflow, Clean Break, Mastered Theft).
 * <b>The Heart</b> keeps the absorber alive (Dread, Stolen Breath, Last Breath, Spare Heart) and silences powers
 * (Nullify). Every hit lands on the tick {@link AbsorbGeometry} says its drawing arrives: the server keeps the schedule
 * ({@link #later}), and {@code AbsorbArt} draws it.
 *
 * <p>Held things keep their {@code ServerPlayer} and tick on the server tick, so they run for game-test players.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class AbsorptionSkills {
    // The Hand.
    public static final String STEADY_HAND = "power_absorption_0_0", HEART_GRIP = "power_absorption_0_1",
            LINGERING_GRIP = "power_absorption_0_2", FIRM_HOLD = "power_absorption_firm_hold",
            SIPHON = "power_absorption_siphon", IRON_WILL = "power_absorption_iron_will";
    // The Taken.
    public static final String OVERFLOW = "power_absorption_1_0", UNLEASH = "power_absorption_1_1",
            RICOCHET = "power_absorption_1_2", CLEAN_BREAK = "power_absorption_clean_break",
            CAST_OFF = "power_absorption_cast_off", MASTERED_THEFT = "power_absorption_mastered_theft";
    // The Heart.
    public static final String DREAD = "power_absorption_2_0", STOLEN_BREATH = "power_absorption_2_1",
            DEEP_BREATH = "power_absorption_2_2", LAST_BREATH = "power_absorption_last_breath",
            NULLIFY = "power_absorption_nullify", SPARE_HEART = "power_absorption_spare_heart";

    /** Siphon: each bite, taken and healed back. */
    public static final float SIPHON_BITE = 1.5F;
    /** Overflow: what taking a power gives back. */
    public static final float OVERFLOW_HEAL = 6;
    public static final int OVERFLOW_STAMINA = 20;
    /** Stolen Breath: health back per foe and at most; Deep Breath's stamina per foe; Last Breath's gifts. */
    public static final float BREATH_HEAL = 2, BREATH_HEAL_MOST = 8, LAST_BREATH_HEAL = 4;
    public static final int DEEP_BREATH_STAMINA = 4, LAST_BREATH_STAMINA = 10;
    /** Dread: blows from foes this near are this much lighter while a power is held. */
    public static final float DREAD_SHARE = .85F;
    /** Mastered Theft: taken moves cost and wait this share of their owner's. */
    public static final double THEFT_SHARE = .75;
    /** Spare Heart: the health it leaves, and how long before it can save you again. */
    public static final float SPARE_HEALTH = 4;
    public static final int SPARE_HEART_WAIT = 1200;
    private static final ResourceLocation SPARE_HEART_COOLDOWN = id("power_absorption_spare_heart_wait");
    /** A person found by the tap: added to their colour in the seed. */
    public static final int FOUND = 1 << 30;
    public static final double SENSE_RANGE = 48;
    private static final int MOST_SENSED = 12;

    /** Something due on a later tick, kept with the player who made it. */
    private record Later(ServerPlayer owner, long at, Runnable run) {}
    private static final List<Later> LATER = new ArrayList<>();
    /** A Siphon running: who, since when, for how long, how far, and each bite. */
    private record Siphon(ServerPlayer owner, long start, int ticks, double range, float heal) {}
    private static final Map<UUID, Siphon> SIPHONS = new HashMap<>();
    /** Foes under someone's Stolen Breath (Last Breath): whose, and until when. */
    private record Breathless(ServerPlayer owner, long until) {}
    private static final Map<UUID, Breathless> BREATHLESS = new HashMap<>();

    private AbsorptionSkills() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path); }

    /** Whether {@code p} has skill {@code node} of this tree (and is an absorber now). */
    public static boolean has(ServerPlayer p, String node) {
        return AbsorptionService.isAbsorber(p) && SkillTreeService.has(p, node);
    }

    // ------------------------------------------------------------------
    // The keys
    // ------------------------------------------------------------------

    public static AbilityAction action(SkillCatalog.Node node) {
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> canUse(c, node.id()))
                .activate(c -> activate(c, node.id())).build();
    }

    static boolean canUse(AbilityUseContext c, String node) {
        ServerPlayer p = c.player();
        if (!AbsorptionService.isAbsorber(p)) return false;
        Component no = switch (node) {
            case HEART_GRIP -> gripTarget(p) == null ? Component.translatable("absorption.heroesevolved.no_foe", (int) AbsorbGeometry.GRIP_RANGE) : null;
            case UNLEASH -> AbsorptionService.held(p) == null ? Component.translatable("absorption.heroesevolved.nothing_held")
                    : StyleHits.aimed(p, AbsorbGeometry.UNLEASH_RANGE, .6) == null
                    ? Component.translatable("absorption.heroesevolved.no_foe", (int) AbsorbGeometry.UNLEASH_RANGE) : null;
            case CAST_OFF -> AbsorptionService.held(p) == null ? Component.translatable("absorption.heroesevolved.nothing_held") : null;
            case STOLEN_BREATH -> StyleOps.foes(p, p.position(), AbsorbGeometry.BREATH_RADIUS).isEmpty()
                    ? Component.translatable("absorption.heroesevolved.no_foes_near", (int) AbsorbGeometry.BREATH_RADIUS) : null;
            case NULLIFY -> StyleHits.aimed(p, AbsorbGeometry.NULLIFY_RANGE, .5) == null
                    ? Component.translatable("absorption.heroesevolved.no_foe", (int) AbsorbGeometry.NULLIFY_RANGE) : null;
            case SIPHON -> SIPHONS.containsKey(p.getUUID()) ? Component.translatable("absorption.heroesevolved.siphoning") : null;
            default -> null;
        };
        if (no != null) PowerFeedback.explain(p, no);
        return no == null;
    }

    static boolean activate(AbilityUseContext c, String node) {
        ServerPlayer p = c.player();
        int tier = Math.max(1, c.abilityLevel());
        return switch (node) {
            case HEART_GRIP -> grip(p, gripTarget(p), tier);
            case SIPHON -> siphon(p);
            case UNLEASH -> unleash(p, StyleHits.aimed(p, AbsorbGeometry.UNLEASH_RANGE, .6), tier);
            case CAST_OFF -> castOff(p, tier);
            case STOLEN_BREATH -> breath(p);
            case NULLIFY -> nullify(p, StyleHits.aimed(p, AbsorbGeometry.NULLIFY_RANGE, .5), tier);
            default -> false;
        };
    }

    private static @Nullable LivingEntity gripTarget(ServerPlayer p) {
        return StyleHits.aimed(p, AbsorbGeometry.GRIP_RANGE, .7);
    }

    // ------------------------------------------------------------------
    // The tap: Sense
    // ------------------------------------------------------------------

    /** Absorb tapped with nobody in reach: a heartbeat goes out, and every power within 48 blocks answers in its colour. */
    public static boolean sense(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 heart = MimicGeometry.heart(p, 1);
        ArmPosePayload.show(p, ArmPose.ABSORB_SENSE, 34);
        SetPiecePayload.sendSeeded(level, Piece.ABSORB_SENSE, heart, p.position(), (float) SENSE_RANGE, p, 0, 0);
        int found = 0;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SENSE_RANGE),
                e -> e != p && Targeting.reachSqr(e, p) <= SENSE_RANGE * SENSE_RANGE && MimicryService.imprintOf(p, e) != null)) {
            PrivateGlow.glow(p, other, 160);
            MimicryService.Imprint imprint = MimicryService.imprintOf(p, other);
            if (found < MOST_SENSED && imprint != null && p.connection != null)
                PacketDistributor.sendToPlayer(p, new SetPiecePayload(Piece.ABSORB_SENSE.ordinal(), p.position(),
                        MimicGeometry.chest(other, 1), 1, other.getId(), FOUND | MimicColors.color(imprint.power().getPath()) & 0xFFFFFF, 0));
            found++;
        }
        sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1, .7F);
        sound(p, p.position(), SoundEvents.SCULK_CLICKING, .8F, .8F);
        p.displayClientMessage(Component.translatable("absorption.heroesevolved.sensed", found), true);
        return true;
    }

    // ------------------------------------------------------------------
    // The Hand
    // ------------------------------------------------------------------

    /**
     * Heart Grip: a hand of light shapes itself round the foe's heart and closes on {@link AbsorbGeometry#GRIP_LAND}:
     * 6 + tier, and it is slowed hard for two seconds. With Lingering Grip, a foe with a power has it quieted too.
     */
    static boolean grip(ServerPlayer p, @Nullable LivingEntity foe, int tier) {
        if (foe == null) return false;
        ArmPosePayload.show(p, ArmPose.ABSORB_GRIP, 20);
        SetPiecePayload.sendSeeded(p.serverLevel(), Piece.ABSORB_GRIP, MimicGeometry.chest(foe, 1), MimicGeometry.hand(p, 1, true, 1),
                Math.max(.6F, foe.getBbHeight()), foe, 0, colour(p));
        sound(p, foe.position(), SoundEvents.SCULK_CATALYST_BLOOM, 1, .5F);
        later(p, AbsorbGeometry.GRIP_LAND, () -> {
            if (!foe.isAlive() || foe.level() != p.level()) return;
            StyleHits.hurt(foe, PowerDamage.of(p), 6 + tier);
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, AbsorbGeometry.GRIP_SLOW_TICKS, 3));
            if (has(p, LINGERING_GRIP) && MimicryService.imprintOf(p, foe) != null)
                Dampening.quiet(p, foe, AbsorbGeometry.LINGER_QUIET_TICKS);
            sound(p, foe.position(), SoundEvents.WARDEN_HEARTBEAT, 1.2F, 1.4F);
            sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_CRIT, .8F, .6F);
        });
        return true;
    }

    /**
     * Siphon: for three seconds, every half second the nearest foe in sight within 10 blocks gives up a bead of its life:
     * {@link #SIPHON_BITE}, healed back to you when the bead reaches your heart. Iron Will runs it twice as long, out to
     * 14 blocks.
     */
    static boolean siphon(ServerPlayer p) {
        boolean iron = has(p, IRON_WILL);
        SIPHONS.put(p.getUUID(), new Siphon(p, p.serverLevel().getGameTime(),
                iron ? AbsorbGeometry.IRON_SIPHON_TICKS : AbsorbGeometry.SIPHON_TICKS,
                iron ? AbsorbGeometry.DEEP_SIPHON_RANGE : AbsorbGeometry.SIPHON_RANGE, SIPHON_BITE));
        ArmPosePayload.show(p, ArmPose.ABSORB_DRAW, 14);
        sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, .9F, .9F);
        return true;
    }

    private static void tickSiphon(Siphon s) {
        ServerPlayer p = s.owner;
        long age = p.serverLevel().getGameTime() - s.start;
        if (p.isRemoved() || !p.isAlive() || !AbsorptionService.isAbsorber(p) || age > s.ticks) {
            SIPHONS.remove(p.getUUID());
            ArmPosePayload.clearIf(p, ArmPose.ABSORB_DRAW);
            return;
        }
        if (age % 10 == 0) ArmPosePayload.show(p, ArmPose.ABSORB_DRAW, 14);
        if (age % AbsorbGeometry.SIPHON_EVERY != 0) return;
        LivingEntity foe = null;
        for (LivingEntity t : StyleOps.foes(p, p.position(), s.range))
            if (p.hasLineOfSight(t)) { foe = t; break; }
        if (foe == null) return;
        SetPiecePayload.sendSeeded(p.serverLevel(), Piece.ABSORB_SIPHON, MimicGeometry.chest(foe, 1), MimicGeometry.heart(p, 1), 1, p, 0, colour(p));
        StyleHits.hurt(foe, PowerDamage.of(p), s.heal);
        sound(p, foe.position(), SoundEvents.SCULK_CATALYST_BLOOM, .6F, 1.2F);
        float heal = s.heal;
        later(p, AbsorbGeometry.BEAD_TRAVEL, () -> StyleOps.heal(p, heal));
    }

    // ------------------------------------------------------------------
    // The Taken
    // ------------------------------------------------------------------

    /**
     * Unleash: the held power is thrown at the foe you aim at, within 24 blocks, flying as the drawing does and landing for
     * 7 + tier with its own touch ({@link #touch}). With Ricochet it leaps on to the nearest other foe within 6 for half.
     */
    static boolean unleash(ServerPlayer p, @Nullable LivingEntity foe, int tier) {
        ResourceLocation power = AbsorptionService.held(p);
        if (foe == null || power == null) return false;
        ArmPosePayload.show(p, ArmPose.ABSORB_HURL, 22);
        int thrown = (int) AbsorbMotion.THROWN;
        Vec3 from = MimicGeometry.hand(p, 1, true, 1);
        int arrives = AbsorbGeometry.unleashArrives(from.distanceTo(MimicGeometry.chest(foe, 1)));
        int tint = MimicColors.color(power.getPath()) & 0xFFFFFF;
        SetPiecePayload.sendSeeded(p.serverLevel(), Piece.ABSORB_HURL, from, MimicGeometry.chest(foe, 1), arrives, foe, thrown, tint);
        sound(p, p.position(), SoundEvents.BREEZE_SHOOT, .9F, .6F);
        float damage = 7 + tier;
        later(p, thrown + arrives, () -> {
            if (!foe.isAlive() || foe.level() != p.level()) return;
            StyleHits.hurt(foe, PowerDamage.of(p), damage);
            touch(p, foe, power);
            sound(p, foe.position(), SoundEvents.GENERIC_EXPLODE.value(), .5F, 1.5F);
            if (!has(p, RICOCHET)) return;
            LivingEntity next = null;
            for (LivingEntity t : StyleOps.foes(p, foe.position(), AbsorbGeometry.RICOCHET_REACH))
                if (t != foe && foe.hasLineOfSight(t)) { next = t; break; }
            if (next == null) return;
            LivingEntity second = next;
            int hop = AbsorbGeometry.unleashArrives(MimicGeometry.chest(foe, 1).distanceTo(MimicGeometry.chest(second, 1)));
            SetPiecePayload.sendSeeded(p.serverLevel(), Piece.ABSORB_HURL, MimicGeometry.chest(foe, 1), MimicGeometry.chest(second, 1), hop, second, 0, tint);
            later(p, hop, () -> {
                if (!second.isAlive() || second.level() != p.level()) return;
                StyleHits.hurt(second, PowerDamage.of(p), damage / 2);
                touch(p, second, power);
            });
        });
        return true;
    }

    /** What a thrown power does besides its blow: each lands as itself. */
    static void touch(ServerPlayer p, LivingEntity t, ResourceLocation power) {
        switch (power.getPath()) {
            case "pyrokinesis" -> t.igniteForSeconds(4);
            case "cryokinesis" -> {
                t.setTicksFrozen(Math.max(t.getTicksFrozen(), t.getTicksRequiredToFreeze() + 100));
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
            }
            case "electrokinesis", "power_amplification" -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 5));
            case "hydrokinesis" -> { t.clearFire(); StyleOps.shove(t, p.position(), .9, .2); }
            case "telekinesis", "flight", "quake", "sonic_resonance", "phasing", "vibe" -> StyleOps.shove(t, p.position(), 1.3, .45);
            case "radiation" -> t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
            case "telepathy", "shapeshifting" -> t.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
            case "time_manipulation", "superspeed" -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
            case "regeneration" -> StyleOps.heal(p, 3);
            case "aurora" -> { StyleOps.shove(t, p.position(), 1, .5); com.jayptucker.heroesevolved.aurora.AuroraField.magnetize(p, t); }
            case "sunborn" -> { t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0)); t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0)); }
            // Glass time closes on them for a moment.
            case "worldwalking" -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 6));
            case "redshift" -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
            // All of it lands on them at once.
            case "heavyweight" -> { t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2)); StyleOps.shove(t, p.position(), .4, -.4); }
            // Their own shadow has them by the legs.
            case "shade" -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 5));
            // Roots come up round their feet.
            case "overgrowth" -> com.jayptucker.heroesevolved.newpower.Captives.hold(p, t, com.jayptucker.heroesevolved.newpower.Captives.How.ROOTED, 40);
            // Stiff with age for a moment.
            case "entropy" -> t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
            // Another of the thief has them by the arms.
            case "duplication" -> com.jayptucker.heroesevolved.newpower.Captives.hold(p, t, com.jayptucker.heroesevolved.newpower.Captives.How.HELD, 30);
            // It no longer knows which of them is really there.
            case "mirage" -> { t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1)); if (t instanceof net.minecraft.world.entity.Mob mob && !com.jayptucker.heroesevolved.newpower.Casts.boss(t)) mob.setTarget(null); }
            case "invisibility", "matter_assembly" -> t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
            default -> { }
        }
    }

    /**
     * Cast Off: the held power is let go all at once. Arms crossed over it while its ring fills round you; then it bursts
     * out, 6 + tier to every foe within 5 of where you stood, thrown back, and goes home as letting go always does.
     */
    static boolean castOff(ServerPlayer p, int tier) {
        ResourceLocation power = AbsorptionService.held(p);
        if (power == null) return false;
        Vec3 at = p.position();
        int tint = MimicColors.color(power.getPath()) & 0xFFFFFF;
        ArmPosePayload.show(p, ArmPose.ABSORB_SHED, AbsorbGeometry.CAST_OFF_TICKS);
        SetPiecePayload.sendSeeded(p.serverLevel(), Piece.ABSORB_SHED, at, at, (float) AbsorbGeometry.CAST_OFF_RADIUS, p, 0, tint);
        sound(p, at, SoundEvents.WARDEN_SONIC_CHARGE, .6F, 1.3F);
        later(p, AbsorbGeometry.CAST_OFF_LAND, () -> {
            for (LivingEntity t : StyleOps.foes(p, at, AbsorbGeometry.CAST_OFF_RADIUS)) {
                StyleHits.hurt(t, PowerDamage.of(p), 6 + tier);
                StyleOps.shove(t, at, 1.2, .45);
            }
            sound(p, at, SoundEvents.WARDEN_SONIC_BOOM, .6F, 1.4F);
            com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(p.serverLevel(), at, 16, .3F, 6);
            AbsorptionService.letGo(p, "cast_off");
        });
        return true;
    }

    /** Mastered Theft: the share of their owner's cost and wait a taken move asks of {@code p} (1 without it). */
    public static double theftShare(ServerPlayer p) {
        return has(p, MASTERED_THEFT) && AbsorptionService.held(p) != null ? THEFT_SHARE : 1;
    }

    /** Overflow: taking a power heals and refills. Called as one is taken. */
    static void overflow(ServerPlayer p) {
        if (!has(p, OVERFLOW)) return;
        StyleOps.heal(p, OVERFLOW_HEAL);
        PlayerEnergyService.restore(p, OVERFLOW_STAMINA);
    }

    /** Clean Break: a power let go (by Shift + Absorb or Cast Off) clears the wait before taking another. */
    static void cleanBreak(ServerPlayer p, String why) {
        if (("let_go".equals(why) || "cast_off".equals(why)) && has(p, CLEAN_BREAK)) CooldownService.reset(p, AbsorptionService.STEAL);
    }

    // ------------------------------------------------------------------
    // The Heart
    // ------------------------------------------------------------------

    /**
     * Stolen Breath: every foe within 8 is weakened and slowed for four seconds, and a breath leaves each for your mouth;
     * as they arrive you heal 2 for each (8 at most), and with Deep Breath get 4 stamina for each.
     */
    static boolean breath(ServerPlayer p) {
        List<LivingEntity> foes = StyleOps.foes(p, p.position(), AbsorbGeometry.BREATH_RADIUS);
        if (foes.isEmpty()) return false;
        ServerLevel level = p.serverLevel();
        long until = level.getGameTime() + AbsorbGeometry.BREATH_TICKS;
        ArmPosePayload.show(p, ArmPose.ABSORB_BREATH, (int) AbsorbMotion.BREATHED + 12);
        SetPiecePayload.sendSeeded(level, Piece.ABSORB_BREATH, p.position(), p.position(), (float) AbsorbGeometry.BREATH_RADIUS, p, 0, -1);
        Vec3 mouth = p.getEyePosition().subtract(0, .15, 0);
        for (LivingEntity t : foes) {
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, AbsorbGeometry.BREATH_TICKS, 1));
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, AbsorbGeometry.BREATH_TICKS, 1));
            BREATHLESS.put(t.getUUID(), new Breathless(p, until));
            SetPiecePayload.sendSeeded(level, Piece.ABSORB_WISP, MimicGeometry.chest(t, 1), mouth, 1, p, 0, -1);
        }
        int count = foes.size();
        sound(p, p.position(), SoundEvents.WARDEN_SNIFF, 1, .8F);
        later(p, AbsorbGeometry.BREATH_ARRIVE, () -> {
            StyleOps.heal(p, Math.min(BREATH_HEAL_MOST, BREATH_HEAL * count));
            if (has(p, DEEP_BREATH)) PlayerEnergyService.restore(p, DEEP_BREATH_STAMINA * count);
            sound(p, p.position(), SoundEvents.PLAYER_BREATH, 1, .7F);
        });
        return true;
    }

    /**
     * Nullify: a palm driven flat onto a foe's chest within 5 blocks. 4 + tier, and a foe with a power has it quieted
     * for six seconds: a gifted mob's gift, a player's keys. A power you quieted yourself can still be drawn out.
     */
    static boolean nullify(ServerPlayer p, @Nullable LivingEntity foe, int tier) {
        if (foe == null) return false;
        ArmPosePayload.show(p, ArmPose.ABSORB_PRESS, (int) AbsorbMotion.PRESSED + 16);
        SetPiecePayload.sendSeeded(p.serverLevel(), Piece.ABSORB_PRESS, MimicGeometry.chest(foe, 1), MimicGeometry.hand(p, 1, true, 1),
                Math.max(.6F, foe.getBbHeight()), foe, 0, -1);
        later(p, AbsorbGeometry.NULLIFY_LAND, () -> {
            if (!foe.isAlive() || foe.level() != p.level()) return;
            boolean powered = MimicryService.imprintOf(p, foe) != null;
            StyleHits.hurt(foe, PowerDamage.of(p), 4 + tier);
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
            if (powered) Dampening.quiet(p, foe, AbsorbGeometry.NULLIFY_TICKS);
            sound(p, foe.position(), SoundEvents.BEACON_DEACTIVATE, 1, 1.5F);
            sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, .8F, .7F);
        });
        return true;
    }

    /** Dread: while you hold a power, a foe within 6 strikes you a sixth or so lighter. */
    @SubscribeEvent public static void dread(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getSource().getEntity() instanceof LivingEntity from)) return;
        if (from == p || from.distanceToSqr(p) > AbsorbGeometry.DREAD_RADIUS * AbsorbGeometry.DREAD_RADIUS) return;
        if (AbsorptionService.held(p) != null && has(p, DREAD)) event.setAmount(event.getAmount() * DREAD_SHARE);
    }

    /**
     * Spare Heart: once a minute, a blow that would kill you while you hold a power leaves you on 4 health instead, and
     * the power goes home. Heard before the reclaim (which would otherwise send it home to a killer).
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void spareHeart(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || AbsorptionService.held(p) == null || !has(p, SPARE_HEART)) return;
        if (CooldownService.isOnCooldown(p, SPARE_HEART_COOLDOWN)) return;
        event.setCanceled(true);
        p.setHealth(SPARE_HEALTH);
        CooldownService.startCooldown(p, SPARE_HEART_COOLDOWN, SPARE_HEART_WAIT);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 2));
        p.displayClientMessage(Component.translatable("absorption.heroesevolved.spared").withStyle(ChatFormatting.DARK_RED), true);
        sound(p, p.position(), SoundEvents.TOTEM_USE, .7F, .6F);
        AbsorptionService.letGo(p, "spare_heart");
    }

    /** Last Breath: a foe dying under your Stolen Breath gives you its last one. */
    @SubscribeEvent public static void lastBreath(LivingDeathEvent event) {
        Breathless b = BREATHLESS.remove(event.getEntity().getUUID());
        if (b == null || event.isCanceled()) return;
        ServerPlayer p = b.owner;
        if (p.isRemoved() || !p.isAlive() || p.level() != event.getEntity().level()
                || p.serverLevel().getGameTime() > b.until || !has(p, LAST_BREATH)) return;
        SetPiecePayload.sendSeeded(p.serverLevel(), Piece.ABSORB_WISP, MimicGeometry.chest(event.getEntity(), 1),
                p.getEyePosition().subtract(0, .15, 0), 1, p, 0, -1);
        later(p, AbsorbGeometry.BREATH_ARRIVE, () -> {
            StyleOps.heal(p, LAST_BREATH_HEAL);
            PlayerEnergyService.restore(p, LAST_BREATH_STAMINA);
        });
    }

    // ------------------------------------------------------------------
    // The awakening
    // ------------------------------------------------------------------

    /**
     * The first time: every power near pulls at the new absorber's heart until it turns round and pulls back. A thread
     * is torn from each thing threatening {@code saved} into the heart: 4, weakened and slowed for four seconds, and the
     * absorber heals 2 for each (8 at most).
     */
    public static void awaken(ServerPlayer p, LivingEntity saved, List<LivingEntity> threats) {
        ServerLevel level = p.serverLevel();
        // The awakening's own held gesture goes on through the release (shown again, it keeps its age).
        ArmPosePayload.show(p, ArmPose.ABSORB_AWAKEN, 24);
        Vec3 heart = MimicGeometry.heart(p, 1);
        int hit = 0;
        for (LivingEntity t : threats) {
            if (!t.isAlive()) continue;
            SetPiecePayload.sendSeeded(level, Piece.ABSORB_AWAKEN, MimicGeometry.chest(t, 1), heart, 1, p, 0, hit);
            t.invulnerableTime = 0;
            t.hurt(PowerDamage.of(p), 4);
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 1));
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
            hit++;
        }
        SetPiecePayload.sendSeeded(level, Piece.ABSORB_TAKEN, heart, heart, 1.5F, p, 6, -1);
        if (saved != null && saved != p && saved.isAlive()) StyleOps.heal(saved, 4);
        int count = hit;
        later(p, 6, () -> StyleOps.heal(p, Math.min(BREATH_HEAL_MOST, BREATH_HEAL * count)));
        sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.4F, .6F);
        sound(p, p.position(), SoundEvents.SCULK_SHRIEKER_SHRIEK, .5F, .8F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(level, p.position(), 20, .3F, 8);
    }

    // ------------------------------------------------------------------
    // The schedule
    // ------------------------------------------------------------------

    /** Runs {@code run} {@code ticks} from now, if {@code owner} is still here then. */
    public static void later(ServerPlayer owner, int ticks, Runnable run) {
        if (ticks <= 0) { run.run(); return; }
        LATER.add(new Later(owner, owner.serverLevel().getGameTime() + ticks, run));
    }

    /** How many things are still due (for tests). */
    public static int pending() { return LATER.size(); }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) {
        if (!LATER.isEmpty()) {
            for (Later l : List.copyOf(LATER)) {
                if (l.owner.isRemoved() || !l.owner.isAlive()) { LATER.remove(l); continue; }
                if (l.owner.serverLevel().getGameTime() < l.at) continue;
                LATER.remove(l);
                try { l.run.run(); }
                catch (RuntimeException e) { HeroesEvolved.LOGGER.error("Absorption skill failed", e); }
            }
        }
        for (Siphon s : List.copyOf(SIPHONS.values())) tickSiphon(s);
        if (!BREATHLESS.isEmpty() && event.getServer().getTickCount() % 200 == 0)
            BREATHLESS.values().removeIf(b -> b.owner.isRemoved() || b.owner.serverLevel().getGameTime() > b.until);
    }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        LATER.clear();
        SIPHONS.clear();
        BREATHLESS.clear();
    }

    /** The colour of what {@code p} holds, for a piece's seed, or -1 (their own crimson). */
    static int colour(ServerPlayer p) {
        ResourceLocation held = AbsorptionService.held(p);
        return held == null ? -1 : MimicColors.color(held.getPath()) & 0xFFFFFF;
    }

    private static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) {
        p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }
}
