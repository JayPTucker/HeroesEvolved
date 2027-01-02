package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.regeneration.BodyService;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;

/** Overgrowth's Supers: Flytrap (Offense), Old Oak (Defense) and Harvest Home (Support). */
public final class OvergrowthUltimates {
    public static final Ultimates.Ultimate OFFENSE = Ultimates.Ultimate.offense(Flytrap::new);
    public static final Ultimates.Ultimate DEFENSE = Ultimates.Ultimate.defense((p, tier, foe) -> new OldOak(p, tier));
    public static final Ultimates.Ultimate SUPPORT = Ultimates.Ultimate.support((p, tier, foe) -> new HarvestHome(p, tier));

    private OvergrowthUltimates() {}

    /** Flytrap: two leaves as big as a house open under them; they close, chew three times, and spit out what is left. */
    public static final class Flytrap extends Ultimates.Run {
        private final Vec3 foot;
        Flytrap(ServerPlayer p, int tier, LivingEntity foe) {
            super(p, tier, "overgrowth", "overgrowth_flytrap", foe);
            Vec3 at = foeAt(), ground = StyleOps.ground(level, at.add(0, 1, 0));
            foot = Math.abs(ground.y - at.y) < 3 ? ground : at;
        }
        @Override protected int length() { return TRAP; }
        @Override protected void open() {
            cue();
            pose(ArmPose.OG_TRAP, TRAP_SHUTS + 8);
            piece(Piece.OG_ULT_TRAP, foot, foot.add(facing), (float) Math.max(1, (foe == null ? .6 : foe.getBbWidth()) * .8), null, foeId() + 1);
            sound(foot, SoundEvents.ROOTED_DIRT_BREAK, 2, .4F);
            sound(foot, SoundEvents.BIG_DRIPLEAF_TILT_DOWN, 2, .5F);
            shake(foot, 22, .35F, TRAP_SHUTS);
            Vec3 look = foot.add(0, 1.6, 0);
            cinema(cam().key(0, around(foot, -7.5, 3.4, 2.4), look).key(TRAP_SHUTS + 2, around(foot, -6.4, 5.2, 3), look).key(TRAP_SPITS - 8, around(foot, -4.6, 6.2, 2), look)
                    .key(TRAP_SPITS + 10, around(foot, -6.5, 4.4, 3), look.add(facing.scale(1.5))).until(TRAP));
        }
        @Override protected void beat(int age) {
            if (age == TRAP_SHUTS) {
                sound(foot, SoundEvents.EVOKER_FANGS_ATTACK, 1.6F, .5F);
                sound(foot, SoundEvents.WOODEN_TRAPDOOR_CLOSE, 2, .5F);
                shake(foot, 26, .6F, 9);
                if (foe != null) hit(foe, 4 + tier * .4F);
                splash(foot.add(0, 1, 0), TRAP_WIDE, 4, t -> { if (!Casts.boss(t)) Casts.move(t, foot.subtract(t.position()).multiply(.25, 0, .25).add(0, .1, 0)); });
            }
            for (int i = 1; i <= 3; i++) if (age == TRAP_SHUTS + i * TRAP_CHEW) {
                sound(foot, SoundEvents.GENERIC_EAT, 2, .5F);
                sound(foot, SoundEvents.SLIME_BLOCK_BREAK, 1.4F, .5F);
                shake(foot, 16, .3F, 5);
                if (foe != null) hit(foe, 4 + tier * .4F);
                splash(foot.add(0, 1, 0), TRAP_WIDE * .7, 3, t -> {});
            }
            if (age == TRAP_SPITS) {
                sound(foot, SoundEvents.LLAMA_SPIT, 2, .5F);
                sound(foot, SoundEvents.SLIME_JUMP, 2, .5F);
                shake(foot, 20, .4F, 7);
                if (foe != null) { hit(foe, 7 + tier); release(); throwFoe(facing.scale(1.25).add(0, .5, 0)); }
            }
        }
        @Override protected void tidy(boolean broken) { if (broken) release(); }
    }

