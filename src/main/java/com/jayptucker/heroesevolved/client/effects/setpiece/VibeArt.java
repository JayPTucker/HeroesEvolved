package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.client.FirstPersonArmGeometry;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.vibe.VibeGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * Vibe's art, in one language: vibration. Nothing here is a bolt or a beam of light; everything is something made to
 * ring. A blast is a standing wave on a line ({@link #string}: spindles swinging between points that never move), its
 * fronts and every rim are standing waves on a ring ({@link #mode}: lobes breathing in and out against each other
 * round still points that glint), and a face that is struck shows the figure a struck plate shows ({@link #figure}: the
 * lines sand gathers on, fine at a high pitch and coarse at a low one). A thing found has few lobes and a loose swing;
 * as its pitch climbs the lobes multiply and tighten, it breaks, and what is left rings down through coarser figures.
 * A breach is the same: its rim is a standing wave the cutout shares ({@code VibeGeometry.lipScale}).
 */
public final class VibeArt {
    static final float[] VOID = rgb(0x07162F);
    static final float[] DEPTH = rgb(0x183B80);
    static final float[] BLUE = rgb(0x3A72FF);
    static final float[] ICE = rgb(0x9FF2EE);
    static final float[] WHITE = rgb(0xEDFAFF);
    static final float[] GHOST = rgb(0x837CE8);
    private static final Set<Piece> SHUT = Set.of(Piece.VIBE_BREACH_CLOSE);
    private static final Set<Piece> GUARD_SHUT = Set.of(Piece.VIBE_GUARD_CLOSE);
    private static final Set<Piece> CHANNEL = Set.of(Piece.VIBE_BREACH_CHANNEL);
    private static final Set<Piece> STREAM = Set.of(Piece.VIBE_STREAM);
    private static final Set<Piece> MARKER = Set.of(Piece.VIBE_MARKER, Piece.VIBE_MARKER_END);
    private static final Set<Piece> DOOR_OUT = Set.of(Piece.VIBE_DOOR_OUT);
    private static final Set<Piece> TUNED_NEXT = Set.of(Piece.VIBE_TUNED, Piece.VIBE_TUNED_PLUCK);

    private VibeArt() {}

    static void draw(Canvas c, SetPieceClient.Active a, float t) {
        // Only a block's echo has anything solid: the block itself, drawn with its own model.
        if (c.solid() && !(a.piece() == Piece.VIBE_ECHO && a.seed() < 0)) return;
        switch (a.piece()) {
            case VIBE_GATHER -> gather(c, a, t);
            case VIBE_WAVE, VIBE_CROSSWAVE -> wave(c, a, t);
            case VIBE_HIT -> hit(c, a, t);
            case VIBE_BREACH_SEED -> seed(c, a, t);
            case VIBE_BREACH_OPEN -> {
                if (!SetPieceClient.superseded(a, SHUT, a.start() + (long) t))
                    iris(c, a.origin(), facing(a), VibeGeometry.PORTAL_WIDTH * Math.max(1, a.scale()), tall(a.scale()),
                            1, fade(t, 12, 2, 2), clock(a, t), false, 0, window(a));
            }
            case VIBE_BREACH_ARRIVE -> {
                // A channelled mouth (scale 2) is already open when it arrives: it only flares. A wide one carries a flag too.
                boolean wide = a.scale() >= VibeGeometry.WIDE_FLAG;
                float open = a.scale() - (wide ? VibeGeometry.WIDE_FLAG : 0) >= 1.5F ? 1 : smooth(0, 6, t);
                float alpha = fade(t, 16, 2, 7);
                double width = VibeGeometry.PORTAL_WIDTH * (wide ? VibeGeometry.WIDE : 1), height = tall(wide ? 2 : 1);
                iris(c, a.origin(), facing(a), width, height,
                        open, alpha, clock(a, t), false, 0, window(a));
                // It has just been opened: the lip is hot, and goes back to blue.
                if (c.glow()) mode(c, a.origin(), facing(a), width * (1.02 + .22 * smooth(0, 12, t)) * open, height * (1.02 + .16 * smooth(0, 12, t)) * open,
                        VibeGeometry.LIP_LOBES, .05F, clock(a, t), .034F, alpha * (1 - smooth(2, 13, t)), BeatArt.APRICOT);
                fragments(c, a, a.origin(), facing(a), t, 16, 1.25F);
            }
            case VIBE_BREACH_CLOSE, VIBE_GUARD_CLOSE -> {
                boolean guard = a.piece() == Piece.VIBE_GUARD_CLOSE;
                float open = 1 - smooth(0, 7, t);
                iris(c, a.origin(), facing(a), guard ? a.scale() : VibeGeometry.PORTAL_WIDTH * Math.max(1, a.scale()),
                        guard ? VibeGeometry.PORTAL_HEIGHT : tall(a.scale()), open, fade(t, 10, 0, 4), clock(a, t), guard, 0);
                if (c.glow() && t > 5)
                    c.glow(a.origin(), .63F * (1 - (t - 5) / 5), ICE, .7F * fade(t, 10, 1, 4));
            }
            case VIBE_TRANSIT -> transit(c, a, t);
            case VIBE_TOUCH -> touch(c, a, t);
            case VIBE_ECHO -> echo(c, a, t);
            case VIBE_GUARD -> guard(c, a, t);
            case VIBE_LOCK_WARN -> lock(c, a, t, false);
            case VIBE_LOCK -> lock(c, a, t, true);
            case VIBE_AWAKEN -> awaken(c, a, t);
            case VIBE_BEAST -> beast(c, a, t);
            case VIBE_KICK -> kick(c, a, t);
            case VIBE_SEAM -> seam(c, a, t);
            case VIBE_BREACH_CHANNEL -> channel(c, a, t);
            case VIBE_PROJECT -> project(c, a, t);
            case VIBE_HOP -> hop(c, a, t);
            case VIBE_STREAM -> stream(c, a, t);
            case VIBE_RIFT_ZONE, GIFT_RIFT_ZONE -> riftZone(c, a, t);
            case VIBE_RIFT_SKY -> riftSky(c, a, t);
            case VIBE_RIFT_FALL -> riftFall(c, a, t);
            case VIBE_MARKER -> marker(c, a, t);
            case VIBE_MARKER_END -> markerEnd(c, a, t);
            case VIBE_FLARE -> flare(c, a, t);
            case VIBE_RETURN -> returned(c, a, t);
            case VIBE_KICKBACK -> kickback(c, a, t);
            case VIBE_DOOR -> door(c, a, t);
            case VIBE_DOOR_OUT -> doorOut(c, a, t);
            case VIBE_TUNED -> tuned(c, a, t);
            case VIBE_TUNED_PULSE -> tunedPulse(c, a, t);
            case VIBE_TUNED_PLUCK -> tunedPluck(c, a, t);
            default -> { }
        }
    }

    /**
     * A breach channelled from the palm, as Cisco opens one: a blast held from the hand to a point in the air, where a
     * tear tunes in. The plan is there from the start (the full mouth's outline); the tear grows out to fill it, its rim
     * loose and three-lobed at first and climbing in pitch until it locks, its skin ringing like a drumhead until the
     * far side comes through. Re-sent every two ticks; the newest copy takes over, and each grows the tear on the
     * channel's own clock (scale 1 + progress, seed length).
     */
    private static void channel(Canvas c, SetPieceClient.Active a, float t) {
        if (SetPieceClient.superseded(a, CHANNEL, a.start() + (long) t)) return;
        // The Way Back's tear carries a flag in its scale: the same channel, in the violet of what already happened.
        boolean back = a.scale() >= VibeGeometry.WAY_BACK_FLAG + .5F;
        float length = Math.max(4, a.seed());
        float p = Mth.clamp(a.scale() - (back ? VibeGeometry.WAY_BACK_FLAG : 0) - 1 + t / length, 0, 1);
        float alpha = fade(t, 5, 0, 1.5F);
        if (alpha <= .005F) return;
        Vec3 normal = facing(a), center = a.origin();
        float clock = clock(a, t);
        // The tear opens two steps in front of the viber: from their own eyes it must not flood the view.
        float near = smooth(1.4F, 3.4F, (float) center.distanceTo(c.camera()));
        float grow = .12F + .88F * (float) Math.pow(p, .8);
        double width = VibeGeometry.PORTAL_WIDTH * grow, height = VibeGeometry.PORTAL_HEIGHT * grow;
        // The plan first: the full mouth's outline is there from the start, and the tear grows out to fill it.
        outline(c, center, normal, 1, alpha * (1 - .7F * p) * (.35F + .65F * near) * (back ? 1 : .55F), clock, 1, back ? GHOST : ICE);
        iris(c, center, normal, width, height, (float) Math.pow(p, .6), alpha, clock * 1.6F, false, 0);
        if (back) wayBack(c, a, center, normal, width, height, p, alpha * (.3F + .7F * near), clock);
        // The tear tunes in: a loose ring of three lobes at first, climbing in pitch and tightening until it locks.
        mode(c, center, normal, width * 1.1, height * 1.1, 3 + (int) (p * 6.99F), .16F * (1 - p) + .02F, clock * 1.3F, .026F,
                alpha * (.5F + .5F * p) * (.3F + .7F * near), back ? GHOST : ICE);
        if (!c.glow()) return;
        blast(c, hand(c, a, false), center, alpha, clock);
        // The far side is not through yet: the tear's skin rings like a drumhead, ripples standing on it.
        Vec3 side = VibeGeometry.side(normal), up = side.cross(normal).normalize();
        for (int ring = 1; ring <= (minimal() ? 1 : 3); ring++) {
            float beat = Mth.cos(clock * BEAT + ring * Mth.PI);
            float r = ring / 4F * (1 + .07F * beat), k = alpha * .5F * p * (.4F + .6F * near) * (.45F + .55F * Math.abs(beat));
            c.ribbon(loop(center.add(normal.scale(-.04 * ring)), side, up, width * r, height * r, 0, 0, 28), .02F,
                    ring % 2 == 1 && !back ? ICE : GHOST, k, k);
        }
        c.glow(center, (float) (.25F + .6F * width), BLUE, alpha * (.35F + .3F * p) * (.25F + .75F * near));
        if (p < .25F) c.glow(center, .2F, WHITE, alpha * (1 - p * 4) * near);
    }

    /**
     * What makes a tear The Way Back: echoes of the place the viber fell drift out of it toward them, violet rings that
     * leave the far side and thin as they come (the past coming through), and a fine thread of light runs from the
     * tear's heart back into it, the way they are being pulled.
     */
    private static void wayBack(Canvas c, SetPieceClient.Active a, Vec3 center, Vec3 normal, double width, double height,
                                float p, float alpha, float clock) {
        Vec3 side = VibeGeometry.side(normal), up = side.cross(normal).normalize();
        int rings = minimal() ? 1 : 3;
        for (int i = 0; i < rings; i++) {
            float f = ((clock * .045F + i / (float) rings) % 1F);
            float k = alpha * p * Mth.sin(f * Mth.PI) * .8F;
            if (k <= .01F) continue;
            Vec3 at = center.add(normal.scale(-.35 + f * 1.25));
            double rx = width * (.92 - .45 * f), ry = height * (.92 - .45 * f);
            Vec3[] ring = new Vec3[25];
            for (int j = 0; j < ring.length; j++) {
                float angle = clock * .06F + i * 2.1F + Mth.TWO_PI * j / (ring.length - 1);
                ring[j] = at.add(side.scale(Math.cos(angle) * rx)).add(up.scale(Math.sin(angle) * ry));
            }
            if (c.glow()) stroke(c, ring, .018F, k, GHOST);
            else c.ribbon(ring, .06F, DEPTH, k * .4F, k * .4F);
        }
        if (c.glow() && p > .2F) {
            Vec3 heart = center.add(normal.scale(-.05));
            c.line(heart, heart.add(normal.scale(-.9 * p)), .012F, WHITE, alpha * .7F * p, 0);
            c.glow(heart, .18F + .12F * p, GHOST, alpha * .45F * p);
        }
    }

    /**
     * A thin outline of a breach mouth ({@code size} of the full one), a blueprint: a dark seam under it so it reads at
     * noon, a hairline over it in {@code tint}, broken into slowly turning dashes. {@code thick} widens it for a viewer
     * far off, so a marker 200 blocks away is still a shape and not a speck.
     */
    static void outline(Canvas c, Vec3 at, Vec3 normal, float size, float alpha, float clock, float thick, float[] tint) {
        outline(c, at, normal, VibeGeometry.PORTAL_WIDTH * size, VibeGeometry.PORTAL_HEIGHT * size, alpha, clock, thick, tint);
    }

    /** {@link #outline} of a mouth {@code x} by {@code y} (half-sizes): Wrong Door's tear, sized to the body it holds. */
    private static void outline(Canvas c, Vec3 at, Vec3 normal, double x, double y, float alpha, float clock, float thick, float[] tint) {
        if (alpha <= .005F) return;
        Vec3 side = VibeGeometry.side(normal), up = side.cross(normal).normalize();
        int dashes = 14;
        for (int d = 0; d < dashes; d++) {
            float start = clock * .012F + Mth.TWO_PI * d / dashes, span = Mth.TWO_PI / dashes * .62F;
            Vec3[] dash = new Vec3[6];
            for (int i = 0; i < dash.length; i++) {
                float angle = start + span * i / (dash.length - 1);
                dash[i] = at.add(side.scale(Math.cos(angle) * x)).add(up.scale(Math.sin(angle) * y));
            }
            if (c.soft()) c.ribbon(dash, .07F * thick, DEPTH, alpha * .45F, alpha * .45F);
            else if (c.glow()) c.ribbon(dash, .022F * thick, tint, alpha * .9F, alpha * .9F);
        }
    }

    /**
     * A tapped Breach's marker, seen only by the viber, for {@link VibeGeometry#MARKER_TICKS}: the aim leaves their palm
     * as a thread and snaps into a dashed outline of the far mouth where the breach will come out, with four corner
     * brackets that breathe and a bright arc round it that runs down as the marker's time does (the server forgets it
     * on the same tick). Its last two seconds flicker. A hold opens the breach into it ({@code VIBE_MARKER_END}).
     */
    private static void marker(Canvas c, SetPieceClient.Active a, float t) {
        if (SetPieceClient.superseded(a, MARKER, a.start() + (long) t)) return;
        int life = VibeGeometry.MARKER_TICKS;
        float alpha = fade(t, life, 2, 6);
        if (t > life - 40) alpha *= .55F + .45F * (hash(a.seed(), (int) t / 2) > .3F ? 1 : 0);
        if (alpha <= .005F) return;
        Vec3 at = a.origin(), normal = facing(a);
        float clock = clock(a, t);
        float distance = (float) at.distanceTo(c.camera());
        float thick = Math.max(1, distance / 14F);
        float land = smooth(0, 6, t);
        // The aim thrown from the hand: a thread that reaches the spot, then lets go.
        if (c.glow() && t < 16) {
            Vec3 hand = hand(c, a, false, true);
            float k = alpha * (1 - smooth(8, 16, t));
            filament(c, hand, hand.lerp(at, land), .06F, t, k, ICE);
            if (t >= 5 && t < 12) c.glow(at, .5F * thick, WHITE, (1 - (t - 5) / 7) * alpha);
        }
        if (t >= 5) fragments(c, a, at, normal, t - 5, 12, 1.1F);
        float unfold = smooth(4, 11, t);
        if (unfold <= 0) return;
        outline(c, at, normal, .2F + .8F * unfold, alpha * unfold, clock, thick, ICE);
        Vec3 side = VibeGeometry.side(normal), up = side.cross(normal).normalize();
        double x = VibeGeometry.PORTAL_WIDTH * 1.18, y = VibeGeometry.PORTAL_HEIGHT * 1.12;
        if (c.glow()) {
            // The time left: an arc round the outline, full when tapped, gone when the marker is.
            float left = 1 - t / life;
            Vec3[] arc = new Vec3[Math.max(2, (int) (40 * left))];
            for (int i = 0; i < arc.length; i++) {
                float angle = Mth.HALF_PI + Mth.TWO_PI * left * i / (arc.length - 1);
                arc[i] = at.add(side.scale(Math.cos(angle) * x)).add(up.scale(Math.sin(angle) * y));
            }
            c.ribbon(arc, .03F * thick, WHITE, alpha * .75F * unfold, alpha * .75F * unfold);
            // Four corner brackets, a viewfinder round the spot, breathing.
            float breathe = 1.22F + .05F * Mth.sin(clock * .15F);
            for (int corner = 0; corner < 4; corner++) {
                double sx = (corner & 1) == 0 ? -1 : 1, sy = (corner & 2) == 0 ? -1 : 1;
                Vec3 tip = at.add(side.scale(sx * VibeGeometry.PORTAL_WIDTH * breathe)).add(up.scale(sy * VibeGeometry.PORTAL_HEIGHT * breathe));
                c.line(tip, tip.add(side.scale(-sx * .28)), .026F * thick, BLUE, alpha * unfold, alpha * unfold * .2F);
                c.line(tip, tip.add(up.scale(-sy * .28)), .026F * thick, BLUE, alpha * unfold, alpha * unfold * .2F);
            }
            c.glow(at, .22F * thick, BLUE, alpha * .35F * unfold);
        }
    }

    /**
     * The marker let go. Opened into (scale 2): every dash flares white and snaps inward onto the mouth now standing
     * there, shedding chips, as a built part seats. Lapsed or replaced (scale 1): the outline drifts out and fades.
     */
    private static void markerEnd(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 at = a.origin(), normal = facing(a);
        boolean used = a.scale() >= 1.5F;
        float thick = Math.max(1, (float) at.distanceTo(c.camera()) / 14F);
        float p = smooth(0, used ? 6 : 10, t), alpha = fade(t, 12, 0, used ? 6 : 10);
        float clock = clock(a, t);
        if (used) {
            outline(c, at, normal, 1.12F - .12F * p, alpha, clock, thick * (1.4F - .4F * p), WHITE);
            if (c.glow() && t < 4) c.glow(at, .9F * thick, WHITE, alpha * (1 - t / 4));
            fragments(c, a, at, normal, t, 12, 1.3F);
        } else {
            outline(c, at, normal, 1 + .3F * p, alpha * .8F, clock, thick, ICE);
        }
    }

    /**
     * The blast that tears a breach open, from the palm at {@code hand} to the tear at {@code center}: a standing wave
     * held between them, small lobed rings riding it to the tear, and the palm alight.
     */
    private static void blast(Canvas c, Vec3 hand, Vec3 center, float alpha, float clock) {
        Vec3 line = center.subtract(hand);
        if (line.lengthSqr() <= .04) return;
        Vec3 direction = line.normalize();
        string(c, hand, center, Math.max(2, (int) Math.round(line.length() / .9)), .075F, clock, .034F, alpha, BLUE, 1);
        for (int k = 0; k < (minimal() ? 2 : 4); k++) {
            float f = (clock * .22F + k / 4F) % 1;
            float r = .09F + .17F * f;
            mode(c, hand.add(line.scale(f)), direction, r, r, 3, .2F, clock + k * 1.7F, .026F, alpha * (1 - .35F * f), ICE);
        }
        float near = smooth(.5F, 1.8F, (float) hand.distanceTo(c.camera()));
        c.glow(hand, (.22F + .08F * Mth.sin(clock * BEAT)) * (.4F + .6F * near), BLUE, alpha * .8F * (.35F + .65F * near));
        c.glow(hand, .09F, WHITE, alpha * (.35F + .65F * near));
    }

    /**
     * A breach being torn open by someone else's scene (the Last Day's Peter, from his palm into the street mouth): the
     * channel's own blast from {@code hand} to the tear at {@code center}, as a viber's looks.
     */
    public static void scriptedBlast(Canvas c, Vec3 hand, Vec3 center, float alpha, float clock, int seed) {
        if (c.solid() || !c.glow() || alpha <= .005F) return;
        blast(c, hand, center, alpha, clock);
    }

    /**
     * Breach Hop: the near tear snaps open beside the hopper and pinches shut behind them, the far one opens as they
     * dive in, and for the moment they are inside, fronts streak from one to the other.
     */
    private static void hop(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 entry = a.origin(), exit = a.target(), line = exit.subtract(entry);
        if (line.lengthSqr() < .25) return;
        Vec3 direction = line.normalize();
        float clock = clock(a, t) * 1.6F;
        float in = smooth(0, 1.5F, t) * (1 - smooth(3, 6, t)), out = smooth(1.2F, 2.6F, t) * (1 - smooth(5, 9, t));
        if (in > .01F) iris(c, entry, direction, VibeGeometry.PORTAL_WIDTH, VibeGeometry.PORTAL_HEIGHT, in, fade(t, 7, 0, 2), clock, false, 0);
        if (out > .01F) iris(c, exit, direction, VibeGeometry.PORTAL_WIDTH, VibeGeometry.PORTAL_HEIGHT, out, fade(t, 10, 1, 3), clock, false, 0);
        if (c.glow() && t >= 1 && t < 5) {
            float k = smooth(1, 4, t), alpha = fade(t - 1, 4, .5F, 1.5F);
            filament(c, entry, exit, .12F, t * 2, alpha * .6F, ICE);
            for (int i = 0; i < (minimal() ? 1 : 3); i++) {
                float f = Mth.clamp(k - i * .14F, 0, 1);
                front(c, entry.lerp(exit, f), direction, .42F - i * .08F, .55F - i * .1F, clock * .3F + i, alpha * (1 - i * .25F), .35F);
            }
        }
        if (t > 2) fragments(c, a, exit, direction, t - 2, 8, 1.1F);
    }

    /**
     * A held Vibe Blast: a note held between the palm and whatever stops it. A standing wave runs the whole way, its
     * still points {@code VibeGeometry.NODE_STEP} apart; every {@code STREAM_PULSE} ticks a lobed ring leaves the palm at
     * {@code PULSE_SPEED} and the face it reaches rings harder as it lands, which is when the server lands the hit (the
     * seed is the stream's age when this copy was sent, so the rings ride the server's clock). Bound to the viber it
     * starts at the palm they see; unbound (the leg out of a breach) it runs from origin to target. Re-sent every two
     * ticks.
     */
    private static void stream(Canvas c, SetPieceClient.Active a, float t) {
        if (a.entity() >= 0 && SetPieceClient.superseded(a, STREAM, a.start() + (long) t)) return;
        float alpha = fade(t, 5, 0, 1.5F) * (a.entity() >= 0 ? 1 : .6F);
        if (alpha <= .005F) return;
        Vec3 from, to;
        if (a.bound(c) instanceof LivingEntity owner) {
            Vec3 aim = a.target().subtract(a.origin());
            aim = aim.lengthSqr() < 1e-6 ? owner.getViewVector(c.partial) : aim.normalize();
            from = palm(c, owner, aim, false);
            to = a.origin();
        } else {
            from = a.origin();
            to = a.target();
        }
        Vec3 line = to.subtract(from);
        if (line.lengthSqr() < .04) return;
        Vec3 direction = line.normalize();
        double length = line.length();
        float clock = clock(a, t), hot = a.scale() > 1.05F ? 1.3F : 1;
        // The stream's own age: its pulses leave and land on the server's clock.
        float age = a.seed() + t, held = smooth(0, VibeGeometry.STREAM_GATHER, age);
        if (c.soft()) {
            // A faint body of pressed air round the blast, so it reads against a bright sky, and the view bent along it.
            c.ribbon(new Vec3[]{from, from.lerp(to, .5), to}, .16F * hot, DEPTH, .18F * alpha * held, .05F * alpha * held);
            if (length > 1.8) Refraction.streak(c, from.add(direction.scale(1.3)), to, .08F * hot, .18F * hot, .45F, .5F, .25F, alpha * held * .7F);
        }
        // The held note: a standing wave from the palm to what stops it.
        if (c.glow()) string(c, from, to, Math.max(2, (int) Math.round(length / VibeGeometry.NODE_STEP)),
                (.05F + .07F * held) * hot, clock, .036F * hot, alpha * (.5F + .5F * held), BLUE, 1);
        // The pulses: a ring leaves the palm for each, and the face it reaches rings harder for a moment as it lands.
        int newest = (int) Math.floor((age - VibeGeometry.STREAM_GATHER) / VibeGeometry.STREAM_PULSE);
        float landed = 99;
        for (int k = newest; k >= 0 && k > newest - 4; k--) {
            double flown = (age - VibeGeometry.STREAM_GATHER - k * VibeGeometry.STREAM_PULSE) * VibeGeometry.PULSE_SPEED;
            if (flown > length) {
                landed = Math.min(landed, (float) ((flown - length) / VibeGeometry.PULSE_SPEED));
                continue;
            }
            float f = (float) (flown / length), r = (.15F + .22F * f) * hot;
            Vec3 at = from.add(direction.scale(flown));
            // A ring right by the camera (your own palm, in first person) would fill the view: let it fade there.
            float near = smooth(.7F, 2.4F, (float) at.distanceTo(c.camera()));
            Refraction.band(c, at, direction, r * .5F, r * 1.1F, r * .5F, .7F, .6F, .3F, alpha * near);
            mode(c, at, direction, r, r, hot > 1 ? 4 : 3, .2F, clock + k * 2.1F, .042F * hot, alpha * near, ICE);
            if (c.glow()) c.glow(at, r * .8F, BLUE, alpha * near * .3F);
        }
        if (!c.glow()) return;
        float palmNear = smooth(.5F, 1.8F, (float) from.distanceTo(c.camera()));
        mode(c, from.add(direction.scale(.14)), direction, .15F * hot, .15F * hot, hot > 1 ? 4 : 3, .16F, clock, .026F,
                alpha * held * (.3F + .7F * palmNear), ICE);
        c.glow(from, (.2F + .05F * Mth.sin(clock * BEAT)) * hot * (.4F + .6F * palmNear), BLUE, alpha * .8F * (.35F + .65F * palmNear));
        c.glow(from, .09F, WHITE, alpha * (.35F + .65F * palmNear));
        // Where it stops, the face rings.
        float thump = landed < 3 ? 1 - landed / 3F : 0;
        mode(c, to.subtract(direction.scale(.1)), direction.reverse(), (.22F + .22F * thump) * hot, (.2F + .2F * thump) * hot,
                thump > 0 ? 5 : 3, .1F + .14F * thump, clock * 1.4F, .034F, alpha * held * (.6F + .4F * thump), thump > .5F ? WHITE : ICE);
        c.glow(to, (.3F + .3F * thump) * hot, ICE, alpha * held * (.5F + .4F * thump));
    }

    /**
     * Rift Fall's warning: the zone on the ground, its rim filling white as the time runs out, the floor's own figure
     * standing on it (finer each third of the way, as the pitch climbs), and thin columns of light rising from the rim
     * toward the sky breach.
     */
    private static void riftZone(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 at = a.origin().add(0, .07, 0);
        float r = a.scale(), life = a.piece().ticks;
        float full = a.piece() == Piece.GIFT_RIFT_ZONE ? com.jayptucker.heroesevolved.gifted.GiftGeometry.RIFT_FILLS : life;
        float alpha = fade(t, life, 2, 1), p = Mth.clamp(t / full, 0, 1);
        if (c.soft()) {
            c.disc(at, VibeGeometry.UP, r, VOID, alpha * .42F, alpha * .1F);
            return;
        }
        if (!c.glow()) return;
        int third = Math.min(2, (int) (p * 3));
        mode(c, at, VibeGeometry.UP, r, r, 6 + 3 * third, .025F, clock(a, t), .07F, alpha * .9F, BLUE);
        c.ring(at, VibeGeometry.UP, r - .18F, .04F, 0, Mth.TWO_PI * p, WHITE, alpha);
        figure(c, at, VibeGeometry.UP, r * .93F, third * 3, alpha * (.45F + .5F * p), ICE, .04F);
        int columns = minimal() ? 6 : 14;
        for (int i = 0; i < columns; i++) {
            float angle = i * Mth.TWO_PI / columns + t * .05F;
            Vec3 foot = at.add(Math.cos(angle) * r, 0, Math.sin(angle) * r);
            c.line(foot, foot.add(0, .4 + 2.2 * p, 0), .025F, ICE, alpha * (.25F + .35F * p), 0);
        }
    }

    /**
     * Rift Fall's breach in the sky: a great iris facing down at the zone, a many-lobed ring shuddering round it (a tear
     * this size never settles), fed at first by a blast from each of the caster's palms. Once the ground opens, a faint
     * shaft of light falls from it.
     */
    private static void riftSky(Canvas c, SetPieceClient.Active a, float t) {
        float life = Math.max(20, a.seed()), r = a.scale();
        float open = smooth(0, 14, t) * (1 - smooth(life - 10, life, t)), alpha = fade(t, life, 2, 6);
        if (alpha <= .005F || open <= .01F) return;
        Vec3 sky = a.origin(), normal = facing(a);
        float clock = clock(a, t);
        iris(c, sky, normal, r, r, open, alpha, clock * 1.2F, false, 0);
        mode(c, sky, normal, r * 1.09 * open, r * 1.09 * open, 9, .05F, clock, .05F, alpha * .8F, ICE);
        if (!c.glow()) return;
        Vec3 side = VibeGeometry.side(normal), up = side.cross(normal).normalize();
        c.glow(sky, r * 1.1F * open, BLUE, alpha * .4F);
        // The caster's palms feed it while the ring fills.
        if (t < 23 && a.bound(c) instanceof LivingEntity owner) {
            float feed = fade(t, 23, 2, 3);
            for (boolean off : new boolean[]{false, true})
                blast(c, palm(c, owner, sky.subtract(owner.getEyePosition(c.partial)).normalize(), off), sky, alpha * feed * .9F,
                        clock + (off ? 2.5F : 0));
        }
        // The shaft of light the bodies fall down.
        if (t >= 20 && t < life - 10) {
            float shaft = fade(t - 20, life - 30, 3, 6) * .22F;
            Vec3 ground = a.target();
            for (int i = 0; i < 3; i++) {
                float angle = clock * .08F + i * Mth.TWO_PI / 3;
                Vec3 offset = side.scale(Math.cos(angle) * r * .5).add(up.scale(Math.sin(angle) * r * .5));
                c.line(sky.add(offset), ground.add(offset), .05F, ICE, alpha * shaft, 0);
            }
        }
    }

    /** One body's plunge out of the sky breach: a streak of fronts and light above it, and a flash where it lands. */
    private static void riftFall(Canvas c, SetPieceClient.Active a, float t) {
        if (!c.glow()) return;
        // How long this fall takes: the seed, since a floor held open drops them quicker than the great one.
        int fall = a.seed() > 0 && a.seed() < 60 ? a.seed() : com.jayptucker.heroesevolved.vibe.RiftFall.FALL;
        float h = Math.max(.6F, a.scale());
        Vec3 top = a.origin(), ground = a.target();
        Vec3 body;
        if (a.bound(c) instanceof LivingEntity foe && t < fall + 1) body = foe.getPosition(c.partial);
        else {
            float f = Mth.clamp(t / fall, 0, 1);
            body = new Vec3(top.x, top.y + (ground.y - top.y) * f * f, top.z);
        }
        if (t < fall + 1) {
            float alpha = fade(t, fall + 1, 1, 1);
            Vec3 head = body.add(0, h, 0);
            double trail = Math.min(head.distanceTo(top.add(0, h, 0)) + .5, 4.5);
            Vec3 tail = head.add(0, trail, 0);
            filament(c, head, tail, .06F, t * 3, alpha * .8F, WHITE);
            for (int k = 0; k < (minimal() ? 2 : 4); k++) {
                float f = k / 4F;
                front(c, head.add(0, trail * f, 0), new Vec3(0, 1, 0), (.5F - .08F * k) * Math.min(1.4F, h),
                        (.5F - .08F * k) * Math.min(1.4F, h), t * .4F + k, alpha * (1 - f * .7F), .3F);
            }
            c.glow(body.add(0, h * .5, 0), .6F * h, BLUE, alpha * .5F);
        }
        if (t >= fall) {
            float k = smooth(fall, fall + 4, t), alpha = 1 - k;
            c.ring(ground.add(0, .06, 0), VibeGeometry.UP, .4F + 2.2F * k, .07F, 0, Mth.TWO_PI, ICE, alpha);
            c.glow(ground.add(0, .3, 0), 1.2F * (1 - k), WHITE, alpha);
        }
    }

    /** The palm a blast leaves: the hand the viewer sees, in first person or third. */
    private static Vec3 palm(Canvas c, LivingEntity owner, Vec3 aim, boolean offHand) {
        var mc = Minecraft.getInstance();
        if (owner != mc.player || !mc.options.getCameraType().isFirstPerson()) return VibeGeometry.hand(owner, aim, c.partial, offHand);
        Vec3 look = owner.getViewVector(c.partial);
        Vec3 side = VibeGeometry.side(look);
        HumanoidArm arm = offHand ? owner.getMainArm().getOpposite() : owner.getMainArm();
        var pose = ClientArmPoseState.get(owner.getId());
        Vec3 palm = pose != null && pose.name().startsWith("VIBE_")
                ? FirstPersonArmGeometry.vibePalm(arm, pose, ClientArmPoseState.ageTicks(owner.getId()))
                : new Vec3(arm == HumanoidArm.RIGHT ? .33 : -.33, -.33, -.76);
        return c.camera().add(look.scale(-palm.z)).add(side.scale(palm.x)).add(side.cross(look).scale(palm.y));
    }

    /** A vision's hologram flickering in (a ring rising up a body's height) or out (falling), with a cold flash. */
    private static void project(Canvas c, SetPieceClient.Active a, float t) {
        if (!c.glow()) return;
        boolean leaving = a.scale() < .75F;
        float alpha = fade(t, 16, 1, 6), p = smooth(0, 10, t);
        Vec3 feet = a.origin();
        float h = 1.9F * (leaving ? 1 - p : p);
        c.ring(feet.add(0, h, 0), VibeGeometry.UP, .42F, .035F, 0, Mth.TWO_PI, ICE, alpha);
        c.ring(feet.add(0, h * .5, 0), VibeGeometry.UP, .36F, .02F, 0, Mth.TWO_PI, BLUE, alpha * .6F);
        c.ring(feet.add(0, .03, 0), VibeGeometry.UP, .3F + .55F * p, .03F, 0, Mth.TWO_PI, BLUE, alpha * (1 - p));
        c.glow(feet.add(0, 1, 0), .9F * (1 - .6F * p), BLUE, alpha * .4F);
    }

    /**
     * Finding the note, before a blast leaves the palm ({@code scale} is the wind-up in ticks): a loose ring of two
     * lobes off the palm that tightens and climbs to five as it is found, and a hair of light along the line the blast
     * will take.
     */
    private static void gather(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 hand = hand(c, a, false);
        Vec3 direction = a.target().subtract(hand).normalize();
        float gather = smooth(0, a.scale(), t), alpha = fade(t, Math.min(9, a.scale() + 3), 1, 2);
        if (alpha <= 0) return;
        float r = .34F - .17F * gather;
        mode(c, hand.add(direction.scale(.12)), direction, r, r, 2 + (int) (gather * 3.99F), .3F - .2F * gather, clock(a, t), .04F,
                alpha, gather > .7F ? ICE : BLUE);
        if (!c.glow()) return;
        float near = smooth(.5F, 1.8F, (float) hand.distanceTo(c.camera()));
        c.glow(hand, (.16F + gather * .2F) * (.4F + .6F * near), BLUE, alpha * .78F * (.35F + .65F * near));
        c.line(hand, a.target(), .014F, ICE, alpha * .55F * gather, 0);
    }

    /**
     * A blast let go: a train of lobed rings swelling as it flies (two lobes for a lance, three for a palm blast, five
     * for anything heavier), the lead one pressing the air so the view bends across it; behind it the air it crossed
     * still rings, a standing wave along its path with a ring hanging on each still point, dying away. The lead front
     * arrives on {@code VibeGeometry.waveTravel}, as the server's does.
     */
    private static void wave(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 from = t < 2.5F ? hand(c, a, a.piece() == Piece.VIBE_CROSSWAVE).lerp(a.origin(), t / 2.5F)
                : a.origin();
        Vec3 line = a.target().subtract(from);
        if (line.lengthSqr() < .04) return;
        Vec3 direction = line.normalize();
        double length = line.length(), travel = VibeGeometry.waveTravel(a.origin().distanceTo(a.target()));
        float size = a.scale(), time = clock(a, t);
        int lobes = size < .6F ? 2 : size > 1.2F ? 5 : 3;
        int count = minimal() ? 2 : 4;
        for (int k = 0; k < count; k++) {
            float age = t - k * 1.1F;
            float p = (float) (age / travel);
            if (p < 0 || p > 1.25) continue;
            float along = Math.min(1, p);
            float width = (.27F + .73F * Mth.sqrt(along)) * size;
            float alpha = fade(age, (float) (travel * 1.25), 1, 3) * (1 - k * .2F);
            Vec3 center = from.add(line.scale(along));
            alpha *= smooth(.15F, .85F, (float) center.distanceTo(c.camera()));
            if (k == 0) Refraction.band(c, center, direction, width * .5F, width * 1.05F, width * .45F, .75F, .6F, .35F, alpha);
            mode(c, center, direction, width, width * .8F, lobes, k == 0 ? .17F : .1F, time + k * 1.3F,
                    k == 0 ? .03F * size + .025F : .03F, alpha * (k == 0 ? 1 : .55F), k == 0 ? ICE : BLUE);
            if (c.glow() && k == 0) {
                // The lead front has a body: a lens of pressed air, so it reads from behind the caster and from the side.
                c.disc(center, direction, width * .96F, BLUE, alpha * .04F, alpha * .2F);
                c.glow(center, width * .85F, BLUE, alpha * .34F);
            }
        }
        if (!c.glow()) return;
        float lead = Math.min(1, (float) (t / travel)), ringing = fade(t, (float) travel + 12, 1, 10);
        int nodes = Math.max(2, (int) Math.round(length / VibeGeometry.NODE_STEP));
        string(c, from, a.target(), nodes, (.05F + .09F * size) * ringing, time, .03F, ringing * .8F, BLUE, lead);
        if (minimal()) return;
        Vec3 side = VibeGeometry.side(direction), up = side.cross(direction).normalize();
        for (int i = 1; i < nodes; i++) {
            float f = i / (float) nodes;
            if (f > lead) break;
            float since = (float) (t - f * travel);
            float k = (1 - smooth(0, 8, since)) * smooth(-.5F, 1.5F, since) * .5F;
            if (k <= .01F) continue;
            Vec3 at = from.add(line.scale(f));
            k *= smooth(.4F, 1.4F, (float) at.distanceTo(c.camera()));
            float radius = (.2F + .62F * Mth.sqrt(f)) * size * (1 + since * .05F);
            c.ribbon(loop(at, side, up, radius, radius * .8F, lobes, .12F * (1 - since / 8F) * Mth.cos(time * BEAT + i), 24),
                    .03F, i % 2 == 0 ? ICE : BLUE, k, k);
        }
    }

    private static void seed(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 direction = facing(a);
        float alpha = fade(t, 14, 1, 4), p = smooth(0, VibeGeometry.BREACH_OPEN_TICKS, t);
        // Punched open (scale 2, VibeBreaches.punch): no thread from the hands, only the crack where the fist landed.
        if (c.glow() && a.scale() < 1.5F) {
            for (boolean off : new boolean[]{false, true}) {
                Vec3 from = hand(c, a, off);
                filament(c, from, from.lerp(a.target(), p), .10F, t + (off ? 2 : 0), alpha, BLUE);
            }
        }
        iris(c, a.target(), direction, VibeGeometry.PORTAL_WIDTH, VibeGeometry.PORTAL_HEIGHT,
                p * .62F, alpha, clock(a, t), false, 0);
    }

    private static void guard(Canvas c, SetPieceClient.Active a, float t) {
        if (SetPieceClient.superseded(a, GUARD_SHUT, a.start() + (long) t)) return;
        int stored = (int) (a.scale() / 4);
        float width = a.scale() - stored * 4;
        Vec3 normal = facing(a);
        Vec3 center = a.origin();
        if (a.bound(c) instanceof LivingEntity owner) {
            Vec3 look = owner.getViewVector(c.partial).multiply(1, 0, 1).normalize();
            if (look.lengthSqr() > .01) normal = look;
            center = owner.getPosition(c.partial).add(0, owner.isCrouching() ? 1 : 1.23, 0).add(normal.scale(1.48));
        }
        float alpha = fade(t, 10, 2, 2);
        iris(c, center, normal, width, VibeGeometry.PORTAL_HEIGHT, 1, alpha, clock(a, t), true, stored);
    }

    /** A mouth's half-height: a wide one (its {@code scale}, how many times as wide as a door) stands taller, for a rider. */
    private static double tall(float scale) { return VibeGeometry.PORTAL_HEIGHT * (scale > 1 ? VibeGeometry.WIDE_TALL : 1); }

    static void iris(Canvas c, Vec3 at, Vec3 normal, double width, double height, float open, float alpha,
                     float time, boolean guard, int stored) {
        iris(c, at, normal, width, height, open, alpha, time, guard, stored, false);
    }

    /**
     * A breach mouth drawn by someone else's scene (the Last Day's: Peter's breach into the stasis hall): Vibe's own
     * opening, {@code width} by {@code height} (half-sizes), {@code open} from 0 to 1. Its middle stays clear while the
     * server has sent this mouth's view of the far side, as a viber's does.
     */
    public static void scriptedBreach(Canvas c, Vec3 at, Vec3 normal, double width, double height, float open, float alpha, float time) {
        if (c.solid() || open <= 0.001F) return;
        iris(c, at, normal, width, height, open, alpha, time, false, 0,
                com.jayptucker.heroesevolved.client.effects.BreachViewClient.showing(at));
    }

    /** True when this breach mouth shows the far side's terrain ({@code BreachViewClient}); its middle then stays clear. */
    private static boolean window(SetPieceClient.Active a) {
        return com.jayptucker.heroesevolved.client.effects.BreachViewClient.showing(a.origin());
    }

    private static void iris(Canvas c, Vec3 at, Vec3 normal, double width, double height, float open, float alpha,
                             float time, boolean guard, int stored, boolean window) {
        if (alpha <= .005F) return;
        Vec3 side = VibeGeometry.side(normal);
        Vec3 up = side.cross(normal).normalize();
        double x = width * (.025 + .975 * open * open), y = height * (.38 + .62 * open);
        float near = smooth(.28F, 1.05F, (float) at.distanceTo(c.camera()));
        if (c.soft()) {
            int sides = 40;
            for (int i = 0; i < sides; i++) {
                float a = Mth.TWO_PI * i / sides, b = Mth.TWO_PI * (i + 1) / sides;
                Vec3 edge = lip(at, side, up, x, y, a, time);
                Vec3 next = lip(at, side, up, x, y, b, time);
                if (window) {
                    Vec3 inner = at.lerp(edge, .74), innerNext = at.lerp(next, .74);
                    float rim = alpha * near * .58F;
                    c.tri(inner, edge, next, VOID, 0, rim, rim);
                    c.tri(inner, next, innerNext, VOID, 0, rim, 0);
                } else {
                    c.tri(at, edge, next, VOID, alpha * near * (guard ? .20F : .82F), alpha * near * .46F, alpha * near * .46F);
                }
            }
            return;
        }
        // The rim is one standing wave round the mouth. The live edge is the cutout's own (lipScale); the two ends of
        // its swing hang beside it as ghosts, and the points that never move glint.
        int steps = minimal() ? 36 : 64;
        Vec3[] edge = new Vec3[steps + 1];
        for (int i = 0; i <= steps; i++) edge[i] = lip(at, side, up, x, y, Mth.TWO_PI * i / steps, time);
        band(c, edge, guard ? .042F : .048F, alpha * .94F, BLUE);
        if (!minimal()) {
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3[] ghost = new Vec3[steps + 1];
                for (int i = 0; i <= steps; i++) {
                    float angle = Mth.TWO_PI * i / steps;
                    double r = VibeGeometry.lipExtreme(angle, sign);
                    ghost[i] = at.add(side.scale(Math.cos(angle) * x * r)).add(up.scale(Math.sin(angle) * y * r));
                }
                c.ribbon(ghost, .02F, sign < 0 ? GHOST : ICE, alpha * near * .38F, alpha * near * .38F);
            }
            for (int k = 0; k < 2 * VibeGeometry.LIP_LOBES; k++) {
                float angle = (k + .5F) * Mth.PI / VibeGeometry.LIP_LOBES;
                c.glow(at.add(side.scale(Math.cos(angle) * x)).add(up.scale(Math.sin(angle) * y)), .045F + .02F * (float) Math.min(x, 2),
                        WHITE, alpha * near * .8F);
            }
        }
        if (open < .4F) return;
        if (guard) {
            // What the guard has caught: a ring for every shot banked, each a lobe finer than the last, turning in the
            // mouth until Return Fire takes them (VIBE_RETURN). With nothing banked, one faint ring waits.
            for (int i = 0; i < Math.max(1, stored); i++) {
                float r = .3F + .13F * i;
                mode(c, at.add(normal.scale(.05 + .03 * i)), normal, x * r, y * r, 3 + i, stored == 0 ? .05F : .13F,
                        time * (i % 2 == 0 ? 1 : -1) + i * 1.9F, .026F, alpha * near * (stored == 0 ? .3F : .8F),
                        stored == 0 ? GHOST : i % 2 == 0 ? ICE : WHITE);
            }
        } else if (!window && !minimal()) {
            // Nothing shows through: the skin of the tear rings like a drumhead.
            for (int ring = 1; ring <= 2; ring++) {
                float beat = Mth.cos(time * BEAT * .6F + ring * Mth.PI), r = ring / 3F * (1 + .06F * beat);
                float k = alpha * near * .45F * (.45F + .55F * Math.abs(beat));
                c.ribbon(loop(at.add(normal.scale(-.03 * ring)), side, up, x * r, y * r, 0, 0, 28), .022F, ring == 1 ? ICE : GHOST, k, k);
            }
        }
        if (stored > 0) c.glow(at, .35F + stored * .047F, BLUE, alpha * near * .65F);
    }

    private static Vec3 lip(Vec3 at, Vec3 side, Vec3 up, double x, double y, float angle, float time) {
        double ripple = VibeGeometry.lipScale(angle, time);
        return at.add(side.scale(Math.cos(angle) * x * ripple)).add(up.scale(Math.sin(angle) * y * ripple));
    }

    /**
     * A front: the kit's standing ring, three lobes, deeper the more it is {@code split}. Every piece that throws a
     * front (a crossing, a touch, a kick, a fall) throws this one.
     */
    static void front(Canvas c, Vec3 at, Vec3 normal, float x, float y, float phase, float alpha, float split) {
        mode(c, at, normal, x, y, 3, .08F + .2F * split, phase * 5, .042F, alpha, ICE);
    }

    /**
     * Where a blast lands. The face it struck answers: a white flash just off it, the figure a struck plate shows on
     * that plane (fine lines at first, coarser as it rings down), a lobed ring opening round it, chips thrown off, and a
     * pop of bent air. Bound to a body, the body itself shivers ({@code BodyCopies}, {@code VibeGeometry.shiver}).
     * {@code origin} is the body's centre (or the point struck), {@code target} a step on along the blast.
     */
    private static void hit(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 at = a.origin();
        Vec3 normal = a.target().subtract(at).normalize();
        float size = a.scale(), p = smooth(0, 12, t), alpha = fade(t, 14, 0, 9);
        if (alpha <= .005F) return;
        Vec3 face = at.subtract(normal.scale(.28 * size));
        Refraction.halo(c, at, (.3F + 1.1F * p) * size, .14F + .1F * p, .75F, .6F, .3F, alpha * (1 - p));
        mode(c, face, normal, (.26F + p) * size, (.26F + p * .8F) * size, t < 4 ? 5 : t < 8 ? 3 : 2, .05F + .16F * (1 - p),
                clock(a, t) * 1.2F, .04F, alpha, t < 3 ? WHITE : ICE);
        if (!c.glow()) return;
        if (t < 3) c.glow(face, (.55F - .1F * t) * size, WHITE, (1 - t / 3) * near(c, face));
        c.glow(at, size * (.3F + p * .5F), ICE, alpha * .5F);
        figure(c, face, normal, (.5F + .4F * p) * size, t < 3 ? 6 : t < 7 ? 3 : 0, alpha * (t < 3 ? 1 : .75F), t < 3 ? WHITE : ICE, .03F);
        fragments(c, a, at, normal, t, 14, size);
    }

    /** A blast slung out of a breach leaving the palm: the palm rings like a struck bell, three rings bursting off it. */
    private static void flare(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 hand = hand(c, a, false), direction = facing(a);
        float alpha = fade(t, 8, 0, 5), p = smooth(0, 7, t), time = clock(a, t);
        float near = smooth(.5F, 1.8F, (float) hand.distanceTo(c.camera()));
        for (int k = 0; k < 3; k++) {
            float r = .14F + p * (.3F + .12F * k);
            mode(c, hand.add(direction.scale(.1 + p * (.3 + .28 * k))), direction, r, r, 5 - k, .05F + .18F * (1 - p), time + k * 1.4F,
                    .035F, alpha * (1 - .25F * k) * (.3F + .7F * near), k == 0 ? WHITE : ICE);
        }
        if (c.glow()) c.glow(hand, (.32F * (1 - p) + .1F) * (.4F + .6F * near), WHITE, alpha * (.35F + .65F * near));
    }

    /**
     * Return Fire: the rings the guard banked leave it for the palm, one behind another, and are gone into it on
     * {@code VibeGeometry.RETURN_TICKS}, when the wave leaves (the server waits for them). {@code origin} is the
     * guard's centre, {@code scale} the shots banked.
     */
    private static void returned(Canvas c, SetPieceClient.Active a, float t) {
        int stored = Mth.clamp(Math.round(a.scale()), 1, 5);
        Vec3 from = a.origin(), hand = hand(c, a, false, true), normal = facing(a);
        float time = clock(a, t), arrive = VibeGeometry.RETURN_TICKS;
        for (int i = 0; i < stored; i++) {
            float p = smooth(i * .3F, arrive, t);
            if (p >= 1) continue;
            float r = (.3F + .13F * i) * (float) VibeGeometry.PORTAL_WIDTH * (1 - .82F * p);
            Vec3 at = from.lerp(hand, p * p);
            mode(c, at, normal, r, r * 1.2F, 3 + i, .13F, time + i * 1.9F, .03F, smooth(.3F, 1.2F, (float) at.distanceTo(c.camera())),
                    i % 2 == 0 ? ICE : WHITE);
            if (c.glow()) c.line(at, hand, .012F, ICE, .35F * (1 - p), 0);
        }
        if (!c.glow() || t < arrive - 1) return;
        float flash = 1 - smooth(arrive - 1, arrive + 4, t), near = smooth(.5F, 1.8F, (float) hand.distanceTo(c.camera()));
        c.glow(hand, (.2F + .05F * stored) * (.4F + .6F * near), WHITE, flash * (.35F + .65F * near));
    }

    private static void transit(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 facing = facing(a);
        Vec3 at = a.origin();
        float alpha = fade(t, 18, 1, 10);
        for (int i = 0; i < (minimal() ? 1 : 3); i++) {
            float age = t - i * 1.7F;
            if (age < 0) continue;
            float spread = smooth(0, 12, age);
            Vec3 point = at.add(facing.scale(spread * (i + 1) * .47));
            front(c, point, facing, .88F * (1 - spread * .5F), 1.21F * (1 - spread * .5F),
                    i + t * .14F, alpha * (1 - i * .2F), .18F);
        }
        fragments(c, a, at, facing, t, 18, 1.05F);
    }

    private static void touch(Canvas c, SetPieceClient.Active a, float t) {
        if (!c.glow()) return;
        Vec3 hand = hand(c, a, false);
        float alpha = fade(t, 24, 3, 12), p = smooth(0, 7, t);
        filament(c, hand, hand.lerp(a.target(), p), .12F, t, alpha, GHOST);
        Vec3 at = a.target();
        front(c, at, VibeGeometry.UP, .26F + p * .38F, .26F + p * .38F, t * .12F, alpha, .15F);
    }

    /**
     * A replayed blow (Read the Vibe). The bodies themselves are ghosts of the real creatures ({@code VibeEchoes}); this
     * draws only what passes between them: from the attacker's piece (scale 1) a violet thread to the victim as the
     * blow lands, and on the victim's piece a split front where it hit.
     */
    private static void echo(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 from = a.origin(), to = a.target();
        float alpha = fade(t, 29, 2, 10);
        if (a.seed() < 0) {
            blockEcho(c, a, t, alpha);
            return;
        }
        if (a.scale() >= com.jayptucker.heroesevolved.vibe.VibeSight.USE_SCALE - .5F) {
            // A power used: a thread in its colour runs out from the hand along the aim, and a glow where the hand was.
            if (!c.glow()) return;
            float[] color = rgb(com.jayptucker.heroesevolved.mimicry.MimicColors.color(
                    Math.round(a.scale() - com.jayptucker.heroesevolved.vibe.VibeSight.USE_SCALE)));
            Vec3 aim = to.subtract(from);
            if (aim.lengthSqr() < 1e-4) return;
            Vec3 hand = from.add(0, .45, 0).add(aim.normalize().scale(.55));
            float p = smooth(4, 10, t);
            if (p <= 0) return;
            c.glow(hand, .3F * (1 - smooth(14, 24, t)) + .08F, color, alpha * .8F);
            filament(c, hand, hand.add(aim.scale(p)), .12F, t, alpha * .75F, color);
            return;
        }
        boolean attacker = a.scale() >= .8F;
        if (attacker) {
            if (!c.glow()) return;
            float p = smooth(4, 9, t);
            if (p <= 0) return;
            filament(c, from, from.lerp(to, p), .16F, t, alpha * .8F, GHOST);
            if (p >= 1) c.glow(to, .35F * (1 - smooth(9, 18, t)), ICE, alpha * .7F);
            return;
        }
        float hit = smooth(8, 16, t);
        if (t < 8 || hit >= 1) return;
        Vec3 normal = from.subtract(to);
        normal = normal.lengthSqr() < 1e-4 ? VibeGeometry.UP : normal.normalize().reverse();
        front(c, from, normal, .25F + .55F * hit, .3F + .5F * hit, t * .2F, alpha * (1 - hit), .3F);
        fragments(c, a, from, normal, t - 8, 10, .8F);
    }

    /**
     * A block's echo (vibe/BlockMemory; {@code VibeSight.blockSeed}): the plan first, a thin cold outline of the block,
     * then the block itself. Broken or blown up (scale 0 or 2): the block as it was flickers in the outline and shatters
     * into chips, a ring for a blast. Placed (scale 1): it grows into the outline and seats with a bright seam.
     */
    private static void blockEcho(Canvas c, SetPieceClient.Active a, float t, float alpha) {
        BlockState state = Block.stateById(-a.seed() - 1);
        Vec3 at = a.origin();
        int kind = Math.round(a.scale());
        boolean placed = kind == 1;
        float plan = smooth(0, 6, t);
        float gone = placed ? 0 : smooth(15, 17, t);
        float grow = placed ? smooth(8, 14, t) : 1 - gone;
        if (c.solid()) {
            // A memory, not a block: it flickers like a bad signal while it is there.
            float flicker = hash(a.seed(), (int) t) < .12F ? .9F : 1;
            float size = .47F * grow * flicker * (t >= 4 ? 1 : smooth(2, 4, t));
            c.block(state, at, size, size, size, 0, 0, 0);
            return;
        }
        if (!c.glow()) return;
        float[] tint = placed ? ICE : GHOST;
        cubeOutline(c, at, .5F + .03F * (1 - plan), alpha * plan * (1 - .6F * gone), tint);
        if (placed && t >= 13 && t < 20) {
            float seam = 1 - smooth(14, 20, t);
            cubeOutline(c, at, .505F, alpha * seam, WHITE);
            c.glow(at, .55F * seam, WHITE, alpha * .6F * seam);
        }
        if (!placed && t >= 15) {
            float burst = 1 - smooth(16, 24, t);
            c.glow(at, .5F * burst, kind == 2 ? WHITE : ICE, alpha * .7F * burst);
            fragments(c, a, at, VibeGeometry.UP, t - 15, 12, .7F);
            fragments(c, a, at, VibeGeometry.UP.reverse(), t - 15, 12, .5F);
            if (kind == 2) c.ring(at, VibeGeometry.UP, .4F + 1.4F * smooth(15, 24, t), .06F, 0, Mth.TWO_PI, ICE, alpha * burst);
        }
    }

    /** The twelve edges of a cube of half size {@code r} round {@code at}. */
    private static void cubeOutline(Canvas c, Vec3 at, float r, float alpha, float[] tint) {
        if (alpha <= .005F) return;
        for (int axis = 0; axis < 3; axis++)
            for (int i = 0; i < 4; i++) {
                float u = (i & 1) == 0 ? -r : r, v = (i & 2) == 0 ? -r : r;
                Vec3 a = switch (axis) { case 0 -> new Vec3(-r, u, v); case 1 -> new Vec3(u, -r, v); default -> new Vec3(u, v, -r); };
                Vec3 b = switch (axis) { case 0 -> new Vec3(r, u, v); case 1 -> new Vec3(u, r, v); default -> new Vec3(u, v, r); };
                c.line(at.add(a), at.add(b), .022F, tint, alpha, alpha);
            }
    }

    /**
     * A lock on a patch of ground. The warning is the plan: the floor's own figure standing on it, finer each third of
     * the way as the pitch climbs to the one that breaks it, inside a rim whose lobes multiply, with a white arc
     * filling round it for the time left ({@code VibeGeometry.LOCK_WARNING_TICKS}, the server's). Released, the figure
     * flares white and lifts off the floor, and rings down through coarser figures as lobed rings rise from it.
     */
    private static void lock(Canvas c, SetPieceClient.Active a, float t, boolean released) {
        Vec3 at = a.origin().add(0, .065, 0);
        float r = a.scale();
        float alpha = released ? fade(t, 33, 1, 19) : fade(t, VibeGeometry.LOCK_WARNING_TICKS, 2, 0);
        if (c.soft()) {
            c.disc(at, VibeGeometry.UP, r, VOID, alpha * .43F, alpha * .09F);
            if (released) Refraction.band(c, at.add(0, .5, 0), VibeGeometry.UP, r * .9F, r * (1 - .6F * smooth(0, 12, t)), 1.2F, .7F, .6F, .3F,
                    alpha * (1 - smooth(4, 14, t)));
            return;
        }
        if (!c.glow()) return;
        float progress = released ? smooth(0, 12, t) : Mth.clamp(t / VibeGeometry.LOCK_WARNING_TICKS, 0, 1);
        float time = clock(a, t);
        // Prism Lock rings three times, each a pitch higher (its seed says which): the last one opens whoever it holds.
        int rung = released && a.seed() >= 1 && a.seed() <= 3 ? a.seed() : 0;
        float[] first = rung == 3 ? BeatArt.APRICOT : ICE;
        if (!released) {
            int third = Math.min(2, (int) (progress * 3));
            mode(c, at, VibeGeometry.UP, r, r, 6 + 3 * third, .025F, time, .065F, alpha * .85F, BLUE);
            c.ring(at, VibeGeometry.UP, r - .17F, .034F, 0, Mth.TWO_PI * progress, WHITE, alpha);
            figure(c, at, VibeGeometry.UP, r * .93F, third * 3, alpha * (.45F + .5F * progress), ICE, .04F);
            return;
        }
        figure(c, at.add(0, progress * .8, 0), VibeGeometry.UP, r * (.93F + .08F * progress), t < 4 ? 6 : t < 10 ? Math.min(6, 3 + rung) : rung * 2,
                alpha * (t < 4 ? 1 : .8F), t < 4 ? WHITE : first, .05F);
        mode(c, at, VibeGeometry.UP, r, r, t < 4 ? 12 : t < 10 ? 9 : 6, .03F + .05F * (1 - progress), time, .075F, alpha * .85F, t < 4 ? WHITE : BLUE);
        for (int k = 0; k < (minimal() ? 1 : 3); k++) {
            float lift = .3F + (.6F + .7F * k) * progress * 1.4F, shrink = 1 - (.2F + .22F * k) * progress;
            mode(c, at.add(0, lift, 0), VibeGeometry.UP, r * shrink, r * shrink, 6 - k, .06F + .1F * (1 - progress), time + k * 1.7F, .05F,
                    alpha * (.8F - .2F * k), k == 0 ? first : BLUE);
        }
        c.glow(at.add(0, 1, 0), r * (.32F + progress * .17F), first, alpha * .52F);
    }

    private static void awaken(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 at = a.at(c).add(0, 1.24, 0);
        Vec3 direction = a.target().subtract(a.origin()).multiply(1, 0, 1).normalize();
        if (direction.lengthSqr() < .1) direction = a.bound(c) instanceof LivingEntity owner
                ? Vec3.directionFromRotation(0, owner.getYRot()) : new Vec3(0, 0, 1);
        float p = smooth(0, 27, t);
        Vec3 offset = VibeGeometry.side(direction).scale(1.25 + .53 * p);
        for (int sign : new int[]{-1, 1}) {
            Vec3 side = at.add(offset.scale(sign)).add(direction.scale(.7));
            iris(c, side, direction, .68, 1.02, .17F + p * .77F, fade(t, 28, 4, 0) * .75F, clock(a, t), false, 0);
            if (c.glow()) filament(c, side, at.add(0, .32, 0), .16F, t + sign, p * .75F, GHOST);
        }
    }

    /**
     * A rift beast still out of phase with this world: two split fronts turning round its body like a collar of the
     * breach it came through, a cold glow at its heart and shards falling off it. Re-sent while it lasts.
     */
    private static void beast(Canvas c, SetPieceClient.Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity body)) return;
        float alpha = fade(t, 12, 2, 2) * .8F;
        Vec3 at = body.getPosition(c.partial);
        float w = body.getBbWidth(), h = body.getBbHeight();
        float time = clock(a, t);
        for (int band = 0; band < 2; band++) {
            Vec3 center = at.add(0, h * (.35 + .4 * band), 0);
            float spin = time * (band == 0 ? .11F : -.09F);
            front(c, center, VibeGeometry.UP, w * .78F, w * .78F, spin + band * 1.7F, alpha, .12F);
        }
        if (c.glow()) {
            c.glow(at.add(0, h * .55, 0), w * .9F, BLUE, alpha * .3F);
            fragments(c, a, at.add(0, h * .55, 0), VibeGeometry.UP, t, 12, w * .8F);
        }
    }

    /**
     * Breach Kick: a small tear opens at the kicking foot and another behind the foe, and the shin comes out of the far
     * one. {@code origin} is the near tear, {@code target} the far one.
     */
    private static void kick(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 near = a.origin(), far = a.target();
        Vec3 into = far.subtract(near).multiply(1, 0, 1);
        if (into.lengthSqr() < .01) into = new Vec3(0, 0, 1);
        into = into.normalize();
        float open = smooth(0, 3, t) * (1 - smooth(9, 14, t));
        float alpha = fade(t, 14, 1, 4);
        iris(c, near, into, .42, .56, open, alpha, clock(a, t), false, 0);
        // The far tear faces back at the kicker: the kick comes out of it toward them.
        Vec3 out = into.reverse();
        iris(c, far, out, .42, .56, open, alpha, clock(a, t) + 3, false, 0);
        if (!c.glow()) return;
        float reach = smooth(1.5F, 4.5F, t) * (1 - smooth(7, 11, t));
        if (reach > .02F) {
            Vec3 tip = far.add(out.scale(.85 * reach));
            stroke(c, new Vec3[]{far.subtract(out.scale(.1)), far.add(out.scale(.4 * reach)), tip}, .09F, alpha, ICE);
            c.glow(tip, .3F, ICE, alpha * .7F);
        }
        fragments(c, a, far, out, t, 14, .7F);
    }

    /** Seam Sweep: a jagged crack runs along the ground from the palm, glowing, with shards kicked up where it passes. */
    private static void seam(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 from = a.origin().add(0, .06, 0);
        Vec3 dir = a.target().subtract(a.origin()).multiply(1, 0, 1);
        if (dir.lengthSqr() < .01) return;
        dir = dir.normalize();
        Vec3 side = VibeGeometry.side(dir);
        float length = a.scale(), run = smooth(0, 4, t) * length, alpha = fade(t, 18, 1, 8);
        int segments = Math.max(4, (int) (length * 2.5));
        Vec3[] crack = new Vec3[segments + 1];
        for (int i = 0; i <= segments; i++) {
            float f = i / (float) segments;
            double jag = (hash(a.seed(), i) - .5F) * .45 * Mth.sin(f * Mth.PI);
            crack[i] = from.add(dir.scale(Math.min(f * length, run))).add(side.scale(jag));
        }
        if (c.soft()) {
            c.ribbon(crack, .22F, VOID, .5F * alpha, .2F * alpha);
            return;
        }
        if (!c.glow()) return;
        stroke(c, crack, .06F, alpha, BLUE);
        for (int i = 1; i < 6 && !minimal(); i++) {
            float f = i / 6F;
            if (f * length > run) break;
            Vec3 at = from.add(dir.scale(f * length));
            float lift = smooth(f * 4, f * 4 + 6, t);
            front(c, at.add(0, lift * .8, 0), VibeGeometry.UP, .3F + lift * .4F, .3F + lift * .4F, i + t * .2F, alpha * (1 - lift), .1F);
        }
    }

    static void fragments(Canvas c, SetPieceClient.Active a, Vec3 at, Vec3 normal, float t, int life, float reach) {
        if (!c.glow() || minimal()) return;
        float p = t / life, alpha = fade(t, life, 2, life / 2F);
        Vec3 side = VibeGeometry.side(normal), up = side.cross(normal).normalize();
        for (int i = 0; i < 8; i++) {
            double angle = hash(a.seed(), i) * Mth.TWO_PI;
            Vec3 radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            Vec3 point = at.add(radial.scale(reach * (.45 + p * (1 + hash(a.seed(), i + 11)))))
                    .add(normal.scale(p * hash(a.seed(), i + 23) * .85));
            c.line(point, point.add(radial.scale(.08 + (1 - p) * .19)), .017F, ICE, alpha * .8F, 0);
        }
    }

    /** A thread between two points: the kit's standing wave, its still points most of a block apart. */
    static void filament(Canvas c, Vec3 from, Vec3 to, float drift, float t, float alpha, float[] color) {
        string(c, from, to, Math.max(2, (int) Math.round(from.distanceTo(to) / .8)), drift * .7F, t, .027F, alpha, color, 1);
    }

    // ------------------------------------------------------------------
    // The actives of December 2026 (vibe/Kickback, WrongDoor, SameWavelength)
    // ------------------------------------------------------------------

    /** A body's middle as drawn this frame, or {@code fallback} when it is not here. */
    private static Vec3 middle(Canvas c, net.minecraft.world.entity.Entity body, Vec3 fallback) {
        return body == null ? fallback : body.getPosition(c.partial).add(0, body.getBbHeight() * .5, 0);
    }

    private static Vec3 level(Vec3 direction, Vec3 fallback) {
        Vec3 flat = direction.multiply(1, 0, 1);
        return flat.lengthSqr() < 1e-4 ? fallback : flat.normalize();
    }

    /**
     * Kickback: the viber's own blast throws them, and the air they pushed off still rings. Where they left from, the
     * struck air answers as a struck face does (a white flash, the plate's figure, a wide lobed ring, chips and a pop
     * of bent air); rings hang along the throw, each opening as the body passes it; and a thread of standing wave runs
     * from the launch point to the body, slackening as it flies. {@code origin} is where they were thrown from,
     * {@code target} a step along the throw; scale 2 is the free second kick, smaller.
     */
    private static void kickback(Canvas c, SetPieceClient.Active a, float t) {
        boolean second = a.scale() >= 1.5F;
        float size = second ? .72F : 1, alpha = fade(t, 16, 0, 8);
        if (alpha <= .005F) return;
        Vec3 along = facing(a), launch = a.origin().add(0, .9, 0);
        Vec3 body = a.bound(c) instanceof LivingEntity owner ? middle(c, owner, launch) : launch.add(along.scale(smooth(0, 10, t) * 6));
        float p = smooth(0, 10, t), time = clock(a, t);
        // The struck air: it was struck facing back the way the blast went.
        Vec3 face = launch.subtract(along.scale(.25));
        Refraction.halo(c, face, (.35F + 1.25F * p) * size, .15F + .1F * p, .8F, .6F, .3F, alpha * (1 - p));
        mode(c, face, along, (.3F + .95F * p) * size, (.3F + .95F * p) * size, t < 4 ? 5 : t < 8 ? 3 : 2,
                .05F + .16F * (1 - p), time * 1.2F, .04F, alpha, t < 3 ? WHITE : ICE);
        // Rings left hanging along the throw, one for each stride the body has passed.
        double stride = 1.4 * size;
        int rings = second ? 2 : 3;
        for (int k = 1; k <= rings; k++) {
            float age = t - k * (float) stride / (float) (VibeGeometry.KICK_SPEED * size) * 1.15F;
            float ring = fade(age, 11, 1, 7);
            if (ring <= .005F) continue;
            float r = (.22F + .45F * smooth(0, 9, age)) * size;
            mode(c, launch.add(along.scale(k * stride)), along, r, r, 3 + k, .12F + .1F * (1 - smooth(0, 9, age)),
                    time + k * 1.7F, .032F, alpha * ring * (1 - .15F * k), k % 2 == 0 ? WHITE : ICE);
        }
        if (!c.glow()) return;
        if (t < 3) c.glow(face, (.55F - .12F * t) * size, WHITE, (1 - t / 3) * near(c, face));
        figure(c, face, along, (.45F + .4F * p) * size, t < 3 ? 6 : t < 7 ? 3 : 0, alpha * (t < 3 ? 1 : .7F), t < 3 ? WHITE : ICE, .03F);
        fragments(c, a, face, along.reverse(), t, 14, .8F * size);
        // The thread from the push-off to the body, stopping short of it so it never runs into the viber's own eyes.
        Vec3 path = body.subtract(launch);
        double length = path.length();
        if (length > 1.2) {
            Vec3 end = launch.add(path.scale((length - .9) / length));
            string(c, launch, end, Math.max(2, (int) Math.round(length / 1.1)), .1F * (1 - p) + .02F, time, .022F,
                    alpha * .7F * (1 - .6F * p), ICE, 1);
        }
    }

    /**
     * Wrong Door holding a foe: first the plan, the tear's thin outline standing round the body; then the tear opens
     * round it, its rim the breach's own standing wave with the middle left clear so the foe is seen caught in it, and
     * three lobed bands close round the body at its feet, waist and head. The bands climb in pitch as the hold runs out
     * (three lobes to six), so the viber can see when the tear will throw it. Bound to the foe; {@code target} is a step
     * toward the viber, so the tear faces them.
     */
    private static void door(Canvas c, SetPieceClient.Active a, float t) {
        if (SetPieceClient.superseded(a, DOOR_OUT, a.start() + (long) t)) return;
        float hold = VibeGeometry.DOOR_HOLD, alpha = fade(t, hold + 4, 0, 4);
        if (alpha <= .005F) return;
        LivingEntity body = a.bound(c) instanceof LivingEntity e ? e : null;
        double w = body == null ? .6 : body.getBbWidth(), h = body == null ? 1.8 : body.getBbHeight();
        Vec3 center = middle(c, body, a.origin()), feet = center.subtract(0, h * .5, 0);
        Vec3 normal = level(facing(a), new Vec3(0, 0, 1));
        double dw = VibeGeometry.doorWidth(w), dh = VibeGeometry.doorHeight(h);
        float time = clock(a, t), open = smooth(2, 7, t);
        // The plan: the full tear's outline, there before it opens, fading as the tear fills it.
        outline(c, center, normal, dw, dh, alpha * (1 - .75F * open), time, 1, ICE);
        iris(c, center, normal, dw * open + .05, dh, Math.max(.05F, open), alpha, time, false, 0, true);
        float run = Mth.clamp(t / hold, 0, 1);
        int lobes = 3 + (int) (run * 3.99F);
        for (int band = 0; band < 3; band++) {
            float in = smooth(3 + band, 8 + band, t);
            float r = (float) (w * (.95 - .2 * in) + .2);
            mode(c, feet.add(0, h * (.14 + .36 * band), 0), VibeGeometry.UP, r, r, lobes, .08F + .12F * run,
                    time * (band % 2 == 0 ? 1 : -1) + band * 1.3F, .03F, alpha * in, band == 1 ? ICE : run > .8F ? WHITE : BLUE);
        }
        if (t < 10) fragments(c, a, center, normal, t, 10, (float) dw);
        if (c.glow()) c.glow(center, (float) (w * .8 + .2), BLUE, alpha * .22F);
    }

    /**
     * Wrong Door sending its foe: the tear round it swallows it and folds shut, a thread runs to where it comes out with
     * a ring racing along it, and a second tear tears open there facing back, the body dropping out of its clear middle
     * with a struck figure, chips and a pop of bent air. Bound to the foe; {@code origin} where it was, {@code target}
     * where it comes out. Scale 0 when the tear only lets go: then it just folds shut.
     */
    private static void doorOut(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 from = a.origin(), to = a.target();
        LivingEntity body = a.bound(c) instanceof LivingEntity e ? e : null;
        double w = body == null ? .6 : body.getBbWidth(), h = body == null ? 1.8 : body.getBbHeight();
        double dw = VibeGeometry.doorWidth(w), dh = VibeGeometry.doorHeight(h);
        Vec3 line = to.subtract(from);
        Vec3 normal = level(line, level(a.facing(), new Vec3(0, 0, 1)));
        float time = clock(a, t);
        // The near tear swallows it and folds shut.
        float shut = 1 - smooth(0, 6, t);
        iris(c, from, normal, dw, dh, shut, fade(t, 9, 0, 3), time, false, 0, false);
        if (c.glow() && t > 4 && t < 10) c.glow(from, .55F * (1 - (t - 4) / 6), ICE, .7F * fade(t, 10, 0, 3));
        if (a.scale() < .5F || line.lengthSqr() < .25) return;
        // The way it went: a thread, and a ring racing along it.
        float run = smooth(0, 4, t);
        if (c.glow()) string(c, from, to, Math.max(2, (int) Math.round(line.length() / 1.6)), .06F, time, .02F,
                fade(t, 12, 0, 6) * .65F, GHOST, run);
        if (t < 5) mode(c, from.lerp(to, run), line.normalize(), .3F, .3F, 3, .16F, time * 1.5F, .036F, 1 - smooth(3, 5, t), WHITE);
        // The far tear opens facing back the way the body came, and it drops out.
        Vec3 out = normal.reverse();
        float alpha = fade(t, 18, 0, 6), open = smooth(2, 5, t) * (1 - smooth(11, 17, t));
        outline(c, to, out, dw, dh, alpha * (1 - smooth(2, 5, t)), time, 1, ICE);
        iris(c, to, out, dw, dh, Math.max(.05F, open), alpha, time + 3, false, 0, true);
        float landed = t - 3;
        if (landed < 0) return;
        float p = smooth(0, 10, landed);
        Refraction.halo(c, to, (.4F + 1.1F * p) * (float) dw, .15F, .75F, .6F, .3F, alpha * (1 - p));
        if (!c.glow()) return;
        if (landed < 3) c.glow(to, .6F - .12F * landed, WHITE, (1 - landed / 3) * near(c, to));
        figure(c, to.add(out.scale(.1)), out, (float) dw * (.6F + .3F * p), landed < 3 ? 5 : 2, alpha * .8F, landed < 3 ? WHITE : ICE, .03F);
        fragments(c, a, to, out, landed, 14, (float) dw);
    }

    /**
     * Same Wavelength: two foes ringing one note. A string runs between them, its lobes a body and a half long, and a
     * ring of three lobes stands round each, both breathing in the same phase (one clock), in the violet of what the
     * viber reads. The first copy draws the plan (a straight hairline) and the string runs out along it; later copies,
     * re-sent each second, carry on. Bound to the first; the second's id in the seed.
     */
    private static void tuned(Canvas c, SetPieceClient.Active a, float t) {
        if (SetPieceClient.superseded(a, TUNED_NEXT, a.start() + (long) t)) return;
        boolean first = a.scale() < 1.5F;
        float alpha = fade(t, 22, first ? 3 : 0, 2);
        if (alpha <= .005F) return;
        var one = a.bound(c);
        var two = c.level.getEntity(a.seed());
        Vec3 from = middle(c, one, a.origin()), to = middle(c, two, a.target());
        float time = clock(a, t), reach = first ? smooth(1, 6, t) : 1;
        for (int k = 0; k < 2; k++) {
            var body = k == 0 ? one : two;
            Vec3 at = k == 0 ? from : to;
            float r = (float) ((body == null ? .6 : body.getBbWidth()) * .8 + .25);
            float shown = k == 0 ? 1 : first ? smooth(4, 7, t) : 1;
            mode(c, at, VibeGeometry.UP, r, r, VibeGeometry.TUNE_LOBES, .14F, time, .03F, alpha * shown, GHOST);
        }
        if (!c.glow()) return;
        if (first && t < 8) c.line(from, to, .01F, GHOST, alpha * .6F * (1 - smooth(4, 8, t)), alpha * .6F * (1 - smooth(4, 8, t)));
        double distance = from.distanceTo(to);
        string(c, from, to, Math.max(2, (int) Math.round(distance / 1.6)), .12F, time, .028F, alpha * .85F, GHOST, reach);
        c.glow(from, .3F, GHOST, alpha * .35F * near(c, from));
        if (reach >= 1) c.glow(to, .3F, GHOST, alpha * .35F * near(c, to));
    }

    /**
     * A blow ringing down the string: a ring opens round the one struck, a bright ring races down the string to the
     * other, arriving on {@code VibeGeometry.pulseTicks} (the server lands the shared blow then), and flashes there.
     * {@code origin} is the struck one, bound to the other.
     */
    private static void tunedPulse(Canvas c, SetPieceClient.Active a, float t) {
        Vec3 from = a.origin(), to = middle(c, a.bound(c), a.target());
        Vec3 line = to.subtract(from);
        if (line.lengthSqr() < .01) return;
        Vec3 normal = line.normalize();
        float arrive = VibeGeometry.pulseTicks(from.distanceTo(a.target())), time = clock(a, t);
        float struck = fade(t, 8, 0, 5), swell = .28F + .4F * smooth(0, 6, t);
        mode(c, from, normal, swell, swell, 4, .12F, time, .034F, struck, t < 2 ? WHITE : GHOST);
        if (t < arrive) {
            Vec3 ring = from.lerp(to, Mth.clamp(t / arrive, 0, 1));
            mode(c, ring, normal, .22F, .22F, 3, .18F, time * 1.5F, .04F, 1, WHITE);
            if (c.glow()) c.glow(ring, .22F, GHOST, .8F * near(c, ring));
            return;
        }
        float k = 1 - smooth(arrive, arrive + 6, t);
        mode(c, to, normal, .25F + .55F * (1 - k), .25F + .55F * (1 - k), 5, .1F, time, .034F, k, ICE);
        if (c.glow()) c.glow(to, .4F * k, WHITE, k * near(c, to));
    }

    /**
     * Same Wavelength plucked, or gone slack. Plucked (scale 1): the string is drawn into one great bow as Reverb's
     * hands come apart, its rings tightening, and on {@code VibeGeometry.PLUCK_TICKS} (when the server strikes both) it
     * snaps: each half whips back into its body and the air between them bends. Slack (scale 0): it sags and fades.
     * Bound to the first; the second's id in the seed.
     */
    private static void tunedPluck(Canvas c, SetPieceClient.Active a, float t) {
        var one = a.bound(c);
        var two = c.level.getEntity(a.seed());
        Vec3 from = middle(c, one, a.origin()), to = middle(c, two, a.target());
        double distance = from.distanceTo(to);
        if (distance < .1) return;
        float time = clock(a, t);
        if (a.scale() < .5F) {
            float alpha = fade(t, 12, 0, 8), sag = smooth(0, 10, t);
            if (!c.glow() || alpha <= .005F) return;
            Vec3 mid = from.lerp(to, .5).subtract(0, .6 * sag * Math.min(1, distance / 4), 0);
            string(c, from, mid, 2, .04F * (1 - sag), time, .02F, alpha * .6F, GHOST, 1);
            string(c, mid, to, 2, .04F * (1 - sag), time, .02F, alpha * .6F, GHOST, 1);
            return;
        }
        float snap = VibeGeometry.PLUCK_TICKS;
        if (t < snap) {
            float pull = smooth(0, snap, t);
            for (int k = 0; k < 2; k++) {
                var body = k == 0 ? one : two;
                float r = (float) ((body == null ? .6 : body.getBbWidth()) * (.8 - .3 * pull) + .25);
                mode(c, k == 0 ? from : to, VibeGeometry.UP, r, r, VibeGeometry.TUNE_LOBES + (int) (pull * 2.99F), .14F + .12F * pull,
                        time, .03F + .01F * pull, 1, pull > .7F ? WHITE : GHOST);
            }
            if (c.glow()) string(c, from, to, 1, (float) Math.min(1.2, .1 + .14 * distance) * pull + .1F, time * .5F,
                    .03F + .016F * pull, 1, t > snap - 2 ? WHITE : GHOST, 1);
            return;
        }
        float after = t - snap, k = smooth(0, 6, after), alpha = fade(after, 14, 0, 8);
        Refraction.streak(c, from, to, .12F, .12F, .7F, .5F, .3F, alpha * (1 - k));
        if (!c.glow() || alpha <= .005F) return;
        Vec3 mid = from.lerp(to, .5);
        string(c, from, from.lerp(mid, 1 - k), 2, .22F * (1 - k), time * 2, .03F, alpha, ICE, 1);
        string(c, to, to.lerp(mid, 1 - k), 2, .22F * (1 - k), time * 2, .03F, alpha, ICE, 1);
        if (after < 3) c.glow(mid, .6F - .15F * after, WHITE, (1 - after / 3) * near(c, mid));
    }

    // ------------------------------------------------------------------
    // The vibration language
    // ------------------------------------------------------------------

    /** How fast a standing wave beats, in radians a tick: one full swing in five ticks. */
    private static final float BEAT = 1.25F;

    static float near(Canvas c, Vec3 at) { return smooth(.12F, .65F, (float) at.distanceTo(c.camera())); }

    /**
     * A standing wave on a line from {@code from} to {@code to}: {@code lobes} spindles swinging between points that
     * never move, in two planes a quarter of a beat apart so it reads from any side (a skipping rope with knots in it).
     * The ends of its swing hang round the live string as ghosts, and the still points glint. Only the first
     * {@code reach} of the line is drawn, so a wave can be shown as far as its front has got. Glow pass only.
     */
    static void string(Canvas c, Vec3 from, Vec3 to, int lobes, float amp, float time, float width, float alpha,
                               float[] tint, float reach) {
        Vec3 line = to.subtract(from);
        if (alpha <= .005F || reach <= .01F || line.lengthSqr() < .0025) return;
        Vec3 direction = line.normalize(), side = VibeGeometry.side(direction), up = side.cross(direction).normalize();
        lobes = Mth.clamp(lobes, 1, 24);
        int steps = Math.max(8, (int) (lobes * (minimal() ? 4 : 8) * reach));
        float swingA = Mth.cos(time * BEAT), swingB = Mth.sin(time * BEAT);
        if (!minimal()) for (int sign = -1; sign <= 1; sign += 2) {
            c.ribbon(strand(from, line, side, up, lobes, amp * sign, 0, steps, reach), width * .5F, tint, alpha * .24F, alpha * .24F);
            c.ribbon(strand(from, line, side, up, lobes, 0, amp * sign, steps, reach), width * .5F, tint, alpha * .24F, alpha * .24F);
        }
        stroke(c, strand(from, line, side, up, lobes, amp * swingA, amp * swingB, steps, reach), width, alpha, tint);
        if (minimal()) return;
        for (int k = 1; k < lobes; k++) {
            float f = k / (float) lobes;
            if (f > reach) break;
            Vec3 node = from.add(line.scale(f));
            c.glow(node, width * 1.4F + .02F, WHITE, alpha * .55F * near(c, node));
        }
    }

    private static Vec3[] strand(Vec3 from, Vec3 line, Vec3 side, Vec3 up, int lobes, float a, float b, int steps, float reach) {
        Vec3[] points = new Vec3[steps + 1];
        for (int i = 0; i <= steps; i++) {
            float f = reach * i / steps;
            double swing = Math.sin(lobes * Math.PI * f);
            points[i] = from.add(line.scale(f)).add(side.scale(a * swing)).add(up.scale(b * swing));
        }
        return points;
    }

    /**
     * A standing wave on a ring: {@code lobes} lobes breathing in and out against each other, {@code depth} of the
     * radius deep, round twice as many points that never move. The live ring is drawn at its swing of the moment; the
     * two ends of that swing hang beside it as ghosts (what a ringing thing looks like to the eye), and the still points
     * glint. In the soft pass it lays a dark seam under itself so it reads against a bright sky.
     */
    static void mode(Canvas c, Vec3 at, Vec3 normal, double rx, double ry, int lobes, float depth, float time,
                             float width, float alpha, float[] tint) {
        if (alpha <= .005F || Math.max(rx, ry) < .01) return;
        Vec3 side = VibeGeometry.side(normal), up = side.cross(normal).normalize();
        float swing = Mth.cos(time * BEAT);
        int steps = minimal() ? Math.max(16, lobes * 4) : Math.max(28, lobes * 8);
        if (c.soft()) {
            c.ribbon(loop(at, side, up, rx, ry, lobes, depth * swing, steps), width * 1.8F, DEPTH, .3F * alpha, .3F * alpha);
            return;
        }
        if (!c.glow()) return;
        if (!minimal()) for (int sign = -1; sign <= 1; sign += 2)
            c.ribbon(loop(at, side, up, rx, ry, lobes, depth * sign, steps), width * .55F, tint, alpha * .3F, alpha * .3F);
        band(c, loop(at, side, up, rx, ry, lobes, depth * swing, steps), width, alpha, tint);
        if (minimal() || lobes > 12) return;
        for (int k = 0; k < 2 * lobes; k++) {
            float angle = (k + .5F) * Mth.PI / lobes;
            Vec3 node = at.add(side.scale(Math.cos(angle) * rx)).add(up.scale(Math.sin(angle) * ry));
            c.glow(node, width * 1.5F + .02F, WHITE, alpha * .7F * near(c, node));
        }
    }

    /** A closed ring of points round {@code at}, its radius swung in and out {@code lobes} times by {@code depth}. */
    static Vec3[] loop(Vec3 at, Vec3 side, Vec3 up, double rx, double ry, int lobes, float depth, int steps) {
        Vec3[] points = new Vec3[steps + 1];
        for (int i = 0; i <= steps; i++) {
            float angle = Mth.TWO_PI * i / steps;
            double r = 1 + depth * Math.cos(lobes * angle);
            points[i] = at.add(side.scale(Math.cos(angle) * rx * r)).add(up.scale(Math.sin(angle) * ry * r));
        }
        return points;
    }

    /** {@link #stroke}'s three layers at one width all the way round: for a closed ring, which has no ends to taper. */
    static void band(Canvas c, Vec3[] points, float width, float alpha, float[] tint) {
        if (alpha <= .005F) return;
        float[] widths = new float[points.length], opacity = new float[points.length];
        for (int i = 0; i < points.length; i++) {
            opacity[i] = alpha * near(c, points[i]);
            widths[i] = width * 3.1F;
        }
        c.ribbon(points, widths, DEPTH, opacity);
        for (int i = 0; i < widths.length; i++) widths[i] *= .39F;
        c.ribbon(points, widths, tint, opacity);
        for (int i = 0; i < widths.length; i++) widths[i] *= .34F;
        c.ribbon(points, widths, WHITE, opacity);
    }

    /**
     * The figures a struck plate shows, coarse to fine: each is {m, n, sign} of
     * {@code cos(nπx) cos(mπy) + sign · cos(mπx) cos(nπy) = 0}, the lines sand gathers on when a square plate rings.
     * Only pairs with m + n even are here: they are the same whichever way up, so a figure on a foe reads as a figure
     * and not as a lopsided scribble. A higher step is a higher pitch.
     */
    private static final int[][] LADDER = {{1, 3, 1}, {2, 4, -1}, {2, 4, 1}, {1, 5, 1}, {3, 5, -1}, {2, 6, 1}, {3, 5, 1}};
    private static final Map<Integer, float[]> FIGURES = new HashMap<>();

    /** A figure's lines as x0, y0, x1, y1 in a disc of radius 1, found once by walking a grid for where the sign turns. */
    static float[] nodal(int step) {
        return FIGURES.computeIfAbsent(step, key -> {
            int[] pair = LADDER[key];
            int m = pair[0], n = pair[1], sign = pair[2], grid = 28;
            // The grid sits a little off the plate's own diagonals, where the figure is exactly zero and has no sign.
            double[][] value = new double[grid + 1][grid + 1];
            for (int j = 0; j <= grid; j++) for (int i = 0; i <= grid; i++) {
                double x = (i + .137) / (grid + .274), y = (j + .211) / (grid + .422);
                value[j][i] = Math.cos(n * Math.PI * x) * Math.cos(m * Math.PI * y) + sign * Math.cos(m * Math.PI * x) * Math.cos(n * Math.PI * y);
            }
            List<Float> lines = new ArrayList<>();
            int[][] corner = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
            for (int j = 0; j < grid; j++) for (int i = 0; i < grid; i++) {
                double[] cross = new double[8];
                int found = 0;
                for (int e = 0; e < 4; e++) {
                    int[] p = corner[e], q = corner[(e + 1) % 4];
                    double a = value[j + p[1]][i + p[0]], b = value[j + q[1]][i + q[0]];
                    if ((a < 0) == (b < 0)) continue;
                    double k = a / (a - b);
                    cross[found * 2] = (i + p[0] + (q[0] - p[0]) * k) * 2.0 / grid - 1;
                    cross[found * 2 + 1] = (j + p[1] + (q[1] - p[1]) * k) * 2.0 / grid - 1;
                    found++;
                }
                for (int s = 0; s + 1 < found; s += 2) {
                    double mx = (cross[s * 2] + cross[s * 2 + 2]) / 2, my = (cross[s * 2 + 1] + cross[s * 2 + 3]) / 2;
                    if (mx * mx + my * my > 1) continue;
                    for (int v = 0; v < 4; v++) lines.add((float) cross[s * 2 + v]);
                }
            }
            float[] out = new float[lines.size()];
            for (int i = 0; i < out.length; i++) out[i] = lines.get(i);
            return out;
        });
    }

    /**
     * A struck plate's figure on the plane through {@code at} facing {@code normal}, {@code size} in radius: rung
     * {@code step} of the ladder (0 coarse, 6 fine), fading to nothing at its rim. Glow pass only.
     */
    static void figure(Canvas c, Vec3 at, Vec3 normal, float size, int step, float alpha, float[] tint, float width) {
        if (!c.glow() || alpha <= .005F) return;
        float[] lines = nodal(Mth.clamp(step, 0, LADDER.length - 1));
        Vec3 side = VibeGeometry.side(normal), up = side.cross(normal).normalize();
        int stride = minimal() ? 8 : 4;
        for (int i = 0; i + 3 < lines.length; i += stride) {
            float rim = 1 - smooth(.72F, 1, Mth.sqrt(lines[i] * lines[i] + lines[i + 1] * lines[i + 1]));
            if (rim <= .01F) continue;
            Vec3 p = at.add(side.scale(lines[i] * size)).add(up.scale(lines[i + 1] * size));
            Vec3 q = at.add(side.scale(lines[i + 2] * size)).add(up.scale(lines[i + 3] * size));
            c.line(p, q, width, tint, alpha * rim, alpha * rim);
        }
    }

    static void stroke(Canvas c, Vec3[] points, float width, float alpha, float[] tint) {
        if (alpha <= .005F) return;
        float[] widths = new float[points.length], opacity = new float[points.length];
        for (int i = 0; i < points.length; i++) {
            float p = i / (float) (points.length - 1);
            float taper = .18F + .82F * Mth.sin(p * Mth.PI);
            opacity[i] = alpha * taper * smooth(.12F, .65F, (float) points[i].distanceTo(c.camera()));
            widths[i] = width * taper * 3.1F;
        }
        c.ribbon(points, widths, DEPTH, opacity);
        for (int i = 0; i < widths.length; i++) widths[i] *= .39F;
        c.ribbon(points, widths, tint, opacity);
        for (int i = 0; i < widths.length; i++) widths[i] *= .34F;
        c.ribbon(points, widths, WHITE, opacity);
    }

    static Vec3 hand(Canvas c, SetPieceClient.Active a, boolean offHand) { return hand(c, a, offHand, false); }

    /**
     * The palm the effect leaves: the visible hand in first person (camera space), the model's otherwise. A piece
     * whose origin is more than three blocks from its owner starts there instead, unless {@code far} (a marker's thread
     * runs from the hand however far the spot is).
     */
    private static Vec3 hand(Canvas c, SetPieceClient.Active a, boolean offHand, boolean far) {
        if (!(a.bound(c) instanceof LivingEntity owner)) return a.origin();
        var mc = Minecraft.getInstance();
        Vec3 aim = a.target().subtract(owner.getEyePosition(c.partial)).normalize();
        if (aim.lengthSqr() < .1) aim = owner.getViewVector(c.partial);
        boolean away = !far && owner.position().distanceToSqr(a.origin()) > 9;
        if (owner != mc.player || !mc.options.getCameraType().isFirstPerson() || away)
            return away ? a.origin() : VibeGeometry.hand(owner, aim, c.partial, offHand);
        Vec3 look = owner.getViewVector(c.partial);
        Vec3 side = VibeGeometry.side(look);
        HumanoidArm arm = offHand ? owner.getMainArm().getOpposite() : owner.getMainArm();
        var pose = ClientArmPoseState.get(owner.getId());
        Vec3 palm = pose != null && pose.name().startsWith("VIBE_")
                ? FirstPersonArmGeometry.vibePalm(arm, pose, ClientArmPoseState.ageTicks(owner.getId()))
                : new Vec3(arm == HumanoidArm.RIGHT ? .33 : -.33, -.33, -.76);
        return c.camera().add(look.scale(-palm.z)).add(side.scale(palm.x)).add(side.cross(look).scale(palm.y));
    }

    static Vec3 facing(SetPieceClient.Active a) {
        Vec3 direction = a.target().subtract(a.origin()).normalize();
        return direction.lengthSqr() < .01 ? a.facing() : direction;
    }
    static float clock(SetPieceClient.Active a, float age) { return (float) (a.start() % 24000) + age; }
    static boolean minimal() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.options.particles().get() == ParticleStatus.MINIMAL;
    }

    static float fade(float age, float life, float in, float out) {
        if (age < 0 || age >= life) return 0;
        return (in > 0 ? smooth(0, in, age) : 1) * (out > 0 ? 1 - smooth(life - out, life, age) : 1);
    }

    // ------------------------------------------------------------------
    // Ultimates (vibe/VibeUltimates)
    // ------------------------------------------------------------------

    /** A breach that opens over {@code open} ticks from {@code from}, holds, and slams shut by {@code shut}. */
    private static void breachAt(Canvas c, Vec3 at, Vec3 normal, double size, float t, float from, float shut, float time) {
        if (t < from || t > shut + 4) return;
        float open = smooth(from, from + 4, t) * (1 - smooth(shut, shut + 3, t));
        float alpha = 1 - smooth(shut + 1, shut + 4, t);
        iris(c, at, normal, size, size * 1.4, open, alpha, time, false, 0);
        if (t >= shut && t < shut + 4 && c.glow()) c.glow(at, (float) size * 1.2F * (1 - (t - shut) / 4), WHITE, 1 - (t - shut) / 4);
    }

    /**
     * Dimension Drop ({@code VibeUltimates.DimensionDrop}): a breach under the foe that swallows it; breaches opening in
     * the air round it, each blast of his palm a streak into the foe and a flash as it goes into the next; the breach high
     * in the sky it falls out of; and the landing's ring.
     */
    static void drop(Canvas c, SetPieceClient.Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Vec3 base = a.target(), facing = a.facing();
        float time = clock(a, t);
        int open = com.jayptucker.heroesevolved.vibe.VibeUltimates.DimensionDrop.OPEN,
                dropAt = com.jayptucker.heroesevolved.vibe.VibeUltimates.DimensionDrop.DROP,
                first = com.jayptucker.heroesevolved.vibe.VibeUltimates.DimensionDrop.FIRST,
                every = com.jayptucker.heroesevolved.vibe.VibeUltimates.DimensionDrop.EVERY,
                bounces = com.jayptucker.heroesevolved.vibe.VibeUltimates.DimensionDrop.BOUNCES,
                sky = com.jayptucker.heroesevolved.vibe.VibeUltimates.DimensionDrop.SKY,
                fall = com.jayptucker.heroesevolved.vibe.VibeUltimates.DimensionDrop.FALL,
                land = com.jayptucker.heroesevolved.vibe.VibeUltimates.DimensionDrop.LAND;
        breachAt(c, base.add(0, .06, 0), new Vec3(0, 1, 0), 1.1, t, 0, dropAt + 4, time);
        net.minecraft.world.entity.Entity vibe = a.bound(c), foe = UltArt.foe(c, a);
        Vec3 palm = vibe != null ? vibe.getPosition(c.partial).add(0, 1.3, 0).add(facing.scale(.5)) : a.origin().add(0, 1.3, 0);
        for (int i = 0; i < bounces; i++) {
            int out = first + i * every;
            Vec3 at = com.jayptucker.heroesevolved.vibe.VibeUltimates.DimensionDrop.breach(base, facing, i);
            Vec3 next = i + 1 < bounces ? com.jayptucker.heroesevolved.vibe.VibeUltimates.DimensionDrop.breach(base, facing, i + 1)
                    : base.add(0, com.jayptucker.heroesevolved.vibe.VibeUltimates.DimensionDrop.SKY_HEIGHT, 0);
            Vec3 normal = next.subtract(at).normalize();
            breachAt(c, at, normal, .9, t, out - 4, out + every - 1, time);
            float blast = t - (out + 2);
            if (blast >= 0 && blast < 8) {
                Vec3 to = foe != null ? foe.getPosition(c.partial).add(0, foe.getBbHeight() * .5, 0) : at;
                float k = smooth(0, 2, blast), f = 1 - smooth(2, 8, blast);
                stroke(c, new Vec3[]{palm, palm.lerp(to, k)}, .06F, f, ICE);
                if (blast > 2 && c.glow()) c.ring(to, normal, .3F + 1.2F * smooth(2, 8, blast), .04F, 0, Mth.TWO_PI, WHITE, f);
            }
        }
        breachAt(c, base.add(0, com.jayptucker.heroesevolved.vibe.VibeUltimates.DimensionDrop.SKY_HEIGHT + .5, 0), new Vec3(0, -1, 0), 1.3, t, sky - 2, fall + 4, time);
        if (t >= land) {
            float age = t - land, f = fade(age, a.piece().ticks - land, 0, 14);
            if (c.glow()) {
                c.ring(base.add(0, .06, 0), new Vec3(0, 1, 0), .4F + 5 * smooth(0, 12, age), .08F, 0, Mth.TWO_PI, BLUE, f * (1 - smooth(4, 14, age)));
                c.ring(base.add(0, .06, 0), new Vec3(0, 1, 0), .4F + 5 * smooth(0, 12, age), .03F, 0, Mth.TWO_PI, WHITE, f * (1 - smooth(4, 14, age)));
                if (age < 5) c.glow(base.add(0, .8, 0), 2.2F * (1 - age / 5), WHITE, 1 - age / 5);
            }
            fragments(c, a, base.add(0, .2, 0), new Vec3(0, 1, 0), age, a.piece().ticks - land, 3);
        }
    }

    /**
     * Between Worlds, one second (re-sent each second; the second in the seed): the body half out of the world (drawn as
     * a cold blue ghost by {@code BodyCopies}), filaments trailing off it, and a small breach turning before the chest.
     */
    static void between(Canvas c, SetPieceClient.Active a, float t) {
        if (UltArt.cut(c, a)) return;
        net.minecraft.world.entity.Entity body = a.bound(c);
        if (body == null) return;
        int second = a.seed();
        boolean last = second >= com.jayptucker.heroesevolved.vibe.VibeUltimates.BetweenWorlds.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float time = clock(a, t);
        Vec3 chest = body.getPosition(c.partial).add(0, 1.2, 0);
        Vec3 look = body.getViewVector(c.partial).multiply(1, 0, 1);
        if (look.lengthSqr() < 1e-4) look = new Vec3(0, 0, 1);
        look = look.normalize();
        iris(c, chest.add(look.scale(.9)), look, .45, .6, .8F, f * .7F, time, true, 0);
        for (int i = 0; i < 4; i++) {
            float g = i * Mth.TWO_PI / 4 + time * .04F;
            Vec3 tip = chest.add(Mth.cos(g) * .8, -.6 + .4 * Mth.sin(time * .1F + i), Mth.sin(g) * .8);
            filament(c, chest, tip, .1F, time, f * .6F, GHOST);
        }
    }

    /** A breach pair: a shot or a friend going in at the origin and out at the target (one breach if they are the same). */
    static void pass(Canvas c, SetPieceClient.Active a, float t) {
        float time = clock(a, t), life = a.piece().ticks;
        Vec3 from = a.origin(), to = a.target();
        Vec3 d = to.subtract(from);
        Vec3 n = d.lengthSqr() < 1e-3 ? new Vec3(0, 0, 1) : d.normalize();
        breachAt(c, from, n, .6, t, 0, life - 6, time);
        if (d.lengthSqr() > 1e-3) {
            breachAt(c, to, n, .6, t, 1, life - 5, time);
            if (t < 6) filament(c, from, to, .2F, time, (1 - t / 6) * .5F, ICE);
        }
    }

    /** Safe Harbor, one second (re-sent each second; the second in the seed): a wide breach turning flat overhead, filaments down to a ring round the shelter. */
    static void harbor(Canvas c, SetPieceClient.Active a, float t) {
        int second = a.seed();
        boolean last = second >= com.jayptucker.heroesevolved.vibe.VibeUltimates.SafeHarbor.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float time = clock(a, t), r = a.scale(), grow = second == 0 ? smooth(0, 12, t) : 1;
        Vec3 centre = a.origin();
        iris(c, centre.add(0, 3.6, 0), new Vec3(0, -1, 0), r * .75 * grow, r * .75 * grow, grow, f * .8F, time, true, 2);
        for (int i = 0; i < 6; i++) {
            float g = i * Mth.TWO_PI / 6 + time * .02F;
            Vec3 foot = centre.add(Mth.cos(g) * r, .05, Mth.sin(g) * r);
            filament(c, centre.add(Mth.cos(g) * r * .7, 3.5, Mth.sin(g) * r * .7), foot, .15F, time, f * .5F, ICE);
        }
        if (c.glow()) c.ring(centre.add(0, .05, 0), new Vec3(0, 1, 0), r * grow, .04F, 0, Mth.TWO_PI, BLUE, f * .6F);
    }

    // ------------------------------------------------------------------
    // Power combos (combo/Snowslide, combo/Elsewhen, combo/Stormgate)
    // ------------------------------------------------------------------

    /**
     * A breach torn open overhead, as Rift Fall's is: both palms feed it with a filament and a crackling blast until it is
     * open, its rim spits arcs while it hangs there, and it slams shut with a flash. Glow pass only, beside the iris.
     */
    private static void skyBreach(Canvas c, SetPieceClient.Active a, Vec3 sky, float r, float t, int open, int shut, float clock) {
        float wide = smooth(0, open, t) * (1 - smooth(shut, shut + 3, t)), alpha = 1 - smooth(shut + 1, shut + 4, t);
        if (alpha <= .005F || wide <= .01F && t < shut) return;
        Vec3 normal = new Vec3(0, -1, 0);
        iris(c, sky, normal, r, r, wide, alpha, clock * 1.2F, false, 0);
        if (!c.glow()) return;
        Vec3 side = VibeGeometry.side(normal), up = side.cross(normal).normalize();
        int frame = (int) (clock / 1.5F);
        for (int k = 0; k < (minimal() ? 3 : 7); k++) {
            float start = hash(k * 11, frame) * Mth.TWO_PI, span = .4F + hash(k * 5, frame + 3) * .8F;
            Vec3[] points = new Vec3[7];
            for (int i = 0; i < points.length; i++) {
                float angle = start + span * i / (points.length - 1);
                double out = (1.05 + (hash(k * 3 + i, frame + 9) - .3F) * .25) * wide;
                points[i] = sky.add(side.scale(Math.cos(angle) * r * out)).add(up.scale(Math.sin(angle) * r * out));
            }
            stroke(c, points, .035F, alpha * .8F * wide, k % 2 == 0 ? ICE : WHITE);
        }
        c.glow(sky, r * 1.1F * wide, BLUE, alpha * .35F);
        if (t < open + 3 && a.bound(c) instanceof LivingEntity owner) {
            float feed = fade(t, open + 3, 2, 3);
            for (boolean off : new boolean[]{false, true}) {
                Vec3 hand = palm(c, owner, sky.subtract(owner.getEyePosition(c.partial)).normalize(), off);
                filament(c, hand, sky, .06F, clock * 2 + (off ? 3 : 0), alpha * feed * .9F, WHITE);
                Vec3 line = sky.subtract(hand);
                Vec3 across = VibeGeometry.side(line.normalize()), lift = across.cross(line.normalize());
                Vec3[] bolt = new Vec3[10];
                for (int i = 0; i < bolt.length; i++) {
                    float f = i / 9F, envelope = Mth.sin(f * Mth.PI);
                    bolt[i] = hand.add(line.scale(f)).add(across.scale((hash(i + (off ? 40 : 0), frame) - .5F) * .5F * envelope))
                            .add(lift.scale((hash(i * 3 + (off ? 70 : 0), frame + 5) - .5F) * .5F * envelope));
                }
                stroke(c, bolt, .03F, alpha * feed * .8F, BLUE);
                c.glow(hand, .2F, BLUE, alpha * feed * .8F);
            }
        }
        if (t >= shut && t < shut + 4) {
            float k = (t - shut) / 4;
            c.glow(sky, r * 1.3F * (1 - k), WHITE, 1 - k);
            c.ring(sky, normal, r * (1 + .8F * k), .05F, 0, Mth.TWO_PI, ICE, 1 - k);
        }
    }

    /**
     * Snowslide, Vibe's half: a breach torn open high over the foe, fed from both palms; through it a far snowfield's
     * light, and flakes drifting down out of it before anything else does; as the snow breaks loose a front bursts down
     * out of the mouth; it hangs on, lit, while the snow pours, and slams shut after. Origin the foe's feet when it began,
     * target the cryokinetic's, scale the foe's height, seed its id; the breach is {@code Snowslide}'s.
     */
    static void avalancheBreach(Canvas c, SetPieceClient.Active a, float t) {
        if (c.solid()) return;
        int open = com.jayptucker.heroesevolved.combo.Snowslide.OPEN, loose = com.jayptucker.heroesevolved.combo.Snowslide.LOOSE,
                pour = com.jayptucker.heroesevolved.combo.Snowslide.POUR, land = com.jayptucker.heroesevolved.combo.Snowslide.LAND,
                shut = com.jayptucker.heroesevolved.combo.Snowslide.SHUT;
        Vec3 sky = com.jayptucker.heroesevolved.combo.Snowslide.breach(a.origin());
        float r = com.jayptucker.heroesevolved.combo.Snowslide.MOUTH, clock = clock(a, t);
        skyBreach(c, a, sky, r, t, open, shut, clock);
        if (!c.glow()) return;
        // The far side's light: a cold white day on the other side of the mouth.
        float light = smooth(open - 3, open + 2, t) * (1 - smooth(shut, shut + 3, t));
        if (light > .01F) {
            c.glow(sky.add(0, .25, 0), r * .9F, WHITE, .35F * light);
            c.ring(sky.add(0, .02, 0), new Vec3(0, -1, 0), r * .7F, r * .5F, 0, Mth.TWO_PI, ICE, .12F * light);
        }
        // Flakes drifting down out of it first.
        float drift = smooth(open - 2, open + 3, t) * (1 - smooth(pour, pour + 3, t));
        if (drift > .01F && !minimal()) for (int i = 0; i < 14; i++) {
            float cycle = 18 + 8 * hash(a.seed(), i + 30), age = (t + hash(a.seed(), i) * cycle) % cycle, u = age / cycle;
            float ang = hash(a.seed(), i + 50) * Mth.TWO_PI, rr = r * .8F * hash(a.seed(), i + 70);
            Vec3 p = sky.add(Mth.cos(ang) * rr + Mth.sin(t * .2F + i) * .2, -u * 4, Mth.sin(ang) * rr);
            c.glow(p, .07F, WHITE, drift * Mth.sin(u * Mth.PI));
        }
        // The front bursting down out of the mouth as the snow breaks through.
        if (t >= loose && t < pour + 8) {
            float k = smooth(loose, pour + 8, t), g = 1 - smooth(pour + 2, pour + 8, t);
            front(c, sky.add(0, -k * 2.5, 0), new Vec3(0, -1, 0), r * (.6F + .7F * k), r * (.6F + .7F * k), t * .3F, g, .25F);
        }
        // A shaft of light down the fall while it pours.
        if (t >= pour && t < shut) {
            float shaft = fade(t - pour, shut - pour, 2, 5) * .2F;
            Vec3 ground = a.origin();
            for (int i = 0; i < 3; i++) {
                float angle = clock * .08F + i * Mth.TWO_PI / 3;
                Vec3 offset = new Vec3(Math.cos(angle) * r * .5, 0, Math.sin(angle) * r * .5);
                c.line(sky.add(offset), ground.add(offset), .05F, ICE, shaft, 0);
            }
        }
        if (t >= land && t < land + 6) c.ring(a.origin().add(0, .06, 0), VibeGeometry.UP, .4F + 3 * smooth(land, land + 6, t), .05F, 0, Mth.TWO_PI, ICE, 1 - smooth(land, land + 6, t));
    }

    /**
     * Elsewhen, Vibe's half: four breaches opened round the foe one after another, each torn open by a filament off the
     * palm, standing on the ground facing it, sized for it to step through; as the past selves step out a front bursts out
     * of every mouth at once; they shut, each with a flash, once the blow has landed. Origin the foe's feet, target where
     * Vibe stood, scale the foe's height, seed its id; the places are {@code Elsewhen}'s.
     */
    static void elsewhenBreaches(Canvas c, SetPieceClient.Active a, float t) {
        if (c.solid()) return;
        var foe = c.level.getEntity(a.seed());
        Vec3 origin = a.origin(), vibe = a.target();
        float h = Math.max(.6F, a.scale()), width = foe != null ? PowerCombos.width(foe) : .6F;
        int step = com.jayptucker.heroesevolved.combo.Elsewhen.STEP, shut = com.jayptucker.heroesevolved.combo.Elsewhen.SHUT;
        double hw = com.jayptucker.heroesevolved.combo.Elsewhen.mouthHalfWidth(width), hh = com.jayptucker.heroesevolved.combo.Elsewhen.mouthHalfHeight(h);
        float clock = clock(a, t);
        LivingEntity owner = a.bound(c) instanceof LivingEntity body ? body : null;
        for (int i = 0; i < com.jayptucker.heroesevolved.combo.Elsewhen.BREACHES; i++) {
            int open = com.jayptucker.heroesevolved.combo.Elsewhen.opens(i);
            if (t < open) continue;
            Vec3 spot = com.jayptucker.heroesevolved.combo.Elsewhen.spot(origin, vibe, i);
            Vec3 n = origin.subtract(spot).multiply(1, 0, 1).normalize();
            Vec3 mouth = com.jayptucker.heroesevolved.combo.Elsewhen.mouth(spot, h);
            float wide = smooth(open, open + 4, t) * (1 - smooth(shut + i, shut + i + 3, t)), alpha = 1 - smooth(shut + i + 1, shut + i + 4, t);
            iris(c, mouth, n, hw, hh, wide, alpha, clock + i * 37, false, 0);
            if (!c.glow()) continue;
            // Torn open by a filament off the palm.
            if (owner != null && t < open + 6) {
                float feed = fade(t - open, 6, 1, 3);
                Vec3 hand = palm(c, owner, mouth.subtract(owner.getEyePosition(c.partial)).normalize(), i % 2 == 1);
                filament(c, hand, mouth, .08F, clock * 2 + i, feed * .9F, WHITE);
                c.glow(hand, .18F, BLUE, feed * .7F);
                if (t < open + 3) c.glow(mouth, .5F * (1 - (t - open) / 3), WHITE, 1 - (t - open) / 3);
            }
            // The selves step out: a front bursts out of the mouth toward the foe.
            if (t >= step && t < step + 8) {
                float k = smooth(step, step + 8, t);
                front(c, mouth.add(n.scale(.2 + k * 1.2)), n, (float) hw * (.7F + .5F * k), (float) hh * (.6F + .4F * k), t * .3F + i, 1 - k, .3F);
            }
            if (t >= shut + i && t < shut + i + 4) {
                float k = (t - shut - i) / 4;
                c.glow(mouth, (float) hh * (1 - k), WHITE, 1 - k);
            }
        }
    }

    /**
     * Stormgate, Vibe's half: a breach torn open high over the foe into a storm somewhere else, fed from both palms; the
     * mouth's lip flares as each small bolt comes through it and blazes for the great one; it slams shut once the storm
     * is spent. Origin the foe's feet when it began, target the electrokinetic's, scale the foe's height, seed its id.
     */
    static void stormgateBreach(Canvas c, SetPieceClient.Active a, float t) {
        if (c.solid()) return;
        int open = com.jayptucker.heroesevolved.combo.Stormgate.OPEN, land = com.jayptucker.heroesevolved.combo.Stormgate.LAND,
                shut = com.jayptucker.heroesevolved.combo.Stormgate.SHUT;
        Vec3 sky = com.jayptucker.heroesevolved.combo.Stormgate.gate(a.origin());
        float r = com.jayptucker.heroesevolved.combo.Stormgate.MOUTH, clock = clock(a, t);
        skyBreach(c, a, sky, r, t, open, shut, clock);
        if (!c.glow()) return;
        // The lip flares as each bolt comes through, and blazes for the great one.
        for (int i = 0; i <= com.jayptucker.heroesevolved.combo.Stormgate.BOLTS; i++) {
            int at = i < com.jayptucker.heroesevolved.combo.Stormgate.BOLTS ? com.jayptucker.heroesevolved.combo.Stormgate.boltAt(i) : land;
            float k = t - at;
            if (k < 0 || k >= 5) continue;
            float g = 1 - k / 5, big = at == land ? 1.6F : 1;
            c.ring(sky, new Vec3(0, -1, 0), r * (1.05F + .35F * big * k / 5), .06F * big, 0, Mth.TWO_PI, WHITE, g);
            c.glow(sky, r * .8F * big * g, ICE, g * .7F);
        }
    }

    /**
     * Endless Fall, Vibe's half: a breach opens on the ground under the foe and another torn open high over it, fed from
     * both palms. Each time the foe drops through the floor a ring snaps round the lower mouth, and each time it falls
     * out of the sky a front bursts down from the upper one; the floor breach slams shut with a flash just before the
     * last fall lands, so the foe hits the ground. A boss is never dropped: only the sky breach opens. Origin the foe's
     * feet when it began, target the flier's start, scale the foe's height (plus {@code EndlessFall.UNHELD} for a boss),
     * seed its id; the beats are {@code EndlessFall}'s.
     */
    static void fallBreaches(Canvas c, SetPieceClient.Active a, float t) {
        if (c.solid()) return;
        boolean held = a.scale() < com.jayptucker.heroesevolved.combo.EndlessFall.UNHELD;
        final Vec3 UP = new Vec3(0, 1, 0);
        var foe = c.level.getEntity(a.seed());
        float width = foe != null ? PowerCombos.width(foe) : .6F;
        int open = com.jayptucker.heroesevolved.combo.EndlessFall.OPEN, land = com.jayptucker.heroesevolved.combo.EndlessFall.LAND,
                falls = com.jayptucker.heroesevolved.combo.EndlessFall.FALLS.length;
        Vec3 feet = a.origin(), sky = com.jayptucker.heroesevolved.combo.EndlessFall.sky(feet), floor = feet.add(0, .06, 0);
        float r = com.jayptucker.heroesevolved.combo.EndlessFall.mouth(width), clock = clock(a, t);
        skyBreach(c, a, sky, r, t, open, land + 2, clock);
        if (held) {
            // The floor: opened as the sky one is, slammed shut a tick before the blow.
            float wide = smooth(2, open, t) * (1 - smooth(land - 2, land, t)), alpha = 1 - smooth(land - 1, land + 2, t);
            iris(c, floor, UP, r, r, wide, alpha, clock * 1.2F, false, 0);
            if (c.glow() && t >= land - 2 && t < land + 3) {
                float k = (t - land + 2) / 5;
                c.glow(floor.add(0, r * .5F * (1 - k), 0), r * (1 - k) * .6F + .1F, WHITE, 1 - k);
            }
        }
        if (!c.glow()) return;
        // A ring snapping round the floor each time the foe goes through, and a front bursting down out of the sky each
        // time it comes out (the last one through the sky is the flier's dive too).
        for (int i = 0; i < falls; i++) {
            int out = com.jayptucker.heroesevolved.combo.EndlessFall.fallAt(i), in = com.jayptucker.heroesevolved.combo.EndlessFall.fallAt(i + 1);
            if (held && t >= out && t < out + 8) {
                float k = smooth(0, 8, t - out);
                c.ring(sky.add(0, -.3 - 1.4 * k, 0), UP, r * (.8F + .6F * k), .06F, 0, Mth.TWO_PI, ICE, (1 - k) * .9F);
                c.ring(sky.add(0, -.05, 0), UP, r * (1 + .3F * k), .04F, 0, Mth.TWO_PI, WHITE, (1 - k));
            }
            if (held && i < falls - 1 && t >= in - 1 && t < in + 6) {
                float k = smooth(in - 1, in + 6, t);
                c.ring(floor.add(0, .04, 0), UP, r * (1 + .9F * k), .06F, 0, Mth.TWO_PI, ICE, 1 - k);
            }
        }
        // The column between them, lit faintly while the fall loops.
        float column = smooth(open, open + 4, t) * (1 - smooth(land - 2, land + 2, t));
        if (held && column > .01F) {
            c.line(floor.add(0, .1, 0), sky.add(0, -.1, 0), r * 1.2F, DEPTH, column * .07F, column * .1F);
            c.line(floor.add(0, .1, 0), sky.add(0, -.1, 0), .03F, ICE, column * .25F, column * .35F);
        }
        if (t >= land && t < land + 14) {
            float k = smooth(0, 12, t - land);
            c.ring(floor.add(0, .05, 0), UP, r + 3.4F * k, .07F * (1 - k) + .02F, 0, Mth.TWO_PI, BLUE, (1 - k) * .8F);
        }
    }

    /**
     * Many Doors, Vibe's half: a door torn open beside the speedster, facing them, and six round the foe, facing it, each
     * by a filament off a palm. A front bursts out of every door toward the foe each time the speedsters come through,
     * the speedster's own door flashes as they run in and as they step back out, and all of them slam shut with a
     * flash. Origin the foe's feet when it began, target the speedster's, scale the foe's height, seed its id; the doors
     * are {@code ManyDoors}'.
     */
    static void doorsBreaches(Canvas c, SetPieceClient.Active a, float t) {
        if (c.solid()) return;
        Vec3 origin = a.origin(), from = a.target();
        int shut = com.jayptucker.heroesevolved.combo.ManyDoors.SHUT, in = com.jayptucker.heroesevolved.combo.ManyDoors.IN,
                out = com.jayptucker.heroesevolved.combo.ManyDoors.OUT;
        double hw = com.jayptucker.heroesevolved.combo.ManyDoors.HALF_WIDTH, hh = com.jayptucker.heroesevolved.combo.ManyDoors.HALF_HEIGHT;
        float clock = clock(a, t);
        LivingEntity owner = a.bound(c) instanceof LivingEntity body ? body : null;
        for (int i = -1; i < com.jayptucker.heroesevolved.combo.ManyDoors.DOORS; i++) {
            int open = com.jayptucker.heroesevolved.combo.ManyDoors.opens(i);
            if (t < open) continue;
            Vec3 spot = i < 0 ? com.jayptucker.heroesevolved.combo.ManyDoors.own(origin, from) : com.jayptucker.heroesevolved.combo.ManyDoors.spot(origin, from, i);
            // Round the foe a door faces it; the speedster's own faces them, so they run into its face.
            Vec3 n = (i < 0 ? from.subtract(spot) : origin.subtract(spot)).multiply(1, 0, 1);
            n = n.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : n.normalize();
            Vec3 mouth = com.jayptucker.heroesevolved.combo.ManyDoors.mouth(spot);
            int last = shut + Math.max(0, i);
            float wide = smooth(open, open + 4, t) * (1 - smooth(last, last + 3, t)), alpha = 1 - smooth(last + 1, last + 4, t);
            iris(c, mouth, n, hw, hh, wide, alpha, clock + (i + 1) * 37, false, 0);
            if (!c.glow()) continue;
            if (owner != null && t < open + 6) {
                float feed = fade(t - open, 6, 1, 3);
                Vec3 hand = palm(c, owner, mouth.subtract(owner.getEyePosition(c.partial)).normalize(), (i & 1) == 1);
                filament(c, hand, mouth, .07F, clock * 2 + i, feed * .9F, WHITE);
                c.glow(hand, .16F, BLUE, feed * .7F);
                if (t < open + 3) c.glow(mouth, .45F * (1 - (t - open) / 3), WHITE, 1 - (t - open) / 3);
            }
            if (i < 0) {
                // The speedster's own door: a flash as they run in, and as they step back out.
                for (int beat : new int[]{in, out}) if (t >= beat - 1 && t < beat + 5) {
                    float k = smooth(beat - 1, beat + 5, t);
                    front(c, mouth.add(n.scale(.15 + k * .6)), n, (float) hw * (.7F + .5F * k), (float) hh * (.6F + .4F * k), t * .3F, 1 - k, .3F);
                    c.glow(mouth, (float) hh * .6F * (1 - k), WHITE, (1 - k) * .8F);
                }
                continue;
            }
            // Every time the speedsters come through: a front bursting out toward the foe.
            for (int strike : com.jayptucker.heroesevolved.combo.ManyDoors.STRIKES) {
                float since = t - strike + 2;
                if (since < 0 || since >= 7) continue;
                float k = smooth(0, 7, since);
                front(c, mouth.add(n.scale(.2 + k * 1.1)), n, (float) hw * (.7F + .5F * k), (float) hh * (.6F + .4F * k), t * .3F + i, 1 - k, .3F);
            }
            if (t >= last && t < last + 4) {
                float k = (t - last) / 4;
                c.glow(mouth, (float) hh * (1 - k), WHITE, 1 - k);
            }
        }
    }
}
