package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * What a renegade's fight is worth ({@link RenegadeFight}), on top of every gifted mob's prize
 * ({@code GiftedMobs.reward}): Helixite shards by its rarity, the world's difficulty and how far the fight went, the same
 * whether it was ended or the person inside was brought back (saving them is never the poorer choice), and a first time
 * for each power that a player ends or saves one is worth half as much again and a burst of experience. A renegade
 * made by an admin gives nothing extra. Renegades come only from sieges and Company raids, so there is no farm to run.
 */
public final class RenegadeLoot {
    /** Kept through death (Forge's persisted tag), one entry per power. */
    static final String FIRSTS = HeroesEvolved.MOD_ID + "_renegade_firsts";
    public static final int FIRST_EXPERIENCE = 120;

    private RenegadeLoot() {}

    /** Shards for {@code g}: 2 for an Uncommon, 2 more a rarity, one more on Hard, one more if it reached its breaking. */
    public static int shards(GiftedMob g) {
        int n = 2 + 2 * g.gift.rarity().ordinal();
        if (g.mob.level().getDifficulty() == net.minecraft.world.Difficulty.HARD) n++;
        if (g.fight != null && g.fight.phase() >= 3) n++;
        return n;
    }

    /** Ended ({@code saved} false) or brought back by {@code by}: the shards, and the first-time bonus. */
    static void award(GiftedMob g, Player by, boolean saved) {
        if (g == null || g.fight == null || g.gift.origin() == Gift.Origin.ADMIN || !(g.mob.level() instanceof ServerLevel level)) return;
        Mob mob = g.mob;
        int n = shards(g);
        boolean first = by instanceof ServerPlayer p && first(p, g.gift.power().toString());
        if (first) n += (n + 1) / 2;
        mob.spawnAtLocation(new ItemStack(ModItems.HELIXITE_SHARD.get(), n));
        // Everyone who fought it, and whoever ended it, meets the next renegade a step harder (combat/BossRematch).
        java.util.Set<ServerPlayer> fought = new java.util.LinkedHashSet<>();
        for (ServerPlayer p : g.near(RenegadeGeometry.PARTY_REACH)) if (!p.isCreative() && !p.isSpectator()) fought.add(p);
        if (by instanceof ServerPlayer p && !p.isCreative()) fought.add(p);
        for (ServerPlayer p : fought) com.jayptucker.heroesevolved.combat.BossRematch.won(p, com.jayptucker.heroesevolved.combat.BossRematch.Boss.RENEGADE);
        if (first && by instanceof ServerPlayer p) {
            ExperienceOrb.award(level, p.position(), FIRST_EXPERIENCE);
            p.sendSystemMessage(Component.literal("The first " + g.gift.powerName() + " renegade you've " + (saved ? "brought back" : "stopped")
                    + ". Its gift leaves more of itself behind.").withStyle(ChatFormatting.GOLD));
        }
    }

    /** Whether this is {@code player}'s first renegade of {@code power}; records it. */
    static boolean first(ServerPlayer player, String power) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        ListTag list = persisted.getList(FIRSTS, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) if (list.getString(i).equals(power)) return false;
        list.add(StringTag.valueOf(power));
        persisted.put(FIRSTS, list);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        return true;
    }

    /** Admin and tests: forgets {@code player}'s firsts. */
    public static void forget(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persisted.remove(FIRSTS);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }
}
