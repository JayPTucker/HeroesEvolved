package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.newworld.LandFirst;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The dungeons for admins: what {@link DungeonCommands} and the console's Dungeons row both run (docs/admin-menu.md). */
public final class DungeonAdmin {
    /** The console row's buttons, in order ({@code admin/AdminEvents}). */
    public static final String[] STARTS = {"Go to the freighter", "Build it here", "Win this room", "Start it again", "Unseal and forget it", "Strider", "Hauler", "Gifted Strider", "See her chart", "Give its book",
            "Go to the lighthouse", "Build the lighthouse here", "Win the lighthouse's room", "Start the lighthouse again", "Unseal and forget the lighthouse", "Turn its next mirror",
            "Go to the tunnel", "Build the tunnel here", "Win the tunnel's room", "Start the tunnel again", "Unseal and forget the tunnel"};
    /** Where the lighthouse's begin, and the tunnel's. */
    private static final int LIGHTHOUSE = 10, TUNNEL = 16;
    private DungeonAdmin() {}

    /** Each dungeon's line. */
    public static String status(MinecraftServer server) {
        StringBuilder out = new StringBuilder();
        for (Dungeon plan : Dungeons.ALL) {
            DungeonData.Site site = DungeonData.get(server).sites.get(plan.name());
            Run run = Dungeons.run(plan.name());
            if (!out.isEmpty()) out.append(' ');
            out.append(plan.name()).append(": ");
            if (site == null) { out.append("no place chosen yet (one is, once someone is in its world)."); continue; }
            out.append("at ").append(site.origin.toShortString());
            if (run == null) { out.append(", not built yet (it is when someone comes near)."); continue; }
            if (run.cleared()) out.append(", cleared ").append(site.clears).append(" time(s); it wakes again three days after");
            else out.append(", room ").append(site.open + 1).append(" of ").append(plan.rooms().size()).append(" (").append(plan.rooms().get(site.open).id()).append(")");
            if (run.fight() != null) out.append(": ").append(run.fight().describe());
            List<ServerPlayer> inside = run.inside();
            out.append("; ").append(inside.size()).append(" inside.");
        }
        return out.toString();
    }
    /** Whether anyone is being fought in any of them. */
    public static boolean fighting() { for (Dungeon d : Dungeons.ALL) { Run r = Dungeons.run(d.name()); if (r != null && r.fight() != null) return true; } return false; }

    /** Takes {@code p} to its door, choosing its place and building it first if need be, once the land under it is made. */
    public static String go(ServerPlayer p, Dungeon plan) {
        ServerLevel level = p.getServer().getLevel(plan.dimension());
        if (level == null) return "This server has no new world.";
        AABB ground = place(p, plan);
        if (ground == null) return NOWHERE;
        return LandFirst.go(p, level, BlockPos.containing(ground.getMinPosition()), BlockPos.containing(ground.getMaxPosition()), () -> goNow(p, plan));
    }
    private static final String NOWHERE = "No flat, dry ground wide enough was found near here; move and try again, or build it where you stand.";

    /** What it takes up, its place chosen now if it has none; null if there is none for it near {@code p}. */
    private static @Nullable AABB place(ServerPlayer p, Dungeon plan) {
        ServerLevel level = p.getServer().getLevel(plan.dimension());
        DungeonData data = DungeonData.get(p.getServer());
        DungeonData.Site site = data.sites.get(plan.name());
        if (site == null) {
            BlockPos origin = Dungeons.placeNow(level, plan, p.position());
            if (origin == null) return null;
            data.sites.put(plan.name(), site = new DungeonData.Site(plan.name(), origin));
            data.setDirty();
            Dungeons.sync(p.getServer());
        }
        return Dungeons.ground(plan, site.origin);
    }
    /** For a step that is asked again and again: null once all the land under it is made. */
    public static @Nullable String land(ServerPlayer p, Dungeon plan) {
        AABB ground = place(p, plan);
        return ground == null ? NOWHERE : LandFirst.made(p.getServer().getLevel(plan.dimension()), BlockPos.containing(ground.getMinPosition()), BlockPos.containing(ground.getMaxPosition())) ? null : LandFirst.MAKING;
    }

