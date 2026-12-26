package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** What isn't written down: the seven techniques a flyer finds by trying things. And the events the rule listens to. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class FlightHidden {
    /** The clouds. */
    static final double CLOUDS = 192;
    private static final class Now { long shaved = -1000, wet = -1000, dusted = -1000; boolean over; }
    private static final Map<UUID, Now> NOW = new HashMap<>();
    private FlightHidden() {}
    static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.FLIGHT_ID, technique); }
    private static Now now(ServerPlayer p) { return NOW.computeIfAbsent(p.getUUID(), id -> new Now()); }

    /** A hundred blocks, straight down, onto one of them. */
    static boolean peregrine(ServerPlayer p) { return Height.HEIGHT.body(p).drop >= 100 && find(p, "peregrine"); }

    static void tick(ServerPlayer p) {
        long time = Reserve.now(p);
        Now n = now(p);
        if (n.wet > time) rain(p, time);
        if (!FlightService.hasActiveSession(p) || p.onGround()) return;
        // Rainmaker: up through the clouds, and down again.
        if (p.level().dimensionType().natural()) {
            if (p.getY() > CLOUDS + 6) n.over = true;
            else if (n.over && p.getY() < CLOUDS - 4) { n.over = false; if (find(p, "rainmaker")) { n.wet = time + 200; FlightMoves.sound(p, p.position(), SoundEvents.WEATHER_RAIN, 1, 1); } }
        }
        double speed = Height.speed(p);
        if (speed > 1.1 && time - n.shaved > 60 && time % 2 == 0 && !p.horizontalCollision && close(p) && find(p, "close_shave")) {
            n.shaved = time;
            Height.atLeast(p, 8);
            FlightMoves.sound(p, p.position(), com.jayptucker.heroesevolved.sounds.ModSounds.FLIGHT_BOOST.get(), .5F, 1.7F);
        }
        if (speed > .85 && time - n.dusted >= 4 && FlightMoves.above(p, 2.5) < 1.7) dust(p, n, time);
    }
    private static boolean close(ServerPlayer p) {
        var box = p.getBoundingBox().inflate(.95, -.35, .95);
        return FlightMoves.above(p, 3) > 1.5 && !p.level().noCollision(p, box) || !p.level().getEntitiesOfClass(Creeper.class, box).isEmpty();
    }
    /** Dust Off: up it comes in a sheet. */
    private static void dust(ServerPlayer p, Now n, long time) {
        BlockPos under = BlockPos.containing(p.getX(), p.getY() - FlightMoves.above(p, 2.5) - .3, p.getZ());
        var state = p.level().getBlockState(under);
        if (!state.is(BlockTags.SAND) && !state.is(BlockTags.SNOW) && !state.is(Tags.Blocks.GRAVELS) || !find(p, "dust_off")) return;
        n.dusted = time;
        Vec3 back = p.position().subtract(FlightMoves.flat(Height.heading(p), p.getYRot()).scale(3)), at = new Vec3(back.x, under.getY() + 1.1, back.z);
        p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y + .6, at.z, 40, 1.1, .7, 1.1, .02);
        FlightMoves.show(p, Piece.FLIGHT_GUST, at, at.add(0, 1, 0), 1.8, null);
        for (LivingEntity t : FlightMoves.foes(p, at.add(0, .8, 0), 2.2)) t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
    }
    private static void rain(ServerPlayer p, long time) {
        p.clearFire();
        if (time % 2 == 0) p.serverLevel().sendParticles(ParticleTypes.FALLING_WATER, p.getX(), p.getY() + 1, p.getZ(), 10, 2.4, 1.2, 2.4, 0);
        if (time % 5 != 0) return;
        BlockPos mid = BlockPos.containing(p.position());
        double down = Math.min(12, FlightMoves.above(p, 12));
        for (BlockPos pos : BlockPos.betweenClosed(mid.offset(-3, -(int) down - 1, -3), mid.offset(3, 1, 3)))
            if (p.level().getBlockState(pos).getBlock() instanceof BaseFireBlock && p.mayInteract(p.level(), pos)) p.level().removeBlock(pos, false);
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3).expandTowards(0, -down, 0))) if (t.isOnFire()) t.clearFire();
    }

    // ---- Kingfisher
    static boolean canFish(ServerPlayer p) {
        if (p.onGround() || Height.speed(p) < .35) return false;
        double up = FlightMoves.above(p, 2.6);
        return up < 2.6 && p.level().getFluidState(BlockPos.containing(p.getX(), p.getY() - up - .3, p.getZ())).is(net.minecraft.tags.FluidTags.WATER);
    }
    static boolean fish(ServerPlayer p) {
        if (!canFish(p) || !find(p, "kingfisher")) return false;
        boolean sea = p.level().getBiome(p.blockPosition()).is(BiomeTags.IS_OCEAN) && p.getRandom().nextInt(7) == 0;
        var table = p.getServer().reloadableRegistries().getLootTable(sea ? BuiltInLootTables.FISHING_TREASURE : BuiltInLootTables.FISHING_FISH);
        for (ItemStack got : table.getRandomItems(new LootParams.Builder(p.serverLevel()).withParameter(LootContextParams.ORIGIN, p.position())
                .withParameter(LootContextParams.TOOL, new ItemStack(Items.FISHING_ROD)).create(LootContextParamSets.FISHING))) if (!p.getInventory().add(got)) p.drop(got, false);
        Vec3 water = p.position().add(0, -FlightMoves.above(p, 2.6), 0);
        p.serverLevel().sendParticles(ParticleTypes.SPLASH, water.x, water.y + .1, water.z, 40, .4, .1, .4, .2);
        FlightMoves.sound(p, water, SoundEvents.FISHING_BOBBER_SPLASH, .8F, 1.1F);
        FlightMoves.pose(p, com.jayptucker.heroesevolved.ability.ArmPose.FLIGHT_RAKE, 10);
        return true;
    }

    // ---- What happens round them
    /** Air Mail: dropped in a dive, it keeps their speed. */
    @SubscribeEvent public static void tossed(ItemTossEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || !FlightMoves.mine(p) || !Wings.flying(p) || !Height.diving(p) || !find(p, "air_mail")) return;
        ItemEntity item = event.getEntity();
        Vec3 v = Height.HEIGHT.body(p).step.scale(1.1);
        item.setDeltaMovement(v);
        BlockPos at = BlockPos.containing(p.position().add(0, -.6, 0));
        ItemStack stack = item.getItem();
        if (!(stack.getItem() instanceof BlockItem block) || !p.mayBuild() || !p.level().mayInteract(p, at) || !p.level().getBlockState(at).isAir()) return;
        if (block.getBlock() == Blocks.TNT) {
            PrimedTnt tnt = new PrimedTnt(p.level(), p.getX(), p.getY() - .8, p.getZ(), p);
            tnt.setFuse(50); tnt.setDeltaMovement(v);
            p.level().addFreshEntity(tnt);
            FlightMoves.sound(p, p.position(), SoundEvents.TNT_PRIMED, 1, 1);
        } else if (block.getBlock() instanceof AnvilBlock anvil) {
            FallingBlockEntity falling = FallingBlockEntity.fall(p.level(), at, anvil.defaultBlockState());
            falling.setHurtsEntities(2, 40); falling.setDeltaMovement(v); falling.hurtMarked = true;
        } else return;
        stack.shrink(1);
        if (stack.isEmpty()) event.setCanceled(true);
    }
    @SubscribeEvent public static void thrown(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && !event.loadedFromDisk() && event.getEntity() instanceof Projectile shot && shot.tickCount == 0 && shot.getOwner() instanceof ServerPlayer p && FlightMoves.mine(p)
                && Wings.flying(p) && Height.diving(p) && find(p, "air_mail")) shot.setDeltaMovement(shot.getDeltaMovement().add(Height.HEIGHT.body(p).step));
    }
    /** Ride the Blast: above something when it goes off. */
    @SubscribeEvent public static void blast(ExplosionEvent.Detonate event) {
        if (event.getLevel().isClientSide) return;
        Vec3 at = event.getExplosion().center();
        for (var it = event.getAffectedEntities().iterator(); it.hasNext(); )
            if (it.next() instanceof ServerPlayer p && FlightMoves.mine(p) && !p.onGround() && p.getY() > at.y + .8 && p.position().subtract(at).horizontalDistance() < 4.5 && find(p, "ride_the_blast")) {
                it.remove();
                event.getExplosion().getHitPlayers().remove(p);
                FlightMoves.after(p, 1, () -> { FlightMoves.quit(p); FlightMoves.hop(p, 20, 16); FlightMoves.pose(p, com.jayptucker.heroesevolved.ability.ArmPose.FLIGHT_CLIMB, 16); });
            }
    }
    /** Hanging still, nothing new notices them. */
    @SubscribeEvent public static void noticed(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer p && Wings.hanging(p) && !com.jayptucker.heroesevolved.newpower.Casts.boss(event.getEntity())
                && event.getEntity().getLastHurtByMob() != p && event.getEntity().distanceToSqr(p) > 9) event.setCanceled(true);
    }
    /** A blow given or taken is a fight, for six seconds. */
    @SubscribeEvent public static void struck(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) return;
        if (event.getEntity() instanceof ServerPlayer p && event.getSource().getEntity() instanceof LivingEntity from && from != p && FlightMoves.mine(p)) {
            Height.fought(p);
            SkyhookLift.struck(p, event.getNewDamage());
        }
        if (event.getSource().getEntity() instanceof ServerPlayer p && event.getEntity() != p && FlightMoves.mine(p) && !Allies.allied(p, event.getEntity())) Height.fought(p);
    }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void swings(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && Height.limp(p)) event.setCanceled(true);
    }

    static void forget(ServerPlayer p) { NOW.remove(p.getUUID()); }
    static void clear() { NOW.clear(); }
}
