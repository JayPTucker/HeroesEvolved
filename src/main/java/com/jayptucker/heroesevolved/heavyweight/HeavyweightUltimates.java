package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.regeneration.BodyService;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;

/** Heavyweight's Supers: The Big Swing (Offense), Hold Up the Sky (Defense) and Many Hands (Support). */
public final class HeavyweightUltimates {
    public static final Ultimates.Ultimate OFFENSE = Ultimates.Ultimate.offense(BigSwing::new);
    public static final Ultimates.Ultimate DEFENSE = Ultimates.Ultimate.defense((p, tier, foe) -> new HoldUpTheSky(p, tier));
    public static final Ultimates.Ultimate SUPPORT = Ultimates.Ultimate.support((p, tier, foe) -> new ManyHands(p, tier));

    private HeavyweightUltimates() {}

    private static void thud(Ultimates.Run run, Vec3 at, float volume, float pitch) { run.sound(at, HeavyweightService.cue(PowerCue.IMPACT), volume, pitch); }

    /**
     * The Big Swing: the tallest thing in reach comes up by the roots, goes all the way round once at nine blocks out, and
     * then up, and down in a line. With no tree about, it is a pillar of the ground itself.
     */
    public static final class BigSwing extends Ultimates.Run {
        public static final int TICKS = SWING_LANDS + 18;
        private final Set<UUID> swept = new HashSet<>();
        private Ground.Hole hole;
        private int of;
        private boolean tree;

        BigSwing(ServerPlayer p, int tier, LivingEntity foe) { super(p, tier, "heavyweight", "heavyweight_big_swing", foe); }
        @Override protected int length() { return TICKS; }
        @Override protected void open() {
            // A swing holds nobody: whoever it is aimed at has as long as the trunk takes to come round to get out of its way.
            release();
            cue();
            Vec3 root = at(1.4, 0, 0);
            BlockState under = level.getBlockState(BlockPos.containing(origin.x, origin.y - .1, origin.z));
            of = Block.getId(under.isAir() ? Blocks.STONE.defaultBlockState() : under);
            List<BlockPos> cells = nearestTree();
            if (!cells.isEmpty()) {
                tree = true;
                of = Block.getId(level.getBlockState(cells.get(0)));
                root = Vec3.atBottomCenterOf(cells.get(0));
                hole = Ground.take(player, level, cells);
            }
            pose(ArmPose.HEAVY_ULT_SWING, TICKS);
            piece(Piece.HEAVY_ULT_SWING, root, root.add(facing), tree ? 2 : 1, player, of);
            sound(root, HeavyweightService.cue(PowerCue.CHARGE), 1.4F, .7F);
            cinema(cam().key(0, at(-4, 2.6, 2.2), at(.6, 0, 1.4)).key(SWING_LIFTS - 2, at(-6.4, 4.4, 4.6), at(0, 0, 2.2)).key(SWING_LIFTS + SWING_ROUND, at(-8.5, 5.2, 7.4), at(1.5, 0, .8))
                    .key(SWING_LANDS - 10, at(-7, 5.6, 5.6), at(1.6, 0, 3.2)).key(SWING_LANDS, at(-5.4, 6.4, 3.4), at(5.5, 0, .4)).key(SWING_LANDS + 14, at(-6, 6.8, 4), at(5, 0, .6)).until(SWING_LANDS + 16));
        }
        /** The tallest tree with its trunk in reach. */
        private List<BlockPos> nearestTree() {
            BlockPos near = null;
            double best = 99;
            for (BlockPos at : BlockPos.betweenClosed(player.blockPosition().offset(-6, -1, -6), player.blockPosition().offset(6, 2, 6))) {
                if (!level.getBlockState(at).is(BlockTags.LOGS)) continue;
                double d = at.distToCenterSqr(player.position());
                if (d < best) { best = d; near = at.immutable(); }
            }
            return near == null ? List.of() : Ground.tree(player, level, near);
        }
        @Override protected void beat(int age) {
            still();
            player.setDeltaMovement(player.getDeltaMovement().multiply(0, 1, 0));
            if (age == 12) { thud(this, origin, 1.4F, .7F); shake(origin, 18, .4F, 8); }
            if (age == SWING_LIFTS) sound(origin, HeavyweightService.cue(PowerCue.HEAVY), 1.6F, 1.1F);
            if (age > SWING_LIFTS && age <= SWING_LIFTS + SWING_ROUND) round();
            if (age == SWING_LIFTS + SWING_ROUND + 4) sound(origin, HeavyweightService.cue(PowerCue.CHARGE), 1.2F, .9F);
            if (age == SWING_LANDS) down();
        }
        private void round() {
            double was = -swing(age - 1), now = -swing(age);
            for (LivingEntity t : StyleHits.foes(player, origin.add(0, 1.2, 0), SWING_REACH + 2)) {
                Vec3 to = t.position().subtract(origin);
                if (to.horizontalDistance() > SWING_REACH + t.getBbWidth() / 2 || Math.abs(to.y) > 3.5 || swept.contains(t.getUUID())) continue;
                double a = net.minecraft.util.Mth.positiveModulo(Math.atan2(to.dot(side), to.dot(facing)), Math.PI * 2);
                if (a > now + .2 || now - was < .02 && a > now) continue;
                swept.add(t.getUUID());
                hit(t, 11 + tier);
                Vec3 along = side.scale(Math.cos(a)).add(facing.scale(-Math.sin(a))), c = Casts.centre(t);
                piece(Piece.HEAVY_SMACK, c, c.add(along), 1.3F, null, 6);
                // The one it was aimed at goes down where they stand, under what is coming next; everyone else goes flying.
                if (t == foe) OneMore.down(player, t, SWING_LANDS - age);
                else com.jayptucker.heroesevolved.expansion.Signatures.fling(t, along.scale(1.35).add(0, .45, 0));
                thud(this, c, 1.2F, .9F);
                shake(c, 14, .5F, 6);
            }
        }
        private void down() {
            Vec3 end = at(SWING_LINE, 0, 0);
            for (LivingEntity t : StyleHits.foes(player, at(SWING_LINE / 2, 0, 1), SWING_LINE / 2 + 3)) {
                Vec3 to = t.position().subtract(origin);
                double along = to.dot(facing);
                if (along < 0 || along > SWING_LINE + 1 || Math.abs(to.dot(side)) > 2.4 + t.getBbWidth() / 2) continue;
                hit(t, 15 + 1.6F * tier);
                piece(Piece.HEAVY_SMACK, Casts.centre(t), Casts.centre(t).add(0, -1, 0), 1.6F, null, 10);
                OneMore.down(player, t, 40);
            }
            for (int i = 1; i <= 4; i++) { Vec3 at = Ground.floor(level, at(i * SWING_LINE / 4.4, 0, 1), 4); piece(Piece.HEAVY_DENT, at, at, 2.4F, null, 9); }
            if (hole != null) hole.close(GROUND_BACK);
            sound(end, HeavyweightService.cue(PowerCue.HEAVY), 2, .85F);
            thud(this, at(6, 0, 0), 2, .6F);
            shake(at(6, 0, 0), 30, 1.1F, 13);
        }
        @Override protected void tidy(boolean broken) { if (hole != null) hole.close(broken ? 20 : GROUND_BACK); }
    }

