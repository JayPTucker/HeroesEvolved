package com.jayptucker.heroesevolved.radio;

import com.codinglitch.simpleradio.ServerSimpleRadioApi;
import com.codinglitch.simpleradio.SimpleRadioApi;
import com.codinglitch.simpleradio.central.Frequency;
import com.codinglitch.simpleradio.central.WorldlyPosition;
import com.codinglitch.simpleradio.routers.Receiver;
import com.codinglitch.simpleradio.routers.Transmitter;
import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The one place that speaks to Simple Radio (CodinGlitch). It has no published API, so this uses its internal radio
 * network: a frequency has transmitters and receivers, and a transmitter takes raw audio. Every call here is guarded:
 * if Simple Radio changes and something here breaks, it logs once and the caller falls back to subtitles alone.
 */
final class RadioLink {
    private static boolean broken;

    private RadioLink() {}

    static boolean available() { return !broken; }

    private static void fail(String what, Throwable t) {
        if (!broken) HeroesEvolved.LOGGER.warn("Simple Radio link failed ({}); distress calls fall back to subtitles", what, t);
        broken = true;
    }

    private static Frequency band(String frequency) { return band(frequency, false); }

    private static Frequency band(String frequency, boolean am) {
        return ServerSimpleRadioApi.getInstance().frequencies().getOrCreate(frequency,
                am ? Frequency.Modulation.AMPLITUDE : Frequency.Modulation.FREQUENCY);
    }

    /** A transmitter on {@code frequency} (FM) at {@code at}, or null if the radio network can't be reached. */
    static Object open(ServerLevel level, BlockPos at, UUID id, String frequency) { return open(level, at, id, frequency, false); }

    /** A transmitter on {@code frequency} (AM if {@code am}) at {@code at}, or null if the radio network can't be reached. */
    static Object open(ServerLevel level, BlockPos at, UUID id, String frequency, boolean am) {
        if (broken) return null;
        try {
            Transmitter made = band(frequency, am).addTransmitter(id, WorldlyPosition.of(at, level));
            typed(made);
            return made;
        } catch (Throwable t) {
            fail("open", t);
            return null;
        }
    }

    /** Pushes 48 kHz mono audio into a transmitter; the radio mod frames it and sends it to every tuned radio in range. */
    static void push(Object transmitter, short[] samples) {
        if (broken || !(transmitter instanceof Transmitter t)) return;
        try {
            // A transmitter with no frequencing type has no power: Simple Radio throws on it as soon as anyone is tuned in.
            if (!typed(t)) return;
            t.push(samples);
        } catch (Throwable e) {
            fail("push", e);
        }
    }

    /**
     * Gives a transmitter Simple Radio's own transmitter-block type, which sets how far it carries. One added by position
     * has none, and the first push toward a tuned radio then failed inside Simple Radio and switched this link off for
     * the session (December 2026), so the emergency band never reached a real radio.
     */
    private static boolean typed(Transmitter t) {
        if (t == null) return false;
        if (t.getFrequencingType() != null) return true;
        var type = com.codinglitch.simpleradio.core.registry.SimpleRadioFrequencing.TRANSMITTER;
        if (type == null) type = com.codinglitch.simpleradio.core.registry.FrequencingRegistry.get(
                ResourceLocation.fromNamespaceAndPath("simpleradio", "transmitter"));
        if (type == null) return false;
        t.frequencingType(type);
        return true;
    }

    static void close(String frequency, UUID id) { close(frequency, false, id); }

    static void close(String frequency, boolean am, UUID id) {
        if (broken) return;
        try {
            band(frequency, am).removeTransmitter(id);
        } catch (Throwable t) {
            fail("close", t);
        }
    }

    /** A radio's tuning: its frequency, and whether it is AM. */
    record Tuning(String frequency, boolean am) {}

    /**
     * What the first tuned radio {@code p} carries is tuned to (hands first, then the rest of the inventory), or null if
     * they carry none with a frequency set (or the radio mod's components can't be read).
     */
    static Tuning tuning(Player p) {
        if (broken) return null;
        try {
            var inventory = p.getInventory();
            List<ItemStack> order = new ArrayList<>();
            order.add(p.getMainHandItem());
            order.add(p.getOffhandItem());
            for (int i = 0; i < inventory.getContainerSize(); i++) order.add(inventory.getItem(i));
            for (ItemStack stack : order) {
                if (stack.isEmpty()) continue;
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (!"simpleradio".equals(id.getNamespace()) || !RADIO_ITEMS.contains(id.getPath())) continue;
                String frequency = stack.get(com.codinglitch.simpleradio.core.SimpleRadioComponents.FREQUENCY);
                if (frequency == null || frequency.isBlank()) continue;
                Frequency.Modulation modulation = stack.get(com.codinglitch.simpleradio.core.SimpleRadioComponents.MODULATION);
                return new Tuning(frequency, modulation == Frequency.Modulation.AMPLITUDE);
            }
        } catch (Throwable t) {
            fail("tuning", t);
        }
        return null;
    }

