package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.BossRematch;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.dungeon.FreighterGeometry.*;

/**
 * The Navigator (docs/relics-and-dungeons.md): the freighter's keeper, an Endborn who steered the ship and never let go of
 * the wheel. Everything she does is a compass: a needle that stops on you, a rose with one safe point, a hold that turns
 * over. Four coils feed her ({@link CoilEntity}); break one and she reels. Her numbers are {@link FreighterGeometry}'s.
 */
public final class NavigatorEntity extends EndbornEntity implements com.jayptucker.heroesevolved.combo.TrueBlue.Struck {
    /** Her health and blows for one fighter at Power Level {@link #BASELINE}. */
    static final float HEALTH = 380;
    static final int BASELINE = 10;
    static final float BEARING_DAMAGE = 11, RAKE_DAMAGE = 9, DEADFALL_DAMAGE = 11, NORTH_DAMAGE = 17;
    /** No blow above this share of her health, and no twenty ticks above that one. */
    static final float HIT_CAP = .06F, HIT_FLOOR = 10, SECOND_CAP = .04F, NOT_A_PLAYER = 3;
    /** What gets through while a coil is lit; what a blow does while she reels or is spent; what a coil's burst takes. */
    static final float COILED = .3F, OPEN = 1.5F, BURST = .035F;
    static final double FULL = 16, NONE = 28;
    static final int REELS = 60, SPENT_FOR = 60, DIES_FOR = 80;
    /** How long True Blue leaves her reeling, and how long before it can again. */
    static final int BLUE_REELS = 130, BLUE_AGAIN = 400;
    /** Part of every blow that armour doesn't stop. */
    static final float PIERCE = .3F;
    /** A blow this heavy, landing while she aims, breaks the aim. */
    static final float BREAKS = 8;

    private enum Move { BEARING, DRIFT, DEADFALL, NORTH }

