package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.conjure.ConjureGeometry;
import com.jayptucker.heroesevolved.conjure.ConjuredArmor;
import com.jayptucker.heroesevolved.conjure.Element;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.List;

/**
 * Mountain Armor (Geokinesis, Mountain signature): Bedrock Mail roused. Geokinesis has one armour, Bedrock Mail
 * ({@code conjure/ConjuredArmor}, drawn by {@code ConjuredArmorLayer}); this calls it up onto every bare slot if it isn't
 * worn (on its own schedule, closing at {@link #ASSEMBLE}) or wakes the mail already worn ({@link #ROUSE}), and from then
 * its jade blazes. For eight seconds she wears the mountain: +10 armor, +4 toughness, no knockback, a little slower, and
 * every punch lands 3 + tier/2 harder and shoves. When it runs out, or on a second press, the plates blast off her: 5 +
 * tier to every foe within five blocks, thrown back, and the mail is gone until she calls it again. (Until 5 December
 * 2026 it drew its own floating slabs, which ignored the limbs; the user asked for one armour.)
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MountainArmor {
    public static final String ID = "mountain_armor";
    /** Ticks until the mountain closes: the mail called up from nothing (its last piece lands), or the mail already worn. */
    public static final int ASSEMBLE = ConjureGeometry.formed(), ROUSE = 6, HOLD = 160;
    public static final double BURST = 5;
    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "mountain_armor");

    /** It comes out of the ground in a ring this far from them, so they stand on an island. */
    static final double MOAT = 2.6, MOAT_OUT = 3.7;
    /** How long after the blast the moat shuts on whoever it knocked in. */
    static final int MOAT_SHUTS = 14;

    private MountainArmor() {}

    /** The ring of ground it is made of. */
    static List<BlockPos> moat(BlockPos middle) {
        List<BlockPos> out = GeoGeometry.disc(middle, MOAT_OUT);
        out.removeIf(c -> Math.sqrt(c.distSqr(middle)) < MOAT);
        return out;
    }

    public static boolean canUse(ServerPlayer p) { return true; }

    public static boolean activate(ServerPlayer p, int tier) {
        Run run = new Run(p, tier);
        if (!Signatures.start(ID, run)) return false;
        ConjuredArmor.Suit suit = ConjuredArmor.suit(p);
        boolean worn = suit != null && suit.element == Element.STONE;
        boolean bare = false;
        for (EquipmentSlot slot : ConjureGeometry.SLOTS) bare |= p.getItemBySlot(slot).isEmpty();
        // Called up from nothing, the mail brings its own gesture and pieces (ConjureArt); paid for by this cast, so no upkeep.
        boolean called = !worn && bare && ConjuredArmor.start(p, Element.STONE, false);
        run.closes = called ? ASSEMBLE : ROUSE;
        if (DensityService.footing(p) != null) run.moat = Pits.open(p, moat(p.blockPosition().below()), 1, GeoGeometry.WARN, true);
        ConjuredArmor.rouse(p, p.level().getGameTime() + run.closes);
        SetPiecePayload.sendSeeded(run.level, Piece.DENSITY_ARMOR, p.position(), p.position().add(p.getLookAngle()), run.closes, p, 0, 0);
        if (!called) ArmPosePayload.show(p, ArmPose.EARTH_RAISE, run.closes + 4);
        run.level.playSound(null, p.blockPosition(), SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 1.6F, .6F);
        run.level.playSound(null, p.blockPosition(), SoundEvents.WARDEN_DIG, SoundSource.PLAYERS, 1, 1.2F);
        return true;
    }

    /** Whether this player is wearing the mountain (once it has closed). */
    public static boolean wearing(ServerPlayer p) {
        Run run = Signatures.get(ID, p);
        return run != null && run.age >= run.closes && !run.burst;
    }

    static final class Run extends Signatures.Run {
        boolean burst, armed;
        int closes = ASSEMBLE;
        /** The hole it came out of. */
        Pits.Pit moat;

        Run(ServerPlayer player, int tier) { super(player, tier); }

        @Override protected boolean tick() {
            if (age == closes) {
                arm(true);
                level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, .8F, .6F);
                ArmPosePayload.show(player, ArmPose.EARTH_STANCE, 14);
            }
            if (age >= HOLD) { blast(); return false; }
            return true;
        }

        @Override protected boolean press() {
            if (age < closes) return false;
            blast();
            Signatures.end(ID, player);
            return true;
        }

        @Override protected void cancel() { arm(false); ConjuredArmor.rouse(player, -1); if (moat != null) Pits.shut(moat, Pits.How.ITSELF, GeoGeometry.WARN); }

        private void arm(boolean on) {
            if (armed == on) return;
            armed = on;
            modify(Attributes.ARMOR, 10, AttributeModifier.Operation.ADD_VALUE, on);
            modify(Attributes.ARMOR_TOUGHNESS, 4, AttributeModifier.Operation.ADD_VALUE, on);
            modify(Attributes.KNOCKBACK_RESISTANCE, 1, AttributeModifier.Operation.ADD_VALUE, on);
            modify(Attributes.MOVEMENT_SPEED, -.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, on);
        }

        private void modify(Holder<Attribute> attribute, double amount, AttributeModifier.Operation op, boolean on) {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance == null) return;
            instance.removeModifier(MODIFIER);
            if (on) instance.addTransientModifier(new AttributeModifier(MODIFIER, amount, op));
        }

        /** The plates blast off her: the mail breaks away, every piece at once. */
        void blast() {
            if (burst) return;
            burst = true;
            arm(false);
            ConjuredArmor.Suit suit = ConjuredArmor.suit(player);
            if (suit != null && suit.element == Element.STONE) ConjuredArmor.end(player, false);
            float damage = 5 + tier;
            Vec3 at = player.position();
            for (LivingEntity foe : Signatures.foes(player, at.add(0, 1, 0), BURST, true)) {
                Signatures.hit(foe, player.damageSources().explosion(player, player), damage);
                Vec3 out = foe.position().subtract(at).multiply(1, 0, 1);
                Vec3 way = out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize();
                // Still on the island with them: the blast knocks them into the moat.
                if (moat != null && moat.open()) {
                    BlockPos in = moat.cell(moat.middle().add(way.scale((MOAT + MOAT_OUT) / 2)), 1);
                    if (in != null && foe.position().distanceTo(moat.middle()) < MOAT_OUT + 1.5 && Pits.take(moat, foe, in)) continue;
                }
                Signatures.fling(foe, way.scale(1.1).add(0, .4, 0));
            }
            if (moat != null) Pits.shut(moat, Pits.How.HARD, MOAT_SHUTS);
            SetPiecePayload.send(level, Piece.DENSITY_ARMOR_BURST, at, at.add(player.getLookAngle()), (float) BURST, player);
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, .8F);
            level.playSound(null, player.blockPosition(), SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 2, .5F);
            CameraShakePayload.sendAround(level, at, BURST * 3, .9F, 10);
            ArmPosePayload.show(player, ArmPose.DENSITY_BURST, 12);
        }
    }

    /** A punch in the mountain lands harder and shoves. */
    @SubscribeEvent public static void punch(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || event.getSource().getDirectEntity() != p
                || !event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK) || !wearing(p)) return;
        Run run = Signatures.get(ID, p);
        event.setAmount(event.getAmount() + 3 + run.tier / 2F);
        LivingEntity target = event.getEntity();
        Vec3 out = target.position().subtract(p.position()).multiply(1, 0, 1);
        if (out.lengthSqr() > 1e-4) Signatures.fling(target, out.normalize().scale(.8).add(0, .25, 0));
    }
}
