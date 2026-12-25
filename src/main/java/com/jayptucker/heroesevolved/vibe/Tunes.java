package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.vibe.VibeBreaches.Gate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Vibe's hidden techniques, found by trying things: a jukebox everybody falls in with, a window that goes all at once, an arrow
 * sent round between two doors, a hand put through one, and waking up where you left your marker. Mind the Gap and Handshake
 * happen in a doorway and are in {@link Doors}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Tunes {
    /** How far a jukebox keeps time, how many panes go at once, and how often an arrow must go round to be found out. */
    static final double HOUSE = 16;
    static final int PANES = 96, ROUNDS = 5;
    /** A window's own beat: struck again this many ticks after the first, give or take {@link Beats#WINDOW}, it goes. */
    static final int WINDOW_BEAT = 20;
    /** How far off a door the hand reaches through may lead, and how close to the chest it must stand. */
    static final double ARM = 4.5, CLOSE = 2.2, FAR = 60;
    private static final ResourceLocation LONG_ARM = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "long_arm");

    private record House(ServerLevel level, BlockPos at, Beats.Tempo tempo) {}
    private record Pane(ServerPlayer who, Set<BlockPos> panes, long at) {}
    private static final class Loop { final Projectile shot; final Gate gate; int rounds; long last; Loop(Projectile shot, Gate gate) { this.shot = shot; this.gate = gate; } }
    private static final List<House> HOUSES = new ArrayList<>();
    private static final Map<UUID, Pane> PANES_STRUCK = new HashMap<>();
    private static final Map<UUID, Loop> LOOPS = new HashMap<>();

    private Tunes() {}

    static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.VIBE_ID, technique); }

    // ---- House Band

    private static House house(Level level, Vec3 at) {
        for (House h : HOUSES) if (h.level == level && Vec3.atCenterOf(h.at).distanceToSqr(at) < HOUSE * HOUSE) return h;
        return null;
    }
    static boolean playing(Level level, Vec3 at) { return !HOUSES.isEmpty() && house(level, at) != null; }
    static Beats.Tempo tempo(Level level, Vec3 at) { House h = HOUSES.isEmpty() ? null : house(level, at); return h == null ? null : h.tempo; }
    static boolean keeps(Beats.Tempo tempo) { for (House h : HOUSES) if (h.tempo == tempo) return true; return false; }

    private static void listen(MinecraftServer server) {
        HOUSES.removeIf(h -> !h.level.hasChunkAt(h.at) || !(h.level.getBlockEntity(h.at) instanceof JukeboxBlockEntity box) || !box.getSongPlayer().isPlaying());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!VibeMoves.wields(p)) continue;
            BlockPos at = p.blockPosition();
            for (int cx = (at.getX() - 16) >> 4; cx <= (at.getX() + 16) >> 4; cx++) for (int cz = (at.getZ() - 16) >> 4; cz <= (at.getZ() + 16) >> 4; cz++) {
                var chunk = p.serverLevel().getChunkSource().getChunkNow(cx, cz);
                if (chunk != null) for (BlockEntity be : chunk.getBlockEntities().values()) if (be instanceof JukeboxBlockEntity box && box.getSongPlayer().isPlaying()
                        && be.getBlockPos().closerToCenterThan(p.position(), HOUSE) && HOUSES.stream().noneMatch(h -> h.level == p.level() && h.at.equals(be.getBlockPos())))
                    HOUSES.add(new House(p.serverLevel(), be.getBlockPos().immutable(), new Beats.Tempo(p.level().getGameTime(), 20)));
            }
            House h = house(p.level(), p.position());
            if (h == null) continue;
            List<LivingEntity> known = Beats.known(p);
            for (LivingEntity t : known) if (!Beats.boss(t) && Vec3.atCenterOf(h.at).distanceToSqr(t.position()) < HOUSE * HOUSE) Beats.join(Beats.of(t), h.tempo);
            if (!known.isEmpty()) find(p, "house_band");
        }
    }

    // ---- Opera

    /** A ring has met something at {@code at}, going {@code way}. A window struck twice, one beat apart, goes all at once. */
    static void glass(ServerPlayer p, Vec3 at, Vec3 way, Beats.Moment m) {
        ServerLevel level = p.serverLevel();
        BlockPos cell = BlockPos.containing(at.add(way.scale(.3)));
        if (!level.hasChunkAt(cell) || !glass(level.getBlockState(cell))) return;
        Pane was = PANES_STRUCK.get(p.getUUID());
        long now = level.getGameTime();
        boolean again = was != null && was.who == p && was.panes.contains(cell) && (m.sure() || Math.abs(now - was.at - WINDOW_BEAT) <= Beats.WINDOW);
        Set<BlockPos> joined = again ? was.panes : joined(level, cell);
        PANES_STRUCK.put(p.getUUID(), new Pane(p, joined, now));
        level.playSound(null, cell, SoundEvents.AMETHYST_BLOCK_RESONATE, net.minecraft.sounds.SoundSource.BLOCKS, 1.2F, again ? 2 : 1.4F);
        if (!again) return;
        PANES_STRUCK.remove(p.getUUID());
        find(p, "opera");
        int gone = 0;
        for (BlockPos pane : joined) {
            BlockState s = level.getBlockState(pane);
            if (!glass(s) || !WorldMutationPolicy.mayAffect(p, level, pane) || !WorldMutationPolicy.canEdit(p, level, pane)) continue;
            level.destroyBlock(pane, false, p);
            Vec3 c = Vec3.atCenterOf(pane);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), c.x + way.x * .6, c.y, c.z + way.z * .6, 6, .25, .3, .25, .15);
            gone++;
            for (LivingEntity t : StyleHits.foes(p, c.add(way.scale(2)), 2.2)) {
                if (t.position().subtract(c).dot(way) < -.3) continue;
                StyleHits.hurt(p, t, 5);
                StyleHits.shove(t, way.multiply(1, 0, 1).scale(.7).add(0, .2, 0));
            }
        }
        if (gone > 0) VibeMoves.show(p, Piece.VIBE_SHAKE, Vec3.atCenterOf(cell), Vec3.atCenterOf(cell).add(way), 3, null);
    }
    static boolean glass(BlockState s) { return s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES); }
    private static Set<BlockPos> joined(ServerLevel level, BlockPos from) {
        Set<BlockPos> out = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(from));
        while (!next.isEmpty() && out.size() < PANES) {
            BlockPos at = next.poll();
            if (!level.hasChunkAt(at) || !glass(level.getBlockState(at)) || !out.add(at.immutable())) continue;
            for (Direction d : Direction.values()) next.add(at.relative(d));
        }
        return out;
    }

    // ---- Faster and Faster

    /** An arrow has gone into one of a gate's doors. Round and round between two that face each other, it only gets quicker. */
    static void looped(Projectile shot, Gate gate) {
        long now = shot.level().getGameTime();
        Loop loop = LOOPS.get(shot.getUUID());
        if (loop == null || loop.gate != gate || loop.shot != shot || now - loop.last > 60) { loop = new Loop(shot, gate); LOOPS.put(shot.getUUID(), loop); }
        loop.last = now;
        if (++loop.rounds < ROUNDS || !(shot instanceof AbstractArrow)) return;
        if (loop.rounds == ROUNDS) { find(gate.owner, "faster_and_faster"); shot.setNoGravity(true); }
        shot.tickCount = 0;
        Vec3 v = shot.getDeltaMovement();
        if (v.length() < 3.6) shot.setDeltaMovement(v.scale(1.06));
    }

    // ---- Long Arm

    /** An empty hand through a door at their own chest: it uses what it finds there. */
    static void reach(ServerPlayer p) {
        if (!p.getMainHandItem().isEmpty() || !VibeMoves.wields(p) || !VibeService.active(p)) return;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        VibeBreaches.Seam seam = VibeBreaches.seam(p, eye, eye.add(look.scale(CLOSE)));
        if (seam == null || seam.out().distanceToSqr(eye) > FAR * FAR) return;
        if (VibeGeometry.clip(p, eye, seam.through()).distanceToSqr(seam.through()) > .01) return;
        double left = ARM - eye.distanceTo(seam.through());
        ServerLevel level = p.serverLevel();
        var hit = level.clip(new ClipContext(seam.out().add(seam.direction().scale(.05)), seam.out().add(seam.direction().scale(left)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK || !level.mayInteract(p, hit.getBlockPos())) return;
        // The menu it opens asks every tick whether they are still near enough: they are, by way of the door.
        var range = p.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);
        if (range != null) {
            range.removeModifier(LONG_ARM);
            range.addTransientModifier(new AttributeModifier(LONG_ARM, eye.distanceTo(hit.getLocation()) + 4, AttributeModifier.Operation.ADD_VALUE));
        }
        VibeMoves.pose(p, ArmPose.VIBE_REACH, 14);
        var menu = p.containerMenu;
        if (p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, hit).consumesAction()) {
            find(p, "long_arm");
            p.swing(InteractionHand.MAIN_HAND, true);
        }
        if (p.containerMenu == menu) drawBack(p);
    }
    private static void drawBack(ServerPlayer p) { var range = p.getAttribute(Attributes.BLOCK_INTERACTION_RANGE); if (range != null) range.removeModifier(LONG_ARM); }
    @SubscribeEvent public static void closed(PlayerContainerEvent.Close event) { if (event.getEntity() instanceof ServerPlayer p) drawBack(p); }

    // ---- Sleepwalk

    /** They slept the night through with a marker out: they wake where they left it. */
    @SubscribeEvent public static void woke(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.wakeImmediately() || event.updateLevel() || !VibeMoves.wields(p)) return;
        VibeMoves.after(p, 2, () -> {
            Vec3 at = VibeBreaches.markerAt(p);
            if (at == null || at.distanceToSqr(p.position()) < 9 || !VibeBreaches.clear(p, p.serverLevel(), VibeBreaches.dimensions(p).makeBoundingBox(at.add(0, .02, 0)))) return;
            find(p, "sleepwalk");
            Doors.quick(p, p.position().add(0, 1, 0), new Vec3(0, -1, 0), at.add(0, 1.2, 0), StyleHits.level(p));
            VibeBreaches.unmark(p, true);
            VibeBreaches.slip(p, at, Vec3.ZERO, 6);
        });
    }

    // ---- The world ticking

    static void tick(MinecraftServer server) {
        if (server.overworld().getGameTime() % 20 == 0) listen(server);
        if (LOOPS.isEmpty()) return;
        for (Loop loop : List.copyOf(LOOPS.values())) {
            boolean shut = !VibeBreaches.GATES.containsValue(loop.gate);
            if (!shut && !loop.shot.isRemoved() && loop.shot.level().getGameTime() - loop.last <= 60) continue;
            loop.shot.setNoGravity(false);
            LOOPS.remove(loop.shot.getUUID());
        }
    }
    static void forget(ServerPlayer p) { PANES_STRUCK.remove(p.getUUID()); drawBack(p); }
    static void clear() { HOUSES.clear(); PANES_STRUCK.clear(); LOOPS.clear(); }
}
