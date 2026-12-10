package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.VillageTickets;
import com.jayptucker.heroesevolved.village.VillagerMeltdown;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A villager's gift waking. One time in four ({@link HeroesEvolvedConfig.Common#giftedEvilChance}) it goes to their head:
 * they turn into an illager, keep the power, and lay siege to their own village. Otherwise they become its guardian.
 * A radioactive villager whose gift wakes good can't hold it: that is a meltdown ({@link VillagerMeltdown}).
 * <p>
 * A renegade's siege (a {@link Terror}) is a world event: the bell rings and the village hides, a distress call goes out
 * on the emergency band and lights a flare that can be seen for hundreds of blocks, and the village is kept loaded while
 * it lasts. Every {@link HeroesEvolvedConfig.Common#renegadeKillSeconds} seconds its turn comes and it marks one of its
 * village ({@link SiegeGeometry#MARK_TICKS}): the marked one glows and screams, and a ring of thorns closes on them.
 * Only when the ring has closed may its blows land, and only on them. Carry them off, shelter them, stand beside them
 * as it closes, get them far enough away, or hold the renegade still at that moment, and they are saved; its next
 * turn waits a full interval again. Only players can really hurt it ({@code GiftedMobs.incoming}).
 * <p>
 * It ends three ways. Killed, whoever is left is saved. Brought back: below {@link SiegeGeometry#MERCY_HEALTH} it
 * falters, and whoever crouches beside it while it is open (staggered, spent, dampened, frozen, stopped, held in a
 * bubble or the ground) reaches the person inside, a telepath from further off; it becomes a villager again and guards
 * the village with its gift ({@link Mercy}). If nobody is left, the village has fallen and the renegade stays.
 * <p>
 * Its state is saved on the renegade ({@link #TAG}), so the siege carries on through a restart or an unloaded chunk.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Renegades {
    public static final String TAG = HeroesEvolved.MOD_ID + "_terror";
    /** The villager a renegade was (their trade and kind), kept on it so bringing them back restores them. */
    public static final String WAS = HeroesEvolved.MOD_ID + "_was_villager";
    /** Players this near the bell or the renegade see what happens. */
    static final int WATCH = 112;
    /** The calls stop after this long; the renegade stays. */
    static final int TIME_LIMIT = 20 * 60 * 15;
    /** The bell is rung again this often, so the village keeps hiding. */
    static final int RING_EVERY = 600;

    /** One renegade's siege of its village. */
    public static final class Terror {
        final Mob renegade;
        final ServerLevel level;
        final BlockPos bell;
        final Set<UUID> village = new LinkedHashSet<>();
        final Set<UUID> dead = new HashSet<>();
        long startedAt, nextKill;
        long nextShout = -1000;
        EmergencyBand.Call call;
        /** The one it has marked, when it marked them, and whether the ring has closed (its blow may land). */
        Villager prey;
        long markedAt = -1000;
        boolean closed;
        /** Villagers saved from its mark. */
        int saves;
        /** Who has been told what their power can do here ({@code village/PowerAnswers.teach}). */
        final Set<UUID> taught = new HashSet<>();
        /** What it has torn out of the village's houses, and as it stood: mended once the siege is over (Trello #290). */
        final List<BlockPos> wrecked = new ArrayList<>();
        final List<net.minecraft.world.level.block.state.BlockState> wreckedAs = new ArrayList<>();
        /** The home (its bed) it is tearing at, and when it next may. */
        BlockPos wreckAt;
        long nextWreck = -1000, nextWreckShout = -1000;
        /** Nobody was left: nothing is mended. */
        boolean fell;
        Terror(Mob renegade, ServerLevel level, BlockPos bell, long startedAt, long nextKill) {
            this.renegade = renegade; this.level = level; this.bell = bell; this.startedAt = startedAt; this.nextKill = nextKill;
        }
        public Mob renegade() { return renegade; }
        public BlockPos bell() { return bell; }
        public int villageSize() { return village.size(); }
        public EmergencyBand.Call call() { return call; }
        public long nextKill() { return nextKill; }
        public Villager prey() { return prey; }
        public boolean markClosed() { return prey != null && closed; }
        public int saves() { return saves; }
        /** Alive now: not seen dying (an unloaded villager counts as alive). */
        public int alive() {
            int alive = 0;
            for (UUID id : village) {
                if (dead.contains(id)) continue;
                Entity e = level.getEntity(id);
                if (e == null || e.isAlive()) alive++;
            }
            return alive;
        }
        String key() { return "terror:" + renegade.getUUID(); }
    }

    private static final Map<UUID, Terror> TERRORS = new HashMap<>();
    private static final List<Mob> RESUMING = new ArrayList<>();

    private Renegades() {}

    public static Terror of(Entity renegade) {
        Terror t = TERRORS.get(renegade.getUUID());
        return t != null && t.renegade == renegade ? t : null;
    }

    public static List<Terror> all() { return List.copyOf(TERRORS.values()); }

    /**
     * Once a renegade has turned on a player (someone stood in its way, or hit it), the illager's own villager hunt must
     * not pull it off them: a pillager's NearestAttackableTargetGoal picks the nearest villager at random moments and
     * once replaced the guard the very next tick. Only the villager it has marked may take a player's place.
     */
    static void retarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (!(event.getNewAboutToBeSetTarget() instanceof net.minecraft.world.entity.npc.AbstractVillager next)) return;
        Terror t = of(event.getEntity());
        if (t == null || next == t.prey) return;
        if (t.renegade.getTarget() instanceof net.minecraft.world.entity.player.Player p && p.isAlive() && !p.isSpectator())
            event.setCanceled(true);
    }

    /**
     * Whether a gifted mob's blow may land on this villager now. Anyone not laying siege may; of its own village a
     * renegade may hurt only the one it marked, once the ring has closed on them (strangers passing through are fair game).
     */
    public static boolean mayHurt(Mob attacker, LivingEntity villager) {
        Terror t = of(attacker);
        if (t == null || !(villager instanceof AbstractVillager)) return true;
        if (!t.village.contains(villager.getUUID())) return true;
        return t.prey == villager && t.closed;
    }

    /** The village count for a renegade's boss bar ("Village 7/9"), what it hunts, and how far it has been reached. */
    static String barSuffix(Mob mob) {
        Terror t = of(mob);
        if (t == null) return null;
        String s = "Village " + t.alive() + "/" + t.village.size();
        float reach = Mercy.reach(mob);
        if (reach > 0) s += "  Reaching them " + Math.round(reach * 100) + "%";
        else if (t.prey != null) s += "  Hunting " + who(t.prey);
        return s;
    }

    /** What a villager is called in a line: their name, or their trade ("the farmer"), or "a villager". */
    static String who(Villager v) {
        if (v.hasCustomName()) return v.getCustomName().getString();
        var profession = v.getVillagerData().getProfession();
        if (profession == net.minecraft.world.entity.npc.VillagerProfession.NONE || profession == net.minecraft.world.entity.npc.VillagerProfession.NITWIT)
            return "a villager";
        return "the " + profession.name();
    }

    // ------------------------------------------------------------------
    // A gift waking
    // ------------------------------------------------------------------

    /** Wakes {@code villager}'s gift (giving one if they had none), rolling which way it goes. What they became. */
    public static Mob awaken(Villager villager) {
        boolean evil = villager.getRandom().nextDouble() < HeroesEvolvedConfig.COMMON.giftedEvilChance.get();
        return awaken(villager, evil);
    }

    /**
     * Wakes {@code villager}'s gift one way or the other. Evil: they begin to turn ({@link #turn}; the renegade appears
     * {@link #TURN_TICKS} later, {@link #turnedFrom}). Good: they guard their village, unless the gift is Induced
     * Radioactivity, which nobody good can hold (a meltdown). Returns the villager, or null if they can't (a baby).
     */
    public static Mob awaken(Villager villager, boolean evil) {
        if (!(villager.level() instanceof ServerLevel level) || villager.isBaby() || !villager.isAlive() || GiftedMobs.isGifted(villager)
                || VillagerMeltdown.critical(villager) || com.jayptucker.heroesevolved.village.overload.Overloads.critical(villager)
                || turning(villager)) return null;
        ResourceLocation power = GiftedVillagers.gift(villager);
        if (power == null) {
            power = GiftedMobs.randomPower(villager.getRandom());
            GiftedVillagers.give(villager, power);
        }
        if (evil) return turn(villager, power, Rarity.roll(villager.getRandom(), Rarity.RARE));
        if (power.equals(ModAbilities.RADIATION_ID))
            return VillagerMeltdown.start(villager, HeroesEvolvedConfig.COMMON.villagerMeltdownFuseTicks.get()) != null ? villager : null;
        // A storm's gift may wake stronger than they can hold: an overload, until someone calms them.
        if (com.jayptucker.heroesevolved.village.overload.Overloads.wake(villager, power)) return villager;
        return guard(villager, power);
    }

    /**
     * {@code villager}'s gift wakes good and under control: they guard their village with it. Also how a calmed overload
     * ends ({@code village/overload/Overloads}). Returns the villager.
     */
    public static Mob guard(Villager villager, ResourceLocation power) {
        return villager.level() instanceof ServerLevel level ? guard(villager, power, Villages.bell(level, villager.blockPosition())) : null;
    }

    /** As {@link #guard(Villager, ResourceLocation)}, guarding the village round {@code bell} (somewhere they aren't now). */
    public static Mob guard(Villager villager, ResourceLocation power, BlockPos bell) {
        return guard(villager, power, bell, null, null, true);
    }

    /**
     * As {@link #guard(Villager, ResourceLocation, BlockPos)}, with a set rarity and name (null rolls them), and the
     * awakening drawn and announced only if {@code announce} (a renegade brought back has its own piece and line).
     */
    public static Mob guard(Villager villager, ResourceLocation power, BlockPos bell, Rarity rarity, String name, boolean announce) {
        if (!(villager.level() instanceof ServerLevel level) || !villager.isAlive() || GiftedMobs.isGifted(villager)) return null;
        GiftedMob g = GiftedMobs.bestow(villager, power, rarity != null ? rarity : Rarity.roll(villager.getRandom(), Rarity.UNCOMMON), false,
                Gift.Origin.GUARDIAN, bell, name);
        if (!announce) return villager;
        Vec3 at = villager.position();
        SetPiecePayload.send(level, Piece.GIFT_AWAKEN, at, at.add(0, 1, 0), MimicColors.index(power.getPath()) + .25F, villager);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.2F, 1);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.NEUTRAL, 1, 1.4F);
        for (ServerPlayer p : g.near(96))
            p.sendSystemMessage(Component.literal("A villager's gift has woken: ").withStyle(ChatFormatting.GREEN)
                    .append(Component.literal(g.gift().name()).withStyle(g.gift().rarity().color))
                    .append(Component.literal(" (" + g.gift().powerName() + ") will guard this village.").withStyle(ChatFormatting.GREEN)));
        return villager;
    }

    /** The illager a renegade becomes: brutes for the powers that fight hand to hand, illusionists for the mind's. */
    public static EntityType<? extends Raider> illager(ResourceLocation power) {
        String p = power.getPath();
        return switch (p) {
            case "superspeed", "phasing", "regeneration", "quake", "shapeshifting" -> EntityType.VINDICATOR;
            case "telepathy", "invisibility", "time_manipulation", "empathic_mimicry", "vibe" -> EntityType.ILLUSIONER;
            default -> EntityType.PILLAGER;
        };
    }

    /**
     * A renegade fights only with its gift (Trello, November 2026). The illager's crossbow, axe or bow is taken from it,
     * and so are the goals that would use them, along with an illusioner's own spells. {@code GiftedMob.close} walks it
     * into its moves' reach instead. Called when it turns, and from {@code GiftedMobs.join} whenever it is loaded again,
     * because a mob's goals are rebuilt on load.
     */
    public static void disarm(Mob renegade) {
        renegade.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        renegade.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        renegade.goalSelector.removeAllGoals(Renegades::weaponGoal);
    }

    /** A goal that fights with something other than the gift: a weapon, bare fists, or an illusioner's spells. */
    static boolean weaponGoal(Goal goal) {
        Class<?> owner = goal.getClass().getEnclosingClass();
        return goal instanceof MeleeAttackGoal || goal instanceof RangedCrossbowAttackGoal<?> || goal instanceof RangedBowAttackGoal<?>
                || owner == SpellcasterIllager.class || owner == Illusioner.class;
    }

    /**
     * How long a turn takes before the body changes: crimson cracks climb the villager, a ring closes in on them, and
     * the swap to an illager happens under the flash at the end ({@code GiftArt.turn} draws the same timeline), so the
     * player sees a villager turn rather than an illager appear.
     */
    public static final int TURN_TICKS = 21;
    private static final ResourceLocation TURN_ROOT = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "renegade_turning");

    /** A villager in the middle of turning. */
    private record Turning(Villager villager, ResourceLocation power, Rarity rarity, String name, BlockPos bell, long at) {
        /** The ticket holding their village loaded while they turn ({@link VillageTickets}). */
        String key() { return "turning:" + villager.getUUID(); }
    }
    private static final List<Turning> TURNING = new ArrayList<>();
    /** Who each turned villager became (by the villager's id), while their siege lasts: tests and previews look them up. */
    private static final Map<UUID, Mob> TURNED = new HashMap<>();

    /** Is this villager in the middle of turning? */
    public static boolean turning(Entity villager) {
        for (Turning t : TURNING) if (t.villager == villager) return true;
        return false;
    }

    /** The renegade a villager turned into, while its siege lasts, or null. */
    public static Mob turnedFrom(UUID villager) { return TURNED.get(villager); }

    /**
     * The gift begins to turn {@code villager}: cracks climb them where they stand (they can't walk away), and
     * {@link #TURN_TICKS} later they become an illager carrying it and lay siege to their own village. Returns the
     * villager while they turn, or null if it couldn't happen.
     */
    public static Mob turn(Villager villager, ResourceLocation power, Rarity rarity) {
        if (!(villager.level() instanceof ServerLevel level) || villager.isBaby() || !villager.isAlive() || turning(villager)) return null;
        BlockPos bell = Villages.bell(level, villager.blockPosition());
        Vec3 at = villager.position();
        String name = villager.hasCustomName() ? villager.getCustomName().getString() + " " + GiftNames.roll(power, villager.getRandom()).split(" ", 2)[1]
                : GiftNames.roll(power, villager.getRandom());
        SetPiecePayload.send(level, Piece.GIFT_TURN, at, at.add(0, 1, 0), MimicColors.index(power.getPath()), villager);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.EVOKER_PREPARE_WOLOLO, SoundSource.HOSTILE, 1.4F, .5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.VILLAGER_HURT, SoundSource.NEUTRAL, 1.2F, .6F);
        var speed = villager.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(TURN_ROOT, -1,
                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        villager.getNavigation().stop();
        Turning turning = new Turning(villager, power, rarity, name, bell, level.getGameTime() + TURN_TICKS);
        TURNING.add(turning);
        // Their village stays loaded until the renegade appears and its siege holds it: in a village far from any player
        // nothing held it for that second, it unloaded, and the turning was lost with it (Trello, December 2026).
        VillageTickets.hold(level, villager.blockPosition(), turning.key());
        frighten(level, bell, villager, true);
        return villager;
    }

    /** The flash at the end of a turn: the villager becomes the renegade. */
    private static Mob convert(Turning t) {
        Villager villager = t.villager;
        if (!(villager.level() instanceof ServerLevel level) || villager.isRemoved() || !villager.isAlive()) return null;
        Vec3 at = villager.position();
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.HOSTILE, 1.4F, .6F);
        villager.setCustomName(null);
        net.minecraft.world.entity.npc.VillagerData was = villager.getVillagerData();
        com.jayptucker.heroesevolved.village.Villagers.leaving(villager);
        Raider renegade = villager.convertTo(illager(t.power), false);
        if (renegade == null) return null;
        // Who they were, so someone who brings them back gets the same person (trade and all).
        net.minecraft.world.entity.npc.VillagerData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, was).result()
                .ifPresent(tag -> renegade.getPersistentData().put(WAS, tag));
        net.neoforged.neoforge.event.EventHooks.onLivingConvert(villager, renegade);
        renegade.finalizeSpawn(level, level.getCurrentDifficultyAt(renegade.blockPosition()), MobSpawnType.CONVERSION, null);
        renegade.setCanJoinRaid(false);
        renegade.setPatrolLeader(false);
        GiftedMobs.bestow(renegade, t.power, t.rarity, true, Gift.Origin.RENEGADE, t.bell, t.name);
        disarm(renegade);
        renegade.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60, 0, false, false));
        TURNED.put(villager.getUUID(), renegade);
        begin(renegade, level, t.bell, true);
        return renegade;
    }

    private static void tickTurning(MinecraftServer server) {
        if (TURNING.isEmpty()) return;
        for (Turning t : List.copyOf(TURNING)) {
            if (t.villager.getServer() != server) continue;
            // Killed or gone while turning: nothing becomes of it.
            if (t.villager.isRemoved() || !t.villager.isAlive()) { TURNING.remove(t); VillageTickets.release(t.key()); continue; }
            if (t.villager.level().getGameTime() % 5 == 0) frighten((ServerLevel) t.villager.level(), t.bell, t.villager, false);
            if (t.villager.level().getGameTime() < t.at) continue;
            TURNING.remove(t);
            convert(t);
            VillageTickets.release(t.key());
        }
    }

    // ------------------------------------------------------------------
    // The siege
    // ------------------------------------------------------------------

    private static Terror begin(Mob renegade, ServerLevel level, BlockPos bell, boolean fresh) {
        long now = level.getGameTime();
        // Far from anyone, the first take waits for help to get there (EmergencyBand.grace).
        Terror t = new Terror(renegade, level, bell, now, now + killInterval() + (fresh ? EmergencyBand.grace(level, bell) : 0));
        if (!fresh) load(t);
        TERRORS.put(renegade.getUUID(), t);
        gather(t);
        VillageTickets.hold(level, bell, t.key());
        t.call = EmergencyBand.call(level, bell, EmergencyBand.Trouble.RENEGADE, words(t),
                (int) Math.max(200, TIME_LIMIT - (now - t.startedAt) + 200));
        if (fresh) {
            ring(t);
            frighten(level, bell, renegade, true);
            t.nextShout = now + 80;
            Gift gift = Gift.read(renegade);
            for (ServerPlayer p : EmergencyBand.withRadio(watchers(t)))
                p.sendSystemMessage(Component.literal((gift != null ? gift.name() : "A villager") + " has turned on their own village!")
                        .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        }
        save(t);
        return t;
    }

    static int killInterval() { return HeroesEvolvedConfig.COMMON.renegadeKillSeconds.get() * 20; }

    /** Everyone who belongs to the village now; nobody is ever taken off, so the count never shrinks. */
    static void gather(Terror t) {
        for (Villager v : Villages.members(t.level, t.bell)) t.village.add(v.getUUID());
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (Mob m : List.copyOf(RESUMING)) resume(m);
        RESUMING.clear();
        tickTurning(server);
        for (Terror t : List.copyOf(TERRORS.values())) if (t.level.getServer() == server) tick(t);
    }

    static void tick(Terror t) {
        Mob r = t.renegade;
        if (r.isRemoved()) {
            // Unloaded or gone elsewhere: its data carries the siege, and it resumes when it is back.
            if (r.isAlive()) pause(t);
            return;
        }
        long now = t.level.getGameTime();
        // Being brought back (Mercy): it stands still under the light until the body changes.
        if (Mercy.returning(r)) return;
        // The mark runs every tick: the ring's close is a moment, not a second.
        if (t.prey != null) tickMark(t, now);
        if (now % 20 != 0) return;
        gather(t);
        int alive = t.alive();
        if (!t.village.isEmpty() && alive == 0) { fallen(t); return; }
        if (now - t.startedAt > TIME_LIMIT) { quiet(t); return; }
        if (now % RING_EVERY == 0) ring(t);
        frighten(t.level, t.bell, r, now >= t.nextShout);
        if (now >= t.nextShout) t.nextShout = now + 80;
        // Its turn has come: it marks one of them.
        if (now >= t.nextKill && t.prey == null) mark(t, nearest(t), now);
        // Between its kills, with nobody keeping it busy, it tears the town apart.
        else if (t.prey == null && now >= t.nextWreck) wreck(t, now, false);
        if (t.prey != null && !(r.getTarget() instanceof net.minecraft.world.entity.player.Player)) r.setTarget(t.prey);
        if (t.call != null) t.call.say(words(t));
        // What their own power can do here, once, to those with a radio or in sight of it.
        for (ServerPlayer p : EmergencyBand.sawOrHeard(watchers(t), r.position(), Vec3.atCenterOf(t.bell)))
            com.jayptucker.heroesevolved.village.PowerAnswers.teach(p, EmergencyBand.Trouble.RENEGADE, t.taught);
        save(t);
    }

    /** The nearest of its village to it (within 48 blocks), or null. */
    private static Villager nearest(Terror t) {
        Mob r = t.renegade;
        Villager prey = null;
        double best = Double.MAX_VALUE;
        for (Villager v : t.level.getEntitiesOfClass(Villager.class, r.getBoundingBox().inflate(48), v -> v.isAlive() && t.village.contains(v.getUUID()))) {
            double d = v.distanceToSqr(r);
            if (d < best) { best = d; prey = v; }
        }
        return prey;
    }

    // ------------------------------------------------------------------
    // The Mark: who it comes for, and how they are saved
    // ------------------------------------------------------------------

    /**
     * It marks {@code prey}: they glow and scream, everyone near hears who, and a ring of thorns closes on them over
     * {@link SiegeGeometry#MARK_TICKS} ({@code GiftArt.mark} draws the same clock). It goes after them.
     */
    static void mark(Terror t, Villager prey, long now) {
        if (prey == null) return;
        Mob r = t.renegade;
        t.prey = prey;
        t.markedAt = now;
        t.closed = false;
        prey.addEffect(new MobEffectInstance(MobEffects.GLOWING, SiegeGeometry.MARK_TICKS + 40, 0, false, false));
        com.jayptucker.heroesevolved.village.Shouts.say(t.level, prey, "It's coming for me! Help!", 80);
        t.level.playSound(null, prey.blockPosition(), SoundEvents.VILLAGER_HURT, SoundSource.NEUTRAL, 1.4F, .7F);
        t.level.playSound(null, r.blockPosition(), SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 1.6F, .6F);
        sendMark(t, now);
        Gift gift = Gift.read(r);
        String name = gift != null ? gift.name() : "The renegade";
        for (ServerPlayer p : EmergencyBand.sawOrHeard(watchers(t), prey.position(), r.position()))
            p.displayClientMessage(Component.literal(name + " has marked " + who(prey) + "! Get them away, or stand with them.")
                    .withStyle(ChatFormatting.RED), true);
        if (!(r.getTarget() instanceof net.minecraft.world.entity.player.Player)) r.setTarget(prey);
    }

    /** The mark's ring, re-sent so the copies overlap: scale is the power's colour times two plus how far it has closed. */
    private static void sendMark(Terror t, long now) {
        Villager prey = t.prey;
        Gift gift = Gift.read(t.renegade);
        int colour = gift != null ? MimicColors.index(gift.power().getPath()) : 0;
        float k = t.closed ? 1 : Math.min(.999F, SiegeGeometry.closed(now - t.markedAt));
        SetPiecePayload.sendSeeded(t.level, Piece.GIFT_MARK, prey.position(), t.renegade.position(), colour * 2 + k, prey, 0, t.renegade.getId());
    }

    /**
     * A mark under way. Carried off or sheltered, the villager is saved at once; when the ring closes they are saved if
     * someone stands beside them, if they are far enough from it, or if it is held still. Otherwise the ring has closed:
     * its blow may land on them (and only them) until they die, are saved after all, or it loses them.
     */
    private static void tickMark(Terror t, long now) {
        Villager prey = t.prey;
        Mob r = t.renegade;
        if (prey.isRemoved() || !prey.isAlive()) { clearMark(t); return; }
        ServerPlayer carrier = com.jayptucker.heroesevolved.entity.EntityCarryService.carrierOf(prey);
        if (carrier != null) { saved(t, carrier, carrier.getName().getString() + " carried " + who(prey) + " out of its reach."); return; }
        if (com.jayptucker.heroesevolved.invisibility.ForceFieldService.sheltered(prey)) {
            ServerPlayer by = nearestPlayer(t.level, prey.position(), 24);
            saved(t, by, (by != null ? by.getName().getString() : "Someone") + " shut " + who(prey) + " in a shield it can't break.");
            return;
        }
        long age = now - t.markedAt;
        if (!t.closed && age >= SiegeGeometry.MARK_TICKS) {
            ServerPlayer guard = nearestPlayer(t.level, prey.position(), SiegeGeometry.GUARD_REACH);
            if (guard != null) {
                saved(t, guard, guard.getName().getString() + " stood in its way.");
                r.setTarget(guard);
                return;
            }
            if (Mercy.held(r)) {
                ServerPlayer by = nearestPlayer(t.level, r.position(), 24);
                saved(t, by, "It was held fast as the ring closed. The moment passed.");
                return;
            }
            if (prey.distanceTo(r) > SiegeGeometry.ESCAPE) {
                saved(t, nearestPlayer(t.level, prey.position(), 24), who(prey) + " got away.");
                return;
            }
            t.closed = true;
            t.level.playSound(null, prey.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.4F, .5F);
        }
        if (t.closed && age >= SiegeGeometry.MARK_TICKS + SiegeGeometry.MARK_HUNT) {
            // It couldn't get to them: it gives up on them and marks again.
            clearMark(t);
            t.nextKill = now;
            return;
        }
        if (age % SiegeGeometry.MARK_EVERY == 0) sendMark(t, now);
    }


    /** The marked villager is saved: the ring breaks, its next turn waits a full interval, and everyone hears who did it. */
    private static void saved(Terror t, ServerPlayer by, String line) {
        Villager prey = t.prey;
        Mob r = t.renegade;
        long now = t.level.getGameTime();
        Gift gift = Gift.read(r);
        int colour = gift != null ? MimicColors.index(gift.power().getPath()) : 0;
        SetPiecePayload.send(t.level, Piece.GIFT_MARK_BROKEN, prey.position(), by != null ? by.position() : prey.position().add(0, 0, 1), colour, null);
        t.level.playSound(null, prey.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.NEUTRAL, 1.2F, .8F);
        t.level.playSound(null, prey.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.6F, 1.2F);
        prey.removeEffect(MobEffects.GLOWING);
        t.saves++;
        clearMark(t);
        t.nextKill = now + killInterval();
        if (r.getTarget() == prey) r.setTarget(null);
        for (ServerPlayer p : EmergencyBand.sawOrHeard(watchers(t), prey.position(), r.position()))
            p.displayClientMessage(Component.literal(line).withStyle(ChatFormatting.GREEN), true);
        save(t);
    }

    private static void clearMark(Terror t) {
        t.prey = null;
        t.closed = false;
        t.markedAt = -1000;
    }

    private static ServerPlayer nearestPlayer(ServerLevel level, Vec3 at, double reach) {
        ServerPlayer best = null;
        double bestD = reach * reach;
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            double d = p.distanceToSqr(at);
            if (d <= bestD) { bestD = d; best = p; }
        }
        return best;
    }

    // ------------------------------------------------------------------
    // Brought back (Mercy)
    // ------------------------------------------------------------------

    /** Someone has reached the renegade: it hunts nobody while the body changes. */
    static void reaching(Mob renegade) {
        Terror t = of(renegade);
        if (t == null) return;
        if (t.prey != null) t.prey.removeEffect(MobEffects.GLOWING);
        clearMark(t);
    }

    /**
     * The renegade was brought back ({@link Mercy}): the siege is over, saved, and whoever reached them ended it. Called
     * under the flash, before the body goes.
     */
    static void broughtBack(Mob renegade, ServerPlayer by, List<ServerPlayer> watching) {
        Terror t = of(renegade);
        if (t == null) return;
        int alive = t.alive();
        finish(t);
        for (UUID id : t.village)
            if (t.level.getEntity(id) instanceof Villager other && other.isAlive())
                t.level.playSound(null, other.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1, 1);
        Gift gift = Gift.read(renegade);
        com.jayptucker.heroesevolved.village.VillageMemory.record(t.level, t.bell, gift != null ? gift.name() : "a renegade",
                com.jayptucker.heroesevolved.village.VillageMemory.Outcome.SAVED, by, watching, alive, t.village.size());
    }

    // ------------------------------------------------------------------
    // Ruining the town (Trello #290)
    // ------------------------------------------------------------------

    /** A hole torn every this many ticks, out of at most this many blocks in all, from no further than this. */
    static final int WRECK_EVERY = 160, WRECK_MOST = 480;
    static final double WRECK_REACH = 10, WRECK_RADIUS = 1.75;

    /**
     * Its power turned on the village's houses: it walks to the nearest home (a bed's POI) and tears a hole round the
     * wall block nearest it. Nothing a player placed, no chest, bed, door, bell or workstation, and no natural ground;
     * not under {@code mobGriefing false}; not while a player it can reach keeps it busy. What it takes is kept to be
     * mended. {@code force} (tests, admin) skips the clock and the busy check. Returns how many blocks it tore out.
     */
    static int wreck(Terror t, long now, boolean force) {
        Mob r = t.renegade;
        ServerLevel level = t.level;
        if (!level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING) || t.wrecked.size() >= WRECK_MOST) return 0;
        GiftedMob g = GiftedMobs.of(r);
        if (g == null || g.casting != null || com.jayptucker.heroesevolved.dampener.Dampening.dampened(r) || Mercy.held(r)) return 0;
        if (!force && r.getTarget() instanceof net.minecraft.world.entity.player.Player p && p.isAlive() && !p.isSpectator()
                && !(g.wits != null && (g.wits.shuns(p) || g.wits.stuck()))) return 0;
        if (t.wreckAt == null || seed(t, t.wreckAt) == null) t.wreckAt = house(t);
        if (t.wreckAt == null) { t.nextWreck = now + WRECK_EVERY; return 0; }
        if (!force && r.distanceToSqr(Vec3.atCenterOf(t.wreckAt)) > WRECK_REACH * WRECK_REACH) {
            if (r.getNavigation().isDone()) r.getNavigation().moveTo(t.wreckAt.getX() + .5, t.wreckAt.getY(), t.wreckAt.getZ() + .5, 1.0);
            return 0;
        }
        BlockPos seed = seed(t, t.wreckAt);
        if (seed == null) { t.wreckAt = null; return 0; }
        r.getNavigation().stop();
        r.getLookControl().setLookAt(Vec3.atCenterOf(seed));
        int torn = 0;
        for (BlockPos p : BlockPos.betweenClosed(seed.offset(-2, -2, -2), seed.offset(2, 2, 2))) {
            if (p.distSqr(seed) > WRECK_RADIUS * WRECK_RADIUS || t.wrecked.size() >= WRECK_MOST) continue;
            var state = level.getBlockState(p);
            if (!wreckable(level, p, state)) continue;
            t.wrecked.add(p.immutable());
            t.wreckedAs.add(state);
            level.destroyBlock(p, false, r);
            torn++;
        }
        if (torn == 0) { t.wreckAt = null; return 0; }
        Gift gift = Gift.read(r);
        int colour = gift != null ? MimicColors.index(gift.power().getPath()) : 0;
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, seed.getX() + .5, seed.getY() + .5, seed.getZ() + .5, 2, .6, .6, .6, 0);
        SetPiecePayload.send(level, Piece.GIFT_MARK_BROKEN, Vec3.atCenterOf(seed), r.getEyePosition(), colour, null);
        level.playSound(null, seed, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.1F, 1.25F);
        r.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        t.nextWreck = now + WRECK_EVERY;
        if (now >= t.nextWreckShout) {
            t.nextWreckShout = now + 600;
            for (Villager v : Villages.members(level, t.bell))
                if (v.isAlive() && v.distanceToSqr(r) <= 32 * 32) {
                    com.jayptucker.heroesevolved.village.Shouts.say(level, v, "It's tearing the houses down!", 70);
                    break;
                }
        }
        return torn;
    }

    /** The nearest home of the village to it that still has a wall to tear, or null. */
    private static BlockPos house(Terror t) {
        Mob r = t.renegade;
        return t.level.getPoiManager().findAllClosestFirstWithType(h -> h.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.HOME),
                        pos -> pos.distSqr(t.bell) <= (double) Villages.RADIUS * Villages.RADIUS, r.blockPosition(), Villages.RADIUS,
                        net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY)
                .limit(8).map(com.mojang.datafixers.util.Pair::getSecond).filter(bed -> seed(t, bed) != null).findFirst().orElse(null);
    }

    /** The block of the house round {@code bed} that it tears at: the outside one nearest it. */
    private static BlockPos seed(Terror t, BlockPos bed) {
        ServerLevel level = t.level;
        Vec3 eye = t.renegade.getEyePosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(bed.offset(-4, -1, -4), bed.offset(4, 5, 4))) {
            var state = level.getBlockState(p);
            if (!wreckable(level, p, state)) continue;
            boolean open = false;
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) open |= level.getBlockState(p.relative(d)).isAir();
            if (!open) continue;
            double d = eye.distanceToSqr(Vec3.atCenterOf(p));
            if (d < bestD) { bestD = d; best = p.immutable(); }
        }
        return best;
    }

    /** A block of a house it may tear out: built, not ground; not a player's; nothing that holds things or is a job. */
    static boolean wreckable(ServerLevel level, BlockPos p, net.minecraft.world.level.block.state.BlockState state) {
        if (state.isAir() || !level.hasChunkAt(p) || !state.getFluidState().isEmpty() || state.hasBlockEntity()) return false;
        float hardness = state.getDestroySpeed(level, p);
        if (hardness < .3F || hardness >= 5) return false;
        if (state.is(net.minecraft.tags.BlockTags.DIRT) || state.is(net.minecraft.tags.BlockTags.SAND)
                || state.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.GRAVEL) || state.is(Blocks.FARMLAND)
                || state.is(Blocks.DIRT_PATH) || state.is(net.minecraft.tags.BlockTags.LEAVES) || state.is(net.minecraft.tags.BlockTags.BEDS)
                || state.is(net.minecraft.tags.BlockTags.DOORS) || state.is(net.minecraft.tags.BlockTags.REPLACEABLE)
                || state.is(Blocks.BELL) || state.getBlock() instanceof net.minecraft.world.level.block.DoublePlantBlock
                || state.is(net.minecraft.tags.BlockTags.CROPS)) return false;
        if (net.minecraft.world.entity.ai.village.poi.PoiTypes.forState(state).isPresent()) return false;
        return !com.jayptucker.heroesevolved.village.PlayerBuilt.is(level, p);
    }

    /** Tears a hole now, near or far, busy or not (tests, admin). */
    public static int wreckNow(Entity renegade) {
        Terror t = of(renegade);
        return t == null ? 0 : wreck(t, t.level.getGameTime(), true);
    }

    /** As unloading and loading again do (tests): its siege written to its data, paused, and taken up from the data. */
    static void reload(Mob renegade) {
        Terror t = of(renegade);
        if (t == null) return;
        save(t);
        pause(t);
        resume(renegade);
    }

    /** How many blocks a siege has torn out so far (tests, admin). */
    public static int wrecked(Entity renegade) {
        Terror t = of(renegade);
        return t == null ? 0 : t.wrecked.size();
    }

    /** The bell rings: the village hides, and raiders near the bell glow. */
    private static void ring(Terror t) {
        var state = t.level.getBlockState(t.bell);
        if (state.is(Blocks.BELL) && state.getBlock() instanceof BellBlock bell) bell.attemptToRing(t.renegade, t.level, t.bell, null);
        else t.level.playSound(null, t.bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2, 1);
    }

    /** React from the first flash of an uncontrolled gift, and keep the village sheltered while it is loose. */
    private static void frighten(ServerLevel level, BlockPos bell, LivingEntity danger, boolean shout) {
        Villager speaker = null;
        for (Villager v : Villages.members(level, bell)) {
            if (v == danger || !v.isAlive() || com.jayptucker.heroesevolved.entity.EntityCarryService.isBeingCarried(v)) continue;
            com.jayptucker.heroesevolved.village.Shouts.shelterOrRun(v, danger.position(), 24, false);
            if (speaker == null && v.distanceToSqr(danger) <= 32 * 32) speaker = v;
        }
        if (shout && speaker != null)
            com.jayptucker.heroesevolved.village.Shouts.say(level, speaker, "Get inside! Their gift's out of control!", 70);
    }

    private static Component words(Terror t) {
        Gift gift = Gift.read(t.renegade);
        String who = gift != null ? gift.name() : "One of us";
        return Component.literal("Help! " + who + " has turned on us! " + t.alive() + " of " + t.village.size() + " still alive.");
    }

    static List<ServerPlayer> watchers(Terror t) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : t.level.players())
            if (!p.isSpectator() && (p.blockPosition().distSqr(t.bell) <= (long) WATCH * WATCH || p.distanceToSqr(t.renegade) <= WATCH * WATCH))
                out.add(p);
        return out;
    }

    // ------------------------------------------------------------------
    // How it ends
    // ------------------------------------------------------------------

    /** The renegade died: whoever is left is saved. Called from {@code GiftedMobs.died}. */
    static void died(Mob mob, DamageSource source) {
        Terror t = of(mob);
        if (t == null) return;
        int alive = t.alive();
        List<ServerPlayer> watching = watchers(t);
        finish(t);
        for (UUID id : t.village)
            if (t.level.getEntity(id) instanceof Villager v && v.isAlive())
                t.level.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1, 1);
        if (alive > 0) {
            Gift gift = Gift.read(t.renegade);
            com.jayptucker.heroesevolved.village.VillageMemory.record(t.level, t.bell, gift != null ? gift.name() : "a renegade",
                    com.jayptucker.heroesevolved.village.VillageMemory.Outcome.SAVED,
                    source.getEntity() instanceof ServerPlayer killer ? killer : null, watching, alive, t.village.size());
        }
        List<ServerPlayer> told = EmergencyBand.sawOrHeard(watching, mob.position(), Vec3.atCenterOf(t.bell));
        // Hero of the Village and Mastery come with the village's thanks (VillageMemory.record, VillageThanks).
        for (ServerPlayer p : watching) {
            if (p == source.getEntity() || told.contains(p)) p.sendSystemMessage(Component.literal(alive == t.village.size() ? "The village is saved. Nobody was lost."
                    : alive > 0 ? "The village is saved. " + alive + " of " + t.village.size() + " made it." : "It's over, but nobody was left to save.")
                    .withStyle(alive > 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
    }

    /** Nobody left: the village has fallen, and the renegade stays where it is. */
    private static void fallen(Terror t) {
        t.fell = true;
        List<ServerPlayer> watching = watchers(t);
        finish(t);
        Gift gift = Gift.read(t.renegade);
        com.jayptucker.heroesevolved.village.VillageMemory.record(t.level, t.bell, gift != null ? gift.name() : "a renegade",
                com.jayptucker.heroesevolved.village.VillageMemory.Outcome.FALLEN, null, watching, 0, t.village.size());
        for (ServerPlayer p : EmergencyBand.sawOrHeard(watching, t.renegade.position(), Vec3.atCenterOf(t.bell)))
            p.sendSystemMessage(Component.literal("The village has fallen.").withStyle(ChatFormatting.DARK_RED));
    }

    /** It has gone on so long that the calls stop. The renegade is still there. */
    private static void quiet(Terror t) {
        finish(t);
    }

    @SubscribeEvent
    public static void villagerDied(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof AbstractVillager v)) return;
        for (Terror t : TERRORS.values())
            if (t.village.contains(v.getUUID()) && t.dead.add(v.getUUID())) {
                // One taken: the next waits its turn.
                t.nextKill = t.level.getGameTime() + killInterval();
                if (t.prey == v) clearMark(t);
                if (t.renegade.getTarget() == v) t.renegade.setTarget(null);
                for (ServerPlayer p : EmergencyBand.sawOrHeard(watchers(t), v.position(), Vec3.atCenterOf(t.bell)))
                    p.displayClientMessage(Component.literal("The village lost someone. " + t.alive() + " of " + t.village.size() + " left.")
                            .withStyle(ChatFormatting.RED), true);
            }
    }

    private static void finish(Terror t) {
        // What it tore down is put back by the village, if anyone is left to do it (village/Rebuild).
        if (!t.fell && !t.wrecked.isEmpty()) {
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < t.wrecked.size(); i++) order.add(i);
            order.sort(java.util.Comparator.comparingInt(i -> t.wrecked.get(i).getY()));
            List<BlockPos> at = new ArrayList<>();
            List<net.minecraft.world.level.block.state.BlockState> as = new ArrayList<>();
            for (int i : order) { at.add(t.wrecked.get(i)); as.add(t.wreckedAs.get(i)); }
            com.jayptucker.heroesevolved.village.Rebuild.mend(t.level, t.bell, at.getFirst(), at, as);
        }
        t.wrecked.clear();
        t.wreckedAs.clear();
        TERRORS.remove(t.renegade.getUUID());
        t.renegade.getPersistentData().remove(TAG);
        if (t.call != null) EmergencyBand.end(t.call);
        VillageTickets.release(t.key());
        TURNED.values().remove(t.renegade);
    }

    /** Ends a siege with nothing more happening (admin, tests). */
    public static void cancel(Entity renegade) {
        Terror t = of(renegade);
        if (t != null) finish(t);
    }

    /** Its turn comes now, and the ring has already closed on the nearest of its village (tests, admin). */
    public static void hurry(Entity renegade) {
        Terror t = of(renegade);
        if (t == null) return;
        long now = t.level.getGameTime();
        t.nextKill = now;
        Villager prey = nearest(t);
        if (prey == null) return;
        mark(t, prey, now);
        t.markedAt = now - SiegeGeometry.MARK_TICKS;
        t.closed = true;
    }

    /** Marks {@code prey} now, the ring {@code age} ticks along (tests, previews). */
    public static void mark(Entity renegade, Villager prey, int age) {
        Terror t = of(renegade);
        if (t == null || prey == null) return;
        long now = t.level.getGameTime();
        mark(t, prey, now);
        t.markedAt = now - age;
    }

    public static int cancelAll() {
        int turning = TURNING.size();
        for (Turning t : List.copyOf(TURNING)) {
            var speed = t.villager.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(TURN_ROOT);
            VillageTickets.release(t.key());
        }
        TURNING.clear();
        for (Mob m : List.copyOf(RESUMING)) m.getPersistentData().remove(TAG);
        RESUMING.clear();
        List<Terror> all = all();
        for (Terror t : all) finish(t);
        return all.size() + turning;
    }

    public static int turningCount() { return TURNING.size(); }

    /** Off the map for now: the call stops; its data still has the siege. */
    private static void pause(Terror t) {
        TERRORS.remove(t.renegade.getUUID());
        if (t.call != null) EmergencyBand.end(t.call);
        VillageTickets.release(t.key());
    }

    // ------------------------------------------------------------------
    // Keeping it through unloading and restarts
    // ------------------------------------------------------------------

    private static void save(Terror t) {
        CompoundTag tag = new CompoundTag();
        long now = t.level.getGameTime();
        tag.putLong("bell", t.bell.asLong());
        tag.putLong("elapsed", now - t.startedAt);
        tag.putLong("untilKill", Math.max(0, t.nextKill - now));
        ListTag village = new ListTag(), dead = new ListTag();
        for (UUID id : t.village) village.add(NbtUtils.createUUID(id));
        for (UUID id : t.dead) dead.add(NbtUtils.createUUID(id));
        tag.put("village", village);
        tag.put("dead", dead);
        saveWreck(t, tag);
        t.renegade.getPersistentData().put(TAG, tag);
    }

    /**
     * What it tore out, so the siege's end mends it after a restart too. Positions, and an index into a palette of states;
     * written anew only when the list has changed (it only grows, until the end clears it), as this runs every second.
     */
    private static void saveWreck(Terror t, CompoundTag tag) {
        if (t.wrecked.isEmpty()) return;
        CompoundTag old = t.renegade.getPersistentData().getCompound(TAG);
        if (old.getLongArray("wrecked").length == t.wrecked.size() && old.contains("wreckedAs") && old.contains("wreckPalette")) {
            tag.put("wrecked", old.get("wrecked"));
            tag.put("wreckedAs", old.get("wreckedAs"));
            tag.put("wreckPalette", old.get("wreckPalette"));
            return;
        }
        long[] at = new long[t.wrecked.size()];
        int[] as = new int[at.length];
        ListTag palette = new ListTag();
        Map<net.minecraft.world.level.block.state.BlockState, Integer> index = new HashMap<>();
        for (int i = 0; i < at.length; i++) {
            at[i] = t.wrecked.get(i).asLong();
            var state = t.wreckedAs.get(i);
            Integer k = index.get(state);
            if (k == null) { k = palette.size(); index.put(state, k); palette.add(NbtUtils.writeBlockState(state)); }
            as[i] = k;
        }
        tag.putLongArray("wrecked", at);
        tag.putIntArray("wreckedAs", as);
        tag.put("wreckPalette", palette);
    }

    private static void load(Terror t) {
        CompoundTag tag = t.renegade.getPersistentData().getCompound(TAG);
        long now = t.level.getGameTime();
        t.startedAt = now - tag.getLong("elapsed");
        t.nextKill = now + tag.getLong("untilKill");
        for (Tag id : tag.getList("village", Tag.TAG_INT_ARRAY)) t.village.add(NbtUtils.loadUUID(id));
        for (Tag id : tag.getList("dead", Tag.TAG_INT_ARRAY)) t.dead.add(NbtUtils.loadUUID(id));
        long[] at = tag.getLongArray("wrecked");
        int[] as = tag.getIntArray("wreckedAs");
        List<net.minecraft.world.level.block.state.BlockState> palette = new ArrayList<>();
        for (Tag s : tag.getList("wreckPalette", Tag.TAG_COMPOUND))
            palette.add(NbtUtils.readBlockState(net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(), (CompoundTag) s));
        for (int i = 0; i < Math.min(at.length, as.length); i++) {
            // A block whose mod is gone reads as air: mending that would clear whatever stands there now.
            if (as[i] < 0 || as[i] >= palette.size() || palette.get(as[i]).isAir()) continue;
            t.wrecked.add(BlockPos.of(at[i]));
            t.wreckedAs.add(palette.get(as[i]));
        }
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob m && m.getPersistentData().contains(TAG)) RESUMING.add(m);
    }

    private static void resume(Mob m) {
        if (m.isRemoved() || !m.isAlive() || TERRORS.containsKey(m.getUUID()) || !(m.level() instanceof ServerLevel level)) return;
        BlockPos bell = BlockPos.of(m.getPersistentData().getCompound(TAG).getLong("bell"));
        begin(m, level, bell, false);
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { clear(); }

    /** Forgets every siege without ending any (their renegades keep their data). */
    public static void clear() {
        for (Terror t : List.copyOf(TERRORS.values())) pause(t);
        TERRORS.clear();
        RESUMING.clear();
        for (Turning t : TURNING) VillageTickets.release(t.key());
        TURNING.clear();
        TURNED.clear();
    }
}
