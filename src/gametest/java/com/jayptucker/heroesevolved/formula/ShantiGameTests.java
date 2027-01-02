package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;


@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ShantiGameTests {
    /** A survival player who owns {@code power}, awake, at Power Level {@code level}. */
    private static ServerPlayer hero(GameTestHelper h, String name, ResourceLocation power, int level) {
        ServerPlayer p = FormulaGameTests.player(h, name);
        p.setGameMode(GameType.SURVIVAL);
        h.assertTrue(PowerOwnershipSavedData.get(h.getLevel().getServer()).claim(power, p.getUUID()), "The test power is free");
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setPowerLevel(p, level);
        return p;
    }

    private static int stageEffect(ServerPlayer p) {
        var effect = p.getEffect(ModItems.SHANTI);
        return effect == null ? -1 : effect.getAmplifier();
    }

    @GameTest(template = "rewind_empty", batch = "formula.shanti")
    public static void theStrainSickensAPowerAndTheCureGivesEverythingBack(GameTestHelper h) {
        ServerPlayer p = hero(h, "shanti-cured", ModAbilities.VIBE_ID, 6);
        try {
            int full = PlayerEnergyService.getMaximumEnergy(p);
            double recovery = PlayerEnergyService.regenerationPerSecond(p);
            h.assertTrue(ShantiService.infect(p, null), "A survival player catches it");
            h.assertTrue(ShantiService.stage(p) == ShantiService.Stage.FEVER && stageEffect(p) == 0, "It starts as a fever");
            h.assertTrue(Math.abs(PlayerEnergyService.regenerationPerSecond(p) - recovery * ShantiService.FEVER_RECOVERY) < 1e-6,
                    "A fever slows recovery");
            h.assertTrue(!ShantiService.infect(p, null), "It can't be caught twice");

            ShantiService.advance(p, ShantiService.strainTicks());
            h.assertTrue(ShantiService.stage(p) == ShantiService.Stage.STRAIN && stageEffect(p) == 1, "Then it reaches the eyes");
            int strained = PlayerEnergyService.getMaximumEnergy(p);
            h.assertTrue(strained < full && Math.abs(strained - full * ShantiService.STRAIN_MAXIMUM) <= 1,
                    "Strain shrinks the bar: " + strained + " of " + full);
            h.assertTrue(!Dampening.dampened(p), "The power still answers while strained");

            ShantiService.advance(p, ShantiService.silenceTicks() - ShantiService.strainTicks());
            h.assertTrue(ShantiService.stage(p) == ShantiService.Stage.SILENCED && ShantiService.silenced(p), "Then it silences the power");
            h.assertTrue(Dampening.dampened(p) && !PowerRules.canAct(p), "A silenced power is dampened: every key goes quiet");

            p.removeAllEffects();
            h.assertTrue(!ShantiService.silenced(p), "Milk or a cleared effect lifts it for a moment...");
            ShantiService.advance(p, ShantiService.CHECK_EVERY);
            h.assertTrue(ShantiService.silenced(p), "...but the blood still holds it, and the effect comes back");

            h.assertTrue(ShantiService.cure(p), "The cure takes");
            h.assertTrue(!ShantiService.infected(p) && p.getEffect(ModItems.SHANTI) == null && !Dampening.dampened(p),
                    "The strain is gone and the power answers again");
            h.assertTrue(PlayerAbilityService.getData(p).assignedPower().map(e -> e.getKey().equals(ModAbilities.VIBE_ID) && e.getValue().isUnlocked()).orElse(false)
                            && PlayerProgressionService.getPowerLevel(p) == 6 && PlayerEnergyService.getMaximumEnergy(p) == full,
                    "Cured before the end, the power, its Power Level and the bar come back as they were");
            h.assertTrue(ShantiService.immune(p) && !ShantiService.infect(p, null), "The cure keeps it off for a while");
            h.succeed();
        } finally {
            ShantiService.cure(p);
            PowerOwnershipTestSupport.release(p);
        }
    }

    @GameTest(template = "rewind_empty", batch = "formula.shanti")
    public static void leftUntreatedItTakesThePowerForGoodAndFreesIt(GameTestHelper h) {
        ServerPlayer p = hero(h, "shanti-lost", ModAbilities.SHAPESHIFTING_ID, 8);
        var ownership = PowerOwnershipSavedData.get(h.getLevel().getServer());
        try {
            p.setData(ModDataAttachments.POWER_JOURNEY, p.getData(ModDataAttachments.POWER_JOURNEY).evolve("shapeshifting"));
            ShantiService.infect(p, null);
            ShantiService.advance(p, ShantiService.lossTicks() - 1);
            h.assertTrue(ShantiService.stage(p) == ShantiService.Stage.SILENCED, "Just before the end it is still only silenced");
            ShantiService.advance(p, 1);
            h.assertTrue(PlayerAbilityService.getData(p).assignedPower().isEmpty(), "Then the power is gone");
            h.assertTrue(ownership.owner(ModAbilities.SHAPESHIFTING_ID).isEmpty(), "It is freed for someone else");
            h.assertTrue(PlayerProgressionService.getPowerLevel(p) == 1 && !p.getData(ModDataAttachments.POWER_JOURNEY).isEvolved("shapeshifting"),
                    "Its Power Level and Evolution are gone with it");
            h.assertTrue(!ShantiService.infected(p) && p.getEffect(ModItems.SHANTI) == null && !Dampening.dampened(p),
                    "The strain leaves with the power");

            ServerPlayer other = FormulaGameTests.player(h, "shanti-next");
            h.assertTrue(ownership.claim(ModAbilities.SHAPESHIFTING_ID, other.getUUID()), "Someone else can have it now");
            PowerOwnershipTestSupport.release(other);
            h.succeed();
        } finally {
            ShantiService.cure(p);
            PowerOwnershipTestSupport.release(p);
        }
    }

    @GameTest(template = "rewind_empty", batch = "formula.shanti")
    public static void itSpreadsToThoseNearAndPassesFromTheUngifted(GameTestHelper h) {
        double chance = COMMON.shantiSpreadChance.get();
        ServerPlayer sick = FormulaGameTests.player(h, "shanti-sick"), far = FormulaGameTests.player(h, "shanti-far");
        sick.setGameMode(GameType.SURVIVAL);
        far.setGameMode(GameType.SURVIVAL);
        far.setPos(sick.position().add(12, 0, 0));
        Villager near = FormulaGameTests.mob(h, EntityType.VILLAGER, 0);
        near.moveTo(sick.position().add(1.5, 0, 0));
        Villager healer = FormulaGameTests.mob(h, EntityType.VILLAGER, 0);
        healer.moveTo(sick.position().add(0, 0, 1.5));
        try {
            COMMON.shantiSpreadChance.set(1.0);
            GiftedMobs.bestow(healer, ModAbilities.REGENERATION_ID, Rarity.RARE, false, Gift.Origin.GUARDIAN, null, null);
            h.assertTrue(ShantiService.infect(sick, null) && ShantiService.stage(sick) == ShantiService.Stage.CARRIER,
                    "A body with no power only carries it");
            h.assertTrue(ShantiService.spread(sick) == 2 && ShantiService.infected(near) && ShantiService.infected(healer) && !ShantiService.infected(far),
                    "It passes to those within reach, not to someone across the room");
            h.assertTrue(ShantiService.stage(healer) == ShantiService.Stage.FEVER, "A gifted villager's gift is at risk");

            ShantiService.advance(healer, 200);
            h.assertTrue(ShantiService.state(healer).ticks() == 100, "A regenerating body fights it: half speed");

            ShantiService.advance(near, ShantiService.carrierTicks());
            h.assertTrue(!ShantiService.infected(near) && near.getEffect(ModItems.SHANTI) == null, "A carrier clears it on its own in time");

            ShantiService.worsen(healer);
            ShantiService.worsen(healer);
            h.assertTrue(ShantiService.silenced(healer) && Dampening.dampened(healer), "A silenced gift is dampened too");
            ShantiService.worsen(healer);
            h.assertTrue(!GiftedMobs.isGifted(healer) && GiftedMobs.powerOf(healer) == null && !ShantiService.infected(healer),
                    "Untreated, the villager's gift burns out");
            h.succeed();
        } finally {
            COMMON.shantiSpreadChance.set(chance);
            // Fake players are never removed: cure them, or they would carry it on round this spot for later tests.
            for (var body : java.util.List.of(sick, far, near, healer)) ShantiService.cure(body);
        }
    }

    @GameTest(template = "rewind_empty", batch = "formula.shanti")
    public static void aVialIsBrewedAndThrownAndTheCureIsGiven(GameTestHelper h) {
        h.assertTrue(SynthesisStationBlockEntity.result(new ItemStack(ModItems.UNSTABLE_COMPOUND.get()), new ItemStack(Items.FERMENTED_SPIDER_EYE))
                .is(ModItems.SHANTI_STRAIN.get()), "Unstable Compound and a Fermented Spider Eye brew the strain");
        h.assertTrue(SynthesisStationBlockEntity.result(new ItemStack(ModItems.BUFFERED_SALINE.get()), new ItemStack(ModItems.ISOLATED_CATALYST.get()))
                .is(ModItems.SHANTI_CURE.get()), "Regenerating blood in saline brews the cure");

        ServerPlayer thrower = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "shanti-thrower")) {
            @Override public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) { return false; }
        };
        ServerPlayer friend = FormulaGameTests.player(h, "shanti-friend"), builder = FormulaGameTests.player(h, "shanti-creative");
        friend.setGameMode(GameType.SURVIVAL);
        builder.setGameMode(GameType.CREATIVE);
        Villager villager = FormulaGameTests.mob(h, EntityType.VILLAGER, 0);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3)));
        friend.setPos(at.add(1, 0, 0));
        builder.setPos(at.add(-1, 0, 0));
        villager.moveTo(at.add(0, 0, 1));
        thrower.setPos(at.add(-6, 0, 0));
        h.assertTrue(ShantiService.splash(h.getLevel(), at, thrower) == 1 && ShantiService.infected(villager), "The burst infects the villager by it");
        h.assertTrue(!ShantiService.infected(friend), "It spares a player the thrower may not hurt (PvP)");
        h.assertTrue(!ShantiService.infected(builder), "Creative players never catch it");

        ServerPlayer giver = FormulaGameTests.player(h, "shanti-giver");
        giver.setGameMode(GameType.SURVIVAL);
        ItemStack cure = new ItemStack(ModItems.SHANTI_CURE.get(), 2);
        h.assertTrue(ShantiCureItem.give(giver, villager, cure).consumesAction() && !ShantiService.infected(villager) && cure.getCount() == 1,
                "Given to the villager, one cure clears it");
        h.assertTrue(!ShantiCureItem.give(giver, villager, cure).consumesAction() && cure.getCount() == 1, "A well body doesn't use one up");
        for (var body : java.util.List.of(friend, builder, thrower)) ShantiService.cure(body);
        h.succeed();
    }
}
