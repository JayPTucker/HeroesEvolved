package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/** The admin console's Telepathy row: who's thinking something they were given, Everyone at Once, and every mind given back. */
public final class TelepathyAdmin {
    public static final String[] STARTS = {"Selected: Everyone at Once (their overcharge)", "Selected: they've read every mind within 24 blocks", "Selected: as many thoughts as they've room for",
            "Selected: every foe within 12 blocks goes blank"};
    private TelepathyAdmin() {}
    private static int[] out() {
        int blank = 0, given = 0;
        for (Minds.Mind m : Minds.all()) { if (m.thinks(Minds.now(m.body))) given++; else if (m.blank(Minds.now(m.body))) blank++; }
        return new int[]{blank, given};
    }
    public static boolean active() { int[] n = out(); return n[0] + n[1] > 0; }
    public static String status() {
        int[] n = out();
        return n[0] + n[1] == 0 ? "Everybody's thinking their own thoughts." : n[0] + " blank, " + n[1] + " thinking somebody else's thought.";
    }
    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.TELEPATHY_ID)) return name + " hasn't got Telepathy: give it to them first.";
        return switch (variant) {
            case 0 -> Thoughts.THOUGHTS.surge(target, true) ? name + " can hear everybody, for 8 seconds. Then they can't stop." : name + " already can, or is still paying for it.";
            case 1 -> {
                List<LivingEntity> near = TelepathyMoves.round(target, target.position(), 24);
                for (LivingEntity t : near) Reads.read(target, t, Reads.READ);
                yield name + " has read " + near.size() + (near.size() == 1 ? " mind." : " minds.");
            }
            case 2 -> {
                ThoughtKind[] some = {ThoughtKind.GET_THEM, ThoughtKind.RUN, ThoughtKind.HUNGRY, ThoughtKind.WAIT_HERE};
                for (int i = 0; i < 8 && !Thoughts.full(target); i++) Thoughts.add(target, new Thought(some[i % some.length], null), false);
                yield name + " has " + Thoughts.count(target) + " going round their head.";
            }
            default -> {
                int n = 0;
                for (LivingEntity t : TelepathyMoves.foes(target, target.position(), 12)) if (Minds.empty(target, t, Minds.EMPTY, 0)) n++;
                yield n + (n == 1 ? " mind's" : " minds have") + " gone blank.";
            }
        };
    }
    public static String reset() { int n = Minds.reset(); return "Gave " + n + (n == 1 ? " mind" : " minds") + " back."; }
}
