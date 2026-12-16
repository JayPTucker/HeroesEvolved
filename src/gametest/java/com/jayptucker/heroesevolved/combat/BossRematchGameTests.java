package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * December 15, 2026: "make sure the bosses scale in difficulty each time a user fights them". Every win is counted per
 * player and boss; the most experienced fighter sets a fight's rematch tier, and each tier adds health and blows, up to a
 * cap. The admin console counts or forgets wins, and Cancel all events leaves them alone.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class BossRematchGameTests {

    private static FakePlayer player(GameTestHelper h, String name) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setPos(h.absolutePos(new BlockPos(3, 2, 3)).getCenter());
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    private static boolean near(float a, float b) { return Math.abs(a - b) < 1e-3F; }

    @GameTest(template = "rewind_empty", batch = "combat.rematch")
    public static void aBossBeatenComesBackHarderForEveryoneWithTheVeteran(GameTestHelper h) {
        var veteran = player(h, "veteran");
        var newcomer = player(h, "newcomer");
        h.assertTrue(BossRematch.tier(List.of(veteran, newcomer), BossRematch.Boss.WITHER) == 0, "A boss is first met as designed");
        BossRematch.won(veteran, BossRematch.Boss.WITHER);
        BossRematch.won(veteran, BossRematch.Boss.WITHER);
        h.assertTrue(BossRematch.wins(veteran, BossRematch.Boss.WITHER) == 2, "Each win is counted");
        h.assertTrue(BossRematch.tier(List.of(veteran, newcomer), BossRematch.Boss.WITHER) == 2, "The veteran sets the fight for the group");
        h.assertTrue(BossRematch.tier(List.of(newcomer), BossRematch.Boss.WITHER) == 0, "A newcomer alone meets it as first met");
        h.assertTrue(BossRematch.tier(List.of(veteran), BossRematch.Boss.SYLAR) == 0, "Each boss counts on its own");
        h.assertTrue(near(BossRematch.health(2), 1 + 2 * BossRematch.HEALTH_STEP) && near(BossRematch.blows(2), 1 + 2 * BossRematch.BLOW_STEP),
                "Each tier adds health and blows");
        BossRematch.set(veteran, BossRematch.Boss.WITHER, 50);
        h.assertTrue(BossRematch.tier(List.of(veteran), BossRematch.Boss.WITHER) == BossRematch.MAX_TIER
                && near(BossRematch.health(50), BossRematch.health(BossRematch.MAX_TIER)), "...up to a cap");

        // The console: a button counts a win, its reset forgets them all, and Cancel all events leaves it alone.
        var server = h.getLevel().getServer();
        h.assertTrue(AdminEvents.setting(AdminEvents.REMATCH), "A settings row, which Cancel all events passes over");
        AdminEvents.start(server, newcomer, AdminEvents.REMATCH, BossRematch.Boss.SYLAR.ordinal());
        h.assertTrue(BossRematch.wins(newcomer, BossRematch.Boss.SYLAR) == 1, "Sylar +1 counts a win");
        AdminEvents.cancel(server, newcomer, AdminEvents.REMATCH);
        h.assertTrue(BossRematch.wins(newcomer, BossRematch.Boss.SYLAR) == 0, "Reset forgets every win");

        // Sylar in his Collection: a party that has beaten him twice meets him with more health.
        var sylar = ModEntities.SYLAR.get().create(h.getLevel());
        sylar.setPos(h.absolutePos(new BlockPos(3, 2, 6)).getCenter());
        h.getLevel().addFreshEntity(sylar);
        try {
            sylar.begin(List.of(newcomer), true);
            float plain = sylar.getMaxHealth();
            BossRematch.set(newcomer, BossRematch.Boss.SYLAR, 2);
            sylar.begin(List.of(newcomer), true);
            h.assertTrue(near(sylar.getMaxHealth(), plain * BossRematch.health(2)),
                    "Beaten twice, he comes back with " + BossRematch.health(2) + "x health: " + plain + " -> " + sylar.getMaxHealth());
            h.succeed();
        } finally {
            sylar.discard();
            BossRematch.reset(veteran);
            BossRematch.reset(newcomer);
        }
    }
}