    /**
     * Where everything tuned to {@code frequency} is listening: a radio someone holds (its owner) or a radio block. Each
     * entry is the listening entity (or null) and its position.
     */
    static List<Listening> listeners(ServerLevel level, String frequency) {
        List<Listening> out = new ArrayList<>();
        if (broken) return out;
        try {
            for (Receiver r : band(frequency).getReceivers()) {
                if (r == null || !r.isValid()) continue;
                Entity owner = r.getOwner();
                WorldlyPosition at = r.getPosition() != null ? r.getPosition() : r.getLocation();
                if (owner != null && owner.level() == level) out.add(new Listening(owner, owner.position()));
                else if (at != null && at.level == level) out.add(new Listening(null, new Vec3(at.x, at.y, at.z)));
            }
        } catch (Throwable t) {
            fail("listeners", t);
        }
        return out;
    }

    record Listening(Entity holder, Vec3 at) {}

    /** Simple Radio's items that receive: carrying one, on any frequency, is having a radio. */
    static final Set<String> RADIO_ITEMS = Set.of("radio", "receiver", "transceiver", "walkie_talkie", "spuddie_talkie");

    /**
     * Whether {@code p} carries a radio anywhere on them (hands, inventory, armour slots), tuned or not. Asked by item id,
     * not Simple Radio's classes, so it still answers if the radio mod's API has changed.
     */
    public static boolean carriesRadio(Player p) {
        var inventory = p.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if ("simpleradio".equals(id.getNamespace()) && RADIO_ITEMS.contains(id.getPath())) return true;
        }
        return false;
    }

    /** Whether {@code stack} is one of those. */
    static boolean isRadio(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return "simpleradio".equals(id.getNamespace()) && RADIO_ITEMS.contains(id.getPath());
    }

    /** What {@code stack} is tuned to, or "" if it isn't a radio or isn't tuned. */
    static String frequency(ItemStack stack) {
        if (broken || !isRadio(stack)) return "";
        try {
            String f = stack.get(com.codinglitch.simpleradio.core.SimpleRadioComponents.FREQUENCY);
            return f == null ? "" : f;
        } catch (Throwable t) {
            fail("frequency", t);
            return "";
        }
    }

    private static boolean unknown;

    /**
     * Makes sure the frequency {@code stack} is tuned to exists on this side before the handset is used ({@link RadioHands}):
     * Simple Radio's {@code TransceiverItem.begin} and {@code end} throw when it doesn't. One nobody is on is thrown away again
     * by Simple Radio within a second. A failure here says nothing about the network calls go out on, so it leaves
     * {@link #broken} alone.
     */
    static void known(ItemStack stack, boolean client) {
        if (unknown || stack.isEmpty() || !isRadio(stack)) return;
        try {
            String frequency = stack.get(com.codinglitch.simpleradio.core.SimpleRadioComponents.FREQUENCY);
            Frequency.Modulation modulation = stack.get(com.codinglitch.simpleradio.core.SimpleRadioComponents.MODULATION);
            if (frequency != null && modulation != null) SimpleRadioApi.getInstance(client).frequencies().getOrCreate(frequency, modulation);
        } catch (Throwable t) {
            unknown = true;
            HeroesEvolved.LOGGER.warn("Simple Radio's frequencies can't be looked after; a handset used the moment it is tuned may fail", t);
        }
    }

    /** A walkie-talkie already tuned to {@code frequency} (FM), or an empty stack if the radio mod can't make one. */
    static net.minecraft.world.item.ItemStack tuned(String frequency) {
        try {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("simpleradio", "walkie_talkie"));
            if (item == net.minecraft.world.item.Items.AIR) return net.minecraft.world.item.ItemStack.EMPTY;
            var stack = new net.minecraft.world.item.ItemStack(item);
            stack.set(com.codinglitch.simpleradio.core.SimpleRadioComponents.FREQUENCY, frequency);
            stack.set(com.codinglitch.simpleradio.core.SimpleRadioComponents.MODULATION, Frequency.Modulation.FREQUENCY);
            return stack;
        } catch (Throwable t) {
            fail("tuned", t);
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
    }
}
