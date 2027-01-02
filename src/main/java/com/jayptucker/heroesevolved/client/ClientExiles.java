package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.client.effects.Likeness;
import com.jayptucker.heroesevolved.client.effects.setpiece.OldLandView;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.network.ExilePayload;
import com.jayptucker.heroesevolved.network.OldWalkPayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.worldwalking.OldGround;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Who is behind the glass, as this client knows it: bodies exiled into a Worldwalker's old land ({@code worldwalking/Exile}),
 * those walking in one ({@code worldwalking/Walk}), and those stopped in a skipped heartbeat ({@code worldwalking/Heartbeat}).
 * An exile isn't drawn here (it tumbles behind the seams, {@code setpiece/OldWalkView}); a walker is a pale ghost to everyone
 * else; a stopped body's ticks don't run, as they don't on the server.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientExiles {
    /** Ticks the old land takes to open round whoever goes in, and to close again. */
    public static final int OPENS = 14, CLOSES = 11;

    /** One tumbling in the land of {@code land}, drifting {@code way}. */
    public record Gone(int body, int land, Vec3 way, long since, long until) {
        public float age(float partial) { return now() - since + partial; }
        /** Where it hangs, from the middle of where it went in: off along its way, slower and slower, bobbing. */
        public Vec3 drift(float partial) {
            float t = age(partial);
            Vec3 side = new Vec3(-way.z, 0, way.x);
            return way.scale(.5 + 3.4 * (1 - Math.exp(-t / 16))).add(side.scale(.5 * Mth.sin(t * .021F))).add(0, .18 * Mth.sin(t * .13F) - .35 * (1 - Math.exp(-t / 10)), 0);
        }
    }
    /** One walking on the ground of {@code land}; {@code left} once they are coming back. */
    public record Walking(int body, int land, long since, long until, long left) {}
    /** What this player sees of an old land now: whose, and how far it has opened round them (0 to 1). */
    public record View(int land, float open, boolean closing) {}

    private static final Map<Integer, Gone> GONE = new HashMap<>();
    private static final Map<Integer, Walking> WALKING = new HashMap<>();
    private static final long IN = Long.MAX_VALUE;
    /** While a body is drawn on purpose in the old land, nothing here hides it. */
    private static boolean drawing;

    private static final OldGround.Walkers GROUND = new OldGround.Walkers() {
        @Override public boolean walks(Entity body) { return body == Minecraft.getInstance().player && walking(body.getId()); }
        @Override public @Nullable BlockState state(Entity body, BlockPos pos) { Walking w = WALKING.get(body.getId()); return w == null ? null : OldLandView.state(w.land, pos); }
    };

    private ClientExiles() {}

    private static long now() { ClientLevel level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }

    public static void accept(ExilePayload p) {
        if (p.ticks() <= 0) { GONE.remove(p.body()); return; }
        long since = now() - p.age();
        GONE.merge(p.body(), new Gone(p.body(), p.land(), p.way(), since, since + p.ticks()), (old, now) -> new Gone(old.body, now.land, old.way, Math.abs(old.since - now.since) < 6 ? old.since : now.since, now.until));
    }
    public static void accept(OldWalkPayload p) {
        long now = now();
        Walking was = WALKING.get(p.body());
        if (p.ticks() <= 0) { if (was != null && was.left == IN) WALKING.put(p.body(), new Walking(was.body, was.land, was.since, was.until, now)); }
        else WALKING.put(p.body(), new Walking(p.body(), p.land(), was != null && was.left == IN ? was.since : now, now + p.ticks(), IN));
        ground();
    }
    private static void ground() { OldGround.client(WALKING.isEmpty() ? null : GROUND); }

    public static boolean exiled(int body) { return !GONE.isEmpty() && GONE.containsKey(body); }
    public static boolean walking(int body) { Walking w = WALKING.isEmpty() ? null : WALKING.get(body); return w != null && w.left == IN; }
    public static List<Gone> exiles(int land) { List<Gone> out = new ArrayList<>(); for (Gone g : GONE.values()) if (g.land == land) out.add(g); return out; }
    public static List<Walking> walkers(int land) { List<Walking> out = new ArrayList<>(); for (Walking w : WALKING.values()) if (w.land == land && w.left == IN) out.add(w); return out; }
    public static boolean any() { return !GONE.isEmpty() || !WALKING.isEmpty(); }

    /** What this player sees: null unless they walk in an old land, tumble in one, or are just coming back. */
    public static @Nullable View view(float partial) {
        var player = Minecraft.getInstance().player;
        if (player == null || !any()) return null;
        Gone g = GONE.get(player.getId());
        if (g != null) return new View(g.land, Math.min(1, g.age(partial) / 6), false);
        Walking w = WALKING.get(player.getId());
        if (w == null) return null;
        float in = Math.clamp((now() - w.since + partial) / OPENS, 0, 1);
        if (w.left == IN) return new View(w.land, in, false);
        float out = 1 - (now() - w.left + partial) / CLOSES;
        return out <= 0 ? null : new View(w.land, Math.min(in, out), true);
    }

    /** Draws {@code body} on purpose where these would hide or fade it. */
    public static void shown(Runnable draw) {
        boolean was = drawing;
        drawing = true;
        try { draw.run(); } finally { drawing = was; }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!any() || Minecraft.getInstance().isPaused()) return;
        long now = now();
        // One whose end was never heard of comes back a little after its time.
        GONE.values().removeIf(g -> now > g.until + 30);
        WALKING.values().removeIf(w -> w.left != IN && now - w.left > CLOSES || now > w.until + 30);
        ground();
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) { GONE.clear(); WALKING.clear(); ground(); } }

    // ---- As everyone else sees them

    /** An exile isn't here; a walker is a ghost of themself to everyone who isn't. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) @SuppressWarnings({"unchecked", "rawtypes"})
    public static void body(RenderLivingEvent.Pre<?, ?> event) {
        if (drawing) return;
        int id = event.getEntity().getId();
        if (inPieces(event.getEntity())) { event.setCanceled(true); return; }
        if (!any()) return;
        if (exiled(id)) { event.setCanceled(true); return; }
        if (!walking(id)) return;
        event.setCanceled(true);
        var renderer = (net.minecraft.client.renderer.entity.LivingEntityRenderer) event.getRenderer();
        shown(() -> Careful.draw(event.getEntity(), event.getPoseStack(), event.getMultiBufferSource(),
                to -> renderer.render(event.getEntity(), Mth.rotLerp(event.getPartialTick(), event.getEntity().yRotO, event.getEntity().getYRot()), event.getPartialTick(), event.getPoseStack(),
                        Likeness.faded(to, .34F, 0xCCD9FF), event.getPackedLight())));
    }

    /** Broken into shards: the pieces are drawn ({@code Piece.WW_SCATTER}), and the body isn't there until they are back together. */
    public static boolean inPieces(Entity body) {
        // (Hiro's hilt does it to anybody, for as long as a blow is going through them.)
        var through = SetPieceClient.boundTo(Piece.RELIC_THROUGH, body.getId());
        if (through != null && now() - through.start() < com.jayptucker.heroesevolved.relic.RelicGeometry.APART_PASSES) return true;
        ClientReserves.Held held = ClientReserves.get(body.getId(), "worldwalking");
        if (held == null) return false;
        var piece = SetPieceClient.boundTo(Piece.WW_SCATTER, body.getId());
        if (piece != null && piece.seed() > 0) { long age = now() - piece.start(); return age >= 0 && age < piece.seed(); }
        return held.flag(com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.PIECES);
    }

    /** Tumbling, or in pieces, you have no hands to see. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void hands(RenderHandEvent event) {
        var player = Minecraft.getInstance().player;
        if (player != null && (exiled(player.getId()) || inPieces(player))) event.setCanceled(true);
    }
    /** Inside what stands here, a walker sees the old land, not the block. */
    @SubscribeEvent public static void inside(RenderBlockScreenEffectEvent event) {
        var player = Minecraft.getInstance().player;
        if (any() && player != null && (walking(player.getId()) || exiled(player.getId())) && event.getOverlayType() != RenderBlockScreenEffectEvent.OverlayType.FIRE) event.setCanceled(true);
    }

    // ---- Stopped in a skipped beat

    /** Whether this body's ticks are left out: {@code Piece.WW_FROZEN} says for how long. */
    public static boolean stopped(Entity body) {
        var piece = SetPieceClient.boundTo(Piece.WW_FROZEN, body.getId());
        return piece != null && now() - piece.start() < piece.seed();
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void hold(EntityTickEvent.Pre event) {
        Entity body = event.getEntity();
        if (!body.level().isClientSide || body == Minecraft.getInstance().player || SetPieceClient.idle() || !stopped(body)) return;
        // Its last step is not replayed every frame.
        body.setOldPosAndRot();
        if (body instanceof net.minecraft.world.entity.LivingEntity living) { living.yBodyRotO = living.yBodyRot; living.yHeadRotO = living.yHeadRot; }
        event.setCanceled(true);
    }

    /**
     * How far back the camera of a walker may stand: the old land's ground stops it, and this world's walls, which are
     * only glass to them, don't ({@code mixin/OldWalkCameraMixin}).
     */
    public static float zoom(net.minecraft.client.Camera camera, float own, float most) {
        var player = Minecraft.getInstance().player;
        Walking w = player == null || !walking(player.getId()) ? null : WALKING.get(player.getId());
        if (w == null || camera.getEntity() != player) return own;
        Vec3 from = camera.getPosition(), back = new Vec3(camera.getLookVector()).scale(-1);
        for (float d = .2F; d < most; d += .1F) for (int i = 0; i < 5; i++) {
            Vec3 at = from.add(back.scale(d)).add(i == 0 ? 0 : i % 2 == 0 ? .15 : -.15, i == 0 ? 0 : i < 3 ? .15 : -.15, 0);
            net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(at);
            var state = com.jayptucker.heroesevolved.client.effects.setpiece.OldLandView.state(w.land(), pos);
            if (state != null && com.jayptucker.heroesevolved.worldwalking.OldGround.solid(state, pos, at)) return Math.max(.3F, d - .25F);
        }
        return most;
    }
}
