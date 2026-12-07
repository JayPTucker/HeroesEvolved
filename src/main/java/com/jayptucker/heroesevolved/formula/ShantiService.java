package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.progression.PlayerProgressionData;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.EffectCure;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/**
 * The Shanti strain: a brewed virus that sickens powers. It is caught from a thrown vial ({@link ShantiVialItem}) or
 * from someone who carries it, and it stays in the blood through death until the cure ({@link ShantiCureItem}).
 *
 * <p>In a body with a power it worsens with play time: a fever first (the stamina bar looks corrupt and recovers
 * slowly), then strain (the eyes blur and double, the bar shrinks), then silence (the power won't answer:
 * {@code Dampening.dampened} asks {@link #silenced}), and at last, untreated, the power burns out for good. A lost power
 * is freed for someone else, and the body's Power Level, mastery, skill tree, class and ranks for it are gone. Cured
 * before then, everything comes back as it was. A Regeneration owner's body fights it, so it worsens at half speed.
 *
 * <p>A body with no power only carries it (a cough, no harm) and clears it on its own after a while. Every infected body,
 * player or villager or gifted mob, can pass it to the people near it. The state lives in an attachment
 * ({@link ShantiInfection}); the {@link #EFFECT} shows it (its amplifier is the stage) and is what clients read.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ShantiService {
    /** How often bodies worsen and show it, and how often they may pass it on, in ticks. */
    public static final int CHECK_EVERY = 20, SPREAD_EVERY = 100;
    /** How close someone must stand to catch it, and how far a thrown vial's splash reaches, in blocks. */
    public static final double SPREAD_RADIUS = 3, SPLASH_RADIUS = 2.5;
    /** The strain's colour: a dark bruise. Its splash, its effect and its vial share it. */
    public static final int COLOR = 0x3B2147;
    /** Stamina while strained: the bar's size and recovery are cut to these. */
    public static final double FEVER_RECOVERY = 0.75, STRAIN_RECOVERY = 0.5, STRAIN_MAXIMUM = 0.7;

    /** Every loaded infected body, so the strain can run in villagers and players alike. */
    private static final Set<LivingEntity> SICK = Collections.newSetFromMap(new WeakHashMap<>());

    private ShantiService() {}

    /** How far along it is. A carrier has no power for it to take. */
    public enum Stage { NONE, CARRIER, FEVER, STRAIN, SILENCED }

    // ------------------------------------------------------------------
    // Questions
    // ------------------------------------------------------------------

    public static ShantiInfection state(LivingEntity body) {
        return body.hasData(ModDataAttachments.SHANTI) ? body.getData(ModDataAttachments.SHANTI) : ShantiInfection.NONE;
    }

    public static boolean infected(LivingEntity body) { return state(body).infected(); }

    /** True if a cure still protects {@code body}. */
    public static boolean immune(LivingEntity body) {
        return body.level() instanceof ServerLevel level && Days.clock(level) < state(body).immuneUntil();
    }

    /** A body the strain can take a power from: a player with any power (awake or not), or a gifted creature. */
    public static boolean powered(LivingEntity body) {
        if (body instanceof ServerPlayer player) return PlayerAbilityService.getData(player).assignedPower().isPresent();
        return GiftedMobs.powerOf(body) != null;
    }

    public static Stage stage(LivingEntity body) {
        ShantiInfection state = state(body);
        if (!state.infected()) return Stage.NONE;
        if (!powered(body)) return Stage.CARRIER;
        return stageAt(state.ticks());
    }

    /** The stage a powered body is at after {@code ticks} of infection. */
    public static Stage stageAt(int ticks) {
        if (ticks >= silenceTicks()) return Stage.SILENCED;
        if (ticks >= strainTicks()) return Stage.STRAIN;
        return Stage.FEVER;
    }

    /**
     * The question {@code Dampening.dampened} asks: has the strain silenced this body's power? Read from the effect, so
     * the server and the body's own client agree.
     */
    public static boolean silenced(Entity entity) {
        if (!(entity instanceof LivingEntity body)) return false;
        MobEffectInstance effect = body.getEffect(ModItems.SHANTI);
        return effect != null && effect.getAmplifier() >= 2;
    }

    /** The stage a client sees in its own effect: 0 none, 1 fever (or carrier), 2 strain, 3 silenced. */
    public static int shown(LivingEntity body) {
        MobEffectInstance effect = body.getEffect(ModItems.SHANTI);
        return effect == null ? 0 : Math.min(3, effect.getAmplifier() + 1);
    }

    /** Stamina recovery while sick (1 when well). */
    public static double recovery(ServerPlayer player) {
        return switch (stage(player)) {
            case FEVER -> FEVER_RECOVERY;
            case STRAIN, SILENCED -> STRAIN_RECOVERY;
            default -> 1;
        };
    }

    /** The stamina bar's size while sick (1 when well). */
    public static double maximum(ServerPlayer player) {
        Stage stage = stage(player);
        return stage == Stage.STRAIN || stage == Stage.SILENCED ? STRAIN_MAXIMUM : 1;
    }

    public static int strainTicks() { return minutes(COMMON.shantiStrainMinutes.get()); }
    public static int silenceTicks() { return Math.max(strainTicks() + 1, minutes(COMMON.shantiSilenceMinutes.get())); }
    public static int lossTicks() { return Math.max(silenceTicks() + 1, minutes(COMMON.shantiLossMinutes.get())); }
    public static int carrierTicks() { return minutes(COMMON.shantiCarrierMinutes.get()); }
    private static int minutes(double minutes) { return (int) Math.round(minutes * 1200); }

    /** Who can catch it: players (not creative or spectating), villagers and gifted creatures; not the immune. */
    public static boolean susceptible(LivingEntity body) {
        if (!body.isAlive() || infected(body) || immune(body)) return false;
        if (body instanceof ServerPlayer player) return !player.isCreative() && !player.isSpectator();
        return body instanceof Villager || GiftedMobs.isGifted(body);
    }

    // ------------------------------------------------------------------
    // Catching and curing
    // ------------------------------------------------------------------

    /** {@code body} catches the strain (from {@code from}, if anyone). False if it couldn't. */
    public static boolean infect(LivingEntity body, @Nullable Entity from) {
        if (!COMMON.shantiEnabled.get() || !susceptible(body)) return false;
        body.setData(ModDataAttachments.SHANTI, state(body).caught());
        SICK.add(body);
        mirror(body, stage(body));
        if (body instanceof ServerPlayer player) {
            player.sendSystemMessage(Component.translatable(powered(player) ? "shanti.heroesevolved.caught" : "shanti.heroesevolved.caught_carrier")
                    .withStyle(ChatFormatting.DARK_PURPLE));
            player.playNotifySound(SoundEvents.WITCH_DRINK, SoundSource.PLAYERS, 0.6F, 0.6F);
        }
        return true;
    }

    /**
     * The cure: the strain leaves {@code body} and can't take hold again for a while. A silenced power answers again
     * at once, as it was. Returns whether there was anything to cure; the protection is given either way.
     */
    public static boolean cure(LivingEntity body) {
        boolean was = infected(body);
        long until = body.level() instanceof ServerLevel level
                ? Days.clock(level) + Math.round(COMMON.shantiImmunityDays.get() * Days.DAY) : -1;
        body.setData(ModDataAttachments.SHANTI, state(body).cleared(until));
        body.removeEffect(ModItems.SHANTI);
        SICK.remove(body);
        if (body instanceof ServerPlayer player) {
            player.sendSystemMessage(Component.translatable(was ? "shanti.heroesevolved.cured" : "shanti.heroesevolved.protected")
                    .withStyle(ChatFormatting.GREEN));
            player.playNotifySound(SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.6F, 1.4F);
        }
        return was;
    }

    /** It leaves on its own (a carrier) or with the power it burned out: no protection after. */
    private static void clear(LivingEntity body) {
        body.setData(ModDataAttachments.SHANTI, state(body).cleared(state(body).immuneUntil()));
        body.removeEffect(ModItems.SHANTI);
        SICK.remove(body);
    }

    /** A thrown vial bursts at {@code at}: everyone close enough catches it. Returns how many did. */
    public static int splash(ServerLevel level, Vec3 at, @Nullable Entity owner) {
        level.levelEvent(2002, net.minecraft.core.BlockPos.containing(at), COLOR);
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.2, at.z, 14, 0.6, 0.2, 0.6, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 1F, 0.7F);
        int caught = 0;
        for (LivingEntity body : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SPLASH_RADIUS + 1),
                body -> body.distanceToSqr(at) <= (SPLASH_RADIUS + 1) * (SPLASH_RADIUS + 1))) {
            if (!mayStrike(owner, body)) continue;
            if (infect(body, owner)) caught++;
        }
        return caught;
    }

    /** A thrown vial obeys PvP: it splashes other players only where the thrower could hurt them. */
    private static boolean mayStrike(@Nullable Entity owner, LivingEntity body) {
        if (!(owner instanceof ServerPlayer thrower) || !(body instanceof ServerPlayer other) || other == thrower) return true;
        return thrower.getServer() != null && thrower.getServer().isPvpAllowed() && thrower.canHarmPlayer(other);
    }

    // ------------------------------------------------------------------
    // Getting worse
    // ------------------------------------------------------------------

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity body && infected(body)) SICK.add(body);
    }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { SICK.clear(); }

    public static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        if (now % CHECK_EVERY != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) if (infected(player)) SICK.add(player);
        if (SICK.isEmpty()) return;
        boolean spread = now % SPREAD_EVERY == 0;
        for (LivingEntity body : List.copyOf(SICK)) {
            if (body.getServer() != server) continue;
            if (body.isRemoved() || !infected(body)) { SICK.remove(body); continue; }
            if (!body.isAlive()) continue;
            advance(body, CHECK_EVERY);
            if (spread && infected(body)) spread(body);
        }
    }

    /**
     * {@code ticks} of play pass for an infected body: it worsens (at half speed in a regenerating body), says so as it
     * crosses into each stage, and at the end clears (a carrier) or burns its power out. Public for tests and admins.
     */
    public static void advance(LivingEntity body, int ticks) {
        ShantiInfection state = state(body);
        if (!state.infected()) return;
        if (body instanceof ServerPlayer player && (player.isCreative() || player.isSpectator())) { mirror(body, stage(body)); return; }
        boolean powered = powered(body);
        int by = ModAbilities.REGENERATION_ID.equals(GiftedMobs.powerOf(body)) ? Math.max(1, ticks / 2) : ticks;
        Stage before = powered ? stageAt(state.ticks()) : Stage.CARRIER;
        ShantiInfection next = state.worse(by);
        body.setData(ModDataAttachments.SHANTI, next);
        if (!powered) {
            if (next.ticks() >= carrierTicks()) {
                clear(body);
                if (body instanceof ServerPlayer player)
                    player.sendSystemMessage(Component.translatable("shanti.heroesevolved.passed").withStyle(ChatFormatting.GRAY));
                return;
            }
        } else if (next.ticks() >= lossTicks() && COMMON.shantiTakesPowers.get()) {
            lose(body);
            return;
        }
        Stage after = stage(body);
        mirror(body, after);
        if (after != before && body instanceof ServerPlayer player) {
            if (after == Stage.STRAIN) player.sendSystemMessage(Component.translatable("shanti.heroesevolved.strain").withStyle(ChatFormatting.DARK_PURPLE));
            if (after == Stage.SILENCED) {
                player.sendSystemMessage(Component.translatable("shanti.heroesevolved.silenced").withStyle(ChatFormatting.DARK_PURPLE));
                player.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8F, 0.5F);
            }
        }
        symptoms(body, after);
    }

    /** Jumps an infected body to the start of its next stage (admins, previews). Returns the stage it is now at. */
    public static Stage worsen(LivingEntity body) {
        ShantiInfection state = state(body);
        if (!state.infected()) return Stage.NONE;
        int target = !powered(body) ? carrierTicks()
                : switch (stageAt(state.ticks())) {
                    case FEVER -> strainTicks();
                    case STRAIN -> silenceTicks();
                    default -> lossTicks();
                };
        advance(body, Math.max(1, target - state.ticks()) * (ModAbilities.REGENERATION_ID.equals(GiftedMobs.powerOf(body)) ? 2 : 1));
        return stage(body);
    }

    /** One chance for each susceptible body within reach to catch it from {@code body}. Returns how many did. */
    public static int spread(LivingEntity body) {
        double chance = COMMON.shantiSpreadChance.get();
        if (chance <= 0 || !(body.level() instanceof ServerLevel level)) return 0;
        int caught = 0;
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(SPREAD_RADIUS),
                near -> near != body && near.distanceToSqr(body) <= SPREAD_RADIUS * SPREAD_RADIUS && susceptible(near))) {
            if (body.getRandom().nextDouble() < chance && infect(near, body)) caught++;
        }
        return caught;
    }

    /** The effect mirrors the stage: never washed out by milk, put back after death, read by the body's client. */
    private static void mirror(LivingEntity body, Stage stage) {
        int amplifier = switch (stage) {
            case STRAIN -> 1;
            case SILENCED -> 2;
            default -> 0;
        };
        MobEffectInstance now = body.getEffect(ModItems.SHANTI);
        if (now != null && now.getAmplifier() == amplifier && now.isInfiniteDuration()) return;
        if (now != null) body.removeEffect(ModItems.SHANTI);
        body.addEffect(new MobEffectInstance(ModItems.SHANTI, MobEffectInstance.INFINITE_DURATION, amplifier, false, false, true));
    }

    /** A cough now and then: a dark breath others can see, more often as it worsens. */
    private static void symptoms(LivingEntity body, Stage stage) {
        if (!(body.level() instanceof ServerLevel level)) return;
        int odds = stage == Stage.STRAIN || stage == Stage.SILENCED ? 3 : 7;
        if (body.getRandom().nextInt(odds) != 0) return;
        Vec3 mouth = body.getEyePosition().add(body.getLookAngle().scale(0.35)).subtract(0, 0.15, 0);
        level.sendParticles(ParticleTypes.SNEEZE, mouth.x, mouth.y, mouth.z, 4, 0.05, 0.05, 0.05, 0.02);
        level.sendParticles(ParticleTypes.SQUID_INK, mouth.x, mouth.y, mouth.z, 1, 0.05, 0.05, 0.05, 0.005);
        level.playSound(null, body.getX(), body.getY(), body.getZ(),
                body instanceof AbstractVillager ? SoundEvents.VILLAGER_HURT : SoundEvents.PLAYER_HURT_FREEZE,
                body instanceof ServerPlayer ? SoundSource.PLAYERS : SoundSource.NEUTRAL, 0.25F, 0.55F);
    }

    // ------------------------------------------------------------------
    // Losing it
    // ------------------------------------------------------------------

    /**
     * Untreated, the strain burns the power out. A player's power is freed for someone else, and their Power Level,
     * mastery, skill tree, class and ranks for it are gone; a gifted creature's gift is simply gone. The strain goes
     * with it (no protection after).
     */
    private static void lose(LivingEntity body) {
        clear(body);
        if (body instanceof ServerPlayer player) {
            ResourceLocation power = PlayerAbilityService.getData(player).assignedPower().map(Map.Entry::getKey).orElse(null);
            if (power == null) return;
            MinecraftServer server = player.getServer();
            boolean owner = server != null && PowerOwnershipSavedData.get(server).owner(power).filter(player.getUUID()::equals).isPresent();
            SkillTreeService.reset(player, power, false);
            player.setData(ModDataAttachments.PLAYER_PROGRESSION, PlayerProgressionData.empty());
            player.setData(ModDataAttachments.POWER_JOURNEY, player.getData(ModDataAttachments.POWER_JOURNEY).forget(power.getPath()));
            PlayerAbilityService.removeAssignedAbility(player);
            if (owner) PowerOwnershipSavedData.get(server).release(power);
            SkillTreeService.sync(player);
            player.sendSystemMessage(Component.translatable("shanti.heroesevolved.lost",
                    Component.translatable("ability." + power.getNamespace() + "." + power.getPath())).withStyle(ChatFormatting.DARK_RED));
            player.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1F, 0.4F);
            player.playNotifySound(SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.7F, 0.5F);
            return;
        }
        if (body instanceof Mob mob && GiftedMobs.isGifted(mob)) GiftedMobs.cleanse(mob);
        if (body instanceof AbstractVillager villager) GiftedVillagers.give(villager, null);
        if (body.level() instanceof ServerLevel level)
            level.sendParticles(ParticleTypes.SQUID_INK, body.getX(), body.getY() + 1, body.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
    }

    /** A line for the admin console: where the strain stands in {@code body}. */
    public static String describe(LivingEntity body) {
        ShantiInfection state = state(body);
        if (!state.infected()) {
            if (!immune(body) || !(body.level() instanceof ServerLevel level)) return "Shanti strain: none.";
            return String.format("Shanti strain: none (the cure protects them for %.1f more days).",
                    (state.immuneUntil() - Days.clock(level)) / (double) Days.DAY);
        }
        double in = state.ticks() / 1200D;
        Stage stage = stage(body);
        if (stage == Stage.CARRIER)
            return String.format("Shanti strain: carrying it, no power to take (%.1f min in; clears at %.0f).", in, carrierTicks() / 1200D);
        return String.format("Shanti strain: %s, %.1f min in (strain at %.0f, silence at %.0f, %s at %.0f min of play).",
                stage.name().toLowerCase(java.util.Locale.ROOT), in, strainTicks() / 1200D, silenceTicks() / 1200D,
                COMMON.shantiTakesPowers.get() ? "lost" : "nothing more", lossTicks() / 1200D);
    }

    // ------------------------------------------------------------------

    /** The strain's effect: its amplifier is the stage. Milk doesn't wash it out; only the cure does. */
    public static final class Effect extends MobEffect {
        public Effect() { super(MobEffectCategory.HARMFUL, COLOR); }

        @Override public void fillEffectCures(Set<EffectCure> cures, MobEffectInstance instance) {}
    }
}
