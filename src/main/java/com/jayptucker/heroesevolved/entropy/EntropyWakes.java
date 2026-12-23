package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.intro.Assailant;
import com.jayptucker.heroesevolved.intro.AwakeningScene;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/**
 * How Entropy wakes: someone swings at them with nothing between but two raised hands. When they look, the blade is brown
 * and full of holes, and still going, down the handle; whoever has hold of it lets go and backs away. Nobody dies of it.
 * The first thing they do is try to wipe it off their hands. An arrow gets there as dust, and what was about to go off
 * coughs. With nobody there, it is the ground under their feet that goes, in a ring, and comes back.
 */
public final class EntropyWakes implements AwakeningScene {
    /** After the release: when what it touched gives way, when they run, and how long the rest is. */
    static final int BREAKS = 13, RUNS = 20;
    public static final int RELEASES = 50;
    private static final int GONE = 200;
    private final Map<UUID, Assailant> foes = new HashMap<>();

    @Override public void begin(Who who) { foes.put(who.owner().getUUID(), Assailant.of(who, 14)); }

    @Override public void charge(Who who, int age) {
        Assailant foe = foes.get(who.owner().getUUID());
        // It is on its way down as they shut their eyes.
        if (foe != null) foe.comes(who.owner(), who.owner(), age, EntropyMotion.AWAKENED);
        if (age % 6 == 5) sound(who.owner(), who.frame(), SoundEvents.SAND_FALL, .3F + age * .015F, .6F);
    }

    @Override public void release(Who who) {
        ServerPlayer p = who.owner();
        Assailant foe = foes.get(p.getUUID());
        Grey.GREY.fill(p);
        AbstractArrow arrow = foe == null ? null : foe.arrow();
        if (arrow != null) {
            Vec3 at = arrow.position(), way = arrow.getDeltaMovement();
            arrow.discard();
            show(p, Piece.ENT_DUD, at, at.add(way), 1, null, 0);
            sound(p, at, SoundEvents.SAND_BREAK, 1, .8F);
        }
        List<Entity> bombs = Danger.explosives(p.level(), p.position(), 8);
        for (Entity bomb : bombs) HiddenHands.dud(p, bomb);
        if (foe == null || !foe.here() && bombs.isEmpty()) { ring(p); return; }
        for (LivingEntity t : who.threats(4.5)) touch(p, t);
        if (arrow == null && foe.here() && !foe.shoots(p)) {
            Vec3 at = p.getEyePosition().add(who.facing().scale(.75)).add(0, -.1, 0), to = Casts.centre(foe.body);
            show(p, Piece.ENT_CATCH, at, to, 1.4, p);
            sound(p, at, SoundEvents.ITEM_BREAK, .8F, .5F);
        }
        // Everyone who came at them has seen it.
        for (LivingEntity t : who.threats(16)) Casts.start(new Leaves(p, t));
    }
    /** What it holds, or the hand itself, is a hundred years old; it falls apart a moment later, and it is only ever the thing that breaks. */
    private static void touch(ServerPlayer p, LivingEntity t) {
        if (!Casts.foe(p, t)) return;
        Places.ripen(p, t, Place.HOLDS);
        EntropyService.after(p, BREAKS, () -> { if (t.isAlive()) Places.breaks(p, t, Place.HOLDS.bit(), 0); });
    }
    /** Nobody to be afraid of: the ground they stand on goes instead, out from their feet, and comes back by itself. */
    private static void ring(ServerPlayer p) {
        Map<BlockPos, Integer> cells = new HashMap<>();
        BlockPos on = BlockPos.containing(p.position().add(0, -.3, 0));
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > 4.3) continue;
            for (int y = 1; y >= -2; y--) {
                BlockPos at = on.offset(x, y, z);
                if (p.serverLevel().getBlockState(at).isAir() || !p.serverLevel().getBlockState(at.above()).getCollisionShape(p.serverLevel(), at.above()).isEmpty()) continue;
                cells.put(at, (int) Math.round(d * 4));
                break;
            }
        }
        Surfaces.lay(p, p.position(), cells, 160);
        sound(p, p.position(), SoundEvents.SAND_BREAK, 1.2F, .5F);
        sound(p, p.position(), SoundEvents.DEEPSLATE_BREAK, 1, .5F);
    }

    /** Backs off first with its eyes on them, and then it goes, and keeps going. */
    private static final class Leaves extends Casts.Cast {
        private final LivingEntity t;
        Leaves(ServerPlayer p, LivingEntity t) { super(p, NewPowers.ENTROPY); this.t = t; }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (!t.isAlive() || t.isRemoved() || t.level() != level) return false;
            if (age < RUNS) { if (age > 3) Assailant.backs(t, p.position(), age < 12 ? .1 : .17); }
            else Assailant.flees(t, p.position(), age);
            return age < GONE;
        }
    }

    @Override public void over(ServerPlayer p, boolean whole) { foes.remove(p.getUUID()); }
    /** A dud is no danger to anybody. */
    @Override public boolean ends(Danger.Peril peril) { return peril == Danger.Peril.BLAST; }

    /** From the side, at the height of the hands and what has stopped in front of them; then round to what they do with those hands. */
    @Override public Ultimates.Cam releasing(Who who, int hold) {
        int by = who.side();
        return Ultimates.Cam.of(who.frame(), who.facing()).key(0, 1, 2.3 * by, 1.45, .75, 0, 1.4).key(BREAKS, 1.15, 1.9 * by, 1.5, .95, 0, 1.35)
                .key(RUNS + 4, 2.1, 1.5 * by, 1.55, .25, 0, 1.3).key(hold, 1.7, .85 * by, 1.6, .2, 0, 1.2);
    }
}
