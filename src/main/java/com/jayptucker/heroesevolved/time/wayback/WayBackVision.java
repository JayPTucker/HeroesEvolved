package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.story.AvenueService;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.future.FutureWarning;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import com.jayptucker.heroesevolved.vibe.VibeService;
import com.jayptucker.heroesevolved.vibe.VibeVisions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Vibe owner sees the trip coming ({@code docs/time-travel-plan.md}, "The Vibe vision"): a few minutes after they log
 * in, once, they leave their body for one of Vibe's visions of the future, set in the past: the Last Day's ending held
 * still, Peter on one knee holding the blast, Sylar at his back with the sword drawn, and three people facing Sylar:
 * the Vibe owner, the Space-Time owner and one more (an ally of the Space-Time owner, or anyone online).
 * <p>
 * It is one of Vibe's own visions ({@link VibeVisions#staged}): ten seconds, the future's violet tint, unseen, on a leash,
 * Shift and a power key to come back. It comes only while the trip hasn't happened yet in the world, so a Vibe owner who
 * awakens later sees it too, unless the story is already done.
 */
public final class WayBackVision {
    /** How long a Vibe owner is online (or has had Vibe) before the vision comes. */
    public static final int DELAY_TICKS = 20 * 60 * 3;
    static final String SEEN = "heroesevolved_way_back_vision";
    private static final String TAG = "heroesevolved_way_back_vision_actor";
    /** How far in front of Sylar the three stand, and how far apart. */
    private static final double FACING = 3.4, APART = 1.5;
    /**
     * How far behind the three the watcher stands, and how far to one side. Nine straight back made the three small in
     * the first frame, and the middle one stood between the watcher and Sylar: close and a step aside, the first look is
     * over their shoulders at him.
     */
    private static final double WATCH = 5.5, ASIDE = 1.1;

    private static final class Staging {
        final UUID viber;
        final List<StoryActorEntity> actors = new ArrayList<>();
        Staging(UUID viber) { this.viber = viber; }
    }

    private static @Nullable Staging staging;
    /** Ticks each Vibe owner has been online since they logged in. */
    private static final Map<UUID, Integer> ONLINE = new HashMap<>();

    private WayBackVision() {}

    /** Whether the vision is being shown now (it holds Odessa's city while it is). */
    public static boolean staging() { return staging != null; }

    /**
     * One of the vision's figures, which the city must let in: it turns away every creature that isn't in a scene
     * (TimeIntroEvents.spawn), and it once turned these away too, so the viber saw Sylar facing no one. By tag: a figure
     * is spawned before it joins the list.
     */
    public static boolean isFigure(Entity entity) { return staging != null && entity.getTags().contains(TAG); }

