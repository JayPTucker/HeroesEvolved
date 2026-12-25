package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry;
import com.jayptucker.heroesevolved.network.FieldsPayload.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The force fields round this player as the server last told them, for {@code client/effects/setpiece/FieldArt} to draw, and what
 * makes one a wall to walk into: the player's own game stops them at it, so nobody is ever seen to be put back. The server
 * ({@code forcefield/Fields}) does that to whoever gets past this, however they do it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientFields {
    /** Something came up against field {@code id} there, at the level's tick {@code start}. */
    public record Touch(int id, Vec3 at, float strength, long start) {}
    /** How long a touch rings, in ticks. */
    public static final int RINGS = 34;

    private static List<Field> fields = List.of();
    private static final List<Touch> TOUCHES = new ArrayList<>();
    /** Which side of each the player was last on: outside it, or in it. */
    private static final Map<Integer, Boolean> OUTSIDE = new HashMap<>();
    private static ClientLevel world;
    /** Where whatever is having its turn in this player's own game has it, as {@code forcefield/Act} notes on the server; or null. */
    private static @Nullable Vec3 turn;

    private ClientFields() {}

    public static List<Field> all() { return fields; }
    public static List<Touch> touches() { return TOUCHES; }

    public static void told(List<Field> now) { fields = now; OUTSIDE.keySet().removeIf(id -> now.stream().noneMatch(f -> f.id() == id)); }
    public static void touched(int id, Vec3 at, float strength) {
        if (Minecraft.getInstance().level == null) return;
        TOUCHES.add(new Touch(id, at, strength, Minecraft.getInstance().level.getGameTime()));
        if (TOUCHES.size() > 24) TOUCHES.removeFirst();
    }

    /** Whether nothing crosses {@code f} yet or any more: it shuts for a moment first, and stops nobody until it has. */
    private static boolean shut(Field f, long now) { return f.standing() && now - f.since() >= FieldGeometry.SHUTS; }

    // ------------------------------------------------------------------
    // What this player's own game does to them
    // ------------------------------------------------------------------
    // Everybody's own game moves them: a fan blows and an arm shoves them on their own screen, and the server is only told where
    // they are now. So here too, nothing on the other side of a wall reaches them.

    /** Whether a wall this player knows of stands between {@code a} and {@code b}. (A mod's little world on a page has none.) */
    public static boolean parts(Level level, Vec3 a, Vec3 b) {
        if (fields.isEmpty() || level != Minecraft.getInstance().level) return false;
        for (Field f : fields) if (shut(f, level.getGameTime()) && f.shape().holds(a) != f.shape().holds(b)) return true;
        return false;
    }

    /** {@code work} is done from {@code from}: by a machine there, or somebody. */
    public static void during(Vec3 from, Runnable work) {
        if (fields.isEmpty() || !Minecraft.getInstance().isSameThread()) { work.run(); return; }
        Vec3 before = turn;
        turn = from;
        try { work.run(); } finally { turn = before; }
    }

    /** What somebody looking for {@code wanted} can find here: not this player, or what they ride, through a wall. */
    public static <T extends Entity> Predicate<? super T> within(Level level, Predicate<? super T> wanted) {
        Vec3 from = turn;
        LocalPlayer you = Minecraft.getInstance().player;
        if (from == null || you == null || !Minecraft.getInstance().isSameThread() || !parts(level, from, you.position())) return wanted;
        Entity yours = you.getRootVehicle();
        return e -> e.getRootVehicle() != yours && wanted.test(e);
    }

    /**
     * The server has put this player somewhere, and it knows who may be where: a scene sets them down inside, from close by, and
     * their own game must not throw them out again as if they had walked in.
     */
    public static void placed() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) for (Field f : fields) OUTSIDE.put(f.id(), f.shape().off(p.position()) >= 0);
    }

    @SubscribeEvent
    public static void moved(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof LocalPlayer p) || p != Minecraft.getInstance().player || fields.isEmpty()) return;
        long now = p.level().getGameTime();
        for (Field f : fields) {
            boolean out = f.shape().off(p.position()) >= 0;
            if (out || !Boolean.TRUE.equals(OUTSIDE.get(f.id())) || !shut(f, now) || f.passes() || p.isSpectator() || p.isCreative() || p.isPassenger()) { OUTSIDE.put(f.id(), out); continue; }
            // Up against it: stood on the outside of it, with whatever was carrying them in gone.
            Vec3 way = f.shape().out(p.position()), at = f.shape().surface(p.position(), FieldGeometry.STANDS_OFF), v = p.getDeltaMovement();
            if (at.distanceToSqr(p.position()) > 36) continue;
            double into = Math.min(0, v.dot(way));
            // (Never up through a roof or into a hillside: where it can't be stood on, the server's put-back does.)
            if (!p.level().noCollision(p, p.getBoundingBox().move(at.subtract(p.position())).deflate(.01))) at = new Vec3(at.x, p.getY(), at.z);
            p.setPos(at);
            p.setDeltaMovement(v.subtract(way.scale(into)));
            if (way.y > .6) { p.setOnGround(true); p.resetFallDistance(); }
            if (into < -.12) touched(f.id(), at, (float) Math.min(1, .25 - into));
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != world) { world = level; clear(); }
        if (level == null || TOUCHES.isEmpty()) return;
        long now = level.getGameTime();
        TOUCHES.removeIf(t -> now - t.start() > RINGS || now < t.start());
    }
    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }
    private static void clear() { fields = List.of(); TOUCHES.clear(); OUTSIDE.clear(); }
}
