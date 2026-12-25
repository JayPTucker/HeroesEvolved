package com.jayptucker.heroesevolved.ability.service;

import com.jayptucker.heroesevolved.effects.AbilityEffects;

import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.data.AbilityProgress;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.events.EclipseService;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.sounds.PowerSounds;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.progression.PowerLevels;

public final class AbilityUseService {
    private AbilityUseService() {
    }

    /** Forwards a key release to the assigned power's action in that slot. */
    public static void releaseAssignedAction(ServerPlayer player, AbilitySlot slot) {
        if (com.jayptucker.heroesevolved.endgame.EndChannel.release(player, "slot:" + slot)) return;
        if (com.jayptucker.heroesevolved.endportal.EndPortalRitual.release(player, "slot:" + slot)) return;
        release(player, power -> com.jayptucker.heroesevolved.skills.SkillTreeService.actions(player, power).get(slot));
    }

    /** A release of ability key {@code key} (1 to 8). */
    public static void releaseKey(ServerPlayer player, int key) {
        if (com.jayptucker.heroesevolved.endgame.EndChannel.release(player, "key:" + key)) return;
        if (com.jayptucker.heroesevolved.endportal.EndPortalRitual.release(player, "key:" + key)) return;
        release(player, power -> Loadout.onKey(player, power, key));
    }

    /** A release of an action cast by its action key (key 0). */
    public static void releaseAction(ServerPlayer player, String actionKey) {
        if (com.jayptucker.heroesevolved.endgame.EndChannel.release(player, "action:" + actionKey)) return;
        if (com.jayptucker.heroesevolved.endportal.EndPortalRitual.release(player, "action:" + actionKey)) return;
        release(player, power -> Loadout.resolve(player, power, actionKey));
    }

    private static void release(ServerPlayer player, Function<ResourceLocation, AbilityAction> chooser) {
        com.jayptucker.heroesevolved.ability.Airborne.moved(player);
        PlayerAbilityService.getData(player).assignedPower()
                .filter(entry -> entry.getValue().isUnlocked() && AbilityRegistry.ABILITIES.get(entry.getKey()) != null)
                .ifPresent(entry -> Optional.ofNullable(chooser.apply(entry.getKey())).ifPresent(action -> {
                    int mark = PowerSounds.mark();
                    action.release(new AbilityUseContext(player, entry.getKey(), PlayerProgressionService.getLevel(player), false));
                    PowerSounds.used(player, entry.getKey(), action, PowerSounds.Phase.RELEASE, mark);
                }));
    }

    /** Presses ability key 1 to 5 by its slot. */
    public static AbilityUseResult activateAssignedAction(ServerPlayer player, AbilitySlot slot, boolean allowOverexertion) {
        AbilityUseResult endCharge = com.jayptucker.heroesevolved.endgame.EndChannel.press(player, "slot:" + slot);
        if (endCharge != null) return endCharge;
        AbilityUseResult ritual = com.jayptucker.heroesevolved.endportal.EndPortalRitual.press(player, "slot:" + slot);
        if (ritual != null) return ritual;
        return activate(player, power -> com.jayptucker.heroesevolved.skills.SkillTreeService.actions(player, power).get(slot), allowOverexertion);
    }

    /** Presses ability key {@code key} (1 to 8): whatever action the player put on it. */
    public static AbilityUseResult activateKey(ServerPlayer player, int key, boolean allowOverexertion) {
        AbilityUseResult endCharge = com.jayptucker.heroesevolved.endgame.EndChannel.press(player, "key:" + key);
        if (endCharge != null) return endCharge;
        AbilityUseResult ritual = com.jayptucker.heroesevolved.endportal.EndPortalRitual.press(player, "key:" + key);
        if (ritual != null) return ritual;
        return activate(player, power -> Loadout.onKey(player, power, key), allowOverexertion);
    }

