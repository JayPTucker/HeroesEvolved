package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityActionDefinition;
import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilityActivationType;
import com.jayptucker.heroesevolved.ability.AbilityDefinition;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.time.Folds;
import com.jayptucker.heroesevolved.time.Holds;
import com.jayptucker.heroesevolved.time.Rewrites;
import com.jayptucker.heroesevolved.time.SecondSelf;
import com.jayptucker.heroesevolved.time.TimeMoves;
import com.jayptucker.heroesevolved.time.TimeSlowService;
import com.jayptucker.heroesevolved.time.Trades;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

public final class TimeManipulationAbility implements Ability {
    private static final AbilityDefinition DEFINITION =
            new AbilityDefinition(
                    0,
                    0,
                    5,
                    AbilityActivationType.INSTANT
            );

    private static final AbilityAction BLINK = new BlinkAction();

    private static final AbilityAction TIME_SLOW = new TimeSlowAction();

    /** Freeze (Still World): no key of its own since Trello #271; Shift + H performs it, priced by its own row. */
    private static final AbilityAction TIME_STOP = new TimeStopAction();

    private static final AbilityAction TRADE_PLACES = new TradePlacesAction();

    private static final AbilityAction SECOND_SELF = new SecondSelfAction();

    /**
     * Rewrite the Moment (from Power Level 3): the recorded local timeline, blocks and creatures and all, on the dial; or, by how the key
     * was pressed, only a part of it ({@code time/Rewrites}), which is priced as {@link #REWIND_SELF}. A whole one costs a full tank
     * (Shift overexerts when short) and recovers slowly.
     */
    private static final AbilityAction REWIND = new AbilityAction() {
        private final AbilityActionDefinition definition = new AbilityActionDefinition(
                com.jayptucker.heroesevolved.time.TimeRewindService.REWIND_ID, "action.heroesevolved.time_rewind", Rewrites.OPENS, 0, 0);
        @Override public AbilityActionDefinition definition() { return definition; }
        @Override public int energyCost(int level) { return HeroesEvolvedConfig.COMMON.timeRewindEnergyCost.get(); }
        @Override public int cooldownTicks(int level) { return com.jayptucker.heroesevolved.time.TimeRewindService.cooldownTicks(level); }
        @Override public AbilityAction priced(AbilityUseContext context) { return Rewrites.way(context) == Rewrites.Way.WORLD ? this : REWIND_SELF; }
        @Override public boolean followUp(AbilityUseContext context) { return TimeMoves.down(context, TimeMoves.Move.REWIND); }
        @Override public boolean canUse(AbilityUseContext context) { return Rewrites.canUse(context); }
        // The press starts the dial (time/TimeRewindDial): a tap folds back fifteen seconds when the key comes up,
        // a hold winds from five to thirty. The press pays the tap's price; the fold settles the difference.
        @Override public AbilityActivationResult activate(AbilityUseContext context) {
            ServerPlayer player = context.player();
            if (Rewrites.way(context) != Rewrites.Way.WORLD) return Rewrites.press(context) ? AbilityActivationResult.SUCCESS : AbilityActivationResult.REJECTED;
            Rewrites.looking(player);
            int paid = com.jayptucker.heroesevolved.ability.service.AbilityUseService.chargedEnergy(player, context.abilityId(), this, context);
            int cooldown = com.jayptucker.heroesevolved.ability.service.AbilityUseService.chargedCooldown(player, context.abilityId(), this, context);
            boolean overexerted = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getEnergy(player) < paid;
            com.jayptucker.heroesevolved.time.TimeRewindDial.press(player, paid, cooldown, overexerted);
            return AbilityActivationResult.SUCCESS;
        }
        @Override public void release(AbilityUseContext context) {
            TimeMoves.up(context.player(), TimeMoves.Move.REWIND);
            com.jayptucker.heroesevolved.time.TimeRewindDial.release(context.player());
        }
    };

    /** Only a part of what happened: the fall, the road, you, or them. No key of its own; it prices {@link #REWIND}'s other presses. */
    private static final AbilityAction REWIND_SELF = new AbilityAction() {
        private final AbilityActionDefinition definition = new AbilityActionDefinition(
                ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_rewind_self"), "action.heroesevolved.time_rewind_self", Rewrites.OPENS, 26, 400);
        @Override public AbilityActionDefinition definition() { return definition; }
        @Override public boolean canUse(AbilityUseContext context) { return Rewrites.canUse(context); }
        @Override public AbilityActivationResult activate(AbilityUseContext context) {
            return Rewrites.press(context) ? AbilityActivationResult.SUCCESS : AbilityActivationResult.REJECTED;
        }
    };

    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, BLINK,
            AbilitySlot.SECONDARY, TIME_SLOW,
            AbilitySlot.TERTIARY, TRADE_PLACES,
            AbilitySlot.QUATERNARY, REWIND,
            AbilitySlot.QUINARY, SECOND_SELF
    );

