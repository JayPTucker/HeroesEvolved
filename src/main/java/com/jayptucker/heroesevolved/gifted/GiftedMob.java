package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.GiftedMobPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One gifted mob while it is loaded: whom it is fighting, what it is winding up, what it has done lately. Its gift
 * itself is saved on the mob ({@link Gift}); this is only the moment-to-moment state, made fresh when it loads.
 * <p>
 * Every move is read before it lands (the Cataclysm rule): a windup with a pose, a telegraph and a sound, and a heavy
 * enough blow during it breaks the cast and staggers it. Epic and Mythic mobs turn "unbound" at half health: a burst, a
 * roar, faster casting, their signature move and followers.
 */
public final class GiftedMob {
    /** Flags the client draws from. */
    public static final int EVIL = 1, CASTING = 2, UNBOUND = 4, SPENT = 8, BOSS = 16, STAGGERED = 32,
            DAMPENED = 64, WARDED = 128, BREAKING = 256, OPEN = 512, FALLEN = 1024, GUARDED = 2048;

    final Mob mob;
    Gift gift;
    MobMoves.Move casting;
    int castTicks;
    /** This cast's windup: the move's, stretched for weaker fighters and kept above the telegraph floors. */
    int castWindup;
    UUID castTarget;
    private final Map<String, Integer> cooldowns = new HashMap<>();
    int readyAt;
    private Vec3 mark;
    UUID pinned, held;
    int pinnedUntil, heldUntil;
    Vec3 heldAt;
    UUID flurryTarget;
    int flurryLeft, flurryNext;
    float flurryDamage;
    boolean unbound;
    int spentUntil, staggerUntil, lastCombat = -1000, lastDamaged = -1000;
    /** Empathic Mimicry: the power it copied from whoever it is fighting. */
    ResourceLocation copied;
    UUID copiedFrom;
    private final List<Later> later = new ArrayList<>();
    ServerBossEvent bar;
    private int sentFlags = -1, sentPose = -1, sentPower = -1, sentWard = -1;
    /** Shapeshifting's Apex Form: grown until then. */
    int grownUntil;
    /**
     * Directed: something else picks its moves and calls {@link #start} ({@code story/sylar/SylarDuel}: Sylar reaching
     * for whichever power he wants). It never chooses or walks in on its own, and is never unbound by its wounds.
     * {@code reaching} is the power of the move it last started, which its colour, bar and casts then show.
     */
    boolean directed;
    ResourceLocation reaching;
    /** A renegade's fight: phases, ward, caps and leash ({@link RenegadeFight}); null for every other gift. */
    final RenegadeFight fight;
    /** How a hostile one moves: into range for the move it wants, round its foe, out of a stall (a renegade, a sword when nullified); or null. */
    final RenegadeWits wits;
    /** What a hostile one that isn't a renegade does about a blow ({@link Guards}); null for the rest. */
    final @org.jetbrains.annotations.Nullable Guards guard;
    /** The move it did last. */
    String lastMove = "";
    private boolean wasDampened;

    private record Later(int at, Runnable run) {}

    GiftedMob(Mob mob, Gift gift) {
        this.mob = mob;
        this.gift = gift;
        this.readyAt = mob.tickCount + 40;
        this.fight = RenegadeFight.applies(gift) ? new RenegadeFight(this) : null;
        this.wits = fight != null || fights(mob, gift) ? new RenegadeWits(this) : null;
        this.guard = wits != null && fight == null ? new Guards(this) : null;
        if (guard != null) mob.goalSelector.addGoal(-1, new RenegadeWits.Holding(this));
    }

    /** Whether it stands and fights with its power: a monster or a raider with a hostile one. Villagers, companions and Sylar have their own ways. */
    private static boolean fights(Mob mob, Gift gift) {
        return gift.evil() && gift.origin() != Gift.Origin.COLLECTOR && !(mob instanceof AbstractVillager)
                && !(mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity) && !(mob instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity);
    }
    /** Whether its power has the body now, so its own kind's habits wait: casting, reeling, guarding, or getting into place for a move. */
    public boolean holding() { return casting != null || staggered() || wits != null && wits.holding || guard != null && guard.stands(); }

    /** Its renegade fight, or null. */
    public RenegadeFight fight() { return fight; }

    public Mob mob() { return mob; }
    public Gift gift() { return gift; }
    public boolean evil() { return gift.evil(); }
    public ServerLevel level() { return (ServerLevel) mob.level(); }
    public int now() { return mob.tickCount; }
    public boolean unbound() { return unbound; }
    public boolean casting() { return casting != null; }
    public String castingId() { return casting == null ? "" : casting.id(); }

    // ------------------------------------------------------------------
    // What moves hand back to the mob
    // ------------------------------------------------------------------

