package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.meteor.Meteor;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Meteor Deflector (Trello #250, December 2026): an Overcharged Coil under a Helixite lens that throws a beam of
 * Eclipse light at meteors coming down near it. A falling star that will land within {@link #GUARD} blocks is shot as it
 * comes within {@link #REACH} blocks, while still high enough to burn up ({@link MeteorGeometry#BURN_UP}): it bursts in
 * the sky and nothing lands (no crater, and no meteorite either). A great meteor coming down within {@link #GREAT_GUARD}
 * is shot every {@link #GREAT_EVERY} ticks while it is in reach and the deflector can pay: each shot is one capped blow
 * (as a power's would be), so a deflector helps a party but never stops a great one alone.
 *
 * <p>Costs: a star shot {@link #STAR_CORONA} Corona and {@link #STAR_RF} RF; a great shot {@link MachinePower#DEFLECTOR}'s
 * Corona and {@link #GREAT_RF} RF. It charges (lens glowing) whenever it can afford a shot.
 */
public final class MeteorDeflector {
    private MeteorDeflector() {}

    public static final int GUARD = 48, GREAT_GUARD = 96, REACH = 112, GREAT_EVERY = 60;
    public static final int STAR_CORONA = 4, STAR_RF = 12_000, GREAT_RF = 40_000;

    public static final class Block extends CellMachine.Block {
        public static final MapCodec<Block> CODEC = simpleCodec(Block::new);

        public Block(Properties properties) { super(properties, HelixMachines.DEFLECTOR_ENTITY, Entity::new); }

        @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    }

    public static final class Entity extends CellMachine.Entity {
        private long lastGreatShot = -1000;
        private int shots;

        public Entity(BlockPos pos, BlockState state) { super(HelixMachines.DEFLECTOR_ENTITY.get(), pos, state, MachinePower.DEFLECTOR); }

        public int shots() { return shots; }

        @Override protected String statusKey() { return "block.heroesevolved.meteor_deflector.status"; }

        @Override protected Component doing() {
            return Component.translatable(getBlockState().getValue(CellMachine.ACTIVE) ? "block.heroesevolved.meteor_deflector.armed"
                    : "block.heroesevolved.meteor_deflector.unarmed");
        }

        /** Whether it can afford its cheapest shot. */
        public boolean armed() {
            return CoronaCellItem.charge(cell()) >= STAR_CORONA && battery.getEnergyStored() >= STAR_RF;
        }

        @Override
        protected boolean work(ServerLevel level, BlockPos pos) {
            if (level.getGameTime() % 5 != 0) return armed();
            Vec3 lens = Vec3.atCenterOf(pos).add(0, 0.6, 0);
            for (Meteor m : Meteors.all()) {
                if (m.level() != level || m.held()) continue;
                Vec3 sky = m.sky();
                double landing = m.land().subtract(lens).horizontalDistanceSqr();
                if (sky.distanceToSqr(lens) > (double) REACH * REACH) continue;
                if (!m.great()) {
                    if (landing > (double) GUARD * GUARD || m.height() < MeteorGeometry.BURN_UP) continue;
                    if (!pay(STAR_CORONA, STAR_RF)) continue;
                    fire(level, lens, sky, false);
                    Meteors.struck(m, m.health() + 1, null, sky, true);
                } else {
                    if (landing > (double) GREAT_GUARD * GREAT_GUARD || level.getGameTime() - lastGreatShot < GREAT_EVERY) continue;
                    if (!pay(spec.corona(), GREAT_RF)) continue;
                    lastGreatShot = level.getGameTime();
                    fire(level, lens, sky, true);
                    Meteors.struck(m, MeteorGeometry.hitCap(m.maxHealth()), null, sky, false);
                }
            }
            return armed();
        }

        private void fire(ServerLevel level, Vec3 lens, Vec3 sky, boolean great) {
            shots++;
            setChanged();
            SetPiecePayload.send(level, Piece.HELIX_BEAM, lens, sky, great ? 1.5F : 1F, null);
            level.playSound(null, lens.x, lens.y, lens.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 3F, great ? 0.6F : 1.2F);
            level.playSound(null, lens.x, lens.y, lens.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.BLOCKS, 1.5F, 1.6F);
        }
    }
}
