package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;

/**
 * What a hand does with what it's got ({@link Uses} says what that is). It's the real thing, used the way they'd use it: the sword's
 * enchantments count and its edge goes, the bow wants arrows out of their pockets, and the bucket only pours where they could.
 */
final class Wields {
    private Wields() {}

    /** Grip's held (or tapped, with nothing it could take): whatever's in this hand, at whoever they're looking at. False if there was nothing for it to do. */
    static boolean use(FarHand h, boolean first, LivingEntity at) {
        ServerPlayer p = h.owner;
        long now = h.now();
        return switch (h.use()) {
            case WEAPON -> swings(h, at) || first && at == null && ahead(h);
            case TOOL -> at == null && BusyHands.works(h) || swings(h, at) || first && ahead(h);
            case SHIELD -> {
                // In front of whichever friend they're looking at, and it stays there. Looked at nobody, it's back in front of them.
                LivingEntity friend = first ? KineticMoves.friend(p, USES) : h.ward;
                if (first && friend != h.ward && friend instanceof ServerPlayer q) KineticMoves.say(q, "telekinesis.heroesevolved.shielded", p.getDisplayName());
                h.ward = friend;
                if (h.doing != FarHand.Doing.GUARDS || now % 8 == 0) h.does(FarHand.Doing.GUARDS, friend == null ? p.getLookAngle() : friend.position().subtract(p.position()).multiply(1, 0, 1).normalize(), friend, 12);
                yield true;
            }
            case LIGHT, THING, LIT, VEHICLE -> {
                yield ahead(h);
            }
            case BUCKET -> first && now >= h.readyAt && pours(h);
            case BOW -> draws(h, at);
            case POTION -> { if (first) KineticMoves.throwIt(p, h); yield first; }
            case SOMEBODY -> clubs(h, at);
            case NOTHING -> false;
        };
    }
    /** On ahead, to wherever they're looking. It stops short of what's there. */
    private static boolean ahead(FarHand h) {
        ServerPlayer p = h.owner;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        double wide = h.body == null ? .5 : h.body.getBbWidth() * .6 + .4;
        Vec3 to = StyleHits.reach(p, eye, look, h.body == null ? GOES_AHEAD : 12), at = to.subtract(look.scale(Math.min(wide, to.distanceTo(eye) - .5))).add(0, h.use() == Uses.LIGHT ? .5 : 0, 0);
        if (h.doing != FarHand.Doing.GOES || at.distanceToSqr(h.to) > .5 || h.now() - h.doingAt > 6) h.does(FarHand.Doing.GOES, at, null, 14);
        return true;
    }

    // ---- A weapon
    static boolean swings(FarHand h, LivingEntity at) {
        if (at == null || h.now() < h.readyAt) return at != null;
        ServerPlayer p = h.owner;
        h.readyAt = h.now() + SWING_EVERY;
        h.does(FarHand.Doing.SWINGS, Casts.centre(at), at, SWING);
        KineticMoves.sound(p, h.at, SoundEvents.PLAYER_ATTACK_SWEEP, .6F, 1.1F);
        KineticMoves.after(p, SWING_HIT, () -> {
            Vec3 from = h.left != null ? h.left : h.lent != null ? h.lent.position() : p.position();
            if (h.stack.isEmpty() || !at.isAlive() || at.level() != p.level() || at.position().distanceToSqr(from) > (USES + 3) * (USES + 3)) return;
            lands(p, at, h.stack, Uses.hits(h.stack) + hammer(p, Uses.weight(h.stack)));
            if (at.isAlive()) StyleHits.shove(at, Casts.centre(at).subtract(from).multiply(1, 0, 1).normalize().scale(.35).add(0, .12, 0));
            StyleHits.sound(p, at.position(), SoundEvents.PLAYER_ATTACK_STRONG, .8F, 1);
            Fingers.did(p, .02);
            if (h.stack.isEmpty()) { KineticMoves.say(p, "telekinesis.heroesevolved.worn_out"); FarHands.open(h); }
        });
        return true;
    }
    /** Anything's a Hammer: as hard as it's heavy, on top of whatever it does by itself. */
    static float hammer(ServerPlayer p, double weight) { return KineticSkills.has(p, KineticSkills.HAMMER) ? (float) Math.min(20, weight * 4) : 0; }
    /** That, on them, as if their own arm had swung it: its enchantments, its wear, and whatever it does to whoever it touches. */
    static void lands(ServerPlayer p, LivingEntity t, ItemStack s, float damage) {
        DamageSource source = p.damageSources().playerAttack(p);
        float all = EnchantmentHelper.modifyDamage(p.serverLevel(), s, t, source, damage);
        StyleHits.hurt(p, t, all);
        boolean wears = s.hurtEnemy(t, p);
        EnchantmentHelper.doPostAttackEffectsWithItemSource(p.serverLevel(), t, source, s);
        if (wears && !s.isEmpty()) s.postHurtEnemy(t, p);
    }

