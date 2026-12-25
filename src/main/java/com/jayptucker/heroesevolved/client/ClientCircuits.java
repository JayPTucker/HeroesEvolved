package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.CircuitPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every electrokinetic's line this client has been told about ({@link CircuitPayload}). The server says who is on it when that
 * changes; where it runs is worked out each frame from where the bodies are ({@code client/effects/setpiece/CircuitArt}). A
 * closing outlives the line it closed: the server takes everybody off on the tick it strikes, and the stroke still has to burn.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientCircuits {
    /** How long a closing is drawn for, and one that ran home into its owner. */
    public static final int STROKE = 18, HOME = 16;

    /** One thing on a line, and when it was put there and last wound (game time). */
    public static final class Post {
        public final int entity, turns;
        public final boolean friend;
        public final long joined, wound;
        private Vec3 at;
        private Post(int entity, Vec3 at, int turns, boolean friend, long joined, long wound) { this.entity = entity; this.at = at; this.turns = turns; this.friend = friend; this.joined = joined; this.wound = wound; }
        /** The body on it, or null for a block, a hanging knot, or somebody who has gone. */
        public Entity body() { var level = Minecraft.getInstance().level; return entity < 0 || level == null ? null : level.getEntity(entity); }
        /** Where the line meets it now; where it was last seen once it has gone. */
        public Vec3 at(float partial) {
            Entity body = body();
            if (body != null) at = body.getPosition(partial).add(0, body.getBbHeight() * .5, 0);
            return at;
        }
    }

    public static final class Line {
        public final int owner;
        public List<Post> posts = List.of();
        public boolean loop, kept;
        private long heard;
        private Line(int owner) { this.owner = owner; }
    }

    /** A line at the moment it closed. */
    public record Stroke(int owner, List<Post> posts, boolean loop, boolean home, long at) {}

    private static final Map<Integer, Line> LINES = new HashMap<>();
    private static final List<Stroke> STROKES = new ArrayList<>();

    private ClientCircuits() {}

    private static long now() { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }

    public static void receive(CircuitPayload p) {
        long now = now();
        Line line = LINES.computeIfAbsent(p.owner(), Line::new);
        line.heard = now;
        if (!p.posts().isEmpty()) {
            List<Post> posts = new ArrayList<>();
            for (CircuitPayload.Post post : p.posts()) {
                Post was = null;
                for (Post old : line.posts) if (old.entity == post.entity() && (old.entity >= 0 || old.at.distanceToSqr(post.at()) < .01)) was = old;
                posts.add(new Post(post.entity(), post.at(), post.turns(), post.friend(), was == null ? now : was.joined, was == null || was.turns != post.turns() ? now : was.wound));
            }
            line.posts = List.copyOf(posts);
        } else if (p.phase() == CircuitPayload.OPEN) line.posts = List.of();
        line.loop = p.loop(); line.kept = p.phase() == CircuitPayload.KEPT;
        if ((p.phase() == CircuitPayload.CLOSING || p.phase() == CircuitPayload.DRUNK) && !line.posts.isEmpty()) {
            boolean home = p.phase() == CircuitPayload.DRUNK;
            // The front of a drink has already run: what follows is the current coming back.
            if (home) STROKES.removeIf(s -> s.owner == p.owner());
            STROKES.add(new Stroke(p.owner(), line.posts, line.loop, home, now));
        }
        if (line.posts.isEmpty()) LINES.remove(p.owner());
    }

    public static Collection<Line> lines() { return LINES.values(); }
    public static List<Stroke> strokes() { return STROKES; }
    public static boolean any() { return !LINES.isEmpty() || !STROKES.isEmpty(); }
    /** Whether this player's line is closing right now, so the waiting one isn't drawn under its stroke. */
    public static boolean closing(int owner) { for (Stroke s : STROKES) if (s.owner == owner && now() - s.at < STROKE - 6) return true; return false; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || !any()) return;
        long now = now();
        STROKES.removeIf(s -> now - s.at > (s.home ? HOME : STROKE) || now < s.at);
        // The server says it again every five seconds while it lasts.
        LINES.values().removeIf(l -> now - l.heard > 260 || now < l.heard);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) { LINES.clear(); STROKES.clear(); } }
}
