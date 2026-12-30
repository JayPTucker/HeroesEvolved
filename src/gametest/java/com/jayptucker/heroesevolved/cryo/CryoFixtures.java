package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Things to put in the ice, and what each of Cryokinesis's moves wants to find before it can be pressed. */
public final class CryoFixtures {
    private CryoFixtures() {}

    static final String BLAST = CryoMoves.Move.BLAST.key, SCULPT = CryoMoves.Move.SCULPT.key, RIDE = CryoMoves.Move.RIDE.key, PRISON = CryoMoves.Move.PRISON.key, WHITEOUT = CryoMoves.Move.WHITEOUT.key;

    static NewHero hero(GameTestHelper h, int level, String... nodes) { return hero(h, level, false, nodes); }
    static NewHero hero(GameTestHelper h, int level, boolean real, String... nodes) { return new NewHero(h, ModAbilities.CRYOKINESIS_ID, level, real, nodes); }
    static void hold(NewHero hero, String key) {
        hero.ready();
        AbilityUseResult result = hero.press(key);
        hero.ok(result == AbilityUseResult.SUCCESS, key + " was refused (" + result + "): " + hero.told);
    }
    static void tap(NewHero hero, String key) { hold(hero, key); hero.release(key); }
    static void near(NewHero hero, double is, double should, String what) { hero.ok(Math.abs(is - should) < .06 * should + .05, what + ": " + is + ", not " + should); }
    static Vec3 middle(LivingEntity t) { return t.getBoundingBox().getCenter(); }
    /** A blow of {@code foe}'s, taken out of the air and turned to face {@code to}. */
    static Still blow(NewHero hero, LivingEntity foe, float worth, Vec3 to) {
        Still s = Stills.blow(hero.p, hero.p, foe, worth);
        hero.ok(s != null, "Fixture: the blow is caught");
        Stills.turn(s, to.subtract(s.middle()));
        return s;
    }

    /** One of the tree's, as its key would. */
    public static boolean node(ServerPlayer p, String id, boolean self) { return CryoNodes.canUse(p, id) && CryoNodes.activate(p, id, 5, self); }
    /** Crystal Lance, thrown; and whether one is still on its way. */
    public static boolean lance(ServerPlayer p) { return CryoNodes.activate(p, CryoNodes.LANCE, 5, false); }
    public static boolean flying(ServerPlayer p) { return com.jayptucker.heroesevolved.newpower.Casts.running(p, CryoMoves.Chill.class) != null; }

    /** For the sweep over every move of every new power: {@code move} can be pressed. */
    public static void stage(NewHero hero, LivingEntity foe, String move, Press how) {
        ServerPlayer p = hero.p;
        if (move.equals(PRISON) && how != Press.DODGE || move.equals(WHITEOUT) && how == Press.SNEAK) {
            var arrow = hero.arrow(foe, new Vec3(0, 1.3, 2), new Vec3(0, 0, -.6));
            hero.ok(Stills.thing(p, arrow) != null, "Fixture: an arrow in the ice");
            hero.look(middle(foe));
        }
        // A careful breath is for one thing, wherever it is going.
        if (move.equals(BLAST) && how == Press.SNEAK) hero.arrow(foe, new Vec3(0, 1.4, 3), new Vec3(0, 0, -.02));
        if (move.equals(RIDE) && how == Press.SNEAK) p.setKnownMovement(new Vec3(0, 0, .3));
        if (move.equals(RIDE) && how == Press.AIR) for (int y = 0; y < 5; y++) for (int z = -1; z < 6; z++) hero.h.getLevel().setBlockAndUpdate(p.blockPosition().offset(-1, y, z), Blocks.STONE.defaultBlockState());
    }
}
