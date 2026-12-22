package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What a foe goes for when it hunts a Redshift: their light. A body nobody sees, standing where a late image stands, so
 * that any creature's own way of fighting (its walk, its bow, its fuse) is spent on the image; the drawing is the road's.
 * Made when somebody hunts an image and gone with it. It is never saved, never told to clients, and holds no health: a
 * blow goes through it and makes whoever threw it stumble (Already Gone).
 *
 * <p>{@link #hunt} is the one place that turns foes to it. In the dark there is no light to follow, a boss is fooled only
 * until an image hits it, and one that has just been fooled by a struck image looks for the next.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LateLight extends PathfinderMob implements OwnableEntity {
    /** How long a boss goes for the light before it goes for the runner, and how long it knows better. */
    private static final int FOOLED = 40, WISE = 200;
    /** Below this much light an image can't be seen. */
    private static final int DARK = 4;

    private ServerPlayer runner;
    private Road road;
    private Road.Image image;

    public LateLight(EntityType<? extends LateLight> type, Level level) {
        super(type, level);
        setNoAi(true); setSilent(true); setInvisible(true); setNoGravity(true); noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    static LateLight of(Road road, Road.Image image) {
        if (image.light != null && !image.light.isRemoved()) return image.light;
        LateLight l = new LateLight(ModEntities.LATE_LIGHT.get(), road.level);
        l.runner = road.runner; l.road = road; l.image = image;
        Vec3 at = road.at(image.s);
        l.moveTo(at.x, at.y, at.z);
        if (!road.level.addFreshEntity(l)) return null;
        return image.light = l;
    }

    @Override public UUID getOwnerUUID() { return runner == null ? null : runner.getUUID(); }
    @Override public LivingEntity getOwner() { return runner; }

    @Override public void tick() {
        // Nothing of a body's own life: it stands where the image does until the image goes.
        if (!level().isClientSide() && (runner == null || runner.isRemoved() || road == null || image == null || image.light != this || !road.images.contains(image))) discard();
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide() || isRemoved()) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) { discard(); return true; }
        if (source.getEntity() instanceof LivingEntity by && by != runner && !Allies.allied(runner, by)) RedshiftNodes.struck(runner, road, image, by);
        return true;
    }

    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) { return true; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean canBeLeashed() { return false; }

    // ---- Who goes for it

    private static final Map<UUID, Long> BOSSES = new HashMap<>();

    /** The image {@code by} would go for, or null: the nearest they could see. */
    static LateLight nearest(ServerPlayer p, LivingEntity by) {
        Road road = Late.road(p);
        if (road == null) road = Run.road(p);
        if (road == null || road.images.isEmpty() || road.level != by.level()) return null;
        Road.Image best = null;
        double far = 48 * 48;
        for (Road.Image i : road.images) {
            Vec3 at = road.at(i.s);
            double d = at.distanceToSqr(by.position());
            if (d >= far || road.level.getMaxLocalRawBrightness(BlockPos.containing(at.add(0, 1, 0))) < DARK) continue;
            best = i; far = d;
        }
        return best == null ? null : of(road, best);
    }

    static boolean fooled(LivingEntity by) {
        if (!Casts.boss(by)) return true;
        long now = by.level().getGameTime(), since = BOSSES.computeIfAbsent(by.getUUID(), id -> now);
        if (now - since > WISE) { BOSSES.put(by.getUUID(), now); return true; }
        return now - since < FOOLED;
    }

    /** Anyone who can't be seen or who left their light somewhere is hunted there; past red there is nothing to hunt at all. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void hunt(LivingChangeTargetEvent event) {
        if (!(event.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || event.getEntity().level().isClientSide || !RedshiftService.lit(p) || Captives.of(event.getEntity()) != null) return;
        if (RedshiftService.unseen(p)) { if (!Casts.boss(event.getEntity())) event.setCanceled(true); return; }
        LivingEntity instead = fooled(event.getEntity()) ? nearest(p, event.getEntity()) : null;
        if (instead != null) event.setNewAboutToBeSetTarget(instead);
    }

    /** Those already hunting a runner when their first image is laid turn to it, a few times a second. */
    static void turn(ServerPlayer p) {
        boolean unseen = RedshiftService.unseen(p);
        Road road = Run.road(p);
        if (!unseen && (road == null || road.images.isEmpty())) return;
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40), m -> m.getTarget() == p || m.getTarget() instanceof LateLight l && l.runner == p)) {
            if (unseen) { if (!Casts.boss(m)) m.setTarget(null); continue; }
            if (!fooled(m)) { if (m.getTarget() != p) m.setTarget(p); continue; }
            LateLight l = nearest(p, m);
            if (l != null && l != m.getTarget()) m.setTarget(l);
        }
    }

    /** A creature that reaches for the light with its own claws still swings at it; one aimed at by a runner's arrival knows them now. */
    static void wiser(LivingEntity by) { if (Casts.boss(by)) BOSSES.put(by.getUUID(), by.level().getGameTime() - FOOLED); }

    static void tick(MinecraftServer server) { if (server.getTickCount() % 200 == 0) BOSSES.values().removeIf(t -> server.overworld().getGameTime() - t > 1200); }
    static void clear() { BOSSES.clear(); Late.clear(); }

    /**
     * Friends who run late with somebody (Too Late, Everybody Run): each leaves one image a step behind them, and what
     * would have struck them strikes that.
     */
    static final class Late {
        private record One(ServerPlayer owner, LivingEntity body, long until, Road road) {}
        private static final Map<UUID, One> ALL = new HashMap<>();
        /** {@code road}: the one they lay themselves, whose images foes go for (Everybody Run), or null. */
        static void put(ServerPlayer owner, LivingEntity body, int ticks, Road road) { ALL.put(body.getUUID(), new One(owner, body, Reserve.now(owner) + ticks, road)); }
        static Road road(LivingEntity body) { return is(body) ? ALL.get(body.getUUID()).road : null; }
        static boolean is(LivingEntity body) { One o = ALL.get(body.getUUID()); return o != null && o.body == body && Reserve.now(o.owner) < o.until; }
        static ServerPlayer owner(LivingEntity body) { return is(body) ? ALL.get(body.getUUID()).owner : null; }
        static void end(LivingEntity body) { ALL.remove(body.getUUID()); }
        static void clear() { ALL.clear(); }
    }

    /** A blow or shot at somebody running late lands on their light, a step behind them. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void late(LivingIncomingDamageEvent event) {
        LivingEntity body = event.getEntity();
        DamageSource source = event.getSource();
        if (Late.ALL.isEmpty() || !Late.is(body) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.getEntity() == null || source.getEntity() == body || Late.road(body) != null) return;
        ServerPlayer owner = Late.owner(body);
        if (source.getEntity() instanceof LivingEntity by && Allies.allied(body, by)) return;
        event.setCanceled(true);
        RedshiftService.missed(owner, body, source.getDirectEntity() == null ? source.getEntity().position() : source.getDirectEntity().position());
        if (source.getDirectEntity() instanceof LivingEntity by) RedshiftNodes.stumble(owner, by);
        StyleHits.sound(owner, body.position(), RedshiftSounds.LATE, .6F, 1.2F);
    }
}
