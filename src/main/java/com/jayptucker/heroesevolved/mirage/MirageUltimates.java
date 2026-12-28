package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;

/** Mirage's three Supers: Nothing Under Them (Offense), Safe as Houses (Defense) and You're Fine (Support). */
public final class MirageUltimates {
    public static final Ultimates.Ultimate OFFENSE = Ultimates.Ultimate.offense(NothingUnderThem::new, NOTHING_WIDE);
    public static final Ultimates.Ultimate DEFENSE = Ultimates.Ultimate.defense((p, tier, foe) -> new SafeAsHouses(p, tier));
    public static final Ultimates.Ultimate SUPPORT = Ultimates.Ultimate.support((p, tier, foe) -> new YoureFine(p, tier));

    private MirageUltimates() {}

    /**
     * Nothing Under Them: the ground opens on the sky. Foes fall through it, over and over, and can do nothing else; you
     * and your friends stand on nothing, and don't look. Then the ground comes true, all at once.
     */
    public static final class NothingUnderThem extends Ultimates.Run {
        private final Vec3 mark;
        private final List<LivingEntity> falling = new ArrayList<>();
        NothingUnderThem(ServerPlayer p, int tier, LivingEntity foe) { super(p, tier, "mirage", "mirage_nothing_under_them", foe); mark = MirageService.ground(level, foe == null ? origin.add(facing.scale(6)) : origin.lerp(foe.position(), .55), 2, 8, origin.y); }
        @Override protected int length() { return NOTHING_ENDS + 22; }
        @Override protected void open() {
            release();
            cue();
            pose(ArmPose.MIRAGE_NOTHING, NOTHING_AT + 14);
            piece(Piece.MIR_ULT_NOTHING, mark, mark.add(facing), (float) NOTHING_WIDE);
            sound(mark, SoundEvents.BEACON_POWER_SELECT, 1.6F, .5F);
            cinema(cam().key(0, -3, 2.2, 1.7, 2, 0, 1).key(NOTHING_AT, -4.5, 3.4, 4.4, 4, 0, 0).key(NOTHING_AT + 26, -5, 4.4, 7, 5, 0, -1).until(NOTHING_AT + 30));
        }
        @Override protected void beat(int age) {
            if (age == NOTHING_AT) {
                for (LivingEntity t : StyleHits.foes(player, mark, NOTHING_WIDE)) {
                    falling.add(t);
                    if (Casts.boss(t)) continue;
                    Captives.hold(player, t, Captives.How.HELD, NOTHING_ENDS - NOTHING_AT);
                    piece(Piece.MIR_FALLING, t.position(), t.position().add(0, 1, 0), 1, t, NOTHING_ENDS - NOTHING_AT);
                }
                sound(mark, SoundEvents.ELYTRA_FLYING, .7F, 1.4F); sound(mark, SoundEvents.BOOK_PAGE_TURN, 1.6F, .4F);
            }
            if (age > NOTHING_AT && age < NOTHING_ENDS && age % 20 == 0) sound(mark, SoundEvents.PHANTOM_SWOOP, .6F, .6F + age * .002F);
            // A boss keeps its feet, but it isn't sure of them.
            if (age > NOTHING_AT && age < NOTHING_ENDS && age % 20 == 0) for (LivingEntity t : falling) if (t.isAlive() && Casts.boss(t)) Captives.hold(player, t, Captives.How.HELD, 24);
            if (age == NOTHING_ENDS - 10) { pose(ArmPose.MIRAGE_CLAP, 18); sound(mark, SoundEvents.WARDEN_HEARTBEAT, 1.6F, .7F); }
            if (age == NOTHING_ENDS) {
                piece(Piece.MIR_STAMP, mark, mark.add(facing), (float) NOTHING_WIDE * .7F, null, 1);
                sound(mark, SoundEvents.PLAYER_BIG_FALL, 2, .5F); sound(mark, SoundEvents.GENERIC_EXPLODE.value(), 1.3F, .5F);
                shake(mark, 34, .9F, 16);
                for (LivingEntity t : falling) if (t.isAlive() && t.level() == level) {
                    hit(t, 16 + 2.6F * tier);
                    if (t.isAlive() && !Casts.boss(t)) Balance.duck(player, t, 40);
                }
            }
        }
        @Override protected void tidy(boolean broken) { if (broken) for (LivingEntity t : falling) Captives.free(t, player); }
    }

