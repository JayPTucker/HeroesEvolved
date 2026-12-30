package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.DensityPayload;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the ground does to a body, and what a geokinetic's own body does on it. The moves are {@link GeoMoves}'s and the holes are
 * {@link Pits}'s; this is what both of them stand on:
 * <ul>
 *   <li><b>Being held.</b> One hold for everything ({@link Embedded}): a hole ({@link #lower}), a shackle ({@link #embed}), a friend
 *   hidden under a lid ({@link #hide}) or their own feet after Broken Ground ({@link #feet}). A body is let down into the ground and kept
 *   there; it can still hit back, and whatever hits it lands half as hard again.</li>
 *   <li><b>Planted</b> ({@link #root}): still on earth for two seconds, and stone closes over their boots. They hit a quarter harder and
 *   nothing shoves them until they leave the ground.</li>
 *   <li><b>Tunnel</b> ({@link #sink}, {@link #dive}, {@link #surface}): through the ground on their Breath.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class DensityService {
    public static final int BREATH = 100;
    /** Stone plates' skin while braced (Stone Skin, Stone Fortress). */
    private static final ResourceLocation BRACED = id("density_dial");
    public static final ResourceLocation SUNK = id("density_sunk");
    private static final ResourceLocation SUNK_SLOW = id("density_sunk_slow");
    private static final ResourceLocation PINNED = id("density_pinned");

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path); }

    private static final class State {
        final ServerPlayer player;
        int sentRoot = Integer.MIN_VALUE, sentBreath = Integer.MIN_VALUE;
        /** Stone plates hold the bender until this tick (Stone Skin, Stone Fortress); whether their skin is on. */
        long bracedUntil = -1000;
        boolean braceOn;
        Vec3 last;
        boolean sunk;
        /** Off the ground since then, and whether the knockback they don't take is on. */
        int air;
        boolean plantedOn;
        float breath = BREATH, root;
        Vec3 sunkSafe;
        double earthBank;
        State(ServerPlayer player) { this.player = player; last = player.position(); }
    }

    /** An enemy held in the ground. */
    private static final class Embedded {
        final LivingEntity target;
        final Entity owner;
        Vec3 at;
        double depth;
        long until;
        final boolean entombed;
        /** Ticks added to the hold so far. */
        int extended;
        /** The hole they are in, if that is what has them; there is no struggling out of one, nor out of a {@code fixed} hold. */
        Pits.Pit pit;
        boolean fixed, hidden;
        Embedded(LivingEntity target, Entity owner, Vec3 at, double depth, long until, boolean entombed) {
            this.target = target; this.owner = owner; this.at = at; this.depth = depth; this.until = until; this.entombed = entombed;
        }
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<UUID, Embedded> EMBEDDED = new HashMap<>();
    /** A body that cannot heal until this tick (Sylar's and the gifted mobs' Reach Through still use it). */
    private static final Map<UUID, Long> SEALED = new HashMap<>();

    private DensityService() {}

    private static long now(MinecraftServer server) { return server.overworld().getGameTime(); }
    private static long now(Entity e) { return now(e.getServer()); }

    /** True for an earthbender, and for an empath borrowing Geokinesis (whose rocks and earthworks must outlive the press). */
    public static boolean isOwner(ServerPlayer player) {
        return (PlayerAbilityService.getData(player).assignedPower()
                .filter(e -> e.getKey().equals(ModAbilities.PHASING_ID) && e.getValue().isUnlocked()).isPresent()
                || com.jayptucker.heroesevolved.mimicry.MimicryService.isBorrowingDensity(player))
                && !EclipseService.arePowersSuppressed(player);
    }

    private static State state(ServerPlayer p) { return STATES.computeIfAbsent(p.getUUID(), id -> new State(p)); }

    /** True while stone plates hold a bender (Stone Skin, Stone Fortress): stone-hard skin, and nothing knocks them back. */
    public static boolean braced(Entity e) {
        State s = STATES.get(e.getUUID());
        return s != null && s.braceOn && e.getServer() != null && s.bracedUntil > now(e);
    }
    /** Planted: stone over their boots. */
    public static boolean fullRoot(Entity e) { return root(e) >= .999F; }
    /** Too heavy for anything to lift: braced, or standing on the ground at a full Root (a Supercell passes them by). */
    public static boolean anchored(Entity e) { return braced(e) || e.onGround() && fullRoot(e); }

    /** How near they are to being Planted, 0 to 1 (at 1 they are). */
    public static float root(Entity e) { State s = STATES.get(e.getUUID()); return s == null ? 0 : s.root; }
    /** Plants them at once. */
    public static void fillRoot(ServerPlayer p) { state(p).root = 1; }
    /** What everything of theirs is multiplied by: a quarter more while they are Planted. */
    public static float rooted(Entity e) { return fullRoot(e) ? GeoGeometry.PLANTED : 1; }

    /** The earth under a bender's feet (metal too, with Metalbending), or null. */
    public static BlockState footing(ServerPlayer p) {
        return EarthGeometry.footing(p, SkillTreeService.has(p, GeoNodes.METAL));
    }

    /** True on both sides while a body travels under the ground (a synced, zero-strength attribute marker). */
    public static boolean sunk(Player player) {
        AttributeInstance gravity = player.getAttribute(Attributes.GRAVITY);
        return gravity != null && gravity.hasModifier(SUNK);
    }

    /** Bosses: the earth can hurt them, but it doesn't hold, drag, lift or carry them. */
    public static boolean immovable(Entity e) { return e.getType().is(Tags.EntityTypes.BOSSES); }

    public static boolean embedded(Entity e) { return EMBEDDED.containsKey(e.getUUID()); }
    /** Where the ground's surface is round a body held in it (its feet if it isn't held). */
    public static Vec3 surfaceOf(Entity e) {
        Embedded held = EMBEDDED.get(e.getUUID());
        return held == null ? e.position() : held.at.add(0, held.depth, 0);
    }

    /** Whoever put a body in the ground, or null. */
    public static Entity holder(Entity e) { Embedded held = EMBEDDED.get(e.getUUID()); return held == null ? null : held.owner; }
    /** True while the ground has closed right over a body (Entombed). */
    public static boolean buried(Entity e) { Embedded held = EMBEDDED.get(e.getUUID()); return held != null && held.depth >= e.getBbHeight(); }
    /** Holds an embedded body {@code ticks} longer, never past {@code max} added in all (Set in Stone). */
    public static boolean extend(Entity e, int ticks, int max) {
        Embedded held = EMBEDDED.get(e.getUUID());
        if (held == null || held.extended >= max) return false;
        int add = Math.min(ticks, max - held.extended);
        held.extended += add; held.until += add;
        return true;
    }

    /** Lets a body up out of the ground at once. */
    public static void release(Entity e) { Embedded held = EMBEDDED.get(e.getUUID()); if (held != null) free(held); }

    public static float breath(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s == null ? BREATH : s.breath; }

    static int tier(ServerPlayer p) { return Math.max(1, com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PHASING_ID)); }

    /**
     * Stone plates hold a bender for {@code ticks} (Stone Skin, Stone Fortress): stone-hard skin, and nothing knocks
     * them back. Their feet stay free: no slowing, no held pose. A longer brace already on is kept.
     */
    public static void brace(ServerPlayer p, int ticks) {
        State s = state(p);
        s.bracedUntil = Math.max(s.bracedUntil, now(p) + ticks);
        braceBody(p, s, true);
    }

    private static void modifier(LivingEntity e, Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = e.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(id);
        if (amount != 0) instance.addTransientModifier(new AttributeModifier(id, amount, operation));
    }

    /** Stone plates' skin, as native, synced attributes: armor and no knockback, nothing that slows the feet. */
    private static void braceBody(ServerPlayer p, State s, boolean on) {
        if (s.braceOn == on) return;
        s.braceOn = on;
        var plus = AttributeModifier.Operation.ADD_VALUE;
        modifier(p, Attributes.ARMOR, BRACED, on ? 6 : 0, plus);
        modifier(p, Attributes.ARMOR_TOUGHNESS, BRACED, on ? 2 : 0, plus);
        modifier(p, Attributes.KNOCKBACK_RESISTANCE, BRACED, on ? 1 : 0, plus);
    }

    private static void clearModifiers(ServerPlayer p) {
        for (var attribute : List.of(Attributes.GRAVITY, Attributes.FALL_DAMAGE_MULTIPLIER, Attributes.ARMOR,
                Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE, Attributes.MOVEMENT_SPEED, Attributes.BLOCK_BREAK_SPEED,
                Attributes.JUMP_STRENGTH)) {
            AttributeInstance instance = p.getAttribute(attribute);
            if (instance != null) { instance.removeModifier(BRACED); instance.removeModifier(ROOTED); instance.removeModifier(SUNK); instance.removeModifier(SUNK_SLOW); }
        }
    }

    private static void sync(ServerPlayer p, State s) {
        int root = Math.round(s.root * 100), breath = s.sunk ? Math.round(s.breath) : -1;
        if (root == s.sentRoot && breath == s.sentBreath) return;
        s.sentRoot = root; s.sentBreath = breath;
        DensityPayload.send(p, root, breath);
    }

    /**
     * Planted: still on earth until it is full (twice as fast with Sei Ping Ma), and theirs from then on until they leave the ground;
     * with Sei Ping Ma one jump doesn't lose it.
     */
    private static void tickRoot(ServerPlayer p, State s) {
        boolean deep = SkillTreeService.has(p, GeoNodes.SEI_PING_MA), was = s.root >= 1;
        if (p.onGround() && !p.isPassenger() && footing(p) != null) {
            s.air = 0;
            boolean still = p.position().subtract(s.last).horizontalDistance() < .04;
            if (!was) s.root = still ? Math.min(1, s.root + (deep ? 2F : 1F) / GeoGeometry.PLANTS) : 0;
            if (!was && s.root >= 1) {
                p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.DEEPSLATE_PLACE, SoundSource.PLAYERS, .6F, .6F);
                Plates.PLATES.sync(p, true);
            }
        } else if (++s.air > (deep && was ? 18 : 3) || p.isPassenger()) s.root = 0;
        plant(p, s, s.root >= 1);
    }
    private static final ResourceLocation ROOTED = id("density_planted");
    private static void plant(ServerPlayer p, State s, boolean on) {
        if (s.plantedOn == on) return;
        s.plantedOn = on;
        modifier(p, Attributes.KNOCKBACK_RESISTANCE, ROOTED, on ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
    }

    /** Earth moved counts toward the Evolved trial (rocks thrown, pillars raised, ground tunnelled or ridden). */
    public static void bankEarth(ServerPlayer p, double blocks) {
        State s = state(p);
        s.earthBank += blocks;
        if (s.earthBank >= 1) {
            int whole = (int) s.earthBank;
            s.earthBank -= whole;
            EvolutionTrials.advance(p, ModAbilities.PHASING_ID, whole);
        }
    }

    // ------------------------------------------------------------------
    // Being held
    // ------------------------------------------------------------------

    /** Down into a hole of {@code p}'s, {@code depth} blocks under its edge at {@code surface}. */
    static void lower(LivingEntity t, ServerPlayer p, Pits.Pit pit, Vec3 surface, double depth, int ticks) {
        Embedded e = new Embedded(t, p, surface.subtract(0, depth, 0), depth, now(t) + ticks, false);
        e.pit = pit;
        put(e);
    }
    private static void put(Embedded e) {
        EMBEDDED.put(e.target.getUUID(), e);
        if (e.target instanceof ServerPlayer pinned) {
            modifier(pinned, Attributes.MOVEMENT_SPEED, PINNED, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            modifier(pinned, Attributes.JUMP_STRENGTH, PINNED, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }
        hold(e.target, e.at);
    }
    /** Whoever is in this hole. */
    static List<LivingEntity> in(Pits.Pit pit) { return EMBEDDED.values().stream().filter(e -> e.pit == pit).map(e -> e.target).toList(); }
    /** One hole has become part of another. */
    static void moved(Pits.Pit from, Pits.Pit to) { for (Embedded e : EMBEDDED.values()) if (e.pit == from) e.pit = to; }
    /** Further down, to {@code fraction} of their height, and held for at least {@code ticks} more. False if they aren't held. */
    static boolean deeper(LivingEntity t, double fraction, int ticks) {
        Embedded e = EMBEDDED.get(t.getUUID());
        if (e == null) return false;
        double depth = Math.max(e.depth, t.getBbHeight() * fraction);
        e.at = e.at.add(0, e.depth - depth, 0);
        e.depth = depth;
        e.until = Math.max(e.until, now(t) + ticks);
        hold(t, e.at);
        return true;
    }
    static void atLeast(LivingEntity t, int ticks) { Embedded e = EMBEDDED.get(t.getUUID()); if (e != null) e.until = Math.max(e.until, now(t) + ticks); }
    /** Right under, with no way out until it lets them. */
    static boolean bury(LivingEntity t, ServerPlayer p, int ticks) {
        if (!embed(t, p, ticks, true, 1.05, 2.3)) return false;
        EMBEDDED.get(t.getUUID()).fixed = true;
        return true;
    }
    /** A friend, under a lid: nothing can touch them. */
    static boolean hide(LivingEntity t, ServerPlayer p, int ticks) {
        if (!embed(t, p, ticks, false, 1.08, 2.3)) return false;
        Embedded e = EMBEDDED.get(t.getUUID());
        e.fixed = e.hidden = true;
        return true;
    }
    /** Their own feet, in the ground they broke. */
    static void feet(ServerPlayer p, int ticks) {
        release(p);
        if (p.onGround() && embed(p, p, ticks, false, .16)) { EMBEDDED.get(p.getUUID()).fixed = true; return; }
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 6, false, false));
    }

    /**
     * Sinks {@code target} into the ground beneath it by {@code fraction} of its height and holds it there. It can
     * still fight back, and it can struggle free. False if there is no ground to sink into.
     */
    public static boolean embed(LivingEntity target, Entity owner, int ticks, boolean entombed, double fraction) {
        return embed(target, owner, ticks, entombed, fraction, 1.3);
    }

    /** As above, sinking no deeper than {@code maxDepth} blocks (Entombed buries a body right under). */
    public static boolean embed(LivingEntity target, Entity owner, int ticks, boolean entombed, double fraction, double maxDepth) {
        if (!(target.level() instanceof ServerLevel level) || embedded(target) || immovable(target)
                || target.isPassenger() || target.getBbHeight() > 4) return false;
        double depth = Math.min(maxDepth, target.getBbHeight() * fraction);
        Vec3 at = target.position().subtract(0, depth, 0);
        BlockPos below = BlockPos.containing(target.position().subtract(0, 0.2, 0));
        if (level.getBlockState(below).getCollisionShape(level, below).isEmpty()) return false;
        for (double y = 0.1; y < depth + 0.1; y += 0.5) {
            BlockPos pos = BlockPos.containing(at.add(0, y - 0.1, 0));
            var state = level.getBlockState(pos);
            if (state.getDestroySpeed(level, pos) < 0) return false;
            if (owner instanceof ServerPlayer p && !Passage.passable(p, pos)) return false;
        }
        put(new Embedded(target, owner, at, depth, now(target) + ticks, entombed));
        if (target instanceof ServerPlayer pinned && pinned != owner) pinned.displayClientMessage(Component.translatable("density.heroesevolved.embedded").withStyle(ChatFormatting.RED), true);
        AbilityEffects.send(level, Kind.DENSITY_EMBED, target.position().add(0, depth, 0), target.position().add(0, depth + 1, 0), target.getBbWidth());
        level.playSound(null, target.blockPosition(), SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 1, 0.5F);
        return true;
    }

    private static void hold(LivingEntity target, Vec3 at) {
        if (target instanceof ServerPlayer player) {
            if (player.position().distanceToSqr(at) > 0.09) player.teleportTo(player.serverLevel(), at.x, at.y, at.z, player.getYRot(), player.getXRot());
        } else target.teleportTo(at.x, at.y, at.z);
        target.setDeltaMovement(Vec3.ZERO);
        target.resetFallDistance();
    }

    private static void tickEmbedded(long now) {
        for (Embedded e : List.copyOf(EMBEDDED.values())) {
            LivingEntity t = e.target;
            if (!t.isAlive() || t.isRemoved() || now >= e.until || t.isPassenger()) { free(e); continue; }
            // Struggling: a player fighting the ground (or any mob, now and then) works loose sooner.
            boolean set = e.owner instanceof ServerPlayer holder && SkillTreeService.has(holder, GeoNodes.SET);
            if (set || e.fixed || e.pit != null) { /* There is no working loose. */ }
            else if (t instanceof ServerPlayer player && player.position().distanceToSqr(e.at) > 0.09) e.until -= 3;
            else if (!(t instanceof ServerPlayer) && now % 20 == 0 && t.getRandom().nextInt(4) == 0) e.until -= 10;
            hold(t, e.at);
            if (e.entombed && now % 20 == 0 && t.level() instanceof ServerLevel)
                t.hurt(e.owner instanceof LivingEntity owner ? PowerDamage.of(owner) : t.damageSources().magic(), 2);
            if (now % 10 == 0 && e.pit == null && t.level() instanceof ServerLevel level && e.depth < t.getBbHeight()) {
                Vec3 ground = e.at.add(0, e.depth, 0);
                AbilityEffects.send(level, Kind.DENSITY_EMBED, ground, ground.add(0, 1, 0), t.getBbWidth());
            }
        }
    }

    /** Pops an embedded body back up out of the ground. */
    private static void free(Embedded e) {
        EMBEDDED.remove(e.target.getUUID());
        LivingEntity t = e.target;
        if (t instanceof ServerPlayer player) {
            AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED), jump = player.getAttribute(Attributes.JUMP_STRENGTH);
            if (speed != null) speed.removeModifier(PINNED);
            if (jump != null) jump.removeModifier(PINNED);
        }
        if (!t.isAlive() || t.isRemoved() || !(t.level() instanceof ServerLevel level)) return;
        Vec3 up = e.at.add(0, e.depth + 0.05, 0);
        if (e.pit != null) {
            Pits.safe(t);
            // Out of an open one beside it; out of one that is shutting, off the top.
            if (e.pit.open()) { Vec3 by = Pits.beside(e.pit, t, t.position()); if (by != null) up = by; }
        }
        if ((e.pit == null || e.pit.open()) && !SpeedService.safe(t, up)) up = openNear(t, up);
        if (up != null) {
            if (t instanceof ServerPlayer player) player.teleportTo(level, up.x, up.y, up.z, player.getYRot(), player.getXRot());
            else t.teleportTo(up.x, up.y, up.z);
        }
        t.setDeltaMovement(0, e.depth >= t.getBbHeight() ? 0.6 : 0.25, 0); t.hurtMarked = true;
        if (t instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
        BlockPos below = BlockPos.containing(e.at.add(0, e.depth - .5, 0));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(below)), up == null ? t.getX() : up.x,
                e.at.y + e.depth + .1, up == null ? t.getZ() : up.z, 10, t.getBbWidth() * .4, .05, t.getBbWidth() * .4, .05);
    }

    /** The nearest open space for a body, searching up and around. */
    static Vec3 openNear(Entity body, Vec3 from) {
        for (int r = 0; r <= 4; r++)
            for (int dy = 0; dy <= r + 1; dy++)
                for (int dx = -r; dx <= r; dx++)
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                        Vec3 point = new Vec3(Math.floor(from.x) + 0.5 + dx, Math.floor(from.y) + dy, Math.floor(from.z) + 0.5 + dz);
                        if (SpeedService.safe(body, point)) return point;
                    }
        return null;
    }

    /** No healing for {@code ticks}: not regeneration, not food, not a healer's power. */
    public static void seal(LivingEntity target, int ticks) {
        if (target.getServer() == null) return;
        SEALED.put(target.getUUID(), now(target) + ticks);
        target.removeEffect(MobEffects.REGENERATION);
    }

    public static boolean sealed(Entity e) { return e.getServer() != null && SEALED.getOrDefault(e.getUUID(), 0L) > now(e); }

    // ------------------------------------------------------------------
    // Tunnel (sink and surface)
    // ------------------------------------------------------------------

    /** Tunnel: drop into the ground and move through it. Press again to surface, under an enemy if you can. */
    public static boolean sinkOrSurface(ServerPlayer p, int tier) {
        State s = state(p);
        return s.sunk ? surface(p, true) : sink(p, tier);
    }

    public static boolean sinking(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s != null && s.sunk; }

    /** From the air: straight down, under themselves. */
    static boolean dive(ServerPlayer p) {
        BlockPos under = GeoMoves.under(p, 6);
        if (under == null) return GeoMoves.refuse(p, "density.heroesevolved.need_ground");
        Vec3 on = new Vec3(p.getX(), under.getY() + 1, p.getZ());
        if (!SpeedService.safe(p, on)) return GeoMoves.refuse(p, "phasing.heroesevolved.no_passage");
        p.teleportTo(p.serverLevel(), on.x, on.y, on.z, p.getYRot(), p.getXRot());
        p.setOnGround(true);
        p.resetFallDistance();
        return sink(p, tier(p));
    }

    static boolean sink(ServerPlayer p, int tier) {
        State s = state(p);
        if (s.sunk || p.isPassenger() || EntityCarryService.isCarrying(p)) return false;
        if (!p.onGround() || footing(p) == null) { p.displayClientMessage(Component.translatable("density.heroesevolved.need_ground"), true); return false; }
        Vec3 to = p.position().subtract(0, 2.4, 0);
        for (double y = -2.4; y < 0; y += 0.5)
            for (BlockPos pos : column(p, p.position().add(0, y, 0)))
                if (!Passage.passable(p, pos)) { p.displayClientMessage(Component.translatable("phasing.heroesevolved.no_passage"), true); return false; }
        if (SpeedService.safe(p, to)) { p.displayClientMessage(Component.translatable("density.heroesevolved.need_ground"), true); return false; }
        Vec3 from = p.position();
        s.sunk = true;
        s.breath = BREATH;
        s.sunkSafe = from;
        modifier(p, Attributes.GRAVITY, SUNK, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(p, Attributes.MOVEMENT_SPEED, SUNK_SLOW, -0.3 + tier * 0.04, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        p.teleportTo(p.serverLevel(), to.x, to.y, to.z, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO); p.hurtMarked = true;
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
        ArmPosePayload.show(p, ArmPose.EARTH_SINK, 14);
        p.displayClientMessage(Component.translatable("density.heroesevolved.tunnel_up").withStyle(ChatFormatting.GOLD), true);
        DensityGeometry.show(p.serverLevel(), Piece.EARTH_TUNNEL, from, from.subtract(0, 1, 0), 1, null);
        p.serverLevel().playSound(null, BlockPos.containing(from), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1, 0.4F);
        p.serverLevel().playSound(null, BlockPos.containing(from), SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1, 0.5F);
        sync(p, s);
        return true;
    }

    private static List<BlockPos> column(Entity body, Vec3 feet) {
        var box = body.getBoundingBox().move(feet.subtract(body.position())).deflate(0.01);
        List<BlockPos> blocks = new ArrayList<>();
        BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                .forEach(pos -> blocks.add(pos.immutable()));
        return blocks;
    }

    /** Up through the ground to the open space above. Chosen (not forced), an enemy right above takes an uppercut. */
    public static boolean surface(ServerPlayer p, boolean chosen) {
        State s = STATES.get(p.getUUID());
        if (s == null || !s.sunk) return false;
        ServerLevel level = p.serverLevel();
        Vec3 from = p.position(), to = null;
        for (int up = 1; up <= 8 && to == null; up++) {
            Vec3 point = new Vec3(from.x, Math.floor(from.y) + up, from.z);
            if (SpeedService.safe(p, point)) to = point;
        }
        if (to == null) to = openNear(p, from.add(0, 1, 0));
        if (to == null) to = s.sunkSafe;
        endSink(p, s);
        p.teleportTo(level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
        p.resetFallDistance();
        DensityGeometry.show(level, Piece.EARTH_TUNNEL, to, to.add(0, 1, 0), chosen ? 1.4F : .8F, null);
        level.playSound(null, p.blockPosition(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1, 0.8F);
        if (chosen) {
            final Vec3 landing = to;
            for (LivingEntity above : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(2.5, 2.5, 2.5),
                    t -> ExpansionSkills.hostile(p, t) && Targeting.reachSqr(t, landing) < 2.5 * 2.5)) {
                release(above);
                com.jayptucker.heroesevolved.combat.StyleHits.hurt(p, above, GeoMoves.damage(p, 5));
                if (!immovable(above)) com.jayptucker.heroesevolved.combat.StyleHits.shove(above, above.getDeltaMovement().add(0, 1, 0));
                level.playSound(null, above.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1, 0.6F);
            }
            // Where they came up is a hole.
            Pits.open(p, List.of(BlockPos.containing(landing).below()), 1, 12);
            p.setDeltaMovement(0, 0.5, 0); p.hurtMarked = true;
            p.connection.send(new ClientboundSetEntityMotionPacket(p));
        }
        return true;
    }

    private static void endSink(ServerPlayer p, State s) {
        s.sunk = false;
        for (var attribute : List.of(Attributes.GRAVITY, Attributes.MOVEMENT_SPEED)) {
            AttributeInstance instance = p.getAttribute(attribute);
            if (instance != null) { instance.removeModifier(SUNK); instance.removeModifier(SUNK_SLOW); }
        }
        sync(p, s);
    }

    private static void tickSunk(ServerPlayer p, State s, long now) {
        ServerLevel level = p.serverLevel();
        // Out into open air (a cave, a cliff face): you simply come out.
        if (SpeedService.safe(p, p.position())) { endSink(p, s); p.resetFallDistance(); return; }
        // Bedrock, barriers and protected ground stay solid, even to you.
        for (BlockPos pos : column(p, p.position()))
            if (!Passage.passable(p, pos)) {
                Vec3 back = s.sunkSafe;
                p.teleportTo(level, back.x, back.y, back.z, p.getYRot(), p.getXRot());
                break;
            }
        double moved = p.position().distanceTo(s.last);
        if (moved < 4) bankEarth(p, moved);
        if (!SpeedService.safe(p, p.position())) s.sunkSafe = p.position();
        int tier = tier(p);
        s.breath -= 0.5F / (1 + (tier - 1) * 0.15F);
        if (s.breath <= 0) {
            surface(p, false);
            p.hurt(p.damageSources().generic(), 4);
            p.displayClientMessage(Component.translatable("density.heroesevolved.out_of_breath").withStyle(ChatFormatting.RED), true);
            return;
        }
        // Tremor sense: the footsteps of everything walking on the ground above, felt through the rock.
        if (now % 10 == 0) feel(p, 14, 8, p.getEyeY() - .5);
    }

    /** Footsteps of everything standing on the ground within {@code radius}, sent to {@code p} alone as ripples. */
    static int feel(ServerPlayer p, double radius, double height, double above) {
        int felt = 0;
        for (LivingEntity walker : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius, height, radius),
                t -> t != p && t.onGround() && !t.isInWater() && t.getY() > above)) {
            PacketDistributor.sendToPlayer(p, new AbilityEffectPayload(Kind.DENSITY_FOOTSTEP, walker.position(),
                    walker.position().add(0, 1, 0), ExpansionSkills.hostile(p, walker) ? 1.2F : 0.8F));
            felt++;
        }
        return felt;
    }

    /** One body's step, felt by {@code p} alone. */
    static void feel(ServerPlayer p, LivingEntity t) {
        if (p.connection != null) PacketDistributor.sendToPlayer(p, new AbilityEffectPayload(Kind.DENSITY_FOOTSTEP, surfaceOf(t), surfaceOf(t).add(0, 1, 0), 1.6F));
    }

    // ------------------------------------------------------------------
    // Shockwaves
    // ------------------------------------------------------------------

    /** Ground struck by something very heavy: everything nearby is hurt and thrown back. */
    public static int shockwave(ServerPlayer p, Vec3 at, double radius, float damage) {
        ServerLevel level = p.serverLevel();
        int struck = 0;
        for (LivingEntity t : ExpansionSkills.enemies(p, at, radius)) {
            double falloff = 1 - Math.sqrt(t.position().distanceToSqr(at)) / (radius + 1);
            t.invulnerableTime = 0;
            t.hurt(p.damageSources().playerAttack(p), (float) (damage * Math.max(0.4, falloff)));
            struck++;
            Vec3 away = new Vec3(t.getX() - at.x, 0, t.getZ() - at.z);
            away = away.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : away.normalize();
            t.setDeltaMovement(away.scale(0.9 * falloff + 0.3).add(0, 0.45, 0)); t.hurtMarked = true;
            if (t instanceof ServerPlayer other) other.connection.send(new ClientboundSetEntityMotionPacket(other));
        }
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(level, at, radius + 6, 0.7F, 8);
        BlockPos below = BlockPos.containing(at.subtract(0, 0.5, 0));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(below)), at.x, at.y + 0.1, at.z,
                24, radius * 0.4, 0.1, radius * 0.4, 0.15);
        return struck;
    }

    // ------------------------------------------------------------------
    // Awakening, tick and events
    // ------------------------------------------------------------------

    /** The power wakes: the feet set themselves with a full Root, and the ground answers. */
    public static void awaken(ServerPlayer player) {
        State s = state(player);
        s.root = 1;
        // The same held gesture carries on through the throw (EarthGeometry.AWAKEN_THROW) and settles.
        ArmPosePayload.show(player, ArmPose.EARTH_AWAKEN, EarthGeometry.AWAKEN_THROW + 16);
        player.displayClientMessage(Component.translatable("phasing.heroesevolved.awakened").withStyle(ChatFormatting.GRAY), false);
    }

    public static void tick(MinecraftServer server) {
        long now = now(server);
        for (State s : List.copyOf(STATES.values())) {
            ServerPlayer p = s.player;
            if (p.isRemoved() || !p.isAlive() || !isOwner(p)) { forget(p); continue; }
            if (s.sunk) tickSunk(p, s, now);
            else tickRoot(p, s);
            s.last = p.position();
            if (s.braceOn && now >= s.bracedUntil) braceBody(p, s, false);
            sync(p, s);
            
        }
        tickEmbedded(now);
        GeoMoves.tick(server);
        SEALED.values().removeIf(until -> until <= now);
    }

    /** Starts tracking a bender (every earth move asks, so Root starts filling the first time they bend). */
    static void track(ServerPlayer p) { state(p); }

    /** Every bender being tracked, by the server tick (test players and others outside the player list included). */
    static List<ServerPlayer> benders() { return STATES.values().stream().map(s -> s.player).toList(); }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void damage(LivingIncomingDamageEvent event) {
        LivingEntity hurt = event.getEntity();
        var source = event.getSource();
        // A body held in the ground isn't smothered by it: the hold is the damage.
        if (source.is(DamageTypes.IN_WALL) && embedded(hurt)) { event.setCanceled(true); return; }
        // A bender cannot suffocate in the earth they move.
        if (hurt instanceof ServerPlayer player && source.is(DamageTypes.IN_WALL) && isOwner(player)) { event.setCanceled(true); return; }
        Embedded in = EMBEDDED.get(hurt.getUUID());
        if (in != null && in.hidden) { event.setCanceled(true); return; }
        if (source.getEntity() instanceof LivingEntity by && by != hurt && Stamps.over(by, now(hurt))) { event.setCanceled(true); return; }
        if (hurt instanceof ServerPlayer player && Lifts.blocks(player, source)) { event.setCanceled(true); return; }
        if (source.getEntity() instanceof LivingEntity by && by != hurt && GeoNodes.higher(by)) event.setAmount(event.getAmount() * GeoGeometry.PLANTED);
        // An enemy stuck in the ground cannot roll with a blow.
        if (embedded(hurt) && source.getEntity() != null) event.setAmount(event.getAmount() * GeoGeometry.STUCK);
    }

    @SubscribeEvent public static void heal(LivingHealEvent event) {
        if (sealed(event.getEntity())) event.setCanceled(true);
    }

    /** A pillar that throws its own bender up lets them down without a broken leg. */
    @SubscribeEvent public static void fall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && (Earthworks.cushioned(p) || GeoHidden.landed(p, event.getDistance()))) event.setDamageMultiplier(0);
    }

    public static void forget(ServerPlayer player) {
        State s = STATES.remove(player.getUUID());
        if (s != null && s.sunk) {
            s.sunk = false;
            Vec3 out = openNear(player, player.position());
            if (out != null) player.teleportTo(player.serverLevel(), out.x, out.y, out.z, player.getYRot(), player.getXRot());
        }
        clearModifiers(player);
        if (s != null) DensityPayload.send(player, 0, -1);
        Embedded held = EMBEDDED.get(player.getUUID());
        if (held != null) free(held);
        DensitySkills.drop(player);
        GeoMoves.forget(player);
        Earthworks.forget(player);
    }

    /** Logging in inside a wall (a crash while underground): step out to the nearest open space. */
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isOwner(player) && !SpeedService.safe(player, player.position())) {
            Vec3 out = openNear(player, player.position());
            if (out != null) player.teleportTo(player.serverLevel(), out.x, out.y, out.z, player.getYRot(), player.getXRot());
        }
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
    }

    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) { GeoMoves.forget(player); Earthworks.forget(player); DensitySkills.forgetActives(player); }
    }

    @SubscribeEvent public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
        Embedded held = EMBEDDED.get(event.getEntity().getUUID());
        if (held != null) free(held);
    }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        for (State s : List.copyOf(STATES.values())) forget(s.player);
        for (Embedded e : List.copyOf(EMBEDDED.values())) free(e);
        STATES.clear(); EMBEDDED.clear(); SEALED.clear();
        DensitySkills.clear();
        GeoMoves.clear();
        Earthworks.clear();
    }
}
