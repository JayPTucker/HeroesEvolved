package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.mimicry.MimicGeometry.*;

/**
 * Empathic Mimicry's tree. Three branches:
 * <ul>
 *   <li><b>Mirror</b> (what they've only just seen): Borrowed Strike, While It's Fresh, Fool Me Once, Photographic or Double Take, Dance
 *   Partner or Shadow, Chorus, Medley or Encore, Simon Says, Better Than You.</li>
 *   <li><b>Memory</b> (the four they carry): Open Mind, Light Heart, Overcharge, Open Book or Give and Take, Sense Powers, Two at Once, I
 *   Remember You, Peter's Burden.</li>
 *   <li><b>Heart</b> (them and their friends): Calm, Kindred Echo, Empathic Surge, Shared Breath, Absorb Pain, Room for Two or Right Back,
 *   Pass It Along, All of Us.</li>
 * </ul>
 * Nodes that were there before keep their ids, so purchases carry over.
 */
public final class MimicSkills {
    private static final String P = "empathic_mimicry_";
    public static final String STRIKE = P + "0_1", FRESH = P + "while_its_fresh", FOOL_ME_ONCE = P + "fool_me_once", PHOTOGRAPHIC = P + "photographic",
            DOUBLE_TAKE = P + "double_take", DANCE_PARTNER = P + "dance_partner", SHADOW = P + "shadow", CHORUS = P + "chorus", MEDLEY = P + "medley", ENCORE = P + "encore",
            SIMON_SAYS = P + "simon_says", BETTER = P + "better_than_you",
            OPEN_MIND = P + "0_0", LIGHT_HEART = P + "1_0", OVERCHARGE = P + "overcharge", OPEN_BOOK = P + "open_book", GIVE_AND_TAKE = P + "give_and_take",
            SENSE = P + "sense_powers", TWO_AT_ONCE = P + "two_at_once", REMEMBER = P + "i_remember_you", BURDEN = P + "peters_burden",
            CALM = P + "2_1", KINDRED_ECHO = P + "1_2", SURGE = P + "1_1", SHARED_BREATH = P + "2_2", ABSORB = P + "absorb_pain", ROOM_FOR_TWO = P + "room_for_two",
            RIGHT_BACK = P + "right_back", PASS = P + "pass_it_along", ALL_OF_US = P + "all_of_us";
    /** The most threads one skill draws, and everybody it shows at once. */
    public static final int MAX_LINKS = 8, MAX_SENSED = 12;
    /** Marks a piece's seed as a link to somebody else (the low 24 bits a colour or a power's index). */
    public static final int LINK = 1 << 24;
    /** What being in step gives them both back, what Absorb Pain mends, how long Empathic Surge waits for them, and how long they've got to choose somebody they remember. */
    public static final double SHARED_BREATH_STAMINA = 6;
    static final float ABSORBS = 8;
    static final int SURGE_WAITS = 200, CHOOSING = 300;
    /** The same move can't catch them twice in this long: the second does this much of itself. */
    static final int FOOLED = 200;
    static final float FOOL_SHARE = .5F;
    private static final Map<UUID, Long> REMEMBERING = new HashMap<>();
    private static final Map<UUID, Map<String, Long>> FOOL = new HashMap<>();

    private MimicSkills() {}

