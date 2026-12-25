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
 * are updated with the latest powers"). One table, so every power has been thought about for every trouble, and a player
 * hears what their own power can do there the first time the trouble's countdown reaches them, as a great meteor teaches
 * ({@code Meteors.teach}).
 * <p>
 * Every power has a row, even one with nothing of its own for any trouble: a power missing from {@link #row} answers
 * {@link #UNDECIDED}, and {@code PowerAnswersGameTests} fails until a new power is decided here. Each line says only what
 * the server does: the tests hold the claims to the code (who calms a storm twice as fast is {@code Overloads.twice}, who
 * shields the village from a blast is {@code NuclearShields.makesShields}, what holds a renegade is {@code Mercy.held}).
 * What player docs say: {@code docs/emergency-band.md}, {@code docs/overloads.md}, {@code docs/gifted-mobs.md}.
 */
public final class PowerAnswers {
    /** The troubles a player is taught about: those with a countdown or a siege that powers change. */
    public static final Set<Trouble> TAUGHT = Set.of(Trouble.MELTDOWN, Trouble.WILDFIRE, Trouble.SUPERCELL, Trouble.BLIZZARD,
            Trouble.RENEGADE, Trouble.SYLAR);
    /** A power nobody has decided about yet (a test fails on it). */
    static final String UNDECIDED = "undecided";

    private PowerAnswers() {}

    /** What {@code power} does about {@code trouble}, or null if it does nothing of its own there. */
    public static String line(ResourceLocation power, Trouble trouble) {
        if (power == null) return null;
        String own = row(power.getPath(), trouble);
        if (own == UNDECIDED) return null;
        // Shield powers hold a meltdown's blast off whoever stands near them (NuclearFallout's wave, NuclearShields.cover).
        if (trouble == Trouble.MELTDOWN && com.jayptucker.heroesevolved.radiation.NuclearShields.makesShields(power)) {
            String shield = "From Power Level 10 your shield holds his blast off you and off anyone of his village within "
                    + Math.round(com.jayptucker.heroesevolved.radiation.NuclearShields.COVER) + " blocks of you.";
            own = own == null ? shield : own + " " + shield;
        }
        // The same shield holds Sylar's clockwork's blast off whoever it covers (SylarUltimatum.harm asks NuclearShields.cover).
        if (trouble == Trouble.SYLAR && com.jayptucker.heroesevolved.radiation.NuclearShields.makesShields(power)) {
            String shield = "From Power Level 10 your shield holds its blast off you and off anyone within "
                    + Math.round(com.jayptucker.heroesevolved.radiation.NuclearShields.COVER) + " blocks of you.";
            own = own == null ? shield : own + " " + shield;
        }
        return own;
    }

    /** Whether {@code power} has a row: every power must. */
    public static boolean decided(ResourceLocation power) {
        return row(power.getPath(), Trouble.MELTDOWN) != UNDECIDED;
    }

    /** What anyone can do, whatever their power. */
    public static String anyone(Trouble trouble) {
        return switch (trouble) {
            case MELTDOWN -> "Anyone can help: carry his village to the green column (sneak and use a villager), stand him in water "
                    + "(his heat builds at half the pace), or switch him off with a Nullifier round or an Ability Dampener. "
                    + "Blows only bring it sooner.";
            case WILDFIRE -> "Anyone can calm them: get within 4 blocks and stay. Fire Resistance gets you through the front, "
                    + "and water puts you out. Carry their village out of the fire's reach. An Ability Dampener ends it, and their gift.";
            case SUPERCELL -> "Anyone can calm them: get into the calm eye (down through its open top, or too fast or too heavy for "
                    + "the wall) and stay within 4 blocks. Get their village indoors or out of its path. An Ability Dampener ends it, and their gift.";
            case BLIZZARD -> "Anyone can calm them: reach them through the whiteout and stay within 4 blocks. A roof, a fire or "
                    + "leather armour keeps the cold off; bring their village in from the open. An Ability Dampener ends it, and their gift.";
            case RENEGADE -> "Anyone can break its Mark: stand beside the one it marks, carry them off, or get them 32 blocks away. "
                    + "At a third of its health it falters: crouch beside it to reach the person inside. "
                    + "Someone with its own power, a telepath or a Mimic reaches them twice as fast.";
            case SYLAR -> "Anyone can stop his clockwork: hold use on it for "
                    + com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.UNDO / com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.TINKER * 4 / 20
                    + " seconds (let go and it winds back), carry it (sneak and use) "
                    + Math.round(com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.CLEAR) + " blocks clear of the bell, drop it in water, "
                    + "or switch it off with an Ability Dampener. Fire and blasts set it off at once; other blows jolt it "
                    + com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.JOLT / 20 + " seconds closer. If he holds someone, the same "
                    + "works are round their neck: hold use on them.";
            default -> null;
        };
    }

    /**
     * The table: each power's own answer to each trouble, or null for none. Lines are written to a player of that power
     * ("you"). A new power gets a case here, even one that answers nothing.
     */
    static String row(String power, Trouble t) {
        return switch (power) {
            case "superspeed" -> switch (t) {
                case MELTDOWN -> "Run a containment run round him (Cyclone beside him): ten seconds of it holds the heat in and he is "
                        + "cool. Wear the whole velocity suit, or the ring burns you away first.";
                case SUPERCELL -> "Run your Cyclone within 24 blocks of it and the counter-wind holds the time left while it turns. "
                        + "At full speed you can run through the wall to them.";
                default -> null;
            };
            case "radiation" -> switch (t) {
                case MELTDOWN -> "Crouch within 3 blocks of him and you draw his heat into yourself: eight seconds and he is cool, "
                        + "though it runs you hot. His heat can't harm you.";
                default -> null;
            };
            case "cryokinesis" -> switch (t) {
                case MELTDOWN -> "Hold Ice Blast on him: the countdown holds while the stream stays on him, and twelve unbroken "
                        + "seconds cool him. Freezing him solid pauses it too.";
                case WILDFIRE -> "Hold Ice Blast on them: the time left holds while the stream stays on them. Freezing them solid holds it too.";
                case SUPERCELL -> "Freeze them solid and the time left holds while the ice lasts.";
                case BLIZZARD -> "The cold can't touch you, you see them through the whiteout, and you calm them twice as fast.";
                case RENEGADE -> "Freeze the renegade solid: held, its Mark can't close on anyone, and you can reach the person inside.";
                case SYLAR -> "Freeze his clockwork solid, or the one wearing it: it stops ticking while the ice holds.";
                default -> null;
            };
            case "time_manipulation" -> switch (t) {
                case MELTDOWN -> "Stop his time (Still World) and his countdown stops while it lasts; inside Between Seconds it runs slow. "
                        + "If he goes off, Rewind puts the crater back, and him with it, still glowing: a second chance.";
                case WILDFIRE, SUPERCELL, BLIZZARD -> "Stop their time (Still World) and the time left stops while it lasts; inside "
                        + "Between Seconds it runs slow.";
                case RENEGADE -> "Stop the renegade's time: held, its Mark can't close on anyone, and you can reach the person inside.";
                case SYLAR -> "Stop his clockwork's time (Still World) and it stops ticking while it lasts; inside Between Seconds it runs slow.";
                default -> null;
            };
            case "hydrokinesis" -> switch (t) {
                case MELTDOWN -> "Soak him: wet, his heat builds at half the pace.";
                case WILDFIRE -> "Water against fire: you calm them twice as fast, and soaked through, their fire builds at half the pace.";
                case SYLAR -> "Soak his clockwork, or the one wearing it, and its works seize for good.";
                default -> null;
            };
            case "telepathy" -> switch (t) {
                case MELTDOWN -> "Within 16 blocks, while you can see him, you ease his mind: his heat builds at half the pace.";
                case WILDFIRE, SUPERCELL -> "You calm them from up to 16 blocks away while you can see them, twice as fast.";
                case BLIZZARD -> "You see them through the whiteout, and calm them from up to 16 blocks away while you can see them, twice as fast.";
                case RENEGADE -> "While it falters, is held or is spent, you reach the person inside from 16 blocks if you can see it, twice as fast.";
                case SYLAR -> "When he gives his ultimatum you hear whether it is true: you know a lie at once.";
                default -> null;
            };
            case "empathic_mimicry" -> switch (t) {
                case WILDFIRE, SUPERCELL, BLIZZARD -> "You take some of it on: you calm them twice as fast.";
                case RENEGADE -> "You reach the person inside twice as fast.";
                default -> null;
            };
            case "pyrokinesis" -> switch (t) {
                case WILDFIRE -> "The fire can't burn you, and you calm them twice as fast.";
                case BLIZZARD -> "Fire against ice: everyone within 5 blocks of you stays warm, and you calm them twice as fast.";
                case SYLAR -> "Keep your fire off his clockwork: heat sets it off at once.";
                default -> null;
            };
            case "flight" -> switch (t) {
                case MELTDOWN -> "Carry his neighbours (sneak and use) and fly them to the green column.";
                case SUPERCELL -> "Its wind can't take you, so fly down into the eye: you calm them twice as fast. Your Tempest within "
                        + "24 blocks of it holds the time left while it turns.";
                case SYLAR -> "Carry his clockwork (sneak and use) and fly it out over the fields: clear of the bell, it goes off out there and the village is spared.";
                default -> null;
            };
            case "phasing" -> switch (t) {
                case SUPERCELL -> "Planted at a full Root (Earth Stamp fills it), or braced in stone, you are too heavy for its wind "
                        + "to lift: walk through the wall to them.";
                case RENEGADE -> "Shackle the renegade in the ground (Earth Shackle) or pin it to a wall with Earth Gauntlet: held, "
                        + "its Mark can't close on anyone, and you can reach the person inside.";
                case SYLAR -> "Shackle his clockwork in the ground (Earth Shackle) or pin it to a wall: held, it stops ticking.";
                default -> null;
            };
            case "invisibility" -> switch (t) {
                case MELTDOWN -> "A force field shelters whoever is inside it from his heat: get his neighbours out without a suit.";
                case RENEGADE -> "Shelter the one it marks in a force field and its Mark breaks; shut the renegade in a bubble and it is held.";
                case SYLAR -> "Shut his clockwork in a bubble: it stops ticking while the bubble holds.";
                default -> null;
            };
            case "telekinesis" -> switch (t) {
                case RENEGADE -> "Grip the renegade: held on your far hand, its Mark can't close on anyone, and you can reach the person inside.";
                case SYLAR -> "Grip his clockwork on your far hand: it stops ticking while you hold it.";
                default -> null;
            };
            case "matter_assembly" -> null;
            case "sonic_resonance" -> switch (t) {
                case BLIZZARD -> "You hear them through the whiteout: a column of pale light shows where they are.";
                case SYLAR -> "You hear his clockwork ticking from " + Math.round(com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.HEAR_SONIC) + " blocks away.";
                default -> null;
            };
            case "electrokinesis" -> switch (t) {
                case RENEGADE -> "Catch the renegade on an Arc Lattice wire and reel it in (Winchline): held on the line, its Mark "
                        + "can't close on anyone, and you can reach the person inside.";
                case SYLAR -> "Strike his clockwork with your power: one shock through its works stops it for good.";
                default -> null;
            };
            case "shapeshifting" -> switch (t) {
                case RENEGADE -> "A zombie's grab (Instinct) holds the renegade: its Mark can't close on anyone, and you can reach the person inside.";
                case SYLAR -> "A zombie's grab (Instinct) holds his clockwork: it stops ticking while you hold on.";
                default -> null;
            };
            case "regeneration" -> switch (t) {
                case MELTDOWN -> "Your body outlasts his heat: carry him away from his village, or his neighbours out, without a suit.";
                default -> null;
            };
            case "aurora" -> switch (t) {
                case RENEGADE -> "Bind the renegade in your Ribbons: tied, its Mark can't close on anyone, and you can reach the "
                        + "person inside.";
                default -> null;
            };
            // Decided: nothing of their own for these troubles (anyone's answers still stand).
            case "quake", "vibe", "power_amplification", "power_absorption", "sunborn", "worldwalking", "redshift",
                 "shade",
                    "overgrowth",
                 "entropy",
                 "duplication",
                 "mirage" -> null;
            case "heavyweight" -> null;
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
