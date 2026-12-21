package com.jayptucker.heroesevolved.conjure;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Armour a power shapes on the body: Rime Mail (Cryokinesis) and Bedrock Mail (Geokinesis). The pieces climb from the
 * feet to the head on {@link ConjureGeometry}'s schedule, each one only where no real armour is worn, and each gives its
 * protection on the tick it lands. It is held for as long as it is paid for (a drain each second) and dismissed by a
 * second press.
 *
 * <p>Every piece can take so much before it breaks: a blow wears the piece it lands on (by how high it struck), more if
 * the blow is the element's weakness (fire on ice, a blast on stone, a Flame or Stone Edge). A broken piece falls
 * away and grows back after {@link ConjureGeometry#REGROW} ticks, for {@link #REGROW_COST} stamina, while the armour is
 * kept up. Putting real armour on a slot takes the conjured piece there off.</p>
 *
 * <p>The protection is transient attribute modifiers (armour, toughness, knockback resistance, a little speed for
 * stone), so the client's armour bar agrees and nothing outlives a crash. Armour is kept on the server tick with its
 * {@link ServerPlayer}, so game-test players run too.</p>
 */
public final class ConjuredArmor {
    private ConjuredArmor() {}

    /** What one piece of one element gives: armour, toughness, how much it can take, knockback resistance, speed. */
    public record Plate(double armor, double toughness, float integrity, double knockback, double speed) {}

    /** In {@link ConjureGeometry#SLOTS} order: feet, legs, chest, head. Iron's 15 armour for ice; 17 and toughness for stone. */
    private static final Plate[] RIME = {
            new Plate(2, 0, 7, 0, 0), new Plate(5, 0, 11, 0, 0), new Plate(6, 0, 13, 0, 0), new Plate(2, 0, 7, 0, 0)};
    private static final Plate[] BEDROCK = {
            new Plate(2, 1, 9, .05, -.025), new Plate(6, 1, 14, .05, -.025), new Plate(7, 1, 17, .05, -.025), new Plate(2, 1, 9, .05, -.025)};

    /** Lodes: iron's armour and a hold on the ground, but any blow knocks the plate it lands on away, and it flies back. */
    private static final Plate[] LODESTONE = {
            new Plate(2, 0, .5F, .1, 0), new Plate(5, 0, .5F, .1, 0), new Plate(6, 0, .5F, .1, 0), new Plate(2, 0, .5F, .1, 0)};

    public static Plate plate(Element element, int index) {
        return (element == Element.STONE ? BEDROCK : element == Element.LODE ? LODESTONE : RIME)[index];
    }

    /** Stamina to grow a broken piece back. */
    public static final double REGROW_COST = 5;
    /** Cold Rime Mail puts into whoever strikes it in melee. */
    public static final int CHILL_BACK = 30;
    /** How much more a blow of the armour's weakness wears it. */
    public static final float WEAKNESS = 2, HEAVY = 1.5F;
    /** Integrity a blow from a tool coated in the armour's own element gives back to the most worn piece. */
    public static final float MEND = 1;

    public static final class Suit {
        final ServerPlayer player;
        public final Element element;
        final long cast;
        /** Game time each piece lands, or -1 where none forms (real armour there, or broken and not yet back). */
        final long[] formed = new long[4];
        /** What each piece can still take; 0 for none. */
        final float[] left = new float[4];
        /** When a broken piece may grow back, or -1. */
        final long[] regrow = {-1, -1, -1, -1};
        /** Whether each piece's protection is on the body yet (the server's half of the schedule). */
        final boolean[] worn = new boolean[4];
        /** When Mountain Armor rouses this Bedrock Mail (its jade blazes from then), or -1. */
        long roused = -1;

        Suit(ServerPlayer player, Element element, long cast) { this.player = player; this.element = element; this.cast = cast; }

        public boolean has(int i) { return formed[i] >= 0; }
        public boolean worn(int i) { return worn[i]; }
        public float left(int i) { return left[i]; }
        public long formed(int i) { return formed[i]; }
        public float fraction(int i) { return formed[i] < 0 ? 0 : Math.clamp(left[i] / plate(element, i).integrity(), 0, 1); }
        public int pieces() { int n = 0; for (int i = 0; i < 4; i++) if (worn[i]) n++; return n; }
        public long roused() { return roused; }
    }

    private static final Map<UUID, Suit> SUITS = new ConcurrentHashMap<>();

    public static String drainId() { return "conjured_armor"; }

    public static Suit suit(ServerPlayer player) { return SUITS.get(player.getUUID()); }

    public static boolean wearing(ServerPlayer player) { return SUITS.containsKey(player.getUUID()); }

    // ------------------------------------------------------------------
    // Starting and ending
    // ------------------------------------------------------------------

    public static boolean canStart(ServerPlayer player, Element element) {
        if (element == null || !element.armors) return false;
        for (EquipmentSlot slot : ConjureGeometry.SLOTS) if (player.getItemBySlot(slot).isEmpty()) return true;
        PowerFeedback.explain(player, Component.translatable("conjure.heroesevolved.armor.covered"));
        return false;
    }

    /** Shapes the armour: every bare slot gets a piece, landing on the shared schedule. The key's cost is paid already. */
    public static boolean start(ServerPlayer player, Element element) { return start(player, element, true); }

    /**
     * Shapes the armour; without {@code upkeep} it costs nothing per second (Mountain Armor calls Bedrock Mail up for
     * the eight seconds it has already paid for).
     */
    public static boolean start(ServerPlayer player, Element element, boolean upkeep) {
        if (!canStart(player, element)) return false;
        long now = player.level().getGameTime();
        Suit suit = new Suit(player, element, now);
        for (int i = 0; i < 4; i++) {
            boolean bare = player.getItemBySlot(ConjureGeometry.SLOTS[i]).isEmpty();
            suit.formed[i] = bare ? now + ConjureGeometry.arrive(i) : -1;
            suit.left[i] = bare ? plate(element, i).integrity() : 0;
        }
        SUITS.put(player.getUUID(), suit);
        if (upkeep) StaminaDrain.start(player, drainId(), PowerBalance.drain(element.armorId(), 2), false, false, () -> end(player, false));
        ArmPosePayload.show(player, gesture(element), ConjureGeometry.ARMOR_GESTURE);
        ServerLevel level = player.serverLevel();
        if (element == Element.LODE) {
            // The Lodes are already round them: AuroraArt stands them in as plates from the synced suit.
            level.playSound(null, player.getX(), player.getY(), player.getZ(), formSound(element), SoundSource.PLAYERS, .8F, .7F);
            ConjureSync.send(player);
            return true;
        }
        // The fragments leave the hand and reach each piece's place on the tick it lands (ConjureArt reads the same schedule).
        int mask = 0;
        for (int i = 0; i < 4; i++) if (suit.formed[i] >= 0) mask |= 1 << i;
        SetPiecePayload.sendSeeded(level, Piece.CONJURE_FORM, ConjureGeometry.hand(player, 1, true), player.position(), 1, player, 0,
                element.ordinal() | mask << 8);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), formSound(element), SoundSource.PLAYERS, .8F, .9F);
        ConjureSync.send(player);
        return true;
    }

    static com.jayptucker.heroesevolved.ability.ArmPose gesture(Element element) {
        return element == Element.LODE ? com.jayptucker.heroesevolved.ability.ArmPose.AURORA_GATHER
                : element == Element.STONE ? com.jayptucker.heroesevolved.ability.ArmPose.EARTH_MAIL
                : com.jayptucker.heroesevolved.ability.ArmPose.CRYO_MAIL;
    }

    /**
     * Mountain Armor rouses Bedrock Mail from game time {@code at} (its jade blazes: {@code ConjuredArmorLayer}), or calms
     * it with -1. The one armour Geokinesis wears; the mountain's own numbers stay in {@code phasing/MountainArmor}.
     */
    public static void rouse(ServerPlayer player, long at) {
        Suit suit = SUITS.get(player.getUUID());
        if (suit == null || suit.element != Element.STONE || suit.roused == at) return;
        suit.roused = at;
        ConjureSync.send(player);
    }

    /** Takes the armour off: every piece falls away. {@code quiet} skips the effects (a logout, a test). */
    public static boolean end(ServerPlayer player, boolean quiet) {
        Suit suit = SUITS.remove(player.getUUID());
        if (suit == null) return false;
        StaminaDrain.stop(player, drainId());
        for (int i = 0; i < 4; i++) {
            if (!quiet && suit.worn[i]) shatter(player, suit.element, i, false);
            remove(player, i);
        }
        ConjureSync.send(player);
        return true;
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    public static void tick(MinecraftServer server) {
        for (Suit suit : List.copyOf(SUITS.values())) {
            ServerPlayer p = suit.player;
            if (p.isRemoved() || !p.isAlive() || Element.of(ConjureRules.power(p)) != suit.element || !ConjureRules.powerOn(p)) {
                end(p, p.isRemoved());
                continue;
            }
            long now = p.level().getGameTime();
            boolean changed = false;
            for (int i = 0; i < 4; i++) {
                EquipmentSlot slot = ConjureGeometry.SLOTS[i];
                // Real armour put on over a conjured piece takes the piece off; a piece never forms under real armour.
                if (!p.getItemBySlot(slot).isEmpty()) {
                    if (suit.formed[i] >= 0 || suit.regrow[i] >= 0) {
                        if (suit.worn[i]) remove(p, i);
                        suit.worn[i] = false; suit.formed[i] = -1; suit.left[i] = 0; suit.regrow[i] = -1;
                        changed = true;
                    }
                    continue;
                }
                // A piece's protection goes on the tick the drawing shows it landing.
                if (!suit.worn[i] && suit.formed[i] >= 0 && now >= suit.formed[i]) {
                    apply(p, suit.element, i);
                    suit.worn[i] = true;
                    landed(p, suit.element, i);
                    changed = true;
                }
                // A broken piece grows back while the armour is kept up and the stamina pays for it.
                if (suit.regrow[i] >= 0 && now >= suit.regrow[i]) {
                    boolean lode = suit.element == Element.LODE;
                    if (lode || PlayerEnergyService.drain(p, REGROW_COST * PowerBalance.costScale())) {
                        suit.regrow[i] = -1;
                        suit.formed[i] = now + 4;
                        suit.left[i] = plate(suit.element, i).integrity();
                        if (!lode) SetPiecePayload.sendSeeded(p.serverLevel(), Piece.CONJURE_FORM, ConjureGeometry.at(p, i, 1).add(p.getLookAngle().scale(.8)),
                                p.position(), 1, p, 0, suit.element.ordinal() | (1 << i) << 8 | 1 << 16);
                        changed = true;
                    } else suit.regrow[i] = now + 20;
                }
            }
            if (changed) ConjureSync.send(p);
        }
    }

    // ------------------------------------------------------------------
    // Blows
    // ------------------------------------------------------------------

    /**
     * A blow that reached the body ({@code amount} before armour). Wears the piece it struck; Rime Mail chills a
     * melee attacker. Blows that ignore armour pass through it untouched.
     */
    public static void struck(ServerPlayer player, DamageSource source, float amount) {
        Suit suit = SUITS.get(player.getUUID());
        if (suit == null || amount <= 0 || source.is(DamageTypeTags.BYPASSES_ARMOR)) return;
        Vec3 from = source.getSourcePosition();
        if (source.getDirectEntity() != null) from = source.getDirectEntity().position().add(0, source.getDirectEntity().getBbHeight() * .7, 0);
        int index = nearestWorn(suit, ConjureGeometry.struck(player, from));
        if (index < 0) return;
        float wear = amount;
        if (suit.element == Element.FROST && com.jayptucker.heroesevolved.pyro.PyroService.fiery(source)) wear *= WEAKNESS;
        if (suit.element == Element.STONE && source.is(DamageTypeTags.IS_EXPLOSION)) wear *= WEAKNESS;
        if (source.getEntity() instanceof ServerPlayer attacker && source.getDirectEntity() == attacker) {
            Imbue.Coat coat = Imbue.held(attacker);
            if (coat != null && coat.element == Element.FLAME && suit.element == Element.FROST) wear *= WEAKNESS;
            else if (coat != null && coat.element == Element.STONE) wear *= HEAVY;
        }
        suit.left[index] -= wear;
        if (suit.element == Element.FROST && source.getDirectEntity() instanceof LivingEntity hitter && source.getDirectEntity() == source.getEntity()
                && hitter != player && hitter.distanceToSqr(player) < 16)
            com.jayptucker.heroesevolved.cryo.CryoService.chill(hitter, CHILL_BACK, player);
        if (suit.left[index] <= 0) {
            shatter(player, suit.element, index, true);
            remove(player, index);
            suit.worn[index] = false;
            suit.formed[index] = -1;
            suit.left[index] = 0;
            suit.regrow[index] = player.level().getGameTime() + ConjureGeometry.REGROW;
        }
        ConjureSync.send(player);
    }

    /** The worn piece nearest the one struck (the chest stands in for a missing helmet, and so on). */
    private static int nearestWorn(Suit suit, int index) {
        for (int d = 0; d < 4; d++) {
            if (index + d < 4 && suit.worn[index + d]) return index + d;
            if (index - d >= 0 && suit.worn[index - d]) return index - d;
        }
        return -1;
    }

    /** A blow from a tool coated in the armour's own element knits the most worn piece a little. */
    static void mendFrom(ServerPlayer player, Element coat) {
        Suit suit = SUITS.get(player.getUUID());
        if (suit == null || suit.element != coat) return;
        int worst = -1;
        float most = 0;
        for (int i = 0; i < 4; i++) {
            if (!suit.worn[i]) continue;
            float missing = plate(suit.element, i).integrity() - suit.left[i];
            if (missing > most) { most = missing; worst = i; }
        }
        if (worst < 0) return;
        suit.left[worst] = Math.min(plate(suit.element, worst).integrity(), suit.left[worst] + MEND);
        ConjureSync.send(player);
    }

    // ------------------------------------------------------------------
    // Attributes and effects
    // ------------------------------------------------------------------

    /** The id of the attribute modifiers one piece puts on the body. */
    public static ResourceLocation modifier(int index) {
        return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "conjured_armor_" + ConjureGeometry.SLOTS[index].getName());
    }

    private static void apply(ServerPlayer player, Element element, int index) {
        Plate plate = plate(element, index);
        set(player, Attributes.ARMOR, modifier(index), plate.armor(), AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.ARMOR_TOUGHNESS, modifier(index), plate.toughness(), AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.KNOCKBACK_RESISTANCE, modifier(index), plate.knockback(), AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.MOVEMENT_SPEED, modifier(index), plate.speed(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static void remove(ServerPlayer player, int index) {
        for (Holder<Attribute> a : List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE, Attributes.MOVEMENT_SPEED)) {
            AttributeInstance instance = player.getAttribute(a);
            if (instance != null) instance.removeModifier(modifier(index));
        }
    }

    private static void set(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation op) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(id);
        if (amount != 0) instance.addTransientModifier(new AttributeModifier(id, amount, op));
    }

    private static void landed(ServerPlayer player, Element element, int index) {
        Vec3 at = ConjureGeometry.at(player, index, 1);
        player.serverLevel().playSound(null, at.x, at.y, at.z, element == Element.LODE ? SoundEvents.CHAIN_PLACE : element == Element.STONE ? SoundEvents.DEEPSLATE_BRICKS_PLACE : SoundEvents.AMETHYST_BLOCK_PLACE,
                SoundSource.PLAYERS, .55F, .8F + index * .12F);
    }

    /** A piece falling away: broken by a blow ({@code broken}) or let go. */
    private static void shatter(ServerPlayer player, Element element, int index, boolean broken) {
        Vec3 at = ConjureGeometry.at(player, index, 1);
        if (element == Element.LODE) {
            if (broken) SetPiecePayload.send(player.serverLevel(), Piece.AURORA_HIT, at, at.add(player.getLookAngle()), 1.2F, player);
            player.serverLevel().playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, broken ? 1 : .5F, broken ? .8F : 1.3F);
            return;
        }
        SetPiecePayload.sendSeeded(player.serverLevel(), Piece.CONJURE_BREAK, at, at.add(player.getLookAngle()), broken ? 1.4F : 1,
                null, 0, element.ordinal() | index << 8);
        SoundEvent sound = element == Element.STONE ? SoundEvents.DEEPSLATE_BREAK : SoundEvents.GLASS_BREAK;
        player.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, broken ? .9F : .45F, broken ? .9F : 1.2F);
    }

    private static SoundEvent formSound(Element element) {
        return element == Element.LODE ? SoundEvents.CHAIN_PLACE : element == Element.STONE ? SoundEvents.GRINDSTONE_USE : SoundEvents.AMETHYST_BLOCK_CHIME;
    }

    // ------------------------------------------------------------------
    // Bookkeeping
    // ------------------------------------------------------------------

    public static void forget(ServerPlayer player) {
        Suit suit = SUITS.remove(player.getUUID());
        if (suit == null) return;
        StaminaDrain.stop(player, drainId());
        for (int i = 0; i < 4; i++) remove(player, i);
    }

    public static void clear() { SUITS.clear(); }

    public static int count() { return SUITS.size(); }
}
