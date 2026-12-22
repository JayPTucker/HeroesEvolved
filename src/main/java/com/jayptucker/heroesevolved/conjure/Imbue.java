package com.jayptucker.heroesevolved.conjure;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A power worked into the tool in the main hand: ice closes over it, flame runs along it, current crawls on it, or
 * stone grows over it. The coat stays for as long as the tool stays in hand and the stamina lasts: a little every
 * second ({@code StaminaDrain}), and a little more for every blow or block it improves. Press again to let it go.
 *
 * <table>
 *   <tr><th>Element</th><th>A blow</th><th>Digging</th></tr>
 *   <tr><td>Frost (Frost Edge)</td><td>+1 damage and the cold of a frost bolt</td><td>the ice takes the tool's wear</td></tr>
 *   <tr><td>Flame (Flame Edge)</td><td>+1 damage, four seconds burning</td><td>what you dig comes out smelted</td></tr>
 *   <tr><td>Charge (Charged Edge)</td><td>+1 damage; half the blow jumps to the nearest other foe</td><td>a quarter faster</td></tr>
 *   <tr><td>Stone (Stone Edge)</td><td>+2 damage and a harder shove</td><td>stone and ore half again as fast</td></tr>
 * </table>
 *
 * <p>Coats are kept on the server tick with their {@link ServerPlayer} (game-test players run too) and are never saved:
 * a coat is only ever on the stack the player holds now, so a crash or a logout leaves nothing on any item.</p>
 */
public final class Imbue {
    private Imbue() {}

    /** One coated tool: who holds it, which element, the very stack it was laid on, and its wear when last seen. */
    public static final class Coat {
        final ServerPlayer player;
        public final Element element;
        final ItemStack stack;
        final long since;
        int wear;

        Coat(ServerPlayer player, Element element, ItemStack stack, long since) {
            this.player = player; this.element = element; this.stack = stack; this.since = since; this.wear = stack.getDamageValue();
        }
    }

    /** Stamina per blow a coat improves. */
    public static final double PER_BLOW = 1.5;
    /** Stamina per block a coat improves (smelted, dug faster). */
    public static final double PER_BLOCK = .35;
    /** Stamina per point of wear Frost Edge takes for the tool. */
    public static final double PER_WEAR = .25;
    /** Extra damage per blow, by element. */
    public static float bonus(Element e) { return e == Element.STONE ? 2 : 1; }
    /** Cold a Frost Edge blow adds (a frost bolt's pulse is about this). */
    public static final int CHILL = 45;
    /** Seconds a Flame Edge blow sets burning. */
    public static final int BURN_SECONDS = 4;
    /** How far a Charged Edge blow's current jumps, and the share of the blow it carries. */
    public static final double ARC_RANGE = 4.5;
    public static final float ARC_SHARE = .5F;
    /** Stone Edge's extra shove. */
    public static final double SHOVE = .55;
    /** Digging speed: Charged Edge on anything, Stone Edge on what a pickaxe digs. */
    public static final float CHARGE_DIG = 1.25F, STONE_DIG = 1.5F;

    private static final Map<UUID, Coat> COATS = new ConcurrentHashMap<>();
    /** Above zero while a coat's own extra hit is being dealt, so it is not improved again. */
    private static int dealing;

    public static String drainId() { return "imbue"; }

    // ------------------------------------------------------------------
    // Starting and ending
    // ------------------------------------------------------------------

    /** Whether a stack can take a coat: any tool or melee weapon (swords, axes, pickaxes, shovels, hoes, shears, tridents, maces). */
    public static boolean coatable(ItemStack stack) {
        return !stack.isEmpty() && (stack.has(DataComponents.TOOL) || stack.getItem() instanceof TridentItem || stack.getItem() instanceof MaceItem);
    }

    public static boolean coated(ServerPlayer player) { return COATS.containsKey(player.getUUID()); }

    public static Coat coat(ServerPlayer player) { return COATS.get(player.getUUID()); }

    /** The coat on what this player is holding right now, or null. */
    public static Coat held(ServerPlayer player) {
        Coat coat = COATS.get(player.getUUID());
        return coat != null && coat.stack == player.getMainHandItem() ? coat : null;
    }

    public static boolean canStart(ServerPlayer player, Element element) {
        if (element == null) return false;
        if (!coatable(player.getMainHandItem())) {
            PowerFeedback.explain(player, Component.translatable("conjure.heroesevolved.imbue.no_tool"));
            return false;
        }
        if (element == Element.FLAME && player.isInWater()) {
            PowerFeedback.explain(player, Component.translatable("conjure.heroesevolved.imbue.wet"));
            return false;
        }
        return true;
    }

