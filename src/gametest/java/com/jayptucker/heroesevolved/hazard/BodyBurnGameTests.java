package com.jayptucker.heroesevolved.hazard;

import com.jayptucker.heroesevolved.network.BurnPayload;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A burnt skin is told to everyone who sees the body, again whenever they see it anew, and grows back. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class BodyBurnGameTests {
    private record Body(ServerPlayer player, List<BurnPayload> told) {
        float last() { return told.isEmpty() ? -1 : told.getLast().level(); }
    }

    /** A player in the level (so what is sent to "them and whoever sees them" reaches them), keeping what they're told. */
    private static Body body(GameTestHelper h, String name, BlockPos at) {
        var profile = new GameProfile(UUID.randomUUID(), name);
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, ClientInformation.createDefault());
        List<BurnPayload> told = new ArrayList<>();
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        p.connection = new ServerGamePacketListenerImpl(p.getServer(), connection, p, CommonListenerCookie.createInitial(profile, false)) {
            @Override public boolean hasChannel(ResourceLocation id) { return true; }
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof BurnPayload burn) told.add(burn);
            }
        };
        Vec3 spot = Vec3.atBottomCenterOf(h.absolutePos(at));
        p.moveTo(spot.x, spot.y, spot.z, 0, 0);
        h.getLevel().addNewPlayer(p);
        return new Body(p, told);
    }

    private static void clean(Body... bodies) {
        for (Body body : bodies) {
            BodyBurn.heal(body.player());
            body.player().serverLevel().removePlayerImmediately(body.player(), Entity.RemovalReason.DISCARDED);
            body.player().connection.getConnection().channel().close();
        }
    }

    /**
     * Clients forget a body they stop seeing, because a burn is only sent as it changes: a player who healed out of
     * sight came back looking burnt for good (Trello). So whoever starts seeing a burnt body is told its burn, a player
     * arriving in another world is told their own again, and a body that healed meanwhile is simply drawn whole.
     */
    @GameTest(template = "rewind_empty", batch = "hazard.burn", timeoutTicks = 200)
    public static void aBurnIsToldAgainWhenTheBodyIsSeenAnewAndGrowsBack(GameTestHelper h) {
        Body burnt = body(h, "burnt", new BlockPos(2, 2, 2)), viewer = body(h, "viewer", new BlockPos(6, 2, 6));
        try {
            BodyBurn.atLeast(burnt.player(), .6F);
            h.assertTrue(burnt.last() == .6F, "The burnt player is told at once: " + burnt.told());
            viewer.told().clear();
            BodyBurn.tracking(new PlayerEvent.StartTracking(viewer.player(), burnt.player()));
            h.assertTrue(viewer.last() == .6F && viewer.told().getLast().entity() == burnt.player().getId(),
                    "Someone who starts seeing them is told how burnt they are: " + viewer.told());
            burnt.told().clear();
            BodyBurn.dimension(new PlayerEvent.PlayerChangedDimensionEvent(burnt.player(), Level.OVERWORLD, Level.NETHER));
            h.assertTrue(burnt.last() == .6F, "Arriving in another world, they are told their own burn again: " + burnt.told());
        } catch (RuntimeException | AssertionError failure) {
            clean(burnt, viewer);
            throw failure;
        }
        // Left alone it grows back (0.6 at 0.004 a tick, after a 30-tick pause): see it start, then make it whole.
        h.runAfterDelay(BodyBurn.SETTLE + 2, () -> {
            try {
                h.assertTrue(BodyBurn.level(burnt.player()) < .6F, "Once nothing burns them, the skin starts growing back");
            } catch (RuntimeException | AssertionError failure) {
                clean(burnt, viewer);
                throw failure;
            }
            BodyBurn.heal(burnt.player());
        });
        h.runAfterDelay(BodyBurn.SETTLE + 4, () -> {
            try {
                h.assertTrue(burnt.last() == 0, "Healed whole, they are told so: " + burnt.told());
                viewer.told().clear();
                BodyBurn.tracking(new PlayerEvent.StartTracking(viewer.player(), burnt.player()));
                h.assertTrue(viewer.told().isEmpty(),
                        "A body that healed out of sight has nothing to tell: the viewer forgot it, so it is drawn whole");
                h.succeed();
            } finally {
                clean(burnt, viewer);
            }
        });
    }
}
