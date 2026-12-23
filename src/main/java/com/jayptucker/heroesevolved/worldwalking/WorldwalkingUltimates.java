package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;

/** Worldwalking's Supers: Thousand Doors (Offense), Other Side (Defense) and Crossroads (Support). */
public final class WorldwalkingUltimates {
    public static final Ultimates.Ultimate OFFENSE = Ultimates.Ultimate.offense(ThousandDoors::new);
    public static final Ultimates.Ultimate DEFENSE = Ultimates.Ultimate.defense((p, tier, foe) -> new OtherSide(p, tier));
    public static final Ultimates.Ultimate SUPPORT = Ultimates.Ultimate.support((p, tier, foe) -> new Crossroads(p, tier));

    private WorldwalkingUltimates() {}

    /**
     * Thousand Doors: seams open all round one foe, and out of each steps another of the bearer, who cuts once and is gone
     * into the next. The bearer is the last of them.
     */
    public static final class ThousandDoors extends Ultimates.Run {
        public static final int TICKS = DOORS_END + 18;
        private final Seams.Seam[] seams = new Seams.Seam[DOORS_SEAMS];
        private final double wide, radius;
        private final Vec3 foot, from, to;

        ThousandDoors(ServerPlayer p, int tier, LivingEntity foe) {
            super(p, tier, "worldwalking", "worldwalking_thousand_doors", foe);
            wide = foe == null ? .6 : foe.getBbWidth();
            radius = doorsRing(wide);
            Vec3 at = foeAt(), ground = StyleOps.ground(level, at.add(0, 1, 0));
            foot = Math.abs(ground.y - at.y) < 3 ? ground : at;
            from = origin;
            to = Footing.along(p, from, foot.subtract(facing.scale(wide / 2 + 2.1)));
        }
        @Override protected int length() { return TICKS; }
        @Override protected void open() {
            cue();
            WorldwalkingService.draw(player);
            pose(ArmPose.WW_DOORS, DOORS_END + 16);
            piece(Piece.WW_ULT_DOORS, foot, foot.add(facing), (float) wide, player, foeId() + 1);
            sound(foot, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6F, .5F);
            Vec3 look = foot.add(0, 1.1, 0);
            cinema(cam().key(0, around(foot, -radius - 2.2, 2.6, 2.1), look).key(DOORS_OPEN + 4, around(foot, -1.6, 7.2, 2.3), look).key(DOORS_OPEN + 40, around(foot, 1.8, 6.6, 1.7), look)
                    .key(DOORS_COME, around(foot, -.6, 5.6, 1.5), look).key(DOORS_END - 2, around(foot, -1.4, 4.6, 1.3), look.add(facing.scale(-.6))).key(DOORS_END + 12, around(foot, -2.6, 5.6, 2), look.add(facing.scale(.8))).until(DOORS_END + 14));
        }
        @Override protected void beat(int age) {
            for (int i = 0; i < seams.length; i++) if (age == doorsOpen(i) + 2) {
                Vec3 at = doorsAt(foot, facing, radius, i);
                seams[i] = Seams.open(player, at, doorsAlong(facing, i), 2.8, .84, false, -1, TICKS + 10);
                seams[i].still = true;
                sound(at, SoundEvents.GLASS_BREAK, .6F, .8F + i * .08F);
            }
            for (int k = 0; k < DOORS_COUNT; k++) {
                int t = age - doorsStep(k);
                if (t == 0) sound(foot, SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.1F + (k % 3) * .15F);
                if (t != SELF_CUTS || foe == null) continue;
                hit(foe, 1.3F + tier * .1F);
                Vec3 out = doorsSelf(foot, facing, radius, wide, k, SELF_CUTS).subtract(foot).multiply(1, 0, 1).normalize(), c = foeCentre();
                piece(Piece.WW_STRUCK, c.add(out.scale(wide * .5)).add(0, (k % 3 - 1) * .3, 0), c.add(out.scale(wide * .5 + 1)), .55F, null, k * 37);
                sound(c, SoundEvents.GLASS_BREAK, .5F, 1.4F + (k % 4) * .1F);
                shake(c, 12, .1F, 3);
            }
            // Turned before the way in, never during it: turning them puts them back where the server has them.
            if (age == DOORS_COME - 2) face(foeCentre());
            if (age >= DOORS_COME && age < DOORS_COME + 8) {
                double a = (age - DOORS_COME) / 8.0, b = (age - DOORS_COME + 1) / 8.0;
                glide(from.lerp(to, a * a * (3 - 2 * a)), from.lerp(to, b * b * (3 - 2 * b)));
            } else if (age == DOORS_COME + 8) still();
            if (age == DOORS_END) last();
        }
        private void last() {
            Vec3 c = foeCentre();
            if (foe != null) {
                hit(foe, 8 + tier);
                piece(Piece.WW_STRUCK, c.subtract(facing.scale(wide * .5)), c.subtract(facing.scale(wide * .5 + 1)), 1.2F, null, 11);
                release();
                throwFoe(facing.scale(.85).add(0, .34, 0));
            }
            for (Seams.Seam s : seams) if (s != null) Seams.shut(s, true);
            splash(foot.add(0, 1, 0), radius + 1.2, 5, t -> shove(t, foot, .8, .35));
            sound(c, SoundEvents.GLASS_BREAK, 2, .5F);
            sound(c, SoundEvents.TRIDENT_THUNDER.value(), .8F, 1.4F);
            shake(c, 26, .7F, 10);
        }
        @Override protected void tidy(boolean broken) { for (Seams.Seam s : seams) if (s != null) Seams.shut(s, !broken); }
    }

