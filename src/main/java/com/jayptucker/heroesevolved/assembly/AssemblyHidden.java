package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Seven things nobody tells them. A row of plates that touch passes a knock along to whoever's at the other end; a row that doesn't falls
 * down, one after another. A Kicker by a fire is a toaster. An eye up on plates eight high is a lighthouse. A Saw against a row of note blocks
 * plays them. A plate, a blade and an eye in a field is a scarecrow. And ten seconds on one wheel, quite still, is the knack of it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class AssemblyHidden {
    public static final String CRADLE = "newtons_cradle", DOMINOES = "dominoes", TOASTER = "toaster", LIGHTHOUSE = "lighthouse", MUSIC_BOX = "music_box", SCARECROW = "scarecrow", UNICYCLE = "unicycle";
    static final int IN_A_ROW = 5, ON_END = 6, TOASTS = 60, STILL = 200, NOTE = 6, TOPPLES = 3, HIGH = 8;
    static final double KNOCKED = 10, LIT = 24, FIELD = 16, SEEN_FROM = 224;
    private AssemblyHidden() {}

    private static boolean find(ServerPlayer p, String what) { return Techniques.find(p, ModAbilities.MATTER_ASSEMBLY_ID, what); }
    /** Told to be something, and it stays that for ten minutes, whether they're there or not. */
    private static void stays(Work w, Work.Turn turn) {
        w.turned = turn; w.guard = true; w.until = w.now() + AssemblyGeometry.GUARD; w.home = w.at; w.rider = null; w.phase = 0; w.wentAt = w.now(); w.tell = true;
    }

    // ---- As they're put down
    static void put(ServerPlayer p, Work w) {
        if (!w.alone(BitKind.EYE)) return;
        // On top of plates, four of them one on another.
        BlockPos under = BlockPos.containing(w.at.x, w.at.y - .1, w.at.z);
        List<Work> stack = new ArrayList<>();
        int high = 0;
        while (high < 64) {
            Work plate = Works.plateAt(p, under.below(high));
            if (plate == null) break;
            if (!stack.contains(plate)) stack.add(plate);
            high++;
        }
        if (high < HIGH) return;
        stays(w, Work.Turn.LIGHTHOUSE);
        for (Work s : stack) { s.guard = true; s.until = w.until; Builds.keep(s); }
        find(p, LIGHTHOUSE);
        AssemblyMoves.sound(p, w.at, SoundEvents.BEACON_ACTIVATE, 1, 1.5F);
    }
    static void locked(ServerPlayer p, Work w) {
        if (w.bits.size() == 3 && w.has(BitKind.PLATE) && w.has(BitKind.BLADE) && w.has(BitKind.EYE)) {
            int farm = 0;
            for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(w.at).offset(-3, -2, -3), BlockPos.containing(w.at).offset(3, 1, 3))) if (w.level.getBlockState(q).getBlock() instanceof FarmBlock) farm++;
            if (farm >= 6) { stays(w, Work.Turn.SCARECROW); find(p, SCARECROW); }
        }
    }
    static void went(ServerPlayer p, Work w) {}

    // ---- A knock on a plate
    /** Theirs, on one of their own that isn't part of anything. */
    static boolean push(ServerPlayer p, Work w) {
        if (!w.alone(BitKind.PLATE) || w.flat || w.cells.isEmpty()) return false;
        Direction way = w.side();
        if (Vec3.atLowerCornerOf(way.getNormal()).dot(AssemblyMoves.forward(p)) < 0) way = way.getOpposite();
        List<Work> touching = row(p, w, way, .6, 1.4), falling = row(p, w, way, 1.6, 3.4);
        Vec3 along = Vec3.atLowerCornerOf(way.getNormal());
        if (touching.size() >= IN_A_ROW) {
            Work last = touching.getLast();
            find(p, CRADLE);
            for (int i = 0; i < touching.size(); i++) { Work k = touching.get(i); AssemblyMoves.after(p, i, () -> AssemblyMoves.sound(p, k.middle(), SoundEvents.AMETHYST_BLOCK_HIT, 1, 1.4F)); }
            AssemblyMoves.after(p, touching.size(), () -> {
                for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(last.middle(), last.middle()).inflate(.9 + last.size * .3, 1, .9 + last.size * .3).move(along), t -> Throws.may(p, t))) {
                    Throws.along(p, t, along, KNOCKED, 2);
                    if (!Throws.friend(p, t)) StyleHits.hurt(p, t, 4 + AssemblyMoves.tier(p));
                }
                AssemblyMoves.show(p, Piece.MATTER_BOUNCE, last.middle(), last.middle().add(along), 3, null);
            });
            return true;
        }
        if (falling.size() >= ON_END) {
            find(p, DOMINOES);
            float damage = 3 + AssemblyMoves.tier(p) * .8F;
            for (int i = 0; i < falling.size(); i++) {
                Work k = falling.get(i);
                boolean last = i == falling.size() - 1;
                AssemblyMoves.after(p, 1 + i * TOPPLES, () -> {
                    if (k.gone) return;
                    AssemblyMoves.show(p, Piece.MATTER_TOPPLE, k.at, k.at.add(along), k.size, null);
                    AssemblyMoves.sound(p, k.middle(), SoundEvents.AMETHYST_BLOCK_FALL, 1, .9F);
                    Vec3 on = k.at.add(along.scale(1.2)).add(0, .8, 0);
                    AssemblyMoves.after(p, 4, () -> { for (LivingEntity t : StyleHits.foes(p, on, 1.5)) { StyleHits.hurt(p, t, last ? damage * 4 : damage); Casts.move(t, along.scale(last ? .9 : .4).add(0, .2, 0)); } if (last) AssemblyMoves.sound(p, on, SoundEvents.ANVIL_LAND, 1, .7F); });
                    Works.apart(k, false);
                });
            }
            return true;
        }
        return false;
    }
    /** Plates standing one behind another from {@code w}, each this far from the last. */
    private static List<Work> row(ServerPlayer p, Work w, Direction way, double least, double most) {
        List<Work> out = new ArrayList<>(List.of(w));
        Vec3 along = Vec3.atLowerCornerOf(way.getNormal());
        for (int i = 0; i < 40; i++) {
            Work from = out.getLast();
            Work next = Works.of(p).stream().filter(o -> !out.contains(o) && o.alone(BitKind.PLATE) && !o.flat && !o.cells.isEmpty() && o.side().getAxis() == way.getAxis()).filter(o -> {
                Vec3 off = o.at.subtract(from.at);
                double far = off.dot(along);
                return far >= least && far <= most && off.subtract(along.scale(far)).length() < 1.1;
            }).min(Comparator.comparingDouble(o -> o.at.distanceToSqr(from.at))).orElse(null);
            if (next == null) break;
            out.add(next);
        }
        return out;
    }

    // ---- A Kicker by a fire
    static void toast(Work w) {
        if (w.now() % 5 != 0) return;
        for (ItemEntity i : w.level.getEntitiesOfClass(ItemEntity.class, new AABB(w.at, w.at).inflate(.95, .2, .95).expandTowards(0, .8, 0))) {
            var cooked = w.level.getRecipeManager().getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(i.getItem()), w.level);
            if (cooked.isEmpty() || !warm(w)) continue;
            // It goes down.
            if (w.mending() || w.phase == 0) { w.phase = TOASTS / 5; w.turn = 1; w.tell = true; AssemblyMoves.sound(w.owner, w.at, SoundEvents.COPPER_TRAPDOOR_CLOSE, .7F, 1.4F); }
            i.setDeltaMovement(0, 0, 0);
            if (--w.phase > 0) { if (w.phase % 4 == 0) AssemblyMoves.sound(w.owner, w.at, SoundEvents.CAMPFIRE_CRACKLE, .8F, 1.2F); return; }
            // It comes up, and it's done.
            ItemStack out = cooked.get().value().assemble(new SingleRecipeInput(i.getItem()), w.level.registryAccess());
            out.setCount(i.getItem().getCount());
            i.setItem(out);
            i.setDeltaMovement((w.level.random.nextDouble() - .5) * .1, .42, (w.level.random.nextDouble() - .5) * .1);
            i.hasImpulse = true;
            w.turn = 0; w.wentAt = w.now(); w.readyAt = w.now() + 10; w.tell = true;
            AssemblyMoves.sound(w.owner, w.at, SoundEvents.NOTE_BLOCK_BELL.value(), .8F, 1.6F);
            find(w.owner, TOASTER);
            return;
        }
        if (w.phase > 0) { w.phase = 0; w.turn = 0; w.tell = true; }
    }
    private static boolean warm(Work w) {
        for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(w.at).offset(-2, -1, -2), BlockPos.containing(w.at).offset(2, 1, 2))) {
            BlockState s = w.level.getBlockState(q);
            if (s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE) || s.is(Blocks.LAVA) || s.is(Blocks.MAGMA_BLOCK) || s.hasProperty(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.LIT) && s.getLightEmission(w.level, q) > 6) return true;
        }
        return false;
    }

    // ---- A Saw against a row of note blocks
    static boolean plays(Work w) {
        if (w.now() % 5 != 0) return false;
        List<BlockPos> row = notes(w);
        if (row.size() < 3) return false;
        w.turned = Work.Turn.MUSIC_BOX; w.phase = 0; w.until = Math.max(w.until, w.now() + AssemblyGeometry.GUARD / 2); w.tell = true;
        find(w.owner, MUSIC_BOX);
        return true;
    }
    /** The longest straight row that has one of its blocks against it. */
    private static List<BlockPos> notes(Work w) {
        for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(w.at).offset(-1, 0, -1), BlockPos.containing(w.at).offset(1, 1, 1))) {
            if (!(w.level.getBlockState(q).getBlock() instanceof NoteBlock)) continue;
            List<BlockPos> best = List.of();
            for (Direction d : new Direction[]{Direction.EAST, Direction.SOUTH}) {
                BlockPos from = q.immutable();
                for (int i = 0; i < 24 && w.level.getBlockState(from.relative(d.getOpposite())).getBlock() instanceof NoteBlock; i++) from = from.relative(d.getOpposite());
                List<BlockPos> row = new ArrayList<>();
                for (int i = 0; i < 48 && w.level.getBlockState(from.relative(d, i)).getBlock() instanceof NoteBlock; i++) row.add(from.relative(d, i));
                if (row.size() > best.size()) best = row;
            }
            return best;
        }
        return List.of();
    }

    // ---- What they've turned into
    static void turned(Work w) {
        switch (w.turned) {
            case LIFT -> Lift.tick(w);
            case LIGHTHOUSE -> { w.turn = (float) Machines.sight(w.owner, LIT); if (w.now() % 40 == 0) w.tell = true; }
            case MUSIC_BOX -> {
                if (w.now() % NOTE != 0) return;
                List<BlockPos> row = notes(w);
                if (row.size() < 3) { w.turned = Work.Turn.NOTHING; w.tell = true; return; }
                BlockPos at = row.get(w.phase++ % row.size());
                w.level.blockEvent(at, w.level.getBlockState(at).getBlock(), 0, 0);
                w.wentAt = w.now(); w.tell = true;
            }
            case SCARECROW -> {
                if (w.now() % 20 != 0) return;
                for (Mob m : w.level.getEntitiesOfClass(Mob.class, new AABB(w.at, w.at).inflate(FIELD + 4, 24, FIELD + 4), m -> m instanceof Phantom || m instanceof Fox)) {
                    Vec3 off = m.position().subtract(w.at).multiply(1, 0, 1);
                    m.setTarget(null);
                    Vec3 away = w.at.add((off.lengthSqr() < 1e-3 ? new Vec3(1, 0, 0) : off.normalize()).scale(FIELD + 10));
                    if (m instanceof Fox) m.getNavigation().moveTo(away.x, m.getY(), away.z, 1.3); else StyleHits.shove(m, away.subtract(m.position()).normalize().scale(.5).add(0, .15, 0));
                }
            }
            default -> {}
        }
    }
    private static boolean near(net.minecraft.world.level.Level level, Vec3 at, Work.Turn what, double far) {
        for (Work w : Works.all()) if (w.turned == what && w.level == level && w.at.distanceToSqr(at) < far * far) return true;
        return false;
    }
    /** Nothing nasty turns up by a lighthouse. */
    @SubscribeEvent public static void spawns(FinalizeSpawnEvent event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || !(event.getEntity() instanceof Enemy)) return;
        if (near(event.getEntity().level(), new Vec3(event.getX(), event.getY(), event.getZ()), Work.Turn.LIGHTHOUSE, LIT)) { event.setSpawnCancelled(true); event.setCanceled(true); }
    }
    /** Nothing treads on anybody's wheat. */
    @SubscribeEvent public static void treads(BlockEvent.FarmlandTrampleEvent event) {
        if (event.getLevel() instanceof net.minecraft.world.level.Level level && near(level, Vec3.atCenterOf(event.getPos()), Work.Turn.SCARECROW, FIELD)) event.setCanceled(true);
    }

    // ---- One wheel
    static void balances(ServerPlayer p, Wheels.Ride r) {
        if (r.lasts && r.still >= STILL && find(p, UNICYCLE)) AssemblyMoves.sound(p, p.position(), SoundEvents.COPPER_PLACE, 1, 1.8F);
    }
    static boolean handsFree(ServerPlayer p) { return Techniques.found(p, ModAbilities.MATTER_ASSEMBLY_ID, UNICYCLE); }
}
