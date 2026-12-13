package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Breakaway (Refuge, in Clean Exit's old slot): four crystal plates fold onto the friend you aim at (a teammate, or a
 * player outside your team who is crouching), or onto yourself: chest, right, back and left. Each lands on the body at
 * {@link AssemblyGeometry#braceArrival} and only guards once it has. A blow or shot from anyone else then breaks the
 * plate that faces it best: the body takes {@link AssemblyGeometry#BRACE_TAKEN} of the damage, and the plate bursts at
 * the striker if it is within {@link AssemblyGeometry#BRACE_SPALL} blocks (and may be harmed: PvP and teams apply),
 * hurting it and throwing it back (never a boss). One Matter a plate; plates still on when it ends fly home as Matter.
 * <p>
 * The plates are drawn bound to the body ({@code MATTER_BRACE}), re-sent once a second and again whenever a plate
 * breaks, at most once a tick, so a broken plate is gone from the drawing as the blow lands.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Breakaway {
    /** Each builder's plates, by the builder: one set at a time. */
    private static final Map<UUID, Brace> BRACES = new HashMap<>();
    /** A bursting plate's own hit is never caught by another plate. */
    private static boolean spalling;

    private static final class Brace {
        final ServerPlayer owner; final ServerLevel level; final LivingEntity wearer; final Vec3 from; final float spall;
        final long start, until;
        int mask; long lastSent = -1000; boolean dirty = true;
        Brace(ServerPlayer owner, LivingEntity wearer, int plates, float spall) {
            this.owner = owner; level = owner.serverLevel(); this.wearer = wearer; this.spall = spall;
            from = MatterAssemblyService.hand(owner); start = level.getGameTime();
            until = start + AssemblyGeometry.BRACE_TICKS; mask = (1 << plates) - 1;
        }
        boolean landed(int plate) { return (mask & 1 << plate) != 0 && level.getGameTime() - start >= AssemblyGeometry.braceArrival(plate); }
    }

    private Breakaway() {}

    /** The plates still on {@code wearer} from anyone's Breakaway, landed or not (tests and the HUD). */
    public static int plates(LivingEntity wearer) {
        int n = 0;
        for (Brace b : BRACES.values()) if (b.wearer == wearer) n += Integer.bitCount(b.mask);
        return n;
    }

    static boolean cast(ServerPlayer p, int tier) {
        LivingEntity friend = MatterAssemblyService.aimAlly(p, AssemblyGeometry.BRACE_RANGE);
        LivingEntity wearer = friend != null ? friend : p;
        int plates = Math.min(AssemblyGeometry.BRACE_PLATES, Matter.of(p));
        if (plates < 1) {
            MatterAssemblyService.message(p, "Breakaway needs a Matter a plate: take a construct apart, or wait for it to regrow.");
            return false;
        }
        // A second cast replaces the first set: its plates fly home first.
        Brace old = BRACES.remove(p.getUUID());
        if (old != null) end(old, old.wearer != wearer);
        for (int i = 0; i < plates; i++) Matter.take(p);
        Matter.sync(p, false);
        BRACES.put(p.getUUID(), new Brace(p, wearer, plates, AssemblyGeometry.spallDamage(tier)));
        ArmPosePayload.show(p, ArmPose.MATTER_FORM, 12);
        MatterAssemblyService.sound(p, SoundEvents.AMETHYST_CLUSTER_PLACE, .9F, 1.4F);
        p.serverLevel().playSound(null, wearer.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, .7F, 1.3F);
        return true;
    }

    static void tick() {
        for (Brace b : List.copyOf(BRACES.values())) {
            long now = b.level.getGameTime();
            boolean over = now >= b.until || b.mask == 0 || !b.wearer.isAlive() || b.wearer.isRemoved() || b.wearer.level() != b.level
                    || b.owner.isRemoved() || b.owner.serverLevel() != b.level || !MatterAssemblyService.authorized(b.owner);
            if (over) { BRACES.remove(b.owner.getUUID()); end(b, true); continue; }
            if (b.dirty || now - b.lastSent >= 20) show(b, now);
        }
    }

    private static void show(Brace b, long now) {
        int seed = b.mask | (int) Math.min(4095, now - b.start) << 4;
        SetPiecePayload.sendSeeded(b.level, Piece.MATTER_BRACE, b.from, b.wearer.position(), Math.max(.5F, b.wearer.getBbHeight()), b.wearer, 0, seed);
        b.lastSent = now; b.dirty = false;
    }

    /** The plates come off: whatever is still on flies home as Matter, and (if asked) the drawing is stopped at once. */
    private static void end(Brace b, boolean stopDrawing) {
        int left = Integer.bitCount(b.mask);
        if (left > 0 && !b.owner.isRemoved()) Matter.returned(b.owner, b.wearer.getBoundingBox().getCenter(), left);
        if (stopDrawing && !b.wearer.isRemoved())
            SetPiecePayload.sendSeeded(b.level, Piece.MATTER_BRACE, b.from, b.wearer.position(), 1, b.wearer, 0, 0);
        b.mask = 0;
    }

    /** Plates are applied after armour (Second Foundation, at the lowest priority, then sees what is left). */
    @SubscribeEvent public static void struck(LivingDamageEvent.Pre event) {
        if (spalling || BRACES.isEmpty() || event.getNewDamage() <= 0) return;
        LivingEntity wearer = event.getEntity();
        if (!(wearer.level() instanceof ServerLevel)) return;
        Entity attacker = event.getSource().getEntity(), direct = event.getSource().getDirectEntity();
        Entity from = direct != null ? direct : attacker;
        if (from == null || from == wearer || attacker == wearer) return;
        for (Brace b : BRACES.values()) {
            if (b.wearer != wearer || b.mask == 0) continue;
            Vec3 toward = from.position().subtract(wearer.position()).multiply(1, 0, 1);
            if (toward.lengthSqr() < 1e-4) toward = wearer.getLookAngle().multiply(1, 0, 1);
            toward = toward.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : toward.normalize();
            int best = -1; double facing = -2;
            for (int i = 0; i < AssemblyGeometry.BRACE_PLATES; i++) {
                if (!b.landed(i)) continue;
                double dot = AssemblyGeometry.plateFacing(i, wearer.yBodyRot).dot(toward);
                if (dot > facing) { facing = dot; best = i; }
            }
            if (best < 0) continue;
            event.setNewDamage(event.getNewDamage() * AssemblyGeometry.BRACE_TAKEN);
            b.mask &= ~(1 << best); b.dirty = true;
            Vec3 out = AssemblyGeometry.plateFacing(best, wearer.yBodyRot);
            Vec3 at = AssemblyGeometry.plateAt(wearer.position(), wearer.getBbWidth(), wearer.getBbHeight(), out);
            SetPiecePayload.send(b.level, Piece.MATTER_BOUNCE, at, at.add(out), 2, null);
            b.level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1, 1.2F);
            if (attacker instanceof LivingEntity foe && foe.isAlive() && foe.distanceToSqr(wearer) <= AssemblyGeometry.BRACE_SPALL * AssemblyGeometry.BRACE_SPALL
                    && !b.owner.isRemoved() && MatterAssemblyService.canHarm(b.owner, foe)) {
                // The plate bursts at the one who broke it: its spall flies along a Shard's path and throws them back.
                Vec3 hitAt = foe.getBoundingBox().getCenter();
                SetPiecePayload.send(b.level, Piece.MATTER_SHARD, at, hitAt, 2, null);
                SetPiecePayload.send(b.level, Piece.MATTER_BOUNCE, hitAt, at, 1, null);
                spalling = true;
                try {
                    if (Signatures.hit(foe, b.owner.damageSources().thrown(b.owner, b.owner), b.spall)) {
                        Vec3 away = foe.position().subtract(wearer.position()).multiply(1, 0, 1);
                        away = away.lengthSqr() < 1e-4 ? toward : away.normalize();
                        Signatures.fling(foe, away.scale(.9).add(0, .3, 0));
                    }
                } finally { spalling = false; }
            }
            return;
        }
    }

    /** Everything taken apart (Shift plus a key): the plates fly home. */
    static boolean release(ServerPlayer p) {
        Brace b = BRACES.remove(p.getUUID());
        if (b == null) return false;
        end(b, true);
        return true;
    }

    static void forget(ServerPlayer p) { BRACES.remove(p.getUUID()); }
    static void clear() { BRACES.clear(); }
}
