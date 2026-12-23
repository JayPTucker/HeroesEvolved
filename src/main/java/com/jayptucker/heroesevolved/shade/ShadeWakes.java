package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.intro.Assailant;
import com.jayptucker.heroesevolved.intro.AwakeningCamera;
import com.jayptucker.heroesevolved.intro.AwakeningScene;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;
import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * How Shade wakes: a blow lands on bare ground. For a moment they look up at whoever threw it through a hole in the shape
 * of themselves; then its own shadow puts its hands round its ankles, and it looks down. What was about to go off goes down
 * into its own shadow instead, and is heard from a long way under. With nobody there, they fall into their own shadow, see
 * the sky from beneath the ground, and come back.
 */
public final class ShadeWakes implements AwakeningScene {
    /** When they drop, when the blow lands where they were, and when the hands come. */
    public static final int DROPS = 10, LANDS = 15, HANDS = 25;
    /** Ticks after the release until they come up, and how long the rest is. */
    public static final int UP = 5;
    public static final int RELEASES = 46;
    private static final int HELD = 110;

    private static final class Scene {
        Assailant foe;
        boolean under;
        Under.State state;
        Vec3 spot;
    }
    private final Map<UUID, Scene> scenes = new HashMap<>();

    /** Not on top of water, or half way down a fall: there has to be ground for a shadow to lie on. */
    private static boolean lies(ServerPlayer p) { return !p.isInWater() && !p.isPassenger() && !Double.isNaN(Shadows.ground(p.level(), p.getX(), p.getY(), p.getZ(), .6, 1.2)); }

    @Override public void begin(Who who) {
        Scene s = new Scene();
        s.foe = Assailant.of(who, 14);
        s.spot = who.owner().position();
        scenes.put(who.owner().getUUID(), s);
        Umbra.UMBRA.fill(who.owner());
    }

    @Override public void charge(Who who, int age) {
        ServerPlayer p = who.owner();
        Scene s = scenes.get(p.getUUID());
        if (s == null) return;
        s.foe.comes(p, s.spot, .25, age, LANDS);
        if (age == 3) sound(p, s.spot, SoundEvents.WARDEN_DIG, .4F, .6F);
        if (age == DROPS) drops(p, s);
        if (age == LANDS && s.foe.here() && s.foe.bomb == null) bare(p, s);
        if (age == HANDS) hands(who, s);
        if (age > HANDS && s.foe.here()) Assailant.looksDown(s.foe.body);
    }

