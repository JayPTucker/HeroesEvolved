package com.jayptucker.heroesevolved.flare;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * After the flare hits, the heat wears every mob out: by day they lie down where they are, more of them each day after
 * the hit ({@link FlareGeometry#afterHit}), until all of them do (the user, December 19, 2026: "mobs will all lay down due
 * to fatigue"). At night, or when the flare is cleared, they get up. Lying down they still take hurt (out in the open,
 * the sun burns them). Laid down as a guardian is ({@code gifted/GuardianDown}): no AI and the sleeping pose, its old
 * no-AI flag kept on the body so a restart puts it back. Who the flare spares never lies down
 * ({@link SolarFlare#spares}), nor a mob in the air, in water, carrying a rider or riding, nor one already held still.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class HeatFatigue {
    static final String TAG = "HeroesHeatTired";
    private static final List<Mob> LYING = new ArrayList<>();

    private HeatFatigue() {}

    /** Whether the heat has laid {@code entity} down. */
    public static boolean lying(Entity entity) { return entity.getPersistentData().contains(TAG); }

    /** Each mob's own place in the order they tire, 0 to 1: it lies down once {@link FlareGeometry#afterHit} passes it. */
    static float share(Mob mob) { return (mob.getUUID().getLeastSignificantBits() >>> 40 & 0xFFFF) / 65536F; }

    /** Whether {@code mob} can be laid down now. */
    static boolean tires(Mob mob) {
        return mob.isAlive() && !mob.isNoAi() && !lying(mob) && mob.onGround() && !mob.isInWaterOrBubble()
                && !mob.isVehicle() && !mob.isPassenger() && !SolarFlare.spares(mob) && !com.jayptucker.heroesevolved.helix.MeteorDeflector.sheltered(mob)
                && !com.jayptucker.heroesevolved.gifted.GuardianDown.down(mob)
                && !com.jayptucker.heroesevolved.entity.EntityCarryService.isBeingCarried(mob);
    }

    /** One second within {@code box}: by day, every mob whose turn has come lies down. */
    static void second(ServerLevel level, net.minecraft.world.phys.AABB box, float after) {
        if (after <= 0 || !level.isDay() || !FlareSky.sunlit(level.dimension())) return;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, m -> share(m) < after && tires(m))) lieDown(mob);
    }

    /** Lays {@code mob} down now (tests, and {@link #second}). */
    static void lieDown(Mob mob) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("NoAi", com.jayptucker.heroesevolved.newpower.Lent.WILL.without(mob));
        mob.getPersistentData().put(TAG, tag);
        mob.getNavigation().stop();
        mob.setTarget(null);
        lie(mob);
        if (!LYING.contains(mob)) LYING.add(mob);
    }

    private static void lie(Mob mob) {
        mob.setNoAi(true);
        Vec3 v = mob.getDeltaMovement();
        mob.setDeltaMovement(0, Math.min(0, v.y), 0);
        if (mob.getPose() != Pose.SLEEPING) mob.setPose(Pose.SLEEPING);
    }

    /** Gets {@code mob} up again, as it was. */
    static void standUp(Mob mob) {
        CompoundTag tag = mob.getPersistentData().getCompound(TAG);
        mob.getPersistentData().remove(TAG);
        mob.setNoAi(tag.getBoolean("NoAi"));
        mob.setPose(Pose.STANDING);
        LYING.remove(mob);
    }

    /** Whether a lying mob stays down: by day, while the flare's land has gone past its turn. */
    static boolean staysDown(Mob mob, float after) {
        return mob.isAlive() && mob.level().isDay() && FlareSky.sunlit(mob.level().dimension()) && share(mob) < after
                && !com.jayptucker.heroesevolved.helix.MeteorDeflector.sheltered(mob);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (LYING.isEmpty() || event.getServer().getTickCount() % 5 != 0) return;
        for (Mob mob : List.copyOf(LYING)) {
            if (mob.isRemoved() || !lying(mob)) { LYING.remove(mob); continue; }
            if (staysDown(mob, FlareGeometry.afterHit(FlareSky.over(mob.level()).swelter()))) lie(mob);
            else standUp(mob);
        }
    }

    /** Everyone lying gets up (the console's Clear). */
    static int standAll(MinecraftServer server) {
        int n = 0;
        for (Mob mob : List.copyOf(LYING)) if (!mob.isRemoved() && lying(mob)) { standUp(mob); n++; }
        LYING.clear();
        return n;
    }

    /** How many lie down now (the console's status). */
    static int count() { return (int) LYING.stream().filter(m -> !m.isRemoved()).count(); }

    /** A mob lying down when its part of the world unloaded (or the server stopped) is looked after again. */
    @SubscribeEvent
    public static void loaded(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob && lying(mob) && !LYING.contains(mob)) LYING.add(mob);
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { LYING.clear(); }
}
