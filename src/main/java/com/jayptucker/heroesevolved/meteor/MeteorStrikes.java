package com.jayptucker.heroesevolved.meteor;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which Offense Supers have a version for a meteor, and how each one goes (December 2026, the user: "a fire user having
 * to use their ultimate on it to stop it"). With a meteor's body in your sights within {@link MeteorGeometry#STRIKE_REACH}
 * ({@link MeteorGeometry#STRIKE_ANGLE} of the look), the Super key plays its meteor version ({@link MeteorStrike}) instead
 * of taking a foe: the rock hangs still while it plays, and the blow takes {@link MeteorGeometry#STRIKE_SHARE} of a great
 * one (more at higher ranks), past every cap, or breaks a falling star.
 *
 * <p>Fourteen powers have one. Superspeed, Telepathy, Vibe and Regeneration don't (the user: they get everyone out
 * instead), nor do Empathic Mimicry and Power Amplification, whose answers are other people's powers.
 */
public final class MeteorStrikes {
    /** How the Super reaches the rock: the body goes up to it, something leaves the hand for it, or the power closes on it. */
    public enum Approach { RISE, LAUNCH, GRIP }

    /** What it looks like (its drawing in {@code MeteorStrikeArt}); its ordinal is on the wire. Append only. */
    public enum Look { FIRE_KICK, WIND_DRILL, BEAST_CLAW, BOLT, ICE_LANCE, WATER_LANCE, SOUND_RINGS, RAD_BEAM, MATTER_LANCE,
        FORCE_LANCE, ROCK_SPEAR, BOULDER, KINETIC_HANDS, CLOCK;
        public static Look of(int ordinal) { return values()[Math.floorMod(ordinal, values().length)]; }
        public Approach approach() { return MeteorStrikes.approach(this); }
    }

    /** One power's meteor version: its Super's mechanic, how it goes, the poses it winds up and strikes in, and its name. */
    public record Style(String mechanic, String power, Look look, ArmPose wind, ArmPose strike, String name) {
        public Approach approach() { return look.approach(); }
    }

    private static final Map<String, Style> BY_MECHANIC = new LinkedHashMap<>();
    private static void put(String mechanic, String power, Look look, ArmPose wind, ArmPose strike, String name) {
        BY_MECHANIC.put(mechanic, new Style(mechanic, power, look, wind, strike, name));
    }
    static {
        put("sunfall", "pyrokinesis", Look.FIRE_KICK, ArmPose.FIRE_RISE, ArmPose.FIRE_KICK, "Rising Sun: jet up over it, flip, and axe-kick it");
        put("tempest_drill", "flight", Look.WIND_DRILL, ArmPose.FLIGHT_LIFT, ArmPose.FLIGHT_UPPERCUT, "Stratosphere: drill up through it");
        put("shapeshifting_many_hands", "shapeshifting", Look.BEAST_CLAW, ArmPose.SHIFT_LUNGE, ArmPose.SHIFT_SWEEP, "Apex Predator: leap to it and tear it open");
        put("tesla_spire", "electrokinesis", Look.BOLT, ArmPose.ELECTRO_CALL, ArmPose.ELECTRO_LANCE, "Thunderhead: a bolt from your hand splits it");
        put("hailstorm", "cryokinesis", Look.ICE_LANCE, ArmPose.CRYO_STARS, ArmPose.CRYO_LANCE, "Glacier Fall: a lance of ice drives into it");
        put("hydro_tsunami", "hydrokinesis", Look.WATER_LANCE, ArmPose.WATER_RAISE, ArmPose.WATER_PUSH, "Riptide Barrel: a spear of water bursts it in steam");
        put("resonance_cascade", "sonic_resonance", Look.SOUND_RINGS, ArmPose.SONIC_GATHER, ArmPose.SONIC_SCREAM, "Final Movement: rings of sound shake it apart");
        put("ground_zero", "radiation", Look.RAD_BEAM, ArmPose.RAD_CUP, ArmPose.RAD_LAUNCH, "Point of No Return: a beam burns through it");
        put("forge_cannon", "matter_assembly", Look.MATTER_LANCE, ArmPose.MATTER_CALL, ArmPose.MATTER_FLICK, "Grand Design: a shell is built in the air and fired into it");
        put("shadow_strike", "invisibility", Look.FORCE_LANCE, ArmPose.FORCE_BUILD, ArmPose.FORCE_PUSH, "Crush Box: a lance of force splits it");
        put("phase_eruption", "phasing", Look.ROCK_SPEAR, ArmPose.EARTH_LIFT, ArmPose.EARTH_HEAVE, "Earth's Embrace: a spear of stone is hurled into it");
        put("fissure_maw", "quake", Look.BOULDER, ArmPose.QUAKE_UPHEAVAL, ArmPose.QUAKE_UPPERCUT, "Heartquake: the ground is torn up and thrown at it");
        put("implosion", "telekinesis", Look.KINETIC_HANDS, ArmPose.KINETIC_GATHER, ArmPose.KINETIC_CLENCH, "Wrecking Hand: two great hands crush it");
        put("hour_hand", "time_manipulation", Look.CLOCK, ArmPose.TIME_WIND, ArmPose.TIME_CRUSH, "Ten Past Ten: a thousand years pass for it in a moment");
    }

    private static final List<MeteorStrike> LIVE = new ArrayList<>();

    private MeteorStrikes() {}

    static Approach approach(Look look) {
        return switch (look) {
            case FIRE_KICK, WIND_DRILL, BEAST_CLAW -> Approach.RISE;
            case KINETIC_HANDS, CLOCK -> Approach.GRIP;
            default -> Approach.LAUNCH;
        };
    }

    /** Every Super with a meteor version, by its mechanic. */
    public static Map<String, Style> all() { return Collections.unmodifiableMap(BY_MECHANIC); }

    /** The meteor version of this Super, or null. */
    public static Style of(String mechanic) { return BY_MECHANIC.get(mechanic); }

    /** The meteor version of the Super {@code p}'s chosen class has, or null (no class, or not an Offense one with one). */
    public static Style versionFor(ServerPlayer p) {
        var own = PlayerAbilityService.getData(p).assignedPower();
        if (own.isEmpty() || !own.get().getValue().isUnlocked()) return null;
        var power = own.get().getKey();
        return SkillCatalog.chosenStyle(power.getPath(), SkillTreeService.build(p, power)).map(n -> of(n.mechanic())).orElse(null);
    }

    /** The meteor this Super would strike: one in {@code p}'s sights, if the Super has a version for it. */
    public static Meteor target(ServerPlayer p, String mechanic) {
        if (of(mechanic) == null) return null;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Meteor best = null;
        double bestAngle = MeteorGeometry.STRIKE_ANGLE;
        for (Meteor m : Meteors.all()) {
            if (m.level != p.level() || m.body == null || m.body.isRemoved() || m.strikes > 0) continue;
            Vec3 middle = m.body.getBoundingBox().getCenter(), to = middle.subtract(eye);
            double d = to.length();
            if (d > MeteorGeometry.STRIKE_REACH + MeteorGeometry.rock(m.great, m.mass()) || d < 1.0E-3) continue;
            // A big rock near at hand fills more of the view: the angle allowed grows with its size.
            double allowed = bestAngle + Math.atan2(MeteorGeometry.rock(m.great, m.mass()), d);
            double angle = Math.acos(Math.max(-1, Math.min(1, to.normalize().dot(look))));
            if (angle < allowed && com.jayptucker.heroesevolved.expansion.Signatures.clear(p.serverLevel(), eye, middle.subtract(to.normalize().scale(MeteorGeometry.rock(m.great, m.mass()))))) {
                best = m;
                bestAngle = angle;
            }
        }
        return best;
    }

    /** The meteor version of {@code mechanic} for {@code p}, on the meteor in their sights; null if there is none. */
    public static Ultimates.Run make(ServerPlayer p, int tier, String mechanic) {
        Style style = of(mechanic);
        Meteor m = target(p, mechanic);
        return style == null || m == null ? null : new MeteorStrike(p, tier, style, m);
    }

    static void began(MeteorStrike s) { LIVE.add(s); }
    static void ended(MeteorStrike s) { LIVE.remove(s); }

    /** The meteor is gone: every Super playing on it plays out with nothing left to strike. */
    static void forget(Meteor m) {
        for (MeteorStrike s : List.copyOf(LIVE)) if (s.meteor == m) s.lost();
    }
}
