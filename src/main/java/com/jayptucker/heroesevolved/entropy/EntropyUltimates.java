package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.regeneration.BodyService;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;

/** Entropy's Supers: Everything Goes (Offense), Nothing Lands (Defense) and Good as New (Support). */
public final class EntropyUltimates {
    public static final Ultimates.Ultimate OFFENSE = Ultimates.Ultimate.offense(EverythingGoes::new, EVERYTHING);
    public static final Ultimates.Ultimate DEFENSE = Ultimates.Ultimate.defense((p, tier, foe) -> new NothingLands(p, tier));
    public static final Ultimates.Ultimate SUPPORT = Ultimates.Ultimate.support((p, tier, foe) -> new GoodAsNew(p, tier));

    private EntropyUltimates() {}

    /**
     * Everything Goes: both hands on the ground. The edge runs out over everything for twenty-four blocks and nothing
     * falls. Then it comes back, and everything it passes on the way gives way.
     */
    public static final class EverythingGoes extends Ultimates.Run {
        private static final int DOWN = 12, STILL = DOWN + EVERYTHING_OUT, BACK = STILL + EVERYTHING_STILL, HOME = BACK + EVERYTHING_BACK;
        public static final int TICKS = HOME + 18;
        /** How much of what stands there one of these may bring down, and how high up. */
        private static final int STANDING = 520, HIGH = 11;
        private final Set<UUID> out = new HashSet<>(), back = new HashSet<>();
        private Map<BlockPos, Double> standing = Map.of();

        EverythingGoes(ServerPlayer p, int tier, LivingEntity foe) { super(p, tier, "entropy", "entropy_everything_goes", foe); }
        @Override protected int length() { return TICKS; }
        /** How far out the edge is at {@code age}, in blocks; it comes in faster than it went. */
        public static double edge(double age) {
            if (age < DOWN) return 0;
            if (age < STILL) { double t = (age - DOWN) / EVERYTHING_OUT; return EVERYTHING * (1 - (1 - t) * (1 - t)); }
            if (age < BACK) return EVERYTHING;
            double t = Math.min(1, (age - BACK) / EVERYTHING_BACK);
            return EVERYTHING * (1 - t * t * (3 - 2 * t));
        }
        @Override protected void open() {
            // It is over everyone, not on one of them: nobody is held for it.
            release();
            cue();
            pose(ArmPose.ENT_EVERYTHING, TICKS - 4);
            piece(Piece.ENT_ULT_EVERYTHING, origin, origin.add(facing), (float) EVERYTHING, player, tier);
            sound(origin, SoundEvents.WARDEN_HEARTBEAT, 1.6F, .5F);
            Vec3 low = origin.add(0, .5, 0);
            cinema(cam().key(0, around(origin, 3.4, 1.6, 1.4), low.add(0, .6, 0)).key(DOWN, around(origin, 2.4, 1.2, .5), low)
                    .key(DOWN + 12, around(origin, -5, 3, 5), around(origin, 5, 0, 0)).key(STILL, around(origin, -11, 5, 11), around(origin, 8, 0, 0)).key(BACK, around(origin, -11.5, 5.4, 10.6), around(origin, 8, 0, 0))
                    .key(HOME, around(origin, -4.4, 2.4, 2.6), low.add(0, .5, 0)).key(TICKS, around(origin, -4.8, 2.6, 2.4), low.add(0, .6, 0)));
        }
        @Override protected void beat(int age) {
            still();
            double r = edge(age);
            if (age == DOWN) { shake(origin, 18, .4F, 10); sound(origin, SoundEvents.ROOTED_DIRT_BREAK, 2, .4F); sound(origin, SoundEvents.SCULK_BLOCK_SPREAD, 2, .4F); }
            // Trees and walls go old with the ground they stand on, and come down as it is taken back from under them.
            if (age == DOWN) {
                standing = new HashMap<>(Surfaces.standing(player, origin, EVERYTHING - .5, HIGH, STANDING));
                Map<BlockPos, Integer> when = new HashMap<>();
                standing.forEach((pos, d) -> when.put(pos, (int) Math.round(EVERYTHING_OUT * (1 - Math.sqrt(Math.max(0, 1 - d / EVERYTHING))))));
                if (!when.isEmpty()) Surfaces.lay(player, origin, when, HOME - DOWN + 50); // They stay old until they fall: nothing turns green on its way down.
            }
            if (age >= BACK && age <= HOME && age % 2 == 0 && !standing.isEmpty()) {
                List<BlockPos> now = new ArrayList<>();
                standing.forEach((pos, d) -> { if (d >= r) now.add(pos); });
                now.forEach(standing::remove);
                if (!now.isEmpty()) Surfaces.crumble(player, origin, now, 0, WALL_BACK, com.jayptucker.heroesevolved.network.AgedBlocksPayload.Kind.FALL);
            }
            if (age >= DOWN && age < STILL) {
                if (age % 5 == 0) sound(origin.add(facing.scale(r)), SoundEvents.ROOTED_DIRT_STEP, 1.6F, .4F);
                for (LivingEntity t : StyleHits.foes(player, origin.add(0, 1, 0), r + 1)) if (near(t, r) && out.add(t.getUUID()) && Places.ages(player, t)) {
                    Places.wither(player, t);
                    Places.linger(t, HOME - age + 40);
                    piece(Piece.ENT_SPLASH, t.position(), t.position().add(0, 1, 0), 1, t, 0);
                }
            }
            // It holds its breath.
            if (age == STILL) sound(origin, SoundEvents.WARDEN_HEARTBEAT, 1.4F, .4F);
            if (age == BACK) { sound(origin, SoundEvents.GRAVEL_FALL, 2, .4F); sound(origin, SoundEvents.GENERIC_EXPLODE.value(), .8F, .4F); shake(origin, 34, .8F, EVERYTHING_BACK); }
            if (age >= BACK && age <= HOME) {
                if (age % 4 == 0) sound(origin.add(facing.scale(r)), SoundEvents.GRAVEL_BREAK, 2, .5F);
                for (LivingEntity t : StyleHits.foes(player, origin.add(0, 1, 0), EVERYTHING + 1)) if (t.position().subtract(origin).horizontalDistance() >= r && Math.abs(t.getY() - origin.y) < 7 && back.add(t.getUUID())) {
                    Places.Body b = Places.of(t);
                    if (b != null && !Places.ready(t)) Places.wither(player, t);
                    Places.breaks(player, t, 15, .5 + .04 * tier);
                    hit(t, 3 + .6F * tier);
                    shove(t, t.position().add(t.position().subtract(origin).multiply(1, 0, 1).normalize()), .5, .32);
                }
            }
            if (age == HOME) { shake(origin, 26, .9F, 12); sound(origin, SoundEvents.SAND_BREAK, 2, .4F); Grey.GREY.give(player, 5, false); }
        }
        private boolean near(LivingEntity t, double r) { return t.position().subtract(origin).horizontalDistance() < r && Math.abs(t.getY() - origin.y) < 7; }
    }

