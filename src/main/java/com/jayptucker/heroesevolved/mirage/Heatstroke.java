package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/**
 * The heat, and the price of it. While it lasts a lie is true as soon as it's told, but the air lies to its owner too:
 * their own screen is told what a stranger's is. Then it breaks, and they are Only Light: no shadow, and hands that go
 * through everything, until somebody touches them.
 */
final class Heatstroke {
    private Heatstroke() {}

    static void started(ServerPlayer p) {
        pose(p, ArmPose.MIRAGE_HEAT, 26);
        show(p, Piece.MIR_HEAT, p.position(), p.position().add(0, 1, 0), 1, p);
        sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.4F, .7F); sound(p, p.position(), SoundEvents.FIRECHARGE_USE, .7F, .5F);
        Lies.mine(p);
    }
    static void tick(ServerPlayer p, int over) {
        if (over > 0 && over % 20 == 0) sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1, .8F + over * .002F);
    }
    static void ended(ServerPlayer p, int held) {
        for (Lie l : Lies.of(p)) if (!l.isTrue()) l.end(LiePayload.FADED);
        Shimmers.SHIMMERS.allHome(p);
        pose(p, ArmPose.MIRAGE_LIGHT, 30);
        show(p, Piece.MIR_BREAKS, p.position(), p.position().add(0, 1, 0), 1, p);
        sound(p, p.position(), SoundEvents.GLASS_BREAK, .8F, .5F); sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 1.4F, .5F);
        say(p, "mirage.heroesevolved.only_light");
    }

    /** Only Light: waiting for a hand on the shoulder, or a wet nose in theirs. */
    static void tick(ServerPlayer p) {
        if (!Shimmers.SHIMMERS.spent(p)) return;
        long since = Reserve.now(p);
        if (since % 4 != 0) return;
        for (LivingEntity f : Casts.friends(p, p.position(), 1.7, false)) { touched(p, f); return; }
        if (since % 20 != 0 || !has(p, "good_dog")) return;
        // Good Dog: one of theirs comes to find them.
        for (Lie l : Lies.of(p)) if (l.shape == Shape.WOLF && l.is(WALKS)) return;
        Vec3 from = ground(p.level(), p.position().add(StyleHits.level(p).scale(-7)), 3, 6, p.getY());
        Lie dog = new Lie(p, Shape.WOLF, from, yaw(p.position().subtract(from)));
        dog.state = WALKS; dog.life = 200;
        dog.mover = () -> {
            if (!Shimmers.SHIMMERS.spent(p)) { if (dog.age > 12) dog.end(LiePayload.FADED); return; }
            Vec3 d = p.position().subtract(dog.at).multiply(1, 0, 1);
            if (d.length() < 1.1) { touched(p, null); show(p, Piece.MIR_NOSE, dog.at.add(0, .8, 0), p.position().add(0, 1, 0), 1, p); sound(p, dog.at, SoundEvents.WOLF_PANT, 1, 1); return; }
            dog.at = ground(p.level(), dog.at.add(d.normalize().scale(.3)), 1.3, 4, p.getY());
            dog.face(p.position(), 30);
        };
        Lies.tellFree(p, dog);
    }

    /** They are there again. */
    static void touched(ServerPlayer p, LivingEntity by) {
        Shimmers.SHIMMERS.touched(p);
        show(p, Piece.MIR_BACK, p.position(), by == null ? p.position().add(0, 1, 0) : by.position(), 1, p);
        sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.2F);
    }
    static boolean friend(ServerPlayer p, LivingEntity t) { return t == p || Allies.allied(p, t); }
}
