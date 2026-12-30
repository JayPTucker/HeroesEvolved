package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.AbilityRanges;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.meteor.MeteorGrips;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;

/**
 * Telekinesis's five keys, six presses each. They've two more hands, and whatever one's holding, it can use. Nobody ever has to say which
 * hand: Grip finds one that's free, and Shove throws the last thing they took ({@link FarHands}).
 */
public final class KineticMoves {
    /** The keys keep the names they had: Shove is Push's, Clap is Disarm's, Catch is Bullet Stop's and Juggle is the Storm's. */
    public enum Move {
        GRIP("telekinesis_grip"), SHOVE("telekinesis_push"), CLAP("telekinesis_disarm"), CATCH("telekinesis_bullet_stop"), JUGGLE("telekinesis_storm");
        public final String key;
        Move(String key) { this.key = key; }
    }
    /** What each second of a held key costs. */
    static final double USING = 3, LEANING = 5;
    private KineticMoves() {}

    static boolean mine(ServerPlayer p) { return !p.isSpectator() && PowerRules.canAct(p) && TelekinesisService.authorized(p); }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.TELEKINESIS_ID); }
    static int tier(ServerPlayer p) { return Math.max(1, MimicryService.workingTier(p, ModAbilities.TELEKINESIS_ID)); }
    /** Their own arms are in the middle of something. */
    static boolean busy(ServerPlayer p) { return Casts.running(p, Busy.class) != null; }

    // ---- The keys
    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p)) return false;
        if (Fingers.FINGERS.spent(p)) { pose(p, ArmPose.FAR_NOTHING, 14); return refuse(p, "telekinesis.heroesevolved.limp"); }
        if (busy(p)) return false;
        return can(p, move, how(p));
    }
    private static boolean can(ServerPlayer p, Move move, Press how) {
        return switch (move) {
            case GRIP -> switch (how) {
                case TAP -> KineticTravel.boat(p) != null || MeteorGrips.holding(p) || !FarHands.holding(p).isEmpty() || findable(p) || refuse(p, "telekinesis.heroesevolved.nothing_there");
                case AIR -> findable(p) || KineticTravel.reaches(p) || !FarHands.holding(p).isEmpty() || refuse(p, "telekinesis.heroesevolved.nothing_there");
                case SPRINT -> true;
                case SNEAK -> MeteorGrips.holding(p) || !FarHands.holding(p).isEmpty() || !p.getMainHandItem().isEmpty() || KineticSkills.lends(p) || refuse(p, "telekinesis.heroesevolved.nothing_to_put");
                case DODGE -> attacker(p, 7) != null || refuse(p, "telekinesis.heroesevolved.nobody");
            };
            case SHOVE -> how != Press.DODGE || attacker(p, 7) != null || refuse(p, "telekinesis.heroesevolved.nobody");
            case CLAP -> Claps.can(p, how);
            case CATCH -> Caught.can(p, how);
            case JUGGLE -> Juggling.can(p, how);
        };
    }
    static boolean refuse(ServerPlayer p, String why, Object... with) { say(p, why, with); return false; }

    /** Free, before any cooldown: marks the key as down, starts and ends Eight Hands, and presses again on what's already going. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.GRIP && Press.held(p, Move.SHOVE.key) || move == Move.SHOVE && Press.held(p, Move.GRIP.key)) {
            // They can get out of it once it's had its eight seconds: any sooner, and both fists together would do it by accident.
            if (Fingers.FINGERS.surging(p)) return p.getServer().overworld().getGameTime() - Fingers.FINGERS.pool(p).surgeAt >= Fingers.SAFE && Fingers.FINGERS.endSurge(p);
            if (Fingers.FINGERS.ready(p) && mine(p)) return Fingers.FINGERS.surge(p, false);
        }
        if (!mine(p)) return false;
        Press how = how(p);
        return switch (move) {
            case GRIP -> KineticHidden.pulls(p) || how == Press.AIR && KineticTravel.next(p);
            case CLAP -> Claps.again(p);
            case CATCH -> Caught.again(p, how);
            case JUGGLE -> Juggling.again(p, how);
            case SHOVE -> KineticTravel.lets(p);
        };
    }
    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, how(c.player())); }
    /** Sat on one of their own hands, or in a boat with both of them under it, they're as good as standing. */
    static Press how(ServerPlayer p) { Press how = Press.of(p); return how == Press.AIR && (KineticTravel.floats(p) || p.isPassenger()) ? Press.TAP : how; }
    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        FarHands.pair(p);
        boolean cast = switch (move) {
            case GRIP -> grip(p, how);
            case SHOVE -> shove(p, how);
            case CLAP -> Claps.press(p, how);
            case CATCH -> Caught.press(p, how);
            case JUGGLE -> Juggling.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.TELEKINESIS_ID);
        return cast;
    }
    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Grip
    /** What a free hand would close on: a meteor, somebody, something lying about, or what's in a chest they're allowed in. */
    static Entity findEntity(ServerPlayer p) {
        boolean far = KineticSkills.has(p, KineticSkills.LONG_ARM);
        LivingEntity who = Targeting.livingEntityInRange(p, far ? LONG_RANGE : GRIP_RANGE, ClipContext.Fluid.NONE, t -> FarHands.takeable(p, t) && FarHands.on(t) == null);
        if (who != null) return who;
        Vec3 eye = p.getEyePosition(), end = StyleHits.reach(p, eye, p.getLookAngle(), far ? LONG_RANGE : GRIP_RANGE);
        Entity thing = p.serverLevel().getEntities(p, new AABB(eye, end).inflate(1), e -> !(e instanceof LivingEntity) && FarHands.takeable(p, e) && FarHands.on(e) == null
                && e.getBoundingBox().inflate(.5).clip(eye, end).isPresent()).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
        return thing != null ? thing : far ? KineticSkills.remembered(p) : null;
    }
    private static boolean findable(ServerPlayer p) {
        return MeteorGrips.target(p) != null || findEntity(p) != null || KineticHidden.tugs(p) != null || KineticSkills.chest(p) != null
                || heavy(p) != null && refuse(p, "telekinesis.heroesevolved.far_too_heavy", heavy(p).getDisplayName());
    }
    /** What they're looking at that no hand's ever going to lift. */
    private static LivingEntity heavy(ServerPlayer p) { return Targeting.livingEntityInRange(p, GRIP_RANGE, ClipContext.Fluid.NONE, Casts::boss); }
    /** A free hand takes whatever that is. */
    static boolean takes(ServerPlayer p) {
        if (MeteorGrips.target(p) != null && FarHands.free(p) != null && MeteorGrips.take(p)) return true;
        if (KineticHidden.tug(p)) return true;
        Entity e = findEntity(p);
        if (e == null) {
            BlockPos chest = KineticSkills.chest(p);
            return chest != null && KineticSkills.lightFingers(p, chest);
        }
        FarHand h = FarHands.take(p, e, false);
        if (h == null) return false;
        pose(p, h.with != null ? ArmPose.FAR_BOTH : ArmPose.FAR_TAKE, 16);
        return true;
    }
    private static boolean grip(ServerPlayer p, Press how) {
        if (MeteorGrips.holding(p)) return how == Press.SNEAK ? MeteorGrips.release(p) : MeteorGrips.fling(p);
        if (KineticTravel.boat(p) != null && how != Press.SNEAK) return KineticTravel.sitsDown(p);
        switch (how) {
            case AIR -> { if (!canTake(p) && KineticTravel.reaches(p)) return KineticTravel.grips(p); return tapped(p); }
            case TAP -> { return tapped(p); }
            case SPRINT -> { if (FarHands.free(p) == null) return refuse(p, "telekinesis.heroesevolved.full"); pose(p, ArmPose.FAR_PASSING, 18); go(new Passing(p)); }
            case SNEAK -> { return puts(p); }
            case DODGE -> {
                // It's got hold of the arm that swung.
                LivingEntity t = attacker(p, 7);
                if (t == null) return false;
                pose(p, ArmPose.FAR_ARM, 14);
                if (Casts.boss(t) || !FarHands.takeable(p, t) || FarHands.wriggled(p, t) || FarHands.free(p) == null) {
                    Flung.reels(p, t, 40);
                    show(p, Piece.KINETIC_WRIST, Casts.centre(t), p.getEyePosition(), t.getBbHeight(), t);
                } else if (FarHands.take(p, t, false) == null) return false;
                StyleHits.hurt(p, t, 2 + tier(p) * .4F);
                show(p, Piece.KINETIC_WRIST, Casts.centre(t), p.getEyePosition(), t.getBbHeight(), t);
                sound(p, t.position(), SoundEvents.PLAYER_ATTACK_WEAK, 1, .7F);
            }
        }
        return true;
    }
    private static boolean canTake(ServerPlayer p) { return FarHands.free(p) != null && (MeteorGrips.target(p) != null || findEntity(p) != null); }
    /** With nothing out there it takes, at once. With something already in a hand it waits to see: let go, it takes; held, it uses. */
    private static boolean tapped(ServerPlayer p) {
        boolean has = !FarHands.holding(p).isEmpty(), held = Press.held(p, Move.GRIP.key);
        if (!has) { if (!takes(p)) return false; if (held) go(new Using(p, true)); return true; }
        if (held) { go(new Using(p, false)); return true; }
        return once(p);
    }
    private static boolean once(ServerPlayer p) {
        if (FarHands.free(p) != null && (canTake(p) || KineticHidden.tugs(p) != null || KineticSkills.chest(p) != null)) return takes(p);
        return uses(p, true) || refuse(p, "telekinesis.heroesevolved.full");
    }
    /** Every hand that has something, with it. */
    static boolean uses(ServerPlayer p, boolean first) {
        LivingEntity at = Targeting.livingEntityInRange(p, USES, ClipContext.Fluid.NONE, t -> Casts.foe(p, t) && FarHands.on(t) == null);
        if (at == null) at = StyleHits.aimed(p, USES, 1.6);
        if (at != null && FarHands.on(at) != null) at = null;
        boolean any = false;
        for (FarHand h : FarHands.holding(p)) if (h.now() >= h.freeAt) any |= Wields.use(h, first, at);
        if (any && first) pose(p, ArmPose.FAR_USE, 16);
        return any;
    }
    /** Grip, held: whatever's in their hands, at whoever they're looking at. */
    static final class Using extends Out {
        final boolean took; boolean using;
        Using(ServerPlayer p, boolean took) { super(p); this.took = took; }
        @Override protected boolean tick() {
            if (!held(Move.GRIP)) {
                for (FarHand h : FarHands.holding(p)) { BusyHands.rests(h); if (h.doing == FarHand.Doing.GOES) h.does(FarHand.Doing.WAITS, null, null, 0); }
                if (!took && !using) once(p);
                return false;
            }
            if (age < Press.HOLD || FarHands.holding(p).isEmpty()) return age < 400;
            uses(p, !using);
            using = true;
            if (age % 8 == 0) pose(p, ArmPose.FAR_USE, 14);
            return age % 10 != 0 || OverexertionService.drain(p, USING * .5);
        }
    }
    /** Whatever they run past hasn't got what it was holding any more. */
    static final class Passing extends Out {
        static final int LASTS = 18;
        final Set<UUID> had = new HashSet<>();
        Passing(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), 3.2)) {
                if (!had.add(t.getUUID())) continue;
                if (lifts(p, t)) return FarHands.free(p) != null && age < LASTS;
            }
            return age < LASTS;
        }
    }
    /** Has the weapon off them. Never out of a player's hands: with one of those it only knocks their aim off. */
    static boolean lifts(ServerPlayer p, LivingEntity t) {
        Vec3 at = t.getEyePosition().subtract(0, .3, 0);
        if (t instanceof ServerPlayer q) {
            q.stopUsingItem();
            if (!q.getMainHandItem().isEmpty()) q.getCooldowns().addCooldown(q.getMainHandItem().getItem(), 20);
            show(p, Piece.KINETIC_WRIST, Casts.centre(t), p.getEyePosition(), t.getBbHeight(), t);
            return true;
        }
        if (!(t instanceof Mob mob) || mob.getMainHandItem().isEmpty()) return false;
        ItemStack had = mob.getMainHandItem().copy();
        mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        FarHand h = FarHands.free(p);
        if (h != null) FarHands.give(p, h, had, at);
        else { ItemEntity item = new ItemEntity(p.serverLevel(), at.x, at.y, at.z, had); item.setPickUpDelay(10); p.serverLevel().addFreshEntity(item); }
        show(p, Piece.KINETIC_WRIST, Casts.centre(t), p.getEyePosition(), t.getBbHeight(), t);
        sound(p, at, SoundEvents.ARMOR_EQUIP_CHAIN.value(), .8F, 1.6F);
        return true;
    }
    /** Down, gently, exactly there. With nothing out there, it's what's in their own hand that goes. */
    private static boolean puts(ServerPlayer p) {
        if (KineticSkills.lends(p)) return KineticSkills.lend(p);
        FarHand h = FarHands.last(p);
        if (h == null) {
            ItemStack own = p.getMainHandItem();
            FarHand free = FarHands.free(p);
            if (own.isEmpty()) return refuse(p, "telekinesis.heroesevolved.nothing_to_put");
            if (free == null) return refuse(p, "telekinesis.heroesevolved.full");
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            FarHands.give(p, free, own, hand(p));
            pose(p, ArmPose.FAR_OFFER, 16);
            return true;
        }
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(GRIP_RANGE)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        pose(p, ArmPose.FAR_PUT, 16);
        if (h.body != null) {
            Entity e = h.body;
            Vec3 feet = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(hit.getDirection().getAxis().isHorizontal() ? e.getBbWidth() * .5 + .05 : .02)) : e.position();
            FarHands.open(h);
            Vec3 reached = FarHands.swept(e, feet.subtract(e.position()));
            if (hit.getType() == HitResult.Type.BLOCK && reached.distanceToSqr(feet) < .3) TelekinesisService.teleport(e, reached);
            TelekinesisService.gently(p, e);
            show(p, Piece.KINETIC_CUSHION, e.position(), e.position().add(0, 1, 0), handScale(e.getBbWidth(), e.getBbHeight()), e);
            return true;
        }
        Vec3 there = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : eye.add(p.getLookAngle().scale(4));
        if (hit.getType() == HitResult.Type.BLOCK && h.stack.getItem() instanceof BlockItem block && sets(p, h, block, hit)) return true;
        // Not a thing that stands up by itself: it's laid down there.
        h.at = there.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.25));
        show(p, Piece.KINETIC_FINGER, there, hand(p), 1, null);
        FarHands.drop(h, Vec3.ZERO, 20);
        return true;
    }
    /** One of what's in that hand, there, as if they'd walked over and put it down. */
    private static boolean sets(ServerPlayer p, FarHand h, BlockItem block, BlockHitResult hit) {
        BlockPlaceContext at = new BlockPlaceContext(p.serverLevel(), p, InteractionHand.MAIN_HAND, h.stack, hit);
        if (!at.canPlace() || !p.mayUseItemAt(at.getClickedPos(), hit.getDirection(), h.stack) || !WorldMutationPolicy.mayUse(p, p.serverLevel(), hit.getBlockPos())) return false;
        Vec3 there = Vec3.atCenterOf(at.getClickedPos());
        if (!block.place(at).consumesAction()) return false;
        show(p, Piece.KINETIC_FINGER, there, hand(p), 1, null);
        h.does(FarHand.Doing.SWINGS, there, null, 12);
        if (h.stack.isEmpty()) FarHands.open(h);
        return true;
    }

    // ---- Shove
    private static boolean shove(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> {
                FarHand h = FarHands.last(p);
                if (h != null) throwIt(p, h); else if (!palm(p)) return false;
                if (Press.held(p, Move.SHOVE.key)) go(KineticTravel.floats(p) ? new KineticTravel.LetsDown(p) : new Leans(p));
            }
            case AIR -> { return KineticTravel.jumps(p); }
            case SPRINT -> { if (FarHands.borrow(p, PLOUGHS) == null) return false; pose(p, ArmPose.FAR_PLOUGH, PLOUGHS + 4); go(new Ploughs(p)); }
            case SNEAK -> { return finger(p); }
            case DODGE -> {
                LivingEntity t = attacker(p, 7);
                if (t == null || FarHands.borrow(p, 12) == null) return false;
                pose(p, ArmPose.FAR_SLAP_ASIDE, 14);
                Vec3 side = StyleHits.right(forward(p)).scale(t.position().subtract(p.position()).dot(StyleHits.right(forward(p))) >= 0 ? 1 : -1);
                show(p, Piece.KINETIC_SLAP, Casts.centre(t), Casts.centre(t).add(side), 1.5, null);
                sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .8F);
                Casts.hurt(p, t, 4 + tier(p));
                if (t.isAlive() && !Casts.boss(t)) Flung.body(p, t, side.scale(1.3).add(forward(p).scale(.25)).add(0, .3, 0), 3 + tier(p) * .5F);
                for (Projectile shot : Shots.near(p, p.getEyePosition(), 6)) { Shots.turn(shot, side.add(0, .3, 0), p); }
            }
        }
        return true;
    }
    /** The last thing they took goes where they're looking, harder if they've just been swinging it. */
    static void throwIt(ServerPlayer p, FarHand h) {
        Vec3 from = h.at, aim = TelekinesisService.aimAt(p, 48, h.body), way = aim.subtract(from);
        way = way.lengthSqr() < .01 ? p.getLookAngle() : way.normalize();
        double whip = Math.min(MAX_WHIP, h.fastest()), far = aim.distanceTo(from);
        show(p, Piece.KINETIC_THROW, from, from.add(way.scale(6)), h.body == null ? .6 : handScale(h.body.getBbWidth(), h.body.getBbHeight()), h.body);
        pose(p, h.with != null || h.body != null && Uses.weight(h.body) > 1.5 ? ArmPose.FAR_HEAVE : ArmPose.FAR_THROW, 16);
        sound(p, from, SoundEvents.WIND_CHARGE_BURST.value(), .9F, .65F - (float) whip * .05F);
        Fingers.did(p, .05);
        if (h.body instanceof LivingEntity t) {
            float damage = 4 + tier(p) + (float) whip * 1.5F + Wields.hammer(p, Uses.weight(t));
            FarHands.open(h);
            if (KineticPartners.hammer(p, t, way)) return;
            if (Allies.allied(p, t)) { TelekinesisService.setVelocity(t, way.scale(1.35).add(0, .25, 0)); t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false)); return; }
            // The heavier they are, the less far they go.
            double speed = (THROW_SPEED + WHIP_BONUS * whip) / (1 + Math.max(0, Uses.weight(t) - 1.5) * .12);
            Flung.body(p, t, way.scale(speed).add(0, .12, 0), damage);
            return;
        }
        if (h.body != null) {
            Entity e = h.body;
            float damage = e instanceof net.minecraft.world.entity.item.PrimedTnt ? 0 : 6 + tier(p) + (float) whip + Wields.hammer(p, Uses.weight(e));
            FarHands.open(h);
            Flung.thing(p, e, way.scale(2 + WHIP_BONUS * whip).add(0, .1 + far * .004, 0), damage);
            return;
        }
        if (h.use() == Uses.POTION) {
            Flung.bottle(p, from, h.stack, way.scale(1.7).add(0, .06 + far * .006, 0));
            h.stack.shrink(1);
            if (h.stack.isEmpty()) FarHands.open(h);
            return;
        }
        double weight = Uses.weight(h.stack);
        float damage = Math.max(h.use() == Uses.WEAPON || h.use() == Uses.TOOL ? Uses.hits(h.stack) * 1.25F + tier(p) * .4F : 0, 2 + tier(p) * .5F + (float) Math.min(4, weight) * 1.2F) + Wields.hammer(p, weight);
        Vec3 velocity = way.scale(2.3).add(0, .06 + far * .004, 0);
        if (h.stack.getCount() > 1) {
            // A handful of stones goes one at a time.
            ItemEntity one = new ItemEntity(p.serverLevel(), from.x, from.y - .12, from.z, h.stack.split(1));
            one.setPickUpDelay(20);
            p.serverLevel().addFreshEntity(one);
            h.does(FarHand.Doing.LETS_GO, from, null, 6);
            Flung.thing(p, one, velocity, damage);
        } else Flung.thing(p, FarHands.drop(h, velocity, 20), velocity, damage);
        if (weight >= .9) sound(p, from, SoundEvents.TRIDENT_THROW.value(), .8F, 1.2F);
    }
    /** An open palm. Everybody in front of it's hit as it gets to them, so the drawing and the blow agree. */
    static boolean palm(ServerPlayer p) {
        if (FarHands.borrow(p, 12) == null) return false;
        palm(p, tier(p));
        return true;
    }
    static void palm(ServerPlayer p, int tier) {
        Vec3 eye = p.getEyePosition(), way = p.getLookAngle();
        double range = AbilityRanges.ranged(SHOVE_BASE_RANGE);
        Vec3 end = StyleHits.reach(p, eye, way, range);
        double reach = end.distanceTo(eye);
        for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(range), Entity::isAlive).stream().limit(64).toList()) {
            Vec3 middle = e.getBoundingBox().getCenter(), to = middle.subtract(eye);
            double far = to.length();
            if (far < .1 || far > reach + .5 || to.scale(1 / far).dot(way) < Math.cos(Math.toRadians(SHOVE_HALF_ANGLE)) || !StyleHits.exposed(p, eye, middle) || FarHands.on(e) != null) continue;
            boolean foe = e instanceof LivingEntity t && Casts.foe(p, t), shot = e instanceof Projectile s && Shots.hostile(p, s);
            if (!foe && !shot && !TelekinesisService.loose(e)) continue;
            double less = 1 - .45 * Math.min(1, far / range);
            after(p, shoveArrival(far, reach), () -> {
                if (!e.isAlive() || e.level() != p.level()) return;
                Vec3 v = way.scale((1.5 + tier * .17) * less).add(0, .22, 0);
                if (e instanceof LivingEntity t) {
                    if (!Casts.foe(p, t)) return;
                    StyleHits.hurt(p, t, 2 + tier * .25F);
                    if (!t.isAlive()) return;
                    if (Casts.boss(t)) StyleHits.shove(t, v.scale(.3)); else Flung.body(p, t, v, 3 + tier);
                } else { if (e instanceof Projectile s) s.setOwner(p); TelekinesisService.setVelocity(e, v); }
                Flung.impact(p.serverLevel(), e.getBoundingBox().getCenter().subtract(way.scale(e.getBbWidth() * .5)), way.reverse(), Math.max(.6, e.getBbWidth()));
            });
        }
        show(p, Piece.KINETIC_SHOVE, hand(p), end, reach, null);
        pose(p, ArmPose.FAR_PALM, 14);
        sound(p, p.position(), SoundEvents.WIND_CHARGE_BURST.value(), .8F, .85F);
        sound(p, p.position(), SoundEvents.ILLUSIONER_CAST_SPELL, .35F, 1.6F);
        Fingers.did(p, .04);
    }
    /** It goes on pushing for as long as they lean on it, and against a wall there's nowhere to go. */
    static final class Leans extends Out {
        Leans(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (!held(Move.SHOVE)) return false;
            if (age < Press.HOLD) return true;
            if (age == Press.HOLD && KineticPartners.rolls(p)) return false;
            FarHand h = FarHands.free(p);
            if (age == Press.HOLD && h == null) return refuse(p, "telekinesis.heroesevolved.full");
            if (age % LEAN_EVERY != Press.HOLD % LEAN_EVERY) return true;
            for (FarHand o : FarHands.of(p)) if (o.empty() && o.doing == FarHand.Doing.AWAY || o == h) { o.busy(FarHand.Doing.AWAY, null, null, LEAN_EVERY + 1); break; }
            Vec3 way = p.getLookAngle(), eye = p.getEyePosition(), end = StyleHits.reach(p, eye, way, LEANS);
            show(p, Piece.KINETIC_LEAN, hand(p), end, end.distanceTo(eye), p);
            pose(p, ArmPose.FAR_LEAN, 12);
            if (age % 15 == 7) sound(p, p.position(), SoundEvents.BREEZE_SLIDE, .7F, .6F);
            for (LivingEntity t : StyleHits.foes(p, eye, LEANS)) {
                Vec3 to = Casts.centre(t).subtract(eye);
                if (to.normalize().dot(way) < .8 || !StyleHits.exposed(p, eye, Casts.centre(t)) || FarHands.on(t) != null) continue;
                if (!Casts.boss(t)) TelekinesisService.setVelocity(t, way.multiply(1, .4, 1).scale(.62 * (1 - to.length() / (LEANS * 1.6))).add(0, t.onGround() ? .04 : 0, 0));
                if (t.horizontalCollision && age % 10 == 7) { StyleHits.hurt(p, t, 1.5F + tier(p) * .3F); Flung.impact(level, Casts.centre(t).add(way.scale(t.getBbWidth() * .5)), way.reverse(), 1); }
            }
            return age < 200 && OverexertionService.drain(p, LEANING * LEAN_EVERY / 20);
        }
    }
    /** A palm goes ahead of them as they run, and people get out of the way. */
    static final class Ploughs extends Out {
        final Set<UUID> had = new HashSet<>();
        Ploughs(ServerPlayer p) { super(p); }
        @Override protected void open() { show(p, Piece.KINETIC_PLOUGH, p.position(), p.position().add(forward(p)), 1, p); sound(p, p.position(), SoundEvents.BREEZE_SLIDE, 1, .9F); }
        @Override protected boolean tick() {
            Vec3 way = forward(p), at = p.position().add(way.scale(1.8)).add(0, 1, 0);
            for (LivingEntity t : StyleHits.foes(p, at, 1.9)) {
                if (!had.add(t.getUUID())) continue;
                Vec3 side = StyleHits.right(way);
                side = side.scale(t.position().subtract(p.position()).dot(side) >= 0 ? 1 : -1);
                StyleHits.hurt(p, t, 2.5F + tier(p) * .5F);
                if (t.isAlive() && !Casts.boss(t)) Flung.body(p, t, side.scale(.95).add(way.scale(.35)).add(0, .3, 0), 2 + tier(p) * .5F);
                Flung.impact(level, Casts.centre(t), side, 1);
                sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, 1);
            }
            for (Projectile shot : Shots.near(p, at, 2.5)) Shots.turn(shot, StyleHits.right(way).add(0, .4, 0), p);
            return age < PLOUGHS && (p.isSprinting() || age < 8 || p.getDeltaMovement().horizontalDistanceSqr() > .01);
        }
    }

    // ---- One finger
    private static boolean finger(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        LivingEntity who = Targeting.livingEntityInRange(p, FINGER, ClipContext.Fluid.NONE, t -> !t.isInvisible());
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(FINGER)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        Vec3 end = hit.getLocation();
        ItemEntity item = p.serverLevel().getEntitiesOfClass(ItemEntity.class, new AABB(eye, end).inflate(.75), i -> i.isAlive() && !i.hasPickUpDelay() && i.getBoundingBox().inflate(.6).clip(eye, end).isPresent())
                .stream().min(Comparator.comparingDouble(i -> i.distanceToSqr(p))).orElse(null);
        if (who == null && item == null && !(hit.getType() == HitResult.Type.BLOCK && control(p, hit.getBlockPos()))) return refuse(p, "telekinesis.heroesevolved.nothing_there");
        if (FarHands.borrow(p, 12) == null) return false;
        pose(p, ArmPose.FAR_FINGER, 14);
        if (item != null && (who == null || item.distanceToSqr(p) < who.distanceToSqr(p))) {
            show(p, Piece.KINETIC_FINGER, item.position().add(0, .2, 0), hand(p), 2, item);
            go(new Beckons(p, item));
            sound(p, item.position(), SoundEvents.ITEM_PICKUP, .6F, 1.4F);
            return true;
        }
        if (who != null) {
            show(p, Piece.KINETIC_FINGER, who.getEyePosition(), hand(p), 3, who);
            if (KineticHidden.goodDog(p, who)) return true;
            sound(p, who.position(), SoundEvents.WOOL_HIT, 1, 1.5F);
            if (Casts.foe(p, who)) {
                // A tap on the shoulder. It has to look.
                StyleHits.hurt(p, who, 1);
                if (who instanceof Mob m && !Casts.boss(m)) { m.setTarget(null); m.getNavigation().stop(); m.setYRot(m.getYRot() + 180); m.setYHeadRot(m.getYRot()); m.setYBodyRot(m.getYRot()); com.jayptucker.heroesevolved.newpower.Captives.hold(p, m, com.jayptucker.heroesevolved.newpower.Captives.How.BLIND, 24); }
            }
            return true;
        }
        BlockPos pos = hit.getBlockPos();
        if (!WorldMutationPolicy.mayUse(p, p.serverLevel(), pos)) return false;
        p.level().getBlockState(pos).useWithoutItem(p.level(), p, hit);
        show(p, Piece.KINETIC_FINGER, hit.getLocation(), hand(p), 1, null);
        return true;
    }
    /** Something you'd work with a finger. Only a look: nobody's asked if it's allowed till it's done. */
    private static boolean control(ServerPlayer p, BlockPos pos) {
        if (!p.level().mayInteract(p, pos) || !p.level().getWorldBorder().isWithinBounds(pos)) return false;
        Block b = p.level().getBlockState(pos).getBlock();
        return b instanceof LeverBlock || b instanceof ButtonBlock || b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock || b instanceof BellBlock;
    }
    /** Come here. */
    static final class Beckons extends Out {
        final ItemEntity item;
        Beckons(ServerPlayer p, ItemEntity item) { super(p); this.item = item; }
        @Override protected boolean tick() {
            if (!item.isAlive() || item.level() != level || FarHands.on(item) != null) return false;
            Vec3 to = p.position().add(0, .8, 0).subtract(item.position()), by = to.normalize().scale(Math.min(.9, to.length()));
            TelekinesisService.setVelocity(item, StyleHits.exposed(p, item.position().add(0, .1, 0), item.position().add(by).add(0, .1, 0)) ? by : by.add(0, .4, 0));
            return age < 100 && to.length() > .8;
        }
    }

    // ---- Shared by the moves
    /** Something of theirs that goes on whatever else they do. */
    abstract static class Out extends Casts.Cast {
        Out(ServerPlayer p) { super(p, ModAbilities.TELEKINESIS_ID); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean allowed() { return mine(p); }
        /** What it does the moment it begins. */
        protected void open() {}
        final boolean held(Move move) { return Press.held(p, move.key); }
    }
    /** Has both their own arms, so only one at a time. It stops if they're stopped. */
    abstract static class Busy extends Out {
        Busy(ServerPlayer p) { super(p); }
        @Override protected boolean loose() { return false; }
    }
    static <T extends Out> T go(T cast) { Casts.start(cast); cast.open(); return cast; }
    private static final class Later extends Out {
        final int at; final Runnable what;
        Later(ServerPlayer p, int at, Runnable what) { super(p); this.at = at; this.what = what; }
        @Override protected boolean tick() { if (age < at) return true; what.run(); return false; }
    }
    static void after(ServerPlayer p, int ticks, Runnable what) { if (ticks <= 0) what.run(); else Casts.start(new Later(p, ticks, what)); }

    // ---- Who
    /** A friend they're looking at, or a stranger who's crouching to say yes. */
    static LivingEntity friend(ServerPlayer p, double range) {
        return Targeting.livingEntityInRange(p, range, ClipContext.Fluid.NONE, t -> t != p && (Allies.allied(p, t) || t instanceof ServerPlayer q && q.isShiftKeyDown()));
    }
    static LivingEntity aimed(ServerPlayer p, double range) {
        LivingEntity t = Targeting.livingEntityInRange(p, range, ClipContext.Fluid.NONE, o -> Casts.foe(p, o));
        return t != null ? t : StyleHits.aimed(p, range, .9);
    }
    /** Whoever swung at them just now, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.isAlive() && foe.level() == p.level() && foe.distanceToSqr(p) <= reach * reach) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        return foe != null ? foe : StyleHits.foes(p, p.position().add(0, .9, 0), reach).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }

    // ---- Small things
    /** Just ahead of the casting hand, where a hand of theirs that isn't there sets off from. */
    static Vec3 hand(ServerPlayer p) { return p.getEyePosition().add(p.getLookAngle().scale(.35)).add(0, -.25, 0); }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    /** A piece starts from the visible hand of whoever's named in it. */
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity on) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, on, 0, p.getId()); }
    /** The first time, before there are any to send: one of them under {@code held}, for as long as that; or, with nobody else in it, the two of them waking. */
    public static void holds(ServerLevel level, LivingEntity by, Entity held, int ticks) { SetPiecePayload.sendSeeded(level, Piece.KINETIC_WAKE, held.position(), held.position().add(0, 1, 0), ticks / 10F, held, 0, by.getId()); }
    /** And one flat against whoever that is, who's already going. */
    public static void shoves(ServerLevel level, LivingEntity by, LivingEntity who) {
        Vec3 from = by.position().add(0, 1.3, 0), to = Casts.centre(who);
        SetPiecePayload.sendSeeded(level, Piece.KINETIC_SHOVE, from, to, (float) from.distanceTo(to), null, 0, by.getId());
    }
    static void say(ServerPlayer p, String key, Object... with) { PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static Vec3 forward(ServerPlayer p) { return Vec3.directionFromRotation(0, p.getYRot()); }
    /** Theirs again, however fast they're going. */
    static void push(ServerPlayer p, Vec3 velocity) { StyleMotion.push(p, velocity); StyleMotion.cushion(p, 40); }
    static List<LivingEntity> enemies(ServerPlayer p, Vec3 at, double r) { return StyleHits.foes(p, at, r).stream().sorted(Comparator.comparingDouble(t -> t.position().distanceToSqr(at))).toList(); }
}
