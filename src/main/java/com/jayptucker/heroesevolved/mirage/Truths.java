package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/**
 * What each lie does while it's true: one blow, multiplied by how far it was believed and never struck three times. It is
 * its owner's own harm, so PvP, claims, teams and a boss's locks all count, and nobody on their side can be hurt by it.
 */
final class Truths {
    private Truths() {}

    /** Who it goes for: worked out as its shadow lands, so the drawing turns to them. */
    static LivingEntity prey(Lie l) {
        return switch (l.shape) {
            case WOLF, DOG -> best(l, l.at, l.is(BIG) ? 9 : 7);
            case WINGS -> best(l, l.heart().subtract(0, 2, 0), 9);
            case HISS, ANVIL, STEPPING -> best(l, l.at, 5);
            case SNAKE, ARROW -> l.on;
            case BLAME, RUDE -> l.to;
            // It goes over on whichever side there are more of them.
            case WALL -> { l.way = l.ahead().scale(StyleHits.foes(l.p, l.at, l.picture.wide * .5 + 4).stream().mapToDouble(t -> Math.signum(t.position().subtract(l.at).dot(l.ahead()))).sum() < 0 ? -1 : 1); yield null; }
            default -> null;
        };
    }
    /** The surest of those near it, and of them the nearest. */
    private static LivingEntity best(Lie l, Vec3 at, double range) {
        return StyleHits.foes(l.p, at, range).stream().min(Comparator.comparingDouble(t -> t.position().distanceTo(at) - (l.watchers.contains(t) ? 3 : 0))).orElse(null);
    }

    /** How long it still stands there after the blow, before it is gone. */
    static int lingers(Lie l) {
        return switch (l.shape) {
            case WOLF -> 16; case PIT -> holdsFor(l) + 4; case WINGS -> 20; case CATTLE -> 14; case GIANT, HAND -> 14; case WALL, HILL -> 12; case HOUSE -> 14; case DOOR -> 14; case OASIS -> 16; case TOWN -> 30; case LAVA -> 16; default -> 10;
        };
    }
    static int holdsFor(Lie l) { return has(l.p, "long_way_down") ? 100 : 40; }

