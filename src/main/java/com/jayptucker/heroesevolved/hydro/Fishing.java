package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The techniques nobody is told about, and a friend with a bucket. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Fishing {
    static final int BITES = 1200, FIRES = 10, ON_CALL = 1200, MET = 200;
    private static final String WHOSE = "heroesevolved_water_of";
    /** Until when it goes to fires by itself; and until when two together are one. */
    private static final Map<UUID, Long> BRIGADE = new HashMap<>(), TOGETHER = new HashMap<>();

    private Fishing() {}

    private static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.HYDROKINESIS_ID, technique); }

    // ---- Something in the Water

    @SubscribeEvent
    public static void thrown(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion bottle) || !(bottle.level() instanceof ServerLevel level) || event.getRayTraceResult().getType() == HitResult.Type.MISS) return;
        Vec3 at = event.getRayTraceResult().getLocation();
        CustomData kept = bottle.getItem().get(DataComponents.CUSTOM_DATA);
        if (kept != null && kept.contains(WHOSE)) { poured(level, kept.copyTag().getUUID(WHOSE), at); return; }
        PotionContents what = bottle.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        if (what.is(Potions.WATER)) {
            // A water bottle thrown at a friend whose own has gone.
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new net.minecraft.world.phys.AABB(at, at).inflate(2.5))) if (bottle.getOwner() != p) Tides.TIDES.topUp(p);
            return;
        }
        Waters.Body b = Waters.near(level, at, 2.6);
        if (b == null || !what.hasEffects() || !find(b.owner, "something_in_the_water")) return;
        b.potion = bottle.getItem().copy();
        HydroMoves.show(b.owner, Piece.HYDRO_TINT, b.at, b.at, what.getColor() & 0xFFFFFF, null, what.getColor() & 0xFFFFFF);
        HydroMoves.sound(b.owner, b.at, SoundEvents.SPLASH_POTION_BREAK, 1, .8F);
        event.setCanceled(true);
        bottle.discard();
    }
    /** Its next trip gives everyone it goes through half of what was thrown in it. */
    static void dose(ServerPlayer p, Waters.Body b, LivingEntity t) {
        for (MobEffectInstance e : b.potion.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects()) {
            if (e.getEffect().value().isInstantenous()) { e.getEffect().value().applyInstantenousEffect(p, p, t, e.getAmplifier(), .6); continue; }
            t.addEffect(new MobEffectInstance(e.getEffect(), Math.max(20, e.getDuration() / 2), e.getAmplifier(), e.isAmbient(), e.isVisible()), p);
        }
    }

    // ---- Bottled

    @SubscribeEvent
    public static void fill(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !event.getItemStack().is(Items.GLASS_BOTTLE)) return;
        Waters.Body b = Waters.lying(p);
        if (b == null || b.shape != Waters.Shape.LYING || b.level != p.level() || b.at.distanceToSqr(p.position()) > 4 * 4
                || b.at.add(0, .4, 0).subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()) < .9 || !find(p, "bottled")) return;
        ItemStack bottle = new ItemStack(Items.SPLASH_POTION);
        bottle.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
        bottle.set(DataComponents.CUSTOM_NAME, Component.translatable("item.heroesevolved.bottled_water_of", p.getDisplayName()).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.AQUA)));
        CompoundTag tag = new CompoundTag();
        tag.putUUID(WHOSE, p.getUUID());
        bottle.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        event.getItemStack().consume(1, p);
        if (!p.getInventory().add(bottle)) p.drop(bottle, false);
        HydroMoves.sound(p, p.position(), SoundEvents.BOTTLE_FILL, 1, 1);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
    /** Wherever it is thrown, that is where their water is. */
    private static void poured(ServerLevel level, UUID whose, Vec3 at) {
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(whose);
        if (p == null || p.level() != level || !HydroMoves.mine(p) || at.distanceToSqr(p.position()) > HydroGeometry.LEASH * HydroGeometry.LEASH) return;
        Waters.Body b = Waters.take(p);
        if (b == null) return;
        Waters.lie(b, at);
        HydroMoves.show(p, Piece.HYDRO_RING, b.at, b.at, 1.8, null);
        HydroMoves.sound(p, b.at, SoundEvents.PLAYER_SPLASH, 1, 1.1F);
    }

    /** A bucket or a bottle of water emptied over somebody whose own has gone out with the tide. */
    @SubscribeEvent
    public static void over(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer by) || !(event.getTarget() instanceof ServerPlayer p) || event.getHand() != InteractionHand.MAIN_HAND) return;
        ItemStack held = event.getItemStack();
        boolean bucket = held.is(Items.WATER_BUCKET);
        if (!bucket && !Waters.bottle(held) || !HydroMoves.mine(p) || !Tides.TIDES.topUp(p)) return;
        if (!by.getAbilities().instabuild) by.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bucket ? Items.BUCKET : Items.GLASS_BOTTLE));
        Waters.poured(p, !bucket);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    // ---- Skipping Stone

    /** A whip cracked low across a pond goes on: five skips, and at each it hits something. */
    static boolean skips(ServerPlayer p, Waters.Body b, Vec3 from, Vec3 end) {
        ServerLevel level = p.serverLevel();
        Vec3 way = end.subtract(from), flat = way.multiply(1, 0, 1);
        if (flat.length() < 4 || Math.abs(way.y) > flat.length() * .5) return false;
        int wet = 0;
        for (int i = 1; i <= 8; i++) {
            Vec3 at = from.lerp(end, i / 8.0);
            for (int down = 0; down <= 2; down++) if (level.getFluidState(BlockPos.containing(at).below(down)).is(FluidTags.WATER)) { wet++; break; }
        }
        if (wet < 5 || !find(p, "skipping_stone")) return false;
        Vec3 dir = flat.normalize();
        for (int i = 1; i <= 5; i++) {
            Vec3 a = end.add(dir.scale((i - 1) * 3.5)), z = end.add(dir.scale(i * 3.5));
            HydroMoves.after(p, i * 4, () -> {
                HydroMoves.show(p, Piece.HYDRO_SKIP, a, z, HydroMoves.look(p, 1), null);
                HydroMoves.sound(p, z, SoundEvents.PLAYER_SPLASH, .8F, 1.4F);
                StyleHits.foes(p, z, 4).stream().min(Comparator.comparingDouble(t -> t.position().distanceToSqr(z))).ifPresent(t -> Whips.strike(p, t, 3, a));
            });
        }
        return true;
    }

    // ---- Gone Fishing, Fire Brigade, Two Rivers Meet

    static void lying(ServerPlayer p, Waters.Body b, long now) {
        if (now - b.since > BITES && b.level.getFluidState(BlockPos.containing(b.at.add(0, .1, 0)).below()).is(FluidTags.WATER)
                || now - b.since > BITES && b.level.getFluidState(BlockPos.containing(b.at)).is(FluidTags.WATER)) b.fish = true;
        for (ServerPlayer o : b.level.players()) {
            if (o == p || !HydroMoves.mine(o) || !Allies.allied(p, o)) continue;
            Waters.Body other = Waters.lying(o);
            if (other == null || other.shape != Waters.Shape.LYING || other.at.distanceToSqr(b.at) > 6.5) continue;
            find(p, "two_rivers_meet"); find(o, "two_rivers_meet");
            TOGETHER.put(p.getUUID(), now + MET); TOGETHER.put(o.getUUID(), now + MET);
        }
    }
    /** Theirs has met a friend's: it is one, and twice the size. */
    static boolean together(ServerPlayer p) { return TOGETHER.getOrDefault(p.getUUID(), -1000L) > Waters.now(p); }

    static void home(ServerPlayer p, Waters.Body b, Homeward.Trip trip) {
        if (b.fish && find(p, "gone_fishing")) {
            var fish = switch (p.getRandom().nextInt(10)) { case 0 -> Items.PUFFERFISH; case 1 -> Items.TROPICAL_FISH; case 2, 3, 4 -> Items.SALMON; default -> Items.COD; };
            ItemStack caught = new ItemStack(fish);
            if (!p.getInventory().add(caught)) p.drop(caught, false);
            HydroMoves.sound(p, p.position(), SoundEvents.COD_FLOP, 1, 1);
        }
        b.fish = false;
        b.potion = ItemStack.EMPTY;
        if (trip.fires >= FIRES && find(p, "fire_brigade")) BRIGADE.put(p.getUUID(), Waters.now(p) + ON_CALL);
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 30 != 0 || BRIGADE.isEmpty()) return;
        for (UUID id : List.copyOf(BRIGADE.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || Waters.now(p) > BRIGADE.get(id)) { BRIGADE.remove(id); continue; }
            Waters.Body b = Waters.pick(p);
            if (b == null || b.worker != null || b.shape != Waters.Shape.HOME && b.shape != Waters.Shape.LYING) continue;
            BlockPos fire = BlockPos.findClosestMatch(p.blockPosition(), 12, 5, pos -> p.level().getBlockState(pos).is(BlockTags.FIRE)).orElse(null);
            if (fire == null) continue;
            Vec3 at = Vec3.atBottomCenterOf(fire);
            HydroMoves.show(p, Piece.HYDRO_CRACK, Waters.from(b), at, HydroMoves.look(p, .8), b.away() ? null : p);
            Waters.lie(b, at);
            HydroService.douse(p, at, 2);
        }
    }
    static void forget(ServerPlayer p) { BRIGADE.remove(p.getUUID()); TOGETHER.remove(p.getUUID()); }
    static void clear() { BRIGADE.clear(); TOGETHER.clear(); }
}
