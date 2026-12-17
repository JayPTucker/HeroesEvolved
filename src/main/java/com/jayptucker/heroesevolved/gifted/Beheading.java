package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/**
 * The one finisher (December 2026; the sixty solo finishers were replaced by two-player combos, Trello #266). A renegade
 * with Regeneration mends whatever you do to it, so its head is the way to end it: worn down to
 * {@link RenegadeGeometry#BEHEAD_HEALTH} its neck is open (a cut line glows round it, {@code GiftArt}), and a full swing
 * of a sword or an axe (Hiro's sword too) takes its head. It dies for good: no caps, no second life, no getting up.
 * Any other blow, and every other renegade, fights on as before.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Beheading {
    /** The cut's damage: far past any renegade's health, and still finite after every multiplier on it. */
    static final float KILL = 1_000_000F;

    private Beheading() {}

    /** Whether {@code g}'s head can be taken now: a renegade with Regeneration, worn down, not being brought back. */
    public static boolean open(GiftedMob g) {
        Mob mob = g.mob;
        return g.fight != null && g.gift.power().equals(ModAbilities.REGENERATION_ID) && mob.isAlive()
                && mob.getHealth() <= mob.getMaxHealth() * RenegadeGeometry.BEHEAD_HEALTH && !Mercy.returning(mob);
    }

    /** A blade that can take a head: any sword or axe, tagged or built on vanilla's (Hiro's sword is one). */
    public static boolean blade(ItemStack stack) {
        return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem;
    }

    /** A player's melee swing, before vanilla's blow: an open neck and a full swing of a blade take the head instead. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void swing(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isSpectator()) return;
        GiftedMob g = GiftedMobs.of(event.getTarget());
        if (g == null || !open(g) || !blade(p.getMainHandItem()) || p.getAttackStrengthScale(.5F) < RenegadeGeometry.BEHEAD_SWING) return;
        event.setCanceled(true);
        p.resetAttackStrengthTicker();
        behead(g, p);
    }

    /** Takes {@code g}'s head: the cut, the sound, and death by {@code by}'s hand. Public for tests and previews. */
    public static void behead(GiftedMob g, ServerPlayer by) {
        Mob mob = g.mob;
        if (!(mob.level() instanceof ServerLevel level) || !mob.isAlive()) return;
        Vec3 feet = mob.position(), neck = RenegadeGeometry.neck(mob, feet);
        // Origin the neck, target the swing's side (the head flies away from it); scale the neck's height, for the floor.
        SetPiecePayload.send(level, Piece.GIFT_BEHEAD, neck, by.getEyePosition(), (float) (neck.y - feet.y), mob);
        level.playSound(null, neck.x, neck.y, neck.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.3F, .6F);
        level.playSound(null, neck.x, neck.y, neck.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.1F, .55F);
        // Its heartbeat, the sound of every mend it made, stops.
        level.playSound(null, neck.x, neck.y, neck.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.6F, .45F);
        by.getMainHandItem().hurtAndBreak(1, by, EquipmentSlot.MAINHAND);
        Component line = Component.literal(by.getName().getString() + " takes " + g.gift.name() + "'s head. That, it can't mend.")
                .withStyle(ChatFormatting.DARK_RED);
        for (ServerPlayer p : g.near(48)) p.displayClientMessage(line, true);
        // A kill that passes every guard (its caps, its second life), credited to the swing. Finite: a faltering mob takes
        // a quarter more (GiftedMobs.incoming), which made Float.MAX_VALUE infinite, and the absorption step's infinity
        // less infinity left its health NaN, neither alive nor dead (the first preview caught it).
        DamageSource cut = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.GENERIC_KILL), by);
        mob.hurt(cut, KILL);
    }
}
