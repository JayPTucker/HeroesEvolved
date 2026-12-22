package com.jayptucker.heroesevolved.foretold;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.travel.Party;
import com.jayptucker.heroesevolved.travel.Travellers;
import com.jayptucker.heroesevolved.village.VillageIncidents;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Isaac's paintings (December 2026): a canvas found in a ruin's chest ({@link IsaacLoot}) shows something that will happen
 * in a day or two, at a place in view of where it was found ({@link Painting}). It does happen: on its day (or the first
 * day after, within {@link #LAPSE_DAYS}), in its painted hours, once someone is within {@link #WITNESS} of the place. It
 * waits for a witness; Isaac painted what someone would see.
 * <ul>
 *   <li>{@link Kind#METEOR}: a great meteor at night, on open ground (and then the Company's salvage team).</li>
 *   <li>{@link Kind#FUGITIVE}: someone running from the Company at dusk, toward a village nearby (travel/Fugitive).</li>
 *   <li>{@link Kind#TROUBLE}: a gift turning on a village nearby, by day (a renegade's siege).</li>
 * </ul>
 * Saved with the overworld. What the player sees: {@code docs/isaacs-paintings.md}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Foretold extends SavedData {
    static final String NAME = HeroesEvolved.MOD_ID + "_foretold";
    public enum Kind { METEOR, FUGITIVE, TROUBLE }
    public enum State { WAITING, HAPPENED, LAPSED }

    /** Someone must be this near the place, in its hours, for it to happen. */
    public static final double WITNESS = 128;
    /** Days after its day that it still waits for a witness. */
    public static final int LAPSE_DAYS = 3;
    /** How far from where it was found it happens, and how far a village may be for a fugitive or a siege. */
    public static final double NEAREST = 50, FURTHEST = 110, VILLAGE = 256;
    /** Never more than this many waiting at once; this many remembered in all. */
    public static final int MOST = 8, KEPT = 32;

    /** One painting's future: what, where (and the village it concerns), its day and hours, where it was found. */
    public record Prophecy(UUID id, Kind kind, BlockPos at, BlockPos bell, long day, int from, int to, BlockPos found, State state) {
        Prophecy with(State s) { return new Prophecy(id, kind, at, bell, day, from, to, found, s); }
        Prophecy when(long d, int f, int t) { return new Prophecy(id, kind, at, bell, d, f, t, found, state); }
    }

    private final List<Prophecy> prophecies = new ArrayList<>();

    public static Foretold get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(Foretold::new, Foretold::load), NAME);
    }

    public static List<Prophecy> all(ServerLevel level) { return List.copyOf(get(level).prophecies); }

    /** The hours it happens in (day time, 0 to 24000): a meteor at night, a fugitive at dusk, trouble by day. */
    static int[] hours(Kind kind) {
        return switch (kind) {
            case METEOR -> new int[] {13_500, 22_500};
            case FUGITIVE -> new int[] {9_000, 13_200};
            case TROUBLE -> new int[] {1_000, 9_000};
        };
    }

    /**
     * Paints what will happen {@code inDays} days from now near {@code found}: of {@code kind}, or (null) whatever suits the
     * place. Remembered, and returned as the painting; empty if nothing can (no open ground in view, or too many waiting).
     */
    public static ItemStack foretell(ServerLevel level, BlockPos found, RandomSource random, Kind kind, int inDays) {
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return ItemStack.EMPTY;
        Foretold data = get(level);
        if (data.prophecies.stream().filter(p -> p.state == State.WAITING).count() >= MOST) return ItemStack.EMPTY;
        VillageMemory.Village village = nearestVillage(level, found);
        if (kind == null) {
            double roll = random.nextDouble();
            kind = village == null ? Kind.METEOR : roll < .4 ? Kind.METEOR : roll < .7 ? Kind.FUGITIVE : Kind.TROUBLE;
        }
        if (kind != Kind.METEOR && village == null) kind = Kind.METEOR;
        BlockPos at = kind == Kind.TROUBLE ? village.bell() : openGround(level, found, random);
        if (at == null) return ItemStack.EMPTY;
        BlockPos bell = kind == Kind.METEOR ? null : village.bell();
        int[] hours = hours(kind);
        long today = level.getDayTime() / 24_000;
        Prophecy p = new Prophecy(UUID.randomUUID(), kind, at.immutable(), bell, today + Math.max(0, inDays), hours[0], hours[1],
                found.immutable(), State.WAITING);
        String what = switch (kind) {
            case METEOR -> "A great fire falling out of the night sky.";
            case FUGITIVE -> "Someone running at dusk, and men in dark suits behind them.";
            case TROUBLE -> "Smoke over " + village.name() + ", and a red ring on the ground.";
        };
        ItemStack painting = Painting.make(level, p, what);
        if (painting.isEmpty()) return ItemStack.EMPTY;
        data.prophecies.add(p);
        while (data.prophecies.size() > KEPT) {
            Prophecy old = data.prophecies.stream().filter(q -> q.state != State.WAITING).findFirst().orElse(data.prophecies.getFirst());
            data.prophecies.remove(old);
        }
        data.setDirty();
        HeroesEvolved.LOGGER.info("Isaac painted {} at {} for day {}", kind, at, p.day);
        return painting;
    }

    /** The nearest village to {@code at} within {@link #VILLAGE}, or null. */
    static VillageMemory.Village nearestVillage(ServerLevel level, BlockPos at) {
        VillageMemory.Village best = null;
        for (VillageMemory.Village v : VillageMemory.all(level))
            if (v.bell().distSqr(at) <= VILLAGE * VILLAGE && (best == null || v.bell().distSqr(at) < best.bell().distSqr(at))) best = v;
        return best;
    }

    /**
     * Open ground in view of {@code found}: {@link #NEAREST} to {@link #FURTHEST} blocks off, loaded, dry, and no village on
     * it. Null if none of a dozen tries is.
     */
    static BlockPos openGround(ServerLevel level, BlockPos found, RandomSource random) {
        for (int tries = 0; tries < 12; tries++) {
            double a = random.nextDouble() * Math.PI * 2, d = NEAREST + random.nextDouble() * (FURTHEST - NEAREST);
            int x = found.getX() + (int) Math.round(Math.cos(a) * d), z = found.getZ() + (int) Math.round(Math.sin(a) * d);
            BlockPos column = new BlockPos(x, found.getY(), z);
            if (!level.hasChunkAt(column)) continue;
            BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (!level.getFluidState(top.below()).isEmpty() || !level.getFluidState(top).isEmpty() || Villages.hasBell(level, top)) continue;
            return top;
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Coming true
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % 20 != 7) return;
        Foretold data = level.getDataStorage().get(new Factory<>(Foretold::new, Foretold::load), NAME);
        if (data == null || data.prophecies.isEmpty()) return;
        long day = level.getDayTime() / 24_000, time = level.getDayTime() % 24_000;
        for (Prophecy p : List.copyOf(data.prophecies)) {
            if (p.state != State.WAITING) continue;
            if (day > p.day + LAPSE_DAYS) { data.set(p, State.LAPSED); continue; }
            if (day < p.day || time < p.from || time > p.to || !may(level, p.kind) || !witnessed(level, p)) continue;
            happen(level, p);
            data.set(p, State.HAPPENED);
        }
    }

    /** Whether what a painting shows may happen: paintings, and the event in it, are switched on. Off, it waits, then lapses. */
    static boolean may(ServerLevel level, Kind kind) {
        if (!com.jayptucker.heroesevolved.events.WorldEvent.PAINTINGS.on(level)) return false;
        return switch (kind) {
            case METEOR -> com.jayptucker.heroesevolved.events.WorldEvent.STARFALL.on(level);
            case FUGITIVE -> com.jayptucker.heroesevolved.events.WorldEvent.TRAVELLERS.on(level) && com.jayptucker.heroesevolved.events.WorldEvent.COMPANY.on(level);
            case TROUBLE -> com.jayptucker.heroesevolved.events.WorldEvent.AWAKENING.on(level);
        };
    }

    private void set(Prophecy p, State s) {
        int i = prophecies.indexOf(p);
        if (i >= 0) prophecies.set(i, p.with(s));
        setDirty();
    }

    /** Whether someone at the keys ({@code events/Afk}) is near enough to see it (and the place is loaded and ticking). */
    static boolean witnessed(ServerLevel level, Prophecy p) {
        if (!level.isPositionEntityTicking(p.at)) return false;
        for (ServerPlayer pl : level.players())
            if (!pl.isSpectator() && com.jayptucker.heroesevolved.events.Afk.here(pl) && pl.position().distanceToSqr(Vec3.atCenterOf(p.at)) <= WITNESS * WITNESS) return true;
        return false;
    }

    /** It happens, as painted. Whoever carries the painting knows it. */
    static void happen(ServerLevel level, Prophecy p) {
        Vec3 at = Vec3.atBottomCenterOf(p.at);
        switch (p.kind) {
            case METEOR -> {
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.at.getX(), p.at.getZ());
                Meteors.greatAt(level, new Vec3(at.x, y, at.z), HeroesEvolvedConfig.COMMON.meteorGreatTicks.get());
            }
            case FUGITIVE -> {
                if (p.bell != null) Travellers.start(level, Party.Kind.FUGITIVE, at, p.bell);
            }
            case TROUBLE -> {
                if (p.bell != null) VillageIncidents.requestAt(level, p.bell, VillageIncidents.Kind.RENEGADE);
            }
        }
        Component line = Component.literal(switch (p.kind) {
            case METEOR -> "The sky looks exactly like the painting. Look up.";
            case FUGITIVE -> "The light is just as Isaac painted it. Someone is coming down the road.";
            case TROUBLE -> "Isaac's painting: it's happening, the way he saw it.";
        }).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC);
        for (ServerPlayer pl : level.players()) if (carries(pl, p.id)) pl.sendSystemMessage(line);
        HeroesEvolved.LOGGER.info("Isaac's painting came true: {} at {}", p.kind, p.at);
    }

    /** Whether {@code p} has the painting of {@code id} on them. */
    static boolean carries(ServerPlayer p, UUID id) {
        String s = id.toString();
        for (ItemStack stack : p.getInventory().items) if (s.equals(Painting.id(stack))) return true;
        return s.equals(Painting.id(p.getOffhandItem()));
    }

    /** Makes {@code id} due now: today, in the hours it is (tests, previews, admin). */
    public static void hurry(ServerLevel level, UUID id) {
        Foretold data = get(level);
        long day = level.getDayTime() / 24_000;
        int time = (int) (level.getDayTime() % 24_000);
        data.prophecies.replaceAll(p -> p.id.equals(id) ? p.when(day, Math.max(0, time - 40), time + 2400) : p);
        data.setDirty();
    }

    /** The one with {@code id}, or null. */
    public static Prophecy of(ServerLevel level, UUID id) {
        for (Prophecy p : get(level).prophecies) if (p.id.equals(id)) return p;
        return null;
    }

    /** Forgets {@code id} (tests: the list is shared by every test running). */
    public static void forget(ServerLevel level, UUID id) {
        Foretold data = get(level);
        if (data.prophecies.removeIf(p -> p.id.equals(id))) data.setDirty();
    }

    /** Forgets every one (admin). Returns how many were waiting. */
    public static int clear(ServerLevel level) {
        Foretold data = get(level);
        int n = (int) data.prophecies.stream().filter(p -> p.state == State.WAITING).count();
        data.prophecies.clear();
        data.setDirty();
        return n;
    }

    // ------------------------------------------------------------------
    // Saving
    // ------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Prophecy p : prophecies) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", p.id);
            t.putString("kind", p.kind.name());
            t.putLong("at", p.at.asLong());
            if (p.bell != null) t.putLong("bell", p.bell.asLong());
            t.putLong("day", p.day);
            t.putInt("from", p.from);
            t.putInt("to", p.to);
            t.putLong("found", p.found.asLong());
            t.putString("state", p.state.name());
            list.add(t);
        }
        tag.put("prophecies", list);
        return tag;
    }

    static Foretold load(CompoundTag tag, HolderLookup.Provider registries) {
        Foretold data = new Foretold();
        for (Tag raw : tag.getList("prophecies", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            try {
                data.prophecies.add(new Prophecy(t.getUUID("id"), Kind.valueOf(t.getString("kind")), BlockPos.of(t.getLong("at")),
                        t.contains("bell") ? BlockPos.of(t.getLong("bell")) : null, t.getLong("day"), t.getInt("from"), t.getInt("to"),
                        BlockPos.of(t.getLong("found")), State.valueOf(t.getString("state"))));
            } catch (IllegalArgumentException ignored) {
                // A kind or state from a newer version: dropped.
            }
        }
        return data;
    }
}
