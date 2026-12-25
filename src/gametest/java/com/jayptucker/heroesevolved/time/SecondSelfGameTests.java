package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * The Other You (Trello #200): a second body that stands beside you, swaps with you, works for you, and takes your
 * place when the body you are in dies.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SecondSelfGameTests {
    private static final ResourceLocation SECOND_SELF_ID = ResourceLocation.fromNamespaceAndPath("heroesevolved", "time_second_self");

    /** A Level 15 time manipulator who can be hurt and die, on a stone floor, facing south (+z). */
    static ServerPlayer traveller(GameTestHelper h, BlockPos at) {
        for (int x = 0; x <= 8; x++)
            for (int z = 0; z <= 9; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
            }
        // A test that failed before its cleanup leaves the power owned; ownership is exclusive, so free it first.
        var server = h.getLevel().getServer();
        var tag = com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.get(server).save(new net.minecraft.nbt.CompoundTag(), server.registryAccess());
        var owners = tag.getCompound("owners");
        for (String power : java.util.Set.copyOf(owners.getAllKeys())) if (power.contains("time_manipulation")) owners.remove(power);
        com.jayptucker.heroesevolved.PowerOwnershipTestSupport.replace(server,
                com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.load(tag, server.registryAccess()));
        ServerPlayer player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "other-you-test")) {
            @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
            // FakePlayers skip death entirely; a real player's death starts with this event.
            @Override public void die(DamageSource source) { net.neoforged.neoforge.common.CommonHooks.onLivingDeath(this, source); }
            // FakePlayers ignore connection teleports; move them directly.
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                absMoveTo(x, y, z, yaw, pitch);
            }
            @Override public void teleportTo(double x, double y, double z) { absMoveTo(x, y, z, getYRot(), getXRot()); }
        };
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(player, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        Vec3 spot = Vec3.atBottomCenterOf(h.absolutePos(at));
        player.moveTo(spot.x, spot.y, spot.z, 0, 0);
        player.setYHeadRot(0);
        player.setOnGround(true);
        h.getLevel().addNewPlayer(player);
        player.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                com.jayptucker.heroesevolved.intro.PowerIntroHistory.empty().with(ModAbilities.TIME_MANIPULATION_ID));
        PlayerAbilityService.replaceWithAbility(player, ModAbilities.TIME_MANIPULATION_ID);
        PlayerProgressionService.setLevel(player, 5);
        PlayerEnergyService.restore(player, 10_000);
        return player;
    }

    static void remove(ServerPlayer player) {
        SecondSelf.stop(player);
        com.jayptucker.heroesevolved.PowerOwnershipTestSupport.release(player);
        TimeRewindService.forget(player);
        if (!player.isRemoved()) player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }

    private static void look(ServerPlayer player, Vec3 at) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, at);
        player.setYHeadRot(player.getYRot());
    }

    @GameTest(template = "rewind_empty", batch = "other_you.tear", timeoutTicks = 200)
    public static void theOtherYouStandsBesideYouAndPressingAgainSwaps(GameTestHelper h) {
        ServerPlayer p = traveller(h, new BlockPos(4, 2, 2));
        p.setHealth(14);
        Vec3 start = p.position();
        double before = PlayerEnergyService.getStamina(p);
        h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.QUINARY, false) == AbilityUseResult.SUCCESS,
                "V splits a Level 15 time manipulator");
        h.assertTrue(SecondSelf.active(p) && SecondSelf.other(p) == null, "It is still tearing out of you");
        h.assertTrue(PlayerEnergyService.getStamina(p) < before, "The split costs stamina");
        h.assertTrue(CooldownService.isOnCooldown(p, SECOND_SELF_ID), "and starts its cooldown");
        double paid = PlayerEnergyService.getStamina(p);
        h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.QUINARY, false) == AbilityUseResult.SUCCESS
                && SecondSelf.active(p) && PlayerEnergyService.getStamina(p) >= paid,
                "A press while it tears out is swallowed: no second cast, nothing paid");
        AbilityUseService.releaseAssignedAction(p, AbilitySlot.QUINARY);
        h.startSequence()
                .thenExecuteAfter(SecondSelf.SOLID + 2, () -> {
                    ShapeDecoy other = SecondSelf.other(p);
                    h.assertTrue(other != null && other.secondSelf(), "The other you stands");
                    h.assertTrue(Math.abs(other.position().distanceTo(start) - SecondSelf.SIDE) < .05,
                            "Beside you: " + other.position().distanceTo(start));
                    h.assertTrue(other.getMaxHealth() == p.getMaxHealth() && Math.abs(other.getHealth() - 14) < .01,
                            "With your health: " + other.getHealth() + " of " + other.getMaxHealth());
                    other.setHealth(18);
                    Vec3 there = other.position();
                    double spent = PlayerEnergyService.getStamina(p);
                    h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.QUINARY, false) == AbilityUseResult.SUCCESS,
                            "Pressing again swaps");
                    AbilityUseService.releaseAssignedAction(p, AbilitySlot.QUINARY);
                    com.jayptucker.heroesevolved.newpower.Casts.tick(p.getServer());
                    h.assertTrue(p.position().distanceTo(there) < .01 && other.position().distanceTo(start) < .01,
                            "You trade places: you " + p.position() + ", it " + other.position());
                    h.assertTrue(Math.abs(p.getHealth() - 18) < .01 && Math.abs(other.getHealth() - 14) < .01,
                            "and bodies: you " + p.getHealth() + ", it " + other.getHealth());
                    h.assertTrue(PlayerEnergyService.getStamina(p) >= spent, "A swap is free");
                    h.assertTrue(TemporalStoryService.has(p, TemporalStoryService.TRAVEL), "The Road Not Taken");
                    h.assertTrue(SecondSelf.stop(p) && !SecondSelf.active(p) && other.isRemoved(), "Stopping folds it back");
                })
                .thenExecute(() -> remove(p))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "other_you.death", timeoutTicks = 200)
    public static void dyingInOneBodyWakesYouInTheOther(GameTestHelper h) {
        ServerPlayer p = traveller(h, new BlockPos(4, 2, 2));
        h.assertTrue(SecondSelf.split(p, 60), "Split");
        h.startSequence()
                .thenExecuteAfter(SecondSelf.SOLID + 2, () -> {
                    ShapeDecoy other = SecondSelf.other(p);
                    h.assertTrue(other != null, "The other you stands");
                    other.setHealth(12);
                    Vec3 there = other.position();
                    // A death nothing survives is not caught.
                    LivingDeathEvent kill = new LivingDeathEvent(p, h.getLevel().damageSources().genericKill());
                    NeoForge.EVENT_BUS.post(kill);
                    h.assertTrue(!kill.isCanceled() && SecondSelf.active(p), "/kill is not undone by a second self");
                    p.setRemainingFireTicks(100);
                    p.hurt(h.getLevel().damageSources().generic(), 1000);
                    h.assertTrue(p.isAlive() && p.getHealth() > 0, "You live on: " + p.getHealth());
                    h.assertTrue(p.position().distanceTo(there) < .01, "where the other you stood: " + p.position());
                    h.assertTrue(Math.abs(p.getHealth() - 12) < .01 && !p.isOnFire(), "with its health, and no fire");
                    h.assertTrue(!SecondSelf.active(p) && other.isRemoved(), "The split is over");
                    h.assertTrue(!TimeRewindService.canRewindDeath(p), "A death that didn't happen offers no death rewind");
                    h.assertTrue(TemporalStoryService.has(p, TemporalStoryService.TRAVEL), "The Road Not Taken");
                })
                .thenExecute(() -> remove(p))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "other_you.other_dies", timeoutTicks = 200)
    public static void whenTheOtherYouDiesYouGoOn(GameTestHelper h) {
        ServerPlayer p = traveller(h, new BlockPos(4, 2, 2));
        h.assertTrue(SecondSelf.split(p, 60), "Split");
        Vec3 here = p.position();
        h.startSequence()
                .thenExecuteAfter(SecondSelf.SOLID + 2, () -> {
                    ShapeDecoy other = SecondSelf.other(p);
                    h.assertTrue(other != null, "The other you stands");
                    other.hurt(h.getLevel().damageSources().playerAttack(p), 1000);
                    h.assertTrue(other.isAlive(), "Your own blows pass through it");
                    other.hurt(h.getLevel().damageSources().generic(), 1000);
                    h.assertTrue(!other.isAlive(), "Anything else can kill it");
                })
                .thenExecuteAfter(2, () -> {
                    h.assertTrue(!SecondSelf.active(p), "It is gone");
                    h.assertTrue(p.isAlive() && p.position().distanceTo(here) < .01, "and you go on where you are");
                })
                .thenExecute(() -> remove(p))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "other_you.mine", timeoutTicks = 500)
    public static void itMinesTheVeinAndHandsItOver(GameTestHelper h) {
        ServerPlayer p = traveller(h, new BlockPos(4, 2, 2));
        BlockPos[] vein = {new BlockPos(4, 2, 6), new BlockPos(4, 2, 7), new BlockPos(4, 3, 7)};
        for (BlockPos pos : vein) h.setBlock(pos, Blocks.COAL_ORE);
        ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
        p.setItemInHand(InteractionHand.MAIN_HAND, pick);
        h.assertTrue(SecondSelf.split(p, 60), "Split");
        h.startSequence()
                .thenExecuteAfter(SecondSelf.SOLID + 2, () -> {
                    look(p, Vec3.atCenterOf(h.absolutePos(vein[0])));
                    // Shift with a key arrives as the press's modifier.
                    var pressed = AbilityUseService.activateAssignedAction(p, AbilitySlot.QUINARY, true);
                    h.assertTrue(pressed == AbilityUseResult.SUCCESS, "Shift + V gives it a job: " + pressed + ", " + SecondSelf.job(p));
                    h.assertTrue(SecondSelf.job(p) == SecondSelf.Job.MINE, "Looking at ore the pickaxe suits: mine it, " + SecondSelf.job(p));
                })
                .thenWaitUntil(() -> {
                    for (BlockPos pos : vein) h.assertBlockPresent(Blocks.AIR, pos);
                    h.assertTrue(SecondSelf.job(p) == SecondSelf.Job.GUARD, "It stands guard when the vein is done");
                })
                .thenExecute(() -> {
                    int coal = SecondSelf.pocket(p).stream().filter(s -> s.is(Items.COAL)).mapToInt(ItemStack::getCount).sum();
                    h.assertTrue(coal == 3, "It kept what the vein dropped: " + coal);
                    h.assertTrue(p.getMainHandItem().getDamageValue() == 3, "Your pickaxe wore as if you swung it: " + p.getMainHandItem().getDamageValue());
                    h.assertTrue(p.getInventory().countItem(Items.COAL) == 0, "Not yours yet");
                    SecondSelf.stop(p);
                    h.assertTrue(p.getInventory().countItem(Items.COAL) == 3, "Folding back hands it over");
                })
                .thenExecute(() -> remove(p))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "other_you.fight", timeoutTicks = 300)
    public static void aFightOrderSendsItAtTheFoe(GameTestHelper h) {
        ServerPlayer p = traveller(h, new BlockPos(4, 2, 2));
        Vindicator foe = h.spawn(EntityType.VINDICATOR, new BlockPos(4, 2, 7));
        foe.setNoAi(true);
        h.assertTrue(SecondSelf.split(p, 60), "Split");
        h.startSequence()
                .thenExecuteAfter(SecondSelf.SOLID + 2, () -> {
                    look(p, foe.getEyePosition());
                    h.assertTrue(SecondSelf.order(p) && SecondSelf.job(p) == SecondSelf.Job.FIGHT, "Looking at a foe: fight it");
                })
                .thenWaitUntil(() -> h.assertTrue(foe.getHealth() < foe.getMaxHealth(), "It strikes the foe"))
                .thenExecute(() -> {
                    h.assertTrue(foe.getTarget() == SecondSelf.other(p), "The foe turns on the other you, not on you");
                    look(p, SecondSelf.other(p).getEyePosition());
                    h.assertTrue(SecondSelf.order(p) && !SecondSelf.active(p), "Looking at it calls it home");
                })
                .thenExecute(() -> { foe.discard(); remove(p); })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "other_you.time_up", timeoutTicks = 200)
    public static void itFoldsBackWhenItsTimeIsUp(GameTestHelper h) {
        ServerPlayer p = traveller(h, new BlockPos(4, 2, 2));
        h.assertTrue(SecondSelf.split(p, 1), "Split for a second");
        h.startSequence()
                .thenExecuteAfter(SecondSelf.SOLID + 2, () -> h.assertTrue(SecondSelf.other(p) != null, "It stands"))
                .thenExecuteAfter(25, () -> h.assertTrue(!SecondSelf.active(p), "Its second is up: it folds back"))
                .thenExecute(() -> remove(p))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "other_you.admin", timeoutTicks = 200)
    public static void theAdminConsoleSplitsAndFoldsBack(GameTestHelper h) {
        ServerPlayer p = traveller(h, new BlockPos(4, 2, 2));
        var server = h.getLevel().getServer();
        h.assertTrue(server.getCommands().getDispatcher().getRoot().getChild("heroesevolved").getChild("otherself") != null,
                "/heroesevolved otherself is registered");
        var row = AdminEvents.describe(server, p).stream().filter(e -> e.id().equals("otherself")).findFirst().orElseThrow();
        h.assertTrue(row.canStart() && !row.active(), "The console can split an unsplit player");
        String started = AdminEvents.start(server, p, "otherself", 0);
        h.assertTrue(SecondSelf.active(p), "Split from the console: " + started);
        h.startSequence()
                .thenExecuteAfter(SecondSelf.SOLID + 2, () -> {
                    String status = SecondSelf.status();
                    h.assertTrue(status.contains("other-you-test") && status.contains("guard"), "The live line names them: " + status);
                    var now = AdminEvents.describe(server, p).stream().filter(e -> e.id().equals("otherself")).findFirst().orElseThrow();
                    h.assertTrue(now.active() && !now.canStart(), "Shown as running");
                    String ended = AdminEvents.cancel(server, null, "otherself");
                    h.assertTrue(!SecondSelf.active(p) && ended.contains("1 player"), "Cancel with no player folds back every one: " + ended);
                    h.assertTrue(AdminEvents.cancel(server, p, "otherself").contains("not split"), "A second cancel says so");
                })
                .thenExecute(() -> remove(p))
                .thenSucceed();
    }
}
