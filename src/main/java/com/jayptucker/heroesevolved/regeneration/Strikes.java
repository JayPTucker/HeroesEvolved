package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Hands;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Move;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Out;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/** Indestructible: hit them with whatever they made you into. */
final class Strikes {
    private Strikes() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> Casts.start(new Slam(p));
            case SPRINT -> Casts.start(new Run(p));
            case SNEAK -> Casts.start(new Plant(p));
            case DODGE -> broken(p);
            default -> Casts.start(new Strike(p));
        }
        return true;
    }
    static ArmPose pose(Part part) { return switch (part) { case RIGHT_ARM -> ArmPose.REGEN_STRIKE; case LEFT_ARM -> ArmPose.REGEN_STRIKE_LEFT; case RIGHT_LEG, LEFT_LEG -> ArmPose.REGEN_KICK; case BODY -> ArmPose.REGEN_BARGE; }; }

    /** The newest one, now. Held, all the others after it, one at a time. */
    static final class Strike extends Hands {
        final List<Part> parts; int i;
        Strike(ServerPlayer p) {
            super(p);
            List<Part> grown = new ArrayList<>(Growths.GROWTHS.parts(p));
            grown.removeIf(part -> part.limb() != null && BodyService.missing(p, part.limb()));
            // With nothing grown it's a fist, and that's all it is.
            if (grown.isEmpty()) grown.add(BodyService.missing(p, BodyService.Limb.RIGHT_ARM) ? Part.BODY : Part.RIGHT_ARM);
            parts = grown;
            wind();
        }
        private void wind() {
            Part part = parts.get(i);
            RegenMoves.pose(p, pose(part), 12);
            Vec3 way = RegenMoves.forward(p);
            if (StyleHits.aimed(p, RegenGeometry.HIT_REACH + 2, .8) != null) StyleMotion.push(p, way.scale(.42).add(0, Math.min(0, p.getDeltaMovement().y), 0));
        }
        @Override protected boolean tick() {
            int at = i == 0 ? RegenGeometry.HIT : RegenGeometry.HIT + i * RegenGeometry.EACH;
            if (i > 0 && age == at - RegenGeometry.HIT + 1) wind();
            if (age < at) return true;
            hit(parts.get(i), i == 0 ? 1 : .7);
            i++;
            return i < parts.size() && (i > 1 || held(Move.STRIKE));
        }
        private void hit(Part part, double k) {
            LivingEntity t = StyleHits.aimed(p, RegenGeometry.HIT_REACH, .7);
            if (t == null) t = foesAhead(p, RegenGeometry.HIT_REACH);
            RegenMoves.sound(p, p.position(), SoundEvents.PLAYER_ATTACK_STRONG, .9F, .75F);
            if (t == null) return;
            double bare = Growths.GROWTHS.on(p, part).isEmpty() ? .6 : 1;
            RegenMoves.blow(p, t, part, RegenMoves.power(p) * k * bare, RegenMoves.away(p.position(), t.position(), RegenMoves.forward(p)));
            CameraShakePayload.sendAround(level, t.position(), 8, .18F, 4);
        }
    }
    private static LivingEntity foesAhead(ServerPlayer p, double reach) {
        Vec3 way = RegenMoves.forward(p);
        return RegenMoves.foes(p, RegenMoves.middle(p), reach).stream().filter(t -> RegenMoves.away(p.position(), t.position(), way).dot(way) > .5 && StyleHits.exposed(p, p.getEyePosition(), RegenMoves.middle(t)))
                .min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }

    /** Splinters: a bit of it stays in them, and does it again, and again. */
    static void splinter(ServerPlayer p, LivingEntity t, List<Growth> of, double damage, Vec3 way) {
        if (of.isEmpty() || !RegenMoves.has(p, RegenSkills.SPLINTERS) || Casts.running(p, Strike.class) == null && Casts.running(p, Run.class) == null && Casts.running(p, Slam.class) == null) return;
        for (int i = 1; i <= 2; i++) RegenMoves.after(p, RegenGeometry.SPLINTER * i, () -> {
            if (!t.isAlive() || t.level() != p.level()) return;
            StyleHits.hurt(p, t, (float) (damage * .3));
            for (Growth g : of) if (g != Growth.BONE && t.isAlive()) RegenMoves.leave(p, t, g, .6, way);
            Vec3 at = RegenMoves.middle(t);
            RegenMoves.show(p, Piece.REGEN_BLOW, at, at.add(0, 1, 0), .5, null, Mends.seed(of));
        });
    }

    // ---- In the air
    /** Down on it, whatever they are. The further it was, the wider it is. */
    static final class Slam extends Out {
        final double from; double top;
        Slam(ServerPlayer p) {
            super(p);
            from = top = p.getY();
            StyleMotion.push(p, RegenMoves.forward(p).scale(.35).add(0, -.9, 0));
            RegenMoves.pose(p, ArmPose.REGEN_LEAP, 14);
            RegenMoves.sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, .5F);
        }
        @Override protected boolean tick() {
            top = Math.max(top, p.getY());
            if (p.onGround() || age > 200) { land(p, top - p.getY()); return false; }
            if (p.isInWater()) return false;
            if (age % 8 == 0) RegenMoves.pose(p, ArmPose.REGEN_LEAP, 14);
            return true;
        }
    }
    static boolean slamming(ServerPlayer p) { return Casts.running(p, Slam.class) != null; }
    static void land(ServerPlayer p, double fell) {
        double r = RegenGeometry.slam(fell), damage = Math.min(18, 4 + .8 * RegenMoves.tier(p) + fell * .6);
        List<Growth> of = Growths.GROWTHS.kinds(p);
        Vec3 at = p.position();
        for (LivingEntity t : RegenMoves.foes(p, at.add(0, .5, 0), r)) RegenMoves.blow(p, t, of, damage, RegenMoves.away(at, t.position(), RegenMoves.forward(p)));
        RegenMoves.show(p, Piece.REGEN_SLAM, at, at, r, null, Mends.seed(of));
        RegenMoves.pose(p, ArmPose.REGEN_LAND, 14);
        RegenMoves.sound(p, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, .8F);
        RegenMoves.sound(p, at, SoundEvents.BONE_BLOCK_BREAK, 1, .6F);
        CameraShakePayload.sendAround(p.serverLevel(), at, 20, (float) Math.min(1.2, .4 + fell / 40), 10);
        p.resetFallDistance();
    }

    // ---- Sprinting
    /** Head down. Doors, fences and people. */
    static final class Run extends Hands {
        final Vec3 way = RegenMoves.forward(p); final boolean ball = RegenMoves.has(p, RegenSkills.WRECKING_BALL);
        final double far = ball ? RegenGeometry.RUN_FAR : RegenGeometry.RUN; final Set<LivingEntity> hit = new HashSet<>(); double gone; Vec3 last = p.position(); int stuck;
        Run(ServerPlayer p) { super(p); RegenMoves.pose(p, ArmPose.REGEN_CHARGE, 12); RegenMoves.sound(p, p.position(), SoundEvents.RAVAGER_ATTACK, .8F, 1.2F); }
        @Override protected boolean tick() {
            if (age % 8 == 0) RegenMoves.pose(p, ArmPose.REGEN_CHARGE, 12);
            through();
            StyleMotion.push(p, way.scale(RegenGeometry.RUN_SPEED).add(0, p.onGround() ? -.08 : Math.min(0, p.getDeltaMovement().y), 0));
            Vec3 now = p.position();
            double step = now.subtract(last).horizontalDistance();
            last = now;
            gone += RegenGeometry.RUN_SPEED;
            stuck = step < .1 && age > 2 ? stuck + 1 : 0;
            Vec3 front = RegenMoves.middle(p).add(way.scale(.9));
            for (LivingEntity t : RegenMoves.foes(p, front, RegenGeometry.RUN_WIDE)) if (hit.add(t)) {
                Vec3 side = RegenMoves.away(p.position(), t.position(), way);
                RegenMoves.blow(p, t, Growths.GROWTHS.on(p, Part.BODY), RegenMoves.power(p) * .8, ball ? way : side.add(way).normalize());
            }
            // The ball takes them along with it.
            if (ball) for (LivingEntity t : hit) if (t.isAlive() && !Casts.boss(t) && t.distanceToSqr(p) < 9) StyleMotion.push(t, way.scale(RegenGeometry.RUN_SPEED).add(0, .04, 0));
            if (gone < far && stuck < 3) return true;
            StyleMotion.push(p, way.scale(.25).add(0, p.getDeltaMovement().y, 0));
            return false;
        }
        /** Only what's thin, and only where they're allowed to build. */
        private void through() {
            AABB box = p.getBoundingBox().move(way.scale(RegenGeometry.RUN_SPEED)).inflate(.1, 0, .1).expandTowards(way.scale(.6));
            for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(box.minX, p.getY() + .1, box.minZ), BlockPos.containing(box.maxX, p.getY() + 1.7, box.maxZ))) {
                BlockPos b = at.immutable();
                if (!thin(level.getBlockState(b)) || !WorldMutationPolicy.canEdit(p, level, b)) continue;
                level.destroyBlock(b, true, p);
            }
        }
    }
    static boolean thin(BlockState s) {
        return s.is(BlockTags.WOODEN_DOORS) || s.is(BlockTags.WOODEN_FENCES) || s.is(BlockTags.FENCE_GATES) || s.is(BlockTags.WOODEN_TRAPDOORS) || s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES) || s.is(BlockTags.LEAVES)
                || s.is(net.minecraft.world.level.block.Blocks.COBWEB) || s.is(net.minecraft.world.level.block.Blocks.BAMBOO);
    }

    // ---- Sneaking
    /** Feet in the ground, chin down. Nothing moves them, nothing gets past them, and what's shot past them ends in them. */
    static final class Plant extends Hands {
        Plant(ServerPlayer p) {
            super(p);
            RegenMoves.pose(p, ArmPose.REGEN_BRACE, 14);
            RegenMoves.show(p, Piece.REGEN_PLANT, p.position(), p.position().add(RegenMoves.forward(p)), RegenGeometry.PLANTED / 20F, p);
            RegenMoves.sound(p, p.position(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1, .7F);
        }
        @Override protected boolean tick() {
            if (age % 8 == 0) RegenMoves.pose(p, ArmPose.REGEN_BRACE, 14);
            p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
            if (age % 2 == 0) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 4, 6, false, false, false));
            Vec3 mid = RegenMoves.middle(p);
            if (age % 5 == 0) for (LivingEntity t : RegenMoves.foes(p, mid, RegenGeometry.PLANT)) if (!Casts.boss(t)) StyleHits.shove(t, RegenMoves.away(p.position(), t.position(), RegenMoves.forward(p)).scale(.55).add(0, .1, 0));
            for (Projectile shot : Shots.near(p, mid, RegenGeometry.PLANT + 1)) if (Shots.hostile(p, shot) && Shots.meets(shot, mid, RegenGeometry.PLANT) != null) Shots.turn(shot, mid.subtract(shot.position()).normalize(), null);
            return age < RegenGeometry.PLANTED;
        }
        @Override protected void end() { p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN); }
    }

    // ---- After a Brace
    /** All of it, through one hand, and the hand doesn't survive it. */
    static void broken(ServerPlayer p) {
        LivingEntity t = RegenMoves.attacker(p, RegenGeometry.HIT_REACH + 1);
        Vec3 way = t == null ? RegenMoves.forward(p) : RegenMoves.away(p.position(), t.position(), RegenMoves.forward(p));
        List<Growth> of = Growths.GROWTHS.on(p, Part.RIGHT_ARM);
        RegenMoves.pose(p, ArmPose.REGEN_HAYMAKER, 12);
        if (t != null) {
            RegenMoves.blow(p, t, of, RegenMoves.power(p) * 1.9, way);
            if (!Casts.boss(t)) Casts.hurl(p, t, way.scale(1.3).add(0, .4, 0), 3);
            RegenMoves.show(p, Piece.REGEN_SLAM, t.position(), t.position(), 2, null, Mends.seed(of));
            CameraShakePayload.sendAround(p.serverLevel(), t.position(), 14, .4F, 7);
        }
        RegenMoves.pay(p, 2);
        BodyService.shatter(p, BodyService.Limb.RIGHT_ARM, 20, 60);
        RegenMoves.sound(p, p.position(), SoundEvents.BONE_BLOCK_BREAK, 1.6F, .5F);
    }
}
