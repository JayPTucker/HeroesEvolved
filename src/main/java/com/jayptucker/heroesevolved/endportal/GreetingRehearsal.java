package com.jayptucker.heroesevolved.endportal;

import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.EndView;
import com.jayptucker.heroesevolved.endgame.Greeting;
import com.jayptucker.heroesevolved.endgame.InheritanceView;
import com.jayptucker.heroesevolved.endgame.SealView;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.EndBattlePayload;
import com.jayptucker.heroesevolved.network.PlungePayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.endportal.PlungeGeometry.*;

/**
 * Spat out over the island and spoken to by the Dragon, as the console shows it to someone (cutscene/Cutscenes): on the
 * new End's island, as Sylar's death is ({@code endgame/DeathRehearsal}), with a stand-in for the Dragon. It follows
 * {@link Plunge}'s own clock through the same steps.
 */
public final class GreetingRehearsal implements Rehearsal {
    private static final float FLOOR = 64;

    private static @Nullable GreetingRehearsal playing;
    private @Nullable UUID watcher;
    private @Nullable ServerLevel end;
    private @Nullable Vec3 at, in;
    private @Nullable EnderDragon dragon;
    private @Nullable Greeting greeting;
    private boolean speaking;

    /** {@code p} has had enough of it (Plunge.seen); false if this isn't what they were watching. */
    static boolean seen(ServerPlayer p) {
        if (playing == null || !p.getUUID().equals(playing.watcher)) return false;
        if (playing.speaking) { playing.greeting.skip(); }
        return true;
    }

    @Override public @Nullable String refuses(ServerPlayer p) {
        ServerLevel there = p.getServer().getLevel(NewWorld.END);
        if (there == null) return "this server has no new End to play it in";
        if (playing != null) return "someone else is being shown it";
        if (EndBattle.active() || EndBattle.greeting()) return "the End fight is on";
        for (ServerPlayer other : there.players()) if (other != p) return "someone is in the new End, where it plays";
        return null;
    }

    @Override public void set(ServerPlayer p) {
        playing = this;
        watcher = p.getUUID();
        end = p.getServer().getLevel(NewWorld.END);
        var spot = Plunge.spot(end, 1);
        at = spot.at();
        in = spot.in();
        Cutscenes.place(p, end, at, faces(in), 0);
    }

    @Override public boolean ready(ServerPlayer p) {
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (!end.hasChunk(x, z)) return false;
        return true;
    }

    @Override public void begin(ServerPlayer p) {
        dragon = EntityType.ENDER_DRAGON.create(end);
        dragon.setInvulnerable(true);
        dragon.moveTo(at.x, at.y + 40, at.z);
        Greeting.standIn(dragon, true);
        greeting = new Greeting(end, dragon, at, in, () -> playing == this && !p.hasDisconnected() ? List.of(p) : List.of());
        end.addFreshEntity(dragon);
        view(p);
        PacketDistributor.sendToPlayer(p, new PlungePayload(PlungePayload.ARRIVE, end.getGameTime(), at, in, List.of(watcher), dragon.getId(), List.of(PlungePayload.height(at.y))));
    }

    @Override public boolean tick(ServerPlayer p, int t) {
        if (greeting == null) return true;
        int arrive = arrive(1);
        if (t % 5 == 0 || greeting.changed()) view(p);
        if (t < arrive) {
            Plunge.breach(end, at, in, 1, t);
            Plunge.out(p, end, at, in, 0, 1, at, t, true);
            greeting.tick();
            return false;
        }
        if (!speaking) {
            speaking = true;
            greeting.begin();
            PacketDistributor.sendToPlayer(p, new PlungePayload(PlungePayload.GREET, end.getGameTime(), at, in, List.of(watcher), dragon.getId(), greeting.words()));
        }
        Plunge.hold(p, end, at, faces(in));
        return greeting.tick();
    }

    /** What the fight would tell their client of it: how to hold its body. */
    private void view(ServerPlayer p) {
        PacketDistributor.sendToPlayer(p, new EndBattlePayload(new EndView(EndBattle.GREETING, 1, 0, greeting.t(), dragon.getId(), dragon.getId(), -1, 0, greeting.grounded() ? 1 : 0, 0,
                FLOOR, Vec3.ZERO, com.jayptucker.heroesevolved.endgame.SpireView.EMPTY, List.of(), greeting.view(SealView.EMPTY), InheritanceView.EMPTY)));
    }

    @Override public void end(ServerPlayer p) {
        if (playing != this) return;
        playing = null;
        if (greeting != null) greeting.hush();
        if (dragon != null) { Greeting.standIn(dragon, false); dragon.discard(); }
        if (p.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(p, PlungePayload.stop());
        PacketDistributor.sendToPlayer(p, new EndBattlePayload(EndView.EMPTY));
        ArmPosePayload.clear(p);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
    }
}
