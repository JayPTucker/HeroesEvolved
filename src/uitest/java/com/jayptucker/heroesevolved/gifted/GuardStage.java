package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** A pad in the sky with one gifted monster on it, to photograph what it does about a blow and how it holds its arms. */
public final class GuardStage {
    private GuardStage() {}
    private static Vec3 pad = Vec3.ZERO;
    private static Mob mob;

    public static List<ResourceLocation> powers() {
        var out = new LinkedHashSet<ResourceLocation>();
        for (MobMoves.Move m : MobMoves.ALL) out.add(m.power());
        return new ArrayList<>(out);
    }
    /** Lays a lawn at {@code middle}. */
    public static void pad(ServerLevel w, BlockPos middle) {
        for (BlockPos b : BlockPos.betweenClosed(middle.offset(-14, -1, -14), middle.offset(14, -1, 14))) w.setBlock(b, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        pad = Vec3.atBottomCenterOf(middle);
    }
    /** Where the lens stands: further back for one that steps aside. */
    public static Vec3 lens(GuardGeometry.Kind kind) { return pad().add(kind == GuardGeometry.Kind.ASIDE ? new Vec3(1.6, 3, 7.4) : new Vec3(2.2, 2.3, 4.6)); }
    public static Vec3 pad() { return pad; }
    public static Vec3 at() { return mob == null ? pad : mob.position(); }
    public static void put(ServerLevel w, EntityType<? extends Mob> type, ResourceLocation power, LivingEntity by) {
        clear();
        mob = type.create(w);
        if (mob == null) return;
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        mob.getPersistentData().putBoolean(GiftedMobs.TOUCHED, true);
        mob.moveTo(pad.x, pad.y, pad.z, 0, 0);
        mob.setPersistenceRequired();
        mob.setNoAi(true);
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        if (type == EntityType.SKELETON) mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        w.addFreshEntity(mob);
        GiftedMobs.bestow(mob, power, Rarity.RARE, true, Gift.Origin.WILD, null, null);
        look(by);
    }
    private static void look(LivingEntity by) {
        mob.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, by.getEyePosition());
        mob.setYBodyRot(mob.getYRot());
        mob.yBodyRotO = mob.yRotO = mob.yHeadRotO = mob.getYRot();
    }
    public static void strike(LivingEntity by, boolean rested, float amount) {
        if (mob == null) return;
        if (rested) GiftedMobs.of(mob).guard.rested();
        mob.invulnerableTime = 0;
        mob.hurt(by instanceof ServerPlayer p ? mob.damageSources().playerAttack(p) : mob.damageSources().mobAttack(by), amount);
    }
    public static void cast(String move, LivingEntity at) {
        GiftedMobs.of(mob).start(MobMoves.byId(move), at);
        PreviewQuiet.check("CAST", GiftedMobs.of(mob).castingId().equals(move), "It casts " + move);
    }
    public static void clear() { if (mob != null) { GiftedMobs.cleanse(mob); mob.discard(); mob = null; } }
}
