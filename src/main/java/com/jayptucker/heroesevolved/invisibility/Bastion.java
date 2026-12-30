package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Bastion (Invisibility's signature): a dome of force six blocks round wherever they're standing, for six seconds, and nobody but
 * their friends knows it's there. Shots glance off and fly back, foes are shoved out through the wall, and whoever's under it with
 * them takes half. Every shot that comes off it finds another piece. When it goes, or on a second press, it's every piece they
 * didn't find that hits them: leave it alone and it's the worst thing they could have done. {@code PaneArt.bastion} draws it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Bastion {
    public static final String ID = "bastion";
    public static final int HOLD = 120, RESEND = 20;
    public static final double RADIUS = 6, BURST = 9;
    /** How much of a blow a friend under the dome still takes. */
    public static final float SHELTERED = .5F;
    /** What there is of it to find, what a shot finds and what somebody shoved into it does; and how much worse it is if nobody has. */
    public static final float PIECES = 44, SHOT = 4, SHOVED = 1.5F, UNFOUND = 1.2F;

    private Bastion() {}

    public static boolean canUse(ServerPlayer p) { return true; }

    public static boolean activate(ServerPlayer p, int tier) {
        Run run = new Run(p, tier, p.position());
        if (!Signatures.start(ID, run)) return false;
        run.show();
        ArmPosePayload.show(p, ArmPose.FORCE_ROUND, 18);
        run.level.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.4F, 1.3F);
        run.level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, .8F);
        return true;
    }

    static final class Run extends Signatures.Run {
        final Vec3 centre;
        final Set<UUID> glanced = new HashSet<>();
        final Found found = new Found(PIECES);
        int turned;

        Run(ServerPlayer player, int tier, Vec3 centre) { super(player, tier); this.centre = centre; }

        /** Friends see all of it; everybody else sees what's been found. */
        void show() {
            double share = found.share(Panes.now(player));
            for (ServerPlayer viewer : level.players()) {
                boolean ours = ForceFieldService.friend(player, viewer);
                if (!ours && share < .01 || viewer.position().distanceToSqr(centre) > 128 * 128) continue;
                ForceFieldService.tell(viewer, new SetPiecePayload(Piece.FORCE_BASTION.ordinal(), centre, centre.add(0, RADIUS * (1 + share), 0), (float) RADIUS, -1, ours ? age : -1, 0));
            }
        }
        private void find(float by) { Panes.find(player, found, by, 0, 0); show(); }

        boolean inside(Entity e) { return e.position().distanceToSqr(centre) <= RADIUS * RADIUS && e.getY() >= centre.y - 1.5; }

        @Override protected boolean tick() {
            if (age % RESEND == 0 && age < HOLD) show();
            deflect();
            if (age % 4 == 0) shove();
            if (age >= HOLD) { burst(); return false; }
            return true;
        }

        @Override protected boolean press() {
            burst();
            Signatures.end(ID, player);
            return true;
        }

        /** Shots from outside glance off the wall and fly back the way they came. */
        private void deflect() {
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, new AABB(centre, centre).inflate(RADIUS + 3))) {
                if (glanced.contains(shot.getUUID())) continue;
                Entity owner = shot.getOwner();
                if (owner instanceof LivingEntity o && !ExpansionSkills.hostile(player, o)) continue;
                Vec3 pos = shot.position(), v = shot.getDeltaMovement(), next = pos.add(v);
                double now = pos.distanceTo(centre), then = next.distanceTo(centre);
                if (now < RADIUS - .2 || then > RADIUS + .6 || then >= now) continue;
                Vec3 normal = pos.subtract(centre).normalize();
                Vec3 bounced = v.subtract(normal.scale(2 * v.dot(normal))).scale(.8);
                shot.setDeltaMovement(bounced);
                shot.setOwner(player);
                shot.hurtMarked = true;
                glanced.add(shot.getUUID());
                turned++;
                Vec3 at = centre.add(normal.scale(RADIUS));
                SetPiecePayload.send(level, Piece.FORCE_RIPPLE, at, at.add(normal), 1.6F, null);
                find(SHOT);
                level.playSound(null, BlockPos.containing(at), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1, 1.5F);
            }
        }

        /** Foes inside are pushed out through the wall. */
        private void shove() {
            for (LivingEntity foe : Signatures.foes(player, centre, RADIUS + 1, false)) {
                if (!inside(foe)) continue;
                Vec3 out = foe.position().subtract(centre).multiply(1, 0, 1);
                out = out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize();
                Signatures.fling(foe, out.scale(.75).add(0, .2, 0));
                if (age % 8 == 0) {
                    Vec3 at = centre.add(out.scale(RADIUS)).add(0, Math.min(RADIUS - 1, foe.getY() - centre.y + 1), 0);
                    SetPiecePayload.send(level, Piece.FORCE_RIPPLE, at, at.add(out), 1.2F, null);
                    find(SHOVED);
                }
            }
        }

        void burst() {
            float damage = (3 + tier) * (1 + UNFOUND * (1 - (float) found.share(Panes.now(player))));
            for (LivingEntity foe : Signatures.foes(player, centre.add(0, 1, 0), BURST, false)) {
                Signatures.hit(foe, PowerDamage.of(player), damage);
                Vec3 out = foe.position().subtract(centre).multiply(1, 0, 1);
                Signatures.fling(foe, (out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize()).scale(1.4).add(0, .4, 0));
            }
            SetPiecePayload.send(level, Piece.FORCE_BASTION_BURST, centre, centre.add(0, RADIUS, 0), (float) BURST, null);
            level.playSound(null, BlockPos.containing(centre), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2, .7F);
            level.playSound(null, BlockPos.containing(centre), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.4F, 1.4F);
            CameraShakePayload.sendAround(level, centre, BURST * 2, .8F, 8);
            ArmPosePayload.show(player, ArmPose.FORCE_GOES, 16);
        }
    }

    /** Whether any Bastion covers this body for a friend of its caster. */
    public static boolean shelters(LivingEntity body) {
        for (Run run : Signatures.<Run>all(ID))
            if (run.level == body.level() && run.inside(body) && (body == run.player || ExpansionSkills.friendly(run.player, body))) return true;
        return false;
    }

    /** Friends under the dome take half. */
    @SubscribeEvent public static void sheltered(LivingIncomingDamageEvent event) {
        if (event.getAmount() > 0 && shelters(event.getEntity())) event.setAmount(event.getAmount() * SHELTERED);
    }

    /** For tests: how many shots this caster's dome has turned (-1 when none is up). */
    public static int turned(ServerPlayer p) {
        Run run = Signatures.get(ID, p);
        return run == null ? -1 : run.turned;
    }
}
