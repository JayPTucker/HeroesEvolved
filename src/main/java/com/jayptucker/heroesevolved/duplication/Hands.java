package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.entity.projectile.ThrownEgg;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/**
 * Their hands are theirs: what the player does, every one of them that is copying does too, on whatever is in front of it.
 * A blow is one blow however many of them land it, dealt as one sum so the hurt timer can't eat all but the first, and the
 * fan opens a share for each one that landed. Anything placed, shot or worn out comes from the one pack there is.
 */
public final class Hands {
    private static final double REACH = 3;
    /** Set while what we do on their behalf would otherwise be copied again. */
    static boolean working;

    private Hands() {}

    /** What one plain blow of theirs is worth. */
    static double arm(ServerPlayer p) { return Math.max(1, p.getAttributeValue(Attributes.ATTACK_DAMAGE)); }

    static boolean pulls(BlockState state) {
        return state.getBlock() instanceof LeverBlock || state.getBlock() instanceof ButtonBlock || state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof FenceGateBlock;
    }
    static boolean holds(BlockState state) { return pulls(state) || state.getBlock() instanceof BasePressurePlateBlock; }

    // ---- A blow

    /** Every one of them whose hands are theirs and who can reach {@code t}. */
    static List<One> joined(ServerPlayer p, LivingEntity t) {
        List<One> out = new ArrayList<>();
        Selves s = Selves.known(p);
        // A clap of thunder has them out of step.
        if (s == null || s.now() < s.jolted) return out;
        for (One o : s.ones()) if (o.copies() && o.reaches(t, REACH)) out.add(o);
        return out;
    }
    /** Of those that could have been in a blow, was every one? */
    private static int everybody(ServerPlayer p) {
        Selves s = Selves.known(p);
        int n = 1;
        if (s != null) n += s.ones().size();
        return n;
    }

