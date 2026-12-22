package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * Go On Ahead: the shadow sent off without its owner, up to 48 blocks, round corners and under doors, seeing what it sees.
 * Their body stands where it was; their own client steers the shadow and looks out of it ({@code client/ClientShade}).
 * Pressed again, they are there.
 */
public final class Scout extends Casts.Cast {
    public static final double FAR = 48;
    private static final int LONGEST = 600;
    private Vec3 at;
    private final Vec3 stood;
    private Direction face = Direction.UP;
    private boolean there;

    private Scout(ServerPlayer p) {
        super(p, NewPowers.SHADE);
        at = Shadows.fall(p).foot(); stood = p.position();
        pose(p, ArmPose.SHADE_AHEAD, LONGEST);
        show(p, Piece.SHADE_HOLE, at, at.add(0, 1, 0), .8, p);
        sound(p, at, SoundEvents.WOOL_BREAK, .8F, .5F);
        Marks.SCOUT.on(p, face.get3DDataValue(), 30, at);
    }

    static boolean start(ServerPlayer p) {
        Scout running = Casts.running(p, Scout.class);
        if (running != null) { running.there = true; return true; }
        if (Under.is(p) || Umbra.UMBRA.home(p) <= 0) return false;
        Casts.start(new Scout(p));
        return true;
    }
    static boolean out(ServerPlayer p) { return Casts.running(p, Scout.class) != null; }

    /** Its owner's client has steered it there. */
    public static void crawl(ServerPlayer p, Vec3 at, int face) {
        Scout s = Casts.running(p, Scout.class);
        if (s == null || at.distanceToSqr(s.at) > 16 || at.distanceToSqr(s.stood) > (FAR + 2) * (FAR + 2) || !Crawl.open(p.level(), at, Direction.from3DDataValue(face))) return;
        s.at = at; s.face = Direction.from3DDataValue(face);
    }

    @Override protected boolean tick() {
        if (there) { arrive(); return false; }
        OverexertionService.drain(p, .1);
        if (age % 10 == 0) Marks.SCOUT.on(p, face.get3DDataValue(), 30, at);
        // The body is only standing there: a step or a blow calls it back.
        return age < LONGEST && p.position().distanceToSqr(stood) < 1 && p.hurtTime < 9;
    }

    private void arrive() {
        Vec3 stand = Under.stand(p, at, face);
        if (stand == null) { say(p, "shade.heroesevolved.no_room"); return; }
        show(p, Piece.SHADE_HOLE, p.position(), p.position().add(0, 1, 0), 1, null);
        StyleHits.blink(p, stand);
        show(p, Piece.SHADE_HOLE, stand, stand.add(0, 1, 0), 1, p);
        pose(p, ArmPose.SHADE_COME_UP, 12);
        sound(p, stand, SoundEvents.WOOL_PLACE, .7F, .5F);
        ShadeNodes.cameUp(p);
    }

    @Override protected void end() { Marks.SCOUT.off(p); if (!there) pose(p, ArmPose.SHADE_LET_GO, 10); }
}