    /** Hold Up the Sky: a roof of earth nine blocks wide, held over everybody, and thrown when it is done. */
    public static final class HoldUpTheSky extends Ultimates.Run implements Ultimates.Deflecting {
        private int hits;
        private LivingEntity last;
        private int of;
        HoldUpTheSky(ServerPlayer p, int tier) { super(p, tier, "heavyweight", "heavyweight_hold_up_the_sky", null); }
        @Override protected int length() { return SKY_TICKS + 26; }
        private Vec3 roof() { return player.position().add(0, 3.1 - Math.min(.7, hits * .05), 0); }
        private boolean under(Entity e) {
            Vec3 off = e.position().subtract(player.position());
            return e.level() == level && off.horizontalDistance() < SKY_RADIUS + .3 && off.y > -2 && off.y < 3 && (e == player || e instanceof LivingEntity t && Allies.allied(player, t));
        }
        private boolean up() { return age >= SKY_LIFTS && age < SKY_TICKS + 8; }
        @Override protected void open() {
            cue();
            BlockState under = level.getBlockState(BlockPos.containing(origin.x, origin.y - .1, origin.z));
            of = Block.getId(under.isAir() ? Blocks.STONE.defaultBlockState() : under);
            pose(ArmPose.HEAVY_ULT_SKY, SKY_TICKS + 24);
            piece(Piece.HEAVY_ULT_SKY, origin, origin.add(facing), (float) SKY_RADIUS, player, of);
            sound(origin, HeavyweightService.cue(PowerCue.CHARGE), 1.5F, .65F);
            // Low, and from outside the square: what comes up out of the ground must not come up through the view.
            cinema(cam().key(0, -7.6, 3.4, 1.7, 0, 0, 1).key(SKY_LIFTS, -7.9, 4.4, .9, 0, 0, 1.9).key(44, -7.4, 5.6, 1.2, 0, 0, 2).until(44));
        }
        @Override protected void beat(int age) {
            player.setDeltaMovement(player.getDeltaMovement().multiply(.35, 1, .35));
            if (age == SKY_LIFTS) { thud(this, origin, 1.6F, .7F); shake(origin, 20, .6F, 9); }
            if (!up()) { if (age == SKY_TICKS + 14) fall(); return; }
            Vec3 roof = roof();
            for (Projectile shot : Shots.near(player, roof, SKY_RADIUS + 5)) {
                Vec3 at = shot.position(), next = at.add(shot.getDeltaMovement());
                boolean through = Math.max(at.y, next.y) > roof.y - .4 && Math.min(at.y, next.y) < roof.y + 1 && next.subtract(roof).horizontalDistance() < SKY_RADIUS;
                boolean near = shot.position().subtract(player.position()).horizontalDistance() < SKY_RADIUS && at.y > player.getY();
                if (!through && !near) continue;
                if (shot.getOwner() instanceof LivingEntity by && Casts.foe(player, by)) last = by;
                shot.discard();
                struck(new Vec3(at.x, roof.y, at.z));
            }
            if (everySecond() && player.isAlive()) sound(player.position(), HeavyweightService.cue(PowerCue.STRIKE), .5F, .6F);
        }
        /** Each one drives them down a little. */
        private void struck(Vec3 at) {
            hits++;
            piece(Piece.HEAVY_KNOCK, at, at.add(0, 1, 0), 1.4F, null, 2);
            piece(Piece.HEAVY_ULT_SKY, at, at, 1, player, -Math.min(15, hits));
            thud(this, at, .9F, 1.1F);
            shake(player.position(), 9, .35F, 5);
        }
        @Override public boolean deflects(LivingEntity body) { return up() && under(body); }
        @Override public void turn(Entity shot) {
            if (shot instanceof Projectile round && round.getOwner() instanceof LivingEntity by && Casts.foe(player, by)) last = by;
            struck(shot == null ? roof() : new Vec3(shot.getX(), roof().y, shot.getZ()));
            if (shot != null) shot.discard();
        }
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (!up() || !under(victim) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            Entity by = event.getSource().getEntity(), what = event.getSource().getDirectEntity();
            if (by == player) return;
            Vec3 from = event.getSource().getSourcePosition();
            boolean above = from != null && from.y > player.getY() + 2.6, shot = event.getSource().is(DamageTypeTags.IS_PROJECTILE) || event.getSource().is(DamageTypeTags.IS_LIGHTNING) || event.getSource().is(DamageTypeTags.IS_EXPLOSION);
            if (by instanceof LivingEntity foe && Casts.foe(player, foe)) last = foe;
            if (above || shot || by == null && what == null && event.getSource().is(DamageTypeTags.DAMAGES_HELMET)) { event.setCanceled(true); struck(roof()); }
            else event.setAmount(event.getAmount() * .6F);
        }
        /** Down it comes on whoever was hitting it. */
        private void fall() {
            Vec3 to = last != null && last.isAlive() && last.level() == level && last.distanceTo(player) < 40 ? last.position()
                    : Ground.floor(level, player.position().add(StyleHits.level(player).scale(9)).add(0, 3, 0), 12);
            Vec3 floor = Ground.floor(level, to.add(0, .5, 0), 6);
            piece(Piece.HEAVY_HEAP_OUT, roof(), floor, (float) SKY_RADIUS, null, -of);
            sound(player.position(), HeavyweightService.cue(PowerCue.CAST), 1.6F, .7F);
            float blow = 9 + tier + Math.min(9, hits * .7F);
            Casts.start(HeavyweightNodes.later(player, 9, () -> {
                for (LivingEntity t : StyleHits.foes(player, floor, SKY_RADIUS + .6)) { StyleOps.hurt(player, t, blow); OneMore.down(player, t, 30); }
                HeavyweightService.dent(player, floor, SKY_RADIUS + .5, 8);
            }));
        }
        /** For the drawing and the tests: how often it has been hit. */
        public int hits() { return hits; }
    }