    /** Other Side: a ring of seams goes round the team. Every blow and shot from outside goes in, and comes out at whoever sent it. */
    public static final class OtherSide extends Ultimates.Run implements Ultimates.Deflecting {
        /** The most of one blow it can take, and the most it gives back. */
        private static final float TAKES = 30, GIVES = 12;
        private final Seams.Seam[] seams = new Seams.Seam[RING_SEAMS];
        private final Map<UUID, Integer> answered = new HashMap<>();

        OtherSide(ServerPlayer p, int tier) { super(p, tier, "worldwalking", "worldwalking_other_side", null); }
        @Override protected int length() { return OTHER_SIDE_TICKS; }
        private Vec3 middle() { return player.position().add(0, 1.2, 0); }
        private boolean ours(Entity e) {
            return e instanceof LivingEntity body && body.level() == level && body.position().distanceToSqr(player.position()) < OTHER_SIDE_RADIUS * OTHER_SIDE_RADIUS && (e == player || Allies.allied(player, body));
        }
        @Override protected void open() {
            cue();
            WorldwalkingService.draw(player);
            pose(ArmPose.WW_CIRCLE, 26);
            piece(Piece.WW_ULT_OTHER, origin, origin.add(facing), (float) OTHER_SIDE_RADIUS, player, 0);
            sound(origin, SoundEvents.TRIDENT_RIPTIDE_3.value(), .8F, .8F);
            sound(origin, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6F, .6F);
            heroShot(40, 2.4);
        }
        @Override protected void beat(int age) {
            for (int i = 0; i < seams.length; i++) if (age == RING_OPENS + i) {
                double a = Math.PI * 2 * i / seams.length;
                Vec3 off = new Vec3(Math.cos(a) * OTHER_SIDE_RADIUS, 1.35, Math.sin(a) * OTHER_SIDE_RADIUS);
                Vec3 along = new Vec3(-Math.sin(a) * .2 * (i % 2 * 2 - 1), 1, Math.cos(a) * .2 * (i % 2 * 2 - 1)).normalize();
                seams[i] = Seams.ring(player, off, along, RING_LENGTH, RING_WIDTH, OTHER_SIDE_TICKS - age);
                sound(player.position().add(off), SoundEvents.GLASS_BREAK, .6F, .8F + i * .06F);
            }
            if (age < RING_OPENS) return;
            // The ring is whole: what would pass between two of them goes into the nearer.
            for (Projectile shot : Shots.near(player, middle(), OTHER_SIDE_RADIUS + 5)) {
                Vec3 at = Shots.meets(shot, middle(), OTHER_SIDE_RADIUS);
                Seams.Seam s = at == null ? null : nearest(at);
                if (s != null) back(shot, s);
            }
            if (everySecond()) sound(player.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, .6F);
        }
        private Seams.Seam nearest(Vec3 to) {
            Seams.Seam best = null;
            for (Seams.Seam s : seams) if (s != null && !s.shut && (best == null || s.at().distanceToSqr(to) < best.at().distanceToSqr(to))) best = s;
            return best;
        }
        private void back(Projectile shot, Seams.Seam s) {
            Entity by = shot.getOwner();
            Vec3 way = by != null && by.isAlive() ? by.getBoundingBox().getCenter().add(0, .2, 0).subtract(s.at()) : shot.getDeltaMovement().scale(-1);
            shot.setOwner(player);
            if (Seams.send(level, shot, s, s, way)) return;
            shot.discard();
            WorldwalkingService.passed(s, s);
        }
        @Override public boolean deflects(LivingEntity body) { return age >= RING_OPENS && ours(body); }
        @Override public void turn(Entity shot) {
            Seams.Seam s = nearest(shot == null ? player.position() : shot.position());
            Entity by = shot instanceof Projectile round ? round.getOwner() : null;
            if (s != null) WorldwalkingService.passed(s, s);
            if (s != null && by instanceof LivingEntity foe && Casts.foe(player, foe)) answer(foe, s, 5);
            if (shot != null) shot.discard();
        }
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (age < RING_OPENS || !ours(victim) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            Entity by = event.getSource().getEntity(), what = event.getSource().getDirectEntity();
            if (by == null && what == null || by == player || by instanceof LivingEntity friend && Allies.allied(player, friend)) return;
            float amount = event.getAmount();
            event.setAmount(Math.max(0, amount - TAKES));
            if (amount <= TAKES) event.setCanceled(true);
            Seams.Seam s = nearest(by == null ? what.position() : by.position());
            if (s == null) return;
            WorldwalkingService.passed(s, s);
            if (by instanceof LivingEntity foe && Casts.foe(player, foe)) answer(foe, s, Math.min(GIVES, amount));
        }
        /** Their own blow, out of the seam nearest to them. */
        private void answer(LivingEntity foe, Seams.Seam s, float amount) {
            if (age - answered.getOrDefault(foe.getUUID(), -100) < 9) return;
            answered.put(foe.getUUID(), age);
            Vec3 at = s.at(), c = Casts.centre(foe);
            piece(Piece.WW_ULT_OTHER, at, c, 1, null, 1);
            hit(foe, amount);
            shove(foe, at, .9, .3);
            piece(Piece.WW_STRUCK, c.add(at.subtract(c).normalize().scale(foe.getBbWidth() * .5)), at, .8F, null, age);
            sound(c, SoundEvents.GLASS_BREAK, .8F, 1.2F);
        }
        @Override protected void finish() {
            Vec3 at = player.position();
            for (LivingEntity t : StyleHits.foes(player, middle(), OTHER_SIDE_RADIUS + 2)) { hit(t, 4 + tier); shove(t, at, 1.1, .35); }
            sound(at, SoundEvents.GLASS_BREAK, 1.6F, .6F);
            shake(at, 14, .3F, 6);
        }
        @Override protected void tidy(boolean broken) { for (Seams.Seam s : seams) if (s != null) Seams.shut(s, !broken); }
    }

