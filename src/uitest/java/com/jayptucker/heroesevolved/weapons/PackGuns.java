package com.jayptucker.heroesevolved.weapons;

import com.tacz.guns.api.TimelessAPI;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Every gun the pack has, for the checks that fire them ({@code forcefield/FieldPackCheck}). */
public final class PackGuns {
    private PackGuns() {}
    public static List<ResourceLocation> all() { return TimelessAPI.getAllCommonGunIndex().stream().map(java.util.Map.Entry::getKey).sorted().toList(); }
    public static ItemStack gun(ResourceLocation id) { return TaczLink.gun(id, 30, false); }
    public static ItemStack ammo(ResourceLocation id, int count) { return TaczLink.ammo(id, count); }
    public static void draw(LivingEntity who) { TaczLink.draw(who); }
    public static String shoot(LivingEntity who, float pitch, float yaw) { TaczLink.bolt(who); return TaczLink.shoot(who, pitch, yaw); }
}