    /** Nothing Lands: whatever is thrown, shot or swung at their side is old before it gets there. */
    public static final class NothingLands extends Ultimates.Run implements Ultimates.Deflecting {
        private final Map<UUID, Integer> folded = new HashMap<>();
        NothingLands(ServerPlayer p, int tier) { super(p, tier, "entropy", "entropy_nothing_lands", null); }
        @Override protected int length() { return NOTHING_LANDS; }
        private Vec3 middle() { return player.position().add(0, 1.2, 0); }
        private boolean ours(Entity e) { return e instanceof LivingEntity body && body.level() == level && body.distanceToSqr(player) < NOTHING * NOTHING && (e == player || Allies.allied(player, body)); }
        @Override protected void open() {
            cue();
            pose(ArmPose.ENT_NOTHING, 30);
            piece(Piece.ENT_ULT_NOTHING, origin, origin.add(facing), (float) NOTHING, player, 0);
            sound(origin, SoundEvents.SAND_FALL, 2, .5F);
            sound(origin, SoundEvents.WARDEN_HEARTBEAT, 1.2F, .6F);
            heroShot(40, 2.4);
        }
        @Override protected void beat(int age) {
            if (age < 12) return;
            for (Projectile shot : Shots.near(player, middle(), NOTHING)) if (Shots.hostile(player, shot)) rots(shot);
            for (PrimedTnt bomb : level.getEntitiesOfClass(PrimedTnt.class, new AABB(player.blockPosition()).inflate(NOTHING))) HiddenHands.dud(player, bomb);
            for (var creeper : level.getEntitiesOfClass(net.minecraft.world.entity.monster.Creeper.class, new AABB(player.blockPosition()).inflate(NOTHING))) if (creeper.getSwellDir() > 0 && !HiddenHands.isDud(creeper)) HiddenHands.dud(player, creeper);
            if (age % 40 == 0) sound(player.position(), SoundEvents.SAND_FALL, .8F, .6F);
        }
        private void rots(Entity shot) {
            Vec3 at = shot.position();
            piece(Piece.ENT_POWDER, at, at.add(shot.getDeltaMovement().normalize()), 1, null, 0);
            sound(at, SoundEvents.SAND_BREAK, .7F, 1.3F);
            shot.discard();
        }
        @Override public boolean deflects(LivingEntity body) { return age >= 12 && ours(body); }
        @Override public void turn(Entity shot) { if (shot != null) rots(shot); }
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (age < 12 || !ours(victim) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            Entity by = event.getSource().getEntity(), what = event.getSource().getDirectEntity();
            if (by == null && what == null || by == player || by instanceof LivingEntity friend && Allies.allied(player, friend)) return;
            // A blow of 30 is about all that folds on one sleeve.
            if (event.getAmount() <= 30) event.setCanceled(true); else event.setAmount(event.getAmount() - 30);
            Vec3 at = Casts.centre(victim);
            piece(Piece.ENT_CATCH, at.add((by == null ? what : by).position().subtract(victim.position()).normalize().scale(.6)), at, .8F, victim, 1);
            if (!(by instanceof LivingEntity foe) || by != what || !Casts.foe(player, foe) || age - folded.getOrDefault(foe.getUUID(), -100) < 12) return;
            folded.put(foe.getUUID(), age);
            if (Places.ages(player, foe)) { Places.ripen(player, foe, Place.HOLDS); Places.breaks(player, foe, Place.HOLDS.bit(), .7); }
            sound(at, SoundEvents.ITEM_BREAK, 1, .5F);
        }
        @Override protected void finish() { sound(player.position(), SoundEvents.SAND_FALL, 1.4F, .5F); }
    }

