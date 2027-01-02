package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.TimeIntroPayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.time.wayback.ButterflyGeometry.*;

/**
 * The butterfly effect (the user, December 21, 2026; docs/volume-one/way-back-plan.md): Sylar, one hit from dead, is saved by the
 * one person who would come back to stop it. It follows his second fight (story/sylar/FrozenCityFight) and plays on
 * {@link ButterflyGeometry}'s clock and stage as a film (client/effects/intro/ButterflyFilm); his theft of Claire
 * ({@link WayBackTheft}) follows it.
 * <p>
 * Why it is there: he has had Space-Time since long before this (that is how he moves in a stopped city), but nobody ever
 * taught him it could travel. The visitor's arrival shows him. So nothing is taken from the player, and what they came to
 * prevent happens because they came.
 * <p>
 * Whoever it is stands over him with the last blow raised, and it is at them their later self shouts (the user, the same
 * day: "they need to shout at the space-time user as they are about to kill Sylar"). He and the visitor are story actors the server moves, so every traveller sees the same beat; how much of the visitor is here is drawn
 * from the shared clock by each client. The travellers are stood round the road for it and put back after.
 */
public final class WayBackButterfly {
    /** Where someone stood before the scene, to be put back. */
    private record Stood(ServerPlayer player, Vec3 at, float yaw, float pitch, Vec3 stage) {}

    private static final class Scene {
        final ServerLevel city;
        final UUID who;
        final String name;
        final List<Stood> stood = new ArrayList<>();
        int t = -1;
        @Nullable StoryActorEntity sylar, visitor;
        /** Who has the last blow raised over him. */
        @Nullable ServerPlayer striker;

        Scene(ServerLevel city, UUID who, String name) { this.city = city; this.who = who; this.name = name; }
    }

    private static @Nullable Scene scene;

    private WayBackButterfly() {}

    /** Whether the scene is playing now. */
    public static boolean running() { return scene != null; }

    /** For tests: Sylar's actor and the visitor's while they are in the scene, or null. */
    public static @Nullable StoryActorEntity sylar() { return scene == null ? null : scene.sylar; }
    public static @Nullable StoryActorEntity visitor() { return scene == null ? null : scene.visitor; }
    /** For tests: ticks into the scene, or -1. */
    public static int ticks() { return scene == null ? -1 : scene.t; }

    /** Sylar is beaten: {@code who} is the one whose later self comes back (the holder, or whoever has Space-Time). */
    public static void begin(ServerLevel city, List<ServerPlayer> travellers, @Nullable ServerPlayer who) {
        end();
        if (who == null && !travellers.isEmpty()) who = travellers.getFirst();
        if (who == null) { WayBackTheft.begin(city, travellers); return; }
        if (!com.jayptucker.heroesevolved.cutscene.Cutscenes.on(com.jayptucker.heroesevolved.cutscene.Cutscene.BUTTERFLY)) {
            // Its film is off: he is gone, knowing how, and what he does with it comes next.
            learned(city, travellers, who.getUUID(), who.getGameProfile().getName());
            WayBackTheft.begin(city, travellers);
            return;
        }
        play(city, travellers, who);
    }

    /** The console showing it to {@code p} ({@code WayBackPast.show}). */
    static void show(ServerLevel city, ServerPlayer p) {
        end();
        play(city, List.of(p), p);
    }

