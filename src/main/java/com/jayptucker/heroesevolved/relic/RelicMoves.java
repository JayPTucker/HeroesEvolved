package com.jayptucker.heroesevolved.relic;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.item.RelicsWorn;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.time.wayback.WayBack;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * The relic key ({@code ModKeyMappings.RELIC}): what a relic does for whoever hasn't got the power it belongs to (the user, December 28, 2026:
 * "players who don't have that power, maybe they can toggle the relic"). Its own power gets something else, and always
 * ({@code Lodes.capacity}, {@code LighthouseLensItem}, {@code Shards.income}, {@code redshift/Run}), and no key.
 *
 * <p>It rests for so long after each use, and it is the relic that rests, not whoever used it: handing it round doesn't get another out of it. That
 * is written on the stack, so the client reads it off its own pack ({@code gui/HudGauges}).
 */
public final class RelicMoves {
    /** Under this in a relic's custom data, the game time it answers again. */
    private static final String RESTS = "rests_until";

    public enum Move {
        HILT("hilt", ModItems.HIRO_SWORD_SHARDS::get, NewPowers.WORLDWALKING, RelicGeometry.APART_EVERY),
        COMPASS("compass", ModItems.SHIPS_COMPASS::get, NewPowers.AURORA, RelicGeometry.NEEDLE_EVERY),
        LENS("lens", ModItems.LIGHTHOUSE_LENS::get, NewPowers.SUNBORN, RelicGeometry.LAMP_EVERY),
        LAMP("lamp", ModItems.RED_SIGNAL_LAMP::get, NewPowers.REDSHIFT, RelicGeometry.RED_EVERY);

        public final String id;
        private final Supplier<? extends Item> item;
        /** Whose relic it is: they have no use for its key. */
        public final ResourceLocation power;
        public final int every;
        Move(String id, Supplier<? extends Item> item, ResourceLocation power, int every) { this.id = id; this.item = item; this.power = power; this.every = every; }
        public Item item() { return item.get(); }

        /** The line of its tooltip that says what its key does, and how often. */
        public Component help() {
            Component key = Component.keybind("key.heroesevolved.relic");
            return switch (this) {
                case HILT -> Component.translatable("item.heroesevolved.hiro_sword_shards.use", key, RelicGeometry.APART_LASTS / 20, every / 1200);
                case COMPASS -> Component.translatable("item.heroesevolved.ships_compass.use", key, (int) RelicGeometry.NEEDLE_REACH, every / 1200);
                case LENS -> Component.translatable("item.heroesevolved.lighthouse_lens.use", key, (int) RelicGeometry.LAMP_REACH, RelicGeometry.LAMP_BLIND / 20, every / 20);
                case LAMP -> Component.translatable("item.heroesevolved.red_signal_lamp.use", key, (int) RelicGeometry.RED_REACH, RelicGeometry.RED_LASTS / 20, every / 20);
            };
        }

        public static @Nullable Move of(ItemStack stack) {
            if (!stack.isEmpty()) for (Move move : values()) if (stack.is(move.item())) return move;
            return null;
        }
    }

    private RelicMoves() {}

    // ------------------------------------------------------------------ which one, and whether it rests

    /** The relic the key is for: in the main hand, else the other, else whichever they put on, else the hilt in their belt. {@code theirs} says which moves are no use to them. */
    public static ItemStack at(Player player, java.util.function.Predicate<Move> theirs) {
        ItemStack[] hands = {player.getMainHandItem(), player.getOffhandItem()};
        for (ItemStack stack : hands) { Move move = Move.of(stack); if (move != null && !theirs.test(move)) return stack; }
        ItemStack hilt = ItemStack.EMPTY;
        for (Move move : Move.values()) {
            ItemStack worn = theirs.test(move) ? ItemStack.EMPTY : RelicsWorn.worn(player, move.item());
            if (move == Move.HILT) hilt = worn; else if (!worn.isEmpty()) return worn;
        }
        return hilt;
    }

    private static long rests(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null || !data.contains(RESTS) ? 0 : data.copyTag().getLong(RESTS);
    }
    /** Ticks until {@code stack} answers again: 0 once it does. */
    public static long left(ItemStack stack, Level level) {
        long left = rests(stack) - level.getGameTime();
        Move move = Move.of(stack);
        // (A world's clock set back by an admin must not leave it resting for a year.)
        return move == null || left <= 0 || left > move.every ? 0 : left;
    }
    private static void rest(ItemStack stack, Level level, int ticks) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(RESTS, level.getGameTime() + ticks));
    }
    /** Every relic in {@code p}'s pack answers at once (the admin's "reset cooldowns"). */
    public static void rested(ServerPlayer p) {
        var pack = p.getInventory();
        for (int i = 0; i < pack.getContainerSize(); i++) if (left(pack.getItem(i), p.level()) > 0) rest(pack.getItem(i), p.level(), 0);
    }

    // ------------------------------------------------------------------ the key

    /** {@code p} pressed it. */
    public static void press(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || CutsceneGuard.watching(p) || Casts.running(p, Use.class) instanceof Use use && !use.again()) return;
        ItemStack stack = at(p, move -> NewPowers.wields(p, move.power));
        Move move = Move.of(stack);
        if (move == null) {
            ItemStack own = at(p, any -> false);
            if (own.isEmpty()) say(p, Component.translatable("relic.heroesevolved.none")); else say(p, Component.translatable("relic.heroesevolved.own", own.getHoverName()));
            return;
        }
        long left = left(stack, p.level());
        if (left > 0) { say(p, Component.translatable("relic.heroesevolved.rests", stack.getHoverName(), (left + 19) / 20)); return; }
        if (!PowerRules.canAct(p) || WayBack.inPast(p)) { say(p, Component.translatable("relic.heroesevolved.quiet", stack.getHoverName())); return; }
        Use use = switch (move) {
            case HILT -> new ComeApart(p);
            case COMPASS -> FollowTheNeedle.toward(p);
            case LENS -> new OnceRound(p);
            case LAMP -> new OnRed(p);
        };
        if (use == null) return;
        rest(stack, p.level(), move.every);
        Casts.start(use);
        use.begins();
    }

    static void say(ServerPlayer p, Component line) { p.displayClientMessage(line.copy().withStyle(ChatFormatting.GRAY), true); }

    /** One of them going on: it ends if the relic leaves them, or anything that would quiet a power quiets this. */
    abstract static class Use extends Casts.Cast {
        final Move move;
        Use(ServerPlayer p, Move move) { super(p, move.power); this.move = move; }
        @Override protected final boolean allowed() { return !RelicsWorn.on(p, move.item()).isEmpty(); }
        /** Its first moment, shown and heard. */
        abstract void begins();
        /** Whether another relic's may start while this goes on. */
        boolean again() { return false; }
    }
}
