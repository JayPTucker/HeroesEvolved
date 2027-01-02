package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.BreachViewClient;
import com.jayptucker.heroesevolved.client.effects.setpiece.Canvas;
import com.jayptucker.heroesevolved.client.effects.setpiece.Shades;
import com.jayptucker.heroesevolved.entity.client.StoryActorRenderer;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;

import com.jayptucker.heroesevolved.client.effects.EffectShaders;

/**
 * The Last Day's cinematic, about a minute long, for everyone once the last of them is through Peter's breach
 * ({@link Finale}: the timing, the places, the shots and what's said, shared with the server). The camera cuts between the
 * stasis hall and the street on the finale's own clock; letterbox bars; two lines of Claire's. Ted's light swelling until
 * he goes off, under a white flash; the city from high above as the blast spreads over it. Peter on one knee holding
 * the blast back, time slowed round him (rings and frozen dust); the front taking people in the street, who come apart
 * and char and blow away; the hall watching through the breach, slowed with the street; Peter up and going for the breach; Sylar out of
 * nowhere with Hiro Nakamura's sword; time back, the breach shut, the shockwave through it. Then the player's own eyes,
 * thrown into the wall, and the dark (the server's).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LastDayCinematic {
    private static final float[] SLOW = Canvas.rgb(0xE8A43C), SLOW_CORE = Canvas.rgb(0xFFD27A), EMBER = Canvas.rgb(0xFF6A1C),
            ASH = Canvas.rgb(0x2E2824), WHITE = Canvas.rgb(0xFFF6E6), HEAT = Canvas.rgb(0xFF9A3C), DUST = Canvas.rgb(0x9A968E);

    private static StoryActorEntity peter, sylar, claire, noah;
    private static com.jayptucker.heroesevolved.story.actor.CivilianEntity runner, pairA, pairB;
    private static ClientLevel actorsOf;

    private LastDayCinematic() {}

    /** The finale, if one is playing for this client now. */
    private static Finale finale() { return IntroScene.finale; }

    /** The tick the film is held at, or running to ({@link IntroScene#stillAt}); -1 when it isn't shown. */
    static float drawn(float partial) { return IntroScene.stillAt(partial); }

    /** Whether the film is being drawn. */
    public static boolean showing() { return drawn(0) >= 0; }

    /** Held dead still (the vision's moment before the grab spins it back): the bodies are drawn at a whole tick. */
    private static boolean held() { return IntroScene.isStill() && IntroScene.stillSpun < 0 && !IntroScene.stabbing(0); }

    // ------------------------------------------------------------------
    // The people
    // ------------------------------------------------------------------

    private static StoryActorEntity actor(ClientLevel level, Role role) {
        StoryActorEntity a = new StoryActorEntity(ModEntities.STORY_ACTOR.get(), level);
        a.role(role);
        return a;
    }

    /** One of Odessa's people for the film: a person in look {@code look} (a child drawn smaller). */
    private static com.jayptucker.heroesevolved.story.actor.CivilianEntity civilian(ClientLevel level, int look, boolean child) {
        var v = new com.jayptucker.heroesevolved.story.actor.CivilianEntity(ModEntities.CIVILIAN.get(), level);
        v.look(look);
        v.child(child);
        return v;
    }

    private static void cast(ClientLevel level) {
        if (actorsOf == level) return;
        actorsOf = level;
        peter = actor(level, Role.PETER_WORN);
        sylar = actor(level, Role.SYLAR);
        sword = new ItemStack(ModItems.HIRO_SWORD.get());
        sylar.setItemInHand(InteractionHand.MAIN_HAND, sword.copy());
        claire = actor(level, Role.CLAIRE);
        noah = actor(level, Role.NOAH);
        // A man running, and a couple holding each other (a woman and a man).
        runner = civilian(level, 8, false);
        pairA = civilian(level, 13, false);
        pairB = civilian(level, 20, false);
    }

    /** Draws everyone in the cinematic (called after the world's entities). */
    static void render(Vec3 cam, float partial, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        float c = drawn(partial);
        if (c < 0) return;
        if (held()) partial = 0;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        cast(level);
        Finale f = finale();
        street(f, c, cam, null, partial, pose, buffers, level);
        hall(f, c, cam, null, partial, pose, buffers, level);
        // The people the front takes, whole until it reaches them and then coming apart. The runner runs (in slowed time,
        // a stride or so over the whole shot).
        Vec3 ran = f.runner(c);
        person(runner, ran, 180, ran.distanceTo(Finale.RUNNER_AT), 1, f, c, cam, partial, pose, buffers, level, 0);
        person(pairA, Finale.PAIR_AT, 150, 0, 0, f, c, cam, partial, pose, buffers, level, 1);
        person(pairB, Finale.PAIR_B, 200, 0, 0, f, c, cam, partial, pose, buffers, level, 2);
        buffers.endBatch();
    }

    /** How far through vanilla's walk cycle a block of ground takes (its own pace for anyone walking or running). */
    private static final float STRIDE = 4;
    /** Where the walk cycle has the feet together, so a stand-in starts walking from standing rather than mid-step. */
    private static final float FEET_TOGETHER = (float) (Math.PI / 2 / 0.6662);

    /**
     * A stand-in's legs stride over the ground it has covered ({@code covered} blocks so far), with vanilla's own walk
     * swing at {@code amount} (1 for a run, 0 standing). Moved on the film's clock rather than ticked, a stand-in never
     * walks by itself, and one that moves without it slides along the ground on still legs (which read as floating).
     */
    static void stride(net.minecraft.world.entity.LivingEntity e, double covered, float amount, float partial) {
        var walk = e.walkAnimation;
        float want = FEET_TOGETHER + (float) covered * STRIDE, step = want - walk.position() - amount * partial;
        // Two steps of the walk's own update land it exactly on that place and pace for this frame's partial tick.
        walk.setSpeed(step); walk.update(step, 0);
        walk.setSpeed(amount); walk.update(amount, 0);
    }

    /**
     * Where someone standing at {@code at} has their feet: on the top of whatever is under them, up to half a block above
     * or a few below (a shop's floor, a kerb, a slab), so nobody stands on air.
     */
    static Vec3 grounded(ClientLevel level, Vec3 at) {
        BlockPos.MutableBlockPos p = BlockPos.containing(at.x, at.y + 0.5, at.z).mutable();
        for (int i = 0; i < 5; i++, p.move(net.minecraft.core.Direction.DOWN)) {
            if (!level.hasChunkAt(p)) return at;
            var shape = level.getBlockState(p).getCollisionShape(level, p);
            if (shape.isEmpty()) continue;
            double top = p.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
            return top <= at.y + 0.5 ? new Vec3(at.x, top, at.z) : at;
        }
        return at;
    }

    /**
     * Peter, and Sylar once he's there, in the street: until the blast's edge reaches them once time is back. Seen from
     * {@code eye}; with {@code mouth} (a breach's far mouth, seen through it) only what lies beyond it from the eye.
     */
    private static void street(Finale f, float c, Vec3 eye, Vec3 mouth, float partial, PoseStack pose, MultiBufferSource buffers,
                               ClientLevel level) {
        if (IntroScene.inMoment() && IntroScene.fightAt >= 0) {
            // Sylar's second fight (the way back): the real Sylar drew the sword out of him and turned on everyone, so the
            // film's Sylar is gone, and Peter lies in the road where he slid off the blade.
            wound = null;
            // Once Sylar is gone a real Peter lies there (time/wayback/WayBackPeter), and is drawn as any entity is.
            if (IntroScene.peterAt >= 0) return;
            Vec3 at = grounded(level, f.peter(Finale.THRUST));
            place(peter, at, f.peterLook(Finale.THRUST), StoryActorEntity.Pose.DEAD, c);
            if (beyond(eye, mouth, at)) draw(peter, eye, partial, pose, buffers, level);
            return;
        }
        // Awake in the stopped second, before the fight: the two of them move on that film's clock.
        if (WakeFilm.awake()) { WakeStage.draw(sylar, peter, sword, eye, mouth, pose, buffers, level); return; }
        // Sylar first: from his thrust on the sword is drawn from where his palm really is, through Peter, and Peter is put
        // on it. In his hand the sword lies square across the fist, as any held sword does, which can't run anyone through.
        // Both on the road: the film's places are a block above it (Odessa's road blocks lie under STREET_Y).
        Vec3 s = f.sylar(c);
        if (s != null) s = grounded(level, s);
        boolean blade = s != null && c >= Finale.THRUST - Finale.DRIVE;
        ItemStack held = blade ? ItemStack.EMPTY : sword;
        if (!ItemStack.matches(sylar.getMainHandItem(), held)) sylar.setItemInHand(InteractionHand.MAIN_HAND, held.copy());
        Vec3 palm = null;
        if (s != null) {
            place(sylar, s, f.sylarLook(), f.sylarPose(c), c);
            if (beyond(eye, mouth, s)) draw(sylar, eye, partial, pose, buffers, level);
            // The vision's held moment: he glints as a combo's foe does (VisionReach), the sword in his hand with him.
            if (mouth == null && VisionReach.swordGlows()) {
                var outline = Minecraft.getInstance().renderBuffers().outlineBufferSource();
                outline.setColor(0xFF, 0xD2, 0x7A, 255);
                draw(sylar, eye, partial, pose, outline, level);
                Minecraft.getInstance().levelRenderer.requestOutlineEffect();
            }
            Vec3 from = StoryActorRenderer.palm(sylar);
            if (from != null) palm = s.add(from);
        }
        Vec3 at = grounded(level, f.peter(c)), look = f.peterLook(c);
        place(peter, at, look, f.peterPose(c), c);
        // Stumbling for the breach, his feet step over the ground he covers (the stagger leaves the legs to the walk).
        boolean staggering = c >= Finale.STAGGER && c < Finale.THRUST;
        stride(peter, staggering ? f.peter(c).distanceTo(f.kneel()) : 0, staggering ? .6F : 0, partial);
        if (beyond(eye, mouth, at)) draw(peter, eye, partial, pose, buffers, level);
        if (blade && palm != null) {
            // The blade from Sylar's palm through the middle of Peter's belly, out of his front.
            Vec3 middle = at.add(belly(peter)), along = middle.subtract(palm);
            if (along.lengthSqr() < 1e-4) return;
            along = along.normalize();
            wound = middle.add(along.scale(0.14));
            if (beyond(eye, mouth, palm)) sword(palm, along, eye, pose, buffers, level);
        }
    }

    /** Hiro Nakamura's sword, as Sylar holds it until it goes in. */
    private static ItemStack sword = ItemStack.EMPTY;
    /** Where the blade last came out of Peter's front (the stab's gleam is there). */
    private static Vec3 wound;
    /** The sword drawn as Sylar holds it: its own model at a held sword's size (the held scale times a player's). */
    private static final float HELD = 0.9F * 0.9375F;
    /** The middle of the sword's grip, up its model from the model's centre (the grip runs from -0.4 to 6.4 sixteenths). */
    private static final float GRIP = 0.5F - 3 / 16F;

    private static float ease(float k) { return k * k * (3 - 2 * k); }

    /** The middle of Peter's belly as last drawn, from his feet (until he has been drawn, where it is standing). */
    static Vec3 belly(StoryActorEntity a) {
        Vec3 at = StoryActorRenderer.belly(a);
        return at != null ? at : new Vec3(0, 0.95, 0);
    }

    /** Hiro's sword with its grip in {@code palm} and its blade along {@code along}. */
    static void sword(Vec3 palm, Vec3 along, Vec3 eye, PoseStack pose, MultiBufferSource buffers, ClientLevel level) {
        pose.pushPose();
        pose.translate(palm.x - eye.x, palm.y - eye.y, palm.z - eye.z);
        pose.mulPose(new org.joml.Quaternionf().rotationTo(0, 1, 0, (float) along.x, (float) along.y, (float) along.z));
        pose.scale(HELD, HELD, HELD);
        pose.translate(0, GRIP, 0);
        Minecraft.getInstance().getItemRenderer().renderStatic(sword, net.minecraft.world.item.ItemDisplayContext.NONE,
                LevelRenderer.getLightColor(level, BlockPos.containing(palm)), OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
        pose.popPose();
    }

    /** Claire held back from the breach by Noah, in the hall. */
    private static void hall(Finale f, float c, Vec3 eye, Vec3 mouth, float partial, PoseStack pose, MultiBufferSource buffers,
                             ClientLevel level) {
        // Their bodies move on the hall's own clock, slowed with the street (where they stand and what they do stay on
        // the film's, so every beat keeps its place in the song).
        float slow = hallClock(f, c);
        Vec3 at = f.claire(c);
        // Gone once Sylar took her (the way back's theft, or an earlier one): Noah's arms hold nobody.
        if (!IntroScene.claireGone() && beyond(eye, mouth, at)) {
            place(claire, at, f.hallLook(), f.clairePose(c), slow);
            draw(claire, eye, slow - (int) slow, pose, buffers, level);
        }
        at = f.noah(c);
        if (beyond(eye, mouth, at)) {
            place(noah, at, f.claire(c).add(0, 1.4, 0), f.noahPose(c), slow);
            draw(noah, eye, slow - (int) slow, pose, buffers, level);
        }
    }

    /** In the film's slowed stretch, one tick in this many passes. */
    private static final int SLOW_INTERVAL = 7;

    /**
     * The hall's clock at film tick {@code c}: the film's own, except that while time is slowed it runs at the slowed
     * pace ({@link #SLOW_INTERVAL}), eased in and out with {@link Finale#slowed}. Summed tick by tick (at most the film's
     * length, a thousand small steps a frame).
     */
    static float hallClock(Finale f, float c) {
        if (c <= Finale.HOLD) return c;
        float lost = 0, keep = 1 - 1F / SLOW_INTERVAL;
        int whole = (int) c;
        for (int u = Finale.HOLD; u < whole; u++) lost += keep * f.slowed(u + 0.5F);
        lost += keep * f.slowed(c) * (c - whole);
        return c - lost;
    }

    /** Whether {@code at} lies beyond a far mouth from the eye carried through it (always, with no mouth). Mouths face along z. */
    static boolean beyond(Vec3 eye, Vec3 mouth, Vec3 at) {
        return mouth == null || (at.z - mouth.z) * (eye.z - mouth.z) < 0;
    }

    // ------------------------------------------------------------------
    // Through the breach
    // ------------------------------------------------------------------

    static {
        BreachViewClient.script(LastDayFinale.STREET_VIEW, LastDayCinematic::opening, LastDayCinematic::throughStreet);
        BreachViewClient.script(LastDayFinale.HALL_VIEW, LastDayCinematic::opening, LastDayCinematic::throughHall);
    }

    /** How open Peter's breach is now: in the way back's held frame, as it was the instant the blade went in. */
    static float opening(float partial) { return IntroScene.inMoment() ? finale().open(IntroScene.stillAt(partial)) : 0; }

    /** Through the street's mouth, whose far side is the hall: Claire and Noah while the film plays (the real ones stand down). */
    private static void throughStreet(PoseStack pose, MultiBufferSource.BufferSource buffers, Vec3 eye, float partial) {
        float c = drawn(partial);
        ClientLevel level = Minecraft.getInstance().level;
        if (c < 0 || level == null) return;
        cast(level);
        Finale f = finale();
        hall(f, c, eye, LastDayFinale.mouth(f.exit()), partial, pose, buffers, level);
    }

    /**
     * Through the hall's mouth, whose far side is the street: Peter there, then (in the film) Sylar too, and the blast's
     * dust coming down the avenue behind them, which fills the breach and whitens as it shuts.
     */
    private static void throughHall(PoseStack pose, MultiBufferSource.BufferSource buffers, Vec3 eye, float partial) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        float c = drawn(partial);
        if (c < 0) return;
        cast(level);
        Finale f = finale();
        Vec3 mouth = LastDayFinale.mouth(f.entry());
        street(f, c, eye, mouth, partial, pose, buffers, level);
        // As near as the way back's slipping grip has let it come (0 in the film).
        blastThrough(f, c, f.edge(c) + IntroScene.creep(partial), eye, mouth, pose, buffers);
    }

    private static final ResourceLocation SMOKE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effects/nuclear_smoke.png");

    /**
     * The blast as it looks through the hall's mouth (the 3D blast is drawn round the street, not through a breach): a
     * wall of dust across the avenue at its visible edge, rolling smoke on its face; once it has reached the street mouth,
     * nothing but the blast in the opening, whitening as it shuts.
     */
    private static void blastThrough(Finale f, float c, float edge, Vec3 eye, Vec3 mouth, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        if (c < Finale.DETONATE) return;
        double cx = com.jayptucker.heroesevolved.time.intro.IntroBlast.CENTER.x, cz = com.jayptucker.heroesevolved.time.intro.IntroBlast.CENTER.z;
        double gap = com.jayptucker.heroesevolved.time.intro.IntroBlast.distance(mouth.x, mouth.z) - edge;
        org.joml.Matrix4f m = pose.last().pose();
        if (gap < 0.4) {
            // In the opening: the blast itself, white-hot by the time it shuts.
            float white = Mth.clamp((c - Finale.RESUMES) / (Finale.SHUT_FROM + 24 - Finale.RESUMES), 0, 1);
            float r = Mth.lerp(white, 0.5F, 1F), g = Mth.lerp(white, 0.42F, 0.96F), b = Mth.lerp(white, 0.36F, 0.86F);
            double z = mouth.z + (eye.z > mouth.z ? -0.3 : 0.3);
            var fill = buffers.getBuffer(EffectShaders.debugQuads());
            quad(fill, m, eye, new Vec3(mouth.x - 3, mouth.y - 3, z), new Vec3(mouth.x + 3, mouth.y - 3, z),
                    new Vec3(mouth.x + 3, mouth.y + 3, z), new Vec3(mouth.x - 3, mouth.y + 3, z), r, g, b, 1);
            if (white > 0) {
                var glow = buffers.getBuffer(EffectShaders.lightning());
                quad(glow, m, eye, new Vec3(mouth.x - 3, mouth.y - 3, z), new Vec3(mouth.x + 3, mouth.y - 3, z),
                        new Vec3(mouth.x + 3, mouth.y + 3, z), new Vec3(mouth.x - 3, mouth.y + 3, z), 1, 0.92F, 0.8F, 0.6F * white);
            }
            buffers.endBatch();
            return;
        }
        if (gap > 44) return;
        // The wall: an arc across the avenue at the edge, from the road to over the roofs, solid behind ...
        double around = Math.atan2(mouth.z - cz, mouth.x - cx), floor = CityGrid.STREET_Y + 0.5;
        int pieces = 16;
        double half = 30 / edge;
        var wall = buffers.getBuffer(EffectShaders.debugQuads());
        for (int i = 0; i < pieces; i++) {
            double a0 = around - half + 2 * half * i / pieces, a1 = around - half + 2 * half * (i + 1) / pieces;
            double r = edge - 2.5;
            Vec3 p0 = new Vec3(cx + Math.cos(a0) * r, floor, cz + Math.sin(a0) * r), p1 = new Vec3(cx + Math.cos(a1) * r, floor, cz + Math.sin(a1) * r);
            quad(wall, m, eye, p0, p1, p1.add(0, 34, 0), p0.add(0, 34, 0), 0.4F, 0.33F, 0.28F, 1);
        }
        buffers.endBatch();
        // ... and smoke rolling on its face, toward the eye.
        var smoke = buffers.getBuffer(RenderType.entityTranslucent(SMOKE));
        Vec3 view = mouth.subtract(eye).normalize();
        Vec3 side = view.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(view).normalize();
        float time = c * 0.02F;
        for (int row = 0; row < 6; row++)
            for (int i = 0; i < 14; i++) {
                double a = around - half + 2 * half * (i + 0.5 * (row % 2) + Canvas.hash(91 + row, i) * 0.4) / 14;
                double r = edge - 1.2 + Canvas.hash(93 + row, i) * 1.2;
                Vec3 at = new Vec3(cx + Math.cos(a) * r, floor + 1.5 + row * 5 + Canvas.hash(95 + row, i) * 2, cz + Math.sin(a) * r);
                float size = 3.5F + Canvas.hash(97 + row, i) * 2.5F + row * 0.4F;
                float spin = Canvas.hash(99 + row, i) * Mth.TWO_PI + time * (i % 2 == 0 ? 1 : -1);
                float shade = 0.82F + 0.18F * Canvas.hash(101 + row, i) + row * 0.03F;
                Vec3 sa = side.scale(Mth.cos(spin) * size).add(up.scale(Mth.sin(spin) * size));
                Vec3 sb = side.scale(-Mth.sin(spin) * size).add(up.scale(Mth.cos(spin) * size));
                float rr = 0.52F * shade, gg = 0.44F * shade, bb = 0.38F * shade;
                sprite(smoke, m, eye, at.subtract(sa).subtract(sb), at.add(sa).subtract(sb), at.add(sa).add(sb), at.subtract(sa).add(sb), rr, gg, bb, 0.92F);
            }
        buffers.endBatch();
    }

    private static void quad(com.mojang.blaze3d.vertex.VertexConsumer out, org.joml.Matrix4f m, Vec3 eye, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                             float r, float g, float bl, float alpha) {
        for (Vec3 v : new Vec3[] {a, b, c, d})
            out.addVertex(m, (float) (v.x - eye.x), (float) (v.y - eye.y), (float) (v.z - eye.z)).setColor(r, g, bl, alpha);
    }

    private static void sprite(com.mojang.blaze3d.vertex.VertexConsumer out, org.joml.Matrix4f m, Vec3 eye, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                               float r, float g, float bl, float alpha) {
        Vec3[] corners = {a, b, c, d};
        float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (int i = 0; i < 4; i++) {
            Vec3 v = corners[i];
            out.addVertex(m, (float) (v.x - eye.x), (float) (v.y - eye.y), (float) (v.z - eye.z)).setColor(r, g, bl, alpha)
                    .setUv(uv[i][0], uv[i][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT)
                    .setNormal(0, 1, 0);
        }
    }

    private static void place(StoryActorEntity a, Vec3 at, Vec3 look, StoryActorEntity.Pose pose, float c) {
        Vec3 aim = look.subtract(at);
        float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        a.setPos(at.x, at.y, at.z);
        a.xo = a.xOld = at.x; a.yo = a.yOld = at.y; a.zo = a.zOld = at.z;
        a.setYRot(yaw); a.yRotO = yaw;
        a.setYBodyRot(yaw); a.yBodyRotO = yaw;
        a.setYHeadRot(yaw); a.yHeadRotO = yaw;
        a.setXRot(0); a.xRotO = 0;
        a.tickCount = (int) c;
        if (a.pose() != pose) a.pose(pose);
    }

    static void draw(net.minecraft.world.entity.Entity a, Vec3 cam, float partial, PoseStack pose, MultiBufferSource buffers, ClientLevel level) {
        if (a.position().distanceToSqr(cam) > 200 * 200) return;
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(a.position().add(0, 1, 0)));
        Minecraft.getInstance().getEntityRenderDispatcher().render(a, a.getX() - cam.x, a.getY() - cam.y, a.getZ() - cam.z, a.getYRot(),
                partial, pose, buffers, light);
    }

    /** How far through coming apart someone is, 0 (whole) to 1 (gone): from the moment the front reaches them. */
    static float burned(Finale f, Vec3 at, float c) {
        float past = f.past(at, c);
        if (past < 0) return 0;
        // In slowed time the front takes a while to pass through someone.
        return Mth.clamp(past / Finale.BURN, 0, 1);
    }

    /** One of the street's people, on their feet and striding over what they've covered: whole, or coming apart in the front. */
    private static void person(com.jayptucker.heroesevolved.story.actor.CivilianEntity v, Vec3 at, float yaw, double covered, float amount, Finale f, float c, Vec3 cam, float partial,
                               PoseStack pose, MultiBufferSource buffers, ClientLevel level, int seed) {
        float k = burned(f, at, c);
        if (k >= 1) return;
        at = grounded(level, at);
        stride(v, covered, amount, partial);
        v.setPos(at.x, at.y, at.z);
        v.xo = v.xOld = at.x; v.yo = v.yOld = at.y; v.zo = v.zOld = at.z;
        v.setYRot(yaw); v.yRotO = yaw; v.yBodyRot = v.yBodyRotO = yaw; v.yHeadRot = v.yHeadRotO = yaw;
        v.tickCount = (int) c;
        if (k <= 0) { draw(v, cam, partial, pose, buffers, level); return; }
        dissolve(v, at, yaw, k, f, cam, pose, buffers, level, seed);
    }

    /**
     * Coming apart in the light: the body breaks at its joints (head, body, arms, legs), each piece charring black with a
     * glowing edge and carried off the way the blast is going, shrinking and fading as it goes; ash and embers come off
     * them (on the canvas, {@link #drawLive}).
     */
    private static void dissolve(com.jayptucker.heroesevolved.story.actor.CivilianEntity v, Vec3 at, float yaw, float k, Finale f, Vec3 cam,
                                 PoseStack pose, MultiBufferSource buffers, ClientLevel level, int seed) {
        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(v);
        if (!(renderer instanceof LivingEntityRenderer<?, ?> living) || !(living.getModel() instanceof net.minecraft.client.model.PlayerModel<?> raw)) return;
        @SuppressWarnings("unchecked") var model = (net.minecraft.client.model.PlayerModel<com.jayptucker.heroesevolved.story.actor.CivilianEntity>) raw;
        model.young = false;
        model.setupAnim(v, 0, 0, v.tickCount, 0, 0);
        Vec3 wind = at.subtract(LastDayFinale.mouth(f.entry()).add(0, 0, -260)).multiply(1, 0, 1).normalize();
        // Each piece with its outer layer (hair, jacket, sleeve, trouser leg) on it.
        ModelPart[][] parts = {{model.head, model.hat}, {model.rightArm, model.rightSleeve}, {model.body, model.jacket},
                {model.leftArm, model.leftSleeve}, {model.rightLeg, model.rightPants}, {model.leftLeg, model.leftPants}};
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(at.add(0, 1, 0)));
        float scale = 0.9375F * v.getScale();
        var buffer = buffers.getBuffer(RenderType.entityTranslucent(com.jayptucker.heroesevolved.entity.client.CivilianRenderer.skin(v.look())));
        for (int i = 0; i < parts.length; i++) {
            ModelPart[] part = parts[i];
            float own = Mth.clamp((k - i * 0.08F) / 0.6F, 0, 1);
            if (own >= 1) continue;
            float hash = Canvas.hash(31 + seed, i);
            Vec3 drift = wind.scale(own * own * (3 + 3 * hash)).add(0, own * (0.6 + hash), 0);
            pose.pushPose();
            pose.translate(at.x + drift.x - cam.x, at.y + drift.y - cam.y, at.z + drift.z - cam.z);
            pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
            pose.mulPose(Axis.of(new org.joml.Vector3f(hash - .5F, 1, Canvas.hash(37 + seed, i) - .5F).normalize()).rotation(own * 2.2F));
            float shrink = 1 - own * 0.65F;
            pose.scale(-scale * shrink, -scale * shrink, scale * shrink);
            pose.translate(0, -1.501, 0);
            // Charring: the colour goes to black, and the whole of it fades as it blows away.
            float burn = Mth.clamp(own * 1.8F, 0, 1);
            int r = (int) Mth.lerp(burn, 255, 46), g = (int) Mth.lerp(burn, 255, 38), b = (int) Mth.lerp(burn, 255, 34);
            int a = (int) (255 * (1 - Mth.clamp((own - 0.45F) / 0.55F, 0, 1)));
            for (ModelPart piece : part) piece.render(pose, buffer, light, OverlayTexture.NO_OVERLAY, a << 24 | r << 16 | g << 8 | b);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------
    // Drawn on the canvas: time held round Peter, the breach, ash and embers, the shockwave
    // ------------------------------------------------------------------

    static void drawLive(Canvas c) {
        float t = drawn(c.partial());
        if (t < 0) return;
        Finale f = finale();
        WakeStage.drawLive(c);
        // Held still, nothing turns but what the film's own tick turns (and that runs back as time spins).
        float time = t;
        // Both mouths of the breach, shutting as time comes back.
        float open = f.open(t);
        if (open > 0.001F) {
            com.jayptucker.heroesevolved.client.effects.setpiece.VibeArt.scriptedBreach(c, LastDayFinale.mouth(f.entry()), new Vec3(0, 0, 1),
                    LastDayFinale.BREACH_W, LastDayFinale.BREACH_H, open, 1, time);
            com.jayptucker.heroesevolved.client.effects.setpiece.VibeArt.scriptedBreach(c, LastDayFinale.mouth(f.exit()), new Vec3(0, 0, 1),
                    LastDayFinale.BREACH_W, LastDayFinale.BREACH_H, open, 1, time);
        }
        // Time held round Peter: slow rings about him, dust hanging still in the air, the front's edge pressing on it.
        float slowed = f.slowed(t);
        Vec3 p = f.peter(t).add(0, 1.0, 0);
        if (slowed > 0.01F && c.glow()) {
            for (int i = 0; i < 4; i++) {
                float r = 2.2F + i * 0.9F + 0.15F * Mth.sin(time * 0.05F + i);
                float spin = time * (0.004F + i * 0.002F) * (i % 2 == 0 ? 1 : -1);
                Vec3 axis = new Vec3(Mth.sin(spin + i), 1.6F + i * 0.3F, Mth.cos(spin * 0.7F + i)).normalize();
                c.ring(p, axis, r, 0.035F, spin, spin + Mth.PI * (1.1F + 0.2F * i), SLOW, 0.32F * slowed);
            }
            c.glow(p, 1.6F, SLOW_CORE, 0.12F * slowed);
            // The bubble's skin where the blast's edge leans on it, bright with strain.
            double near = com.jayptucker.heroesevolved.time.intro.IntroBlast.distance(p.x, p.z) - f.edge(t);
            float pushing = Mth.clamp((9 - (float) near) / 4, 0, 1);
            if (pushing > 0) {
                Vec3 toTed = com.jayptucker.heroesevolved.time.intro.IntroBlast.CENTER.subtract(p).multiply(1, 0, 1).normalize();
                Vec3 skin = p.add(toTed.scale(Math.max(1.2, near - 0.3)));
                c.ring(skin, toTed.scale(-1), 4.5F, 0.12F, 0, Mth.TWO_PI, SLOW_CORE, 0.45F * pushing * slowed);
            }
            for (int i = 0; i < 24; i++) {
                Vec3 mote = p.add((Canvas.hash(71, i) - .5) * 9, (Canvas.hash(73, i) - .3) * 5, (Canvas.hash(79, i) - .5) * 9);
                c.glow(mote, 0.05F + 0.04F * Canvas.hash(83, i), DUST, 0.6F * slowed);
            }
        }
        // The stab: a gleam where the blade comes out of him, the breach behind.
        if (t >= Finale.THRUST && t < Finale.THRUST + 10 && c.glow()) {
            float k = 1 - (t - Finale.THRUST) / 10;
            c.glow(wound != null ? wound : f.peter(t).add(0, 1.0, 0), 0.9F * k, WHITE, 0.7F * k);
        }
        // Sylar out of nowhere: dark smoke unrolling round him.
        float shows = t - Finale.APPEARS;
        if (shows >= 0 && shows < 40 && c.soft()) {
            Vec3 s = f.sylar(Finale.APPEARS);
            if (s != null) for (int i = 0; i < 6; i++) {
                float r = 0.5F + shows * 0.04F + i * 0.15F;
                c.cloud(s.add((Canvas.hash(5, i) - .5) * 1.6, 0.4 + Canvas.hash(7, i) * 1.6, (Canvas.hash(9, i) - .5) * 1.6), r, r * .8F, r,
                        i, shows * 0.02F, 0.6F * (1 - shows / 40), Shades.smoke(c, Canvas.rgb(0x1A1012), 0));
            }
        }
        // Everyone the front takes: embers along the burning edge and ash blowing away.
        ash(c, f, f.runner(t), t, 0);
        ash(c, f, Finale.PAIR_AT, t, 1);
        ash(c, f, Finale.PAIR_B, t, 2);
    }

    /** Ash and embers off someone coming apart in the front. */
    private static void ash(Canvas c, Finale f, Vec3 at, float t, int seed) {
        float k = burned(f, at, t);
        if (k <= 0 || k >= 1.2F) return;
        Vec3 wind = at.subtract(LastDayFinale.mouth(f.entry()).add(0, 0, -260)).multiply(1, 0, 1).normalize();
        for (int i = 0; i < 10; i++) {
            float h = Canvas.hash(41 + seed, i), along = Mth.clamp(k * 1.4F - h * 0.4F, 0, 1);
            Vec3 bit = at.add(0, 0.3 + h * 1.5, 0).add(wind.scale(along * (2 + 4 * h))).add(0, along * h, 0);
            if (c.glow() && along < 0.7F) c.glow(bit, 0.08F + 0.06F * h, EMBER, 0.9F * (1 - along));
            if (c.soft() && along > 0.1F) c.cloud(bit, 0.2F + along * 0.5F, 0.15F + along * 0.3F, 0.2F + along * 0.5F, i, t * 0.01F,
                    0.5F * (1 - along), Shades.smoke(c, ASH, 0));
        }
        if (c.glow() && k < 0.9F) c.glow(at.add(0, 1, 0), 0.9F, HEAT, 0.5F * (1 - k));
    }
}
