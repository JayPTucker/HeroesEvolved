package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.client.effects.Gloom;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.reborn.SupperGeometry;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.reborn.SupperGeometry.*;

/**
 * Who is at Guynorman's table on each of the nine evenings his clocks have kept ({@code reborn/SupperGeometry.EVENINGS}), and after
 * them: a Guynorman and a Lily that only this film has, and what is in front of them. Every place is in the lab's own drawing.
 * <p>
 * The first three have her in them: she tells him something and he laughs; they take a clock to pieces under the lamp; she has gone
 * to sleep over it and he puts her scarf round her. In the other six there is her bowl, her chair, and him, and then not him either.
 */
final class SupperEvenings {
    /** Where he has his feet: on his own chair; bent over the clock beside her; at her shoulder; where he sets her bowl down from; behind her chair. */
    private static final Vec3 SITS = new Vec3(7.5, 1, 26.45), BESIDE = new Vec3(9.05, FLOOR, 26.42), OVER_HER = new Vec3(10.95, FLOOR, 25.75), SERVES = new Vec3(10.3, FLOOR, 25.95), BEHIND = new Vec3(11.5, FLOOR, 24.55);
    /** What somebody looks at who is listening for the front door: the way in from the dome, which is behind the lens. */
    private static final Vec3 WAY_IN = new Vec3(9.6, 2.9, 19.2);
    private static final Vec3 HER_FACE = new Vec3(10.2, 2.55, 24.55), HIS_FACE = new Vec3(7.5, 2.65, 26.2), CLOCK = new Vec3(8.98, TOP + .03, 24.8);
    /** Hers, when it isn't him she is looking at: out into the room, where the lens can see her face; the pieces of the clock; and where it lies on her arms. */
    private static final Vec3 ROOM = new Vec3(8.3, 2.75, 22.7), PIECES = new Vec3(9.1, 2, 24.05), PILLOW = new Vec3(9.1, 2.2, 23.3);
    private static final BlockState LAMP = Blocks.LANTERN.defaultBlockState(), CANDLES = Blocks.WHITE_CANDLE.defaultBlockState();

    private static @Nullable ClientLevel of;
    private static StoryActorEntity he, she;

    private SupperEvenings() {}

    /** Whether {@code e} is one of the film's own. */
    static boolean own(Entity e) { return e == he || e == she; }
    static void forget() { of = null; he = she = null; }

    /** What is drawn with, for one frame. */
    private record Frame(PictureHouse.Spot lab, ClientLevel level, Vec3 cam, PoseStack pose, MultiBufferSource.BufferSource buffers, boolean lit) {}

    static void draw(PictureHouse.Spot lab, ClientLevel level, Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        if (of != level) {
            of = level;
            he = actor(level, Role.GUYNORMAN);
            she = actor(level, Role.LILY);
        }
        Frame f = new Frame(lab, level, cam, pose, buffers, t >= ALONE - 1);
        int now = remembered(t), going = going(t);
        if (now >= 0) evening(f, now, t - SupperGeometry.evening(now));
        else if (going >= 0) evening(f, goes(going), EVENINGS.get(goes(going)).kept());
        else if (f.lit) alone(f, t);
        else if (t >= SWEEP && t < STREET) flung(f, t);
        else return;
        buffers.endBatch();
    }

    private static StoryActorEntity actor(ClientLevel level, Role role) {
        StoryActorEntity a = new StoryActorEntity(ModEntities.STORY_ACTOR.get(), level);
        a.role(role);
        a.unnamed = true;
        return a;
    }

    // ------------------------------------------------------------------ the evenings

