package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.TimeIntroPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.TimeMotion;
import com.jayptucker.heroesevolved.time.intro.FractureCity;
import com.jayptucker.heroesevolved.time.wayback.WayBack;
import com.jayptucker.heroesevolved.time.wayback.WayBackHold;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Sylar's second fight, in the frozen city of the way back ({@code docs/time-travel-plan.md}, "The fight as designed for
 * step 5"). It begins at the stab, when the film's Sylar hands over to the real one, and runs until everyone goes home.
 * One fight at a time, as there is one trip. The way back's moment ({@code time/wayback/WayBackPast}) begins it, ticks it
 * on the server tick with the travellers as they stand, and ends it.
 * <p>
 * Three places across the city ({@link FrozenCityGeometry#anchor}), locks every power answers through the one table
 * ({@link BossLocks}), the Collection's caps and windows, and his moves ({@link FrozenCityMoves}). A fighter who would die
 * kneels instead (asked through {@code Downed.downed}) until a friend lifts them; a killing blow on the holder loses the
 * hold, and with it the fight.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class FrozenCityFight {
    private FrozenCityFight() {}

    /** Why everyone went home: for the trip's line (WayBack). */
    public enum Outcome { EVERYONE_DOWN, BEATEN }
    /** Someone down on one knee: who is lifting them, how far, and when the lifter last held use on them. */
    static final class Kneel {
        final ServerPlayer player;
        final Vec3 at;
        @Nullable UUID lifter;
        int lifted, lastHelp = -1000;
        Kneel(ServerPlayer player) { this.player = player; this.at = player.position(); }
    }

    /** A slab of the city in the air: block displays moved as one (the shell's pieces, Hurl's slab, the wreckage). */
    static final class Slab {
        final List<Display.BlockDisplay> displays = new ArrayList<>();
        final List<Vec3> offsets = new ArrayList<>();
        Slab(ServerLevel level, Vec3 middle, BlockState state, int w, int h, int d) {
            for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) {
                SylarMoves.Debris display = new SylarMoves.Debris(level, state);
                Vec3 off = new Vec3(x - w / 2.0, y - h / 2.0, z - d / 2.0);
                display.setPos(middle.add(off));
                level.addFreshEntity(display);
                displays.add(display);
                offsets.add(off);
            }
        }
        void at(Vec3 middle) { for (int i = 0; i < displays.size(); i++) displays.get(i).setPos(middle.add(offsets.get(i))); }
        Vec3 middle() { return displays.isEmpty() ? Vec3.ZERO : displays.getFirst().position().subtract(offsets.getFirst()); }
        void discard() { displays.forEach(Entity::discard); displays.clear(); }
    }

    /** A slab flying from where it hung to a mark, landing with {@code land}. */
    static final class Flight {
        final Slab slab;
        final Vec3 from, to;
        final int lift, total;
        final Runnable land;
        int age;
        /** Part of the move winding up: put away with it if it is broken off. */
        boolean cast = true;
        Flight(Slab slab, Vec3 from, Vec3 to, int lift, int total, Runnable land) {
            this.slab = slab; this.from = from; this.to = to; this.lift = lift; this.total = total; this.land = land;
        }
    }

    /** One slab of hanging wreckage (phases 1 and 3): the room's own weapon, brought down on him. */
    static final class Wreck implements BossLocks.Lockable {
        final Fight fight;
        final Vec3 at;
        final Slab slab;
        float progress;
        int falling = -1;
        Wreck(Fight fight, Vec3 at, Slab slab) { this.fight = fight; this.at = at; this.slab = slab; }
        boolean hanging() { return falling < 0 && !slab.displays.isEmpty(); }
        @Override public BossLocks.Lock lock() { return hanging() ? BossLocks.Lock.ROOM_WEAPON : null; }
        @Override public Vec3 aimPoint() { return at; }
        @Override public void answered(ServerPlayer player, BossLocks.Key key) {
            progress += fight.target(FrozenCityGeometry.WRECK_SHARE) * (key.strong() ? BossLocks.STRONG_AIMED : BossLocks.GOOD_AIMED);
            fight.level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 1, 0.6F);
        }
        @Override public Entity body() { return slab.displays.isEmpty() ? fight.sylar : slab.displays.getFirst(); }
    }

    /** The fight's whole state. Package-private: the moves ({@link FrozenCityMoves}) read and write it. */
    static final class Fight extends com.jayptucker.heroesevolved.combat.duel.Duel {
        final SylarEntity sylar;
        final ServerBossEvent bar = new ServerBossEvent(Component.translatable("story.heroesevolved.sylar.city.bar.1"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
        List<ServerPlayer> party = List.of();
        int phase = 1, transition = -1, rest = 40, beatenAt = -1;
        /** How long everyone who fights has been down. */
        int allDown;
        /** Paused by the console: he stands where he is and chooses nothing (moves the console casts still play). */
        boolean paused;
        /** The move winding up, its age and length, and when each move may come again. */
        @Nullable FrozenCityMoves.Move casting;
        int castWindup;
        final Map<String, Integer> ready = new HashMap<>();
        String last = "";
        final List<Vec3> marks = new ArrayList<>();
        final List<Vec3[]> lines = new ArrayList<>();
        int stagger, spent, crash, transitionTo;
        /** What is still landing after a windup. */
        int ringAge = -1, handAge = -1, blurLeg = -1, blurTick, throwAge = -1, reelAge = -1;
        Vec3 ringCenter = Vec3.ZERO, handCenter = Vec3.ZERO, throwFrom = Vec3.ZERO, throwDir = Vec3.ZERO, reelFrom = Vec3.ZERO;
        double handStart;
        final List<Vec3> blurPoints = new ArrayList<>();
        @Nullable ServerPlayer thrown, reeled;
        /** Through the Wall (FrozenCityThrow): how fast they are going, how many walls so far, and how far along the last thing burst. */
        double throwSpeed, throwBurst;
        int throwWalls;
        /** The front of a building coming down, from the bottom (when it starts, how many a tick), and the blocks falling out of it. */
        final ArrayDeque<BlockPos> crumbling = new ArrayDeque<>();
        int crumbleAt, crumbleRate;
        final List<FrozenCityThrow.Rubble> rubble = new ArrayList<>();
        boolean toldThrow;
        final Set<UUID> hit = new HashSet<>();
        final List<Flight> flights = new ArrayList<>();
        /** The debris shell: its pieces, age and how near breaking. */
        final List<Slab> shell = new ArrayList<>();
        final List<Vec3> shellFrom = new ArrayList<>();
        int shellAge = -1;
        float shellBroken;
        /** Cuts left standing in stopped time. */
        final List<FrozenCityBlade.Waiting> waiting = new ArrayList<>();
        /** Gifts used since his sword; and until when his body finishes the swing it is in. */
        int spells, holdSwing;
        /** Until when a charged hit won't break a gift off again. */
        int steadyUntil;
        boolean toldSecond, toldGuard;
        /** Reach for the Holder: how much of the line is cut (0 to 1). */
        float lineCut;
        boolean reaching;
        /** Up on a roof: where, how long, how near being brought down; the roofs near the avenue. */
        @Nullable Vec3 perch;
        int perchAge = -1, leap = -1;
        Vec3 leapFrom = Vec3.ZERO, leapTo = Vec3.ZERO;
        /** He is making that leap as lightning. */
        boolean bolt;
        float perchDown;
        final List<Vec3> perches = new ArrayList<>();
        /** The Light: rising for it; whether it is the fireball's breath instead; falling off a roof (ticks, or -1). */
        double hoverY = Double.NaN;
        boolean breath;
        int dropping = -1;
        final List<Wreck> wrecks = new ArrayList<>();
        final Map<UUID, Kneel> kneeling = new HashMap<>();
        final Map<UUID, Integer> still = new HashMap<>();
        final Map<UUID, Vec3> lastAt = new HashMap<>();
        /** Where he stood last tick (the breach turns him back as it does everyone). */
        @Nullable Vec3 was;
        final ArrayDeque<float[]> recent = new ArrayDeque<>();
        int lastHurt = -1000, hitsQuick, lastHitTick = -1000;
        /** The same power landing on him over and over: when each landed, by power; and whom he means to punish. */
        final Map<String, ArrayDeque<Integer>> tricks = new HashMap<>();
        @Nullable ServerPlayer punish;
        /** A hard push he is still riding (for a crash into a wall). */
        Vec3 kick = Vec3.ZERO;
        int kickUntil = -1;
        boolean bypass;
        /** Patches of the city his blows broke (x0, z0, x1, z1), put back when everyone goes home. */
        final List<int[]> dented = new ArrayList<>();
        float average = 1;
        /** What the fighters' gear from other mods does to this attempt (combat/BossGear). */
        final com.jayptucker.heroesevolved.combat.BossGear.Read gear = new com.jayptucker.heroesevolved.combat.BossGear.Read();

        Fight(ServerLevel level, SylarEntity sylar) { super(level, sylar); this.sylar = sylar; }
        @Override protected List<ServerPlayer> prefers(List<ServerPlayer> fighters) { return sylar.unbound().prefers(fighters); }

        // The shared duel (combat/duel/Duel), on this road and with this sword.
        @Override protected void swing(com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing swing, int windup) { sylar.swing(swing, windup); }
        @Override protected void showStance(float share) { sylar.stance(share); }
        @Override public Vec3 floor(Vec3 at) { return FrozenCityBlade.floor(this, at); }
        @Override protected double stand(double x, double y, double z) { return FrozenCityGeometry.stand(level, x, y, z); }
        /** Never into the held blast's dust. */
        @Override public Vec3 safe(Vec3 to) { return com.jayptucker.heroesevolved.time.wayback.WayBackDust.inside(to, 1) ? sylar.position() : to; }
        @Override protected void drawMark(Cut cut) { FrozenCityBlade.drawMark(this, cut); }
        @Override protected void drawCut(Cut cut) { FrozenCityBlade.drawCut(this, cut); }
        @Override protected void drawLeap() { FrozenCityBlade.drawLeap(this); }
        @Override public void harm(LivingEntity foe, float damage, boolean heavy) { FrozenCityMoves.hit(this, foe, damage, false); }
        @Override protected void push(LivingEntity foe, Vec3 way) { SylarEntity.push(foe, way); }
        @Override protected void drawTurned(ServerPlayer p, Vec3 at, Vec3 from) { FrozenCityStance.drawTurned(this, p, at, from); }
        @Override protected void drawSlipped(ServerPlayer p) { FrozenCityStance.drawSlipped(this, p); }
        @Override public float whole() { return FrozenCityStance.whole(this); }
        @Override protected int stanceKeeps() { return FrozenCityGeometry.STANCE_KEEPS; }
        @Override protected float stanceBack() { return FrozenCityGeometry.STANCE_BACK; }
        @Override protected boolean steady() { return transition > 0 || beatenAt >= 0; }
        @Override protected void breakOpen() { FrozenCityStance.breakOpen(this); }
        @Override protected void stoodUp() { rest = 12; }
        @Override protected boolean within(Vec3 next, double margin) {
            return FrozenCityGeometry.within(phase, next, margin) && !com.jayptucker.heroesevolved.time.wayback.WayBackDust.inside(next, 1.5);
        }
        @Override protected Vec3 anchor() { return FrozenCityGeometry.anchor(phase); }

        /** A lock's target in weighted hits: a share of his maximum health. */
        float target(float share) { return sylar.getMaxHealth() * share; }

        /** His health when one hit is left: the pin. */
        float pin() { return sylar.getMaxHealth() * FrozenCityGeometry.PIN; }

        /** The holder of the moment now, if they are still holding it. */
        @Nullable ServerPlayer holder() { return WayBackHold.holder(); }

        /** Everyone on their feet who fights: in the city, alive, not kneeling, not watching in creative or as a spectator. */
        @Override public List<ServerPlayer> fighters() {
            List<ServerPlayer> out = new ArrayList<>();
            for (ServerPlayer p : party)
                if (p.isAlive() && !p.isRemoved() && p.level() == level && !p.isSpectator() && !p.isCreative() && !kneeling.containsKey(p.getUUID()))
                    out.add(p);
            return out;
        }

        @Override public boolean spared(LivingEntity e) { return kneels(e); }
        boolean kneels(Entity e) { return e instanceof ServerPlayer p && kneeling.containsKey(p.getUUID()); }

        /** Whom his moves hurt near {@code at}: his foes, never anyone on one knee. */
        @Override public List<LivingEntity> foes(Vec3 at, double radius) {
            List<LivingEntity> out = new ArrayList<>(sylar.foesNear(at, radius));
            out.removeIf(this::kneels);
            // Test players aren't in the level's lists: add the fighters by hand.
            for (ServerPlayer p : fighters())
                if (!out.contains(p) && sylar.foe(p) && p.position().distanceToSqr(at) <= (radius + 6) * (radius + 6)) out.add(p);
            return out;
        }
    }

    private static @Nullable Fight fight;

    /** Whether the fight is on. */
    public static boolean running() { return fight != null; }

    /** The fight's Sylar, or null. */
    public static @Nullable SylarEntity sylar() { return fight == null ? null : fight.sylar; }

    /** The phase now (0 with no fight). */
    public static int phase() { return fight == null ? 0 : fight.phase; }

    // ------------------------------------------------------------------
    // Beginning and ending
    // ------------------------------------------------------------------

    /**
     * The stab: the film's Sylar hands over to the real one, where he stands, and he turns on everyone. {@code tag} lets him
     * into the city (it turns away every creature that isn't in a scene) and clears him with the moment's people.
     */
    public static void begin(ServerLevel city, List<ServerPlayer> travellers, String tag) {
        begin(city, travellers, tag, FrozenCityGeometry.stab(), false);
    }

    /**
     * The same, at {@code at}. {@code met}: they have watched him step into the stopped second and heard him out
     * (time/wayback/WayBackWake), so he comes straight for them.
     */
    public static void begin(ServerLevel city, List<ServerPlayer> travellers, String tag, Vec3 at, boolean met) {
        end(city);
        SylarEntity sylar = ModEntities.SYLAR.get().create(city);
        if (sylar == null) return;
        at = new Vec3(at.x, FrozenCityGeometry.stand(city, at.x, at.y + 1, at.z), at.z);
        Vec3 look = centre(travellers, at.add(0, 0, 8));
        float yaw = (float) (Mth.atan2(-(look.x - at.x), look.z - at.z) * Mth.RAD_TO_DEG);
        sylar.moveTo(at.x, at.y, at.z, yaw, 0);
        sylar.setYHeadRot(yaw); sylar.yBodyRot = yaw;
        sylar.addTag(tag);
        sylar.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
        sylar.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0);
        sylar.setPersistenceRequired();
        sylar.beginFrozenCity();
        if (!city.addFreshEntity(sylar)) return;
        Fight f = new Fight(city, sylar);
        fight = f;
        f.party = List.copyOf(travellers);
        size(f);
        sylar.setHealth(sylar.getMaxHealth());
        f.ready.put("light", 100);
        f.ready.put("roof", FrozenCityGeometry.PERCH_EVERY / 2);
        spawnWrecks(f, 1);
        for (ServerPlayer p : travellers) {
            f.bar.addPlayer(p);
            PacketDistributor.sendToPlayer(p, new TimeIntroPayload(TimeIntroPayload.PAST_FIGHT));
            if (!met) SylarVoice.sayNow(p, "story.heroesevolved.sylar.city.meet");
            net.minecraft.resources.ResourceLocation power = SylarMoves.power(p);
            SylarVoice.say(p, power == null ? "story.heroesevolved.sylar.city.powerless" : "story.heroesevolved.sylar.city.want." + power.getPath());
            p.sendSystemMessage(Component.translatable("story.heroesevolved.sylar.city.hint").withStyle(ChatFormatting.GRAY));
        }
        if (!met) SetPiecePayload.send(city, Piece.SYLAR_STAGGER, sylar.getEyePosition(), sylar.getEyePosition().add(sylar.getLookAngle()), 1, sylar);
        f.sound(at, SoundEvents.TRIDENT_RETURN, 1.2F, 0.6F);
        updateBar(f);
    }

    /** The middle of where {@code players} stand, or {@code otherwise}. */
    private static Vec3 centre(List<ServerPlayer> players, Vec3 otherwise) {
        if (players.isEmpty()) return otherwise;
        Vec3 sum = Vec3.ZERO;
        for (ServerPlayer p : players) sum = sum.add(p.position());
        return sum.scale(1.0 / players.size());
    }

    /** His health for the party (by its strength, never lowered mid-fight), and how hard his blows land for them. */
    private static void size(Fight f) {
        float weight = 0, count = 0;
        for (ServerPlayer p : f.party) {
            if (p.isSpectator() || p.isCreative()) continue;
            weight += BossScaling.strength(p, FrozenCityGeometry.BASELINE_LEVEL);
            count++;
        }
        if (count == 0) { weight = 1; count = 1; }
        f.average = weight / count;
        double health = FrozenCityGeometry.BASE_HEALTH * BossScaling.healthScale(weight);
        var attribute = f.sylar.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (attribute == null || health <= attribute.getValue()) return;
        float share = f.sylar.getHealth() / Math.max(1, f.sylar.getMaxHealth());
        attribute.setBaseValue(health);
        if (f.ticks > 0) f.sylar.setHealth((float) health * share);
    }

    /**
     * Everyone has gone home (or the moment ended): he and everything he tore from the air go, the bar goes, everyone on
     * one knee stands, and the city he broke is put back.
     */
    public static void end(@Nullable ServerLevel city) {
        Fight f = fight;
        fight = null;
        if (f == null) return;
        // Over: a rewind can't reach back across it (time/FixedInTime), or it would undo the city put back below.
        com.jayptucker.heroesevolved.time.FixedInTime.settle(f.level, net.minecraft.network.chat.Component.translatable("entity.heroesevolved.sylar"),
                f.party.stream().map(ServerPlayer::getUUID).toList());
        FrozenCityMoves.clearLanding(f);
        f.wrecks.forEach(w -> w.slab.discard());
        f.wrecks.clear();
        f.bar.removeAllPlayers();
        for (Kneel k : f.kneeling.values()) if (!k.player.hasDisconnected()) stand(k.player, false);
        f.kneeling.clear();
        if (!f.sylar.isRemoved()) f.sylar.discard();
        for (int[] patch : f.dented) FractureCity.rebuild(f.level, patch[0], patch[1], patch[2], patch[3]);
        f.dented.clear();
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    /** Every tick of the moment after the stab, with the travellers as they stand. */
    public static void tick(ServerLevel city, List<ServerPlayer> travellers) {
        Fight f = fight;
        if (f == null) return;
        if (f.sylar.isRemoved() || !f.sylar.isAlive()) {
            // Taken away by a command: the fight is over, and so is the trip.
            end(city);
            if (city.getServer() != null) WayBack.home(city.getServer(), WayBack.Ending.EARLY);
            return;
        }
        // A Super has him where he stands (time/OwnClock): nothing of his winds up, lands or mends until it lets go.
        if (f.beatenAt < 0 && com.jayptucker.heroesevolved.time.OwnClock.superHeld(f.sylar)) return;
        f.ticks++;
        // The breach shows the hall but lets nobody through, him included.
        Vec3 now = f.sylar.position();
        if (f.was != null && com.jayptucker.heroesevolved.time.wayback.WayBackPast.throughBreach(f.was, now)) {
            f.sylar.teleportTo(f.was.x, f.was.y, f.was.z);
            f.sylar.setDeltaMovement(Vec3.ZERO);
            now = f.was;
        }
        f.was = now;
        f.party = List.copyOf(travellers);
        for (ServerPlayer p : travellers) if (!f.bar.getPlayers().contains(p)) f.bar.addPlayer(p);
        for (ServerPlayer p : List.copyOf(f.bar.getPlayers())) if (!travellers.contains(p)) f.bar.removePlayer(p);
        size(f);
        tickKneeling(f);
        List<ServerPlayer> fighters = f.fighters();
        if (f.beatenAt >= 0) {
            f.sylar.getNavigation().stop();
            updateBar(f);
            if (f.ticks - f.beatenAt >= FrozenCityGeometry.BEATEN_TICKS) {
                // Saved by whoever came back to stop him (WayBackButterfly), he takes Claire out of the hall
                // (WayBackTheft); then everyone goes to Peter (time/wayback/WayBackPeter).
                ServerPlayer who = traveller(f);
                end(city);
                com.jayptucker.heroesevolved.time.wayback.WayBackButterfly.begin(city, travellers, who);
            } else state(f);
            return;
        }
        f.allDown = everyoneDown(f) ? f.allDown + 1 : 0;
        if (f.allDown >= FrozenCityGeometry.ALL_DOWN_TICKS && city.getServer() != null) {
            for (ServerPlayer p : travellers) SylarVoice.sayNow(p, "story.heroesevolved.sylar.city.all_down");
            WayBack.home(city.getServer(), WayBack.Ending.DOWN);
            return;
        }
        FrozenCityMoves.tickLanding(f);
        tickWrecks(f);
        tickCrash(f);
        tickTricks(f, fighters);
        f.tickStance();
        if (f.transition > 0) {
            tickTransition(f);
            updateBar(f);
            return;
        }
        if (f.stagger > 0) f.stagger--;
        if (f.spent > 0) f.spent--;
        if (f.crash > 0) f.crash--;
        idleHeal(f, fighters);
        leash(f);
        updateBar(f);
        if (f.broken > 0 || f.stagger > 0 || f.crash > 0 || f.spent > 0 || f.leap >= 0 || f.blurLeg >= 0 || f.handAge >= 0 || f.dropping >= 0) {
            f.sylar.getNavigation().stop();
            state(f);
            return;
        }
        if (f.casting != null) {
            FrozenCityMoves.tickCast(f);
            state(f);
            return;
        }
        if (f.recover > 0) {
            // The breath after a string: he stands over his sword. Hit him now.
            f.recover--;
            f.sylar.getNavigation().stop();
            state(f);
            return;
        }
        FrozenCityFootwork.greed(f, fighters);
        if (fighters.isEmpty() || f.paused) { f.sylar.getNavigation().stop(); state(f); return; }
        if (f.rest > 0) {
            f.rest--;
            FrozenCityFootwork.tick(f, fighters);
        } else FrozenCityMoves.choose(f, fighters);
        state(f);
    }

    /** What the client draws on him: his phase, his pose, and the windows he is in. */
    static void state(Fight f) {
        int flags = 0;
        // The glint at his eye says a charged hit breaks it off; braced, or at his sword, it won't.
        if (f.casting != null) flags |= breaksOff(f) ? SylarEntity.CASTING : SylarEntity.BRACED;
        if (f.stagger > 0 || f.crash > 0 || f.broken > 0) flags |= SylarEntity.STAGGERED;
        if (f.spent > 0) flags |= SylarEntity.SPENT;
        if (f.shellAge >= 0) flags |= SylarEntity.SHELLED;
        if (f.perch != null) flags |= SylarEntity.PERCHED;
        if (!Double.isNaN(f.hoverY)) flags |= SylarEntity.HOVERING;
        Pose pose = f.beatenAt >= 0 ? Pose.KNEEL : f.stagger > 0 || f.crash > 0 || f.broken > 0 ? Pose.STAGGER
                : f.casting != null ? f.casting.pose() : f.leap >= 0 ? Pose.CROUCH : Pose.NONE;
        f.sylar.frozenCityState(f.phase, pose, flags);
        body(f);
    }

    /** Whether a charged hit breaks off what he is winding up now. */
    static boolean breaksOff(Fight f) { return f.casting != null && f.casting.breakable() && f.ticks >= f.steadyUntil; }

    /** How his body shapes a gift held in {@code pose}. */
    static Swing shape(Pose pose) {
        return switch (pose) {
            case TWO_HANDS -> Swing.CAST_TWO;
            case RAISED -> Swing.CAST_RAISED;
            case CROUCH -> Swing.CAST_LOW;
            default -> Swing.CAST_ONE;
        };
    }

    /** What his body does now (story/actor/SwordMotion). A move sets its own as it starts; this is everything between. */
    private static void body(Fight f) {
        if (f.casting != null && f.beatenAt < 0) return;
        Swing want;
        int length = 1;
        if (f.beatenAt >= 0) { want = Swing.KNEEL; length = 24; }
        else if (f.broken > 0) { want = Swing.REEL; length = f.broken; }
        else if (f.crash > 0) { want = Swing.REEL; length = f.crash; }
        else if (f.stagger > 0 || f.dropping >= 0) { want = Swing.FLINCH; length = Math.max(10, f.stagger); }
        else if (f.leap >= 0) { want = Swing.BACKSTEP; length = 16; }
        else if (f.blurLeg >= 0) { want = Swing.LUNGE; length = 6; }
        else if (f.ticks < f.holdSwing || f.handAge >= 0) return;
        else if (f.spent > 0) { want = Swing.RECOVER; length = f.spent; }
        else if (f.recover > 0 && f.recovering > FrozenCityGeometry.CHAINED) { want = Swing.RECOVER; length = f.recover; }
        else if (f.sylar.unbound().gesturing()) return;
        else want = Swing.GUARD;
        if (com.jayptucker.heroesevolved.story.actor.SwordMotion.swing(f.sylar.swing()) != want) f.sylar.swing(want, length);
    }

    /** Dragged too far from his ground (or thrown off it), or into the held blast's dust: back through black smoke to its middle. */
    private static void leash(Fight f) {
        if (f.perch != null || f.leap >= 0 || f.casting != null || f.broken > 0) return;
        if (FrozenCityGeometry.within(f.phase, f.sylar.position(), FrozenCityGeometry.LEASH)
                && !com.jayptucker.heroesevolved.time.wayback.WayBackDust.inside(f.sylar.position(), 1)) return;
        Vec3 to = FrozenCityGeometry.anchor(f.phase);
        smokeStep(f, new Vec3(to.x, FrozenCityGeometry.stand(f.level, to.x, to.y + 2, to.z), to.z));
    }

    /** This city, for getting loose in it ({@link Unbound}); null once he is beaten. */
    static @Nullable Unbound.Ring ring(SylarEntity sylar) {
        Fight f = fight;
        if (f == null || f.sylar != sylar || f.beatenAt >= 0) return null;
        return new Unbound.Ring() {
            @Override public List<ServerPlayer> fighters() { return f.fighters(); }
            @Override public boolean idle() {
                return !f.paused && f.casting == null && f.transition <= 0 && f.broken <= 0 && f.stagger <= 0 && f.spent <= 0 && f.crash <= 0 && f.recover <= 0
                        && f.leap < 0 && f.blurLeg < 0 && f.handAge < 0 && f.dropping < 0 && f.perch == null && Double.isNaN(f.hoverY) && f.throwAge < 0 && f.reelAge < 0;
            }
            @Override public boolean within(Vec3 at) { return FrozenCityGeometry.within(f.phase, at, 0) && !com.jayptucker.heroesevolved.time.wayback.WayBackDust.inside(at, 1); }
            @Override public Vec3 floor(Vec3 at) { return new Vec3(at.x, FrozenCityGeometry.stand(f.level, at.x, at.y + 0.5, at.z), at.z); }
            @Override public Vec3 middle() { return floor(FrozenCityGeometry.anchor(f.phase).add(0, 2, 0)); }
        };
    }

    /** Out of black smoke at {@code to}: smoke where he was, smoke where he steps out. */
    static void smokeStep(Fight f, Vec3 to) {
        SetPiecePayload.send(f.level, Piece.SYLAR_SMOKE, f.sylar.position(), f.sylar.position().add(0, 2, 0), 1, null);
        SetPiecePayload.send(f.level, Piece.SYLAR_SMOKE, to, to.add(0, 2, 0), 1, null);
        f.sylar.teleportTo(to.x, to.y, to.z);
        f.sylar.getNavigation().stop();
        f.sylar.setDeltaMovement(Vec3.ZERO);
        f.sound(to, SoundEvents.ENDERMAN_TELEPORT, 0.8F, 0.4F);
        f.sound(to, SoundEvents.FIRECHARGE_USE, 0.6F, 0.5F);
    }

    /** Nobody has hurt him in ten seconds and nobody is near: he heals, never past the top of the phase he is in. */
    private static void idleHeal(Fight f, List<ServerPlayer> fighters) {
        if (f.ticks - f.lastHurt < SylarEntity.IDLE_TICKS) return;
        for (ServerPlayer p : fighters) if (p.distanceTo(f.sylar) < FrozenCityGeometry.IDLE_FAR) return;
        float top = f.sylar.getMaxHealth() * (f.phase == 1 ? 1 : f.phase == 2 ? FrozenCityGeometry.PHASE_TWO : FrozenCityGeometry.PHASE_THREE);
        if (f.sylar.getHealth() < top) f.sylar.setHealth(Math.min(top, f.sylar.getHealth() + f.sylar.getMaxHealth() * SylarEntity.IDLE_HEAL / 20));
    }

    private static void updateBar(Fight f) {
        f.bar.setProgress(Mth.clamp(f.sylar.getHealth() / Math.max(1, f.sylar.getMaxHealth()), 0, 1));
        f.bar.setColor(f.phase == 1 ? BossEvent.BossBarColor.PURPLE : f.phase == 2 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.WHITE);
        f.bar.setName(Component.translatable("story.heroesevolved.sylar.city.bar." + f.phase));
    }

    // ------------------------------------------------------------------
    // Phases
    // ------------------------------------------------------------------

    /** Two thirds, then a third: everyone thrown back, a line, and the fight goes with him to the next place. */
    static void startTransition(Fight f, int next) {
        if (f.transition > 0 || next <= f.phase) return;
        FrozenCityMoves.cancel(f);
        FrozenCityMoves.clearLanding(f);
        f.transition = FrozenCityGeometry.TRANSITION_TICKS;
        f.transitionTo = next;
        f.stagger = f.spent = f.crash = f.broken = 0;
        f.stance = 0;
        f.sylar.stance(0);
        Vec3 at = f.sylar.position();
        SetPiecePayload.send(f.level, Piece.SYLAR_PHASE, f.sylar.getEyePosition(), at, next, f.sylar);
        CameraShakePayload.sendAround(f.level, at, 64, 0.6F, 18);
        f.sound(at, SoundEvents.WARDEN_SONIC_BOOM, 1.2F, 0.6F);
        for (LivingEntity foe : f.foes(at, 10))
            SylarEntity.push(foe, SylarEntity.flat(foe.position().subtract(at)).scale(1.1).add(0, 0.45, 0));
        for (ServerPlayer p : f.party) SylarVoice.sayNow(p, "story.heroesevolved.sylar.city.phase" + next);
    }

    /**
     * Whether {@code p} stays where they are when the fight moves on: only a holder down on one knee catching their
     * breath. A holder on their feet fights, so the smoke takes them along (December 2026; it used to leave the holder
     * at the breach always).
     */
    private static boolean stays(Fight f, ServerPlayer p) {
        return p == f.holder() && WayBackHold.kneeling();
    }

    /** The phase change plays out: at its middle everyone is taken through the smoke to the next place. */
    private static void tickTransition(Fight f) {
        f.sylar.getNavigation().stop();
        int age = FrozenCityGeometry.TRANSITION_TICKS - f.transition;
        if (age == 18) {
            for (ServerPlayer p : f.party) if (!stays(f, p) && p.level() == f.level)
                SetPiecePayload.send(f.level, Piece.SYLAR_SMOKE, p.position(), p.position().add(0, 2, 0), 1, null);
            SetPiecePayload.send(f.level, Piece.SYLAR_SMOKE, f.sylar.position(), f.sylar.position().add(0, 2, 0), 2, null);
        }
        if (age == 30) {
            int next = f.transitionTo;
            Vec3 middle = FrozenCityGeometry.anchor(next);
            middle = new Vec3(middle.x, FrozenCityGeometry.stand(f.level, middle.x, middle.y + 2, middle.z), middle.z);
            f.sylar.teleportTo(middle.x, middle.y, middle.z);
            SetPiecePayload.send(f.level, Piece.SYLAR_SMOKE, middle, middle.add(0, 2, 0), 2, null);
            List<ServerPlayer> taken = new ArrayList<>();
            for (ServerPlayer p : f.party)
                if (!stays(f, p) && p.level() == f.level && !p.isSpectator()) taken.add(p);
            for (int i = 0; i < taken.size(); i++) {
                ServerPlayer p = taken.get(i);
                Vec3 to = FrozenCityGeometry.ring(next, i, taken.size());
                to = new Vec3(to.x, FrozenCityGeometry.stand(f.level, to.x, to.y + 2, to.z), to.z);
                SylarMoves.place(p, to);
                Kneel k = f.kneeling.get(p.getUUID());
                if (k != null) f.kneeling.put(p.getUUID(), new Kneel(p));
                SetPiecePayload.send(f.level, Piece.SYLAR_SMOKE, to, to.add(0, 2, 0), 1, null);
            }
            f.wrecks.forEach(w -> w.slab.discard());
            f.wrecks.clear();
            spawnWrecks(f, next);
            if (next == 2) findPerches(f);
            f.sound(middle, SoundEvents.ENDERMAN_TELEPORT, 1.2F, 0.3F);
        }
        if (--f.transition == 0) {
            f.phase = f.transitionTo;
            f.transition = -1;
            f.rest = 30;
            f.ready.put("light", f.ticks + 60);
            f.ready.put("roof", f.ticks + 200);
            if (f.phase == 2) {
                ServerPlayer holder = f.holder();
                for (ServerPlayer p : f.party) SylarVoice.warn(p, holder == p ? "story.heroesevolved.sylar.city.warn.for_you"
                        : "story.heroesevolved.sylar.city.warn.for_holder");
            }
        }
        state(f);
    }

    // ------------------------------------------------------------------
    // Being hit
    // ------------------------------------------------------------------

    /** Every blow at him in the frozen city: the locks it answers, his windows, the caps, and the pin. */
    static boolean hurt(SylarEntity s, DamageSource source, float amount) {
        Fight f = fight;
        if (f == null || f.sylar != s) return s.frozenCityDamage(source, amount);
        if (com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source)) return s.frozenCityDamage(source, amount);
        if (f.transition > 0 || f.beatenAt >= 0) return false;
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN)
                || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.FLY_INTO_WALL)) return false;
        if (source.getEntity() instanceof ServerPlayer attacker && f.kneels(attacker)) return false;
        boolean charged = false;
        if (!f.bypass) {
            charged = SylarEntity.charged(source, amount);
            answerLocks(f, source, amount);
            if (charged && breaksOff(f)) breakConcentration(f);
            if (f.shellAge >= 0) amount *= FrozenCityGeometry.SHELL_TAKES;
            if (BossLocks.plain(source)) amount *= FrozenCityGeometry.PLAIN;
            if (f.broken > 0) amount *= FrozenCityGeometry.BROKEN_BONUS;
            else if (f.stagger > 0 || f.crash > 0) amount *= SylarEntity.STAGGER_BONUS;
            if (f.spent > 0) amount *= SylarEntity.SPENT_BONUS;
            if (!(source.getEntity() instanceof Player)) amount = Math.min(amount, SylarEntity.NON_PLAYER_CAP);
            amount *= falloff(s, source);
            // A plain weapon that keeps running past his caps tightens them for plain blows (combat/BossGear).
            if (BossLocks.plain(source)) f.gear.plainBlow(f.ticks, amount, s.getMaxHealth() * SylarEntity.SECOND_CAP);
            float cap = f.gear.cap(source);
            amount = Math.min(amount, Math.max(SylarEntity.HIT_FLOOR * cap, s.getMaxHealth() * SylarEntity.HIT_CAP * cap));
            while (!f.recent.isEmpty() && f.ticks - f.recent.peekFirst()[0] >= 20) f.recent.removeFirst();
            float sum = 0;
            for (float[] r : f.recent) sum += r[1];
            float allowed = f.recent.isEmpty() ? amount : s.getMaxHealth() * SylarEntity.SECOND_CAP * cap * (f.broken > 0 ? FrozenCityGeometry.BROKEN_BONUS : 1) - sum;
            amount = Math.max(0, Math.min(amount, allowed));
            if (amount <= 0) return false;
            remember(f, source);
        }
        // The pin: one hit left, and his health stops falling there (step 6 takes it from here).
        amount = Math.min(amount, Math.max(0, s.getHealth() - f.pin()));
        if (amount <= 0) { beaten(f); return false; }
        s.invulnerableTime = 0;
        boolean landed = s.frozenCityDamage(source, amount);
        if (!landed) return false;
        f.recent.addLast(new float[] {f.ticks, amount});
        f.lastHurt = f.ticks;
        if (!f.bypass) f.struck(amount, charged, f.recover > 0 || f.spent > 0);
        Vec3 v = s.getDeltaMovement();
        if (Math.hypot(v.x, v.z) >= FrozenCityGeometry.CRASH_SPEED) { f.kick = v; f.kickUntil = f.ticks + 4; }
        float share = s.getHealth() / s.getMaxHealth();
        if (f.phase == 1 && share <= FrozenCityGeometry.PHASE_TWO) startTransition(f, 2);
        else if (f.phase == 2 && share <= FrozenCityGeometry.PHASE_THREE) startTransition(f, 3);
        if (s.getHealth() <= f.pin() + 0.01F) beaten(f);
        return true;
    }

    /** Damage from far off fades, as in his hall. */
    private static float falloff(SylarEntity s, DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker == null || attacker.level() != s.level()) return 1;
        double d = attacker.distanceTo(s);
        if (d <= SylarEntity.FALLOFF_FULL) return 1;
        return (float) Math.max(0, 1 - (d - SylarEntity.FALLOFF_FULL) / (SylarEntity.FALLOFF_NONE - SylarEntity.FALLOFF_FULL));
    }

    /** A blow counts against whatever lock stands now, by how well the striker's power answers it (the one table). */
    private static void answerLocks(Fight f, DamageSource source, float amount) {
        if (!(source.getEntity() instanceof ServerPlayer)) return;
        if (f.shellAge >= 0) {
            f.shellBroken += amount * BossLocks.hitFactor(source, BossLocks.Lock.SHIELD);
            if (f.shellBroken >= f.target(FrozenCityGeometry.SHELL_SHARE)) FrozenCityMoves.breakShell(f);
        }
        if (f.reaching) {
            f.lineCut += amount * BossLocks.hitFactor(source, BossLocks.Lock.SHIELD) / f.target(FrozenCityGeometry.LINE_SHARE);
            if (f.lineCut >= 1) FrozenCityMoves.cutLine(f);
        }
        if (f.perch != null && f.leap < 0) {
            f.perchDown += amount * BossLocks.hitFactor(source, BossLocks.Lock.OUT_OF_REACH);
            if (f.perchDown >= f.target(FrozenCityGeometry.PERCH_SHARE)) FrozenCityMoves.bringDown(f);
        }
        for (Wreck w : f.wrecks)
            if (w.hanging() && under(f, w)) w.progress += amount * BossLocks.hitFactor(source, BossLocks.Lock.ROOM_WEAPON);
    }

    /** An aimed power use reached him: it answers whatever lock stands on him now. */
    static void answered(SylarEntity s, ServerPlayer player, BossLocks.Key key) {
        Fight f = fight;
        if (f == null || f.sylar != s || f.kneels(player)) return;
        float k = key.strong() ? BossLocks.STRONG_AIMED : BossLocks.GOOD_AIMED;
        switch (key.lock()) {
            case SHIELD -> {
                if (f.shellAge >= 0) {
                    f.shellBroken += f.target(FrozenCityGeometry.SHELL_SHARE) * k;
                    if (f.shellBroken >= f.target(FrozenCityGeometry.SHELL_SHARE)) FrozenCityMoves.breakShell(f);
                } else if (f.reaching) {
                    f.lineCut += k;
                    if (f.lineCut >= 1) FrozenCityMoves.cutLine(f);
                }
            }
            case OUT_OF_REACH -> {
                f.perchDown += f.target(FrozenCityGeometry.PERCH_SHARE) * k;
                if (f.perchDown >= f.target(FrozenCityGeometry.PERCH_SHARE)) FrozenCityMoves.bringDown(f);
            }
            default -> {}
        }
    }

    /** The lock on him that an aimed power can answer now: the shell or the line ({@code SHIELD}), or the roof. */
    static @Nullable BossLocks.Lock lockOn(SylarEntity s) {
        Fight f = fight;
        if (f == null || f.sylar != s) return null;
        if (f.shellAge >= 0 || f.reaching) return BossLocks.Lock.SHIELD;
        if (f.perch != null && f.leap < 0) return BossLocks.Lock.OUT_OF_REACH;
        return null;
    }

    /** The hanging wreckage an aimed power can answer, for {@link BossLocks#used}. */
    public static List<BossLocks.Lockable> lockables(ServerLevel level, AABB around) {
        Fight f = fight;
        if (f == null || f.level != level) return List.of();
        List<BossLocks.Lockable> out = new ArrayList<>();
        for (Wreck w : f.wrecks) if (w.hanging() && around.contains(w.at)) out.add(w);
        return out;
    }

    /** Which power landed it, and whether that is the same trick a third time in ten seconds (he punishes it). */
    private static void remember(Fight f, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer p)) return;
        String power = PlayerAbilityService.getData(p).assignedPower().map(e -> e.getKey().toString()).orElse("plain") + "/" + p.getUUID();
        ArrayDeque<Integer> times = f.tricks.computeIfAbsent(power, k -> new ArrayDeque<>());
        while (!times.isEmpty() && f.ticks - times.peekFirst() > 200) times.removeFirst();
        times.addLast(f.ticks);
        if (times.size() >= 3 && f.punish != p) {
            f.punish = p;
            times.clear();
            SylarVoice.say(p, "story.heroesevolved.sylar.city.same_trick");
        }
        // Two blows in a second while he is only walking: one time in four he is gone into the smoke, behind them. Never out
        // of the breath after a string, or with his guard broken: those are yours.
        f.hitsQuick = f.ticks - f.lastHitTick <= 20 ? f.hitsQuick + 1 : 1;
        f.lastHitTick = f.ticks;
        if (f.hitsQuick >= 2 && f.casting == null && f.stagger == 0 && f.crash == 0 && f.broken == 0 && f.recover == 0 && f.spent == 0 && f.perch == null && f.ready.getOrDefault("smoke", 0) <= f.ticks
                && f.level.random.nextInt(4) == 0) {
            f.hitsQuick = 0;
            f.focus = p;
            f.rest = 0;
            FrozenCityMoves.start(f, FrozenCityMoves.SMOKE, p);
        }
    }

    // ------------------------------------------------------------------
    // Windows
    // ------------------------------------------------------------------

    /** A charged hit mid-gift: the schematic falls apart, he flinches, and it costs his guard. He is braced for the next. */
    static void breakConcentration(Fight f) {
        FrozenCityMoves.cancel(f);
        staggered(f, FrozenCityGeometry.FLINCH_TICKS);
        f.steadyUntil = f.ticks + FrozenCityGeometry.STEADY_TICKS;
        f.wear(FrozenCityGeometry.FLINCH_WEARS);
        SetPiecePayload.send(f.level, Piece.SYLAR_STAGGER, f.sylar.getEyePosition(), f.sylar.getEyePosition().add(f.sylar.getLookAngle()), 1, f.sylar);
        f.sound(f.sylar.position(), SoundEvents.GLASS_BREAK, 1.1F, 1.6F);
        f.sound(f.sylar.position(), SoundEvents.BELL_RESONATE, 0.8F, 1.8F);
        CameraShakePayload.sendAround(f.level, f.sylar.position(), 24, 0.35F, 6);
        for (ServerPlayer p : f.party) SylarVoice.warn(p, "story.heroesevolved.sylar.warn.concentration");
    }

    /** He reels: and every stagger gives the holder some of their bar back. */
    static void staggered(Fight f, int ticks) {
        f.stagger = Math.max(f.stagger, ticks);
        f.sylar.getNavigation().stop();
        WayBackHold.refund(f.level.getServer());
    }

    /** Spent after one of his biggest moves: every hit does half again. */
    static void spend(Fight f) { f.spent = Math.max(f.spent, FrozenCityGeometry.SPENT_TICKS); }

    /**
     * A crash: thrown hard into a wall, or wreckage brought down on him. He goes down for {@link FrozenCityGeometry#CRASH_TICKS},
     * a tenth of his health goes through the caps, the wall dents, and the holder gets some of their bar back.
     */
    static void crash(Fight f, @Nullable Vec3 wall) {
        if (f.crash > 0 || f.transition > 0 || f.beatenAt >= 0) return;
        FrozenCityMoves.cancel(f);
        f.recover = 0;
        f.crash = FrozenCityGeometry.CRASH_TICKS;
        f.kickUntil = -1;
        WayBackHold.refund(f.level.getServer());
        Vec3 at = f.sylar.position();
        SetPiecePayload.send(f.level, Piece.SYLAR_BACKFIRE, f.sylar.getEyePosition(), at, 1, f.sylar);
        SetPiecePayload.send(f.level, Piece.SYLAR_IMPACT, at, at.add(0, 1, 0), 2.5F, null);
        CameraShakePayload.sendAround(f.level, at, 48, 0.8F, 14);
        f.sound(at, SoundEvents.GENERIC_EXPLODE.value(), 1.0F, 0.6F);
        f.sound(at, SoundEvents.DEEPSLATE_BREAK, 1.6F, 0.5F);
        if (wall != null) breakWall(f, BlockPos.containing(wall), 1);
        f.bypass = true;
        try {
            f.sylar.hurt(f.sylar.damageSources().generic(), f.sylar.getMaxHealth() * FrozenCityGeometry.CRASH_SHARE);
        } finally {
            f.bypass = false;
        }
        for (ServerPlayer p : f.party) SylarVoice.say(p, "story.heroesevolved.sylar.city.crashed");
    }

    /** Knocked hard into a wall: a crash. */
    private static void tickCrash(Fight f) {
        SylarEntity s = f.sylar;
        if (f.kickUntil >= f.ticks && s.horizontalCollision && f.leap < 0 && f.blurLeg < 0) {
            Vec3 dir = SylarEntity.flat(f.kick);
            crash(f, s.position().add(dir.scale(0.9)).add(0, 1, 0));
        }
        Vec3 v = s.getDeltaMovement();
        if (Math.hypot(v.x, v.z) >= FrozenCityGeometry.CRASH_SPEED && f.leap < 0 && f.blurLeg < 0) { f.kick = v; f.kickUntil = f.ticks + 3; }
    }

    /**
     * Whose later self comes back to stop him (time/wayback/WayBackButterfly): the holder if they are here; otherwise
     * whoever has Space-Time among the travellers; otherwise null, and the scene picks someone.
     */
    private static @Nullable ServerPlayer traveller(Fight f) {
        ServerPlayer h = f.holder();
        if (h != null && h.isAlive() && h.level() == f.level) return h;
        for (ServerPlayer p : f.party)
            if (p.isAlive() && p.level() == f.level && com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID.equals(SylarMoves.power(p)))
                return p;
        return null;
    }

    /**
     * One hit left: he goes down on one knee, the fight's music gives way to its end's, everyone on one knee gets up, and
     * the hold steadies (it can't slip now). {@link FrozenCityGeometry#BEATEN_TICKS} later the butterfly effect begins
     * (time/wayback/WayBackButterfly): the user, December 21, 2026, in place of his reading the holder.
     */
    static void beaten(Fight f) {
        if (f.beatenAt >= 0) return;
        f.beatenAt = f.ticks;
        FrozenCityMoves.cancel(f);
        FrozenCityMoves.clearLanding(f);
        f.sylar.setHealth(Math.max(1, f.pin()));
        f.stagger = f.crash = f.spent = f.broken = 0;
        f.sylar.stance(0);
        f.sylar.getNavigation().stop();
        SetPiecePayload.send(f.level, Piece.SYLAR_STAGGER, f.sylar.getEyePosition(), f.sylar.getEyePosition().add(f.sylar.getLookAngle()), 1, f.sylar);
        f.sound(f.sylar.position(), SoundEvents.ANVIL_LAND, 0.8F, 0.5F);
        for (Kneel k : List.copyOf(f.kneeling.values())) lift(f, k.player, k.player);
        WayBackHold.calm();
        WayBack.beaten();
        for (ServerPlayer p : f.party) {
            PacketDistributor.sendToPlayer(p, new TimeIntroPayload(TimeIntroPayload.PAST_BEATEN));
            SylarVoice.sayNow(p, "story.heroesevolved.sylar.city.beaten");
        }
        state(f);
    }

    // ------------------------------------------------------------------
    // The same trick twice, and who stands still
    // ------------------------------------------------------------------

    private static void tickTricks(Fight f, List<ServerPlayer> fighters) {
        for (ServerPlayer p : fighters) {
            Vec3 was = f.lastAt.put(p.getUUID(), p.position());
            boolean still = was != null && was.distanceToSqr(p.position()) < 0.01;
            f.still.merge(p.getUUID(), 1, (a, b) -> still ? a + 1 : 0);
        }
        if (f.punish != null && (!f.punish.isAlive() || f.kneels(f.punish) || !f.party.contains(f.punish))) f.punish = null;
    }

    /** Ticks {@code p} has stood still. */
    static int stillFor(Fight f, ServerPlayer p) { return f.still.getOrDefault(p.getUUID(), 0); }

    // ------------------------------------------------------------------
    // The hanging wreckage
    // ------------------------------------------------------------------

    private static void spawnWrecks(Fight f, int phase) {
        BlockState[] states = {net.minecraft.world.level.block.Blocks.BRICKS.defaultBlockState(),
                net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState(),
                net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState()};
        int i = 0;
        for (Vec3 at : FrozenCityGeometry.wrecks(phase)) {
            Slab slab = new Slab(f.level, at, states[i++ % states.length], 3, 1, 2);
            f.wrecks.add(new Wreck(f, at, slab));
        }
    }

    static boolean under(Fight f, Wreck w) {
        return Math.hypot(f.sylar.getX() - w.at.x, f.sylar.getZ() - w.at.z) <= FrozenCityGeometry.WRECK_UNDER;
    }

    private static void tickWrecks(Fight f) {
        for (Wreck w : f.wrecks) {
            if (w.falling >= 0) {
                // Falling: four ticks onto him, then rubble.
                w.falling++;
                Vec3 to = new Vec3(w.at.x, f.sylar.getY() + 1, w.at.z);
                w.slab.at(w.at.lerp(to, Math.min(1, w.falling / 4.0)));
                if (w.falling == 4) {
                    w.slab.discard();
                    crash(f, null);
                }
                continue;
            }
            if (!w.hanging()) continue;
            // Trembling: shown to everyone, with a glint for those whose power can bring it down.
            if (f.ticks % 20 == 0) {
                float near = Mth.clamp(w.progress / f.target(FrozenCityGeometry.WRECK_SHARE), 0, 1);
                for (ServerPlayer p : f.party) {
                    boolean key = BossLocks.key(p, BossLocks.Lock.ROOM_WEAPON) != null;
                    PacketDistributor.sendToPlayer(p, new com.jayptucker.heroesevolved.network.SetPiecePayload(Piece.SYLAR_WRECK.ordinal(),
                            w.at, w.at.add(0, -6, 0), near, -1, key ? 1 : 0, 0));
                }
            }
            if (w.progress >= f.target(FrozenCityGeometry.WRECK_SHARE) && under(f, w)) {
                w.falling = 0;
                f.sound(w.at, SoundEvents.CHAIN_BREAK, 1.4F, 0.5F);
                for (ServerPlayer p : f.party) SylarVoice.warn(p, "story.heroesevolved.sylar.city.warn.wreck");
            }
        }
    }

    // ------------------------------------------------------------------
    // The rooftops
    // ------------------------------------------------------------------

    /** The roofs near the avenue he can leap to: open to the sky, PERCH_LOW to PERCH_HIGH blocks over the street, within reach of it. */
    static void findPerchesNow(Fight f) { findPerches(f); }

    private static void findPerches(Fight f) {
        f.perches.clear();
        double[] g = FrozenCityGeometry.ground(2);
        int street = com.jayptucker.heroesevolved.time.intro.city.CityGrid.STREET_Y;
        for (int x : new int[] {-10, -7, -5, 12, 14, 17}) {
            for (int z = (int) g[2] + 4; z <= g[3] - 4; z += 6) {
                BlockPos column = new BlockPos(x, 0, z);
                if (!f.level.hasChunkAt(column)) continue;
                for (int y = street + FrozenCityGeometry.PERCH_LOW; y <= street + FrozenCityGeometry.PERCH_HIGH; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (f.level.getBlockState(pos).getCollisionShape(f.level, pos).isEmpty()) continue;
                    if (!f.level.getBlockState(pos.above()).isAir() || !f.level.getBlockState(pos.above(2)).isAir()) continue;
                    if (!f.level.canSeeSky(pos.above())) continue;
                    f.perches.add(new Vec3(x + 0.5, y + 1, z + 0.5));
                    break;
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Down on one knee, and lifting a friend
    // ------------------------------------------------------------------

    /** Whether {@code entity} is down on one knee in the fight (the one question, {@code Downed.downed}, asks this). */
    public static boolean kneeling(Entity entity) {
        Fight f = fight;
        return f != null && entity instanceof ServerPlayer p && f.kneeling.containsKey(p.getUUID());
    }

    /**
     * A traveller who would die in the fight drops to one knee instead: health 1, no hands, no power, and nothing hurts them
     * until a friend lifts them. False if there is no fight, or they are the holder (a killing blow on them loses the hold).
     */
    public static boolean knockDown(ServerPlayer p) {
        Fight f = fight;
        if (f == null || p == f.holder() || p.level() != f.level) return false;
        if (f.kneeling.containsKey(p.getUUID())) { p.setHealth(1); return true; }
        p.setHealth(1);
        p.clearFire();
        p.stopUsingItem();
        f.kneeling.put(p.getUUID(), new Kneel(p));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 9, false, false, false));
        ArmPosePayload.show(p, ArmPose.TIME_KNEEL, (int) TimeMotion.KNELT + 2);
        f.sound(p.position(), SoundEvents.PLAYER_HURT, 1, 0.6F);
        CameraShakePayload.sendAround(f.level, p.position(), 12, 0.4F, 8);
        p.sendSystemMessage(Component.translatable("story.heroesevolved.sylar.city.knelt").withStyle(ChatFormatting.RED));
        for (ServerPlayer q : f.party)
            if (q != p) q.sendSystemMessage(Component.translatable("story.heroesevolved.sylar.city.friend_knelt", p.getDisplayName()).withStyle(ChatFormatting.GOLD));
        for (ServerPlayer q : f.party) SylarVoice.say(q, "story.heroesevolved.sylar.city.felled", p.getDisplayName());
        return true;
    }

    /**
     * A friend holding use on someone kneeling (each repeat of the held key is one call): three seconds of it lifts them.
     * Called by {@code Downed.help}.
     */
    public static void help(ServerPlayer down, ServerPlayer friend) {
        Fight f = fight;
        if (f == null) return;
        Kneel k = f.kneeling.get(down.getUUID());
        if (k == null || f.kneels(friend) || friend == down || friend.distanceTo(down) > FrozenCityGeometry.LIFT_REACH) return;
        int gap = f.ticks - k.lastHelp;
        if (!friend.getUUID().equals(k.lifter) || gap > FrozenCityGeometry.LIFT_GAP) {
            k.lifter = friend.getUUID();
            k.lifted = 0;
        } else k.lifted += gap;
        k.lastHelp = f.ticks;
        SetPiecePayload.send(f.level, Piece.SYLAR_LIFT, down.position(), down.position().add(0, 1, 0),
                Math.min(1, k.lifted / (float) FrozenCityGeometry.LIFT_TICKS), down);
        if (k.lifted >= FrozenCityGeometry.LIFT_TICKS) lift(f, down, friend);
    }

    /** The holder's Trade Places onto someone kneeling pulls them clear at once. */
    public static void tradedPlaces(ServerPlayer holder, Entity other) {
        Fight f = fight;
        if (f == null || holder != f.holder() || !(other instanceof ServerPlayer down) || !f.kneels(down)) return;
        lift(f, down, holder);
    }

    /** Whether {@code p} is lifting someone right now (he goes for them). */
    static boolean lifting(Fight f, ServerPlayer p) {
        for (Kneel k : f.kneeling.values())
            if (p.getUUID().equals(k.lifter) && f.ticks - k.lastHelp <= FrozenCityGeometry.LIFT_GAP) return true;
        return false;
    }

    private static void lift(Fight f, ServerPlayer down, ServerPlayer friend) {
        f.kneeling.remove(down.getUUID());
        stand(down, true);
        down.setHealth(Math.max(1, down.getMaxHealth() * FrozenCityGeometry.LIFTED));
        f.sound(down.position(), SoundEvents.PLAYER_LEVELUP, 0.6F, 1.6F);
        SetPiecePayload.send(f.level, Piece.SYLAR_LIFT, down.position(), down.position().add(0, 1, 0), 1, down);
        down.sendSystemMessage(Component.translatable("story.heroesevolved.sylar.city.lifted", friend.getDisplayName()).withStyle(ChatFormatting.GREEN));
        if (friend != down) friend.sendSystemMessage(Component.translatable("story.heroesevolved.sylar.city.you_lifted", down.getDisplayName()).withStyle(ChatFormatting.GREEN));
    }

    private static void stand(ServerPlayer p, boolean lifted) {
        ArmPosePayload.clearIf(p, ArmPose.TIME_KNEEL);
        ArmPosePayload.clearIf(p, ArmPose.TIME_KNELT);
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    /** On one knee, they stay there: held where they dropped, the kneel kept. */
    private static void tickKneeling(Fight f) {
        for (Kneel k : List.copyOf(f.kneeling.values())) {
            ServerPlayer p = k.player;
            if (p.hasDisconnected() || !f.party.contains(p)) { f.kneeling.remove(p.getUUID()); continue; }
            if (p.position().distanceToSqr(k.at) > 0.25) SylarMoves.place(p, new Vec3(k.at.x, p.getY(), k.at.z));
            if (f.ticks % 20 == 0) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 9, false, false, false));
            ArmPosePayload.Playing playing = ArmPosePayload.gesture(p);
            if (playing == null || playing.pose() == ArmPose.TIME_KNEEL && playing.age() >= TimeMotion.KNELT
                    || playing.pose() == ArmPose.TIME_KNELT && playing.age() % 10 < 1) ArmPosePayload.show(p, ArmPose.TIME_KNELT, 30);
            if (k.lifter != null && f.ticks - k.lastHelp > FrozenCityGeometry.LIFT_GAP) { k.lifter = null; k.lifted = 0; }
        }
    }

    /**
     * Everyone who fights is down: all but a holder kneeling at the breach (and not lifting anyone), and at least one of
     * them down. It has to last {@link FrozenCityGeometry#ALL_DOWN_TICKS} before everyone goes home.
     */
    private static boolean everyoneDown(Fight f) {
        ServerPlayer holder = f.holder();
        boolean anyDown = false, anyUp = false;
        for (ServerPlayer p : f.party) {
            if (p.isSpectator() || p.isCreative() || p.level() != f.level) continue;
            if (p == holder) { if (!WayBackHold.kneeling() || lifting(f, p)) anyUp = true; continue; }
            if (f.kneeling.containsKey(p.getUUID())) anyDown = true; else anyUp = true;
        }
        return anyDown && !anyUp;
    }

    /** Nothing hurts someone on one knee. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void spared(LivingIncomingDamageEvent event) {
        if (kneeling(event.getEntity()) && !com.jayptucker.heroesevolved.combat.BossGear.unstoppable(event.getSource())) event.setCanceled(true);
    }

    // ------------------------------------------------------------------
    // The holder, and the city
    // ------------------------------------------------------------------

    /** How much faster the hold drains now: {@link WayBackHold#PRESSED} times while he is on the avenue near the holder. */
    public static double pressure(ServerPlayer holder) {
        Fight f = fight;
        if (f == null || f.phase != 2 || f.transition > 0 || f.beatenAt >= 0) return 1;
        return f.sylar.distanceTo(holder) <= WayBackHold.PRESSED_REACH ? WayBackHold.PRESSED : 1;
    }

    /** Breaks a patch of the city round {@code at} ({@code r} out), remembering it to put back. Never the road under it. */
    static void breakWall(Fight f, BlockPos at, int r) {
        int street = com.jayptucker.heroesevolved.time.intro.city.CityGrid.STREET_Y;
        boolean any = false;
        for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++) {
            BlockPos pos = at.offset(dx, dy, dz);
            if (pos.getY() < street || !f.level.hasChunkAt(pos)) continue;
            BlockState state = f.level.getBlockState(pos);
            if (state.isAir() || state.getDestroySpeed(f.level, pos) < 0) continue;
            f.level.destroyBlock(pos, false);
            any = true;
        }
        if (any) FrozenCityThrow.dent(f, at.getX() - r, at.getZ() - r, at.getX() + r, at.getZ() + r);
    }

    /** Whether {@code to} can be seen from {@code from} (no block in between). */
    static boolean seen(ServerLevel level, Vec3 from, Vec3 to, Entity looker) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, looker)).getType() == HitResult.Type.MISS;
    }

    // ------------------------------------------------------------------
    // What a telepath reads, and the console
    // ------------------------------------------------------------------

    /** Telepathy's Read Mind on him: the move he means next. */
    public static String mindLine() {
        Fight f = fight;
        if (f == null) return "";
        if (f.casting != null) return Component.translatable("story.heroesevolved.sylar.city.move." + f.casting.id()).getString();
        return Component.translatable("story.heroesevolved.sylar.city.mind").getString();
    }

    /** Where the fight is, for the console. */
    public static String status() {
        Fight f = fight;
        if (f == null) return "";
        StringBuilder out = new StringBuilder("Sylar: phase ").append(f.phase).append(", ")
                .append(Math.round(f.sylar.getHealth())).append("/").append(Math.round(f.sylar.getMaxHealth())).append(" health");
        if (f.beatenAt >= 0) out.append(", beaten (one hit left)");
        else if (f.paused) out.append(", paused");
        else if (f.transition > 0) out.append(", changing phase");
        else if (f.casting != null) out.append(", winding up ").append(f.casting.id());
        if (f.stagger > 0) out.append(", staggered");
        if (f.broken > 0) out.append(", guard broken");
        else if (f.stance > 0) out.append(", guard worn ").append(Math.round(f.stance * 100)).append("%");
        if (f.recover > 0) out.append(", open after a string");
        if (f.crash > 0) out.append(", crashed");
        if (f.spent > 0) out.append(", spent");
        if (f.shellAge >= 0) out.append(", shelled");
        if (f.reaching) out.append(", reaching for the holder");
        if (f.perch != null) out.append(", up on a roof");
        if (!f.kneeling.isEmpty()) out.append(", ").append(f.kneeling.size()).append(" on one knee");
        if (f.gear.overgeared()) out.append(", plain caps x").append(String.format(java.util.Locale.ROOT, "%.2f", f.gear.plainCap()));
        return out.toString();
    }

    /** The console's Next phase. */
    public static String nextPhase() {
        Fight f = fight;
        if (f == null) return "Sylar's second fight isn't running (it starts at the stab).";
        if (f.phase >= 3 || f.transition > 0) return "He is already in his last phase (or changing).";
        f.sylar.setHealth(f.sylar.getMaxHealth() * (f.phase == 1 ? FrozenCityGeometry.PHASE_TWO : FrozenCityGeometry.PHASE_THREE) - 1);
        startTransition(f, f.phase + 1);
        return "Sylar goes to phase " + (f.phase + 1) + ".";
    }

    /** The console's Stagger him. */
    public static String staggerNow() {
        Fight f = fight;
        if (f == null) return "Sylar's second fight isn't running (it starts at the stab).";
        breakConcentration(f);
        return "Sylar staggers (the holder's bar is refunded a little).";
    }

    /** The console's Break his guard. */
    public static String breakGuardNow() {
        Fight f = fight;
        if (f == null) return "Sylar's second fight isn't running (it starts at the stab).";
        if (f.broken > 0 || f.transition > 0 || f.beatenAt >= 0) return "Not now: his guard is already down, or he is changing phase or beaten.";
        FrozenCityStance.breakOpen(f);
        return "Sylar's guard breaks.";
    }

    /** The console's One hit left. */
    public static String pinNow() {
        Fight f = fight;
        if (f == null) return "Sylar's second fight isn't running (it starts at the stab).";
        beaten(f);
        return "Sylar is down to one hit.";
    }

    /** The console's Knock down: everyone but the holder drops to one knee. */
    public static String knockDownAll() {
        Fight f = fight;
        if (f == null) return "Sylar's second fight isn't running (it starts at the stab).";
        int n = 0;
        for (ServerPlayer p : f.party) if (!p.isCreative() && !p.isSpectator() && knockDown(p)) n++;
        return n == 0 ? "Nobody to knock down (the holder never drops)." : n + " fighter(s) on one knee.";
    }

    /** The console's Lift everyone. */
    public static String liftAll() {
        Fight f = fight;
        if (f == null) return "Sylar's second fight isn't running (it starts at the stab).";
        int n = f.kneeling.size();
        for (Kneel k : List.copyOf(f.kneeling.values())) lift(f, k.player, k.player);
        return n == 0 ? "Nobody is kneeling." : n + " lifted.";
    }

    /** The console's Cast: makes him start {@code id} now on the nearest fighter. */
    public static String castNow(String id) {
        Fight f = fight;
        if (f == null) return "Sylar's second fight isn't running (it starts at the stab).";
        FrozenCityMoves.Move move = FrozenCityMoves.byId(id);
        if (move == null) return "No move \"" + id + "\". Moves: " + String.join(", ", FrozenCityMoves.ids());
        List<ServerPlayer> fighters = f.fighters();
        if (fighters.isEmpty()) return "Nobody to cast it at.";
        FrozenCityMoves.cancel(f);
        f.stagger = f.spent = f.crash = f.recover = 0;
        if (f.broken > 0) { f.broken = 0; f.stance = 0; f.sylar.stance(0); }
        ServerPlayer near = fighters.stream().min(Comparator.comparingDouble(p -> p.distanceToSqr(f.sylar))).orElseThrow();
        return FrozenCityMoves.start(f, move, near) ? "Sylar winds up " + id + "." : "He couldn't (" + id + " needs something here it hasn't got).";
    }

    /** The console's Pause and Resume: he stands still and chooses nothing, though a cast from the console still plays. */
    public static String pause(boolean on) {
        Fight f = fight;
        if (f == null) return "Sylar's second fight isn't running (it starts at the stab).";
        f.paused = on;
        if (on) { FrozenCityMoves.cancel(f); f.sylar.getNavigation().stop(); }
        return on ? "Sylar waits (he chooses nothing until resumed; cast still works)." : "Sylar fights again.";
    }

    /** Every move's id, for the console's suggestions. */
    public static List<String> moves() { return FrozenCityMoves.ids(); }

    /** For tests: the fight's state. */
    static @Nullable Fight state() { return fight; }
}
