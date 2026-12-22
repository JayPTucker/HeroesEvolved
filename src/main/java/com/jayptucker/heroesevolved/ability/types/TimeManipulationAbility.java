package com.jayptucker.heroesevolved.ability.types;


import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;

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
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.time.TimeSlowService;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.time.SpaceTimeSkills;
import com.jayptucker.heroesevolved.time.TemporalStoryService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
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
     * Level 4: restore the recorded local timeline, including blocks and entities. It costs a full tank
     * of stamina (Shift overexerts when short) and recovers slowly: four minutes at Level 4, two and a
     * half at Level 5.
     */
    private static final AbilityAction REWIND = new AbilityAction() {
        private final AbilityActionDefinition definition = new AbilityActionDefinition(
                com.jayptucker.heroesevolved.time.TimeRewindService.REWIND_ID, "action.heroesevolved.time_rewind", 4, 0, 0);
        @Override public AbilityActionDefinition definition() { return definition; }
        @Override public int energyCost(int level) { return HeroesEvolvedConfig.COMMON.timeRewindEnergyCost.get(); }
        @Override public int cooldownTicks(int level) { return com.jayptucker.heroesevolved.time.TimeRewindService.cooldownTicks(level); }
        @Override public boolean canUse(AbilityUseContext context) {
            return !context.player().isPassenger() && !com.jayptucker.heroesevolved.time.TimeRewindDial.dialing(context.player())
                    && com.jayptucker.heroesevolved.time.TimeRewindService.canRewind(context.player(),
                    com.jayptucker.heroesevolved.time.TimeRewindService.SHORTEST_SECONDS);
        }
        // The press starts the dial (time/TimeRewindDial): a tap folds back fifteen seconds when the key comes up,
        // a hold winds from five to thirty. The press pays the tap's price; the fold settles the difference.
        @Override public AbilityActivationResult activate(AbilityUseContext context) {
            ServerPlayer player = context.player();
            int paid = com.jayptucker.heroesevolved.ability.service.AbilityUseService.chargedEnergy(player, context.abilityId(), this, context);
            int cooldown = com.jayptucker.heroesevolved.ability.service.AbilityUseService.chargedCooldown(player, context.abilityId(), this, context);
            boolean overexerted = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getEnergy(player) < paid;
            com.jayptucker.heroesevolved.time.TimeRewindDial.press(player, paid, cooldown, overexerted);
            return AbilityActivationResult.SUCCESS;
        }
        @Override public void release(AbilityUseContext context) {
            com.jayptucker.heroesevolved.time.TimeRewindDial.release(context.player());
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

    /** Freeze rides on H with Shift (Trello #271): listed so the balance review prices it as it always was. */
    @Override
    public Map<AbilitySlot, AbilityAction> modes() {
        return Map.of(AbilitySlot.SECONDARY, TIME_STOP);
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

        @Override
        public boolean canUse(AbilityUseContext context) {
            return !context.player().isPassenger();
        }

        // Still Point: while your Still World holds, three folds cost nothing and wait on no cooldown (they keep a
        // cooldown of their own that never starts, so a fold just before the Still World doesn't block them).
        @Override
        public int energyCost(AbilityUseContext context) {
            return SpaceTimeSkills.freeFold(context.player()) ? 0 : energyCost(context.abilityLevel());
        }

        @Override
        public int cooldownTicks(AbilityUseContext context) {
            return SpaceTimeSkills.freeFold(context.player()) ? 0 : cooldownTicks(context.abilityLevel());
        }

        @Override
        public ResourceLocation cooldownId(AbilityUseContext context) {
            return SpaceTimeSkills.freeFold(context.player()) ? STILL_FOLD : DEFINITION.id();
        }

        private static final ResourceLocation STILL_FOLD = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_blink_still");

        /**
         * Folding space costs a little to start and more the further you go: the table's base, plus
         * {@code per_block} (0.3) stamina for every block between where you stand and where you land.
         */
        @Override
        public int travelCost(AbilityUseContext context) {
            if (SpaceTimeSkills.freeFold(context.player())) return 0;
            Vec3 destination = destination(context.player(), context.abilityLevel());
            if (destination == null) return 0;
            double perBlock = com.jayptucker.heroesevolved.ability.PowerBalance.perBlock(DEFINITION.id().getPath(), 0.3D)
                    * com.jayptucker.heroesevolved.ability.PowerBalance.costScale();
            return (int) Math.round(perBlock * context.player().position().distanceTo(destination));
        }

        /** Where a fold would land right now, or null. The cost and the fold itself both ask this. */
        private static Vec3 destination(ServerPlayer player, int tier) {
            ServerLevel level = player.serverLevel();
            Vec3 origin = player.getEyePosition();
            Vec3 direction = player.getLookAngle().normalize();
            int maximumDistance = (int) (SpaceTimeService.blinkRange(tier) * com.jayptucker.heroesevolved.amplify.Amplification.reach(player));

            for (int distance = 1; distance <= maximumDistance; distance++) {
                if (!level.hasChunkAt(BlockPos.containing(origin.add(direction.scale(distance))))) {
                    maximumDistance = distance - 1; break;
                }
            }
            if (maximumDistance < 2) return null;
            // Behind You: aimed at a creature, the fold puts you just behind it, facing it.
            Vec3 behind = SpaceTimeSkills.behind(player, maximumDistance);
            // Blink uses the first solid block in the player's line of sight. This makes its destination
            // predictable: stand on top of the block you are looking at, never somewhere below it.
            BlockHitResult hit = level.clip(new ClipContext(
                    origin,
                    origin.add(direction.scale(maximumDistance)),
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    player
            ));
            Vec3 destination = behind != null ? behind : hit.getType() == HitResult.Type.BLOCK
                    ? findSafeLandingDestination(level, player, hit.getBlockPos()) : null;
            // Nothing to stand on under the crosshair, looking up: the ledge beside it, if one is close (time/FoldAim).
            if (destination == null) destination = com.jayptucker.heroesevolved.time.FoldAim.ledge(player, hit.getType() == HitResult.Type.BLOCK
                    ? Math.min(maximumDistance, origin.distanceTo(hit.getLocation()) + com.jayptucker.heroesevolved.time.FoldAim.MOST) : maximumDistance);
            // If the aimed surface has no headroom, step back along the visible ray.
            // Looking into open air is useful for escaping a fall or crossing a gap.
            if (destination == null) {
                double distance = hit.getType() == HitResult.Type.BLOCK
                        ? Math.max(0, origin.distanceTo(hit.getLocation()) - .8) : maximumDistance;
                for (double d = distance; d >= 2; d -= .5) {
                    Vec3 candidate = player.position().add(direction.scale(d));
                    if (SpaceTimeService.safe(player, candidate)) { destination = candidate; break; }
                }
            }
            return destination;
        }

        @Override
        public AbilityActivationResult activate(AbilityUseContext context) {
            ServerPlayer player = context.player();
            ServerLevel level = player.serverLevel();
            boolean free = SpaceTimeSkills.freeFold(player);
            Vec3 behind = SpaceTimeSkills.behind(player, SpaceTimeService.blinkRange(context.abilityLevel()));
            Vec3 destination = destination(player, context.abilityLevel());
            if (destination == null) return AbilityActivationResult.REJECTED;

            AABB destinationBox = player.getBoundingBox().move(
                    destination.subtract(player.position())
            );
            if (!level.noCollision(player, destinationBox)) {
                return AbilityActivationResult.REJECTED;
            }

            // Group Teleport: from Level 3, Shift folds everyone you'd take along (SpaceTimeService.takes) with you,
            // each landing where they stood beside you, or round you when that is blocked.
            List<LivingEntity> company = openedTier(context) >= 2 && context.modifierHeld()
                    ? SpaceTimeService.company(player) : List.of();

            Vec3 leftBehind = player.position();
            com.jayptucker.heroesevolved.network.TimeGhostPayload.echo(player, leftBehind, player.yBodyRot, 16, 0);
            LivingEntity facing = behind != null ? SpaceTimeSkills.behindTarget(player) : null;
            if (facing != null) {
                float[] face = com.jayptucker.heroesevolved.time.TimeGeometry.facing(destination, facing);
                player.teleportTo(level, destination.x, destination.y, destination.z, face[0], face[1]);
            } else player.teleportTo(destination.x, destination.y, destination.z);
            player.resetFallDistance();
            player.setDeltaMovement(Vec3.ZERO);
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
            AbilityEffects.send(level, Kind.TIME_FOLD, leftBehind, destination, 1.0);
            com.jayptucker.heroesevolved.network.ScreenTintPayload.send(
                    player, 0x50FFFFFF, 4,
                    com.jayptucker.heroesevolved.network.ScreenTintPayload.Style.FLASH
            );

            if (!company.isEmpty() && SpaceTimeService.bringAll(player, company, leftBehind, destination) > 0) {
                TemporalStoryService.reach(player, TemporalStoryService.RESCUE);
            }

            // The server plays this once at the destination, so the player
            // and everyone nearby hear the same Blink effect.
            level.playSound(
                    null,
                    destination.x,
                    destination.y,
                    destination.z,
                    ModSounds.TIME_BLINK.get(),
                    SoundSource.PLAYERS,
                    0.90F,
                    1.0F
            );

            SpaceTimeSkills.folded(player, leftBehind, destination, free, company);

            MasteryService.markPowerUse(
                    player,
                    context.abilityId()
            );

            return AbilityActivationResult.SUCCESS;
        }


        /**
         * A valid Blink destination is the centre of the air space directly
         * above the solid block the player targeted.
         */
        private static Vec3 findSafeLandingDestination(
                ServerLevel level,
                ServerPlayer player,
                BlockPos targetBlock
        ) {
            if (!level.getBlockState(targetBlock)
                    .isFaceSturdy(level, targetBlock, Direction.UP)) {
                return null;
            }

            Vec3 candidate = Vec3.atBottomCenterOf(targetBlock.above());
            AABB candidateBox = player.getBoundingBox().move(
                    candidate.subtract(player.position())
            );
            return SpaceTimeService.safe(player, candidate) ? candidate : null;
        }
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
    static int openedTier(AbilityUseContext context) {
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
            return !context.player().isPassenger()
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
            com.jayptucker.heroesevolved.time.wayback.WayBack.release(context.player());
        }

        /** Freeze: the slow gives way to Still World, which always takes one companion touching you. */
        private static void freeze(ServerPlayer player, int tier) {
            TimeSlowService.stop(player);
            TimeStopService.hold(player, tier, true);
            com.jayptucker.heroesevolved.network.ArmPosePayload.show(player, com.jayptucker.heroesevolved.ability.ArmPose.TIME_STILL, 30);
        }

        @Override
        public AbilityActivationResult activate(AbilityUseContext context) {
            ServerPlayer player = context.player();
            if (freezing(context)) {
                freeze(player, context.abilityLevel());
            } else {
                // At the slowest speed you have; the wheel moves between the rest while it holds.
                int speeds = com.jayptucker.heroesevolved.time.TimeGeometry.speeds(openedLevel(context));
                TimeStopService.stop(player);
                TimeSlowService.hold(player, speeds - 1, speeds);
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
     * The Other You (tier 5): tear a second you out of yourself for a minute (time/SecondSelf). Pressed again it swaps
     * you into the other body; with Shift it gives the other self a job by what you look at. Both are free follow-ups.
     */
    private static final class SecondSelfAction implements AbilityAction {
        private static final AbilityActionDefinition DEFINITION = new AbilityActionDefinition(
                ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_second_self"),
                "action.heroesevolved.time_second_self", 5, 0, 0);

        @Override public AbilityActionDefinition definition() { return DEFINITION; }
        @Override public int energyCost(int powerLevel) { return HeroesEvolvedConfig.COMMON.timeSecondSelfEnergyCost.get(); }
        @Override public int cooldownTicks(int powerLevel) { return HeroesEvolvedConfig.COMMON.timeSecondSelfCooldownTicks.get(); }

        // While the two of you stand, the key swaps you between them, and Shift gives the other one a job.
        @Override public boolean followUp(AbilityUseContext context) {
            ServerPlayer player = context.player();
            if (!com.jayptucker.heroesevolved.time.SecondSelf.active(player)) return false;
            if (com.jayptucker.heroesevolved.time.SecondSelf.other(player) == null) return true;
            return context.modifierHeld() ? com.jayptucker.heroesevolved.time.SecondSelf.order(player)
                    : com.jayptucker.heroesevolved.time.SecondSelf.swap(player);
        }

        @Override public boolean canUse(AbilityUseContext context) {
            return com.jayptucker.heroesevolved.time.SecondSelf.canSplit(context.player());
        }

        @Override public AbilityActivationResult activate(AbilityUseContext context) {
            return com.jayptucker.heroesevolved.time.SecondSelf.split(context.player(),
                    HeroesEvolvedConfig.COMMON.timeSecondSelfSeconds.get())
                    ? AbilityActivationResult.SUCCESS : AbilityActivationResult.REJECTED;
        }
    }

    /**
     * Z (Trello #271's new move, Level 6): Trade Places. Look at a creature or player within
     * {@link com.jayptucker.heroesevolved.time.TimeGeometry#TRADE_RANGE} blocks and the two of you fold through space
     * into each other's places at once: pull a friend out of danger, put a foe where you stood (over the drop, into the
     * fire you were in), or step into the archer's nest. A foe arrives lost for a moment (its target dropped, slowed).
     * Bosses are too heavy in time to move; a player who is no friend is traded only where you could fight them, and a
     * friend player always. Both of you must fit where the other stood.
     */
    private static final class TradePlacesAction implements AbilityAction {
        private static final AbilityActionDefinition DEFINITION = new AbilityActionDefinition(
                ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_trade_places"),
                "action.heroesevolved.time_trade_places", 3, 12, 120);

        @Override public AbilityActionDefinition definition() { return DEFINITION; }

        /** Who you may trade with: anyone living you can see, but a boss or a player you may neither help nor fight. */
        static boolean tradable(ServerPlayer player, LivingEntity target) {
            if (target == player || target.isPassenger() || target.isVehicle() || target instanceof net.minecraft.world.entity.decoration.ArmorStand
                    || SpaceTimeService.isSuspended(target)) return false;
            if (target instanceof net.minecraft.world.entity.player.Player other)
                return com.jayptucker.heroesevolved.styles.StyleOps.isFriend(player, other) || other.isShiftKeyDown()
                        || com.jayptucker.heroesevolved.flight.FlightSkillService.hostile(player, other);
            return true;
        }

        /**
         * A foe arrives lost and may be put anywhere it fits (over the drop, in the fire you stood in); anyone else,
         * a villager or a friend, is only moved somewhere {@link SpaceTimeService#safe}. Foes: monsters, whatever is
         * hunting you, and players you could fight who aren't crouching to be taken.
         */
        static boolean foe(ServerPlayer player, LivingEntity target) {
            if (target instanceof net.minecraft.world.entity.player.Player other)
                return !com.jayptucker.heroesevolved.styles.StyleOps.isFriend(player, other) && !other.isShiftKeyDown()
                        && com.jayptucker.heroesevolved.flight.FlightSkillService.hostile(player, target);
            return com.jayptucker.heroesevolved.flight.FlightSkillService.hostile(player, target)
                    && (target instanceof net.minecraft.world.entity.monster.Enemy
                        || target instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == player);
        }

        /** The two can trade: you somewhere safe, and the other somewhere it fits (safe, unless it is a foe). */
        static boolean room(ServerPlayer player, LivingEntity target) {
            Vec3 mine = player.position(), theirs = target.position();
            if (!SpaceTimeService.safe(player, theirs)) return false;
            if (!foe(player, target)) return SpaceTimeService.safe(target, mine);
            var box = target.getBoundingBox().move(mine.subtract(theirs));
            ServerLevel level = player.serverLevel();
            return level.getWorldBorder().isWithinBounds(box) && level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                    BlockPos.containing(box.maxX, box.maxY, box.maxZ)) && level.noCollision(target, box);
        }

        static LivingEntity target(ServerPlayer player) {
            return com.jayptucker.heroesevolved.ability.Targeting.livingEntityInSight(player,
                    com.jayptucker.heroesevolved.time.TimeGeometry.TRADE_RANGE, t -> tradable(player, t));
        }

        @Override
        public boolean canUse(AbilityUseContext context) {
            ServerPlayer player = context.player();
            if (player.isPassenger()) return false;
            LivingEntity target = target(player);
            String refusal = target == null ? "time.heroesevolved.trade.nobody"
                    : com.jayptucker.heroesevolved.expansion.Signatures.boss(target) ? "time.heroesevolved.trade.boss"
                    : !room(player, target) ? "time.heroesevolved.trade.room" : null;
            if (refusal != null) player.displayClientMessage(net.minecraft.network.chat.Component.translatable(refusal), true);
            return refusal == null;
        }

        @Override
        public AbilityActivationResult activate(AbilityUseContext context) {
            ServerPlayer player = context.player();
            ServerLevel level = player.serverLevel();
            LivingEntity target = target(player);
            if (target == null || com.jayptucker.heroesevolved.expansion.Signatures.boss(target)) return AbilityActivationResult.REJECTED;
            Vec3 mine = player.position(), theirs = target.position();
            if (!room(player, target)) return AbilityActivationResult.REJECTED;
            boolean foe = foe(player, target);

            com.jayptucker.heroesevolved.network.TimeGhostPayload.echo(player, mine, player.yBodyRot, 16, 0);
            // The other first, so you land facing them where you stood.
            target.teleportTo(mine.x, mine.y, mine.z);
            // Another mod's fake player (or a test's) has a connection that ignores teleports: move it ourselves.
            if (target.position().distanceToSqr(mine) > 1e-6) target.moveTo(mine.x, mine.y, mine.z, target.getYRot(), target.getXRot());
            target.setDeltaMovement(Vec3.ZERO);
            target.resetFallDistance();
            target.hurtMarked = true;
            if (target instanceof ServerPlayer other) {
                other.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(other));
                com.jayptucker.heroesevolved.network.ScreenTintPayload.send(other, 0x50FFFFFF, 4,
                        com.jayptucker.heroesevolved.network.ScreenTintPayload.Style.FLASH);
            } else level.getChunkSource().broadcast(target, new net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket(target));
            com.jayptucker.heroesevolved.network.SnapBodyPayload.send(target);
            float[] face = com.jayptucker.heroesevolved.time.TimeGeometry.facing(theirs, target);
            player.teleportTo(level, theirs.x, theirs.y, theirs.z, face[0], face[1]);
            // Another mod's fake player (or a test's) has a connection that ignores teleports: move it ourselves.
            if (player.position().distanceToSqr(theirs) > 1e-6) player.moveTo(theirs.x, theirs.y, theirs.z, face[0], face[1]);
            player.resetFallDistance();
            // In Sylar's second fight the holder's trade pulls a kneeling friend clear: they are on their feet at once.
            com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.tradedPlaces(player, target);
            player.setDeltaMovement(Vec3.ZERO);
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));

            // A foe arrives lost: it has to find you again.
            if (foe) {
                if (target instanceof net.minecraft.world.entity.Mob mob) { mob.setTarget(null); mob.getNavigation().stop(); }
                target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,
                        com.jayptucker.heroesevolved.time.TimeGeometry.TRADE_LOST, 1));
            }
            AbilityEffects.send(level, Kind.TIME_FOLD, mine, theirs, 1.0);
            AbilityEffects.send(level, Kind.TIME_FOLD, theirs, mine, .8);
            com.jayptucker.heroesevolved.network.ScreenTintPayload.send(player, 0x50FFFFFF, 4,
                    com.jayptucker.heroesevolved.network.ScreenTintPayload.Style.FLASH);
            level.playSound(null, theirs.x, theirs.y, theirs.z, ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .9F, 1.15F);
            level.playSound(null, mine.x, mine.y, mine.z, ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .7F, .85F);
            MasteryService.markPowerUse(player, context.abilityId());
            return AbilityActivationResult.SUCCESS;
        }
    }
}
