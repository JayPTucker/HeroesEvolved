package com.jayptucker.heroesevolved.admin;

import net.minecraft.server.level.ServerPlayer;

/** Previews only: whether somebody is being taken along the story, how the last one ended, and what is running where they are. */
public final class JumpPreviewLink {
    private JumpPreviewLink() {}

    public static boolean busy() { return AdminJump.busy(); }
    public static String last() { return AdminJump.last(); }
    /** {@code q} is on the server's list of who is online (its getter is read-only). */
    @SuppressWarnings("unchecked")
    public static void online(ServerPlayer q) {
        try {
            var list = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
            var index = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
            list.setAccessible(true);
            index.setAccessible(true);
            ((java.util.List<ServerPlayer>) list.get(q.getServer().getPlayerList())).add(q);
            ((java.util.Map<java.util.UUID, ServerPlayer>) index.get(q.getServer().getPlayerList())).put(q.getUUID(), q);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    public static String around(ServerPlayer p) {
        String running = AdminStory.running(p.getServer(), p);
        var all = p.getServer().getPlayerList().getPlayers();
        return all.stream().filter(q -> q.level() == p.level() && q.distanceTo(p) < 64).count() + " of " + all.size() + " together, " + p.level().dimension().location().getPath() + " " + p.blockPosition().toShortString() + ", " + (running == null ? "nothing is running." : running);
    }
}
