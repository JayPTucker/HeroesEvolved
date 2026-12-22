package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.jetbrains.annotations.Nullable;

/**
 * What this client knows of Sylar's last cut (network/LastCutPayload; endgame/LastCut): who runs him through, where,
 * with what, and when his last hit landed, so the film ({@link LastCutFilm}), the drawing
 * ({@code client/effects/setpiece/LastCutArt}) and the wounds ({@link WoundLayer}) all keep the server's beats
 * ({@link LastCutGeometry}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LastCutClient {
    private static @Nullable LastCutPayload cut;
    /** The island's floor and where the hole hangs, as the fight last said (the fight's view goes as it ends). */
    private static float floor = 64;

    private LastCutClient() {}

    /** The server's word. */
    public static void accept(LastCutPayload payload) {
        boolean fresh = cut == null || cut.start() != payload.start() && Math.abs(cut.start() - payload.start()) > 200;
        cut = payload;
        if (EndClientState.view().stage() != 0) floor = EndClientState.view().floor();
        LastCutFilm.begin(fresh);
        HeroesEvolved.LOGGER.info("The last cut: film from tick {}", payload.start());
    }

    public static @Nullable LastCutPayload cut() { return cut; }

    /** Ticks since his last hit landed (the film's clock), or -1 with none. */
    public static float t(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (cut == null || mc.level == null) return -1;
        return mc.level.getGameTime() + (mc.isPaused() ? 0 : partial) - cut.start();
    }

    public static @Nullable Entity stabber() { return entity(cut == null ? -1 : cut.stabber()); }

    public static @Nullable Entity sylar() { return entity(cut == null ? -1 : cut.sylar()); }

    /** Peter's or Claire's stand-in in his death (endgame/Reckoning), if they came. */
    public static @Nullable Entity company(ReckoningGeometry.Who who) {
        return who == ReckoningGeometry.Who.SYLAR ? sylar() : entity(cut == null ? -1 : who == ReckoningGeometry.Who.PETER ? cut.company().peter() : cut.company().claire());
    }

    /** From his last hit until he gets up: the victory's clock starts at minus this. */
    public static int before() { return cut == null ? LastCutGeometry.CUT_TICKS + EndGeometry.WORDS_TICKS : cut.after(); }

    /** How far his face is lifted to Peter and Claire as they talk to him, 0 to 1: up when she tells him to look, down again after. */
    public static float faceUp(float partial) {
        if (cut == null || cut.talk() == 0) return 0;
        float u = t(partial) - LastCutGeometry.CUT_TICKS;
        float up = Mth.clamp((u - ReckoningGeometry.lines(cut.company().cast())[0].at() - ReckoningGeometry.LOOKS_UP) / 14, 0, 1);
        float down = Mth.clamp((u - cut.talk() + 16) / 16, 0, 1);
        return up * up * (3 - 2 * up) * (1 - down * down * (3 - 2 * down));
    }

    private static @Nullable Entity entity(int id) {
        Minecraft mc = Minecraft.getInstance();
        return id < 0 || mc.level == null ? null : mc.level.getEntity(id);
    }

    /** Everyone he pulled to the island's heart with him, as this client knows them: himself, the watching, Peter and Claire. */
    public static java.util.List<Entity> gathered() {
        Minecraft mc = Minecraft.getInstance();
        java.util.List<Entity> out = new java.util.ArrayList<>();
        if (cut == null || mc.level == null) return out;
        for (Entity e : new Entity[]{sylar(), entity(cut.company().peter()), entity(cut.company().claire())}) if (e != null) out.add(e);
        for (var p : mc.level.players()) if (!p.isSpectator()) out.add(p);
        out.removeIf(e -> e.position().distanceToSqr(cut.ground()) > 24 * 24);
        return out;
    }

    /** Where the black hole hangs (or will): over where he stands for the cut. */
    public static Vec3 hole() {
        Vec3 known = HoleEatClient.core();
        if (cut == null) return known;
        return known != null && known.lengthSqr() > 0 ? known : HoleGeometry.spot(cut.ground(), floor);
    }

    /** The island's heart. */
    public static Vec3 centre() { return EndGeometry.center(floor); }

    /** Whether {@code e} is the stabber, out of sight as they cross to him. */
    public static boolean crossing(Entity e) {
        if (cut == null || e.getId() != cut.stabber()) return false;
        float t = t(0);
        return t >= LastCutGeometry.BLINK_OUT && t < LastCutGeometry.BLINK_IN;
    }

    /** Whether the stabber's blade is drawn running him through ({@code LastCutArt}) instead of in their hand. */
    public static boolean bladeDrawn(Entity e) {
        if (cut == null || e.getId() != cut.stabber() || cut.blade().isEmpty()) return false;
        float t = t(0);
        return t >= LastCutGeometry.THRUST - 2 && t < LastCutGeometry.BLAST;
    }

    /** Whether {@code stack} in {@code holder}'s hand is the blade drawn running him through (the hand's own is hidden). */
    public static boolean hides(Entity holder, ItemStack stack) {
        return holder != null && bladeDrawn(holder) && ItemStack.isSameItemSameComponents(stack, cut.blade());
    }

    /** How long {@code e} has worn the blade's shards (ticks since the burst), or -1. */
    public static float wounded(Entity e, float partial) {
        if (cut == null || e.getId() != cut.stabber() || cut.blade().isEmpty()) return -1;
        float since = t(partial) - LastCutGeometry.BLAST;
        return since < 0 ? -1 : since;
    }

    /** Out of sight while they cross (a Space-Time owner's blink; anyone else's rush is drawn as a streak). */
    @SubscribeEvent public static void hide(RenderPlayerEvent.Pre event) {
        if (crossing(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { forget(); }

    /** Done with it: the film is over, or this client left the End. */
    static void forget() { cut = null; }

    /** Whether this client is in the End (the film needs it). */
    static boolean inEnd() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension().equals(Level.END);
    }
}
