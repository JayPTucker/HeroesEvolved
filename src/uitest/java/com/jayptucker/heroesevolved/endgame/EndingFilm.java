package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.client.hole.UndoneFilm;
import com.jayptucker.heroesevolved.combat.BossLives;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.FilmRoll;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Sylar's end from the blow that brings him down to the last of his strength, filmed in the real game (endgame/UndoneGeometry,
 * then endgame/LastCutGeometry), on the film's own clock as {@link ArrivalFilm} is. Beats are named on the opening's own
 * clock, {@code u}: 0 is where it begins, UndoneGeometry.LEAD (1664) where the last cut's begins.
 *
 * <p>Run: {@code ./gradlew runClient --init-script tools/ending-film.init.gradle}. {@code -Pat=64,110,330} takes only those moments
 * (named by {@code u}), {@code -Pfrom=0 -Pto=900} every frame between, {@code -Pfps=30}. {@code -Pfriends=3} is how many others there are
 * (stand-ins the server doesn't tick, as ReckoningPreview's are), {@code -Pcast=both|none}, {@code -Pdown=true} has everyone out of lives
 * instead of him beaten, and {@code -Pseen=friend} has one of the others be who can stop time; {@code -Pgone=before}, and they lose their
 * connection before it begins, {@code -Pgone=150} that far into it (endgame/Understudy plays the rest of their part). {@code -Pworn=trim|leather|<how the id of a suit begins>} puts
 * whoever stops time in something other than iron. {@code -Plive=true -Psound=true -Pwave=<file>} records its
 * sound, as {@link FilmRoll} says, and {@code -Pmusic=false} leaves the music out of it. The frames are in {@code build/ending-film/film/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class EndingFilm {
    private static final boolean DOWN = Boolean.getBoolean("heroes.preview.down"), GONE = !System.getProperty("heroes.preview.gone", "").isBlank(), SEEN = GONE || "friend".equals(System.getProperty("heroes.preview.seen")), COMPANY = !"none".equals(System.getProperty("heroes.preview.cast"));
    private static final float FROM = Float.parseFloat(System.getProperty("heroes.preview.from", "0")), TO = Float.parseFloat(System.getProperty("heroes.preview.to", "1000"));
    private static final TreeSet<Float> AT = new TreeSet<>();
    private static final ResourceLocation[] POWERS = {ModAbilities.PYROKINESIS_ID, ModAbilities.CRYOKINESIS_ID, ModAbilities.SUPERSPEED_ID, ModAbilities.FLIGHT_ID, ModAbilities.TELEKINESIS_ID};
    private static final StringBuilder MARKS = new StringBuilder();
    private static boolean started, seen, done, left;
    private static int startup, age, filmed;
    private static long looked;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("ending", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.ending")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            for (String at : System.getProperty("heroes.preview.at", "").split(",")) if (!at.isBlank()) AT.add(Float.parseFloat(at.trim()));
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(Integer.getInteger("heroes.preview.view", 12));
            mc.options.guiScale().set(0);
            mc.options.fov().set(70);
            mc.resizeDisplay();
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FilmRoll.LIVE ? 1D : 0D);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set("false".equals(System.getProperty("heroes.preview.music")) ? 0D : 1D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Ending-" + System.currentTimeMillis(),
                    new LevelSettings("Ending Film", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(Long.getLong("heroes.preview.seed", 73), false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || done) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        mc.getToasts().clear();
        if (age % 20 == 0) ClientScreenTintState.clear();
        if (age == 104) server(PrologueService::skip);
        if (age == 110) server(ArrivalFilm::stage);
        if (age == 160) server(p -> friends(p, Integer.getInteger("heroes.preview.friends", 3)));
        if (age == 170 && COMPANY) server(p -> PreviewQuiet.report("ENDING_CAST " + PeterHome.summon(p) + " " + ClaireHome.summon(p)));
        if (age == 190) server(p -> FilmRoll.level(p.getServer()));
        if (age == 192) server(EndingFilm::worn);
        if (age == 196) server(p -> dressed());
        if (age == 200 && !FilmRoll.LIVE) FilmRoll.clock();
        if (age == 215 && "before".equals(System.getProperty("heroes.preview.gone"))) server(p -> lost());
        if (age == 226) mc.gui.getChat().clearMessages(true);
        if (age == 230) server(EndingFilm::begin);
        if (!seen && age > 900) { PreviewQuiet.report("ENDING FAIL it never began"); PreviewQuiet.quit(); done = true; }
    }

    private static final List<ServerPlayer> FRIENDS = new ArrayList<>();

    /** {@code many} others beside them, who are in the fight and whom the server doesn't tick. */
    static void friends(ServerPlayer p, int many) {
        var e = EndBattle.current();
        if (!COMPANY) for (var c : e.level.getEntitiesOfClass(com.jayptucker.heroesevolved.story.companion.CompanionEntity.class, p.getBoundingBox().inflate(160))) c.discard();
        for (int i = 0; i < many; i++) {
            boolean time = SEEN && i == 0;
            ServerPlayer q = ReckoningPreview.friend(p, SpentPreview.NAMES[i], time ? ModAbilities.TIME_MANIPULATION_ID : POWERS[i]);
            q.moveTo(p.getX() + 2 + 1.5 * i, p.getY(), p.getZ() - 1, 0, 0);
            q.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SpentPreview.WORN[i][0]));
            q.setItemSlot(EquipmentSlot.LEGS, new ItemStack(SpentPreview.WORN[i][1]));
            if (time) {
                q.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY, q.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.TIME_MANIPULATION_ID));
                q.getInventory().setItem(0, new ItemStack(ModItems.HIRO_SWORD.get()));
                p.getInventory().setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
                p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
            }
            PlayerProgressionService.setPowerLevel(q, 20);
            e.join(q);
            FRIENDS.add(q);
        }
    }

    /** What whoever stops time has on, for the fire to burn holes in (client/aged/SearedArmor): iron, or one of everything else armour can be drawn as. */
    private static void worn(ServerPlayer p) {
        String worn = System.getProperty("heroes.preview.worn", "iron");
        Item[] on = switch (worn) {
            case "trim" -> new Item[]{Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
            case "leather" -> new Item[]{Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
            case "iron" -> null;
            default -> net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().filter(i -> i instanceof net.minecraft.world.item.ArmorItem && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getPath().startsWith(worn)).toArray(Item[]::new);
        };
        if (on == null) return;
        for (Item item : on) {
            ItemStack stack = new ItemStack(item);
            if (worn.equals("trim")) {
                var access = p.registryAccess();
                stack.set(net.minecraft.core.component.DataComponents.TRIM, new net.minecraft.world.item.armortrim.ArmorTrim(access.registryOrThrow(Registries.TRIM_MATERIAL).getHolderOrThrow(net.minecraft.world.item.armortrim.TrimMaterials.GOLD),
                        access.registryOrThrow(Registries.TRIM_PATTERN).getHolderOrThrow(net.minecraft.world.item.armortrim.TrimPatterns.SILENCE)));
                stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            }
            if (worn.equals("leather")) stack.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(0x3C6FB4, true));
            EquipmentSlot slot = ((net.minecraft.world.item.ArmorItem) item).getEquipmentSlot();
            p.setItemSlot(slot, stack);
            // (And on one of the others, for the fire to have all of.)
            if (!FRIENDS.isEmpty()) FRIENDS.getFirst().setItemSlot(slot, stack.copy());
        }
        PreviewQuiet.report("ENDING_WORN " + worn + ": " + on.length);
    }

    static void dressed() { FRIENDS.forEach(EndingFilm::dressed); }

    /** What they wear and hold, shown to this game: it wasn't told of them yet as they were given it, and they never tick to say it again. */
    private static void dressed(ServerPlayer q) {
        List<com.mojang.datafixers.util.Pair<EquipmentSlot, ItemStack>> on = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) on.add(com.mojang.datafixers.util.Pair.of(slot, q.getItemBySlot(slot).copy()));
        q.serverLevel().getChunkSource().broadcast(q, new net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket(q.getId(), on));
    }

    /** The one with Space-Time loses their connection. */
    private static void lost() {
        ServerPlayer q = FRIENDS.removeFirst();
        q.disconnect();
        net.neoforged.neoforge.event.EventHooks.firePlayerLoggedOut(q);
        q.serverLevel().removePlayerImmediately(q, net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_WITH_PLAYER);
        PreviewQuiet.report("ENDING_LOST " + q.getGameProfile().getName() + " is gone");
    }

    /** He is down to the last of his strength; or they are all out of lives. */
    private static void begin(ServerPlayer p) {
        var e = EndBattle.current();
        if (DOWN) {
            List<ServerPlayer> all = new ArrayList<>(FRIENDS);
            all.add(p);
            for (ServerPlayer q : all) { BossLives.set(q, BossLives.Fight.FINALE, BossLives.MAX); Spent.fall(q); }
        }
        PreviewQuiet.report("ENDING_BEGINS " + (DOWN ? "everyone is down" : EndBattle.operatorStart(p, 8)));
    }

    /** The film goes on a frame once the picture below is taken. */
    @SubscribeEvent
    public static void on(RenderFrameEvent.Post event) { if (!done && Boolean.getBoolean("heroes.preview.ending")) FilmRoll.frame(); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void frame(RenderFrameEvent.Post event) {
        if (!started || done || !Boolean.getBoolean("heroes.preview.ending")) return;
        var mc = Minecraft.getInstance();
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
        var cut = LastCutClient.cut();
        if (cut == null) return;
        float u = LastCutClient.t(partial) + UndoneGeometry.LEAD;
        if (!seen) {
            seen = true;
            PreviewQuiet.check("ENDING_UNDONE", UndoneFilm.on(), "it begins with how it would have ended");
        }
        if (GONE && !FRIENDS.isEmpty() && !"before".equals(System.getProperty("heroes.preview.gone")) && u >= Float.parseFloat(System.getProperty("heroes.preview.gone")) && !left) { left = true; server(p -> lost()); }
        if (FilmRoll.LIVE) {
            // (Often: at the game's own speed the film can fall behind its sound, and is put right from these.)
            if (u >= FROM && u >= marked + 8) { marked = u; mark(u); }
            if (System.nanoTime() - looked > 500_000_000L && u >= FROM) { looked = System.nanoTime(); FilmRoll.shoot(mc, String.format(Locale.ROOT, "live-%04d.jpg", Math.round(u)), "live.png"); }
        } else if (!AT.isEmpty()) {
            if (u >= AT.first()) { float at = AT.pollFirst(); while (!AT.isEmpty() && u >= AT.first()) AT.pollFirst(); FilmRoll.shoot(mc, String.format(Locale.ROOT, "u%06.1f.jpg", at), "still.png"); }
            if (AT.isEmpty()) end(mc, u);
            return;
        } else if (u >= FROM && u <= TO) {
            if (filmed == 0) mark(u);
            FilmRoll.shoot(mc, String.format(Locale.ROOT, "%05d.jpg", ++filmed), String.format(Locale.ROOT, "%05d.png", filmed));
        }
        if (u > TO) end(mc, u);
    }

    private static float marked = -1000;

    /** How far into the film, at which frame, and how much sound there was by then. */
    private static void mark(float u) { MARKS.append(String.format(Locale.ROOT, "%.3f\t%d\t%d%n", u, filmed + 1, FilmRoll.heard())); }

    private static void end(Minecraft mc, float u) {
        done = true;
        mark(u);
        FilmRoll.written();
        try { Files.createDirectories(FilmRoll.folder()); Files.writeString(FilmRoll.folder().resolve("marks.txt"), MARKS); }
        catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        // (The run's own audit wants a photograph.)
        try (var shot = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var still = mc.gameDirectory.toPath().resolve("screenshots").resolve("last.png");
            Files.createDirectories(still.getParent());
            shot.writeToFile(still);
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        net.minecraft.Util.timeSource = System::nanoTime;
        PreviewQuiet.quit();
    }
}
