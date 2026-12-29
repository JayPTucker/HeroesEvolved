package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.Ultimates.Run;
import com.jayptucker.heroesevolved.combat.Ultimates.Ultimate;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.List;

/** Telepathy's three Ultimates; {@code TelepathyArt} draws them from these beats. */
public final class TelepathyUltimates {
    private TelepathyUltimates() {}

    public static final Ultimate OFFENSE = Ultimate.offense(Mindbreak::new, 12);
    public static final Ultimate DEFENSE = Ultimate.defense(NotHere::new);
    public static final Ultimate SUPPORT = Ultimate.support(OneMind::new);

    private static final String POWER = "telepathy";

    /** A mob forgets who it was after: its target, its brain's attack target and its path. */
    public static void hush(Mob mob) {
        mob.setTarget(null);
        if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        mob.getNavigation().stop();
    }

    // ------------------------------------------------------------------
    // Offense: Mindbreak
    // ------------------------------------------------------------------

    /**
     * Two fingers to the temple and a thread of violet runs to the foe; the world goes dark round it. What's in the dark is
     * every thought the telepath has taken in this fight: they come out of it one after another and go into the one head,
     * all at once, while splinters of memory circle it. The telepath's hand closes, the splinters drive in, and a spike of
     * light from the temple breaks the mind: the foe drops, stunned, and the minds near it turn on one another.
     */
    public static final class Mindbreak extends Run {
        public static final int THREAD = 10, DARK = 12, FEAR = 20, FEARS = 3, EVERY = 16, CLOSE = 62, SPIKE = 82, TICKS = 120;

        public Mindbreak(ServerPlayer p, int tier, LivingEntity foe) { super(p, tier, POWER, "psychic_storm", foe); }

        @Override protected int length() { return TICKS; }

        /** What comes out of the dark: what they've taken lately, and the three anybody has if that's nothing. */
        private List<ThoughtKind> taken() {
            List<ThoughtKind> had = Thoughts.lately(player);
            return had.isEmpty() ? List.of(ThoughtKind.GET_THEM, ThoughtKind.RUN, ThoughtKind.HUNGRY) : had;
        }

        @Override protected void open() {
            face(foeCentre());
            cue();
            pose(ArmPose.TELE_READ, SPIKE);
            piece(Piece.TELE_ULT_MIND, origin, base, foe.getBbHeight());
            // One after another, all the way to the last splinter; they come from all round.
            List<ThoughtKind> in = taken();
            for (int i = 0, n = Math.max(FEARS, in.size()); i < n; i++) {
                double a = i * 2.4 + 1;
                Vec3 from = foeCentre().add(Math.cos(a) * 3.4, .9 + .7 * Math.sin(i * 1.7), Math.sin(a) * 3.4);
                piece(Piece.TELE_ULT_FEARS, from, foeCentre(), 1 + in.get(i % in.size()).ordinal(), foe, FEAR - 6 + i * (CLOSE - FEAR) / n);
            }
            sound(player.position(), SoundEvents.BEACON_DEACTIVATE, 1, .5F);
            double d = Math.sqrt(base.subtract(origin).horizontalDistanceSqr());
            cinema(cam()
                    .key(0, -2.2, 1.6, 1.7, d, 0, 1.6)
                    .key(DARK + 6, d - 3.2, 1.8, 1.8, d, 0, 1.6)
                    .key(FEAR + EVERY * 2, d - 2.6, -2.4, 1.4, d, 0, 1.8)
                    .key(CLOSE, -1.4, 1.2, 1.8, d, 0, 1.6)
                    .key(SPIKE + 2, d * .5, 3.5, 2.4, d * .5, 0, 1.6)
                    .key(TICKS - 14, d - 5, 5, 3.5, d, 0, .8)
                    .until(TICKS - 10));
        }

