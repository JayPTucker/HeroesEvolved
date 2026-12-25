package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * A body drawn differently while a set piece bound to it plays: copies of the player standing round a foe (Thousand
 * Thunders), an Ultimate's fears and echoes, a body hidden while an Ultimate has taken it away. The real model is drawn
 * again with its own pose, through a vertex wrapper that tints it or swaps its texture for stone, so a copy moves and
 * breathes like the real thing.
 *
 * <p>Copies are opaque; their colour is multiplied, not blended. A copy of the local player isn't drawn in first person
 * (the game doesn't draw the local player there).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BodyCopies {
    private static final ResourceLocation STONE = ResourceLocation.withDefaultNamespace("textures/block/stone.png");

    /**
     * One extra drawing: where (relative to the body), turned to face {@code yaw} (NaN keeps the body's own), how tinted.
     * {@code calm}: never flashes red when the real body is hurt (a copy that is someone else: Echo, Its Own Face).
     */
    record Copy(Vec3 offset, float yaw, float r, float g, float b, boolean stone, boolean calm, Vec3 cut, Vec3 cutFacing) {
        Copy(Vec3 offset, float yaw, float r, float g, float b, boolean stone, boolean calm) { this(offset, yaw, r, g, b, stone, calm, null, null); }
        Copy(Vec3 offset, float yaw, float r, float g, float b, boolean stone) { this(offset, yaw, r, g, b, stone, false); }

        /**
         * This copy cut off at a breach: only what has come out on {@code facing}'s side of the plane through {@code at}
         * (world space) is drawn, so a body half through a door shows only its front half, and an arm swung back
         * never pokes out of the door's back.
         */
        Copy cutAt(Vec3 at, Vec3 facing) { return new Copy(offset, yaw, r, g, b, stone, calm, at, facing.normalize()); }
    }

    /** What a piece does to the body it is bound to this frame. */
    record Plan(boolean hide, List<Copy> copies) {
        static final Plan NONE = new Plan(false, List.of());
    }

    private static boolean drawing;
    /** The body hidden by the last {@link #pre}: its shadow, drawn just after, is skipped too (mixin/VeiledShadowMixin). */
    private static LivingEntity hidden;
    /** Drawings that have failed: a copy that fails once fails again every frame, so only some are logged ({@link #warn}). */
    private static int failures;

    private BodyCopies() {}

    /** True while a set piece hides this body this frame, so nothing (not even its shadow) is left where it really is. */
    public static boolean hidden(net.minecraft.world.entity.Entity entity) { return entity != null && entity == hidden; }

    /**
     * The box round every copy a set piece draws of this body this frame, or null when it has none. Copies are drawn
     * from the body's own render call, which the game skips when the body's own box is out of view, so a foe carried
     * nine blocks up (Earthfall) or selves stepping out of doors round a foe vanished with a body out of sight; the body
     * counts as seen while any copy is (mixin/BodyCopyBoundsMixin).
     */
    public static AABB bounds(LivingEntity entity) {
        List<Active> pieces = SetPieceClient.on(entity.getId());
        if (pieces.isEmpty()) return null;
        float partial = net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        long now = entity.level().getGameTime();
        // A block wider than the body's own box all round: a copy turned another way, and the tick since the body moved.
        AABB body = entity.getBoundingBoxForCulling().inflate(1), out = null;
        for (Active a : pieces) {
            try {
                for (Copy copy : plan(a, entity, now - a.start() + partial).copies()) {
                    AABB at = body.move(copy.offset);
                    out = out == null ? at : out.minmax(at);
                }
            } catch (RuntimeException broken) {
                // Logged by pre, when the body is drawn.
            }
        }
        return out;
    }

    /** Nothing is kept from one world into the next: the example figures, those waiting to be drawn, the hidden body. */
    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { forget(null); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) { forget(net.minecraft.client.Minecraft.getInstance().level); }

    /** Lets go of everything that belongs to a level other than {@code level} (everything, when it is null). */
    private static void forget(net.minecraft.world.level.Level level) {
        FIGURES.values().removeIf(figure -> figure.level() != level);
        PENDING.removeIf(figure -> figure.level() != level);
        if (hidden != null && hidden.level() != level) hidden = null;
    }

    /** Logs the first failure and every 600th after it (about ten seconds of frames). */
    private static void warn(String what, RuntimeException broken) {
        if (failures++ % 600 == 0) HeroesEvolved.LOGGER.warn(what, broken);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void pre(RenderLivingEvent.Pre<?, ?> event) {
        if (drawing) return;
        LivingEntity entity = event.getEntity();
        if (hidden == entity) hidden = null;
        List<Active> pieces = SetPieceClient.on(entity.getId());
        if (pieces.isEmpty()) return;
        float partial = event.getPartialTick();
        long now = entity.level().getGameTime();
        boolean hide = false;
        List<Copy> copies = new ArrayList<>();
        for (Active a : pieces) {
            Plan plan;
            try {
                plan = plan(a, entity, now - a.start() + partial);
            } catch (RuntimeException broken) {
                // One piece's broken rule leaves this body as it is, never the frame.
                warn("A body copy's plan failed", broken);
                continue;
            }
            hide |= plan.hide();
            copies.addAll(plan.copies());
        }
        if (copies.isEmpty() && !hide) return;
        if (!copies.isEmpty()) draw(event, entity, copies, partial);
        if (hide) {
            event.setCanceled(true);
            hidden = entity;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void draw(RenderLivingEvent.Pre<?, ?> event, LivingEntity entity, List<Copy> copies, float partial) {
        LivingEntityRenderer renderer = event.getRenderer();
        PoseStack stack = event.getPoseStack();
        float body = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
        float yaw = Mth.rotLerp(partial, entity.yRotO, entity.getYRot());
        Vec3 camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 feet = entity.getPosition(partial);
        drawing = true;
        try {
            for (Copy copy : copies) {
                // Never draw a copy round the camera (a shape worn by the local player, seen in first person).
                Vec3 middle = feet.add(copy.offset).add(0, entity.getBbHeight() * .5, 0);
                if (Math.abs(camera.x - middle.x) < entity.getBbWidth() * .5 + .3 && Math.abs(camera.z - middle.z) < entity.getBbWidth() * .5 + .3
                        && Math.abs(camera.y - middle.y) < entity.getBbHeight() * .5 + .2) continue;
                // A cut plane goes into the space the model's vertices arrive in: the body's own frame (feet at the
                // origin, before the copy's offset and turn) times whatever the stack already holds.
                Vector3f cutAt = null, cutFacing = null;
                if (copy.cut != null) {
                    Matrix4f base = stack.last().pose();
                    Vec3 rel = copy.cut.subtract(feet);
                    cutAt = base.transformPosition((float) rel.x, (float) rel.y, (float) rel.z, new Vector3f());
                    cutFacing = base.transformDirection((float) copy.cutFacing.x, (float) copy.cutFacing.y, (float) copy.cutFacing.z, new Vector3f()).normalize();
                }
                Tinted buffers = new Tinted(event.getMultiBufferSource(), copy, cutAt, cutFacing);
                stack.pushPose();
                try {
                    stack.translate(copy.offset.x, copy.offset.y, copy.offset.z);
                    if (!Float.isNaN(copy.yaw)) stack.mulPose(Axis.YP.rotationDegrees(body - copy.yaw));
                    renderer.render(entity, yaw, partial, stack, buffers, event.getPackedLight());
                } catch (RuntimeException broken) {
                    // A copy that fails is left out, and the others are still drawn.
                    warn("A body copy failed to draw", broken);
                } finally {
                    // Popped even when a copy fails to draw, or the frame ends a pose deep ("Pose stack not empty").
                    stack.popPose();
                }
            }
        } finally {
            drawing = false;
        }
    }

    /** An Ultimate's piece whose Ultimate was cut short: a newer ULT_CUT bound to the same body. */
    private static boolean ultCut(Active a, LivingEntity entity) {
        return SetPieceClient.superseded(a, com.jayptucker.heroesevolved.styles.Piece.ULT_CUT, entity.level().getGameTime());
    }

    /** The rules, one per piece, timed by the same beats as the server (each move's own beat constants). */
    private static Plan plan(Active a, LivingEntity entity, float t) {
        switch (a.piece()) {
            case ULT_HIDE -> {
                // An Ultimate has taken the body away (a speedster gone round the world); a newer ULT_SHOW brings it back.
                return SetPieceClient.superseded(a, java.util.Set.of(com.jayptucker.heroesevolved.styles.Piece.ULT_SHOW,
                        com.jayptucker.heroesevolved.styles.Piece.ULT_CUT), entity.level().getGameTime()) ? Plan.NONE : new Plan(true, List.of());
            }
            case INHERIT_UNDO -> {
                // Sylar taking his guard breaking back (endgame/Inheritance): where he will stand, he already does.
                float k = Mth.clamp(t / Math.max(1, a.seed()), 0, 1);
                if (k >= 1) return Plan.NONE;
                Vec3 off = a.target().subtract(entity.getPosition(1));
                return off.lengthSqr() < 1 ? Plan.NONE : new Plan(false, List.of(new Copy(off, Float.NaN, .5F + .3F * k, .56F + .3F * k, 1, false, true)));
            }
            case TELE_ULT_FEARS -> {
                // Mindbreak: the foe's own fears, copies of it the colour of a bruise, walk in from three sides and through it.
                if (ultCut(a, entity)) return Plan.NONE;
                List<Copy> out = new ArrayList<>();
                for (int i = 0; i < com.jayptucker.heroesevolved.telepathy.TelepathyUltimates.Mindbreak.FEARS; i++) {
                    float d = com.jayptucker.heroesevolved.telepathy.TelepathyUltimates.Mindbreak.fearDistance(i, t);
                    float start = com.jayptucker.heroesevolved.telepathy.TelepathyUltimates.Mindbreak.FEAR - 10
                            + i * com.jayptucker.heroesevolved.telepathy.TelepathyUltimates.Mindbreak.EVERY;
                    if (t < start || d <= .05F) continue;
                    double ang = i * Math.PI * 2 / 3 + .5;
                    Vec3 off = new Vec3(Math.cos(ang) * d, 0, Math.sin(ang) * d);
                    float face = (float) (Mth.atan2(-off.x, off.z) * Mth.RAD_TO_DEG);
                    out.add(new Copy(off, face, .82F, .23F, .36F, false, true));
                }
                return new Plan(false, out);
            }
            case TELE_ULT_DOUBLES -> {
                // Not Here: the telepath is gone, and three copies of them walk away from where they stood.
                if (ultCut(a, entity) || t > com.jayptucker.heroesevolved.telepathy.TelepathyUltimates.NotHere.TICKS) return Plan.NONE;
                Vec3 facing = a.facing(), here = entity.getPosition(0);
                List<Copy> out = new ArrayList<>();
                for (int i = 0; i < 3; i++) {
                    Vec3 at = com.jayptucker.heroesevolved.telepathy.TelepathyUltimates.NotHere.double_(a.origin(), facing, i, t);
                    Vec3 walk = at.subtract(a.origin());
                    float face = walk.lengthSqr() < 1e-4 ? Float.NaN : (float) (Mth.atan2(-walk.x, walk.z) * Mth.RAD_TO_DEG);
                    out.add(new Copy(at.subtract(here), face, .86F, .8F, 1, false, true));
                }
                return new Plan(true, out);
            }
            case VIBE_HIT, VIBE_SHAKE, VIBE_OPENED, VIBE_STUCK -> {
                // Struck by a vibration, a body is in two places at once for a moment: it stands either side of itself,
                // less each tick, as a thing rung like a bell does (VibeGeometry.shiver). A blow in time rings it longer, one
                // that opens it longer still, and half of one in a shut door shivers until it is let go.
                double lasts = a.piece() == com.jayptucker.heroesevolved.styles.Piece.VIBE_SHAKE ? 1.5 : a.piece() == com.jayptucker.heroesevolved.styles.Piece.VIBE_OPENED ? 2.6 : 1;
                double ringing = a.piece() == com.jayptucker.heroesevolved.styles.Piece.VIBE_STUCK ? .035 * (.5 + .5 * Math.cos(t * 2.4)) : com.jayptucker.heroesevolved.vibe.VibeGeometry.shiver((float) (t / lasts));
                double swing = ringing * Math.max(.4, entity.getBbWidth());
                if (swing <= 0) return Plan.NONE;
                Vec3 along = a.piece() == com.jayptucker.heroesevolved.styles.Piece.VIBE_OPENED ? entity.getLookAngle() : a.target().subtract(a.origin());
                Vec3 across = com.jayptucker.heroesevolved.vibe.VibeGeometry.side(along.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : along.normalize());
                return new Plan(false, List.of(new Copy(across.scale(swing), Float.NaN, .72F, .9F, 1, false),
                        new Copy(across.scale(-swing), Float.NaN, .72F, .9F, 1, false)));
            }
            case VIBE_ULT_GHOST -> {
                // Between Worlds: the body half out of the world, drawn as a cold blue ghost of itself.
                if (ultCut(a, entity)) return Plan.NONE;
                return new Plan(true, List.of(new Copy(Vec3.ZERO, Float.NaN, .42F, .66F, 1, false, true)));
            }
            case TIME_ULT_COPIES -> {
                // Ten Past Ten: a copy of the time-bender frozen at every place they cut from, until time runs again.
                int snap = com.jayptucker.heroesevolved.time.TimeUltimates.TenPastTen.SNAP;
                if (ultCut(a, entity) || t >= snap + 2) return Plan.NONE;
                Vec3 here = entity.getPosition(0), foe = a.target(), facing = a.facing();
                List<Copy> out = new ArrayList<>();
                for (int i = 0; i < com.jayptucker.heroesevolved.time.TimeUltimates.TenPastTen.CUTS; i++) {
                    int at = com.jayptucker.heroesevolved.time.TimeUltimates.TenPastTen.CUT + (i + 1) * com.jayptucker.heroesevolved.time.TimeUltimates.TenPastTen.EVERY;
                    if (t < at) break;
                    Vec3 spot = com.jayptucker.heroesevolved.time.TimeUltimates.TenPastTen.step(foe, facing, i);
                    Vec3 toFoe = foe.subtract(spot);
                    out.add(new Copy(spot.subtract(here), (float) (Mth.atan2(-toFoe.x, toFoe.z) * Mth.RAD_TO_DEG), .62F, .52F, 1, false, true));
                }
                return new Plan(false, out);
            }
            case COMBO_THUNDER_BOLTS -> {
                // Thousand Thunders: a copy of the electrokinetic steps out of each fold of space round the foe, facing it,
                // and steps back in after the bolts (combo/ThousandThunders's beats and spots).
                float partial = t - (float) Math.floor(t);
                Vec3 here = entity.getPosition(partial), foe = a.origin();
                List<Copy> out = new ArrayList<>();
                for (int i = 0; i < com.jayptucker.heroesevolved.combo.ThousandThunders.COPIES; i++) {
                    int open = com.jayptucker.heroesevolved.combo.ThousandThunders.opens(i);
                    if (t < open + 2 || t >= com.jayptucker.heroesevolved.combo.ThousandThunders.leaves(i)) continue;
                    Vec3 spot = com.jayptucker.heroesevolved.combo.ThousandThunders.spot(foe, a.target(), i);
                    Vec3 toFoe = foe.subtract(spot);
                    // Stepping out: from inside the fold, half a step back, to its place.
                    float step = smooth(open + 2, open + com.jayptucker.heroesevolved.combo.ThousandThunders.STEP + 2, t);
                    Vec3 back = toFoe.multiply(1, 0, 1).normalize().scale(-.45 * (1 - step));
                    out.add(new Copy(spot.add(back).subtract(here), (float) (Mth.atan2(-toFoe.x, toFoe.z) * Mth.RAD_TO_DEG), .86F, .92F, 1, false, true));
                }
                return new Plan(false, out);
            }
            case COMBO_COMET_BODY -> {
                // Comet: the held foe drawn on the arc the server carries it along, every frame, not where the last
                // position packet left it.
                if (t > com.jayptucker.heroesevolved.combo.Comet.LAND) return Plan.NONE;
                float partial = t - (float) Math.floor(t);
                Vec3 at = com.jayptucker.heroesevolved.combo.Comet.at(a.origin(), a.target(), t);
                return new Plan(true, List.of(new Copy(at.subtract(entity.getPosition(partial)), Float.NaN, 1, 1, 1, false)));
            }
            case COMBO_FALL_BODY -> {
                // Endless Fall: the held foe drawn on its fall, into the floor breach and out of the sky one, again and
                // again (combo/EndlessFall.at); the ground hides it while it is under the floor.
                if (t > com.jayptucker.heroesevolved.combo.EndlessFall.LAND) return Plan.NONE;
                float partial = t - (float) Math.floor(t);
                float h = Math.max(.6F, a.scale());
                Vec3 feet = a.origin(), at = com.jayptucker.heroesevolved.combo.EndlessFall.at(feet, h, t);
                Copy copy = new Copy(at.subtract(entity.getPosition(partial)), Float.NaN, 1, 1, 1, false);
                // Cut at whichever breach it is nearer: it slides out of the sky one and into the floor one.
                boolean high = at.y + h * .5 > feet.y + com.jayptucker.heroesevolved.combo.EndlessFall.SKY * .5;
                copy = high ? copy.cutAt(com.jayptucker.heroesevolved.combo.EndlessFall.sky(feet), new Vec3(0, -1, 0))
                        : copy.cutAt(feet.add(0, -.01, 0), new Vec3(0, 1, 0));
                return new Plan(true, List.of(copy));
            }
            case COMBO_FALL_DIVE -> {
                // Endless Fall: the flier drawn on the path the server glides them along (combo/EndlessFall.flier), every
                // frame. Another client eases a player's moves over three ticks, which left the dive a body behind the foe.
                int land = com.jayptucker.heroesevolved.combo.EndlessFall.LAND;
                if (t > land + 3) return Plan.NONE;
                boolean held = a.scale() < com.jayptucker.heroesevolved.combo.EndlessFall.UNHELD;
                float h = Math.max(.6F, held ? a.scale() : a.scale() - com.jayptucker.heroesevolved.combo.EndlessFall.UNHELD);
                float partial = t - (float) Math.floor(t);
                Vec3 at = com.jayptucker.heroesevolved.combo.EndlessFall.flier(a.origin(), a.target(), h, held, Math.min(t, land));
                return new Plan(true, List.of(new Copy(at.subtract(entity.getPosition(partial)), Float.NaN, 1, 1, 1, false)));
            }
            case COMBO_EARTHFALL_DIVE -> {
                // Earthfall: the flier drawn on the path the server glides them along (combo/Earthfall.flier), facing the foe.
                int land = com.jayptucker.heroesevolved.combo.Earthfall.LAND;
                if (t > land + 3) return Plan.NONE;
                boolean held = a.scale() < com.jayptucker.heroesevolved.combo.Earthfall.UNHELD;
                float h = Math.max(.6F, held ? a.scale() : a.scale() - com.jayptucker.heroesevolved.combo.Earthfall.UNHELD);
                float partial = t - (float) Math.floor(t);
                Vec3 at = com.jayptucker.heroesevolved.combo.Earthfall.flier(a.origin(), a.target(), h, held, Math.min(t, land));
                Vec3 side = com.jayptucker.heroesevolved.combo.Earthfall.side(a.origin(), a.target());
                float yaw = t < com.jayptucker.heroesevolved.combo.Earthfall.GRAB ? Float.NaN : (float) (Mth.atan2(side.x, -side.z) * Mth.RAD_TO_DEG);
                return new Plan(true, List.of(new Copy(at.subtract(entity.getPosition(partial)), yaw, 1, 1, 1, false)));
            }
            case COMBO_EARTHFALL_BODY -> {
                // Earthfall: the held foe carried up and driven down (combo/Earthfall.foe); its real body never leaves the
                // ground. It turns over in the dive.
                int land = com.jayptucker.heroesevolved.combo.Earthfall.LAND, dive = com.jayptucker.heroesevolved.combo.Earthfall.DIVE;
                if (t > land) return Plan.NONE;
                float partial = t - (float) Math.floor(t);
                Vec3 at = com.jayptucker.heroesevolved.combo.Earthfall.foe(a.origin(), t);
                float yaw = t <= dive ? Float.NaN : entity.yBodyRot + (t - dive) * (t - dive) * 6;
                return new Plan(true, List.of(new Copy(at.subtract(entity.getPosition(partial)), yaw, 1, 1, 1, false)));
            }
            case COMBO_DOORS_SELVES -> {
                // Many Doors: the speedster runs into their own door, and out of every other at once, striking, three
                // times; then steps back out where they began (combo/ManyDoors.self and .runner). Their own body all along.
                int run = com.jayptucker.heroesevolved.combo.ManyDoors.RUN, back = com.jayptucker.heroesevolved.combo.ManyDoors.BACK;
                if (t < run || t > back) return Plan.NONE;
                float partial = t - (float) Math.floor(t);
                Vec3 here = entity.getPosition(partial), foe = a.origin(), from = a.target();
                var foeBody = entity.level().getEntity(a.seed());
                float width = foeBody != null ? com.jayptucker.heroesevolved.combat.PowerCombos.width(foeBody) : .6F;
                List<Copy> out = new ArrayList<>();
                // Each one is cut at its door, so a body half through shows only what has come out.
                Vec3 self = com.jayptucker.heroesevolved.combo.ManyDoors.runner(foe, from, t);
                Vec3 own = com.jayptucker.heroesevolved.combo.ManyDoors.own(foe, from);
                if (self != null) out.add(new Copy(self.subtract(here), Float.NaN, 1, 1, 1, false).cutAt(own, from.subtract(own).multiply(1, 0, 1)));
                for (int i = 0; i < com.jayptucker.heroesevolved.combo.ManyDoors.DOORS; i++) {
                    Vec3 at = com.jayptucker.heroesevolved.combo.ManyDoors.self(foe, from, width, i, t);
                    if (at == null) continue;
                    Vec3 door = com.jayptucker.heroesevolved.combo.ManyDoors.spot(foe, from, i);
                    Vec3 toFoe = foe.subtract(at);
                    out.add(new Copy(at.subtract(here), (float) (Mth.atan2(-toFoe.x, toFoe.z) * Mth.RAD_TO_DEG), 1, 1, 1, false)
                            .cutAt(door, foe.subtract(door).multiply(1, 0, 1)));
                }
                return new Plan(true, out);
            }
            case COMBO_WHIRL_WIND, COMBO_SUN_WIND -> {
                // Firewhirl and Bottled Sun: the speedster running the ring round the foe (combo/Firewhirl.runner), two afterimages of
                // them a step behind; their own body, skin and all, while the real one stands hidden where it stood.
                int run = com.jayptucker.heroesevolved.combo.Firewhirl.RUN, back = com.jayptucker.heroesevolved.combo.Firewhirl.BACK;
                if (t < run || t >= back) return Plan.NONE;
                float partial = t - (float) Math.floor(t);
                Vec3 here = entity.getPosition(partial), feet = a.origin(), from = a.target();
                var foeBody = entity.level().getEntity(a.seed());
                double ring = com.jayptucker.heroesevolved.combo.Firewhirl.ring(foeBody != null ? com.jayptucker.heroesevolved.combat.PowerCombos.width(foeBody) : .6F);
                List<Copy> out = new ArrayList<>();
                for (int k = 0; k < 3; k++) {
                    float at = t - k * .25F;
                    if (at < run) continue;
                    Vec3 pos = com.jayptucker.heroesevolved.combo.Firewhirl.runner(feet, from, ring, at),
                            next = com.jayptucker.heroesevolved.combo.Firewhirl.runner(feet, from, ring, at + .2F);
                    Vec3 way = next.subtract(pos);
                    float yaw = way.horizontalDistanceSqr() < 1e-6 ? Float.NaN : (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG);
                    float tint = 1 - k * .12F;
                    out.add(new Copy(pos.subtract(here), yaw, tint, tint, 1, false, k > 0));
                }
                return new Plan(true, out);
            }
            case COMBO_CLOCK_RUN -> {
                // Overclock: the speedster gone from where they stood, and themselves for an instant at each blow round
                // the foe (combo/Overclock.strike), facing it, the newest blows brightest and the red of the charge on them.
                int vanish = com.jayptucker.heroesevolved.combo.Overclock.VANISH, back = com.jayptucker.heroesevolved.combo.Overclock.BACK;
                if (t < vanish || t >= back) return Plan.NONE;
                float partial = t - (float) Math.floor(t);
                Vec3 here = entity.getPosition(partial), feet = a.origin();
                var foeBody = entity.level().getEntity(a.seed());
                float width = foeBody != null ? com.jayptucker.heroesevolved.combat.PowerCombos.width(foeBody) : .6F;
                float height = Math.max(.6F, a.scale());
                List<Copy> out = new ArrayList<>();
                for (int i = 0; i < com.jayptucker.heroesevolved.combo.Overclock.STRIKES; i++) {
                    float since = t - com.jayptucker.heroesevolved.combo.Overclock.time(i);
                    if (since < 0) break;
                    if (since >= com.jayptucker.heroesevolved.combo.Overclock.SHOWN && i < com.jayptucker.heroesevolved.combo.Overclock.STRIKES - 1) continue;
                    Vec3 pos = com.jayptucker.heroesevolved.combo.Overclock.strike(feet, width, height, i);
                    float yaw = com.jayptucker.heroesevolved.combo.Overclock.yaw(feet, pos), k = since / com.jayptucker.heroesevolved.combo.Overclock.SHOWN;
                    boolean last = i == com.jayptucker.heroesevolved.combo.Overclock.STRIKES - 1;
                    if (last && t < back) k = 0; // the last blow holds until they are back
                    out.add(new Copy(pos.subtract(here), yaw, 1, .9F - .2F * k, .88F - .2F * k, false, since > .5F && !last));
                }
                return new Plan(true, out);
            }
            case COMBO_WHIRL_BODY -> {
                // Firewhirl: the held foe drawn on its rise up the funnel and its flight out (combo/Firewhirl.at), spinning
                // faster as it rises, every frame on the server's schedule.
                // Held three ticks past the landing, while the real body (moved a long way each tick) catches up.
                int land = com.jayptucker.heroesevolved.combo.Firewhirl.LAND;
                if (t > land + 3) return Plan.NONE;
                float partial = t - (float) Math.floor(t);
                Vec3 landing = com.jayptucker.heroesevolved.combo.Firewhirl.landing(a.origin(), a.target());
                Vec3 at = com.jayptucker.heroesevolved.combo.Firewhirl.at(a.origin(), landing, Math.min(t, land));
                float yaw = t <= com.jayptucker.heroesevolved.combo.Firewhirl.LIFT ? Float.NaN
                        : entity.yBodyRot + com.jayptucker.heroesevolved.combo.Firewhirl.spin(Math.min(t, land));
                return new Plan(true, List.of(new Copy(at.subtract(entity.getPosition(partial)), yaw, 1, 1, 1, false)));
            }
            case COMBO_ELSEWHEN_SELVES -> {
                // Elsewhen: the foe's own past selves step out of the breaches round it and walk in on it, each facing it,
                // until all of them reach it at the blow (combo/Elsewhen's beats and walk).
                int step = com.jayptucker.heroesevolved.combo.Elsewhen.STEP, land = com.jayptucker.heroesevolved.combo.Elsewhen.LAND;
                if (t < step || t >= land) return Plan.NONE;
                // A body bigger than a combo frames (the Dragon, the Rift Wither) sends no past selves: one would be
                // bigger than its breach, and every one overlapping the foe.
                if (com.jayptucker.heroesevolved.combat.PowerCombos.width(entity) < entity.getBbWidth()
                        || com.jayptucker.heroesevolved.combat.PowerCombos.height(entity) < entity.getBbHeight()) return Plan.NONE;
                float partial = t - (float) Math.floor(t);
                Vec3 here = entity.getPosition(partial), foe = a.origin();
                List<Copy> out = new ArrayList<>();
                for (int i = 0; i < com.jayptucker.heroesevolved.combo.Elsewhen.BREACHES; i++) {
                    Vec3 at = com.jayptucker.heroesevolved.combo.Elsewhen.self(foe, a.target(), i, t);
                    Vec3 door = com.jayptucker.heroesevolved.combo.Elsewhen.spot(foe, a.target(), i);
                    Vec3 toFoe = here.subtract(at);
                    out.add(new Copy(at.subtract(here), (float) (Mth.atan2(-toFoe.x, toFoe.z) * Mth.RAD_TO_DEG), .8F, .74F, 1, false, true)
                            .cutAt(door, foe.subtract(door).multiply(1, 0, 1)));
                }
                return new Plan(false, out);
            }
            default -> { return Plan.NONE; }
        }
    }

    /**
     * A buffer source that multiplies every vertex colour, or swaps the texture for stone, and cuts the copy at its breach.
     * Only what comes in quads of elements a cut keeps is cut (a model, an item, a name tag's letters); anything else (a
     * lead's strip) is drawn whole.
     */
    private record Tinted(MultiBufferSource inner, Copy copy, Vector3f cutAt, Vector3f cutFacing) implements MultiBufferSource {
        @Override public VertexConsumer getBuffer(RenderType type) {
            // Stone only for a model's own vertices: a name tag's letters lack elements stone's buffer wants.
            RenderType drawn = copy.stone && DefaultVertexFormat.NEW_ENTITY.equals(type.format()) ? RenderType.entityCutoutNoCull(STONE) : type;
            VertexConsumer out = inner.getBuffer(drawn);
            VertexConsumer tint = copy.stone ? new Tint(out, .82F, .82F, .8F, true) : new Tint(out, copy.r, copy.g, copy.b, copy.calm);
            if (cutAt == null || drawn.mode() != VertexFormat.Mode.QUADS || !Cut.keeps(drawn.format())) return tint;
            return new Cut(tint, cutAt, cutFacing, drawn.format());
        }
    }

    /**
     * Draws only what is on the near side of a breach. Entity and item geometry arrives as quads, so each quad is held
     * until its fourth vertex is done: a quad wholly behind the plane is dropped, and a quad across it has each vertex
     * behind pulled along an edge to where that edge meets the plane (texture coordinates with it), so the body ends
     * cleanly at the door. Vertices are in the space the stack gave them; the plane was put in the same space.
     *
     * <p>A quad is sent the moment its fourth vertex has every element its buffer's format wants, in whatever order they
     * came. It once waited for a normal, which a name tag's letters never set: held past the end of their text batch,
     * they were sent into a finished buffer ("Not building!"), and every copy after them was lost.</p>
     */
    private static final class Cut implements VertexConsumer {
        private static final int COLOR = 0, UV = 1, OVERLAY = 2, LIGHT = 3, NORMAL = 4;
        private final VertexConsumer inner;
        private final float px, py, pz, nx, ny, nz;
        private final float[][] pos = new float[4][3], uv = new float[4][2], normal = new float[4][3];
        private final int[][] color = new int[4][4], overlay = new int[4][2], light = new int[4][2];
        private final boolean[][] has = new boolean[4][5];
        /** Which of the elements above the buffer's format has: a vertex is whole once each of them is set. */
        private final boolean[] wants = new boolean[5];
        private int n = -1;

        Cut(VertexConsumer inner, Vector3f at, Vector3f facing, VertexFormat format) {
            this.inner = inner;
            px = at.x; py = at.y; pz = at.z;
            nx = facing.x; ny = facing.y; nz = facing.z;
            wants[COLOR] = format.contains(VertexFormatElement.COLOR);
            wants[UV] = format.contains(VertexFormatElement.UV0);
            wants[OVERLAY] = format.contains(VertexFormatElement.UV1);
            wants[LIGHT] = format.contains(VertexFormatElement.UV2);
            wants[NORMAL] = format.contains(VertexFormatElement.NORMAL);
        }

        /** True when a format holds a position and nothing but the elements a cut keeps. */
        static boolean keeps(VertexFormat format) {
            int kept = VertexFormatElement.POSITION.mask() | VertexFormatElement.COLOR.mask() | VertexFormatElement.UV0.mask()
                    | VertexFormatElement.UV1.mask() | VertexFormatElement.UV2.mask() | VertexFormatElement.NORMAL.mask();
            return format.contains(VertexFormatElement.POSITION) && (format.getElementsMask() & ~kept) == 0;
        }

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            // A quad whose last vertex never got all its format wants is dropped: sent, it would break the buffer.
            if (n == 3) n = -1;
            n++;
            pos[n][0] = x; pos[n][1] = y; pos[n][2] = z;
            java.util.Arrays.fill(has[n], false);
            done();
            return this;
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) {
            if (n < 0) return this;
            color[n][0] = r; color[n][1] = g; color[n][2] = b; color[n][3] = a;
            has[n][COLOR] = true;
            done();
            return this;
        }
        @Override public VertexConsumer setUv(float u, float v) {
            if (n < 0) return this;
            uv[n][0] = u; uv[n][1] = v;
            has[n][UV] = true;
            done();
            return this;
        }
        @Override public VertexConsumer setUv1(int u, int v) {
            if (n < 0) return this;
            overlay[n][0] = u; overlay[n][1] = v;
            has[n][OVERLAY] = true;
            done();
            return this;
        }
        @Override public VertexConsumer setUv2(int u, int v) {
            if (n < 0) return this;
            light[n][0] = u; light[n][1] = v;
            has[n][LIGHT] = true;
            done();
            return this;
        }
        @Override public VertexConsumer setNormal(float x, float y, float z) {
            if (n < 0) return this;
            normal[n][0] = x; normal[n][1] = y; normal[n][2] = z;
            has[n][NORMAL] = true;
            done();
            return this;
        }

        /** Sends the held quad once its fourth vertex is whole. */
        private void done() {
            if (n != 3) return;
            for (int k = 0; k < wants.length; k++) if (wants[k] && !has[3][k]) return;
            flush();
        }

        private void flush() {
            float[] d = new float[4];
            int behind = 0;
            for (int i = 0; i < 4; i++) {
                d[i] = (pos[i][0] - px) * nx + (pos[i][1] - py) * ny + (pos[i][2] - pz) * nz;
                if (d[i] < 0) behind++;
            }
            n = -1;
            if (behind == 4) return;
            float[][] at = new float[4][], tex = new float[4][];
            for (int i = 0; i < 4; i++) {
                at[i] = pos[i];
                tex[i] = uv[i];
                if (d[i] >= 0) continue;
                // Toward a neighbour in front (the opposite corner if neither is), stopping on the plane.
                int j = d[(i + 1) % 4] >= 0 ? (i + 1) % 4 : d[(i + 3) % 4] >= 0 ? (i + 3) % 4 : (i + 2) % 4;
                float s = d[i] / (d[i] - d[j]);
                at[i] = new float[]{Mth.lerp(s, pos[i][0], pos[j][0]), Mth.lerp(s, pos[i][1], pos[j][1]), Mth.lerp(s, pos[i][2], pos[j][2])};
                tex[i] = new float[]{Mth.lerp(s, uv[i][0], uv[j][0]), Mth.lerp(s, uv[i][1], uv[j][1])};
            }
            for (int i = 0; i < 4; i++) {
                inner.addVertex(at[i][0], at[i][1], at[i][2]);
                if (has[i][COLOR]) inner.setColor(color[i][0], color[i][1], color[i][2], color[i][3]);
                if (has[i][UV]) inner.setUv(tex[i][0], tex[i][1]);
                if (has[i][OVERLAY]) inner.setUv1(overlay[i][0], overlay[i][1]);
                if (has[i][LIGHT]) inner.setUv2(light[i][0], light[i][1]);
                if (has[i][NORMAL]) inner.setNormal(normal[i][0], normal[i][1], normal[i][2]);
            }
        }
    }

    /** {@code still}: no hurt flash (stone doesn't flinch red). */
    private record Tint(VertexConsumer inner, float r, float g, float b, boolean still) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { inner.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            inner.setColor((int) (red * r), (int) (green * g), (int) (blue * b), alpha);
            return this;
        }
        @Override public VertexConsumer setUv(float u, float v) { inner.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) {
            if (still) inner.setUv1(0, 10);
            else inner.setUv1(u, v);
            return this;
        }
        @Override public VertexConsumer setUv2(int u, int v) { inner.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { inner.setNormal(x, y, z); return this; }
    }

    // ------------------------------------------------------------------
    // Figures: a creature that isn't in the world, drawn from its own model
    // ------------------------------------------------------------------

    private static final java.util.Map<net.minecraft.world.entity.EntityType<?>, LivingEntity> FIGURES = new java.util.HashMap<>();
    /** The figures this frame's solid pass asked for, drawn once its mesh is down ({@link #figures}). */
    private static final List<Figure> PENDING = new ArrayList<>();
    private static com.mojang.blaze3d.vertex.ByteBufferBuilder figureBytes;
    private static MultiBufferSource.BufferSource figureBuffers;

    private record Figure(net.minecraft.world.level.Level level, net.minecraft.world.entity.EntityType<?> type, Vec3 at, float yaw,
                          float scale, float age, float r, float g, float b) {}

    /**
     * Draws a creature of {@code type} that isn't in the world (Worst Fear's vision of what a foe fears) from its own model,
     * tinted like a copy, its feet at {@code at}, facing {@code yaw}, {@code scale} times its size and lit full. One
     * example per type is kept and reused, its clock set to {@code age} so it breathes and moves. Call it from a set
     * piece's solid pass: it is drawn once that pass's mesh is down ({@link #figures}).
     */
    static void figure(net.minecraft.world.level.Level level, net.minecraft.world.entity.EntityType<?> type, Vec3 at, float yaw,
                       float scale, float age, float r, float g, float b) {
        if (level == null || scale <= .01F || PENDING.size() >= 32) return;
        PENDING.add(new Figure(level, type, at, yaw, scale, age, r, g, b));
    }

    /** Something else that draws bodies of its own ({@code client/SelfFigure}): called with the figures, in the world's space from the camera. */
    interface Drawing { void draw(PoseStack pose, MultiBufferSource buffers); }
    private static final List<Drawing> DRAWINGS = new ArrayList<>();
    /** False if there are too many already this frame, and it will not be drawn. */
    static boolean figure(Drawing drawing) { return DRAWINGS.size() < 32 && DRAWINGS.add(drawing); }

    /**
     * Draws the figures the solid pass asked for; SetPieceClient calls it once that pass's mesh and blocks are down. A
     * model draws through its own render types, which leave their shader bound, culling on and the depth test off:
     * drawn in the middle of the pass, that state drew the rest of the pass's mesh (the effects through an entity shader
     * with no texture, every triangle thrown away). Afterwards the solid pass's own state is put back.
     */
    static void figures() {
        if (PENDING.isEmpty() && DRAWINGS.isEmpty()) return;
        List<Figure> todo = List.copyOf(PENDING);
        List<Drawing> bodies = List.copyOf(DRAWINGS);
        PENDING.clear();
        DRAWINGS.clear();
        drawing = true;
        try {
            for (Object figure : (Iterable<Object>) java.util.stream.Stream.concat(todo.stream(), bodies.stream())::iterator) {
                try {
                    if (figure instanceof Figure one) drawFigure(one);
                    else { ((Drawing) figure).draw(new PoseStack(), figureBuffers()); figureBuffers.endBatch(); }
                } catch (RuntimeException broken) {
                    warn("A figure failed to draw", broken);
                    // Its batch may hold half a vertex: the next figure starts on a fresh buffer.
                    if (figureBytes != null) figureBytes.close();
                    figureBytes = null;
                    figureBuffers = null;
                }
            }
        } finally {
            drawing = false;
            RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
        }
    }

    private static MultiBufferSource figureBuffers() {
        if (figureBuffers == null) {
            figureBytes = new com.mojang.blaze3d.vertex.ByteBufferBuilder(64 * 1024);
            figureBuffers = MultiBufferSource.immediate(figureBytes);
        }
        return figureBuffers;
    }

    private static void drawFigure(Figure figure) {
        LivingEntity body = FIGURES.get(figure.type());
        if (body == null || body.level() != figure.level()) {
            if (!(figure.type().create(figure.level()) instanceof LivingEntity made)) return;
            body = made;
            FIGURES.put(figure.type(), body);
        }
        var mc = net.minecraft.client.Minecraft.getInstance();
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition(), at = figure.at();
        float yaw = figure.yaw(), age = figure.age(), scale = figure.scale();
        body.setPos(at.x, at.y, at.z);
        body.xo = at.x;
        body.yo = at.y;
        body.zo = at.z;
        body.setYRot(yaw);
        body.yRotO = yaw;
        body.yBodyRot = body.yBodyRotO = yaw;
        body.yHeadRot = body.yHeadRotO = yaw;
        body.tickCount = (int) age;
        figureBuffers();
        var renderer = mc.getEntityRenderDispatcher().getRenderer(body);
        PoseStack stack = new PoseStack();
        stack.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
        stack.scale(scale, scale, scale);
        Tinted tinted = new Tinted(figureBuffers, new Copy(Vec3.ZERO, Float.NaN, figure.r(), figure.g(), figure.b(), false, true), null, null);
        renderer.render(body, yaw, age - (int) age, stack, tinted, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
        figureBuffers.endBatch();
    }
}
