package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.entity.BlockDebris;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.phasing.EarthGeometry.*;

/**
 * Earth that stays where it is put, for a while: columns, walls and raised slabs, and Earth Surf. They are real blocks
 * ({@link TemporaryBlocks}, so they put themselves back after a crash), made of the ground they rose from
 * ({@link EarthGeometry#construct}). They crumble back on their own; mining one or blowing it up crumbles it too, and drops nothing.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Earthworks {
    public enum Shape { PILLAR, WALL }

    /** A pillar, wall or tent: its cells in the order they rise, what it is made of, and when it crumbles. */
    static final class Construct {
        final ServerPlayer owner;
        final ServerLevel level;
        final Shape shape;
        final BlockState block;
        final Direction facing;
        final List<BlockPos> cells = new ArrayList<>();
        final List<BlockPos> queue = new ArrayList<>();
        final Set<UUID> struck = new HashSet<>();
        long until;
        int grown, perTick = 1, steps, delay;
        boolean shoving, crumbling;
        /** Nobody is thrown off the top of it; it goes back down when it is up, and waits for somebody to stand there. */
        boolean quiet, jack, sprung;
        /** Which way whoever it throws comes down: into the shaft beside it. */
        Vec3 over = Vec3.ZERO;
        float damage;
        Construct(ServerPlayer owner, Shape shape, BlockState block, Direction facing, long until) {
            this.owner = owner; this.level = owner.serverLevel(); this.shape = shape; this.block = block; this.facing = facing; this.until = until;
        }
    }

    private record Key(ServerLevel level, BlockPos pos) {}

    private static final List<Construct> CONSTRUCTS = new ArrayList<>();
    private static final Map<Key, Construct> CELLS = new HashMap<>();
    private static final Map<UUID, Long> CUSHIONS = new HashMap<>();
    private static final Map<UUID, Surf> SURFS = new HashMap<>();

    private Earthworks() {}

    private static long now(Entity e) { return e.getServer().overworld().getGameTime(); }

    /**
     * Moves a body the earth carries. A mob's position otherwise reaches clients only every few ticks, so a carried mob's
     * move is sent at once (as Rift Fall does), or a foe on a rising disc hangs in the air after it lands.
     */
    static void carry(LivingEntity e, Vec3 at) {
        PowerCombos.move(e, at);
        if (!(e instanceof ServerPlayer) && e.level() instanceof ServerLevel level)
            level.getChunkSource().broadcast(e, new net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket(e));
    }

    /** True for a moment after a pillar threw its own bender up: the landing hurts nothing. */
    public static boolean cushioned(ServerPlayer p) { return CUSHIONS.getOrDefault(p.getUUID(), 0L) > now(p); }

    /** A bender's standing constructs (for tests). */
    public static List<Construct> of(ServerPlayer p) { return CONSTRUCTS.stream().filter(c -> c.owner == p).toList(); }
    public static List<BlockPos> cells(Construct c) { return List.copyOf(c.cells); }
    /** The highest stone of each pillar and wall of theirs that's up. */
    public static List<BlockPos> tops(ServerPlayer p) {
        return CONSTRUCTS.stream().filter(c -> c.owner == p && !c.crumbling && !c.cells.isEmpty()).map(c -> c.cells.stream().max(java.util.Comparator.comparingInt(BlockPos::getY)).orElseThrow()).toList();
    }
    public static Shape shape(Construct c) { return c.shape; }

    /** True if {@code pos} is part of an earth construct. */
    public static boolean isConstruct(ServerLevel level, BlockPos pos) { return CELLS.containsKey(new Key(level, pos)); }

    // ------------------------------------------------------------------
    // Building
    // ------------------------------------------------------------------

    /** An empty one, made of {@code ground}, for a move to fill ({@link Construct#queue}). */
    static Construct build(ServerPlayer p, Shape shape, BlockState ground, Direction facing, int ticks) {
        Construct c = new Construct(p, shape, EarthGeometry.construct(ground), facing, now(p) + ticks);
        CONSTRUCTS.add(c);
        return c;
    }
    static List<Construct> all() { return CONSTRUCTS; }
    static Vec3 middle(Construct c) { return Vec3.atBottomCenterOf(c.cells.isEmpty() ? c.owner.blockPosition() : c.cells.get(c.cells.size() / 2)); }
    /** Whose raised stone this is, or null. */
    static ServerPlayer ownerAt(ServerLevel level, BlockPos pos) { Construct c = CELLS.get(new Key(level, pos)); return c == null ? null : c.owner; }
    /** A wall sent forward, {@code steps} blocks. */
    static void ram(Construct c, int steps, float damage) {
        c.shoving = true; c.steps = SHOVE_STEPS - steps; c.damage = damage; c.struck.clear();
        c.level.playSound(null, BlockPos.containing(middle(c)), SoundEvents.WARDEN_DIG, SoundSource.PLAYERS, 1.2F, 1.1F);
    }
    /** All of it comes away in one piece, and the world is as it was. */
    static Slab lift(Construct c) {
        List<BlockPos> cells = List.copyOf(c.cells);
        Slab slab = Slab.of(c.level, cells.subList(cells.size() - 1, cells.size()), cells.size());
        for (BlockPos cell : cells) { CELLS.remove(new Key(c.level, cell)); TemporaryBlocks.restore(c.level, cell, null); }
        c.cells.clear(); c.queue.clear();
        CONSTRUCTS.remove(c);
        return slab;
    }

    /** A pillar of {@code height} rising from {@code base} along {@code face}, one block a tick. */
    static Construct pillarAt(ServerPlayer p, BlockPos base, Direction face, int height, BlockState ground, float damage) {
        Construct c = new Construct(p, Shape.PILLAR, EarthGeometry.construct(ground), face, now(p) + PILLAR_TICKS);
        for (int k = 0; k < height; k++) c.queue.add(base.relative(face, k));
        c.damage = damage;
        CONSTRUCTS.add(c);
        Vec3 at = Vec3.atCenterOf(base).subtract(Vec3.atLowerCornerOf(face.getNormal()).scale(.5));
        EarthGeometry.show(p.serverLevel(), Piece.EARTH_PILLAR, at, at.add(Vec3.atLowerCornerOf(face.getNormal()).scale(height)), height, null, ground);
        p.serverLevel().playSound(null, base, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.2F, .5F);
        p.serverLevel().playSound(null, base, SoundEvents.DEEPSLATE_PLACE, SoundSource.PLAYERS, 1, .5F);
        return c;
    }

    /** Places the next cells of a rising construct, shoving whatever stands in them out of the way first. */
    private static void grow(Construct c) {
        for (int n = 0; n < c.perTick && !c.queue.isEmpty(); n++) {
            BlockPos cell = c.queue.remove(0);
            Vec3 push = Vec3.atLowerCornerOf(c.facing.getNormal());
            for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, new AABB(cell).inflate(.02))) {
                // Only a construct that hurts (a pillar) marks what it hit: a wall's rise must leave its shove a clean slate.
                boolean strike = e != c.owner && c.damage > 0 && ExpansionSkills.hostile(c.owner, e) && c.struck.add(e.getUUID());
                // A boss is hurt but stays put, and the construct stops against it.
                boolean fixed = DensityService.immovable(e);
                if (c.shape == Shape.PILLAR && c.facing == Direction.UP) {
                    // Whatever stands on a rising pillar rides it up, and is thrown off the top.
                    if (!fixed) carry(e, new Vec3(e.getX(), cell.getY() + 1.02, e.getZ()));
                    if (strike) StyleHits.hurt(e, c.owner.damageSources().playerAttack(c.owner), c.damage);
                } else {
                    Vec3 to = e.position().add(push.multiply(1.05, 0, 1.05)).add(0, c.facing.getAxis().isVertical() ? push.y * 1.05 : 0, 0);
                    if (!fixed && com.jayptucker.heroesevolved.speed.SpeedService.safe(e, to)) carry(e, to);
                    if (strike) {
                        StyleHits.hurt(e, c.owner.damageSources().playerAttack(c.owner), c.damage);
                        if (!fixed) StyleHits.shove(e, push.scale(1.1).add(0, .35, 0));
                    }
                }
            }
            if (!put(c, cell, (int) (c.until - c.level.getGameTime()) + 60)) {
                // Something in the way (a wall, a body that wouldn't move): this line of the construct stops here.
                if (c.shape == Shape.PILLAR) c.queue.clear();
                continue;
            }
            c.cells.add(cell);
            CELLS.put(new Key(c.level, cell), c);
            DensityService.bankEarth(c.owner, 1);
            Rocks.batted(c.owner, cell);
            if (c.grown++ % 2 == 0) GeoMoves.dust(c.level, c.block, Vec3.atCenterOf(cell), 4, .45);
        }
        if (c.queue.isEmpty() && c.shape == Shape.PILLAR && !c.cells.isEmpty() && !c.quiet) launch(c);
    }

    /** A pillar has finished rising: whatever stands on top is thrown up off it. */
    private static void launch(Construct c) {
        if (c.facing != Direction.UP) return;
        BlockPos top = c.cells.get(c.cells.size() - 1);
        for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, new AABB(top.above()).inflate(.3, .6, .3))) {
            if (e == c.owner || DensityService.immovable(e) || com.jayptucker.heroesevolved.team.Allies.spares(c.owner, e)) continue;
            double up = .9 + .1 * c.cells.size();
            e.setDeltaMovement(c.over.x, up, c.over.z);
            e.hurtMarked = true;
            if (e instanceof ServerPlayer player) {
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
            }
        }
        c.level.playSound(null, top, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1, .6F);
    }

    /** A shoved wall moves one block along its facing, climbing a step or dropping a little as the ground goes. */
    private static void step(Construct c) {
        Vec3 push = Vec3.atLowerCornerOf(c.facing.getNormal());
        List<BlockPos> next = new ArrayList<>();
        Map<Long, Integer> drop = new HashMap<>();
        // Work column by column, so each column follows its own ground.
        Map<Long, List<BlockPos>> columns = new HashMap<>();
        for (BlockPos cell : c.cells) columns.computeIfAbsent(BlockPos.asLong(cell.getX(), 0, cell.getZ()), k -> new ArrayList<>()).add(cell);
        for (List<BlockPos> column : columns.values()) {
            BlockPos bottom = column.stream().min((a, b) -> a.getY() - b.getY()).orElseThrow().relative(c.facing);
            int dy = 0;
            if (!replaceable(c.level, bottom)) dy = replaceable(c.level, bottom.above()) ? 1 : 99;
            else if (replaceable(c.level, bottom.below())) dy = replaceable(c.level, bottom.below(2)) ? -2 : -1;
            if (dy == 99) continue;
            for (BlockPos cell : column) next.add(cell.relative(c.facing).above(dy));
        }
        for (BlockPos cell : List.copyOf(c.cells)) { CELLS.remove(new Key(c.level, cell)); TemporaryBlocks.restore(c.level, cell, null); }
        c.cells.clear();
        for (BlockPos cell : next) {
            for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, new AABB(cell).inflate(.05))) {
                if (e == c.owner) continue;
                if (ExpansionSkills.hostile(c.owner, e) && c.struck.add(e.getUUID()))
                    StyleHits.hurt(e, c.owner.damageSources().playerAttack(c.owner), c.damage);
                if (DensityService.immovable(e)) continue;
                Vec3 to = e.position().add(push.scale(1.2));
                if (com.jayptucker.heroesevolved.speed.SpeedService.safe(e, to)) carry(e, to);
                StyleHits.shove(e, push.scale(1.3).add(0, .4, 0));
            }
            if (put(c, cell, 200)) { c.cells.add(cell); CELLS.put(new Key(c.level, cell), c); }
        }
        if (!c.cells.isEmpty()) {
            Vec3 mid = Vec3.atBottomCenterOf(c.cells.get(c.cells.size() / 2));
            GeoMoves.dust(c.level, c.block, mid, 10, 1.2);
            c.level.playSound(null, BlockPos.containing(mid), SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1, .5F);
            EarthGeometry.show(c.level, Piece.EARTH_SHOVE, mid, mid.add(push), c.cells.size(), null, c.block);
            DensityService.bankEarth(c.owner, c.cells.size());
        }
        if (++c.steps >= SHOVE_STEPS || c.cells.isEmpty()) c.until = c.level.getGameTime();
    }

    private static boolean replaceable(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty();
    }

    private static final Map<Construct, List<BlockPos>> BOXED = new HashMap<>();
    /** Jack-in-the-Box: back down it goes, and it waits there. */
    private static void down(Construct c) {
        if (now(c.owner) % 2 != 0) return;
        List<BlockPos> box = BOXED.computeIfAbsent(c, k -> List.copyOf(k.cells));
        BlockPos top = c.cells.remove(c.cells.size() - 1);
        CELLS.remove(new Key(c.level, top));
        TemporaryBlocks.restore(c.level, top, null);
        if (!c.cells.isEmpty()) return;
        c.sprung = true;
        c.until = c.level.getGameTime() + 400;
        c.struck.clear();
        CONSTRUCTS.remove(c); CONSTRUCTS.add(c);
        BOXED.put(c, box);
    }
    /** Somebody has come to stand on it: up it comes, once. */
    private static void wait(Construct c) {
        List<BlockPos> box = BOXED.get(c);
        if (box == null) { c.until = 0; return; }
        for (LivingEntity t : c.level.getEntitiesOfClass(LivingEntity.class, new AABB(box.get(0)).inflate(.1), t -> t.isAlive() && t.onGround() && ExpansionSkills.hostile(c.owner, t))) {
            BOXED.remove(c);
            c.jack = false;
            c.perTick = 2;
            c.damage *= 1.3F;
            c.queue.addAll(box);
            c.until = c.level.getGameTime() + 80;
            c.level.playSound(null, box.get(0), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.2F, .5F);
            c.level.playSound(null, box.get(0), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 1, .6F);
            return;
        }
    }

    /** A construct falls apart from the top down, a block a tick, putting back what was there. */
    private static void crumble(Construct c) {
        c.crumbling = true;
        if (c.cells.isEmpty()) return;
        int n = c.shape == Shape.PILLAR ? 1 : Math.max(1, c.cells.size() / 4);
        for (int i = 0; i < n && !c.cells.isEmpty(); i++) {
            BlockPos cell = c.cells.remove(c.cells.size() - 1);
            CELLS.remove(new Key(c.level, cell));
            TemporaryBlocks.restore(c.level, cell, null);
            GeoMoves.dust(c.level, c.block, Vec3.atCenterOf(cell), 6, .4);
            if (c.level.getRandom().nextInt(3) == 0)
                c.level.playSound(null, cell, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, .7F, .6F);
        }
    }

    /** A boulder struck a block: if it is one of the earth's own constructs, the construct breaks. */
    static void struck(ServerPlayer by, BlockPos pos, float growth) {
        Construct c = CELLS.get(new Key(by.serverLevel(), pos));
        if (c != null && growth >= .9F) c.until = by.serverLevel().getGameTime();
    }

    /** Breaks a whole construct at once (a shockwave, a boulder): it crumbles from the top down. */
    public static boolean shatter(ServerLevel level, BlockPos pos) {
        Construct c = CELLS.get(new Key(level, pos));
        if (c == null) return false;
        c.until = level.getGameTime();
        return true;
    }

    // ------------------------------------------------------------------
    // Earth Surf (the Listener lane's travel)
    // ------------------------------------------------------------------

    private static final ResourceLocation SURF_STEP = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "earth_surf_step");
    private static final ResourceLocation SURF_SPEED = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "earth_surf_speed");
    private record Surf(ServerPlayer player, long until, int tier, Set<UUID> struck) {}

    public static boolean surfing(ServerPlayer p) { return SURFS.containsKey(p.getUUID()); }

    /** Earth Surf: a wave of ground carries you along at speed for six seconds; anyone in your way is bowled over. */
    public static boolean surf(ServerPlayer p, int tier) {
        if (SURFS.remove(p.getUUID()) != null) { endSurf(p); return true; }
        if (DensityService.footing(p) == null || !p.onGround()) { p.displayClientMessage(Component.translatable("density.heroesevolved.need_ground"), true); return false; }
        SURFS.put(p.getUUID(), new Surf(p, now(p) + 120, tier, new HashSet<>()));
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(SURF_SPEED, .6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        AttributeInstance step = p.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) step.addOrUpdateTransientModifier(new AttributeModifier(SURF_STEP, 1, AttributeModifier.Operation.ADD_VALUE));
        ArmPosePayload.show(p, ArmPose.EARTH_SURF, 12);
        EarthGeometry.show(p.serverLevel(), Piece.EARTH_SURF, p.position(), p.position(), 1, p, DensityService.footing(p));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.2F, .6F);
        return true;
    }

    private static void endSurf(ServerPlayer p) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SURF_SPEED);
        AttributeInstance step = p.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) step.removeModifier(SURF_STEP);
    }

    private static void tickSurfs(long now) {
        for (Surf s : List.copyOf(SURFS.values())) {
            ServerPlayer p = s.player;
            if (now >= s.until || p.isRemoved() || !p.isAlive() || p.isPassenger()) { SURFS.remove(p.getUUID()); endSurf(p); continue; }
            BlockState ground = DensityService.footing(p);
            if (now % 10 == 0) {
                ArmPosePayload.show(p, ArmPose.EARTH_SURF, 14);
                EarthGeometry.show(p.serverLevel(), Piece.EARTH_SURF, p.position(), p.position(), 1, p, ground == null ? p.serverLevel().getBlockState(p.blockPosition().below()) : ground);
            }
            if (now % 4 == 0 && ground != null) GeoMoves.dust(p.serverLevel(), ground, p.position().add(0, .1, 0), 4, .5);
            Vec3 move = p.position().subtract(p.xo, p.yo, p.zo).multiply(1, 0, 1);
            if (move.lengthSqr() > 1.0E-4) DensityService.bankEarth(p, move.length());
            for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(.8),
                    t -> t != p && ExpansionSkills.hostile(p, t) && !s.struck.contains(t.getUUID()))) {
                s.struck.add(t.getUUID());
                StyleHits.hurt(t, p.damageSources().playerAttack(p), GeoMoves.damage(p, 5));
                Vec3 along = move.lengthSqr() < 1.0E-4 ? forward(p.getYRot()) : move.normalize();
                StyleHits.shove(t, along.scale(.9).add(0, .5, 0));
            }
        }
    }

    // ------------------------------------------------------------------
    // Tick and world events
    // ------------------------------------------------------------------

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (Construct c : List.copyOf(CONSTRUCTS)) {
            if (c.owner.isRemoved() && !c.crumbling) c.until = Math.min(c.until, c.level.getGameTime());
            long time = c.level.getGameTime();
            if (c.delay > 0) { c.delay--; continue; }
            if (!c.queue.isEmpty() && time < c.until) grow(c);
            else if (c.shoving && time < c.until && (time % SHOVE_EVERY == 0)) step(c);
            if (c.jack && !c.sprung && c.queue.isEmpty() && !c.cells.isEmpty()) { down(c); continue; }
            if (c.jack && c.sprung && c.queue.isEmpty() && c.cells.isEmpty() && time < c.until) { wait(c); continue; }
            if (time >= c.until) crumble(c);
            if (c.crumbling && c.cells.isEmpty()) { CONSTRUCTS.remove(c); BOXED.remove(c); c.queue.clear(); }
        }
        tickSurfs(now);
        CUSHIONS.values().removeIf(until -> until <= now);
    }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    /** A construct block broken by hand crumbles, and gives nothing: the earth goes back where it came from. */
    /** True while the earth places one of its own blocks (see {@link #put}). */
    private static boolean placing;

    /**
     * Places one construct block. The placement's permission check posts a break event at the cell; when that cell is
     * already another construct's (a pillar in a shoved wall's path), {@link #broken} must not crumble it: the earth
     * already there simply blocks the new block.
     */
    private static boolean put(Construct c, BlockPos cell, int ticks) {
        placing = true;
        try { return TemporaryBlocks.place(c.level, cell, c.block, ticks, c.owner); }
        finally { placing = false; }
    }

    @SubscribeEvent public static void broken(BlockEvent.BreakEvent event) {
        if (placing || !(event.getLevel() instanceof ServerLevel level)) return;
        Construct c = CELLS.remove(new Key(level, event.getPos()));
        if (event.getPlayer() instanceof ServerPlayer digger) Plates.dug(digger, event.getPos());
        if (c == null) return;
        event.setCanceled(true);
        c.cells.remove(event.getPos());
        TemporaryBlocks.restore(level, event.getPos(), null);
        GeoMoves.dust(level, c.block, Vec3.atCenterOf(event.getPos()), 8, .4);
    }

    /** An explosion breaks constructs without dropping them. */
    @SubscribeEvent public static void blast(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        event.getAffectedBlocks().removeIf(pos -> {
            Construct c = CELLS.remove(new Key(level, pos));
            if (c == null) return false;
            c.cells.remove(pos);
            TemporaryBlocks.restore(level, pos, null);
            return true;
        });
    }

    static void forget(ServerPlayer p) {
        for (Construct c : CONSTRUCTS) if (c.owner == p) { c.queue.clear(); c.until = Math.min(c.until, c.level.getGameTime()); }
        if (SURFS.remove(p.getUUID()) != null) endSurf(p);
        CUSHIONS.remove(p.getUUID());
    }

    static void clear() {
        for (Construct c : List.copyOf(CONSTRUCTS)) for (BlockPos cell : c.cells) TemporaryBlocks.restore(c.level, cell, null);
        for (Surf s : List.copyOf(SURFS.values())) endSurf(s.player);
        CONSTRUCTS.clear(); CELLS.clear(); BOXED.clear(); SURFS.clear(); CUSHIONS.clear();
    }
}