    /** He saw how it is done: the world remembers who showed him, and they are told he is gone. */
    private static void learned(ServerLevel city, List<ServerPlayer> travellers, UUID who, String name) {
        if (city.getServer() != null) WayBackData.get(city.getServer()).read(who, name);
        for (ServerPlayer p : travellers)
            p.sendSystemMessage(Component.translatable(p.getUUID().equals(who) ? "wayback.heroesevolved.butterfly.gone_self" : "wayback.heroesevolved.butterfly.gone", name)
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
    }

    private static void play(ServerLevel city, List<ServerPlayer> travellers, ServerPlayer who) {
        Scene s = new Scene(city, who.getUUID(), who.getGameProfile().getName());
        scene = s;
        // The road as the frozen moment has it: nobody's wall across a shot.
        Vec3 stage = ButterflyGeometry.sylar();
        WayBackPast.restore(city, (int) stage.x - 10, (int) stage.z - 11, (int) stage.x + 8, (int) stage.z + 5);
        List<ServerPlayer> party = new ArrayList<>(travellers.stream().filter(p -> p.isAlive() && p.level() == city && !p.isSpectator()).toList());
        // Whoever it is about stands over him (someone else, if they aren't here to); everyone else round the road.
        ServerPlayer striker = party.remove(who) ? who : party.isEmpty() ? null : party.removeFirst();
        s.striker = striker;
        if (striker != null) {
            Vec3 to = grounded(city, strikes());
            s.stood.add(new Stood(striker, striker.position(), striker.getYRot(), striker.getXRot(), to));
            place(striker, to, yaw(to, stage), 14);
            WayBackHold.stand(striker);
        }
        for (int i = 0; i < party.size(); i++) {
            ServerPlayer p = party.get(i);
            Vec3 to = grounded(city, watching(i, party.size()));
            s.stood.add(new Stood(p, p.position(), p.getYRot(), p.getXRot(), to));
            place(p, to, yaw(to, stage), 0);
        }
        s.sylar = actor(city, StoryActorEntity.Role.SYLAR, stage, folds());
        if (s.sylar != null) {
            s.sylar.pose(Pose.KNEEL);
            // Hiro's sword, as he had it in the fight a moment ago.
            s.sylar.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get()));
        }
        // Here from the start, though nothing of them shows until they fold in (ButterflyGeometry.presence).
        s.visitor = actor(city, StoryActorEntity.Role.TRAVELER, folds(), strikes());
        if (s.visitor != null) {
            s.visitor.doubleOf(s.who, s.name);
            s.visitor.setCustomNameVisible(false);
        }
        List<Integer> cue = s.visitor == null ? List.of() : List.of(s.visitor.getId());
        for (ServerPlayer p : travellers) PacketDistributor.sendToPlayer(p, new TimeIntroPayload(TimeIntroPayload.PAST_BUTTERFLY, cue));
    }

    private static @Nullable StoryActorEntity actor(ServerLevel city, StoryActorEntity.Role role, Vec3 at, Vec3 toward) {
        at = grounded(city, at);
        StoryActorEntity actor = StoryActorEntity.spawn(city, role, at, yaw(at, toward), WayBackPast.TAG);
        if (actor == null) return null;
        actor.setNoAi(true);
        actor.glide(at, null);
        return actor;
    }

    /** Every tick of the moment (WayBackPast.tick). */
    static void tick(ServerLevel city, List<ServerPlayer> travellers) {
        Scene s = scene;
        if (s == null) return;
        int t = ++s.t;
        StoryActorEntity sylar = s.sylar, visitor = s.visitor;
        if (t == STRIKES && s.striker != null && s.striker.isAlive())
            com.jayptucker.heroesevolved.network.ArmPosePayload.show(s.striker, com.jayptucker.heroesevolved.ability.ArmPose.TIME_EXECUTE,
                    (int) com.jayptucker.heroesevolved.time.TimeMotion.BLOW_DONE);
        if (visitor != null) {
            visitor.glide(grounded(city, ButterflyGeometry.visitor(t + 1)), null);
            // At the one with the blow raised, never at him: it is their own hand they came back to stop.
            visitor.face(strikes().add(0, 1.5, 0));
            visitor.setXRot(0);
            if (t == APPEAR - 1) {
                Vec3 at = visitor.position();
                visitor.pose(Pose.STRIKE);
                SetPiecePayload.send(city, Piece.TIME_SNAP, at.add(0, 1, 0), at.add(0, 1.62, 0), 3.5F, null);
                for (ServerPlayer p : travellers) PacketDistributor.sendToPlayer(p, new CameraShakePayload(0.5F, 10));
            }
            if (t == SHOUT) for (ServerPlayer p : travellers)
                Speech.say(p, visitor, Component.translatable("wayback.heroesevolved.butterfly.name", s.name).withStyle(ChatFormatting.LIGHT_PURPLE),
                        VISITOR_VOICE, Component.translatable("wayback.heroesevolved.butterfly.no"), true);
            if (t == HANDS) visitor.pose(Pose.VANISH);
            if (t == AGAIN) visitor.pose(Pose.STRIKE);
            if (t == GONE) { visitor.discard(); s.visitor = null; }
        }
        if (sylar != null) {
            if (t == SEES) SetPiecePayload.send(city, Piece.SYLAR_INSIGHT, reaches(), sylar.position().add(0, 1.62, 0), 1, visitor);
            if (t == RISE) sylar.pose(Pose.STAND_UP);
            if (t == SAYS) for (ServerPlayer p : travellers) SylarVoice.tell(p, sylar, "story.heroesevolved.sylar.city.butterfly.piece");
            if (t == LAUGHS) {
                sylar.pose(Pose.LAUGH);
                for (ServerPlayer p : travellers) SylarVoice.tell(p, sylar, "story.heroesevolved.sylar.city.butterfly.idiot");
            }
            if (t == TURNS) {
                sylar.pose(Pose.IDLE);
                sylar.face(s.stood.isEmpty() ? folds() : s.stood.getFirst().stage().add(0, 1.5, 0));
                sylar.setXRot(0);
            }
            if (t == FOLD) {
                SetPiecePayload.send(city, Piece.TIME_SNAP, sylar.position().add(0, 1, 0), sylar.getEyePosition(), 3, null);
                sylar.discard();
                s.sylar = null;
                // His last words go with him.
                for (ServerPlayer p : travellers) {
                    var talk = com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p);
                    if (talk != null && talk.passing()) com.jayptucker.heroesevolved.story.dialogue.Dialogue.end(talk);
                }
                if (!WayBackPast.showing()) learned(city, travellers, s.who, s.name);
            }
        }
        if (t >= END) {
            end();
            if (!WayBackPast.showing()) WayBackTheft.begin(city, travellers);
        }
    }

    /** The pitch of the visitor's voice in the dialogue box. */
    private static final int VISITOR_VOICE = 100;

    /** It is over (or the moment ended): the actors go, and whoever is still where the scene stood them goes back. */
    static void end() {
        Scene s = scene;
        scene = null;
        if (s == null) return;
        if (s.striker != null) com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(s.striker, com.jayptucker.heroesevolved.ability.ArmPose.TIME_EXECUTE);
        if (s.sylar != null) s.sylar.discard();
        if (s.visitor != null) s.visitor.discard();
        for (Stood w : s.stood)
            if (!w.player.hasDisconnected() && w.player.isAlive() && w.player.level() == s.city && w.player.position().distanceToSqr(w.stage) < 4)
                place(w.player, w.at, w.yaw, w.pitch);
        WayBackHold.moved();
    }

    private static void place(ServerPlayer p, Vec3 at, float yaw, float pitch) {
        p.teleportTo(p.serverLevel(), at.x, at.y, at.z, yaw, pitch);
        p.absMoveTo(at.x, at.y, at.z, yaw, pitch);
        p.setYHeadRot(yaw);
        p.setYBodyRot(yaw);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
    }

    private static Vec3 grounded(ServerLevel city, Vec3 at) {
        return new Vec3(at.x, FrozenCityGeometry.stand(city, at.x, at.y + 1, at.z), at.z);
    }

    private static float yaw(Vec3 from, Vec3 to) { return (float) (Mth.atan2(-(to.x - from.x), to.z - from.z) * Mth.RAD_TO_DEG); }

    /** Where it is, for the console. */
    static String status() {
        Scene s = scene;
        if (s == null) return "";
        String beat = s.t < STRIKES ? "Sylar on one knee" : s.t < APPEAR ? (s.striker == null ? "somebody" : s.striker.getGameProfile().getName()) + " about to end him" : s.t < SEES ? s.name + " from later, fading" : s.t < LAUGHS ? "he sees how it is done"
                : s.t < GONE ? "he laughs" : s.t < FOLD ? "about to fold away" : "gone";
        return "The butterfly effect: " + beat + " (" + Math.max(0, s.t) / 20 + " s in)";
    }
}
