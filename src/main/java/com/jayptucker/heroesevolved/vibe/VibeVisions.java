package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.gifted.Renegades;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.VibeHologramPayload;
import com.jayptucker.heroesevolved.network.VibeVisionPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.telepathy.MindVoiceRoutes;
import com.jayptucker.heroesevolved.village.VillageIncidents;
import com.jayptucker.heroesevolved.village.VillagerMeltdown;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.level.GameType;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Vibe's uncontrollable visions, as Cisco has them on the show. At most once every
 * {@link HeroesEvolvedConfig.Common#vibeVisionMinutes} minutes: always when an ally more than {@link #ALLY_NEAREST}
 * blocks away (and within twelve chunks) drops below three hearts, and sometimes when a village there is in trouble or
 * about to be, the viber's sight flickers and leaves their body: for ten seconds they
 * walk there as an unseen watcher (Trello #278: on their feet in adventure mode, hidden from everyone there, untouchable
 * and touching nothing, held on a leash round what they are shown; a spectator flew through the ground), while a still
 * double of them stands where they were. A blow to the double tears them back at once, and the blow lands. Shift and
 * any power key comes back at will.
 * <p>
 * From Power Level {@link #HOLOGRAM_LEVEL}, any power key during a vision projects them there as a hologram that the
 * people near can see and, with Simple Voice Chat, hear ({@link #voices}); it can't touch anything. Afterwards, for
 * {@link #SPOT_TICKS}, a held Breach opens beside what they saw ({@link #spot}).
 */
public final class VibeVisions {
    /** Twelve chunks: how far a vision reaches, and the nearest village trouble it bothers with (closer, you can see it). */
    public static final int RANGE = 192, NEAREST = 16;
    /**
     * An ally only comes to a viber in a vision from farther than this, and only once they are below
     * {@link #DANGER_HEALTH} health (three hearts). Closer than this, you are close enough to help.
     */
    public static final int ALLY_NEAREST = 32;
    public static final float DANGER_HEALTH = 6;
    public static final int FLICKER = 16, LENGTH = 200, LEASH = 24, SPOT_TICKS = 600, CHECK = 40;
    /**
     * The game mode a watcher walks in (Trello #278): on their feet, breaking nothing. Everyone there is kept from seeing
     * them ({@code mixin/VisionHiddenMixin}), from hurting or targeting them, and they from touching anything
     * ({@code events/VibeEvents}); a spectator flew through the ground.
     */
    public static final GameType WATCHING = GameType.ADVENTURE;
    /** The Power Level from which a viber can appear to the people in a vision. */
    public static final int HOLOGRAM_LEVEL = 12;
    /** How long a village incident being prepared counts as something a vision can see coming. */
    static final int FORESIGHT_TICKS = 20 * 45;
    /** Village trouble comes in a vision only some of the times it could; an ally in danger always does. */
    static final float CHANCE = .45F;
    static final String SAVE = "heroesevolved_vibe_vision", BODY_TAG = "heroesevolved_vibe_vision_body",
            NEXT = "heroesevolved_vibe_vision_next";

    /** Appended only: the client tints a vision by this ordinal. TOUCH is a vision of whoever owns what you touched. */
    public enum Kind { ALLY, VILLAGE, FUTURE, TOUCH }

    /** What a vision shows: someone in danger (followed while they move), a village in trouble, or one about to be. */
    record Sight(Kind kind, ServerLevel level, Vec3 at, @Nullable LivingEntity focus, Component what) {
        Vec3 center() {
            return focus != null && focus.isAlive() && focus.level() == level ? focus.position() : at;
        }
    }

    private static final class Vision {
        final ServerPlayer player;
        /** Changed once, as they arrive, for a village about to be in trouble: its bell ({@link #village}). */
        Sight sight;
        final long started;
        final ServerLevel home;
        final Vec3 at;
        final float yaw, pitch;
        final GameType mode;
        /** Standing on the ground when it began: they are put back as they stood, so a breach can open at their feet. */
        final boolean grounded;
        final Set<ServerPlayer> seers = new HashSet<>();
        StoryActorEntity body;
        boolean inside, hologram;
        /** The last spot inside the leash they stood on: where a watcher who walks too far is put back. */
        Vec3 lastInside;
        /** A staged vision ({@link #staged}): where the watcher stands, and what runs as they arrive and as it ends. */
        @Nullable Vec3 feet;
        @Nullable Runnable entered, ended;

        Vision(ServerPlayer player, Sight sight, long started) {
            this.player = player;
            this.sight = sight;
            this.started = started;
            home = player.serverLevel();
            at = player.position();
            yaw = player.getYRot();
            pitch = player.getXRot();
            mode = player.gameMode.getGameModeForPlayer();
            grounded = player.onGround();
        }

        long age() { return home.getGameTime() - started; }
    }

    /**
     * Where a held Breach goes after a vision: {@code frequency} is where its far mouth stands (or, for a place that
     * wasn't loaded, the old guess beside what was seen); {@code seen} is what the vision showed and {@code beside} the
     * spot toward the viber from it that the exit is looked for round.
     */
    private record Spot(VibeFrequencies.Frequency frequency, Vec3 seen, Vec3 beside, long until) {}

    /** What a vision's closing line offers, from what a held Breach would do then (Trello #232). */
    enum After {
        /** A breach can open from where the viber stands to beside what they saw. */
        BREACH,
        /** There is room beside what they saw, but none round the viber: step into the open first. */
        STEP_OUT,
        /** Nowhere near what they saw has room for a breach to come out: they must go on foot. */
        ON_FOOT
    }

    private record Foreseen(ServerLevel level, BlockPos at, VillageIncidents.Kind kind, long until) {}
    /** A voice the hologram carries: to {@code listener}, as if from {@code position}. */
    public record Voice(UUID listener, Vec3 position, double range) {}

    private static final Map<UUID, Vision> VISIONS = new HashMap<>();
    private static final Map<UUID, Spot> SPOTS = new HashMap<>();
    private static final List<Foreseen> FORESEEN = new ArrayList<>();
    private static volatile Map<UUID, List<Voice>> voices = Map.of();
    /** During a vision: the viber's voice from their body, and home voices carried to the viber (see {@link #carried}). */
    private static volatile Map<UUID, List<Voice>> carried = Map.of();
    /** Each viber in a vision, and the speakers by their body whom they hear clearly (anyone else heard is in the vision). */
    private static volatile Map<UUID, Set<UUID>> watchers = Map.of();
    /** True while a double is being added, before the vision holds it. */
    private static boolean spawning;
    /** True while a vision moves its viber between worlds ({@link #crossing()}). */
    private static boolean crossing;

    private VibeVisions() {}

    // --- Seeing it coming ---

    /** A village incident is being prepared ({@code VillageIncidents.requestAt}): a vision may see it before it happens. */
    public static void foresee(ServerLevel level, BlockPos village, VillageIncidents.Kind kind) {
        FORESEEN.add(new Foreseen(level, village, kind, level.getGameTime() + FORESIGHT_TICKS));
    }

    private static boolean eligible(ServerPlayer player) {
        return VibeService.nativePower(player) && VibeService.active(player) && free(player);
    }

    /** Free to leave their body now, Vibe or not (the admin's staged vision skips Vibe itself). */
    private static boolean free(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator()
                && !player.isPassenger() && !player.isVehicle() && !PowerIntroService.isActive(player)
                // Not in the middle of a combo or a Super: leaving the body would break it after both had paid.
                && !com.jayptucker.heroesevolved.combat.PowerCombos.running(player)
                && !com.jayptucker.heroesevolved.combat.Ultimates.running(player)
                && VibeBreaches.travelWorld(player.serverLevel()) && !VISIONS.containsKey(player.getUUID());
    }

    /** What this viber would be shown now, or null: an ally nearest to death first, then a village in trouble, then one about to be. */
    static @Nullable Sight find(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 me = player.position();
        List<LivingEntity> people = new ArrayList<>(level.players());
        people.addAll(level.getEntitiesOfClass(TamableAnimal.class, new AABB(me, me).inflate(RANGE), pet -> pet.isOwnedBy(player)));
        // The ally nearest to death, below three hearts and too far away to see.
        LivingEntity worst = null;
        float lowest = DANGER_HEALTH;
        for (LivingEntity other : people) {
            if (!Danger.ally(player, other) || far(me, other.position())
                    || me.distanceToSqr(other.position()) < (double) ALLY_NEAREST * ALLY_NEAREST) continue;
            if (other.getHealth() >= lowest || sameFight(player, other)) continue;
            worst = other;
            lowest = other.getHealth();
        }
        if (worst != null)
            return new Sight(Kind.ALLY, level, worst.position(), worst,
                    Component.translatable("vibe.heroesevolved.vision.ally", worst.getDisplayName(), bearing(me, worst.position())));
        for (VillagerMeltdown.Meltdown meltdown : VillagerMeltdown.all()) {
            LivingEntity villager = meltdown.villager();
            if (villager.level() != level || !villager.isAlive() || far(me, villager.position()) || near(me, villager.position())) continue;
            return new Sight(Kind.VILLAGE, level, villager.position(), villager,
                    Component.translatable("vibe.heroesevolved.vision.meltdown", bearing(me, villager.position())));
        }
        for (Renegades.Terror terror : Renegades.all()) {
            LivingEntity renegade = terror.renegade();
            if (renegade.level() != level || !renegade.isAlive() || far(me, renegade.position()) || near(me, renegade.position())) continue;
            return new Sight(Kind.VILLAGE, level, renegade.position(), renegade,
                    Component.translatable("vibe.heroesevolved.vision.renegade", bearing(me, renegade.position())));
        }
        Raid raid = level.getRaids().getNearbyRaid(player.blockPosition(), RANGE * RANGE);
        if (raid != null && !raid.isOver()) {
            Vec3 center = Vec3.atBottomCenterOf(raid.getCenter());
            if (!near(me, center))
                return new Sight(Kind.VILLAGE, level, center, null, Component.translatable("vibe.heroesevolved.vision.raid", bearing(me, center)));
        }
        for (Foreseen coming : FORESEEN) {
            if (coming.level() != level) continue;
            // Not loaded yet: its height isn't known, so it is judged as if level with the viber.
            Vec3 center = level.hasChunkAt(coming.at()) ? village(level, coming.at())
                    : Vec3.atBottomCenterOf(coming.at().atY(player.getBlockY()));
            if (far(me, center) || near(me, center)) continue;
            String what = switch (coming.kind()) {
                case MELTDOWN -> "meltdown";
                case RENEGADE -> "renegade";
                default -> "awakening";
            };
            return new Sight(Kind.FUTURE, level, center, null,
                    Component.translatable("vibe.heroesevolved.vision.future." + what, bearing(me, center)));
        }
        return null;
    }

    /**
     * Whether the viber is already in the fight that has this ally in danger: one of the ally's threats is after the
     * viber, or the viber has hit it or been hit by it. Then a vision would only pull them out of the fight.
     */
    static boolean sameFight(ServerPlayer player, LivingEntity ally) {
        for (LivingEntity threat : Danger.threats(player, ally, 16)) {
            if (threat == player.getLastHurtByMob()
                    || threat == player.getLastHurtMob() && player.tickCount - player.getLastHurtMobTimestamp() < 200
                    || threat instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == player) return true;
        }
        return false;
    }

    /**
     * Where the village at {@code found} is seen: its bell, or the ground there while it has none. The game's search gives
     * a village at height 0 (the incident itself stands it on the ground once it has loaded, {@code VillageIncidents}), so
     * a vision of a gift about to wake used to put the viber in whatever cave was nearest height 0 under it. Loads the
     * chunk it is asked about.
     */
    static Vec3 village(ServerLevel level, BlockPos found) {
        level.getChunk(found);
        BlockPos ground = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, found);
        return Vec3.atBottomCenterOf(com.jayptucker.heroesevolved.village.Villages.bell(level, ground));
    }

    private static boolean far(Vec3 me, Vec3 at) { return me.distanceToSqr(at) > (double) RANGE * RANGE; }
    private static boolean near(Vec3 me, Vec3 at) { return me.distanceToSqr(at) < (double) NEAREST * NEAREST; }

    /** "140 blocks north-east". */
    static Component bearing(Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        String[] names = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
        int octant = Math.floorMod(Math.round((float) Math.toDegrees(Math.atan2(-d.x, d.z)) / 45F), 8);
        return Component.translatable("vibe.heroesevolved.vision.bearing", (int) d.horizontalDistance(),
                Component.translatable("vibe.heroesevolved.direction." + names[octant].replace('-', '_')));
    }

    // --- Touch: a vision of whoever a thing belongs to ---

    /** Who placed a personal block (in its block entity's saved data). */
    static final String PLACED_BY = "heroesevolved_placed_by";
    /** How far a hand reaches to touch something, and the wait between visions by touch. */
    public static final double TOUCH_REACH = 2.5;
    public static final int TOUCH_REST = 20 * 30;
    private static final Map<UUID, Long> TOUCHED = new HashMap<>();

    /** The blocks that keep a trace of whoever placed them: where someone sleeps, keeps their things and cooks. */
    public static boolean personal(BlockState state) {
        return state.is(BlockTags.BEDS) || state.is(BlockTags.SHULKER_BOXES) || state.is(Blocks.CHEST)
                || state.is(Blocks.TRAPPED_CHEST) || state.is(Blocks.BARREL) || state.is(Blocks.ENDER_CHEST)
                || state.is(Blocks.FURNACE) || state.is(Blocks.BLAST_FURNACE) || state.is(Blocks.SMOKER);
    }

    /** A player placed a personal block: remember them on it (both halves of a bed). Called from the place event. */
    public static void placed(ServerLevel level, BlockPos pos, UUID by) {
        BlockState state = level.getBlockState(pos);
        if (!personal(state)) return;
        stamp(level, pos, by);
        if (state.getBlock() instanceof BedBlock) stamp(level, pos.relative(BedBlock.getConnectedDirection(state)), by);
    }

    private static void stamp(ServerLevel level, BlockPos pos, UUID by) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null) return;
        entity.getPersistentData().putUUID(PLACED_BY, by);
        entity.setChanged();
    }

    /** Whoever placed this block, if it is a personal block that remembers. */
    static @Nullable UUID placedBy(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!personal(state)) return null;
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity != null && entity.getPersistentData().hasUUID(PLACED_BY)) return entity.getPersistentData().getUUID(PLACED_BY);
        if (state.getBlock() instanceof BedBlock) {
            BlockEntity other = level.getBlockEntity(pos.relative(BedBlock.getConnectedDirection(state)));
            if (other != null && other.getPersistentData().hasUUID(PLACED_BY)) return other.getPersistentData().getUUID(PLACED_BY);
        }
        return null;
    }

    /** What a vision by touch came from: whose it is, what to call it, where the hand is, and how to say it. */
    private record Touched(UUID owner, Component what, Vec3 at, String line) {}

    /**
     * What the viber's hand is on, within {@link #TOUCH_REACH}: someone's tamed animal, or a personal block they placed.
     * Following (Shift): else something of another player's held in a hand (vibe/Belongings), else the newest change
     * another player made to the touched blocks (vibe/BlockMemory).
     */
    private static @Nullable Touched touched(ServerPlayer player, boolean follow) {
        LivingEntity pet = com.jayptucker.heroesevolved.ability.Targeting.livingEntityInSight(player, TOUCH_REACH,
                entity -> entity instanceof OwnableEntity owned && owned.getOwnerUUID() != null);
        if (pet instanceof OwnableEntity owned && owned.getOwnerUUID() != null)
            return new Touched(owned.getOwnerUUID(), pet.getDisplayName(), pet.getBoundingBox().getCenter(), "touch");
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(TOUCH_REACH)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        UUID owner = hit.getType() == HitResult.Type.BLOCK ? placedBy(player.serverLevel(), hit.getBlockPos()) : null;
        if (owner != null)
            return new Touched(owner, player.level().getBlockState(hit.getBlockPos()).getBlock().getName(), hit.getLocation(), "touch");
        if (!follow) return null;
        net.minecraft.world.item.ItemStack held = Belongings.heldOfAnother(player);
        if (held != null)
            return new Touched(Belongings.owner(held).id(), held.getHoverName(),
                    VibeGeometry.hand(player, player.getLookAngle(), 1, false), "touch_held");
        // Where blocks were changed: the hand on the spot (the block's face, or the air where it was).
        Vec3 spot = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : eye.add(player.getLookAngle().scale(TOUCH_REACH));
        List<BlockMemory.Change> changes = BlockMemory.near(player.serverLevel(), spot, BlockMemory.TOUCH_RADIUS, player.getUUID());
        if (changes.isEmpty()) return null;
        BlockMemory.Change newest = changes.getFirst();
        return new Touched(newest.actor(), BlockMemory.what(newest), spot, "touch_trace");
    }

    /** Read the Vibe as it was: a hand on a bed, chest or pet, never following a held thing or a changed block. */
    public static boolean touch(ServerPlayer player) { return touch(player, false); }

    /**
     * Read the Vibe with a hand on something that belongs to another player (their bed, chest or furnace, or their tamed
     * animal), or following (Shift) something of theirs held or a block they changed: a vision of that player, wherever
     * they are in this world. True if the touch was such a thing (the read is spent, even if its owner can't be seen);
     * false to read the scene as usual.
     */
    public static boolean touch(ServerPlayer player, boolean follow) {
        Touched touched = touched(player, follow);
        if (touched == null || touched.owner().equals(player.getUUID()) || !eligible(player)) return false;
        ArmPosePayload.show(player, ArmPose.VIBE_READ, 24);
        SetPiecePayload.send(player.serverLevel(), Piece.VIBE_TOUCH, VibeGeometry.hand(player, player.getLookAngle(), 1, false),
                touched.at(), 1, player);
        StyleOps.sound(player.serverLevel(), touched.at(), ModSounds.VIBE_ECHO.get(), .7F, .62F);
        long now = player.serverLevel().getGameTime();
        Long rested = TOUCHED.get(player.getUUID());
        if (rested != null && rested > now) {
            player.displayClientMessage(Component.translatable("vibe.heroesevolved.vision.touch_rest", (rested - now + 19) / 20), true);
            return true;
        }
        Player owner = player.serverLevel().getPlayerByUUID(touched.owner());
        if (!(owner instanceof ServerPlayer seen) || seen.isSpectator() || !seen.isAlive()) {
            player.displayClientMessage(Component.translatable("vibe.heroesevolved.vision.touch_lost", touched.what()), true);
            return true;
        }
        TOUCHED.put(player.getUUID(), now + TOUCH_REST);
        begin(player, new Sight(Kind.TOUCH, player.serverLevel(), seen.position(), seen, Component.translatable(
                "vibe.heroesevolved.vision." + touched.line(), touched.what(), seen.getDisplayName(), bearing(player.position(), seen.position()))));
        return true;
    }

    // --- The vision ---

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        FORESEEN.removeIf(coming -> coming.level().getServer() != server || coming.level().getGameTime() > coming.until());
        SPOTS.values().removeIf(spot -> spot.until() < now);
        for (Vision vision : List.copyOf(VISIONS.values())) if (vision.player.server == server) step(vision);
        publish();
        int minutes = HeroesEvolvedConfig.COMMON.vibeVisionMinutes.get();
        if (minutes <= 0 || now % CHECK != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (next(player) > now || !eligible(player) || com.jayptucker.heroesevolved.events.Afk.away(player)) continue;
            Sight sight = find(player);
            if (sight == null || sight.kind() != Kind.ALLY && player.getRandom().nextFloat() > CHANCE) continue;
            begin(player, sight);
            rest(player, now + minutes * 1200L);
        }
    }

    /**
     * When this viber may next have a vision (the overworld's game time). Saved on the player, so logging out and back in
     * never resets the wait.
     */
    static long next(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return persisted.contains(NEXT) ? persisted.getLong(NEXT) : Long.MIN_VALUE;
    }

    static void rest(ServerPlayer player, long until) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putLong(NEXT, until);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    /**
     * Tests, previews and the admin command: has the vision this viber would have now, ignoring the chance and the wait.
     * The wait then starts as it would after a vision that came by itself, or the next check brings the same vision back
     * the moment this one ends and takes away the breach it left.
     */
    public static boolean trigger(ServerPlayer player) {
        if (!eligible(player)) return false;
        Sight sight = find(player);
        if (sight == null) return false;
        begin(player, sight);
        rest(player, player.server.overworld().getGameTime() + Math.max(0, HeroesEvolvedConfig.COMMON.vibeVisionMinutes.get()) * 1200L);
        return true;
    }

    /**
     * A vision of the future set somewhere chosen (the way back's vision of the trip, {@code time/wayback/WayBackVision}):
     * the viber leaves their body for the usual ten seconds and walks unseen at {@code feet}, leashed round {@code center},
     * in {@code level} (another dimension is fine). {@code entered} runs as they arrive, {@code ended} as it ends (in place
     * of the breach a vision usually leaves). {@code anyone} (the admin console) shows it to a player without Vibe too.
     * Returns false if this player can't have a vision now.
     */
    public static boolean staged(ServerPlayer player, ServerLevel level, Vec3 center, Vec3 feet, Component what,
                                 boolean anyone, Runnable entered, Runnable ended) {
        if (!(anyone ? free(player) : eligible(player))) return false;
        Vision vision = begin(player, new Sight(Kind.FUTURE, level, center, null, what));
        vision.feet = feet;
        vision.entered = entered;
        vision.ended = ended;
        return true;
    }

    private static Vision begin(ServerPlayer player, Sight sight) {
        Vision vision = new Vision(player, sight, player.serverLevel().getGameTime());
        VISIONS.put(player.getUUID(), vision);
        VibeBreaches.dropPress(player);
        PacketDistributor.sendToPlayer(player, VibeVisionPayload.start(FLICKER, LENGTH, sight.kind().ordinal()));
        ArmPosePayload.show(player, ArmPose.VIBE_READ, FLICKER + 6);
        StyleOps.sound(player.serverLevel(), player.getEyePosition(), ModSounds.VIBE_ECHO.get(), .9F, .62F);
        player.sendSystemMessage(sight.what().copy().withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
        return vision;
    }

    private static void step(Vision vision) {
        ServerPlayer player = vision.player;
        long age = vision.age();
        if (player.isRemoved()) {
            end(vision);
            return;
        }
        if (!vision.inside) {
            if (age >= FLICKER && !enter(vision)) end(vision);
            return;
        }
        // An operator who changed their game mode, or a trip to another world, ends it.
        if (player.gameMode.getGameModeForPlayer() != WATCHING || player.level() != vision.sight.level()) {
            end(vision);
            return;
        }
        // They are only watching: no riding a mob's eyes, and no wandering off from what they were shown.
        if (player.getCamera() != player) player.setCamera(player);
        player.resetFallDistance();
        Vec3 center = vision.sight.center();
        if (player.position().distanceToSqr(center) > (double) LEASH * LEASH) {
            Vec3 back = vision.lastInside != null ? vision.lastInside : player.position();
            player.teleportTo(vision.sight.level(), back.x, back.y, back.z, player.getYRot(), player.getXRot());
            player.absMoveTo(back.x, back.y, back.z, player.getYRot(), player.getXRot());
            player.setDeltaMovement(Vec3.ZERO);
        } else if (player.onGround()) {
            vision.lastInside = player.position();
        }
        if ((vision.sight.kind() == Kind.ALLY || vision.sight.kind() == Kind.TOUCH) && vision.sight.focus() != null && age % 20 == 0)
            for (LivingEntity threat : Danger.threats(player, vision.sight.focus(), 12)) VibeSight.mark(player, threat);
        if (vision.hologram && age % 2 == 0) show(vision, true);
        if (age >= FLICKER + LENGTH) end(vision);
    }

    /**
     * Out of the body: a still double stands where the viber was, and they become a watcher, placed a few blocks from what
     * they are shown and looking at it.
     */
    private static boolean enter(Vision vision) {
        ServerPlayer player = vision.player;
        if (!player.isAlive() || player.isSpectator() || player.serverLevel() != vision.home || player.isPassenger()) return false;
        save(vision);
        spawning = true;
        try {
            vision.body = StoryActorEntity.spawn(vision.home, StoryActorEntity.Role.TRAVELER, vision.at, vision.yaw, BODY_TAG);
        } finally {
            spawning = false;
        }
        if (vision.body != null) {
            vision.body.doubleOf(player.getUUID(), player.getGameProfile().getName());
            vision.body.setInvulnerable(false);
            vision.body.setXRot(vision.pitch);
        }
        vision.inside = true;
        player.setGameMode(WATCHING);
        // Untouchable while away: nothing hurts them and no mob takes them for a target (Player.canBeSeenAsEnemy).
        player.getAbilities().invulnerable = true;
        player.onUpdateAbilities();
        // (A staged vision's place is chosen, and stands as given.)
        if (vision.sight.kind() == Kind.FUTURE && vision.feet == null) {
            Sight told = vision.sight;
            vision.sight = new Sight(told.kind(), told.level(), village(told.level(), BlockPos.containing(told.at())), null, told.what());
        }
        Vec3 center = vision.sight.center();
        Vec3 from = vision.at.subtract(center).multiply(1, 0, 1);
        from = from.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : from.normalize();
        boolean person = vision.sight.kind() == Kind.ALLY || vision.sight.kind() == Kind.TOUCH;
        Vec3 feet = vision.feet != null ? vision.feet : stand(vision.sight.level(), center, from, person);
        Vec3 look = center.add(0, 1, 0).subtract(feet.add(0, player.getEyeHeight(), 0));
        float yaw = VibeGeometry.yaw(look), pitch = VibeGeometry.pitch(look);
        cross(() -> player.teleportTo(vision.sight.level(), feet.x, feet.y, feet.z, yaw, pitch));
        // A game-test player's connection ignores teleports.
        player.absMoveTo(feet.x, feet.y, feet.z, yaw, pitch);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        vision.lastInside = feet;
        player.sendSystemMessage(Component.translatable("vibe.heroesevolved.vision.walk").withStyle(ChatFormatting.GRAY));
        if (vision.entered != null) vision.entered.run();
        if (PlayerProgressionService.getPowerLevel(player) >= HOLOGRAM_LEVEL && vision.sight.kind() != Kind.FUTURE)
            player.sendSystemMessage(Component.translatable("vibe.heroesevolved.vision.hint").withStyle(ChatFormatting.GRAY));
        return true;
    }

    /**
     * Where a watcher's eye goes for what they are shown at {@code center}: a few blocks off toward {@code from} (the
     * viber's side) and a little up, if that is open air with a clear line to it. A tester's vision of a villager put them
     * inside a hill, because the spot was taken blind (9 blocks back, 5 up). So: farther spots first, then nearer
     * (a villager indoors is seen from inside the room), each at its planned height and higher, turning round from the
     * viber's side; if none sees it, the first open one; if none is open, above the highest block over it.
     */
    static Vec3 vantage(ServerLevel level, Vec3 center, Vec3 from, boolean person) {
        double up = person ? 1.6 : 5;
        double[] backs = person ? new double[] {4.5, 3, 2} : new double[] {9, 6, 3};
        Vec3 target = center.add(0, 1, 0), firstOpen = null;
        boolean outdoors = outdoors(level, center);
        for (double back : backs)
            for (int lift = 0; lift <= 6; lift += 2)
                for (int turn = 0; turn < 8; turn++) {
                    double angle = Math.toRadians(45 * ((turn + 1) / 2) * (turn % 2 == 0 ? 1 : -1));
                    double cos = Math.cos(angle), sin = Math.sin(angle);
                    Vec3 way = new Vec3(from.x * cos - from.z * sin, 0, from.x * sin + from.z * cos);
                    Vec3 eye = center.add(way.scale(back)).add(0, Math.min(up + lift, back + lift), 0);
                    if (!open(level, eye) || outdoors && underground(level, eye)) continue;
                    if (firstOpen == null) firstOpen = eye;
                    if (level.clip(new ClipContext(eye, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
                            net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == HitResult.Type.MISS) return eye;
                }
        if (firstOpen != null) return firstOpen;
        BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, BlockPos.containing(center));
        return new Vec3(center.x, Math.max(top.getY(), center.y) + up + 1, center.z);
    }

    /**
     * Where a watcher stands for what they are shown at {@code center} (Trello #278): on their feet, a few blocks off
     * toward the viber's side, on a solid floor with room for a body, seeing it. Spots nearer the scene's own height come
     * first, so they stand on the same ground as what they watch. When the scene is under the open sky, a spot under the
     * surface (a cave pocket in the hill beside it) never counts: testers were put in random spots underground. If no
     * spot sees it, the first one that stands, on the surface before under it (a scene indoors can have a cave below); if
     * none stands, on the surface beside it. The ground it looks over is
     * loaded first: an unloaded place has no floor and no surface, so the watcher was put down in the bedrock.
     */
    static Vec3 stand(ServerLevel level, Vec3 center, Vec3 from, boolean person) {
        double[] backs = person ? new double[] {4, 3, 2, 5, 6} : new double[] {7, 5, 3, 9};
        int reach = person ? 6 : 9;
        for (int cx = (int) Math.floor(center.x - reach) >> 4; cx <= (int) Math.floor(center.x + reach) >> 4; cx++)
            for (int cz = (int) Math.floor(center.z - reach) >> 4; cz <= (int) Math.floor(center.z + reach) >> 4; cz++) level.getChunk(cx, cz);
        Vec3 target = center.add(0, 1, 0), firstStand = null;
        boolean outdoors = outdoors(level, center), firstUnder = false;
        int[] rises = {0, 1, -1, 2, -2, 3, -3, 4, -4};
        for (double back : backs)
            for (int turn = 0; turn < 8; turn++) {
                double angle = Math.toRadians(45 * ((turn + 1) / 2) * (turn % 2 == 0 ? 1 : -1));
                double cos = Math.cos(angle), sin = Math.sin(angle);
                Vec3 way = new Vec3(from.x * cos - from.z * sin, 0, from.x * sin + from.z * cos);
                Vec3 column = center.add(way.scale(back));
                for (int rise : rises) {
                    BlockPos feet = BlockPos.containing(column.x, Math.floor(center.y) + rise, column.z);
                    if (!BreachGround.standable(level, feet)) continue;
                    Vec3 spot = Vec3.atBottomCenterOf(feet);
                    boolean under = underground(level, spot.add(0, 1.62, 0));
                    if (outdoors && under) continue;
                    if (firstStand == null || firstUnder && !under) { firstStand = spot; firstUnder = under; }
                    if (level.clip(new ClipContext(spot.add(0, 1.62, 0), target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
                            net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == HitResult.Type.MISS) return spot;
                }
            }
        if (firstStand != null) return firstStand;
        Vec3 beside = center.add(from.scale(3));
        BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(beside));
        return new Vec3(beside.x, Math.max(top.getY(), level.getMinBuildHeight() + 1), beside.z);
    }

    /** Whether {@code at} is under the open sky, or at most a block under the surface (a roofless spot, a porch). */
    static boolean outdoors(ServerLevel level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        return !level.hasChunkAt(pos) || at.y >= level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                pos.getX(), pos.getZ()) - 1;
    }

    /** Whether an eye at {@code eye} is below the surface of its column by more than two blocks (inside a hill, a cave). */
    static boolean underground(ServerLevel level, Vec3 eye) {
        BlockPos pos = BlockPos.containing(eye);
        return level.hasChunkAt(pos) && eye.y < level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                pos.getX(), pos.getZ()) - 2;
    }

    /** Open air for a watcher's head and the body under it: loaded, nothing solid, no water to drown the view. */
    private static boolean open(ServerLevel level, Vec3 eye) {
        for (int dy = 0; dy >= -1; dy--) {
            BlockPos at = BlockPos.containing(eye).above(dy);
            if (!level.hasChunkAt(at) || !level.getBlockState(at).getCollisionShape(level, at).isEmpty()
                    || !level.getFluidState(at).isEmpty()) return false;
        }
        return true;
    }

    /** Back into the body. Afterwards a held Breach can open beside what the vision showed. */
    private static void end(Vision vision) {
        ServerPlayer player = vision.player;
        if (VISIONS.get(player.getUUID()) == vision) VISIONS.remove(player.getUUID());
        if (vision.hologram) hologram(vision, false);
        if (vision.inside) {
            vision.inside = false;
            if (player.gameMode.getGameModeForPlayer() == WATCHING && vision.mode != WATCHING) player.setGameMode(vision.mode);
            player.gameMode.getGameModeForPlayer().updatePlayerAbilities(player.getAbilities());
            player.onUpdateAbilities();
            cross(() -> player.teleportTo(vision.home, vision.at.x, vision.at.y, vision.at.z, vision.yaw, vision.pitch));
            player.absMoveTo(vision.at.x, vision.at.y, vision.at.z, vision.yaw, vision.pitch);
            player.resetFallDistance();
            player.setDeltaMovement(Vec3.ZERO);
            // A spectator's last word on the ground was "no": they stand as they stood (the next move packet agrees).
            player.setOnGround(vision.grounded);
            if (vision.body != null) vision.body.discard();
            clearSave(player);
            StyleOps.sound(vision.home, player.getEyePosition(), ModSounds.VIBE_SHUT.get(), .7F, .7F);
            if (player.isAlive() && !player.hasDisconnected() && vision.ended == null) {
                Vec3 center = vision.sight.center();
                Vec3 toward = vision.at.subtract(center).multiply(1, 0, 1);
                afterward(player, vision.sight.level(), center, toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize());
            }
        }
        if (!player.hasDisconnected()) PacketDistributor.sendToPlayer(player, VibeVisionPayload.end());
        if (vision.ended != null) vision.ended.run();
    }

    /**
     * Back in the body, the vision's last line: what a held Breach in the next {@link #SPOT_TICKS} would do, worked out
     * now while the place is still loaded (Trello #232). The far mouth goes on the nearest ground with room beside what
     * was seen ({@link #exit}). A breach is offered only if one could open from where the viber stands; if no near mouth
     * fits, they are told to step into the open first; if nothing near what they saw has room, to go on foot (and no
     * spot is kept, so a hold goes where it would have anyway). Package-visible for tests.
     */
    static After afterward(ServerPlayer player, ServerLevel level, Vec3 seen, Vec3 toward) {
        SPOTS.remove(player.getUUID());
        Vec3 beside = seen.add(toward.scale(3));
        VibeBreaches.Mouth exit = exit(player, level, seen, beside);
        VibeFrequencies.Frequency spot;
        if (exit != null) {
            spot = new VibeFrequencies.Frequency("", "", level.dimension().location(), exit.feet(), exit.yaw());
        } else if (BreachGround.loaded(level, seen)) {
            tell(player, Component.translatable("vibe.heroesevolved.vision.after_on_foot", bearing(player.position(), seen)));
            return After.ON_FOOT;
        } else {
            // Not loaded (a spectator who loads no chunks): guess as before, and a hold loads it and looks properly.
            spot = new VibeFrequencies.Frequency("", "", level.dimension().location(),
                    StyleOps.ground(level, beside.add(0, 1.5, 0)), VibeGeometry.yaw(toward.reverse()));
        }
        SPOTS.put(player.getUUID(), new Spot(spot, seen, beside, player.serverLevel().getGameTime() + SPOT_TICKS));
        boolean room = VibeBreaches.roomHere(player);
        tell(player, Component.translatable(room ? "vibe.heroesevolved.vision.after" : "vibe.heroesevolved.vision.after_cramped"));
        return room ? After.BREACH : After.STEP_OUT;
    }

    /** A grey closing line, for a viber who has Breach. */
    private static void tell(ServerPlayer player, Component line) {
        if (PlayerProgressionService.getLevel(player) >= 2) player.sendSystemMessage(line.copy().withStyle(ChatFormatting.GRAY));
    }

    /**
     * Where a breach to what a vision showed at {@code seen} comes out: the nearest ground with room round
     * {@code beside} (three blocks toward the viber from it), spots that can see it first, each facing it. It used to be
     * three blocks round that one spot, or nothing (Trello #232).
     */
    static @Nullable VibeBreaches.Mouth exit(ServerPlayer player, ServerLevel level, Vec3 seen, Vec3 beside) {
        float away = VibeGeometry.yaw(seen.subtract(beside).multiply(1, 0, 1));
        return BreachGround.nearest(player, level, beside, spot -> {
            Vec3 ahead = seen.subtract(spot).multiply(1, 0, 1);
            return ahead.lengthSqr() < .25 ? away : VibeGeometry.yaw(ahead);
        }, seen.add(0, 1, 0));
    }

    /** The far mouth for the last vision, looked for again now (the ground may have changed), or null. */
    static @Nullable VibeBreaches.Mouth exitNow(ServerPlayer player, ServerLevel level) {
        Spot spot = SPOTS.get(player.getUUID());
        return spot == null ? null : exit(player, level, spot.seen(), spot.beside());
    }

    /** For the admin console: what the last vision left, and what a held Breach would do from where the viber is now. */
    static Component status(ServerPlayer player) {
        Vision vision = VISIONS.get(player.getUUID());
        if (vision != null) return Component.literal("in a vision now (" + vision.sight.kind().name().toLowerCase(java.util.Locale.ROOT)
                + ", " + (vision.age() / 20) + " s in).");
        Spot spot = SPOTS.get(player.getUUID());
        long now = player.serverLevel().getGameTime();
        if (spot == null || spot.until() < now)
            return Component.literal("no vision in the last " + SPOT_TICKS / 20 + " s; a held Breach goes where it would anyway.");
        String left = (spot.until() - now + 19) / 20 + " s left";
        String seen = BlockPos.containing(spot.seen()).toShortString(), at = BlockPos.containing(spot.frequency().feet()).toShortString();
        String room = VibeBreaches.roomHere(player) ? "there is room round them to open it."
                : "there is no room round them: a hold tells them to step into the open.";
        return Component.literal("the last vision showed " + seen + "; a held Breach comes out at " + at
                + String.format(" (%.1f blocks from it), %s; ", spot.frequency().feet().distanceTo(spot.seen()), left) + room);
    }

    /** The viber is already within five blocks of what the last vision showed: there is nowhere to breach to. */
    static boolean reached(ServerPlayer player) {
        Spot spot = SPOTS.get(player.getUUID());
        return spot != null && spot.seen().distanceToSqr(player.position()) < 25;
    }

    /** A held Breach to the last vision found no room round the viber: where to go, and how long is left. False. */
    static boolean noRoom(ServerPlayer player) {
        Spot spot = SPOTS.get(player.getUUID());
        long left = spot == null ? 0 : Math.max(1, (spot.until() - player.serverLevel().getGameTime() + 19) / 20);
        player.displayClientMessage(Component.translatable("vibe.heroesevolved.vision_no_room", left), true);
        return false;
    }

    /** A held Breach to the last vision found nowhere near what it showed with room: go on foot, this way. False. */
    static boolean onFoot(ServerPlayer player) {
        Spot spot = SPOTS.get(player.getUUID());
        Vec3 seen = spot == null ? player.position() : spot.seen();
        player.displayClientMessage(Component.translatable("vibe.heroesevolved.vision_no_exit", bearing(player.position(), seen)), true);
        return false;
    }

    // --- The hologram ---

    /** True while a vision holds this player: their power keys go to {@link #press}, not their powers. */
    public static boolean watching(ServerPlayer player) { return VISIONS.containsKey(player.getUUID()); }

    /**
     * Whether a vision is carrying its viber into or out of another world just now (a staged vision of Odessa). Vibe forgets
     * a player who changes worlds (VibeEvents.dimension), and that once ended the way back's vision the tick it began.
     */
    public static boolean crossing() { return crossing; }

    private static void cross(Runnable move) {
        crossing = true;
        try {
            move.run();
        } finally {
            crossing = false;
        }
    }

    /** A power key during a vision: appear to the people there, or fade from their sight. True if it did something. */
    public static boolean press(ServerPlayer player) { return press(player, false); }

    /**
     * A power key during a vision. With Shift ({@code leave}) it ends the vision at once and brings them back to their body
     * (Trello #278); without, they appear to the people there or fade from their sight. True if it did something.
     */
    public static boolean press(ServerPlayer player, boolean leave) {
        Vision vision = VISIONS.get(player.getUUID());
        if (vision == null) return false;
        if (leave) {
            end(vision);
            player.displayClientMessage(Component.translatable("vibe.heroesevolved.vision.left"), true);
            return true;
        }
        if (!vision.inside) return false;
        if (vision.sight.kind() == Kind.FUTURE) {
            player.displayClientMessage(Component.translatable("vibe.heroesevolved.vision.not_yet"), true);
            return false;
        }
        if (PlayerProgressionService.getPowerLevel(player) < HOLOGRAM_LEVEL) {
            player.displayClientMessage(Component.translatable("vibe.heroesevolved.vision.watching", HOLOGRAM_LEVEL), true);
            return false;
        }
        hologram(vision, !vision.hologram);
        return true;
    }

    private static void hologram(Vision vision, boolean on) {
        vision.hologram = on;
        ServerPlayer player = vision.player;
        Vec3 feet = player.position();
        SetPiecePayload.send(vision.sight.level(), Piece.VIBE_PROJECT, feet, feet.add(player.getLookAngle()), on ? 1 : .5F, null);
        StyleOps.sound(vision.sight.level(), feet, on ? ModSounds.VIBE_BREACH.get() : ModSounds.VIBE_SHUT.get(), .6F, on ? 1.6F : 1.3F);
        player.displayClientMessage(Component.translatable(on ? "vibe.heroesevolved.vision.projected" : "vibe.heroesevolved.vision.faded"), true);
        show(vision, on);
    }

    /** Tells the players near the hologram where it stands (or that it is gone), and forgets those who left. */
    private static void show(Vision vision, boolean on) {
        ServerPlayer player = vision.player;
        var payload = new VibeHologramPayload(player.getUUID(), on, player.position(), player.getYHeadRot(), player.getXRot());
        Set<ServerPlayer> now = new HashSet<>();
        if (on) for (ServerPlayer viewer : vision.sight.level().players())
            if (viewer != player && !viewer.isSpectator() && viewer.distanceToSqr(player) < 64 * 64) now.add(viewer);
        for (ServerPlayer viewer : now) PacketDistributor.sendToPlayer(viewer, payload);
        var gone = new VibeHologramPayload(player.getUUID(), false, player.position(), 0, 0);
        for (ServerPlayer viewer : vision.seers) if (!now.contains(viewer) && !viewer.hasDisconnected()) PacketDistributor.sendToPlayer(viewer, gone);
        vision.seers.clear();
        vision.seers.addAll(now);
    }

    /**
     * Voice paths for Simple Voice Chat's thread, worked out once a tick. A projecting viber speaks from their hologram to
     * the players near it. Every viber in a vision is in two places at once: the vision, and their body.
     * <ul>
     * <li>They speak from their body (when not projecting): the players by the double hear them there, as if they had
     * never left. Nobody in the vision hears them (a spectator isn't heard by ordinary players).
     * <li>They hear the players by their body clearly, placed round them as those players stand round the double.
     * <li>Whoever they hear where the vision is, the voice chat delivers as usual, and {@code MindVoice} gives it the
     * sound of a vision ({@link VisionVoice}): everyone not in {@link #heardClearly}.
     * </ul>
     */
    private static void publish() {
        if (VISIONS.isEmpty()) {
            if (!voices.isEmpty()) voices = Map.of();
            if (!carried.isEmpty()) carried = Map.of();
            if (!watchers.isEmpty()) watchers = Map.of();
            return;
        }
        double range = MindVoiceRoutes.voiceDistance();
        Map<UUID, List<Voice>> next = new HashMap<>(), carry = new HashMap<>();
        Map<UUID, Set<UUID>> watching = new HashMap<>();
        for (Vision vision : VISIONS.values()) {
            if (!vision.inside) continue;
            ServerPlayer player = vision.player;
            if (vision.hologram) {
                Vec3 mouth = player.getEyePosition();
                List<Voice> routes = new ArrayList<>();
                for (ServerPlayer listener : vision.sight.level().players())
                    if (listener != player && !listener.isSpectator() && listener.getEyePosition().distanceToSqr(mouth) < range * range)
                        routes.add(new Voice(listener.getUUID(), mouth, range));
                if (!routes.isEmpty()) next.put(player.getUUID(), List.copyOf(routes));
            }
            Vec3 body = bodyEye(vision);
            Set<UUID> clear = new HashSet<>();
            List<Voice> spoken = new ArrayList<>();
            for (ServerPlayer other : vision.home.players()) {
                if (other == player || other.isSpectator() || other.getEyePosition().distanceToSqr(body) >= range * range) continue;
                if (!vision.hologram) spoken.add(new Voice(other.getUUID(), body, range));
                clear.add(other.getUUID());
                // Already within earshot of where the viber watches from: the voice chat delivers it itself.
                if (player.level() == vision.home && other.getEyePosition().distanceToSqr(player.getEyePosition()) < range * range) continue;
                Vec3 heard = player.getEyePosition().add(other.getEyePosition().subtract(body));
                carry.computeIfAbsent(other.getUUID(), id -> new ArrayList<>()).add(new Voice(player.getUUID(), heard, range));
            }
            if (!spoken.isEmpty()) carry.computeIfAbsent(player.getUUID(), id -> new ArrayList<>()).addAll(spoken);
            watching.put(player.getUUID(), Set.copyOf(clear));
        }
        Map<UUID, List<Voice>> carriedNow = new HashMap<>();
        carry.forEach((speaker, routes) -> carriedNow.put(speaker, List.copyOf(routes)));
        voices = next.isEmpty() ? Map.of() : Map.copyOf(next);
        carried = carriedNow.isEmpty() ? Map.of() : Map.copyOf(carriedNow);
        watchers = Map.copyOf(watching);
    }

    /** Where a viber's mouth is while they are away: the double's eyes, or where they stood if it is gone. */
    private static Vec3 bodyEye(Vision vision) {
        if (vision.body != null && !vision.body.isRemoved()) return vision.body.getEyePosition();
        return vision.at.add(0, vision.player.getEyeHeight(net.minecraft.world.entity.Pose.STANDING), 0);
    }

    /** Who hears this speaker through their hologram (read on the voice thread). */
    public static List<Voice> voices(UUID speaker) { return voices.getOrDefault(speaker, List.of()); }

    /**
     * Voices carried across a vision (read on the voice thread): a viber's own, to the players by their body; and a
     * player's by a viber's body, to that viber, placed round them as round the double.
     */
    public static List<Voice> carried(UUID speaker) { return carried.getOrDefault(speaker, List.of()); }

    /**
     * Null unless {@code listener} is a viber in a vision; then the speakers they hear clearly, by their body. Any other
     * voice reaching them is from the vision (read on the voice thread).
     */
    public static @Nullable Set<UUID> heardClearly(UUID listener) { return watchers.get(listener); }

    /**
     * Whether {@code speaker} is a viber out of their body now (read on the voice thread). Their own voice is never
     * delivered where they watch: they speak from their body, or, as a hologram, through its own channel.
     */
    public static boolean away(UUID speaker) { return watchers.containsKey(speaker); }

    /** Whether {@code entity} is a viber walking unseen in a vision now (server side). */
    public static boolean ghost(@Nullable Entity entity) {
        if (!(entity instanceof ServerPlayer player)) return false;
        Vision vision = VISIONS.get(player.getUUID());
        return vision != null && vision.inside;
    }

    // --- Afterwards ---

    /** Where the last vision was, for a held Breach: within {@link #SPOT_TICKS} of it ending, else null. */
    public static @Nullable VibeFrequencies.Frequency spot(ServerPlayer player) {
        Spot spot = SPOTS.get(player.getUUID());
        return spot == null || spot.until() < player.serverLevel().getGameTime() ? null : spot.frequency();
    }

    /** The double was struck: the viber is torn back into their body, and the blow lands on them. True if it was a double. */
    public static boolean struck(Entity entity, DamageSource source, float amount) {
        if (!entity.getTags().contains(BODY_TAG)) return false;
        for (Vision vision : List.copyOf(VISIONS.values())) {
            if (vision.body != entity) continue;
            end(vision);
            vision.player.displayClientMessage(Component.translatable("vibe.heroesevolved.vision.torn"), true);
            vision.player.hurt(source, amount);
            return true;
        }
        return true;
    }

    /** A double whose vision is over (a restart, an unloaded chunk) must never be left standing. */
    public static boolean orphan(Entity entity) {
        if (spawning || !entity.getTags().contains(BODY_TAG)) return false;
        for (Vision vision : VISIONS.values()) if (vision.body == entity) return false;
        return true;
    }

    // --- Saved, so a crash never leaves anyone a spectator ---

    private static void save(Vision vision) {
        CompoundTag tag = new CompoundTag();
        tag.putString("dimension", vision.home.dimension().location().toString());
        tag.putDouble("x", vision.at.x);
        tag.putDouble("y", vision.at.y);
        tag.putDouble("z", vision.at.z);
        tag.putFloat("yaw", vision.yaw);
        tag.putFloat("pitch", vision.pitch);
        tag.putInt("mode", vision.mode.getId());
        CompoundTag persisted = vision.player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persisted.put(SAVE, tag);
        vision.player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static void clearSave(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!persisted.contains(SAVE)) return;
        persisted.remove(SAVE);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    /** Logging in still marked as in a vision (the server stopped mid-vision): back to the body, as they were. */
    public static void login(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!persisted.contains(SAVE) || VISIONS.containsKey(player.getUUID())) return;
        CompoundTag tag = persisted.getCompound(SAVE);
        clearSave(player);
        ResourceLocation dimension = ResourceLocation.tryParse(tag.getString("dimension"));
        ServerLevel level = dimension == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
        if (level == null) level = player.serverLevel();
        // Saved by a vision: adventure now (a spectator in saves from before Trello #278).
        GameType mode = GameType.byId(tag.getInt("mode")), now = player.gameMode.getGameModeForPlayer();
        if ((now == WATCHING || now == GameType.SPECTATOR) && now != mode) player.setGameMode(mode);
        player.gameMode.getGameModeForPlayer().updatePlayerAbilities(player.getAbilities());
        player.onUpdateAbilities();
        double x = tag.getDouble("x"), y = tag.getDouble("y"), z = tag.getDouble("z");
        player.teleportTo(level, x, y, z, tag.getFloat("yaw"), tag.getFloat("pitch"));
        if (player.level() == level) player.absMoveTo(x, y, z, tag.getFloat("yaw"), tag.getFloat("pitch"));
    }

    public static void forget(ServerPlayer player) {
        Vision vision = VISIONS.get(player.getUUID());
        if (vision != null) end(vision);
        SPOTS.remove(player.getUUID());
    }

    /** A later pick on the Breach wheel replaces what the last vision showed. */
    static void forgetSpot(ServerPlayer player) { SPOTS.remove(player.getUUID()); }

    static void clear() {
        for (Vision vision : List.copyOf(VISIONS.values())) end(vision);
        VISIONS.clear();
        SPOTS.clear();
        TOUCHED.clear();
        FORESEEN.clear();
        voices = Map.of();
        carried = Map.of();
        watchers = Map.of();
    }

    // --- For tests ---

    static boolean inside(ServerPlayer player) {
        Vision vision = VISIONS.get(player.getUUID());
        return vision != null && vision.inside;
    }

    static @Nullable Kind kind(ServerPlayer player) {
        Vision vision = VISIONS.get(player.getUUID());
        return vision == null ? null : vision.sight.kind();
    }

    static @Nullable StoryActorEntity body(ServerPlayer player) {
        Vision vision = VISIONS.get(player.getUUID());
        return vision == null ? null : vision.body;
    }

    static boolean projecting(ServerPlayer player) {
        Vision vision = VISIONS.get(player.getUUID());
        return vision != null && vision.hologram;
    }

    /** Tests: as if a vision had just shown {@code frequency}. */
    static void spotForTests(ServerPlayer player, VibeFrequencies.Frequency frequency) {
        SPOTS.put(player.getUUID(), new Spot(frequency, frequency.feet(), frequency.feet(), player.serverLevel().getGameTime() + SPOT_TICKS));
    }

    /** Ends a vision now (tests), as if its time were up. */
    static void wake(ServerPlayer player) {
        Vision vision = VISIONS.get(player.getUUID());
        if (vision != null) end(vision);
    }
}
