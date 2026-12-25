package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.flare.FlareSky;
import com.jayptucker.heroesevolved.meteor.Meteor;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModMenus;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * The Sky Shield (id {@code meteor_deflector}; Trello #250, December 2026): an Overcharged Coil under a Helixite lens. Whatever
 * comes out of the sky at the ground under its dome is its business. The dome is {@link #GUARD} blocks across half, a third more
 * for each Range Upgrade ({@link #guard}), and using the shield shows it ({@link Piece#SKY_BUBBLE}).
 * <ul>
 *   <li><b>Meteors</b> (the old world's Starfall): a falling star that will land under the dome is shot as it comes within
 *   {@link #reachUp}, while still high enough to burn up ({@link MeteorGeometry#BURN_UP}): it bursts in the sky and nothing
 *   lands (no crater, and no meteorite either). A great meteor coming down within twice the dome is shot every
 *   {@link #GREAT_EVERY} ticks while the shield can pay: each shot is one capped blow (as a power's would be), so a shield
 *   helps a party but never stops a great one alone.</li>
 *   <li><b>Lightning</b> comes down on the lens instead, hurts nothing, and fills the battery by {@link #BOLT_RF}.</li>
 *   <li><b>The flare's heat</b>, by day while there is any: nothing under the dome feels it ({@link #over}, asked by
 *   {@code flare/SolarFlare} and {@code flare/FlareLand}). It is paid for by the tick and by the minute.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MeteorDeflector {
    private MeteorDeflector() {}

    public static final int GUARD = 48, WIDER = 16, REACH = 112, GREAT_EVERY = 60;
    public static final int STAR_CORONA = 4, STAR_RF = 12_000, GREAT_RF = 40_000, BOLT_RF = 60_000;
    /** Holding the heat off costs this much RF a tick, and a Corona a minute, for each size of dome (1 to 4). */
    public static final int HEAT_RF = 250, HEAT_EVERY = 1_200;
    /** How often the dome is seen to hold it. */
    private static final int SEEN = 80;

    /** How far out the dome stands with {@code upgrades} Range Upgrades. */
    public static int guard(int upgrades) { return GUARD + WIDER * upgrades; }
    /** How far off it can hit something in the sky. */
    public static int reachUp(int upgrades) { return REACH + WIDER * upgrades; }

    /** Every shield whose chunk is loaded, on both sides (each asks only about its own level). */
    private static final Set<Entity> LOADED = ConcurrentHashMap.newKeySet();

    /** The shield keeping the sun's heat off {@code at} now, or null. */
    public static @Nullable Entity over(Level level, Vec3 at) {
        for (Entity shield : LOADED) if (shield.getLevel() == level && shield.holds && shield.covers(at)) return shield;
        return null;
    }
    public static boolean sheltered(Level level, BlockPos at) { return !LOADED.isEmpty() && over(level, Vec3.atCenterOf(at)) != null; }
    public static boolean sheltered(LivingEntity e) { return !LOADED.isEmpty() && over(e.level(), e.position()) != null; }

    /** A bolt out of the sky comes down on the lens (one a power called, or one a lightning rod has already caught, does not). */
    @SubscribeEvent
    public static void bolt(EntityJoinLevelEvent event) {
        if (LOADED.isEmpty() || event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof LightningBolt bolt)
                || bolt.getCause() != null || level.getBlockState(bolt.blockPosition().below()).is(Blocks.LIGHTNING_ROD)) return;
        for (Entity shield : LOADED) if (shield.getLevel() == level && !shield.isRemoved() && shield.covers(bolt.position())) {
            shield.caught(level, bolt);
            return;
        }
    }

    public static final class Block extends CellMachine.Block {
        public static final MapCodec<Block> CODEC = simpleCodec(Block::new);

        public Block(Properties properties) { super(properties, HelixMachines.DEFLECTOR_ENTITY, Entity::new); }

        @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

        /** The dome shows as it is set down. */
        @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
            super.setPlacedBy(level, pos, state, placer, stack);
            if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof Entity shield) shield.show(server, pos);
        }
    }

    public static final class Entity extends CellMachine.Entity {
        private long lastGreatShot = -1000;
        private int shots, held;
        /** Whether it is keeping the heat off now (told to each client, so water under it isn't drawn boiling). */
        private boolean holds;

        public Entity(BlockPos pos, BlockState state) { super(HelixMachines.DEFLECTOR_ENTITY.get(), pos, state, MachinePower.DEFLECTOR); }

        public int shots() { return shots; }
        public boolean holds() { return holds; }

        @Override public void onLoad() { super.onLoad(); LOADED.add(this); }
        @Override public void setRemoved() { super.setRemoved(); LOADED.remove(this); }
        @Override public void clearRemoved() { super.clearRemoved(); if (level != null) LOADED.add(this); }

        @Override public int reach() { return guard(upgrades()); }

        private Vec3 lens() { return Vec3.atCenterOf(worldPosition).add(0, 0.6, 0); }

        /** Whether {@code at} is under the dome: inside its round, however far below the lens. */
        public boolean covers(Vec3 at) {
            Vec3 d = at.subtract(lens());
            double up = Math.max(0, d.y);
            return d.x * d.x + d.z * d.z + up * up <= (double) reach() * reach();
        }

        @Override protected Supplier<MenuType<GuardMenu>> menu() { return ModMenus.SKY_SHIELD; }
        @Override protected String stopped() {
            return CoronaCellItem.is(cell()) && CoronaCellItem.charge(cell()) < STAR_CORONA ? "cell_spent" : !CoronaCellItem.is(cell()) ? "no_cell"
                    : battery.getEnergyStored() < STAR_RF ? "no_power" : null;
        }
        /** On its screen: whether it is keeping the heat off, how far up it can shoot, and how many more it could shoot down on what it holds. */
        @Override protected int own(int index) { return index == 0 ? holds ? 1 : 0 : index == 1 ? reachUp(upgrades()) : index == 2 ? left() : 0; }

        /** The shots its battery and its cell still have in them, whichever runs out first. */
        public int left() { return Math.min(battery.getEnergyStored() / STAR_RF, CoronaCellItem.charge(cell()) / STAR_CORONA); }

        @Override protected String statusKey() { return "block.heroesevolved.meteor_deflector.status"; }

        @Override protected Component doing() {
            return Component.translatable("block.heroesevolved.meteor_deflector." + (holds ? "holding" : armed() ? "armed" : "unarmed"), reach());
        }

        @Override protected void show(ServerLevel level, BlockPos pos) {
            Vec3 from = lens();
            SetPiecePayload.send(level, Piece.SKY_BUBBLE, from, from.add(reach(), 0, 0), 1, null);
        }

        /** Whether it can afford its cheapest shot. */
        public boolean armed() {
            return CoronaCellItem.charge(cell()) >= STAR_CORONA && battery.getEnergyStored() >= STAR_RF;
        }

        @Override
        protected boolean work(ServerLevel level, BlockPos pos) {
            keepOff(level);
            boolean ready = armed();
            if (level.getGameTime() % 5 != 0) return holds || ready;
            Vec3 lens = lens();
            int up = reachUp(upgrades()), great = reach() * 2;
            for (Meteor m : Meteors.all()) {
                if (m.level() != level || m.held()) continue;
                Vec3 sky = m.sky();
                if (sky.distanceToSqr(lens) > (double) up * up) continue;
                if (!m.great()) {
                    if (!covers(m.land()) || m.height() < MeteorGeometry.BURN_UP) continue;
                    if (!pay(STAR_CORONA, STAR_RF)) continue;
                    fire(level, lens, sky, false);
                    Meteors.struck(m, m.health() + 1, null, sky, true);
                } else {
                    if (m.land().subtract(lens).horizontalDistanceSqr() > (double) great * great || level.getGameTime() - lastGreatShot < GREAT_EVERY) continue;
                    if (!pay(spec.corona(), GREAT_RF)) continue;
                    lastGreatShot = level.getGameTime();
                    fire(level, lens, sky, true);
                    Meteors.struck(m, MeteorGeometry.hitCap(m.maxHealth()), null, sky, false);
                }
            }
            return holds || armed();
        }

        /** One tick of keeping the heat off, if there is any and it can pay. */
        private void keepOff(ServerLevel level) {
            int size = upgrades() + 1;
            boolean now = level.isDay() && FlareSky.over(level).heat() > 0 && pay(held % HEAT_EVERY == 0 ? size : 0, HEAT_RF * size);
            if (now) {
                if (held++ % SEEN == 0) SetPiecePayload.send(level, Piece.SKY_HOLDS, lens(), lens().add(reach(), 0, 0), 1, null);
                if (held % HEAT_EVERY == 0) setChanged();
            }
            if (now == holds) return;
            holds = now;
            level.playSound(null, worldPosition, now ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.5F, 1.4F);
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }

        /** Lightning that would have come down somewhere under the dome: it takes it. */
        private void caught(ServerLevel level, LightningBolt bolt) {
            bolt.setPos(lens());
            bolt.setVisualOnly(true);
            battery.set(Math.min(battery.getMaxEnergyStored(), battery.getEnergyStored() + BOLT_RF));
            level.playSound(null, worldPosition, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.BLOCKS, 1.5F, 1.4F);
        }

        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            // (A chunk that unloads and loads again doesn't pay a fresh Corona.)
            tag.putInt("Held", held);
        }

        @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            CompoundTag tag = super.getUpdateTag(registries);
            tag.putBoolean("Holds", holds);
            return tag;
        }

        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            held = tag.getInt("Held");
            holds = tag.getBoolean("Holds");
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