    void mark(Vec3 at) {
        mark = at;
        // A hostile gift's marked spot is a warning for the players' side (combat/Telegraphs): Peter steps out of it.
        if (casting == null || !evil()) return;
        int left = Math.max(1, castWindup - castTicks);
        double[] lane = GiftGeometry.laned(casting.id());
        if (lane != null) {
            Vec3 from = mob.position(), end = lane[1] > 0 ? from.add(MobMoves.flat(at.subtract(from)).scale(lane[1])) : at;
            com.jayptucker.heroesevolved.combat.Telegraphs.lane(level(), from, end, lane[0], left);
        } else com.jayptucker.heroesevolved.combat.Telegraphs.circle(level(), at, GiftGeometry.marked(casting.id()), left);
    }
    Vec3 mark() { return mark != null ? mark : mob.position(); }

    void pin(LivingEntity target, int ticks) { pinned = target.getUUID(); pinnedUntil = now() + ticks; }

    void hold(LivingEntity target, int ticks) { held = target.getUUID(); heldAt = target.position(); heldUntil = now() + ticks; }

    void flurry(LivingEntity target, int blows, float damage) {
        flurryTarget = target.getUUID(); flurryLeft = blows; flurryNext = now(); flurryDamage = damage;
    }

    void later(int ticks, Runnable run) { later.add(new Later(now() + ticks, run)); }

    /** Worn out after a signature move: it takes more damage for a while (the window to punish it). */
    void spent(int ticks) { spentUntil = now() + ticks; sync(); }

    public boolean spentNow() { return spentUntil > now(); }
    public boolean staggered() { return staggerUntil > now(); }

    /**
     * It falters: any windup breaks and it reels for {@code ticks}, standing still (a renegade near the end of its
     * strength, {@code Renegades}). A longer stagger already under way is kept. A renegade that drew a sword with its
     * power off lets it go: nothing else would until the stagger passed ({@link RenegadeWits#nullified} waits it out).
     */
    public void falter(int ticks) {
        if (casting != null) cancelCast(true);
        if (wits != null) wits.sheathe();
        if (guard != null) guard.drop();
        staggerUntil = Math.max(staggerUntil, now() + ticks);
        standStill();
        sync();
    }

    /**
     * Stops its feet: the path and the strafe. Stopping the path alone left a renegade that had been circling sliding
     * sideways out of a crouching player's reach (RenegadeWits sets the move control's strafe, and vanilla only lets the
     * sideways input decay by 2% a tick), so a faltering renegade or a dazed Company asset could never be reached.
     */
    void standStill() {
        mob.getNavigation().stop();
        mob.getMoveControl().strafe(0, 0);
        mob.setXxa(0);
        mob.setZza(0);
    }

    /** The damage multiplier for its moves: its rarity, the world's difficulty, more when unbound. */
    float strength() {
        float difficulty = switch (mob.level().getDifficulty()) { case PEACEFUL, EASY -> .75F; case HARD -> 1.25F; default -> 1F; };
        return gift.rarity().damage * difficulty * (unbound ? 1.15F : 1) * (fight != null ? fight.blows() : 1);
    }

    /** The power its moves come from now (what a boss's lock asks of its blows: {@code combat/BossLocks.hitFactor}). */
    public ResourceLocation power() { return movePower(); }

    /** The power its moves come from now: its own, or (a mimic) whatever it copied from its foe. */
    ResourceLocation movePower() {
        if (reaching != null) return reaching;
        return gift.power().equals(ModAbilities.MIMICRY_ID) ? (copied != null ? copied : ModAbilities.TELEKINESIS_ID) : gift.power();
    }

    // ------------------------------------------------------------------
    // Ticking
    // ------------------------------------------------------------------

    void tick() {
        if (!com.jayptucker.heroesevolved.time.TemporalMobTime.advances(mob)) return;
        com.jayptucker.heroesevolved.time.TemporalMobTime.acting(mob, inTime);
    }

    /** Made once, not a new method reference every tick. */
    private final Runnable inTime = this::tickInTime;

