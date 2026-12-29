package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.monster.Pillager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Whatever its owner can start, a mimic who's only seen it can start: every power's five, standing, in the air, at a run and crouched. A
 * move the owner can't start in the same place (it needs something that isn't here) isn't asked of them.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CopyThatSweepGameTests {
    private static final int GOES_ON = 5;
    private record Move(ResourceLocation power, AbilitySlot slot, Press how) { @Override public String toString() { return power.getPath() + " " + slot + " " + how; } }

    private static void stands(NewHero who, Press how) {
        who.p.setPos(who.at(5, how == Press.AIR ? 5 : 2, 2));
        who.p.setOnGround(how != Press.AIR);
        who.p.setSprinting(how == Press.SPRINT);
        who.p.setShiftKeyDown(how == Press.SNEAK);
    }
    private static AbilityAction action(Move m) { return AbilityRegistry.ABILITIES.get(m.power).actions().get(m.slot); }
    /** Nothing anybody has built or frozen gets in the next one's way. */
    private static void tidy(GameTestHelper h) {
        for (BlockPos at : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 2, 0)), h.absolutePos(new BlockPos(10, 9, 10)))) if (!h.getLevel().getBlockState(at).isAir()) h.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), 2);
    }

    /** Two at once, each with half of the powers, so that neither takes long. */
    @GameTest(template = "rewind_empty", batch = "mimic_sweep_a", timeoutTicks = 12000)
    public static void whateverItsOwnerCanDoTheyCanDoOffAGlimpseA(GameTestHelper h) { sweep(h, 0); }
    @GameTest(template = "rewind_empty", batch = "mimic_sweep_b", timeoutTicks = 12000)
    public static void whateverItsOwnerCanDoTheyCanDoOffAGlimpseB(GameTestHelper h) { sweep(h, 1); }

    private static void sweep(GameTestHelper h, int half) {
        List<Move> all = new ArrayList<>();
        int n = 0;
        for (var e : AbilityRegistry.ABILITIES.entrySet().stream().sorted(Comparator.comparing(e -> e.getKey().location().getPath())).toList()) {
            ResourceLocation power = e.getKey().location();
            if (power.equals(ModAbilities.MIMICRY_ID) || power.equals(ModAbilities.TIME_MANIPULATION_ID) || n++ % 2 != half) continue;
            for (AbilitySlot slot : AbilitySlot.values()) if (e.getValue().actions().get(slot) != null)
                for (Press how : new Press[]{Press.TAP, Press.AIR, Press.SPRINT, Press.SNEAK}) all.add(new Move(power, slot, how));
        }
        List<String> gaps = new ArrayList<>();
        int[] at = {0, 0, 0, 0};
        NewHero[] live = new NewHero[1];
        h.onEachTick(() -> {
            if (at[0] >= all.size()) {
                if (at[2]++ > 0) return;
                System.out.println("[sweep] " + at[3] + " of " + all.size() + " started for their owners");
                if (at[3] < all.size() / 2) h.fail("Only " + at[3] + " of " + all.size() + " even started for their owners");
                if (gaps.isEmpty()) h.succeed(); else h.fail(gaps.size() + " that a mimic can't copy:\n  " + String.join("\n  ", gaps));
                return;
            }
            Move move = all.get(at[0]);
            int tick = at[1]++;
            if (tick % GOES_ON != 0) return;
            if (live[0] != null) { live[0].clean(); live[0] = null; tidy(h); }
            try {
                if (tick == 0) {
                    NewHero owner = live[0] = new NewHero(h, move.power, 15);
                    Pillager foe = owner.foe(0, 4, true);
                    stands(owner, move.how);
                    owner.look(Casts.centre(foe));
                    if (owner.press(action(move).definition().id().getPath()) != AbilityUseResult.SUCCESS) { at[0]++; at[1] = 0; }
                } else if (tick == GOES_ON) {
                    at[3]++;
                    NewHero m = live[0] = new NewHero(h, ModAbilities.MIMICRY_ID, 15);
                    Pillager foe = m.foe(0, 4, true);
                    stands(m, move.how);
                    m.look(Casts.centre(foe));
                    NewHero who = new NewHero(h, move.power, 15);
                    Glimpse seen = new Glimpse(who.p, move.power, action(move), List.of(), move.how, null, 1, false);
                    Glimpses.gives(m.p, seen, 1);
                    who.clean();
                    m.p.setShiftKeyDown(false);
                    AbilityUseResult did = m.press("mimicry_copy_that");
                    if (did != AbilityUseResult.SUCCESS || !m.p.isAlive()) gaps.add(move + ": " + did + ", told: " + m.told);
                } else { at[0]++; at[1] = 0; }
            } catch (RuntimeException | AssertionError broken) { gaps.add(move + ": " + broken); at[0]++; at[1] = 0; }
        });
    }
}
