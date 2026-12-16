package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.wither.RiftWitherEntity;
import com.jayptucker.heroesevolved.wither.WitherArena;
import com.jayptucker.heroesevolved.wither.WitherData;
import com.jayptucker.heroesevolved.wither.WitherGeometry;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Breaches in the Wither fight: they open inside the Ossuary (its discharge answer is a hop through one), but nothing
 * leads in or out, so the return breach stays the way home. Its own batch, as the Wither's tests: one cage per world.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class VibeOssuaryGameTests {
    private static final Map<UUID, String> SAID = new ConcurrentHashMap<>();

    private static String said(ServerPlayer player) { return " (told: " + SAID.get(player.getUUID()) + ")"; }

    private static void clean(GameTestHelper h) {
        WitherArena.reset(h.getLevel().getServer(), false);
        h.getLevel().getServer().overworld().getDataStorage().set("heroesevolved_wither", new WitherData());
    }

    /** A Level 16 viber standing in the test room, who can be moved into the cage as the Wither's own tests are. */
    private static ServerPlayer viber(GameTestHelper h) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "OssuaryViber");
        ServerPlayer p = new FakePlayer(h.getLevel(), profile) {
            @Override public void displayClientMessage(net.minecraft.network.chat.Component message, boolean bar) {
                SAID.put(getUUID(), message.getString());
            }

            @Override public void teleportTo(ServerLevel l, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(l, x, y, z, yaw, pitch);
                absMoveTo(x, y, z, yaw, pitch);
            }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.VIBE_ID).unlock(ModAbilities.VIBE_ID));
        PlayerProgressionService.setPowerLevel(p, 16);
        PlayerEnergyService.restore(p, 999);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.VIBE_ID.toString(),
                new SkillTreeData.Build(16, Set.of(), Map.of(), 0)));
        p.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 4))));
        p.setOnGround(true);
        return p;
    }

    private static void fresh(ServerPlayer p) {
        CooldownService.clearAll(p);
        PlayerEnergyService.restore(p, 999);
        p.setOnGround(true);
    }

    @GameTest(template = "rewind_empty", batch = "wither_vibe", timeoutTicks = 60)
    public static void breachesOpenInsideTheWitherFightButNeverLeadOut(GameTestHelper h) {
        clean(h);
        ServerPlayer p = viber(h);
        try {
            h.assertTrue(VibeFrequencies.mark(p, 0), "A frequency tunes at home first" + said(p));
            WitherData.get(p.getServer()).source(new WitherData.Home(h.getLevel().dimension(),
                    Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 5))), 0, 0));
            WitherArena.tick(p.getServer());
            h.assertTrue(WitherArena.enter(p) && WitherArena.inside(p), "The viber walks into the Ossuary");
            RiftWitherEntity boss = WitherArena.boss();
            boss.skipArrival();
            boss.still(true);
            boss.holdOff(10000);
            boss.unward();
            ServerLevel cage = p.serverLevel();

            // Facing into the room from the entrance, a little down at the floor.
            p.setYRot(0);
            p.setYHeadRot(0);
            p.setXRot(8);
            fresh(p);
            h.assertTrue(VibeBreaches.aimHold(p), "Holding Breach in the Wither fight opens a breach" + said(p));
            h.assertTrue(VibeBreaches.exitOf(p).level() == cage && VibeBreaches.entryOf(p).level() == cage,
                    "and both of its mouths are in the Ossuary");
            VibeBreaches.close(p);

            fresh(p);
            h.assertTrue(VibeBreaches.mark(p), "A tapped marker sets in the Ossuary" + said(p));
            VibeBreaches.unmark(p, false);

            fresh(p);
            h.assertTrue("sealed_in".equals(VibeFrequencies.refusal(p, VibeFrequencies.get(p, 0))),
                    "A frequency at home is out of reach from inside: " + VibeFrequencies.refusal(p, VibeFrequencies.get(p, 0)));
            h.assertTrue(VibeFrequencies.holdTarget(p) == -1, "so a held key opens where the viber looks, never a way out");
            h.assertTrue(VibeBreaches.markable(p) == null, "and no frequency can be tuned inside the Ossuary");
            h.assertTrue(!VibeBreaches.isOpen(p), "Nothing was opened by those refusals");
            h.succeed();
        } finally {
            VibeService.forget(p);
            VibeBreaches.close(p);
            if (WitherArena.inside(p)) WitherArena.sendHome(p);
            clean(h);
            p.discard();
        }
    }
}
