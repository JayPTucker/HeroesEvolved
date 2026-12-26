package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.turning.Neighbour;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;

/**
 * Guynorman's radios (docs/volume-two-chapter-one.md, "The radio"): one each at the kitchen table, on a channel of his own,
 * where he, Lily and everyone he gave one to can be heard. Whatever radios they had burned in the fall ({@code newworld/Burning}).
 */
public final class Radios {
    /** His channel: never the emergency band's. (Three figures and two, or the radio mod sets it to nothing the moment somebody carries it.) */
    public static final String FREQUENCY = "096.30";

    private Radios() {}

    /** Whether {@code p} carries one that can hear him: any radio, on his channel. */
    public static boolean has(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (FREQUENCY.equals(EmergencyBand.frequency(p.getInventory().getItem(i)))) return true;
        return FREQUENCY.equals(EmergencyBand.frequency(p.containerMenu.getCarried()));
    }

    /** Whether {@code p} was given one at his table and has none now. */
    public static boolean lost(ServerPlayer p) {
        return Reborn.running(p.server) && Reborn.from(p.server, Beat.PATCHED) && Reborn.waitsFor(p.server, p.getUUID()) && !has(p) && !one().isEmpty();
    }

    /** One of his, or an empty stack without the radio mod. */
    public static ItemStack one() {
        ItemStack radio = EmergencyBand.radio(FREQUENCY);
        if (!radio.isEmpty()) radio.set(DataComponents.ITEM_NAME, Component.translatable("reborn.heroesevolved.radio"));
        return radio;
    }

    /** Hands {@code p} one if they have none. Whether they were given it. */
    public static boolean give(ServerPlayer p) {
        ItemStack radio = has(p) ? ItemStack.EMPTY : one();
        if (radio.isEmpty()) return false;
        if (!p.getInventory().add(radio)) p.drop(radio, false);
        return true;
    }

    /** He says {@code line} over it to each of {@code to}, in the box, out of a crackle. */
    public static void call(Collection<ServerPlayer> to, String line) {
        for (ServerPlayer p : to) {
            crackle(p);
            Speech.voice(p, name(), Neighbour.VOICE, Component.literal(line), false);
        }
    }
    /** Peter's voice over it, and Claire's. */
    static Component peter() { return Component.translatable("reborn.heroesevolved.radio_peter").withStyle(Role.PETER_OLD.color); }
    static Component claire() { return Component.translatable("reborn.heroesevolved.radio_claire").withStyle(Role.CLAIRE_FALLEN.color); }
    public static Component name() { return Component.translatable("reborn.heroesevolved.radio_name").withStyle(Role.GUYNORMAN.color); }

    static void crackle(ServerPlayer p) { p.playNotifySound(ModSounds.REBORN_RADIO.get(), SoundSource.VOICE, .7F, 1); }
}
