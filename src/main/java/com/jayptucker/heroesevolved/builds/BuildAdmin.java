package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.flare.SolarFlare;
import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** What the console's Builds row and {@code /heroesevolved builds} do, in lines to say back (docs/falling-builds.md). */
public final class BuildAdmin {
    private BuildAdmin() {}

    /** The console's row in a few words. */
    public static String status(MinecraftServer server) {
        Collection<Builds.Build> all = Builds.get(server).all();
        if (all.isEmpty()) return "No builds are marked.";
        long down = all.stream().filter(Builds.Build::fell).count(), nobody = all.stream().filter(b -> b.owners().isEmpty()).count();
        String doing = BuildKeeper.doing();
        StringBuilder s = new StringBuilder().append(all.size()).append(" marked, ").append(down).append(" down in the new world, ").append(nobody).append(" everyone's (seen, never falls)")
                .append(doing.isEmpty() ? "" : "; " + doing).append(BuildFalls.falling() > 0 ? "; " + BuildFalls.falling() + " coming down now" : "").append(".");
        for (Builds.Build b : all) s.append(" ").append(b.line()).append(".");
        return s.toString();
    }

    public static List<String> list(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        for (Builds.Build b : Builds.get(server).all()) out.add(b.line());
        if (out.isEmpty()) out.add("No builds are marked. Start with /heroesevolved builds mark, or bring them from an old world with /heroesevolved builds import.");
        return out;
    }

    /** Saves the box {@code p} has marked as {@code raw}, for {@code owner} (null: whoever it was for already, or everyone if it is new). */
    static String save(ServerPlayer p, String raw, @Nullable Collection<GameProfile> owners, boolean everyone) {
        String name = Builds.name(raw);
        if (name == null) return "A build's name can be letters, digits, - and _ only.";
        BuildMarking.Marks m = BuildMarking.marks(p);
        String wrong = BuildMarking.wrong(m);
        if (wrong != null) return wrong;
        ServerLevel level = p.getServer().getLevel(m.in);
        if (level == null) return "That box is in a world that isn't there any more.";
        Builds builds = Builds.get(p.getServer());
        Builds.Build was = builds.get(name), b = new Builds.Build(name, m.in, BuildMarking.min(m), BuildMarking.max(m));
        if (owners != null) for (GameProfile o : owners) b.owners.put(o.getId(), o.getName());
        else if (was != null && !everyone) b.owners.putAll(was.owners);
        // One a player already has come down stays down.
        if (was != null) { b.fell = was.fell; b.at = was.at; }
        String why = "marked by " + p.getGameProfile().getName();
        if (BuildMarking.small(b.min, b.max)) {
            BuildCopy copy = BuildCopy.take(level, b.min, b.max);
            if (copy.blocks() == 0) return nothing(name, was);
            BuildKeeper.keep(p.getServer(), b, copy, why);
            return saved(p.getServer(), b);
        }
        // (A great one is read over the next seconds, and only then is it a build.)
        BuildKeeper.copy(b, why, came -> BuildMarking.say(p, switch (came) {
            case KEPT -> saved(p.getServer(), b);
            case NOTHING -> nothing(name, builds.get(name));
            case BROKEN -> name + " wasn't saved: its ground never loaded, or it was marked again meanwhile. Save it once more.";
        }));
        return "Copying " + name + ", " + BuildMarking.size(b.min, b.max) + ". It goes on a little at a time, wherever you go: you're told when it is saved.";
    }

    private static String nothing(String name, @Nullable Builds.Build was) { return "There is nothing but ground in that box" + (was == null ? "." : "; " + name + " is as it was."); }

    /** {@code b}, just copied, is one of the builds from now on; what an admin is told of it. */
    private static String saved(MinecraftServer server, Builds.Build b) {
        Builds builds = Builds.get(server);
        builds.put(b);
        BlockPos min = b.min, max = b.max;
        StringBuilder over = new StringBuilder();
        for (Builds.Build o : builds.all()) if (o != b && o.dimension.equals(b.dimension) && BoundingBox.fromCorners(o.min, o.max).intersects(BoundingBox.fromCorners(min, max))) over.append(over.isEmpty() ? "" : ", ").append(o.name);
        return "Saved " + b.name + " for " + (b.owners.isEmpty() ? "everyone (it is seen in space, and never falls)" : String.join(", ", b.owners.values())) + ": "
                + BuildMarking.size(min, max) + ", " + Salvage.count(BuildKeeper.get(server, b.name), NewWorldGen.rules()).words()
                + " It is copied again whenever anyone goes to the End."
                + (over.isEmpty() ? "" : " It overlaps " + over + ": what is in both boxes, chests too, comes down twice.");
    }

