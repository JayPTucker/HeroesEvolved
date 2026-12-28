package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.radiation.RadiationMoves.*;

/**
 * Induced Radioactivity's tree. Meltdown is how it gets out, Reactor is living near the top, and Fallout is what they've got. The names
 * here are what every node is asked for by; most of them are asked where they matter ({@link Vents}, {@link RadiationMoves}, {@link Core}).
 * What lives here is the eight you press, and what happens when somebody hurts them or dies of them.
 */
public final class RadiationSkills {
    // Meltdown
    public static final String SEARING_PALMS = "radiation_0_0", HEAT_VENT = "radiation_heat_vent", CHAIN_VENT = "radiation_clean_vent", KILN = "radiation_kiln", BOTH_WAYS = "radiation_both_ways",
            STEPPING = "radiation_stepping_stones", HOT_LANDING = "radiation_hot_landing", FORK = "radiation_fork", BURN_IN = "radiation_burn_in", STRAIGHT = "radiation_straight_through", SUPERCRITICAL = "radiation_containment";
    // Reactor
    public static final String HOT_START = "radiation_1_0", LEAD_SKIN = "radiation_1_1", REACTOR_CORE = "radiation_reactor_core", SAFE_VENTING = "radiation_1_2", FUEL_ROD = "radiation_fuel_rod",
            CLUSTER = "radiation_cluster", FUSE = "radiation_fuse", STEADY_HANDS = "radiation_steady_hands", BREEDER = "radiation_reactor";
    // Fallout
    public static final String GEIGER = "radiation_geiger", DECONTAMINATE = "radiation_2_1", GLOWING_PATH = "radiation_glowing_path", SECOND_WAVE = "radiation_second_wave", DEAD_ZONE = "radiation_dead_zone",
            QUARANTINE = "radiation_quarantine", CARRIER = "radiation_carrier", HALF_LIFE = "radiation_wider_path", CATASTROPHE = "radiation_catastrophe";

