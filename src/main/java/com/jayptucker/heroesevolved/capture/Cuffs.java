package com.jayptucker.heroesevolved.capture;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.CuffsPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Dampener Cuffs on a player (December 2026). A cuffed player can walk, run, crouch and jump, but their hands are
 * bound behind them: no hitting, mining, placing, using, opening, picking up or firing a gun ({@code Jamming.jammed}),
 * and their power is off ({@code Dampening.dampened}). The cuffs stay on until a friend unlocks them (crouch and use an
 * empty hand on them) or the wearer struggles free.
 *
 * <p><b>Struggling.</b> The wearer is shown one arrow key at a time and presses it. Each right key counts once every
 * {@link #PRESS_GAP} ticks and moves them {@link #STEP} of the way out ({@link #PRESSES} presses, so at best about
 * {@link #PRESSES} × {@link #PRESS_GAP} / 20 = 20 seconds and about a minute at a careless pace); a wrong key costs a step
 * back. Struggling is plain to anyone near: the body thrashes, the chain rattles, sparks jump from the cuffs. Being hit
 * stops it: a quarter of the progress is lost and the wearer can't struggle for {@link #HIT_PAUSE} ticks.
 *
 * <p>The state lives in the player's persistent data, so it survives logging out; who's cuffed is mirrored to every
 * client that can see them ({@link CuffsPayload}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Cuffs {
    private Cuffs() {}

    public static final String KEY = HeroesEvolved.MOD_ID + ":cuffs";
    public static final int PRESSES = 40, PRESS_GAP = 10, HIT_PAUSE = 60, SHOWN = 30;
    public static final float STEP = 1F / PRESSES, HIT_LOSS = 0.25F;
    /** Keys in the order the wire carries them: up, down, left, right. */
    public static final int UP = 0, DOWN = 1, LEFT = 2, RIGHT = 3;

    // ------------------------------------------------------------------
    // The one question
    // ------------------------------------------------------------------

    /** On a client: the ids of players it has been told wear cuffs ({@link CuffsPayload}). */
    public static final java.util.Set<Integer> CLIENT = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Whether {@code entity} is a player in cuffs (on a client, as far as it has been told). */
    public static boolean cuffed(Entity entity) {
        if (!(entity instanceof Player p)) return false;
        return p.level().isClientSide ? CLIENT.contains(p.getId()) : tag(p) != null;
    }

    /** Whether {@code entity} is struggling right now (pressed a right key in the last {@link #SHOWN} ticks). */
    public static boolean struggling(Entity entity) {
        CompoundTag t = entity instanceof Player p ? tag(p) : null;
        return t != null && entity.level().getGameTime() - t.getLong("Pressed") < SHOWN;
    }

    /** How far out of the cuffs {@code player} is, 0 to 1. */
    public static float progress(Player player) {
        CompoundTag t = tag(player);
        return t == null ? 0 : t.getFloat("Progress");
    }

    private static CompoundTag tag(Player p) {
        CompoundTag data = p.getPersistentData();
        return data.contains(KEY) ? data.getCompound(KEY) : null;
    }

    // ------------------------------------------------------------------
    // On and off
    // ------------------------------------------------------------------

    /** Puts cuffs on {@code target}; {@code company} if the Company did it (a captured player's). */
    public static void cuff(ServerPlayer target, boolean company) {
        CompoundTag t = new CompoundTag();
        t.putFloat("Progress", 0);
        t.putInt("Want", target.getRandom().nextInt(4));
        t.putLong("Pressed", -1000);
        t.putLong("Paused", -1000);
        t.putLong("Last", -1000);
        t.putBoolean("Company", company);
        target.getPersistentData().put(KEY, t);
        target.stopUsingItem();
        target.closeContainer();
        target.level().playSound(null, target.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1F, 0.7F);
        target.level().playSound(null, target.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6F, 1.8F);
        target.sendSystemMessage(Component.translatable("cuffs.heroesevolved.on").withStyle(ChatFormatting.RED));
        sync(target);
    }

    /** Takes them off; {@code broken} if struggled out of (nothing drops), otherwise a pair drops at their feet. */
    public static void release(ServerPlayer target, boolean broken) {
        CompoundTag t = tag(target);
        if (t == null) return;
        boolean company = t.getBoolean("Company");
        target.getPersistentData().remove(KEY);
        ServerLevel level = target.serverLevel();
        if (broken) {
            level.playSound(null, target.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.2F, 0.8F);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + 1, target.getZ(), 24, 0.3, 0.3, 0.3, 0.2);
            target.sendSystemMessage(Component.translatable("cuffs.heroesevolved.broke").withStyle(ChatFormatting.GREEN));
            if (company) Capture.brokeFree(target);
        } else {
            level.playSound(null, target.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 1F, 1.4F);
            if (!company) target.spawnAtLocation(new ItemStack(CaptureItems.DAMPENER_CUFFS.get()));
            target.sendSystemMessage(Component.translatable("cuffs.heroesevolved.off").withStyle(ChatFormatting.GREEN));
        }
        sync(target);
    }

    /** Whether {@code by} may cuff {@code target}: downed, asleep, crouching to let them, or dampened, and fair game. */
    public static boolean mayCuff(ServerPlayer by, ServerPlayer target) {
        if (by == target || cuffed(target) || target.isSpectator() || target.isCreative()) return false;
        if (target.isShiftKeyDown()) return true;
        boolean helpless = Downed.downed(target) || target.isSleeping()
                || com.jayptucker.heroesevolved.dampener.Dampening.dampened(target);
        return helpless && by.canHarmPlayer(target);
    }

    // ------------------------------------------------------------------
    // Struggling
    // ------------------------------------------------------------------

    /** The wearer pressed {@code key}: counts it, rattles the chain, and frees them at the end. */
    public static void press(ServerPlayer p, int key) { press(p, key, p.level().getGameTime()); }

    /** The arrow key {@code p} should press next (-1 when not cuffed). */
    public static int want(Player p) {
        CompoundTag t = tag(p);
        return t == null ? -1 : t.getInt("Want");
    }

    /** As {@link #press(ServerPlayer, int)}, at game time {@code now} (tests press many times in one tick). */
    static void press(ServerPlayer p, int key, long now) {
        CompoundTag t = tag(p);
        if (t == null || key < 0 || key > 3) return;
        // Times from another clock (a world loaded from an older save) would hold the struggle up for good.
        if (t.getLong("Last") > now || t.getLong("Paused") > now + HIT_PAUSE) fresh(t);
        if (now < t.getLong("Paused") || now - t.getLong("Last") < PRESS_GAP) return;
        t.putLong("Last", now);
        float progress = t.getFloat("Progress");
        ServerLevel level = p.serverLevel();
        if (key != t.getInt("Want")) {
            t.putFloat("Progress", Math.max(0, progress - STEP));
            level.playSound(null, p.blockPosition(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.5F, 0.6F);
            sync(p);
            return;
        }
        progress += STEP;
        t.putFloat("Progress", progress);
        t.putLong("Pressed", now);
        t.putInt("Want", (t.getInt("Want") + 1 + p.getRandom().nextInt(3)) % 4);
        // Plain to anyone near: a rattle, sparks at the wrists.
        level.playSound(null, p.blockPosition(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1F, 0.8F + p.getRandom().nextFloat() * 0.4F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 0.85, p.getZ(), 4, 0.15, 0.1, 0.15, 0.08);
        if (progress >= 1 - 1e-4) { release(p, true); return; }
        sync(p);
    }

    @SubscribeEvent
    public static void hurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getNewDamage() <= 0) return;
        CompoundTag t = tag(p);
        if (t == null) return;
        long now = p.level().getGameTime();
        t.putFloat("Progress", Math.max(0, t.getFloat("Progress") - HIT_LOSS));
        t.putLong("Paused", now + HIT_PAUSE);
        t.putLong("Pressed", -1000);
        sync(p);
    }

    // ------------------------------------------------------------------
    // No hands
    // ------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void useItem(PlayerInteractEvent.RightClickItem event) { if (bound(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void useBlock(PlayerInteractEvent.RightClickBlock event) { if (bound(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hitBlock(PlayerInteractEvent.LeftClickBlock event) { if (bound(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void touch(PlayerInteractEvent.EntityInteract event) {
        if (bound(event.getEntity())) { event.setCanceled(true); return; }
        // A friend crouching with an empty hand unlocks them.
        if (event.getEntity() instanceof ServerPlayer friend && event.getTarget() instanceof ServerPlayer wearer && cuffed(wearer)
                && friend.isShiftKeyDown() && friend.getItemInHand(event.getHand()).isEmpty()) {
            release(wearer, false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void touchAt(PlayerInteractEvent.EntityInteractSpecific event) { if (bound(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void attack(AttackEntityEvent event) { if (bound(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mine(BlockEvent.BreakEvent event) { if (bound(event.getPlayer())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void place(BlockEvent.EntityPlaceEvent event) { if (bound(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent
    public static void pickup(ItemEntityPickupEvent.Pre event) { if (bound(event.getPlayer())) event.setCanPickup(TriState.FALSE); }

    /** No hands: cuffed or downed (both sides, so a client doesn't show a block it never placed). */
    static boolean bound(Entity e) { return cuffed(e) || Downed.downed(e); }

    // ------------------------------------------------------------------
    // Telling clients
    // ------------------------------------------------------------------

    /** Sends {@code p}'s cuffs to them and everyone who can see them. */
    public static void sync(ServerPlayer p) {
        CompoundTag t = tag(p);
        CuffsPayload payload = t == null ? new CuffsPayload(p.getId(), false, false, 0, -1, 0)
                : new CuffsPayload(p.getId(), true, struggling(p), t.getFloat("Progress"), t.getInt("Want"),
                        (int) Math.max(0, t.getLong("Paused") - p.level().getGameTime()));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, payload);
    }

    /** Forgets the struggle's timers (not its progress): a new session starts with the key free (Trello #279). */
    private static void fresh(CompoundTag t) {
        t.putLong("Pressed", -1000);
        t.putLong("Paused", -1000);
        t.putLong("Last", -1000);
    }

    /**
     * Back in the world still cuffed (Trello #279: the struggle stopped working after relogging): the timers start
     * fresh, and the state goes to their client now and again a second later ({@link #tick}), in case the first arrived
     * before the client was ready for it.
     */
    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        CompoundTag t = tag(p);
        if (t != null) fresh(t);
        sync(p);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        // Death takes the cuffs off. The tag died with the old body (a respawn copies only the persisted tag), but the new
        // body keeps its entity id and clients keep cuffed players by id, so they are always told.
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        p.getPersistentData().remove(KEY);
        sync(p);
    }

    /**
     * Someone coming into view learns whether they are cuffed, uncuffed too: a watcher who saw them die cuffed and wasn't
     * near where they came back still holds their entity id (a respawn keeps it).
     */
    @SubscribeEvent
    public static void seen(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof ServerPlayer wearer) || !(event.getEntity() instanceof ServerPlayer watcher)) return;
        CompoundTag t = tag(wearer);
        PacketDistributor.sendToPlayer(watcher, t == null ? new CuffsPayload(wearer.getId(), false, false, 0, -1, 0)
                : new CuffsPayload(wearer.getId(), true, struggling(wearer), t.getFloat("Progress"), -1, 0));
    }

    /** Every second: a struggle that has gone quiet stops showing. */
    @SubscribeEvent
    public static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        CompoundTag t = tag(p);
        if (t != null && p.tickCount == 20) { sync(p); return; }
        long quiet = t == null ? -1 : p.level().getGameTime() - t.getLong("Pressed");
        if (quiet >= SHOWN && quiet < SHOWN + 10) sync(p);
    }
}
