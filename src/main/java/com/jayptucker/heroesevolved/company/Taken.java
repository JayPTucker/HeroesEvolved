package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftNames;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Mercy;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.gifted.Renegades;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.village.VillageThanks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The people the Company took (December 2026): a convoy's prisoner it walked away with, a refugee its agents caught on
 * the road. They aren't gone. A day or more later, the next raid the Company sends brings one of them along as an
 * "asset": an illager with their name and their gift woken and turned, fighting beside the agents. Beat the raid and
 * they stand lost with nobody giving them orders ({@link #DAZED_TICKS}); bring them down or hold them still and crouch
 * beside them, and they come back to themselves ({@link Mercy}) and walk home to the village they were taken from, its
 * guardian. Kill them and they are gone for good. Whoever is left when the raid ends goes with it, and comes again.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Taken extends SavedData {
    static final String NAME = HeroesEvolved.MOD_ID + "_taken";
    /** On an asset: the id of the person it is. */
    public static final String ASSET_TAG = HeroesEvolved.MOD_ID + "_asset";
    /** The Company keeps this many; past that, the oldest is not seen again. */
    public static final int MOST = 6;
    /** With its raid beaten, an asset stands lost this long. */
    public static final int DAZED_TICKS = 200;

    /** Someone taken: who, their gift, the village they were taken from (or were going to), who they were, when. */
    public record Person(UUID id, String name, ResourceLocation power, BlockPos home, String village, CompoundTag was, long day) {
        /** Their first name, the way their village says it. */
        public String first() { return name.split(" ", 2)[0]; }
    }

    private final List<Person> people = new ArrayList<>();

    /** Assets in the world now, and the operation each came with. */
    private record Asset(Mob mob, CompanyOps.Op op, Person person) {}
    private static final Map<UUID, Asset> ASSETS = new HashMap<>();

    public static Taken get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(Taken::new, Taken::load), NAME);
    }

    public static List<Person> all(ServerLevel level) { return List.copyOf(get(level).people); }

    /**
     * The Company has {@code v} (with {@code power}, from {@code village} round {@code home}): remembered, to be seen again.
     * Their name is theirs if they had one; otherwise one is given that their village would call them.
     */
    public static Person add(ServerLevel level, Villager v, ResourceLocation power, BlockPos home, String village) {
        if (power == null) return null;
        String epithet = GiftNames.roll(power, v.getRandom());
        String name = v.hasCustomName() ? v.getCustomName().getString() + " " + epithet.split(" ", 2)[1] : epithet;
        CompoundTag was = VillagerData.CODEC.encodeStart(NbtOps.INSTANCE, v.getVillagerData()).result()
                .map(t -> t instanceof CompoundTag c ? c : new CompoundTag()).orElseGet(CompoundTag::new);
        Person p = new Person(UUID.randomUUID(), name, power, home.immutable(), village == null ? "their village" : village, was,
                level.getDayTime() / 24000);
        Taken data = get(level);
        data.people.add(p);
        while (data.people.size() > MOST) data.people.removeFirst();
        data.setDirty();
        // Its agents' logs remember everyone it ever took, not only who it holds now.
        CompanyRecords.detained(level, name, p.village);
        HeroesEvolved.LOGGER.info("The Company took {} ({}) from {}", name, power, p.village);
        return p;
    }

    /** Names for someone caught who never had one of their own: ours, plain. */
    private static final String[] FIRST = {"Mara", "Tobias", "Ines", "Hollis", "Wren", "Corin", "Adela", "Jory", "Petra",
            "Silas", "Noor", "Emmet", "Lise", "Bram", "Odile", "Rafe"};

    /**
     * Someone caught with no gift (Trello #275): held in a camp's cell like anyone the Company takes, but never made one
     * of its assets, so they are not kept in its list. Freed, they ask to be walked to the nearest town.
     */
    public static Person held(ServerLevel level, Villager v, BlockPos home, String village) {
        String name = v.hasCustomName() ? v.getCustomName().getString() : FIRST[v.getRandom().nextInt(FIRST.length)];
        CompoundTag was = VillagerData.CODEC.encodeStart(NbtOps.INSTANCE, v.getVillagerData()).result()
                .map(t -> t instanceof CompoundTag c ? c : new CompoundTag()).orElseGet(CompoundTag::new);
        CompanyRecords.detained(level, name, village == null ? "the road" : village);
        return new Person(UUID.randomUUID(), name, null, home.immutable(), village == null ? "the road" : village, was,
                level.getDayTime() / 24000);
    }

    /** The one it brings next: whoever it has held longest, if it has held them at least a day. Null if nobody. */
    public static Person next(ServerLevel level) { return next(level, 1); }

    /** As {@link #next(ServerLevel)}, held at least {@code days} (tests pass 0). */
    public static Person next(ServerLevel level, int days) {
        long today = level.getDayTime() / 24000;
        Person longest = null;
        for (Person p : get(level).people)
            if (today - p.day >= days && !inWorld(p) && (longest == null || p.day < longest.day)) longest = p;
        return longest;
    }

    /** Moves {@code id}'s taking {@code days} into the past (tests, previews). */
    public static void backdate(ServerLevel level, UUID id, int days) {
        Taken data = get(level);
        data.people.replaceAll(p -> p.id.equals(id) ? new Person(p.id, p.name, p.power, p.home, p.village, p.was, p.day - days) : p);
        data.setDirty();
    }

    static boolean inWorld(Person p) {
        for (Asset a : ASSETS.values()) if (a.person.id.equals(p.id)) return true;
        return false;
    }

    /** Forgets {@code id} (tests: the list is shared by every test running). */
    public static void forget(ServerLevel level, UUID id) {
        remove(level, id);
        for (Asset a : List.copyOf(ASSETS.values())) if (a.person.id.equals(id)) { leave(a); ASSETS.remove(a.mob.getUUID()); }
    }

    static void remove(ServerLevel level, UUID id) {
        Taken data = get(level);
        if (data.people.removeIf(p -> p.id.equals(id))) data.setDirty();
    }

    /** Forgets everyone it took (admin, tests). */
    public static int clear(ServerLevel level) {
        Taken data = get(level);
        int n = data.people.size();
        data.people.clear();
        data.setDirty();
        for (Asset a : List.copyOf(ASSETS.values())) leave(a);
        ASSETS.clear();
        return n;
    }

    // ------------------------------------------------------------------
    // Assets
    // ------------------------------------------------------------------

    /**
     * {@code person} comes with {@code op}: an illager carrying their gift, turned (Rare or better), at {@code at}, after
     * {@code target}. It fights with the gift only ({@code Renegades.disarm}), glows, and keeps who they were, so being
     * brought back restores them. Null if it couldn't be made.
     */
    public static Mob bring(ServerLevel level, CompanyOps.Op op, Person person, Vec3 at, LivingEntity target) {
        Raider mob = Renegades.illager(person.power).create(level);
        if (mob == null) return null;
        mob.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.EVENT, null);
        mob.setCanJoinRaid(false);
        mob.setPatrolLeader(false);
        mob.setPersistenceRequired();
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        mob.getPersistentData().putUUID(ASSET_TAG, person.id);
        if (!person.was.isEmpty()) mob.getPersistentData().put(Renegades.WAS, person.was.copy());
        if (!level.addFreshEntity(mob)) return null;
        GiftedMobs.bestow(mob, person.power, Rarity.roll(mob.getRandom(), Rarity.RARE), true, Gift.Origin.ASSET, person.home, person.name);
        Renegades.disarm(mob);
        mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60, 0, false, false));
        if (target != null) mob.setTarget(target);
        ASSETS.put(mob.getUUID(), new Asset(mob, op, person));
        return mob;
    }

    /** Whether {@code e} is someone the Company took, fighting for it. */
    public static boolean asset(Entity e) { return e.getPersistentData().hasUUID(ASSET_TAG); }

    /** The assets in the world now (tests, admin). */
    public static List<Mob> assets() {
        List<Mob> out = new ArrayList<>();
        for (Asset a : ASSETS.values()) out.add(a.mob);
        return out;
    }

    /** Its raid was beaten: each of its assets stands lost, with nobody giving it orders, and can be reached. */
    static void beaten(CompanyOps.Op op) {
        for (Asset a : List.copyOf(ASSETS.values())) {
            if (a.op != op || !a.mob.isAlive()) continue;
            Mercy.daze(a.mob, DAZED_TICKS);
            Gift gift = Gift.read(a.mob);
            op.tell(a.mob.position(), 64, (gift != null ? gift.name() : a.person.first()) + " stands there, lost, with nobody left to give orders."
                    + " Crouch beside them before they wander off into the dark.");
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (ASSETS.isEmpty() || event.getServer().getTickCount() % 10 != 0) return;
        for (Asset a : List.copyOf(ASSETS.values())) {
            if (a.mob.getServer() != event.getServer()) continue;
            // Gone with its chunk (or dead, or brought back): it is no longer here. Unloaded, it is with the Company again.
            if (a.mob.isRemoved()) { ASSETS.remove(a.mob.getUUID()); continue; }
            // Its operation over, and nobody reaching it: it goes with the Company.
            if (a.op != null && a.op.over() && !Mercy.dazed(a.mob) && !Mercy.returning(a.mob) && Mercy.reach(a.mob) <= 0) leave(a);
        }
    }

    /** It goes back into the dark with the Company, and will come again. */
    private static void leave(Asset a) {
        ASSETS.remove(a.mob.getUUID());
        if (!a.mob.isAlive() || a.mob.isRemoved()) return;
        a.mob.level().playSound(null, a.mob.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1, .7F);
        GiftedMobs.cleanse(a.mob);
        a.mob.discard();
    }

    /** Killed: they are gone for good. */
    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        Entity e = event.getEntity();
        if (!(e.level() instanceof ServerLevel level) || !asset(e)) return;
        UUID id = e.getPersistentData().getUUID(ASSET_TAG);
        Asset a = ASSETS.remove(e.getUUID());
        remove(level, id);
        String who = a != null ? a.person.first() : "They";
        String from = a != null ? a.person.village : "their village";
        for (ServerPlayer p : level.players())
            if (!p.isSpectator() && p.distanceToSqr(e) <= 64 * 64)
                p.sendSystemMessage(Component.literal(who + " was from " + from + ", once. The Company won't use them again.")
                        .withStyle(ChatFormatting.GRAY));
    }

    /**
     * Brought back ({@link Mercy}): they are free, and walk home; whoever reached them is thanked by the one rule
     * (as a village saved), and the Company notices who freed one of its own.
     */
    public static void broughtBack(ServerLevel level, Mob mob, ServerPlayer by, List<ServerPlayer> watching) {
        if (!asset(mob)) return;
        UUID id = mob.getPersistentData().getUUID(ASSET_TAG);
        ASSETS.remove(mob.getUUID());
        remove(level, id);
        VillageThanks.pay(VillageMemory.Outcome.SAVED, by, watching, false);
        if (by != null) CompanyAttention.raise(by, CompanyAttention.FREED, null, "brought back one of the Company's own");
    }

    /** An asset loaded from a save (a restart mid-raid): it went with the Company, and will come again. */
    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        // Only one loaded from a save: a freshly brought asset joins the level before it is registered (bring).
        if (event.getLevel().isClientSide() || !event.loadedFromDisk() || !asset(event.getEntity())
                || ASSETS.containsKey(event.getEntity().getUUID())) return;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { ASSETS.clear(); }

    // ------------------------------------------------------------------
    // Saving
    // ------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Person p : people) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", p.id);
            t.putString("name", p.name);
            t.putString("power", p.power.toString());
            t.putLong("home", p.home.asLong());
            t.putString("village", p.village);
            t.put("was", p.was);
            t.putLong("day", p.day);
            list.add(t);
        }
        tag.put("people", list);
        return tag;
    }

    static Taken load(CompoundTag tag, HolderLookup.Provider registries) {
        Taken data = new Taken();
        for (Tag raw : tag.getList("people", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            ResourceLocation power = com.jayptucker.heroesevolved.ability.registry.RetiredPowers.current(ResourceLocation.tryParse(t.getString("power")));
            if (power == null) continue;
            data.people.add(new Person(t.getUUID("id"), t.getString("name"), power, BlockPos.of(t.getLong("home")), t.getString("village"),
                    t.getCompound("was"), t.getLong("day")));
        }
        return data;
    }
}
