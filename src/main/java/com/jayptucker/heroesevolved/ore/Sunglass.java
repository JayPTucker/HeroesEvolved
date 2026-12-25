package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.helix.EclipseArmour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Dayglass's one rule: it is sunlight, kept. What the sun does, it does: the dead burn in it, crops grow by it, an Endborn
 * won't come near it, and a Sunborn drinks it. That is a Daylight Lamp ({@link #shine}, {@link #near}), a set of its armour
 * ({@link #mend}, {@link #struck}) and its arrows ({@link #burst}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Sunglass {
    /** How far a lamp burns the dead, feeds a Sunborn, and keeps the Endborn off; how far to each side and up and down it grows crops. */
    public static final int BURNS = 12, FEEDS = 8, KEEPS_OFF = 24, GROWS = 7, GROWS_HIGH = 3;
    /** Blocks looked at each second for something growing: about as often again as the world looks by itself. */
    static final int LOOKS = 24;
    /** A worn set's mending, by day under the open sky: every this many ticks, a little health and a point off each worn piece's wear. */
    public static final int MENDS_EVERY = 60;

    private Sunglass() {}

    // ------------------------------------------------------------------ the lamp

    /** Whether a Daylight Lamp stands within {@code reach} of {@code at}. */
    public static boolean near(ServerLevel level, BlockPos at, int reach) {
        return level.getPoiManager().findClosest(t -> t.is(OreItems.LAMP_PLACE.getKey()), at, reach, PoiManager.Occupancy.ANY).isPresent();
    }

    /** One second of a lamp's light. */
    static void shine(ServerLevel level, BlockPos pos, RandomSource random) {
        Vec3 lamp = Vec3.atCenterOf(pos);
        for (LivingEntity dead : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(BURNS), e -> e.isAlive() && sunkind(e)
                && e.distanceToSqr(lamp) <= BURNS * BURNS && !e.isInWaterOrBubble() && e.getItemBySlot(EquipmentSlot.HEAD).isEmpty())) {
            if (dead.getRemainingFireTicks() < 20 && lit(level, pos, dead)) dead.igniteForSeconds(4);
        }
        for (int i = 0; i < LOOKS; i++) {
            BlockPos at = pos.offset(random.nextIntBetweenInclusive(-GROWS, GROWS), random.nextIntBetweenInclusive(-GROWS_HIGH, GROWS_HIGH), random.nextIntBetweenInclusive(-GROWS, GROWS));
            if (!level.hasChunkAt(at)) continue;
            BlockState state = level.getBlockState(at);
            if (state.isRandomlyTicking() && (state.is(BlockTags.CROPS) || state.getBlock() instanceof BonemealableBlock && !state.is(BlockTags.DIRT))) {
                state.randomTick(level, at, random);
                if (random.nextInt(6) == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + .5, at.getY() + .4, at.getZ() + .5, 1, .25, .2, .25, 0);
            }
        }
    }

    /** What the sun burns: the dead that daylight kills, and not one that shrugs off fire. */
    private static boolean sunkind(LivingEntity e) { return e.getType().is(EntityTypeTags.UNDEAD) && !e.fireImmune() && !(e instanceof net.minecraft.world.entity.player.Player); }

    private static boolean lit(ServerLevel level, BlockPos lamp, LivingEntity e) {
        Vec3 from = Vec3.atCenterOf(lamp), to = e.getBoundingBox().getCenter();
        // From the lamp's own face, or the lamp would be in the way of its light.
        return com.jayptucker.heroesevolved.expansion.Signatures.clear(level, from.add(to.subtract(from).normalize().scale(.9)), to);
    }

    // ------------------------------------------------------------------ worn

    /** Whether the sun is on {@code body}: by day, in the open, in a world with a sun; or a Daylight Lamp's light. */
    public static boolean sunlit(LivingEntity body) {
        if (!(body.level() instanceof ServerLevel level)) return false;
        if (near(level, body.blockPosition(), FEEDS)) return true;
        return level.dimensionType().hasSkyLight() && !level.dimensionType().hasCeiling() && level.isDay() && !level.isRainingAt(body.blockPosition())
                && level.canSeeSky(BlockPos.containing(body.getEyePosition()));
    }

    @SubscribeEvent
    public static void mend(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || (p.tickCount + p.getId()) % MENDS_EVERY != 0 || p.isSpectator() || !p.isAlive() || !Gifts.has(p, Gift.DAYLIGHT) || !sunlit(p)) return;
        boolean did = false;
        if (p.getHealth() < p.getMaxHealth()) { p.heal(1); did = true; }
        for (EquipmentSlot slot : EclipseArmour.ORDER) {
            ItemStack piece = p.getItemBySlot(slot);
            if (piece.isDamaged() && (piece.getItem() instanceof OreArmorItem ore && ore.gift == Gift.DAYLIGHT || Gifts.holdsCore(piece))) { piece.setDamageValue(piece.getDamageValue() - 2); did = true; }
        }
        // In a chestplate, the core puts the sun back into the armour it is set in: a Corona at a time.
        if (Gifts.core(p) == Gift.DAYLIGHT && EclipseArmour.fill(p, 1, 1) > 0) did = true;
        if (did) p.serverLevel().sendParticles(ParticleTypes.WAX_ON, p.getX(), p.getY() + 1.1, p.getZ(), 2, .3, .45, .3, 0);
    }

    /** Something of the dark that hits its wearer, hand to hand, is burnt by what it touched. */
    @SubscribeEvent
    public static void struck(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0 || !(event.getSource().getDirectEntity() instanceof LivingEntity foe) || foe == event.getEntity() || !dark(foe) || !Gifts.has(event.getEntity(), Gift.DAYLIGHT)) return;
        scorch(foe, event.getEntity(), 3, 5);
        foe.level().playSound(null, foe.getX(), foe.getY() + 1, foe.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .5F, 1.6F);
    }

    /** What sunlight hurts: the dead, and the Endborn. */
    public static boolean dark(Entity e) { return e.getType().is(EntityTypeTags.UNDEAD) || e instanceof EndbornEntity tall && !tall.harmless(); }

    static void scorch(LivingEntity foe, Entity by, float hurt, float seconds) {
        if (!foe.fireImmune()) foe.igniteForSeconds(seconds);
        foe.invulnerableTime = 0;
        foe.hurt(by.damageSources().indirectMagic(by, by), hurt);
    }

    // ------------------------------------------------------------------ let go

    /** How far a broken shard's flash reaches, and what it does to what sunlight hurts. */
    public static final double BURST = 4;
    public static final float BURST_HURT = 7;

    /**
     * Dayglass breaking at {@code at}: one flash of noon. The dead and the Endborn within {@link #BURST} blocks burn;
     * nobody else feels it. {@code by} is whose shot it was, or null. Returns how many it caught.
     */
    public static int burst(ServerLevel level, Vec3 at, Entity by, Entity shot) {
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y + .2, at.z, 1, 0, 0, 0, 0);
        return burst(level, at, BURST, by, shot);
    }
    /** (A flask draws its own light, which a flash would cut a hole in.) */
    static int burst(ServerLevel level, Vec3 at, double reach, Entity by, Entity shot) {
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + .2, at.z, 22, .15, .15, .15, .16);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2F, 1.5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .6F, 1.8F);
        int caught = 0;
        Entity from = by == null ? shot : by;
        for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach), e -> e.isAlive() && dark(e) && e != by && e.getBoundingBox().getCenter().distanceToSqr(at) <= (reach + 1) * (reach + 1))) {
            scorch(foe, from, BURST_HURT, 5);
            caught++;
        }
        // Noon shows what was standing in the dark.
        for (LivingEntity shown : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SHOWS), e -> e.isAlive() && e instanceof net.minecraft.world.entity.monster.Enemy))
            shown.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, SHOWN));
        return caught;
    }
    /** How far round a burst whatever is hostile shows through walls, and for how long. */
    public static final double SHOWS = 10;
    public static final int SHOWN = 100;

    /** What a Dayglass Round adds to a bullet, on something sunlight hurts: this much, and it burns. */
    public static final float SPARK_HURT = 4;

    /** A grain of Dayglass breaking in a bullet: {@code struck}, if sunlight hurts it, burns. Whether it did. */
    static boolean spark(ServerLevel level, Vec3 at, @org.jetbrains.annotations.Nullable Entity by, Entity shot, @org.jetbrains.annotations.Nullable LivingEntity struck) {
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 4, .05, .05, .05, .08);
        if (struck == null || !struck.isAlive() || !dark(struck)) return false;
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, .5F, 1.9F);
        scorch(struck, by == null ? shot : by, SPARK_HURT, 3);
        return true;
    }
}
