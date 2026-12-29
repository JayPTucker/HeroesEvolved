package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.flight.FlightDynamicsService;
import com.jayptucker.heroesevolved.flight.DiveBombService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Empathic Mimicry, inspired by Peter Petrelli: be near someone with a power, feel it, and borrow it. Copying never
 * transfers or claims the other player's role.
 *
 * <p>Three phases, by Power Level:
 * <ul>
 *   <li><b>1 to 5, Near.</b> One set at a time: the power of whoever you were last near (a player, a gifted villager,
 *   the meltdown villager or Sylar). Two seconds within ten blocks attunes you; a touch does it at once.</li>
 *   <li><b>6 to 14, Kept.</b> Touch someone (a hit, or an empty-hand right-click) to keep their set, or keep the one
 *   you are near from the memory wheel: one kept set besides the near one at 6, two at 10.</li>
 *   <li><b>15 to 20, Remembered.</b> Three kept sets, and every copied kit is complete.</li>
 * </ul>
 * Never more than {@link #MOST_SETS} in all. When the memory is full, nothing kept is pushed out: a new power waits in the near place, and
 * the empath chooses on the wheel which kept set it takes the place of ({@link #save}).
 * Echo I to V perform the channeled set's five abilities, one level weaker than its owner's, unlocking at the mimic's
 * own levels 1, 3, 6, 10 and 15. The memory wheel switches between sets, and has <b>you</b> in the middle: as yourself the
 * same five keys are the power's own ({@link MimicMoves}), which copy what has just been done in front of you ({@link Glimpses}).
 *
 * <p>Whatever's borrowed any other way (a move they've just seen, a friend's thread) is a {@link #lend loan}: for as long as it lasts
 * everything that asks whether somebody wields a power is told yes.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MimicryService {
    /** Power Levels where a first kept set, a second, and whole kits with a third arrive. */
    public static final int KEEP_LEVEL = 6, SECOND_KEEP_LEVEL = 10, REMEMBER_LEVEL = 15;
    /** The most sets an empath carries at once, the near one included. */
    public static final int MOST_SETS = 4;
    /** Ticks of being near someone before their power is yours. */
    public static final int ATTUNE_TICKS = 40;
    public static final double ATTUNE_RANGE = 10, OPEN_MIND_RANGE = 20;
    /** From this Level the wheel offers everybody with a power within {@link #PICK_RANGE}. */
    public static final int PICK_LEVEL = 10;
    public static final double PICK_RANGE = 20;
    /** How long I Remember You lasts. */
    public static final int REMEMBERED = 600;
    /** Kindred Echo: within this many blocks of whoever a set came from, its Echoes pay no copy tax. */
    public static final double KINDRED_RANGE = 8;
    /** The empathy passive: stamina a second while near anyone with a power, added to recovery (so a move pauses it). */
    public static final double EMPATHY_STAMINA = 1;
    /**
     * Switching sets: the table's entry ({@code mimicry_switch} in {@code tools/balance.py}), the cost it scales from,
     * and the share of it (and of an Echo's copy tax) Light Heart pays.
     */
    public static final String SWITCH = "mimicry_switch";
    public static final int SWITCH_BASE = 5;
    public static final double LIGHT_HEART_SHARE = .5;

    /**
     * One borrowed set: the power, who it came from (their name, and their id when there is one) and what they were
     * ({@code player}, {@code villager}, {@code sylar} or {@code memory} for one carried over from an
     * older save). {@code ways}: the versions of its moves they had chosen, by the nodes' ids; it's done their way.
     */
    public record Imprint(ResourceLocation power, String name, Optional<UUID> origin, String kind, List<String> ways) {
        public Imprint(ResourceLocation power, String name, Optional<UUID> origin, String kind) { this(power, name, origin, kind, List.of()); }
        public static final Codec<Imprint> CODEC = RecordCodecBuilder.create(i -> i.group(
                // A retired power (Technopathy) loads as the one that took it over.
                com.jayptucker.heroesevolved.ability.registry.RetiredPowers.CODEC.fieldOf("power").forGetter(Imprint::power),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Imprint::name),
                net.minecraft.core.UUIDUtil.CODEC.optionalFieldOf("origin").forGetter(Imprint::origin),
                Codec.STRING.optionalFieldOf("kind", "memory").forGetter(Imprint::kind),
                Codec.STRING.listOf().optionalFieldOf("ways", List.of()).forGetter(Imprint::ways)).apply(i, Imprint::new));
        boolean same(Imprint other) { return other != null && power.equals(other.power) && origin.equals(other.origin); }
    }

    /**
     * What the mimic carries: the set they are near (or last were), the sets they have kept by touch, oldest first,
     * and which one is channeled ({@code -1} for the near set, {@link #SELF} for none). Older saves (a plain list of powers) load as kept sets.
     */
    public record Memory(Optional<Imprint> near, List<Imprint> kept, int channel) {
        /** Nobody's but their own: they're themselves, until they choose somebody. */
        public static final int SELF = -2;
        public static final Codec<Memory> CODEC = RecordCodecBuilder.create(i -> i.group(
                Imprint.CODEC.optionalFieldOf("near").forGetter(Memory::near),
                Imprint.CODEC.listOf().optionalFieldOf("kept", List.of()).forGetter(Memory::kept),
                Codec.INT.optionalFieldOf("channel", -1).forGetter(Memory::channel),
                com.jayptucker.heroesevolved.ability.registry.RetiredPowers.CODEC.listOf().optionalFieldOf("powers", List.of()).forGetter(m -> List.of()),
                Codec.INT.optionalFieldOf("active", 0).forGetter(m -> 0)).apply(i, Memory::load));

        private static Memory load(Optional<Imprint> near, List<Imprint> kept, int channel,
                                   List<ResourceLocation> legacy, int active) {
            if (near.isPresent() || !kept.isEmpty() || legacy.isEmpty()) return new Memory(near, kept, channel);
            List<Imprint> carried = legacy.stream().map(p -> new Imprint(p, "", Optional.empty(), "memory")).toList();
            return new Memory(Optional.empty(), carried, Math.floorMod(active, carried.size()));
        }

        /** Nobody yet, and themselves: whoever they meet, they go on being until they choose somebody. */
        public static Memory empty() { return new Memory(Optional.empty(), List.of(), SELF); }

        /** Whoever they're being, or null when they're themselves (or have met nobody). */
        public Imprint channeled() {
            if (channel == SELF) return null;
            if (channel >= 0 && channel < kept.size()) return kept.get(channel);
            if (near.isPresent()) return near.get();
            return kept.isEmpty() ? null : kept.getLast();
        }

        public ResourceLocation current() { Imprint imprint = channeled(); return imprint == null ? null : imprint.power(); }

        /** Every set carried, the near one first: the order the memory wheel shows them in. */
        public List<Imprint> slots() {
            List<Imprint> slots = new ArrayList<>();
            near.ifPresent(slots::add);
            slots.addAll(kept);
            return slots;
        }

        /** The powers carried (the near set's first). */
        public List<ResourceLocation> powers() { return slots().stream().map(Imprint::power).toList(); }

        /** The wheel slot that is channeled. */
        public int selectedSlot() {
            Imprint channeled = channeled();
            List<Imprint> slots = slots();
            for (int i = 0; i < slots.size(); i++) if (slots.get(i) == channeled) return i;
            return -1;
        }
    }

    private static final Set<UUID> OVERCHARGED = new HashSet<>();
    /** Mimics who felt a power near them at the last check (once a second): the empathy passive. */
    private static final Set<UUID> FEELING = new HashSet<>();
    /**
     * One Echo cast: {@code full} runs it at the empath's own level (their Overcharge, or an amplifier's);
     * {@code charged} is the empath's own Overcharge, spent by this cast.
     */
    record EchoCast(AbilityAction action, AbilityUseContext context, boolean full, boolean charged) {}
    private static final class Borrowing {
        final ServerPlayer player;
        final ServerLevel level;
        final Map<ResourceLocation, EchoCast> pressed = new HashMap<>();
        final Map<ResourceLocation, AbilityUseContext> used = new HashMap<>();
        boolean flight;
        Borrowing(ServerPlayer player) { this.player = player; level = player.serverLevel(); }
    }
    private static final Map<UUID, Borrowing> BORROWING = new HashMap<>();
    // Authorization exists only within an actual Echo call, or for the Flight session it started.
    private static final Map<UUID, ResourceLocation> INVOKING = new HashMap<>();
    /** The context of the borrowed cast running right now, so a service it starts can ask its tier ({@link #workingTier}). */
    private static final Map<UUID, AbilityUseContext> CASTING = new HashMap<>();
    /** Which of the source power's slots each Echo performs. */
    private static final Map<ResourceLocation, AbilitySlot> ECHO_SLOTS = new HashMap<>();
    private static final class Attune { UUID source; int ticks; }
    private static final Map<UUID, Attune> ATTUNES = new HashMap<>();
    /** Whom each mimic last touched and when, so one swing landing twice on the same person counts once. */
    private record Touch(UUID target, long at) {}
    private static final Map<UUID, Touch> LAST_TOUCH = new HashMap<>();
    /** When each mimic last switched sets, so a held key can't flicker between them. */
    private static final Map<UUID, Long> LAST_SWITCH = new HashMap<>();
    /** Mimics whose sets changed quietly (Mastery), synced within the second; and the wheel's offers last sent. */
    private static final Set<UUID> DIRTY = new HashSet<>();
    private static final Map<UUID, String> OTHERS_SEEN = new HashMap<>();
    /** The table entry whose copy tax and copy cooldown every borrowed move pays (all five Echoes share them). */
    static final ResourceLocation ECHO_TAX = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "mimicry_echo_1");

    private MimicryService() {}

    public static boolean isMimic(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(e -> e.getKey().equals(ModAbilities.MIMICRY_ID) && e.getValue().isUnlocked()).isPresent()
                && !EclipseService.arePowersSuppressed(player);
    }

    public static Memory memory(ServerPlayer player) { return player.getData(ModDataAttachments.MIMIC_MEMORY); }

    /**
     * The one question every borrowed move asks: which power does this player perform through borrowed keys now? An
     * empath's channeled set; null for anyone else, or with nothing channeled. Ask this, never {@code isMimic} plus {@code memory}.
     */
    public static ResourceLocation channel(ServerPlayer player) {
        Loan keys = keys(player);
        if (keys != null) return keys.power;
        return isMimic(player) ? memory(player).current() : null;
    }

    // ------------------------------------------------------------------
    // Loans: a power for a moment
    // ------------------------------------------------------------------

    /**
     * A power somebody has for a while without having learned it. {@code keys}: their five keys turn into its five (a thread from a mimic,
     * I Remember You), and {@code away} while they've chosen their own; without it only what is played off a {@link Glimpse} may use it.
     */
    public static final class Loan {
        final ServerPlayer player;
        public final ResourceLocation power;
        final List<String> ways;
        final boolean keys;
        /** Theirs to get about with, without having pressed any of its keys first (Two at Once). */
        boolean standing;
        public long until;
        boolean away;
        Loan(ServerPlayer player, ResourceLocation power, List<String> ways, boolean keys, long until) {
            this.player = player; this.power = power; this.ways = ways; this.keys = keys; this.until = until;
        }
    }
    private static final Map<UUID, List<Loan>> LOANS = new HashMap<>();
    private static long clock(ServerPlayer player) { return player.getServer().overworld().getGameTime(); }

    /** {@code player} has {@code power} for {@code ticks}: longer, if they have it already. */
    public static Loan lend(ServerPlayer player, ResourceLocation power, List<String> ways, int ticks, boolean keys) {
        List<Loan> loans = LOANS.computeIfAbsent(player.getUUID(), id -> new ArrayList<>());
        if (keys) { letGo(player); for (Loan l : List.copyOf(loans)) if (l.keys && !l.power.equals(power)) giveBack(l); }
        for (Loan l : loans) if (l.player == player && l.power.equals(power) && l.keys == keys) { l.until = Math.max(l.until, clock(player) + ticks); return l; }
        Loan loan = new Loan(player, power, ways, keys, clock(player) + ticks);
        loans.add(loan);
        LOANS.putIfAbsent(player.getUUID(), loans);
        if (keys) sync(player);
        return loan;
    }
    /** It's over, and whatever was going on with it is as well, unless they still have that power some other way. */
    static void giveBack(Loan loan) {
        List<Loan> loans = LOANS.get(loan.player.getUUID());
        if (loans == null || !loans.remove(loan)) return;
        if (loans.isEmpty()) LOANS.remove(loan.player.getUUID());
        if (loan.keys) letGo(loan.player);
        Borrowing state = BORROWING.get(loan.player.getUUID());
        if (state != null && state.player == loan.player && state.used.containsKey(loan.power) && !channels(loan.player, loan.power)) {
            AbilityUseContext last = state.used.remove(loan.power);
            state.pressed.values().removeIf(cast -> cast.context.abilityId().equals(loan.power));
            if (loan.power.equals(ModAbilities.FLIGHT_ID)) state.flight = false;
            if (!ownsPower(loan.player, loan.power)) AbilityRegistry.ABILITIES.get(loan.power).onRevoked(last);
            if (loan.power.equals(ModAbilities.FLIGHT_ID)) com.jayptucker.heroesevolved.network.FlightVisualSyncService.syncToTrackingPlayers(loan.player);
        }
        if (loan.keys) sync(loan.player);
    }
    /** The loan of {@code power} they have now, or null. */
    public static Loan loan(ServerPlayer player, ResourceLocation power) {
        List<Loan> loans = LOANS.get(player.getUUID());
        if (loans != null) for (Loan l : loans) if (l.player == player && l.power.equals(power)) return l;
        return null;
    }
    /** Two at Once: {@code power}, for a little longer, without its keys. */
    static void standing(ServerPlayer player, ResourceLocation power, int ticks) { lend(player, power, ways(player, power, memory(player)), ticks, false).standing = true; }
    private static List<String> ways(ServerPlayer player, ResourceLocation power, Memory memory) {
        for (Imprint i : memory.slots()) if (i.power().equals(power)) return i.ways();
        return List.of();
    }
    /** Whoever they carry that they were before {@code being}, or else the last one they kept that isn't that. */
    static ResourceLocation before(ServerPlayer player, ResourceLocation being) {
        Imprint last = BEFORE.get(player.getUUID());
        ResourceLocation best = null;
        for (Imprint i : memory(player).slots()) if (!i.power().equals(being) && !out(player, i.power())) { best = i.power(); if (i.same(last)) break; }
        return best;
    }
    private static final Map<UUID, Imprint> BEFORE = new HashMap<>();
    /** The loan their keys are, or null. */
    private static Loan keys(ServerPlayer player) {
        List<Loan> loans = LOANS.get(player.getUUID());
        if (loans != null) for (Loan l : loans) if (l.keys && !l.away && l.player == player) return l;
        return null;
    }
    /** The loan with keys they have, chosen or not. */
    public static Loan lent(ServerPlayer player) {
        List<Loan> loans = LOANS.get(player.getUUID());
        if (loans != null) for (Loan l : loans) if (l.keys && l.player == player) return l;
        return null;
    }
    /** Whether {@code player} is using anybody else's power at all, or could be. */
    public static boolean borrows(ServerPlayer player) { return LOANS.containsKey(player.getUUID()) || isMimic(player); }
    /** Whether {@code power} is what they're being, or on loan to them. */
    public static boolean channels(ServerPlayer player, ResourceLocation power) {
        return power != null && (power.equals(channel(player)) || loan(player, power) != null);
    }
    private static void tickLoans() {
        for (List<Loan> loans : List.copyOf(LOANS.values())) for (Loan l : List.copyOf(loans))
            if (l.player.isRemoved() || clock(l.player) >= l.until) giveBack(l);
    }

    /** They're themselves: a mimic who's chosen to be, or has nobody to be. Their five keys are {@link MimicMoves}. */
    public static boolean themselves(ServerPlayer player) { return isMimic(player) && channel(player) == null; }

    /** What's under a built-in key of {@code player}'s now, or null for whatever their own power puts there. */
    public static AbilityAction key(ServerPlayer player, ResourceLocation power, AbilitySlot slot) {
        boolean mimicry = power.equals(ModAbilities.MIMICRY_ID);
        if (!mimicry && keys(player) == null) return null;
        if (mimicry && themselves(player)) return MimicMoves.on(slot);
        for (var e : ECHO_SLOTS.entrySet()) if (e.getValue() == slot) return ECHOES.get(e.getKey());
        return null;
    }
    /** The echoes themselves, which anybody's keys turn into while a power's lent to them. */
    private static final Map<ResourceLocation, AbilityAction> ECHOES = new HashMap<>();

    /** Lets go of every key that's down, when what the keys are is about to change. */
    static void letGo(ServerPlayer player) {
        MimicMoves.letGo(player);
        Borrowing state = BORROWING.get(player.getUUID());
        if (state == null) return;
        for (EchoCast cast : List.copyOf(state.pressed.values())) invoke(cast, () -> { cast.action.release(cast.context); return true; });
        state.pressed.clear();
    }

    private static void store(ServerPlayer player, Memory next) {
        // The same keys are somebody else's now: a key that's down belongs to whoever they were.
        if ((next.current() == null) != (memory(player).current() == null)) letGo(player);
        memoryChanging(player, next.current());
        player.setData(ModDataAttachments.MIMIC_MEMORY, next);
        Met.add(player, next.powers());
        sync(player);
    }

    /**
     * How many sets a mimic can keep at this Power Level, besides the one they are near: none below 6, one from 6, two
     * from 10, three from 15. Nothing adds to it, so {@link #MOST_SETS} is never passed.
     */
    public static int keepCapacity(ServerPlayer player, int powerLevel) {
        return powerLevel >= REMEMBER_LEVEL ? 3 : powerLevel >= SECOND_KEEP_LEVEL ? 2 : powerLevel >= KEEP_LEVEL ? 1 : 0;
    }

    /** The next Power Level that opens another kept place, or -1 when the memory is as big as it gets. */
    public static int nextKeepLevel(int powerLevel) {
        return powerLevel < KEEP_LEVEL ? KEEP_LEVEL : powerLevel < SECOND_KEEP_LEVEL ? SECOND_KEEP_LEVEL
                : powerLevel < REMEMBER_LEVEL ? REMEMBER_LEVEL : -1;
    }

    public static int keepCapacity(ServerPlayer player) {
        return keepCapacity(player, PlayerProgressionService.getPowerLevel(player));
    }

    /** Every set the mimic can hold at once: the near one plus the kept ones. */
    public static int slots(ServerPlayer player, int powerLevel) { return 1 + keepCapacity(player, powerLevel); }

    /**
     * Keeps {@code power} as if its owner had been touched, and channels it. For tests, commands and older callers:
     * {@code tier} is a tier (1 to 5), and the mimic keeps sets as if they were at least that tier's level.
     */
    public static boolean remember(ServerPlayer player, ResourceLocation power, int tier) {
        if (!copyable(power)) return false;
        Imprint imprint = new Imprint(power, "", Optional.empty(), "memory");
        int level = Math.max(PlayerProgressionService.getPowerLevel(player), PowerLevels.levelForTier(Math.clamp(tier, 1, 5)));
        int capacity = keepCapacity(player, level);
        if (capacity == 0) setNear(player, imprint, true);
        else keep(player, imprint, capacity);
        // Whoever a test or a command gives them is who they are now, too.
        Memory memory = memory(player);
        List<Imprint> slots = memory.slots();
        for (int i = 0; i < slots.size(); i++) if (slots.get(i).same(imprint)) store(player, new Memory(memory.near(), memory.kept(), memory.near().isPresent() ? i - 1 : i));
        return true;
    }

    private static boolean copyable(ResourceLocation power) {
        return power != null && !power.equals(ModAbilities.MIMICRY_ID)
                && AbilityRegistry.ABILITIES.containsKey(power);
    }

    public static Component name(ResourceLocation power) {
        return Component.translatable("ability." + power.getNamespace() + "." + power.getPath());
    }

    // ------------------------------------------------------------------
    // Who has a power
    // ------------------------------------------------------------------

    /** What {@code mimic} could borrow from {@code source}, or null if they have nothing to give. */
    public static Imprint imprintOf(ServerPlayer mimic, LivingEntity source) {
        if (source == mimic || !source.isAlive() || source.isSpectator()) return null;
        // A dampened power has nothing to copy.
        if (com.jayptucker.heroesevolved.dampener.Dampening.dampened(source)) return null;
        if (source instanceof ServerPlayer other) {
            ResourceLocation power = power(other);
            return copyable(power) ? new Imprint(power, other.getGameProfile().getName(), Optional.of(other.getUUID()), "player") : null;
        }
        if (source instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity sylar) {
            List<ResourceLocation> learned = sylarLearned(sylar);
            // The same mimic always feels the same one of his stolen powers, so being near him doesn't flicker.
            ResourceLocation power = learned.get(Math.floorMod(mimic.getUUID().hashCode(), learned.size()));
            return new Imprint(power, "Sylar", Optional.of(source.getUUID()), "sylar");
        }
        // A gifted mob (a guardian, a renegade, a raid's champion): its power, or whatever a gifted mimic last copied.
        var gifted = com.jayptucker.heroesevolved.gifted.Gift.read(source);
        if (gifted != null) {
            ResourceLocation power = com.jayptucker.heroesevolved.gifted.GiftedMobs.powerOf(source);
            return copyable(power) ? new Imprint(power, gifted.name(), Optional.of(source.getUUID()), "villager") : null;
        }
        if (source instanceof net.minecraft.world.entity.npc.Villager villager) {
            ResourceLocation power = com.jayptucker.heroesevolved.village.VillagerMeltdown.critical(villager)
                    ? ModAbilities.RADIATION_ID : GiftedVillagers.gift(villager);
            if (!copyable(power)) return null;
            String name = villager.hasCustomName() ? villager.getCustomName().getString() : "a villager";
            return new Imprint(power, name, Optional.of(villager.getUUID()), "villager");
        }
        return null;
    }

    /** What Sylar holds: his telekinesis, and whatever stands whole in his cases. */
    private static List<ResourceLocation> sylarLearned(com.jayptucker.heroesevolved.story.sylar.SylarEntity sylar) {
        List<ResourceLocation> learned = new ArrayList<>(sylar.collection().stream().filter(MimicryService::copyable).toList());
        if (learned.isEmpty()) learned.add(ModAbilities.TELEKINESIS_ID);
        learned.sort(java.util.Comparator.comparing(ResourceLocation::toString));
        return learned;
    }

    static ResourceLocation power(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower().filter(e -> e.getValue().isUnlocked()).map(Map.Entry::getKey).orElse(null);
    }

    // ------------------------------------------------------------------
    // Near: attuning to whoever you are close to
    // ------------------------------------------------------------------

    /** The set the mimic is near replaces the last one. Channeling follows it only if it was on the near set. */
    private static void setNear(ServerPlayer player, Imprint imprint, boolean channel) {
        Memory memory = memory(player);
        boolean follow = memory.channel() != Memory.SELF && (channel || memory.channel() == -1 || memory.channeled() == null);
        store(player, new Memory(Optional.of(theirWay(player, imprint)), memory.kept(), follow ? -1 : memory.channel()));
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.attuned", name(imprint.power()),
                source(imprint)).withStyle(ChatFormatting.GOLD), true);
    }

    /** With whichever versions of its moves they've chosen, when it's a player it came from. */
    private static Imprint theirWay(ServerPlayer player, Imprint imprint) {
        if (imprint.origin().isEmpty() || !(player.serverLevel().getPlayerByUUID(imprint.origin().get()) instanceof ServerPlayer owner)
                || !imprint.power().equals(power(owner))) return imprint;
        return new Imprint(imprint.power(), imprint.name(), imprint.origin(), imprint.kind(), ways(owner, imprint.power()));
    }
    /** The versions of {@code power}'s moves {@code owner} does. */
    static List<String> ways(ServerPlayer owner, ResourceLocation power) {
        var learned = owner.getData(ModDataAttachments.SKILL_TREES).build(power.toString()).learned();
        return com.jayptucker.heroesevolved.skills.SkillCatalog.nodes(power.getPath()).stream().filter(n -> n.evolution() && learned.contains(n.id()))
                .map(com.jayptucker.heroesevolved.skills.SkillCatalog.Node::id).toList();
    }

    /** The versions of {@code power}'s moves {@code p} would do now: their own, or whoever's it is that they're being. */
    static List<String> waysOf(ServerPlayer p, ResourceLocation power) {
        if (ownsPower(p, power)) return ways(p, power);
        Loan loan = loan(p, power);
        if (loan != null) return loan.ways;
        Imprint being = isMimic(p) ? memory(p).channeled() : null;
        return being != null && being.power().equals(power) ? being.ways() : List.of();
    }

    private static Component source(Imprint imprint) {
        return imprint.name().isEmpty() ? Component.translatable("mimicry.heroesevolved.someone") : Component.literal(imprint.name());
    }

    /**
     * One step (five ticks) of attunement. Two seconds near someone with a power makes it yours: gold threads draw
     * tight between you as it builds. Public for tests.
     */
    public static void attune(ServerPlayer player) {
        if (!PowerRules.canAct(player)) { ATTUNES.remove(player.getUUID()); return; }
        boolean quick = SkillTreeService.has(player, MimicSkills.OPEN_MIND);
        double range = quick ? OPEN_MIND_RANGE : ATTUNE_RANGE;
        LivingEntity nearest = null;
        Imprint found = null;
        double best = range * range;
        for (LivingEntity other : player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range),
                e -> e != player && Targeting.reachSqr(e, player) <= range * range && (quick || player.hasLineOfSight(e)))) {
            double distance = other.distanceToSqr(player);
            if (distance >= best) continue;
            Imprint imprint = imprintOf(player, other);
            if (imprint == null) continue;
            best = distance;
            nearest = other;
            found = imprint;
        }
        Memory memory = memory(player);
        Imprint candidate = found;
        // Nothing to feel: no one near, the one you're already near, or someone whose set you already keep.
        if (candidate == null || candidate.same(memory.near().orElse(null)) || memory.kept().stream().anyMatch(candidate::same)) {
            ATTUNES.remove(player.getUUID());
            return;
        }
        Attune attune = ATTUNES.computeIfAbsent(player.getUUID(), id -> new Attune());
        if (!nearest.getUUID().equals(attune.source)) { attune.source = nearest.getUUID(); attune.ticks = 0; }
        // Open Mind feels a power in one second instead of two.
        attune.ticks += com.jayptucker.heroesevolved.combat.Supercharge.surged(player) ? ATTUNE_TICKS
                : quick ? 10 : 5;
        float progress = Math.min(1, attune.ticks / (float) ATTUNE_TICKS);
        if (attune.ticks % 10 == 5) MimicVisuals.attuning(player, nearest, found.power(), progress);
        if (attune.ticks < ATTUNE_TICKS) return;
        ATTUNES.remove(player.getUUID());
        setNear(player, found, false);
        MimicVisuals.imprint(player, nearest, found.power(), false);
    }

    // ------------------------------------------------------------------
    // Kept: touch someone to keep their set
    // ------------------------------------------------------------------

    /**
     * A hit or an empty-hand touch: below Level 6 it attunes at once; from 6 it keeps the set, and channels it. When the
     * memory is full nothing kept is pushed out: the set waits in the near place, channeled so it can be tried, and the
     * empath picks on the wheel which kept set it replaces ({@link #save}).
     */
    public static boolean touch(ServerPlayer player, LivingEntity target) {
        if (!isMimic(player) || !PowerRules.canAct(player) || MetEveryone.quiet(player)) return false;
        Imprint imprint = imprintOf(player, target);
        if (imprint == null) return false;
        long now = player.serverLevel().getGameTime();
        Touch last = LAST_TOUCH.get(player.getUUID());
        if (last != null && last.target().equals(target.getUUID()) && now - last.at() < 10) return true;
        LAST_TOUCH.put(player.getUUID(), new Touch(target.getUUID(), now));
        int capacity = keepCapacity(player);
        if (capacity == 0) setNear(player, imprint, true);
        else keep(player, imprint, capacity);
        MimicVisuals.imprint(player, target, imprint.power(), true);
        return true;
    }

    /** What {@code target} has is theirs too now, if it's got anything: whoever they're being, they go on being. */
    static boolean meet(ServerPlayer player, LivingEntity target) {
        Imprint imprint = isMimic(player) && !MetEveryone.quiet(player) ? imprintOf(player, target) : null;
        if (imprint == null) return false;
        int capacity = keepCapacity(player);
        if (capacity == 0) setNear(player, imprint, false); else keep(player, imprint, capacity);
        MimicVisuals.imprint(player, target, imprint.power(), false);
        return true;
    }

    /** One of the ones they carry that's with a friend for now: they haven't got it till it's back. */
    private record Out(ResourceLocation power, long until) {}
    private static final Map<UUID, Out> OUT = new HashMap<>();
    static void lentOut(ServerPlayer player, ResourceLocation power, int ticks) { OUT.put(player.getUUID(), new Out(power, clock(player) + ticks)); }
    static boolean out(ServerPlayer player, ResourceLocation power) { Out o = OUT.get(player.getUUID()); return o != null && o.power.equals(power) && clock(player) < o.until; }
    /** The one they'd lend a friend: whoever they were last, or else the last they kept. */
    static Imprint lendable(ServerPlayer player) {
        List<Imprint> slots = memory(player).slots().stream().filter(i -> !out(player, i.power())).toList();
        Imprint last = LAST_BEEN.get(player.getUUID());
        for (Imprint i : slots) if (i.same(last)) return i;
        return slots.isEmpty() ? null : slots.getLast();
    }

    /**
     * Keeps {@code imprint} and channels it, if there is room (or it is kept already). With the memory full it is offered
     * instead: it fills the near place, channeled, and the empath is told how to keep it in place of a kept set.
     * Returns whether it was kept.
     */
    private static boolean keep(ServerPlayer player, Imprint met, int capacity) {
        Memory memory = memory(player);
        Imprint imprint = theirWay(player, met);
        List<Imprint> kept = new ArrayList<>(memory.kept());
        boolean already = kept.removeIf(imprint::same);
        if (!already && kept.size() >= capacity) {
            setNear(player, imprint, true);
            player.displayClientMessage(Component.translatable("mimicry.heroesevolved.full", name(imprint.power()),
                    Component.keybind("key.heroesevolved.memory_wheel")).withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        kept.add(imprint);
        // A kept set no longer needs the near place.
        Optional<Imprint> near = memory.near().filter(n -> !n.same(imprint));
        // Themselves, they stay themselves: they've somebody new to be.
        store(player, new Memory(near, List.copyOf(kept), memory.channel() == Memory.SELF ? Memory.SELF : kept.size() - 1));
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.kept", name(imprint.power()), source(imprint))
                .withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    /**
     * From the memory wheel: keeps the set the empath is near in wheel slot {@code slot}. On a kept set it takes that
     * set's place (the empath chose to let it go); past the kept sets it fills an empty place, if there is one. The near
     * place empties, and whatever was channeled stays channeled (the new set, if it was the near one or the one it
     * replaced). Free: it changes what is carried, not what is channeled.
     */
    public static boolean save(ServerPlayer player, int slot) {
        if (!isMimic(player) || com.jayptucker.heroesevolved.telepathy.PossessionService.locked(player)) return false;
        Memory memory = memory(player);
        Imprint near = memory.near().orElse(null);
        int capacity = keepCapacity(player);
        if (near == null || capacity == 0 || memory.kept().stream().anyMatch(near::same)) return false;
        Imprint channeled = memory.channeled();
        List<Imprint> kept = new ArrayList<>(memory.kept());
        int index = slot - 1;
        Imprint gone = null;
        if (index >= 0 && index < kept.size()) gone = kept.set(index, near);
        else if (kept.size() < capacity) { kept.add(near); index = kept.size() - 1; }
        else return false;
        int channel = channeled != null && (channeled == near || channeled == gone) ? index : memory.channel();
        store(player, new Memory(Optional.empty(), List.copyOf(kept), channel));
        MimicVisuals.shift(player, near.power());
        player.displayClientMessage((gone == null
                ? Component.translatable("mimicry.heroesevolved.kept", name(near.power()), source(near))
                : Component.translatable("mimicry.heroesevolved.kept_instead", name(near.power()), source(near), name(gone.power())))
                .withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    /**
     * Fits the memory to what the empath can keep now (an update that made it smaller, or a Level taken away by an
     * admin), on login: the oldest kept sets go, never the channeled one unless nothing can be kept. Not on a tick, since
     * {@link #remember} keeps sets as if at a tier's level for tests and commands. Public for tests.
     */
    public static void fit(ServerPlayer player) {
        Memory memory = memory(player);
        int capacity = keepCapacity(player);
        if (memory.kept().size() <= capacity) return;
        Imprint channeled = memory.channeled();
        List<Imprint> kept = new ArrayList<>(memory.kept());
        while (kept.size() > capacity) kept.remove(kept.getFirst() == channeled && kept.size() > 1 ? 1 : 0);
        int channel = channeled == null ? memory.channel() : kept.indexOf(channeled);
        store(player, new Memory(memory.near(), List.copyOf(kept), channel));
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.slipped", capacity), true);
    }

    @SubscribeEvent public static void attack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof LivingEntity target)
            touch(player, target);
    }

    @SubscribeEvent public static void interact(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        // An empty hand, not sneaking (sneak + use is a carry).
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || !player.getMainHandItem().isEmpty() || player.isShiftKeyDown()
                || !(event.getTarget() instanceof LivingEntity target)) return;
        if (touch(player, target)) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
    }

    // ------------------------------------------------------------------
    // The memory wheel
    // ------------------------------------------------------------------

    /**
     * Channels the set in wheel slot {@code slot} (the near set first, then the kept ones). It costs a little stamina
     * ({@link #switchCost}), taken without pausing recovery; with too little the switch is refused.
     */
    public static boolean choose(ServerPlayer player, int slot) {
        if (!isMimic(player) || MetEveryone.quiet(player) || com.jayptucker.heroesevolved.telepathy.PossessionService.locked(player)) return false;
        Memory memory = memory(player);
        List<Imprint> slots = memory.slots();
        if (slot < 0 || slot >= slots.size() || slot == memory.selectedSlot()) return false;
        if (out(player, slots.get(slot).power())) {
            player.displayClientMessage(Component.translatable("mimicry.heroesevolved.lent_out", name(slots.get(slot).power())).withStyle(ChatFormatting.RED), true);
            return false;
        }
        long now = player.serverLevel().getGameTime();
        Long last = LAST_SWITCH.get(player.getUUID());
        if (last != null && now - last < 6) return false;
        double cost = switchCost(player);
        if (!PlayerEnergyService.spend(player, cost)) {
            PlayerEnergyService.refused(player);
            player.displayClientMessage(Component.translatable("mimicry.heroesevolved.switch_refused",
                    stamina(cost), PlayerEnergyService.getEnergy(player)).withStyle(ChatFormatting.RED), true);
            return false;
        }
        LAST_SWITCH.put(player.getUUID(), now);
        int channel = memory.near().isPresent() ? slot - 1 : slot;
        store(player, new Memory(memory.near(), memory.kept(), channel));
        Imprint chosen = slots.get(slot);
        Imprint was = LAST_BEEN.put(player.getUUID(), chosen);
        if (was != null && !was.same(chosen)) BEFORE.put(player.getUUID(), was);
        MimicVisuals.shift(player, chosen.power());
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.channeling", name(chosen.power()), source(chosen))
                .withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    private static final Map<UUID, Imprint> LAST_BEEN = new HashMap<>();

    /** You: the middle of the wheel. Being yourself costs nothing. */
    public static boolean beYourself(ServerPlayer player) {
        if (com.jayptucker.heroesevolved.telepathy.PossessionService.locked(player)) return false;
        Loan keys = keys(player);
        if (keys != null) { letGo(player); keys.away = true; sync(player); return true; }
        if (!isMimic(player)) return false;
        Memory memory = memory(player);
        if (memory.channel() == Memory.SELF) return false;
        Imprint was = memory.channeled();
        if (was != null) LAST_BEEN.put(player.getUUID(), was);
        store(player, new Memory(memory.near(), memory.kept(), Memory.SELF));
        MimicVisuals.shift(player, ModAbilities.MIMICRY_ID);
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.yourself").withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    /** A tap of the memory key: between you, and whoever you were last. */
    public static boolean swap(ServerPlayer player) {
        Loan lent = lent(player);
        if (lent != null && lent.away) { letGo(player); lent.away = false; sync(player); return true; }
        if (lent != null || channel(player) != null) return beYourself(player);
        if (!isMimic(player)) return false;
        List<Imprint> slots = memory(player).slots();
        Imprint last = LAST_BEEN.get(player.getUUID());
        for (int i = 0; i < slots.size(); i++) if (slots.get(i).same(last)) return choose(player, i);
        if (!slots.isEmpty()) return choose(player, 0);
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.empty"), true);
        return false;
    }

    /** What switching sets costs this mimic: the table's {@link #SWITCH} entry, half with Light Heart. */
    public static double switchCost(ServerPlayer player) {
        double cost = com.jayptucker.heroesevolved.ability.PowerBalance.energy(SWITCH, SWITCH_BASE);
        return SkillTreeService.has(player, MimicSkills.LIGHT_HEART) ? cost * LIGHT_HEART_SHARE : cost;
    }

    /** A stamina amount as the player reads it: "5", "2.5". */
    static String stamina(double amount) {
        return amount == Math.rint(amount) ? String.valueOf((long) amount) : String.format(java.util.Locale.ROOT, "%.1f", amount);
    }

    /** Lets a kept set go (the near set can't be forgotten: it is whoever you are next to). */
    public static boolean forgetSlot(ServerPlayer player, int slot) {
        if (com.jayptucker.heroesevolved.telepathy.PossessionService.locked(player)) return false;
        Memory memory = memory(player);
        int index = memory.near().isPresent() ? slot - 1 : slot;
        if (index < 0 || index >= memory.kept().size()) return false;
        List<Imprint> kept = new ArrayList<>(memory.kept());
        Imprint gone = kept.remove(index);
        int channel = memory.channel() == index ? -1 : memory.channel() > index ? memory.channel() - 1 : memory.channel();
        store(player, new Memory(memory.near(), List.copyOf(kept), channel));
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.forgot", name(gone.power())), true);
        return true;
    }

    /** Steps the channel through the sets carried (for older callers and overexertion). */
    public static boolean recall(ServerPlayer player, int step) {
        Memory memory = memory(player);
        List<Imprint> slots = memory.slots();
        if (slots.isEmpty()) {
            player.displayClientMessage(Component.translatable("mimicry.heroesevolved.empty"), true);
            return false;
        }
        int slot = Math.floorMod(Math.max(0, memory.selectedSlot()) + step, slots.size());
        int channel = memory.near().isPresent() ? slot - 1 : slot;
        store(player, new Memory(memory.near(), memory.kept(), channel));
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.channeling", name(slots.get(slot).power()),
                source(slots.get(slot))).withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    /** Sends the memory to its owner's wheel, and refreshes their ability names (Echoes show the copied abilities). */
    public static void sync(ServerPlayer player) {
        if (player.connection == null) return;
        DIRTY.remove(player.getUUID());
        Memory memory = memory(player);
        List<com.jayptucker.heroesevolved.network.MimicMemoryPayload.Slot> slots = new ArrayList<>();
        memory.near().ifPresent(n -> slots.add(slot(n, false)));
        for (Imprint kept : memory.kept()) slots.add(slot(kept, true));
        List<com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other> others = others(player);
        OTHERS_SEEN.put(player.getUUID(), signature(others));
        Loan lent = lent(player);
        PacketDistributor.sendToPlayer(player, new com.jayptucker.heroesevolved.network.MimicMemoryPayload(List.copyOf(slots),
                memory.channeled() == null ? -1 : memory.selectedSlot(), keepCapacity(player), PlayerProgressionService.getPowerLevel(player), others,
                lent == null ? "" : lent.power.getPath(), lent != null && !lent.away));
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(player);
        // Switching away from a borrowed Hydrokinesis takes its water (and any octopus arms) with it.
        com.jayptucker.heroesevolved.hydro.HydroService.powerChanged(player);
    }

    /** A set as the wheel shows it: whose it is. */
    private static com.jayptucker.heroesevolved.network.MimicMemoryPayload.Slot slot(Imprint imprint, boolean kept) {
        return new com.jayptucker.heroesevolved.network.MimicMemoryPayload.Slot(imprint.power().getPath(), imprint.name(),
                imprint.kind(), kept, imprint.origin().map(UUID::toString).orElse(""));
    }

    /** Asks for a sync soon (the move they'd copy has changed): at most four a second, from {@link #tick}. */
    public static void syncSoon(ServerPlayer player) { DIRTY.add(player.getUUID()); }

    /**
     * Who the wheel offers besides what is carried: from Level {@link #PICK_LEVEL}, everyone with a power within
     * {@link #PICK_RANGE} blocks (nearest first, at most eight) to keep by choice; while they're remembering
     * ({@code MimicSkills.remember}), everybody they ever learned from.
     */
    public static List<com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other> others(ServerPlayer player) {
        List<com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other> others = new ArrayList<>();
        if (!isMimic(player)) return others;
        int own = PlayerProgressionService.getPowerLevel(player);
        Memory memory = memory(player);
        if (MimicSkills.remembering(player)) {
            for (ResourceLocation power : Met.everybody(player))
                others.add(new com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other(power.getPath(), "", "memory", "", true));
            return others;
        }
        if (own >= PICK_LEVEL) {
            double range = PICK_RANGE;
            List<LivingEntity> near = new ArrayList<>(player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                    player.getBoundingBox().inflate(range), e -> e != player && Targeting.reachSqr(e, player) <= range * range));
            near.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(player)));
            for (LivingEntity other : near) {
                if (others.size() >= 8) break;
                Imprint imprint = imprintOf(player, other);
                if (imprint == null || memory.kept().stream().anyMatch(imprint::same)) continue;
                others.add(new com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other(imprint.power().getPath(), imprint.name(),
                        imprint.kind(), other.getUUID().toString(), false));
            }
        }
        return others;
    }

    private static String signature(List<com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other> others) {
        StringBuilder out = new StringBuilder();
        for (var other : others) out.append(other.power()).append('/').append(other.origin()).append(';');
        return out.toString();
    }

    /**
     * From the wheel at Level {@link #PICK_LEVEL}: keeps the set of the person with id {@code target}, if they
     * are still within reach, as a touch would (offered in the near place when the memory is full).
     */
    public static boolean pick(ServerPlayer player, UUID target) {
        if (!isMimic(player) || !PowerRules.canAct(player) || com.jayptucker.heroesevolved.telepathy.PossessionService.locked(player)
                || PlayerProgressionService.getPowerLevel(player) < PICK_LEVEL) return false;
        net.minecraft.world.entity.Entity entity = player.serverLevel().getEntity(target);
        double range = PICK_RANGE + 2;
        if (!(entity instanceof LivingEntity living) || living.distanceToSqr(player) > range * range) return false;
        Imprint imprint = imprintOf(player, living);
        if (imprint == null) return false;
        keep(player, imprint, keepCapacity(player));
        MimicVisuals.imprint(player, living, imprint.power(), true);
        return true;
    }

    /**
     * I Remember You, chosen from the wheel: for {@link #REMEMBERED} ticks they're somebody they learned from once, who needn't be here.
     * Once a day.
     */
    public static boolean recallSet(ServerPlayer player, ResourceLocation power) {
        if (!isMimic(player) || !PowerRules.canAct(player) || MetEveryone.quiet(player) || com.jayptucker.heroesevolved.telepathy.PossessionService.locked(player)
                || !MimicSkills.remembering(player) || !Met.everybody(player).contains(power)) return false;
        MimicSkills.remembered(player);
        Met.recalledToday(player);
        lend(player, power, List.of(), REMEMBERED, true);
        MimicVisuals.shift(player, power);
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.recalled", name(power)).withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    /** The copied ability an Echo shows in menus (its name and icon), or null when nothing is channeled. */
    public static AbilityActionDefinition shown(ServerPlayer player, AbilityAction echo) {
        if (echo.definition().id().getPath().equals(MimicMoves.Move.COPY.key)) return Copies.showing(player);
        AbilitySlot slot = ECHO_SLOTS.get(echo.definition().id());
        ResourceLocation power = slot == null ? null : channel(player);
        Ability ability = power == null ? null : AbilityRegistry.ABILITIES.get(power);
        AbilityAction copied = ability == null ? null : ability.actions().get(slot);
        return copied == null ? null : copied.definition();
    }

    // ------------------------------------------------------------------
    // Echoes: performing the channeled set's abilities
    // ------------------------------------------------------------------

    /** Flight's native ownership gates also accept this narrowly scoped, transient borrowed session. */
    public static boolean isBorrowingFlight(ServerPlayer player) {
        if (player.isRemoved() || !PowerRules.canAct(player)
                || !channels(player, ModAbilities.FLIGHT_ID)) return false;
        if (ModAbilities.FLIGHT_ID.equals(INVOKING.get(player.getUUID()))) return true;
        Borrowing state = BORROWING.get(player.getUUID());
        return state != null && state.player == player && state.level == player.serverLevel() && state.flight
                && (FlightService.hasActiveSession(player) || DiveBombService.isDiving(player)
                    || FlightDynamicsService.isCharging(player) || com.jayptucker.heroesevolved.flight.FlightMoves.drives(player));
    }

    /** Authorizes fire channels only during an Echo call or its still-current borrowed session. */
    public static boolean isBorrowingPyrokinesis(ServerPlayer player) {
        if (player.isRemoved() || !PowerRules.canAct(player)
                || !channels(player, ModAbilities.PYROKINESIS_ID)) return false;
        if (ModAbilities.PYROKINESIS_ID.equals(INVOKING.get(player.getUUID()))) return true;
        Borrowing state = BORROWING.get(player.getUUID());
        return state != null && state.player == player && state.level == player.serverLevel()
                && state.used.containsKey(ModAbilities.PYROKINESIS_ID);
    }

    /** Fade can be sustained by the real Echo session without claiming Invisibility ownership. */
    public static boolean isBorrowingInvisibility(ServerPlayer player) {
        if (player.isRemoved() || !PowerRules.canAct(player)
                || !channels(player, ModAbilities.INVISIBILITY_ID)) return false;
        if (ModAbilities.INVISIBILITY_ID.equals(INVOKING.get(player.getUUID()))) return true;
        Borrowing state = BORROWING.get(player.getUUID());
        return state != null && state.player == player && state.level == player.serverLevel()
                && state.used.containsKey(ModAbilities.INVISIBILITY_ID);
    }

    /** Authorizes a Cryokinesis channel or ride only within its real borrowed Echo session. */
    public static boolean isBorrowingCryokinesis(ServerPlayer player) {
        if (player.isRemoved() || !PowerRules.canAct(player)
                || !channels(player, ModAbilities.CRYOKINESIS_ID)) return false;
        if (ModAbilities.CRYOKINESIS_ID.equals(INVOKING.get(player.getUUID()))) return true;
        Borrowing state = BORROWING.get(player.getUUID());
        return state != null && state.player == player && state.level == player.serverLevel()
                && state.used.containsKey(ModAbilities.CRYOKINESIS_ID);
    }

    public static boolean isBorrowingVibe(ServerPlayer player) {
        return isBorrowingConstructPower(player, ModAbilities.VIBE_ID);
    }

    public static boolean isBorrowingMatterAssembly(ServerPlayer player) {
        return isBorrowingConstructPower(player, ModAbilities.MATTER_ASSEMBLY_ID);
    }

    /** An Echo of Geokinesis: the lifted rocks and the earthworks are kept while the session lasts. */
    public static boolean isBorrowingDensity(ServerPlayer player) {
        return isBorrowingConstructPower(player, ModAbilities.PHASING_ID);
    }

    /**
     * The one question every power's ownership gate asks for an empath: is {@code player} using {@code power} through a
     * real Echo right now (inside the call, or in the session it started while the set is still channeled)? A power
     * whose upkeep ends a held move when its user doesn't own it ("is this a speedster?", "is this a singer?") asks
     * this too, or the move ends the tick after an Echo starts it (December 2026: Superspeed's run, Space-Time's
     * fields, Sonic's notes and walls, Flame Flight and the form wheel all did).
     */
    public static boolean isBorrowing(ServerPlayer player, ResourceLocation power) {
        return isBorrowingConstructPower(player, power);
    }

    /**
     * Whether an empath carries a set of {@code power} (near or kept), channeled or not: what a power's own resource or
     * record (Charge, Rewind's history) is kept for, so it is there when the set is channeled.
     */
    public static boolean carries(ServerPlayer player, ResourceLocation power) {
        return isMimic(player) && memory(player).powers().contains(power);
    }

    /** Only a real Echo invocation or its still-selected session authorizes these constructs. */
    private static boolean isBorrowingConstructPower(ServerPlayer player, ResourceLocation power) {
        // Stopped time doesn't end what is borrowed, as it doesn't end its owner's: an empath holding a borrowed field
        // when another traveller stops time over them once lost it on the spot (December 2026).
        if (player.isRemoved() || !PowerRules.canActHeldInTime(player)
                || com.jayptucker.heroesevolved.expansion.ExpansionSkills.preserved(player)
                || !channels(player, power)) return false;
        if (power.equals(INVOKING.get(player.getUUID())) || loan(player, power) instanceof Loan l && l.standing) return true;
        Borrowing state = BORROWING.get(player.getUUID());
        return state != null && state.player == player && state.level == player.serverLevel()
                && state.used.containsKey(power);
    }

    static <T> T invoke(EchoCast cast, Supplier<T> operation) {
        UUID id = cast.context.player().getUUID();
        ResourceLocation previous = INVOKING.put(id, cast.context.abilityId());
        AbilityUseContext previousCast = CASTING.put(id, cast.context);
        try { return operation.get(); }
        finally {
            if (previous == null) INVOKING.remove(id); else INVOKING.put(id, previous);
            if (previousCast == null) CASTING.remove(id); else CASTING.put(id, previousCast);
        }
    }

    private static EchoCast selected(AbilityUseContext c, AbilitySlot slot) {
        if (c.player().isRemoved() || !PowerRules.canAct(c.player())) return null;
        ResourceLocation power = channel(c.player());
        Ability ability = !copyable(power) ? null : AbilityRegistry.ABILITIES.get(power);
        AbilityAction action = ability == null ? null : ability.actions().get(slot);
        if (action == null || echoLock(c.player(), power, action) > 0) return null;
        return cast(c, power, action);
    }

    /**
     * One borrowed cast of {@code action}, as the copied power's: it runs one tier below their own, or at it overcharged.
     */
    static EchoCast cast(AbilityUseContext c, ResourceLocation power, AbilityAction action) {
        int tier = borrowTier(c.player(), power);
        boolean charged = OVERCHARGED.contains(c.player().getUUID()), full = fullStrength(c.player());
        return new EchoCast(action, new AbilityUseContext(c.player(), power, full ? tier : Math.max(1, tier - 1), c.modifierHeld()), full, charged);
    }

    /** The same at whatever tier {@code c} already says: a move off a {@link Glimpse} ({@link Copies}). */
    static EchoCast copy(AbilityUseContext c, AbilityAction action) { return new EchoCast(action, c, fullStrength(c.player()), OVERCHARGED.contains(c.player().getUUID())); }
    /** What a copied move costs before the copy's tax: whatever its owner would pay, at the tier it runs at. */
    static int price(AbilityUseContext c, AbilityAction action) {
        AbilityAction priced = action.priced(c);
        return com.jayptucker.heroesevolved.ability.PowerBalance.energy(priced.definition().id(), priced.energyCost(c)) + priced.travelCost(c);
    }
    /** How long a copied move waits: its owner's, times the table's copy cooldown (or not, overcharged). */
    static int recovery(AbilityUseContext c, AbilityAction action) {
        AbilityAction priced = action.priced(c);
        double scale = OVERCHARGED.contains(c.player().getUUID()) ? 1 : com.jayptucker.heroesevolved.ability.PowerBalance.copyCooldown(ECHO_TAX);
        return (int) Math.ceil(com.jayptucker.heroesevolved.ability.PowerBalance.cooldown(priced.definition().id(), priced.cooldownTicks(c)) * scale - 1e-9);
    }
    /** Which of the five a borrowed key is, or null for any other action. */
    static AbilitySlot echoSlot(AbilityAction action) { return ECHO_SLOTS.get(action.definition().id()); }

    /**
     * The Level a copied move waits for, or 0 when it is open: the Level its own power opens it at, against theirs.
     */
    public static int echoLock(ServerPlayer player, ResourceLocation power, AbilityAction copied) {
        int needs = copied.definition().unlockLevel();
        int reach = borrowTier(player, power);
        return needs <= reach ? 0 : PowerLevels.levelForTier(needs);
    }

    /** The Level an Echo's copied move waits for now, or 0 when it is open or nothing is channeled (menus). */
    public static int echoLock(ServerPlayer player, AbilityAction echo) {
        AbilitySlot slot = ECHO_SLOTS.get(echo.definition().id());
        ResourceLocation power = slot == null ? null : channel(player);
        Ability ability = power == null ? null : AbilityRegistry.ABILITIES.get(power);
        AbilityAction copied = ability == null ? null : ability.actions().get(slot);
        return copied == null ? 0 : echoLock(player, power, copied);
    }

    /** The tier a borrowed power's moves are measured against: their own. */
    public static int borrowTier(ServerPlayer player, ResourceLocation power) { return PlayerProgressionService.getLevel(player); }

    /** Whether {@code power} is {@code player}'s own, awakened. */
    private static boolean ownsPower(ServerPlayer player, ResourceLocation power) {
        return power != null && com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(player).assignedPower()
                .filter(e -> e.getKey().equals(power) && e.getValue().isUnlocked()).isPresent();
    }

    /**
     * The Power Level that opens {@code power}'s "from Level N" features for {@code player}: their own, whoever's power it is. What a move
     * opens follows this, how strong it runs follows {@link #workingTier}. A borrowed Between Seconds read the borrowed tier here once, so
     * its speeds and Freeze opened a whole tier late.
     */
    public static int unlockLevel(ServerPlayer player, ResourceLocation power) { return PlayerProgressionService.getPowerLevel(player); }

    /** The tier {@link #unlockLevel} reaches. */
    public static int unlockTier(ServerPlayer player, ResourceLocation power) {
        return com.jayptucker.heroesevolved.progression.PowerLevels.tierFor(unlockLevel(player, power));
    }

    /**
     * The tier {@code power} works at for {@code player}, for anything that scales with it (December 2026): its owner's
     * own; for a borrower, the tier of the Echo being cast or the last one cast (one below the set's, or the set's own
     * when overcharged), so a held borrowed move keeps the strength it began with and is never stronger than the set
     * allows. Services that once read {@code PlayerProgressionService.getLevel} for a move an Echo can start ask this.
     */
    public static int workingTier(ServerPlayer player, ResourceLocation power) {
        if (!borrows(player) || ownsPower(player, power)) return PlayerProgressionService.getLevel(player);
        UUID id = player.getUUID();
        AbilityUseContext now = CASTING.get(id);
        if (now != null && power.equals(now.abilityId())) return now.abilityLevel();
        Borrowing state = BORROWING.get(id);
        AbilityUseContext last = state == null ? null : state.used.get(power);
        if (last != null) return last.abilityLevel();
        int tier = borrowTier(player, power);
        return fullStrength(player) ? tier : Math.max(1, tier - 1);
    }

    /** {@link #workingTier} as a Power Level (an owner's own; a borrower's, the first Level of their working tier). */
    public static int workingLevel(ServerPlayer player, ResourceLocation power) {
        if (!borrows(player) || ownsPower(player, power)) return PlayerProgressionService.getPowerLevel(player);
        return com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(workingTier(player, power));
    }

    /**
     * Whether the empath's next Echo runs at their own level rather than one below: their own Overcharge, or an
     * amplifier's Overcharge (its "thousand times" for an empath) while it lasts.
     */
    public static boolean fullStrength(ServerPlayer player) {
        return OVERCHARGED.contains(player.getUUID());
    }

    /**
     * The copy tax an Echo pays now: the table's ({@code copy_energy}), half of the extra with Light Heart, none when
     * Peter's Burden lifts it or Kindred Echo does near whoever the channeled set came from. An Echo never costs less
     * than its owner's move.
     */
    public static double copyTax(ServerPlayer player, ResourceLocation echo) {
        if (SkillTreeService.has(player, "empathic_mimicry_peters_burden") || kindred(player)) return 1;
        double tax = com.jayptucker.heroesevolved.ability.PowerBalance.copyEnergy(echo);
        return SkillTreeService.has(player, MimicSkills.LIGHT_HEART) ? 1 + (tax - 1) * LIGHT_HEART_SHARE : tax;
    }

    /** Kindred Echo: the empath has it and stands within {@link #KINDRED_RANGE} of whoever the channeled set came from. */
    public static boolean kindred(ServerPlayer player) {
        if (!SkillTreeService.has(player, MimicSkills.KINDRED_ECHO)) return false;
        Imprint imprint = memory(player).channeled();
        if (imprint == null || imprint.origin().isEmpty()) return false;
        net.minecraft.world.entity.Entity source = player.serverLevel().getEntity(imprint.origin().get());
        return source != null && source.isAlive() && source.distanceToSqr(player) <= KINDRED_RANGE * KINDRED_RANGE;
    }

    /** Echo releases retain their original action, power and level even if Recall changes the memory. */
    public static AbilityAction echo(int index, AbilitySlot copied, int unlock) {
        AbilityAction echo = echo("mimicry_echo_" + index, copied, unlock, (c, power, lock) -> lock > 0
                // A locked move stays a mystery: only the Level it opens at.
                ? Component.translatable("mimicry.heroesevolved.echo_locked", lock, name(power), PlayerProgressionService.getPowerLevel(c.player()))
                : Component.translatable("mimicry.heroesevolved.empty"));
        ECHOES.put(echo.definition().id(), echo);
        return echo;
    }

    /** What a borrowed key says when it finds nothing to perform: the power it would borrow (or null), and its lock. */
    @FunctionalInterface public interface EchoRefusal { Component say(AbilityUseContext c, ResourceLocation power, int lock); }

    /**
     * A borrowed key named {@code path}: it performs the {@code copied} slot of whatever power {@link #channel} names
     * (an empath's Echo), at that power's balanced cost and cooldown.
     */
    public static AbilityAction echo(String path, AbilitySlot copied, int unlock, EchoRefusal refusal) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path);
        ECHO_SLOTS.put(id, copied);
        AbilityActionDefinition definition = new AbilityActionDefinition(id, "action.heroesevolved." + path, unlock, 0, 0);
        return borrowed(definition, c -> selected(c, copied), true, c -> {
            ResourceLocation power = channel(c.player());
            Ability ability = !copyable(power) ? null : AbilityRegistry.ABILITIES.get(power);
            AbilityAction action = ability == null ? null : ability.actions().get(copied);
            return refusal.say(c, ability == null ? null : power, action == null ? 0 : echoLock(c.player(), power, action));
        });
    }

    /**
     * Whether {@code id} is a skill every holder of the power this player borrows has for free (Flight's Barrel Roll),
     * once their Level opens it.
     */
    public static boolean hasInnate(ServerPlayer player, String id) {
        ResourceLocation power = channel(player);
        return power != null && innate(player, power, id);
    }
    private static boolean innate(ServerPlayer player, ResourceLocation power, String id) {
        return com.jayptucker.heroesevolved.skills.SkillCatalog.innate(power.getPath(), id)
                && com.jayptucker.heroesevolved.skills.SkillCatalog.find(power.getPath(), id)
                .filter(n -> n.opens(PlayerProgressionService.getPowerLevel(player))).isPresent();
    }

    /**
     * Whether what they're borrowing now has skill {@code id}: one everybody with that power has, or a version of a move whoever they
     * learned it from had chosen. The second half of {@code SkillTreeService.has}, so a copied move that asks only that is done their way.
     */
    public static boolean has(ServerPlayer player, String id) {
        List<Loan> loans = LOANS.get(player.getUUID());
        if (loans != null) for (Loan l : loans) if (l.player == player && !l.away && (l.ways.contains(id) || innate(player, l.power, id))) return true;
        if (keys(player) != null || !isMimic(player)) return false;
        Imprint being = memory(player).channeled();
        return being != null && (being.ways().contains(id) || innate(player, being.power(), id));
    }

    /**
     * {@code action}, an innate skill's own, as this player casts it: their own power's as it is, a borrowed power's
     * through the borrowed wrapper, so it runs at the copy's tier and pays the copy tax like the keys beside it.
     */
    public static AbilityAction innate(ServerPlayer player, com.jayptucker.heroesevolved.skills.SkillCatalog.Node node, AbilityAction action) {
        ResourceLocation power = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, node.power());
        if (ownsPower(player, power) || !power.equals(channel(player))) return action;
        return borrowed(action.definition(), c -> c.player().isRemoved() || !PowerRules.canAct(c.player())
                        || !power.equals(channel(c.player())) || !hasInnate(c.player(), node.id()) ? null : cast(c, power, action),
                false, c -> Component.translatable("mimicry.heroesevolved.set_skill_elsewhere", node.name(), name(power)));
    }

    /**
     * One borrowed action: an Echo ({@code echo} true: the copied move's balanced cost and cooldown, which its own table
     * entry passes through) or an innate skill (its own definition, so the table scales it as its owner's). Both
     * pay the copy tax and wait the copy cooldown. {@code refusal} is what a press that finds nothing to perform says.
     */
    private static AbilityAction borrowed(AbilityActionDefinition definition, java.util.function.Function<AbilityUseContext, EchoCast> select,
                                          boolean echo, java.util.function.Function<AbilityUseContext, Component> refusal) {
        ResourceLocation id = definition.id();
        return new AbilityAction() {
            private EchoCast pressed(ServerPlayer player) {
                Borrowing state = BORROWING.get(player.getUUID());
                if (state != null && state.player != player) {
                    forget(state.player);
                    return null;
                }
                return state == null ? null : state.pressed.get(id);
            }
            @Override public AbilityActionDefinition definition() { return definition; }
            @Override public boolean canUse(AbilityUseContext c) {
                EchoCast cast = select.apply(c);
                if (cast == null) {
                    c.player().displayClientMessage(refusal.apply(c), true);
                    return false;
                }
                return pressed(c.player()) == null && invoke(cast, () -> cast.action.canUse(cast.context));
            }
            @Override public int energyCost(AbilityUseContext c) {
                EchoCast cast = select.apply(c);
                if (cast == null) return 0;
                // An Echo: the copied move's balanced cost (the Echo's own table entry passes it through), times the
                // copy tax. An innate skill: its own cost times the tax (the table then scales it as its owner's).
                AbilityAction priced = cast.action.priced(cast.context);
                int cost = echo ? com.jayptucker.heroesevolved.ability.PowerBalance.energy(priced.definition().id(), priced.energyCost(cast.context))
                        + priced.travelCost(cast.context) : cast.action.energyCost(cast.context);
                double tax = echo && InStep.due(c.player(), cast.action.definition().id().getPath()) ? 1 : copyTax(c.player(), ECHO_TAX);
                return (int) Math.ceil(cost * tax - 1e-9);
            }
            @Override public int travelCost(AbilityUseContext c) {
                if (echo) return 0;
                EchoCast cast = select.apply(c);
                return cast == null ? 0 : invoke(cast, () -> cast.action.travelCost(cast.context));
            }
            @Override public int cooldownTicks(AbilityUseContext c) {
                EchoCast cast = pressed(c.player());
                if (cast == null) cast = select.apply(c);
                if (cast == null) return 20;
                // The copied move's balanced cooldown, times the table's copy_cooldown; an overcharged one waits only as
                // long as its owner's move.
                double scale = cast.charged ? 1 : com.jayptucker.heroesevolved.ability.PowerBalance.copyCooldown(ECHO_TAX);
                AbilityAction priced = cast.action.priced(cast.context);
                int ticks = echo ? com.jayptucker.heroesevolved.ability.PowerBalance.cooldown(priced.definition().id(),
                        priced.cooldownTicks(cast.context)) : cast.action.cooldownTicks(cast.context);
                return (int) Math.ceil(ticks * scale - 1e-9);
            }
            @Override public AbilityActivationResult activate(AbilityUseContext c) {
                EchoCast cast = select.apply(c);
                if (cast == null || pressed(c.player()) != null
                        || !invoke(cast, () -> cast.action.canUse(cast.context))) return AbilityActivationResult.REJECTED;
                AbilityActivationResult result = invoke(cast, () -> cast.action.activate(cast.context));
                if (result != AbilityActivationResult.SUCCESS) return result;
                if (cast.charged) OVERCHARGED.remove(c.player().getUUID());
                Borrowing state = BORROWING.computeIfAbsent(c.player().getUUID(), ignored -> new Borrowing(c.player()));
                state.pressed.put(id, cast);
                state.used.put(cast.context.abilityId(), cast.context);
                if (cast.context.abilityId().equals(ModAbilities.FLIGHT_ID)) state.flight = true;
                return result;
            }
            @Override public void release(AbilityUseContext c) {
                Borrowing state = BORROWING.get(c.player().getUUID());
                EchoCast cast = state == null ? null : state.pressed.remove(id);
                if (cast != null) invoke(cast, () -> { cast.action.release(cast.context); return true; });
            }
            // A copied move that ends (or chains) on a second press asks its own question: Freeze, Between
            // Seconds, Blitz's chain, Flame Flight's landing, a ride or a prison. Without it the second press of an
            // Echo fell through to the cooldown and the held move ran on, paid for every second.
            @Override public boolean deactivateOnPress(AbilityUseContext c) {
                EchoCast cast = pressed(c.player());
                if (cast == null) cast = select.apply(c);
                if (cast == null) return false;
                EchoCast held = cast;
                return invoke(held, () -> held.action.deactivateOnPress(held.context));
            }
            @Override public boolean followUp(AbilityUseContext c) {
                EchoCast cast = select.apply(c);
                return cast != null && invoke(cast, () -> cast.action.followUp(cast.context));
            }
            @Override public boolean deactivate(AbilityUseContext c) {
                EchoCast cast = pressed(c.player());
                if (cast == null) cast = select.apply(c);
                if (cast == null) return false;
                EchoCast original = cast;
                AbilityUseContext ending = new AbilityUseContext(c.player(), cast.context.abilityId(), cast.context.abilityLevel(), true);
                boolean stopped = invoke(original, () -> original.action.deactivate(ending));
                if (stopped) {
                    Borrowing state = BORROWING.get(c.player().getUUID());
                    if (state != null) state.pressed.remove(id);
                }
                return stopped;
            }
        };
    }

    // ---- What Copies plays: a move off a glimpse, on a loan of its power

    /** Performs {@code cast} under {@code key}: false if it wouldn't go. */
    static boolean perform(ServerPlayer player, ResourceLocation key, EchoCast cast) {
        if (!invoke(cast, () -> cast.action.canUse(cast.context))
                || invoke(cast, () -> cast.action.activate(cast.context)) != AbilityActivationResult.SUCCESS) return false;
        if (cast.charged) OVERCHARGED.remove(player.getUUID());
        Borrowing state = BORROWING.computeIfAbsent(player.getUUID(), ignored -> new Borrowing(player));
        state.pressed.put(key, cast);
        state.used.put(cast.context.abilityId(), cast.context);
        if (cast.context.abilityId().equals(ModAbilities.FLIGHT_ID)) state.flight = true;
        return true;
    }
    static boolean down(ServerPlayer player, ResourceLocation key) {
        Borrowing state = BORROWING.get(player.getUUID());
        return state != null && state.player == player && state.pressed.containsKey(key);
    }
    static void lift(ServerPlayer player, ResourceLocation key) {
        Borrowing state = BORROWING.get(player.getUUID());
        EchoCast cast = state == null || state.player != player ? null : state.pressed.remove(key);
        if (cast != null) invoke(cast, () -> { cast.action.release(cast.context); return true; });
    }

    private static void memoryChanging(ServerPlayer player, ResourceLocation next) {
        Borrowing state = BORROWING.get(player.getUUID());
        if (state == null || !state.flight || ModAbilities.FLIGHT_ID.equals(next)) return;
        if (loan(player, ModAbilities.FLIGHT_ID) != null) return;
        // A borrowed toggle cannot be stockpiled while channeling a different remembered power.
        state.flight = false;
        FlightService.stopForPowerRemoval(player);
        DiveBombService.forget(player);
        com.jayptucker.heroesevolved.flight.FlightMoves.forget(player);
        com.jayptucker.heroesevolved.network.FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    /** Also handles attachment changes by commands or other mods, and does not depend on being in the player list. */
    public static void tickBorrowed(ServerPlayer player) {
        Borrowing state = BORROWING.get(player.getUUID());
        if (state == null) return;
        if (state.player != player || player.isRemoved() || state.level != player.serverLevel()
                || !borrows(player) || !PowerRules.canAct(player)) {
            forget(state.player);
            return;
        }
        memoryChanging(player, channel(player));
        if (!FlightService.hasActiveSession(player) && !DiveBombService.isDiving(player)
                && !FlightDynamicsService.isCharging(player) && !com.jayptucker.heroesevolved.flight.FlightMoves.drives(player)) state.flight = false;
    }

    /** Overexertion scrambles which memory answers. */
    public static void overload(ServerPlayer player) {
        List<Imprint> slots = memory(player).slots();
        if (!slots.isEmpty()) recall(player, 1 + player.getRandom().nextInt(slots.size()));
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0, false, false, true));
    }

    /** How far a dormant empath feels powers, and how far their awakening reaches for one to copy. */
    public static final double AWAKENING_REACH = 24;

    /**
     * A dormant empath already feels the powers round them (once a second, from {@code AwakeningService.tick}): the
     * nearest within {@link #AWAKENING_REACH} becomes the set they are near, quietly, so the awakening can take the shape
     * of the last one they were near even when nobody with a power is there when it happens.
     */
    public static void feel(ServerPlayer player) {
        Imprint found = nearest(player, imprint -> true);
        if (found == null) return;
        Memory memory = memory(player);
        if (found.same(memory.near().orElse(null))) return;
        store(player, new Memory(Optional.of(found), memory.kept(), memory.channel()));
    }

    /** The nearest power within {@link #AWAKENING_REACH} that {@code wanted} accepts, or null. */
    private static Imprint nearest(ServerPlayer player, java.util.function.Predicate<Imprint> wanted) {
        Imprint found = null;
        double best = AWAKENING_REACH * AWAKENING_REACH;
        for (LivingEntity other : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(AWAKENING_REACH), e -> e != player)) {
            double distance = other.distanceToSqr(player);
            if (distance > best) continue;
            Imprint imprint = imprintOf(player, other);
            if (imprint == null || !wanted.test(imprint)) continue;
            best = distance;
            found = imprint;
        }
        return found;
    }

    /**
     * The power an awakening empath copies (December 2026): whoever is nearest with one, or the last one they were near,
     * as long as {@code usable} says that power could act here. The empath is attuned to it, so they carry it after.
     * Null when there is nothing to copy.
     */
    public static Imprint awakeningCopy(ServerPlayer player, java.util.function.Predicate<String> usable) {
        Imprint found = nearest(player, imprint -> usable.test(imprint.power().getPath()));
        if (found == null) {
            Imprint last = memory(player).near().orElse(null);
            if (last != null && copyable(last.power()) && usable.test(last.power().getPath())) found = last;
        }
        if (found != null) setNear(player, found, true);
        return found;
    }

    /** The awakening attunes to whoever is nearest with a power. */
    public static void awaken(ServerPlayer player) {
        LivingEntity nearest = null;
        Imprint found = null;
        for (LivingEntity other : player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(24),
                e -> e != player)) {
            Imprint imprint = imprintOf(player, other);
            if (imprint != null && (nearest == null || other.distanceToSqr(player) < nearest.distanceToSqr(player))) {
                nearest = other;
                found = imprint;
            }
        }
        if (found != null) {
            setNear(player, found, true);
            MimicVisuals.imprint(player, nearest, found.power(), false);
        }
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.awakened").withStyle(ChatFormatting.GOLD), false);
    }

    // ------------------------------------------------------------------
    // Skill tree
    // ------------------------------------------------------------------

    /** Arms Overcharge: the next Echo runs at the empath's full level. */
    static void overcharge(ServerPlayer p) { OVERCHARGED.add(p.getUUID()); }

    /** Whether the next Echo is overcharged (for tests). */
    public static boolean overcharged(ServerPlayer p) { return OVERCHARGED.contains(p.getUUID()); }

    // ------------------------------------------------------------------
    // Passive: empathy
    // ------------------------------------------------------------------

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        tickLoans();
        for (Borrowing state : List.copyOf(BORROWING.values())) tickBorrowed(state.player);
        long now = server.overworld().getGameTime();
        if (now % 5 == 0) for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (isMimic(player) && !player.isSpectator()) attune(player);
            else ATTUNES.remove(player.getUUID());
            if (DIRTY.contains(player.getUUID())) sync(player);
        }
        if (now % 20 != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            empathize(player);
            if (!isMimic(player)) continue;
            // Who the wheel offers changed: one sync a second at most.
            if (PlayerProgressionService.getPowerLevel(player) >= PICK_LEVEL
                    && !signature(others(player)).equals(OTHERS_SEEN.get(player.getUUID()))) sync(player);
        }
    }

    /**
     * The empathy passive, checked once a second: whether a mimic feels anyone with a power within 8 blocks. While they
     * do, {@link #empathy} adds {@link #EMPATHY_STAMINA} a second to their recovery, so it stops with recovery after a
     * move (December 2026: it was a flat refill once a second that ignored the pause). Public for tests.
     */
    public static void empathize(ServerPlayer player) {
        boolean near = isMimic(player) && !player.isSpectator()
                && !player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(8),
                        other -> other != player && imprintOf(player, other) != null).isEmpty();
        if (near) FEELING.add(player.getUUID()); else FEELING.remove(player.getUUID());
    }

    /** Stamina a second the empathy passive adds to this player's recovery: {@link #EMPATHY_STAMINA} near a power, else 0. */
    public static double empathy(ServerPlayer player) {
        return FEELING.contains(player.getUUID()) ? EMPATHY_STAMINA : 0;
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (isMimic(player)) Met.add(player, memory(player).powers());
        // A memory saved before the December 2026 limits (or before an admin took Levels away) fits what can be kept now.
        if (isMimic(player)) fit(player);
        sync(player);
    }

    public static void forget(ServerPlayer player) {
        OVERCHARGED.remove(player.getUUID());
        DIRTY.remove(player.getUUID());
        ATTUNES.remove(player.getUUID());
        FEELING.remove(player.getUUID());
        LOANS.remove(player.getUUID());
        OUT.remove(player.getUUID());
        Borrowing state = BORROWING.remove(player.getUUID());
        if (state == null) return;
        for (EchoCast cast : state.pressed.values()) {
            AbilityUseContext ending = new AbilityUseContext(player, cast.context.abilityId(), cast.context.abilityLevel(), true);
            invoke(cast, () -> {
                if (!cast.action.deactivate(ending)) cast.action.release(cast.context);
                return true;
            });
        }
        for (var entry : state.used.entrySet()) {
            Ability borrowed = AbilityRegistry.ABILITIES.get(entry.getKey());
            if (borrowed != null) borrowed.onRevoked(entry.getValue());
        }
        INVOKING.remove(player.getUUID());
        if (state.used.containsKey(ModAbilities.FLIGHT_ID))
            com.jayptucker.heroesevolved.network.FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
    }

    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
    }
    @SubscribeEvent public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        for (Borrowing state : List.copyOf(BORROWING.values())) forget(state.player);
        OVERCHARGED.clear(); INVOKING.clear(); ATTUNES.clear(); LAST_TOUCH.clear(); LAST_SWITCH.clear(); FEELING.clear();
        DIRTY.clear(); OTHERS_SEEN.clear(); LOANS.clear(); LAST_BEEN.clear(); BEFORE.clear(); OUT.clear();
    }
}