    /** Lays a coat on the main-hand tool. The key's cost is already paid; the drain starts now. */
    public static boolean start(ServerPlayer player, Element element) {
        if (!canStart(player, element)) return false;
        ItemStack stack = player.getMainHandItem();
        COATS.put(player.getUUID(), new Coat(player, element, stack, player.level().getGameTime()));
        StaminaDrain.start(player, drainId(), PowerBalance.drain(element.imbueId(), 1), false, false, () -> end(player, false));
        ArmPosePayload.show(player, gesture(element), ConjureGeometry.COAT_GESTURE);
        ServerLevel level = player.serverLevel();
        SetPiecePayload.sendSeeded(level, Piece.CONJURE_COAT, ConjureGeometry.hand(player, 1, false), ConjureGeometry.hand(player, 1, true),
                1, player, 0, element.ordinal());
        level.playSound(null, player.getX(), player.getY(), player.getZ(), coatSound(element), SoundSource.PLAYERS, .7F, 1.1F);
        ConjureSync.send(player);
        return true;
    }

    /** Ends the coat; {@code quiet} skips the sound (a logout, a test). */
    public static boolean end(ServerPlayer player, boolean quiet) {
        Coat coat = COATS.remove(player.getUUID());
        if (coat == null) return false;
        StaminaDrain.stop(player, drainId());
        if (!quiet && player.level() instanceof ServerLevel level) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), endSound(coat.element), SoundSource.PLAYERS, .5F, 1.2F);
            SetPiecePayload.sendSeeded(level, Piece.CONJURE_STRIKE, ConjureGeometry.hand(player, 1, true), ConjureGeometry.hand(player, 1, true).add(0, 1, 0),
                    .6F, null, 0, coat.element.ordinal());
        }
        ConjureSync.send(player);
        return true;
    }

    static ArmPose gesture(Element element) {
        return switch (element) {
            case FROST -> ArmPose.CRYO_COAT;
            case FLAME -> ArmPose.FIRE_COAT;
            case CHARGE -> ArmPose.ELECTRO_COAT;
            case STONE -> ArmPose.EARTH_COAT;
            case LODE -> ArmPose.AURORA_GATHER;
        };
    }

    private static net.minecraft.sounds.SoundEvent coatSound(Element e) {
        return switch (e) {
            case FROST -> SoundEvents.AMETHYST_BLOCK_RESONATE;
            case FLAME -> SoundEvents.FIRECHARGE_USE;
            case CHARGE -> SoundEvents.BEACON_ACTIVATE;
            case STONE -> SoundEvents.DEEPSLATE_PLACE;
            case LODE -> SoundEvents.CHAIN_PLACE;
        };
    }

    private static net.minecraft.sounds.SoundEvent endSound(Element e) {
        return switch (e) {
            case FROST -> SoundEvents.GLASS_BREAK;
            case FLAME -> SoundEvents.FIRE_EXTINGUISH;
            case CHARGE -> SoundEvents.BEACON_DEACTIVATE;
            case STONE -> SoundEvents.STONE_BREAK;
            case LODE -> SoundEvents.CHAIN_BREAK;
        };
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    public static void tick(MinecraftServer server) {
        for (Coat coat : List.copyOf(COATS.values())) {
            ServerPlayer p = coat.player;
            if (p.isRemoved() || !p.isAlive() || Element.of(ConjureRules.power(p)) != coat.element || !ConjureRules.powerOn(p)) {
                end(p, p.isRemoved());
                continue;
            }
            // The coat is on that tool only: put it away, drop it or break it and the coat falls away.
            if (p.getMainHandItem() != coat.stack || coat.stack.isEmpty()) { end(p, false); continue; }
            if (coat.element == Element.FLAME && p.isInWater()) {
                PowerFeedback.explain(p, Component.translatable("conjure.heroesevolved.imbue.doused"));
                end(p, false);
                continue;
            }
            if (coat.element == Element.FROST && p.isInLava()) { end(p, false); continue; }
            // Frost Edge: the ice takes the wear the tool would have taken, while the stamina pays for it.
            int wear = coat.stack.getDamageValue();
            if (coat.element == Element.FROST && wear > coat.wear) {
                int taken = wear - coat.wear;
                if (PlayerEnergyService.drain(p, PER_WEAR * taken * PowerBalance.costScale())) coat.stack.setDamageValue(coat.wear);
                else coat.wear = wear;
            } else coat.wear = wear;
        }
    }

    // ------------------------------------------------------------------
    // What a coat does
    // ------------------------------------------------------------------

    /**
     * A melee blow from a coated tool, before it lands: returns the damage it now deals. Pays {@link #PER_BLOW}; with
     * nothing left to pay, the blow lands as it would have. Called for the struck creature only (a sweep is several).
     */
    public static float blow(ServerPlayer player, LivingEntity target, float amount) {
        Coat coat = held(player);
        if (coat == null || dealing > 0 || !target.isAlive()) return amount;
        if (!PlayerEnergyService.drain(player, PER_BLOW * PowerBalance.costScale())) return amount;
        Element e = coat.element;
        ServerLevel level = player.serverLevel();
        Vec3 at = target.position().add(0, target.getBbHeight() * .6, 0);
        switch (e) {
            case FROST -> com.jayptucker.heroesevolved.cryo.CryoService.chill(target, CHILL, player);
            case FLAME -> com.jayptucker.heroesevolved.pyro.PyroService.kindle(player, target, BURN_SECONDS);
            case CHARGE -> arc(player, target, amount, at);
            case STONE -> {
                Vec3 push = target.position().subtract(player.position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1e-4) target.knockback(SHOVE, -push.x, -push.z);
            }
        }
        // A tool coated in the element your armour is made of knits that armour as it strikes.
        ConjuredArmor.mendFrom(player, e);
        SetPiecePayload.sendSeeded(level, Piece.CONJURE_STRIKE, at, player.getEyePosition(), 1, null, 0, e.ordinal());
        return amount + bonus(e);
    }

    /** Charged Edge: half the blow jumps to the nearest other foe (two of them if the struck one is wet). */
    private static void arc(ServerPlayer player, LivingEntity struck, float amount, Vec3 from) {
        int jumps = struck.isInWaterRainOrBubble() || com.jayptucker.heroesevolved.hydro.HydroService.soaked(struck) ? 2 : 1;
        var others = player.serverLevel().getEntitiesOfClass(LivingEntity.class, struck.getBoundingBox().inflate(ARC_RANGE),
                o -> o != struck && o != player && com.jayptucker.heroesevolved.electro.ElectroService.hostile(player, o));
        others.sort(java.util.Comparator.comparingDouble(o -> o.distanceToSqr(struck)));
        dealing++;
        try {
            for (int i = 0; i < Math.min(jumps, others.size()); i++) {
                LivingEntity o = others.get(i);
                Vec3 to = o.position().add(0, o.getBbHeight() * .6, 0);
                com.jayptucker.heroesevolved.electro.ElectroService.drawArc(player.serverLevel(), from, to, player.getRandom());
                com.jayptucker.heroesevolved.electro.ElectroService.shock(player, o, (amount + bonus(Element.CHARGE)) * ARC_SHARE);
            }
        } finally {
            dealing--;
        }
    }

    /** How much faster a coated tool digs this block (1 for no change). Free to ask: digging pays when the block breaks. */
    public static float digSpeed(ServerPlayer player, BlockState state) {
        Coat coat = held(player);
        if (coat == null) return 1;
        return switch (coat.element) {
            case CHARGE -> CHARGE_DIG;
            case STONE -> state.is(BlockTags.MINEABLE_WITH_PICKAXE) ? STONE_DIG : 1;
            default -> 1;
        };
    }

    /** A block broken with a coated tool: Flame Edge smelts what drops; Live and Stone Edge pay for their speed. */
    public static void dug(ServerPlayer player, ServerLevel level, BlockState state, List<ItemEntity> drops) {
        Coat coat = held(player);
        if (coat == null) return;
        switch (coat.element) {
            case FLAME -> {
                boolean smelted = false;
                for (ItemEntity drop : drops) {
                    ItemStack raw = drop.getItem();
                    var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(raw), level);
                    if (recipe.isEmpty()) continue;
                    ItemStack out = recipe.get().value().getResultItem(level.registryAccess());
                    if (out.isEmpty()) continue;
                    if (!smelted && !PlayerEnergyService.drain(player, PER_BLOCK * PowerBalance.costScale())) return;
                    smelted = true;
                    drop.setItem(out.copyWithCount(Math.min(out.getMaxStackSize(), out.getCount() * raw.getCount())));
                }
                if (smelted) {
                    Vec3 at = drops.isEmpty() ? player.position() : drops.getFirst().position();
                    SetPiecePayload.sendSeeded(level, Piece.CONJURE_STRIKE, at, at.add(0, 1, 0), .7F, null, 0, Element.FLAME.ordinal());
                    level.playSound(null, at.x, at.y, at.z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, .6F, 1.3F);
                }
            }
            case CHARGE -> PlayerEnergyService.drain(player, PER_BLOCK * PowerBalance.costScale());
            case STONE -> { if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)) PlayerEnergyService.drain(player, PER_BLOCK * PowerBalance.costScale()); }
            default -> { }
        }
    }

    // ------------------------------------------------------------------
    // Bookkeeping
    // ------------------------------------------------------------------

    public static void forget(ServerPlayer player) {
        if (COATS.remove(player.getUUID()) != null) StaminaDrain.stop(player, drainId());
    }

    public static void clear() { COATS.clear(); }

    public static int count() { return COATS.size(); }
}
