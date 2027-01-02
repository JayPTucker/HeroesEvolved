package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.Airborne;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.newpower.Sleepers;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import com.jayptucker.heroesevolved.worldwalking.Hilt;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** A world that begins with the fall (newworld/Beginning): who hangs in the sky and for how long, how they come down, and what is theirs when they do. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class BeginningGameTests {
    private BeginningGameTests() {}

    private static ServerPlayer nobody(GameTestHelper h) {
        ServerPlayer p = EndBattleGameTests.player(h, 1);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        return p;
    }

    /** In the sky, out of harm's way, until there is ground to fall to; then down, and the first of them has what is left of Hiro's sword. Each is owed a power, though they never had one. */
    @GameTest(template = "rewind_empty", batch = "newworld_begins", timeoutTicks = 6000)
    public static void everyoneInSuchAWorldFalls(GameTestHelper h) {
        NewWorldGameTests.clean(h);
        var server = h.getLevel().getServer();
        NewWorldData data = NewWorldData.get(server);
        Runnable back = NewWorldGameTests.alone(server);
        data.begins(true);
        // Nobody in this world has them yet, and the console never said whose they are, whatever an earlier test left.
        Runnable shards = com.jayptucker.heroesevolved.worldwalking.WakingGameTests.nobodys(h);
        ServerPlayer p = nobody(h), q = nobody(h);
        h.assertTrue(server.getLevel(Beginning.SKY) != null, "There is a sky for them to hang in");
        h.assertTrue(Beginning.join(p) && Beginning.join(q), "Nothing else begins for whoever joins such a world");
        for (ServerPlayer one : List.of(p, q)) if (Beginning.held(one)) {
            h.assertTrue(one.level().dimension() == Beginning.SKY, "They hang in the sky: " + one.level().dimension().location());
            one.invulnerableTime = 0;
            h.assertTrue(!one.hurt(one.damageSources().fall(), 5) && one.getHealth() == one.getMaxHealth(), "Nothing hurts them there");
            h.assertTrue(CutsceneGuard.watching(one) && Airborne.excused(one), "Nothing touches them, and hanging there is not flying");
        }
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(NewWorld.crossed(p) && NewWorld.crossed(q), "They fall as soon as there is somewhere to"))
                .thenExecute(() -> {
                    for (ServerPlayer one : List.of(p, q)) {
                        h.assertTrue(one.level() == NewWorld.world(server) && Landfall.falling(one) && !Beginning.held(one), "Out of the sky, into the new world");
                        NewWorldData.Crossed c = data.crossed(one.getUUID());
                        h.assertTrue(c.began() && c.bare() && c.debris() && c.power() == null, "On record as having come so");
                        h.assertTrue(!Beginning.join(one), "Once");
                    }
                    ServerPlayer first = Bearer.is(p) ? p : q, other = first == p ? q : p;
                    h.assertTrue(Bearer.is(first) && !Bearer.is(other), "One of them has the shards");
                    h.assertTrue(first.getInventory().contains(Hilt::is) && !other.getInventory().contains(Hilt::is), "And the hilt");
                    h.assertTrue(first.getMaxHealth() < other.getMaxHealth(), "And steel in two hearts");
                    h.assertTrue(Sleepers.owed(other), "The other is owed a power, though they never had one");
                })
                .thenExecute(() -> { data.begins(false); back.run(); shards.run(); NewWorldGameTests.clean(h); EndBattleGameTests.clean(h); })
                .thenSucceed();
    }

    /** They start with what they carry: nothing of it burns in this fall. */
    @GameTest(template = "rewind_empty", batch = "newworld_begins_bare", timeoutTicks = 2400)
    public static void nothingBurnsOnThem(GameTestHelper h) {
        NewWorldGameTests.clean(h);
        var server = h.getLevel().getServer();
        NewWorldData data = NewWorldData.get(server);
        Runnable back = NewWorldGameTests.alone(server);
        data.begins(true);
        ServerPlayer p = nobody(h);
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        Beginning.join(p);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(NewWorld.crossed(p), "They fall"))
                .thenExecute(() -> { Vec3 aim = NewWorld.ground(NewWorld.world(server), data.crossed(p.getUUID()).landing()); p.absMoveTo(aim.x, aim.y, aim.z); })
                .thenWaitUntil(() -> h.assertTrue(Landfall.struck(p), "They strike"))
                .thenExecute(() -> {
                    for (ItemStack worn : p.getArmorSlots()) h.assertTrue(!worn.isEmpty() && worn.getDamageValue() == 0, "Their armor is as it was: " + worn);
                })
                .thenExecute(() -> { data.begins(false); back.run(); NewWorldGameTests.clean(h); EndBattleGameTests.clean(h); })
                .thenSucceed();
    }
}
