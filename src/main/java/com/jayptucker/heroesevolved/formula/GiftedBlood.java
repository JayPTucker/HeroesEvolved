package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/**
 * Regenerative blood from someone who isn't a player: a gifted healer (a village's Healer, a travelling healer, any
 * villager whose gift is Regeneration) or a renegade that regenerates. This is the Formula's way in for a world with no
 * Regeneration player, single-player above all.
 *
 * <ul>
 *   <li><b>Bought.</b> Use an Empty Syringe on a friendly healer: they give a vial for emeralds ({@code healerPrice}),
 *       unless their village thinks badly of you.</li>
 *   <li><b>Forced.</b> Crouch and use it on one who can't resist (asleep, frozen, held, stopped, badly hurt), or use it
 *       on a hostile one in that state. It hurts them, drains them, and a village remembers.</li>
 * </ul>
 * Either way the donor rests ({@code healerRestDays}) before giving or losing blood again. Done through
 * {@code EntityInteract} (which MCA's humans post too: {@code compat/mca/McaLink.usedAt}), so a villager's trade screen
 * never opens over it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class GiftedBlood {
    /** On the donor: the calendar time ({@link Days#clock}) of the last vial given or taken. */
    public static final String LAST_DRAWN = HeroesEvolved.MOD_ID + "_blood_drawn";
    /** What a forced draw takes off a villager's standing with their village. */
    public static final int FORCED_STANDING = -3;

    public enum Draw { BOUGHT, FORCED, UNPAID, RESTING, DISTRUSTED, NOT_HELPLESS, DISABLED, NEW_WORLD }

    private GiftedBlood() {}

    /** True for someone, not a player, whose blood regenerates: a gift of Regeneration, awake or dormant. */
    public static boolean regenerative(LivingEntity entity) {
        return !(entity instanceof Player) && !claire(entity) && ModAbilities.REGENERATION_ID.equals(GiftedMobs.powerOf(entity));
    }

    /** Claire at home (story/claire/ClaireHome): she won't give blood, and never counts as a gifted healer. */
    public static boolean claire(LivingEntity entity) {
        return entity instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c
                && c.role() == com.jayptucker.heroesevolved.story.companion.CompanionEntity.Role.CLAIRE;
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget() instanceof LivingEntity target && claire(target) && event.getItemStack().is(ModItems.EMPTY_SYRINGE.get())
                && event.getEntity() instanceof ServerPlayer asker) {
            asker.sendSystemMessage(Component.translatable("companion.heroesevolved.claire.syringe", target.getName()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            com.jayptucker.heroesevolved.story.dialogue.Speech.say(asker, target, target.getName().copy().withStyle(ChatFormatting.GOLD), 112,
                    Component.translatable("companion.heroesevolved.claire.syringe.say"), false);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (!(event.getTarget() instanceof LivingEntity donor) || !event.getItemStack().is(ModItems.EMPTY_SYRINGE.get())
                || !(event.getEntity() instanceof ServerPlayer holder) || !regenerative(donor)) return;
        explain(holder, donor, draw(holder, donor, event.getItemStack()));
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** {@code holder} uses {@code syringe} on {@code donor}, who must be {@link #regenerative}. */
    public static Draw draw(ServerPlayer holder, LivingEntity donor, ItemStack syringe) {
        ServerLevel level = holder.serverLevel();
        // Asked before the price, the needle or their trust: over there nobody is bled for a Formula that does nothing.
        if (FormulaService.inertIn(level)) return Draw.NEW_WORLD;
        boolean friendly = !GiftedMobs.isEvil(donor);
        long now = Days.clock(level);
        long last = donor.getPersistentData().contains(LAST_DRAWN) ? donor.getPersistentData().getLong(LAST_DRAWN) : -1;
        long rest = Math.round(COMMON.formulaHealerRestDays.get() * Days.DAY);
        boolean resting = last >= 0 && now >= last && now - last < rest;

        if (friendly && !holder.isShiftKeyDown()) {
            if (donor instanceof Villager villager && villager.getPlayerReputation(holder) < 0) return Draw.DISTRUSTED;
            if (resting) return Draw.RESTING;
            int price = COMMON.formulaHealerPrice.get();
            if (!holder.getAbilities().instabuild && holder.getInventory().countItem(Items.EMERALD) < price) return Draw.UNPAID;
            if (!holder.getAbilities().instabuild) pay(holder, price);
            donor.getPersistentData().putLong(LAST_DRAWN, now);
            FormulaService.give(holder, syringe, sample(donor, true));
            FormulaService.splash(donor);
            Shouts.talk(level, donor, "Hold still... there. Use it well.", 80);
            holder.displayClientMessage(Component.translatable("formula.heroesevolved.healer.bought", donor.getName(), price)
                    .withStyle(ChatFormatting.AQUA), true);
            if (donor instanceof Villager villager) villager.getGossips().add(holder.getUUID(), GossipType.MINOR_POSITIVE, 5);
            return Draw.BOUGHT;
        }

        if (!COMMON.formulaAllowForcedDraws.get()) return Draw.DISABLED;
        if (resting) return Draw.RESTING;
        if (!FormulaService.isHelpless(donor)) return Draw.NOT_HELPLESS;
        donor.getPersistentData().putLong(LAST_DRAWN, now);
        donor.hurt(holder.damageSources().playerAttack(holder), Math.min(FormulaService.FORCED_DAMAGE, Math.max(0, donor.getHealth() - 1)));
        donor.addEffect(new MobEffectInstance(ModItems.DRAINED, FormulaService.DRAINED_TICKS));
        donor.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, FormulaService.DRAINED_TICKS, 1));
        FormulaService.give(holder, syringe, sample(donor, false));
        FormulaService.splash(donor);
        if (friendly) {
            // Taking a healer's blood is a wrong done to their village, remembered like one.
            if (donor instanceof Villager villager) villager.getGossips().add(holder.getUUID(), GossipType.MAJOR_NEGATIVE, 25);
            VillageMemory.thanked(level, donor.blockPosition(), holder, FORCED_STANDING);
            if (!donor.isSleeping()) Shouts.talk(level, donor, "Get away from me!", 80);
        }
        holder.displayClientMessage(Component.translatable(friendly ? "formula.heroesevolved.healer.forced"
                : "formula.heroesevolved.forced", donor.getName()).withStyle(ChatFormatting.DARK_RED), true);
        return Draw.FORCED;
    }

    /** Says why a draw was refused, and how to get one. */
    public static void explain(ServerPlayer holder, LivingEntity donor, Draw result) {
        Component text = switch (result) {
            case UNPAID -> Component.translatable("formula.heroesevolved.healer.unpaid", donor.getName(), COMMON.formulaHealerPrice.get());
            case RESTING -> Component.translatable("formula.heroesevolved.healer.resting", donor.getName());
            case DISTRUSTED -> Component.translatable("formula.heroesevolved.healer.distrusted", donor.getName());
            case NOT_HELPLESS -> Component.translatable(GiftedMobs.isEvil(donor) ? "formula.heroesevolved.healer.fights"
                    : "formula.heroesevolved.healer.not_helpless", donor.getName());
            case DISABLED -> Component.translatable("formula.heroesevolved.healer.disabled");
            case NEW_WORLD -> Component.translatable("formula.heroesevolved.healer.new_world", donor.getName());
            default -> null;
        };
        if (text != null) holder.displayClientMessage(text, true);
    }

    /** The blood's strength follows the gift's: an Uncommon healer counts as Level 1, a Mythic one as Level 10. */
    static int level(LivingEntity donor) {
        GiftedMob gifted = GiftedMobs.of(donor);
        if (gifted == null) return 1;
        return switch (gifted.gift().rarity()) {
            case UNCOMMON -> 1;
            case RARE -> 3;
            case EPIC -> 6;
            case MYTHIC -> 10;
        };
    }

    private static ItemStack sample(LivingEntity donor, boolean donated) {
        ItemStack stack = new ItemStack(ModItems.BLOOD_SAMPLE.get());
        stack.set(ModItems.BLOOD_PURITY.get(), new BloodPurity(donated, level(donor), donor.getName().getString()));
        return stack;
    }

    private static void pay(ServerPlayer holder, int price) {
        var inventory = holder.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && price > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(Items.EMERALD)) continue;
            int take = Math.min(price, stack.getCount());
            stack.shrink(take);
            price -= take;
        }
    }
}
