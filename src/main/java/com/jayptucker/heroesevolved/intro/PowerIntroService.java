package com.jayptucker.heroesevolved.intro;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.cryo.ColdDomeService;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.phasing.EarthGeometry;
import com.jayptucker.heroesevolved.telepathy.TelepathyService;
import com.jayptucker.heroesevolved.entity.QuakeDebrisEntity;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.PowerIntroPayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.radiation.RadiationService;
import com.jayptucker.heroesevolved.radiation.NuclearFallout;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Short, server-authoritative first-acquisition sequences, each filmed the way an Ultimate is
 * ({@link AwakeningCamera}). Time retains its city cinematic.
 */
public final class PowerIntroService {
    public static final int RADIATION_RECOVERY_TICKS = 140;
    /** Telekinesis lifts everything this close (mobs, loose items, primed TNT) and throws the threats among them. */
    public static final double KINETIC_REACH = 20;
    /** Sonic Resonance's burst throws everything this close back and leaves every hostile mob in it reeling. */
    public static final double SONIC_REACH = 14;
    /** Electrokinesis alone: the follow-up strikes land this many ticks apart after the release, then the discharge. */
    public static final int ELECTRO_STEP = 8, ELECTRO_FOLLOWUPS = 3;
    /** Ticks before Radiation's blast that the far shot of it begins. */
    static final int BLAST_LEAD = 60;

    private record Spec(int chargeTicks, int releaseTicks, int color, ArmPose pose, Kind charge, Kind release) {}
    private static final Map<String, Spec> SPECS = Map.ofEntries(
            Map.entry("quake", new Spec(com.jayptucker.heroesevolved.quake.QuakeMotion.AWAKENED, 40, 0xB1E9FA, ArmPose.QUAKE_AWAKEN, Kind.QUAKE_AWAKEN_CHARGE, Kind.QUAKE_AWAKEN_RELEASE)),
            // Flight and Superspeed charge fast: someone is going down, and their release is a rescue.
            Map.entry("flight", new Spec(com.jayptucker.heroesevolved.flight.FlightMotion.AWAKENED, 30, 0xF6F4EC, ArmPose.FLIGHT_AWAKEN, Kind.FLIGHT_AWAKEN_CHARGE, Kind.FLIGHT_AWAKEN_RELEASE)),
            Map.entry("electrokinesis", new Spec(com.jayptucker.heroesevolved.electro.ElectroMotion.AWAKENED, 40, 0x60B5FF, ArmPose.ELECTRO_AWAKEN, Kind.ELECTRIC_AWAKEN_CHARGE, Kind.ELECTRIC_AWAKEN_RELEASE)),
            Map.entry("telekinesis", new Spec(com.jayptucker.heroesevolved.telekinesis.KineticMotion.AWAKENED, 50, 0xBC86F5, ArmPose.KINETIC_AWAKEN, Kind.PSYCHIC_AWAKEN_CHARGE, Kind.PSYCHIC_AWAKEN_RELEASE)),
            // Telepathy shares the psychic visuals, tinted toward a softer violet.
            Map.entry("telepathy", new Spec(com.jayptucker.heroesevolved.telepathy.TeleMotion.AWAKENED, 50, 0xA070FF, ArmPose.TELE_AWAKEN, Kind.PSYCHIC_AWAKEN_CHARGE, Kind.PSYCHIC_AWAKEN_RELEASE)),
            Map.entry("cryokinesis", new Spec(com.jayptucker.heroesevolved.cryo.CryoMotion.AWAKENED, 50, 0xBFEFFF, ArmPose.CRYO_AWAKEN, Kind.CRYO_AWAKEN_CHARGE, Kind.CRYO_AWAKEN_RELEASE)),
            Map.entry("radiation", new Spec(com.jayptucker.heroesevolved.radiation.RadMotion.AWAKENED, RADIATION_RECOVERY_TICKS, 0xFF781C, ArmPose.RAD_AWAKEN, null, null)),
            Map.entry("sonic_resonance", new Spec(com.jayptucker.heroesevolved.sonic.SonicMotion.AWAKENED, 35, 0xE5CB78, ArmPose.SONIC_AWAKEN, Kind.SONIC_SENSE, Kind.SONIC_BURST)),
            Map.entry("superspeed", new Spec(com.jayptucker.heroesevolved.speed.SpeedMotion.AWAKENED, 20, 0xFFBE45, ArmPose.SPEED_AWAKEN, Kind.SPEED_BURST, Kind.SPEED_VORTEX)),
            Map.entry("regeneration", new Spec(com.jayptucker.heroesevolved.regeneration.RegenMotion.AWAKENED, 40, 0xFFD89B, ArmPose.REGEN_AWAKEN, Kind.REGEN_AWAKEN_CHARGE, Kind.REGEN_AWAKEN_RELEASE)),
            Map.entry("pyrokinesis", new Spec(com.jayptucker.heroesevolved.pyro.PyroMotion.AWAKENED, 40, 0xFF8A2A, ArmPose.FIRE_AWAKEN, Kind.PYRO_AWAKEN_CHARGE, Kind.PYRO_AWAKEN_RELEASE)),
            Map.entry("invisibility", new Spec(com.jayptucker.heroesevolved.invisibility.ForceMotion.AWAKENED, 40, 0x9CC8FF, ArmPose.FORCE_AWAKEN, Kind.OPTIC_FADE, Kind.OPTIC_BURST)),
            Map.entry("phasing", new Spec(com.jayptucker.heroesevolved.phasing.GeoMotion.AWAKENED, 40, 0x5FA36A, ArmPose.EARTH_AWAKEN, Kind.DENSITY_SLAM, Kind.DENSITY_RIPPLE)),
            Map.entry("empathic_mimicry", new Spec(com.jayptucker.heroesevolved.mimicry.MimicMotion.AWAKENED, 40, 0xE8C27A, ArmPose.MIMIC_AWAKEN, Kind.PROPHECY_THREAD, Kind.PSYCHIC_AWAKEN_RELEASE)),
            Map.entry("matter_assembly", new Spec(com.jayptucker.heroesevolved.assembly.AssemblyMotion.AWAKENED, 40, 0xE7B771, ArmPose.MATTER_AWAKEN, Kind.MATTER_WEAVE, Kind.MATTER_SHIELD)),
            Map.entry("vibe", new Spec(com.jayptucker.heroesevolved.vibe.VibeMotion.AWAKENED, 25, 0x46BDFF, ArmPose.VIBE_AWAKEN, null, null)),
            Map.entry("shapeshifting", new Spec(com.jayptucker.heroesevolved.shapeshift.ShapeMotion.AWAKENED, 25, 0x8FCFC6, ArmPose.SHIFT_AWAKEN, null, null)),
            Map.entry("hydrokinesis", new Spec(com.jayptucker.heroesevolved.hydro.HydroMotion.AWAKENED, 30, 0x3CC2D6, ArmPose.WATER_AWAKEN, null, null)),
            Map.entry("power_amplification", new Spec(com.jayptucker.heroesevolved.amplify.AmpMotion.AWAKENED, 25, 0xE0263A, ArmPose.AMP_AWAKEN, null, null)),
            Map.entry("power_absorption", new Spec(com.jayptucker.heroesevolved.absorption.AbsorbMotion.AWAKENED, 30, 0x9E1B32, ArmPose.ABSORB_AWAKEN, null, null)),
            Map.entry("aurora", new Spec(com.jayptucker.heroesevolved.aurora.AuroraMotion.AWAKENED, 30, 0x4CFFA0, ArmPose.AURORA_AWAKEN, null, null)),
            Map.entry("sunborn", new Spec(com.jayptucker.heroesevolved.sunborn.SunbornMotion.AWAKENED, 30, 0xFFD36B, ArmPose.SUN_AWAKEN, null, null)),
            Map.entry("worldwalking", new Spec(com.jayptucker.heroesevolved.worldwalking.WorldwalkingMotion.AWAKENED,
                    com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.WAKE_ON + com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.WAKE_SETTLES, 0xC9B4FF, ArmPose.WW_AWAKEN, null, null)),
            Map.entry("redshift", new Spec(com.jayptucker.heroesevolved.redshift.RedshiftMotion.AWAKENED, 50, 0xFF33A8, ArmPose.RS_AWAKEN, null, null)),
            Map.entry("heavyweight", new Spec(com.jayptucker.heroesevolved.heavyweight.HeavyweightMotion.AWAKENED, com.jayptucker.heroesevolved.heavyweight.HeavyweightWakes.RELEASES, 0xECE6D8, ArmPose.HEAVY_AWAKEN, null, null)),
            Map.entry("shade", new Spec(com.jayptucker.heroesevolved.shade.ShadeMotion.AWAKENED, com.jayptucker.heroesevolved.shade.ShadeWakes.RELEASES, 0x4C63C4, ArmPose.SHADE_AWAKEN, null, null)),
            Map.entry("overgrowth", new Spec(com.jayptucker.heroesevolved.overgrowth.OvergrowthMotion.AWAKENED, com.jayptucker.heroesevolved.overgrowth.OvergrowthWakes.RELEASES, 0x86B04C, ArmPose.OG_AWAKEN, null, null)),
            Map.entry("entropy", new Spec(com.jayptucker.heroesevolved.entropy.EntropyMotion.AWAKENED, com.jayptucker.heroesevolved.entropy.EntropyWakes.RELEASES, 0x93B49A, ArmPose.ENT_AWAKEN, null, null)),
            Map.entry("duplication", new Spec(com.jayptucker.heroesevolved.duplication.DuplicationMotion.AWAKENED, com.jayptucker.heroesevolved.duplication.DuplicationWakes.RELEASES, 0xF2E3BE, ArmPose.DUP_AWAKEN, null, null)),
            Map.entry("mirage", new Spec(com.jayptucker.heroesevolved.mirage.MirageMotion.AWAKENED, com.jayptucker.heroesevolved.mirage.MirageWakes.RELEASES, 0xF0956E, ArmPose.MIRAGE_AWAKEN, null, null)));
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final Map<UUID, Integer> SOFT_LANDINGS = new HashMap<>();
    /** Allies an awakening is saving, shielded until this game tick. */
    private static final Map<UUID, Long> SHIELDED = new HashMap<>();
    /** How long a ward stays shielded once their rescue is over. */
    private static final int WARD_TAIL_TICKS = 40;

