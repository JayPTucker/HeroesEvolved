package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.ore.Sunglass;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Daylight: sunlight stored in a Sunborn's veins. Only the sun fills it; everywhere else what was saved is spent, with a
 * slow trickle so it is never gone for good. Its overfill is <b>Zenith</b>: a body burning white-gold, whose moves cost
 * nothing and whose beams are twice as wide, until the stored light starts to burn its wielder.
 */
public final class Daylight extends Reserve {
    public static final Daylight DAYLIGHT = new Daylight();
    /** What Sunflight spends a tick: hovering, and for each step of the wheel. */
    public static final double FLIGHT_HOVER = .03, FLIGHT_STEP = .035;
    /** Ticks an open noon takes to fill an empty body, and how much slower the trickle anywhere is. */
    private static final double FILL = 260, TRICKLE = 2600;
    /** How much of a clear noon a Daylight Lamp is worth to them. */
    public static final double LAMP = .5;

    private record Sky(double light, boolean beacon, long at) {}
    private final Map<UUID, Sky> skies = new HashMap<>();

    private Daylight() { super(NewPowers.SUNBORN); }

    /** 40 at Level 1, 100 by Level 30. */
    @Override protected boolean refills() { return true; }
    @Override public double capacity(ServerPlayer p) { return 40 + Math.floor((NewPowers.level(p, NewPowers.SUNBORN) - 1) * 60 / 29.0 + 1e-6); }

    /** How much sun is on them: 1 a clear noon, some in shade, 0 with none; read twice a second. */
    public double sun(ServerPlayer p) { return sky(p).light; }

    private Sky sky(ServerPlayer p) {
        long now = now(p);
        Sky sky = skies.get(p.getUUID());
        if (sky != null && now - sky.at < 10 && now >= sky.at) return sky;
        boolean beacon = beacon(p);
        sky = new Sky(beacon || SunbornNodes.lit(p) ? 1 : Math.max(read(p), com.jayptucker.heroesevolved.reborn.Undercroft.light(p)), beacon, now);
        skies.put(p.getUUID(), sky);
        return sky;
    }

    /** A Daylight Lamp near by is a low sun of its own (Dayglass), wherever and whenever they stand. */
    private static double read(ServerPlayer p) {
        double sky = sky(p.serverLevel(), p);
        return sky < LAMP && Sunglass.near(p.serverLevel(), p.blockPosition(), Sunglass.FEEDS) ? LAMP : sky;
    }

