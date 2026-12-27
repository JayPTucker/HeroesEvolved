package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.mojang.authlib.properties.Property;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Golden statues of a village's heroes (Trello #269, replacing the memorial stones and busts). A hero who has ended two
 * troubles that saved a village gets one, once per village: the mayor unveils it when they come to be thanked
 * ({@link Mayors}), or the town puts it up itself when the thanks lapse. It is their own body in gold at {@link #SCALE}
 * times life size ({@link HeroStatue}), holding their power's signature gesture, on a deepslate plinth with a gold heart;
 * the plaque on its front names them and the town, and lists their latest saves, added to as they save it again. While
 * it stands, the village's traders take {@link #DISCOUNT} off for them.
 */
public final class Statues {
    /** The figure's size, times life. */
    public static final float SCALE = 1.5F;
    /** Saves a hero must end before the village casts them. */
    public static final int SAVES = 2;
    /** What the village's traders take off for a hero whose statue stands. */
    public static final float DISCOUNT = .2F;
    /**
     * How far from the bell a statue's middle stands, in the order tried: 6 to 12 leaves room to stand at the plaque
     * without crowding the bell; a cramped village gets one at 5 or 4 rather than none.
     */
    static final int[] RINGS = {6, 7, 8, 9, 10, 11, 12, 5, 4};
    /** Saves listed on the plaque's two side panels. */
    static final int LISTED = 4;

    private Statues() {}

    /** One hero's statue in one village: who, how they're cast, where it stands and what it's made of. */
    public static final class Statue {
        final UUID hero;
        String name;
        /** Their profile's "textures" property, or null (the client looks them up). */
        String skin;
        /** Their power ({@code heroesevolved:pyrokinesis}), or null until they're seen with one. */
        String power;
        /** The plinth's middle, on the ground; null until it's up. */
        BlockPos foot;
        float yaw;
        Direction front = Direction.NORTH;
        final List<BlockPos> blocks = new ArrayList<>();
        UUID figure;
        /** Who has been told the traders take a fifth off for them. */
        final Set<UUID> told = new HashSet<>();

        Statue(UUID hero, String name) { this.hero = hero; this.name = name; }

        public UUID hero() { return hero; }
        public String name() { return name; }
        public boolean raised() { return foot != null; }
        public BlockPos foot() { return foot; }
        public String power() { return power; }
        public UUID figure() { return figure; }
        /** The side of the plinth its plaque is on, facing the bell. */
        public Direction front() { return front; }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putUUID("hero", hero);
            t.putString("name", name);
            if (skin != null) t.putString("skin", skin);
            if (power != null) t.putString("power", power);
            if (foot != null) t.putLong("foot", foot.asLong());
            t.putFloat("yaw", yaw);
            t.putInt("front", front.get3DDataValue());
            t.putLongArray("blocks", blocks.stream().mapToLong(BlockPos::asLong).toArray());
            if (figure != null) t.putUUID("figure", figure);
            ListTag told = new ListTag();
            for (UUID id : this.told) told.add(NbtUtils.createUUID(id));
            t.put("told", told);
            return t;
        }

        static Statue load(CompoundTag t) {
            if (!t.hasUUID("hero")) return null;
            Statue s = new Statue(t.getUUID("hero"), t.getString("name"));
            s.skin = t.contains("skin") ? t.getString("skin") : null;
            s.power = t.contains("power") ? t.getString("power") : null;
            s.foot = t.contains("foot") ? BlockPos.of(t.getLong("foot")) : null;
            s.yaw = t.getFloat("yaw");
            s.front = Direction.from3DDataValue(t.getInt("front"));
            for (long b : t.getLongArray("blocks")) s.blocks.add(BlockPos.of(b));
            s.figure = t.hasUUID("figure") ? t.getUUID("figure") : null;
            for (Tag id : t.getList("told", Tag.TAG_INT_ARRAY)) s.told.add(NbtUtils.loadUUID(id));
            return s;
        }
    }

    // ------------------------------------------------------------------
    // The gesture
    // ------------------------------------------------------------------

    /** Each power's signature, as its body throws it: the statue holds this gesture. */
    private static final Map<String, ArmPose> GESTURES = Map.ofEntries(
            Map.entry("quake", ArmPose.QUAKE_UPHEAVAL), Map.entry("flight", ArmPose.FLIGHT_CALL),
            Map.entry("cryokinesis", ArmPose.CRYO_WHITEOUT), Map.entry("electrokinesis", ArmPose.ELECTRO_RELEASE),
            Map.entry("telekinesis", ArmPose.KINETIC_SLAM), Map.entry("telepathy", ArmPose.TELE_PUPPET),
            Map.entry("regeneration", ArmPose.REGEN_PAYBACK), Map.entry("time_manipulation", ArmPose.TIME_CRUSH),
            Map.entry("radiation", ArmPose.RAD_CUP), Map.entry("sonic_resonance", ArmPose.SONIC_SING),
            Map.entry("superspeed", ArmPose.SPEED_LUNGE), Map.entry("pyrokinesis", ArmPose.FIRE_RISE),
            Map.entry("invisibility", ArmPose.FORCE_NOVA), Map.entry("phasing", ArmPose.EARTH_RAISE),
            Map.entry("empathic_mimicry", ArmPose.MIMIC_ALL), Map.entry("matter_assembly", ArmPose.MATTER_FORM),
            Map.entry("vibe", ArmPose.VIBE_OPEN), Map.entry("shapeshifting", ArmPose.SHIFT_SLAM),
            Map.entry("hydrokinesis", ArmPose.WATER_RAISE), Map.entry("power_amplification", ArmPose.AMP_RAISE),
            Map.entry("power_absorption", ArmPose.ABSORB_DRAW),
            Map.entry("aurora", ArmPose.AURORA_CALL), Map.entry("sunborn", ArmPose.SUN_CALL),
            Map.entry("worldwalking", ArmPose.WW_CUT_UP),
            Map.entry("redshift", ArmPose.RS_FLYBY),
            Map.entry("heavyweight", ArmPose.HEAVY_ROOF),
            Map.entry("shade", ArmPose.SHADE_LIFT),
            Map.entry("overgrowth", ArmPose.OG_RAISE),
            Map.entry("entropy", ArmPose.ENT_PRINT),
            Map.entry("duplication", ArmPose.DUP_POINT),
            Map.entry("mirage", ArmPose.MIRAGE_SHOW));
    /** The moment of each gesture the statue is frozen at, in ticks since it began (most peak at about 10). */
    private static final Map<ArmPose, Float> PEAKS = Map.of();

    /** The gesture a statue of someone with {@code power} holds, or null. */
    public static ArmPose gesture(String power) {
        if (power == null || power.isEmpty()) return null;
        int colon = power.indexOf(':');
        return GESTURES.get(colon < 0 ? power : power.substring(colon + 1));
    }

    /** How far into {@code gesture} the statue is frozen, in ticks. */
    public static float peak(ArmPose gesture) { return PEAKS.getOrDefault(gesture, 10F); }

    /** Every power a statue can stand for, in a fixed order (previews). */
    public static List<String> powers() { return GESTURES.keySet().stream().sorted().toList(); }

    // ------------------------------------------------------------------
    // Raising one
    // ------------------------------------------------------------------

    /** {@code hero}'s statue in {@code v}, up or still to be unveiled, or null. */
    public static Statue of(VillageMemory.Village v, UUID hero) {
        for (Statue s : v.statues) if (s.hero.equals(hero)) return s;
        return null;
    }

    /** Every statue {@code v} has or owes. */
    public static List<Statue> all(VillageMemory.Village v) { return List.copyOf(v.statues); }

    /** The statue that stands in {@code v} for {@code player} (up, the village not fallen), or null. */
    public static Statue standing(VillageMemory.Village v, UUID player) {
        Statue s = v == null || v.fallen ? null : of(v, player);
        return s != null && s.raised() ? s : null;
    }

    /**
     * {@code v} owes {@code hero} a statue (their second save): it is cast but not up yet. The mayor unveils it
     * ({@link #raise}), or the town puts it up when the thanks lapse. Null if they already have one.
     */
    static Statue commission(VillageMemory.Village v, ServerPlayer hero) {
        if (of(v, hero.getUUID()) != null) return null;
        Statue s = new Statue(hero.getUUID(), hero.getName().getString());
        likeness(s, hero);
        v.statues.add(s);
        return s;
    }

    /** Takes the hero's look as they are: their skin and their power. */
    static void likeness(Statue s, ServerPlayer hero) {
        s.name = hero.getName().getString();
        for (Property textures : hero.getGameProfile().getProperties().get("textures")) { s.skin = textures.value(); break; }
        hero.getData(ModDataAttachments.PLAYER_ABILITIES).assignedPower().ifPresent(e -> s.power = e.getKey().toString());
    }

    /**
     * Puts {@code s} up by {@code v}'s bell: the plinth, the plaque and the figure. {@code unveil}: under a cloth that
     * lifts off it (the mayor showing it to the town), with the bell and a cheer. False if there's nowhere for it yet
     * (it is tried again later).
     */
    public static boolean raise(ServerLevel level, VillageMemory.Village v, Statue s, boolean unveil) {
        if (s.raised()) return true;
        Site site = site(level, v);
        if (site == null) return false;
        BlockPos c = site.centre;
        s.foot = c.immutable();
        s.front = site.front;
        s.yaw = yaw(c, v.bell);
        s.blocks.clear();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos at = c.offset(dx, 0, dz);
                level.setBlockAndUpdate(at, (dx == 0 && dz == 0 ? Blocks.GOLD_BLOCK : Blocks.POLISHED_DEEPSLATE).defaultBlockState());
                s.blocks.add(at.immutable());
            }
        Direction side = site.front.getClockWise();
        for (int k = -1; k <= 1; k++) s.blocks.add(c.relative(site.front, 2).relative(side, k).immutable());
        engrave(level, v, s);
        figure(level, v, s, unveil);
        if (unveil) {
            level.playSound(null, c, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.2F, 1.1F);
            level.playSound(null, c, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, .8F, .9F);
        }
        for (ServerPlayer p : level.players())
            if (p.blockPosition().distSqr(v.bell) <= 96 * 96)
                p.sendSystemMessage(Component.literal(v.name + " has raised a golden statue of " + s.name + " by its bell.").withStyle(ChatFormatting.GOLD));
        HeroesEvolved.LOGGER.info("{} raised a statue of {} at {}", v.name, s.name, c.toShortString());
        VillageMemory.get(level).setDirty();
        return true;
    }

    /**
     * Puts up a statue of {@code name} (no profile: a default skin from {@code hero}) holding {@code power}'s gesture at
     * {@code foot}, facing {@code front}, without looking for a site: for previews and tests that line them up.
     */
    public static Statue place(ServerLevel level, VillageMemory.Village v, UUID hero, String name, String power, BlockPos foot, Direction front) {
        Statue s = new Statue(hero, name);
        s.power = power;
        s.foot = foot.immutable();
        s.front = front;
        s.yaw = front.toYRot();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos at = foot.offset(dx, 0, dz);
                level.setBlockAndUpdate(at, (dx == 0 && dz == 0 ? Blocks.GOLD_BLOCK : Blocks.POLISHED_DEEPSLATE).defaultBlockState());
                s.blocks.add(at.immutable());
            }
        v.statues.add(s);
        figure(level, v, s, false);
        VillageMemory.get(level).setDirty();
        return s;
    }

    /** The figure on {@code s}'s plinth, made again if it's missing. */
    static void figure(ServerLevel level, VillageMemory.Village v, Statue s, boolean unveil) {
        HeroStatue figure = ModEntities.HERO_STATUE.get().create(level);
        if (figure == null) return;
        figure.moveTo(s.foot.getX() + .5, s.foot.getY() + 1, s.foot.getZ() + .5, s.yaw, 0);
        figure.cast(s, v.bell);
        if (unveil) figure.unveil();
        level.addFreshEntity(figure);
        s.figure = figure.getUUID();
    }

    /**
     * Writes {@code s}'s plaque: the middle panel names them, the town and how often they saved it; the side panels
     * list their latest saves, newest first. Called again whenever they save it again.
     */
    static void engrave(ServerLevel level, VillageMemory.Village v, Statue s) {
        if (!s.raised()) return;
        List<VillageMemory.Entry> saves = saves(v, s.hero);
        int n = saves.size();
        Direction side = s.front.getClockWise();
        BlockPos middle = s.foot.relative(s.front, 2);
        String name = s.name.length() > 15 ? s.name.substring(0, 15) : s.name;
        plaque(level, middle, s.front, v.bell, name, "who saved", v.name, n == 2 ? "twice" : n + " times");
        // Newest first: left panel (as you face it) the two latest, right the two before.
        String[] left = new String[4], right = new String[4];
        for (int i = 0; i < LISTED; i++) {
            String[] panel = i < 2 ? left : right;
            int row = (i % 2) * 2;
            if (i < n) {
                VillageMemory.Entry e = saves.get(n - 1 - i);
                List<String> title = VillageMemory.wrap(VillageMemory.title(e.what()), 1);
                panel[row] = title.isEmpty() ? "" : title.getFirst();
                panel[row + 1] = "Day " + e.day();
            } else {
                panel[row] = "";
                panel[row + 1] = "";
            }
        }
        plaque(level, middle.relative(side, -1), s.front, v.bell, left);
        plaque(level, middle.relative(side, 1), s.front, v.bell, right);
    }

    private static void plaque(ServerLevel level, BlockPos at, Direction front, BlockPos bell, String... lines) {
        BlockState here = level.getBlockState(at);
        if (!(here.getBlock() instanceof WallSignBlock) && !(here.canBeReplaced() && here.getFluidState().isEmpty())) return;
        VillageMemory.sign(level, at, bell, Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, front),
                DyeColor.YELLOW, true, lines);
    }

    /** {@code hero}'s saves of {@code v}, oldest first. */
    static List<VillageMemory.Entry> saves(VillageMemory.Village v, UUID hero) {
        List<VillageMemory.Entry> out = new ArrayList<>();
        for (VillageMemory.Entry e : v.history) if (e.outcome() == VillageMemory.Outcome.SAVED && hero.equals(e.heroId())) out.add(e);
        return out;
    }

    /** Whether {@code v} has room for a statue by its bell just now. */
    public static boolean room(ServerLevel level, VillageMemory.Village v) { return site(level, v) != null; }

    /** Where a statue goes and which way it faces. */
    private record Site(BlockPos centre, Direction front) {}

    /**
     * A flat, open three-by-three of sturdy, dry ground 6 to 12 blocks from the bell (4 or 5 if that's all there is), never on a path or a player's
     * floor, nor at a player's door, with room for the figure above its middle and for the plaque in front, facing the bell, apart from other
     * statues and stones. Null if there's nowhere yet.
     */
    private static Site site(ServerLevel level, VillageMemory.Village v) {
        PlayerHomes.Near homes = PlayerHomes.round(level, new net.minecraft.world.level.levelgen.structure.BoundingBox(v.bell).inflatedBy(16), PlayerHomes.STEP);
        for (int ring : RINGS)
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12 + ring * .41;
                int x = v.bell.getX() + (int) Math.round(Math.cos(a) * ring), z = v.bell.getZ() + (int) Math.round(Math.sin(a) * ring);
                BlockPos c = new BlockPos(x, v.bell.getY(), z);
                if (!level.hasChunkAt(c.offset(-3, 0, -3)) || !level.hasChunkAt(c.offset(3, 0, 3))) continue;
                c = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                if (Math.abs(c.getY() - v.bell.getY()) > 4 || apart(v, c) == false) continue;
                Direction front = Direction.getNearest(v.bell.getX() - x, 0, v.bell.getZ() - z);
                if (front.getAxis().isVertical() || homes.within(c, PlayerHomes.STEP + 1)) continue;
                if (fits(level, c, front)) return new Site(c, front);
            }
        return null;
    }

    private static boolean apart(VillageMemory.Village v, BlockPos c) {
        for (Statue s : v.statues) if (s.foot != null && s.foot.distSqr(c) < 6 * 6) return false;
        for (BlockPos m : v.memorials) if (m.distManhattan(c) < 4) return false;
        return c.distManhattan(v.bell) >= 4;
    }

    private static boolean fits(ServerLevel level, BlockPos c, Direction front) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos at = c.offset(dx, 0, dz);
                if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) != c.getY()) return false;
                if (!ground(level, at.below())) return false;
                int tall = dx == 0 && dz == 0 ? 5 : 3;
                for (int y = 0; y < tall; y++) if (!open(level, at.above(y))) return false;
            }
        Direction side = front.getClockWise();
        for (int k = -1; k <= 1; k++) {
            BlockPos at = c.relative(front, 2).relative(side, k);
            if (!open(level, at) || !open(level, at.above())) return false;
        }
        return true;
    }

    private static boolean ground(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        return s.isFaceSturdy(level, at, Direction.UP) && level.getFluidState(at).isEmpty() && !s.is(Blocks.DIRT_PATH)
                && !s.is(Blocks.FARMLAND) && !PlayerBuilt.is(level, at);
    }

    private static boolean open(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        return (s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty()) && !PlayerBuilt.is(level, at);
    }

    private static float yaw(BlockPos from, BlockPos to) {
        return (float) Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ()));
    }

    // ------------------------------------------------------------------
    // Keeping them
    // ------------------------------------------------------------------

    /**
     * Looks after {@code v}'s statues while it is loaded: old memorial stones and busts become statues (once), a missing
     * figure is cast again, one still owed is put up when the town has room for it, and a hero seen with a power (or a
     * new skin) lends it to a statue that didn't know it.
     */
    static void keep(ServerLevel level, VillageMemory.Village v) {
        if (v.fallen) return;
        if (!v.statued) convert(level, v);
        for (Statue s : List.copyOf(v.statues)) {
            ServerPlayer hero = level.getServer().getPlayerList().getPlayer(s.hero);
            boolean changed = false;
            if (hero != null && (s.power == null || s.skin == null)) {
                String power = s.power, skin = s.skin;
                likeness(s, hero);
                changed = !java.util.Objects.equals(power, s.power) || !java.util.Objects.equals(skin, s.skin);
            }
            if (!s.raised() || !level.areEntitiesLoaded(ChunkPos.asLong(s.foot))) continue;
            var figure = s.figure == null ? null : level.getEntity(s.figure);
            if (!(figure instanceof HeroStatue statue)) figure(level, v, s, false);
            else if (changed) statue.cast(s, v.bell);
        }
    }

    /** Whether {@code figure} still stands for a statue its village remembers. */
    static boolean remembered(ServerLevel level, HeroStatue figure) {
        VillageMemory.Village v = VillageMemory.find(level, figure.bell());
        if (v == null || v.fallen) return false;
        for (Statue s : v.statues) if (figure.getUUID().equals(s.figure)) return true;
        return false;
    }

    /**
     * Turns {@code v}'s memorial stones and busts (versions before 1.4) into statues: the stones and their signs, and the
     * busts with their plaques, come down; a hero who had a bust (two saves) gets a statue, cast from the bust's own
     * likeness. A stone for the lost stays. Blocks someone has changed since are left alone.
     */
    static void convert(ServerLevel level, VillageMemory.Village v) {
        Map<UUID, String> skins = new HashMap<>();
        List<BlockPos> keep = new ArrayList<>();
        for (BlockPos m : v.memorials) {
            if (!level.hasChunkAt(m)) return;   // try again when it's all loaded
        }
        for (BlockPos m : v.memorials) {
            BlockState s = level.getBlockState(m), above = level.getBlockState(m.above());
            if (s.is(Blocks.CHISELED_STONE_BRICKS) && above.getBlock() instanceof StandingSignBlock) {
                clear(level, m.above());
                clear(level, m);
            } else if (s.is(Blocks.POLISHED_DEEPSLATE) && above.is(Blocks.PLAYER_HEAD)) {
                if (level.getBlockEntity(m.above()) instanceof SkullBlockEntity skull && skull.getOwnerProfile() != null) {
                    var profile = skull.getOwnerProfile().gameProfile();
                    for (Property textures : profile.getProperties().get("textures")) { skins.put(profile.getId(), textures.value()); break; }
                }
                clear(level, m.above());
                clear(level, m);
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockState plaque = level.getBlockState(m.relative(d));
                    if (plaque.getBlock() instanceof WallSignBlock && plaque.getValue(WallSignBlock.FACING) == d) clear(level, m.relative(d));
                }
            } else if (s.is(Blocks.POLISHED_BLACKSTONE)) {
                keep.add(m);   // a stone for the lost stays
            }
        }
        v.memorials.clear();
        v.memorials.addAll(keep);
        for (UUID hero : v.busts) {
            if (of(v, hero) != null) continue;
            String name = v.names.get(hero);
            if (name == null) for (VillageMemory.Entry e : v.history) if (hero.equals(e.heroId()) && e.hero() != null) name = e.hero();
            Statue s = new Statue(hero, name == null ? "a hero" : name);
            s.skin = skins.get(hero);
            v.statues.add(s);
            raise(level, v, s, false);
        }
        v.busts.clear();
        v.statued = true;
        VillageMemory.get(level).setDirty();
        HeroesEvolved.LOGGER.info("{}'s memorials became {} statue(s)", v.name, v.statues.size());
    }

    private static void clear(ServerLevel level, BlockPos at) {
        level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
    }

    /** {@code v} fell: its statues come down (the plinths stay as rubble's footing, the figures go). */
    static void topple(ServerLevel level, VillageMemory.Village v) {
        for (Statue s : List.copyOf(v.statues)) take(level, v, s);
    }

    /** Takes {@code s} down: its figure and the blocks it put up (any still as it left them), and its record. */
    public static void take(ServerLevel level, VillageMemory.Village v, Statue s) {
        if (s.figure != null && level.getEntity(s.figure) instanceof HeroStatue figure) figure.discard();
        for (BlockPos b : s.blocks) {
            if (!level.hasChunkAt(b)) continue;
            BlockState here = level.getBlockState(b);
            if (here.is(Blocks.GOLD_BLOCK) || here.is(Blocks.POLISHED_DEEPSLATE) || here.getBlock() instanceof WallSignBlock) clear(level, b);
        }
        if (s.foot != null) level.sendParticles(ParticleTypes.POOF, s.foot.getX() + .5, s.foot.getY() + 1.5, s.foot.getZ() + .5, 20, .6, 1, .6, .02);
        v.statues.remove(s);
        VillageMemory.get(level).setDirty();
    }

    // ------------------------------------------------------------------
    // What it's worth
    // ------------------------------------------------------------------

    /**
     * While a hero's statue stands, the village's traders take a fifth off for them, on top of the town's gossip. Called
     * as {@code villager} prices its trades for {@code player} ({@code mixin/StatueDiscountMixin}): vanilla villagers and
     * MCA's people alike, however the trade was opened.
     */
    public static void priced(Villager villager, Player player) {
        try {
            if (!(player instanceof ServerPlayer p) || !(villager.level() instanceof ServerLevel level)) return;
            VillageMemory.Village v = VillageMemory.near(level, villager.blockPosition());
            Statue s = standing(v, p.getUUID());
            if (s == null) return;
            for (MerchantOffer o : villager.getOffers()) o.addToSpecialPriceDiff(-discount(o));
            if (s.told.add(p.getUUID())) {
                p.sendSystemMessage(Component.literal(v.name + "'s traders take a fifth off for the hero on the plinth.").withStyle(ChatFormatting.GOLD));
                VillageMemory.get(level).setDirty();
            }
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.warn("A statue's discount failed", broken);
        }
    }

    /** How many fewer of the first cost a statue's hero pays for {@code offer}. */
    public static int discount(MerchantOffer offer) {
        return Math.max(1, Math.round(offer.getBaseCostA().getCount() * DISCOUNT));
    }

    /** The statues of {@code v}, for the memory command. */
    static List<String> describe(VillageMemory.Village v) {
        List<String> out = new ArrayList<>();
        for (Statue s : v.statues)
            out.add("  Statue of " + s.name + (s.raised() ? " at " + s.foot.toShortString() : " (owed: the mayor unveils it)")
                    + ", " + saves(v, s.hero).size() + " save(s)" + (s.power == null ? "" : ", " + s.power));
        return out;
    }
}
