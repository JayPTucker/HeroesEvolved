package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;

/** Duplication's Supers: Pile On (Offense), Arm in Arm (Defense) and Plus One (Support). */
public final class DuplicationUltimates {
    public static final Ultimates.Ultimate OFFENSE = Ultimates.Ultimate.offense(PileOn::new);
    public static final Ultimates.Ultimate DEFENSE = Ultimates.Ultimate.defense((p, tier, foe) -> new ArmInArm(p, tier));
    public static final Ultimates.Ultimate SUPPORT = Ultimates.Ultimate.support((p, tier, foe) -> new PlusOne(p, tier));

    private DuplicationUltimates() {}

    /**
     * Pile On: they jump on their foe, and so do they, and so do they, from every side, until there is only a heap of them
     * with something struggling underneath. It heaves once, and folds flat with whatever was in it.
     */
    public static final class PileOn extends Ultimates.Run {
        public static final int TICKS = PILE_ENDS;
        private Vec3 at;
        PileOn(ServerPlayer p, int tier, LivingEntity foe) { super(p, tier, "duplication", "duplication_pile_on", foe); }
        @Override protected int length() { return TICKS; }
        @Override protected void open() {
            at = place(origin.add(facing.scale(5)));
            cue();
            pose(ArmPose.DUP_PILE, PILE_FLAT);
            piece(Piece.DUP_PILE, at, at.add(facing), (float) Math.clamp(foe == null ? 1 : foe.getBbWidth(), .6, 3), player, foeId());
            sound(origin, SoundEvents.BOOK_PAGE_TURN, 1.6F, .7F);
            Vec3 mid = at.add(0, 1, 0);
            cinema(cam().key(0, around(origin, -2.6, 1.7, 1.9), mid).key(PILE_FROM, around(origin, -1.4, 2.4, 1.8), mid).key(PILE_FROM + 14, around(at, -5.4, 3.4, 2.8), mid)
                    .key(PILE_HEAVES - 4, around(at, -3.4, -4.6, 2.4), mid).key(PILE_HEAVES + 4, around(at, -3.6, -4.9, 2.2), mid.add(0, .5, 0)).key(PILE_FLAT, around(at, -4.2, -3.4, 1.7), mid.add(0, -.6, 0)).key(TICKS, around(at, -4.8, -2.4, 1.9), mid.add(0, -.4, 0)));
        }
        @Override protected void beat(int age) {
            if (age < PILE_FROM) still();
            // Theirs is the first jump; the rest of them are already on their way.
            if (age == PILE_FROM) glide(player.position(), at.subtract(facing.scale(1.5)));
            for (int i = 0; i < PILERS; i++) if (age == jumps(i) + PILE_JUMP) {
                sound(at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .9F - i * .03F);
                shake(at, 14, .12F + .015F * i, 4);
                if (foe != null) hit(foe, .7F + .06F * tier);
            }
            if (age == PILE_HEAVES) { sound(at, SoundEvents.RAVAGER_STUNNED, .8F, .7F); shake(at, 18, .5F, 12); }
            if (age == PILE_FLAT) {
                sound(at, SoundEvents.BOOK_PUT, 2, .4F); sound(at, SoundEvents.PLAYER_ATTACK_CRIT, 1.6F, .5F); sound(at, SoundEvents.BOOK_PAGE_TURN, 2, .5F);
                shake(at, 24, .9F, 10);
                release();
                if (foe != null) { hit(foe, 10 + 2 * tier); Hands.fan(player, foe, PILERS, PILERS, 1.8, origin); }
                splash(at, 3.4, 5 + .6F * tier, t -> shove(t, at, .7, .3));
                FullHouse.HOUSE.gather(player, .4);
            }
        }
    }

