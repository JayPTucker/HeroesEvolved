package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * One thing somebody was seen to do: who, which move of which power (or what sort of creature's: {@link Seen}), how it was pressed, how their
 * body went, where they were looking, and when. Written once, where every move is made ({@link Glimpses}); everything a mimic does off
 * what they've just seen only reads it.
 */
public final class Glimpse {
    private static int next;
    /** Which one it is, for the drawing (its outline's kept under this). */
    public final int id = next = next % 0x3FFFFF + 1;
    public final Entity who;
    /** The power and its move, or null for a creature's own. */
    public final ResourceLocation power;
    public final AbilityAction action;
    public final Seen seen;
    /** The versions of that power's moves they'd chosen. */
    final List<String> ways;
    public final Press press;
    final ArmPose pose;
    final Vec3 at, aim;
    public final long tick;
    /** 1, or a third of a boss's. */
    final double strength;
    /** Whether it was itself done off a glimpse: nobody's overcharge copies those, or two mimics would never stop. */
    final boolean copied;
    /** How long they held it, once they've let go. */
    int held;
    boolean holding = true;

    Glimpse(Entity who, ResourceLocation power, AbilityAction action, List<String> ways, Press press, ArmPose pose, double strength, boolean copied) {
        this(who, power, action, null, ways, press, pose, strength, copied);
    }
    Glimpse(Entity who, Seen seen, double strength) { this(who, null, null, seen, List.of(), Press.TAP, null, strength, false); holding = false; }
    private Glimpse(Entity who, ResourceLocation power, AbilityAction action, Seen seen, List<String> ways, Press press, ArmPose pose, double strength, boolean copied) {
        this.who = who; this.power = power; this.action = action; this.seen = seen; this.ways = ways; this.press = press; this.pose = pose; this.strength = strength; this.copied = copied;
        at = who.position(); aim = who.getLookAngle(); tick = who.level().getServer() == null ? 0 : who.level().getServer().overworld().getGameTime();
    }

    /** The same move has the same key, whoever does it. */
    public String key() { return seen != null ? seen.key() : action.definition().id().getPath(); }
    public Component name() { return seen != null ? seen.title() : Component.translatable(action.definition().displayNameKey()); }
    public int age() { return who.level().getServer() == null ? 0 : (int) (who.level().getServer().overworld().getGameTime() - tick); }
    int heldFor() { return holding ? age() : held; }
    LivingEntity body() { return who instanceof LivingEntity l ? l : null; }
}
