package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;
import static com.jayptucker.heroesevolved.telekinesis.KineticMoves.*;

/**
 * Clap: bring them together. What's in one hand meets what's in the other, and if there's nothing in either it's whoever's in between.
 * Held, it's both hands on one thing. Overhead it gets whatever's flying, arms wide it sweeps up a row, crouched it pulls, and right after
 * a dodge it has the blade flat between two palms.
 */
final class Claps {
    /** Round of Applause: how many they've done of the three, and till when the next will count. */
    private record Encore(int done, long until) {}
    private static final Map<UUID, Encore> ENCORES = new HashMap<>();
    private Claps() {}
    static void forget(ServerPlayer p) { ENCORES.remove(p.getUUID()); }
    static void clear() { ENCORES.clear(); }

    private static LivingEntity target(ServerPlayer p) {
        LivingEntity t = Targeting.livingEntityInRange(p, CLAP_RANGE, ClipContext.Fluid.NONE, o -> Casts.foe(p, o) && FarHands.on(o) == null);
        return t != null ? t : StyleHits.aimed(p, CLAP_RANGE, 1.4);
    }
    /** Something they could get both hands under. */
    private static Entity lift(ServerPlayer p) { Entity e = findEntity(p); return e instanceof ItemEntity ? null : e; }

    static boolean can(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> bodies(p).size() + FarHands.freeHands(p) >= 2 && !bodies(p).isEmpty() || target(p) != null || lift(p) != null || KineticHidden.sling(p) != null || KineticHidden.strings(p) || refuse(p, "telekinesis.heroesevolved.nobody");
            case AIR -> !overhead(p).isEmpty() || target(p) != null || refuse(p, "telekinesis.heroesevolved.nobody");
            case SPRINT -> true;
            case SNEAK -> target(p) != null || refuse(p, "telekinesis.heroesevolved.nobody");
            case DODGE -> attacker(p, 6) != null || refuse(p, "telekinesis.heroesevolved.nobody");
        };
    }
    private static List<FarHand> bodies(ServerPlayer p) { return FarHands.holding(p).stream().filter(h -> h.body instanceof LivingEntity).toList(); }

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> {
                if (KineticHidden.strings(p)) yield KineticHidden.net(p);
                // Held, it's a different thing altogether, so it waits to see. A tap still lands on the same tick it always would.
                if (Press.held(p, Move.CLAP.key)) { go(new Decides(p)); yield true; }
                yield clap(p);
            }
            case AIR -> over(p);
            case SPRINT -> sweep(p);
            case SNEAK -> pull(p);
            case DODGE -> blade(p);
        };
    }
    /** Round of Applause: again, and again, and each is half as hard again. Free, but there are only three. */
    static boolean again(ServerPlayer p) {
        Encore e = ENCORES.get(p.getUUID());
        if (e == null || busy(p) || p.serverLevel().getGameTime() > e.until || Fingers.FINGERS.spent(p)) return false;
        if (target(p) == null && bodies(p).isEmpty()) return false;
        return clap(p, e.done);
    }

    // ---- Together
    private static final class Decides extends Busy {
        Decides(ServerPlayer p) { super(p); }
        @Override protected void open() { pose(p, ArmPose.FAR_CLAP_OPEN, Press.HOLD + 6); }
        @Override protected boolean tick() {
            if (!held(Move.CLAP)) { stop(); if (!clap(p)) refuse(p, "telekinesis.heroesevolved.nobody"); return false; }
            if (age < Press.HOLD) return true;
            stop();
            both(p);
            return false;
        }
    }
    static boolean clap(ServerPlayer p) { return clap(p, 0); }
    private static boolean clap(ServerPlayer p, int done) {
        List<FarHand> held = new ArrayList<>(FarHands.holding(p)), free = new ArrayList<>(FarHands.of(p).stream().filter(FarHand::free).toList());
        held.removeIf(h -> h.with != null);
        held.sort(Comparator.comparing((FarHand h) -> !(h.body instanceof LivingEntity)));
        LivingEntity between = target(p);
        FarHand a = held.isEmpty() ? null : held.getFirst(), b = held.size() < 2 ? null : held.get(1);
        LivingEntity first = a != null && a.body instanceof LivingEntity t ? t : null, second = b != null && b.body instanceof LivingEntity t ? t : null;
        // With only things in their hands there has to be somebody in the middle.
        if (first == null && between == null) return false;
        if ((a == null ? 0 : 1) + (b == null ? 0 : 1) + free.size() < 2) return refuse(p, "telekinesis.heroesevolved.full");
        go(new Clapping(p, a, b, first, second, first != null && second != null ? null : first != null ? null : between, done));
        ENCORES.remove(p.getUUID());
        return true;
    }
    private static final class Clapping extends Busy {
        final FarHand a, b; final LivingEntity first, second, between; final int done; Vec3 middle, across; final double size;
        Clapping(ServerPlayer p, FarHand a, FarHand b, LivingEntity first, LivingEntity second, LivingEntity between, int done) {
            super(p); this.a = a; this.b = b; this.first = first; this.second = second; this.between = between; this.done = done;
            across = StyleHits.right(forward(p));
            middle = between != null ? Casts.centre(between) : p.getEyePosition().add(p.getLookAngle().scale(4.5)).subtract(0, .3, 0);
            LivingEntity big = between != null ? between : first;
            size = handScale(big.getBbWidth(), big.getBbHeight()) * 1.1;
        }
        @Override protected void open() {
            pose(p, done == 0 ? ArmPose.FAR_CLAP : ArmPose.FAR_ENCORE, CLAP + 4);
            // The seed's what isn't there: a palm on that side, or something with a hand of its own round it.
            int palms = (a == null || between == null && first == null ? 1 : 0) | (b == null ? 2 : 0);
            SetPalms.show(p, middle, across, size, palms, between);
            sound(p, p.position(), SoundEvents.BREEZE_CHARGE, .8F, 1.2F);
            int i = 0;
            for (FarHand h : FarHands.of(p)) if (h.free() && i++ < 2 - (a == null ? 0 : 1) - (b == null ? 0 : 1)) h.busy(FarHand.Doing.AWAY, null, null, CLAP);
            for (FarHand h : new FarHand[]{a, b}) if (h != null) { h.freeAt = h.now() + CLAP; if (h.body == null) h.does(FarHand.Doing.SWINGS, middle, between, SWING); else h.does(FarHand.Doing.GOES, middle.add(across.scale(h.slot % 2 == 0 ? .6 : -.6)), null, CLAP_HIT + 1); }
        }
        @Override protected boolean tick() {
            if (between != null && between.isAlive()) { middle = Casts.centre(between); if (!Casts.boss(between) && age < CLAP_HIT) TelekinesisService.setVelocity(between, between.getDeltaMovement().multiply(.3, 1, .3)); }
            if (age < CLAP_HIT) return true;
            meets();
            return false;
        }
        private void meets() {
            float more = done == 0 ? 1 : done == 1 ? 1.5F : 2.25F, palm = (5 + tier(p)) * more;
            int dazed = 20 + (first != null && second != null ? 20 : 0);
            List<LivingEntity> had = new ArrayList<>();
            if (first != null && first.isAlive()) {
                // What's in one meets what's in the other: each is as hard as the other is heavy.
                float other = second != null ? palm + Wields.hammer(p, Uses.weight(second)) : b != null ? Math.max(palm, Uses.hits(b.stack) + tier(p)) + Wields.hammer(p, Uses.weight(b.stack)) : palm;
                middle = second != null ? Casts.centre(first).add(Casts.centre(second)).scale(.5) : Casts.centre(first);
                FarHands.open(a);
                if (b != null && b.body == null) Wields.lands(p, first, b.stack, other); else hits(first, other);
                had.add(first);
                if (second != null && second.isAlive()) { FarHands.open(b); hits(second, palm + Wields.hammer(p, Uses.weight(first))); had.add(second); }
            } else if (between != null && between.isAlive()) {
                had.add(between);
                float all = 0;
                for (FarHand h : new FarHand[]{a, b}) if (h != null && !h.stack.isEmpty() && h.body == null) {
                    Wields.lands(p, between, h.stack, (Uses.hits(h.stack) + tier(p) * .5F + Wields.hammer(p, Uses.weight(h.stack))) * more);
                    if (h.stack.isEmpty()) FarHands.open(h);
                } else all += palm * .5F;
                if (all > 0) hits(between, all);
            }
            for (LivingEntity t : had) if (t.isAlive()) {
                Flung.reels(p, t, dazed);
                if (!Casts.boss(t)) TelekinesisService.setVelocity(t, had.size() > 1 ? Casts.centre(t).subtract(middle).multiply(1, 0, 1).normalize().scale(.35).add(0, .25, 0) : new Vec3(0, .2, 0));
            }
            FarHands.tell(p);
            Flung.impact(level, middle, across, size * 1.3);
            sound(p, middle, SoundEvents.PLAYER_ATTACK_CRIT, 1, .7F);
            sound(p, middle, SoundEvents.WIND_CHARGE_BURST.value(), 1, 1.3F + done * .2F);
            CameraShakePayload.sendAround(level, middle, 12, .2F + .1F * done, 5);
            Fingers.did(p, .06);
            if (KineticSkills.has(p, KineticSkills.THUNDERCLAP)) thunder(had);
            if (KineticSkills.has(p, KineticSkills.APPLAUSE) && done < 2) { ENCORES.put(p.getUUID(), new Encore(done + 1, level.getGameTime() + APPLAUSE)); say(p, done == 0 ? "telekinesis.heroesevolved.again" : "telekinesis.heroesevolved.once_more"); }
        }
        private void hits(LivingEntity t, float damage) { if (Allies.allied(p, t)) return; if (Casts.foe(p, t)) StyleHits.hurt(p, t, damage); }
        /** The noise of it. */
        private void thunder(List<LivingEntity> had) {
            show(p, Piece.KINETIC_THUNDER, middle, middle.add(across), THUNDER, null);
            sound(p, middle, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2F, 1.5F);
            List<LivingEntity> near = StyleHits.foes(p, middle, THUNDER).stream().filter(t -> !had.contains(t) && FarHands.on(t) == null).toList();
            for (LivingEntity t : near) { StyleHits.hurt(p, t, 2 + tier(p) * .5F); if (t.isAlive()) StyleHits.away(t, middle, across, 1, .4); }
            Wields.staggers(p, near, 30);
        }
    }

    // ---- Both hands on one thing
    private static boolean both(ServerPlayer p) {
        FarHand sling = KineticHidden.sling(p);
        if (sling != null) return KineticHidden.stretches(p, sling);
        FarHand h = FarHands.last(p), other = FarHands.free(p);
        if (h != null && h.body != null) {
            // Already got it: the other one goes on too, and it isn't getting out of that in a hurry.
            if (h.with != null) return true;
            if (other == null) return refuse(p, "telekinesis.heroesevolved.full");
            FarHands.pairUp(h, other);
        } else {
            Entity e = lift(p);
            if (e == null) return refuse(p, "telekinesis.heroesevolved.nothing_there");
            if (FarHands.take(p, e, true) == null) return false;
        }
        pose(p, ArmPose.FAR_BOTH, 20);
        sound(p, p.position(), SoundEvents.BREEZE_CHARGE, 1, .5F);
        return true;
    }

    // ---- Overhead
    private static List<LivingEntity> overhead(ServerPlayer p) {
        Vec3 at = p.position().add(0, 6, 0);
        return StyleHits.foes(p, at, OVERHEAD).stream().filter(t -> !t.onGround() && !t.isInWater() && t.getY() > p.getY() - 1 && FarHands.on(t) == null && StyleHits.exposed(p, p.getEyePosition(), Casts.centre(t)))
                .sorted(Comparator.comparingDouble(t -> t.distanceToSqr(p))).limit(3).toList();
    }
    private static boolean over(ServerPlayer p) {
        List<LivingEntity> all = overhead(p);
        if (all.isEmpty()) return clap(p);
        if (!FarHands.borrow(p, 2, CLAP + 6)) return false;
        pose(p, ArmPose.FAR_OVERHEAD, 20);
        int i = 0;
        for (LivingEntity t : all) {
            int at = i++ * 3;
            after(p, at, () -> { if (t.isAlive()) { SetPalms.show(p, Casts.centre(t), StyleHits.right(forward(p)), handScale(t.getBbWidth(), t.getBbHeight()) * 1.1, 3, t); if (!Casts.boss(t)) TelekinesisService.setVelocity(t, Vec3.ZERO); } });
            after(p, at + CLAP_HIT, () -> {
                if (!t.isAlive() || t.level() != p.level()) return;
                StyleHits.hurt(p, t, 4 + tier(p));
                Flung.impact(p.serverLevel(), Casts.centre(t), StyleHits.right(forward(p)), 1.4);
                sound(p, t.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1, .8F);
                // Whatever was keeping it up there isn't now.
                if (t.isAlive() && !Casts.boss(t)) { Flung.down(p, t, 1.8, 3 + tier(p) * .5F, 0); Flung.reels(p, t, 40); if (t instanceof net.minecraft.world.entity.monster.Phantom || t instanceof net.minecraft.world.entity.FlyingMob) Captives.hold(p, t, Captives.How.ROOTED, 40); }
            });
        }
        Fingers.did(p, .06);
        return true;
    }

    // ---- Arms wide
    private static boolean sweep(ServerPlayer p) {
        if (!FarHands.borrow(p, 2, SWEEPS + 6)) return false;
        go(new Sweeps(p));
        return true;
    }
    private static final class Sweeps extends Busy {
        final List<LivingEntity> had = new ArrayList<>();
        Sweeps(ServerPlayer p) { super(p); }
        @Override protected void open() {
            pose(p, ArmPose.FAR_SWEEP, SWEEPS + 8);
            show(p, Piece.KINETIC_SWEEP, p.position(), p.position().add(forward(p)), 1, p);
            sound(p, p.position(), SoundEvents.BREEZE_SLIDE, 1, .8F);
        }
        @Override protected boolean tick() {
            Vec3 way = forward(p), side = StyleHits.right(way), gather = p.position().add(way.scale(3.2));
            for (LivingEntity t : StyleHits.foes(p, p.position().add(way.scale(SWEEP_FAR * .5)).add(0, 1, 0), SWEEP_FAR)) {
                Vec3 to = t.position().subtract(p.position());
                double along = to.dot(way);
                if (along < .5 || along > SWEEP_FAR || Math.abs(to.dot(side)) > SWEEP_WIDE || Math.abs(to.y) > 3 || Casts.boss(t) || FarHands.on(t) != null || had.contains(t) || had.size() >= 8) continue;
                had.add(t);
            }
            for (LivingEntity t : had) if (t.isAlive()) TelekinesisService.setVelocity(t, TelekinesisService.safeVelocity(t, gather.subtract(t.position()).scale(.28).add(p.getDeltaMovement().multiply(1, 0, 1)).add(0, t.onGround() ? .12 : 0, 0)));
            if (age < SWEEPS) return true;
            // And together.
            Vec3 middle = gather.add(0, 1, 0);
            SetPalms.show(p, middle, side, 1.6, 3, null);
            after(p, CLAP_HIT, () -> {
                for (LivingEntity t : had) if (t.isAlive() && t.position().distanceTo(gather) < 4) { StyleHits.hurt(p, t, 3 + tier(p) * .6F); if (t.isAlive()) { Flung.reels(p, t, 24); StyleHits.shove(t, way.scale(.7).add(0, .35, 0)); } }
                Flung.impact(level, middle, way, 2);
                sound(p, middle, SoundEvents.PLAYER_ATTACK_CRIT, 1, .7F);
            });
            Fingers.did(p, .06);
            return false;
        }
    }

    // ---- Off it comes
    private static boolean pull(ServerPlayer p) {
        LivingEntity t = target(p);
        if (t == null || !FarHands.borrow(p, 2, 12)) return false;
        pose(p, ArmPose.FAR_PULL, 16);
        ItemStack off = t instanceof Mob m && !Casts.boss(t) ? strips(m) : ItemStack.EMPTY;
        Vec3 at = Casts.centre(t), home = hand(p);
        show(p, Piece.KINETIC_STRIP, at, home, Math.max(1, t.getBbHeight() * .6), t);
        StyleHits.hurt(p, t, 1 + tier(p) * .3F);
        if (off.isEmpty()) {
            // Nothing to have off it, or it's somebody's: they're only pulled off balance, and their guard's open.
            if (t instanceof ServerPlayer q) { q.stopUsingItem(); for (ItemStack s : List.of(q.getMainHandItem(), q.getOffhandItem())) if (s.getItem() instanceof ShieldItem) q.getCooldowns().addCooldown(s.getItem(), 60); }
            if (!Casts.boss(t)) StyleHits.shove(t, p.position().subtract(t.position()).multiply(1, 0, 1).normalize().scale(.9).add(0, .2, 0));
            Flung.reels(p, t, 30);
            sound(p, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .8F);
            return true;
        }
        ItemEntity item = new ItemEntity(p.serverLevel(), at.x, at.y, at.z, off);
        item.setPickUpDelay(12);
        p.serverLevel().addFreshEntity(item);
        Vec3 way = p.position().add(0, .8, 0).subtract(at);
        TelekinesisService.setVelocity(item, way.scale(.09).add(0, .22, 0));
        sound(p, at, SoundEvents.ARMOR_EQUIP_IRON.value(), 1.1F, .7F);
        sound(p, at, SoundEvents.ITEM_BREAK, .5F, 1.5F);
        Fingers.did(p, .05);
        return true;
    }
    /** Its shield, or its saddle, or its armour from the chest out: one thing a pull. */
    private static ItemStack strips(Mob m) {
        if (m.getOffhandItem().getItem() instanceof ShieldItem) return off(m, EquipmentSlot.OFFHAND);
        if (m instanceof AbstractHorse horse && horse.isSaddled() && !horse.isVehicle()) { var slot = horse.getSlot(400); ItemStack s = slot.get().copy(); if (!s.isEmpty() && slot.set(ItemStack.EMPTY)) return s; }
        if (m instanceof net.minecraft.world.entity.monster.Strider s && s.isSaddled()) return ItemStack.EMPTY;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.BODY, EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET}) if (!m.getItemBySlot(slot).isEmpty()) return off(m, slot);
        return ItemStack.EMPTY;
    }
    private static ItemStack off(Mob m, EquipmentSlot slot) { ItemStack s = m.getItemBySlot(slot).copy(); m.setItemSlot(slot, ItemStack.EMPTY); return s; }

    // ---- Flat between two palms
    private static boolean blade(ServerPlayer p) {
        LivingEntity t = attacker(p, 6);
        if (t == null || !FarHands.borrow(p, 2, 10)) return false;
        pose(p, ArmPose.FAR_BLADE, 18);
        Vec3 at = t.getEyePosition().lerp(p.getEyePosition(), .4).subtract(0, .2, 0);
        SetPalms.show(p, at, StyleHits.right(forward(p)), .7, 3, null);
        sound(p, at, SoundEvents.TRIDENT_HIT, 1, 1.6F);
        after(p, 11, () -> { if (t.isAlive() && t.distanceToSqr(p) < 100) lifts(p, t); });
        if (!Casts.boss(t)) Captives.hold(p, t, Captives.How.ROOTED, 20);
        Flung.reels(p, t, 50);
        StyleHits.hurt(p, t, 2 + tier(p) * .5F);
        Fingers.did(p, .06);
        return true;
    }

    /** Two palms either side of a place, and shut. Bit 1 is the one on their right, bit 2 the other. */
    static final class SetPalms {
        static void show(ServerPlayer p, Vec3 middle, Vec3 across, double size, int palms, Entity on) {
            KineticMoves.show(p, Piece.KINETIC_CLAP, middle, middle.add(across), Math.min(4, size) + 8 * palms, on);
        }
    }
}
