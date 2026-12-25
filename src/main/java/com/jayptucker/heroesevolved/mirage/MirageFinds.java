package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.mirage.MirageService.Move;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/** Mirage's seven hidden techniques: Beware of the Dog, Oasis, In the Picture, Eyes Up, Cock Crow, Two Liars and Make Yourself at Home. */
final class MirageFinds {
    static final int DAWN = 200, HUNG = 240, HOME = 100, EYES = 10;
    private static final float UP = -72;
    private static final class Notes { long upSince = -1000, homeSince = -1; boolean up; }
    private static final Map<UUID, Notes> NOTES = new HashMap<>();

    private MirageFinds() {}

    private static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, NewPowers.MIRAGE, technique); }
    private static Notes notes(ServerPlayer p) { return NOTES.computeIfAbsent(p.getUUID(), id -> new Notes()); }

    /** What a key does instead of its own move, where the conditions meet. */
    static boolean instead(ServerPlayer p, Move move, Press how) {
        if (Casts.running(p, Hanging.class) != null) { Casts.stop(p, Hanging.class); }
        if (how != Press.TAP) return false;
        if (move == Move.CRY_WOLF) return crow(p) || dog(p);
        return move == Move.FALSE_FRONT && (picture(p) || oasis(p));
    }

    // ---- Beware of the Dog

    /** Under a sign, until morning: it isn't there, but it barks when something comes, and most things turn round. */
    private static boolean dog(ServerPlayer p) {
        // A sign has no collision, so the shape is what the look is asked about.
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(p.getLookAngle().scale(8)), net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK || !p.level().getBlockState(hit.getBlockPos()).is(BlockTags.ALL_SIGNS)) return false;
        Vec3 way = p.position().subtract(Vec3.atCenterOf(hit.getBlockPos())).multiply(1, 0, 1).normalize();
        Vec3 at = ground(p.level(), Vec3.atCenterOf(hit.getBlockPos()).add(way.scale(.9)), .5, 5, p.getY());
        for (Lie l : Lies.of(p)) if (l.shape == Shape.DOG) l.end(LiePayload.FADED);
        find(p, "beware_of_the_dog");
        Lie dog = new Lie(p, Shape.DOG, at, yaw(way));
        long day = p.level().getDayTime() % 24_000;
        dog.life = (int) Math.max(1200, 23_500 - day);
        dog.mover = () -> {
            if (dog.age % 30 != 3 || dog.isTrue()) return;
            for (LivingEntity t : dog.watchers) if (flat(t.position(), dog.at) < 12) {
                dog.face(t.position(), 180);
                dog.surer(1);
                sound(p, dog.at, dog.age % 60 < 30 ? SoundEvents.WOLF_AMBIENT : SoundEvents.WOLF_GROWL, 1.6F, .8F);
                return;
            }
        };
        Lies.tellFree(p, dog);
        pose(p, ArmPose.MIRAGE_SHOW, 16);
        sound(p, at, SoundEvents.WOLF_GROWL, 1, .7F);
        return true;
    }

    // ---- Oasis

    private static boolean oasis(ServerPlayer p) {
        BlockHitResult hit = looked(p, 24);
        long day = p.level().getDayTime() % 24_000;
        if (hit == null || day < 4000 || day > 8000 || p.level().isRaining() || !p.level().getBlockState(hit.getBlockPos()).is(BlockTags.SAND) || !Belief.hot(p.level(), hit.getLocation()) || !Belief.open(p.level(), hit.getLocation().add(0, 1, 0))) return false;
        BlockPos at = Picture.footing(p.level(), hit.getBlockPos().above());
        find(p, "oasis");
        Lie l = FalseFront.built(p, Shape.OASIS, Picture.oasis(p.level(), at), Vec3.atBottomCenterOf(at), p.getYRot());
        if (l == null) return false;
        l.surer(Math.max(0, 1 - l.belief));
        pose(p, ArmPose.MIRAGE_PIT, 20);
        sound(p, l.at, SoundEvents.WATER_AMBIENT, 1.4F, 1);
        return true;
    }

    // ---- In the Picture

    private static boolean picture(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Painting best = null; double least = 64;
        for (Painting at : p.level().getEntitiesOfClass(Painting.class, p.getBoundingBox().inflate(7))) {
            var on = at.getBoundingBox().inflate(.06).clip(eye, eye.add(look.scale(7)));
            if (on.isPresent() && on.get().distanceToSqr(eye) < least) { least = on.get().distanceToSqr(eye); best = at; }
        }
        if (best == null) return false;
        find(p, "in_the_picture");
        Casts.start(new Hanging(p, best));
        return true;
    }
    /** In the painting: nobody looks there. Moving, striking or being struck brings them out. */
    static final class Hanging extends Casts.Cast {
        private final Painting in;
        private final Vec3 from;
        Hanging(ServerPlayer p, Painting in) {
            super(p, NewPowers.MIRAGE); this.in = in; from = p.position();
            flag(p, PAINTED, true);
            Vec3 out = Vec3.atLowerCornerOf(in.getDirection().getNormal());
            show(p, Piece.MIR_PAINTED, in.getBoundingBox().getCenter().add(out.scale(.06)), in.getBoundingBox().getCenter().add(out), 1, p, HUNG);
            sound(p, in.position(), SoundEvents.PAINTING_PLACE, 1, .7F);
            for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> m.getTarget() == p)) if (!Casts.boss(mob)) { mob.setTarget(null); mob.getNavigation().stop(); }
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() { return age < HUNG && in.isAlive() && p.position().distanceToSqr(from) < 1 && !p.swinging && p.hurtTime == 0; }
        @Override protected void end() {
            flag(p, PAINTED, false);
            show(p, Piece.CAST_OVER, in.getBoundingBox().getCenter(), new Vec3(HUNG, 0, 0), 1, null, Piece.MIR_PAINTED.ordinal());
            sound(p, in.position(), SoundEvents.PAINTING_BREAK, .8F, 1.2F);
        }
    }

    // ---- Cock Crow

    private static boolean crow(ServerPlayer p) {
        long day = p.level().getDayTime() % 24_000;
        if (!p.getMainHandItem().is(Items.EGG) && !p.getOffhandItem().is(Items.EGG) || day < 13_000 || day > 23_000 || !p.level().dimensionType().hasSkyLight() || Casts.running(p, Crowing.class) != null) return false;
        find(p, "cock_crow");
        Casts.start(new Crowing(p));
        return true;
    }
    /** The sky goes pale in the east, and everything that burns by day runs for the shade. For ten seconds, anyway. */
    static final class Crowing extends Casts.Cast {
        private final Vec3 at;
        Crowing(ServerPlayer p) {
            super(p, NewPowers.MIRAGE); at = p.position();
            pose(p, ArmPose.MIRAGE_SKY, 24);
            stands(Piece.MIR_DAWN, at, DAWN);
            show(p, Piece.MIR_DAWN, at, at.add(1, 0, 0), 1, null);
            sound(p, at, SoundEvents.CHICKEN_AMBIENT, 2, .6F); sound(p, at, SoundEvents.GOAT_SCREAMING_AMBIENT, .7F, 1.8F);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (age == 6) sound(p, at, SoundEvents.CHICKEN_HURT, 2, .55F);
            if (age % 10 == 1) for (PathfinderMob mob : level.getEntitiesOfClass(PathfinderMob.class, new AABB(at, at).inflate(32, 12, 32), m -> m.isAlive() && m.getType().is(EntityTypeTags.UNDEAD) && !m.fireImmune() && !Casts.boss(m) && Casts.foe(p, m))) {
                mob.setTarget(null);
                Vec3 shade = shade(mob);
                mob.getNavigation().moveTo(shade.x, shade.y, shade.z, 1.4);
            }
            return age < DAWN;
        }
        /** Under a roof or a tree if there is one near, or only away. */
        private Vec3 shade(PathfinderMob mob) {
            BlockPos here = mob.blockPosition();
            for (int i = 0; i < 14; i++) {
                BlockPos to = here.offset(mob.getRandom().nextInt(21) - 10, mob.getRandom().nextInt(5) - 2, mob.getRandom().nextInt(21) - 10);
                if (level.isLoaded(to) && !level.canSeeSky(to) && level.getBlockState(to).isAir() && level.getBlockState(to.below()).isSolid()) return Vec3.atBottomCenterOf(to);
            }
            Vec3 out = mob.position().subtract(at).multiply(1, 0, 1);
            return mob.position().add((out.lengthSqr() < .1 ? new Vec3(1, 0, 0) : out.normalize()).scale(10));
        }
    }
    static boolean dawned(Level level, LivingEntity t) { for (Crowing c : Casts.all(Crowing.class)) if (c.level == level && t.getType().is(EntityTypeTags.UNDEAD) && t instanceof Enemy && !Casts.boss(t) && c.at.distanceToSqr(t.position()) < 32 * 32) return true; return false; }

    // ---- Eyes Up, Two Liars, Make Yourself at Home

    /** They looked straight up just before they hit the ground: they never believed in the fall. */
    static boolean eyesUp(ServerPlayer p) {
        Notes n = NOTES.get(p.getUUID());
        if (n == null || !wields(p) || p.getXRot() > UP || p.level().getGameTime() - n.upSince > EYES) return false;
        find(p, "eyes_up");
        show(p, Piece.MIR_OPENS, p.position(), p.position().add(0, .1, .1), 1, p);
        sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, .8F);
        return true;
    }

    static void tick(ServerPlayer p) {
        Notes n = notes(p);
        boolean up = p.getXRot() < UP;
        if (up && !n.up) n.upSince = p.level().getGameTime();
        n.up = up;
        if (p.tickCount % 5 != 0) return;
        liars(p);
        Lie house = Lies.house(p);
        if (house == null || !p.isCrouching() && !p.isPassenger()) { n.homeSince = -1; return; }
        if (n.homeSince < 0) { n.homeSince = p.level().getGameTime(); return; }
        if (p.level().getGameTime() - n.homeSince < HOME) return;
        n.homeSince = -1;
        find(p, "make_yourself_at_home");
        Shimmers.SHIMMERS.allHome(p);
        sound(p, p.position(), SoundEvents.CAMPFIRE_CRACKLE, 1.4F, 1); sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.4F);
    }
    /** They've each been told about it, so it must be so. */
    private static void liars(ServerPlayer p) {
        List<Lie> mine = Lies.of(p).stream().filter(l -> !l.isTrue() && !l.shape.heard() && l.belief < STEPS && l.age > FORMS && l.shape != Shape.IMAGE).toList();
        if (mine.isEmpty()) return;
        for (var pool : Shimmers.SHIMMERS.pools()) {
            ServerPlayer other = pool.player;
            if (other == p || other.level() != p.level() || !wields(other) || !Lies.friend(p, other) || other.distanceToSqr(p) > 64 * 64) continue;
            for (Lie l : mine) if (looks(p, l) && looks(other, l)) {
                find(p, "two_liars"); find(other, "two_liars");
                l.surer(STEPS);
                show(p, Piece.MIR_BETWEEN, other.getEyePosition(), l.heart(), 1, other);
            }
        }
    }
    private static boolean looks(ServerPlayer p, Lie l) { return l.heart().distanceTo(p.getEyePosition()) < 48 && l.heart().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()) > .985; }

    static void forget(ServerPlayer p) { NOTES.remove(p.getUUID()); }
    static void clear() { NOTES.clear(); }
}
