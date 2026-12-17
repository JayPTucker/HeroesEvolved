package com.jayptucker.heroesevolved.capture;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.company.Camp;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.compat.worn.WornGear;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Company taking a player (December 2026). A player {@link Downed} by an agent is walked up to and cuffed
 * ({@link Cuffs}, the Company's own pair); a hood goes on and they black out on the road, and wake in the cell of a
 * holding camp pitched 96 to 160 blocks off ({@link Camp#captured}), their gear locked in the field office.
 * <ul>
 *   <li>Word goes out on the emergency band to anyone with a radio: a friend can come for them.</li>
 *   <li>Alone, they can get out: struggle free where no guard sees, work the loose bar at the back of the cell out,
 *       slip past the guards, and find the locker's code in the office.</li>
 *   <li>Seen struggling or out of the cell, the guards are called; downed again, they wake back in the cell.</li>
 *   <li>Held five minutes, the doctor injects the Shanti strain and lets them go.</li>
 * </ul>
 * The gear (inventory, armour, off hand, baubles in Curios or Accessories slots, a Traveler's Backpack, backpacks equipped
 * with Backpacked) is kept in the
 * player's persisted data, so it survives a death or a logout, and it comes back from the locker, or by itself once no
 * camp holds them.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Capture {
    private Capture() {}

    public static final String GEAR = HeroesEvolved.MOD_ID + ":held_gear";
    /** How close an agent comes to cuff, how far one is looked for, and how long a hooded player waits for a camp. */
    public static final double CUFF_REACH = 2.2, CALL = 32;
    public static final int HOODED = 2400;

    private record Coming(ServerPlayer player, CompanyAgentEntity agent) {}
    private static final Map<UUID, Coming> COMING = new HashMap<>();
    private record Transit(ServerPlayer player, long since) {}
    private static final Map<UUID, Transit> TRANSIT = new HashMap<>();

    // ------------------------------------------------------------------
    // Taken
    // ------------------------------------------------------------------

    /** {@code p} is down: {@code agent} (or the nearest agent standing) comes to cuff them. */
    public static void come(@Nullable CompanyAgentEntity agent, ServerPlayer p) {
        if (agent == null || !agent.isAlive() || agent.outCold()) agent = nearest(p);
        if (agent == null) return;
        COMING.put(p.getUUID(), new Coming(p, agent));
        agent.setTarget(null);
    }

    /** Whether an agent is on his way to cuff {@code p}. */
    public static boolean coming(ServerPlayer p) { return COMING.containsKey(p.getUUID()); }

    /** Whether {@code p} is hooded on the way to a camp. */
    public static boolean inTransit(ServerPlayer p) { return TRANSIT.containsKey(p.getUUID()); }

    /**
     * The one question: whether the Company already has {@code e} in hand, down or hooded on the road, so no agent or
     * drone takes them for a target or hurts them (a hooded captive re-downed would be taken twice).
     */
    public static boolean secured(@Nullable Entity e) {
        return Downed.downed(e) || e instanceof ServerPlayer p && inTransit(p);
    }

    private static @Nullable CompanyAgentEntity nearest(ServerPlayer p) {
        CompanyAgentEntity best = null;
        for (CompanyAgentEntity a : p.serverLevel().getEntitiesOfClass(CompanyAgentEntity.class, p.getBoundingBox().inflate(CALL),
                a -> a.isAlive() && !a.outCold()))
            if (best == null || a.distanceToSqr(p) < best.distanceToSqr(p)) best = a;
        return best;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!COMING.isEmpty()) for (Coming c : List.copyOf(COMING.values())) {
            ServerPlayer p = c.player;
            if (p.isRemoved() || !Downed.downed(p)) { COMING.remove(p.getUUID()); continue; }
            CompanyAgentEntity a = c.agent;
            if (!a.isAlive() || a.isRemoved() || a.outCold() || a.level() != p.level()) {
                a = nearest(p);
                if (a == null) { COMING.remove(p.getUUID()); continue; }
                COMING.put(p.getUUID(), new Coming(p, a));
            }
            a.setTarget(null);
            if (a.distanceTo(p) > CUFF_REACH) {
                if (p.level().getGameTime() % 10 == 0) {
                    // An operation's agent walks on its errand; one on his own is steered straight.
                    if (a.onErrand()) a.walkTo(p.position(), 1.1);
                    else a.getNavigation().moveTo(p.getX(), p.getY(), p.getZ(), 1.1);
                }
                continue;
            }
            COMING.remove(p.getUUID());
            cuff(p, a);
        }
        if (!TRANSIT.isEmpty()) for (Transit t : List.copyOf(TRANSIT.values())) {
            ServerPlayer p = t.player;
            if (p.isRemoved()) { TRANSIT.remove(p.getUUID()); continue; }
            if (p.level().getGameTime() - t.since > HOODED) dropped(p);
        }
    }

    /** {@code agent} cuffs the downed {@code p}: back to the cell they broke out of, or hooded and off to a new camp. */
    public static void cuff(ServerPlayer p, CompanyAgentEntity agent) {
        Downed.end(p);
        p.setHealth(Math.max(p.getHealth(), Downed.REVIVED));
        if (!Cuffs.cuffed(p)) Cuffs.cuff(p, true);
        Camp held = Camp.holding(p);
        if (held != null) { held.recapture(p); return; }
        hood(p);
        // Taken again before their camp is up: that camp is still theirs (one camp each, its clock running on).
        if (Camp.pendingFor(p)) { TRANSIT.putIfAbsent(p.getUUID(), new Transit(p, p.level().getGameTime())); return; }
        TRANSIT.put(p.getUUID(), new Transit(p, p.level().getGameTime()));
        Camp.captured(p.serverLevel(), p, p.position());
    }

    private static void hood(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, HOODED + 200, 0, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, HOODED + 200, 0, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, HOODED + 200, 6, false, false, false));
        p.sendSystemMessage(Component.translatable("capture.heroesevolved.hooded").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }

    private static void unhood(ServerPlayer p) {
        TRANSIT.remove(p.getUUID());
        p.removeEffect(MobEffects.BLINDNESS);
        p.removeEffect(MobEffects.DARKNESS);
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    /** The camp is up and {@code p} is in its cell (Camp calls this): the hood comes off and the gear goes in the locker. */
    public static void arrived(ServerPlayer p) {
        unhood(p);
        confiscate(p);
        p.level().playSound(null, p.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.HOSTILE, 1F, 0.7F);
        p.sendSystemMessage(Component.translatable("capture.heroesevolved.arrived").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** No camp could be pitched: they are left by the road, hood off, still cuffed. */
    public static void dropped(ServerPlayer p) {
        if (!TRANSIT.containsKey(p.getUUID())) return;
        unhood(p);
        p.sendSystemMessage(Component.translatable("capture.heroesevolved.dropped").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** {@code p} struggled out of the Company's cuffs. */
    public static void brokeFree(ServerPlayer p) {
        Camp held = Camp.holding(p);
        if (held != null) p.sendSystemMessage(Component.translatable("capture.heroesevolved.free_hands").withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------
    // Gear
    // ------------------------------------------------------------------

    private static CompoundTag kept(Player p) { return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG); }

    /** Whether the Company holds {@code p}'s gear. */
    public static boolean holdsGear(Player p) { return kept(p).contains(GEAR); }

    /** Takes everything {@code p} carries and wears (once: gear already held is never written over). */
    public static void confiscate(ServerPlayer p) {
        if (holdsGear(p)) return;
        var registries = p.registryAccess();
        CompoundTag gear = new CompoundTag();
        ListTag items = new ListTag();
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            CompoundTag e = new CompoundTag();
            e.putInt("Slot", i);
            e.put("Item", s.save(registries));
            items.add(e);
        }
        inv.clearContent();
        gear.put("Inventory", items);
        gear.put("Worn", WornGear.take(p, registries));
        CompoundTag k = kept(p);
        k.put(GEAR, gear);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, k);
        p.inventoryMenu.broadcastChanges();
    }

    /** Gives {@code p} back everything that was taken, to the slots it came from where they are free. */
    public static boolean giveBack(ServerPlayer p, String line) {
        if (!holdsGear(p)) return false;
        CompoundTag k = kept(p);
        CompoundTag gear = k.getCompound(GEAR);
        k.remove(GEAR);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, k);
        var registries = p.registryAccess();
        List<ItemStack> loose = new ArrayList<>();
        Inventory inv = p.getInventory();
        for (Tag t : gear.getList("Inventory", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            ItemStack s = ItemStack.parseOptional(registries, e.getCompound("Item"));
            int slot = e.getInt("Slot");
            if (s.isEmpty()) continue;
            if (slot >= 0 && slot < inv.getContainerSize() && inv.getItem(slot).isEmpty()) inv.setItem(slot, s);
            else loose.add(s);
        }
        loose.addAll(WornGear.give(p, gear.getList("Worn", Tag.TAG_COMPOUND), registries));
        for (ItemStack s : loose) if (!inv.add(s)) p.drop(s, false);
        p.inventoryMenu.broadcastChanges();
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 1F, 1F);
        if (line != null) p.sendSystemMessage(Component.translatable(line).withStyle(ChatFormatting.GREEN));
        return true;
    }

    /** Empties {@code owner}'s held gear onto the ground at {@code at} (a friend opened the locker for them). */
    public static boolean spill(ServerPlayer owner, ServerLevel level, BlockPos at) {
        if (!holdsGear(owner)) return false;
        CompoundTag k = kept(owner);
        CompoundTag gear = k.getCompound(GEAR);
        k.remove(GEAR);
        owner.getPersistentData().put(Player.PERSISTED_NBT_TAG, k);
        var registries = owner.registryAccess();
        Vec3 c = Vec3.atCenterOf(at).add(0, 0.6, 0);
        for (String list : new String[] {"Inventory", "Worn"})
            for (Tag t : gear.getList(list, Tag.TAG_COMPOUND)) {
                ItemStack s = ItemStack.parseOptional(registries, ((CompoundTag) t).getCompound("Item"));
                if (s.isEmpty()) continue;
                var item = new net.minecraft.world.entity.item.ItemEntity(level, c.x, c.y, c.z, s);
                item.setPickUpDelay(10);
                level.addFreshEntity(item);
            }
        return true;
    }

    // ------------------------------------------------------------------
    // The camp's locks: the cell gate, the loose bar, the locker and its code
    // ------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Camp camp = Camp.at(p.serverLevel(), event.getPos());
        if (camp != null && camp.use(p, event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hit(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        Camp camp = Camp.at(p.serverLevel(), event.getPos());
        if (camp != null && camp.hit(p, event.getPos())) event.setCanceled(true);
    }

    // ------------------------------------------------------------------
    // Coming and going
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && Camp.holding(p) == null) giveBack(p, "capture.heroesevolved.gear_returned");
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        TRANSIT.remove(p.getUUID());
        Camp.dropPending(p);
        Camp held = Camp.holding(p);
        if (held != null) held.lost(p);
        giveBack(p, "capture.heroesevolved.gear_returned");
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        COMING.remove(p.getUUID());
        TRANSIT.remove(p.getUUID());
        Camp.dropPending(p);
        Camp held = Camp.holding(p);
        if (held != null) held.lost(p);
    }

    /** Forgets everyone on the way (tests, server stop). */
    public static void clear() {
        COMING.clear();
        TRANSIT.clear();
    }
}