    @Override
    public AbilityDefinition definition() {
        return DEFINITION;
    }

    @Override
    public Map<AbilitySlot, AbilityAction> actions() {
        return ACTIONS;
    }

    /** Freeze rides on H with Shift (Trello #271), and a part of a rewind on its key: listed so the balance review prices them. */
    @Override
    public Map<AbilitySlot, AbilityAction> modes() {
        return Map.of(AbilitySlot.SECONDARY, TIME_STOP, AbilitySlot.QUATERNARY, REWIND_SELF);
    }

    @Override
    public boolean canUse(AbilityUseContext context) {
        return false;
    }

    @Override
    public AbilityActivationResult activate(AbilityUseContext context) {
        return AbilityActivationResult.REJECTED;
    }

    @Override
    public void onRevoked(AbilityUseContext context) {
        SpaceTimeService.forget(context.player());
        TimeSlowService.stop(context.player());
        TimeStopService.stop(context.player());
        com.jayptucker.heroesevolved.time.TimeRewindService.forget(context.player());
        com.jayptucker.heroesevolved.time.SecondSelf.stop(context.player());
        TimeMoves.forget(context.player());
    }

    @Override
    public void onAwaken(AbilityUseContext context) {
        // Time Manipulation first awakens as a defensive reflex: the world
        // around the player slows before they consciously control the power.
        // A danger awakening stops time outright instead (intro/TimeAwakening).
        if (com.jayptucker.heroesevolved.intro.TimeAwakening.claims(context.player())) return;
        TimeSlowService.start(context.player(), context.abilityLevel());
    }

    private static final class BlinkAction implements AbilityAction {
        private static final AbilityActionDefinition DEFINITION =
                new AbilityActionDefinition(
                        ResourceLocation.fromNamespaceAndPath(
                                HeroesEvolved.MOD_ID,
                                "time_blink"
                        ),
                        "action.heroesevolved.time_blink",
                        1,
                        0,
                        0
                );

        @Override
        public AbilityActionDefinition definition() {
            return DEFINITION;
        }

        @Override
        public int energyCost(int powerLevel) {
            return HeroesEvolvedConfig.COMMON.timeBlinkEnergyCost.get();
        }

        @Override
        public int cooldownTicks(int powerLevel) {
            return switch (Math.clamp(powerLevel, 1, 5)) {
                case 1 -> HeroesEvolvedConfig.COMMON
                        .timeBlinkLevelOneCooldownTicks.get();
                case 2 -> HeroesEvolvedConfig.COMMON
                        .timeBlinkLevelTwoCooldownTicks.get();
                case 3 -> HeroesEvolvedConfig.COMMON
                        .timeBlinkLevelThreeCooldownTicks.get();
                case 4 -> HeroesEvolvedConfig.COMMON
                        .timeBlinkLevelFourCooldownTicks.get();
                case 5 -> HeroesEvolvedConfig.COMMON
                        .timeBlinkLevelFiveCooldownTicks.get();
                default -> throw new IllegalStateException(
                        "Unexpected Blink power level."
                );
            };
        }

        // What a press will do (time/Folds) is worked out as it is asked for, and priced as that: a run of folds, a hop, one of Still
        // Point's free ones (which wait on a cooldown of their own that never starts), and so much a block for the way.
        @Override public boolean followUp(AbilityUseContext context) { return TimeMoves.down(context, TimeMoves.Move.FOLD); }
        @Override public void release(AbilityUseContext context) { TimeMoves.up(context.player(), TimeMoves.Move.FOLD); }
        @Override public boolean canUse(AbilityUseContext context) { return Folds.canUse(context); }
        @Override public int energyCost(AbilityUseContext context) { return Folds.cost(context.player(), energyCost(context.abilityLevel())); }
        @Override public int cooldownTicks(AbilityUseContext context) { return Folds.cooldown(context.player(), cooldownTicks(context.abilityLevel())); }
        @Override public ResourceLocation cooldownId(AbilityUseContext context) { return Folds.free(context.player()) ? STILL_FOLD : DEFINITION.id(); }
        @Override public int travelCost(AbilityUseContext context) { return Folds.travel(context.player(), context.abilityLevel(), DEFINITION.id().getPath()); }
        @Override public AbilityActivationResult activate(AbilityUseContext context) {
            return Folds.press(context) ? AbilityActivationResult.SUCCESS : AbilityActivationResult.REJECTED;
        }

