package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.PanePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static com.jayptucker.heroesevolved.invisibility.ForceMoves.*;

/** The blocks somebody can stand on: a step in the air, and a bridge ({@link ForceGeometry#bridgeCell}). */
final class Bridges {
    private Bridges() {}

    /** Three by two under their feet, the way they face. */
    static boolean step(ServerPlayer p) {
        BlockPos under = BlockPos.containing(p.getX(), p.getY() - .6, p.getZ());
        ForceGeometry.Heading h = ForceGeometry.Heading.ofYaw(p.getYRot());
        List<BlockPos> cells = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x * h.x() + z * h.z() >= 0) cell(p, under.offset(x, 0, z), ForceGeometry.STEP_TICKS, cells);
        if (cells.isEmpty()) return false;
        Vec3 at = Vec3.atBottomCenterOf(under.above());
        Pane pane = new Pane(p, Pane.Kind.STEP, at, new Vec3(0, 1, 0), 3, 3, most(p), ForceGeometry.STEP_TICKS);
        pane.cells = List.copyOf(cells);
        Panes.put(pane);
        if (p.getY() < at.y || p.getDeltaMovement().y < 0) { Vec3 v = p.getDeltaMovement(); StyleMotion.push(p, new Vec3(v.x, .12, v.z)); }
        p.resetFallDistance();
        sound(p, at, SoundEvents.AMETHYST_BLOCK_STEP, 1, 1.5F);
        return true;
    }
    static boolean bridge(ServerPlayer p) {
        ForceGeometry.Heading heading = ForceGeometry.Heading.ofYaw(p.getYRot());
        double slope = ForceGeometry.bridgeSlope(heading, p.getXRot());
        BlockPos base = p.blockPosition();
        boolean grounded = p.onGround();
        Vec3 origin = new Vec3(base.getX() + .5 + (grounded ? heading.x() : 0), p.getY(), base.getZ() + .5 + (grounded ? heading.z() : 0));
        List<BlockPos> cells = new ArrayList<>();
        int length = 0;
        for (int i = 0; i < heading.steps(); i++) {
            BlockPos centre = ForceGeometry.bridgeCell(origin, heading, slope, i, 0);
            if (blocked(p, centre.above()) || blocked(p, centre.above(2))) break;
            for (int lane = -1; lane <= 1; lane++) cell(p, ForceGeometry.bridgeCell(origin, heading, slope, i, lane), ForceGeometry.BRIDGE_TICKS, cells);
            length = i + 1;
        }
        if (cells.isEmpty()) return false;
        Pane pane = new Pane(p, Pane.Kind.BRIDGE, origin, new Vec3(0, 1, 0), 3, 3, most(p), ForceGeometry.BRIDGE_TICKS);
        pane.end = ForceGeometry.bridgeEnd(origin, heading, slope, length);
        pane.cells = List.copyOf(cells);
        Panes.put(pane);
        pose(p, ArmPose.FORCE_STEPS, 14);
        sound(p, origin, SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.8F);
        p.resetFallDistance();
        return true;
    }
    // ---- Steps a block high, walked like a ramp
    private static final Set<ServerPlayer> STEPPING = new HashSet<>();
    private static final net.minecraft.resources.ResourceLocation STEP_ID = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, "force_bridge_step");
    static boolean stepping(ServerPlayer p) { return STEPPING.contains(p); }
    static void tick(long time) {
        if (time % 5 != 0) return;
        Set<ServerPlayer> on = new HashSet<>();
        for (Pane q : Panes.standing()) {
            if (q.cells.isEmpty()) continue;
            AABB box = new AABB(q.cells.getFirst());
            for (BlockPos cell : q.cells) box = box.minmax(new AABB(cell));
            on.addAll(q.level.getEntitiesOfClass(ServerPlayer.class, box.inflate(.5, 0, .5).expandTowards(0, 2, 0), p -> ForceFieldService.friend(q.owner, p)));
            if (q.kind == Pane.Kind.BRIDGE) for (ServerPlayer runner : on) ForceHidden.racetrack(q, runner);
        }
        for (ServerPlayer p : List.copyOf(STEPPING)) if (!on.contains(p)) off(p);
        for (ServerPlayer p : on) {
            var step = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT);
            if (step == null) continue;
            step.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(STEP_ID, .5, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
            STEPPING.add(p);
        }
    }
    static void off(ServerPlayer p) {
        var step = STEPPING.remove(p) ? p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT) : null;
        if (step != null) step.removeModifier(STEP_ID);
    }
    static void clear() { for (ServerPlayer p : List.copyOf(STEPPING)) off(p); }

    private static void cell(ServerPlayer p, BlockPos at, int ticks, List<BlockPos> cells) {
        if (com.jayptucker.heroesevolved.cryo.TemporaryBlocks.place(p.serverLevel(), at, net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState(), ticks + 40, p)) cells.add(at.immutable());
    }
    private static boolean blocked(ServerPlayer p, BlockPos at) {
        return !p.level().getBlockState(at).getCollisionShape(p.level(), at).isEmpty() && !com.jayptucker.heroesevolved.cryo.TemporaryBlocks.isTemporary(p.serverLevel(), at);
    }
}
