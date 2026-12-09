package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.mojang.authlib.GameProfile;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;

/** Away from the keys ({@link Afk}, Trello #237): no story or world event rolls for, or picks, a player who is. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AfkGameTests {
    private static ServerPlayer real(GameTestHelper h, String name) {
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), name),
                ClientInformation.createDefault());
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        return p;
    }

    /** Sets when {@code p} last did anything at the keys, {@code minutes} ago. */
    private static void idle(ServerPlayer p, double minutes) {
        try {
            Field last = ServerPlayer.class.getDeclaredField("lastActionTime");
            last.setAccessible(true);
            last.setLong(p, Util.getMillis() - (long) (minutes * 60_000));
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "afk.away")
    public static void nothingRollsForAPlayerAwayFromTheKeys(GameTestHelper h) {
        int minutes = HeroesEvolvedConfig.COMMON.afkMinutes.get();
        h.assertTrue(minutes == 5, "Five minutes by default, got " + minutes);
        ServerPlayer here = real(h, "here"), away = real(h, "away");
        idle(here, minutes - 1);
        idle(away, minutes + 1);
        h.assertTrue(Afk.here(here) && !Afk.away(here), "Four minutes still is at the keys");
        h.assertTrue(Afk.away(away), "Six minutes still is away");
        var groups = PlayerGroups.of(List.of(here, away), 64);
        h.assertTrue(groups.size() == 1 && groups.getFirst().equals(List.of(here)),
                "World events roll only for players at the keys: " + groups);
        away.resetLastActionTime();
        h.assertTrue(Afk.here(away), "Any input brings them back");
        ServerPlayer fake = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "machine"));
        idle(fake, 60);
        h.assertTrue(Afk.here(fake), "A fake player has nobody at the keys to be away");
        h.succeed();
    }
}
