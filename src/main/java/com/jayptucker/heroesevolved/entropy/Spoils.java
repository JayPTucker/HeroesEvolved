package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.newpower.Reserve;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** A piece pulled off somebody whole, or a blade kept from a catch: good for one blow or one throw. Nobody's item; only the shape of one. */
final class Spoils {
    record Spoil(ItemStack look, Stuff stuff, long until) {}
    private static final Map<UUID, Spoil> HELD = new HashMap<>();
    private static final Map<UUID, ServerPlayer> WHO = new HashMap<>();

    private Spoils() {}

    static void take(ServerPlayer p, ItemStack look, Stuff stuff) {
        HELD.put(p.getUUID(), new Spoil(look, stuff, Reserve.now(p) + EntropyGeometry.PIECE_LASTS));
        WHO.put(p.getUUID(), p);
        EntropyService.flag(p, EntropyService.SPOIL, true);
        EntropyService.say(p, "entropy.heroesevolved.spoil");
    }
    static Spoil held(ServerPlayer p) { return HELD.get(p.getUUID()); }
    static Spoil spend(ServerPlayer p) {
        Spoil s = HELD.remove(p.getUUID());
        WHO.remove(p.getUUID());
        if (s != null) EntropyService.flag(p, EntropyService.SPOIL, false);
        return s;
    }
    static void tick(MinecraftServer server) {
        if (HELD.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (ServerPlayer p : java.util.List.copyOf(WHO.values())) { Spoil s = HELD.get(p.getUUID()); if (s != null && now > s.until) spend(p); }
    }
    static void forget(ServerPlayer p) { HELD.remove(p.getUUID()); WHO.remove(p.getUUID()); }
    static void clear() { HELD.clear(); WHO.clear(); }
}
