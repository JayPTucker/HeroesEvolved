package com.jayptucker.heroesevolved.client.conjure;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.conjure.Element;
import com.jayptucker.heroesevolved.conjure.Imbue;
import com.jayptucker.heroesevolved.network.ConjurePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.BlockTags;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** What every body this client can see is coated in and wearing, from {@link ConjurePayload}. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientConjure {
    private ClientConjure() {}

    /** One body's state: the coat's element (null none) and when it was laid; the armour's element and pieces, and when
     *  Mountain Armor roused it (-1 not). */
    public record State(Element coat, long coatSince, Element armor, long[] formed, float[] left, long roused) {
        public boolean has(int piece) { return armor != null && formed[piece] >= 0; }
    }

    private static final Map<Integer, State> STATES = new ConcurrentHashMap<>();

    public static void update(ConjurePayload payload) {
        Element coat = Element.byId(payload.coat()), armor = Element.byId(payload.armor());
        if (coat == null && armor == null) STATES.remove(payload.entity());
        else STATES.put(payload.entity(), new State(coat, payload.coatSince(), armor, payload.formed(), payload.left(), payload.roused()));
    }

    public static State state(int entity) { return STATES.get(entity); }

    public static Element coat(int entity) {
        State s = STATES.get(entity);
        return s == null ? null : s.coat();
    }

    public static boolean any() { return !STATES.isEmpty(); }

    public static void clear() { STATES.clear(); }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }

    /** The client's half of a coat's digging speed, so the crack grows as fast as the server breaks the block. */
    @SubscribeEvent
    public static void dig(PlayerEvent.BreakSpeed event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player) return;
        Element e = coat(player.getId());
        if (e == null) return;
        float k = e == Element.CHARGE ? Imbue.CHARGE_DIG : e == Element.STONE && event.getState().is(BlockTags.MINEABLE_WITH_PICKAXE) ? Imbue.STONE_DIG : 1;
        if (k != 1) event.setNewSpeed(event.getNewSpeed() * k);
    }
}
