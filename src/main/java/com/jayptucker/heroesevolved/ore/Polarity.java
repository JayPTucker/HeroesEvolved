package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Polarite's one rule: it pulls, and it steadies. A Block of Polarite holds the power round it up when a flare or a pulse
 * would put it out ({@link #steady}, asked by {@code grid/GridDisruption} and {@code flare/PowerDip}); a magnet and the
 * armour bring dropped things to whoever has them ({@link #pull}); and half the shots that would hit its wearer bend
 * round them ({@link #bend}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Polarity {
    /** How far a Block of Polarite steadies, a magnet pulls, and the armour does. */
    public static final int STEADIES = 12;
    public static final double MAGNET = 8, WORN = 5;
    /** How many shots in a hundred bend away from its wearer. */
    public static final int BENDS = 50;

    private Polarity() {}

    /** The Blocks of Polarite that could steady anything within {@code radius} of {@code center}. */
    public static List<BlockPos> steadying(ServerLevel level, BlockPos center, int radius) {
        return level.getPoiManager().getInRange(t -> t.is(OreItems.POLARITE_PLACE.getKey()), center, radius + STEADIES, PoiManager.Occupancy.ANY)
                .map(p -> p.getPos().immutable()).toList();
    }

    /** {@link #steadying} for a client, which keeps no such places: it looks through the sections it has. */
    public static List<BlockPos> seen(Level level, BlockPos center, int radius) {
        List<BlockPos> out = new ArrayList<>();
        int reach = radius + STEADIES;
        for (int cx = center.getX() - reach >> 4; cx <= center.getX() + reach >> 4; cx++) for (int cz = center.getZ() - reach >> 4; cz <= center.getZ() + reach >> 4; cz++) {
            if (!(level.getChunk(cx, cz, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) continue;
            for (int i = Math.max(0, chunk.getSectionIndex(center.getY() - reach)); i <= Math.min(chunk.getSectionsCount() - 1, chunk.getSectionIndex(center.getY() + reach)); i++) {
                LevelChunkSection section = chunk.getSection(i);
                if (section.hasOnlyAir() || !section.maybeHas(s -> s.is(OreItems.POLARITE_BLOCK.get()))) continue;
                int bottom = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
                for (int k = 0; k < 4096; k++) if (section.getBlockState(k & 15, k >> 8, k >> 4 & 15).is(OreItems.POLARITE_BLOCK.get()))
                    out.add(new BlockPos((cx << 4) + (k & 15), bottom + (k >> 8), (cz << 4) + (k >> 4 & 15)));
            }
        }
        return out;
    }

    /** Whether one of {@code blocks} steadies what stands at {@code pos}. */
    public static boolean steady(List<BlockPos> blocks, BlockPos pos) {
        for (BlockPos block : blocks) if (block.distSqr(pos) <= STEADIES * STEADIES) return true;
        return false;
    }

    /**
     * One tick of pulling: loose items and experience within {@code reach} of {@code p} come to them. Not what somebody
     * has just thrown down (it can't be picked up yet), nor what is meant for someone else, nor while they sneak or
     * their inventory couldn't take it.
     */
    public static void pull(ServerPlayer p, double reach) {
        if (p.isSpectator() || !p.isAlive() || p.isShiftKeyDown() || CutsceneGuard.watching(p)) return;
        Vec3 to = p.position().add(0, p.getBbHeight() * .4, 0);
        AABB box = p.getBoundingBox().inflate(reach);
        for (ItemEntity item : p.serverLevel().getEntitiesOfClass(ItemEntity.class, box, i -> i.isAlive() && !i.hasPickUpDelay()
                && !i.getPersistentData().getBoolean("PreventRemoteMovement") && (i.getTarget() == null || i.getTarget().equals(p.getUUID())))) {
            if (p.getInventory().getFreeSlot() < 0 && p.getInventory().getSlotWithRemainingSpace(item.getItem()) < 0) continue;
            draw(item, to, reach);
        }
        for (ExperienceOrb orb : p.serverLevel().getEntitiesOfClass(ExperienceOrb.class, box)) draw(orb, to, reach);
    }

    private static void draw(net.minecraft.world.entity.Entity thing, Vec3 to, double reach) {
        Vec3 way = to.subtract(thing.position());
        double far = way.length();
        if (far > reach || far < .3) return;
        // Faster as it nears, like anything a magnet takes; a little up, so it clears a step.
        thing.setDeltaMovement(way.scale((.18 + .5 * (1 - far / reach)) / far).add(0, .04, 0));
        thing.hasImpulse = true;
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && Gifts.has(p, Gift.POLARITE)) pull(p, WORN);
    }

    /** A shot that would have hit its wearer, half the time, goes round them. */
    @SubscribeEvent
    public static void bend(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity body)
                || !(body.level() instanceof ServerLevel level) || !Gifts.has(body, Gift.POLARITE)) return;
        Projectile shot = event.getProjectile();
        if (shot.getOwner() == body || shot.getOwner() != null && Allies.allied(shot.getOwner(), body) || body.getRandom().nextInt(100) >= BENDS) return;
        event.setCanceled(true);
        turn(shot, body);
        level.playSound(null, body.getX(), body.getY() + 1, body.getZ(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, .5F, 1.7F);
    }

    /** Bends {@code shot} aside, past {@code body}: the way it was already leaning. */
    static void turn(Projectile shot, LivingEntity body) {
        Vec3 v = shot.getDeltaMovement();
        double speed = v.length();
        Vec3 along = speed < 1e-4 ? new Vec3(0, 1, 0) : v.scale(1 / speed);
        Vec3 off = shot.position().subtract(body.position().add(0, body.getBbHeight() * .5, 0));
        Vec3 side = off.subtract(along.scale(off.dot(along)));
        if (side.lengthSqr() < 1e-3) side = along.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-3) side = new Vec3(1, 0, 0);
        side = side.normalize();
        Vec3 way = along.scale(.55).add(side.scale(.8)).normalize();
        shot.setPos(shot.position().add(side.scale(body.getBbWidth() * .6 + .2)));
        shot.setDeltaMovement(way.scale(speed));
        shot.hasImpulse = true;
        shot.hurtMarked = true;
    }

    /** Whether {@code player} has a magnet switched on (for the item's own tick and for tests). */
    static boolean pulling(Player player) {
        for (var stack : player.getInventory().items) if (MagnetItem.on(stack)) return true;
        return MagnetItem.on(player.getOffhandItem());
    }
}
