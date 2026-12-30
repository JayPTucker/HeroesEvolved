package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.network.FarHandsPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.shade.Lights;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;

/**
 * Everybody's far hands: who has a free one, what's in the others, and what becomes of it. Every move asks here, and nothing else in the
 * mod ever holds anything by Telekinesis. A big thing is one hold with both hands on it ({@link FarHand#with}).
 *
 * <p>What a hand holds never leaves the world by accident: a body is let down, and an item goes back in its owner's pockets if they log
 * out, lose the power, or go somewhere else. While it's out it's written on its owner too ({@link #KEPT}), so a crash can't have it.</p>
 */
public final class FarHands {
    private static final String KEPT = "heroesevolved_far_hands";
    /** How often everybody's told again, and how far off anybody can see them. */
    private static final int AGAIN = 40;
    private static final double SEEN = 128;

    static final class Pair {
        final ServerPlayer p; final ServerLevel level; final List<FarHand> hands = new ArrayList<>();
        /** Who got out of it, and when they can be had again. */
        final Map<UUID, Long> wriggled = new HashMap<>();
        int order; boolean tell = true; long told;
        Pair(ServerPlayer p) { this.p = p; level = p.serverLevel(); for (int i = 0; i < HANDS; i++) hands.add(new FarHand(p, i)); }
    }
    private static final Map<UUID, Pair> ALL = new HashMap<>();
    private FarHands() {}

    // ---- Which of them
    static Pair pair(ServerPlayer p) {
        Pair pair = ALL.get(p.getUUID());
        if (pair != null && (pair.p != p || pair.level != p.serverLevel())) { ALL.remove(p.getUUID()); empty(pair); pair = null; }
        if (pair == null) ALL.put(p.getUUID(), pair = new Pair(p));
        return pair;
    }
    public static List<FarHand> of(ServerPlayer p) { Pair pair = ALL.get(p.getUUID()); return pair == null || pair.p != p ? List.of() : List.copyOf(pair.hands); }
    public static int room(ServerPlayer p) { Pair pair = ALL.get(p.getUUID()); return pair == null || pair.p != p ? HANDS : pair.hands.size(); }
    public static int freeHands(ServerPlayer p) { return Fingers.FINGERS.spent(p) ? 0 : (int) pair(p).hands.stream().filter(FarHand::free).count(); }
    static FarHand free(ServerPlayer p) { return Fingers.FINGERS.spent(p) ? null : pair(p).hands.stream().filter(FarHand::free).findFirst().orElse(null); }
    static List<FarHand> free(ServerPlayer p, int n) {
        List<FarHand> out = Fingers.FINGERS.spent(p) ? List.of() : pair(p).hands.stream().filter(FarHand::free).limit(n).toList();
        return out.size() < n ? List.of() : out;
    }
    /** Everything they've got hold of, the last of it first. What they've left somewhere, or lent, isn't. */
    public static List<FarHand> holding(ServerPlayer p) {
        return of(p).stream().filter(h -> !h.empty() && !h.away()).sorted(Comparator.comparingInt((FarHand h) -> -h.order)).toList();
    }
    static FarHand last(ServerPlayer p) { List<FarHand> all = holding(p); return all.isEmpty() ? null : all.getFirst(); }
    /** Which hand has this, whoever's it is. */
    public static FarHand on(Entity e) {
        if (e != null) for (Pair pair : ALL.values()) for (FarHand h : pair.hands) if (h.body == e) return h;
        return null;
    }
    /** A hand for a moment, for something that's drawn by itself; null, and they're told, if there isn't one. */
    static FarHand borrow(ServerPlayer p, int ticks) {
        FarHand h = free(p);
        if (h == null) { KineticMoves.refuse(p, "telekinesis.heroesevolved.full"); return null; }
        h.busy(FarHand.Doing.AWAY, null, null, ticks);
        return h;
    }
    static boolean borrow(ServerPlayer p, int n, int ticks) {
        List<FarHand> all = free(p, n);
        if (all.isEmpty()) return KineticMoves.refuse(p, "telekinesis.heroesevolved.full");
        for (FarHand h : all) h.busy(FarHand.Doing.AWAY, null, null, ticks);
        return true;
    }