    /** Casts an action by its action key, from an input of its own rather than a key (Flame Flight's double jump). */
    public static AbilityUseResult activateAction(ServerPlayer player, String actionKey, boolean allowOverexertion) {
        // Momentary casts with no held key to release: the End channel and the portal ritual ignore them.
        if (com.jayptucker.heroesevolved.endgame.EndChannel.active(player) || com.jayptucker.heroesevolved.endportal.EndPortalRitual.channeling(player)) return AbilityUseResult.CANNOT_USE;
        return activate(player, power -> Loadout.resolve(player, power, actionKey), allowOverexertion);
    }

    /**
     * Fires a skill every holder of the power has, on an input of its own rather than a key. It pays, cools down and
     * ranks up like any other action. Never overexerts: nobody chooses that by tapping a movement key. A borrower fires
     * the innate skills of the power they channel ({@code action} is then {@code MimicryService.innate}'s).
     */
    public static AbilityUseResult activateInnate(ServerPlayer player, AbilityAction action) {
        String id = action.definition().id().getPath();
        AbilityUseResult result = activate(player, power -> com.jayptucker.heroesevolved.skills.SkillCatalog.innate(power.getPath(), id)
                || com.jayptucker.heroesevolved.mimicry.MimicryService.hasInnate(player, id) ? action : null, false);
        // No key is held, so nothing will ever let it go: a borrowed press would stay down and refuse the next one.
        action.release(new AbilityUseContext(player, action.definition().id(), PlayerProgressionService.getLevel(player), false));
        return result;
    }

    /** A press syncs the HUD once, at its end, however many parts of it asked (PlayerPowerSyncService.hold). */
    private static AbilityUseResult activate(
            ServerPlayer player,
            Function<ResourceLocation, AbilityAction> chooser,
            boolean allowOverexertion
    ) {
        if (!player.server.isSameThread()) return activateNow(player, chooser, allowOverexertion);
        PlayerPowerSyncService.hold();
        try {
            return activateNow(player, chooser, allowOverexertion);
        } finally {
            PlayerPowerSyncService.release();
        }
    }