    /** Crossroads: a great door, for everyone, to anywhere the bearer has stood today; and the light through it mends whoever stands by it. */
    public static final class Crossroads extends Ultimates.Run {
        private final List<Doors.Choice> choices = Doors.roads(player);
        private Pick pick;
        /** When the stroke begins. */
        private int cuts = choices.size() < 2 ? 2 : ROADS_CHOOSE;
        private Vec3 at = origin.add(0, 1.6, 0);

        Crossroads(ServerPlayer p, int tier) { super(p, tier, "worldwalking", "worldwalking_crossroads", null); }
        @Override protected int length() { return cuts + ROADS_CUT + CROSSROADS_TICKS; }
        @Override protected void open() {
            cue();
            WorldwalkingService.draw(player);
            if (choices.isEmpty()) return;
            pick = new Pick(player, choices, false);
            pose(ArmPose.WW_CHOOSE, cuts + 4);
            sound(origin, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6F, .5F);
        }
        @Override protected void beat(int age) {
            if (age < cuts) { if (pick != null) pick.look(age); return; }
            if (age == cuts) { stroke(); return; }
            int since = age - cuts - ROADS_CUT;
            if (since == 0) cut();
            // The evening through it, on whoever has come to it.
            if (since > 0 && since % 20 == 0) for (LivingEntity f : friends(ROADS_MENDS + 6)) if (f.position().distanceToSqr(at) < ROADS_MENDS * ROADS_MENDS && f.getHealth() < f.getMaxHealth()) {
                StyleOps.heal(f, 1.2F + tier * .15F);
                piece(Piece.WW_WARM, Casts.centre(f), at, 1, f, 0);
            }
        }
        private void stroke() {
            Vec3 way = StyleHits.level(player), clear = StyleHits.reach(player, player.getEyePosition(), way, 3.4);
            double far = Math.max(1.2, Math.min(3, clear.distanceTo(player.getEyePosition()) - .4));
            Vec3 ahead = player.position().add(way.scale(far)), ground = StyleOps.ground(level, ahead.add(0, 1, 0));
            at = (Math.abs(ground.y - player.getY()) < 2.5 ? ground : ahead).add(0, ROADS_LENGTH * .47, 0);
            pose(ArmPose.WW_CROSSROADS, 34);
            piece(Piece.WW_ULT_CROSSROADS, at, at.add(way), (float) ROADS_LENGTH, player, pick == null ? 0xFFD9A0 : pick.picked().colour());
            heroShot(ROADS_CUT + 12, 2);
            sound(player.position(), SoundEvents.TRIDENT_RIPTIDE_3.value(), .8F, .5F);
        }
        private void cut() {
            if (pick != null) {
                Doors.Choice to = pick.picked();
                boolean open = Doors.open(player, to, at, new Vec3(0, 1, 0), ROADS_LENGTH, ROADS_WIDTH, CROSSROADS_TICKS);
                pick.done(open);
                pick = null;
                if (open) for (LivingEntity f : friends(48)) if (f instanceof ServerPlayer friend && friend != player)
                    friend.displayClientMessage(net.minecraft.network.chat.Component.translatable("worldwalking.heroesevolved.door.friend", player.getDisplayName(), to.name()).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), true);
            }
            sound(at, SoundEvents.GLASS_BREAK, 2, .4F);
            sound(at, SoundEvents.END_PORTAL_SPAWN, .4F, 1.4F);
            shake(at, 20, .45F, 9);
            for (LivingEntity f : friends(ROADS_MENDS)) StyleOps.heal(f, 3);
            for (LivingEntity t : StyleHits.foes(player, at, 2.4)) { hit(t, 5); shove(t, player.position(), 1, .3); }
        }
        @Override protected void tidy(boolean broken) { if (pick != null) { pick.done(false); pick = null; } }
    }
}