    private static void evening(Frame f, int i, float age) {
        // What always stands on his table, if it has been swept off it by now.
        for (int k = 0; k < STANDS.size(); k++) if (f.level.getBlockState(cell(f, STANDS.get(k))).isAir()) block(f, k == 0 ? CANDLES.setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true) : Blocks.FLOWER_POT.defaultBlockState(), Vec3.atLowerCornerOf(STANDS.get(k)), 0);
        switch (i) {
            case 0 -> {
                laid(f, true);
                item(f, Items.RABBIT_STEW, 7.5, 25.6, 200);
                item(f, Items.PUMPKIN_PIE, 8.3, 24.85, 40);
                // She tells it to the whole room, and looks to see whether he has got it yet. He has.
                boolean told = age >= 20;
                Vec3 out = HERS_TO_SIT.add(-3, 0, -1.5);
                if (told) body(f, she, Role.LILY, HERS_TO_SIT, out, age < 27 ? HIS_FACE : ROOM, Pose.LAUGHS, age - 20 + (age < 27 ? 0 : 1.7F));
                else body(f, she, Role.LILY, HERS_TO_SIT, out, age < 12 ? ROOM : HIS_FACE, Pose.TELLS, age + 4);
                body(f, he, null, SITS, new Vec3(8.4, 2, 23), HER_FACE, told ? Pose.LAUGHS : Pose.AT_TABLE, told ? age - 20 : age);
            }
            case 1 -> {
                block(f, LAMP, new Vec3(7.75, TOP, 24.0), 0);
                parts(f, true);
                body(f, she, Role.LILY, HERS_TO_SIT, HERS_TO_SIT.add(-3, 0, -.9), PIECES, Pose.PORES, age);
                body(f, he, null, BESIDE, CLOCK.add(.12, 0, 0), CLOCK, Pose.BENDS, age);
            }
            case 2 -> {
                block(f, LAMP, new Vec3(7.75, TOP, 24.0), 0);
                parts(f, false);
                // (It is off his arm and round her.)
                boolean round = age >= 22;
                body(f, she, round ? Role.LILY : Role.LILY_BARE, HERS_TO_SIT, HERS_TO_SIT.add(-3, 0, -1), PILLOW, Pose.DOZES, 40 + age);
                he.setItemSlot(EquipmentSlot.MAINHAND, round ? ItemStack.EMPTY : new ItemStack(ModItems.LILY_SCARF.get()));
                body(f, he, null, OVER_HER, HER_FACE.add(-.5, -.5, 0), HER_FACE.add(-.4, -.5, 0), age < 10 ? Pose.IDLE : Pose.REACH, age < 10 ? age : age - 10);
                he.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
            case 3 -> {
                laid(f, age >= 9);
                item(f, Items.RABBIT_STEW, 7.5, 25.6, 200);
                body(f, he, null, SERVES, new Vec3(9.3, 2, 24.8), age < 19 ? new Vec3(9.4, 2, 24.9) : WAY_IN, Pose.LAYS, age);
            }
            case 4 -> {
                laid(f, true);
                item(f, Items.RABBIT_STEW, 7.5, 25.6, 200);
                body(f, he, null, SITS, new Vec3(7.7, 2, 23), WAY_IN, Pose.AT_TABLE, age);
            }
            case 5 -> {
                laid(f, true);
                item(f, Items.RABBIT_STEW, 6.7, 25.3, 160);
                body(f, he, null, SITS, new Vec3(7.5, 2, 23), new Vec3(7.5, 2.4, 23), Pose.DOZES, 40 + age);
            }
            case 6 -> laid(f, true);
            case 7 -> {
                laid(f, true);
                body(f, he, null, BEHIND, new Vec3(9, 2, 24.6), new Vec3(9.2, 2, 24.7), Pose.LEANS, 20 + age);
            }
            default -> {
                laid(f, age >= 6);
                body(f, he, null, SERVES, new Vec3(9.3, 2, 24.8), new Vec3(9.4, 2, 24.9), Pose.LAYS, 3 + age);
            }
        }
    }
    /** Her place: the bowl, once he has put it there, and her bread. */
    private static void laid(Frame f, boolean bowl) {
        for (Setting s : TABLE) if (s.hers() && (bowl || s.what() != Laid.STEW)) item(f, s.what() == Laid.STEW ? Items.RABBIT_STEW : Items.BREAD, s.x(), s.z(), s.yaw());
    }
    /** A clock, and what was in it; or the clock, going again. */
    private static void parts(Frame f, boolean open) {
        item(f, Items.CLOCK, CLOCK.x, CLOCK.z, 15);
        if (!open) return;
        Item[] bits = {Items.GOLD_NUGGET, Items.IRON_NUGGET, Items.GOLD_NUGGET, Items.REDSTONE, Items.IRON_NUGGET, Items.GOLD_NUGGET};
        double[][] at = {{8.5, 24.5}, {8.6, 25.15}, {9.42, 24.3}, {8.25, 24.85}, {9.5, 24.75}, {8.95, 24.2}};
        for (int i = 0; i < bits.length; i++) item(f, bits[i], at[i][0], at[i][1], i * 67);
    }

    // ------------------------------------------------------------------ and after

    /** What stood on the table goes with the rest of it (reborn/Supper takes the blocks away). */
    private static void flung(Frame f, float t) {
        for (int i = 0; i < STANDS.size(); i++) {
            if (t < SWEEP + 1 + i || t >= falls(i)) continue;
            Vec3 at = stood(i, t);
            block(f, i == 0 ? CANDLES.setValue(CandleBlock.CANDLES, 3) : Blocks.FLOWER_POT.defaultBlockState(), at.subtract(.5, .2, .5), (moves(t) - SWEEP) * (17 + i * 6));
        }
    }

