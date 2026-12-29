package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.stream.Collectors;

/** The admin console's Telekinesis row: what's in whose hands, eight of them, something to pick up, and all of it put down. */
public final class KineticAdmin {
    public static final String[] STARTS = {"Selected: Eight Hands (their overcharge)", "Selected: a sword and a shield in their far hands", "Selected: one of everything a hand can use, on the ground", "Selected: both hands empty and rested"};
    private static final Item[] ONE_OF_EACH = {Items.IRON_SWORD, Items.SHIELD, Items.TORCH, Items.WATER_BUCKET, Items.BOW, Items.ARROW, Items.IRON_PICKAXE, Items.COBBLESTONE};
    private KineticAdmin() {}

    /** What somebody's hands are doing, in words. */
    static String hands(ServerPlayer p) {
        if (Fingers.FINGERS.spent(p)) return "worn out: none of their far hands will come";
        List<FarHand> all = FarHands.of(p);
        String in = all.stream().filter(h -> !h.empty()).map(h -> (h.body != null ? h.body.getName() : h.stack.getHoverName()).getString() + (h.lent != null ? " (lent)" : h.left != null ? " (left there)" : "")).collect(Collectors.joining(", "));
        StringBuilder out = new StringBuilder(all.size() > KineticGeometry.HANDS ? all.size() + " hands, " : "").append(in.isEmpty() ? "nothing in either hand" : "holding " + in);
        int caught = Caught.count(p), up = Juggling.count(p);
        if (caught > 0) out.append(", ").append(caught).append(" caught out of the air");
        if (up > 0) out.append(", juggling ").append(up);
        if (KineticTravel.floats(p)) out.append(", levitating");
        return out.toString();
    }
    private static List<ServerPlayer> busy() { return FarHands.owners().stream().filter(p -> !FarHands.holding(p).isEmpty() || Casts.running(p, KineticMoves.Busy.class) != null || FarHands.of(p).size() > KineticGeometry.HANDS).toList(); }
    public static boolean active() { return !busy().isEmpty(); }
    public static String status() { List<ServerPlayer> all = busy(); return all.isEmpty() ? "Nobody's got hold of anything." : all.stream().map(p -> p.getGameProfile().getName() + ": " + hands(p)).collect(Collectors.joining("; ")) + "."; }
    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.TELEKINESIS_ID)) return name + " hasn't got Telekinesis: give it to them first.";
        return switch (variant) {
            case 0 -> Fingers.FINGERS.surge(target, true) ? name + " has eight hands for 8 seconds. After that they'll start to pay for it." : name + " has them already, or is still worn out.";
            case 1 -> {
                for (Item item : new Item[]{Items.IRON_SWORD, Items.SHIELD}) { FarHand h = FarHands.free(target); if (h != null) FarHands.give(target, h, new ItemStack(item), KineticMoves.hand(target)); }
                yield name + "'s far hands: " + hands(target) + ".";
            }
            case 2 -> {
                Vec3 way = KineticMoves.forward(target), side = way.yRot((float) -Math.PI / 2);
                for (int i = 0; i < ONE_OF_EACH.length; i++) {
                    Vec3 at = target.position().add(way.scale(4)).add(side.scale((i - (ONE_OF_EACH.length - 1) / 2.0) * 1.1)).add(0, .5, 0);
                    ItemEntity item = new ItemEntity(target.serverLevel(), at.x, at.y, at.z, new ItemStack(ONE_OF_EACH[i], ONE_OF_EACH[i].getDefaultMaxStackSize()));
                    item.setDeltaMovement(Vec3.ZERO);
                    target.serverLevel().addFreshEntity(item);
                }
                yield "One of each, in front of " + name + ".";
            }
            default -> { TelekinesisService.stopAll(target); yield name + "'s hands are empty, and rested."; }
        };
    }
    public static String reset() {
        List<ServerPlayer> all = busy();
        for (ServerPlayer p : all) TelekinesisService.stopAll(p);
        return all.isEmpty() ? "Nobody was holding anything." : "Put down whatever " + all.size() + (all.size() == 1 ? " person was" : " people were") + " holding.";
    }
}
