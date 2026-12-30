package com.jayptucker.heroesevolved.telekinesis;

import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.block.AnvilBlock;

/**
 * What a hand's got hold of decides what that hand can do. One question, asked of whatever's in it: the way it's asked of a hand of your
 * own. What it doesn't know, it only carries, and that's never nothing: it can still be thrown at somebody.
 */
public enum Uses {
    /** An empty hand. The only kind that can catch. */ NOTHING,
    /** Fights by itself, at whoever they're looking at. */ WEAPON,
    /** Gets in the way. */ SHIELD,
    /** Goes on ahead. */ LIGHT,
    /** Pours, or fills. */ BUCKET,
    /** Shoots, and wants the other hand for the string. */ BOW,
    /** Hits like a weapon, worse; and with Busy Hands it works beside them. */ TOOL,
    /** Breaks where it's thrown. */ POTION,
    /** A club, and in the way of arrows. */ SOMEBODY,
    /** Carried, with whoever's sitting in it. */ VEHICLE,
    /** Lit. Carried, but not for long. */ LIT,
    /** Only carried. */ THING;

    /** The dimmest thing that's any use as a lamp. */
    private static final int LAMP = 7;

    public static Uses of(ItemStack s) {
        if (s.isEmpty()) return NOTHING;
        var item = s.getItem();
        if (item instanceof ShieldItem || s.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SHIELD_BLOCK)) return SHIELD;
        if (item instanceof BowItem || item instanceof CrossbowItem) return BOW;
        if (item instanceof BucketItem) return BUCKET;
        if (item instanceof ThrowablePotionItem) return POTION;
        if (item instanceof SwordItem || item instanceof AxeItem || item instanceof TridentItem || item instanceof MaceItem || s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES)) return WEAPON;
        if (item instanceof DiggerItem || item instanceof ShearsItem) return TOOL;
        if (lamp(s) >= LAMP) return LIGHT;
        return hits(s) >= 4 ? WEAPON : THING;
    }
    public static Uses of(Entity e) {
        return e == null ? NOTHING : e instanceof LivingEntity ? SOMEBODY : e instanceof PrimedTnt ? LIT : e instanceof VehicleEntity ? VEHICLE : THING;
    }
    /** How bright it is, held up. */
    public static int lamp(ItemStack s) { return s.getItem() instanceof BlockItem b ? b.getBlock().defaultBlockState().getLightEmission() : 0; }
    /** What it does to somebody it's swung at, before anything's enchanted: 1 for something nobody would swing. */
    public static float hits(ItemStack s) {
        double damage = 1;
        for (var entry : s.getAttributeModifiers().modifiers())
            if (entry.attribute().value() == Attributes.ATTACK_DAMAGE.value() && entry.modifier().operation() == AttributeModifier.Operation.ADD_VALUE) damage += entry.modifier().amount();
        return (float) damage;
    }
    /** How heavy it is, where an axe is 1: a chicken's hardly anything, a cow's 2, a horse is 5 and an anvil's worse than you'd think. */
    public static double weight(ItemStack s) {
        if (s.getItem() instanceof BlockItem b) {
            if (b.getBlock() instanceof AnvilBlock) return 6;
            return Mth.clamp(Math.abs(b.getBlock().defaultDestroyTime()) * .8, .15, 5);
        }
        return s.isDamageableItem() ? 1 : .15;
    }
    public static double weight(Entity e) { return Mth.clamp(KineticGeometry.bulk(e) * 1.75, .1, 9); }
    public static double weight(FarHand h) { return h.body != null ? weight(h.body) : h.stack.isEmpty() ? 0 : weight(h.stack); }
}