        private static final ResourceLocation STILL_FOLD = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_blink_still");
    }

    /**
     * The Power Level that opens Space-Time's "from Level N" features (Group Teleport, the speeds, Freeze): the
     * traveller's own; for an empath, the copy's Set Level ({@code MimicryService.unlockLevel}), as the Echo keys open,
     * never the borrowed tier the move runs at. Scenes and tests that start a move at a tier get that tier's first Level.
     * (December 2026: a borrowed Between Seconds read the borrowed tier, so its speeds and Freeze opened a tier late.)
     */
    static int openedLevel(AbilityUseContext context) {
        int floor = com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(context.abilityLevel());
        ServerPlayer player = context.player();
        boolean own = com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(player).assignedPower()
                .map(e -> e.getKey().equals(context.abilityId())).orElse(false);
        if (own) return Math.max(floor, com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(player));
        return com.jayptucker.heroesevolved.mimicry.MimicryService.borrower(player)
                ? Math.max(floor, com.jayptucker.heroesevolved.mimicry.MimicryService.unlockLevel(player, context.abilityId())) : floor;
    }

    /** The tier {@link #openedLevel} reaches. */
    public static int openedTier(AbilityUseContext context) {
        return com.jayptucker.heroesevolved.progression.PowerLevels.tierFor(openedLevel(context));
    }

    /**
     * H (Trello #271): one key for slowed and stopped time. A press slows time at the slowest speed the traveller has
     * (Slow 1/5 from Level 1, Slower 1/10 from 3, Slowest 1/20 from 5, an empath's by Set Level; the mouse wheel moves between them while it holds,
     * {@link TimeSlowService#shift}); Shift + H from Level 6 is Freeze, Still World, always taking one companion touching
     * you, at Still World's own price and recovery ({@link #balanceId}). Shift + H while slowed stops time outright;
     * H again lets time run on, whichever it is. The id stays {@code time_slow} so loadouts, ranks and configs match.
     */
    private static final class TimeSlowAction implements AbilityAction {
        private static final AbilityActionDefinition DEFINITION =
                new AbilityActionDefinition(
                        ResourceLocation.fromNamespaceAndPath(
                                HeroesEvolved.MOD_ID,
                                "time_slow"
                        ),
                        "action.heroesevolved.time_slow",
                        1,
                        0,
                        0
                );

        @Override
        public AbilityActionDefinition definition() {
            return DEFINITION;
        }

        /** Freeze is open from Still World's own tier (Level 6; an empath's Set Level 6). */
        private static boolean freezeOpen(AbilityUseContext context) {
            return TIME_STOP.definition().isUnlockedAt(openedTier(context));
        }

        /** This press is a Freeze: Shift held, Freeze open, and time not already still. */
        private static boolean freezing(AbilityUseContext context) {
            return context.modifierHeld() && freezeOpen(context) && !TimeStopService.hasActiveField(context.player());
        }

        /** A Freeze is priced as Still World always was: its row, its practice from Level 6, its rank, its recovery. */
        @Override
        public AbilityAction priced(AbilityUseContext context) {
            return freezing(context) ? TIME_STOP : this;
        }

        @Override
        public int energyCost(int powerLevel) {
            return HeroesEvolvedConfig.COMMON.timeSlowEnergyCost.get();
        }

        @Override
        public int cooldownTicks(int powerLevel) {
            return HeroesEvolvedConfig.COMMON.timeSlowCooldownTicks.get();
        }

        @Override
        public boolean canUse(AbilityUseContext context) {
            return !context.player().isPassenger() && TimeMoves.free(context.player())
                    && !TimeSlowService.hasActiveField(context.player())
                    && !TimeStopService.hasActiveField(context.player());
        }

        // Held for as long as it is paid for: pressing the key again lets time run on, slowed or stopped.
        @Override
        public boolean deactivateOnPress(AbilityUseContext context) {
            return TimeSlowService.hasActiveField(context.player()) || TimeStopService.hasActiveField(context.player());
        }

        @Override
        public boolean deactivate(AbilityUseContext context) {
            ServerPlayer player = context.player();
            boolean slowed = TimeSlowService.hasActiveField(player), still = TimeStopService.hasActiveField(player);
            if (!slowed && !still) return false;
            if (slowed) TimeSlowService.stop(player);
            if (still) TimeStopService.stop(player);
            return true;
        }