    /** Good as New: the wear out of every friend, all of it into the bearer, and then into whoever is in front of them. */
    public static final class GoodAsNew extends Ultimates.Run {
        public static final int TICKS = GOOD_GIVES + 34;
        private final List<LivingEntity> friends = new ArrayList<>();
        private int taken;
        GoodAsNew(ServerPlayer p, int tier) { super(p, tier, "entropy", "entropy_good_as_new", null); }
        @Override protected int length() { return TICKS; }
        @Override protected void open() {
            cue();
            pose(ArmPose.ENT_GOOD, GOOD_GIVES - 2);
            friends.addAll(friends(GOOD));
            if (!friends.contains(player)) friends.add(player);
            piece(Piece.ENT_ULT_GOOD, origin, origin.add(facing), (float) GOOD, player, friends.size());
            draws();
            sound(origin, SoundEvents.HONEYCOMB_WAX_ON, 1.6F, .5F);
            heroShot(GOOD_GIVES - 6, 2.2);
        }
        @Override protected void beat(int age) {
            if (age < GOOD_GIVES) still();
            // It goes on coming out of them until they are clean.
            if (age == 8 || age == 16 || age == 24) draws();
            if (age == GOOD_TAKES) for (LivingEntity f : friends) if (f.isAlive() && f.level() == level) mend(f);
            if (age == GOOD_TAKES) { sound(player.position(), SoundEvents.WARDEN_HEARTBEAT, 1.6F, .6F); Grey.GREY.give(player, 5, false); }
            if (age == GOOD_GIVES - 2) pose(ArmPose.ENT_GIVE, 26);
            if (age == GOOD_GIVES + 6) give();
        }
        private void draws() { for (LivingEntity f : friends) if (f != player && f.isAlive() && f.level() == level) piece(Piece.ENT_DRAW, Casts.centre(f), player.position().add(0, 1.2, 0), Math.max(1.6F, f.getBbHeight()), player, f.getId()); }
        private void mend(LivingEntity f) {
            if (f instanceof ServerPlayer down && down != player && BodyService.isDowned(down)) { BodyService.revive(down); taken += 3; }
            StyleOps.cleanse(f);
            f.setTicksFrozen(0);
            float hurt = f.getMaxHealth() - f.getHealth();
            taken += (int) Math.min(4, hurt / 5);
            StyleOps.heal(f, f.getMaxHealth() * (.4F + .02F * tier));
            if (f instanceof ServerPlayer friend) {
                com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(friend, 60);
                // The dents in their armour, a quarter of what each piece could take.
                for (EquipmentSlot slot : EquipmentSlot.values()) { ItemStack worn = friend.getItemBySlot(slot); if (worn.isDamageableItem() && worn.getDamageValue() > 0) worn.setDamageValue(Math.max(0, worn.getDamageValue() - worn.getMaxDamage() / 4)); }
            }
            piece(Piece.ENT_HOME, Casts.centre(f), player.position().add(0, 1.2, 0), 1, player, 0);
        }
        private void give() {
            sound(player.position(), SoundEvents.SAND_BREAK, 2, .5F);
            sound(player.position(), SoundEvents.GENERIC_EXPLODE.value(), .5F, .6F);
            shake(player.position(), 14, .5F, 8);
            Vec3 way = StyleHits.level(player), hands = player.position().add(0, 1.2, 0).add(way.scale(.85));
            piece(Piece.ENT_RAIN, hands, hands.add(way.scale(9)), 3, null, 1);
            int n = 0;
            for (LivingEntity t : StyleHits.foes(player, player.position().add(way.scale(5)).add(0, 1, 0), 7.5)) {
                Vec3 to = t.position().subtract(player.position()).multiply(1, 0, 1);
                if (to.length() > 10 || to.normalize().dot(way) < .6) continue;
                n++;
                Places.wither(player, t);
                hit(t, 4 + Math.min(12, taken) + tier);
                shove(t, player.position(), .7, .3);
            }
            // Nobody there to have it: some of it stays.
            if (n == 0) Places.wear(player, 60); else Grey.GREY.spend(player, 5);
        }
    }
}
