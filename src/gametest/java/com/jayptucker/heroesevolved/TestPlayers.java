package com.jayptucker.heroesevolved;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Players for tests that need no more of one than that they stand there, can be hurt and may have a power. */
public final class TestPlayers {
    private TestPlayers() {}

    /** A survival player who owns {@code power}, awake, at Power Level {@code level}, {@code ahead} blocks along +x. */
    public static ServerPlayer hero(GameTestHelper h, String name, ResourceLocation power, int level, double ahead) {
        ServerPlayer p = player(h, name);
        p.setGameMode(GameType.SURVIVAL);
        // A test that failed before its clean-up may have left the power claimed in this world.
        var ownership = PowerOwnershipSavedData.get(h.getLevel().getServer());
        ownership.release(power);
        h.assertTrue(ownership.claim(power, p.getUUID()), "The test power is free: " + power);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setPowerLevel(p, level);
        p.setPos(p.position().add(ahead, 0, 0));
        // Facing +x, toward whoever stands ahead.
        p.setYRot(-90);
        p.setYHeadRot(-90);
        p.setXRot(0);
        return p;
    }

    /**
     * A fake player who may hurt other players where PvP allows (NeoForge's own never may, so every power would spare
     * it), as the other power tests make them.
     */
    public static ServerPlayer player(GameTestHelper h, String name) {
        ServerPlayer p = new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource damage) { return false; }
            @Override public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) { return !isAlliedTo(other); }
        };
        try {
            var connection = p.connection.getConnection();
            var channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(3, 2, 3))));
        return p;
    }

    /** A real player (a FakePlayer can't be hurt by everything, and can't die), its packets dropped. */
    public static ServerPlayer real(GameTestHelper h, net.minecraft.core.BlockPos at, String name) {
        var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name);
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, net.minecraft.server.level.ClientInformation.createDefault());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        p.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(p.getServer(), connection, p,
                net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {}
        };
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(at)));
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }
}
