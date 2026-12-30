package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What nobody tells them the ground can do ({@link Techniques}): Cork, Time Capsule, Soft Landing and Sandwich; the rest are where they happen. */
final class GeoHidden {
    private static final String CAPSULE = "heroesevolved_time_capsule";
    private static final Map<Pits.Pit, Slab> CORKS = new HashMap<>();
    static final int CORKED = 120;

    private GeoHidden() {}

    static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.PHASING_ID, technique); }

    /** A boulder in the top of a hole with somebody in it: they are in there for six seconds, or until it is shut on them. */
    static void cork(Pits.Pit pit, BlockState block) {
        for (LivingEntity t : pit.inside()) DensityService.atLeast(t, CORKED);
        pit.until = Math.max(pit.until, pit.owner.getServer().overworld().getGameTime() + CORKED);
        Vec3 at = pit.middle();
        if (!CORKS.containsKey(pit)) CORKS.put(pit, Slab.one(pit.level, block, at.add(0, .1, 0), (float) Math.min(2, Math.sqrt(pit.cells.size()) + .1), .55F));
        GeoMoves.after(pit.owner, CORKED, () -> uncork(pit));
        GeoMoves.sound(pit.owner, at, SoundEvents.DEEPSLATE_PLACE, 1.4F, .4F);
    }
    static void uncork(Pits.Pit pit) { Slab s = CORKS.remove(pit); if (s != null) s.discard(); }

    /** Something left in a hole that is put back with care: it is in the ground there, and theirs. */
    static void buried(Pits.Pit pit) {
        ServerPlayer p = pit.owner;
        CompoundTag mine = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (mine.contains(CAPSULE)) return;
        for (BlockPos c : pit.cells) for (ItemEntity item : pit.level.getEntitiesOfClass(ItemEntity.class, new AABB(c).expandTowards(0, -pit.depth, 0))) {
            if (!item.isAlive() || item.getItem().isEmpty() || !find(p, "time_capsule")) continue;
            CompoundTag tag = new CompoundTag();
            tag.put("item", item.getItem().save(p.registryAccess()));
            tag.putLong("at", c.asLong());
            tag.putString("level", pit.level.dimension().location().toString());
            mine.put(CAPSULE, tag);
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG, mine);
            GeoMoves.say(p, "geo.heroesevolved.buried", item.getItem().getHoverName());
            item.discard();
            return;
        }
    }
    /** They have opened the ground in the same place. */
    static void unearthed(Pits.Pit pit) {
        ServerPlayer p = pit.owner;
        CompoundTag mine = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG), tag = mine.getCompound(CAPSULE);
        if (tag.isEmpty() || !tag.getString("level").equals(pit.level.dimension().location().toString()) || !pit.cells.contains(BlockPos.of(tag.getLong("at")))) return;
        mine.remove(CAPSULE);
        ItemStack stack = ItemStack.parseOptional(p.registryAccess(), tag.getCompound("item"));
        Vec3 at = Vec3.atBottomCenterOf(BlockPos.of(tag.getLong("at")).above());
        ItemEntity item = new ItemEntity(pit.level, at.x, at.y + .2, at.z, stack, 0, .3, 0);
        item.setTarget(p.getUUID());
        pit.level.addFreshEntity(item);
        GeoMoves.sound(p, at, SoundEvents.ROOTED_DIRT_BREAK, 1, 1.2F);
    }

    /** From a long way up into a hole of their own: the ground gives, and throws them two thirds of the way back. */
    static boolean landed(ServerPlayer p, float fell) {
        if (fell < 8) return false;
        Pits.Pit pit = Pits.at(p.serverLevel(), p.position(), .3);
        if (pit == null || pit.owner != p || !find(p, "soft_landing")) return false;
        double up = Math.min(2.4, Math.sqrt(.16 * fell * .67) * 1.12);
        GeoMoves.after(p, 1, () -> { StyleMotion.push(p, p.getDeltaMovement().multiply(1, 0, 1).add(0, up, 0)); StyleMotion.cushion(p, 120); });
        GeoMoves.sound(p, p.position(), SoundEvents.SLIME_BLOCK_FALL, 1, .5F);
        GeoMoves.dust(p.serverLevel(), pit.was.get(pit.cells.get(0)), p.position().add(0, 1, 0), 24, .8);
        return true;
    }

    /** Somebody else's wall is standing opposite, facing this one: they go and meet it. */
    static void sandwich(ServerPlayer p, Earthworks.Construct wall, Vec3 mid) {
        for (Earthworks.Construct k : List.copyOf(Earthworks.all())) {
            if (k.owner == p || k.shape != Earthworks.Shape.WALL || k.shoving || k.crumbling || k.level != wall.level || k.facing != wall.facing.getOpposite() || !Allies.allied(p, k.owner)) continue;
            Vec3 other = Earthworks.middle(k), to = other.subtract(mid).multiply(1, 0, 1);
            Vec3 way = Vec3.atLowerCornerOf(wall.facing.getNormal());
            double along = to.dot(way);
            if (along < 2 || along > 16 || to.subtract(way.scale(along)).length() > 2.5) continue;
            find(p, "sandwich"); find(k.owner, "sandwich");
            int steps = (int) Math.ceil(along / 2);
            GeoMoves.after(p, 8, () -> { Earthworks.ram(wall, steps, GeoMoves.damage(p, 7)); Earthworks.ram(k, steps, GeoMoves.damage(k.owner, 7)); });
            GeoMoves.sound(p, mid, SoundEvents.WARDEN_DIG, 1.4F, .6F);
            return;
        }
    }

    static void forget(ServerPlayer p) { for (Pits.Pit pit : List.copyOf(CORKS.keySet())) if (pit.owner == p) uncork(pit); }
    static void clear() { CORKS.values().forEach(Slab::discard); CORKS.clear(); }
}
