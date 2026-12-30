package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;
import static com.jayptucker.heroesevolved.telekinesis.KineticMoves.*;

/**
 * Telekinesis's tree. Every node is something two more hands could do. Three branches:
 * <ul>
 *   <li><b>Collision</b> (things against things): Flick, Carom, Round Up, how a throw, a clap and a juggle turn out (Bowling or On a String,
 *   Thunderclap or Round of Applause, Hot Potato or Plate Spinner), Skyfall, Spike, Anything's a Hammer.</li>
 *   <li><b>Fine Hands</b> (small, and a long way off): Light Fingers, Pin, Pickpocket, Long Arm or White Knuckles, Hold That, Busy Hands,
 *   Hands Up, Lend a Hand.</li>
 *   <li><b>Levitation</b> (them, and their friends): Soft Landing, Vector Step, Still Air, Up You Get, Catch Me, Butterfingers or With
 *   Interest, Weightless, Look, No Hands.</li>
 * </ul>
 * Nodes that were there before keep their ids, so purchases carry over (Spike is still {@code iron_rain}, Long Arm {@code long_reach}).
 */
public final class KineticSkills {
    private static final String P = "telekinesis_";
    public static final String FLICK = P + "flick", CAROM = P + "1_2", ROUND_UP = P + "1_1", BOWLING = P + "1_0", ON_A_STRING = P + "on_a_string",
            THUNDERCLAP = P + "thunderclap", APPLAUSE = P + "round_of_applause", SKYFALL = P + "skyfall", HOT_POTATO = P + "hot_potato",
            PLATE_SPINNER = P + "plate_spinner", SPIKE = P + "iron_rain", HAMMER = P + "anythings_a_hammer",
            LIGHT_FINGERS = P + "retrieve", PIN = P + "0_1", PICKPOCKET = P + "pickpocket", LONG_ARM = P + "long_reach", WHITE_KNUCKLES = P + "white_knuckles",
            HOLD_THAT = P + "hold_that", BUSY_HANDS = P + "busy_hands", HANDS_UP = P + "hands_up", LEND_A_HAND = P + "lend_a_hand",
            SOFT_LANDING = P + "0_0", STEP = P + "2_1", STILL_AIR = P + "bastion", UP_YOU_GET = P + "up_you_get", CATCH_ME = P + "catch_me",
            BUTTERFINGERS = P + "butterfingers", WITH_INTEREST = P + "with_interest", WEIGHTLESS = P + "weightless", LOOK_NO_HANDS = P + "look_no_hands";
    /** What a skill's third rank adds, by the ids those had: two more on the Pin, the knot held twice as long, and friends who can steer. */
    public static final String TOGETHER = P + "0_2", FIVE_AT_ONCE = P + "five_fragments", RAISE_THE_PARTY = P + "wider_bubble";
    private static final double ROUND_UP_RANGE = 24, STEP_WINDOW = 60;
    private static final ResourceLocation WEIGHT = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "telekinesis_weight");
    private static final Map<UUID, long[]> STEPS = new HashMap<>();
    private static final Map<UUID, Map<Entity, Long>> SEEN = new HashMap<>();
    private KineticSkills() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }

    /** What a tree node's key does. */
    public static AbilityAction action(SkillCatalog.Node n) {
        String what = n.id();
        return SimpleAction.builder(n.id(), n.level()).cost(n::energy, n::cooldown)
                .canUse(c -> canUse(c, what)).activate(c -> activate(c, what)).followUp(c -> followUp(c, what)).build();
    }
    public static boolean canUse(AbilityUseContext c, String what) { return canUse(c.player(), what); }
    public static boolean canUse(ServerPlayer p, String what) {
        if (!mine(p) || !has(p, what)) return false;
        if (Fingers.FINGERS.spent(p)) return refuse(p, "telekinesis.heroesevolved.limp");
        if (busy(p)) return false;
        int wants = switch (what) { case ROUND_UP, PICKPOCKET, WEIGHTLESS -> 2; case HOLD_THAT, SPIKE -> 0; default -> 1; };
        if (FarHands.freeHands(p) < wants) return refuse(p, wants == 2 ? "telekinesis.heroesevolved.both_free" : "telekinesis.heroesevolved.full");
        return switch (what) {
            case FLICK -> foe(p, FLICK_BASE_RANGE * 2, true) != null || refuse(p, "telekinesis.heroesevolved.nobody");
            case PIN -> foe(p, PIN_BASE_RANGE * 2, false) != null || refuse(p, "telekinesis.heroesevolved.nobody");
            case SKYFALL -> Casts.running(p, Falls.class) == null && foe(p, SKYFALL_BASE_RANGE * 2, true) != null || refuse(p, "telekinesis.heroesevolved.nobody");
            case SPIKE -> !offTheGround(p).isEmpty() || refuse(p, "telekinesis.heroesevolved.nobody_up");
            case PICKPOCKET -> { LivingEntity t = foe(p, 16, false); yield t != null && !(t.getMainHandItem().isEmpty() && t.getOffhandItem().isEmpty()) || refuse(p, "telekinesis.heroesevolved.empty_handed"); }
            case HOLD_THAT -> FarHands.last(p) != null || refuse(p, "telekinesis.heroesevolved.nothing_to_put");
            case HANDS_UP -> !enemies(p, p.position(), KineticGeometry.HANDS_UP).isEmpty() || refuse(p, "telekinesis.heroesevolved.nobody");
            case STEP -> !p.isInWaterOrBubble() && !p.isPassenger() && !p.isFallFlying();
            case CATCH_ME -> friend(p) != null || refuse(p, "telekinesis.heroesevolved.no_friend");
            case ROUND_UP, UP_YOU_GET, WEIGHTLESS -> true;
            default -> false;
        };
    }
    public static boolean activate(AbilityUseContext c, String what) { return activate(c.player(), what, c.modifierHeld()); }
    public static boolean activate(ServerPlayer p, String what, boolean shift) {
        if (!canUse(p, what)) return false;
        boolean done = switch (what) {
            case FLICK -> flick(p);
            case PIN -> pin(p, shift);
            case ROUND_UP -> { FarHands.borrow(p, 2, GATHERS); go(new RoundsUp(p, aimPoint(p, ROUND_UP_RANGE))); yield true; }
            case SKYFALL -> skyfall(p);
            case SPIKE -> spike(p);
            case PICKPOCKET -> pickpocket(p);
            case HOLD_THAT -> holdThat(p);
            case HANDS_UP -> handsUp(p);
            case STEP -> { boolean went = KineticTravel.step(p, shift); if (went) STEPS.put(p.getUUID(), new long[]{p.serverLevel().getGameTime(), FarHands.room(p) - 1}); yield went; }
            case UP_YOU_GET -> upYouGet(p);
            case CATCH_ME -> catchMe(p);
            case WEIGHTLESS -> weightless(p);
            default -> false;
        };
        if (done) { MasteryService.markPowerUse(p, ModAbilities.TELEKINESIS_ID); Fingers.did(p, .08); }
        return done;
    }
    /** Free second presses: the knot's thrown up, and the other hand throws them on. */
    public static boolean followUp(AbilityUseContext c, String what) {
        ServerPlayer p = c.player();
        if (!mine(p)) return false;
        if (what.equals(ROUND_UP)) { RoundsUp r = Casts.running(p, RoundsUp.class); if (r == null || r.age < 4) return false; r.tosses(); r.stop(); return true; }
        if (!what.equals(STEP) || !Press.airborne(p) || !has(p, STEP)) return false;
        long[] left = STEPS.get(p.getUUID());
        if (left == null || left[1] <= 0 || p.serverLevel().getGameTime() - left[0] > STEP_WINDOW || FarHands.freeHands(p) < 1) return false;
        if (!KineticTravel.step(p, c.modifierHeld())) return false;
        left[1]--; left[0] = p.serverLevel().getGameTime();
        return true;
    }

    private static LivingEntity foe(ServerPlayer p, double range, boolean bosses) {
        return Targeting.livingEntityInRange(p, range, ClipContext.Fluid.NONE, t -> Casts.foe(p, t) && (bosses || !Casts.boss(t)) && !TelekinesisService.isHeld(t));
    }
    static Vec3 aimPoint(ServerPlayer p, double range) {
        LivingEntity t = Targeting.livingEntityInRange(p, range, ClipContext.Fluid.NONE, o -> Casts.foe(p, o));
        return t != null ? Casts.centre(t) : StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), range);
    }
    /** One of the tree's has them already. */
    static boolean holds(Entity e) {
        for (Pins pin : Casts.all(Pins.class)) if (pin.target == e || pin.carried.contains(e)) return true;
        for (Falls f : Casts.all(Falls.class)) if (f.target == e) return true;
        for (Thrown t : Casts.all(Thrown.class)) if (t.friend == e) return true;
        return false;
    }

    // ---- Flick
    /** One finger, cocked against a thumb that isn't there. */
    private static boolean flick(ServerPlayer p) {
        LivingEntity t = foe(p, FLICK_BASE_RANGE * 2, true);
        if (t == null || FarHands.borrow(p, 10) == null) return false;
        Vec3 eye = p.getEyePosition(), at = t.getBoundingBox().clip(eye, eye.add(p.getLookAngle().scale(FLICK_BASE_RANGE * 2 + 2))).orElse(Casts.centre(t));
        boolean head = at.y - t.getY() >= t.getBbHeight() * FLICK_HEAD_SHARE;
        int there = flickTravel(eye.distanceTo(at));
        pose(p, ArmPose.FAR_ONE_FINGER, 14);
        show(p, Piece.KINETIC_FLICK, hand(p), at, there, null);
        sound(p, p.position(), SoundEvents.CROSSBOW_SHOOT, .5F, 1.8F);
        after(p, there, () -> {
            if (!t.isAlive() || t.level() != p.level()) return;
            Vec3 way = Casts.centre(t).subtract(eye).normalize();
            StyleHits.hurt(p, t, (FLICK_DAMAGE + tier(p)) * (head ? FLICK_HEAD : 1));
            if (t.isAlive() && !Casts.boss(t)) Flung.body(p, t, way.scale(FLICK_PUSH).add(0, .25, 0), 3 + tier(p) * .5F);
            if (head) Flung.reels(p, t, FLICK_DAZE);
            Flung.impact(p.serverLevel(), Casts.centre(t).subtract(way.scale(t.getBbWidth() * .5)), way.reverse(), head ? 1.6 : 1);
            sound(p, t.position(), head ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, 1.3F);
        });
        return true;
    }

    // ---- Pin
    private static boolean pin(ServerPlayer p, boolean down) {
        LivingEntity t = foe(p, PIN_BASE_RANGE * 2, false);
        FarHand h = t == null ? null : FarHands.borrow(p, 10);
        if (h == null) return false;
        Vec3 look = p.getLookAngle(), way = down ? new Vec3(0, -1, 0) : new Vec3(look.x, 0, look.z);
        way = way.lengthSqr() < 1e-4 ? new Vec3(0, -1, 0) : way.normalize();
        List<LivingEntity> with = new ArrayList<>();
        if (has(p, TOGETHER) && !down) {
            Vec3 from = Casts.centre(t);
            for (LivingEntity o : enemies(p, from, PIN_DRIVE)) {
                if (with.size() >= PIN_TOGETHER || o == t || Casts.boss(o) || TelekinesisService.isHeld(o)) continue;
                Vec3 to = Casts.centre(o).subtract(from);
                double along = to.dot(way);
                if (along > 0 && along < PIN_DRIVE && to.subtract(way.scale(along)).lengthSqr() < 1.6 * 1.6 && FarHands.clear(p, from, Casts.centre(o))) with.add(o);
            }
        }
        go(new Pins(p, h, t, way, with));
        return true;
    }
    private static final class Pins extends Out {
        final FarHand hand; final LivingEntity target; final Vec3 way; final List<LivingEntity> carried;
        double left = PIN_DRIVE; boolean landed; Vec3 anchor, contact; int until = 200;
        Pins(ServerPlayer p, FarHand hand, LivingEntity target, Vec3 way, List<LivingEntity> carried) { super(p); this.hand = hand; this.target = target; this.way = way; this.carried = carried; }
        private void draws(Vec3 at) { show(p, Piece.KINETIC_PIN, at, at.add(way.reverse()), handScale(target.getBbWidth(), target.getBbHeight()), target); }
        @Override protected void open() {
            show(p, Piece.KINETIC_SEND, KineticMoves.hand(p), Casts.centre(target), 1, p);
            draws(Casts.centre(target));
            pose(p, ArmPose.FAR_PIN, 20);
            sound(p, p.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .9F, .6F);
        }
        @Override protected boolean tick() {
            if (!target.isAlive() || target.level() != level || age > until) return false;
            FarHands.keeps(hand);
            target.resetFallDistance();
            if (!landed) {
                double far = Math.min(PIN_SPEED, left);
                Vec3 step = way.scale(far), reached = SpeedService.swept(target, step);
                double moved = reached.subtract(target.position()).length();
                TelekinesisService.setVelocity(target, reached.subtract(target.position()));
                for (LivingEntity o : carried) if (o.isAlive()) TelekinesisService.setVelocity(o, TelekinesisService.safeVelocity(o, step));
                left -= moved;
                boolean wall = moved < far - .05;
                if (wall || left <= .01) lands(wall, reached);
                return true;
            }
            TelekinesisService.setVelocity(target, anchor.subtract(target.position()).scale(.5));
            for (LivingEntity o : carried) if (o.isAlive()) { TelekinesisService.setVelocity(o, Vec3.ZERO); o.resetFallDistance(); }
            if (age % 10 != 0) return true;
            for (LivingEntity o : all()) if (o.isAlive()) { o.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 6, false, false)); o.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 15, 4, false, false)); }
            draws(contact);
            pose(p, ArmPose.FAR_PIN, 12);
            return true;
        }
        private List<LivingEntity> all() { List<LivingEntity> out = new ArrayList<>(carried); out.add(target); return out; }
        /** Against what it met, or as far as an arm goes. */
        private void lands(boolean wall, Vec3 reached) {
            landed = true;
            anchor = reached;
            contact = reached.add(0, target.getBbHeight() * .5, 0).add(way.scale(target.getBbWidth() * .5 + .05));
            until = age + (wall ? PIN_HOLD : PIN_HOLD_AIR);
            for (LivingEntity o : all()) if (o.isAlive() && wall) StyleHits.hurt(p, o, PIN_DAMAGE + .5F * Math.max(0, tier(p) - 2));
            if (wall) {
                Flung.impact(level, contact, way.reverse(), 2);
                CameraShakePayload.sendAround(level, contact, 12, .3F, 6);
                sound(p, contact, SoundEvents.ANVIL_LAND, .7F, .7F);
            }
            draws(contact);
        }
        @Override protected void end() { hand.freeAt = hand.now(); }
    }

    // ---- Round Up
    /** Two hands cupped round a place, and everybody in it's a knot. */
    private static final class RoundsUp extends Out {
        final Vec3 middle; final int lasts;
        RoundsUp(ServerPlayer p, Vec3 middle) { super(p); this.middle = middle; lasts = has(p, FIVE_AT_ONCE) ? ROUND_UP_TICKS * 2 : ROUND_UP_TICKS; }
        private void draws() { show(p, Piece.KINETIC_ROUND_UP, middle, middle.add(0, 1, 0), ROUND_UP_RADIUS, null); }
        @Override protected void open() {
            show(p, Piece.KINETIC_SEND, hand(p), middle, 1, p);
            draws();
            pose(p, ArmPose.FAR_ROUND_UP, 20);
            sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .6F, .7F);
        }
        @Override protected boolean tick() {
            if (age > lasts || p.position().distanceToSqr(middle) > 48 * 48) return false;
            // It takes both while it's pulling. When they're in a knot they stay in one, and that's when to clap it.
            if (age <= 16) { int n = 0; for (FarHand h : FarHands.of(p)) if (n < 2 && h.empty() && (h.free() || h.doing == FarHand.Doing.AWAY)) { FarHands.keeps(h); n++; } }
            for (LivingEntity t : enemies(p, middle, ROUND_UP_RADIUS)) {
                if (Casts.boss(t) || TelekinesisService.isHeld(t)) continue;
                Vec3 to = middle.subtract(Casts.centre(t)), pull = to.lengthSqr() < .04 ? Vec3.ZERO : to.normalize().scale(Math.min(.32, to.length() * .14));
                TelekinesisService.setVelocity(t, t.getDeltaMovement().scale(.65).add(pull));
                t.resetFallDistance();
            }
            if (age % 10 == 0) draws();
            return true;
        }
        /** The hands come open, and up they all go. */
        void tosses() {
            for (LivingEntity t : enemies(p, middle, ROUND_UP_RADIUS)) {
                if (Casts.boss(t)) continue;
                TelekinesisService.setVelocity(t, middle.subtract(t.position()).multiply(.12, 0, .12).add(0, .95, 0));
                show(p, Piece.KINETIC_POP, t.position(), t.position().add(0, 1, 0), 1, t);
            }
            pose(p, ArmPose.FAR_BOTH, 12);
            sound(p, middle, SoundEvents.BREEZE_JUMP, 1, .8F);
        }
    }

    // ---- Skyfall
    private static boolean skyfall(ServerPlayer p) {
        LivingEntity t = foe(p, SKYFALL_BASE_RANGE * 2, true);
        FarHand h = t == null ? null : FarHands.borrow(p, 10);
        if (h == null) return false;
        if (Casts.boss(t)) {
            // Nobody's lifting that. It can still be dragged out of the air.
            Flung.down(p, t, 2.2, 6 + tier(p), 0);
            show(p, Piece.KINETIC_POP, t.position(), t.position().add(0, -1, 0), 2, t);
            pose(p, ArmPose.FAR_SPIKE, 14);
            return true;
        }
        Vec3 start = t.position();
        BlockHitResult floor = p.serverLevel().clip(new ClipContext(start.add(0, .5, 0), start.add(0, -24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, t));
        Vec3 drop = floor.getType() == HitResult.Type.MISS ? start : floor.getLocation();
        BlockHitResult roof = p.serverLevel().clip(new ClipContext(drop.add(0, t.getBbHeight() + .2, 0), drop.add(0, SKYFALL_HEIGHT + t.getBbHeight(), 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t));
        double top = roof.getType() == HitResult.Type.MISS ? SKYFALL_HEIGHT : Math.max(1, roof.getLocation().y - drop.y - t.getBbHeight() - .3);
        go(new Falls(p, h, t, drop, top));
        return true;
    }
    private static final class Falls extends Out {
        final FarHand hand; final LivingEntity target; final Vec3 drop; final double top; FarHand under;
        Falls(ServerPlayer p, FarHand hand, LivingEntity target, Vec3 drop, double top) { super(p); this.hand = hand; this.target = target; this.drop = drop; this.top = top; }
        @Override protected void open() {
            show(p, Piece.KINETIC_SEND, KineticMoves.hand(p), Casts.centre(target), 1, p);
            show(p, Piece.KINETIC_SKYFALL, drop, drop.add(0, top, 0), SKYFALL_RADIUS, target);
            pose(p, ArmPose.FAR_SKYFALL, SKYFALL_HAUL + SKYFALL_HANG);
            sound(p, p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 1, .55F);
            // Whatever the other one's got goes under them.
            under = FarHands.last(p);
            if (under != null) { under.freeAt = under.now() + SKYFALL_IMPACT; under.does(FarHand.Doing.GOES, drop.add(0, under.body == null ? .55 : under.body.getBbHeight() * .5 + .05, 0), null, SKYFALL_IMPACT + 2); under.until = Math.max(under.until, under.now() + SKYFALL_IMPACT + 5); }
        }
        @Override protected boolean tick() {
            if (!target.isAlive() || target.level() != level) return false;
            FarHands.keeps(hand);
            Vec3 want = drop.add(0, top * skyfallLift(age), 0);
            TelekinesisService.setVelocity(target, TelekinesisService.safeVelocity(target, want.subtract(target.position())));
            target.resetFallDistance();
            if (age % 10 == 0) target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 15, 4, false, false));
            if (age == SKYFALL_HAUL + SKYFALL_HANG) { pose(p, ArmPose.FAR_SPIKE, 14); sound(p, target.position(), SoundEvents.BREEZE_SHOOT, 1.2F, .45F); }
            if (age < SKYFALL_IMPACT) return true;
            TelekinesisService.teleport(target, SpeedService.swept(target, drop.subtract(target.position())));
            target.resetFallDistance();
            float extra = 0;
            LivingEntity bed = null;
            if (under != null && !under.empty() && under.at.distanceToSqr(drop) < 9) {
                extra = (float) Math.min(8, Uses.weight(under) * 1.5 + (under.body == null ? Uses.hits(under.stack) * .4 : 0));
                bed = under.body instanceof LivingEntity b && Casts.foe(p, b) ? b : null;
                if (under.body == null && under.use() == Uses.WEAPON) Wields.lands(p, target, under.stack, 1);
            }
            StyleHits.hurt(p, target, 12 + tier(p) + extra);
            if (bed != null) StyleHits.hurt(p, bed, 8 + tier(p));
            TelekinesisService.setVelocity(target, new Vec3(0, -.3, 0));
            for (LivingEntity t : enemies(p, drop.add(0, .5, 0), SKYFALL_RADIUS)) if (t != target && t != bed) { StyleHits.hurt(p, t, 6 + tier(p) * .5F); if (t.isAlive()) StyleHits.away(t, drop, forward(p), 1.1, .55); }
            CameraShakePayload.sendAround(level, drop, 28, 1, 14);
            sound(p, drop, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, .7F);
            sound(p, drop, SoundEvents.ANVIL_LAND, 1, .5F);
            return false;
        }
        @Override protected void end() { hand.freeAt = hand.now(); if (under != null) { under.freeAt = under.now(); if (under.doing == FarHand.Doing.GOES) under.does(FarHand.Doing.WAITS, null, null, 0); } }
    }

    // ---- Spike
    private static List<LivingEntity> offTheGround(ServerPlayer p) {
        return enemies(p, Casts.centre(p), SPIKE_RADIUS).stream().filter(t -> !t.onGround() && !t.isInWater() && !holds(t) && p.serverLevel().noCollision(t, t.getBoundingBox().move(0, -.5, 0))).toList();
    }
    private static boolean spike(ServerPlayer p) {
        List<LivingEntity> all = offTheGround(p);
        if (all.isEmpty()) return false;
        for (LivingEntity t : all) {
            FarHand h = FarHands.on(t);
            if (h != null) FarHands.open(h);
            show(p, Piece.KINETIC_POP, t.position(), t.position().add(0, -1, 0), 2, t);
            if (Casts.boss(t)) { StyleHits.hurt(p, t, SPIKE_DAMAGE); StyleHits.shove(t, new Vec3(0, -1, 0)); }
            else Flung.down(p, t, 2.4, SPIKE_DAMAGE + tier(p) * .7F, 2);
        }
        for (Juggling.Act a : Casts.all(Juggling.Act.class)) if (a.p == p) { a.thrown = true; a.stop(); }
        for (FarHand h : FarHands.of(p)) if (h.free()) h.busy(FarHand.Doing.AWAY, null, null, 10);
        pose(p, ArmPose.FAR_SPIKE, 16);
        sound(p, p.position(), SoundEvents.BREEZE_SHOOT, 1, .55F);
        return true;
    }

    // ---- Light Fingers, and Pickpocket
    /** Something they could open for themselves, that's got something in it. Only a look. */
    static BlockPos chest(ServerPlayer p) {
        if (!has(p, LIGHT_FINGERS)) return null;
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(has(p, LONG_ARM) ? LONG_RANGE : GRIP_RANGE)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        if (!p.level().mayInteract(p, pos) || !p.level().getWorldBorder().isWithinBounds(pos)) return null;
        return p.level().getBlockEntity(pos) instanceof Container c && (!(c instanceof BaseContainerBlockEntity locked) || locked.canOpen(p)) && !(c instanceof RandomizableContainerBlockEntity) && !c.isEmpty()
                || p.level().getBlockEntity(pos) instanceof RandomizableContainerBlockEntity r && r.canOpen(p) && (r.getLootTable() != null || !r.isEmpty()) ? pos : null;
    }
    /** In goes a hand, and out it comes with one thing: more of what's in their own hand if there's any, or else the first there is. */
    static boolean lightFingers(ServerPlayer p, BlockPos pos) {
        FarHand h = FarHands.free(p);
        if (h == null || !(p.level().getBlockEntity(pos) instanceof Container c) || !WorldMutationPolicy.mayUse(p, p.serverLevel(), pos)) return false;
        if (c instanceof RandomizableContainerBlockEntity loot) loot.unpackLootTable(p);
        int from = -1;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (s.isEmpty() || !c.canTakeItem(c, i, s)) continue;
            if (from < 0) from = i;
            if (!p.getMainHandItem().isEmpty() && ItemStack.isSameItem(s, p.getMainHandItem())) { from = i; break; }
        }
        if (from < 0) return false;
        ItemStack taken = c.removeItem(from, c.getItem(from).getCount());
        c.setChanged();
        Vec3 at = Vec3.atCenterOf(pos).add(0, .6, 0);
        FarHands.give(p, h, taken, at);
        pose(p, ArmPose.FAR_PICKPOCKET, 16);
        sound(p, at, SoundEvents.CHEST_OPEN, .5F, 1.4F);
        return true;
    }
    private static boolean pickpocket(ServerPlayer p) {
        LivingEntity t = foe(p, 16, false);
        if (t == null) return false;
        pose(p, ArmPose.FAR_PICKPOCKET, 18);
        show(p, Piece.KINETIC_WRIST, Casts.centre(t), p.getEyePosition(), t.getBbHeight(), t);
        sound(p, t.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, 1.2F);
        if (t instanceof ServerPlayer q) {
            // Never out of a player's hands. They'll need a moment, though.
            q.stopUsingItem();
            for (InteractionHand hand : InteractionHand.values()) if (!q.getItemInHand(hand).isEmpty()) q.getCooldowns().addCooldown(q.getItemInHand(hand).getItem(), 40);
            FarHands.borrow(p, 2, 12);
            return true;
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            ItemStack had = t.getItemBySlot(slot).copy();
            FarHand h = had.isEmpty() ? null : FarHands.free(p);
            if (h == null) continue;
            t.setItemSlot(slot, ItemStack.EMPTY);
            FarHands.give(p, h, had, t.getEyePosition().subtract(0, .4, 0));
        }
        return true;
    }

    // ---- Hold That, Lend a Hand
    /** There, with what it's got, for twenty seconds. */
    private static boolean holdThat(ServerPlayer p) {
        FarHand h = FarHands.last(p);
        if (h == null) return false;
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(KineticGeometry.HOLD_THAT)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double room = h.body == null ? .5 : h.body.getBbWidth() * .5 + .1;
        h.left = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(room)).add(0, hit.getDirection().getStepY() == 1 && h.body == null ? .7 : h.body != null ? h.body.getBbHeight() * .5 : 0, 0) : eye.add(p.getLookAngle().scale(8));
        h.backAt = h.now() + HOLD_THAT_FOR;
        h.does(FarHand.Doing.WAITS, null, null, 0);
        show(p, Piece.KINETIC_FINGER, h.left, hand(p), 1, null);
        pose(p, ArmPose.FAR_LEAVE, 16);
        sound(p, h.left, SoundEvents.AMETHYST_BLOCK_CHIME, .8F, .8F);
        return true;
    }
    static boolean lends(ServerPlayer p) {
        return has(p, LEND_A_HAND) && KineticMoves.friend(p, 16) != null && (FarHands.last(p) != null && FarHands.last(p).body == null || FarHands.free(p) != null);
    }
    static boolean lend(ServerPlayer p) {
        LivingEntity friend = KineticMoves.friend(p, 16);
        FarHand h = FarHands.last(p) != null && FarHands.last(p).body == null ? FarHands.last(p) : FarHands.free(p);
        if (friend == null || h == null) return false;
        h.lent = friend;
        h.backAt = h.now() + LENT_FOR;
        h.does(FarHand.Doing.WAITS, null, null, 0);
        show(p, Piece.KINETIC_SEND, hand(p), friend.getEyePosition(), 1, p);
        pose(p, ArmPose.FAR_LEND, 18);
        sound(p, friend.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.2F);
        if (friend instanceof ServerPlayer q) say(q, "telekinesis.heroesevolved.lent_you", p.getDisplayName());
        say(p, "telekinesis.heroesevolved.lent", friend.getDisplayName());
        return true;
    }

    // ---- Hands Up
    private static final Map<UUID, Long> RAISED = new HashMap<>();
    static boolean raised(Entity e) { return e != null && !RAISED.isEmpty() && e.level() instanceof net.minecraft.server.level.ServerLevel s && RAISED.getOrDefault(e.getUUID(), -1000L) > s.getGameTime(); }
    private static boolean handsUp(ServerPlayer p) {
        List<LivingEntity> all = enemies(p, p.position(), KineticGeometry.HANDS_UP);
        if (all.isEmpty()) return false;
        for (FarHand h : FarHands.of(p)) if (h.free()) h.busy(FarHand.Doing.AWAY, null, null, 16);
        pose(p, ArmPose.FAR_HANDS_UP_ALL, 24);
        sound(p, p.position(), SoundEvents.ILLUSIONER_CAST_SPELL, 1, .9F);
        for (LivingEntity t : all) {
            int lasts = Casts.boss(t) ? 0 : t instanceof ServerPlayer ? HOLDS_PLAYER : HANDS_UP_FOR;
            if (lasts == 0) continue;
            RAISED.put(t.getUUID(), t.getServer().getLevel(t.level().dimension()).getGameTime() + lasts);
            show(p, Piece.KINETIC_HANDS_UP, t.position(), p.position(), lasts / 20.0, t);
            t.stopUsingItem();
            if (t instanceof ServerPlayer q) { ArmPosePayload.show(q, ArmPose.FAR_HANDS_UP, lasts); say(q, "telekinesis.heroesevolved.hands_up_you"); }
        }
        go(new Up(p, all));
        return true;
    }
    private static final class Up extends Out {
        final List<LivingEntity> all;
        Up(ServerPlayer p, List<LivingEntity> all) { super(p); this.all = all; }
        @Override protected boolean tick() { for (LivingEntity t : all) if (raised(t)) t.stopUsingItem(); return age < HANDS_UP_FOR; }
        @Override protected void end() { for (LivingEntity t : all) RAISED.remove(t.getUUID()); }
    }

    // ---- Friends: Up You Get, Catch Me, Weightless
    private static void weighs(LivingEntity t, net.minecraft.core.Holder<Attribute> what, double by) {
        var a = t.getAttribute(what);
        if (a == null) return;
        a.removeModifier(WEIGHT);
        if (by != 0) a.addTransientModifier(new AttributeModifier(WEIGHT, by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    private static boolean upYouGet(ServerPlayer p) {
        List<LivingEntity> all = new ArrayList<>(Casts.friends(p, p.position(), UP_REACH, false));
        // With nobody else about, it's them.
        if (all.isEmpty()) all.add(p);
        if (FarHands.borrow(p, 20) == null) return false;
        all.removeIf(t -> t.isPassenger() || t instanceof ServerPlayer q && KineticTravel.floats(q));
        if (all.isEmpty()) return false;
        go(new Lifts(p, all));
        return true;
    }
    private static final class Lifts extends Out {
        final List<LivingEntity> all; final Map<UUID, Double> tops = new HashMap<>();
        Lifts(ServerPlayer p, List<LivingEntity> all) { super(p); this.all = new ArrayList<>(all); }
        @Override protected void open() {
            pose(p, ArmPose.FAR_UP_YOU_GET, 24);
            sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, .7F, 1.5F);
            for (LivingEntity t : all) {
                double up = 0;
                while (up < UP && level.noCollision(t, t.getBoundingBox().move(0, up + .5, 0))) up += .5;
                tops.put(t.getUUID(), t.getY() + up);
                weighs(t, Attributes.GRAVITY, -1);
                show(p, Piece.KINETIC_LEVITATE, t.position(), t.position().add(0, 1, 0), .8, t);
            }
        }
        @Override protected boolean tick() {
            all.removeIf(t -> {
                // A friend who's crouching has had enough of it.
                boolean off = !t.isAlive() || t.level() != level || age > 14 && t instanceof ServerPlayer q && q.isShiftKeyDown();
                if (off) down(t);
                return off;
            });
            for (LivingEntity t : all) {
                t.resetFallDistance();
                double left = tops.get(t.getUUID()) - t.getY();
                Vec3 v = t instanceof ServerPlayer q ? q.getKnownMovement() : t.getDeltaMovement();
                double steer = has(p, RAISE_THE_PARTY) ? 1.12 : 1;
                if (left > .15) TelekinesisService.setVelocity(t, new Vec3(v.x * .9, Mth.clamp(left * .2, .06, .55), v.z * .9));
                else if (age % 4 == 0) TelekinesisService.setVelocity(t, new Vec3(Mth.clamp(v.x * steer, -.45, .45), Mth.clamp(left * .1, -.1, .1), Mth.clamp(v.z * steer, -.45, .45)));
                if (age % 10 == 0) show(p, Piece.KINETIC_LEVITATE, t.position(), t.position().add(0, 1, 0), .8, t);
            }
            return age < UP_FOR && !all.isEmpty();
        }
        private void down(LivingEntity t) { weighs(t, Attributes.GRAVITY, 0); t.resetFallDistance(); if (t.isAlive()) t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 140, 0, false, false)); }
        @Override protected void end() { for (LivingEntity t : all) down(t); }
    }
    /** Somebody who'd be thrown: the one in a hand already, or whoever's nearest and isn't crouching. */
    private static LivingEntity friend(ServerPlayer p) {
        for (FarHand h : FarHands.holding(p)) if (h.body instanceof LivingEntity t && Allies.allied(p, t)) return t;
        return Casts.friends(p, p.position(), CATCH_ME_NEAR, false).stream().filter(t -> !t.isShiftKeyDown() && !t.isPassenger() && bulk(t) <= TWO_HANDS && !holds(t)).min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }
    private static boolean catchMe(ServerPlayer p) {
        LivingEntity t = friend(p);
        if (t == null) return false;
        FarHand h = FarHands.on(t);
        if (h != null) FarHands.open(h);
        for (FarHand o : FarHands.of(p)) if (o.free()) o.busy(FarHand.Doing.AWAY, null, null, 20);
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(KineticGeometry.CATCH_ME)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 to = hit.getLocation();
        if (hit.getType() == HitResult.Type.BLOCK) to = to.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(hit.getDirection().getStepY() == 1 ? .05 : t.getBbWidth() * .5 + .2)).add(0, hit.getDirection().getStepY() == -1 ? -t.getBbHeight() : 0, 0);
        go(new Thrown(p, t, to));
        return true;
    }
    static final class Thrown extends Out {
        final LivingEntity friend; final Vec3 from, to; final int takes; final double tall;
        Thrown(ServerPlayer p, LivingEntity friend, Vec3 to) { super(p); this.friend = friend; this.from = friend.position(); this.to = to; double far = from.distanceTo(to); takes = throwTicks(far); tall = throwTall(far); }
        private Vec3 path(double t) { double u = Mth.clamp(t / takes, 0, 1); return from.lerp(to, u).add(0, 4 * u * (1 - u) * tall, 0); }
        @Override protected void open() {
            pose(p, ArmPose.FAR_CATCH_ME, takes + 8);
            show(p, Piece.KINETIC_CATCH_ME, from, to, takes, friend);
            sound(p, from, SoundEvents.WIND_CHARGE_BURST.value(), 1, .9F);
            if (friend instanceof ServerPlayer q) { pose(q, ArmPose.FAR_THROWN, takes); say(q, "telekinesis.heroesevolved.thrown_you"); }
        }
        @Override protected boolean tick() {
            if (!friend.isAlive() || friend.level() != level) return false;
            friend.resetFallDistance();
            Vec3 by = path(age + 1).subtract(path(age)), off = path(age).subtract(friend.position());
            TelekinesisService.setVelocity(friend, new Vec3(by.x + Mth.clamp(off.x * .3, -.3, .3), by.y + Mth.clamp(off.y * .3, -.3, .3), by.z + Mth.clamp(off.z * .3, -.3, .3)));
            if (age < takes) return true;
            // And the other one's already there.
            TelekinesisService.setVelocity(friend, new Vec3(0, .02, 0));
            show(p, Piece.KINETIC_CUSHION, friend.position(), friend.position().add(0, 1, 0), handScale(friend.getBbWidth(), friend.getBbHeight()), friend);
            sound(p, friend.position(), SoundEvents.WOOL_PLACE, 1, .7F);
            for (LivingEntity t : enemies(p, friend.position(), 2.5)) { StyleHits.hurt(p, t, 4 + tier(p) * .5F); if (t.isAlive()) StyleHits.away(t, friend.position(), forward(p), .9, .3); }
            return false;
        }
        @Override protected void end() { friend.resetFallDistance(); if (friend.isAlive()) friend.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false)); }
    }
    private static boolean weightless(ServerPlayer p) {
        if (!FarHands.borrow(p, 2, 20)) return false;
        go(new Floating(p));
        return true;
    }
    private static final class Floating extends Out {
        final List<LivingEntity> foes = new ArrayList<>(), friends = new ArrayList<>(); final Vec3 middle;
        Floating(ServerPlayer p) { super(p); middle = p.position(); }
        @Override protected void open() {
            friends.addAll(Casts.friends(p, middle, KineticGeometry.WEIGHTLESS, true));
            for (LivingEntity t : enemies(p, middle.add(0, 1, 0), KineticGeometry.WEIGHTLESS)) if (!Casts.boss(t) && !TelekinesisService.isHeld(t)) foes.add(t);
            pose(p, ArmPose.FAR_WEIGHTLESS, 24);
            show(p, Piece.KINETIC_WEIGHTLESS, middle, middle.add(0, 1, 0), KineticGeometry.WEIGHTLESS, null);
            sound(p, middle, SoundEvents.BEACON_ACTIVATE, 1, .7F);
            sound(p, middle, SoundEvents.BREEZE_INHALE, 1, .7F);
            for (LivingEntity t : friends) { weighs(t, Attributes.GRAVITY, -.92); TelekinesisService.setVelocity(t, t.getDeltaMovement().add(0, .3, 0)); }
            for (LivingEntity t : foes) { weighs(t, Attributes.GRAVITY, -1); weighs(t, Attributes.MOVEMENT_SPEED, -1); weighs(t, Attributes.JUMP_STRENGTH, -1); TelekinesisService.setVelocity(t, new Vec3(0, .12, 0)); }
        }
        @Override protected boolean tick() {
            for (LivingEntity t : friends) if (t.isAlive()) t.resetFallDistance();
            for (LivingEntity t : foes) {
                if (!t.isAlive() || t.level() != level) continue;
                t.resetFallDistance();
                // Running, and running, and it isn't getting them anywhere.
                Vec3 v = t.getDeltaMovement();
                if (!Flung.flying(t) && FarHands.on(t) == null) TelekinesisService.setVelocity(t, new Vec3(v.x * .75, t.onGround() ? .1 : v.y * .8, v.z * .75));
                if (t instanceof Mob m) m.getNavigation().stop();
            }
            if (age % 20 == 0) show(p, Piece.KINETIC_WEIGHTLESS, middle, middle.add(0, 1, 0), KineticGeometry.WEIGHTLESS, null);
            return age < WEIGHTLESS_FOR;
        }
        @Override protected void end() {
            for (LivingEntity t : friends) { weighs(t, Attributes.GRAVITY, 0); t.resetFallDistance(); if (t.isAlive()) t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false)); }
            for (LivingEntity t : foes) { weighs(t, Attributes.GRAVITY, 0); weighs(t, Attributes.MOVEMENT_SPEED, 0); weighs(t, Attributes.JUMP_STRENGTH, 0); }
        }
    }

    // ---- Long Arm
    /** What they've had their eye on, for as long as they'd remember where it was. */
    static void looks(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        if (now % 4 != 0 || !has(p, LONG_ARM)) return;
        Map<Entity, Long> seen = SEEN.computeIfAbsent(p.getUUID(), id -> new LinkedHashMap<>());
        seen.entrySet().removeIf(e -> now - e.getValue() > REMEMBERS || !e.getKey().isAlive() || e.getKey().level() != p.level());
        LivingEntity t = Targeting.livingEntityInRange(p, LONG_RANGE, ClipContext.Fluid.NONE, o -> FarHands.takeable(p, o));
        if (t != null && (seen.size() < 12 || seen.containsKey(t))) seen.put(t, now);
    }
    static Entity remembered(ServerPlayer p) {
        Map<Entity, Long> seen = SEEN.get(p.getUUID());
        if (seen == null) return null;
        long now = p.serverLevel().getGameTime();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        // Round the corner, but it's still got to be more or less that way.
        return seen.entrySet().stream().filter(e -> now - e.getValue() <= REMEMBERS && FarHands.takeable(p, e.getKey()) && FarHands.on(e.getKey()) == null && e.getKey().distanceToSqr(p) < LONG_RANGE * LONG_RANGE)
                .map(Map.Entry::getKey).filter(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > .7)
                .max(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look))).orElse(null);
    }

    static void forget(ServerPlayer p) { STEPS.remove(p.getUUID()); SEEN.remove(p.getUUID()); }
    static void clear() { STEPS.clear(); SEEN.clear(); RAISED.clear(); }
    static AABB round(Vec3 at, double r) { return FarHands.round(at, r); }
}