    /** What a tree node's key does. */
    public static AbilityAction action(SkillCatalog.Node n) {
        String what = n.id();
        return SimpleAction.builder(n.id(), n.level()).cost(n::energy, n::cooldown).canUse(c -> canUse(c.player(), what)).activate(c -> activate(c.player(), what)).build();
    }
    static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    public static boolean canUse(ServerPlayer p, String what) {
        if (!MimicMoves.mine(p) || !has(p, what)) return false;
        if (MetEveryone.quiet(p)) { MimicMoves.pose(p, ArmPose.MIMIC_NOTHING, 14); return MimicMoves.refuse(p, "mimicry.heroesevolved.quiet"); }
        if (MimicHidden.jinxed(p)) return MimicMoves.refuse(p, "mimicry.heroesevolved.jinxed");
        return switch (what) {
            case STRIKE -> struck(p) != null || MimicMoves.refuse(p, "mimicry.heroesevolved.nobody_there");
            case SIMON_SAYS -> {
                LivingEntity t = MimicMoves.lookedAt(p, SIMON_RANGE, x -> Casts.foe(p, x));
                if (t == null) yield MimicMoves.refuse(p, "mimicry.heroesevolved.nobody_there");
                yield !Casts.boss(t) || MimicMoves.refuse(p, "mimicry.heroesevolved.wont_copy", t.getDisplayName());
            }
            case REMEMBER -> {
                if (Met.everybody(p).isEmpty()) yield MimicMoves.refuse(p, "mimicry.heroesevolved.never_met");
                yield Met.ready(p) || MimicMoves.refuse(p, "mimicry.heroesevolved.not_again_today");
            }
            case ABSORB -> hurting(p) != null || MimicMoves.refuse(p, "mimicry.heroesevolved.no_friend");
            case PASS -> passes(p) != null || MimicMoves.refuse(p, "mimicry.heroesevolved.needs_two");
            case OVERCHARGE, SENSE, CALM, SURGE -> true;
            default -> false;
        };
    }
    public static boolean activate(ServerPlayer p, String what) {
        if (!canUse(p, what)) return false;
        boolean done = switch (what) {
            case STRIKE -> strike(p);
            case SIMON_SAYS -> simon(p);
            case OVERCHARGE -> overcharge(p);
            case SENSE -> sense(p);
            case REMEMBER -> remember(p);
            case CALM -> calm(p);
            case SURGE -> surge(p);
            case ABSORB -> absorb(p);
            case PASS -> pass(p);
            default -> false;
        };
        if (done) MasteryService.markPowerUse(p, ModAbilities.MIMICRY_ID);
        return done;
    }
    /** A power's colour for a piece's scale (their own gold for none). */
    static int index(String power) { return MimicColors.index(power == null ? ModAbilities.MIMICRY_ID.getPath() : power); }

