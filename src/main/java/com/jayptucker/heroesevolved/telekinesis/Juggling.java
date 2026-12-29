package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;
import static com.jayptucker.heroesevolved.telekinesis.KineticMoves.*;

/**
 * Juggle: six things at most, and two hands. Whatever's near goes up, and what's in their hands goes up with it, and round, and round:
 * out of one hand, over the top, into the other, and back along the bottom. Each time a foe comes through a hand it feels it. Then it's
 * all thrown, one after another, where they're looking.
 */
final class Juggling {
    private Juggling() {}
    private static Act of(ServerPlayer p) { return Casts.running(p, Act.class); }
    static int count(ServerPlayer p) { Act a = of(p); return a == null ? 0 : a.all.size(); }
    static boolean has(Entity e) { return Casts.all(Act.class).stream().anyMatch(a -> a.all.contains(e)) || Casts.all(Volley.class).stream().anyMatch(v -> v.all.contains(e)); }

    private static List<Entity> near(ServerPlayer p) {
        Vec3 at = p.position().add(forward(p).scale(2)).add(0, 1, 0);
        List<Entity> out = new ArrayList<>(p.serverLevel().getEntities(p, FarHands.round(at, JUGGLE_REACH), e -> e.distanceToSqr(at) < JUGGLE_REACH * JUGGLE_REACH && !TelekinesisService.isHeld(e)
                && (e instanceof LivingEntity t ? Casts.foe(p, t) && FarHands.takeable(p, t) && bulk(t) <= TWO_HANDS : TelekinesisService.loose(e) && bulk(e) <= TWO_HANDS) && FarHands.clear(p, p.getEyePosition(), e.getBoundingBox().getCenter())));
        // Somebody's better than something, and nearer's better than further.
        out.sort(Comparator.comparing((Entity e) -> !(e instanceof LivingEntity)).thenComparingDouble(e -> e.distanceToSqr(at)));
        return out;
    }
    static boolean can(ServerPlayer p, Press how) {
        if (how == Press.DODGE && attacker(p, 10) == null) return refuse(p, "telekinesis.heroesevolved.nobody");
        if (FarHands.of(p).stream().filter(h -> h.free() || !h.empty() && !h.away() && !h.second).mapToInt(h -> h.with != null ? 2 : 1).sum() < 2 && FarHands.freeHands(p) < 2) return refuse(p, "telekinesis.heroesevolved.full");
        return !near(p).isEmpty() || FarHands.holding(p).size() > 1 || refuse(p, "telekinesis.heroesevolved.nothing_there");
    }
    static boolean press(ServerPlayer p, Press how) {
        List<Entity> all = new ArrayList<>();
        // What's in them goes up first, or there'd be nothing to juggle with.
        for (FarHand h : FarHands.holding(p)) {
            if (h.body instanceof LivingEntity t && Allies.allied(p, t)) { FarHands.home(h); continue; }
            Entity e = FarHands.drop(h, new Vec3(0, .3, 0), 200);
            if (e != null) all.add(e);
        }
        for (Entity e : near(p)) if (all.size() < JUGGLES && !all.contains(e)) all.add(e);
        if (all.size() > JUGGLES) all = all.subList(0, JUGGLES);
        for (FarHand h : FarHands.of(p)) if (h.empty()) h.freeAt = h.now();
        if (all.isEmpty() || !FarHands.borrow(p, 2, GATHERS)) return false;
        sound(p, p.position(), SoundEvents.ILLUSIONER_CAST_SPELL, .7F, 1.3F);
        Fingers.did(p, .05);
        if (how == Press.DODGE) { go(new Volley(p, all, attacker(p, 10))); return true; }
        if (how == Press.SNEAK) { go(new Row(p, all)); return true; }
        go(new Act(p, all, how));
        return true;
    }
    /** It's all going round already: this is when it goes. */
    static boolean again(ServerPlayer p, Press how) {
        Act a = of(p);
        if (a == null || a.age < 4) return false;
        List<Entity> all = List.copyOf(a.all);
        a.thrown = true;
        a.stop();
        if (how == Press.SNEAK) go(new Row(p, all)); else go(new Volley(p, all, how == Press.DODGE ? attacker(p, 10) : null));
        return true;
    }

