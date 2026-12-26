package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.story.sylar.SylarDuel;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarStalk;
import com.jayptucker.heroesevolved.story.sylar.SylarStory;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.story.sylar.UnboundAdmin;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import othermod.PackEffects;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Everything a modpack's mods can hold, freeze or catch a creature with, tried on Sylar in his duel with the pack's real mods:
 * {@code py -3 tools/modpack-check.py "<instance>" --sylar-traps} (docs/agents/servers.md).
 *
 * <p>First on husks, to learn what holds a creature at all: every item of every mod used on one ({@code interactOn}), then every
 * item with a use of its own used by the real client player from beside and from afar, every spell (Iron's Spells and its
 * add-ons, from scrolls), every amulet power, every kind of block under or in the feet of one (with power and a redstone signal),
 * and every effect. Whatever takes hold of a husk is then tried on him, in the duel with a second fighter there, and he is
 * watched every tick: gone, seated, leashed, switched off, made small, put in the item, sent away, or stood still too long is a
 * failure. A minute of the plain duel first, with nothing tried: he must not step out of anything.</p>
 *
 * <p>Results: {@code sylar-pack-traps/results.tsv} in the game folder (written as it goes, so a crash names what did it).
 * {@code heroes.check.part=1/2} does every second one (two games side by side), {@code heroes.check.only} a pattern of ids,
 * {@code heroes.check.stages} which stages to run; with {@code direct} among them no husk is asked first: every item, spell,
 * amulet power and effect goes straight to him. {@code heroes.check.done} is the results of a run that stopped part-way: its
 * blocks are not put down again, and those that took hold of a husk go on to him.</p>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SylarPackTraps {
    private static final boolean ON = Boolean.getBoolean("heroes.preview.sylarpacktraps");
    private static final String[] PART = System.getProperty("heroes.check.part", "0/1").split("/");
    private static final Pattern ONLY = Pattern.compile(System.getProperty("heroes.check.only", ".*"));
    private static final Pattern SKIP = Pattern.compile(System.getProperty("heroes.check.skip", "(?!)"));
    private static final Set<String> STAGES = Set.of(System.getProperty("heroes.check.stages", "touch,blocks,effects,items,spells,amulets,plain,sylar,others").split(","));
    private static final boolean DIRECT = STAGES.contains("direct");
    private static final String BEFORE = System.getProperty("heroes.check.done", "");
    /** Always worth trying, however many of a kind there are. */
    private static final Pattern LIKELY = Pattern.compile("trap|net(?!h)|jar|gem|cage|lasso|catch|captur|bottle|seal|soul|prison|freez|froz|ice|frost|chain|root|web|stasis|time|gravit|shrink|rope|lead_|_lead|hook|whip|wand|staff|snare|glue|quicksand|seat|chair|portal|teleport|fan|magnet|vacuum|conveyor|spike|sleep|dream|hypno|stun|paraly");
    private static final Vec3 HUSKS = new Vec3(100.5, -60, 100.5), HERE = new Vec3(300.5, -60, 0.5);
    private static final int GROUND = -61, STATIONS = 25;
    /** How long he may stand still with somebody to go for (Unbound's own patience, and a second over). */
    private static final int PATIENCE = 80;

    private SylarPackTraps() {}

    // What the client is asked to do, by the server's script.
    private static volatile int aim = -1;
    private static volatile boolean hold, sneak, strike;
    private static volatile String capture;
    private static boolean made;
    private static int clientTicks, settled, lost;

    private static Path out;
    private static ServerPlayer mara;
    private static UUID me;

    // ------------------------------------------------------------------
    // The client: a world, a hand on the mouse, a camera
    // ------------------------------------------------------------------

    @SubscribeEvent public static void client(ClientTickEvent.Pre e) {
        if (!ON) return;
        Minecraft mc = Minecraft.getInstance();
        clientTicks++;
        if (!made) {
            if (mc.getOverlay() != null || clientTicks < 40) return;
            if (mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) { mc.options.onboardAccessibility = false; mc.setScreen(new TitleScreen(true)); return; }
            if (!(mc.screen instanceof TitleScreen)) return;
            if (++settled < 40) return;
            made = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("PackTraps-" + System.currentTimeMillis(),
                    new LevelSettings("Pack traps", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
            return;
        }
        if (mc.player == null || mc.level == null) {
            // Thrown out of the world (another mod's packet, say): there is nobody left to try anything with.
            if (running && ++lost == 200) { PreviewQuiet.report("PACK_TRAPS FAIL the player was disconnected: see now.txt and latest.log"); PreviewQuiet.quit(); }
            return;
        }
        lost = 0;
        if (mc.screen != null && !(mc.screen instanceof ReceivingLevelScreen) && !(mc.screen instanceof LevelLoadingScreen) && running) mc.setScreen(null);
        if (!running) return;
        mc.getToasts().clear();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        Entity at = aim < 0 ? null : mc.level.getEntity(aim);
        if (at != null) {
            Vec3 to = at.getBoundingBox().getCenter().subtract(mc.player.getEyePosition());
            mc.player.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
            mc.player.setXRot((float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
            mc.player.yHeadRot = mc.player.getYRot();
        }
        mc.options.keyUse.setDown(hold);
        mc.options.keyShift.setDown(sneak);
        if (strike) {
            strike = false;
            if (at != null && mc.gameMode != null) { mc.gameMode.attack(mc.player, at); mc.player.swing(InteractionHand.MAIN_HAND); }
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post e) {
        String name = capture;
        if (name == null) return;
        capture = null;
        Minecraft mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path to = mc.gameDirectory.toPath().resolve("screenshots").resolve(name.replaceAll("[^a-zA-Z0-9_.-]", "_") + ".png");
            Files.createDirectories(to.getParent());
            image.writeToFile(to);
        } catch (Exception error) { System.out.println("PACK_TRAPS could not photograph " + name + ": " + error); }
    }

    // ------------------------------------------------------------------
    // The script (server thread)
    // ------------------------------------------------------------------

    /** One thing to try, on a husk or on him. */
    private interface Trial {
        String id();
        /** Another tick of it; false when it is over. */
        boolean tick(int t);
    }
    private static volatile boolean running;
    private static int age;
    private static final List<Runnable> STAGE = new ArrayList<>();
    private static final List<Trial> QUEUE = new ArrayList<>();
    private static Trial now;
    private static int t;
    /** What took hold of a husk, and how: to be tried on him. */
    private static final Map<String, Trial> HOLDS = new TreeMap<>();
    private static int tried, held, failed;

    private static void line(String... cells) {
        String text = String.join("\t", cells).replace('\n', ' ');
        System.out.println("PACK_TRAPS " + text);
        try { Files.writeString(out, text + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (IOException ignored) {}
    }

    @SubscribeEvent public static void unhurt(LivingIncomingDamageEvent event) { if (ON && event.getEntity() instanceof Player) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void server(ServerTickEvent.Post event) {
        if (!ON) return;
        MinecraftServer server = event.getServer();
        if (server.getPlayerList().getPlayers().isEmpty()) return;
        ServerPlayer p = me == null ? server.getPlayerList().getPlayers().getFirst() : server.getPlayerList().getPlayer(me);
        if (p == null) return;
        age++;
        try { step(server, p); }
        catch (Throwable error) {
            line("ERROR", now == null ? "-" : now.id(), error.toString());
            error.printStackTrace();
            now = null;
            hold = sneak = false;
        }
    }

    private static void step(MinecraftServer server, ServerPlayer p) throws Exception {
        if (age == 100) {
            me = p.getUUID();
            out = server.getServerDirectory().toAbsolutePath().normalize().resolve("sylar-pack-traps");
            Files.createDirectories(out);
            out = out.resolve("results.tsv");
            Files.deleteIfExists(out);
            PrologueService.skip(p);
        }
        if (age == 120) {
            CryoChamberService.release(p);
            p.setGameMode(GameType.SURVIVAL);
            p.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
            p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.PHASING_ID));
            PlayerAbilityService.grantAbility(p, ModAbilities.PHASING_ID);
            PlayerProgressionService.setPowerLevel(p, 12);
            PlayerPowerSyncService.sync(p);
            ServerLevel world = server.overworld();
            world.setWeatherParameters(240000, 0, false, false);
            world.setDayTime(6000);
            for (int cx = 0; cx <= 26; cx++) for (int cz = -5; cz <= 24; cz++) if (cx >= 12 && cx <= 26 && cz <= 6 || cx <= 16 && cz >= 2) world.setChunkForced(cx, cz, true);
            stand(p, HUSKS, HUSKS.add(0, 0, 5));
        }
        if (age < 260) return;
        if (age == 260) {
            clear(p, HUSKS);
            running = true;
            server.tickRateManager().setTickRate(Float.parseFloat(System.getProperty("heroes.check.rate", "60")));
            line("MODS", String.valueOf(ModList.get().size()), "part " + String.join("/", PART));
            stages(p);
        }
        if (now == null) {
            if (QUEUE.isEmpty()) {
                if (STAGE.isEmpty()) { finish(); return; }
                STAGE.removeFirst().run();
                return;
            }
            now = QUEUE.removeFirst();
            t = 0;
        }
        if (!now.tick(t++)) now = null;
    }

    private static boolean done;
    private static void finish() {
        if (done) return;
        done = true;
        running = false;
        line("DONE", "tried " + tried, "took hold of a husk " + held, "failures " + failed);
        PreviewQuiet.report("PACK_TRAPS " + (failed == 0 ? "PASS" : "FAIL") + " tried " + tried + ", " + held + " took hold of a husk, " + failed + " failures on Sylar");
        Minecraft.getInstance().execute(PreviewQuiet::quit);
    }

    private static boolean mine(int index) { return index % Integer.parseInt(PART[1]) == Integer.parseInt(PART[0]); }
    private static boolean wanted(String id) { return ONLY.matcher(id).find() && !SKIP.matcher(id).find(); }

    private static void stages(ServerPlayer p) {
        List<Item> items = items();
        if (STAGES.contains("touch")) STAGE.add(() -> QUEUE.add(new Touch(items, false)));
        if (STAGES.contains("blocks")) STAGE.add(() -> { QUEUE.addAll(blocks()); line("STAGE", "blocks", String.valueOf(QUEUE.size())); });
        if (DIRECT) STAGE.add(() -> QUEUE.add(new Begin()));
        if (STAGES.contains("effects")) STAGE.add(() -> { QUEUE.addAll(effects()); line("STAGE", "effects", String.valueOf(QUEUE.size())); });
        if (STAGES.contains("items")) STAGE.add(() -> {
            List<Item> own = own(items);
            for (int i = 0; i < own.size(); i++) if (mine(i)) QUEUE.add(used(new Tool(nameOf(own.get(i)), new ItemStack(own.get(i)), 20)));
            line("STAGE", "items", own.size() + " with a use of their own, " + QUEUE.size() + " here");
        });
        if (STAGES.contains("spells")) STAGE.add(() -> { QUEUE.addAll(spells(p)); line("STAGE", "spells", String.valueOf(QUEUE.size())); });
        if (STAGES.contains("amulets")) STAGE.add(() -> { QUEUE.addAll(amulets(p)); line("STAGE", "amulets", String.valueOf(QUEUE.size())); });
        if (!DIRECT && (STAGES.contains("plain") || STAGES.contains("sylar") || STAGES.contains("others"))) STAGE.add(() -> QUEUE.add(new Begin()));
        if (STAGES.contains("plain") && mine(0)) STAGE.add(() -> { QUEUE.add(new Plain(0)); QUEUE.add(new Plain(100_000)); });
        if (STAGES.contains("touch") && (STAGES.contains("sylar") || STAGES.contains("others"))) STAGE.add(() -> QUEUE.add(new Touch(items, true)));
        if (STAGES.contains("sylar")) STAGE.add(() -> { QUEUE.addAll(HOLDS.values()); line("STAGE", "sylar", String.valueOf(QUEUE.size())); });
        if (STAGES.contains("others") && mine(0)) STAGE.add(() -> { QUEUE.addAll(others()); line("STAGE", "others", String.valueOf(QUEUE.size())); });
    }

    // ------------------------------------------------------------------
    // What there is to try
    // ------------------------------------------------------------------

    private static Trial used(Tool tool) { return new Used(tool, DIRECT ? "sylar" : null); }

    private static String nameOf(Item item) { return BuiltInRegistries.ITEM.getKey(item).toString(); }
    private static boolean foreign(ResourceLocation id) { return !Set.of("minecraft", "neoforge", "heroesevolved").contains(id.getNamespace()); }
    private static List<Item> items() {
        List<Item> out = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) if (foreign(BuiltInRegistries.ITEM.getKey(item)) && !(item instanceof SpawnEggItem) && wanted(nameOf(item))) out.add(item);
        return out;
    }
    /** Those that do something of their own when used, struck with or used on a creature: a few of each class, and every likely one. */
    private static List<Item> own(List<Item> all) {
        Map<String, Integer> kinds = new HashMap<>();
        List<Item> out = new ArrayList<>();
        for (Item item : all) {
            if (item instanceof BlockItem ? !does(item, true) : !does(item, false)) continue;
            int n = kinds.merge(BuiltInRegistries.ITEM.getKey(item).getNamespace() + item.getClass().getName(), 1, Integer::sum);
            if (n <= 3 || LIKELY.matcher(BuiltInRegistries.ITEM.getKey(item).getPath()).find()) out.add(item);
        }
        return out;
    }
    private static boolean does(Item item, boolean block) {
        return declares(item, "interactLivingEntity", ItemStack.class, Player.class, LivingEntity.class, InteractionHand.class)
                || declares(item, "hurtEnemy", ItemStack.class, LivingEntity.class, LivingEntity.class)
                || declares(item, "onLeftClickEntity", ItemStack.class, Player.class, Entity.class)
                || declares(item, "use", Level.class, Player.class, InteractionHand.class)
                || !block && declares(item, "useOn", UseOnContext.class);
    }
    private static boolean declares(Item item, String name, Class<?>... args) {
        try {
            String by = item.getClass().getMethod(name, args).getDeclaringClass().getName();
            return !by.startsWith("net.minecraft.") && !by.startsWith("net.neoforged.");
        } catch (NoSuchMethodException | LinkageError e) { return false; }
    }

    /** Full of whatever it runs on. */
    private static ItemStack filled(ItemStack stack) {
        ItemStack out = stack.copy();
        try {
            var energy = out.getCapability(Capabilities.EnergyStorage.ITEM);
            if (energy != null) for (int i = 0; i < 400 && energy.receiveEnergy(1_000_000, false) > 0; i++);
        } catch (RuntimeException | LinkageError ignored) {}
        return out;
    }

    // ------------------------------------------------------------------
    // Watching a creature
    // ------------------------------------------------------------------

    /** What is wrong with somebody now, and what has been since this began. */
    private static final class Watch {
        final Mob it;
        final double scale, speed;
        final Set<MobEffect> effects = new java.util.HashSet<>();
        final TreeSet<String> seen = new TreeSet<>();
        final Level level;
        Vec3 was;
        int ticked, still, worst, since;
        double path;
        Watch(Mob it) {
            this.it = it; level = it.level(); was = it.position(); ticked = it.tickCount;
            scale = value(it, Attributes.SCALE); speed = value(it, Attributes.MOVEMENT_SPEED);
            for (var e : it.getActiveEffects()) effects.add(e.getEffect().value());
        }
        static double value(LivingEntity e, Holder<net.minecraft.world.entity.ai.attributes.Attribute> a) { var on = e.getAttribute(a); return on == null ? 1 : on.getValue(); }

        /** {@code going}: he means to be on his way somewhere now. */
        void tick(ServerPlayer p, boolean going) {
            since++;
            if (it.isRemoved()) { seen.add(it.getHealth() > 0 && it.deathTime == 0 ? "gone" : "killed"); }
            else {
                if (it.level() != level) seen.add("other world");
                // (Our own way of picking a creature up, which an item with no use of its own leaves room for: no trap of a mod's.)
                if (!(it instanceof SylarEntity) && EntityCarryService.isBeingCarried(it)) { EntityCarryService.releaseEntity(it); it.setNoAi(false); }
                if (it.isPassenger()) seen.add("riding " + BuiltInRegistries.ENTITY_TYPE.getKey(it.getVehicle().getType()));
                if (it.isLeashed()) seen.add("leashed");
                if (it.isNoAi()) seen.add("switched off");
                if (it.tickCount == ticked) seen.add("no ticks");
                if (Math.abs(value(it, Attributes.SCALE) - scale) > .02) seen.add("size x" + String.format(Locale.ROOT, "%.2f", value(it, Attributes.SCALE) / scale));
                if (value(it, Attributes.MOVEMENT_SPEED) < speed * .5) seen.add("slowed");
                for (var e : it.getActiveEffects()) if (!effects.contains(e.getEffect().value())) seen.add("effect " + BuiltInRegistries.MOB_EFFECT.getKey(e.getEffect().value()));
                double moved = it.position().subtract(was).horizontalDistance();
                path = path * .93 + moved;
                still = going && path < .12 ? still + 1 : 0;
                worst = Math.max(worst, still);
                if (still == 25) stands = stands();
            }
            ticked = it.tickCount;
            was = it.position();
            if (p != null) {
                String name = BuiltInRegistries.ENTITY_TYPE.getKey(it.getType()).toString();
                for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (holds(p.getInventory().getItem(i), name)) seen.add("in the item");
                if (holds(p.containerMenu.getCarried(), name)) seen.add("in the item");
            }
        }
        String stands = "";
        /** Why he may not be going: what his feet are in, and what his way of walking makes of it. */
        private String stands() {
            BlockPos feet = it.blockPosition();
            Vec3 in = it.position().subtract(Vec3.atBottomCenterOf(feet));
            var path = it.getNavigation().createPath(it.getX(), it.getY(), it.getZ() + 9, 1);
            return String.format(Locale.ROOT, "stands %.2f %.2f %.2f in %s over %s, %s, %s, way %s, looks %.0f, falls %.2f", in.x, in.y, in.z,
                    BuiltInRegistries.BLOCK.getKey(it.level().getBlockState(feet).getBlock()), BuiltInRegistries.BLOCK.getKey(it.level().getBlockState(feet.below()).getBlock()),
                    it.onGround() ? "on ground" : it.isInLiquid() ? "in a liquid" : "on nothing", it.getNavigation().isDone() ? "going nowhere" : "on his way",
                    path == null ? "none" : path.getNodeCount() + " long, ends " + (int) path.getEndNode().asVec3().distanceTo(it.position()) + " off", value(it, Attributes.FOLLOW_RANGE), it.getDeltaMovement().y);
        }
        private static boolean holds(ItemStack stack, String name) {
            if (stack.isEmpty() || stack.getComponentsPatch().isEmpty()) return false;
            String text = stack.getComponentsPatch().toString();
            return text.contains("id:\"" + name) || text.contains(name);
        }
        /** Whether something has hold of them: caught, seated, tied, switched off, shrunk, or standing still for {@code ticks}. */
        boolean caught(int ticks) {
            return worst >= ticks || seen.stream().anyMatch(s -> s.equals("gone") || s.equals("other world") || s.startsWith("riding") || s.equals("leashed") || s.equals("switched off")
                    || s.equals("no ticks") || s.startsWith("size") || s.equals("slowed") || s.equals("in the item"));
        }
        String words() { return String.join(", ", seen) + (worst > 20 ? (seen.isEmpty() ? "" : ", ") + "still for " + worst + " ticks" : ""); }
    }

    private static Husk husk(ServerLevel level, Vec3 at) {
        Husk husk = EntityType.HUSK.create(level);
        husk.moveTo(at.x, at.y, at.z, 180, 0);
        husk.goalSelector.removeAllGoals(g -> true);
        husk.targetSelector.removeAllGoals(g -> true);
        husk.setPersistenceRequired();
        husk.setCanPickUpLoot(false);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        husk.setHealth(husk.getMaxHealth());
        level.addFreshEntity(husk);
        return husk;
    }

    private static void stand(ServerPlayer p, Vec3 at, Vec3 look) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(look.x - at.x), look.z - at.z));
        if (p == mara) { p.moveTo(at.x, at.y, at.z, yaw, 0); p.setYHeadRot(yaw); p.yBodyRot = yaw; }
        else p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, yaw, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
    }

    /** Everything back as it was round {@code middle}: the ground, whatever was summoned, the player. */
    private static void clear(ServerPlayer p, Vec3 middle) {
        aim = -1; hold = sneak = strike = false;
        ServerLevel level = p.getServer().overworld();
        if (p.isPassenger()) p.stopRiding();
        if (p.containerMenu != p.inventoryMenu) p.closeContainer();
        p.stopUsingItem();
        p.getInventory().clearContent();
        p.containerMenu.setCarried(ItemStack.EMPTY);
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(10);
        p.clearFire();
        p.setNoGravity(false);
        p.setInvisible(false);
        if (p.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) p.setGameMode(GameType.SURVIVAL);
        SylarEntity him = SylarDuel.sylar();
        for (Entity e : level.getEntities((Entity) null, new AABB(middle, middle).inflate(110, 200, 110), e -> !(e instanceof Player)
                && !BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("heroesevolved"))) if (e != him) e.discard();
        BlockPos m = BlockPos.containing(middle);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = -26; x <= 26; x++) for (int z = -26; z <= 26; z++) for (int y = -64; y <= -36; y++) {
            BlockState should = y == -64 ? Blocks.BEDROCK.defaultBlockState() : y < GROUND ? Blocks.DIRT.defaultBlockState() : y == GROUND ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState();
            at.set(m.getX() + x, y, m.getZ() + z);
            if (level.getBlockState(at) != should) level.setBlock(at, should, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
    }

    private static void drops(ServerLevel level, Vec3 at) { for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(40))) e.discard(); }

    // ------------------------------------------------------------------
    // Every item, used on them once
    // ------------------------------------------------------------------

    /** Used on a creature at arm's length, two hundred a tick: what the server does with it, whoever asks. */
    private record Touch(List<Item> items, boolean him) implements Trial {
        private static int next, caught;
        @Override public String id() { return "touch " + next; }
        @Override public boolean tick(int t) {
            ServerPlayer p = player();
            ServerLevel level = p.serverLevel();
            if (t == 0) { next = 0; caught = 0; if (him) clear(p, SylarDuel.middle()); else clear(p, HUSKS); return true; }
            Vec3 at = him ? SylarDuel.middle() : HUSKS;
            Mob it = null;
            for (int i = 0; i < 150 && next < items.size(); i++, next++) {
                Item item = items.get(next);
                if (him) { if (!duel(p)) return false; it = SylarDuel.sylar(); it.setPos(at); UnboundAdmin.letGo(); }
                else if (it == null || it.isRemoved()) it = husk(level, at);
                if (i == 0) stand(p, at.add(2, 0, 0), at);
                for (boolean crouched : new boolean[]{false, true}) {
                    ItemStack stack = filled(new ItemStack(item));
                    p.getInventory().clearContent();
                    p.setItemInHand(InteractionHand.MAIN_HAND, stack);
                    p.setShiftKeyDown(crouched);
                    Watch watch = new Watch(it);
                    try { p.interactOn(it, InteractionHand.MAIN_HAND); } catch (Throwable error) { line("ERROR", nameOf(item), "used on: " + error); }
                    watch.ticked = -1;
                    watch.tick(p, false);
                    if (p.containerMenu != p.inventoryMenu) p.closeContainer();
                    if (watch.caught(1000)) {
                        caught++;
                        line(him ? "TOUCH-HIM-FAIL" : "TOUCH", nameOf(item), watch.words());
                        if (him) failed++;
                        else if (wanted(nameOf(item))) HOLDS.putIfAbsent("item " + nameOf(item), new Used(new Tool(nameOf(item), new ItemStack(item), 20), "sylar"));
                        if (!him) { it.discard(); it = husk(level, at); }
                    } else if (!him && it instanceof Husk && !watch.seen.isEmpty()) { it.discard(); it = husk(level, at); }
                }
                p.setShiftKeyDown(false);
            }
            drops(level, at);
            if (!him) for (Husk husk : level.getEntitiesOfClass(Husk.class, new AABB(at, at).inflate(20))) husk.discard();
            if (next < items.size()) return true;
            line("STAGE", him ? "touch him" : "touch", items.size() + " items, " + caught + " took hold");
            return false;
        }
    }

    // ------------------------------------------------------------------
    // One item, spell or amulet power, used by the real player
    // ------------------------------------------------------------------

    /** What is used, how long the key is held for it, and (for one that isn't an item) what the server does for it. */
    private record Tool(String id, ItemStack stack, int hold, Consumer<ServerPlayer> before, Consumer<ServerPlayer> fire, int window) {
        Tool(String id, ItemStack stack, int hold) { this(id, stack, hold, null, null, 60); }
    }

    /** Used from beside them, struck with, then used from afar, and watched. {@code on}: "sylar", or null for a husk. */
    private static final class Used implements Trial {
        private final Tool tool;
        private final String on;
        private Mob it;
        private Watch watch;
        private int outs, end;
        private String error = "";
        Used(Tool tool, String on) { this.tool = tool; this.on = on; }
        @Override public String id() { return (on == null ? "" : "him: ") + tool.id; }

        @Override public boolean tick(int t) {
            ServerPlayer p = player();
            Vec3 at = on == null ? HUSKS : SylarDuel.middle();
            int near = 4 + Math.max(8, tool.hold), far = near + 14, last = far + Math.max(20, tool.hold);
            if (t == 0) {
                note(id());
                end = last + tool.window;
                if (on != null && !duel(p)) { failed++; line("FAIL", id(), "the duel would not start"); return false; }
                clear(p, at);
                if (on == null) it = husk(p.getServer().overworld(), at);
                else {
                    it = SylarDuel.sylar();
                    UnboundAdmin.letGo();
                    it.setPos(at);
                    it.setHealth(it.getMaxHealth());
                    stand(mara, at.add(-17, 0, 4), at);
                    outs = ((SylarEntity) it).unbound().outs();
                }
                stand(p, at.add(2.3, 0, 0), at);
                give(p);
                watch = new Watch(it);
                return true;
            }
            p.setHealth(p.getMaxHealth());
            if (p.level() != p.getServer().overworld()) stand(p, at.add(9, 0, 0), at);
            aim = it.getId();
            if (t == 4) use(p, true);
            if (t == near) use(p, false);
            // (And once by the server's own hand, in case the click missed.)
            if (t == near + 2 && on != null && tool.fire == null && !it.isRemoved()) { p.interactOn(it, InteractionHand.MAIN_HAND); if (p.containerMenu != p.inventoryMenu) p.closeContainer(); }
            if (t == near + 4) strike = true;
            if (t == near + 10) {
                Vec3 to = away(it, at);
                stand(p, to, it.position());
                give(p);
            }
            if (t == far) use(p, true);
            if (t == far + 6 && on != null) capture = "him " + tool.id;
            if (t == last) use(p, false);
            // Its own ticks, but nobody's mind of its own: it walks at the player.
            if (on == null && !it.isRemoved() && t % 5 == 0 && t > far) it.getNavigation().moveTo(p, 1.2);
            double off = p.distanceTo(it);
            if (on != null) off = Math.min(off, mara.distanceTo(it));
            // (He only walks to somebody more than nine blocks off: SylarDuel.walk.)
            boolean going = t > far && off > (on == null ? 3.5 : 10);
            watch.tick(p, going);
            if (it.isRemoved() && t < end - 2) end = t + 2;
            if (on != null && !SylarDuel.running() && t < end - 2) end = t + 2;
            if (t < end) return true;
            return over(p);
        }
        private Vec3 away(Mob it, Vec3 middle) {
            // On his ground, and far enough off that he comes after them.
            int far = on == null ? 9 : 14;
            Vec3 way = middle.subtract(it.position()).multiply(1, 0, 1);
            way = way.length() < 1 ? new Vec3(1, 0, 0) : way.normalize();
            return new Vec3(it.getX() + way.x * far, -60, it.getZ() + way.z * far);
        }
        private void give(ServerPlayer p) {
            p.getInventory().clearContent();
            p.getCooldowns().removeCooldown(tool.stack.getItem());
            p.setItemInHand(InteractionHand.MAIN_HAND, filled(tool.stack));
            for (String ammo : new String[]{"minecraft:arrow", "minecraft:snowball"}) p.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(ammo)), 16));
            if (tool.before != null) tool.before.accept(p);
        }
        private void use(ServerPlayer p, boolean down) {
            if (tool.fire == null) { hold = down; return; }
            if (down) try { tool.fire.accept(p); } catch (Throwable e) { error = " (" + e + ")"; }
        }
        private boolean over(ServerPlayer p) {
            hold = sneak = false;
            tried++;
            if (on == null) {
                boolean caught = watch.caught(25);
                if (caught) { held++; HOLDS.put((tool.fire == null ? "item " : "power ") + tool.id, new Used(tool, "sylar")); }
                line(caught ? "HOLDS" : "nothing", id(), watch.words() + error);
                it.discard();
                return false;
            }
            List<String> wrong = new ArrayList<>();
            SylarEntity s = SylarDuel.sylar();
            if (!SylarDuel.running() || it.isRemoved() || s != it) wrong.add("he is gone (" + it.getRemovalReason() + ")");
            if (it.isPassenger()) wrong.add("he rides");
            if (it.isLeashed()) wrong.add("he is led");
            if (it.isNoAi()) wrong.add("he is switched off");
            if (it.isNoGravity()) wrong.add("he has no weight");
            for (String s2 : watch.seen) if (s2.equals("other world") || s2.startsWith("size")) wrong.add(s2);
            // (A swab or a filter only writes down what kind of creature it touched. In the item and gone is caught.)
            if (watch.worst > PATIENCE) wrong.add("he stood still for " + watch.worst + " ticks");
            for (Entity e : p.getServer().overworld().getAllEntities()) if (e instanceof SylarEntity other && other != s && !other.copy() && !other.decoy()) wrong.add("another of him stands at " + e.position());
            line(wrong.isEmpty() ? "ok" : "FAIL", id(), String.join("; ", wrong), watch.words() + error, "stepped out " + (s == null ? "?" : s.unbound().outs() - outs), "still " + watch.worst);
            if (!wrong.isEmpty()) { failed++; capture = "FAIL " + tool.id; PreviewQuiet.report("PACK_TRAPS FAIL " + tool.id + ": " + String.join("; ", wrong)); }
            clear(p, SylarDuel.running() ? SylarDuel.middle() : HERE);
            it.setNoGravity(false);
            return false;
        }
    }

    // ------------------------------------------------------------------
    // Spells and amulets
    // ------------------------------------------------------------------

    public static Class<?> type(String name) throws ClassNotFoundException { return Class.forName(name, true, SylarPackTraps.class.getClassLoader()); }
    public static Object call(Object on, String name, Object... args) throws ReflectiveOperationException {
        Class<?> type = on instanceof Class<?> c ? c : on.getClass();
        for (Method m : type.getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            boolean fits = true;
            for (int i = 0; i < args.length; i++) fits &= args[i] == null || box(m.getParameterTypes()[i]).isInstance(args[i]);
            if (fits) { m.setAccessible(true); return m.invoke(on instanceof Class<?> ? null : on, args); }
        }
        throw new NoSuchMethodException(type.getName() + "." + name + Arrays.toString(args));
    }
    private static Class<?> box(Class<?> c) { return c == int.class ? Integer.class : c == float.class ? Float.class : c == double.class ? Double.class : c == boolean.class ? Boolean.class : c == long.class ? Long.class : c; }

    private static List<Trial> spells(ServerPlayer p) {
        List<Trial> out = new ArrayList<>();
        if (!ModList.get().isLoaded("irons_spellbooks")) return out;
        try {
            List<?> all = (List<?>) call(type("io.redspace.ironsspellbooks.api.registry.SpellRegistry"), "getEnabledSpells");
            Item scroll = BuiltInRegistries.ITEM.get(ResourceLocation.parse("irons_spellbooks:scroll"));
            Class<?> containers = type("io.redspace.ironsspellbooks.api.spells.ISpellContainer"), magic = type("io.redspace.ironsspellbooks.api.magic.MagicData");
            for (int i = 0; i < all.size(); i++) {
                Object spell = all.get(i);
                String id = "spell " + call(spell, "getSpellResource");
                if (!mine(i) || !wanted(id)) continue;
                int level = (Integer) call(spell, "getMaxLevel"), cast = (Integer) call(spell, "getEffectiveCastTime", level, p);
                ItemStack stack = new ItemStack(scroll);
                call(containers, "set", stack, call(containers, "createScrollContainer", spell, level, stack));
                out.add(used(new Tool(id, stack, Math.min(cast, 160) + 12, player -> {
                    try {
                        Object data = call(magic, "getPlayerMagicData", player);
                        call(data, "resetCastingState");
                        call(data, "setMana", 100_000F);
                        call(call(data, "getPlayerCooldowns"), "clearCooldowns");
                    } catch (ReflectiveOperationException e) { System.out.println("PACK_TRAPS " + id + ": " + e); }
                }, null, 110)));
            }
            // All of them learned at once and unsent: Iron's Spells writes the set out on the network's own thread, and a spell
            // learned meanwhile throws the player out of the world.
            Object known = call(call(magic, "getPlayerMagicData", p), "getSyncedData");
            for (Object spell : all) call(known, "learnSpell", spell, false);
            out.addFirst(new Trial() {
                @Override public String id() { return "learning the spells"; }
                @Override public boolean tick(int t) { return t < 60; }
            });
        } catch (ReflectiveOperationException | LinkageError e) { line("ERROR", "spells", e.toString()); e.printStackTrace(); }
        return out;
    }

    private static List<Trial> amulets(ServerPlayer p) {
        List<Trial> out = new ArrayList<>();
        if (!ModList.get().isLoaded("amuletmod")) return out;
        try {
            Class<?> items = type("com.amuletmod.amulet.AmuletItem"), amulets = type("com.amuletmod.amulet.Amulets"), cooldowns = type("com.amuletmod.amulet.AbilityCooldowns");
            int slots = type("com.amuletmod.amulet.ActiveAbility").getField("MAX_SLOTS").getInt(null), n = 0;
            for (Item item : BuiltInRegistries.ITEM) {
                if (!items.isInstance(item)) continue;
                ItemStack stack = new ItemStack(item);
                for (int slot = 0; slot < slots; slot++) for (boolean crouched : new boolean[]{false, true}) {
                    Object origin;
                    try { origin = call(item, crouched ? "sneakAbilityAt" : "abilityAt", stack, slot); } catch (ReflectiveOperationException e) { continue; }
                    if (origin == null) continue;
                    String id = "amulet " + BuiltInRegistries.ITEM.getKey(item).getPath() + " " + (slot + 1) + (crouched ? " crouched" : "") + " " + call(origin, "ability").getClass().getSimpleName();
                    int key = slot;
                    if (!mine(n++) || !wanted(id)) continue;
                    out.add(used(new Tool(id, ItemStack.EMPTY.isEmpty() ? new ItemStack(net.minecraft.world.item.Items.STICK) : stack, 40, player -> {
                        player.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4).withSuppressedOutput(),
                                "curios replace necklace 0 " + player.getScoreboardName() + " with " + BuiltInRegistries.ITEM.getKey(item));
                        try { call(cooldowns, "setDisabled", player, true); call(cooldowns, "clearAll", player); } catch (ReflectiveOperationException e) { System.out.println("PACK_TRAPS " + e); }
                    }, player -> {
                        player.setShiftKeyDown(crouched);
                        try { call(amulets, "tryActivateAbility", player, key); }
                        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
                        finally { player.setShiftKeyDown(false); }
                    }, 100)));
                }
            }
        } catch (ReflectiveOperationException | LinkageError e) { line("ERROR", "amulets", e.toString()); e.printStackTrace(); }
        return out;
    }

    // ------------------------------------------------------------------
    // Blocks and effects, twenty-five husks at a time
    // ------------------------------------------------------------------

    private static Vec3 station(int i) { return HUSKS.add((i % 5 - 2) * 22, 0, (i / 5 - 2) * 22 + 70); }

    /** What is done to a husk standing by itself, told to walk off. */
    private interface Doing { String id(); void begin(ServerLevel level, Vec3 at, Mob it); default void tick(ServerLevel level, Vec3 at) {} default Trial onHim() { return new Done(this); } }

    private static final class Many implements Trial {
        private final List<Doing> doing;
        private final List<Watch> watches = new ArrayList<>();
        Many(List<Doing> doing) { this.doing = doing; }
        @Override public String id() { return "many: " + String.join(", ", doing.stream().map(Doing::id).toList()); }
        @Override public boolean tick(int t) {
            ServerPlayer p = player();
            ServerLevel level = p.getServer().overworld();
            if (t == 0) {
                note(id());
                clear(p, HUSKS);
                stand(p, HUSKS, HUSKS.add(0, 0, 5));
                for (int i = 0; i < doing.size(); i++) {
                    Vec3 at = station(i);
                    clearStation(level, at);
                    Husk husk = husk(level, at.add(0, .8, 0));
                    watches.add(new Watch(husk));
                    try { doing.get(i).begin(level, at, husk); } catch (Throwable e) { line("ERROR", doing.get(i).id(), e.toString()); }
                }
                return true;
            }
            for (int i = 0; i < doing.size(); i++) {
                Vec3 at = station(i);
                Watch w = watches.get(i);
                if (t % 5 == 0) {
                    try { doing.get(i).tick(level, at); } catch (Throwable ignored) {}
                    if (!w.it.isRemoved()) w.it.getNavigation().moveTo(at.x, at.y, at.z + 9, 1.1);
                }
                w.tick(null, t > 15 && w.it.position().distanceTo(at.add(0, 0, 9)) > 2);
            }
            if (t < 90) return true;
            for (int i = 0; i < doing.size(); i++) {
                tried++;
                Watch w = watches.get(i);
                boolean caught = w.caught(45);
                if (caught) { held++; HOLDS.put(doing.get(i).id(), doing.get(i).onHim()); }
                line(caught ? "HOLDS" : "nothing", doing.get(i).id(), w.words());
                if (!w.it.isRemoved()) w.it.discard();
                clearStation(level, station(i));
            }
            return false;
        }
    }
    private static void note(String id) { try { Files.writeString(out.resolveSibling("now.txt"), id); } catch (IOException ignored) {} }
    private static void clearStation(ServerLevel level, Vec3 at) {
        for (Entity e : level.getEntities((Entity) null, new AABB(at, at).inflate(10, 30, 10), e -> !(e instanceof Player))) e.discard();
        BlockPos m = BlockPos.containing(at);
        for (BlockPos b : BlockPos.betweenClosed(m.offset(-10, -4, -10), m.offset(10, 8, 10))) {
            BlockState should = b.getY() == -64 ? Blocks.BEDROCK.defaultBlockState() : b.getY() < GROUND ? Blocks.DIRT.defaultBlockState() : b.getY() == GROUND ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState();
            if (level.getBlockState(b) != should) level.setBlock(b, should, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
    }
    private static List<Trial> batches(List<Doing> all) {
        List<Trial> out = new ArrayList<>();
        List<Doing> own = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) if (mine(i / STATIONS)) own.add(all.get(i));
        for (int i = 0; i < own.size(); i += STATIONS) out.add(new Many(own.subList(i, Math.min(own.size(), i + STATIONS))));
        return out;
    }

    /** A block where they stand: under their feet if it is a whole one, at their feet if not, with a signal below and all the power it will take. */
    private record Put(Block block) implements Doing {
        @Override public String id() { return "block " + BuiltInRegistries.BLOCK.getKey(block); }
        private BlockPos at(ServerLevel level, Vec3 at) {
            BlockPos feet = BlockPos.containing(at);
            boolean whole;
            try { whole = Block.isShapeFullBlock(block.defaultBlockState().getCollisionShape(level, feet)); } catch (RuntimeException e) { whole = true; }
            return whole ? feet.below() : feet;
        }
        @Override public void begin(ServerLevel level, Vec3 at, Mob it) {
            BlockPos pos = at(level, at);
            level.setBlock(pos.below(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            block.setPlacedBy(level, pos, level.getBlockState(pos), null, new ItemStack(block));
        }
        @Override public void tick(ServerLevel level, Vec3 at) {
            BlockPos pos = at(level, at);
            for (Direction side : new Direction[]{null, Direction.DOWN, Direction.NORTH, Direction.UP}) {
                var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
                if (energy != null) for (int i = 0; i < 20 && energy.receiveEnergy(1_000_000, false) > 0; i++);
            }
        }
    }
    private static List<Trial> blocks() {
        Map<String, Integer> kinds = new HashMap<>();
        Map<String, String> before = new HashMap<>();
        if (!BEFORE.isEmpty()) try {
            for (String was : Files.readAllLines(Path.of(BEFORE))) { String[] cells = was.split("\t"); if (cells.length > 1) before.put(cells[1], cells[0]); }
        } catch (IOException error) { line("ERROR", "done", error.toString()); }
        List<Doing> all = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if (!foreign(id) || !wanted("block " + id) || block.getClass().getName().startsWith("net.minecraft.") && kinds.getOrDefault(id.getNamespace() + block.getClass(), 0) > 0) continue;
            int n = kinds.merge(id.getNamespace() + block.getClass(), 1, Integer::sum);
            String was = before.get("block " + id);
            if ("HOLDS".equals(was)) HOLDS.put("block " + id, new Put(block).onHim());
            else if (was == null && (n <= 1 || n <= 12 && LIKELY.matcher(id.getPath()).find())) all.add(new Put(block));
        }
        return batches(all);
    }

    /** An effect of theirs, put on by somebody else's code. */
    private record Effect(Holder<MobEffect> effect, String name) implements Doing {
        @Override public String id() { return "effect " + name; }
        @Override public void begin(ServerLevel level, Vec3 at, Mob it) { PackEffects.put(it, effect, 400, 3, player()); }
    }
    private static List<Trial> effects() {
        List<Doing> all = new ArrayList<>();
        BuiltInRegistries.MOB_EFFECT.holders().forEach(h -> { if (!h.key().location().getNamespace().equals("heroesevolved") && wanted("effect " + h.key().location())) all.add(new Effect(h, h.key().location().toString())); });
        if (DIRECT) { List<Trial> out = new ArrayList<>(); for (int i = 0; i < all.size(); i++) if (mine(i)) out.add(all.get(i).onHim()); return out; }
        return batches(all);
    }

    // ------------------------------------------------------------------
    // Him
    // ------------------------------------------------------------------

    private static ServerPlayer player() { return Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayer(me); }

    /** The duel, if it isn't running: past its talk, with no moves of his own coming. */
    private static int began;
    private static boolean duel(ServerPlayer p) {
        // (He leaves by himself when the duel's time is up, so it begins again well before that.)
        if (SylarDuel.running() && SylarDuel.sylar() != null && !SylarDuel.sylar().isRemoved() && age - began < SylarDuel.TIME_LIMIT - 1600) { SylarDuel.holdOff(100_000); return true; }
        began = age;
        stand(p, HERE, HERE.add(0, 0, 5));
        if (mara != null) stand(mara, HERE.add(4, 0, 0), HERE);
        SylarDuel.reset();
        String said = SylarStalk.duel(p);
        if (!SylarDuel.running()) { line("ERROR", "duel", said); return false; }
        SylarDuel.skipTalk();
        SylarDuel.holdOff(100_000);
        SylarVoice.clear();
        return true;
    }

    private static final class Begin implements Trial {
        @Override public String id() { return "the duel begins"; }
        @Override public boolean tick(int t) {
            ServerPlayer p = player();
            if (t == 0) {
                clear(p, HUSKS);
                SylarStory.wake(p);
                SylarStory.out(p.getServer());
                SylarVoice.clear();
                stand(p, HERE, HERE.add(0, 0, 5));
                mara = standIn(p, "Mara", HERE.add(4, 0, 0));
                var board = p.getServer().getScoreboard();
                var party = board.getPlayerTeam("preview_party") != null ? board.getPlayerTeam("preview_party") : board.addPlayerTeam("preview_party");
                board.addPlayerToTeam(p.getScoreboardName(), party);
                board.addPlayerToTeam(mara.getScoreboardName(), party);
            }
            if (t == 60) line("DUEL", String.valueOf(duel(p)), "with Mara: " + SylarDuel.party().contains(mara));
            return t < 90;
        }
    }

    /** A minute of the duel with nothing tried on him: he must step out of nothing. {@code rest}: 0 lets him fight. */
    private static final class Plain implements Trial {
        private final int rest;
        private Watch watch;
        private int outs;
        Plain(int rest) { this.rest = rest; }
        @Override public String id() { return rest == 0 ? "plain fight" : "plain walk"; }
        @Override public boolean tick(int t) {
            ServerPlayer p = player();
            if (t == 0) { if (!duel(p)) return false; clear(p, SylarDuel.middle()); stand(p, SylarDuel.middle().add(6, 0, 0), SylarDuel.middle()); SylarDuel.holdOff(rest); outs = SylarDuel.sylar().unbound().outs(); watch = new Watch(SylarDuel.sylar()); }
            SylarEntity s = SylarDuel.sylar();
            if (s == null) { failed++; line("FAIL", id(), "the duel ended by itself"); return false; }
            p.setHealth(p.getMaxHealth()); mara.setHealth(mara.getMaxHealth());
            // Both of them keep moving, so he always has somewhere to go.
            if (t % 100 == 50) { double a = t * .7; stand(p, SylarDuel.middle().add(Math.cos(a) * 13, 0, Math.sin(a) * 13), s.position()); stand(mara, SylarDuel.middle().add(-Math.cos(a) * 13, 0, -Math.sin(a) * 13), s.position()); }
            aim = s.getId();
            watch.tick(p, Math.min(p.distanceTo(s), mara.distanceTo(s)) > 10);
            if (t < 1200) return true;
            boolean ok = s.unbound().outs() == outs;
            if (!ok) { failed++; PreviewQuiet.report("PACK_TRAPS FAIL " + id() + ": with nothing tried on him he stepped out " + (s.unbound().outs() - outs) + " times"); }
            line(ok ? "ok" : "FAIL", id(), "stepped out " + (s.unbound().outs() - outs), "still at most " + watch.worst, watch.words());
            SylarDuel.holdOff(100_000);
            return false;
        }
    }

    /** What was done to a husk by itself, done to him where he stands. */
    private static final class Done implements Trial {
        private final Doing doing;
        private Watch watch;
        private Vec3 at;
        private int outs;
        Done(Doing doing) { this.doing = doing; }
        @Override public String id() { return "him: " + doing.id(); }
        @Override public boolean tick(int t) {
            ServerPlayer p = player();
            ServerLevel level = p.getServer().overworld();
            if (t == 0) {
                note(id());
                if (!duel(p)) { failed++; line("FAIL", id(), "the duel would not start"); return false; }
                at = SylarDuel.middle();
                clear(p, at);
                stand(p, at.add(14, 0, 0), at);
                stand(mara, at.add(-17, 0, 4), at);
                SylarEntity s = SylarDuel.sylar();
                UnboundAdmin.letGo();
                s.setHealth(s.getMaxHealth());
                s.setPos(at.add(0, .8, 0));
                s.setDeltaMovement(Vec3.ZERO);
                outs = s.unbound().outs();
                watch = new Watch(s);
                try { doing.begin(level, at, s); } catch (Throwable e) { line("ERROR", id(), e.toString()); }
                return true;
            }
            Mob it = watch.it;
            aim = it.getId();
            if (t % 5 == 0) try { doing.tick(level, at); } catch (Throwable ignored) {}
            if (t == 10) capture = "him " + doing.id();
            watch.tick(p, t > 15 && Math.min(p.distanceTo(it), mara.distanceTo(it)) > 10);
            if (t < 130 && !it.isRemoved() && SylarDuel.running()) return true;
            tried++;
            SylarEntity s = SylarDuel.sylar();
            List<String> wrong = new ArrayList<>();
            if (!SylarDuel.running() || it.isRemoved() || s != it) wrong.add("he is gone (" + it.getRemovalReason() + ")");
            if (it.isPassenger()) wrong.add("he rides");
            if (it.isLeashed()) wrong.add("he is led");
            if (it.isNoAi()) wrong.add("he is switched off");
            if (it.isNoGravity()) wrong.add("he has no weight");
            for (String seen : watch.seen) if (seen.equals("other world") || seen.startsWith("size")) wrong.add(seen);
            if (watch.worst > PATIENCE) wrong.add("he stood still for " + watch.worst + " ticks");
            line(wrong.isEmpty() ? "ok" : "FAIL", id(), String.join("; ", wrong), watch.words(), "stepped out " + (s == null ? "?" : s.unbound().outs() - outs), "still " + watch.worst, watch.stands);
            if (!wrong.isEmpty()) { failed++; capture = "FAIL " + doing.id(); PreviewQuiet.report("PACK_TRAPS FAIL " + doing.id() + ": " + String.join("; ", wrong)); }
            it.removeAllEffects();
            clear(p, at);
            return false;
        }
    }

    // ------------------------------------------------------------------
    // What needs setting up by hand
    // ------------------------------------------------------------------

    private record Other(String id, Consumer<Object[]> begins) implements Doing {
        @Override public void begin(ServerLevel level, Vec3 at, Mob it) { begins.accept(new Object[]{level, at, it}); }
    }
    private static List<Trial> others() {
        List<Doing> all = new ArrayList<>();
        all.add(new Other("a ragdoll of him (Sable Player Ragdoll)", a -> {
            try {
                Object options = call(type("dev.leo.sableplayerragdoll.mob.api.MobRagdollLaunchOptions"), "defaults");
                line("NOTE", "ragdoll asked for", String.valueOf(call(type("dev.leo.sableplayerragdoll.mob.MobRagdollAssembly"), "requestLaunch", a[0], a[2], new Vec3(.5, .8, 0), Vec3.ZERO, options)));
            } catch (ReflectiveOperationException e) { line("ERROR", "ragdoll", e.toString()); }
        }));
        all.add(new Other("a minecart rolling into him", a -> cart((ServerLevel) a[0], (Vec3) a[1], EntityType.MINECART)));
        all.add(new Other("a boat drifting into him", a -> cart((ServerLevel) a[0], (Vec3) a[1], EntityType.BOAT)));
        all.add(new Other("AE2's spatial storage taking him away", a -> {
            try {
                ServerLevel from = (ServerLevel) a[0], to = from.getServer().getLevel(net.minecraft.resources.ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("ae2:spatial_storage")));
                BlockPos at = BlockPos.containing((Vec3) a[1]);
                Object helper = call(type("appeng.spatial.SpatialStorageHelper"), "getInstance");
                call(helper, "swapRegions", from, at.getX() - 3, at.getY() - 1, at.getZ() - 3, to, 100, 100, 100, 6, 6, 6);
            } catch (ReflectiveOperationException e) { line("ERROR", "spatial", e.toString()); }
        }));
        // (What Mekanism's teleporter and every mod's portal come down to. A teleporter needs its pair and its power first.)
        all.add(new Other("a mod's portal sending him to the Nether", a -> PackEffects.send((Entity) a[2], nether(a), new Vec3(0, 80, 0))));
        all.add(new Other("a mod's teleport sending him to the Nether", a -> PackEffects.teleport((Entity) a[2], nether(a), new Vec3(0, 80, 0))));
        List<Trial> out = new ArrayList<>();
        for (Doing d : all) if (wanted(d.id())) out.add(new Done(d));
        return out;
    }
    private static ServerLevel nether(Object[] a) { return ((ServerLevel) a[0]).getServer().getLevel(Level.NETHER); }
    private static void cart(ServerLevel level, Vec3 at, EntityType<?> type) {
        Entity cart = type.create(level);
        cart.moveTo(at.x + 1.6, at.y, at.z, 0, 0);
        cart.setDeltaMovement(-.6, 0, 0);
        level.addFreshEntity(cart);
    }

    /**
     * A second player, no {@link FakePlayer}: Apotheosis looks a fake player's world tier up by its id in the player list, finds
     * the same fake player there and never comes back.
     */
    private static ServerPlayer standIn(ServerPlayer you, String name, Vec3 at) {
        MinecraftServer server = you.getServer();
        ServerPlayer friend = new ServerPlayer(server, you.serverLevel(), new GameProfile(UUID.randomUUID(), name), net.minecraft.server.level.ClientInformation.createDefault());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        try {
            Field channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        new net.minecraft.server.network.ServerGamePacketListenerImpl(server, connection, friend, net.minecraft.server.network.CommonListenerCookie.createInitial(friend.getGameProfile(), false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {}
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener listener) {}
            @Override public void tick() {}
        };
        friend.moveTo(at.x, at.y, at.z, 180, 0);
        friend.setGameMode(GameType.SURVIVAL);
        PlayerList list = server.getPlayerList();
        SylarPackTraps.<List<ServerPlayer>>field(list, "players").add(friend);
        SylarPackTraps.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(friend.getUUID(), friend);
        you.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(friend)));
        you.serverLevel().addNewPlayer(friend);
        return friend;
    }
    @SuppressWarnings("unchecked") private static <T> T field(PlayerList list, String name) {
        try { Field f = PlayerList.class.getDeclaredField(name); f.setAccessible(true); return (T) f.get(list); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
}
