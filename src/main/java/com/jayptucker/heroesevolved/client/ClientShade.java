package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.client.effects.Likeness;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.ShadeBody;
import com.jayptucker.heroesevolved.network.ClientPowerState;
import com.jayptucker.heroesevolved.network.ShadeCrawlPayload;
import com.jayptucker.heroesevolved.network.ShadeMarkPayload;
import com.jayptucker.heroesevolved.network.ShadeUnderPayload;
import com.jayptucker.heroesevolved.shade.Crawl;
import com.jayptucker.heroesevolved.shade.Dusk;
import com.jayptucker.heroesevolved.shade.Lights;
import com.jayptucker.heroesevolved.shade.Marks;
import com.jayptucker.heroesevolved.shade.Scout;
import com.jayptucker.heroesevolved.shade.ShadeGeometry;
import com.jayptucker.heroesevolved.shade.ShadeService;
import com.jayptucker.heroesevolved.shade.Shadows;
import com.jayptucker.heroesevolved.shade.Under;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Shade on this client: who lies flat in a shadow and what has been done to whose ({@link Marks}), as the server says; the
 * local player's own way of moving down there ({@link Crawl}), steering a shadow sent ahead, and gliding on the Owl; the
 * eye that goes down through the floor with them; and the bodies that are hidden, sunk, greyed or laid down to match. The
 * drawing itself is {@code client/effects/setpiece/ShadeBody} and {@code ShadeArt}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientShade {
    static {
        Shadows.clientNear = level -> {
            List<Shadows.Near> out = null;
            for (ClientSeams.Seam seam : ClientSeams.all()) if (!seam.shut() && seam.age(0) > 2) { if (out == null) out = new ArrayList<>(); out.add(new Shadows.Near(seam.at(1), true)); }
            if (!Shadows.day(level)) for (var p : level.players()) if (ClientReserves.get(p.getId(), "aurora") != null) { if (out == null) out = new ArrayList<>(); out.add(new Shadows.Near(p.position().add(0, 1.5, 0), false)); }
            if (!Shadows.day(level)) for (ClientRoads.Strand road : ClientRoads.all()) if (!road.lit() && !road.open) for (ClientRoads.Mark image : road.images) if (image.left(0) < 0) { if (out == null) out = new ArrayList<>(); out.add(new Shadows.Near(road.at(image.s).add(0, 1.1, 0), false)); }
            return out == null ? List.of() : out;
        };
    }
    /** How far under the floor the eye is, and how many ticks it takes to get there and back. */
    public static final double DEEP = 1.7;
    private static final float DOWN = 1 / 4F, UP = 1 / 5F;
    private static final int FADES = 8;

    /** One thing done to a body, for as long as it is said. {@code at} is eased a tick at a time. */
    public static final class Mark {
        public final int body;
        public final Marks what;
        public float value;
        public long since, until;
        public Vec3 at, shown, was;
        /** Which way it has been going, level: for a shadow that runs about by itself. */
        public Vec3 heading = Vec3.ZERO;
        private float in, inBefore, eased, easedBefore;
        /** {@link #value}, gone toward a tick at a time instead of jumped to. */
        public float eased(float partial) { return Mth.lerp(partial, easedBefore, eased); }
        Mark(int body, Marks what, long now, Vec3 at) { this.body = body; this.what = what; since = now; this.at = shown = was = at; }
        /** 0 to 1, in and out. */
        public float in(float partial) { return Mth.lerp(partial, inBefore, in); }
        public Vec3 at(float partial) { return was.lerp(shown, partial); }
        private boolean tick(long now) {
            inBefore = in;
            easedBefore = eased;
            eased += (value - eased) * .4F;
            in = Math.clamp(in + (now <= until ? 1F / 5 : -1F / FADES), 0, 1);
            was = shown;
            shown = shown.distanceToSqr(at) > 100 ? at : shown.lerp(at, .45);
            Vec3 went = shown.subtract(was).multiply(1, 0, 1);
            if (went.lengthSqr() > 4e-4) heading = heading.lerp(went.normalize(), .35);
            return in > 0 || now <= until;
        }
    }
    private static final Map<Long, Mark> MARKS = new HashMap<>();

    /** The local player's own crawl while they lie flat, or steer the shadow they sent. */
    private static @Nullable Crawl crawl, scout;
    private static float down, downBefore;
    private static float turned, turnedBefore;
    private static boolean drawing;

    private ClientShade() {}

    private static long now() { ClientLevel level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }

    // ---- What the server says

    public static void accept(ShadeUnderPayload e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity body = mc.level.getEntity(e.body());
        Under.State was = body == null ? null : Under.of(body);
        Under.Mode before = was == null ? Under.Mode.UP : was.mode;
        Under.accept(e, body, now());
        if (body == null || body != mc.player) return;
        Under.State s = Under.of(body);
        if (s == null || s.mode != Under.Mode.FLAT) crawl = null;
        else if (before != Under.Mode.FLAT || crawl == null) crawl = new Crawl(Crawl.spot(body.position(), s.face), s.face);
    }
    public static void accept(ShadeMarkPayload e) {
        Marks what = Marks.byId(e.mark());
        if (what == null) return;
        long now = now(), key = (long) e.body() << 8 | e.mark();
        Mark m = MARKS.get(key);
        if (e.ticks() <= 0) { if (m != null) m.until = Math.min(m.until, now - 1); return; }
        if (m == null) MARKS.put(key, m = new Mark(e.body(), what, now, e.at()));
        m.value = e.value(); m.until = now + e.ticks();
        // Their own is steered here; the server only follows.
        if (!(what == Marks.SCOUT && scout != null && mine(e.body()))) m.at = e.at();
    }

    public static @Nullable Mark mark(int body, Marks what) { return MARKS.isEmpty() ? null : MARKS.get((long) body << 8 | what.ordinal()); }
    /** How much of it there is on {@code body}, 0 to 1. */
    public static float marked(int body, Marks what, float partial) { Mark m = mark(body, what); return m == null ? 0 : m.in(partial); }
    public static List<Mark> marks() { return MARKS.isEmpty() ? List.of() : new ArrayList<>(MARKS.values()); }
    private static boolean mine(int body) { LocalPlayer p = Minecraft.getInstance().player; return p != null && p.getId() == body; }

    public static int level() {
        return ClientPowerState.getSnapshot().abilities().stream().filter(a -> a.unlocked() && a.abilityId().equals(ModAbilities.SHADE_ID)).mapToInt(a -> a.level()).findFirst().orElse(0);
    }
    private static @Nullable ClientReserves.Held held(int body) { return ClientReserves.get(body, "shade"); }
    private static boolean flag(int body, int bit) { ClientReserves.Held h = held(body); return h != null && h.flag(bit); }
    /** How far the shadow of {@code body} has changed places with it. */
    public static float turned(int body, float partial) { ClientReserves.Held h = held(body); return h == null ? 0 : ShadeBody.stood(body, partial); }

    /** Whether what is seen is what they see: always in their first person, and the first time they ever go under whichever way they look. */
    public static boolean eyes() {
        Minecraft mc = Minecraft.getInstance();
        return mc.options.getCameraType().isFirstPerson() || mc.player != null && Under.is(mc.player) && com.jayptucker.heroesevolved.network.ClientArmPoseState.get(mc.player.getId()) == com.jayptucker.heroesevolved.ability.ArmPose.SHADE_AWAKEN;
    }

    /** How far down under the floor this player's eye is, 0 to 1. */
    public static float down(float partial) { return Mth.lerp(partial, downBefore, down); }
    public static boolean any() { return !MARKS.isEmpty() || !Under.client().isEmpty() || down > 0; }

    // ---- Moving

    private static boolean steering() { LocalPlayer p = Minecraft.getInstance().player; return p != null && scout != null; }
    private static boolean flat(LocalPlayer p) { return Under.is(p); }

    private static float axis(boolean positive, boolean negative) { return (positive ? 1 : 0) - (negative ? 1 : 0); }
    private static Vec3 keys(LocalPlayer p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.isPaused()) return Vec3.ZERO;
        return Crawl.keys(p.getYRot(), axis(mc.options.keyUp.isDown(), mc.options.keyDown.isDown()), axis(mc.options.keyLeft.isDown(), mc.options.keyRight.isDown()));
    }
    /** The keys as they lie on the face it is on: from inside a wall or over a ceiling the look still says which way. */
    private static void step(LocalPlayer p, Crawl c, int power) {
        Vec3 way = c.along(keys(p));
        if (way.lengthSqr() > 0) {
            Vec3 on = c.at;
            c.go(p.level(), way, Shadows.lit(p.level(), on) ? ShadeGeometry.FLAT_LIT : ShadeGeometry.FLAT_DARK, power);
        }
        c.settle(p.level());
    }

    /** Down there no key walks, jumps or sneaks: this moves them. */
    @SubscribeEvent(priority = EventPriority.LOW) public static void input(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer p) || p != Minecraft.getInstance().player || !flat(p) && !steering()) return;
        event.getInput().forwardImpulse = 0; event.getInput().leftImpulse = 0;
        event.getInput().jumping = false; event.getInput().shiftKeyDown = false;
    }

    @SubscribeEvent public static void glide(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer p) || p != Minecraft.getInstance().player || !flag(p.getId(), ShadeService.GLIDING) || p.onGround() || p.getAbilities().flying) return;
        Vec3 look = p.getLookAngle(), level = look.multiply(1, 0, 1), was = p.getDeltaMovement();
        level = level.lengthSqr() < 1e-4 ? Vec3.ZERO : level.normalize();
        // Down is faster and up is slower; it never climbs for long.
        double speed = ShadeGeometry.OWL_SPEED * (1 - .45 * look.y), y = Math.clamp(look.y * .5 - .055, -.55, .09);
        p.setDeltaMovement(was.lerp(new Vec3(level.x * speed, y, level.z * speed), .24));
        p.resetFallDistance();
    }

    /** After the body's own tick and before it says where it is: where it really is. */
    @SubscribeEvent public static void move(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof LocalPlayer p) || p != Minecraft.getInstance().player) return;
        Under.State s = Under.of(p);
        if (s != null) {
            p.setDeltaMovement(Vec3.ZERO);
            p.resetFallDistance();
            Vec3 at = switch (s.mode) {
                case FLAT -> {
                    if (crawl == null) crawl = new Crawl(Crawl.spot(p.position(), s.face), s.face);
                    step(p, crawl, s.power);
                    s.face = crawl.face;
                    PacketDistributor.sendToServer(new ShadeCrawlPayload(false, crawl.at, crawl.face.get3DDataValue()));
                    yield Crawl.body(crawl.at, crawl.face);
                }
                case WAY -> s.from.lerp(s.to, Math.clamp((now() - s.modeAt + 1) / (double) Math.max(1, s.ticks), 0, 1));
                case RIDE -> {
                    Entity host = p.level().getEntity(s.ride);
                    yield host == null ? p.position() : Shadows.fall(host).foot();
                }
                default -> s.to.distanceToSqr(p.position()) < 9 ? s.to : p.position();
            };
            p.setPos(at);
            p.setOnGround(true);
        }
        Mark m = mark(p.getId(), Marks.SCOUT);
        if (m != null && now() <= m.until) {
            if (scout == null) scout = new Crawl(m.at, Direction.from3DDataValue((int) m.value));
            Vec3 was = scout.at;
            Direction face = scout.face;
            step(p, scout, level());
            if (scout.at.distanceToSqr(p.position()) > Scout.FAR * Scout.FAR) { scout.at = was; scout.face = face; }
            m.at = m.shown = scout.at;
            p.setDeltaMovement(0, p.getDeltaMovement().y, 0);
            PacketDistributor.sendToServer(new ShadeCrawlPayload(true, scout.at, scout.face.get3DDataValue()));
        } else scout = null;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        long now = now();
        MARKS.values().removeIf(m -> !m.tick(now));
        Dusk.tickClient(mc.level);
        downBefore = down; turnedBefore = turned;
        boolean lying = mc.player != null && Under.is(mc.player) && Under.of(mc.player).mode != Under.Mode.RISE;
        down = Math.clamp(down + (lying ? DOWN : -UP), 0, 1);
        turned = Math.clamp(turned + (mc.player != null && ShadeBody.stood(mc.player.getId(), 1) > .5F ? .1F : -.12F), 0, 1);
        ShadeBody.tick(mc.level);
    }

    /** From under the floor every block they pass is in reach: its outline is only in the way. */
    @SubscribeEvent public static void outline(net.neoforged.neoforge.client.event.RenderHighlightEvent.Block event) { if (down(1) > .3F) event.setCanceled(true); }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        MARKS.clear(); crawl = scout = null; down = downBefore = turned = turnedBefore = 0;
        Under.forgetClient(); Lights.forgetClient(); Dusk.forgetClient(); ShadeBody.clear();
    }

    // ---- The eye

    /** Where their eye is while they lie in a shadow (under the floor, looking up through it), or look out of one far off; null otherwise. */
    public static TempestCamera.@Nullable Shot shot(float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.getCameraEntity() != p) return null;
        float yaw = p.getViewYRot(partial), pitch = p.getViewXRot(partial);
        Mark far = scout == null ? null : mark(p.getId(), Marks.SCOUT);
        if (far != null) {
            Direction f = scout.face;
            return new TempestCamera.Shot(far.at(partial).add(f.getStepX() * .3, f.getStepY() * .3, f.getStepZ() * .3), yaw, pitch);
        }
        if (!eyes()) return null;
        float k = down(partial), t = Mth.lerp(partial, turnedBefore, turned);
        if (k <= 0 && t <= 0) return null;
        Vec3 feet = p.getPosition(partial);
        if (k <= 0) return new TempestCamera.Shot(p.getEyePosition(partial).add(0, headroom(p, .9 * t), 0), yaw, pitch);
        Under.State s = Under.of(p);
        Direction f = s == null ? Direction.UP : s.face;
        Vec3 spot = s == null || s.mode == Under.Mode.DROP || s.mode == Under.Mode.RISE ? feet : Crawl.spot(feet, f), under = spot.subtract(f.getStepX() * DEEP, f.getStepY() * DEEP, f.getStepZ() * DEEP);
        k = k * k * (3 - 2 * k);
        return new TempestCamera.Shot(feet.add(0, 1.62, 0).lerp(under, k), yaw, pitch);
    }
    private static double headroom(LocalPlayer p, double most) {
        for (double up = most; up > .05; up -= .15) if (p.level().noCollision(p, p.getBoundingBox().move(0, up, 0))) return up;
        return 0;
    }
    /** Looking out of a shadow far off, their own body is seen where it stands. */
    public static boolean showsYou() { return scout != null; }

    // ---- As everyone sees them

    /** Draws a body on purpose where these would hide it: its shadow is taken from it. */
    public static void shown(Runnable draw) {
        boolean was = drawing;
        drawing = true;
        try { draw.run(); } finally { drawing = was; }
    }

    /** A body is being drawn for its outline, or in place of the one that was hidden. */
    public static boolean drawing() { return drawing; }

    /** Not to be seen at all: lying flat (their shadow is drawn), or standing quite still in the dark, to everyone else. */
    public static boolean hidden(Entity body) { return Under.lying(body); }

    private static float sunk, laid;

    @SubscribeEvent(priority = EventPriority.HIGHEST) @SuppressWarnings({"unchecked", "rawtypes"})
    public static void body(RenderLivingEvent.Pre<?, ?> event) {
        sunk = laid = 0;
        if (drawing) return;
        LivingEntity e = event.getEntity();
        int id = e.getId();
        float partial = event.getPartialTick();
        if (any()) {
            Under.State s = Under.of(e);
            if (s != null) {
                if (Under.lying(e)) { event.setCanceled(true); return; }
                float k = Math.clamp((now() - s.modeAt + partial) / (s.mode == Under.Mode.RISE ? Math.max(1, s.ticks) : ShadeGeometry.DROP), 0, 1);
                sunk = 2.05F * (s.mode == Under.Mode.RISE ? 1 - k * (2 - k) : k * k);
            }
            Mark deep = mark(id, Marks.SUNK);
            if (deep != null) sunk = Math.max(sunk, deep.in(partial) * Math.min(1.15F, deep.value) * (e.getBbHeight() + .1F));
        }
        float stands = turned(id, partial);
        if (stands > 0) laid = stands;
        if (sunk > 0) event.getPoseStack().translate(0, -sunk, 0);
        if (laid > 0) {
            float yaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
            event.getPoseStack().translate(0, .14 * laid, 0);
            event.getPoseStack().mulPose(Axis.YP.rotationDegrees(-yaw)); event.getPoseStack().mulPose(Axis.XP.rotationDegrees(-84 * laid)); event.getPoseStack().mulPose(Axis.YP.rotationDegrees(yaw));
        }
        // Grey and thin without a shadow; under a friend's; and one who stands still in the dark is only an outline.
        float parted = any() ? marked(id, Marks.PARTED, partial) : 0, cover = any() ? marked(id, Marks.SHELTERED, partial) : 0;
        ClientReserves.Held h = held(id);
        float still = h == null ? 0 : h.eased(ShadeService.STILL, partial);
        boolean self = mine(id);
        if (parted <= .01F && cover <= .01F && still <= .01F && laid <= .01F) return;
        float alpha = (1 - .55F * cover) * (1 - (self ? .5F : .94F) * still);
        int tint = shade(mix(mix(0xFFFFFF, 0x8C8C98, parted), 0x5A6284, Math.max(cover, laid * .7F)));
        event.setCanceled(true);
        if (alpha < .03F) return;
        var renderer = (net.minecraft.client.renderer.entity.LivingEntityRenderer) event.getRenderer();
        shown(() -> Careful.draw(e, event.getPoseStack(), event.getMultiBufferSource(),
                to -> renderer.render(e, Mth.rotLerp(partial, e.yRotO, e.getYRot()), partial, event.getPoseStack(), Likeness.faded(to, alpha, tint), event.getPackedLight())));
    }
    private static int shade(int c) { return c; }
    private static int mix(int a, int b, float k) {
        return Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255)) << 16 | Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255)) << 8 | Math.round(Mth.lerp(k, a & 255, b & 255));
    }

    /** In the ground you have no hands to see but the shadow's. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void hands(RenderHandEvent event) {
        if (down(event.getPartialTick()) > .3F || scout != null) event.setCanceled(true);
    }
    @SubscribeEvent public static void inside(RenderBlockScreenEffectEvent event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && (down > 0 || Under.is(p)) && event.getOverlayType() != RenderBlockScreenEffectEvent.OverlayType.FIRE) event.setCanceled(true);
    }
}