    static final class Act extends Out {
        final List<Entity> all; final Press how; Vec3 middle; float yaw; boolean thrown; int until = JUGGLE_TAP;
        Act(ServerPlayer p, List<Entity> all, Press how) { super(p); this.all = new ArrayList<>(all); this.how = how; middle = spot(); yaw = p.getYRot(); }
        private Vec3 spot() { return how == Press.AIR ? p.position().subtract(0, 1.2, 0) : p.position().add(forward(p).scale(how == Press.SPRINT ? 4.6 : 3.4)); }
        @Override protected void open() { pose(p, ArmPose.FAR_JUGGLE, 16); draws(); }
        private void draws() { show(p, Piece.KINETIC_JUGGLE, middle, middle.add(ahead(yaw)), 1, p); }
        @Override protected boolean tick() {
            all.removeIf(e -> !e.isAlive() || e.level() != level || FarHands.on(e) != null || e instanceof LivingEntity t && !Casts.foe(p, t));
            if (all.isEmpty()) return false;
            boolean plates = KineticSkills.has(p, KineticSkills.PLATE_SPINNER) && age > ROUND / 2;
            int kept = 0, want = KineticSkills.has(p, KineticSkills.PLATE_SPINNER) && plates ? 1 : 2;
            for (FarHand h : FarHands.of(p)) if (kept < want && h.empty() && (h.free() || h.doing == FarHand.Doing.AWAY)) { FarHands.keeps(h); kept++; }
            if (held(Move.JUGGLE) && age >= Press.HOLD) { until = Math.min(JUGGLE_MOST, age + 2); if (age % 10 == 0 && !OverexertionService.drain(p, USING * .5)) return false; }
            if (age >= until) return false;
            // It goes with them if they walk, a little behind; and if they're running it's well out in front.
            if (how != Press.AIR) { middle = middle.lerp(spot(), how == Press.SPRINT ? .5 : .2); yaw = net.minecraft.util.Mth.rotLerp(.2F, yaw, p.getYRot()); }
            int n = all.size() + (how == Press.AIR ? 1 : 0);
            float ease = Math.min(1, age / (float) JUGGLE_RISE);
            for (int i = 0; i < all.size(); i++) {
                Entity e = all.get(i);
                Vec3 want1 = juggled(middle, yaw, i, n, age).subtract(0, e.getBbHeight() * .5, 0), by = want1.subtract(e.position()).scale(.2 + .4 * ease);
                if (by.length() > 1.6) by = by.normalize().scale(1.6);
                TelekinesisService.setVelocity(e, TelekinesisService.safeVelocity(e, by.add(0, e.isNoGravity() ? 0 : e instanceof LivingEntity ? .08 : .04, 0)));
                e.resetFallDistance();
                // Through the hand, and up again.
                if (age > JUGGLE_RISE && (age + i * ROUND / n) % ROUND == 0) comes(e);
            }
            if (how == Press.AIR) {
                Vec3 want1 = juggled(middle, yaw, all.size(), n, age), by = want1.subtract(p.position()).scale(.35);
                push(p, by.length() > 1 ? by.normalize() : by.add(0, .08, 0));
            }
            if (age % 10 == 0) draws();
            if (age % 12 == 0) pose(p, ArmPose.FAR_JUGGLE, 16);
            if (age % (ROUND / 4) == 0) sound(p, middle.add(0, 1.5, 0), SoundEvents.BREEZE_LAND, .5F, 1.4F + .1F * (age / 10 % 3));
            if (KineticSkills.has(p, KineticSkills.HOT_POTATO) && age % 10 == 5) shares();
            return true;
        }
        private void comes(Entity e) {
            if (!(e instanceof LivingEntity t)) return;
            StyleHits.hurt(p, t, 2 + tier(p) * .4F);
            show(p, Piece.KINETIC_POP, t.position(), t.position().add(0, 1, 0), 1, t);
            sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, .7F, 1.4F);
        }
        /** What one of them's got, they've all got. */
        private void shares() {
            boolean fire = all.stream().anyMatch(Entity::isOnFire);
            List<MobEffectInstance> bad = new ArrayList<>();
            for (Entity e : all) if (e instanceof LivingEntity t) for (MobEffectInstance m : t.getActiveEffects())
                if (m.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && m.isVisible() && bad.stream().noneMatch(o -> o.getEffect().equals(m.getEffect()))) bad.add(m);
            for (Entity e : all) if (e instanceof LivingEntity t) {
                if (fire && !t.isOnFire()) { t.igniteForSeconds(4); sound(p, t.position(), SoundEvents.FIRECHARGE_USE, .6F, 1.3F); }
                for (MobEffectInstance m : bad) if (!t.hasEffect(m.getEffect())) t.addEffect(new MobEffectInstance(m.getEffect(), Math.min(200, m.getDuration()), Math.min(2, m.getAmplifier())), p);
            }
        }
        @Override protected void end() {
            if (thrown || !mine(p) || p.level() != level) { for (Entity e : all) if (e.isAlive()) e.resetFallDistance(); return; }
            if (how == Press.AIR) p.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 60, 0, false, false));
            go(new Volley(p, List.copyOf(all), null));
        }
    }
    /** One after another, at whoever they're looking at, or whoever swung. */
    private static final class Volley extends Out {
        final List<Entity> all; final LivingEntity at; int next;
        Volley(ServerPlayer p, List<Entity> all, LivingEntity at) { super(p); this.all = new ArrayList<>(all); this.at = at; }
        @Override protected void open() { pose(p, ArmPose.FAR_ALL_OF_IT, all.size() * JUGGLE_THROWS + 12); for (FarHand h : FarHands.of(p)) if (h.empty()) h.busy(FarHand.Doing.AWAY, null, null, all.size() * JUGGLE_THROWS); }
        @Override protected boolean tick() {
            // The ones still waiting stay up there.
            for (int i = next; i < all.size(); i++) { Entity e = all.get(i); if (e.isAlive()) { TelekinesisService.setVelocity(e, e.getDeltaMovement().multiply(.6, 0, .6).add(0, e.getY() < p.getY() + 1.6 ? .22 : .08, 0)); e.resetFallDistance(); } }
            if ((age - 1) % JUGGLE_THROWS != 0) return next < all.size();
            while (next < all.size()) {
                Entity e = all.get(next++);
                if (!e.isAlive() || e == at) continue;
                boolean foe = at != null && at.isAlive() && at.level() == level;
                Vec3 from = e.getBoundingBox().getCenter(), to = foe ? Casts.centre(at) : TelekinesisService.aimAt(p, 48, e), way = to.subtract(from).normalize();
                show(p, Piece.KINETIC_THROW, from, from.add(way.scale(6)), handScale(e.getBbWidth(), e.getBbHeight()), e);
                sound(p, from, SoundEvents.WIND_CHARGE_BURST.value(), .7F, .9F + .06F * next);
                if (e instanceof LivingEntity t) Flung.body(p, t, way.scale(THROW_SPEED * .8).add(0, .12, 0), 4 + tier(p) * .8F);
                else Flung.thing(p, e, way.scale(2.1).add(0, .1, 0), e instanceof net.minecraft.world.entity.item.PrimedTnt ? 0 : e instanceof ItemEntity i ? 3 + (float) Math.min(6, Uses.hits(i.getItem())) : 6 + tier(p) * .6F);
                break;
            }
            return next < all.size();
        }
    }
    /** Down, gently, in a neat row, and they all have to think about it for a moment. */
    private static final class Row extends Out {
        static final int SETS = 14;
        final List<Entity> all; final Vec3 middle, across;
        Row(ServerPlayer p, List<Entity> all) { super(p); this.all = all; middle = p.position().add(forward(p).scale(4)); across = StyleHits.right(forward(p)); }
        @Override protected void open() { pose(p, ArmPose.FAR_ROW, SETS + 8); for (FarHand h : FarHands.of(p)) if (h.empty()) h.busy(FarHand.Doing.AWAY, null, null, SETS); show(p, Piece.KINETIC_ROW, middle, middle.add(across), all.size(), null); }
        @Override protected boolean tick() {
            for (int i = 0; i < all.size(); i++) {
                Entity e = all.get(i);
                if (!e.isAlive() || e.level() != level) continue;
                Vec3 to = middle.add(across.scale((i - (all.size() - 1) * .5) * 1.5)), by = to.add(0, Math.max(0, 1.2 - age * 1.2 / SETS), 0).subtract(e.position()).scale(.4);
                TelekinesisService.setVelocity(e, TelekinesisService.safeVelocity(e, by.length() > 1.4 ? by.normalize().scale(1.4) : by));
                e.resetFallDistance();
                if (age < SETS) continue;
                TelekinesisService.setVelocity(e, new Vec3(0, -.1, 0));
                if (e instanceof LivingEntity t && Casts.foe(p, t)) {
                    if (t instanceof Mob m) { m.setYRot(p.getYRot()); m.setYHeadRot(p.getYRot()); m.setYBodyRot(p.getYRot()); }
                    Captives.hold(p, t, Captives.How.ROOTED, 30);
                    Flung.reels(p, t, 40);
                } else if (e instanceof ItemEntity item) item.setPickUpDelay(0);
            }
            if (age >= SETS) sound(p, middle, SoundEvents.WOOL_PLACE, 1, .8F);
            return age < SETS;
        }
    }
}