    private static double sky(net.minecraft.server.level.ServerLevel level, ServerPlayer p) {
        if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasCeiling() || !level.isDay()) return 0;
        BlockPos at = BlockPos.containing(p.getEyePosition());
        int seen = level.getBrightness(LightLayer.SKY, at);
        if (seen == 0) return 0;
        boolean open = level.canSeeSky(at);
        // Fullest at noon; the low sun of morning and evening still fills well.
        double height = Math.max(.35, Math.cos(level.getSunAngle(1)));
        double light = height * (open ? 1 : .22 * seen / 15.0);
        if (level.isRaining()) light *= level.isThundering() ? .25 : .45;
        if (open) {
            BlockState under = level.getBlockState(p.getOnPos());
            if (under.is(BlockTags.SAND) || under.is(BlockTags.SNOW) || under.is(BlockTags.ICE)) light *= 1.25;
            if (p.getY() > 120) light *= 1.2;
        }
        return light;
    }

    /** The sun itself, and no lamp, beacon or anything else that will do for it: how much of it is on {@code p}, 0 to 1 or so. */
    public static double outdoors(ServerPlayer p) { return sky(p.serverLevel(), p); }

    /** In the light of an active beacon: it drinks like noon, day or night. */
    private static boolean beacon(ServerPlayer p) {
        var level = p.serverLevel();
        BlockPos.MutableBlockPos at = p.blockPosition().mutable();
        for (int i = 0; i < 64 && at.getY() > level.getMinBuildHeight(); i++, at.move(0, -1, 0)) {
            BlockState state = level.getBlockState(at);
            if (state.is(net.minecraft.world.level.block.Blocks.BEACON))
                return level.getBlockEntity(at) instanceof BeaconBlockEntity b && !b.getBeamSections().isEmpty();
            if (state.getLightBlock(level, at) >= 15) return false;
        }
        return false;
    }

    @Override protected double income(ServerPlayer p, Pool pool) {
        Sky sky = sky(p);
        double cap = capacity(p), in = cap / TRICKLE + sky.light * cap / FILL;
        if (sky.beacon && now(p) % 20 == 0) Techniques.find(p, NewPowers.SUNBORN, "beacon_drinker");
        // Under an open sun flying gives back what it takes: the body drinks as it goes.
        Soaring.Ride ride = Soaring.ride(p);
        if (ride != null && sky.light > .55) in = Math.max(in, FLIGHT_HOVER + FLIGHT_STEP * ride.step);
        // Full, in full sun, the halo fills.
        if (pool.amount >= cap - .01 && sky.light > .6) {
            double fast = 1;
            if (stillAtNoon(p)) { Techniques.find(p, NewPowers.SUNBORN, "sundial"); fast = 2; }
            glow(p, fast / 400);
        }
        return in;
    }

    private static boolean stillAtNoon(ServerPlayer p) {
        long time = p.level().getDayTime() % 24000;
        return time > 5000 && time < 7000 && p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty() && p.onGround()
                && p.getKnownMovement().horizontalDistanceSqr() < 1e-4 && p.level().canSeeSky(BlockPos.containing(p.getEyePosition()));
    }

    /** Pays {@code cost} and returns how strong the move comes out: full, or down to a little over half when run dry. */
    public double pay(ServerPlayer p, double cost) {
        double given = spend(p, cost);
        sync(p, false);
        return cost <= 0 ? 1 : .55 + .45 * Math.clamp(given / cost, 0, 1);
    }

    /** Zenith doubles the width of a beam. */
    public double width(ServerPlayer p) { return surging(p) ? 2 : 1; }

    @Override protected int safeTicks(ServerPlayer p) { return SAFE_TICKS + (SkillTreeService.has(p, "sunborn_long_light") ? 80 : 0); }
    @Override protected int spentTicks(ServerPlayer p, int held) {
        int ticks = super.spentTicks(p, held);
        return SkillTreeService.has(p, "sunborn_long_light") ? ticks * 3 / 5 : ticks;
    }

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        pool.amount = capacity(p);
        SetPiecePayload.send(p.serverLevel(), Piece.SUN_ZENITH, p.position(), p.position().add(0, 1, 0), 1, p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.4F, 1.3F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, .5F, 1.6F);
        p.displayClientMessage(Component.translatable("sunborn.heroesevolved.zenith"), true);
    }

    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        if (over <= 0) return;
        if (over == 1) p.displayClientMessage(Component.translatable("sunborn.heroesevolved.zenith_burns"), true);
        if (over % 20 != 0) return;
        float hurt = Math.min(5, .5F + over / 20F * .5F);
        if (p.getHealth() > hurt + 1) p.hurt(p.damageSources().magic(), hurt);
        else endSurge(p);
    }

    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        pool.amount = Math.min(pool.amount, capacity(p) * .15);
        if (SkillTreeService.has(p, "sunborn_coronal_rain")) SunbornNodes.rain(p);
        SetPiecePayload.send(p.serverLevel(), Piece.SUN_SPENT, p.position(), p.position().add(0, 1, 0), 1, p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.2F, .9F);
        // Their eyes have to come back from it.
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, spentTicks(p, held), 0, false, false, false));
        p.displayClientMessage(Component.translatable("sunborn.heroesevolved.sunspent"), true);
    }

    @Override protected int flags(ServerPlayer p) { return SunbornService.flags(p); }

    /** The top of an open column at a point: whether a lens can hang in the open sky over it. */
    static boolean open(ServerPlayer p, BlockPos at) { return p.level().hasChunkAt(at) && at.getY() >= p.level().getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) - 1; }

    @Override public void forget(ServerPlayer p) { super.forget(p); skies.remove(p.getUUID()); }
    @Override public void clear() { super.clear(); skies.clear(); }
}
