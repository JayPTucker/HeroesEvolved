package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.Gloom;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.client.reborn.Held.Flat;
import com.jayptucker.heroesevolved.client.reborn.Held.Pen;
import com.jayptucker.heroesevolved.client.reborn.MendProps.Lamp;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyEntity;
import com.jayptucker.heroesevolved.network.FilmReadyPayload;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.MendPayload;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.Bedside;
import com.jayptucker.heroesevolved.reborn.MendGeometry;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.jayptucker.heroesevolved.reborn.MendGeometry.*;

/**
 * The last film of Volume Two, Chapter Two ({@code reborn/Mending}): the lens, the light, and what is in Peter's hands, on {@link MendGeometry}'s beats.
 * <p>
 * It is seen from those hands. The lens is where his eyes are, whatever he holds is before it, and it only leaves him for as long as a plate goes from hand to
 * hand to where nobody takes it. So what it is that he looks at in the end is what he has been looking at all along, and it is the one thing he won't give away.
 */
@EventBusSubscriber(modid = com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class MendFilm {
    /** Chapter Three, "The Catalyst" (tools/generate-volume-title.py). */
    private static final ResourceLocation NAMED = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effect/the_catalyst.png");
    private static final int HIS_ID = -73_071;
    private static final int SKIN = MendProps.HIS, CUFF = MendProps.CUFF;
    /** How high the page is, as he holds it, and how wide; and how far before his eyes. */
    private static final float HIGH = .3F, WIDE = HIGH * DrawnPage.W / DrawnPage.H;
    private static final double BEFORE = .62;
    /** The lantern while it stands on the crate, and while it stands among them. */
    private static final Vec3 ON_CRATE = new Vec3(4.2, FLOOR + 1.41, 14.2), AMONG = MIDDLE.add(0, .55, 0);
    /** And in the end: on the sill of her window, for anybody who is out there. */
    private static final Vec3 SILL = new Vec3(10.62, UP + 1.42, 2.84);
    /** How high her eyes are in the armchair. */
    private static final double DOZING = 1.18;

    private static @Nullable MendPayload told;
    private static @Nullable Site site;
    /** Where its other half is; and for how many frames there has been land there, in the dark between them (-1: the server has been told). */
    private static @Nullable Site next;
    private static int steady;
    private static @Nullable ClientLevel where;
    private static @Nullable GuyEntity him;
    private static @Nullable StoryActorEntity peter, claire, mended, theresa;
    private static @Nullable DrawnPage page;
    /** What the film has put in the world, only on this screen and only for as long as it plays, and what was there. */
    private static final Map<BlockPos, BlockState> LENT = new HashMap<>();
    /** What there is of his lantern in the game's own light, for the faces round it. */
    private static @Nullable BlockPos glow;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return barn() ? BARN_END + WAITS : SHOP_END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return where != null && Minecraft.getInstance().level == where; }
        @Override public float black(float t) {
            if (barn()) return t < MATCH + 5 ? 1 - k(t, MATCH, MATCH + 5) : k(t, BARN_BLACK, BARN_END);
            return Math.max(1 - k(t, 0, 14), t >= STOVE - 6 && t < STOVE + 8 ? 1 - Math.min(1, Math.abs(t - STOVE - 1) / 7) : t >= WINDOW - 8 && t < WINDOW + 12 ? 1 - Math.min(1, Math.abs(t - WINDOW - 1) / 10) : 0);
        }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) { if (barn()) barn(at); else shop(at); }
        @Override public boolean hides(Entity e, float t) {
            if (e == him || e == peter || e == claire || e == mended || e == theresa) return false;
            if (e instanceof ItemEntity) return true;
            return e instanceof LivingEntity && !(barn() && e instanceof Player p && place(p) >= 0);
        }
        @Override public void stage(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
            if (site == null || where == null || barn() && t >= BARN_END) return;
            if (!IrisLink.shadersOn()) { buffers.endBatch(); dark(t); }
            if (barn()) inBarn(cam, t, pose, buffers); else inShop(cam, t, pose, buffers);
            buffers.endBatch();
        }
        @Override public void grade(GuiGraphics g, float t) {
            if (site != null && IrisLink.shadersOn() && !(barn() && t >= BARN_END)) { g.flush(); dark(t); }
            if (!barn() && t >= SHOP_BLACK) title(g, t);
        }
        @Override public List<Player> cast() { return told == null || !barn() ? List.of() : FilmBodies.players(where, told.people().stream().filter(id -> id != -1).toList()); }
        @Override public @Nullable Vec3 looks(Player who, int t) {
            int i = place(who);
            if (site == null || i < 0) return null;
            // (The game has their eyes where they would be if they stood.)
            return at(sees(i, t).add(0, who.getEyeHeight() - SITTING, 0));
        }
        @Override public @Nullable Vec3 placed(Player who) { int i = place(who); return i < 0 || site == null ? null : at(sits(i)); }
        @Override public @Nullable Vec3 stands(Player who, int t) { int i = place(who); return i < 0 || site == null ? FilmBodies.spot(who) : at(sits(i)); }
    };

    private MendFilm() {}

    /** The server's word. */
    public static void told(MendPayload p) {
        stop();
        Minecraft mc = Minecraft.getInstance();
        if (p.half() == MendPayload.NONE || mc.level == null) return;
        told = p;
        site = (p.half() == MendPayload.BARN ? p.barn() : p.shop()).site();
        next = p.shop().site();
        steady = 0;
        where = mc.level;
        peter = Doubles.of(Role.PETER_OLD, where);
        claire = Doubles.of(Role.CLAIRE_FALLEN, where);
        mended = Doubles.of(Role.CLAIRE_MENDED, where);
        theresa = Doubles.of(Role.THERESA, where);
        if (p.half() == MendPayload.SHOP) {
            page = DrawnPage.gap("the_gap");
            com.jayptucker.heroesevolved.client.Warmup.picture(NAMED);
            // (The stove in his kitchen is a block with a picture of a fire on it, and its door doesn't open. This one's does.)
            lends(site.cell(STOVES.getX(), STOVES.getY(), STOVES.getZ()), Blocks.AIR.defaultBlockState());
        } else Bedside.things(site).forEach((at, state) -> { if (where.getBlockState(at).isAir()) lends(at, state); });   // (Shown before its time, there is nothing of his there yet.)
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    private static void stop() {
        gone();
        MomentFilm.stop(REEL);
        if (page != null) page.close();
        for (BlockPos at : List.copyOf(LENT.keySet())) back(at);
        page = null;
        told = null;
        site = next = null;
        where = null;
        peter = claire = mended = theresa = null;
    }
    private static void gone() {
        if (glow != null) back(glow);
        glow = null;
        if (him != null && him.level() instanceof ClientLevel level) level.removeEntity(HIS_ID, Entity.RemovalReason.DISCARDED);
        him = null;
    }

    /** Whether it is the first half that is on, in the barn (the other is in the shop). */
    public static boolean barn() { return told != null && told.half() == MendPayload.BARN; }
    /** Ticks into it on this screen, or -1. */
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }
    /** Nobody has a sword in their hand at supper. */
    static @Nullable ItemStack holds(LivingEntity who) { return told != null && playing() && told.people().contains(who.getId()) ? ItemStack.EMPTY : null; }
    private static float k(double t, double from, double to) { return (float) smooth(from, to, t); }
    private static Vec3 at(Vec3 in) { return MendGeometry.at(site, in); }
    private static Vec3 at(double x, double y, double z) { return site.point(x, y, z); }

    // ------------------------------------------------------------------ who is in it

    /** By their seats: 0 is Aurora's, 1 Sunborn's, and then the others'; -1 for anybody else. */
    private static int place(Player who) { return told == null ? -1 : told.people().indexOf(who.getId()); }
    private static int others() { return Math.max(0, told.people().size() - 2); }
    private static boolean here(int place) { return told.people().size() > place && told.people().get(place) != -1; }
    private static Vec3 sits(int place) { return place == 0 ? seat(AURORAS) : place == 1 ? seat(SUNBORNS) : place - 2 < SEATS ? seat(other(place - 2, Math.min(SEATS, others()))) : behind(place - 2 - SEATS); }
    /** How far round whoever has that seat is. */
    private static float round(int place) { return place == 0 ? AURORAS : place == 1 ? SUNBORNS : other(Math.min(place - 2, SEATS - 1), Math.min(SEATS, others())); }
    /** What one of them looks at: whoever has the plate, the empty chair, Theresa while she says it, and then Claire. */
    private static Vec3 sees(int place, float t) {
        if (t < ASKED.at()) return gaze(t, passes(), round(place));
        return LAID.lerp(face(THERESAS), k(t, ASKED.at() + 8, ASKED.at() + 18)).lerp(face(CLAIRES), k(t, BANDAGE, BANDAGE + 6));
    }
    private static Vec3 face(float round) { return seat(round).add(0, SITTING, 0); }
    private static List<Float> passes() { return MendGeometry.passes(others(), here(0), here(1)); }

    private static void lends(BlockPos at, BlockState what) {
        LENT.putIfAbsent(at, where.getBlockState(at));
        where.setBlock(at, what, 18);
    }
    private static void back(BlockPos at) {
        BlockState was = LENT.remove(at);
        if (was != null && where != null && where == Minecraft.getInstance().level) where.setBlock(at, was, 18);
    }
    private static void shines(@Nullable BlockPos at, int bright) {
        if (Objects.equals(glow, at)) return;
        if (glow != null) back(glow);
        glow = at != null && where.getBlockState(at).isAir() ? at : null;
        if (glow != null) lends(glow, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, bright));
    }
    /** Before each frame: he is asleep, where he was put. */
    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) {
        if (told == null) return;
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (t < 0) { if (!MomentFilm.waits(REEL)) stop(); return; }
        if (barn() && t >= BARN_END && steady >= 0) {
            // It is dark, and the lens is in his shop already. Once there is a shop round it the server is told so.
            BlockPos there = next.cell(STOVES.getX(), STOVES.getY(), STOVES.getZ());
            steady = where.hasChunkAt(there) && !where.getBlockState(there).isAir() && Minecraft.getInstance().levelRenderer.getSectionRenderDispatcher().isQueueEmpty() ? steady + 1 : 0;
            if (steady > 8) { steady = -1; PacketDistributor.sendToServer(FilmReadyPayload.INSTANCE); }
        }
        if (!barn()) shines(t < STOVE ? site.cell(12, 8, 4) : t < COVERS ? null : t < WINDOW ? site.cell(12, 8, 4) : site.cell(10, 8, 3), t < FACE ? 11 : 13);
        if (!barn() || t >= BARN_END) { if (barn()) gone(); return; }
        if (t >= PLATE - 2) shines(site.cell(5, 2, 7), 13);
        if (him == null || him.level() != where || him.isRemoved()) {
            him = new GuyEntity(ModEntities.GUYNORMAN.get(), where);
            him.setId(HIS_ID);
            where.addEntity(him);
        }
        // (His own hand is shut on her scarf or it isn't: nobody but us sees it do that.)
        him.played = new GuyEntity.Played(GuyAct.SLEEPS, t, t < CLOSES ? -1 : k(t, CLOSES, CLOSES + 11), 0);
        Vec3 feet = at(HIS), ahead = at(HIS.add(0, 0, -1)).subtract(feet);
        float yaw = (float) Math.toDegrees(Math.atan2(-ahead.x, ahead.z));
        FilmBodies.put(him, feet, feet);
        him.face(yaw);
        him.yRotO = him.yBodyRotO = him.yHeadRotO = yaw;
        him.setDeltaMovement(Vec3.ZERO);
    }

    // ------------------------------------------------------------------ the lens

    /** Where it is, what it looks at, and how high the picture is in degrees. */
    private static double[] mix(double[] a, double[] b, double k) { double[] out = new double[7]; for (int i = 0; i < 7; i++) out[i] = Mth.lerp(k, a[i], b[i]); return out; }
    private static double[] eye(Vec3 at, Vec3 to, double fov) { return new double[] {at.x, at.y, at.z, to.x, to.y, to.z, fov}; }

    private static final double[] HAND = {10.9, 2.55, 9.9, 10.0, 1.2, 11.9, 54}, ELBOW = {9.4, 3.35, 10.9, 9.0, 2.3, 13.3, 52}, FACE_OF_HIM = {5.75, 3.55, 12.2, 6.06, 3.62, 13.9, 46};

    private static double[] sees(float t) { return barn() ? barnSees(t) : shopSees(t); }
    private static double[] barnSees(float t) {
        if (t < JAR) { double k = k(t, MATCH, JAR - 34); return mix(mix(HAND, ELBOW, k), mix(ELBOW, FACE_OF_HIM, k), k); }
        if (t < BLANKET) return mix(new double[] {4.42, 2.98, 12.95, 4.42, 2.14, 14.4, 48}, new double[] {4.42, 2.9, 13.1, 4.44, 2.14, 14.4, 44}, k(t, JAR, BLANKET));
        if (t < HER) return mix(new double[] {6.3, 3.75, 9.7, 6.32, 1.9, 12.3, 54}, new double[] {6.25, 4.0, 10.6, 6.2, 2.75, 13.3, 50}, k(t, BLANKET + 6, HER - 16));
        if (t < HANDS) return mix(new double[] {5.05, 2.62, 11.7, 3.5, 2.5, 12.5, 40}, new double[] {4.88, 2.62, 11.78, 3.5, 2.52, 12.5, 37}, k(t, HER, HANDS));
        if (t < PLATE) return mix(new double[] {4.75, 2.98, 12.5, 4.5, 2.12, 13.8, 48}, new double[] {4.72, 2.9, 12.62, 4.5, 2.12, 13.8, 44}, k(t, HANDS, PLATE));
        if (t < EMPTY + 2) return round(t);
        if (t < CLOSES - 12) return mix(new double[] {2.6, 3.62, 13.75, 4.9, 2.4, 10.45, 54}, new double[] {2.72, 3.58, 13.6, 4.92, 2.44, 10.5, 50}, k(t, EMPTY, BANDAGE));
        // "And you did.": she has her back to him.
        if (t < BANDAGE) return mix(new double[] {6.55, 3.92, 10.8, 5.7, 3.5, 13.4, 42}, new double[] {6.5, 3.9, 11.05, 5.7, 3.55, 13.4, 39}, k(t, CLOSES - 12, BANDAGE + 10));
        if (t < CLAIRE) return mix(new double[] {4.3, 2.42, 7.62, 3.62, 1.5, 7.05, 50}, new double[] {4.24, 2.36, 7.56, 3.62, 1.5, 7.05, 46}, k(t, BANDAGE, CLAIRE));
        if (t < BETWEEN) return mix(new double[] {4.6, 1.74, 7.66, 3.25, 1.92, 6.78, 42}, new double[] {4.5, 1.76, 7.6, 3.25, 1.93, 6.78, 38}, k(t, CLAIRE, BETWEEN));
        return mix(new double[] {5.75, 2.16, 8.42, 3.25, 1.74, 6.8, 60}, new double[] {5.3, 2.1, 8.13, 3.25, 1.78, 6.8, 57}, k(t, BETWEEN, BARN_END));
    }
    /** With the plate: out of his own hands, and round with it, and on, to a chair. */
    private static double[] round(float t) {
        Vec3 plate = plate(t, passes()), out = plate.subtract(MIDDLE).multiply(1, 0, 1).normalize();
        double off = k(t, PLATE + 8, PLATE + 44), end = k(t, NOBODY - 6, DOWN);
        Vec3 his = seat(PETERS, .2).add(0, SITTING + .3, 0), mid = MIDDLE.add(out.scale(-1.05)).add(0, 1.12, 0);
        Vec3 from = his.lerp(mid, off), to = plate.add(out.scale(.3 * off)).add(0, .28 * off, 0).lerp(LAID.add(0, .3, 0), end * .6);
        return eye(from, to, Mth.lerp(off, 56, 54) - 6 * end);
    }
    private static double[] shopSees(float t) {
        Vec3 her = ASLEEP.add(0, DOZING, 0);
        if (t < PAGE) return mix(new double[] {9.0, 7.66, 5.1, 12.4, 7.0, 4.5, 54}, new double[] {11.05, 7.36, 5.42, 12.95, 7.16, 4.5, 52}, k(t, 0, LAMP + 34));
        if (t < FACE) return mix(eye(EYES, her.add(0, -.03, 0), 46), eye(EYES.add(.1, 0, 0), her.add(0, -.03, 0), 30), k(t, OPEN - 6, SHADOW + 20));
        if (t < STOVE) return mix(new double[] {5.4, 7.32, 4.1, 3.6, 7.3, 4.5, 42}, new double[] {5.22, 7.32, 4.14, 3.6, 7.32, 4.5, 38}, k(t, FACE, STOVE));
        if (t < COVERS) return mix(new double[] {3.62, 7.12, 6.5, 3.5, 6.52, 8.05, 50}, new double[] {3.56, 6.82, 6.95, 3.5, 6.48, 8.05, 42}, k(t, IN, BURNT - 30));
        if (t < WINDOW) return mix(new double[] {10.8, 7.56, 3.7, 12.3, 7.17, 4.5, 54}, new double[] {10.92, 7.52, 3.78, 12.25, 7.18, 4.42, 47}, k(t, COVERS + 10, HELD_FAST + 30));
        return mix(new double[] {8.6, 6.4, -7.2, 10.5, 7.5, 2, 46}, new double[] {10.4, 7.55, -4.0, 11.1, 7.7, 2.5, 32}, k(t, WINDOW - 10, SHOP_BLACK + 10));
    }
    private static Vec3 @Nullable [] lens(float t) {
        if (site == null) return null;
        if (barn() && t >= BARN_END) { double[] s = shopSees(0); return new Vec3[] {next.point(s[0], s[1], s[2]), next.point(s[3], s[4], s[5])}; }
        double[] s = sees(t);
        // (Somebody's eyes, and not a stand: it breathes.)
        double x = .006 * Mth.sin(t * .037F), y = .007 * Mth.sin(t * .061F + 1);
        return new Vec3[] {at(s[0], s[1] + y * .5, s[2]), at(s[3] + x, s[4] + y, s[5] + x)};
    }
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t >= 0) event.setFOV(sees(t)[6]);
    }

    // ------------------------------------------------------------------ the light

    private static float flicker(float t) { return 1 + .04F * Mth.sin(t * .9F) + .03F * Mth.sin(t * 2.3F); }
    /** How far the wick is up: he strikes a match to it, and he turns it down when she is asleep. */
    private static float burns(float t) { return (barn() ? k(t, MATCH, MATCH + 12) : 1 - .42F * k(t, TURNS_DOWN, TURNS_DOWN + 22)) * flicker(t); }
    /** The ring of the lantern, in the world. */
    private static Vec3 ring(float t) {
        if (barn()) return t < JAR ? carried(t) : at(t < PLATE ? ON_CRATE : AMONG);
        return t >= WINDOW ? at(SILL) : carried(t).lerp(at(LANTERN), t < PAGE ? k(t, LAMP, LAMP + 24) : 1);
    }
    private static Vec3 carried(float t) { return view(t, .25 + .012 * Mth.sin(t * .13F), .035 + .01 * Mth.sin(t * .26F), .78).at(); }
    private static Flat view(float t, double x, double y, double deep) { return Held.view(lens(t), x, y, deep); }
    private static float size(float t) { return barn() ? t < JAR ? .62F : t < PLATE ? .8F : 1.1F : .8F; }

    /** All but where his lamp is goes down to the night's own blue. */
    private static void dark(float t) {
        Vec3[] lens = lens(t);
        if (lens == null) return;
        var window = Minecraft.getInstance().getWindow();
        float wide = window.getWidth() / (float) Math.max(1, window.getHeight()), f = flicker(t) - 1;
        if (barn()) {
            if (t >= PLATE) {
                // (It stands among them, under the picture; and in the end the light of it is on the three of them.)
                float in = k(t, BETWEEN + 10, BARN_BLACK);
                Gloom.draw(0, t >= BETWEEN ? .05F : -.35F, wide, (t >= BETWEEN ? 1.35F - .3F * in : 1.4F) + f, .03F, Mth.lerp(in, .66F, .84F));
                return;
            }
            // (Under a shader pack she is in the dark with the room: then it is round her.)
            if (t >= HER && t < HANDS && IrisLink.shadersOn()) { Gloom.draw(0, 0, wide, 1.4F, .05F, .5F); return; }
            float[] at = on(lens, MendProps.flame(ring(t), size(t)), t, wide);
            Gloom.draw(at[0], at[1], wide, (t < JAR ? .95F : 1.2F) + f, .02F, t < JAR ? .93F : .82F);
            return;
        }
        if (t >= WINDOW - 1) {
            float[] at = on(lens, at(SILL), t, wide);
            Gloom.draw(at[0], at[1], wide, .8F + f, 0, .74F);
            return;
        }
        if (t >= STOVE && t < COVERS) { float[] at = on(lens, at(MOUTH), t, wide); Gloom.draw(at[0], at[1], wide, .95F + f, .1F, .92F); return; }
        if (t >= FACE && t < STOVE) { Gloom.draw(.1F, 0, wide, 1.1F, .25F, .9F); return; }
        float[] at = on(lens, MendProps.flame(ring(t), size(t)), t, wide);
        Gloom.draw(at[0], at[1], wide, (t < TURNS_DOWN ? 1.3F : t < PAGE ? 1.15F : t < COVERS ? .85F : 1.15F) + f, .02F, t < COVERS ? .88F : .8F);
    }
    /** Where {@code at} is in the picture, -1 to 1 across it and up it. */
    private static float[] on(Vec3[] lens, Vec3 at, float t, float wide) {
        Vec3 way = lens[1].subtract(lens[0]).normalize(), right = way.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(way), to = at.subtract(lens[0]);
        double deep = Math.max(.1, to.dot(way)), high = Math.tan(Math.toRadians(sees(t)[6] / 2));
        return new float[] {(float) (to.dot(right) / deep / high / wide), (float) (to.dot(up) / deep / high)};
    }

    // ------------------------------------------------------------------ the barn

    private static int lit(Vec3 in) { return LevelRenderer.getLightColor(where, BlockPos.containing(at(in))); }
    private static Vec3 elbow(float t, boolean right) { return view(t, right ? .36 : -.36, -.62, .3).at(); }

    private static void inBarn(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        Vec3 ring = ring(t), flame = MendProps.flame(ring, size(t));
        float burns = burns(t);
        Vec3 jar = jar(t);
        Lamp oil = MendProps.oil(flame, burns * (t < JAR ? .85F : t < PLATE ? 1.15F : 1.05F)), hum = new Lamp(jar.add(0, .15, 0), t >= JAR && t < PLATE ? .34F : 0, .8F, .5F, 1.35F);
        Pen pen = new Pen(cam, pose.last(), buffers, LightTexture.FULL_BRIGHT, MendProps.by(t < PLATE ? .3F : .42F, oil, hum));
        people(cam, t, pose, buffers);
        MendProps.lantern(pen, ring, size(t), burns, t < JAR ? .05F * Mth.sin(t * .13F) : 0);
        double up = t < BLANKET ? 0 : k(t, BLANKET + 14, HER - 20);
        MendProps.blankets(pen, site, up);
        if (t >= JAR - 1) MendProps.jar(pen, jar, 1.1F - (float) Math.toRadians(turned()), t, 1);
        if (t < JAR) carries(pen, t, ring);
        else if (t < BLANKET) setsDown(pen, t, jar);
        else if (t < HER) draws(pen, t, up);
        else if (t >= HANDS && t < PLATE) hands(pen, t);
        else if (t >= PLATE) supper(pen, t);
    }
    private static float turned() { return site.turn().ordinal() * 90F; }

    private static void people(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        Vec3 mid = MIDDLE.add(0, .6, 0), his = HIS.add(0, 2.5, 1.4);
        // She sits with him until there is supper, and after it.
        if (t < PLATE) actor(theresa, cam, BESIDE, HIS, t < CAN_YOU.at() - 6 ? his : new Vec3(5.0, 2.5, 11.7), Pose.AT_TABLE, t, pose, buffers);
        else {
            Vec3 sees = gaze(t, passes(), THERESAS).lerp(face(PETERS), k(t, ASKED.at() - 6, ASKED.at() + 4)).lerp(LAID, k(t, DID.read(), DID.read() + 10)).lerp(face(CLAIRES), k(t, BANDAGE, BANDAGE + 6));
            // (She turns to it, and leans over.)
            double leans = k(t, NOBODY - 8, DOWN - 4) * (1 - k(t, DOWN + 14, DOWN + 34));
            actor(theresa, cam, seat(THERESAS).lerp(LAID.multiply(1, 0, 1).add(0, FLOOR, 0), .3 * leans), mid.lerp(LAID, leans), sees, has(t, THERESAS) || t >= NOBODY && t < DOWN + 14 ? Pose.TENDS : Pose.FLOOR, t, pose, buffers);
        }
        if (t < PLATE) return;
        boolean both = t >= BETWEEN;
        // Her arm; him, "Really?"; her arm again; and then one of them, and the other, and him: look.
        Vec3 arm = seat(CLAIRES, -.9).add(0, .56, 0), him = new Vec3(4.6, 1.86, 7.66), hers = t < BANDAGE ? gaze(t, passes(), CLAIRES).lerp(face(THERESAS), k(t, ASKED.at() + 2, ASKED.at() + 12))
                : arm.lerp(him, k(t, REALLY.at() - 4, REALLY.at() + 4)).lerp(arm, k(t, NEVER.at() - 2, NEVER.at() + 8)).lerp(face(AURORAS), k(t, BETWEEN - 14, BETWEEN - 4)).lerp(face(SUNBORNS), k(t, BETWEEN + 16, BETWEEN + 30)).lerp(him, k(t, STOPS + 6, STOPS + 20));
        StoryActorEntity her = t < OFF ? claire : mended;
        if (her != null) her.armHeld = t >= BANDAGE && t < CLAIRE;
        actor(her, cam, seat(CLAIRES), mid, hers, both ? Pose.BETWEEN : has(t, CLAIRES) || t >= BANDAGE ? Pose.TENDS : Pose.FLOOR, both ? t - BETWEEN + 8 : t, pose, buffers);
        // He is in it once the plate has left him; and not as soon as it is seen from his eyes again.
        if (t >= PLATE + 60 && t < BANDAGE) actor(peter, cam, seat(PETERS), mid, gaze(t, passes(), PETERS).lerp(face(THERESAS).add(0, -.4, 0), k(t, ASKED.at() + 24, ASKED.at() + 40)), Pose.FLOOR, t, pose, buffers);
    }
    /** Whether the plate is with whoever sits at {@code round}. */
    private static boolean has(float t, float round) { List<Float> all = passes(); return t < NOBODY && Math.abs(MendGeometry.at(t, all.size()) - all.indexOf(round)) < .75F; }
    private static void actor(@Nullable StoryActorEntity a, Vec3 cam, Vec3 feet, Vec3 facing, Vec3 sees, Pose as, float age, PoseStack pose, MultiBufferSource buffers) {
        if (a != null) Doubles.draw(a, cam, at(feet), at(new Vec3(facing.x, feet.y, facing.z)), at(sees), as == Pose.FLOOR || as == Pose.TENDS || as == Pose.BETWEEN ? SITTING : 1.46, as, age, lit(feet.add(0, 1.3, 0)), pose, buffers);
    }

    /** By its ring, before him. */
    private static void carries(Pen pen, float t, Vec3 ring) {
        Flat v = view(t, 0, 0, 1);
        Flat hand = Flat.of(ring.add(v.up().scale(.066)).add(v.right().scale(.02)), v.right().scale(-.55).add(v.out().scale(-.75)), v.up().add(v.right().scale(.25)));
        pen.hand(hand, true, Held.curls(1.25F, 1.1F), elbow(t, true), SKIN, CUFF);
    }

    /** Where the jar is: in his hands, and then by his head. */
    private static Vec3 jar(float t) {
        Vec3 down = at(JARS);
        if (t >= JAR + 46 || t < JAR) return down;
        double k = k(t, JAR + 6, JAR + 44);
        return view(t, .02, -.34, .95).at().lerp(down, k).add(0, .16 * Math.sin(Math.PI * k), 0);
    }
    private static void setsDown(Pen pen, float t, Vec3 jar) {
        // It is down; and they stay on it a moment longer than they have to.
        float off = k(t, JAR + 58, JAR + 78);
        if (off >= 1) return;
        Flat v = view(t, 0, 0, 1);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 at = jar.add(0, .13, 0).add(v.right().scale(s * (.125 + .1 * off))).add(v.out().scale(.03 + .3 * off)).add(0, -.16 * off, 0);
            Flat hand = Flat.of(at, v.out().scale(-.8).add(v.up().scale(.5)).add(v.right().scale(-.12 * s)), v.right().scale(s).add(v.out().scale(.25)));
            pen.hand(hand, s > 0, Held.curls(.42F - .3F * off, .35F), elbow(t, s > 0), SKIN, CUFF);
        }
    }

    /** The edge of the last of them, up to his chin. */
    private static void draws(Pen pen, float t, double up) {
        float off = k(t, HER - 22, HER - 6), on = k(t, BLANKET, BLANKET + 10);
        Flat v = view(t, 0, 0, 1);
        Vec3 along = at(6.3, 2, 13.3).subtract(at(6.3, 2, 12.3)).normalize();
        for (int s = -1; s <= 1; s += 2) {
            // (The picture's right is his left, and the drawing's west.)
            Vec3 edge = at(MendProps.edge(up, 0)).add(v.right().scale(s * .33));
            Vec3 at = edge.add(0, .05 + .1 * off + .2 * (1 - on), 0).add(along.scale(-.05 - .28 * off - .3 * (1 - on)));
            Flat hand = Flat.of(at, along.scale(.85).add(0, .35, 0).add(v.right().scale(-.2 * s)), new Vec3(0, 1, 0));
            pen.hand(hand, s > 0, Held.curls(Mth.lerp(off, 1.15F, .3F), .9F), elbow(t, s > 0), SKIN, CUFF);
        }
    }

    /** They were steadier once. One of them takes hold of the other. */
    private static void hands(Pen pen, float t) {
        float holds = k(t, START.at() - 14, START.at() - 2), shake = (1 - .92F * holds) * k(t, HANDS, HANDS + 8);
        double jx = .0045 * shake * Mth.sin(t * 2.1F), jy = .005 * shake * Mth.sin(t * 2.9F + 1);
        Flat v = view(t, -.035 + jx, -.075 + jy, .52);
        Flat left = Flat.of(v.at(), v.right().scale(.42).add(v.up().scale(.8)).add(v.out().scale(-.3)), v.out().scale(.8).add(v.up().scale(.4))).turned(.05F * shake * Mth.sin(t * 2.5F), 0, 0);
        pen.hand(left, false, Held.curls(.28F + .05F * shake * Mth.sin(t * 2.7F) + .1F * holds, .3F), elbow(t, false), SKIN, CUFF);
        Flat w = view(t, Mth.lerp(holds, .17, .025), Mth.lerp(holds, -.15, -.062), Mth.lerp(holds, .53, .455));
        Flat right = Flat.of(w.at(), w.right().scale(-.62 - .2 * holds).add(w.up().scale(.62)).add(w.out().scale(-.25)), w.out().scale(.85).add(w.up().scale(.35)));
        pen.hand(right, true, Held.curls(.25F + .5F * holds, .3F + .3F * holds), elbow(t, true), SKIN, CUFF);
    }

    private static void supper(Pen pen, float t) {
        List<Float> all = passes();
        Vec3 at = at(plate(t, all));
        // (Two of them can hardly hold it.)
        float weak = has(t, AURORAS) && here(0) || has(t, SUNBORNS) && here(1) ? 1 : 0;
        MendProps.plate(pen, at.add(0, .008 * weak * Mth.sin(t * 2.7F), 0), .4F + .01F * t * (t < DOWN ? 1 : 0) + (t >= DOWN ? .01F * DOWN : 0), .78F, false);
        if (t < PLATE + 34) {
            // It leaves his own hands.
            Flat v = view(t, 0, 0, 1);
            float off = k(t, PLATE + 14, PLATE + 26);
            Vec3 has = at(plate(Math.min(t, PLATE + 18), all));
            for (int s = -1; s <= 1; s += 2) {
                Vec3 p = has.add(v.right().scale(s * .27)).add(0, -.02 - .25 * off, 0).add(v.out().scale(.04 + .1 * off));
                pen.hand(Flat.of(p, v.out().scale(-.75).add(v.right().scale(-.45 * s)).add(v.up().scale(.1)), new Vec3(0, -1, 0).add(v.right().scale(.35 * s))), s < 0, Held.curls(.3F, .2F), elbow(t, s > 0), SKIN, CUFF);
            }
        }
        if (t >= BANDAGE && t < CLAIRE) bandage(pen, t);
    }

    /** Round and round, and off; and what is under it. */
    private static void bandage(Pen pen, float t) {
        float off = k(t, BANDAGE + 6, OFF - 6), gone = k(t, OFF - 4, OFF + 10);
        Flat e = view(t, -.25, -.085, .74), w = view(t, .1, -.045, .7);
        Vec3 up = e.out().scale(.72).add(e.up().scale(.62)).normalize();
        double a = off * Math.PI * 7 + .6, r = .115;
        Vec3 pulls = view(t, .02 + .1 * off + r * .7 * Math.cos(a), .03 + r * .55 * Math.sin(a), .6).at().add(e.right().scale(.3 * gone)).add(0, -.3 * gone, 0);
        MendProps.arm(pen, e.at(), w.at(), up, off, pulls);
        // One has her by the wrist; and the other goes round.
        Flat l = view(t, .075, -.125, .69);
        pen.hand(Flat.of(l.at(), l.up().scale(.8).add(l.right().scale(-.5)).add(l.out().scale(-.2)), l.right().scale(.6).add(l.out().scale(.5))), true, Held.curls(.75F, .9F), view(t, .42, -.6, .35).at(), SKIN, CUFF);
        if (gone < 1) {
            Vec3 at = pulls.add(e.up().scale(.045)).add(e.right().scale(-.03));
            pen.hand(Flat.of(at, e.right().scale(.72).add(e.up().scale(-.35)).add(e.out().scale(-.3)), e.up().scale(.7).add(e.out().scale(.6))), false, Held.curls(1.1F, 1), view(t, -.45, -.5, .32).at(), SKIN, CUFF);
        }
    }

    // ------------------------------------------------------------------ the shop

    private static void inShop(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        Vec3 ring = ring(t), flame = MendProps.flame(ring, size(t)), front = at(MOUTH.add(0, 0, -1)).subtract(at(MOUTH));
        float burns = burns(t), open = k(t, DOOR - 6, DOOR + 12) - k(t, BURNT - 6, BURNT + 8), fire = .45F + .55F * k(t, CATCHES, CATCHES + 26) * (1 - k(t, BURNT - 44, BURNT)) + .1F;
        boolean stoves = t >= STOVE && t < COVERS;
        Lamp oil = MendProps.oil(flame, burns * 1.25F), coals = new Lamp(at(MOUTH.add(0, .1, .1)), stoves ? open * (.5F + .75F * fire) : 0, 1.3F, .72F, .34F);
        Pen pen = new Pen(cam, pose.last(), buffers, LightTexture.FULL_BRIGHT, MendProps.by(t < COVERS ? .3F : .36F, oil, coals));
        if (t < WINDOW) {
            // She is asleep all the way through it.
            Vec3 lap = ASLEEP.add(-1.4, 1.35, .3);
            if (!stoves) {
                if (mended != null) mended.armHeld = t >= COVERS;
                actor(mended, cam, ASLEEP, ASLEEP.add(-2, 0, 0), lap, Pose.CURLED, t, pose, buffers);
                MendProps.over(pen, site, t < COVERS ? 0 : k(t, COVERS + 8, HOLDS - 14));
            }
            if (t >= FACE && t < STOVE) actor(peter, cam, SITS, SITS.add(3, 0, 0), t < AT_HER ? SITS.add(.75, .9, 0) : t < AT_STOVE ? ASLEEP.add(0, 1.3, 0) : SITS.add(2.6, 1.05, 2.7), Pose.AT_TABLE, t, pose, buffers);
        }
        else {
            // From the street: he has put it in the window, as one does for somebody who isn't home yet; and he is still up.
            if (mended != null) mended.armHeld = false;
            actor(mended, cam, ASLEEP, ASLEEP.add(-2, 0, 0), ASLEEP.add(-1.4, 1.35, .3), Pose.CURLED, t, pose, buffers);
            MendProps.over(pen, site, 1);
            if (peter != null) Doubles.draw(peter, cam, at(11.42, UP, 2.98), at(11.42, UP, 0), at(8, UP + 9, -10), Pose.IDLE, t, LightTexture.pack(7, 0), pose, buffers);
        }
        MendProps.lantern(pen, ring, size(t), t < WINDOW ? burns : flicker(t), 0);
        MendProps.stove(pen, at(STOVES.getX() + .5, STOVES.getY(), STOVES.getZ() + .5), front, open, fire, t);
        if (t < PAGE) hangs(pen, t, ring);
        else if (t < FACE) reads(pen, t, pose, buffers);
        else if (t < STOVE) lies(pen, pose, buffers);
        else if (t < COVERS) burns(pen, t, front, pose, buffers);
        else if (t < WINDOW) covers(pen, t);
    }

    /** Up behind her head; and down, so that it doesn't wake her. */
    private static void hangs(Pen pen, float t, Vec3 ring) {
        Flat v = view(t, 0, 0, 1);
        float lets = k(t, LAMP + 26, LAMP + 34), knob = k(t, TURNS_DOWN - 8, TURNS_DOWN), off = k(t, TURNS_DOWN + 24, TURNS_DOWN + 38);
        if (off >= 1) return;
        Vec3 by = ring.add(v.up().scale(.066)).add(v.right().scale(.02)), at = MendProps.flame(ring, size(t)).add(0, -.02, 0).add(v.right().scale(.18)).add(v.out().scale(.04));
        Flat holds = Flat.of(by, v.right().scale(-.55).add(v.out().scale(-.75)), v.up().add(v.right().scale(.25)));
        Flat turns = Flat.of(at, v.right().scale(-.9).add(v.out().scale(-.3)), v.out().scale(.6).add(v.up().scale(.7))).turned(.5F * k(t, TURNS_DOWN, TURNS_DOWN + 20), 0, 0);
        Flat hand = holds.to(turns, knob).moved(.12 * off, -.5 * off, .2 * off);
        pen.hand(hand, true, Held.curls(Mth.lerp(lets, 1.25F, .8F), 1.1F - .3F * lets), elbow(t, true), SKIN, CUFF);
    }

    /** The page, as he has it. The middle of it is over the middle of the picture where nobody is on it. */
    private static Flat held(float t) {
        double y = (DrawnPage.GAP_Y - .5) * HIGH, up = k(t, PAGE, OPENS + 4), down = k(t, LOWERS, LOWERED), near = k(t, OPEN, AGAINST);
        Flat on = view(t, .004 * Mth.sin(t * .07F), y - .42 * (1 - up) - .46 * down * down - .035 * (1 - near) + .003 * Mth.sin(t * .11F), BEFORE);
        return on.turned(.012F * Mth.sin(t * .05F), 0, (float) (-.3 * (1 - near) - .7 * down));
    }
    private static void reads(Pen pen, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        Flat on = held(t);
        if (page == null || t >= LOWERED) return;
        float open = k(t, OPENS, OPEN), through = k(t, AGAINST - 6, SHADOW + 4) * (1 - k(t, LOWERS, LOWERS + 12)), shadow = k(t, SHADOW, SHADOW + 34);
        page.now(through, shadow, 0);
        paper(pen, on, open, Held.times(-1, Mth.lerp(through, .5F, 1.02F), Mth.lerp(through, .47F, .97F), Mth.lerp(through, .42F, .84F)));
        float points = k(t, FINGER, FITS) * (1 - k(t, LOWERS - 6, LOWERS + 8));
        grips(pen, t, on, false, 0);
        if (points <= 0) grips(pen, t, on, true, 0);
        else {
            // One finger. It fits.
            Vec3 tip = on.on((DrawnPage.GAP_X - .5) * WIDE, (.5 - DrawnPage.GAP_Y) * HIGH + .004, .012);
            Vec3 way = on.right().scale(-.5).add(on.up().scale(.86)).normalize(), back = on.out().scale(.96).add(on.up().scale(.2));
            Flat hand = Flat.of(tip, way, back);
            hand = hand.moved(.0335, -.108, .012);
            Flat away = hand.moved(.1, -.2, .05);
            pen.hand(away.to(hand, points), true, new float[] {.06F, 1.35F, 1.45F, 1.5F, 1.1F}, elbow(t, true), SKIN, CUFF);
        }
    }
    /** Folded once across the middle, {@code open} so far. */
    private static void paper(Pen pen, Flat on, float open, int tint) {
        // (The crease never quite comes out of it.)
        float a = Mth.lerp(open, Mth.PI * .985F, .07F);
        Vec3 up = on.up().scale(Mth.cos(a)).add(on.out().scale(Mth.sin(a)));
        half(pen, on.at(), on.right(), on.up().scale(-1), .5F, 1, tint);
        half(pen, on.at(), on.right(), up, .5F, 0, tint);
    }
    /** From the crease along {@code way}. */
    private static void half(Pen pen, Vec3 crease, Vec3 right, Vec3 way, float v0, float v1, int tint) {
        Vec3 l = right.scale(-WIDE / 2), r = right.scale(WIDE / 2), far = way.scale(HIGH / 2), out = v1 > v0 ? way.cross(right) : right.cross(way);
        for (int side = 0; side < 2; side++) {
            VertexConsumer to = pen.buffers().getBuffer(RenderType.entityCutout(page.id));
            Vec3 a = crease.add(out.scale(side * -.0007));
            // (There is nothing on the back of it but what came through.)
            int c = side == 0 ? tint : Held.times(tint, .82F);
            Vec3[] at = {a.add(l), a.add(r), a.add(r).add(far), a.add(l).add(far)};
            float[][] uv = {{0, v0}, {1, v0}, {1, v1}, {0, v1}};
            boolean flip = side == 0 == v1 > v0;
            for (int i = 0; i < 4; i++) { int n = flip ? 3 - i : i; pen.vertex(to, at[n], c, side == 0 ? uv[n][0] : .02F + .05F * uv[n][0], side == 0 ? uv[n][1] : .3F + .1F * uv[n][1]); }
        }
    }
    /** By its edge: a thumb on it, and the rest behind. */
    private static void grips(Pen pen, float t, Flat on, boolean right, float off) {
        float s = right ? 1 : -1;
        double x = s * WIDE / 2, y = -.07 - .1 * off;
        Vec3 wrist = on.on(x + s * .066, y - .07, -.012);
        pen.box(on.on(x - s * .016, y + .02, .011), on.on(x + s * .05, y - .035, .004), on.out(), .027F, .02F, SKIN);
        for (int i = 0; i < 4; i++) pen.box(on.on(x - s * .022, y + .05 - .022 * i, -.016), on.on(x + s * .045, y + .02 - .022 * i, -.02), on.out(), .02F, .02F, i % 2 == 0 ? SKIN : Held.times(SKIN, .95F));
        pen.box(on.on(x + s * .025, y + .02, -.018), wrist, on.out(), .082F, .036F, SKIN);
        Vec3 elbow = view(t, s * .34, -.55, .42).at(), arm = elbow.subtract(wrist).normalize();
        pen.box(wrist.subtract(arm.scale(.01)), wrist.add(arm.scale(.05)), on.out(), .064F, .046F, SKIN);
        pen.box(wrist.add(arm.scale(.04)), wrist.add(arm.scale(.07)), on.out(), .096F, .082F, Held.times(CUFF, .8F));
        pen.taper(wrist.add(arm.scale(.065)), elbow, on.out(), .09F, .074F, .115F, .1F, CUFF);
    }
    /** Before him on the table, while he looks up from it. */
    private static void lies(Pen pen, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        if (page == null) return;
        page.now(0, 0, 0);
        Vec3 up = at(3, 0, 4.5).subtract(at(4, 0, 4.5)).scale(-1);
        paper(pen, Flat.of(at(4.32, UP + 1.02, 4.5), up, new Vec3(0, 1, 0)), 1, 0xFF9C8C70);
    }

    /** In, on what is left of the logs; and it goes from where nobody is. */
    private static void burns(Pen pen, float t, Vec3 front, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        if (page == null) return;
        Vec3 stands = at(MOUTH).add(0, .06, 0).add(front.scale(-.06)), side = front.cross(new Vec3(0, 1, 0)).scale(-1);
        Flat in = Flat.of(stands, new Vec3(0, 1, 0).add(front.scale(-.18)), front), has = view(t, .06, -.16, .55);
        float goes = k(t, DOOR + 8, IN), lets = k(t, IN + 2, IN + 14), burnt = burnt(t);
        Flat on = has.to(in, goes);
        if (burnt < 1 && t >= DOOR - 4) {
            page.now(0, 0, burnt);
            float hot = .75F + .25F * k(t, CATCHES, CATCHES + 20);
            paper(pen, on, 1, Held.times(-1, 1.0F * hot, .8F * hot, .58F * hot));
            if (burnt > .02F) MendProps.flames(pen.with(Held.BRIGHT), on.on(0, -.14 + .1 * (1 - burnt), .02), side, front, (float) (WIDE * Math.min(1, .25 + 1.5 * burnt)), .07F + .26F * Mth.sin(Mth.PI * Math.min(1, burnt * 1.05F)), t * 1.3F, 7);
        }
        // The door of it, with the one; and the page with the other.
        Flat v = view(t, 0, 0, 1);
        if (lets < 1 && t >= DOOR - 4) {
            Vec3 at = on.on(WIDE * .5 + .05, -.02, 0).add(front.scale(.42 * lets)).add(0, -.3 * lets, 0);
            pen.hand(Flat.of(at, front.scale(-.75).add(v.right().scale(-.55)).add(v.up().scale(.2)), v.right().scale(.8).add(v.up().scale(.5))), true, Held.curls(.55F, .8F), elbow(t, true), SKIN, CUFF);
        }
        float pulls = k(t, DOOR - 6, DOOR + 12), away = k(t, DOOR + 14, DOOR + 26);
        if (t < DOOR + 26) {
            double a = pulls * 2.05;
            Vec3 across = front.cross(new Vec3(0, 1, 0)), knob = at(STOVES.getX() + .5, UP + .47, STOVES.getZ() + .5).add(across.scale(.31 - .57 * Math.cos(a))).add(front.scale(.42 + .57 * Math.sin(a) + .09));
            Vec3 at = knob.add(v.out().scale(.05 + .3 * away)).add(0, .02 - .3 * away, 0).add(v.right().scale(-.04 - .2 * away));
            pen.hand(Flat.of(at, v.out().scale(-.8).add(v.right().scale(.35)).add(v.up().scale(.25)), v.up().scale(.8).add(v.right().scale(-.4))), false, Held.curls(1.05F, .9F), elbow(t, false), SKIN, CUFF);
        }
    }

    /** As he did it for the other one. And then her hand. */
    private static void covers(Pen pen, float t) {
        float up = k(t, COVERS + 8, HOLDS - 14), off = k(t, HOLDS - 12, HOLDS), on = k(t, COVERS, COVERS + 8), takes = k(t, HOLDS, HELD_FAST);
        Flat v = view(t, 0, 0, 1);
        if (off < 1) for (int s = -1; s <= 1; s += 2) {
            Vec3 edge = at(MendProps.hem(up, 0)).add(at(0, 0, 0).subtract(at(0, 0, 1)).scale(s * -.3)), at = edge.add(v.out().scale(.04 + .22 * off + .2 * (1 - on))).add(0, .02 - .2 * off, 0);
            pen.hand(Flat.of(at, v.out().scale(-.45).add(0, .8, 0).add(v.right().scale(-.2 * s)), v.out().add(0, .35, 0)), s > 0, Held.curls(1.1F, .9F), elbow(t, s > 0), SKIN, CUFF);
        }
        // Hers is on top of it, the scar up.
        Vec3 elbow = at(12.28, UP + .98, 4.08), wrist = at(11.98, UP + .87, 4.28);
        MendProps.arm(pen, elbow, wrist, new Vec3(0, 1, 0).add(v.out().scale(.5)).normalize(), 1, wrist);
        if (takes > 0) {
            Vec3 dir = wrist.subtract(elbow).normalize(), hers = wrist.add(dir.scale(.06));
            Vec3 over = hers.add(v.out().scale(.03)).add(0, .05, 0), from = over.add(v.out().scale(.35)).add(0, -.25, 0).add(v.right().scale(.15));
            pen.hand(Flat.of(from.lerp(over, takes), v.right().scale(-.35).add(v.out().scale(-.75)).add(0, .1, 0), new Vec3(0, 1, 0).add(v.out().scale(.4))), true, Held.curls(.25F + .5F * k(t, HELD_FAST - 6, HELD_FAST + 8), .5F), elbow(t, true), SKIN, CUFF);
        }
    }

    // ------------------------------------------------------------------ and its title

    private static void title(GuiGraphics g, float t) {
        int w = g.guiWidth(), h = g.guiHeight(), black = Math.round(255 * k(t, SHOP_BLACK, SHOP_BLACK + 18));
        g.fill(0, 0, w, h, black << 24);
        float shown = k(t, TITLE, TITLE + 22) * (1 - k(t, SHOP_END - 26, SHOP_END - 4));
        int a = Math.round(255 * shown);
        if (a < 8) return;
        // Its picture is 2048 by 768, as wide as every title's; it comes slowly nearer.
        float wide = w * .62F * (1 + .03F * (t - TITLE) / (SHOP_END - TITLE)), high = wide * 768 / 2048;
        RenderSystem.enableBlend();
        g.setColor(.94F, .9F, .82F, shown);
        g.pose().pushPose();
        g.pose().translate((w - wide) / 2, (h - high) / 2, 0);
        g.pose().scale(wide / 2048, high / 768, 1);
        g.blit(NAMED, 0, 0, 0, 0, 2048, 768, 2048, 768);
        g.pose().popPose();
        g.setColor(1, 1, 1, 1);
    }

    // ------------------------------------------------------------------ what is heard

    private static void play(net.minecraft.sounds.SoundEvent what, float volume, float pitch) { MomentFilm.play(what, volume, pitch); }
    private static void barn(int at) {
        if (at == MATCH) { play(SoundEvents.FLINTANDSTEEL_USE, .7F, .7F); play(SoundEvents.FIRE_AMBIENT, .5F, 1.2F); }
        // Straw under his feet; the ring of the lantern; and somebody big, asleep.
        if (at > ALONG && at < JAR - 40 && at % 17 == 3) play(SoundEvents.GRASS_STEP, .4F, .7F + .1F * Mth.sin(at));
        if (at > ALONG && at < JAR - 30 && at % 34 == 9) play(SoundEvents.CHAIN_STEP, .16F, 1.5F);
        if (at < BARN_BLACK && at % 101 == 40) play(SoundEvents.HORSE_BREATHE, at < PLATE ? .5F : .25F, .5F);
        if (at >= JAR && at < PLATE && at % 40 == 0) play(SoundEvents.AMETHYST_BLOCK_RESONATE, .16F, .6F);
        if (at == JAR + 44) play(SoundEvents.DECORATED_POT_PLACE, .7F, 1.3F);
        if (at == BLANKET + 12 || at == BLANKET + 34 || at == HER - 24) play(SoundEvents.WOOL_STEP, .9F, .6F);
        if (at == START.at() - 6) play(SoundEvents.WOOL_HIT, .4F, .8F);
        List<Float> all = passes();
        for (int i = 1; i < all.size(); i++) if (at == reaches(i, all.size()) - 3) play(SoundEvents.DECORATED_POT_HIT, .28F, 1.5F + .04F * (i % 3));
        // (It rattles, in two pairs of hands.)
        if ((has(at, AURORAS) && here(0) || has(at, SUNBORNS) && here(1)) && at % 3 == 0) play(SoundEvents.DECORATED_POT_STEP, .22F, 1.8F);
        if (at == DOWN) play(SoundEvents.DECORATED_POT_PLACE, .85F, 1.05F);
        if (at == CLOSES + 3) play(SoundEvents.WOOL_PLACE, .7F, .7F);
        if (at > BANDAGE && at < OFF && at % 8 == 0) play(SoundEvents.WOOL_STEP, .4F, 1.2F);
        if (at == BETWEEN + 6) play(SoundEvents.WOOL_STEP, .4F, 1);
    }
    private static void shop(int at) {
        if (at == LAMP + 24) play(SoundEvents.LANTERN_PLACE, .6F, .9F);
        if (at == TURNS_DOWN) play(SoundEvents.CHAIN_STEP, .3F, 1.7F);
        // A clock downstairs, all through the night.
        if (at < SHOP_BLACK + 40 && at % 20 == 0) play(SoundEvents.WOODEN_BUTTON_CLICK_ON, at % 40 == 0 ? .12F : .09F, at % 40 == 0 ? .8F : .68F);
        if (at == PAGE + 4) play(SoundEvents.BOOK_PAGE_TURN, .5F, .8F);
        if (at == OPENS + 6 || at == OPEN - 4) play(SoundEvents.BOOK_PAGE_TURN, .7F, .7F);
        if (at == FITS) play(SoundEvents.WARDEN_HEARTBEAT, .5F, .6F);
        if (at == FITS + 26) play(SoundEvents.WARDEN_HEARTBEAT, .5F, .6F);
        if (at == LOWERS + 4) play(SoundEvents.BOOK_PAGE_TURN, .4F, .6F);
        if (at == DOOR - 4) play(SoundEvents.IRON_TRAPDOOR_OPEN, .5F, .6F);
        if (at > DOOR && at < BURNT + 6 && at % 22 == 0) play(SoundEvents.FIRE_AMBIENT, .5F, .8F);
        if (at == CATCHES) play(SoundEvents.FIRECHARGE_USE, .25F, 1.4F);
        if (at == BURNT + 6) play(SoundEvents.IRON_TRAPDOOR_CLOSE, .5F, .6F);
        if (at == COVERS + 8 || at == COVERS + 30) play(SoundEvents.WOOL_STEP, .7F, .7F);
        if (at == HELD_FAST) play(SoundEvents.WOOL_PLACE, .35F, .9F);
        if (at == TITLE) { play(SoundEvents.BELL_RESONATE, .5F, .5F); play(SoundEvents.AMETHYST_BLOCK_RESONATE, .5F, .5F); }
    }
}