    static String share(MinecraftServer server, String name, Collection<GameProfile> who, boolean add) {
        Builds.Build b = Builds.get(server).get(name);
        if (b == null) return none(name);
        for (GameProfile o : who) if (add) b.owners.put(o.getId(), o.getName()); else b.owners.remove(o.getId());
        Builds.get(server).setDirty();
        return b.line() + (b.owners.size() > 1 ? ". It comes down once, for whichever of them is in the new world first." : ".");
    }

    public static String refreshAll(MinecraftServer server) { return refresh(server, null); }

    static String refresh(MinecraftServer server, @Nullable String name) {
        if (name == null) { int n = BuildKeeper.copyAll(server, "copied by an admin"); return n == 0 ? "No builds are marked in this world." : "Copying " + n + " build(s) as they stand now."; }
        Builds.Build b = Builds.get(server).get(name);
        if (b == null) return none(name);
        if (b.imported()) return elsewhere(b) + " To read it again, remove it and import it once more.";
        BuildKeeper.copy(b, "copied by an admin");
        return "Copying " + b.name + " as it stands now.";
    }

    static String remove(MinecraftServer server, String name) {
        Builds.Build b = Builds.get(server).get(name);
        if (b == null) return none(name);
        Builds.get(server).remove(name);
        BuildKeeper.forget(server, b.name);
        return "Forgot " + b.name + " and its copies. What stands in the world is untouched.";
    }

    static String show(ServerPlayer p, String name) {
        Builds.Build b = Builds.get(p.getServer()).get(name);
        if (b == null) return none(name);
        if (b.imported()) return b.line() + ". " + elsewhere(b);
        BuildMarking.Marks m = BuildMarking.marks(p);
        if (m == null || !m.on) BuildMarking.toggle(p);
        BuildMarking.show(p, b);
        return b.line() + ". Its box is your marked box now" + (p.level().dimension().equals(b.dimension) ? "" : " (it is in " + b.dimension.location() + ")")
                + ": move a corner and save it again to change it, and mark to stop.";
    }

    static String visit(ServerPlayer p, String name) {
        Builds.Build b = Builds.get(p.getServer()).get(name);
        if (b != null && b.imported()) return b.line() + ". " + elsewhere(b);
        ServerLevel level = b == null ? null : p.getServer().getLevel(b.dimension);
        if (level == null) return none(name);
        p.teleportTo(level, b.middle().getX() + .5, b.max.getY() + 1.5, b.middle().getZ() + .5, p.getYRot(), 60);
        return b.line() + ".";
    }

    /** The console and the command: {@code name} (or the first of theirs, or any) comes down not far from {@code p}, as a test. */
    public static String drop(ServerPlayer p, @Nullable String name) {
        Builds builds = Builds.get(p.getServer());
        Builds.Build b = name != null ? builds.get(name) : builds.all().stream().min(java.util.Comparator.comparingInt(x -> x.owned(p.getUUID()) ? 0 : 1)).orElse(null);
        if (b == null) return name == null ? "No builds are marked." : none(name);
        if (b.copied() == 0) return "There is no copy of " + b.name + " yet. Save it again.";
        BuildFalls.drop(p, b);
        return b.name + " is coming down near " + p.getGameProfile().getName() + " (a test: it leaves a real crater and a real wreck, and doesn't count as having come down).";
    }

    /** {@code p} floats in space for a few seconds, with everyone's builds round them. */
    public static String space(ServerPlayer p) { return SolarFlare.replay(p); }

    /** {@code name}, which has come down, may come again. */
    static String again(MinecraftServer server, String name) {
        Builds.Build b = Builds.get(server).get(name);
        if (b == null) return none(name);
        if (!b.fell) return b.name + " hasn't come down yet.";
        Builds.get(server).fell(b, null);
        return b.name + " will come down again for whoever it belongs to. The wreck already there stays.";
    }

    private static String elsewhere(Builds.Build b) { return "It stands in " + b.from + ", not in this world."; }

    private static String none(String name) { return "There is no build called " + name + "."; }
}
