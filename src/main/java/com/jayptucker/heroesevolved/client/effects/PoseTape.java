package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * How every player near you really moved, tick by tick, for the last half minute: where they stood, which way the body
 * and the head faced, the stride, a crouch, a swing, a swim or a glide. Rewind's ghosts are played back from it (Trello
 * #231), so the ghost of where you will land walks, turns and crouches as you did, smoothly between ticks, instead of
 * standing stiff and hopping every quarter second between the server's samples.
 *
 * <p>Frames are keyed by the world's game time, which the server keeps in step with its own, so "{@code back} ticks
 * ago" on the server is the same moment here. If the clock is set back, the frames after it are dropped.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class PoseTape {
    /** The dial's longest rewind and a little more. */
    public static final int KEEP_TICKS = 20 * (com.jayptucker.heroesevolved.time.TimeRewindService.LONGEST_SECONDS + 3);
    /** Players taped at once, nearest first; anyone further than {@link #REACH} isn't. */
    private static final int MOST_PLAYERS = 24;
    private static final double REACH = 96;

    /** One tick of one player. */
    public record Frame(long tick, double x, double y, double z, float bodyYaw, float headYaw, float pitch,
                        float walkPosition, float walkSpeed, float attack, float swim, float glide,
                        boolean crouching, boolean riding, boolean swimming, boolean inWater) {
        public Vec3 position() { return new Vec3(x, y, z); }

        static Frame of(AbstractClientPlayer p, long tick) {
            float glide = 0;
            if (p.isFallFlying()) {
                float flying = p.getFallFlyingTicks();
                glide = Mth.clamp(flying * flying / 100F, 0, 1);
            }
            return new Frame(tick, p.getX(), p.getY(), p.getZ(), p.yBodyRot, p.yHeadRot, p.getXRot(),
                    p.walkAnimation.position(), p.walkAnimation.speed(), p.getAttackAnim(1), p.getSwimAmount(1), glide,
                    p.isCrouching(), p.isPassenger(), p.isVisuallySwimming(), p.isInWater());
        }

        /** Between this frame and the next, {@code f} of the way. */
        Frame lerp(Frame next, float f) {
            if (f <= 0) return this;
            if (f >= 1) return next;
            // A swing that ended and started again runs on from the new one, never backwards.
            float attack = next.attack >= attack() ? Mth.lerp(f, attack(), next.attack) : next.attack * f;
            boolean nearer = f >= 0.5F;
            return new Frame(tick, Mth.lerp(f, x, next.x), Mth.lerp(f, y, next.y), Mth.lerp(f, z, next.z),
                    Mth.rotLerp(f, bodyYaw, next.bodyYaw), Mth.rotLerp(f, headYaw, next.headYaw), Mth.lerp(f, pitch, next.pitch),
                    Mth.lerp(f, walkPosition, next.walkPosition), Mth.lerp(f, walkSpeed, next.walkSpeed), attack,
                    Mth.lerp(f, swim, next.swim), Mth.lerp(f, glide, next.glide),
                    nearer ? next.crouching : crouching, nearer ? next.riding : riding,
                    nearer ? next.swimming : swimming, nearer ? next.inWater : inWater);
        }
    }

    private static final Map<Integer, Deque<Frame>> TAPES = new HashMap<>();
    private static ClientLevel world;

    private PoseTape() {}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) { TAPES.clear(); world = mc.level; }
        if (world == null || mc.player == null || mc.isPaused()) return;
        long now = world.getGameTime();
        var near = world.players().stream()
                .filter(p -> p == mc.player || p.distanceToSqr(mc.player) < REACH * REACH)
                .sorted(java.util.Comparator.comparingDouble(p -> p == mc.player ? -1 : p.distanceToSqr(mc.player)))
                .limit(MOST_PLAYERS).toList();
        for (Player player : near) {
            if (!(player instanceof AbstractClientPlayer p) || !p.isAlive()) continue;
            Deque<Frame> tape = TAPES.computeIfAbsent(p.getId(), id -> new ArrayDeque<>());
            // The clock went back (the server set the time): what came "after" it never happened.
            while (!tape.isEmpty() && tape.getLast().tick >= now) tape.removeLast();
            tape.addLast(Frame.of(p, now));
            while (!tape.isEmpty() && tape.getFirst().tick < now - KEEP_TICKS) tape.removeFirst();
        }
        TAPES.entrySet().removeIf(e -> e.getValue().isEmpty() || e.getValue().getLast().tick < now - KEEP_TICKS);
    }

    /**
     * Where and how {@code entity} was at {@code tick} (fractional: smooth between ticks), or null if it isn't taped
     * that far back, or the moment fell in a gap (they were out of sight, or dead).
     */
    public static Frame at(int entity, double tick) {
        Deque<Frame> tape = TAPES.get(entity);
        if (tape == null || tape.isEmpty() || tick < tape.getFirst().tick) return null;
        Frame last = tape.getLast();
        if (tick >= last.tick) return tick - last.tick <= 1 ? last : null;
        Frame later = null;
        for (Iterator<Frame> it = tape.descendingIterator(); it.hasNext(); ) {
            Frame frame = it.next();
            if (frame.tick <= tick) {
                if (later == null) return frame;
                // A gap of more than a couple of ticks is a cut, not a motion to smooth over.
                if (later.tick - frame.tick > 3) return null;
                return frame.lerp(later, (float) ((tick - frame.tick) / (later.tick - frame.tick)));
            }
            later = frame;
        }
        return null;
    }

    /** Where {@code entity} was {@code back} ticks before now (this frame's partial tick included). */
    public static Frame ago(int entity, double back, float partial) {
        if (world == null) return null;
        return at(entity, world.getGameTime() - 1 + partial - back);
    }

    /** Poses {@code model} as {@code frame} has {@code player}: stride, head, crouch, swing and swim. */
    public static void pose(PlayerModel<AbstractClientPlayer> model, AbstractClientPlayer player, Frame frame) {
        model.young = false;
        model.crouching = frame.crouching();
        model.riding = frame.riding();
        model.attackTime = frame.attack();
        model.swimAmount = frame.swim();
        model.setupAnim(player, frame.walkPosition(), frame.walkSpeed(), frame.tick(),
                Mth.wrapDegrees(frame.headYaw() - frame.bodyYaw()), frame.pitch());
    }

    /**
     * Turns and tips a body drawn at {@code frame} the way the player renderer does (its crouch, the body's facing, a
     * swim or a glide), before the model's own scale and offset.
     */
    public static void orient(PoseStack pose, Frame frame) {
        if (frame.crouching()) pose.translate(0, -0.125, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - frame.bodyYaw()));
        if (frame.glide() > 0) {
            pose.mulPose(Axis.XP.rotationDegrees(frame.glide() * (-90 - frame.pitch())));
        } else if (frame.swim() > 0) {
            float tip = frame.inWater() ? -90 - frame.pitch() : -90;
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(frame.swim(), 0, tip)));
            if (frame.swimming()) pose.translate(0, -1, 0.3);
        }
    }

    /** For tests and previews: how many frames of {@code entity} are taped. */
    public static int length(int entity) {
        Deque<Frame> tape = TAPES.get(entity);
        return tape == null ? 0 : tape.size();
    }
}
