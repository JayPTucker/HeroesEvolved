package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.duplication.One.Job;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/** The tree's own keys (Shield Wall, Errand, Even Shares, Take It for You, Everybody Now), and somebody to catch them. */
public final class DuplicationNodes {
    private record Chest(ServerLevel level, BlockPos pos) {}
    private static final Map<UUID, Deque<Chest>> CHESTS = new HashMap<>();
    private static final Map<UUID, Long> IN_STEP = new HashMap<>();
    private static final double BEHIND = 5, FRIEND = 24, STEP = 16;

    private DuplicationNodes() {}

    public static boolean canUse(ServerPlayer p, String node) {
        return switch (node) {
            case "errand" -> { if (chest(p) != null) yield true; say(p, "duplication.heroesevolved.no_chest"); yield false; }
            case "even_shares" -> { if (Selves.of(p).count() > 1) yield true; say(p, "duplication.heroesevolved.nobody_out"); yield false; }
            case "take_it" -> { if (friend(p) != null) yield true; say(p, "duplication.heroesevolved.no_friend"); yield false; }
            default -> true;
        };
    }
    public static boolean activate(ServerPlayer p, String node) {
        return switch (node) {
            case "shield_wall" -> { Casts.stop(p, Wall.class); Casts.start(new Wall(p)); yield true; }
            case "errand" -> errand(p);
            case "even_shares" -> even(p);
            case "take_it" -> takes(p);
            case "everybody_now" -> { Casts.stop(p, Now.class); Casts.start(new Now(p)); yield true; }
            default -> false;
        };
    }

    // ---- Shield Wall

