package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.FrequencyChoicePayload;
import com.jayptucker.heroesevolved.network.FrequencyListPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A viber's frequencies: places they have tuned (breach waypoints), each a world, a spot and a facing. Shift + Breach
 * opens the frequency wheel, where a click picks one as the place a held Breach goes; Glimpse's wheel opens a window to
 * one at once. A viber holds one at Power Level 1 and one more every four levels (six at Level 20), and World Frequency
 * adds two and reaches other dimensions. From Power Level {@link WayBack#LEVEL} the wheel also offers where they last
 * died ({@link #DEATH}). Saved in the player's persisted data, so they survive death.
 */
public final class VibeFrequencies {
    static final String KEY = "heroesevolved_vibe_frequencies", OLD_ANCHOR = "heroesevolved_vibe_anchor",
            LAST = "heroesevolved_vibe_last_frequency";
    /** A pick that means "where the last vision showed" ({@link VibeVisions#spot}), not a slot. */
    public static final int VISION = -2;
    /** A pick that means "where I last died" ({@link WayBack}), not a slot. */
    public static final int DEATH = -3;
    /** A pick that means "the marker a tapped Breach left" ({@link VibeBreaches#marked}), not a slot. */
    public static final int MARKER = -4;
    public static final int MOST = 8, LEVEL_STEP = 4, WORLD_BONUS = 2;
    /** Breach costs a little more stamina the farther it reaches: one per {@code BLOCKS_PER_STAMINA}, capped. */
    static final int BLOCKS_PER_STAMINA = 40, MOST_TRAVEL = 30, WORLD_TRAVEL = 15;
    private static final int LOAD_TICKS = 200;

    public record Frequency(String name, String biome, ResourceLocation dimension, Vec3 feet, float yaw) {
        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putString("name", name);
            tag.putString("biome", biome);
            tag.putString("dimension", dimension.toString());
            tag.putDouble("x", feet.x);
            tag.putDouble("y", feet.y);
            tag.putDouble("z", feet.z);
            tag.putFloat("yaw", yaw);
            return tag;
        }

        static @Nullable Frequency load(CompoundTag tag) {
            ResourceLocation dimension = ResourceLocation.tryParse(tag.getString("dimension"));
            Vec3 feet = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
            float yaw = tag.getFloat("yaw");
            if (dimension == null || !Double.isFinite(feet.lengthSqr()) || !Float.isFinite(yaw)) return null;
            return new Frequency(tag.getString("name"), tag.getString("biome"), dimension, feet, yaw);
        }

        Frequency named(String to) { return new Frequency(to, biome, dimension, feet, yaw); }
    }

    /** A pick from the wheel, waiting for the press it starts (in the same tick) to pay for it. */
    private record Pick(int slot, boolean glimpse, long at) {}

    private record Pending(ServerPlayer player, ServerLevel origin, ServerLevel target, Frequency frequency,
                           int slot, boolean glimpse, long expires) {
        void ticket(boolean open) {
            VibeBreaches.ticket(target, new ChunkPos(BlockPos.containing(frequency.feet())), player.getUUID(), open);
        }
    }

    private static final Map<UUID, Pick> PICKS = new HashMap<>();
    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    /** Which wheel each viber last opened, so marking or renaming reopens the same one. */
    private static final Map<UUID, Integer> MODES = new HashMap<>();

    private VibeFrequencies() {}

    static boolean worlds(ServerPlayer player) {
        return SkillTreeService.has(player, "vibe_world_frequency") || com.jayptucker.heroesevolved.amplify.Amplification.overcharged(player);
    }

    /** How many frequencies this viber can hold now. */
    public static int slots(ServerPlayer player) {
        return slots(PlayerProgressionService.getPowerLevel(player), worlds(player));
    }

    public static int slots(int powerLevel, boolean worlds) {
        return Math.min(MOST, 1 + Math.max(0, powerLevel) / LEVEL_STEP + (worlds ? WORLD_BONUS : 0));
    }

    /** The Power Level that adds the next slot, or 0 once no level adds one. */
    static int nextLevel(int powerLevel) {
        int next = (Math.max(0, powerLevel) / LEVEL_STEP + 1) * LEVEL_STEP;
        return next > PowerLevels.MAX ? 0 : next;
    }

    /** Every slot up to {@link #MOST}; empty slots are null. Moves the old single Attune Frequency anchor into slot 1. */
    public static Frequency[] all(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        Frequency[] out = new Frequency[MOST];
        ListTag list = persisted.getList(KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            int slot = tag.getInt("slot");
            if (slot >= 0 && slot < MOST && tag.contains("dimension")) out[slot] = Frequency.load(tag);
        }
        if (persisted.contains(OLD_ANCHOR)) {
            Frequency old = Frequency.load(persisted.getCompound(OLD_ANCHOR));
            if (old != null && out[0] == null) out[0] = old;
            persisted.remove(OLD_ANCHOR);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
            save(player, out);
        }
        return out;
    }

    /** The frequency in {@code slot}, or where the player last died for {@link #DEATH}; null if none. */
    public static @Nullable Frequency get(ServerPlayer player, int slot) {
        if (slot == DEATH) return WayBack.frequency(player);
        if (slot == VISION) return VibeVisions.spot(player);
        if (slot >= FRIENDS) { ServerPlayer friend = friend(player, slot); return friend == null ? null : beside(friend); }
        return slot < 0 || slot >= MOST ? null : all(player)[slot];
    }

    // --- Friends on the Dial ---

    /** Slots from here on are teammates, each by their own number, so a pick stays theirs whoever comes and goes. */
    public static final int FRIENDS = FrequencyListPayload.FRIENDS;
    private static final int MOST_FRIENDS = 8;

    private static int friendSlot(ServerPlayer friend) { return FRIENDS + (friend.getUUID().hashCode() & 0xFFFF); }
    /** Teammates who are about, nearest first: only a real team counts, not everyone who can't be hurt. */
    static List<ServerPlayer> friends(ServerPlayer player) {
        if (!VibeMoves.has(player, "friends_on_the_dial") || player.getTeam() == null) return List.of();
        return player.server.getPlayerList().getPlayers().stream()
                .filter(f -> f != player && f.isAlive() && !f.isSpectator() && player.isAlliedTo(f) && VibeBreaches.travelWorld(f.serverLevel()))
                .sorted(java.util.Comparator.comparingDouble(f -> f.level() == player.level() ? f.distanceToSqr(player) : Double.MAX_VALUE))
                .limit(MOST_FRIENDS).toList();
    }
    private static @Nullable ServerPlayer friend(ServerPlayer player, int slot) {
        for (ServerPlayer f : friends(player)) if (friendSlot(f) == slot) return f;
        return null;
    }
    /** Two steps in front of them, coming out toward them. */
    private static Frequency beside(ServerPlayer friend) {
        Vec3 ahead = Vec3.directionFromRotation(0, friend.getYRot());
        return new Frequency(friend.getGameProfile().getName(), "", friend.level().dimension().location(), friend.position().add(ahead.scale(2.2)), friend.getYRot() + 180);
    }

    private static void save(ServerPlayer player, Frequency[] slots) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        ListTag list = new ListTag();
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == null) continue;
            CompoundTag tag = slots[i].save();
            tag.putInt("slot", i);
            list.add(tag);
        }
        persisted.put(KEY, list);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    /** Tunes the spot where the viber stands into {@code slot}. */
    public static boolean mark(ServerPlayer player, int slot) {
        if (!VibeService.nativePower(player) || !VibeService.active(player)) return false;
        if (slot < 0 || slot >= slots(player)) return VibeBreaches.fail(player, "slot_locked");
        VibeBreaches.Mouth mouth = VibeBreaches.markable(player);
        if (mouth == null) return false;
        Frequency[] all = all(player);
        BlockPos at = player.blockPosition();
        String biome = player.serverLevel().getBiome(at).unwrapKey()
                .map(key -> "biome." + key.location().getNamespace() + "." + key.location().getPath()).orElse("");
        String name = all[slot] == null ? "" : all[slot].name();
        all[slot] = new Frequency(name, biome, mouth.level().dimension().location(), mouth.feet(), player.getYRot());
        save(player, all);
        ArmPosePayload.show(player, ArmPose.VIBE_READ, 18);
        VibeGeometry.privatePiece(player, Piece.VIBE_BREACH_ARRIVE, mouth.center(), mouth.center().add(mouth.direction()), 1, -1, 0);
        StyleOps.sound(mouth.level(), mouth.center(), SoundEvents.LODESTONE_COMPASS_LOCK, 1, 1.4F);
        player.displayClientMessage(Component.translatable("vibe.heroesevolved.attuned", slot + 1,
                at.getX(), at.getY(), at.getZ()), true);
        return true;
    }

    public static boolean forget(ServerPlayer player, int slot) {
        Frequency[] all = all(player);
        if (slot < 0 || slot >= MOST || all[slot] == null) return false;
        all[slot] = null;
        save(player, all);
        return true;
    }

    public static boolean rename(ServerPlayer player, int slot, String name) {
        Frequency[] all = all(player);
        if (slot < 0 || slot >= MOST || all[slot] == null) return false;
        String clean = name.replaceAll("[\\p{Cntrl}§]", "").strip();
        all[slot] = all[slot].named(clean.length() > 32 ? clean.substring(0, 32) : clean);
        save(player, all);
        return true;
    }

    /** The world a frequency is in, if it exists and lets a breach in. */
    static @Nullable ServerLevel world(ServerPlayer player, Frequency frequency) {
        ServerLevel world = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, frequency.dimension()));
        return world == null || !VibeBreaches.travelWorld(world) ? null : world;
    }

    /** Why a breach can't reach this frequency now, or null if it can. */
    static @Nullable String refusal(ServerPlayer player, @Nullable Frequency frequency) {
        if (frequency == null) return "no_frequency";
        if (!VibeBreaches.travelWorld(player.serverLevel())) return VibeBreaches.sealedHere(player.serverLevel());
        ServerLevel world = world(player, frequency);
        if (world == null) return "restricted";
        // A friend is reached wherever they are.
        if (world != player.serverLevel() && !worlds(player) && friends(player).stream().noneMatch(f -> beside(f).equals(frequency))) return "other_world";
        BlockPos feet = BlockPos.containing(frequency.feet());
        if (!world.getWorldBorder().isWithinBounds(feet) || feet.getY() < world.getMinBuildHeight()
                || feet.getY() + 3 >= world.getMaxBuildHeight()) return "no_exit";
        if (world == player.serverLevel() && frequency.feet().distanceToSqr(player.position()) < 25) return "at_frequency";
        return null;
    }

    /** Extra stamina for a breach to {@code slot}: one per 40 blocks (up to 30), or 15 to another world. */
    static int travel(ServerPlayer player, Frequency frequency) {
        ServerLevel world = world(player, frequency);
        if (world == null) return 0;
        if (world != player.serverLevel()) return WORLD_TRAVEL;
        return Math.min(MOST_TRAVEL, (int) (Math.sqrt(frequency.feet().distanceToSqr(player.position())) / BLOCKS_PER_STAMINA));
    }

    // --- The wheel ---

    /**
     * Opens the frequency wheel: Shift + Breach, or Glimpse. Only a native viber has frequencies to show. From
     * {@link WayBack#LEVEL} Breach's wheel also lists where they last died (slot {@link #DEATH}), with why it can't be
     * reached when it can't; below that level it isn't sent at all.
     */
    public static boolean wheel(ServerPlayer player, int mode) {
        if (!VibeService.nativePower(player) || !VibeBreaches.canOpen(player)) return false;
        MODES.put(player.getUUID(), mode);
        Frequency[] all = all(player);
        List<FrequencyListPayload.Entry> entries = new ArrayList<>();
        for (int i = 0; i < MOST; i++) {
            Frequency frequency = all[i];
            if (frequency != null) entries.add(entry(player, i, frequency, refusal(player, frequency) == null));
        }
        String deathNote = "";
        boolean wayBack = mode == FrequencyListPayload.BREACH && WayBack.unlocked(player);
        if (wayBack) {
            Frequency death = WayBack.frequency(player);
            String refused = WayBack.refusal(player);
            deathNote = refused == null ? "" : "vibe.heroesevolved." + refused;
            if (death != null) entries.add(entry(player, DEATH, death, refused == null));
        }
        for (ServerPlayer friend : friends(player)) {
            Frequency place = beside(friend);
            entries.add(entry(player, friendSlot(friend), place, refusal(player, place) == null));
        }
        int level = PlayerProgressionService.getPowerLevel(player);
        int selected = mode == FrequencyListPayload.BREACH ? last(player) : -1;
        PacketDistributor.sendToPlayer(player, new FrequencyListPayload(mode, entries, slots(player),
                slots(PowerLevels.MAX, true), nextLevel(level), level, worlds(player), VibeBreaches.aimRange(player),
                selected, wayBack, deathNote));
        ArmPosePayload.show(player, ArmPose.VIBE_READ, 10);
        return true;
    }

    private static FrequencyListPayload.Entry entry(ServerPlayer player, int slot, Frequency frequency, boolean reachable) {
        ServerLevel world = slot == DEATH ? WayBack.world(player, frequency) : world(player, frequency);
        boolean here = world == player.serverLevel();
        int distance = here ? (int) Math.sqrt(frequency.feet().distanceToSqr(player.position())) : -1;
        return new FrequencyListPayload.Entry(slot, frequency.name(), frequency.biome(), frequency.dimension().toString(),
                Mth.floor(frequency.feet().x), Mth.floor(frequency.feet().y), Mth.floor(frequency.feet().z), distance, reachable);
    }

    /**
     * A click on the wheel. A Breach pick only chooses where a held Breach goes; glimpses go through the normal press,
     * so they pay and cool down as one.
     */
    /** One click on the wheel. True if it did what it asked (a glimpse: if it began). */
    public static boolean choose(ServerPlayer player, int op, int slot, String name) {
        if (com.jayptucker.heroesevolved.telepathy.PossessionService.locked(player)) return false;
        if (!VibeService.nativePower(player) || !VibeBreaches.canOpen(player)) return false;
        boolean special = op == FrequencyChoicePayload.SELECT && (slot == -1 || slot == DEATH)
                || slot >= FRIENDS && (op == FrequencyChoicePayload.SELECT || op == FrequencyChoicePayload.GLIMPSE);
        if (!special && (slot < 0 || slot >= slots(player))) return VibeBreaches.fail(player, "slot_locked");
        int mode = MODES.getOrDefault(player.getUUID(), 0);
        return switch (op) {
            case FrequencyChoicePayload.SELECT -> select(player, slot);
            case FrequencyChoicePayload.GLIMPSE -> { chooseDestination(player, slot, true); yield true; }
            case FrequencyChoicePayload.MARK -> { boolean done = mark(player, slot); if (done) wheel(player, mode); yield done; }
            case FrequencyChoicePayload.FORGET -> { boolean done = forget(player, slot); if (done) wheel(player, mode); yield done; }
            case FrequencyChoicePayload.RENAME -> { boolean done = rename(player, slot, name); if (done) wheel(player, mode); yield done; }
            default -> false;
        };
    }

    /**
     * Picks where a held Breach goes: a tuned slot, where you look (-1), or where you fell ({@link #DEATH}, from
     * {@link WayBack#LEVEL}). Nothing opens yet. The pick replaces a marker or a vision's spot, since it is newer.
     */
    static boolean select(ServerPlayer player, int slot) {
        if (slot == DEATH) {
            if (!WayBack.unlocked(player)) return VibeBreaches.fail(player, "slot_locked");
            String refused = WayBack.refusal(player);
            if ("way_back.none".equals(refused)) return VibeBreaches.fail(player, refused);
        } else if (slot < -1 || slot != -1 && get(player, slot) == null) {
            return VibeBreaches.fail(player, "no_frequency");
        }
        remember(player, slot);
        VibeBreaches.unmark(player, false);
        VibeVisions.forgetSpot(player);
        Component where = slot == -1 ? Component.translatable("vibe.heroesevolved.pick.aim")
                : slot == DEATH ? Component.translatable("vibe.heroesevolved.pick.death")
                : label(get(player, slot), slot);
        player.displayClientMessage(Component.translatable("vibe.heroesevolved.picked", where), true);
        StyleOps.sound(player.serverLevel(), player.getEyePosition(), SoundEvents.AMETHYST_BLOCK_CHIME, .35F, 1.4F);
        return true;
    }

    /** What the wheel calls a tuned slot: its name, else its biome and number, else "Frequency" and number. */
    private static Component label(Frequency frequency, int slot) {
        if (!frequency.name().isEmpty()) return Component.literal(frequency.name());
        if (!frequency.biome().isEmpty()) return Component.translatable(frequency.biome()).append(" " + (slot + 1));
        return Component.literal("Frequency " + (slot + 1));
    }

    private static void chooseDestination(ServerPlayer player, int slot, boolean glimpse) {
        if (VibeBreaches.isOpen(player)) {
            VibeBreaches.fail(player, "already_open");
            return;
        }
        Pending pending = PENDING.get(player.getUUID());
        if (pending != null && pending.slot() == slot && pending.glimpse() == glimpse
                && pending.frequency().equals(get(player, slot))) return;
        cancelPending(player);
        activatePick(player, slot, glimpse);
    }

    static void prepare(ServerPlayer player, ServerLevel target, Frequency frequency, int slot, boolean glimpse) {
        Pending pending = new Pending(player, player.serverLevel(), target, frequency, slot, glimpse,
                player.server.overworld().getGameTime() + LOAD_TICKS);
        PENDING.put(player.getUUID(), pending);
        pending.ticket(true);
        player.displayClientMessage(Component.translatable("vibe.heroesevolved.loading_frequency"), true);
    }

    static boolean loaded(ServerLevel level, Frequency frequency) {
        BlockPos base = BlockPos.containing(frequency.feet());
        return level.hasChunksAt(base.offset(-5, -2, -5), base.offset(5, 4, 5));
    }

    /**
     * As {@link #loaded(ServerLevel, Frequency)}, with the wider search ({@link BreachGround}) round where the viber fell
     * for {@link #DEATH} and round what a vision showed for {@link #VISION}.
     */
    static boolean loaded(ServerLevel level, Frequency frequency, int slot) {
        return slot == DEATH || slot == VISION ? BreachGround.loaded(level, frequency.feet()) : loaded(level, frequency);
    }

    /**
     * The Breach key held down: the same paid press a glimpse pick makes, for {@code slot} (or -1, {@link #VISION},
     * {@link #DEATH} or {@link #MARKER}).
     */
    static void press(ServerPlayer player, int slot) {
        cancelPending(player);
        activatePick(player, slot, false);
    }

    /**
     * Remembers where a held Breach goes: a slot, -1 (where the viber looks) or {@link #DEATH}. Picked on the wheel, and
     * kept when a breach opens. Saved, so it survives death.
     */
    static void remember(ServerPlayer player, int slot) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putInt(LAST, slot);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    /** The frequency picked for a held Breach (or the one a breach last went to), or -1 (where the viber looks) if none. */
    public static int last(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return persisted.contains(LAST) ? persisted.getInt(LAST) : -1;
    }

    /**
     * Where a held Breach key goes: the marker a tap left ({@link VibeBreaches#marked}), else what a vision has just
     * shown, else the frequency picked on the wheel if it can still be reached from here, else where the viber looks.
     * Where You Fell, once picked, is always tried, so a hold says why it can't open rather than opening somewhere else.
     */
    static int holdTarget(ServerPlayer player) {
        if (VibeBreaches.marked(player)) return MARKER;
        // In the Ossuary nothing leads out, so a held key opens where the viber looks, whatever was picked.
        if (!VibeBreaches.travelWorld(player.serverLevel())) return -1;
        if (VibeVisions.spot(player) != null) return VISION;
        int last = last(player);
        if (last == DEATH) return WayBack.unlocked(player) ? DEATH : -1;
        if (last < 0 || last >= slots(player) && last < FRIENDS) return -1;
        return refusal(player, get(player, last)) == null ? last : -1;
    }

    private static void activatePick(ServerPlayer player, int slot, boolean glimpse) {
        PICKS.put(player.getUUID(), new Pick(slot, glimpse, player.serverLevel().getGameTime()));
        try {
            PowerFeedback.report(player, AbilityUseService.activateAction(player,
                    glimpse ? "vibe_1_1" : Loadout.base(AbilitySlot.SECONDARY), false));
        } finally {
            PICKS.remove(player.getUUID());
        }
    }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (Pending pending : List.copyOf(PENDING.values())) {
            ServerPlayer player = pending.player();
            if (player.server != server) continue;
            if (player.serverLevel() != pending.origin() || !VibeBreaches.canOpen(player)) {
                cancelPending(player);
            } else if (pending.slot() >= slots(player) && pending.slot() < FRIENDS || now >= pending.expires()
                    || (pending.slot() >= FRIENDS ? get(player, pending.slot()) == null : !pending.frequency().equals(get(player, pending.slot())))) {
                cancelPending(player);
                VibeBreaches.fail(player, pending.slot() == DEATH ? "way_back.no_ground" : "no_exit");
            } else if (loaded(pending.target(), pending.frequency(), pending.slot())) {
                cancelPending(player);
                activatePick(player, pending.slot(), pending.glimpse());
            }
        }
    }

    /** Package-visible for tests: a breach is waiting for its destination to load. */
    static boolean pending(ServerPlayer player) { return PENDING.containsKey(player.getUUID()); }

    static boolean cancelPending(ServerPlayer player) {
        Pending pending = PENDING.remove(player.getUUID());
        if (pending == null) return false;
        pending.ticket(false);
        return true;
    }

    /** The wheel's pick this press is for: a slot, or -1 for where the viber looks. Null for a press from the key. */
    static @Nullable Integer picked(ServerPlayer player, boolean glimpse) {
        Pick pick = PICKS.get(player.getUUID());
        if (pick == null || pick.glimpse() != glimpse || pick.at() != player.serverLevel().getGameTime()) return null;
        return pick.slot();
    }

    static void forget(ServerPlayer player) {
        PICKS.remove(player.getUUID());
        cancelPending(player);
        MODES.remove(player.getUUID());
    }

    static void clear() {
        PICKS.clear();
        PENDING.values().forEach(pending -> pending.ticket(false));
        PENDING.clear();
        MODES.clear();
    }
}