    /** What a blow of {@code base} by {@code n} of them comes to on {@code t}, with everything that goes into one. */
    private static double worth(ServerPlayer p, LivingEntity t, double base, int n) {
        Selves s = Selves.of(p);
        double sum = sum(n);
        // Facing the Wrong One: it can only face one of them, and the rest land in its back.
        if (n > 1 && has(p, "facing_wrong")) sum = 1 + (sum - 1) * 1.5;
        if (s.now() < s.alone) sum = Math.max(sum, sum(1 + Math.max(1, s.fallen)));
        double out = base * sum;
        if (s.now() < s.freshUntil) { out *= 1.5; s.freshUntil = -1000; StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1, 1); }
        if (s.owed > 0) { out += s.owed; show(p, Piece.DUP_HEARTS, Casts.centre(p), Casts.centre(t), 1, t, Math.min(8, 1 + (int) s.owed / 3)); s.owed = 0; }
        return out;
    }

    /** A blow of the power's own, from everyone near enough and {@code guests} who stepped out for it. Returns how many it was. */
    static int land(ServerPlayer p, LivingEntity t, double base, int guests, double size) { return strike(p, t, damage(p, base), guests, size); }
    /** A blow of the style's: worth what the style says, for each of them that is in reach. */
    static int strike(ServerPlayer p, LivingEntity t, double each, double size) { return strike(p, t, each, 0, size); }
    private static int strike(ServerPlayer p, LivingEntity t, double each, int guests, double size) {
        if (!t.isAlive() || !Casts.foe(p, t)) return 0;
        List<One> with = joined(p, t);
        int n = 1 + with.size() + guests + FullHouse.crowd(p, t), all = Math.max(n, everybody(p) + guests + FullHouse.extras(p));
        double hurt = worth(p, t, each, n);
        whole(p, t, n, all);
        try { StyleHits.hurt(p, t, (float) hurt); } finally { AsOne.done(); }
        landed(p, t, n, all, size, hurt);
        return n;
    }

    /** Their own swing has landed on {@code t} for {@code amount}: what everyone in it makes of that. */
    static float swung(ServerPlayer p, LivingEntity t, float amount) {
        Selves s = Selves.known(p);
        if (s == null || working) return amount;
        s.foe = t; s.foeAt = s.handsAt = s.now();
        List<One> with = joined(p, t);
        int n = 1 + with.size() + FullHouse.crowd(p, t);
        if (n == 1 && s.owed <= 0 && s.now() >= s.freshUntil && s.now() >= s.alone) return amount;
        int all = Math.max(n, everybody(p) + FullHouse.extras(p));
        float out = (float) worth(p, t, amount, n);
        whole(p, t, n, all);
        after(p, 1, () -> { AsOne.done(); landed(p, t, n, all, .85, out); });
        return out;
    }
    private static void whole(ServerPlayer p, LivingEntity t, int n, int all) { if (n > 1 && n >= all && has(p, "as_one")) AsOne.go(p, t); }

    private static void landed(ServerPlayer p, LivingEntity t, int n, int all, double size, double hurt) {
        Selves s = Selves.of(p);
        s.foe = t; s.foeAt = s.now();
        fan(p, t, n, all, size, p.position());
        if (n > 1) StyleHits.sound(p, t.position(), SoundEvents.BOOK_PAGE_TURN, 1, 1.5F - .1F * n);
        if (n > 1 && n >= all) FullHouse.HOUSE.gather(p, .085);
        if (n > 1) com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(p, com.jayptucker.heroesevolved.newpower.NewPowers.DUPLICATION);
        if (s.now() < s.alone) p.heal((float) Math.min(3, hurt * .15));
        FullHouse.twice(p, t, hurt);
        DuplicationNodes.now(p, t);
    }

    /** One opens a share of the fan for each of them that landed: a full circle is everyone. */
    static void fan(ServerPlayer p, LivingEntity t, int n, int all, double size, Vec3 from) {
        Vec3 c = Casts.centre(t), way = from.subtract(t.position()).multiply(1, 0, 1);
        way = way.lengthSqr() < 1e-4 ? StyleHits.level(p).scale(-1) : way.normalize();
        show(p, Piece.DUP_FAN, c, c.add(way), size * Math.clamp(.7 + t.getBbWidth() * .5, .9, 2.4), t, DuplicationService.fan(n, all, 0));
    }

    // ---- Every other swing

    /** They have swung at something, or at nothing: each one out of reach of it swings at whatever is in front of it. */
    static void swing(Selves s) {
        ServerPlayer p = s.p;
        s.handsAt = s.now();
        LivingEntity theirs = s.now() - s.foeAt <= 1 ? s.foe : null;
        for (One o : s.ones()) {
            if (!o.copies()) continue;
            after(p, 2, o::swing);
            if (s.now() < s.jolted || theirs != null && o.reaches(theirs, REACH) || s.now() - o.hitBackAt < 10) continue;
            LivingEntity at = null;
            double least = 1e9;
            for (LivingEntity t : StyleHits.foes(p, o.centre(), 4)) if (o.reaches(t, REACH) && t != theirs && (t instanceof net.minecraft.world.entity.monster.Enemy || t == s.foe || t == o.mark)) { double d = t.distanceToSqr(o.body); if (d < least) { least = d; at = t; } }
            if (at == null) continue;
            o.hitBackAt = s.now();
            LivingEntity hit = at;
            after(p, 2, () -> { if (hit.isAlive() && o.here()) { o.face(hit.position()); Casts.hurt(p, hit, arm(p)); fan(p, hit, 1, Math.max(2, s.count()), .75, o.at()); } });
        }
    }

    // ---- Shots

    /** An arrow of theirs is on its way: so is one from every hand, as long as there are arrows. */
    static void shot(ServerPlayer p, Projectile shot) {
        Selves s = Selves.known(p);
        if (s == null || working || s.count() < 2 && FullHouse.extras(p) == 0) return;
        ItemStack kind = shot instanceof AbstractArrow arrow ? arrow.getPickupItemStackOrigin() : shot instanceof Snowball || shot instanceof ThrownEgg ? ((ThrowableItemProjectile) shot).getItem() : ItemStack.EMPTY;
        if (kind.isEmpty() || shot instanceof net.minecraft.world.entity.projectile.ThrownTrident) return;
        s.handsAt = s.now();
        boolean line = has(p, "firing_line"), free = p.getAbilities().instabuild || shot instanceof AbstractArrow a && a.pickup == AbstractArrow.Pickup.CREATIVE_ONLY;
        Vec3 v = shot.getDeltaMovement(), at = shot.position();
        Vec3 lands = p.level().clip(new net.minecraft.world.level.ClipContext(at, at.add(v.normalize().scale(60)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getLocation();
        LivingEntity aimed = StyleHits.aimed(p, 48, .6);
        if (aimed != null) lands = Casts.centre(aimed);
        double speed = v.length();
        for (One o : s.ones()) {
            if (!o.copies() || o.at().distanceToSqr(p.position()) > 24 * 24) continue;
            if (!free && !take(p, kind)) { say(p, "duplication.heroesevolved.no_more_arrows"); break; }
            Vec3 from = o.body.getEyePosition().add(o.body.getLookAngle().scale(.4)), to = line || aimed != null ? lands.subtract(from) : v;
            Vec3 way = to.normalize();
            // Each lifts its bow a little for the distance, as theirs did.
            if (to != v) way = way.add(0, Math.clamp(to.horizontalDistance() * .0062, 0, .3), 0).normalize();
            o.body.face(yaw(way));
            var copy = shot.getType().create(p.serverLevel());
            if (!(copy instanceof Projectile made)) return;
            net.minecraft.nbt.CompoundTag tag = shot.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            tag.remove("UUID");
            made.load(tag);
            made.setOwner(p);
            made.moveTo(from.x, from.y, from.z);
            made.shoot(way.x, way.y, way.z, (float) speed, line ? 0 : 1.2F);
            working = true;
            try { p.serverLevel().addFreshEntity(made); } finally { working = false; }
            if (line) Bending.add(made, aimed, lands);
            o.swing();
        }
    }
    private static boolean take(ServerPlayer p, ItemStack kind) {
        for (ItemStack stack : p.getInventory().items) if (ItemStack.isSameItemSameComponents(stack, kind)) { stack.shrink(1); return true; }
        ItemStack off = p.getOffhandItem();
        if (ItemStack.isSameItemSameComponents(off, kind)) { off.shrink(1); return true; }
        return false;
    }

    /** Firing Line: every one of their arrows bends to where theirs lands. */
    static final class Bending {
        private record Bent(Projectile shot, LivingEntity at, Vec3 spot, long until) {}
        private static final List<Bent> ALL = new ArrayList<>();
        static void add(Projectile shot, LivingEntity at, Vec3 spot) { ALL.add(new Bent(shot, at, spot, shot.level().getGameTime() + 40)); }
        static void tick() {
            ALL.removeIf(b -> b.shot.isRemoved() || b.shot.level().getGameTime() > b.until || b.shot.getDeltaMovement().lengthSqr() < .04);
            for (Bent b : ALL) {
                Vec3 to = (b.at != null && b.at.isAlive() ? Casts.centre(b.at) : b.spot).subtract(b.shot.position()), v = b.shot.getDeltaMovement();
                if (to.lengthSqr() < 1) continue;
                b.shot.setDeltaMovement(v.normalize().lerp(to.normalize(), .35).normalize().scale(v.length()));
                b.shot.hasImpulse = true;
            }
        }
        static void clear() { ALL.clear(); }
    }

    // ---- Levers, buttons, doors

    /** They have pulled one: each of the rest pulls whatever is in front of it. */
    static void used(ServerPlayer p, BlockPos theirs) {
        Selves s = Selves.known(p);
        if (s == null || working) return;
        s.handsAt = s.now();
        if (!pulls(p.level().getBlockState(theirs))) return;
        for (One o : s.ones()) {
            if (!o.copies()) continue;
            BlockPos at = inFront(o, theirs);
            if (at == null || !WorldMutationPolicy.mayUse(p, o.level(), at)) continue;
            after(p, 2, () -> {
                if (!o.here()) return;
                o.face(Vec3.atCenterOf(at)); o.swing();
                BlockState state = o.level().getBlockState(at);
                if (!pulls(state)) return;
                working = true;
                try { state.useWithoutItem(o.level(), p, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)); } finally { working = false; }
            });
        }
    }
    private static BlockPos inFront(One o, BlockPos not) {
        BlockPos best = null;
        double least = 3.4 * 3.4;
        for (BlockPos at : BlockPos.betweenClosed(o.body.blockPosition().offset(-3, -1, -3), o.body.blockPosition().offset(3, 2, 3))) {
            if (at.equals(not) || !pulls(o.level().getBlockState(at))) continue;
            double d = at.distToCenterSqr(o.body.getX(), o.body.getEyeY() - .4, o.body.getZ());
            if (d < least) { least = d; best = at.immutable(); }
        }
        return best;
    }

    // ---- Light Work: they work as you work

    /** How many of them are near enough to {@code at} to take the next block along; in a Full House that will work, the crowd too. */
    private static int workers(ServerPlayer p, BlockPos at) {
        Selves s = Selves.known(p);
        if (s == null || !has(p, "light_work") && !(FullHouse.HOUSE.surging(p) && has(p, "all_hands"))) return 0;
        int n = 0;
        for (One o : s.ones()) if (o.copies() && at.distToCenterSqr(o.at()) < 8 * 8) n++;
        return n + (has(p, "all_hands") ? FullHouse.extras(p) : 0);
    }
    /** A block of theirs has gone: the next ones along go too, one for each of them, with the same tool. */
    static void dug(ServerPlayer p, BlockPos at, BlockState was) {
        if (working) return;
        Selves s = Selves.known(p);
        if (s != null) s.handsAt = s.now();
        int n = workers(p, at);
        if (n == 0) return;
        List<BlockPos> next = along(p, at, n, b -> p.level().getBlockState(b).getBlock() == was.getBlock());
        int i = 0;
        for (BlockPos b : next) after(p, 3 + i++ / 3, () -> {
            BlockState state = p.level().getBlockState(b);
            if (state.getBlock() != was.getBlock() || p.getMainHandItem().isEmpty() && state.requiresCorrectToolForDrops()) return;
            // Harvested ripe or not at all: nobody pulls up what was just planted.
            if (state.getBlock() instanceof net.minecraft.world.level.block.CropBlock crop && !crop.isMaxAge(state)) return;
            working = true;
            try { p.gameMode.destroyBlock(b); } finally { working = false; }
        });
        if (s != null) for (One o : s.ones()) if (o.copies()) o.swing();
    }
    /** The same for a block set down or a seed planted: out of the same stack, until it is empty. */
    static void placed(ServerPlayer p, BlockPos at, BlockState now) {
        if (working) return;
        Selves s = Selves.known(p);
        if (s != null) s.handsAt = s.now();
        int n = workers(p, at);
        InteractionHand hand = p.getMainHandItem().getItem() instanceof BlockItem item && item.getBlock() == now.getBlock() ? InteractionHand.MAIN_HAND : p.getOffhandItem().getItem() instanceof BlockItem other && other.getBlock() == now.getBlock() ? InteractionHand.OFF_HAND : null;
        if (n == 0 || hand == null) return;
        BlockState under = p.level().getBlockState(at.below());
        List<BlockPos> next = along(p, at, n, b -> p.level().getBlockState(b).canBeReplaced() && (under.isAir() || !p.level().getBlockState(b.below()).canBeReplaced() || p.level().getBlockState(b.below()).getBlock() == under.getBlock()));
        int i = 0;
        for (BlockPos b : next) after(p, 3 + i++ / 3, () -> {
            ItemStack stack = p.getItemInHand(hand);
            if (!(stack.getItem() instanceof BlockItem item) || item.getBlock() != now.getBlock() || !p.level().getBlockState(b).canBeReplaced()) return;
            working = true;
            try { stack.useOn(new UseOnContext(p.level(), p, hand, stack, new BlockHitResult(Vec3.atBottomCenterOf(b), Direction.UP, b.below(), false))); } finally { working = false; }
        });
    }
    /** The {@code n} nearest places beside {@code at} that will do, spreading out from it on the level first. */
    private static List<BlockPos> along(ServerPlayer p, BlockPos at, int n, java.util.function.Predicate<BlockPos> will) {
        List<BlockPos> out = new ArrayList<>(), edge = new ArrayList<>(List.of(at));
        java.util.Set<BlockPos> seen = new java.util.HashSet<>(edge);
        Direction ahead = p.getDirection(), side = ahead.getClockWise();
        Direction[] order = {side, side.getOpposite(), ahead, ahead.getOpposite(), Direction.UP, Direction.DOWN};
        for (int i = 0; i < edge.size() && out.size() < n && i < 80; i++) for (Direction d : order) {
            BlockPos next = edge.get(i).relative(d);
            if (out.size() >= n || !seen.add(next) || next.distManhattan(at) > 8 || !p.level().hasChunkAt(next) || p.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(next)) || !WorldMutationPolicy.mayAffect(p, (ServerLevel) p.level(), next) || !will.test(next)) continue;
            out.add(next); edge.add(next);
        }
        return out;
    }
    /** A fish on their line is a fish on every line that is in the water. */
    static void fished(ServerPlayer p, Vec3 at) {
        Selves s = Selves.known(p);
        if (s == null || !has(p, "light_work")) return;
        for (One o : s.ones()) {
            if (!o.copies() || o.at().distanceToSqr(p.position()) > 144) continue;
            var table = p.getServer().reloadableRegistries().getLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.FISHING);
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(p.serverLevel()).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, at)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, p.getMainHandItem()).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.FISHING);
            for (ItemStack caught : table.getRandomItems(params)) DuplicationService.give(p, caught);
            p.getMainHandItem().hurtAndBreak(1, p, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            o.swing();
        }
    }

    /** As One: with everybody in it, the blow that is landing goes through armour and a raised shield, and staggers a boss. */
    static final class AsOne {
        private static ServerPlayer by;
        private static LivingEntity on;
        private static final java.util.Map<java.util.UUID, Long> STAGGERED = new java.util.HashMap<>();
        static void go(ServerPlayer p, LivingEntity t) {
            by = p; on = t;
            long now = p.getServer().overworld().getGameTime();
            if (!Casts.boss(t) || now < STAGGERED.getOrDefault(p.getUUID(), -1000L)) return;
            STAGGERED.put(p.getUUID(), now + 600);
            Captives.hold(p, t, Captives.How.HELD, 40);
            if (t instanceof net.minecraft.world.entity.Mob mob) mob.getNavigation().stop();
            StyleMotion.push(t, StyleHits.level(p).scale(.25));
            show(p, Piece.DUP_FAN, Casts.centre(t), Casts.centre(t).add(StyleHits.level(p).scale(-1)), 2.2, t, DuplicationService.fan(1, 1, 2));
        }
        static boolean is(ServerPlayer p, LivingEntity t) { return by == p && on == t; }
        static void done() { by = null; on = null; }
        static void clear() { done(); STAGGERED.clear(); }
    }
}
