package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.worldwalking.Seams;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/** The seven hidden techniques, and what a vine does with a seam of Worldwalking's. */
public final class Finds {
    /** Who has just been talking on voice chat: only that a packet of theirs arrived, and when. Written from its thread. */
    private static final Map<UUID, Long> TALKING = new ConcurrentHashMap<>();

    private Finds() {}

    private static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, NewPowers.OVERGROWTH, technique); }

    // ---- Talk to Them

    public static void heard(UUID speaker) { TALKING.put(speaker, System.currentTimeMillis()); }

    static void tick(MinecraftServer server) {
        if (!Garden.any() || server.getTickCount() % 10 != 0) return;
        long now = System.currentTimeMillis();
        for (var said : TALKING.entrySet()) {
            if (now - said.getValue() > 500) { TALKING.remove(said.getKey(), said.getValue()); continue; }
            ServerPlayer p = server.getPlayerList().getPlayer(said.getKey());
            if (p != null) tend(p.serverLevel(), p.position(), 7, p, 20);
        }
        if (server.getTickCount() % 40 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            List<Plant> mine = Garden.of(p);
            if (mine.isEmpty()) continue;
            for (BlockEntity e : near(p.serverLevel(), mine.getFirst().root)) if (e instanceof JukeboxBlockEntity box && box.getSongPlayer().isPlaying()) tend(p.serverLevel(), Vec3.atCenterOf(e.getBlockPos()), 9, null, 60);
        }
    }
    /** What is within earshot of a voice, or of music. */
    static void tend(ServerLevel level, Vec3 at, double radius, ServerPlayer by, int ticks) {
        for (Plant g : Garden.near(level, at, radius)) {
            if (by != null && !Garden.friend(g.p, by) || !g.kind.blossoms || g.ripe()) continue;
            if (by == null || by == g.p) find(g.p, "talk_to_them");
            g.tended(ticks);
            if (g.age % 20 < 10) show(g.p, Piece.OG_TENDED, g.heart(), g.heart().add(0, 1, 0), 1, null);
        }
    }
    /** Another of {@code by} has been left standing beside the plants at {@code at}, and looks after them. Whose they are, or null if there was nothing to do. */
    public static ServerPlayer lookedAfter(ServerPlayer by, Vec3 at, double radius, int ticks) {
        ServerPlayer whose = null;
        for (Plant g : Garden.near(by.serverLevel(), at, radius)) {
            if (!Garden.friend(g.p, by) || !g.kind.blossoms || g.ripe()) continue;
            g.tended(ticks);
            if (g.age % 40 < 10) show(g.p, Piece.OG_TENDED, g.heart(), g.heart().add(0, 1, 0), 1, null);
            whose = g.p;
        }
        return whose;
    }
    static List<BlockEntity> near(ServerLevel level, Vec3 at) {
        List<BlockEntity> out = new ArrayList<>();
        BlockPos b = BlockPos.containing(at);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (!level.hasChunk((b.getX() >> 4) + x, (b.getZ() >> 4) + z)) continue;
            for (BlockEntity e : level.getChunk((b.getX() >> 4) + x, (b.getZ() >> 4) + z).getBlockEntities().values()) if (e.getBlockPos().distToCenterSqr(at) < 16 * 16) out.add(e);
        }
        return out;
    }

    // ---- Busy Bees

    /** Something ripened near a nest: the bees come to it. */
    static void bees(Plant g) {
        if (!g.kind.blossoms || g.on != null) return;
        boolean nest = false;
        for (BlockEntity e : near(g.level, g.root)) if (e instanceof BeehiveBlockEntity hive) {
            nest = true;
            if (!hive.isEmpty() && g.level.isDay() && !g.level.isRaining()) hive.emptyAllLivingFromHive(null, hive.getBlockState(), BeehiveBlockEntity.BeeReleaseStatus.BEE_RELEASED);
        }
        List<Bee> bees = around(g);
        if (!nest && bees.isEmpty()) return;
        find(g.p, "busy_bees");
        for (Bee bee : bees) bee.getNavigation().moveTo(g.heart().x, g.heart().y + 1, g.heart().z, 1);
    }
    private static List<Bee> around(Plant g) { return g.level.getEntitiesOfClass(Bee.class, new AABB(g.root, g.root).inflate(16), LivingEntity::isAlive); }
    /** Somebody harms a garden the bees have come to. */
    static void sting(Plant g, LivingEntity by) {
        if (!Techniques.found(g.p, NewPowers.OVERGROWTH, "busy_bees")) return;
        for (Bee bee : around(g)) { bee.setPersistentAngerTarget(by.getUUID()); bee.setRemainingPersistentAngerTime(400); bee.setTarget(by); }
    }

    // ---- Born of Fire

    static void bornOfFire(Plant g) {
        ServerPlayer p = g.p;
        if (!g.kind.blossoms) return;
        find(p, "born_of_fire");
        Vec3 at = g.heart();
        List<LivingEntity> foes = StyleHits.foes(p, at, 16).stream().filter(t -> Burr.on(p, t) == null).sorted(Comparator.comparingDouble(t -> t.distanceToSqr(at))).limit(4).toList();
        sound(p, at, SoundEvents.FIREWORK_ROCKET_BLAST, .8F, .8F);
        for (int i = 0; i < 4; i++) {
            LivingEntity t = i < foes.size() ? foes.get(i) : null;
            double a = Math.PI * 2 * i / 4;
            Burr.fly(p, at, t != null ? Casts.centre(t) : ground(p, at.add(Math.cos(a) * 3, 1, Math.sin(a) * 3)), t, 1, i == 0);
        }
    }

    // ---- Scarecrow

    /** A Tendril thrown round a carved pumpkin: it stands up on a stake with straw arms. */
    static boolean scarecrow(ServerPlayer p, double range) {
        if (!(p.pick(range, 1, false) instanceof BlockHitResult hit) || !p.level().getBlockState(hit.getBlockPos()).is(Blocks.CARVED_PUMPKIN)) return false;
        BlockPos at = hit.getBlockPos().immutable();
        if (!WorldMutationPolicy.canEdit(p, p.serverLevel(), at)) return false;
        p.level().removeBlock(at, false);
        pose(p, ArmPose.OG_REACH, 16);
        find(p, "scarecrow");
        Garden.plant(new Scarecrow(p, ground(p, Vec3.atBottomCenterOf(at).add(0, .3, 0))));
        sound(p, Vec3.atCenterOf(at), SoundEvents.PUMPKIN_CARVE, 1, .7F);
        return true;
    }
    static final class Scarecrow extends Plant {
        Scarecrow(ServerPlayer p, Vec3 at) { super(p, Kind.SCARECROW, at, p.position().subtract(at).multiply(1, 0, 1).normalize()); }
        @Override protected int stays() { return 12_000; }
        @Override protected List<AABB> body() { return List.of(new AABB(root, root).inflate(.35, 0, .35).expandTowards(0, 2.2, 0)); }
        @Override protected boolean live() {
            if (age % 4 != 0) return true;
            for (Mob t : level.getEntitiesOfClass(Mob.class, new AABB(root, root).inflate(6.5, 4, 6.5), t -> t instanceof Enemy && t.isAlive() && !Casts.boss(t))) {
                Vec3 out = t.position().subtract(root).multiply(1, 0, 1);
                if (out.length() > 6) continue;
                t.getNavigation().stop();
                if (t.onGround()) StyleMotion.push(t, out.normalize().scale(.24).add(0, t.horizontalCollision ? .3 : 0, 0));
            }
            return true;
        }
        /** Knocked down, however: the pumpkin is only a pumpkin again. */
        @Override protected void let() { net.minecraft.world.level.block.Block.popResource(level, BlockPos.containing(root.add(0, .4, 0)), new ItemStack(Items.CARVED_PUMPKIN)); }
        @Override protected void strike(Aim aim, double k) {}
    }

    // ---- Mistletoe

    /** A burr under a bough, with two friends beneath it: both mend for as long as they stay together. */
    static void mistletoe(Burr b) {
        if (b.on != null || b.dir.y > -.8 || b.age % 10 != 0) return;
        var above = b.level.getBlockState(BlockPos.containing(b.root.add(0, .3, 0)));
        if (!above.is(BlockTags.LEAVES) && !above.is(BlockTags.LOGS)) return;
        List<LivingEntity> two = b.level.getEntitiesOfClass(LivingEntity.class, new AABB(b.root, b.root).inflate(1.7, 0, 1.7).expandTowards(0, -6, 0), t -> t.isAlive() && (t == b.p || Garden.friend(b.p, t)));
        if (two.size() < 2) return;
        find(b.p, "mistletoe");
        for (LivingEntity t : two) if (t.getHealth() < t.getMaxHealth()) Garden.mended(b.p, t, 1.5F, b.root);
    }

    // ---- Reed

    static boolean reed(ServerPlayer p) {
        Vec3 at = ground(p, p.position().add(StyleHits.level(p).scale(.5)).add(0, .4, 0));
        double top = p.getEyeY();
        while (top < p.getY() + 40 && !p.level().getFluidState(BlockPos.containing(at.x, top, at.z)).isEmpty()) top += 1;
        if (!p.level().getBlockState(BlockPos.containing(at.x, top + .2, at.z)).isAir()) { say(p, "overgrowth.heroesevolved.no_air"); return false; }
        find(p, "reed");
        pose(p, ArmPose.OG_RAISE, 16);
        Garden.plant(new Reed(p, at, top + .6));
        return true;
    }
    static final class Reed extends Plant {
        Reed(ServerPlayer p, Vec3 at, double top) { super(p, Kind.REED, at, new Vec3(0, 1, 0)); path = List.of(at, new Vec3(at.x, top, at.z)); }
        @Override protected List<AABB> body() { return List.of(new AABB(path.getFirst(), path.getLast()).inflate(.2)); }
        @Override protected boolean live() {
            if (age > 10) for (LivingEntity t : Casts.friends(p, p.position(), 12, true)) if (GrowthGeometry.flat(t.position(), root) < 2.4 && t.getY() > root.y - 2 && t.getY() < path.getLast().y) t.setAirSupply(t.getMaxAirSupply());
            return true;
        }
        @Override protected void strike(Aim aim, double k) {}
    }

    // ---- Cactus

    static Plant cactus(ServerPlayer p, Vec3 at, boolean counts) {
        find(p, "cactus");
        Cactus c = new Cactus(p, at);
        c.counts = counts;
        return Garden.plant(c);
    }
    static final class Cactus extends Plant {
        Cactus(ServerPlayer p, Vec3 at) { super(p, Kind.CACTUS, at, new Vec3(0, 1, 0)); growth = GrowthGeometry.GROWN; }
        @Override protected List<AABB> body() { return List.of(new AABB(root, root).inflate(.36, 0, .36).expandTowards(0, 1.35, 0)); }
        @Override protected boolean live() {
            if (age % 10 == 0) for (LivingEntity t : StyleHits.foes(p, root.add(0, .7, 0), 1.35)) prick(p, t, damage(p, 1.6));
            return true;
        }
        @Override protected void strike(Aim aim, double k) {
            Vec3 at = root.add(0, .8, 0);
            show(p, Piece.OG_QUILLS, at, at.add(1, 0, 0), 4, null);
            sound(p, at, SoundEvents.CROSSBOW_SHOOT, 1, 1.4F);
            for (LivingEntity t : StyleHits.foes(p, at, 4)) OvergrowthService.strike(p, t, damage(p, 8 * k), at, 1);
        }
    }

    // ---- Through a seam

    /** A vine that crosses a seam of a friend's Worldwalking comes out of every other seam of theirs, and takes hold there too. */
    static void through(ServerPlayer p, Tendril vine) {
        if (vine.on == null || !Garden.foe(p, vine.on)) return;
        Vec3 a = vine.root.add(0, .4, 0), b = Casts.centre(vine.on);
        for (Seams.Seam in : Seams.in(p.serverLevel())) {
            if (in.owner != p && !Garden.friend(p, in.owner)) continue;
            Vec3 at = in.at(), ab = b.subtract(a);
            double k = Math.clamp(at.subtract(a).dot(ab) / Math.max(1e-4, ab.lengthSqr()), 0, 1);
            if (a.add(ab.scale(k)).distanceTo(at) > 1.5) continue;
            for (Seams.Seam out : Seams.of(in.owner)) {
                if (out == in || out.level != p.serverLevel()) continue;
                LivingEntity next = StyleHits.foes(p, out.at(), 10).stream().filter(t -> t != vine.on && Tendril.held(p, t) == null).min(Comparator.comparingDouble(t -> t.distanceToSqr(out.at()))).orElse(null);
                if (next == null) continue;
                Seams.through(in, out);
                Tendril.also(p, out.at(), next);
                Together.did(p, NewPowers.OVERGROWTH, in.owner, NewPowers.WORLDWALKING, "through_the_cracks");
            }
            return;
        }
    }

    static void clear() { TALKING.clear(); }
}
