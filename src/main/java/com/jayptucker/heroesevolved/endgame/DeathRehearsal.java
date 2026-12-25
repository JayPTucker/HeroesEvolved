package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.endgame.hole.HoleData;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.endgame.hole.Inrush;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.EndBattlePayload;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Sylar's death as the console shows it to someone (cutscene/Cutscenes): the last cut, Peter and Claire, his last words
 * and the black hole, on the new End's island (the old one may hold the Dragon, a fight, or nothing any more). They run
 * him through with a sword that isn't there; he, Peter and Claire are stand-ins; the hole is only drawn, and ends the
 * scene where it would take them. It follows the fight's own clock ({@code EndBattle.Encounter.tick}, VICTORY) through the
 * same {@link LastCut}, {@link Reckoning} and {@link Inrush}, so a beat moved there is moved here.
 */
public final class DeathRehearsal implements Rehearsal {
    private static final float FLOOR = 64;
    /** The scene stops waiting for the hole to have them this long after it opens. */
    private static final int GIVE_UP = 1200;

    private static @Nullable DeathRehearsal playing;
    /** The other way it begins: everyone out of lives, and in his hand first (GraspGeometry). */
    private final boolean grasping;
    private @Nullable ServerLevel end;
    private @Nullable SylarEntity sylar;
    private @Nullable LastCut cut;
    /** The hole's heart once it is open, where he was then, and whether it has the one watching. */
    private @Nullable Vec3 core, pulledFrom;
    private boolean taken;

    public DeathRehearsal(boolean grasping) { this.grasping = grasping; }

    /** Whether {@code p} is being shown his death, up to the hole having them. */
    public static boolean showing(ServerPlayer p) { return playing != null && Cutscenes.showing(p) && LastCut.watching(p); }

    /** The hole has reached {@code p} (Inrush): the scene is over. */
    public static void taken(ServerPlayer p) { if (playing != null) playing.taken = true; }

    @Override public @Nullable String refuses(ServerPlayer p) {
        ServerLevel at = p.getServer().getLevel(NewWorld.END);
        if (at == null) return "this server has no new End to play it in";
        if (playing != null) return "someone else is being shown it";
        if (EndBattle.active()) return "the End fight is on";
        HoleData hole = HoleData.get(p.getServer());
        if (!hole.held().isEmpty() || !hole.drawn().isEmpty()) return "the black hole has people in it";
        for (ServerPlayer other : at.players()) if (other != p) return "someone is in the new End, where it plays";
        return LastCut.heart(at, EndGeometry.center(FLOOR), FLOOR) == null ? "there is no ground left in the middle of the new End" : null;
    }

    @Override public void set(ServerPlayer p) {
        playing = this;
        end = p.getServer().getLevel(NewWorld.END);
        Vec3 at = LastCut.heart(end, EndGeometry.center(FLOOR), FLOOR);
        Cutscenes.place(p, end, at == null ? EndGeometry.center(FLOOR).add(0, 8, 0) : at, 0, 0);
    }

