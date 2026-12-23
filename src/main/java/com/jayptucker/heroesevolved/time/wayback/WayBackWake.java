package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.network.TimeIntroPayload;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Sylar steps into the stopped second (the user, December 21, 2026: "a cutscene for the wayback scene for Sylar activating
 * his space-time powers to get into the time-stop with everyone else"). It follows the stab, once the holder has caught
 * the moment, plays on {@link WakeGeometry}'s clock as a film (client/effects/intro/WakeFilm), and hands over to his
 * second fight (story/sylar/FrozenCityFight) where it leaves him standing.
 * <p>
 * He and Peter are the held film's own people, drawn by every client on the shared clock, so the server only stands
 * everyone where he will find them, says his lines and counts. A film before a fight that can be lost is seen again: once
 * everyone has skipped it, it is over and he comes.
 */
public final class WayBackWake {
    private static final class Scene {
        final ServerLevel city;
        final Set<UUID> skipped = new HashSet<>();
        /** Ticks into the film; below nought the stab is still only held. */
        int t = -WakeGeometry.STILL_FOR - 1;
        boolean done;
        Scene(ServerLevel city) { this.city = city; }
    }

    private static @Nullable Scene scene;

    private WayBackWake() {}

    /** Whether it is coming or playing now (from the stab until his fight begins). */
    public static boolean running() { return scene != null; }

    /** For tests: ticks into the film (below nought before it), or {@code Integer.MIN_VALUE} with none. */
    public static int ticks() { return scene == null ? Integer.MIN_VALUE : scene.t; }

    /** The stab is held: he wakes in it, and his fight begins after (at once, if the film is off). */
    static void begin(ServerLevel city, List<ServerPlayer> travellers) {
        end();
        if (!Cutscenes.on(Cutscene.WAKE)) { FrozenCityFight.begin(city, travellers, WayBackPast.TAG); return; }
        scene = new Scene(city);
    }

    /** The console showing it to someone ({@code WayBackPast.show}). */
    static void show(ServerLevel city) {
        end();
        scene = new Scene(city);
    }

    /** {@code p}'s client has skipped the film. Once everyone still here has, there is nobody left to play it to. */
    public static void skipped(ServerPlayer p) {
        Scene s = scene;
        if (s != null && s.t >= 0) s.skipped.add(p.getUUID());
    }

    /** Straight to the end of it (the console's Next beat, and tests): his fight begins on the next tick. */
    static void finish() { if (scene != null) scene.done = true; }

    /** Every tick of the moment ({@code WayBackPast.tick}). */
    static void tick(ServerLevel city, List<ServerPlayer> travellers) {
        Scene s = scene;
        if (s == null) return;
        int t = ++s.t;
        if (t == 0) play(city, travellers);
        if (t == WakeGeometry.NEW) say(travellers, "new");
        if (t == WakeGeometry.STOPPED) say(travellers, "stopped");
        if (t == WakeGeometry.TWO) say(travellers, "two");
        if (t == WakeGeometry.HOLDING) say(travellers, "holding");
        // Off the screen before the film is: with no film on, a line still showing gets the big box, over the start of the fight.
        if (t == WakeGeometry.END - HUSHED) hush(travellers);
        boolean unwatched = t > 0 && !travellers.isEmpty() && travellers.stream().allMatch(p -> s.skipped.contains(p.getUUID()));
        if (t < WakeGeometry.END && !unwatched && !s.done) return;
        end();
        hush(travellers);
        if (!WayBackPast.showing()) FrozenCityFight.begin(city, travellers, WayBackPast.TAG, WakeGeometry.stands(), true);
    }

    private static void say(List<ServerPlayer> travellers, String line) {
        for (ServerPlayer p : travellers) SylarVoice.tell(p, null, "story.heroesevolved.sylar.city.wake." + line);
    }

    /** Cut short, what he was saying goes with the film: the next thing he does is come at you. */
    private static void hush(List<ServerPlayer> travellers) {
        for (ServerPlayer p : travellers) {
            var talk = com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p);
            if (talk != null && talk.passing()) com.jayptucker.heroesevolved.story.dialogue.Dialogue.end(talk);
        }
    }

    /** The film begins: the road as the frozen moment has it, everyone where he will find them, and every client told. */
    private static void play(ServerLevel city, List<ServerPlayer> travellers) {
        Vec3 stage = WakeGeometry.stands();
        WayBackPast.restore(city, (int) stage.x - 9, (int) stage.z - 9, (int) stage.x + 8, (int) stage.z + 9);
        List<ServerPlayer> party = new ArrayList<>(travellers.stream().filter(p -> p.isAlive() && p.level() == city && !p.isSpectator()).toList());
        ServerPlayer holder = WayBackHold.holder();
        if (holder != null && party.remove(holder)) party.addFirst(holder);
        for (int i = 0; i < party.size(); i++) {
            ServerPlayer p = party.get(i);
            Vec3 at = WakeGeometry.watching(i, party.size());
            at = new Vec3(at.x, FrozenCityGeometry.stand(city, at.x, at.y + 1, at.z), at.z);
            float yaw = (float) (Mth.atan2(-(stage.x - at.x), stage.z - at.z) * Mth.RAD_TO_DEG);
            p.stopRiding();
            p.teleportTo(city, at.x, at.y, at.z, yaw, 0);
            p.absMoveTo(at.x, at.y, at.z, yaw, 0);
            p.setYHeadRot(yaw);
            p.setYBodyRot(yaw);
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
        }
        WayBackHold.moved();
        for (ServerPlayer p : travellers) PacketDistributor.sendToPlayer(p, new TimeIntroPayload(TimeIntroPayload.PAST_WAKE));
    }

    /** It is over, or the moment ended. */
    static void end() { scene = null; }

    /** How long before the end his last line goes. */
    private static final int HUSHED = 6;

    /** Where it is, for the console. */
    static String status() {
        Scene s = scene;
        if (s == null) return "";
        int t = s.t;
        String beat = t < WakeGeometry.STIRS ? "everything held" : t < WakeGeometry.GRIP ? "Sylar breaking loose" : t < WakeGeometry.RAISE ? "drawing the sword out of Peter"
                : t < WakeGeometry.NEW ? "the blood off the blade" : "talking";
        return "Sylar steps into the stopped second: " + beat + (t < 0 ? "" : " (" + t / 20 + " s in)");
    }
}
