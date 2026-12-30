package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.shapeshift.SeenParts;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * How a mimic gets about: however anybody near them does. Behind somebody, they're as fast as they are (Keep Up); near somebody who's in the
 * air, they can be too (Come Along); and what they've watched a creature do for two seconds, they can do for thirty (Same Feet). It works
 * whoever they're being. Two at Once is here as well: the last one they were, lent back to them, for how that one gets about.
 */
public final class MimicTravel {
    public static final int KEEP_UP = 3, COME_ALONG = 6, SAME_FEET = 10;
    /** How near somebody has to be to run behind; how much faster it can make them; how near a flyer has to be, and how long they've got when it isn't. */
    public static final double BEHIND = 10, FASTEST = 3, ALONG = 10, FLYING = 2;
    public static final int GETS_DOWN = 100, WATCHES = 40, HAS_FEET = 600;
    /** How far a sprint goes in a tick for each point of speed. */
    private static final double STRIDE = 2.158;
    private static final ResourceLocation KEEPS = Glimpses.id("mimic_keeps_up"), LINE = Glimpses.id("mimic_conga"), WINGS = Glimpses.id("mimic_along"), FEET = Glimpses.id("mimic_feet"), CLIMBING = Glimpses.id("mimic_climbs");
    private MimicTravel() {}

    /** The ways creatures have of getting about. */
    public enum Way {
        HOPS, SWIMS, CLIMBS, FLOATS, RUNS, FIRE, FIRM;
        static Way of(Entity e) {
            return switch (e) {
                case Spider s -> CLIMBS;
                case Goat g -> HOPS; case Rabbit r -> HOPS; case Frog f -> HOPS; case MagmaCube m -> FIRE; case Slime s -> HOPS;
                case WaterAnimal w -> SWIMS; case Turtle t -> SWIMS; case Drowned d -> SWIMS; case Guardian g -> SWIMS;
                case Chicken c -> FLOATS; case Phantom p -> FLOATS; case Parrot p -> FLOATS; case Bat b -> FLOATS; case Bee b -> FLOATS;
                case AbstractHorse h -> RUNS; case Wolf w -> RUNS; case Cat c -> RUNS; case Ocelot o -> RUNS; case Fox f -> RUNS;
                case Strider s -> FIRE; case Blaze b -> FIRE;
                case IronGolem g -> FIRM; case Ravager r -> FIRM; case Hoglin h -> FIRM;
                default -> null;
            };
        }
        String key() { return "mimicry.heroesevolved.feet." + name().toLowerCase(java.util.Locale.ROOT); }
    }
    private static final class Feet {
        final Way way; long until;
        Feet(Way way, long until) { this.way = way; this.until = until; }
    }
    private static final Map<UUID, Feet> HAS = new HashMap<>();
    private record Watching(int who, int ticks) {}
    private static final Map<UUID, Watching> WATCHED = new HashMap<>();
    /** Whoever they're running behind, and until when that counts. */
    private record Keeps(LivingEntity who, long until) {}
    private static final Map<UUID, Keeps> KEEPING = new HashMap<>();
    /** When whoever they were flying with was last near. */
    private static final Map<UUID, Long> ALONGSIDE = new HashMap<>();

