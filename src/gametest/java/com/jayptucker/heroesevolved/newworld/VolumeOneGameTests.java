package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminLayout;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.events.WorldEvent;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.story.VolumeOne;
import com.jayptucker.heroesevolved.time.wayback.WayBack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What is kept of Volume One (story/VolumeOne) stays asleep: nothing of it begins by itself while it isn't told. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class VolumeOneGameTests {
    private VolumeOneGameTests() {}

    @GameTest(template = "rewind_empty", batch = "volumeone.asleep")
    public static void nothingOfItBeginsWhileItIsntTold(GameTestHelper h) {
        var server = h.getLevel().getServer();
        ServerPlayer p = EndBattleGameTests.player(h, 1);
        boolean completed = EndData.get(server).completed, allowed = NewWorldData.get(server).oldPowers(), told = VolumeOne.tell(false);
        try {
            EndData.get(server).completed = false;
            NewWorldData.get(server).oldPowers(false);
            h.assertTrue(!EndBattle.storyReady(server) && EndBattle.storyKey(server).equals("untold"), "The End stays shut, and says why: " + EndBattle.storyKey(server));
            for (String key : new String[] {"portal.heroesevolved.untold", "endgame.heroesevolved.untold"})
                h.assertTrue(Language.getInstance().has(key), "In words: " + key);
            h.assertTrue(!WayBack.freeze(p), "Nobody is taken back to the night Peter fell");
            for (var event : WorldEvent.values()) h.assertTrue(!event.on(server.overworld()), "Nothing starts by itself in the old world: " + event);
            for (var power : com.jayptucker.heroesevolved.ability.registry.AbilityRegistry.ABILITIES.keySet())
                h.assertTrue(NewWorld.barred(p, power) != NewPowers.is(power), "The ten new powers are everyone's, and no other is anyone's: " + power);
            NewWorldData.get(server).oldPowers(true);
            h.assertTrue(!NewWorld.barred(p, ModAbilities.PYROKINESIS_ID), "Unless whoever runs the server lets them in");
            h.assertTrue(AdminLayout.Side.shown().equals(java.util.List.of(AdminLayout.Side.NEW)), "The admin menu has the new world's side alone");
        } finally {
            VolumeOne.tell(told);
            EndData.get(server).completed = completed;
            NewWorldData.get(server).oldPowers(allowed);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }
}
