package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything they've got out comes to them, and builds itself round them. It has legs, and they walk it: Plate and Blade are its two
 * fists, Spring's a jump that comes down hard, Wheel's a charge, and Eye has the lot of its blades off at once. It hits as hard as it
 * has pieces in it. Then it falls to bits, and they've to walk about and pick them up.
 */
public final class BigMachine {
    /** How long it's good for, how long it takes before anything comes back once it's down, and the longest it can be stayed in. */
    static final int LASTS = 160, EMPTY = 40, MOST = 400;
    /** It's never less than this many pieces, however little was out. */
    static final int LEAST = 3;
    static final int BUILDS = 16, SWINGS = 9, SWING_LANDS = 4, LEAP_AGAIN = 30, CHARGE = 14;
    /** How far a fist gets, and what it's worth with nothing in it and for each piece. */
    static final double REACHES = 4.6;
    static float fist(int pieces, int tier) { return 4 + tier + pieces * 1.1F; }
    /** It takes this much of every blow for them. */
    static final float SHELL = .45F;
    /** What's left lies about for a minute. */
    static final int LIES = 1200, HEAPS = 10;

    /** The suit. */
    public static final class Suit {
        final ServerPlayer p; public final int pieces; final long since; long swungAt = -1000; boolean right; int busy;
        Suit(ServerPlayer p, int pieces) { this.p = p; this.pieces = pieces; since = p.serverLevel().getGameTime(); }
        boolean up() { return p.serverLevel().getGameTime() - since >= BUILDS; }
    }
    private static final Map<UUID, Suit> SUITS = new HashMap<>();
    private static final ResourceLocation STEP = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "assembly_big"), FIRM = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "assembly_big_firm");
    private BigMachine() {}

    public static Suit of(ServerPlayer p) { Suit s = SUITS.get(p.getUUID()); return s != null && s.p == p ? s : null; }

    static void build(ServerPlayer p) {
        int n = 0;
        for (Work w : Works.of(p)) {
            if (w.level != p.level() || w.folded) continue;
            n += w.bits.size();
            // It isn't taken apart: it flies to them, and it's part of this.
            AssemblyMoves.show(p, Piece.MATTER_GATHERS, w.middle(), p.position().add(0, 1.4, 0), w.bits.size(), p);
            w.paid = 0; if (!w.cells.isEmpty()) w.cells = clear(w);
            Works.apart(w, false, false);
        }
        n += Matter.of(p) / Matter.PIECE / 2;
        SUITS.put(p.getUUID(), new Suit(p, Math.max(LEAST, Math.min(14, n))));
        Casts.stop(p, AssemblyMoves.Hands.class); Casts.stop(p, Wheels.Ride.class);
        legs(p, true);
        AssemblyMoves.pose(p, ArmPose.MATTER_GATHERS, BUILDS + 8);
        AssemblyMoves.show(p, Piece.MATTER_SUIT_UP, p.position(), p.position().add(AssemblyMoves.forward(p)), Math.max(LEAST, n), p);
        AssemblyMoves.sound(p, p.position(), SoundEvents.PISTON_EXTEND, 1.4F, .6F);
        AssemblyMoves.sound(p, p.position(), SoundEvents.SMITHING_TABLE_USE, 1.4F, .7F);
        for (LivingEntity t : StyleHits.foes(p, p.position(), 4)) StyleHits.away(t, p.position(), AssemblyMoves.forward(p), .9, .3);
    }
    private static List<BlockPos> clear(Work w) {
        Builds.cancel(w);
        AssemblyTerrain terrain = AssemblyTerrain.get(w.level);
        for (BlockPos c : w.cells) terrain.remove(w.level, c, w.owner.getUUID());
        return List.of();
    }
    private static void legs(ServerPlayer p, boolean on) {
        var step = p.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) { step.removeModifier(STEP); if (on) step.addTransientModifier(new AttributeModifier(STEP, 1, AttributeModifier.Operation.ADD_VALUE)); }
        var firm = p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (firm != null) { firm.removeModifier(FIRM); if (on) firm.addTransientModifier(new AttributeModifier(FIRM, .8, AttributeModifier.Operation.ADD_VALUE)); }
    }

    // ---- Walking about in it
    static boolean can(ServerPlayer p, AssemblyMoves.Move move) {
        Suit s = of(p);
        return s != null && s.up() && s.busy <= 0;
    }
    static boolean press(ServerPlayer p, AssemblyMoves.Move move) {
        Suit s = of(p);
        if (s == null) return false;
        float fist = fist(s.pieces, AssemblyMoves.tier(p));
        switch (move) {
            case PLATE, BLADE -> {
                boolean right = move == AssemblyMoves.Move.BLADE;
                s.busy = SWINGS;
                AssemblyMoves.pose(p, right ? ArmPose.MATTER_FIST_RIGHT : ArmPose.MATTER_FIST_LEFT, 14);
                AssemblyMoves.show(p, Piece.MATTER_FIST, p.position(), p.position().add(p.getLookAngle()), right ? s.pieces : -s.pieces, p);
                AssemblyMoves.sound(p, p.position(), SoundEvents.PISTON_CONTRACT, 1, .7F);
                AssemblyMoves.after(p, SWING_LANDS, () -> strike(p, p.getEyePosition().add(p.getLookAngle().scale(2.4)), 2.5, fist, AssemblyMoves.forward(p), 1.2));
            }
            case SPRING -> {
                s.busy = LEAP_AGAIN;
                AssemblyMoves.pose(p, ArmPose.MATTER_BIG_LEAP, 26);
                StyleMotion.dash(p, AssemblyMoves.forward(p).scale(.7), .85, 6, 14, true, false);
                StyleMotion.cushion(p, 80); Throws.cushion(p, 80);
                AssemblyMoves.sound(p, p.position(), SoundEvents.PISTON_EXTEND, 1.2F, .6F);
                AssemblyMoves.go(new Down(p, fist * 1.35F));
            }
            case WHEEL -> {
                s.busy = CHARGE + 6;
                AssemblyMoves.pose(p, ArmPose.MATTER_BIG_CHARGE, CHARGE + 6);
                StyleMotion.dash(p, AssemblyMoves.forward(p).scale(1.1), 0, CHARGE, CHARGE + 4, false, false);
                AssemblyMoves.sound(p, p.position(), SoundEvents.COPPER_STEP, 1.4F, .6F);
                AssemblyMoves.go(new Through(p, fist * .8F));
            }
            case EYE -> {
                s.busy = 24;
                AssemblyMoves.pose(p, ArmPose.MATTER_BIG_VOLLEY, 26);
                List<LivingEntity> at = StyleHits.foes(p, p.position(), 24);
                for (int i = 0; i < Math.min(10, s.pieces); i++) {
                    int n = i;
                    AssemblyMoves.after(p, 3 + i * 2, () -> {
                        LivingEntity t = at.isEmpty() ? null : at.get(n % at.size());
                        Vec3 from = p.position().add(0, 2.6, 0).add(AssemblyMoves.forward(p).yRot((n % 2 == 0 ? 1 : -1) * 1.2F).scale(.9));
                        Vec3 way = t != null && t.isAlive() ? Casts.centre(t).subtract(from).normalize() : p.getLookAngle();
                        Shards.throwOne(p, from, way, 4 + AssemblyMoves.tier(p));
                        AssemblyMoves.sound(p, from, SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, 1.4F);
                    });
                }
            }
        }
        return true;
    }
    static void strike(ServerPlayer p, Vec3 at, double wide, float damage, Vec3 way, double shove) {
        boolean any = false;
        for (LivingEntity t : StyleHits.foes(p, at, wide)) { any = true; StyleHits.hurt(p, t, damage); Casts.hurl(p, t, way.scale(shove).add(0, .35, 0), 4); }
        AssemblyMoves.sound(p, at, any ? SoundEvents.ANVIL_LAND : SoundEvents.PLAYER_ATTACK_SWEEP, any ? .7F : 1, .7F);
    }
    private static final class Down extends AssemblyMoves.Out {
        final float damage;
        Down(ServerPlayer p, float damage) { super(p); this.damage = damage; }
        @Override protected boolean tick() {
            if (of(p) == null) return false;
            p.resetFallDistance();
            if (age < 6 || !p.onGround() && age < 60) return true;
            for (LivingEntity t : StyleHits.foes(p, p.position(), 5)) { StyleHits.hurt(p, t, damage * (t.distanceTo(p) < 2.5 ? 1 : .6F)); StyleHits.away(t, p.position(), AssemblyMoves.forward(p), .8, .55); }
            AssemblyMoves.show(p, Piece.MATTER_STAMP, p.position(), p.position().add(AssemblyMoves.forward(p)), 5, p);
            AssemblyMoves.sound(p, p.position(), SoundEvents.ANVIL_LAND, 1, .5F);
            AssemblyMoves.sound(p, p.position(), SoundEvents.GENERIC_EXPLODE.value(), .5F, 1.3F);
            return false;
        }
    }
    private static final class Through extends AssemblyMoves.Out {
        final float damage; final java.util.Set<UUID> hit = new java.util.HashSet<>();
        Through(ServerPlayer p, float damage) { super(p); this.damage = damage; }
        @Override protected boolean tick() {
            if (of(p) == null) return false;
            Vec3 way = AssemblyMoves.forward(p);
            for (LivingEntity t : StyleHits.foes(p, p.position().add(way).add(0, 1, 0), 2.1)) if (hit.add(t.getUUID())) { StyleHits.hurt(p, t, damage); Casts.hurl(p, t, way.scale(1.3).add(0, .4, 0), 4); AssemblyMoves.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .7F); }
            return age < CHARGE;
        }
    }

    static void tick() {
        for (Suit s : List.copyOf(SUITS.values())) {
            if (s.busy > 0) s.busy--;
            long age = s.p.serverLevel().getGameTime() - s.since;
            if (age % 8 == 0 && s.up() && s.busy <= 0) AssemblyMoves.pose(s.p, ArmPose.MATTER_BIG_WALK, 16);
            s.p.resetFallDistance();
            if (age % 10 == 0 && s.up()) Chips.CHIPS.sync(s.p, true);
        }
    }

    // ---- And then it falls to bits
    static void falls(ServerPlayer p, int held) {
        Suit s = SUITS.remove(p.getUUID());
        legs(p, false);
        if (s == null) return;
        int matter = Matter.capacity(p);
        Chips.CHIPS.pool(p).amount = 0;
        AssemblyMoves.pose(p, ArmPose.MATTER_FALLS_APART, 34);
        AssemblyMoves.show(p, Piece.MATTER_SUIT_DOWN, p.position(), p.position().add(AssemblyMoves.forward(p)), s.pieces, p);
        AssemblyMoves.sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1.4F, .6F);
        AssemblyMoves.sound(p, p.position(), SoundEvents.ANVIL_BREAK, .7F, 1.2F);
        // All of it's lying about.
        int heaps = Math.min(HEAPS, matter / Matter.PIECE);
        for (int i = 0; i < heaps; i++) {
            double round = i * 2.39996 + p.getRandom().nextDouble() * .6, far = 1.6 + 2.6 * Math.sqrt((i + .5) / heaps);
            Vec3 at = ground(p, p.position().add(Math.cos(round) * far, 0, Math.sin(round) * far));
            Work w = new Work(p, BitKind.values()[i % 5], at, p.getRandom().nextFloat() * 360, matter / heaps);
            w.folded = true; w.until = w.now() + LIES;
            Works.add(w);
        }
        Chips.CHIPS.sync(p, true);
    }
    /** On whatever there is there, a couple of blocks up or down at the most. */
    private static Vec3 ground(ServerPlayer p, Vec3 at) {
        var hit = p.serverLevel().clip(new net.minecraft.world.level.ClipContext(at.add(0, 1.6, 0), at.add(0, -4, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.isInside() ? p.position() : hit.getLocation();
    }
    static boolean scattered(ServerPlayer p) { return Works.of(p).stream().anyMatch(w -> w.folded); }
    static void forget(ServerPlayer p) { if (SUITS.remove(p.getUUID()) != null) legs(p, false); }
    static void clear() { SUITS.clear(); }
}
