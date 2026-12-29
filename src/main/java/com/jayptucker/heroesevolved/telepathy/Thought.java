package com.jayptucker.heroesevolved.telepathy;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/**
 * One thought, out of a head. {@code about} is who it's about: while it's in the mind that thought of it, that's who they were thinking
 * of; once it has been taken, it's about whoever it was taken from, and that is the whole trick. {@code woes} is what came with somebody's
 * trouble.
 */
public record Thought(ThoughtKind kind, LivingEntity about, List<MobEffectInstance> woes) {
    public Thought(ThoughtKind kind, LivingEntity about) { this(kind, about, List.of()); }
    /** The same thought, about somebody else. */
    public Thought about(LivingEntity who) { return new Thought(kind, who, woes); }
    int aboutId() { return about == null ? -1 : about.getId(); }
}
