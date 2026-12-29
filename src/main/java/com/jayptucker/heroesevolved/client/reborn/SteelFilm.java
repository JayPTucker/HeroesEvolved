package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.hole.WoundLayer;
import com.jayptucker.heroesevolved.client.reborn.Figure.Look;
import com.jayptucker.heroesevolved.client.reborn.Held.Flat;
import com.jayptucker.heroesevolved.client.reborn.Held.Pen;
import com.jayptucker.heroesevolved.client.reborn.MendProps.Lamp;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.reborn.SteelGeometry;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.reborn.SteelGeometry.*;

/**
 * Guynorman takes what he can of Hiro's sword out of whoever it broke in ({@code reborn/Splinter}), on the screens of everybody round his table.
 * <p>
 * It is about one piece of steel no longer than a thumbnail, and what is seen in it. He goes to the five of them one by one and four go in where he can't
 * follow. The last he gets hold of, and as it comes out of them everything in the room stops but its owner's eyes: the jam in the air, his nine clocks, him.
 * So they, and nobody else, look into it. The face in it is Sylar's; the piece turns by itself, and the face in it is whoever bends over them.
 * Time goes on, and nobody is told. And at the end, while they all look at who they came with, it is only the lens that sees him put the dish away.
 * <p>
 * Everybody in it is drawn by it ({@link Figure}): so a hand is on what it holds, and what stops stops for all of them.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SteelFilm {
    private static final ResourceLocation BARED = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "steel_film/bared");
    private static final Look GUYNORMAN = Look.of("guynorman", false), LILY = Look.of("lily", true);
    /** Where whoever it is stands while they are told to come to the table; and Lily, who clears it. */
    private static final Vec3 CAME = new Vec3(4.32, FLOOR, 25.02), CLEARS = new Vec3(6.7, FLOOR, 23.3);
    /** His candles: beyond their head. */
    private static final Vec3 CANDLE = new Vec3(5.5, TOP, 24.5);

    private static @Nullable GirdersPayload told;
    private static @Nullable PictureHouse.Spot lab;
    private static @Nullable ClientLevel where;
    /** Whoever it is in, with their shirt up, and the rest of them. */
    private static @Nullable Look bearer, dressed;
    private static final List<Look> FRIENDS = new ArrayList<>();
    private static int @Nullable [] sylar, his;
    /** What the film has put in the world, only on this screen and only for as long as it plays, and what was there. */
    private static final Map<BlockPos, BlockState> LENT = new HashMap<>();
    /** Which of that were candles, in the lab's drawing. */
    private static final Map<Vec3, BlockState> CANDLES = new HashMap<>();

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public @Nullable TempestCamera.Shot shot(float t) {
            if (lab == null) return null;
            if (t < LAID || t >= EYES) return MomentFilm.Reel.super.shot(t);
            // (Straight down, with their head to the left. No point to look at can say that.)
            Vec3[] from = lens(t);
            Vec3 north = lab.at(0, 0, 0).subtract(lab.at(0, 0, 1));
            return new TempestCamera.Shot(from[0], (float) (Mth.atan2(-north.x, north.z) * Mth.RAD_TO_DEG) + 5 - 5 * k(t, LAID, EYES), 89.9F);
        }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) { return Math.max(1 - Mth.clamp(t / 7, 0, 1), Mth.clamp((t - (END - 7)) / 6, 0, 1)); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) { heard(at); }
        @Override public boolean hides(Entity e, float t) { return lab != null && (e instanceof LivingEntity || e instanceof Display.ItemDisplay) && e.position().distanceToSqr(at(new Vec3(7, 2, 25))) < 14 * 14; }
        @Override public void stage(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
            if (lab == null || where == null || bearer == null) return;
            draw(cam, t, pose, buffers);
            buffers.endBatch();
        }
        @Override public Vec3 @Nullable [] light(float t) {
            if (lab == null) return null;
            Vec3 o = lab.at(0, 0, 0);
            return new Vec3[] {lab.at(-.5, .8, -.3).subtract(o).normalize(), lab.at(.45, .75, .5).subtract(o).normalize()};
        }
        @Override public void grade(GuiGraphics g, float t) {
            if (!stopped(t)) return;
            float in = Math.min(k(t, OUT, OUT + 6), 1 - k(t, RUNS - 2, RUNS));
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int) (0x2C * in) << 24 | 0x5A48C0);
        }
    };

    private SteelFilm() {}

    static void begin(GirdersPayload p, ClientLevel level) {
        stop();
        told = p;
        lab = p.spot();
        where = level;
        Minecraft mc = Minecraft.getInstance();
        FRIENDS.clear();
        for (int i = 0; i < p.people().size(); i++) {
            Look look = level.getEntity(p.people().get(i)) instanceof AbstractClientPlayer who ? Look.of(who) : null;
            if (i > 0) { if (look != null) FRIENDS.add(look); continue; }
            dressed = look == null && mc.player != null ? Look.of(mc.player) : look;
        }
        if (dressed == null) { told = null; return; }
        ResourceLocation up = SteelProps.bared(dressed.skin(), BARED);
        bearer = dressed.bare(up == null ? dressed.skin() : up);
        sylar = SteelProps.face("sylar");
        his = SteelProps.face("guynorman");
        // (Every candle in his kitchen is one that can stop, and the flowerpot on his table one that can be picked up.)
        for (int x = 1; x < 15; x++) for (int y = 1; y < 5; y++) for (int z = 20; z < 31; z++) {
            BlockPos cell = lab.cell(x, y, z);
            BlockState is = where.getBlockState(cell);
            if (!(is.getBlock() instanceof CandleBlock) && !(x == 6 && y == 2 && z == 25 && is.getBlock() instanceof FlowerPotBlock)) continue;
            if (is.getBlock() instanceof CandleBlock) CANDLES.put(new Vec3(x + .5, y, z + .5), is);
            LENT.put(cell, is);
            where.setBlock(cell, Blocks.AIR.defaultBlockState(), 18);
        }
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    static void stop() {
        if (told == null) return;
        MomentFilm.stop(REEL);
        back();
        SteelProps.forget(BARED);
        FRIENDS.clear();
        CANDLES.clear();
        told = null;
        lab = null;
        where = null;
        bearer = dressed = null;
    }

    private static void back() {
        for (BlockPos at : List.copyOf(LENT.keySet())) {
            BlockState was = LENT.remove(at);
            if (here() && where.getBlockState(at).isAir()) where.setBlock(at, was, 18);
        }
    }

    private static boolean here() { return where != null && Minecraft.getInstance().level == where; }
    /** Ticks into the film on this screen, or -1. */
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }

    /** What was lent goes back in the dark at the end of it, or as soon as it is skipped. */
    @SubscribeEvent public static void over(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        if (told == null || playing() || MomentFilm.waits(REEL)) { gone = 0; if (told != null && t(0) >= END - 1) back(); }
        else if (gone++ > 2) stop();
    }
    private static int gone;

    // ------------------------------------------------------------------ the lens

    private static Vec3 at(Vec3 in) { return lab.at(in.x, in.y, in.z); }
    private static double[] shot(double x, double y, double z, double tx, double ty, double tz, double fov) { return new double[] {x, y, z, tx, ty, tz, fov}; }
    private static double[] mix(double[] a, double[] b, double k) { double[] out = new double[7]; for (int i = 0; i < 7; i++) out[i] = Mth.lerp(k, a[i], b[i]); return out; }

    /** Where it is, what it looks at (in the lab's drawing), and how high the picture is in degrees. */
    static double[] sees(float t) {
        // Along his table, past the jam: she reaches for it, and behind it is whoever it is all for.
        if (t < LAID) return mix(shot(8.95, 2.5, 24.36, 6.2, 2.46, 24.66, 40), shot(8.5, 2.4, 24.34, 6.2, 2.46, 24.66, 40), k(t, 0, LAID));
        // From the ceiling.
        if (t < EYES) return shot(6.85, 4.86 - .28 * k(t, LAID, EYES), 24.86, 6.85, 2, 24.86, 70);
        // Out of their own eyes.
        if (t < CHEST) return mix(shot(6.24, 2.46, 25.02, 6.52, 2.8, 26.0, 62), shot(6.24, 2.46, 25.02, 6.66, 2.68, 26.0, 62), k(t, EYES + 40, CHEST));
        // What is in them: from beside it, and then low, along them to their face.
        if (t < touched(1) - 4) return mix(shot(7.24, 2.9, 24.12, 6.76, 2.52, 25.05, 42), shot(7.18, 2.84, 24.18, 6.76, 2.5, 25.05, 40), k(t, CHEST, touched(1)));
        if (t < LAST) return mix(shot(7.2, 2.6, 24.32, 6.62, 2.42, 25.06, 46), shot(7.1, 2.56, 24.34, 6.56, 2.42, 25.06, 44), k(t, touched(1), LAST));
        // The last of them.
        if (t < GRABS) return mix(shot(6.98, 2.6, 24.44, 6.63, 2.44, 24.86, 34), shot(6.92, 2.56, 24.5, 6.63, 2.45, 24.86, 30), k(t, LAST, GRABS));
        if (t < OVER) return shot(7.95, 2.2, 23.72, 6.95, 2.06, 24.2, 44);
        if (t < ROOM) return shot(7.25, 2.72, 24.3, 6.68, 2.62, 25.0, 46);
        // All of it, stopped. It is only the lens that goes on, and their eyes.
        if (t < MACRO) return mix(shot(6.98, 2.06, 22.02, 7.12, 2.24, 24.6, 54), shot(6.72, 2.44, 23.62, 6.46, 2.5, 25.0, 44), k(t, ROOM + 14, MACRO));
        Flat steel = steel(t);
        // In it: it is before his face, and the size of it from here, like a mask. And back, and to one side; and there he is behind it.
        double k = k(t, BACK, THERE), near = Mth.lerp(k(t, MACRO, BACK), .44, .3);
        Vec3 eye = steel.at().subtract(HIS_FACE).normalize().scale(near).add(steel.at()), look = steel.at();
        if (t < JAR) return mix(shot(eye.x, eye.y, eye.z, look.x, look.y, look.z, 22), shot(6.46, 3.0, 24.3, 6.66, 2.76, 25.3, 42), k);
        // She has it.
        if (t < DISH) return mix(shot(6.5, 1.5, 23.72, 7.6, 1.9, 23.42, 58), shot(6.6, 2.16, 23.82, 7.68, 2.18, 23.42, 48), k(t, CATCHES + 4, DISH));
        if (t < ONLY.at() - 6) return shot(7.86, 2.44, 26.3, 7.24, 2.06, 25.76, 38);
        if (t < PALM - 4) return mix(shot(7.35, 2.7, 24.35, 6.58, 2.82, 25.6, 44), shot(7.3, 2.7, 24.4, 6.58, 2.8, 25.6, 42), k(t, ONLY.at(), PALM));
        // His hand, on what he can't find the end of.
        if (t < WHERE.at() - 6) return mix(shot(7.3, 2.9, 24.2, 6.8, 2.5, 25.08, 40), shot(7.2, 2.8, 24.3, 6.8, 2.46, 25.08, 36), k(t, PALM, WHERE.at()));
        if (t < THEM) return mix(shot(7.02, 3.06, 24.3, 6.52, 2.74, 25.55, 38), shot(6.98, 3.04, 24.38, 6.52, 2.74, 25.55, 35), k(t, WHERE.at(), THEM));
        // Along all of them.
        if (t < UP) return mix(shot(6.75, 2.95, 25.4, 7.9, 2.5, 23.3, 50), shot(6.45, 2.95, 25.4, 4.7, 2.52, 24.3, 50), k(t, THEM, UP));
        // From behind his elbow.
        return mix(shot(9.05, 2.58, 27.12, 7.1, 2.56, 24.9, 55), shot(8.85, 2.52, 27.0, 7.1, 2.54, 24.95, 53), k(t, UP, GONE));
    }
    private static @Nullable Vec3[] lens(float t) {
        if (told == null || lab == null || where == null) return null;
        double[] s = sees(t);
        return new Vec3[] {lab.at(s[0], s[1], s[2]), lab.at(s[3], s[4], s[5])};
    }
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t >= 0 && lab != null) event.setFOV((float) sees(t)[6]);
    }

    // ------------------------------------------------------------------ who is where, and what they do. (All of it goes by the room's clock but their own eyes.)

    private static final Figure WHO = new Figure();

    private static float pulse(float m, float from, float up, float down) { return k(m, from, from + up) * (1 - k(m, from + up, from + up + down)); }

    /** Whoever it is in, worked out and not drawn yet. */
    static Figure them(float t) {
        float m = moves(t);
        if (t < LAID) {
            float in = k(m, 0, 20);
            return WHO.stand(bearer.bare(dressed.skin()), CAME, CAME.add(1, 0, 0)).bent(BodyPose.torso(14 + 3 * in, 6, -4)).looks(new Vec3(6.5, 2.7, 26.2)).head(6, 0)
                    .left(CAME.add(.3, 1.05, .02)).hang(4, 6, 0, 0).noJacket();
        }
        float sits = k(t, UP, UP + 26), jerk = pulse(m, GRIPS + 8, 7, 14) * .55F + pulse(m, OVER - 3, 5, 30), breath = Mth.sin(m * .16F);
        WHO.lie(bearer, NECK, new Vec3(-1, 0, 0), new Vec3(0, 1, 0)).noJacket();
        WHO.bent(BodyPose.torso(1 + .8 * breath + 11 * jerk + 66 * sits, 0, 0)).legs(2 + 9 * jerk, 3, 4 + 16 * jerk, 1, 3, 3 + 8 * jerk);
        // Up at the ceiling, at him, at what he does; and when nothing else moves, over to what hangs in the air, and then into the steel.
        WHO.looks(new Vec3(6.6, 5, 24.9)).turns(new Vec3(6.9, 3.4, 25.7), k(t, CHEST, CHEST + 20));
        // (Not in the moment itself: the first anybody sees of it is from across the room.)
        if (t >= ROOM) WHO.looks(new Vec3(6.6, 6, 24.7)).turns(jar(OUT).add(0, .12, 0), k(t, ROOM + 16, ROOM + 34)).turns(new Vec3(6.7, 2.8, 24.86), k(t, LOOKS, LOOKS + 14))
                .turns(new Vec3(6.55, 3.0, 26.0), k(t, RUNS, RUNS + 14));
        // Up, chin first, to see what he has left in them; and then to Lily, which is what he waits for.
        if (t >= UP) WHO.ahead().turns(new Vec3(8.0, 2.55, 25.0), k(t, UP - 4, UP + 22)).turns(new Vec3(7.95, 2.7, 23.26), k(t, SLIDES - 12, SLIDES + 16));
        WHO.head(-14 * jerk, 0);
        // Their left hand is on the edge of the table from the moment it hurts, and the jar was beside it.
        float grabs = snap(m, GRABS - 5, GRABS);
        Vec3 lies = lying(6.6, 10.5, -.2), holds = new Vec3(6.86, TOP + .07, 24.18);
        Vec3 left = lies.lerp(holds, grabs * (1 - k(t, CATCHES + 14, CATCHES + 34))).add(0, .16 * grabs * (1 - grabs) * 4, 0);
        Vec3 right = lying(-6.6, 10.5, -.2);
        
        // (The lens is where their head is.)
        if (t >= EYES && t < CHEST || t >= MACRO && t < JAR) WHO.headless();
        // Sitting: a hand on where it was, and one behind them.
        WHO.left(left.lerp(new Vec3(6.98, 2.62, 24.86), sits)).right(right.lerp(new Vec3(6.6, 2.14, 25.42), sits));
        return WHO;
    }
    private static Vec3 chest(float t, double left, double down, double ahead) { return them(t).pose().chest(left, down, ahead); }

    /** Where the points of his tweezers are. */
    private static Vec3 tip(float t) {
        float m = moves(t);
        Vec3 off = new Vec3(7.05, 2.72, 25.22);
        if (t < CHEST) return off;
        them(t).pose();
        Vec3 now = off;
        for (int i = 0; i < PIECES.size() - 1; i++) {
            Piece p = PIECES.get(i);
            float to = touched(i), away = i + 1 < touches() ? touched(i + 1) : LAST;
            // On to it, a little after it as it goes in, and up off them.
            Vec3 on = WHO.chest(p.left(), p.down(), 2.35 + p.out()), after = WHO.chest(p.left(), p.down(), 3.1), up = WHO.chest(p.left() - .5, p.down(), 6.4);
            now = now.lerp(on, k(m, to - 13, to)).lerp(after, .8 * k(m, to, to + 7)).lerp(up, k(m, to + 9, Math.max(to + 17, Math.min(to + 20, away - 8))));
        }
        Piece last = PIECES.getLast();
        Vec3 on = WHO.chest(last.left(), last.down(), 2.3 + last.out() * .8);
        now = now.lerp(on, k(m, LAST, GRIPS));
        if (m > GRIPS) {
            // It won't, and it won't; and it does.
            double comes = .012 * k(m, GRIPS + 6, OVER - 2) + .03 * snap(m, OVER - 3, OVER + 2) + .19 * snap(m, OVER + 1, OUT + 3);
            now = now.add(.12 * comes, comes, .1 * comes);
        }
        if (t > RUNS) {
            Vec3 high = now.add(.12, .1, .14), over = DISHES.add(-.01, .19, -.02);
            now = now.lerp(high, k(t, RUNS, RUNS + 14)).lerp(over, k(t, CATCHES + 8, DISH));
            now = now.lerp(DISHES.add(.1, .42, -.1), k(t, RINGS + 4, RINGS + 18));
        }
        return now;
    }
    /** Between his eyes, while he bends over it. */
    private static final Vec3 HIS_FACE = new Vec3(6.567, 2.65, 25.5);
    /** The last piece, once it is out of them. */
    private static Flat steel(float t) {
        // (Held up between them and him: whoever looks into it has his face behind it. In the stopped second it goes round by itself, the least bit.)
        Vec3 at = tip(t), out = at.subtract(HIS_FACE).normalize();
        Flat flat = Flat.of(at, new Vec3(0, 1, 0), out).moved(.036, -.012, 0);
        float goes = .3F * k(t, TURNS, TURNS + 6) * (1 - k(t, HIS - 6, HIS + 2)), after = k(t, RUNS, DISH);
        return flat.turned(.12F - .5F * after, goes + 1.1F * after, 0);
    }

    /** Guynorman. */
    static Figure guy(float t) {
        float m = moves(t);
        if (t < LAID) {
            // His own tablecloth, folded, down the table; and "no", without looking up.
            float throwsIt = k(m, 6, 26), no = k(m, NO - 9, NO + 1) * (1 - k(m, LEAVES + 6, LAID));
            WHO.stand(GUYNORMAN, GUYS, GUYS.add(.25, 0, -1)).bent(BodyPose.torso(24 + 12 * throwsIt, 12 - 20 * throwsIt, 0).stand(1, 0, 1, 2)).looks(new Vec3(4.5, 2.5, 25)).turns(new Vec3(7.0, 2.2, 24.1), no);
            Vec3 hand = new Vec3(6.35, 2.32, 25.6).lerp(new Vec3(7.12, 2.2, 25.45), throwsIt);
            return WHO.right(hand.lerp(new Vec3(7.2, 2.24, 25.05), no)).left(new Vec3(6.12, 2.16, 25.55));
        }
        if (t < EYES) {
            float over = k(m, LAID, LAID + 20), oh = k(m, OH.at() - 4, OH.at() + 6);
            return WHO.stand(GUYNORMAN, GUYS, GUYS.add(0, 0, -1)).bent(BodyPose.torso(20 + 16 * over - 8 * oh, -4, 0).stand(1, 0, 1, 2)).looks(lying(0, 5, 2)).head(0, 5 * oh)
                    .right(new Vec3(7.0, 2.5, 25.5).lerp(new Vec3(6.98, 2.75, 25.6), oh)).left(new Vec3(6.3, 2.13, 25.5));
        }
        if (t < CHEST) {
            // Over them. He wipes the points of it on his shirt, holds it to the light, and tries it twice.
            float wipes = 1 - k(m, EYES + 26, EYES + 36), rub = Mth.sin(m * .8F) * wipes, down = k(m, CHEST - 18, CHEST - 2);
            Vec3 tool = new Vec3(6.6 + .02 * rub, 2.4 + .04 * rub, 25.44).lerp(new Vec3(6.76, 2.72, 25.42), 1 - wipes).lerp(new Vec3(6.92, 2.62, 25.36), down);
            return WHO.stand(GUYNORMAN, GUYS, GUYS.add(0, 0, -1)).bent(BodyPose.torso(26 + 8 * down, 0, 0).stand(1, 0, 1, 2)).looks(new Vec3(6.62, 2.72, 25.3).lerp(new Vec3(6.35, 2.4, 25.0), k(m, EYES + 40, EYES + 48) * (1 - down)))
                    .right(tool).left(new Vec3(6.42, 2.42, 25.42).lerp(new Vec3(6.2, 2.2, 25.52), k(m, EYES + 30, EYES + 42)));
        }
        if (t < PALM - 4) {
            Vec3 tip = tip(t), rest = NECK.add(-.2, .35, -.2);
            float back = k(t, RUNS, RUNS + 16), jumps = 0;
            for (int i = 0; i < touches(); i++) jumps += pulse(m, touched(i) + 2, 4, 12) * (i == 0 ? 1 : .5F);
            // (And from there down to them again, with nothing in his hand.)
            float down = k(t, PALM - 16, PALM - 4);
            WHO.stand(GUYNORMAN, GUYS, GUYS.add(0, 0, -1)).bent(BodyPose.torso(46 - 9 * jumps - 14 * back + 8 * down, 16 - 6 * back + 4 * down, 4 - 2 * down).stand(1, 0, 2, 3));
            return WHO.looks(tip).turns(rest, k(t, RINGS + 8, RINGS + 26)).head(0, 4 - 4 * down).right(hand(tip, t).lerp(new Vec3(7.05, 2.75, 25.5), down)).left(new Vec3(6.28, 2.13, 25.52));
        }
        if (t < UP) {
            // Flat on where the rest of it is.
            float on = k(t, PALM - 6, PALM + 4), presses = .008F * Mth.sin(t * .12F);
            Vec3 flat = chest(t, -.6, 6.2, 3.1).add(0, presses, .02);
            return WHO.stand(GUYNORMAN, GUYS, GUYS.add(0, 0, -1)).bent(BodyPose.torso(40, 14, 2).stand(1, 0, 2, 3)).looks(flat).turns(NECK.add(-.25, .35, 0), k(t, WHERE.at() - 6, WHERE.at() + 12)).head(0, 5 * k(t, REST.at(), REST.at() + 20))
                    .right(new Vec3(7.05, 2.75, 25.5).lerp(flat, on)).left(new Vec3(6.28, 2.13, 25.52));
        }
        // He helps them up like anybody would; and he hasn't looked at the dish.
        float up = k(t, UP, UP + 26), hand = k(t, SLIDES - 12, SLIDES);
        Vec3 behind = new Vec3(6.62, 2.72, 25.38), dish = dish(t).add(-.14, .09, .0);
        return WHO.stand(GUYNORMAN, GUYS, GUYS.add(.15, 0, -1)).bent(BodyPose.torso(36 - 22 * up, 6 - 14 * hand, 0).stand(1, 0, 1, 2)).looks(NECK.add(-.25, .35, 0)).turns(new Vec3(6.9, 3.2, 24.95), up)
                .left(new Vec3(6.28, 2.13, 25.52).lerp(behind, up)).right(new Vec3(7.02, 2.5, 25.4).lerp(dish, hand));
    }
    /** Where the end of his hand is for the points of the tweezers to be at {@code tip}. */
    private static final double LONG = .29;
    private static Vec3 hand(Vec3 tip, float t) {
        // (Down on to them; and from one side, once he holds it up before his eyes.)
        float up = k(moves(t), GRIPS, OUT) * (1 - k(t, RUNS + 6, DISH));
        return tip.add(new Vec3(.34, .72, .52).lerp(new Vec3(.78, .1, .62), up).normalize().scale(LONG));
    }

    /** The dish: where it stands, and where it goes. */
    private static Vec3 dish(float t) {
        // (In to the edge of the table, and down beside him.)
        Vec3 edge = new Vec3(7.24, TOP, 26.0);
        return DISHES.lerp(edge, k(t, SLIDES, SLIDES + 20)).lerp(DISH_GOES, k(t, SLIDES + 18, GONE));
    }

    /** Lily. */
    static Figure lily(float t) {
        float m = moves(t);
        if (t < LAID) {
            float takes = k(m, POT - 8, POT_UP), wants = k(m, JAM - 8, NO + 1) * (1 - k(m, NO + 3, LEAVES)), told = k(m, NO, NO + 9);
            Vec3 pot = pot(m);
            return WHO.stand(LILY, CLEARS, CLEARS.add(-.12, 0, 1)).bent(BodyPose.torso(24 - 12 * takes + 12 * wants, 8 * wants, 0)).looks(pot).turns(JAR_STOOD.add(0, .15, 0), k(m, POT_UP - 6, JAM + 3)).turns(new Vec3(6.5, 2.7, 26.1), told)
                    .left(pot.add(0, .06, -.1)).right(new Vec3(7.0, 2.1, 23.7).lerp(JAR_STOOD.add(.02, .24, -.1), wants));
        }
        // By the end of the table; and then nowhere near far enough.
        float sees = k(m, KNOCKS, KNOCKS + 4), ran = Mth.clamp((m - KNOCKS - 3) / (moves(CATCHES) - KNOCKS - 3), 0, 1), goes = ran * ran * ran * ran, has = k(t, CATCHES + 6, CATCHES + 24);
        Vec3 feet = LILYS.lerp(new Vec3(7.95, FLOOR, 23.26), goes);
        // (In the stopped second there is a hand's breadth between them.)
        Vec3 jam = jam(t).add(feet.subtract(jar(OUT)).multiply(1, 0, 1).normalize().scale(.26 * (1 - k(m, OUT, moves(CATCHES)))));
        float bends = goes * (1 - has);
        WHO.stand(LILY, feet, feet.add(-.75, 0, .7)).bent(BodyPose.torso(8 + 34 * bends, 0, 0).stand(1 + 3 * bends, 3 * bends, 1 + 3 * bends, 4 * bends));
        WHO.looks(NECK.add(.3, 0, 0)).turns(t < RUNS ? jam : jam.lerp(jam(CATCHES + 6), k(t, RUNS, CATCHES)), k(m, KNOCKS, KNOCKS + 7)).turns(new Vec3(6.6, 2.7, 25.4), k(t, DISH, DISH + 14)).turns(new Vec3(6.95, 3.1, 25.05), k(t, UP, UP + 26));
        if (sees <= 0) return WHO.hang(18, 4, 18, 4).right(feet.add(-.3, 1.0, .2)).left(feet.add(-.2, 1.02, .3));
        return WHO.right(feet.add(-.3, 1.0, .2).lerp(jam.add(-.02, .1, -.1), sees)).left(feet.add(-.2, 1.02, .3).lerp(jam.add(.1, .06, .0), sees));
    }
    /** The flowerpot: off the table, and in the crook of her arm. */
    private static Vec3 pot(float m) { return new Vec3(7.36, TOP, 24.14).lerp(new Vec3(7.5, 2.1, 23.7), k(m, POT - 2, POT_UP)).add(0, .12 * pulse(m, POT - 2, 6, 6), 0); }
    /** The jar: on the table, in the air, and in her hands. */
    private static Vec3 jam(float t) {
        float m = moves(t);
        if (t < CATCHES) return jar(m);
        return jar(moves(CATCHES)).lerp(new Vec3(7.66, 1.76, 23.6), k(t, CATCHES + 5, CATCHES + 24)).lerp(new Vec3(7.72, TOP, 24.2), k(t, THEM - 30, THEM - 10));
    }

    /** One of the others. */
    static Figure friend(int i, float t) {
        float m = moves(t), sway = Mth.sin(m * .07F + i * 2);
        Vec3 feet = stands(i + 1), table = NECK.add(.2, .1, 0);
        if (t < LAID) {
            // They have brought them this far.
            double[][] at = {{4.1, 24.2}, {4.05, 25.85}, {3.35, 24.6}, {3.4, 25.5}, {3.3, 23.8}, {2.7, 25.1}};
            double[] a = at[i % at.length];
            feet = new Vec3(a[0] - .5 * (i / at.length), FLOOR, a[1]);
            WHO.stand(FRIENDS.get(i), feet, new Vec3(6, 0, 25)).bent(BodyPose.torso(4 + sway, 0, 0)).looks(i == 0 ? CAME.add(0, 1.6, 0) : new Vec3(6.5, 2.7, 26.2)).hang(3, 4, 3, 4);
            return i > 1 ? WHO : i == 0 ? WHO.left(CAME.add(-.1, 1.25, -.2)) : WHO.right(CAME.add(-.1, 1.25, .2));
        }
        float start = pulse(m, touched(0) + 2 + i, 4, 26), hurts = pulse(m, GRIPS + 9 + i, 6, 60), leans = k(m, CHEST + 10 + 6 * i, CHEST + 34 + 6 * i);
        WHO.stand(FRIENDS.get(i), feet, table).bent(BodyPose.torso(8 + 10 * leans - 12 * start - 9 * hurts + sway, 0, 0)).hang(3 + 5 * leans, 4, 3 + 5 * leans, 5).head(0, (i % 2 == 0 ? 6 : -6) * leans);
        WHO.looks(table);
        if (i % 2 == 0) WHO.turns(stands(i + 2 <= FRIENDS.size() ? i + 2 : i).add(0, 1.6, 0), pulse(m, touched(1) + 16, 11, 11));
        if (t >= THEM) WHO.looks(NECK.add(-.2, .1, 0)).turns(NECK.add(.4, .75, 0), k(t, UP, UP + 26));
        // One of them has a hand to their mouth, and one has hold of the table.
        if (i % 4 == 1 && t < UP) WHO.right(feet.add(table.subtract(feet).multiply(1, 0, 1).normalize().scale(.3)).add(0, 1.3, 0), k(m, touched(0) + 1, touched(0) + 8));
        if (i % 4 == 0 && t >= CHEST) WHO.left(feet.add(.1, .98, .55)).right(feet.add(-.12, .98, .55));
        return WHO;
    }

    // ------------------------------------------------------------------ all of it, drawn

    private static int light(Vec3 in) { return LevelRenderer.getLightColor(where, BlockPos.containing(at(in))); }

    private static void draw(Vec3 cam, float t, PoseStack stack, MultiBufferSource.BufferSource buffers) {
        // (Everybody in it is worked out in the lab's own drawing, and drawn there: so is the lens.)
        Vec3 o = lab.at(0, 0, 0), x = lab.at(1, 0, 0).subtract(o);
        stack.pushPose();
        stack.translate(o.x - cam.x, o.y - cam.y, o.z - cam.z);
        stack.mulPose(com.mojang.math.Axis.YP.rotation((float) Math.atan2(-x.z, x.x)));
        try { inside(t, stack, buffers); } finally { stack.popPose(); }
    }
    private static void inside(float t, PoseStack stack, MultiBufferSource.BufferSource buffers) {
        Vec3 o = Vec3.ZERO;
        float m = moves(t);
        Vec3 flame = SteelProps.flame(CANDLE);
        float flicker = 1 + .04F * Mth.sin(m * .9F) + .03F * Mth.sin(m * 2.3F);
        Pen pen = new Pen(o, stack.last(), buffers, 0xF000F0, MendProps.by(.72F, MendProps.oil(flame, .42F * flicker), new Lamp(new Vec3(4.5, 4.4, 22.5), .5F, 1.15F, 1, .8F), new Lamp(new Vec3(11, 4.4, 27), .4F, 1.15F, 1, .8F)));
        SteelProps.cloth(pen, Vec3::new, t < LAID ? k(m, 8, 30) : 1, t < CHEST ? 0 : .3F + .7F * k(m, CHEST, moves(DISH)));
        CANDLES.forEach((at, is) -> SteelProps.candle(pen, at, is.getValue(CandleBlock.CANDLES), is.getValue(CandleBlock.LIT), m + (float) at.x * 7));
        if (t < LAID) {
            Vec3 pot = pot(m);
            pen.box(pot, pot.add(0, .2, 0), new Vec3(1, 0, 0), .2F, .2F, 0xFF9C5038);
            pen.box(pot.add(0, .17, 0), pot.add(0, .22, 0), new Vec3(1, 0, 0), .24F, .24F, 0xFFAE5E42);
        }
        Vec3 jam = jam(t), up = leans(tips(Math.min(m, moves(CATCHES))) * (1 - k(t, CATCHES + 3, CATCHES + 21)));
        jam(pen, jam, up, t);
        // The people.
        them(t).draw(o, light(t < LAID ? CAME.add(0, 1.4, 0) : NECK.add(0, .4, 0)), stack, buffers);
        steel(pen, t, stack, buffers);
        guy(t).draw(o, light(GUYS.add(0, 1.5, 0)), stack, buffers);
        Vec3 palm = WHO.palm(true);
        if (t >= EYES && t < PALM - 14) {
            Vec3 tip = t < CHEST ? palm.add(new Vec3(-.1, t < EYES + 30 ? .16 : .2, -.12).normalize().scale(LONG)) : tip(t);
            float open = t < CHEST ? .012F + .014F * (pulse(m, EYES + 44, 3, 4) + pulse(m, EYES + 53, 3, 4)) : m < GRIPS ? .02F : t < LETS_GO ? .003F : .02F;
            SteelProps.tweezers(pen, palm, tip, new Vec3(1, 0, 0), open);
        }
        lily(t).draw(o, light(LILYS.add(0, 1.4, 0)), stack, buffers);
        for (int i = 0; i < FRIENDS.size(); i++) friend(i, t).draw(o, light(stands(i + 1).add(0, 1.4, 0)), stack, buffers);
        if (t >= LAID) SteelProps.dish(pen, dish(t), t < RINGS ? 0 : 1, t < RINGS ? 0 : Math.max(0, 1 - (t - RINGS) / 14) * Mth.sin((t - RINGS) * 3));
        if (t > SLIDES) SteelProps.ring(pen, DISHES, k(t, SLIDES, SLIDES + 8));
        dust(pen, t, m);
        buffers.endBatch();
    }
    private static Vec3 leans(float over) { double a = Math.toRadians(over); return new Vec3(.45 * Math.sin(a), Math.cos(a), -.89 * Math.sin(a)); }
    private static void jam(Pen pen, Vec3 foot, Vec3 up, float t) {
        Vec3 a = up.cross(new Vec3(-.94, 0, .34)).normalize();
        pen.box(foot.add(up.scale(.014)), foot.add(up.scale(.19)), a, .155F, .155F, SteelProps.JAM);
        pen.box(foot.add(up.scale(.188)), foot.add(up.scale(.196)), a, .15F, .15F, 0xFFF0A04A);
        MendProps.jar(pen, foot, a, up, 1);
    }

    /** What is in them, what it leaves, and what comes. */
    private static void steel(Pen pen, float t, PoseStack stack, MultiBufferSource buffers) {
        WHO.over(Vec3.ZERO, stack, (on, model) -> WoundLayer.blood(on, buffers, light(NECK.add(0, .4, 0)), model.body, t < UP ? .85F : .85F - .7F * k(t, UP, UP + 20)));
        for (int i = 0; i < PIECES.size(); i++) {
            Piece p = PIECES.get(i);
            float out = stands(i, t), rings = i < touches() ? pulse(moves(t), touched(i), 3, SINKS) : .8F * pulse(moves(t), GRIPS + 4, 6, 20);
            Vec3 base = WHO.chest(p.left(), p.down(), 2.02), lean = WHO.chest(p.left() + Math.tan(Math.toRadians(p.leanX())), p.down() + Math.tan(Math.toRadians(p.leanY())), 3.02).subtract(base).normalize();
            Vec3 down = WHO.chest(p.left(), p.down() + 1, 2.02).subtract(base).normalize();
            if (out > .01F && !(i == PIECES.size() - 1 && moves(t) > OVER - 3)) SteelProps.stuck(pen, base, base.add(lean.scale(p.out() * PX * out)), down, (float) (p.thick() * 1.5 * PX), (float) (p.thick() * .55 * PX), rings, i);
            float glows = seam(i, t);
            if (i < touches()) SteelProps.seam(pen, base, down.add(WHO.chest(p.left() + 1, p.down(), 2.02).subtract(base).normalize().scale(.4 * (i - 1.5))).normalize(), WHO.chest(p.left(), p.down(), 3.02).subtract(base).normalize(), (float) (p.thick() * 2 * PX), glows, k(moves(t), touched(i) + 5, touched(i) + SINKS), i);
        }
        if (moves(t) > OVER - 3 && t < GONE + 10) {
            float seen = t < MACRO ? 0 : k(t, HIM - 12, HIM + 4) * (1 - k(t, RUNS - 4, RUNS)), glare = t < TURNS ? -2 + .7F * k(t, MACRO, HIM) : Mth.lerp(k(t, TURNS, HIS), -1.3F, 1.4F);
            // (The light goes over it, and it isn't him.)
            Flat on = t < LETS_GO ? steel(t) : falls(t);
            SteelProps.piece(pen, on, t < TURNS + 5 ? sylar : his, seen, .02F * Mth.sin(t * .05F), glare, 1, t >= MACRO - 1 && t < THERE ? 48 : 20);
            if (t < MACRO || t >= JAR && t < LETS_GO) drops(pen, on, moves(t));
        }
    }
    /** Out of the tweezers and into the dish, once round. */
    private static Flat falls(float t) {
        Flat held = steel(LETS_GO);
        float in = Mth.clamp((t - LETS_GO) / (RINGS - LETS_GO), 0, 1);
        Vec3 lies = dish(t).add(.012, .018, -.01);
        Flat flat = Flat.of(lies, new Vec3(.8, 0, -.6), new Vec3(0, 1, 0));
        float rocks = t < RINGS ? 0 : .22F * Mth.sin((t - RINGS) * 1.4F) * Math.max(0, 1 - (t - RINGS) / 16);
        Flat now = held.to(flat, in);
        return new Flat(held.at().lerp(lies, in * in), now.right(), now.up(), now.out()).turned(0, rocks, 0);
    }
    /** What came with it: a string of drops between it and them, which has no reason to fall. */
    private static void drops(Pen pen, Flat on, float m) {
        Vec3 from = WHO.chest(PIECES.getLast().left(), PIECES.getLast().down(), 2.3), to = on.on(-.04, -.03, 0);
        float since = m - OVER;
        for (int i = 0; i < 6; i++) {
            double k = (i + .3 + .8 * MendProps.hash(i, 5)) / 6.5, s = .0025 + .0045 * MendProps.hash(i, 9) * MendProps.hash(i, 10);
            Vec3 p = from.lerp(to, k).add(.02 * (MendProps.hash(i, 3) - .5), 0, .02 * (MendProps.hash(i, 4) - .5));
            if (since > OUT - OVER) { double f = since - (OUT - OVER); p = p.add(0, -.012 * f * f, 0); if (p.y < from.y) continue; }
            pen.box(p.add(0, -s, 0), p.add(0, s, 0), new Vec3(1, 0, 0), (float) (2 * s), (float) (2 * s), i % 2 == 0 ? SteelProps.WET : SteelProps.BLOOD);
        }
    }
    /** What hangs in the light over a table, and drifts, until it doesn't. */
    private static void dust(Pen pen, float t, float m) {
        Pen bright = pen.with(Held.BRIGHT);
        double[] s0 = sees(t);
        Vec3 lens = new Vec3(s0[0], s0[1], s0[2]);
        for (int i = 0; i < 46; i++) {
            double x = 5.4 + 3.4 * MendProps.hash(i, 51), y = 2.35 + 1.5 * MendProps.hash(i, 52) + .05 * Math.sin(m * .03 + i), z = 23.9 + 2.3 * MendProps.hash(i, 53) + .06 * Math.sin(m * .021 + 2 * i);
            double s = .0035 + .003 * MendProps.hash(i, 54);
            Vec3 at = new Vec3(x + .04 * Math.cos(m * .025 + i), y, z);
            if (at.distanceToSqr(lens) < 1.2) continue;
            bright.box(at.add(0, -s, 0), at.add(0, s, 0), new Vec3(1, 0, 0), (float) (2 * s), (float) (2 * s), 0x90FFE9C0);
        }
    }

    // ------------------------------------------------------------------ what is heard

    private static void tick(boolean tock, float volume, float pitch) { MomentFilm.play(SoundEvents.WOODEN_BUTTON_CLICK_ON, volume, pitch * (tock ? .84F : 1)); }
    /** His nine clocks, through a door, each at its own pace; {@code late}: how far apart they begin again. */
    private static void clocks(int at, float volume) {
        for (int i = 0; i < 9; i++) { int every = 9 + i % 4, in = at + i * 7; if (in % every == 0) tick(in / every % 2 == 1, volume * (i == 0 ? 1.4F : .7F), 1.25F + .09F * i); }
    }
    private static void heard(int at) {
        // What there is to hear in his house is his clocks. They all stop at once, and begin again when they like.
        if (at < OUT) clocks(at, .13F);
        else if (at >= RUNS + 6) clocks(at, .13F * Math.min(1, (at - RUNS) / 40F));
        if (at == 10) MomentFilm.play(SoundEvents.WOOL_PLACE, .8F, .8F);
        if (at == 24) MomentFilm.play(SoundEvents.WOOL_STEP, .8F, .7F);
        if (at == POT) MomentFilm.play(SoundEvents.DECORATED_POT_HIT, .6F, 1.2F);
        if (at == LAID) MomentFilm.play(SoundEvents.WOOD_FALL, .7F, .7F);
        // Their heart: from when it is their eyes we have; it stops for nothing.
        if (at >= EYES && at < LAST || at >= LAST && at < RUNS || at >= PALM && at < THEM) {
            int in = Math.floorMod(at, BEATS);
            float loud = at < CHEST ? .35F : at < LAST ? .3F : at < OUT ? .7F : at < MACRO ? .8F : at < RUNS ? .45F : .5F;
            if (in == 0) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, loud, .8F);
        }
        if (at == EYES + 45 || at == EYES + 54) MomentFilm.play(SoundEvents.CHAIN_HIT, .35F, 1.9F);
        for (int i = 0; i < touches(); i++) {
            if (at == touched(i)) { MomentFilm.play(SoundEvents.AMETHYST_BLOCK_CHIME, .9F, new float[] {.794F, .944F, 1.06F, .707F}[i]); MomentFilm.play(SoundEvents.CHAIN_PLACE, .25F, 1.8F); }
            if (at == touched(i) + 3) MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .6F, .6F + .1F * i);
        }
        if (at == GRIPS) MomentFilm.play(SoundEvents.CHAIN_HIT, .5F, 1.7F);
        if (at == GRABS) MomentFilm.play(SoundEvents.WOOD_HIT, 1, .7F);
        if (at == KNOCKS) MomentFilm.play(SoundEvents.GLASS_HIT, .9F, 1.1F);
        if (at == OVER - 1) MomentFilm.play(SoundEvents.TRIDENT_HIT, .35F, 1.8F);
        // (Low: what is heard as it all stops is that nothing is.)
        if (at == OUT) MomentFilm.play(ModSounds.TIME_SLOW_START.get(), .35F, .7F);
        // One clock that isn't his: whoever's face it is, it is the same one.
        if (at >= MACRO && at < THERE + 4 && (at - MACRO) % 10 == 0) tick((at - MACRO) / 10 % 2 == 1, .55F, 1.7F);
        if (at == TURNS) MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .5F, 1.4F);
        if (at == RUNS - 1) MomentFilm.play(ModSounds.TIME_SLOW_END.get(), .6F, 1.1F);
        if (at == CATCHES) { MomentFilm.play(SoundEvents.GLASS_PLACE, .5F, 1.3F); MomentFilm.play(SoundEvents.WOOL_HIT, .7F, .9F); }
        if (at == RINGS) MomentFilm.play(ModSounds.REBORN_DISH.get(), 1, 1);
        if (at == UP + 4) MomentFilm.play(SoundEvents.WOOD_STEP, .5F, .7F);
        if (at == SLIDES) MomentFilm.play(SoundEvents.GRINDSTONE_USE, .12F, 1.7F);
        if (at == GONE - 2) MomentFilm.play(ModSounds.REBORN_DISH.get(), .12F, .8F);
    }
}
