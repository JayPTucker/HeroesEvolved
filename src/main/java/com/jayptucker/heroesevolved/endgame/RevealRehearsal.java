package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.EndBattlePayload;
import com.jayptucker.heroesevolved.network.RevealPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The Dragon's fall and Sylar's reveal, as the console shows it to somebody (cutscene/Cutscenes): on the new End's island, with a
 * stand-in for each of them, on the fight's own clock ({@code EndBattle.Encounter}, FALL and CHANGE) through the same {@link Reveal}.
 * Nobody's suit is emptied by it, and it ends where his fight would begin.
 */
public final class RevealRehearsal implements Rehearsal {
    private static final float FLOOR = 64;
    private static @Nullable RevealRehearsal playing;
    private @Nullable UUID watcher;
    private @Nullable ServerLevel end;
    private @Nullable EnderDragon dragon;
    private @Nullable SylarEntity sylar;
    private @Nullable Reveal scene;
    private Reveal.@Nullable Words words;
    private int t;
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
        Vec3 by = EndGeometry.center(FLOOR).add(24, 0, 0);
        Cutscenes.place(p, end, new Vec3(by.x, EndGeometry.waveHeight(end, by.x, by.z, FLOOR), by.z), 90, 0);
    }

    @Override public boolean ready(ServerPlayer p) {
        return VillageTickets.there(end, new ChunkPos(0, 0), 5);
    }

    @Override public void begin(ServerPlayer p) {
        dragon = EntityType.ENDER_DRAGON.create(end);
        dragon.setInvulnerable(true);
        dragon.moveTo(p.getX(), p.getY() + 40, p.getZ());
        Greeting.standIn(dragon, true);
        end.addFreshEntity(dragon);
        words = new Reveal.Words(null, null, false);
        scene = new Reveal(end, List.of(p), List.of(), p.position(), FLOOR, false, 0);
        view(p);
    }

    @Override public boolean tick(ServerPlayer p, int ticks) {
        if (scene == null || enough) return true;
        t++;
        int age = t - EndGeometry.FALL_TICKS;
        Reveal.Plan plan = Reveal.Plan.of(false, words);
        if (age == EndGeometry.SYLAR_AT) {
            dragon.discard();
            sylar = ModEntities.SYLAR.get().create(end);
            sylar.moveTo(scene.lay.x, scene.lay.y, scene.lay.z, Reveal.turned(scene.to), 0);
            sylar.beginInheritance();
            sylar.setInvulnerable(true);
            end.addFreshEntity(sylar);
            sylar.inheritancePose(1, SylarEntity.Pose.NONE, false, false);
        }
        scene.tick(t, age < EndGeometry.SYLAR_AT ? dragon : null, sylar, plan);
        if (age < 0) Reveal.laughs(dragon, List.of(p), t - EndGeometry.LAUGH_AT);
        if (age == 0) SetPiecePayload.sendSeeded(end, Piece.END_CHANGE, scene.lay, SealGeometry.chest(dragon), 1, dragon, 0, Math.floorMod(Math.round(EndGeometry.yaw(scene.to)), 360) << 2);
        if (sylar != null) Reveal.says(sylar, List.of(p), List.of(p), age);
        if (t % 5 == 0 || age == 0 || t == RevealGeometry.LANDS || age == EndGeometry.SYLAR_AT) view(p);
        return t >= plan.words() && words.tick(sylar, List.of(p));
    }

    /** What the fight would tell their client of it. */
    private void view(ServerPlayer p) {
        boolean falls = t < EndGeometry.FALL_TICKS;
        int body = sylar != null ? sylar.getId() : dragon.getId();
        SealView seal = !falls ? SealView.EMPTY : new SealView(-1, 0, 0, t < RevealGeometry.LANDS ? SealView.FALLING | SealView.AIRBORNE : 0, t < RevealGeometry.LANDS ? 0 : 1, 0, -1, 0,
                SealView.EMPTY.knots(), SealView.EMPTY.health(), SealView.EMPTY.at());
        PacketDistributor.sendToPlayer(p, new EndBattlePayload(new EndView(falls ? EndBattle.FALL : EndBattle.CHANGE, 1, t, falls ? t : t - EndGeometry.FALL_TICKS, body, sylar != null ? -1 : dragon.getId(),
                -1, 0, t < RevealGeometry.LANDS ? 0 : 1, 0, FLOOR, Vec3.ZERO, SpireView.EMPTY, List.of(), seal, InheritanceView.EMPTY)));
    }

    @Override public void end(ServerPlayer p) {
        if (playing != this) return;
        playing = null;
        if (dragon != null) { Greeting.standIn(dragon, false); dragon.discard(); }
        if (sylar != null) sylar.discard();
        if (p.hasDisconnected()) return;
        Speech.cut(List.of(p));
        PacketDistributor.sendToPlayer(p, RevealPayload.STOP);
        PacketDistributor.sendToPlayer(p, new EndBattlePayload(EndView.EMPTY));
        ArmPosePayload.clear(p);
        p.fallDistance = 0;
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
    }
}