    /** Old Oak: older than anything near it. Its boughs catch every shot, and sweep off whoever comes close. */
    public static final class OldOak extends Ultimates.Run implements Ultimates.Deflecting {
        private final Vec3 trunk;
        private final Map<UUID, Integer> swept = new HashMap<>();
        private int bough;
        OldOak(ServerPlayer p, int tier) {
            super(p, tier, "overgrowth", "overgrowth_old_oak", null);
            Vec3 back = StyleOps.ground(level, origin.subtract(facing.scale(3.2)).add(0, 1, 0));
            trunk = Math.abs(back.y - origin.y) < 3 ? back : origin.subtract(facing.scale(3.2));
        }
        @Override protected int length() { return OAK; }
        private boolean ours(Entity e) { return e instanceof LivingEntity body && body.level() == level && flat(body.position(), trunk) < OAK_REACH && (e == player || Allies.allied(player, body)); }
        @Override protected void open() {
            cue();
            pose(ArmPose.OG_CALL_UP, 30);
            piece(Piece.OG_ULT_OAK, trunk, trunk.add(facing), 1, null, 0);
            sound(trunk, SoundEvents.ROOTED_DIRT_BREAK, 2, .4F);
            sound(trunk, SoundEvents.WOOD_BREAK, 1.6F, .4F);
            shake(trunk, 28, .5F, OAK_UP);
            heroShot(44, 3.4);
        }
        /** Where a bough reaches from. */
        private Vec3 fork() { return trunk.add(0, 6.4, 0); }
        @Override protected void beat(int age) {
            if (age == OAK_UP) { sound(trunk, SoundEvents.AZALEA_LEAVES_PLACE, 2, .5F); shake(trunk, 20, .3F, 6); }
            if (age < OAK_UP) return;
            for (Projectile shot : Shots.near(player, trunk.add(0, 2, 0), OAK_REACH + 4)) {
                Vec3 next = shot.position().add(shot.getDeltaMovement());
                if (flat(next, trunk) < OAK_REACH + .5 || flat(shot.position(), trunk) < OAK_REACH + .5) caught(shot);
            }
            if (age % 4 == 0) for (LivingEntity t : others(trunk.add(0, 1, 0), OAK_REACH * .72)) {
                if (age - swept.getOrDefault(t.getUUID(), -100) < 32) continue;
                swept.put(t.getUUID(), age);
                piece(Piece.OG_BOUGH, fork(), Casts.centre(t), 1, null, 2);
                hit(t, 5 + tier * .5F);
                shove(t, trunk, 1.35, .45);
                sound(Casts.centre(t), SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, .5F);
                sound(Casts.centre(t), SoundEvents.WOOD_HIT, 1.4F, .6F);
                break;
            }
            if (everySecond()) for (LivingEntity f : friends(OAK_REACH + 4)) if (ours(f)) StyleOps.heal(f, .5F);
        }
        private void caught(Entity shot) {
            piece(Piece.OG_BOUGH, fork(), shot.position(), 1, null, 1);
            if (bough++ % 2 == 0) sound(shot.position(), SoundEvents.WOOD_HIT, 1.2F, .9F);
            shot.discard();
        }
        @Override public boolean deflects(LivingEntity body) { return age >= OAK_UP && ours(body); }
        @Override public void turn(Entity shot) {
            if (shot != null) caught(shot);
            else piece(Piece.OG_BOUGH, fork(), player.position().add(facing.scale(1.6)).add(0, 1.3, 0), 1, null, 1);
        }
        @Override protected void finish() { sound(trunk, SoundEvents.AZALEA_LEAVES_FALL, 2, .5F); }
    }

    /** Harvest Home: a tree for each friend, already in fruit, and a bough that hands them one. */
    public static final class HarvestHome extends Ultimates.Run {
        private record Given(LivingEntity to, Vec3 tree) {}
        private final List<Given> orchard = new ArrayList<>();
        HarvestHome(ServerPlayer p, int tier) { super(p, tier, "overgrowth", "overgrowth_harvest_home", null); }
        @Override protected int length() { return ORCHARD; }
        @Override protected void open() {
            cue();
            pose(ArmPose.OG_CALL_UP, 30);
            List<LivingEntity> friends = new ArrayList<>(friends(ORCHARD_REACH));
            if (!friends.contains(player)) friends.addFirst(player);
            for (LivingEntity f : friends.subList(0, Math.min(8, friends.size()))) {
                Vec3 beside = f == player ? facing.scale(-1.8).add(side.scale(.8)) : f.position().subtract(origin).multiply(1, 0, 1).normalize().scale(1.9);
                Vec3 at = StyleOps.ground(level, f.position().add(beside).add(0, 1.2, 0));
                if (Math.abs(at.y - f.getY()) > 3) at = f.position();
                orchard.add(new Given(f, at));
                piece(Piece.OG_ULT_ORCHARD, at, Casts.centre(f), 1, null, f.getId() + 1);
                sound(at, SoundEvents.ROOTED_DIRT_BREAK, 1.4F, .6F);
            }
            heroShot(46, 3);
        }
        @Override protected void beat(int age) {
            if (age == ORCHARD_UP) for (Given g : orchard) {
                LivingEntity f = g.to;
                if (!f.isAlive() || f.level() != level) continue;
                if (f instanceof ServerPlayer down && BodyService.isDowned(down)) BodyService.revive(down);
                StyleOps.heal(f, 10 + tier);
                StyleOps.cleanse(f);
                if (f instanceof ServerPlayer friend) { PlayerEnergyService.restore(friend, PlayerEnergyService.getMaximumEnergy(friend)); friend.getFoodData().eat(8, .8F); }
                sound(f.position(), SoundEvents.CAVE_VINES_PICK_BERRIES, 1.4F, .8F);
                sound(f.position(), SoundEvents.GENERIC_EAT, 1, 1.1F);
            }
            if (age > ORCHARD_UP && everySecond()) for (Given g : orchard)
                for (LivingEntity f : friends(ORCHARD_REACH)) if (f.position().distanceTo(g.tree) < 4) { StyleOps.heal(f, 1); break; }
        }
        @Override protected void finish() { for (Given g : orchard) sound(g.tree, SoundEvents.AZALEA_LEAVES_FALL, 1.2F, .6F); }
    }
}
