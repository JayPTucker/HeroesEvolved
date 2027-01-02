package com.jayptucker.heroesevolved.travel;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Renegades;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.radio.BandChatter;
import com.jayptucker.heroesevolved.village.Growth;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Refugees: a family (two or three villagers, one with a gift) whose home is gone, on the road to a village. Walk them
 * in past whatever is out there and they settle, the gifted one its guardian.
 */
public final class Refugees extends Party {
    final List<Villager> family = new ArrayList<>();
    ResourceLocation gift;
    ServerPlayer met;
    boolean settled;

    private Refugees(ServerLevel level, Vec3 start, BlockPos bell) { super(level, start, bell); }

    @Override public Party.Kind kind() { return Party.Kind.REFUGEES; }
    public List<Villager> family() { return List.copyOf(family); }
    public boolean settled() { return settled; }

    static Refugees start(ServerLevel level, Vec3 at, BlockPos bell) {
        Refugees r = new Refugees(level, at, bell);
        int n = 2 + level.random.nextInt(2);
        for (int i = 0; i < n; i++) {
            Villager v = EntityType.VILLAGER.create(level);
            if (v == null) return null;
            v.moveTo(at.x + i, at.y, at.z, 0, 0);
            v.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
            if (i == n - 1) v.setBaby(true);
            v = Travellers.add(level, v);
            if (v == null) return null;
            r.family.add(v);
            r.members.add(v);
        }
        do r.gift = GiftedMobs.randomPower(level.random);
        while (r.gift.equals(ModAbilities.RADIATION_ID));
        GiftedVillagers.give(r.family.getFirst(), r.gift);
        return r;
    }

    @Override String intro() { return "A family is running down the road toward " + village + ", looking back over their shoulders."; }

    @Override void met(ServerPlayer p) {
        if (met != null) return;
        met = p;
        Mob lead = lead();
        if (lead != null) Shouts.say(level, lead, "Please, how much further is it?", 100);
    }

    /** They hurry: nobody wants to be out here after dark. */
    @Override void walk() {
        for (Mob m : members) if (m.isAlive() && !m.isRemoved()) goTo(m, slot(m, 0), 0.75F);
    }

    /**
     * They made it: they belong to the village now, and the one with a gift guards it. Walking them in
     * is a trouble beaten, remembered and thanked by the one rule (VillageMemory.record, VillageThanks): saved if all of
     * them made it, hit if some were lost; whoever met them on the road brought them in.
     */
    @Override void arrive() {
        settled = true;
        int alive = 0;
        for (Villager v : family) {
            if (!v.isAlive() || v.isRemoved()) continue;
            alive++;
            Travellers.release(v, false);
            com.jayptucker.heroesevolved.village.Settlers.takeIn(level, bell, v);
            if (GiftedVillagers.gift(v) != null) Renegades.guard(v, gift, bell);
        }
        Growth.sheltered(level, bell);
        List<ServerPlayer> there = near(24);
        // Whoever met them on the road; else whoever is nearest them now.
        ServerPlayer hero = met != null && there.contains(met) ? met
                : there.stream().min(java.util.Comparator.comparingDouble(p -> p.position().distanceToSqr(center))).orElse(null);
        VillageMemory.record(level, bell, "the family off the road", alive == family.size() ? VillageMemory.Outcome.SAVED : VillageMemory.Outcome.HIT,
                hero, there, alive, family.size());
        for (ServerPlayer p : there)
            p.sendSystemMessage(Component.literal("The family reaches " + village + ". They're safe.").withStyle(ChatFormatting.GREEN));
        BandChatter.news(level, bell, village + " took in a family off the road. Make them welcome.", 24_000);
        over();
    }

    @Override boolean lost() {
        for (Villager v : family) if (v.isAlive() && !v.isRemoved()) return false;
        return true;
    }

    @Override void fell() {
        if (settled) return;
        for (ServerPlayer p : near(64)) p.sendSystemMessage(Component.literal("None of them made it.").withStyle(ChatFormatting.GRAY));
        BandChatter.news(level, bell, "They say a family never made it to " + village + ". Mind the road.", 24_000);
    }
}
