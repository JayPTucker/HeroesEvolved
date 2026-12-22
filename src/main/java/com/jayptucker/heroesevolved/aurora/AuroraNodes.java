package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.conjure.ConjuredArmor;
import com.jayptucker.heroesevolved.conjure.Element;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.aurora.AuroraGeometry.*;
import static com.jayptucker.heroesevolved.aurora.AuroraService.*;

/** What the four branches of Aurora's tree do: the moves that go on a key, and the passives that watch the world. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class AuroraNodes {
    public static final int ANVIL_LODES = 5, ANCHOR_FRIEND = 120, LIFT_TICKS = 240, SOLAR_WIND = 100;

    private AuroraNodes() {}

    static boolean canUse(ServerPlayer p, String node) {
        return switch (node) {
            case "lodestone_mail" -> ConjuredArmor.canStart(p, Element.LODE);
            case "hang" -> { boolean any = bound(p) != null; if (!any) say(p, "aurora.heroesevolved.nobody_bound"); yield any; }
            case "anchor_friend" -> { boolean any = Fields.friend(p, 24) != null; if (!any) say(p, "aurora.heroesevolved.no_friend"); yield any; }
            case "solar_wind" -> NewPowers.level(p, NewPowers.AURORA) >= Soaring.SURF_FLY_LEVEL;
            default -> true;
        };
    }

    static boolean activate(ServerPlayer p, String node) {
        return switch (node) {
            case "rail_line" -> rail(p);
            case "anvil_call" -> anvil(p);
            case "lodestone_mail" -> { pose(p, ArmPose.AURORA_GATHER, 30); yield ConjuredArmor.start(p, Element.LODE); }
            case "curtain" -> curtain(p);
            case "hang" -> { Casts.start(new Hang(p, bound(p))); yield true; }
            case "anchor_friend" -> { Repulse.anchor(p, Fields.friend(p, 24), ANCHOR_FRIEND); yield true; }
            case "lift" -> lift(p);
            case "field_lens" -> lens(p);
            case "flux_tap" -> tap(p);
            case "solar_wind" -> wind(p);
            default -> false;
        };
    }

    /** The free second press. */
    static boolean again(ServerPlayer p, String node) {
        return node.equals("lodestone_mail") && ConjuredArmor.wearing(p) && ConjuredArmor.end(p, false);
    }

    // ---- Rail Line

    private static boolean rail(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        if (has(p, "true_north")) {
            LivingEntity foe = StyleHits.aimed(p, RAIL_BLOCK, .7);
            if (foe != null) {
                boolean bring = p.isShiftKeyDown() || Soaring.descending(p);
                pose(p, ArmPose.AURORA_CAST, 14);
                show(p, Piece.AURORA_RAIL, hand(p), Casts.centre(foe), 1, foe, railTicks(p.position(), foe.position()) + RAIL_OUT + 6);
                if (!bring) Casts.start(new Pull.Haul(p, foe.position(), foe, RAIL_OUT));
                else Casts.start(new Casts.Cast(p, NewPowers.AURORA) {
                    @Override protected boolean tick() {
                        if (age < RAIL_OUT) return true;
                        Vec3 to = p.position().add(StyleHits.level(p).scale(1.8)).subtract(foe.position());
                        if (!foe.isAlive() || Casts.boss(foe) || to.length() < 1.2 || age > 50) { Pull.strip(p, foe); return false; }
                        Casts.move(foe, to.normalize().scale(Math.min(1.3, to.length() * .4)).add(0, .06, 0));
                        return true;
                    }
                });
                return true;
            }
        }
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(aim.scale(RAIL_IRON)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK || !Iron.is(p.level().getBlockState(hit.getBlockPos())) && hit.getLocation().distanceTo(eye) > RAIL_BLOCK) {
            // Iron near where you look is enough: the rail finds it.
            BlockPos iron = Iron.nearest(p.level(), hit.getLocation(), 5);
            if (iron == null || Vec3.atCenterOf(iron).distanceTo(eye) > RAIL_IRON) { say(p, "aurora.heroesevolved.no_rail"); return false; }
            hit = new BlockHitResult(Vec3.atCenterOf(iron).add(0, .6, 0), Direction.UP, iron, false);
        }
        Vec3 end = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.7));
        if (hit.getDirection().getAxis().isHorizontal()) end = end.subtract(0, .8, 0);
        Casts.stop(p, Rail.class);
        Casts.start(new Rail(p, p.position(), end));
        return true;
    }

    static final class Rail extends Casts.Cast {
        private final Vec3 from, to;
        private final int ride;
        private final Set<UUID> dragged = new HashSet<>();
        /** Where it goes, for a Redshift who runs it. */
        private final List<Vec3> line = new ArrayList<>();
        private final boolean run;
        Rail(ServerPlayer p, Vec3 from, Vec3 to) {
            super(p, NewPowers.AURORA);
            this.from = from; this.to = to; ride = railTicks(from, to);
            pose(p, ArmPose.AURORA_CAST, RAIL_OUT + 2);
            // With a Redshift about it stands a while after the ride: run along it, they are thrown off its far end.
            run = com.jayptucker.heroesevolved.redshift.Reactions.near(p, from);
            for (int i = 0; run && i <= ride; i++) line.add(AuroraGeometry.rail(from, to, i / (double) ride));
            show(p, Piece.AURORA_RAIL, from.add(0, .2, 0), to, 1, null, ride + RAIL_OUT + 6 + (run ? com.jayptucker.heroesevolved.redshift.Reactions.RAIL_STANDS : 0));
            sound(p, from, SoundEvents.TRIDENT_RIPTIDE_2.value(), .7F, 1.6F);
        }
        @Override protected boolean tick() {
            if (age <= RAIL_OUT) { if (age == RAIL_OUT) pose(p, ArmPose.AURORA_SLIDE, ride + 4); return true; }
            int t = age - RAIL_OUT;
            if (run) com.jayptucker.heroesevolved.redshift.Reactions.rail(p, line);
            // Off early: jump or sneak, and the speed is yours.
            if (t > 3 && p.isShiftKeyDown()) { haul(p, p.getDeltaMovement().add(0, .3, 0)); return false; }
            Vec3 want = AuroraGeometry.rail(from, to, Math.min(1, t / (double) ride)), step = want.subtract(p.position());
            if (t > ride || step.length() > 6 || t > 4 && p.horizontalCollision && step.length() > 1.5) {
                Vec3 along = to.subtract(from).multiply(1, 0, 1).normalize();
                haul(p, along.scale(.5).add(0, .4, 0));
                return false;
            }
            haul(p, step.scale(Math.min(1, 1.9 / Math.max(.01, step.length()))));
            for (LivingEntity foe : StyleHits.foes(p, p.position().add(0, 1, 0), 2.2)) {
                Casts.move(foe, step.add(0, .08, 0));
                if (dragged.add(foe.getUUID())) { Casts.hurt(p, foe, AuroraField.damage(p, 3)); impact(p, Casts.centre(foe), step.normalize(), .9); }
            }
            return true;
        }
        @Override protected void end() {
            ArmPosePayload.clear(p); StyleMotion.cushion(p, 80);
            if (run) Casts.start(new Casts.Cast(p, NewPowers.AURORA) {
                @Override protected boolean loose() { return true; }
                @Override protected boolean tick() { com.jayptucker.heroesevolved.redshift.Reactions.rail(p, line); return age < com.jayptucker.heroesevolved.redshift.Reactions.RAIL_STANDS; }
            });
        }
    }

    // ---- Anvil Call

    private static boolean anvil(ServerPlayer p) {
        Vec3 aim = StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 26);
        LivingEntity foe = StyleHits.aimed(p, 26, .8);
        Vec3 at = StyleOps.ground(p.serverLevel(), foe != null ? foe.position().add(0, .3, 0) : aim.add(0, .3, 0));
        int lodes = Lodes.LODES.take(p, ANVIL_LODES);
        pose(p, ArmPose.AURORA_CALL, ANVIL_LANDS);
        show(p, Piece.AURORA_ANVIL, hand(p), at, ANVIL_RADIUS, null, lodes);
        sound(p, at, SoundEvents.ANVIL_USE, .5F, .5F);
        Casts.start(new Casts.Cast(p, NewPowers.AURORA) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                if (age < ANVIL_LANDS) return true;
                for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), ANVIL_RADIUS + .5)) {
                    double near = 1 - .4 * Math.min(1, Math.hypot(t.getX() - at.x, t.getZ() - at.z) / ANVIL_RADIUS);
                    Casts.hurt(p, t, AuroraField.damage(p, (7 + lodes * .8) * near));
                    Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.4).add(0, .4, 0));
                    AuroraField.magnetize(p, t);
                }
                shake(p, at, 20, .5F, 9);
                sound(p, at, SoundEvents.ANVIL_LAND, 1.3F, .55F);
                sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), .7F, .8F);
                return false;
            }
            @Override protected void end() { Lodes.LODES.returned(p, lodes); if (lodes > 0) show(p, Piece.AURORA_HOME, at, p.position(), lodes, p); }
        });
        return true;
    }

    // ---- Curtain and Field Lens

    /** A hanging wall of aurora. */
    static final class Curtain extends Casts.Cast {
        final Vec3 at, across, through;
        private final Map<UUID, Integer> lit = new HashMap<>();
        Curtain(ServerPlayer p, Vec3 at, Vec3 through) {
            super(p, NewPowers.AURORA);
            this.at = at; this.through = through; across = StyleHits.right(through);
            stands(Piece.AURORA_CURTAIN, at, CURTAIN_TICKS);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            for (LivingEntity foe : StyleHits.foes(p, at.add(0, 1.5, 0), CURTAIN_WIDTH * .5 + 1)) {
                Vec3 d = foe.position().subtract(at);
                if (Math.abs(d.dot(through)) > .8 + foe.getBbWidth() * .5 || Math.abs(d.dot(across)) > CURTAIN_WIDTH * .5 || d.y > CURTAIN_HEIGHT || d.y < -2) continue;
                foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2, false, false, true), p);
                if (age - lit.getOrDefault(foe.getUUID(), -100) < 40) continue;
                lit.put(foe.getUUID(), age);
                Casts.hurt(p, foe, AuroraField.damage(p, 1));
                AuroraField.glow(p, foe, 200);
                for (LivingEntity friend : Casts.friends(p, at, 48, true)) if (friend instanceof ServerPlayer viewer) PrivateGlow.glow(viewer, foe, 200);
                // Aurora's light at night shows what hides in it.
                foe.removeEffect(MobEffects.INVISIBILITY);
                com.jayptucker.heroesevolved.shade.ShadeNodes.shown(foe);
                show(p, Piece.AURORA_RIPPLE, Casts.centre(foe), Casts.centre(foe).add(through), 1.2, null);
            }
            return age < CURTAIN_TICKS;
        }
        boolean crosses(Vec3 a, Vec3 b) { return through(at.add(0, CURTAIN_HEIGHT * .5, 0), through, a, b, CURTAIN_WIDTH * .5) != null; }
    }

    private static boolean curtain(ServerPlayer p) {
        Vec3 aim = StyleHits.level(p);
        Vec3 at = StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 12);
        Vec3 flat = at.subtract(p.position()).multiply(1, 0, 1);
        if (flat.length() < 3) at = p.position().add(aim.scale(3));
        at = StyleOps.ground(p.serverLevel(), at.add(0, .4, 0));
        Casts.stop(p, Curtain.class);
        Casts.start(new Curtain(p, at, aim));
        pose(p, ArmPose.AURORA_CAST, 18);
        show(p, Piece.AURORA_CURTAIN, at, at.add(aim), CURTAIN_WIDTH, null);
        sound(p, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, .7F);
        return true;
    }

    /** A ring of ribbons held in the air: what flies through it goes where its maker looks. */
    static final class Lens extends Casts.Cast {
        final Vec3 at, facing;
        private final Set<Integer> bent = new HashSet<>();
        Lens(ServerPlayer p, Vec3 at, Vec3 facing) { super(p, NewPowers.AURORA); this.at = at; this.facing = facing; stands(Piece.AURORA_LENS, at, LENS_TICKS); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, new net.minecraft.world.phys.AABB(at, at).inflate(6), s -> !s.isRemoved() && s.getDeltaMovement().lengthSqr() > .04)) {
                if (bent.contains(shot.getId())) continue;
                Vec3 met = through(at, facing, shot.position(), shot.position().add(shot.getDeltaMovement().scale(1.2)), LENS_RADIUS);
                if (met == null) continue;
                bent.add(shot.getId());
                shot.setPos(met);
                Shots.turn(shot, aim().subtract(met), Shots.hostile(p, shot) ? p : null);
                show(p, Piece.AURORA_RIPPLE, met, met.add(facing), 1.2, null);
                sound(p, met, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.8F);
            }
            return age < LENS_TICKS;
        }
        Vec3 aim() {
            LivingEntity foe = StyleHits.aimed(p, 48, .8);
            return foe != null ? Casts.centre(foe) : StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 48);
        }
    }

    private static boolean lens(ServerPlayer p) {
        Vec3 aim = p.getLookAngle(), eye = p.getEyePosition();
        Vec3 at = StyleHits.reach(p, eye, aim, 5.5).subtract(aim.scale(.6));
        Casts.stop(p, Lens.class);
        Casts.start(new Lens(p, at, aim));
        pose(p, ArmPose.AURORA_FIELD, 20);
        show(p, Piece.AURORA_LENS, at, at.add(aim), LENS_RADIUS, null);
        sound(p, at, SoundEvents.CONDUIT_AMBIENT_SHORT, 1.3F, 1.7F);
        return true;
    }

    /** Where a line crosses a disc, or null. */
    static Vec3 through(Vec3 centre, Vec3 facing, Vec3 a, Vec3 b, double radius) {
        double da = a.subtract(centre).dot(facing), db = b.subtract(centre).dot(facing);
        if (da * db > 0 || Math.abs(da - db) < 1e-6) return null;
        Vec3 at = a.lerp(b, da / (da - db));
        return at.distanceTo(centre) <= radius ? at : null;
    }

    /** Light meeting an Aurora's Lens or Curtain: where, whose, and (a Lens) where it is bent to. */
    public record Bent(Vec3 at, Vec3 towards, ServerPlayer owner, boolean lens) {}

    /** The first Lens or Curtain of {@code p} or a friend that light from {@code a} to {@code b} passes through, or null (Sunborn asks). */
    public static Bent bends(ServerPlayer p, Vec3 a, Vec3 b) {
        Bent first = null;
        double least = Double.MAX_VALUE;
        for (Lens l : Casts.all(Lens.class)) {
            if (l.level != p.serverLevel() || !friendly(p, l.p)) continue;
            Vec3 at = through(l.at, l.facing, a, b, LENS_RADIUS);
            if (at != null && at.distanceToSqr(a) < least) { least = at.distanceToSqr(a); first = new Bent(at, l.aim(), l.p, true); }
        }
        for (Curtain c : Casts.all(Curtain.class)) {
            if (c.level != p.serverLevel() || !friendly(p, c.p)) continue;
            Vec3 at = through(c.at.add(0, CURTAIN_HEIGHT * .5, 0), c.through, a, b, CURTAIN_WIDTH * .5);
            if (at != null && at.y < c.at.y + CURTAIN_HEIGHT && at.distanceToSqr(a) < least) { least = at.distanceToSqr(a); first = new Bent(at, b, c.p, false); }
        }
        return first;
    }
    private static boolean friendly(ServerPlayer p, ServerPlayer other) { return p == other || com.jayptucker.heroesevolved.team.Allies.allied(p, other); }

    /** Induction: iron thrown through your own Curtain or Lens comes out white-hot. */
    static boolean hot(ServerPlayer p, Vec3 a, Vec3 b) {
        if (!has(p, "induction")) return false;
        for (Curtain c : Casts.all(Curtain.class)) if (c.p == p && c.crosses(a, b)) return true;
        for (Lens l : Casts.all(Lens.class)) if (l.p == p && through(l.at, l.facing, a, b, LENS_RADIUS) != null) return true;
        return false;
    }

    // ---- Hang, Lift, Flux Tap, Solar Wind

    private static LivingEntity bound(ServerPlayer p) {
        return StyleHits.foes(p, p.position(), 20).stream().filter(t -> Captives.bound(t) && !Casts.boss(t))
                .min(Comparator.comparingDouble(t -> 1 - Casts.centre(t).subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()))).orElse(null);
    }

    static final class Hang extends Casts.Cast {
        private final LivingEntity foe; private final Vec3 from;
        Hang(ServerPlayer p, LivingEntity foe) {
            super(p, NewPowers.AURORA);
            this.foe = foe; from = foe.position();
            pose(p, ArmPose.AURORA_CALL, 160);
            show(p, Piece.AURORA_BOUND, foe.position(), foe.position().add(0, foe.getBbHeight(), 0), Math.max(.6, foe.getBbWidth()), foe, 60 | 1 << 8);
        }
        @Override protected boolean tick() {
            if (!foe.isAlive() || age > 160 || age > 8 && !Press.held(p, "aurora_hang") || age % 5 == 0 && !OverexertionService.drain(p, 1.1)) return false;
            Ribbons.hang(p, foe, from, age / 12.0);
            return true;
        }
        @Override protected void end() {
            ArmPosePayload.clear(p);
            if (foe.isAlive()) { Captives.free(foe); foe.setDeltaMovement(0, -.5, 0); foe.hurtMarked = true; }
        }
    }

    private static boolean lift(ServerPlayer p) {
        pose(p, ArmPose.AURORA_CALL, 20);
        for (LivingEntity t : Casts.friends(p, p.position(), 12, true)) {
            t.addEffect(new MobEffectInstance(MobEffects.JUMP, LIFT_TICKS, 3, false, false, true), p);
            t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, LIFT_TICKS, 0, false, false, true), p);
            show(p, Piece.AURORA_LEAP, t.position(), t.position().add(0, 1, 0), 1.4, t, 2);
        }
        sound(p, p.position(), SoundEvents.CONDUIT_ACTIVATE, 1, 1.4F);
        return true;
    }

    private static boolean tap(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        List<LivingEntity> iron = new ArrayList<>();
        for (LivingEntity t : StyleHits.foes(p, eye, 14)) {
            Vec3 to = Casts.centre(t).subtract(eye);
            if (Iron.armoured(t) && (to.normalize().dot(look) > .6 || to.length() < 2)) iron.add(t);
        }
        if (iron.isEmpty()) { say(p, "aurora.heroesevolved.no_armour"); return false; }
        pose(p, ArmPose.AURORA_PULL, 20);
        sound(p, p.position(), SoundEvents.TRIDENT_RETURN, 1.2F, .5F);
        for (LivingEntity t : iron) show(p, Piece.AURORA_PULL, hand(p), Casts.centre(t), t.getBbHeight() * .5, p, t.getId());
        Casts.start(new Casts.Cast(p, NewPowers.AURORA) {
            @Override protected boolean tick() {
                if (age < PULL_TEAR) return true;
                for (LivingEntity t : iron) if (t.isAlive()) {
                    Casts.hurt(p, t, AuroraField.damage(p, 2 + 1.2 * Iron.pieces(t)));
                    Casts.move(t, p.position().subtract(t.position()).normalize().scale(.35).add(0, .12, 0));
                    Lodes.LODES.pulled(p, Casts.centre(t), (2 + Iron.pieces(t)) * (com.jayptucker.heroesevolved.entropy.Places.rusted(t) ? 2 : 1));
                    Pull.strip(p, t);
                }
                return false;
            }
        });
        return true;
    }

    private static boolean wind(ServerPlayer p) {
        if (!Soaring.riding(p, Soaring.Kind.SURF) && !Soaring.toggle(p)) return false;
        Soaring.boost(p, SOLAR_WIND);
        Lodes.LODES.sync(p, true);
        shake(p, p.position(), 12, .3F, 8);
        sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_3.value(), 1, .7F);
        sound(p, p.position(), SoundEvents.TRIDENT_THUNDER.value(), .5F, 1.2F);
        return true;
    }

    /** Iron Rain: a Storm's Lodes come down on whoever was marked. */
    static void ironRain(ServerPlayer p, int lodes) {
        List<LivingEntity> marked = new ArrayList<>(StyleHits.foes(p, p.position(), 24).stream()
                .filter(t -> AuroraField.magnetized(t) || AuroraField.litBy(t) != null || Iron.armoured(t)).toList());
        if (marked.isEmpty()) marked.addAll(StyleHits.foes(p, p.position(), 14));
        if (marked.isEmpty()) { AuroraField.dropped(p, p.position(), lodes); return; }
        for (int i = 0; i < lodes; i++) {
            LivingEntity t = marked.get(i % marked.size());
            Casts.start(new LodeVolley.Blade(p, t.position().add(p.getRandom().nextGaussian() * 3, 14 + i * .4, p.getRandom().nextGaussian() * 3), Casts.centre(t), t, .3, false, 3, 0, 4 + i));
        }
    }

    // ---- The passives

    private static final Map<UUID, Long> CAUGHT = new HashMap<>();

    static void passive(ServerPlayer p, long now) {
        Vec3 heart = p.position().add(0, 1, 0);
        if (has(p, "bend")) for (Projectile shot : Shots.near(p, heart, 3.4)) {
            Vec3 v = shot.getDeltaMovement(), out = shot.position().subtract(heart);
            // Only what passes: a shot flying straight at the heart is Deflection Field's business.
            Vec3 aside = out.subtract(v.normalize().scale(out.dot(v.normalize())));
            if (aside.length() < .35 || aside.length() > 3) continue;
            Shots.counted(p, shot);
            shot.setDeltaMovement(v.add(aside.normalize().scale(v.length() * .16)).normalize().scale(v.length()));
            shot.hurtMarked = true;
            if (now % 3 == 0) show(p, Piece.AURORA_RIPPLE, shot.position(), shot.position().add(aside.normalize()), .6, null);
        }
        if (now % 4 == 0 && has(p, "catch")) for (LivingEntity t : Casts.friends(p, p.position(), 16, false)) {
            if (t.fallDistance < 4 || t.getDeltaMovement().y > -.5 || now - CAUGHT.getOrDefault(t.getUUID(), -1000L) < 60) continue;
            CAUGHT.put(t.getUUID(), now);
            t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false, true), p);
            StyleMotion.push(t, t.getDeltaMovement().multiply(1, .15, 1));
            t.resetFallDistance();
            show(p, Piece.AURORA_LEAP, t.position(), t.position().add(0, 1, 0), 1.6, t, 1);
            sound(p, t.position(), SoundEvents.CONDUIT_ACTIVATE, .8F, 1.7F);
        }
        boots(p, now);
    }

    /** Magnet Boots: found by jumping at a wall of iron while sneaking. Up iron walls, and along iron ceilings. */
    private static void boots(ServerPlayer p, long now) {
        if (!p.isShiftKeyDown() || p.onGround() || p.isInWater() || Soaring.ride(p) != null || !com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos feet = p.blockPosition();
        boolean ceiling = Iron.is(level.getBlockState(BlockPos.containing(p.getX(), p.getBoundingBox().maxY + .35, p.getZ())));
        boolean wall = false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Vec3 by = p.position().add(d.getStepX() * .55, .4, d.getStepZ() * .55);
            wall |= Iron.is(level.getBlockState(BlockPos.containing(by))) || Iron.is(level.getBlockState(BlockPos.containing(by.add(0, 1, 0))));
        }
        if (!wall && !ceiling) return;
        Techniques.find(p, NewPowers.AURORA, "magnet_boots");
        // Levitation is what the player's own client can move against smoothly; it lasts a blink at a time.
        p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 4, ceiling ? 0 : 3, false, false, false));
        p.resetFallDistance();
        if (now % 8 == 0) show(p, Piece.AURORA_ANCHOR, p.position(), p.position().add(0, 1, 0), .5, p);
    }

    /** Compass Needle: with a compass in hand a move leans a fold of aurora toward every iron thing near. */
    static void needles(ServerPlayer p) {
        if (!p.getMainHandItem().is(Items.COMPASS) && !p.getOffhandItem().is(Items.COMPASS)) return;
        Techniques.find(p, NewPowers.AURORA, "compass_needle");
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24), t -> t != p && Iron.armoured(t))) PrivateGlow.glow(p, t, 200);
        List<BlockPos> ores = new ArrayList<>();
        BlockPos feet = p.blockPosition();
        for (BlockPos at : BlockPos.betweenClosed(feet.offset(-20, -20, -20), feet.offset(20, 12, 20)))
            if (p.level().hasChunkAt(at) && p.level().getBlockState(at).is(BlockTags.IRON_ORES)) ores.add(at.immutable());
        ores.sort(Comparator.comparingDouble(at -> at.distSqr(feet)));
        // One fold to a vein: near neighbours point the same way.
        List<BlockPos> veins = new ArrayList<>();
        for (BlockPos ore : ores) { if (veins.size() >= 8) break; if (veins.stream().noneMatch(v -> v.distSqr(ore) < 16)) veins.add(ore); }
        for (BlockPos vein : veins)
            com.jayptucker.heroesevolved.network.SetPiecePayload.send(p.serverLevel(), Piece.AURORA_COMPASS, p.position(), Vec3.atCenterOf(vein), 1, p);
    }

    /** Nobody under a dome that carries Shelter of the World, or inside a Magnetosphere, is knocked about. */
    @SubscribeEvent
    public static void knocked(LivingKnockBackEvent event) {
        LivingEntity t = event.getEntity();
        if (t.level().isClientSide) return;
        if (Repulse.anchored(t)) { event.setCanceled(true); return; }
        for (Fields.Dome d : Fields.domes()) if (has(d.p, "shelter_of_the_world") && d.covers(t) && !Casts.foe(d.p, t)) { event.setCanceled(true); return; }
        for (AuroraUltimates.Magnetosphere m : AuroraUltimates.domes()) if (m.covers(t) && !Casts.foe(m.player, t)) { event.setCanceled(true); return; }
    }

    /** A heavy blow bucks the board. */
    @SubscribeEvent
    public static void struck(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getNewDamage() >= 7 && Soaring.riding(p, Soaring.Kind.SURF)) Soaring.buck(p);
    }

    static void forget(ServerPlayer p) { CAUGHT.remove(p.getUUID()); }
    static void clear() { CAUGHT.clear(); Ribbons.clear(); }
}
