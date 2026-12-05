package com.jayptucker.heroesevolved.intro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.cryo.ColdDomeService;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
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
import net.minecraft.core.BlockPos;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Short, server-authoritative first-acquisition sequences. Time retains its city cinematic. */
public final class PowerIntroService {
    public static final int RADIATION_RECOVERY_TICKS = 140;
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
            Map.entry("power_amplification", new Spec(com.jayptucker.heroesevolved.amplify.AmpMotion.AWAKENED, 25, 0xE0263A, ArmPose.AMP_AWAKEN, null, null)));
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
        final Spec spec;
        /** Who the awakening is saving: the owner, or an ally who was going down. */
        final LivingEntity ward;
        /** What the ward was about to die of, or null for an awakening that wasn't danger (a grant, the Formula). */
        final Danger.Peril peril;
        ResourceKey<Level> dimension;
        final List<Entity> lifted = new ArrayList<>();
        Vec3 releaseOrigin;
        Vec3 recoveryFloor;
        Pose beforeRecovery;
        boolean recovering;
        QuakeIntroBlast blast;
        Rescue rescue;
        boolean rescued;
        /** The frame Superspeed's camera was set in as it charged, which its run keeps ({@link SpeedRelay#charge}). */
        Vec3 facing;
        int age;
        Session(ServerPlayer player, ResourceLocation power, Spec spec, LivingEntity ward, Danger.Peril peril) {
            this.player = player; this.power = power; this.spec = spec; this.ward = ward; this.peril = peril;
            dimension = player.level().dimension();
        }
        boolean ally() { return ward != player; }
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
        return session != null && session.power.getPath().equals("radiation") && isActive(player)
                ? Math.max(0, session.spec.chargeTicks - session.age) : 0;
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

    private static void tick(Session session) {
        ServerPlayer player = session.player;
        if (!player.isAlive() || player.isRemoved() || player.hasDisconnected() || !matches(session)
                || session.age > 0 && !player.level().dimension().equals(session.dimension)) { cancel(player); return; }
        if (TimeIntroService.isVisiting(player) || TimeIntroService.isCity(player.level())
                || EclipseService.arePowersSuppressed(player)) {
            if (session.age > 0) cancel(player);
            return;
        }
        // Flight can only awaken out under the sky: a grant underground waits until its owner is outside.
        if (session.age == 0 && session.power.getPath().equals("flight") && !Danger.openSky(player)) {
            if (player.tickCount % 60 == 0) player.displayClientMessage(net.minecraft.network.chat.Component
                    .translatable("awakening.heroesevolved.needs_sky").withStyle(net.minecraft.ChatFormatting.AQUA,
                            net.minecraft.ChatFormatting.ITALIC), true);
            return;
        }
        Spec spec = session.spec;
        int age = ++session.age;
        if (session.ally() && session.wardHere()) shieldWard(session.ward, WARD_TAIL_TICKS);
        if (age == 1) begin(session);
        if (age < spec.chargeTicks) {
            if (age == 1 && session.power.getPath().equals("hydrokinesis")) {
                // The water gathers first: a whirlpool opens at the bender's feet.
                com.jayptucker.heroesevolved.network.SetPiecePayload.send(player.serverLevel(),
                        com.jayptucker.heroesevolved.styles.Piece.HYDRO_WHIRLPOOL, player.position(), player.position(), 2.5F, null);
            }
            if (age == 1 && session.power.getPath().equals("vibe")) {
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
            if (session.power.getPath().equals("quake") && age % 12 == 0)
                CameraShakePayload.sendAround(player.serverLevel(), player.position(), 18, age / 150.0F, 12);
            if (session.power.getPath().equals("regeneration") && age % 6 == 0) player.heal(0.75F);
            if (session.power.getPath().equals("telepathy")) chargeTelepathy(session, age);
            if (session.power.getPath().equals("cryokinesis")) chargeCryokinesis(session, age);
            if (session.power.getPath().equals("radiation")) chargeRadiation(session, age);
            if (session.power.getPath().equals("empathic_mimicry") && age % 10 == 0) chargeMimicry(session);
            if (spec.charge != null && session.ally() && session.wardHere()) WardRelease.charge(session.power.getPath(), player, session.ward,
                    age, spec.charge);
        }
        if (age == spec.chargeTicks) release(session);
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
        String path = session.power.getPath();
        boolean radiation = path.equals("radiation");
        double grip = radiation ? 0.45 : 0;
        Vec3 motion = player.getDeltaMovement();
        velocity(player, new Vec3(motion.x * grip, motion.y, motion.z * grip));
        if (session.peril != null) Danger.hold(player, session.wardHere() ? session.ward : player, session.peril, age);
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
        player.playNotifySound(ModSounds.NEW_BEGINNING.get(), SoundSource.MUSIC, 0.35F, 1);
        if (!session.power.getPath().equals("radiation"))
            ScreenTintPayload.send(player, 0x24000000 | session.spec.color, session.spec.chargeTicks,
                    ScreenTintPayload.Style.PULSE);
        ArmPosePayload.show(player, session.spec.pose, 15);
        // A speedster watches their awakening from outside, the way their Rescue Run is shown.
        if (session.power.getPath().equals("superspeed")) session.facing = SpeedRelay.charge(player, session.spec.chargeTicks - 1);
        SoundEvent sound = switch (session.power.getPath()) {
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
            case "shapeshifting" -> SoundEvents.ILLUSIONER_MIRROR_MOVE;
            case "matter_assembly" -> SoundEvents.DEEPSLATE_PLACE;
            default -> SoundEvents.WIND_CHARGE_BURST.value();
        };
        sound(player, sound, 0.9F, 0.7F);
        if (session.power.getPath().equals("radiation")) {
            RadiationService.beginChargeEffects(player);
            RadiationService.syncVisuals(player);
            com.jayptucker.heroesevolved.telepathy.FutureVisions.radiationAwakening(player);
        }
    }

    private static void release(Session session) {
        ServerPlayer player = session.player;
        session.releaseOrigin = player.position();
        caption(session, session.ally() ? 2 : 1);
        if (session.spec.release != null && !session.power.getPath().equals("radiation"))
            AbilityEffects.send(player.serverLevel(), session.spec.release, player.position(), player.getEyePosition(),
                    session.power.getPath().equals("quake") ? QuakeIntroBlast.RADIUS
                            : session.power.getPath().equals("cryokinesis")
                            ? ColdDomeService.AWAKENING_RADIUS : 8);
        if (!session.power.getPath().equals("radiation"))
            ScreenTintPayload.send(player, 0x55000000 | session.spec.color, 18, ScreenTintPayload.Style.FLASH);
        // Awakenings come at the brink of losing a fight; each release gets its owner back up
        // and then ends the fight its own way.
        AwakeningService.secondWind(player, !session.power.getPath().equals("radiation"));
        boolean ward = session.ally() && session.wardHere();
        if (ward) {
            AwakeningService.secondWind(session.ward);
            SOFT_LANDINGS.put(session.ward.getUUID(), 20 * 30);
        }
        switch (session.power.getPath()) {
            case "quake" -> {
                // The fracture would take the ground from under an ally standing in it; theirs gets a fault line instead.
                if (!ward || session.ward.distanceToSqr(player) > 14 * 14)
                    session.blast = new QuakeIntroBlast(player.blockPosition());
                ArmPosePayload.show(player, ArmPose.ARMS_WIDE, 25);
                sound(player, SoundEvents.WARDEN_SONIC_BOOM, 2.2F, 0.55F);
                sound(player, SoundEvents.GENERIC_EXPLODE.value(), 2.4F, 0.5F);
                CameraShakePayload.sendAround(player.serverLevel(), player.position(), 36, 1.0F, 40);
                repelEnemies(player, 12, 9, 1.7);
            }
            case "flight" -> {
                // Out under the sky: swoop to whoever is going down and climb away with them at Skyburst speed.
                session.rescue = new FlightRescue(player, ward ? session.ward : player);
            }
            case "electrokinesis" -> {
                ArmPosePayload.show(player, ArmPose.ELECTRO_AWAKEN, 30);
                lightning(player, player.position());
                sound(player, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.8F, 0.7F);
                // The current finds every body that was on them, and goes through it.
                int struck = 0;
                for (LivingEntity threat : threats(player, 12)) {
                    if (struck++ >= 8) break;
                    lightning(player, threat.position());
                    threat.hurt(player.damageSources().playerAttack(player), 6);
                    AbilityEffects.send(player.serverLevel(), Kind.ELECTRIC_ARC, player.getEyePosition(), threat.getEyePosition(), 1.5);
                }
                repelEnemies(player, 10, 8, 1.1);
            }
            case "telekinesis" -> {
                // The same held gesture carries on into its release (it keeps its age), arms flung wide.
                ArmPosePayload.show(player, ArmPose.KINETIC_AWAKEN, 35);
                session.lifted.addAll(player.serverLevel().getEntities(player, player.getBoundingBox().inflate(8),
                        entity -> entity.isAlive() && (entity instanceof Mob || entity instanceof ItemEntity
                                || entity instanceof net.minecraft.world.entity.item.PrimedTnt)
                                && entity.distanceToSqr(player) <= 100 && !entity.isPassenger()));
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
            case "cryokinesis" -> releaseCryokinesis(session);
            case "superspeed" -> {
                // Everywhere at once: every ally fetched to their side and patched up, or, alone, a lap through
                // everything threatening them that cuts the weak ones down.
                session.rescue = new SpeedRelay(player, ward ? session.ward : player, session.facing);
            }
            case "sonic_resonance" -> {
                com.jayptucker.heroesevolved.sonic.SonicService.burst(player, 1, true);
                // The first scream isn't aimed and isn't held back: it hurts whatever was close.
                for (LivingEntity threat : threats(player, 8)) {
                    threat.hurt(player.damageSources().indirectMagic(player, player), 6);
                    threat.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
                }
            }
            case "radiation" -> releaseRadiation(session);
            case "pyrokinesis" -> {
                // The same held gesture: it carries on and the fire breaks out, instead of starting again.
                ArmPosePayload.show(player, ArmPose.FIRE_AWAKEN, 30);
                com.jayptucker.heroesevolved.pyro.PyroService.awaken(player);
            }
            case "invisibility" -> {
                // The same held gesture: it carries on, thrown open, instead of starting again.
                ArmPosePayload.show(player, ArmPose.FORCE_AWAKEN, 30);
                com.jayptucker.heroesevolved.invisibility.InvisibilityService.awaken(player);
                // Whatever was fighting you has nothing left to aim at.
                for (LivingEntity threat : threats(player, 24)) {
                    if (threat instanceof Mob mob && mob.getTarget() == player) mob.setTarget(null);
                }
                // The field that hides them comes out as a burst first, shoving everything close away.
                repelEnemies(player, 6, 3, 1.3);
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 1));
            }
            case "phasing" -> {
                com.jayptucker.heroesevolved.phasing.DensityService.awaken(player);
                // The feet set themselves, and the ground jumps under whatever was attacking.
                repelEnemies(player, 6, 0, 1.0);
            }
            case "empathic_mimicry" -> releaseMimicry(session);
            case "matter_assembly" -> {
                // The same held gesture: it carries on, rising with the shape, instead of starting again.
                ArmPosePayload.show(player, ArmPose.MATTER_AWAKEN, 20);
                com.jayptucker.heroesevolved.assembly.MatterAssemblyService.awaken(player);
            }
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
        }
        // Every other power reaches across to the ally it woke for, and ends their fight too.
        if (ward && session.rescue == null) WardRelease.apply(session.power.getPath(), player, session.ward);
        // Then whatever was about to kill them: the blast, the landing, the lava, the water.
        if (session.peril != null) PerilRelease.apply(session.power.getPath(), player, ward ? session.ward : player,
                session.peril, session.rescue != null && session.rescue.carries());
        SOFT_LANDINGS.put(player.getUUID(), 20 * 30);
    }

    private static void aftermath(Session session, int tick) {
        ServerPlayer player = session.player;
        if (session.blast != null) session.blast.advance(player, tick + 1);
        if (session.ally() && session.rescue == null && session.wardHere())
            WardRelease.aftermath(session.power.getPath(), player, session.ward, tick);
        // The lattice rises round the owner too, once the shove has cleared the space.
        if (!session.ally() && session.power.getPath().equals("matter_assembly"))
            WardRelease.aftermath("matter_assembly", player, player, tick);
        switch (session.power.getPath()) {
            case "radiation" -> recoverRadiation(session);
            case "electrokinesis" -> {
                if (tick > 0 && tick <= 36 && tick % 12 == 0) {
                    double angle = tick * 0.53;
                    Vec3 point = session.releaseOrigin.add(Math.cos(angle) * 6, 0, Math.sin(angle) * 6);
                    lightning(player, point);
                    AbilityEffects.send(player.serverLevel(), Kind.ELECTRIC_ARC, point.add(0, 14, 0), point, 1.5);
                }
            }
            case "telekinesis" -> {
                if (tick < 28) {
                    for (Entity entity : session.lifted) {
                        if (!entity.isAlive() || entity.level() != player.level() || entity.distanceToSqr(player) > 225) continue;
                        Vec3 across = entity.position().subtract(session.releaseOrigin).cross(new Vec3(0, 1, 0)).normalize();
                        velocity(entity, across.scale(0.08).add(0, tick < 14 ? 0.13 : 0.03, 0));
                        entity.fallDistance = 0;
                        if (tick % 8 == 0) AbilityEffects.send(player.serverLevel(), Kind.PSYCHIC_BIND,
                                entity.position(), entity.position().add(0, 1, 0), Math.max(0.6, entity.getBbWidth()));
                    }
                    if (tick % 7 == 0) debris(player, tick * 0.8);
                }
                if (tick == 28) {
                    List<LivingEntity> threats = threats(player, 15);
                    for (Entity entity : session.lifted) {
                        if (!entity.isAlive() || entity.level() != player.level() || entity.distanceToSqr(player) > 225) continue;
                        Vec3 away = entity.position().subtract(session.releaseOrigin).multiply(1, 0, 1).normalize();
                        // Whatever was attacking them is thrown, hard; everything else is only set aside.
                        if (entity instanceof LivingEntity living && threats.contains(living)) {
                            velocity(entity, away.scale(1.9).add(0, 0.55, 0));
                            living.hurt(player.damageSources().indirectMagic(player, player), 5);
                        } else {
                            velocity(entity, away.scale(0.65).add(0, 0.15, 0));
                            if (entity instanceof LivingEntity living) living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100));
                        }
                    }
                    AbilityEffects.send(player.serverLevel(), Kind.PSYCHIC_PUSH, session.releaseOrigin,
                            session.releaseOrigin.add(0, 1, 0), 10);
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
                        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                                mind.getName().getString() + ": " + TelepathyService.thoughtsOf(mind, player))
                                .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE,
                                        net.minecraft.ChatFormatting.ITALIC), true);
                        TelepathyService.whisper(player, 0.9F + tick / 60.0F);
                    }
                }
            }
            case "pyrokinesis" -> {
                if (tick < 30 && tick % 5 == 0) {
                    player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME,
                            session.releaseOrigin.x, session.releaseOrigin.y + 1, session.releaseOrigin.z,
                            24, 3, 1, 3, 0.04);
                }
            }
            case "cryokinesis" -> {
                if (tick < 40 && tick % 4 == 0) {
                    player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
                            session.releaseOrigin.x, session.releaseOrigin.y + 1.5, session.releaseOrigin.z,
                            30, 4, 1.5, 4, 0.05);
                }
            }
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
            // Hostile minds nearby reel from the psychic shout.
            if (mind instanceof Enemy && mind.distanceToSqr(player) <= 12 * 12) {
                if (mind instanceof Mob mob) mob.setTarget(null);
                mind.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
                mind.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
                mind.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
            }
        }
        // And the shout leaves something behind in them: each one now sees the others as the enemy.
        WardRelease.turn(threats(player, 12));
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
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.heroesevolved.nuclear_uncontrolled", (session.spec.chargeTicks - age + 19) / 20)
                    .withStyle(net.minecraft.ChatFormatting.GOLD), true);
        }
    }

    private static void releaseRadiation(Session session) {
        ServerPlayer player = session.player;
        RadiationService.awakeningRelease(player);
        RadiationService.clearDetonationEffects(player);
        ArmPosePayload.clear(player);
        player.stopRiding();
        player.stopFallFlying();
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
    // Empathic Mimicry: a thread to every heartbeat nearby, then the
    // fight's own strength turned around.
    // ------------------------------------------------------------------

    private static void chargeMimicry(Session session) {
        ServerPlayer player = session.player;
        player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(12),
                        other -> other != player && other.isAlive() && other.distanceToSqr(player) <= 144)
                .stream().limit(8)
                .forEach(other -> AbilityEffects.send(player.serverLevel(), Kind.PROPHECY_THREAD,
                        player.getEyePosition(), other.getEyePosition(), 1));
    }

    private static void releaseMimicry(Session session) {
        ServerPlayer player = session.player;
        ArmPosePayload.show(player, ArmPose.MIMIC_AWAKEN, 30);
        com.jayptucker.heroesevolved.mimicry.MimicryService.awaken(player);
        // The first thing it learns is the fight itself: their strength drains into you.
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
        PacketDistributor.sendToPlayer(session.player, new PowerIntroPayload(session.power, phase));
    }
    private static void finish(Session session) {
        ArmPosePayload.clear(session.player);
        SESSIONS.remove(session.player.getUUID());
        if (session.power.getPath().equals("radiation")) {
            endRadiation(session);
            caption(session, -1);
        }
        // A fight isn't over because the burst is: the power keeps fighting through them for a few seconds.
        if (session.peril == Danger.Peril.FIGHT && session.rescue == null && Surge.has(session.power.getPath()))
            Surge.begin(session.player, session.wardHere() ? session.ward : session.player, session.power);
    }
    public static void cancel(ServerPlayer player) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session != null && session.rescue != null && !session.rescued) session.rescue.stop();
        // Cut short (death, logout, the power taken away): the speedster's view comes home now.
        if (session != null && session.age > 0 && session.power.getPath().equals("superspeed")) SpeedRelay.cut(player);
        if (session != null && session.power.getPath().equals("radiation")) {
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
    }
}
