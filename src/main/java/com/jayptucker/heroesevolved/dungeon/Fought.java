package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.combat.MobScaling;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** What every room with Endborn in it shares, whichever dungeon it is in: what it made, who is left, and that they go with it. */
public abstract class Fought implements Dungeon.Fight {
    protected final Run run;
    protected final int room;
    protected final List<EndbornEntity> foes = new ArrayList<>();
    protected int ticks;
    protected Fought(Run run, int room) { this.run = run; this.room = room; }

    /** One of them, of {@code run}'s dungeon, at {@code at}: waiting out of sight, or stepping out and after {@code target}. */
    public static EndbornEntity endborn(Run run, BlockPos at, EndbornEntity.Kind kind, boolean lurks, ServerPlayer target) {
        EndbornEntity e = ModEntities.ENDBORN.get().create(run.level);
        if (e == null) return null;
        e.kind(kind).of(run.plan.name());
        Vec3 to = Vec3.atBottomCenterOf(at);
        e.moveTo(to.x, to.y, to.z, run.level.random.nextFloat() * 360, 0);
        e.setPersistenceRequired();
        MobScaling.keepPace(e);
        if (lurks) e.act(EndbornEntity.Act.LURK);
        else {
            if (target != null) e.setTarget(target);
            SetPiecePayload.sendSeeded(run.level, Piece.ENDBORN_SEAM, to, to, 1, e, 0, 1);
            run.level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1, .6F);
        }
        run.level.addFreshEntity(e);
        return e;
    }
    protected EndbornEntity spawn(BlockPos at, EndbornEntity.Kind kind, boolean lurks) {
        List<ServerPlayer> near = run.fighters(room);
        EndbornEntity e = endborn(run, at, kind, lurks, near.isEmpty() ? null : near.get(run.level.random.nextInt(near.size())));
        if (e != null) foes.add(e);
        return e;
    }
    /** One with a power: one the hole tore out of somebody here, if it can. */
    protected void gift(EndbornEntity e) {
        if (e != null) GiftedMobs.bestow(e, DungeonData.get(run.level.getServer()).lost(run.level.random), Rarity.RARE, true, Gift.Origin.WILD, null, null);
    }
    /** Gone with the ground it stood on, not beaten: an entity whose chunk unloads is removed too. */
    protected static boolean unloaded(Entity e) { return e.getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK || e.getRemovalReason() == Entity.RemovalReason.UNLOADED_WITH_PLAYER; }
    @Override public boolean lost() { return foes.stream().anyMatch(Fought::unloaded); }
    protected int standing() { foes.removeIf(e -> !unloaded(e) && !e.isAlive()); return foes.size(); }
    /** One more for every two people past the first. */
    protected int extra() { return Math.max(0, run.fighters(room).size() - 1) / 2 + (run.fighters(room).size() > 1 ? 1 : 0); }
    protected void say(String key) {
        for (ServerPlayer p : run.fighters(room)) p.displayClientMessage(Component.translatable("dungeon.heroesevolved." + run.plan.name() + "." + key).withStyle(ChatFormatting.AQUA), true);
    }
    @Override public void stop() { for (EndbornEntity e : List.copyOf(foes)) e.discard(); foes.clear(); }
}
