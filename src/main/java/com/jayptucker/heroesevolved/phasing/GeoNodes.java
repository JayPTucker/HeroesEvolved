package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The tree: the skills on a key, and what the rest do at the moment a hole opens, takes somebody or shuts ({@link Pits} calls them).
 * Stone Skin, Seismic Sense, Wait and Listen and the metalbender's doors are {@link DensitySkills}'s.
 */
public final class GeoNodes {
    public static final String STACKED = "phasing_0_0", KNOW = "phasing_0_2", GAUNTLET = "phasing_0_1", HOMESICK = "phasing_homesick", ROLLING = "phasing_rolling_stone",
            AVALANCHE = "phasing_phase_carry", DOMINO = "phasing_domino", JACK = "phasing_jack_in_the_box", SWALLOW = "phasing_swallow", METAL = "phasing_ghost_network";
    public static final String SEI_PING_MA = "phasing_1_0", SKIN = "phasing_1_1", PILE_DRIVER = "phasing_1_2", AFTERSHOCK = "phasing_aftershock", ENTOMBED = "phasing_entombed",
            HIGHER = "phasing_higher_ground", SET = "phasing_set_in_stone", CHAIN = "phasing_chain_gang", FOXHOLE = "phasing_foxhole", LISTEN = "phasing_untouchable";
    public static final String LOOSE_EDGES = "phasing_loose_edges", SEISMIC = "phasing_2_0", FAULT = "phasing_fault_line", LANDSLIDE = "phasing_landslide", PANCAKE = "phasing_pancake",
            FANG = "phasing_burrowing_fang", WRONG_HOLE = "phasing_wrong_hole", EARTHQUAKE = "phasing_earthquake";
    static final int UNDER = 60, HIDES = 80, CATCHES = 60, KEEPS = 300, SHAKES = 120, WAVE = 20, CROUCH = 8, THROUGH = 20;
    static final double GRABS = 18, ROLLS = 1.6, FAULT_LENGTH = 14, MENDS = 6, SHAKE_REACH = 16;

    private record Edge(Pits.Pit pit, long since, long seen) {}
    private static final Map<UUID, Edge> EDGES = new HashMap<>();
    private static final Map<UUID, CompoundTag> SWALLOWED = new HashMap<>();
    private static final Map<UUID, Integer> CROUCHED = new HashMap<>();

    private GeoNodes() {}

    // ---- On a key

    static boolean canUse(ServerPlayer p, String node) {
        if (!GeoMoves.mine(p) || !GeoMoves.free(p) || DensityService.sinking(p)) return false;
        return switch (node) {
            case GAUNTLET -> GeoMoves.aimed(p, GRABS) != null || GeoMoves.refuse(p, "geo.heroesevolved.no_foe");
            case FOXHOLE -> friend(p) != null || GeoMoves.refuse(p, "geo.heroesevolved.no_friend");
            case AVALANCHE, FAULT, FANG, EARTHQUAKE -> DensityService.footing(p) != null || GeoMoves.refuse(p, "density.heroesevolved.need_ground");
            default -> true;
        };
    }
    static boolean activate(ServerPlayer p, String node) {
        return switch (node) {
            case GAUNTLET -> gauntlet(p);
            case AVALANCHE -> avalanche(p);
            case SWALLOW -> swallow(p);
            case SKIN -> DensitySkills.harden(p);
            case FOXHOLE -> foxhole(p);
            case FAULT -> Mountains.crack(p, FAULT_LENGTH, true);
            case FANG -> BurrowingFang.cast(p, DensityService.tier(p));
            case EARTHQUAKE -> earthquake(p);
            default -> false;
        };
    }
    static boolean followUp(ServerPlayer p, String node) {
        return switch (node) { case SKIN -> DensitySkills.rebound(p); case SWALLOW -> spit(p); default -> false; };
    }

    // ---- Earth Gauntlet

