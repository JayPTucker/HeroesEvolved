package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.registry.RetiredPowers;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.Mercy;
import com.jayptucker.heroesevolved.radiation.NuclearShields;
import com.jayptucker.heroesevolved.radio.EmergencyBand.Trouble;
import com.jayptucker.heroesevolved.village.overload.Overloads;
import com.jayptucker.heroesevolved.village.overload.Storm;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What each power does about a village's trouble (Trello #147): every power has decided, the lessons say only what the
 * server does, a player is told once, and the holds that are new to the renegade's Mark count.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PowerAnswersGameTests {
    private static ServerPlayer gifted(GameTestHelper helper, ResourceLocation power) {
        ServerPlayer p = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "answers"));
        p.setGameMode(GameType.SURVIVAL);
        var data = com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty();
        if (power != null) data = data.assignDormant(power).unlock(power);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, data);
        com.jayptucker.heroesevolved.progression.PlayerProgressionService.setLevel(p, 5);
        return p;
    }

    private static List<ResourceLocation> powers() {
        return AbilityRegistry.ABILITIES.keySet().stream().filter(id -> !RetiredPowers.retired(id)).sorted().toList();
    }

    /**
     * A new power must be decided for every trouble a village calls about, and what a lesson claims is what the server
     * does: "twice as fast" exactly when {@code Overloads.twice} says so, a shield over the village exactly for the powers
     * {@code NuclearShields} lets brace.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "village.answers.table")
    public static void everyPowerHasDecidedWhatItDoesForAVillageInTrouble(GameTestHelper helper) {
        List<ResourceLocation> powers = powers();
        helper.assertTrue(powers.size() >= 20, "Every power is in the registry: " + powers);
        for (Trouble t : PowerAnswers.TAUGHT) helper.assertTrue(PowerAnswers.anyone(t) != null, "Anyone can do something about " + t);
        helper.assertTrue(!PowerAnswers.decided(PowerAnswers.id("not_a_power")), "A power nobody has decided about is caught");
        for (ResourceLocation power : powers) {
            helper.assertTrue(PowerAnswers.decided(power), "Decide what " + power + " does for a village in trouble (village/PowerAnswers.row)");
            ServerPlayer p = gifted(helper, power);
            for (Storm s : Storm.values()) {
                String line = PowerAnswers.line(power, s.trouble);
                boolean says = line != null && line.contains("twice as fast");
                helper.assertTrue(says == Overloads.twice(p, s),
                        power + " in a " + s + ": the lesson says twice as fast exactly when it is (" + Overloads.twice(p, s) + "): " + line);
            }
            String melt = PowerAnswers.line(power, Trouble.MELTDOWN);
            helper.assertTrue((melt != null && melt.contains("your shield holds his blast")) == NuclearShields.makesShields(power),
                    power + ": the lesson promises a shield over his village exactly for the shield powers: " + melt);
        }
        helper.assertTrue(Overloads.twice(gifted(helper, ModAbilities.HYDROKINESIS_ID), Storm.WILDFIRE)
                && !Overloads.twice(gifted(helper, ModAbilities.HYDROKINESIS_ID), Storm.BLIZZARD), "Water answers fire, not ice");
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "village.answers.teach")
    public static void aPlayerIsToldOnceWhatTheirOwnPowerCanDo(GameTestHelper helper) {
        Set<UUID> taught = new HashSet<>();
        ServerPlayer hydro = gifted(helper, ModAbilities.HYDROKINESIS_ID), quake = gifted(helper, ModAbilities.QUAKE_ID),
                nobody = gifted(helper, null);
        List<String> lines = PowerAnswers.teach(hydro, Trouble.WILDFIRE, taught);
        helper.assertTrue(lines.size() == 2 && lines.getFirst().equals(PowerAnswers.line(ModAbilities.HYDROKINESIS_ID, Trouble.WILDFIRE))
                && lines.get(1).equals(PowerAnswers.anyone(Trouble.WILDFIRE)), "Their own power's answer first, then anyone's: " + lines);
        helper.assertTrue(PowerAnswers.teach(hydro, Trouble.WILDFIRE, taught).isEmpty(), "Told once");
        List<String> none = PowerAnswers.teach(quake, Trouble.WILDFIRE, taught);
        helper.assertTrue(none.size() == 1 && none.getFirst().startsWith("Your power has nothing of its own"),
                "A power with nothing of its own is told so, and what anyone can do: " + none);
        helper.assertTrue(PowerAnswers.teach(nobody, Trouble.RENEGADE, new HashSet<>()).equals(List.of(PowerAnswers.anyone(Trouble.RENEGADE))),
                "Someone with no power hears what anyone can do");
        helper.assertTrue(PowerAnswers.teach(nobody, Trouble.RAID, new HashSet<>()).isEmpty(), "A raid teaches nothing new");

        // A meltdown's countdown reaching them teaches them.
        Villager him = EntityType.VILLAGER.create(helper.getLevel());
        if (him == null) throw new AssertionError("No villager");
        him.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 0, 5))).with(net.minecraft.core.Direction.Axis.Y, 440));
        him.setNoGravity(true);
        helper.getLevel().addFreshEntity(him);
        ServerPlayer cryo = gifted(helper, ModAbilities.CRYOKINESIS_ID);
        cryo.setPos(him.position().add(20, 0, 0));
        cryo.setNoGravity(true);
        helper.getLevel().addNewPlayer(cryo);
        VillagerMeltdown.Meltdown m = VillagerMeltdown.start(him, 4000);
        helper.runAfterDelay(25, () -> {
            try {
                helper.assertTrue(m != null && m.taught.contains(cryo.getUUID()), "Seeing his countdown, a cryokinetic is told what Ice Blast does");
                helper.succeed();
            } finally {
                VillagerMeltdown.cancel(him);
                him.discard();
                cryo.serverLevel().removePlayerImmediately(cryo, Entity.RemovalReason.DISCARDED);
            }
        });
    }

    /**
     * The renegade's Mark and the reach ask {@code Mercy.held}, and it answers for the holds newer powers brought: a
     * taser's stun and Electrokinesis's Winchline reeling it in, as well as the old ones.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "village.answers.holds")
    public static void newerPowersHoldsHoldARenegade(GameTestHelper helper) {
        Zombie stunned = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 2)), reeled = helper.spawn(EntityType.ZOMBIE, new BlockPos(6, 2, 2)),
                free = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 6));
        ServerPlayer electro = gifted(helper, ModAbilities.ELECTROKINESIS_ID);
        electro.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(6, 2, 6))));
        // Winchline is an Electrokinesis skill; its reel sends a pose, so the fake player needs somewhere to send it.
        electro.setData(ModDataAttachments.SKILL_TREES, com.jayptucker.heroesevolved.skills.SkillTreeData.empty().with(
                ModAbilities.ELECTROKINESIS_ID.toString(), new com.jayptucker.heroesevolved.skills.SkillTreeData.Build(15,
                        java.util.Set.of(com.jayptucker.heroesevolved.electro.ElectroMachines.WINCHLINE), java.util.Map.of())));
        try {
            var connection = electro.connection.getConnection();
            java.lang.reflect.Field channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        try {
            for (Zombie z : List.of(stunned, reeled, free)) z.setNoAi(true);
            helper.assertTrue(!Mercy.held(free), "Nothing holding it, it is not held");
            com.jayptucker.heroesevolved.weapons.Stun.apply(stunned, null);
            helper.assertTrue(Mercy.held(stunned), "A taser's stun holds it");
            com.jayptucker.heroesevolved.electro.ElectroMachines.caught(electro, reeled, List.of(electro.position()));
            helper.assertTrue(com.jayptucker.heroesevolved.electro.ElectroMachines.reeling(reeled) && Mercy.held(reeled),
                    "Reeled in on a Winchline, it is held");
            helper.succeed();
        } finally {
            for (Zombie z : List.of(stunned, reeled, free)) z.discard();
        }
    }
}
