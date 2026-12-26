package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.jayptucker.heroesevolved.client.sound.MeteorRumble;
import com.jayptucker.heroesevolved.network.ClientCameraShakeState;
import com.jayptucker.heroesevolved.network.MeteorPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Meteors as this client knows them ({@link MeteorPayload}, every five ticks), run forward between packets on the
 * shared path ({@link MeteorGeometry#position}), and whether stars are falling tonight. Drawn by {@code MeteorArt}.
 * As one nears the ground here, the ground rumbles and shakes ({@link MeteorGeometry#rumble}, {@link MeteorRumble}),
 * harder the nearer this player is to where it will land and the closer it comes.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientMeteors {
    static final int STALE = 40;
    /** Further out than this (ticks) a meteor is set to the server's clock; nearer, it catches up. Under {@link #SLACK} is only the wire. */
    static final float SNAP = 20, SLACK = 1.5F;

    /** One meteor on this client's clock. */
    public static final class View {
        public final int id;
        public boolean great, held;
        /** How fast it falls now (1 its own pace, 0 held); white-hot from a firebender, ringing from a sonic blow. */
        public float pace = 1;
        public boolean hot, ringing;
        /** A piece of the End (newworld/Landfall), drawn in the End's light. */
        public boolean end;
        /** The telekinetics gripping it (entity ids). */
        public java.util.List<Integer> grips = java.util.List.of();
        public Vec3 start = Vec3.ZERO, land = Vec3.ZERO;
        Vec3 goal = Vec3.ZERO;
        public float elapsed;
        /** How much of its rock is left (0 to 1), eased toward the server's so a blow's loss shows as a shrink, not a jump. */
        public float mass = 1, massGoal = 1;
        /** Its body's entity id, or -1. */
        public int entity = -1;
        public int fall = 1;
        /** How fast it is drawn falling until the next tick: its pace, a little more or less while it catches up with the server. */
        float rate = 1;
        /** How far the server's clock was ahead of this one when last heard (ticks). */
        float drift;
        /** Where it was landing last tick, so a landing pushed aside slides between ticks too. */
        Vec3 landed = Vec3.ZERO;
        long heard;
        View(int id) { this.id = id; }

        /** How far down it is between ticks. */
        public float fallen(float partial) { return Mth.clamp((elapsed + rate * partial) / fall, 0, 1); }
        /** How many ticks of its fall it is into, between ticks. */
        public float ticks(float partial) { return fallen(partial) * fall; }
        /** Where it will land, between ticks. */
        public Vec3 landing(float partial) { return landed == Vec3.ZERO ? land : landed.lerp(land, partial); }
        /** Where it is in the sky between ticks. */
        public Vec3 sky(float partial) { return MeteorGeometry.position(start, landing(partial), fallen(partial), end); }
        /** Where it was {@code back} of its fall ago (for its trail). */
        public Vec3 behind(float partial, float back) { return MeteorGeometry.position(start, landing(partial), Math.max(0, fallen(partial) - back), end); }
        /** The rock's radius now, smaller for what has broken off it. */
        public float rock() { return MeteorGeometry.rock(great, mass); }
        /** How much of it is cracked through (0 whole, 1 about to break). */
        public float cracked() { return 1 - mass; }
        /** The ring it lands in: its blast, smaller for the rock it has lost. */
        public float blast() { return MeteorGeometry.blast(great) * MeteorGeometry.left(mass); }
    }

    private static final Map<Integer, View> VIEWS = new HashMap<>();
    private static float rumble, rumbleLoud;
    private static ClientLevel world;
    private static boolean starfall;
    private static long starfallSince;

    private ClientMeteors() {}

    public static Collection<View> views() { return VIEWS.values(); }

    /** How hard the ground rumbles here now, and how loud (previews). */
    public static float rumble() { return rumble; }
    public static float rumbleLoud() { return rumbleLoud; }

    public static boolean any() { return !VIEWS.isEmpty() || starfall; }

    /** Whether stars are falling tonight here, and since when. */
    public static boolean starfall() { return starfall; }
    public static long starfallSince() { return starfallSince; }

    public static void starfall(boolean on) {
        ClientLevel level = Minecraft.getInstance().level;
        if (on && !starfall) starfallSince = level == null ? 0 : level.getGameTime();
        starfall = on;
    }

    public static void accept(MeteorPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !Double.isFinite(p.start().lengthSqr()) || !Double.isFinite(p.land().lengthSqr())) return;
        if (world != level) { VIEWS.clear(); world = level; }
        if (p.ended()) { VIEWS.remove(p.id()); return; }
        View v = VIEWS.get(p.id());
        if (v == null) {
            if (VIEWS.size() >= 64) return;
            v = new View(p.id());
            v.land = p.land();
            VIEWS.put(p.id(), v);
        }
        // Pushed aside, it slides; a jump (a fresh view) snaps.
        if (v.goal == Vec3.ZERO || v.goal.distanceToSqr(p.land()) > 64) v.land = v.landed = p.land();
        v.goal = p.land();
        v.great = p.great();
        v.start = p.start();
        v.fall = Math.max(1, p.fall());
        v.held = p.held();
        v.pace = Mth.clamp(p.pace(), 0, 1);
        // A little behind or ahead (either side running slow), it catches up over the next ticks; it used to jump, and a
        // meteor that hops in the sky looks like a game short of frames. Far off, or first heard of, it is set.
        v.drift = p.elapsed() - v.elapsed;
        if (v.heard == 0 || Math.abs(v.drift) > SNAP) { v.elapsed = p.elapsed(); v.drift = 0; v.rate = v.pace; }
        v.hot = p.hot();
        v.ringing = p.ringing();
        v.end = p.end();
        v.grips = p.grips();
        v.massGoal = Mth.clamp(p.mass(), 0, 1);
        if (v.heard == 0) v.mass = v.massGoal;
        v.entity = p.entity();
        v.heard = level.getGameTime();
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        VIEWS.clear(); world = null; starfall = false;
        rumble = rumbleLoud = 0;
        MeteorRumble.stop(0);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (world != mc.level) { VIEWS.clear(); world = mc.level; }
        if (world == null) { rumble = rumbleLoud = 0; MeteorRumble.stop(0); return; }
        if (mc.isPaused()) return;
        long now = world.getGameTime();
        VIEWS.values().removeIf(v -> now - v.heard > STALE || v.elapsed > v.fall + 20);
        float shake = 0, loud = 0, nearness = 0;
        for (View v : VIEWS.values()) {
            v.elapsed += v.rate;
            float catchUp = Math.abs(v.drift) <= SLACK ? 0 : Mth.clamp(v.drift * 0.15F, -0.5F, 0.5F);
            v.rate = Math.max(0, v.pace + catchUp);
            v.drift -= v.rate - v.pace;
            v.landed = v.land;
            v.land = v.land.lerp(v.goal, 0.3);
            v.mass += (v.massGoal - v.mass) * 0.35F;
            if (mc.player == null) continue;
            int left = Math.max(0, Math.round(v.fall - v.elapsed));
            double d = mc.player.position().distanceTo(v.land);
            float rock = MeteorGeometry.left(v.mass);
            shake = Math.max(shake, MeteorGeometry.rumble(v.great, rock, left, d));
            float l = MeteorGeometry.rumbleLoud(v.great, rock, left, d);
            if (l > loud) { loud = l; nearness = MeteorGeometry.closeness(v.great, left); }
        }
        rumble = shake;
        rumbleLoud = loud;
        if (shake > 0.005F) ClientCameraShakeState.rumble(shake, now);
        MeteorRumble.update(loud, nearness, now);
    }
}
