package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A tester's Space-Time user shrugged off poison and wither (December 2026). Nothing in this mod does that (likely another
 * mod's item); these keep it so. Ticks the player as the server does: the level's tick (where a player's hurt cooldown
 * counts down) and then the connection's, or no small hurt after the first lands.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TimeUserHarmGameTests {
    private static ServerPlayer user(GameTestHelper h) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "poisoned-time");
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, ClientInformation.createDefault());
        Connection connection = new Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        p.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(p.getServer(), connection, p,
                net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {}
        };
        try {
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setLevel(p, 10);
        PlayerEnergyService.restore(p, 999);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    /** Poisons and withers {@code p} after {@code setup}, plays three seconds of their ticks, and checks they were hurt. */
    private static void harmed(GameTestHelper h, String how, Consumer<ServerPlayer> setup) {
        ServerPlayer p = user(h);
        try {
            setup.accept(p);
            p.setHealth(20);
            p.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 1));
            p.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 1));
            // As the server does: the level ticks the player (its hurt cooldown counts down there), then its connection.
            for (int i = 0; i < 60; i++) { h.getLevel().tickNonPassenger(p); p.doTick(); }
            h.assertTrue(p.getHealth() < 19, how + ": poison and wither hurt the time user (health " + p.getHealth() + ")");
            h.succeed();
        } finally {
            TimeSlowService.stop(p); TimeStopService.stop(p); SpaceTimeService.forget(p);
            p.discard();
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.harm_plain")
    public static void poisonAndWitherHurtATimeUser(GameTestHelper h) { harmed(h, "Plain", p -> {}); }

    @GameTest(template = "rewind_empty", batch = "time.harm_slow")
    public static void poisonAndWitherHurtATimeUserInTheirSlowedTime(GameTestHelper h) {
        harmed(h, "In their own slowed time", p -> TimeSlowService.start(p, 5));
    }

    @GameTest(template = "rewind_empty", batch = "time.harm_stop")
    public static void poisonAndWitherHurtATimeUserInTheirStoppedTime(GameTestHelper h) {
        harmed(h, "In their own stopped time", p -> TimeStopService.start(p, 5));
    }
}