    private void tickInTime() {
        int now = now();
        if (wits != null && fight == null) wits.letGo();
        // Dampened (a Nullifier round, a field, a Suppressor's quiet): all of its power stops at once, not only its next
        // cast (Trello, December 2026: a renegade's hold, flurry and a move's later steps went on through a round).
        boolean dampened = com.jayptucker.heroesevolved.dampener.Dampening.dampened(mob);
        // Peter and Claire hear Sylar out (endgame/Reveal): their gifts find a foe by themselves, and went on at him all through his reveal
        // (the user, December 28, 2026).
        boolean listens = mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c && com.jayptucker.heroesevolved.endgame.EndBattle.revealing(c);
        if (dampened || listens) quiet(!listens);
        else {
            runLater(now);
            tickPin(now);
            tickHold(now);
            tickFlurry(now);
        }
        if (grownUntil > 0 && now >= grownUntil) { grownUntil = 0; MobMoves.shrink(mob); }
        passives(now, dampened);
        if (now % 40 == 0) party(now);
        // A hostile gift on the move leaves a trail players can follow (trace/Traces).
        if (gift.evil() && now % 100 == 0) com.jayptucker.heroesevolved.trace.Traces.trail(mob, gift);
        // A lookout shouts when monsters come near, fighting or not (village/GiftedWork).
        if (mob instanceof Villager v && !gift.evil() && now % 40 == 0) com.jayptucker.heroesevolved.village.GiftedWork.alarm(v, gift.power(), gift.home());
        if (now % 10 == 0) { tickBar(); sync(); }
        // A Nullifier round shows at once: the sigil greys and stills, the ward falls (GiftArt).
        if (dampened != wasDampened) { wasDampened = dampened; sync(); }
        if (dampened) {
            if (fight != null) fight.tick(now, null, true);
            // Nullified, a renegade isn't helpless: a sword, or its heels (Trello #290).
            if (fight != null && !GuardianDown.down(mob) && !com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(mob)
                    && !com.jayptucker.heroesevolved.time.TimeStopService.isStopped(mob) && !staggered() && !Mercy.returning(mob)) wits.nullified(target());
            return;
        }
        if (wits != null) wits.restored();
        if (listens || GuardianDown.down(mob)) return;
        // Peter or Claire asleep in their bed: they wake themselves when a foe comes near (story/companion).
        if (mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity && mob.isSleeping()) return;
        if (com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(mob) || com.jayptucker.heroesevolved.time.TimeStopService.isStopped(mob)) return;
        if (staggered()) { standStill(); return; }
        // It is a bolt of lightning on its way somewhere: nothing else until there is a body again.
        if (MobBolt.riding(mob)) return;
        if (guard != null) guard.tick(now);
        if (fight == null && gift.rarity().boss() && !unbound && !directed && mob.getHealth() <= mob.getMaxHealth() / 2) unbind();
        // A courier in the air (or away over the horizon) has the post to deliver, not a fight.
        LivingEntity target = mob.getTags().contains(com.jayptucker.heroesevolved.village.GiftedWork.COURIER_TAG) ? null : target();
        if (fight != null) {
            fight.tick(now, target, false);
            if (fight.leashed()) target = null;
        }
        if (casting != null) { tickCast(); return; }
        // Peter mends a hurt friend with Claire's healing, his own, in a fight or out of one (story/companion/PeterPick).
        if (mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c && !directed && now >= readyAt
                && com.jayptucker.heroesevolved.story.companion.PeterPick.mend(c, this)) return;
        if (target == null) { idle(now); return; }
        lastCombat = now;
        if (gift.power().equals(ModAbilities.MIMICRY_ID)) copy(target);
        if (directed || guard != null && guard.stands()) return;
        // Bound in Aurora's Ribbons with Short Circuit, its gift doesn't answer it yet.
        if (now >= readyAt && !com.jayptucker.heroesevolved.aurora.Ribbons.shorted(mob)) choose(target);
        // A renegade has no weapon (Renegades.disarm): it walks to where its gift reaches.
        if (casting == null && wits != null) { if (fight != null || wits.wants(target)) wits.position(target); }
        else if (casting == null && (gift.origin() == Gift.Origin.RENEGADE || gift.origin() == Gift.Origin.ASSET)) close(target);
    }

    private void runLater(int now) {
        if (later.isEmpty()) return;
        List<Later> due = new ArrayList<>();
        for (Iterator<Later> it = later.iterator(); it.hasNext(); ) {
            Later l = it.next();
            if (now >= l.at) { due.add(l); it.remove(); }
        }
        for (Later l : due) {
            try { l.run.run(); } catch (RuntimeException e) { com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.warn("Gifted move step failed", e); }
        }
    }

    /** Its extra health for the players fighting it, now (0: none). */
    float party;
    private static final ResourceLocation PARTY = ResourceLocation.fromNamespaceAndPath(com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, "gifted_party");
    /** Each player past the first who fights it adds half its health again, up to three times in all. */
    public static final float PARTY_EACH = 0.5F, PARTY_MOST = 2.0F;

    public float party() { return party; }

