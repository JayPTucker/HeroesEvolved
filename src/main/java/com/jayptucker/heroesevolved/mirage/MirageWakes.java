package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.intro.Assailant;
import com.jayptucker.heroesevolved.intro.AwakeningScene;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.mirage.MirageMotion.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/**
 * How a Mirage wakes: they throw up their hands and shut their eyes, and nothing comes. There is a wall there. It is
 * walking along it, feeling for the end. They put a hand out to it, the hand goes straight through, and it falls to pieces.
 */
public final class MirageWakes implements AwakeningScene {
    /** When there is a wall, when the blow finds it, and how long afterwards they have it to themselves. */
    static final int STANDS = 7, LANDS = 14;
    public static final int RELEASES = 46;
    /** How far in front of them it is: an arm's length and the thickness of nothing. */
    private static final double OFF = 1.55;
    /** How long after the release it falls to pieces: once the hand has been through it, and while there is still somebody watching. */
    private static final int FALLS = 36;

    private static final class Scene { Assailant foe; Lie wall; Vec3 way; Direction to; final java.util.List<Mob> rest = new java.util.ArrayList<>(); }
    private final Map<UUID, Scene> scenes = new HashMap<>();

    @Override public boolean ends(Danger.Peril peril) { return false; }

    @Override public void begin(Who who) {
        Scene s = new Scene();
        s.foe = Assailant.of(who, 14);
        s.way = way(who, s.foe);
        s.to = Direction.getNearest(s.way.x, 0, s.way.z);
        scenes.put(who.owner().getUUID(), s);
        Shimmers.SHIMMERS.fill(who.owner());
    }

    /** The way whoever it is came from, on the level. */
    private static Vec3 way(Who who, Assailant foe) {
        Vec3 from = foe.from(), way = from == null ? who.facing() : from.subtract(who.saved().position()).multiply(1, 0, 1);
        return way.lengthSqr() < 1e-3 ? who.facing() : way.normalize();
    }