    static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) tick(p);
    }
    /** (Game-test players aren't in the list: the tests call it themselves.) */
    public static void tick(ServerPlayer p) {
        if (!MimicryService.isMimic(p) || p.isSpectator() || !PowerRules.canAct(p)) { if (has(p)) forget(p); return; }
        int level = MimicMoves.level(p);
        if (level >= KEEP_UP) keepUp(p);
        if (p.tickCount % 5 == 0) {
            if (level >= COME_ALONG) comeAlong(p);
            if (level >= SAME_FEET) watch(p);
            if (SkillTreeService.has(p, MimicSkills.TWO_AT_ONCE)) twoAtOnce(p);
        }
        wears(p);
    }
    private static boolean has(ServerPlayer p) { return HAS.containsKey(p.getUUID()) || KEEPING.containsKey(p.getUUID()) || ALONGSIDE.containsKey(p.getUUID()); }

    // ---- Keep Up
    /** How far {@code e} went this tick, along the ground. */
    static Vec3 went(LivingEntity e) {
        Entity body = e.getRootVehicle();
        Vec3 v = body instanceof ServerPlayer q ? q.getKnownMovement() : new Vec3(body.getX() - body.xo, 0, body.getZ() - body.zo);
        return v.multiply(1, 0, 1);
    }
    private static LivingEntity ahead(ServerPlayer p) {
        Vec3 way = MimicMoves.forward(p);
        LivingEntity best = null;
        double fastest = .1;
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(BEHIND), t -> t != p && t.isAlive() && !t.isSpectator() && !t.isPassengerOfSameVehicle(p))) {
            Vec3 to = t.position().subtract(p.position()).multiply(1, 0, 1), goes = went(t);
            double fast = goes.length();
            // Whoever's in front, and going their way.
            if (fast < fastest || to.dot(way) < -1.5 || goes.dot(way) < fast * .5 || !MimicMoves.sees(p, t)) continue;
            // Two of them can't each be behind the other.
            if (t instanceof ServerPlayer q && KEEPING.get(q.getUUID()) instanceof Keeps k && k.who == p && k.until >= Glimpses.now(p)) continue;
            fastest = fast; best = t;
        }
        return best;
    }
    private static void keepUp(ServerPlayer p) {
        long now = Glimpses.now(p);
        Keeps had = KEEPING.get(p.getUUID());
        if (!p.isSprinting() || p.isPassenger() || p.isFallFlying()) { if (had != null) { KEEPING.remove(p.getUUID()); modify(p, Attributes.MOVEMENT_SPEED, KEEPS, 0, Operation.ADD_MULTIPLIED_TOTAL); modify(p, Attributes.MOVEMENT_SPEED, LINE, 0, Operation.ADD_MULTIPLIED_TOTAL); } return; }
        LivingEntity t = ahead(p);
        if (t != null) {
            KEEPING.put(p.getUUID(), new Keeps(t, now + 12));
            var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed == null) return;
            double mine = speed.getModifier(KEEPS) == null ? 0 : speed.getModifier(KEEPS).amount(), plain = speed.getValue() / (1 + mine) * STRIDE;
            double wants = Mth.clamp(went(t).length() * 1.06 / Math.max(.05, plain) - 1, 0, FASTEST);
            // A step at a time, so it's not a jerk each time they put a foot wrong.
            double next = mine + Mth.clamp(wants - mine, -.12, .12);
            if (Math.abs(next - mine) > .01) modify(p, Attributes.MOVEMENT_SPEED, KEEPS, next, Operation.ADD_MULTIPLIED_TOTAL);
            if (had == null) MimicMoves.show(p, Piece.MIMIC_KEEPS_UP, t.position(), p.position(), 1, p, t.getId());
        } else if (had != null && now > had.until) { KEEPING.remove(p.getUUID()); modify(p, Attributes.MOVEMENT_SPEED, KEEPS, 0, Operation.ADD_MULTIPLIED_TOTAL); }
        MimicHidden.conga(p, inLine(p));
        modify(p, Attributes.MOVEMENT_SPEED, LINE, MimicHidden.dancing(p) ? .2 : 0, Operation.ADD_MULTIPLIED_TOTAL);
    }
    /** Everybody in the line they're in, from whoever's at the front of it. */
    static List<ServerPlayer> inLine(ServerPlayer p) {
        ServerPlayer front = p;
        Set<ServerPlayer> seen = new HashSet<>();
        while (seen.add(front) && KEEPING.get(front.getUUID()) instanceof Keeps k && k.who instanceof ServerPlayer q) front = q;
        List<ServerPlayer> out = new java.util.ArrayList<>(List.of(front));
        for (int i = 0; i < out.size() && out.size() < 24; i++) for (ServerPlayer q : p.serverLevel().players())
            if (!out.contains(q) && KEEPING.get(q.getUUID()) instanceof Keeps k && k.who == out.get(i)) out.add(q);
        return out;
    }
    public static boolean keepsUp(ServerPlayer p) { return KEEPING.containsKey(p.getUUID()); }

    // ---- Come Along
    /** Whether {@code e} is up in the air under its own power, and big enough to follow. */
    static boolean flies(LivingEntity e) {
        if (e instanceof ServerPlayer q) return !wings(q) && (q.getAbilities().flying || q.isFallFlying() || FlightService.hasActiveSession(q) || Soaring.ride(q) != null);
        if (e.onGround() || e.isInWater()) return false;
        if (e instanceof FlyingMob || e instanceof Blaze || e instanceof Vex) return true;
        var gifted = com.jayptucker.heroesevolved.gifted.GiftedMobs.of(e instanceof net.minecraft.world.entity.Mob m ? m : null);
        return gifted != null && e.isNoGravity();
    }
    private static boolean wings(ServerPlayer p) { return ALONGSIDE.containsKey(p.getUUID()) && p.getAbilities().flying && !p.isCreative(); }
    private static void comeAlong(ServerPlayer p) {
        if (p.isCreative()) return;
        LivingEntity with = null;
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(ALONG), t -> t != p && t.isAlive() && t.distanceToSqr(p) <= ALONG * ALONG && flies(t))) { with = t; break; }
        long now = Glimpses.now(p);
        Long last = ALONGSIDE.get(p.getUUID());
        if (with != null) {
            ALONGSIDE.put(p.getUUID(), now);
            if (last == null) {
                modify(p, NeoForgeMod.CREATIVE_FLIGHT, WINGS, 1, Operation.ADD_VALUE);
                p.onUpdateAbilities();
                MimicMoves.tell(p, "mimicry.heroesevolved.come_along", with.getDisplayName());
                MimicMoves.show(p, Piece.MIMIC_KEEPS_UP, with.position(), p.position(), 2, p, with.getId());
            }
        } else if (last != null) {
            int left = (int) (GETS_DOWN - (now - last));
            if (left <= 0 || p.onGround()) { grounded(p); return; }
            if (left % 20 < 5) { MimicMoves.say(p, "mimicry.heroesevolved.gets_down", (left + 19) / 20); MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .6F, .6F + left / 200F); }
        } else return;
        if (p.getAbilities().flying && !OverexertionService.drain(p, FLYING / 4)) grounded(p);
    }
    private static void grounded(ServerPlayer p) {
        if (ALONGSIDE.remove(p.getUUID()) == null) return;
        modify(p, NeoForgeMod.CREATIVE_FLIGHT, WINGS, 0, Operation.ADD_VALUE);
        if (p.mayFly()) return;
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        p.resetFallDistance();
        if (!p.onGround() && p.isAlive()) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false));
    }
    public static boolean along(ServerPlayer p) { return ALONGSIDE.containsKey(p.getUUID()); }

    // ---- Same Feet
    private static void watch(ServerPlayer p) {
        LivingEntity t = MimicMoves.lookedAt(p, 14, x -> Way.of(x) != null);
        Watching had = WATCHED.get(p.getUUID());
        if (t == null) { WATCHED.remove(p.getUUID()); return; }
        int ticks = had != null && had.who == t.getId() ? had.ticks + 5 : 5;
        WATCHED.put(p.getUUID(), new Watching(t.getId(), ticks));
        if (ticks < WATCHES) return;
        Way way = Way.of(t);
        Feet f = HAS.get(p.getUUID());
        if (f != null && f.way == way && f.until - Glimpses.now(p) > 200) return;
        WATCHED.put(p.getUUID(), new Watching(t.getId(), -200));
        feet(p, way, HAS_FEET);
        MimicMoves.tell(p, way.key(), t.getDisplayName());
        MimicMoves.show(p, Piece.MIMIC_FEET, t.position(), p.position(), way.ordinal(), p, t.getId());
    }
    /** For {@code ticks} they get about this way. */
    public static void feet(ServerPlayer p, Way way, int ticks) {
        Feet old = HAS.get(p.getUUID());
        if (old != null && old.way != way) takesOff(p, old.way);
        HAS.put(p.getUUID(), new Feet(way, Math.max(old != null && old.way == way ? old.until : 0, Glimpses.now(p) + ticks)));
        wears(p);
        MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, 1.7F);
    }
    public static Way feet(ServerPlayer p) { Feet f = HAS.get(p.getUUID()); return f == null ? null : f.way; }
    private static void wears(ServerPlayer p) {
        Feet f = HAS.get(p.getUUID());
        if (f == null) return;
        if (Glimpses.now(p) >= f.until) { takesOff(p, f.way); HAS.remove(p.getUUID()); return; }
        switch (f.way) {
            case HOPS -> { modify(p, Attributes.JUMP_STRENGTH, FEET, .24, Operation.ADD_VALUE); modify(p, Attributes.SAFE_FALL_DISTANCE, FEET, 6, Operation.ADD_VALUE); }
            case SWIMS -> { modify(p, NeoForgeMod.SWIM_SPEED, FEET, .8, Operation.ADD_MULTIPLIED_BASE); modify(p, Attributes.WATER_MOVEMENT_EFFICIENCY, FEET, 1, Operation.ADD_VALUE); keeps(p, MobEffects.WATER_BREATHING); }
            // Nothing's any different about their step: it's only there so that their own client knows ({@link #climbs}).
            case CLIMBS -> { var step = p.getAttribute(Attributes.STEP_HEIGHT); if (step != null && !step.hasModifier(CLIMBING)) step.addTransientModifier(new AttributeModifier(CLIMBING, 0, Operation.ADD_VALUE)); }
            case FLOATS -> { if (!p.isShiftKeyDown()) keeps(p, MobEffects.SLOW_FALLING); }
            case RUNS -> modify(p, Attributes.MOVEMENT_SPEED, FEET, .3, Operation.ADD_MULTIPLIED_BASE);
            case FIRE -> { keeps(p, MobEffects.FIRE_RESISTANCE); p.clearFire(); }
            case FIRM -> { modify(p, Attributes.KNOCKBACK_RESISTANCE, FEET, .8, Operation.ADD_VALUE); modify(p, Attributes.STEP_HEIGHT, FEET, .5, Operation.ADD_VALUE); }
        }
    }
    private static void keeps(ServerPlayer p, Holder<MobEffect> effect) {
        MobEffectInstance has = p.getEffect(effect);
        if (has == null || has.getDuration() < 8 && has.getDuration() >= 0) p.addEffect(new MobEffectInstance(effect, 25, 0, true, false));
    }
    private static void takesOff(ServerPlayer p, Way way) {
        switch (way) {
            case HOPS -> { modify(p, Attributes.JUMP_STRENGTH, FEET, 0, Operation.ADD_VALUE); modify(p, Attributes.SAFE_FALL_DISTANCE, FEET, 0, Operation.ADD_VALUE); }
            case SWIMS -> { modify(p, NeoForgeMod.SWIM_SPEED, FEET, 0, Operation.ADD_VALUE); modify(p, Attributes.WATER_MOVEMENT_EFFICIENCY, FEET, 0, Operation.ADD_VALUE); }
            case CLIMBS -> { var step = p.getAttribute(Attributes.STEP_HEIGHT); if (step != null) step.removeModifier(CLIMBING); }
            case RUNS -> modify(p, Attributes.MOVEMENT_SPEED, FEET, 0, Operation.ADD_VALUE);
            case FIRM -> { modify(p, Attributes.KNOCKBACK_RESISTANCE, FEET, 0, Operation.ADD_VALUE); modify(p, Attributes.STEP_HEIGHT, FEET, 0, Operation.ADD_VALUE); }
            default -> { }
        }
    }
    /** Asked on both sides ({@code mixin/PartsClimbMixin}): they've a spider's feet, and there's a wall. */
    public static boolean climbs(LivingEntity body) {
        if (!(body instanceof Player p) || p.isSpectator() || p.onGround() && !p.horizontalCollision) return false;
        var step = p.getAttribute(Attributes.STEP_HEIGHT);
        return step != null && step.hasModifier(CLIMBING) && SeenParts.wall(p);
    }

    /** One modifier of ours, set to {@code by} (or away, at 0). */
    private static void modify(ServerPlayer p, Holder<Attribute> what, ResourceLocation id, double by, Operation how) {
        var attribute = p.getAttribute(what);
        if (attribute == null) return;
        AttributeModifier had = attribute.getModifier(id);
        if (by == 0 ? had == null : had != null && Math.abs(had.amount() - by) < 1e-6) return;
        attribute.removeModifier(id);
        if (by != 0) attribute.addTransientModifier(new AttributeModifier(id, by, how));
    }

    // ---- Two at Once
    /** While they're somebody, whoever they were before that comes along too: that one's passive, and how that one gets about. */
    private static void twoAtOnce(ServerPlayer p) {
        ResourceLocation being = MimicryService.channel(p), other = being == null ? null : MimicryService.before(p, being);
        if (other != null) MimicryService.standing(p, other, 20);
    }

    static void forget(ServerPlayer p) {
        Feet f = HAS.remove(p.getUUID());
        if (f != null) takesOff(p, f.way);
        WATCHED.remove(p.getUUID());
        if (KEEPING.remove(p.getUUID()) != null) { modify(p, Attributes.MOVEMENT_SPEED, KEEPS, 0, Operation.ADD_VALUE); modify(p, Attributes.MOVEMENT_SPEED, LINE, 0, Operation.ADD_VALUE); }
        grounded(p);
    }
    static void clear() { HAS.clear(); WATCHED.clear(); KEEPING.clear(); ALONGSIDE.clear(); }
}
