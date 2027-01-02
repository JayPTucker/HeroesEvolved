package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** What the frozen city's moves ({@link FrozenCityMoves}) share: putting somebody somewhere, line of sight, and blocks in flight. */
final class SylarMoves {
    private SylarMoves() {}

    /** Moves anyone to {@code at}, test players included (their connection ignores teleports). */
    static void place(Entity e, Vec3 at) {
        if (e instanceof ServerPlayer p) {
            p.teleportTo(p.serverLevel(), at.x, at.y, at.z, p.getYRot(), p.getXRot());
            p.absMoveTo(at.x, at.y, at.z);
        } else e.teleportTo(at.x, at.y, at.z);
        e.fallDistance = 0;
    }

    /** The power somebody has (an empath's: the one in hand), for what he says and throws back. */
    static ResourceLocation power(ServerPlayer p) {
        return PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getValue().isUnlocked()).map(Map.Entry::getKey).orElse(null);
    }

    /** Whether {@code target}'s eyes or middle can be seen from {@code eye} (blocks in between are cover). */
    static boolean seenFrom(ServerLevel l, Entity looker, Vec3 eye, LivingEntity target) {
        for (Vec3 to : new Vec3[] {target.getEyePosition(), target.getBoundingBox().getCenter()}) {
            var hit = l.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, looker));
            if (hit.getType() == HitResult.Type.MISS) return true;
        }
        return false;
    }

    /** A block in flight: vanilla's display entity, never saved. */
    static final class Debris extends Display.BlockDisplay {
        Debris(ServerLevel level, BlockState state) {
            super(EntityType.BLOCK_DISPLAY, level);
            CompoundTag tag = new CompoundTag();
            tag.put("block_state", NbtUtils.writeBlockState(state));
            tag.putInt("teleport_duration", 2);
            tag.putFloat("view_range", 1.5F);
            CompoundTag transform = new CompoundTag();
            ListTag scale = new ListTag(), translation = new ListTag();
            for (int i = 0; i < 3; i++) { scale.add(FloatTag.valueOf(0.98F)); translation.add(FloatTag.valueOf(0.01F)); }
            transform.put("scale", scale); transform.put("translation", translation);
            ListTag rotation = new ListTag();
            for (float value : new float[] {0, 0, 0, 1}) rotation.add(FloatTag.valueOf(value));
            transform.put("left_rotation", rotation); transform.put("right_rotation", rotation.copy());
            tag.put("transformation", transform);
            readAdditionalSaveData(tag);
        }
        @Override public boolean shouldBeSaved() { return false; }
    }
}