    private static AbilityUseResult activateNow(
            ServerPlayer player,
            Function<ResourceLocation, AbilityAction> chooser,
            boolean allowOverexertion
    ) {
        PowerFeedback.pressed(player);
        // A move can lift its user; the floating kick on servers must not count the air time (Airborne).
        com.jayptucker.heroesevolved.ability.Airborne.moved(player);
        // Out of their body in a vision, a viber's power keys only make them appear (or fade) there; with Shift they come back.
        if (com.jayptucker.heroesevolved.vibe.VibeVisions.watching(player))
            return com.jayptucker.heroesevolved.vibe.VibeVisions.press(player, allowOverexertion) ? AbilityUseResult.SUCCESS : AbilityUseResult.CANNOT_USE;
        // In the past (time/wayback) powers rest until Sylar's second fight, and time can't be slowed or stopped there;
        // Freeze, by the one holding Hiro's sword, answers (held, it takes everyone home).
        if (com.jayptucker.heroesevolved.time.wayback.WayBack.inPast(player)) {
            Boolean past = com.jayptucker.heroesevolved.time.wayback.WayBack.pressInPast(player, chooser, allowOverexertion);
            if (past != null) return past ? AbilityUseResult.SUCCESS : AbilityUseResult.CANNOT_USE;
        }
        if (EclipseService.arePowersSuppressed(player)) return AbilityUseResult.POWER_SUPPRESSED;
        // A time user held in someone else's slowed or stopped time presses their own slow or stop to move in it (or,
        // joined, to leave it). Even frozen: so it comes before the refusal below.
        if (com.jayptucker.heroesevolved.time.TemporalSharing.press(player, chooser, allowOverexertion)) {
            PlayerPowerSyncService.sync(player);
            return AbilityUseResult.SUCCESS;
        }
        // Outside time (Stopped Clock) any power key lets time catch up; nothing else can be done there.
        if (com.jayptucker.heroesevolved.time.StoppedClock.outside(player)) {
            com.jayptucker.heroesevolved.time.StoppedClock.pressed(player);
            PlayerPowerSyncService.sync(player);
            return AbilityUseResult.SUCCESS;
        }
        // A preserved caster can open only their own learned cocoon; other actions stay locked.
        if (com.jayptucker.heroesevolved.cryo.CryoTechniqueService.canReleaseCocoon(player)) {
            var assignment = PlayerAbilityService.getData(player).assignedPower();
            if (assignment.isPresent() && assignment.get().getValue().isUnlocked()
                    && assignment.get().getKey().equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.CRYOKINESIS_ID)) {
                AbilityAction releaseAction = chooser.apply(assignment.get().getKey());
                int tier = PlayerProgressionService.getLevel(player);
                if (releaseAction != null && releaseAction.definition().id().getPath().equals("cryokinesis_stillheart")
                        && releaseAction.definition().isUnlockedAt(tier)
                        && releaseAction.followUp(new AbilityUseContext(player, assignment.get().getKey(), tier, allowOverexertion))) {
                    PlayerPowerSyncService.sync(player);
                    return AbilityUseResult.SUCCESS;
                }
            }
        }
        if (!PowerRules.canAct(player)
                || com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(player)
                || com.jayptucker.heroesevolved.intro.PowerIntroService.isActive(player)
                || com.jayptucker.heroesevolved.time.intro.TimeIntroService.blocksPowers(player)) {
            PowerFeedback.explain(player, Component.literal(
                    com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(player)
                            ? "You're frozen solid and can't move a muscle."
                            : com.jayptucker.heroesevolved.intro.PowerIntroService.isActive(player)
                            ? "Your power is still awakening..."
                            : com.jayptucker.heroesevolved.company.SuppressorField.suppresses(player)
                            ? "Your power won't answer. The man in the gray suit is too close."
                            : com.jayptucker.heroesevolved.formula.ShantiService.silenced(player)
                            ? "The Shanti strain has silenced your power. Only the cure will bring it back."
                            : com.jayptucker.heroesevolved.item.HaitianNecklaceItem.worn(player)
                            ? "The Haitian's necklace keeps your power quiet. Take it off to use it."
                            : com.jayptucker.heroesevolved.dampener.NecklaceField.covers(player)
                            ? "Someone near you wears the Haitian's necklace: no power answers within sixteen blocks of it."
                            : com.jayptucker.heroesevolved.helix.Totality.covers(player)
                            ? com.jayptucker.heroesevolved.helix.Totality.by(player).getName().getString()
                                + "'s Eclipse armor has every power near it switched off. Get sixteen blocks away, or ask them to stop."
                            : com.jayptucker.heroesevolved.absorption.AbsorptionService.taken(player)
                            ? com.jayptucker.heroesevolved.absorption.AbsorptionService.takenBy(player)
                                + " holds your power. It comes back if they let it go, or if you kill them for it."
                            : com.jayptucker.heroesevolved.dampener.Dampening.struck(player)
                            ? "A dampener round has smothered your power. It will come back."
                            : com.jayptucker.heroesevolved.dampener.Dampening.field(player) != null
                            ? "An ability dampener's field is smothering your power."
                            : "You can't use your power right now."));
            return AbilityUseResult.CANNOT_USE;
        }
        // Eclipse suppression applies before a power can consume energy,
        // start a cooldown, or change any server-side state.
        if (EclipseService.arePowersSuppressed(player)) {
            return AbilityUseResult.POWER_SUPPRESSED;
        }
        // Their hand is in someone else's, and all they have is going into it.
        if (com.jayptucker.heroesevolved.combo.TrueBlue.running(player)) return AbilityUseResult.CANNOT_USE;
        // Sylar's death is a film (endgame/LastCut): nobody casts in it, through the inrush until the hole has them.
        // Nor being dragged into the End, up to the Dragon having had its say (endportal/Plunge).
        if (com.jayptucker.heroesevolved.endgame.LastCut.watching(player) || com.jayptucker.heroesevolved.endportal.Plunge.watching(player)) {
            return AbilityUseResult.CANNOT_USE;
        }

