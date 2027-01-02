package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.TimeIntroPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.jayptucker.heroesevolved.time.wayback.TheftGeometry.*;

/**
 * Sylar takes Claire (the user, December 19, 2026; docs/volume-one/way-back-plan.md, "The theft"). Beaten in the frozen city, he
 * was shown how to travel by the one who came back to stop him, and folded away ({@link WayBackButterfly}); now he folds back into
 * the held moment at the street's mouth of the breach, steps through it, comes out of the hall's mouth, lays a hand on
 * Claire's shoulder where Noah holds her, and folds away with her. That changes the timeline: the years she lived after
 * the Last Day never happen (ClaireStory.stolen), which is how she comes to hang in the Wither's cage in the present.
 * Everyone in the past watches it as a film (client/effects/intro/TheftFilm), then Peter's scene begins
 * ({@link WayBackPeter}). In a world where he already took her (an earlier trip, or the console) it is skipped.
 * <p>
 * He is a story actor the server moves, so every traveller sees him at the same tick and he shows through the breach;
 * the film's Claire and Noah are drawn by each client (LastDayCinematic), and the take tells them she is gone.
 */
public final class WayBackTheft {
    private static final class Theft {
        final ServerLevel city;
        int t = -1;
        @Nullable StoryActorEntity sylar;

        Theft(ServerLevel city) { this.city = city; }
    }

    private static @Nullable Theft theft;

    private WayBackTheft() {}

    /** Whether the theft is playing now. */
    public static boolean running() { return theft != null; }

    /** For tests: Sylar's actor while he is to be seen, or null. */
    public static @Nullable StoryActorEntity sylar() { return theft == null ? null : theft.sylar; }

    /**
     * Sylar has folded away: he takes Claire now, and Peter's scene follows once he has. With her
     * already taken in this world, Peter's scene begins at once.
     */
    public static void begin(ServerLevel city, List<ServerPlayer> travellers) {
        end();
        if (ClaireStory.stolen(city.getServer())) {
            WayBackPeter.begin(city, travellers);
            return;
        }
        if (!com.jayptucker.heroesevolved.cutscene.Cutscenes.on(com.jayptucker.heroesevolved.cutscene.Cutscene.THEFT)) {
            // Its film is off: she is gone from the hall, and Peter's scene comes next.
            gone(city.getServer(), travellers);
            WayBackPeter.begin(city, travellers);
            return;
        }
        play(city, travellers);
    }

    /** The console showing it to {@code p} ({@code WayBackPast.show}), whether or not this world's Sylar has done it. */
    static void show(ServerLevel city, ServerPlayer p) {
        end();
        play(city, List.of(p));
    }

    private static void play(ServerLevel city, List<ServerPlayer> travellers) {
        theft = new Theft(city);
        for (ServerPlayer p : travellers) PacketDistributor.sendToPlayer(p, new TimeIntroPayload(TimeIntroPayload.PAST_THEFT));
    }

    /** Every tick of the moment after his escape (WayBackPast.tick). */
    static void tick(ServerLevel city, List<ServerPlayer> travellers) {
        Theft s = theft;
        if (s == null) return;
        int t = ++s.t;
        if (t == ARRIVE) s.sylar = appear(s, streetFrom(), streetIn());
        if (t == IN) vanish(s);
        if (t == EMERGE) s.sylar = appear(s, hallOut(), byClaire());
        StoryActorEntity sylar = s.sylar;
        if (sylar != null) {
            Vec3 at = TheftGeometry.sylar(t + 1);
            if (at != null) sylar.glide(at, onStreet(t) ? streetIn().add(0, 1.5, 0) : claire().add(0, 1.4, 0));
            sylar.setXRot(0);
            if (t >= THERE) sylar.face(turning(t + 1));
            if (t == HAND) sylar.pose(StoryActorEntity.Pose.HAND_ON_GLASS);
        }
        if (t == TAKE) take(s, travellers);
        if (t == LURCH) lurch(travellers);
        if (t >= END) {
            theft = null;
            if (!WayBackPast.showing()) WayBackPeter.begin(city, travellers);
        }
    }