    /**
     * A hostile gift grows with the players fighting it (within 32 blocks, while the fight is on), keeping its share of
     * health, and never shrinks mid-fight; a while after the fight it is itself again. A guardian doesn't: it fights for
     * the players, not against them.
     */
    private void party(int now) {
        // A renegade (RenegadeFight) and the duel's Sylar (SylarDuel.begin) scale by their fighters' powers and levels.
        if (!gift.evil() || fight != null || gift.origin() == Gift.Origin.COLLECTOR) return;
        boolean fighting = now - lastCombat < 200 || now - lastDamaged < 200;
        float want = party;
        if (fighting) {
            int n = 0;
            for (ServerPlayer p : near(32)) if (!p.isCreative() && !p.isSpectator() && p.isAlive()) n++;
            want = Math.max(party, Math.min(PARTY_MOST, PARTY_EACH * Math.max(0, n - 1)));
        } else if (now - lastCombat > 600 && now - lastDamaged > 600) want = 0;
        if (want == party) return;
        var health = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (health == null) return;
        float share = mob.getHealth() / mob.getMaxHealth();
        party = want;
        if (want <= 0) health.removeModifier(PARTY);
        else health.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(PARTY, want,
                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mob.setHealth(Math.max(1, share * mob.getMaxHealth()));
    }

    private void passives(int now, boolean dampened) {
        // Nothing heals while it reels or while someone is reaching the person inside: a renegade set at a quarter of its
        // health by nobody's blow counted as out of combat and healed past Mercy's line (30%) a minute into the reach,
        // which then slipped away under the crouching player (it failed CI, December 2026).
        if (staggered() || Mercy.reach(mob) > 0) return;
        // Regeneration heals as it fights (not while dampened); everyone else heals once the fight has been over a while
        // (or, for a renegade, once it has walked home), so leaving and coming back doesn't win a fight.
        if (!dampened && gift.power().equals(ModAbilities.REGENERATION_ID) && now % 30 == 0 && mob.getHealth() < mob.getMaxHealth()) {
            mob.heal(1 + gift.rarity().ordinal() * .5F);
            if (now % 120 == 0) AbilityEffects.send(level(), Kind.REGEN_MEND, mob.position(), mob.getEyePosition(), .8);
        }
        if (now - lastCombat > 200 && now - lastDamaged > 200 && now % 10 == 0) {
            // A renegade heals only back to the line of the phase it is in, and its ward grows back.
            float top = fight != null ? fight.healTop() * mob.getMaxHealth() : mob.getMaxHealth();
            if (mob.getHealth() < top) mob.heal(Math.min(1, top - mob.getHealth()));
            if (fight != null) fight.regrow();
        }
    }

    /** No foe in sight: a renegade walks home; anyone else does whatever it was doing. */
    private void idle(int now) {
        // A villager whose gift is good works for their village with it (village/GiftedWork).
        if (mob instanceof Villager v && !gift.evil()) { com.jayptucker.heroesevolved.village.GiftedWork.tick(v, gift.power(), gift.home()); return; }
        net.minecraft.core.BlockPos home = fight != null ? fight.anchor() : gift.home();
        if (home == null || mob instanceof Villager || now % 40 != 0) return;
        if (mob.blockPosition().distSqr(home) > 28 * 28) mob.getNavigation().moveTo(home.getX() + .5, home.getY(), home.getZ() + .5, 1.0);
    }

    // ------------------------------------------------------------------
    // Whom it fights
    // ------------------------------------------------------------------

    /** Its foe now: the mob's own target if it is a foe, otherwise the nearest foe it can see. */
    LivingEntity target() {
        LivingEntity own = mob instanceof AbstractVillager ? null : mob.getTarget();
        if (own != null && wits != null && wits.shuns(own)) own = null;
        if (own != null && !MobMoves.foe(this, own)) {
            // A renegade between kills leaves the villagers be; its own AI would chase them anyway.
            if (own instanceof AbstractVillager) mob.setTarget(null);
            own = null;
        }
        if (own != null && own.distanceToSqr(mob) <= 28 * 28) return own;
        double reach = evil() ? 20 : 16;
        // The search (a box of creatures and a line of sight to each foe in it) ran every tick for every gifted mob with
        // no foe of its own, which a village's guardians never have (December 2026 performance audit): it now runs
        // every few of the mob's own ticks, and what it found is kept between while it is still a foe in reach.
        int now = now();
        LivingEntity best;
        if (now - soughtAt < SEEK_TICKS && (sought == null || stillFoe(sought, reach))) best = sought;
        else {
            best = null;
            double bestScore = Double.MAX_VALUE;
            for (LivingEntity t : mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(reach),
                    t -> MobMoves.foe(this, t) && (wits == null || !wits.shuns(t)) && mob.hasLineOfSight(t))) {
                // Players first, for anyone hostile; guardians go for whatever is closest to their village's people.
                double score = mob.distanceToSqr(t) - (evil() && t instanceof Player ? 400 : 0);
                if (score < bestScore) { bestScore = score; best = t; }
            }
            sought = best;
            soughtAt = now;
        }
        if (best != null && !(mob instanceof AbstractVillager) && mob.getTarget() == null) mob.setTarget(best);
        return best;
    }

    /** Mob ticks between two searches for a foe when it has none of its own. */
    static final int SEEK_TICKS = 5;
    /** What the last search found (null for nothing), and the mob tick it ran on. */
    private LivingEntity sought;
    private int soughtAt = -1000;

    /** Whether the foe a recent search found still counts: alive, here, a foe, not shunned, within reach of a search. */
    private boolean stillFoe(LivingEntity t, double reach) {
        return t.isAlive() && !t.isRemoved() && t.level() == mob.level() && t.distanceToSqr(mob) <= (reach + 2) * (reach + 2)
                && MobMoves.foe(this, t) && (wits == null || !wits.shuns(t));
    }

    /** A mimic copies the power of whoever it fights. */
    private void copy(LivingEntity target) {
        // Peter asks again each second: a lock can open or change while he fights the same foe (story/companion/PeterPick).
        // He holds a power at least five seconds unless a lock, a danger or a mend can't wait (PeterPick.choose).
        if (mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c) {
            if (target.getUUID().equals(copiedFrom) && mob.tickCount % 20 != 0) return;
            copiedFrom = target.getUUID();
            var pick = com.jayptucker.heroesevolved.story.companion.PeterPick.choose(c, target, copied);
            c.why = pick.why();
            imprint(pick.power(), pick.from());
            return;
        }
        if (target.getUUID().equals(copiedFrom)) return;
        ResourceLocation power = GiftedMobs.powerOf(target);
        if (power == null || power.equals(ModAbilities.MIMICRY_ID) || MobMoves.of(power).isEmpty()) power = ModAbilities.TELEKINESIS_ID;
        copiedFrom = target.getUUID();
        imprint(power, target);
    }

