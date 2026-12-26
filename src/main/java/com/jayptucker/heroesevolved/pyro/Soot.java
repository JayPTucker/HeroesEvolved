package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What the fire leaves behind it, and the techniques nobody is told about. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Soot {
    static final int SMOKE = 90, STARVED = 100, FOREST = 32;
    static final double THICK = 2.6;

    private record Smoke(ServerPlayer owner, ServerLevel level, Vec3 at, long until) {}
    /** A fire they set, for the one who opens the door on it. */
    private record Set(ServerPlayer owner, ServerLevel level, BlockPos pos, long since) {}
    private static final List<Smoke> SMOKES = new ArrayList<>();
    private static final List<Set> FIRES = new ArrayList<>();
    private static final Map<UUID, Integer> IN_IT = new HashMap<>();

    private Soot() {}

    private static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.PYROKINESIS_ID, technique); }

    static void together(ServerPlayer a, ServerPlayer b) { find(a, "breathe_together"); find(b, "breathe_together"); }

    /** A burst went off at {@code at}: its smoke hangs there, and at the foot of a shaft all of it goes up. */
    static void burst(ServerPlayer owner, Vec3 at) {
        ServerLevel level = owner.serverLevel();
        SMOKES.removeIf(s -> s.owner == owner && s.at.distanceToSqr(at) < 4);
        if (SMOKES.size() < 64) SMOKES.add(new Smoke(owner, level, at, level.getGameTime() + SMOKE));
        PyroMoves.show(owner, Piece.PYRO_SMOKE, at, at, THICK, null);
        int up = shaft(level, at);
        if (up < 8 || !find(owner, "up_the_flue")) return;
        PyroMoves.show(owner, Piece.PYRO_FLUE, at, at.add(0, up, 0), 1.6, null);
        PyroMoves.sound(owner, at, SoundEvents.BLAZE_SHOOT, 1.6F, .4F);
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at.add(0, up, 0)).inflate(1.6, .5, 1.6))) {
            if (t != owner && !PyroService.hostile(owner, t) && !com.jayptucker.heroesevolved.team.Allies.allied(owner, t)) continue;
            double rise = Math.min(2.6, .9 + up * .07);
            if (t instanceof ServerPlayer p) { Casts.launch(p, new Vec3(0, rise, 0)); StyleMotion.cushion(p, 200); }
            else Casts.move(t, new Vec3(0, rise, 0));
            if (PyroService.hostile(owner, t)) PyroService.strike(owner, t, PyroMoves.damage(owner, 4), 3);
        }
    }
    /** How far up it is open over {@code at} with walls on all four sides; 0 where there are none. */
    private static int shaft(ServerLevel level, Vec3 at) {
        BlockPos foot = BlockPos.containing(at.add(0, .5, 0));
        for (int y : new int[] {3, 6}) for (Direction d : Direction.Plane.HORIZONTAL) {
            Vec3 from = Vec3.atCenterOf(foot.above(y));
            if (level.clip(new ClipContext(from, from.add(Vec3.atLowerCornerOf(d.getNormal()).scale(3.2)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                    net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() != HitResult.Type.BLOCK) return 0;
        }
        for (int y = 1; y <= 32; y++) if (!level.getBlockState(foot.above(y)).getCollisionShape(level, foot.above(y)).isEmpty()) return y - 1;
        return 32;
    }

    /** Fire Break: three seconds of breathing in, at the edge of a burning wood. */
    static void firebreak(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        List<BlockPos> fires = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-FOREST, -10, -FOREST), p.blockPosition().offset(FOREST, 22, FOREST)))
            if (fires.size() < 1200 && level.hasChunkAt(pos) && level.getBlockState(pos).is(BlockTags.FIRE)) fires.add(pos.immutable());
        if (fires.size() < 12 || !find(p, "firebreak")) return;
        int shown = 0;
        for (BlockPos pos : fires) {
            if (!WorldMutationPolicy.mayAffect(p, level, pos)) continue;
            level.removeBlock(pos, false);
            if (shown++ < 14) PyroMoves.show(p, Piece.PYRO_STARVE, Vec3.atCenterOf(pos), Embers.mouth(p), .8, p);
        }
        PyroMoves.sound(p, p.position(), SoundEvents.FIRE_EXTINGUISH, 1.6F, .4F);
    }

    /** Back in the Forge: a puff on a furnace, and whatever is in it is done. */
    static void puffed(ServerPlayer p, Vec3 mouth, Vec3 aim, double reach) {
        ServerLevel level = p.serverLevel();
        BlockHitResult hit = level.clip(new ClipContext(mouth, mouth.add(aim.scale(Math.min(6, reach + .5))), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK || !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof AbstractFurnaceBlock)
                || !level.getBlockState(hit.getBlockPos()).getValue(AbstractFurnaceBlock.LIT) || !(level.getBlockEntity(hit.getBlockPos()) instanceof AbstractFurnaceBlockEntity furnace)) return;
        if (!WorldMutationPolicy.mayUse(p, level, hit.getBlockPos()) || !find(p, "back_in_the_forge")) return;
        // It burns its own fuel for it, only all at once: the furnace is run on until it goes out or empties.
        BlockPos pos = hit.getBlockPos();
        for (int i = 0; i < 12800; i++) {
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof AbstractFurnaceBlock) || !state.getValue(AbstractFurnaceBlock.LIT) || furnace.getItem(0).isEmpty()) break;
            AbstractFurnaceBlockEntity.serverTick(level, pos, state, furnace);
        }
        PyroMoves.show(p, Piece.PYRO_FORGE, hit.getLocation(), hit.getLocation(), 1, null);
        PyroMoves.sound(p, hit.getLocation(), SoundEvents.BLASTFURNACE_FIRE_CRACKLE, 1.4F, .8F);
        PyroMoves.sound(p, hit.getLocation(), SoundEvents.FIRECHARGE_USE, .8F, .8F);
    }

    /** One of their fires caught on a block. */
    static void set(ServerPlayer owner, ServerLevel level, BlockPos pos) {
        if (FIRES.size() >= 256) FIRES.removeFirst();
        FIRES.add(new Set(owner, level, pos.immutable(), level.getGameTime()));
    }

    /** Open Door: a fire left in a closed room has used up the air in there. The next one through the door lets it in. */
    @SubscribeEvent
    public static void door(PlayerInteractEvent.RightClickBlock event) {
        if (FIRES.isEmpty() || !(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer by)) return;
        BlockPos pos = event.getPos();
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock) || state.getValue(DoorBlock.OPEN) || state.is(net.minecraft.world.level.block.Blocks.IRON_DOOR)) return;
        for (Set f : List.copyOf(FIRES)) {
            if (f.level != level || level.getGameTime() - f.since < STARVED || f.pos.distSqr(pos) > 10 * 10 || !level.getBlockState(f.pos).is(BlockTags.FIRE)
                    || f.owner.isRemoved() || !f.owner.isAlive() || f.owner.level() != level || !Dragon.indoors(f.owner, f.pos)) continue;
            Vec3 side = Vec3.atLowerCornerOf(state.getValue(DoorBlock.FACING).getNormal());
            Vec3 at = Vec3.atBottomCenterOf(pos);
            // Inside is the side the fire is on; it comes out of the other.
            Vec3 out = side.scale(Vec3.atCenterOf(f.pos).subtract(at).dot(side) > 0 ? -1.4 : 1.4);
            if (by.position().subtract(at).dot(out) < 0 || !find(f.owner, "open_door")) continue;
            FIRES.removeIf(o -> o.level == level && o.pos.distSqr(f.pos) < 100);
            PyroMoves.after(f.owner, 5, () -> Embers.blast(f.owner, at.add(out), 4, 10, true, null));
            return;
        }
    }

    /** Chimney Sweep: in the smoke of their own bursts they see everybody by their cracks, and nobody sees them. */
    static void watch(ServerPlayer p) {
        if (SMOKES.isEmpty() || p.tickCount % 5 != 0) return;
        Smoke in = null;
        for (Smoke s : SMOKES) if (s.owner == p && s.level == p.level() && s.at.distanceToSqr(p.position()) < THICK * THICK + 1) { in = s; break; }
        if (in == null) { IN_IT.remove(p.getUUID()); return; }
        List<LivingEntity> foes = StyleHits.foes(p, in.at, 12);
        if (foes.isEmpty()) return;
        if (IN_IT.merge(p.getUUID(), 5, Integer::sum) < 30 || !find(p, "chimney_sweep")) return;
        for (LivingEntity t : foes) {
            if (t instanceof Mob mob && mob.getTarget() == p && !Casts.boss(t) && t.distanceToSqr(p) > 9) mob.setTarget(null);
            if (p.tickCount % 10 == 0) PyroGeometry.showPrivate(p, Piece.PYRO_SEEN, t.position(), t.getBbHeight(), false);
        }
    }

    static void tick(MinecraftServer server) {
        SMOKES.removeIf(s -> s.level.getGameTime() > s.until);
        if (server.getTickCount() % 40 == 0) FIRES.removeIf(f -> f.owner.isRemoved() || f.level.hasChunkAt(f.pos) && !f.level.getBlockState(f.pos).is(BlockTags.FIRE));
    }
    static void forget(ServerPlayer p) { SMOKES.removeIf(s -> s.owner == p); FIRES.removeIf(f -> f.owner == p); IN_IT.remove(p.getUUID()); }
    static void clear() { SMOKES.clear(); FIRES.clear(); IN_IT.clear(); }
}
