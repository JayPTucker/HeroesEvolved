package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.intro.Assailant;
import com.jayptucker.heroesevolved.intro.AwakeningScene;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/**
 * How Duplication wakes: a blow is coming, and there is a way out to the left and a way out to the right, and no time to
 * choose. They take both. It lands on the ground between two people, who look at each other. Neither is the copy. Whoever
 * swung looks from one to the other, and backs away. With nobody there, it is only the choosing: they can't, and don't.
 */
public final class DuplicationWakes implements AwakeningScene {
    /** After the release: when the two of them are where they were going, when they look at each other, and when they are one again. */
    public static final int APART = DuplicationMotion.APART, LOOK = DuplicationMotion.LOOK, HANDS = DuplicationMotion.HANDS, JOINS = DuplicationMotion.JOINS;
    public static final int RELEASES = 54;
    public static final double SIDE = 1.45;
    private final Map<UUID, Assailant> foes = new HashMap<>();

    @Override public void begin(Who who) { foes.put(who.owner().getUUID(), Assailant.of(who, 14)); }

    @Override public void charge(Who who, int age) {
        Assailant foe = foes.get(who.owner().getUUID());
        if (foe != null) foe.comes(who.owner(), who.owner(), age, DuplicationMotion.AWAKENED);
        // One way out, and the other: the footprints are there before either of them is.
        if (age == 10 || age == 20) { Vec3 to = who.frame().add(StyleHits.right(who.facing()).scale(age == 10 ? -SIDE : SIDE)); show(who.owner(), Piece.DUP_FEET, to, to.add(who.facing()), 1, null, age); }
        if (age % 9 == 4) sound(who.owner(), who.frame(), SoundEvents.BOOK_PAGE_TURN, .25F + age * .012F, .8F + age * .02F);
    }

    @Override public void release(Who who) {
        ServerPlayer p = who.owner();
        FullHouse.HOUSE.fill(p);
        Assailant foe = foes.get(p.getUUID());
        Vec3 way = who.facing();
        show(p, Piece.DUP_WAKE, who.frame(), who.frame().add(way), 1, p, foe != null && foe.here() ? 1 : 0);
        sound(p, who.frame(), SoundEvents.BOOK_PAGE_TURN, 2, .7F);
        sound(p, who.frame(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, .7F);
        for (var bomb : Danger.explosives(p.level(), p.position(), 8)) bomb.discard();
        if (foe != null && foe.arrow() != null) {
            // It goes by between them, and into the ground.
            var arrow = foe.arrow();
            arrow.setPos(who.frame().add(way.scale(-.4)).add(0, .9, 0));
            arrow.setDeltaMovement(way.scale(-.6).add(0, -.5, 0));
        }
        DuplicationService.after(p, 4, () -> { sound(p, who.frame(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .6F); shake(p, who.frame(), 8, .35F, 6); });
        for (LivingEntity t : who.threats(16)) Casts.start(new Leaves(p, t));
    }

    /** It looks from one of them to the other. Then it goes. */
    private static final class Leaves extends Casts.Cast {
        private final LivingEntity t;
        Leaves(ServerPlayer p, LivingEntity t) { super(p, NewPowers.DUPLICATION); this.t = t; }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (!t.isAlive() || t.isRemoved() || t.level() != level) return false;
            if (age < 26) {
                if (age > 5) Assailant.backs(t, p.position(), age < 16 ? .06 : .14);
                Vec3 at = p.position().add(StyleHits.right(StyleHits.level(p)).scale(age / 6 % 2 == 0 ? SIDE : -SIDE)).subtract(t.position());
                t.setYHeadRot(yaw(at));
            } else Assailant.flees(t, p.position(), age);
            return age < 200;
        }
    }

    @Override public void over(ServerPlayer p, boolean whole) { foes.remove(p.getUUID()); }
    @Override public boolean ends(Danger.Peril peril) { return peril == Danger.Peril.BLAST; }

    /** Low and in front, so it comes down between the two of them; then round to the side they look at each other from. */
    @Override public Ultimates.Cam releasing(Who who, int hold) {
        int by = who.side();
        return Ultimates.Cam.of(who.frame(), who.facing()).key(0, 3.2, .5 * by, 1.2, 0, 0, 1.1).key(APART, 3.5, .3 * by, 1.25, 0, 0, 1).key(HANDS, 3.1, .15 * by, 1.45, 0, 0, 1.2).key(hold, 2.7, .1 * by, 1.5, 0, 0, 1.25);
    }
}
