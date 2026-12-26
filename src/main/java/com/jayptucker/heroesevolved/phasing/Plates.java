package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The plates of stone up a geokinetic's forearms, one for each hole they are allowed; the ones that are open are lit. Nothing is spent:
 * it only counts. With every one open they can start <b>Broken Ground</b>: for eight seconds everything round them is in slabs, and
 * they raise or drop any one of them with a look. Then it all drops level, with their own feet in it, for longer the longer they stayed;
 * a friend with a shovel gets them out.
 */
public final class Plates extends Reserve {
    public static final Plates PLATES = new Plates();
    /** Synced: stone is over their boots. */
    public static final int PLANTED = 0;
    private static final class Broken { final List<Pits.Pit> down = new ArrayList<>(); final List<Earthworks.Construct> up = new ArrayList<>(); long next; }
    private static final Map<UUID, Broken> BROKEN = new HashMap<>();

    private Plates() { super(ModAbilities.PHASING_ID); }

    @Override public double capacity(ServerPlayer p) { return GeoGeometry.allowed(GeoMoves.level(p)); }
    @Override protected double income(ServerPlayer p, Pool pool) {
        int open = Pits.count(p);
        if (!spent(p) && !pool.given) pool.glow = Math.clamp(open / capacity(p), 0, 1);
        return capacity(p) - open - pool.amount;
    }
    @Override protected int safeTicks(ServerPlayer p) { return GeoGeometry.COMES_APART; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return GeoGeometry.FEET_IN + Math.max(0, held - GeoGeometry.COMES_APART); }
    @Override protected int flags(ServerPlayer p) { return DensityService.fullRoot(p) ? 1 << PLANTED : 0; }

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        BROKEN.put(p.getUUID(), new Broken());
        GeoMoves.pose(p, ArmPose.EARTH_SLAM, 20);
        GeoMoves.show(p, Piece.EARTH_BROKEN, p.position(), p.position(), GeoGeometry.BROKEN, p, DensityService.footing(p));
        GeoMoves.sound(p, p.position(), SoundEvents.WARDEN_EMERGE, 1.4F, .6F);
        GeoMoves.sound(p, p.position(), SoundEvents.DEEPSLATE_BREAK, 2, .5F);
        CameraShakePayload.sendAround(p.serverLevel(), p.position(), GeoGeometry.BROKEN * 1.5, .7F, 14);
        GeoMoves.say(p, "geo.heroesevolved.broken_ground");
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        long age = now(p) - pool.surgeAt;
        if (over == 1) GeoMoves.say(p, "geo.heroesevolved.broken_ground_over");
        if (age % 20 == 10) GeoMoves.show(p, Piece.EARTH_BROKEN, p.position(), p.position(), GeoGeometry.BROKEN + .5, p, DensityService.footing(p));
        if (over >= GeoGeometry.COMES_APART) endSurge(p);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        level(p);
        if (!p.isAlive()) return;
        int ticks = spentTicks(p, held);
        DensityService.feet(p, ticks);
        GeoMoves.pose(p, ArmPose.EARTH_STANCE, Math.min(60, ticks));
        GeoMoves.sound(p, p.position(), SoundEvents.ANVIL_LAND, 1, .5F);
        CameraShakePayload.sendAround(p.serverLevel(), p.position(), GeoGeometry.BROKEN, .6F, 10);
        GeoMoves.say(p, "geo.heroesevolved.feet_in");
    }
    /** Every slab drops level at once. */
    private static void level(ServerPlayer p) {
        Broken b = BROKEN.remove(p.getUUID());
        if (b == null) return;
        for (Pits.Pit k : b.down) { k.kept = false; Pits.shut(k, Pits.How.HARD, 1); }
        for (Earthworks.Construct c : b.up) c.until = 0;
    }

    /** One slab, three by three, up or down, wherever they look; for nothing. */
    static boolean slab(ServerPlayer p, boolean up) {
        Broken b = BROKEN.get(p.getUUID());
        if (b == null || now(p) < b.next) return true;
        BlockPos at = GeoMoves.earth(p, GeoGeometry.BROKEN + 2, true);
        if (at == null || at.getCenter().subtract(p.position()).horizontalDistance() > GeoGeometry.BROKEN + 2) { GeoMoves.say(p, "density.heroesevolved.no_earth_there"); return true; }
        b.next = now(p) + 5;
        List<BlockPos> cells = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos top = Pits.top(p.serverLevel(), at.offset(x, 0, z), 1, GeoMoves.has(p, GeoNodes.METAL));
            if (top != null) cells.add(top);
        }
        cells.removeIf(c -> Pits.taken(p.serverLevel(), c));
        GeoMoves.pose(p, up ? ArmPose.EARTH_RAISE : ArmPose.EARTH_STOMP, 10);
        if (cells.isEmpty()) return true;
        if (!up) {
            Pits.Pit pit = Pits.open(p, cells, 2, 4, true);
            if (pit != null) b.down.add(pit);
            GeoMoves.sound(p, at.getCenter(), SoundEvents.WARDEN_DIG, 1, .7F);
            return true;
        }
        Earthworks.Construct c = Earthworks.build(p, Earthworks.Shape.PILLAR, p.level().getBlockState(at), Direction.UP, 400);
        for (int y = 1; y <= 2; y++) for (BlockPos f : cells) c.queue.add(f.above(y));
        c.perTick = cells.size();
        c.damage = GeoMoves.damage(p, 6);
        c.quiet = true;
        b.up.add(c);
        GeoMoves.after(p, 3, () -> {
            for (LivingEntity t : StyleHits.foes(p, Vec3.atBottomCenterOf(at.above(3)), 2.4)) if (!Casts.boss(t)) StyleHits.shove(t, new Vec3(0, .8, 0));
        });
        GeoMoves.sound(p, at.getCenter(), SoundEvents.DEEPSLATE_PLACE, 1.4F, .5F);
        return true;
    }

    /** A friend has dug a block out from beside their feet, with a shovel. */
    static void dug(ServerPlayer friend, BlockPos at) {
        if (!friend.getMainHandItem().is(ItemTags.SHOVELS)) return;
        for (Pool pool : PLATES.pools()) {
            ServerPlayer p = pool.player;
            if (p == friend || !PLATES.spent(p) || p.level() != friend.level() || !Allies.allied(p, friend) || at.distToCenterSqr(p.position()) > 6) continue;
            pool.spentUntil = -1000;
            DensityService.release(p);
            GeoMoves.say(p, "geo.heroesevolved.dug_out");
            PLATES.sync(p, true);
        }
    }
    @Override public void forget(ServerPlayer p) { level(p); super.forget(p); }
    @Override public void clear() { BROKEN.clear(); super.clear(); }
}
