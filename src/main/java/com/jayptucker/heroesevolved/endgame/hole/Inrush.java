package com.jayptucker.heroesevolved.endgame.hole;

import com.jayptucker.heroesevolved.endgame.DeathRehearsal;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The hole's inrush (docs/the-living-seal.md, "His death and the black hole"), for everyone who watched his death's film
 * ({@link LastCut#scene()}): as it takes him they turn from it and fight it, leaning hard away, yanked back a step at a
 * time ({@link HoleGeometry#JOLT_EVERY}), while it tears things out of their packs; then it sweeps them off their feet
 * one after another and hauls them tumbling into its heart, where it holds them ({@link BlackHole#take}). Their film
 * goes on to the island being eaten. What it tears out is gone for good. Beats are {@link HoleGeometry}'s. With Peter or
 * Claire in the scene it takes them first (endgame/Reckoning): the players brace against it all through that, and it only
 * begins to drag, tear and sweep them once the two are gone.
 */
public final class Inrush {
    private Inrush() {}

    /** Each one's place in the order it sweeps them in, and how many there are. */
    private static final Map<UUID, Integer> SLOT = new HashMap<>();
    private static int count;
    /** How long it deals with Peter and Claire before it turns on the players (0 with neither there). */
    private static int first;
    /** When (ticks into the inrush) it tears something out of each one's pack. */
    private static final Map<UUID, int[]> TEARS = new HashMap<>();
    /** Where each was as it swept them off their feet, and the way they swing round it. */
    private static final Map<UUID, Vec3> SWEPT_FROM = new HashMap<>();

    /** It opens: everyone in his death's film fights it, in the film's order (the wounded stabber last). */
    static void begin(List<ServerPlayer> scene, RandomSource random) { begin(scene, random, 0); }

    /** As above, {@code pair} ticks after it has taken Peter and Claire. */
    public static void begin(List<ServerPlayer> scene, RandomSource random, int pair) {
        forget();
        first = pair;
        count = scene.size();
        for (int i = 0; i < scene.size(); i++) {
            UUID id = scene.get(i).getUUID();
            SLOT.put(id, i);
            // None to TEAR_MOST things from each pack, at random times while they fight it.
            int n = random.nextInt(HoleGeometry.TEAR_MOST + 2) - (random.nextInt(4) == 0 ? 1 : 0);
            n = Math.clamp(n, 0, HoleGeometry.TEAR_MOST);
            int[] at = new int[n];
            int span = HoleGeometry.swept(i, count) - HoleGeometry.INRUSH_FROM - 16;
            for (int k = 0; k < n; k++) at[k] = HoleGeometry.INRUSH_FROM + 10 + random.nextInt(Math.max(1, span));
            TEARS.put(id, at);
        }
    }

    /** Whether {@code id} fights it as part of his death's film (not drawn round its ring). */
    public static boolean in(UUID id) { return SLOT.containsKey(id); }

    public static void forget() {
        for (UUID id : SLOT.keySet()) BlackHole.whole(id);
        SLOT.clear(); TEARS.clear(); SWEPT_FROM.clear(); count = first = 0;
    }

    /** One tick of it on {@code p}, {@code since} ticks after it opened, its heart at {@code core}. */
    public static void tick(ServerPlayer p, ServerLevel end, Vec3 core, int since) {
        Integer slot = SLOT.get(p.getUUID());
        if (slot == null) return;
        p.fallDistance = 0;
        Vec3 mid = p.position().add(0, p.getBbHeight() / 2, 0);
        int sweep = HoleGeometry.swept(slot, count);
        // On their feet against it: nobody flies out of it, or hangs in the air bracing.
        com.jayptucker.heroesevolved.endgame.LastCut.down(p);
        if (since < HoleGeometry.INRUSH_FROM) return;
        if (since == HoleGeometry.INRUSH_FROM) {
            // Turned from it, braced, leaning hard away.
            Vec3 away = LastCutGeometry.facing(core, p.position(), p.getLookAngle());
            EndBattle.place(p, end, p.position(), LastCutGeometry.yaw(away), 14);
            ArmPosePayload.show(p, ArmPose.END_RESIST, first + sweep - HoleGeometry.INRUSH_FROM + 4);
        }
        // Peter and Claire first.
        since -= first;
        if (since < HoleGeometry.INRUSH_FROM) return;
        // Then it begins to tear their power out of them, until it takes them.
        if (since == HoleGeometry.INRUSH_FROM) BlackHole.tearPower(p, core, sweep + HoleGeometry.SWEEP_TICKS - HoleGeometry.INRUSH_FROM);
        if (since < sweep) {
            int into = since - HoleGeometry.INRUSH_FROM - (int) com.jayptucker.heroesevolved.endgame.LastCutMotion.BRACED;
            Vec3 flat = new Vec3(core.x - p.getX(), 0, core.z - p.getZ());
            // Yanked back toward it, a step at a time, never under where it hangs (the exit portal is there).
            if (into >= 0 && into % HoleGeometry.JOLT_EVERY == 0 && flat.length() > HoleGeometry.JOLT_NEAREST) {
                Vec3 v = flat.normalize().scale(HoleGeometry.JOLT);
                p.setDeltaMovement(v.x, Math.max(p.getDeltaMovement().y, .05), v.z);
                p.hurtMarked = true;
            }
            int[] tears = TEARS.get(p.getUUID());
            if (tears != null) for (int at : tears) if (at == since) tear(p, end, core);
            return;
        }
        if (since == sweep) {
            SWEPT_FROM.put(p.getUUID(), p.position());
            ArmPosePayload.show(p, ArmPose.END_SWEPT, HoleGeometry.SWEEP_TICKS + 20);
            end.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.4F, .5F);
            com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("The black hole sweeps {} off their feet", p.getGameProfile().getName());
        }
        Vec3 from = SWEPT_FROM.getOrDefault(p.getUUID(), p.position());
        float k = (since - sweep + 1) / (float) HoleGeometry.SWEEP_TICKS;
        if (k >= 1 || mid.distanceTo(core) <= HoleGeometry.CORE) {
            // (Only shown to them, from the console: it ends here, and nothing holds them.)
            if (DeathRehearsal.showing(p)) DeathRehearsal.taken(p); else BlackHole.take(p, "sylar", true);
            return;
        }
        // Along a block's flight into the heart, faster and faster, swinging round it.
        Vec3 next = HoleGeometry.sweep(from, core, k, (slot & 1) == 0 ? 1 : -1);
        Vec3 v = next.subtract(p.position());
        if (v.length() > 3.5) v = v.normalize().scale(3.5);
        p.setDeltaMovement(v);
        p.hurtMarked = true;
    }

    /** It tears one thing out of {@code p}'s pack (never what they wear, never the one-of-a-kind or what was just won). */
    public static void tear(ServerPlayer p, ServerLevel end, @Nullable Vec3 core) {
        // No hole, nothing to tear toward (a set piece with no target can't be sent over the network).
        if (core == null) return;
        Inventory inv = p.getInventory();
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (i >= Inventory.INVENTORY_SIZE && i != Inventory.SLOT_OFFHAND) continue;
            if (tearable(inv.getItem(i))) slots.add(i);
        }
        if (slots.isEmpty()) return;
        int slot = slots.get(p.getRandom().nextInt(slots.size()));
        ItemStack stack = inv.getItem(slot);
        if (DeathRehearsal.showing(p)) p.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(-2, 0, slot, ItemStack.EMPTY));
        else {
            inv.setItem(slot, ItemStack.EMPTY);
            p.inventoryMenu.broadcastChanges();
        }
        Vec3 from = p.position().add(0, 1.0, 0);
        SetPiecePayload.sendSeeded(end, Piece.END_HOLE_ITEM, from, core, 1, null, 0, BuiltInRegistries.ITEM.getId(stack.getItem()));
        end.playSound(null, from.x, from.y, from.z, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1, .4F);
        com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("The black hole tears {} x{} out of {}'s pack", stack.getItem(), stack.getCount(),
                p.getGameProfile().getName());
    }

    /**
     * Whether {@code stack} can be lost to the ending at all: what the hole may tear out of a pack, and what the fall into
     * the new world may burn (newworld/Burning). Never the one-of-a-kind, the book, Guynorman's photograph (the man in it is
     * over there, and nobody is given a second), or what was just won.
     */
    public static boolean tearable(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return !com.jayptucker.heroesevolved.item.Relics.is(stack) && !stack.is(ModItems.HIRO_SWORD_SHARDS.get())
                && !stack.is(ModItems.ACTIVATING_EVOLUTION.get()) && !stack.is(ModItems.INHERITANCE_CORE.get())
                && !com.jayptucker.heroesevolved.story.bunker.BunkerLogs.isPhoto(stack)
                && !stack.is(ModItems.ANCHOR_OF_RETURN.get()) && !stack.is(ModItems.MUSIC_DISC_INHERITANCE.get()) && !stack.is(Items.DRAGON_EGG);
    }
}
