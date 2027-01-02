package com.jayptucker.heroesevolved.nights;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.MobScaling;
import com.jayptucker.heroesevolved.dungeon.DungeonData;
import com.jayptucker.heroesevolved.events.WorldEvent;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Deed;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The light the hole tore out came down in the new world too, and some of it woke in its monsters
 * (docs/volume-two-chapter-one.md, "Creatures carrying old powers"). About once a night, near each group of players, a zombie, a
 * skeleton or a witch (the kinds the Wither's light may wake, {@link WitherTouch#MAY_BE_TOUCHED}) is out there with one of
 * the old powers in it, glowing in that power's colour so it is seen from far off ({@code GiftArt}). The powers this world's
 * own players lost come first. Each has a piece of fallen light on it ({@link FallenLightItem}).
 * <p>
 * It is a gifted mob like any other, of origin {@link Gift.Origin#FALLEN}. In the town's story there are none before the
 * tracker. The switch is {@link WorldEvent#FALLEN_LIGHT}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class FallenLight {
    /** The monsters that may carry a power here. A modpack can add its own. */
    public static final net.minecraft.tags.TagKey<EntityType<?>> MAY_CARRY = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, "may_carry_fallen_light"));
    /** How far off one turns up, and how far from everybody it is forgotten. */
    static final double NEAR = 40, FAR = 60, FORGOTTEN = 150;
    /** Ticks after somebody is first out here before one may, at the soonest; and from one to the next. */
    static final int FIRST = 1_200, NEXT = 18_000;
    /** The average Power Level of a group from which a mini-boss may carry one. */
    static final int HARDER = 8;

    private FallenLight() {}

    /** Whether there may be any out there yet. */
    static boolean may(ServerLevel world) {
        return WorldEvent.FALLEN_LIGHT.on(world) && (!Reborn.on(world.getServer()) || Reborn.from(world.getServer(), Beat.TRACKER));
    }

    /** One look round: whoever is due one gets it, and those everybody has left behind go. */
    static void look(ServerLevel world) {
        for (GiftedMob g : GiftedMobs.all()) if (is(g.mob()) && g.mob().level() == world
                && world.players().stream().noneMatch(p -> !p.isSpectator() && p.distanceToSqr(g.mob()) < FORGOTTEN * FORGOTTEN)) g.mob().discard();
        if (!Nights.dark(Nights.hour(world)) || !may(world)) return;
        NightsData data = NightsData.get(world.getServer());
        long now = Days.clock(world);
        for (List<ServerPlayer> group : Nights.groups(world)) {
            boolean due = true;
            for (ServerPlayer p : group) {
                Long at = data.light.get(p.getUUID());
                // (A clock an admin set back doesn't put it off for weeks.)
                if (at == null || at - now > 2L * NEXT) { data.light.put(p.getUUID(), at = now + FIRST + world.random.nextInt(FIRST)); data.setDirty(); }
                due &= now >= at;
            }
            if (due && spawn(world, group, null) != null) for (ServerPlayer p : group) data.light.put(p.getUUID(), now + NEXT + world.random.nextInt((int) Days.DAY / 2));
        }
    }

    /** Whether {@code e} is one of them. */
    public static boolean is(Entity e) { Gift g = e instanceof Mob ? Gift.read(e) : null; return g != null && g.origin() == Gift.Origin.FALLEN; }

    /** One of them near {@code group}, with {@code power} or whichever is next to come back; null if there is nowhere for it, or they are in a town. */
    static @Nullable Mob spawn(ServerLevel world, List<ServerPlayer> group, @Nullable ResourceLocation power) {
        ServerPlayer lead = group.get(world.random.nextInt(group.size()));
        if (Nights.sheltered(world, lead.blockPosition()) || NightGround.deep(world, lead.blockPosition())) return null;
        List<Vec3> at = NightGround.side(world, lead.position(), 1, NEAR, FAR, 200, to -> world.getMaxLocalRawBrightness(BlockPos.containing(to), 10) < 8);
        return at.isEmpty() ? null : wake(world, at.getFirst(), group, power);
    }

    /** One of them at {@code at}. */
    public static @Nullable Mob wake(ServerLevel world, Vec3 at, List<ServerPlayer> group, @Nullable ResourceLocation power) {
        BlockPos cell = BlockPos.containing(at);
        Mob mob = kind(world, cell).create(world);
        if (mob == null) return null;
        mob.moveTo(at.x, at.y, at.z, world.random.nextFloat() * 360, 0);
        // (Nothing else rolls a power for it, and no rider comes with it.)
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        mob.getPersistentData().putBoolean(GiftedMobs.TOUCHED, true);
        mob.finalizeSpawn(world, world.getCurrentDifficultyAt(cell), MobSpawnType.EVENT, null);
        if (mob.isPassenger()) mob.stopRiding();
        if (mob.isBaby()) mob.setBaby(false);
        NightsData data = NightsData.get(world.getServer());
        ResourceLocation which = power != null ? power : next(DungeonData.get(world.getServer()).lost(), data, world.random);
        if (data.woken.add(which.toString())) data.setDirty();
        GiftedMobs.bestow(mob, which, rarity(world.random, MobScaling.average(group)), true, Gift.Origin.FALLEN, null, null);
        MobScaling.keepPace(mob);
        return world.addFreshEntity(mob) ? mob : null;
    }

    /** The next old power to come back: one these players lost that hasn't yet, or any of those, or any at all. */
    static ResourceLocation next(List<ResourceLocation> lost, NightsData data, RandomSource random) {
        List<ResourceLocation> still = lost.stream().filter(p -> !data.woken.contains(p.toString())).toList(), from = still.isEmpty() ? lost : still;
        return from.isEmpty() ? GiftedMobs.randomPower(random) : from.get(random.nextInt(from.size()));
    }

    static Rarity rarity(RandomSource random, float level) {
        int roll = random.nextInt(100);
        // Most are Uncommon, a quarter Rare, one in twenty an Epic mini-boss; never Mythic.
        Rarity r = roll < 70 ? Rarity.UNCOMMON : roll < 95 ? Rarity.RARE : Rarity.EPIC;
        return r.boss() && level < HARDER ? Rarity.RARE : r;
    }

    /** One of the kinds that live here anyway and may carry a power; a zombie if none do. */
    private static EntityType<? extends Mob> kind(ServerLevel world, BlockPos at) {
        List<EntityType<?>> here = new ArrayList<>();
        for (var s : world.getBiome(at).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap()) if (s.type.is(MAY_CARRY)) here.add(s.type);
        @SuppressWarnings("unchecked") EntityType<? extends Mob> one = here.isEmpty() ? EntityType.ZOMBIE : (EntityType<? extends Mob>) here.get(world.random.nextInt(here.size()));
        return one;
    }

    // ------------------------------------------------------------------
    // The piece
    // ------------------------------------------------------------------

    /** Whoever brought one down (not the sun) finds it. */
    @SubscribeEvent
    public static void drops(LivingDropsEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel world) || !event.isRecentlyHit() || !is(event.getEntity())) return;
        event.getDrops().add(piece(world, event.getEntity().position().add(0, .6, 0)));
    }
    /** A piece lying at {@code at}, not in the world yet: it can't be missed. */
    public static ItemEntity piece(ServerLevel world, Vec3 at) {
        ItemEntity item = new ItemEntity(world, at.x, at.y, at.z, new ItemStack(ModItems.FALLEN_LIGHT.get()));
        item.setDefaultPickUpDelay();
        item.setGlowingTag(true);
        item.setUnlimitedLifetime();
        return item;
    }

    /** One of them has it back: that counts for everybody who was there. */
    @SubscribeEvent
    public static void taken(ItemEntityPickupEvent.Post event) {
        if (!event.getOriginalStack().is(ModItems.FALLEN_LIGHT.get()) || !(event.getPlayer() instanceof ServerPlayer p) || p.level().dimension() != com.jayptucker.heroesevolved.newworld.NewWorld.WORLD) return;
        for (ServerPlayer near : p.serverLevel().players()) if (near.distanceToSqr(p) < Nights.TOGETHER * Nights.TOGETHER) Reborn.credit(near, Deed.LIGHT);
    }
}