    private Run run;
    private HoldTurn hold;
    private final List<CoilEntity> coils = new ArrayList<>();
    private final BossGear.Read gear = new BossGear.Read();
    private final ArrayDeque<float[]> recent = new ArrayDeque<>();
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("dungeon.heroesevolved.navigator.bar"), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);
    /** When True Blue last burst her coils, and when it last touched her. */
    private int blueAt = -1000, blueOn = -1000;
    private int fightTicks, rest = 50, reelFor, turnIn = 200, northIn = 360, point;
    private Move last;
    private boolean second, dead;
    private float blows = 1, weight;
    private int tier;
    private List<Vec3> marks = List.of();
    private Vec3 aimFrom = Vec3.ZERO;
    /** Before the fight she stands with her back to them, and nothing reaches her ({@code reborn/ColdRoom}). */
    private boolean waits;
    /** Previews: she stands where she is and does only what {@link #show} starts. */
    boolean staged;

    public NavigatorEntity(EntityType<? extends NavigatorEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 0;
        if (!level.isClientSide) kind(Kind.NAVIGATOR);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return EndbornEntity.createAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.ARMOR, 4).add(Attributes.MOVEMENT_SPEED, .26).add(Attributes.FOLLOW_RANGE, 48);
    }
    @Override protected void registerGoals() {}

    /** Stands her at the wheel for {@code run}'s fighters, her coils lit. */
    static NavigatorEntity stand(Run run, HoldTurn hold, Vec3 at) {
        NavigatorEntity n = com.jayptucker.heroesevolved.registry.ModEntities.NAVIGATOR.get().create(run.level);
        if (n == null) return null;
        n.run = run;
        n.hold = hold;
        n.moveTo(at.x, at.y, at.z, 90, 0);
        n.setYHeadRot(90);
        run.level.addFreshEntity(n);
        n.scale(run.fighters(AFTER));
        n.setHealth(n.getMaxHealth());
        for (double[] c : COIL) {
            CoilEntity coil = CoilEntity.stand(n, run.world(c[0], FLOOR + 1, c[1]), BossScaling.lockScale(n.weight));
            if (coil != null) n.coils.add(coil);
        }
        return n;
    }

    /** Her at her wheel for a scene, and nothing more: no fight, no coils, never saved. */
    public static NavigatorEntity actor(Run run, Vec3 at) {
        NavigatorEntity n = com.jayptucker.heroesevolved.registry.ModEntities.NAVIGATOR.get().create(run.level);
        if (n == null) return null;
        n.run = run;
        n.ofScene();
        n.moveTo(at.x, at.y, at.z, -90, 0);
        n.waits(true);
        return run.level.addFreshEntity(n) ? n : null;
    }

    /** Holds her at her wheel, back turned, or lets her loose on them. */
    public void waits(boolean now) {
        waits = now;
        if (now) { turned(-90); act(Act.HELD); return; }
        act(Act.NONE);
        rest = 26;
        scale(fighters());
        setHealth(getMaxHealth());
    }
    public boolean waiting() { return waits; }

    // ------------------------------------------------------------------ the party

    /** Her health and blows for who is fighting her: raised as they come, never lowered. */
    private void scale(List<ServerPlayer> fighters) {
        if (fighters.isEmpty()) return;
        float w = BossScaling.companionWeight(fighters), sum = 0;
        for (ServerPlayer p : fighters) { float s = BossScaling.strength(p, BASELINE); w += s; sum += s; }
        tier = Math.max(tier, BossRematch.tier(fighters, BossRematch.Boss.NAVIGATOR));
        blows = BossScaling.blowScale(sum / fighters.size()) * BossRematch.blows(tier);
        if (w <= weight) return;
        weight = w;
        float share = getHealth() / getMaxHealth();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH * BossScaling.healthScale(w) * BossRematch.health(tier));
        setHealth(getMaxHealth() * share);
    }
    private List<ServerPlayer> fighters() { return run == null ? List.of() : run.fighters(AFTER); }

    /** How near whoever fought her has to be as she goes, to have beaten her with the rest: the length of the ship. */
    private static final double NEAR = 128;
    /**
     * Who has beaten her: everyone in the hold as she goes, and whoever fought her and is about. One of four who had been thrown back into her
     * doorway for the last second of it had no deed, no reward and no True Blue of it (December 25, 2026).
     */
    private List<ServerPlayer> winners(List<ServerPlayer> fighters) {
        List<ServerPlayer> out = new ArrayList<>(fighters);
        for (UUID id : run.fought())
            if (run.level.getEntity(id) instanceof ServerPlayer p && !out.contains(p) && p.isAlive() && !p.isSpectator() && p.distanceToSqr(this) < NEAR * NEAR) out.add(p);
        return out;
    }
    boolean over() { return dead; }
    public int coilsLit() { int n = 0; for (CoilEntity c : coils) if (c.lit()) n++; return n; }
    public List<CoilEntity> coils() { return coils; }
    public boolean secondHalf() { return second; }
    String describe() {
        return String.format(java.util.Locale.ROOT, "The Navigator: %.0f of %.0f health, %d coils lit, %s%s, rematch tier %d. %s", getHealth(), getMaxHealth(), coilsLit(),
                act().name().toLowerCase(java.util.Locale.ROOT), hold != null && hold.over() ? ", the hold turned over" : "", tier, gear.describe(fighters()));
    }

    // ------------------------------------------------------------------ every tick

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (run == null) { discard(); return; }
        if (waits) { getNavigation().stop(); return; }
        fightTicks++;
        List<ServerPlayer> fighters = fighters();
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!fighters.contains(p)) bar.removePlayer(p);
        for (ServerPlayer p : fighters) bar.addPlayer(p);
        bar.setProgress(Math.clamp(getHealth() / getMaxHealth(), 0, 1));
        gear.tick(fightTicks);
        if (act() == Act.DYING) { dying(fighters); return; }
        if (fighters.isEmpty()) {
            getNavigation().stop();
            // Alone, she mends: a fight left half done starts whole.
            if (fightTicks % 20 == 0) heal(getMaxHealth() * .05F);
            return;
        }
        if (fightTicks % 40 == 0) scale(fighters);
        if (!second && getHealth() <= getMaxHealth() / 2) half();
        hold.tick();
        if (second && !staged && --turnIn <= 0 && !hold.busy() && act() != Act.NORTH) { hold.warn(TURNED); turnIn = TURNED + 420; }
        LivingEntity target = nearest(fighters);
        setTarget(target);
        switch (act()) {
            case REEL -> { getNavigation().stop(); if (--reelFor <= 0) { act(Act.NONE); rest = 20; } }
            case SPENT -> { getNavigation().stop(); if (actTicks >= SPENT_FOR) { act(Act.NONE); rest = 16; } }
            case FOLD -> { getNavigation().stop(); face(target); if (actTicks >= DRIFT_OPENS) through(target); }
            case RAKE -> {
                getNavigation().stop();
                if (actTicks < RAKE_LANDS - 3) face(target);
                if (actTicks == RAKE_LANDS) rake(RAKE_REACH, RAKE_DAMAGE);
                if (actTicks >= RAKE_LANDS + 10) done(26);
            }
            case BEARING -> { getNavigation().stop(); if (actTicks == BEARING_STRIKES) bearing(); if (actTicks >= BEARING_STRIKES + 14) done(24); }
            case DEADFALL -> { getNavigation().stop(); if (actTicks == DEADFALL_LANDS) deadfall(); if (actTicks >= DEADFALL_LANDS + 10) done(22); }
            case NORTH -> { getNavigation().stop(); if (actTicks == NORTH_STRIKES) { north(); act(Act.SPENT); } }
            default -> {
                if (northIn > 0) northIn--;
                if (staged) { getNavigation().stop(); face(target); return; }
                if (distanceTo(target) > 4 && !hold.over()) getNavigation().moveTo(target, 1); else getNavigation().stop();
                getLookControl().setLookAt(target, 40, 40);
                if (--rest <= 0) choose(fighters, target);
            }
        }
    }
    private LivingEntity nearest(List<ServerPlayer> fighters) {
        LivingEntity best = fighters.getFirst();
        for (ServerPlayer p : fighters) if (p.distanceToSqr(this) < best.distanceToSqr(this)) best = p;
        return best;
    }
    private void done(int rests) { act(Act.NONE); rest = Math.round(rests * (second ? .7F : 1)); }

    /** Never the same twice running; True North when it is due and the hold is the right way up. */
    private void choose(List<ServerPlayer> fighters, LivingEntity target) {
        if (northIn <= 0 && !hold.busy() && turnIn > NORTH_STRIKES + 20) { start(Move.NORTH, fighters, target); return; }
        List<Move> may = new ArrayList<>(List.of(Move.BEARING, Move.DEADFALL));
        // She can't stand on a ceiling: while the hold is over she fights from where she is.
        if (!hold.busy()) may.add(Move.DRIFT);
        may.remove(last);
        start(may.get(random.nextInt(may.size())), fighters, target);
    }

    void start(Move move, List<ServerPlayer> fighters, LivingEntity target) {
        ServerLevel level = run.level;
        last = move;
        face(target);
        switch (move) {
            case BEARING -> {
                act(Act.BEARING);
                aimFrom = position();
                Vec3 to = target.position().subtract(aimFrom);
                double yaw = Math.atan2(to.z, to.x);
                List<Vec3> ends = new ArrayList<>();
                for (int i = second ? -1 : 0; i <= (second ? 1 : 0); i++)
                    ends.add(aimFrom.add(Math.cos(yaw + i * .42) * BEARING_REACH, 0, Math.sin(yaw + i * .42) * BEARING_REACH));
                marks = ends;
                // Drawn on whichever floor her foe is standing on: the ceiling too, while the hold is over.
                double y = hold.over() ? run.corner.getY() + 15 : run.corner.getY() + FLOOR + 1;
                for (Vec3 end : ends) {
                    SetPiecePayload.sendSeeded(level, Piece.NAV_BEARING, new Vec3(aimFrom.x, y, aimFrom.z), new Vec3(end.x, y, end.z), (float) BEARING_HALF, this, 0, hold.over() ? 1 : 0);
                    Telegraphs.lane(level, aimFrom, end, BEARING_HALF, BEARING_STRIKES);
                }
                playSound(SoundEvents.LODESTONE_COMPASS_LOCK, 2, .7F);
            }
            case DRIFT -> {
                Vec3 to = beside(target, 2.1);
                if (to == null) { start(Move.BEARING, fighters, target); return; }
                fold(to, DRIFT_OPENS);
            }
            case DEADFALL -> {
                act(Act.DEADFALL);
                List<Vec3> spots = new ArrayList<>();
                for (ServerPlayer p : fighters) {
                    // On whichever deck they are standing: the ceiling, while the hold is over.
                    spots.add(p.position().add(0, hold.over() ? p.getBbHeight() : 0, 0));
                    // The second half throws one more, where they would run to.
                    if (second) spots.add(p.position().add(0, hold.over() ? p.getBbHeight() : 0, 0).add(p.getDeltaMovement().multiply(14, 0, 14)).add((random.nextDouble() - .5) * 5, 0, (random.nextDouble() - .5) * 5));
                }
                marks = spots;
                for (Vec3 at : spots) {
                    SetPiecePayload.sendSeeded(level, Piece.NAV_DEADFALL, at, new Vec3(at.x, run.corner.getY() + (hold.over() ? FLOOR + 1 : 15), at.z), (float) DEADFALL_RADIUS, this, 0, random.nextInt(1000));
                    Telegraphs.circle(level, at, DEADFALL_RADIUS, DEADFALL_LANDS);
                }
                playSound(SoundEvents.CHAIN_BREAK, 2.4F, .5F);
            }
            case NORTH -> {
                act(Act.NORTH);
                northIn = 560;
                point = random.nextInt(POINTS);
                Vec3 middle = run.world(ROSE_X, FLOOR + 1, ROSE_Z);
                SetPiecePayload.sendSeeded(level, Piece.NAV_NORTH, middle, middle, 1, this, 0, point);
                Telegraphs.area(level, middle, 15, spot -> point(spot.x - middle.x, spot.z - middle.z) != point, NORTH_STRIKES);
                level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.HOSTILE, 3, .5F);
            }
        }
    }

    private void through(LivingEntity target) {
        Vec3 to = foldSpot();
        if (to != null) go(to);
        face(target);
        act(Act.RAKE);
        playSound(SoundEvents.ENDERMAN_SCREAM, 1, .8F);
    }

    // ------------------------------------------------------------------ what lands

    private void bearing() {
        for (Vec3 end : marks) {
            Vec3 along = end.subtract(aimFrom).normalize();
            for (ServerPlayer p : fighters()) {
                Vec3 to = p.position().subtract(aimFrom);
                double k = to.x * along.x + to.z * along.z;
                if (k < 0 || k > BEARING_REACH || Math.abs(to.x * along.z - to.z * along.x) > BEARING_HALF + p.getBbWidth() / 2) continue;
                blow(p, BEARING_DAMAGE);
                p.push(along.x * .7, .2, along.z * .7);
                p.hurtMarked = true;
            }
        }
        playSound(SoundEvents.TRIDENT_THUNDER.value(), 1, 1.7F);
        CameraShakePayload.sendAround(run.level, position(), 24, .4F, 6);
    }
    private void deadfall() {
        for (Vec3 at : marks) {
            for (ServerPlayer p : fighters()) if (flat(p.position().subtract(at)) <= DEADFALL_RADIUS && Math.abs(p.getY() - at.y) < 3) blow(p, DEADFALL_DAMAGE);
            run.level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.2F, .5F);
        }
        CameraShakePayload.sendAround(run.level, run.world(ROSE_X, FLOOR + 1, ROSE_Z), 24, .5F, 8);
    }
    private void north() {
        Vec3 middle = run.world(ROSE_X, FLOOR + 1, ROSE_Z);
        for (ServerPlayer p : fighters())
            if (point(p.getX() - middle.x, p.getZ() - middle.z) != point) { blow(p, NORTH_DAMAGE); p.push(0, .5, 0); p.hurtMarked = true; }
        run.level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 3, 1.4F);
        CameraShakePayload.sendAround(run.level, middle, 26, .7F, 12);
    }

    /** Every blow of hers: for the party's strength, wins and hearts, part of it past armour. */
    private boolean blow(LivingEntity e, float damage) {
        damage *= blows * BossGear.hearts(e);
        e.invulnerableTime = 0;
        boolean landed = e.hurt(damageSources().mobAttack(this), damage * (1 - PIERCE));
        if (landed && e.isAlive()) { e.invulnerableTime = 0; e.hurt(damageSources().indirectMagic(this, this), damage * PIERCE); }
        return landed;
    }
    @Override protected boolean strike(LivingEntity e, float damage) { return blow(e, damage); }
    @Override protected boolean foe(Entity e) { return e instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator(); }

    // ------------------------------------------------------------------ her coils, her second half

    void coilBroke(CoilEntity coil, ServerPlayer by) {
        if (act() == Act.DYING) return;
        setHealth(Math.max(1, getHealth() - getMaxHealth() * BURST));
        reel(REELS);
        SetPiecePayload.sendSeeded(run.level, Piece.NAV_THREAD, coil.aimPoint(), getBoundingBox().getCenter(), 1, this, 0, 1);
        if (coilsLit() == 0) for (ServerPlayer p : fighters()) p.displayClientMessage(Component.translatable("dungeon.heroesevolved.navigator.coils_out"), true);
    }
    /**
     * Aurora and Sunborn, hand in hand ({@code combo/TrueBlue}): whatever coils are lit all burst at once, and she reels for longer
     * than anything else makes her. It is never what ends her: that is somebody's own blow.
     */
    @Override public void trueBlue(ServerPlayer aurora, ServerPlayer sunborn) {
        if (waits || run == null || act() == Act.DYING) return;
        blueOn = fightTicks;
        if (fightTicks - blueAt < BLUE_AGAIN) return;
        blueAt = fightTicks;
        for (CoilEntity c : coils) c.bursts(aurora);
        marks = List.of();
        reel(BLUE_REELS);
        northIn = Math.max(northIn, BLUE_REELS + 40);
        for (ServerPlayer p : fighters()) p.displayClientMessage(Component.translatable("dungeon.heroesevolved.navigator.blue").withStyle(net.minecraft.ChatFormatting.AQUA), true);
    }
    /** The two of them, if they are both here: they are told what she is afraid of. */
    private void afraid(List<ServerPlayer> fighters) {
        for (ServerPlayer a : fighters) for (ServerPlayer b : fighters) {
            if (com.jayptucker.heroesevolved.combo.TrueBlue.match(a, b) == null || !com.jayptucker.heroesevolved.combat.PowerCombos.wields(a, com.jayptucker.heroesevolved.newpower.NewPowers.AURORA)) continue;
            for (ServerPlayer p : fighters) p.sendSystemMessage(Component.translatable("dungeon.heroesevolved.navigator.afraid", a.getDisplayName(), b.getDisplayName()).withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC));
            for (ServerPlayer p : List.of(a, b)) p.displayClientMessage(Component.translatable("dungeon.heroesevolved.navigator.afraid.how", Component.keybind("key.heroesevolved.combo")).withStyle(net.minecraft.ChatFormatting.AQUA), true);
            return;
        }
    }
    private void reel(int ticks) {
        act(Act.REEL);
        reelFor = ticks;
        getNavigation().stop();
        playSound(SoundEvents.ENDERMAN_DEATH, 1.6F, .8F);
    }
    private void half() {
        second = true;
        turnIn = 60;
        int lit = 0;
        for (CoilEntity c : coils) if (!c.lit() && lit < 2) { c.light(); lit++; }
        act(Act.NONE);
        rest = 40;
        bar.setColor(BossEvent.BossBarColor.PURPLE);
        bar.setName(Component.translatable("dungeon.heroesevolved.navigator.bar.second"));
        SetPiecePayload.sendSeeded(run.level, Piece.NAV_PHASE, position(), position(), 1, this, 0, 0);
        playSound(SoundEvents.ENDERMAN_SCREAM, 3, .5F);
        CameraShakePayload.sendAround(run.level, position(), 26, .6F, 14);
        for (ServerPlayer p : fighters()) {
            Vec3 away = p.position().subtract(position());
            double d = Math.max(.6, flat(away));
            if (d < 7) { p.push(away.x / d * 1.1, .35, away.z / d * 1.1); p.hurtMarked = true; }
        }
        afraid(fighters());
    }

    // ------------------------------------------------------------------ being hit

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0) return false;
        if (BossGear.unstoppable(source)) {
            if (run == null) return super.hurt(source, amount);
            if (act() != Act.DYING) die();
            return true;
        }
        if (act() == Act.DYING || run == null || waits) return false;
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                || source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING)) return false;
        float raw = amount;
        boolean player = source.getEntity() instanceof Player || source.getEntity() instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity;
        if (reeling()) amount *= OPEN;
        else if (coilsLit() > 0) {
            amount *= COILED;
            if (fightTicks % 4 == 0) for (CoilEntity c : coils) if (c.lit()) SetPiecePayload.sendSeeded(run.level, Piece.NAV_THREAD, c.aimPoint(), getBoundingBox().getCenter(), 1, this, 0, 0);
        }
        if (!player) amount = Math.min(amount, NOT_A_PLAYER);
        if (source.getEntity() != null) {
            double d = source.getEntity().distanceTo(this);
            if (d > FULL) amount *= (float) Math.max(0, 1 - (d - FULL) / (NONE - FULL));
        }
        if (BossLocks.plain(source)) gear.plainBlow(fightTicks, amount, getMaxHealth() * SECOND_CAP);
        float cap = gear.cap(source);
        amount = Math.min(amount, Math.max(HIT_FLOOR * cap, getMaxHealth() * HIT_CAP * cap));
        while (!recent.isEmpty() && fightTicks - recent.peekFirst()[0] >= 20) recent.removeFirst();
        float sum = 0;
        for (float[] r : recent) sum += r[1];
        if (!recent.isEmpty()) amount = Math.min(amount, getMaxHealth() * SECOND_CAP * cap - sum);
        if (amount <= 0) return false;
        boolean last = amount >= getHealth();
        if (last && fightTicks - blueOn <= 1) { last = false; amount = getHealth() - 1; if (amount <= 0) return false; }
        if (last) amount = Math.max(0, getHealth() - 1);
        invulnerableTime = 0;
        if (amount > 0 && !super.hurt(source, amount)) return false;
        recent.addLast(new float[]{fightTicks, amount});
        if (last) die();
        else if (raw >= BREAKS && (act() == Act.BEARING && actTicks < BEARING_STRIKES || act() == Act.DEADFALL && actTicks < DEADFALL_LANDS)) {
            marks = List.of();
            reel(24);
        }
        return true;
    }

    // ------------------------------------------------------------------ how it ends

    private void die() {
        setHealth(1);
        act(Act.DYING);
        getNavigation().stop();
        hold.stop();
        marks = List.of();
        for (CoilEntity c : coils) c.discard();
        playSound(SoundEvents.ENDERMAN_DEATH, 3, .4F);
        SetPiecePayload.sendSeeded(run.level, Piece.NAV_DEATH, position(), position().add(0, getBbHeight(), 0), 1, this, 0, 0);
    }
    private void dying(List<ServerPlayer> fighters) {
        getNavigation().stop();
        setHealth(1);
        if (actTicks % 12 == 0) playSound(SoundEvents.LODESTONE_COMPASS_LOCK, 2, .5F + actTicks / 80F);
        if (actTicks < DIES_FOR) return;
        dead = true;
        bar.removeAllPlayers();
        Freighter.beaten(run, position(), winners(fighters));
        discard();
    }
    @Override public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        if (hold != null && !level().isClientSide) hold.stop();
        for (CoilEntity c : List.copyOf(coils)) c.discard();
        super.remove(reason);
    }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean wet() { return super.wet(); }

    /** Tests and previews: starts a move by its name against {@code target}. */
    public void show(String move, LivingEntity target) { start(Move.valueOf(move.toUpperCase(java.util.Locale.ROOT)), fighters(), target); }
    /** The point True North is stopping on. */
    int northPoint() { return point; }
}
