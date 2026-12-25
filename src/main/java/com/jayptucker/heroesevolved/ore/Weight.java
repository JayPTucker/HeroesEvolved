package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;

/**
 * Ballast's one rule: weight. Nothing knocks back whoever has its gift, whoever stands near a Block of Ballast, or whoever
 * holds Sneak in Counterweight Boots ({@link #rooted}); hostile flyers over a block of it are dragged down
 * ({@link #drag}); and a body that heavy lands hard ({@link #slam}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Weight {
    /** How far round a block nobody is knocked back; how wide and how high over one flyers are dragged down, and how hard. */
    public static final int STANDS = 5, DRAG_WIDE = 7, DRAG_HIGH = 16;
    public static final double DRAG = .22, DRAG_MOST = .9;
    /** A block pulls once every {@link BallastBlock#EVERY} ticks, and wings beat between: that much harder each time. */
    static final double BLOCK_DRAG = .6, BLOCK_MOST = 1.3;
    /** A fall shorter than this lands like anybody's. */
    public static final float SLAM_FROM = 4;

    private Weight() {}

    /** Whether nothing can knock {@code body} back now. */
    public static boolean rooted(LivingEntity body) {
        if (Gifts.has(body, Gift.WEIGHT) || CounterweightBootsItem.heavy(body)) return true;
        return body.level() instanceof ServerLevel level && level.getPoiManager().findClosest(t -> t.is(OreItems.BALLAST_PLACE.getKey()), body.blockPosition(), STANDS, PoiManager.Occupancy.ANY).isPresent();
    }

    @SubscribeEvent
    public static void knocked(LivingKnockBackEvent event) { if (rooted(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent
    public static void blown(ExplosionKnockbackEvent event) {
        if (event.getAffectedEntity() instanceof LivingEntity body && rooted(body)) event.setKnockbackVelocity(Vec3.ZERO);
    }

    /** A Block of Ballast's pull, one beat of it: whatever is hostile and off the ground over it comes down. */
    static void drag(ServerLevel level, BlockPos block) {
        AABB over = new AABB(block).inflate(DRAG_WIDE, 0, DRAG_WIDE).expandTowards(0, DRAG_HIGH, 0);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, over, m -> m.isAlive() && m instanceof Enemy && flies(m) && !Signatures.boss(m))) {
            Vec3 v = mob.getDeltaMovement(), in = Vec3.atCenterOf(block).subtract(mob.position()).multiply(1, 0, 1);
            if (in.lengthSqr() > 1) in = in.normalize();
            mob.setDeltaMovement(v.x * .7 + in.x * .06, Math.max(-BLOCK_MOST, Math.min(v.y, 0) - BLOCK_DRAG), v.z * .7 + in.z * .06);
            mob.hurtMarked = true;
            if (level.getRandom().nextInt(4) == 0)
                level.sendParticles(ParticleTypes.ASH, mob.getX(), mob.getY() + mob.getBbHeight() + .3, mob.getZ(), 6, .3, .5, .3, .01);
        }
    }

    /** Off the ground by its own doing: a phantom, a blaze, a ghast, a vex, or anything else holding itself up. */
    static boolean flies(Mob mob) {
        return !mob.onGround() && !mob.isInWater() && !mob.isPassenger() && (mob instanceof FlyingMob || mob.isNoGravity()
                || mob instanceof net.minecraft.world.entity.monster.Blaze || mob.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation);
    }

    // ------------------------------------------------------------------ landing

    /** Whoever is that heavy lands on what is round them, and not on their own knees. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void landed(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getDistance() < SLAM_FROM || p.getAbilities().flying) return;
        boolean boots = CounterweightBootsItem.heavy(p);
        if (!boots && !Gifts.has(p, Gift.WEIGHT)) return;
        slam(p, event.getDistance());
        // It is the ground that gives: a third of what the fall would have done. (The boots, as Aerolite's do, take it all.)
        event.setDamageMultiplier(boots ? 0 : event.getDamageMultiplier() / 3);
    }

    /** How far a fall of {@code distance} is felt, and how hard. */
    public static double reach(float distance) { return Math.min(7, 2.5 + distance * .2); }
    public static float force(float distance) { return Math.min(20, 3 + distance * .75F); }

    /** The ground gives under {@code p}: every foe round them is hurt and thrown, less with distance. Returns how many. */
    public static int slam(ServerPlayer p, float distance) {
        ServerLevel level = p.serverLevel();
        double reach = reach(distance);
        int struck = 0;
        for (LivingEntity foe : Signatures.foes(p, p.position().add(0, .5, 0), reach, true)) {
            if (foe == p || Allies.allied(p, foe)) continue;
            double near = 1 - Math.min(1, foe.distanceTo(p) / reach) * .6;
            if (!Signatures.hit(foe, p.damageSources().playerAttack(p), (float) (force(distance) * near))) continue;
            struck++;
            Vec3 out = foe.position().subtract(p.position()).multiply(1, 0, 1);
            out = out.lengthSqr() < 1e-4 ? Vec3.ZERO : out.normalize();
            if (!Signatures.boss(foe) && !rooted(foe)) Signatures.fling(foe, new Vec3(out.x * .6 * near, .45 * near + .1, out.z * .6 * near));
        }
        ring(level, p.position(), reach);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), distance > 14 ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 1.2F, .7F);
        return struck;
    }

    /** What the ground is made of, thrown up in a ring as wide as the slam reaches. */
    static void ring(ServerLevel level, Vec3 at, double reach) {
        int n = Mth.ceil(reach * 7);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            for (double r : new double[] {reach * .5, reach * .95}) {
                double x = at.x + Math.cos(a) * r, z = at.z + Math.sin(a) * r;
                BlockPos under = BlockPos.containing(x, at.y - .2, z);
                BlockState ground = level.getBlockState(under);
                if (ground.isAir()) ground = level.getBlockState(under = under.below());
                if (ground.isAir()) continue;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), x, under.getY() + 1.1, z, 3, .1, .1, .1, .25);
            }
        }
    }

    // ------------------------------------------------------------------ falling faster

    /** How much faster heavy boots fall each tick, and the most. */
    static final double SINK = .12, SINK_MOST = 2.4;

    /** One tick of a heavy body in the air or in water (its own client's, which moves it, and the server's beside it). */
    public static void sink(Player p) {
        if (!CounterweightBootsItem.heavy(p) || p.onGround() || p.getAbilities().flying || p.isFallFlying() || p.isPassenger() || p.onClimbable()) return;
        Vec3 v = p.getDeltaMovement();
        if (v.y > -SINK_MOST) p.setDeltaMovement(v.x, Math.max(-SINK_MOST, v.y - (p.isInWater() ? SINK * .5 : SINK)), v.z);
    }
}