    /**
     * Arm in Arm: twelve of them, arms linked, facing out. Nothing gets in; and every blow on any of the ring is shared
     * between all of them, until it is hardly a blow.
     */
    public static final class ArmInArm extends Ultimates.Run implements Ultimates.Deflecting {
        private final Vec3 centre;
        ArmInArm(ServerPlayer p, int tier) { super(p, tier, "duplication", "duplication_arm_in_arm", null); centre = p.position(); }
        @Override protected int length() { return ARMS_LASTS; }
        private boolean inside(Entity e) { return e.level() == level && e.position().subtract(centre).horizontalDistance() < ARMS_WIDE && Math.abs(e.getY() - centre.y) < 5; }
        private boolean ours(Entity e) { return e instanceof LivingEntity body && inside(body) && (body == player || Allies.allied(player, body)); }
        @Override protected void open() {
            cue();
            pose(ArmPose.DUP_ARMS, 30);
            piece(Piece.DUP_ARMS, centre, centre.add(facing), (float) ARMS_WIDE, player, 0);
            sound(centre, SoundEvents.BOOK_PAGE_TURN, 2, .6F);
            heroShot(34, 3);
        }
        @Override protected void beat(int age) {
            if (age == ARMS_CLOSE) { sound(centre, SoundEvents.SHIELD_BLOCK, 1.4F, .6F); shake(centre, 12, .3F, 6); }
            if (age < ARMS_CLOSE) return;
            // What is shot at them stops at the arms: it is met on the tick that would carry it through the ring.
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, AABB.ofSize(centre.add(0, 1.5, 0), ARMS_WIDE * 2 + 12, 7, ARMS_WIDE * 2 + 12))) {
                if (shot.getOwner() instanceof LivingEntity by && (by == player || Allies.allied(player, by))) continue;
                double far = shot.position().subtract(centre).horizontalDistance(), next = shot.position().add(shot.getDeltaMovement()).subtract(centre).horizontalDistance();
                if (far > ARMS_WIDE - .4 && next < ARMS_WIDE + .4 && next < far - .05) { sound(shot.position(), SoundEvents.SHIELD_BLOCK, .9F, 1.2F); turn(shot); }
            }
            // Shut out: whoever is in it is walked out of it, and whoever comes at it meets a shoulder.
            for (LivingEntity t : StyleHits.foes(player, centre.add(0, 1, 0), ARMS_WIDE + 1.4)) {
                Vec3 out = t.position().subtract(centre).multiply(1, 0, 1);
                double far = out.length(), edge = ARMS_WIDE + .5 + t.getBbWidth() * .5;
                if (far > edge || Casts.boss(t) && far < ARMS_WIDE - 1) continue;
                out = far < .1 ? facing : out.normalize();
                Casts.move(t, out.scale(Math.clamp((edge - far) * .4, .2, .7)).add(0, .06, 0));
                if (age % 12 == 0) { hit(t, 1.2F + .25F * tier); Hands.fan(player, t, 1, 3, .7, centre.add(out.scale(ARMS_WIDE))); }
            }
            if (age % 20 == 0) for (LivingEntity f : Casts.friends(player, centre, ARMS_WIDE, true)) StyleOps.heal(f, .6F + .1F * tier);
        }
        @Override public boolean deflects(LivingEntity body) { return age >= ARMS_CLOSE && ours(body); }
        @Override public void turn(Entity shot) {
            if (shot == null) return;
            Vec3 at = centre.add(shot.position().subtract(centre).multiply(1, 0, 1).normalize().scale(ARMS_WIDE)).add(0, 1.2, 0);
            piece(Piece.DUP_FAN, at, at.add(at.subtract(centre).multiply(1, 0, 1)), .7F, null, DuplicationService.fan(1, ARMS, 0));
            shot.discard();
        }
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (age < ARMS_CLOSE || !ours(victim) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            Vec3 from = event.getSource().getSourcePosition();
            if (from != null && from.subtract(centre).horizontalDistance() < ARMS_WIDE - .4) return;
            // A twelfth of it each.
            event.setAmount(event.getAmount() / ARMS);
            if (from != null) { Vec3 way = from.subtract(centre).multiply(1, 0, 1).normalize(); piece(Piece.DUP_SHARE, centre.add(way.scale(ARMS_WIDE)).add(0, 1.1, 0), centre.add(way.scale(-ARMS_WIDE)).add(0, 1.1, 0), 1, null, 2); }
            sound(victim.position(), SoundEvents.SHIELD_BLOCK, .7F, 1.2F);
        }
        @Override protected void finish() { sound(centre, SoundEvents.BOOK_PAGE_TURN, 2, 1); }
    }

    /** Plus One: for twelve seconds every friend has another of themselves, at their side and in step with them. */
    public static final class PlusOne extends Ultimates.Run {
        private final List<LivingEntity> friends = new ArrayList<>();
        private final Map<UUID, Integer> taken = new HashMap<>();
        PlusOne(ServerPlayer p, int tier) { super(p, tier, "duplication", "duplication_plus_one", null); }
        @Override protected int length() { return PLUS_LASTS; }
        @Override protected void open() {
            cue();
            pose(ArmPose.DUP_PLUS, 30);
            for (LivingEntity f : friends(PLUS)) if (Selves.whose(f) == null) friends.add(f);
            if (!friends.contains(player)) friends.add(player);
            for (LivingEntity f : friends) { piece(Piece.DUP_PLUS, f.position(), f.position().add(f.getLookAngle().multiply(1, 0, 1)), 1, f, 0); if (f instanceof ServerPlayer friend && friend != player) friend.displayClientMessage(net.minecraft.network.chat.Component.translatable("duplication.heroesevolved.plus_one"), true); }
            sound(origin, SoundEvents.BOOK_PAGE_TURN, 2, 1);
            // A little of it as the other steps out, and the rest when that one folds in.
            for (LivingEntity f : friends) StyleOps.heal(f, 2);
            heroShot(30, 2.6);
        }
        @Override protected void beat(int age) {}
        /** Whatever hits the other doesn't hurt them: one blow in two finds it. And what they strike is struck twice. */
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            if (friends.contains(victim) && event.getSource().getEntity() != null && taken.merge(victim.getUUID(), 1, Integer::sum) % 2 == 1) {
                event.setCanceled(true);
                Vec3 at = victim.position().add(StyleHits.right(victim.getLookAngle().multiply(1, 0, 1).normalize()).scale(1.1));
                piece(Piece.DUP_FAN, at.add(0, 1.1, 0), event.getSource().getEntity().position().add(0, 1.1, 0), .6F, null, DuplicationService.fan(1, 2, 0));
                sound(at, SoundEvents.BOOK_PAGE_TURN, 1, .8F);
            } else if (event.getSource().getEntity() instanceof LivingEntity f && f == event.getSource().getDirectEntity() && friends.contains(f) && f != victim) {
                event.setAmount(event.getAmount() * 1.5F);
                if (f instanceof ServerPlayer friend && !StyleHits.dealing()) Hands.fan(friend, victim, 2, 2, .9, f.position());
            }
        }
        @Override protected void finish() {
            for (LivingEntity f : friends) if (f.isAlive() && f.level() == level) { StyleOps.heal(f, 4 + tier); piece(Piece.DUP_HEARTS, f.position().add(StyleHits.right(f.getLookAngle().multiply(1, 0, 1).normalize()).scale(1.1)).add(0, 1, 0), Casts.centre(f), 1, f, 3); }
            sound(player.position(), SoundEvents.BOOK_PAGE_TURN, 1.6F, 1.4F);
        }
    }
}