    @Override public boolean ready(ServerPlayer p) {
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) if (!end.hasChunk(x, z)) return false;
        return true;
    }

    @Override public void begin(ServerPlayer p) {
        sylar = ModEntities.SYLAR.get().create(end);
        Vec3 fell = p.position().add(0, 6, 0);
        sylar.moveTo(fell);
        sylar.beginInheritance();
        sylar.setInvulnerable(true);
        end.addFreshEntity(sylar);
        // The fight's view first: the film reads the island's floor from it.
        cut = null;
        view(p, -1);
        cut = LastCut.show(end, sylar, p, FLOOR, grasping);
        view(p, -cut.before() - cut.lead());
        hand(p, new ItemStack(ModItems.HIRO_SWORD.get()));
    }

    @Override public boolean tick(ServerPlayer p, int ticks) {
        int t = cut == null ? ticks : ticks - cut.lead();
        if (cut == null || sylar == null || taken || !LastCut.watching(p)) return true;
        Reckoning reckoning = cut.reckoning;
        int talk = cut.talk(), age = t - cut.before(), words = -EndGeometry.WORDS_TICKS;
        if (Math.floorMod(t, 5) == 0) view(p, age);
        if (t == LastCutGeometry.BLAST) hand(p, new ItemStack(ModItems.HIRO_SWORD_SHARDS.get()));
        if (age >= words - talk && age < EndGeometry.HOLE_OPEN + HoleGeometry.INRUSH_FROM - 2) cut.keep();
        if (age < words - talk) { cut.tick(t); return false; }
        if (age < words) {
            sylar.setDeltaMovement(Vec3.ZERO);
            if (reckoning != null) reckoning.talk(age + talk + EndGeometry.WORDS_TICKS);
            return false;
        }
        if (age < 0) {
            if (reckoning != null) reckoning.words(age + EndGeometry.WORDS_TICKS);
            int line = EndGeometry.word(age + EndGeometry.WORDS_TICKS);
            if (line >= 0) SylarVoice.tell(p, sylar, "endgame.heroesevolved.last_words." + line);
            sylar.setDeltaMovement(Vec3.ZERO);
            return false;
        }
        if (age < EndGeometry.HOLE_OPEN) cut.after(age);
        if (age == EndGeometry.HOLE_LINE) Speech.say(p, sylar, SylarVoice.NAME, SylarVoice.VOICE, Component.translatable("endgame.heroesevolved.hole.line"), true, EndGeometry.ARENA_RADIUS * 2);
        if (age == EndGeometry.HOLE_OPEN) open(p);
        if (age < EndGeometry.HOLE_OPEN || core == null) return false;
        int since = age - EndGeometry.HOLE_OPEN;
        if (since % HoleGeometry.SHOW_EVERY == 0)
            PacketDistributor.sendToPlayer(p, new SetPiecePayload(Piece.END_HOLE.ordinal(), core, core, 1, -1, since, 0));
        if (age < EndGeometry.SWALLOWED && pulledFrom != null) {
            sylar.setPos(GripGeometry.pulled(pulledFrom, core, age));
            sylar.setDeltaMovement(Vec3.ZERO);
        }
        if (age == EndGeometry.SWALLOWED) {
            BlackHole.swallow(end, sylar, core);
            CameraShakePayload.sendAround(end, sylar.position(), 220, .6F, 40);
            sylar.discard();
        }
        Reckoning.pull(end, since);
        Inrush.tick(p, end, core, since);
        return taken || since > GIVE_UP;
    }

    /** He tears it open over where he stood, up in the air under it. */
    private void open(ServerPlayer p) {
        core = cut.core;
        cut.open();
        pulledFrom = sylar.position();
        sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.RUPTURE, false, false);
        end.playSound(null, core.x, core.y, core.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 6, .4F);
        end.playSound(null, core.x, core.y, core.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 6, .5F);
        CameraShakePayload.sendAround(end, core, 220, .5F, 50);
        Inrush.begin(List.of(p), end.random, LastCut.cues());
    }

    /** What the fight tells the clients of it, {@code age} on the victory's clock. */
    private void view(ServerPlayer p, int age) {
        PacketDistributor.sendToPlayer(p, new EndBattlePayload(new EndView(EndBattle.VICTORY, sylar.phase(), 0, age, sylar.getId(), -1, -1, 0, 0, 0,
                FLOOR, Vec3.ZERO, SpireView.EMPTY, List.of(), SealView.EMPTY, InheritanceView.EMPTY)));
    }

    /** Only on their own screen: what is in their hand. (Put right as they go home.) */
    private static void hand(ServerPlayer p, ItemStack stack) {
        p.connection.send(new ClientboundContainerSetSlotPacket(-2, 0, p.getInventory().selected, stack));
    }

    @Override public void end(ServerPlayer p) {
        if (playing != this) return;
        playing = null;
        LastCut.leave(p.getUUID());
        if (Reckoning.shown()) Reckoning.abort();
        Inrush.forget();
        if (sylar != null && !sylar.isRemoved()) sylar.discard();
        if (p.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(p, LastCutPayload.stop());
        PacketDistributor.sendToPlayer(p, new EndBattlePayload(EndView.EMPTY));
        com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.inventoryMenu.sendAllDataToRemote();
    }
}
