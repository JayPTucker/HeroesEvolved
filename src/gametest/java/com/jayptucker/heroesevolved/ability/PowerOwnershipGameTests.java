package com.jayptucker.heroesevolved.ability;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.registry.RetiredPowers;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.events.PowerOwnershipEvents;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.nio.file.Files;
import java.util.UUID;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PowerOwnershipGameTests {
    private static ServerPlayer player(GameTestHelper helper) {
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "unique-power"));
        player.setPos(helper.absolutePos(new BlockPos(3, 2, 3)).getCenter());
        helper.getLevel().addNewPlayer(player); return player;
    }
    private static void remove(ServerPlayer player) {
        PowerIntroService.forget(player); PowerOwnershipTestSupport.release(player);
        player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }
    @GameTest(template = "rewind_empty", batch = "ownership.retired", timeoutTicks = 50)
    public static void removedPowerIsSwappedForAnUnclaimedOneAtLogin(GameTestHelper helper) {
        ServerPlayer awake = player(helper), dormant = player(helper);
        var removed = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", "precognition");
        try {
            helper.assertTrue(!AbilityRegistry.ABILITIES.containsKey(removed), "Precognition is no longer a power");
            var ownership = PowerOwnershipSavedData.get(awake.getServer());
            awake.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(removed).unlock(removed));
            awake.setData(ModDataAttachments.POWER_JOURNEY, awake.getData(ModDataAttachments.POWER_JOURNEY).evolve(removed.getPath()));
            ownership.claim(removed, awake.getUUID());
            PowerOwnershipEvents.login(new PlayerEvent.PlayerLoggedInEvent(awake));
            var power = PlayerAbilityService.getData(awake).assignedPower().orElseThrow();
            helper.assertTrue(AbilityRegistry.ABILITIES.containsKey(power.getKey()) && power.getValue().isUnlocked(),
                    "An awakened owner of a removed power wakes with a real one: " + power.getKey());
            helper.assertTrue(PowerOwnershipSavedData.get(awake.getServer()).owner(power.getKey()).orElseThrow().equals(awake.getUUID()),
                    "The new power is theirs alone");
            helper.assertTrue(awake.getData(ModDataAttachments.POWER_JOURNEY).isEvolved(power.getKey().getPath()), "Evolved carries over");
            helper.assertTrue(PowerOwnershipSavedData.get(awake.getServer()).owner(removed).isEmpty(), "The removed power's claim is released");

            dormant.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(removed));
            PowerOwnershipEvents.login(new PlayerEvent.PlayerLoggedInEvent(dormant));
            var waiting = PlayerAbilityService.getData(dormant).assignedPower().orElseThrow();
            helper.assertTrue(AbilityRegistry.ABILITIES.containsKey(waiting.getKey()) && !waiting.getValue().isUnlocked()
                    && !waiting.getKey().equals(power.getKey()), "A dormant owner gets a different, still-dormant power");
            helper.succeed();
        } finally { remove(awake); remove(dormant); }
    }
    @GameTest(template = "rewind_empty", batch = "ownership.successor", timeoutTicks = 50)
    public static void technopathyBecomesElectrokinesisWhenItIsFree(GameTestHelper helper) {
        ServerPlayer awake = player(helper), dormant = player(helper), late = player(helper);
        var removed = RetiredPowers.TECHNOPATHY;
        try {
            helper.assertTrue(!AbilityRegistry.ABILITIES.containsKey(removed), "Technopathy is no longer a power");
            var ownership = PowerOwnershipSavedData.get(awake.getServer());
            ownership.release(ModAbilities.ELECTROKINESIS_ID);
            awake.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(removed).unlock(removed));
            awake.setData(ModDataAttachments.POWER_JOURNEY, awake.getData(ModDataAttachments.POWER_JOURNEY).evolve(removed.getPath()));
            ownership.claim(removed, awake.getUUID());
            PowerOwnershipEvents.login(new PlayerEvent.PlayerLoggedInEvent(awake));
            var power = PlayerAbilityService.getData(awake).assignedPower().orElseThrow();
            helper.assertTrue(power.getKey().equals(ModAbilities.ELECTROKINESIS_ID) && power.getValue().isUnlocked(),
                    "An awakened technopath wakes as an electrokinetic: " + power.getKey());
            helper.assertTrue(ownership.owner(ModAbilities.ELECTROKINESIS_ID).orElseThrow().equals(awake.getUUID()), "Electrokinesis is theirs alone");
            helper.assertTrue(awake.getData(ModDataAttachments.POWER_JOURNEY).isEvolved("electrokinesis"), "Evolved carries over");
            helper.assertTrue(ownership.owner(removed).isEmpty(), "Technopathy's claim is released");

            // Electrokinesis now has an owner: the next technopath gets some other unclaimed power, still awake.
            late.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(removed).unlock(removed));
            PowerOwnershipEvents.login(new PlayerEvent.PlayerLoggedInEvent(late));
            var other = PlayerAbilityService.getData(late).assignedPower().orElseThrow();
            helper.assertTrue(AbilityRegistry.ABILITIES.containsKey(other.getKey()) && other.getValue().isUnlocked()
                    && !other.getKey().equals(ModAbilities.ELECTROKINESIS_ID), "With Electrokinesis taken, another real power wakes: " + other.getKey());

            // A dormant technopath stays dormant, and gets Electrokinesis when it is free.
            PlayerAbilityService.removeAssignedAbility(awake);
            ownership.release(ModAbilities.ELECTROKINESIS_ID);
            dormant.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(removed));
            PowerOwnershipEvents.login(new PlayerEvent.PlayerLoggedInEvent(dormant));
            var waiting = PlayerAbilityService.getData(dormant).assignedPower().orElseThrow();
            helper.assertTrue(waiting.getKey().equals(ModAbilities.ELECTROKINESIS_ID) && !waiting.getValue().isUnlocked(),
                    "A dormant technopath holds a dormant Electrokinesis: " + waiting.getKey());
            helper.succeed();
        } finally { remove(awake); remove(dormant); remove(late); }
    }
    @GameTest(template = "rewind_empty", batch = "ownership.successor", timeoutTicks = 50)
    public static void everyQuakeHolderBecomesAGeokineticEvenBesideOne(GameTestHelper helper) {
        ServerPlayer first = player(helper), second = player(helper);
        var removed = RetiredPowers.QUAKE;
        try {
            helper.assertTrue(!AbilityRegistry.ABILITIES.containsKey(removed), "Quake is no longer a power");
            var ownership = PowerOwnershipSavedData.get(first.getServer());
            ownership.release(ModAbilities.PHASING_ID);
            for (ServerPlayer p : new ServerPlayer[] {first, second}) {
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(removed).unlock(removed));
                PowerOwnershipEvents.login(new PlayerEvent.PlayerLoggedInEvent(p));
                var power = PlayerAbilityService.getData(p).assignedPower().orElseThrow();
                helper.assertTrue(power.getKey().equals(ModAbilities.PHASING_ID) && power.getValue().isUnlocked(),
                        "An awakened Quake wakes as a geokinetic, whoever has it already: " + power.getKey());
            }
            helper.assertTrue(ownership.owner(ModAbilities.PHASING_ID).orElseThrow().equals(first.getUUID()),
                    "The first of them owns it; the second shares it");
            helper.succeed();
        } finally { remove(first); remove(second); }
    }
    @GameTest(template = "rewind_empty", batch = "ownership.successor", timeoutTicks = 50)
    public static void anAbsorberBecomesAnEmpathEvenBesideOneAndAnAmplifierGetsAnotherPower(GameTestHelper helper) {
        ServerPlayer first = player(helper), second = player(helper), amplifier = player(helper);
        try {
            helper.assertTrue(!AbilityRegistry.ABILITIES.containsKey(RetiredPowers.ABSORPTION) && !AbilityRegistry.ABILITIES.containsKey(RetiredPowers.AMPLIFICATION),
                    "Neither is a power any more");
            var ownership = PowerOwnershipSavedData.get(first.getServer());
            ownership.release(ModAbilities.MIMICRY_ID);
            for (ServerPlayer p : new ServerPlayer[] {first, second}) {
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(RetiredPowers.ABSORPTION).unlock(RetiredPowers.ABSORPTION));
                PowerOwnershipEvents.login(new PlayerEvent.PlayerLoggedInEvent(p));
                var power = PlayerAbilityService.getData(p).assignedPower().orElseThrow();
                helper.assertTrue(power.getKey().equals(ModAbilities.MIMICRY_ID) && power.getValue().isUnlocked(),
                        "An awakened absorber wakes as an empath, whoever is one already: " + power.getKey());
            }
            amplifier.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(RetiredPowers.AMPLIFICATION).unlock(RetiredPowers.AMPLIFICATION));
            PowerOwnershipEvents.login(new PlayerEvent.PlayerLoggedInEvent(amplifier));
            var given = PlayerAbilityService.getData(amplifier).assignedPower().orElseThrow();
            helper.assertTrue(AbilityRegistry.ABILITIES.containsKey(given.getKey()) && given.getValue().isUnlocked(),
                    "An awakened amplifier wakes with a power that is still in the game: " + given.getKey());
            helper.succeed();
        } finally { remove(first); remove(second); remove(amplifier); }
    }
    @GameTest(template = "rewind_empty", batch = "ownership.retired", timeoutTicks = 50)
    public static void aGiftedMobSavedWithAPowerNobodyTookOverHasOneThatStillWorks(GameTestHelper helper) {
        var mob = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        CompoundTag gift = new CompoundTag();
        gift.putString("power", RetiredPowers.AMPLIFICATION.toString()); gift.putInt("rarity", 0); gift.putString("name", "the Spark"); gift.putString("origin", "WILD");
        mob.getPersistentData().put(com.jayptucker.heroesevolved.gifted.Gift.TAG, gift);
        var read = com.jayptucker.heroesevolved.gifted.Gift.read(mob);
        helper.assertTrue(read != null && com.jayptucker.heroesevolved.gifted.GiftedMobs.powers().contains(read.power()), "It has a power a mob can use: " + read);
        helper.assertTrue(com.jayptucker.heroesevolved.gifted.Gift.read(mob).power().equals(read.power()), "And the same one every time");
        helper.succeed();
    }
    @GameTest(template = "rewind_empty", batch = "ownership.retired", timeoutTicks = 50)
    public static void savedGiftsWatchListsAndMemoriesOfATechnopathLoadAsElectrokinesis(GameTestHelper helper) {
        var removed = RetiredPowers.TECHNOPATHY;
        // A gifted mob saved with Technopathy.
        var mob = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        CompoundTag gift = new CompoundTag();
        gift.putString("power", removed.toString()); gift.putInt("rarity", 0); gift.putString("name", "the Tinker"); gift.putString("origin", "WILD");
        mob.getPersistentData().put(com.jayptucker.heroesevolved.gifted.Gift.TAG, gift);
        var read = com.jayptucker.heroesevolved.gifted.Gift.read(mob);
        helper.assertTrue(read != null && read.power().equals(ModAbilities.ELECTROKINESIS_ID), "A saved gifted technopath is an electrokinetic");
        // Sylar's watch list.
        CompoundTag sylar = new CompoundTag(); ListTag list = new ListTag(); CompoundTag entry = new CompoundTag();
        entry.putString("name", "Wirewhisper"); entry.putString("power", removed.toString()); list.add(entry); sylar.put("list", list);
        var data = com.jayptucker.heroesevolved.story.sylar.SylarData.load(sylar, helper.getLevel().registryAccess());
        helper.assertTrue(data.list().size() == 1 && data.list().getFirst().power.equals(ModAbilities.ELECTROKINESIS_ID),
                "Sylar's watch list remembers the name, now an electrokinetic");
        // A mimic's memories, the current form and the oldest plain list.
        CompoundTag imprint = new CompoundTag(); imprint.putString("power", removed.toString()); imprint.putString("kind", "player");
        var decoded = com.jayptucker.heroesevolved.mimicry.MimicryService.Imprint.CODEC.parse(NbtOps.INSTANCE, imprint).getOrThrow();
        helper.assertTrue(decoded.power().equals(ModAbilities.ELECTROKINESIS_ID), "A remembered technopath is an echo of Electrokinesis");
        CompoundTag legacy = new CompoundTag(); ListTag powers = new ListTag(); powers.add(StringTag.valueOf(removed.toString())); legacy.put("powers", powers);
        var memory = com.jayptucker.heroesevolved.mimicry.MimicryService.Memory.CODEC.parse(NbtOps.INSTANCE, legacy).getOrThrow();
        helper.assertTrue(memory.current().equals(ModAbilities.ELECTROKINESIS_ID), "An old plain-list memory loads the same way");
        helper.assertTrue(RetiredPowers.current(ModAbilities.PYROKINESIS_ID).equals(ModAbilities.PYROKINESIS_ID)
                && RetiredPowers.current(RetiredPowers.PRECOGNITION).equals(RetiredPowers.PRECOGNITION), "Other ids are left alone");
        helper.succeed();
    }
    @GameTest(template = "rewind_empty", batch = "ownership.admin", timeoutTicks = 50)
    public static void adminCanGiveAPowerItsLastOwnerNoLongerHas(GameTestHelper helper) {
        ServerPlayer first = player(helper), second = player(helper);
        try {
            helper.assertTrue(PlayerAbilityService.grantAbility(first, ModAbilities.RADIATION_ID), "The first player takes Radiation");
            helper.assertTrue(PlayerAbilityService.adminFree(second, ModAbilities.RADIATION_ID) != null,
                    "An admin can't give a power its owner still has");
            PlayerAbilityService.removeAssignedAbility(first);
            helper.assertTrue(!PlayerAbilityService.availableTo(second, ModAbilities.RADIATION_ID),
                    "Removing it still doesn't hand the role on by itself");
            helper.assertTrue(PlayerAbilityService.adminFree(second, ModAbilities.RADIATION_ID) == null
                    && PlayerAbilityService.replaceWithAbility(second, ModAbilities.RADIATION_ID),
                    "but an admin can now give it to someone else");
            helper.assertTrue(PlayerAbilityService.adminFree(first, ModAbilities.RADIATION_ID) != null,
                    "and it is the new holder's until it is taken from them");
            helper.succeed();
        } finally { remove(first); remove(second); }
    }
    @GameTest(template = "rewind_empty", batch = "ownership.given", timeoutTicks = 50)
    public static void aPowerGivenByHandFreesTheOneTheyHadBefore(GameTestHelper helper) {
        ServerPlayer first = player(helper), second = player(helper);
        try {
            var ownership = PowerOwnershipSavedData.get(first.getServer());
            helper.assertTrue(PlayerAbilityService.grantAbility(first, ModAbilities.RADIATION_ID), "The first player takes Radiation");
            helper.assertTrue(PlayerAbilityService.replaceWithAbility(first, ModAbilities.FLIGHT_ID), "An admin gives them Flight instead");
            helper.assertTrue(ownership.owner(ModAbilities.RADIATION_ID).isEmpty() && PlayerAbilityService.availableTo(second, ModAbilities.RADIATION_ID),
                    "Radiation is no longer claimed: it can be given out again");
            helper.assertTrue(ownership.owner(ModAbilities.FLIGHT_ID).filter(first.getUUID()::equals).isPresent(), "Flight is theirs now");
            helper.assertTrue(PlayerAbilityService.replaceWithDormantAbility(first, ModAbilities.SONIC_RESONANCE_ID), "A dormant swap");
            helper.assertTrue(ownership.owner(ModAbilities.FLIGHT_ID).isEmpty(), "frees Flight too");
            PlayerAbilityService.removeAssignedAbility(first);
            helper.assertTrue(!PlayerAbilityService.availableTo(second, ModAbilities.SONIC_RESONANCE_ID),
                    "Removing a power alone keeps its claim, so they can be given it back");
            helper.assertTrue(PlayerAbilityService.grantAbility(first, ModAbilities.PHASING_ID)
                    && PlayerAbilityService.availableTo(second, ModAbilities.SONIC_RESONANCE_ID), "but the next power they're given frees it");
            // A claim left behind by an older build (they hold Geokinesis, Telepathy is still marked theirs) is freed at login.
            helper.assertTrue(ownership.claim(ModAbilities.TELEPATHY_ID, first.getUUID()), "A stale claim");
            PowerOwnershipEvents.login(new PlayerEvent.PlayerLoggedInEvent(first));
            helper.assertTrue(ownership.owner(ModAbilities.TELEPATHY_ID).isEmpty() && ownership.owner(ModAbilities.PHASING_ID).isPresent(),
                    "Logging in frees the stale claim and keeps the power they hold");
            helper.assertTrue(PlayerAbilityService.grantAbility(second, ModAbilities.RADIATION_ID), "Someone else can now be given Radiation");
            helper.succeed();
        } finally { remove(first); remove(second); }
    }
    @GameTest(template = "rewind_empty", batch = "ownership.exclusive", timeoutTicks = 50)
    public static void dormantGrantReplacementAndRemovalCannotDuplicatePower(GameTestHelper helper) {
        ServerPlayer first = player(helper), second = player(helper);
        try {
            helper.assertTrue(PlayerAbilityService.assignDormantAbility(first, ModAbilities.RADIATION_ID), "First dormant assignment must reserve the role");
            helper.assertTrue(!PlayerAbilityService.grantAbility(second, ModAbilities.RADIATION_ID), "Another player cannot grant the same power");
            helper.assertTrue(PlayerAbilityService.assignDormantAbility(second, ModAbilities.FLIGHT_ID), "Another unclaimed power must remain available");
            helper.assertTrue(!PlayerAbilityService.replaceWithAbility(second, ModAbilities.RADIATION_ID), "Admin replacement must not steal another role");
            helper.assertTrue(PlayerAbilityService.getData(second).hasAbility(ModAbilities.FLIGHT_ID), "Rejected replacement must preserve the old power");
            helper.assertTrue(PlayerAbilityService.unlockAbility(first, ModAbilities.RADIATION_ID), "The reserved owner must be able to awaken");
            PlayerAbilityService.removeAssignedAbility(first);
            helper.assertTrue(!PlayerAbilityService.availableTo(second, ModAbilities.RADIATION_ID), "Removing or disconnecting must not transfer a storyline role");
            helper.assertTrue(PlayerAbilityService.grantAbility(first, ModAbilities.RADIATION_ID), "The original owner can regain their role");
            var data = PowerOwnershipSavedData.get(first.getServer());
            var decoded = PowerOwnershipSavedData.load(data.save(new CompoundTag(), first.getServer().registryAccess()), first.getServer().registryAccess());
            helper.assertTrue(decoded.owner(ModAbilities.RADIATION_ID).orElseThrow().equals(first.getUUID()), "Ownership must survive saved-data serialization");
            helper.succeed();
        } finally { remove(first); remove(second); }
    }
    @GameTest(template = "rewind_empty", batch = "ownership.offline", timeoutTicks = 50)
    public static void existingOfflinePlayerReservesPowerBeforeAnyoneCanClaimIt(GameTestHelper helper) throws Exception {
        var server = helper.getLevel().getServer();
        UUID offlineOwner = UUID.randomUUID();
        var directory = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        Files.createDirectories(directory);
        var path = directory.resolve(offlineOwner + ".dat");
        CompoundTag root = new CompoundTag(), attachments = new CompoundTag();
        attachments.put("heroesevolved:player_abilities", PlayerAbilityData.CODEC.encodeStart(NbtOps.INSTANCE,
                PlayerAbilityData.empty().assignDormant(ModAbilities.RADIATION_ID)).getOrThrow());
        root.put("neoforge:attachments", attachments);
        NbtIo.writeCompressed(root, path);
        try {
            var migrated = new PowerOwnershipSavedData();
            migrated.importLegacyPlayer(offlineOwner, NbtIo.readCompressed(path, NbtAccounter.create(16 * 1024 * 1024)));
            helper.assertTrue(migrated.owner(ModAbilities.RADIATION_ID).orElseThrow().equals(offlineOwner), "Legacy offline player data must reserve Radiation before new assignments");
            helper.assertTrue(!migrated.claim(ModAbilities.RADIATION_ID, UUID.randomUUID()), "Offline ownership must block a new claimant");
            helper.succeed();
        } finally { Files.deleteIfExists(path); }
    }
    @GameTest(template = "rewind_empty", batch = "ownership.exhaustion", timeoutTicks = 50)
    public static void claimedRosterHasNoDuplicateFallback(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var server = player.getServer();
        var original = PowerOwnershipSavedData.get(server);
        var before = PowerOwnershipSavedData.load(original.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
        try {
            for (var power : AbilityRegistry.ABILITIES.keySet()) original.claim(power, UUID.randomUUID());
            helper.assertTrue(AbilityRegistry.ABILITIES.keySet().stream().noneMatch(power -> PlayerAbilityService.availableTo(player, power)),
                    "An exhausted roster must not expose duplicate powers as available");
            helper.assertTrue(!PlayerAbilityService.assignDormantAbility(player, ModAbilities.RADIATION_ID), "The final player must remain unassigned when all roles are taken");
            helper.succeed();
        } finally {
            // This fixture deliberately claims every role; discard only its isolated registry afterward.
            PowerOwnershipTestSupport.replace(server, before);
            remove(player);
        }
    }
}
