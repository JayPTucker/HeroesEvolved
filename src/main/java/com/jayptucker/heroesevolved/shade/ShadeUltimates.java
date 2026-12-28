package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;

/** Shade's three Supers: Falls First (Offense), Cupped Hands (Defense) and Good Night (Support). */
public final class ShadeUltimates {
    public static final Ultimates.Ultimate OFFENSE = Ultimates.Ultimate.offense(FallsFirst::new, FALLS_RANGE);
    public static final Ultimates.Ultimate DEFENSE = Ultimates.Ultimate.defense((p, tier, foe) -> new CuppedHands(p, tier));
    public static final Ultimates.Ultimate SUPPORT = Ultimates.Ultimate.support((p, tier, foe) -> new GoodNight(p, tier));

    private ShadeUltimates() {}

    /**
     * Falls First: every light goes out. For two seconds there is nothing but pale crescents in the dark. When it comes
     * back they are walking away; on the ground the foes' shadows fall down, and then the foes do.
     */
    public static final class FallsFirst extends Ultimates.Run {
        private final Vec3 mark;
        private final List<LivingEntity> foes = new ArrayList<>();
        FallsFirst(ServerPlayer p, int tier, LivingEntity foe) { super(p, tier, "shade", "shade_falls_first", foe); mark = foe == null ? origin.add(facing.scale(6)) : foe.position(); }
        @Override protected int length() { return FALLS_BODIES + 18; }
        @Override protected void open() {
            release();
            cue();
            pose(ArmPose.SHADE_FALLS, FALLS_LIGHT);
            piece(Piece.SHADE_ULT_FALLS, mark, mark.add(facing), (float) FALLS_RANGE, player, player.getId());
            sound(mark, SoundEvents.BEACON_DEACTIVATE, 1.8F, .5F);
            cinema(cam().key(0, -3, 2.4, 1.8, 3, 0, 1.2).key(FALLS_DARK, -2, 3, 2, 5, 0, 1).key(FALLS_LIGHT, 13, 2.6, 1.3, 3, 0, 1.2).key(FALLS_BODIES + 8, 14, 1.4, 1.2, 2, 0, .8).until(FALLS_BODIES + 12));
        }
        @Override protected void beat(int age) {
            if (age == FALLS_DARK) {
                for (LivingEntity t : Underhand.near(player, mark, FALLS_RANGE * .6, 8)) { foes.add(t); if (!Casts.boss(t)) Captives.hold(player, t, Captives.How.HELD, FALLS_BODIES - FALLS_DARK); }
                hide();
            }
            if (age > FALLS_DARK && age < FALLS_BLOWS && age % 4 == 0 && !foes.isEmpty()) {
                LivingEntity t = foes.get(age / 4 % foes.size());
                if (t.isAlive()) { sound(t.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, .6F + age * .012F); sound(t.position(), SoundEvents.WOOL_BREAK, 1, .5F); }
            }
            if (age == FALLS_BLOWS + 2) {
                Vec3 far = StyleOps.ground(level, mark.add(facing.scale(7)).add(0, 1, 0));
                blink(Math.abs(far.y - mark.y) < 4 ? far : mark);
                show();
                face(mark.add(facing.scale(30)));
                pose(ArmPose.SHADE_WALKS_AWAY, FALLS_BODIES - FALLS_BLOWS + 14);
            }
            if (age == FALLS_LIGHT) sound(mark, SoundEvents.BEACON_ACTIVATE, .6F, 1.4F);
            if (age == FALLS_SHADOWS) for (LivingEntity t : foes) if (t.isAlive()) { piece(Piece.SHADE_FALLS_DOWN, Shadows.fall(t).foot(), t.position(), 1, t, 0); sound(t.position(), SoundEvents.WOOL_PLACE, 1.2F, .4F); }
            if (age == FALLS_BODIES) {
                for (LivingEntity t : foes) if (t.isAlive() && t.level() == level) {
                    hit(t, 15 + 2.6F * tier);
                    Casts.move(t, new Vec3(0, .12, 0));
                    if (t.isAlive() && !Casts.boss(t)) Captives.hold(player, t, Captives.How.HELD, 40);
                    sound(t.position(), SoundEvents.PLAYER_BIG_FALL, 1.2F, .7F);
                }
                shake(mark, 26, .5F, 10);
            }
        }
        @Override protected void tidy(boolean broken) { show(); }
    }

