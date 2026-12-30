package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.SpeedTurnPayload;
import com.jayptucker.heroesevolved.network.WakePayload;
import com.jayptucker.heroesevolved.speed.SpeedMovement;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.speed.Trail;
import com.jayptucker.heroesevolved.speed.WakeGeometry;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Everybody's wake, as this client draws it. Each runner's trail is kept here from where their body really is, and whoever's in the
 * wake is put on it every tick ({@link WakePayload} says who, and how far back), so they never lag behind the runner they're
 * following. If it's this player who's been caught, their own game moves them.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientWakes {
    /** One runner's wake here: their trail, how fast they've just been, and who's in it. */
    public static final class Shown {
        public final int runner;
        public final Trail trail = new Trail();
        public double pace, was;
        public Vec3 way = new Vec3(0, 0, 1);
        public boolean cantStop, running;
        List<WakePayload.One> in = List.of();
        final Map<Integer, Double> back = new HashMap<>();
        long told = -1000, moving = -1000;
        Shown(int runner) { this.runner = runner; }
        public int size() { return in.size(); }
        /** Who and what's in it, nearest first. */
        public List<WakePayload.One> carried() { return in; }
        /** How long the wake is now, eased between ticks. */
        public double length(float partial) { return WakeGeometry.length(Mth.lerp(partial, was, pace), false, cantStop); }
        public Entity body() { var level = Minecraft.getInstance().level; return level == null ? null : level.getEntity(runner); }
    }
    private static final Map<Integer, Shown> ALL = new HashMap<>();
    /** Who's off their feet, the way they're being pulled, and how far over they are (it eases in and out). */
    private static final Map<Integer, Vec3> PULLED = new HashMap<>();
    private static final Map<Integer, float[]> LEANS = new HashMap<>();
    private static float turnTo; private static int turning; private static Vec3 off;
    private ClientWakes() {}

    public static Collection<Shown> all() { return ALL.values(); }
    public static Shown of(Entity runner) { return ALL.get(runner.getId()); }
    private static long now() { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }
    public static void told(WakePayload p) {
        Shown s = ALL.computeIfAbsent(p.runner(), Shown::new);
        s.in = p.in(); s.cantStop = p.cantStop(); s.told = now();
        s.back.keySet().removeIf(id -> s.in.stream().noneMatch(o -> o.id() == id));
    }
    /** Right round, over a few ticks, and off the other way. */
    public static void turn(SpeedTurnPayload p) { turnTo = p.yaw(); turning = Math.max(1, p.ticks()); off = new Vec3(p.x(), 0, p.z()); }

    @SubscribeEvent public static void before(ClientTickEvent.Pre event) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null || turning <= 0) return;
        float by = Mth.wrapDegrees(turnTo - me.getYRot()) / turning;
        me.setYRot(me.getYRot() + by); me.yHeadRot += by;
        if (--turning == 0) me.setDeltaMovement(off.x, me.getDeltaMovement().y, off.z);
        else me.setDeltaMovement(me.getDeltaMovement().multiply(.6, 1, .6));
    }
    @SubscribeEvent(priority = EventPriority.LOW) public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        PULLED.clear();
        for (Player p : mc.level.players()) if (SpeedMovement.accelerating(p) && !ALL.containsKey(p.getId())) ALL.put(p.getId(), new Shown(p.getId()));
        for (Shown s : List.copyOf(ALL.values())) {
            if (!(s.body() instanceof Player p) || p.isRemoved()) { ALL.remove(s.runner); continue; }
            s.running = SpeedMovement.accelerating(p);
            Vec3 at = p.position(), from = s.trail.last();
            double step = from == null ? 0 : from.distanceTo(at);
            if (step > 26) { s.trail.clear(); s.trail.add(at); step = 0; } else if (step > 9) { s.trail.burst(at); step = 1.6; } else s.trail.add(at);
            Vec3 flat = from == null ? Vec3.ZERO : at.subtract(from).multiply(1, 0, 1);
            if (step > .04 && flat.lengthSqr() > .0016) s.way = flat.normalize();
            s.was = s.pace;
            s.pace = Math.max(step, s.pace * .84);
            if (step > WakeGeometry.JOG) s.moving = now();
            if (now() - s.told > 40) s.in = List.of();
            if (!s.running && s.in.isEmpty() && now() - s.moving > 60) { ALL.remove(s.runner); continue; }
            carry(mc, s);
        }
        LEANS.keySet().removeIf(id -> mc.level.getEntity(id) == null);
        for (int id : PULLED.keySet()) LEANS.computeIfAbsent(id, i -> new float[2]);
        for (var l : LEANS.entrySet()) { float[] k = l.getValue(); k[0] = k[1]; k[1] += ((PULLED.containsKey(l.getKey()) ? 1 : 0) - k[1]) * .4F; }
        LEANS.values().removeIf(k -> k[1] < .02F && k[0] < .02F);
    }
    private static void carry(Minecraft mc, Shown s) {
        for (WakePayload.One o : s.in) {
            Entity e = mc.level.getEntity(o.id());
            if (e == null || e.isRemoved() || e.isPassenger()) continue;
            double had = s.back.getOrDefault(o.id(), Math.max(.8, e.position().distanceTo(s.trail.last()))), back = had + Math.clamp(o.back() - had, -.8, 1.6);
            s.back.put(o.id(), back);
            Vec3 want = s.trail.towed(back, s.way);
            if (want == null) continue;
            want = want.add(0, e instanceof LivingEntity && !o.willing() ? .3 : .1, 0);
            Vec3 d = want.subtract(e.position());
            if (!o.willing()) PULLED.put(e.getId(), s.trail.way(back, s.way));
            if (e == mc.player) {
                // Their own game's the one that moves them: a wall stops them here as it would anywhere.
                Vec3 v = d.lengthSqr() > 14 ? d.normalize().scale(3.7) : d;
                e.setDeltaMovement(v);
                e.resetFallDistance();
                continue;
            }
            Vec3 to = d.lengthSqr() > 64 ? want : e.position().add(d.scale(.75));
            if (d.lengthSqr() > 900 || !mc.level.noCollision(e, e.getBoundingBox().move(to.subtract(e.position())).deflate(.1))) continue;
            e.setPos(to);
        }
    }
    /** How far over they are, 0 to 1. */
    public static float lean(Entity e, float partial) { float[] k = LEANS.get(e.getId()); return k == null ? 0 : Mth.lerp(partial, k[0], k[1]); }

    /** Watching yourself from behind, what you're dragging is between you and your own eyes: whoever's in the way of that isn't drawn. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void inTheWay(RenderLivingEvent.Pre<?, ?> event) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        if (!camera.isDetached() || camera.getEntity() == null || ALL.isEmpty()) return;
        Shown mine = ALL.get(camera.getEntity().getId());
        LivingEntity e = event.getEntity();
        if (mine == null || mine.in.stream().noneMatch(o -> o.id() == e.getId())) return;
        Vec3 eye = camera.getPosition(), me = camera.getEntity().getEyePosition(event.getPartialTick()).subtract(eye), them = e.getPosition(event.getPartialTick()).add(0, e.getBbHeight() * .5, 0).subtract(eye);
        double along = Math.clamp(them.dot(me) / Math.max(1e-4, me.lengthSqr()), 0, 1), off = them.subtract(me.scale(along)).length();
        if (off < .9 + e.getBbHeight() * .4 || them.length() < 1.6 + e.getBbHeight() * .5) event.setCanceled(true);
    }

    /** Off their feet: heels out ahead of them, and everything else after. */
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void pre(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        float k = lean(e, event.getPartialTick());
        if (k <= .01F) return;
        Vec3 way = PULLED.getOrDefault(e.getId(), Vec3.directionFromRotation(0, e.yBodyRot));
        float t = (float) ((now() % 24000) + event.getPartialTick() + e.getId() * 7), flail = Mth.sin(t * .9F) * 7;
        var pose = event.getPoseStack();
        com.jayptucker.heroesevolved.render.PoseBracket.open(pose, e, com.jayptucker.heroesevolved.render.PoseBracket.Kind.LIVING);
        // Turned about the axis across the way they're going, at the middle of the body, so the feet lead a little and the head trails.
        float yaw = (float) Math.atan2(way.x, way.z);
        double mid = e.getBbHeight() * .5;
        pose.translate(0, mid, 0);
        pose.mulPose(Axis.YP.rotation(yaw));
        pose.mulPose(Axis.XP.rotationDegrees((-58 + flail) * k));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * .37F) * 14 * k));
        pose.mulPose(Axis.YP.rotation(-yaw));
        pose.translate(0, -mid, 0);
    }
    @SubscribeEvent public static void post(RenderLivingEvent.Post<?, ?> event) { com.jayptucker.heroesevolved.render.PoseBracket.close(event.getPoseStack(), event.getEntity(), com.jayptucker.heroesevolved.render.PoseBracket.Kind.LIVING); }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event) { ALL.clear(); PULLED.clear(); LEANS.clear(); turning = 0; }
}
