package com.jayptucker.heroesevolved.item;

import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sunborn.Daylight;
import com.jayptucker.heroesevolved.sunborn.SunbornNodes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The Lighthouse Lens (docs/relics-and-dungeons.md): the middle of the lamp its keeper saw by; Sunborn's relic, one in a world
 * ({@link Relics}). It holds a second bar of Daylight. The sun alone fills it, once whoever has Sunborn is full themselves and stands
 * under it with this on them; and in either of their hands it pours back into them as they spend theirs. It lends stamina as
 * every relic does. In anybody's hand it throws what light there is ahead of them, and shows them the way in the dark.
 */
public final class LighthouseLensItem extends Item {
    /** How much longer the stamina bar of the owner of Sunborn is while this is in either of their hands. */
    public static final int STAMINA = 100;
    /** What a full one holds: thousandths of its bearer's own bar. */
    public static final int FULL = 1000;
    /** How often it fills or pours, and how long an open noon takes to fill it and it to pour itself out (ticks). */
    private static final int EVERY = 5, FILLS = 400, POURS = 50;
    /** How far ahead it lights, how bright, and only where it is darker than this. */
    private static final int AHEAD = 18, BRIGHT = 13, DARK = 8;

    public LighthouseLensItem() { super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant().component(ModItems.STORED_LIGHT, 0)); }

    public static boolean held(Player player) { return inHand(player, InteractionHand.MAIN_HAND) || inHand(player, InteractionHand.OFF_HAND); }
    private static boolean inHand(Player player, InteractionHand hand) { return player.getItemInHand(hand).getItem() instanceof LighthouseLensItem; }
    /** What it adds to {@code player}'s longest stamina now. */
    public static int stamina(ServerPlayer player) { return held(player) && NewPowers.wields(player, NewPowers.SUNBORN) ? STAMINA : 0; }
    /** How much of its bar is in it, 0 to 1. */
    public static float light(ItemStack stack) { return Mth.clamp(stack.getOrDefault(ModItems.STORED_LIGHT, 0) / (float) FULL, 0, 1); }
    public static void light(ItemStack stack, float share) { stack.set(ModItems.STORED_LIGHT, Math.round(Mth.clamp(share, 0, 1) * FULL)); }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof ServerPlayer p) || p.tickCount % EVERY != 0) return;
        boolean mine = p.getMainHandItem() == stack || p.getOffhandItem() == stack;
        if (NewPowers.wields(p, NewPowers.SUNBORN)) carries(stack, p, mine);
        if (mine) ahead(p);
    }

    /** What it takes from the sun, and what it gives back. */
    private static void carries(ItemStack stack, ServerPlayer p, boolean inHand) {
        Daylight day = Daylight.DAYLIGHT;
        double cap = day.capacity(p), room = cap - day.of(p);
        int has = stack.getOrDefault(ModItems.STORED_LIGHT, 0);
        if (inHand && has > 0 && room > .5 && !day.surging(p)) {
            int pours = (int) Math.min(Math.min(has, (double) FULL * EVERY / POURS), Math.ceil(room / cap * FULL));
            day.give(p, cap * pours / FULL, false);
            day.sync(p, false);
            stack.set(ModItems.STORED_LIGHT, has - pours);
        } else if (room <= .5 && has < FULL) {
            double sun = Daylight.outdoors(p);
            if (sun > 0) stack.set(ModItems.STORED_LIGHT, Math.min(FULL, has + Math.max(1, (int) Math.round(sun * FULL * EVERY / FILLS))));
        }
    }

    /** It lights the way: where they look, and half of the way there. */
    private static void ahead(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), way = p.getLookAngle();
        Vec3 hit = level.clip(new ClipContext(eye, eye.add(way.scale(AHEAD)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getLocation();
        double far = Math.max(0, hit.distanceTo(eye) - .6);
        for (double r : new double[] {far, far * .5}) {
            if (r < 1) continue;
            BlockPos at = BlockPos.containing(eye.add(way.scale(r)));
            if (level.isLoaded(at) && (level.getMaxLocalRawBrightness(at) < DARK || SunbornNodes.lights(level, at))) SunbornNodes.lightBlock(level, Vec3.atCenterOf(at), EVERY * 3, BRIGHT);
        }
    }

    @Override public boolean isBarVisible(ItemStack stack) { return light(stack) > 0; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13 * light(stack)); }
    @Override public int getBarColor(ItemStack stack) { return 0xFFD36B; }
    /** (It fills and pours in the hand without the hand going down for it each time.) */
    @Override public boolean shouldCauseReequipAnimation(ItemStack was, ItemStack now, boolean slot) { return slot || !ItemStack.isSameItem(was, now); }

    // One of a kind (item/Relics): nothing destroys it on the ground, it never despawns, and the void gives it back.
    @Override public boolean canBeHurtBy(ItemStack stack, DamageSource source) { return false; }
    @Override public int getEntityLifespan(ItemStack stack, Level level) { return Integer.MAX_VALUE; }
    @Override public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) { Relics.keep(entity); return false; }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        String key = "item.heroesevolved.lighthouse_lens.";
        lines.add(Component.translatable(key + "lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.ships_compass.one").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable(key + "stored", Math.round(light(stack) * 100)).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(key + "stamina", STAMINA).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(key + "daylight").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(key + "way").withStyle(ChatFormatting.GRAY));
    }
}