    /** A glove of stone goes out, takes hold and drags them back, over whatever is open on the way. */
    private static boolean gauntlet(ServerPlayer p) {
        LivingEntity foe = GeoMoves.aimed(p, GRABS);
        if (foe == null) return false;
        BlockState ground = DensityService.footing(p) == null ? EarthGeometry.construct(null) : DensityService.footing(p);
        GeoMoves.pose(p, ArmPose.EARTH_GAUNTLET, 12);
        GeoMoves.sound(p, p.position(), SoundEvents.ROOTED_DIRT_PLACE, 1, .6F);
        BlockPos from = GeoMoves.under(p, 2);
        Slab glove = Slab.one(p.serverLevel(), EarthGeometry.construct(ground), EarthGeometry.palm(p, p.getLookAngle(), 1, true), .6F, 1);
        if (from != null) Columns.shaft(p, from, GeoMoves.way(GeoMoves.forward(p)), 1);
        Casts.start(new GeoMoves.Heave(p) {
            int has = -1;
            @Override protected boolean tick() {
                if (!foe.isAlive() || foe.level() != level) return false;
                Vec3 to = Casts.centre(foe);
                if (has < 0) {
                    Vec3 way = to.subtract(glove.at);
                    if (way.length() > 1.7) { glove.place(glove.at.add(way.normalize().scale(1.6)), p.getYRot(), glove.pitch + 20); return age < 24; }
                    has = age;
                    StyleHits.hurt(p, foe, GeoMoves.damage(p, 6));
                    GeoMoves.sound(p, to, SoundEvents.DEEPSLATE_PLACE, 1.1F, .6F);
                    GeoMoves.pose(p, ArmPose.EARTH_CRUSH, 16);
                    if (Casts.boss(foe)) return false;
                }
                glove.place(to, p.getYRot(), 0);
                if (DensityService.embedded(foe)) return false;
                Vec3 step = p.position().add(GeoMoves.forward(p).scale(1.8)).subtract(foe.position()).multiply(1, 0, 1);
                if (step.length() < .5 || age - has > 24) return false;
                Earthworks.carry(foe, SpeedService.swept(foe, step.normalize().scale(Math.min(step.length(), .95))));
                foe.setDeltaMovement(0, foe.onGround() ? 0 : -.3, 0);
                // Dragged, not thrown: whatever hole it is over, it is on the way into.
                Pits.over(p, foe);
                return true;
            }
            @Override protected void end() { GeoMoves.dust(level, glove.block, glove.at, 10, .3); glove.discard(); }
        });
        return true;
    }

    // ---- Avalanche

