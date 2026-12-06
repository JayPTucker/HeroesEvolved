package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.jayptucker.heroesevolved.network.ClientCameraShakeState;
import com.jayptucker.heroesevolved.network.MeteorBoomPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * A meteor's booms as this client hears and feels them ({@link MeteorBoomPayload}). The server sends each one the moment
 * it goes off; here it waits for the distance: a landing jolts the ground first ({@link MeteorGeometry#feltAfter}, through
 * the rock), then the sound arrives ({@link MeteorGeometry#heardAfter}, at the speed of sound), from the boom's direction,
 * as loud as the distance leaves it, the near recording close by and the low rolling one far off, and its air blast
 * rattles the camera a little.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class MeteorBooms {
    /** At most this many booms wait at once. */
    static final int MOST = 64;
    /** The sound is placed this far from the ear toward the boom, so it comes from the right side at its own loudness. */
    static final double PLACED = 8;

    private static final class Pending {
        final Vec3 at;
        final boolean great;
        final MeteorGeometry.Boom boom;
        final float left;
        final long sent, felt, heard;
        boolean jolted;

        Pending(Vec3 at, boolean great, MeteorGeometry.Boom boom, float left, long sent, long felt, long heard) {
            this.at = at; this.great = great; this.boom = boom; this.left = left; this.sent = sent; this.felt = felt; this.heard = heard;
        }
    }

    /** A boom this client heard: what it was, how far off, how many ticks after it went off, how loud, how hard it shook. */
    public record Heard(MeteorGeometry.Boom boom, boolean great, double distance, int after, float loud, float shake, boolean nearSound) {}

    private static final List<Pending> PENDING = new ArrayList<>();
    private static ClientLevel world;
    private static Heard last;
    private static float lastJolt;

    private MeteorBooms() {}

    /** The last boom heard here, or null (previews). */
    public static Heard last() { return last; }

    /** How hard the last landing's jolt shook the ground here (previews). */
    public static float lastJolt() { return lastJolt; }

    public static void accept(MeteorBoomPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !Double.isFinite(p.at().lengthSqr())) return;
        if (world != mc.level) { PENDING.clear(); world = mc.level; }
        double d = mc.player.getEyePosition().distanceTo(p.at());
        if (d > MeteorGeometry.heard(p.great()) || PENDING.size() >= MOST) return;
        long now = mc.level.getGameTime();
        Pending boom = new Pending(p.at(), p.great(), MeteorGeometry.Boom.of(p.boom()), Math.max(0, Math.min(1, p.left())), now,
                now + MeteorGeometry.feltAfter(d), now + MeteorGeometry.heardAfter(d));
        // Right beside it there is nothing to wait for.
        if (!run(mc, boom, now)) PENDING.add(boom);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { PENDING.clear(); world = null; last = null; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (world != mc.level) { PENDING.clear(); world = mc.level; }
        if (world == null || mc.player == null || mc.isPaused() || PENDING.isEmpty()) return;
        long now = world.getGameTime();
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            if (now < p.sent - 20 || now > p.heard + 200) { it.remove(); continue; }
            if (run(mc, p, now)) it.remove();
        }
    }

    /** Lets {@code p} do whatever is due by {@code now}; true once it is over. */
    private static boolean run(Minecraft mc, Pending p, long now) {
        double d = mc.player.getEyePosition().distanceTo(p.at);
        if (!p.jolted && now >= p.felt) {
            p.jolted = true;
            if (p.boom == MeteorGeometry.Boom.LANDED) {
                float jolt = MeteorGeometry.jolt(p.great, p.left, d);
                if (jolt > 0.01F) ClientCameraShakeState.start(jolt, MeteorGeometry.joltTicks(p.great, d));
                lastJolt = jolt;
            }
        }
        if (now < p.heard) return false;
        float loud = MeteorGeometry.loud(p.great, p.boom, p.left, d);
        boolean nearSound = d < MeteorGeometry.near(p.great);
        if (loud > 0.01F) {
            Vec3 ear = mc.gameRenderer.getMainCamera().getPosition();
            Vec3 to = p.at.subtract(ear);
            Vec3 from = to.length() <= PLACED ? p.at : ear.add(to.normalize().scale(PLACED));
            SoundEvent sound = (nearSound ? ModSounds.METEOR_BOOM_NEAR : ModSounds.METEOR_BOOM_FAR).get();
            float pitch = (p.boom == MeteorGeometry.Boom.SHED ? 1.08F : 1) * (0.96F + 0.08F * mc.level.random.nextFloat());
            mc.getSoundManager().play(new SimpleSoundInstance(sound.getLocation(), SoundSource.WEATHER, Math.min(1, loud), pitch,
                    RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, from.x, from.y, from.z, false));
        }
        float rattle = MeteorGeometry.rattle(p.great, p.boom, p.left, d);
        if (rattle > 0.01F) ClientCameraShakeState.start(rattle, 10);
        last = new Heard(p.boom, p.great, d, (int) (now - p.sent), loud, rattle, nearSound);
        return true;
    }
}