    /**
     * He has sat down in her chair. Nothing on the table but her place, and the one candle. The room round them is dark
     * ({@link Gloom}), so they are lit by the film: by the candle; by next to nothing; and by what is in the drawer.
     */
    private static void alone(Frame f, float t) {
        f.buffers.endBatch();
        boolean lit = t < PINCHED, turned = t >= TURNS;
        float flicker = 1 + .05F * Mth.sin(t * .9F) + .04F * Mth.sin(t * 2.3F), out = Mth.clamp((t - PINCHED + 4) / 6, 0, 1), dim = 1 - .35F * Mth.clamp((t - PINCHED - 2) / 20, 0, 1);
        float violet = turned ? .35F + .65F * Mth.clamp((t - TURNS - 4) / 30, 0, 1) : .4F * creeps(t), beat = .92F + .08F * Mth.sin(t * .8F);
        float[] by = {Mth.lerp(out, flicker, .20F * dim), Mth.lerp(out, .80F * flicker, .21F * dim), Mth.lerp(out, .55F * flicker, .31F * dim)};
        if (!lit) { by[0] = Mth.lerp(violet, by[0], .74F * beat); by[1] = Mth.lerp(violet, by[1], .52F * beat); by[2] = Mth.lerp(violet, by[2], 1.0F * beat); }
        RenderSystem.setShaderColor(Math.min(1, by[0]), Math.min(1, by[1]), Math.min(1, by[2]), 1);
        try {
            laid(f, true);
            block(f, CANDLES.setValue(CandleBlock.CANDLES, 1).setValue(CandleBlock.LIT, lit), CANDLE.subtract(.5, 0, .5), 0);
            he.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.LILY_SCARF.get()));
            // (Sideways in it, his arm along the back.)
            if (turned) body(f, he, null, HERS_TO_SIT, HERS_TO_SIT.add(1.1, 0, 3), KEPT.add(-.3, .5, 0), Pose.LEFT, t - ALONE);
            else body(f, he, null, HERS_TO_SIT, FLAME, FLAME, Pose.LEFT, Math.max(0, t - ALONE));
            he.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            f.buffers.endBatch();
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

    // ------------------------------------------------------------------ drawing them

    private static BlockPos cell(Frame f, BlockPos in) { return f.lab.cell(in.getX(), in.getY(), in.getZ()); }
    private static Vec3 at(Frame f, Vec3 in) { return f.lab.at(in.x, in.y, in.z); }

    /** Somebody at {@code feet}, turned to {@code facing} and looking at {@code sees}, {@code age} ticks into {@code pose}. */
    private static void body(Frame f, StoryActorEntity a, @Nullable Role role, Vec3 feet, Vec3 facing, Vec3 sees, Pose pose, float age) {
        if (role != null && a.role() != role) a.role(role);
        Vec3 at = at(f, feet), way = at(f, facing).subtract(at), look = at(f, sees).subtract(at.add(0, 1.55, 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z)), head = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        a.setPos(at.x, at.y, at.z);
        a.xo = a.xOld = at.x; a.yo = a.yOld = at.y; a.zo = a.zOld = at.z;
        a.setYRot(yaw); a.yRotO = yaw;
        a.yBodyRot = a.yBodyRotO = yaw;
        a.yHeadRot = a.yHeadRotO = yaw + Mth.clamp(Mth.wrapDegrees(head - yaw), -72, 72);
        float pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
        a.setXRot(Mth.clamp(pitch, -40, 40)); a.xRotO = a.getXRot();
        a.pose(pose);
        a.shownPose = a.previousPose = pose;
        a.poseSince = 0;
        a.tickCount = Mth.floor(age);
        Minecraft.getInstance().getEntityRenderDispatcher().render(a, at.x - f.cam.x, at.y - f.cam.y, at.z - f.cam.z, yaw, age - Mth.floor(age), f.pose, f.buffers, light(f, at.add(0, 1.4, 0)));
    }
    private static int light(Frame f, Vec3 at) { return f.lit ? 0xF000F0 : LevelRenderer.getLightColor(f.level, BlockPos.containing(at)); }

    /** Something lying on the table as {@code reborn/Prop} lays it. */
    private static void item(Frame f, Item what, double x, double z, float yaw) {
        Vec3 at = f.lab.at(x, TOP + .03, z);
        f.pose.pushPose();
        f.pose.translate(at.x - f.cam.x, at.y - f.cam.y, at.z - f.cam.z);
        f.pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        f.pose.mulPose(Axis.XP.rotationDegrees(90));
        f.pose.scale(.5F, .5F, .5F);
        f.pose.mulPose(Axis.YP.rotationDegrees(180));
        Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(what), ItemDisplayContext.FIXED, light(f, at.add(0, .3, 0)), OverlayTexture.NO_OVERLAY, f.pose, f.buffers, f.level, 0);
        f.pose.popPose();
    }
    /** A block whose lowest corner is at {@code from}, tumbled {@code turn} degrees about its middle. */
    private static void block(Frame f, BlockState is, Vec3 from, float turn) {
        Vec3 middle = f.lab.at(from.x + .5, from.y, from.z + .5);
        f.pose.pushPose();
        f.pose.translate(middle.x - f.cam.x, middle.y - f.cam.y, middle.z - f.cam.z);
        if (turn != 0) { f.pose.translate(0, .2, 0); f.pose.mulPose(Axis.ZP.rotationDegrees(turn)); f.pose.mulPose(Axis.XP.rotationDegrees(turn * .6F)); f.pose.translate(0, -.2, 0); }
        f.pose.translate(-.5, 0, -.5);
        int light = is.getLightEmission() > 0 ? 0xF000F0 : light(f, middle.add(0, .3, 0));
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(is, f.pose, f.buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        f.pose.popPose();
    }
}
