package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Block forms (Trello #219): a shapeshifter studies a block and wears it. Moving, they are a block that shuffles along
 * the ground; held still for {@link #SETTLE_TICKS} on a block's top, the body slides into the grid cell it stands in and
 * is drawn exactly as a block placed there (lit, shaded and culled like its neighbours, with no name tag), and mobs that
 * didn't see it happen stop noticing it. Any move out of the cell (a step, a jump, a knock) brings it back to life.
 *
 * <p>The server owns the rule: it snaps the body to the cell and sends {@code MorphStatePayload.SETTLED}, and every
 * client draws the settled block at that cell ({@code client/BlockFormClient}). See docs/shapeshifting.md, "Block forms".
 */
public final class ShapeshiftBlocks {
    /** How long a block form must hold still before it looks placed: three seconds. */
    public static final int SETTLE_TICKS = 60;
    /** How far a settled body may drift from its cell before it counts as moved. */
    static final double DRIFT = .05;
    /** The body a block gives: a player's health, a little armour, slow and heavy on its feet. */
    public static final ShapeshiftForms.Body BODY = new ShapeshiftForms.Body(20, 1, 2, 0, .4, .085, .6, .42);

    /** Each block wearer's stillness: where they were last tick, for how long, and the cell they settled in (or null). */
    private static final class Still {
        @Nullable Vec3 last;
        int ticks;
        @Nullable BlockPos cell;
        /** Watched Pot: off somewhere, and nobody's looking. */
        boolean sly;
    }

    private static final Map<UUID, Still> STILL = new HashMap<>();

    private ShapeshiftBlocks() {}

    /**
     * Whether a block can be worn: a whole, solid, opaque cube drawn from its model, with no block entity and nothing
     * flowing in it (stone, dirt, planks, logs, wool, ore, bricks). Glass, slabs, chests and the like are not.
     */
    public static boolean learnable(BlockGetter level, BlockPos pos, BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && !state.hasBlockEntity()
                && state.getRenderShape() == RenderShape.MODEL && state.getDestroySpeed(level, pos) >= 0
                && state.isCollisionShapeFullBlock(level, pos) && state.isSolidRender(level, pos);
    }

    /** Why {@code player} can't learn this block (a message key), or null if they can. */
    static @Nullable String refusal(ServerPlayer player, BlockPos pos, BlockState state) {
        if (!learnable(player.level(), pos, state)) return "block_unfit";
        return com.jayptucker.heroesevolved.mimicry.MimicryService.unlockLevel(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.SHAPESHIFTING_ID) < ShapeshiftForms.COMMON ? "too_big" : null;
    }

    /** The block the player is looking at within {@code reach}, or null. */
    static @Nullable BlockHitResult inSight(ServerPlayer player, double reach) {
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getViewVector(1).scale(reach)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    /** Whether the player can still see this block (nothing else in the way). */
    static boolean sees(ServerPlayer player, BlockPos pos) {
        BlockHitResult hit = player.level().clip(new ClipContext(player.getEyePosition(), Vec3.atCenterOf(pos),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    // ---- Holding still ----

    /** Whether this block wearer is settled now (drawn as a placed block). */
    public static boolean settled(ServerPlayer player) {
        Still s = STILL.get(player.getUUID());
        return s != null && s.cell != null;
    }

    /** The cell a settled block wearer sits in, or null. */
    public static @Nullable BlockPos cell(ServerPlayer player) {
        Still s = STILL.get(player.getUUID());
        return s == null ? null : s.cell;
    }

    /** How many ticks this block wearer has held still (for tests and the HUD). */
    public static int stillTicks(ServerPlayer player) {
        Still s = STILL.get(player.getUUID());
        return s == null ? 0 : s.ticks;
    }

    /** A settled block goes unnoticed by any mob that wasn't already hunting it when it settled. */
    static boolean unnoticed(ServerPlayer player, Mob mob) {
        ShapeshiftService.Morph m = ShapeshiftService.wearing(player);
        Still s = STILL.get(player.getUUID());
        return m != null && m.form.isBlock() && s != null && (s.cell != null || s.sly) && !m.hunters.containsKey(mob.getUUID());
    }

    /** Every tick a block form is worn: count the stillness, settle at three seconds, wake on any move. */
    static void tick(ShapeshiftService.Morph morph) {
        ServerPlayer player = morph.player;
        Still s = STILL.computeIfAbsent(player.getUUID(), id -> new Still());
        Vec3 now = player.position();
        boolean moved = s.last == null || now.distanceToSqr(s.last) > 1.0E-4;
        s.last = now;
        // Watched Pot: at a run while nobody's looking, and no time at all to be a block again when somebody does.
        boolean pot = ShapeHidden.knows(player, "watched_pot"), sly = pot && s.cell == null && !seen(player);
        if (sly != s.sly) { s.sly = sly; hurry(player, sly); }
        if (s.cell != null) {
            double dx = now.x - (s.cell.getX() + .5), dz = now.z - (s.cell.getZ() + .5), dy = now.y - s.cell.getY();
            // Position alone decides: the snap is a teleport, and until the client answers it the server may think the
            // body is off the ground. A jump or a fall still moves it out of the cell within a tick or two.
            if (dx * dx + dz * dz > DRIFT * DRIFT || Math.abs(dy) > DRIFT || player.isPassenger()) wake(player, s);
            return;
        }
        if (moved || !player.onGround() || player.isPassenger() || player.isSwimming() || player.isInWater()) { s.ticks = 0; return; }
        if (pot && !sly) s.ticks = Math.max(s.ticks, SETTLE_TICKS - 2);
        if (++s.ticks >= SETTLE_TICKS) settle(morph, s);
    }
    /** Whether anybody has their eyes on it: anything at all, facing it, with nothing in the way. */
    private static boolean seen(ServerPlayer player) {
        Vec3 middle = player.getBoundingBox().getCenter();
        return !player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, player.getBoundingBox().inflate(24), e -> e != player && e.isAlive() && !e.isSpectator()
                && (e instanceof Mob || e instanceof net.minecraft.world.entity.player.Player) && !(e instanceof ShapeDecoy)
                && e.getViewVector(1).dot(middle.subtract(e.getEyePosition()).normalize()) > .35 && e.hasLineOfSight(player)).isEmpty();
    }
    private static final net.minecraft.resources.ResourceLocation SLY = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, "watched_pot");
    private static void hurry(ServerPlayer player, boolean on) {
        var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(SLY);
        if (on) speed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(SLY, .9, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** Snaps the body into the grid cell it stands in, if it stands on a block's top and the cell is free. */
    private static void settle(ShapeshiftService.Morph morph, Still s) {
        ServerPlayer player = morph.player;
        int y = (int) Math.round(player.getY());
        // Standing on a slab, a path or snow: no cell lines up, so it waits (and tries again a second later).
        if (Math.abs(player.getY() - y) > .02) { s.ticks = SETTLE_TICKS - 20; return; }
        BlockPos cell = BlockPos.containing(player.getX(), y + .5, player.getZ());
        Vec3 centre = new Vec3(cell.getX() + .5, y, cell.getZ() + .5);
        EntityDimensions body = MorphBodies.dimensions(morph.type, Pose.STANDING);
        if (!player.level().noCollision(player, body.makeBoundingBox(centre).deflate(1.0E-4))
                || !player.level().getBlockState(cell.below()).isFaceSturdy(player.level(), cell.below(), net.minecraft.core.Direction.UP)) {
            s.ticks = SETTLE_TICKS - 20;
            return;
        }
        player.teleportTo(centre.x, centre.y, centre.z);
        if (player.position().distanceToSqr(centre) > 1.0E-6) player.setPos(centre);
        player.setDeltaMovement(Vec3.ZERO);
        s.cell = cell;
        s.last = player.position();
        // Hunters that watched it go still keep on; the rest lose it.
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(ShapeshiftService.HUNTER_SCAN),
                mob -> ShapeshiftService.targets(mob, player))) {
            if (mob.hasLineOfSight(player)) morph.hunters.put(mob.getUUID(), 0);
            else ShapeshiftService.lose(mob, player);
        }
        ShapeshiftService.resync(player);
        // Only the wearer hears it: the block's own settling click, quiet.
        BlockState state = morph.form.blockOrNull();
        if (state != null)
            player.playNotifySound(state.getSoundType().getPlaceSound(), SoundSource.PLAYERS, .35F, .8F);
        ShapeshiftService.say(player, "settled");
    }

    private static void wake(ServerPlayer player, Still s) {
        s.cell = null;
        s.ticks = 0;
        ShapeshiftService.resync(player);
    }

    /** Stops tracking stillness (the form ended or changed). */
    static void forget(ServerPlayer player) { if (STILL.remove(player.getUUID()) != null) hurry(player, false); }

    static void clear() { STILL.clear(); }

    /** Test hook: settle at once if the body can (as if three seconds had passed). */
    static boolean settleNow(ServerPlayer player) {
        ShapeshiftService.Morph m = ShapeshiftService.wearing(player);
        if (m == null || !m.form.isBlock()) return false;
        Still s = STILL.computeIfAbsent(player.getUUID(), id -> new Still());
        s.ticks = SETTLE_TICKS;
        settle(m, s);
        return s.cell != null;
    }
}
