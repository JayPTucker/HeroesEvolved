package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.telekinesis.TelekinesisService;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/**
 * The Formula: Regeneration blood is the catalyst that awakens a dormant power.
 *
 * <p>Blood can be donated (the owner crouches, or bottles their own Blood Gift)
 * or forced from a helpless owner. Forced draws respect PvP and teams, can be
 * disabled, and protect each owner for a configurable cooldown. Gifted healers
 * (villagers and mobs whose gift is Regeneration) give blood too: {@link GiftedBlood}.</p>
 *
 * <p>Injection follows the body's own <b>blood order</b>: a fixed shuffle of the powers, seeded by the world and the
 * player, so trying again never re-rolls. Each awakening moves one step along it, passing over powers someone else
 * holds unless a seeded draw says the blood insists ({@code sharedChance}): then the power is shared, recorded beside
 * its owner. Every earlier awakening lowers the next dose's odds (tolerance), and every dose taken makes the body wait
 * ({@code doseWaitDays}) before the next.</p>
 */
public final class FormulaService {
    public static final float DONATION_COST = 8, FORCED_DAMAGE = 6;
    static final int DRAINED_TICKS = 20 * 30;

    public enum Draw { DONATED, FORCED, NOT_REGENERATION, REFUSED, PROTECTED, NOT_HELPLESS, DISABLED, BROKEN }
    public enum Injection { AWAKENED, REJECTED, ALREADY_POWERED, NOTHING_LEFT, ECLIPSE, NOT_CONSENTING, TOO_SOON }

    /** What the next good dose will wake: a power, and whether someone else already holds it. */
    public record Choice(ResourceLocation power, boolean shared) {}

    private FormulaService() {}

    private static long now(ServerPlayer player) { return player.getServer().overworld().getGameTime(); }

    public static boolean isRegenerationOwner(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(entry -> entry.getKey().equals(ModAbilities.REGENERATION_ID) && entry.getValue().isUnlocked())
                .isPresent();
    }

    /** Frozen, held, stopped, asleep or badly hurt: someone who cannot resist a needle. */
    public static boolean isHelpless(net.minecraft.world.entity.LivingEntity target) {
        return target.getHealth() < target.getMaxHealth() * 0.3F || CryoService.isFrozen(target)
                || TelekinesisService.isHeld(target) || SpaceTimeService.isSuspended(target)
                || TimeStopService.isStopped(target) || target.isSleeping();
    }

    // ------------------------------------------------------------------
    // Drawing blood
    // ------------------------------------------------------------------

