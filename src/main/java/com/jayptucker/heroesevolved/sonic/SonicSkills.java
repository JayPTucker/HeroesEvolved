package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.sonic.Note.Kind;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.sonic.SonicMoves.*;

/**
 * Sonic Resonance's skill tree: <b>Resonant Breaker</b> (louder), <b>Echo Cartographer</b> (hearing it first) and <b>Harmonist</b>
 * (other people). What's passive is read where it matters ({@link Notes}, {@link Cries}, {@link Walls}, {@link Listening}); the skills
 * with a key of their own are here, and in {@link Slapback}, {@link Counterpoint} and {@link StandingWave}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SonicSkills {
    private static final String P = "sonic_resonance_";
    public static final String BRACED_VOICE = P + "0_0", FEEDBACK_LOOP = P + "0_2", DUET = P + "duet", HIGH_C = P + "high_c", ROUND = P + "round", BELL_JAR = P + "bell_jar",
            DA_CAPO = P + "da_capo", FULL_CHOIR = P + "full_choir", SHAKE_TO_DUST = P + "shake_to_dust", RESONANT_BREAKER = P + "resonant_breaker",
            PERFECT_PITCH = P + "1_0", GOOD_EAR = P + "good_ear", PASS_IT_ROUND = P + "pass_it_round", DEEP_ECHO = P + "deep_echo", OWN_GOAL = P + "own_goal", CARTOGRAPHER = P + "cartographer",
            SYMPATHETIC = P + "2_0", SUSTAIN = P + "2_2", SING_ALONG = P + "sing_along", ECHO = P + "echo", IN_THE_ROUND = P + "in_the_round", HARMONIST = P + "harmonist";
    public static final int QUIET_RADIUS = 6, DISSONANCE_RADIUS = 8, GUARD_TICKS = 100, QUIET_TICKS = 200, LOST_TICKS = 80;
    public static final double GUARD_RADIUS = 3.5;

    private record Field(ServerPlayer owner, ServerLevel level, Vec3 center, long start, long until) {}
    private static final Map<UUID, Field> GUARDS = new HashMap<>(), QUIETS = new HashMap<>();
    /** Mobs in a Quiet Zone, or that can't tell which noise is them: they can't pick a target until then. */
    private static final Map<UUID, Long> HUSHED = new HashMap<>();
    /** What a howl has sent each of them off to look at, and until when. */
    private record Lost(Mob who, Vec3 to, long until) {}
    private static final List<Lost> LOST = new ArrayList<>();
    private static final Set<Integer> ROUNDED = new HashSet<>();
    /** When a foe's own noise last made a ring (Own Goal). */
    private static final Map<UUID, Long> GOALS = new HashMap<>();
    private SonicSkills() {}

    /** A node's own key, by what it's called. */
    public static AbilityAction action(SkillCatalog.Node node) {
        String what = node.id().substring(P.length());
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> !c.player().isSpectator() && canUse(c.player(), what))
                .activate(c -> activate(c.player(), what)).build();
    }
    public static boolean canUse(ServerPlayer p, String what) {
        if (Notes.NOTES.spent(p)) return refuse(p, "sonic.heroesevolved.no_voice");
        if (p.isUnderWater() && !what.equals("echo_map")) return refuse(p, "sonic.heroesevolved.under_water");
        return switch (what) {
            case "0_1" -> shriekTarget(p) != null || refuse(p, "sonic.heroesevolved.nobody");
            case "counterpoint" -> Counterpoint.canUse(p);
            default -> true;
        };
    }
    public static boolean activate(ServerPlayer p, String what) {
        boolean cast = switch (what) {
            case "0_1" -> focusedShriek(p, tier(p));
            case "1_1" -> dissonantWave(p);
            case "2_1" -> resonantGuard(p);
            case "echo_map" -> echoMap(p);
            case "quiet_zone" -> quietZone(p);
            case "slapback" -> Slapback.cast(p, tier(p));
            case "counterpoint" -> Counterpoint.start(p, tier(p));
            default -> false;
        };
        if (cast && !what.equals("echo_map") && !what.equals("quiet_zone")) SonicHidden.noise(p);
        return cast;
    }

    private static LivingEntity shriekTarget(ServerPlayer p) {
        return Targeting.livingEntityInRange(p, ProjectileRanges.FOCUSED_SHRIEK, ClipContext.Fluid.NONE, t -> SonicService.canHit(p, t));
    }
    /** The whole voice through one point. If a ring's on them when it lands, that's a crossing. */
    static boolean focusedShriek(ServerPlayer p, int tier) {
        LivingEntity t = shriekTarget(p);
        if (t == null) return false;
        boolean crosses = Notes.inRing(p, t);
        SonicService.hit(p, t, 8 + tier);
        if (crosses) Notes.cross(p, t, 2);
        Casts.move(t, t.getDeltaMovement().add(p.getLookAngle().scale(1)).add(0, .15, 0));
        // Shown first, so the voice leaves the mouth where this gesture puts it.
        pose(p, ArmPose.SONIC_CUP, 14);
        SonicGeometry.show(p.serverLevel(), Piece.SONIC_SHRIEK, SonicGeometry.mouth(p, 1), middle(t), 1, p);
        sound(p, p.getEyePosition(), com.jayptucker.heroesevolved.sounds.ModSounds.SONIC_CRY.get(), .9F, 1.5F);
        sound(p, t.position(), SoundEvents.BELL_BLOCK, .8F, 2);
        Notes.voice(p);
        return true;
    }

    /** A howl. None of them can tell, for a while, which noise is the singer: they go and look at the nearest note. */
    static boolean dissonantWave(ServerPlayer p) {
        int n = 0;
        List<Note> left = Notes.left(p);
        for (LivingEntity t : foes(p, p.position().add(0, 1, 0), DISSONANCE_RADIUS)) {
            if (!p.hasLineOfSight(t) || ++n > 32) continue;
            SonicService.hit(p, t, 3);
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, LOST_TICKS, 1, false, false, true));
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false, true));
            if (!(t instanceof Mob m) || Casts.boss(t)) continue;
            HUSHED.put(m.getUUID(), Notes.now(p) + LOST_TICKS);
            m.setTarget(null);
            Note to = left.stream().min(java.util.Comparator.comparingDouble(q -> q.at.distanceToSqr(m.position()))).orElse(null);
            Vec3 at = to != null ? to.base : m.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(6).add(m.position());
            LOST.removeIf(l -> l.who == m);
            LOST.add(new Lost(m, at, Notes.now(p) + LOST_TICKS));
            m.getNavigation().moveTo(at.x, at.y, at.z, 1.1);
        }
        pose(p, ArmPose.SONIC_HOWL, 16);
        SonicGeometry.show(p.serverLevel(), Piece.SONIC_DISSONANCE, p.position(), p.position(), DISSONANCE_RADIUS, p);
        SonicService.voice(p, true);
        sound(p, p.getEyePosition(), SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 1.2F, .53F);
        sound(p, p.getEyePosition(), SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 1.2F, .56F);
        Notes.voice(p);
        return true;
    }

    /** Arms crossed, a low hum: shots go round them, and each one sends out a ring. */
    static boolean resonantGuard(ServerPlayer p) {
        long now = Notes.now(p);
        GUARDS.put(p.getUUID(), new Field(p, p.serverLevel(), p.position(), now, now + GUARD_TICKS));
        SonicGeometry.show(p.serverLevel(), Piece.SONIC_GUARD, p.position(), p.position(), GUARD_RADIUS, p);
        pose(p, ArmPose.SONIC_HUM, 24);
        sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, .6F);
        return true;
    }
    public static boolean guarding(ServerPlayer p) { return GUARDS.containsKey(p.getUUID()); }
    private static void rounds(ServerPlayer p) {
        Vec3 mid = p.position().add(0, 1, 0);
        for (Projectile s : p.serverLevel().getEntitiesOfClass(Projectile.class, new AABB(mid, mid).inflate(GUARD_RADIUS + 3), s -> !Notes.friendly(p, s))) {
            Vec3 v = s.getDeltaMovement(), to = mid.subtract(s.position());
            if (v.lengthSqr() < .02 || to.dot(v) <= 0 || to.length() - v.length() > GUARD_RADIUS || !ROUNDED.add(s.getId())) continue;
            // Round the nearer side of them, as hard as it was going.
            Vec3 side = v.cross(new Vec3(0, 1, 0)).normalize();
            if (to.dot(side) > 0) side = side.scale(-1);
            s.setDeltaMovement(v.normalize().add(side.scale(1.3)).normalize().scale(v.length()));
            s.hurtMarked = true;
            Notes.put(Note.once(p, Kind.ECHO, s.position()));
            sound(p, s.position(), SoundEvents.AMETHYST_BLOCK_HIT, 1, 1.4F);
        }
        if (ROUNDED.size() > 256) ROUNDED.clear();
    }

    /** One sweep. Ore shines, for them and nobody else; with Deep Echo it goes further, and every foe it goes past has a ring sent out of them. */
    static boolean echoMap(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        boolean deep = has(p, DEEP_ECHO);
        int radius = deep ? 20 : 12;
        BlockPos origin = p.blockPosition();
        List<BlockPos> ore = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius), origin.offset(radius, radius, radius)))
            if (q.distSqr(origin) <= radius * radius && level.hasChunkAt(q) && Listening.ore(level.getBlockState(q))) ore.add(q.immutable());
        ore.sort(java.util.Comparator.comparingDouble(q -> q.distSqr(origin)));
        List<BlockPos> shown = ore.subList(0, Math.min(ore.size(), com.jayptucker.heroesevolved.network.NoteOresPayload.MOST));
        Listening.shine(p, shown, 200);
        if (deep) for (LivingEntity t : foes(p, p.position(), radius)) Notes.put(Note.once(p, Kind.ECHO, t.position().add(0, .5, 0)));
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable("technique.heroesevolved.echo_map", ore.size()), true);
        SonicGeometry.show(level, Piece.NOTE_LISTEN, p.position(), p.position(), radius, p);
        pose(p, ArmPose.SONIC_LISTEN, 24);
        sound(p, p.position(), SoundEvents.SCULK_CLICKING, 1, .8F);
        return true;
    }

    /** A finger to the lips, and nobody hears anything in it. Monsters forget who they were after. */
    static boolean quietZone(ServerPlayer p) {
        long now = Notes.now(p);
        QUIETS.put(p.getUUID(), new Field(p, p.serverLevel(), p.position(), now, now + QUIET_TICKS));
        SonicGeometry.show(p.serverLevel(), Piece.SONIC_QUIET, p.position(), p.position(), QUIET_RADIUS, null);
        pose(p, ArmPose.SONIC_HUSH, 30);
        sound(p, p.position(), SoundEvents.SCULK_SHRIEKER_SHRIEK, .3F, 2);
        return true;
    }
    static boolean inQuiet(Level level, Vec3 at) {
        for (Field f : QUIETS.values()) if (f.level == level && f.center.distanceToSqr(at) <= QUIET_RADIUS * QUIET_RADIUS) return true;
        return false;
    }
    /** Whether a mob can't pick a target just now: it can't hear one. */
    /** Whether it's on its way there, and nowhere else. */
    private static boolean going(Lost l) {
        var path = l.who.getNavigation().getPath();
        return path != null && !path.isDone() && path.getTarget().closerToCenterThan(l.to, 2);
    }
    /** Where a howl has sent it, or null. */
    static Vec3 lost(Entity mob) { for (Lost l : LOST) if (l.who == mob) return l.to; return null; }
    public static boolean hushed(Entity mob) { return HUSHED.containsKey(mob.getUUID()); }

    // ---- Other people's noise
    /** Own Goal: a foe that swings, shoots or shouts sends out a ring of its own. */
    static void noise(ServerLevel level, LivingEntity by, Holder<GameEvent> what) {
        if (!Notes.any() || !what.is(GameEvent.PROJECTILE_SHOOT) && !what.is(GameEvent.ENTITY_ACTION) && !what.is(GameEvent.EXPLODE) && !what.is(GameEvent.PRIME_FUSE)) return;
        ownGoal(level, by);
    }
    private static void ownGoal(ServerLevel level, LivingEntity by) {
        long now = level.getServer().overworld().getGameTime();
        for (ServerPlayer p : Notes.singers()) {
            if (p.level() != level || by.distanceToSqr(p) > 32 * 32 || !has(p, OWN_GOAL) || !SonicService.canHit(p, by) || now - GOALS.getOrDefault(by.getUUID(), -1000L) < 20) continue;
            GOALS.put(by.getUUID(), now);
            Notes.put(Note.once(p, Kind.THEIRS, by.position().add(0, 1, 0)));
        }
    }
    /** Sing Along: a friend's blow on somebody who's in a ring is a crossing. And whoever swung has made a noise. */
    @SubscribeEvent public static void landed(LivingDamageEvent.Post event) {
        if (!Notes.any() || !(event.getSource().getEntity() instanceof LivingEntity by) || !(by.level() instanceof ServerLevel level) || event.getNewDamage() <= 0) return;
        LivingEntity t = event.getEntity();
        ownGoal(level, by);
        for (ServerPlayer p : Notes.singers()) {
            if (p == by || p.level() != level || !has(p, SING_ALONG) || !Allies.allied(p, by) || !SonicService.canHit(p, t) || !t.isAlive() || !Notes.canCross(p, t) || !Notes.inRing(p, t)) continue;
            after(p, 1, () -> { if (t.isAlive() && Notes.canCross(p, t)) Notes.cross(p, t, 2); });
            return;
        }
    }

    // ------------------------------------------------------------------

    static void tick(long now) {
        Slapback.tick(now);
        Counterpoint.tick(now);
        for (var entry : List.copyOf(GUARDS.entrySet())) {
            Field f = entry.getValue();
            if (now >= f.until || f.owner.isRemoved() || f.owner.level() != f.level || !mine(f.owner)) { GUARDS.remove(entry.getKey()); continue; }
            rounds(f.owner);
            if ((now - f.start) % 10 == 0) SonicGeometry.show(f.level, Piece.SONIC_GUARD, f.owner.position(), f.owner.position(), GUARD_RADIUS, f.owner);
            if ((now - f.start) % 16 == 15 && Casts.running(f.owner, SonicMoves.Hands.class) == null) pose(f.owner, ArmPose.SONIC_HUM, 24);
        }
        HUSHED.values().removeIf(until -> until < now);
        LOST.removeIf(l -> now >= l.until || !l.who.isAlive() || l.who.isRemoved());
        // Whatever it had in mind, it goes on looking.
        // (Its own idle stroll can send it somewhere else on the way, so not only when it stands.)
        if (now % 5 == 0) for (Lost l : LOST) if (l.who.getTarget() == null && !going(l) && l.who.position().distanceToSqr(l.to) > 4) l.who.getNavigation().moveTo(l.to.x, l.to.y, l.to.z, 1.1);
        if (now % 200 == 0) GOALS.values().removeIf(when -> now - when > 200);
        for (var entry : List.copyOf(QUIETS.entrySet())) {
            Field f = entry.getValue();
            if (now >= f.until || f.owner.isRemoved() || f.owner.level() != f.level) { QUIETS.remove(entry.getKey()); continue; }
            if ((now - f.start) % 10 == 0) SonicGeometry.show(f.level, Piece.SONIC_QUIET, f.center, f.center, QUIET_RADIUS, null);
            if (now % 5 != 0) continue;
            for (Mob mob : f.level.getEntitiesOfClass(Mob.class, new AABB(f.center, f.center).inflate(QUIET_RADIUS), m -> SonicService.canHit(f.owner, m)
                    && Targeting.reachSqr(m, f.center) <= QUIET_RADIUS * QUIET_RADIUS)) {
                mob.setTarget(null);
                HUSHED.put(mob.getUUID(), now + 6);
            }
        }
    }
    static void forget(ServerPlayer p) { GUARDS.remove(p.getUUID()); QUIETS.remove(p.getUUID()); Slapback.forget(p); Counterpoint.forget(p); }
    static void clear() { GUARDS.clear(); QUIETS.clear(); HUSHED.clear(); LOST.clear(); GOALS.clear(); ROUNDED.clear(); Slapback.clear(); Counterpoint.clear(); }
}