        Optional<Map.Entry<ResourceLocation, AbilityProgress>> assignment =
                PlayerAbilityService.getData(player).assignedPower();

        if (assignment.isEmpty()) {
            return AbilityUseResult.NO_ASSIGNED_POWER;
        }

        ResourceLocation powerId = assignment.get().getKey();
        AbilityProgress progress = assignment.get().getValue();

        if (!progress.isUnlocked()) {
            return AbilityUseResult.NOT_UNLOCKED;
        }

        if (powerId.equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.SUPERSPEED_ID)
                && com.jayptucker.heroesevolved.vibe.VibeService.desynced(player)) {
            PowerFeedback.explain(player, Component.translatable("vibe.heroesevolved.desynced"));
            return AbilityUseResult.CANNOT_USE;
        }

        Ability power = AbilityRegistry.ABILITIES.get(powerId);

        if (power == null) {
            return AbilityUseResult.UNKNOWN_ABILITY;
        }

        // A supercharge's backlash can switch a power off for a moment (a telepath deafened by a thousand minds).
        if (com.jayptucker.heroesevolved.amplify.Amplification.locked(player, powerId)) {
            return AbilityUseResult.CANNOT_USE;
        }

        Optional<AbilityAction> action = Optional.ofNullable(chooser.apply(powerId));

        if (action.isEmpty()) {
            return AbilityUseResult.ACTION_NOT_ASSIGNED;
        }

        AbilityAction abilityAction = action.get();

        // Individual actions unlock at different levels of the same power.
        int powerLevel = PlayerProgressionService.getLevel(player);

        Component actionName = Component.translatable(abilityAction.definition().displayNameKey());

        // Breakthrough (Power Amplification): a partner on a Surge reaches one tier above what they've unlocked.
        if (!abilityAction.definition().isUnlockedAt(powerLevel + com.jayptucker.heroesevolved.amplify.Amplification.tierBonus(player))) {
            // Never its name: a locked move is a mystery until its Level (the hero menu shows "???" too).
            PowerFeedback.explain(player, Component.literal(
                    "This move unlocks at Level " + PowerLevels.levelForTier(abilityAction.definition().unlockLevel())
                            + " (you're Level " + PlayerProgressionService.getPowerLevel(player) + ")."));
            return AbilityUseResult.ACTION_LOCKED;
        }

        AbilityUseContext context = new AbilityUseContext(
                player,
                powerId,
                powerLevel,
                allowOverexertion
        );

        // Water boils away in the Nether and rain puts fire out: a snuffed power fizzles, free, before anything runs.
        // An empath's Echo (or an absorber's taken move) is the borrowed power, so it fizzles where that power would.
        String actionPath = abilityAction.definition().id().getPath();
        ResourceLocation element = actionPath.startsWith("mimicry_echo_") || actionPath.startsWith("power_absorption_taken_")
                ? Elements.power(player) : powerId;
        if (Elements.refuse(player, element)) return AbilityUseResult.CANNOT_USE;

        int mark = PowerSounds.mark();
        if (abilityAction.followUp(context)) {
            PowerSounds.used(player, powerId, abilityAction, PowerSounds.Phase.FOLLOW_UP, mark);
            PlayerPowerSyncService.sync(player);
            return AbilityUseResult.SUCCESS;
        }

        // A held modifier has a second purpose for persistent abilities:
        // end the effect immediately. This branch is intentionally before
        // cooldown and energy checks, because ending an effect is always free.
        if ((context.modifierHeld() || abilityAction.deactivateOnPress(context)) && abilityAction.deactivate(context)) {
            PowerSounds.used(player, powerId, abilityAction, PowerSounds.Phase.DISMISS, mark);
            PlayerPowerSyncService.sync(player);
            return AbilityUseResult.SUCCESS;
        }

        // A Shift mode priced as its own move waits on its own recovery (Space-Time's Freeze on H). What prices the press
        // is decided once, here: after activate() the move's own state has changed (a Freeze has its field by then, so it
        // would price as the slow it no longer is), so its cost, recovery and rank all use this same action.
        AbilityAction priced = abilityAction.priced(context);
        ResourceLocation cooldownId = priced.cooldownId(context);

        if (CooldownService.isOnCooldown(player, cooldownId)) {
            long remaining = CooldownService.getRemainingTicks(player, cooldownId);
            PowerFeedback.explain(player, actionName.copy().append(Component.literal(
                    String.format(" is recovering: ready in %.1fs.", remaining / 20.0D))));
            return AbilityUseResult.ON_COOLDOWN;
        }

        if (!abilityAction.canUse(context)) {
            // Many actions explain their own refusal; this is the fallback.
            PowerFeedback.explain(player, actionName.copy().append(Component.literal(
                    " can't be used right now.")));
            return AbilityUseResult.CANNOT_USE;
        }

        // Charge past halfway goes into any ability that is not Electrokinesis's own (Trello #282). It is armed before the
        // press is priced and cast, so the reach this press pays for and travels and the hits it lands while casting
        // all carry it; the Charge is spent only if the cast goes off (ChargeBoost.spend, below), and every refusal
        // from here on disarms it.
        com.jayptucker.heroesevolved.electro.ChargeBoost.arm(player, element);

        int energyCost = energyOf(player, powerId, priced, context);
        // Space-Time: the seconds on their dial make up what their stamina can't.
        if (powerId.equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID)) com.jayptucker.heroesevolved.time.Dial.makeUp(player, energyCost);

        boolean requiresOverexertion =
                PlayerEnergyService.getEnergy(player) < energyCost;

        // Holding Shift when pressing a slot is the player's explicit consent
        // to use overexertion if they lack the required energy.
        if (requiresOverexertion && !allowOverexertion) {
            com.jayptucker.heroesevolved.electro.ChargeBoost.disarm(player);
            PlayerEnergyService.refused(player);
            PowerFeedback.explain(player, actionName.copy().append(Component.literal(
                    " needs " + energyCost + " stamina (you have "
                            + PlayerEnergyService.getEnergy(player)
                            + "). Hold Shift to overexert.")));
            return AbilityUseResult.INSUFFICIENT_ENERGY;
        }

        // Overcharge the Enemy (Power Amplification): an overloaded body's move goes wild instead.
        if (com.jayptucker.heroesevolved.amplify.Amplification.misfire(player)) {
            com.jayptucker.heroesevolved.electro.ChargeBoost.disarm(player);
            return AbilityUseResult.CANNOT_USE;
        }

        mark = PowerSounds.mark();
        if (abilityAction.activate(context)
                != AbilityActivationResult.SUCCESS) {
            com.jayptucker.heroesevolved.electro.ChargeBoost.disarm(player);
            return AbilityUseResult.ACTIVATION_REJECTED;
        }
        PowerSounds.used(player, powerId, abilityAction, PowerSounds.Phase.PRESS, mark);
        com.jayptucker.heroesevolved.amplify.Amplification.powerUsed(player, abilityAction.definition().unlockLevel() >= 5);
        // The cast went off: it drinks the Charge it was armed with above.
        com.jayptucker.heroesevolved.electro.ChargeBoost.spend(player);

        AbilityEffects.onAction(
                player, powerId, abilityAction.definition().id().getPath());
        com.jayptucker.heroesevolved.effects.ArmPoseActions.onAction(
                player, abilityAction.definition().id().getPath());

        int energySpent;
        if (requiresOverexertion) {
            energySpent = OverexertionService.apply(player, energyCost);
            power.onOverexerted(context);
        } else {
            energySpent = PlayerEnergyService.consumeUpTo(player, energyCost);
        }

        // Mastery is earned in proportion to energy spent, so stronger
        // actions earn more and nothing can be spammed for free progress.
        MasteryService.awardEnergySpent(player, energySpent);

        int cooldownTicks = cooldownOf(player, powerId, priced, context);
        // Using an ability is how it ranks up (the action that priced the press: a Freeze ranks itself, not the slow).
        AbilityRanks.used(player, powerId, priced);

        // Zero means this action has no cooldown. Avoid storing a zero-tick
        // entry, because a one-tick client/server timing difference can make
        // the HUD briefly display it as a one-second cooldown.
        if (cooldownTicks > 0) {
            CooldownService.startCooldown(
                    player,
                    cooldownId,
                    cooldownTicks
            );
        }

        // The client needs the new cooldown end-time to gray out this slot.
        PlayerPowerSyncService.sync(player);

        com.jayptucker.heroesevolved.expansion.FacilityService.onPowerUse(player, abilityAction.definition().id().getPath());
        // Big moves people see get talked about, and the Company listens (company/CompanyAttention).
        com.jayptucker.heroesevolved.company.CompanyAttention.seen(player, abilityAction.definition().id().getPath(), energyCost);
        // And it leaves a mark where it was used (trace/Traces).
        com.jayptucker.heroesevolved.trace.Traces.left(player, abilityAction.definition().id().getPath(), energyCost);
        // And a Vibe user reading the scene in the next 25 seconds sees it done (vibe/VibeSight).
        com.jayptucker.heroesevolved.vibe.VibeSight.used(player, powerId, actionName);
        // A boss's lock the power answers by being used (an aimed key, a cleanse, a dodge in the moment): combat/BossLocks.
        com.jayptucker.heroesevolved.combat.BossLocks.used(player, powerId, abilityAction.definition().id().getPath(), energyCost);
        // At the foot of a relay station's mast it charges the coil, and in Noonday's rings it goes into the push (turning/Turning).
        com.jayptucker.heroesevolved.turning.Turning.used(player, powerId, energyCost);
        return requiresOverexertion
                ? AbilityUseResult.OVEREXERTED_SUCCESS
                : AbilityUseResult.SUCCESS;
    }

    /** The stamina a press of {@code action} charges: the table, then the skill and rank discounts, plus any travel. */
    public static int chargedEnergy(ServerPlayer player, ResourceLocation powerId, AbilityAction pressed, AbilityUseContext context) {
        return energyOf(player, powerId, pressed.priced(context), context);
    }

    /** The cooldown a press of {@code action} starts: the table, then the skill and rank discounts. */
    public static int chargedCooldown(ServerPlayer player, ResourceLocation powerId, AbilityAction pressed, AbilityUseContext context) {
        return cooldownOf(player, powerId, pressed.priced(context), context);
    }

    /** {@link #chargedEnergy} for an action that already prices the press (never asked to price it again). */
    private static int energyOf(ServerPlayer player, ResourceLocation powerId, AbilityAction action, AbilityUseContext context) {
        return AbilityRanks.energy(player, powerId, action, com.jayptucker.heroesevolved.skills.SkillTreeService.activationCost(player, powerId,
                com.jayptucker.heroesevolved.ability.PowerBalance.energy(action.definition().id(), action.energyCost(context)) + action.travelCost(context)));
    }

    /** {@link #chargedCooldown} for an action that already prices the press (never asked to price it again). */
    private static int cooldownOf(ServerPlayer player, ResourceLocation powerId, AbilityAction action, AbilityUseContext context) {
        return AbilityRanks.cooldown(player, powerId, action, com.jayptucker.heroesevolved.skills.SkillTreeService.cooldown(player, powerId,
                com.jayptucker.heroesevolved.ability.PowerBalance.cooldown(action.definition().id(), action.cooldownTicks(context))));
    }
}