    /**
     * A mimic now casts {@code power}, copied from {@code from} (null: one it already knew, so nothing is drawn coming in):
     * the copy flies in from them, with a mirror's chime. Nothing if it holds that power already.
     */
    public void imprint(ResourceLocation power, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity from) {
        if (!gift.power().equals(ModAbilities.MIMICRY_ID)) return;
        // Peter shows whose power he holds (Jade, the thread to them), even when only who it is from changes.
        if (mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c) c.copying(power, from);
        if (power.equals(copied)) return;
        copied = power;
        net.minecraft.world.entity.Entity source = from == null ? mob : from;
        SetPiecePayload.send(level(), Piece.MIMIC_IMPRINT, source.getBoundingBox().getCenter(), mob.getBoundingBox().getCenter(),
                MimicColors.index(power.getPath()) + .99F, mob);
        level().playSound(null, mob.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1, 1.3F);
        sync();
    }

    // ------------------------------------------------------------------
    // Casting
    // ------------------------------------------------------------------

    private void choose(LivingEntity target) {
        double distance = Math.sqrt(mob.distanceToSqr(target));
        boolean sight = mob.hasLineOfSight(target);
        List<MobMoves.Move> options = new ArrayList<>();
        for (MobMoves.Move move : MobMoves.known(movePower(), gift.rarity(), unbound)) {
            if (cooldowns.getOrDefault(move.id(), 0) > now() || distance < move.minRange() || distance > move.maxRange()
                    || move.needsSight() && !sight) continue;
            options.add(move);
        }
        if (options.isEmpty()) return;
        if (fight != null) { start(rotation(options), target); return; }
        // Peter reads the fight: an area blow against a crowd, a reaching one against a flier (PeterPick.move).
        if (mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c) {
            start(com.jayptucker.heroesevolved.story.companion.PeterPick.move(c, options, target), target);
            return;
        }
        MobMoves.Move move = wits != null ? wits.now(options, target) : FightRead.pick(this, options, target);
        if (move != null) start(move, target);
    }

    /**
     * A renegade's next move: a pattern's second half if one is due, otherwise the move it has gone longest without
     * (signatures first on a tie), so a fight reads as a rotation to learn rather than dice.
     */
    private MobMoves.Move rotation(List<MobMoves.Move> options) {
        if (fight.followUp != null) {
            for (MobMoves.Move m : options) if (m.id().equals(fight.followUp)) { fight.followUp = null; return m; }
            fight.interrupted();
        }
        MobMoves.Move best = options.getFirst();
        int bestAt = Integer.MAX_VALUE;
        for (MobMoves.Move m : options) {
            int at = fight.lastUsed.getOrDefault(m.id(), -1000) - (m.signature() ? 1 : 0);
            if (at < bestAt) { bestAt = at; best = m; }
        }
        return best;
    }

    /**
     * Into reach: a renegade walks toward its foe until it is in sight and within {@link #reach}, then holds its ground
     * and watches it, so its next move can land.
     */
    private void close(LivingEntity target) {
        mob.getLookControl().setLookAt(target, 30, 30);
        if (mob.hasLineOfSight(target) && mob.distanceToSqr(target) <= reach() * reach()) { mob.getNavigation().stop(); return; }
        if (mob.getNavigation().isDone() || mob.tickCount % 10 == 0) mob.getNavigation().moveTo(target, 1.0);
    }

    /** How near a renegade comes: a little inside the shortest reach of its moves, and never nearer than 4 blocks. */
    double reach() {
        double reach = 24;
        for (MobMoves.Move move : MobMoves.known(movePower(), gift.rarity(), unbound)) reach = Math.min(reach, move.maxRange());
        return Math.max(4, reach - 2);
    }

    /** Hands its choice of moves to someone else ({@link #directed}), or takes it back. */
    public void direct(boolean on) { directed = on; if (!on) reaching = null; sync(); }

    /** Free to start a move now: not winding one up, rested, steady and with its power on. */
    public boolean ready() {
        return casting == null && now() >= readyAt && !staggered() && !com.jayptucker.heroesevolved.dampener.Dampening.dampened(mob);
    }

    /** Whether {@code id} is still cooling down. */
    public boolean cooling(String id) { return cooldowns.getOrDefault(id, 0) > now(); }

    /** Starts winding {@code move} up at {@code target} (tests and commands call it directly). */
    public void start(MobMoves.Move move, LivingEntity target) {
        if (directed) reaching = move.power();
        casting = move; castTicks = 0; castTarget = target.getUUID();
        lastMove = move.id();
        if (wits != null) wits.done();
        castWindup = windupOf(move);
        mob.getNavigation().stop();
        face(target);
        // A hostile burst from its own body warns of its ring (the cast ring GiftArt draws at its feet).
        if (evil() && GiftGeometry.around(move.id()) > 0)
            com.jayptucker.heroesevolved.combat.Telegraphs.circle(level(), mob.position(), GiftGeometry.around(move.id()), castWindup);
        try {
            move.telegraph().run(this, level(), target, strength());
        } catch (RuntimeException e) {
            com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.warn("Gifted move {} failed to start", move.id(), e);
        }
        // Peter makes the players' own gesture for the power he holds (story/companion/PeterMoves).
        if (mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c)
            com.jayptucker.heroesevolved.story.companion.PeterMoves.cast(c, move, castWindup);
        sync();
    }

