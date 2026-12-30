package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.WorkPayload;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Everything assemblers have standing. The one rule is here: put a piece down touching another, and they lock, and become a machine
 * ({@link #put}). A third doubles it. Hit one and it goes off ({@link #hand}); sneak and hit it, and it all comes apart and flies home.
 */
public final class Works {
    private static final List<Work> ALL = new ArrayList<>();

    private Works() {}

    public static List<Work> all() { return List.copyOf(ALL); }
    /** Theirs, the oldest first. */
    public static List<Work> of(ServerPlayer p) { return ALL.stream().filter(w -> w.owner == p && !w.gone).toList(); }
    public static List<Work> machines(ServerPlayer p) { return of(p).stream().filter(Work::machine).toList(); }
    /** The plate by itself that one of these blocks belongs to. */
    static @Nullable Work plateAt(ServerPlayer p, BlockPos pos) { for (Work w : ALL) if (!w.gone && w.owner == p && w.cells.contains(pos)) return w; return null; }

    /** The first of theirs along the way they're looking. */
    static @Nullable Work aimed(ServerPlayer p, double range, Predicate<Work> which) {
        Vec3 eye = p.getEyePosition(), end = com.jayptucker.heroesevolved.combat.StyleHits.reach(p, eye, p.getLookAngle(), range).add(p.getLookAngle().scale(.1));
        Work best = null;
        double nearest = 1e9;
        for (Work w : ALL) {
            if (w.gone || w.owner != p || w.level != p.level() || !which.test(w)) continue;
            AABB box = w.box().inflate(w.cells.isEmpty() ? .3 : 0);
            double off = box.contains(eye) ? 0 : box.clip(eye, end).map(v -> v.distanceTo(eye)).orElse(1e9);
            if (off < nearest) { nearest = off; best = w; }
        }
        return best;
    }

    // ---- Putting one down
    /** Why it can't go there, said to them; false if it can't. */
    static boolean can(ServerPlayer p, Fit f) {
        if (Matter.of(p) < Math.min(f.costs(), Matter.PIECE)) return AssemblyMoves.refuse(p, "assembly.heroesevolved.no_matter");
        if (ALL.size() >= 240) return AssemblyMoves.refuse(p, "assembly.heroesevolved.too_many");
        ServerLevel level = p.serverLevel();
        if (f.cells().isEmpty() || f.with() != null) {
            BlockPos on = BlockPos.containing(f.at());
            if (WorldMutationPolicy.mayAffect(p, level, on)) return true;
            WorldMutationPolicy.tell(p, level, on);
            return false;
        }
        return Builds.buildable(p, level, f.cells());
    }

    /** It's let go of: down it goes, and if it's touching something, they lock. Null if there's no room for it, or nothing to make it of. */
    static @Nullable Work put(ServerPlayer p, Fit f) {
        if (!can(p, f)) return null;
        Work w = f.with();
        if (w != null && (w.gone || !w.takes(f.kind()))) w = null;
        if (w != null) {
            if (!Matter.take(p, Matter.PIECE)) return null;
            lock(w, f.kind(), Matter.PIECE, f.yaw());
        } else if (f.built()) {
            if (!Matter.take(p, Matter.PIECE)) return null;
            // The bridge it's on is its plate. That stays a bridge.
            w = add(new Work(p, BitKind.PLATE, f.at(), f.yaw(), 0));
            w.borrowed = true;
            lock(w, f.kind(), Matter.PIECE, f.yaw());
        } else if (f.kind() == BitKind.PLATE) {
            w = new Work(p, BitKind.PLATE, f.at(), f.yaw(), 0);
            // Buttressed Corners: it's good for a minute.
            if (AssemblySkills.has(p, AssemblySkills.BUTTRESS)) w.until = w.born + AssemblyGeometry.MACHINE;
            w.cells = List.copyOf(f.cells()); w.flat = f.flat(); w.hung = f.hung(); w.size = f.wide();
            Builds.plate(w);
            add(w);
        } else {
            if (!Matter.take(p, Matter.PIECE)) return null;
            w = add(new Work(p, f.kind(), f.at(), f.yaw(), Matter.PIECE));
            w.hung = f.hung();
        }
        Matter.sync(p, false);
        AssemblyHidden.put(p, w);
        return w;
    }
    /** One that has rolled up against another: it's part of that now. */
    static void join(Work w, Work with) {
        w.gone = true;
        ALL.remove(w);
        for (ServerPlayer v : w.level.players()) send(v, WorkPayload.gone(w.id, false));
        lock(with, w.bits.getFirst(), w.paid, with.cells.isEmpty() ? with.yaw : w.yaw);
    }
    static Work add(Work w) { ALL.add(w); tell(w); return w; }

    /** Clack. */
    static void lock(Work w, BitKind kind, int paid, float yaw) {
        ServerPlayer p = w.owner;
        boolean third = w.machine();
        if (!third) {
            if (!w.cells.isEmpty()) unplate(w);
            if (kind == BitKind.PLATE) w.flat = false;
            w.yaw = yaw; w.home = w.at; w.way = w.facing();
        }
        w.bits.add(kind);
        w.paid += paid;
        w.size = Math.max(1, w.has(BitKind.SPRING) ? w.size : 1);
        w.born = w.now(); w.until = w.born + AssemblyGeometry.MACHINE; w.health = AssemblyGeometry.HEALTH;
        w.guard = false; w.lands = null;
        w.readyAt = w.now() + 8;
        w.phase = 0;
        List<Work> theirs = machines(p);
        if (!third && theirs.size() > AssemblyGeometry.MACHINES) theirs.stream().filter(o -> o != w).min(Comparator.comparingLong(o -> o.born)).ifPresent(o -> apart(o, false));
        AssemblyMoves.sound(p, w.middle(), SoundEvents.COPPER_PLACE, 1.2F, .7F);
        AssemblyMoves.sound(p, w.middle(), SoundEvents.IRON_TRAPDOOR_CLOSE, .8F, 1.5F);
        p.displayClientMessage(Component.translatable(third ? "assembly.heroesevolved.twice" : "assembly.heroesevolved.locked", w.kind().title(), w.kind().does()), true);
        Machines.locked(w);
        AssemblyHidden.locked(p, w);
        tell(w);
    }
    /** A plate that has become part of something isn't blocks any more. Anything over four goes home. */
    private static void unplate(Work w) {
        Builds.cancel(w);
        AssemblyTerrain terrain = AssemblyTerrain.get(w.level);
        int left = 0;
        for (BlockPos c : w.cells) if (terrain.owned(w.level, c, w.owner.getUUID()) && terrain.remove(w.level, c, w.owner.getUUID())) left++;
        w.at = AssemblyGeometry.foot(w.cells);
        w.cells = List.of();
        w.paid = Math.min(left, Matter.PIECE);
        if (left > Matter.PIECE) Matter.returned(w.owner, w.at.add(0, 1, 0), left - Matter.PIECE);
    }

    // ---- Taking one apart
    /** It comes apart, and all of it flies home; {@code broken}, and the piece that was hit is lost. */
    static void apart(Work w, boolean broken) { apart(w, broken, true); }
    static void apart(Work w, boolean broken, boolean show) {
        if (w.gone) return;
        w.gone = true;
        ALL.remove(w);
        Machines.over(w);
        int home = w.paid;
        Vec3 from = w.middle();
        if (!w.cells.isEmpty()) {
            Builds.cancel(w);
            AssemblyTerrain terrain = AssemblyTerrain.get(w.level);
            home = 0;
            for (BlockPos c : w.cells) if (terrain.owned(w.level, c, w.owner.getUUID()) && terrain.remove(w.level, c, w.owner.getUUID())) home++;
        } else if (broken) home -= Matter.PIECE;
        for (ServerPlayer v : w.level.players()) if (v.position().distanceToSqr(w.at) < 256 * 256) send(v, WorkPayload.gone(w.id, broken));
        if (home > 0 && show && !w.owner.isRemoved()) Matter.returned(w.owner, from, home);
        else if (home > 0) Matter.give(w.owner, home);
        if (broken) AssemblyMoves.sound(w.owner, from, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2F, .8F);
    }
    /** By choice: with Unstable Lattice its pieces go home the long way, through whoever's nearest. */
    static void takeApart(Work w) {
        if (AssemblySkills.has(w.owner, AssemblySkills.LATTICE)) Shards.longWay(w.owner, w.middle(), w.bits.size());
        apart(w, false);
    }
    /** Everything they've got out. */
    static int takeApart(ServerPlayer p) { List<Work> mine = of(p); mine.forEach(Works::takeApart); return mine.size(); }

    /** Somebody else's blow on it. */
    static void hurt(Work w, float amount, @Nullable LivingEntity by) {
        if (w.gone || w.unseen || !w.cells.isEmpty()) return;
        w.health -= amount;
        AssemblyMoves.sound(w.owner, w.middle(), SoundEvents.AMETHYST_BLOCK_HIT, 1, .8F);
        if (w.health > 0) { tell(w); return; }
        // One piece of it's gone, and it's back in four seconds, if there's somebody there to do it.
        if (w.machine() && !w.mending() && AssemblySkills.has(w.owner, AssemblySkills.BLUEPRINT) && w.owner.position().distanceToSqr(w.at) < AssemblySkills.MENDS_WITHIN * AssemblySkills.MENDS_WITHIN) {
            w.health = AssemblyGeometry.HEALTH; w.mendsAt = w.now() + AssemblySkills.MENDS;
            AssemblyMoves.sound(w.owner, w.middle(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1, 1);
            tell(w);
            return;
        }
        apart(w, true);
    }

    /** A hand on one. Its owner sets it off, or sneaking, takes it apart; a friend sets it off if they've been told they may; anyone else hits it. */
    static boolean hand(ServerPlayer by, Work w) {
        boolean mine = by == w.owner;
        if (mine && by.isShiftKeyDown()) { takeApart(w); return true; }
        if (mine) { if (w.machine()) return Machines.go(w, null, by.getYRot(), true); return AssemblyHidden.push(by, w); }
        if (Allies.allied(by, w.owner) && AssemblyPartners.hides(by, w)) return true;
        if (Allies.allied(by, w.owner)) return w.machine() && AssemblySkills.has(w.owner, AssemblySkills.ANYONE) && Machines.go(w, null, by.getYRot(), true);
        if (!MatterAssemblyService.canHarm(by, w.owner)) return false;
        hurt(w, (float) by.getAttributeValue(Attributes.ATTACK_DAMAGE), by);
        return true;
    }
    /** What {@code by} would hit if they swung now. */
    static @Nullable Work under(ServerPlayer by) {
        Vec3 eye = by.getEyePosition(), end = eye.add(by.getLookAngle().scale(4));
        Work best = null;
        double nearest = 1e9;
        for (Work w : ALL) {
            if (w.gone || w.level != by.level() || !w.cells.isEmpty() || w.rider == by) continue;
            double off = w.box().inflate(.1).clip(eye, end).map(v -> v.distanceTo(eye)).orElse(1e9);
            if (off < nearest) { nearest = off; best = w; }
        }
        return best;
    }

    // ---- Every tick
    static void tick(MinecraftServer server) {
        if (ALL.isEmpty()) return;
        for (Work w : List.copyOf(ALL)) {
            if (w.gone) continue;
            if (!lives(w)) { apart(w, false); continue; }
            if (w.cells.isEmpty() && w.now() % 2 == 0) shot(w);
            if (w.gone) continue;
            if (w.mending() && w.now() >= w.mendsAt) { w.mendsAt = -1; w.tell = true; AssemblyMoves.sound(w.owner, w.middle(), SoundEvents.COPPER_PLACE, 1, .9F); }
            if (w.machine()) { if (!w.mending()) Machines.tick(w); }
            else Loose.tick(w);
            if (!w.gone && (w.tell || w.now() - w.toldAt >= 60)) tell(w);
        }
        for (ServerPlayer by : swinging()) {
            Work w = under(by);
            if (w != null) hand(by, w);
        }
    }
    /** Everybody whose arm has just come round, wherever there's something of somebody's to hit. */
    private static List<ServerPlayer> swinging() {
        return ALL.stream().map(w -> w.level).distinct().flatMap(l -> l.players().stream()).filter(v -> v.swinging && v.swingTime == 1 && !v.isSpectator()).toList();
    }
    private static boolean lives(Work w) {
        ServerPlayer p = w.owner;
        if (p.isRemoved() || !p.isAlive() || !MatterAssemblyService.authorized(p) || !w.level.hasChunkAt(BlockPos.containing(w.at))) return false;
        if (w.now() >= w.until) return false;
        // It only works while there's somebody there to have made it: an eye left on guard's the one that doesn't mind.
        if (w.guard) return true;
        if (p.level() != w.level || p.position().distanceToSqr(w.at) > AssemblyGeometry.LEASH * AssemblyGeometry.LEASH) return false;
        return w.cells.isEmpty() || Builds.stands(w);
    }
    /** An arrow that hits one. */
    private static void shot(Work w) {
        for (Projectile s : w.level.getEntitiesOfClass(Projectile.class, w.box().inflate(1.5), s -> !s.isRemoved())) {
            if (s.getOwner() == w.owner || s.getOwner() instanceof LivingEntity by && Allies.allied(w.owner, by)) continue;
            Vec3 way = s.getDeltaMovement();
            if (way.lengthSqr() < .04 || w.box().clip(s.position(), s.position().add(way.scale(2))).isEmpty() && !w.box().contains(s.position())) continue;
            if (w.is(MachineKind.SHUTTER) && w.now() >= w.readyAt) continue;
            hurt(w, 4, s.getOwner() instanceof LivingEntity by ? by : null);
            s.discard();
            return;
        }
    }
    /** An explosion has all of it at once, and that Matter's lost. */
    static void blast(ServerLevel level, Vec3 at, double reach) {
        for (Work w : List.copyOf(ALL)) if (w.level == level && w.cells.isEmpty() && !w.unseen && w.middle().distanceToSqr(at) < reach * reach) { w.paid = 0; apart(w, true); }
    }

    // ---- Telling everybody
    static void tell(Work w) {
        w.tell = false; w.toldAt = w.now();
        WorkPayload what = payload(w);
        double seen = w.turned == Work.Turn.LIGHTHOUSE ? AssemblyHidden.SEEN_FROM : 128;
        for (ServerPlayer v : w.level.players()) if (v.position().distanceToSqr(w.at) < seen * seen) send(v, w.unseen && !Allies.allied(v, w.owner) && v != w.owner ? WorkPayload.gone(w.id, false) : what);
    }
    private static WorkPayload payload(Work w) {
        int flags = (w.flat ? WorkPayload.FLAT : 0) | (w.hung ? WorkPayload.HUNG : 0) | (w.guard ? WorkPayload.GUARD : 0) | (w.unseen ? WorkPayload.UNSEEN : 0)
                | (w.mending() ? WorkPayload.MENDING : 0) | (w.climbed > 0 ? WorkPayload.CLIMBS : 0) | (w.lands != null ? WorkPayload.LANDS : 0)
                | (w.folded ? WorkPayload.FOLDED : 0) | (w.shoulder ? WorkPayload.SHOULDER : 0) | (w.rolling ? WorkPayload.ROLLING : 0) | w.turned.ordinal() << WorkPayload.TURNED;
        return new WorkPayload(w.id, flags, w.owner.getId(), w.what(), w.twice() ? w.bits.get(2).ordinal() : -1, w.at, w.yaw, w.size, w.age(),
                (int) Math.min(WorkPayload.NEVER, w.now() - w.wentAt), (int) Math.max(0, w.until - w.now()), w.lands != null ? w.lands : w.aim, w.turn, w.rider == null ? -1 : w.rider.getId());
    }
    private static final int GHOSTS = 1 << 30;
    /** The thin lines, for the one who's holding the key. */
    static void ghost(ServerPlayer p, Fit f, boolean ok) {
        MachineKind makes = f.makes();
        Work with = f.with();
        // Where it would lock, the lines are the whole machine, where the machine would be.
        Vec3 at = with != null ? with.cells.isEmpty() ? with.at : AssemblyGeometry.foot(with.cells) : f.at();
        int flags = WorkPayload.GHOST | (f.flat() ? WorkPayload.FLAT : 0) | (f.hung() ? WorkPayload.HUNG : 0) | (ok ? 0 : WorkPayload.REFUSED);
        send(p, new WorkPayload(GHOSTS | p.getId(), flags, p.getId(), makes == null ? f.kind().ordinal() : BitKind.values().length + makes.ordinal(), f.third() ? f.kind().ordinal() : -1,
                at, f.third() ? with.yaw : f.yaw(), f.wide(), 0, WorkPayload.NEVER, 100, Vec3.ZERO, 0, -1));
    }
    static void unghost(ServerPlayer p) { send(p, WorkPayload.gone(GHOSTS | p.getId(), false)); }
    private static void send(ServerPlayer to, WorkPayload what) {
        if (to.connection == null) return;
        try { PacketDistributor.sendToPlayer(to, what); } catch (RuntimeException ignored) { /* A game test's fake player sees nothing. */ }
    }

    static void forget(ServerPlayer p) { for (Work w : of(p)) apart(w, false, false); }
    static void clear() { ALL.clear(); }
}
