package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * What the reactions between 2.0's own powers share: finding the other one, and telling the two of them what they have
 * just done the first time they do it. Each reaction lives with the power whose insides it uses most, and is called from
 * that power's own moves; nothing here looks for them. The list is in {@code docs/agents/new-powers.md}.
 */
public final class Together {
    /** Every one of them, for the tests and the console. */
    public static final List<String> ALL = List.of("wait_for_it", "hold_that_pose", "before_you_know_it", "stripped", "look_up", "growing_on_me", "tread_lightly", "pushing_up_daisies", "moth_eaten", "come_up_roses",
            "one_each", "pass_it_on", "hold_my_place", "fashionably_late", "on_three", "so_many_doors", "green_fingers", "spread_thin",
            "too_many_shadows", "drink_it_in", "not_there", "run_with_it", "borrowed_shadow", "find_the_lady", "mind_the_thorns", "too_tired_to_doubt", "ask_anybody");

    /** The five powers every two of which do something together, by their resource names: a client asks this too. */
    public static final List<String> POWERS = List.of("redshift", "heavyweight", "shade", "overgrowth", "entropy");

    /** The two that have something with every other one. */
    private static final java.util.Set<String> MEETS_ALL = java.util.Set.of("duplication", "mirage");

    /** Whether two powers do something together: any two of the five, and Duplication or Mirage with any other of the new world's. */
    public static boolean meet(String a, String b) {
        return !a.equals(b) && NewPowers.is(a) && NewPowers.is(b) && (POWERS.contains(a) && POWERS.contains(b) || java.util.stream.Stream.of(a, b).anyMatch(MEETS_ALL::contains));
    }

    private Together() {}

    /** The nearest friend within {@code radius} of {@code at} who has {@code power}, never {@code p}, or null. */
    public static @Nullable ServerPlayer near(ServerPlayer p, ResourceLocation power, Vec3 at, double radius) {
        return p.serverLevel().players().stream().filter(f -> f != p && f.isAlive() && !f.isSpectator() && f.position().distanceToSqr(at) <= radius * radius && NewPowers.wields(f, power) && Allies.allied(p, f))
                .min(Comparator.comparingDouble(f -> f.position().distanceToSqr(at))).orElse(null);
    }

    /** {@code who} had a hand in {@code id}: the first time ever, a line says what it is and what it does. */
    public static void found(ServerPlayer who, ResourceLocation power, String id) {
        String key = "together_" + id;
        var journey = who.getData(ModDataAttachments.POWER_JOURNEY);
        if (journey.uses(power.getPath(), key) > 0) return;
        who.setData(ModDataAttachments.POWER_JOURNEY, journey.withUses(power.getPath(), key, 1));
        String base = "together.heroesevolved." + id;
        who.sendSystemMessage(Component.translatable("together.heroesevolved.found", Component.translatable(base)).withStyle(ChatFormatting.GOLD));
        who.sendSystemMessage(Component.translatable(base + ".desc").withStyle(ChatFormatting.GRAY));
    }
}