    /**
     * Lets a windup go without a stagger: Peter stepping out of a marked hit ({@code story/companion/PeterMoves}). The
     * move cools half its time, as a broken one does.
     */
    public void breakOff() { cancelCast(false); }

    /** Reaction floor for any renegade's windup, and the floor for a move that marks an area (the bosses skill). */
    public static final int REACTION_FLOOR = 8, AREA_FLOOR = 12;

    /**
     * How long {@code move} winds up for this mob: as listed, or for a renegade stretched for weaker fighters
     * ({@link com.jayptucker.heroesevolved.combat.BossScaling#windupScale}) and never under the floors. A move whose
     * spot is marked on a drawn clock ({@link GiftGeometry#FIXED}) keeps its own.
     */
    int windupOf(MobMoves.Move move) {
        if (fight == null || GiftGeometry.FIXED.contains(move.id())) return move.windup();
        int w = Math.round(move.windup() * fight.windups());
        return Math.max(w, GiftGeometry.around(move.id()) > 0 ? AREA_FLOOR : REACTION_FLOOR);
    }

    /** How long to hold back a warning that takes {@code ticks} to fill, so it is full as this cast lands (a stretched windup is longer than it). */
    int wait(int ticks) { return Math.max(0, castWindup - ticks); }

    /** Runs {@code move} at {@code target} from telegraph to landing in one go (tests, previews). */
    public void land(MobMoves.Move move, LivingEntity target) {
        // Whoever's watching could do that.
        com.jayptucker.heroesevolved.mimicry.Glimpses.did(mob, move);
        float p = strength();
        move.telegraph().run(this, level(), target, p);
        move.pulse().run(this, level(), target, p);
        move.execute().run(this, level(), target, p);
    }

    private void tickCast() {
        LivingEntity target = level().getEntity(castTarget) instanceof LivingEntity t && t.isAlive() ? t
                : com.jayptucker.heroesevolved.time.TimeVeil.shadow(castTarget);
        target = com.jayptucker.heroesevolved.time.TemporalMobTime.target(mob, target);
        if (target == null) { cancelCast(false); return; }
        mob.getNavigation().stop();
        face(target);
        // Supercharged: it casts twice as fast.
        boolean surged = com.jayptucker.heroesevolved.combat.Supercharge.surged(mob);
        castTicks += surged ? 2 : 1;
        if (castTicks % 4 == 0 || surged && castTicks % 4 == 1) casting.pulse().run(this, level(), target, strength());
        if (castTicks < castWindup) return;
        MobMoves.Move move = casting;
        casting = null; castTicks = 0;
        cooldowns.put(move.id(), now() + Math.round(move.cooldown() * gift.rarity().cooldown * (unbound ? .7F : 1)));
        readyAt = now() + Math.round((move.signature() ? 50 : 36) * gift.rarity().cooldown * (unbound ? .65F : 1) * (fight != null ? fight.rest() : 1));
        if (fight != null) fight.used(move, MobMoves.known(movePower(), gift.rarity(), unbound));
        if ((!move.needsSight() || mob.hasLineOfSight(target))) {
            try {
                com.jayptucker.heroesevolved.mimicry.Glimpses.did(mob, move);
                move.execute().run(this, level(), target, strength());
            } catch (RuntimeException e) {
                com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.warn("Gifted move {} failed", move.id(), e);
            }
        }
        if (move.signature()) spent(60);
        sync();
    }

    /** Ends a windup. {@code broken}: something broke it (a heavy blow, a dampener), so it staggers and tells. */
    void cancelCast(boolean broken) {
        if (casting == null) return;
        cooldowns.put(casting.id(), now() + casting.cooldown() / 2);
        casting = null; castTicks = 0;
        readyAt = now() + 30;
        if (fight != null) fight.interrupted();
        if (broken) {
            staggerUntil = now() + 30;
            mob.getNavigation().stop();
            AbilityEffects.send(level(), Kind.PSYCHIC_IMPACT, mob.getEyePosition(), mob.getEyePosition().add(0, .5, 0), 1.2);
            level().playSound(null, mob.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.HOSTILE, 1, .7F);
        }
        sync();
    }

    void face(LivingEntity target) {
        mob.getLookControl().setLookAt(target, 60, 60);
        Vec3 to = target.position().subtract(mob.position());
        float yaw = (float) (Math.toDegrees(Math.atan2(to.z, to.x)) - 90);
        mob.setYRot(yaw); mob.setYHeadRot(yaw); mob.setYBodyRot(yaw);
    }

