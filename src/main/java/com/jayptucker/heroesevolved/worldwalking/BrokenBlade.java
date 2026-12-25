package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.Move;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * The broken blade (from Level 20): the pieces of Hiro's sword drawn out of the bearer's own chest with its own hilt. They
 * hang over it where the blade was, each apart from the next, and never join: <b>the sword is never whole again</b> (the
 * user, December 25, 2026), and what is between the pieces is what cuts the world. As a stroke falls they fly further
 * apart, so it reaches further ({@link WorldwalkingGeometry#spread}). The five keys become the same five ideas, longer and
 * lasting: Long Cut, Worldcut, Rend, Turn Aside, Waymark. While the shards hang on the hilt the heart doesn't skip and the
 * body can't come apart; the cracks show on the steel, and a blade that cracks through bursts back into them.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BrokenBlade {
    public static final int LEVEL = 20;
    /** Two heavy cuts closer together than this strain the steel; a blow this hard cracks it as it is turned aside. */
    private static final int STEADY = 40;
    private static final float HARD_BLOW = 9;
    private static final double GUARD_DRAIN = 3 / 20.0;

    private static final class Drawn { ServerPlayer p; long lastHeavy = -1000; }
    private static final Map<UUID, Drawn> DRAWN_NOW = new HashMap<>();

    private BrokenBlade() {}

    public static boolean drawn(ServerPlayer p) { Drawn d = DRAWN_NOW.get(p.getUUID()); return d != null && d.p == p; }
    /** In the middle of coming out or going back. */
    static boolean busy(ServerPlayer p) { return Casts.running(p, Out.class) != null || Casts.running(p, Back.class) != null; }
    static boolean hilt(ServerPlayer p) { return p.getMainHandItem().is(ModItems.HIRO_SWORD_SHARDS.get()); }

    // ---- Out of the chest, and back

    /** The hilt used: pressed to the heart, the pieces come out of them after it; used again, they go back. */
    public static boolean use(ServerPlayer p) {
        if (!NewPowers.wields(p, NewPowers.WORLDWALKING) || p.isSpectator() || Walk.walking(p)) return false;
        if (level(p) < LEVEL) { p.displayClientMessage(net.minecraft.network.chat.Component.translatable("worldwalking.heroesevolved.level", LEVEL), true); return false; }
        if (SHARDS.spent(p)) { say(p, "worldwalking.heroesevolved.in_pieces"); return false; }
        if (busy(p)) return false;
        if (drawn(p)) { Casts.start(new Back(p, PUT_BACK)); return true; }
        Drawn d = new Drawn();
        d.p = p;
        DRAWN_NOW.put(p.getUUID(), d);
        // Every one that is out comes home first: the hilt calls all of them.
        for (Seams.Seam s : Seams.of(p)) if (s.shard >= 0) Sheathe.fade(s);
        Casts.stop(p, DrawingCut.Cut.class); Casts.stop(p, StepAside.Scatter.class);
        OldLand.use(p);
        Casts.start(new Out(p));
        return true;
    }

    /** In the hand at once, with none of the drawing of it. */
    static void ready(ServerPlayer p) {
        Drawn d = new Drawn();
        d.p = p;
        DRAWN_NOW.put(p.getUUID(), d);
        WorldwalkingService.draw(p);
        flag(p, ON_HILT, true);
    }

    private static final class Out extends Casts.Cast {
        Out(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            WorldwalkingService.draw(p);
            flag(p, ON_HILT, true);
            pose(p, ArmPose.WW_SWORD_OUT, DRAW_OUT + 8);
            Vec3 heart = Shards.heart(p);
            stands(Piece.WW_SWORD_OUT, heart, Piece.WW_SWORD_OUT.ticks);
            show(p, Piece.WW_SWORD_OUT, heart, heart.add(StyleHits.level(p)), 1, p);
            sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1, .8F);
        }
        @Override protected boolean tick() {
            if (age == 7) sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), .7F, .7F);
            // Each piece as it is stopped short of the one before.
            for (int i = 0; i < 9; i++) if (age == Math.round(pieceIn(i))) sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_PLACE, .9F, .8F + .1F * i);
            if (age == DRAW_OUT - 1) {
                sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, .6F);
                sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, .8F, 1.6F);
                shake(p, p.position(), 8, .15F, 5);
            }
            if (!hilt(p)) { drop(p); return false; }
            return age < DRAW_OUT;
        }
        @Override protected void end() { if (!p.isAlive()) drop(p); }
    }

    private static final class Back extends Casts.Cast {
        private final int ticks;
        Back(ServerPlayer p, int ticks) {
            super(p, NewPowers.WORLDWALKING);
            this.ticks = ticks;
            if (ticks == PUT_BACK) {
                pose(p, ArmPose.WW_SWORD_BACK, PUT_BACK + 2);
                Vec3 heart = Shards.heart(p);
                show(p, Piece.WW_SWORD_BACK, heart, heart.add(StyleHits.level(p)), 1, p);
                sound(p, p.position(), SoundEvents.TRIDENT_RETURN, .9F, .7F);
            }
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() { return age < ticks; }
        @Override protected void end() {
            drop(p);
            if (ticks == PUT_BACK && p.isAlive()) sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_PLACE, 1, .6F);
        }
    }

    /** The hilt is wanted for something else: the pieces leave it for the body at once. */
    static void home(ServerPlayer p) { if (drawn(p)) { stopMoves(p); Casts.start(new Back(p, 4)); } }

    /** The steel is in the body again, whatever it was doing. */
    private static void drop(ServerPlayer p) {
        if (DRAWN_NOW.remove(p.getUUID()) == null) return;
        stopMoves(p);
        flag(p, ON_HILT, false);
        sheathed(p);
    }
    private static void stopMoves(ServerPlayer p) { Casts.stop(p, Guard.class); Casts.stop(p, Choose.class); Casts.stop(p, Out.class); }

    /** The blade cracked through ({@link Shatter}): what is left of it is flung out of the hand. */
    static void burst(ServerPlayer p) {
        if (!drawn(p)) return;
        Casts.stop(p, Heavy.class); Casts.stop(p, Rend.class); Casts.stop(p, Plant.class); Casts.stop(p, Cut.class);
        drop(p);
    }

    /** Strains the steel: {@code n} more of it cracks. False if it cracked through. */
    static boolean strain(ServerPlayer p, int n) {
        for (int i = 0; i < n; i++) {
            if (SHARDS.cracked(p) >= SHARDS.count(p) && !SHARDS.safe(p)) { Shatter.shatter(p, true); return false; }
            SHARDS.crack(p, p.getRandom().nextInt(SHARDS.count(p)));
        }
        return true;
    }

    static void tick(MinecraftServer server) {
        for (Drawn d : List.copyOf(DRAWN_NOW.values())) {
            ServerPlayer p = d.p;
            if (p.isRemoved() && !p.isAlive() || p.hasDisconnected() || !NewPowers.wields(p, NewPowers.WORLDWALKING)) { drop(p); continue; }
            // The hilt left the hand: the steel goes home on its own.
            if (!hilt(p) && !busy(p)) { stopMoves(p); Casts.start(new Back(p, 4)); }
        }
    }

    // ---- The five keys

    static boolean press(ServerPlayer p, Move move) {
        if (busy(p) || Casts.running(p, Heavy.class) != null || Casts.running(p, Rend.class) != null || Casts.running(p, Plant.class) != null || Casts.running(p, Cut.class) != null
                || Casts.running(p, Guard.class) != null || Casts.running(p, Choose.class) != null) return false;
        switch (move) {
            case CUT -> Casts.start(new Heavy(p));
            case SHEATHE -> Casts.start(new Rend(p));
            case EXILE -> Casts.start(new Guard(p));
            case GROUND -> { if (!p.onGround()) { say(p, "worldwalking.heroesevolved.no_ground"); return false; } Casts.start(new Plant(p)); }
            case STEP -> {
                List<Doors.Choice> choices = Doors.choices(p);
                if (choices.isEmpty()) { say(p, "worldwalking.heroesevolved.no_mark"); return false; }
                Casts.start(new Choose(p, choices));
            }
        }
        return true;
    }

    /** Long Cut: the pieces fly apart along the stroke, for twice the reach, and the seam they leave stands a minute with nothing holding it. */
    private static final class Heavy extends Casts.Cast {
        private static final double DAMAGE = 9;
        private final Vec3 look, at, along;
        Heavy(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            // Where it will fall is fixed as the blade goes up.
            look = p.getLookAngle();
            at = DrawingCut.before(p, HEAVY_STANDS);
            along = slant(look, slanted(p, HEAVY_SLANT));
            pose(p, ArmPose.WW_HEAVY, HEAVY_AT + 13);
            stands(Piece.WW_HEAVY, at, Piece.WW_HEAVY.ticks);
            show(p, Piece.WW_HEAVY, at, at.add(along), HEAVY_LENGTH, p);
            sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), .5F, .6F);
        }
        @Override protected boolean tick() {
            if (age == HEAVY_AT - 2 && p.onGround() && !p.isShiftKeyDown()) StyleMotion.push(p, StyleHits.level(p).scale(.42).add(0, .02, 0));
            if (age < HEAVY_AT) return true;
            Vec3 eye = p.getEyePosition(), mid = eye.add(look.scale(HEAVY_REACH * .5));
            for (LivingEntity t : StyleHits.foes(p, mid, HEAVY_REACH * .6 + 1)) {
                Vec3 to = Casts.centre(t).subtract(eye);
                double ahead = to.dot(look);
                if (ahead < -.4 || ahead > HEAVY_REACH + t.getBbWidth() || to.subtract(look.scale(ahead)).length() > 1.5 + t.getBbWidth() * .5 || !StyleHits.exposed(p, eye, Casts.centre(t))) continue;
                strike(p, t, damage(p, DAMAGE) * (WorldwalkingNodes.sharp(p) ? 1.5 : 1), eye);
                Casts.move(t, look.multiply(1, 0, 1).normalize().scale(.7).add(0, .22, 0));
            }
            WorldwalkingNodes.split(p, mid, HEAVY_REACH * .5);
            sound(p, at, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, .55F);
            sound(p, at, SoundEvents.GLASS_BREAK, 1.1F, .5F);
            sound(p, at, SoundEvents.TRIDENT_THUNDER.value(), .35F, 1.8F);
            shake(p, at, 10, .22F, 5);
            // The oldest of them closes when there are too many.
            List<Seams.Seam> standing = Seams.of(p).stream().filter(s -> s.shardless).toList();
            if (standing.size() >= LONG_SEAMS) Seams.shut(standing.getFirst(), true);
            Seams.shardless(p, at, along, HEAVY_LENGTH, WIDEST, LONG_SEAM_TICKS);
            Drawn d = DRAWN_NOW.get(p.getUUID());
            long now = Reserve.now(p);
            if (d != null) { boolean soon = now - d.lastHeavy < STEADY; d.lastHeavy = now; if (soon) strain(p, 1); }
            return false;
        }
    }

    /** Rend: once round with the pieces flung out as far as they go, each foe cut as they get to them; then every seam slams. */
    private static final class Rend extends Casts.Cast {
        private static final double DAMAGE = 8;
        private final float yaw = p.getYRot(), side = p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        private final Set<UUID> struck = new HashSet<>();
        private float was = rend(0);
        Rend(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            pose(p, ArmPose.WW_REND, REND_AT + 14);
            stands(Piece.WW_REND, p.position(), Piece.WW_REND.ticks);
            show(p, Piece.WW_REND, p.position(), p.position().add(Vec3.directionFromRotation(0, yaw)), REND_REACH, p, side > 0 ? 1 : 0);
            sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_2.value(), .8F, .7F);
        }
        @Override protected boolean tick() {
            float now = rend(age);
            if (age >= 4) {
                Vec3 eye = p.position().add(0, 1.1, 0);
                for (LivingEntity t : StyleHits.foes(p, eye, REND_REACH + .5)) {
                    if (struck.contains(t.getUUID()) || Math.abs(t.getY() - p.getY()) > 3) continue;
                    Vec3 to = t.position().subtract(p.position());
                    // How far off the look they stand, toward the sword arm.
                    float bearing = side * Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - yaw);
                    boolean passed = to.horizontalDistance() < .9;
                    for (int turn = 0; turn < 2 && !passed; turn++) passed = bearing - 360 * turn <= was + 4 && bearing - 360 * turn >= now;
                    if (!passed || !StyleHits.exposed(p, eye, Casts.centre(t))) continue;
                    struck.add(t.getUUID());
                    strike(p, t, damage(p, DAMAGE), eye);
                    Casts.move(t, to.multiply(1, 0, 1).normalize().scale(.95).add(0, .32, 0));
                }
                if (age % 2 == 0) WorldwalkingNodes.split(p, eye, REND_REACH * .7);
            }
            was = now;
            if (age == 5) sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, .5F);
            if (age == REND_AT) {
                sound(p, p.position(), SoundEvents.GLASS_BREAK, 1.2F, .5F);
                shake(p, p.position(), 12, .28F, 7);
                List<Seams.Seam> all = Seams.of(p);
                WorldwalkingNodes.crossing(p, all);
                Set<UUID> cut = new HashSet<>();
                for (Seams.Seam s : all) Sheathe.slam(p, s, cut);
                strain(p, 1);
            }
            return age < REND_AT + 3 && drawn(p);
        }
    }

    /** Turn Aside: the pieces held across them. Blows stop on the steel, and what is shot at them goes in between the pieces and comes out of the seam they look at. */
    static final class Guard extends Casts.Cast {
        private final Seams.Seam seam;
        Guard(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            flag(p, GUARDING, true);
            pose(p, ArmPose.WW_GUARD, 30);
            seam = Seams.guard(p, 2400);
            sound(p, p.position(), SoundEvents.TRIDENT_HIT_GROUND, .8F, 1.5F);
        }
        @Override protected boolean tick() {
            if (age % 10 == 0) pose(p, ArmPose.WW_GUARD, 30);
            if (age < 6) return true;
            return Press.held(p, Move.EXILE.key) && hilt(p) && OverexertionService.drain(p, GUARD_DRAIN);
        }
        @Override protected void end() {
            Seams.shut(seam, false);
            flag(p, GUARDING, false);
            if (p.isAlive()) pose(p, ArmPose.WW_GUARD, 3);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void blow(LivingIncomingDamageEvent event) {
        if (DRAWN_NOW.isEmpty() || !(event.getEntity() instanceof ServerPlayer p) || !drawn(p) || !flagged(p, GUARDING) || event.isCanceled()) return;
        var source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.BYPASSES_SHIELD) && source.getEntity() == null) return;
        Vec3 from = source.getSourcePosition();
        if (from == null) return;
        Vec3 way = from.subtract(p.getEyePosition());
        if (way.multiply(1, 0, 1).normalize().dot(StyleHits.level(p)) < .25) return;
        event.setCanceled(true);
        Vec3 steel = guardAt(p.getEyePosition(), p.getLookAngle());
        show(p, Piece.WW_TURN, steel, steel.add(way.normalize()), 1, p, p.getRandom().nextInt(900));
        sound(p, steel, SoundEvents.TRIDENT_HIT, 1, 1.2F);
        sound(p, steel, SoundEvents.AMETHYST_CLUSTER_HIT, 1, .7F);
        if (source.getDirectEntity() instanceof LivingEntity near && Casts.foe(p, near) && near.distanceToSqr(p) < 25) Casts.move(near, StyleHits.level(p).scale(.55).add(0, .12, 0));
        StyleMotion.push(p, StyleHits.level(p).scale(-.16));
        if (event.getAmount() >= HARD_BLOW) strain(p, 1);
    }

    /** Waymark: the point driven into the ground and left standing there. Driven in beside one, it takes it up again. */
    private static final class Plant extends Casts.Cast {
        private final Vec3 at;
        Plant(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            at = StyleOps.ground(level, p.position().add(StyleHits.level(p).scale(.95)).add(0, .6, 0));
            pose(p, ArmPose.WW_PLANT, PLANT_AT + 12);
            stands(Piece.WW_PLANT, at, Piece.WW_PLANT.ticks);
            show(p, Piece.WW_PLANT, at, at.add(0, 1, 0), 1, p);
        }
        @Override protected boolean tick() {
            if (age < PLANT_AT) return true;
            sound(p, at, SoundEvents.TRIDENT_HIT_GROUND, 1.2F, .6F);
            sound(p, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, .6F);
            shake(p, at, 8, .18F, 5);
            Waymarks.plant(p, net.minecraft.core.BlockPos.containing(at.add(0, .1, 0)));
            for (LivingEntity t : StyleHits.foes(p, at, 2.2)) { strike(p, t, damage(p, 3), at); Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.5).add(0, .3, 0)); }
            return false;
        }
    }

    /** Worldcut, held: the places it can lead hang before them; let go, the blade comes down and there is a door to the one they looked at. */
    static final class Choose extends Casts.Cast {
        private final Pick pick;
        Choose(ServerPlayer p, List<Doors.Choice> choices) {
            super(p, NewPowers.WORLDWALKING);
            pick = new Pick(p, choices, true);
            pose(p, ArmPose.WW_CHOOSE, 30);
            sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .5F);
        }
        @Override protected boolean tick() {
            if (age % 10 == 0) pose(p, ArmPose.WW_CHOOSE, 30);
            pick.look(age);
            if (age < 4 || Press.held(p, Move.STEP.key) && age < 600) return hilt(p);
            if (!hilt(p)) return false;
            Casts.start(new Cut(p, pick.picked()));
            return false;
        }
        @Override protected void end() { pick.done(Casts.running(p, Cut.class) != null); }
    }

    /** The point raised to the sky and drawn straight down: a door. */
    private static final class Cut extends Casts.Cast {
        private final Doors.Choice to;
        private final Vec3 at, along = new Vec3(0, 1, 0);
        Cut(ServerPlayer p, Doors.Choice to) {
            super(p, NewPowers.WORLDWALKING);
            this.to = to;
            Vec3 ahead = p.position().add(StyleHits.level(p).scale(2.3));
            Vec3 clear = StyleHits.reach(p, p.getEyePosition(), StyleHits.level(p), 2.7);
            if (clear.distanceTo(p.getEyePosition()) < 2.6) ahead = p.position().add(StyleHits.level(p).scale(Math.max(1.1, clear.distanceTo(p.getEyePosition()) - .35)));
            Vec3 ground = StyleOps.ground(level, ahead.add(0, 1, 0));
            at = (Math.abs(ground.y - p.getY()) < 2.5 ? ground : ahead).add(0, DOOR_LENGTH * .47, 0);
            pose(p, ArmPose.WW_WORLDCUT, WORLDCUT_AT + 15);
            stands(Piece.WW_WORLDCUT, at, Piece.WW_WORLDCUT.ticks);
            show(p, Piece.WW_WORLDCUT, at, at.add(along), DOOR_LENGTH, p, to.colour());
            sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_3.value(), .7F, .5F);
        }
        @Override protected boolean tick() {
            if (age < WORLDCUT_AT) return true;
            WalkerData data = WalkerData.get(p.getServer());
            data.of(p.getUUID()).last = to.key();
            data.setDirty();
            boolean open = Doors.open(p, to, at, along, DOOR_LENGTH, DOOR_WIDTH, DOOR_TICKS);
            sound(p, at, SoundEvents.GLASS_BREAK, 1.6F, .4F);
            sound(p, at, SoundEvents.END_PORTAL_SPAWN, .25F, 1.6F);
            shake(p, at, 14, .3F, 8);
            for (LivingEntity t : StyleHits.foes(p, at, 1.8)) { strike(p, t, damage(p, 9), p.getEyePosition()); Casts.move(t, StyleHits.level(p).scale(.8).add(0, .25, 0)); }
            if (open) strain(p, to.cracks());
            return false;
        }
    }

    static void forget(ServerPlayer p) { drop(p); }
    static void clear() { DRAWN_NOW.clear(); }
}
