package com.jayptucker.heroesevolved.newpower;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Whatever a move takes off something ({@link Lent}) comes back to it, also when the world was saved in the middle. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class LentGameTests {
    /** The same creature as the world file would give it back. */
    private static Mob saved(GameTestHelper h, Entity from) {
        CompoundTag tag = new CompoundTag();
        from.saveWithoutId(tag);
        Entity again = from.getType().create(h.getLevel());
        again.load(tag);
        NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(again, h.getLevel(), true));
        return (Mob) again;
    }

    @GameTest(template = "rewind_empty")
    public static void whatAMoveTookComesBackWithTheWorld(GameTestHelper h) {
        Mob cow = h.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 2, 2));
        cow.setNoAi(false);
        for (Lent what : Lent.values()) what.take(cow);
        h.assertTrue(cow.isNoGravity() && cow.isSilent() && cow.isNoAi(), "All three are taken");
        Mob again = saved(h, cow);
        h.assertTrue(!again.isNoGravity() && !again.isSilent() && !again.isNoAi(), "Loaded again it has its weight, its voice and its will");
        Lent.VOICE.back(cow);
        h.assertTrue(!cow.isSilent() && cow.isNoGravity() && cow.isNoAi(), "One given back leaves the others");
        h.succeed();
    }

    @GameTest(template = "rewind_empty")
    public static void whatItNeverHadIsntGivenToIt(GameTestHelper h) {
        Mob statue = h.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 2, 2));
        statue.setNoGravity(true); statue.setNoAi(true); statue.setSilent(false);
        for (Lent what : Lent.values()) what.take(statue);
        for (Lent what : Lent.values()) what.back(statue);
        h.assertTrue(statue.isNoGravity() && statue.isNoAi() && !statue.isSilent(), "A mob a map maker had pinned there stays pinned");
        Lent.VOICE.take(statue);
        Mob again = saved(h, statue);
        h.assertTrue(again.isNoGravity() && again.isNoAi() && !again.isSilent(), "And after loading too");
        h.succeed();
    }

    /** Lifted while something else had its will and its weight: it was put down without either, for good. */
    @GameTest(template = "rewind_empty")
    public static void liftedWhileAnotherMoveHadItItIsPutDownWhole(GameTestHelper h) {
        NewHero hero = new NewHero(h, com.jayptucker.heroesevolved.ability.registry.ModAbilities.FLIGHT_ID, 20, true);
        Mob foe = hero.foe(0, 1.5, false);
        foe.setNoAi(false);
        Lent.WILL.take(foe); Lent.WEIGHT.take(foe);
        h.assertTrue(com.jayptucker.heroesevolved.entity.EntityCarryService.pickUp(hero.p, foe), "They have it in their arms");
        Lent.WILL.back(foe); Lent.WEIGHT.back(foe);
        com.jayptucker.heroesevolved.entity.EntityCarryService.release(hero.p);
        h.assertTrue(!foe.isNoAi() && !foe.isNoGravity() && !foe.isInvulnerable(), "Down again, it has its will and its weight");
        // The other way about: put down first, and the move lets go of it after.
        Lent.WILL.take(foe);
        h.assertTrue(com.jayptucker.heroesevolved.entity.EntityCarryService.pickUp(hero.p, foe), "And again");
        com.jayptucker.heroesevolved.entity.EntityCarryService.release(hero.p);
        Lent.WILL.back(foe);
        h.assertFalse(foe.isNoAi(), "It has its will, whichever ends first");
        hero.clean();
        h.succeed();
    }

    /** Somebody hanging in the air for a move of their own, picked up by a flyer: the carry wrote them down as weightless, and gave them that back for good. */
    @GameTest(template = "rewind_empty", batch = "lent.hover")
    public static void whoeverIsCarriedOutOfAHoverHasTheirWeightAfter(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.AURORA, 10, true), other = new NewHero(h, NewPowers.SUNBORN, 10, true);
        try {
            other.p.setPos(hero.p.position().add(0, 0, 2));
            hero.ally(other);
            com.jayptucker.heroesevolved.combat.PowerCombos.hover(other.p, true);
            h.assertTrue(other.p.isNoGravity(), "Hanging in the air");
            Lent.WEIGHT.take(other.p); Lent.WEIGHT.back(other.p);
            h.assertTrue(other.p.isNoGravity(), "Somebody else's hold on them came and went, and they hang there still");
            h.assertTrue(com.jayptucker.heroesevolved.entity.EntityCarryService.pickUp(hero.p, other.p), "Picked up out of it");
            com.jayptucker.heroesevolved.combat.PowerCombos.hover(other.p, false);
            com.jayptucker.heroesevolved.entity.EntityCarryService.tick(hero.p);
            h.assertTrue(other.p.isNoGravity(), "The move is over, and they are still being carried");
            com.jayptucker.heroesevolved.entity.EntityCarryService.release(hero.p);
            h.assertTrue(!other.p.isNoGravity(), "Let go, they weigh what they did");
            h.succeed();
        } finally { com.jayptucker.heroesevolved.entity.EntityCarryService.release(hero.p); other.clean(); hero.clean(); }
    }
}
