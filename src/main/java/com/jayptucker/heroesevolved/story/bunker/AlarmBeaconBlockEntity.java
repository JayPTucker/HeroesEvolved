package com.jayptucker.heroesevolved.story.bunker;

import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * An alarm beacon's own eyes. The beams' angle comes from the world clock, so every viewer sees the same sweep without any
 * syncing; and while it keeps watch ({@link AlarmBeaconBlock#WATCH}) it looks round it every second for what is worth waking
 * somebody for ({@link #danger}).
 */
public class AlarmBeaconBlockEntity extends BlockEntity {
    /** How far it sees, how often it looks, how long it goes on after the last of them has gone, and how often it sounds. */
    public static final int SEES = 48, HIGH = 24, LOOKS = 20, LINGERS = 200, SOUNDS = 80;
    private long seen = -1000, sounded = -1000;

    public AlarmBeaconBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.ALARM_BEACON_ENTITY.get(), pos, state);
    }

    /** Something a zombie in the dark is not: an Endborn, a monster with a power, a raider, a boss, or a Company agent after somebody. */
    public static boolean danger(LivingEntity body) {
        if (!body.isAlive()) return false;
        if (body instanceof EndbornEntity tall) return !tall.harmless();
        if (body instanceof CompanyAgentEntity agent) return agent.getTarget() != null;
        return body instanceof Raider || body instanceof Enemy && Signatures.boss(body) || body instanceof Mob && GiftedMobs.isEvil(body);
    }

    static void tick(Level world, BlockPos pos, BlockState state, AlarmBeaconBlockEntity beacon) {
        if (!(world instanceof ServerLevel level) || (level.getGameTime() + pos.asLong()) % LOOKS != 0) return;
        long now = level.getGameTime();
        if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(SEES, HIGH, SEES), AlarmBeaconBlockEntity::danger).isEmpty()) beacon.seen = now;
        boolean rings = now - beacon.seen <= LINGERS;
        if (rings != state.getValue(AlarmBeaconBlock.LIT)) level.setBlock(pos, state.setValue(AlarmBeaconBlock.LIT, rings), Block.UPDATE_ALL);
        if (rings && now - beacon.sounded >= SOUNDS) {
            beacon.sounded = now;
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 3, .7F);
            level.playSound(null, pos, SoundEvents.RAID_HORN.value(), SoundSource.BLOCKS, 24, 1.5F);
        }
    }
}