    /** Five of them in a row in front, up and gone one after another; and where they were is one long trench. */
    private static boolean avalanche(ServerPlayer p) {
        Vec3 fwd = GeoMoves.forward(p), right = StyleHits.right(fwd), mid = p.position().add(fwd.scale(3));
        boolean metal = GeoMoves.has(p, METAL);
        Direction way = GeoMoves.way(fwd);
        List<List<BlockPos>> five = new ArrayList<>();
        Set<BlockPos> all = new HashSet<>();
        for (int i = 0; i < 5; i++) {
            Vec3 at = mid.add(right.scale((i - 2) * 2.0));
            List<BlockPos> cells = new ArrayList<>();
            for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                BlockPos top = Pits.top(p.serverLevel(), BlockPos.containing(at).below().relative(way, a).relative(way.getClockWise(), b), 2, metal);
                if (top != null && !all.contains(top) && !Pits.taken(p.serverLevel(), top)) { cells.add(top); all.add(top); }
            }
            if (!cells.isEmpty()) five.add(cells);
        }
        if (five.isEmpty()) return GeoMoves.refuse(p, "density.heroesevolved.no_earth_there");
        // From the middle out.
        five.sort(Comparator.comparingDouble(c -> c.get(0).getCenter().distanceToSqr(mid)));
        GeoMoves.pose(p, ArmPose.EARTH_HEAVE, 40);
        GeoMoves.sound(p, mid, SoundEvents.WARDEN_DIG, 1.4F, .6F);
        Casts.start(new GeoMoves.Heave(p) {
            final List<Slab> up = new ArrayList<>();
            final List<Vec3> from = new ArrayList<>();
            final List<Integer> since = new ArrayList<>();
            Pits.Pit pit;
            int thrown;
            @Override protected boolean tick() {
                if (age % 5 == 1 && up.size() < five.size()) {
                    List<BlockPos> cells = five.get(up.size());
                    Slab s = Slab.of(level, cells, 1);
                    up.add(s); from.add(s.at); since.add(age);
                    if (pit == null || !pit.open() && pit.state() != Pits.State.WARNED) pit = Pits.open(p, cells, 1, 1); else for (BlockPos c : cells) Pits.more(pit, c);
                    GeoMoves.sound(p, s.at, SoundEvents.DEEPSLATE_BREAK, 1, .5F);
                }
                for (int i = thrown; i < up.size(); i++) {
                    int t = age - since.get(i);
                    up.get(i).place(from.get(i).add(0, 1.9 * GeoGeometry.climb(t, 7), 0), p.getYRot(), t * 6);
                }
                if (thrown < up.size() && age - since.get(thrown) >= 8) {
                    GeoMoves.pose(p, thrown % 2 == 0 ? ArmPose.EARTH_STRIKE : ArmPose.EARTH_CLAW, 8);
                    Rocks.Rock r = new Rocks.Rock(p, up.get(thrown), Rocks.Kind.BOULDER, pit);
                    r.damage = ROLLS;
                    Rocks.punch(r, 1.3);
                    thrown++;
                }
                return thrown < five.size();
            }
            @Override protected void end() { for (int i = thrown; i < up.size(); i++) up.get(i).discard(); }
        });
        return true;
    }

    // ---- Swallow

    /** A hand of stone waits by them for the next thing shot or thrown at them, and takes it under. */
    static final class Hand extends GeoMoves.Heave {
        final BlockState ground;
        final Slab hand;
        Hand(ServerPlayer p) {
            super(p);
            ground = DensityService.footing(p) == null ? EarthGeometry.construct(null) : DensityService.footing(p);
            hand = Slab.hand(level, EarthGeometry.construct(ground), p.position().subtract(0, .8, 0), 1.7F);
        }
        @Override protected boolean tick() {
            Vec3 by = p.position().add(GeoMoves.forward(p).scale(1.1)).add(StyleHits.right(GeoMoves.forward(p)).scale(.7));
            hand.place(by.add(0, -.7 + 1.5 * Math.min(1, age / 5.0), 0), p.getYRot(), 0);
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(3.5), s -> s.isAlive() && s.getOwner() != p && !(s.getOwner() instanceof LivingEntity o && Allies.allied(p, o))
                    && s.getDeltaMovement().dot(Casts.centre(p).subtract(s.position())) > 0)) {
                CompoundTag tag = new CompoundTag();
                if (!shot.save(tag)) continue;
                SWALLOWED.put(p.getUUID(), tag);
                hand.place(shot.position(), p.getYRot(), 0);
                shot.discard();
                GeoMoves.show(p, Piece.EARTH_SHATTER, hand.at, hand.at.add(0, 1, 0), .5, null, ground);
                GeoMoves.sound(p, hand.at, SoundEvents.DEEPSLATE_PLACE, 1, .8F);
                GeoMoves.pose(p, ArmPose.DENSITY_CLOSE, 12);
                GeoMoves.say(p, "geo.heroesevolved.swallowed");
                return false;
            }
            return age < CATCHES;
        }
        @Override protected void end() { hand.discard(); UUID id = p.getUUID(); if (SWALLOWED.containsKey(id)) GeoMoves.after(p, KEEPS, () -> SWALLOWED.remove(id)); }
    }
    private static boolean swallow(ServerPlayer p) {
        Casts.stop(p, Hand.class);
        Casts.start(new Hand(p));
        GeoMoves.pose(p, ArmPose.DENSITY_GRASP, 14);
        GeoMoves.sound(p, p.position(), SoundEvents.ROOTED_DIRT_BREAK, 1, .7F);
        return true;
    }
    /** Out again, from whichever hole they look at, at whoever they are after. */
    private static boolean spit(ServerPlayer p) {
        CompoundTag tag = SWALLOWED.get(p.getUUID());
        if (tag == null) return false;
        Pits.Pit pit = Pits.looked(p, 40);
        if (pit == null) pit = Pits.nearest(p);
        if (pit == null) { GeoMoves.say(p, "geo.heroesevolved.no_hole"); return true; }
        SWALLOWED.remove(p.getUUID());
        Vec3 from = pit.middle().add(0, .3, 0);
        LivingEntity foe = StyleHits.foes(p, from, 20).stream().filter(t -> StyleHits.exposed(p, from.add(0, .4, 0), Casts.centre(t))).min(Comparator.comparingDouble(t -> t.distanceToSqr(from))).orElse(null);
        Vec3 way = foe == null ? p.getLookAngle().add(0, .4, 0).normalize() : Casts.centre(foe).subtract(from).normalize();
        double speed = Math.max(1.6, readSpeed(tag));
        EntityType.create(tag, p.serverLevel()).ifPresent(e -> {
            if (!(e instanceof Projectile shot)) return;
            shot.setUUID(UUID.randomUUID());
            shot.setOwner(p);
            shot.setPos(from);
            shot.setDeltaMovement(way.scale(speed));
            shot.hasImpulse = true;
            p.serverLevel().addFreshEntity(shot);
        });
        GeoMoves.pose(p, ArmPose.EARTH_RAISE, 12);
        GeoMoves.sound(p, from, SoundEvents.DEEPSLATE_BREAK, 1, 1.1F);
        return true;
    }
    private static double readSpeed(CompoundTag tag) {
        var m = tag.getList("Motion", 6);
        return new Vec3(m.getDouble(0), m.getDouble(1), m.getDouble(2)).length();
    }

    // ---- Foxhole

    private static LivingEntity friend(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16), t -> t != p && t.isAlive() && t.onGround() && !DensityService.embedded(t)
                && (Allies.allied(p, t) || t instanceof net.minecraft.world.entity.npc.AbstractVillager) && Casts.centre(t).subtract(eye).normalize().dot(aim) > .94)
                .stream().max(Comparator.comparingDouble(t -> Casts.centre(t).subtract(eye).normalize().dot(aim))).orElse(null);
    }
    /** Down a hole with a lid on it: nothing can touch them, and they come up mended. */
    private static boolean foxhole(ServerPlayer p) {
        LivingEntity t = friend(p);
        if (t == null || !DensityService.hide(t, p, HIDES)) return GeoMoves.refuse(p, "density.heroesevolved.no_earth_there");
        Vec3 at = DensityService.surfaceOf(t);
        GeoMoves.pose(p, ArmPose.DENSITY_PRESS, 14);
        GeoMoves.show(p, Piece.DENSITY_ENTOMB, at, at, t.getBbWidth() + .5, null, EarthGeometry.earthUnder(p.level(), at, true));
        GeoMoves.sound(p, at, SoundEvents.GRAVEL_PLACE, 1.2F, .5F);
        GeoMoves.after(p, HIDES + 1, () -> { if (t.isAlive()) { DensityService.release(t); t.heal((float) MENDS); GeoMoves.sound(p, t.position(), SoundEvents.ROOTED_DIRT_BREAK, 1, .9F); } });
        return true;
    }

    // ---- Earthquake

    /** The ground rolls for six seconds: each wave makes every hole a block wider, and at the end they all shut. */
    private static boolean earthquake(ServerPlayer p) {
        GeoMoves.pose(p, ArmPose.EARTH_SLAM, 24);
        GeoMoves.sound(p, p.position(), SoundEvents.WARDEN_EMERGE, 1.8F, .5F);
        Casts.stop(p, Quake.class);
        Casts.start(new Quake(p));
        return true;
    }
    static final class Quake extends GeoMoves.Heave {
        Quake(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (age % WAVE == 1) {
                Vec3 at = p.position();
                BlockState ground = DensityService.footing(p);
                GeoMoves.show(p, Piece.EARTH_QUAKE, at, at, SHAKE_REACH, p, ground);
                GeoMoves.sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), .8F, .5F);
                GeoMoves.sound(p, at, SoundEvents.WARDEN_DIG, 1.2F, .5F);
                CameraShakePayload.sendAround(level, at, SHAKE_REACH * 1.6, .6F, 14);
                for (Pits.Pit k : Pits.open(p)) if (k.away(at) <= SHAKE_REACH && k.cells.size() < 90) Pits.widen(k);
                for (LivingEntity t : StyleHits.foes(p, at, SHAKE_REACH)) {
                    if (!t.onGround() && !DensityService.embedded(t)) continue;
                    int late = (int) (t.position().subtract(at).horizontalDistance() / SHAKE_REACH * 12);
                    GeoMoves.after(p, Math.max(1, late), () -> {
                        if (!t.isAlive()) return;
                        StyleHits.hurt(p, t, GeoMoves.damage(p, 2.5));
                        if (!DensityService.embedded(t) && !Casts.boss(t)) StyleHits.shove(t, t.getDeltaMovement().multiply(.4, 0, .4).add(0, .32, 0));
                    });
                }
            }
            if (age < SHAKES) return true;
            for (Pits.Pit k : Pits.open(p)) if (k.away(p.position()) <= SHAKE_REACH + 4) Pits.shut(k, Pits.How.HARD, GeoGeometry.WARN);
            GeoMoves.pose(p, ArmPose.EARTH_STOMP, 14);
            return false;
        }
    }

    // ---- When a hole opens, takes somebody, and shuts

    static void opened(Pits.Pit pit) { GeoHidden.unearthed(pit); }

    /** Loose Edges: whether they have stood by it for a second. */
    static boolean lingers(Pits.Pit pit, LivingEntity t) {
        long now = pit.owner.getServer().overworld().getGameTime();
        Edge e = EDGES.get(t.getUUID());
        if (e == null || e.pit != pit || now - e.seen > 3) { EDGES.put(t.getUUID(), new Edge(pit, now, now)); return false; }
        EDGES.put(t.getUUID(), new Edge(pit, e.since, now));
        return now - e.since >= 20;
    }
    /** Wrong Hole: into one of them and up out of another, thrown. */
    static boolean wrongHole(Pits.Pit pit, LivingEntity t) {
        ServerPlayer p = pit.owner;
        if (!GeoMoves.has(p, WRONG_HOLE) || pit.depth > 1 && pit.kept) return false;
        Pits.Pit to = Pits.looked(p, 40);
        if (to == null || to == pit || to.kept) to = Pits.open(p).stream().filter(k -> k != pit && !k.kept).max(Comparator.comparingDouble(k -> k.middle().distanceToSqr(pit.middle()))).orElse(null);
        if (to == null) return false;
        Pits.Pit out = to;
        Pits.safe(t);
        t.setDeltaMovement(Vec3.ZERO);
        GeoMoves.sound(p, t.position(), SoundEvents.ROOTED_DIRT_FALL, 1, .5F);
        GeoMoves.after(p, 5, () -> {
            if (!t.isAlive()) return;
            Vec3 up = out.middle().add(0, .1, 0);
            Earthworks.carry(t, up);
            t.resetFallDistance();
            StyleHits.hurt(p, t, GeoMoves.damage(p, 4));
            StyleHits.shove(t, GeoMoves.forward(p).scale(.25).add(0, .95, 0));
            Pits.safe(t);
            GeoMoves.dust(p.serverLevel(), out.was.get(out.cells.get(0)), up, 16, .5);
            GeoMoves.sound(p, up, SoundEvents.DEEPSLATE_BREAK, 1, .9F);
        });
        return true;
    }
    static void fellIn(Pits.Pit pit, LivingEntity t) {
        if (GeoMoves.has(pit.owner, SEISMIC)) DensityService.feel(pit.owner, t);
    }
    static void shut(Pits.Pit pit, List<LivingEntity> struck) {
        GeoHidden.uncork(pit);
        if (struck.isEmpty()) return;
        ServerPlayer p = pit.owner;
        Vec3 at = pit.middle();
        if (GeoMoves.has(p, AFTERSHOCK)) {
            for (LivingEntity t : StyleHits.foes(p, at, 3 + Math.sqrt(pit.cells.size()) / 2)) if (!struck.contains(t)) {
                StyleHits.hurt(p, t, GeoMoves.damage(p, 3));
                if (!Casts.boss(t)) { StyleHits.away(t, at, GeoMoves.forward(p), .6, .3); t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 30, 3)); }
            }
            GeoMoves.show(p, Piece.EARTH_STAMP, at, at, 3, null, pit.was.get(pit.cells.get(0)));
        } else if (GeoMoves.has(p, ENTOMBED)) GeoMoves.after(p, 2, () -> {
            for (LivingEntity t : struck) if (t.isAlive() && !Casts.boss(t)) {
                Earthworks.carry(t, new Vec3(t.getX(), at.y + .02, t.getZ()));
                t.setDeltaMovement(Vec3.ZERO);
                if (!DensityService.bury(t, p, UNDER)) continue;
                Vec3 lid = DensityService.surfaceOf(t);
                GeoMoves.show(p, Piece.DENSITY_ENTOMB, lid, lid, t.getBbWidth() + .4, null, pit.was.get(pit.cells.get(0)));
                GeoMoves.after(p, UNDER + 1, () -> { if (t.isAlive()) { DensityService.release(t); StyleHits.shove(t, new Vec3(0, 1.1, 0)); GeoMoves.sound(p, t.position(), SoundEvents.ROOTED_DIRT_BREAK, 1, .5F); } });
            }
        });
    }

    /** What an armoured foe is worth to a metalbender: a point for each piece they wear. */
    static int iron(LivingEntity t) {
        int n = 0;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) if (!t.getItemBySlot(slot).isEmpty()) n++;
        return n;
    }
    static boolean ironclad(LivingEntity t) { return iron(t) >= 2; }

    /** Higher Ground: whether they stand on stone a friend raised. */
    static boolean higher(LivingEntity t) {
        if (!(t.level() instanceof net.minecraft.server.level.ServerLevel level)) return false;
        ServerPlayer owner = Earthworks.ownerAt(level, BlockPos.containing(t.getX(), t.getY() - .2, t.getZ()));
        return owner != null && owner != t && Allies.allied(owner, t) && GeoMoves.has(owner, HIGHER);
    }

    // ---- Down one, up another

    /** In one of their own, crouched, looking at another: a second later they come up out of that. */
    static void tick(MinecraftServer server) {
        Set<ServerPlayer> owners = new HashSet<>();
        for (Pits.Pit k : Pits.all()) owners.add(k.owner);
        for (ServerPlayer p : owners) {
            Pits.Pit in = Pits.at(p.serverLevel(), p.position(), 0);
            if (in == null || in.owner != p || !p.isShiftKeyDown() || !p.onGround() || p.getY() > in.middle().y + .1 || Casts.running(p, Through.class) != null) { CROUCHED.remove(p.getUUID()); continue; }
            Pits.Pit to = Pits.looked(p, 48);
            if (to == null || to == in) continue;
            if (CROUCHED.merge(p.getUUID(), 1, Integer::sum) >= CROUCH) { CROUCHED.remove(p.getUUID()); Casts.start(new Through(p, in, to)); }
        }
        if (server.overworld().getGameTime() % 100 == 0) EDGES.values().removeIf(e -> e.pit.state() == Pits.State.SHUT);
    }
    static final class Through extends GeoMoves.Busy {
        final Pits.Pit from, to;
        Through(ServerPlayer p, Pits.Pit from, Pits.Pit to) {
            super(p); this.from = from; this.to = to;
            GeoMoves.pose(p, ArmPose.EARTH_SINK, THROUGH);
            GeoMoves.sound(p, p.position(), SoundEvents.ROOTED_DIRT_BREAK, 1, .5F);
            GeoMoves.show(p, Piece.EARTH_TUNNEL, from.middle(), from.middle().subtract(0, 1, 0), 1, null, from.was.get(from.cells.get(0)));
        }
        @Override protected boolean tick() {
            p.setDeltaMovement(Vec3.ZERO);
            if (age < THROUGH) return to.open();
            Vec3 up = to.middle().add(0, .05, 0);
            StyleHits.blink(p, up);
            com.jayptucker.heroesevolved.combat.StyleMotion.push(p, new Vec3(0, .45, 0));
            com.jayptucker.heroesevolved.combat.StyleMotion.cushion(p, 40);
            GeoMoves.pose(p, ArmPose.EARTH_RAISE, 10);
            GeoMoves.show(p, Piece.EARTH_TUNNEL, up, up.add(0, 1, 0), 1.2, null, to.was.get(to.cells.get(0)));
            GeoMoves.sound(p, up, SoundEvents.ROOTED_DIRT_BREAK, 1, .8F);
            for (LivingEntity t : to.inside()) { DensityService.release(t); StyleHits.hurt(p, t, GeoMoves.damage(p, 4)); }
            return false;
        }
    }

    static void forget(ServerPlayer p) { SWALLOWED.remove(p.getUUID()); CROUCHED.remove(p.getUUID()); }
    static void clear() { EDGES.clear(); SWALLOWED.clear(); CROUCHED.clear(); Stamps.clear(); Shackles.clear(); }
}
