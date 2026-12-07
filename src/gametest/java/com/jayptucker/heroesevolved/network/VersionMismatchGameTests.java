package com.jayptucker.heroesevolved.network;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.negotiation.NegotiableNetworkComponent;
import net.neoforged.neoforge.network.negotiation.NetworkComponentNegotiator;
import net.neoforged.neoforge.network.payload.ModdedNetworkQueryComponent;

/**
 * A join that fails on Heroes Evolved's channels reads as one plain message ({@link VersionMismatch}): the failures are
 * NeoForge's own, made by its negotiator from channel lists like a real join's, and other mods' rows stay untouched.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class VersionMismatchGameTests {
    private static final ResourceLocation OTHER = ResourceLocation.fromNamespaceAndPath("othermod", "sync");

    private static List<NegotiableNetworkComponent> ours(String build, boolean core, String... extra) {
        List<NegotiableNetworkComponent> list = new ArrayList<>();
        if (core) {
            list.add(channel(PlayerPowerSyncPayload.TYPE.id(), build));
            list.add(channel(StaminaPayload.TYPE.id(), build));
        }
        for (String path : extra) {
            list.add(channel(ResourceLocation.fromNamespaceAndPath("heroesevolved", path), build));
        }
        return list;
    }

    private static NegotiableNetworkComponent channel(ResourceLocation id, String version) {
        return new NegotiableNetworkComponent(id, version, Optional.of(PacketFlow.CLIENTBOUND), false);
    }

    private static Map<ResourceLocation, Component> negotiate(
        List<NegotiableNetworkComponent> server,
        List<NegotiableNetworkComponent> client
    ) {
        return new HashMap<>(NetworkComponentNegotiator.negotiate(server, client).failureReasons());
    }

    private static String key(Component component) {
        return component.getContents() instanceof TranslatableContents t ? t.getKey() : "";
    }

    private static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) {
            h.fail(what);
        }
    }

    @GameTest(template = "rewind_empty")
    public static void ourFailuresReadAsOnePlainMessage(GameTestHelper h) {
        String own = VersionMismatch.label("0.1.0", VersionMismatch.NETWORK);

        // A different build on each side: NeoForge names every channel; the server folds ours into one row.
        Map<ResourceLocation, Component> raw = negotiate(
            ours(VersionMismatch.NETWORK, true, "conjure"), ours("179", true, "conjure"));
        check(h, raw.size() == 3, "NeoForge should fail all three channels, got " + raw.keySet());
        Map<ResourceLocation, Component> fromServer = VersionMismatch.onServer(raw, "179");
        check(h, fromServer.keySet().equals(Set.of(VersionMismatch.ROW)), "server rows " + fromServer.keySet());
        Component row = fromServer.get(VersionMismatch.ROW);
        check(h, key(row).equals(VersionMismatch.MISMATCH), "server row " + key(row));
        check(h, row.getString().contains("you build 179") && row.getString().contains("more up-to-date"),
            "server row reads " + row.getString());

        // The client rebuilds it with its own full version, and alone, so it gets a screen of its own.
        VersionMismatch.Explained explained = VersionMismatch.onClient(fromServer, own);
        check(h, explained != null && explained.alone(), "a server-folded row should be explained alone");
        check(h, explained.message().getString().contains("you " + own), "client reads " + explained.message().getString());

        // An older server sends NeoForge's raw rows: the client still names the server's build.
        VersionMismatch.Explained old = VersionMismatch.onClient(
            negotiate(ours("179", true, "conjure"), ours(VersionMismatch.NETWORK, true, "conjure")), own);
        check(h, old != null && key(old.message()).equals(VersionMismatch.MISMATCH), "old server not explained");
        check(h, old.message().getString().contains("server build 179"), "old server reads " + old.message().getString());

        // A newer client against an older server with fewer payloads: only the new channel is missing there.
        VersionMismatch.Explained fewer = VersionMismatch.onClient(
            negotiate(ours("179", true), ours("179", true, "brand_new")), own);
        check(h, fewer != null && key(fewer.message()).equals(VersionMismatch.MISMATCH),
            "a channel missing on the server should read as a mismatch");

        // A server without Heroes Evolved: every channel of ours is missing there.
        VersionMismatch.Explained none = VersionMismatch.onClient(
            negotiate(List.of(), ours(VersionMismatch.NETWORK, true, "conjure")), own);
        check(h, none != null && key(none.message()).equals(VersionMismatch.MISSING_SERVER),
            "server without the mod reads " + (none == null ? "nothing" : none.message().getString()));

        // A client without Heroes Evolved: the server says which version it runs.
        Map<ResourceLocation, Component> noClient = VersionMismatch.onServer(
            negotiate(ours(VersionMismatch.NETWORK, true), List.of()),
            VersionMismatch.clientNetwork(Map.of(ConnectionProtocol.PLAY, Set.of(
                new ModdedNetworkQueryComponent(OTHER, "1", Optional.empty(), false)))));
        check(h, key(noClient.get(VersionMismatch.ROW)).equals(VersionMismatch.MISSING_CLIENT),
            "client without the mod reads " + noClient);
        h.succeed();
    }

    @GameTest(template = "rewind_empty")
    public static void otherModsFailuresAreLeftAlone(GameTestHelper h) {
        String own = VersionMismatch.label("0.1.0", VersionMismatch.NETWORK);

        // Only another mod failed: nothing changes on either side.
        Map<ResourceLocation, Component> theirs = negotiate(
            List.of(channel(OTHER, "2")), List.of(channel(OTHER, "1")));
        check(h, VersionMismatch.onServer(theirs, VersionMismatch.NETWORK) == theirs, "server changed another mod's failure");
        check(h, VersionMismatch.onClient(theirs, own) == null, "client explained another mod's failure");

        // Both failed: ours fold into one row beside theirs, which keeps its own reason.
        List<NegotiableNetworkComponent> server = new ArrayList<>(ours(VersionMismatch.NETWORK, true, "conjure"));
        server.add(channel(OTHER, "2"));
        List<NegotiableNetworkComponent> client = new ArrayList<>(ours("179", true, "conjure"));
        client.add(channel(OTHER, "1"));
        Map<ResourceLocation, Component> both = negotiate(server, client);
        Component otherReason = both.get(OTHER);
        Map<ResourceLocation, Component> fromServer = VersionMismatch.onServer(both, "179");
        check(h, fromServer.keySet().equals(Set.of(VersionMismatch.ROW, OTHER)), "server rows " + fromServer.keySet());
        check(h, fromServer.get(OTHER).equals(otherReason), "another mod's reason changed");
        VersionMismatch.Explained explained = VersionMismatch.onClient(fromServer, own);
        check(h, explained != null && !explained.alone(), "with another mod failing, ours is not alone");

        // An older server's raw rows: the client folds its own rows the same way.
        Map<ResourceLocation, Component> raw = new HashMap<>(both);
        VersionMismatch.Explained rawExplained = VersionMismatch.onClient(raw, own);
        VersionMismatch.fold(raw, rawExplained.message());
        check(h, raw.keySet().equals(Set.of(VersionMismatch.ROW, OTHER)) && raw.get(OTHER).equals(otherReason),
            "client fold " + raw.keySet());
        h.succeed();
    }
}
