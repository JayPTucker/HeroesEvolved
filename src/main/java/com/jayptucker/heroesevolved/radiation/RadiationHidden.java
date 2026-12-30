package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import static com.jayptucker.heroesevolved.radiation.RadiationMoves.*;

/** What isn't written down: the seven techniques found by trying things. Hot Potato is {@link Masses}'s. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RadiationHidden {
    /** How long somebody sits in the dark, and how hot. */
    private static final int DARK = 400, DARK_CORE = 75, SLAGS = 5;
    private static final String FIELD = "heroesevolved_strange_crop";
    private static final class Now { int dark; BlockPos stone; int downs; }
    private static final Map<UUID, Now> NOW = new HashMap<>();
    private RadiationHidden() {}
    static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.RADIATION_ID, technique); }
    private static boolean found(ServerPlayer p, String technique) { return Techniques.found(p, ModAbilities.RADIATION_ID, technique); }
    private static Now now(ServerPlayer p) { return NOW.computeIfAbsent(p.getUUID(), id -> new Now()); }

    static void tick(ServerPlayer p) {
        long time = Reserve.now(p);
        if (time % 20 == 7) { nightlight(p); morning(p); }
    }

    // ---- Nightlight
    private static void nightlight(ServerPlayer p) {
        Now n = now(p);
        double core = Core.in(p);
        if (!found(p, "nightlight")) {
            // Their own light doesn't count: it's the sky and the torches they have to be away from.
            boolean dark = core > DARK_CORE && p.getDeltaMovement().horizontalDistanceSqr() < .002 && p.level().getBrightness(net.minecraft.world.level.LightLayer.SKY, p.blockPosition()) - p.level().getSkyDarken() < 5 && !lamp(p);
            n.dark = dark ? n.dark + 20 : 0;
            if (n.dark < DARK || !find(p, "nightlight")) return;
        }
        if (core > Core.HOT) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 240, 0, true, false, false));
    }
    private static boolean lamp(ServerPlayer p) {
        for (BlockPos at : BlockPos.betweenClosed(p.blockPosition().offset(-5, -2, -5), p.blockPosition().offset(5, 3, 5))) {
            var s = p.level().getBlockState(at);
            if (!s.is(Blocks.LIGHT) && s.getLightEmission(p.level(), at) > 7) return true;
        }
        return false;
    }

    // ---- Let it down
    /** Slag, and Strange Crop: it has gone into the ground, so it depends what's there. */
    static void letDown(ServerPlayer p) {
        BlockPos under = p.getOnPos();
        var s = p.level().getBlockState(under);
        Now n = now(p);
        if (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(BlockTags.STONE_BRICKS) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.SMOOTH_STONE)) {
            n.downs = under.equals(n.stone) ? n.downs + 1 : 1;
            n.stone = under;
            if (n.downs < SLAGS || !WorldMutationPolicy.canEdit(p, p.serverLevel(), under) || !find(p, "slag")) return;
            n.downs = 0;
            p.level().setBlock(under, com.jayptucker.heroesevolved.registry.ModBlocks.GLOWING_SLAG.get().defaultBlockState(), 3);
            RadiationMoves.sound(p, p.position(), SoundEvents.LAVA_POP, 1.4F, .6F);
            return;
        }
        n.downs = 0;
        BlockPos crop = null;
        for (BlockPos at : BlockPos.betweenClosed(under.offset(-4, -1, -4), under.offset(4, 2, 4)))
            if (p.level().getBlockState(at).getBlock() instanceof net.minecraft.world.level.block.BonemealableBlock && p.level().getBlockState(at).is(BlockTags.CROPS) && (crop == null || at.distSqr(under) < crop.distSqr(under))) crop = at.immutable();
        CompoundTag data = p.getPersistentData();
        if (crop == null || data.contains(FIELD) || !find(p, "strange_crop")) return;
        CompoundTag field = new CompoundTag();
        field.putLong("at", crop.asLong());
        field.putString("in", p.level().dimension().location().toString());
        field.putLong("day", p.level().getDayTime() / 24000);
        data.put(FIELD, field);
        RadiationMoves.say(p, "radiation.heroesevolved.by_morning");
    }
    /** By morning, all of it. And one of them's the size of a house. */
    private static void morning(ServerPlayer p) {
        if (!p.getPersistentData().contains(FIELD)) return;
        CompoundTag field = p.getPersistentData().getCompound(FIELD);
        ServerLevel level = p.serverLevel();
        BlockPos at = BlockPos.of(field.getLong("at"));
        if (!field.getString("in").equals(level.dimension().location().toString()) || level.getDayTime() / 24000 <= field.getLong("day") || !level.hasChunksAt(at.offset(-6, -2, -6), at.offset(6, 8, 6))) return;
        p.getPersistentData().remove(FIELD);
        net.minecraft.world.level.block.state.BlockState house = Blocks.HAY_BLOCK.defaultBlockState();
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-5, -1, -5), at.offset(5, 1, 5))) {
            var s = level.getBlockState(b);
            if (s.getBlock() instanceof net.minecraft.world.level.block.CropBlock crop) level.setBlock(b, crop.getStateForAge(crop.getMaxAge()), 2);
            else if (s.is(Blocks.PUMPKIN_STEM) || s.is(Blocks.ATTACHED_PUMPKIN_STEM)) house = Blocks.PUMPKIN.defaultBlockState();
            else if (s.is(Blocks.MELON_STEM) || s.is(Blocks.ATTACHED_MELON_STEM)) house = Blocks.MELON.defaultBlockState();
        }
        // A hollow one, five across, with a way in.
        for (int x = -2; x <= 2; x++) for (int y = 0; y <= 4; y++) for (int z = -2; z <= 2; z++) {
            int edges = (Math.abs(x) == 2 ? 1 : 0) + (y == 0 || y == 4 ? 1 : 0) + (Math.abs(z) == 2 ? 1 : 0);
            if (edges != 1 && edges != 2 || y == 0 || x == 0 && z == -2 && y < 3) continue;
            BlockPos b = at.offset(x, y, z);
            var s = level.getBlockState(b);
            if ((s.isAir() || s.is(BlockTags.CROPS) || s.canBeReplaced()) && WorldMutationPolicy.canEdit(p, level, b)) level.setBlock(b, house, 3);
        }
        RadiationMoves.say(p, "radiation.heroesevolved.its_morning");
    }

    // ---- Microwave
    static void microwave(ServerPlayer p, Vec3 at) {
        ServerLevel level = p.serverLevel();
        boolean any = false;
        for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(at, at).inflate(4))) if (Melting.food(level, item.getItem())) any |= Melting.cook(level, item, 64);
        if (any) find(p, "microwave");
        if (!found(p, "microwave")) return;
        BlockPos mid = BlockPos.containing(at);
        for (BlockPos b : BlockPos.betweenClosed(mid.offset(-3, -2, -3), mid.offset(3, 3, 3))) {
            if (!(level.getBlockEntity(b) instanceof Container box) || !box.stillValid(p) || !WorldMutationPolicy.mayUse(p, level, b)) continue;
            for (int i = 0; i < box.getContainerSize(); i++) {
                var in = box.getItem(i);
                if (!Melting.food(level, in)) continue;
                var out = Melting.smelted(level, in);
                box.setItem(i, out.copyWithCount(Math.min(out.getMaxStackSize(), out.getCount() * in.getCount())));
                box.setChanged();
            }
        }
    }

    // ---- Bad Idea
    /** A creeper with all five in it: it's off to find its friends. */
    static void badIdea(ServerPlayer p, LivingEntity t) {
        if (!(t instanceof Creeper c) || Casts.all(Wrong.class).stream().anyMatch(w -> w.c == c) || !find(p, "bad_idea")) return;
        Casts.start(new Wrong(p, c));
    }
    private static final class Wrong extends Out {
        final Creeper c; final Vents.Vent v = new Vents.Vent(p, 0);
        Wrong(ServerPlayer p, Creeper c) { super(p); this.c = c; }
        @Override protected boolean tick() {
            if (!c.isAlive() || c.level() != level) return false;
            c.setTarget(null);
            c.setSwellDir(-1);
            LivingEntity friend = level.getEntitiesOfClass(LivingEntity.class, c.getBoundingBox().inflate(20, 6, 20), o -> o != c && o instanceof Enemy && StyleHits.hostile(p, o)).stream()
                    .min(java.util.Comparator.comparingDouble(o -> o.distanceToSqr(c))).orElse(null);
            if (age % 5 == 1) {
                show(p, Piece.RAD_SICK, c.position(), c.position().add(0, 1, 0), 5, c);
                if (friend != null) c.getNavigation().moveTo(friend, 1.6);
            }
            if (friend == null ? age < 100 : friend.distanceToSqr(c) > 5 && age < 160) return true;
            Vec3 at = c.position().add(0, .8, 0);
            c.discard();
            Masses.blow(v, at, 4.5, 1.6, RadiationSickness.DEEPEST);
            return false;
        }
    }

    // ---- Geyser
    /** From the bottom of deep water: it comes with them, and so does everyone in it. */
    static boolean geyser(ServerPlayer p) {
        BlockPos feet = p.blockPosition();
        for (int i = 0; i < 4; i++) if (!p.level().getFluidState(feet.above(i)).is(net.minecraft.tags.FluidTags.WATER)) return false;
        if (p.level().getBlockState(feet.below()).getCollisionShape(p.level(), feet.below()).isEmpty() && p.level().getBlockState(feet.below(2)).getCollisionShape(p.level(), feet.below(2)).isEmpty() || !find(p, "geyser")) return false;
        Casts.start(new Geyser(p));
        return true;
    }
    private static final class Geyser extends Out {
        int out = -1;
        Geyser(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            boolean wet = p.isInWater();
            if (!wet && out < 0) out = age;
            Vec3 up = new Vec3(0, wet ? 1.5 : 1.45, 0);
            for (Entity e : level.getEntities(p, p.getBoundingBox().inflate(2.6, 3, 2.6), e -> e instanceof LivingEntity || e instanceof net.minecraft.world.entity.item.ItemEntity))
                if (!(e instanceof LivingEntity t) || !Casts.boss(t) && !RadiationMoves.friend(p, t)) StyleMotion.push(e, up.scale(.92));
            StyleMotion.push(p, up);
            StyleMotion.cushion(p, 200);
            level.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY() - .5, p.getZ(), 30, .6, 1, .6, .3);
            level.sendParticles(ParticleTypes.FALLING_WATER, p.getX(), p.getY() - 1, p.getZ(), 14, .7, 1.4, .7, 0);
            if (age % 4 == 1) RadiationMoves.sound(p, p.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, .7F);
            return age < 40 && (out < 0 || age - out < 2);
        }
    }

    /** Swallow it: whatever was about to go off goes into them instead. */
    @SubscribeEvent public static void blast(ExplosionEvent.Start event) {
        if (event.getLevel() instanceof ServerLevel level && Masses.swallowed(level, event.getExplosion().center())) event.setCanceled(true);
    }

    static void forget(ServerPlayer p) { NOW.remove(p.getUUID()); }
    static void clear() { NOW.clear(); }
}
