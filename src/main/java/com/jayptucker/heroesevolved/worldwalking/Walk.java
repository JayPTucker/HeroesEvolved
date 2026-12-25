package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.OldWalkPayload;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newworld.NewWorld;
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

import java.util.ArrayList;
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
 *
 * <p>It is a borrowed floor, and it can end: under a thin old world, in its End, down a hole somebody dug. So a walk only
 * begins where there is something of it to come down on, lets go of whoever falls out of it ({@link #falls}), and always
 * knows where they went in, to put them back there when there is no good place near where it ends ({@link Footing}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Walk {
    private static final ResourceLocation FAST = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "long_walk");

    /** How far they fall with nothing of the old land under them before it lets go: enough to jump a gap in it. */
    private static final double LETS_GO = 4;
    /** Where they went in, kept with the player too: a crash is the one end that can't put them back first. */
    private static final String WENT_IN = HeroesEvolved.MOD_ID + ":old_walk";

    private static final class Walking {
        final ServerPlayer p, land;
        final net.minecraft.server.level.ServerLevel level;
        final long since;
        long until;
        int told = -100;
        /** Where they went in; and whether it is somewhere to stand, which it isn't if they went in falling into the void. */
        Vec3 from;
        boolean sound;
        /** Where they were when there was last something of the old land under them; and whether they have fallen out of it since. */
        Vec3 firm;
        boolean fell;
        /** How long they were still going to burn as they went in. */
        final int fire;
        Walking(ServerPlayer p, ServerPlayer land, int ticks, Vec3 at) {
            this.p = p; this.land = land; level = p.serverLevel(); since = Reserve.now(p); until = since + ticks;
            firm = at;
            fire = Math.max(0, p.getRemainingFireTicks());
            Vec3 good = Footing.near(p, p.position());
            from = good == null ? p.position() : good;
            sound = good != null;
            keep();
        }
        /** This world's lava and fire are nothing to a walker, but they set the body alight all the same, to burn once the walk was over. */
        void cool() { if (p.getRemainingFireTicks() > fire) p.setRemainingFireTicks(fire); }
        void keep() {
            var in = new net.minecraft.nbt.CompoundTag();
            in.putDouble("x", from.x); in.putDouble("y", from.y); in.putDouble("z", from.z);
            in.putString("level", level.dimension().location().toString());
            p.getPersistentData().put(WENT_IN, in);
        }
    }
    private static final Map<UUID, Walking> WALKING = new HashMap<>();

    /** How much further off the end of a walk is put, each time, while somebody has another of them to hold on to. */
    private static final int HELD_ON = 80;

    private Walk() {}

    public static boolean walking(Entity e) { return !WALKING.isEmpty() && WALKING.containsKey(e.getUUID()); }

    static int ticks(ServerPlayer p) { return (has(p, "long_walk") ? LONG_WALK_TICKS : WALK_TICKS) + (NewWorld.END.equals(p.level().dimension()) ? WALK_END_MORE : 0); }

    /** Goes in, with {@code with}. False (and why, to the player) if the old land isn't known here or is solid. */
    static boolean start(ServerPlayer p, List<ServerPlayer> with) {
        if (walking(p)) return true;
        if (OldLand.deep(p)) { say(p, "worldwalking.heroesevolved.too_deep"); return false; }
        if (OldLand.snapshot(p, p.blockPosition()) == null) { say(p, "worldwalking.heroesevolved.not_yet"); return false; }
        p.stopRiding();
        Vec3 at = room(p, p.position(), true);
        if (at == null) {
            if (room(p, p.position(), false) == null) say(p, "worldwalking.heroesevolved.too_deep");
            // Open there, and nothing of it below: the two grounds have to be lined up again from here.
            else say(p, OldLand.anew(p) ? "worldwalking.heroesevolved.not_yet" : "worldwalking.heroesevolved.no_footing");
            return false;
        }
        // Who is near is asked first: going in may lift the bearer onto higher ground, away from them.
        List<ServerPlayer> asked = new ArrayList<>(with);
        for (ServerPlayer friend : com.jayptucker.heroesevolved.duplication.Reactions.comes(p)) if (!asked.contains(friend)) asked.add(friend);
        List<ServerPlayer> near = asked.stream().filter(friend -> friend.distanceToSqr(p) < 16).toList();
        begin(p, p, at);
        for (ServerPlayer friend : near) {
            friend.stopRiding();
            Vec3 there = room(p, friend.position(), true);
            if (there != null) begin(friend, p, there);
        }
        pose(p, ArmPose.WW_WALK_IN, 14);
        return true;
    }

    private static void begin(ServerPlayer p, ServerPlayer land, Vec3 at) {
        WALKING.put(p.getUUID(), new Walking(p, land, ticks(land), at));
        ground();
        if (at.distanceToSqr(p.position()) > .001) StyleHits.blink(p, at);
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

    /**
     * The nearest place from {@code at} with room for a body in the old land: up a little if its ground is higher.
     * {@code held}: and with something of it underneath. Open is not enough: so is all that lies below a world's bedrock.
     */
    private static @Nullable Vec3 room(ServerPlayer p, Vec3 at, boolean held) {
        for (int i = 0; i < 26; i++) {
            Vec3 feet = i == 0 ? at : new Vec3(at.x, Math.floor(at.y) + (i % 2 == 1 ? (i + 1) / 2 * .5 : -i / 2 * .5) + .001, at.z);
            AABB body = new AABB(feet.x - .3, feet.y, feet.z - .3, feet.x + .3, feet.y + 1.8, feet.z + .3);
            if (Math.abs(feet.y - at.y) <= 6 && open(p, body) && (!held || OldLand.under(p, body))) return feet;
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
        w.cool();
        tell(p, w.land, 0);
        p.getPersistentData().remove(WENT_IN);
        if (!p.isAlive() || p.isRemoved()) return;
        Vec3 back = p.level() == w.level ? back(p, w.fell ? w.firm : p.position(), w.from) : back(p, p.position(), null);
        show(w.land, Piece.WW_FORM, back.add(0, 1, 0), back.add(0, 2, 0), 1, p, 0);
        sound(p, back, SoundEvents.AMETHYST_CLUSTER_PLACE, 1, 1.1F);
        sound(p, back, SoundEvents.GLASS_BREAK, .5F, 1.4F);
        if (w.land == p) pose(p, ArmPose.WW_WALK_OUT, 12);
    }

    /** They come back at {@code at}, or the nearest good place to it, or where they went in; and however far down its ground is, they land soft. */
    private static Vec3 back(ServerPlayer p, Vec3 at, @Nullable Vec3 from) {
        Vec3 back = Footing.back(p, at, from);
        if (back.distanceToSqr(p.position()) > .001) StyleHits.blink(p, back);
        Footing.Floor floor = Footing.under(p, back);
        com.jayptucker.heroesevolved.combat.StyleMotion.cushion(p, 60 + (floor == null ? 0 : (int) Math.max(0, back.y - floor.y())));
        return back;
    }

    /** The old land has let go of them: they are past its edge, or down a hole in it, with nothing of it below; or under the whole of this world. */
    private static boolean falls(Walking w) {
        boolean under = w.p.getY() < w.level.getMinBuildHeight();
        if (!under && OldLand.under(w.land, w.p.getBoundingBox())) { w.firm = w.p.position(); return false; }
        return w.fell = under || w.p.getY() < w.firm.y - LETS_GO;
    }

    /** The game stopped under them in the middle of a walk: where they were saved may be the inside of a hill. */
    @SubscribeEvent public static void joined(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) repair(p);
    }
    static void repair(ServerPlayer p) {
        if (walking(p) || !p.getPersistentData().contains(WENT_IN)) return;
        var in = p.getPersistentData().getCompound(WENT_IN);
        p.getPersistentData().remove(WENT_IN);
        p.serverLevel().getChunkAt(p.blockPosition());
        back(p, p.position(), in.getString("level").equals(p.level().dimension().location().toString()) ? new Vec3(in.getDouble("x"), in.getDouble("y"), in.getDouble("z")) : null);
    }

    static void tick(MinecraftServer server) {
        for (Walking w : List.copyOf(WALKING.values())) {
            ServerPlayer p = w.p;
            if (!WALKING.containsKey(p.getUUID())) continue;
            long now = Reserve.now(p);
            // A Duplicator walks it for as long as another of them is still out here to hold on to, and so do they all.
            if (w.until - now <= HELD_ON / 2 && com.jayptucker.heroesevolved.duplication.Reactions.holds(p, w.land))
                for (Walking other : WALKING.values()) if (other.land == w.land) other.until = Math.max(other.until, now + HELD_ON);
            int age = (int) (now - w.since);
            if (!p.isAlive() || p.isRemoved() && !p.isAlive() || p.level() != w.land.level() || !w.land.isAlive() || now >= w.until || OldLand.snapshot(w.land, p.blockPosition()) == null || falls(w)) { stop(p); continue; }
            p.resetFallDistance();
            w.cool();
            if (!w.sound && age % 5 == 0 && Footing.stands(w.level, p.getBoundingBox())) { w.from = p.position(); w.sound = true; w.keep(); }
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

    /** The world is stopping: everyone is put back before they are saved. */
    static void clear() { for (Walking w : List.copyOf(WALKING.values())) stop(w.p); WALKING.clear(); ground(); }
}
