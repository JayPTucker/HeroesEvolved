package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.mojang.authlib.GameProfile;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Bringing builds from an old world into this one (docs/falling-builds.md; the user, January 1, 2027: "if they want to import builds that fall,
 * they can. We should have an option in the admin menu to import builds that way"). The console's row and {@code /heroesevolved builds import}:
 * look through an old world's folder ({@link OldWorld}) for what was marked in it and for the homes people woke in ({@link OldHomes}), and bring
 * any of them. Each is read from the old world's files, and is one of this world's {@link Builds} from then on: {@link BuildFalls} brings it down
 * for whoever it belongs to once they are on their feet. Reading is done off the server's thread; the old world is never changed.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BuildImport {
    /** The console's row. */
    public static final String ROW = "builds_import";
    /** How many worlds, and builds of one, have a button each. */
    private static final int WORLDS = 8, EACH = 24;

    /** A build there is to bring. */
    record Found(String name, ResourceKey<Level> dimension, BlockPos min, BlockPos max, Map<UUID, String> owners, boolean marked) {
        String line() { return name + " (" + (owners.isEmpty() ? "everyone's" : String.join(", ", owners.values())) + "; " + BuildMarking.size(min, max) + (marked ? "" : ", found round a bed") + ")"; }
    }

    private static @Nullable String looking;
    /** The world that was looked through last, and what there is in it. */
    private static @Nullable String looked;
    private static List<Found> found = List.of();
    /** On their way from an old world's files, by name. */
    private static final Set<String> COMING = new LinkedHashSet<>();
    private static final List<String> FAILED = new ArrayList<>();
    private static List<OldWorld> worlds = List.of();
    private static long listed;

    private BuildImport() {}

    private static List<OldWorld> worlds(MinecraftServer server) {
        if (listed == 0 || Util.getMillis() - listed > 5_000) { worlds = OldWorld.all(server); listed = Util.getMillis(); }
        return worlds;
    }

    static List<String> names(MinecraftServer server) { return worlds(server).stream().map(w -> w.name).toList(); }
    static @Nullable String looked() { return looked; }
    static List<Found> found() { return found; }
    public static boolean busy() { return looking != null || !COMING.isEmpty(); }

    /** What was found and isn't here yet. */
    private static List<Found> left(MinecraftServer server) {
        return found.stream().filter(f -> !COMING.contains(f.name) && !(Builds.get(server).get(f.name) instanceof Builds.Build b && b.from.equals(looked))).toList();
    }

    // ------------------------------------------------------------------
    // The console's row
    // ------------------------------------------------------------------

    /** Whether there is anything to bring. */
    public static boolean some(MinecraftServer server) { return !left(server).isEmpty(); }

    /** The row's buttons: a look in each old world, and then all and each of what was found. {@link #press} goes by the same list. */
    public static List<String> buttons(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        for (OldWorld w : first(worlds(server), WORLDS)) out.add("Look in \"" + w.name + "\"");
        List<Found> left = left(server);
        if (!left.isEmpty()) out.add("Bring all " + left.size() + " found");
        for (Found f : first(left, EACH)) out.add("Bring " + f.name + (f.owners.isEmpty() ? "" : " (" + String.join(", ", f.owners.values()) + ")"));
        return out;
    }

    public static String press(MinecraftServer server, int button) {
        List<OldWorld> worlds = first(worlds(server), WORLDS);
        if (button < worlds.size()) return look(server, worlds.get(button).name, said -> {});
        List<Found> left = left(server);
        int at = button - worlds.size() - 1;
        if (at < 0) return all(server, said -> {});
        return at < left.size() ? bring(server, left.get(at), null, said -> {}) : "That isn't there any more.";
    }

    private static <T> List<T> first(List<T> of, int n) { return of.subList(0, Math.min(n, of.size())); }

    public static String status(MinecraftServer server) {
        StringBuilder s = new StringBuilder();
        List<OldWorld> worlds = worlds(server);
        if (worlds.isEmpty()) return "No old world is here to read. Put its folder beside this world's (in singleplayer that is the saves folder, where your other worlds are already; on a server, the server's own folder), or in "
                + OldWorld.SHELF + " in the game's folder. It is only read, never changed.";
        SimpleDateFormat day = new SimpleDateFormat("yyyy-MM-dd");
        s.append("Old worlds here: ").append(first(worlds, WORLDS).stream().map(w -> w.name + " (last played " + day.format(new Date(OldWorld.played(w.folder))) + ")").collect(Collectors.joining(", "))).append(". ");
        if (looking != null) s.append("Looking through ").append(looking).append(" now. ");
        else if (looked != null && found.isEmpty()) s.append("Nothing was marked in ").append(looked).append(", and nobody has a bed in it. ");
        else if (looked != null) {
            List<Found> left = left(server);
            s.append(left.isEmpty() ? "Everything found in " + looked + " is here or on its way. " : "In " + looked + ": " + left.stream().map(Found::line).collect(Collectors.joining(", ")) + ". ");
        } else s.append("Look in one: what was marked in it is found, and the homes round people's beds. ");
        if (!COMING.isEmpty()) s.append("Reading ").append(String.join(", ", COMING)).append(". ");
        if (!FAILED.isEmpty()) s.append("Couldn't be read: ").append(String.join(", ", FAILED)).append(". ");
        List<Builds.Build> here = Builds.get(server).all().stream().filter(Builds.Build::imported).toList();
        if (!here.isEmpty()) s.append("Brought so far: ").append(here.stream().map(b -> b.name + (b.fell() ? " (down)" : b.owners().isEmpty() ? " (nobody's, so it waits: /heroesevolved builds share)" : " (still to fall)")).collect(Collectors.joining(", "))).append(". ");
        return s.append("Each falls once, out of the sky near whoever it belongs to, a minute or so after they are on their feet in the new world or after you bring it. Half of what is in its chests is ash. The old world is only read, never changed.").toString();
    }

    // ------------------------------------------------------------------
    // Looking, and bringing
    // ------------------------------------------------------------------

    /** Looks through the old world called {@code name}; {@code told} hears what was found. */
    static String look(MinecraftServer server, String name, Consumer<String> told) {
        if (looking != null) return "Still looking through " + looking + ".";
        OldWorld world = OldWorld.named(server, name);
        if (world == null) return none(server, name);
        looking = name;
        FAILED.clear();
        CompletableFuture.supplyAsync(() -> { try (world) { return look(world); } }, BuildWork.AWAY).whenCompleteAsync((seen, broken) -> {
            looking = null;
            if (broken != null) { HeroesEvolved.LOGGER.error("Couldn't look through the old world {}", name, broken); told.accept(name + " couldn't be read: see the server's log."); return; }
            looked = name;
            found = named(server, seen);
            String said = found.isEmpty() ? "Nothing was marked in " + name + ", and nobody has a bed in it. To bring something from it anyway, give its corners: /heroesevolved builds import \"" + name + "\" box ..."
                    : "In " + name + ": " + found.stream().map(Found::line).collect(Collectors.joining(", ")) + ".";
            HeroesEvolved.LOGGER.info("[Builds] {}", said);
            told.accept(said);
        }, server);
        return "Looking through " + name + ". A big world takes some seconds.";
    }

    /** What was marked in {@code world}, then the homes nobody marked; those have no name yet. */
    private static List<Found> look(OldWorld world) {
        List<Found> out = new ArrayList<>();
        for (Builds.Build b : world.marked()) out.add(new Found(b.name, b.dimension, b.min, b.max, new LinkedHashMap<>(b.owners), true));
        for (OldHomes.Home h : OldHomes.find(world)) {
            Map<UUID, String> owners = new LinkedHashMap<>();
            for (UUID id : h.owners()) owners.put(id, "");
            out.add(new Found("", h.dimension(), h.min(), h.max(), owners, false));
        }
        return out;
    }

    /** The same with everybody's names, and a name for each home that no other build has. */
    private static List<Found> named(MinecraftServer server, List<Found> seen) {
        Map<UUID, String> known = new LinkedHashMap<>();
        for (Found f : seen) f.owners.forEach((id, who) -> { if (!who.isEmpty()) known.put(id, who); });
        Set<String> taken = new LinkedHashSet<>();
        for (Found f : seen) if (f.marked) taken.add(f.name);
        List<Found> out = new ArrayList<>();
        for (Found f : seen) {
            f.owners.replaceAll((id, who) -> !who.isEmpty() ? who : known.getOrDefault(id, who(server, id)));
            if (f.marked) { out.add(f); continue; }
            String first = f.owners.values().iterator().next(), base = Builds.name(first.replace(' ', '_') + "_home"), name = base == null ? base = "home" : base;
            for (int n = 2; !taken.add(name); n++) name = base + "_" + n;
            out.add(new Found(name, f.dimension, f.min, f.max, f.owners, false));
        }
        return List.copyOf(out);
    }

    private static String who(MinecraftServer server, UUID id) {
        if (server.getPlayerList().getPlayer(id) != null) return server.getPlayerList().getPlayer(id).getGameProfile().getName();
        String name = server.getProfileCache() == null ? null : server.getProfileCache().get(id).map(GameProfile::getName).orElse(null);
        return name != null ? name : "player_" + id.toString().substring(0, 8);
    }

    static String all(MinecraftServer server, Consumer<String> told) {
        List<Found> left = left(server);
        if (left.isEmpty()) return looked == null ? "Look in an old world first." : "Everything found in " + looked + " is here or on its way.";
        for (Found f : left) bring(server, f, null, told);
        return "Bringing " + left.size() + " from " + looked + ": " + left.stream().map(Found::name).collect(Collectors.joining(", ")) + ". A big one takes some seconds to read.";
    }

    static String bring(MinecraftServer server, String world, String name, @Nullable Collection<GameProfile> owners, Consumer<String> told) {
        if (!world.equals(looked)) return "Look in " + world + " first: /heroesevolved builds import \"" + world + "\"";
        Found f = found.stream().filter(x -> x.name.equalsIgnoreCase(name)).findFirst().orElse(null);
        return f == null ? "There is no " + name + " in " + world + "." : bring(server, f, owners, told);
    }

    private static String bring(MinecraftServer server, Found f, @Nullable Collection<GameProfile> owners, Consumer<String> told) {
        OldWorld world = looked == null ? null : OldWorld.named(server, looked);
        if (world == null) return "That old world isn't there any more.";
        Map<UUID, String> whose = new LinkedHashMap<>(f.owners);
        if (owners != null) { whose.clear(); for (GameProfile o : owners) whose.put(o.getId(), o.getName()); }
        return bring(server, world, new Found(f.name, f.dimension, f.min, f.max, whose, f.marked), told);
    }

    /** What stands in a box of the old world {@code name}, marked or not. */
    static String box(MinecraftServer server, String name, ResourceKey<Level> dimension, BlockPos a, BlockPos b, String build, @Nullable Collection<GameProfile> owners, Consumer<String> told) {
        OldWorld world = OldWorld.named(server, name);
        if (world == null) return none(server, name);
        String called = Builds.name(build);
        if (called == null) return "A build's name can be letters, digits, - and _ only.";
        BlockPos min = BlockPos.min(a, b), max = BlockPos.max(a, b);
        if (!BuildMarking.fits(min, max)) return "That box is " + BuildMarking.size(min, max) + ": too much to count, let alone copy.";
        Map<UUID, String> whose = new LinkedHashMap<>();
        if (owners != null) for (GameProfile o : owners) whose.put(o.getId(), o.getName());
        return bring(server, world, new Found(called, dimension, min, max, whose, true), told);
    }

    private static String bring(MinecraftServer server, OldWorld world, Found f, Consumer<String> told) {
        Builds builds = Builds.get(server);
        if (COMING.contains(f.name)) return f.name + " is on its way already.";
        // (One of this world's own, or another old world's, keeps its name.)
        String name = f.name;
        for (int n = 2; builds.get(name) instanceof Builds.Build had && !had.from.equals(world.name); n++) name = f.name + "_" + n;
        Builds.Build b = new Builds.Build(name, f.dimension, f.min, f.max);
        b.owners.putAll(f.owners);
        b.from = world.name;
        // One that has come down already stays down: this only reads it again.
        if (builds.get(name) instanceof Builds.Build was) { b.fell = was.fell; b.at = was.at; }
        COMING.add(f.name);
        FAILED.remove(f.name);
        NewWorldGen.Rules rules = NewWorldGen.rules();
        CompletableFuture.supplyAsync(() -> { try (world) { return world.box(f.dimension, f.min, f.max); } }, BuildWork.AWAY)
                .thenApplyAsync(OldWorld.Box::clean, server)
                .thenApplyAsync(box -> {
                    BuildCopy copy = box.finish();
                    // (Its land wasn't brought along with its marks, or nothing is left of it: the copy kept as it stood then.)
                    if (copy.blocks() == 0 && f.marked && world.kept(f.name) instanceof BuildCopy kept) copy = kept;
                    Salvage.count(copy, rules);
                    return copy;
                }, BuildWork.AWAY)
                .whenCompleteAsync((copy, broken) -> {
                    COMING.remove(f.name);
                    if (broken != null) HeroesEvolved.LOGGER.error("Couldn't bring the build {} from {}", f.name, world.name, broken);
                    if (broken != null || copy.blocks() == 0) {
                        FAILED.add(f.name);
                        told.accept(broken != null ? f.name + " couldn't be read: see the server's log." : "There is nothing but ground there in " + world.name + ": " + f.name + " wasn't brought.");
                        return;
                    }
                    BuildKeeper.keep(server, b, copy, "imported");
                    builds.put(b);
                    String said = "Brought " + b.name + " from " + world.name + " for " + (b.owners.isEmpty() ? "nobody yet, so it won't fall (/heroesevolved builds share " + b.name + " <player>)" : String.join(", ", b.owners.values())) + ": "
                            + BuildMarking.size(b.min, b.max) + ", " + Salvage.count(copy, rules).words() + (b.fell ? " It has come down here already: /heroesevolved builds again " + b.name + " lets it come once more." : "");
                    HeroesEvolved.LOGGER.info("[Builds] {}", said);
                    told.accept(said);
                }, server);
        return "Reading " + f.name + ", " + BuildMarking.size(f.min, f.max) + ", from " + world.name + ".";
    }

    private static String none(MinecraftServer server, String name) {
        List<String> names = names(server);
        return "There is no old world called " + name + " here." + (names.isEmpty() ? " " + status(server) : " There is: " + String.join(", ", names) + ".");
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { looking = looked = null; found = List.of(); COMING.clear(); FAILED.clear(); worlds = List.of(); listed = 0; }

    /** Tests: an old world is looked for anew, and nothing has been found. */
    static void forget() { looked = null; found = List.of(); listed = 0; }
}