    // ---- Borrowed Strike
    private static LivingEntity struck(ServerPlayer p) { return MimicMoves.lookedAt(p, STRIKE_RANGE, t -> Casts.foe(p, t)); }
    /** The last power they saw anybody use, or whoever they're being, or were. */
    private static String touchOf(ServerPlayer p) {
        Glimpse g = Glimpses.bright(p);
        if (g == null || g.power == null) g = Copies.just(p, 200);
        if (g != null && g.power != null) return g.power.getPath();
        ResourceLocation being = MimicryService.channel(p);
        if (being != null) return being.getPath();
        MimicryService.Imprint i = MimicryService.lendable(p);
        return i == null ? null : i.power().getPath();
    }
    /** A thread cracks out like a whip, with a touch of that power on the end of it. If they've a power, that counts as meeting them. */
    static boolean strike(ServerPlayer p) {
        LivingEntity t = struck(p);
        if (t == null) return false;
        String power = touchOf(p);
        float hard = 6 + MimicMoves.tier(p);
        MimicMoves.pose(p, ArmPose.MIMIC_LASH, 14);
        MimicMoves.show(p, Piece.MIMIC_LASH, hand(p, 1, true, 1), t.getBoundingBox().getCenter(), index(power), p, t.getId());
        Casts.start(new Copies.Later(p, LASH_HIT, () -> {
            if (!t.isAlive() || t.level() != p.level()) return;
            StyleHits.hurt(p, t, hard);
            Chorus.touch(p, power, t, hard, 0);
            if (t.isAlive()) MimicryService.meet(p, t);
            MimicMoves.sound(p, t.position(), SoundEvents.AMETHYST_CLUSTER_HIT, 1.1F, 1.3F);
            MimicMoves.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_STRONG, .7F, 1.4F);
        }));
        MimicMoves.sound(p, p.position(), SoundEvents.FISHING_BOBBER_THROW, .8F, 1.4F);
        return true;
    }

    // ---- Simon Says
    /** Whether {@code t} is busy copying somebody, and can't do anything of its own. */
    static boolean copying(LivingEntity t) { for (Simon s : Casts.all(Simon.class)) if (s.t == t) return true; return false; }
    private static boolean simon(ServerPlayer p) {
        LivingEntity t = MimicMoves.lookedAt(p, SIMON_RANGE, x -> Casts.foe(p, x) && !Casts.boss(x));
        if (t == null) return false;
        Casts.stop(p, Simon.class);
        Casts.start(new Simon(p, t));
        MimicMoves.pose(p, ArmPose.MIMIC_SIMON, 20);
        MimicMoves.sound(p, t.position(), SoundEvents.NOTE_BLOCK_BELL.value(), 1, 1.2F);
        MimicMoves.tell(p, "mimicry.heroesevolved.simon", t.getDisplayName());
        if (t instanceof ServerPlayer q) MimicMoves.say(q, "mimicry.heroesevolved.simon_you", p.getDisplayName());
        return true;
    }
    /**
     * One foe has to do whatever they do. It turns as they turn and goes as they go (its forward is its own, so a step back from both of
     * them is a step away from each other), jumps as they jump, and swings as they swing, at whoever happens to be in front of it. It's
     * walked, never put anywhere; and another player isn't turned, or walked off an edge or into lava.
     */
    static final class Simon extends Casts.Cast {
        final LivingEntity t;
        private Vec3 at;
        private float yaw;
        private boolean swung, up;
        Simon(ServerPlayer p, LivingEntity t) {
            super(p, ModAbilities.MIMICRY_ID);
            this.t = t; at = p.position(); yaw = p.getYRot(); up = !p.onGround();
            MimicMoves.show(p, Piece.MIMIC_SIMON, MimicMoves.chest(t), MimicMoves.chest(p), lasts() / 20.0, t, p.getId());
        }
        private int lasts() { return t instanceof Player ? SIMON_PLAYER : SIMON; }
        @Override protected boolean tick() {
            if (!t.isAlive() || t.level() != level || t.distanceToSqr(p) > 32 * 32) return false;
            Vec3 went = p.position().subtract(at).multiply(1, 0, 1);
            float turned = Mth.wrapDegrees(p.getYRot() - yaw);
            at = p.position(); yaw = p.getYRot();
            if (went.lengthSqr() > 4) went = Vec3.ZERO;
            // How they went by their own way of facing, and the same by its.
            Vec3 go = went.yRot((float) Math.toRadians(p.getYRot())).yRot((float) -Math.toRadians(t.getYRot()));
            boolean jumps = !p.onGround() && !up && p.getDeltaMovement().y > -.1;
            up = !p.onGround();
            if (t instanceof Mob mob) {
                mob.getNavigation().stop();
                mob.setYRot(mob.getYRot() + turned); mob.setYBodyRot(mob.getYRot()); mob.setYHeadRot(mob.getYRot());
                Vec3 look = mob.getEyePosition().add(MimicMoves.forward(mob).scale(4));
                mob.getLookControl().setLookAt(look.x, look.y, look.z);
                mob.getMoveControl().setWantedPosition(mob.getX(), mob.getY(), mob.getZ(), 0);
                if (mob instanceof Creeper creeper) creeper.setSwellDir(-1);
                if (mob.isUsingItem()) mob.stopUsingItem();
            } else if (!sound(go)) go = Vec3.ZERO;
            StyleMotion.push(t, new Vec3(go.x, jumps && t.onGround() ? .42 : t.getDeltaMovement().y, go.z));
            boolean swings = p.swinging && p.swingTime <= 1;
            if (swings && !swung) swings();
            swung = swings;
            return age < lasts();
        }
        /** Whether there's something under a player where that'd take them, and nothing they'd burn in. */
        private boolean sound(Vec3 go) {
            if (go.lengthSqr() < 1e-6) return true;
            BlockPos to = BlockPos.containing(t.position().add(go.normalize().scale(.9)));
            for (int down = 0; down <= 3; down++) {
                BlockPos at = to.below(down);
                if (level.getFluidState(at).is(FluidTags.LAVA) || level.getBlockState(at).is(net.minecraft.tags.BlockTags.FIRE)) return false;
                if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) return true;
            }
            return false;
        }
        private void swings() {
            t.swing(InteractionHand.MAIN_HAND, true);
            LivingEntity hit = null;
            Vec3 way = MimicMoves.forward(t), mid = t.position().add(way.scale(1.4 + t.getBbWidth() / 2)).add(0, t.getBbHeight() / 2, 0);
            for (LivingEntity o : StyleHits.foes(p, mid, 1.5)) if (o != t) { hit = o; break; }
            if (hit == null) return;
            float hard = t.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 3 : (float) t.getAttributeValue(Attributes.ATTACK_DAMAGE);
            StyleHits.hurt(p, hit, Math.min(12, hard));
            Casts.move(hit, way.scale(.5).add(0, .15, 0));
            // It'd rather have a word with whoever that was.
            if (hit instanceof Mob mob && !Casts.boss(mob)) mob.setTarget(t);
        }
    }

    // ---- Fool Me Once
    /** What a blow that's already been tried on them does: half, for ten seconds. */
    static float fooled(ServerPlayer p, net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (!has(p, FOOL_ME_ONCE) || !(source.getEntity() instanceof LivingEntity by) || by == p) return amount;
        Glimpse g = Glimpses.last(by, 60);
        String move = g != null && !g.key().equals("seen_blow") ? g.key() : source.getMsgId() + "/" + net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(by.getType());
        Map<String, Long> all = FOOL.computeIfAbsent(p.getUUID(), id -> new HashMap<>());
        long now = Glimpses.now(p), until = all.getOrDefault(move, -1L);
        all.put(move, now + FOOLED);
        if (all.size() > 24) all.values().removeIf(t -> t < now);
        // One move that hits several times over is still the first time.
        if (now > until || until - now > FOOLED - 10) return amount;
        MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_STEP, .8F, 1.7F);
        return amount * FOOL_SHARE;
    }

    // ---- Overcharge
    /** The next borrowed move is as strong as theirs would be, and comes back as fast. */
    static boolean overcharge(ServerPlayer p) {
        MimicryService.overcharge(p);
        MimicMoves.pose(p, ArmPose.MIMIC_SHIFT, 14);
        ResourceLocation being = MimicryService.channel(p);
        Vec3 heart = heart(p, 1);
        MimicMoves.show(p, Piece.MIMIC_OVERCHARGE, heart, heart, index(being == null ? null : being.getPath()), p, 0);
        MimicMoves.sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, .8F, 1.6F);
        MimicMoves.tell(p, "mimicry.heroesevolved.overcharged");
        return true;
    }

    // ---- Sense Powers
    /** Two heartbeats go out along the ground, and everybody with a power shows in their own colour, to them alone. */
    public static boolean sense(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        MimicMoves.pose(p, ArmPose.MIMIC_SENSE, 30);
        MimicMoves.show(p, Piece.MIMIC_SENSE, heart(p, 1), p.position(), SENSE_RANGE, p, 0);
        int found = 0;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SENSE_RANGE), e -> e != p && MimicryService.imprintOf(p, e) != null)) {
            PrivateGlow.glow(p, other, SENSED);
            if (found < MAX_SENSED) {
                MimicryService.Imprint imprint = MimicryService.imprintOf(p, other);
                MimicMoves.privately(p, Piece.MIMIC_SENSE, p.position(), chest(other, 1), 1, other, LINK | index(imprint == null ? null : imprint.power().getPath()));
            }
            found++;
        }
        MimicMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1, .8F);
        MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, 1.6F);
        MimicMoves.tell(p, "mimicry.heroesevolved.sensed", found);
        return true;
    }

    // ---- I Remember You
    /** Whether they're choosing somebody to be again: the wheel shows everybody they ever learned from. */
    public static boolean remembering(ServerPlayer p) { return Glimpses.now(p) < REMEMBERING.getOrDefault(p.getUUID(), -1L); }
    static void remembered(ServerPlayer p) { REMEMBERING.remove(p.getUUID()); }
    static boolean remember(ServerPlayer p) {
        REMEMBERING.put(p.getUUID(), Glimpses.now(p) + CHOOSING);
        MimicMoves.pose(p, ArmPose.MIMIC_REMEMBER, 24);
        MimicMoves.show(p, Piece.MIMIC_REMEMBERS, p.position(), p.position(), 1, p, 0);
        MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .7F);
        MimicMoves.tell(p, "mimicry.heroesevolved.remember_who");
        MimicryService.sync(p);
        return true;
    }

    // ---- Calm
    /** Whatever's wrong with them, and with friends near, comes off. */
    static boolean calm(ServerPlayer p) {
        Vec3 heart = heart(p, 1);
        MimicMoves.pose(p, ArmPose.MIMIC_CALM, 26);
        MimicMoves.show(p, Piece.MIMIC_CALM, heart, p.position(), CALM_RANGE, p, 0);
        int links = 0;
        for (LivingEntity friend : StyleOps.friends(p, p.position(), CALM_RANGE)) for (MobEffectInstance effect : List.copyOf(friend.getActiveEffects())) {
            if (effect.getEffect().value().isBeneficial()) continue;
            friend.removeEffect(effect.getEffect());
            if (links >= MAX_LINKS) continue;
            Vec3 from = friend == p ? p.position().add(0, .4, 0) : chest(friend, 1);
            MimicMoves.show(p, Piece.MIMIC_CALM, from, heart, 1 + links++, p, LINK | effect.getEffect().value().getColor() & 0xFFFFFF);
        }
        for (LivingEntity friend : StyleOps.friends(p, p.position(), CALM_RANGE)) friend.clearFire();
        MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .7F);
        MimicMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, .8F, .7F);
        return true;
    }

    // ---- Empathic Surge
    /** Two heartbeats, and every friend near is in step with them for the next move, whenever they do it. On their own, it's their own next one. */
    static boolean surge(ServerPlayer p) {
        Vec3 heart = heart(p, 1);
        MimicMoves.pose(p, ArmPose.MIMIC_SURGE, 20);
        MimicMoves.show(p, Piece.MIMIC_SURGE, heart, heart, SURGE_RANGE, p, 0);
        List<ServerPlayer> friends = new ArrayList<>();
        int linked = 0;
        for (LivingEntity friend : StyleOps.friends(p, p.position(), SURGE_RANGE)) {
            if (friend == p) continue;
            if (friend instanceof ServerPlayer q) { friends.add(q); Threads.tie(p, q); MimicMoves.tell(q, "mimicry.heroesevolved.surged", p.getDisplayName()); }
            // Whoever hasn't got moves of their own hits harder instead.
            else friend.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, SURGE_WAITS, 0, false, false, true), p);
            if (linked < MAX_LINKS) MimicMoves.show(p, Piece.MIMIC_SURGE, heart, chest(friend, 1), 1 + linked, friend, LINK | linked++);
        }
        if (friends.isEmpty()) InStep.bigger(p, .5, 100, null, 8); else InStep.surge(p, friends, SURGE_WAITS);
        MimicMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.2F, 1.1F);
        MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.2F);
        return true;
    }

    // ---- Absorb Pain
    private static LivingEntity hurting(ServerPlayer p) { LivingEntity t = MimicMoves.lookedAt(p, ABSORB_RANGE, x -> MimicMoves.friend(p, x)); return t != null ? t : MimicMoves.nearestFriend(p, ABSORB_RANGE); }
    /** They take what's wrong with a friend, for half as long, and the friend mends. */
    static boolean absorb(ServerPlayer p) {
        LivingEntity friend = hurting(p);
        if (friend == null) return false;
        List<Integer> colours = new ArrayList<>();
        for (MobEffectInstance effect : List.copyOf(friend.getActiveEffects())) {
            if (effect.getEffect().value().isBeneficial()) continue;
            friend.removeEffect(effect.getEffect());
            p.addEffect(new MobEffectInstance(effect.getEffect(), Math.max(20, effect.getDuration() / 2), effect.getAmplifier()));
            colours.add(effect.getEffect().value().getColor() & 0xFFFFFF);
        }
        friend.heal(ABSORBS);
        MimicMoves.pose(p, ArmPose.MIMIC_ABSORB, 20);
        Vec3 from = chest(friend, 1), heart = heart(p, 1);
        if (colours.isEmpty()) MimicMoves.show(p, Piece.MIMIC_ABSORB, from, heart, 1, p, -1);
        else for (int i = 0; i < Math.min(4, colours.size()); i++) MimicMoves.show(p, Piece.MIMIC_ABSORB, from, heart, 1 + i, p, colours.get(i));
        MimicMoves.sound(p, friend.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .9F, 1.4F);
        MimicMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, .7F, .9F);
        return true;
    }

    // ---- Pass It Along
    private record Passes(LivingEntity from, ServerPlayer to, MimicryService.Imprint what) {}
    /** Whose power, and who gets it: the friend they're looking at gets it from the nearest other friend with one. */
    private static Passes passes(ServerPlayer p) {
        LivingEntity seen = MimicMoves.lookedAt(p, PASS_RANGE, x -> x instanceof ServerPlayer && MimicMoves.friend(p, x));
        List<LivingEntity> friends = new ArrayList<>(Casts.friends(p, p.position(), PASS_RANGE, false));
        friends.sort(java.util.Comparator.comparingDouble(f -> f.distanceToSqr(p)));
        ServerPlayer to = seen instanceof ServerPlayer q ? q : friends.stream().filter(f -> f instanceof ServerPlayer).map(f -> (ServerPlayer) f).findFirst().orElse(null);
        if (to == null) return null;
        for (LivingEntity from : friends) {
            if (from == to) continue;
            MimicryService.Imprint what = MimicryService.imprintOf(p, from);
            if (what != null && !what.power().equals(MimicryService.power(to))) return new Passes(from, to, what);
        }
        return null;
    }
    /** One friend's power goes through them, and into another. The first one keeps it. */
    static boolean pass(ServerPlayer p) {
        Passes it = passes(p);
        if (it == null) return false;
        MimicryService.lend(it.to, it.what.power(), it.what.ways(), PASSED, true);
        MimicMoves.pose(p, ArmPose.MIMIC_PASS, 22);
        int colour = MimicColors.index(it.what.power().getPath());
        MimicMoves.show(p, Piece.MIMIC_LENT, chest(it.from, 1), heart(p, 1), colour, p, p.getId());
        Casts.start(new Copies.Later(p, 6, () -> MimicMoves.show(p, Piece.MIMIC_LENT, heart(p, 1), chest(it.to, 1), colour, p, it.to.getId())));
        MimicMoves.sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, .8F, 1.5F);
        MimicMoves.sound(p, it.to.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.4F);
        MimicMoves.tell(p, "mimicry.heroesevolved.passed", it.from.getDisplayName(), MimicryService.name(it.what.power()), it.to.getDisplayName());
        MimicMoves.tell(it.to, "mimicry.heroesevolved.lent_you", it.from.getDisplayName(), MimicryService.name(it.what.power()), PASSED / 20);
        return true;
    }

    static void forget(ServerPlayer p) { REMEMBERING.remove(p.getUUID()); FOOL.remove(p.getUUID()); }
    static void clear() { REMEMBERING.clear(); FOOL.clear(); }
}
