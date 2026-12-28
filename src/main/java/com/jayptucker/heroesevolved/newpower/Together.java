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
            "too_many_shadows", "drink_it_in", "not_there", "run_with_it", "borrowed_shadow", "find_the_lady", "mind_the_thorns", "too_tired_to_doubt", "ask_anybody",
            "express_line", "drawn_to_it", "glow_in_the_dark", "bring_it_here", "flying_seeds", "rust_belt",
            "in_every_window", "bone_dry", "full_sun", "long_shadows", "carried_away", "too_hot_to_handle",
            "right_through", "twice_as_hard", "years_go_by", "through_the_cracks", "evening_light");

    /** The two that never set anything off in each other: all they have is True Blue, which they both choose. */
    private static final java.util.Set<String> NEVER = java.util.Set.of("aurora", "sunborn");

    /** Whether two powers (by their resource names: a client asks this too) do something together: any two of the new world's but Aurora and Sunborn. */
    public static boolean meet(String a, String b) { return !a.equals(b) && NewPowers.is(a) && NewPowers.is(b) && !(NEVER.contains(a) && NEVER.contains(b)); }

    private Together() {}

    /** The nearest friend within {@code radius} of {@code at} who has {@code power}, never {@code p}, or null. */
    public static @Nullable ServerPlayer near(ServerPlayer p, ResourceLocation power, Vec3 at, double radius) {
        return p.serverLevel().players().stream().filter(f -> f != p && f.isAlive() && !f.isSpectator() && f.position().distanceToSqr(at) <= radius * radius && NewPowers.wields(f, power) && Allies.allied(p, f))
                .min(Comparator.comparingDouble(f -> f.position().distanceToSqr(at))).orElse(null);
    }

    /**
     * {@code a} and {@code b} have just done {@code id} between them: if they are on one side, both are told. Either may be
     * null, or they may be one player who has both powers: then there is nobody to tell about anybody.
     */
    public static void did(@Nullable ServerPlayer a, ResourceLocation power, @Nullable ServerPlayer b, ResourceLocation other, String id) {
        if (a == null || b == null || a == b || !Allies.allied(a, b)) return;
        found(a, power, id);
        found(b, other, id);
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
