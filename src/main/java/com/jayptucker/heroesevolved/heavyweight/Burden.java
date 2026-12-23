package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/**
 * What a load does to the body under it: slower off the mark, lower off the ground, harder to move, and the stamina it
 * costs to stand there; and the two seconds after it has gone, when all of that turns round. Every change is an attribute
 * modifier that is never saved, so nothing is left on anyone.
 */
final class Burden {
    private static final class Feel {
        /** Ticks they have been walking: a loaded body takes a while to get going. */
        int going;
        int steps;
        double walked;
        Vec3 was = Vec3.ZERO;
        /** The last look at how heavy it feels, for the client's turning. */
        double felt;
    }
    private static final Map<UUID, Feel> FEELS = new HashMap<>();
    private Burden() {}

    /** The weight that slows: none during One More, half with a friend on the other end, none once they are used to it, twice in soft ground. */
    static double slows(ServerPlayer p) {
        if (Weights.WEIGHTS.surging(p)) return 0;
        double w = Load.lifted(p);
        if (w <= 0) return 0;
        if (HeavyweightNodes.helped(p)) w /= 2;
        if (has(p, "used_to_it") && Load.steady(p) >= HeavyweightNodes.USED) return 0;
        return soft(p) ? w * 2 : w;
    }
    static boolean soft(ServerPlayer p) {
        if (has(p, "keep_coming")) return false;
        BlockPos at = BlockPos.containing(p.position().add(0, -.05, 0));
        return p.onGround() && (p.level().getBlockState(at).is(Weighing.SOFT) || p.getInBlockState().is(Weighing.SOFT));
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (NewPowers.wields(p, NewPowers.HEAVYWEIGHT)) tick(p);
        for (UUID id : java.util.List.copyOf(FEELS.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) continue;
            if (!NewPowers.wields(p, NewPowers.HEAVYWEIGHT)) forget(p);
        }
    }

    static void tick(ServerPlayer p) {
        Feel f = FEELS.computeIfAbsent(p.getUUID(), id -> new Feel());
        double w = slows(p);
        int lifted = Load.lifted(p);
        boolean light = Load.light(p), surge = Weights.WEIGHTS.surging(p), buckled = Weights.WEIGHTS.spent(p);
        Vec3 step = p.position().subtract(f.was);
        f.was = p.position();
        double went = step.horizontalDistance();
        boolean moving = went > .03 && went < 2;
        f.going = moving ? Math.min(40, f.going + 1) : Math.max(0, f.going - 3);
        // Off the mark: the first steps under a load are the slowest.
        double start = w <= 0 ? 0 : .32 * Math.min(1, w / 4) * Math.max(0, 1 - f.going / (w * START));
        double walk = buckled ? -1 : light ? LIGHT_SPEED : surge ? .15 : -Math.min(.72, w * WALK + start);
        double house = WholeHouse.slows(p);
        if (house != 0) walk = house;
        set(p, Attributes.MOVEMENT_SPEED, "heavy_walk", walk, Operation.ADD_MULTIPLIED_TOTAL);
        set(p, Attributes.JUMP_STRENGTH, "heavy_jump", buckled || house != 0 ? -1 : light ? LIGHT_JUMP : -Math.min(.6, w * JUMP / 2), Operation.ADD_MULTIPLIED_TOTAL);
        set(p, Attributes.KNOCKBACK_RESISTANCE, "heavy_root", surge || buckled || HeavyweightNodes.bearing(p) ? 1 : Math.min(1, Load.weight(p) / (double) ROOTED), Operation.ADD_VALUE);
        set(p, Attributes.STEP_HEIGHT, "heavy_step", has(p, "step_up") ? .5 : 0, Operation.ADD_VALUE);
        boolean coming = has(p, "keep_coming") && lifted > 0;
        boolean wet = p.isInWater() && Load.weight(p) >= 2;
        set(p, Attributes.GRAVITY, "heavy_sink", wet ? .42 : 0, Operation.ADD_VALUE);
        set(p, Attributes.WATER_MOVEMENT_EFFICIENCY, "heavy_wade", wet || coming ? 1 : 0, Operation.ADD_VALUE);
        set(p, Attributes.MOVEMENT_EFFICIENCY, "heavy_wade", coming ? 1 : 0, Operation.ADD_VALUE);
        if (wet && p.isUnderWater() && p.onGround()) Techniques.find(p, NewPowers.HEAVYWEIGHT, "sea_floor");
        if (coming) { p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN); HeavyweightNodes.tear(p); }
        flag(p, SOFT, w > 0 && soft(p));
        flag(p, STEADY, lifted > 0 && has(p, "used_to_it") && Load.steady(p) >= HeavyweightNodes.USED);