    /** A release that moves people (a speedster's run, a flyer's airlift); the intro waits for it. */
    interface Rescue {
        /** One tick of it; true once it is over. */
        boolean tick();
        /** Ends it now, setting down anyone being carried. */
        void stop();
        /** Whether it takes the ward out of the danger itself (so a blast or a fall is left to go off behind them). */
        default boolean carries() { return true; }
    }

    private static final class Session {
        final ServerPlayer player;
        final ResourceLocation power;
        Spec spec;
        /**
         * The power whose charge and release play: the one that woke, or the one Empathic Mimicry copied
         * ({@link #copy}), whose captions ({@link #voice}) play too.
         */
        String acts;
        ResourceLocation voice;
        boolean copied;
        /** Who the awakening is saving: the owner, or an ally who was going down. */
        final LivingEntity ward;
        /** What the ward was about to die of, or null for an awakening that wasn't danger (a grant, the Formula). */
        final Danger.Peril peril;
        ResourceKey<Level> dimension;
        final List<Entity> lifted = new ArrayList<>();
        /** Electrokinesis's follow-up strikes, in order (the nearest threats, or none for points round the owner). */
        final List<LivingEntity> marked = new ArrayList<>();
        Vec3 releaseOrigin;
        Vec3 recoveryFloor;
        Pose beforeRecovery;
        boolean recovering;
        Crater blast;
        Rescue rescue;
        boolean rescued;
        /** The camera's frame: where the owner stood and the flat way they faced as the charge began ({@link AwakeningCamera}). */
        Vec3 frame, facing;
        /** One that stages its own ({@link AwakeningScenes}); told who this is as its charge begins. */
        AwakeningScene.Who who;
        int age;
        Session(ServerPlayer player, ResourceLocation power, Spec spec, LivingEntity ward, Danger.Peril peril) {
            this.player = player; this.power = power; this.spec = spec; this.ward = ward; this.peril = peril;
            this.acts = power.getPath();
            this.voice = power;
            dimension = player.level().dimension();
        }
        boolean ally() { return ward != player; }
        AwakeningScene scene() { return AwakeningScenes.of(acts); }
        boolean wardHere() { return ward.isAlive() && !ward.isRemoved() && ward.level() == player.level(); }
    }

    private PowerIntroService() {}

    public static void acquired(ServerPlayer player, ResourceLocation power) {
        Session current = SESSIONS.get(player.getUUID());
        if (current != null && !current.power.equals(power)) cancel(player);
        if (power.equals(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_manipulation"))) {
            // A danger awakening stops time first; the vision starts when time does (TimeAwakening).
            if (!TimeAwakening.claims(player)) TimeIntroService.acquired(player, power);
            return;
        }
        if (!power.getNamespace().equals(HeroesEvolved.MOD_ID) || !SPECS.containsKey(power.getPath())
                || player.getData(ModDataAttachments.POWER_INTRO_HISTORY).seen().contains(power)) return;
        LivingEntity ward = AwakeningService.pendingWard(player);
        Danger.Peril peril = AwakeningService.pendingPeril(player);
        SESSIONS.computeIfAbsent(player.getUUID(), ignored -> new Session(player, power, SPECS.get(power.getPath()), ward, peril));
    }

    private static boolean matches(Session session) {
        return PlayerAbilityService.getData(session.player).ability(session.power)
                .filter(progress -> progress.isUnlocked()).isPresent();
    }

    public static boolean isActive(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session != null && matches(session) && !TimeIntroService.isVisiting(player)
                && !TimeIntroService.isCity(player.level()) && !EclipseService.arePowersSuppressed(player);
    }

    public static int radiationChargeRemaining(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session != null && session.acts.equals("radiation") && isActive(player)
                ? Math.max(0, session.spec.chargeTicks - session.age) : 0;
    }

    /** What the owner's awakening is playing as now (Empathic Mimicry's copy, once it has copied), or null; for tests. */
    public static String acting(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session == null ? null : session.acts;
    }

    /** Consumed once, and expires even if the owner (or the ally they saved) never takes a fall. */
    public static boolean cushionFall(LivingEntity entity) {
        return SOFT_LANDINGS.remove(entity.getUUID()) != null;
    }

    /**
     * Whether an awakening protects this creature right now: an owner whose intro is under way, or the ally
     * it is saving (through the whole rescue and a moment after).
     */
    public static boolean shields(LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            Session session = SESSIONS.get(player.getUUID());
            if (session != null && session.age > 0 && isActive(player)) return true;
        }
        Long until = SHIELDED.get(entity.getUUID());
        return until != null && entity.level().getGameTime() < until;
    }

    /** Keeps a ward shielded for at least {@code ticks} more (Phasing's release lets blows pass through). */
    static void shieldWard(LivingEntity ward, int ticks) {
        long until = ward.level().getGameTime() + ticks;
        SHIELDED.merge(ward.getUUID(), until, Math::max);
    }

    public static void tick(MinecraftServer server) {
        SOFT_LANDINGS.replaceAll((id, ticks) -> ticks - 1);
        SOFT_LANDINGS.values().removeIf(ticks -> ticks <= 0);
        long now = server.overworld().getGameTime();
        SHIELDED.values().removeIf(until -> until <= now);
        TimeAwakening.tick(server);
        Surge.tick(server);
        for (Session session : List.copyOf(SESSIONS.values())) {
            if (session.player.getServer() != server) continue;
            tick(session);
        }
    }

    /**
     * Whether this power can wake where its owner is now: Flight only under open sky, Hydrokinesis only with water
     * near ({@link Danger#nearWater}). Returns the action-bar line to show while it waits, or null when it can.
     */
    private static String waiting(Session session) {
        return switch (session.acts) {
            case "flight" -> Danger.openSky(session.player) ? null : "awakening.heroesevolved.needs_sky";
            case "hydrokinesis" -> Danger.nearWater(session.player) ? null : "awakening.heroesevolved.needs_water";
            default -> null;
        };
    }

