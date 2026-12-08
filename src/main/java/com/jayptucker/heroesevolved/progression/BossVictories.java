package com.jayptucker.heroesevolved.progression;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A skill point for the first defeat of each kind of boss, ours or any other mod's (Trello #234), up to
 * {@link PowerJourney#MAX_BOSS_POINTS}. The one question is {@link #kind}: which bosses count and what makes two of them
 * the same kind. Everyone who hurt the boss in its fight shares the victory, not only whoever struck last.
 *
 * <ul>
 *   <li>Any type in {@code #heroesevolved:skill_point_bosses}: every mod's {@code #c:bosses} (the Ender Dragon, the
 *   Wither, Cataclysm, Twilight Forest, the Aether, Iron's Spells...), the Warden, and the big bosses of mods that don't
 *   tag theirs. One kind per entity type.</li>
 *   <li>Never a type in {@code #heroesevolved:no_skill_point}: our boss-tagged things that are no boss of their own
 *   (a great meteor, a Seal Knot, a Hunger Heart), so a pack can switch any other off too.</li>
 *   <li>Apotheosis's invaders are ordinary mobs with boss affixes and come in five rarities; only the very top (Mythic,
 *   and Ancient where a pack adds it) counts, one kind per rarity. Its elites never count.</li>
 *   <li>Our own gifted mobs the same way: only a Mythic one, as one kind.</li>
 * </ul>
 * Mobs from spawn eggs, dispensers and commands earn nothing, so a creative egg can't hand out points.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BossVictories {
    public static final TagKey<EntityType<?>> COUNTED = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "skill_point_bosses"));
    public static final TagKey<EntityType<?>> NOT_COUNTED = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "no_skill_point"));
    /** Apotheosis's own marks on an invader (its "boss") and its rarity's id, read without touching its classes. */
    static final String APOTHEOSIS_BOSS = "apoth.boss", APOTHEOSIS_RARITY = "apoth.boss.rarity";
    /** The Apotheosis rarities high enough to count. */
    public static final Set<String> APOTHEOSIS_TOP = Set.of("apotheosis:mythic", "apotheosis:ancient");
    /** Who hurt the boss in this fight, kept on the boss so an unloaded chunk or a restart keeps them. */
    public static final String FIGHTERS = "heroesevolved_boss_fighters";
    private static final int MOST_FIGHTERS = 32;

    private BossVictories() {}

    /** The kind of boss {@code entity} is, for a skill point, or null if defeating it earns none. */
    public static String kind(LivingEntity entity) {
        if (entity instanceof Player) return null;
        EntityType<?> type = entity.getType();
        if (type.is(NOT_COUNTED)) return null;
        if (entity instanceof Mob mob && mob.getSpawnType() != null) {
            switch (mob.getSpawnType().name()) {
                case "SPAWN_EGG", "DISPENSER", "COMMAND", "BREEDING" -> { return null; }
                default -> { }
            }
        }
        var data = entity.getPersistentData();
        if (data.getBoolean(APOTHEOSIS_BOSS)) {
            String rarity = data.getString(APOTHEOSIS_RARITY);
            return APOTHEOSIS_TOP.contains(rarity) ? rarity + "_invader" : null;
        }
        Gift gift = Gift.read(entity);
        if (gift != null && gift.evil() && gift.rarity() == Rarity.MYTHIC) return HeroesEvolved.MOD_ID + ":gifted_mythic";
        return type.is(COUNTED) ? BuiltInRegistries.ENTITY_TYPE.getKey(type).toString() : null;
    }

    /**
     * Records a defeat of {@code kind} for {@code player}: a skill point if it is a new kind and bosses have points
     * left. Returns true if it gave a point.
     */
    public static boolean defeated(ServerPlayer player, String kind, Component name) {
        PowerJourney journey = player.getData(ModDataAttachments.POWER_JOURNEY);
        if (journey.bosses().contains(kind)) return false;
        boolean point = journey.bossPoints() < PowerJourney.MAX_BOSS_POINTS;
        PowerJourney next = journey.defeat(kind);
        if (next == journey) return false;
        player.setData(ModDataAttachments.POWER_JOURNEY, next);
        player.sendSystemMessage(Component.literal("Boss defeated: ").append(name.copy())
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        if (point) {
            player.sendSystemMessage(Component.literal(" + 1 skill point for your power (" + next.bossPoints() + " of "
                    + PowerJourney.MAX_BOSS_POINTS + " from bosses)").withStyle(ChatFormatting.AQUA));
            player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7F, 1.3F);
        }
        SkillTreeService.sync(player);
        return point;
    }

    /** Everyone who hurt the boss in this fight, kept on the boss. */
    @SubscribeEvent
    public static void hurt(LivingDamageEvent.Post event) {
        LivingEntity boss = event.getEntity();
        if (boss.level().isClientSide || !(event.getSource().getEntity() instanceof ServerPlayer player) || kind(boss) == null) return;
        ListTag fighters = boss.getPersistentData().getList(FIGHTERS, Tag.TAG_INT_ARRAY);
        var mark = NbtUtils.createUUID(player.getUUID());
        if (fighters.contains(mark) || fighters.size() >= MOST_FIGHTERS) return;
        fighters.add(mark);
        boss.getPersistentData().put(FIGHTERS, fighters);
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        LivingEntity boss = event.getEntity();
        if (boss.level().isClientSide || boss.level().getServer() == null) return;
        String kind = kind(boss);
        if (kind == null) return;
        // Whoever struck last (a slam, a fall, a fire) and everyone who hurt it, once each.
        Set<ServerPlayer> winners = new LinkedHashSet<>();
        if (event.getSource().getEntity() instanceof ServerPlayer direct) winners.add(direct);
        else if (boss.getKillCredit() instanceof ServerPlayer credited) winners.add(credited);
        for (Tag mark : boss.getPersistentData().getList(FIGHTERS, Tag.TAG_INT_ARRAY)) {
            UUID id = NbtUtils.loadUUID(mark);
            ServerPlayer fighter = boss.level().getServer().getPlayerList().getPlayer(id);
            if (fighter != null) winners.add(fighter);
        }
        boss.getPersistentData().remove(FIGHTERS);
        Component name = boss.hasCustomName() ? boss.getDisplayName() : boss.getType().getDescription();
        for (ServerPlayer winner : winners) if (!winner.isSpectator()) defeated(winner, kind, name);
    }
}