        @Override protected void beat(int age) {
            if (age == DARK) {
                if (player.connection != null) ScreenTintPayload.send(player, 0x80241638, SPIKE - DARK, ScreenTintPayload.Style.VIGNETTE);
                sound(foeCentre(), SoundEvents.AMBIENT_CAVE.value(), 1, .6F);
            }
            for (int i = 0; i < FEARS; i++) if (age == FEAR + i * EVERY) {
                zap(foe, 2);
                PowerCombos.flinch(foe);
                sound(foeCentre(), SoundEvents.WARDEN_HEARTBEAT, 1.4F, .5F + i * .2F);
                sound(foeCentre(), SoundEvents.SCULK_SHRIEKER_SHRIEK, .5F, 1.4F);
            }
            if (age == CLOSE) {
                pose(ArmPose.TELE_COMMAND, SPIKE - CLOSE + 6);
                sound(player.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, .5F);
            }
            if (age == SPIKE) {
                zap(foe, 16);
                StyleOps.effect(foe, MobEffects.MOVEMENT_SLOWDOWN, 70, 6);
                StyleOps.effect(foe, MobEffects.WEAKNESS, 70, 2);
                if (foe instanceof Mob mob) hush(mob);
                List<LivingEntity> near = others(foeAt(), 6);
                for (LivingEntity t : near) {
                    zap(t, 4);
                    StyleOps.effect(t, MobEffects.CONFUSION, 100, 0);
                    if (t instanceof Mob mob && !Signatures.boss(mob)) {
                        LivingEntity other = near.stream().filter(o -> o != t).findFirst().orElse(null);
                        if (other != null) mob.setTarget(other);
                    }
                }
                sound(foeCentre(), SoundEvents.GLASS_BREAK, 1.6F, .5F);
                sound(foeCentre(), SoundEvents.WARDEN_SONIC_BOOM, .6F, 1.8F);
                shake(foeAt(), 16, .35F, 8);
                release();
            }
        }
    }

    // ------------------------------------------------------------------
    // Defense: Not Here
    // ------------------------------------------------------------------

    /**
     * For ten seconds the telepath has taken themselves out of everybody's head: nobody hunting them within twenty-four
     * blocks can find them, or remembers that there was anybody to find. They stand about looking for whatever it was, and
     * the telepath can walk right between them.
     */
    public static final class NotHere extends Run {
        public static final int TICKS = 200, INTRO = 22;
        public static final double RANGE = 24;
        private final List<Mob> fooled = new ArrayList<>();

        public NotHere(ServerPlayer p, int tier, LivingEntity unused) { super(p, tier, POWER, "blind_spot", null); }

        @Override protected int length() { return TICKS; }

        @Override protected void open() {
            cue(true);
            pose(ArmPose.TELE_READ, 24);
            heroShot(INTRO, .5);
            // The body itself is not drawn while it lasts (this piece hides it), so nobody sees where they are.
            piece(Piece.TELE_ULT_DOUBLES, origin, origin.add(facing), 1, player, 0);
            sound(player.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.4F, .7F);
        }

