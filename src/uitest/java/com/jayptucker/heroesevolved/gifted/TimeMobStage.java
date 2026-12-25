package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Gives a preview's foe Space-Time and has it use one of its moves, for the {@code n} scenes of Space-Time's own preview. */
public final class TimeMobStage {
    private TimeMobStage() {}
    public static void gift(Mob mob, LivingEntity at) {
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        mob.getPersistentData().putBoolean(GiftedMobs.TOUCHED, true);
        GiftedMobs.bestow(mob, ModAbilities.TIME_MANIPULATION_ID, Rarity.RARE, true, Gift.Origin.WILD, null, null);
        mob.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at.getEyePosition());
    }
    public static void use(Mob mob, String move, LivingEntity target) { GiftedMobs.of(mob).start(MobMoves.byId(move), target); }
}
