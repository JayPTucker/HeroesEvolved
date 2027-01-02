package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.town.Shops;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.network.MayorPayload;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Every village has a mayor (Trello #273): one of its own people, named, wearing a sash, chosen again if they die. When
 * a trouble ends with the village saved, a villager tells everyone who was there to see the mayor, and the mayor glows
 * until they've all come or {@link #WINDOW} (three days) has passed. Walk up to them (within {@link #REACH} blocks) and
 * the dialogue box opens: everyone there gets a word and a pick of small thanks, and whoever ended it picks from better
 * ones; turning it down is remembered as standing instead. The hero who saved the village a second time is shown their
 * statue ({@link Statues}) in the same talk, as the mayor unveils it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Mayors {
    /** The mayor carries this tag (MCA keeps tags when it swaps a villager's body). */
    public static final String TAG = HeroesEvolved.MOD_ID + "_mayor";
    /** How long thanks are owed: three days. */
    public static final int WINDOW = 3 * 24_000;
    /** How close to the mayor the talk opens. */
    public static final double REACH = 2;
    /** A walk-out's player must be this far off before the mayor will start again. */
    static final double AWAY = 4;
    /** How many thanks a mayor keeps at once (the oldest lapse). */
    static final int MOST = 4;
    /** A mayor missing (not dead) this long while their town is loaded has left, and another takes the sash. */
    static final long GONE = 24_000;
    /** The typing blip's pitch, in hundredths. */
    static final int VOICE = 92;
    /** Standing a refusal earns: the hero, and anyone else there. */
    public static final int REFUSED_HERO = 4, REFUSED = 2;
    /** What the surveyor's map can lead to: a relay station. */
    static final TagKey<Structure> MAPPED = TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "on_mayor_maps"));
    /** On the game-test server the mayors keep still (no one chosen, nobody glows or talks) unless a test asks. */
    public static boolean testing;

    private static final String[] FIRST = {"Ada", "Bram", "Cora", "Dell", "Edda", "Fenn", "Greta", "Hollis", "Ines", "Jory", "Kit",
            "Lorna", "Mace", "Nell", "Odo", "Petra", "Quill", "Rosa", "Silas", "Tamsin", "Ulric", "Vera", "Wynn", "Yara"};
    private static final String[] LAST = {"Ashdown", "Barrow", "Cobb", "Dunmore", "Elwood", "Fairley", "Garrow", "Hale", "Ivey",
            "Kettle", "Larkin", "Marsh", "Nettle", "Orme", "Penrose", "Quarry", "Rook", "Sorrel", "Thorne", "Underhill", "Vane", "Wick"};

    private Mayors() {}

    /** A village's mayor and what they owe. */
    public static final class Office {
        UUID mayor;
        String name;
        /**
         * How long their mayor has been missing while the town was looked after (ticks): counted only while it is loaded,
         * so a town unloaded for a day hasn't lost its mayor when it loads again. And the name of one who died, to mourn.
         */
        long missing;
        /** When the office was last looked after (game time, not saved: -1 counts nothing until the next look). */
        long lookedAt = -1;
        /** When a villager last sent people to them (not saved). */
        long heralded = -1000;
        String mourn;
        final List<Thanks> thanks = new ArrayList<>();

        public UUID mayor() { return mayor; }
        public String name() { return name; }
        public List<Thanks> thanks() { return List.copyOf(thanks); }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            if (mayor != null) t.putUUID("mayor", mayor);
            if (name != null) t.putString("name", name);
            t.putLong("missing_for", missing);
            if (mourn != null) t.putString("mourn", mourn);
            ListTag list = new ListTag();
            for (Thanks th : thanks) list.add(th.save());
            t.put("thanks", list);
            return t;
        }

        void load(CompoundTag t) {
            mayor = t.hasUUID("mayor") ? t.getUUID("mayor") : null;
            name = t.contains("name") ? t.getString("name") : null;
            // Older saves kept a time the mayor went missing ("missing"): their count starts again.
            missing = t.getLong("missing_for");
            mourn = t.contains("mourn") ? t.getString("mourn") : null;
            thanks.clear();
            for (Tag th : t.getList("thanks", Tag.TAG_COMPOUND)) thanks.add(Thanks.load((CompoundTag) th));
        }
    }

    /** Thanks owed for one trouble: who ended it, who was there, who has had their word, and whether a statue waits. */
    public static final class Thanks {
        final String what;
        final long until;
        final UUID hero;
        final String heroName;
        final Set<UUID> invited = new LinkedHashSet<>();
        final Set<UUID> done = new HashSet<>();
        boolean statue;

        Thanks(String what, long until, UUID hero, String heroName) {
            this.what = what; this.until = until; this.hero = hero; this.heroName = heroName;
        }

        public String what() { return what; }
        public long until() { return until; }
        public UUID hero() { return hero; }
        public Set<UUID> invited() { return Set.copyOf(invited); }
        public Set<UUID> done() { return Set.copyOf(done); }
        public boolean statue() { return statue; }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("what", what);
            t.putLong("until", until);
            if (hero != null) t.putUUID("hero", hero);
            if (heroName != null) t.putString("hero_name", heroName);
            ListTag invited = new ListTag(), done = new ListTag();
            for (UUID id : this.invited) invited.add(NbtUtils.createUUID(id));
            for (UUID id : this.done) done.add(NbtUtils.createUUID(id));
            t.put("invited", invited);
            t.put("done", done);
            t.putBoolean("statue", statue);
            return t;
        }

        static Thanks load(CompoundTag t) {
            Thanks th = new Thanks(t.getString("what"), t.getLong("until"), t.hasUUID("hero") ? t.getUUID("hero") : null,
                    t.contains("hero_name") ? t.getString("hero_name") : null);
            for (Tag id : t.getList("invited", Tag.TAG_INT_ARRAY)) th.invited.add(NbtUtils.loadUUID(id));
            for (Tag id : t.getList("done", Tag.TAG_INT_ARRAY)) th.done.add(NbtUtils.loadUUID(id));
            th.statue = t.getBoolean("statue");
            return th;
        }
    }

    /** A talk going on: whose, with which mayor, for which thanks. */
    private record Talking(ServerLevel level, VillageMemory.Village village, Thanks thanks, Villager mayor, ServerPlayer player,
                           Dialogue.Talk talk) {}
    private static final Map<UUID, Talking> TALKING = new HashMap<>();
    /** Players who walked out of a talk: the mayor waits until they step away before starting again. */
    private static final Set<UUID> AWAY_FIRST = new HashSet<>();

    // ------------------------------------------------------------------
    // The mayor
    // ------------------------------------------------------------------

    /** {@code v}'s mayor if they're here and alive, or null. */
    public static Villager mayor(ServerLevel level, VillageMemory.Village v) {
        Office o = v.office;
        if (o.mayor != null && level.getEntity(o.mayor) instanceof Villager m && m.isAlive()) return m;
        // MCA swaps a villager for a body with a new UUID but keeps its tags and its name. A sash on anyone else is an old
        // mayor's, from before the office passed on while they were away (in a part of town not loaded): it comes off.
        for (Villager m : Villages.members(level, v.bell))
            if (m.isAlive() && m.getTags().contains(TAG)) {
                if (o.name != null && !o.name.equals(m.getName().getString())) { unseat(m); continue; }
                o.mayor = m.getUUID();
                VillageMemory.get(level).setDirty();
                return m;
            }
        return null;
    }

    /** Whether {@code villager} wears the sash. */
    public static boolean isMayor(Villager villager) { return villager.getTags().contains(TAG); }

    /**
     * Chooses {@code v}'s mayor from its grown people: its most experienced trader (ties to the eldest), never a scene's
     * actor, someone held in stasis or a renegade. They keep their name if they have one, or are given one. Null if
     * nobody can be.
     */
    public static Villager appoint(ServerLevel level, VillageMemory.Village v) {
        Villager old = mayor(level, v);
        List<Villager> people = new ArrayList<>();
        for (Villager m : Villages.members(level, v.bell))
            if (m.isAlive() && !m.isBaby() && m != old && !Villagers.isActor(m) && !Villagers.inStasis(m)
                    && !(GiftedMobs.isGifted(m) && !GiftedMobs.isGood(m)) && fit(m))
                people.add(m);
        if (people.isEmpty()) return null;
        Villager pick = people.stream().max(Comparator
                .comparingInt((Villager m) -> working(m) ? 1 : 0)
                .thenComparingInt(m -> m.getVillagerData().getLevel())
                .thenComparingInt(m -> m.getVillagerXp())
                .thenComparingInt(m -> m.tickCount)
                .thenComparing(m -> m.getUUID().toString())).orElseThrow();
        if (old != null) unseat(old);
        pick.addTag(TAG);
        unseatOthers(level, v, pick);
        pick.setPersistenceRequired();
        if (!pick.hasCustomName()) pick.setCustomName(Component.literal(newName(level, v, pick.getUUID())));
        v.office.mayor = pick.getUUID();
        v.office.name = pick.getName().getString();
        v.office.missing = 0;
        MayorPayload.show(pick, true);
        VillageMemory.get(level).setDirty();
        HeroesEvolved.LOGGER.info("{} chose {} as its mayor", v.name, v.office.name);
        return pick;
    }

    /** MCA's people who aren't settled townsfolk (outlaws, cultists, raiders, hired swords, travellers, children). */
    private static final Set<String> UNFIT = Set.of("outlaw", "pillager", "cultist", "mercenary", "adventurer", "child");

    private static String job(Villager m) {
        var key = net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION.getKey(m.getVillagerData().getProfession());
        return key == null ? "none" : key.getPath();
    }

    /** Whether {@code m} could hold the office: anyone settled, of any trade or none (MCA's people too). */
    static boolean fit(Villager m) { return !UNFIT.contains(job(m)) && Shops.trade(m) == null; }

    /** Whether {@code m} has a trade: preferred over the jobless and nitwits. */
    private static boolean working(Villager m) { return !job(m).equals("none") && !job(m).equals("nitwit"); }

    private static void unseat(Villager m) {
        m.removeTag(TAG);
        m.removeEffect(MobEffects.GLOWING);
        MayorPayload.show(m, false);
    }

    /** Takes the sash off anyone of {@code v}'s but {@code mayor} still wearing one (an old mayor back in a loaded part of town). */
    private static void unseatOthers(ServerLevel level, VillageMemory.Village v, Villager mayor) {
        for (Villager m : Villages.members(level, v.bell)) if (m != mayor && isMayor(m)) unseat(m);
    }

    /**
     * {@code fold} is folded into {@code keep} ({@link Towns#merge}; statues first, as a lapsing thanks raises the hero's):
     * its thanks are owed by the kept town's mayor now, and its mayor takes the kept town's sash if that has none, or takes
     * theirs off (one not loaded loses it when next seen, {@link #mayor}).
     */
    static void fold(ServerLevel level, VillageMemory.Village keep, VillageMemory.Village fold) {
        Office k = keep.office, f = fold.office;
        if (k.mayor == null && f.mayor != null) {
            k.mayor = f.mayor;
            k.name = f.name;
            k.missing = f.missing;
        } else if (f.mayor != null && !f.mayor.equals(k.mayor) && level.getEntity(f.mayor) instanceof Villager m) unseat(m);
        k.thanks.addAll(f.thanks);
        k.thanks.sort(Comparator.comparingLong(Thanks::until));
        while (k.thanks.size() > MOST) lapse(level, keep, k.thanks.getFirst());
        f.thanks.clear();
    }

    /**
     * A name for a new mayor that nobody in {@code v} has, nor the mayor before them: {@link #nameFor}, or the same family
     * with another first name. One pair of villagers in five hundred shares a name, and a town would mourn Mayor Wynn Underhill while
     * Wynn Underhill took up the sash.
     */
    private static String newName(ServerLevel level, VillageMemory.Village v, UUID id) {
        Set<String> taken = new HashSet<>();
        if (v.office.name != null) taken.add(v.office.name);   // it stays when a mayor dies or leaves
        for (Villager m : Villages.members(level, v.bell)) if (m.hasCustomName()) taken.add(m.getName().getString());
        String name = nameFor(id);
        for (int next = 1; taken.contains(name) && next < FIRST.length; next++) name = nameFor(id, next);
        return name;
    }

    /** A villager's own name, the same every time for the same villager. */
    static String nameFor(UUID id) { return nameFor(id, 0); }

    private static String nameFor(UUID id, int next) {
        long h = id.getMostSignificantBits() ^ id.getLeastSignificantBits() * 0x9E3779B97F4A7C15L;
        return FIRST[(Math.floorMod(h, FIRST.length) + next) % FIRST.length] + " " + LAST[(int) Math.floorMod(h >>> 21, LAST.length)];
    }

    /** "Mayor Ada Ashdown". */
    static String title(VillageMemory.Village v) { return v.office.name == null ? "the mayor" : "Mayor " + v.office.name; }

    /** A mayor who dies leaves the sash for another; the town mourns them when it's passed on. */
    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Villager m) || !(m.level() instanceof ServerLevel level) || !isMayor(m)) return;
        VillageMemory.Village v = VillageMemory.near(level, m.blockPosition());
        if (v == null || !m.getUUID().equals(v.office.mayor)) return;
        v.office.mourn = v.office.name;
        v.office.mayor = null;
        VillageMemory.get(level).setDirty();
    }

    /** A player coming in sight of a mayor learns they wear the sash. */
    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof Villager m && isMayor(m) && event.getEntity() instanceof ServerPlayer p) MayorPayload.show(p, m, true);
    }

    /** Makes sure {@code v} has a mayor, choosing one if theirs died or left. */
    static void office(ServerLevel level, VillageMemory.Village v) {
        Villager m = mayor(level, v);
        Office o = v.office;
        long now = level.getGameTime();
        // Looked after every 200 ticks while loaded: a longer gap was time the town wasn't there, and doesn't count as
        // its mayor missing (they may be in a part of town that loads a moment after the bell's).
        long looked = o.lookedAt < 0 || now - o.lookedAt > 400 ? 0 : now - o.lookedAt;
        o.lookedAt = now;
        if (m != null) {
            if (o.missing != 0) { o.missing = 0; VillageMemory.get(level).setDirty(); }
            unseatOthers(level, v, m);
            return;
        }
        boolean vacant = o.mayor == null;
        if (!vacant) {
            o.missing += looked;
            VillageMemory.get(level).setDirty();
            if (o.missing < GONE) return;
            o.mourn = null;   // left, not died: no mourning
        }
        String before = o.mourn != null ? o.mourn : vacant ? null : o.name;
        boolean died = o.mourn != null;
        Villager pick = appoint(level, v);
        if (pick == null) return;
        o.mourn = null;
        if (before != null)
            for (ServerPlayer p : level.players())
                if (p.blockPosition().distSqr(v.bell) <= 96 * 96)
                    p.sendSystemMessage(Component.literal(died ? v.name + " mourns Mayor " + before + ". " + o.name + " takes up the sash."
                            : "Mayor " + before + " has left " + v.name + ". " + o.name + " takes up the sash.").withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------
    // Thanks
    // ------------------------------------------------------------------

    /**
     * {@code v} was saved from {@code what}: its mayor owes everyone who was there a word of thanks for three days, and
     * {@code statue} says the hero's statue is waiting to be unveiled. A villager sends them to the mayor.
     */
    static void thank(ServerLevel level, VillageMemory.Village v, String what, ServerPlayer hero, Collection<ServerPlayer> present,
                      boolean statue) {
        Thanks t = new Thanks(what, level.getGameTime() + WINDOW, hero == null ? null : hero.getUUID(),
                hero == null ? null : hero.getName().getString());
        if (hero != null) t.invited.add(hero.getUUID());
        for (ServerPlayer p : present) t.invited.add(p.getUUID());
        if (t.invited.isEmpty()) return;
        t.statue = statue;
        Office o = v.office;
        o.thanks.add(t);
        while (o.thanks.size() > MOST) lapse(level, v, o.thanks.getFirst());
        VillageMemory.get(level).setDirty();
        if (quiet(level.getServer())) return;
        Villager mayor = mayor(level, v);
        if (mayor == null) mayor = appoint(level, v);
        if (mayor == null) return;
        // Two troubles ending together are one message.
        if (level.getGameTime() - v.office.heralded < 200) return;
        v.office.heralded = level.getGameTime();
        herald(level, v, t, mayor);
    }

    /** One of the village's people tells them to see the mayor: a bubble over them, and a line in chat for each. */
    private static void herald(ServerLevel level, VillageMemory.Village v, Thanks t, Villager mayor) {
        ServerPlayer near = null;
        for (UUID id : t.invited) if (level.getPlayerByUUID(id) instanceof ServerPlayer p) { near = p; break; }
        BlockPos from = near != null ? near.blockPosition() : v.bell;
        Villager herald = null;
        double best = Double.MAX_VALUE;
        for (Villager m : Villages.members(level, v.bell)) {
            if (m == mayor || m.isBaby() || !m.isAlive() || Villagers.isActor(m)) continue;
            double d = m.blockPosition().distSqr(from);
            if (d < best) { best = d; herald = m; }
        }
        String line = title(v) + " wants to thank you. By the bell; look for the sash.";
        if (herald != null) Shouts.talk(level, herald, "Go and see " + title(v) + "!", 100);
        // Their own name (MCA's people all have one); a nameless villager's type name ("Unemployed") reads wrong.
        String who = herald != null && herald.hasCustomName() ? herald.getName().getString() : "One of " + v.name + "'s people";
        // In the dialogue box (no character speaks in chat): from the herald, who runs the word out across the town.
        Component name = Component.literal(who).withStyle(ChatFormatting.GOLD);
        for (UUID id : t.invited)
            if (level.getPlayerByUUID(id) instanceof ServerPlayer p && p.blockPosition().distSqr(v.bell) <= 128 * 128) {
                if (herald != null) com.jayptucker.heroesevolved.story.dialogue.Speech.say(p, herald, name, 100, Component.literal(line), false, 160);
                else com.jayptucker.heroesevolved.story.dialogue.Speech.voice(p, name, 100, Component.literal(line), false);
            }
    }

    /** Thanks nobody came for: they lapse, and a statue still owed goes up anyway (the town didn't wait). */
    private static void lapse(ServerLevel level, VillageMemory.Village v, Thanks t) {
        v.office.thanks.remove(t);
        if (t.statue && t.hero != null) {
            Statues.Statue s = Statues.of(v, t.hero);
            if (s != null && !s.raised()) Statues.raise(level, v, s, false);
        }
        VillageMemory.get(level).setDirty();
    }

    /** {@code v} fell: nobody is left to thank anyone. */
    static void close(VillageMemory.Village v) { v.office.thanks.clear(); }

    /** Thanks still owed to {@code player} in {@code v}, or null. */
    public static Thanks owed(VillageMemory.Village v, UUID player) {
        for (Thanks t : v.office.thanks) if (t.invited.contains(player) && !t.done.contains(player)) return t;
        return null;
    }

    private static boolean quiet(MinecraftServer server) {
        return server instanceof net.minecraft.gametest.framework.GameTestServer && !testing;
    }

    // ------------------------------------------------------------------
    // Each tick
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (quiet(server)) return;
        for (Talking t : List.copyOf(TALKING.values())) hold(t);
        long now = server.overworld().getGameTime();
        if (now % 10 != 0) return;
        for (ServerLevel level : server.getAllLevels())
            for (VillageMemory.Village v : VillageMemory.all(level)) {
                if (v.fallen || !level.isPositionEntityTicking(v.bell)) continue;
                if (now % 200 == 0) {
                    if (!Settlers.deserted(v)) office(level, v);
                    Statues.keep(level, v);
                    owedStatues(level, v);
                }
                look(level, v);
            }
    }

    /** One village's thanks: the window running out, the mayor's glow, and anyone owed thanks walking up. */
    static void look(ServerLevel level, VillageMemory.Village v) {
        Office o = v.office;
        long now = level.getGameTime();
        for (Thanks t : List.copyOf(o.thanks)) if (now > t.until) lapse(level, v, t);
        if (o.thanks.isEmpty()) return;
        Villager mayor = mayor(level, v);
        if (mayor == null) return;
        mayor.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
        for (ServerPlayer p : level.players()) {
            if (AWAY_FIRST.contains(p.getUUID())) {
                if (p.distanceToSqr(mayor) > AWAY * AWAY) AWAY_FIRST.remove(p.getUUID());
                continue;
            }
            Thanks t = owed(v, p.getUUID());
            if (t == null || TALKING.containsKey(p.getUUID()) || Dialogue.of(p) != null || !p.isAlive() || p.isSpectator()
                    || p.isPassenger() || p.isSprinting()) continue;
            if (horizontal(p, mayor) > REACH * REACH || Math.abs(p.getY() - mayor.getY()) > 2) continue;
            open(level, v, t, mayor, p);
        }
    }

    private static double horizontal(ServerPlayer p, Villager m) {
        double dx = p.getX() - m.getX(), dz = p.getZ() - m.getZ();
        return dx * dx + dz * dz;
    }

    /** A statue owed with no thanks left waiting on it goes up as soon as the town has room. */
    private static void owedStatues(ServerLevel level, VillageMemory.Village v) {
        for (Statues.Statue s : List.copyOf(v.statues)) {
            if (s.raised()) continue;
            boolean waiting = false;
            for (Thanks t : v.office.thanks) if (t.statue && s.hero.equals(t.hero)) waiting = true;
            if (!waiting) Statues.raise(level, v, s, false);
        }
    }

    /** While they talk, the mayor stands still and looks at them. */
    private static void hold(Talking t) {
        if (t.talk.over() || !t.mayor.isAlive() || t.player.isRemoved()) { TALKING.remove(t.player.getUUID()); return; }
        t.mayor.getNavigation().stop();
        if (t.mayor.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) t.mayor.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        t.mayor.getLookControl().setLookAt(t.player, 30, 30);
    }

    // ------------------------------------------------------------------
    // The talk
    // ------------------------------------------------------------------

    /** The mayor thanks {@code p}: their word, the statue if one waits, and a pick of thanks. */
    public static Dialogue.Talk open(ServerLevel level, VillageMemory.Village v, Thanks t, Villager mayor, ServerPlayer p) {
        boolean hero = p.getUUID().equals(t.hero);
        Dialogue.Script s = new Dialogue.Script();
        String what = t.what;
        if (hero) {
            s.say(p.getName().getString() + "! You ended " + what + ". " + v.name + " is still standing because of you.");
            Statues.Statue statue = Statues.of(v, p.getUUID());
            // A statue still owed is unveiled at whichever of their thanks they come for first.
            if (statue != null && !statue.raised() && Statues.room(level, v)) {
                s.say("The town had something made while you weren't looking. Come and see.");
                s.then(() -> {
                    if (!Statues.raise(level, v, statue, true)) return;
                    for (Thanks owed : v.office.thanks) if (p.getUUID().equals(owed.hero)) owed.statue = false;
                });
                s.say("There. Yours, for as long as " + v.name + " stands. Every trader here takes a fifth off for you now.");
            } else if (statue != null && !statue.raised()) {
                s.say("The town has had something made for you. We're still finding the right spot for it; you'll see it soon.");
            } else if (statue != null && statue.raised()) {
                s.say("Your plaque has a new line on it. That makes " + Statues.saves(v, p.getUUID()).size() + ".");
            }
            s.ask("And from me, something to carry with you. Take your pick.", null,
                    Dialogue.option("A purse (24 emeralds)", then -> then.then(() -> {
                        give(p, new ItemStack(Items.EMERALD, 24));
                        finish(level, v, t, p);
                    }).say("Spend some of it here, if you can. We'd like that.")),
                    Dialogue.option("The smith's finest", then -> then.then(() -> {
                        give(p, finest(level, v));
                        finish(level, v, t, p);
                    }).say("Our smith has been keeping that back for years. Said she'd know who it was for.")),
                    Dialogue.option("The surveyor's map", then -> then.then(() -> {
                        map(level, v, p);
                        finish(level, v, t, p);
                    }).say("There's more left of the old towns than people think. Mind how you go.")),
                    Dialogue.option("Nothing. Keep it for the town.", then -> then.then(() -> {
                        refuse(level, v, p, REFUSED_HERO);
                        finish(level, v, t, p);
                    }).say("Then " + v.name + " owes you twice over. We won't forget it.")));
        } else {
            s.say("You were there when " + what + " came" + (t.heroName == null ? "." : ", with " + t.heroName + ".")
                    + " " + v.name + " saw what you did.");
            s.ask("It isn't much, but take something for your trouble.", null,
                    Dialogue.option("8 emeralds", then -> then.then(() -> {
                        give(p, new ItemStack(Items.EMERALD, 8));
                        finish(level, v, t, p);
                    }).say("Thank you. Truly.")),
                    Dialogue.option("A hot supper", then -> then.then(() -> {
                        give(p, new ItemStack(Items.COOKED_BEEF, 6));
                        give(p, new ItemStack(Items.GOLDEN_CARROT, 2));
                        finish(level, v, t, p);
                    }).say("From the inn's own kitchen. Eat it while it's warm.")),
                    Dialogue.option("The cleric's tonics", then -> then.then(() -> {
                        give(p, PotionContents.createItemStack(Items.POTION, Potions.HEALING));
                        give(p, PotionContents.createItemStack(Items.POTION, Potions.REGENERATION));
                        finish(level, v, t, p);
                    }).say("For the next time. We both know there'll be one.")),
                    Dialogue.option("Nothing. Give it to someone who needs it.", then -> then.then(() -> {
                        refuse(level, v, p, REFUSED);
                        finish(level, v, t, p);
                    }).say("That's kind. " + v.name + " will remember it.")));
        }
        Dialogue.Talk[] talk = new Dialogue.Talk[1];
        talk[0] = Dialogue.start(p, mayor, Component.literal(title(v)).withStyle(ChatFormatting.GOLD), VOICE, s, () -> {
            TALKING.remove(p.getUUID());
            if (!t.done.contains(p.getUUID())) AWAY_FIRST.add(p.getUUID());
        });
        TALKING.put(p.getUUID(), new Talking(level, v, t, mayor, p, talk[0]));
        return talk[0];
    }

    /** {@code p} has had their thanks; when everyone has, the thanks are over. */
    private static void finish(ServerLevel level, VillageMemory.Village v, Thanks t, ServerPlayer p) {
        t.done.add(p.getUUID());
        if (t.done.containsAll(t.invited)) v.office.thanks.remove(t);
        VillageMemory.get(level).setDirty();
    }

    private static void give(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    /** Turned it down: the town thinks the better of them for it. */
    private static void refuse(ServerLevel level, VillageMemory.Village v, ServerPlayer p, int standing) {
        VillageMemory.thank(v, p, standing);
        for (Villager m : Villages.members(level, v.bell)) m.getGossips().add(p.getUUID(), GossipType.MINOR_POSITIVE, 10);
    }

    /** A diamond tool from the village smith, well enchanted and named for the town. */
    static ItemStack finest(ServerLevel level, VillageMemory.Village v) {
        Item[] tools = {Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE};
        ItemStack stack = EnchantmentHelper.enchantItem(level.random, new ItemStack(tools[level.random.nextInt(tools.length)]), 20,
                level.registryAccess(), Optional.empty());
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(v.name + "'s Thanks").withStyle(s -> s.withItalic(false)));
        return stack;
    }

    /** A map to the nearest relay station, with a little for the road; or, if there is none near, more emeralds. */
    static void map(ServerLevel level, VillageMemory.Village v, ServerPlayer p) {
        BlockPos place = level.findNearestMapStructure(MAPPED, v.bell, 50, true);
        if (place == null) {
            give(p, new ItemStack(Items.EMERALD, 20));
            p.sendSystemMessage(Component.literal("The surveyor had nothing new to show you, so " + title(v) + " paid you instead.")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        ItemStack map = MapItem.create(level, place.getX(), place.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, place, "+", MapDecorationTypes.RED_X);
        map.set(DataComponents.CUSTOM_NAME, Component.literal("The Surveyor's Map").withStyle(s -> s.withItalic(false)));
        give(p, map);
        give(p, new ItemStack(Items.EMERALD, 8));
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        TALKING.clear();
        AWAY_FIRST.clear();
    }

    /** {@code v}'s mayor and thanks, for the memory command and the admin console. */
    static List<String> describe(ServerLevel level, VillageMemory.Village v) {
        List<String> out = new ArrayList<>();
        Villager m = mayor(level, v);
        out.add("  Mayor: " + (v.office.name == null ? "none yet" : v.office.name) + (m == null && v.office.mayor != null ? " (not here)" : ""));
        long now = level.getGameTime();
        for (Thanks t : v.office.thanks)
            out.add("  Thanks for " + t.what + ": " + t.done.size() + " of " + t.invited.size() + " thanked, "
                    + Math.max(0, (t.until - now) / 1200) + " min left" + (t.statue ? ", a statue to unveil" : ""));
        return out;
    }

    // ------------------------------------------------------------------
    // Admin
    // ------------------------------------------------------------------

    /** Chooses a mayor for the village round {@code at} now (a new one if it has one). */
    public static String appointNear(ServerLevel level, BlockPos at) {
        VillageMemory.Village v = village(level, at);
        if (v == null) return "No village with a bell near here.";
        Villager m = appoint(level, v);
        return m == null ? v.name + " has nobody grown to choose." : v.name + " chose " + m.getName().getString() + " as its mayor.";
    }

    /** Opens thanks for {@code p} in the village round them, as if they had just saved it (and their statue, if {@code statue}). */
    public static String thankNow(ServerPlayer p, boolean statue) {
        ServerLevel level = p.serverLevel();
        VillageMemory.Village v = village(level, p.blockPosition());
        if (v == null) return "No village with a bell near " + p.getName().getString() + ".";
        boolean owed = false;
        if (statue && Statues.of(v, p.getUUID()) == null) owed = Statues.commission(v, p) != null;
        thank(level, v, "a test of its thanks", p, List.of(p), owed);
        return v.name + " owes " + p.getName().getString() + " thanks" + (owed ? " and a statue" : "") + "; " + title(v) + " is waiting.";
    }

    /** Raises {@code p}'s statue in the village round them now, without the mayor. */
    public static String statueNow(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        VillageMemory.Village v = village(level, p.blockPosition());
        if (v == null) return "No village with a bell near " + p.getName().getString() + ".";
        Statues.Statue s = Statues.of(v, p.getUUID());
        if (s == null) s = Statues.commission(v, p);
        if (s.raised()) return p.getName().getString() + "'s statue already stands in " + v.name + ".";
        return Statues.raise(level, v, s, true) ? "Raised " + p.getName().getString() + "'s statue in " + v.name + "."
                : v.name + " has no open, flat ground for it near its bell yet.";
    }

    /** Turns the old memorials and busts of the village round {@code at} into statues now. */
    public static String convertNear(ServerLevel level, BlockPos at) {
        VillageMemory.Village v = village(level, at);
        if (v == null) return "No village with a bell near here.";
        v.statued = false;
        Statues.convert(level, v);
        return v.name + " now has " + v.statues.size() + " statue(s); its old memorials are down.";
    }

    /**
     * Closes the open thanks of the village round {@code target} (or, with no one selected, every village's): nobody is
     * owed a talk any more, and a statue still owed goes up without its unveiling. Statues already up stay.
     */
    public static String closeThanks(MinecraftServer server, ServerPlayer target) {
        int n = 0;
        for (ServerLevel level : server.getAllLevels())
            for (VillageMemory.Village v : VillageMemory.all(level)) {
                if (target != null && (target.level() != level || v != village(level, target.blockPosition()))) continue;
                for (Thanks t : List.copyOf(v.office.thanks)) { lapse(level, v, t); n++; }
            }
        return "Closed " + n + " open thanks" + (target == null ? " on the server." : " near " + target.getName().getString() + ".")
                + " Statues already up stay.";
    }

    /** Ends every open thanks (statues owed go up) and takes down the statues of the village round {@code at}. */
    public static String clearNear(ServerLevel level, BlockPos at) {
        VillageMemory.Village v = village(level, at);
        if (v == null) return "No village with a bell near here.";
        int thanks = v.office.thanks.size(), statues = v.statues.size();
        v.office.thanks.clear();
        for (Statues.Statue s : List.copyOf(v.statues)) Statues.take(level, v, s);
        VillageMemory.get(level).setDirty();
        return "Closed " + thanks + " thanks and took down " + statues + " statue(s) in " + v.name + ".";
    }

    /** How many thanks are open on the server, and whether any are. */
    public static int open(MinecraftServer server) {
        int n = 0;
        for (ServerLevel level : server.getAllLevels()) for (VillageMemory.Village v : VillageMemory.all(level)) n += v.office.thanks.size();
        return n;
    }

    /** The console's status line for the village round {@code at}. */
    public static String status(ServerLevel level, BlockPos at) {
        VillageMemory.Village v = village(level, at);
        if (v == null) return "No village with a bell near the selected player.";
        return v.name + ": " + String.join(";", describe(level, v)).replace("  ", " ").trim()
                + ". " + v.statues.stream().filter(Statues.Statue::raised).count() + " statue(s) standing.";
    }

    private static VillageMemory.Village village(ServerLevel level, BlockPos at) {
        if (!Villages.hasBell(level, at)) return VillageMemory.near(level, at);
        return VillageMemory.of(level, Villages.bell(level, at));
    }
}