    /** Many Hands: the chalk goes round, and for twelve seconds everybody can lift. */
    public static final class ManyHands extends Ultimates.Run {
        private static final Map<UUID, Long> LENT = new HashMap<>();
        private final Set<ServerPlayer> hands = new HashSet<>();
        private final Set<UUID> swinging = new HashSet<>();
        ManyHands(ServerPlayer p, int tier) { super(p, tier, "heavyweight", "heavyweight_many_hands", null); }
        @Override protected int length() { return HANDS_CLAP + HANDS_TICKS; }
        /** Whether somebody who isn't a Heavyweight may lift like one now. */
        static boolean lent(ServerPlayer p) { Long until = LENT.isEmpty() ? null : LENT.get(p.getUUID()); return until != null && p.serverLevel().getGameTime() < until; }

        @Override protected void open() {
            cue();
            pose(ArmPose.HEAVY_ULT_HANDS, 34);
            heroShot(44, 2.4);
            piece(Piece.HEAVY_ULT_HANDS, origin, origin.add(facing), (float) HANDS_RADIUS, player, 0);
        }
        @Override protected void beat(int age) {
            if (age == HANDS_CLAP) {
                sound(player.getEyePosition(), HeavyweightService.cue(PowerCue.STRIKE), 2, 1.5F);
                sound(player.getEyePosition(), HeavyweightService.cue(PowerCue.HEAVY), 1.2F, 1.3F);
                shake(origin, 26, .5F, 8);
            }
            if (age < HANDS_CLAP) return;
            if (age % 10 == HANDS_CLAP % 10) for (LivingEntity f : friends(HANDS_RADIUS)) {
                if (!(f instanceof ServerPlayer friend)) { if (age == HANDS_CLAP) StyleOps.heal(f, 6 + tier); continue; }
                if (friend != player && BodyService.isDowned(friend)) { BodyService.revive(friend); StyleMotion.push(friend, new Vec3(0, .4, 0)); piece(Piece.HEAVY_LETGO, friend.position(), friend.position().add(facing), 1, friend, 2); }
                if (!hands.add(friend)) continue;
                StyleOps.heal(friend, 6 + tier);
                piece(Piece.HEAVY_ULT_HANDS, friend.position(), origin, 1, friend, 1);
                sound(friend.position(), HeavyweightService.cue(PowerCue.CAST), .8F, 1.3F);
                if (friend == player || NewPowers.wields(friend, NewPowers.HEAVYWEIGHT)) continue;
                LENT.put(friend.getUUID(), level.getGameTime() + length() - age);
                friend.displayClientMessage(Component.translatable("heavyweight.heroesevolved.hands", player.getDisplayName()), true);
            }
            for (ServerPlayer friend : hands) if (lent(friend)) {
                if (Load.last(friend) != null) Burden.carry(friend);
                // The hand they would hit with throws it.
                boolean swing = friend.swinging;
                if (!swing) swinging.remove(friend.getUUID());
                else if (swinging.add(friend.getUUID()) && Load.last(friend) != null) Hurl.release(friend, Load.last(friend), 0);
            }
        }
        /** An empty-handed touch by a friend who was lent hands: a creature or a block comes up. */
        static boolean touch(ServerPlayer p, Entity body, BlockPos at) {
            if (!lent(p) || !p.getMainHandItem().isEmpty() || NewPowers.wields(p, NewPowers.HEAVYWEIGHT) || Load.last(p) != null) return false;
            if (body != null) {
                if (body instanceof LivingEntity t && Casts.boss(t)) return false;
                if (Load.take(p, body, body instanceof LivingEntity && Allies.allied(p, body)) == null) return false;
            } else {
                if (!Ground.comesUp(p, p.serverLevel(), at, false)) return false;
                BlockState state = p.level().getBlockState(at);
                Ground.Hole hole = Ground.take(p, p.serverLevel(), List.of(at));
                if (hole == null || Load.take(p, Load.Kind.BLOCK, HeftShape.one(state), Weighing.of(p.level(), state), Vec3.atCenterOf(at), hole, null) == null) return false;
                HeavyweightService.show(p, Piece.HEAVY_TEAR, Vec3.atCenterOf(at).add(0, .5, 0), p.position(), .55, null, Block.getId(state));
            }
            HeavyweightService.pose(p, ArmPose.HEAVY_GRAB, 14);
            HeavyweightService.sound(p, p.position(), HeavyweightService.cue(PowerCue.CAST), 1, 1.1F);
            return true;
        }
        @Override protected void tidy(boolean broken) {
            for (ServerPlayer friend : hands) if (LENT.remove(friend.getUUID()) != null) Load.dropAll(friend);
        }
    }
}
