package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** The two hearts Hiro's blade took from whoever bears it: gone for good, through everything, and only theirs. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SteelHeartsGameTests {
    private static FakePlayer someone(GameTestHelper h, GameProfile who) {
        FakePlayer p = new FakePlayer(h.getLevel(), who);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    @GameTest(template = "rewind_empty", batch = "worldwalking.steel_hearts", timeoutTicks = 40)
    public static void theBearerHasEightHeartsForGood(GameTestHelper h) {
        var server = h.getLevel().getServer();
        NewWorldData data = NewWorldData.get(server);
        UUID was = data.bearer();
        String name = data.bearerName();
        GameProfile who = new GameProfile(UUID.randomUUID(), "SteelBearer");
        FakePlayer p = someone(h, who), other = someone(h, new GameProfile(UUID.randomUUID(), "SteelOther"));
        try {
            Bearer.set(server, null);
            SteelHearts.settle(p);
            h.assertTrue(p.getMaxHealth() == 20 && !SteelHearts.in(p), "Ten to begin with");
            Bearer.set(server, p);
            SteelHearts.settle(other);
            h.assertTrue(SteelHearts.in(p) && p.getMaxHealth() == 16 && p.getHealth() == 16, "The blade goes into them: eight, and no health past them: " + p.getHealth());
            h.assertTrue(!SteelHearts.in(other) && other.getMaxHealth() == 20, "Nobody else loses any");
            p.setHealth(3);
            p.heal(100);
            SteelHearts.settle(p);
            h.assertTrue(p.getHealth() == 16 && p.getMaxHealth() == 16, "Nothing that heals gives them back, and they are taken only once");
            // A death: the respawned body is a new player copied from the old one.
            FakePlayer reborn = someone(h, who);
            reborn.restoreFrom(p, false);
            SteelHearts.respawned(new PlayerEvent.PlayerRespawnEvent(reborn, false));
            h.assertTrue(reborn.getMaxHealth() == 16 && reborn.getHealth() == 16, "They get up with eight: " + reborn.getHealth());
            // Logging in: a new body, from its save, which holds nothing of ours to be stuck with.
            CompoundTag saved = p.saveWithoutId(new CompoundTag());
            h.assertTrue(!saved.toString().contains(SteelHearts.ID.toString()), "Never saved with them: a world without the mod has its hearts");
            FakePlayer back = someone(h, who);
            back.load(saved);
            SteelHearts.login(new PlayerEvent.PlayerLoggedInEvent(back));
            h.assertTrue(back.getMaxHealth() == 16 && back.getHealth() == 16, "And come back with eight: " + back.getHealth());
            // The console moves the shards.
            Bearer.set(server, other);
            SteelHearts.settle(p);
            h.assertTrue(p.getMaxHealth() == 20 && other.getMaxHealth() == 16, "They go with the shards");
        } finally {
            data.bearer(was, name);
        }
        h.succeed();
    }

    /** A small creature's shape loses as much to the steel as it can and stand. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.steel_hearts.shape", timeoutTicks = 40)
    public static void aSmallShapeIsLeftSomeHeartsOfItsOwn(GameTestHelper h) {
        var server = h.getLevel().getServer();
        NewWorldData data = NewWorldData.get(server);
        UUID was = data.bearer();
        String name = data.bearerName();
        FakePlayer p = someone(h, new GameProfile(UUID.randomUUID(), "SteelShape")), other = someone(h, new GameProfile(UUID.randomUUID(), "SteelWhole"));
        try {
            Bearer.set(server, p);
            for (double[] of : new double[][]{{2, 2}, {4, 4}, {6, 4}, {8, 4}, {20, 16}, {40, 36}})
                h.assertTrue(SteelHearts.shape(p, of[0]) - SteelHearts.HEALTH == of[1], "A creature of " + of[0] + " is left " + of[1] + ": " + (SteelHearts.shape(p, of[0]) - SteelHearts.HEALTH));
            h.assertTrue(SteelHearts.shape(other, 4) == 4, "Anyone else's is as it always was");
        } finally {
            data.bearer(was, name);
        }
        h.succeed();
    }
}
