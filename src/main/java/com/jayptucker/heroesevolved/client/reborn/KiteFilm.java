package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.client.effects.setpiece.KiteArt;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyBlade;
import com.jayptucker.heroesevolved.guynorman.GuyEntity;
import com.jayptucker.heroesevolved.guynorman.GuyGeometry;
import com.jayptucker.heroesevolved.guynorman.GuyMotion;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.KitePayload;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.reborn.KiteGeometry;
import com.jayptucker.heroesevolved.reborn.KiteGeometry.Comes;
import com.jayptucker.heroesevolved.reborn.KiteGeometry.Goes;
import com.jayptucker.heroesevolved.reborn.Supper;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.turning.Masts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * The two films at the third mast, on the screens of whoever is at its foot ({@code reborn/ThirdMast}): the lens, himself, and what is heard. All of it
 * is on {@link KiteGeometry}'s beats, and the light in it is {@link KiteArt}'s.
 * <p>
 * Both are told by one line of light, and by who is thought to be on the end of it. In the first it goes up and everybody looks up after it, and
 * something has hold of the other end; and then the lens is where she would be, up there, and is wound in, pull by pull, down to a face that has been
 * waiting for it for months. He looks into his palm, and there is nobody: and only now does he see that there are people there. In the second he has been
 * made to let go. The light stands up, and bends away over the hills with the two others, and he sees that it has only ever been over there.
 * <p>
 * The Guynorman in them is this screen's own: the server has none while they play.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class KiteFilm {
    private static final int HIS_ID = -73_033;
    /** The shots of the first that aren't beats of it: up the mast past everybody; the hand; him from behind his own loops of it; his palm; and them. */
    private static final int LOOKING_UP = 40, HAND = 142, LOOPS = 270, PALM = Comes.ENDS, THEM = Comes.SEES;
    /** How far out he already is, in the second, when we see him go. */
    private static final double SETS_OUT = 17;

    private static @Nullable KitePayload told;
    private static OutpostStructure.@Nullable Site site;
    private static @Nullable ClientLevel where;
    private static @Nullable GuyEntity him;
    /** Where the lens stands behind him as he goes: trees stand differently round every mast. */
    private static @Nullable Vec3 behind;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return KiteGeometry.end(goes()); }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) {
            if (goes()) return Math.max(1 - Mth.clamp(t / 3, 0, 1), Mth.clamp((t - Goes.BLACK) / 10, 0, 1));
            return Math.max(1 - Mth.clamp((t - 2) / 12, 0, 1), t >= Comes.FALLS ? 1 : 0);
        }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) { if (site != null) if (goes()) after(at); else winding(at); }
        @Override public boolean hides(Entity e, float t) { return e instanceof LivingEntity && e != him && !(e instanceof Player); }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) {
            if (site == null) return null;
            Vec3 lamp = KiteGeometry.lamp(site);
            if (goes()) { Where he = he(t); return t < Goes.FACE || he == null ? lamp.add(0, 20, 0) : he.at.add(0, 3, 0); }
            if (t < Comes.SHAKES) return lamp.add(0, -14 + 40 * Comes.up(t), 0);
            return t < Comes.HAND - 6 ? lamp.add(0, 12, 0) : KiteGeometry.his(site).add(0, 3.6, 0);
        }
        @Override public float quick(Player who, int t) { return t < 2 ? 1 : .22F; }
        @Override public @Nullable Vec3 placed(Player who) {
            int i = told == null || site == null ? -1 : told.people().indexOf(who.getId());
            return i < 0 ? null : KiteGeometry.crowd(site, i);
        }
    };

    private KiteFilm() {}

    /** The server's word. */
    public static void told(KitePayload p) {
        stop();
        Minecraft mc = Minecraft.getInstance();
        if (p.film() == KitePayload.NONE || mc.level == null) return;
        told = p;
        site = p.site();
        where = mc.level;
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    static void stop() { gone(); MomentFilm.stop(REEL); told = null; site = null; where = null; behind = null; }

    private static boolean here() { return where != null && Minecraft.getInstance().level == where; }
    /** Whether it is the second of them (each has its own music: {@code client/sound/SceneMusic}). */
    public static boolean goes() { return told != null && told.film() == KitePayload.GOES; }
    /** Ticks into the film on this screen, or -1. */
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return here() && t(0) >= 0; }
    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }

    // ------------------------------------------------------------------ him

    /** Where he is, which way he looks, what he does, and how far he has walked. */
    private record Where(Vec3 at, float yaw, GuyAct act, double age, double walked, double pace) {}

    /** The way to where the light comes down, level. */
    private static Vec3 way() {
        Vec3 to = Vec3.atCenterOf(told.goes()).subtract(KiteGeometry.his(site)).multiply(1, 0, 1);
        return to.lengthSqr() < 1 ? new Vec3(0, 0, 1) : to.normalize();
    }
    private static float turned(float from, float to, float k) { return from + Mth.wrapDegrees(to - from) * k; }

    /** Him at {@code t}, or null while he isn't in it. */
    private static @Nullable Where he(float t) {
        if (told == null || site == null || where == null) return null;
        Vec3 on = KiteGeometry.his(site);
        float mast = KiteGeometry.yaw(on, KiteGeometry.foot(site)), them = KiteGeometry.atThem(site);
        if (!goes()) {
            if (t < HAND) return null;
            if (t < Comes.WINDS) return new Where(on, mast, GuyAct.WINDS, GuyGeometry.TAKES * k(t, HAND, Comes.HAND + 14), 0, 0);
            if (t < Comes.ENDS) return new Where(on, mast, GuyAct.WINDS, GuyGeometry.TAKES + t - Comes.WINDS, 0, 0);
            float age = t - Comes.ENDS;
            return new Where(on, turned(mast, them, k(age, GuyMotion.SEES_THEM - 2, GuyMotion.SEES_THEM + 16)), GuyAct.NOBODY, age, 0, 0);
        }
        float over = KiteGeometry.yaw(Vec3.ZERO, way());
        if (t < Goes.WALKS) return new Where(on, turned(mast, over, k(t, Goes.SKY + 10, Goes.FACE - 10)), GuyAct.WATCHES, t, 0, 0);
        double walked = SETS_OUT + (t - Goes.WALKS) * Goes.PACE;
        return new Where(Supper.ground(where, KiteGeometry.at(site, 10.5, 10.5, 1).add(way().scale(walked))), over, GuyAct.STAND, 0, walked, 1);
    }
    /** All of his bones at {@code t}. */
    private static @Nullable Map<GuyRig.Bone, GuyRig.Placed> bones(Where w, float t) {
        return GuyRig.bones(GuyMotion.pose(new GuyMotion.Show(w.act, w.age, GuyGeometry.SIZES[0], GuyGeometry.SIZES[0], 1, 0, GuyBlade.TIME, null, w.walked, w.pace, t)));
    }
    private static Vec3 bone(float t, GuyRig.Bone bone, double x, double y, double z) {
        Where w = he(t);
        return w == null ? KiteGeometry.his(site).add(0, 3, 0) : GuyRig.world(w.at, w.yaw, bones(w, t), bone, x, y, z);
    }

    private static void gone() {
        if (him != null && him.level() instanceof ClientLevel level) level.removeEntity(HIS_ID, Entity.RemovalReason.DISCARDED);
        him = null;
    }
    /** Before each frame: he is where he is at that moment of it. */
    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) {
        if (told == null) return;
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        Where w = t < 0 ? null : he(t);
        if (w == null) { gone(); return; }
        if (him == null || him.level() != where || him.isRemoved()) {
            him = new GuyEntity(ModEntities.GUYNORMAN.get(), where);
            him.setId(HIS_ID);
            where.addEntity(him);
        }
        him.played = new GuyEntity.Played(w.act, w.age, w.walked, w.pace);
        FilmBodies.put(him, w.at, w.at);
        him.face(w.yaw);
        him.yRotO = him.yBodyRotO = him.yHeadRotO = w.yaw;
        him.setDeltaMovement(Vec3.ZERO);
    }

    // ------------------------------------------------------------------ the light

    /** When, in the first, the arm goes up by itself and the light is off through its fingers. */
    private static final int SLIPS = Comes.ENDS + GuyMotion.SEES_THEM + 34;

    /** The light of this mast as it is now, for its drawing; null with no film on. */
    public static KiteArt.@Nullable Kite shows(float partial) {
        float t = t(partial);
        if (told == null || site == null || t < 0 || !here()) return null;
        Where w = he(t);
        Vec3 foot = KiteGeometry.his(site), hand = foot.add(0, 6, 0), own = hand;
        if (w != null) {
            var bones = bones(w, t);
            hand = GuyRig.world(w.at, w.yaw, bones, GuyRig.Bone.HAND, 0, 0, 0);
            own = GuyRig.world(w.at, w.yaw, bones, GuyRig.Bone.HAND_L, 0, 0, 0);
        } else if (!goes()) hand = KiteGeometry.at(site, KiteGeometry.HIS[0], KiteGeometry.HIS[1] + 1, 7);
        var mast = Masts.foot(site);
        if (goes()) {
            double held = Goes.held(t);
            return new KiteArt.Kite(mast, 1, held * .8, held, .62 * held * held, hand, own, foot, 0, Goes.leans(t), held > .002 ? null : Vec3.atCenterOf(told.goes()));
        }
        double up = t < SLIPS ? 1 : k(t, SLIPS, SLIPS + 9);
        // (What was left of it goes up out of his hand, as fast as it went up the first time.)
        if (t >= Comes.ENDS) return new KiteArt.Kite(mast, t < SLIPS ? 0 : up, t < SLIPS ? 0 : 1 - up, 0, 0, hand, own, foot, Mth.clamp(1 - (t - PALM - 36) / 40, 0, 1), 0, null);
        return new KiteArt.Kite(mast, Comes.up(t), Comes.tug(t), t < HAND ? .35 * Math.min(1, Comes.tug(t) * 1.6) * k(t, Comes.SHAKES, HAND) : Comes.held(t), KiteArt.wound(t - Comes.WINDS, Comes.ENDS - 6 - Comes.WINDS), hand, own, foot, 0, 0, null);
    }
    /** Where his palm is, for what is left of it in there. */
    public static Vec3 palm(float partial) { return bone(t(partial), GuyRig.Bone.HAND, 0, 2, 9); }

    // ------------------------------------------------------------------ the lens

    private static Vec3 of(double x, double z, double up) { return KiteGeometry.at(site, x, z, up); }

    private static Vec3 @Nullable [] lens(float t) {
        if (told == null || site == null || where == null) return null;
        return goes() ? goes(t) : comes(t);
    }
    private static Vec3[] comes(float t) {
        Vec3 lamp = KiteGeometry.lamp(site), his = KiteGeometry.his(site);
        // Their faces, going up after it.
        if (t < LOOKING_UP) { float in = k(t, 0, LOOKING_UP); return new Vec3[] {of(11.4 - .7 * in, 5.4 - .2 * in, .75), of(7.2, 4, 1.75 + .25 * in)}; }
        // From between their heads, up the whole of the mast.
        if (t < HAND) { float in = k(t, LOOKING_UP, HAND); return new Vec3[] {of(4.6 + .5 * in, 2.2 + .2 * in, .9), lamp.add(0, 3 + 7 * in, 0)}; }
        // A hand, and how carefully it does it.
        if (t < Comes.WINDS) {
            Vec3 hand = bone(Comes.HAND + 14, GuyRig.Bone.HAND, 0, 0, 0);
            float in = k(t, HAND, Comes.WINDS);
            return new Vec3[] {hand.add(way(his, of(9, -1, 0)).scale(7.6 - 1.2 * in)).add(0, -3.4, 0), hand.add(0, .3, 0)};
        }
        // Past all of them, at who it is.
        if (t < LOOPS) { float in = k(t, Comes.WINDS, LOOPS); return new Vec3[] {of(1.7 + .6 * in, 2.6 + .1 * in, 1.7), his.add(0, 4.1 + .3 * in, .0)}; }
        // From down among what he has of it already.
        if (t < Comes.FROM) { float in = k(t, LOOPS, Comes.FROM); return new Vec3[] {his.add(way(his, of(12, 9, 0)).scale(3.9 - .3 * in)).add(0, .5, 0), bone(t, GuyRig.Bone.HEAD, 0, 4, 0).add(0, .4, 0)}; }
        // And from the other end of it.
        if (t < Comes.ENDS) {
            KiteArt.Kite light = shows(partial(t));
            Vec3 end = light == null ? lamp : light.end(), head = bone(t, GuyRig.Bone.HEAD, 0, 5, 0);
            Vec3 back = end.subtract(head).multiply(1, 0, 1), aside = way(his, KiteGeometry.foot(site));
            double high = end.y - head.y;
            // (She would be looking down at him: never nearer than somebody he could pick up.)
            Vec3 from = head.add(back.scale(.9)).add(aside.scale(1.5 + Math.min(3, high * .05))).add(0, Math.max(.75, high + 1.2), 0);
            return new Vec3[] {from, head};
        }
        // Nobody.
        if (t < THEM) {
            float in = k(t, PALM, PALM + 54), out = k(t, PALM + GuyMotion.LOOKS_UP - 4, THEM);
            Vec3 palm = bone(PALM + 40, GuyRig.Bone.HAND, 0, 2, 9), head = bone(PALM + 40, GuyRig.Bone.HEAD, 0, 4, 0), on = palm.lerp(head, .45 + .3 * out);
            return new Vec3[] {on.add(way(his, of(9.5, 6.5, 0)).scale(4.4 - .5 * in + .9 * out)).add(0, 1.35 - .5 * out, 0), on};
        }
        // From where they stand.
        float in = k(t, THEM, Comes.FALLS), arm = k(t, Comes.ENDS + GuyMotion.SEES_THEM + 30, Comes.ENDS + GuyMotion.SEES_IT);
        return new Vec3[] {of(9.5 + .4 * in, 4.4, 1.5), his.add(0, 3 + 1.7 * arm, 0)};
    }
    private static Vec3[] goes(float t) {
        Vec3 lamp = KiteGeometry.lamp(site), his = KiteGeometry.his(site), way = way(), side = new Vec3(-way.z, 0, way.x);
        // It goes.
        if (t < Goes.SKY) {
            Vec3 hand = bone(12, GuyRig.Bone.HAND, 0, 0, 0);
            float in = k(t, 0, Goes.SKY);
            return new Vec3[] {hand.add(way(his, of(8, 5.6, 0)).scale(5 + .8 * in)).add(0, -2.8, 0), hand.add(0, .4 + 2.6 * in, 0)};
        }
        // From over the mast: it stands up, and leans, and there are hills as far as it goes.
        if (t < Goes.FACE) { float in = k(t, Goes.SKY, Goes.FACE); return new Vec3[] {lamp.add(way.scale(-30 + 4 * in)).add(side.scale(9)).add(0, 15 + 5 * in, 0), lamp.add(way.scale(50 * in + 4)).add(0, 14 + 4 * in, 0)}; }
        // His face, while he finds it.
        if (t < Goes.WALKS) {
            float in = k(t, Goes.FACE, Goes.WALKS);
            Vec3 head = bone(Goes.FACE, GuyRig.Bone.HEAD, 0, 3, 0);
            return new Vec3[] {head.add(way.scale(4.3 - 1.3 * in)).add(side.scale(1.5 - .5 * in)).add(0, -.35 + .2 * in, 0), head.add(0, -.35 + .2 * in, 0)};
        }
        Where he = he(t);
        // He goes off under it.
        if (t < Goes.FAR) {
            float in = k(t, Goes.WALKS, Goes.FAR);
            if (behind == null) {
                Vec3 from = he(Goes.WALKS).at, to = he(Goes.WALKS + 90).at.add(0, 2.6, 0);
                behind = clear(to, from.add(way.scale(-8)).add(side.scale(2.6)).add(0, 2.2, 0), from.add(way.scale(-8)).add(side.scale(-2.6)).add(0, 2.2, 0), from.add(way.scale(-6)).add(side.scale(4)).add(0, 3, 0),
                        from.add(way.scale(-6)).add(side.scale(-4)).add(0, 3, 0), from.add(way.scale(-9)).add(0, 5, 0), from.add(way.scale(-9)).add(0, 8, 0));
            }
            return new Vec3[] {behind.add(way.scale(3.5 * in)).add(0, 1.2 * in, 0), he.at.add(way.scale(6)).add(0, 4.4 + 2.4 * in, 0)};
        }
        // All three of them, and where they come down.
        float in = k(t, Goes.FAR, Goes.END);
        Vec3 over = KiteGeometry.at(site, 10.5, 10.5, 0).add(way.scale(-6 + 12 * in));
        return new Vec3[] {over.add(side.scale(14)).add(0, 46 + 8 * in, 0), over.add(way.scale(100)).add(0, 48 + 4 * in, 0)};
    }
    private static Vec3 way(Vec3 from, Vec3 to) { return to.subtract(from).multiply(1, 0, 1).normalize(); }
    /** The part of a tick that makes {@link #t} be {@code t}: the light is asked for the same moment as the lens. */
    private static float partial(float t) { return t - t(0); }

    /** The first of {@code from} that sees {@code on}. */
    private static Vec3 clear(Vec3 on, Vec3... from) {
        for (Vec3 at : from) {
            Vec3 way = on.subtract(at).normalize(), side = way.cross(new Vec3(0, 1, 0)).normalize().scale(.7);
            boolean open = true;
            for (Vec3 off : new Vec3[] {Vec3.ZERO, side, side.scale(-1), new Vec3(0, .7, 0), new Vec3(0, -.7, 0)})
                open &= where.clip(new ClipContext(at.add(off.scale(.4)), on.add(off), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
            if (open) return at;
        }
        return from[from.length - 1];
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t >= 0 && site != null) event.setFOV(goes() ? t < Goes.SKY ? 48 : t < Goes.FACE ? 66 : t < Goes.WALKS ? 42 : t < Goes.FAR ? 58 : 50
                : t < LOOKING_UP ? 52 : t < HAND ? 68 : t < Comes.WINDS ? 44 : t < LOOPS ? 58 : t < Comes.FROM ? 74 : t < Comes.ENDS ? 62 : t < THEM ? 46 : 64);
    }

    // ------------------------------------------------------------------ what is heard

    private static void winding(int at) {
        if (at == 4) { MomentFilm.play(SoundEvents.BEACON_ACTIVATE, .9F, .8F); MomentFilm.play(SoundEvents.CONDUIT_ACTIVATE, .8F, .6F); }
        if (at > Comes.UP && at < Comes.HAND && at % 40 == 6) MomentFilm.play(SoundEvents.BEACON_AMBIENT, .5F, 1.3F);
        // Something is on the line.
        for (int i = 0; i < Comes.TUGS.length; i++) if (at == Comes.TUGS[i]) {
            MomentFilm.play(SoundEvents.NOTE_BLOCK_GUITAR.value(), .55F + .13F * i, .56F + .03F * i);
            MomentFilm.play(SoundEvents.LEASH_KNOT_PLACE, .3F + .1F * i, .6F);
        }
        if (at == HAND + 4) MomentFilm.play(SoundEvents.RAVAGER_AMBIENT, .25F, .55F);
        if (at == Comes.HAND + 10) { MomentFilm.play(SoundEvents.LEASH_KNOT_PLACE, .9F, .5F); MomentFilm.play(SoundEvents.CONDUIT_ACTIVATE, .4F, .6F); }
        // Hand over hand; and from the end of it, the air going by.
        if (at >= Comes.WINDS && at < Comes.ENDS && (at - Comes.WINDS) % GuyMotion.PULL == 3) {
            int pull = (at - Comes.WINDS) / GuyMotion.PULL;
            MomentFilm.play(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), .55F, .5F + .03F * pull);
            MomentFilm.play(SoundEvents.NOTE_BLOCK_GUITAR.value(), .3F, .6F + .05F * pull);
            if (at >= Comes.FROM - GuyMotion.PULL) MomentFilm.play(SoundEvents.PLAYER_ATTACK_SWEEP, .3F, .5F);
        }
        if (at == Comes.FROM) MomentFilm.play(SoundEvents.ELYTRA_FLYING, .22F, .7F);
        // It goes out.
        if (at == PALM + 40) MomentFilm.play(SoundEvents.AMETHYST_BLOCK_CHIME, .5F, .7F);
        if (at == PALM + 66) MomentFilm.play(SoundEvents.CONDUIT_DEACTIVATE, .35F, .6F);
        if (at == SLIPS) { MomentFilm.play(SoundEvents.CROSSBOW_SHOOT, .5F, .6F); MomentFilm.play(SoundEvents.RAVAGER_AMBIENT, .6F, .5F); }
        if (at == Comes.FALLS) { MomentFilm.play(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, .6F); MomentFilm.play(SoundEvents.GENERIC_EXPLODE.value(), .5F, .6F); }
    }
    private static void after(int at) {
        if (at == Goes.FREE) { MomentFilm.play(SoundEvents.CROSSBOW_SHOOT, .9F, .5F); MomentFilm.play(SoundEvents.CONDUIT_DEACTIVATE, .7F, 1.2F); MomentFilm.play(SoundEvents.NOTE_BLOCK_GUITAR.value(), .8F, .5F); }
        if (at == Goes.LEANS) MomentFilm.play(SoundEvents.BEACON_POWER_SELECT, .7F, .6F);
        if (at > Goes.SKY && at < Goes.WALKS && at % 44 == 10) MomentFilm.play(SoundEvents.BEACON_AMBIENT, at < Goes.FACE ? .6F : .25F, 1.2F);
        if (at == Goes.FACE + 50) MomentFilm.play(SoundEvents.WOOL_PLACE, .4F, .7F);
        if (at >= Goes.WALKS && at < Goes.BLACK && (at - Goes.WALKS) % 11 == 6) MomentFilm.play(SoundEvents.RAVAGER_STEP, at < Goes.FAR ? .8F - .55F * (at - Goes.WALKS) / (Goes.FAR - Goes.WALKS) : .07F, .6F);
        if (at == Goes.FAR + 4) MomentFilm.play(SoundEvents.BEACON_ACTIVATE, .5F, .5F);
    }
}
