package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.entity.client.CivilianRenderer;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.LighthousePayload;
import com.jayptucker.heroesevolved.reborn.CountedGeometry;
import com.jayptucker.heroesevolved.reborn.CountedGeometry.Page;
import com.jayptucker.heroesevolved.reborn.NightGeometry.Stage;
import com.jayptucker.heroesevolved.reborn.Supper;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.village.Days;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.reborn.CountedGeometry.*;

/**
 * The nine from under the lighthouse, counted in ({@code reborn/CountedIn}): the lens, the drawings held up before it, the pencil, and the nine
 * themselves, who are this screen's own. All of it is on {@link CountedGeometry}'s beats.
 * <p>
 * A page hides exactly the one it is of: the drawn face is as big on the paper as the real one is behind it, and in the same place. So a page that
 * goes aside is somebody coming home; and the last goes aside, and there is only a street.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class CountedFilm {
    private static final int FIRST_ID = -73_040;
    /** How far before the lens a page is held, how high it is there, and how high the picture is, in degrees. */
    private static final double HELD = .62;
    private static final float HIGH = .4F, WIDE = HIGH * DrawnPage.W / DrawnPage.H, FOV = 49.5F;
    /** How far under the eyes of whoever stands there the lens looks: the box they speak in is at the foot of the picture. */
    private static final double UNDER = .17;
    /** The one of the nine who takes hers with her, and the one who is a head and a half shorter. */
    private static final int DORRIE = nine(Who.DORRIE), BARNEY = nine(Who.BARNEY), CASS = nine(Who.CASS), HUGH = nine(Who.HUGH), MAE = nine(Who.MAE), ODELL = nine(Who.ODELL), MARGUERITE = nine(Who.MARGUERITE);
    private static final int HERS_ = 0xFFECC8A6, SLEEVE = 0xFF2C3644, HIS = 0xFFD9AE8C, CUFF = 0xFF7D7466, LEAD = 0xFFC8281E, WOOD = 0xFFE2BE8C, PAINT = 0xFFA83028, BACK = 0xFFE6DCC6;

    private static @Nullable LighthousePayload told;
    private static @Nullable Stage stage;
    private static @Nullable ClientLevel where;
    private static final @Nullable CivilianEntity[] WHO = new CivilianEntity[NINE];
    private static final List<DrawnPage> PAGE = new ArrayList<>();
    private static @Nullable ResourceLocation plain;
    /** The hour it was, for when it is over. */
    private static long hour = -1;
    /** Where the last of them is pinned up: the middle of it, and out from the wall. */
    private static Vec3 @Nullable [] wall;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return CountedGeometry.end(tenth()); }
        @Override public Vec3[] camera(float t) { return lens(shows(t, tenth())); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) { float s = shows(t, tenth()); return Math.max(1 - Mth.clamp((s - 2) / 12, 0, 1), Mth.clamp((s - BLACK) / 18, 0, 1)); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) { heard((int) shows(at, tenth())); }
        @Override public boolean hides(Entity e, float t) { return out(e, shows(t, tenth())); }
        @Override public void stage(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
            if (stage == null || where == null) return;
            draw(cam, shows(t, tenth()), pose, buffers);
            buffers.endBatch();
        }
        /** The sun is coming up behind the lens, so it is on their faces, whichever way the street runs. (And behind the two of them, when it looks at those.) */
        @Override public Vec3 @Nullable [] light(float t) {
            float s = shows(t, tenth());
            if (stage == null || s >= PINNED || s >= NOBODY && s < STILL) return null;
            Vec3 here = CountedGeometry.at(stage, 0, 0, 0), back = here.subtract(CountedGeometry.at(stage, 1, 0, 0)), aside = CountedGeometry.at(stage, 0, 1, 0).subtract(here);
            return new Vec3[] {back.scale(.8).add(0, .5, 0).add(aside.scale(.33)), back.scale(.25).add(0, .95, 0).add(aside.scale(-.2))};
        }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) {
            if (stage == null || told == null) return null;
            float s = shows(t, tenth());
            if (marked(who, s)) return CountedGeometry.lens(stage);
            return s > NOBODY - 10 && s < STILL ? CountedGeometry.at(stage, MARK, 0, 1.5) : CountedGeometry.at(stage, 9, 0, 1.4);
        }
        @Override public @Nullable Vec3 placed(Player who) {
            int i = told == null ? -1 : told.people().indexOf(who.getId());
            return i < 0 || stage == null ? null : ground(CountedGeometry.round(i));
        }
        @Override public @Nullable Vec3 stands(Player who, int t) { return stage != null && marked(who, shows(t, tenth())) ? ground(new double[] {MARK, 0}) : FilmBodies.spot(who); }
    };

    private CountedFilm() {}

    /** The server's word. */
    public static void told(LighthousePayload p) {
        stop();
        Minecraft mc = Minecraft.getInstance();
        if (p.film() != LighthousePayload.COUNTED || mc.level == null || p.stage().isEmpty()) return;
        told = p;
        stage = p.stage().get();
        where = mc.level;
        hour = -1;
        wall = null;
        pages();
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    private static void stop() {
        gone();
        MomentFilm.stop(REEL);
        PAGE.forEach(DrawnPage::close);
        PAGE.clear();
        if (hour >= 0 && where != null && where == Minecraft.getInstance().level) where.setDayTime(hour);
        hour = -1;
        told = null;
        stage = null;
        where = null;
    }
    private static boolean here() { return where != null && Minecraft.getInstance().level == where; }
    private static boolean tenth() { return told != null && told.sun() >= 0; }
    /** Ticks into the film on this screen, or -1 (its music goes by it: {@code client/sound/SceneMusic}). */
    public static float t(float partial) { float t = told == null ? -1 : MomentFilm.t(REEL, partial); return t < 0 ? -1 : shows(t, tenth()); }
    public static boolean playing() { return t(0) >= 0; }
    /** Whether {@code who} is where the others stood. */
    private static boolean marked(Player who, float s) { return told != null && who.getId() == told.sun() && s >= TENTH + IN + 2 && s < LAST + IN + 6; }
    private static Vec3 ground(double[] at) { return Supper.ground(where, CountedGeometry.at(stage, at[0], at[1], .1)); }
    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }

    private static void pages() {
        // (One for each of {@link CountedGeometry#PAGES}, in the order they come up in.)
        for (Page p : PAGES) if (p.who() < NINE) {
            int i = p.who();
            PAGE.add(DrawnPage.hers("nine_" + i, CivilianRenderer.skin(look(i)), NAMES.get(i), 11 + i, false, i == DORRIE));
        }
        PAGE.add(DrawnPage.his("tenth", where.getEntity(told.sun()) instanceof Player p ? p.getGameProfile().getName() : "", 77));
        PAGE.add(DrawnPage.hers("dad", ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/guynorman.png"), "DAD", 5, true, false));
        if (plain == null) {
            NativeImage bare = new NativeImage(16, 16, false);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { int c = 232 + (x * 7 + y * 13 + x * y * 5) % 23; bare.setPixelRGBA(x, y, 0xFF000000 | c << 16 | c << 8 | c); }
            plain = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "drawn_page/plain");
            Minecraft.getInstance().getTextureManager().register(plain, new DynamicTexture(bare));
        }
    }

    // ------------------------------------------------------------------ the nine

    /** Whether {@code e}, who is there, isn't in the picture: nobody else is up yet. */
    private static boolean out(Entity e, float s) {
        if (!(e instanceof LivingEntity) || stage == null || told == null) return false;
        boolean nine = false;
        for (CivilianEntity one : WHO) nine |= e == one;
        if (s >= NOBODY && s < STILL) return !(e instanceof Player && told.people().contains(e.getId())) && e.getId() != told.peter() && e.getId() != told.claire();
        if (s >= PINNED) return true;
        return !nine && !(e instanceof Player p && marked(p, s));
    }
    private static void gone() {
        for (int i = 0; i < NINE; i++) { if (WHO[i] != null && WHO[i].level() instanceof ClientLevel level) level.removeEntity(FIRST_ID - i, Entity.RemovalReason.DISCARDED); WHO[i] = null; }
    }
    private static Vec3 @Nullable [] faces(int i, float s, double[] at, double @Nullable [] next) {
        Vec3 here = CountedGeometry.at(stage, at[0], at[1], i == MAE ? 1 : EYE), lens = CountedGeometry.lens(stage);
        // On their way: where they are going.
        if (next != null && Math.hypot(next[0] - at[0], next[1] - at[1]) > .03) {
            Vec3 to = CountedGeometry.at(stage, next[0], next[1], 0).subtract(CountedGeometry.at(stage, at[0], at[1], 0)).normalize();
            Vec3 ahead = here.add(to.scale(4)).add(0, i == DORRIE && s >= GOES ? -2.2 : -.1, 0);
            return new Vec3[] {ahead, ahead};
        }
        boolean mine = Math.abs(at[0] - MARK) < .1 && Math.abs(at[1]) < .1;
        if (!mine) {
            // Waiting: at each other, at the houses, and at the sky.
            float n = (float) Math.floor((s + i * 23) / 46);
            float turn = Mth.sin(n * 2.4F + i * 1.7F) * 1.1F;
            return new Vec3[] {CountedGeometry.at(stage, at[0] - 3 * Math.cos(turn), at[1] + 3 * Math.sin(turn), EYE + .5 + .7 * Mth.sin(n * 1.3F + i)), lens};
        }
        if (i == BARNEY) {
            // At the sun; and with it behind him, half round, so that it is on the side of his face.
            Vec3 back = lens.subtract(here).multiply(1, 0, 1).normalize(), sun = new Vec3(1, 0, 0);
            if (sun.dot(back) < -.2) sun = new Vec3(-back.z, 0, back.x).add(back.scale(.35)).normalize();
            Vec3 up = here.add(sun.scale(4)).add(0, 1.6, 0);
            return new Vec3[] {up, up};
        }
        if (i == MARGUERITE && s < COUNTS.at() + 18) return new Vec3[] {CountedGeometry.at(stage, 7, s < COUNTS.at() + 8 ? 3 : -2, 1.5), CountedGeometry.at(stage, 0, 1.4, EYE)};
        if (i == ODELL) { float nod = s - 14 - pageOf(ODELL).off(); if (nod > 0 && nod < 9) return new Vec3[] {lens.add(0, -1.1, 0), lens}; }
        if (i == DORRIE) {
            // At the page of her; at whoever holds it, and at whoever is beside them; and at what she has in her hands.
            if (s >= HERS.at() - 10 && s < WHERE.at() - 2 || s >= REACHES - 4 && s < HAS) { Vec3 page = seen(new float[] {-.235F, 0}, HELD, s); return new Vec3[] {page, lens}; }
            if (s >= HAS) return new Vec3[] {here.add(lens.subtract(here).multiply(1, 0, 1).normalize().scale(.45)).add(0, -.62, 0), lens};
            if (s >= STILL && s < OH.at() - 4) return new Vec3[] {CountedGeometry.at(stage, PETERS[0], PETERS[1] * 1.6, EYE), lens};
            if (s >= STILL) return new Vec3[] {CountedGeometry.at(stage, CLAIRES[0], CLAIRES[1] * 1.4, EYE - .1), lens};
        }
        return new Vec3[] {lens, lens};
    }
    private static Page pageOf(int i) { for (Page p : PAGES) if (p.who() == i) return p; return PAGES.getFirst(); }

    /** Before the level's own tick: each of them is a tick further on. (Moved by the game's own way of it, so that they walk.) */
    @SubscribeEvent public static void walk(ClientTickEvent.Pre event) {
        if (told == null || stage == null || !here() || Minecraft.getInstance().isPaused()) return;
        float s = t(0);
        if (s < 0) { gone(); return; }
        for (int i = 0; i < NINE; i++) {
            double[] at = CountedGeometry.walks(i, s + 1), next = CountedGeometry.walks(i, s + 2);
            CivilianEntity who = WHO[i];
            if (at == null || s >= PINNED) {
                if (who != null) { where.removeEntity(FIRST_ID - i, Entity.RemovalReason.DISCARDED); WHO[i] = null; }
                continue;
            }
            Vec3 on = ground(at);
            boolean fresh = who == null || who.isRemoved() || who.level() != where;
            if (fresh) {
                who = WHO[i] = new CivilianEntity(ModEntities.CIVILIAN.get(), where);
                who.setId(FIRST_ID - i);
                who.look(look(i));
                who.child(i == MAE);
                who.setNoAi(true);
                who.setPos(on);
            }
            Vec3[] to = faces(i, s + 1, at, next);
            Vec3 eye = on.add(0, i == MAE ? 1 : EYE, 0), look = to[0].subtract(eye), body = to[1].subtract(eye);
            float head = yaw(look), pitch = (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG), turned = yaw(body);
            if (fresh) { who.setYRot(turned); who.yBodyRot = who.yBodyRotO = turned; who.yHeadRot = who.yHeadRotO = head; who.setXRot(pitch); where.addEntity(who); }
            who.lerpTo(on.x, on.y, on.z, turned, pitch, fresh ? 1 : 2);
            who.lerpHeadTo(head, 4);
            who.setYRot(turned);
            who.yBodyRot = who.yBodyRot + Mth.wrapDegrees(turned - who.yBodyRot) * .3F;
            // Two knocks on the back of the page; and somebody holds a hand out.
            float hit = Math.max(blow(s + 1, KNOCK), blow(s + 1, AGAIN));
            who.oAttackAnim = who.attackAnim;
            who.attackAnim = i == CASS ? hit : 0;
        }
    }
    private static float blow(float s, int at) { float in = s - at + 4; return in < 0 || in > 7 ? 0 : in / 7; }
    private static float yaw(Vec3 way) { return (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG); }

    /** Both hands before her, while she has it. */
    @SubscribeEvent public static void holds(RenderLivingEvent.Pre<?, ?> event) { arms(event.getEntity(), event.getRenderer().getModel(), true); }
    @SubscribeEvent public static void held(RenderLivingEvent.Post<?, ?> event) { arms(event.getEntity(), event.getRenderer().getModel(), false); }
    private static void arms(LivingEntity who, Object model, boolean on) {
        if (told == null || who != WHO[DORRIE] || !(model instanceof HumanoidModel<?> body)) return;
        float s = t(0);
        body.rightArmPose = on && s >= REACHES ? HumanoidModel.ArmPose.BLOCK : HumanoidModel.ArmPose.EMPTY;
        body.leftArmPose = on && s >= REACHES + 6 ? HumanoidModel.ArmPose.BLOCK : HumanoidModel.ArmPose.EMPTY;
    }

    /** It is early, and it goes on getting later while they stand there. */
    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) {
        if (told == null || where == null || !here()) return;
        float s = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (s < 0) return;
        if (hour < 0) hour = where.getDayTime();
        where.setDayTime(where.getDayTime() - Math.floorMod(where.getDayTime(), Days.DAY) + (long) Mth.lerp(s / END, 23_550, 24_900));
    }

    // ------------------------------------------------------------------ the lens

    private static Vec3 @Nullable [] lens(float s) {
        if (stage == null || where == null) return null;
        if (s >= PINNED) {
            if (wall == null) wall = wall();
            float out = k(s, PINNED, END + 30);
            Vec3 side = new Vec3(wall[1].z, 0, -wall[1].x);
            return new Vec3[] {wall[0].add(wall[1].scale(.62 + 1.5 * out)).add(side.scale(.12 * out)).add(0, .02 + .06 * out, 0), wall[0].add(0, -.02, 0)};
        }
        // What she sees: the two of them, and nobody says it.
        if (s >= NOBODY && s < STILL) {
            float in = k(s, NOBODY, STILL);
            return new Vec3[] {CountedGeometry.at(stage, 2.05 - .3 * in, .2, 1.62), CountedGeometry.at(stage, -.95, .06, 1.42)};
        }
        // All the rest is one shot: it looks down for one of them, and it breathes.
        double down = .66 * (k(s, LOOKS_DOWN, SEES_HER) - k(s, pageOf(MAE).gone(), pageOf(MAE).gone() + 12));
        double x = .008 * Mth.sin(s * .031F), y = .006 * Mth.sin(s * .047F + 1);
        return new Vec3[] {CountedGeometry.at(stage, 0, x, EYE + y), CountedGeometry.at(stage, MARK, x * 1.6, EYE + y * 1.5 - UNDER - down)};
    }
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float s = t((float) event.getPartialTick());
        if (s >= 0) event.setFOV(s >= PINNED ? 44 : s >= NOBODY && s < STILL ? 42 : FOV);
    }

    /** Beside his door, wherever there is wall enough for a page. */
    private static Vec3[] wall() {
        Vec3 out = Vec3.atLowerCornerOf(stage.shopOut().getNormal());
        Direction along = stage.shopOut().getClockWise();
        for (int i : new int[] {1, -1, 2, -2, 3, -3, 4, -4}) for (int deep = 0; deep <= 1; deep++) {
            BlockPos at = stage.shop().relative(along, i).relative(stage.shopOut(), -deep).above(), before = at.relative(stage.shopOut());
            if (where.getBlockState(at).isFaceSturdy(where, at, stage.shopOut()) && where.getBlockState(before).getCollisionShape(where, before).isEmpty() && where.getFluidState(before).isEmpty())
                return new Vec3[] {Vec3.atCenterOf(at).add(out.scale(.512)).add(0, .04, 0), out};
        }
        return new Vec3[] {stage.peters(.02, 0, 1.5), out};
    }

    // ------------------------------------------------------------------ what is held up before it

    /** A flat thing in the world: its middle, to its right, up it, and out of it toward whoever looks. */
    private record Flat(Vec3 at, Vec3 right, Vec3 up, Vec3 out) {
        Vec3 on(double x, double y, double z) { return at.add(right.scale(x)).add(up.scale(y)).add(out.scale(z)); }
        Flat turned(float roll, float yaw, float pitch) {
            Vec3 r = right, u = up, o = out;
            Vec3 a = r.scale(Mth.cos(roll)).add(u.scale(Mth.sin(roll))), b = u.scale(Mth.cos(roll)).subtract(r.scale(Mth.sin(roll)));
            Vec3 c = a.scale(Mth.cos(yaw)).add(o.scale(Mth.sin(yaw))), d = o.scale(Mth.cos(yaw)).subtract(a.scale(Mth.sin(yaw)));
            return new Flat(at, c, b.scale(Mth.cos(pitch)).add(d.scale(Mth.sin(pitch))), d.scale(Mth.cos(pitch)).subtract(b.scale(Mth.sin(pitch))));
        }
        Flat to(Flat b, float k) { return new Flat(at.lerp(b.at, k), right.lerp(b.right, k).normalize(), up.lerp(b.up, k).normalize(), out.lerp(b.out, k).normalize()); }
    }
    private static Flat view(double x, double y, double deep, float s) {
        Vec3[] lens = lens(s);
        Vec3 way = lens[1].subtract(lens[0]).normalize(), right = way.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(way);
        return new Flat(lens[0].add(way.scale(deep)).add(right.scale(x)).add(up.scale(y)), right, up, way.scale(-1));
    }
    private static Vec3 seen(float[] at, double deep, float s) { return view(at[0], at[1], deep, s).at(); }

    /** Where a page is, across the picture and up it and how far it leans, while it is before the lens; null while it isn't. */
    private static float @Nullable [] held(int n, float s) {
        Page p = PAGES.get(n);
        // The first is there before anything is; and it goes down, for them to be seen; and it comes up again.
        if (n == 0 && s < LOWERED + 2) { float down = k(s, LOWERS, LOWERED); return new float[] {.02F * down, -.62F * down * down, .1F * down}; }
        boolean slow = n == PAGES.size() - 1;
        float in = slow ? IN * 2 : IN, aside = slow ? ASIDE * 2 : ASIDE;
        if (s < p.up() || s >= p.gone() + AWAY && p.gone() < PINNED || s >= PINNED) return null;
        float x, y = 0, lean = 0;
        if (s < p.off()) {
            float k = 1 - Mth.clamp((s - p.up()) / in, 0, 1);
            x = n == 0 ? 0 : .8F * k * k * k;
            y = n == 0 ? -.6F * k * k : -.05F * k * k;
            lean = (n == 0 ? .06F : -.2F) * k * k;
            // Somebody knocks on the back of it.
            for (int at : new int[] {KNOCK, AGAIN}) if (p.who() == CASS && s >= at) lean += .035F * (float) Math.exp(-(s - at) * .5F) * Mth.sin((s - at) * 2.2F);
        } else {
            float k = Mth.clamp((s - p.off()) / aside, 0, 1), go = Mth.clamp((s - p.gone()) / AWAY, 0, 1);
            k = 1 - (1 - k) * (1 - k) * (1 - k);
            x = -.238F * k - .62F * go * go;
            y = -.03F * go * go;
            lean = .05F * Mth.sin(k * Mth.PI) + .03F * k + .22F * go * go;
        }
        return new float[] {x, y, lean};
    }
    /** The middle of a page as it hides a face: the drawn one is over the real one. */
    private static final float MIDDLE = (float) (HELD * UNDER / Math.sqrt(MARK * MARK + UNDER * UNDER)) - (.5F - DrawnPage.FACE) * HIGH + .006F;

    private static void draw(Vec3 cam, float s, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        if (s >= PINNED) {
            if (wall == null) wall = wall();
            Vec3 out = wall[1], right = new Vec3(out.z, 0, -out.x);
            // (Pinned at the top: the wind has the foot of it.)
            float lifts = .05F + .05F * Mth.sin(s * .21F) * Mth.sin(s * .083F + 1);
            page(cam, new Flat(wall[0], right, new Vec3(0, 1, 0), out), PAGE.getLast(), pose, buffers, lifts, wall[0].add(out.scale(.3)));
            return;
        }
        if (s >= NOBODY && s < STILL) { stack(cam, s, pose, buffers); return; }
        for (int n = 0; n < PAGES.size(); n++) {
            Page p = PAGES.get(n);
            float[] at = held(n, s);
            boolean hers = p.who() == DORRIE;
            if (hers && s >= REACHES + 8) at = s < p.gone() + 20 && WHO[DORRIE] != null ? new float[] {-.238F, 0, .03F} : null;
            if (at == null) continue;
            float swing = .012F * Mth.sin(s * .13F + n) + .3F * Math.abs(at[0] + (at[0] < -.2F ? .238F : 0));
            Flat on = view(at[0], at[1] + MIDDLE, HELD, s).turned(at[2] + .008F * Mth.sin(s * .09F + n * 2), swing * .5F, .02F * Mth.sin(s * .11F + n));
            float has = hers ? k(s, REACHES + 8, HAS) : 0;
            if (has > 0) on = on.to(hers(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), s), has);
            float tick = p.tick() < 0 ? -1 : (s - p.tick()) / TICKS;
            if (tick > 0) PAGE.get(n).tick(Math.min(1, tick));
            page(cam, on, PAGE.get(n), pose, buffers, .006F + .05F * swing, on.at());
            if (has < .25F) hand(cam, on, pose, buffers, has * 4);
            // The pencil: in, and down on it, and away again. And once it stops over the paper, and nothing is written.
            if (p.tick() >= 0) pencil(cam, on, s - p.tick(), pose, buffers);
            else if (n == PAGES.size() - 1 && s >= HOVERS) hovers(cam, on, s, pose, buffers);
        }
    }

    /** As she has it: against her, with both hands, the picture outward. */
    private static Flat hers(float partial, float s) {
        CivilianEntity who = WHO[DORRIE];
        float yaw = Mth.rotLerp(partial, who.yBodyRotO, who.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 out = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), right = new Vec3(out.z, 0, -out.x);
        return new Flat(who.getPosition(partial).add(out.scale(.4)).add(0, 1.06, 0), right, new Vec3(0, 1, 0), out).turned(.03F * Mth.sin(s * .4F), 0, -.22F);
    }

    private static int light(Vec3 at) { return LevelRenderer.getLightColor(where, BlockPos.containing(at)); }
    private static void vertex(VertexConsumer to, PoseStack.Pose pose, Vec3 cam, Vec3 at, int c, float u, float v, int light) {
        // (Lit the same whichever way it is turned: it is a page in somebody's hand, and what counts is what is on it.)
        to.addVertex(pose, (float) (at.x - cam.x), (float) (at.y - cam.y), (float) (at.z - cam.z)).setColor(c).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }
    /** {@code bend}: how far its foot swings out, as paper does that is held by one side. */
    private static void page(Vec3 cam, Flat on, DrawnPage what, PoseStack pose, MultiBufferSource buffers, float bend, Vec3 lit) {
        int light = light(lit), rows = 8;
        VertexConsumer to = buffers.getBuffer(RenderType.entityCutout(what.id));
        PoseStack.Pose p = pose.last();
        for (int side = 0; side < 2; side++) {
            if (side == 1) to = buffers.getBuffer(RenderType.entityCutout(plain));
            for (int i = 0; i < rows; i++) {
                float a = i / (float) rows, b = (i + 1) / (float) rows, za = bend * a * a - side * .0008F, zb = bend * b * b - side * .0008F;
                Vec3 lt = on.on(-WIDE / 2, HIGH * (.5 - a), za), rt = on.on(WIDE / 2, HIGH * (.5 - a), za), lb = on.on(-WIDE / 2, HIGH * (.5 - b), zb), rb = on.on(WIDE / 2, HIGH * (.5 - b), zb);
                int c = side == 0 ? -1 : BACK;
                if (side == 0) { vertex(to, p, cam, lt, c, 0, a, light); vertex(to, p, cam, lb, c, 0, b, light); vertex(to, p, cam, rb, c, 1, b, light); vertex(to, p, cam, rt, c, 1, a, light); }
                else { vertex(to, p, cam, rt, c, 0, a, light); vertex(to, p, cam, rb, c, 0, b, light); vertex(to, p, cam, lb, c, 1, b, light); vertex(to, p, cam, lt, c, 1, a, light); }
            }
        }
    }
    /** A box along {@code way} from {@code from}, {@code wide} and {@code deep}. Each side of it has its own shade, as the game's own boxes have. */
    private static void box(Vec3 cam, Vec3 from, Vec3 to, Vec3 over, float wide, float deep, int c, int light, PoseStack pose, MultiBufferSource buffers) {
        Vec3 way = to.subtract(from), side = way.cross(over).normalize().scale(wide / 2), up = side.cross(way).normalize().scale(deep / 2);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(plain));
        PoseStack.Pose p = pose.last();
        Vec3[] at = new Vec3[8];
        for (int i = 0; i < 8; i++) at[i] = (i < 4 ? from : to).add(side.scale((i & 1) == 0 ? -1 : 1)).add(up.scale((i & 2) == 0 ? -1 : 1));
        int[][] faces = {{0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}, {0, 2, 3, 1}, {4, 5, 7, 6}};
        for (int[] f : faces) {
            Vec3 n = at[f[1]].subtract(at[f[0]]).cross(at[f[3]].subtract(at[f[0]])).normalize();
            Vec3 middle = at[f[0]].add(at[f[2]]).scale(.5), heart = from.add(to).scale(.5);
            if (n.dot(middle.subtract(heart)) < 0) n = n.scale(-1);
            float shade = (float) (.78 + .22 * n.y - .06 * Math.abs(n.x));
            int lit = 0xFF000000 | (int) ((c >> 16 & 255) * shade) << 16 | (int) ((c >> 8 & 255) * shade) << 8 | (int) ((c & 255) * shade);
            float[][] uv = {{0, 0}, {.25F, 0}, {.25F, .5F}, {0, .5F}};
            for (int k = 0; k < 4; k++) vertex(out, p, cam, at[f[k]], lit, uv[k][0], uv[k][1], light);
        }
    }
    /** Whoever holds them up has it by the edge: a thumb on it, and the rest behind. {@code open}: she has let go. */
    private static void hand(Vec3 cam, Flat on, PoseStack pose, MultiBufferSource buffers, float open) {
        int light = light(on.at());
        double x = -WIDE / 2, y = -.075 - .1 * open, away = -.05 * open;
        Vec3 wrist = on.on(x - .075 + away, y - .06, -.02), elbow = on.on(x - .26 + away, y - .36, .05);
        box(cam, on.on(x + .012 + away, y + .015, .012), on.on(x - .06 + away, y - .035, .006), on.out(), .03F, .02F, HERS_, light, pose, buffers);
        box(cam, on.on(x + .03 + away, y + .03, -.022), wrist, on.out(), .085F, .034F, HERS_, light, pose, buffers);
        box(cam, wrist, on.on(x - .115 + away, y - .13, -.006), on.out(), .07F, .055F, HERS_, light, pose, buffers);
        box(cam, on.on(x - .108 + away, y - .118, -.008), elbow, on.out(), .092F, .08F, SLEEVE, light, pose, buffers);
    }
    private static void pencil(Vec3 cam, Flat on, float since, PoseStack pose, MultiBufferSource buffers) {
        if (since < -8 || since > TICKS + 9) return;
        float away = Math.max(1 - k(since, -8, -1), k(since, TICKS + 1, TICKS + 9));
        float[] nib = DrawnPage.nib(Mth.clamp(since / TICKS, 0, 1));
        writes(cam, on, on.on((nib[0] - .5) * WIDE + .34 * away, (.5 - nib[1]) * HIGH - .3 * away, .003 + .05 * away), pose, buffers);
    }
    /** It goes to where it has been nine times, and it stops there; it nearly does; and it goes away. */
    private static void hovers(Vec3 cam, Flat on, float s, PoseStack pose, MultiBufferSource buffers) {
        float away = Math.max(1 - k(s, HOVERS, HOVERS + 14), k(s, LEAVES, LEAVES + 26));
        if (away >= 1) return;
        float nearly = k(s, HOVERS + 14, HOVERS + 22) - k(s, HOVERS + 30, HOVERS + 44);
        float[] nib = DrawnPage.nib(0);
        writes(cam, on, on.on((nib[0] - .5) * WIDE + .34 * away + .002 * Mth.sin(s * .5F), (.5 - nib[1]) * HIGH - .3 * away + .003 * Mth.sin(s * .37F), .05 - .038 * nearly), pose, buffers);
    }
    private static void writes(Vec3 cam, Flat on, Vec3 tip, PoseStack pose, MultiBufferSource buffers) {
        int light = light(on.at());
        Vec3 back = on.right().scale(.52).add(on.up().scale(-.58)).add(on.out().scale(.5)).normalize();
        box(cam, tip, tip.add(back.scale(.012)), on.out(), .004F, .004F, LEAD, light, pose, buffers);
        box(cam, tip.add(back.scale(.011)), tip.add(back.scale(.024)), on.out(), .009F, .009F, WOOD, light, pose, buffers);
        box(cam, tip.add(back.scale(.023)), tip.add(back.scale(.19)), on.out(), .0135F, .0135F, PAINT, light, pose, buffers);
        // The hand that has it, and the arm behind that.
        Vec3 grip = tip.add(back.scale(.05)).add(on.right().scale(.018)), wrist = grip.add(on.right().scale(.085)).add(on.up().scale(-.085)).add(on.out().scale(.01));
        box(cam, grip.add(on.right().scale(-.034)).add(on.up().scale(.01)), grip.add(on.right().scale(.03)).add(on.up().scale(-.016)), on.out(), .028F, .03F, HIS, light, pose, buffers);
        box(cam, grip.add(on.right().scale(.01)).add(on.up().scale(-.01)), wrist, on.out(), .078F, .06F, HIS, light, pose, buffers);
        box(cam, wrist, wrist.add(on.right().scale(.24)).add(on.up().scale(-.34)).add(on.out().scale(.06)), on.out(), .095F, .085F, CUFF, light, pose, buffers);
    }
    /** What is left of them, in her hands. */
    private static void stack(Vec3 cam, float s, PoseStack pose, MultiBufferSource buffers) {
        if (!(where.getEntity(told.claire()) instanceof StoryActorEntity her)) return;
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), yaw = Mth.rotLerp(partial, her.yBodyRotO, her.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 out = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), right = new Vec3(out.z, 0, -out.x);
        Flat on = new Flat(her.getPosition(partial).add(out.scale(.34)).add(right.scale(.1)).add(0, .98, 0), right, new Vec3(0, 1, 0), out).turned(.12F, .1F, .5F);
        page(cam, on, PAGE.get(PAGES.indexOf(pageOf(DORRIE))), pose, buffers, .01F, on.at());
    }

    // ------------------------------------------------------------------ what is heard

    private static void paper(float volume, float pitch) { MomentFilm.play(SoundEvents.BOOK_PAGE_TURN, volume, pitch); }
    private static void heard(int s) {
        if (s == LOWERS) paper(.8F, .8F);
        // Nine pairs of shoes; and one at a time.
        if (s > LOWERS && s < WAIT && s % 3 == 0) MomentFilm.play(SoundEvents.STONE_STEP, .1F + .12F * (s - LOWERS) / (WAIT - LOWERS), .9F + .2F * Mth.sin(s * 1.7F));
        if (s == PASSES - 6 || s == PASSES || s == PASSES + 6) MomentFilm.play(SoundEvents.STONE_STEP, .5F, 1);
        if (s >= GOES + 4 && s < GONE && s % 9 == 0) MomentFilm.play(SoundEvents.STONE_STEP, .4F, .85F);
        for (Page p : PAGES) {
            if (s == p.up() && p.up() > LOWERED) paper(.7F, .95F + .02F * (p.who() % 4));
            if (s == p.off() && p.gone() < PINNED) paper(.6F, 1.15F);
            if (p.tick() >= 0 && s == p.tick()) MomentFilm.play(SoundEvents.VILLAGER_WORK_CARTOGRAPHER, .8F, 1.25F);
        }
        if (s == KNOCK || s == AGAIN) MomentFilm.play(SoundEvents.WOOL_HIT, 1.3F, 1.5F);
        if (s == REACHES + 8) paper(.45F, .7F);
        if (s == EMPTY) paper(.5F, .7F);
        if (s == PINNED + 1) MomentFilm.play(SoundEvents.ITEM_FRAME_ADD_ITEM, .5F, .8F);
    }
}