        @Override protected void beat(int age) {
            if (age % 5 != 0) return;
            for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(RANGE), m -> m.getTarget() == player
                    || m.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET) && m.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == player)) {
                hush(mob);
                if (!fooled.contains(mob)) fooled.add(mob);
            }
            for (Mob mob : fooled) {
                if (!mob.isAlive() || Signatures.boss(mob)) continue;
                mob.getNavigation().stop();
                // There was somebody. It'll come to it in a minute.
                if (age % 20 == 0) {
                    mob.setYHeadRot(mob.getYRot() + (age % 40 == 0 ? 40 : -40));
                    piece(Piece.MIND_LOST_YOU, Minds.head(mob), mob.getEyePosition(), 1, mob, 0);
                }
            }
        }

        @Override protected void finish() {
            piece(Piece.TELE_ULT_POP, player.position(), player.position(), 1, null, 0);
            sound(player.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1, 1.4F);
        }

        public List<Mob> fooled() { return fooled; }
    }

    // ------------------------------------------------------------------
    // Support: One Mind
    // ------------------------------------------------------------------

    /**
     * Up to eight friends within fourteen blocks become one mind for fifteen seconds. Every wound is shared out evenly
     * among them; every foe within twenty-four blocks is lit up for all of them to see; and together they think faster,
     * hit harder and mend. The telepath's thoughts are everybody's too: hit somebody, and what they were thinking goes to
     * the telepath; hit somebody crouching, and the next one the telepath has goes in.
     */
    public static final class OneMind extends Run {
        public static final int TICKS = 300, INTRO = 22, MAX = 8;
        public static final double RANGE = 14;
        private final List<LivingEntity> linked = new ArrayList<>();
        private boolean sharing;

        public OneMind(ServerPlayer p, int tier, LivingEntity unused) { super(p, tier, POWER, "hive_mind", null); }

        @Override protected int length() { return TICKS; }

        @Override protected void open() {
            cue();
            pose(ArmPose.TELE_HIVE, 24);
            heroShot(INTRO, 1);
            List<LivingEntity> all = friends(RANGE);
            linked.addAll(all.subList(0, Math.min(MAX, all.size())));
            for (LivingEntity f : linked) {
                StyleOps.effect(f, MobEffects.DIG_SPEED, TICKS, 1);
                StyleOps.effect(f, MobEffects.DAMAGE_BOOST, TICKS, 0);
                StyleOps.effect(f, MobEffects.REGENERATION, TICKS, 0);
                piece(Piece.TELE_ULT_LINK, player.position(), f.position(), f.getBbHeight(), f, 0);
            }
            // One mind, one voice: the linked players hear each other from anywhere while it lasts.
            TelepathySkills.linkVoices(player, linked, TICKS);
            sound(player.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, .8F);
        }

        @Override protected void beat(int age) {
            if (age % 20 == 0 && age < TICKS) {
                for (LivingEntity t : StyleOps.foes(player, player.position(), 24)) StyleOps.effect(t, MobEffects.GLOWING, 30, 0);
                if (age % 60 == 0) for (LivingEntity f : linked) if (f.isAlive() && f != player)
                    piece(Piece.TELE_ULT_LINK, player.position(), f.position(), f.getBbHeight(), f, age / 60);
            }
        }

        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (sharing || !linked.contains(victim) || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            List<LivingEntity> others = linked.stream().filter(e -> e != victim && e.isAlive() && !e.isRemoved() && e.level() == victim.level()
                    && e.distanceToSqr(victim) < 32 * 32).toList();
            if (others.isEmpty()) return;
            float share = event.getAmount() / (others.size() + 1);
            event.setAmount(share);
            sharing = true;
            try {
                for (LivingEntity o : others) {
                    o.invulnerableTime = 0;
                    o.hurt(victim.damageSources().magic(), share);
                }
            } finally { sharing = false; }
        }

        public List<LivingEntity> linked() { return linked; }
    }

    /** Whether both of them are in {@code p}'s One Mind now. */
    static boolean oneMind(ServerPlayer p, ServerPlayer friend) { return Ultimates.run(p) instanceof OneMind mind && mind.linked.contains(friend); }
    /** A blow by somebody who's in one: anybody can take, and anybody can give. */
    static void shares(ServerPlayer friend, LivingEntity t) {
        for (Run run : Ultimates.live()) {
            if (!(run instanceof OneMind mind) || !mind.linked.contains(friend) || mind.player == friend || !TelepathySkills.mind(t)) continue;
            ServerPlayer p = mind.player;
            if (friend.isShiftKeyDown()) {
                Thought th = Thoughts.spend(p);
                if (th != null && !Gives.put(p, t, th, Minds.THINKS, false, friend.getEyePosition())) Thoughts.back(p, th);
            } else if (!Thoughts.full(p) && !Minds.blank(t)) Takes.out(p, t, Minds.EMPTY, 0);
            return;
        }
    }
}