    /**
     * Uses an empty syringe on {@code donor}, who may be the holder. Consent is crouching,
     * or drawing your own blood. Without consent the donor must be helpless.
     */
    public static Draw draw(ServerPlayer holder, ServerPlayer donor, ItemStack syringe) {
        // A Worldwalker is part steel.
        if (com.jayptucker.heroesevolved.newpower.NewPowers.wields(donor, com.jayptucker.heroesevolved.newpower.NewPowers.WORLDWALKING)) {
            syringe.shrink(1);
            donor.level().playSound(null, donor.getX(), donor.getY() + 1, donor.getZ(), net.minecraft.sounds.SoundEvents.ITEM_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, .8F, 1.4F);
            return Draw.BROKEN;
        }
        if (!isRegenerationOwner(donor)) return Draw.NOT_REGENERATION;
        boolean consent = holder == donor || donor.isShiftKeyDown();
        if (consent) {
            if (donor.getHealth() <= DONATION_COST && holder != donor) return Draw.REFUSED;
            donor.hurt(donor.damageSources().generic(), Math.min(DONATION_COST, donor.getHealth() - 1));
            give(holder, syringe, sample(donor, true));
            feedback(holder, donor, Component.translatable("formula.heroesevolved.donated", donor.getName()));
            if (holder != donor) donor.sendSystemMessage(Component.translatable("formula.heroesevolved.donor_thanks", holder.getName())
                    .withStyle(ChatFormatting.AQUA));
            award(donor, "save_the_cheerleader");
            return Draw.DONATED;
        }
        if (!COMMON.formulaAllowForcedDraws.get()) return Draw.DISABLED;
        // Includes the server's PvP setting and scoreboard teams.
        if (!holder.canHarmPlayer(donor)) return Draw.REFUSED;
        long last = donor.getData(ModDataAttachments.LAST_FORCED_DRAW);
        if (now(donor) - last < COMMON.formulaForcedDrawCooldownSeconds.get() * 20L) return Draw.PROTECTED;
        if (!isHelpless(donor)) return Draw.NOT_HELPLESS;
        donor.setData(ModDataAttachments.LAST_FORCED_DRAW, now(donor));
        donor.hurt(holder.damageSources().playerAttack(holder), FORCED_DAMAGE);
        donor.addEffect(new MobEffectInstance(ModItems.DRAINED, DRAINED_TICKS));
        donor.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, DRAINED_TICKS, 1));
        give(holder, syringe, sample(donor, false));
        holder.displayClientMessage(Component.translatable("formula.heroesevolved.forced", donor.getName())
                .withStyle(ChatFormatting.DARK_RED), true);
        donor.sendSystemMessage(Component.translatable("formula.heroesevolved.forced_victim", holder.getName())
                .withStyle(ChatFormatting.DARK_RED));
        splash(donor);
        return Draw.FORCED;
    }

    /** Explains a refused draw to the person holding the needle. */
    public static void explain(ServerPlayer holder, ServerPlayer donor, Draw result) {
        String key = switch (result) {
            case NOT_REGENERATION -> "formula.heroesevolved.draw.not_regeneration";
            case REFUSED -> "formula.heroesevolved.draw.refused";
            case PROTECTED -> "formula.heroesevolved.draw.protected";
            case NOT_HELPLESS -> "formula.heroesevolved.draw.not_helpless";
            case DISABLED -> "formula.heroesevolved.draw.disabled";
            case BROKEN -> "formula.heroesevolved.draw.broken";
            default -> null;
        };
        if (key != null) holder.displayClientMessage(Component.translatable(key, donor.getName()), true);
    }

    /** Blood Gift with an empty syringe in hand bottles a donated sample instead of healing someone. */
    public static boolean bottleBloodGift(ServerPlayer player, int powerLevel) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (!held.is(ModItems.EMPTY_SYRINGE.get())) continue;
            give(player, held, sample(player, true));
            feedback(player, player, Component.translatable("formula.heroesevolved.bottled"));
            award(player, "save_the_cheerleader");
            return true;
        }
        return false;
    }

    private static ItemStack sample(ServerPlayer donor, boolean donated) {
        ItemStack stack = new ItemStack(ModItems.BLOOD_SAMPLE.get());
        stack.set(ModItems.BLOOD_PURITY.get(), new BloodPurity(donated,
                PlayerProgressionService.getLevel(donor), donor.getGameProfile().getName()));
        return stack;
    }

    static void give(ServerPlayer holder, ItemStack syringe, ItemStack sample) {
        if (!holder.getAbilities().instabuild) syringe.shrink(1);
        if (!holder.getInventory().add(sample)) holder.drop(sample, false);
    }

    private static void feedback(ServerPlayer holder, ServerPlayer donor, Component message) {
        holder.displayClientMessage(message.copy().withStyle(ChatFormatting.AQUA), true);
        splash(donor);
    }

    static void splash(net.minecraft.world.entity.LivingEntity donor) {
        if (!(donor.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        level.sendParticles(new DustParticleOptions(new Vector3f(0.7F, 0.05F, 0.1F), 1.2F),
                donor.getX(), donor.getY() + 1, donor.getZ(), 12, 0.25, 0.3, 0.25, 0);
        level.playSound(null, donor.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.8F, 0.7F);
    }

    // ------------------------------------------------------------------
    // Injection
    // ------------------------------------------------------------------

    public static double successChance(BloodPurity purity) {
        double base = purity.donated() ? COMMON.formulaDonatedSuccess.get() : COMMON.formulaForcedSuccess.get();
        return Math.min(1, base + 0.02 * Math.max(0, purity.donorLevel() - 1));
    }

    /** Every registered power nobody owns yet, in a stable order. */
    public static List<ResourceLocation> unclaimed(ServerPlayer recipient) {
        return AbilityRegistry.ABILITIES.keySet().stream()
                .filter(id -> PlayerAbilityService.availableTo(recipient, id))
                .filter(com.jayptucker.heroesevolved.ability.registry.ModAbilities::rollable)
                .sorted(Comparator.comparing(ResourceLocation::toString)).toList();
    }

    // ------------------------------------------------------------------
    // The body's history: blood order, tolerance and the wait
    // ------------------------------------------------------------------

    public static FormulaHistory history(ServerPlayer player) { return player.getData(ModDataAttachments.FORMULA_HISTORY); }

    private static long seed(ServerPlayer player) {
        java.util.UUID id = player.getUUID();
        return player.getServer().overworld().getSeed() * 31 ^ id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 17);
    }

    /** Every power the Formula can wake, in the order this body's blood holds them: fixed for this world and player. */
    public static List<ResourceLocation> bloodOrder(ServerPlayer player) {
        List<ResourceLocation> order = new java.util.ArrayList<>(AbilityRegistry.ABILITIES.keySet().stream()
                .filter(ModAbilities::rollable).sorted(Comparator.comparing(ResourceLocation::toString)).toList());
        java.util.Collections.shuffle(order, new java.util.Random(seed(player)));
        return order;
    }

    /**
     * What a good dose would wake in {@code recipient} now, or null for nothing. From their place in the blood order (one
     * step per earlier awakening), the first power nobody else holds; a held power on the way is shared instead when this
     * body's seeded draw for that step says so. With every power held, the first held one is shared. Without shared
     * powers (config), held ones are passed over.
     */
    public static Choice next(ServerPlayer recipient) {
        List<ResourceLocation> order = bloodOrder(recipient);
        if (order.isEmpty()) return null;
        int start = history(recipient).awakenings();
        boolean shares = COMMON.formulaSharedPowers.get();
        double chance = COMMON.formulaSharedChance.get();
        ResourceLocation firstHeld = null;
        for (int i = 0; i < order.size(); i++) {
            ResourceLocation power = order.get((start + i) % order.size());
            if (PlayerAbilityService.availableTo(recipient, power)) return new Choice(power, false);
            if (!shares) continue;
            if (firstHeld == null) firstHeld = power;
            if (new java.util.Random(seed(recipient) ^ (start * 1_000_003L + i * 7_919L)).nextDouble() < chance)
                return new Choice(power, true);
        }
        return firstHeld == null ? null : new Choice(firstHeld, true);
    }

    /** This vial's chance in this body: the blood's own odds, the stasis pod's help, less tolerance for earlier awakenings. */
    public static double chanceFor(ServerPlayer recipient, BloodPurity purity) {
        double base = Math.min(1, successChance(purity)
                + (com.jayptucker.heroesevolved.story.bunker.CryoChamberService.isInside(recipient) ? 0.10 : 0));
        double tolerated = base - COMMON.formulaTolerance.get() * history(recipient).awakenings();
        return Math.max(Math.min(base, COMMON.formulaMinimumChance.get()), tolerated);
    }

    /** Ticks of the calendar ({@code village/Days}) before this body takes another dose; 0 when it may. */
    public static long waitLeft(ServerPlayer player) {
        long last = history(player).lastDose();
        if (last < 0) return 0;
        long now = com.jayptucker.heroesevolved.village.Days.clock(player.serverLevel());
        // Time wound back (an admin's /time set) never strands anyone.
        if (now < last) return 0;
        long wait = Math.round(COMMON.formulaDoseWaitDays.get() * com.jayptucker.heroesevolved.village.Days.DAY);
        return Math.max(0, last + wait - now);
    }

    /**
     * Whether the Formula does nothing where {@code level} is: it was made from Regeneration and wakes the old world's
     * powers, and the new world has neither (the user, December 2026: "no formula you can make for now as there is no
     * Regeneration power"). An admin who lets old powers back there ({@code NewWorldAdmin.oldPowers}) lets it work again.
     */
    public static boolean inertIn(net.minecraft.world.level.Level level) {
        return level.getServer() != null && com.jayptucker.heroesevolved.newworld.NewWorld.is(level)
                && !com.jayptucker.heroesevolved.newworld.NewWorldData.get(level.getServer()).oldPowers();
    }

    /** Whether the Formula does nothing for {@code body}: they stand in the new world, or have crossed into it and are only visiting the old one. */
    public static boolean inert(ServerPlayer body) {
        return inertIn(body.level()) || com.jayptucker.heroesevolved.newworld.NewWorld.barred(body);
    }

    /** Injects a vial into {@code recipient} using {@code roll} in [0, 1). The vial is kept when there is nothing in them it could wake. */
    public static Injection inject(ServerPlayer injector, ServerPlayer recipient, ItemStack vial, double roll) {
        if (injector != recipient && !recipient.isShiftKeyDown()) return Injection.NOT_CONSENTING;
        var assignment = PlayerAbilityService.getData(recipient).assignedPower();
        // Nothing of the new world's is in a syringe's reach. Said first, whatever they carry (a power, one asleep, or
        // none), so a vial that came through the fall is never spent there and never sickens anyone.
        boolean dormantNew = assignment.filter(entry -> !entry.getValue().isUnlocked() && com.jayptucker.heroesevolved.newpower.NewPowers.is(entry.getKey())).isPresent();
        if (dormantNew || inert(recipient)) {
            // Worldwalking isn't in the blood at all: it wakes when its bearer's heart stops.
            boolean steel = assignment.isEmpty() ? com.jayptucker.heroesevolved.worldwalking.Bearer.is(recipient)
                    : dormantNew && assignment.get().getKey().equals(com.jayptucker.heroesevolved.newpower.NewPowers.WORLDWALKING);
            message(injector, recipient, steel ? "formula.heroesevolved.inject.steel" : "formula.heroesevolved.inject.new_world");
            return Injection.NOTHING_LEFT;
        }
        if (EclipseService.arePowersSuppressed(recipient)) {
            injector.displayClientMessage(Component.translatable("formula.heroesevolved.inject.eclipse"), true);
            return Injection.ECLIPSE;
        }
        BloodPurity purity = vial.getOrDefault(ModItems.BLOOD_PURITY.get(), new BloodPurity(false, 1, "Unknown"));
        if (assignment.isPresent() && assignment.get().getValue().isUnlocked()) {
            consume(injector, vial);
            recipient.hurt(recipient.damageSources().magic(), Math.min(4, Math.max(0, recipient.getHealth() - 1)));
            sicken(recipient, 300);
            message(injector, recipient, "formula.heroesevolved.inject.already_powered");
            return Injection.ALREADY_POWERED;
        }
        // A dormant assignment is already this person's power: the Formula can only wake that one.
        Choice choice = assignment.map(entry -> new Choice(entry.getKey(), false)).orElseGet(() -> next(recipient));
        if (choice == null) {
            message(injector, recipient, "formula.heroesevolved.inject.nothing_left");
            return Injection.NOTHING_LEFT;
        }
        long wait = waitLeft(recipient);
        if (wait > 0) {
            message(injector, recipient, Component.translatable("formula.heroesevolved.inject.too_soon",
                    Math.max(1, (wait + 999) / 1000)));
            return Injection.TOO_SOON;
        }
        consume(injector, vial);
        recipient.serverLevel().playSound(null, recipient.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.4F);
        int earlier = history(recipient).awakenings();
        // A sealed Cryochamber is a controlled environment (+10%); every earlier awakening costs tolerance.
        double chance = chanceFor(recipient, purity);
        long clock = com.jayptucker.heroesevolved.village.Days.clock(recipient.serverLevel());
        if (roll >= chance) {
            recipient.setData(ModDataAttachments.FORMULA_HISTORY, history(recipient).dosed(clock, false));
            // A body that has taken the Formula before fights a failed dose longer.
            sicken(recipient, 600 + 300 * earlier);
            message(injector, recipient, "formula.heroesevolved.inject.rejected");
            return Injection.REJECTED;
        }
        ResourceLocation power = choice.power();
        boolean assigned = assignment.isPresent() || (choice.shared()
                ? PlayerAbilityService.assignShared(recipient, power) : PlayerAbilityService.assignDormantAbility(recipient, power));
        if (!assigned || !AwakeningService.awakenAssigned(recipient)) {
            HeroesEvolved.LOGGER.warn("Formula could not awaken {} for {}", power, recipient.getGameProfile().getName());
            sicken(recipient, 300);
            return Injection.REJECTED;
        }
        recipient.setData(ModDataAttachments.FORMULA_HISTORY, history(recipient).dosed(clock, true));
        recipient.setData(ModDataAttachments.FORMULA_BORN, true);
        recipient.sendSystemMessage(Component.translatable("formula.heroesevolved.inject.awakened").withStyle(ChatFormatting.GOLD));
        if (choice.shared() && assignment.isEmpty()) shared(recipient, power);
        award(recipient, "the_formula");
        return Injection.AWAKENED;
    }

    /** A shared awakening: the new holder learns they are not the only one, and the owner feels it. */
    private static void shared(ServerPlayer recipient, ResourceLocation power) {
        recipient.sendSystemMessage(Component.translatable("formula.heroesevolved.inject.shared").withStyle(ChatFormatting.GOLD));
        PowerOwnershipSavedData.get(recipient.getServer()).owner(power)
                .map(id -> recipient.getServer().getPlayerList().getPlayer(id))
                .filter(owner -> owner != recipient)
                .ifPresent(owner -> owner.sendSystemMessage(Component.translatable("formula.heroesevolved.inject.shared_owner")
                        .withStyle(ChatFormatting.GOLD)));
    }

    private static void consume(ServerPlayer injector, ItemStack vial) {
        if (injector.getAbilities().instabuild) return;
        boolean loaded = FormulaSyringeItem.is(vial);
        vial.shrink(1);
        // A loaded syringe is its own needle; a bare vial (tests, commands) spends one from the inventory.
        if (loaded) return;
        var inventory = injector.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(ModItems.EMPTY_SYRINGE.get())) { stack.shrink(1); return; }
        }
    }

    /** True when the injector carries a needle to deliver the dose (always in creative). */
    public static boolean hasNeedle(ServerPlayer injector) {
        return injector.getAbilities().instabuild || injector.getInventory().contains(new ItemStack(ModItems.EMPTY_SYRINGE.get()));
    }

    /** Never lethal: vanilla poison stops at one heart. */
    private static void sicken(ServerPlayer player, int ticks) {
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, ticks));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks));
        player.addEffect(new MobEffectInstance(MobEffects.POISON, Math.min(ticks, 200)));
    }

    private static void message(ServerPlayer injector, ServerPlayer recipient, String key) {
        message(injector, recipient, Component.translatable(key));
    }

    private static void message(ServerPlayer injector, ServerPlayer recipient, Component text) {
        recipient.sendSystemMessage(text);
        if (injector != recipient) injector.displayClientMessage(text, true);
    }

    static void award(ServerPlayer player, String name) {
        AdvancementHolder advancement = player.getServer().getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, name));
        if (advancement != null) player.getAdvancements().award(advancement, "granted");
    }
}