    static final int LEAD_TICKS = 160, PATH_TICKS = 160, STEADY_TICKS = 120, CARRY_TICKS = 120, SOFT_TICKS = 100, MOST = 30;
    public static final double GEIGER_REACH = 24;
    private static final ResourceLocation SOFT = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "kiln");
    private static final Map<UUID, Long> LEAD = new HashMap<>(), PATHS = new HashMap<>();
    private static final Map<LivingEntity, Long> SOFTENED = new HashMap<>();

    private RadiationSkills() {}

    public static boolean has(ServerPlayer p, String id) { return SkillTreeService.has(p, id); }

    // ---- The keys
    public static AbilityAction action(SkillCatalog.Node node) {
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> canUse(c.player(), node.id()))
                .activate(c -> activate(c.player(), node.id(), c.abilityLevel()))
                .followUp(c -> { Press.down(c.player(), node.id()); return node.id().equals(FUEL_ROD) && FuelRod.recall(c.player()); })
                .release(c -> Press.up(c.player(), node.id())).build();
    }
    public static boolean canUse(ServerPlayer p, String id) {
        if (!RadiationMoves.mine(p) || !has(p, id) || p.isPassenger() || Core.kneeling(p) || RadiationService.voluntary(p) || PowerIntroService.radiationChargeRemaining(p) > 0 || Casts.running(p, Hands.class) != null) return false;
        return switch (id) {
            case FUEL_ROD -> FuelRod.canUse(p);
            case QUARANTINE -> Quarantine.canUse(p);
            case CARRIER -> pointed(p) != null || refuse(p, "radiation.heroesevolved.nobody_carrying");
            case HEAT_VENT, LEAD_SKIN, REACTOR_CORE, STEADY_HANDS, DECONTAMINATE, GLOWING_PATH -> true;
            default -> false;
        };
    }
    public static boolean activate(ServerPlayer p, String id, int tier) {
        boolean done = switch (id) {
            case HEAT_VENT -> heatVent(p);
            case LEAD_SKIN -> leadSkin(p);
            case REACTOR_CORE -> reactorCore(p);
            case FUEL_ROD -> FuelRod.activate(p, tier);
            case STEADY_HANDS -> steady(p);
            case DECONTAMINATE -> decontaminate(p);
            case GLOWING_PATH -> path(p);
            case QUARANTINE -> Quarantine.activate(p, tier);
            case CARRIER -> carrier(p);
            default -> false;
        };
        if (done) MasteryService.markPowerUse(p, ModAbilities.RADIATION_ID);
        return done;
    }

    // ---- What they do
    /** One long roar. The more there was, the wider it is. */
    private static boolean heatVent(ServerPlayer p) {
        double had = Math.min(MOST, Core.in(p)), k = had / MOST;
        pose(p, ArmPose.RAD_OPEN, 22);
        Casts.start(new Hands(p) {
            final Set<UUID> struck = new HashSet<>();
            final Vents.Vent v = new Vents.Vent(p, had);
            @Override protected boolean tick() {
                if (age < 4 || age % 3 != 1) return age < 17;
                Vec3 way = p.getLookAngle(), from = p.getEyePosition();
                double cone = .86 - .42 * k, reach = 9;
                // Everyone it finds has it once, whichever moment of the roar found them.
                List<LivingEntity> hit = Vents.cone(p, from, way, reach, cone).stream().filter(t -> struck.add(t.getUUID())).toList();
                Vents.land(v, hit, 1.1 + .5 * k, 3, Vents.along(way, .7 + .5 * k, .32));
                show(p, Piece.RAD_CONE, palms(p), palms(p).add(way.scale(reach)), reach * Math.tan(Math.acos(cone)), p, 1);
                sound(p, from, SoundEvents.BLAZE_SHOOT, 1.2F, .45F + age * .01F);
                CameraShakePayload.sendAround(level, p.position(), 12, .4F, 5);
                return age < 17;
            }
            @Override protected void end() { v.close(); pose(p, ArmPose.RAD_SAG, 16); }
        });
        return true;
    }
    /** Eight seconds of being harder to hurt, and it's catching. */
    private static boolean leadSkin(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, LEAD_TICKS, 1, false, false));
        LEAD.put(p.getUUID(), Reserve.now(p) + LEAD_TICKS);
        pose(p, ArmPose.RAD_HOLD_IN, 12);
        show(p, Piece.RAD_SKIN, p.position(), p.position().add(0, 1, 0), LEAD_TICKS / 20.0, p);
        sound(p, p.position(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.2F, .7F);
        return true;
    }
    /** Up to thirty of it, for them and every friend near. */
    private static boolean reactorCore(ServerPlayer p) {
        int gone = Core.pinned(p) ? MOST : Core.pay(p, MOST);
        if (gone <= 0) return refuse(p, "radiation.heroesevolved.empty");
        PlayerEnergyService.restore(p, gone);
        for (LivingEntity t : Casts.friends(p, p.position(), 6, false)) if (t instanceof ServerPlayer friend) {
            PlayerEnergyService.restore(friend, gone);
            show(p, Piece.RAD_DRAW, p.position().add(0, 1.2, 0), friend.position().add(0, 1.1, 0), 1, friend, 2);
        }
        pose(p, ArmPose.RAD_OPEN, 16);
        show(p, Piece.RAD_RING, p.position(), p.position().add(0, 1, 0), 6, null);
        sound(p, p.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 1, 1.2F);
        return true;
    }
    /** Hands together, and it stops. */
    private static boolean steady(ServerPlayer p) {
        Core.steady(p, STEADY_TICKS);
        pose(p, ArmPose.RAD_STEADY, 24);
        show(p, Piece.RAD_GATHER, p.position().add(0, 1.2, 0), p.position(), 1.4, p);
        sound(p, p.position(), SoundEvents.BEACON_DEACTIVATE, .9F, 1.7F);
        return true;
    }
    /** Every dose, poison and flame comes off them, and goes into whoever asked. */
    private static boolean decontaminate(ServerPlayer p) {
        int all = 0;
        for (LivingEntity t : Casts.friends(p, p.position(), 8, true)) {
            int n = Pulses.cure(t);
            if (n == 0) continue;
            all += n;
            if (t != p) show(p, Piece.RAD_DRAW, t.getBoundingBox().getCenter(), p.position().add(0, 1.2, 0), 1, p, 0);
        }
        if (all > 0) RadiationService.addMass(p, Math.min(40, 6 * all));
        pose(p, ArmPose.RAD_GIVE_HERE, 16);
        show(p, Piece.RAD_DOME, p.position().add(0, 1, 0), p.position().add(0, 2, 0), 8, null, 1);
        sound(p, p.position(), SoundEvents.BEACON_DEACTIVATE, 1, 1.5F);
        return true;
    }
    private static boolean path(ServerPlayer p) {
        PATHS.put(p.getUUID(), Reserve.now(p) + PATH_TICKS);
        pose(p, ArmPose.RAD_LET_DOWN, 14);
        sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, 1, 1.6F);
        return true;
    }
    /** Whoever they point at, if they've got it. */
    private static LivingEntity pointed(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return RadiationSickness.sick(p, 24).stream().filter(t -> t.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > .9 && StyleHits.exposed(p, eye, t.getBoundingBox().getCenter()))
                .max(java.util.Comparator.comparingDouble(t -> t.getBoundingBox().getCenter().subtract(eye).normalize().dot(look))).orElse(null);
    }
    private static boolean carrier(ServerPlayer p) {
        LivingEntity t = pointed(p);
        if (t == null) return false;
        RadiationSickness.carry(t, CARRY_TICKS);
        pose(p, ArmPose.RAD_FINGER, 12);
        show(p, Piece.RAD_RAY, RadiationGeometry.hand(p, 1), t.getBoundingBox().getCenter(), .12, p, 2);
        show(p, Piece.RAD_CARRIER, t.position(), t.position().add(0, 1, 0), CARRY_TICKS / 20.0, t);
        sound(p, t.position(), SoundEvents.ZOMBIE_INFECT, .8F, 1.4F);
        return true;
    }

    // ---- Kiln
    /** Whatever they're wearing has gone soft: half as good, for five seconds. */
    static void soften(ServerPlayer p, LivingEntity t) {
        var armour = t.getAttribute(Attributes.ARMOR);
        if (SOFTENED.put(t, t.level().getGameTime() + SOFT_TICKS) == null) sound(p, t.position(), SoundEvents.LAVA_EXTINGUISH, .6F, 1.3F);
        if (armour != null) armour.addOrUpdateTransientModifier(new AttributeModifier(SOFT, -.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    static boolean soft(LivingEntity t) { return SOFTENED.containsKey(t); }
    private static void harden(LivingEntity t) { var armour = t.getAttribute(Attributes.ARMOR); if (armour != null) armour.removeModifier(SOFT); }

    // ---- Hot ground
    /** How long the ground they leave stays hot, and what it gives. */
    public static int zoneTicks(ServerPlayer p, int ticks) { return has(p, HALF_LIFE) ? ticks * 2 : ticks; }
    public static int zoneDepth(ServerPlayer p) { return p != null && has(p, HALF_LIFE) ? 2 : 1; }

    // ---- What happens round them
    /** Lead Skin: whoever hits them has got it now. */
    public static void onHurt(ServerPlayer p, net.minecraft.world.damagesource.DamageSource source) {
        if (LEAD.getOrDefault(p.getUUID(), -1000L) <= Reserve.now(p)) return;
        if (source.getDirectEntity() instanceof LivingEntity from && from == source.getEntity() && StyleHits.hostile(p, from)) RadiationSickness.give(from, p, 2);
    }
    /** Supercritical: over eighty, anybody they finish goes off as well, and it's ten back. */
    public static void onKill(ServerPlayer p, LivingEntity dead) {
        if (!has(p, SUPERCRITICAL) || Core.in(p) <= Core.OVER || !Core.counts(p, dead)) return;
        Vec3 at = dead.position();
        int depth = Math.max(2, RadiationSickness.depth(dead));
        Vents.Vent v = new Vents.Vent(p, 0);
        // A moment later, or a crowd of them goes off inside one another's deaths.
        after(p, 3, () -> Masses.blow(v, at.add(0, .5, 0), 3.5, .8, depth));
        if (!Core.pinned(p)) RadiationService.addMass(p, 10);
    }
    /** Each of theirs, every tick: the trail they leave, warm feet, and what they can hear. */
    static void tick(ServerPlayer p) {
        long now = Reserve.now(p);
        if (PATHS.getOrDefault(p.getUUID(), -1000L) > now && now % 8 == 0 && p.onGround()) RadiationService.contaminate(p, p.position(), 2, zoneTicks(p, 100), 14);
        double core = Core.in(p);
        if (core > Core.HOT) {
            if (now % 5 == 0) warm(p);
            if (now % 10 == 0 && RadiationMoves.level(p) >= 6) com.jayptucker.heroesevolved.sunborn.SunbornNodes.lightBlock(p.serverLevel(), p.position().add(0, 1, 0), 14, (int) Math.clamp(6 + (core - 40) * .15, 6, 15));
        }
        if (now % 20 == 3 && has(p, GEIGER)) {
            int sick = RadiationSickness.sick(p, GEIGER_REACH).size();
            for (int i = 0; i < Math.min(5, sick); i++) after(p, 1 + p.getRandom().nextInt(18), () -> p.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, .3F, 1.9F));
        }
    }
    /** Snow and ice go from under them. */
    private static void warm(ServerPlayer p) {
        BlockPos feet = p.blockPosition();
        for (BlockPos at : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 0, 1))) {
            var s = p.level().getBlockState(at);
            boolean snow = s.is(Blocks.SNOW) || s.is(Blocks.POWDER_SNOW), ice = s.is(Blocks.FROSTED_ICE);
            if (snow && WorldMutationPolicy.canEdit(p, p.serverLevel(), at.immutable())) p.level().removeBlock(at.immutable(), false);
            else if (ice) p.level().setBlock(at.immutable(), Blocks.WATER.defaultBlockState(), 3);
        }
    }

    static void tick(net.minecraft.server.MinecraftServer server) {
        FuelRod.tick(server);
        Quarantine.tick(server);
        SOFTENED.entrySet().removeIf(e -> { if (e.getKey().isAlive() && e.getKey().level().getGameTime() < e.getValue()) return false; harden(e.getKey()); return true; });
    }
    public static void forget(ServerPlayer p) { LEAD.remove(p.getUUID()); PATHS.remove(p.getUUID()); FuelRod.forget(p); Quarantine.forget(p); }
    public static void clear() { LEAD.clear(); PATHS.clear(); SOFTENED.keySet().forEach(RadiationSkills::harden); SOFTENED.clear(); FuelRod.clear(); Quarantine.clear(); }
}
