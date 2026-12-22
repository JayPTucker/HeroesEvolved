package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.overgrowth.OvergrowthService.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;
import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * A burr sticks to whatever it hits and goes on growing there. It pricks, then it drags, then it is a pod about to burst.
 * On a wall or the ground, or on a friend, it sleeps until a foe comes close or strikes that friend.
 */
public final class Burr extends Plant {
    /** How near a foe wakes one that sleeps. */
    private static final double WAKES = 2.3;
    private boolean ran, jumped, struck;
    /** Left by a hand in passing (Sway). */
    boolean brushed;

    /** On a body, at {@code off} ({@link GrowthGeometry#seat}). */
    Burr(ServerPlayer p, LivingEntity on, Vec3 off) {
        super(p, Kind.BURR, on.position(), new Vec3(0, 1, 0));
        this.on = on; this.off = off;
        if (!Garden.foe(p, on)) state |= ASLEEP;
    }
    /** On a block, asleep. */
    Burr(ServerPlayer p, Vec3 at, Vec3 normal) { super(p, Kind.BURR, at, normal); state |= ASLEEP; }

    /** Somewhere on the side of them their planter sees. */
    static Vec3 somewhere(ServerPlayer p, LivingEntity t) {
        double yaw = Math.toRadians(t.yBodyRot);
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-fwd.z, 0, fwd.x), to = p.position().subtract(t.position()).multiply(1, 0, 1).normalize();
        double a = (p.getRandom().nextDouble() - .5) * 1.1, c = Math.cos(a), s = Math.sin(a);
        Vec3 way = new Vec3(to.x * c - to.z * s, 0, to.x * s + to.z * c);
        return new Vec3(way.dot(right) * 1.05, .5 + p.getRandom().nextDouble() * .34, way.dot(fwd) * 1.05);
    }
    static Burr on(ServerPlayer p, LivingEntity t) { for (Plant g : Garden.of(p)) if (g instanceof Burr b && b.on == t) return b; return null; }

    // ---- What it does

    @Override protected boolean live() {
        if (on != null) {
            if (!on.isAlive() || on.isRemoved() || on.level() != level) {
                if (!on.isAlive() && has(p, "bitter_harvest")) harvest(this, on);
                on = null; wither(0);
                return false;
            }
            root = on.position();
            if (Garden.foe(p, on)) ride();
            return true;
        }
        Finds.mistletoe(this);
        if (age % 3 == 0) for (LivingEntity t : StyleHits.foes(p, root, WAKES)) { leap(t); break; }
        return true;
    }

    /** On a foe: pricks at once, drags at them once grown, and (Barbed) hurts at every effort they make. */
    private void ride() {
        int stage = stage();
        if (age % 20 == 10) prick(p, on, damage(p, .5 + .25 * stage));
        if (stage > 0 && age % 10 == 0) on.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, stage - 1, false, false, false), p);
        if (has(p, "barbed")) {
            boolean runs = on.isSprinting() || on.getDeltaMovement().horizontalDistance() > .22, jumps = !on.onGround() && on.getDeltaMovement().y > .25, strikes = on.swinging && on.swingTime <= 1;
            if (runs && (!ran || age % 20 == 0) || jumps && !jumped || strikes && !struck) prick(p, on, damage(p, 1));
            ran = runs; jumped = jumps; struck = strikes;
        }
        if (has(p, "hitchhikers") && age % 5 == 0) for (LivingEntity t : StyleHits.foes(p, Casts.centre(on), on.getBbWidth() * .5 + .9)) {
            if (t == on || on(p, t) != null) continue;
            Burr copy = new Burr(p, t, somewhere(p, t));
            copy.counts = false;
            Garden.plant(copy);
            show(p, Piece.OG_THROWN, heart(), Casts.centre(t), 1, null, 0);
            break;
        }
    }

    /** Off the wall, or off a friend, onto whoever came too close. */
    void leap(LivingEntity t) {
        Vec3 from = heart();
        on = t; off = somewhere(p, t);
        state &= ~ASLEEP;
        speed(); tell();
        show(p, Piece.OG_THROWN, from, Casts.centre(t), pod(growth), null, stage());
        OvergrowthService.strike(p, t, damage(p, 1.5 + stage()), from, .6);
        sound(p, from, SoundEvents.SLIME_BLOCK_FALL, .8F, 1.5F);
    }

    @Override protected void aged(int stage) {
        if (on != null && Garden.foe(p, on)) sound(p, on.position(), stage == 1 ? SoundEvents.SWEET_BERRY_BUSH_PLACE : SoundEvents.PUFFER_FISH_BLOW_UP, .8F, stage == 1 ? .8F : .9F);
    }

    /** The pod bursts: whoever wears it, everyone within three blocks, and a new burr onto each of those. */
    @Override protected void strike(Aim aim, double k) {
        Vec3 at = heart();
        LivingEntity wearer = on != null && Garden.foe(p, on) ? on : null;
        double r = BURST_RADIUS * (stage() == 0 ? .6 : 1);
        show(p, Piece.OG_BURST, at, at.add(aim.from(at)), r, null, stage());
        sound(p, at, SoundEvents.SLIME_BLOCK_BREAK, 1.2F, .7F);
        sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), .35F + .25F * (float) k, 1.6F);
        if (wearer != null) { OvergrowthService.strike(p, wearer, damage(p, BURST * k), at.add(aim.from(at).scale(-1)), 1.2 * k + .3); Casts.move(wearer, wearer.position().subtract(at).multiply(1, 0, 1).normalize().scale(.25).add(0, .3 * k, 0)); }
        int left = Garden.keeps(p) - (int) Garden.of(p).stream().filter(g -> g.counts).count();
        List<LivingEntity> near = StyleHits.foes(p, at, r).stream().filter(t -> t != wearer).sorted(Comparator.comparingDouble(t -> t.distanceToSqr(at))).toList();
        for (LivingEntity t : near) {
            OvergrowthService.strike(p, t, damage(p, BURST * .6 * k), at, .8);
            Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.35).add(0, .25, 0));
            if (left-- > 0 && on(p, t) == null) Garden.plant(new Burr(p, t, somewhere(p, t)));
        }
        if (has(p, "weeds") && stage() > 0) weeds(at, near, wearer);
        if (k > .8) shake(p, at, 10, .18F, 5);
    }
    /** Weeds: three more out of every pod, onto foes further off or into the ground, for as long as there is room to keep them. */
    private void weeds(Vec3 at, List<LivingEntity> had, LivingEntity wearer) {
        List<LivingEntity> far = StyleHits.foes(p, at, 9).stream().filter(t -> t != wearer && !had.contains(t) && on(p, t) == null).sorted(Comparator.comparingDouble(t -> t.distanceToSqr(at))).limit(3).toList();
        for (int i = 0; i < 3; i++) {
            LivingEntity t = i < far.size() ? far.get(i) : null;
            double a = Math.PI * 2 * i / 3 + p.getRandom().nextDouble();
            Vec3 to = t != null ? Casts.centre(t) : ground(p, at.add(Math.cos(a) * 3.5, 1, Math.sin(a) * 3.5));
            fly(p, at, to, t, 0, false);
        }
    }

    /** Bitter Harvest: a foe that dies with a plant on it drops seed onto the three nearest. */
    static void harvest(Plant g, LivingEntity dead) {
        Vec3 at = Casts.centre(dead);
        StyleHits.foes(g.p, at, 10).stream().filter(t -> t != dead && on(g.p, t) == null).sorted(Comparator.comparingDouble(t -> t.distanceToSqr(at))).limit(3).forEach(t -> fly(g.p, at, Casts.centre(t), t, 0, false));
    }

    @Override protected List<net.minecraft.world.phys.AABB> body() { Vec3 h = heart(); return on != null ? List.of() : List.of(new net.minecraft.world.phys.AABB(h, h).inflate(pod(growth) + .15)); }

    // ---- The presses

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> { return scatter(p); }
            case SPRINT -> { pose(p, ArmPose.OG_SHAKE, 24); Casts.stop(p, Sleeves.class); Casts.start(new Sleeves(p)); }
            case SNEAK -> { return set(p); }
            case DODGE -> {
                LivingEntity foe = target(p, 5, how);
                if (foe == null) { Casts.start(new Sow(p)); return true; }
                pose(p, ArmPose.OG_SLAP, 12);
                double yaw = Math.toRadians(foe.yBodyRot);
                Burr burr = new Burr(p, foe, new Vec3((p.getRandom().nextDouble() - .5) * .5, .72, -1.05));
                burr.growth = GROWN;
                Garden.plant(burr);
                Vec3 at = seat(foe, burr.off, 1);
                OvergrowthService.strike(p, foe, damage(p, 2.5), at.add(Math.sin(yaw), 0, -Math.cos(yaw)), .7);
                sound(p, at, SoundEvents.PLAYER_ATTACK_WEAK, 1, .8F);
            }
            default -> { if (Casts.running(p, Sow.class) != null) return false; Casts.start(new Sow(p)); }
        }
        return true;
    }

    /** From the hip: a seed in the palm, fed there for as long as the key is held, and gone when it is let go. */
    static final class Sow extends Casts.Cast {
        private int rings;
        private boolean feeding;
        Sow(ServerPlayer p) { super(p, NewPowers.OVERGROWTH); pose(p, ArmPose.OG_SOW, 14); }
        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.BURR.key);
            if (!feeding && held && age >= Press.HOLD && rings == 0) {
                feeding = true;
                flag(p, FEEDING, true);
                pose(p, ArmPose.OG_FEED, 80);
            }
            // The first ring at once, the next half a second after.
            if (feeding && rings < 2 && age >= Press.HOLD + 1 + rings * 10) {
                if (!BARK.ring(p)) { if (rings == 0) say(p, "overgrowth.heroesevolved.bare"); return away(); }
                rings++;
                show(p, Piece.OG_FED, hand(p), hand(p).add(0, 1, 0), rings, p, rings);
                sound(p, p.position(), rings == 1 ? SoundEvents.AZALEA_LEAVES_PLACE : SoundEvents.SPORE_BLOSSOM_PLACE, 1, 1 + rings * .2F);
            }
            if (!held || age > 70) return away();
            return true;
        }
        private boolean away() {
            pose(p, ArmPose.OG_SOW_THROW, 12);
            // It leaves the hand when the arm is out, and not before.
            later(p, (int) OvergrowthMotion.SOWN, () -> thrown(p, rings));
            return false;
        }
        private static void thrown(ServerPlayer p, int stage) {
            if (has(p, "hard_nut")) { nut(p, stage); return; }
            var level = p.level();
            LivingEntity foe = target(p, THROW, Press.TAP);
            Vec3 from = hand(p);
            int n = OvergrowthNodes.threes(p);
            for (int i = 0; i < n; i++) {
                LivingEntity to = foe;
                if (i > 0) { LivingEntity first = foe; to = foe == null ? null : StyleHits.foes(p, foe.position(), 6).stream().filter(t -> t != first && on(p, t) == null).skip(i - 1).findFirst().orElse(foe); }
                Vec3 spread = i == 0 ? Vec3.ZERO : StyleHits.right(StyleHits.level(p)).scale(i == 1 ? 1.3 : -1.3);
                BlockHitResult hit = to != null ? null : level.clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(THROW)).add(spread.scale(3)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                Vec3 end = to != null ? Casts.centre(to).add(spread.scale(.2)) : hit.getLocation();
                fly(p, from, end, to, stage, i == 0, hit);
            }
            sound(p, p.position(), SoundEvents.SNOWBALL_THROW, .8F, 1.2F);
        }
        @Override protected void end() { flag(p, FEEDING, false); }
    }

    static void fly(ServerPlayer p, Vec3 from, Vec3 to, LivingEntity foe, int stage, boolean counts) { fly(p, from, to, foe, stage, counts, null); }
    /** A burr on its way: it lands on the tick it is drawn landing. Ripe already, it bursts on whoever it hits. */
    private static void fly(ServerPlayer p, Vec3 from, Vec3 to, LivingEntity foe, int stage, boolean counts, BlockHitResult hit) {
        int ticks = flight(from.distanceTo(to));
        show(p, Piece.OG_THROWN, from, to, 1, foe, stage | ticks << 2);
        later(p, ticks, () -> {
            LivingEntity met = foe != null && foe.isAlive() && foe.level() == p.level() && Casts.centre(foe).distanceTo(to) < 5 ? foe : StyleHits.foes(p, to, 1).stream().findFirst().orElse(null);
            double growth = stage == 0 ? 0 : stage == 1 ? GROWN : RIPE;
            if (met != null) {
                Burr had = on(p, met);
                OvergrowthService.strike(p, met, damage(p, 2 + stage), from, .5 + .2 * stage);
                if (had != null) { had.growth += 30; had.tell(); if (stage > had.stage()) had.feed(); if (stage == 2) Garden.pick(had, Aim.at(p, met), 1); return; }
                Burr burr = new Burr(p, met, somewhere(p, met));
                burr.counts = counts; burr.growth = growth;
                Garden.plant(burr);
                sound(p, to, SoundEvents.SLIME_BLOCK_PLACE, .8F, 1.4F);
                if (stage == 2) Garden.pick(burr, Aim.at(p, met), 1);
                return;
            }
            BlockHitResult at = hit != null ? hit : p.level().clip(new ClipContext(to.add(0, .4, 0), to.add(0, -3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (at.getType() == HitResult.Type.MISS) return;
            stick(p, at, growth, counts);
        });
    }

    /** Onto a face of a block, asleep; on sand it is a cactus. */
    static Plant stick(ServerPlayer p, BlockHitResult hit, double growth, boolean counts) {
        BlockPos at = hit.getBlockPos();
        if (p.level().getBlockState(at).is(BlockTags.SAND) && hit.getDirection() == net.minecraft.core.Direction.UP) return Finds.cactus(p, hit.getLocation(), counts);
        Burr burr = new Burr(p, hit.getLocation(), Vec3.atLowerCornerOf(hit.getDirection().getNormal()));
        burr.counts = counts; burr.growth = growth;
        return Garden.plant(burr);
    }

    /** In the air: five of them, in a ring where they will come down. */
    private static boolean scatter(ServerPlayer p) {
        Vec3 down = ground(p, p.position().add(p.getDeltaMovement().multiply(6, 0, 6)));
        if (p.getY() - down.y > 40) return false;
        pose(p, ArmPose.OG_SCATTER, 18);
        double spin = p.getRandom().nextDouble() * Math.PI;
        for (int i = 0; i < 5; i++) {
            double a = spin + Math.PI * 2 * i / 5;
            Vec3 to = ground(p, down.add(Math.cos(a) * 2.7, 1, Math.sin(a) * 2.7));
            LivingEntity foe = StyleHits.foes(p, to, 1.6).stream().filter(t -> on(p, t) == null).findFirst().orElse(null);
            fly(p, hand(p), foe != null ? Casts.centre(foe) : to, foe, 0, i == 0);
        }
        sound(p, p.position(), SoundEvents.SNOWBALL_THROW, 1, .8F);
        return true;
    }

    /** Sprinting: they shake off the sleeves behind, onto whoever is chasing. */
    static final class Sleeves extends Casts.Cast {
        Sleeves(ServerPlayer p) { super(p, NewPowers.OVERGROWTH); }
        @Override protected boolean tick() {
            if (age % 6 != 2) return age < 20;
            Vec3 back = StyleHits.level(p).scale(-1), from = p.position().add(0, 1, 0);
            LivingEntity foe = StyleHits.foes(p, p.position().add(back.scale(4)), 5).stream().filter(t -> on(p, t) == null).min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
            Vec3 side = StyleHits.right(back).scale(age % 12 == 2 ? .9 : -.9);
            Vec3 to = foe != null ? Casts.centre(foe) : ground(p, p.position().add(back.scale(2)).add(side).add(0, .5, 0));
            fly(p, from, to, foe, 0, age < 6);
            sound(p, from, SoundEvents.AZALEA_LEAVES_HIT, .8F, 1.3F);
            return age < 20;
        }
    }

    /** Sneaking: set by hand, on a friend or whatever is in reach. */
    private static boolean set(ServerPlayer p) {
        LivingEntity friend = com.jayptucker.heroesevolved.ability.Targeting.livingEntityInSight(p, 4.5, t -> t != p && Garden.friend(p, t));
        pose(p, ArmPose.OG_PRESS, 14);
        if (friend != null) {
            if (on(p, friend) != null) { say(p, "overgrowth.heroesevolved.has_burr"); return false; }
            Garden.plant(new Burr(p, friend, new Vec3(.55, .78, -.9)));
            sound(p, friend.position(), SoundEvents.AZALEA_LEAVES_PLACE, 1, 1.2F);
            return true;
        }
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(5)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) hit = p.level().clip(new ClipContext(p.position().add(StyleHits.level(p)).add(0, 1, 0), p.position().add(StyleHits.level(p)).add(0, -2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) return false;
        Vec3 across = StyleHits.right(StyleHits.level(p));
        for (int i = 0, n = OvergrowthNodes.threes(p); i < n; i++) stick(p, i == 0 ? hit : hit.withPosition(hit.getBlockPos()), 0, i == 0).root = i == 0 ? hit.getLocation() : hit.getLocation().add(across.scale(i == 1 ? 1.1 : -1.1));
        return true;
    }

    // ---- Hard Nut

    private static final ResourceLocation DENT = ResourceLocation.fromNamespaceAndPath("heroesevolved", "overgrowth_dent");
    /** Hard Nut: one heavy nut, overarm. It lands like a cannonball, dents armour, and a sapling comes up where it stops. */
    private static void nut(ServerPlayer p, int stage) {
        LivingEntity foe = target(p, THROW + 6, Press.TAP);
        Vec3 from = hand(p), to = foe != null ? Casts.centre(foe) : StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), THROW + 6), way = to.subtract(from).normalize();
        int ticks = flight(from.distanceTo(to));
        show(p, Piece.OG_THROWN, from, to, 2.4, null, 3 | ticks << 2);
        sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), .7F, .6F);
        later(p, ticks, () -> {
            for (LivingEntity t : StyleHits.foes(p, to, 1.7)) {
                OvergrowthService.strike(p, t, damage(p, (t == foe ? 6.5 : 4) + 1.6 * stage), from, 1.4);
                Casts.hurl(p, t, way.multiply(1, 0, 1).scale(.8 + .2 * stage).add(0, .32, 0), 2);
                var armor = t.getAttribute(Attributes.ARMOR);
                if (armor != null) {
                    armor.addOrUpdateTransientModifier(new AttributeModifier(DENT, -4 - 2 * stage, AttributeModifier.Operation.ADD_VALUE));
                    later(p, 160, () -> armor.removeModifier(DENT));
                }
            }
            sound(p, to, SoundEvents.ANVIL_LAND, .35F, .6F);
            sound(p, to, SoundEvents.WOOD_BREAK, 1.3F, .5F);
            shake(p, to, 12, .3F, 6);
            Vec3 at = ground(p, to.subtract(way.scale(.6)).add(0, .4, 0));
            if (Math.abs(at.y - to.y) > 6) return;
            Tree sapling = new Tree(p, at, way, .5);
            sapling.growth = stage == 0 ? 0 : stage == 1 ? GROWN : RIPE;
            Garden.plant(sapling);
        });
    }

    // ---- Hook: what a friend's blow, or a blow on a friend, does to a burr

    /** A friend struck a foe wearing one in flower: they mend a little. */
    static List<Burr> worn(LivingEntity t) {
        List<Burr> out = new ArrayList<>();
        for (Plant g : Garden.near(t.level(), t.position(), 4)) if (g instanceof Burr b && b.on == t) out.add(b);
        return out;
    }
}
