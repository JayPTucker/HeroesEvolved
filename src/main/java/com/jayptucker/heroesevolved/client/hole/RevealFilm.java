package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.RevealGeometry;
import com.jayptucker.heroesevolved.entity.client.SealBody;
import com.jayptucker.heroesevolved.network.PlungeSeenPayload;
import com.jayptucker.heroesevolved.network.RevealPayload;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.endgame.RevealGeometry.*;

/**
 * The Dragon's fall and Sylar's reveal ({@code endgame/Reveal}) on the screen of whoever is in it. Its one idea is who looks at whom
 * ({@link RevealGeometry}): they look at each other, and it laughs; the thing on his face comes off; he walks past every one of their
 * faces, and stops, on every screen, before whoever is watching, and looks them in the eye; and then there is far more of him than of
 * them. The Dragon, and he, are moved here by the shared path, so that no lag of the server's is seen in it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class RevealFilm {
    private static @Nullable RevealPayload told;
    private static @Nullable ClientLevel where;
    /** All the others of him: bodies that are in no world, and only drawn. */
    private static final List<SylarEntity> OTHERS = new ArrayList<>();
    private static final Map<Integer, FilmBodies.Body> TURNED = new HashMap<>();
    private static @Nullable Vec3 stood;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return told == null ? 0 : told.end(); }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return told != null && Minecraft.getInstance().level == where; }
        @Override public float black(float t) { return RevealGeometry.black(t, told.from(), told.end()); }
        @Override public void skipped() { PacketDistributor.sendToServer(PlungeSeenPayload.INSTANCE); }
        @Override public void sound(int at) {
            if (at == OWN || at == AGAIN) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, 1, .7F);
        }
        @Override public boolean hides(Entity e, float t) { return RevealFilm.hides(e, t); }
        @Override public void stage(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) { others(cam, t, pose, buffers); }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return RevealFilm.looks(mark(who), t); }
        @Override public float quick(Player who, int t) { return t <= told.from() + SEEN ? 1 : t >= LAUGHS && t < LAUGHS + 14 ? .34F : .2F; }
        @Override public @Nullable Vec3 placed(Player who) { return mark(who); }
        @Override public @Nullable Vec3 stands(Player who, int t) { return mark(who); }
    };

    /** The laugh: their heads come round to it. */
    private static final int LAUGHS = EndGeometry.LAUGH_AT + 3;

    private RevealFilm() {}

    /** The server's word ({@link RevealPayload}): it begins, or the rest of it goes otherwise, or it is off. */
    public static void told(RevealPayload p) {
        Minecraft mc = Minecraft.getInstance();
        boolean in = p.end() > 0 && mc.level != null && mc.player != null && p.people().contains(mc.player.getId());
        // (Only its end has moved: the picture goes on as it was.)
        if (in && told != null && where == mc.level && t(0) >= 0 && p.start() == told.start()) { told = p; return; }
        MomentFilm.stop(REEL);
        gone();
        if (!in) return;
        told = p;
        where = mc.level;
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    private static void gone() { told = null; where = null; stood = null; OTHERS.clear(); TURNED.clear(); }

    /** Ticks into it on this screen, or -1. */
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { gone(); }

    // ------------------------------------------------------------------ where everyone is

    private static Vec3 mark(Player who) {
        int slot = told.people().indexOf(who.getId());
        return slot < 0 || slot >= told.marks().size() ? who.position() : told.marks().get(slot);
    }
    private static List<Vec3> marks() { List<Vec3> all = new ArrayList<>(told.marks()); all.addAll(told.beside()); return all; }
    private static @Nullable Vec3 own() { Player me = Minecraft.getInstance().player; return me == null ? null : mark(me); }
    private static @Nullable SylarEntity him() { return where != null && where.getEntity(EndClientState.view().boss()) instanceof SylarEntity him ? him : null; }

    /** {@code at} on the ground there, however the server's idea of it goes. */
    private static Vec3 on(Vec3 at) {
        double y = EndGeometry.waveHeight(where, at.x, at.z, told.lay().y) - .1;
        return new Vec3(at.x, Math.abs(y - told.lay().y) > 6 ? told.lay().y : y, at.z);
    }
    /** Where he is, on this screen: for the line that is each one's own, right before whoever is watching. */
    private static Vec3 him(float t) {
        Vec3 own = own();
        return on(t >= OWN && t < CENTURIES && own != null ? before(told.lay(), own) : RevealGeometry.him(told.lay(), told.to(), told.count(), t));
    }
    /** Between two ticks of it, as his body is drawn. */
    private static Vec3 drawn(float t) {
        int a = Mth.floor(t);
        Vec3 was = him(a), next = him(a + 1);
        return was.distanceToSqr(next) > 4 ? was : was.lerp(next, t - a);
    }

    /** What whoever stands at {@code mark} looks at. */
    private static Vec3 looks(Vec3 mark, int t) {
        Vec3 up = new Vec3(0, 1.55, 0), body = told.lay().add(told.to().scale(4)).add(0, 1.6, 0);
        if (t < LANDS) return RevealGeometry.falls(told.lay(), told.to(), t, told.grounded()).add(0, 2, 0);
        if (t < GLANCES) return body;
        if (t < LAUGHS) {
            // It is over. They look at whoever is next to them; or, alone, up at the sky it came out of.
            Vec3 next = null;
            for (Vec3 other : marks()) if (other.distanceToSqr(mark) > .1 && (next == null || other.distanceToSqr(mark) < next.distanceToSqr(mark))) next = other;
            return next == null ? told.lay().add(0, 16, 0) : next.add(up);
        }
        if (t < CHANGE) { Vec3 head = SealBody.point(SealBody.Point.CROWN); return head == null || head.distanceToSqr(body) > 400 ? body : head; }
        if (t < SWAP) return told.lay().add(0, 3.4 - 1.8 * (t - CHANGE) / (double) (SWAP - CHANGE), 0);
        if (t >= OWN && t < CENTURIES) return before(told.lay(), mark).add(up);
        if (t >= ROUND && t < ONE) {
            // One of him and then another, and never the one they have just looked at.
            int i = Math.floorMod((int) (mark.x * 5 + mark.z * 3) + (t - ROUND) / 13 * 5, RING);
            return RevealGeometry.ring(i, middle(), told.to(), wide(told.count())).add(up);
        }
        return him(t).add(up);
    }

    private static boolean hides(Entity e, float t) {
        if (told == null) return false;
        if (e == Minecraft.getInstance().player) return t >= OWN && t < CENTURIES;
        if (e instanceof Player || e instanceof EnderDragon || told.with().contains(e.getId()) || OTHERS.contains(e)) return false;
        // (He is one of all those round them.)
        if (e == him()) return t >= ROUND && t < ONE;
        return e instanceof LivingEntity || e instanceof Projectile;
    }

    /** The Dragon, he, Peter and Claire go where the film has them, on this screen's own clock. */
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        float at = t(0);
        if (at < 0 || mc.isPaused() || mc.player == null) return;
        int t = Mth.floor(at);
        for (int i = 0; i < told.with().size() && i < told.beside().size(); i++) {
            Entity e = where.getEntity(told.with().get(i));
            if (e == null) continue;
            Vec3 mark = told.beside().get(i);
            FilmBodies.put(e, mark, mark);
            turn(e, looks(mark, t), t <= told.from() + SEEN ? 1 : .2F);
        }
        if (t < SWAP && where.getEntity(EndClientState.view().dragon()) instanceof EnderDragon dragon)
            FilmBodies.put(dragon, RevealGeometry.falls(told.lay(), told.to(), t, told.grounded()), RevealGeometry.falls(told.lay(), told.to(), t + 1, told.grounded()));
        SylarEntity him = him();
        if (him != null && t >= SWAP) {
            Vec3 was = stood == null ? him(t) : stood, now = him(t + 1);
            boolean cut = was.distanceToSqr(now) > 4;
            FilmBodies.put(him, cut ? now : was, now);
            him.setDeltaMovement(Vec3.ZERO);
            him.walkAnimation.setSpeed(cut ? 0 : Math.min(1, (float) now.subtract(was).horizontalDistance() * 4.4F));
            stood = now;
            Vec3 own = own(), sees = t >= OWN && t < CENTURIES && own != null ? own.add(0, 1.62, 0) : sees(told.lay(), told.to(), told.count(), t);
            turn(him, sees, cut || t < SWAP + 2 ? 1 : t >= CENTURIES && t < CENTURIES + 20 || t >= TURN && t < TURN + 8 ? .3F : .24F);
        }
        for (SylarEntity e : OTHERS) e.tickCount++;
    }

    private static void turn(Entity e, Vec3 to, float quick) {
        Vec3 way = to.subtract(e.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z)), pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        FilmBodies.Body body = TURNED.computeIfAbsent(e.getId(), id -> new FilmBodies.Body(e.position(), yaw));
        if (quick >= 1) { body.body = body.head = yaw; body.pitch = pitch; }
        FilmBodies.turn(e, body, yaw, yaw, pitch, quick);
    }

    // ------------------------------------------------------------------ all of him

    /** What is on his face, or in his hand, of the Dragon: 0 nothing, 1 on his face, 2 in his hand, and on up to 3 as it goes to dust there. */
    public static float mask(SylarEntity body, float partial) {
        float t = t(partial);
        if (t < SWAP || t >= DUST || body != him()) return 0;
        return t < OFF ? 1 : 2 + Mth.clamp((t - LETS_GO) / (DUST - LETS_GO), 0, .999F);
    }

    /** How far it is from his face into his hand, 0 to 1. */
    public static float handed(float partial) { return k(t(partial), OFF, OFF + 7); }

    private static Vec3 middle() { return told.lay().add(told.to().scale(AWAY)); }

    private static SylarEntity other(int i) {
        while (OTHERS.size() <= i) {
            SylarEntity e = ModEntities.SYLAR.get().create(where);
            e.beginInheritance();
            e.setSilent(true);
            e.tickCount = 40 + 17 * OTHERS.size();
            e.swing(Swing.CALM, 1);
            OTHERS.add(e);
        }
        return OTHERS.get(i);
    }
    private static void does(SylarEntity e, Swing swing, int windup) {
        if (com.jayptucker.heroesevolved.story.actor.SwordMotion.swing(e.swing()) != swing) e.swing(swing, windup);
    }

    private static void others(Vec3 cam, float t, PoseStack pose, MultiBufferSource buffers) {
        if (told == null) return;
        Vec3 lay = told.lay(), to = told.to(), them = middle();
        if (t >= ROUND && t < ONE) {
            for (int i = 0; i < RING; i++) {
                Vec3 at = on(ring(i, them, to, wide(told.count())));
                SylarEntity e = other(i);
                does(e, Swing.PROWL, 1);
                body(e, at, them.add(0, 1.4, 0), 1, cam, t, pose, buffers);
            }
            return;
        }
        int all = crowd(t);
        for (int i = 0; i < all; i++) {
            Vec3 at = on(second(i, lay, to));
            SylarEntity e = other(i);
            // With their backs to them, as he has; and then every one of them looks round.
            float round = Mth.clamp((t - TURN - 1.2F * RevealGeometry.hash(i)) / 5, 0, 1);
            does(e, round > 0 ? Swing.PROWL : Swing.CALM, 1);
            Vec3 away = at.subtract(to.scale(10)).add(0, 1.6, 0), look = them.add(0, 1.4, 0);
            body(e, at, round >= 1 ? look : away, 1, cam, t, pose, buffers, round, look);
        }
    }
    private static void body(SylarEntity e, Vec3 at, Vec3 sees, float quick, Vec3 cam, float t, PoseStack pose, MultiBufferSource buffers) { body(e, at, sees, quick, cam, t, pose, buffers, 0, sees); }
    private static void body(SylarEntity e, Vec3 at, Vec3 sees, float quick, Vec3 cam, float t, PoseStack pose, MultiBufferSource buffers, float round, Vec3 then) {
        Vec3 way = sees.subtract(at), last = then.subtract(at);
        float yaw = Mth.rotLerp(round * round * (3 - 2 * round), (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) Math.toDegrees(Math.atan2(-last.x, last.z)));
        FilmBodies.put(e, at, at);
        e.setYRot(yaw);
        e.yRotO = e.yBodyRot = e.yBodyRotO = e.yHeadRot = e.yHeadRotO = yaw;
        e.setXRot(0);
        e.xRotO = 0;
        Careful.draw(e, pose, buffers, to -> Minecraft.getInstance().getEntityRenderDispatcher().render(e, at.x - cam.x, at.y - cam.y, at.z - cam.z, yaw, t - Mth.floor(t), pose, to,
                LevelRenderer.getLightColor(where, BlockPos.containing(at.add(0, 1, 0)))));
    }

    // ------------------------------------------------------------------ the lens

    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }
    private static Vec3 up(double y) { return new Vec3(0, y, 0); }
    /** A jolt at {@code at}, dying away. */
    private static Vec3 jolt(float t, float at, double size) {
        if (t < at) return Vec3.ZERO;
        double s = size * Math.exp(-(t - at) / 7) * VisualComfort.shakeScale();
        return new Vec3(s * Mth.sin(t * 2.3F), s * Mth.sin(t * 3.1F + 1), s * Mth.cos(t * 2.7F));
    }
    private static Vec3 crown(float t) {
        Vec3 guess = told.lay().add(told.to().scale(7)).add(0, 2.2, 0), now = SealBody.point(SealBody.Point.CROWN);
        return now == null || now.distanceToSqr(guess) > 144 ? guess : now.lerp(guess, .5);
    }

    private static @Nullable Vec3[] lens(float t) {
        if (told == null) return null;
        Vec3 lay = told.lay(), to = told.to(), side = across(to), them = middle(), faces = them.add(0, 1.35, 0), him = drawn(t);
        double wide = wide(told.count());
        // Beside whoever stands nearest the middle, never behind somebody's head.
        double gap = told.count() % 2 == 0 ? 0 : told.count() == 1 ? .95 : SIDE / 2;
        if (t < 30) {
            // Low behind them: it comes down out of the sky at them, over their heads, and hits.
            Vec3 falls = RevealGeometry.falls(lay, to, t, told.grounded()).add(0, 2, 0);
            return shot(clear(faces, them.add(to.scale(4.4 + .5 * wide)).add(side.scale(gap + .5)).add(up(.7)).add(jolt(t, LANDS, .4))), falls.lerp(faces, .22 + .2 * k(t, 14, 30)));
        }
        if (t < EndGeometry.LAUGH_AT) {
            // The two sizes of them, from the side, and nothing moving: it is over.
            Vec3 mid = lay.add(to.scale(7.2));
            return shot(clear(mid.add(up(2)), mid.add(side.scale(-15.5 - wide + 1.2 * k(t, 30, 58))).add(up(2.1)).add(jolt(t, LANDS, .3))), mid.add(up(1.8)));
        }
        if (t < 104) {
            // Their faces, coming round to it.
            float in = k(t, EndGeometry.LAUGH_AT, 104);
            return shot(clear(faces, them.subtract(to.scale(3.4 + 1.12 * wide - .6 * in)).add(side.scale(-1.7 - .2 * wide)).add(up(1.25))), them.add(up(1.3)));
        }
        if (t < CHANGE) {
            // Close, down by its jaw, as it laughs.
            Vec3 head = crown(t);
            float in = k(t, 104, CHANGE);
            return shot(clear(faces, head.add(to.scale(4.6 - .7 * in)).add(side.scale(-2.7 + .8 * in)).add(up(-.9))), head.add(up(-.55)));
        }
        if (t < SWAP - 12) {
            // From among them: it folds up into itself, and shuts.
            float in = k(t, CHANGE, SWAP - 12);
            return shot(clear(faces, them.add(to.scale(2.3 - .7 * in)).add(side.scale(gap)).add(up(1.95))), lay.add(up(3.1 - .5 * in)));
        }
        if (t < FACES - 28) {
            // It is a man's size, and it is a man.
            float in = k(t, SWAP - 12, FACES - 28);
            return shot(clear(faces, lay.add(to.scale(8.2 - 3 * in)).add(side.scale(.8 - .8 * in)).add(up(1.7 - .8 * in))), lay.add(up(2.3 - 1.1 * in)));
        }
        if (t < FACES) {
            // Up him, to what he still has on his face.
            float in = k(t, FACES - 28, FACES - 6);
            return shot(clear(lay.add(up(1.4)), lay.add(to.scale(2.9 - .7 * in)).add(side.scale(-.5)).add(up(.45 + 1.1 * in))), lay.add(up(.55 + 1.05 * in)));
        }
        if (t < MASK) {
            // "You should have seen your faces." So here they are.
            float in = k(t, FACES, MASK);
            double at = told.count() < 3 ? 0 : Mth.lerp(in, -wide * .55, wide * .55), back = told.count() < 3 ? 2.5 + wide - .5 * in : 2.9;
            Vec3 spot = lay.add(to.scale(RevealGeometry.line(at))).add(side.scale(at));
            return shot(clear(spot.add(up(1.5)), spot.subtract(to.scale(back)).add(side.scale(.25)).add(up(1.5))), spot.add(up(1.48)));
        }
        if (t < LIGHT) {
            // He comes to them, and the lens lets him: up close by the time his hand goes to his face, and stays for what it does.
            float in = k(t, MASK, REACHES), low = k(t, OFF, OFF + 16);
            Vec3 spot = him(LIGHT - 1);
            Vec3 from = spot.add(to.scale(3.6 - 1.7 * in + .85 * low)).add(side.scale(-.95 + .35 * in - .25 * low)).add(up(1.62 + .04 * in));
            return shot(clear(faces, from), him.lerp(spot, .4).add(up(1.55 - .17 * low)).add(side.scale(-.12 * low)));
        }
        if (t < WATCHED) {
            // From down at his feet, and behind his head what he fed himself.
            float in = k(t, LIGHT, WATCHED);
            return shot(clear(him.add(up(1)), him.add(to.scale(2.7 - .5 * in)).add(side.scale(.55 - .3 * in)).add(up(.42))), him.add(up(1.62 + .1 * in)));
        }
        if (t < OWN) {
            // Behind his shoulder, past face after face, and every one of them goes with him.
            float come = k(t, WATCHED, WATCHED + 40);
            Vec3 from = him.subtract(to.scale(2.3 + .5 * (1 - come))).add(side.scale(-1.55)).add(up(1.95));
            return shot(clear(him.add(up(1.6)), from), him.add(to.scale(2.2)).add(side.scale(.75)).add(up(1.4)));
        }
        if (t < CENTURIES) {
            // Out of their own eyes: he is looking at whoever is watching this.
            Vec3 own = own();
            float in = k(t, OWN, CENTURIES);
            Vec3 eye = (own == null ? them : own).add(up(1.62)), face = him.add(up(1.6));
            return shot(eye.lerp(face, .08 + .1 * in), face);
        }
        if (t < AGAIN) {
            // Behind them again, and he walks away from them; and as there is more of him the lens has to go up to see it all.
            float off = k(t, SECOND + 6, AGAIN);
            return shot(clear(faces, them.add(to.scale(2.7 + 2.5 * off)).add(side.scale(gap)).add(up(1.75 + 2.4 * off))), lay.add(to.scale(2 - 6 * off)).add(up(1.35 + .1 * off)));
        }
        if (t < ROUND) {
            // In among him, and every head comes round.
            float in = k(t, AGAIN, ROUND);
            return shot(clear(him.add(up(1.6)), him.add(to.scale(4.3 - 1.3 * in)).add(side.scale(-1.4 + .5 * in)).add(up(1.5))), him.add(up(1.55)));
        }
        if (t < ONE) {
            // And they are in the middle of him. From over their heads, turning.
            float in = (t - ROUND) / (ONE - ROUND);
            double a = -.9 + 1.0 * in, r = 5.2 + .9 * wide;
            return shot(them.add(to.scale(Math.cos(a) * r)).add(side.scale(Math.sin(a) * r)).add(up(7.6 + .8 * wide - 1.2 * in)), them.add(up(.5)));
        }
        if (told.free() >= 0 && t >= told.free() && t < told.words()) return suits(t - told.free(), him, them, faces, side, to, wide, gap);
        if (told.peter() >= 0 && t >= told.peter() - 3 && t < told.last() - 3) {
            // The one he left on his knees.
            Vec3 peter = told.beside().isEmpty() ? them : told.beside().getFirst();
            float in = k(t, told.peter() - 3, told.last());
            return shot(clear(peter.add(up(1.5)), peter.subtract(to.scale(2.3 - .4 * in)).add(side.scale(.75)).add(up(1.5))), peter.add(up(1.5)));
        }
        if (t < told.last() - 3) {
            // One of him, and nobody has moved.
            float in = k(t, told.words(), told.last());
            return shot(clear(him.add(up(1.6)), him.add(to.scale(3.3 - .7 * in)).add(side.scale(.9)).add(up(1.55))), him.add(up(1.5)));
        }
        // As it began: low behind them, with him where the Dragon was.
        float in = k(t, told.last() - 3, told.end());
        return shot(clear(faces, them.add(to.scale(4.4 + .5 * wide - 1.6 * in)).add(side.scale(gap)).add(up(.7 + .7 * in))), him.add(up(1.5)).lerp(faces, .12));
    }

    /** What he does about the charge in their suits ({@code endgame/FreeEnergy}), {@code t} ticks into it. */
    private static Vec3[] suits(float t, Vec3 him, Vec3 them, Vec3 faces, Vec3 side, Vec3 to, double wide, double gap) {
        // Over his shoulder, from high enough that he hides none of them: he hears it, and it goes out over them.
        if (t < EndGeometry.FREE_REACH) return shot(clear(him.add(up(1.6)), him.subtract(to.scale(2.8 - .4 * k(t, 0, EndGeometry.FREE_REACH))).add(side.scale(-1)).add(up(2.6))), them.add(up(.7)));
        // His hand; and then all of it, from the side.
        if (t < EndGeometry.FREE_BOLT) return shot(clear(him.add(up(1.6)), him.add(to.scale(3)).add(side.scale(-1.7)).add(up(1.35))), him.add(up(1.4)));
        if (t < EndGeometry.FREE_DRY) {
            Vec3 mid = him.lerp(them, .5);
            return shot(clear(mid.add(up(1.4)), mid.add(side.scale(-10.5 - .8 * wide + 1.2 * k(t, EndGeometry.FREE_BOLT, EndGeometry.FREE_DRY))).add(up(2.2)).add(jolt(t, EndGeometry.FREE_BOLT, .2))), mid.add(up(1.3)));
        }
        // Low before him as it bursts out of him; and he tells them what they are.
        float in = k(t, EndGeometry.FREE_DRY, EndGeometry.FREE_TICKS);
        return shot(clear(him.add(up(1)), him.add(to.scale(4.2 - 1.6 * in)).add(side.scale(.9)).add(up(.7 + .8 * in)).add(jolt(t, EndGeometry.FREE_BURST, .3))), him.add(up(1.4 + .1 * in)));
    }

    private static Vec3[] shot(Vec3 from, Vec3 at) { return new Vec3[]{from, at}; }

    /** {@code from}, or as near it as {@code anchor} can be seen from, and never under the ground. */
    private static Vec3 clear(Vec3 anchor, Vec3 from) {
        Minecraft mc = Minecraft.getInstance();
        double floor = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, Mth.floor(from.x), Mth.floor(from.z)) + .35;
        if (from.y < floor && floor < from.y + 5) from = new Vec3(from.x, floor, from.z);
        HitResult hit = mc.level.clip(new ClipContext(anchor, from, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS ? from : hit.getLocation().lerp(anchor, .06);
    }

    /** Where what he fed himself hangs, so that it is behind his head however the lens moves; null before and after it. */
    public static @Nullable Vec3 sun(float partial, Vec3 lens) {
        float t = t(partial);
        if (t < LIGHT || t >= WATCHED) return null;
        Vec3 head = drawn(t).add(0, 1.72, 0);
        return head.add(head.subtract(lens).normalize().scale(15));
    }
    /** Where it all is, for what is drawn there; null with no film on. */
    public static @Nullable Vec3 lay() { return told == null ? null : told.lay(); }
    public static @Nullable Vec3 to() { return told == null ? null : told.to(); }
    /** Where he is drawn, or null when the film isn't on. */
    public static @Nullable Vec3 drawnAt(float partial) { float t = t(partial); return t < SWAP ? null : drawn(t); }

    /** How wide the lens is, whatever anyone's own field of view. */
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        event.setFOV(t < 30 ? 56 : t < EndGeometry.LAUGH_AT ? 48 : t < 104 ? 46 : t < CHANGE ? 50 : t < SWAP - 12 ? 58 : t < FACES - 28 ? 46 : t < FACES ? 42 : t < MASK ? 40
                : t < LIGHT ? 44 : t < WATCHED ? 52 : t < OWN ? 50 : t < CENTURIES ? 46 - 4 * k(t, OWN, CENTURIES) : t < AGAIN ? 56 : t < ROUND ? 48 : t < ONE ? 60
                : told.free() >= 0 && t >= told.free() && t < told.words() ? 50 : told.peter() >= 0 && t >= told.peter() - 3 && t < told.last() - 3 ? 40 : t < told.last() - 3 ? 44 : 38);
    }

    @SubscribeEvent public static void name(RenderNameTagEvent event) { if (t(0) >= 0) event.setCanRender(TriState.FALSE); }
}