    // ---- Somebody
    /** They're a good club. Round, and through whoever that is. */
    private static boolean clubs(FarHand h, LivingEntity at) {
        ServerPlayer p = h.owner;
        if (h.body instanceof LivingEntity t && Allies.allied(p, t)) return ahead(h);
        if (h.now() < h.readyAt) return true;
        h.readyAt = h.now() + CLUB_EVERY;
        Vec3 to = at != null && at.distanceToSqr(p) < CLUB * CLUB ? Casts.centre(at) : p.getEyePosition().add(p.getLookAngle().scale(4));
        h.batted.clear();
        h.does(FarHand.Doing.SWINGS, to, at, SWING);
        KineticMoves.pose(p, com.jayptucker.heroesevolved.ability.ArmPose.FAR_CLUB, 16);
        KineticMoves.sound(p, h.at, SoundEvents.PLAYER_ATTACK_SWEEP, 1, .6F);
        return true;
    }
    /** Where a body that's being swung ought to be: back, and then all the way through. */
    static Vec3 club(FarHand h, long t) {
        ServerPlayer p = h.owner;
        Vec3 home = hold(p, h.body, h.slot, h.with != null), middle = h.to.subtract(0, h.body.getBbHeight() * .5, 0);
        Vec3 out = middle.subtract(p.position()).multiply(1, 0, 1), side = across(out.lengthSqr() < .01 ? KineticMoves.forward(p) : out.normalize());
        double s = home.subtract(p.position()).dot(side) >= 0 ? 1 : -1;
        if (t < 3) return middle.add(side.scale(4 * s));
        return t < CLUB_HIT + 5 ? middle.subtract(side.scale(5 * s)) : home;
    }
    /** What's in this hand has gone through somebody fast enough to notice. */
    static void bats(FarHand h, Vec3 motion, long now) {
        ServerPlayer p = h.owner;
        Entity club = h.body;
        boolean meant = h.doing == FarHand.Doing.SWINGS;
        float damage = 2 + KineticMoves.tier(p) * .5F + (meant ? 2 : 0) + hammer(p, Uses.weight(club));
        for (LivingEntity t : club.level().getEntitiesOfClass(LivingEntity.class, club.getBoundingBox().expandTowards(motion).inflate(.3), t -> t != club && t != p && !club.hasIndirectPassenger(t) && Casts.foe(p, t) && FarHands.on(t) == null)) {
            if (now - h.batted.getOrDefault(t.getUUID(), -1000L) < 10) continue;
            h.batted.put(t.getUUID(), now);
            StyleHits.hurt(p, t, damage);
            if (club instanceof LivingEntity body && Casts.foe(p, body)) StyleHits.hurt(p, body, damage * .5F);
            StyleHits.shove(t, motion.normalize().scale(Math.min(1.6, .6 + motion.length() * .6)).add(0, .3, 0));
            Flung.impact(p.serverLevel(), Casts.centre(t), motion.normalize().reverse(), Math.max(.8, t.getBbWidth() * 1.2));
            StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .8F);
            Fingers.did(p, .03);
        }
    }

    // ---- By itself
    /** What it does without being asked: a light's a light, a shield's in the way, and one they've left somewhere, or lent, has to manage. */
    static void tick(FarHand h, long now) {
        h.age++;
        switch (h.use()) {
            case LIGHT -> { FarHands.lights(h); KineticHidden.puppets(h); }
            case SHIELD -> shots(h, now);
            case WEAPON, TOOL -> { if (h.away() && now >= h.readyAt && now % 4 == h.slot % 4) swings(h, itsFoe(h)); }
            case NOTHING -> { if (h.lent != null && now >= h.readyAt) palm(h, now); }
            default -> { }
        }
    }
    private static LivingEntity itsFoe(FarHand h) {
        ServerPlayer p = h.owner;
        if (h.lent != null) {
            for (LivingEntity t : new LivingEntity[]{h.lent.getLastHurtMob(), h.lent.getLastHurtByMob(), h.lent instanceof Mob m ? m.getTarget() : null})
                if (t != null && t.isAlive() && Casts.foe(p, t) && t.distanceToSqr(h.lent) < 10 * 10) return t;
            return null;
        }
        return StyleHits.foes(p, h.left, 5).stream().filter(t -> StyleHits.exposed(p, h.left, Casts.centre(t))).min(Comparator.comparingDouble(t -> t.distanceToSqr(h.left))).orElse(null);
    }
    /** Whoever this shield's looking after. */
    private static LivingEntity ward(FarHand h) {
        if (h.lent != null) return h.lent;
        if (h.left != null) return Casts.friends(h.owner, h.left, 3.5, true).stream().min(Comparator.comparingDouble(t -> t.position().distanceToSqr(h.left))).orElse(null);
        if (h.ward != null && (!h.ward.isAlive() || h.ward.level() != h.owner.level() || h.ward.distanceToSqr(h.owner) > (USES + 6) * (USES + 6))) h.ward = null;
        return h.ward != null ? h.ward : h.owner;
    }
    private static void shots(FarHand h, long now) {
        LivingEntity who = ward(h);
        if (who == null || now < h.readyAt) return;
        Vec3 middle = Casts.centre(who);
        for (Projectile shot : Shots.near(h.owner, middle, 9)) {
            if (Shots.meets(shot, middle, 1.5) == null) continue;
            blocked(h, who, shot.position().subtract(middle), 1, 4);
            Vec3 v = shot.getDeltaMovement();
            shot.setDeltaMovement(v.scale(-.12).add(0, .1, 0));
            shot.hurtMarked = true;
            if (!(shot instanceof AbstractArrow)) shot.discard();
            return;
        }
    }
    private static void blocked(FarHand h, LivingEntity who, Vec3 from, int wear, int again) {
        Vec3 way = from.multiply(1, 0, 1);
        h.readyAt = h.now() + again;
        h.does(FarHand.Doing.GUARDS, way.lengthSqr() < .01 ? KineticMoves.forward(h.owner) : way.normalize(), who, 16);
        KineticMoves.sound(h.owner, who.position(), SoundEvents.SHIELD_BLOCK, 1, .9F);
        h.stack.hurtAndBreak(wear, h.owner.serverLevel(), h.owner, item -> KineticMoves.sound(h.owner, h.at, SoundEvents.SHIELD_BREAK, 1, 1));
        Fingers.did(h.owner, .03);
        if (h.stack.isEmpty()) FarHands.open(h);
    }
    /** Is there a shield of somebody's in the way of this blow? Then that's what it hits. */
    static boolean blocks(LivingEntity who, DamageSource source, float amount) {
        Entity by = source.getEntity();
        if (by == null || by == who || amount <= 0 || source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        for (FarHand h : TelekinesisService.everyHand()) {
            if (h.use() != Uses.SHIELD || h.now() < h.readyAt || h.owner.level() != who.level() || ward(h) != who) continue;
            boolean raised = h.doing == FarHand.Doing.GUARDS;
            Entity direct = source.getDirectEntity() == null ? by : source.getDirectEntity();
            blocked(h, who, direct.position().subtract(who.position()), 1 + (int) amount, raised ? SHIELD_AGAIN / 2 : SHIELD_AGAIN);
            if (by instanceof LivingEntity t && direct == by && Casts.foe(h.owner, t)) StyleHits.away(t, who.position(), KineticMoves.forward(h.owner), .5, .1);
            return true;
        }
        return false;
    }
    /** An empty one, lent: it has one shot in two seconds for them. */
    private static void palm(FarHand h, long now) {
        Vec3 middle = Casts.centre(h.lent);
        for (Projectile shot : Shots.near(h.owner, middle, 9)) {
            Vec3 meets = Shots.meets(shot, middle, 1.6);
            if (meets == null) continue;
            h.readyAt = now + 40;
            h.does(FarHand.Doing.CATCHES, meets, null, 12);
            shot.setDeltaMovement(0, 0, 0); shot.hurtMarked = true;
            KineticMoves.sound(h.owner, meets, SoundEvents.AMETHYST_BLOCK_HIT, .8F, 1.6F);
            if (!(shot instanceof AbstractArrow)) shot.discard();
            return;
        }
    }

    // ---- A bucket
    private static boolean pours(FarHand h) {
        ServerPlayer p = h.owner;
        ServerLevel level = p.serverLevel();
        if (!(h.stack.getItem() instanceof BucketItem bucket)) return false;
        boolean fills = bucket.content == Fluids.EMPTY;
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(POURS)), ClipContext.Block.OUTLINE, fills ? ClipContext.Fluid.SOURCE_ONLY : ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return KineticMoves.refuse(p, "telekinesis.heroesevolved.too_far");
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!p.mayUseItemAt(pos.relative(hit.getDirection()), hit.getDirection(), h.stack) || !WorldMutationPolicy.mayUse(p, level, pos)) return false;
        h.readyAt = h.now() + 12;
        if (fills) {
            if (!(state.getBlock() instanceof BucketPickup pickup)) return KineticMoves.refuse(p, "telekinesis.heroesevolved.nothing_to_fill");
            ItemStack full = pickup.pickupBlock(p, level, pos, state);
            if (full.isEmpty()) return false;
            pickup.getPickupSound(state).ifPresent(s -> KineticMoves.sound(p, hit.getLocation(), s, 1, 1));
            h.does(FarHand.Doing.POURS, hit.getLocation().add(0, .4, 0), null, 14);
            if (h.stack.getCount() > 1) { h.stack.shrink(1); if (!p.getInventory().add(full)) p.drop(full, false); } else refill(h, full);
            return true;
        }
        BlockPos into = state.getBlock() instanceof LiquidBlockContainer c && c.canPlaceLiquid(p, level, pos, state, bucket.content) ? pos : pos.relative(hit.getDirection());
        if (!into.equals(pos) && !WorldMutationPolicy.mayAffect(p, level, into)) return false;
        if (!bucket.emptyContents(p, level, into, hit, h.stack)) return false;
        bucket.checkExtraContent(p, level, h.stack, into);
        h.does(FarHand.Doing.POURS, Vec3.atCenterOf(into).add(0, .5, 0), null, 14);
        refill(h, BucketItem.getEmptySuccessItem(h.stack, p));
        return true;
    }
    private static void refill(FarHand h, ItemStack now) { h.stack = now; FarHands.tell(h.owner); }

    // ---- A bow
    /** One to hold it and one to pull. A full draw a shot, out of their own arrows. */
    private static boolean draws(FarHand h, LivingEntity at) {
        ServerPlayer p = h.owner;
        if (h.now() < h.readyAt) return true;
        ItemStack arrows = p.getProjectile(h.stack);
        if (arrows.isEmpty()) return KineticMoves.refuse(p, "telekinesis.heroesevolved.no_arrows");
        FarHand pulls = FarHands.free(p);
        if (pulls == null) return KineticMoves.refuse(p, "telekinesis.heroesevolved.bow_wants_both");
        h.readyAt = h.now() + DRAW + 5;
        Vec3 aim = at != null ? Casts.centre(at) : TelekinesisService.aim(p, 48);
        h.does(FarHand.Doing.PULLS, aim, at, DRAW + 4);
        pulls.busy(FarHand.Doing.PULLS, aim, at, DRAW + 4);
        KineticMoves.sound(p, h.at, SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), .7F, 1.2F);
        KineticMoves.after(p, DRAW, () -> looses(h, at));
        return true;
    }
    private static void looses(FarHand h, LivingEntity at) {
        ServerPlayer p = h.owner;
        if (h.use() != Uses.BOW) return;
        ItemStack ammo = p.getProjectile(h.stack);
        if (ammo.isEmpty()) return;
        ServerLevel level = p.serverLevel();
        Vec3 aim = at != null && at.isAlive() ? Casts.centre(at) : TelekinesisService.aim(p, 48), way = aim.subtract(h.at);
        double far = way.length();
        // It leads whoever that is, and it lifts for the drop.
        if (at != null) way = way.add(at.getDeltaMovement().multiply(1, 0, 1).scale(far / 3));
        way = way.normalize().add(0, far * .0031, 0);
        AbstractArrow arrow = (ammo.getItem() instanceof ArrowItem a ? a : (ArrowItem) Items.ARROW).createArrow(level, ammo.copyWithCount(1), p, h.stack);
        arrow.setPos(h.at.add(way.scale(.6)));
        arrow.shoot(way.x, way.y, way.z, 3, .4F);
        arrow.setCritArrow(true);
        int used = EnchantmentHelper.processAmmoUse(level, h.stack, ammo, 1);
        if (used == 0 || p.hasInfiniteMaterials()) arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY; else ammo.shrink(used);
        level.addFreshEntity(arrow);
        h.stack.hurtAndBreak(1, level, p, item -> { });
        KineticMoves.sound(p, h.at, SoundEvents.ARROW_SHOOT, 1, 1.1F);
        Fingers.did(p, .03);
        if (h.stack.isEmpty()) FarHands.open(h);
    }

    /** They were flattened, or slapped, or had their ears clapped: no use to anybody for a moment. */
    static void staggers(ServerPlayer p, List<LivingEntity> all, int ticks) { for (LivingEntity t : all) { Flung.reels(p, t, ticks); if (t instanceof Mob m && !Casts.boss(t)) m.getNavigation().stop(); t.addEffect(new MobEffectInstance(MobEffects.CONFUSION, ticks + 30, 0, false, false, false), p); } }
}
