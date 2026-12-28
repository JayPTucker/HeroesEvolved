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
 * What a Core does to the world when it isn't a move: the twenty-five seconds before it all goes, the blast, the ground left hot, and
 * everything somebody else can do to stop it. How much there is and how it climbs is {@link Core}; the moves are {@link RadiationMoves}.
 */
public final class RadiationService {
    public static final int MAXIMUM_MASS = 100;
    public static final int DETONATION_COUNTDOWN_TICKS = 25 * 20;
    private static final int FINAL_BUILDUP_TICKS = 3 * 20;
    private static final int DETONATION_TINT = 0x30FFFFE0;
    /** Damage taken during a voluntary charge that knocks it out of you. */
    public static final float CHARGE_BREAK_DAMAGE = 8;
    /** Damage taken so far by each caster during a voluntary charge. */
    private static final Map<UUID, Float> CHARGE_DAMAGE = new HashMap<>();
    /** Ticks of a charge spent rising before the caster hangs in the air. */
    private static final int CHARGE_RISE_TICKS = 16;
    private static final DustParticleOptions WHITE_HOT =
            new DustParticleOptions(new Vector3f(1.0F, 1.0F, 0.9F), 1.4F);

    public static final int HOT = 40, CRITICAL = 80;
    private record Zone(UUID owner, ServerLevel level, Vec3 center, double radius, long began, long until) {}
    private static final List<Zone> ZONES = new java.util.ArrayList<>();
    private static final Map<UUID, Detonation> DETONATIONS = new HashMap<>();
    private static final int HELD_LATELY = 10;
    private static final Map<UUID, Long> LAST_HELD = new HashMap<>(), BIG = new HashMap<>();

    private RadiationService() {
    }

    // ------------------------------------------------------------------
    // Critical Mass
    // ------------------------------------------------------------------

    public static int mass(ServerPlayer player) {
        return player.getData(ModDataAttachments.PLAYER_RADIATION_STRESS);
    }

    /** Takes up to {@code amount} of it out; returns how much really went. */
    public static int vent(ServerPlayer player, int amount) {
        int gone = Math.min(mass(player), Math.max(0, amount));
        setMass(player, mass(player) - gone);
        syncVisuals(player);
        return gone;
    }

    /** Puts some in. At the top they start to go ({@link #full}). */
    public static void addMass(ServerPlayer player, int amount) {
        if (amount > 0 && com.jayptucker.heroesevolved.amplify.Amplification.surged(player)) amount = amount * 3 / 2;
        setMass(player, mass(player) + amount);
        syncVisuals(player);
        if (mass(player) >= MAXIMUM_MASS && !Core.CORE.surging(player) && !Core.falling(player)) full(player);
    }

    private static void setMass(ServerPlayer player, int mass) { Core.set(player, mass); }

    /** A blow landed on them. One more for every half-heart, if somebody did it: hurting yourself doesn't count. */
    public static void hurtStress(ServerPlayer player, float damage, Entity attacker) {
        if (damage <= 0 || !Float.isFinite(damage) || PowerIntroService.isActive(player)) return;
        Detonation charging = DETONATIONS.get(player.getUUID());
        if (charging != null && charging.voluntary) {
            float taken = CHARGE_DAMAGE.merge(player.getUUID(), damage, Float::sum);
            if (taken >= CHARGE_BREAK_DAMAGE) breakCharge(player);
        }
        if (!(attacker instanceof LivingEntity from) || from == player || com.jayptucker.heroesevolved.team.Allies.allied(player, from)) return;
        Core.fought(player);
        if (!Core.pinned(player)) addMass(player, Math.clamp((int) Math.ceil(damage), 1, 40));
    }
    /** It's reached the top. A Breeder Reactor makes something of it; anybody else starts to go. */
    static void full(ServerPlayer player) {
        if (isDetonating(player) || PowerIntroService.radiationChargeRemaining(player) > 0 || EclipseService.arePowersSuppressed(player) || Core.breed(player)) return;
        beginDetonation(player, PlayerProgressionService.getLevel(player), false);
    }
    /** They've let go of it on purpose: it has their whole body. */
    public static boolean voluntary(ServerPlayer player) { Detonation d = DETONATIONS.get(player.getUUID()); return d != null && d.voluntary; }