    /** Still doing something by itself, for as long as somebody says so every tick. */
    static void keeps(FarHand h) {
        h.freeAt = h.now() + 2;
        if (h.doing != FarHand.Doing.AWAY || h.now() - h.doingAt > h.doingFor - 4) h.does(FarHand.Doing.AWAY, null, null, 40);
    }
    static List<ServerPlayer> owners() { return ALL.values().stream().map(pair -> pair.p).toList(); }

    // ---- What they can have
    /** What a far hand could close on at all: not its owner, their mount, somebody in somebody's arms, or a boss. */
    static boolean takeable(ServerPlayer p, Entity e) {
        if (e == null || e == p || !e.isAlive() || e.isRemoved() || e.level() != p.level() || e.noPhysics || e.hasIndirectPassenger(p) || p.hasIndirectPassenger(e)) return false;
        if (KineticSkills.holds(e) || Juggling.has(e)) return false;
        if (e instanceof LivingEntity t) return !t.isSpectator() && !EntityCarryService.isBeingCarried(t) && !Casts.boss(t) && !(t instanceof net.minecraft.world.entity.decoration.ArmorStand)
                && (Allies.allied(p, t) || Allies.foe(p, t) || t instanceof net.minecraft.world.entity.npc.AbstractVillager);
        return TelekinesisService.loose(e);
    }
    static boolean wriggled(ServerPlayer p, Entity e) { return pair(p).wriggled.getOrDefault(e.getUUID(), -1000L) > p.serverLevel().getGameTime(); }
    /** It wants both of them. */
    static boolean big(Entity e) { return bulk(e) > ONE_HAND || e instanceof net.minecraft.world.entity.vehicle.VehicleEntity && !e.getPassengers().isEmpty(); }

