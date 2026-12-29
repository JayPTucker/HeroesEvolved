package com.jayptucker.heroesevolved.journal;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.ObjectivesPayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.reborn.Deed;
import com.jayptucker.heroesevolved.reborn.Reborn;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The Journal's Objectives (Trello #295): a short list of things worth doing, in the order a new player meets them,
 * each with a reward claimed from the Journal. Players had missed the Journal, so the Objectives come to them: a toast
 * when one is done, a tracker on screen with the next one, and a badge on the Journal tab while a reward waits.
 * <ul>
 *     <li><b>One question, one place.</b> Every objective asks a question the game already answers (an advancement, the
 *     Power Level, the chosen class, Super casts, a team, Records found, the Last Signal, Sylar's wins); the few with no
 *     such question ({@link #COMBO}, {@link #VILLAGE}) are reported by their own system through {@link #complete}.</li>
 *     <li><b>Done stays done.</b> Completion is kept in {@link Progress} (copied on death and never wiped by the Asylum's
 *     return), so losing a power never takes an objective back.</li>
 *     <li><b>Rewards are paid once</b>, by {@link #claim}, whether the Journal's button or FTB Quests' command reward
 *     ({@code compat/ftbquests}) asks first. Each completion also grants its criterion of the hidden advancement
 *     {@link #ADVANCEMENT}, which is all the FTB Quests chapter reads.</li>
 * </ul>
 * <p>
 * Each belongs to a world. Those of the old world's story and fights are kept for whoever crossed into the new one, but not
 * followed, and never shown to someone who only ever lived there; Volume Two's ({@link Part#REBORN}) are only for those who
 * crossed, each from when the story gets near it ({@code reborn/Deed}). {@link #listed} is the one question.
 * <p>
 * Text: {@code objective.heroesevolved.<id>} and {@code .hint}; parts {@code objective.heroesevolved.part.<part>}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Objectives {
    /** The hidden advancement with one criterion per objective, named by its id (FTB Quests' tasks read it). */
    public static final ResourceLocation ADVANCEMENT = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "objectives");
    /** Objectives reported by their own systems. */
    public static final String COMBO = "combo", VILLAGE = "village", WAY_BACK = "way_back", CLAIRE = "claire";
    /** The one power the old world wakes, and the one the new world does. */
    public static final String AWAKEN = "awaken", WAKE = "reborn_wake", LAST_DAY = "last_day";
    /** How often the server asks the questions, in ticks. */
    static final int EVERY = 40;
    /** {@code tracked} values: follow the next open objective, or hide the tracker. */
    public static final String AUTO = "", HIDDEN = "-";

    public enum Part { STORY, REBORN, TRUTH, GROWTH, WORLD, FIGHTS;
        /** Volume Two's story: only for whoever crossed, and each once the story has got to it. */
        public boolean volumeTwo() { return this == REBORN || this == TRUTH; }
        public String key() { return "objective.heroesevolved.part." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** An item reward: an item id (any mod's) and a count. */
    public record Reward(String item, int count) {
        /** It as it is shown. */
        public ItemStack stack() {
            if (item.equals(TOWN_MAP)) return com.jayptucker.heroesevolved.reborn.TownMap.blank();
            var id = ResourceLocation.tryParse(item);
            var type = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
            return type == Items.AIR ? ItemStack.EMPTY : new ItemStack(type, count);
        }
        /** It as it is paid to {@code player}. */
        ItemStack paid(ServerPlayer player) { return item.equals(TOWN_MAP) ? com.jayptucker.heroesevolved.reborn.TownMap.of(player) : stack(); }
    }

    /** The reward that is a map of the first town: drawn when it is paid. */
    public static final String TOWN_MAP = "heroesevolved:town_map";

    /** One objective: its part, the item it shows, its rewards and experience, and its question (null: reported). */
    public record Objective(String id, Part part, String icon, List<Reward> rewards, int xp, Predicate<ServerPlayer> check) {
        public Component title() { return Component.translatable("objective.heroesevolved." + id); }
        public Component hint() { return Component.translatable("objective.heroesevolved." + id + ".hint"); }
        /** The same, for whoever holds {@code power}: the new world's gifts climb past 20, and their one combo is done another way. */
        public Component hint(@org.jetbrains.annotations.Nullable ResourceLocation power) {
            return NEW_GIFTS.contains(id) && com.jayptucker.heroesevolved.newpower.NewPowers.is(power)
                    ? Component.translatable("objective.heroesevolved." + id + ".hint.new_gift") : hint();
        }
        public ItemStack iconStack() { return new Reward(icon, 1).stack(); }
    }

    /** The ones whose hint reads differently to whoever has one of the new world's powers ({@code .hint.new_gift}). */
    static final java.util.Set<String> NEW_GIFTS = java.util.Set.of(COMBO, "level_20");

    private static Reward r(String item, int count) { return new Reward(item.contains(":") ? item : "minecraft:" + item, count); }

    /** One of Volume Two's, which the story reports and remembers. */
    private static Objective told(Deed deed, String icon, int xp, Reward... rewards) {
        return new Objective(deed.objective, deed.from.chapter() == 2 ? Part.TRUTH : Part.REBORN, icon, List.of(rewards), xp, p -> Reborn.did(p, deed));
    }

    /** Every objective, in the order the tracker follows them. Keep ids: saves, the advancement and FTB Quests use them. */
    public static final List<Objective> ALL = List.of(
            // The story's first hours.
            new Objective(LAST_DAY, Part.STORY, "minecraft:clock", List.of(r("golden_apple", 1), r("cooked_beef", 8)), 30,
                    p -> woke(p) && com.jayptucker.heroesevolved.data.LifelongFlags.has(p, com.jayptucker.heroesevolved.story.prologue.PrologueService.SLEPT)),
            new Objective("wake_up", Part.STORY, "minecraft:ice", List.of(r("bread", 8), r("torch", 16)), 20,
                    p -> advanced(p, "wake_up")),
            new Objective("surface", Part.STORY, "minecraft:ladder", List.of(r("iron_pickaxe", 1), r("compass", 1)), 30,
                    p -> advanced(p, "what_happened")),
            new Objective("records", Part.STORY, "minecraft:writable_book", List.of(r("spyglass", 1), r("gold_ingot", 8)), 60,
                    p -> com.jayptucker.heroesevolved.progression.StoryDiscoveries.recovered(p).size() >= 5),
            new Objective("signal", Part.STORY, "minecraft:lightning_rod", List.of(r("diamond", 3), r("golden_carrot", 12)), 120,
                    p -> com.jayptucker.heroesevolved.story.LastSignalService.phase(p) == com.jayptucker.heroesevolved.story.LastSignalService.Phase.COMPLETE),
            // Volume Two, for those who crossed (reborn/Deed): in the order the story meets them.
            told(Deed.TOWN, "minecraft:white_glazed_terracotta", 20, r("bread", 12), r("torch", 16), r("white_bed", 1)),
            told(Deed.TOGETHER, "minecraft:ender_eye", 40, r("ender_pearl", 4)),
            told(Deed.TOUR, "minecraft:cake", 30, r("cooked_beef", 12), r("heroesevolved:town_map", 1)),
            new Objective(WAKE, Part.REBORN, "minecraft:glow_berries", List.of(r("golden_apple", 1)), 60,
                    p -> newPower(p)),
            told(Deed.NIGHT, "minecraft:lantern", 80, r("iron_ingot", 16)),
            told(Deed.LIGHT, "minecraft:glowstone_dust", 60, r("experience_bottle", 24)),
            told(Deed.CALL, "minecraft:goat_horn", 20, r("water_bucket", 1)),
            told(Deed.NAME, "minecraft:name_tag", 60, r("cake", 1)),
            told(Deed.NAVIGATOR, "minecraft:recovery_compass", 200, r("diamond", 5)),
            told(Deed.GLASS, "minecraft:ice", 120, r("emerald", 24)),
            told(Deed.YARD, "minecraft:sunflower", 150, r("golden_apple", 4)),
            told(Deed.CASE, "minecraft:written_book", 60, r("spyglass", 1)),
            told(Deed.REACH, "minecraft:iron_door", 200, r("heroesevolved:aerolite_ingot", 6)),
            // Chapter Two.
            told(Deed.CRASH, "minecraft:campfire", 200, r("ender_pearl", 8), r("golden_apple", 2)),
            told(Deed.BELL, "minecraft:string", 120, r("emerald", 16), r("cake", 1)),
            told(Deed.SUPPER, "minecraft:mushroom_stew", 80, r("cooked_beef", 12), r("candle", 4)),
            told(Deed.BELOW, "minecraft:ladder", 150, r("clock", 1), r("golden_apple", 2)),
            told(Deed.SIX, "minecraft:bell", 200, r("golden_apple", 3), r("emerald", 24)),
            told(Deed.KEEPER, "minecraft:sea_lantern", 240, r("diamond", 5), r("golden_apple", 2)),
            told(Deed.COUNTED, "minecraft:paper", 120, r("emerald", 18), r("cake", 1)),
            told(Deed.LAMP, "heroesevolved:red_signal_lamp", 240, r("diamond", 5), r("golden_apple", 2)),
            told(Deed.KITE, "minecraft:string", 240, r("diamond", 5), r("golden_apple", 2)),
            told(Deed.HELD, "minecraft:candle", 400, r("diamond", 8), r("golden_apple", 4)),
            told(Deed.SUPPED, "minecraft:bread", 100, r("cooked_beef", 16), r("lantern", 2)),
            // Growing into the gift.
            new Objective(AWAKEN, Part.GROWTH, "heroesevolved:activating_evolution", List.of(r("golden_apple", 1), r("cooked_beef", 12)), 40,
                    Objectives::awake),
            new Objective("class", Part.GROWTH, "minecraft:iron_sword", List.of(r("iron_ingot", 8)), 30,
                    p -> com.jayptucker.heroesevolved.combat.SuperMeter.chosen(p).isPresent()),
            new Objective("skill", Part.GROWTH, "minecraft:experience_bottle", List.of(r("experience_bottle", 16)), 30,
                    Objectives::learnedSkill),
            new Objective("level_5", Part.GROWTH, "minecraft:amethyst_shard", List.of(r("diamond", 2), r("heroesevolved:helixite_shard", 2)), 80,
                    p -> level(p) >= 5),
            new Objective("level_10", Part.GROWTH, "minecraft:diamond", List.of(r("diamond", 4), r("heroesevolved:helixite_shard", 4)), 150,
                    p -> level(p) >= 10),
            new Objective("level_15", Part.GROWTH, "minecraft:nether_star", List.of(r("netherite_scrap", 2), r("golden_apple", 2)), 250,
                    p -> level(p) >= 15),
            new Objective("super", Part.GROWTH, "minecraft:blaze_powder", List.of(r("totem_of_undying", 1)), 150,
                    p -> com.jayptucker.heroesevolved.combat.SuperMeter.casts(p) > 0),
            new Objective("level_20", Part.GROWTH, "minecraft:netherite_ingot", List.of(r("netherite_ingot", 1)), 400,
                    p -> level(p) >= 20),
            // Out in the world, with other people.
            new Objective("team", Part.WORLD, "minecraft:white_banner", List.of(r("golden_carrot", 8), r("ender_pearl", 4)), 30,
                    p -> com.jayptucker.heroesevolved.team.HeroTeams.teamOf(p.getServer(), p.getUUID()) != null),
            new Objective(COMBO, Part.WORLD, "minecraft:firework_rocket", List.of(r("experience_bottle", 16), r("golden_apple", 1)), 80, null),
            new Objective(VILLAGE, Part.WORLD, "minecraft:bell", List.of(r("emerald", 12), r("cake", 1)), 80, null),
            // The great fights.
            new Objective("sylar", Part.FIGHTS, "heroesevolved:sylars_watch", List.of(r("netherite_scrap", 2), r("enchanted_golden_apple", 1)), 300,
                    p -> com.jayptucker.heroesevolved.story.sylar.SylarData.get(p.getServer()).wins(p.getUUID()) > 0),
            // The way back: everyone who beat Sylar there. A trip reports it as it lands home (time/wayback/WayBack.home); asked
            // too, for one who was there and logged out before the end.
            new Objective(WAY_BACK, Part.FIGHTS, "heroesevolved:hiro_sword", List.of(r("netherite_scrap", 2), r("golden_apple", 2)), 300,
                    p -> com.jayptucker.heroesevolved.time.wayback.WayBackData.get(p.getServer()).won()
                            && com.jayptucker.heroesevolved.story.companion.PeterData.get(p.getServer()).savers().contains(p.getUUID())),
            new Objective("wither", Part.FIGHTS, "minecraft:wither_skeleton_skull", List.of(r("enchanted_golden_apple", 1), r("netherite_ingot", 1)), 400,
                    p -> advanced(p, "wither_contained")),
            // Claire freed from the Wither's cage: everyone in the fight that freed her (story/claire/ClaireStory.free also reports it at once).
            new Objective(CLAIRE, Part.FIGHTS, "minecraft:golden_apple", List.of(r("enchanted_golden_apple", 1), r("totem_of_undying", 1)), 400,
                    p -> com.jayptucker.heroesevolved.story.claire.ClaireData.get(p.getServer()).savers().contains(p.getUUID())),
            new Objective("seal", Part.FIGHTS, "minecraft:dragon_egg", List.of(r("netherite_ingot", 1), r("totem_of_undying", 1)), 500,
                    p -> advanced(p, "false_victory")),
            new Objective("inheritance", Part.FIGHTS, "minecraft:end_crystal", List.of(r("netherite_ingot", 2), r("enchanted_golden_apple", 2)), 800,
                    p -> advanced(p, "inheritance")));
    // The flare's objective ("flare": live to see it arrive) waits for 2.0's new world, where the flare now is.

    private Objectives() {}

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    private static boolean advanced(ServerPlayer player, String path) {
        var holder = player.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** Out of their pod in the bunker, whether or not they lived the Last Day before it. */
    private static boolean woke(ServerPlayer player) { return player.getData(ModDataAttachments.BUNKER_AWOKEN); }

    private static java.util.Optional<java.util.Map.Entry<ResourceLocation, com.jayptucker.heroesevolved.ability.data.AbilityProgress>> power(ServerPlayer player) {
        return com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(player).assignedPower();
    }

    private static boolean awake(ServerPlayer player) { return power(player).filter(e -> e.getValue().isUnlocked()).isPresent(); }

    private static int level(ServerPlayer player) {
        return awake(player) ? com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(player) : 0;
    }

    /** A node of the tree learned by choice: not a class, not one every holder has. */
    private static boolean learnedSkill(ServerPlayer player) {
        var power = power(player).filter(e -> e.getValue().isUnlocked());
        if (power.isEmpty()) return false;
        String path = power.get().getKey().getPath();
        var build = com.jayptucker.heroesevolved.skills.SkillTreeService.build(player, power.get().getKey());
        return build.learned().stream().anyMatch(id -> com.jayptucker.heroesevolved.skills.SkillCatalog.find(path, id)
                .filter(n -> !n.style() && !n.innate()).isPresent());
    }

    /** One of the new world's powers, awake. */
    private static boolean newPower(ServerPlayer player) {
        return power(player).filter(e -> e.getValue().isUnlocked() && com.jayptucker.heroesevolved.newpower.NewPowers.is(e.getKey())).isPresent();
    }

    /**
     * Whether {@code o} is one of {@code player}'s: shown in their Journal, and followed by the tracker while it is open.
     * What they have done is always theirs. (A state of 3 in the packet: neither open nor done, because it isn't.)
     */
    public static boolean listed(ServerPlayer player, Objective o) {
        if (progress(player).done().contains(o.id())) return true;
        boolean crossed = NewWorld.crossed(player);
        if (o.part().volumeTwo()) {
            // (Not while the story keeps it asleep: nothing they do would wake it.)
            if (o.id().equals(WAKE) && com.jayptucker.heroesevolved.reborn.Holding.holds(player, com.jayptucker.heroesevolved.events.AwakeningService.dormantPower(player))) return false;
            Deed deed = Deed.doing(o.id());
            return crossed && (deed == null || Reborn.listed(player, deed));
        }
        // (Nobody who woke in the bunker without it can go back and live it.)
        if (o.id().equals(LAST_DAY) && woke(player)) return false;
        if (!crossed) return !past(player.server, o.id());
        // (Most of the new world's powers have no combo with anybody: only whoever has one is sent to it.)
        if (o.id().equals(COMBO)) return com.jayptucker.heroesevolved.combat.PowerCombos.any(player);
        return !(o.part() == Part.STORY || o.part() == Part.FIGHTS || o.id().equals(VILLAGE) || o.id().equals(AWAKEN));
    }

    /** Whether this world has done the one called {@code id} for good: whoever wasn't there for it can't do it any more, and isn't sent to. */
    private static boolean past(net.minecraft.server.MinecraftServer server, String id) {
        return switch (id) {
            case WAY_BACK -> com.jayptucker.heroesevolved.time.wayback.WayBackData.get(server).won();
            case CLAIRE -> com.jayptucker.heroesevolved.story.claire.ClaireData.get(server).freed();
            // (With the hole open there is no End left to fight in.)
            case "seal", "inheritance" -> com.jayptucker.heroesevolved.endgame.hole.BlackHole.open(server);
            default -> false;
        };
    }

    public static Objective find(String id) {
        for (Objective o : ALL) if (o.id().equals(id)) return o;
        return null;
    }

    // ------------------------------------------------------------------
    // Progress
    // ------------------------------------------------------------------

    public static Progress progress(ServerPlayer player) { return player.getData(ModDataAttachments.OBJECTIVES); }

    private static void save(ServerPlayer player, Progress progress) { player.setData(ModDataAttachments.OBJECTIVES, progress); }

    /** Asks every open question; whatever is newly true is done, with one toast (or one for several at once). */
    public static List<String> check(ServerPlayer player) {
        Progress progress = progress(player);
        List<String> now = new ArrayList<>();
        for (Objective o : ALL) {
            if (o.check() == null || progress.done().contains(o.id())) continue;
            boolean true_;
            try { true_ = o.check().test(player); }
            catch (RuntimeException e) { HeroesEvolved.LOGGER.debug("Objective {} could not be checked", o.id(), e); true_ = false; }
            if (true_) now.add(o.id());
        }
        if (!now.isEmpty()) mark(player, now);
        return now;
    }

    /** Reports an objective done by its own system (a combo landed, a village thanked you). */
    public static boolean complete(ServerPlayer player, String id) {
        if (find(id) == null || progress(player).done().contains(id)) return false;
        mark(player, List.of(id));
        return true;
    }

    /** Marks every open one of {@code ids} done at once (one toast for them all); how many were open. */
    public static int complete(ServerPlayer player, List<String> ids) {
        Set<String> done = progress(player).done();
        List<String> open = ids.stream().filter(id -> find(id) != null && !done.contains(id)).distinct().toList();
        if (!open.isEmpty()) mark(player, open);
        return open.size();
    }

    private static void mark(ServerPlayer player, List<String> ids) {
        Progress progress = progress(player);
        Set<String> done = new LinkedHashSet<>(progress.done());
        done.addAll(ids);
        save(player, new Progress(Set.copyOf(done), progress.claimed(), progress.tracked().equals(HIDDEN) || !ids.contains(progress.tracked())
                ? progress.tracked() : AUTO));
        var holder = player.server.getAdvancements().get(ADVANCEMENT);
        if (holder != null) for (String id : ids) player.getAdvancements().award(holder, id);
        sync(player, ids.size() == 1 ? ids.getFirst() : "*" + ids.size());
    }

    /** Pays an objective's reward once: items into the inventory (or at the feet), then experience. */
    public static Component claim(ServerPlayer player, String id) {
        Objective o = find(id);
        if (o == null) return Component.translatable("objective.heroesevolved.unknown", id).withStyle(ChatFormatting.RED);
        Progress progress = progress(player);
        if (!progress.done().contains(id)) return Component.translatable("objective.heroesevolved.not_done", o.title()).withStyle(ChatFormatting.GRAY);
        if (progress.claimed().contains(id)) return Component.translatable("objective.heroesevolved.already", o.title()).withStyle(ChatFormatting.GRAY);
        Set<String> claimed = new LinkedHashSet<>(progress.claimed());
        claimed.add(id);
        save(player, new Progress(progress.done(), Set.copyOf(claimed), progress.tracked()));
        for (Reward reward : o.rewards()) {
            ItemStack stack = reward.paid(player);
            if (stack.isEmpty()) continue;
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
        if (o.xp() > 0) player.giveExperiencePoints(o.xp());
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, .6F, 1.3F);
        sync(player, "");
        MutableComponent line = Component.translatable("objective.heroesevolved.claimed", o.title(), describe(o)).withStyle(ChatFormatting.GREEN);
        player.sendSystemMessage(line);
        return line;
    }

    /** "8 Bread, 16 Torch and 30 experience". */
    public static Component describe(Objective o) {
        MutableComponent out = Component.empty();
        boolean first = true;
        for (Reward reward : o.rewards()) {
            ItemStack stack = reward.stack();
            if (stack.isEmpty()) continue;
            if (!first) out.append(", ");
            out.append(reward.count() + " ").append(stack.getHoverName());
            first = false;
        }
        if (o.xp() > 0) out.append(first ? Component.empty() : Component.literal(", "))
                .append(Component.translatable("objective.heroesevolved.xp", o.xp()));
        return out;
    }

    /** Follows one objective on screen, the next open one ({@link #AUTO}), or none ({@link #HIDDEN}). */
    public static boolean track(ServerPlayer player, String id) {
        boolean ok = id.equals(AUTO) || id.equals(HIDDEN) || find(id) != null && !progress(player).done().contains(id);
        if (!ok) return false;
        Progress progress = progress(player);
        save(player, new Progress(progress.done(), progress.claimed(), id));
        sync(player, "");
        return true;
    }

    /** Forgets every objective (an admin's reset). */
    public static void reset(ServerPlayer player) {
        save(player, Progress.EMPTY);
        sync(player, "");
    }

    /** Sends the player their objectives; {@code toast} names what was just done ({@code *N} for several, "" for none). */
    public static void sync(ServerPlayer player, String toast) {
        Progress progress = progress(player);
        List<Integer> states = new ArrayList<>();
        for (Objective o : ALL) states.add(progress.claimed().contains(o.id()) ? 2 : progress.done().contains(o.id()) ? 1 : listed(player, o) ? 0 : 3);
        ObjectivesPayload.send(player, states, progress.tracked(), toast);
    }

    /** One line for the admin console and commands. */
    public static String describe(ServerPlayer player) {
        Progress progress = progress(player);
        long waiting = progress.done().stream().filter(id -> !progress.claimed().contains(id)).count();
        Objective next = next(player);
        long all = ALL.stream().filter(o -> listed(player, o)).count();
        return player.getGameProfile().getName() + ": " + progress.done().size() + " of " + all + " objectives done, "
                + waiting + " reward(s) waiting" + (next == null ? "." : "; next: " + next.title().getString() + ".");
    }

    /** The first of {@code player}'s objectives not yet done, in order. */
    public static Objective next(ServerPlayer player) {
        for (Objective o : ALL) if (!progress(player).done().contains(o.id()) && listed(player, o)) return o;
        return null;
    }

    // ------------------------------------------------------------------
    // Events
    // ------------------------------------------------------------------

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % EVERY == 7 && player.isAlive()) check(player);
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) { sync(player, ""); check(player); }
    }

    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player, "");
    }

    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player, "");
    }

    // ------------------------------------------------------------------
    // Saved data
    // ------------------------------------------------------------------

    /** What a player has done and claimed, and what their tracker follows. */
    public record Progress(Set<String> done, Set<String> claimed, String tracked) {
        public static final Progress EMPTY = new Progress(Set.of(), Set.of(), AUTO);
        public static final com.mojang.serialization.Codec<Progress> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
                com.mojang.serialization.Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf).optionalFieldOf("done", Set.of()).forGetter(Progress::done),
                com.mojang.serialization.Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf).optionalFieldOf("claimed", Set.of()).forGetter(Progress::claimed),
                com.mojang.serialization.Codec.STRING.optionalFieldOf("tracked", AUTO).forGetter(Progress::tracked)
        ).apply(i, Progress::new));
    }
}
