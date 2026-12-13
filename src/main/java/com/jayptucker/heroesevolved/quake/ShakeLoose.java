package com.jayptucker.heroesevolved.quake;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.quake.QuakeGeometry.*;

/**
 * Shake Loose (Counterforce, December 2026): taking a blow apart before it is thrown. She finds the frequency of the hand
 * an enemy holds its weapon in, up to {@link QuakeGeometry#LOOSE_RANGE} blocks off; for {@link QuakeGeometry#LOOSE_TUNE}
 * ticks the hand shakes (the warning), then the weapon tears out of its grip and lands a few blocks off. The tear deals
 * {@link QuakeGeometry#looseDamage}, and for {@link QuakeGeometry#LOOSE_TICKS} its blows and shots land at
 * {@link QuakeGeometry#LOOSE_NUMB}; then it snatches the weapon back.
 *
 * <p>Only a mob loses what it holds, and never for good. The stack itself is kept here, never dropped, while a display of
 * it (never saved, never picked up, out of a hopper's reach) lies where it landed; it goes back into the same slot when
 * the time is up, when the mob dies (so its drops are vanilla's own) and when the server stops. It is written on the mob
 * as well, so a mob that unloads while its weapon is loose takes it back when it loads. A player keeps what they
 * hold (nothing leaves a player's inventory) but is numbed the same; a boss keeps its weapon and is numbed for half as
 * long.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ShakeLoose {
    private record Tune(ServerPlayer owner, LivingEntity target, long at, int tier) {}

    /** A weapon out of a mob's hand: the real stack, the slot it came from, the display of it and its flight. */
    private static final class Loose {
        final Mob mob;
        final ItemStack stack;
        final EquipmentSlot slot;
        final Shown shown;
        final Vec3 from, rest;
        final long start, until;
        Loose(Mob mob, ItemStack stack, EquipmentSlot slot, Shown shown, Vec3 from, Vec3 rest, long start, long until) {
            this.mob = mob; this.stack = stack; this.slot = slot; this.shown = shown; this.from = from; this.rest = rest;
            this.start = start; this.until = until;
        }
    }

    /** The tag a loose weapon is also kept under on the mob, in case it unloads before the weapon is back. */
    private static final String KEPT = HeroesEvolved.MOD_ID + ":shaken_loose";

    private static final Map<UUID, Tune> TUNES = new HashMap<>();
    private static final Map<UUID, Loose> LOOSE = new HashMap<>();
    /** Bodies whose arms are numb, and until when (in the overworld's ticks). */
    private static final Map<UUID, Long> NUMB = new HashMap<>();

    private ShakeLoose() {}

    private static long now(MinecraftServer server) { return server.overworld().getGameTime(); }

    private static long now(ServerPlayer p) { return now(p.getServer()); }

    /** The enemy whose hand she would find now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, LOOSE_RANGE, t -> ExpansionSkills.hostile(p, t));
    }

    public static boolean canUse(ServerPlayer p) { return !QuakeKit.fractured(p) && !TUNES.containsKey(p.getUUID()) && aim(p) != null; }

    static boolean start(ServerPlayer p, int tier) {
        LivingEntity target = aim(p);
        if (target == null) return false;
        ServerLevel level = p.serverLevel();
        ArmPosePayload.show(p, ArmPose.QUAKE_TUNE, LOOSE_TUNE + 2);
        TUNES.put(p.getUUID(), new Tune(p, target, now(p) + LOOSE_TUNE, tier));
        // The plan: a line from her palm into the hand, and the hand starting to shake. Her id rides in the seed, so the
        // line can leave the palm she sees in first person.
        SetPiecePayload.sendSeeded(level, Piece.QUAKE_LOOSE, QuakeGeometry.palm(p, 1, false, .6), weaponHand(target, 1),
                LOOSE_TUNE, target, 0, p.getId());
        level.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 1.4F);
        level.playSound(null, target.blockPosition(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, .6F, 1.6F);
        QuakeKit.strain(p, LOOSE_STRAIN);
        return true;
    }

    /** The weapon tears loose: the blow, the numb arm, and a mob's weapon thrown a few blocks off. */
    private static void snap(Tune tune, long now) {
        ServerPlayer p = tune.owner;
        LivingEntity t = tune.target;
        ServerLevel level = p.serverLevel();
        if (Signatures.hit(t, p.damageSources().playerAttack(p), looseDamage(tune.tier) * QuakeKit.power(p))) QuakeKit.landed(p, t);
        boolean boss = Signatures.boss(t);
        NUMB.put(t.getUUID(), now + (boss ? LOOSE_TICKS / 2 : LOOSE_TICKS));
        Vec3 hand = weaponHand(t, 1);
        Vec3 away = t.position().subtract(p.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1.0E-4 ? p.getLookAngle().multiply(1, 0, 1) : away;
        away = away.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : away.normalize();
        if (!boss && t instanceof Mob mob && !LOOSE.containsKey(mob.getUUID())) disarm(level, mob, hand, away, now);
        ArmPosePayload.show(p, ArmPose.QUAKE_CLENCH, 12);
        QuakeGeometry.show(level, Piece.QUAKE_LOOSE_SNAP, hand, hand.add(away), t.getBbHeight(), t);
        level.playSound(null, t.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1, 1.3F);
        level.playSound(null, t.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, .8F, .8F);
        if (t instanceof ServerPlayer other)
            other.displayClientMessage(Component.translatable("quake.heroesevolved.numbed").withStyle(ChatFormatting.RED), true);
    }

    private static void disarm(ServerLevel level, Mob mob, Vec3 hand, Vec3 away, long now) {
        EquipmentSlot slot = !mob.getMainHandItem().isEmpty() ? EquipmentSlot.MAINHAND
                : !mob.getOffhandItem().isEmpty() ? EquipmentSlot.OFFHAND : null;
        if (slot == null) return;
        ItemStack stack = mob.getItemBySlot(slot);
        // Where it lands: a few blocks on, away from her, on the ground there (or at the mob's feet if there is none).
        Vec3 out = hand.add(away.scale(2.6));
        BlockPos column = BlockPos.containing(out);
        BlockPos ground = level.hasChunkAt(column) ? QuakeService.findSurface(level, column.getX(), column.getZ(), column.getY(), 4) : null;
        Vec3 rest = ground == null ? mob.position().add(away.scale(.8)).add(0, .05, 0) : new Vec3(out.x, ground.getY() + 1.05, out.z);
        mob.setItemSlot(slot, ItemStack.EMPTY);
        // Written on the mob too, so a mob unloaded while it is loose gets it back when it loads again.
        CompoundTag kept = new CompoundTag();
        kept.put("item", stack.save(level.registryAccess()));
        kept.putString("slot", slot.getName());
        mob.getPersistentData().put(KEPT, kept);
        Shown shown = new Shown(level, stack.copy());
        shown.setPos(hand.x, hand.y, hand.z);
        level.addFreshEntity(shown);
        LOOSE.put(mob.getUUID(), new Loose(mob, stack, slot, shown, hand, rest, now, now + LOOSE_TICKS));
    }

    /**
     * The weapon goes back into the hand it came from. If that hand picked something else up meanwhile, the weapon is
     * dropped at the mob's feet instead, so nothing is ever lost; if it is holding the same weapon again (a mob that keeps
     * its own copy and re-arms itself, as a Company agent does), nothing more is given, so nothing is doubled either.
     */
    private static void restore(Loose loose) {
        loose.shown.discard();
        loose.mob.getPersistentData().remove(KEPT);
        giveBack(loose.mob, loose.slot, loose.stack);
    }

    private static void giveBack(Mob mob, EquipmentSlot slot, ItemStack stack) {
        ItemStack held = mob.getItemBySlot(slot);
        if (held.isEmpty()) mob.setItemSlot(slot, stack);
        else if (held != stack && !ItemStack.isSameItemSameComponents(held, stack)) mob.spawnAtLocation(stack);
    }

    /** Whether this body's arms are numb (its blows land at half). */
    public static boolean numb(LivingEntity body) {
        Long until = NUMB.get(body.getUUID());
        return until != null && body.getServer() != null && now(body.getServer()) < until;
    }

    /** Whether this mob's weapon is out of its hand. */
    public static boolean loose(LivingEntity body) { return LOOSE.containsKey(body.getUUID()); }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void blows(LivingIncomingDamageEvent event) {
        if (NUMB.isEmpty() || !(event.getSource().getEntity() instanceof LivingEntity source) || !numb(source)) return;
        event.setAmount(event.getAmount() * LOOSE_NUMB);
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        LivingEntity body = event.getEntity();
        NUMB.remove(body.getUUID());
        Loose loose = LOOSE.remove(body.getUUID());
        // Back in its hand before the drops are worked out, so what it drops is vanilla's own choice.
        if (loose != null) restore(loose);
    }

    /** A mob that unloaded while its weapon was loose takes it back as it loads. */
    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob) || !mob.getPersistentData().contains(KEPT)) return;
        Loose old = LOOSE.get(mob.getUUID());
        if (old != null) {
            // Still loose on this very body: the timer gives it back. A copy (loaded again, or through a portal) takes it here.
            if (old.mob == mob) return;
            LOOSE.remove(mob.getUUID(), old);
            old.shown.discard();
        }
        CompoundTag kept = mob.getPersistentData().getCompound(KEPT);
        mob.getPersistentData().remove(KEPT);
        ItemStack stack = ItemStack.parse(mob.registryAccess(), kept.getCompound("item")).orElse(ItemStack.EMPTY);
        if (stack.isEmpty()) return;
        giveBack(mob, kept.getString("slot").equals(EquipmentSlot.OFFHAND.getName()) ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND, stack);
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        if (!TUNES.isEmpty() || !LOOSE.isEmpty() || !NUMB.isEmpty()) tick(event.getServer());
    }

    public static void tick(MinecraftServer server) {
        long now = now(server);
        for (Tune tune : List.copyOf(TUNES.values())) {
            if (now < tune.at) continue;
            TUNES.remove(tune.owner.getUUID(), tune);
            ServerPlayer p = tune.owner;
            LivingEntity t = tune.target;
            if (p.isRemoved() || !p.isAlive() || !PowerRules.canAct(p) || !t.isAlive() || t.level() != p.level()
                    || t.distanceTo(p) > LOOSE_RANGE + 8) continue;
            snap(tune, now);
        }
        for (Loose loose : List.copyOf(LOOSE.values())) {
            Mob mob = loose.mob;
            if (LOOSE.get(mob.getUUID()) != loose) continue;
            if (mob.isRemoved()) {
                // Unloaded (not killed: that restored it already): it was saved with the weapon in its tag (see joined).
                LOOSE.remove(mob.getUUID(), loose);
                loose.shown.discard();
                continue;
            }
            long age = now - loose.start;
            if (now >= loose.until) {
                LOOSE.remove(mob.getUUID(), loose);
                restore(loose);
                continue;
            }
            Vec3 hand = weaponHand(mob, 1);
            long back = loose.until - now;
            if (back <= LOOSE_RETURN) {
                // Snatched back: it flies from where it lay into the hand.
                float k = 1 - (float) back / LOOSE_RETURN;
                loose.shown.fly(loose.rest.lerp(hand, k).add(0, Math.sin(k * Math.PI) * .6, 0), k * 4, false);
            } else if (age <= LOOSE_FLY) {
                // Thrown: an arc from the hand to where it lands, tumbling.
                float k = (float) age / LOOSE_FLY;
                loose.shown.fly(loose.from.lerp(loose.rest, k).add(0, Math.sin(k * Math.PI) * 1.1, 0), age * .9F, age == LOOSE_FLY);
            }
        }
        if (!NUMB.isEmpty()) NUMB.values().removeIf(until -> until <= now);
    }

    public static void forget(ServerPlayer p) { TUNES.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        // The world is saved after this: every weapon goes back first.
        for (Loose loose : List.copyOf(LOOSE.values())) if (!loose.mob.isRemoved()) restore(loose);
        TUNES.clear(); LOOSE.clear(); NUMB.clear();
    }

    /** The weapon as it flies and lies: a display of a copy, never saved and never picked up. */
    static final class Shown extends Display.ItemDisplay {
        private final ItemStack item;

        Shown(ServerLevel level, ItemStack item) {
            super(EntityType.ITEM_DISPLAY, level);
            this.item = item;
            readAdditionalSaveData(tag(0, false));
        }

        /** Moves it to {@code at}, turned {@code spin} radians end over end, or laid flat once it lands. */
        void fly(Vec3 at, float spin, boolean landed) {
            setPos(at.x, at.y, at.z);
            readAdditionalSaveData(tag(spin, landed));
        }

        private CompoundTag tag(float spin, boolean flat) {
            CompoundTag tag = new CompoundTag(), transform = new CompoundTag();
            if (!item.isEmpty()) tag.put("item", item.save(registryAccess()));
            tag.putString("item_display", "fixed");
            float angle = flat ? Mth.HALF_PI : spin;
            ListTag rotation = new ListTag(), identity = new ListTag(), scale = new ListTag(), translation = new ListTag();
            for (float v : new float[] {Mth.sin(angle / 2), 0, 0, Mth.cos(angle / 2)}) rotation.add(FloatTag.valueOf(v));
            for (float v : new float[] {0, 0, 0, 1}) identity.add(FloatTag.valueOf(v));
            for (int i = 0; i < 3; i++) { scale.add(FloatTag.valueOf(.75F)); translation.add(FloatTag.valueOf(0)); }
            transform.put("left_rotation", rotation);
            transform.put("right_rotation", identity);
            transform.put("scale", scale);
            transform.put("translation", translation);
            tag.put("transformation", transform);
            tag.putInt("interpolation_duration", 1);
            tag.putInt("start_interpolation", 0);
            tag.putInt("teleport_duration", 1);
            return tag;
        }

        @Override public boolean shouldBeSaved() { return false; }
    }
}