    private void drops(ServerPlayer p, Scene s) {
        if (!lies(p) || Under.is(p)) return;
        s.spot = p.position();
        s.state = Under.begin(p, Under.Mode.DROP);
        // Nothing throws them out of it: no light, no torch, nobody's stare.
        s.state.taken = true;
        s.under = true;
        Vec3 at = Shadows.fall(p).foot();
        show(p, Piece.SHADE_HOLE, at, at.add(0, 1, 0), 1.5, p);
        sound(p, s.spot, SoundEvents.WOOL_BREAK, 1, .5F);
        Casts.start(new Lying(p, s));
        look(p, s);
    }
    /** Up through the hole, at whoever is standing over it. */
    private static void look(ServerPlayer p, Scene s) {
        Vec3 eye = s.spot.add(0, -1.7, 0), at = s.foe.from();
        if (at == null) at = eye.add(StyleHits.level(p).scale(.9)).add(0, 6, 0);
        Vec3 d = at.subtract(eye);
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG), pitch = (float) Math.max(-84, -Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
        p.setYRot(yaw); p.setYHeadRot(yaw); p.setXRot(pitch);
        if (p.connection != null) p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, pitch);
    }
    /** Up again, and level: at whoever it has hold of, or the way they faced. Nobody comes out of it staring at the sky. */
    private static void gaze(ServerPlayer p, Scene s) {
        Vec3 at = s.foe.here() ? s.foe.body.getEyePosition() : s.foe.bomb != null ? s.foe.bomb.position() : s.spot.add(StyleHits.level(p).scale(8)).add(0, 1.4, 0);
        Vec3 d = at.subtract(s.spot.add(0, p.getEyeHeight(net.minecraft.world.entity.Pose.STANDING), 0));
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG), pitch = (float) Mth.clamp(-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG, -30, 40);
        p.setYRot(yaw); p.setYHeadRot(yaw); p.setXRot(pitch);
        if (p.connection != null) p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, pitch);
    }
    /** Keeps them down there: folded, then lying still, until the scene has them up. */
    private static final class Lying extends Casts.Cast {
        private final Scene s;
        Lying(ServerPlayer p, Scene s) { super(p, NewPowers.SHADE); this.s = s; }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (Under.of(p) != s.state) return false;
            if (age == DROP) Under.turn(s.state, Under.Mode.WAY, Crawl.spot(p.position(), s.state.face), 200);
            return s.state.mode != Under.Mode.RISE && age < 80;
        }
        @Override protected void end() { if (Under.of(p) == s.state && s.state.mode != Under.Mode.RISE) Under.up(p, null); }
    }

    /** The blow, and nobody there. */
    private static void bare(ServerPlayer p, Scene s) {
        BlockPos on = BlockPos.containing(s.spot.x, s.spot.y - .2, s.spot.z);
        BlockState ground = p.serverLevel().getBlockState(on);
        if (!ground.isAir()) p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), s.spot.x, s.spot.y + .15, s.spot.z, 22, .25, .06, .25, .12);
        sound(p, s.spot, ground.isAir() ? SoundEvents.PLAYER_ATTACK_NODAMAGE : ground.getSoundType().getBreakSound(), 1.3F, .7F);
        sound(p, s.spot, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .8F, .6F);
        shake(p, s.spot, 8, .5F, 6);
    }

    private static void hands(Who who, Scene s) {
        ServerPlayer p = who.owner();
        if (s.foe.bomb != null) { Casts.start(new Swallowed(p, s.foe.bomb)); return; }
        int n = 0;
        if (s.foe.here()) { hold(p, s.foe.body); n++; }
        for (LivingEntity t : who.threats(9)) if (t != s.foe.body && n++ < 6) hold(p, t);
        if (n > 0) sound(p, s.spot, SoundEvents.WARDEN_DIG, .9F, 1.3F);
    }
    private static void hold(ServerPlayer p, LivingEntity t) { StayPut.hold(p, t, HELD, null); }

    @Override public void release(Who who) {
        ServerPlayer p = who.owner();
        Umbra.UMBRA.fill(p);
        Scene s = scenes.get(p.getUUID());
        // (Woken with no ground to go down into, it is only the hands.)
        if (s == null || !s.under) show(p, Piece.SHADE_HOLE, p.position(), p.position().add(0, 1, 0), 1.6, p);
        sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1, .6F);
    }
    @Override public void after(Who who, int tick) {
        ServerPlayer p = who.owner();
        Scene s = scenes.get(p.getUUID());
        if (s == null) return;
        if (s.foe.here() && s.foe.bomb == null && tick < 34) Assailant.looksDown(s.foe.body);
        if (tick != UP) return;
        if (s.under && Under.of(p) == s.state) {
            if (!Under.rise(p, s.spot, 8) && !Under.rise(p, null, 8)) Under.up(p, null);
        }
        // From a side of its own: the shot before this one was their eyes.
        shot(AwakeningCamera.seen(who, w -> shot(w, s)), s).send(p, RELEASES - UP);
        gaze(p, s);
    }

    /** Everyone else in this comes back; this doesn't. Its shadow takes it down, whatever was in it, and shuts. */
    private static final class Swallowed extends Casts.Cast {
        private final Entity bomb;
        private final Vec3 at;
        Swallowed(ServerPlayer p, Entity bomb) { super(p, NewPowers.SHADE); this.bomb = bomb; at = bomb.position(); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean allowed() { return true; }
        @Override protected boolean tick() {
            if (age <= 16 && (!bomb.isAlive() || bomb.level() != level)) return false;
            if (age == 1) {
                Vec3 foot = Shadows.fall(bomb).foot();
                show(p, Piece.SHADE_HOLE, foot, foot.add(0, 1, 0), 1.4, bomb);
                if (bomb instanceof LivingEntity t) hold(p, t);
                sound(p, at, SoundEvents.WARDEN_DIG, 1, 1.1F);
            }
            if (age <= 16) {
                if (bomb instanceof net.minecraft.world.entity.monster.Creeper c) Danger.rewind(c);
                if (bomb instanceof net.minecraft.world.entity.item.PrimedTnt tnt) { tnt.setFuse(40); tnt.noPhysics = true; tnt.setNoGravity(true); tnt.setDeltaMovement(0, -.09, 0); }
                else if (bomb instanceof LivingEntity t) { Captives.hold(p, t, Captives.How.HELD, 8); if (age % 3 == 1) Marks.SUNK.on(t, Math.min(1.25, age * .085), 12); }
                if (age == 16) { bomb.discard(); show(p, Piece.SHADE_SHUT, at, at.add(0, 1, 0), 1, null); }
                return true;
            }
            // A long way under, with the ground over it.
            if (age == 24) {
                sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), .45F, .45F);
                shake(p, at, 14, .55F, 12);
                BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - .2, at.z));
                if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + .1, at.z, 26, .7, .05, .7, .05);
            }
            return age < 24;
        }
        @Override protected void end() { if (age < 16 && bomb instanceof LivingEntity t) Marks.SUNK.off(t); }
    }

    @Override public void over(ServerPlayer p, boolean whole) {
        Scene s = scenes.remove(p.getUUID());
        if (s != null && s.under && Under.of(p) == s.state) Under.up(p, null);
    }
    /** It isn't disarmed: it is gone. */
    @Override public boolean ends(Danger.Peril peril) { return peril == Danger.Peril.BLAST; }

    // ---- Seen

    /** Low, over the ground they stand on and the shadow that lies on it; and then their own eyes, from under it. */
    @Override public Ultimates.Cam charging(Who who, int ticks) {
        if (!lies(who.owner())) return null;
        int by = who.side();
        return Ultimates.Cam.of(who.frame(), who.facing()).key(0, -1.6, 2.6 * by, 1.5, .2, 0, .9).key(DROPS - 2, -1.1, 2.1 * by, .9, .4, 0, .35).key(DROPS + 2, -.8, 1.7 * by, .45, .3, 0, .05).until(DROPS + 2);
    }
    @Override public Ultimates.Cam releasing(Who who, int hold) {
        Scene s = scenes.get(who.owner().getUUID());
        return s != null && s.under ? NONE : null;
    }
    /** Down by the ankles it has hold of, and them getting up past it, out from behind whoever it is. */
    private static Ultimates.Cam shot(Who who, Scene s) {
        int hold = RELEASES - UP, by = who.side();
        Vec3 there = s.foe.bomb != null ? s.foe.bomb.position() : s.foe.here() ? s.foe.body.position() : null;
        if (there == null) return Ultimates.Cam.of(s.spot, who.facing()).key(0, 1.6, .7 * by, .3, 0, 0, .5).key(12, 2.3, 1.2 * by, .8, 0, 0, 1.2).key(hold, 2.7, 1.5 * by, 1.2, 0, 0, 1.4);
        Vec3 way = there.subtract(s.spot).multiply(1, 0, 1);
        double off = way.length();
        way = off < .2 ? who.facing() : way.scale(1 / off);
        // One a way off is seen from behind, with them past its ankles.
        if (off > 4) return Ultimates.Cam.of(s.spot, way).key(0, off + 1.7, by, .35, off, 0, .3).key(9, off + 1.9, 1.2 * by, .55, off * .5, 0, .8).key(hold, off + 2.3, 1.6 * by, 1.15, off * .4, 0, 1.25);
        // From straight behind one that stands at arm's length there would be nothing to see but its back.
        return Ultimates.Cam.of(s.spot, way).key(0, off + 1.5, 2.4 * by, .35, off, 0, .3).key(9, off * .6 + 1.5, 3 * by, .6, off * .5, 0, .8)
                .key(hold, off * .6 + 1.7, 3.4 * by, 1.15, off * .4, 0, 1.2);
    }
}
