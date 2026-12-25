package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CastOffPayload;
import com.jayptucker.heroesevolved.network.EndBattlePayload;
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

/**
 * The Dragon throwing somebody off the End, as the console shows it to them (cutscene/Cutscenes): on the new End's island
 * with a stand-in for the Dragon, as {@code endportal/GreetingRehearsal} is. They are put back where they stood, not home.
 */
public final class CastOffRehearsal implements Rehearsal {
    private static final float FLOOR = 64;
    private static @Nullable CastOffRehearsal playing;
    private @Nullable UUID watcher;
    private @Nullable ServerLevel end;
    private @Nullable EnderDragon dragon;
    private @Nullable CastOff scene;
    private boolean enough;

    /** {@code p} has had enough of it; false if this isn't what they were watching. */
    static boolean seen(ServerPlayer p) {
        if (playing == null || !p.getUUID().equals(playing.watcher)) return false;
        return playing.enough = true;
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
        Vec3[] rim = CastOff.rim(end, FLOOR, 1);
        Cutscenes.place(p, end, rim[0], SealGeometry.yaw(rim[1]), 0);
    }

    @Override public boolean ready(ServerPlayer p) {
        int cx = p.chunkPosition().x, cz = p.chunkPosition().z;
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (!end.hasChunk(cx + x, cz + z)) return false;
        return true;
    }

    @Override public void begin(ServerPlayer p) {
        dragon = EntityType.ENDER_DRAGON.create(end);
        dragon.setInvulnerable(true);
        dragon.moveTo(p.getX(), p.getY() + 60, p.getZ());
        Greeting.standIn(dragon, true);
        end.addFreshEntity(dragon);
        scene = new CastOff(end, dragon, List.of(p), FLOOR, true);
        view(p);
    }

    @Override public boolean tick(ServerPlayer p, int t) {
        if (scene == null || enough) return true;
        boolean over = scene.tick();
        if (t % 5 == 0 || scene.changed()) view(p);
        return over;
    }

    /** What the fight would tell their client of it: how to hold its body. */
    private void view(ServerPlayer p) {
        PacketDistributor.sendToPlayer(p, new EndBattlePayload(new EndView(EndBattle.GREETING, 1, 0, scene.t(), dragon.getId(), dragon.getId(), -1, 0, scene.grounded() ? 1 : 0, 0,
                FLOOR, Vec3.ZERO, SpireView.EMPTY, List.of(), scene.view(SealView.EMPTY), InheritanceView.EMPTY)));
    }

    @Override public void end(ServerPlayer p) {
        if (playing != this) return;
        playing = null;
        if (dragon != null) { Greeting.standIn(dragon, false); dragon.discard(); }
        if (p.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(p, CastOffPayload.STOP);
        PacketDistributor.sendToPlayer(p, new EndBattlePayload(EndView.EMPTY));
        ArmPosePayload.clear(p);
        p.fallDistance = 0;
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
    }
}