    /** Shoulder to shoulder, arms up, and forward together: nothing gets past from the front. */
    static final class Wall extends Casts.Cast {
        final List<One> with = AllTogether.call(p, p.position());
        Wall(ServerPlayer p) {
            super(p, NewPowers.DUPLICATION);
            flag(p, WALL, true);
            sound(p, p.position(), SoundEvents.SHIELD_BLOCK, 1, .7F);
            show(p, Piece.DUP_WALL, p.position(), p.position().add(StyleHits.level(p)), Math.max(2, with.size() + 1), p, with.isEmpty() ? 1 : 0);
            stands(Piece.DUP_WALL, p.position(), WALL_LASTS);
        }
        int n() { return Math.max(2, with.size() + 1); }
        @Override protected boolean tick() {
            Vec3 way = StyleHits.level(p), right = StyleHits.right(way);
            if (age % 20 == 1) { mine(p, ArmPose.DUP_WALL, 26); for (One o : with) if (o.here()) o.pose(ArmPose.DUP_WALL, 26); }
            int k = 0;
            for (One o : with) if (o.here() && o.job.copies()) {
                Vec3 to = p.position().add(right.scale((k % 2 == 0 ? 1 : -1) * (k / 2 + 1) * WALL_WIDE)).subtract(o.at());
                k++;
                o.body.runToward(to.length() > .8 ? to.normalize().scale(.8) : to);
                o.body.face(p.getYRot());
            }
            return age < WALL_LASTS;
        }
        @Override protected void end() { flag(p, WALL, false); com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.DUP_WALL); }
        /** Whether whatever comes from {@code from} at {@code body} meets the wall first. */
        boolean stops(LivingEntity body, Vec3 from) {
            if (from == null) return false;
            Vec3 way = StyleHits.level(p), right = StyleHits.right(way);
            double ahead = from.subtract(p.position()).dot(way), in = body.position().subtract(p.position()).dot(way), side = Math.abs(body.position().subtract(p.position()).dot(right));
            return ahead > .25 && in < .8 && in > -BEHIND && side < n() * WALL_WIDE * .5 + 1.2;
        }
    }
    static boolean walls(ServerPlayer p, LivingEntity body, Vec3 from) {
        Wall wall = Casts.running(p, Wall.class);
        if (wall == null || !wall.stops(body, from)) return false;
        Vec3 way = from.subtract(body.position()).multiply(1, 0, 1).normalize();
        show(p, Piece.DUP_FAN, Casts.centre(body).add(way.scale(.6)), Casts.centre(body).add(way.scale(1.6)), .6, null, fan(1, 1, 0));
        sound(p, body.position(), SoundEvents.SHIELD_BLOCK, 1, .9F);
        return true;
    }
    /** Anyone's wall between {@code victim} and where the blow came from. */
    static boolean walled(LivingEntity victim, DamageSource source) {
        for (Wall wall : Casts.all(Wall.class)) if (wall.level == victim.level() && (victim == wall.p || Allies.allied(wall.p, victim)) && source.getEntity() != wall.p && walls(wall.p, victim, source.getSourcePosition())) return true;
        return false;
    }

    // ---- Errand

    /** A chest of theirs, opened: one of them knows the way to it now. */
    static void opened(ServerPlayer p, BlockPos pos) {
        if (!wields(p) || !(p.level().getBlockEntity(pos) instanceof BaseContainerBlockEntity)) return;
        Deque<Chest> known = CHESTS.computeIfAbsent(p.getUUID(), id -> new ArrayDeque<>());
        Chest one = new Chest(p.serverLevel(), pos.immutable());
        known.remove(one); known.addFirst(one);
        while (known.size() > 24) known.removeLast();
    }
    /** The one they are facing, or the last they opened, as far off as one of them can go. */
    private static Chest chest(ServerPlayer p) {
        Chest best = null;
        double most = -9;
        int i = 0;
        for (Chest c : CHESTS.getOrDefault(p.getUUID(), new ArrayDeque<>())) {
            i++;
            if (c.level != p.serverLevel() || c.pos.distToCenterSqr(p.position()) > LEASH * LEASH || !c.level.hasChunkAt(c.pos) || !(c.level.getBlockEntity(c.pos) instanceof BaseContainerBlockEntity)) continue;
            double dot = Vec3.atCenterOf(c.pos).subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()), rank = (dot > .97 ? 2 : dot > .85 ? 1 : 0) - i * .01;
            if (rank > most) { most = rank; best = c; }
        }
        return best;
    }
    private static boolean errand(ServerPlayer p) {
        Selves s = Selves.of(p);
        Chest c = chest(p);
        if (c == null) return false;
        One o = s.nearest(Vec3.atCenterOf(c.pos), true);
        if (o == null) o = s.stepOut(p.position().add(StyleHits.level(p).scale(1.1)), Job.FOLLOW, true);
        if (o == null) return false;
        Vec3 beside = Vec3.atBottomCenterOf(c.pos);
        o.told(Job.ERRAND, null, beside);
        o.block = c.pos;
        o.until = s.now() + 600;
        mine(p, ArmPose.DUP_SEND, 12);
        say(p, "duplication.heroesevolved.errand");
        return true;
    }
    /** It is there: the chest opens in front of them, wherever they are, for as long as it stands by it. */
    static void arrived(ServerPlayer p, One o) {
        BlockPos pos = o.block;
        ServerLevel level = o.level();
        BlockState state = level.getBlockState(pos);
        o.face(Vec3.atCenterOf(pos));
        o.pose(ArmPose.DUP_KEEP, 30);
        o.told(Job.SPOT, null, o.at());
        o.until = o.now() + 600;
        Container there = state.getBlock() instanceof ChestBlock chest ? ChestBlock.getContainer(chest, state, level, pos, false) : HopperBlockEntity.getContainerAt(level, pos);
        if (there == null || there.getContainerSize() % 9 != 0 || there.getContainerSize() > 54 || !WorldMutationPolicy.mayUse(p, level, pos)
                || level.getBlockEntity(pos) instanceof BaseContainerBlockEntity box && !box.canOpen(p)) { say(p, "duplication.heroesevolved.wont_open"); o.told(Job.FOLLOW, null, null); return; }
        int rows = there.getContainerSize() / 9;
        MenuType<ChestMenu> type = List.of(MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3, MenuType.GENERIC_9x4, MenuType.GENERIC_9x5, MenuType.GENERIC_9x6).get(rows - 1);
        Component name = level.getBlockEntity(pos) instanceof BaseContainerBlockEntity box ? box.getDisplayName() : state.getBlock().getName();
        p.openMenu(new SimpleMenuProvider((id, inventory, who) -> new ChestMenu(type, id, inventory, new Reached(there, o, pos), rows), name));
        sound(p, Vec3.atCenterOf(pos), SoundEvents.CHEST_OPEN, .6F, 1);
    }
    /** A chest at the end of somebody else's arm: the same chest, for as long as one of them has a hand on it. */
    private record Reached(Container there, One o, BlockPos pos) implements Container {
        @Override public int getContainerSize() { return there.getContainerSize(); }
        @Override public boolean isEmpty() { return there.isEmpty(); }
        @Override public ItemStack getItem(int slot) { return there.getItem(slot); }
        @Override public ItemStack removeItem(int slot, int amount) { return there.removeItem(slot, amount); }
        @Override public ItemStack removeItemNoUpdate(int slot) { return there.removeItemNoUpdate(slot); }
        @Override public void setItem(int slot, ItemStack stack) { there.setItem(slot, stack); }
        @Override public void setChanged() { there.setChanged(); }
        @Override public int getMaxStackSize() { return there.getMaxStackSize(); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return there.canPlaceItem(slot, stack); }
        @Override public void clearContent() { there.clearContent(); }
        @Override public boolean stillValid(Player player) {
            return player == o.p && player.isAlive() && o.here() && o.level().hasChunkAt(pos) && o.level().getBlockEntity(pos) instanceof BaseContainerBlockEntity box && !box.isRemoved()
                    && pos.distToCenterSqr(o.at()) < 16 && o.at().distanceToSqr(player.position()) < (LEASH + 8) * (LEASH + 8);
        }
        @Override public void stopOpen(Player player) { if (o.here()) { o.told(Job.FOLLOW, null, null); sound(o.p, Vec3.atCenterOf(pos), SoundEvents.CHEST_CLOSE, .6F, 1); } }
    }

    // ---- Even Shares, Take It for You, Everybody Now

    private static boolean even(ServerPlayer p) {
        Selves s = Selves.of(p);
        if (!s.even()) return false;
        pose(p, ArmPose.DUP_SHARES, 16);
        for (One o : s.ones()) { o.pose(ArmPose.DUP_SHARES, 16); show(p, Piece.DUP_SHARE, Casts.centre(p), o.centre(), 1, o.body, 1); }
        sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 1.2F, 1.3F);
        return true;
    }

    private static LivingEntity friend(ServerPlayer p) {
        LivingEntity seen = Targeting.livingEntityInSight(p, FRIEND, t -> t != p && Selves.whose(t) == null && Allies.allied(p, t));
        if (seen != null) return seen;
        LivingEntity best = null;
        double least = 9;
        for (LivingEntity f : Casts.friends(p, p.position(), FRIEND, false)) if (Selves.whose(f) == null && f instanceof Player) { double share = f.getHealth() / f.getMaxHealth(); if (share < least) { least = share; best = f; } }
        return best;
    }
    private static boolean takes(ServerPlayer p) {
        Selves s = Selves.of(p);
        LivingEntity f = friend(p);
        if (f == null) return false;
        One o = s.nearest(f.position(), true);
        if (o == null) o = s.stepOut(p.position().add(StyleHits.level(p).scale(1.1)), Job.FRIEND, true);
        if (o == null) return false;
        o.told(Job.FRIEND, f, f.position());
        o.until = s.now() + TAKES;
        // Somewhere a long way off it is folded across to, or it would be there too late.
        if (o.at().distanceToSqr(f.position()) > 16) { Vec3 at = s.room(f.position().add(f.getLookAngle().multiply(1, 0, 1).normalize())); if (at != null) { show(p, Piece.DUP_HOME, o.at(), at, .6, p, 0); o.put(at); } }
        mine(p, ArmPose.DUP_SEND, 12);
        o.pose(ArmPose.DUP_TAKE, TAKES);
        sound(p, f.position(), SoundEvents.SHIELD_BLOCK, 1, 1.3F);
        if (f instanceof ServerPlayer friend) friend.displayClientMessage(Component.translatable("duplication.heroesevolved.takes_it", p.getDisplayName()), true);
        return true;
    }
    /** Whoever stands in front of {@code victim} to take what is meant for them. */
    static One taker(LivingEntity victim) {
        for (Selves s : Selves.everyone()) for (One o : s.ones()) if (o.job == Job.FRIEND && o.mark == victim && o.until < Long.MAX_VALUE && o.here() && o.at().distanceToSqr(victim.position()) < 25) return o;
        return null;
    }

    /** Friends near them fall into step: when they strike, so does everybody. */
    static final class Now extends Casts.Cast {
        Now(ServerPlayer p) {
            super(p, NewPowers.DUPLICATION);
            flag(p, NOW, true);
            pose(p, ArmPose.DUP_NOW, 20);
            show(p, Piece.DUP_NOW, p.position(), p.position().add(StyleHits.level(p)), STEP, p, 0);
            sound(p, p.position(), SoundEvents.BELL_BLOCK, 1, 1.4F);
            for (LivingEntity f : Casts.friends(p, p.position(), STEP, false)) if (f instanceof ServerPlayer friend) friend.displayClientMessage(Component.translatable("duplication.heroesevolved.in_step", p.getDisplayName()), true);
        }
        @Override protected boolean tick() { return age < NOW_LASTS; }
        @Override protected void end() { flag(p, NOW, false); }
    }
    /** They have struck {@code t}: every friend in step with them has, too, with whatever is in their hand, each with a share in the fan. */
    static void now(ServerPlayer p, LivingEntity t) {
        if (!flagged(p, NOW) || !t.isAlive()) return;
        long now = Reserve.now(p);
        int k = 0;
        List<ServerPlayer> with = new ArrayList<>();
        for (LivingEntity f : Casts.friends(p, p.position(), STEP, false)) if (f instanceof ServerPlayer friend && now >= IN_STEP.getOrDefault(friend.getUUID(), -1000L)) with.add(friend);
        for (ServerPlayer friend : with) {
            IN_STEP.put(friend.getUUID(), now + 9);
            int at = ++k;
            after(p, 1 + at, () -> {
                if (!t.isAlive() || !Casts.foe(friend, t)) return;
                friend.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
                Vec3 side = round(t.position(), p.position(), at, with.size() + 1, t.getBbWidth() * .5 + 1.2);
                show(friend, Piece.DUP_GUEST, side.add(side.subtract(t.position()).normalize()), side, .05, friend, guest(ArmPose.DUP_HOOK, 11));
                StyleHits.hurt(friend, t, (float) (Hands.arm(friend) * 1.2));
                Hands.fan(p, t, at + 1, with.size() + 1, 1.2, side);
            });
        }
    }

    // ---- Somebody Catch Me

    static void tick(MinecraftServer server) {
        for (Selves s : Selves.everyone()) if (s.count() > 1 && has(s.p, "catch_me")) for (LivingEntity f : Casts.friends(s.p, s.p.position(), 24, true)) if (f.fallDistance > 3.2 && f.getDeltaMovement().y < -.5 && Selves.whose(f) == null) catches(s, f);
    }
    private static void catches(Selves s, LivingEntity f) {
        Vec3 down = StepOut.ground(s.p, f.position());
        if (f.getY() - down.y > 9) return;
        for (One o : s.ones()) {
            if (!o.here() || !o.open() || o.at().subtract(down).horizontalDistance() > 7 || Math.abs(o.at().y - down.y) > 3) continue;
            if (!o.carried() && o.at().subtract(down).horizontalDistance() > .5) o.carry(down, 4, 0);
            o.pose(ArmPose.DUP_CATCH, 14);
            if (f.getY() - down.y > 3.4 + -f.getDeltaMovement().y) return;
            f.resetFallDistance();
            StyleMotion.push(f, new Vec3(f.getDeltaMovement().x * .3, -.12, f.getDeltaMovement().z * .3));
            if (f instanceof ServerPlayer friend) StyleMotion.cushion(friend, 40);
            show(s.p, Piece.DUP_FAN, down.add(0, 1.2, 0), down.add(0, 2.2, 0), .8, null, fan(1, 1, 3));
            sound(s.p, down, SoundEvents.WOOL_FALL, 1.4F, 1);
            return;
        }
    }

    static void forget(ServerPlayer p) { CHESTS.remove(p.getUUID()); IN_STEP.remove(p.getUUID()); }
    static void clear() { CHESTS.clear(); IN_STEP.clear(); }
}
