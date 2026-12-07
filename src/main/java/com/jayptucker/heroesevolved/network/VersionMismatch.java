package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.payload.ModdedNetworkQueryComponent;
import org.jetbrains.annotations.Nullable;

/**
 * The one plain message a player sees when a join fails because their Heroes Evolved doesn't match the server's.
 *
 * <p>NeoForge negotiates every channel when a player joins and, on a failure, sends the client a table of every channel
 * that failed (up to two hundred of ours, each with a technical reason). Both sides answer it here:
 * <ul>
 * <li>the server ({@code mixin/NegotiationFailureMixin}) folds our rows into one, {@link #ROW}, that names both builds
 * and says what to do, with English fallback text so a client with an older copy, or none, still reads it;</li>
 * <li>the client ({@code client/MismatchScreens}) recognises our rows, from a server of any age, and shows the message
 * on its own screen when only Heroes Evolved failed, or as one row among other mods' when they failed too.</li>
 * </ul>
 * Other mods' rows are never touched.
 */
public final class VersionMismatch {
    /** The payload registrar's version. Bump it whenever the set of payloads or a codec changes. */
    public static final String NETWORK = "183";
    /** The one row our failures fold into. */
    public static final ResourceLocation ROW = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "version");

    public static final String TITLE = "heroesevolved.multiplayer.mismatch.title";
    public static final String MISMATCH = "heroesevolved.multiplayer.mismatch";
    public static final String MISSING_CLIENT = "heroesevolved.multiplayer.missing_client";
    public static final String MISSING_SERVER = "heroesevolved.multiplayer.missing_server";
    public static final String UNKNOWN = "heroesevolved.multiplayer.unknown";

    private static final String NEGOTIATION = "neoforge.network.negotiation.failure.";
    /** Channels every copy of the mod has had; if the server lacks all of them, it doesn't run Heroes Evolved. */
    private static final List<ResourceLocation> CORE = List.of(
        PlayerPowerSyncPayload.TYPE.id(),
        StaminaPayload.TYPE.id()
    );

    private VersionMismatch() {
    }

    public static boolean ours(ResourceLocation channel) {
        return HeroesEvolved.MOD_ID.equals(channel.getNamespace());
    }

    /** This copy's version from its mods.toml, or "" when it can't be read. */
    public static String modVersion() {
        try {
            return ModList.get().getModContainerById(HeroesEvolved.MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("");
        } catch (RuntimeException | LinkageError e) {
            return "";
        }
    }

    /** "0.1.0 build 180", or "build 180" when the mod version isn't known. */
    public static String label(@Nullable String modVersion, @Nullable String network) {
        String build = network == null || network.isBlank() ? "" : "build " + network;
        if (modVersion == null || modVersion.isBlank()) {
            return build;
        }
        return build.isEmpty() ? modVersion : modVersion + " " + build;
    }

    public static String ownLabel() {
        return label(modVersion(), NETWORK);
    }

    public static Component title() {
        return Component.translatableWithFallback(TITLE, "Heroes Evolved doesn't match this server");
    }

    public static Component mismatch(Object server, Object you) {
        return Component.translatableWithFallback(MISMATCH,
            "Heroes Evolved on this server doesn't match yours (server %s, you %s). This version may not be the right"
                + " one: check for a more up-to-date version of Heroes Evolved.",
            server, you);
    }

    public static Component missingClient(Object server) {
        return Component.translatableWithFallback(MISSING_CLIENT,
            "This server runs Heroes Evolved %s, and you don't have it. Install Heroes Evolved, and check for a more"
                + " up-to-date version so it matches the server's.",
            server);
    }

    public static Component missingServer(Object you) {
        return Component.translatableWithFallback(MISSING_SERVER,
            "This server doesn't run Heroes Evolved, but you do (%s). Join a server that has it, or play without it.",
            you);
    }

    public static Component unknown() {
        return Component.translatableWithFallback(UNKNOWN, "unknown");
    }

    /** The build the client's channels of ours ask for, or null when the client has no Heroes Evolved. */
    public static @Nullable String clientNetwork(
        @Nullable Map<ConnectionProtocol, Set<ModdedNetworkQueryComponent>> clientChannels
    ) {
        if (clientChannels == null) {
            return null;
        }
        for (Collection<ModdedNetworkQueryComponent> channels : clientChannels.values()) {
            for (ModdedNetworkQueryComponent channel : channels) {
                if (ours(channel.id())) {
                    return channel.version() == null ? "" : channel.version();
                }
            }
        }
        return null;
    }

    /**
     * Server side: our failed channels folded into {@link #ROW}, everyone else's left as they are. Returns the same
     * map when none of ours failed.
     */
    public static Map<ResourceLocation, Component> onServer(
        Map<ResourceLocation, Component> failures,
        @Nullable String clientNetwork
    ) {
        if (failures.keySet().stream().noneMatch(VersionMismatch::ours)) {
            return failures;
        }
        Map<ResourceLocation, Component> folded = new HashMap<>();
        failures.forEach((channel, reason) -> {
            if (!ours(channel)) {
                folded.put(channel, reason);
            }
        });
        folded.put(ROW, clientNetwork == null
            ? missingClient(ownLabel())
            : mismatch(ownLabel(), label("", clientNetwork)));
        return folded;
    }

    /** What the client says about the failure, and whether Heroes Evolved was the only mod that failed. */
    public record Explained(Component message, boolean alone) {
    }

    /** Client side: null when none of our channels failed. {@code own} is this copy's label. */
    public static @Nullable Explained onClient(Map<ResourceLocation, Component> failures, String own) {
        boolean any = false;
        boolean alone = true;
        boolean allMissingOnServer = true;
        Object server = null;
        for (Map.Entry<ResourceLocation, Component> failure : failures.entrySet()) {
            if (!ours(failure.getKey())) {
                alone = false;
                continue;
            }
            any = true;
            TranslatableContents reason = translatable(unwrap(failure.getValue()));
            String key = reason == null ? "" : reason.getKey();
            if (key.equals(MISMATCH) || key.equals(MISSING_CLIENT)) {
                // A server with this change already named its own build.
                server = arg(reason, 0);
                allMissingOnServer = false;
            } else if (key.equals(NEGOTIATION + "version.mismatch")) {
                allMissingOnServer = false;
                if (server == null) {
                    server = otherBuild(reason);
                }
            } else if (!key.equals(NEGOTIATION + "missing.client.server")) {
                allMissingOnServer = false;
            }
        }
        if (!any) {
            return null;
        }
        if (allMissingOnServer && failures.keySet().containsAll(CORE)) {
            return new Explained(missingServer(own), alone);
        }
        return new Explained(mismatch(server == null ? unknown() : server, own), alone);
    }

    /** Client side: our rows replaced by one, for NeoForge's table when other mods failed too. */
    public static void fold(Map<ResourceLocation, Component> failures, Component message) {
        failures.keySet().removeIf(VersionMismatch::ours);
        failures.put(ROW, message);
    }

    /** NeoForge wraps a reason as "Channel of mod X failed to connect: reason" when it knows the mod. */
    private static Component unwrap(Component reason) {
        TranslatableContents contents = translatable(reason);
        if (contents != null && contents.getKey().equals(NEGOTIATION + "mod") && contents.getArgs().length > 1
            && contents.getArgs()[1] instanceof Component inner) {
            return inner;
        }
        return reason;
    }

    private static @Nullable TranslatableContents translatable(Component component) {
        return component.getContents() instanceof TranslatableContents contents ? contents : null;
    }

    private static Object arg(TranslatableContents contents, int index) {
        Object[] args = contents.getArgs();
        if (index >= args.length) {
            return unknown();
        }
        Object value = args[index];
        return value instanceof Component component ? component.getString() : String.valueOf(value);
    }

    /** Of the two builds a version mismatch names, the one that isn't ours. */
    private static Object otherBuild(TranslatableContents reason) {
        for (int i = 0; i < reason.getArgs().length; i++) {
            String build = String.valueOf(arg(reason, i));
            if (!build.equals(NETWORK)) {
                return label("", build);
            }
        }
        return unknown();
    }
}