    private static void tick(Session session) {
        ServerPlayer player = session.player;
        if (!player.isAlive() || player.isRemoved() || player.hasDisconnected() || !matches(session)
                || session.age > 0 && !player.level().dimension().equals(session.dimension)) { cancel(player); return; }
        if (TimeIntroService.isVisiting(player) || TimeIntroService.isCity(player.level())
                || EclipseService.arePowersSuppressed(player)) {
            if (session.age > 0) cancel(player);
            return;
        }
        // Flight can only awaken out under the sky, Hydrokinesis only near water: a grant waits until its owner is.
        if (session.age == 0 && !session.copied) {
            String wait = waiting(session);
            if (wait != null) {
                if (player.tickCount % 60 == 0) player.displayClientMessage(Component.translatable(wait)
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC), true);
                return;
            }
        }
        int age = ++session.age;
        if (session.ally() && session.wardHere()) shieldWard(session.ward, WARD_TAIL_TICKS);
        if (age == 1 && !session.copied) begin(session);
        Spec spec = session.spec;
        String acts = session.acts;
        if (age < spec.chargeTicks) {
            if (age == 1 && acts.equals("hydrokinesis")) {
                // The water gathers first: a whirlpool opens at the bender's feet.
                com.jayptucker.heroesevolved.network.SetPiecePayload.send(player.serverLevel(),
                        com.jayptucker.heroesevolved.styles.Piece.HYDRO_WHIRLPOOL, player.position(), player.position(), 2.5F, null);
            }
            if (age == 1 && acts.equals("vibe")) {
                LivingEntity ward = session.ally() && session.wardHere() ? session.ward : player;
                com.jayptucker.heroesevolved.network.SetPiecePayload.send(player.serverLevel(),
                        com.jayptucker.heroesevolved.styles.Piece.VIBE_AWAKEN, player.position(), ward.position(), 1, player);
            }
            if (spec.charge != null && age % 4 == 0) {
                AbilityEffects.send(player.serverLevel(), spec.charge, player.position(), player.getEyePosition(),
                        age / (double) spec.chargeTicks);
            }
            if (age % 10 == 0) ArmPosePayload.show(player, spec.pose, 14);
            seize(session, age);
            if (acts.equals("quake") && age % 12 == 0)
                CameraShakePayload.sendAround(player.serverLevel(), player.position(), 18, age / 150.0F, 12);
            if (acts.equals("regeneration") && age % 6 == 0) player.heal(0.75F);
            if (acts.equals("telepathy")) chargeTelepathy(session, age);
            if (acts.equals("cryokinesis")) chargeCryokinesis(session, age);
            if (acts.equals("radiation")) chargeRadiation(session, age);
            if (acts.equals("empathic_mimicry") && age % 10 == 0) chargeMimicry(session);
            if (session.scene() != null) session.scene().charge(session.who, age);
            if (spec.charge != null && session.ally() && session.wardHere()) WardRelease.charge(acts, player, session.ward,
                    age, spec.charge);
        }
        if (age == spec.chargeTicks) {
            // An empath's power has no shape of its own yet: it takes the one nearest (or last felt) and wakes as that.
            if (acts.equals("empathic_mimicry") && !session.copied && copy(session)) return;
            release(session);
        }
        if (age >= spec.chargeTicks) aftermath(session, age - spec.chargeTicks);
        if (session.rescue != null && !session.rescued) session.rescued = session.rescue.tick();
        if (age >= spec.chargeTicks + spec.releaseTicks && (session.blast == null
                || session.blast.finished()) && (session.rescue == null || session.rescued)) finish(session);
    }

    /**
     * Nobody decides to awaken. While the power charges it has the owner, not the other way round: they are
     * rooted where they stand (Radiation's long burn lets them stagger away from friends), the heartbeat
     * quickens and the ground under them shakes harder as it comes. In a danger awakening the edges of sight
     * pulse red, and the danger itself is held off ({@link Danger#hold}) so the release still lands on it.
     */
    private static void seize(Session session, int age) {
        ServerPlayer player = session.player;
        String path = session.acts;
        boolean radiation = path.equals("radiation");
        double grip = radiation ? 0.45 : 0;
        Vec3 motion = player.getDeltaMovement();
        velocity(player, new Vec3(motion.x * grip, motion.y, motion.z * grip));
        if (session.peril != null) Danger.hold(player, session.wardHere() ? session.ward : player, session.peril, age);
        // The heart doesn't quicken: it has stopped, and everything round them with it.
        if (path.equals("worldwalking")) { com.jayptucker.heroesevolved.worldwalking.Waking.charge(player, age); return; }
        if (radiation) return; // Its thirty seconds have beats of their own.
        float build = age / (float) session.spec.chargeTicks;
        int beat = Math.max(4, Math.round(12 - 8 * build));
        if (age % beat == 0)
            player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.7F + 0.3F * build, 0.8F + 0.6F * build);
        if (age % 10 == 0 && !path.equals("quake"))
            CameraShakePayload.sendAround(player.serverLevel(), player.position(), 6, 0.15F + 0.45F * build, 12);
        if (session.peril != null && age % 20 == 0)
            ScreenTintPayload.send(player, 0x50B00000, 16, ScreenTintPayload.Style.VIGNETTE);
    }

    private static void begin(Session session) {
        ServerPlayer player = session.player;
        session.dimension = player.level().dimension();
        player.setData(ModDataAttachments.POWER_INTRO_HISTORY,
                player.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(session.power));
        // Persist before the first effect: reconnects cannot repeatedly trigger a terrain blast or free healing.
        if (!player.isFakePlayer()) ((com.jayptucker.heroesevolved.mixin.PlayerListSaveAccess)
                player.getServer().getPlayerList()).heroesEvolved$savePlayer(player);
        caption(session, 0);
        // (Worldwalking's comes with the cut: until then there is no sound at all.)
        if (!session.acts.equals("worldwalking")) player.playNotifySound(ModSounds.NEW_BEGINNING.get(), SoundSource.MUSIC, 0.35F, 1);
        beginActs(session);
    }

    /** The charge's look and sound, for the power that wakes (or the one an empath copied, when it starts again as it). */
    private static void beginActs(Session session) {
        ServerPlayer player = session.player;
        String acts = session.acts;
        if (!acts.equals("radiation") && !acts.equals("worldwalking"))
            ScreenTintPayload.send(player, 0x24000000 | session.spec.color, session.spec.chargeTicks,
                    ScreenTintPayload.Style.PULSE);
        ArmPosePayload.show(player, session.spec.pose, 15);
        // The view leaves their eyes, as an Ultimate's does. A speedster's swings round to the run's own path; the
        // radioactive one's is short, because they stagger through their thirty seconds in their own eyes.
        if (acts.equals("worldwalking")) com.jayptucker.heroesevolved.worldwalking.Waking.settle(player);
        session.frame = player.position();
        if (acts.equals("superspeed")) session.facing = SpeedRelay.charge(player, session.spec.chargeTicks - 1);
        else if (acts.equals("radiation")) {
            session.facing = AwakeningCamera.facing(player);
            AwakeningCamera.charge(session.frame, session.facing, 40).until(50).send(player, 50);
        } else if (session.scene() != null) {
            session.facing = AwakeningCamera.facing(player);
            session.who = new AwakeningScene.Who(player, session.ward, session.peril, session.frame, session.facing);
            // They look at whatever is coming, and so does everything that is set by the way they face.
            Vec3 from = session.peril == null ? null : Assailant.of(session.who, 16).from();
            Vec3 way = from == null ? Vec3.ZERO : from.subtract(player.getEyePosition()).multiply(1, 0, 1);
            if (way.lengthSqr() > .04) {
                session.facing = way.normalize();
                com.jayptucker.heroesevolved.combat.PowerCombos.face(player, from);
                session.who = new AwakeningScene.Who(player, session.ward, session.peril, session.frame, session.facing);
            }
            session.scene().begin(session.who);
            java.util.function.Function<AwakeningScene.Who, Ultimates.Cam> shot = who -> {
                Ultimates.Cam own = session.scene().charging(who, session.spec.chargeTicks);
                return own != null ? own : AwakeningCamera.charge(session.frame, session.facing, session.spec.chargeTicks, who.side());
            };
            session.who = AwakeningCamera.seen(session.who, shot);
            shot.apply(session.who).send(player, session.spec.chargeTicks + AwakeningCamera.CHARGE_HOLD);
        } else session.facing = AwakeningCamera.charge(player, session.spec.chargeTicks);
        if (acts.equals("worldwalking")) { com.jayptucker.heroesevolved.worldwalking.Waking.begin(player); return; }
        if (acts.equals("sunborn")) com.jayptucker.heroesevolved.sunborn.SunbornService.waking(player, true);
        if (acts.equals("aurora")) com.jayptucker.heroesevolved.aurora.AuroraService.waking(player, true);
        SoundEvent sound = switch (acts) {
            case "quake" -> SoundEvents.WARDEN_SONIC_CHARGE;
            case "electrokinesis" -> SoundEvents.BEACON_POWER_SELECT;
            case "telekinesis" -> SoundEvents.BEACON_ACTIVATE;
            case "regeneration" -> SoundEvents.TOTEM_USE;
            case "telepathy" -> SoundEvents.ILLUSIONER_CAST_SPELL;
            case "cryokinesis" -> SoundEvents.PLAYER_HURT_FREEZE;
            case "radiation" -> SoundEvents.BEACON_ACTIVATE;
            case "pyrokinesis" -> SoundEvents.FIRECHARGE_USE;
            case "invisibility" -> SoundEvents.ILLUSIONER_PREPARE_MIRROR;
            case "phasing" -> SoundEvents.RESPAWN_ANCHOR_CHARGE;
            case "empathic_mimicry" -> SoundEvents.ENCHANTMENT_TABLE_USE;
            case "vibe" -> SoundEvents.AMETHYST_BLOCK_RESONATE;
            case "hydrokinesis" -> SoundEvents.CONDUIT_ACTIVATE;
            case "power_amplification" -> SoundEvents.BEACON_ACTIVATE;
            case "power_absorption" -> SoundEvents.WARDEN_HEARTBEAT;
            case "shapeshifting" -> SoundEvents.ILLUSIONER_MIRROR_MOVE;
            case "matter_assembly" -> SoundEvents.DEEPSLATE_PLACE;
            case "aurora" -> SoundEvents.CONDUIT_ACTIVATE;
            case "sunborn" -> SoundEvents.BEACON_ACTIVATE;
            case "redshift" -> SoundEvents.BREEZE_INHALE;
            case "heavyweight" -> SoundEvents.ANVIL_PLACE;
            case "shade" -> SoundEvents.WARDEN_EMERGE;
            case "overgrowth" -> SoundEvents.ROOTED_DIRT_BREAK;
            case "entropy" -> SoundEvents.COPPER_BULB_TURN_OFF;
            case "duplication" -> SoundEvents.BOOK_PAGE_TURN;
            case "mirage" -> SoundEvents.BREEZE_IDLE_GROUND;
            default -> SoundEvents.WIND_CHARGE_BURST.value();
        };
        sound(player, sound, 0.9F, 0.7F);
        if (acts.equals("radiation")) {
            RadiationService.beginChargeEffects(player);
            RadiationService.syncVisuals(player);
            com.jayptucker.heroesevolved.telepathy.FutureVisions.radiationAwakening(player);
        }
    }

    // ------------------------------------------------------------------
    // Empathic Mimicry: the power takes the shape of the one nearest.
    // ------------------------------------------------------------------

    /**
     * December 2026: an empath's awakening copies the power of whoever is nearest with one (or the last one they were
     * near) and wakes as that power's own awakening, for them or for the ally it was for. Copied in full (the user's
     * choice): Radiation's thirty seconds and its crater, Space-Time's stop and its vision. A power that couldn't act
     * here is passed over for the next (Flight under a roof, Hydrokinesis far from water, a solo power for an ally).
     * False when there is nothing to copy: the empath's own release plays.
     */
    private static boolean copy(Session session) {
        ServerPlayer player = session.player;
        boolean ally = session.ally() && session.wardHere();
        LivingEntity ward = ally ? session.ward : player;
        MimicryService.Imprint imprint = MimicryService.awakeningCopy(player, path -> copyable(path, player, ward, ally));
        if (imprint == null) return false;
        String path = imprint.power().getPath();
        player.sendSystemMessage(Component.translatable("intro.heroesevolved.empathic_mimicry.copied",
                MimicryService.name(imprint.power()), imprint.name().isEmpty()
                        ? Component.translatable("mimicry.heroesevolved.someone") : Component.literal(imprint.name()))
                .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        AbilityEffects.send(player.serverLevel(), Kind.PROPHECY_THREAD, player.getEyePosition(), player.getEyePosition().add(0, 2, 0), 1.5);
        sound(player, SoundEvents.EVOKER_CAST_SPELL, 1.4F, 1.1F);
        if (path.equals("time_manipulation")) {
            // Time stops round the one in danger, and the Odessa vision follows when it starts again.
            SESSIONS.remove(player.getUUID());
            ArmPosePayload.clear(player);
            TimeAwakening.begin(player, ward, session.peril == null ? Danger.Peril.FIGHT : session.peril);
            return true;
        }
        session.acts = path;
        session.spec = SPECS.get(path);
        session.voice = imprint.power();
        session.copied = true;
        session.age = 0;
        caption(session, 0);
        beginActs(session);
        return true;
    }

    /** Whether an empath's awakening may take this power's shape here. */
    private static boolean copyable(String path, ServerPlayer owner, LivingEntity ward, boolean ally) {
        if (path.equals("empathic_mimicry")) return false;
        if (!path.equals("time_manipulation") && !SPECS.containsKey(path)) return false;
        if (ally && Danger.soloOnly(path)) return false;
        return switch (path) {
            case "flight" -> Danger.openSky(owner) && Danger.openSky(ward);
            case "hydrokinesis" -> Danger.nearWater(owner);
            default -> true;
        };
    }

    // ------------------------------------------------------------------
    // The release
    // ------------------------------------------------------------------

    private static void release(Session session) {
        ServerPlayer player = session.player;
        String acts = session.acts;
        session.releaseOrigin = player.position();
        boolean ward = session.ally() && session.wardHere();
        caption(session, ward ? 2 : 1);
        // Aimed at the one it is for: the body turns to the ally before the power goes to them.
        if (ward && !acts.equals("flight") && !acts.equals("superspeed")) PowerCombos.face(player, session.ward.position());
        camera(session, ward);
        if (session.spec.release != null && !acts.equals("radiation"))
            AbilityEffects.send(player.serverLevel(), session.spec.release, player.position(), player.getEyePosition(),
                    acts.equals("quake") ? Crater.QUAKE_RADIUS
                            : acts.equals("cryokinesis") ? ColdDomeService.AWAKENING_RADIUS
                            : acts.equals("sonic_resonance") ? SONIC_REACH : 8);
        if (!acts.equals("radiation"))
            ScreenTintPayload.send(player, 0x55000000 | session.spec.color, 18, ScreenTintPayload.Style.FLASH);
        // Awakenings come at the brink of losing a fight; each release gets its owner back up
        // and then ends the fight its own way.
        AwakeningService.secondWind(player, !acts.equals("radiation") && !acts.equals("worldwalking"));
        if (ward) {
            AwakeningService.secondWind(session.ward);
            SOFT_LANDINGS.put(session.ward.getUUID(), 20 * 30);
        }
        switch (acts) {
            case "quake" -> {
                // The fracture would take the ground from under an ally standing in it; theirs gets a fault line instead.
                if (!ward || session.ward.distanceToSqr(player) > 14 * 14)
                    session.blast = Crater.quake(player.blockPosition());
                // The same held gesture: it carries on into its release instead of starting again.
                ArmPosePayload.show(player, ArmPose.QUAKE_AWAKEN, 40);
                sound(player, SoundEvents.WARDEN_SONIC_BOOM, 2.2F, 0.55F);
                sound(player, SoundEvents.GENERIC_EXPLODE.value(), 2.4F, 0.5F);
                CameraShakePayload.sendAround(player.serverLevel(), player.position(), 36, 1.0F, 40);
                repelEnemies(player, 12, 9, 1.7);
            }
            case "flight" -> {
                // The take-off blows a crater out of the ground and everything near it back, then the flyer swoops to
                // whoever is going down and climbs away with them at Skyburst speed (or alone, away from it all).
                session.rescue = new FlightRescue(player, ward ? session.ward : player, session.facing);
            }
            case "electrokinesis" -> {
                ArmPosePayload.show(player, ArmPose.ELECTRO_AWAKEN, 30);
                sound(player, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.8F, 0.7F);
                if (!ward) {
                    // Alone: a strike where they stand, three more after it, then the discharge (aftermath).
                    lightning(player, player.position());
                    List<LivingEntity> near = new ArrayList<>(threats(player, 12));
                    near.sort(Comparator.comparingDouble(player::distanceToSqr));
                    session.marked.addAll(near.subList(0, Math.min(ELECTRO_FOLLOWUPS, near.size())));
                }
            }
            case "telekinesis" -> {
                // The same held gesture carries on into its release (it keeps its age), arms flung wide.
                ArmPosePayload.show(player, ArmPose.KINETIC_AWAKEN, 35);
                // For an ally the field goes to them instead (WardRelease): their attackers flung, they come to you.
                if (!ward) session.lifted.addAll(player.serverLevel().getEntities(player, player.getBoundingBox().inflate(KINETIC_REACH),
                        entity -> entity.isAlive() && (entity instanceof Mob || entity instanceof ItemEntity
                                || entity instanceof net.minecraft.world.entity.item.PrimedTnt)
                                && entity.distanceToSqr(player) <= KINETIC_REACH * KINETIC_REACH && !entity.isPassenger()));
                sound(player, SoundEvents.WIND_CHARGE_BURST.value(), 1.6F, 0.55F);
            }
            case "regeneration" -> {
                player.setHealth(player.getMaxHealth());
                player.clearFire();
                for (MobEffectInstance effect : List.copyOf(player.getActiveEffects())) {
                    if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) player.removeEffect(effect.getEffect());
                }
                for (LivingEntity ally : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                        player.getBoundingBox().inflate(8), ally -> ally != player && ally.isAlive()
                                && !(ally instanceof Enemy) && ally.distanceToSqr(player) <= 64)) {
                    ally.heal(6);
                    AbilityEffects.send(player.serverLevel(), Kind.BLOOD_THREAD, player.getEyePosition(), ally.getEyePosition(), 1);
                }
                sound(player, SoundEvents.BEACON_POWER_SELECT, 1.4F, 1.25F);
            }
            case "telepathy" -> releaseTelepathy(session);
            case "cryokinesis" -> {
                // For an ally the cold goes to them instead (WardRelease): everything round them freezes but friends.
                if (!ward) releaseCryokinesis(session);
                else ArmPosePayload.show(player, ArmPose.CRYO_AWAKEN, 30);
            }
            case "superspeed" -> {
                // Everywhere at once: every ally fetched to their side and patched up, or, alone, a lap through
                // everything threatening them that cuts the weak ones down.
                session.rescue = new SpeedRelay(player, ward ? session.ward : player, session.facing);
            }
            case "sonic_resonance" -> {
                com.jayptucker.heroesevolved.sonic.SonicService.burst(player, 1, true);
                // The first scream isn't aimed and isn't held back: it hurts whatever was close, and every hostile
                // thing it reaches reels.
                for (LivingEntity threat : threats(player, SONIC_REACH)) {
                    if (threat.distanceToSqr(player) <= 64) threat.hurt(PowerDamage.of(player), 6);
                    threat.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
                }
                repelEnemies(player, SONIC_REACH, 0, 1.4);
            }
            case "radiation" -> releaseRadiation(session);
            case "pyrokinesis" -> {
                // The same held gesture: it carries on and the fire breaks out, instead of starting again.
                ArmPosePayload.show(player, ArmPose.FIRE_AWAKEN, 30);
                // For an ally the ring rises round them instead (WardRelease).
                if (!ward) com.jayptucker.heroesevolved.pyro.PyroService.awaken(player);
            }
            case "invisibility" -> {
                // The same held gesture: it carries on, thrown open, instead of starting again.
                ArmPosePayload.show(player, ArmPose.FORCE_AWAKEN, 30);
                // For an ally the field goes round them instead, as a shield (WardRelease).
                if (!ward) {
                    // The field that hides them comes out as a burst first, shoving everything close away. It must land
                    // before the fade: a blow from someone faded gives them away (InvisibilityService.attack), and the
                    // ones it hit would turn on them again.
                    repelEnemies(player, 6, 3, 1.3);
                    com.jayptucker.heroesevolved.invisibility.InvisibilityService.awaken(player);
                    // Whatever was fighting you has nothing left to aim at, and forgets who hit it.
                    for (LivingEntity threat : threats(player, 24)) {
                        if (!(threat instanceof Mob mob)) continue;
                        if (mob.getTarget() == player) mob.setTarget(null);
                        if (mob.getLastHurtByMob() == player) mob.setLastHurtByMob(null);
                    }
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 1));
                }
            }
            case "phasing" -> {
                com.jayptucker.heroesevolved.phasing.DensityService.awaken(player);
                // Alone, the ground tears up round them and flies out (aftermath); for an ally it closes round them.
                if (!ward) {
                    Vec3 feet = player.position();
                    EarthGeometry.show(player.serverLevel(), com.jayptucker.heroesevolved.styles.Piece.EARTH_AWAKEN, feet,
                            feet.add(0, 1, 0), (float) EarthGeometry.AWAKEN_REACH, null, EarthGeometry.earthUnder(player.level(),
                                    feet.add(0, .3, 0), true));
                    sound(player, SoundEvents.ROOTED_DIRT_BREAK, 1.6F, 0.5F);
                    sound(player, SoundEvents.STONE_BREAK, 1.4F, 0.45F);
                }
            }
            case "empathic_mimicry" -> releaseMimicry(session);
            case "matter_assembly" -> {
                // The same held gesture: it carries on, rising with the shape, instead of starting again.
                ArmPosePayload.show(player, ArmPose.MATTER_AWAKEN, 20);
                com.jayptucker.heroesevolved.assembly.MatterAssemblyService.awaken(player);
            }
            case "worldwalking" -> com.jayptucker.heroesevolved.worldwalking.Waking.release(player);
            case "aurora" -> com.jayptucker.heroesevolved.aurora.AuroraService.awaken(player);
            case "sunborn" -> com.jayptucker.heroesevolved.sunborn.SunbornService.awaken(player);
            case "redshift" -> com.jayptucker.heroesevolved.redshift.RedshiftService.awaken(player);
            case "vibe" -> {
                LivingEntity saved = ward ? session.ward : player;
                com.jayptucker.heroesevolved.vibe.VibeService.awaken(player, saved, Danger.threats(player, saved, 10));
            }
            case "shapeshifting" -> {
                // The same held gesture: it carries on and the change unrolls, instead of starting again.
                ArmPosePayload.show(player, ArmPose.SHIFT_AWAKEN, 28);
                LivingEntity saved = ward ? session.ward : player;
                com.jayptucker.heroesevolved.shapeshift.ShapeshiftTricks.awaken(player, saved, Danger.threats(player, saved, 10));
            }
            case "hydrokinesis" -> {
                LivingEntity saved = ward ? session.ward : player;
                com.jayptucker.heroesevolved.hydro.HydroService.awaken(player, saved, Danger.threats(player, saved, 10));
            }
            case "power_amplification" -> {
                LivingEntity saved = ward ? session.ward : player;
                com.jayptucker.heroesevolved.amplify.AmpService.awaken(player, saved, Danger.threats(player, saved, 10));
            }
            case "power_absorption" -> {
                LivingEntity saved = ward ? session.ward : player;
                com.jayptucker.heroesevolved.absorption.AbsorptionSkills.awaken(player, saved, Danger.threats(player, saved, 10));
            }
            default -> {
                if (session.scene() != null) {
                    // The same held gesture: it carries on into its release instead of starting again.
                    ArmPosePayload.show(player, session.spec.pose, session.spec.releaseTicks);
                    session.scene().release(session.who);
                }
            }
        }
        // Every other power reaches across to the ally it woke for, and ends their fight too.
        if (ward && session.rescue == null) WardRelease.apply(acts, player, session.ward);
        // Then whatever was about to kill them: the blast, the landing, the lava, the water.
        if (session.peril != null && (session.scene() == null || !session.scene().ends(session.peril))) PerilRelease.apply(acts, player, ward ? session.ward : player,
                session.peril, session.rescue != null && session.rescue.carries());
        SOFT_LANDINGS.put(player.getUUID(), 20 * 30);
    }

    /** How far each release reaches, which its wide shot frames (capped, so the far edge of a cold dome is enough). */
    static double reach(String power) {
        return switch (power) {
            case "quake", "telepathy" -> 12;
            case "electrokinesis", "hydrokinesis", "power_amplification" -> 10;
            case "telekinesis" -> 16;
            // Out past the awakening's cold dome, or the view stands in its whiteout.
            case "cryokinesis" -> com.jayptucker.heroesevolved.cryo.ColdDomeService.AWAKENING_RADIUS;
            case "sonic_resonance" -> SONIC_REACH;
            case "phasing" -> EarthGeometry.AWAKEN_REACH * .75;
            case "pyrokinesis", "aurora" -> 8;
            case "sunborn" -> 10;
            case "shade" -> 9;
            case "matter_assembly" -> 7;
            case "invisibility" -> 6;
            case "heavyweight" -> 7;
            case "overgrowth" -> 9;
            case "entropy" -> 5;
            case "duplication" -> 6;
            case "mirage" -> 7;
            case "regeneration", "shapeshifting" -> 5;
            default -> 8;
        };
    }

    /** The release's shot: it begins where the charge's ended and hands back as the release ends. */
    private static void camera(Session session, boolean ward) {
        ServerPlayer player = session.player;
        if (session.facing == null) session.facing = AwakeningCamera.facing(player);
        if (session.frame == null) session.frame = player.position();
        int hold = Math.max(10, session.spec.releaseTicks - AwakeningCamera.LINGER);
        switch (session.acts) {
            // Their own: the speedster's run has its path; the blast's far shot is already playing.
            case "superspeed", "radiation" -> { }
            // A flyer leaves: the view keeps pace with them until the climb ends (FlightRescue).
            case "flight" -> AwakeningCamera.launch(session.frame, session.facing, player, FlightRescue.CAMERA_TICKS)
                    .send(player, FlightRescue.CAMERA_TICKS);
            // Round them with the blade, behind them at what is past the cut, beside the hand that goes out to it, and back
            // from what comes of it.
            case "worldwalking" -> {
                int end = com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.WAKE_ON + 12;
                AwakeningCamera.home(session.frame, session.facing, com.jayptucker.heroesevolved.worldwalking.Waking.looks(player),
                        com.jayptucker.heroesevolved.worldwalking.Waking.goes(player), com.jayptucker.heroesevolved.worldwalking.Waking.stands(player), end,
                        player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? -1 : 1,
                        player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(8), other -> other != player && other.isAlive()).stream().map(LivingEntity::getBoundingBox).toList()).send(player, end);
            }
            // Alone, a breach takes them somewhere else: the view goes with them.
            case "vibe" -> {
                if (ward) AwakeningCamera.release(player, session.frame, session.facing, session.ward, 10, hold);
                else AwakeningCamera.follow(session.frame, session.facing, player, 6, 2.5, hold).send(player, hold);
            }
            default -> {
                Ultimates.Cam own = session.scene() == null ? null : session.scene().releasing(session.who, hold);
                if (own == AwakeningScene.NONE) return;
                if (own != null) own.send(player, session.spec.releaseTicks);
                else AwakeningCamera.release(player, session.frame, session.facing, ward ? session.ward : null, reach(session.acts), hold, session.who == null ? 1 : session.who.side());
            }
        }
    }

    private static void aftermath(Session session, int tick) {
        ServerPlayer player = session.player;
        if (session.blast != null) session.blast.advance(player, tick + 1);
        if (session.ally() && session.rescue == null && session.wardHere())
            WardRelease.aftermath(session.acts, player, session.ward, tick);
        // The lattice rises round the owner too, once the shove has cleared the space.
        if (!session.ally() && session.acts.equals("matter_assembly"))
            WardRelease.aftermath("matter_assembly", player, player, tick);
        switch (session.acts) {
            case "worldwalking" -> com.jayptucker.heroesevolved.worldwalking.Waking.after(player, tick);
            case "radiation" -> recoverRadiation(session);
            case "electrokinesis" -> { if (!session.ally()) electroAftermath(session, tick); }
            case "phasing" -> {
                // The rocks that tore up round them fly out, and everything that was on them goes with them.
                if (!session.ally() && tick == EarthGeometry.AWAKEN_THROW) {
                    for (LivingEntity threat : threats(player, EarthGeometry.AWAKEN_REACH)) {
                        Vec3 away = threat.position().subtract(session.releaseOrigin).multiply(1, 0, 1);
                        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
                        velocity(threat, away.scale(1.8).add(0, 0.6, 0));
                    }
                    sound(player, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.6F);
                    sound(player, SoundEvents.STONE_BREAK, 1.6F, 0.5F);
                    CameraShakePayload.sendAround(player.serverLevel(), session.releaseOrigin, 24, 0.7F, 14);
                }
            }
            case "telekinesis" -> {
                double reach = KINETIC_REACH + 5;
                if (tick < 28) {
                    for (Entity entity : session.lifted) {
                        if (!entity.isAlive() || entity.level() != player.level() || entity.distanceToSqr(player) > reach * reach) continue;
                        Vec3 across = entity.position().subtract(session.releaseOrigin).cross(new Vec3(0, 1, 0)).normalize();
                        velocity(entity, across.scale(0.08).add(0, tick < 14 ? 0.13 : 0.03, 0));
                        entity.fallDistance = 0;
                        if (tick % 8 == 0) AbilityEffects.send(player.serverLevel(), Kind.PSYCHIC_BIND,
                                entity.position(), entity.position().add(0, 1, 0), Math.max(0.6, entity.getBbWidth()));
                    }
                    if (tick % 7 == 0) debris(player, tick * 0.8);
                }
                if (tick == 28) {
                    List<LivingEntity> threats = threats(player, reach);
                    for (Entity entity : session.lifted) {
                        if (!entity.isAlive() || entity.level() != player.level() || entity.distanceToSqr(player) > reach * reach) continue;
                        Vec3 away = entity.position().subtract(session.releaseOrigin).multiply(1, 0, 1).normalize();
                        // Whatever was attacking them is thrown, hard; everything else is only set aside.
                        if (entity instanceof LivingEntity living && threats.contains(living)) {
                            velocity(entity, away.scale(1.9).add(0, 0.55, 0));
                            living.hurt(PowerDamage.of(player), 5);
                        } else {
                            velocity(entity, away.scale(0.65).add(0, 0.15, 0));
                            if (entity instanceof LivingEntity living) living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100));
                        }
                    }
                    AbilityEffects.send(player.serverLevel(), Kind.PSYCHIC_PUSH, session.releaseOrigin,
                            session.releaseOrigin.add(0, 1, 0), KINETIC_REACH);
                }
            }
            case "regeneration" -> {
                if (tick % 12 == 0) AbilityEffects.at(player, Kind.HEALING_AURA, 5);
            }
            case "telepathy" -> {
                // Stray thoughts drift past as the new sense settles.
                if (tick > 0 && tick % 12 == 0 && tick <= 36) {
                    List<LivingEntity> minds = player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                            player.getBoundingBox().inflate(16), mind -> mind != player && mind.isAlive());
                    if (!minds.isEmpty()) {
                        LivingEntity mind = minds.get(player.getRandom().nextInt(minds.size()));
                        player.displayClientMessage(Component.literal(
                                mind.getName().getString() + ": " + TelepathyService.thoughtsOf(mind, player))
                                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC), true);
                        TelepathyService.whisper(player, 0.9F + tick / 60.0F);
                    }
                }
            }
            case "pyrokinesis" -> {
                if (!session.ally() && tick < 30 && tick % 5 == 0) {
                    player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME,
                            session.releaseOrigin.x, session.releaseOrigin.y + 1, session.releaseOrigin.z,
                            24, 3, 1, 3, 0.04);
                }
            }
            case "cryokinesis" -> {
                if (!session.ally() && tick < 40 && tick % 4 == 0) {
                    player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
                            session.releaseOrigin.x, session.releaseOrigin.y + 1.5, session.releaseOrigin.z,
                            30, 4, 1.5, 4, 0.05);
                }
            }
            default -> { if (session.scene() != null) session.scene().after(session.who, tick); }
        }
    }

    /**
     * Electrokinesis alone: after the strike where they stand, three more land {@link #ELECTRO_STEP} ticks apart, on the
     * nearest threats (or round them where there are none), then the charge left in them goes out as one discharge that
     * throws everything close back. Visual lightning only: nothing catches fire.
     */
    private static void electroAftermath(Session session, int tick) {
        ServerPlayer player = session.player;
        if (tick <= 0 || tick % ELECTRO_STEP != 0) return;
        int strike = tick / ELECTRO_STEP;
        if (strike <= ELECTRO_FOLLOWUPS) {
            int i = strike - 1;
            LivingEntity threat = i < session.marked.size() ? session.marked.get(i) : null;
            Vec3 point;
            if (threat != null && threat.isAlive() && threat.level() == player.level()) {
                point = threat.position();
                threat.invulnerableTime = 0;
                threat.hurt(player.damageSources().playerAttack(player), 6);
            } else {
                double angle = strike * 2.1;
                point = session.releaseOrigin.add(Math.cos(angle) * 6, 0, Math.sin(angle) * 6);
            }
            lightning(player, point);
            AbilityEffects.send(player.serverLevel(), Kind.ELECTRIC_ARC, point.add(0, 14, 0), point, 1.5);
        } else if (strike == ELECTRO_FOLLOWUPS + 1) {
            AbilityEffects.send(player.serverLevel(), Kind.ELECTRIC_AWAKEN_RELEASE, player.position(), player.getEyePosition(), 10);
            repelEnemies(player, 10, 8, 1.2);
            sound(player, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.8F, 0.8F);
            CameraShakePayload.sendAround(player.serverLevel(), player.position(), 20, 0.6F, 10);
        }
    }

    // ------------------------------------------------------------------
    // Telepathy: voices in the static, then every mind lights up.
    // ------------------------------------------------------------------

    private static void chargeTelepathy(Session session, int age) {
        ServerPlayer player = session.player;
        if (age % 8 != 0) return;
        // The whispers grow louder and more numerous as the charge builds.
        TelepathyService.whisper(player, 0.6F + age / (float) session.spec.chargeTicks * 0.8F);
        double reach = 4 + 20.0 * age / session.spec.chargeTicks;
        for (LivingEntity mind : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(reach), mind -> mind != player && mind.isAlive()
                        && mind.distanceToSqr(player) <= reach * reach)) {
            PrivateGlow.glow(player, mind, 20);
        }
    }

    private static void releaseTelepathy(Session session) {
        ServerPlayer player = session.player;
        ArmPosePayload.show(player, ArmPose.TELE_AWAKEN, 30);
        for (LivingEntity mind : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(24), mind -> mind != player && mind.isAlive()
                        && mind.distanceToSqr(player) <= 24 * 24)) {
            PrivateGlow.glow(player, mind, 120);
        }
        // Every mind that was on them turns on the others instead; a player, or one left with no one to turn on, runs.
        WardRelease.shout(player, player, threats(player, 12));
        AbilityEffects.send(player.serverLevel(), Kind.PSYCHIC_PUSH, player.position(),
                player.position().add(0, 1, 0), 12);
        sound(player, SoundEvents.EVOKER_PREPARE_ATTACK, 1.5F, 0.8F);
        sound(player, SoundEvents.BEACON_ACTIVATE, 1.2F, 0.7F);
    }

    // ------------------------------------------------------------------
    // Radiation: the Glowing Man burns brighter, then the first flash.
    // ------------------------------------------------------------------

    private static void chargeRadiation(Session session, int age) {
        ServerPlayer player = session.player;
        player.setGlowingTag(true);
        player.clearFire();
        RadiationService.tickCharge(player, age, session.spec.chargeTicks, false);
        if (age % 20 == 0) {
            RadiationService.syncVisuals(player);
            player.displayClientMessage(Component.translatable(
                    "message.heroesevolved.nuclear_uncontrolled", (session.spec.chargeTicks - age + 19) / 20)
                    .withStyle(ChatFormatting.GOLD), true);
        }
        // The heat spares friends, and finds everything hunting them: within eight blocks of any of them, three
        // every half second and a dose of radiation.
        if (age % 10 == 0) {
            List<LivingEntity> people = new ArrayList<>();
            people.add(player);
            people.addAll(player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(24),
                    other -> Danger.ally(player, other)));
            List<LivingEntity> burned = new ArrayList<>();
            for (LivingEntity person : people) {
                for (LivingEntity threat : Danger.threats(player, person, 8)) {
                    if (burned.contains(threat)) continue;
                    burned.add(threat);
                    RadiationService.irradiate(threat, 80);
                    threat.hurt(PowerDamage.of(player), 3);
                    AbilityEffects.send(player.serverLevel(), Kind.NUCLEAR_CHARGE, threat.position(), threat.getEyePosition(), 0.4);
                }
            }
        }
        // The last three seconds are seen from far off, the way the city would see it.
        if (age == session.spec.chargeTicks - BLAST_LEAD)
            AwakeningCamera.blast(player.position(), AwakeningCamera.facing(player), BLAST_LEAD)
                    .send(player, BLAST_LEAD + 2);
    }

    private static void releaseRadiation(Session session) {
        ServerPlayer player = session.player;
        RadiationService.awakeningRelease(player);
        RadiationService.clearDetonationEffects(player);
        ArmPosePayload.clear(player);
        player.stopRiding();
        player.stopFallFlying();
        // The far shot cuts at the flash: the blackout and the waking are seen from inside.
        Ultimates.Cam.end(player);
        session.beforeRecovery = player.getForcedPose();
        session.recovering = true;
        player.setForcedPose(Pose.SLEEPING);
        caption(session, 3);
    }

    /** The blast blacks out their sight; once the terrain goes, they wake on its real floor. */
    private static void recoverRadiation(Session session) {
        ServerPlayer player = session.player;
        player.setForcedPose(Pose.SLEEPING);
        player.clearFire();
        player.resetFallDistance();
        velocity(player, Vec3.ZERO);
        if (session.recoveryFloor == null) session.recoveryFloor = NuclearFallout.awakeningFloor(player);
        if (session.recoveryFloor != null && player.position().distanceToSqr(session.recoveryFloor) > .0001) {
            Vec3 at = session.recoveryFloor;
            player.teleportTo(player.serverLevel(), at.x, at.y, at.z, player.getYRot(), player.getXRot());
            if (player.isFakePlayer()) player.absMoveTo(at.x, at.y, at.z, player.getYRot(), player.getXRot());
        }
    }

    private static void endRadiation(Session session) {
        RadiationService.clearDetonationEffects(session.player);
        if (session.recovering) {
            session.player.setForcedPose(session.beforeRecovery);
        }
        RadiationService.refreshGlow(session.player);
    }

    // ------------------------------------------------------------------
    // Cryokinesis: frost creeps outward, then everything locks in ice.
    // ------------------------------------------------------------------

    private static void chargeCryokinesis(Session session, int age) {
        ServerPlayer player = session.player;
        // Frost creeps across the edges of vision (vanilla freezing overlay).
        player.setTicksFrozen(Math.min(140, age * 3));
        if (age % 6 != 0) return;
        ServerLevel level = player.serverLevel();
        double radius = 1.5 + 5.0 * age / session.spec.chargeTicks;
        for (int point = 0; point < 12; point++) {
            double angle = Math.PI * 2 * point / 12 + age * 0.1;
            BlockPos around = BlockPos.containing(player.getX() + Math.cos(angle) * radius,
                    player.getY(), player.getZ() + Math.sin(angle) * radius);
            BlockPos ground = CryoService.surfaceNear(level, around, 3);
            if (ground != null && !TemporaryBlocks.freezeWater(level, ground)) {
                TemporaryBlocks.place(level, ground.above(), Blocks.SNOW.defaultBlockState(),
                        20 * 20, player);
            }
        }
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
                player.getX(), player.getY() + 1, player.getZ(), 20, radius / 2, 0.8, radius / 2, 0.02);
    }

    private static void releaseCryokinesis(Session session) {
        ServerPlayer player = session.player;
        ServerLevel level = player.serverLevel();
        // The same held gesture: it carries on, thrown open, instead of starting again.
        ArmPosePayload.show(player, ArmPose.CRYO_AWAKEN, 30);

        // The first awakening creates a larger, temporary cold dome around every nearby lifeform.
        ColdDomeService.awakening(player);

        // A crown of ice spikes erupts around the awakening.
        for (int spike = 0; spike < 10; spike++) {
            double angle = Math.PI * 2 * spike / 10;
            BlockPos around = BlockPos.containing(player.getX() + Math.cos(angle) * 4.5,
                    player.getY(), player.getZ() + Math.sin(angle) * 4.5);
            BlockPos ground = CryoService.surfaceNear(level, around, 3);
            if (ground == null) continue;
            TemporaryBlocks.place(level, ground.above(), Blocks.PACKED_ICE.defaultBlockState(), 100, player);
            TemporaryBlocks.place(level, ground.above(2), Blocks.BLUE_ICE.defaultBlockState(), 110, player);
        }

        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
                player.getX(), player.getY() + 1, player.getZ(), 200, 5, 2, 5, 0.2);
        sound(player, SoundEvents.GLASS_BREAK, 1.6F, 0.5F);
        sound(player, SoundEvents.POWDER_SNOW_BREAK, 1.6F, 0.6F);
        CameraShakePayload.sendAround(level, player.position(), 20, 0.8F, 14);
    }

    // ------------------------------------------------------------------
    // Empathic Mimicry: a thread to every heartbeat nearby, then (with
    // nothing to copy) the fight's own strength turned around.
    // ------------------------------------------------------------------

    private static void chargeMimicry(Session session) {
        ServerPlayer player = session.player;
        player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(12),
                        other -> other != player && other.isAlive() && other.distanceToSqr(player) <= 144)
                .stream().limit(8)
                .forEach(other -> AbilityEffects.send(player.serverLevel(), Kind.PROPHECY_THREAD,
                        player.getEyePosition(), other.getEyePosition(), 1));
    }

    /** No power near and none felt before: the first thing it learns is the fight itself. */
    private static void releaseMimicry(Session session) {
        ServerPlayer player = session.player;
        ArmPosePayload.show(player, ArmPose.MIMIC_AWAKEN, 30);
        MimicryService.awaken(player);
        // Their strength drains into you.
        for (LivingEntity threat : threats(player, 8)) {
            threat.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1));
            AbilityEffects.send(player.serverLevel(), Kind.PROPHECY_THREAD, threat.getEyePosition(),
                    player.getEyePosition(), 1);
            Vec3 away = threat.position().subtract(player.position()).multiply(1, 0, 1).normalize();
            velocity(threat, away.scale(0.8).add(0, 0.3, 0));
        }
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 0));
        sound(player, SoundEvents.EVOKER_CAST_SPELL, 1.4F, 1.1F);
    }

    /**
     * Who the awakening has to save its owner from: monsters, anything targeting them, and
     * whoever last hurt them (another player included).
     */
    private static List<LivingEntity> threats(ServerPlayer player, double radius) {
        return Danger.threats(player, player, radius);
    }

    private static void debris(ServerPlayer player, double phase) {
        for (int i = 0; i < 5; i++) {
            double angle = phase + Math.PI * 2 * i / 5;
            BlockPos pos = player.blockPosition().offset((int) (Math.cos(angle) * 4), -1, (int) (Math.sin(angle) * 4));
            var state = player.serverLevel().getBlockState(pos);
            QuakeDebrisEntity.launch(player.serverLevel(), state.isAir() ? Blocks.STONE.defaultBlockState() : state,
                    Vec3.atCenterOf(pos).add(0, 0.7, 0), new Vec3(-Math.sin(angle) * 0.12, 0.5, Math.cos(angle) * 0.12));
        }
    }

    private static void lightning(ServerPlayer owner, Vec3 point) {
        var bolt = EntityType.LIGHTNING_BOLT.create(owner.serverLevel());
        if (bolt == null) return;
        bolt.moveTo(point);
        bolt.setVisualOnly(true); // No fire or unintended damage to nearby companions.
        owner.serverLevel().addFreshEntity(bolt);
    }

    private static void repelEnemies(ServerPlayer player, double radius, float damage, double force) {
        for (LivingEntity enemy : threats(player, radius)) {
            Vec3 away = enemy.position().subtract(player.position()).multiply(1, 0, 1).normalize();
            if (damage > 0) enemy.hurt(player.damageSources().playerAttack(player), damage);
            velocity(enemy, away.scale(force).add(0, 0.4, 0));
        }
    }

    private static void velocity(Entity entity, Vec3 movement) {
        entity.setDeltaMovement(movement);
        entity.hurtMarked = true;
        if (entity instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }
    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.serverLevel().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch);
    }
    private static void caption(Session session, int phase) {
        PacketDistributor.sendToPlayer(session.player, new PowerIntroPayload(session.voice, phase));
    }
    private static void finish(Session session) {
        ArmPosePayload.clear(session.player);
        SESSIONS.remove(session.player.getUUID());
        if (session.scene() != null) session.scene().over(session.player, true);
        if (session.acts.equals("radiation")) {
            endRadiation(session);
            caption(session, -1);
        }
        // A fight isn't over because the burst is: the power keeps fighting through them for a few seconds.
        // (A copy an empath borrowed isn't theirs to fight with.)
        if (session.peril == Danger.Peril.FIGHT && session.rescue == null && !session.copied && Surge.has(session.acts))
            Surge.begin(session.player, session.wardHere() ? session.ward : session.player, session.power);
    }
    public static void cancel(ServerPlayer player) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session != null && session.rescue != null && !session.rescued) session.rescue.stop();
        // Cut short (death, logout, the power taken away): the view comes home now.
        if (session != null && session.age > 0) Ultimates.Cam.end(player);
        if (session != null && session.acts.equals("worldwalking")) com.jayptucker.heroesevolved.worldwalking.Waking.cancel(player);
        if (session != null && session.age > 0 && session.scene() != null) session.scene().over(player, false);
        if (session != null && session.acts.equals("sunborn")) com.jayptucker.heroesevolved.sunborn.SunbornService.waking(player, false);
        if (session != null && session.acts.equals("aurora")) com.jayptucker.heroesevolved.aurora.AuroraService.waking(player, false);
        if (session != null && session.acts.equals("radiation")) {
            com.jayptucker.heroesevolved.radiation.RadiationDecay.clear(player);
            endRadiation(session);
        }
        if (session != null && session.age > 0) {
            ArmPosePayload.clear(player);
            caption(session, -1);
        }
    }
    public static void forget(ServerPlayer player) {
        cancel(player);
        TimeAwakening.forget(player);
        Surge.forget(player);
        SOFT_LANDINGS.remove(player.getUUID());
    }
    public static void assignmentChanged(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        if (session != null && !matches(session)) cancel(player);
    }
    public static void dimensionChanged(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        if (session != null && session.age > 0) cancel(player);
    }
    public static void clear() {
        for (Session session : List.copyOf(SESSIONS.values())) cancel(session.player);
        TimeAwakening.clear();
        Surge.clear();
        SOFT_LANDINGS.clear();
        SHIELDED.clear();
        Danger.forgetWater();
    }
}
