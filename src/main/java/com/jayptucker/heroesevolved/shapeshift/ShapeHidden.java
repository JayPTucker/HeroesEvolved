package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownEgg;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** What isn't written down: the seven things somebody finds out by being other things for long enough. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ShapeHidden {
    /** How long a block has to stay one, how long a chicken, how often it lays, how far a cat falls, and how long a blank face lasts. */
    static final int NIGHT = 9000, DAY = 24000, LAYS = 2400, SIXTY = 60, BLANK = 6000, TEN = 10, MINUTE = 1200;
    static final String EGG = "heroesevolved_free_range", HENS = "heroesevolved_shapeshift_hen";
    private static final class Known { int block, sat, lays; long blank = -1; final ArrayDeque<Long> shapes = new ArrayDeque<>(); long instinct = -1000; EntityType<?> as; }
    private static final Map<UUID, Known> KNOWN = new HashMap<>();
    private ShapeHidden() {}
    private static Known known(ServerPlayer p) { return KNOWN.computeIfAbsent(p.getUUID(), id -> new Known()); }
    static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.SHAPESHIFTING_ID, technique); }
    static boolean knows(ServerPlayer p, String technique) { return Techniques.found(p, ModAbilities.SHAPESHIFTING_ID, technique); }
    private static boolean is(ServerPlayer p, EntityType<?> type) { return ShapeshiftService.form(p) == type; }

    @SubscribeEvent public static void tick(ServerTickEvent.Post e) {
        for (ServerPlayer p : List.copyOf(e.getServer().getPlayerList().getPlayers())) if (Parts.owns(p)) tick(p);
    }
    static void tick(ServerPlayer p) {
        Known k = known(p);
        // Good Dog: sitting by somebody, and nobody's fighting.
        boolean sits = p.isShiftKeyDown() && p.onGround() && p.getKnownMovement().horizontalDistanceSqr() < 1e-4 && p.hurtTime == 0;
        k.sat = sits ? k.sat + 1 : 0;
        if (k.sat > 40 && k.sat % 40 == 0 && knows(p, "good_dog")) {
            List<LivingEntity> by = Casts.friends(p, p.position(), 2.5, false);
            if (!by.isEmpty()) { p.heal(1); by.getFirst().heal(1); }
        }
        // Watched Pot: a block, all night.
        ShapeshiftForm worn = ShapeshiftService.worn(p);
        if (worn != null && worn.isBlock() && ShapeshiftBlocks.settled(p) && p.level().isNight()) { if (++k.block >= NIGHT) find(p, "watched_pot"); } else if (!p.level().isNight()) k.block = 0;
        // Free Range: a chicken, all day. However many goes it takes.
        if (is(p, EntityType.CHICKEN) && Reserve.now(p) % 20 == 0) {
            CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            if (!knows(p, "free_range")) {
                int been = kept.getInt(HENS) + 20;
                kept.putInt(HENS, been);
                p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
                if (been >= DAY) { find(p, "free_range"); lay(p); }
            } else if ((k.lays += 20) >= LAYS) { k.lays = 0; lay(p); }
        }
    }
    /** An egg of theirs. It's best not kept in a pocket. */
    static ItemStack egg() {
        ItemStack egg = new ItemStack(Items.EGG);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(EGG, true);
        egg.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        egg.set(DataComponents.CUSTOM_NAME, Component.translatable("item.heroesevolved.free_range_egg").withStyle(s -> s.withItalic(false)));
        egg.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return egg;
    }
    private static boolean ours(ItemStack s) { CustomData d = s.get(DataComponents.CUSTOM_DATA); return d != null && d.contains(EGG); }
    private static void lay(ServerPlayer p) {
        p.serverLevel().addFreshEntity(new ItemEntity(p.level(), p.getX(), p.getY() + .1, p.getZ(), egg()));
        ShapeMoves.sound(p, p.position(), SoundEvents.CHICKEN_EGG, 1, .8F);
    }
    @SubscribeEvent public static void lands(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof ThrownEgg egg) || egg.level().isClientSide || !ours(egg.getItem())) return;
        Vec3 at = e.getRayTraceResult().getLocation();
        egg.level().explode(egg.getOwner(), at.x, at.y, at.z, 2.2F, Level.ExplosionInteraction.NONE);
        egg.discard();
        e.setCanceled(true);
    }

    /** A bone for a dog, and a bucket for a cow. */
    @SubscribeEvent public static void given(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof ServerPlayer from) || from == p || e.getHand() != InteractionHand.MAIN_HAND || !Parts.owns(p)) return;
        ItemStack held = e.getItemStack();
        if (held.is(Items.BONE) && is(p, EntityType.WOLF) && p.isShiftKeyDown() && !knows(p, "good_dog")) {
            held.consume(1, from);
            find(p, "good_dog");
            p.heal(4);
            ShapeMoves.sound(p, p.position(), SoundEvents.WOLF_PANT, 1, 1);
        } else if (held.is(Items.BUCKET) && (is(p, EntityType.COW) || is(p, EntityType.MOOSHROOM))) {
            find(p, "milk_round");
            for (MobEffectInstance bad : List.copyOf(from.getActiveEffects())) if (!bad.getEffect().value().isBeneficial()) from.removeEffect(bad.getEffect());
            ShapeMoves.sound(p, p.position(), SoundEvents.COW_MILK, 1, 1);
        } else return;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    /** Eight Left: a cat that's come down sixty blocks and walked off. */
    static boolean lands(ServerPlayer p) { return Parts.owns(p) && knows(p, "eight_left"); }
    @SubscribeEvent public static void fell(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !Parts.owns(p) || e.getDistance() < SIXTY || !is(p, EntityType.CAT) && !is(p, EntityType.OCELOT)) return;
        find(p, "eight_left");
        e.setCanceled(true);
        ShapeMoves.pose(p, ArmPose.SHIFT_LAND, 12);
    }

    /** They've just used a creature's own attack, as that creature. */
    static void instinct(ServerPlayer p) { Known k = known(p); k.instinct = Reserve.now(p); k.as = ShapeshiftService.form(p); }
    static void struck(ServerPlayer p, LivingEntity t, Parts.Worn w) {}
    /** Taste of Your Own, and a trophy. */
    static void killed(ServerPlayer p, LivingEntity t) {
        if (ShapeshiftForms.requiredLevel(t) == ShapeshiftForms.BOSS || Casts.boss(t)) Bestiary.beat(p, t.getType());
        Known k = known(p);
        if (Reserve.now(p) - k.instinct > 60 || k.as != t.getType() || !is(p, t.getType())) return;
        find(p, "taste_of_your_own");
        String kin = ShapeshiftForms.kin(t);
        for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(PartGeometry.HERD), m -> m != t && m.isAlive() && kin.equals(ShapeshiftForms.kin(m)))) Followers.call(p, mob, MINUTE);
    }
    /** Blank: ten shapes in a minute, and then their own. */
    static void changed(ServerPlayer p, boolean back) {
        if (!Parts.owns(p)) return;
        Known k = known(p);
        long now = Reserve.now(p);
        if (!back) k.shapes.addLast(now);
        while (!k.shapes.isEmpty() && now - k.shapes.peekFirst() > MINUTE) k.shapes.removeFirst();
        if (!back || k.shapes.size() < TEN) return;
        find(p, "blank");
        k.shapes.clear();
        k.blank = now + BLANK;
        ShapeMoves.show(p, Piece.SHIFT_BLANK, p.getEyePosition(), p.getEyePosition().add(p.getLookAngle()), 1, p);
        ShapeMoves.say(p, "shapeshift.heroesevolved.blank");
    }
    /** Nobody there: nothing that reads people can read them. */
    public static boolean blank(ServerPlayer p) { Known k = KNOWN.get(p.getUUID()); return k != null && Reserve.now(p) < k.blank; }

    static void forget(ServerPlayer p) { Known k = KNOWN.get(p.getUUID()); if (k != null) { k.block = 0; k.sat = 0; k.shapes.clear(); } }
    static void clear() { KNOWN.clear(); }
}