    @Override public void charge(Who who, int age) {
        ServerPlayer p = who.owner();
        Scene s = scenes.get(p.getUUID());
        if (s == null) return;
        // It comes as far as where the wall will be, and swings at them through it.
        if (s.foe.here() && s.foe.bomb == null && age <= LANDS) s.foe.comes(p, s.wall == null ? who.saved().position() : before(who, s), who.saved().getBbHeight(), age, LANDS);
        room(who, s);
        if (age == STANDS) stands(who, s);
        if (age == LANDS && s.wall != null && s.foe.here() && s.foe.bomb == null) {
            Vec3 on = s.wall.at.add(0, 1.35, 0);
            sound(p, on, SoundEvents.SHIELD_BLOCK, .7F, .7F);
            show(p, Piece.MIR_KNOCK, on, on.add(s.way), 1, null);
        }
        if (age > LANDS + 2) feels(s, age);
    }
    /** Where it stands. (Never on their own toes: it is the second block along.) */
    private static BlockPos where(Who who, Scene s) { return BlockPos.containing(who.saved().position().add(Vec3.atLowerCornerOf(s.to.getNormal()).scale(OFF + .5)).add(0, .3, 0)); }
    /**
     * Whoever is crowding them gives it room. The one that swung is let up to it and no nearer; those beside it stop behind
     * that one; and any at their back fall away a few steps. (Left alone they stood in the middle of the wall as it came,
     * and found it out before anybody had seen it.) Bosses and players go where they like.
     */
    private static void room(Who who, Scene s) {
        LivingEntity saved = who.saved();
        for (LivingEntity t : who.threats(6)) if (t instanceof Mob mob && mob != s.foe.body && mob != s.foe.bomb && !Casts.boss(mob) && !s.rest.contains(mob)) s.rest.add(mob);
        Vec3 out = Vec3.atLowerCornerOf(s.to.getNormal()), side = Vec3.atLowerCornerOf(s.to.getClockWise().getNormal()), wall = Vec3.atBottomCenterOf(where(who, s));
        if (s.foe.here() && s.foe.bomb == null && s.foe.body instanceof Mob mob && !Casts.boss(mob) && mob.position().subtract(wall).dot(out) < .8 + mob.getBbWidth() / 2)
            goes(mob, wall.add(side.scale(Math.clamp(mob.position().subtract(wall).dot(side), -1.6, 1.6))).add(out.scale(.95 + mob.getBbWidth() / 2)));
        int at = 0;
        for (Mob mob : s.rest) {
            if (!mob.isAlive() || mob.isRemoved()) continue;
            Vec3 off = mob.position().subtract(saved.position()).multiply(1, 0, 1);
            if (off.dot(out) > -.3) { goes(mob, wall.add(side.scale((at % 2 == 0 ? 1.3 : -1.3) * (1 + at / 2 * .8))).add(out.scale(2.6 + at / 2 * .9))); at++; }
            else if (off.length() < 4.6) goes(mob, saved.position().add(off.normalize().scale(4.8)));
            else goes(mob, mob.position());
            mob.getLookControl().setLookAt(wall.x, wall.y + 1.4, wall.z, 40, 40);
        }
    }
    private static void goes(Mob mob, Vec3 to) {
        Vec3 d = to.subtract(mob.position()).multiply(.35, 0, .35);
        if (d.length() > .55) d = d.normalize().scale(.55);
        mob.getNavigation().stop();
        mob.setDeltaMovement(d.x, mob.getDeltaMovement().y, d.z);
        mob.hurtMarked = true;
    }
    /** What stands there: a wall across the way it was coming, of whatever is under their feet. */
    private void stands(Who who, Scene s) {
        ServerPlayer p = who.owner();
        LivingEntity saved = who.saved();
        BlockPos at = where(who, s);
        BlockState of = p.serverLevel().getBlockState(BlockPos.containing(saved.getX(), saved.getY() - .4, saved.getZ()));
        if (!of.isSolidRender(p.level(), at) || of.hasBlockEntity()) of = Blocks.STONE_BRICKS.defaultBlockState();
        Picture w = Picture.wall(p.level(), Picture.footing(p.level(), at), s.to, of, false);
        if (w.refused()) return;
        Lie l = new Lie(p, Shape.WALL, Vec3.atBottomCenterOf(at), s.to.toYRot());
        l.picture = w;
        l.staged = true;
        l.belief = MirageGeometry.STEPS;
        s.wall = Lies.tellFree(p, l);
        l.belief = MirageGeometry.STEPS;
        for (LivingEntity t : who.threats(16)) if (Casts.foe(p, t)) l.watchers.add(t);
        sound(p, l.at, SoundEvents.AMETHYST_BLOCK_CHIME, .8F, .6F);
    }
    private static Vec3 before(Who who, Scene s) { return s.wall.at.add(s.way.scale(-.3)); }

