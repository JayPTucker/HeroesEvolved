package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.DazeView;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.network.VisionReachPayload;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Space-Time vision's two reaches, on the Combo key, as a combo is: Sylar's sword in the held moment of act one
 * (he glints gold as a combo's foe does, "[C] Grab the sword"), and Ted once he has asked to be taken away
 * ("[C] Reach for Ted", the same glint on him). The prompt shows only where {@link VisionGeometry}'s reach says the
 * server will take it.
 *
 * <p>It also sets how much the world swims ({@link DazeView#fuzzy}): in the held moment, more the nearer Sylar you come
 * (clear beyond {@link VisionGeometry#BLUR_FROM}), and as time spins back ({@link VisionSpin}); and how hot the edges of
 * sight burn ({@link DazeView#heat}) while a hand reaches into Ted's light.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class VisionReach {
    private VisionReach() {}

    /** How far off the line of sight the sword hand or Ted may be and still be what the key reaches for, in degrees. */
    private static final double SWORD_CONE = 55, TED_CONE = 60;
    /** How long the hand burns, as the server's own burn runs (TimeIntroService.BURN_TICKS). */
    private static final int BURN_TICKS = 40;

    /** Ted's entity id once he has asked (-1 before and after), and when this player's hand went into his light. */
    private static int tedId = -1;
    /** Someone has taken hold of the sword: no prompt, glint or swimming while the grab plays. */
    private static boolean taken;
    private static long burnAt = -1;
    /** The beat the key would reach for now: {@link VisionReachPayload#SWORD}, {@link VisionReachPayload#TED}, or -1. */
    private static int aimed = -1;

    /** Ted has asked to be taken away: he can be reached for. */
    static void ted(int id) { tedId = id; }

    /** Someone has reached (for the sword, or for Ted), or the moment has passed. */
    static void done() {
        tedId = -1;
        if (IntroScene.isStill()) taken = true;
    }

    /** This player's hand went into the light. */
    static void burn(long now) { burnAt = now; tedId = -1; }

    static void reset() {
        tedId = -1;
        burnAt = -1;
        aimed = -1;
        taken = false;
        DazeView.fuzzy = 0;
        DazeView.heat = 0;
    }

    /** Whether the held moment is showing, before the grab. */
    private static boolean held() { return IntroScene.isStill() && IntroScene.stillSpun < 0 && !taken && !IntroScene.watchOnly; }

    /** Sylar glints (the film draws him into the outline) while you're within sight of reaching him. */
    static boolean swordGlows() {
        Minecraft mc = Minecraft.getInstance();
        return held() && mc.player != null && flat(mc.player.position(), VisionGeometry.sylar()) <= VisionGeometry.BLUR_FROM;
    }

    /** Whether {@code entity} glints for this player: Ted, while he can be reached for. */
    public static boolean glows(Entity entity) {
        return tedId >= 0 && entity.getId() == tedId && entity.level().isClientSide;
    }

    /** The key's beat now, by the same reaches the server checks. */
    private static int beat(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null || !mc.player.isAlive()) return -1;
        Vec3 eye = mc.player.getEyePosition();
        if (held() && VisionGeometry.reachesSword(eye) && facing(mc, VisionGeometry.swordHand(), SWORD_CONE))
            return VisionReachPayload.SWORD;
        if (tedId >= 0 && VisionGeometry.reachesTed(mc.player.position())) {
            Entity ted = mc.level.getEntity(tedId);
            if (ted != null && facing(mc, ted.getBoundingBox().getCenter(), TED_CONE)) return VisionReachPayload.TED;
        }
        return -1;
    }

    private static boolean facing(Minecraft mc, Vec3 at, double cone) {
        Vec3 to = at.subtract(mc.player.getEyePosition());
        return to.lengthSqr() < 1e-4 || to.normalize().dot(mc.player.getViewVector(1)) >= Math.cos(Math.toRadians(cone));
    }

    private static double flat(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }

    /** The Combo key was pressed: reaches for the beat it shows, if any, and says whether it did. */
    public static boolean press() {
        int beat = beat(Minecraft.getInstance());
        if (beat < 0) return false;
        PacketDistributor.sendToServer(new VisionReachPayload(beat));
        aimed = -1;
        return true;
    }

    /** The prompt under the crosshair ("[C] Grab the sword"), or null when there is nothing to reach for. */
    public static Component prompt() {
        if (aimed < 0) return null;
        String key = aimed == VisionReachPayload.SWORD ? "vision.heroesevolved.grab_sword" : "vision.heroesevolved.reach_ted";
        return Component.translatable(key, ModKeyMappings.COMBO.getTranslatedKeyMessage());
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            aimed = -1;
            DazeView.fuzzy = DazeView.heat = 0;
            return;
        }
        aimed = beat(mc);
        // The nearer the held moment, the more it swims; and everything swims as time spins back.
        float fuzz = held() ? VisionGeometry.blur(flat(mc.player.position(), VisionGeometry.sylar())) : 0;
        // The way back: two of you in one moment. Near your own past self (in the hall, or walking up) it swims faintly.
        // (Never over a film: the lens isn't you, and it is what everyone is meant to be looking at.)
        if (MomentFilm.playing()) fuzz = 0;
        else if (IntroScene.inMoment()) fuzz = Math.max(fuzz, echo(mc));
        DazeView.fuzzy = Math.max(fuzz, VisionSpin.blur(0));
        // The hand in Ted's light: the edges of sight burn, worst as it is thrown back.
        float heat = 0;
        if (burnAt >= 0) {
            float age = mc.level.getGameTime() - burnAt;
            if (age > BURN_TICKS + 20) burnAt = -1;
            else heat = Mth.clamp(age / 12, 0, 1) * Mth.clamp((BURN_TICKS + 20 - age) / 24, 0, 1);
        }
        DazeView.heat = heat;
    }

    /** How much the world swims for being near your own past self ({@code WayBackMoment.echo}). */
    private static float echo(Minecraft mc) {
        double reach = com.jayptucker.heroesevolved.time.wayback.WayBackMoment.ECHO_FROM, nearest = Double.MAX_VALUE;
        java.util.UUID me = mc.player.getUUID();
        for (var self : mc.level.getEntitiesOfClass(com.jayptucker.heroesevolved.story.actor.StoryActorEntity.class,
                mc.player.getBoundingBox().inflate(reach), a -> a.doubleOf().filter(me::equals).isPresent()))
            nearest = Math.min(nearest, self.distanceTo(mc.player));
        return nearest == Double.MAX_VALUE ? 0 : com.jayptucker.heroesevolved.time.wayback.WayBackMoment.echo(nearest);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { reset(); }
}