    /** A free hand goes out to it and shuts. Something big wants both. Null, and they're told why, if it won't. */
    static FarHand take(ServerPlayer p, Entity e, boolean both) {
        FarHand held = on(e);
        if (held != null) return null;
        if (e instanceof ItemEntity item) {
            FarHand h = free(p);
            if (h == null) { KineticMoves.refuse(p, "telekinesis.heroesevolved.full"); return null; }
            ItemStack stack = item.getItem().copy();
            item.discard();
            return give(p, h, stack, item.position().add(0, .15, 0));
        }
        if (wriggled(p, e)) { KineticMoves.refuse(p, "telekinesis.heroesevolved.slippery", e.getDisplayName()); return null; }
        if (bulk(e) > (both ? BOTH : TWO_HANDS)) { KineticMoves.refuse(p, both ? "telekinesis.heroesevolved.too_heavy" : "telekinesis.heroesevolved.try_both", e.getDisplayName()); return null; }
        boolean two = both || big(e);
        List<FarHand> hands = free(p, two ? 2 : 1);
        if (hands.isEmpty()) { KineticMoves.refuse(p, two ? "telekinesis.heroesevolved.wants_both" : "telekinesis.heroesevolved.full", e.getDisplayName()); return null; }
        FarHand h = hands.getFirst();
        Pair pair = pair(p);
        h.body = e; h.stack = ItemStack.EMPTY; h.order = ++pair.order; h.since = h.now(); h.age = 0; h.batted.clear();
        h.until = h.now() + (e instanceof ServerPlayer other && !Allies.allied(p, other) ? HOLDS_PLAYER : e instanceof LivingEntity t && !Allies.allied(p, t) ? both ? HOLDS_BOTH : HOLDS : HOLDS_THING);
        h.at = e.getBoundingBox().getCenter();
        h.does(FarHand.Doing.TAKES, h.at, null, 8);
        if (two) pairUp(h, hands.get(1));
        KineticMoves.show(p, Piece.KINETIC_SEND, KineticMoves.hand(p), h.at, 1, p);
        KineticMoves.sound(p, h.at, SoundEvents.BREEZE_CHARGE, .7F, two ? .6F : .85F);
        KineticMoves.sound(p, p.position(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, .35F, 1.4F);
        if (e instanceof ServerPlayer other) KineticMoves.say(other, "telekinesis.heroesevolved.held_you");
        Fingers.did(p, .05);
        return h;
    }
    /** The other hand goes on it too. */
    static void pairUp(FarHand h, FarHand other) {
        h.with = other; other.second = true; other.with = h;
        other.does(FarHand.Doing.TAKES, h.at, null, 8);
        h.until = Math.max(h.until, h.now() + (h.body instanceof ServerPlayer ? HOLDS_PLAYER : HOLDS_BOTH));
    }
    /** Something small, from there to a hand. */
    static FarHand give(ServerPlayer p, FarHand h, ItemStack stack, Vec3 from) {
        Pair pair = pair(p);
        h.body = null; h.stack = stack; h.order = ++pair.order; h.since = h.now(); h.until = Long.MAX_VALUE; h.age = 0; h.batted.clear();
        h.at = from;
        h.does(FarHand.Doing.TAKES, from, null, 10);
        keep(p);
        KineticMoves.show(p, Piece.KINETIC_SEND, KineticMoves.hand(p), from, 1, p);
        KineticMoves.sound(p, from, SoundEvents.ITEM_PICKUP, .5F, .8F);
        KineticMoves.sound(p, from, SoundEvents.ILLUSIONER_PREPARE_MIRROR, .3F, 1.6F);
        Fingers.did(p, .04);
        return h;
    }

    // ---- Letting go
    /** The hand's empty, and whatever was in it is nobody's: it's the caller's to do something with. */
    static void open(FarHand h) {
        if (h.with != null) { h.with.second = false; h.with.with = null; h.with.does(FarHand.Doing.LETS_GO, h.at, null, 6); h.with = null; }
        h.body = null; h.stack = ItemStack.EMPTY; h.until = Long.MAX_VALUE;
        unlit(h);
        h.does(FarHand.Doing.LETS_GO, h.at, null, 6);
        keep(h.owner);
    }
    /** What was in it is in the world, where the hand is, moving like that. Null if there was nothing. */
    static Entity drop(FarHand h, Vec3 velocity, int before) {
        Entity e = h.body;
        if (e == null) {
            if (h.stack.isEmpty()) return null;
            ItemEntity item = new ItemEntity(h.owner.serverLevel(), h.at.x, h.at.y - .12, h.at.z, h.stack);
            item.setPickUpDelay(before);
            item.setThrower(h.owner);
            h.owner.serverLevel().addFreshEntity(item);
            e = item;
        }
        open(h);
        TelekinesisService.setVelocity(e, velocity);
        if (e instanceof LivingEntity t) t.resetFallDistance();
        return e;
    }
    /** Let down gently, or back in their pockets: nobody asked for this to be thrown. */
    static void home(FarHand h) {
        if (h.body != null) {
            Entity e = h.body;
            open(h);
            if (e.isAlive() && e.level() == h.owner.level()) TelekinesisService.gently(h.owner, e);
        } else if (!h.stack.isEmpty()) {
            ItemStack stack = h.stack;
            Vec3 at = h.at;
            open(h);
            boolean gone = h.owner.isDeadOrDying() && !h.owner.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
            if (gone || !h.owner.getInventory().add(stack)) {
                if (!stack.isEmpty()) h.owner.serverLevel().addFreshEntity(new ItemEntity(h.owner.serverLevel(), gone ? h.owner.getX() : at.x, gone ? h.owner.getY() + .5 : at.y, gone ? h.owner.getZ() : at.z, stack));
            }
        } else if (h.second && h.with != null) return;
        h.left = null; h.lent = null;
    }
    /** It got out of it. It can't be had again for a bit, or being held would be all that ever happened to it. */
    private static void wriggles(FarHand h) {
        Entity e = h.body;
        pair(h.owner).wriggled.put(e.getUUID(), h.now() + WRIGGLED);
        KineticMoves.sound(h.owner, h.at, SoundEvents.BREEZE_LAND, .8F, 1.3F);
        home(h);
    }
    /** Whoever's holding this lets go of it: it has torn itself loose. */
    static boolean slip(Entity e) { FarHand h = on(e); if (h == null) return false; wriggles(h); return true; }
    /** A big blow, and one hand lets go. It's always the one that's got what they wanted. */
    static void struck(ServerPlayer p, float damage) {
        if (damage < LETS_GO || KineticSkills.has(p, KineticSkills.WHITE_KNUCKLES)) return;
        FarHand h = last(p);
        if (h == null) return;
        KineticMoves.say(p, "telekinesis.heroesevolved.dropped", name(h));
        KineticMoves.sound(p, h.at, SoundEvents.ITEM_FRAME_REMOVE_ITEM, 1, .7F);
        if (h.body != null) wriggles(h); else drop(h, new Vec3(0, .1, 0), 10);
    }
    static net.minecraft.network.chat.Component name(FarHand h) { return h.body != null ? h.body.getDisplayName() : h.stack.getHoverName(); }
    static void dropAll(ServerPlayer p) { for (FarHand h : holding(p)) if (h.body != null) home(h); else drop(h, new Vec3(0, .05, 0), 10); }

    /** Eight of them, or two again. What the others were holding falls. */
    static void grow(ServerPlayer p, int n) {
        Pair pair = pair(p);
        while (pair.hands.size() < n) pair.hands.add(new FarHand(p, pair.hands.size()));
        for (FarHand h : List.copyOf(pair.hands)) if (h.slot >= n) {
            FarHand first = h.second ? h.with : h;
            if (!first.empty()) { if (first.body != null) home(first); else drop(first, new Vec3(0, .05, 0), 10); }
            unlit(h);
            pair.hands.remove(h);
        }
        pair.tell = true;
    }

    // ---- Every tick
    static void tick() {
        for (Pair pair : List.copyOf(ALL.values())) {
            ServerPlayer p = pair.p;
            if (ALL.get(p.getUUID()) != pair) continue;
            if (p.isRemoved() || p.serverLevel() != pair.level || !TelekinesisService.authorized(p)) { forget(p); continue; }
            long now = pair.level.getGameTime();
            // Stopped, blinded or asleep, and they've dropped the lot.
            if (!KineticMoves.mine(p)) for (FarHand h : pair.hands) if (!h.empty() && !h.away()) { if (h.body != null) home(h); else if (now % 20 == 0) home(h); }
            for (FarHand h : List.copyOf(pair.hands)) if (pair.hands.contains(h)) tick(pair, h, now);
            if (now % 40 == 0) pair.wriggled.values().removeIf(until -> until < now);
            boolean busy = pair.hands.stream().anyMatch(h -> !h.empty() || h.away() || h.doing != FarHand.Doing.WAITS);
            if (pair.tell || now - pair.told >= (busy ? AGAIN / 2 : AGAIN)) send(pair, now);
        }
    }
    private static void tick(Pair pair, FarHand h, long now) {
        ServerPlayer p = pair.p;
        if (h.doing != FarHand.Doing.WAITS && now - h.doingAt >= h.doingFor) { h.doing = FarHand.Doing.WAITS; h.on = null; pair.tell = true; }
        if (h.away() && (now >= h.backAt || h.lent != null && (!h.lent.isAlive() || h.lent.level() != p.level()))) {
            if (h.lent instanceof ServerPlayer friend) KineticMoves.say(friend, "telekinesis.heroesevolved.lent_back", p.getDisplayName());
            h.left = null; h.lent = null; pair.tell = true;
        }
        if (h.doing == FarHand.Doing.AWAY && now >= h.freeAt && h.empty() && !h.second) { h.doing = FarHand.Doing.WAITS; pair.tell = true; }
        if (h.second) { h.at = h.with.at; return; }
        if (h.body != null) { holds(pair, h, now); return; }
        h.was = h.at;
        h.at = h.at.lerp(wants(h), h.doing == FarHand.Doing.SWINGS ? .5 : .35);
        Wields.tick(h, now);
    }
    /** Where a hand with something small in it, or nothing, would like to be. */
    static Vec3 wants(FarHand h) {
        LivingEntity at = h.lent != null ? h.lent : h.owner;
        Vec3 home = h.left != null ? h.left : h.lent != null ? h.lent.position().add(across(ahead(h.lent.getYRot())).scale(.9)).add(0, h.lent.getBbHeight() * .8, 0)
                : h.stack.isEmpty() ? rest(h.owner, h.owner.position(), h.owner.getYRot(), h.slot) : carry(h.owner, h.owner.position(), h.owner.getYRot(), h.owner.getXRot(), h.slot);
        return switch (h.doing) {
            case SWINGS -> h.on != null ? home.lerp(Casts.centre((LivingEntity) h.on), swingOut(h.now() - h.doingAt)) : home;
            case GOES, POURS, CATCHES -> h.to;
            case GUARDS -> guard(at.getBoundingBox().getCenter(), h.to, h.slot);
            default -> home;
        };
    }
    /** It has somebody, or a boat. It never picks them up by flags of theirs: it moves them, and gravity's made up for in the moving. */
    private static void holds(Pair pair, FarHand h, long now) {
        ServerPlayer p = pair.p;
        Entity e = h.body;
        LivingEntity living = e instanceof LivingEntity t ? t : null;
        if (!e.isAlive() || e.isRemoved() || e.level() != p.level() || e.isPassenger() && living == null || EntityCarryService.isBeingCarried(e)) { open(h); return; }
        if (now >= h.until) { wriggles(h); return; }
        if (e.distanceToSqr(p) > (LONG_RANGE + 6) * (LONG_RANGE + 6)) { home(h); return; }
        // A friend who's crouching has had enough.
        if (e instanceof ServerPlayer friend && Allies.allied(p, friend) && friend.isShiftKeyDown() && h.age > 10) { home(h); return; }
        h.age++;
        Vec3 want = h.left != null ? h.left.subtract(0, e.getBbHeight() * .5, 0) : KineticHidden.over(p, h);
        if (want == null) want = switch (h.doing) {
            case SWINGS -> Wields.club(h, now - h.doingAt);
            case GOES -> h.to.subtract(0, e.getBbHeight() * .5, 0);
            default -> hold(p, e, h.slot, h.with != null);
        };
        Vec3 velocity = want.subtract(e.position()).scale(.45);
        double most = h.with != null ? GRIP_MAX_SPEED * .7 : GRIP_MAX_SPEED;
        if (velocity.lengthSqr() > most * most) velocity = velocity.normalize().scale(most);
        Vec3 moved = TelekinesisService.safeVelocity(e, velocity.add(0, .08, 0));
        TelekinesisService.setVelocity(e, moved);
        e.resetFallDistance();
        for (Entity rider : e.getIndirectPassengers()) rider.resetFallDistance();
        h.at = e.getBoundingBox().getCenter();
        double speed = moved.length();
        h.speeds[h.age % h.speeds.length] = speed;
        if (speed >= SWING_HIT_SPEED && h.age > 6) Wields.bats(h, moved, now);
        if (living == null || Allies.allied(p, living)) return;
        if (now % 10 == 0) {
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 4, false, false), p);
            living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 15, 1, false, false), p);
        }
        if (h.age % 20 == 0 && KineticSkills.has(p, KineticSkills.WHITE_KNUCKLES) && Casts.foe(p, living)) {
            StyleHits.hurt(p, living, SQUEEZE);
            KineticMoves.sound(p, h.at, SoundEvents.TURTLE_EGG_CRACK, .7F, .6F);
        }
    }

    // ---- A light in one
    /** The light engine's told there's a light there; no block's ever put down ({@link Lights}). It's moved only once it's gone some way. */
    static void lights(FarHand h) {
        ServerPlayer p = h.owner;
        BlockPos want = BlockPos.containing(h.at);
        if (h.lit != null && h.lit.distSqr(want) < 4 && h.age % 60 != 0) return;
        for (BlockPos pos : BlockPos.betweenClosed(want.offset(0, -1, 0), want.offset(0, 1, 0))) {
            BlockPos at = pos.immutable();
            Lights.Held there = Lights.at(p.level(), at);
            if (there != null && !at.equals(h.lit) || !Lights.carry(p, at, Uses.lamp(h.stack), 80)) continue;
            if (h.lit != null && !h.lit.equals(at)) Lights.open(p.serverLevel(), h.lit);
            h.lit = at;
            return;
        }
    }
    static void unlit(FarHand h) { if (h.lit != null) { Lights.open(h.owner.serverLevel(), h.lit); h.lit = null; } }

    // ---- Telling everybody
    static void tell(ServerPlayer p) { Pair pair = ALL.get(p.getUUID()); if (pair != null) pair.tell = true; }
    private static void send(Pair pair, long now) {
        pair.tell = false; pair.told = now;
        List<FarHandsPayload.Hand> hands = new ArrayList<>();
        for (FarHand h : pair.hands) {
            int flags = (h.second ? FarHandsPayload.SECOND : 0) | (h.with != null ? FarHandsPayload.BOTH : 0) | (h.left != null ? FarHandsPayload.LEFT : 0);
            hands.add(new FarHandsPayload.Hand(h.slot, h.doing.ordinal(), (int) Math.min(30000, now - h.doingAt), flags, h.left != null ? h.left : h.to, h.on == null ? -1 : h.on.getId(),
                    h.body == null ? -1 : h.body.getId(), h.lent == null ? -1 : h.lent.getId(), h.stack.copy()));
        }
        sendAll(pair, new FarHandsPayload(pair.p.getId(), NewPowers.level(pair.p, ModAbilities.TELEKINESIS_ID), Fingers.FINGERS.spent(pair.p), hands));
    }
    private static void sendAll(Pair pair, FarHandsPayload what) {
        for (ServerPlayer v : pair.level.players()) if (v.distanceToSqr(pair.p) < SEEN * SEEN) try { PacketDistributor.sendToPlayer(v, what); } catch (RuntimeException ignored) { /* a player nobody's listening for */ }
    }

    // ---- If anything goes wrong
    private static void keep(ServerPlayer p) {
        ListTag kept = new ListTag();
        for (FarHand h : of(p)) if (!h.stack.isEmpty()) kept.add(h.stack.save(p.registryAccess()));
        if (kept.isEmpty()) p.getPersistentData().remove(KEPT); else p.getPersistentData().put(KEPT, kept);
    }
    /** They were holding something when the world stopped. */
    static void giveBack(ServerPlayer p) {
        CompoundTag data = p.getPersistentData();
        if (!data.contains(KEPT, Tag.TAG_LIST)) return;
        ListTag kept = data.getList(KEPT, Tag.TAG_COMPOUND);
        data.remove(KEPT);
        for (int i = 0; i < kept.size(); i++) ItemStack.parse(p.registryAccess(), kept.getCompound(i)).ifPresent(s -> { if (!p.getInventory().add(s)) p.drop(s, false); });
    }
    private static void empty(Pair pair) {
        for (FarHand h : pair.hands) {
            if (h.second) continue;
            // In the world they've left, a body's just let go of; what was in their hands goes with them.
            if (h.body != null) { Entity e = h.body; h.body = null; if (e.isAlive() && e.level() == pair.level) TelekinesisService.setVelocity(e, Vec3.ZERO); }
            else if (!h.stack.isEmpty()) home(h);
            if (h.lit != null) { Lights.open(pair.level, h.lit); h.lit = null; }
        }
        pair.p.getPersistentData().remove(KEPT);
        sendAll(pair, new FarHandsPayload(pair.p.getId(), 0, false, List.of()));
    }
    static void forget(ServerPlayer p) {
        Pair pair = ALL.remove(p.getUUID());
        if (pair != null) empty(pair);
    }
    static void clear() { for (Pair pair : List.copyOf(ALL.values())) forget(pair.p); ALL.clear(); }

    // ---- Who's near
    static AABB round(Vec3 at, double r) { return new AABB(at, at).inflate(r); }
    /** The first thing solid between two places is past the second of them. */
    static boolean clear(ServerPlayer p, Vec3 from, Vec3 to) { return StyleHits.exposed(p, from, to); }
    static Vec3 swept(Entity e, Vec3 by) { return SpeedService.swept(e, by); }
    static boolean pays(ServerPlayer p, double amount) { return OverexertionService.drain(p, amount); }
    static float share(float t, float of) { return Mth.clamp(t / of, 0, 1); }
}
