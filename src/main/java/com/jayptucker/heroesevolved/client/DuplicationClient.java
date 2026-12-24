package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.PowerResources.Resource;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.duplication.DupGeometry;
import com.jayptucker.heroesevolved.duplication.DuplicationService;
import com.jayptucker.heroesevolved.duplication.GettingAround;
import com.jayptucker.heroesevolved.duplication.PaperSolids;
import com.jayptucker.heroesevolved.gui.HudGauges;
import com.jayptucker.heroesevolved.gui.HudGauges.Gauge;
import com.jayptucker.heroesevolved.network.ClientPowerState;
import com.jayptucker.heroesevolved.network.SelvesPayload;
import com.jayptucker.heroesevolved.network.SelvesViewPayload;
import com.jayptucker.heroesevolved.network.SoarPayload;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Duplication on this screen: who belongs to whom, which of your own others are in your way, whose eyes you are looking out
 * of, the little figures at the top left, and pushing against a wall until there is one of you under your feet.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class DuplicationClient {
    /** The view folds shut in this many ticks, and opens again in this many. */
    private static final float SHUTS = 2, OPENS = 3;
    /** How long a wall is pushed against before they climb it, so that walking up to one is only walking up to it. */
    private static final int PUSH = 9;
    private static final double SEEN_WITHIN = 10;
    private static final int CITRON = 0xFFE4F23A, CORAL = 0xFFFF7A5C, CREAM = 0xFFFFF1D6, LEFT_AT_HOME = 0xFFBFB49A;

    private static @Nullable SelvesPayload mine;
    /** Everybody's others, by whose they are; gathered once a tick. */
    private static final Map<Integer, List<ShapeDecoy>> BODIES = new HashMap<>();
    /** Which way each of them faced, newest first, a tick apart. */
    private static final Map<Integer, float[]> FACED = new HashMap<>();
    /** How far each of your own has thinned to its cut edge, last tick and this. */
    private static final Map<Integer, float[]> THIN = new HashMap<>();
    /** Foes at somebody's back that you can't see from where you are. */
    private static List<LivingEntity> behind = List.of();
    private static int eyes = -1, eyesNext = -1;
    private static long screenAt = -1000, struckAt = -1000;
    private static int pushed;
    private static boolean climbing;

    private DuplicationClient() {}

    // ---- What the server says

    public static void selves(SelvesPayload p) { mine = p; }
    /** How many of you there are. */
    public static int count() { return mine == null ? 1 : 1 + mine.others().size(); }

    public static void view(SelvesViewPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (p.kind() == SelvesViewPayload.BRIDGE) { PaperSolids.add(mc.level, p.entity(), p.from(), p.to(), p.ticks()); return; }
        screenAt = mc.level.getGameTime();
        eyesNext = p.kind() == SelvesViewPayload.LOOK ? p.entity() : -1;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        mine = null; eyes = eyesNext = -1; pushed = 0; climbing = false; behind = List.of();
        BODIES.clear(); FACED.clear(); THIN.clear();
    }

    // ---- Each tick

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) { logout(null); return; }
        if (mc.isPaused()) return;
        BODIES.clear();
        if (!ClientReserves.any("duplication")) { FACED.clear(); THIN.clear(); behind = List.of(); eyes = eyesNext = -1; climbing = false; mine = null; return; }
        for (Entity e : mc.level.entitiesForRendering()) if (e instanceof ShapeDecoy d && d.copy() && d.isAlive()) BODIES.computeIfAbsent(d.ownerId(), k -> new ArrayList<>()).add(d);
        FACED.keySet().removeIf(id -> mc.level.getEntity(id) == null);
        for (ClientReserves.Held h : ClientReserves.of("duplication")) if (mc.level.getEntity(h.entity) instanceof LivingEntity who) {
            faced(who);
            for (ShapeDecoy d : bodies(h.entity)) faced(d);
        }
        if (mc.level.getGameTime() - screenAt >= SHUTS) eyes = eyesNext;
        if (p.swinging && p.swingTime == 0) struckAt = mc.level.getGameTime();
        thin(mc, p);
        ClientReserves.Held h = ClientReserves.get(p.getId(), "duplication");
        behind = h != null && h.flag(DuplicationService.EYES) ? behind(mc, p) : List.of();
        climb(mc, p, h);
    }
    private static void faced(LivingEntity e) {
        float[] was = FACED.computeIfAbsent(e.getId(), k -> { float[] all = new float[10]; java.util.Arrays.fill(all, e.yBodyRot); return all; });
        System.arraycopy(was, 0, was, 1, was.length - 1);
        was[0] = e.yBodyRot;
    }

    public static List<ShapeDecoy> bodies(int owner) { return BODIES.getOrDefault(owner, List.of()); }
    /** Which way {@code e} was facing {@code ago} ticks ago. */
    public static float facedYaw(LivingEntity e, float ago, float partial) {
        float now = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot), at = ago - partial;
        float[] was = FACED.get(e.getId());
        if (was == null || at <= 0) return now;
        int i = Math.min(was.length - 2, (int) at);
        return Mth.rotLerp(Math.min(1, at - i), was[i], was[i + 1]);
    }
    /** Ticks since your own last blow began: what you do goes out to the others along the ground. */
    public static float struck(float partial) { return Minecraft.getInstance().level == null ? 1000 : Minecraft.getInstance().level.getGameTime() - struckAt + partial; }

    // ---- Out of your way

    /** Whoever of yours stands between the eye and the foe you are looking at (or between the eye and you) thins to a cut edge. */
    private static void thin(Minecraft mc, LocalPlayer p) {
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 eye = camera.getPosition(), aim = new Vec3(camera.getLookVector());
        List<ShapeDecoy> own = bodies(p.getId());
        THIN.keySet().removeIf(id -> own.stream().noneMatch(d -> d.getId() == id));
        if (own.isEmpty()) return;
        LivingEntity foe = aimed(mc, p, eye, aim);
        Vec3 to = foe != null ? foe.getBoundingBox().getCenter() : camera.isDetached() ? p.getEyePosition() : eye.add(aim.scale(1.6));
        for (ShapeDecoy d : own) {
            float[] k = THIN.computeIfAbsent(d.getId(), id -> new float[2]);
            k[0] = k[1];
            k[1] = Math.clamp(k[1] + (between(eye, to, d) ? .3F : -.25F), 0, 1);
        }
    }
    private static @Nullable LivingEntity aimed(Minecraft mc, LocalPlayer p, Vec3 eye, Vec3 aim) {
        LivingEntity best = null;
        double least = 1e9;
        Vec3 end = eye.add(aim.scale(22));
        for (LivingEntity t : mc.level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1), t -> t != p && t.isAlive() && !(t instanceof ShapeDecoy d && d.ownerId() == p.getId()))) {
            if (t.getBoundingBox().inflate(.5).clip(eye, end).isEmpty()) continue;
            double far = t.distanceToSqr(eye);
            if (far < least) { least = far; best = t; }
        }
        return best;
    }
    private static boolean between(Vec3 eye, Vec3 to, ShapeDecoy d) {
        Vec3 line = to.subtract(eye), mid = d.position().add(0, d.getBbHeight() * .5, 0).subtract(eye);
        double far = line.length(), along = mid.dot(line) / Math.max(.01, far);
        if (along < -.3 || along > far - .35) return false;
        Vec3 off = mid.subtract(line.scale(along / Math.max(.01, far)));
        return off.horizontalDistance() < .62 && Math.abs(off.y) < 1.3;
    }
    /** 0 as they are, 1 only their cut edge. */
    public static float thinned(int entity, float partial) {
        float[] k = THIN.get(entity);
        return k == null ? 0 : (float) DupGeometry.ease(Mth.lerp(partial, k[0], k[1]));
    }

    // ---- Eyes

    /** Out of whose eyes the view is, or -1: their own body isn't drawn round them. */
    public static int eyes() { return eyes; }
    public static @Nullable TempestCamera.Shot shot(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (eyes < 0 || mc.player == null || mc.getCameraEntity() != mc.player || !(mc.level.getEntity(eyes) instanceof ShapeDecoy d)) return null;
        return new TempestCamera.Shot(d.getEyePosition(partial), mc.player.getViewYRot(partial), mc.player.getViewXRot(partial));
    }
    /** How far the view has folded shut from both sides like a paper screen, 0 to 1. */
    public static float screen(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0;
        float t = mc.level.getGameTime() - screenAt + partial;
        return t < 0 || t > SHUTS + OPENS ? 0 : t < SHUTS ? (float) DupGeometry.ease(t / SHUTS) : 1 - (float) DupGeometry.ease((t - SHUTS) / OPENS);
    }

    /** Eyes in the Back: whoever is close behind any one of you, and isn't in front of you to be seen. */
    public static List<LivingEntity> behind() { return behind; }
    private static List<LivingEntity> behind(Minecraft mc, LocalPlayer p) {
        if (p.tickCount % 3 != 0) return behind.stream().filter(LivingEntity::isAlive).toList();
        List<LivingEntity> all = new ArrayList<>(), out = new ArrayList<>();
        all.add(p);
        all.addAll(bodies(p.getId()));
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        for (LivingEntity one : all) {
            Vec3 way = Vec3.directionFromRotation(0, one.getYRot());
            for (LivingEntity foe : mc.level.getEntitiesOfClass(LivingEntity.class, one.getBoundingBox().inflate(SEEN_WITHIN, 4, SEEN_WITHIN), t -> t instanceof Enemy && t.isAlive() && !t.isInvisible())) {
                Vec3 to = foe.position().subtract(one.position()).multiply(1, 0, 1);
                boolean back = to.lengthSqr() < 1 || to.normalize().dot(way) < .2, seen = foe.getEyePosition().subtract(eye).normalize().dot(aim) > .62 && p.hasLineOfSight(foe);
                if (back && !seen && !out.contains(foe) && one.hasLineOfSight(foe)) out.add(foe);
            }
        }
        out.sort(java.util.Comparator.comparingDouble(foe -> all.stream().mapToDouble(foe::distanceToSqr).min().orElse(1e9)));
        return List.copyOf(out.subList(0, Math.min(5, out.size())));
    }

    // ---- Up a wall

    private static int level() {
        return ClientPowerState.getSnapshot().abilities().stream().filter(a -> a.unlocked() && a.abilityId().equals(ModAbilities.DUPLICATION_ID)).mapToInt(a -> a.level()).findFirst().orElse(0);
    }
    /** Ladder: keep pushing against a wall, and one of you is under your feet, and then over your head. The server is told when it starts and stops. */
    private static void climb(Minecraft mc, LocalPlayer p, ClientReserves.@Nullable Held h) {
        boolean pushes = h != null && !h.spent() && mc.screen == null && p.isAlive() && !p.isSpectator() && mc.options.keyUp.isDown() && !mc.options.keyShift.isDown() && p.horizontalCollision
                && !p.onClimbable() && !p.isInWater() && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying && !SoarClient.active();
        if (!climbing) {
            pushed = pushes && level() >= GettingAround.LADDER && tall(mc, p) ? pushed + 1 : 0;
            if (pushed < PUSH) return;
            climbing = true;
            told(true);
        } else if (!pushes) {
            // Over the top of it, with a last push to be standing there.
            if (mc.options.keyUp.isDown() && !p.horizontalCollision && p.getDeltaMovement().y > 0) p.setDeltaMovement(p.getDeltaMovement().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(.16)).multiply(1, 0, 1).add(0, .3, 0));
            climbing = false; pushed = 0;
            told(false);
            return;
        }
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, GettingAround.CLIMB, v.z);
        p.resetFallDistance();
        // The server lets go of one who has nothing left to climb with.
        if (++pushed > PUSH + 30 && !h.flag(DuplicationService.CLIMBING)) { climbing = false; pushed = -20; }
    }
    /** Higher than anybody could just step or jump up. */
    private static boolean tall(Minecraft mc, LocalPlayer p) {
        Vec3 way = Vec3.directionFromRotation(0, p.getYRot()).scale(.35);
        return !mc.level.noCollision(p, p.getBoundingBox().move(way).move(0, 1.05, 0).contract(0, .8, 0));
    }
    private static void told(boolean up) { PacketDistributor.sendToServer(new SoarPayload(SoarPayload.CLIMB, 0, 0, up, false)); }

    // ---- The little figures at the top left

    /** One for each of you, with its own hearts: the one you are in first, then everyone out, and those still folded in as a sheet edge on. */
    static void gauges(ClientReserves.Held h, List<Gauge> gauges) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !ClientPowerState.holds(Resource.OTHERS)) return;
        List<SelvesPayload.Self> others = mine == null ? List.of() : mine.others();
        int limit = Math.max(1 + others.size(), mine == null ? 1 + Math.round(h.capacity) : mine.limit());
        float full = p.getMaxHealth() / Math.max(1, 1 + others.size()), own = mine == null || others.isEmpty() ? p.getHealth() : mine.own();
        boolean flash = HudGauges.flash();
        gauges.add(figure(own, full, h.spent() ? flash ? CREAM : CORAL : CREAM, 1).label(h.spent() ? "BESIDE YOURSELF" : h.surging() ? "FULL HOUSE" : hearts(own), h.spent() ? CORAL : h.surging() ? CITRON : HudGauges.LABEL));
        for (SelvesPayload.Self o : others) gauges.add(figure(o.hearts(), full, CITRON, 1).label(hearts(o.hearts())));
        if (h.surging()) return;
        for (int i = 1 + others.size(); i < limit; i++) gauges.add(figure(0, 1, CREAM, .22F));
        if (mine != null && mine.home()) gauges.add(figure(DupGeometry.HOME_HEARTS, DupGeometry.HOME_HEARTS, LEFT_AT_HOME, 1).label("HOME"));
        // A Full House's own ring comes up with the first of it, and says when it is ready.
        if (h.glowShown > .02F && !h.spent()) {
            boolean ready = h.glow >= 1;
            int tint = ready && flash ? 0xFFFFFFFF : CITRON;
            gauges.add(Gauge.ring(h.glowShown, tint).middle(ready ? "OK" : Integer.toString(Math.round(h.glowShown * 100)), tint).label("FULL HOUSE", ready ? tint : HudGauges.LABEL));
        }
    }
    private static String hearts(float health) { float n = Math.round(health) / 2F; return (n == (int) n ? Integer.toString((int) n) : Float.toString(n)) + " \u2764"; }
    private static Gauge figure(float health, float full, int colour, float wide) {
        float k = full <= 0 ? 0 : Math.clamp(health / full, 0, 1);
        return Gauge.ring(k, health > 0 && health <= 2 && HudGauges.flash() ? CORAL : colour).decorate((g, x, y) -> small(g, x + HudGauges.SIZE / 2F, y + HudGauges.SIZE / 2F - 6, wide));
    }
    /** You, twelve pixels high, from the front, cut out in cream: {@code wide} of your width (a sheet nearly edge on is a sliver). */
    private static void small(GuiGraphics g, float cx, float top, float wide) {
        if (!(Minecraft.getInstance().player instanceof AbstractClientPlayer p)) return;
        PlayerSkin skin = p.getSkin();
        ResourceLocation at = skin.texture();
        int arm = skin.model() == PlayerSkin.Model.SLIM ? 3 : 4;
        g.pose().pushPose();
        g.pose().translate(cx, top, 0);
        g.pose().scale(.375F * wide, .375F, 1);
        int edge = CREAM;
        g.fill(-5, -1, 5, 9, edge);
        g.fill(-5 - arm, 7, 5 + arm, 21, edge);
        g.fill(-5, 19, 5, 33, edge);
        for (int layer = 0; layer < 2; layer++) {
            boolean over = layer == 1;
            g.blit(at, -4, 0, 8, 8, over ? 40 : 8, 8, 8, 8, 64, 64);
            g.blit(at, -4, 8, 8, 12, 20, over ? 36 : 20, 8, 12, 64, 64);
            g.blit(at, -4 - arm, 8, arm, 12, 44, over ? 36 : 20, arm, 12, 64, 64);
            g.blit(at, 4, 8, arm, 12, over ? 52 : 36, 52, arm, 12, 64, 64);
            g.blit(at, -4, 20, 4, 12, 4, over ? 36 : 20, 4, 12, 64, 64);
            g.blit(at, 0, 20, 4, 12, over ? 4 : 20, 52, 4, 12, 64, 64);
        }
        g.pose().popPose();
    }
}