    /** The blow. {@code l.steps()} deep; one that is kept true strikes a third as hard after the first. */
    static void blow(Lie l) {
        ServerPlayer p = l.p;
        double steps = Math.max(1, l.steps()), worth = damage(p, l.shape.blow) * steps * (l.blows > 1 ? .35 : 1);
        boolean up = l.is(UPWARD);
        List<LivingEntity> hit = new ArrayList<>();
        switch (l.shape) {
            case WOLF, DOG -> {
                int pack = l.is(PACK) ? 3 : 1;
                List<LivingEntity> near = StyleHits.foes(p, l.at, l.is(BIG) ? 9 : 7).stream().sorted(Comparator.comparingDouble(t -> t == l.to ? -1 : t.position().distanceTo(l.at))).limit(pack).toList();
                for (int i = 0; i < near.size(); i++) {
                    LivingEntity t = near.get(i);
                    // Three on one are still only a pack, not three wolves' worth.
                    bite(l, t, worth * (l.is(BIG) ? 1.35 : 1) * (pack > near.size() && i == 0 ? 1 + .3 * (pack - near.size()) : 1), up);
                    if (!Casts.boss(t)) Captives.hold(p, t, Captives.How.ROOTED, 30);
                    hit.add(t);
                }
                if (!near.isEmpty()) {
                    LivingEntity t = near.getFirst();
                    Vec3 back = l.at.subtract(t.position()).multiply(1, 0, 1);
                    l.at = t.position().add((back.lengthSqr() < .01 ? l.ahead().scale(-1) : back.normalize()).scale(.9 + t.getBbWidth() * .5));
                    l.yaw = yaw(t.position().subtract(l.at));
                    sound(p, l.at, SoundEvents.WOLF_GROWL, 1.2F, l.is(BIG) ? .6F : .9F);
                    sound(p, l.at, SoundEvents.PLAYER_ATTACK_CRIT, .8F, .8F);
                }
            }
            case WINGS -> {
                LivingEntity t = l.to;
                if (t != null && t.isAlive()) {
                    bite(l, t, worth, false);
                    // Up, and dropped: what it falls is the rest of it.
                    Casts.hurl(p, t, new Vec3(0, 1.05, 0).add(l.ahead().scale(.35)), worth * .5);
                    hit.add(t);
                }
                sound(p, l.heart(), SoundEvents.PHANTOM_BITE, 1.4F, .6F);
            }
            case CATTLE -> {
                for (LivingEntity t : StyleHits.foes(p, l.at.add(l.ahead().scale(2.5)), HERD_DEEP + 1.5)) {
                    bite(l, t, worth, up);
                    Casts.move(t, l.ahead().scale(.95).add(0, up ? .9 : .38, 0));
                    hit.add(t);
                }
                sound(p, l.at, SoundEvents.COW_HURT, 1.4F, .6F); sound(p, l.at, SoundEvents.HORSE_GALLOP, 1.4F, .7F);
                shake(p, l.at, 18, .4F, 10);
            }
            case HISS -> {
                around(l, l.at, 3.6, worth, up, hit, .5);
                show(p, Piece.MIR_BURST, l.at, l.at.add(0, 1, 0), 3.2, null);
                sound(p, l.at, SoundEvents.GENERIC_EXPLODE.value(), 1, 1.1F);
            }
            case SNAKE -> { if (l.on != null) { bite(l, l.on, worth, up); Balance.arm(l.on, 40); hit.add(l.on); sound(p, l.at, SoundEvents.CAT_HISS, 1, 1.3F); } }
            case ANVIL -> {
                around(l, l.at, 2.6, worth, up, hit, .35);
                sound(p, l.at, SoundEvents.ANVIL_LAND, .9F, .8F);
                shake(p, l.at, 10, .3F, 6);
            }
            case WALL -> {
                Vec3 across = StyleHits.right(l.ahead());
                for (LivingEntity t : StyleHits.foes(p, l.at, l.picture.wide * .5 + 4)) {
                    Vec3 d = t.position().subtract(l.at);
                    double out = d.dot(l.way);
                    if (out < -.6 || out > WALL_HIGH + .8 || Math.abs(d.dot(across)) > (l.is(LONG) ? 4 : l.picture.wide * .5 + .4) || Math.abs(d.y) > 3) continue;
                    bite(l, t, worth, up); flat(p, t, 24); hit.add(t);
                }
                thud(p, l.at.add(l.way.scale(1.5)), 1);
            }
            // One that stands for real has its own say about who is thrown out of it (Safe as Houses).
            case HOUSE -> { if (l.is(SOLID)) return; around(l, l.at, l.picture.wide * .5 + 3, worth, up, hit, .9); thud(p, l.at, 1.1F); }
            case HILL -> { around(l, l.at, HILL + 2.4, worth, up, hit, .6); thud(p, l.at, 1); }
            case DOOR -> { around(l, l.at, 2.4, worth, up, hit, .4); sound(p, l.at, SoundEvents.WOODEN_DOOR_CLOSE, 1.4F, .6F); }
            case PIT -> {
                for (LivingEntity t : StyleHits.foes(p, l.at, l.picture.wide * .5 + .8)) {
                    if (flat(t.position(), l.at) > l.picture.wide * .5 + .5 || l.blows > 1 && Captives.bound(t)) continue;
                    // It never kills: the last of them is only shaken.
                    double left = t.getHealth() - 1;
                    if (left > 0) bite(l, t, Math.min(worth, left), up);
                    if (!Casts.boss(t)) {
                        int down = holdsFor(l);
                        if (t instanceof ServerPlayer) down = 20;
                        Captives.hold(p, t, Captives.How.HELD, down);
                        show(p, Piece.MIR_DOWN, t.position(), l.at, 1, t, down);
                    }
                    hit.add(t);
                }
                sound(p, l.at, SoundEvents.GRAVEL_BREAK, 1.3F, .5F); sound(p, l.at, SoundEvents.PLAYER_BIG_FALL, 1, .6F);
            }
            case GROUND -> { around(l, l.at.add(0, -3, 0), l.picture.wide * .5 + 1.5, worth, false, hit, 0); thud(p, l.at, .9F); }
            case OASIS -> { around(l, l.at, 6, worth, up, hit, .7); sound(p, l.at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.2F, .8F); }
            case BLAME, RUDE -> {
                LivingEntity by = l.on, t = l.to;
                if (by != null && t != null && t.isAlive()) {
                    // As hard as that one really hits.
                    double own = by.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? by.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0;
                    bite(l, t, Math.min(40, Math.max(3, own) * steps * half(p)) * (l.blows > 1 ? .35 : 1), up);
                    if (!up) Casts.move(t, t.position().subtract(by.position()).multiply(1, 0, 1).normalize().scale(.4).add(0, .18, 0));
                    hit.add(t);
                    sound(p, t.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1, .8F);
                }
            }
            case ARROW -> { if (l.on != null) { bite(l, l.on, worth * 4.5, up); hit.add(l.on); sound(p, l.at, SoundEvents.ARROW_HIT, 1.2F, .8F); } }
            case GIANT, HAND -> {
                Vec3 at = l.shape == Shape.HAND ? l.at : stamp(l.at, l.yaw, l.state);
                double r = l.shape == Shape.HAND ? 2.6 : boot(l.state);
                for (LivingEntity t : StyleHits.foes(p, at, r + 1)) if (flat(t.position(), at) < r + t.getBbWidth() * .5 && Math.abs(t.getY() - at.y) < 3.5) { bite(l, t, worth * (l.is(WHOLE) ? 1.15 : 1), up); flat(p, t, 30); hit.add(t); }
                show(p, Piece.MIR_STAMP, at, at.add(l.ahead()), r, null);
                sound(p, at, SoundEvents.WARDEN_ATTACK_IMPACT, 1.6F, .5F); sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), .7F, .5F);
                shake(p, at, 32, l.is(LONG) ? 1 : .7F, 14);
            }
            case STEPPING -> { around(l, l.at, 3.4, worth, up, hit, .2); for (LivingEntity t : hit) flat(p, t, 20); show(p, Piece.MIR_STAMP, l.at, l.at.add(l.ahead()), 2.6, null); shake(p, l.at, 24, .5F, 12); sound(p, l.at, SoundEvents.WARDEN_ATTACK_IMPACT, 1.4F, .5F); }
            case LAVA -> hit.addAll(FloorIsLava.burns(l, worth));
            case TOWN -> hit.addAll(FataMorgana.falls(l, worth));
            default -> {}
        }
        if (l.shape != Shape.PIT) Lies.tell(l);
        MirageNodes.struck(l, hit);
    }
    private static void thud(ServerPlayer p, Vec3 at, float how) { sound(p, at, SoundEvents.WARDEN_ATTACK_IMPACT, how, .7F); sound(p, at, SoundEvents.STONE_BREAK, 1.2F, .6F); shake(p, at, 18, .4F * how, 10); }
    private static double flat(Vec3 a, Vec3 b) { return MirageGeometry.flat(a, b); }
    private static void flat(ServerPlayer p, LivingEntity t, int ticks) { Balance.duck(p, t, ticks); }

    private static void around(Lie l, Vec3 at, double radius, double damage, boolean up, List<LivingEntity> hit, double shove) {
        for (LivingEntity t : StyleHits.foes(l.p, at, radius)) {
            bite(l, t, damage, up);
            if (shove > 0 && !up && !Casts.boss(t)) StyleHits.away(t, at, l.ahead(), shove, .22);
            hit.add(t);
        }
    }

    /** One body it struck. Come true straight up, it throws them into the air as well. */
    static void bite(Lie l, LivingEntity t, double damage, boolean up) {
        if (!Casts.foe(l.p, t)) return;
        MirageNodes.strike(l.p, t, damage, l.at);
        show(l.p, Piece.MIR_LANDS, Casts.centre(t), Casts.centre(t).add(t.position().subtract(l.at).multiply(1, 0, 1)), Math.min(1.8, .5 + damage * .04), t);
        if (up) Casts.move(t, new Vec3(0, .98, 0));
    }

    /** Whoever runs at a painted door finds the wall it is painted on. */
    static void bumps(Lie l, LivingEntity t) {
        if (l.ended()) return;
        ServerPlayer p = l.p;
        double worth = damage(p, l.shape.blow) * Math.max(1, l.steps());
        MirageNodes.strike(p, t, worth, l.at);
        show(p, Piece.MIR_LANDS, Casts.centre(t), Casts.centre(t).add(t.position().subtract(l.at).multiply(1, 0, 1)), 1.2, t);
        sound(p, t.position(), SoundEvents.WOODEN_DOOR_CLOSE, 1.3F, .6F); sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .7F);
        if (!Casts.boss(t)) { StyleMotion.push(t, t.position().subtract(l.at).multiply(1, 0, 1).normalize().scale(.38).add(0, .2, 0)); Captives.hold(p, t, Captives.How.HELD, 24); }
        l.hands++;
        if (l.hands >= 3) l.found(t); else { Balance.fooled(p, t, l); l.told.add(t); }
    }

    /** Turncoat's blow is another body's own, so it grows only half as much as the rest. */
    private static double half(ServerPlayer p) { return .5 + .5 * NewPowers.grown(level(p)); }
}
