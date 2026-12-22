package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Two of the {@link Bearer}'s ten hearts are the blade's for good. The user, December 22, 2026: "Make it to where the
 * space-time user permanently has shards of the sword in their health bar on the 10 hearts. They'd spawn with 8, 2 lost."
 * From the burst in Sylar's last cut on, in every world, through every death and login: as much their maximum health as
 * anything is, so nothing that heals gives them back. Whether someone has them is only ever a question of who the bearer
 * is; the console, which moves the shards, moves these.
 *
 * <p>The mark is the attribute modifier itself, which every client is sent anyway: {@link #in} answers on both sides, and
 * {@code client/SteelHeartsHud} draws the steel where the hearts were. It is never saved (a world that loses the mod would
 * keep eight hearts for ever), so it is put back whenever the body is a new one, and looked over once a second.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SteelHearts {
    public static final int HEARTS = 2;
    /** The same, in health. */
    public static final int HEALTH = 2 * HEARTS;
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "steel_hearts");
    /** A small creature's shape keeps this much of its own, or all it has if that is less. */
    private static final int SMALL = 4;

    private SteelHearts() {}

    /** Whether two of {@code p}'s hearts are steel (either side). */
    public static boolean in(Player p) {
        var health = p.getAttribute(Attributes.MAX_HEALTH);
        return health != null && health.hasModifier(ID);
    }

    /** Puts them in {@code p}, or takes them out, by whether they bear the blade. */
    public static void settle(ServerPlayer p) {
        var health = p.getAttribute(Attributes.MAX_HEALTH);
        if (health == null || Bearer.is(p) == health.hasModifier(ID)) return;
        if (health.hasModifier(ID)) health.removeModifier(ID);
        else health.addTransientModifier(new AttributeModifier(ID, -HEALTH, AttributeModifier.Operation.ADD_VALUE));
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    static void settle(MinecraftServer server) { for (ServerPlayer p : server.getPlayerList().getPlayers()) settle(p); }

    /**
     * What the maximum health of a shape should be set to so that the steel, taken off it like anything else, leaves a small
     * creature something to stand on: a shape of {@code health} on {@code p}.
     */
    public static double shape(ServerPlayer p, double health) { return in(p) ? Math.max(health, Math.min(health, SMALL) + HEALTH) : health; }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) { if (event.getServer().getTickCount() % 20 == 0) settle(event.getServer()); }

    @SubscribeEvent(priority = EventPriority.HIGH) public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) settle(p); }

    /** They get up with eight, not with ten and then eight. */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void respawned(PlayerEvent.PlayerRespawnEvent event) { if (event.getEntity() instanceof ServerPlayer p) settle(p); }
}
