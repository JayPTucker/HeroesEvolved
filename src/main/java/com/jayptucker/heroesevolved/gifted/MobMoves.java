package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.MobSeconds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything a gifted mob can do with its power, as real moves: a windup the player can read (a pose, a telegraph, a
 * sound), then what the power does, in that power's own colours. Two ordinary moves for every power and a signature for
 * Epic and Mythic mobs. Empathic Mimicry has none of its own: a mimic uses the moves of whatever power it copied.
 * <p>
 * Like a boss's own moves ({@code story/sylar/SylarMoves}), but for any {@link Mob} and either side: an evil gift's foes are
 * players, villagers, golems and pets; a good gift's (a village guardian's) are monsters and evil gifts.
 */
public final class MobMoves {
    /** How the caster holds itself while winding up: an illager raises its arms for it ({@code IllagerCastPoseMixin}). */
    public enum Pose { NONE, POINT, CAST, SLAM }

    public interface Action { void run(GiftedMob g, ServerLevel level, LivingEntity target, float power); }

    /**
     * One move. {@code telegraph} runs when the windup starts and {@code pulse} every four ticks of it; {@code execute}
     * when it ends. Ranges are in blocks from the caster to its target.
     */
    public record Move(String id, ResourceLocation power, int windup, int cooldown, double minRange, double maxRange,
                       boolean needsSight, boolean signature, Pose pose, Action telegraph, Action pulse, Action execute) {}

    private static final Action NOTHING = (g, l, t, p) -> { };
    /** The dive's landing ring and the skyburst's lane, shared with their drawings ({@code GIFT_LANDING_MARK}, {@code GIFT_LANE_MARK}). */
    public static final double DIVE_RADIUS = 3, LANE_HALF_WIDTH = 2;

    private static Move m(String id, ResourceLocation power, int windup, int cooldown, double min, double max, boolean sight,
                          Pose pose, Action telegraph, Action pulse, Action execute) {
        return new Move(id, power, windup, cooldown, min, max, sight, false, pose, telegraph, pulse, execute);
    }

    private static Move sig(String id, ResourceLocation power, int windup, int cooldown, double min, double max, boolean sight,
                            Pose pose, Action telegraph, Action pulse, Action execute) {
        return new Move(id, power, windup, cooldown, min, max, sight, true, pose, telegraph, pulse, execute);
    }

    private static final ResourceLocation TK = ModAbilities.TELEKINESIS_ID, ELECTRO = ModAbilities.ELECTROKINESIS_ID,
            CRYO = ModAbilities.CRYOKINESIS_ID, PYRO = ModAbilities.PYROKINESIS_ID, RAD = ModAbilities.RADIATION_ID,
            QUAKE = ModAbilities.QUAKE_ID, SPEED = ModAbilities.SUPERSPEED_ID, TIME = ModAbilities.TIME_MANIPULATION_ID,
            SONIC = ModAbilities.SONIC_RESONANCE_ID, FLIGHT = ModAbilities.FLIGHT_ID, MIND = ModAbilities.TELEPATHY_ID,
            FORCE = ModAbilities.INVISIBILITY_ID, DENSITY = ModAbilities.PHASING_ID,
            MATTER = ModAbilities.MATTER_ASSEMBLY_ID, REGEN = ModAbilities.REGENERATION_ID, HYDRO = ModAbilities.HYDROKINESIS_ID,
            VIBE = ModAbilities.VIBE_ID, SHIFT = ModAbilities.SHAPESHIFTING_ID, AMP = ModAbilities.AMPLIFICATION_ID;
    /** How long a stopped moment of Space-Time lasts. */
    private static final int STILL = 50;

