package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Hard mode (Trello #257): when the Wither is beaten for the first time in a world, the star that bursts in it does not
 * stay in the Ossuary. Its light falls on the Overworld ({@link Piece#WITHER_SCATTER}, seen by everyone there, and by the
 * fighters when they come home), and from then on a monster of the Overworld that spawns on its own (the kinds in the
 * {@link #MAY_BE_TOUCHED} tag: zombies, skeletons and their kin, witches) sometimes rises with a power in it
 * ({@code witherTouchedChance}). It is a gifted mob like any other ({@link GiftedMobs#bestow}, origin
 * {@link Gift.Origin#TOUCHED}); it is the one exception to "powers belong to people" ({@link GiftedMobs#mayCarry}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class WitherTouch {
    /** The monsters the scattered light may wake. A modpack can add its own. */
    public static final TagKey<EntityType<?>> MAY_BE_TOUCHED =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "wither_touchable"));
    /** Fighters who were in the Ossuary when it burst: they see the light fall when they come home. */
    private static final Set<UUID> AWAY = new HashSet<>();

    private WitherTouch() {}

    /** Whether the Wither's light has been scattered in this world (hard mode). */
    public static boolean scattered(MinecraftServer server) { return WitherData.get(server).scattered(); }

    /** The Wither has been beaten for the first time: its light falls on the Overworld. */
    public static void scatter(MinecraftServer server) {
        Component line = Component.translatable("wither.heroesevolved.scattered").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(line);
            if (p.level().dimension() == Level.OVERWORLD) show(p);
            else AWAY.add(p.getUUID());
        }
    }

    /** The light falling, drawn round {@code p} alone (everyone sees their own sky). */
    static void show(ServerPlayer p) {
        PacketDistributor.sendToPlayer(p, new SetPiecePayload(Piece.WITHER_SCATTER.ordinal(), p.position(), p.position().add(0, 1, 0), 1, -1,
                p.getRandom().nextInt(), 0));
        p.serverLevel().playSound(null, p.getX(), p.getY() + 20, p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.AMBIENT, 1.5F, .5F);
        p.serverLevel().playSound(null, p.getX(), p.getY() + 20, p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.AMBIENT, 2F, .6F);
    }

    @SubscribeEvent
    public static void home(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getTo() == Level.OVERWORLD && event.getEntity() instanceof ServerPlayer p && AWAY.remove(p.getUUID())) {
            p.sendSystemMessage(Component.translatable("wither.heroesevolved.scattered.home").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
            show(p);
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { AWAY.clear(); }

    /**
     * {@code mob}'s roll as it spawns (from {@link GiftedMobs#join}, before its own rule): true if the light woke a power
     * in it. Marks it rolled either way, so it rolls once.
     */
    public static boolean roll(Mob mob) {
        var data = mob.getPersistentData();
        if (data.getBoolean(GiftedMobs.ROLLED) || data.getBoolean(GiftedMobs.FOLLOWER)) return false;
        if (!(mob.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return false;
        if (!mob.getType().is(MAY_BE_TOUCHED) || mob.getSpawnType() != MobSpawnType.NATURAL || !scattered(level.getServer())) return false;
        if (!com.jayptucker.heroesevolved.events.WorldEvent.WITHER_TOUCHED.on(level)) return false;
        data.putBoolean(GiftedMobs.ROLLED, true);
        if (mob.getRandom().nextDouble() >= HeroesEvolvedConfig.COMMON.witherTouchedChance.get()) return false;
        return touch(mob, GiftedMobs.randomPower(mob.getRandom()), rarity(mob.getRandom())) != null;
    }

    /** Wakes a power in {@code mob} with the Wither's light (also the admin's way). */
    public static GiftedMob touch(Mob mob, ResourceLocation power, Rarity rarity) {
        mob.getPersistentData().putBoolean(GiftedMobs.TOUCHED, true);
        return GiftedMobs.bestow(mob, power, rarity, true, Gift.Origin.TOUCHED, null, null);
    }

    /** Most are Uncommon, a quarter Rare, one in twenty an Epic mini-boss; never Mythic. */
    public static Rarity rarity(RandomSource random) {
        int r = random.nextInt(100);
        return r < 70 ? Rarity.UNCOMMON : r < 95 ? Rarity.RARE : Rarity.EPIC;
    }

    /** One line for the admin console. */
    public static String status(MinecraftServer server) {
        return scattered(server) ? "Its light is scattered (hard mode): Overworld monsters spawning on their own may rise with a power."
                : "Its light is not scattered yet: no monster carries a power until the Wither is first beaten.";
    }
}