    /** Cupped Hands: two hands of shadow as big as houses close over the team, and open on everything they have caught. */
    public static final class CuppedHands extends Ultimates.Run {
        private double caught;
        CuppedHands(ServerPlayer p, int tier) { super(p, tier, "shade", "shade_cupped_hands", null); }
        @Override protected int length() { return HANDS_TICKS + 24; }
        private boolean inside(Entity e) { return e != null && e.level() == level && e.position().distanceToSqr(origin) < HANDS_RADIUS * HANDS_RADIUS; }
        private boolean shut() { return age >= HANDS_UP_AT && age < HANDS_TICKS; }
        @Override protected void open() {
            cue();
            pose(ArmPose.SHADE_CUP, 44);
            piece(Piece.SHADE_ULT_HANDS, origin, origin.add(facing), (float) HANDS_RADIUS);
            sound(origin, SoundEvents.WARDEN_EMERGE, 1.2F, 1.2F);
            heroShot(46, 5);
        }
        @Override protected void beat(int age) {
            if (age == HANDS_UP_AT) {
                sound(origin, SoundEvents.WARDEN_ATTACK_IMPACT, 1, .6F);
                shake(origin, 24, .4F, 12);
                for (LivingEntity t : StyleHits.foes(player, origin, HANDS_RADIUS + 1)) if (!Casts.boss(t)) Casts.move(t, t.position().subtract(origin).multiply(1, 0, 1).normalize().scale(1.3).add(0, .4, 0));
            }
            if (shut()) {
                for (Projectile shot : Shots.near(player, origin.add(0, 1, 0), HANDS_RADIUS + 5)) {
                    Vec3 at = Shots.meets(shot, origin.add(0, 1, 0), HANDS_RADIUS);
                    if (at == null) continue;
                    shot.discard();
                    caught += 4;
                    piece(Piece.SHADE_TOUCH, at, at.add(at.subtract(origin).normalize()), 1.6F, null, 0);
                    sound(at, SoundEvents.WOOL_HIT, 1.2F, .6F);
                }
                // Nothing gets in: what tries is set back outside.
                if (age % 2 == 0) for (LivingEntity t : StyleHits.foes(player, origin, HANDS_RADIUS + .4)) if (!Casts.boss(t)) Casts.move(t, t.position().subtract(origin).multiply(1, 0, 1).normalize().scale(.7).add(0, .12, 0));
                if (everySecond()) for (LivingEntity f : friends(HANDS_RADIUS)) StyleOps.heal(f, .5F + .2F * tier);
            }
            if (age == HANDS_TICKS) {
                pose(ArmPose.SHADE_OPEN_HANDS, 20);
                double back = Math.min(16, 5 + caught * .5) + tier;
                sound(origin, SoundEvents.WARDEN_SONIC_BOOM, .7F, 1.5F);
                shake(origin, 34, .6F, 12);
                piece(Piece.SHADE_THROWN_BACK, origin, origin.add(facing), 14);
                for (LivingEntity t : StyleHits.foes(player, origin, 15)) { hit(t, (float) back); shove(t, origin, 1.2, .45); }
            }
        }
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (!shut() || !inside(victim) || victim != player && !Allies.allied(player, victim) || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            Entity by = event.getSource().getEntity();
            if (by == null && event.getSource().getSourcePosition() == null || by == victim) return;
            caught += Math.min(10, event.getAmount());
            event.setCanceled(true);
        }
    }

    /** Good Night: it falls over thirty-two blocks. Friends have a whole night's rest of it; foes nod where they stand. */
    public static final class GoodNight extends Ultimates.Run {
        private Dusk.Patch patch;
        private final Set<UUID> asleep = new HashSet<>();
        GoodNight(ServerPlayer p, int tier) { super(p, tier, "shade", "shade_good_night", null); }
        @Override protected int length() { return NIGHT_TICKS; }
        @Override protected void open() {
            cue();
            pose(ArmPose.SHADE_GOOD_NIGHT, 50);
            patch = Dusk.lay(player, origin, NIGHT, NIGHT_TICKS);
            piece(Piece.SHADE_ULT_NIGHT, origin, origin.add(0, 1, 0), (float) NIGHT);
            sound(origin, SoundEvents.BEACON_DEACTIVATE, 1.6F, .4F);
            heroShot(50, 5);
        }
        @Override protected void beat(int age) {
            if (age == NIGHT_FALLS) {
                for (LivingEntity f : friends(NIGHT)) {
                    for (MobEffectInstance e : List.copyOf(f.getActiveEffects())) if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) f.removeEffect(e.getEffect());
                    f.clearFire();
                    StyleOps.heal(f, 6 + 1.5F * tier);
                    if (f instanceof ServerPlayer friend) PlayerEnergyService.restore(friend, PlayerEnergyService.getMaximumEnergy(friend) * .5);
                }
                for (LivingEntity t : StyleHits.foes(player, origin, NIGHT)) sleep(t);
                sound(origin, SoundEvents.PHANTOM_AMBIENT, .7F, .5F);
            }
            if (age <= NIGHT_FALLS) return;
            if (age % 20 == 0) for (LivingEntity f : friends(NIGHT)) { StyleOps.heal(f, 1 + .25F * tier); if (f instanceof ServerPlayer friend) PlayerEnergyService.restore(friend, 4); }
            if (age % 5 == 0) for (LivingEntity t : StyleHits.foes(player, origin, NIGHT)) if (asleep.contains(t.getUUID())) {
                Captives.hold(player, t, Captives.How.HELD, 8);
                if (age % 20 == 0) Marks.ASLEEP.on(t, 1, 24);
            }
        }
        private void sleep(LivingEntity t) {
            if (Casts.boss(t) || t instanceof ServerPlayer) { StyleOps.effect(t, MobEffects.MOVEMENT_SLOWDOWN, 100, 1); StyleOps.effect(t, MobEffects.WEAKNESS, 200, 0); Marks.ASLEEP.on(t, .5, 30); return; }
            asleep.add(t.getUUID());
            if (t instanceof Mob mob) mob.setTarget(null);
            Marks.ASLEEP.on(t, 1, 24);
        }
        /** Until something touches them. */
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (asleep.remove(victim.getUUID())) { Captives.free(victim, player); Marks.ASLEEP.off(victim); }
        }
        @Override protected void tidy(boolean broken) {
            if (patch != null) Dusk.lift(level, patch);
            for (UUID id : asleep) if (level.getEntity(id) instanceof LivingEntity t) { Captives.free(t, player); Marks.ASLEEP.off(t); }
        }
    }
}
