package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What isn't written down: the seven techniques found by trying things, and what a runner makes of a bridge. */
public final class ForceHidden {
    /** How long they stand behind somebody; how long a Goldfish lasts; how long the sun takes. */
    static final int COLD = 200, GOLDFISH = 1200, SUN = 50, UMBRELLA = 600;
    private static final class Behind { UUID who; int ticks; boolean ready; long until; }
    private static final Map<UUID, Behind> BEHIND = new HashMap<>();
    private ForceHidden() {}
    static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.INVISIBILITY_ID, technique); }

    /** Knock Knock: a pane in a doorway, and somebody walks into it. */
    static void knockKnock(Pane pane, LivingEntity t) {
        if (Casts.boss(t) || !doorway(pane) || !find(pane.owner, "knock_knock")) return;
        Panes.flat(t, 40);
        ItemStack held = t.getMainHandItem();
        if (!held.isEmpty()) {
            t.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            var drop = t.spawnAtLocation(held);
            // A person's is only theirs to pick up again.
            if (drop != null) { drop.setPickUpDelay(30); if (t instanceof ServerPlayer p) drop.setTarget(p.getUUID()); }
        }
        ForceMoves.sound(pane.owner, t.position(), SoundEvents.VILLAGER_NO, .4F, .7F);
    }
    /** Something solid close on either side of it, where they walk. */
    private static boolean doorway(Pane pane) {
        if (pane.kind == Pane.Kind.CAGE) return false;
        Vec3[] f = ForceGeometry.frame(pane.normal());
        Vec3 low = pane.at().add(0, -pane.height / 2 + .9, 0);
        for (double side : new double[] {1, -1}) {
            boolean met = false;
            for (double d = .6; d <= 1.7 && !met; d += .35) {
                BlockPos at = BlockPos.containing(low.add(f[0].scale(side * d)));
                met = !pane.level.getBlockState(at).getCollisionShape(pane.level, at).isEmpty();
            }
            if (!met) return false;
        }
        return true;
    }

    /** Mind the Gap: Lens Shield, looking at a bridge of theirs with somebody on it, takes it away. */
    static boolean gap(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        var hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(24)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        for (Pane q : Panes.theirs(p, Pane.Kind.BRIDGE)) {
            List<LivingEntity> on = on(q);
            if (on.isEmpty() || !q.cells.contains(hit.getBlockPos()) && on.stream().noneMatch(t -> t.getBoundingBox().inflate(.4).clip(eye, eye.add(p.getLookAngle().scale(24))).isPresent())) continue;
            Panes.end(q, 0);
            ForceMoves.pose(p, ArmPose.FORCE_QUIET, 12);
            return true;
        }
        return false;
    }
    private static List<LivingEntity> on(Pane q) {
        if (q.cells.isEmpty()) return List.of();
        return q.level.getEntitiesOfClass(LivingEntity.class, net.minecraft.world.phys.AABB.encapsulatingFullBlocks(q.cells.getFirst(), q.cells.getLast()).inflate(1, 2, 1),
                t -> t.isAlive() && ForceFieldService.foe(q.owner, t) && q.cells.contains(BlockPos.containing(t.getX(), t.getY() - .3, t.getZ())));
    }
    /** Whoever was on it falls, and it's twice as hard as it should be. */
    static void goes(Pane q) {
        for (LivingEntity t : on(q)) {
            Vec3 g = ForceMoves.ground(q.owner, t.position().add(0, -1.2, 0), 40);
            if (g != null && t.getY() - g.y < 3 || !find(q.owner, "mind_the_gap")) continue;
            double drop = g == null ? 20 : t.getY() - g.y;
            t.fallDistance = (float) Math.min(24, drop);
            t.setDeltaMovement(0, -.3, 0);
            t.hurtMarked = true;
        }
    }

    /** Goldfish: a bubble round themselves, under water, is full of air. */
    private static void goldfish(ServerPlayer p) {
        if (!p.isUnderWater() || !ForceFieldService.shelteredBySelf(p) || !find(p, "goldfish")) return;
        ForceFieldService.keepShelter(p, GOLDFISH);
        p.setAirSupply(p.getMaxAirSupply());
    }

    /** Umbrella: a pane lifted over their head, in the rain. Returns true if it's become one. */
    static boolean umbrella(ServerPlayer p) {
        if (!Panes.wet(p.serverLevel(), p.getEyePosition()) || p.isUnderWater() || !find(p, "umbrella")) return false;
        for (Pane q : Panes.theirs(p, Pane.Kind.UMBRELLA)) Panes.end(q, 0);
        Panes.put(new Pane(p, Pane.Kind.UMBRELLA, p.position().add(0, 2.7, 0), new Vec3(0, 1, 0), 4, 4, ForceMoves.most(p), UMBRELLA));
        ForceMoves.pose(p, ArmPose.FORCE_PARASOL, 20);
        return true;
    }

    /** Magnifying Glass: a pane held still in the noon sun. */
    static void held(ServerPlayer p, int age) {
        ServerLevel level = p.serverLevel();
        long day = level.getDayTime() % 24000;
        if (age < SUN || age % SUN != 0 || day < 4000 || day > 8000 || level.isRaining() || !level.canSeeSky(BlockPos.containing(p.getEyePosition())) || p.getDeltaMovement().horizontalDistance() > .02) return;
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(5)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) return;
        BlockPos at = hit.getBlockPos();
        var s = level.getBlockState(at);
        if (s.getBlock() instanceof AbstractFurnaceBlock && level.getBlockEntity(at) instanceof AbstractFurnaceBlockEntity furnace) {
            if (furnace.getItem(0).isEmpty() || !HiddenThings.mayTouch(p, at) || !find(p, "magnifying_glass")) return;
            // A coal's worth of sun, if there's nothing burning in it already.
            if (!s.getValue(AbstractFurnaceBlock.LIT) && furnace.getItem(1).isEmpty()) furnace.setItem(1, new ItemStack(Items.STICK));
        } else {
            BlockPos fire = s.canBeReplaced() && !s.isAir() ? at : at.relative(hit.getDirection());
            if (!s.isFlammable(level, at, hit.getDirection()) && !s.is(Blocks.DEAD_BUSH) || !WorldMutationPolicy.mayAffect(p, level, fire) || !find(p, "magnifying_glass")) return;
            if (level.getBlockState(fire).canBeReplaced()) level.setBlockAndUpdate(fire, net.minecraft.world.level.block.BaseFireBlock.getState(level, fire));
        }
        ForceMoves.show(p, Piece.FORCE_SUNBEAM, ForceGeometry.shieldCentre(eye, p.getLookAngle()), hit.getLocation(), 1, null);
        ForceMoves.sound(p, hit.getLocation(), SoundEvents.FLINTANDSTEEL_USE, .8F, .7F);
    }

    /** Snow Globe: a foe in a bubble, in the snow, and it rolls. */
    static void snowGlobe(ServerPlayer p, LivingEntity t) {
        BlockPos at = t.blockPosition();
        boolean snow = t.level().getBlockState(at).is(net.minecraft.tags.BlockTags.SNOW) || t.level().getBlockState(at.below()).is(net.minecraft.tags.BlockTags.SNOW)
                || t.level().isRaining() && t.level().getBiome(at).value().coldEnoughToSnow(at);
        if (!snow || !find(p, "snow_globe")) return;
        int ticks = Casts.boss(t) ? 20 : t instanceof ServerPlayer ? 60 : 120;
        t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, false, false, true));
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 2, false, false, true));
        t.setTicksFrozen(Math.max(t.getTicksFrozen(), t.getTicksRequiredToFreeze() - 1));
        if (t instanceof Mob m && !Casts.boss(m)) { m.setTarget(null); m.getNavigation().stop(); }
        ForceMoves.show(p, Piece.FORCE_MITT, t.position(), t.position(), ticks / 20.0, t, 2);
    }

    // ---- Right Behind You
    private static void behindYou(ServerPlayer p) {
        Behind b = BEHIND.computeIfAbsent(p.getUUID(), id -> new Behind());
        long now = ForceFieldService.now(p);
        if (b.ready) { if (now > b.until || !InvisibilityService.isUnseen(p)) b.ready = false; return; }
        LivingEntity near = !InvisibilityService.isUnseen(p) || p.swinging ? null : ForceMoves.foes(p, p.position().add(0, .9, 0), 2).stream().filter(t -> b.who == null || t.getUUID().equals(b.who)).findFirst().orElse(null);
        if (near == null) { b.who = null; b.ticks = 0; return; }
        if (b.who == null) b.who = near.getUUID();
        if ((b.ticks += 5) < COLD || !find(p, "right_behind_you")) return;
        b.ready = true; b.until = now + COLD; b.ticks = 0;
        near.setTicksFrozen(near.getTicksRequiredToFreeze() - 1);
        if (near instanceof Mob m) { m.getNavigation().stop(); m.getLookControl().setLookAt(m.getX() - m.getLookAngle().x * 3, m.getEyeY(), m.getZ() - m.getLookAngle().z * 3); }
        ForceMoves.sound(p, near.position(), SoundEvents.SOUL_ESCAPE.value(), 1, .7F);
    }
    /** What their first blow's worth on somebody who's felt them there: double, from behind and unseen. */
    static double behind(ServerPlayer p, LivingEntity t) {
        Behind b = BEHIND.get(p.getUUID());
        if (b == null || !b.ready || !t.getUUID().equals(b.who) || !InvisibilityService.isUnseen(p)) return 1;
        Vec3 to = p.position().subtract(t.position()).multiply(1, 0, 1).normalize();
        if (to.dot(Vec3.directionFromRotation(0, t.getYHeadRot())) > .2) return 1;
        b.ready = false; b.who = null;
        return 2;
    }

    /** With Superspeed: whoever can run runs faster on a bridge they've been given. */
    static void racetrack(Pane bridge, ServerPlayer runner) {
        if (runner == bridge.owner || !SpeedService.active(runner)) return;
        runner.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 15, 1, false, false));
        bridge.until = Math.max(bridge.until, ForceFieldService.now(bridge.owner) + 60);
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 5 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (ForceMoves.mine(p)) each(p);
    }
    /** For one of them, every five ticks (the tests' people are in no list). */
    static void each(ServerPlayer p) { behindYou(p); goldfish(p); }
    static void forget(ServerPlayer p) { BEHIND.remove(p.getUUID()); }
    static void clear() { BEHIND.clear(); }
}