    /** A blow landed on it: a heavy one breaks a windup; a beaten mob turns unbound. */
    void struck(float amount, Entity attacker) {
        lastDamaged = now();
        int threshold = 6 + gift.rarity().ordinal() * 2;
        if (casting != null && amount >= threshold) {
            cancelCast(true);
            if (attacker instanceof ServerPlayer p)
                p.displayClientMessage(Component.literal("You broke " + gift.name() + "'s cast!").withStyle(ChatFormatting.YELLOW), true);
        }
    }

    // ------------------------------------------------------------------
    // Holding things
    // ------------------------------------------------------------------

    /**
     * Its power switched off: a windup breaks (it staggers), what it holds or pins is let go, a flurry stops, a move's
     * later steps are dropped, and a grown body shrinks back. ({@code broken}: or it only stops, of its own will.)
     */
    private void quiet(boolean broken) {
        if (casting != null) cancelCast(broken);
        later.clear();
        if (guard != null) guard.drop();
        pinned = null;
        held = null;
        flurryLeft = 0;
        if (grownUntil > 0) { grownUntil = 0; MobMoves.shrink(mob); }
    }

    /** Whether its power is still doing something it started: a pin, a hold, a flurry or a move's later steps. */
    boolean acting() { return pinned != null || held != null || flurryLeft > 0 || !later.isEmpty(); }

