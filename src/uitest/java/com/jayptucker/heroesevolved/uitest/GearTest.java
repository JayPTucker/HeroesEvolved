package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.Careful;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every set of armour there is in the game, other mods' too, on everyone in whatever preview is running, another in each frame, with
 * something enchanted in each hand ({@code tools/gear.init.gradle}): a cutscene that can't draw one of them stops the game here and not
 * in somebody's world, and one that is only left out of it ({@link Careful}) is named in the report. Only this client's picture of them is
 * dressed, so no driver's own checks see any of it.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class GearTest {
    private GearTest() {}

    private static final String WEAR = System.getProperty("heroes.gear", "");
    private static final int EVERY = Integer.getInteger("heroes.gear.every", 0);
    private static List<Map<EquipmentSlot, ItemStack>> sets;
    private static List<ItemStack> held;
    private static long turn = -1;
    private static final Set<String> LEFT_OUT = new HashSet<>();

    private static ItemStack lit(Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return stack;
    }

    private static void gather() {
        List<String> only = WEAR.equals("all") ? List.of("") : Arrays.stream(WEAR.split(",")).map(String::trim).toList();
        Map<String, Map<EquipmentSlot, ItemStack>> found = new LinkedHashMap<>();
        held = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (only.stream().noneMatch(id.toString()::startsWith)) continue;
            ItemStack stack = lit(item);
            EquipmentSlot slot = item instanceof ArmorItem armour ? armour.getEquipmentSlot() : item instanceof ElytraItem ? EquipmentSlot.CHEST
                    : item instanceof net.minecraft.world.item.Equipable e ? e.getEquipmentSlot() : null;
            if (slot != null && slot.isArmor()) {
                // (One that is the only one of its kind for its place makes a set of its own.)
                String material = id.getNamespace() + ":" + (item instanceof ArmorItem armour ? armour.getMaterial().getRegisteredName() + "/" + armour.getClass().getName() : id.getPath());
                String key = material;
                for (int i = 2; found.containsKey(key) && found.get(key).containsKey(slot); i++) key = material + "#" + i;
                found.computeIfAbsent(key, k -> new EnumMap<>(EquipmentSlot.class)).put(slot, stack);
            } else if (stack.getMaxStackSize() == 1) held.add(stack);
        }
        sets = new ArrayList<>(found.values());
        if (held.isEmpty()) held.addAll(List.of(lit(Items.NETHERITE_SWORD), lit(Items.TRIDENT), lit(Items.SHIELD), lit(Items.COMPASS)));
        PreviewQuiet.report("GEAR " + sets.size() + " sets of armour and " + held.size() + " things to hold, from "
                + found.keySet().stream().map(k -> k.substring(0, k.indexOf(':'))).distinct().toList());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void dress(RenderFrameEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (WEAR.isEmpty() || mc.level == null || mc.player == null) return;
        for (String name : Careful.failed().keySet()) if (LEFT_OUT.add(name)) PreviewQuiet.report("GEAR left out of the picture: " + name);
        if (sets == null) gather();
        long now = EVERY > 0 ? mc.level.getGameTime() / EVERY : turn + 1;
        if (now == turn) return;
        turn = now;
        int i = 0;
        for (AbstractClientPlayer p : mc.level.players()) {
            int n = (int) Math.floorMod(now + 7L * i++, (long) Integer.MAX_VALUE);
            if (!sets.isEmpty()) {
                var set = sets.get(n % sets.size());
                for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor() && slot != EquipmentSlot.BODY) p.setItemSlot(slot, set.getOrDefault(slot, ItemStack.EMPTY).copy());
            }
            // (Their own in every other tick: a film may look at what they hold.)
            if (p != mc.player) p.setItemSlot(EquipmentSlot.MAINHAND, held.get((n * 5) % held.size()).copy());
            p.setItemSlot(EquipmentSlot.OFFHAND, held.get((n * 5 + 2) % held.size()).copy());
        }
    }
}