        /**
         * Shift + H while slowed: time stops outright, at Freeze's own price and recovery (Shift is consent to
         * over-exert, as for any press). It runs before {@link #deactivate}, which would otherwise end the slow.
         */
        @Override
        public boolean followUp(AbilityUseContext context) {
            ServerPlayer player = context.player();
            if (TimeMoves.down(context, TimeMoves.Move.SLOW)) return true;
            // Freeze with Hiro's sword in hand: the sword may pull its owner into the past instead (time/wayback),
            // and then nothing is charged.
            if (context.modifierHeld() && freezeOpen(context) && !TimeStopService.hasActiveField(player)
                    && com.jayptucker.heroesevolved.time.wayback.WayBack.freeze(player)) {
                TimeSlowService.stop(player);
                return true;
            }
            if (!context.modifierHeld() || !freezeOpen(context) || !TimeSlowService.hasActiveField(player)
                    || TimeStopService.hasActiveField(player)) return false;
            ResourceLocation stop = TIME_STOP.cooldownId(context);
            if (com.jayptucker.heroesevolved.cooldown.CooldownService.isOnCooldown(player, stop)) {
                long remaining = com.jayptucker.heroesevolved.cooldown.CooldownService.getRemainingTicks(player, stop);
                com.jayptucker.heroesevolved.ability.service.PowerFeedback.explain(player, net.minecraft.network.chat.Component.translatable(
                        "time.heroesevolved.freeze_recovering", String.format("%.1f", remaining / 20.0D)));
                return true;
            }
            int cost = com.jayptucker.heroesevolved.ability.service.AbilityUseService.chargedEnergy(player, context.abilityId(), this, context);
            int spent = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getEnergy(player) < cost
                    ? com.jayptucker.heroesevolved.energy.OverexertionService.apply(player, cost)
                    : com.jayptucker.heroesevolved.energy.PlayerEnergyService.consumeUpTo(player, cost);
            MasteryService.awardEnergySpent(player, spent);
            com.jayptucker.heroesevolved.ability.service.AbilityRanks.used(player, context.abilityId(), TIME_STOP);
            int cooldown = com.jayptucker.heroesevolved.ability.service.AbilityUseService.chargedCooldown(player, context.abilityId(), this, context);
            freeze(player, context.abilityLevel());
            if (cooldown > 0) com.jayptucker.heroesevolved.cooldown.CooldownService.startCooldown(player, stop, cooldown);
            MasteryService.markPowerUse(player, context.abilityId());
            return true;
        }

        /** A Freeze held with the sword that is let go early was only a tap (time/wayback). */
        @Override
        public void release(AbilityUseContext context) {
            TimeMoves.up(context.player(), TimeMoves.Move.SLOW);
            com.jayptucker.heroesevolved.time.wayback.WayBack.release(context.player());
        }

        /** Freeze: the slow gives way to Still World, which always takes one companion touching you. */
        private static void freeze(ServerPlayer player, int tier) {
            TimeSlowService.stop(player);
            TimeStopService.hold(player, tier, true);
            com.jayptucker.heroesevolved.network.ArmPosePayload.show(player, com.jayptucker.heroesevolved.ability.ArmPose.TIME_STILL, 30);
            Holds.frozen(player);
        }

        @Override
        public AbilityActivationResult activate(AbilityUseContext context) {
            ServerPlayer player = context.player();
            if (freezing(context)) {
                freeze(player, context.abilityLevel());
            } else {
                // At the slowest speed you have; the wheel moves between the rest while it holds. How else it is pressed: time/Holds.
                com.jayptucker.heroesevolved.newpower.Press how = TimeMoves.how(context);
                Holds.press(player, how == com.jayptucker.heroesevolved.newpower.Press.SNEAK ? com.jayptucker.heroesevolved.newpower.Press.TAP : how,
                        com.jayptucker.heroesevolved.time.TimeGeometry.speeds(openedLevel(context)));
            }
            MasteryService.markPowerUse(
                    player,
                    context.abilityId()
            );
            return AbilityActivationResult.SUCCESS;
        }
    }

    private static final class TimeStopAction implements AbilityAction {
        private static final AbilityActionDefinition DEFINITION =
                new AbilityActionDefinition(
                        ResourceLocation.fromNamespaceAndPath(
                                HeroesEvolved.MOD_ID,
                                "time_stop"
                        ),
                        "action.heroesevolved.time_stop",
                        3,
                        0,
                        0
                );

        @Override
        public AbilityActionDefinition definition() {
            return DEFINITION;
        }

        @Override
        public int energyCost(int powerLevel) {
            return TimeStopService.energyCostForLevel(powerLevel);
        }

        // Held time is paid for by the second, so the recovery no longer grows with the level (the longer stops
        // it once paid for are now bought with stamina): every level waits what Level 6 does.
        @Override
        public int cooldownTicks(int powerLevel) {
            return TimeStopService.cooldownTicksForLevel(3);
        }

