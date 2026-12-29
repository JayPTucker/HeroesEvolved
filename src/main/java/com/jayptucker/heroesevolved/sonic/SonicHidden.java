package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Out;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What isn't written down: the seven things found by trying. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SonicHidden {
    /** How long they've to be quiet for a Pin Drop, how long a baby takes, how many cries a goat puts up with, how long the snow lies. */
    static final int SILENT = 12_000, ASLEEP = 100, PATIENCE = 3, LIES = 1200;
    private static final Map<UUID, Long> NOISE = new HashMap<>(), SHOUTED = new HashMap<>();
    private record Goats(int cries, long last) {}
    private static final Map<UUID, Goats> GOATS = new HashMap<>();
    private SonicHidden() {}
    static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.SONIC_RESONANCE_ID, technique); }
    static boolean found(ServerPlayer p, String technique) { return Techniques.found(p, ModAbilities.SONIC_RESONANCE_ID, technique); }
    private static long now(ServerPlayer p) { return Notes.now(p); }

    // ---- Wine Glass
    /** One pane out of a window: it breaks, unless they've found out how to have it whole. */
    static void glass(ServerPlayer p, BlockPos at) {
        ServerLevel level = p.serverLevel();
        BlockState s = level.getBlockState(at);
        if (!glass(s) || !WorldMutationPolicy.canEdit(p, level, at)) return;
        int round = 0;
        for (Direction d : Direction.values()) if (glass(level.getBlockState(at.relative(d)))) round++;
        if (!found(p, "wine_glass") && round < 2 || !find(p, "wine_glass")) { level.destroyBlock(at, true, p); return; }
        level.destroyBlock(at, false, p);
        Block.popResource(level, at, new ItemStack(s.getBlock()));
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1.6F);
    }
    private static boolean glass(BlockState s) { return !s.isAir() && !s.hasBlockEntity() && BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("glass"); }

    // ---- Keeping Time, and Lullaby
    /** Once a second for a note of theirs that's hanging somewhere. */
    static void beside(Note n) {
        ServerPlayer p = n.owner;
        if (n.on == null && n.kind != Note.Kind.HUM && playing(n.level, BlockPos.containing(n.at)) && find(p, "keeping_time")) {
            if (n.period == SonicGeometry.PERIOD) Notes.turn(n, n.way, n.reach, SonicGeometry.BEAT, Math.max(SonicGeometry.PERIOD * 2, n.stops - n.phase));
            for (LivingEntity f : Casts.friends(p, n.at, 24, true)) f.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0, true, false));
        }
        if (n.kind == Note.Kind.HUM && n.level.isNight()) lullaby(n);
    }
    private static boolean playing(ServerLevel level, BlockPos at) {
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-3, -3, -3), at.offset(3, 3, 3)))
            if (level.hasChunkAt(q) && level.getBlockEntity(q) instanceof JukeboxBlockEntity box && box.getSongPlayer().isPlaying()) return true;
        return false;
    }
    private static void lullaby(Note n) {
        ServerPlayer p = n.owner;
        boolean known = found(p, "lullaby");
        for (LivingEntity t : n.level.getEntitiesOfClass(LivingEntity.class, new AABB(n.at, n.at).inflate(6), t -> t != p && t.isAlive() && t instanceof Mob && !(t instanceof Enemy))) {
            boolean baby = t instanceof AgeableMob a && a.isBaby();
            if (!known && !(baby && n.phase >= ASLEEP && (known = find(p, "lullaby")))) continue;
            Mob m = (Mob) t;
            m.getNavigation().stop();
            m.setTarget(null);
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 9, true, false));
            m.setXRot(40);
            n.level.sendParticles(ParticleTypes.NOTE, m.getX(), m.getY() + m.getBbHeight() + .4, m.getZ(), 0, .1, 0, 0, 1);
        }
        if (known) dawn(n);
    }
    /** Friends who're in bed don't need the singer to go as well. */
    private static void dawn(Note n) {
        ServerPlayer p = n.owner;
        List<ServerPlayer> asleep = new ArrayList<>();
        for (ServerPlayer q : n.level.players()) {
            if (q == p || q.isSpectator()) continue;
            if (!q.isSleepingLongEnough() || q.distanceToSqr(n.at) > 32 * 32) return;
            asleep.add(q);
        }
        if (asleep.isEmpty() || !n.level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)) return;
        long day = n.level.getDayTime() + 24000L;
        n.level.setDayTime(net.neoforged.neoforge.event.EventHooks.onSleepFinished(n.level, day - day % 24000L, n.level.getDayTime()));
        for (ServerPlayer q : asleep) q.stopSleepInBed(false, false);
        if (n.level.isRaining()) n.level.setWeatherParameters(0, 0, false, false);
    }

    // ---- Answering Back
    static void criedAt(ServerPlayer p, Vec3 eye, Vec3 aim, double far) {
        for (Goat goat : p.serverLevel().getEntitiesOfClass(Goat.class, new AABB(eye, eye.add(aim.scale(Math.max(far, 8)))).inflate(2), Goat::isAlive)) {
            Vec3 to = middle(goat).subtract(eye);
            if (to.length() > 24 || to.normalize().dot(aim) < .85) continue;
            Goats was = GOATS.getOrDefault(p.getUUID(), new Goats(0, 0));
            int n = now(p) - was.last > 400 ? 1 : was.cries + 1;
            GOATS.put(p.getUUID(), new Goats(n, now(p)));
            if (n >= PATIENCE && find(p, "answering_back")) scream(goat);
            return;
        }
    }
    private static Vec3 middle(LivingEntity t) { return t.getBoundingBox().getCenter(); }
    private static void scream(Goat goat) {
        goat.level().playSound(null, goat, SoundEvents.GOAT_SCREAMING_LONG_JUMP, net.minecraft.sounds.SoundSource.NEUTRAL, 1.4F, .9F + goat.getRandom().nextFloat() * .2F);
    }
    static boolean goats(ServerPlayer p) { return found(p, "answering_back"); }
    /** Every goat near enough to join in. */
    static List<Goat> choir(ServerPlayer p) {
        List<Goat> out = p.serverLevel().getEntitiesOfClass(Goat.class, p.getBoundingBox().inflate(20), Goat::isAlive).stream().limit(6).toList();
        out.forEach(SonicHidden::scream);
        return out;
    }

    // ---- Don't Shout
    static void shouted(ServerPlayer p) {
        long now = now(p);
        if (now - SHOUTED.getOrDefault(p.getUUID(), -100_000L) < LIES) return;
        ServerLevel level = p.serverLevel();
        BlockPos from = null;
        for (int r = 6; r <= 24 && from == null; r += 3) for (int a = 0; a < 16; a++) {
            double turn = a * Math.PI / 8;
            int x = p.getBlockX() + (int) Math.round(Math.cos(turn) * r), z = p.getBlockZ() + (int) Math.round(Math.sin(turn) * r);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (top.getY() - p.getY() < 8 || !snow(level.getBlockState(top)) && !snow(level.getBlockState(top.below()))) continue;
            from = top;
            break;
        }
        if (from == null || !level.canSeeSky(p.blockPosition().above()) || !find(p, "dont_shout")) return;
        SHOUTED.put(p.getUUID(), now);
        Casts.start(new Slide(p, from));
    }
    private static boolean snow(BlockState s) { return s.is(net.minecraft.tags.BlockTags.SNOW) || s.is(Blocks.POWDER_SNOW); }
    /** It comes down from up there to where they're standing, and goes on past. It never touches the singer or their friends. */
    private static final class Slide extends Out {
        private static final int DOWN = 34;
        final Vec3 from, way;
        final double far;
        final List<BlockPos> lies = new ArrayList<>();
        final java.util.Set<UUID> under = new java.util.HashSet<>();
        Slide(ServerPlayer p, BlockPos top) {
            super(p);
            from = Vec3.atBottomCenterOf(top);
            Vec3 to = p.position().subtract(from).multiply(1, 0, 1);
            far = to.length() + 10; way = to.normalize();
            SonicMoves.sound(p, p.position(), SoundEvents.SNOW_BREAK, 2, .5F);
            SonicMoves.sound(p, p.position(), SoundEvents.LIGHTNING_BOLT_THUNDER, .6F, .5F);
            com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(level, p.position(), 40, .5F, DOWN);
        }
        @Override protected boolean tick() {
            if (age <= DOWN) {
                double on = far * age / DOWN;
                Vec3 at = from.add(way.scale(on)), side = new Vec3(-way.z, 0, way.x);
                for (int i = -4; i <= 4; i++) {
                    Vec3 q = at.add(side.scale(i));
                    BlockPos g = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(q));
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), q.x, g.getY() + .8, q.z, 14, .5, .6, .5, .2);
                    if (i % 2 == 0) level.sendParticles(ParticleTypes.CLOUD, q.x, g.getY() + 1.2, q.z, 2, .6, .5, .6, .06);
                    lay(g);
                    lay(g.offset((int) Math.round(-way.x), 0, (int) Math.round(-way.z)));
                    for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(g).inflate(.8, 2, .8), t -> t != p && t.isAlive() && SonicService.canHit(p, t))) {
                        if (!under.add(t.getUUID())) continue;
                        SonicService.graze(p, t, 8);
                        t.setTicksFrozen(t.getTicksRequiredToFreeze() + 60);
                        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3, false, false, true));
                        Casts.move(t, way.scale(.7).add(0, .2, 0));
                    }
                }
                if (age % 6 == 0) SonicMoves.sound(p, at, SoundEvents.SNOW_BREAK, 1.6F, .6F);
                return true;
            }
            if (age < LIES) return true;
            // It goes a bit at a time.
            for (int i = 0; i < 4 && !lies.isEmpty(); i++) melt(lies.removeLast());
            return !lies.isEmpty();
        }
        private void lay(BlockPos at) {
            if (!level.getBlockState(at).isAir() || lies.size() > 260 || !WorldMutationPolicy.mayAffect(p, level, at)) return;
            BlockState s = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 2 + level.random.nextInt(3));
            if (s.canSurvive(level, at)) { level.setBlockAndUpdate(at, s); lies.add(at.immutable()); }
        }
        private void melt(BlockPos at) { if (level.hasChunkAt(at) && level.getBlockState(at).is(Blocks.SNOW)) level.removeBlock(at, false); }
        @Override protected void end() { lies.forEach(this::melt); }
    }

    // ---- Blind Man's Buff
    static boolean seesInTheDark(ServerPlayer p) { return found(p, "blind_mans_buff"); }
    @SubscribeEvent public static void won(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || event.getEntity() == p || !(event.getEntity() instanceof Enemy) && !(event.getEntity() instanceof ServerPlayer)) return;
        if ((p.hasEffect(MobEffects.BLINDNESS) || p.hasEffect(MobEffects.DARKNESS)) && SonicMoves.mine(p)) find(p, "blind_mans_buff");
    }

    // ---- Pin Drop
    /** They've made a noise: a step, a door, a note. */
    static void noise(ServerPlayer p) { NOISE.put(p.getUUID(), now(p)); }
    /** How loud what they're about to sing is. */
    static float pinDrop(ServerPlayer p) {
        Long last = NOISE.get(p.getUUID());
        if (last == null) { noise(p); return 1; }
        return now(p) - last >= SILENT && find(p, "pin_drop") ? 3 : 1;
    }
    /** For the tests: as if they'd been quiet for this long. */
    static void quietFor(ServerPlayer p, int ticks) { NOISE.put(p.getUUID(), now(p) - ticks); }

    static void forget(ServerPlayer p) { NOISE.remove(p.getUUID()); GOATS.remove(p.getUUID()); SHOUTED.remove(p.getUUID()); }
    static void clear() { NOISE.clear(); GOATS.clear(); SHOUTED.clear(); }
}
