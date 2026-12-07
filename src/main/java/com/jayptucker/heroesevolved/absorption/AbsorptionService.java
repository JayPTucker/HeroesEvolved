package com.jayptucker.heroesevolved.absorption;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.mimicry.MimicGeometry;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.AbsorptionPayload;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Power Absorption (December 2026), Arthur Petrelli's gift: hold the first key on someone with a power, a hand reaching
 * for their heart, and after {@link #DRAW_TICKS} the power is drawn out of them and is yours. You hold one at a time;
 * its first four moves are on your other keys, at your own level ({@link MimicryService#echo(String,
 * com.jayptucker.heroesevolved.ability.AbilitySlot, int, MimicryService.EchoRefusal)} performs them, as an empath's
 * Echoes are performed). A person you took it from is left with nothing ({@link #taken}, which
 * {@link com.jayptucker.heroesevolved.dampener.Dampening#dampened} asks) until you let it go, take another, lose the
 * power, or they kill you for it. A creature's gift (a gifted mob, a gifted villager) is simply gone.
 *
 * <p>There is no consent: the draw takes {@link #DRAW_TICKS}, a blow to the absorber breaks it, walking out of
 * {@link #REACH} or behind a wall breaks it, and it obeys PvP. Nothing is taken from Sylar, from an empath or another
 * absorber, or from a power already dampened (a field, a round, the Shanti strain, one already taken); and nothing at all
 * while the Eclipse holds every power down.
 *
 * <p>Held things keep their {@code ServerPlayer} and tick on the server tick, so they run for game-test players.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class AbsorptionService {
    /** How near the person must stand, in blocks; a draw breaks a little further out. */
    public static final double REACH = 5, BREAK_REACH = 6.5;
    /** How long the key is held on someone before their power is yours. */
    public static final int DRAW_TICKS = 60;
    /** How long after taking one before another can be taken. */
    public static final int STEAL_COOLDOWN = 600;
    /** Stamina a second while drawing (the table's {@code drain} for the Absorb key wins). */
    public static final double DRAW_DRAIN = 6;
    public static final ResourceLocation ABSORB = id("power_absorption_absorb");
    /** The cooldown taking a power starts (the Absorb key's own is short: its tap is Sense). */
    public static final ResourceLocation STEAL = id("power_absorption_steal");

    /** A draw in progress: who, from whom, what, and since when. */
    private record Draw(ServerPlayer owner, LivingEntity target, MimicryService.Imprint imprint, long start) {}
    private static final Map<UUID, Draw> DRAWS = new HashMap<>();
    /** Victims taken from this session, so the one their power goes back to hears it (fake players are not listed). */
    private static final Map<UUID, ServerPlayer> VICTIMS = new HashMap<>();

    private AbsorptionService() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path); }

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    /** Whether {@code player} has Power Absorption awakened and usable (not while the Eclipse holds powers down). */
    public static boolean isAbsorber(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(e -> e.getKey().equals(ModAbilities.ABSORPTION_ID) && e.getValue().isUnlocked()).isPresent()
                && !EclipseService.arePowersSuppressed(player);
    }

    /** The power {@code player} holds as an absorber, or null (not an absorber, or holding nothing). */
    public static @Nullable ResourceLocation held(ServerPlayer player) {
        if (player.getServer() == null || !isAbsorber(player)) return null;
        Absorbed.Hold hold = Absorbed.get(player.getServer()).hold(player.getUUID());
        return hold == null ? null : hold.power();
    }

    /** What {@code player} holds, with whom it came from, or null. */
    public static @Nullable Absorbed.Hold hold(ServerPlayer player) {
        return player.getServer() == null ? null : Absorbed.get(player.getServer()).hold(player.getUUID());
    }

    /**
     * Whether {@code entity} is a person whose power someone holds now. Only while their power is still the one taken:
     * a power they woke since is theirs. Server side.
     */
    public static boolean taken(Entity entity) {
        if (!(entity instanceof ServerPlayer player) || player.getServer() == null) return false;
        Absorbed.Hold hold = Absorbed.get(player.getServer()).takenFrom(player.getUUID());
        return hold != null && PlayerAbilityService.getData(player).assignedPower()
                .filter(e -> e.getKey().equals(hold.power())).isPresent();
    }

    /** The name of whoever holds {@code victim}'s power, for the refusal line, or null. */
    public static @Nullable String takenBy(ServerPlayer victim) {
        if (!taken(victim)) return null;
        UUID holder = Absorbed.get(victim.getServer()).holder(victim.getUUID());
        ServerPlayer online = holder == null ? null : victim.getServer().getPlayerList().getPlayer(holder);
        return online != null ? online.getGameProfile().getName() : "someone";
    }

    /** Whether {@code player} is drawing someone's power out now. */
    public static boolean drawing(ServerPlayer player) { return DRAWS.containsKey(player.getUUID()); }

    // ------------------------------------------------------------------
    // Choosing someone
    // ------------------------------------------------------------------

    /**
     * The person, gifted creature or Sylar under the absorber's crosshair within reach, or null. A creature with no power
     * (a cow, a plain villager) isn't aimed at, so the key senses instead.
     */
    public static @Nullable LivingEntity target(ServerPlayer player) {
        return com.jayptucker.heroesevolved.ability.Targeting.livingEntityInRange(player, REACH,
                net.minecraft.world.level.ClipContext.Fluid.NONE, e -> e != player && e.isAlive()
                        && (e instanceof net.minecraft.world.entity.player.Player
                            || e instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity
                            || GiftedMobs.isGifted(e)
                            || e instanceof AbstractVillager villager && GiftedVillagers.gift(villager) != null));
    }

    /** Why {@code target}'s power can't be drawn now, or null when it can. */
    public static @Nullable Component refusal(ServerPlayer player, LivingEntity target) {
        if (target instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity)
            return Component.translatable("absorption.heroesevolved.not_sylar");
        if (target instanceof ServerPlayer other) {
            if (other.isCreative() || other.isSpectator()) return Component.translatable("absorption.heroesevolved.nothing", target.getDisplayName());
            // The one question every power asks before it touches a player (PvP, friendly fire, a hero team).
            if (com.jayptucker.heroesevolved.team.Allies.shielded(player, other))
                return Component.translatable("absorption.heroesevolved.ally", other.getDisplayName());
            if (com.jayptucker.heroesevolved.team.Allies.spares(player, other))
                return Component.translatable("absorption.heroesevolved.no_pvp", other.getDisplayName());
            if (PlayerAbilityService.getData(other).assignedPower().filter(e -> e.getValue().isUnlocked()
                    && (e.getKey().equals(ModAbilities.MIMICRY_ID) || e.getKey().equals(ModAbilities.ABSORPTION_ID))).isPresent())
                return Component.translatable("absorption.heroesevolved.slips", other.getDisplayName());
        }
        if (com.jayptucker.heroesevolved.dampener.Dampening.dampened(target))
            return Component.translatable("absorption.heroesevolved.quiet", target.getDisplayName());
        MimicryService.Imprint imprint = imprint(player, target);
        if (imprint == null) return Component.translatable("absorption.heroesevolved.nothing", target.getDisplayName());
        if (CooldownService.isOnCooldown(player, STEAL)) {
            long seconds = (CooldownService.getRemainingTicks(player, STEAL) + 19) / 20;
            return Component.translatable("absorption.heroesevolved.too_soon", seconds);
        }
        return null;
    }

    /**
     * What can be drawn out of {@code target}: Mimicry's own answer to "who has a power" ({@link MimicryService#imprintOf}),
     * less Sylar's, and less a villager's meltdown (its radiation is a storm, not a gift).
     */
    private static @Nullable MimicryService.Imprint imprint(ServerPlayer player, LivingEntity target) {
        MimicryService.Imprint imprint = MimicryService.imprintOf(player, target);
        if (imprint == null || "sylar".equals(imprint.kind())) return null;
        if (target instanceof AbstractVillager villager && !imprint.power().equals(GiftedVillagers.gift(villager))) return null;
        return imprint;
    }

    // ------------------------------------------------------------------
    // The draw
    // ------------------------------------------------------------------

    /** Starts drawing {@code target}'s power; false (with the reason said) when it can't be. */
    public static boolean begin(ServerPlayer player, LivingEntity target) {
        Component no = refusal(player, target);
        if (no != null) {
            PowerFeedback.explain(player, no);
            return false;
        }
        MimicryService.Imprint imprint = imprint(player, target);
        DRAWS.put(player.getUUID(), new Draw(player, target, imprint, player.serverLevel().getGameTime()));
        ArmPosePayload.show(player, ArmPose.MIMIC_ABSORB, 14);
        thread(player, target, imprint.power());
        sound(player, target.position(), SoundEvents.SCULK_CATALYST_BLOOM, 1F, .6F);
        sound(player, player.position(), SoundEvents.WARDEN_HEARTBEAT, .8F, .8F);
        if (target instanceof ServerPlayer victim)
            victim.sendSystemMessage(Component.translatable("absorption.heroesevolved.warned", player.getDisplayName(),
                    MimicryService.name(imprint.power())).withStyle(ChatFormatting.DARK_RED));
        player.displayClientMessage(Component.translatable("absorption.heroesevolved.drawing", MimicryService.name(imprint.power()),
                target.getDisplayName()), true);
        return true;
    }

    /**
     * What a finished draw does, without its three seconds: the same refusals, then the power is taken. For tests and
     * previews; play always goes through {@link #begin}.
     */
    public static boolean takeAtOnce(ServerPlayer player, LivingEntity target) {
        Component no = refusal(player, target);
        if (no != null) {
            PowerFeedback.explain(player, no);
            return false;
        }
        take(new Draw(player, target, imprint(player, target), player.serverLevel().getGameTime()));
        return true;
    }

    /** The key let go: a draw not yet finished stops. */
    public static void release(ServerPlayer player) {
        if (DRAWS.remove(player.getUUID()) != null) {
            ArmPosePayload.clearIf(player, ArmPose.MIMIC_ABSORB);
            player.displayClientMessage(Component.translatable("absorption.heroesevolved.let_slip"), true);
        }
    }

    private static void broken(Draw draw, String why) {
        DRAWS.remove(draw.owner.getUUID());
        ArmPosePayload.clearIf(draw.owner, ArmPose.MIMIC_ABSORB);
        draw.owner.displayClientMessage(Component.translatable("absorption.heroesevolved." + why, draw.target.getDisplayName()), true);
        sound(draw.owner, draw.owner.position(), SoundEvents.SCULK_SHRIEKER_BREAK, .8F, 1.4F);
        if (draw.target instanceof ServerPlayer victim)
            victim.displayClientMessage(Component.translatable("absorption.heroesevolved.escaped").withStyle(ChatFormatting.GRAY), true);
    }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) {
        for (Draw draw : List.copyOf(DRAWS.values())) tick(draw);
    }

    private static void tick(Draw draw) {
        ServerPlayer owner = draw.owner;
        LivingEntity target = draw.target;
        if (owner.isRemoved() || !owner.isAlive() || !isAbsorber(owner) || !PowerRules.canAct(owner)) {
            DRAWS.remove(owner.getUUID());
            ArmPosePayload.clearIf(owner, ArmPose.MIMIC_ABSORB);
            return;
        }
        if (target.isRemoved() || !target.isAlive() || target.level() != owner.level()) { broken(draw, "slipped"); return; }
        if (target.distanceTo(owner) > BREAK_REACH || !owner.hasLineOfSight(target)) { broken(draw, "slipped"); return; }
        if (imprint(owner, target) == null || com.jayptucker.heroesevolved.dampener.Dampening.dampened(target)) { broken(draw, "slipped"); return; }
        if (!com.jayptucker.heroesevolved.energy.OverexertionService.drain(owner, PowerBalance.scaledDrain(ABSORB.getPath(), DRAW_DRAIN) / 20D)) {
            PlayerEnergyService.refused(owner);
            broken(draw, "spent");
            return;
        }
        long age = owner.serverLevel().getGameTime() - draw.start;
        // Held in place by the pull: slow enough that walking away takes a while, never rooted.
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 1, false, false, true));
        if (age % 10 == 0) ArmPosePayload.show(owner, ArmPose.MIMIC_ABSORB, 14);
        if (age > 0 && age % 20 == 0) {
            thread(owner, target, draw.imprint.power());
            sound(owner, target.position(), SoundEvents.SCULK_CATALYST_BLOOM, .8F, .6F + age / 120F);
        }
        if (age >= DRAW_TICKS) take(draw);
    }

    /** A blow landing on the absorber tears the thread loose. */
    @SubscribeEvent public static void hurt(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0 || !(event.getEntity() instanceof ServerPlayer player)) return;
        Draw draw = DRAWS.get(player.getUUID());
        if (draw != null) broken(draw, "torn");
    }

    /** The power coming out of their chest into the absorber's heart, in its own colour. */
    private static void thread(ServerPlayer owner, LivingEntity target, ResourceLocation power) {
        SetPiecePayload.sendSeeded(owner.serverLevel(), Piece.MIMIC_ABSORB, MimicGeometry.chest(target, 1), MimicGeometry.heart(owner, 1),
                1, owner, 0, MimicColors.color(power.getPath()));
    }

    // ------------------------------------------------------------------
    // Taking and giving back
    // ------------------------------------------------------------------

    private static void take(Draw draw) {
        DRAWS.remove(draw.owner.getUUID());
        ServerPlayer owner = draw.owner;
        MinecraftServer server = owner.getServer();
        if (server == null) return;
        Absorbed data = Absorbed.get(server);
        // One at a time: the last one goes back where it came from.
        if (data.hold(owner.getUUID()) != null) letGo(owner, "returned_for_new");
        ResourceLocation power = draw.imprint.power();
        LivingEntity target = draw.target;
        boolean person = target instanceof ServerPlayer;
        data.put(owner.getUUID(), new Absorbed.Hold(power, target.getUUID(), draw.imprint.name(), person));
        if (target instanceof ServerPlayer victim) {
            VICTIMS.put(victim.getUUID(), victim);
            MimicryService.forget(victim);
            com.jayptucker.heroesevolved.skills.SkillActionService.forget(victim);
            PlayerPowerSyncService.sync(victim);
            victim.sendSystemMessage(Component.translatable("absorption.heroesevolved.taken_from_you", owner.getDisplayName(),
                    MimicryService.name(power)).withStyle(ChatFormatting.DARK_RED));
            victim.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1F, .5F);
        } else {
            if (target instanceof Mob mob && GiftedMobs.isGifted(mob)) GiftedMobs.cleanse(mob);
            if (target instanceof AbstractVillager villager) GiftedVillagers.give(villager, null);
        }
        MimicryService.forget(owner);
        CooldownService.startCooldown(owner, STEAL, STEAL_COOLDOWN);
        ArmPosePayload.show(owner, ArmPose.MIMIC_SHIFT, 14);
        Vec3 heart = MimicGeometry.heart(owner, 1);
        SetPiecePayload.sendSeeded(owner.serverLevel(), Piece.MIMIC_OVERCHARGE, heart, heart, MimicColors.index(power.getPath()), owner, 0, 0);
        sound(owner, owner.position(), SoundEvents.BEACON_POWER_SELECT, 1F, .7F);
        sound(owner, owner.position(), SoundEvents.SCULK_SHRIEKER_SHRIEK, .35F, 1.6F);
        owner.sendSystemMessage(Component.translatable("absorption.heroesevolved.took", MimicryService.name(power), draw.imprint.name())
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        sync(owner);
    }

    /**
     * Gives back what {@code owner} holds: a person has their power again (online or not); a creature's gift is gone.
     * {@code why} names the line the absorber hears ({@code let_go}, {@code returned_for_new}, {@code reclaimed},
     * {@code lost_power}). False when nothing was held.
     */
    public static boolean letGo(ServerPlayer owner, String why) {
        MinecraftServer server = owner.getServer();
        if (server == null) return false;
        Absorbed.Hold hold = Absorbed.get(server).remove(owner.getUUID());
        if (hold == null) return false;
        MimicryService.forget(owner);
        Component power = MimicryService.name(hold.power());
        if (hold.person()) {
            ServerPlayer victim = server.getPlayerList().getPlayer(hold.from());
            if (victim == null) victim = VICTIMS.get(hold.from());
            VICTIMS.remove(hold.from());
            if (victim != null && !victim.isRemoved()) {
                victim.sendSystemMessage(Component.translatable("reclaimed".equals(why) ? "absorption.heroesevolved.you_reclaimed"
                        : "absorption.heroesevolved.came_back", power, owner.getDisplayName()).withStyle(ChatFormatting.GREEN));
                victim.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1F, 1.2F);
                PlayerPowerSyncService.sync(victim);
            }
            owner.sendSystemMessage(Component.translatable("absorption.heroesevolved." + why, power, hold.name()).withStyle(ChatFormatting.GRAY));
        } else {
            owner.sendSystemMessage(Component.translatable("absorption.heroesevolved.faded", power).withStyle(ChatFormatting.GRAY));
        }
        Vec3 heart = MimicGeometry.heart(owner, 1);
        SetPiecePayload.sendSeeded(owner.serverLevel(), Piece.MIMIC_ABSORB, heart, heart.add(owner.getLookAngle().scale(4)), 1, owner, 0,
                MimicColors.color(hold.power().getPath()));
        sound(owner, owner.position(), SoundEvents.BEACON_DEACTIVATE, .8F, 1.3F);
        sync(owner);
        return true;
    }

    /**
     * Gives {@code victim} their power back from whoever holds it, online or not (admin). False when nobody holds it.
     */
    public static boolean returnTo(ServerPlayer victim) {
        MinecraftServer server = victim.getServer();
        if (server == null) return false;
        Absorbed data = Absorbed.get(server);
        UUID holder = data.holder(victim.getUUID());
        if (holder == null) return false;
        ServerPlayer online = server.getPlayerList().getPlayer(holder);
        VICTIMS.put(victim.getUUID(), victim);
        if (online != null) return letGo(online, "let_go");
        data.remove(holder);
        VICTIMS.remove(victim.getUUID());
        victim.sendSystemMessage(Component.translatable("absorption.heroesevolved.came_back", MimicryService.name(
                PlayerAbilityService.getData(victim).assignedPower().map(java.util.Map.Entry::getKey).orElse(ModAbilities.ABSORPTION_ID)),
                Component.literal("Its holder")).withStyle(ChatFormatting.GREEN));
        PlayerPowerSyncService.sync(victim);
        return true;
    }

    /** The absorber lost Power Absorption itself: whatever it held goes back. */
    public static void revoked(ServerPlayer owner) {
        DRAWS.remove(owner.getUUID());
        letGo(owner, "lost_power");
    }

    /** Killed by the one they took it from: it goes back to them. Killed by anyone else, it stays. */
    @SubscribeEvent public static void death(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer owner)) return;
        DRAWS.remove(owner.getUUID());
        Absorbed.Hold hold = hold(owner);
        if (hold == null || !hold.person()) return;
        if (event.getSource().getEntity() instanceof ServerPlayer killer && killer.getUUID().equals(hold.from())) {
            VICTIMS.put(killer.getUUID(), killer);
            letGo(owner, "reclaimed");
        }
    }

    /** The client learns what it holds (its rings, the keys' names come with the power sync). */
    public static void sync(ServerPlayer player) {
        PlayerPowerSyncService.sync(player);
        if (player.connection == null) return;
        Absorbed.Hold hold = hold(player);
        PacketDistributor.sendToPlayer(player, new AbsorptionPayload(hold == null ? "" : hold.power().getPath(), hold == null ? "" : hold.name()));
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) DRAWS.remove(player.getUUID());
    }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        DRAWS.clear();
        VICTIMS.clear();
    }

    /** A line for the admin console: what this player holds, or whose hand theirs is in. */
    public static String describe(ServerPlayer player) {
        Absorbed.Hold hold = hold(player);
        if (hold != null) return "Absorption: holds " + hold.power().getPath() + " (from " + hold.name() + ").";
        if (taken(player)) return "Absorption: their power is held by " + takenBy(player) + ".";
        return "Absorption: nothing held.";
    }

    private static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) {
        p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }
}
