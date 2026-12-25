package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminService;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * An operator's request from the admin menu. The server re-checks
 * permission for every request; the client is never trusted.
 */
public record AdminActionPayload(
        Action action,
        UUID target,
        String argument,
        int value
) implements CustomPacketPayload {
    public enum Action {
        OPEN,
        REFRESH,
        // (This and GIVE_DORMANT_POWER: value 1 lets them have it beside whoever has it already; 0 is refused then.)
        GIVE_POWER,
        REMOVE_POWER,
        AWAKEN,
        SET_LEVEL,
        ADD_MASTERY,
        RESET_PROGRESS,
        REFILL_ENERGY,
        TOGGLE_UNLIMITED_ENERGY,
        RESET_COOLDOWNS,
        FULL_HEAL,
        START_ECLIPSE,
        STOP_ECLIPSE,
        // Added for the events tab; new actions go last so the ordinals above never move.
        ECLIPSE_TOTALITY,
        SYLAR_TICKET,
        SYLAR_NEXT,
        SYLAR_FIGHT,
        SYLAR_DISMISS,
        MELTDOWN_START,
        MELTDOWN_CANCEL,
        RAID_START,
        GIVE_RADIO,
        TELEPORT_TO,
        GIVE_DORMANT_POWER,
        TOGGLE_GOD_MODE,
        BRING_HERE,
        INCIDENT_AWAKENING,
        INCIDENT_RENEGADE,
        INCIDENT_GUARDIAN,
        INCIDENT_MELTDOWN,
        RAID_STOP,
        SKIP_TO_POD,
        EVENT_START,
        EVENT_CANCEL,
        CANCEL_ALL_EVENTS,
        SET_ATTENTION,
        CANCEL_INTRO,
        RESET_GUIDANCE,
        GIVE_SURVIVOR_JOURNAL,
        REMOVE_FROM_TEAM,
        // Offline players and builds (December 2026). Toggles also take a value now: 0 flips, 1 on, 2 off.
        /** Drops a waiting edit for an offline player: {@code value} is its place in the list, or -1 for all. */
        CANCEL_PENDING,
        /** Chooses the class whose role is {@code argument} (offense, defense or support). */
        SET_CLASS,
        RESPEC_SKILLS,
        RESET_LOADOUT,
        ADD_TRAINING,
        RESET_RANKS,
        /** Takes {@code value} skill points away; a negative value gives taken points back. */
        TAKE_SKILL_POINTS,
        /**
         * A full respec: {@code argument} is a power id, "all" for every tree they have, or "" for the power they hold;
         * {@code value} 1 clears the class too (0 keeps it). Points earned stay to be spent again.
         */
        RESET_SKILL_TREE,
        /** An empath's copied set: {@code argument} is its power id, {@code value} the Set Level to put it at. */
        MIMIC_SET_LEVEL,
        /** An empath's copied set back to Set Level 1, with an empty tree and no class ({@code argument}: its power id). */
        MIMIC_SET_RESET,
        /** An empath's copied set's skills and class refunded, its Set Level kept ({@code argument}: its power id). */
        MIMIC_SET_RESET_TREE,
        /** Clears a body's Formula history: blood order back to its start, no tolerance, no wait between doses. */
        RESET_FORMULA,
        /** Gives a body the Shanti strain (formula/ShantiService), as a thrown vial would. */
        SHANTI_INFECT,
        /** Cures a body of the Shanti strain, with the cure's protection after. */
        SHANTI_CURE,
        /** Moves a body's Shanti strain on to its next stage (silence, then loss). */
        SHANTI_WORSEN,
        /** Gives back a stolen power (absorption/AbsorptionService): what this player holds, or theirs from whoever holds it. */
        ABSORPTION_RETURN,
        /** Lets the one-of-a-kind relics (item/Relics: Hiro's sword, the Haitian's necklace) be found again. */
        RESET_RELICS,
        // Today's everyday Mastery counts in full again (progression/MasteryService.freshDay).
        FRESH_DAY,
        /**
         * Marks a Journal objective done as if earned (its FTB Quests quest with it): {@code argument} is its id, or "all".
         * The reward waits to be claimed in the Journal or the quest book.
         */
        COMPLETE_OBJECTIVE,
        /**
         * Who gets which of the new world's powers (newpower/Choices), for a player who is here or not, at once:
         * sets the power whose id is {@code argument} for them.
         */
        NEW_POWER_SET,
        /** Marks them to be dealt the main four before anyone unmarked: {@code value} 0 flips, 1 marks, 2 unmarks. */
        NEW_POWER_MARK,
        /** Nothing is set for them any more, and they aren't marked. */
        NEW_POWER_CLEAR,
        /** Nothing is set for anyone, and nobody is marked. */
        NEW_POWER_CLEAR_ALL,
        /**
         * Puts the story at the line whose id is {@code argument} (admin/AdminLayout; "reveal:cut" is its stop "cut"), for the
         * selected player: {@code value} 0 only asks what that would do (the answer comes back in the menu's state), 1 changes
         * the story alone, 2 takes them there, 3 takes everyone online, and 4 stops whoever is on the way (admin/AdminJump).
         */
        STORY_GO,
        /**
         * Who Chapter One waits for (reborn/Reborn.cast): takes the player whose id is {@code argument} off the list, or
         * with {@code value} 1 puts them back. They needn't be here, nor be the one selected.
         */
        STORY_WAIT,
        /**
         * Moves the power of {@code target}, who is here or not, to the player whose id is {@code argument}, who is
         * ({@code admin/PowerMove}). At once, either way.
         */
        MOVE_POWER,
        /** Opens what {@code target} carries and wears in front of the admin, to take from ({@code admin/PlayerItemsMenu}). */
        OPEN_INVENTORY
    }

    public static final Type<AdminActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(
                    HeroesEvolved.MOD_ID,
                    "admin_action"
            ));

    private static final StreamCodec<RegistryFriendlyByteBuf, Action>
            ACTION_CODEC = ByteBufCodecs.VAR_INT.map(
                    index -> {
                        Action[] actions = Action.values();
                        if (index < 0 || index >= actions.length) {
                            throw new IllegalArgumentException(
                                    "Unknown admin action: " + index
                            );
                        }
                        return actions[index];
                    },
                    Action::ordinal
            ).cast();

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            AdminActionPayload
    > STREAM_CODEC = StreamCodec.composite(
            ACTION_CODEC,
            AdminActionPayload::action,
            UUIDUtil.STREAM_CODEC.cast(),
            AdminActionPayload::target,
            ByteBufCodecs.stringUtf8(256).cast(),
            AdminActionPayload::argument,
            ByteBufCodecs.VAR_INT.cast(),
            AdminActionPayload::value,
            AdminActionPayload::new
    );

    public static AdminActionPayload of(Action action, UUID target) {
        return new AdminActionPayload(action, target, "", 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(
            AdminActionPayload payload,
            IPayloadContext context
    ) {
        if (context.player() instanceof ServerPlayer player) {
            // (The console reaches through force fields: what it does is nobody's doing.)
            com.jayptucker.heroesevolved.forcefield.Act.nobody(() -> AdminService.handle(player, payload));
        }
    }
}