    static void tick(MinecraftServer server) {
        Staging current = staging;
        if (current != null) {
            ServerPlayer viber = server.getPlayerList().getPlayer(current.viber);
            if (viber == null || !VibeVisions.watching(viber)) end(server);
        }
        if (server.getTickCount() % 20 != 0) return;
        WayBackData data = WayBackData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player instanceof FakePlayer || !VibeService.nativePower(player) || seen(player) || data.travelled()) {
                ONLINE.remove(player.getUUID());
                continue;
            }
            int online = ONLINE.merge(player.getUUID(), 20, Integer::sum);
            if (online < DELAY_TICKS || staging != null || data.owner() == null || !FutureWarning.eligible(player)) continue;
            show(player, false);
        }
    }

    /** Logging out starts the few minutes over. */
    public static void logout(ServerPlayer player) { ONLINE.remove(player.getUUID()); }

    static boolean seen(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(SEEN);
    }

    private static void mark(ServerPlayer player, boolean seen) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putBoolean(SEEN, seen);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    /** The admin's reset: this Vibe owner may have the vision again. */
    static void forget(ServerPlayer player) {
        mark(player, false);
        ONLINE.remove(player.getUUID());
    }

    /**
     * Shows the vision to {@code viber} now. {@code operator} (the admin console) skips the wait, the once-only rule and
     * the need for a Vibe owner, and works with no Space-Time owner known (then two others stand with the viber, if
     * anyone is online). Returns a refusal, or null.
     */
    public static @Nullable String show(ServerPlayer viber, boolean operator) {
        MinecraftServer server = viber.getServer();
        if (server == null) return "No server.";
        if (staging != null) return "The vision is already showing to someone.";
        if (!operator && !VibeService.nativePower(viber)) return viber.getName().getString() + " doesn't have Vibe.";
        if (WayBack.running() || !WayBack.cityFree(server)) return "Odessa's city is busy or still being built; try again in a moment.";
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        if (city == null) return "Odessa's city is missing.";
        WayBackData data = WayBackData.get(server);
        // Who stands with the viber: the Space-Time owner (known even offline), then one more.
        List<Figure> figures = new ArrayList<>();
        figures.add(new Figure(viber.getUUID(), viber.getGameProfile().getName()));
        ServerPlayer spaceTime = null;
        if (data.owner() != null && !data.owner().equals(viber.getUUID())) {
            figures.add(new Figure(data.owner(), data.ownerName()));
            spaceTime = server.getPlayerList().getPlayer(data.owner());
        } else if (operator) {
            spaceTime = server.getPlayerList().getPlayers().stream()
                    .filter(p -> p != viber && SpaceTimeService.awakened(p) && !(p instanceof FakePlayer)).findFirst().orElse(null);
            if (spaceTime != null) figures.add(new Figure(spaceTime.getUUID(), spaceTime.getGameProfile().getName()));
        } else {
            return "No owner of Space-Time is known in this world yet.";
        }
        ServerPlayer anchor = spaceTime;
        List<ServerPlayer> others = new ArrayList<>(server.getPlayerList().getPlayers().stream()
                .filter(p -> !(p instanceof FakePlayer) && figures.stream().noneMatch(f -> f.id().equals(p.getUUID()))).toList());
        others.sort((a, b) -> Boolean.compare(anchor != null && Allies.allied(anchor, b), anchor != null && Allies.allied(anchor, a)));
        while (figures.size() < 3 && !others.isEmpty()) {
            ServerPlayer next = others.removeFirst();
            figures.add(new Figure(next.getUUID(), next.getGameProfile().getName()));
        }
        Staging next = new Staging(viber.getUUID());
        staging = next;
        TimeIntroService.forceCity(city, true);
        clearStale(city);
        Vec3 sylar = VisionGeometry.sylar();
        Vec3 toward = VisionGeometry.swordArrival().subtract(sylar).multiply(1, 0, 1);
        toward = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toward.normalize();
        Vec3 side = new Vec3(-toward.z, 0, toward.x);
        float faceSylar = (float) (Mth.atan2(toward.x, -toward.z) * Mth.RAD_TO_DEG);
        for (int i = 0; i < figures.size(); i++) {
            double across = (i - (figures.size() - 1) / 2.0) * APART;
            Vec3 at = sylar.add(toward.scale(FACING)).add(side.scale(across));
            at = new Vec3(at.x, VisionGeometry.swordArrival().y, at.z);
            StoryActorEntity actor = StoryActorEntity.spawn(city, StoryActorEntity.Role.TRAVELER, at, faceSylar, TAG);
            if (actor == null) continue;
            actor.doubleOf(figures.get(i).id(), figures.get(i).name());
            next.actors.add(actor);
        }
        Vec3 feet = sylar.add(toward.scale(FACING + WATCH)).add(side.scale(ASIDE));
        feet = new Vec3(feet.x, VisionGeometry.swordArrival().y, feet.z);
        boolean began = VibeVisions.staged(viber, city, sylar, feet,
                Component.translatable("wayback.heroesevolved.vision"), operator,
                () -> {
                    PacketDistributor.sendToPlayer(viber, WayBack.heldCue(false));
                    mark(viber, true);
                },
                () -> end(server));
        if (!began) {
            end(server);
            return viber.getName().getString() + " can't have a vision now (busy, riding, mid-combo, or Vibe switched off).";
        }
        return null;
    }

    private record Figure(UUID id, String name) {}

    /** The vision is over: its figures go, the viber's held film clears, and the city is let go if nothing else is there. */
    private static void end(MinecraftServer server) {
        Staging current = staging;
        staging = null;
        if (current == null) return;
        current.actors.forEach(Entity::discard);
        ServerPlayer viber = server.getPlayerList().getPlayer(current.viber);
        if (viber != null) PacketDistributor.sendToPlayer(viber,
                new com.jayptucker.heroesevolved.network.TimeIntroPayload(com.jayptucker.heroesevolved.network.TimeIntroPayload.CANCEL));
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        if (city != null) {
            clearStale(city);
            if (!TimeIntroService.sceneRunning() && !AvenueService.running() && !PrologueService.running() && !WayBack.usingCity())
                TimeIntroService.forceCity(city, false);
        }
    }

    /** Figures a crashed server left behind. */
    private static void clearStale(ServerLevel city) {
        List<Entity> stale = new ArrayList<>();
        for (Entity entity : city.getAllEntities()) if (entity.getTags().contains(TAG)) stale.add(entity);
        stale.forEach(Entity::discard);
    }

    /** Ends a vision being shown (the admin's cancel): the viber comes back at once. */
    static void cancel(MinecraftServer server) {
        Staging current = staging;
        if (current == null) return;
        ServerPlayer viber = server.getPlayerList().getPlayer(current.viber);
        if (viber != null && VibeVisions.watching(viber)) VibeVisions.press(viber, true);
        end(server);
    }

    static void shutdown(MinecraftServer server) {
        cancel(server);
        ONLINE.clear();
    }

    /** For the console. */
    static String status() {
        return staging != null ? "The Vibe vision is showing." : "No Vibe vision showing.";
    }
}
