package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.radiation.RadiationService;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Force fields: invisible light made solid. The server owns every field: the Lens Shield and its Force Push, walkable
 * Force Bridges and Barriers (temporary barrier blocks that are drawn by the client), bubbles that hold foes or shelter
 * friends, the crush and the roll, Force Nova, the riding disc, Pinpoint and the Safety Net.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ForceFieldService {
    // ---------------------------------------------------------------- tuning
    static final int SHIELD_TICKS = 60, WIDE_SHIELD_TICKS = 100, MAX_PRESSURE = 6;
    static final int BRIDGE_TICKS = 200, STEADY_BRIDGE_TICKS = 400, MAX_BRIDGES = 2;
    static final int WALL_TICKS = 200, WALL_HALF_WIDTH = 3, WALL_HEIGHT = ForceGeometry.WALL_HEIGHT;
    static final int CONTAIN_TICKS = 100, SEALED_TICKS = 160, SHELL_TICKS = 60, SHELTER_TICKS = 120, CRUSH_TICKS = 8;
    static final int ROLL_TICKS = 24, NOVA_WINDUP = 20, DISC_TICKS = 160, STEADY_DISC_TICKS = 320, NET_COOLDOWN = 200;
    static final double ROLL_SPEED = 1.15, DISC_SPEED = .85, PINPOINT_RANGE = 24, CONTAIN_RANGE = 20;
    /**
     * Holding someone about to blow (Critical Mass, a villager's meltdown): only from tier 4, for 8 stamina a second
     * while you stay within 24 blocks; ten seconds of it defuse them, leaving a player 30 Core.
     */
    public static final int REACTOR_TIER = 4, REACTOR_DEFUSE_TICKS = 200, REACTOR_CORE = 30;
    public static final double REACTOR_DRAIN = 8, REACTOR_REACH = 24;
    /**
     * How much harm a shell takes before it shatters (Trello, December 2026: the Lens Shield only cut harm by 70% and a
     * shelter halved it, so neither stopped a blast and neither could be worn through). A Lens Shield takes
     * 14 + 6 a tier from the front; a shelter's shell 100 + 20 a tier, enough for primed TNT going off beside you at
     * any tier on any difficulty. A shot stopped in flight wears a shell by its own damage when that is known (an
     * arrow, a trident), otherwise {@link #SHOT_WEAR}.
     */
    public static final float LENS_GUARD = 14, LENS_GUARD_TIER = 6, SHELTER_GUARD = 100, SHELTER_GUARD_TIER = 20, SHOT_WEAR = 5;

    // ---------------------------------------------------------------- state
    /** Fish Tank: how much longer the bubble lasts with water in it, and how long they drip afterwards. */
    static final int TANK_MORE = 40, TANK_SOAK = 60;
    private static final class Bubble {
        final ServerPlayer owner; final LivingEntity target; final ServerLevel level; final boolean shelter; final long began;
        long until, crushAt = -1, rollUntil = -1; Vec3 anchor, roll; boolean unseen;
        float crushScale = 1;
        /** The press it came from: those of one press are one of what they've got. */
        int press;
        /** How much of it's been found, and whether it was struck since it was last drawn. */
        Found found; boolean worn;
        /** When it began holding someone about to blow, or -1. */
        long reactorFrom = -1;
        /** An awakening's shield: it bursts outward when it ends, throwing back whatever was on them. */
        boolean burst;
        /** Fish Tank: a friend's water is in there with them. */
        boolean flooded;
        final Set<Integer> rolledOver = new HashSet<>();
        Bubble(ServerPlayer owner, LivingEntity target, boolean shelter, long began, long until) {
            this.owner = owner; this.target = target; this.level = (ServerLevel) target.level(); this.shelter = shelter;
            this.began = began; this.until = until; this.anchor = target.position(); this.press = owner.server.getTickCount();
            found = new Found(shelter ? shelterGuard(owner) : ForceMoves.most(owner));
        }
        boolean holding() { return !shelter && crushAt < 0 && rollUntil < 0; }
    }
    /** Primed TNT or a TNT minecart sealed in a bubble: held where it was sealed until it goes off inside or the seal ends. */
    private static final class Seal {
        final ServerPlayer owner; final Entity body; final ServerLevel level; final Vec3 anchor; final long began, until;
        Seal(ServerPlayer owner, Entity body, long began, long until) {
            this.owner = owner; this.body = body; this.level = (ServerLevel) body.level(); this.anchor = body.position();
            this.began = began; this.until = until;
        }
    }
    private record Disc(ServerPlayer owner, Pane pane) {}

    private static final Map<UUID, Bubble> BUBBLES = new LinkedHashMap<>();
    private static final Map<UUID, Seal> SEALS = new LinkedHashMap<>();
    private static final Map<UUID, Disc> DISCS = new HashMap<>();
    private static final Map<UUID, Long> NET_READY = new HashMap<>();
    /** Set while a force move deals its own damage, so the hit isn't mistaken for a melee swing. */
    private static boolean striking;

    private ForceFieldService() {}

    static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }
    /** The casting hand, where a bead or a thrown lens leaves from (as Pinpoint's). */
    static Vec3 hand(ServerPlayer p) { return p.getEyePosition().add(p.getLookAngle().scale(.6)).add(0, -.3, 0); }
    private static boolean has(ServerPlayer p, String id) { return SkillTreeService.has(p, id); }
    static int level(ServerPlayer p) { return Math.clamp(com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.INVISIBILITY_ID), 1, 5); }

    // ---------------------------------------------------------------- friend and foe

    /** Yourself, allies, your own pets, and other players who consent by crouching. */
    public static boolean friend(ServerPlayer p, LivingEntity t) {
        return FlightSkillService.isFriend(p, t) || t instanceof ServerPlayer && ExpansionSkills.friendly(p, t);
    }
    public static boolean foe(ServerPlayer p, LivingEntity t) { return !friend(p, t) && FlightSkillService.hostile(p, t); }

    // ---------------------------------------------------------------- queries (tests, HUD, other powers)

    /** Whether they've a pane in front of them, in their own hand. */
    public static boolean shielding(ServerPlayer p) { return !Panes.theirs(p, Pane.Kind.LENS).isEmpty(); }
    public static boolean contained(LivingEntity e) { Bubble b = BUBBLES.get(e.getUUID()); return b != null && !b.shelter; }
    public static boolean sheltered(LivingEntity e) { Bubble b = BUBBLES.get(e.getUUID()); return b != null && b.shelter; }
    public static boolean rolling(LivingEntity e) { Bubble b = BUBBLES.get(e.getUUID()); return b != null && b.rollUntil >= 0; }
    public static boolean crushing(LivingEntity e) { Bubble b = BUBBLES.get(e.getUUID()); return b != null && b.crushAt >= 0; }
    public static boolean sealed(Entity e) { return SEALS.containsKey(e.getUUID()); }
    /** What a bubble can seal besides a creature: primed TNT and a TNT minecart. */
    public static boolean explosive(Entity e) { return e instanceof PrimedTnt || e instanceof MinecartTNT; }
    /** The biggest blast (its radius in blocks) this caster's bubble holds in: 2 + tier, one more with Take It Outside. */
    public static int blastHold(ServerPlayer p) { return 2 + level(p) + (has(p, InvisibilitySkills.OUTSIDE) ? 1 : 0); }
    /** What there is to find of the shell that shelters somebody: enough for primed TNT going off beside them at any tier. */
    public static float shelterGuard(ServerPlayer p) { return SHELTER_GUARD + SHELTER_GUARD_TIER * level(p); }
    /** How much of the shell sheltering this body is still to be found, or 0 with none. */
    public static float shelterLeft(LivingEntity e) { Bubble b = BUBBLES.get(e.getUUID()); return b == null || !b.shelter ? 0 : (float) (b.found.most - b.found.amount(now(b.owner))); }
    public static boolean riding(ServerPlayer p) { return DISCS.containsKey(p.getUUID()); }
    public static boolean stepping(ServerPlayer p) { return Bridges.stepping(p); }

    // ---------------------------------------------------------------- drawing

    /** Shows something of theirs. What they've made is drawn only for them and their friends: foes walk into what they can't see. */
    static void show(ServerPlayer p, Piece piece, Vec3 origin, Vec3 target, double scale, Entity bound, boolean construct) {
        if (!construct) { SetPiecePayload.send(p.serverLevel(), piece, origin, target, (float) scale, bound); return; }
        var payload = new SetPiecePayload(piece.ordinal(), origin, target, (float) scale, bound == null ? -1 : bound.getId(), p.getRandom().nextInt(), 0);
        for (ServerPlayer viewer : p.serverLevel().players())
            if (friend(p, viewer) && viewer.position().distanceToSqr(origin) < 128 * 128) tell(viewer, payload);
    }
    /** Something only their own side sees ({@code ours}), or only everybody else. */
    static void unseen(ServerPlayer p, Piece piece, LivingEntity on, Vec3 from, Vec3 to, float scale, int seed, boolean ours) {
        var what = new SetPiecePayload(piece.ordinal(), from, to, scale, on.getId(), seed, 0);
        for (ServerPlayer viewer : p.serverLevel().players()) if (friend(p, viewer) == ours && viewer.position().distanceToSqr(from) < 128 * 128) tell(viewer, what);
    }
    static void tell(ServerPlayer to, SetPiecePayload what) {
        if (to.connection == null) return;
        try { PacketDistributor.sendToPlayer(to, what); } catch (RuntimeException ignored) { /* A game test's fake player hears nothing. */ }
    }
    static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    // ---------------------------------------------------------------- damage

    /** A blow of their own: anything that makes it land harder has been asked already ({@link Panes#nowhere}). */
    static void hurt(ServerPlayer p, LivingEntity t, float amount) {
        striking = true;
        try { StyleHits.hurt(p, t, (float) (amount * ForceHidden.behind(p, t))); }
        finally { striking = false; }
    }
    public static boolean striking() { return striking; }
    static void throwAway(LivingEntity t, Vec3 push) {
        double resist = 1 - Math.clamp(t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
        t.setDeltaMovement(t.getDeltaMovement().scale(.3).add(push.scale(resist)));
        t.hurtMarked = true;
        if (t instanceof ServerPlayer sp) sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
    }

    // ================================================================ X: Bubble → Crush

    /** Aimed at a foe, or at what's about to go off: hold it in a sphere. Aimed at nobody: round themselves and those close by. */
    static boolean bubble(ServerPlayer p) {
        LivingEntity aimed = Targeting.livingEntityInSight(p, CONTAIN_RANGE, t -> !t.isSpectator());
        Entity bomb = explosiveInSight(p);
        boolean shell = has(p, InvisibilitySkills.KINETIC_SHELL);
        if (bomb != null && (aimed == null || p.distanceToSqr(bomb) < p.distanceToSqr(aimed))) {
            seal(p, bomb, CONTAIN_TICKS);
            ArmPosePayload.show(p, ArmPose.FORCE_CLOSE, 14);
            InvisibilityService.gives(p);
            return true;
        }
        // Someone about to blow is sealed even if a friend: that is the point.
        if (aimed != null && (foe(p, aimed) || RadiationService.aboutToBlow(aimed))) {
            if (!RadiationService.aboutToBlow(aimed) && !Sore.takes(aimed)) return ForceMoves.refuse(p, "invisibility.heroesevolved.not_again");
            List<LivingEntity> all = new ArrayList<>(List.of(aimed));
            if (shell) aimed.level().getEntitiesOfClass(LivingEntity.class, aimed.getBoundingBox().inflate(6), t -> t != aimed && foe(p, t) && Sore.takes(t)).stream()
                    .sorted(Comparator.comparingDouble(t -> t.distanceToSqr(aimed))).limit(3).forEach(all::add);
            for (LivingEntity t : all) {
                int ticks = RadiationService.aboutToBlow(t) ? CONTAIN_TICKS : Sore.ticks(t, ForceGeometry.BUBBLE_TICKS);
                contain(p, t, ticks);
                Sore.took(t, ticks);
                if (shell && BUBBLES.get(t.getUUID()) instanceof Bubble b) b.crushScale = .7F;
            }
            Panes.room(p);
            ArmPosePayload.show(p, ArmPose.FORCE_CLOSE, 14);
            InvisibilityService.gives(p);
            return true;
        }
        List<LivingEntity> covered = new ArrayList<>(List.of(p));
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(ForceGeometry.SHELTER_REACH),
                t -> t != p && t.isAlive() && friend(p, t))) if (covered.size() < 6) covered.add(t);
        for (LivingEntity t : covered) shelter(p, t, SHELTER_TICKS);
        Panes.room(p);
        ArmPosePayload.show(p, ArmPose.FORCE_CLOSE, 14);
        sound(p.serverLevel(), p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.1F);
        return true;
    }
    /** The friend they're looking at, or else the nearest within reach; or null. */
    static LivingEntity friendInSight(ServerPlayer p) {
        LivingEntity t = Targeting.livingEntityInSight(p, CONTAIN_RANGE, e -> e != p && friend(p, e));
        return t != null ? t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4), e -> e != p && e.isAlive() && friend(p, e)).stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }

    // ---- What the rest of the power asks of them
    /** How many presses' worth of them are out. */
    static int bubbles(ServerPlayer p) { return (int) BUBBLES.values().stream().filter(b -> b.owner == p && !b.burst).mapToInt(b -> b.press).distinct().count(); }
    /** The oldest press of them is let go; false if there's none. */
    static boolean popOldest(ServerPlayer p) {
        Bubble old = BUBBLES.values().stream().filter(b -> b.owner == p && !b.burst).min(Comparator.comparingLong(b -> b.began)).orElse(null);
        if (old == null) return false;
        for (Bubble b : List.copyOf(BUBBLES.values())) if (b.owner == p && b.press == old.press) endBubble(b, false);
        return true;
    }
    static void popShelter(LivingEntity t) { if (BUBBLES.get(t.getUUID()) instanceof Bubble b && b.shelter && !b.burst) endBubble(b, true); }
    static void forgetFound(ServerPlayer p) { for (Bubble b : BUBBLES.values()) if (b.owner == p) { b.found.forget(); b.worn = true; } }
    /** Force Nova: every one of them goes, from the middle of whoever's in it. Their own only opens. */
    static List<Vec3> burstAll(ServerPlayer p) {
        List<Vec3> out = new ArrayList<>();
        for (Bubble b : List.copyOf(BUBBLES.values())) if (b.owner == p && !b.burst && !RadiationService.aboutToBlow(b.target)) { out.add(ForceGeometry.bubbleCentre(b.target)); endBubble(b, true); }
        for (Seal s : List.copyOf(SEALS.values())) if (s.owner == p) endSeal(s, true);
        return out;
    }
    /** A thrown pane has met one with somebody in it: off it goes. */
    static boolean roll(ServerPlayer p, LivingEntity t, Vec3 way) {
        if (!(BUBBLES.get(t.getUUID()) instanceof Bubble b) || !b.holding() || b.owner != p) return false;
        startRoll(b, way);
        return true;
    }
    /** A shell of their own making round themselves; and holding on to it, up to {@code most} ticks from when it began. */
    static boolean shelteredBySelf(ServerPlayer p) { return BUBBLES.get(p.getUUID()) instanceof Bubble b && b.shelter && !b.burst && b.owner == p; }
    static void keepShelter(ServerPlayer p, int most) { if (BUBBLES.get(p.getUUID()) instanceof Bubble b) b.until = Math.min(b.began + most, Math.max(b.until, now(p) + 40)); }
    static Entity rollingBy(ServerPlayer p) { for (Bubble b : BUBBLES.values()) if (b.owner == p && b.rollUntil >= 0) return b.target; return null; }

    public static void contain(ServerPlayer p, LivingEntity t, int ticks) {
        if (RadiationService.aboutToBlow(t) && level(p) < REACTOR_TIER) {
            // The attempt: the bubble closes and the heat tears straight through it.
            Vec3 c = ForceGeometry.bubbleCentre(t);
            float r = (float) ForceGeometry.bubbleRadius(t);
            show(p, Piece.FORCE_BUBBLE, c, c, r, t, true);
            show(p, Piece.FORCE_SHATTER, c, c, r, t, false);
            sound((ServerLevel) t.level(), c, SoundEvents.GLASS_BREAK, 1.2F, .8F);
            p.displayClientMessage(Component.translatable("invisibility.heroesevolved.reactor_too_strong", t.getDisplayName(),
                    REACTOR_TIER).withStyle(ChatFormatting.RED), true);
            return;
        }
        Bubble old = BUBBLES.remove(t.getUUID());
        Bubble b = new Bubble(p, t, false, now(p), now(p) + ticks);
        if (old != null && old.owner == p) b.reactorFrom = old.reactorFrom;
        BUBBLES.put(t.getUUID(), b);
        t.setDeltaMovement(Vec3.ZERO);
        if (t instanceof Mob mob) { mob.getNavigation().stop(); mob.setTarget(null); }
        show(p, Piece.FORCE_BUBBLE, ForceGeometry.bubbleCentre(t), ForceGeometry.bubbleCentre(t), (float) ForceGeometry.bubbleRadius(t), t, true);
        if (old == null) sound((ServerLevel) t.level(), t.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.6F);
    }
    /** What an awakening's shield takes before anything gets through: all of it, for its ten seconds. */
    static final float AWAKEN_GUARD = 100_000;
    /** How far an awakening's shield throws things when it bursts, and what it does to them. */
    public static final double AWAKEN_BURST = 6;
    public static final float AWAKEN_BURST_DAMAGE = 3;

    /**
     * Invisibility's awakening for an ally (December 2026): a shelter projected round them that nothing gets through for
     * {@code ticks}, and that bursts outward when it ends, throwing whatever was on them back.
     */
    public static void awakenShield(ServerPlayer p, LivingEntity t, int ticks) {
        Bubble b = new Bubble(p, t, true, now(p), now(p) + ticks);
        b.found = new Found(AWAKEN_GUARD);
        b.burst = true;
        BUBBLES.put(t.getUUID(), b);
        showShelter(b);
        sound(p.serverLevel(), t.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 1.1F);
        sound(p.serverLevel(), t.position(), SoundEvents.BEACON_ACTIVATE, .7F, 1.4F);
    }

    /** Whether {@code t} is inside an awakening's shield now (for tests). */
    public static boolean awakenShielded(LivingEntity t) {
        Bubble b = BUBBLES.get(t.getUUID());
        return b != null && b.burst;
    }

    /** An awakening's shield ends: it bursts, and everything on the one inside is thrown back. */
    private static void burst(Bubble b) {
        Vec3 c = ForceGeometry.bubbleCentre(b.target);
        for (LivingEntity threat : com.jayptucker.heroesevolved.intro.Danger.threats(b.owner, b.target, AWAKEN_BURST)) {
            Vec3 away = threat.position().subtract(b.target.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
            threat.invulnerableTime = 0;
            threat.hurt(PowerDamage.of(b.owner), AWAKEN_BURST_DAMAGE);
            threat.setDeltaMovement(away.scale(1.5).add(0, .5, 0));
            threat.hurtMarked = true;
        }
        show(b.owner, Piece.FORCE_RIPPLE, c, c.add(0, 1, 0), (float) AWAKEN_BURST, b.target, false);
        sound(b.level, c, SoundEvents.WIND_CHARGE_BURST.value(), 1.4F, .8F);
    }

    static void shelter(ServerPlayer p, LivingEntity t, int ticks) {
        Bubble old = BUBBLES.get(t.getUUID());
        if (old != null && !old.shelter) return;
        Bubble b = new Bubble(p, t, true, now(p), now(p) + ticks);
        BUBBLES.put(t.getUUID(), b);
        showShelter(b);
    }
    /**
     * A shelter's shell. Its own side sees all of it, with how much has been found riding on the target's height above the centre;
     * everybody else sees only what they've found.
     */
    private static void showShelter(Bubble b) {
        Vec3 c = ForceGeometry.bubbleCentre(b.target);
        float share = (float) b.found.share(now(b.owner)), r = (float) ForceGeometry.bubbleRadius(b.target);
        show(b.owner, Piece.FORCE_BUBBLE, c, c.add(0, share, 0), ForceGeometry.SHELTER_FLAG + r, b.target, true);
        if (share < .01F) return;
        var found = new SetPiecePayload(Piece.FORCE_FOUND.ordinal(), c, c.add(0, share, 0), r, b.target.getId(), b.target.getId(), 0);
        for (ServerPlayer viewer : b.level.players()) if (!friend(b.owner, viewer) && viewer.position().distanceToSqr(c) < 96 * 96) tell(viewer, found);
    }

    /** A blow on a shelter's shell: it takes it, and shows where it was struck. Returns what gets through. */
    private static float wear(Bubble b, float amount, Vec3 from) {
        Vec3 centre = ForceGeometry.bubbleCentre(b.target);
        Vec3 out = from == null ? new Vec3(0, 1, 0) : from.subtract(centre);
        out = out.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : out.normalize();
        float through = Panes.blow(b.owner, b.found, amount, (float) Math.atan2(out.z, out.x), (float) out.y);
        Vec3 at = centre.add(out.scale(ForceGeometry.bubbleRadius(b.target) * 1.08));
        show(b.owner, Piece.FORCE_RIPPLE, at, at.add(out), Math.min(1.6, .5 + amount / 15), null, false);
        sound(b.level, at, SoundEvents.AMETHYST_BLOCK_HIT, 1, 1.3F);
        if (b.found.broken()) endBubble(b, true);
        else b.worn = true;
        return through;
    }

    /** The second press: every foe this caster is holding is crushed as its bubble closes. */
    public static boolean crush(ServerPlayer p) {
        boolean any = false;
        for (Bubble b : BUBBLES.values())
            if (b.owner == p && b.holding() && !RadiationService.aboutToBlow(b.target)) {
                b.crushAt = now(p); any = true;
                show(p, Piece.FORCE_CRUSH, ForceGeometry.bubbleCentre(b.target), ForceGeometry.bubbleCentre(b.target),
                        (float) ForceGeometry.bubbleRadius(b.target), b.target, false);
            }
        if (!any) return false;
        ArmPosePayload.show(p, ArmPose.FORCE_CLOSE, 14);
        sound(p.serverLevel(), p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .55F);
        return true;
    }
    public static boolean holdingAny(ServerPlayer p) {
        return BUBBLES.values().stream().anyMatch(b -> b.owner == p && b.holding());
    }

    private static void startRoll(Bubble b, Vec3 dir) {
        Vec3 flat = new Vec3(dir.x, Math.max(dir.y, 0) * .4, dir.z);
        if (flat.lengthSqr() < 1e-4) flat = new Vec3(0, 0, 1);
        b.roll = flat.normalize();
        b.rollUntil = b.level.getGameTime() + ROLL_TICKS;
        ForceHidden.snowGlobe(b.owner, b.target);
        sound(b.level, b.target.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, .8F);
    }

    private static void endBubble(Bubble b, boolean pop) {
        BUBBLES.remove(b.target.getUUID(), b);
        if (pop) {
            Vec3 c = ForceGeometry.bubbleCentre(b.target);
            show(b.owner, Piece.FORCE_SHATTER, c, c, (float) ForceGeometry.bubbleRadius(b.target), b.target, false);
            sound(b.level, c, SoundEvents.GLASS_BREAK, .9F, 1.5F);
        }
    }

    private static void tickBubbles(long time) {
        for (Bubble b : List.copyOf(BUBBLES.values())) {
            LivingEntity t = b.target;
            if (!t.isAlive() || t.isRemoved() || t.level() != b.level || b.owner.isRemoved()) { endBubble(b, false); continue; }
            Vec3 centre = ForceGeometry.bubbleCentre(t);
            double radius = ForceGeometry.bubbleRadius(t);
            if (b.shelter) {
                if (time >= b.until) {
                    if (b.burst) burst(b);
                    endBubble(b, b.burst);
                    continue;
                }
                // Each shot stopped wears the shell; the one that breaks it goes on through.
                for (Projectile shot : b.level.getEntitiesOfClass(Projectile.class, t.getBoundingBox().inflate(radius + 1.2),
                        s -> hostileShot(b.owner, s) && s.position().distanceTo(centre) < radius + 1.2)) {
                    if (wear(b, shotWear(shot), shot.position()) <= 0) Panes.stopped(b.owner, shot, shot.position(), shot.getDeltaMovement(), shot.position().subtract(centre).normalize());
                    if (b.found.broken()) break;
                }
                if (BUBBLES.get(t.getUUID()) != b) continue;
                if (b.worn || (time - b.began) % 10 == 0 && time != b.began) { showShelter(b); b.worn = false; }
                continue;
            }
            if (b.crushAt >= 0) {
                hold(t, b.anchor);
                if (time - b.crushAt >= CRUSH_TICKS) finishCrush(b);
                continue;
            }
            if (b.rollUntil >= 0) { tickRoll(b, time); continue; }
            if (RadiationService.aboutToBlow(t) && !holdReactor(b, time)) continue;
            if (time >= b.until) {
                endBubble(b, false);
                show(b.owner, Piece.FORCE_RIPPLE, centre, centre.add(0, 1, 0), (float) radius, t, false);
                continue;
            }
            if (!b.flooded && (time - b.began) % 5 == 2) fishTank(b, time);
            hold(t, b.anchor);
            if ((time - b.began) % 10 == 0 && time != b.began)
                show(b.owner, Piece.FORCE_BUBBLE, centre, centre, (float) radius, t, true);
        }
    }

    /** With Hydrokinesis: a friend's water reaches the bubble, and fills it. They float up off the floor, soaked, and can't swing. */
    private static void fishTank(Bubble b, long time) {
        LivingEntity t = b.target;
        var water = com.jayptucker.heroesevolved.hydro.Waters.near(b.level, t.position(), ForceGeometry.bubbleRadius(t) + 1);
        if (water == null || water.owner == b.owner || !water.away() || !friend(b.owner, water.owner)) return;
        flood(b, time);
    }
    /** For the pictures: every bubble of theirs, full. */
    static void flood(ServerPlayer p) { for (Bubble b : BUBBLES.values()) if (b.owner == p && b.holding()) flood(b, p.serverLevel().getGameTime()); }
    private static void flood(Bubble b, long time) {
        LivingEntity t = b.target;
        b.flooded = true;
        if (!(t instanceof ServerPlayer) && !com.jayptucker.heroesevolved.newpower.Casts.boss(t)) b.until += TANK_MORE;
        int left = (int) (b.until - time);
        b.anchor = b.anchor.add(0, .5, 0);
        Sore.noSwing(t, left);
        com.jayptucker.heroesevolved.hydro.HydroService.soak(t, left + TANK_SOAK);
        ForceMoves.show(b.owner, Piece.FORCE_MITT, t.position(), t.position(), left / 20.0, t, 3);
        sound(b.level, t.position(), SoundEvents.BUCKET_FILL, 1.2F, .8F);
    }

    /**
     * A bubble round someone about to blow holds the blast back for as long as its caster pays for it and stays within
     * {@link #REACTOR_REACH}; {@link #REACTOR_DEFUSE_TICKS} of it defuse them. False when the bubble has ended.
     */
    private static boolean holdReactor(Bubble b, long time) {
        ServerPlayer p = b.owner;
        LivingEntity t = b.target;
        if (b.reactorFrom < 0) b.reactorFrom = time;
        boolean able = p.distanceToSqr(t) <= REACTOR_REACH * REACTOR_REACH && PowerRules.canAct(p);
        if (!able || !com.jayptucker.heroesevolved.energy.OverexertionService.drain(p, REACTOR_DRAIN * PowerBalance.costScale() / 20)) {
            if (able) PlayerEnergyService.refused(p);
            endBubble(b, true);
            p.displayClientMessage(Component.translatable("invisibility.heroesevolved.reactor_lost", t.getDisplayName())
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        b.until = Math.max(b.until, time + 2);
        RadiationService.holdBack(t);
        long held = time - b.reactorFrom;
        if (held >= REACTOR_DEFUSE_TICKS) {
            Vec3 c = ForceGeometry.bubbleCentre(t);
            RadiationService.defuse(t, REACTOR_CORE, p);
            endBubble(b, true);
            CameraShakePayload.sendAround(b.level, c, 24, .45F, 10);
            sound(b.level, c, SoundEvents.BEACON_DEACTIVATE, 1.5F, .7F);
            p.displayClientMessage(Component.translatable("invisibility.heroesevolved.reactor_defused", t.getDisplayName())
                    .withStyle(ChatFormatting.AQUA), true);
            return false;
        }
        if (held % 20 == 0) {
            Vec3 c = ForceGeometry.bubbleCentre(t);
            float k = held / (float) REACTOR_DEFUSE_TICKS;
            show(p, Piece.FORCE_RIPPLE, c, c.add(0, 1, 0), (float) ForceGeometry.bubbleRadius(t), t, false);
            sound(b.level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, .8F + k, .6F + .8F * k);
            p.displayClientMessage(Component.translatable("invisibility.heroesevolved.reactor_holding", t.getDisplayName(),
                    Math.round(k * 100)).withStyle(ChatFormatting.AQUA), true);
        }
        return true;
    }

    // ---------------------------------------------------------------- sealed explosives

    private static Entity explosiveInSight(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(CONTAIN_RANGE));
        HitResult wall = p.serverLevel().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p.serverLevel(), p, eye, end, new AABB(eye, end).inflate(1),
                e -> explosive(e) && e.isAlive(), .5F);
        return hit == null ? null : hit.getEntity();
    }

    /** Seal primed TNT or a TNT minecart where it is, for {@code ticks}. */
    public static void seal(ServerPlayer p, Entity e, int ticks) {
        boolean fresh = !SEALS.containsKey(e.getUUID());
        SEALS.put(e.getUUID(), new Seal(p, e, now(p), now(p) + ticks));
        e.setDeltaMovement(Vec3.ZERO);
        e.hurtMarked = true;
        Vec3 c = ForceGeometry.bubbleCentre(e);
        show(p, Piece.FORCE_BUBBLE, c, c, (float) ForceGeometry.bubbleRadius(e), e, true);
        if (fresh) sound(p.serverLevel(), c, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.6F);
    }

    private static void endSeal(Seal s, boolean pop) {
        SEALS.remove(s.body.getUUID(), s);
        if (!pop) return;
        Vec3 c = ForceGeometry.bubbleCentre(s.body);
        show(s.owner, Piece.FORCE_SHATTER, c, c, (float) ForceGeometry.bubbleRadius(s.body), s.body, false);
        sound(s.level, c, SoundEvents.GLASS_BREAK, .9F, 1.5F);
    }

    private static void tickSeals(long time) {
        for (Seal s : List.copyOf(SEALS.values())) {
            Entity e = s.body;
            if (e.isRemoved() || e.level() != s.level || s.owner.isRemoved()) { SEALS.remove(e.getUUID(), s); continue; }
            Vec3 c = ForceGeometry.bubbleCentre(e);
            float r = (float) ForceGeometry.bubbleRadius(e);
            if (time >= s.until) {
                endSeal(s, false);
                show(s.owner, Piece.FORCE_RIPPLE, c, c.add(0, 1, 0), r, e, false);
                continue;
            }
            e.setDeltaMovement(Vec3.ZERO);
            if (e.position().distanceToSqr(s.anchor) > .0025) e.setPos(s.anchor);
            e.hurtMarked = true;
            if ((time - s.began) % 10 == 0 && time != s.began) show(s.owner, Piece.FORCE_BUBBLE, c, c, r, e, true);
        }
    }

    // ---------------------------------------------------------------- blasts inside a bubble

    /**
     * A blast that goes off inside a bubble (a held creeper, sealed TNT) is held in if it is no bigger than
     * {@link #blastHold}: nothing outside the bubble is broken or hurt, and the bubble is spent. A bigger blast bursts
     * it and goes on. Runs first, so village repairs and the other listeners never see the blocks it kept.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void blast(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Explosion blast = event.getExplosion();
        Vec3 at = blast.center();
        Entity source = blast.getDirectSourceEntity();
        for (Bubble b : List.copyOf(BUBBLES.values())) {
            if (b.shelter || b.level != level || b.target != source && !inside(at, b.target)) continue;
            boolean held = holdBlast(event, b.owner, b.target);
            endBubble(b, true);
            if (held) return;
        }
        for (Seal s : List.copyOf(SEALS.values())) {
            if (s.level != level || s.body != source && !inside(at, s.body)) continue;
            boolean held = holdBlast(event, s.owner, s.body);
            endSeal(s, true);
            if (held) return;
        }
    }
    private static boolean inside(Vec3 at, Entity e) {
        double r = ForceGeometry.bubbleRadius(e) + .25;
        return at.distanceToSqr(ForceGeometry.bubbleCentre(e)) <= r * r;
    }
    private static boolean holdBlast(ExplosionEvent.Detonate event, ServerPlayer owner, Entity body) {
        float radius = event.getExplosion().radius();
        int hold = blastHold(owner);
        if (radius > hold + 1e-3) {
            owner.displayClientMessage(Component.translatable("invisibility.heroesevolved.blast_burst", hold,
                    (int) Math.ceil(radius)).withStyle(ChatFormatting.RED), true);
            return false;
        }
        Vec3 c = ForceGeometry.bubbleCentre(body);
        double r = ForceGeometry.bubbleRadius(body);
        event.getAffectedBlocks().clear();
        event.getAffectedEntities().removeIf(e -> e != body && e.getBoundingBox().getCenter().distanceToSqr(c) > r * r);
        ServerLevel level = (ServerLevel) body.level();
        show(owner, Piece.FORCE_RIPPLE, c, c.add(0, 1, 0), (float) r * 1.6F, null, false);
        CameraShakePayload.sendAround(level, c, 12, .2F, 5);
        sound(level, c, SoundEvents.WIND_CHARGE_BURST.value(), 1.2F, .6F);
        owner.displayClientMessage(Component.translatable("invisibility.heroesevolved.blast_held").withStyle(ChatFormatting.AQUA), true);
        Outside.keep(owner, c, radius);
        return true;
    }

    private static void hold(LivingEntity t, Vec3 anchor) {
        t.setDeltaMovement(Vec3.ZERO);
        t.resetFallDistance();
        if (t instanceof Mob mob) mob.getNavigation().stop();
        if (t.position().distanceToSqr(anchor) > .0025) {
            if (t instanceof ServerPlayer sp) sp.connection.teleport(anchor.x, anchor.y, anchor.z, sp.getYRot(), sp.getXRot());
            else t.teleportTo(anchor.x, anchor.y, anchor.z);
        }
        t.hurtMarked = true;
    }

    private static void finishCrush(Bubble b) {
        LivingEntity t = b.target;
        ServerPlayer p = b.owner;
        double held = Math.min(6, (b.crushAt - b.began) / 20.0);
        float damage = (float) ((5 + 1.4 * level(p) + Math.min(4, held)) * b.crushScale * Panes.nowhere(p, b.found.clear(now(p))));
        Vec3 centre = ForceGeometry.bubbleCentre(t);
        endBubble(b, true);
        hurt(p, t, damage);
        CameraShakePayload.sendAround(b.level, centre, 16, .35F, 6);
        sound(b.level, centre, SoundEvents.WIND_CHARGE_BURST.value(), 1, 1.3F);
        if (has(p, InvisibilitySkills.PRESSURE_CHAIN)) {
            show(p, Piece.FORCE_GOES, centre, centre.add(0, 1, 0), 4, null, false);
            for (LivingEntity near : b.level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(4),
                    e -> e != t && foe(p, e) && e.position().distanceTo(centre) <= 4)) {
                hurt(p, near, damage * .5F);
                throwAway(near, near.position().subtract(centre).multiply(1, 0, 1).normalize().scale(1.1).add(0, .45, 0));
            }
        }
    }

    private static void tickRoll(Bubble b, long time) {
        LivingEntity t = b.target;
        ServerPlayer p = b.owner;
        Vec3 step = SpeedService.swept(t, b.roll.scale(ROLL_SPEED)).subtract(t.position());
        boolean struck = step.lengthSqr() < .09;
        if (!struck) {
            b.anchor = t.position().add(step);
            hold(t, b.anchor);
        }
        Vec3 centre = ForceGeometry.bubbleCentre(t);
        double radius = ForceGeometry.bubbleRadius(t);
        for (LivingEntity other : b.level.getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(radius + .6),
                e -> e != t && foe(p, e) && !b.rolledOver.contains(e.getId()))) {
            b.rolledOver.add(other.getId());
            hurt(p, other, 5 + level(p));
            throwAway(other, b.roll.scale(1.2).add(0, .5, 0));
            sound(b.level, other.position(), SoundEvents.AMETHYST_BLOCK_HIT, 1.2F, .8F);
        }
        if ((time - b.rollUntil + ROLL_TICKS) % 10 == 0)
            show(p, Piece.FORCE_BUBBLE, centre, centre.add(b.roll), (float) radius, t, true);
        if (struck || time >= b.rollUntil) {
            endBubble(b, true);
            hurt(p, t, 4 + level(p) + (struck ? 3 : 0));
            throwAway(t, b.roll.scale(struck ? .2 : .8).add(0, .3, 0));
        }
    }

    // ================================================================ Projectiles

    private static boolean hostileShot(ServerPlayer owner, Projectile shot) {
        if (shot.isRemoved() || shot.getDeltaMovement().lengthSqr() < .04) return false;
        Entity shooter = shot.getOwner();
        return !(shooter instanceof LivingEntity living && friend(owner, living));
    }

    // ================================================================ Tree actives: Pinpoint, Force Disc

    static boolean pinpoint(ServerPlayer p) {
        LivingEntity t = Targeting.livingEntityInSight(p, PINPOINT_RANGE, e -> foe(p, e));
        if (t == null) return ForceMoves.refuse(p, "invisibility.heroesevolved.nobody");
        SetPiecePayload.send(p.serverLevel(), Piece.FORCE_BEAD, ForceMoves.hand(p), ForceGeometry.bubbleCentre(t), 1, t);
        ArmPosePayload.show(p, ArmPose.FORCE_THROW, 12);
        hurt(p, t, (float) ((4 + .8F * level(p)) * Panes.nowhere(p, !Panes.shining(p))));
        Bubble b = BUBBLES.get(t.getUUID());
        if ((b == null || b.shelter) && !com.jayptucker.heroesevolved.newpower.Casts.boss(t)) throwAway(t, new Vec3(0, 1.05, 0));
        sound(p.serverLevel(), t.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 2F);
        InvisibilityService.gives(p);
        return true;
    }

    static boolean disc(ServerPlayer p) {
        if (p.isPassenger()) return false;
        Pane pane = Panes.put(new Pane(p, Pane.Kind.FLOOR, p.position(), new Vec3(0, 1, 0), 1.8, 1.8, ForceMoves.most(p), DISC_TICKS));
        DISCS.put(p.getUUID(), new Disc(p, pane));
        ArmPosePayload.show(p, ArmPose.FORCE_RIDE, 14);
        sound(p.serverLevel(), p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, 1.7F);
        return true;
    }
    public static boolean endDisc(ServerPlayer p) {
        Disc d = DISCS.remove(p.getUUID());
        if (d == null) return false;
        Panes.end(d.pane, 0);
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
        return true;
    }
    private static void tickDiscs() {
        for (Disc d : List.copyOf(DISCS.values())) {
            ServerPlayer p = d.owner;
            if (d.pane.gone || p.isRemoved() || !PowerRules.canAct(p) || p.isPassenger() || p.isShiftKeyDown()) { endDisc(p); continue; }
            Vec3 look = p.getLookAngle();
            Vec3 velocity = new Vec3(look.x, Mth.clamp(look.y, -.7, .7), look.z).normalize().scale(DISC_SPEED);
            p.setDeltaMovement(velocity);
            if (d.pane.age() % 8 == 0) ArmPosePayload.show(p, ArmPose.FORCE_RIDE, 14);
            p.resetFallDistance();
            p.hurtMarked = true;
            if (p.connection != null) p.connection.send(new ClientboundSetEntityMotionPacket(p));
        }
    }

    // ================================================================ tick, events, cleanup

    public static void tick(MinecraftServer server) {
        long time = server.overworld().getGameTime();
        Panes.PANES.tick(server);
        Bridges.tick(time);
        tickBubbles(time);
        tickSeals(time);
        tickDiscs();
        ForceHidden.tick(server);
        Sore.tick(time);
        HiddenThings.tick(time);
        Outside.tick(time);
        // The actives of December 2026, each in its own class, on this one tick.
        Blindfold.tick(time);
        SkippingLens.tick(time);
        PressureMine.tick(time);
        NET_READY.values().removeIf(t -> t <= time);
    }
    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    /**
     * Shells take blows whole until they shatter: a shelter's shell every blast and every blow but a friend's, the Lens
     * Shield whatever comes at it from the front (blasts included). What a spent shell can't take gets through.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void damage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        DamageSource harm = event.getSource();
        Entity source = harm.getEntity();
        // A held foe cannot reach out of its bubble.
        if (source instanceof LivingEntity attacker && contained(attacker) && attacker != victim) { event.setCanceled(true); return; }
        if (Sore.stops(event)) return;
        // A dodge comes first: the blow misses them and never gets as far as a pane. (FightingStyles.incoming listens at HIGH too, and which
        // of the two is asked first is whichever class the loader found first.)
        if (victim instanceof ServerPlayer dodger && com.jayptucker.heroesevolved.combat.StyleMotion.evades(dodger, harm)) return;
        if (event.getAmount() <= 0 || !guarded(harm)) return;
        Vec3 from = harm.getSourcePosition();
        boolean blast = harm.is(DamageTypeTags.IS_EXPLOSION);
        if (BUBBLES.get(victim.getUUID()) instanceof Bubble b && b.shelter && (blast || !(source instanceof LivingEntity l && friend(b.owner, l)))) {
            float through = wear(b, event.getAmount(), from);
            if (through <= 0) { event.setCanceled(true); return; }
            event.setAmount(through);
        }
        Panes.takes(event);
    }

    /** An Entropy with Nothing Holds has laid a hand on it: what shells {@code t} is suddenly old, and its next blow breaks it. */
    public static void corrode(LivingEntity t) {
        if (t instanceof ServerPlayer p) for (Pane q : Panes.theirs(p)) q.found.all(now(p));
        if (BUBBLES.get(t.getUUID()) instanceof Bubble b && b.shelter) b.found.all(now(b.owner));
    }

    /** Harm a shell can stand in front of: it comes from somewhere, and it is the kind a shield blocks. */
    static boolean guarded(DamageSource harm) {
        return harm.getSourcePosition() != null && !harm.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !harm.is(DamageTypeTags.BYPASSES_SHIELD);
    }

    /** What a shot stopped in flight takes out of a shell: an arrow's or trident's own damage, otherwise {@link #SHOT_WEAR}. */
    static float shotWear(Projectile shot) {
        if (shot instanceof AbstractArrow arrow) return (float) Math.max(1, Math.ceil(shot.getDeltaMovement().length() * arrow.getBaseDamage()));
        return SHOT_WEAR;
    }

    /**
     * A blast a shell took whole doesn't throw whoever it covers either. Vanilla hurts before it throws, so a shell
     * that blast broke is already gone and the throw lands.
     */
    @SubscribeEvent public static void knockback(ExplosionKnockbackEvent event) {
        Entity e = event.getAffectedEntity();
        if (e instanceof LivingEntity l && sheltered(l)
                || e instanceof LivingEntity body && Panes.behind(body, event.getExplosion().center()))
            event.setKnockbackVelocity(Vec3.ZERO);
    }

    /** Safety Net: they, or a friend near them, come down a long way, and there's a pane there. Once every ten seconds. */
    @SubscribeEvent public static void fall(LivingFallEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || event.getDistance() < 6) return;
        LivingEntity who = event.getEntity();
        for (ServerPlayer p : level.players()) {
            if (who != p && (!(who instanceof ServerPlayer) && !friend(p, who) || who instanceof ServerPlayer && !friend(p, who) || who.distanceTo(p) > 32) || riding(p)
                    || !has(p, InvisibilitySkills.SAFETY_NET) || NET_READY.containsKey(p.getUUID()) || !ForceMoves.mine(p)) continue;
            NET_READY.put(p.getUUID(), now(p) + NET_COOLDOWN);
            event.setDamageMultiplier(0);
            event.setDistance(0);
            show(p, Piece.FORCE_SMACK, who.position().add(0, .05, 0), who.position().add(0, 1, 0), 1.8, null, false);
            sound(level, who.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.7F);
            who.setDeltaMovement(who.getDeltaMovement().multiply(1, 0, 1).add(0, .35, 0));
            who.hurtMarked = true;
            return;
        }
    }

    public static void forget(ServerPlayer p) {
        com.jayptucker.heroesevolved.newpower.Casts.forget(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.INVISIBILITY_ID);
        Panes.PANES.forget(p);
        ForceHidden.forget(p);
        ForceSkills.forget(p);
        HiddenThings.forget(p);
        Outside.forget(p);
        DISCS.remove(p.getUUID());
        NET_READY.remove(p.getUUID());
        BUBBLES.values().removeIf(b -> b.owner == p || b.target == p);
        SEALS.values().removeIf(s -> s.owner == p);
        Bridges.off(p);
        Blindfold.forget(p);
        SkippingLens.forget(p);
        PressureMine.forget(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        Bridges.clear(); Panes.PANES.clear(); Sore.clear(); ForceHidden.clear(); ForceSkills.clear(); HiddenThings.clear(); Outside.clear();
        BUBBLES.clear(); SEALS.clear(); DISCS.clear(); NET_READY.clear();
    }
}