    private void tickPin(int now) {
        if (pinned == null) return;
        if (now >= pinnedUntil || !(level().getEntity(pinned) instanceof LivingEntity t) || !t.isAlive()) { pinned = null; return; }
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 3, 6, false, false, false));
        MobMoves.push(t, new Vec3(0, t.onGround() ? .12 : 0, 0));
        t.fallDistance = 0;
        if (now % 5 == 0) AbilityEffects.send(level(), Kind.TK_GRIP, MobMoves.hand(mob), t.getBoundingBox().getCenter(), .9);
    }

    private void tickHold(int now) {
        if (held == null) return;
        if (now >= heldUntil || !(level().getEntity(held) instanceof LivingEntity t) || !t.isAlive()) { held = null; return; }
        if (t.position().distanceToSqr(heldAt) > .04) {
            if (t instanceof ServerPlayer p) p.connection.teleport(heldAt.x, heldAt.y, heldAt.z, p.getYRot(), p.getXRot());
            else t.teleportTo(heldAt.x, heldAt.y, heldAt.z);
        }
        t.setDeltaMovement(Vec3.ZERO);
        t.fallDistance = 0;
    }

    private void tickFlurry(int now) {
        if (flurryLeft <= 0 || now < flurryNext) return;
        if (!(level().getEntity(flurryTarget) instanceof LivingEntity t) || !t.isAlive() || mob.distanceToSqr(t) > 25) { flurryLeft = 0; return; }
        MobMoves.hurt(this, t, flurryDamage);
        mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        AbilityEffects.send(level(), Kind.SPEED_IMPACT, mob.getEyePosition(), t.getBoundingBox().getCenter(), 1);
        flurryLeft--; flurryNext = now + 3;
    }

    // ------------------------------------------------------------------
    // Unbound: the phase change
    // ------------------------------------------------------------------

    /** Half its health gone: it stops holding back. Everyone near sees and hears it. */
    void unbind() {
        unbound = true;
        if (casting != null) cancelCast(false);
        readyAt = now() + 20;
        ServerLevel level = level();
        Vec3 at = mob.position();
        SetPiecePayload.send(level, Piece.GIFT_UNBOUND, at, at.add(0, 1, 0), MimicColors.index(movePower().getPath()) + .5F, mob);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.4F, 1.3F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.4F, .8F);
        // Its burst clears what was on it, but not a dampener round: a renegade beaten past its phase line while
        // nullified got its power straight back (December 2026), so a round held a mob for less than a player.
        MobEffectInstance round = mob.getEffect(com.jayptucker.heroesevolved.registry.ModItems.DAMPENED);
        mob.removeAllEffects();
        if (round != null) mob.addEffect(new MobEffectInstance(round));
        mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 1, false, false, false));
        for (ServerPlayer p : level.players())
            if (p.distanceToSqr(mob) <= 48 * 48)
                p.displayClientMessage(Component.literal(gift.name() + " is unbound!").withStyle(gift.rarity().color, ChatFormatting.BOLD), true);
        if (evil()) for (int i = 0; i < gift.rarity().followers; i++) follower(i);
        sync();
    }

    /** A raider who answers the unbound mob's call, and fights at its side (a touched monster calls its own kind). */
    @SuppressWarnings("unchecked")
    private void follower(int i) {
        ServerLevel level = level();
        EntityType<? extends Mob> type = gift.origin() == Gift.Origin.TOUCHED || gift.origin() == Gift.Origin.FALLEN || mob instanceof com.jayptucker.heroesevolved.dungeon.EndbornEntity ? (EntityType<? extends Mob>) mob.getType()
                : i % 2 == 0 ? EntityType.VINDICATOR : EntityType.PILLAGER;
        Mob follower = type.create(level);
        if (follower == null) return;
        double a = (i + 1) * 2.3;
        Vec3 at = mob.position().add(Math.cos(a) * 2.5, 0, Math.sin(a) * 2.5);
        if (!level.noCollision(follower, follower.getType().getDimensions().makeBoundingBox(at))) at = mob.position();
        follower.moveTo(at.x, at.y, at.z, mob.getYRot(), 0);
        follower.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        follower.getPersistentData().putBoolean(GiftedMobs.FOLLOWER, true);
        follower.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        com.jayptucker.heroesevolved.combat.MobScaling.inherit(follower, mob);
        if (mob.getTarget() != null) follower.setTarget(mob.getTarget());
        level.addFreshEntity(follower);
        AbilityEffects.send(level, Kind.TEMPORAL_BURST, at, at.add(0, 1, 0), 1.2);
    }

    // ------------------------------------------------------------------
    // Boss bar and the client's picture
    // ------------------------------------------------------------------

    /** Mini-bosses and renegades get a boss bar for players close enough to fight them. */
    private void tickBar() {
        boolean wants = gift.rarity().boss() || gift.origin() == Gift.Origin.RENEGADE || fight != null;
        if (!wants || !evil()) { if (bar != null) { bar.removeAllPlayers(); bar = null; } return; }
        if (bar == null) {
            bar = new ServerBossEvent(Component.empty(), gift.rarity().bar, BossEvent.BossBarOverlay.NOTCHED_10);
            bar.setDarkenScreen(false);
        }
        Component name = Component.literal(gift.name()).withStyle(gift.rarity().color)
                .append(Component.literal("  " + gift.rarity().title + " " + GiftNames.powerName(movePower())).withStyle(ChatFormatting.GRAY));
        String extra = Renegades.barSuffix(mob);
        if (extra != null) name = name.copy().append(Component.literal("  " + extra).withStyle(ChatFormatting.WHITE));
        if (fight != null) {
            String tag = fight.barTag();
            if (!tag.isEmpty()) name = name.copy().append(Component.literal("  " + tag).withStyle(fight.phase() >= 3 ? ChatFormatting.DARK_RED : ChatFormatting.RED, ChatFormatting.BOLD));
            bar.setColor(fight.color());
        } else if (unbound) name = name.copy().append(Component.literal("  UNBOUND").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        bar.setName(name);
        bar.setProgress(Math.clamp(mob.getHealth() / mob.getMaxHealth(), 0, 1));
        for (ServerPlayer p : List.copyOf(bar.getPlayers()))
            if (p.isRemoved() || p.level() != mob.level() || p.distanceToSqr(mob) > 56 * 56) bar.removePlayer(p);
        for (ServerPlayer p : level().players())
            if (!p.isSpectator() && p.distanceToSqr(mob) <= 48 * 48) bar.addPlayer(p);
    }

    int flags() {
        int f = 0;
        if (evil()) f |= EVIL;
        if (casting != null) f |= CASTING;
        if (unbound) f |= UNBOUND;
        if (spentNow()) f |= SPENT;
        if (gift.rarity().boss()) f |= BOSS;
        if (staggered()) f |= STAGGERED;
        if (com.jayptucker.heroesevolved.dampener.Dampening.dampened(mob)) f |= DAMPENED;
        if (fight != null && fight.warded()) f |= WARDED;
        if (fight != null && fight.phase() >= 3) f |= BREAKING;
        // A renegade with Regeneration, worn down: its neck is open to a blade (Beheading; GiftArt draws the cut line).
        if (Beheading.open(this)) f |= OPEN;
        if (gift.origin() == Gift.Origin.FALLEN) f |= FALLEN;
        if (guard != null && guard.up()) f |= GUARDED;
        return f;
    }

    /** Sends what the client draws, if it changed. */
    void sync() {
        int flags = flags(), pose = casting != null ? casting.pose().ordinal() : 0, power = MimicColors.index(movePower().getPath());
        int ward = fight != null ? fight.wardPercent() / 5 : guard != null ? guard.percent() / 5 : 0;
        if (flags == sentFlags && pose == sentPose && power == sentPower && ward == sentWard) return;
        sentFlags = flags; sentPose = pose; sentPower = power; sentWard = ward;
        PacketDistributor.sendToPlayersTrackingEntity(mob, payload());
    }

    GiftedMobPayload payload() {
        return new GiftedMobPayload(mob.getId(), MimicColors.index(movePower().getPath()), gift.rarity().ordinal(), flags(),
                casting != null ? casting.pose().ordinal() : 0, casting != null ? castWindup : 0,
                casting != null ? (float) GiftGeometry.around(casting.id()) : 0,
                fight != null ? fight.wardPercent() : guard != null ? guard.percent() : 0, fight != null ? fight.phase() : 0);
    }

    /** It is gone (dead, unloaded, cleansed): the bar comes down and the client forgets it. */
    void forget() {
        if (bar != null) { bar.removeAllPlayers(); bar = null; }
        if (mob.level() instanceof ServerLevel)
            PacketDistributor.sendToPlayersTrackingEntity(mob, GiftedMobPayload.gone(mob.getId()));
    }

    /** Players near it (for announcements). */
    List<ServerPlayer> near(double radius) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level().players()) if (!p.isSpectator() && p.distanceToSqr(mob) <= radius * radius) out.add(p);
        return out;
    }

    AABB box(double r) { return mob.getBoundingBox().inflate(r); }
}
