package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.BunkerBuilder;
import com.jayptucker.heroesevolved.story.bunker.BunkerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerDestroyItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * He watches (docs/sylar.md, "Watched"). Once his cell is open, Sylar shows himself to each listed player now and then,
 * days apart, and only when they are quiet (in the Overworld, not fighting, not in a scene, not asleep, not in the
 * bunker), one player at a time across the server. Each sighting is a moment, never a fight ({@link SylarSightings}):
 * catch him at it ({@code spotted}) and he folds away with a word; let it run its course and he has learned something
 * ({@code studied}). Either way the sighting counts, and a name on his list is owed: one is crossed out at the next
 * nightfall.
 *
 * <p>The sightings climb in three acts, each asking a higher Power Level ({@link #gate}): <b>Watched</b> (far off, in a
 * borrowed animal, a calling card), <b>Contact</b> (whispers, a friend's face, a haunting) and <b>Pressure</b> (a stopped
 * moment, a flyover, a held creeper). After {@code sylar.sightingsBeforeDuel} of them, at {@code sylar.duelPowerLevel},
 * a friend's face leads them out to open ground and he fights them there ({@link SylarDuel}). Beaten there, he stops
 * watching them and waits at the End; the End's finale remembers what he saw ({@link #headStart}).</p>
 *
 * <p>All of it is saved per player in {@link SylarData.Stalk}. Worlds saved before he stalked are moved on once
 * ({@link #migrate}).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SylarStalk {
    public static final long DAY = 24000;
    /** Ticks since a player last struck or was struck before he may come to them. */
    public static final int CALM_TICKS = 200;
    /** How far from where he was last seen a villager may have seen him go, and for how long they remember. */
    public static final double WITNESS_RANGE = 96, WITNESS_NEAR = 6;
    public static final long WITNESS_DAYS = 3;
    /** A sighting that couldn't find its moment tries again this much later. */
    public static final int RETRY = 1200;
    /** The End's head start: this much of his health for each time he was caught watching (up to five), and for a won duel. */
    public static final float SPOT_HEAD_START = .03F, DUEL_HEAD_START = .10F;

    /** The kinds of sighting and the act each belongs to (0: the walk out to the duel). */
    public enum Kind {
        WATCHER(1), ANIMAL(1), CARD(1), WHISPER(2), FRIEND(2), HAUNTING(2), STOPPED(3), FLYOVER(3), CREEPER(3), ULTIMATUM(3), FOLLOW(0);
        public final int act;
        Kind(int act) { this.act = act; }
        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** How a sighting ended. */
    public enum Outcome { SPOTTED, STUDIED, CARD, CANCELLED }

    private SylarStalk() {}

    // ------------------------------------------------------------------
    // The ladder's numbers, all from the config
    // ------------------------------------------------------------------

    public static int before() { return HeroesEvolvedConfig.COMMON.sylarSightingsBeforeDuel.get(); }

    /**
     * Which act the {@code n}th sighting (counting from 1) belongs to, with {@code before} sightings before the duel: the
     * first three eighths are act 1, up to six eighths act 2, the rest act 3; past {@code before}, 4 (the duel).
     */
    public static int act(int n, int before) {
        if (n > before) return 4;
        int one = Math.max(1, (int) Math.ceil(before * 3 / 8.0));
        int two = Math.max(Math.min(before, one + 1), (int) Math.ceil(before * 6 / 8.0));
        return n <= one ? 1 : n <= two ? 2 : 3;
    }

    /** The Power Level act {@code act} asks for (4: the duel): spread evenly from the notice level to the duel's. */
    public static int gate(int act) {
        int notice = HeroesEvolvedConfig.COMMON.sylarNoticePowerLevel.get();
        int duel = Math.max(notice, HeroesEvolvedConfig.COMMON.sylarDuelPowerLevel.get());
        if (act >= 4) return duel;
        return notice + (int) Math.round((duel - notice) * (act - 1) * 3 / 8.0);
    }

    /** Ticks until the next sighting: between the configured fewest and most days. */
    public static long gap(RandomSource random) {
        int min = HeroesEvolvedConfig.COMMON.sylarMinDaysBetweenSightings.get();
        int max = Math.max(min, HeroesEvolvedConfig.COMMON.sylarMaxDaysBetweenSightings.get());
        return min * DAY + (max > min ? Math.floorMod(random.nextLong(), (max - min) * DAY + 1) : 0);
    }

    static long now(MinecraftServer server) { return server.overworld().getGameTime(); }

    // ------------------------------------------------------------------
    // The clock
    // ------------------------------------------------------------------

    /** Every tick, from {@link SylarStory#tick}. */
    public static void tick(MinecraftServer server) {
        long now = now(server);
        SylarSightings.tick(server);
        SylarDuel.serverTick(server);
        SylarDrain.tick(server);
        if (now % 20 != 0) return;
        SylarMimicry.publish();
        SylarData data = SylarData.get(server);
        if (!SylarStory.enabled()) {
            if (SylarSightings.running()) SylarSightings.cancel(server);
            if (SylarUltimatum.running()) SylarUltimatum.cancel(server);
            if (SylarDuel.running()) SylarDuel.cancel(server, "story.heroesevolved.sylar.duel.off");
            SylarDrain.cancel(server);
            return;
        }
        migrate(server, data);
        SylarDrain.schedule(server, data);
        witnesses(server, data, now);
        if (data.stage() != SylarData.OUT || EndData.get(server).completed) return;
        if (SylarSightings.running() || SylarUltimatum.running() || SylarDuel.running() || SylarDrain.running() || CollectionArena.open()) return;
        for (ServerPlayer p : server.overworld().players()) {
            if (!data.listed().containsKey(p.getUUID())) continue;
            SylarData.Stalk s = data.stalk(p.getUUID());
            if (s.duelWon) continue;
            if (s.next < 0) { s.next = now + gap(p.getRandom()); data.changed(); continue; }
            if (now < s.next || !quiet(p)) continue;
            if (begin(p, false) != null) break;
        }
    }

    /**
     * Whether {@code player} is somewhere he would come to them: the Overworld, alive and playing, awake, out of the
     * bunker and Level 5, at the keys ({@code events/Afk}), in no scene or conversation, and nobody has struck or been struck by them for ten seconds.
     */
    public static boolean quiet(ServerPlayer player) {
        if (!SylarEntity.counts(player) || player.isSleeping() || player.level().dimension() != Level.OVERWORLD) return false;
        // Never to someone away from the keys (Trello #237).
        if (com.jayptucker.heroesevolved.events.Afk.away(player)) return false;
        if (player.tickCount - player.getLastHurtByMobTimestamp() < CALM_TICKS
                || player.tickCount - player.getLastHurtMobTimestamp() < CALM_TICKS) return false;
        if (com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(player) != null) return false;
        if (com.jayptucker.heroesevolved.telepathy.PossessionService.occupied(player)) return false;
        if (com.jayptucker.heroesevolved.story.prologue.PrologueService.isMember(player)) return false;
        BunkerData bunker = BunkerData.get(player.getServer());
        return !(bunker.built && BunkerBuilder.inside(bunker, player.blockPosition()));
    }

    /**
     * What comes next for {@code player}, started now: their next sighting, or the walk out to the duel. Unless
     * {@code forced} (an operator), it waits for the act's Power Level, and for the rematch day after a lost duel.
     * Returns what started, or null.
     */
    public static String begin(ServerPlayer player, boolean forced) {
        MinecraftServer server = player.getServer();
        SylarData data = SylarData.get(server);
        SylarData.Stalk s = data.stalk(player.getUUID());
        long now = now(server);
        int level = PlayerProgressionService.getPowerLevel(player);
        int before = before(), n = s.sightings + 1;
        if (SylarSightings.running() || SylarUltimatum.running() || SylarDuel.running() || SylarDrain.running()) return null;
        // He can't find someone wearing the Haitian's necklace: he looks again in half a day.
        if (!forced && com.jayptucker.heroesevolved.item.HaitianNecklaceItem.worn(player)) { s.next = now + DAY / 2; data.changed(); return null; }
        if (n > before) {
            if (s.duelWon && !forced) return null;
            if (!forced && (level < gate(4) || now < s.rematch)) { s.next = Math.max(now + DAY / 2, s.rematch); data.changed(); return null; }
            if (SylarSightings.start(player, Kind.FOLLOW)) return "follow";
            if (!forced) { s.next = now + RETRY; data.changed(); }
            return null;
        }
        int act = act(n, before);
        if (!forced && level < gate(act)) { s.next = now + DAY / 2; data.changed(); return null; }
        List<Kind> kinds = new ArrayList<>();
        for (Kind k : Kind.values()) if (k.act == act && SylarSightings.suits(player, k)) kinds.add(k);
        if (kinds.size() > 1) kinds.removeIf(k -> k.name().equals(s.lastKind));
        java.util.Collections.shuffle(kinds, new java.util.Random(player.getRandom().nextLong()));
        for (Kind kind : kinds) if (SylarSightings.start(player, kind)) return kind.key();
        if (!forced) { s.next = now + RETRY; data.changed(); }
        return null;
    }

    /** One sighting is over (from {@link SylarSightings}). {@code where}: where he stood, for the villagers who saw him go. */
    static void finished(ServerPlayer player, Kind kind, Outcome outcome, Vec3 where) {
        MinecraftServer server = player.getServer();
        if (server == null || kind == Kind.FOLLOW) return;
        SylarData data = SylarData.get(server);
        SylarData.Stalk s = data.stalk(player.getUUID());
        long now = now(server);
        if (outcome == Outcome.CANCELLED) { s.next = now + DAY / 4; data.changed(); return; }
        s.sightings++;
        s.lastAt = now;
        s.lastKind = kind.name();
        s.next = now + gap(player.getRandom());
        if (outcome == Outcome.SPOTTED) s.spotted++;
        if (outcome == Outcome.STUDIED) {
            s.studied++;
            ResourceLocation power = SylarMoves.power(player);
            if (power != null) s.page = power;
        }
        if (where != null) {
            s.lastSpot = BlockPos.containing(where);
            s.went = new String[] {"north", "east", "south", "west"}[player.getRandom().nextInt(4)];
            s.witnessed = false;
        }
        s.stats = stats(player);
        if (!data.giftsBack() && data.list().stream().anyMatch(e -> !e.crossed)) data.owed(data.owed() + 1);
        data.changed();
    }

    // ------------------------------------------------------------------
    // What he knows: your statistics, last time and now
    // ------------------------------------------------------------------

    /** The numbers his whispers compare: kills by kind, distance walked, deaths, time since rest. */
    static CompoundTag stats(ServerPlayer player) {
        CompoundTag t = new CompoundTag();
        var counter = player.getStats();
        t.putInt("walk", counter.getValue(Stats.CUSTOM.get(Stats.WALK_ONE_CM)) / 100);
        t.putInt("deaths", counter.getValue(Stats.CUSTOM.get(Stats.DEATHS)));
        t.putInt("rest", counter.getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_REST)));
        t.putInt("kills", counter.getValue(Stats.CUSTOM.get(Stats.MOB_KILLS)));
        CompoundTag killed = new CompoundTag();
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            int k = counter.getValue(Stats.ENTITY_KILLED.get(type));
            if (k > 0) killed.putInt(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString(), k);
        }
        t.put("killed", killed);
        return t;
    }

    // ------------------------------------------------------------------
    // Villagers who saw him go
    // ------------------------------------------------------------------

    /**
     * Within three days of a sighting and near where it happened, the first villager a player stands by tells them
     * about the man in the dark coat who was asking after them, and which way he went. Once per sighting.
     */
    static void witnesses(MinecraftServer server, SylarData data, long now) {
        ServerLevel overworld = server.overworld();
        for (ServerPlayer p : overworld.players()) {
            SylarData.Stalk s = data.stalkOrNull(p.getUUID());
            if (s == null || s.witnessed || s.lastSpot == null) continue;
            if (now - s.lastAt > WITNESS_DAYS * DAY) { s.witnessed = true; data.changed(); continue; }
            if (p.blockPosition().distSqr(s.lastSpot) > WITNESS_RANGE * WITNESS_RANGE) continue;
            Villager near = null;
            for (Villager v : overworld.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(WITNESS_NEAR),
                    v -> v.isAlive() && !v.isBaby() && !com.jayptucker.heroesevolved.gifted.GiftedMobs.isEvil(v)))
                if (near == null || v.distanceToSqr(p) < near.distanceToSqr(p)) near = v;
            if (near == null) continue;
            s.witnessed = true;
            data.changed();
            near.getLookControl().setLookAt(p, 30, 30);
            int line = p.getRandom().nextInt(3);
            com.jayptucker.heroesevolved.story.dialogue.Speech.say(p, near, near.getDisplayName(), 100,
                    Component.translatable("story.heroesevolved.sylar.witness." + line,
                            Component.translatable("story.heroesevolved.sylar.dir." + (s.went.isEmpty() ? "north" : s.went))), false);
        }
    }

    // ------------------------------------------------------------------
    // Worlds saved before he stalked
    // ------------------------------------------------------------------

    /**
     * Once, for a world saved when he still crossed a name out every night and took people to the Collection:
     * <ul>
     *     <li>still in his cell: nothing changes (he leaves it by the new rules);</li>
     *     <li>out of his cell (players listed, a visit perhaps on its way): his listed players are already deep in his
     *     notice, so they start at their third sighting, the next a day away;</li>
     *     <li>beaten in the Collection: his winners have stood him already (the duel counts as won, and he waits for
     *     them at the End), the people he emptied keep their gifts back, and, unless the End is already won, he is
     *     out again and watching whoever else is on his list.</li>
     * </ul>
     */
    public static void migrate(MinecraftServer server, SylarData data) {
        if (data.version() >= SylarData.VERSION) return;
        long now = now(server);
        int start = Math.min(3, before() - 1);
        if (data.stage() == SylarData.OUT) {
            for (UUID id : data.listed().keySet()) {
                SylarData.Stalk s = data.stalk(id);
                s.sightings = Math.max(s.sightings, start);
                s.next = now + DAY;
            }
            data.outAt(now);
        } else if (data.stage() == SylarData.BEATEN) {
            data.giftsBack(true);
            data.owed(0);
            for (UUID id : data.winners()) {
                SylarData.Stalk s = data.stalk(id);
                s.duelWon = true;
                s.sightings = Math.max(s.sightings, before());
            }
            for (UUID id : data.listed().keySet()) {
                SylarData.Stalk s = data.stalk(id);
                if (s.duelWon) continue;
                s.sightings = Math.max(s.sightings, start);
                s.next = now + DAY;
            }
            if (!EndData.get(server).completed) { data.stage(SylarData.OUT); data.outAt(now); }
        }
        data.version(SylarData.VERSION);
        HeroesEvolved.LOGGER.info("Sylar's story moved to the stalker (stage {}, {} players listed)", data.stage(), data.listed().size());
    }

    // ------------------------------------------------------------------
    // The End remembers
    // ------------------------------------------------------------------

    /**
     * How much of his health the party starts the End's finale with already taken: three percent for each time any of
     * them caught him watching (up to five), and ten more if any of them beat him on open ground. At most a quarter, so
     * the finale still opens well inside its first phase (above two thirds plus six percent). Read by
     * {@code endgame/EndBattle}.
     */
    public static float headStart(MinecraftServer server, List<ServerPlayer> fighters) {
        SylarData data = SylarData.get(server);
        int spotted = 0;
        boolean won = false;
        for (ServerPlayer p : fighters) {
            SylarData.Stalk s = data.stalkOrNull(p.getUUID());
            if (s == null) continue;
            spotted += s.spotted;
            won |= s.duelWon;
        }
        return Math.min(5, spotted) * SPOT_HEAD_START + (won ? DUEL_HEAD_START : 0);
    }

    /** The power he studied most lately among these fighters (his opening pattern at the End), or null. */
    public static ResourceLocation studiedPage(MinecraftServer server, List<ServerPlayer> fighters) {
        SylarData data = SylarData.get(server);
        ResourceLocation page = null;
        long latest = Long.MIN_VALUE;
        for (ServerPlayer p : fighters) {
            SylarData.Stalk s = data.stalkOrNull(p.getUUID());
            if (s != null && s.page != null && s.lastAt > latest) { page = s.page; latest = s.lastAt; }
        }
        return page;
    }

    /** The powers he emptied out of the list's people, in the order he took them (extra pages he reads at the End). */
    public static List<ResourceLocation> emptiedPages(MinecraftServer server) {
        List<ResourceLocation> out = new ArrayList<>();
        SylarData data = SylarData.get(server);
        if (data.giftsBack()) return out;
        data.list().stream().filter(e -> e.crossed).sorted(java.util.Comparator.comparingLong(e -> e.night)).forEach(e -> out.add(e.power));
        return out;
    }

    /**
     * The End's arrival line for {@code p}, from {@code him} (null: a voice): how often he watched them (and was caught),
     * or as before. Said before the fight, to their face: the dialogue box.
     */
    public static void arrival(ServerPlayer p, net.minecraft.world.entity.Entity him) {
        SylarData data = SylarData.get(p.getServer());
        SylarData.Stalk s = data.stalkOrNull(p.getUUID());
        if (s != null && s.sightings > 0) SylarVoice.tell(p, him, "endgame.heroesevolved.arrival.watched", s.sightings, s.spotted);
        else SylarVoice.tell(p, him, "endgame.heroesevolved.arrival." + (data.wins(p.getUUID()) > 0 ? "remembered" : "new"));
    }

    // ------------------------------------------------------------------
    // Hooks
    // ------------------------------------------------------------------

    /** The last tool a player wore out: he mends it and leaves it for them (a calling card). */
    @SubscribeEvent public static void broke(PlayerDestroyItemEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !SylarStory.enabled()) return;
        ItemStack broken = event.getOriginal();
        if (broken.isEmpty() || !broken.isDamageableItem()) return;
        SylarData data = SylarData.get(player.getServer());
        if (!data.listed().containsKey(player.getUUID())) return;
        ItemStack copy = broken.copyWithCount(1);
        copy.setDamageValue(0);
        data.stalk(player.getUUID()).tool = (CompoundTag) copy.save(player.registryAccess());
        data.changed();
    }

    /**
     * Waking up after handing him something in a friend's face: a note in their pocket, in a careful hand, thanking them
     * for it (Trello #241). The thing itself is gone for good.
     */
    @SubscribeEvent public static void woke(net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !SylarStory.enabled()) return;
        SylarData data = SylarData.get(player.getServer());
        SylarData.Stalk s = data.stalkOrNull(player.getUUID());
        if (s == null || s.gift == null) return;
        ItemStack note = thanks(s.gift, s.giftCount);
        s.gift = null;
        data.changed();
        if (!player.getInventory().add(note)) player.drop(note, false);
        SylarVoice.narrate(player, "story.heroesevolved.sylar.stalk.note.pocket");
    }

    /** His thank-you note for {@code count} of item {@code id}. */
    static ItemStack thanks(String id, int count) {
        ItemStack note = new ItemStack(net.minecraft.world.item.Items.PAPER);
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(id));
        Component what = count > 1 ? Component.literal(count + " ").append(item.getDescription()) : item.getDescription();
        note.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.translatable("item.heroesevolved.sylar_note")
                .withStyle(st -> st.withItalic(false).withColor(net.minecraft.ChatFormatting.GOLD)));
        note.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                Component.translatable("item.heroesevolved.sylar_note.0", what).withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC),
                Component.translatable("item.heroesevolved.sylar_note.1").withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC),
                Component.translatable("item.heroesevolved.sylar_note.2").withStyle(net.minecraft.ChatFormatting.DARK_RED))));
        return note;
    }

    /** A player coming into range of him in a borrowed shape sees the shape. */
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof SylarEntity sylar && sylar.wearing() != null && event.getEntity() instanceof ServerPlayer p)
            PacketDistributor.sendToPlayer(p, sylar.morphPayload(false));
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        SylarMimicry.forget(event.getEntity().getUUID());
    }

    // ------------------------------------------------------------------
    // Operators
    // ------------------------------------------------------------------

    /** Their next step now, whatever the day or their Power Level (admin and commands). */
    public static String next(ServerPlayer player) {
        if (!SylarStory.enabled()) return "Sylar is switched off (sylar.enabled = false); nothing moves on.";
        SylarData data = SylarData.get(player.getServer());
        if (data.stage() != SylarData.OUT) return "He isn't out of his cell yet.";
        if (SylarSightings.running()) return "A sighting is already under way (" + SylarSightings.describe() + ").";
        if (SylarDuel.running()) return "The duel is under way.";
        if (SylarDrain.running()) return "He is busy (" + SylarDrain.describe() + ").";
        data.list(player.getUUID(), player.getGameProfile().getName());
        String started = begin(player, true);
        return started == null ? "Nothing could start for " + player.getGameProfile().getName() + " here (no open ground or line of sight nearby?)."
                : "Started for " + player.getGameProfile().getName() + ": " + started + ".";
    }

    /**
     * A sighting of {@code kind} for {@code player} now, whatever its day, act or Power Level (operators and previews).
     * It counts like any other. Returns what happened.
     */
    public static String show(ServerPlayer player, Kind kind) {
        if (!SylarStory.enabled()) return "Sylar is switched off (sylar.enabled = false).";
        if (SylarSightings.running() || SylarUltimatum.running() || SylarDuel.running() || SylarDrain.running()) return "He is busy (" + running() + ").";
        if (player.level().dimension() != Level.OVERWORLD) return "He only walks the Overworld.";
        SylarData.get(player.getServer()).list(player.getUUID(), player.getGameProfile().getName());
        if (kind == Kind.FOLLOW) return duel(player);
        String name = player.getGameProfile().getName();
        return SylarSightings.start(player, kind) ? "Started " + kind.key() + " for " + name + "."
                : kind == Kind.ULTIMATUM ? "Couldn't start the Ultimatum for " + name + " (no village " + SylarUltimatum.NEAR + " to "
                        + SylarUltimatum.FAR + " blocks away, or no ground in sight there?)."
                : "Couldn't start " + kind.key() + " near " + name + " (no ground in sight there?).";
    }

    /** The duel now, whatever their sightings (admin). */
    public static String duel(ServerPlayer player) {
        if (!SylarStory.enabled()) return "Sylar is switched off (sylar.enabled = false).";
        if (SylarSightings.running() || SylarDuel.running() || SylarDrain.running()) return "He is busy (" + running() + ").";
        SylarData data = SylarData.get(player.getServer());
        if (data.stage() == SylarData.DORMANT || data.stage() == SylarData.AWAKE) SylarStory.out(player.getServer());
        data.list(player.getUUID(), player.getGameProfile().getName());
        return SylarDuel.begin(player, null) ? "The duel has started near " + player.getGameProfile().getName() + "."
                : "No open ground for the duel near " + player.getGameProfile().getName() + ".";
    }

    /** What is running right now, server-wide (one sighting, duel or drain at a time), for the admin console. */
    public static String running() {
        return SylarSightings.running() ? "sighting: " + SylarSightings.describe()
                : SylarUltimatum.running() ? "ultimatum: " + SylarUltimatum.describe()
                : SylarDuel.running() ? "duel: " + SylarDuel.describe()
                : SylarDrain.running() ? SylarDrain.describe() : "nothing running";
    }

    /** Calls off whatever is running (no harm done, nothing counts), for operators. Returns what it stopped. */
    public static String cancel(MinecraftServer server) {
        String was = running();
        SylarSightings.cancel(server);
        SylarUltimatum.cancel(server);
        SylarDuel.cancel(server, "story.heroesevolved.sylar.duel.cancelled");
        SylarDrain.cancel(server);
        return was;
    }

    /** One player's record, for the admin console and commands. */
    public static String status(ServerPlayer player) {
        SylarData data = SylarData.get(player.getServer());
        SylarData.Stalk s = data.stalkOrNull(player.getUUID());
        String name = player.getGameProfile().getName();
        if (!data.listed().containsKey(player.getUUID())) return name + " is not on his list (Power Level " + gate(1) + " puts them there).";
        if (s == null) return name + " is on his list; he hasn't shown himself yet.";
        long now = now(player.getServer());
        int before = before(), n = s.sightings + 1, act = act(n, before);
        String next = s.duelWon ? "he waits for them at the End" : s.next < 0 ? "not scheduled yet"
                : (act >= 4 ? "the duel" : "sighting " + n + " (act " + act + ", Power Level " + gate(act) + ")")
                + " in " + String.format(java.util.Locale.ROOT, "%.1f", Math.max(0, s.next - now) / (double) DAY) + " days";
        return name + ": seen " + s.sightings + " of " + before + " times (spotted him " + s.spotted + ", studied " + s.studied
                + (s.page == null ? "" : ", last page: " + s.page.getPath()) + "); duel " + (s.duelWon ? "won" : s.losses > 0 ? "lost " + s.losses + "x" : "not yet")
                + "; next: " + next + ".";
    }

    /** Forget one player's record: they start again from their first sighting. */
    public static void reset(ServerPlayer player) {
        SylarData.get(player.getServer()).forgetStalk(player.getUUID());
    }
}
