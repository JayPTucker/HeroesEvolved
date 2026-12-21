package com.jayptucker.heroesevolved.asylum;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PowerWipe;
import com.jayptucker.heroesevolved.combat.BossLives;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.structure.Blueprint;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Asylum (Trello #257): where a fighter wakes after spending their last life against the Wither or the End's finale
 * ({@code combat/BossLives.lastLight}). A pale place between, in its own dimension, and a trial set by the universe: is
 * this one worthy to go back? Each fallen player gets a wing of their own ({@code tools/draft-asylum.py} draws it) with
 * Hiro waiting in it, and eight trials, each shut by a veil of white glass until it is passed:
 * <ol>
 *   <li>the Bells: four bells play a tune; ring it back, three times, longer and faster each time;</li>
 *   <li>the Lamps: light the five lamps as the west wall shows, though every lever flips its neighbours too;</li>
 *   <li>the Lit Path: a light runs across a dark floor once and is gone; cross where it went;</li>
 *   <li>the Leap: a pit from wall to wall and five stones standing in it;</li>
 *   <li>the Weights: four plates held down at once, the chest one weight short: put down something you carry;</li>
 *   <li>the Unlit Maze: a new maze for every stay, and blind inside it;</li>
 *   <li>the Riddle: the one in black asks; a wrong answer earns a wait and a new riddle;</li>
 *   <li>the Two Doors: two guides, one who always lies, one question between them.</li>
 * </ol>
 * Past the doors Hiro waits by a column of light. Stepping into it sends them home with nothing they were given: no
 * power, no Power Level or Mastery, no skills, class or ranks ({@link PowerWipe#unmake}); what they carry, they keep, and
 * their lives in both fights are whole again. Powers don't answer in the Asylum ({@code Dampening.dampened}) and nothing
 * hurts there. Every answer comes from the stay's seed, so no two wings are alike.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Asylum {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "asylum"));
    public static final String BLUEPRINT = "asylum";
    /** Wings stand this far apart along x, their floors at this height; a wing runs this far along z from its anchor. */
    public static final int SPACING = 64, FLOOR_Y = 64, LENGTH = 132;
    /** The veils: one shut before each of the eight trials. */
    public static final int VEILS = 8;
    /** Past the Two Doors: {@link AsylumData.Stay#opened} once through the right one. */
    public static final int THROUGH = 9;
    /** Where a player starts each room, by {@link AsylumData.Stay#opened}. */
    static final String[] SPAWNS = {"spawn:arrival", "spawn:bells", "spawn:lamps", "spawn:path", "spawn:leap", "spawn:weights",
            "spawn:maze", "spawn:riddle", "spawn:doors", "spawn:threshold"};
    /** The Bells: how many, the notes in each of the three rounds, ticks between notes in each, and the quiet before a replay. */
    public static final int BELLS = 4;
    public static final int[] ROUND_NOTES = {4, 5, 6}, ROUND_TICKS = {16, 13, 11};
    public static final int REPLAY_TICKS = 160;
    /** The Lit Path: ticks between stones lighting, and how many stay lit behind the light as it runs. */
    public static final int STEP_TICKS = 6, TRAIL = 3;
    /** The Lamps: the fewest levers a pattern may take. */
    public static final int LAMP_PULLS = 3;
    /** How long a player stands in the light before it takes them home; how long the one in black makes them wait after a wrong answer. */
    public static final int LIGHT_TICKS = 40, RIDDLE_WAIT = 200;
    static final int HIRO_VOICE = 118, WHITE_VOICE = 150, BLACK_VOICE = 72;
    public static final String TAG = "heroesevolved_asylum", HIRO = "heroesevolved_asylum_hiro",
            WHITE = "heroesevolved_asylum_white", BLACK = "heroesevolved_asylum_black", WEIGHT = "heroesevolved_asylum_weight";

    /** Players whose last light has gone off, to be taken in at the next tick (never inside the blow that felled them). */
    private static final Map<UUID, Pending> PENDING = new LinkedHashMap<>();
    /**
     * Everyone staying, held by their ServerPlayer (game-test and other mods' fake players are in no player list and the
     * level doesn't tick them): a login puts the new one in.
     */
    private static final Map<UUID, ServerPlayer> HERE = new LinkedHashMap<>();

    private record Pending(ServerPlayer player, BossLives.Fight fight) {}
    /** What isn't worth saving: where each player is in a room's moment. */
    private static final Map<UUID, Live> LIVE = new HashMap<>();
    private static final Map<String, List<BlockPos>> MARKS = new ConcurrentHashMap<>();
    private static final Map<String, int[]> BOXES = new ConcurrentHashMap<>();

    static final class Live {
        int ticks, round, heard, tune = -1, lastTune = -10_000, path = -1, pathWait, light, riddleWait;
        boolean greeting, farewell, shown, asked;
        int hinted = -1;
    }

    private Asylum() {}

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    public static boolean inside(Entity entity) { return entity.level().dimension() == DIMENSION; }

    /** Whether {@code p} is staying in the Asylum (or is about to). */
    public static boolean staying(ServerPlayer p) {
        return PENDING.containsKey(p.getUUID()) || AsylumData.get(p.getServer()).stay(p.getUUID()) != null;
    }

    /**
     * {@code p} has died: true if the Asylum takes the death instead, and it must be cancelled ({@code combat/BossLives.died}).
     * A fighter whose last light has gone off, waiting a tick to wake here, loses nothing more. Someone staying who dies in
     * the Asylum (nothing hurts there, so only {@code /kill} or the void) is whole again at the start of the room they're
     * on, carrying everything they carried: a cancelled death has to be healed, or they lie at no health, and a respawn
     * would leave their belongings behind. A death anywhere else (an admin moved them out) is an ordinary one, and the
     * respawn brings them back to their room ({@link #keep}).
     */
    public static boolean fell(ServerPlayer p) {
        if (!held(p)) return false;
        boolean pending = PENDING.containsKey(p.getUUID());
        AsylumData.Stay stay = pending ? null : AsylumData.get(p.getServer()).stay(p.getUUID());
        ServerLevel level = p.getServer().getLevel(DIMENSION);
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        p.fallDistance = 0;
        if (!pending) place(p, level, stay);
        return true;
    }

    /**
     * Would {@link #fell} hold this death off, with nothing changed? Waiting a tick to wake here after a last light, or
     * staying here now. Asked by a rewind's death listener (time/TimeRewindService), which must not offer to undo it.
     */
    public static boolean held(ServerPlayer p) {
        if (PENDING.containsKey(p.getUUID())) return true;
        AsylumData.Stay stay = AsylumData.get(p.getServer()).stay(p.getUUID());
        ServerLevel level = p.getServer().getLevel(DIMENSION);
        return stay != null && level != null && p.level() == level;
    }

    /** The blueprint's cells marked {@code marker}, relative to a wing's anchor. */
    public static List<BlockPos> marks(String marker) {
        return MARKS.computeIfAbsent(marker, m -> List.copyOf(Blueprint.load(BLUEPRINT).markerOffsets(m)));
    }

    public static BlockPos mark(String marker) {
        List<BlockPos> all = marks(marker);
        if (all.isEmpty()) throw new IllegalStateException("The Asylum has no @" + marker);
        return all.getFirst();
    }

    /** The cells marked {@code marker} as a box of offsets: {x0, x1, z0, z1}, inclusive. */
    public static int[] box(String marker) {
        return BOXES.computeIfAbsent(marker, m -> {
            int[] b = {Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE};
            for (BlockPos c : marks(m)) {
                b[0] = Math.min(b[0], c.getX());
                b[1] = Math.max(b[1], c.getX());
                b[2] = Math.min(b[2], c.getZ());
                b[3] = Math.max(b[3], c.getZ());
            }
            return b;
        });
    }

    /** The z offset of veil {@code n}'s wall (1 to 8); past the last, the Two Doors' wall. */
    static int wallZ(int n) { return n > VEILS ? mark("door:west").getZ() : mark("veil:" + n).getZ(); }

    /** Whether offset {@code o} is inside trial room {@code n} (behind veil n, before the next wall). */
    static boolean inRoom(BlockPos o, int n) { return o.getZ() > wallZ(n) && o.getZ() < wallZ(n + 1); }

    /** The anchor of wing {@code slot}: the floor where its fallen player wakes. */
    public static BlockPos base(int slot) { return new BlockPos(slot * SPACING, FLOOR_Y, 0); }

    public static BlockPos at(AsylumData.Stay stay, BlockPos offset) { return base(stay.slot).offset(offset); }

    // ------------------------------------------------------------------
    // The trials' answers, from each stay's seed
    // ------------------------------------------------------------------

    /**
     * The Bells' tune: which bell (0 west to 3 east) rings for each note, as long as the last round's; each round plays
     * the first {@link #ROUND_NOTES} of it. Never the same bell twice running.
     */
    public static int[] tune(AsylumData.Stay stay) {
        Random r = new Random(stay.seed * 31 + 7);
        int[] notes = new int[ROUND_NOTES[ROUND_NOTES.length - 1]];
        for (int i = 0; i < notes.length; i++) {
            int n;
            do n = r.nextInt(BELLS); while (i > 0 && n == notes[i - 1]);
            notes[i] = n;
        }
        return notes;
    }

    /** The lamps lever {@code i} flips: its own and the ones beside it. */
    public static int flips(int lever) { return ((1 << lever) | (1 << lever + 1) | (lever > 0 ? 1 << lever - 1 : 0)) & 0b11111; }

    /** The lamps a set of pulls lights, starting from all dark (bit i: lever i pulled an odd number of times). */
    public static int lit(int pulls) {
        int lit = 0;
        for (int i = 0; i < 5; i++) if ((pulls >> i & 1) == 1) lit ^= flips(i);
        return lit;
    }

    /**
     * The fewest pulls that light {@code pattern}, as a set of levers; -1 if nothing can. (Five lamps flipped this way
     * can't make every pattern: pulling levers 0, 1, 3 and 4 changes nothing, so every pattern that can be made has two
     * answers.)
     */
    public static int answer(int pattern) {
        int best = -1;
        for (int pulls = 0; pulls < 32; pulls++)
            if (lit(pulls) == pattern && (best < 0 || Integer.bitCount(pulls) < Integer.bitCount(best))) best = pulls;
        return best;
    }

    /** The Lamps' pattern: bit i set means lamp i lit; one that takes at least {@link #LAMP_PULLS} pulls. */
    public static int lamps(AsylumData.Stay stay) {
        List<Integer> hard = new ArrayList<>();
        for (int pattern = 1; pattern < 32; pattern++) {
            int a = answer(pattern);
            if (a >= 0 && Integer.bitCount(a) >= LAMP_PULLS) hard.add(pattern);
        }
        return hard.get((int) Math.floorMod(stay.seed * 0x9E3779B97F4A7C15L >>> 7, (long) hard.size()));
    }

    /** The Lit Path: its stones in the order the light runs over them, from the near edge to the far one (offsets x, z). */
    public static List<int[]> path(AsylumData.Stay stay) {
        int[] b = box("tile");
        Random r = new Random(stay.seed * 17 + 3);
        List<int[]> cells = new ArrayList<>();
        int x = r.nextInt(b[1] - b[0] + 1) + b[0];
        for (int z = b[2]; z <= b[3]; z++) {
            cells.add(new int[] {x, z});
            // Nearly every row turns: the light walks sideways along it before the next step forward.
            if (z < b[3] && r.nextInt(5) != 0) {
                int span = 1 + r.nextInt(3), dir = x - span < b[0] ? 1 : x + span > b[1] ? -1 : r.nextBoolean() ? 1 : -1;
                int to = Math.clamp(x + dir * span, b[0], b[1]);
                for (int step = Integer.signum(to - x); x != to; ) {
                    x += step;
                    cells.add(new int[] {x, z});
                }
            }
        }
        return cells;
    }

    static boolean onPath(AsylumData.Stay stay, int x, int z) {
        for (int[] c : path(stay)) if (c[0] == x && c[1] == z) return true;
        return false;
    }

    /**
     * The Unlit Maze: the open cells (offsets x, z, packed by {@link #cell}) of a maze with one way through, halls on even
     * offsets from the maze's first row, from the middle of its near row to the middle of its far row.
     */
    public static Set<Long> maze(AsylumData.Stay stay) {
        int[] b = box("maze");
        Random r = new Random(stay.seed * 7 + 11);
        Set<Long> open = new java.util.HashSet<>();
        java.util.ArrayDeque<int[]> stack = new java.util.ArrayDeque<>();
        int[] start = {0, b[2]};
        open.add(cell(start[0], start[1]));
        stack.push(start);
        int[][] steps = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}};
        while (!stack.isEmpty()) {
            int[] at = stack.peek();
            List<int[]> next = new ArrayList<>();
            for (int[] d : steps) {
                int x = at[0] + d[0], z = at[1] + d[1];
                if (x >= b[0] && x <= b[1] && z >= b[2] && z <= b[3] && !open.contains(cell(x, z))) next.add(new int[] {x, z});
            }
            if (next.isEmpty()) {
                stack.pop();
                continue;
            }
            int[] to = next.get(r.nextInt(next.size()));
            open.add(cell((at[0] + to[0]) / 2, (at[1] + to[1]) / 2));
            open.add(cell(to[0], to[1]));
            stack.push(to);
        }
        return open;
    }

    public static long cell(int x, int z) { return ((long) x << 32) | (z & 0xFFFFFFFFL); }

    /** Which riddle the one in black asks now: a new one after every wrong answer. */
    static int riddle(AsylumData.Stay stay) { return (int) Math.floorMod(stay.seed + stay.riddles, (long) AsylumTalk.RIDDLES); }

    /** Which reply (0 up) answers the riddle the one in black asks now. */
    public static int riddleAnswer(AsylumData.Stay stay) { return AsylumTalk.answer(riddle(stay)); }

    /** New answers at the Two Doors: which door leads on, and which guide lies. */
    static void shuffle(AsylumData.Stay stay) {
        Random r = new Random(stay.seed + 101L * ++stay.shuffles);
        stay.westRight = r.nextBoolean();
        stay.whiteLies = r.nextBoolean();
        stay.asked = false;
    }

    // ------------------------------------------------------------------
    // Coming in
    // ------------------------------------------------------------------

    /** {@code p}'s last light has gone off in {@code fight}: they wake in the Asylum at the next tick. */
    public static void admit(ServerPlayer p, BossLives.Fight fight) { PENDING.put(p.getUUID(), new Pending(p, fight)); }

    static void enter(ServerPlayer p, BossLives.Fight fight) {
        MinecraftServer server = p.getServer();
        ServerLevel level = server.getLevel(DIMENSION);
        if (level == null) {
            HeroesEvolved.LOGGER.error("The Asylum's dimension is missing; {} goes straight home", p.getName().getString());
            home(p, null, true);
            return;
        }
        var end = EndBattle.current();
        if (end != null) end.party.remove(p.getUUID());
        Dialogue.quit(p);
        AsylumData data = AsylumData.get(server);
        AsylumData.Stay stay = data.stay(p.getUUID());
        if (stay == null) {
            stay = data.begin(p.getUUID(), fight.name(), level.random.nextLong(), p.gameMode.getGameModeForPlayer());
            build(level, stay, p.getInventory().isEmpty());
        }
        LIVE.put(p.getUUID(), new Live());
        HERE.put(p.getUUID(), p);
        p.stopRiding();
        p.removeAllEffects();
        p.clearFire();
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        place(p, level, stay);
        if (stay.previous != GameType.CREATIVE && stay.previous != GameType.SPECTATOR) p.setGameMode(GameType.ADVENTURE);
        p.sendSystemMessage(Component.translatable("asylum.heroesevolved.wake").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        HeroesEvolved.LOGGER.info("{} woke in the Asylum (wing {}) after the {}", p.getName().getString(), stay.slot, fight);
    }

    /** Puts {@code p} at the start of the room they are on. */
    static void place(ServerPlayer p, ServerLevel level, AsylumData.Stay stay) {
        BlockPos to = at(stay, mark(SPAWNS[Math.min(stay.opened, THROUGH)]));
        level.getChunk(to);
        p.teleportTo(level, to.getX() + .5, to.getY() + 1, to.getZ() + .5, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
    }

    /** Sends {@code p} back to the start of the room they're on, with a line in chat saying why. */
    static void back(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, String why) {
        BlockPos to = at(stay, mark(SPAWNS[Math.min(stay.opened, THROUGH)]));
        p.teleportTo(to.getX() + .5, to.getY() + 1, to.getZ() + .5);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        level.playSound(null, to, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1F, .5F);
        say(p, why);
    }

    static void say(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable("asylum.heroesevolved." + key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** The box round wing {@code slot}: everything in it, from the pit's floor to the ceiling. */
    static AABB wing(int slot) {
        BlockPos base = base(slot);
        return new AABB(base.getX() - 8, base.getY() - 4, base.getZ() - 4, base.getX() + 9, base.getY() + 8, base.getZ() + LENGTH + 2);
    }

    /**
     * Keeps wing {@code slot}'s chunks loaded while someone stays in it (or lets them go): its people stand the whole
     * length of it, and Hiro steps ahead into rooms the player hasn't reached.
     */
    static void hold(ServerLevel level, int slot, boolean hold) {
        BlockPos base = base(slot);
        for (int cx = (base.getX() - 8) >> 4; cx <= (base.getX() + 8) >> 4; cx++)
            for (int cz = (base.getZ() - 4) >> 4; cz <= (base.getZ() + LENGTH + 2) >> 4; cz++)
                level.setChunkForced(cx, cz, hold);
    }

    /**
     * Builds wing {@code stay.slot} fresh: the rooms, this stay's answers (the Lamps' pattern, the maze), the chest's
     * weights and its people. {@code emptyHanded}: the player came carrying nothing, so the chest holds every weight the
     * plates need rather than one short.
     */
    static void build(ServerLevel level, AsylumData.Stay stay, boolean emptyHanded) {
        BlockPos base = base(stay.slot);
        hold(level, stay.slot, true);
        clear(level, stay.slot);
        Blueprint.load(BLUEPRINT).place(level, base, Rotation.NONE);
        int pattern = lamps(stay);
        for (int i = 0; i < 5; i++)
            level.setBlock(at(stay, mark("shown:" + i)), ((pattern >> i) & 1) == 1 ? LIT : DARK, 3);
        // A wing used before keeps its chest (the blueprint lays the same block back): empty it of the last stay's things.
        if (level.getBlockEntity(at(stay, mark("supply"))) instanceof ChestBlockEntity chest) {
            chest.clearContent();
            for (int i = 0; i < (emptyHanded ? 3 : 2); i++) chest.setItem(i * 4 + 9 + (emptyHanded ? 0 : 2), weight());
        }
        carve(level, stay);
        shuffle(stay);
        person(level, stay, CivilianEntity.HIRO, HIRO, mark("hiro:0"), 180);
        person(level, stay, CivilianEntity.GUIDE_LIGHT, WHITE, mark("guide:light"), 180);
        person(level, stay, CivilianEntity.GUIDE_DARK, BLACK, mark("guide:riddle"), 180);
        AsylumData.get(level.getServer()).changed();
    }

    /** One of the Weights' stones, marked so the room knows its own from what a player puts down. */
    static ItemStack weight() {
        ItemStack stone = new ItemStack(Items.COBBLESTONE);
        stone.set(DataComponents.CUSTOM_NAME, Component.translatable("asylum.heroesevolved.weight").withStyle(ChatFormatting.WHITE));
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(WEIGHT, true);
        stone.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stone;
    }

    static boolean isWeight(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(WEIGHT);
    }

    /** Carves this stay's maze out of the solid block the blueprint leaves (its halls one wide, floor to ceiling). */
    static void carve(ServerLevel level, AsylumData.Stay stay) {
        int[] b = box("maze");
        Set<Long> open = maze(stay);
        for (int x = b[0]; x <= b[1]; x++)
            for (int z = b[2]; z <= b[3]; z++) {
                if (!open.contains(cell(x, z))) continue;
                for (int y = 1; y <= 5; y++) {
                    BlockPos at = at(stay, new BlockPos(x, y, z));
                    if (level.getBlockState(at).is(Blocks.QUARTZ_BRICKS)) level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
    }

    private static void person(ServerLevel level, AsylumData.Stay stay, int look, String tag, BlockPos offset, float yaw) {
        CivilianEntity person = CivilianEntity.create(level, look);
        if (person == null) return;
        BlockPos at = at(stay, offset);
        person.moveTo(at.getX() + .5, at.getY() + 1, at.getZ() + .5, yaw, 0);
        person.setYHeadRot(yaw);
        person.setYBodyRot(yaw);
        person.addTag(TAG);
        person.addTag(tag);
        person.addTag(TAG + "_" + stay.slot);
        person.setCustomName(Component.translatable("asylum.heroesevolved.name." + tag.substring(TAG.length() + 1)));
        person.setCustomNameVisible(true);
        level.addFreshEntity(person);
    }

    /** Everything that isn't a player in wing {@code slot}: its people, dropped weights. */
    static void clear(ServerLevel level, int slot) {
        for (Entity e : level.getEntities((Entity) null, wing(slot), e -> !(e instanceof Player))) e.discard();
    }

    public static @Nullable CivilianEntity person(ServerLevel level, AsylumData.Stay stay, String tag) {
        for (CivilianEntity c : level.getEntitiesOfClass(CivilianEntity.class, wing(stay.slot), c -> c.getTags().contains(tag))) return c;
        return null;
    }

    // ------------------------------------------------------------------
    // Going home
    // ------------------------------------------------------------------

    /**
     * Ends {@code p}'s stay and sends them home to where they would respawn. {@code unmake}: as through the light, with
     * nothing they were given (the admin's Release can let them out whole instead). Their lives come back either way.
     */
    public static boolean release(ServerPlayer p, boolean unmake) {
        boolean pending = PENDING.remove(p.getUUID()) != null;
        AsylumData.Stay stay = AsylumData.get(p.getServer()).end(p.getUUID());
        LIVE.remove(p.getUUID());
        HERE.remove(p.getUUID());
        // Someone who isn't staying, about to be taken in or standing here has nothing to be let out of. Until December
        // 2026 they were sent to their bed anyway, healed and given every life back, and the light's unmaking took their
        // power: the console's Cancel all events moved every online player home, and its "home through the light" button
        // wiped the power of a player who had never been here.
        if (stay == null && !pending && !inside(p)) return false;
        if (stay != null) {
            ServerLevel level = p.getServer().getLevel(DIMENSION);
            if (level != null) {
                clear(level, stay.slot);
                hold(level, stay.slot, false);
            }
        }
        // Only a stay ends in the light's unmaking; a stray let out goes home as they were.
        home(p, stay, unmake && stay != null);
        return true;
    }

    private static void home(ServerPlayer p, @Nullable AsylumData.Stay stay, boolean unmake) {
        Dialogue.quit(p);
        p.removeEffect(MobEffects.BLINDNESS);
        ResourceLocation lost = unmake ? PowerWipe.unmake(p) : null;
        BossLives.restore(p);
        GameType back = stay == null ? GameType.SURVIVAL : stay.previous;
        if (p.gameMode.getGameModeForPlayer() != back && (stay != null || p.gameMode.getGameModeForPlayer() == GameType.ADVENTURE)) p.setGameMode(back);
        DimensionTransition t = p.findRespawnPositionAndUseSpawnBlock(false, DimensionTransition.DO_NOTHING);
        ServerLevel to = t.newLevel();
        Vec3 pos = t.pos();
        if (to.dimension() == DIMENSION) {
            to = p.getServer().overworld();
            pos = Vec3.atBottomCenterOf(to.getSharedSpawnPos());
        }
        p.teleportTo(to, pos.x, pos.y, pos.z, t.yRot(), t.xRot());
        p.setHealth(p.getMaxHealth());
        p.fallDistance = 0;
        ScreenTintPayload.send(p, 0xF0FFFFFF, 40, ScreenTintPayload.Style.FLASH);
        p.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1F, 1.4F);
        if (unmake) {
            p.sendSystemMessage(Component.translatable("asylum.heroesevolved.home").withStyle(ChatFormatting.WHITE));
            if (lost != null) p.sendSystemMessage(Component.translatable("asylum.heroesevolved.lost",
                    Component.translatable("ability." + lost.getNamespace() + "." + lost.getPath())).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        } else {
            p.sendSystemMessage(Component.translatable("asylum.heroesevolved.released").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    // ------------------------------------------------------------------
    // The rooms
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!PENDING.isEmpty()) {
            var due = List.copyOf(PENDING.values());
            PENDING.clear();
            for (Pending next : due) if (!next.player().hasDisconnected()) enter(next.player(), next.fight());
        }
        ServerLevel level = server.getLevel(DIMENSION);
        if (level == null) return;
        AsylumData data = AsylumData.get(server);
        for (ServerPlayer p : List.copyOf(HERE.values())) {
            AsylumData.Stay stay = data.stay(p.getUUID());
            if (stay == null || p.hasDisconnected()) {
                HERE.remove(p.getUUID());
                continue;
            }
            if (p.level() == level) room(level, p, stay, LIVE.computeIfAbsent(p.getUUID(), k -> new Live()));
        }
        // Nobody stays here without a reason: someone who wandered in (not an admin looking round) is let out.
        if (server.getTickCount() % 20 == 0)
            for (ServerPlayer p : List.copyOf(level.players()))
                if (data.stay(p.getUUID()) == null && !PENDING.containsKey(p.getUUID()) && !p.isCreative() && !p.isSpectator()) home(p, null, false);
    }

    static void room(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, Live live) {
        live.ticks++;
        if (live.ticks % 100 == 0) p.getFoodData().setFoodLevel(20);
        BlockPos o = p.blockPosition().subtract(base(stay.slot));
        // Hiro speaks once he's there to: a new wing's people come in with its chunks a moment after it's built.
        if (stay.opened == 0 && !live.greeting && live.ticks > 40 && (person(level, stay, HIRO) != null || live.ticks > 200)) {
            live.greeting = true;
            greet(level, p, stay);
        }
        if (stay.opened >= 1 && stay.opened <= VEILS && live.hinted != stay.opened) {
            live.hinted = stay.opened;
            hint(p, stay.opened);
        }
        switch (stay.opened) {
            case 1 -> bells(level, p, stay, live, o);
            case 2 -> { if (live.ticks % 20 == 0 && lampsLit(level, stay) == lamps(stay)) open(level, p, stay, 3); }
            case 3 -> path(level, p, stay, live, o);
            case 4 -> leap(level, p, stay, o);
            case 5 -> { if (live.ticks % 10 == 0 && platesHeld(level, stay)) open(level, p, stay, 6); }
            case 6 -> maze(level, p, stay, live, o);
            case 7 -> riddle(level, p, stay, live);
            case 8 -> doors(level, p, stay, o);
            case THROUGH -> threshold(level, p, stay, live);
            default -> { }
        }
    }

    /** Veil {@code n} melts (n from 1 to 8), what the trial before it left is put right, and Hiro steps ahead. */
    static void open(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, int n) {
        if (stay.opened >= n) return;
        stay.opened = n;
        AsylumData.get(level.getServer()).changed();
        if (n <= VEILS) {
            for (BlockPos cell : marks("veil:" + n)) {
                BlockPos at = at(stay, cell);
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                level.sendParticles(ParticleTypes.END_ROD, at.getX() + .5, at.getY() + .5, at.getZ() + .5, 3, .3, .3, .3, .02);
            }
            BlockPos mid = at(stay, marks("veil:" + n).get(marks("veil:" + n).size() / 2));
            level.playSound(null, mid, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.4F, 1.2F);
            level.playSound(null, mid, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, .8F, 1.5F);
        }
        switch (n) {
            case 4 -> darken(level, stay);
            case 6 -> giveBack(level, p, stay);
            case 7 -> p.removeEffect(MobEffects.BLINDNESS);
            case 8 -> step(level, person(level, stay, BLACK), at(stay, mark("guide:dark")));
            default -> { }
        }
        hiroTo(level, stay, n);
    }

    /** Hiro steps through time to where he waits in room {@code n} (by the light, past the doors). */
    static void hiroTo(ServerLevel level, AsylumData.Stay stay, int n) {
        step(level, person(level, stay, HIRO), at(stay, mark("hiro:" + Math.min(n, THROUGH))));
    }

    /** One of the wing's people steps ahead to {@code to}, in a flicker of light. */
    static void step(ServerLevel level, @Nullable CivilianEntity who, BlockPos to) {
        if (who == null) return;
        level.sendParticles(ParticleTypes.END_ROD, who.getX(), who.getY() + 1, who.getZ(), 12, .25, .5, .25, .03);
        who.teleportTo(to.getX() + .5, to.getY() + 1, to.getZ() + .5);
        who.setYRot(180);
        who.setYHeadRot(180);
        who.setYBodyRot(180);
        level.sendParticles(ParticleTypes.END_ROD, to.getX() + .5, to.getY() + 2, to.getZ() + .5, 12, .25, .5, .25, .03);
        level.playSound(null, to, SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, .5F, 1.7F);
    }

    // ---- I. the Bells

    static void bells(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, Live live, BlockPos o) {
        // Quiet and unanswered a while: the tune plays again (never in the middle of an answer).
        if (live.tune < 0 && live.heard == 0 && inRoom(o, 1) && live.ticks - live.lastTune > REPLAY_TICKS) live.tune = 0;
        if (live.tune < 0) return;
        int speed = ROUND_TICKS[live.round];
        if (live.tune % speed == 0) {
            int note = live.tune / speed;
            if (note >= ROUND_NOTES[live.round]) {
                live.tune = -1;
                live.lastTune = live.ticks;
                return;
            }
            ring(level, stay, tune(stay)[note]);
        }
        live.tune++;
    }

    static void ring(ServerLevel level, AsylumData.Stay stay, int bell) {
        BlockPos at = at(stay, mark("bell:" + bell));
        BlockState state = level.getBlockState(at);
        if (state.getBlock() instanceof BellBlock b) b.attemptToRing(null, level, at, state.getValue(BellBlock.FACING));
        level.sendParticles(ParticleTypes.END_ROD, at.getX() + .5, at.getY() + 1.2, at.getZ() + .5, 8, .15, .3, .15, .02);
    }

    /** {@code p} rings bell {@code bell}: the next note of this round's tune, or the round again from its start. */
    static void rung(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, Live live, int bell) {
        ring(level, stay, bell);
        if (live.tune >= 0) return;
        int[] notes = tune(stay);
        if (notes[live.heard] == bell) {
            if (++live.heard < ROUND_NOTES[live.round]) return;
            if (live.round + 1 >= ROUND_NOTES.length) {
                open(level, p, stay, 2);
                return;
            }
            // The round is answered: the next one, longer and quicker, after a breath.
            live.round++;
            live.heard = 0;
            live.lastTune = live.ticks - REPLAY_TICKS + 40;
            level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2F, 1.4F);
            say(p, "bells.round");
            return;
        }
        live.heard = 0;
        live.lastTune = live.ticks - REPLAY_TICKS + 30;
        level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1F, .5F);
        say(p, "bells.wrong");
    }

    // ---- II. the Lamps

    /** A lamp lit, and dark: the same two blocks as the pattern in the wall across the room. */
    static final BlockState LIT = Blocks.SHROOMLIGHT.defaultBlockState(), DARK = Blocks.POLISHED_BLACKSTONE.defaultBlockState();

    /** The lamps lit now, as bits (lamp 0 the north end). */
    public static int lampsLit(ServerLevel level, AsylumData.Stay stay) {
        int lit = 0;
        for (int i = 0; i < 5; i++) if (level.getBlockState(at(stay, mark("lamp:" + i))).is(Blocks.SHROOMLIGHT)) lit |= 1 << i;
        return lit;
    }

    /** {@code p} pulls lever {@code lever}: it flips its own lamp and the ones beside it. */
    public static void pull(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, int lever) {
        BlockPos at = at(stay, mark("lever:" + lever));
        BlockState state = level.getBlockState(at);
        if (state.hasProperty(BlockStateProperties.POWERED)) level.setBlock(at, state.cycle(BlockStateProperties.POWERED), 3);
        level.playSound(null, at, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, .4F, .6F);
        if (stay.opened != 2) return;
        int flip = flips(lever);
        for (int i = 0; i < 5; i++) {
            if ((flip >> i & 1) == 0) continue;
            BlockPos lamp = at(stay, mark("lamp:" + i));
            level.setBlock(lamp, level.getBlockState(lamp).is(Blocks.SHROOMLIGHT) ? DARK : LIT, 3);
        }
        if (lampsLit(level, stay) == lamps(stay)) open(level, p, stay, 3);
    }

    // ---- III. the Lit Path

    static void path(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, Live live, BlockPos o) {
        int[] b = box("tile");
        List<int[]> cells = path(stay);
        if (live.pathWait > 0 && --live.pathWait == 0) live.path = 0;
        // The first time they reach the edge it runs once, after a breath; after a wrong stone, again by itself.
        if (live.path < 0 && live.pathWait == 0 && !live.shown && o.getZ() >= b[2] - 2 && o.getZ() < b[2]) {
            live.shown = true;
            live.pathWait = 20;
        }
        if (live.path >= 0) {
            boolean done = false;
            if (live.path % STEP_TICKS == 0) {
                int k = live.path / STEP_TICKS;
                if (k < cells.size()) {
                    BlockPos at = at(stay, new BlockPos(cells.get(k)[0], 0, cells.get(k)[1]));
                    level.setBlock(at, Blocks.SHROOMLIGHT.defaultBlockState(), 3);
                    level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .8F, 1.2F + k * .03F);
                }
                // The light runs on and the stones behind it go dark again: no one sees the whole path at once.
                int gone = k - TRAIL;
                if (gone >= 0 && gone < cells.size())
                    level.setBlock(at(stay, new BlockPos(cells.get(gone)[0], 0, cells.get(gone)[1])), Blocks.SMOOTH_BASALT.defaultBlockState(), 3);
                done = gone >= cells.size() - 1;
            }
            live.path = done ? -1 : live.path + 1;
        }
        if (o.getZ() > b[3]) {
            open(level, p, stay, 4);
            return;
        }
        if (!p.onGround()) return;
        BlockPos under = BlockPos.containing(p.getX(), p.getY() - .2, p.getZ()).subtract(base(stay.slot));
        if (under.getY() != 0 || under.getX() < b[0] || under.getX() > b[1] || under.getZ() < b[2] || under.getZ() > b[3]) return;
        if (onPath(stay, under.getX(), under.getZ())) return;
        // A wrong stone: it gives, and they're back at the edge to watch the light run again.
        darken(level, stay);
        live.path = -1;
        live.pathWait = 30;
        back(level, p, stay, "path.wrong");
    }

    static void darken(ServerLevel level, AsylumData.Stay stay) {
        for (BlockPos tile : marks("tile")) {
            BlockPos at = at(stay, tile);
            if (!level.getBlockState(at).is(Blocks.SMOOTH_BASALT)) level.setBlock(at, Blocks.SMOOTH_BASALT.defaultBlockState(), 3);
        }
    }

    // ---- IV. the Leap

    static void leap(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, BlockPos o) {
        if (p.getY() < base(stay.slot).getY() + .5) {
            back(level, p, stay, "leap.fell");
            return;
        }
        if (p.onGround() && o.getZ() >= mark("landing").getZ() && inRoom(o, 4)) open(level, p, stay, 5);
    }

    // ---- V. the Weights

    static boolean platesHeld(ServerLevel level, AsylumData.Stay stay) {
        for (int i = 0; i < 4; i++) {
            BlockState plate = level.getBlockState(at(stay, mark("plate:" + i)));
            if (!plate.hasProperty(BlockStateProperties.POWER) || plate.getValue(BlockStateProperties.POWER) == 0) return false;
        }
        return true;
    }

    /** The Weights are passed: the room's own stones go, and whatever {@code p} put down comes back to them. */
    static void giveBack(ServerLevel level, ServerPlayer p, AsylumData.Stay stay) {
        boolean any = false;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, wing(stay.slot))) {
            if (isWeight(item.getItem())) {
                level.sendParticles(ParticleTypes.END_ROD, item.getX(), item.getY() + .2, item.getZ(), 4, .1, .1, .1, .02);
                item.discard();
                continue;
            }
            item.teleportTo(p.getX(), p.getY() + .3, p.getZ());
            item.setNoPickUpDelay();
            any = true;
        }
        if (any) say(p, "weights.back");
    }

    // ---- VI. the Unlit Maze

    static void maze(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, Live live, BlockPos o) {
        int[] b = box("maze");
        boolean in = o.getZ() >= b[2] && o.getZ() <= b[3] && o.getX() >= b[0] - 1 && o.getX() <= b[1] + 1;
        if (in && live.ticks % 10 == 0) p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false, false));
        if (in && o.getX() == 0 && o.getZ() == b[3]) open(level, p, stay, 7);
    }

    // ---- VII. the Riddle

    static void riddle(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, Live live) {
        if (live.riddleWait > 0) live.riddleWait--;
        if (live.asked || Dialogue.of(p) != null) return;
        CivilianEntity black = person(level, stay, BLACK);
        // The first time they come near, he asks without being asked.
        if (black != null && black.distanceToSqr(p) < 16) {
            live.asked = true;
            ask(level, p, stay, live, black);
        }
    }

    static void ask(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, Live live, CivilianEntity black) {
        if (live.riddleWait > 0) {
            talk(p, black, AsylumTalk.riddleWait());
            return;
        }
        boolean[] solved = {false};
        talk(p, black, AsylumTalk.riddle(riddle(stay), () -> solved[0] = true, () -> {
            stay.riddles++;
            live.riddleWait = RIDDLE_WAIT;
            AsylumData.get(level.getServer()).changed();
        }), () -> { if (solved[0]) open(level, p, stay, 8); });
    }

    // ---- VIII. the Two Doors

    static void doors(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, BlockPos o) {
        if (o.getZ() <= mark("door:west").getZ()) return;
        boolean west = o.getX() < 0;
        if (west == stay.westRight) {
            open(level, p, stay, THROUGH);
            say(p, "doors.right");
            return;
        }
        shuffle(stay);
        AsylumData.get(level.getServer()).changed();
        back(level, p, stay, "doors.wrong");
    }

    // ---- the Threshold

    static void threshold(ServerLevel level, ServerPlayer p, AsylumData.Stay stay, Live live) {
        CivilianEntity hiro = person(level, stay, HIRO);
        if (!live.farewell && hiro != null && hiro.distanceToSqr(p) < 25) {
            live.farewell = true;
            talk(p, hiro, AsylumTalk.farewell());
        }
        BlockPos under = BlockPos.containing(p.getX(), p.getY() - .2, p.getZ()).subtract(base(stay.slot));
        if (!marks("light").contains(under)) {
            live.light = 0;
            return;
        }
        live.light++;
        if (live.light % 10 == 1) {
            ScreenTintPayload.send(p, (Math.min(255, 60 + live.light * 4) << 24) | 0xFFFFFF, 14, ScreenTintPayload.Style.FLASH);
            level.playSound(null, p.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 1F, 1F + live.light * .02F);
        }
        if (live.light >= LIGHT_TICKS) release(p, true);
    }

    // ------------------------------------------------------------------
    // Talking
    // ------------------------------------------------------------------

    static void greet(ServerLevel level, ServerPlayer p, AsylumData.Stay stay) {
        CivilianEntity hiro = person(level, stay, HIRO);
        if (hiro == null) {
            open(level, p, stay, 1);
            return;
        }
        talk(p, hiro, AsylumTalk.greeting(), () -> open(level, p, stay, 1));
    }

    /** Hiro's word as each veil opens: in the dialogue box (no character speaks in chat), from him if he's there. */
    static void hint(ServerPlayer p, int room) {
        Component name = Component.translatable("asylum.heroesevolved.name.hiro").withStyle(ChatFormatting.GOLD);
        Component line = Component.translatable("asylum.heroesevolved.hint." + room);
        AsylumData.Stay stay = AsylumData.get(p.getServer()).stay(p.getUUID());
        CivilianEntity hiro = stay == null ? null : person(p.serverLevel(), stay, HIRO);
        if (hiro != null) com.jayptucker.heroesevolved.story.dialogue.Speech.say(p, hiro, name, HIRO_VOICE, line, false);
        else com.jayptucker.heroesevolved.story.dialogue.Speech.voice(p, name, HIRO_VOICE, line, false);
    }

    static void talk(ServerPlayer p, CivilianEntity speaker, Dialogue.Script script) { talk(p, speaker, script, null); }

    static void talk(ServerPlayer p, CivilianEntity speaker, Dialogue.Script script, @Nullable Runnable after) {
        int voice = speaker.getTags().contains(WHITE) ? WHITE_VOICE : speaker.getTags().contains(BLACK) ? BLACK_VOICE : HIRO_VOICE;
        speaker.look(p);
        Dialogue.start(p, speaker, speaker.getDisplayName(), voice, script, () -> {
            speaker.stopLooking();
            if (after != null) after.run();
        });
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !inside(p)) return;
        if (!(event.getTarget() instanceof CivilianEntity person) || !person.getTags().contains(TAG)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        talkTo(p, person);
    }

    /** {@code p} speaks to {@code person}, one of the people of their own wing: Hiro or a guide, as the trial stands. */
    public static void talkTo(ServerPlayer p, CivilianEntity person) {
        AsylumData.Stay stay = AsylumData.get(p.getServer()).stay(p.getUUID());
        if (stay == null || !person.getTags().contains(TAG + "_" + stay.slot) || Dialogue.of(p) != null) return;
        ServerLevel level = p.serverLevel();
        if (person.getTags().contains(HIRO)) {
            if (stay.opened == 0) greet(level, p, stay);
            else if (stay.opened >= THROUGH) talk(p, person, AsylumTalk.farewell());
            else talk(p, person, AsylumTalk.hint(stay.opened));
            return;
        }
        boolean white = person.getTags().contains(WHITE);
        if (!white && stay.opened == 7) {
            Live live = LIVE.computeIfAbsent(p.getUUID(), k -> new Live());
            live.asked = true;
            ask(level, p, stay, live, person);
        } else if (stay.opened < (white ? 8 : 7)) talk(p, person, AsylumTalk.notYet(white));
        else if (stay.opened >= THROUGH) talk(p, person, AsylumTalk.after(white));
        else talk(p, person, AsylumTalk.guide(white, stay, () -> {
            stay.asked = true;
            AsylumData.get(p.getServer()).changed();
        }));
    }

    /** The Bells and the Lamps' levers answer the Asylum, not vanilla: a bell rings a note, a lever flips three lamps. */
    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !inside(p)) return;
        BlockState state = p.level().getBlockState(event.getPos());
        boolean bell = state.getBlock() instanceof BellBlock, lever = state.getBlock() instanceof LeverBlock;
        if (!bell && !lever) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        AsylumData.Stay stay = AsylumData.get(p.getServer()).stay(p.getUUID());
        if (stay == null) return;
        BlockPos o = event.getPos().subtract(base(stay.slot));
        if (bell) {
            for (int i = 0; i < BELLS; i++)
                if (mark("bell:" + i).equals(o)) {
                    Live live = LIVE.computeIfAbsent(p.getUUID(), k -> new Live());
                    if (stay.opened == 1) rung(p.serverLevel(), p, stay, live, i);
                    else ring(p.serverLevel(), stay, i);
                }
            return;
        }
        for (int i = 0; i < 5; i++) if (mark("lever:" + i).equals(o)) pull(p.serverLevel(), p, stay, i);
    }

    // ------------------------------------------------------------------
    // Safe here, and kept here
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void hurt(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && inside(p) && !com.jayptucker.heroesevolved.combat.BossGear.unstoppable(event.getSource()))
            event.setCanceled(true);
    }

    /** Someone with a stay who is somewhere else (an admin moved them out, and they died or logged in): back to their room. */
    static void keep(ServerPlayer p) {
        AsylumData.Stay stay = AsylumData.get(p.getServer()).stay(p.getUUID());
        ServerLevel level = p.getServer().getLevel(DIMENSION);
        if (stay == null || level == null) return;
        HERE.put(p.getUUID(), p);
        if (inside(p)) return;
        place(p, level, stay);
        if (stay.previous != GameType.CREATIVE && stay.previous != GameType.SPECTATOR) p.setGameMode(GameType.ADVENTURE);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) { if (event.getEntity() instanceof ServerPlayer p) keep(p); }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) keep(p); }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        LIVE.remove(event.getEntity().getUUID());
        HERE.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        PENDING.clear();
        LIVE.clear();
        HERE.clear();
    }

    // ------------------------------------------------------------------
    // Admin
    // ------------------------------------------------------------------

    static final String[] ROOMS = {"waking (Hiro hasn't spoken)", "I, the Bells", "II, the Lamps", "III, the Lit Path", "IV, the Leap",
            "V, the Weights", "VI, the Unlit Maze", "VII, the Riddle", "VIII, the Two Doors", "the Threshold"};

    public static String describe(ServerPlayer p) {
        AsylumData.Stay stay = AsylumData.get(p.getServer()).stay(p.getUUID());
        if (stay == null) return p.getName().getString() + " is not in the Asylum.";
        return p.getName().getString() + " is in the Asylum, wing " + stay.slot + ", at " + ROOMS[Math.min(stay.opened, THROUGH)]
                + " (fell against the " + stay.fight.toLowerCase(java.util.Locale.ROOT) + ").";
    }

    /** The admin's Next: opens the room {@code p} is on, as if they had passed it. */
    public static boolean skip(ServerPlayer p) {
        AsylumData.Stay stay = AsylumData.get(p.getServer()).stay(p.getUUID());
        ServerLevel level = p.getServer().getLevel(DIMENSION);
        if (stay == null || level == null || stay.opened >= THROUGH) return false;
        int next = stay.opened + 1;
        if (stay.opened == 0 || stay.opened == 7) Dialogue.quit(p);
        open(level, p, stay, next);
        if (stay.opened >= THROUGH || !inside(p)) return true;
        place(p, level, stay);
        return true;
    }
}