    /** Safe as Houses: a whole house goes up round the team, and it's real for ten seconds. Nothing gets in; your side shoots out. */
    public static final class SafeAsHouses extends Ultimates.Run {
        private Lie house;
        SafeAsHouses(ServerPlayer p, int tier) { super(p, tier, "mirage", "mirage_safe_as_houses", null); }
        @Override protected int length() { return HOUSE_ENDS + 10; }
        boolean inside(Entity e) { return e != null && e.level() == level && house != null && Math.abs(e.getX() - house.at.x) < SAFE + .4 && Math.abs(e.getZ() - house.at.z) < SAFE + .4 && e.getY() > house.at.y - 1 && e.getY() < house.at.y + SAFE_HIGH + SAFE; }
        private boolean up() { return house != null && !house.ended() && age >= HOUSE_AT && age < HOUSE_ENDS; }
        @Override protected void open() {
            cue();
            pose(ArmPose.MIRAGE_SAFE, 40);
            BlockPos middle = Picture.footing(level, player.blockPosition());
            house = new Lie(player, Shape.HOUSE, Vec3.atBottomCenterOf(middle), player.getYRot());
            house.picture = Picture.house(level, middle, (int) Math.round(SAFE - .5), (int) SAFE_HIGH, Direction.fromYRot(player.getYRot()));
            house.belief = STEPS; house.life = HOUSE_ENDS + 5;
            Lies.tellFree(player, house);
            sound(origin, SoundEvents.WOOD_PLACE, 2, .5F);
            heroShot(46, 6);
        }
        @Override protected void beat(int age) {
            if (age == HOUSE_AT - SHADOW && !house.ended()) { house.state |= SOLID; house.known = true; house.clap(); }
            if (age == HOUSE_AT) {
                sound(origin, SoundEvents.WOODEN_DOOR_CLOSE, 2, .5F); sound(origin, SoundEvents.ANVIL_LAND, .7F, .5F);
                shake(origin, 24, .5F, 12);
                for (LivingEntity t : StyleHits.foes(player, house.at, SAFE + 2)) if (!Casts.boss(t)) { Casts.move(t, t.position().subtract(house.at).multiply(1, 0, 1).normalize().scale(1.4).add(0, .42, 0)); hit(t, 5 + tier); }
            }
            // Whatever is still inside is seen to the door.
            if (up() && age > HOUSE_AT && age % 4 == 0) for (LivingEntity t : StyleHits.foes(player, house.at, SAFE + 1)) if (inside(t) && !Casts.boss(t)) { Vec3 out = t.position().subtract(house.at).multiply(1, 0, 1); Casts.move(t, (out.lengthSqr() < .1 ? facing : out.normalize()).scale(1.1).add(0, .2, 0)); }
            if (up() && everySecond()) for (LivingEntity f : friends(SAFE + 1)) if (inside(f)) StyleOps.heal(f, .5F + .2F * tier);
            if (age == HOUSE_ENDS && !house.ended()) { house.end(LiePayload.SPENT); sound(origin, SoundEvents.BREEZE_SLIDE, 1.2F, .6F); }
        }
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (!up() || !inside(victim) || victim != player && !Allies.allied(player, victim) || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            Entity by = event.getSource().getEntity();
            Vec3 from = event.getSource().getSourcePosition();
            if (by == victim || by == null && from == null || by != null && inside(by) && (event.getSource().getDirectEntity() == null || inside(event.getSource().getDirectEntity()))) return;
            Vec3 at = by != null ? by.getEyePosition() : from, mid = Casts.centre(victim), d = at.subtract(house.at).multiply(1, 0, 1);
            Vec3 on = d.length() < .1 ? mid : house.at.add(d.scale((SAFE + .1) / Math.max(Math.abs(d.x), Math.abs(d.z)))).add(0, 1.3, 0);
            piece(Piece.MIR_KNOCK, on, on.add(d), 1, null, 0);
            sound(on, SoundEvents.WOOD_HIT, 1.4F, .6F);
            event.setCanceled(true);
        }
        @Override protected void tidy(boolean broken) { if (house != null && !house.ended()) house.end(LiePayload.FADED); }
    }

    /** You're Fine: friends believe they're unhurt, so they are. When it ends, half of it turns out to be true, and that half can't kill. */
    public static final class YoureFine extends Ultimates.Run {
        private final Map<LivingEntity, Float> due = new HashMap<>();
        YoureFine(ServerPlayer p, int tier) { super(p, tier, "mirage", "mirage_youre_fine", null); }
        @Override protected int length() { return FINE_ENDS; }
        @Override protected void open() {
            cue();
            pose(ArmPose.MIRAGE_FINE, 44);
            piece(Piece.MIR_ULT_FINE, origin, origin.add(facing), (float) FINE_WIDE);
            sound(origin, SoundEvents.BEACON_ACTIVATE, 1.2F, 1.4F); sound(origin, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, .7F);
            for (LivingEntity f : friends(FINE_WIDE)) { StyleOps.heal(f, 4 + tier); f.clearFire(); }
            heroShot(46, 5);
        }
        @Override protected void beat(int age) { if (age % 40 == 0) for (LivingEntity f : friends(FINE_WIDE)) StyleOps.heal(f, 1); }
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (event.getAmount() <= 0 || victim.level() != level || victim.distanceTo(player) > FINE_WIDE || victim != player && !Allies.allied(player, victim)
                    || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            due.merge(victim, Math.min(event.getAmount(), 40), Float::sum);
            Entity by = event.getSource().getDirectEntity();
            piece(Piece.MIR_SLIDES, Casts.centre(victim), by == null ? Casts.centre(victim).add(0, 1, 0) : by.position().add(0, 1, 0), 1, victim, level.random.nextInt(4096));
            sound(victim.position(), SoundEvents.PLAYER_HURT, .5F, 1.2F); sound(victim.position(), SoundEvents.BOOK_PAGE_TURN, .8F, 1.4F);
            event.setCanceled(true);
        }
        /** Half of it, and never the last of them. */
        @Override protected void tidy(boolean broken) {
            for (var e : due.entrySet()) {
                LivingEntity t = e.getKey();
                if (!t.isAlive() || t.isRemoved()) continue;
                float half = Math.min(e.getValue() * .5F, t.getHealth() + t.getAbsorptionAmount() - 1);
                if (half <= 0) continue;
                float soft = Math.min(half, t.getAbsorptionAmount());
                t.setAbsorptionAmount(t.getAbsorptionAmount() - soft);
                t.setHealth(Math.max(1, t.getHealth() - (half - soft)));
                piece(Piece.MIR_SLIDES, Casts.centre(t), Casts.centre(t).add(0, -1, 0), 1.4F, t, 1);
                sound(t.position(), SoundEvents.PLAYER_HURT, .8F, .8F);
            }
            due.clear();
        }
        /** For the admin menu and tests: what will turn out to be true. */
        public float owed(LivingEntity t) { return due.getOrDefault(t, 0F); }
    }
}