        // One stamina a second for each weight past the first; One More doesn't feel it.
        if (lifted > 1 && !surge) OverexertionService.drain(p, (HeavyweightNodes.helped(p) ? .5 : 1) * (lifted - 1) / 20.0);

        // Each foot is put down, not dropped: the load is heard in it.
        if (lifted > 0 && p.onGround()) {
            f.walked += went;
            double stride = 1.7 + (p.isSprinting() ? .5 : 0);
            if (f.walked > stride) {
                f.walked = 0; f.steps++;
                if (lifted >= 2) sound(p, p.position(), cue(PowerCue.STRIKE), .35F + .06F * Math.min(8, lifted), 1.05F - .03F * Math.min(8, lifted));
                HeavyweightNodes.stepped(p, lifted);
                com.jayptucker.heroesevolved.entropy.TreadLightly.step(p, lifted);
            }
        }
        carry(p);
    }

    /** Stands under what they hold, whenever no move of theirs is playing: asked again before it runs out. */
    static void carry(ServerPlayer p) {
        ArmPose want = stance(p);
        var now = ArmPosePayload.gesture(p);
        if (want == null) return;
        if (now == null || now.pose() == want && now.age() >= 30 || carries(now.pose()) && now.pose() != want) ArmPosePayload.show(p, want, 40);
    }
    static ArmPose stance(ServerPlayer p) {
        boolean one = false, both = false, over = false;
        for (Load.Held h : Load.of(p)) {
            int seat = h.heft.seat();
            if (seat == OVER) over = true;
            else if (seat == OFF || seat == MAIN) { both |= one; one = true; }
        }
        return over ? ArmPose.HEAVY_CARRY_OVER : both ? ArmPose.HEAVY_CARRY_BOTH : one ? ArmPose.HEAVY_CARRY_ONE : null;
    }
    static boolean carries(ArmPose pose) { return pose == ArmPose.HEAVY_CARRY_ONE || pose == ArmPose.HEAVY_CARRY_BOTH || pose == ArmPose.HEAVY_CARRY_OVER; }

    /** What is held changed: nobody goes on standing under what they have let go of. */
    static void refresh(ServerPlayer p) {
        ArmPose want = stance(p);
        var now = ArmPosePayload.gesture(p);
        if (now != null && carries(now.pose()) && want != now.pose()) { if (want == null) ArmPosePayload.clear(p); else ArmPosePayload.show(p, want, 40); }
    }

    private static void set(ServerPlayer p, Holder<Attribute> attribute, String name, double amount, Operation how) {
        AttributeInstance at = p.getAttribute(attribute);
        if (at == null) return;
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, name);
        AttributeModifier was = at.getModifier(id);
        if (Math.abs(amount) < 1e-4) { if (was != null) at.removeModifier(id); return; }
        if (was != null && Math.abs(was.amount() - amount) < .004) return;
        at.addOrUpdateTransientModifier(new AttributeModifier(id, amount, how));
    }
    static void forget(ServerPlayer p) {
        FEELS.remove(p.getUUID());
        set(p, Attributes.MOVEMENT_SPEED, "heavy_walk", 0, Operation.ADD_VALUE); set(p, Attributes.JUMP_STRENGTH, "heavy_jump", 0, Operation.ADD_VALUE);
        set(p, Attributes.KNOCKBACK_RESISTANCE, "heavy_root", 0, Operation.ADD_VALUE); set(p, Attributes.STEP_HEIGHT, "heavy_step", 0, Operation.ADD_VALUE);
        set(p, Attributes.GRAVITY, "heavy_sink", 0, Operation.ADD_VALUE); set(p, Attributes.WATER_MOVEMENT_EFFICIENCY, "heavy_wade", 0, Operation.ADD_VALUE);
        set(p, Attributes.MOVEMENT_EFFICIENCY, "heavy_wade", 0, Operation.ADD_VALUE);
    }
    static void clear() { FEELS.clear(); }
}
