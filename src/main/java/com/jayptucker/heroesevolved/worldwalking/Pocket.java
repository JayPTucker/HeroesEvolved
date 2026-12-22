package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * Pocket: a small seam by the off hand, and behind it a ledge in the old land with room for nine things. It is the same
 * ledge wherever the bearer stands ({@link WalkerData.Walker#pocket}), and whoever can no longer reach it, having
 * unlearned it or lost the power, is handed what was on it.
 */
public final class Pocket {
    /** How long the hand takes to reach it, and how long its seam may stand. */
    private static final int REACHES = 9, STANDS = 1200;

    private Pocket() {}

    private static boolean reaches(ServerPlayer p) { return NewPowers.wields(p, NewPowers.WORLDWALKING) && has(p, "pocket"); }

    static boolean open(ServerPlayer p) {
        pose(p, ArmPose.WW_POCKET, 18);
        Vec3 look = StyleHits.level(p), right = StyleHits.right(look);
        double side = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? -1 : 1;
        Vec3 at = p.position().add(look.scale(.95)).add(right.scale(.5 * side)).add(0, p.getEyeHeight() * .72, 0);
        OldLand.use(p);
        Seams.Seam seam = Seams.open(p, at, WorldwalkingGeometry.slant(look, 70 * side), 1.3, .38, false, -1, STANDS);
        seam.still = true;
        sound(p, at, SoundEvents.AMETHYST_CLUSTER_PLACE, .8F, 1.3F);
        Casts.start(later(p, REACHES, () -> {
            if (!reaches(p)) { Seams.shut(seam, false); return; }
            WalkerData data = WalkerData.get(p.getServer());
            NonNullList<ItemStack> things = data.of(p.getUUID()).pocket;
            p.openMenu(new SimpleMenuProvider((id, inventory, player) -> new ChestMenu(MenuType.GENERIC_9x1, id, inventory, new Ledge(data, things, p, seam), 1),
                    Component.translatable("worldwalking.heroesevolved.pocket")));
        }));
        return true;
    }

    /** The nine places, kept with everything else a Worldwalker keeps. */
    private record Ledge(WalkerData data, NonNullList<ItemStack> things, ServerPlayer p, Seams.Seam seam) implements net.minecraft.world.Container {
        @Override public int getContainerSize() { return things.size(); }
        @Override public boolean isEmpty() { return things.stream().allMatch(ItemStack::isEmpty); }
        @Override public ItemStack getItem(int slot) { return things.get(slot); }
        @Override public ItemStack removeItem(int slot, int count) { ItemStack out = net.minecraft.world.ContainerHelper.removeItem(things, slot, count); setChanged(); return out; }
        @Override public ItemStack removeItemNoUpdate(int slot) { setChanged(); return net.minecraft.world.ContainerHelper.takeItem(things, slot); }
        @Override public void setItem(int slot, ItemStack stack) { things.set(slot, stack); setChanged(); }
        @Override public void setChanged() { data.setDirty(); }
        @Override public boolean stillValid(Player player) { return player == p && p.isAlive() && reaches(p); }
        @Override public void stopOpen(Player player) { Seams.shut(seam, false); }
        @Override public void clearContent() { things.clear(); setChanged(); }
    }

    /** Once a second: what was left on the ledge by somebody who can no longer reach it comes back to them. */
    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        WalkerData data = WalkerData.get(server);
        data.all().forEach((id, walker) -> {
            if (walker.pocket.stream().allMatch(ItemStack::isEmpty)) return;
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !p.isAlive() || p.isSpectator() || reaches(p) || p.containerMenu instanceof ChestMenu open && open.getContainer() instanceof Ledge) return;
            for (int i = 0; i < walker.pocket.size(); i++) {
                ItemStack stack = walker.pocket.set(i, ItemStack.EMPTY);
                if (!stack.isEmpty()) p.getInventory().placeItemBackInInventory(stack);
            }
            data.setDirty();
            say(p, "worldwalking.heroesevolved.pocket_back");
        });
    }
}
