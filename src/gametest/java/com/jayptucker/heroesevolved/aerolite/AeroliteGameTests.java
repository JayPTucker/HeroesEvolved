package com.jayptucker.heroesevolved.aerolite;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Aerolite (docs/aerolite.md): the lift carries players and items to its reach and Sneak sinks; dropped Aerolite hovers
 * and never drifts off; each armour piece lightens and the boots end fall damage; full-strength blade hits knock foes up
 * but never bosses; netherite gear upgrades at a smithing table with no template; and the ore is placed only in the new
 * world's End.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AeroliteGameTests {
    /** A fake player whose next swing is a full one (fake players aren't ticked, so their swing never recharges). */
    private static final class Tester extends FakePlayer {
        Tester(GameTestHelper h) { super(h.getLevel(), new GameProfile(UUID.randomUUID(), "aerolite-test")); }
        void charge() { attackStrengthTicker = 100; }
    }

    private static Tester player(GameTestHelper h, Vec3 at) {
        Tester p = new Tester(h);
        p.setPos(at);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        return p;
    }

    /** The first open block over the template's floor at (x, z), relative (the floor's height is the template's). */
    private static int ground(GameTestHelper h, int x, int z) {
        for (int y = 5; y >= -1; y--) if (!h.getBlockState(new BlockPos(x, y, z)).isAir()) return y + 1;
        return 0;
    }

    /** A lift of {@code blocks} stacked on the floor at (x, z); returns the relative height of the open air over it. */
    private static int lift(GameTestHelper h, int x, int z, int blocks) {
        int g = ground(h, x, z);
        for (int y = g; y < g + blocks; y++) h.setBlock(new BlockPos(x, y, z), ModBlocks.AEROLITE_BLOCK.get());
        return g + blocks;
    }

    private static void clear(GameTestHelper h, int x, int z, int from, int to) {
        for (int y = from; y <= to; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
    }

    /** One player tick the way the client runs it: the lift sets the move, the move happens, then gravity and drag. */
    private static void step(FakePlayer p, boolean sinking) {
        AeroliteLift.carry(p, sinking);
        p.move(MoverType.SELF, p.getDeltaMovement());
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, (v.y - p.getGravity()) * 0.98, v.z);
    }

    // Sky access: the template's barrier lid would stop anything rising past its sixth block.
    @GameTest(template = "rewind_empty", batch = "aerolite.lift", skyAccess = true)
    public static void aLiftCarriesUpToItsReachAndSneakSinks(GameTestHelper h) {
        int open = lift(h, 5, 5, 2);
        Vec3 feet = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, open, 5)));
        double top = feet.y + 2 * AeroliteLift.REACH_PER_BLOCK;
        Tester p = player(h, feet);
        try {
            h.assertTrue(Math.abs(AeroliteLift.top(h.getLevel(), p.getX(), p.getY(), p.getZ()) - top) < 1e-9,
                    "Two blocks of Aerolite lift twelve: " + AeroliteLift.top(h.getLevel(), p.getX(), p.getY(), p.getZ()) + " vs " + top);
            double fastest = 0, highest = p.getY();
            for (int tick = 0; tick < 160; tick++) {
                double before = p.getY();
                step(p, false);
                fastest = Math.max(fastest, p.getY() - before);
                highest = Math.max(highest, p.getY());
            }
            h.assertTrue(fastest > AeroliteLift.SPEED * 0.9 && fastest <= AeroliteLift.SPEED + 1e-6,
                    "It climbs at about a quarter of a block a tick, never faster: " + fastest);
            h.assertTrue(Math.abs(p.getY() - top) < 0.2, "It holds them at its top so they can step off: " + (p.getY() - top));
            h.assertTrue(highest < top + 0.3, "It doesn't fling them past its top: " + (highest - top));
            h.assertTrue(p.fallDistance == 0, "Over a lift there is no fall");
            double held = p.getY();
            for (int tick = 0; tick < 40; tick++) step(p, true);
            h.assertTrue(held - p.getY() > 3, "Holding Sneak sinks them: " + (held - p.getY()));
            h.assertTrue(p.getY() - held > -AeroliteLift.SINK * 41, "Slowly: " + (held - p.getY()));
            h.assertTrue(CommonHooks.onLivingFall(p, 20, 1) == null, "A landing over a lift does no harm");
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, open, 2))));
            h.assertTrue(!AeroliteLift.over(p) && CommonHooks.onLivingFall(p, 20, 1) != null, "Off the lift, a fall is a fall");
            h.succeed();
        } finally {
            clear(h, 5, 5, open - 2, open - 1);
        }
    }

    @GameTest(template = "rewind_empty", batch = "aerolite.reach", skyAccess = true)
    public static void liftReachIsSixABlockUpToFortyEightAndNeedsOpenAir(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        int one = lift(h, 2, 2, 1), three = lift(h, 5, 5, 3), nine = lift(h, 8, 8, 9);
        try {
            h.assertTrue(AeroliteLift.reach(level, h.absolutePos(new BlockPos(2, one - 1, 2))) == 6, "One block lifts six");
            h.assertTrue(AeroliteLift.reach(level, h.absolutePos(new BlockPos(5, three - 1, 5))) == 18, "Three blocks lift eighteen");
            h.assertTrue(AeroliteLift.reach(level, h.absolutePos(new BlockPos(8, nine - 1, 8))) == AeroliteLift.MAX_REACH, "Nine lift no more than 48");
            Vec3 over = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, one, 2)));
            h.assertTrue(!Double.isNaN(AeroliteLift.top(level, over.x, over.y + 3, over.z)), "Open air above a lift is carried");
            h.assertTrue(Double.isNaN(AeroliteLift.top(level, over.x, over.y + 8, over.z)), "Past its reach, nothing");
            h.setBlock(new BlockPos(2, one, 2), Blocks.STONE_SLAB);
            h.assertTrue(Double.isNaN(AeroliteLift.top(level, over.x, over.y + 3, over.z)), "Something solid in the column stops it");
            h.setBlock(new BlockPos(2, one, 2), Blocks.WATER);
            h.assertTrue(Double.isNaN(AeroliteLift.top(level, over.x, over.y + 3, over.z)), "So does water");
            h.succeed();
        } finally {
            clear(h, 2, 2, one - 1, one);
            clear(h, 5, 5, three - 3, three - 1);
            clear(h, 8, 8, nine - 9, nine - 1);
        }
    }

    @GameTest(template = "rewind_empty", batch = "aerolite.lift_items", timeoutTicks = 200, skyAccess = true)
    public static void itemsRideALiftToItsTop(GameTestHelper h) {
        int open = lift(h, 5, 5, 1);
        Vec3 start = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, open, 5)));
        double top = start.y + AeroliteLift.REACH_PER_BLOCK;
        ItemEntity stick = new ItemEntity(h.getLevel(), start.x, start.y + 0.05, start.z, new ItemStack(Items.STICK));
        stick.setDeltaMovement(Vec3.ZERO);
        stick.setNeverPickUp();
        h.getLevel().addFreshEntity(stick);
        h.runAfterDelay(120, () -> {
            try {
                h.assertTrue(stick.isAlive(), "The stick is still there");
                h.assertTrue(Math.abs(stick.getY() - top) < 0.5, "It rode the lift to its top: " + (stick.getY() - top));
                h.succeed();
            } finally {
                stick.discard();
                clear(h, 5, 5, open - 1, open - 1);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "aerolite.float", timeoutTicks = 240, skyAccess = true)
    public static void aeroliteDropsHoverAndNeverFlyOff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        int g = ground(h, 4, 4);
        double floor = h.absolutePos(new BlockPos(0, g, 0)).getY();
        List<ItemEntity> drops = new ArrayList<>();
        Vec3[] starts = {new Vec3(2.5, g, 2.5), new Vec3(6.5, g + 0.5, 6.5), new Vec3(2.5, g + 0.5, 8.5)};
        Vec3[] pushes = {Vec3.ZERO, new Vec3(0, 1.2, 0), new Vec3(0.6, 0.3, 0)};
        Item[] items = {ModItems.AEROLITE_INGOT.get(), ModItems.RAW_AEROLITE.get(), ModItems.AEROLITE_BLOCK.get()};
        for (int i = 0; i < 3; i++) {
            Vec3 at = h.absoluteVec(starts[i]);
            ItemEntity drop = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(items[i]));
            drop.setDeltaMovement(pushes[i]);
            drop.setNeverPickUp();
            level.addFreshEntity(drop);
            drops.add(drop);
        }
        double[] highest = {Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
        h.onEachTick(() -> {
            for (int i = 0; i < 3; i++) highest[i] = Math.max(highest[i], drops.get(i).getY());
        });
        h.runAfterDelay(160, () -> {
            try {
                for (int i = 0; i < 3; i++) {
                    ItemEntity drop = drops.get(i);
                    String name = drop.getItem().getHoverName().getString();
                    h.assertTrue(drop.isAlive() && drop.isNoGravity(), name + " is still there, floating");
                    double over = drop.getY() - floor;
                    h.assertTrue(Math.abs(over - AeroliteFloat.HOVER) < AeroliteFloat.BOB + 0.15,
                            name + " hovers about 1.5 over the ground: " + over);
                    h.assertTrue(highest[i] - floor < 8, name + " never flies off: it rose at most " + (highest[i] - floor));
                    Vec3 start = h.absoluteVec(starts[i]);
                    h.assertTrue(Math.hypot(drop.getX() - start.x, drop.getZ() - start.z) < 6,
                            name + " doesn't drift away: " + Math.hypot(drop.getX() - start.x, drop.getZ() - start.z));
                    // Picked up as usual: a player standing on the ground under it reaches it.
                    Tester p = player(h, new Vec3(drop.getX() + 0.6, floor, drop.getZ()));
                    h.assertTrue(p.getBoundingBox().inflate(1.0, 0.5, 1.0).intersects(drop.getBoundingBox()),
                            name + " is within a standing player's reach");
                }
                // With nothing under it close enough, a piece just falls.
                Vec3 high = h.absoluteVec(new Vec3(4.5, g + AeroliteFloat.SEARCH + 6, 4.5));
                h.assertTrue(Double.isNaN(AeroliteFloat.ground(level, high.x, high.y, high.z)), "No ground within reach that high");
                ItemEntity lone = new ItemEntity(level, high.x, high.y, high.z, new ItemStack(ModItems.AEROLITE_INGOT.get()));
                lone.setDeltaMovement(Vec3.ZERO);
                AeroliteFloat.hover(lone);
                h.assertTrue(lone.getDeltaMovement().y < 0, "So high up, it falls until there is ground");
                h.succeed();
            } finally {
                drops.forEach(ItemEntity::discard);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "aerolite.armour")
    public static void eachArmourPieceLightensAndTheBootsEndFallDamage(GameTestHelper h) {
        Tester p = player(h, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 1, 2))));
        double gravity = p.getAttributeValue(Attributes.GRAVITY);
        List<ArmorItem> pieces = List.of(AeroliteItems.HELMET.get(), AeroliteItems.CHESTPLATE.get(), AeroliteItems.LEGGINGS.get(),
                AeroliteItems.BOOTS.get());
        int[] defence = {4, 9, 7, 4};
        int worn = 0;
        for (ArmorItem piece : pieces) {
            h.assertTrue(p.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER) == 1, "No boots yet, falls still hurt");
            ItemStack stack = new ItemStack(piece);
            EquipmentSlot slot = piece.getEquipmentSlot();
            h.assertTrue(piece.getDefense() == defence[worn] && piece.getToughness() == AeroliteItems.TOUGHNESS,
                    piece + " has its defence and toughness: " + piece.getDefense() + ", " + piece.getToughness());
            stack.forEachModifier(slot, (attribute, modifier) -> p.getAttribute(attribute).addTransientModifier(modifier));
            worn++;
            double expected = gravity * Math.pow(1 - AeroliteArmorItem.LIGHTNESS, worn);
            h.assertTrue(Math.abs(p.getAttributeValue(Attributes.GRAVITY) - expected) < 1e-9,
                    worn + " pieces leave " + expected + " gravity, got " + p.getAttributeValue(Attributes.GRAVITY));
            h.assertTrue(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 0, "It is light: no knockback resistance");
        }
        h.assertTrue(p.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER) == 0, "The boots end fall damage");
        h.assertTrue(p.getAttributeValue(Attributes.ARMOR) == 24 && Math.abs(p.getAttributeValue(Attributes.ARMOR_TOUGHNESS) - 14) < 1e-6,
                "A full set gives 24 armour and 14 toughness: " + p.getAttributeValue(Attributes.ARMOR));

        // The full set's drift: only with all four worn, only while Jump is held.
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(AeroliteItems.HELMET.get()));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(AeroliteItems.CHESTPLATE.get()));
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(AeroliteItems.LEGGINGS.get()));
        p.setOnGround(false);
        p.setDeltaMovement(0, -1, 0);
        h.assertTrue(!AeroliteArmorItem.glide(p, true), "Three pieces don't drift");
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(AeroliteItems.BOOTS.get()));
        h.assertTrue(!AeroliteArmorItem.glide(p, false) && p.getDeltaMovement().y == -1, "Without Jump held, a fall is a fall");
        for (int i = 0; i < 12; i++) AeroliteArmorItem.glide(p, true);
        h.assertTrue(Math.abs(p.getDeltaMovement().y + AeroliteArmorItem.GLIDE) < 0.01,
                "Holding Jump, the full set drifts down at a tenth of a block a tick: " + p.getDeltaMovement().y);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "aerolite.knock_up", timeoutTicks = 80)
    public static void fullSwingsKnockFoesUpButNeverBosses(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Husk husk = h.spawn(EntityType.HUSK, new BlockPos(5, ground(h, 5, 5), 5));
        husk.setNoAi(true);
        Tester p = player(h, husk.position().add(1.5, 0, 0));
        level.addNewPlayer(p);
        try {
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(AeroliteItems.SWORD.get()));
            p.charge();
            p.attack(husk);
            h.assertTrue(husk.getDeltaMovement().y >= AeroliteWeapons.KNOCK_UP - 1e-6,
                    "A full swing of the sword throws a foe up: " + husk.getDeltaMovement().y);

            husk.setDeltaMovement(Vec3.ZERO);
            husk.invulnerableTime = 0;
            p.attack(husk);
            h.assertTrue(husk.getDeltaMovement().y < AeroliteWeapons.KNOCK_UP - 0.05,
                    "A tap (the swing just spent) only knocks back: " + husk.getDeltaMovement().y);

            husk.setDeltaMovement(Vec3.ZERO);
            husk.invulnerableTime = 0;
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(AeroliteItems.AXE.get()));
            p.charge();
            p.attack(husk);
            h.assertTrue(husk.getDeltaMovement().y >= AeroliteWeapons.KNOCK_UP - 1e-6, "So does the axe");

            husk.setDeltaMovement(Vec3.ZERO);
            husk.invulnerableTime = 0;
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(AeroliteItems.PICKAXE.get()));
            p.charge();
            p.attack(husk);
            h.assertTrue(husk.getDeltaMovement().y < AeroliteWeapons.KNOCK_UP - 0.05, "Not the pickaxe");

            // Bosses stand firm. Made but never added, so they never wake.
            for (EntityType<? extends LivingEntity> type : List.of(EntityType.WITHER, EntityType.ENDER_DRAGON, EntityType.WARDEN)) {
                LivingEntity boss = type.create(level);
                boss.setPos(husk.position());
                boss.setDeltaMovement(Vec3.ZERO);
                p.charge();
                h.assertTrue(!AeroliteWeapons.liftable(boss) && !AeroliteWeapons.knockUp(boss, p) && boss.getDeltaMovement().y == 0,
                        type.getDescriptionId() + " is never knocked up");
                boss.discard();
            }
            h.succeed();
        } finally {
            p.discard();
            husk.discard();
        }
    }

    @GameTest(template = "rewind_empty", batch = "aerolite.smithing")
    public static void netheriteGearUpgradesWithAnIngotAndNoTemplate(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Item[] netherite = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS,
                Items.NETHERITE_SWORD, Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL, Items.NETHERITE_HOE};
        var gear = AeroliteItems.gear();
        ItemStack ingot = new ItemStack(ModItems.AEROLITE_INGOT.get());
        for (int i = 0; i < netherite.length; i++) {
            var input = new SmithingRecipeInput(ItemStack.EMPTY, new ItemStack(netherite[i]), ingot);
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, level);
            h.assertTrue(recipe.isPresent(), netherite[i] + " upgrades with the template slot empty");
            h.assertTrue(recipe.get().value().assemble(input, level.registryAccess()).is(gear.get(i).get()),
                    netherite[i] + " becomes " + gear.get(i).getId());
        }

        // Through the real smithing table: enchantments and the name carry over; a template in the slot stops it.
        BlockPos table = new BlockPos(1, ground(h, 1, 1), 1);
        h.setBlock(table, Blocks.SMITHING_TABLE);
        Tester p = player(h, Vec3.atBottomCenterOf(h.absolutePos(table.east())));
        SmithingMenu menu = new SmithingMenu(1, p.getInventory(), ContainerLevelAccess.create(level, h.absolutePos(table)));
        ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
        sword.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Skyward"));
        menu.getSlot(SmithingMenu.BASE_SLOT).set(sword);
        menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(ingot.copy());
        ItemStack made = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
        h.assertTrue(made.is(AeroliteItems.SWORD.get()), "The table makes an Aerolite Sword with no template: " + made);
        h.assertTrue(made.getEnchantments().getLevel(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SHARPNESS)) == 3, "Sharpness III carries over");
        h.assertTrue("Skyward".equals(made.getHoverName().getString()), "So does its name");
        menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        h.assertTrue(menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "A template in the slot is no Aerolite recipe");
        h.setBlock(table, Blocks.AIR);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "aerolite.ore")
    public static void theOreIsMinedWithDiamondAndDropsRawAerolite(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var ore = ModBlocks.AEROLITE_ORE.get().defaultBlockState();
        BlockPos pos = h.absolutePos(new BlockPos(3, 1, 3));
        h.assertTrue(ore.requiresCorrectToolForDrops() && !new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(ore)
                && new ItemStack(Items.DIAMOND_PICKAXE).isCorrectToolForDrops(ore), "It needs a diamond pickaxe");
        h.assertTrue(ore.getLightEmission(level, pos) == 3 && ore.getBlock().getExplosionResistance() >= 1200,
                "It glows faintly and shrugs off blasts");
        List<ItemStack> drops = Block.getDrops(ore, level, pos, null, null, new ItemStack(Items.DIAMOND_PICKAXE));
        h.assertTrue(drops.size() == 1 && drops.get(0).is(ModItems.RAW_AEROLITE.get()), "A diamond pickaxe gets Raw Aerolite: " + drops);
        ItemStack silk = new ItemStack(Items.DIAMOND_PICKAXE);
        silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        drops = Block.getDrops(ore, level, pos, null, null, silk);
        h.assertTrue(drops.size() == 1 && drops.get(0).is(ModItems.AEROLITE_ORE.get()), "Silk Touch gets the ore: " + drops);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "aerolite.worldgen")
    public static void theOreIsPlacedOnlyInTheNewWorldsEnd(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var server = level.getServer();
        ResourceKey<Level> newEnd = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "new_end"));
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "aerolite_ore");
        PlacedFeature placed = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).get(id);
        h.assertTrue(placed != null, "The placed feature loads");
        h.assertTrue(level.registryAccess().registryOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS).containsKey(id),
                "The biome modifier that adds it to the End's biomes loads");
        h.assertTrue(placed.placement().get(0) instanceof InDimensionFilter, "Its first step is the dimension filter");
        InDimensionFilter filter = (InDimensionFilter) placed.placement().get(0);
        h.assertTrue(filter.dimension().equals(newEnd), "For the new world's End: " + filter.dimension());
        h.assertTrue(filter.passes(newEnd) && !filter.passes(Level.END) && !filter.passes(Level.OVERWORLD) && !filter.passes(Level.NETHER),
                "It passes there and nowhere else");

        BlockPos pos = new BlockPos(0, 60, 0);
        ServerLevel end = server.getLevel(Level.END);
        h.assertTrue(end != null, "The test server has the vanilla End");
        var generator = end.getChunkSource().getGenerator();
        h.assertTrue(filter.getPositions(new PlacementContext(end, generator, Optional.of(placed)), end.random, pos).findAny().isEmpty(),
                "In the vanilla End the filter refuses");
        h.assertTrue(!placed.place(end, generator, end.random, pos), "So nothing is placed there");
        h.assertTrue(filter.getPositions(new PlacementContext(level, level.getChunkSource().getGenerator(), Optional.of(placed)), level.random, pos)
                .findAny().isEmpty(), "Nor in the Overworld");
        ServerLevel there = server.getLevel(newEnd);
        if (there != null)
            h.assertTrue(filter.getPositions(new PlacementContext(there, there.getChunkSource().getGenerator(), Optional.of(placed)), there.random, pos)
                    .findAny().isPresent(), "In the new world's End it passes");
        h.succeed();
    }
}
