package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.village.overload.Overloads;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Set;

/**
 * Where villagers come from, and what may replace one. Minecraft Comes Alive (optional) turns vanilla villagers into its
 * own humans as they spawn; its humans extend {@link Villager}, so {@code instanceof Villager} and
 * {@code getEntitiesOfClass(Villager.class, ...)} are already the right question everywhere. What needs one place is the
 * spawning:
 * <ul>
 *   <li>{@link #actor} makes a scripted body (a story scene's cast), which is always vanilla and which MCA leaves alone.
 *   <li>{@link #enter} puts an ordinary villager in the world, as MCA's human when MCA is there, keeping their UUID, data
 *       and gift. Use what it returns: it may be a different object.
 * </ul>
 * Only {@code compat/mca} touches MCA's classes, through {@link Bridge}. Without MCA both are plain vanilla spawning.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Villagers {
    /** On every scripted body made by {@link #actor}. */
    public static final String ACTOR_TAG = HeroesEvolved.MOD_ID + "_actor";

    /** Casts saved by worlds older than {@link #ACTOR_TAG}: they carry only their own scene's tag. */
    private static final Set<String> SCENE_TAGS = Set.of("heroesevolved_story_actor", "heroesevolved_last_day",
            "heroesevolved_avenue", "heroesevolved_pod_sleeper", "heroesevolved_last_signal_actor",
            "heroesevolved_time_intro_crowd", "heroesevolved_closed_loop");

    private static final String OUR_TAGS = HeroesEvolved.MOD_ID + "_";

    /** What the mod asks of a villager mod. Every method is safe to call: a failure is that mod's link switching off. */
    public interface Bridge {
        /** Keeps this vanilla villager from being taken and replaced when it is added to the level. */
        void holdBack(ServerLevel level, Villager villager);

        /** Adds {@code villager} as the other mod's body, same UUID and data. Null if it couldn't; nothing was added. */
        Villager become(ServerLevel level, Villager villager);

        /** They are leaving their village for good (a turned renegade): their bed and place are free. */
        void leaving(Villager villager);

        /** Every server tick, before the levels. */
        void tick(MinecraftServer server);

        /**
         * The story decides how a new player starts: switch off the other mod's own first-join start (a screen to pick a
         * body and a starting place). Called as the server starts, then every second.
         */
        void keepTheStart();

        /**
         * The name of the other mod's village round {@code bell}, which is the same town as ours: given ours the first time
         * ({@code shared} false), and asked after that, so a player's rename there is kept. Null if it has none there.
         */
        String townName(ServerLevel level, BlockPos bell, String ours, boolean shared);

        /** The town round {@code bell} is forgotten: so is the other mod's village there. */
        void forgetTown(ServerLevel level, BlockPos bell);

        /** A player used a villager at a point on their body, which the other mod may answer before the plain use. */
        void usedAt(PlayerInteractEvent.EntityInteractSpecific event);

        /**
         * How one of the other mod's people looks, as it saves it (face, skin, clothes, hair), grown up; null for anyone
         * else. Safe on either side.
         */
        CompoundTag look(Entity body);

        /** Dresses an unspawned body of the same mod in a saved {@link #look}. False if it couldn't. Safe on either side. */
        boolean dress(Entity body, CompoundTag look);
    }

    private static Bridge bridge;
    private static boolean looked;

    private Villagers() {}

    private static Bridge bridge() {
        if (!looked) {
            looked = true;
            if (ModList.get().isLoaded("mca")) {
                try {
                    bridge = new com.jayptucker.heroesevolved.compat.mca.McaLink();
                } catch (Throwable broken) {
                    HeroesEvolved.LOGGER.error("Minecraft Comes Alive is here but its link failed; villagers stay vanilla", broken);
                }
            }
        }
        return bridge;
    }

    /** A scripted body for a scene: always a vanilla villager, never replaced. Null if one can't be made. */
    public static Villager actor(ServerLevel level) {
        Villager villager = EntityType.VILLAGER.create(level);
        if (villager == null) return null;
        villager.addTag(ACTOR_TAG);
        Bridge link = bridge();
        if (link != null) link.holdBack(level, villager);
        return villager;
    }

    /**
     * Puts an ordinary villager in the world: as they are, or as MCA's human with the same UUID, data and gift. Returns
     * whoever is now in the level (use it, not the argument), or null if nobody could be added.
     */
    public static Villager enter(ServerLevel level, Villager villager) {
        Bridge link = bridge();
        if (link != null && !isActor(villager)) {
            Villager human = link.become(level, villager);
            if (human != null) return human;
            link.holdBack(level, villager);     // the link failed: they still arrive, as themselves
        }
        return level.addFreshEntity(villager) ? villager : null;
    }

    /**
     * Puts someone saved and loaded again back in the world (a villager moving between towns, village/Settlers): one of
     * MCA's people comes back as they are (the other mod takes only plain villagers, and dressing them again would give
     * them a new face), a plain villager goes through {@link #enter}. Returns whoever is in the level, or null.
     */
    public static Villager returning(ServerLevel level, Villager villager) {
        if (villager.getClass() != Villager.class) return level.addFreshEntity(villager) ? villager : null;
        return enter(level, villager);
    }

    /**
     * How this person looks, when no two of their kind look alike (Minecraft Comes Alive's people): the other mod's own
     * saved face, skin, clothes and hair. Null for anyone else, whose kind is look enough. A shapeshifter's form keeps it
     * ({@code ShapeshiftService.formOf}), so the disguise is that person and not a blank body.
     */
    public static CompoundTag look(Entity body) {
        Bridge link = bridge();
        return link == null || body == null ? null : link.look(body);
    }

    /** Dresses an unspawned stand-in in a saved {@link #look}. False if it can't be: it is then drawn as its kind is. */
    public static boolean dress(Entity body, CompoundTag look) {
        Bridge link = bridge();
        return link != null && body != null && look != null && link.dress(body, look);
    }

    /** Keeps {@code v} and the other mod's village round the same bell under one name. True if ours changed. */
    static boolean shareName(ServerLevel level, VillageMemory.Village v) {
        Bridge link = bridge();
        String name = link == null ? null : link.townName(level, v.bell, v.name, v.nameShared);
        if (name == null) return false;
        // A name too long for our signs stays the other mod's alone.
        boolean changed = v.nameShared && !name.equals(v.name) && !name.isBlank() && name.length() <= LONGEST_NAME;
        if (changed) v.name = name;
        if (changed || !v.nameShared) VillageMemory.get(level).setDirty();
        v.nameShared = true;
        return changed;
    }

    private static final int LONGEST_NAME = 16;

    static void forgetTown(ServerLevel level, BlockPos bell) {
        Bridge link = bridge();
        if (link != null) link.forgetTown(level, bell);
    }

    /** They are leaving their village for good, as a renegade does when they turn. */
    public static void leaving(Villager villager) {
        Bridge link = bridge();
        if (link != null) link.leaving(villager);
    }

    /**
     * Sealed in a stasis pod. The one question every village event asks before it counts, picks, moves, wakes or names
     * anyone: a body in a pod is not part of any village, even with a village right over the bunker.
     */
    public static boolean inStasis(net.minecraft.world.entity.Entity entity) {
        return entity.getTags().contains(com.jayptucker.heroesevolved.story.bunker.PodSleepers.TAG);
    }

    /** A body a scene is using: replacing it would take it out of the scene. */
    public static boolean isActor(Villager villager) {
        // Standing where a scene put them (the facility's captives); not a guardian lying down to mend (GuardianDown).
        if (villager.isNoAi() && !com.jayptucker.heroesevolved.gifted.GuardianDown.down(villager)) return true;
        for (String tag : villager.getTags()) if (tag.equals(ACTOR_TAG) || SCENE_TAGS.contains(tag)) return true;
        return false;
    }

    /**
     * Must this villager stay the entity they are right now? Scenes and running events hold them by reference, so they
     * are not replaced mid-way: an actor, anyone carried or riding, anyone with one of our live tags (a traveller, a
     * prisoner, a courier), and anyone in a meltdown or a storm.
     */
    public static boolean staysAsIs(Villager villager) {
        if (isActor(villager) || villager.isPassenger() || EntityCarryService.isBeingCarried(villager)) return true;
        for (String tag : villager.getTags()) if (tag.startsWith(OUR_TAGS) && !tag.equals(Gift.TAG)) return true;
        var data = villager.getPersistentData();
        return data.contains(VillagerMeltdown.TAG) || data.contains(Overloads.TAG);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Pre event) {
        Bridge link = bridge();
        if (link == null) return;
        if (event.getServer().getTickCount() % 20 == 0) link.keepTheStart();
        link.tick(event.getServer());
    }

    /** Before anyone can join: the story, not the villager mod, decides how a new player starts. */
    @SubscribeEvent
    public static void starting(ServerAboutToStartEvent event) {
        Bridge link = bridge();
        if (link != null) link.keepTheStart();
    }

    @SubscribeEvent
    public static void usedAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getLevel().isClientSide() || !(event.getTarget() instanceof Villager)) return;
        Bridge link = bridge();
        if (link != null) link.usedAt(event);
    }
}