    public static RadiationStatePayload visualState(ServerPlayer player) {
        if (EclipseService.arePowersSuppressed(player))
            return new RadiationStatePayload(player.getId(), player.getUUID(), 0, 0, 1);
        int remaining = PowerIntroService.radiationChargeRemaining(player), duration = 600;
        Detonation detonation = DETONATIONS.get(player.getUUID());
        if (remaining <= 0 && detonation != null) {
            remaining = (int) Math.max(0, detonation.at - player.serverLevel().getGameTime());
            duration = detonation.duration;
        }
        return new RadiationStatePayload(player.getId(), player.getUUID(), mass(player), remaining, duration, Core.CORE.surging(player));
    }
    public static void syncVisuals(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, visualState(player));
    }
    /** The outline only means one thing now: they are about to go. */
    public static void refreshGlow(ServerPlayer player) { updateGlow(player); syncVisuals(player); }

    public static void awakeningRelease(ServerPlayer player) {
        nuclearBlast(player, true);
        setMass(player, 40);
        refreshGlow(player);
    }

    /** A dose from nobody in particular: the longer it was meant to last, the deeper it is. */
    public static void irradiate(LivingEntity target, int durationTicks) {
        RadiationSickness.dose(target, null, 1, durationTicks);
    }

    /** Doses a target on the caster's behalf, so the sickness and any chain reaction are theirs. */
    public static void irradiate(LivingEntity target, ServerPlayer caster, int stages, int durationTicks) {
        RadiationSickness.dose(target, caster, stages, durationTicks);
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

    /** As above, keeping at most {@code cap} patches for the caster (a trail keeps more). */
    public static void contaminate(ServerPlayer player, Vec3 center, double radius, int ticks, int cap) {
        ServerLevel level = player.serverLevel();
        List<Zone> mine = ZONES.stream().filter(z -> z.owner.equals(player.getUUID())).toList();
        if (mine.size() >= cap) ZONES.remove(mine.getFirst());
        ZONES.add(new Zone(player.getUUID(), level, center, radius, level.getGameTime(), level.getGameTime() + ticks));
    }

    /** Catastrophe: slammed into, every bit of it goes off, all the way to the edge. */
    static void catastrophe(ServerPlayer player, Vec3 at, double worth) {
        if (!inOwnZone(player, at)) return;
        for (Zone zone : List.copyOf(ZONES)) {
            if (!zone.owner.equals(player.getUUID()) || zone.level != player.serverLevel() || zone.center.distanceToSqr(at) > 32 * 32) continue;
            ZONES.remove(zone);
            double r = zone.radius + .5;
            // It goes along the ground to them, so the far ones are a moment later.
            RadiationMoves.after(player, 1 + (int) (zone.center.distanceTo(at) / 3), () -> {
                for (LivingEntity t : Vents.round(player, zone.center, r)) {
                    Vents.hurt(player, t, worth * .9);
                    RadiationSickness.give(t, player, 3);
                    com.jayptucker.heroesevolved.combat.StyleHits.shove(t, new Vec3(0, .55, 0));
                }
                RadiationMoves.show(player, Piece.RAD_BURST, zone.center.add(0, .3, 0), zone.center.add(0, 1.3, 0), r, null);
                RadiationMoves.sound(player, zone.center, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, .9F);
            });
        }
    }

    /** One pulse out of them, as a tap of the key gives. */
    public static void emp(ServerPlayer player) { Pulses.fire(player, false); }

    /** Is {@code at} inside contaminated ground this caster left? */
    public static boolean inOwnZone(ServerPlayer player, Vec3 at) {
        return ZONES.stream().anyMatch(z -> z.owner.equals(player.getUUID()) && z.level == player.serverLevel()
                && z.center.distanceToSqr(at) <= (z.radius + 1) * (z.radius + 1));
    }

    /** One lance out of the main hand, along the aim. */
    public static boolean meltdownBeam(ServerPlayer player, int powerLevel) {
        if (PowerIntroService.radiationChargeRemaining(player) > 0 || mass(player) <= 0) return false;
        Beams.lance(player, 1, 3, ProjectileRanges.RADIATION_BEAM);
        return true;
    }

    // ------------------------------------------------------------------
    // Critical Mass
    // ------------------------------------------------------------------

    public static boolean isDetonating(ServerPlayer player) {
        return DETONATIONS.containsKey(player.getUUID());
    }

    /** The big one's own wait (five minutes, unless a server says otherwise), and only if it went off. */
    static boolean bigReady(ServerPlayer player) { return bigSeconds(player) == 0; }
    static int bigSeconds(ServerPlayer player) {
        long since = player.serverLevel().getGameTime() - BIG.getOrDefault(player.getUUID(), -1000000L), wait = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.radiationDetonationCooldownTicks.get();
        return since < 0 || since >= wait ? 0 : (int) ((wait - since + 19) / 20);
    }

    /**
     * Twenty-five seconds. Let go on purpose, it has their whole body: they rise, and Shift with the key or {@link #CHARGE_BREAK_DAMAGE}
     * damage puts it back. If it only got away from them they can still run, and still use every move they've got: getting under half
     * stops it, and it's half as wide if they don't.
     */
    public static void beginDetonation(ServerPlayer player, int powerLevel, boolean voluntary) {
        if (PowerIntroService.radiationChargeRemaining(player) > 0 || isDetonating(player)) return;
        CHARGE_DAMAGE.remove(player.getUUID());
        int duration = DETONATION_COUNTDOWN_TICKS;
        DETONATIONS.put(player.getUUID(), new Detonation(player.serverLevel().getGameTime() + duration, duration, voluntary));
        player.setGlowingTag(true);
        beginChargeEffects(player);
        player.sendSystemMessage(Component.translatable("radiation.heroesevolved." + (voluntary ? "let_go" : "going_off")).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
        if (voluntary) MasteryService.markPowerUse(player, ModAbilities.RADIATION_ID);
        syncVisuals(player);
    }

    private static void showDetonationEffects(ServerPlayer player) {
        if (!isDetonating(player) || voluntary(player)) ArmPosePayload.show(player, ArmPose.RAD_FLARE, 40);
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
        // It only takes them off their feet if they let it. One that got away from them is a thing to run from, and with.
        boolean loose = isDetonating(player) && !voluntary(player);
        boolean rising = !held && elapsed < CHARGE_RISE_TICKS;
        if (!loose) {
        player.setDeltaMovement(player.getDeltaMovement().multiply(0.2D, 0.0D, 0.2D)
                .add(0.0D, rising ? 0.16D : 0.0D, 0.0D));
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        player.resetFallDistance();
        }
        ServerLevel level = player.serverLevel();
        float intensity = Math.clamp(elapsed / (float) duration, 0, 1);
        boolean finalBuildup = remaining <= FINAL_BUILDUP_TICKS;
        MeltdownField.tick(player, loose ? intensity * .5F : intensity, held);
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

    /** About to blow: on the way to it, or in the five seconds after Red Line. */
    public static boolean critical(ServerPlayer player) {
        return DETONATIONS.containsKey(player.getUUID()) || Core.falling(player);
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
        DETONATIONS.computeIfPresent(id, (key, d) -> new Detonation(d.at + 1, d.duration, d.voluntary));
    }

    /**
     * The blast is defused from outside: the warning and any charge, voluntary or not, end, and Core settles at
     * {@code core}.
     */
    public static void defuse(ServerPlayer player, int core) {
        boolean was = critical(player);
        Core.relieve(player);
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
    public static void nuclearBlast(LivingEntity owner, boolean awakening) { nuclearBlast(owner, awakening, awakening ? NuclearFallout.AWAKENING_RADIUS : NuclearFallout.RADIUS); }
    private static void nuclearBlast(LivingEntity owner, boolean awakening, int radius) {
        if (!(owner.level() instanceof ServerLevel level)) return;
        Vec3 center = owner.position();
        if (owner instanceof ServerPlayer player) RadiationDecay.clear(player);
        MeltdownField.end(owner);
        NuclearFallout.begin(owner, awakening, radius);

        // The blast is drawn as a shape (the white flash, the shock ring, the fireball): no vanilla explosion cloud on top.
        com.jayptucker.heroesevolved.network.SetPiecePayload.send(level, com.jayptucker.heroesevolved.styles.Piece.RAD_SLAM,
                center, center.add(0, 1, 0), radius < NuclearFallout.RADIUS ? 5 : 9, null);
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
        Detonation gone = DETONATIONS.get(player.getUUID());
        boolean big = gone == null || gone.voluntary;
        if (big) BIG.put(player.getUUID(), player.serverLevel().getGameTime());
        DETONATIONS.remove(player.getUUID());
        nuclearBlast(player, false, big ? NuclearFallout.RADIUS : NuclearFallout.RADIUS / 2);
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

    private static void updateGlow(ServerPlayer player) {
        boolean glowing = !EclipseService.arePowersSuppressed(player) && (isDetonating(player) || PowerIntroService.radiationChargeRemaining(player) > 0);
        if (player.hasGlowingTag() != glowing) player.setGlowingTag(glowing);
    }

    public static void tickPlayer(ServerPlayer player, long gameTime) {
        if (PowerIntroService.radiationChargeRemaining(player) > 0) {
            player.setGlowingTag(true);
            if (gameTime % 20 == 0) syncVisuals(player);
            return;
        }
        if (gameTime % 10 == 0) { updateGlow(player); syncVisuals(player); }
        // A crackle round a hot reactor, faster the hotter it runs.
        int mass = mass(player);
        if (mass >= HOT && player.getRandom().nextInt(100) < mass / 4)
            player.serverLevel().playSound(null, player.getX(), player.getY() + 1, player.getZ(), SoundEvents.NOTE_BLOCK_HAT.value(),
                    SoundSource.PLAYERS, 0.25F, 1.7F + player.getRandom().nextFloat() * 0.3F);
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
        RadiationMoves.tick(server);
        RadiationSkills.tick(server);
        for (Zone zone : List.copyOf(ZONES)) {
            long now = zone.level.getGameTime();
            if (now >= zone.until) { ZONES.remove(zone); continue; }
            if (now % 20 == zone.began % 20) SetPiecePayload.send(zone.level, Piece.RAD_HOT, zone.center, zone.center.add(0, 1, 0), (float) zone.radius, null);
            if (now % 20 != zone.began % 20) continue;
            ServerPlayer owner = server.getPlayerList().getPlayer(zone.owner);
            for (LivingEntity target : zone.level.getEntitiesOfClass(LivingEntity.class, new AABB(zone.center, zone.center).inflate(zone.radius, 2, zone.radius),
                    entity -> (owner == null ? !RadiationSickness.immune(entity) : hostile(owner, entity))
                            && Targeting.reachSqr(entity, zone.center) <= zone.radius * zone.radius + 4)) {
                RadiationSickness.give(target, owner, RadiationSkills.zoneDepth(owner));
            }
            zone.level.playSound(null, zone.center.x, zone.center.y, zone.center.z, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.3F, 1.9F);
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
            // Under half, and it's over. That's only if it got away from them: on purpose, nobody's counting.
            // Whoever's holding it in for them finishes the job first, and may lose hold of them for a moment.
            long since = gameTime - LAST_HELD.getOrDefault(player.getUUID(), -1000L);
            boolean held = since == 0;
            if (!detonation.voluntary && since > HELD_LATELY && mass(player) < Core.HALF) {
                DETONATIONS.remove(entry.getKey());
                refreshGlow(player);
                RadiationDecay.clear(player);
                clearDetonationEffects(player);
                player.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1, 1.4F);
                player.sendSystemMessage(Component.translatable("radiation.heroesevolved.got_it").withStyle(ChatFormatting.GREEN));
                continue;
            }
            long remaining = detonation.at - gameTime;
            if (remaining <= 0 || EclipseService.arePowersSuppressed(player)) {
                if (!EclipseService.arePowersSuppressed(player) && remaining <= 0) {
                    detonate(player);
                } else {
                    DETONATIONS.remove(entry.getKey());
                    refreshGlow(player);
                    RadiationDecay.clear(player);
                    clearDetonationEffects(player);
                }
                continue;
            }

            tickCharge(player, detonation.duration - (int) remaining, detonation.duration, held);
        }
    }

    public static void stopAll(ServerPlayer player) {
        RadiationMoves.forget(player);
        RadiationLeap.forget(player);
        RadiationSkills.forget(player);
        ZONES.removeIf(zone -> zone.owner.equals(player.getUUID()));
        RadiationDecay.clear(player);
        player.setData(ModDataAttachments.PLAYER_RADIATION_STRESS, 0);
        if (DETONATIONS.remove(player.getUUID()) != null) clearDetonationEffects(player);
        CHARGE_DAMAGE.remove(player.getUUID());
        LAST_HELD.remove(player.getUUID());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new RadiationStatePayload(player.getId(), player.getUUID(), 0, 0, 1));
        if (player.hasGlowingTag()) {
            player.setGlowingTag(false);
        }
    }

    public static void clear() {
        RadiationDecay.clearAll();
        DETONATIONS.clear(); BIG.clear();
        ZONES.clear(); CHARGE_DAMAGE.clear();
        LAST_HELD.clear();
        RadiationSickness.clear();
        RadiationLeap.clear();
        RadiationMoves.clear();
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
