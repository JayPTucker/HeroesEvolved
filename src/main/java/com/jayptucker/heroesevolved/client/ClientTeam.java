package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.TeamStatePayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.UUID;

/** What this client knows about its team, for the Team page. The server sends it at login and on every change. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientTeam {
    private static TeamStatePayload state = TeamStatePayload.NONE;
    private static boolean known;
    /** Counts every arrival, so the open page can tell its view went stale. */
    private static int revision;
    private static long receivedAt;

    private ClientTeam() {}

    public static void accept(TeamStatePayload payload) {
        state = payload;
        known = true;
        revision++;
        receivedAt = System.currentTimeMillis();
    }

    /** An invitation's seconds left now, counted down since the state arrived. */
    public static int secondsLeft(TeamStatePayload.Invite invite) {
        return (int) Math.max(0, invite.seconds() - (System.currentTimeMillis() - receivedAt) / 1000);
    }

    public static TeamStatePayload get() { return state; }
    public static boolean known() { return known; }
    public static int revision() { return revision; }

    /** Whether this player is on your team (you included). */
    public static boolean ally(UUID id) {
        if (id == null) return false;
        if (Minecraft.getInstance().player != null && id.equals(Minecraft.getInstance().player.getUUID())) return true;
        for (TeamStatePayload.Member member : state.members()) if (member.id().equals(id)) return true;
        return false;
    }

    /** Whether you have already asked this player. */
    public static boolean invited(UUID id) {
        for (TeamStatePayload.Invite invite : state.outgoing()) if (invite.player().equals(id)) return true;
        return false;
    }

    /** Whether you lead your team. */
    public static boolean leading() {
        if (Minecraft.getInstance().player == null) return false;
        UUID me = Minecraft.getInstance().player.getUUID();
        for (TeamStatePayload.Member member : state.members()) if (member.leader() && member.id().equals(me)) return true;
        return false;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        state = TeamStatePayload.NONE;
        known = false;
        revision++;
    }
}