    public static final List<Move> ALL = List.of(
            // ---- Telekinesis: an unseen hand that throws, holds and slams ----
            m("tk_throw", TK, 14, 120, 2, 16, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, .8F, .6F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.TK_GRIP, hand(g.mob), chest(t), .6),
                    (g, l, t, p) -> {
                        Vec3 away = flat(t.position().subtract(g.mob.position()));
                        hurt(g, t, 4 * p);
                        push(t, away.scale(1.1).add(0, .75, 0));
                        AbilityEffects.send(l, Kind.TK_LAUNCH, chest(t), chest(t).add(away.scale(4)), 1.2);
                        sound(l, t.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .8F, .7F);
                    }),
            m("tk_pin", TK, 10, 300, 2, 14, true, Pose.CAST,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.ILLUSIONER_CAST_SPELL, .8F, .5F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.TK_GRIP, hand(g.mob), chest(t), .9),
                    (g, l, t, p) -> { g.pin(t, 50); sound(l, t.position(), SoundEvents.CHAIN_PLACE, 1, .5F); }),
            sig("tk_storm", TK, 30, 420, 0, 10, false, Pose.CAST,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 1, .5F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.TK_WELL, g.mob.position(), g.mob.position().add(0, 1, 0), 3),
                    (g, l, t, p) -> {
                        // Everything near is lifted, held a breath, and slammed down.
                        List<LivingEntity> lifted = foes(g, g.mob.position(), 9);
                        for (LivingEntity e : lifted) {
                            push(e, new Vec3(0, 1.2, 0));
                            AbilityEffects.send(l, Kind.TK_GATHER, chest(e), chest(e).add(0, 3, 0), 1);
                        }
                        sound(l, g.mob.position(), SoundEvents.BREEZE_JUMP, 1, .5F);
                        g.later(16, () -> {
                            for (LivingEntity e : lifted) if (e.isAlive()) {
                                push(e, new Vec3(0, -2.2, 0));
                                g.later(4, () -> { if (e.isAlive()) { hurt(g, e, 8 * p); AbilityEffects.send(l, Kind.TK_IMPACT, e.position(), e.position(), 1.4); } });
                            }
                            sound(l, g.mob.position(), SoundEvents.ANVIL_LAND, .8F, .6F);
                        });
                    }),

            // ---- Electrokinesis: bolts that join bodies on one line, and what closes it on all of them (MobCircuit) ----
            m("chain_lightning", ELECTRO, 12, 110, 2, 18, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, g.mob.position(), ModSounds.ELECTRO_POWER_UP.get(), .8F, 1.4F),
                    (g, l, t, p) -> ElectroGeometry.show(l, Piece.ELECTRO_DRAW, hand(g.mob), hand(g.mob), 1, null),
                    (g, l, t, p) -> {
                        // The hand's bolt, then a hop to each body near: every one lands as it is seen to.
                        SetPiecePayload.sendSeeded(l, Piece.ELECTRO_BOLT, hand(g.mob), chest(t), 1.1F, null, 0, g.mob.getRandom().nextInt() << 1);
                        sound(l, g.mob.position(), ModSounds.ELECTRO_BOLT.get(), .8F, 1.1F);
                        List<LivingEntity> way = new ArrayList<>(List.of(t));
                        for (LivingEntity next : foes(g, t.position(), 5)) if (next != t && way.size() < 3) way.add(next);
                        for (int i = 0; i < way.size(); i++) {
                            LivingEntity from = i == 0 ? null : way.get(i - 1), to = way.get(i);
                            int hop = i, lands = ElectroGeometry.hopLands(i);
                            if (from != null) g.later(lands - ElectroGeometry.HOP_GAP, () -> ElectroGeometry.seeded(l, Piece.ELECTRO_HOP, chest(from), chest(to), 1, null, hop));
                            g.later(lands, () -> {
                                if (!to.isAlive() || !hurt(g, to, (hop == 0 ? 6 : 4) * p)) return;
                                to.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 2));
                                MobCircuit.link(g, to);
                            });
                        }
                    }),
            m("thunderstrike", ELECTRO, GiftGeometry.STRIKE_FILLS, 240, 4, 24, true, Pose.CAST,
                    (g, l, t, p) -> {
                        g.mark(t.position());
                        SetPiecePayload.send(l, Piece.GIFT_STRIKE_WARN, g.mark(), g.mark(), (float) GiftGeometry.STRIKE, null, g.wait(GiftGeometry.STRIKE_FILLS));
                        sound(l, t.position(), ModSounds.ELECTRO_POWER_UP.get(), 1, 1.1F);
                    },
                    NOTHING,
                    // It lands where you stood when the hand went up: step out of the mark. And the sky closes the line.
                    (g, l, t, p) -> MobCircuit.close(g, 3 * p, strike(g, l, g.mark(), 9 * p))),
            sig("storm_surge", ELECTRO, 26, 380, 0, GiftGeometry.DEAD_SHORT, true, Pose.CAST,
                    (g, l, t, p) -> {
                        // Dead Short: everyone near is on the line at once. Its palm meets the floor when the ring is full.
                        List<LivingEntity> near = new ArrayList<>(foes(g, g.mob.position(), GiftGeometry.DEAD_SHORT));
                        near.removeIf(e -> !g.mob.hasLineOfSight(e));
                        near.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(g.mob)));
                        for (LivingEntity e : near.subList(0, Math.min(MobCircuit.MOST, near.size()))) MobCircuit.link(g, e);
                        sound(l, g.mob.position(), ModSounds.ELECTRO_POWER_UP.get(), 1.1F, .8F);
                    },
                    (g, l, t, p) -> {
                        MobCircuit.within(g, GiftGeometry.DEAD_SHORT);
                        ElectroGeometry.show(l, Piece.ELECTRO_DRAW, hand(g.mob), hand(g.mob), 1.4, null);
                    },
                    (g, l, t, p) -> {
                        MobCircuit.within(g, GiftGeometry.DEAD_SHORT);
                        com.jayptucker.heroesevolved.story.companion.PeterMoves.gesture(g.mob, com.jayptucker.heroesevolved.ability.ArmPose.ELECTRO_SHORT, 16);
                        ElectroGeometry.show(l, Piece.ELECTRO_PULSE, g.mob.position(), g.mob.position(), 2.4, null);
                        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(l, g.mob.position(), 14, .6F, 8);
                        MobCircuit.close(g, 8 * p, java.util.Set.of());
                    }),

            // ---- Cryokinesis: lances, a cold snap, a whiteout ----
            m("ice_lance", CRYO, 10, 110, 3, 20, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.GLASS_HIT, .8F, .6F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.CRYO_CHILL, hand(g.mob), hand(g.mob).add(0, .5, 0), .6),
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.CRYO_BOLT, hand(g.mob), t.getEyePosition(), 1.2);
                        hurt(g, t, 6 * p);
                        com.jayptucker.heroesevolved.cryo.CryoService.freezeSolid(t, 30, null);
                        sound(l, t.position(), SoundEvents.GLASS_BREAK, .8F, 1.4F);
                    }),
            m("cold_snap", CRYO, 16, 220, 0, 6, false, Pose.SLAM,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.POWDER_SNOW_STEP, 1, .5F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.CRYO_CHILL, g.mob.position(), g.mob.position().add(0, 1, 0), 2),
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.CRYO_CHILL, g.mob.position(), g.mob.position().add(0, 1, 0), 6);
                        for (LivingEntity e : foes(g, g.mob.position(), 6)) {
                            hurt(g, e, 4 * p);
                            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                            e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze(), e.getTicksFrozen() + 80));
                        }
                    }),
            sig("blizzard", CRYO, 30, 380, 0, 9, false, Pose.CAST,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.POWDER_SNOW_STEP, 1.2F, .4F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.CRYO_CHILL, g.mob.position(), g.mob.position().add(0, 1, 0), 3),
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.CRYO_BLIZZARD, g.mob.position(), g.mob.position().add(0, 1, 0), 8);
                        for (LivingEntity e : foes(g, g.mob.position(), 9)) {
                            hurt(g, e, 5 * p);
                            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
                            e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 40, e.getTicksFrozen() + 160));
                            com.jayptucker.heroesevolved.cryo.CryoService.chill(e, 120);
                        }
                        sound(l, g.mob.position(), SoundEvents.GLASS_BREAK, 1, .5F);
                    }),

            // ---- Pyrokinesis: it lights somebody, breathes in, and a while later breathes out (MobEmber) ----
            m("fire_stream", PYRO, 14, 140, 1, 10, true, Pose.CAST,
                    (g, l, t, p) -> {
                        sound(l, g.mob.position(), SoundEvents.PLAYER_BREATH, 1, .6F);
                        Vec3 from = hand(g.mob);
                        // Somebody burning already: the air is going the other way.
                        if (t.isOnFire()) SetPiecePayload.send(l, Piece.PYRO_INHALE, from, chest(t), 1, g.mob);
                        else SetPiecePayload.send(l, Piece.PYRO_FORGE, from, from, .4F, g.mob);
                    },
                    NOTHING,
                    (g, l, t, p) -> {
                        Vec3 from = hand(g.mob), aim = t.getEyePosition().subtract(from).normalize();
                        boolean dark = false;
                        for (LivingEntity e : cone(g, from, aim, 10, .8)) if (e.isOnFire() && MobEmber.starve(g, e, 7 * p)) dark = true;
                        if (dark) return;
                        SetPiecePayload.send(l, Piece.PYRO_BREATH, from, from.add(aim.scale(10)), 1, g.mob);
                        g.later(4, () -> SetPiecePayload.send(l, Piece.PYRO_BREATH, hand(g.mob), hand(g.mob).add(aim.scale(10)), 1, g.mob));
                        for (LivingEntity e : cone(g, from, aim, 10, .85)) if (!MobEmber.open(g, e)) { hurt(g, e, 5 * p); e.igniteForSeconds(6); }
                        sound(l, from, SoundEvents.BLAZE_SHOOT, 1, .8F);
                    }),
            m("fire_bolt", PYRO, 10, 90, 3, 20, true, Pose.POINT,
                    (g, l, t, p) -> {
                        sound(l, g.mob.position(), SoundEvents.FIRECHARGE_USE, .7F, 1.2F);
                        SetPiecePayload.send(l, Piece.PYRO_FORGE, hand(g.mob), hand(g.mob), .5F, g.mob);
                    },
                    (g, l, t, p) -> SetPiecePayload.send(l, Piece.PYRO_FORGE, hand(g.mob), hand(g.mob), .8F, g.mob),
                    (g, l, t, p) -> {
                        SetPiecePayload.send(l, Piece.PYRO_SPEAR, hand(g.mob), chest(t), 1, null);
                        if (!MobEmber.open(g, t)) { hurt(g, t, 6 * p); t.igniteForSeconds(7); }
                        sound(l, t.position(), SoundEvents.BLAZE_SHOOT, .8F, 1.3F);
                    }),
            sig("firestorm", PYRO, 26, 360, 3, 20, true, Pose.CAST,
                    (g, l, t, p) -> { g.mark(t.position()); sound(l, t.position(), SoundEvents.BLAZE_AMBIENT, 1, .6F); },
                    (g, l, t, p) -> SetPiecePayload.send(l, Piece.PYRO_FIRESTORM_PRIME, g.mark(), g.mark(), 4.5F, null),
                    (g, l, t, p) -> {
                        // The lid comes down: it burns everybody in it, and then it breathes in.
                        Vec3 at = g.mark();
                        SetPiecePayload.sendSeeded(l, Piece.PYRO_FIRESTORM, at, at, 4.5F, null, 0, 1);
                        sound(l, at, SoundEvents.GENERIC_EXPLODE.value(), .8F, 1.2F);
                        for (LivingEntity e : foes(g, at, 4.5)) if (!MobEmber.open(g, e)) { hurt(g, e, 6 * p); e.igniteForSeconds(6); }
                        g.later(16, () -> {
                            if (g.staggered() || !g.mob.isAlive()) return;
                            SetPiecePayload.send(l, Piece.PYRO_LID, at, at.add(0, 1, 0), 4.5F, null);
                            for (LivingEntity e : foes(g, at, 6)) if (e.isOnFire()) MobEmber.starve(g, e, 7 * p);
                        });
                    }),

            // ---- Induced Radioactivity: heat, a gamma lance, and a meltdown pulse you must interrupt ----
            m("radiant_heat", RAD, 18, 200, 0, 10, true, Pose.CAST,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.BEACON_POWER_SELECT, .6F, .5F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.RADIATION_PULSE, g.mob.position(), g.mob.getEyePosition(), 1.5),
                    (g, l, t, p) -> {
                        Vec3 from = hand(g.mob), aim = t.getEyePosition().subtract(from).normalize();
                        AbilityEffects.send(l, Kind.RADIATION_CONE, from, from.add(aim.scale(10)), 1.4);
                        for (LivingEntity e : cone(g, from, aim, 10, .75)) {
                            hurt(g, e, 7 * p);
                            e.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 0));
                            e.igniteForSeconds(2);
                        }
                    }),
            m("gamma_lance", RAD, 14, 140, 3, 22, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.BEACON_POWER_SELECT, .6F, 1.4F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.RADIATION_PULSE, hand(g.mob), hand(g.mob).add(0, .3, 0), .5),
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.RADIATION_BEAM, hand(g.mob), t.getEyePosition(), 1.1);
                        hurt(g, t, 7 * p);
                        com.jayptucker.heroesevolved.radiation.RadiationService.irradiate(t, 120);
                    }),
            sig("meltdown_pulse", RAD, 50, 500, 0, 12, false, Pose.CAST,
                    (g, l, t, p) -> {
                        sound(l, g.mob.position(), SoundEvents.BEACON_ACTIVATE, 1, .5F);
                        for (ServerPlayer near : g.near(24))
                            near.displayClientMessage(Component.literal(g.gift.name() + " is going critical! Hit them, or get clear!")
                                    .withStyle(ChatFormatting.GOLD), true);
                    },
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.NUCLEAR_CHARGE, g.mob.position(), g.mob.getEyePosition(), 1.5);
                        sound(l, g.mob.position(), SoundEvents.BEACON_AMBIENT, 1.2F, .6F + g.castTicks / 50F);
                    },
                    (g, l, t, p) -> {
                        Vec3 at = g.mob.position();
                        AbilityEffects.send(l, Kind.NUCLEAR_SHOCKWAVE, at, at.add(0, 1, 0), 10);
                        for (LivingEntity e : foes(g, at, 10)) {
                            double d = e.position().distanceTo(at);
                            hurt(g, e, (float) (14 * p * (1 - d / 13)));
                            com.jayptucker.heroesevolved.radiation.RadiationService.irradiate(e, 200);
                            push(e, flat(e.position().subtract(at)).scale(1.2).add(0, .4, 0));
                        }
                        CameraShakePayload.sendAround(l, at, 40, 1.2F, 20);
                        sound(l, at, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, .6F);
                        // It burns itself too.
                        g.mob.hurt(g.mob.damageSources().magic(), 4);
                    }),

            // ---- Quake: a palm blast, a ground pound, a fault line ----
            m("ground_pound", QUAKE, 20, 220, 0, 7, false, Pose.SLAM,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.WARDEN_DIG, .8F, 1.2F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.QUAKE_CHANNEL, g.mob.position(), g.mob.position().add(0, .5, 0), 1),
                    (g, l, t, p) -> {
                        Vec3 at = g.mob.position();
                        AbilityEffects.send(l, Kind.QUAKE_IMPACT, at, at, 7);
                        for (LivingEntity e : foes(g, at, 7)) { hurt(g, e, 7 * p); push(e, flat(e.position().subtract(at)).scale(.6).add(0, .7, 0)); }
                        AbilityEffects.send(l, Kind.QUAKE_ERUPT, at, at.add(0, 1, 0), 2.5);
                        sound(l, at, SoundEvents.GENERIC_EXPLODE.value(), .8F, .6F);
                    }),
            m("shockwave", QUAKE, 10, 140, 3, 14, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.WARDEN_SONIC_CHARGE, .7F, 1.6F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.QUAKE_RESONATE, hand(g.mob), hand(g.mob), .4),
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.QUAKE_RINGS, hand(g.mob), chest(t), 1.4);
                        hurt(g, t, 6 * p);
                        push(t, flat(t.position().subtract(g.mob.position())).scale(1.6).add(0, .45, 0));
                        sound(l, g.mob.position(), SoundEvents.WARDEN_SONIC_BOOM, .6F, 1.6F);
                    }),
            sig("fault_line", QUAKE, 22, 360, 3, 16, true, Pose.SLAM,
                    (g, l, t, p) -> { g.mark(t.position()); sound(l, g.mob.position(), SoundEvents.WARDEN_DIG, 1, .6F); },
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.QUAKE_CHANNEL, g.mob.position(), g.mob.position().add(0, .5, 0), 1.5),
                    (g, l, t, p) -> {
                        Vec3 from = g.mob.position(), end = from.add(flat(g.mark().subtract(from)).scale(16));
                        AbilityEffects.send(l, Kind.QUAKE_FISSURE, from, end, 1.6);
                        for (LivingEntity e : line(g, from, end, 1.8)) { hurt(g, e, 9 * p); push(e, new Vec3(0, 1.1, 0)); }
                        CameraShakePayload.sendAround(l, from, 24, .8F, 12);
                        sound(l, from, SoundEvents.GENERIC_EXPLODE.value(), 1, .5F);
                    }),

            // ---- Superspeed: a blitz of blows, a thrown bolt, a whirlwind ----
            m("blitz", SPEED, 8, 150, 4, 20, true, Pose.NONE,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.6F),
                    NOTHING,
                    (g, l, t, p) -> {
                        Vec3 from = g.mob.position(), delta = t.position().subtract(from);
                        Vec3 end = com.jayptucker.heroesevolved.speed.SpeedService.swept(g.mob, delta.normalize().scale(Math.max(0, delta.length() - 1.5)));
                        if (end.distanceToSqr(t.position()) > 9) return;
                        g.mob.teleportTo(end.x, end.y, end.z);
                        AbilityEffects.send(l, Kind.SPEED_ZIP, from, end, 1.2);
                        g.flurry(t, 3, 2.5F * p);
                    }),
            m("lightning_throw", SPEED, 10, 140, 4, 20, true, Pose.POINT,
                    (g, l, t, p) -> { sound(l, g.mob.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.8F); AbilityEffects.send(l, Kind.SPEED_AURA, g.mob.position(), g.mob.getEyePosition(), 1); },
                    NOTHING,
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.SPEED_BOLT, hand(g.mob), chest(t), 1.2);
                        hurt(g, t, 6 * p);
                        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1));
                        sound(l, t.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, .5F, 2);
                    }),
            // The cyclone's spot is fixed where its target stood as it starts to spin, and ringed until it lands.
            sig("whirlwind", SPEED, Piece.GIFT_LANDING_MARK.ticks, 380, 0, 10, false, Pose.NONE,
                    (g, l, t, p) -> {
                        g.mark(t.position());
                        landingMark(l, g.mark(), GiftGeometry.WHIRLWIND, SPEED);
                        AbilityEffects.send(l, Kind.SPEED_VORTEX, g.mob.position(), g.mob.position().add(0, 1, 0), 2);
                    },
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.SPEED_VORTEX, g.mob.position(), g.mob.position().add(0, 1, 0), 3),
                    (g, l, t, p) -> {
                        Vec3 at = g.mark();
                        AbilityEffects.send(l, Kind.SPEED_CYCLONE, at, at.add(0, 1, 0), 5);
                        for (int i = 0; i < 3; i++) g.later(i * 4, () -> {
                            for (LivingEntity e : foes(g, at, GiftGeometry.WHIRLWIND)) {
                                push(e, at.subtract(e.position()).multiply(1, 0, 1).scale(.25).add(0, .25, 0));
                                hurt(g, e, 3 * p);
                            }
                        });
                        sound(l, at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1, .6F);
                    }),

            // ---- Space-Time: a touch from behind that takes your next second, slowed time, and a stopped moment that lands all at once ----
            m("time_fold", TIME, 10, 260, 3, 24, true, Pose.CAST,
                    (g, l, t, p) -> sound(l, g.mob.position(), ModSounds.SYLAR_WATCH.get(), 1, 1.4F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.TEMPORAL_FIELD, g.mob.position(), g.mob.getEyePosition(), 1.2),
                    (g, l, t, p) -> {
                        Vec3 behind = t.position().subtract(flat(t.getLookAngle()).scale(1.8));
                        if (!free(g.mob, behind)) return;
                        fold(g, l, t, behind);
                        touch(g, l, t);
                        int taken = MobSeconds.take(g.mob, t, MobSeconds.TOUCH);
                        if (taken > 0) g.hold(t, taken);
                        else t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                        hurt(g, t, 5 * p);
                    }),
            m("slow_time", TIME, 12, 280, 2, 16, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, t.position(), ModSounds.SYLAR_WATCH.get(), 1, .6F),
                    NOTHING,
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.TIME_SLOW_PULSE, t.position(), t.position().add(0, 1, 0), 3);
                        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3));
                        t.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 80, 2));
                    }),
            sig("still_moment", TIME, 24, 420, 2, 18, true, Pose.CAST,
                    (g, l, t, p) -> sound(l, t.position(), ModSounds.SYLAR_WATCH.get(), 1.2F, .4F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.TEMPORAL_FIELD, t.position(), t.getEyePosition(), 1.4),
                    (g, l, t, p) -> {
                        // Stopped for two and a half seconds while it walks round you: neither touch has happened yet, and then both have.
                        // Your time isn't there to be stopped if the power is yours, but the touches land all the same.
                        MobSeconds.spend(g.mob);
                        if (MobSeconds.could(t)) {
                            g.hold(t, STILL);
                            MobSeconds.show(g.mob, t, STILL);
                            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STILL, 9, false, false, true));
                        }
                        AbilityEffects.send(l, Kind.TIME_STOP_PULSE, t.position(), t.position().add(0, 1, 0), 3);
                        for (int i = 0; i < 2; i++) g.later(12 + 14 * i, () -> {
                            if (!t.isAlive()) return;
                            Vec3 side = t.position().add(g.mob.position().subtract(t.position()).multiply(1, 0, 1).normalize().scale(-1.6));
                            if (free(g.mob, side)) fold(g, l, t, side);
                            touch(g, l, t);
                        });
                        g.later(STILL - 6, () -> {
                            if (!t.isAlive()) return;
                            SetPiecePayload.send(l, Piece.TIME_RELEASE, t.position(), t.getEyePosition(), 2, t);
                            sound(l, t.position(), ModSounds.TIME_BLINK.get(), 1.2F, 1.3F);
                            for (int i = 0; i < 2; i++) { t.invulnerableTime = 0; hurt(g, t, 5 * p); }
                        });
                    }),

            // ---- Sonic Resonance: a scream, a burst, a crescendo ----
            m("scream", SONIC, 10, 170, 2, 14, true, Pose.NONE,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.WARDEN_SONIC_CHARGE, .6F, 1.4F),
                    NOTHING,
                    (g, l, t, p) -> {
                        Vec3 from = g.mob.getEyePosition(), aim = t.getEyePosition().subtract(from).normalize();
                        AbilityEffects.send(l, Kind.SONIC_WAVE, from, from.add(aim.scale(14)), 1.2);
                        for (LivingEntity e : cone(g, from, aim, 14, .9)) { hurt(g, e, 6 * p); push(e, aim.add(0, .2, 0)); }
                        sound(l, from, ModSounds.SONIC_CRY.get(), 1, .8F);
                    }),
            m("sonic_burst", SONIC, 12, 160, 0, 6, false, Pose.NONE,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.WARDEN_SONIC_CHARGE, .5F, 1.8F),
                    NOTHING,
                    (g, l, t, p) -> {
                        Vec3 at = g.mob.position();
                        AbilityEffects.send(l, Kind.SONIC_BURST, at, at.add(0, 1, 0), 5);
                        for (LivingEntity e : foes(g, at, 5)) {
                            hurt(g, e, 5 * p);
                            push(e, flat(e.position().subtract(at)).scale(1.2).add(0, .3, 0));
                            e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60, 0));
                        }
                        sound(l, at, ModSounds.SONIC_CRY.get(), 1, 1.2F);
                    }),
            sig("crescendo", SONIC, 36, 400, 2, 18, true, Pose.NONE,
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.SONIC_CRESCENDO_CHARGE, g.mob.position(), g.mob.getEyePosition(), 1),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.SONIC_CRESCENDO_CHARGE, g.mob.position(), g.mob.getEyePosition(), .6),
                    (g, l, t, p) -> {
                        Vec3 from = g.mob.getEyePosition(), aim = t.getEyePosition().subtract(from).normalize();
                        AbilityEffects.send(l, Kind.SONIC_CRESCENDO, from, from.add(aim.scale(18)), 1.6);
                        for (LivingEntity e : cone(g, from, aim, 18, .82)) {
                            hurt(g, e, 11 * p);
                            push(e, aim.scale(1.8).add(0, .3, 0));
                            e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0));
                        }
                        sound(l, from, ModSounds.SONIC_CRY.get(), 1.5F, .6F);
                    }),

            // ---- Flight: a dive, a gale, a skyburst ----
            // The spot is fixed as it rises and drawn at once (a ring that fills as it comes down), so moving beats it.
            m("dive", FLIGHT, Piece.GIFT_LANDING_MARK.ticks, 260, 4, 20, true, Pose.CAST,
                    (g, l, t, p) -> {
                        g.mark(t.position());
                        SetPiecePayload.sendSeeded(l, Piece.GIFT_LANDING_MARK, g.mark(), g.mark(), (float) DIVE_RADIUS, null, 0,
                                com.jayptucker.heroesevolved.mimicry.MimicColors.index(FLIGHT.getPath()));
                        push(g.mob, new Vec3(0, 1.1, 0));
                        AbilityEffects.send(l, Kind.FLIGHT_BURST, g.mob.position(), g.mob.position().add(0, 1, 0), 1.6);
                        sound(l, g.mob.position(), SoundEvents.BREEZE_JUMP, 1, .6F);
                    },
                    (g, l, t, p) -> g.mob.setDeltaMovement(g.mob.getDeltaMovement().multiply(.6, .3, .6)),
                    (g, l, t, p) -> {
                        Vec3 spot = g.mark();
                        Vec3 aim = free(g.mob, spot) ? spot : spot.add(flat(g.mob.position().subtract(spot)).scale(1.2));
                        Vec3 from = g.mob.position();
                        // It flies down there, swept: a wall or a roof stops it (a flyer has no way through them).
                        Vec3 at = com.jayptucker.heroesevolved.speed.SpeedService.swept(g.mob, aim.subtract(from));
                        g.mob.teleportTo(at.x, at.y, at.z);
                        AbilityEffects.send(l, Kind.SPEED_ZIP, from, at, 1.4);
                        AbilityEffects.send(l, Kind.QUAKE_IMPACT, at, at, 3);
                        if (at.distanceToSqr(aim) > 2.25) return; // stopped short: it never reached the ring
                        for (LivingEntity e : foes(g, spot, DIVE_RADIUS)) { hurt(g, e, 7 * p); push(e, flat(e.position().subtract(at)).scale(.7).add(0, .5, 0)); }
                        sound(l, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, .8F);
                    }),
            m("gale", FLIGHT, 10, 150, 0, 10, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.BREEZE_INHALE, 1, .8F),
                    NOTHING,
                    (g, l, t, p) -> {
                        Vec3 from = g.mob.getEyePosition(), aim = t.getEyePosition().subtract(from).normalize();
                        AbilityEffects.send(l, Kind.FLIGHT_PRESSURE_WAVE, from, from.add(aim.scale(10)), 1.2);
                        for (LivingEntity e : cone(g, from, aim, 10, .7)) { push(e, aim.scale(1.8).add(0, .5, 0)); hurt(g, e, 3 * p); }
                        sound(l, from, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1, .9F);
                    }),
            // The lane is fixed when it starts to charge and drawn on the ground at once: step out of it.
            sig("skyburst", FLIGHT, Piece.GIFT_LANE_MARK.ticks, 380, 4, 20, true, Pose.NONE,
                    (g, l, t, p) -> {
                        Vec3 from = g.mob.position(), dir = flat(t.position().subtract(from));
                        g.mark(from.add(dir.scale(Math.min(g.mob.distanceTo(t) + 4, 22))));
                        SetPiecePayload.sendSeeded(l, Piece.GIFT_LANE_MARK, from, g.mark(), (float) LANE_HALF_WIDTH, null, 0,
                                com.jayptucker.heroesevolved.mimicry.MimicColors.index(FLIGHT.getPath()));
                        AbilityEffects.send(l, Kind.FLIGHT_CHARGE, from, from.add(0, 1, 0), 1.4);
                        push(g.mob, new Vec3(0, .6, 0));
                    },
                    (g, l, t, p) -> { AbilityEffects.send(l, Kind.FLIGHT_CHARGE, g.mob.position(), g.mob.position().add(0, 1, 0), 1); g.mob.setDeltaMovement(g.mob.getDeltaMovement().multiply(.5, .2, .5)); },
                    (g, l, t, p) -> {
                        Vec3 from = g.mob.position(), lane = g.mark().subtract(from);
                        Vec3 dir = lane.normalize();
                        Vec3 end = com.jayptucker.heroesevolved.speed.SpeedService.swept(g.mob, lane);
                        g.mob.teleportTo(end.x, end.y, end.z);
                        AbilityEffects.send(l, Kind.FLIGHT_SKYBURST, from, end, 1.4);
                        for (LivingEntity e : line(g, from, end, LANE_HALF_WIDTH)) { hurt(g, e, 9 * p); push(e, dir.scale(1.4).add(0, .4, 0)); }
                        sound(l, end, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.4F, .5F);
                    }),

            // ---- Telepathy: a turned crowd, a spike, a crushing mind ----
            m("dominate", MIND, 14, 320, 2, 20, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, t.position(), SoundEvents.WARDEN_NEARBY_CLOSER, .7F, 1.2F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.PSYCHIC_TETHER, g.mob.getEyePosition(), t.getEyePosition(), .5),
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.MIND_PULSE, t.position(), t.getEyePosition(), 1.5);
                        if (g.evil()) {
                            // Every monster near turns on you.
                            t.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
                            t.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60, 0));
                            int turned = 0;
                            for (Mob mob : l.getEntitiesOfClass(Mob.class, t.getBoundingBox().inflate(16), m -> m instanceof Enemy && m != g.mob)) {
                                if (++turned > 8) break;
                                mob.setTarget(t);
                            }
                        } else if (t instanceof Mob monster) {
                            // A guardian turns the monster on its own kind.
                            LivingEntity other = l.getEntitiesOfClass(Mob.class, t.getBoundingBox().inflate(12), m -> m != t && m instanceof Enemy)
                                    .stream().min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(t))).orElse(null);
                            monster.setTarget(other);
                            if (other instanceof Mob o) o.setTarget(monster);
                        }
                    }),
            m("mind_spike", MIND, 12, 150, 2, 20, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, .8F, 1.4F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.PSYCHIC_TETHER, g.mob.getEyePosition(), t.getEyePosition(), .4),
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.MIND_PULSE, t.position(), t.getEyePosition(), 1);
                        magic(g, t, 5 * p);
                        t.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 80, 0));
                        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
                    }),
            sig("mind_crush", MIND, 30, 400, 2, 20, true, Pose.CAST,
                    (g, l, t, p) -> sound(l, t.position(), SoundEvents.ELDER_GUARDIAN_CURSE, .6F, 1.2F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.PSYCHIC_TETHER, g.mob.getEyePosition(), t.getEyePosition(), .7),
                    (g, l, t, p) -> {
                        t.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
                        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                        for (int i = 0; i < 3; i++) g.later(i * 10, () -> {
                            if (!t.isAlive()) return;
                            AbilityEffects.send(l, Kind.MIND_PULSE, t.position(), t.getEyePosition(), 1.6);
                            magic(g, t, 4 * p);
                        });
                    }),

            // ---- Invisibility (force fields): a vanishing ambush, a push, a bubble ----
            m("vanish", FORCE, 40, 320, 2, 20, false, Pose.NONE,
                    (g, l, t, p) -> {
                        g.mob.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 42, 0, false, false));
                        AbilityEffects.send(l, Kind.OPTIC_FADE, g.mob.position(), g.mob.getEyePosition(), 1.2);
                        sound(l, g.mob.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1, .6F);
                    },
                    NOTHING,
                    (g, l, t, p) -> {
                        // Unseen, it walked round behind you: only by a way with nothing in it, as it has no teleport.
                        Vec3 behind = t.position().subtract(flat(t.getLookAngle()).scale(1.6));
                        if (clearTo(g.mob, behind)) g.mob.teleportTo(behind.x, behind.y, behind.z);
                        g.mob.removeEffect(MobEffects.INVISIBILITY);
                        AbilityEffects.send(l, Kind.OPTIC_REFORM, g.mob.position(), g.mob.getEyePosition(), 1);
                        if (g.mob.distanceToSqr(t) > 9) return;
                        hurt(g, t, 8 * p);
                        sound(l, t.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1, .7F);
                    }),
            m("force_push", FORCE, 10, 150, 0, 8, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, .6F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.OPTIC_RIPPLE, hand(g.mob), hand(g.mob).add(0, .2, 0), .6),
                    (g, l, t, p) -> {
                        Vec3 from = hand(g.mob), aim = chest(t).subtract(from).normalize();
                        AbilityEffects.send(l, Kind.PSYCHIC_PUSH, from, from.add(aim.scale(8)), 1.2);
                        for (LivingEntity e : cone(g, from, aim, 8, .65)) { hurt(g, e, 4 * p); push(e, aim.scale(1.7).add(0, .35, 0)); }
                        sound(l, from, SoundEvents.AMETHYST_BLOCK_BREAK, 1, .5F);
                    }),
            sig("force_bubble", FORCE, 20, 400, 2, 14, true, Pose.CAST,
                    (g, l, t, p) -> sound(l, t.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .6F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.PSYCHIC_BIND, chest(t), chest(t), .8),
                    (g, l, t, p) -> {
                        // Shut in a bubble for three seconds, then crushed.
                        g.hold(t, 60);
                        for (int i = 0; i < 6; i++) g.later(i * 10, () -> { if (t.isAlive()) AbilityEffects.send(l, Kind.PSYCHIC_BIND, chest(t), chest(t), 1.2); });
                        g.later(60, () -> {
                            if (!t.isAlive()) return;
                            AbilityEffects.send(l, Kind.PSYCHIC_IMPACT, chest(t), chest(t).add(0, .5, 0), 1.6);
                            hurt(g, t, 7 * p);
                            sound(l, t.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2F, .6F);
                        });
                    }),

            // ---- Geokinesis (earthbending): a stone torn up and thrown, the ground closing on the legs, a pillar from below ----
            m("rock_throw", DENSITY, 10, 150, 2, 14, true, Pose.POINT,
                    (g, l, t, p) -> {
                        // The tell: a stone tears up out of the ground in front of it and hangs there.
                        Vec3 at = g.mob.position().add(flat(t.position().subtract(g.mob.position())).scale(1.1));
                        com.jayptucker.heroesevolved.phasing.EarthGeometry.show(l, Piece.EARTH_LIFT, at, at.add(0, 1, 0), 1, null, null);
                        sound(l, at, SoundEvents.DEEPSLATE_BREAK, .9F, .7F);
                    },
                    NOTHING,
                    (g, l, t, p) -> {
                        Vec3 from = g.mob.position().add(flat(t.position().subtract(g.mob.position())).scale(1.1)).add(0, 1.2, 0);
                        com.jayptucker.heroesevolved.phasing.EarthGeometry.show(l, Piece.EARTH_THROW, from, from.add(chest(t).subtract(from).normalize()), 1, g.mob, null);
                        if (hurt(g, t, 7 * p)) push(t, flat(t.position().subtract(g.mob.position())).scale(.8).add(0, .35, 0));
                        sound(l, t.position(), SoundEvents.STONE_BREAK, 1.2F, .6F);
                    }),
            m("embed", DENSITY, 16, 320, 0, 8, true, Pose.SLAM,
                    (g, l, t, p) -> sound(l, t.position(), SoundEvents.DEEPSLATE_BREAK, .8F, .5F),
                    // The ground cracks round its feet: the tell.
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.DENSITY_RIPPLE, t.position().add(0, .05, 0), t.position().add(0, 1, 0), 1.2),
                    (g, l, t, p) -> {
                        com.jayptucker.heroesevolved.phasing.DensityService.embed(t, g.mob, 50, false, .4);
                        com.jayptucker.heroesevolved.phasing.EarthGeometry.show(l, Piece.EARTH_SHACKLE, t.position(), g.mob.position(), t.getBbWidth(), t, null);
                    }),
            sig("pillar_ambush", DENSITY, 20, 380, 2, 18, false, Pose.SLAM,
                    // The ground cracks in a ring under its target, fixed where it stood, while a jade arc fills: get off it.
                    (g, l, t, p) -> {
                        g.mark(t.position());
                        com.jayptucker.heroesevolved.phasing.EarthGeometry.show(l, Piece.EARTH_MOUNTAIN_MARK, g.mark(), g.mark().add(0, 1, 0), (float) GiftGeometry.PILLAR, null, null);
                        sound(l, g.mark(), SoundEvents.WARDEN_DIG, .9F, .8F);
                    },
                    NOTHING,
                    (g, l, t, p) -> {
                        Vec3 at = g.mark();
                        com.jayptucker.heroesevolved.phasing.EarthGeometry.show(l, Piece.EARTH_PILLAR, at, at.add(0, 3, 0), 3, null, null);
                        for (LivingEntity hit : l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(GiftGeometry.PILLAR, 2, GiftGeometry.PILLAR),
                                e -> e != g.mob && e.isAlive() && e.position().distanceToSqr(at) < GiftGeometry.PILLAR * GiftGeometry.PILLAR)) {
                            if (hit == t || hit instanceof ServerPlayer) {
                                hurt(g, hit, 9 * p);
                                push(hit, new Vec3(0, 1.2, 0));
                            }
                        }
                        sound(l, at, SoundEvents.DEEPSLATE_BREAK, 1.2F, .7F);
                        CameraShakePayload.sendAround(l, at, 14, .3F, 6);
                    }),

            // ---- Matter Assembly: a crossfire, a shield, a storm of shards ----
            m("assembled_crossfire", MATTER, 30, 220, 3, 18, true, Pose.CAST,
                    (g, l, t, p) -> { g.mark(t.position()); sound(l, g.mob.position(), SoundEvents.DEEPSLATE_PLACE, 1, .7F); },
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.MATTER_WEAVE, hand(g.mob), g.mark().add(0, 1, 0), 1.1),
                    (g, l, t, p) -> {
                        // The marked spot is fixed at the start: moving, or cover, beats the fan.
                        Vec3 at = g.mark().add(0, 1, 0);
                        for (int i = -1; i <= 1; i++) {
                            Vec3 end = at.add(flat(at.subtract(g.mob.position())).cross(new Vec3(0, 1, 0)).scale(i * 1.3));
                            AbilityEffects.send(l, Kind.MATTER_SHARD, hand(g.mob), end, 1.4);
                        }
                        for (LivingEntity e : foes(g, g.mark(), 2.7)) if (g.mob.hasLineOfSight(e)) {
                            hurt(g, e, 7 * p);
                            push(e, flat(e.position().subtract(g.mob.position())).scale(.5).add(0, .15, 0));
                        }
                        AbilityEffects.send(l, Kind.MATTER_COLLAPSE, at, at, 2);
                        sound(l, at, SoundEvents.DEEPSLATE_BREAK, 1, .8F);
                    }),
            m("matter_shield", MATTER, 8, 300, 0, 24, false, Pose.CAST,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.DEEPSLATE_PLACE, 1, 1.2F),
                    NOTHING,
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.MATTER_SHIELD, g.mob.position(), chest(g.mob), 1.5);
                        g.mob.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1));
                        g.mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 0));
                    }),
            sig("shard_storm", MATTER, 26, 380, 3, 20, true, Pose.CAST,
                    (g, l, t, p) -> { g.mark(t.position()); sound(l, t.position(), SoundEvents.DEEPSLATE_PLACE, 1.2F, .5F); },
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.MATTER_WEAVE, g.mark().add(0, 8, 0), g.mark().add(0, .5, 0), 1.4),
                    (g, l, t, p) -> {
                        Vec3 center = g.mark();
                        for (int i = 0; i < 6; i++) {
                            double a = i * 2.4, r = i == 0 ? 0 : 1.6 + (i % 2) * .8;
                            Vec3 at = center.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                            g.later(i * 3, () -> {
                                AbilityEffects.send(l, Kind.MATTER_SHARD, at.add(0, 12, 0), at, 1.6);
                                for (LivingEntity e : foes(g, at, 1.8)) hurt(g, e, 4 * p);
                                sound(l, at, SoundEvents.DEEPSLATE_BREAK, .7F, 1.1F);
                            });
                        }
                        g.later(20, () -> AbilityEffects.send(l, Kind.MATTER_COLLAPSE, center, center, 3));
                    }),

            // ---- Regeneration: a reckless lunge, blood that mends, a severing ----
            m("reckless_lunge", REGEN, 8, 120, 2, 10, true, Pose.NONE,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1, .6F),
                    NOTHING,
                    (g, l, t, p) -> {
                        push(g.mob, flat(t.position().subtract(g.mob.position())).scale(1.3).add(0, .35, 0));
                        g.later(5, () -> {
                            if (!t.isAlive() || g.mob.distanceToSqr(t) > 9) return;
                            AbilityEffects.send(l, Kind.REGEN_RECKLESS, chest(g.mob), chest(t), 1.2);
                            hurt(g, t, 7 * p);
                            // It doesn't care what the blow costs it.
                            g.mob.hurt(g.mob.damageSources().magic(), 2);
                        });
                    }),
            m("blood_mend", REGEN, 16, 260, 0, 24, false, Pose.CAST,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.WARDEN_HEARTBEAT, 1, .9F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.REGEN_MEND, g.mob.position(), g.mob.getEyePosition(), .6),
                    (g, l, t, p) -> {
                        g.mob.heal(g.mob.getMaxHealth() * .25F);
                        AbilityEffects.send(l, Kind.REGEN_MEND, g.mob.position(), g.mob.getEyePosition(), 1.4);
                        for (LivingEntity e : allies(g, g.mob.position(), 6)) {
                            e.heal(6);
                            AbilityEffects.send(l, Kind.BLOOD_THREAD, chest(g.mob), chest(e), .8);
                        }
                    }),
            sig("sever", REGEN, 18, 360, 2, 14, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.WARDEN_HEARTBEAT, 1.2F, .6F),
                    (g, l, t, p) -> AbilityEffects.send(l, Kind.BLOOD_THREAD, hand(g.mob), chest(t), .6),
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.REGEN_SEVER, hand(g.mob), chest(t), 1.4);
                        hurt(g, t, 10 * p);
                        t.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
                        g.mob.heal(6);
                    }),

            // ---- Hydrokinesis: a whip that leaves its water lying at them, to come home through them (MobTide), a drenching, a geyser ----
            m("water_whip", HYDRO, 10, 120, 3, 14, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.PLAYER_SPLASH, .6F, 1.4F),
                    NOTHING,
                    (g, l, t, p) -> {
                        SetPiecePayload.send(l, Piece.HYDRO_CRACK, hand(g.mob), chest(t), 1, g.mob);
                        hurt(g, t, 5 * p);
                        com.jayptucker.heroesevolved.hydro.HydroService.soak(t, 200);
                        push(t, flat(t.position().subtract(g.mob.position())).scale(.35).add(0, .2, 0));
                        MobTide.leave(g, t.position(), 4 * p);
                        sound(l, t.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, 1);
                    }),
            m("drench", HYDRO, Piece.GIFT_LANDING_MARK.ticks, 160, 2, 16, true, Pose.CAST,
                    (g, l, t, p) -> {
                        g.mark(t.position());
                        landingMark(l, g.mark(), GiftGeometry.DRENCH, HYDRO);
                        sound(l, g.mob.position(), SoundEvents.GENERIC_SPLASH, 1, .7F);
                    },
                    NOTHING,
                    (g, l, t, p) -> {
                        Vec3 at = g.mark();
                        SetPiecePayload.send(l, Piece.HYDRO_SPLASH, at, at.add(0, 1, 0), 2.2F, null);
                        for (LivingEntity e : foes(g, at, GiftGeometry.DRENCH)) {
                            hurt(g, e, 4 * p);
                            com.jayptucker.heroesevolved.hydro.HydroService.soak(e, 300);
                            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                        }
                        sound(l, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.2F, .8F);
                    }),
            sig("geyser", HYDRO, 24, 360, 3, 20, true, Pose.SLAM,
                    (g, l, t, p) -> {
                        g.mark(t.position());
                        SetPiecePayload.send(l, Piece.HYDRO_GEYSER_MARK, g.mark(), g.mark(), 2.5F, null);
                        sound(l, t.position(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 1.2F, .7F);
                    },
                    (g, l, t, p) -> { if (g.castTicks % 12 == 0) SetPiecePayload.send(l, Piece.HYDRO_GEYSER_MARK, g.mark(), g.mark(), 2.5F, null); },
                    (g, l, t, p) -> {
                        Vec3 at = g.mark();
                        SetPiecePayload.send(l, Piece.HYDRO_GEYSER, at, at, 2.5F, null);
                        for (LivingEntity e : foes(g, at, 2.5)) {
                            push(e, new Vec3(0, 1.5, 0));
                            hurt(g, e, 8 * p);
                            com.jayptucker.heroesevolved.hydro.HydroService.soak(e, 300);
                        }
                        sound(l, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.5F, .6F);
                    }),

            // ---- Power Amplification: a red bolt, supercharging its own side, and a burst that overcharges one of them ----
            m("red_bolt", AMP, 10, 100, 2, 12, true, Pose.POINT,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.BEACON_AMBIENT, .8F, 1.8F),
                    NOTHING,
                    (g, l, t, p) -> {
                        SetPiecePayload.send(l, Piece.AMP_BOLT, hand(g.mob), chest(t), 1.2F, null);
                        hurt(g, t, 5 * p);
                        com.jayptucker.heroesevolved.amplify.AmpService.stun(t, 20);
                        sound(l, t.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, .7F, 1.8F);
                    }),
            m("supercharge_side", AMP, 16, 300, 0, 16, false, Pose.CAST,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.BEACON_ACTIVATE, .8F, 1.6F),
                    NOTHING,
                    (g, l, t, p) -> {
                        // Every gifted mob on its side within ten blocks fights supercharged; alone, it zaps its target.
                        int surged = 0;
                        for (LivingEntity ally : side(g, 10)) {
                            com.jayptucker.heroesevolved.amplify.AmpHooks.supercharge(ally, false);
                            SetPiecePayload.send(l, Piece.AMP_ZAP, hand(g.mob), chest(ally), 1, g.mob);
                            surged++;
                        }
                        if (surged == 0) {
                            SetPiecePayload.send(l, Piece.AMP_BOLT, hand(g.mob), chest(t), 1, null);
                            hurt(g, t, 4 * p);
                        }
                    }),
            sig("red_storm", AMP, 30, 420, 0, 10, false, Pose.SLAM,
                    (g, l, t, p) -> {
                        SetPiecePayload.send(l, Piece.AMP_GATHER, g.mob.position(), g.mob.position().add(0, 3, 0), 10, g.mob);
                        sound(l, g.mob.position(), SoundEvents.BEACON_POWER_SELECT, 1.2F, .7F);
                    },
                    NOTHING,
                    (g, l, t, p) -> {
                        // Red lightning bursts from it; the nearest of its side is overcharged, and may go wild.
                        for (LivingEntity e : foes(g, g.mob.position(), 6)) {
                            hurt(g, e, 7 * p);
                            com.jayptucker.heroesevolved.amplify.AmpService.stun(e, 40);
                        }
                        side(g, 10).stream().findFirst().ifPresent(ally -> com.jayptucker.heroesevolved.amplify.AmpHooks.supercharge(ally, true));
                        SetPiecePayload.send(l, Piece.AMP_BURST, g.mob.position(), g.mob.position().add(0, 1, 0), 6, g.mob);
                        sound(l, g.mob.position(), SoundEvents.LIGHTNING_BOLT_THUNDER, 1, 1.5F);
                    }),

            // ---- Vibe: a ring that tunes you, a door behind you, and the floor gone from under you (MobVibe) ----
            m("vibe_blast", VIBE, 10, 120, 2, 18, true, Pose.POINT,
                    (g, l, t, p) -> {
                        SetPiecePayload.send(l, Piece.VIBE_GATHER, hand(g.mob), chest(t), g.castWindup, g.mob);
                        sound(l, g.mob.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.6F);
                    },
                    NOTHING,
                    (g, l, t, p) -> MobVibe.blast(g, t, 6 * p)),
            m("breach_step", VIBE, 12, 220, 4, 20, true, Pose.NONE,
                    (g, l, t, p) -> {
                        // Both doors are there to see before it is through: the far one opens behind you, and stays where it opened.
                        Vec3 behind = t.position().subtract(flat(t.getLookAngle()).scale(1.6));
                        g.mark(free(g.mob, behind) ? behind : t.position().subtract(flat(t.position().subtract(g.mob.position())).scale(1.6)));
                        MobVibe.doors(l, g.mob, g.mob.position(), g.mark(), g.wait(MobVibe.DOOR));
                    },
                    NOTHING,
                    (g, l, t, p) -> {
                        Vec3 out = g.mark();
                        if (!free(g.mob, out) || !com.jayptucker.heroesevolved.dungeon.Dungeons.mayReach(l, g.mob.position(), out)) return;
                        MobVibe.out(g.mob, out);
                        g.face(t);
                        sound(l, out, ModSounds.VIBE_SHUT.get(), .8F, 1.2F);
                        if (t.distanceToSqr(g.mob) > MobVibe.REACH * MobVibe.REACH) return;
                        SetPiecePayload.send(l, Piece.VIBE_HIT, chest(t), chest(t).add(flat(t.position().subtract(out))), .9F, t);
                        MobVibe.strike(g, t, 5 * p, flat(t.position().subtract(out)));
                    }),
            sig("frequency_lock", VIBE, GiftGeometry.RIFT_FILLS, 420, 2, 18, true, Pose.CAST,
                    // Rift Fall: the floor you stood on when its hands went up opens when the ring is full, and lets out of the sky.
                    (g, l, t, p) -> { g.mark(t.position()); com.jayptucker.heroesevolved.vibe.Drops.warn(l, g.mob, g.mark(), GiftGeometry.RIFT, g.castWindup); },
                    NOTHING,
                    (g, l, t, p) -> MobVibe.rift(g, g.mark(), GiftGeometry.RIFT, 8 * p)),

            // ---- Shapeshifting: a beast's lunge, a terrifying face, Apex Form ----
            m("beast_lunge", SHIFT, 8, 110, 2, 10, true, Pose.NONE,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.POLAR_BEAR_WARNING, 1, 1),
                    NOTHING,
                    (g, l, t, p) -> {
                        SetPiecePayload.send(l, Piece.SHIFT_LUNGE, hand(g.mob), chest(t), 1, null);
                        push(g.mob, flat(t.position().subtract(g.mob.position())).scale(1).add(0, .3, 0));
                        hurt(g, t, 6 * p);
                        push(t, flat(t.position().subtract(g.mob.position())).scale(.6).add(0, .25, 0));
                    }),
            m("terrify", SHIFT, 14, 220, 2, 16, true, Pose.NONE,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.WARDEN_ROAR, .5F, 1.4F),
                    NOTHING,
                    (g, l, t, p) -> {
                        AbilityEffects.send(l, Kind.MIND_PULSE, t.position(), t.getEyePosition(), 1.3);
                        t.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
                    }),
            sig("apex_form", SHIFT, 20, 600, 0, 24, false, Pose.CAST,
                    (g, l, t, p) -> sound(l, g.mob.position(), SoundEvents.EVOKER_PREPARE_SUMMON, 1, .6F),
                    (g, l, t, p) -> SetPiecePayload.send(l, Piece.SHIFT_PLATES, g.mob.position(), g.mob.position().add(0, g.mob.getBbHeight(), 0), g.mob.getBbWidth(), g.mob),
                    (g, l, t, p) -> {
                        // It grows half again its size, and hits like it.
                        SetPiecePayload.send(l, Piece.SHIFT_DECOY_BURST, g.mob.position(), g.mob.position().add(0, 1, 0), 1.5F, null);
                        grow(g.mob);
                        g.grownUntil = g.now() + 300;
                        g.mob.heal(g.mob.getMaxHealth() * .3F);
                        sound(l, g.mob.position(), SoundEvents.RAVAGER_ROAR, 1.2F, .8F);
                    })
    );

    private MobMoves() {}

    /** Every move of {@code power} (none for Empathic Mimicry, which borrows). */
    public static List<Move> of(ResourceLocation power) {
        return ALL.stream().filter(m -> m.power().equals(power)).toList();
    }

    public static Move byId(String id) {
        for (Move m : ALL) if (m.id().equals(id)) return m;
        return null;
    }

    /**
     * The moves a mob of {@code rarity} knows: the first of its power's ordinary moves (an Uncommon mob) or both, and its
     * signature for a Mythic mob always and an Epic one once unbound.
     */
    public static List<Move> known(ResourceLocation power, Rarity rarity, boolean unbound) {
        List<Move> out = new ArrayList<>();
        int ordinary = 0;
        for (Move m : of(power)) {
            if (m.signature()) { if (rarity.signature && (rarity == Rarity.MYTHIC || unbound)) out.add(m); }
            else if (ordinary++ < rarity.moves) out.add(m);
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Shared helpers
    // ------------------------------------------------------------------

    /** Where a cast leaves the body: in front of the chest, a little below the eyes. */
    static Vec3 hand(Entity e) { return e.getEyePosition().add(flat(e.getLookAngle()).scale(.5)).subtract(0, .45, 0); }

    static Vec3 chest(Entity e) { return e.getBoundingBox().getCenter(); }

    static Vec3 flat(Vec3 v) {
        Vec3 f = new Vec3(v.x, 0, v.z);
        return f.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : f.normalize();
    }

    static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    static boolean hurt(GiftedMob g, LivingEntity target, float amount) {
        // Peter's and Claire's blows: a share against a boss, never its last stretch, never a player, and a fight a
        // player started stays theirs (story/companion/CompanionFight).
        if (g.mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c) {
            amount = com.jayptucker.heroesevolved.story.companion.CompanionFight.blow(c, target, amount);
            if (amount <= 0) return false;
            com.jayptucker.heroesevolved.story.companion.CompanionFight.keepClaim(target);
        }
        target.invulnerableTime = 0;
        // A renegade's blows partly pass armour (RenegadeGeometry.PIERCE), so full diamond doesn't make it harmless.
        if (g.fight != null && amount > 0) {
            boolean landed = target.hurt(g.mob.damageSources().mobAttack(g.mob), amount * (1 - RenegadeGeometry.PIERCE));
            if (landed && target.isAlive()) { target.invulnerableTime = 0; target.hurt(g.mob.damageSources().indirectMagic(g.mob, g.mob), amount * RenegadeGeometry.PIERCE); }
            return landed;
        }
        return target.hurt(g.mob.damageSources().mobAttack(g.mob), amount);
    }

    /** A ring on the ground at {@code at} that fills until the move lands ({@link GiftGeometry#LANDING_MARK} ticks). */
    static void landingMark(ServerLevel l, Vec3 at, double radius, ResourceLocation power) {
        SetPiecePayload.sendSeeded(l, Piece.GIFT_LANDING_MARK, at, at, (float) radius, null, 0,
                com.jayptucker.heroesevolved.mimicry.MimicColors.index(power.getPath()));
    }

    /** Damage that passes armour (a mind, a hand inside you). */
    static boolean magic(GiftedMob g, LivingEntity target, float amount) {
        if (g.mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c) {
            amount = com.jayptucker.heroesevolved.story.companion.CompanionFight.blow(c, target, amount);
            if (amount <= 0) return false;
            com.jayptucker.heroesevolved.story.companion.CompanionFight.keepClaim(target);
        }
        target.invulnerableTime = 0;
        return target.hurt(g.mob.damageSources().indirectMagic(g.mob, g.mob), amount);
    }

    public static void push(Entity target, Vec3 velocity) {
        target.setDeltaMovement(velocity);
        target.hurtMarked = true;
        if (target instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    /** Room for the mob's body at {@code at}. */
    static boolean free(Mob mob, Vec3 at) {
        return mob.level().noCollision(mob, mob.getBoundingBox().move(at.subtract(mob.position())));
    }

    /**
     * Whether {@code power} really teleports: Space-Time folds and Vibe's breaches. Only these move a gifted mob through
     * walls (its moves, its blink home); every other power goes the long way, so a renegade boxed in stays boxed.
     */
    public static boolean teleports(ResourceLocation power) { return TIME.equals(power) || VIBE.equals(power); }

    /** It is there now: the hole it went through, and the clock it stands on ({@code setpiece/TimeArt}). */
    private static void fold(GiftedMob g, ServerLevel l, LivingEntity t, Vec3 to) {
        AbilityEffects.send(l, Kind.TIME_FOLD, g.mob.position(), to, 1);
        g.mob.teleportTo(to.x, to.y, to.z);
        g.mob.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, t.getEyePosition());
    }
    /** Two fingers on them, stopped dead. */
    private static void touch(GiftedMob g, ServerLevel l, LivingEntity t) {
        Vec3 on = t.getBoundingBox().getCenter();
        SetPiecePayload.send(l, Piece.TIME_TOUCH, on, on.subtract(flat(on.subtract(g.mob.position()))), 1.2F, t);
        g.mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    /** Room for its body all the way in a straight line to {@code at}: nothing between, so it can get there without a teleport. */
    static boolean clearTo(Mob mob, Vec3 at) {
        return com.jayptucker.heroesevolved.speed.SpeedService.swept(mob, at.subtract(mob.position())).distanceToSqr(at) < .01;
    }

    /**
     * Whom a gifted mob's power hurts. An evil gift: players (not in creative), villagers (a renegade only when its
     * village's turn comes, see {@link Renegades#mayHurt}), golems, tamed pets and good gifts, never another monster.
     * A good gift (a guardian): monsters and evil gifts, never people, villagers, golems or animals.
     */
    public static boolean foe(GiftedMob g, LivingEntity t) {
        if (t == g.mob || !t.isAlive() || t.isSpectator() || t.isInvulnerable() || t instanceof ArmorStand) return false;
        if (t instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        GiftedMob other = GiftedMobs.of(t);
        if (g.evil()) {
            if (other != null) return !other.evil();
            if (t instanceof Enemy) return false;
            if (t instanceof AbstractVillager) return Renegades.mayHurt(g.mob, t);
            return t instanceof Player || t instanceof AbstractGolem || t instanceof TamableAnimal pet && pet.isTame();
        }
        // Peter and Claire leave a boss's last stretch to the players (story/companion/CompanionFight).
        if (g.mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity
                && com.jayptucker.heroesevolved.story.companion.CompanionFight.leaves(t)) return false;
        if (other != null) return other.evil();
        // A good gift fights the Company's agents hunting it (a fugitive who stood and fought: travel/Fugitive).
        if (t instanceof com.jayptucker.heroesevolved.company.CompanyAgentEntity a
                && com.jayptucker.heroesevolved.company.CompanyOps.of(a) instanceof com.jayptucker.heroesevolved.company.Pursuit hunt
                && hunt.after(g.mob)) return true;
        return t instanceof Enemy;
    }

    /** Those on the mob's own side near {@code center} (Blood Mend's reach). */
    static List<LivingEntity> allies(GiftedMob g, Vec3 center, double radius) {
        return g.mob.level().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius), t -> t != g.mob && t.isAlive()
                && !foe(g, t) && t.distanceToSqr(center) <= radius * radius
                && (g.evil() ? t instanceof Enemy : t instanceof AbstractVillager || t instanceof AbstractGolem
                        // Peter and Claire help only their friends among players (savers, leader and their allies).
                        || t instanceof Player p && (!(g.mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c) || c.befriends(p))));
    }

    /** The gifted mobs on {@code g}'s side within {@code radius}, nearest first (an amplifier's allies). */
    static List<LivingEntity> side(GiftedMob g, double radius) {
        return g.mob.level().getEntitiesOfClass(LivingEntity.class, g.mob.getBoundingBox().inflate(radius),
                        e -> e != g.mob && e.isAlive() && GiftedMobs.isGifted(e) && GiftedMobs.isEvil(e) == g.evil()).stream()
                .sorted(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(g.mob))).limit(6).toList();
    }

    static List<LivingEntity> foes(GiftedMob g, Vec3 center, double radius) {
        return g.mob.level().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                t -> foe(g, t) && t.distanceToSqr(center) <= radius * radius).stream().limit(16).toList();
    }

    static List<LivingEntity> cone(GiftedMob g, Vec3 from, Vec3 aim, double reach, double dot) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity t : foes(g, from, reach)) {
            Vec3 to = chest(t).subtract(from);
            if (to.normalize().dot(aim) >= dot && g.mob.hasLineOfSight(t)) out.add(t);
        }
        return out;
    }

    /** Foes within {@code width} of the segment from {@code a} to {@code b}. */
    static List<LivingEntity> line(GiftedMob g, Vec3 a, Vec3 b, double width) {
        Vec3 ab = b.subtract(a);
        double length = ab.length();
        if (length < 1.0E-4) return foes(g, a, width);
        Vec3 dir = ab.scale(1 / length);
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity t : g.mob.level().getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(width + 1), t -> foe(g, t))) {
            Vec3 to = t.position().subtract(a);
            double along = Math.clamp(to.dot(dir), 0, length);
            if (to.subtract(dir.scale(along)).horizontalDistance() <= width && Math.abs(to.y - dir.y * along) < 3) out.add(t);
        }
        return out;
    }

    /** Thunderstrike's bolt, out of the sky or off the ceiling onto a marked spot. Whom it struck. */
    private static java.util.Set<LivingEntity> strike(GiftedMob g, ServerLevel l, Vec3 at, float damage) {
        Vec3 floor = at.add(0, .085, 0), sky = l.clip(new net.minecraft.world.level.ClipContext(floor, floor.add(0, 28, 0),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, g.mob)).getLocation();
        ElectroGeometry.show(l, Piece.ELECTRO_STRIKE, floor, sky, .85, null);
        java.util.Set<LivingEntity> struck = new java.util.HashSet<>();
        for (LivingEntity e : foes(g, at, GiftGeometry.STRIKE)) if (hurt(g, e, damage)) struck.add(e);
        sound(l, at, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4F, 1);
        sound(l, at, ModSounds.ELECTRO_BOLT.get(), 1.2F, .9F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(l, at, 16, .7F, 8);
        return struck;
    }

    private static final ResourceLocation APEX = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "gifted_apex");

    /** Apex Form: half again as big, and hits as hard. */
    static void grow(Mob mob) {
        AttributeInstance scale = mob.getAttribute(Attributes.SCALE);
        if (scale != null) scale.addOrUpdateTransientModifier(new AttributeModifier(APEX, .5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        AttributeInstance attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) attack.addOrUpdateTransientModifier(new AttributeModifier(APEX, .5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        mob.refreshDimensions();
    }

    static void shrink(Mob mob) {
        AttributeInstance scale = mob.getAttribute(Attributes.SCALE);
        if (scale != null) scale.removeModifier(APEX);
        AttributeInstance attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) attack.removeModifier(APEX);
        mob.refreshDimensions();
    }
}
