package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.Gloom;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyBlade;
import com.jayptucker.heroesevolved.guynorman.GuyEntity;
import com.jayptucker.heroesevolved.guynorman.GuyGeometry;
import com.jayptucker.heroesevolved.guynorman.GuyMotion;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.NightPayload;
import com.jayptucker.heroesevolved.reborn.NightGeometry;
import com.jayptucker.heroesevolved.reborn.NightGeometry.Doing;
import com.jayptucker.heroesevolved.reborn.NightGeometry.In;
import com.jayptucker.heroesevolved.reborn.NightGeometry.Six;
import com.jayptucker.heroesevolved.reborn.NightGeometry.Stage;
import com.jayptucker.heroesevolved.reborn.Supper;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The two films of the night Guynorman comes to town, on the screens of whoever is in the street ({@code reborn/NightCall}): the lens, himself,
 * the door between him and it, and what is heard. All of it is on {@link NightGeometry}'s beats.
 * <p>
 * Both are told by the lamps of one street. In the first the dark closes in from both its ends on one of them, over a door, with nobody under
 * any; and the lens with it, until that light is all there is, and something comes into it and knocks, politely. In the second he goes home
 * down the same street with the lens before him, and the lamps come on as he goes by them, with somebody under each: until he is gone, and the
 * last of them is as empty as they all were.
 * <p>
 * The Guynorman in them is this screen's own, and so is the door: the server has neither.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class NightFilm {
    /** Swapped without a word to whatever is beside it. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE | Block.UPDATE_KNOWN_SHAPE;
    private static final int HIS_ID = -73_031;

    private static @Nullable NightPayload told;
    private static @Nullable Stage stage;
    private static @Nullable ClientLevel where;
    private static @Nullable GuyEntity him;
    /** The door's two halves, while the one in the world is out of the way of the one that is drawn. */
    private static BlockState @Nullable [] aside;
    /** Where on this green the two of them can be seen from, as it strikes; and him laying it down. */
    private static @Nullable Vec3 past, lays;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return in() ? In.END : Six.END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) {
            if (in()) return Math.max(1 - Mth.clamp((t - 4) / 16, 0, 1), Mth.clamp((t - In.FALLS - 4) / 3, 0, 1));
            return Math.max(1 - Mth.clamp(t / 3, 0, 1), Mth.clamp((t - Six.BLACK) / 3, 0, 1));
        }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) { if (stage != null) if (in()) knocks(at); else six(at); }
        @Override public boolean hides(Entity e, float t) { return stage != null && e != him && out(e, t); }
        @Override public void stage(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
            if (stage == null || where == null) return;
            // (A shader pack draws the world its own way, and later: there the dark goes over all of it.)
            if (!IrisLink.shadersOn()) { buffers.endBatch(); dark(t); }
            door(cam, t, pose, buffers);
        }
        @Override public void grade(GuiGraphics g, float t) { if (stage != null && IrisLink.shadersOn()) { g.flush(); dark(t); } }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) {
            if (stage == null) return null;
            if (in()) return stage.house(1, 0, 2.6);
            if (t >= Six.LAST + 6) return stage.under(stage.last()).add(0, 1, 0);
            Where he = he(t);
            return he == null ? null : he.at.add(0, 3.4, 0);
        }
        @Override public @Nullable Vec3 placed(Player who) {
            int i = told == null || stage == null ? -1 : told.people().indexOf(who.getId());
            if (i < 0 || !in() && i > 0) return null;
            double[] on = NightGeometry.porch(i);
            return Supper.ground(where, in() ? stage.peters(on[0], on[1], .1) : stage.green(NightGeometry.RINGS, 0, .1));
        }
        @Override public @Nullable Vec3 stands(Player who, int t) { return in() || t < Six.STREET ? FilmBodies.spot(who) : null; }
    };

    private NightFilm() {}

    /** The server's word. */
    public static void told(NightPayload p) {
        stop();
        Minecraft mc = Minecraft.getInstance();
        if (p.film() == NightPayload.NONE || mc.level == null) return;
        told = p;
        stage = p.stage().orElseThrow();
        where = mc.level;
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    static void stop() { back(); gone(); MomentFilm.stop(REEL); told = null; stage = null; where = null; past = lays = null; }

    private static boolean here() { return where != null && Minecraft.getInstance().level == where; }
    private static boolean in() { return told != null && told.film() == NightPayload.IN; }

    /** Ticks into the film on this screen, or -1. */
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }
    /** Where it plays, for the drawing of the lamps in it; null while neither of them is on. */
    public static @Nullable Stage shows(float partial) { return here() && t(partial) >= 0 ? stage : null; }
    /** Whether {@code who} is only a shape yet: he comes down the street with the light behind him, and nobody sees more of him than that. */
    public static boolean unlit(GuyEntity who) { return who == him && in() && t(0) < In.HAND; }
    /** Whether it is the first of the two. */
    public static boolean first() { return in(); }

    /** They were got out of bed: nothing in their hands. Null for anybody else. */
    static @Nullable ItemStack holds(LivingEntity who) { return told != null && here() && playing() && told.people().contains(who.getId()) ? ItemStack.EMPTY : null; }

    /** Whether {@code e}, who is there, isn't in the picture. */
    private static boolean out(Entity e, float t) {
        if (!(e instanceof LivingEntity)) return false;
        boolean ours = e instanceof Player || e instanceof StoryActorEntity;
        // There is nobody in the street, or in that hall; and nothing walks into any of it.
        if (in()) return !ours || t < In.PORCH;
        if (t < Six.STREET) return !ours || t >= Six.DOOR;
        for (int i = 0; i < stage.street().lamps().size(); i++) {
            Vec3 under = stage.under(i);
            if (Math.hypot(e.getX() - under.x, e.getZ() - under.z) < 6) return t < stage.comes(i) - 1;
        }
        return true;
    }

    // ------------------------------------------------------------------ him

    /** Where he is, which way he looks, what he does, and how far he has walked. */
    private record Where(Vec3 at, float yaw, Doing doing, double walked, double pace) {}

    private static float yaw(Vec3 way) { return (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG); }
    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }

    /** Him at {@code t}, or null while he isn't in it. */
    private static @Nullable Where he(float t) {
        if (stage == null || where == null) return null;
        Vec3 toDoor = Vec3.atLowerCornerOf(stage.out().getOpposite().getNormal());
        if (in()) {
            if (t < In.ENTERS) return null;
            // Out of the dark up the street, and up to that door.
            if (t < In.KNOCKING) {
                double off = Math.max(0, In.COMES_FROM - (t - In.ENTERS) * In.COMES), by = Mth.clamp(off / 5, 0, 1);
                Vec3 from = Supper.ground(where, stage.house(GuyGeometry.DOORSTEP + 1.6 * by, off, .1));
                return new Where(from, yaw(stage.street().way().scale(-1).scale(by).add(toDoor.scale(1 - by))), new Doing(GuyAct.STAND, 0), In.COMES_FROM - off, off > 0 ? 1 : 0);
            }
            float s = In.shows(t), round = k(s, In.HEARD + 14, In.LOOKS), at = yaw(toDoor);
            // (Round over his right shoulder: the other way the arm would go through the house.)
            // (A little to the side its hinges are on, while he looks in there: he looks past the edge of it.)
            double aside = -.17 * Math.signum(knob().dot(stage.street().way())) * k(s, In.BENDS - 4, In.BENDS + 10) * (1 - k(s, In.HEARD, In.HEARD + 14));
            Vec3 on = Supper.ground(where, stage.house(GuyGeometry.DOORSTEP + (4.6 - GuyGeometry.DOORSTEP) * round, aside, .1));
            float to = yaw(stage.peters(1, 0, 0).subtract(on));
            return new Where(on, at + Mth.positiveModulo(to - at, 360) * round, NightGeometry.in(t), 0, 0);
        }
        if (t < Six.DOOR) {
            Vec3 on = Supper.ground(where, stage.green(NightGeometry.HIS, 0, .1));
            return new Where(on, yaw(stage.green(NightGeometry.RINGS, 0, 0).subtract(on).multiply(1, 0, 1)), NightGeometry.six(t), 0, 0);
        }
        if (t < Six.STREET) return new Where(Supper.ground(where, stage.house(GuyGeometry.DOORSTEP + 1.1 * (1 - k(t, Six.STANDS - 6, Six.STANDS + 24)), 0, .1)), yaw(toDoor), NightGeometry.six(t), 0, 0);
        double down = Six.down(t);
        return down < Six.STOPS - 8 ? null : new Where(stage.street().at(down, 1.3 - 1.7 * Mth.clamp((Six.STOPS + 13 - down) / 10, 0, 1), 0), yaw(stage.street().way().scale(-1)), new Doing(GuyAct.STAND, 0), NightGeometry.Six.FROM - down, 1);
    }

    /** The middle of one of his bones at {@code t}. */
    private static Vec3 bone(float t, GuyRig.Bone bone) {
        Where w = he(t);
        if (w == null) return stage.house(1, 0, 2);
        return GuyRig.world(w.at, w.yaw, GuyRig.bones(GuyMotion.pose(new GuyMotion.Show(w.doing.act(), w.doing.age(), GuyGeometry.SIZES[0], GuyGeometry.SIZES[0], 1, 0, GuyBlade.TIME, null, w.walked, w.pace, t))), bone, 0, 0, 0);
    }

    private static void gone() {
        if (him != null && him.level() instanceof ClientLevel level) level.removeEntity(HIS_ID, Entity.RemovalReason.DISCARDED);
        him = null;
    }

    /** Before each frame: he is where he is at that moment of it, and the door in the world is out of the way. */
    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) {
        if (told == null) return;
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        Where w = t < 0 ? null : he(t);
        if (w == null) gone();
        else {
            if (him == null || him.level() != where || him.isRemoved()) {
                him = new GuyEntity(ModEntities.GUYNORMAN.get(), where);
                him.setId(HIS_ID);
                where.addEntity(him);
            }
            him.played = new GuyEntity.Played(w.doing.act(), w.doing.age(), w.walked, w.pace);
            FilmBodies.put(him, w.at, w.at);
            him.face(w.yaw);
            him.yRotO = him.yBodyRotO = him.yHeadRotO = w.yaw;
            him.setDeltaMovement(Vec3.ZERO);
        }
        if (in() && t >= In.HAND - 8 && t < In.LAMP) aside(); else back();
    }

    // ------------------------------------------------------------------ the door

    private static void aside() {
        if (aside != null || stage == null || where == null) return;
        BlockPos low = stage.door(), high = low.above();
        if (!(where.getBlockState(low).getBlock() instanceof DoorBlock) || !(where.getBlockState(high).getBlock() instanceof DoorBlock)) return;
        aside = new BlockState[] {where.getBlockState(low), where.getBlockState(high)};
        where.setBlock(high, Blocks.AIR.defaultBlockState(), QUIET);
        where.setBlock(low, Blocks.AIR.defaultBlockState(), QUIET);
    }
    /** (Before he breaks it: whatever the server says of it afterwards stays.) */
    private static void back() {
        if (aside == null || stage == null || where == null) { aside = null; return; }
        BlockPos low = stage.door(), high = low.above();
        if (where.getBlockState(low).isAir()) where.setBlock(low, aside[0], QUIET);
        if (where.getBlockState(high).isAir()) where.setBlock(high, aside[1], QUIET);
        aside = null;
    }

    /** The way along that door from its hinges to its knob. */
    private static Vec3 knob() {
        BlockState wood = stage.wood();
        if (!(wood.getBlock() instanceof DoorBlock)) return stage.street().way();
        return Vec3.atLowerCornerOf((wood.getValue(DoorBlock.HINGE) == DoorHingeSide.LEFT ? wood.getValue(DoorBlock.FACING).getClockWise() : wood.getValue(DoorBlock.FACING).getCounterClockWise()).getNormal());
    }

    /** That door, on its hinges and as far open as it is; or off them, on its way from the ground back into its frame. */
    private static void door(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        BlockState wood = stage.wood();
        if (!(wood.getBlock() instanceof DoorBlock) || in() ? aside == null : t < Six.DOOR || t >= Six.STREET) return;
        BlockPos at = stage.door();
        Vec3 out = Vec3.atLowerCornerOf(stage.out().getNormal()), knob = knob();
        double edge = .5 - 1.5 / 16;
        pose.pushPose();
        pose.translate(at.getX() + .5 - cam.x, at.getY() - cam.y, at.getZ() + .5 - cam.z);
        if (in()) {
            Vec3 hinge = out.scale(edge).subtract(knob.scale(edge));
            // Into the house, whichever side it hangs on.
            double sign = Math.signum(knob.x * out.z - knob.z * out.x);
            pose.translate(hinge.x, 0, hinge.z);
            pose.mulPose(Axis.YP.rotationDegrees((float) (sign * In.ajar(In.shows(t)))));
            pose.translate(-hinge.x, 0, -hinge.z);
        } else {
            // Its foot is on the sill already: up it comes, and the last of it is a shove.
            float up = k(t, Six.MENDS + 2, Six.STANDS), shaken = 0;
            for (int i = 0; i < 2; i++) { float since = t - Six.knock(i); if (since >= 0 && since < 8) shaken = 2.2F * (float) (Math.exp(-since * .5) * Math.cos(since * 2.4)); }
            Vec3 foot = out.scale(.5), axis = new Vec3(0, 1, 0).cross(out);
            pose.translate(foot.x, 0, foot.z);
            pose.mulPose(new org.joml.Quaternionf().rotationAxis((float) Math.toRadians(86 * (1 - up) + shaken), (float) axis.x, 0, (float) axis.z));
            pose.translate(-foot.x, 0, -foot.z);
        }
        pose.translate(-.5, 0, -.5);
        // (All of it in one light: lit as a block, the edge that lies against the wall is as black as the inside of the wall.)
        int light = LevelRenderer.getLightColor(where, at);
        for (int half = 0; half < 2; half++) {
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(wood.setValue(DoorBlock.HALF, half == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.translate(0, 1, 0);
        }
        pose.popPose();
        buffers.endBatch();
    }

    // ------------------------------------------------------------------ the lens

    /** Down the whole of it, and closer and closer on the light over that door. */
    private static Vec3[] street(float t) {
        Vec3 from = stage.street().at(NightGeometry.LENS, 0, NightGeometry.LENS_UP), far = stage.street().at(70, 0, 3), light = stage.street().at(stage.down(stage.left()) + 1, stage.street().right(stage.house(2.6, 0, 0)) * .75, 3);
        return new Vec3[] {from, far.lerp(light, k(t, 20, In.DARKENED))};
    }
    /** From inside that house, down the length of its hall at its front door. */
    private static Vec3[] hall(float in) { return new Vec3[] {stage.house(-5.2 + .8 * in, 0, 1.72), stage.house(0, 0, 1.62)}; }

    private static Vec3 @Nullable [] lens(float t) {
        if (told == null || stage == null || where == null) return null;
        return in() ? knocks(In.shows(t)) : six(t);
    }
    private static Vec3[] knocks(float t) {
        if (t < In.HAND) return street(t);
        // The scarf, and the hand in it, and how carefully it does it.
        if (t < In.INSIDE) {
            Vec3 hand = bone(In.knock(0), GuyRig.Bone.HAND_L);
            float in = k(t, In.HAND, In.INSIDE);
            return new Vec3[] {hand.add(stage.street().way().scale(-2.7 + .4 * in)).add(Vec3.atLowerCornerOf(stage.out().getNormal()).scale(.5)).add(0, .1, 0), hand.add(0, .12, 0)};
        }
        if (t < In.PORCH) return hall(k(t, In.INSIDE, In.PORCH));
        // Whoever stands in front of Peter's, from where they are looking.
        double way = Math.signum(stage.street().down(stage.house(0, 0, 0)) - stage.street().down(stage.peters(0, 0, 0)));
        if (t < In.ACROSS) { float in = k(t, In.PORCH, In.ACROSS); return new Vec3[] {stage.peters(5.9 - .5 * in, way * (3.3 - .4 * in), 1.75), stage.peters(1.9, way * .25, 1.5)}; }
        // What they see, from between their heads.
        if (t < In.FACE) { float in = k(t, In.ACROSS, In.FACE); return new Vec3[] {stage.peters(.85 + .2 * in, way * (-.71 + .2 * in), 2.12), stage.house(2.2, 0, 2.2)}; }
        double[] on = NightGeometry.PETERS;
        if (t < In.HEARD) { float in = k(t, In.FACE, In.HEARD); return new Vec3[] {stage.peters(on[0] + 1.25 - .2 * in, on[1] + way * (.95 - .15 * in), 1.7), stage.peters(on[0], on[1], 1.6)}; }
        // Up at him from the road, and nearer each time he says it.
        Vec3 over = stage.peters(1, 0, 0).subtract(stage.house(4.6, 0, 0)).multiply(1, 0, 1).normalize();
        float in = k(t, In.HEARD, In.SUPPER.at()), said = Mth.clamp((t - In.SUPPER.at()) / 40F, 0, 1);
        double far = 8.6 - .8 * in - 2.4 * said;
        return new Vec3[] {Supper.ground(where, stage.house(4.6, 0, .1).add(over.scale(far))).add(0, .55 + .25 * said, 0), stage.house(4.2, 0, 2.7 + .5 * in)};
    }
    private static Vec3[] six(float t) {
        // Up at him past whoever has rung it, with the arm over them.
        if (t < Six.FACE) {
            Vec3 on = green(5, .6, 2.65);
            if (past == null) past = clear(on, green(1, -2.4, .7), green(1, 2.6, .7), green(2.2, -2.2, .8), green(2.4, 2.4, .8));
            return new Vec3[] {past.lerp(on, .05 * k(t, 0, Six.FACE)), on};
        }
        // His face, from where the arm is that it looks up at.
        if (t < Six.LAYS) {
            Where w = he(t);
            Vec3 head = bone(GuyMotion.LOOKS_AT_IT + 20, GuyRig.Bone.HEAD);
            float in = k(t, Six.FACE, Six.LAYS);
            return new Vec3[] {head.add(GuyGeometry.ahead(Vec3.ZERO, w == null ? 0 : w.yaw, 2.7 - .35 * in, 1.15)).add(0, .85, 0), head.add(0, .22, 0)};
        }
        // He puts it down beside them, and nobody is under it: from where neither of them is in front of the other.
        if (t < Six.DOOR) {
            Vec3 on = green(NightGeometry.RINGS + 1.1, .7, 1.75 - .3 * k(t, Six.LAYS, Six.DOOR));
            if (lays == null) lays = clear(on, green(.1, 4.3, 1.7), green(-.8, 3.5, 1.9), green(.9, 5, 1.7), green(NightGeometry.RINGS + .1, -5.2, 1.5), green(NightGeometry.RINGS + .1, 5.4, 1.6));
            return new Vec3[] {lays.lerp(on, .08 * k(t, Six.LAYS, Six.DOOR)), on};
        }
        if (t < Six.STREET) return hall(.2F);
        // Before him down the road, and aside for him; and then in to what isn't there.
        double at = Six.lens(t), over = Mth.clamp((Six.STOPS + 9 - at) / 7, 0, 1), aside = -.9 + 3.2 * over;
        float last = k(t, Six.LAST - 10, Six.LAST + 26), nears = k(t, Six.LAST - 10, Six.BLACK);
        Vec3 from = stage.street().at(at + 1.6 * nears, aside - .9 * nears, 1.95), on = stage.street().at(at + 10, .5 - 1.3 * over, 2.35), empty = stage.under(stage.last());
        return new Vec3[] {from, on.lerp(from.add(empty.add(0, .55, 0).subtract(from).normalize().scale(on.distanceTo(from))), .62 * last)};
    }

    /** On that green, so high over the ground where they stand: the bell hangs well over it. */
    private static Vec3 green(double off, double along, double up) {
        Vec3 at = stage.green(off, along, 0);
        return new Vec3(at.x, Supper.ground(where, stage.green(NightGeometry.RINGS, 0, .1)).y + up, at.z);
    }
    /** The first of {@code from} that sees {@code on}: trees and posts stand differently on every green. */
    private static Vec3 clear(Vec3 on, Vec3... from) {
        for (Vec3 at : from) {
            Vec3 way = on.subtract(at).normalize(), side = way.cross(new Vec3(0, 1, 0)).normalize().scale(.6);
            boolean open = true;
            for (Vec3 off : new Vec3[] {Vec3.ZERO, side, side.scale(-1), new Vec3(0, .5, 0), new Vec3(0, -.8, 0)})
                open &= where.clip(new ClipContext(at.add(off.scale(.3)), on.add(off), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
            if (open) return at;
        }
        return from[0];
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t >= 0 && stage != null) event.setFOV(high(t));
    }
    /** How high the picture is at {@code t}, in degrees. */
    private static float high(float t) {
        if (!in()) return t < Six.FACE ? 72 : t < Six.LAYS ? 44 : t < Six.DOOR ? 62 : t < Six.STREET ? 46 : 48;
        float s = In.shows(t);
        return s < In.HAND ? Mth.lerp(k(s, 14, In.DARKENED + 6), NightGeometry.LONG, NightGeometry.NARROW)
                : s < In.INSIDE ? 40 : s < In.PORCH ? 46 : s < In.ACROSS ? 44 : s < In.FACE ? 40 : s < In.HEARD ? 40 : 52;
    }

    // ------------------------------------------------------------------ the dark

    /**
     * It is three in the morning, whatever burns behind these windows: the picture is dark but for where the light of it is ({@code about}).
     * In that hall all there is comes in at the door; and in the road, once the last lamp has gone, what is in his arm.
     */
    private static void dark(float t) {
        float s = in() ? In.shows(t) : t, near = .06F, far = .45F, pool = .9F;
        Vec3[] lens = lens(t);
        if (lens == null) return;
        Vec3 about = lens[1];
        if (in() ? s >= In.INSIDE && s < In.PORCH : t >= Six.DOOR && t < Six.STREET) { about = stage.house(0, 0, 1.4); near = .12F; far = .9F; pool = .75F; }
        else if (in() && s < In.HAND) { near = Mth.lerp(k(s, 10, In.DARKENED), .3F, .1F); far = Mth.lerp(k(s, 10, In.DARKENED), .42F, .78F); pool = 1; }
        else if (in() && t >= In.LAMP) { float gone = Mth.clamp((t - In.LAMP) / 2, 0, 1); about = stage.house(4.6, 0, 4); near = Mth.lerp(gone, .06F, .3F); far = Mth.lerp(gone, .45F, .86F); pool = .8F; }
        else if (!in() && t >= Six.STREET) {
            // It is lighter with every lamp; and then there is only the last.
            float light = k(t, Six.STREET, Six.GONE), last = k(t, Six.LAST - 10, Six.LAST + 26);
            near = Mth.lerp(light, .2F, .1F) * (1 - last);
            far = Mth.lerp(last, Mth.lerp(light, .5F, .28F), .62F);
            pool = .75F;
            if (last > 0) about = lens[1].lerp(stage.under(stage.last()).add(0, .8, 0), last);
        }
        var window = Minecraft.getInstance().getWindow();
        float wide = window.getWidth() / (float) Math.max(1, window.getHeight()), high = (float) Math.tan(Math.toRadians(high(t) / 2));
        Vec3 way = lens[1].subtract(lens[0]).normalize(), right = way.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(way), light = about.subtract(lens[0]);
        double deep = Math.max(.1, light.dot(way));
        Gloom.draw((float) (light.dot(right) / deep / high / wide), (float) (light.dot(up) / deep / high), wide, pool, near, far);
    }

    // ------------------------------------------------------------------ what is heard

    private static void lamp(boolean on, float near) {
        MomentFilm.play(SoundEvents.LEVER_CLICK, .35F + .55F * near, on ? .9F : .5F);
        if (!on) MomentFilm.play(SoundEvents.BEACON_DEACTIVATE, .1F + .22F * near, 1.7F);
    }
    /** How near the lens the {@code i}th lamp is, 0 to 1. */
    private static float near(int i) { return (float) Mth.clamp(1 - (stage.down(i) - NightGeometry.LENS) / 90, 0, 1); }

    private static void knocks(int at) {
        int n = stage.street().lamps().size(), left = 0;
        for (int i = 0; i < n; i++) { if (stage.goes(i) == at) lamp(false, i == stage.left() ? .8F : near(i)); if (stage.goes(i) > at) left++; }
        // The hum of a street at night, and less of it with every lamp.
        if (at < In.HAND && at % 34 == 2) MomentFilm.play(SoundEvents.BEACON_AMBIENT, .3F * left / n, .55F);
        if (at > In.ENTERS && at < In.HAND && (at - In.ENTERS) % 11 == 6) MomentFilm.play(SoundEvents.RAVAGER_STEP, .16F + .012F * (at - In.ENTERS), .6F);
        for (int i = 0; i < 3; i++) if (at == In.knock(i)) MomentFilm.play(SoundEvents.WOOD_HIT, 1.1F, .72F);
        if (at == In.OPENS) MomentFilm.play(SoundEvents.WOODEN_DOOR_OPEN, .5F, .55F);
        if (at == In.BENDS + 4) MomentFilm.play(SoundEvents.RAVAGER_AMBIENT, .28F, .55F);
        if (at == In.HEARD + GuyGeometry.SHUTS) MomentFilm.play(SoundEvents.WOODEN_DOOR_CLOSE, .5F, .8F);
        if (at == In.HEARD + 22 || at == In.HEARD + 40 || at == In.HEARD + 56) MomentFilm.play(SoundEvents.RAVAGER_STEP, .8F, .6F);
        // One of his clocks, and it is stuck.
        for (int i = 0; i < In.TIMES; i++) if (at == In.again(i)) MomentFilm.play(SoundEvents.WOODEN_BUTTON_CLICK_ON, .95F, 1.2F);
        if (at == In.FALLS + 7) MomentFilm.play(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, .6F);
    }
    /** What each lamp sings as it comes on: up a scale, the one the music is in (reborn/NightScore); and the last of them doesn't end it. */
    private static final int[] SCALE = {0, 2, 4, 5, 7, 9, 11, 12, 14, 16};
    private static void six(int at) {
        if (at == 2) MomentFilm.play(SoundEvents.BELL_RESONATE, .6F, .8F);
        if (at == Six.DOWN - 3) { MomentFilm.play(SoundEvents.MUD_PLACE, .8F, .5F); MomentFilm.play(SoundEvents.WOOL_PLACE, .9F, .5F); }
        if (at == Six.MENDS + 3) MomentFilm.play(SoundEvents.WOODEN_TRAPDOOR_OPEN, .6F, .5F);
        if (at == Six.STANDS) MomentFilm.play(SoundEvents.WOODEN_DOOR_CLOSE, .9F, .75F);
        for (int i = 0; i < 2; i++) if (at == Six.knock(i)) MomentFilm.play(SoundEvents.WOOD_HIT, 1, .8F);
        if (at >= Six.STREET && at < Six.GONE && (at - Six.STREET) % 11 == 6) {
            float near = (float) Mth.clamp(1.1 - Math.abs(Six.down(at) - Six.lens(at)) / 26, 0, 1);
            MomentFilm.play(SoundEvents.RAVAGER_STEP, .12F + .8F * near * near, .6F);
        }
        int before = 0;
        for (int i = 0; i < stage.street().lamps().size(); i++) if (stage.comes(i) < at && i != stage.last()) before++;
        for (int i = 0; i < stage.street().lamps().size(); i++) if (stage.comes(i) == at) {
            lamp(true, near(i));
            boolean last = i == stage.last();
            MomentFilm.play(SoundEvents.NOTE_BLOCK_CHIME.value(), last ? .5F : .32F, (float) Math.pow(2, ((last ? 1 : SCALE[Math.min(before++, SCALE.length - 1)]) - 12) / 12F));
        }
        if (at == Six.LAST + 3) MomentFilm.play(SoundEvents.RESPAWN_ANCHOR_AMBIENT, .3F, .6F);
        for (int i = 0; i < 3; i++) if (at == Six.glass(i)) MomentFilm.play(SoundEvents.GLASS_HIT, .9F, .6F);
    }
}
