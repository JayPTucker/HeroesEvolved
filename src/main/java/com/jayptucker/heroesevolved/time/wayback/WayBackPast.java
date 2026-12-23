package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.cutscene.ChapterTitles;
import com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter;
import com.jayptucker.heroesevolved.network.BreachViewPayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.TimeIntroPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.bunker.PastBunker;
import com.jayptucker.heroesevolved.story.prologue.LastDayBreach;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import com.jayptucker.heroesevolved.vibe.VibeGeometry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The frozen moment on the server ({@link WayBackMoment} has its beats and places): everyone's past self standing in the
 * stasis hall, the earlier visit walking up to Sylar and thrown back at the touch, the stab, the breach (seen both ways,
 * with Vibe's views through it, as the Last Day's are, but shut to the travellers), and the one rule: don't touch your
 * past self.
 * <p>
 * One moment at a time, as there is one trip ({@link WayBack}). Its people are story actors tagged {@link #TAG}, which the
 * city lets in ({@link #isFigure}) and the trip clears when everyone goes home.
 */
public final class WayBackPast {
    public static final String TAG = "heroesevolved_way_back_past";
    /** Ticks between one crossing out of the hall and the next, so nobody is thrown back and forth. */
    private static final int CROSS_REST = 10;
    /** Ticks between two notes that the breach won't take you. */
    private static final int TURNED_REST = 200;
    /** Ticks between one touch of your past self and the next answering. */
    private static final int TOUCH_REST = 30;

    private record Figure(UUID id, String name) {}

    private static final class Moment {
        int m;
        /** Who the earlier visit is (the Space-Time owner and the allies with them), and its walkers once they appear. */
        final List<Figure> visit = new ArrayList<>();
        final List<StoryActorEntity> walkers = new ArrayList<>();
        /** Each traveller's past self, frozen in the hall. */
        final Map<UUID, StoryActorEntity> hall = new HashMap<>();
        final Set<Long> forced = new HashSet<>();
        /** Where each traveller was last tick (for crossing the breach), and when they last crossed or touched. */
        final Map<UUID, Vec3> last = new HashMap<>();
        final Map<UUID, Integer> crossed = new HashMap<>(), touched = new HashMap<>();
        BreachSnapshot hallSeen, streetSeen;
        final Map<UUID, ServerPlayer> viewing = new HashMap<>();
        /** Only one of its scenes is being shown (cutscene/Cutscenes): no visit, no hold, no fight. */
        boolean show;
        /** Columns of the city travellers broke or built in (BlockPos.asLong at y 0), put back when everyone goes home. */
        final Set<Long> changed = new HashSet<>();
    }

    private static @Nullable Moment moment;

    private WayBackPast() {}

    /** Whether the moment is running. */
    public static boolean running() { return moment != null; }

    /** Ticks since the party arrived, or -1 with no moment. */
    public static int ticks() { return moment == null ? -1 : moment.m; }

    /** One of the moment's people, whom the city must let in (it turns away every creature that isn't in a scene). */
    public static boolean isFigure(Entity entity) { return moment != null && entity.getTags().contains(TAG); }

    /** For tests: the earlier visit's walkers now, and the past selves in the hall. */
    public static List<StoryActorEntity> walkers() { return moment == null ? List.of() : List.copyOf(moment.walkers); }
    public static @Nullable StoryActorEntity pastSelf(UUID traveller) { return moment == null ? null : moment.hall.get(traveller); }

    // ------------------------------------------------------------------
    // Starting and ending
    // ------------------------------------------------------------------

    /**
     * The party has landed: the hall is put back as it was that evening and kept loaded, each traveller's past self
     * stands in it watching the breach, and the earlier visit is chosen (the Space-Time owner and the allies among them).
     */
    static void begin(ServerLevel city, ServerPlayer owner, List<ServerPlayer> travellers) {
        end(city);
        Moment next = new Moment();
        moment = next;
        clearStale(city);
        PrologueService.restoreBunker(city);
        force(city, next, true);
        Vec3 exit = VisionGeometry.finale().exit(), mouth = WayBackMoment.hallMouth();
        int i = 0;
        for (ServerPlayer p : travellers) {
            Vec3 at = LastDayBreach.watching(exit, i++);
            at = new Vec3(at.x, stand(city, at), at.z);
            float[] look = LastDayBreach.facing(at.add(0, 1.62, 0), mouth);
            StoryActorEntity self = StoryActorEntity.spawn(city, StoryActorEntity.Role.TRAVELER, at, look[0], TAG);
            if (self == null) continue;
            self.doubleOf(p.getUUID(), p.getGameProfile().getName());
            self.setNoAi(true);
            next.hall.put(p.getUUID(), self);
            next.last.put(p.getUUID(), p.position());
        }
        next.visit.add(new Figure(owner.getUUID(), owner.getGameProfile().getName()));
        for (ServerPlayer p : travellers)
            if (p != owner && Allies.allied(owner, p)) next.visit.add(new Figure(p.getUUID(), p.getGameProfile().getName()));
    }

    /**
     * A traveller breaks or builds at {@code pos} (by hand, or with a power once Sylar's fight is on): allowed for the
     * whole trip from the street up, and that column of the city is put back when everyone goes home, as his blows' are.
     * Below the street the city isn't redrawn, so the road stays (as it does under his blows). December 2026, the user:
     * "Blocks should be able to be broken"; only his fight allowed it, so before the stab and after he fell nobody could.
     *
     * @return whether the change may happen
     */
    public static boolean changed(BlockPos pos) {
        Moment current = moment;
        if (current == null || pos.getY() < com.jayptucker.heroesevolved.time.intro.city.CityGrid.STREET_Y) return false;
        current.changed.add(BlockPos.asLong(pos.getX(), 0, pos.getZ()));
        return true;
    }

    /** Puts back what the travellers broke or built between two corners of the city now, for a scene about to play there. */
    static void restore(ServerLevel city, int x0, int z0, int x1, int z1) {
        Moment current = moment;
        if (current == null) return;
        current.changed.removeIf(column -> {
            int x = BlockPos.getX(column), z = BlockPos.getZ(column);
            if (x < x0 || x > x1 || z < z0 || z > z1) return false;
            com.jayptucker.heroesevolved.time.intro.FractureCity.buildColumn(city, x, z);
            return true;
        });
    }

    /** Everyone has gone home: the moment's people go, the breach's views end, and the hall is let go. */
    static void end(ServerLevel city) {
        Moment current = moment;
        moment = null;
        ChapterTitles.end(Chapter.THREE);
        WayBackWake.end();
        com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.end(city);
        WayBackButterfly.end();
        WayBackTheft.end();
        WayBackPeter.end();
        WayBackHold.end();
        WayBackDust.clear();
        if (current == null) return;
        // What the travellers broke and built goes back as the frozen moment had it.
        if (city != null) for (long column : current.changed)
            com.jayptucker.heroesevolved.time.intro.FractureCity.buildColumn(city, BlockPos.getX(column), BlockPos.getZ(column));
        current.changed.clear();
        current.walkers.forEach(Entity::discard);
        current.hall.values().forEach(Entity::discard);
        for (ServerPlayer p : current.viewing.values()) {
            if (p.hasDisconnected()) continue;
            PacketDistributor.sendToPlayer(p, BreachViewPayload.ended(LastDayFinale.STREET_VIEW));
            PacketDistributor.sendToPlayer(p, BreachViewPayload.ended(LastDayFinale.HALL_VIEW));
        }
        if (city != null) {
            clearStale(city);
            force(city, current, false);
        }
    }

    /** People a crashed server left behind. */
    private static void clearStale(ServerLevel city) {
        List<Entity> stale = new ArrayList<>();
        for (Entity entity : city.getAllEntities()) if (entity.getTags().contains(TAG)) stale.add(entity);
        stale.forEach(Entity::discard);
    }

    /**
     * The hall lies south of what the city keeps loaded: its chunks (and the snapshot round its mouth the breach shows)
     * are held while the moment runs, and only those the city doesn't already hold are let go after.
     */
    private static void force(ServerLevel city, Moment current, boolean on) {
        if (!on) {
            for (long chunk : current.forced) city.setChunkForced((int) (chunk >> 32), (int) chunk, false);
            current.forced.clear();
            return;
        }
        BoundingBox box = PastBunker.bounds(PrologueService.bunkerOrigin());
        Vec3 mouth = WayBackMoment.hallMouth();
        int reach = BreachSnapshot.REACH + 2;
        int x0 = Math.min(box.minX(), (int) mouth.x - reach) >> 4, x1 = Math.max(box.maxX(), (int) mouth.x + reach) >> 4;
        int z0 = Math.min(box.minZ(), (int) mouth.z - reach) >> 4, z1 = Math.max(box.maxZ(), (int) mouth.z + reach) >> 4;
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                if (city.getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(x, z))) continue;
                city.setChunkForced(x, z, true);
                current.forced.add(((long) x << 32) | (z & 0xFFFFFFFFL));
            }
    }

    /** The top of whatever stands under (x, z) near {@code at}'s height: a slab's half, a floor's whole. */
    static double stand(ServerLevel city, Vec3 at) {
        BlockPos base = BlockPos.containing(at);
        for (int dy = 2; dy >= -2; dy--) {
            BlockPos pos = base.above(dy);
            VoxelShape shape = city.getBlockState(pos).getCollisionShape(city, pos);
            if (!shape.isEmpty() && shape.max(net.minecraft.core.Direction.Axis.Y) <= 1) {
                double top = pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
                // Only if there is room to stand on it.
                if (city.getBlockState(pos.above()).getCollisionShape(city, pos.above()).isEmpty()) return top;
            }
        }
        return at.y;
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    /**
     * The console shows {@code who} one of the past's scenes: the stab and then Sylar waking in it, or the moment as it is
     * once Sylar is beaten, and then the scene.
     */
    static void show(ServerLevel city, ServerPlayer who, com.jayptucker.heroesevolved.cutscene.Cutscene scene) {
        Moment current = moment;
        if (current == null) return;
        current.show = true;
        // The moment as they land in it: the chapter's title, before anything in it moves.
        if (scene == com.jayptucker.heroesevolved.cutscene.Cutscene.CHAPTER_THREE) {
            ChapterTitles.begin(Chapter.THREE, city, List.of(who), 1, true, p -> {});
            return;
        }
        if (scene == com.jayptucker.heroesevolved.cutscene.Cutscene.WAKE) {
            PacketDistributor.sendToPlayer(who, new TimeIntroPayload(TimeIntroPayload.PAST_STAB));
            WayBackWake.show(city);
            return;
        }
        for (int cue : new int[]{TimeIntroPayload.PAST_STAB, TimeIntroPayload.PAST_FIGHT, TimeIntroPayload.PAST_BEATEN})
            PacketDistributor.sendToPlayer(who, new TimeIntroPayload(cue));
        if (scene == com.jayptucker.heroesevolved.cutscene.Cutscene.BUTTERFLY) WayBackButterfly.show(city, who);
        else WayBackTheft.show(city, who);
    }

    /** Whether what plays now is only being shown to someone, and nothing it does may last. */
    static boolean showing() { return moment != null && moment.show; }

    static void tick(ServerLevel city, ServerPlayer owner, List<ServerPlayer> travellers) {
        Moment current = moment;
        if (current == null) return;
        // The chapter's title, as they land: nothing in the moment happens until everyone watching has seen it.
        boolean title = ChapterTitles.tick(Chapter.THREE);
        if (current.show) {
            WayBackWake.tick(city, travellers);
            WayBackButterfly.tick(city, travellers);
            WayBackTheft.tick(city, travellers);
            views(city, current, travellers);
            return;
        }
        int m = title ? -1 : current.m++;
        if (m == WayBackMoment.APPEAR) appear(city, current, travellers);
        if (WayBackMoment.visiting(m)) walk(current, m);
        if (m == WayBackMoment.REACH) reach(current, travellers);
        if (m == WayBackMoment.TOUCH) touch(city, current, travellers);
        if (m == WayBackMoment.LURCH) stab(city, travellers);
        if (m == WayBackMoment.STABBED) {
            // Peter's hold breaks, and the Space-Time owner catches it.
            WayBackHold.begin(owner, travellers);
            held(owner, travellers);
            // Held, and then he moves in it: his film, and after it the film's Sylar hands over to the real one.
            WayBackWake.begin(city, travellers);
        }
        if (m >= WayBackMoment.STABBED) {
            WayBackHold.tick(city.getServer(), travellers);
            WayBackWake.tick(city, travellers);
            com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.tick(city, travellers);
            WayBackButterfly.tick(city, travellers);
            WayBackTheft.tick(city, travellers);
            WayBackPeter.tick(city, travellers);
        }
        // The past selves never move: time is stopped round them.
        for (StoryActorEntity self : current.hall.values()) {
            self.setDeltaMovement(Vec3.ZERO);
            self.fallDistance = 0;
        }
        views(city, current, travellers);
        for (ServerPlayer p : travellers) cross(city, current, p);
    }

    /**
     * Skips to the next beat (the console's Next beat): whatever the beats between would have done is done now, so the
     * moment is in the state it would be. Returns what it skipped to.
     */
    static String next(ServerLevel city, ServerPlayer owner, List<ServerPlayer> travellers) {
        Moment current = moment;
        if (current == null) return "No moment is running.";
        if (ChapterTitles.running(Chapter.THREE)) {
            ChapterTitles.cut(Chapter.THREE);
            return "Skipped the chapter's title: the moment runs.";
        }
        int to = WayBackMoment.next(current.m);
        if (to < 0 && WayBackWake.running()) {
            WayBackWake.finish();
            tick(city, owner, travellers);
            return "Skipped to: Sylar's fight.";
        }
        if (to < 0) return "The moment is already held after the stab.";
        // Up to and through the beat's own tick, so what it does has been done.
        while (current.m <= to) tick(city, owner, travellers);
        return "Skipped to: " + WayBackMoment.beat(to) + ".";
    }

    /** Where the moment is, for the console (and the hold, once there is one). */
    static String status() {
        Moment current = moment;
        if (current == null) return "";
        String hold = WayBackHold.status(), wake = WayBackWake.status(), fight = com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.status(),
                butterfly = WayBackButterfly.status(), theft = WayBackTheft.status(), peter = WayBackPeter.status();
        String title = ChapterTitles.status(Chapter.THREE);
        return (title.isEmpty() ? "" : title + "; ") + WayBackMoment.beat(current.m) + " (" + current.m / 20 + " s in)" + (hold.isEmpty() ? "" : "; " + hold) + (wake.isEmpty() ? "" : "; " + wake)
                + (fight.isEmpty() ? "" : "; " + fight) + (butterfly.isEmpty() ? "" : "; " + butterfly) + (theft.isEmpty() ? "" : "; " + theft) + (peter.isEmpty() ? "" : "; " + peter);
    }

    // ------------------------------------------------------------------
    // The earlier visit
    // ------------------------------------------------------------------

    /** Up the avenue, where the awakening arrived: a fold, and there they are (as the vision brought them). */
    private static void appear(ServerLevel city, Moment current, List<ServerPlayer> travellers) {
        int n = current.visit.size();
        for (int i = 0; i < n; i++) {
            Vec3 at = WayBackMoment.visitAt(i, n, WayBackMoment.APPEAR);
            Vec3 toward = WayBackMoment.ring(i).subtract(at);
            float yaw = (float) (Mth.atan2(-toward.x, toward.z) * Mth.RAD_TO_DEG);
            StoryActorEntity walker = StoryActorEntity.spawn(city, StoryActorEntity.Role.TRAVELER, at, yaw, TAG);
            if (walker == null) continue;
            walker.doubleOf(current.visit.get(i).id(), current.visit.get(i).name());
            walker.setNoAi(true);
            current.walkers.add(walker);
            com.jayptucker.heroesevolved.effects.AbilityEffects.send(city,
                    com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.TIME_FOLD, at, at.add(0, 2.2, 0), 1);
        }
        Vec3 from = VisionGeometry.swordArrival();
        city.playSound(null, BlockPos.containing(from), ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, 1.2F, 0.8F);
        for (ServerPlayer p : travellers)
            p.sendSystemMessage(Component.translatable("wayback.heroesevolved.earlier").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
    }

    /** Each walks their fixed path up the road's edge to his elbow: nothing stops them (it already happened). */
    private static void walk(Moment current, int m) {
        int n = current.walkers.size();
        for (int i = 0; i < n; i++) {
            StoryActorEntity walker = current.walkers.get(i);
            Vec3 at = WayBackMoment.visitAt(i, n, m + 1), step = at.subtract(WayBackMoment.visitAt(i, n, m));
            walker.glide(at, null);
            walker.setXRot(0);
            // Turned along the way they walk (a step a tick is too small for glide to turn them), then to the sword.
            if (step.horizontalDistanceSqr() > 1e-6) {
                float yaw = (float) (Mth.atan2(-step.x, step.z) * Mth.RAD_TO_DEG);
                walker.setYRot(yaw);
                walker.setYBodyRot(yaw);
                walker.setYHeadRot(yaw);
            } else if (WayBackMoment.walked(i, m + 1) >= 1) walker.face(VisionGeometry.swordHand());
        }
    }

    /** At his elbow, all of them reach for the sword hand together. */
    private static void reach(Moment current, List<ServerPlayer> travellers) {
        int n = current.walkers.size();
        Vec3 hand = VisionGeometry.swordHand();
        for (int i = 0; i < n; i++) {
            StoryActorEntity walker = current.walkers.get(i);
            walker.glide(WayBackMoment.ring(i), null);
            walker.face(hand);
            walker.pose(StoryActorEntity.Pose.REACH);
        }
        for (ServerPlayer p : travellers) p.playNotifySound(ModSounds.TIME_SLOW_STOP.get(), SoundSource.PLAYERS, 0.6F, 1.3F);
    }

    /** The touch: a flash at the sword hand and they are gone, thrown back to Ted's side minutes earlier. */
    private static void touch(ServerLevel city, Moment current, List<ServerPlayer> travellers) {
        Vec3 hand = VisionGeometry.swordHand();
        SetPiecePayload.send(city, Piece.TIME_SNAP, hand, hand.add(0, 1, 0), 2.2F, null);
        current.walkers.forEach(Entity::discard);
        current.walkers.clear();
        for (ServerPlayer p : travellers) {
            ScreenTintPayload.send(p, 0x80CBB8FF, 16, ScreenTintPayload.Style.FLASH);
            p.playNotifySound(ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, 1, 0.7F);
            p.playNotifySound(ModSounds.TIME_UNSLOW.get(), SoundSource.PLAYERS, 0.7F, 0.6F);
            p.sendSystemMessage(Component.translatable("wayback.heroesevolved.thrown").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        }
    }

    /** The frame lurches and the sword goes in anyway: you already tried to stop it, and it happened. */
    private static void stab(ServerLevel city, List<ServerPlayer> travellers) {
        for (ServerPlayer p : travellers) {
            PacketDistributor.sendToPlayer(p, new TimeIntroPayload(TimeIntroPayload.PAST_STAB));
            PacketDistributor.sendToPlayer(p, new CameraShakePayload(0.45F, 18));
            p.playNotifySound(ModSounds.TIME_UNSLOW.get(), SoundSource.PLAYERS, 1, 0.45F);
            p.playNotifySound(SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.9F, 0.6F);
            p.sendSystemMessage(Component.translatable("wayback.heroesevolved.stab").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        }
    }

    /**
     * Held again after the stab: what the breach shows (the hall, which nobody may enter), and for the owner, what holding
     * it costs and how to go home.
     */
    private static void held(ServerPlayer owner, List<ServerPlayer> travellers) {
        for (ServerPlayer p : travellers)
            p.sendSystemMessage(Component.translatable("wayback.heroesevolved.hall_hint").withStyle(ChatFormatting.GRAY));
        owner.sendSystemMessage(Component.translatable("wayback.heroesevolved.hold_hint").withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------
    // The breach, both ways
    // ------------------------------------------------------------------

    /** Vibe's views through both mouths, as the Last Day sends them, and who stands at each far side every few ticks. */
    private static void views(ServerLevel city, Moment current, List<ServerPlayer> travellers) {
        Vec3 street = WayBackMoment.streetMouth(), hall = WayBackMoment.hallMouth(), normal = new Vec3(0, 0, 1);
        if (current.hallSeen == null) {
            if (!BreachSnapshot.ready(city, hall) || !BreachSnapshot.ready(city, street)) return;
            current.hallSeen = BreachSnapshot.capture(city, hall);
            current.streetSeen = BreachSnapshot.capture(city, street);
        }
        for (ServerPlayer p : travellers) {
            if (current.viewing.containsKey(p.getUUID())) continue;
            current.viewing.put(p.getUUID(), p);
            PacketDistributor.sendToPlayer(p, new BreachViewPayload(LastDayFinale.STREET_VIEW, street, 0, normal, hall, 0, normal,
                    WayBack.TRIP_CAP, BreachViewPayload.ROUTE_NONE, current.hallSeen));
            PacketDistributor.sendToPlayer(p, new BreachViewPayload(LastDayFinale.HALL_VIEW, hall, 0, normal, street, 0, normal,
                    WayBack.TRIP_CAP, BreachViewPayload.ROUTE_NONE, current.streetSeen));
        }
        if (current.m % com.jayptucker.heroesevolved.network.BreachActorsPayload.UPDATE_TICKS == 0) {
            LastDayBreach.actors(city, LastDayFinale.STREET_VIEW, hall, travellers);
            LastDayBreach.actors(city, LastDayFinale.HALL_VIEW, street, travellers);
        }
    }

    /**
     * The breach is open in the held frame and the hall shows through it, but it is a night the travellers already lived,
     * and nobody goes through: whoever walks into the street's mouth is turned back on the side they came from. Anyone
     * already in the hall (only the console can put them there) may still come out through the hall's.
     */
    private static void cross(ServerLevel city, Moment current, ServerPlayer p) {
        Vec3 before = current.last.put(p.getUUID(), p.position());
        if (before == null || p.isPassenger()) return;
        if (throughBreach(before, p.position())) {
            // Back where they stood, eased off the mouth.
            double away = Math.signum(before.z - WayBackMoment.streetMouth().z);
            p.teleportTo(city, before.x, before.y, before.z, p.getYRot(), p.getXRot());
            if (p instanceof net.neoforged.neoforge.common.util.FakePlayer) p.moveTo(before.x, before.y, before.z, p.getYRot(), p.getXRot());
            p.setDeltaMovement(0, 0, away * 0.3);
            p.hurtMarked = true;
            current.last.put(p.getUUID(), before);
            if (current.m - current.crossed.getOrDefault(p.getUUID(), -1000) >= TURNED_REST) {
                current.crossed.put(p.getUUID(), current.m);
                p.sendSystemMessage(Component.translatable("wayback.heroesevolved.breach_shut").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
            }
            city.playSound(null, BlockPos.containing(before), ModSounds.VIBE_BREACH.get(), SoundSource.PLAYERS, 0.6F, 0.6F);
            return;
        }
        if (current.m - current.crossed.getOrDefault(p.getUUID(), -1000) < CROSS_REST
                || !through(before, p.position(), WayBackMoment.hallMouth())) return;
        Vec3 out = VisionGeometry.finale().entry().add(0, 0, 1.8);
        out = new Vec3(out.x, stand(city, out), out.z);
        p.teleportTo(city, out.x, out.y, out.z, 0, p.getXRot());
        if (p instanceof net.neoforged.neoforge.common.util.FakePlayer) p.moveTo(out.x, out.y, out.z, 0, p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        current.last.put(p.getUUID(), p.position());
        current.crossed.put(p.getUUID(), current.m);
        city.playSound(null, BlockPos.containing(out), ModSounds.VIBE_BREACH.get(), SoundSource.PLAYERS, 0.8F, 1.4F);
    }

    /**
     * Whether something that stood at {@code was} and now at {@code now} walked, ran or flew through the breach's street
     * mouth (it may not). A step longer than anything moves in a tick (3.9 blocks) is a placing (a phase change's smoke, a
     * console's teleport) and is left be.
     */
    public static boolean throughBreach(Vec3 was, Vec3 now) {
        return was.distanceToSqr(now) <= STEP * STEP && through(was, now, WayBackMoment.streetMouth());
    }

    /** The longest step anything takes in a tick ({@code SpeedService.swept}'s limit); longer is a placing. */
    private static final double STEP = 3.9;

    /**
     * Whether a body that stood at {@code was} and now at {@code now} went through the mouth at {@code center}. Its waist
     * or its chest will do: the street's mouth is drawn where the film has it, a block over the road, so a waist line
     * alone passes under it.
     */
    static boolean through(Vec3 was, Vec3 now, Vec3 center) {
        Vec3 normal = new Vec3(0, 0, 1);
        for (double up : new double[] {0.9, 1.5})
            if (VibeGeometry.crossing(was.add(0, up, 0), now.add(0, up, 0), center, normal, LastDayFinale.BREACH_W, LastDayFinale.BREACH_H) != null)
                return true;
        return false;
    }

    /** Where the hall is: past selves stand there, and travellers may walk round it. */
    static boolean inHall(Vec3 at) {
        return PastBunker.bounds(PrologueService.bunkerOrigin()).isInside(BlockPos.containing(at));
    }

    // ------------------------------------------------------------------
    // Don't touch your past self
    // ------------------------------------------------------------------

    /**
     * {@code player} laid a hand on {@code figure}. If it is their own past self (in the hall, or walking up in the earlier
     * visit), the whole frozen city lurches and they are warned, and once the moment is held it costs the holder a large
     * piece of their grip ({@link WayBackHold#touched}). Returns whether it was theirs.
     */
    public static boolean touched(ServerPlayer player, Entity figure) {
        Moment current = moment;
        if (current == null || !(figure instanceof StoryActorEntity actor) || !figure.getTags().contains(TAG)
                || actor.doubleOf().filter(player.getUUID()::equals).isEmpty()) return false;
        if (current.m - current.touched.getOrDefault(player.getUUID(), -1000) < TOUCH_REST) return true;
        current.touched.put(player.getUUID(), current.m);
        lurch(player);
        player.sendSystemMessage(Component.translatable("wayback.heroesevolved.touched").withStyle(ChatFormatting.RED));
        if (player.getServer() != null) WayBackHold.touched(player.getServer());
        return true;
    }

    /** The frozen city lurching, for everyone in it. */
    private static void lurch(ServerPlayer toucher) {
        if (toucher.getServer() == null) return;
        for (ServerPlayer p : WayBack.travellers(toucher.getServer())) {
            PacketDistributor.sendToPlayer(p, new CameraShakePayload(0.6F, 14));
            ScreenTintPayload.send(p, 0x707E58B8, 14, ScreenTintPayload.Style.FLASH);
            p.playNotifySound(ModSounds.TIME_UNSLOW.get(), SoundSource.PLAYERS, 1, 0.35F);
        }
    }
}
