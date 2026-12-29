package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.MindPicturePayload;
import com.jayptucker.heroesevolved.network.MindsPayload;
import com.jayptucker.heroesevolved.telepathy.ThoughtKind;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * What this player's been told is in people's heads ({@link MindsPayload}), eased in and out so a picture opens and closes instead of
 * switching on, and what's been done to their own mind ({@link MindPicturePayload}). Drawn by {@code setpiece/ThoughtArt}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientMinds {
    public static final class Shown {
        public final int id;
        public ThoughtKind kind = ThoughtKind.NOTHING, before = ThoughtKind.NOTHING;
        public int about = -1, flags, left, full;
        /** Ticks since what's in there changed. */
        public int since;
        private float on, was, soon, soonWas;
        private boolean there;
        Shown(int id) { this.id = id; }
        public boolean is(int flag) { return (flags & flag) != 0; }
        public float on(float partial) { return Mth.lerp(partial, was, on); }
        /** How much of a warning it is: it's about to throw something. */
        public float soon(float partial) { return Mth.lerp(partial, soonWas, soon); }
    }
    private static final Map<Integer, Shown> ALL = new HashMap<>();
    private static ThoughtKind picture = ThoughtKind.NOTHING;
    private static int pictureLeft, pictureAge, lost;
    private ClientMinds() {}

    public static Collection<Shown> all() { return ALL.values(); }
    public static Shown get(int id) { return ALL.get(id); }
    /** Whether this mind's known to have nothing in it. */
    public static boolean blank(int id) { Shown s = ALL.get(id); return s != null && s.there && s.is(MindsPayload.EMPTY); }
    /** What somebody's put in their own head, and how much of it's there; or null. */
    public static ThoughtKind picture() { return pictureLeft > 0 ? picture : null; }
    public static float pictured(float partial) { return pictureLeft <= 0 ? 0 : Math.min(Mth.clamp((pictureAge + partial) / 5, 0, 1), Mth.clamp((pictureLeft - partial) / 8, 0, 1)); }

    public static void told(MindsPayload payload) {
        Set<Integer> now = new HashSet<>();
        for (MindsPayload.One o : payload.minds()) {
            now.add(o.id());
            Shown s = ALL.computeIfAbsent(o.id(), Shown::new);
            ThoughtKind kind = o.is(MindsPayload.EMPTY) ? ThoughtKind.NOTHING : ThoughtKind.of(o.kind());
            if (kind != s.kind || o.about() != s.about || (o.flags() ^ s.flags) != 0 && (o.is(MindsPayload.EMPTY) != s.is(MindsPayload.EMPTY) || o.is(MindsPayload.GIVEN) != s.is(MindsPayload.GIVEN))) { s.since = 0; s.before = s.kind; }
            s.kind = kind; s.about = o.about(); s.flags = o.flags(); s.left = o.left(); s.there = true;
            // The ring round it runs down as what was done to it runs out.
            if (s.since == 0 || s.left > s.full) s.full = s.left;
        }
        for (Shown s : ALL.values()) if (!now.contains(s.id)) s.there = false;
    }
    public static void pictured(MindPicturePayload payload) {
        ThoughtKind kind = ThoughtKind.of(payload.kind());
        if (kind == ThoughtKind.NOTHING) { lost = Math.max(lost, payload.ticks()); return; }
        picture = kind; pictureLeft = payload.ticks(); pictureAge = 0;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        if (lost > 0) lost--;
        if (pictureLeft > 0) { pictureLeft--; pictureAge++; }
        if (ALL.isEmpty()) return;
        ALL.values().removeIf(s -> {
            var body = mc.level == null ? null : mc.level.getEntity(s.id);
            s.was = s.on; s.soonWas = s.soon; s.since++;
            if (s.left > 0) s.left--;
            s.on = Mth.clamp(s.on + (s.there && body != null ? 1 / 6F : -1 / 5F), 0, 1);
            s.soon = Mth.clamp(s.soon + (s.is(MindsPayload.SOON) ? .34F : -.2F), 0, 1);
            return !s.there && s.on <= 0 && s.was <= 0;
        });
    }
    /** They've lost their place: for a second there's nothing to aim with and nothing in their hands to choose from. */
    @SubscribeEvent public static void layer(RenderGuiLayerEvent.Pre event) {
        if (lost > 0 && (event.getName().equals(VanillaGuiLayers.CROSSHAIR) || event.getName().equals(VanillaGuiLayers.HOTBAR))) event.setCanceled(true);
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event) { ALL.clear(); pictureLeft = lost = 0; }
}
