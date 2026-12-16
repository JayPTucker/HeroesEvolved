package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.AbilityRanges;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.RadiationStatePayload;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import net.neoforged.neoforge.network.PacketDistributor;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Induced radioactivity: heat, a spreading sickness, electromagnetic pulses and a blast. Core (the stored
 * "stress") builds as the caster uses the power and is hurt, and the hotter it runs the stronger they are:
 * Hot at 40 (+25% damage, and the heat sets things alight), Glowing at 60 (radiation leaks onto nearby
 * enemies), Critical at 80 (+50%). At 100 they must vent (Meltdown Beam, EMP or Critical Mass) or containment
 * fails. The radiation is a stacking Radiation Sickness that spreads from the dead.
 */
public final class RadiationService {
    public static final int MAXIMUM_MASS = 100;
    private static final int GLOW_THRESHOLD = 60;
    public static final int BREACH_COUNTDOWN_TICKS = 3 * 20;
    public static final int DETONATION_COUNTDOWN_TICKS = 25 * 20;
    private static final int FINAL_BUILDUP_TICKS = 3 * 20;
    private static final int BREACH_TINT = 0x80FFFF60, DETONATION_TINT = 0x30FFFFE0;
    /** Damage taken during a voluntary charge that knocks it out of you. */
    public static final float CHARGE_BREAK_DAMAGE = 8;
    /** Damage taken so far by each caster during a voluntary charge. */
    private static final Map<UUID, Float> CHARGE_DAMAGE = new HashMap<>();
    /** Ticks of a charge spent rising before the caster hangs in the air. */
    private static final int CHARGE_RISE_TICKS = 16;
    private static final DustParticleOptions RADIANCE =
            new DustParticleOptions(new Vector3f(0.75F, 1.0F, 0.45F), 1.1F);
    private static final DustParticleOptions WHITE_HOT =
            new DustParticleOptions(new Vector3f(1.0F, 1.0F, 0.9F), 1.4F);

    public static final int HOT = 40, CRITICAL = 80;
    private static final int EMISSION_MIN_TICKS = 8, EMISSION_MAX_TICKS = 100, ZONE_TICKS = 160;
    /** Controlled Emission's action id and its fallback stamina a second while the beam is held. */
    private static final String EMISSION_ID = "radiation_meltdown_beam";
    private static final double EMISSION_DRAIN = 12;

    private static final class Emission {
        final ServerPlayer player; final int level; final long started; final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
        boolean released;
        Emission(ServerPlayer player, int level, long started) {
            this.player = player; this.level = level; this.started = started; this.dimension = player.level().dimension();
        }
    }
    private record Zone(UUID owner, ServerLevel level, Vec3 center, double radius, long until) {}
    private static final Map<UUID, Emission> EMISSIONS = new HashMap<>();
    private static final List<Zone> ZONES = new java.util.ArrayList<>();
    private static final Map<UUID, Long> BREACHES = new HashMap<>();
    private static final Map<UUID, Detonation> DETONATIONS = new HashMap<>();
    private static final Map<UUID, Long> LAST_HELD = new HashMap<>();
    private static final Map<UUID, Long> LAST_HURT = new HashMap<>();

    private RadiationService() {
    }

    // ------------------------------------------------------------------
    // Critical Mass
    // ------------------------------------------------------------------

    public static int mass(ServerPlayer player) {
        return player.getData(ModDataAttachments.PLAYER_RADIATION_STRESS);
    }

    /** Lowers Critical Mass by up to {@code amount}; returns how much was actually vented. */
    public static int vent(ServerPlayer player, int amount) {
        int mass = mass(player), vented = Math.min(mass, Math.max(0, amount));
        player.setData(ModDataAttachments.PLAYER_RADIATION_STRESS, mass - vented);
        syncVisuals(player);
        return vented;
    }

    /** Raises Critical Mass. At 100% containment begins to fail. */
    public static void addMass(ServerPlayer player, int amount) {
        if (amount > 0 && com.jayptucker.heroesevolved.amplify.Amplification.surged(player)) amount = amount * 3 / 2;
        int mass = Math.min(MAXIMUM_MASS, mass(player) + amount);
        player.setData(ModDataAttachments.PLAYER_RADIATION_STRESS, mass);
        syncVisuals(player);
        if (mass >= MAXIMUM_MASS && !BREACHES.containsKey(player.getUUID())
                && !DETONATIONS.containsKey(player.getUUID())
                && !RadiationSkills.overdriven(player) && !RadiationSkills.overdrive(player)) {
            BREACHES.put(player.getUUID(),
                    player.serverLevel().getGameTime() + BREACH_COUNTDOWN_TICKS);
            player.sendSystemMessage(Component.literal(
                    "You're losing control! Vent it NOW, or it all comes out at once.")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            ScreenTintPayload.send(player, BREACH_TINT, BREACH_COUNTDOWN_TICKS,
                    ScreenTintPayload.Style.PULSE);
            player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5F, 1.4F);
        }
    }

    private static void setMass(ServerPlayer player, int mass) {
        player.setData(ModDataAttachments.PLAYER_RADIATION_STRESS, Math.clamp(mass, 0, MAXIMUM_MASS));
        if (mass < MAXIMUM_MASS && BREACHES.remove(player.getUUID()) != null) {
            ScreenTintPayload.send(player, BREACH_TINT, 0, ScreenTintPayload.Style.PULSE);
        }
    }

