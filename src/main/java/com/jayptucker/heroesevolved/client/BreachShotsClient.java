package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.BreachViewClient;
import com.jayptucker.heroesevolved.mixin.ArrowAccess;
import com.jayptucker.heroesevolved.mixin.ProjectileAccess;
import com.jayptucker.heroesevolved.network.BreachViewPayload;
import com.jayptucker.heroesevolved.vibe.VibeGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Each client flies its own copy of every arrow and TaCZ round, and the server's word that a shot went through a breach
 * arrives a tick or more after the shot reached it (several on a hosted world). Until then the copy flew on past the
 * mouth, as if it had missed, and then jumped to the exit. So the client moves its copy through every mouth it shows
 * the same tick, by the same plane and the same {@link VibeGeometry#route} as {@code BreachProjectiles}, and keeps it
 * there when the server's word agrees.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BreachShotsClient {
    /** How long after moving a shot through the client still trusts its own copy over a late, agreeing correction. */
    private static final int TRUST_TICKS = 40;
    /** Shots this client moved through a breach, by entity id, and the game time it did. */
    private static final Map<Integer, Long> ROUTED = new HashMap<>();

    private BreachShotsClient() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Projectile shot) || !(shot.level() instanceof ClientLevel level)) return;
        Vec3 from = shot.position(), motion = shot.getDeltaMovement();
        if (motion.lengthSqr() < 1e-8 || shot instanceof AbstractArrow && ((ArrowAccess) shot).heroes$inGround()) return;
        var route = BreachViewClient.shotRoute(level, from, from.add(motion));
        if (route == null || blocked(level, shot, from, route.hit())) return;
        var mouth = route.mouth();
        // Like the server, the step ends at the seam: the shot flies on from the far mouth next tick.
        event.setCanceled(true);
        if (mouth.route() == BreachViewPayload.ROUTE_OTHER_WORLD) {
            // It leaves for another world, where this client can't follow it. The server removes it here too.
            shot.discard();
            return;
        }
        var routed = VibeGeometry.route(route.hit(), motion, shot.getYRot(), shot.getXRot(), mouth.center(), mouth.normal(),
                mouth.yaw(), mouth.farCenter(), mouth.farNormal(), mouth.farYaw());
        Vec3 out = routed.position();
        shot.absMoveTo(out.x, out.y, out.z, routed.yaw(), routed.pitch());
        shot.setDeltaMovement(routed.velocity());
        shot.setOldPosAndRot();
        ClientProjectileTime.turned(shot, out, vector -> VibeGeometry.rotate(vector, mouth.normal(), mouth.yaw(),
                mouth.farNormal(), mouth.farYaw()));
        ROUTED.put(shot.getId(), level.getGameTime());
    }

    /** The server's test for cover in front of a mouth: a block, or something the shot would hit first. */
    private static boolean blocked(ClientLevel level, Projectile shot, Vec3 from, Vec3 hit) {
        if (level.clip(new ClipContext(from, hit, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shot)).getType()
                != HitResult.Type.MISS) return true;
        return ProjectileUtil.getEntityHitResult(level, shot, from, hit, shot.getBoundingBox().expandTowards(hit.subtract(from))
                .inflate(1), ((ProjectileAccess) shot)::heroes$canHitEntity) != null;
    }

    /**
     * Whether the server's word that it routed {@code shot} to {@code position}, moving by {@code motion}, agrees with
     * this client's copy, which went through already: on that line, not behind that place. The copy is then left where
     * it is rather than pulled back by however long the packet took.
     */
    static boolean agrees(Projectile shot, Vec3 position, Vec3 motion) {
        Long routed = ROUTED.get(shot.getId());
        if (routed == null || shot.level().getGameTime() - routed > TRUST_TICKS) return false;
        Vec3 ahead = shot.position().subtract(position);
        double speed = motion.length();
        if (speed < 1e-6) return ahead.lengthSqr() < 1;
        double along = ahead.dot(motion) / speed;
        // A tick or two of gravity and drag bends an arrow's path off the straight line by well under a block.
        return along > -.5 && ahead.subtract(motion.scale(along / speed)).lengthSqr() < 1;
    }

    /** Whether this client moved the shot through a breach itself (for previews and tests). */
    public static boolean routed(Projectile shot) { return ROUTED.containsKey(shot.getId()); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level == null) ROUTED.clear();
        else if (!ROUTED.isEmpty()) ROUTED.values().removeIf(at -> level.getGameTime() - at > TRUST_TICKS || at > level.getGameTime());
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { ROUTED.clear(); }
}
