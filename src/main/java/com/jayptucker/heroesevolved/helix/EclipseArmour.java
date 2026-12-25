package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.hazard.HazardDamage;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The Eclipse armour's Corona (Trello #247), one question for every piece of it: how much a piece or a body holds,
 * filling it and spending it.
 * <ul>
 *   <li><b>Dormant</b> (no Corona) it is only armor, though the strongest there is ({@link HelixItems#ECLIPSE}); its seams are dark.</li>
 *   <li><b>Charging:</b> worn, or on an armour stand, under the open sky through an Eclipse's totality
 *   ({@link EclipseCharging} calls {@link #eclipse} every second of it), threads of corona light run from the eclipsed
 *   sun into its seams and fill the pieces one at a time, helm first, {@link #PER_SECOND} a second. A Corona Cell used
 *   while wearing it pours its charge in ({@link CoronaCellItem#use}), and an electrokinetic's lightning tops it up
 *   to {@link #LIGHTNING_SHARE} of each piece, the way it charges machines ({@link #lightning}).</li>
 *   <li><b>Charged</b> it soaks blows before health does: each point of damage spends one Corona, from the fullest
 *   piece first ({@link #soak}). Hazards a suit answers (meltdown heat, friction), drowning, starving, the void and
 *   over-exertion (the wearer's own body paying for a held power) are not blows and pass through.</li>
 *   <li><b>Its gifts</b>: the cuirass holds a Nether Star behind its emblem, and while it is charged every charged piece
 *   worn adds its share (by what it holds) of a quarter more stamina ({@link #stamina}, through
 *   {@code PlayerEnergyService.getMaximumEnergy}) and of powers hitting 15% harder ({@link #strength}). Without the
 *   cuirass charged the other pieces only soak.</li>
 *   <li><b>Its Totality</b>: a whole charged set, at the press of a key, switches off every power round the wearer but the
 *   wearer's ({@link Totality}).</li>
 * </ul>
 * A full set holds {@link #SET}, a Corona Cell's worth. The charge lives on each piece (the {@link HelixItems#CORONA}
 * component), so it travels with the piece and every viewer sees its seams lit.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class EclipseArmour {
    /** Corona each piece holds. */
    public static final int HELM = 20, CUIRASS = 30, GREAVES = 30, SABATONS = 20, SET = HELM + CUIRASS + GREAVES + SABATONS;
    /** Corona a second the eclipsed sun pours in. A whole set fills in 50 seconds of the 3½-minute totality. */
    public static final int PER_SECOND = 2;
    /** Lightning fills a piece no further than this share of it. */
    public static final float LIGHTNING_SHARE = 0.5F;
    /** Corona from a Chain Lightning bolt, a held Live Current's pulse, and a called-down Lightning Strike. */
    public static final int BOLT = 3, PULSE = 1, STRIKE = 15;
    /** How close to where lightning lands a wearer must stand. */
    public static final double LIGHTNING_REACH = 2.5;
    /** The order the pieces fill in, and the seed each one's light carries. */
    public static final EquipmentSlot[] ORDER = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** What a thread of light comes from (in the set piece's seed, beside the slot). */
    public static final int FROM_SUN = 0, FROM_CELL = 1, FROM_LIGHTNING = 2;
    /** A whole charged set's gifts: this much more stamina, and powers hitting this much harder. */
    public static final float STAMINA_BONUS = 0.25F, POWER_BONUS = 0.15F;

    private EclipseArmour() {}

    // ------------------------------------------------------------------ one piece

    public static boolean is(ItemStack stack) { return stack.getItem() instanceof EclipseArmourItem; }

    public static int capacity(ItemStack stack) { return stack.getItem() instanceof EclipseArmourItem piece ? piece.capacity() : 0; }

    /** A piece's Corona (none recorded: dormant). */
    public static int charge(ItemStack stack) {
        return is(stack) ? Mth.clamp(stack.getOrDefault(HelixItems.CORONA.get(), 0), 0, capacity(stack)) : 0;
    }

    public static void set(ItemStack stack, int charge) {
        if (!is(stack)) return;
        int c = Mth.clamp(charge, 0, capacity(stack));
        if (c <= 0) stack.remove(HelixItems.CORONA.get());
        else stack.set(HelixItems.CORONA.get(), c);
    }

    /** How lit a piece's seams are: 0 dormant, else from a third to full with its charge. */
    public static float glow(ItemStack stack) {
        int c = charge(stack), cap = capacity(stack);
        return c <= 0 || cap <= 0 ? 0 : 0.35F + 0.65F * c / cap;
    }

    /** A piece full of Corona (the creative tab's and tests' charged piece). */
    public static ItemStack charged(Item piece) {
        ItemStack stack = new ItemStack(piece);
        set(stack, capacity(stack));
        return stack;
    }

    // ------------------------------------------------------------------ a body

    public static int charge(LivingEntity entity) {
        int sum = 0;
        for (EquipmentSlot slot : ORDER) sum += charge(entity.getItemBySlot(slot));
        return sum;
    }

    public static int capacity(LivingEntity entity) {
        int sum = 0;
        for (EquipmentSlot slot : ORDER) sum += capacity(entity.getItemBySlot(slot));
        return sum;
    }

    public static boolean wearing(LivingEntity entity) { return capacity(entity) > 0; }

    // ------------------------------------------------------------------ its gifts

    /**
     * How much of the set's gifts a body has, 0 to 1: the share of {@link #SET} its charged pieces hold, and nothing at
     * all unless the cuirass (the Nether Star) is among them.
     */
    public static float share(LivingEntity entity) {
        if (charge(entity.getItemBySlot(EquipmentSlot.CHEST)) <= 0) return 0;
        int lit = 0;
        for (EquipmentSlot slot : ORDER) {
            ItemStack piece = entity.getItemBySlot(slot);
            if (charge(piece) > 0) lit += capacity(piece);
        }
        return lit / (float) SET;
    }

    /** What the wearer's stamina bar is multiplied by (the one place max stamina asks, beside the Shanti strain). */
    public static double stamina(LivingEntity entity) { return 1 + STAMINA_BONUS * share(entity); }

    /** What the wearer's power hits are multiplied by. */
    public static float power(LivingEntity entity) { return 1 + POWER_BONUS * share(entity); }

    /**
     * A gifted wearer's powers hit harder: anything they deal that is not a plain weapon (a sword, an arrow, a bullet;
     * {@link com.jayptucker.heroesevolved.combat.BossLocks#plain}, the one question of what counts as a power's hit).
     */
    @SubscribeEvent
    public static void strength(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || player == event.getEntity()) return;
        float boost = power(player);
        if (boost <= 1 || com.jayptucker.heroesevolved.combat.BossLocks.plain(event.getSource())
                || !com.jayptucker.heroesevolved.combat.BossLocks.gifted(player)) return;
        event.setAmount(event.getAmount() * boost);
    }

    /**
     * Pours up to {@code amount} in, one piece at a time in {@link #ORDER}, each no further than {@code share} of it.
     * Returns what went in.
     */
    public static int fill(LivingEntity entity, int amount, float share) {
        int given = 0;
        for (EquipmentSlot slot : ORDER) {
            if (given >= amount) break;
            ItemStack stack = entity.getItemBySlot(slot);
            int cap = Mth.ceil(capacity(stack) * share), have = charge(stack);
            if (have >= cap) continue;
            int add = Math.min(cap - have, amount - given);
            set(stack, have + add);
            given += add;
        }
        return given;
    }

    /** Spends up to {@code amount}, from the fullest piece first. Returns what was spent. */
    public static int drain(LivingEntity entity, int amount) {
        int spent = 0;
        while (spent < amount) {
            ItemStack fullest = ItemStack.EMPTY;
            for (EquipmentSlot slot : ORDER) {
                ItemStack stack = entity.getItemBySlot(slot);
                if (charge(stack) > charge(fullest)) fullest = stack;
            }
            int have = charge(fullest);
            if (have <= 0) break;
            int take = Math.min(have, amount - spent);
            set(fullest, have - take);
            spent += take;
        }
        return spent;
    }

    /** The piece {@link #fill} would fill next, or null if every piece is full to {@code share}. */
    public static EquipmentSlot filling(LivingEntity entity, float share) {
        for (EquipmentSlot slot : ORDER) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (charge(stack) < Mth.ceil(capacity(stack) * share)) return slot;
        }
        return null;
    }

    static int index(EquipmentSlot slot) {
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i] == slot) return i;
        return 0;
    }

    // ------------------------------------------------------------------ soaking blows

    /**
     * Blows, not hazards a suit answers, not the void, drowning or hunger, and not over-exertion: its strain is set on
     * health whatever soaks it ({@code OverexertionService.harm}), so soaking it would only burn the Corona.
     */
    public static boolean soaks(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !source.is(DamageTypes.STARVE) && !source.is(DamageTypes.DROWN)
                && !source.is(HazardDamage.MELTDOWN) && !source.is(HazardDamage.FRICTION) && !source.is(OverexertionService.DAMAGE);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void soak(LivingDamageEvent.Pre event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level)) return;
        float damage = event.getNewDamage();
        if (damage <= 0 || !soaks(event.getSource())) return;
        int have = charge(entity);
        if (have <= 0) return;
        int spent = drain(entity, Math.min(have, Mth.ceil(damage - 1.0E-4F)));
        event.setNewDamage(Math.max(0, damage - spent));
        Vec3 chest = entity.position().add(0, entity.getBbHeight() * 0.62, 0);
        Vec3 from = event.getSource().getSourcePosition() != null ? event.getSource().getSourcePosition() : chest.add(entity.getLookAngle());
        SetPiecePayload.send(level, Piece.ECLIPSE_SOAK, chest, from, Math.min(2, 0.6F + spent / 6F), entity);
        level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.AMETHYST_BLOCK_HIT, entity.getSoundSource(), 1.2F, 1.4F);
        if (charge(entity) <= 0)
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.BEACON_DEACTIVATE, entity.getSoundSource(), 0.8F, 1.3F);
    }

    // ------------------------------------------------------------------ filling it

    /** Under the open sky: full sky light at the eyes, the same test as looking at the eclipse through the glasses. */
    static boolean openSky(ServerLevel level, LivingEntity wearer) {
        return level.canSeeSky(BlockPos.containing(wearer.getEyePosition()));
    }

    /**
     * One second of totality: every wearer under the open sky in the overworld near a player (players, and armour
     * stands within {@link EclipseCharging#RADIUS} of one) takes {@link #PER_SECOND} into the piece it is filling.
     * Returns how many bodies drank.
     */
    public static int eclipse(ServerLevel level) {
        Set<LivingEntity> wearers = new LinkedHashSet<>();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            if (wearing(player)) wearers.add(player);
            wearers.addAll(level.getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(EclipseCharging.RADIUS), EclipseArmour::wearing));
        }
        int drank = 0;
        for (LivingEntity wearer : wearers) {
            if (!wearer.isAlive() || !openSky(level, wearer)) continue;
            EquipmentSlot slot = filling(wearer, 1);
            if (slot == null) continue;
            ItemStack piece = wearer.getItemBySlot(slot);
            fill(wearer, PER_SECOND, 1);
            drank++;
            float full = charge(piece) / (float) capacity(piece);
            Vec3 feet = wearer.position();
            SetPiecePayload.sendSeeded(level, Piece.ECLIPSE_THREAD, feet, feet, full, wearer, 0, index(slot) + 4 * FROM_SUN);
            if (full >= 1) lit(level, wearer, slot, FROM_SUN);
            else if (charge(piece) % 6 == PER_SECOND)
                level.playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 0.6F + full);
        }
        return drank;
    }

    /** A piece's seams catching all at once: a ring round it and a bright chord. */
    private static void lit(ServerLevel level, LivingEntity wearer, EquipmentSlot slot, int from) {
        Vec3 feet = wearer.position();
        SetPiecePayload.sendSeeded(level, Piece.ECLIPSE_LIT, feet, feet, 1, wearer, 0, index(slot) + 4 * from);
        level.playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7F, 1.6F);
        level.playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1F, 0.8F);
    }

    /**
     * A Corona Cell used while wearing the armour: its charge pours into the seams, the helm first, as far as the cell
     * holds. Returns what went in (0: nothing to fill, or a spent cell).
     */
    public static int feed(ServerPlayer player, ItemStack cell) {
        int room = capacity(player) - charge(player), have = CoronaCellItem.charge(cell);
        if (room <= 0 || have <= 0) return 0;
        EquipmentSlot first = filling(player, 1);
        int given = fill(player, Math.min(room, have), 1);
        CoronaCellItem.set(cell, have - given);
        if (player.level() instanceof ServerLevel level) {
            Vec3 feet = player.position();
            SetPiecePayload.sendSeeded(level, Piece.ECLIPSE_THREAD, feet, feet, 1, player, 0, index(first) + 4 * FROM_CELL);
            lit(level, player, first, FROM_CELL);
        }
        return given;
    }

    /**
     * An electrokinetic's lightning landing at {@code at}: whoever wears the armour within {@link #LIGHTNING_REACH}
     * of it (the caster, an ally, an armour stand) drinks {@code amount}, up to {@link #LIGHTNING_SHARE} of each piece.
     * A foe's armour drinks nothing. Returns what went in, all told.
     */
    public static int lightning(ServerLevel level, Vec3 at, ServerPlayer caster, int amount) {
        if (amount <= 0) return 0;
        int total = 0;
        for (LivingEntity wearer : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(LIGHTNING_REACH),
                e -> e.isAlive() && wearing(e) && (e == caster || e instanceof ArmorStand || caster != null && Allies.allied(caster, e)))) {
            EquipmentSlot slot = filling(wearer, LIGHTNING_SHARE);
            if (slot == null) continue;
            int given = fill(wearer, amount, LIGHTNING_SHARE);
            total += given;
            if (given > 0) {
                Vec3 feet = wearer.position();
                SetPiecePayload.sendSeeded(level, Piece.ECLIPSE_LIT, feet, feet, 0.6F, wearer, 0, index(slot) + 4 * FROM_LIGHTNING);
                level.playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1F, 1.6F);
            }
        }
        return total;
    }
}
