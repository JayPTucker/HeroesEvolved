package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.mixin.JumpingAccess;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * Getting around by asking. <b>Ask Nicely:</b> anything that can be ridden lets them, saddle or not, and goes where they're thinking.
 * <b>Somebody Knows the Way:</b> read one deep and there's a line of lamplight on the ground to its bed, its hive, its herd or its
 * village. <b>As the Crow Flies:</b> what a bird has seen while they were in it stays on their map.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TelepathyTravel {
    public static final int WAY_LEVEL = 6, CROW_LEVEL = 10;
    /** How long the line's good for, how much of it lies in front of them at a time, how near is there; one stretch, and how long it's lit. */
    public static final int GOOD_FOR = 6000, LIT = 70, AGAIN = 60;
    public static final double AHEAD = 24, THERE = 5, STRETCH = 2;
    private TelepathyTravel() {}

    // ---- Somebody Knows the Way
    /** Where {@code t} would go if it were going home, or null. */
    static Vec3 home(ServerPlayer p, LivingEntity t) {
        ServerLevel level = p.serverLevel();
        if (t instanceof AbstractVillager) {
            for (var memory : List.of(MemoryModuleType.HOME, MemoryModuleType.MEETING_POINT, MemoryModuleType.JOB_SITE))
                if (t.getBrain().hasMemoryValue(memory)) {
                    GlobalPos at = t.getBrain().getMemory(memory).orElse(null);
                    if (at != null && at.dimension() == level.dimension()) return Vec3.atBottomCenterOf(at.pos());
                }
            return Villages.nearestBell(level, t.blockPosition(), 160).map(Vec3::atBottomCenterOf).orElse(null);
        }
        if (t instanceof Bee bee) { BlockPos hive = bee.getHivePos(); return hive == null ? null : Vec3.atBottomCenterOf(hive); }
        if (t instanceof TamableAnimal pet && pet.isTame()) return pet.getOwner() == null || pet.getOwner() == p || pet.getOwner().level() != level ? null : pet.getOwner().position();
        if (!(t instanceof Animal)) return null;
        // Wherever most of the others are.
        List<Animal> kin = level.getEntitiesOfClass(Animal.class, t.getBoundingBox().inflate(96, 32, 96), o -> o != t && o.getType() == t.getType() && o.distanceToSqr(t) > 16 * 16);
        Animal best = null; int most = 1;
        for (Animal a : kin) { int n = (int) kin.stream().filter(o -> o.distanceToSqr(a) < 12 * 12).count(); if (n > most) { most = n; best = a; } }
        if (best != null) return best.position();
        return Villages.nearestBell(level, t.blockPosition(), 128).map(Vec3::atBottomCenterOf).orElse(null);
    }
    static boolean way(ServerPlayer p, LivingEntity t) {
        if (TelepathyMoves.level(p) < WAY_LEVEL) return false;
        Vec3 at = home(p, t);
        if (at == null || at.subtract(p.position()).horizontalDistance() < THERE * 2) return false;
        Way was = Casts.running(p, Way.class);
        if (was != null) was.stop();
        TelepathyMoves.go(new Way(p, at));
        TelepathyMoves.say(p, "telepathy.heroesevolved.knows_the_way", t.getName(), Math.round(at.distanceTo(p.position())));
        return true;
    }
    static final class Way extends TelepathyMoves.Out {
        final Vec3 at;
        Way(ServerPlayer p, Vec3 at) { super(p); this.at = at; }
        @Override protected boolean tick() {
            if (age % AGAIN == 1) lay(p, line(p, p.position(), at, AHEAD));
            if (at.subtract(p.position()).horizontalDistance() > THERE) return age < GOOD_FOR;
            TelepathyMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.4F);
            return false;
        }
    }

    /** From one place toward another over the ground as it lies, a stretch at a time, and no more than {@code most} blocks of it. */
    static List<Vec3> line(ServerPlayer p, Vec3 from, Vec3 to, double most) {
        ServerLevel level = p.serverLevel();
        Vec3 way = to.subtract(from).multiply(1, 0, 1);
        double far = Math.min(most, way.length());
        List<Vec3> out = new ArrayList<>();
        if (far < 1) return out;
        way = way.normalize();
        double y = from.y;
        for (double d = 1; d <= far + .01; d += STRETCH) {
            Vec3 at = new Vec3(from.x + way.x * d, y + 3, from.z + way.z * d);
            if (!level.hasChunkAt(BlockPos.containing(at))) break;
            var hit = level.clip(new ClipContext(at, at.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
            // Into a hill: over the top of it, if that's not far.
            if (hit.isInside()) { at = at.add(0, 6, 0); hit = level.clip(new ClipContext(at, at.add(0, -18, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p)); }
            if (hit.isInside()) break;
            y = hit.getLocation().y;
            out.add(new Vec3(at.x, y + .04, at.z));
        }
        return out;
    }
    /** For one pair of eyes. How many stretches of it there were. */
    static int lay(ServerPlayer viewer, List<Vec3> line) {
        for (int i = 0; i + 1 < line.size(); i++) TelepathyGeometry.showTo(viewer, Piece.MIND_WAY, line.get(i), line.get(i + 1), 1, null, i);
        return line.size() - 1;
    }
    /** The same line, lit again as often as it goes out. */
    static void lay(ServerPlayer viewer, List<Vec3> line, int more) { TelepathyMoves.go(new Laid(viewer, line, more)); }
    private static final class Laid extends TelepathyMoves.Out {
        final List<Vec3> line; final int more;
        Laid(ServerPlayer p, List<Vec3> line, int more) { super(p); this.line = line; this.more = more; }
        /** Whoever is looking at it needn't have done it. */
        @Override protected boolean allowed() { return !p.isRemoved() && !p.isSpectator(); }
        @Override protected void open() { lay(p, line); }
        @Override protected boolean tick() { if (age % AGAIN == 0) lay(p, line); return age < AGAIN * more; }
    }

    // ---- Ask Nicely
    /** Anything there's room on, that nobody's on, and that isn't somebody else's. */
    static boolean asks(ServerPlayer p, Mob m) {
        if (!(m instanceof Saddleable || m instanceof AbstractHorse) || !m.isAlive() || m.isBaby() || m.isVehicle() || m.isPassenger() || p.isPassenger()) return false;
        if (m instanceof OwnableEntity o && o.getOwnerUUID() != null && !o.getOwnerUUID().equals(p.getUUID()) && !Allies.allied(p, m)) return false;
        // One with a saddle on already knows what it's for.
        return !(m instanceof Saddleable s && s.isSaddled());
    }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void ask(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !(event.getTarget() instanceof Mob m)) return;
        if (p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || !asks(p, m) || !TelepathyMoves.mine(p)) return;
        if (!ride(p, m)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
    static boolean ride(ServerPlayer p, Mob m) {
        if (!p.startRiding(m, true)) return false;
        TelepathyMoves.go(new Riding(p, m));
        Reads.read(p, m, Reads.READ);
        TelepathyMoves.sound(p, m.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, .9F);
        TelepathyMoves.say(p, "telepathy.heroesevolved.ask_nicely", m.getName());
        return true;
    }
    /** It goes where they look, for as long as they're thinking of going there. */
    static final class Riding extends TelepathyMoves.Out {
        final Mob m;
        private final Goal carries = new Goal() {
            { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
            @Override public boolean canUse() { return p.getVehicle() == m; }
            @Override public boolean isInterruptable() { return false; }
        };
        Riding(ServerPlayer p, Mob m) { super(p); this.m = m; }
        @Override protected void open() { m.goalSelector.addGoal(-1, carries); }
        @Override protected boolean tick() {
            if (p.getVehicle() != m || !m.isAlive()) return false;
            m.getNavigation().stop();
            if (m.getTarget() != null) m.setTarget(null);
            m.setYRot(p.getYRot()); m.setYBodyRot(p.getYRot()); m.setYHeadRot(p.getYRot()); m.setXRot(p.getXRot() * .5F);
            Vec3 want = TelepathyMoves.forward(p).scale(p.zza).add(new Vec3(1, 0, 0).yRot((float) Math.toRadians(-p.getYRot())).scale(p.xxa));
            if (want.lengthSqr() > .01) {
                Vec3 to = m.position().add(want.normalize().scale(3));
                m.getMoveControl().setWantedPosition(to.x, to.y, to.z, m instanceof AbstractHorse ? 1.6 : m instanceof Strider ? 1.8 : 1.7);
            }
            if (m.onGround() && ((JumpingAccess) p).heroes$jumping()) m.getJumpControl().jump();
            return true;
        }
        @Override protected void end() { m.goalSelector.removeGoal(carries); }
    }

    // ---- As the Crow Flies
    /** One look down out of a bird: a slice of every map they've got on them, as if they'd been there holding it. */
    static void crow(ServerPlayer p, LivingEntity bird, long tick) {
        if (TelepathyMoves.level(p) < CROW_LEVEL || !Links.winged(bird) || !(bird.level() instanceof ServerLevel level)) return;
        FakePlayer eyes = null;
        for (var stack : p.getInventory().items) {
            if (!(stack.getItem() instanceof MapItem map)) continue;
            MapItemSavedData data = MapItem.getSavedData(stack, level);
            if (data == null || data.locked || data.dimension != level.dimension()) continue;
            if (eyes == null) {
                Vec3 at = seen(level, p.position(), bird.position());
                if (at == null) return;
                eyes = FakePlayerFactory.getMinecraft(level); eyes.setPos(at);
            }
            data.getHoldingPlayer(eyes).step = (int) (tick % 16);
            map.update(level, eyes, data);
        }
    }
    /** As near the bird as they can look from without asking for ground nobody has loaded. */
    private static Vec3 seen(ServerLevel level, Vec3 from, Vec3 bird) {
        for (double f = 1; f >= 0; f -= .25) {
            Vec3 at = from.lerp(bird, f);
            int x = (int) Math.floor(at.x) >> 4, z = (int) Math.floor(at.z) >> 4;
            if (level.hasChunk(x - 8, z - 8) && level.hasChunk(x + 8, z - 8) && level.hasChunk(x - 8, z + 8) && level.hasChunk(x + 8, z + 8)) return at;
        }
        return null;
    }
}
