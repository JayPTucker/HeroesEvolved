package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import com.jayptucker.heroesevolved.gui.screen.DialogueScreen;
import com.jayptucker.heroesevolved.network.DialoguePayload;
import com.jayptucker.heroesevolved.newworld.ThroneGeometry;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The First's throne room and whoever is in it, for one playing of a film set there ({@link ThroneFilm}, {@link FeltFilm}): the
 * hall itself ({@link ThroneSet}), and Endborn that are this client's alone, the real ones' bodies, put where the film's clock has
 * them and never the server's. One at a time.
 */
final class ThroneStage {
    /** This client's own Endborn have ids no server gives out; and their lines a conversation it never starts. */
    private static final int ID = -7_340, TALK = -7_340;

    final ThroneSet set;
    final List<EndbornEntity> cast = new ArrayList<>();
    /** Whether the room stands, and the tick of the film it was first seen to: until it does the picture stays black. */
    private boolean stands;
    private int stood;

    /** Over {@code under}, as high as the world goes. */
    ThroneStage(ClientLevel level, Vec3 under) {
        set = new ThroneSet(level, under);
        stands = set.stand();
    }

    /** One of them, in clothes {@code clothes} (which a Strider or a Hauler wears goes by its id). Not there until it is first {@link #put}. */
    void add(Kind kind, int clothes) {
        EndbornEntity e = new EndbornEntity(ModEntities.ENDBORN.get(), set.level);
        e.setId(ID - cast.size());
        e.setUUID(new UUID((cast.size() + 1) * 1024L, clothes));
        e.kind(kind);
        e.setSilent(true);
        e.noPhysics = true;
        e.setNoGravity(true);
        cast.add(e);
        DialogueScreen.STAND_INS.put(e.getId(), () -> e);
    }

    /** Every tick, {@code t} into the film, before anybody is moved. */
    void tick(int t) {
        boolean up = set.stand();
        if (up && !stands) stood = t;
        stands |= up;
    }

    /** How black it is at {@code t} for the room not being ready, or for the picture coming up from {@code from} over {@code in} ticks. */
    float black(float t, int from, int in) {
        // (It needs a moment to be lit and drawn once it is up.)
        if (!stands || t < stood + 4) return 1;
        return 1 - Mth.clamp((t - Math.max(from, stood + 4)) / in, 0, 1);
    }

    /** {@code who} at {@code cell}, facing {@code yaw}, its head {@code turned} from that, and coming round to it by {@code quick} of the way a tick. */
    void put(int who, Vec3 cell, float yaw, float pitch, float turned, float quick, Act act, int ticks) {
        EndbornEntity e = cast.get(who);
        Vec3 at = set.at(cell);
        boolean first = !e.isAddedToLevel();
        float head = first ? yaw + turned : e.getYHeadRot() + Mth.wrapDegrees(yaw + turned - e.getYHeadRot()) * quick, look = first ? pitch : Mth.lerp(.35F, e.getXRot(), pitch);
        float was = e.getYRot();
        e.setOldPosAndRot();
        e.setPos(at);
        e.setYRot(yaw);
        e.setXRot(look);
        // (Its own tick turns the body after the head: it stands as it is put, and turns from where it was put before.)
        e.yBodyRotO = first ? yaw : was;
        e.yBodyRot = yaw;
        e.yHeadRotO = e.yHeadRot;
        e.setYHeadRot(head);
        e.setOnGround(true);
        e.act(act, ticks);
        if (!first) return;
        e.yHeadRotO = head;
        e.setOldPosAndRot();
        set.level.addEntity(e);
    }

    /** Whether {@code other} is up there with them and no part of it (somebody falling past, a bird). */
    boolean strays(Entity other) { return !(other instanceof EndbornEntity e && cast.contains(e)) && set.box().contains(other.position()); }

    void here(SoundEvent sound, Vec3 cell, float volume, float pitch) {
        Vec3 at = set.at(cell);
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.HOSTILE, volume, pitch, SoundInstance.createUnseededRandom(), at.x, at.y, at.z));
    }
    void say(int who, Component name, String line, int voice) {
        DialogueScreen.receive(new DialoguePayload(TALK, who, cast.get(who).getId(), name, Component.literal(line), List.of(), DialoguePayload.PASSING | DialoguePayload.HELD, voice));
    }
    /** The First says {@code line}, being {@code who} of them. */
    void first(int who, String line) { say(who, Component.translatable("entity.heroesevolved.the_first").withStyle(s -> s.withColor(0xB56CFF)), line, ThroneGeometry.KING_VOICE); }
    /** Nobody is saying anything. */
    void hush() { DialogueScreen.receive(DialoguePayload.close(TALK)); }

    /** Nothing of it is anywhere. */
    void strike() {
        hush();
        for (EndbornEntity e : cast) { DialogueScreen.STAND_INS.remove(e.getId()); e.discard(); }
        cast.clear();
        if (Minecraft.getInstance().level == set.level) set.strike();
    }

    /** Whether {@code stage} is up, on the level this player is in. */
    static boolean there(@Nullable ThroneStage stage) { return stage != null && Minecraft.getInstance().level == stage.set.level; }
}
