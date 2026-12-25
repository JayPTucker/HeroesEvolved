package com.jayptucker.heroesevolved.story.bunker;

import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What makes a Cryochamber a healing pod: a battery any mod's cable fills and one Corona Cell, seated by using it on the pod. With
 * both, whoever steps in hurt is whole in {@link #HEALS_IN} ticks ({@link #treat}, run by {@link CryoChamberService} for its sleeper).
 * Without, the pod heals as slowly as it always has. It stands in the lower half. It isn't {@code MachinePower.Stocked}: the pods the
 * bunkers are built with have long since run down.
 */
public final class CryoChamberBlockEntity extends BlockEntity {
    /** How long a healing takes. */
    public static final int HEALS_IN = 100;

    private final MachinePower.Battery battery = new MachinePower.Battery(MachinePower.CRYOCHAMBER).onChange(this::setChanged);
    private ItemStack cell = ItemStack.EMPTY;
    /** Ticks left of a healing whose Corona is paid. */
    private int left;

    public CryoChamberBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.CRYOCHAMBER_ENTITY.get(), pos, state); }

    public MachinePower.Battery energy() { return battery; }
    public ItemStack cell() { return cell; }

    /** Seats {@code stack} and hands back the cell that was there. */
    public ItemStack swapCell(ItemStack stack) {
        ItemStack old = cell;
        cell = stack;
        setChanged();
        return old;
    }

    /** How many healings its cell has left in it. */
    public int healings() { return CoronaCellItem.charge(cell) / MachinePower.CRYOCHAMBER.corona() + (left > 0 ? 1 : 0); }

    /** What keeps it from healing anybody ("no_cell", "cell_spent", "no_power"), or null. */
    public @Nullable String waiting() {
        if (left > 0) return battery.getEnergyStored() < MachinePower.CRYOCHAMBER.perTick() ? "no_power" : null;
        return MachinePower.waiting(cell, MachinePower.CRYOCHAMBER, battery.getEnergyStored(), MachinePower.CRYOCHAMBER.perJob(HEALS_IN));
    }

    /** Whether there is anything about {@code player} to heal. */
    public static boolean ails(ServerPlayer player) {
        return player.getHealth() < player.getMaxHealth() || player.isOnFire() || player.getTicksFrozen() > 0
                || player.getActiveEffects().stream().anyMatch(CryoChamberBlockEntity::bad);
    }

    /** Every harmful effect, from any mod, but the Shanti strain: that has a cure of its own. */
    private static boolean bad(MobEffectInstance effect) {
        return effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && !effect.is(ModItems.SHANTI);
    }

    /** Takes every bad effect off {@code player}. */
    static void cleanse(ServerPlayer player) {
        for (MobEffectInstance effect : List.copyOf(player.getActiveEffects())) if (bad(effect)) player.removeEffect(effect.getEffect());
        player.clearFire();
        player.setTicksFrozen(0);
    }

    /** One tick with {@code player} inside: heals them if they need it and it can. True while it is at work. */
    boolean treat(ServerPlayer player) {
        if (left == 0) {
            if (!ails(player) || waiting() != null || !MachinePower.pay(cell, MachinePower.CRYOCHAMBER)) return false;
            left = HEALS_IN;
        }
        if (!battery.use(MachinePower.CRYOCHAMBER.perTick())) return false;
        player.heal((player.getMaxHealth() - player.getHealth()) / left);
        if (--left == 0) {
            player.setHealth(player.getMaxHealth());
            cleanse(player);
        }
        setChanged();
        return true;
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        battery.load(tag);
        cell = ItemStack.parseOptional(registries, tag.getCompound("Cell"));
        left = tag.getInt("Healing");
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        battery.save(tag);
        if (!cell.isEmpty()) tag.put("Cell", cell.save(registries));
        if (left > 0) tag.putInt("Healing", left);
    }
}
