package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.radio.EmergencyBand.Trouble;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What each power does about each trouble a village calls for help with (Trello #147, December 2026: "make sure villages
 * are updated with the latest powers"). One table, so every power has been thought about, and a player hears what their own
 * power can do there the first time the trouble's countdown reaches them, as a great meteor teaches ({@code Meteors.teach}).
 * A renegade is the one trouble left that powers change; Volume One's were more ({@code docs/volume-one}).
 * <p>
 * Every power has a row, even one with nothing of its own: a power missing from {@link #row} answers {@link #UNDECIDED}, and
 * {@code PowerAnswersGameTests} fails until a new power is decided here. Each line says only what the server does (what holds
 * a renegade is {@code Mercy.held}). What player docs say: {@code docs/emergency-band.md}, {@code docs/gifted-mobs.md}.
 */
public final class PowerAnswers {
    /** The troubles a player is taught about: those with a countdown or a siege that powers change. */
    public static final Set<Trouble> TAUGHT = Set.of(Trouble.RENEGADE);
    /** A power nobody has decided about yet (a test fails on it). */
    static final String UNDECIDED = "undecided";

    private PowerAnswers() {}

    /** What {@code power} does about {@code trouble}, or null if it does nothing of its own there. */
    public static String line(ResourceLocation power, Trouble trouble) {
        String own = power == null || trouble != Trouble.RENEGADE ? null : row(power.getPath());
        return own == UNDECIDED ? null : own;
    }

    /** Whether {@code power} has a row: every power must. */
    public static boolean decided(ResourceLocation power) { return row(power.getPath()) != UNDECIDED; }

    /** What anyone can do, whatever their power. */
    public static String anyone(Trouble trouble) {
        return switch (trouble) {
            case RENEGADE -> "Anyone can break its Mark: stand beside the one it marks, carry them off, or get them 32 blocks away. "
                    + "At a third of its health it falters: crouch beside it to reach the person inside. "
                    + "Someone with its own power, a telepath or a Mimic reaches them twice as fast.";
            default -> null;
        };
    }

    /**
     * The table: each power's own answer to a renegade, or null for none. Lines are written to a player of that power
     * ("you"). A new power gets a case here, even one that answers nothing.
     */
    static String row(String power) {
        return switch (power) {
            case "cryokinesis" -> "Freeze the renegade solid: held, its Mark can't close on anyone, and you can reach the person inside.";
            case "time_manipulation" -> "Stop the renegade's time: held, its Mark can't close on anyone, and you can reach the person inside.";
            case "telepathy" -> "While it falters, is held or is spent, you reach the person inside from 16 blocks if you can see it, twice as fast.";
            case "empathic_mimicry" -> "You reach the person inside twice as fast.";
            case "phasing" -> "Shackle the renegade in the ground (Earth Shackle) or pin it to a wall with Earth Gauntlet: held, "
                    + "its Mark can't close on anyone, and you can reach the person inside.";
            case "invisibility" -> "Shelter the one it marks in a force field and its Mark breaks; shut the renegade in a bubble and it is held.";
            case "telekinesis" -> "Grip the renegade: held on your far hand, its Mark can't close on anyone, and you can reach the person inside.";
            case "electrokinesis" -> "Catch the renegade on an Arc Lattice wire and reel it in (Winchline): held on the line, its Mark "
                    + "can't close on anyone, and you can reach the person inside.";
            case "shapeshifting" -> "A zombie's grab (Instinct) holds the renegade: its Mark can't close on anyone, and you can reach the person inside.";
            case "aurora" -> "Bind the renegade in your Ribbons: tied, its Mark can't close on anyone, and you can reach the person inside.";
            // Decided: nothing of their own (anyone's answer still stands).
            case "superspeed", "radiation", "hydrokinesis", "pyrokinesis", "flight", "matter_assembly", "sonic_resonance", "regeneration",
                    "vibe", "sunborn", "worldwalking", "redshift", "shade", "overgrowth", "entropy", "duplication", "mirage", "heavyweight" -> null;
            default -> UNDECIDED;
        };
    }

    /**
     * Teaches {@code p} about {@code trouble} once ({@code taught} remembers them): their own power's answer, then what anyone
     * can do. Returns the lines sent (none if already taught).
     */
    public static List<String> teach(ServerPlayer p, Trouble trouble, Set<UUID> taught) {
        if (!TAUGHT.contains(trouble) || !taught.add(p.getUUID())) return List.of();
        List<String> lines = new ArrayList<>();
        ResourceLocation power = GiftedMobs.powerOf(p);
        String own = line(power, trouble);
        if (own != null) lines.add(own);
        String all = anyone(trouble);
        if (all != null) lines.add(power != null && own == null ? "Your power has nothing of its own for this. " + all : all);
        for (int i = 0; i < lines.size(); i++)
            p.sendSystemMessage(Component.literal(lines.get(i)).withStyle(i == 0 && own != null ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        return lines;
    }

    /** The id behind a row's name, for tests. */
    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ModAbilities.TELEPATHY_ID.getNamespace(), path); }
}