    /** Along it, one way and then the other, with its face to the stones. */
    private static void feels(Scene s, int age) {
        if (s.wall == null || s.wall.ended() || !s.foe.here() || s.foe.bomb != null || !(s.foe.body instanceof Mob mob) || Casts.boss(mob)) return;
        if (mob.position().distanceTo(s.wall.at) > 7) return;
        Vec3 side = Vec3.atLowerCornerOf(s.to.getClockWise().getNormal()), out = Vec3.atLowerCornerOf(s.to.getNormal());
        double across = 1.7 * Math.sin((age - LANDS) * .075);
        Vec3 to = s.wall.at.add(side.scale(across)).add(out.scale(.95 + mob.getBbWidth() / 2)), d = to.subtract(mob.position()).multiply(1, 0, 1);
        mob.getNavigation().stop();
        mob.setDeltaMovement(MirageGeometry.flat(to, mob.position()) < .05 ? 0 : d.x * .3, mob.getDeltaMovement().y, d.z * .3);
        mob.hurtMarked = true;
        Vec3 look = s.wall.at.add(side.scale(across + .9 * Math.signum(Math.cos((age - LANDS) * .075))));
        mob.getLookControl().setLookAt(look.x, look.y + 1.2, look.z, 40, 40);
        if (age % 9 == 0) { s.wall.p.serverLevel().playSound(null, mob.blockPosition(), SoundEvents.STONE_HIT, net.minecraft.sounds.SoundSource.HOSTILE, .6F, .8F); mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true); }
    }

    @Override public void release(Who who) {
        ServerPlayer p = who.owner();
        Shimmers.SHIMMERS.fill(p);
        Scene s = scenes.get(p.getUUID());
        // With nobody there, it is still a wall where there wasn't one.
        if (s != null && s.wall == null) stands(who, s);
        show(p, Piece.MIR_AWAKEN, p.position(), s == null || s.wall == null ? p.position().add(who.facing().scale(2)) : s.wall.at, 1, p);
        sound(p, p.position(), SoundEvents.BREEZE_IDLE_GROUND, .8F, .8F);
    }
    @Override public void after(Who who, int tick) {
        ServerPlayer p = who.owner();
        Scene s = scenes.get(p.getUUID());
        if (s == null || s.wall == null || s.wall.ended()) return;
        room(who, s);
        feels(s, AWAKENED + tick);
        int touches = (int) TOUCHES - AWAKENED, through = (int) THROUGH - AWAKENED;
        if (tick == touches - 6 && !who.ally()) faces(p, s);
        if (tick == through - 2) {
            Vec3 on = s.wall.at.add(Vec3.atLowerCornerOf(s.to.getNormal()).scale(-.5)).add(0, 1.25, 0);
            show(p, Piece.MIR_TOUCH, on, on.add(s.way), 1, p, s.wall.id & 4095);
            sound(p, on, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 1.3F);
        }
        if (tick == FALLS) s.wall.end(com.jayptucker.heroesevolved.network.LiePayload.FOUND);
    }
    /** They look at it: straight, and level. */
    private static void faces(ServerPlayer p, Scene s) {
        float yaw = s.to.toYRot();
        p.setYRot(yaw); p.setYHeadRot(yaw); p.setXRot(0);
        if (p.connection != null) p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, 0);
    }
    @Override public void over(ServerPlayer p, boolean whole) {
        Scene s = scenes.remove(p.getUUID());
        // Cut short, it was never there either.
        if (s != null && s.wall != null && !s.wall.ended()) s.wall.end(com.jayptucker.heroesevolved.network.LiePayload.FADED);
    }

    /** The frame both shots are set in: square to the wall, or a camera beside them could be on the wrong side of it. */
    private Vec3 square(Who who) {
        Scene s = scenes.get(who.owner().getUUID());
        if (s != null) return Vec3.atLowerCornerOf(s.to.getNormal());
        Vec3 way = way(who, Assailant.of(who, 14));
        return Vec3.atLowerCornerOf(Direction.getNearest(way.x, 0, way.z).getNormal());
    }
    /** From beside them, on their own side of it: the arms over the face, and the gap in front where the blow should be. */
    @Override public Ultimates.Cam charging(Who who, int ticks) {
        int by = who.side();
        return Ultimates.Cam.of(who.frame(), square(who)).key(0, 1.3, 2.5 * by, 1.5, .3, 0, 1.3).key(STANDS, .7, 2.9 * by, 1.45, .7, 0, 1.25).key(LANDS + 4, .5, 3.5 * by, 1.9, 1.2, 0, 1.15).key(ticks, .2, 4 * by, 2.5, 1.5, 0, 1.05);
    }
    /** Back in to their eyes as they open, and then along the arm. */
    @Override public Ultimates.Cam releasing(Who who, int hold) {
        if (who.ally() && who.ward().distanceTo(who.owner()) > 3) return null;
        int by = who.side();
        return Ultimates.Cam.of(who.frame(), square(who)).key(0, 1.25, 1.1 * by, 1.62, 0, 0, 1.52).key(10, 1.2, 1.2 * by, 1.62, .1, 0, 1.5)
                .key(18, .1, 1.7 * by, 1.6, 1.3, 0, 1.3).key(26, .2, 1.6 * by, 1.55, 1.5, 0, 1.3).key(Math.max(36, hold), -1.4, 2.6 * by, 2, 1.8, 0, 1.2);
    }
}