    /** He folds into the moment at {@code at}, facing {@code toward}: violet, then his brass. */
    private static @Nullable StoryActorEntity appear(Theft s, Vec3 at, Vec3 toward) {
        Vec3 d = toward.subtract(at);
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        StoryActorEntity actor = StoryActorEntity.spawn(s.city, StoryActorEntity.Role.SYLAR, at, yaw, WayBackPast.TAG);
        if (actor == null) return null;
        actor.setNoAi(true);
        actor.glide(at, toward.add(0, 1.5, 0));
        actor.pose(StoryActorEntity.Pose.IDLE);
        // Hiro's sword, still in his hand from the street: the left, so the right is free for her shoulder.
        actor.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get()));
        SetPiecePayload.send(s.city, Piece.TIME_SNAP, at.add(0, 1, 0), at.add(0, 1.62, 0), 3, null);
        return actor;
    }

    /** He folds out of sight where he stands. */
    private static void vanish(Theft s) {
        StoryActorEntity actor = s.sylar;
        s.sylar = null;
        if (actor == null) return;
        SetPiecePayload.send(s.city, Piece.TIME_SNAP, actor.position().add(0, 1, 0), actor.getEyePosition(), 3, null);
        actor.discard();
    }

    /** Both gone: the timeline changes, and the clients stop drawing her. */
    private static void take(Theft s, List<ServerPlayer> travellers) {
        Vec3 her = claire();
        SetPiecePayload.send(s.city, Piece.TIME_SNAP, her.add(0, 1, 0), her.add(0, 1.5, 0), 3.5F, null);
        vanish(s);
        if (WayBackPast.showing()) for (ServerPlayer p : travellers) PacketDistributor.sendToPlayer(p, new TimeIntroPayload(TimeIntroPayload.PAST_TAKEN));
        else gone(s.city.getServer(), travellers);
    }

    /** She was never there: the world remembers it, everyone's view of the hall loses her, and they are told. */
    private static void gone(MinecraftServer server, List<ServerPlayer> travellers) {
        ClaireStory.steal(server);
        for (ServerPlayer p : travellers) {
            PacketDistributor.sendToPlayer(p, new TimeIntroPayload(TimeIntroPayload.PAST_TAKEN));
            p.sendSystemMessage(Component.translatable("wayback.heroesevolved.theft.taken").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        }
    }

    /** The whole frozen city lurches: something that always happened no longer will. */
    private static void lurch(List<ServerPlayer> travellers) {
        for (ServerPlayer p : travellers) {
            PacketDistributor.sendToPlayer(p, new CameraShakePayload(0.7F, 18));
            ScreenTintPayload.send(p, 0x707E58B8, 18, ScreenTintPayload.Style.FLASH);
            p.playNotifySound(ModSounds.TIME_UNSLOW.get(), SoundSource.PLAYERS, 1, 0.3F);
            if (!WayBackPast.showing()) p.sendSystemMessage(Component.translatable("wayback.heroesevolved.theft.lurch").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    /** The moment ended (everyone home, or the console): he goes, unfinished. */
    static void end() {
        Theft s = theft;
        theft = null;
        if (s != null && s.sylar != null) s.sylar.discard();
    }

    /** Where it is, for the console. */
    static String status() {
        Theft s = theft;
        if (s == null) return "";
        String beat = s.t < ARRIVE ? "about to fold in" : s.t < IN ? "at the breach" : s.t < EMERGE ? "crossing"
                : s.t < HAND ? "walking to Claire" : s.t < TAKE ? "his hand on Claire" : "gone with her";
        return "Sylar is taking Claire: " + beat + " (" + Math.max(0, s.t) / 20 + " s in)";
    }
}