    /** Actual health damage raises stress; blocked or canceled damage contributes nothing. */
    public static void hurtStress(ServerPlayer player, float damage) {
        if (damage <= 0 || !Float.isFinite(damage) || PowerIntroService.isActive(player)) return;
        LAST_HURT.put(player.getUUID(), player.serverLevel().getGameTime());
        Detonation charging = DETONATIONS.get(player.getUUID());
        if (charging != null && charging.voluntary) {
            float taken = CHARGE_DAMAGE.merge(player.getUUID(), damage, Float::sum);
            if (taken >= CHARGE_BREAK_DAMAGE) breakCharge(player);
        }
        addMass(player, Math.clamp((int) Math.ceil(damage * 3), 1, MAXIMUM_MASS));
    }

    public static RadiationStatePayload visualState(ServerPlayer player) {
        if (EclipseService.arePowersSuppressed(player))
            return new RadiationStatePayload(player.getId(), player.getUUID(), 0, 0, 1);
        int remaining = PowerIntroService.radiationChargeRemaining(player), duration = 600;
        Detonation detonation = DETONATIONS.get(player.getUUID());
        if (remaining <= 0 && detonation != null) {
            remaining = (int) Math.max(0, detonation.at - player.serverLevel().getGameTime());
            duration = detonation.duration;
        }
        return new RadiationStatePayload(player.getId(), player.getUUID(), mass(player), remaining, duration, RadiationSkills.overdriven(player));
    }
    public static void syncVisuals(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, visualState(player));
    }
    public static void refreshGlow(ServerPlayer player) { updateGlow(player); syncVisuals(player); }

    public static void awakeningRelease(ServerPlayer player) {
        nuclearBlast(player, true);
        setMass(player, 40);
        refreshGlow(player);
    }

    // ------------------------------------------------------------------
    // Radiant Touch
    // ------------------------------------------------------------------

    /**
     * Hands that burn white-hot: a cone of heat and radiation from the palms, up to six creatures
     * within eight blocks. With nothing in reach, the heat works on what you aim at instead (it boils
     * water, thaws ice, melts iron doors and bars). Critical Core sets the targets alight.
     */
    public static boolean radiantTouch(ServerPlayer player, int powerLevel) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition(), aim = player.getLookAngle().normalize();
        boolean searing = RadiationSkills.has(player, RadiationSkills.SEARING_PALMS);
        double reach = searing ? 11.0D : 8.0D;
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().expandTowards(aim.scale(reach)).inflate(3.0D),
                        entity -> hostile(player, entity) && player.hasLineOfSight(entity) && inCone(eye, aim, entity, reach, 0.8D))
                .stream().sorted(java.util.Comparator.comparingDouble(player::distanceToSqr)).limit(6).toList();
        if (targets.isEmpty() && heatBlock(player)) {
            addMass(player, 6);
            SetPiecePayload.send(level, Piece.RAD_HEAT, hand(player), eye.add(aim.scale(5)), 0.6F, null);
            MasteryService.markPowerUse(player, ModAbilities.RADIATION_ID);
            return true;
        }
        if (targets.isEmpty()) {
            player.displayClientMessage(Component.literal("Your hands glow white, but there's nothing close enough to burn."), true);
            return false;
        }
        float multiplier = multiplier(player);
        boolean hot = mass(player) >= HOT, critical = mass(player) >= CRITICAL;
        for (LivingEntity target : targets) {
            target.hurt(PowerDamage.of(player), (3.0F + powerLevel) * multiplier);
            irradiate(target, player, critical ? 2 : 1, 120 + powerLevel * 20);
            if (hot) target.igniteForSeconds(critical ? 5.0F : 3.0F);
            // The heat throws them back along the cone, harder the closer they stood.
            double closeness = 1 - 0.5 * Math.min(1, target.distanceTo(player) / reach);
            double resist = Math.max(0.2, 1 - target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
            target.setDeltaMovement(target.getDeltaMovement().scale(0.3).add(new Vec3(aim.x, 0, aim.z).normalize()
                    .scale((searing ? 1.15 : 0.85) * closeness * resist)).add(0, 0.28 * resist, 0));
            target.hurtMarked = true;
            if (target instanceof ServerPlayer other) other.connection.send(new ClientboundSetEntityMotionPacket(other));
            AbilityEffects.send(level, Kind.RADIATION_DOSE, target.getBoundingBox().getCenter(), target.position(), target.getBbWidth());
        }
        SetPiecePayload.send(level, Piece.RAD_HEAT, hand(player), eye.add(aim.scale(reach)), critical ? 1.4F : hot ? 1.15F : 1.0F, null);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.9F, 0.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.5F, 0.5F);
        ArmPosePayload.show(player, ArmPose.RAD_PALMS, 10);
        addMass(player, searing && targets.size() >= 3 ? 12 : 6);
        MasteryService.markPowerUse(player, ModAbilities.RADIATION_ID);
        return true;
    }

    private static boolean inCone(Vec3 eye, Vec3 aim, LivingEntity entity, double reach, double cosine) {
        Vec3 to = entity.getBoundingBox().getCenter().subtract(eye);
        double distance = to.length();
        return distance <= reach + entity.getBbWidth() && (distance < 1.2D || to.normalize().dot(aim) >= cosine);
    }

    /**
     * The casting palm: the main arm's shoulder (1.375 up, or 1.17 crouching, 0.3125 out from the body's facing), then
     * most of an arm's length along the look. Beams leave here, beside the body, so they read from behind too.
     */
    /** The palm the heat leaves from: {@link RadiationGeometry#hand}, where the art draws it too. */
    public static Vec3 hand(ServerPlayer player) { return RadiationGeometry.hand(player, 1); }

    /** Close-range heat boils water, thaws ice and melts metal locks. */
    private static boolean heatBlock(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(AbilityRanges.ranged(5.0))),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.SOURCE_ONLY, player));
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        boolean ice = state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE) || state.is(Blocks.FROSTED_ICE);
        boolean snow = state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW);
        boolean metal = state.is(Blocks.IRON_DOOR) || state.is(Blocks.IRON_TRAPDOOR) || state.is(Blocks.IRON_BARS);
        boolean water = state.is(Blocks.WATER) && state.getFluidState().is(Fluids.WATER);
        if (!(ice || snow || metal || water) || !player.mayBuild() || !level.mayInteract(player, pos)
                || !level.getWorldBorder().isWithinBounds(pos)
                || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()) return false;
        if (water) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        else if (ice) level.setBlock(pos, level.dimensionType().ultraWarm() ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState(), 3);
        else if (!level.destroyBlock(pos, metal, player)) return false;
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + .5, pos.getY() + .7, pos.getZ() + .5, 5, .3, .4, .3, .03);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1, 0.8F);
        AbilityEffects.send(level, Kind.NUCLEAR_CHARGE, Vec3.atBottomCenterOf(pos), Vec3.atCenterOf(pos), .5);
        return true;
    }

    /** One stage of Radiation Sickness, kept for at least {@code durationTicks}. */
    public static void irradiate(LivingEntity target, int durationTicks) {
        RadiationSickness.dose(target, null, 1, durationTicks);
    }

    /** Doses a target on the caster's behalf, so the sickness and any chain reaction are theirs. */
    public static void irradiate(LivingEntity target, ServerPlayer caster, int stages, int durationTicks) {
        RadiationSickness.dose(target, caster, stages, durationTicks);
    }

    /** How much harder the caster's radiation hits at their current Core. */
    public static float multiplier(ServerPlayer player) {
        if (RadiationSkills.overdriven(player)) return 2.0F;
        int core = mass(player);
        return core >= CRITICAL ? 1.5F : core >= HOT ? 1.25F : 1.0F;
    }

    static boolean hostile(ServerPlayer player, LivingEntity target) {
        return com.jayptucker.heroesevolved.expansion.ExpansionSkills.hostile(player, target);
    }

    // ------------------------------------------------------------------
    // Contaminated ground
    // ------------------------------------------------------------------

    /**
     * Leaves {@code radius} blocks round {@code center} contaminated for {@code ticks}: enemies standing in it
     * keep getting dosed. A caster keeps at most two such patches; a third replaces the oldest.
     */
    public static void contaminate(ServerPlayer player, Vec3 center, double radius, int ticks) {
        contaminate(player, center, radius, ticks, 3);
    }

    /** As above, keeping at most {@code cap} patches for the caster (a Glowing Path trail keeps more). */
    public static void contaminate(ServerPlayer player, Vec3 center, double radius, int ticks, int cap) {
        ServerLevel level = player.serverLevel();
        List<Zone> mine = ZONES.stream().filter(z -> z.owner.equals(player.getUUID())).toList();
        if (mine.size() >= cap) ZONES.remove(mine.getFirst());
        ZONES.add(new Zone(player.getUUID(), level, center, radius, level.getGameTime() + ticks));
    }

    // ------------------------------------------------------------------
    // Stress venting
    // ------------------------------------------------------------------

    /**
     * An electromagnetic pulse: redstone within sixteen blocks goes dead for ten seconds, and so do powered
     * machines (Forge Energy machines are drained and stop; Create's shafts seize). Enemies within ten are
     * thrown off balance and revealed, and the pulse carries 25 Core out of you. Your panic vent.
     */
    public static void emp(ServerPlayer player) {
        var grid = RadiationEmp.pulse(player);
        ServerLevel level = player.serverLevel();
        if (grid.machines() > 0) player.displayClientMessage(Component.literal(grid.machines() == 1 ? "A machine dies in the pulse."
                : grid.machines() + " machines die in the pulse.").withStyle(ChatFormatting.AQUA), false);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(10.0D),
                entity -> hostile(player, entity) && Targeting.reachSqr(entity, player) <= 100)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
            if (target instanceof net.minecraft.world.entity.Mob mob) mob.getNavigation().stop();
            // The pulse's front shoves them away, harder the closer they stand.
            Vec3 out = target.position().subtract(player.position()).multiply(1, 0, 1);
            out = out.lengthSqr() < 1.0E-4 ? player.getLookAngle().multiply(1, 0, 1) : out.normalize();
            double k = 1 - 0.6 * Math.min(1, target.distanceTo(player) / 10.0D);
            double resist = Math.max(0.2, 1 - target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
            target.setDeltaMovement(out.scale(1.3 * k * resist).add(0, 0.4 * resist, 0));
            target.hurtMarked = true;
            if (target instanceof ServerPlayer other) other.connection.send(new ClientboundSetEntityMotionPacket(other));
        }
        SetPiecePayload.send(level, Piece.RAD_EMP, player.position(), player.position().add(0, 1, 0), RadiationEmp.RADIUS, null);
        CameraShakePayload.sendAround(level, player.position(), 20.0D, 0.7F, 8);
        boolean safe = RadiationSkills.has(player, RadiationSkills.SAFE_VENTING);
        int vented = vent(player, safe ? 40 : 25);
        if (safe && vented > 0) com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(player, vented / 2);
        if (vented > 0) player.displayClientMessage(Component.literal("The pulse carries " + vented + " Core out of you.")
                .withStyle(ChatFormatting.AQUA), true);
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.4F, 0.6F);
        level.playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8F, 0.6F);
        ArmPosePayload.show(player, ArmPose.RAD_FLARE, 12);
        MasteryService.markPowerUse(player, ModAbilities.RADIATION_ID);
    }

    /** Is {@code at} inside contaminated ground this caster left? */
    public static boolean inOwnZone(ServerPlayer player, Vec3 at) {
        return ZONES.stream().anyMatch(z -> z.owner.equals(player.getUUID()) && z.level == player.serverLevel()
                && z.center.distanceToSqr(at) <= (z.radius + 1) * (z.radius + 1));
    }

    public static boolean canVent(ServerPlayer player) {
        return PowerIntroService.radiationChargeRemaining(player) == 0 && mass(player) >= 10 && !isEmitting(player);
    }

    public static boolean isEmitting(ServerPlayer player) {
        return EMISSIONS.containsKey(player.getUUID());
    }

    /** The key went down: start venting Core through a held beam. It runs at least a moment even if tapped. */
    public static boolean startEmission(ServerPlayer player, int powerLevel) {
        if (PowerIntroService.radiationChargeRemaining(player) > 0) return false;
        if (mass(player) < 10) {
            player.displayClientMessage(Component.literal("Not enough Core built up to vent (" + mass(player) + "%)."), true);
            return false;
        }
        EMISSIONS.put(player.getUUID(), new Emission(player, powerLevel, player.serverLevel().getGameTime()));
        // Held for as long as it is paid for: the beam vents Core AND drains stamina every tick it runs.
        com.jayptucker.heroesevolved.energy.StaminaDrain.start(player, EMISSION_ID,
                com.jayptucker.heroesevolved.ability.PowerBalance.drain(EMISSION_ID, EMISSION_DRAIN), false,
                () -> { if (EMISSIONS.remove(player.getUUID()) != null) endEmission(player); });
        ArmPosePayload.show(player, ArmPose.RAD_PALMS, EMISSION_MAX_TICKS + 10);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 1.0F, 1.6F);
        return true;
    }

    /** The key came up. A tap still lets the beam run its minimum. */
    public static void releaseEmission(ServerPlayer player) {
        Emission emission = EMISSIONS.get(player.getUUID());
        if (emission != null) emission.released = true;
    }

    /** Shift + key: stop venting at once. */
    public static boolean stopEmission(ServerPlayer player) {
        Emission emission = EMISSIONS.remove(player.getUUID());
        if (emission == null) return false;
        endEmission(player);
        return true;
    }

    private static void endEmission(ServerPlayer player) {
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(player, EMISSION_ID);
        ArmPosePayload.clear(player);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0F, 1.6F);
    }

    private static void tickEmission(Emission emission, long now) {
        ServerPlayer player = emission.player;
        long held = now - emission.started;
        if (!player.isAlive() || player.isRemoved() || !emission.dimension.equals(player.level().dimension())
                || EclipseService.arePowersSuppressed(player) || mass(player) <= 0 || held > EMISSION_MAX_TICKS
                || emission.released && held >= EMISSION_MIN_TICKS) {
            EMISSIONS.remove(player.getUUID());
            endEmission(player);
            if (mass(player) <= 0) player.displayClientMessage(Component.literal("Vented. Your core runs cool.").withStyle(ChatFormatting.GREEN), true);
            return;
        }
        if (now % 2 == 0) meltdownBeam(player, emission.level, now % 4 == 0);
        if (now % 20 == 0) player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 1.5F, 1.4F);
    }

    /** One pulse of Controlled Emission at full strength. Kept for callers that fire a single burst. */
    public static boolean meltdownBeam(ServerPlayer player, int powerLevel) {
        if (PowerIntroService.radiationChargeRemaining(player) > 0 || mass(player) <= 0) return false;
        meltdownBeam(player, powerLevel, true);
        return true;
    }

    /**
     * Controlled Emission: a piercing beam of heat along your aim. Each damaging pulse vents 3 Core and
     * hits everything on the line, harder the more Core is still inside you.
     */
    private static void meltdownBeam(ServerPlayer player, int powerLevel, boolean damageTick) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(ProjectileRanges.RADIATION_BEAM)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 end = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : eye.add(look.scale(ProjectileRanges.RADIATION_BEAM));
        int core = mass(player);
        SetPiecePayload.send(level, Piece.RAD_BEAM, hand(player), end, 0.6F + core / 100.0F, null);
        if (!damageTick) return;
        float damage = (1.5F + powerLevel * 0.4F + core / 25.0F) * multiplier(player)
                * (RadiationSkills.has(player, RadiationSkills.FOCUSED_BEAM) ? 1.3F : 1.0F);
        if (RadiationSkills.has(player, RadiationSkills.SAFE_VENTING)) com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(player, 1);
        // It pierces: everything along the line is struck.
        for (Entity entity : level.getEntities(player, new AABB(eye, end).inflate(1.2D), Entity::isAlive)) {
            if (!(entity instanceof LivingEntity living) || !hostile(player, living)) continue;
            Vec3 toEntity = living.getBoundingBox().getCenter().subtract(eye);
            double along = toEntity.dot(look);
            if (along < 0.0D || along > eye.distanceTo(end)
                    || toEntity.subtract(look.scale(along)).length() > 1.4D + living.getBbWidth() / 2
                    || level.clip(new ClipContext(eye, living.getBoundingBox().getCenter(),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
            living.invulnerableTime = 0;
            living.hurt(PowerDamage.of(player), damage);
            living.igniteForSeconds(3.0F);
            if (level.getGameTime() % 12 == 0) irradiate(living, player, 1, 100);
        }
        if (hit.getType() == HitResult.Type.BLOCK && level.getGameTime() % 10 == 0)
            level.sendParticles(ParticleTypes.LAVA, end.x, end.y, end.z, 3, 0.2D, 0.2D, 0.2D, 0.0D);
        level.playSound(null, end.x, end.y, end.z, SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 0.8F, 1.4F);
        CameraShakePayload.sendAround(level, player.position(), 6.0D, 0.25F, 4);
        setMass(player, core - 3);
        syncVisuals(player);
        MasteryService.markPowerUse(player, ModAbilities.RADIATION_ID);
    }

    // ------------------------------------------------------------------
    // Critical Mass
    // ------------------------------------------------------------------

    public static boolean isDetonating(ServerPlayer player) {
        return DETONATIONS.containsKey(player.getUUID());
    }

    /**
     * Let it all out. Both routes take 25 seconds, including the breach warning for an involuntary charge.
     * Shift or {@link #CHARGE_BREAK_DAMAGE} damage can interrupt a voluntary charge.
     */
    public static void beginDetonation(ServerPlayer player, int powerLevel, boolean voluntary) {
        if (PowerIntroService.radiationChargeRemaining(player) > 0 || isDetonating(player)) return;
        CHARGE_DAMAGE.remove(player.getUUID());
        int duration = DETONATION_COUNTDOWN_TICKS - (voluntary ? 0 : BREACH_COUNTDOWN_TICKS);
        DETONATIONS.put(player.getUUID(), new Detonation(
                player.serverLevel().getGameTime() + duration, duration, voluntary));
        if (BREACHES.remove(player.getUUID()) != null) {
            ScreenTintPayload.send(player, BREACH_TINT, 0, ScreenTintPayload.Style.PULSE);
        }
        player.setGlowingTag(true);
        beginChargeEffects(player);
        player.sendSystemMessage(Component.literal(voluntary
                ? "You stop holding it in. (Shift + key to stop it.)"
                : "Containment fails!").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
        if (voluntary) {
            MasteryService.markPowerUse(player, ModAbilities.RADIATION_ID);
        }
        syncVisuals(player);
    }

    private static void showDetonationEffects(ServerPlayer player) {
        ArmPosePayload.show(player, ArmPose.RAD_FLARE, 40);
        ScreenTintPayload.send(player, DETONATION_TINT, 40, ScreenTintPayload.Style.HOLD);
    }

    public static void clearDetonationEffects(ServerPlayer player) {
        ScreenTintPayload.send(player, DETONATION_TINT, 0, ScreenTintPayload.Style.HOLD);
        ArmPosePayload.clearIf(player, ArmPose.RAD_FLARE);
        MeltdownField.end(player);
    }

    /** Both the first loss of control and V use the same reactor, pose, heat and radiation. */
    public static void beginChargeEffects(ServerPlayer player) {
        showDetonationEffects(player);
        SetPiecePayload.send(player.serverLevel(), Piece.RAD_CHARGE, player.position(), player.position().add(0, 1, 0),
                60, player);
    }

    public static void tickCharge(ServerPlayer player, int elapsed, int duration, boolean held) {
        long gameTime = player.serverLevel().getGameTime();
        int remaining = duration - elapsed;
        boolean rising = !held && elapsed < CHARGE_RISE_TICKS;
        player.setDeltaMovement(player.getDeltaMovement().multiply(0.2D, 0.0D, 0.2D)
                .add(0.0D, rising ? 0.16D : 0.0D, 0.0D));
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        player.resetFallDistance();
        ServerLevel level = player.serverLevel();
        float intensity = Math.clamp(elapsed / (float) duration, 0, 1);
        boolean finalBuildup = remaining <= FINAL_BUILDUP_TICKS;
        MeltdownField.tick(player, intensity, held);
        if (gameTime % 3 == 0) level.sendParticles(WHITE_HOT, player.getX(), player.getY() + 1.0D, player.getZ(),
                2, 0.4D, 0.6D, 0.4D, 0.0D);
        if (gameTime % (finalBuildup && !held ? 8 : 20) == 0) {
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_AMBIENT,
                    SoundSource.PLAYERS, 2.0F, 0.6F + intensity);
            CameraShakePayload.sendAround(level, player.position(), 32.0D,
                    (held ? .2F : .4F) + intensity * intensity * (held ? .4F : 1.6F), 10);
        }
        if (gameTime % 20 == 0) {
            showDetonationEffects(player);
            syncVisuals(player);
        }
    }

    // ------------------------------------------------------------------
    // Containment from outside
    // ------------------------------------------------------------------

    /** About to blow: containment is failing (the warning) or the blast is already charging. */
    public static boolean critical(ServerPlayer player) {
        return BREACHES.containsKey(player.getUUID()) || DETONATIONS.containsKey(player.getUUID());
    }

    /**
     * Anyone about to blow: a radioactive player's warning or charge, or a villager in meltdown. The one question every
     * containment from outside asks (a speedster's run, a force bubble), with {@link #holdBack} and {@link #defuse(LivingEntity, int, ServerPlayer)}.
     */
    public static boolean aboutToBlow(LivingEntity t) {
        return t instanceof ServerPlayer p ? critical(p) : com.jayptucker.heroesevolved.village.VillagerMeltdown.critical(t);
    }
    /** One more tick held back, for either kind of reactor. */
    public static void holdBack(LivingEntity t) {
        if (t instanceof ServerPlayer p) hold(p); else com.jayptucker.heroesevolved.village.VillagerMeltdown.hold(t);
    }
    /** Defused from outside, for either kind: a player's Core settles at {@code core}; a villager is only a villager again. */
    public static void defuse(LivingEntity t, int core, ServerPlayer by) {
        if (t instanceof ServerPlayer p) defuse(p, core); else com.jayptucker.heroesevolved.village.VillagerMeltdown.defuse(t, by);
    }

    /** One more tick held back: neither the warning nor the charge runs down while something outside contains it. */
    public static void hold(ServerPlayer player) {
        UUID id = player.getUUID();
        if (!critical(player)) return;
        long now = player.serverLevel().getGameTime();
        Long previous = LAST_HELD.put(id, now);
        if (previous != null && previous == now) return;
        BREACHES.computeIfPresent(id, (key, at) -> at + 1);
        DETONATIONS.computeIfPresent(id, (key, d) -> new Detonation(d.at + 1, d.duration, d.voluntary));
    }

    /**
     * The blast is defused from outside: the warning and any charge, voluntary or not, end, and Core settles at
     * {@code core}.
     */
    public static void defuse(ServerPlayer player, int core) {
        boolean was = critical(player);
        if (BREACHES.remove(player.getUUID()) != null) {
            ScreenTintPayload.send(player, BREACH_TINT, 0, ScreenTintPayload.Style.PULSE);
        }
        if (DETONATIONS.remove(player.getUUID()) != null) clearDetonationEffects(player);
        LAST_HELD.remove(player.getUUID());
        CHARGE_DAMAGE.remove(player.getUUID());
        RadiationDecay.clear(player);
        setMass(player, Math.min(mass(player), core));
        refreshGlow(player);
        if (was) player.sendSystemMessage(Component.literal("Something tore the heat out of you. The light is gone.")
                .withStyle(ChatFormatting.AQUA));
    }

    /** Hit hard enough while charging: the light is knocked back in. Only a voluntary charge can be broken. */
    public static boolean breakCharge(ServerPlayer player) {
        Detonation detonation = DETONATIONS.get(player.getUUID());
        if (detonation == null || !detonation.voluntary) return false;
        DETONATIONS.remove(player.getUUID());
        CHARGE_DAMAGE.remove(player.getUUID());
        updateGlow(player);
        RadiationDecay.clear(player);
        clearDetonationEffects(player);
        syncVisuals(player);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.5F, 0.5F);
        player.sendSystemMessage(Component.literal("The blow knocks the light back into you. The charge is broken.")
                .withStyle(ChatFormatting.RED));
        return true;
    }

    /** "You have to hold it in." Aborts a voluntary detonation. */
    public static boolean holdItIn(ServerPlayer player) {
        Detonation detonation = DETONATIONS.get(player.getUUID());
        if (PowerIntroService.radiationChargeRemaining(player) > 0 || detonation == null || !detonation.voluntary) {
            return false;
        }
        boolean critical = mass(player) >= CRITICAL;
        DETONATIONS.remove(player.getUUID());
        updateGlow(player);
        RadiationDecay.clear(player);
        clearDetonationEffects(player);
        syncVisuals(player);
        player.sendSystemMessage(Component.literal(
                "You hold it in. The light sinks back beneath your skin.")
                .withStyle(ChatFormatting.GREEN));
        if (critical) com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(player, ModAbilities.RADIATION_ID);
        return true;
    }

    /**
     * A nuclear blast where {@code owner} stands, with everything that makes it land: the flash, the boom, the shaking,
     * the white-out, the cloud and the far-off witnesses. A radioactive player's Critical Mass and a villager's meltdown
     * both go off through here, at the same size.
     */
    public static void nuclearBlast(LivingEntity owner, boolean awakening) {
        if (!(owner.level() instanceof ServerLevel level)) return;
        Vec3 center = owner.position();
        if (owner instanceof ServerPlayer player) RadiationDecay.clear(player);
        MeltdownField.end(owner);
        NuclearFallout.begin(owner, awakening);

        // The blast is drawn as a shape (the white flash, the shock ring, the fireball): no vanilla explosion cloud on top.
        com.jayptucker.heroesevolved.network.SetPiecePayload.send(level, com.jayptucker.heroesevolved.styles.Piece.RAD_SLAM,
                center, center.add(0, 1, 0), 9, null);
        level.sendParticles(ParticleTypes.FLASH, center.x, center.y + 1.0D, center.z,
                1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.playSound(null, center.x, center.y, center.z,
                com.jayptucker.heroesevolved.sounds.ModSounds.NUCLEAR_BLAST.get(), SoundSource.PLAYERS, 4.0F, 1.0F);
        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 4.0F, 0.4F);
        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 4.0F, 0.5F);
        CameraShakePayload.sendAround(level, center, 300.0D, 3.5F, awakening ? 120 : 80);
        ScreenTintPayload.sendAround(level, center, 128.0D, 0xD0FFFFFF, 12,
                ScreenTintPayload.Style.FLASH);
        warnDistantWitnesses(owner, center);
    }

    private static void detonate(ServerPlayer player) {
        nuclearBlast(player, false);
        // The caster is immune to their own emissions; ordinary attacks remain dangerous after the intro.
        setMass(player, 0);
        refreshGlow(player);
        clearDetonationEffects(player);
    }

    /** Far-off players see the sky flash; those who've stood in Odessa on the Last Day recognise it. */
    private static void warnDistantWitnesses(LivingEntity source, Vec3 center) {
        for (ServerPlayer witness : ((ServerLevel) source.level()).players()) {
            double distance = witness.position().distanceTo(center);
            if (witness == source || distance < 128.0D || distance > 1024.0D) {
                continue;
            }
            witness.displayClientMessage(Component.literal(
                    "The sky flashes white in the distance.")
                    .withStyle(ChatFormatting.YELLOW), true);
            ScreenTintPayload.send(witness, 0x50FFFFFF, 12, ScreenTintPayload.Style.FLASH);
            if (witness.getData(ModDataAttachments.PLAYER_SEEN_FUTURE_CITY.get())) {
                witness.sendSystemMessage(Component.literal(
                        "You've seen that light before. On an avenue in Odessa, at 6:14.")
                        .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
            }
        }
    }

    // ------------------------------------------------------------------
    // Passive, intro hooks, overexertion
    // ------------------------------------------------------------------

    /** Overexertion: the radiation burns from the inside. */
    public static void radiationBurn(ServerPlayer player) {
        addMass(player, 25);
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0));
        player.sendSystemMessage(Component.literal(
                "Something inside you flares hotter. Your stress surges.")
                .withStyle(ChatFormatting.YELLOW));
    }

    /** Above 60% you visibly glow, and radiation leaks onto nearby creatures. */
    private static void updateGlow(ServerPlayer player) {
        boolean glowing = !EclipseService.arePowersSuppressed(player) && (mass(player) >= GLOW_THRESHOLD || isDetonating(player)
                || PowerIntroService.radiationChargeRemaining(player) > 0);
        if (player.hasGlowingTag() != glowing) {
            player.setGlowingTag(glowing);
        }
    }

    public static void tickPlayer(ServerPlayer player, long gameTime) {
        if (PowerIntroService.radiationChargeRemaining(player) > 0) {
            player.setGlowingTag(true);
            if (gameTime % 20 == 0) syncVisuals(player);
            return;
        }
        int mass = mass(player);
        if (mass >= MAXIMUM_MASS && !BREACHES.containsKey(player.getUUID()) && !isDetonating(player)) addMass(player, 0);

        // Mass bleeds away slowly while you rest.
        if (gameTime % (RadiationSkills.has(player, RadiationSkills.HOT_START) ? 40 : 20) == 0 && mass > 0
                && !BREACHES.containsKey(player.getUUID()) && !isDetonating(player)
                && gameTime - LAST_HURT.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2) > 100) {
            setMass(player, mass - 1);
        }

        if (gameTime % 10 == 0) updateGlow(player);
        // The HUD gauge reads this; send it a little more often while Core is changing.
        if (gameTime % 10 == 0) syncVisuals(player);
        // A Geiger counter's crackle around a hot reactor, faster the hotter it runs.
        if (mass >= HOT && player.getRandom().nextInt(100) < mass / 4)
            player.serverLevel().playSound(null, player.getX(), player.getY() + 1, player.getZ(), SoundEvents.NOTE_BLOCK_HAT.value(),
                    SoundSource.PLAYERS, 0.25F, 1.7F + player.getRandom().nextFloat() * 0.3F);

        if (mass >= GLOW_THRESHOLD && gameTime % 8 == 0) {
            player.serverLevel().sendParticles(RADIANCE, player.getX(), player.getY() + 1.0D,
                    player.getZ(), 1, 0.35D, 0.6D, 0.35D, 0.0D);
        }
        if (mass >= GLOW_THRESHOLD && gameTime % 40 == 0) {
            // The leak reaches enemies only: your friends are close to you on purpose.
            for (LivingEntity nearby : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                    player.getBoundingBox().inflate(3.0D), entity -> hostile(player, entity))) {
                RadiationSickness.dose(nearby, player, 1, 80, 1);
            }
        }
    }

    public static void tick(MinecraftServer server) {
        long gameTime = server.overworld().getGameTime();
        // An empath carrying Induced Radioactivity holds a Core of their own (an Echo adds Critical Mass): it bleeds away
        // and reaches their HUD as an owner's does. A copy let go takes its Core with it.
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (com.jayptucker.heroesevolved.ability.PowerResources.borrowed(player, com.jayptucker.heroesevolved.ability.PowerResources.Resource.CORE)) {
                if (!EclipseService.arePowersSuppressed(player)) tickPlayer(player, gameTime);
            } else if (mass(player) > 0 && com.jayptucker.heroesevolved.mimicry.MimicryService.borrower(player)
                    && !com.jayptucker.heroesevolved.ability.PowerResources.holds(player, com.jayptucker.heroesevolved.ability.PowerResources.Resource.CORE)) {
                setMass(player, 0);
                syncVisuals(player);
            }
        }
        NuclearFallout.tick(server);
        RadiationLeap.tick(server);
        RadiationSkills.tick(server);
        for (Emission emission : List.copyOf(EMISSIONS.values())) tickEmission(emission, emission.player.serverLevel().getGameTime());
        for (Zone zone : List.copyOf(ZONES)) {
            long now = zone.level.getGameTime();
            if (now >= zone.until) { ZONES.remove(zone); continue; }
            if (now % 10 == 0) SetPiecePayload.send(zone.level, Piece.RAD_ZONE, zone.center, zone.center.add(0, 1, 0), (float) zone.radius, null);
            if (now % 40 != 0) continue;
            ServerPlayer owner = server.getPlayerList().getPlayer(zone.owner);
            for (LivingEntity target : zone.level.getEntitiesOfClass(LivingEntity.class, new AABB(zone.center, zone.center).inflate(zone.radius, 2, zone.radius),
                    entity -> (owner == null ? !RadiationSickness.immune(entity) : hostile(owner, entity))
                            && Targeting.reachSqr(entity, zone.center) <= zone.radius * zone.radius + 4)) {
                RadiationSickness.dose(target, owner, RadiationSkills.zoneStages(owner), 100, owner != null && RadiationSkills.zoneStages(owner) > 1 ? 3 : 2);
            }
            zone.level.playSound(null, zone.center.x, zone.center.y, zone.center.z, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.3F, 1.9F);
        }

        for (Map.Entry<UUID, Long> entry : List.copyOf(BREACHES.entrySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                BREACHES.remove(entry.getKey());
            } else if (EclipseService.arePowersSuppressed(player)) {
                BREACHES.remove(entry.getKey());
                ScreenTintPayload.send(player, BREACH_TINT, 0, ScreenTintPayload.Style.PULSE);
                refreshGlow(player);
            } else if (gameTime >= entry.getValue()) {
                // Too late to vent: it all comes out.
                beginDetonation(player, PlayerProgressionService.getLevel(player), false);
            } else if (gameTime % 10 == 0) {
                player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS,
                        1.5F, 1.6F);
            }
        }

        for (Map.Entry<UUID, Detonation> entry : List.copyOf(DETONATIONS.entrySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Detonation detonation = entry.getValue();
            if (player == null || !player.isAlive()) {
                DETONATIONS.remove(entry.getKey());
                if (player != null) {
                    RadiationDecay.clear(player);
                    clearDetonationEffects(player);
                }
                continue;
            }
            long remaining = detonation.at - gameTime;
            if (remaining <= 0 || EclipseService.arePowersSuppressed(player)) {
                DETONATIONS.remove(entry.getKey());
                if (!EclipseService.arePowersSuppressed(player) && remaining <= 0) {
                    detonate(player);
                } else {
                    refreshGlow(player);
                    RadiationDecay.clear(player);
                    clearDetonationEffects(player);
                }
                continue;
            }

            boolean held = LAST_HELD.getOrDefault(player.getUUID(), Long.MIN_VALUE) == gameTime;
            tickCharge(player, detonation.duration - (int) remaining, detonation.duration, held);
        }
    }

    public static void stopAll(ServerPlayer player) {
        if (EMISSIONS.remove(player.getUUID()) != null) ArmPosePayload.clear(player);
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(player, EMISSION_ID);
        RadiationLeap.forget(player);
        RadiationSkills.forget(player);
        ZONES.removeIf(zone -> zone.owner.equals(player.getUUID()));
        RadiationDecay.clear(player);
        player.setData(ModDataAttachments.PLAYER_RADIATION_STRESS, 0);
        if (BREACHES.remove(player.getUUID()) != null) {
            ScreenTintPayload.send(player, BREACH_TINT, 0, ScreenTintPayload.Style.PULSE);
        }
        if (DETONATIONS.remove(player.getUUID()) != null) clearDetonationEffects(player);
        CHARGE_DAMAGE.remove(player.getUUID());
        LAST_HURT.remove(player.getUUID());
        LAST_HELD.remove(player.getUUID());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new RadiationStatePayload(player.getId(), player.getUUID(), 0, 0, 1));
        if (player.hasGlowingTag()) {
            player.setGlowingTag(false);
        }
    }

    public static void clear() {
        RadiationDecay.clearAll();
        BREACHES.clear(); DETONATIONS.clear(); LAST_HURT.clear();
        for (Emission e : List.copyOf(EMISSIONS.values())) com.jayptucker.heroesevolved.energy.StaminaDrain.stop(e.player, EMISSION_ID);
        EMISSIONS.clear(); ZONES.clear(); CHARGE_DAMAGE.clear();
        LAST_HELD.clear();
        RadiationSickness.clear();
        RadiationLeap.clear();
        RadiationSkills.clear();
        NuclearFallout.clear();
        RadiationEmp.clear();
    }

    public static void disconnect(ServerPlayer player) {
        int stress = mass(player);
        stopAll(player);
        player.setData(ModDataAttachments.PLAYER_RADIATION_STRESS, stress);
    }

    // ------------------------------------------------------------------

    private record Detonation(long at, int duration, boolean voluntary) {
    }
}
