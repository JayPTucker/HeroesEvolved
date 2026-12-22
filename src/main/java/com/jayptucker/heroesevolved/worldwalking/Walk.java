package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.OldWalkPayload;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * Walking in the old land: for a few seconds the bearer stands on its ground instead of this one's. What stands here is
 * nothing to them and nothing here can touch them; they can touch nothing either. The one change is what a block is to a
 * walker's body ({@link OldGround}, asked by {@code mixin/OldLandCollisionMixin} on both sides from the same snapshot).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Walk {
    private static final ResourceLocation FAST = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "long_walk");

    private static final class Walking {
        final ServerPlayer p, land;
        final long since, until;
        int told = -100;
        Walking(ServerPlayer p, ServerPlayer land, int ticks) { this.p = p; this.land = land; since = Reserve.now(p); until = since + ticks; }
    }
    private static final Map<UUID, Walking> WALKING = new HashMap<>();

    private Walk() {}

    public static boolean walking(Entity e) { return !WALKING.isEmpty() && WALKING.containsKey(e.getUUID()); }

    static int ticks(ServerPlayer p) { return (has(p, "long_walk") ? LONG_WALK_TICKS : WALK_TICKS) + (NewWorld.END.equals(p.level().dimension()) ? WALK_END_MORE : 0); }

    /** Goes in, with {@code with}. False (and why, to the player) if the old land isn't known here or is solid. */
    static boolean start(ServerPlayer p, List<ServerPlayer> with) {
        if (walking(p)) return true;
        if (OldLand.deep(p)) { say(p, "worldwalking.heroesevolved.too_deep"); return false; }
        if (OldLand.snapshot(p, p.blockPosition()) == null) { say(p, "worldwalking.heroesevolved.not_yet"); return false; }
        Vec3 at = room(p, p.position());
        if (at == null) { say(p, "worldwalking.heroesevolved.too_deep"); return false; }
        begin(p, p, at);
        for (ServerPlayer friend : with) { Vec3 there = room(p, friend.position()); if (there != null && friend.distanceToSqr(p) < 16) begin(friend, p, there); }
        pose(p, ArmPose.WW_WALK_IN, 14);
        return true;
    }

    private static void begin(ServerPlayer p, ServerPlayer land, Vec3 at) {
        WALKING.put(p.getUUID(), new Walking(p, land, ticks(land)));
        ground();
        if (at.distanceToSqr(p.position()) > .001) StyleHits.blink(p, at);
        p.stopRiding();
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40), m -> m.getTarget() == p)) ((net.minecraft.world.entity.Mob) t).setTarget(null);
        if (p == land) flag(p, WALKING_FLAG, true);
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && has(land, "long_walk")) speed.addOrUpdateTransientModifier(new AttributeModifier(FAST, 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        tell(p, land, ticks(land));
        show(land, Piece.WW_FORM, p.position().add(0, 1, 0), p.position().add(0, 2, 0), 1, p, 1);
        sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .5F);
        sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, .5F, .7F);
    }
    private static final int WALKING_FLAG = WorldwalkingService.WALKING;

    private static void tell(ServerPlayer p, ServerPlayer land, int ticks) {
        try { PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new OldWalkPayload(p.getId(), land.getId(), ticks)); } catch (RuntimeException ignored) { /* A game-test fake player has no connection. */ }
    }

    /** The nearest place from {@code at} with room for a body on the old land's own ground: up a little if its ground is higher. */
    private static @Nullable Vec3 room(ServerPlayer p, Vec3 at) {
        for (int i = 0; i < 26; i++) {
            Vec3 feet = i == 0 ? at : new Vec3(at.x, Math.floor(at.y) + (i % 2 == 1 ? (i + 1) / 2 * .5 : -i / 2 * .5) + .001, at.z);
            if (Math.abs(feet.y - at.y) <= 6 && open(p, new AABB(feet.x - .3, feet.y, feet.z - .3, feet.x + .3, feet.y + 1.8, feet.z + .3))) return feet;
        }
        return null;
    }
    private static boolean open(ServerPlayer p, AABB box) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = OldLand.state(p, pos);
            if (state == null) return false;
            for (AABB part : OldGround.shape(state, pos).toAabbs()) if (part.move(pos).intersects(box)) return false;
        }
        return true;
    }

    /** What the server answers {@link OldGround} with, while anybody walks. */
    private static final OldGround.Walkers GROUND = new OldGround.Walkers() {
        @Override public boolean walks(Entity body) { Walking w = WALKING.get(body.getUUID()); return w != null && w.p == body; }
        @Override public @Nullable BlockState state(Entity body, BlockPos pos) { Walking w = WALKING.get(body.getUUID()); return w == null ? null : OldLand.state(w.land, pos); }
    };
    /** On only while somebody walks, so everybody else's steps cost one field read. */
    private static void ground() { OldGround.server(WALKING.isEmpty() ? null : GROUND); }

    static void leave(ServerPlayer p) { stop(p); }

    static void stop(ServerPlayer p) {
        Walking w = WALKING.remove(p.getUUID());
        if (w == null) return;
        ground();
        if (w.land == p) {
            flag(p, WALKING_FLAG, false);
            for (Walking other : List.copyOf(WALKING.values())) if (other.land == p) stop(other.p);
        }
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(FAST);
        p.resetFallDistance();
        tell(p, w.land, 0);
        if (!p.isAlive() || p.isRemoved()) return;
        Vec3 back = back(p);
        if (back.distanceToSqr(p.position()) > .001) StyleHits.blink(p, back);
        com.jayptucker.heroesevolved.combat.StyleMotion.cushion(p, 60);
        show(w.land, Piece.WW_FORM, back.add(0, 1, 0), back.add(0, 2, 0), 1, p, 0);
        sound(p, back, SoundEvents.AMETHYST_CLUSTER_PLACE, 1, 1.1F);
        sound(p, back, SoundEvents.GLASS_BREAK, .5F, 1.4F);
        if (w.land == p) pose(p, ArmPose.WW_WALK_OUT, 12);
    }

    /** Where they come back: here, or, inside something, the nearest open space. */
    private static Vec3 back(ServerPlayer p) {
        Vec3 at = p.position();
        if (SpeedService.safe(p, at)) return at;
        Vec3 best = null;
        double least = Double.MAX_VALUE;
        for (int y = -8; y <= 24; y++) for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            double d = x * x + z * z + y * y * (y < 0 ? 2 : 1);
            if (d >= least) continue;
            Vec3 there = new Vec3(Math.floor(at.x) + .5 + x, Math.floor(at.y) + y + .001, Math.floor(at.z) + .5 + z);
            if (SpeedService.safe(p, there)) { best = there; least = d; }
        }
        return best == null ? at.add(0, 25, 0) : best;
    }

    static void tick(MinecraftServer server) {
        for (Walking w : List.copyOf(WALKING.values())) {
            ServerPlayer p = w.p;
            if (!WALKING.containsKey(p.getUUID())) continue;
            long now = Reserve.now(p);
            int age = (int) (now - w.since);
            if (!p.isAlive() || p.isRemoved() && !p.isAlive() || p.level() != w.land.level() || !w.land.isAlive() || now >= w.until || OldLand.snapshot(w.land, p.blockPosition()) == null) { stop(p); continue; }
            p.resetFallDistance();
            if (w.told < now - 40) { w.told = (int) now; tell(p, w.land, (int) (w.until - now)); }
            if (w.land != p) continue;
            // Each stretch of it strains a shard.
            if (age > 0 && age % 40 == 0) Shards.SHARDS.crack(p, p.getRandom().nextInt(Shards.MOST));
            if (age % 10 == 0) {
                OldLand.use(p);
                Vec3 v = p.position().subtract(p.xo, p.yo, p.zo).multiply(1, 0, 1);
                Vec3 ahead = v.lengthSqr() > .002 ? v.normalize() : StyleHits.level(p);
                OldLand.want(p, BlockPos.containing(p.position().add(ahead.scale(16))));
            }
            if (w.until - now == 20) sound(p, p.position(), SoundEvents.GLASS_BREAK, .5F, .6F);
        }
    }

    // ---- Nothing here touches them, and they touch nothing

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void hurt(LivingIncomingDamageEvent event) {
        if (WALKING.isEmpty() || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (walking(event.getEntity()) || event.getSource().getDirectEntity() != null && walking(event.getSource().getDirectEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void target(LivingChangeTargetEvent event) {
        if (!WALKING.isEmpty() && event.getNewAboutToBeSetTarget() != null && walking(event.getNewAboutToBeSetTarget())) event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void attack(AttackEntityEvent event) { if (walking(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void use(PlayerInteractEvent.RightClickBlock event) { if (walking(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void use(PlayerInteractEvent.EntityInteract event) { if (walking(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void dig(PlayerInteractEvent.LeftClickBlock event) { if (walking(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void dig(BlockEvent.BreakEvent event) { if (walking(event.getPlayer())) event.setCanceled(true); }

    static void clear() { WALKING.clear(); ground(); }
}