    /** {@link #go} on land that is made. */
    public static String goNow(ServerPlayer p, Dungeon plan) {
        ServerLevel level = p.getServer().getLevel(plan.dimension());
        if (level == null) return "This server has no new world.";
        Run run = Dungeons.run(plan.name());
        if (run == null) {
            if (place(p, plan) == null) return NOWHERE;
            run = Dungeons.build(level, plan, DungeonData.get(p.getServer()).sites.get(plan.name()).origin);
        }
        Vec3 to = run.world(plan.doorstep().x, plan.doorstep().y, plan.doorstep().z);
        level.getChunk(BlockPos.containing(to));
        p.teleportTo(level, to.x, to.y, to.z, -90, 0);
        return p.getGameProfile().getName() + " is at the door of the " + plan.name() + ".";
    }
    /** Builds it with its door a few steps east of {@code p}. */
    public static String build(ServerPlayer p, Dungeon plan) {
        ServerLevel level = p.serverLevel();
        if (level.dimension() != plan.dimension()) return "It belongs in the new world: go there first (New world row, Visit).";
        Vec3 door = plan.doorstep();
        BlockPos origin = BlockPos.containing(p.getX() + 4 - door.x, p.getY() - door.y, p.getZ() - door.z);
        Dungeons.build(level, plan, origin);
        return "The " + plan.name() + " stands with its door east of " + p.getGameProfile().getName() + ", sealed.";
    }
    /** Wins the room its party is in. */
    public static String open(Dungeon plan) {
        Run run = Dungeons.run(plan.name());
        if (run == null) return "The " + plan.name() + " isn't built.";
        if (run.cleared()) return "Every room of the " + plan.name() + " is already won.";
        String room = plan.rooms().get(run.open()).id();
        run.won();
        return "The room \"" + room + "\" is won; its gate opens.";
    }
    public static String reset(Dungeon plan) {
        Run run = Dungeons.run(plan.name());
        if (run == null) return "The " + plan.name() + " isn't built.";
        Dungeons.reset(run);
        return "The " + plan.name() + " is whole again, from its first room.";
    }
    public static String remove(MinecraftServer server, Dungeon plan) {
        return Dungeons.remove(server, plan.name()) ? "The " + plan.name() + " is unsealed and forgotten. Its blocks stay, and can be broken now; a new one is placed when someone is in its world."
                : "There is no " + plan.name() + " to forget.";
    }
    /** Turns the lowest of the lighthouse's mirrors nobody has turned, so its light goes on down. */
    public static String mirror() {
        Run run = Dungeons.run(Lighthouse.NAME);
        if (run == null) return "The lighthouse isn't built. Go to it, or build it, first.";
        return Lighthouse.turnNext(run) ? "A mirror turns: " + Lighthouse.turned(run) + " of " + LighthouseGeometry.HOUSE.length + "." : "Every mirror is turned, or the room with the next one hasn't been reached.";
    }
    /** Stands {@code p} in front of the Navigator's wall, winning each room still shut on the way to it. */
    public static String chart(ServerPlayer p) {
        Run run = Dungeons.run(Freighter.NAME);
        if (run == null) return "The freighter isn't built. Go to it, or build it, first.";
        List<BlockPos> wall = run.marked(com.jayptucker.heroesevolved.landfalls.Landfalls.WALL);
        if (wall.isEmpty()) return "This freighter has no chart room.";
        while (run.open() < FreighterGeometry.CREW) run.won();
        Vec3 to = Vec3.atBottomCenterOf(wall.getFirst().offset(0, -2, 4));
        run.level.getChunk(wall.getFirst());
        p.teleportTo(run.level, to.x, to.y, to.z, 180, 0);
        Dungeons.rightly(p, to);
        return p.getGameProfile().getName() + " is in front of the Navigator's wall.";
    }
    /** Everyone inside any of them is put outside its door, and the room they were in starts again. */
    public static String sendOut(MinecraftServer server) {
        int out = 0;
        for (Dungeon plan : Dungeons.ALL) {
            Run run = Dungeons.run(plan.name());
            if (run == null) continue;
            Vec3 to = run.world(plan.doorstep().x, plan.doorstep().y, plan.doorstep().z);
            for (ServerPlayer p : run.inside()) { p.teleportTo(run.level, to.x, to.y, to.z, 90, 0); out++; }
            run.startAgain();
        }
        return "Sent " + out + " player(s) out to the door; the room they were in starts again.";
    }

    /** One Endborn four blocks in front of {@code p}, gifted if {@code power} is given. */
    public static String spawn(ServerPlayer p, EndbornEntity.Kind kind, ResourceLocation power, Rarity rarity) {
        ServerLevel level = p.serverLevel();
        EndbornEntity e = ModEntities.ENDBORN.get().create(level);
        if (e == null) return "It couldn't be made.";
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot()).scale(4), at = p.position().add(look);
        BlockPos cell = BlockPos.containing(at);
        double y = level.getBlockState(cell).getCollisionShape(level, cell).isEmpty() ? at.y : level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cell.getX(), cell.getZ());
        e.kind(kind);
        e.moveTo(at.x, y, at.z, p.getYRot() + 180, 0);
        e.setPersistenceRequired();
        level.addFreshEntity(e);
        if (power != null) GiftedMobs.bestow(e, power, rarity, true, Gift.Origin.WILD, null, null);
        return "A " + (power == null ? "" : "gifted ") + (kind == EndbornEntity.Kind.HAULER ? "Hauler" : "Strider") + " steps out in front of " + p.getGameProfile().getName() + ".";
    }

    /** The console row's button {@code variant} ({@link #STARTS}). */
    public static String start(MinecraftServer server, ServerPlayer target, int variant) {
        Dungeon plan = Dungeons.byName(variant < LIGHTHOUSE ? Freighter.NAME : variant < TUNNEL ? Lighthouse.NAME : Tunnel.NAME);
        if (variant >= LIGHTHOUSE) return switch (variant < TUNNEL ? variant - LIGHTHOUSE : variant - TUNNEL) {
            case 2 -> open(plan);
            case 3 -> reset(plan);
            case 4 -> remove(server, plan);
            case 5 -> mirror();
            default -> target == null ? "Select an online player." : variant == LIGHTHOUSE || variant == TUNNEL ? go(target, plan) : build(target, plan);
        };
        return switch (variant) {
            case 2 -> open(plan);
            case 3 -> reset(plan);
            case 4 -> remove(server, plan);
            default -> target == null ? "Select an online player." : switch (variant) {
                case 0 -> go(target, plan);
                case 1 -> build(target, plan);
                case 5 -> spawn(target, EndbornEntity.Kind.STRIDER, null, null);
                case 6 -> spawn(target, EndbornEntity.Kind.HAULER, null, null);
                case 8 -> chart(target);
                case 9 -> com.jayptucker.heroesevolved.landfalls.Landfalls.give(target);
                default -> spawn(target, EndbornEntity.Kind.STRIDER, DungeonData.get(server).lost(target.getRandom()), Rarity.RARE);
            };
        };
    }
}