        @Override
        public boolean canUse(AbilityUseContext context) {
            return !context.player().isPassenger()
                    && !TimeStopService.hasActiveField(context.player());
        }

        /** With Hiro's sword in hand, the sword may take the press and pull its owner into the past (time/wayback). */
        @Override
        public boolean followUp(AbilityUseContext context) {
            return !TimeStopService.hasActiveField(context.player())
                    && com.jayptucker.heroesevolved.time.wayback.WayBack.freeze(context.player());
        }

        @Override
        public void release(AbilityUseContext context) {
            com.jayptucker.heroesevolved.time.wayback.WayBack.release(context.player());
        }

        // Held for as long as it is paid for: pressing the key again lets time run on.
        @Override
        public boolean deactivateOnPress(AbilityUseContext context) {
            return TimeStopService.hasActiveField(context.player());
        }

        @Override
        public boolean deactivate(AbilityUseContext context) {
            if (!TimeStopService.hasActiveField(context.player())) {
                return false;
            }

            TimeStopService.stop(context.player());
            return true;
        }

        @Override
        public AbilityActivationResult activate(AbilityUseContext context) {
            ServerPlayer player = context.player();

            // Stopping time supersedes a current slow field, preventing two
            // overlapping effects from competing over entities and projectiles.
            TimeSlowService.stop(player);
            TimeStopService.hold(player, context.abilityLevel(), context.modifierHeld());
            MasteryService.markPowerUse(player, context.abilityId());
            return AbilityActivationResult.SUCCESS;
        }
    }

    /**
     * The Other You (from Power Level 10): a second you, out of yourself (time/SecondSelf). Tapped again it trades your bodies, kept down it
     * is fed off the dial, and with Shift it is given a job by what you look at. All of those are free follow-ups.
     */
    private static final class SecondSelfAction implements AbilityAction {
        private static final AbilityActionDefinition DEFINITION = new AbilityActionDefinition(
                ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_second_self"),
                "action.heroesevolved.time_second_self", 4, 0, 0);

        @Override public AbilityActionDefinition definition() { return DEFINITION; }
        @Override public int energyCost(int powerLevel) { return HeroesEvolvedConfig.COMMON.timeSecondSelfEnergyCost.get(); }
        @Override public int cooldownTicks(int powerLevel) { return HeroesEvolvedConfig.COMMON.timeSecondSelfCooldownTicks.get(); }

        @Override public boolean followUp(AbilityUseContext context) {
            ServerPlayer player = context.player();
            if (TimeMoves.down(context, TimeMoves.Move.OTHER)) return true;
            if (!SecondSelf.active(player)) return false;
            if (SecondSelf.other(player) == null) return true;
            if (context.modifierHeld()) SecondSelf.order(player); else SecondSelf.pressed(player);
            return true;
        }
        @Override public void release(AbilityUseContext context) { TimeMoves.up(context.player(), TimeMoves.Move.OTHER); }
        @Override public boolean canUse(AbilityUseContext context) { return TimeMoves.free(context.player()) && SecondSelf.canSplit(context.player()); }
        @Override public AbilityActivationResult activate(AbilityUseContext context) {
            return SecondSelf.split(context.player(), SecondSelf.seconds(openedLevel(context)), TimeMoves.how(context))
                    ? AbilityActivationResult.SUCCESS : AbilityActivationResult.REJECTED;
        }
    }

    /** Trade Places (from Power Level 6): {@code time/Trades}. */
    private static final class TradePlacesAction implements AbilityAction {
        private static final AbilityActionDefinition DEFINITION = new AbilityActionDefinition(
                ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_trade_places"),
                "action.heroesevolved.time_trade_places", 3, 12, 120);

        @Override public AbilityActionDefinition definition() { return DEFINITION; }
        @Override public boolean followUp(AbilityUseContext context) { return TimeMoves.down(context, TimeMoves.Move.TRADE); }
        @Override public void release(AbilityUseContext context) { TimeMoves.up(context.player(), TimeMoves.Move.TRADE); }
        @Override public boolean canUse(AbilityUseContext context) { return Trades.canUse(context); }
        @Override public AbilityActivationResult activate(AbilityUseContext context) {
            int paid = com.jayptucker.heroesevolved.ability.service.AbilityUseService.chargedEnergy(context.player(), context.abilityId(), this, context);
            return Trades.press(context, paid, DEFINITION.id()) ? AbilityActivationResult.SUCCESS : AbilityActivationResult.REJECTED;
        }
    }
}
