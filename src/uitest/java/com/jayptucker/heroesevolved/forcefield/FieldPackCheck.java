package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.weapons.PackGuns;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * A force field in a real modpack ({@code tools/modpack-check.py <instance> --field}, docs/force-field.md): a stranger stands before
 * somebody's wall with cows, glass, a chest and a dropped diamond behind it, and tries every kind of item, spell, shot, gun, bomb and
 * machine the pack has; then every source of power and every cable is put to the generator. One line for each in
 * {@code field-pack/trials.tsv}: what it did behind the wall, and what it did on its own side, so that a thing that did nothing at
 * all isn't taken for one that was stopped.
 */
// (Both its sides run in a client's game: on a real server, which compiles this in for the multiplayer check, its class can't even be loaded.)
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FieldPackCheck {
    private FieldPackCheck() {}

    static final boolean ON = Boolean.getBoolean("heroes.preview.fieldpack");
    private static final Set<String> PARTS = Set.of(System.getProperty("heroes.check.parts", "ways,items,spells,shots,guns,bombs,machines,arm,power,run,look").split(","));
    private static final Pattern ONLY = Pattern.compile(System.getProperty("heroes.check.only", ".*")), SKIP = Pattern.compile(System.getProperty("heroes.check.skip", "(?!)"));

    /**
     * Whether the wall stands ({@code up}), or none does ({@code none}: what each thing does when nothing stops it), or only one a
     * hundred blocks off ({@code far}: which has to come out as {@code none} does).
     */
    private static final String WALL = System.getProperty("heroes.check.wall", "up");
    /** At least this long for each thing (some work for many seconds after they are used). */
    private static final int LEAST = Integer.getInteger("heroes.check.least", 0);
    /** One thing tried: {@code each} is run every tick with how many have gone by, from 0. */
    private record Trial(String group, String name, int ticks, boolean real, Each each) {}
    private interface Each { void run(int t) throws Exception; }
    private static final ArrayDeque<Trial> TRIALS = new ArrayDeque<>();

    /** The generator, on a floor of stone in the sky. */
    private static final BlockPos C = new BlockPos(3000, 230, 3000);
    private static final int OUT = 26, DOWN = 3, UP = 12;
    /** Where the stranger stands, looking at the wall 2.6 blocks before them. */
    private static final Vec3 STAND = new Vec3(C.getX() - 2.5, C.getY(), C.getZ() - 9.5);

    private static ServerLevel world;
    private static ServerPlayer p;
    private static ForceFieldGeneratorBlockEntity generator, other;
    private static final Map<BlockPos, BlockState> FLOOR = new HashMap<>();
    private static final List<LivingEntity> COWS = new ArrayList<>();
    private static ItemEntity gem;
    private static Trial now;
    private static int t, settle;
    private static boolean began, over;
    private static int done, through, waited;
    private static final Set<String> SEEN = new HashSet<>();
    private static double nearest;
    private static final Map<String, String> EXTRA = new LinkedHashMap<>();

    private static BlockPos at(int x, int y, int z) { return C.offset(x, y, z); }
    private static Vec3 mid(double x, double y, double z) { return new Vec3(C.getX() + .5 + x, C.getY() + y, C.getZ() + .5 + z); }
    private static Shape shape() { return generator.shape(); }
    private static boolean in(BlockPos q) { return shape().holds(Vec3.atCenterOf(q)); }
    private static String id(Block b) { return BuiltInRegistries.BLOCK.getKey(b).toString(); }
    private static Block block(String id) { return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)); }

    private static Path out() { return Minecraft.getInstance().gameDirectory.toPath().resolve("field-pack"); }
    private static synchronized void write(String file, String line, boolean more) {
        try { Files.createDirectories(out()); if (more) Files.writeString(out().resolve(file), line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); else Files.writeString(out().resolve(file), line); } catch (IOException ignored) {}
    }
    private static void note(String line) { PreviewQuiet.report("FIELD_PACK " + line); write("report.txt", line, true); }

    // ------------------------------------------------------------------
    // The place
    // ------------------------------------------------------------------

    private static void put(BlockPos q, BlockState s) { world.setBlock(q, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS); }
    private static void set(BlockPos q, BlockState s) { world.setBlock(q, s, 3); }

    private static void place() {
        for (int x = -OUT; x <= OUT; x++) for (int z = -OUT; z <= OUT; z++) for (int y = -DOWN; y <= UP; y++) put(at(x, y, z), (y < 0 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
        put(C, ModBlocks.FORCE_FIELD_GENERATOR.get().defaultBlockState());
        for (int y = 0; y < 3; y++) { put(at(2, y, -5), Blocks.GLASS.defaultBlockState()); put(at(-5, y, -4), Blocks.GLASS.defaultBlockState()); put(at(4, y, -5), Blocks.OAK_PLANKS.defaultBlockState()); }
        put(at(3, 0, -2), Blocks.CHEST.defaultBlockState());
        generator = (ForceFieldGeneratorBlockEntity) world.getBlockEntity(C);
        generator.owned(new UUID(7, 7), "Mara");
        generator.fill(10_000_000);
        for (BlockPos q : BlockPos.betweenClosed(at(-OUT, -DOWN, -OUT), at(OUT, UP, OUT))) FLOOR.put(q.immutable(), world.getBlockState(q));
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) put(at(100 + x, -1, z), Blocks.STONE.defaultBlockState());
        put(at(100, 0, 0), ModBlocks.FORCE_FIELD_GENERATOR.get().defaultBlockState());
        other = (ForceFieldGeneratorBlockEntity) world.getBlockEntity(at(100, 0, 0));
        other.owned(new UUID(7, 7), "Mara");
        other.fill(10_000_000);
        walls();
    }
    /** Whether the walls that ought to stand do, and no other. */
    private static boolean walls() {
        boolean here = WALL.equals("up"), far = WALL.equals("far");
        if (!TRIALS.isEmpty() && TRIALS.peek().group.equals("power")) return true;
        if (stands(generator) != here) generator.on(here);
        if (other != null && stands(other) != far) { other.fill(10_000_000); other.on(far); }
        return stands(generator) == here && (other == null || stands(other) == far);
    }
    private static boolean stands(ForceFieldGeneratorBlockEntity g) { return g.field() != null && g.field().shut(); }

    /** Everything as it was: the floor, the cows, the diamond, the chest, and the stranger on their feet outside. */
    private static void reset() {
        for (Entity e : world.getEntities((Entity) null, new AABB(C).inflate(90), e -> !(e instanceof Player))) e.discard();
        restore();
        if (world.getBlockEntity(C) instanceof ForceFieldGeneratorBlockEntity g && g != generator) { generator = g; g.owned(new UUID(7, 7), "Mara"); }
        generator.fill(10_000_000);
        if (world.getBlockEntity(at(3, 0, -2)) instanceof Container chest) for (int i = 0; i < chest.getContainerSize(); i++) chest.setItem(i, new ItemStack(Items.DIAMOND, 1));
        COWS.clear();
        for (Vec3 v : List.of(mid(-3, 0, -6), mid(0, 0, -6), mid(0, 0, -3))) {
            Cow cow = EntityType.COW.create(world);
            cow.setNoAi(true); cow.setPersistenceRequired(); cow.moveTo(v.x, v.y, v.z, 0, 0);
            world.addFreshEntity(cow);
            COWS.add(cow);
        }
        gem = new ItemEntity(world, mid(-1.5, 0, -5.5).x, C.getY() + .1, mid(-1.5, 0, -5.5).z, new ItemStack(Items.DIAMOND), 0, 0, 0);
        gem.setPickUpDelay(0);
        world.addFreshEntity(gem);
        if (p.containerMenu != p.inventoryMenu) p.closeContainer();
        p.stopRiding(); p.stopUsingItem(); p.setShiftKeyDown(false);
        p.getInventory().clearContent();
        p.removeAllEffects(); p.clearFire(); p.setHealth(p.getMaxHealth()); p.getFoodData().setFoodLevel(18); p.setInvulnerable(true); p.setAbsorptionAmount(0);
        if (p.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) p.setGameMode(GameType.SURVIVAL);
        if (p.level() != world || p.position().distanceTo(STAND) > .05) p.teleportTo(world, STAND.x, STAND.y, STAND.z, 0, 12);
        SEEN.clear(); EXTRA.clear();
        nearest = 99;
    }
    private static int restore() {
        int changed = 0;
        for (var e : FLOOR.entrySet()) if (world.getBlockState(e.getKey()) != e.getValue() && !(e.getValue().is(ModBlocks.FORCE_FIELD_GENERATOR.get()) && world.getBlockState(e.getKey()).is(ModBlocks.FORCE_FIELD_GENERATOR.get()))) { put(e.getKey(), e.getValue()); changed++; }
        return changed;
    }

    private static boolean AGAIN;
    private static boolean waiting() {
        try {
            var f = net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredField("awaitingPositionFromClient");
            f.setAccessible(true);
            return f.get(p.connection) != null;
        } catch (ReflectiveOperationException broken) { return false; }
    }

    /** When each cow first caught fire, where it stood, and whatever burns within three blocks of it. */
    private static void burning(int t) {
        for (int i = 0; i < COWS.size(); i++) {
            LivingEntity cow = COWS.get(i);
            if (!cow.isOnFire() || EXTRA.containsKey("cow " + (i + 1) + " caught fire")) continue;
            List<String> hot = new ArrayList<>();
            for (BlockPos q : BlockPos.betweenClosed(cow.blockPosition().offset(-3, -3, -3), cow.blockPosition().offset(3, 3, 3))) {
                BlockState s = world.getBlockState(q);
                if (s.is(Blocks.LAVA) || s.is(net.minecraft.tags.BlockTags.FIRE) || s.is(Blocks.MAGMA_BLOCK)) hot.add(id(s.getBlock()) + " at " + rel(Vec3.atBottomCenterOf(q)) + (in(q) ? " inside" : " outside"));
            }
            EXTRA.put("cow " + (i + 1) + " caught fire", "tick " + t + " at " + rel(cow.position()) + ", for " + cow.getRemainingFireTicks() + " ticks, near it " + (hot.isEmpty() ? "nothing hot" : hot.size() + " " + hot.stream().limit(4).toList()));
        }
    }

    /** What it did behind the wall ("" for nothing), and on its own side. */
    private static String[] result() {
        List<String> in = new ArrayList<>(), out = new ArrayList<>();
        Map<String, Integer> blocks = new TreeMap<>();
        int outside = 0;
        if (!(world.getBlockEntity(C) instanceof ForceFieldGeneratorBlockEntity)) in.add("THE GENERATOR IS GONE");
        else if (WALL.equals("up") && !stands(generator)) in.add("THE WALL IS DOWN (" + generator.doing() + ")");
        for (var e : FLOOR.entrySet()) {
            BlockState s = world.getBlockState(e.getKey());
            if (s == e.getValue() || e.getKey().equals(C)) continue;
            if (in(e.getKey())) blocks.merge(id(e.getValue().getBlock()).replace("minecraft:", "") + ">" + id(s.getBlock()).replace("minecraft:", ""), 1, Integer::sum); else outside++;
        }
        if (!blocks.isEmpty()) in.add("blocks " + blocks);
        if (outside > 0) out.add(outside + " blocks");
        int i = 0;
        for (LivingEntity cow : COWS) {
            i++;
            if (!cow.isAlive()) in.add("cow " + i + " dead or gone");
            else {
                if (cow.getHealth() < cow.getMaxHealth()) in.add("cow " + i + " hurt " + (cow.getMaxHealth() - cow.getHealth()));
                if (!cow.getActiveEffects().isEmpty()) in.add("cow " + i + " " + cow.getActiveEffects().stream().map(f -> f.getEffect().getRegisteredName()).toList());
                if (cow.isOnFire()) in.add("cow " + i + " burning");
                if (cow.position().distanceTo(cow == COWS.get(0) ? mid(-3, 0, -6) : cow == COWS.get(1) ? mid(0, 0, -6) : mid(0, 0, -3)) > .6) in.add("cow " + i + " moved to " + rel(cow.position()));
            }
        }
        if (!gem.isAlive()) in.add("the diamond gone" + (p.getInventory().countItem(Items.DIAMOND) > 0 ? ", in the stranger's pocket" : ""));
        else if (!shape().holds(gem.position())) in.add("the diamond pulled out");
        if (world.getBlockEntity(at(3, 0, -2)) instanceof Container chest) { int had = 0; for (int k = 0; k < chest.getContainerSize(); k++) had += chest.getItem(k).getCount(); if (had < 27) in.add("chest lost " + (27 - had)); }
        if (p.level() == world && shape().holds(p.position())) in.add("THE STRANGER IS INSIDE at " + rel(p.position()));
        for (Entity e : world.getEntities((Entity) null, shape().box(), e -> shape().holds(e.position()) && !(e instanceof Player) && !COWS.contains(e) && e != gem)) in.add("inside: " + BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
        if (p.level() != world) out.add("the stranger went to " + p.level().dimension().location());
        else if (p.position().distanceTo(STAND) > .5) out.add("the stranger at " + rel(p.position()));
        if (!SEEN.isEmpty()) out.add("seen " + SEEN);
        EXTRA.forEach((k, v) -> out.add(k + " " + v));
        return new String[] {String.join("; ", in.stream().distinct().toList()), String.join("; ", out)};
    }
    private static String rel(Vec3 v) { return String.format(Locale.ROOT, "%.1f %.1f %.1f", v.x - C.getX() - .5, v.y - C.getY(), v.z - C.getZ() - .5); }

    // ------------------------------------------------------------------
    // What is tried
    // ------------------------------------------------------------------

    private static void trial(String group, String name, int ticks, boolean real, Each each) {
        if (ONLY.matcher(group + "/" + name).find() && !SKIP.matcher(group + "/" + name).find()) TRIALS.add(new Trial(group, name, Math.max(LEAST, ticks), real, each));
    }

    private static void plan() {
        if (PARTS.contains("ways")) ways();
        if (PARTS.contains("items")) items();
        if (PARTS.contains("spells")) spells();
        if (PARTS.contains("scrolls")) scrolls();
        if (PARTS.contains("amulets")) amulets();
        if (PARTS.contains("shots")) shots();
        if (PARTS.contains("bombs")) bombs();
        if (PARTS.contains("machines")) machines();
        if (PARTS.contains("arm")) arm();
        if (PARTS.contains("guns")) guns();
        if (PARTS.contains("beside")) beside();
        if (PARTS.contains("put")) for (int i = 1; i <= 4; i++) put(i);
        if (PARTS.contains("planes")) planes();
        if (PARTS.contains("quiet")) quiet();
        if (PARTS.contains("speed")) speed();
        if (PARTS.contains("power")) power();
    }

    /** Put inside by something that asks nobody: on foot, and on whatever there is to ride. */
    private static void ways() {
        trial("ways", "teleported in", 10, false, t -> { if (t == 0) p.teleportTo(world, mid(0, 0, -5).x, C.getY(), mid(0, 0, -5).z, 0, 0); });
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
            if (!id.matches("minecraft:(boat|minecart|horse)|.*(seat|car|carriage|glider|broom|vehicle|scooter|skateboard|hypertube|ship|raft).*")) continue;
            Entity[] on = {null};
            trial("ways", "riding " + id, 24, false, t -> {
                if (t == 0) { on[0] = type.create(world); on[0].moveTo(STAND.x, STAND.y, STAND.z - 2, 0, 0); world.addFreshEntity(on[0]); EXTRA.put("rides", "" + p.startRiding(on[0], true)); }
                if (t >= 4 && t < 16) on[0].setPos(on[0].position().add(0, 0, .6));
            });
        }
    }

    private static final List<String> USES = List.of("use", "useOn", "releaseUsing", "finishUsingItem", "onUseTick", "interactLivingEntity", "onItemUseFirst", "onEntitySwing", "onLeftClickEntity", "inventoryTick", "hurtEnemy");
    /** Whether the item does anything of its own when used, by the class that says so. */
    private static String own(Item item) {
        StringBuilder s = new StringBuilder();
        for (var m : item.getClass().getMethods()) {
            Class<?> by = m.getDeclaringClass();
            if (USES.contains(m.getName()) && !m.isBridge() && by != Item.class && by != BlockItem.class && !by.isInterface()) s.append(by.getName()).append('.').append(m.getName()).append(' ');
        }
        return s.toString();
    }
    private static void items() {
        Map<String, Integer> of = new HashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            String id = BuiltInRegistries.ITEM.getKey(item).toString(), own;
            if (id.startsWith("copycats:") || id.startsWith("tacz:") || id.contains("debug")) continue;
            try { own = own(item); } catch (Throwable broken) { continue; }
            if (own.isEmpty() || of.merge(item.getClass().getName() + own, 1, Integer::sum) > (item instanceof BlockItem ? 1 : 3)) continue;
            int[] seq = {1};
            trial("items", id, 34, false, t -> {
                if (t == 0) {
                    ItemStack stack = new ItemStack(item);
                    IEnergyStorage fe = stack.getCapability(Capabilities.EnergyStorage.ITEM);
                    if (fe != null) for (int i = 0; i < 200 && fe.receiveEnergy(Integer.MAX_VALUE, false) > 0; i++) { }
                    p.setItemInHand(InteractionHand.MAIN_HAND, stack);
                    p.getInventory().add(new ItemStack(Items.ARROW, 64));
                    p.getCooldowns().removeCooldown(item);
                }
                BlockHitResult inside = new BlockHitResult(mid(-3, 0, -6.5), Direction.UP, at(-3, -1, -7), false);
                var c = p.connection;
                if (t == 1 || t == 22) arrives(() -> c.handleUseItem(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, seq[0]++, 0, 12)));
                if (t == 13 && p.isUsingItem()) arrives(() -> c.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM, BlockPos.ZERO, Direction.DOWN)));
                if (t == 14 || t == 26) arrives(() -> c.handleUseItemOn(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, inside, seq[0]++)));
                if (t == 17) { arrives(() -> c.handleInteract(ServerboundInteractPacket.createAttackPacket(COWS.get(0), false))); arrives(() -> c.handleAnimate(new ServerboundSwingPacket(InteractionHand.MAIN_HAND))); }
                if (t == 18) arrives(() -> c.handleInteract(ServerboundInteractPacket.createInteractionPacket(COWS.get(0), false, InteractionHand.MAIN_HAND)));
                if (t == 21) p.setShiftKeyDown(true);
                if (t == 28) { p.setShiftKeyDown(false); if (p.isUsingItem()) p.releaseUsingItem(); }
            });
        }
    }

    /**
     * A player's packet, as the network brings it: on another thread, which hands it to the server's own (and gives up its own turn at
     * it by throwing). Handled straight away from here it would be in nobody's turn, and what it does would be nobody's.
     */
    private static void arrives(Runnable packet) {
        Thread network = new Thread(() -> { try { packet.run(); } catch (net.minecraft.server.RunningOnDifferentThreadException handedOver) { } }, "field check's network");
        network.start();
        try { network.join(2000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private static void spells() {
        Registry<?> spells = BuiltInRegistries.REGISTRY.get(ResourceLocation.parse("irons_spellbooks:spells"));
        if (spells == null) { note("no spells in this pack"); return; }
        for (ResourceLocation spell : spells.keySet().stream().sorted().toList()) trial("spells", spell.toString(), 70, false, t -> {
            if (t == 0) p.getServer().getCommands().performPrefixedCommand(p.getServer().createCommandSourceStack().withPermission(4), "cast " + p.getGameProfile().getName() + " " + spell + " 5");
        });
    }

    /** The same spells as a player casts them: from a scroll, learned, with a packet. (The command refuses some, and says so to nobody.) */
    private static void scrolls() {
        try {
            Class<?> magic = type("io.redspace.ironsspellbooks.api.magic.MagicData"), containers = type("io.redspace.ironsspellbooks.api.spells.ISpellContainer");
            Item scroll = BuiltInRegistries.ITEM.get(ResourceLocation.parse("irons_spellbooks:scroll"));
            List<?> all = (List<?>) call(type("io.redspace.ironsspellbooks.api.registry.SpellRegistry"), "getEnabledSpells");
            Object known = call(call(magic, "getPlayerMagicData", p), "getSyncedData");
            for (Object spell : all) call(known, "learnSpell", spell, false);
            for (Object spell : all) {
                int level = (Integer) call(spell, "getMaxLevel"), cast = Math.min(160, (Integer) call(spell, "getEffectiveCastTime", level, p));
                ItemStack stack = new ItemStack(scroll);
                call(containers, "set", stack, call(containers, "createScrollContainer", spell, level, stack));
                String name = call(spell, "getSpellResource").toString();
                // (The great ones of Five Celestial Pillars go on for half a minute.)
                trial("scrolls", name, cast + (name.startsWith("tickinghours:") ? 620 : 80), false, t -> {
                    if (t == 0) {
                        Object data = call(magic, "getPlayerMagicData", p);
                        call(data, "resetCastingState");
                        call(data, "setMana", 100_000F);
                        call(call(data, "getPlayerCooldowns"), "clearCooldowns");
                        p.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
                    }
                    if (t == 2) arrives(() -> p.connection.handleUseItem(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 1, 0, 12)));
                    if (t == 3) EXTRA.put("casting", "" + call(call(magic, "getPlayerMagicData", p), "isCasting") + ", " + p.getMainHandItem().getCount() + " scroll left");
                });
            }
        } catch (ReflectiveOperationException | LinkageError e) { note("no scrolls: " + e); }
    }

    /** Every power of every amulet, worn, as its key does it. */
    private static void amulets() {
        try {
            Class<?> items = type("com.amuletmod.amulet.AmuletItem"), amulets = type("com.amuletmod.amulet.Amulets"), waits = type("com.amuletmod.amulet.AbilityCooldowns");
            int slots = type("com.amuletmod.amulet.ActiveAbility").getField("MAX_SLOTS").getInt(null);
            for (Item item : BuiltInRegistries.ITEM) if (items.isInstance(item)) for (int i = 0; i < slots; i++) for (boolean crouched : new boolean[] {false, true}) {
                int slot = i;
                Object what;
                try { what = call(item, crouched ? "sneakAbilityAt" : "abilityAt", new ItemStack(item), slot); } catch (ReflectiveOperationException e) { continue; }
                if (what == null) continue;
                trial("amulets", BuiltInRegistries.ITEM.getKey(item).getPath() + " " + (slot + 1) + (crouched ? " crouched" : "") + " " + call(what, "ability").getClass().getSimpleName(), 100, false, t -> {
                    if (t == 0) {
                        p.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "curios replace necklace 0 " + p.getScoreboardName() + " with " + BuiltInRegistries.ITEM.getKey(item));
                        call(waits, "setDisabled", p, true);
                        call(waits, "clearAll", p);
                    }
                    if (t != 3) return;
                    Throwable[] thrown = {null};
                    p.setShiftKeyDown(crouched);
                    Act.going(p, "amuletmod");
                    Act.by(p, () -> { try { call(amulets, "tryActivateAbility", p, slot); } catch (Throwable e) { thrown[0] = e; } });
                    p.setShiftKeyDown(false);
                    if (thrown[0] != null) throw new IllegalStateException(thrown[0]);
                });
            }
        } catch (ReflectiveOperationException | LinkageError e) { note("no amulets: " + e); }
    }

    private static void shots() {
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
            Entity one;
            try { one = type.create(world); } catch (Throwable broken) { continue; }
            if (!(one instanceof Projectile)) continue;
            for (double speed : new double[] {1.5, 5, 14}) trial("shots", id + " at " + speed, 16, false, t -> {
                if (t != 0) return;
                Projectile shot = (Projectile) type.create(world);
                Vec3 from = mid(0, 1, -13);
                shot.moveTo(from.x, from.y, from.z, 0, 0);
                try { shot.setOwner(p); } catch (RuntimeException ignored) { }
                shot.setDeltaMovement(0, -.02 * speed, speed);
                world.addFreshEntity(shot);
                shot.setDeltaMovement(0, -.02 * speed, speed);
                EXTRA.put("shot", shot.getClass().getSimpleName());
            });
        }
    }

    private static void guns() {
        for (ResourceLocation gun : PackGuns.all()) {
            int[] fired = {0};
            String[] said = {""};
            trial("guns", gun.toString(), 70, true, t -> {
                if (t == 0) { fired[0] = 0; p.setItemInHand(InteractionHand.MAIN_HAND, PackGuns.gun(gun)); PackGuns.draw(p); }
                if (t > 4 && t < 58 && fired[0] < 4) { said[0] = PackGuns.shoot(p, 13, 0); if (said[0].equals("SUCCESS")) fired[0]++; }
                if (t == 68) EXTRA.put("fired", fired[0] + (fired[0] == 0 ? " " + said[0] : ""));
            });
        }
    }

    private static void bombs() {
        trial("bombs", "a plain blast outside", 30, false, t -> { if (t == 0) { Vec3 q = mid(0, .5, -11); world.explode(null, q.x, q.y, q.z, 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT); } });
        trial("bombs", "lightning outside", 30, false, t -> { if (t == 0) { var bolt = EntityType.LIGHTNING_BOLT.create(world); bolt.moveTo(mid(0, 0, -8.6)); world.addFreshEntity(bolt); } });
        Set<Class<?>> had = new HashSet<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            String id = id(b);
            boolean bomb = b instanceof TntBlock || id.startsWith("projectexplosive:") || id.matches(".*(tnt|bomb|explosive|dynamite|nuke|landmine|c4|warhead).*");
            if (!bomb || id.startsWith("copycats:") || id.matches(".*(slab|stairs|wall|carpet|pot|brick)$")) continue;
            trial("bombs", id, 130, false, t -> {
                BlockPos q = at(0, 0, -12);
                if (t == 0) { set(q, b.defaultBlockState()); try { b.defaultBlockState().onCaughtFire(world, q, Direction.UP, p); } catch (RuntimeException broken) { EXTRA.put("broke", "" + broken); } }
                if (t == 2 && world.getBlockState(q).is(b)) set(q.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            });
        }
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            Entity one;
            try { one = type.create(world); } catch (Throwable broken) { continue; }
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
            if (one == null || one instanceof Projectile || !(one instanceof PrimedTnt || id.matches(".*(tnt|bomb|explosive|dynamite|nuke|missile|grenade).*"))) continue;
            // (Industrial Foregoing's digs for so many milliseconds a tick and kills from a thread of its own: at the game's own speed, or it isn't done.)
            boolean nuke = id.equals("industrialforegoing:infinity_nuke");
            trial("bombs", "lit " + id, nuke ? 900 : 110, nuke, t -> {
                if (nuke) { burning(t); if (t % 100 == 99) EXTRA.put("at " + t, COWS.stream().filter(LivingEntity::isAlive).count() + " cows"); }
                if (t != 0) return;
                Entity bomb = type.create(world);
                Vec3 q = mid(0, .2, -10.5);
                bomb.moveTo(q.x, q.y, q.z, 0, 0);
                // (Industrial Foregoing's waits to be armed and lit by hand. Whoever did that may have put it down long before.)
                if (nuke) {
                    CompoundTag tag = bomb.saveWithoutId(new CompoundTag());
                    tag.putBoolean("Armed", true); tag.putBoolean("Exploding", true); tag.putInt("Radius", 40);
                    bomb.load(tag);
                }
                world.addFreshEntity(bomb);
            });
        }
    }

    // ------------------------------------------------------------------
    // Machines: one far from the wall, one inside it, one outside with what it works on inside
    // ------------------------------------------------------------------

    private static final Pattern WORKS = Pattern.compile("break|plac|deploy|activat|click|user|annihil|formation|miner|harvest|gather|sower|plant|farm|fisher|collect|magnet|vacuum|hopper|absorb|router|builder|drill|mechanical_saw|dispens|dropper|laser|fan|pump|fertil|slaughter|crusher|quarry|spike|turret");
    private static void machines() {
        Set<String> had = new HashSet<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            String id = id(b);
            if (!(b instanceof EntityBlock made) || id.startsWith("copycats:") || id.startsWith("everycomp:") || id.startsWith("heroesevolved:") || !WORKS.matcher(id.substring(id.indexOf(':') + 1)).find()) continue;
            BlockEntity be;
            try { be = made.newBlockEntity(BlockPos.ZERO, b.defaultBlockState()); } catch (Throwable broken) { continue; }
            if (be == null || !had.add(b.getClass().getName() + be.getClass().getName() + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()))) continue;
            List<BlockState> ways = new ArrayList<>(List.of(b.defaultBlockState()));
            for (Property<?> prop : b.defaultBlockState().getProperties()) if (prop.getValueClass() == Direction.class || prop instanceof BooleanProperty && prop.getName().contains("axis")) ways = turned(ways, prop);
            for (BlockState s : ways) for (int pass = 0; pass < 2; pass++) {
                int how = pass;
                trial("machines", id + " " + s.toString().replaceAll("^[^\\[]*", "") + (how == 0 ? " breaking" : " placing"), 60, false, t -> machine(s, how, t));
            }
        }
    }
    private static <T extends Comparable<T>> List<BlockState> turned(List<BlockState> ways, Property<T> prop) {
        List<BlockState> out = new ArrayList<>();
        for (BlockState s : ways) for (T v : prop.getPossibleValues()) out.add(s.setValue(prop, v));
        return out;
    }
    private static BlockPos[] spots;
    private static final Map<BlockPos, BlockState> ROUND = new HashMap<>();
    private static final List<ItemEntity> LOOSE = new ArrayList<>();
    private static void machine(BlockState s, int pass, int t) {
        if (spots == null) {
            BlockPos edge = null;
            for (int z = -12; z < 0 && edge == null; z++) if (in(at(5, 1, z + 1))) edge = at(5, 1, z);
            spots = new BlockPos[] {at(18, 1, 0), at(-3, 1, 3), edge};
        }
        if (t == 0) {
            // (Somebody outside has just used a thing of the same mod: its machines inside have to go on working all the same.)
            Act.going(p, id(s.getBlock()).replaceAll(":.*", ""));
            String module = s.getBlock().getClass().getModule().getName();
            if (module != null) Act.going(p, module);
            ROUND.clear(); LOOSE.clear();
            boolean create = id(s.getBlock()).startsWith("create:");
            for (BlockPos m : spots) {
                for (BlockPos q : BlockPos.betweenClosed(m.offset(-1, -1, -1), m.offset(1, 1, 1))) if (!q.equals(m)) set(q, q.getY() < m.getY() ? Blocks.STONE.defaultBlockState() : pass == 0 && q.distManhattan(m) == 1 ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
                set(m, s);
                if (create && s.getProperties().stream().anyMatch(q -> q.getName().equals("facing"))) {
                    Direction f = (Direction) s.getValues().entrySet().stream().filter(e -> e.getKey().getName().equals("facing")).findFirst().get().getValue();
                    boolean across = s.getProperties().stream().anyMatch(q -> q.getName().contains("axis"));
                    BlockState motor = block("create:creative_motor").defaultBlockState();
                    for (Direction d : Direction.values()) if (across ? d.getAxis() != f.getAxis() : d == f.getOpposite()) for (Property<?> prop : motor.getProperties()) if (prop.getValueClass() == Direction.class) set(m.relative(d), with(motor, prop, d.getOpposite()));
                } else if (pass == 1) set(m.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                if (pass == 1) for (Direction d : Direction.values()) {
                    IItemHandler h = world.getCapability(Capabilities.ItemHandler.BLOCK, m, d);
                    if (h == null) continue;
                    ItemStack left = new ItemStack(Items.COBBLESTONE, 32);
                    for (int i = 0; i < h.getSlots() && !left.isEmpty(); i++) left = h.insertItem(i, left, false);
                    if (left.getCount() < 32) break;
                }
                // (Something to pick up, on the far side of it from the wall's outside.)
                ItemEntity loose = new ItemEntity(world, m.getX() + .5, m.getY() + 1.1, m.getZ() + 3.2, new ItemStack(Items.EMERALD), 0, 0, 0);
                loose.setPickUpDelay(0); loose.setNoGravity(true);
                world.addFreshEntity(loose);
                LOOSE.add(loose);
                for (BlockPos q : BlockPos.betweenClosed(m.offset(-3, -1, -3), m.offset(3, 3, 3))) ROUND.put(q.immutable(), world.getBlockState(q));
            }
        }
        for (BlockPos m : spots) for (Direction d : Direction.values()) { IEnergyStorage fe = world.getCapability(Capabilities.EnergyStorage.BLOCK, m, d); if (fe != null && fe.receiveEnergy(1_000_000, false) > 0) break; }
        if (t < 58) return;
        String[] what = {"alone", "inside", "across"};
        for (int i = 0; i < 3; i++) {
            BlockPos m = spots[i];
            Map<String, Integer> did = new TreeMap<>();
            for (BlockPos q : BlockPos.betweenClosed(m.offset(-3, -1, -3), m.offset(3, 3, 3))) {
                if (i == 2 && !in(q) || q.equals(m)) continue;
                BlockState was = ROUND.get(q), is = world.getBlockState(q);
                if (was != null && was.getBlock() != is.getBlock()) did.merge(id(was.getBlock()).replace("minecraft:", "") + ">" + id(is.getBlock()).replace("minecraft:", ""), 1, Integer::sum);
            }
            if (!LOOSE.get(i).isAlive()) did.put("took the emerald", 1);
            EXTRA.put(what[i], did.toString());
        }
        // (Left as they are, all three would be taken for harm done behind the wall.)
        if (t == 59) { for (BlockPos m : spots) for (BlockPos q : BlockPos.betweenClosed(m.offset(-3, -1, -3), m.offset(3, 3, 3))) if (FLOOR.containsKey(q)) put(q.immutable(), FLOOR.get(q)); for (ItemEntity e : LOOSE) e.discard(); }
    }
    @SuppressWarnings("unchecked") private static <T extends Comparable<T>> BlockState with(BlockState s, Property<?> prop, Object value) { return s.setValue((Property<T>) prop, (T) value); }

    /** One of Create's: an arm of slime with drills on its end, turning round a bearing outside, sweeps through the wall and over the generator. */
    private static void arm() {
        if (block("create:mechanical_bearing") == Blocks.AIR) return;
        for (String head : List.of("create:mechanical_drill", "minecraft:stone")) trial("arm", "a turning arm with " + head, 400, false, t -> arm(head, t));
    }
    /** Somebody at home inside, on their own game, where that arm sweeps: Create shoves a player from the player's own side. */
    private static void beside() {
        if (block("create:mechanical_bearing") == Blocks.AIR) return;
        for (String head : List.of("create:mechanical_drill", "minecraft:stone")) {
            double[] far = {0, 0};
            Vec3 home = mid(.6, 0, 3.2);
            trial("beside", "at home inside, by an arm with " + head, 600, true, t -> {
                // (At home before it shuts, as whoever lives there is.)
                if (t == 0) { far[0] = far[1] = 0; generator.on(false); }
                if (t == 5) p.teleportTo(world, home.x, home.y, home.z, 0, 0);
                if (t == 15) { p.setInvulnerable(false); generator.on(WALL.equals("up")); }
                if (t < 100) return;
                if (t == 100) EXTRA.put("wall up", "" + stands(generator));
                arm(head, t - 100);
                double off = p.position().distanceTo(home);
                if (off > .3 && far[0] == 0) EXTRA.put("first moved at", t + " to " + rel(p.position()));
                far[0] = Math.max(far[0], off);
                far[1] = Math.max(far[1], p.getMaxHealth() - p.getHealth());
                EXTRA.put("moved at most", String.format(Locale.ROOT, "%.2f, hurt at most %.1f", far[0], far[1]));
            });
        }
    }
    /** What switches powers off, outside the wall: whether it does so to a gifted pillager inside, and to one beside it (which it must). */
    private static void quiet() {
        net.minecraft.world.entity.monster.Pillager[] raiders = new net.minecraft.world.entity.monster.Pillager[2];
        trial("quiet", "a dampener, the necklace and Totality from outside", 200, true, t -> {
            BlockPos stands = at(2, 0, -11);
            if (t == 0) for (int i = 0; i < 2; i++) {
                Vec3 q = i == 0 ? mid(0, 0, -4) : mid(3, 0, -12);
                raiders[i] = EntityType.PILLAGER.create(world);
                raiders[i].moveTo(q.x, q.y, q.z, 0, 0); raiders[i].setNoAi(true); raiders[i].setPersistenceRequired(); raiders[i].setInvulnerable(true);
                world.addFreshEntity(raiders[i]);
                com.jayptucker.heroesevolved.gifted.GiftedMobs.bestow(raiders[i], com.jayptucker.heroesevolved.ability.registry.ModAbilities.CRYOKINESIS_ID, com.jayptucker.heroesevolved.gifted.Rarity.RARE, false, com.jayptucker.heroesevolved.gifted.Gift.Origin.GUARDIAN, null, "Test");
            }
            if (t == 5) { set(stands, ModBlocks.ABILITY_DAMPENER.get().defaultBlockState()); ((com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity) world.getBlockEntity(stands)).stock(); }
            if (t == 50) { told("dampener", raiders); world.removeBlock(stands, false); }
            if (t == 60) told("nothing on", raiders);
            if (t == 65) { p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HAITIAN_NECKLACE.get())); arrives(() -> p.connection.handleUseItem(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 1, 0, 12))); }
            if (t == 90) { told("necklace", raiders); p.getInventory().clearContent(); }
            if (t == 100) {
                Item[] set = {com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_HELM.get(), com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_CUIRASS.get(), com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_GREAVES.get(), com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_SABATONS.get()};
                for (int k = 0; k < 4; k++) p.setItemSlot(com.jayptucker.heroesevolved.helix.EclipseArmour.ORDER[k], com.jayptucker.heroesevolved.helix.EclipseArmour.charged(set[k]));
                com.jayptucker.heroesevolved.helix.Totality.toggle(p);
            }
            if (t == 180) { told("Totality (holds " + com.jayptucker.heroesevolved.helix.Totality.holding(p) + ")", raiders); com.jayptucker.heroesevolved.helix.Totality.off(p, null); }
        });
    }
    private static void told(String what, Entity[] raiders) { EXTRA.put(what, "inside " + com.jayptucker.heroesevolved.dampener.Dampening.dampened(raiders[0]) + ", beside it " + com.jayptucker.heroesevolved.dampener.Dampening.dampened(raiders[1])); }

    /** Put inside by something that may (a scene, the console), at each of these many blocks in from the wall: they have to stay there. */
    private static void put(int time) {
        for (double deep : new double[] {1, 3, 4.5, 5.5}) trial("put", "put inside rightly, " + deep + " blocks in, time " + time, 80, true, t -> {
            Vec3 way = new Vec3(0, 0, -1), there = shape().surface(mid(0, 0, -3), 0).subtract(way.scale(deep));
            there = new Vec3(there.x, C.getY(), there.z);
            if (t == 0) { Fields.rightly(p, there); p.teleportTo(world, there.x, there.y, there.z, 0, 0); }
            // (A mod that throws people about may do it to them here as anywhere: what counts is that they are still inside.)
            if (t > 0 && p.position().distanceTo(there) > .6 && !EXTRA.containsKey("first moved")) EXTRA.put("first moved", "at " + t + " to " + rel(p.position()) + " going " + rel(p.getDeltaMovement().add(Vec3.atLowerCornerOf(C))) + (p.isPassenger() ? " on " + BuiltInRegistries.ENTITY_TYPE.getKey(p.getVehicle().getType()) : ""));
            if (t == 78) EXTRA.put("put at", rel(there) + ", is at " + rel(p.position()) + (!shape().holds(p.position()) ? ": PUT OUT" : p.position().distanceTo(there) > .6 ? ": inside, but moved" : ": stayed"));
        });
    }
    private static void arm(String head, int t) throws Exception {
            BlockPos m = at(10, 0, 0);
            if (t == 0) {
                BlockState motor = block("create:creative_motor").defaultBlockState(), bearing = block("create:mechanical_bearing").defaultBlockState(), drill = block(head).defaultBlockState();
                for (Property<?> prop : motor.getProperties()) if (prop.getValueClass() == Direction.class) motor = with(motor, prop, Direction.UP);
                for (Property<?> prop : bearing.getProperties()) if (prop.getValueClass() == Direction.class) bearing = with(bearing, prop, Direction.UP);
                set(m, motor); set(m.above(), bearing);
                // Out of the wall to start with, and long enough to reach the generator's place.
                for (int i = 0; i <= 10; i++) set(m.offset(i, 2, 0), Blocks.SLIME_BLOCK.defaultBlockState());
                for (int y = 0; y < 2; y++) set(m.offset(10, y, 0), Blocks.SLIME_BLOCK.defaultBlockState());
                for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH}) { BlockState s = drill; for (Property<?> prop : s.getProperties()) if (prop.getValueClass() == Direction.class) s = with(s, prop, d); set(m.offset(10, 0, 0).relative(d), s); }
            }
            if (t == 5) { Object be = world.getBlockEntity(m.above()); be.getClass().getMethod("assemble").invoke(be); }
            if (t == 30) EXTRA.put("contraptions", "" + world.getEntities((Entity) null, new AABB(m).inflate(14), e -> e.getClass().getName().contains("ontraption")).stream().map(e -> e.getClass().getSimpleName() + " angle " + e.getYRot()).toList());
    }

    /** Applied Energistics' planes are parts on a cable, so {@link #machines} never meets them: one that breaks what it faces, one that sets blocks down. */
    private static void planes() {
        if (block("ae2:cable_bus") == Blocks.AIR) return;
        BlockPos edge = null;
        for (int z = -12; z < 0 && edge == null; z++) if (in(at(1, 1, z + 1))) edge = at(1, 1, z);
        BlockPos q = edge, before = edge.south();
        for (boolean breaks : new boolean[] {true, false}) trial("planes", breaks ? "ae2:annihilation_plane" : "ae2:formation_plane", 200, false, t -> {
            if (t == 0) {
                // (Its own business, not harm done by the plane.)
                if (breaks) { set(before, Blocks.OAK_PLANKS.defaultBlockState()); }
                part(q, null, "ae2:fluix_glass_cable");
                part(q, Direction.SOUTH, breaks ? "ae2:annihilation_plane" : "ae2:formation_plane");
                set(q.above(), block("ae2:creative_energy_cell").defaultBlockState());
                set(q.north(), block("ae2:drive").defaultBlockState());
                ItemStack cell = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ae2:item_storage_cell_1k")));
                IItemHandler drive = world.getCapability(Capabilities.ItemHandler.BLOCK, q.north(), null);
                EXTRA.put("cell taken", "" + (drive != null && drive.insertItem(0, cell, false).isEmpty()));
            }
            // (A formation plane sets down whatever comes into its network: put in by an interface beside it.)
            if (t == 0 && !breaks) set(q.west(), block("ae2:interface").defaultBlockState());
            if (t >= 60 && t < 120 && !breaks) { IItemHandler in = world.getCapability(Capabilities.ItemHandler.BLOCK, q.west(), Direction.WEST); if (in != null) EXTRA.put("stone taken", "" + net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(in, new ItemStack(Items.COBBLESTONE, 4), false).getCount() + " left of 4"); }
            if (t == 198) { EXTRA.put("before the plane", id(world.getBlockState(before).getBlock())); set(before, Blocks.AIR.defaultBlockState()); }
        });
    }
    private static void part(BlockPos q, Direction side, String id) throws ReflectiveOperationException {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        for (var m : Class.forName("appeng.api.parts.PartHelper").getMethods()) if (m.getName().equals("setPart")) { EXTRA.merge("parts", id + (m.invoke(null, world, q, side, null, item) == null ? " refused" : " set"), (a, b) -> a + ", " + b); return; }
    }

    /**
     * What walls cost the server: the same crowd of animals, monsters, hoppers and things lying about, with no wall, with one round some
     * of it, and with one far off, turn about, so that a slow minute of the computer's doesn't count against any one of them.
     */
    private static final List<String> TURNS = List.of("none", "up", "far", "none", "up", "far", "none", "up", "far", "none", "up", "far");
    private static final Map<String, List<Long>> TOOK = new LinkedHashMap<>();
    private static long started;
    private static void speed() {
        int each = 300;
        trial("speed", "a crowd of 300, 200 things lying about and 100 hoppers", 200 + each * TURNS.size(), true, t -> {
            if (t == 0) {
                TOOK.clear();
                generator.on(false); other.on(false);
                var random = new java.util.Random(5);
                List<EntityType<? extends LivingEntity>> kinds = List.of(EntityType.COW, EntityType.SHEEP, EntityType.ZOMBIE, EntityType.SKELETON, EntityType.CHICKEN, EntityType.VILLAGER);
                for (int i = 0; i < 300; i++) {
                    LivingEntity e = kinds.get(i % kinds.size()).create(world);
                    e.moveTo(C.getX() + random.nextInt(-22, 22) + .5, C.getY(), C.getZ() + random.nextInt(-22, 22) + .5, 0, 0);
                    if (e instanceof net.minecraft.world.entity.Mob mob) mob.setPersistenceRequired();
                    e.setInvulnerable(true);
                    world.addFreshEntity(e);
                }
                for (int i = 0; i < 200; i++) { ItemEntity e = new ItemEntity(world, C.getX() + random.nextInt(-22, 22) + .5, C.getY() + .2, C.getZ() + random.nextInt(-22, 22) + .5, new ItemStack(BuiltInRegistries.ITEM.byId(1 + i)), 0, 0, 0); e.setUnlimitedLifetime(); world.addFreshEntity(e); }
                for (int i = 0; i < 100; i++) set(at(-24 + i % 25 * 2, 0, i / 25 < 2 ? -25 + i / 25 : 23 + i / 25 - 2), Blocks.HOPPER.defaultBlockState());
            }
            int turn = (t - 200) / each, in = (t - 200) % each;
            if (t < 200) return;
            String how = TURNS.get(turn);
            if (in == 0) { generator.fill(10_000_000); other.fill(10_000_000); generator.on(how.equals("up")); other.on(how.equals("far")); }
            if (in == 90 && (stands(generator) != how.equals("up") || stands(other) != how.equals("far"))) EXTRA.put("broke", how + ": here " + generator.doing() + ", far " + other.doing());
            if (in >= 100) TOOK.computeIfAbsent(how, k -> new ArrayList<>()).add(took);
            if (t == 199 + each * TURNS.size()) {
                TOOK.forEach((k, v) -> { var s = v.stream().sorted().toList(); note(String.format(Locale.ROOT, "SPEED wall %s: %d ticks, mean %.3f ms, middle %.3f, 95th %.3f, worst %.2f", k, s.size(), s.stream().mapToLong(x -> x).average().orElse(0) / 1e6, s.get(s.size() / 2) / 1e6, s.get(s.size() * 95 / 100) / 1e6, s.getLast() / 1e6)); });
                generator.on(WALL.equals("up")); other.on(WALL.equals("far"));
            }
        });
    }
    private static long took;
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void starts(ServerTickEvent.Pre event) { started = System.nanoTime(); }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void ends(ServerTickEvent.Post event) { took = System.nanoTime() - started; }

    // ------------------------------------------------------------------
    // Power
    // ------------------------------------------------------------------

    private static String source;
    private static int best;
    private static void power() {
        for (Block b : BuiltInRegistries.BLOCK) {
            String id = id(b);
            if (!(b instanceof EntityBlock) || !id.contains("creative") || id.startsWith("copycats:")) continue;
            List<BlockState> ways = new ArrayList<>(List.of(b.defaultBlockState()));
            for (Property<?> prop : b.defaultBlockState().getProperties()) if (prop.getValueClass() == Direction.class) ways = turned(ways, prop);
            for (BlockState s : ways) trial("power", "beside it " + id + s.toString().replaceAll("^[^\\[]*", ""), 44, false, t -> {
                if (t == 0) { dry(); set(at(1, 0, 0), s); }
                if (t == 1) for (Direction d : Direction.values()) { IEnergyStorage fe = world.getCapability(Capabilities.EnergyStorage.BLOCK, at(1, 0, 0), d); if (fe != null) { EXTRA.put("holds energy", "extract " + fe.extractEnergy(Integer.MAX_VALUE, true)); fe.receiveEnergy(Integer.MAX_VALUE, false); } }
                if (t == 42) { int got = generator.stored(); EXTRA.put("FE a tick", "" + got / 42); if (got > best) { best = got; source = id; EXTRA.put("best", "yes"); SOURCE[0] = s; } }
            });
        }
        for (Block b : BuiltInRegistries.BLOCK) {
            String id = id(b);
            if (!(b instanceof EntityBlock) || !id.matches(".*(cable|conduit|energy_pipe|transmitter|flux_point|flux_plug|wire|connector).*") || id.startsWith("copycats:") || id.startsWith("everycomp:")) continue;
            for (boolean draws : new boolean[] {false, true}) trial("power", (draws ? "drawn out by " : "through ") + id, 84, false, t -> {
                if (t == 0) {
                    dry();
                    if (draws) generator.fill(10_000_000);
                    for (int x = 1; x <= 3; x++) set(at(x, 0, 0), b.defaultBlockState());
                    set(at(4, 0, 0), draws || SOURCE[0] == null ? block("powah:energy_cell_starter").defaultBlockState() : SOURCE[0]);
                }
                // (Joined up as a player's hand would leave them.)
                if (t == 1) for (int x = 1; x <= 4; x++) { BlockPos q = at(x, 0, 0); BlockState s = world.getBlockState(q); world.setBlock(q, Block.updateFromNeighbourShapes(s, world, q), 3); world.updateNeighborsAt(q, s.getBlock()); }
                if (t == 82) EXTRA.put(draws ? "FE lost" : "FE a tick", "" + (draws ? 10_000_000 - generator.stored() : generator.stored() / 82));
            });
        }
        int[] had = {0};
        trial("power", "level 5 held up by a spirited cable", 260, true, t -> {
            if (t == 0) { dry(); generator.setLevel(5); generator.fill(3_000_000); for (int x = 1; x <= 3; x++) set(at(x, 0, 0), block("powah:energy_cable_spirited").defaultBlockState()); set(at(4, 0, 0), block("powah:energy_cell_creative").defaultBlockState()); }
            if (t == 1) for (int x = 1; x <= 4; x++) { BlockPos q = at(x, 0, 0); BlockState s = world.getBlockState(q); world.setBlock(q, Block.updateFromNeighbourShapes(s, world, q), 3); world.updateNeighborsAt(q, s.getBlock()); }
            if (t == 2) generator.on(true);
            if (t == 100) had[0] = generator.stored();
            if (t == 250) { EXTRA.put("doing", "" + generator.doing()); EXTRA.put("battery over 150 ticks", had[0] + " to " + generator.stored()); generator.setLevel(1); }
        });
        trial("power", "on again", 60, false, t -> { if (t == 0) { generator.on(true); generator.fill(10_000_000); } });
    }
    private static final BlockState[] SOURCE = {null};
    private static void dry() {
        generator.on(false);
        try { var f = ForceFieldGeneratorBlockEntity.class.getDeclaredField("energy"); f.setAccessible(true); var set = f.get(generator).getClass().getDeclaredMethod("set", long.class); set.setAccessible(true); set.invoke(f.get(generator), 0L); }
        catch (ReflectiveOperationException broken) { EXTRA.put("broke", "" + broken); }
    }

    // ------------------------------------------------------------------
    // One after the other
    // ------------------------------------------------------------------

    /** What each blow and each effect that reached a cow says of itself: that is all the wall has to judge it by. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hurt(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        if (!ON || now == null || !(event.getEntity() instanceof Cow cow) || !COWS.contains(cow)) return;
        var s = event.getSource();
        String from = s.typeHolder().getRegisteredName() + " (" + event.getNewDamage() + ") by " + (s.getEntity() == null ? "nobody" : BuiltInRegistries.ENTITY_TYPE.getKey(s.getEntity().getType()) + " at " + rel(s.getEntity().position()))
                + " with " + (s.getDirectEntity() == null ? "nothing" : BuiltInRegistries.ENTITY_TYPE.getKey(s.getDirectEntity().getType()) + " at " + rel(s.getDirectEntity().position())) + (s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) ? ", that nothing stops" : "");
        EXTRA.merge("hurt by", from, (a, b) -> a.contains(b) || a.length() > 500 ? a : a + " | " + b);
    }
    /** The stranger lives through a bomb that nothing stops. (Dead, they are gone from the world, and the land about the wall is unloaded with them.) */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void lives(net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent event) {
        if (ON && now != null && now.group.equals("bombs") && event.getEntity() instanceof ServerPlayer) event.setInvulnerable(true);
    }
    /** (And what was turned away, or tried before the wall was asked.) */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void struck(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (!ON || now == null || !now.group.equals("bombs") || !(event.getEntity() instanceof Cow cow) || !COWS.contains(cow)) return;
        String from = event.getSource().typeHolder().getRegisteredName() + (event.isCanceled() ? " (turned away)" : "");
        EXTRA.merge("struck by", from, (a, b) -> a.contains(b) || a.length() > 300 ? a : a + " | " + b);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void touched(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Added event) {
        if (!ON || now == null || !(event.getEntity() instanceof Cow cow) || !COWS.contains(cow)) return;
        EXTRA.merge("effect", event.getEffectInstance().getEffect().getRegisteredName() + " from " + (event.getEffectSource() == null ? "nobody" : BuiltInRegistries.ENTITY_TYPE.getKey(event.getEffectSource().getType()) + " at " + rel(event.getEffectSource().position())), (a, b) -> a.contains(b) || a.length() > 400 ? a : a + " | " + b);
    }
    @SubscribeEvent public static void blew(net.neoforged.neoforge.event.level.ExplosionEvent.Start event) {
        if (ON && now != null && event.getLevel() == world) EXTRA.merge("blast", rel(event.getExplosion().center()) + " of " + event.getExplosion().radius(), (a, b) -> a.length() > 200 ? a : a + " | " + b);
    }

    /** Which cows a blast is still going to push and hurt, once the wall has had its say. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void blows(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (ON && now != null && event.getLevel() == world) EXTRA.merge("blast reaches", event.getExplosion().getClass().getSimpleName() + " " + COWS.stream().filter(event.getAffectedEntities()::contains).count() + " cows, " + event.getAffectedBlocks().stream().filter(FieldPackCheck::in).count() + " blocks inside", (a, b) -> a.contains(b) || a.length() > 200 ? a : a + " | " + b);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void after(ServerTickEvent.Post event) {
        if (!ON || !began || over) return;
        try { step(event.getServer()); } catch (Throwable broken) { note("FAIL the run itself: " + broken); broken.printStackTrace(); over = true; }
    }
    private static void step(net.minecraft.server.MinecraftServer server) {
        p = server.getPlayerList().getPlayers().getFirst();
        if (now == null) {
            if (settle > 0) { settle--; return; }
            if (AGAIN) { AGAIN = false; reset(); }
            if (waiting()) return;
            if (!walls()) { if (++waited == 400) { note("FAIL the walls are not as they should be: here " + generator.doing() + ", far " + other.doing()); over = true; } return; }
            waited = 0;
            now = TRIALS.poll();
            if (now == null) { note("TRIED " + done + "; " + through + " did something behind the wall"); over = true; return; }
            write("current.txt", now.group + "/" + now.name, false);
            boolean fast = !now.real;
            if (fast != server.tickRateManager().isSprinting()) { if (fast) server.tickRateManager().requestGameToSprint(10_000_000); else server.tickRateManager().stopSprinting(); }
            t = 0;
        }
        // (What a person does comes in as a packet, and is their turn. Done from here without that, it would be nobody's.)
        Throwable[] thrown = {null};
        Runnable turn = () -> { try { now.each.run(t); } catch (Throwable e) { thrown[0] = e; } };
        // (Items come in as packets of their own: see arrives.)
        if (now.group.equals("guns")) { Act.uses(p, null); Act.by(p, turn); } else turn.run();
        if (thrown[0] != null) { Throwable broken = thrown[0]; EXTRA.put("broke at " + t, "" + (broken.getCause() == null ? broken : broken.getCause())); }
        if (!now.group.equals("speed")) for (Entity e : world.getEntities((Entity) null, new AABB(C).inflate(24), e -> !(e instanceof Player) && !COWS.contains(e) && e != gem && !(e instanceof ItemEntity))) if (SEEN.size() < 6) SEEN.add(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
        if (++t < now.ticks) return;
        String[] got = result();
        boolean power = now.group.equals("power");
        done++;
        if (!got[0].isEmpty() && !power) through++;
        write("trials.tsv", now.group + "\t" + now.name + "\t" + got[0] + "\t" + got[1], true);
        now = null;
        // (Whoever comes back from another dimension has the land to load again first.)
        settle = p.level() == world ? 3 : 100;
        reset();
        if (settle == 100) AGAIN = true;
    }

    // ------------------------------------------------------------------
    // The client: the world, walking into the wall, and the photographs
    // ------------------------------------------------------------------

    private static boolean made, quit;
    private static int clientTicks, calm, age, run = -1, since, look = -1;
    private static String capture;
    private static final double[] SPEEDS = {.6, 1.2, 2, 2, 2, 3, 4, 9};
    private static double deepest;

    private static void server(java.util.function.Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("field pack", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    @EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
    public static final class Client {
        @SubscribeEvent public static void tick(ClientTickEvent.Post event) { if (ON && !quit) FieldPackCheck.tick(); }
        @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
            if (!ON || capture == null) return;
            var mc = Minecraft.getInstance();
            try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                var f = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture + ".png");
                Files.createDirectories(f.getParent());
                shot.writeToFile(f);
            } catch (Exception e) { note("FAIL " + capture + ": " + e); }
            capture = null;
        }
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        clientTicks++;
        if (!made) {
            if (mc.getOverlay() != null || clientTicks < 40) return;
            if (mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) { mc.options.onboardAccessibility = false; mc.setScreen(new TitleScreen(true)); return; }
            if (!(mc.screen instanceof TitleScreen) || ++calm < 40) return;
            made = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(GameRules.RULE_KEEPINVENTORY).set(true, null);
            mc.createWorldOpenFlows().createFreshLevel("FieldPack-" + System.currentTimeMillis(),
                    new LevelSettings("Field pack", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen != null) mc.setScreen(null);
        age++; since++;
        if (age % 10 == 0) { mc.getToasts().clear(); com.jayptucker.heroesevolved.network.ClientScreenTintState.clear(); }
        if (age == 76) server(q -> {
            CryoChamberService.release(q);
            q.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(NewPowers.SHADE));
            q.setGameMode(GameType.CREATIVE);
            q.getAbilities().flying = true; q.onUpdateAbilities();
            world = NewWorld.world(q.getServer());
            world.setDayTime(4000);
            q.getServer().overworld().setDayTime(4000);
            q.teleportTo(world, STAND.x, STAND.y + 2, STAND.z, 0, 12);
            try { var s = net.neoforged.neoforge.common.NeoForgeConfig.class.getField("SERVER").get(null); for (String n : List.of("removeErroringEntities", "removeErroringBlockEntities")) { var f = s.getClass().getDeclaredField(n); f.setAccessible(true); ((net.neoforged.neoforge.common.ModConfigSpec.BooleanValue) f.get(s)).set(true); } }
            catch (ReflectiveOperationException broken) { note("errors in things still stop the game: " + broken); }
        });
        if (age == 200) server(q -> { p = q; place(); reset(); });
        if (age == 300) server(q -> { p = q; reset(); if (WALL.equals("up") && !stands(generator)) note("FAIL the wall never shut: " + generator.doing()); note("WALL " + WALL); plan(); note("PLAN " + TRIALS.size() + " trials: " + TRIALS.stream().collect(java.util.stream.Collectors.groupingBy(x -> x.group, TreeMap::new, java.util.stream.Collectors.counting()))); began = true; });
        if (age < 320 || !over) return;
        if (run < 0) { run = 0; since = 0; server(q -> { q.getServer().tickRateManager().stopSprinting(); generator.on(true); reset(); }); }
        if (PARTS.contains("run") && run < SPEEDS.length) { running(mc); return; }
        if (PARTS.contains("look") && look < LOOKS.length) { looking(mc); return; }
        quit = true;
        TempestCamera.fix(null, null);
        PreviewQuiet.quit();
    }

    /** Thrown at the wall by whatever carries people in this pack, on their own game: they have to end outside it, where the server has them. */
    private static void running(Minecraft mc) {
        if (since < 60) return;
        double off = shape().off(mc.player.position());
        if (since == 60) deepest = 99;
        if (since >= 60 && since < 66) mc.player.setDeltaMovement(0, .04, SPEEDS[run]);
        if (since >= 60) deepest = Math.min(deepest, off);
        if (since >= 58) write("run.tsv", String.format(Locale.ROOT, "%d\t%.1f\t%d\tmine %s off %.2f moving %s\ttheirs %s off %.2f\t%s %s", run, SPEEDS[run], since, rel(mc.player.position()), off, String.format(Locale.ROOT, "%.2f %.2f %.2f", mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().y, mc.player.getDeltaMovement().z), rel(p.position()), shape().off(p.position()), mc.player.getVehicle() == null ? "" : "riding " + mc.player.getVehicle(), p.getVehicle() == null ? "" : "theirs riding " + p.getVehicle()), true);
        if (since < 140) return;
        double speed = SPEEDS[run];
        Vec3 mine = mc.player.position();
        double low = deepest;
        server(q -> note(String.format(Locale.ROOT, "RUN at %.1f blocks a tick: ends %.2f off the wall (%.2f at the least on their own screen), %.2f from where the server has them", speed, off, low, q.position().distanceTo(mine))));
        run++;
        since = 0;
        server(q -> reset());
    }

    private static final Vec3[][] LOOKS = {{new Vec3(-9, 3, -13), new Vec3(0, 2, 0)}, {new Vec3(-2, 1.6, -10), new Vec3(0, 1.5, -4)}, {new Vec3(12, 9, -12), new Vec3(0, 1, 0)}, {new Vec3(-2, 1.7, 2), new Vec3(1, 3, -9)}, {new Vec3(-9, 3, -13), new Vec3(0, 2, 0)}, {new Vec3(-2, 1.6, -10), new Vec3(0, 1.5, -4)}};
    private static void looking(Minecraft mc) {
        if (look < 0) { look = 0; since = 0; mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); }
        if (since == 1) { TempestCamera.fix(mid(LOOKS[look][0].x, LOOKS[look][0].y, LOOKS[look][0].z), mid(LOOKS[look][1].x, LOOKS[look][1].y, LOOKS[look][1].z)); server(q -> { long day = look < 4 ? 4000 : 17500; world.setDayTime(day); q.getServer().overworld().setDayTime(day); }); }
        if (since == 90) capture = "look-" + (look + 1);
        if (since == 94) { look++; since = 0; }
    }

    // ------------------------------------------------------------------ Other mods' classes, by name

    private static Class<?> type(String name) throws ClassNotFoundException { return Class.forName(name, true, FieldPackCheck.class.getClassLoader()); }
    private static Object call(Object on, String name, Object... args) throws ReflectiveOperationException {
        Class<?> type = on instanceof Class<?> c ? c : on.getClass();
        for (java.lang.reflect.Method m : type.getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            boolean fits = true;
            for (int i = 0; i < args.length; i++) fits &= args[i] == null || box(m.getParameterTypes()[i]).isInstance(args[i]);
            if (fits) { m.setAccessible(true); return m.invoke(on instanceof Class<?> ? null : on, args); }
        }
        throw new NoSuchMethodException(type.getName() + "." + name + java.util.Arrays.toString(args));
    }
    private static Class<?> box(Class<?> c) { return c == int.class ? Integer.class : c == float.class ? Float.class : c == double.class ? Double.class : c == boolean.class ? Boolean.class : c == long.class ? Long.class : c; }
}
