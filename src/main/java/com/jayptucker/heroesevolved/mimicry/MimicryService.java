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
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * Never more than {@link #MOST_SETS} in all (December 2026: it was the near set plus four, five with Sylar's Mirror).
 * When the memory is full, nothing kept is pushed out: a new power waits in the near place, and the empath chooses on
 * the wheel which kept set it takes the place of ({@link #save}).
 * Echo I to V perform the channeled set's five abilities, one level weaker than its owner's, unlocking at the mimic's
 * own levels 1, 3, 6, 10 and 15. The memory wheel switches between sets.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MimicryService {
    /** Power Levels where a first kept set, a second, and whole kits with a third arrive. */
    public static final int KEEP_LEVEL = 6, SECOND_KEEP_LEVEL = 10, REMEMBER_LEVEL = 15;
    /** The most sets an empath carries at once, the near one included. */
    public static final int MOST_SETS = 4;
    /** Ticks of being near someone before their power is yours. */
    public static final int ATTUNE_TICKS = 40;
    public static final double ATTUNE_RANGE = 10, QUICK_STUDY_RANGE = 20;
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
     * older save).
     */
    public record Imprint(ResourceLocation power, String name, Optional<UUID> origin, String kind) {
        public static final Codec<Imprint> CODEC = RecordCodecBuilder.create(i -> i.group(
                // A retired power (Technopathy) loads as the one that took it over.
                com.jayptucker.heroesevolved.ability.registry.RetiredPowers.CODEC.fieldOf("power").forGetter(Imprint::power),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Imprint::name),
                net.minecraft.core.UUIDUtil.CODEC.optionalFieldOf("origin").forGetter(Imprint::origin),
                Codec.STRING.optionalFieldOf("kind", "memory").forGetter(Imprint::kind)).apply(i, Imprint::new));
        boolean same(Imprint other) { return other != null && power.equals(other.power) && origin.equals(other.origin); }
    }

    /**
     * What the mimic carries: the set they are near (or last were), the sets they have kept by touch, oldest first,
     * and which one is channeled ({@code -1} for the near set). Older saves (a plain list of powers) load as kept sets.
     */
    public record Memory(Optional<Imprint> near, List<Imprint> kept, int channel) {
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

        public static Memory empty() { return new Memory(Optional.empty(), List.of(), -1); }

        /** The channeled set, or null when there is nothing to channel. */
        public Imprint channeled() {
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
     * {@code charged} is the empath's own Overcharge, spent by this cast (what Twin Echo answers).
     */
    private record EchoCast(AbilityAction action, AbilityUseContext context, boolean full, boolean charged) {}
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
    private static final ResourceLocation ECHO_TAX = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "mimicry_echo_1");

    private MimicryService() {}

    public static boolean isMimic(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(e -> e.getKey().equals(ModAbilities.MIMICRY_ID) && e.getValue().isUnlocked()).isPresent()
                && !EclipseService.arePowersSuppressed(player);
    }

    public static Memory memory(ServerPlayer player) { return player.getData(ModDataAttachments.MIMIC_MEMORY); }

    /**
     * The one question every borrowed move asks: which power does this player perform through borrowed keys now? An
     * empath's channeled set, or the power an absorber holds ({@link com.jayptucker.heroesevolved.absorption.AbsorptionService});
     * null for anyone else, or with nothing channeled or held. Ask this, never {@code isMimic} plus {@code memory}.
     */
    public static ResourceLocation channel(ServerPlayer player) {
        if (isMimic(player)) return memory(player).current();
        return com.jayptucker.heroesevolved.absorption.AbsorptionService.held(player);
    }

    /** Whether this player performs other powers' moves through borrowed keys at all: an empath or an absorber. */
    public static boolean borrower(ServerPlayer player) {
        return isMimic(player) || com.jayptucker.heroesevolved.absorption.AbsorptionService.isAbsorber(player);
    }

    private static void store(ServerPlayer player, Memory next) {
        memoryChanging(player, next.current());
        player.setData(ModDataAttachments.MIMIC_MEMORY, next);
        MimicSets.ensure(player, next.powers());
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
        // Its set stands at least at that Level too (capped, as every set is, at the empath's own).
        MimicSets.raise(player, power, level);
        int capacity = keepCapacity(player, level);
        if (capacity == 0) setNear(player, imprint, true);
        else keep(player, imprint, capacity);
        return true;
    }

    private static boolean copyable(ResourceLocation power) {
        return power != null && !power.equals(ModAbilities.MIMICRY_ID) && !power.equals(ModAbilities.ABSORPTION_ID)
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
        // A dampened power has nothing to copy (but an absorber can still draw out one they quieted themself).
        if (com.jayptucker.heroesevolved.dampener.Dampening.dampened(source,
                com.jayptucker.heroesevolved.absorption.AbsorptionService.isAbsorber(mimic) ? mimic : null)) return null;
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

    private static ResourceLocation power(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower().filter(e -> e.getValue().isUnlocked()).map(Map.Entry::getKey).orElse(null);
    }

    // ------------------------------------------------------------------
    // Near: attuning to whoever you are close to
    // ------------------------------------------------------------------

    /** The set the mimic is near replaces the last one. Channeling follows it only if it was on the near set. */
    private static void setNear(ServerPlayer player, Imprint imprint, boolean channel) {
        Memory memory = memory(player);
        boolean follow = channel || memory.channel() < 0 || memory.channeled() == null;
        store(player, new Memory(Optional.of(imprint), memory.kept(), follow ? -1 : memory.channel()));
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.attuned", name(imprint.power()),
                source(imprint)).withStyle(ChatFormatting.GOLD), true);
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
        boolean quick = SkillTreeService.has(player, "empathic_mimicry_quick_study");
        double range = quick ? QUICK_STUDY_RANGE : ATTUNE_RANGE;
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
        attune.ticks += com.jayptucker.heroesevolved.amplify.Amplification.surged(player) ? ATTUNE_TICKS
                : SkillTreeService.has(player, MimicSkills.OPEN_MIND) ? 10 : 5;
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
        if (!isMimic(player) || !PowerRules.canAct(player)) return false;
        Imprint imprint = imprintOf(player, target);
        if (imprint == null) return false;
        long now = player.serverLevel().getGameTime();
        Touch last = LAST_TOUCH.get(player.getUUID());
        if (last != null && last.target().equals(target.getUUID()) && now - last.at() < 10) return true;
        LAST_TOUCH.put(player.getUUID(), new Touch(target.getUUID(), now));
        int capacity = keepCapacity(player);
        if (capacity == 0) setNear(player, imprint, true);
        else if (target instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity sylar
                && SkillTreeService.has(player, "empathic_mimicry_sylars_mirror")) {
            // Sylar's Mirror: touching him keeps everything in his collection that there is room for (and offers the
            // first that doesn't fit, as any touch does).
            for (ResourceLocation power : sylarLearned(sylar))
                if (!keep(player, new Imprint(power, "Sylar", Optional.of(target.getUUID()), "sylar"), capacity)) break;
        } else keep(player, imprint, capacity);
        MimicVisuals.imprint(player, target, imprint.power(), true);
        return true;
    }

    /**
     * Keeps {@code imprint} and channels it, if there is room (or it is kept already). With the memory full it is offered
     * instead: it fills the near place, channeled, and the empath is told how to keep it in place of a kept set.
     * Returns whether it was kept.
     */
    private static boolean keep(ServerPlayer player, Imprint imprint, int capacity) {
        Memory memory = memory(player);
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
        store(player, new Memory(near, List.copyOf(kept), kept.size() - 1));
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
        int channel = channeled == near || channeled == gone ? index : memory.channel();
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
        int channel = channeled == null ? -1 : kept.indexOf(channeled);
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
        if (!isMimic(player) || com.jayptucker.heroesevolved.telepathy.PossessionService.locked(player)) return false;
        Memory memory = memory(player);
        List<Imprint> slots = memory.slots();
        if (slot < 0 || slot >= slots.size() || slot == memory.selectedSlot()) return false;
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
        MimicVisuals.shift(player, chosen.power());
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.channeling", name(chosen.power()), source(chosen))
                .withStyle(ChatFormatting.GOLD), true);
        return true;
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
        memory.near().ifPresent(n -> slots.add(slot(player, n, false)));
        for (Imprint kept : memory.kept()) slots.add(slot(player, kept, true));
        List<com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other> others = others(player);
        OTHERS_SEEN.put(player.getUUID(), signature(others));
        PacketDistributor.sendToPlayer(player, new com.jayptucker.heroesevolved.network.MimicMemoryPayload(List.copyOf(slots),
                memory.selectedSlot(), keepCapacity(player), PlayerProgressionService.getPowerLevel(player), others,
                MimicSets.canRecallToday(player)));
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(player);
        // Switching away from a borrowed Hydrokinesis takes its water (and any octopus arms) with it.
        com.jayptucker.heroesevolved.hydro.HydroService.powerChanged(player);
    }

    /** A set as the wheel and the Build page's arrows show it: who it came from, its Set Level and its tree. */
    private static com.jayptucker.heroesevolved.network.MimicMemoryPayload.Slot slot(ServerPlayer player, Imprint imprint, boolean kept) {
        ResourceLocation power = imprint.power();
        int own = PlayerProgressionService.getPowerLevel(player);
        long mastery = MimicSets.data(player).entry(power).mastery();
        int level = MimicSets.levelFor(mastery, own);
        long here = MimicSets.threshold(level), next = level >= PowerLevels.MAX ? here : MimicSets.threshold(level + 1);
        return new com.jayptucker.heroesevolved.network.MimicMemoryPayload.Slot(power.getPath(), imprint.name(),
                imprint.kind(), kept, imprint.origin().map(UUID::toString).orElse(""), level,
                Math.max(0, Math.min(mastery, next) - here), Math.max(0, next - here), level >= own && level < PowerLevels.MAX,
                MimicSets.available(player, power), MimicSets.points(level), MimicSets.build(player, power).learned());
    }

    /** Asks for a sync within the second (a set's Mastery creeping up): at most one a second, from {@link #tick}. */
    public static void syncSoon(ServerPlayer player) { DIRTY.add(player.getUUID()); }

    /**
     * Who the wheel offers besides what is carried: from Level {@link MimicSets#PICK_LEVEL}, everyone with a power within
     * {@link MimicSets#PICK_RANGE} blocks (nearest first, at most eight) to keep by choice; from Level
     * {@link MimicSets#RECALL_LEVEL}, every set levelled to {@link MimicSets#RECALLABLE} or more that is not carried.
     */
    public static List<com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other> others(ServerPlayer player) {
        List<com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other> others = new ArrayList<>();
        if (!isMimic(player)) return others;
        int own = PlayerProgressionService.getPowerLevel(player);
        Memory memory = memory(player);
        if (own >= MimicSets.PICK_LEVEL) {
            double range = MimicSets.PICK_RANGE;
            List<LivingEntity> near = new ArrayList<>(player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                    player.getBoundingBox().inflate(range), e -> e != player && Targeting.reachSqr(e, player) <= range * range));
            near.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(player)));
            for (LivingEntity other : near) {
                if (others.size() >= 8) break;
                Imprint imprint = imprintOf(player, other);
                if (imprint == null || memory.kept().stream().anyMatch(imprint::same)) continue;
                others.add(new com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other(imprint.power().getPath(), imprint.name(),
                        imprint.kind(), other.getUUID().toString(), MimicSets.level(player, imprint.power()), false));
            }
        }
        if (own >= MimicSets.RECALL_LEVEL) for (ResourceLocation power : MimicSets.recallable(player))
            others.add(new com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other(power.getPath(), "", "memory", "",
                    MimicSets.level(player, power), true));
        return others;
    }

    private static String signature(List<com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other> others) {
        StringBuilder out = new StringBuilder();
        for (var other : others) out.append(other.power()).append('/').append(other.origin()).append('/').append(other.setLevel()).append(';');
        return out.toString();
    }

    /**
     * From the wheel at Level {@link MimicSets#PICK_LEVEL}: keeps the set of the person with id {@code target}, if they
     * are still within reach, as a touch would (offered in the near place when the memory is full).
     */
    public static boolean pick(ServerPlayer player, UUID target) {
        if (!isMimic(player) || !PowerRules.canAct(player) || com.jayptucker.heroesevolved.telepathy.PossessionService.locked(player)
                || PlayerProgressionService.getPowerLevel(player) < MimicSets.PICK_LEVEL) return false;
        net.minecraft.world.entity.Entity entity = player.serverLevel().getEntity(target);
        double range = MimicSets.PICK_RANGE + 2;
        if (!(entity instanceof LivingEntity living) || living.distanceToSqr(player) > range * range) return false;
        Imprint imprint = imprintOf(player, living);
        if (imprint == null) return false;
        keep(player, imprint, keepCapacity(player));
        MimicVisuals.imprint(player, living, imprint.power(), true);
        return true;
    }

    /**
     * From the wheel at Level {@link MimicSets#RECALL_LEVEL}, once per in-game day: carries again a set levelled to
     * {@link MimicSets#RECALLABLE} or more, without its owner, kept as a touch keeps (offered in the near place when the
     * memory is full).
     */
    public static boolean recallSet(ServerPlayer player, ResourceLocation power) {
        if (!isMimic(player) || !PowerRules.canAct(player) || com.jayptucker.heroesevolved.telepathy.PossessionService.locked(player)
                || PlayerProgressionService.getPowerLevel(player) < MimicSets.RECALL_LEVEL
                || !MimicSets.recallable(player).contains(power)) return false;
        if (!MimicSets.canRecallToday(player)) {
            player.displayClientMessage(Component.translatable("mimicry.heroesevolved.recall_spent").withStyle(ChatFormatting.RED), true);
            return false;
        }
        MimicSets.recalledToday(player);
        keep(player, new Imprint(power, "", Optional.empty(), "memory"), keepCapacity(player));
        MimicVisuals.shift(player, power);
        player.displayClientMessage(Component.translatable("mimicry.heroesevolved.recalled", name(power)).withStyle(ChatFormatting.GOLD), false);
        return true;
    }

    /** The copied ability an Echo shows in menus (its name and icon), or null when nothing is channeled. */
    public static AbilityActionDefinition shown(ServerPlayer player, AbilityAction echo) {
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
                || !ModAbilities.FLIGHT_ID.equals(channel(player))) return false;
        if (ModAbilities.FLIGHT_ID.equals(INVOKING.get(player.getUUID()))) return true;
        Borrowing state = BORROWING.get(player.getUUID());
        return state != null && state.player == player && state.level == player.serverLevel() && state.flight
                && (FlightService.hasActiveSession(player) || DiveBombService.isDiving(player)
                    || FlightDynamicsService.isCharging(player) || com.jayptucker.heroesevolved.flight.FlightMoves.drives(player));
    }

    /** Authorizes fire channels only during an Echo call or its still-current borrowed session. */
    public static boolean isBorrowingPyrokinesis(ServerPlayer player) {
        if (player.isRemoved() || !PowerRules.canAct(player)
                || !ModAbilities.PYROKINESIS_ID.equals(channel(player))) return false;
        if (ModAbilities.PYROKINESIS_ID.equals(INVOKING.get(player.getUUID()))) return true;
        Borrowing state = BORROWING.get(player.getUUID());
        return state != null && state.player == player && state.level == player.serverLevel()
                && state.used.containsKey(ModAbilities.PYROKINESIS_ID);
    }

    /** Fade can be sustained by the real Echo session without claiming Invisibility ownership. */
    public static boolean isBorrowingInvisibility(ServerPlayer player) {
        if (player.isRemoved() || !PowerRules.canAct(player)
                || !ModAbilities.INVISIBILITY_ID.equals(channel(player))) return false;
        if (ModAbilities.INVISIBILITY_ID.equals(INVOKING.get(player.getUUID()))) return true;
        Borrowing state = BORROWING.get(player.getUUID());
        return state != null && state.player == player && state.level == player.serverLevel()
                && state.used.containsKey(ModAbilities.INVISIBILITY_ID);
    }

    /** Authorizes a Cryokinesis channel or ride only within its real borrowed Echo session. */
    public static boolean isBorrowingCryokinesis(ServerPlayer player) {
        if (player.isRemoved() || !PowerRules.canAct(player)
                || !ModAbilities.CRYOKINESIS_ID.equals(channel(player))) return false;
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

    /** An Echo of Hydrokinesis: the water the empath borrowed is drawn round them like a hydrokinetic's. */
    public static boolean isBorrowingHydrokinesis(ServerPlayer player) {
        return isBorrowingConstructPower(player, ModAbilities.HYDROKINESIS_ID);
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
        if (isMimic(player)) return memory(player).powers().contains(power);
        return power != null && power.equals(com.jayptucker.heroesevolved.absorption.AbsorptionService.held(player));
    }

    /** Only a real Echo invocation or its still-selected session authorizes these constructs. */
    private static boolean isBorrowingConstructPower(ServerPlayer player, ResourceLocation power) {
        // Stopped time doesn't end what is borrowed, as it doesn't end its owner's: an empath holding a borrowed field
        // when another traveller stops time over them once lost it on the spot (December 2026).
        if (player.isRemoved() || !PowerRules.canActHeldInTime(player)
                || com.jayptucker.heroesevolved.expansion.ExpansionSkills.preserved(player)
                || !power.equals(channel(player))) return false;
        if (power.equals(INVOKING.get(player.getUUID()))) return true;
        Borrowing state = BORROWING.get(player.getUUID());
        return state != null && state.player == player && state.level == player.serverLevel()
                && state.used.containsKey(power);
    }

    private static <T> T invoke(EchoCast cast, Supplier<T> operation) {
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
     * One borrowed cast of {@code action}: it runs one tier below the set's own (its Set Level's tier), or at it
     * overcharged, as the copied power's.
     */
    private static EchoCast cast(AbilityUseContext c, ResourceLocation power, AbilityAction action) {
        if (!isMimic(c.player()))
            return new EchoCast(action, new AbilityUseContext(c.player(), power, borrowTier(c.player(), power), c.modifierHeld()), true, false);
        int tier = MimicSets.tier(c.player(), power);
        boolean charged = OVERCHARGED.contains(c.player().getUUID()), full = fullStrength(c.player());
        return new EchoCast(action, new AbilityUseContext(c.player(), power, full ? tier : Math.max(1, tier - 1), c.modifierHeld()), full, charged);
    }

    /**
     * The Set Level a copied move waits for, or 0 when it is open: the Level its own power opens it at, against the
     * set's Set Level (an amplifier's Breakthrough reaches a tier further, as it does for the empath's own moves).
     */
    public static int echoLock(ServerPlayer player, ResourceLocation power, AbilityAction copied) {
        int needs = copied.definition().unlockLevel();
        int reach = borrowTier(player, power) + com.jayptucker.heroesevolved.amplify.Amplification.tierBonus(player);
        return needs <= reach ? 0 : PowerLevels.levelForTier(needs);
    }

    /** The Set Level an Echo's copied move waits for now, or 0 when it is open or nothing is channeled (menus). */
    public static int echoLock(ServerPlayer player, AbilityAction echo) {
        AbilitySlot slot = ECHO_SLOTS.get(echo.definition().id());
        ResourceLocation power = slot == null ? null : channel(player);
        Ability ability = power == null ? null : AbilityRegistry.ABILITIES.get(power);
        AbilityAction copied = ability == null ? null : ability.actions().get(slot);
        return copied == null ? 0 : echoLock(player, power, copied);
    }

    /**
     * The tier a borrowed power's moves are measured against: an empath's Set Level for that set, or an absorber's own
     * tier (they hold the whole power, not a copy of it).
     */
    public static int borrowTier(ServerPlayer player, ResourceLocation power) {
        return isMimic(player) ? MimicSets.tier(player, power) : PlayerProgressionService.getLevel(player);
    }

    /** Whether {@code power} is {@code player}'s own, awakened. */
    private static boolean ownsPower(ServerPlayer player, ResourceLocation power) {
        return power != null && com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(player).assignedPower()
                .filter(e -> e.getKey().equals(power) && e.getValue().isUnlocked()).isPresent();
    }

    /**
     * The Power Level that opens {@code power}'s "from Level N" features for {@code player} (December 2026): its owner's
     * own Level; for an empath, the set's Set Level, as the Echo keys themselves open ({@link #echoLock}). What a move
     * opens follows the set, how strong it runs follows {@link #workingTier}. A borrowed Between Seconds read the
     * borrowed tier here, so its speeds and Freeze opened a whole tier late.
     */
    public static int unlockLevel(ServerPlayer player, ResourceLocation power) {
        if (ownsPower(player, power) || !isMimic(player)) return PlayerProgressionService.getPowerLevel(player);
        return MimicSets.level(player, power);
    }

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
        if (ownsPower(player, power) || !borrower(player)) return PlayerProgressionService.getLevel(player);
        UUID id = player.getUUID();
        AbilityUseContext now = CASTING.get(id);
        if (now != null && power.equals(now.abilityId())) return now.abilityLevel();
        Borrowing state = BORROWING.get(id);
        AbilityUseContext last = state == null ? null : state.used.get(power);
        if (last != null) return last.abilityLevel();
        int tier = borrowTier(player, power);
        return isMimic(player) && !fullStrength(player) ? Math.max(1, tier - 1) : tier;
    }

    /** {@link #workingTier} as a Power Level (an owner's own; a borrower's, the first Level of their working tier). */
    public static int workingLevel(ServerPlayer player, ResourceLocation power) {
        if (ownsPower(player, power) || !borrower(player)) return PlayerProgressionService.getPowerLevel(player);
        return com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(workingTier(player, power));
    }

    /**
     * Whether the empath's next Echo runs at their own level rather than one below: their own Overcharge, or an
     * amplifier's Overcharge (its "thousand times" for an empath) while it lasts.
     */
    public static boolean fullStrength(ServerPlayer player) {
        return OVERCHARGED.contains(player.getUUID()) || com.jayptucker.heroesevolved.amplify.Amplification.overcharged(player);
    }

    /**
     * The copy tax an Echo pays now: the table's ({@code copy_energy}), half of the extra with Light Heart, none when
     * Peter's Burden lifts it or Kindred Echo does near whoever the channeled set came from. An Echo never costs less
     * than its owner's move.
     */
    public static double copyTax(ServerPlayer player, ResourceLocation echo) {
        // An absorber pays what the power's owner pays: it is not a copy (less with Mastered Theft).
        if (!isMimic(player)) return com.jayptucker.heroesevolved.absorption.AbsorptionSkills.theftShare(player);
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
        return echo("mimicry_echo_" + index, copied, unlock, (c, power, lock) -> lock > 0
                // A locked move stays a mystery: only the Set Level it opens at.
                ? Component.translatable("mimicry.heroesevolved.echo_locked", lock, name(power), MimicSets.level(c.player(), power))
                : Component.translatable("mimicry.heroesevolved.empty"));
    }

    /** What a borrowed key says when it finds nothing to perform: the power it would borrow (or null), and its lock. */
    @FunctionalInterface public interface EchoRefusal { Component say(AbilityUseContext c, ResourceLocation power, int lock); }

    /**
     * A borrowed key named {@code path}: it performs the {@code copied} slot of whatever power {@link #channel} names
     * (an empath's Echo, an absorber's Taken move), at that power's balanced cost and cooldown.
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

    /** Set skills and Supers, by "power/node", so each is one action (its pressed state is keyed by its id). */
    private static final Map<String, AbilityAction> SET_ACTIONS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * A set's own learned skill or its class's Super, cast through Mimicry's keys: it runs as the copied power's, at the
     * set's tier less one (as an Echo does), paying the copy tax, and only while that set is channeled.
     */
    public static AbilityAction setAction(com.jayptucker.heroesevolved.skills.SkillCatalog.Node node) {
        ResourceLocation power = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, node.power());
        return SET_ACTIONS.computeIfAbsent(node.power() + "/" + node.id(), key -> borrowed(node.action().definition(),
                c -> selectedSkill(c, power, node), false,
                c -> Component.translatable("mimicry.heroesevolved.set_skill_elsewhere", node.name(), name(power))));
    }

    /**
     * Whether {@code id} is a skill every holder of the power this player borrows has for free (Flight's Barrel Roll):
     * an empath's once the channeled set's Level opens it, an absorber's while they hold the power.
     */
    public static boolean hasInnate(ServerPlayer player, String id) {
        ResourceLocation power = channel(player);
        return power != null && com.jayptucker.heroesevolved.skills.SkillCatalog.innate(power.getPath(), id)
                && (!isMimic(player) || MimicSets.has(player, id));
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

    private static EchoCast selectedSkill(AbilityUseContext c, ResourceLocation power,
                                          com.jayptucker.heroesevolved.skills.SkillCatalog.Node node) {
        if (c.player().isRemoved() || !isMimic(c.player()) || !PowerRules.canAct(c.player())
                || !power.equals(memory(c.player()).current())) return null;
        if (!MimicSets.build(c.player(), power).learned().contains(node.id())) return null;
        if (node.style() && !power.equals(MimicSets.superHolder(c.player()))) return null;
        return cast(c, power, node.action());
    }

    /** The channeled set's learned active skill named {@code actionKey} (a node id), as a Mimicry action, or null. */
    public static AbilityAction setSkill(ServerPlayer player, String actionKey) {
        if (!isMimic(player)) return null;
        ResourceLocation power = memory(player).current();
        if (power == null) return null;
        return com.jayptucker.heroesevolved.skills.SkillCatalog.find(power.getPath(), actionKey)
                .filter(n -> n.active() && !n.innate() && !n.style() && MimicSets.build(player, power).learned().contains(n.id()))
                .map(MimicryService::setAction).orElse(null);
    }

    /** The channeled set's learned active skills, for Mimicry's Loadout. */
    public static List<com.jayptucker.heroesevolved.skills.SkillCatalog.Node> setSkills(ServerPlayer player) {
        if (!isMimic(player)) return List.of();
        ResourceLocation power = memory(player).current();
        if (power == null) return List.of();
        var learned = MimicSets.build(player, power).learned();
        return com.jayptucker.heroesevolved.skills.SkillCatalog.nodes(power.getPath()).stream()
                .filter(n -> n.active() && !n.innate() && !n.style() && learned.contains(n.id())).toList();
    }

    /** The Super key's action when the channeled set holds the Super ({@link MimicSets#superHolder}), or null. */
    public static AbilityAction setSuper(ServerPlayer player) {
        ResourceLocation holder = MimicSets.superHolder(player);
        return holder == null ? null : MimicSets.channeledClass(player).map(MimicryService::setAction).orElse(null);
    }

    /**
     * One borrowed action: an Echo ({@code echo} true: the copied move's balanced cost and cooldown, which its own table
     * entry passes through) or a set's skill or Super (its own definition, so the table scales it as its owner's). Both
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
                // copy tax. A set's skill: its own cost times the tax (the table then scales it as its owner's).
                AbilityAction priced = cast.action.priced(cast.context);
                int cost = echo ? com.jayptucker.heroesevolved.ability.PowerBalance.energy(priced.definition().id(), priced.energyCost(cast.context))
                        + priced.travelCost(cast.context) : cast.action.energyCost(cast.context);
                return (int) Math.ceil(cost * copyTax(c.player(), ECHO_TAX) - 1e-9);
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
                // The copied move's balanced cooldown, times the table's copy_cooldown; an Echo the empath overcharged
                // themself, with Twin Echo, waits only as long as its owner's move.
                double scale = !isMimic(c.player()) ? com.jayptucker.heroesevolved.absorption.AbsorptionSkills.theftShare(c.player())
                        : cast.charged && SkillTreeService.has(c.player(), "empathic_mimicry_twin_echo")
                        ? 1 : com.jayptucker.heroesevolved.ability.PowerBalance.copyCooldown(ECHO_TAX);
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

    private static void memoryChanging(ServerPlayer player, ResourceLocation next) {
        Borrowing state = BORROWING.get(player.getUUID());
        if (state == null || !state.flight || ModAbilities.FLIGHT_ID.equals(next)) return;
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
                || !borrower(player) || !PowerRules.canAct(player)) {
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
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120));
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

    /** The tree's three actives: Borrowed Strike, Empathic Surge and Calm ({@link MimicSkills}). */
    public static boolean skill(AbilityUseContext c, int branch) { return MimicSkills.skill(c, branch); }

    /** The tree's techniques: Sense Powers, Overcharge and Absorb Pain ({@link MimicSkills}). */
    public static boolean technique(AbilityUseContext c, String mechanic) { return MimicSkills.technique(c, mechanic); }

    /** Arms Overcharge: the next Echo runs at the empath's full level. */
    static void overcharge(ServerPlayer p) { OVERCHARGED.add(p.getUUID()); }

    /** Whether the next Echo is overcharged (for tests). */
    public static boolean overcharged(ServerPlayer p) { return OVERCHARGED.contains(p.getUUID()); }

    // ------------------------------------------------------------------
    // Passive: empathy
    // ------------------------------------------------------------------

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (Borrowing state : List.copyOf(BORROWING.values())) tickBorrowed(state.player);
        long now = server.overworld().getGameTime();
        if (now % 5 == 0) for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (isMimic(player) && !player.isSpectator()) attune(player);
            else ATTUNES.remove(player.getUUID());
        }
        if (now % 20 != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            empathize(player);
            if (!isMimic(player)) continue;
            // A set's Mastery crept up, or who the wheel offers changed: one sync a second at most.
            if (DIRTY.contains(player.getUUID()) || PlayerProgressionService.getPowerLevel(player) >= MimicSets.PICK_LEVEL
                    && !signature(others(player)).equals(OTHERS_SEEN.get(player.getUUID()))) sync(player);
            // The Empath's Calm capstone: the poisons of borrowed powers cannot take hold.
            if (SkillTreeService.has(player, "empathic_mimicry_empaths_calm")) { player.removeEffect(MobEffects.POISON); player.removeEffect(MobEffects.WITHER); }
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
        // Sets carried before sets levelled start at the empath's own Level, once.
        MimicSets.migrate(player);
        // A memory saved before the December 2026 limits (or before an admin took Levels away) fits what can be kept now.
        if (isMimic(player)) fit(player);
        sync(player);
    }

    public static void forget(ServerPlayer player) {
        OVERCHARGED.remove(player.getUUID());
        DIRTY.remove(player.getUUID());
        ATTUNES.remove(player.getUUID());
        FEELING.remove(player.getUUID());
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
        DIRTY.clear(); OTHERS_SEEN.clear();
    }
}
