package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.network.TemporalProjectilePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.weapons.Jamming;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * The machine side of current, folded into Electrokinesis's tree when Technopathy was retired (25 November 2026) and fitted to
 * the line in December:
 *
 * <ul>
 *   <li><b>Remote Hand</b> ({@link #REMOTE_HAND}): a bolt at a lever, button, door, trapdoor, gate or copper bulb works it; at a
 *   conductor, current runs through it to every control it touches.</li>
 *   <li><b>Kill Switch</b> ({@link #KILL_SWITCH}): a powered machine shuts off for five seconds ({@link GridDisruption#stall}); a
 *   dead Ability Dampener drops its field.</li>
 *   <li><b>Dead Trigger</b> ({@link #DEAD_TRIGGER}): a shock fries a TaCZ gun in the hand of anyone on the line ({@link Jamming}).</li>
 *   <li><b>Return to Sender</b> ({@link #RETURN_TO_SENDER}): a shot that crosses the line is caught, and goes back to whoever
 *   sent it.</li>
 * </ul>
 *
 * Every device is worked through the same probes a hand would pass ({@link #permitted}: build rights, then
 * {@link WorldMutationPolicy#mayUse}). No {@code BreakEvent} is posted.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ElectroMachines {
    public static final String REMOTE_HAND = "electrokinesis_remote_hand", KILL_SWITCH = "electrokinesis_kill_switch",
            DEAD_TRIGGER = "electrokinesis_dead_trigger", RETURN_TO_SENDER = "electrokinesis_return_to_sender";
    /** Kill Switch's dead time, a jam's length, and how many controls a struck conductor reaches. */
    public static final int KILL_TICKS = 100, JAM_TICKS = 60, MAX_CONTROLS = 6;
    /** How near the line a shot has to pass to be caught. */
    public static final double CATCH = .9;

    private static final Map<LivingEntity, Long> JAMS = new WeakHashMap<>();
    private static final Set<Projectile> TURNED = Collections.newSetFromMap(new WeakHashMap<>());

    private ElectroMachines() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }

    // ------------------------------------------------------------------ Remote Hand and Kill Switch

    /** Doors, gates and trapdoors open and close; levers and buttons switch; copper bulbs light. */
    public static boolean isControl(BlockState s) {
        Block b = s.getBlock();
        return b instanceof LeverBlock || b instanceof ButtonBlock || b instanceof DoorBlock
                || b instanceof TrapDoorBlock || b instanceof FenceGateBlock || b instanceof CopperBulbBlock;
    }
    private static BooleanProperty property(BlockState s) {
        if (s.hasProperty(BlockStateProperties.OPEN)) return BlockStateProperties.OPEN;
        if (s.getBlock() instanceof CopperBulbBlock) return BlockStateProperties.LIT;
        return BlockStateProperties.POWERED;
    }
    private static boolean value(BlockState s) { return isControl(s) && s.getValue(property(s)); }
    /** A door is worked from its lower half. */
    private static BlockPos canonical(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos.immutable();
    }
    /** Current runs through it: the one question is {@link Conduction#conductive}. */
    private static boolean conductor(BlockState s) { return Conduction.conductive(s); }

    /**
     * A bolt ended on a block. Remote Hand works a control, or every control the struck conductor's network touches: whatever
     * most of them are, they become the other. True when it worked something, so the ordinary charge into the block is skipped.
     */
    public static boolean struck(ServerPlayer p, BlockHitResult hit) {
        ServerLevel level = p.serverLevel();
        BlockPos pos = canonical(level, hit.getBlockPos());
        if (!level.hasChunkAt(pos) || !has(p, REMOTE_HAND)) return false;
        return toggle(p, level, pos, hit.getLocation());
    }

    /** Works the control at {@code pos}, or those the conductor there touches. Also what a closing does to a block on the line. */
    static boolean toggle(ServerPlayer p, ServerLevel level, BlockPos at, Vec3 from) {
        BlockPos pos = canonical(level, at);
        BlockState state = level.getBlockState(pos);
        if (isControl(state)) {
            boolean worked = operate(p, level, pos, !value(state));
            if (worked) device(level, pos, false);
            return worked;
        }
        if (!conductor(state)) return false;
        List<BlockPos> network = Conduction.network(level, pos).blocks();
        Set<BlockPos> controls = new LinkedHashSet<>();
        for (BlockPos node : network) for (Direction d : Direction.values()) {
            BlockPos near = node.relative(d);
            if (level.hasChunkAt(near) && isControl(level.getBlockState(near))) controls.add(canonical(level, near));
        }
        List<BlockPos> near = controls.stream().sorted(Comparator.comparingDouble(c -> c.distSqr(pos))).limit(MAX_CONTROLS).toList();
        boolean on = near.stream().filter(c -> value(level.getBlockState(c))).count() * 2 <= near.size();
        int worked = 0; Vec3 previous = from;
        for (BlockPos control : near) {
            if (!operate(p, level, control, on)) continue;
            Vec3 point = Vec3.atCenterOf(control).add(0, .53, 0);
            ElectroGeometry.show(level, Piece.ELECTRO_THREAD, previous, point, .8, null, Math.min(30, 2 + worked * 2));
            device(level, control, false);
            previous = point; worked++;
        }
        return worked > 0;
    }

    /** Kill Switch: whether the machine at {@code pos} went dark. */
    static boolean kill(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        // stall asks mayUse itself, so the right-click is posted once.
        if (!level.hasChunkAt(pos) || !GridDisruption.isMachine(level, pos) || !p.mayBuild() || !GridDisruption.stall(p, level, pos, KILL_TICKS)) return false;
        device(level, pos, true);
        level.playSound(null, pos, ModSounds.ELECTRO_POWER_DOWN.get(), SoundSource.BLOCKS, .8F, 1.1F);
        level.playSound(null, pos, ModSounds.ELECTRO_FRY.get(), SoundSource.BLOCKS, .5F, 1.1F);
        return true;
    }

    /** The device the current reached: its edges light (worked) or go dark from the top down (killed). */
    private static void device(ServerLevel level, BlockPos pos, boolean killed) {
        ElectroGeometry.show(level, Piece.ELECTRO_DEVICE, Vec3.atCenterOf(pos), Vec3.atCenterOf(pos), killed ? 2 : 1, null);
    }

    /** Flips a control the way a hand would, through every protection a hand passes. True if it now reads {@code desired}. */
    public static boolean operate(ServerPlayer p, ServerLevel level, BlockPos target, boolean desired) {
        if (!level.hasChunkAt(target)) return false;
        BlockPos pos = canonical(level, target); BlockState s = level.getBlockState(pos);
        if (!isControl(s) || value(s) == desired || !permitted(p, level, pos)) return false;
        if (s.getBlock() instanceof DoorBlock && (!level.hasChunkAt(pos.above()) || !permitted(p, level, pos.above()))) return false;
        // Never close a door, gate or trapdoor on anyone standing in it.
        if (!desired && s.hasProperty(BlockStateProperties.OPEN) && occupied(level, pos)) return false;
        if (s.getBlock() instanceof LeverBlock lever) lever.pull(s, level, pos, p);
        else if (s.getBlock() instanceof ButtonBlock button) { if (desired) button.press(s, level, pos, p); else return false; }
        else if (s.getBlock() instanceof DoorBlock door) door.setOpen(p, level, s, pos, desired);
        else {
            level.setBlock(pos, s.setValue(property(s), desired), 3);
            if (s.getBlock() instanceof ButtonBlock) {
                Direction support = s.getValue(BlockStateProperties.ATTACH_FACE) == AttachFace.FLOOR ? Direction.DOWN
                        : s.getValue(BlockStateProperties.ATTACH_FACE) == AttachFace.CEILING ? Direction.UP
                        : s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
                level.updateNeighborsAt(pos.relative(support), s.getBlock());
            }
            level.gameEvent(p, desired ? GameEvent.BLOCK_ACTIVATE : GameEvent.BLOCK_DEACTIVATE, pos);
            level.playSound(null, pos, desired ? SoundEvents.COPPER_BULB_TURN_ON : SoundEvents.COPPER_BULB_TURN_OFF, SoundSource.BLOCKS, .7F, 1.3F);
        }
        return value(level.getBlockState(pos)) == desired;
    }

    /**
     * What a hand would have to pass to use this block: {@link WorldMutationPolicy#mayUse} (the one question: the
     * player's own world, height, border, spawn protection, the right-click claim mods cancel; it tells the player why it
     * refused), plus build rights, so adventure mode works no device (mayUse alone would allow it). Never posts a
     * {@code BreakEvent}.
     */
    public static boolean permitted(ServerPlayer p, ServerLevel level, BlockPos pos) {
        return p.mayBuild() && WorldMutationPolicy.mayUse(p, level, pos);
    }

    private static boolean occupied(ServerLevel level, BlockPos pos) {
        AABB box = new AABB(pos).inflate(.1).expandTowards(0, level.getBlockState(pos).getBlock() instanceof DoorBlock ? 1 : 0, 0);
        return !level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive).isEmpty();
    }

    // ------------------------------------------------------------------ Dead Trigger

    /** An electrokinetic shock landed on {@code target}: Dead Trigger jams the gun in the hand of anyone on the line. */
    public static void jolted(ServerPlayer p, LivingEntity target) {
        if (!target.isAlive() || !has(p, DEAD_TRIGGER) || !Circuit.on(p, target) || !ElectroService.hostile(p, target)) return;
        if (!Jamming.jam(target, JAM_TICKS, p)) return;
        boolean fresh = !JAMS.containsKey(target);
        JAMS.put(target, target.level().getGameTime() + JAM_TICKS);
        if (fresh && target.level() instanceof ServerLevel level) {
            ElectroGeometry.show(level, Piece.ELECTRO_JAM, target.position(), target.position(), 1, target);
            level.playSound(null, target.blockPosition(), ModSounds.ELECTRO_FRY.get(), SoundSource.PLAYERS, .7F, 1.1F);
        }
    }

    // ------------------------------------------------------------------ Return to Sender

    /** Whether this line's owner sends shots back (Return to Sender learned, power still answering). */
    private static boolean returns(ServerPlayer owner) { return PowerRules.canAct(owner) && has(owner, RETURN_TO_SENDER); }

    /**
     * The way a caught shot should go back: at its shooter's eyes when they are alive, in this world, not the line's
     * owner, and in clear sight of where it was caught; otherwise null (the line just throws it away).
     */
    public static @Nullable Vec3 returnPath(ServerPlayer owner, @Nullable Entity shooter, Vec3 from) {
        if (!(shooter instanceof LivingEntity living) || shooter == owner || !living.isAlive() || shooter.level() != owner.level()) return null;
        Vec3 eye = living.getEyePosition();
        if (eye.distanceToSqr(from) < .25 || !ElectroService.visible(owner, from, eye)) return null;
        return eye.subtract(from).normalize();
    }

    /**
     * Turns {@code shot} at {@code at} back along its return path (or straight back the way it came), and makes it the
     * owner's. A fast round's new course is sent to the clients that draw it.
     */
    private static void turn(ServerLevel level, ServerPlayer owner, Projectile shot, Vec3 at) {
        Vec3 velocity = shot.getDeltaMovement();
        double speed = Math.max(.6, velocity.length());
        Vec3 direction = returnPath(owner, shot.getOwner(), at);
        if (direction == null) direction = velocity.lengthSqr() < 1e-6 ? at.subtract(owner.getEyePosition()).normalize() : velocity.normalize().reverse();
        TURNED.add(shot);
        shot.setPos(at); shot.setOwner(owner);
        shot.setDeltaMovement(direction.scale(speed)); shot.hurtMarked = true; shot.hasImpulse = true;
        if (PowerWeapons.isBullet(shot))
            PacketDistributor.sendToPlayersTrackingEntity(shot, new TemporalProjectilePayload(shot.getId(), 1, shot.position(),
                    shot.getDeltaMovement(), direction, false));
        ElectroGeometry.show(level, Piece.ELECTRO_ARC, at, at.add(direction.scale(3.2)), .7, null);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, .6F, 1.8F);
    }

    /**
     * Fast shots cross the line between two ticks, so each one's step is tested against every open line whose owner returns
     * shots (three hooks: here, {@link #impact} and TaCZ's pre-hurt in {@code TaczLink}). True if it was caught.
     */
    public static boolean screenCatch(ServerLevel level, Entity entity, Vec3 from, Vec3 to) {
        if (!(entity instanceof Projectile shot) || shot.isRemoved() || TURNED.contains(shot)) return false;
        for (Circuit c : Circuit.all()) {
            ServerPlayer owner = c.p;
            if (c.level != level || shot.getOwner() == owner || shot.getOwner() != null && shot.getOwner().isAlliedTo(owner) || !returns(owner)) continue;
            List<Vec3> line = Circuit.path(owner);
            for (int i = 1; i < line.size(); i++) {
                Vec3 at = crossing(from, to, line.get(i - 1), line.get(i), CATCH);
                // Never through a wall: the shot must reach the line this step.
                if (at == null || level.clip(new ClipContext(from, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shot)).getType() != HitResult.Type.MISS) continue;
                turn(level, owner, shot, at);
                return true;
            }
        }
        return false;
    }

    /** Where the step {@code from}-{@code to} passes within {@code near} of the segment {@code a}-{@code b}, or null. */
    static @Nullable Vec3 crossing(Vec3 from, Vec3 to, Vec3 a, Vec3 b, double near) {
        Vec3 u = to.subtract(from), v = b.subtract(a), w = from.subtract(a);
        double uu = u.lengthSqr(), uv = u.dot(v), vv = v.lengthSqr(), uw = u.dot(w), vw = v.dot(w), d = uu * vv - uv * uv;
        if (uu < 1e-9 || vv < 1e-9) return null;
        double s = d < 1e-9 ? 0 : Math.clamp((uv * vw - vv * uw) / d, 0, 1);
        double t = Math.clamp((uv * s + vw) / vv, 0, 1);
        s = Math.clamp((uv * t - uw) / uu, 0, 1);
        Vec3 at = from.add(u.scale(s));
        return at.distanceToSqr(a.add(v.scale(t))) <= near * near ? at : null;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void projectileTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Projectile shot) || !(shot.level() instanceof ServerLevel level)) return;
        if (shot.getDeltaMovement().lengthSqr() < .01) return;
        screenCatch(level, shot, shot.position(), shot.position().add(shot.getDeltaMovement()));
    }

    @SubscribeEvent public static void impact(ProjectileImpactEvent event) {
        if (event.getProjectile().level() instanceof ServerLevel level && event.getRayTraceResult().getType() != HitResult.Type.MISS
                && screenCatch(level, event.getProjectile(), event.getProjectile().position(), event.getRayTraceResult().getLocation()))
            event.setCanceled(true);
    }

    // ------------------------------------------------------------------ Lifecycle

    public static void tick(MinecraftServer server) {
        // A jammed gun keeps spitting sparks while it lasts.
        for (var entry : List.copyOf(JAMS.entrySet())) {
            LivingEntity target = entry.getKey();
            if (!target.isAlive() || target.isRemoved() || !Jamming.jammed(target) || target.level().getGameTime() > entry.getValue()) {
                JAMS.remove(target); continue;
            }
            if (target.level() instanceof ServerLevel level && target.tickCount % 10 == 0)
                ElectroGeometry.show(level, Piece.ELECTRO_JAM, target.position(), target.position(), 1, target);
        }
    }

    public static void forget(ServerPlayer p) { JAMS.remove(p); }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { JAMS.clear(); TURNED.clear(); }
}
