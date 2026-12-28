package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.service.Elements;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.ComboRunPayload;
import com.jayptucker.heroesevolved.network.ComboStatePayload;
import com.jayptucker.heroesevolved.network.ComboWindowPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Power combos (Trello #266, December 2026): two players whose powers work together, both within {@link #RANGE} blocks
 * of a foe, see it glow; one presses the Combo key (C) on it, a window opens for {@link #WINDOW} ticks, and when the
 * other presses it too the two play a shared move that neither power could make alone: Thousand Thunders (Space-Time
 * and Electrokinesis), Ice Storm (Cryokinesis and Electrokinesis), Snowslide (Vibe and Cryokinesis) and the rest in
 * {@link #COMBOS}. Not every pair has one, and a pair has one at most. A combo hits hard and leaves both players a minute
 * to wait. Aurora and Sunborn have the one with no foe in it, which is its own class ({@code combo/TrueBlue}).
 *
 * <p>This class is the engine, as {@link FightingStyles} is for fighting styles: who can combo with whom, which foes
 * glow, the window and the second press, paying, holding the foe still, halving what the two take while it plays, the
 * blow and its splash, the cooldown, the camera, and cleanup on death, logout and dimension change. A combo itself is
 * one {@link Combo} in the {@code combo} package; add it to {@link #COMBOS}. Combos replaced the solo finishers that
 * were on this key until December 2026. What the player sees is in {@code docs/power-combos.md}.</p>
 *
 * <p>The helpers for a scripted move ({@link #glide}, {@link #hover}, {@link #face}, {@link #flinch}, {@link #later} and
 * the rest) are used by the class Ultimates too.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PowerCombos {
    /** The Power Level both players need. */
    public static final int UNLOCK_LEVEL = 3;
    /** Both players must be this close to the foe's body (to its nearest part, from their middle): the card's eight blocks. */
    public static final double RANGE = 8;
    /** The server allows this much more, for a client a tick behind. */
    public static final double SLACK = 1;
    /** How far the server looks for partners to tell a client about. */
    public static final double PARTNER_RANGE = 24;
    /** How long the window stays open for the second press (the card: five to ten seconds). */
    public static final int WINDOW = 160;
    /** The table's starting cost (each) and the cooldown, before {@code combo_<id>} in power_balance.json scales them. */
    public static final int BASE_ENERGY = 20, BASE_COOLDOWN = 1200;
    /** The blow: {@code BASE_DAMAGE + PER_LEVEL} times the pair's average Power Level (28 at Level 3, 40 at Level 20). */
    public static final float BASE_DAMAGE = 26, PER_LEVEL = .7F;
    /** What spills on other foes near the struck one: this share of the blow, to at most {@link #SPLASH_COUNT}. */
    public static final float SPLASH = .4F;
    public static final double SPLASH_RADIUS = 4;
    public static final int SPLASH_COUNT = 4;

    /** Never glows and never takes a combo (story people, civilians, a shapeshifter's decoy). */
    public static final TagKey<EntityType<?>> NO_COMBO = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "no_combo"));
    /** Takes a combo's blow but is never held still for it (bosses): its fight goes on, and the combo follows it. */
    public static final TagKey<EntityType<?>> UNHELD = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "combo_unheld"));

    private static final String OFF = "heroesevolved_combos_off";
    /** On a mob whose AI a combo switched off, so a crash mid-move can't leave it frozen for good. */
    private static final String HELD = "heroesevolved_combo_held";
    /** On a player a move holds up ({@link #hover}), for the same reason. */
    private static final String FLOATING = "heroesevolved_finisher_floating";

    /** One combo: two powers, their beats, the blow. */
    public interface Combo {
        /** The name in lang files and docs: {@code combo.heroesevolved.<id>}; also its balance entry, {@code combo_<id>}. */
        String id();
        /** The power whose player is {@link Run#first}. */
        ResourceLocation first();
        /** The power whose player is {@link Run#second}. */
        ResourceLocation second();
        /** The whole move, in ticks. */
        int ticks();
        /** The tick the blow lands. */
        int landAt();
        /** Whether the engine keeps a held foe where it stood (false for a combo that moves it itself, with {@link #carry}). */
        default boolean pins() { return true; }
        /**
         * How high above the foe's feet the move reaches (a lifted foe, a breach or a cloud overhead), so the combo camera
         * keeps all of it in view.
         */
        default double rise() { return 0; }
        /** The move's opening (age 0): poses, the first pieces. */
        void start(Run run);
        /** Every tick after the opening, ages 1 to {@link #ticks()}. */
        void tick(Run run);
        /** The blow, at {@link #landAt()}: {@link #strike} with a power's own kind of hit, then {@link #splash}. */
        void land(Run run);
        /** Always called last: tidy anything the move left. {@code broken} if it was cut short. */
        default void end(Run run, boolean broken) {}
    }

    /** One combo playing. */
    public static final class Run {
        public final Combo combo;
        /** The player with {@link Combo#first()}'s power, and the one with {@link Combo#second()}'s. */
        public final ServerPlayer first, second;
        public final LivingEntity target;
        /**
         * The world the move plays in, fixed as it begins: a player who changes world mid-move (it breaks the move)
         * mustn't take the move's last packets, the cut among them, to the world they went to.
         */
        private final ServerLevel level;
        /** Where the combo stood its foe when the move began ({@link PowerCombos#feet}): a held foe's own feet. */
        public final Vec3 anchor;
        /** Where the foe's own feet were: a held foe is kept here. */
        final Vec3 stood;
        /**
         * Where a shape that stands on the ground stands for this foe ({@link PowerCombos#rooted}): the ground under a
         * foe hovering a little way up, else {@link #anchor}. Rock, a cone or a frame rises from here, {@link #tall()} high.
         */
        public final Vec3 ground;
        /** Whether the foe is held still (false for a boss, which fights on). */
        public final boolean held;
        /** The blow, fixed as the move begins. */
        public final float damage;
        /** For the combo's own state between ticks. */
        public Object state;
        int age;
        boolean landed, aiOff;
        final Set<ServerPlayer> glided = new HashSet<>();

        Run(Combo combo, ServerPlayer first, ServerPlayer second, LivingEntity target) {
            this.combo = combo;
            this.first = first;
            this.second = second;
            this.target = target;
            this.level = first.serverLevel();
            this.anchor = feet(target, 1);
            this.stood = target.position();
            this.ground = rooted(target.level(), anchor);
            this.held = holds(target);
            this.damage = damage(first, second);
        }

        public int age() { return age; }
        public ServerLevel level() { return level; }
        public boolean landed() { return landed; }
        /** Where the foe is now ({@link PowerCombos#feet}): where it was held, or (a boss) where it has gone. */
        public Vec3 foe() { return target.isAlive() ? feet(target, 1) : anchor; }
        /** How tall and wide the combo draws round the foe ({@link PowerCombos#height}, {@link PowerCombos#width}). */
        public float height() { return PowerCombos.height(target); }
        public float width() { return PowerCombos.width(target); }
        /** How tall a shape standing on {@link #ground} is to reach the top of the foe. */
        public float tall() { return height() + (float) (anchor.y - ground.y); }
        public List<ServerPlayer> players() { return List.of(first, second); }
        /** The other player, from either one. */
        public ServerPlayer other(ServerPlayer p) { return p == first ? second : first; }
    }

    /** A pair that can combo: which combo, and who plays which part. */
    public record Match(Combo combo, ServerPlayer first, ServerPlayer second) {
        public ServerPlayer other(ServerPlayer p) { return p == first ? second : first; }
    }

    /** A first press waiting for the second. */
    private static final class Invite {
        final ServerPlayer starter;
        final LivingEntity target;
        final long until;
        /** Everyone told about it, so they can be told it closed. */
        final Set<ServerPlayer> told = new HashSet<>();

        Invite(ServerPlayer starter, LivingEntity target, long until) {
            this.starter = starter;
            this.target = target;
            this.until = until;
        }
    }

    /** Every combo built. */
    private static final List<Combo> COMBOS = List.of(
            com.jayptucker.heroesevolved.combo.ThousandThunders.COMBO,
            com.jayptucker.heroesevolved.combo.LiveWater.COMBO,
            com.jayptucker.heroesevolved.combo.ThermalShock.COMBO,
            com.jayptucker.heroesevolved.combo.Comet.COMBO,
            com.jayptucker.heroesevolved.combo.IceAge.COMBO,
            com.jayptucker.heroesevolved.combo.IceStorm.COMBO,
            com.jayptucker.heroesevolved.combo.Snowslide.COMBO,
            com.jayptucker.heroesevolved.combo.Elsewhen.COMBO,
            com.jayptucker.heroesevolved.combo.Stormgate.COMBO,
            com.jayptucker.heroesevolved.combo.GlassChoir.COMBO,
            com.jayptucker.heroesevolved.combo.Railgun.COMBO,
            com.jayptucker.heroesevolved.combo.Synapse.COMBO,
            com.jayptucker.heroesevolved.combo.EndlessFall.COMBO,
            com.jayptucker.heroesevolved.combo.ManyDoors.COMBO,
            com.jayptucker.heroesevolved.combo.Firewhirl.COMBO,
            com.jayptucker.heroesevolved.combo.Eruption.COMBO,
            com.jayptucker.heroesevolved.combo.Jawbreaker.COMBO,
            com.jayptucker.heroesevolved.combo.DropHammer.COMBO,
            com.jayptucker.heroesevolved.combo.Earthfall.COMBO,
            com.jayptucker.heroesevolved.combo.EchoChamber.COMBO,
            com.jayptucker.heroesevolved.combo.Containment.COMBO,
            com.jayptucker.heroesevolved.combo.WarHorn.COMBO,
            com.jayptucker.heroesevolved.combo.GroundZero.COMBO,
            com.jayptucker.heroesevolved.combo.BottledSun.COMBO,
            com.jayptucker.heroesevolved.combo.WorstFear.COMBO,
            com.jayptucker.heroesevolved.combo.Overclock.COMBO);

    private static final Map<UUID, Run> RUNS = new HashMap<>();
    private static final Map<UUID, Long> READY_AT = new HashMap<>();
    private static final Map<UUID, Invite> INVITES = new LinkedHashMap<>();
    private static final Map<UUID, ComboStatePayload> SENT = new HashMap<>();

    private PowerCombos() {}

    // ------------------------------------------------------------------
    // Who combos with whom
    // ------------------------------------------------------------------

    /** Every combo built, for menus, tests and the admin console. */
    public static List<Combo> all() { return COMBOS; }

    public static Combo byId(String id) {
        for (Combo c : COMBOS) if (c.id().equals(id)) return c;
        return null;
    }

    /** Whether this player wields {@code power} now: their own, or one an empath channels or an absorber holds. */
    public static boolean wields(ServerPlayer player, ResourceLocation power) {
        return PlayerProgressionService.getPowerLevel(player) >= UNLOCK_LEVEL && holds(player, power);
    }
    /** {@link #wields}, whatever their Power Level: for what the story teaches two people sooner ({@code reborn/ColdRoom.teaches}). */
    public static boolean holds(ServerPlayer player, ResourceLocation power) {
        if (com.jayptucker.heroesevolved.mimicry.MimicryService.borrower(player) && !PowerRules.canAct(player)) return false;
        return FightingStyles.wields(player, power);
    }

    /**
     * Whether any two-player move at all is this player's to come to, whatever their Power Level is now: one of {@link #COMBOS}, or True Blue.
     * Eight of the new world's ten powers have none, so nothing may send their players to one ({@code journal/Objectives.listed}).
     */
    public static boolean any(ServerPlayer player) {
        return com.jayptucker.heroesevolved.combo.TrueBlue.theirs(player) || COMBOS.stream().anyMatch(c -> holds(player, c.first()) || holds(player, c.second()));
    }

    /** The combo these two can play, with its parts given out, or null. */
    public static Match match(ServerPlayer a, ServerPlayer b) {
        if (a == b) return null;
        for (Combo c : COMBOS) {
            if (wields(a, c.first()) && wields(b, c.second())) return new Match(c, a, b);
            if (wields(b, c.first()) && wields(a, c.second())) return new Match(c, b, a);
        }
        return null;
    }

    /**
     * Whether {@code other} could be {@code player}'s partner: any player who isn't their foe. A teammate counts even while
     * the team spars (sparring partners may hurt each other, but they are still on one side).
     */
    public static boolean partners(ServerPlayer player, ServerPlayer other) {
        return other != player && other.level() == player.level() && (Allies.allied(player, other) || Allies.spares(player, other));
    }

    public static boolean enabled(ServerPlayer player) {
        return !player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(OFF);
    }

    /** Shift + C: combos off (a player who'd rather not be pulled into one) or on again. Saved with the player. */
    public static void toggle(ServerPlayer player) {
        var kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        boolean on = !enabled(player);
        kept.putBoolean(OFF, !on);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        if (!on) close(INVITES.get(player.getUUID()), false);
        player.displayClientMessage(Component.translatable(on ? "combo.heroesevolved.on" : "combo.heroesevolved.off")
                .withStyle(on ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
        sync(player, true);
    }

    /**
     * Whether this player could take part in a combo now (not checking the foe or a partner). Not during their own Super
     * ({@link Ultimates#canUse} refuses one during a combo in turn): both script the body, its hover and the camera, and
     * the one that ended first let the other's flier fall. Not in a Vibe vision either, from its first flicker: their
     * power keys belong to the vision, and they are, or are about to be, out of their body ({@code PowerRules.canAct}
     * asks only the second).
     */
    public static boolean ready(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && enabled(player) && !running(player)
                && PowerRules.canAct(player) && !player.isPassenger() && !player.isFallFlying()
                && !Ultimates.running(player) && !com.jayptucker.heroesevolved.vibe.VibeVisions.watching(player)
                && now(player) >= readyAt(player);
    }

    // ------------------------------------------------------------------
    // Which foes
    // ------------------------------------------------------------------

    /**
     * The part of the rule both sides can answer from what every client knows: alive, not story or civilian, and an enemy
     * (a monster, a creature fighting, or a player where PvP is on). Bosses count: they take the blow without being held.
     */
    public static boolean looksComboable(Player viewer, LivingEntity target, boolean pvp) {
        if (target == viewer || !target.isAlive() || target.isRemoved() || target.isInvulnerable() || target.isSpectator()) return false;
        if (target.getType().is(NO_COMBO) || target instanceof AbstractVillager) return false;
        if (target instanceof Player other) return pvp && !other.isCreative() && !other.isAlliedTo(viewer);
        if (!(target instanceof Mob mob)) return false;
        if (mob instanceof OwnableEntity pet && viewer.getUUID().equals(pet.getOwnerUUID())) return false;
        return mob instanceof Enemy || mob.isAggressive();
    }

    /** Whether {@code player} may combo {@code target} (not checking range or a partner). */
    public static boolean comboable(ServerPlayer player, LivingEntity target) {
        boolean pvp = target instanceof Player other && player.canHarmPlayer(other);
        boolean hunting = target instanceof Mob mob && mob.getTarget() == player;
        if (!looksComboable(player, target, pvp) && (!hunting || !target.isAlive() || target.isRemoved()
                || target.getType().is(NO_COMBO))) return false;
        if (target instanceof ServerPlayer other && RUNS.containsKey(other.getUUID())) return false;
        return StyleHits.hostile(player, target) && playing(target) == null;
    }

    /** Within {@link #RANGE} of the foe's body ({@link #reach}), with {@code slack} more. */
    public static boolean near(Entity player, Entity target, double slack) {
        return player.level() == target.level() && reach(player, target) <= RANGE + slack;
    }

    // ------------------------------------------------------------------
    // The foe's body: how far it is, where a combo aims and how big it draws. One answer for the server, the art and
    // the camera, so a Warden, the Rift Wither (5.2 by 8.8 blocks) and the Ender Dragon (a sixteen-block box of air
    // round its parts) are comboed like anything else.
    // ------------------------------------------------------------------

    /**
     * How far round a player to look for a foe that might be in reach: a body's nearest part can be much nearer than
     * the middle an entity search goes by (the Ender Dragon's is up to nine blocks from its wingtip or head).
     */
    public static final double SEARCH = RANGE + 10;
    /** The art never draws round more than this: a body's width, then its height. */
    public static final float MAX_WIDTH = 3.5F, MAX_HEIGHT = 5;
    /** A shape that stands on the ground reaches down to it from a foe at most this far above it (a hovering boss). */
    public static final double ROOT_GAP = 3;

    /** Whether a combo holds {@code target} still: anything but a boss ({@link #UNHELD}) or a player. */
    public static boolean holds(Entity target) {
        return !target.getType().is(UNHELD) && !(target instanceof Player);
    }

    /**
     * How far {@code player}'s middle is from the nearest part of {@code target}: its box, or for a body made of parts
     * (the Ender Dragon) the nearest part's. Feet to feet, a dragon whose middle hung nine blocks off couldn't be comboed
     * by two players standing at its wing.
     */
    public static double reach(Entity player, Entity target) {
        Vec3 from = player.getBoundingBox().getCenter();
        double best = Double.MAX_VALUE;
        if (target.isMultipartEntity() && target.getParts() != null)
            for (Entity part : target.getParts()) if (placed(target, part)) best = Math.min(best, distance(part.getBoundingBox(), from));
        return best == Double.MAX_VALUE ? distance(target.getBoundingBox(), from) : best;
    }

    /**
     * Whether a part has been put on its body: a dragon's parts wait at the world's origin until its first tick with its
     * mind on (a dragon whose AI is off never places them), and an unplaced part answers for nothing.
     */
    private static boolean placed(Entity whole, Entity part) {
        return part.getBoundingBox().intersects(whole.getBoundingBox().inflate(4));
    }

    private static double distance(net.minecraft.world.phys.AABB box, Vec3 p) {
        double x = Mth.clamp(p.x, box.minX, box.maxX), y = Mth.clamp(p.y, box.minY, box.maxY), z = Mth.clamp(p.z, box.minZ, box.maxZ);
        return p.distanceTo(new Vec3(x, y, z));
    }

    /** The body a combo aims at: the Ender Dragon's chest (its own box is mostly air) once placed, anything else itself. */
    public static Entity body(Entity target) {
        if (!(target instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon)) return target;
        Entity chest = com.jayptucker.heroesevolved.endgame.SealGeometry.body(dragon);
        return placed(dragon, chest) ? chest : dragon;
    }

    /** How wide the combo draws round {@code target}: its body's width, at most {@link #MAX_WIDTH}. */
    public static float width(Entity target) { return Math.min(body(target).getBbWidth(), MAX_WIDTH); }

    /** How tall the combo draws round {@code target}: its body's height, at most {@link #MAX_HEIGHT}. */
    public static float height(Entity target) { return Math.min(body(target).getBbHeight(), MAX_HEIGHT); }

    /**
     * Where the combo stands its foe at {@code partial}: its body's feet (the Dragon's chest's). A body taller than
     * {@link #MAX_HEIGHT} (the Rift Wither, 8.8 blocks) is drawn round from its feet up, to its chest: framed round its
     * middle instead, everything the art stands round it (copies, frost, breaches) hung in the air above the floor.
     */
    public static Vec3 feet(Entity target, float partial) {
        return body(target).getPosition(partial);
    }

    /** The middle of what the combo aims at (where the players face, where a blow is drawn landing). */
    public static Vec3 middle(Entity target, float partial) {
        return feet(target, partial).add(0, height(target) * .5, 0);
    }

    /**
     * Where a shape that stands on the ground (a jaw of rock, a cone, a hammer's frame) meets it under {@code feet}: the
     * ground, if it is within {@link #ROOT_GAP} below (a hovering boss), so the shape rises from it to the body; else
     * {@code feet} itself (on the ground already, or a flier high up, round which the shape forms in the air).
     */
    public static Vec3 rooted(net.minecraft.world.level.Level level, Vec3 feet) {
        net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(feet.add(0, .05, 0),
                feet.add(0, -ROOT_GAP, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getLocation().y >= feet.y - .2 ? feet : hit.getLocation();
    }

    /** The combo already playing on this foe, if any. */
    public static Run playing(LivingEntity target) {
        for (Run run : RUNS.values()) if (run.target == target) return run;
        return null;
    }

    /** Whether a combo has this player now, True Blue included. */
    public static boolean running(ServerPlayer player) {
        return RUNS.containsKey(player.getUUID()) || com.jayptucker.heroesevolved.combo.TrueBlue.running(player);
    }

    public static Run run(ServerPlayer player) { return RUNS.get(player.getUUID()); }

    /** Every combo playing now, once each (the admin console). */
    public static List<Run> live() { return RUNS.values().stream().distinct().toList(); }

    /** The foe this player's open window is on, or null (the admin console). */
    public static LivingEntity waitingOn(ServerPlayer player) {
        Invite invite = INVITES.get(player.getUUID());
        return invite != null && valid(invite) ? invite.target : null;
    }

    /** Closes every open window (the admin console). Returns how many. */
    public static int closeAll() {
        int n = 0;
        for (Invite invite : List.copyOf(INVITES.values())) { close(invite, false); n++; }
        return n;
    }

    // ------------------------------------------------------------------
    // The key
    // ------------------------------------------------------------------

    /**
     * The Combo key on {@code targetId} (or -1 for none). Joins a partner's open window if there is one this player can
     * join (the second press plays the combo), or opens this player's own on the foe (the first press). Returns whether
     * anything happened.
     */
    public static boolean press(ServerPlayer player, int targetId) {
        if (!ready(player) || PlayerProgressionService.getPowerLevel(player) < UNLOCK_LEVEL) return false;
        Entity aimed = targetId >= 0 ? player.level().getEntity(targetId) : null;
        // The second press: a partner's window on a foe we are both near.
        Invite best = null;
        for (Invite invite : List.copyOf(INVITES.values())) {
            if (invite.starter == player || !valid(invite)) continue;
            if (!partners(invite.starter, player) || match(invite.starter, player) == null) continue;
            if (!near(player, invite.target, SLACK) || !comboable(player, invite.target)) continue;
            if (best == null || invite.target == aimed
                    || invite.target.distanceToSqr(player) < best.target.distanceToSqr(player) && best.target != aimed) best = invite;
        }
        if (best != null) return join(best, player);
        // The first press: a foe in reach with a partner near it.
        if (!(aimed instanceof LivingEntity target) || !near(player, target, SLACK) || !comboable(player, target)
                || !sees(player, target)) return false;
        if (snuffed(player)) return false;
        List<ServerPlayer> partners = partnersNear(player, target);
        if (partners.isEmpty()) {
            player.displayClientMessage(Component.translatable("combo.heroesevolved.alone").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        Invite old = INVITES.get(player.getUUID());
        if (old != null && old.target == target && valid(old)) return false;
        close(old, false);
        Invite invite = new Invite(player, target, now(player) + WINDOW);
        INVITES.put(player.getUUID(), invite);
        invite.told.add(player);
        invite.told.addAll(partners);
        for (ServerPlayer p : invite.told) tell(p, invite);
        PowerCombos.sound(player.serverLevel(), middle(target, 1), SoundEvents.AMETHYST_BLOCK_RESONATE, 1F, 1.4F);
        for (ServerPlayer p : partners) p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, .8F, 1.5F);
        return true;
    }

    /**
     * Whether {@code player} can see {@code target}: its eye, or the body a combo aims at (the Ender Dragon's eye is high
     * in its box, so a dragon perched behind the portal's pillar was out of sight while its chest was in plain view).
     */
    private static boolean sees(ServerPlayer player, LivingEntity target) {
        if (player.hasLineOfSight(target)) return true;
        return player.level().clip(new net.minecraft.world.level.ClipContext(player.getEyePosition(), middle(target, 1),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player))
                .getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** The players who could answer {@code player}'s press on {@code target} now. */
    public static List<ServerPlayer> partnersNear(ServerPlayer player, LivingEntity target) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer other : player.serverLevel().players())
            if (partners(player, other) && ready(other) && near(other, target, SLACK) && match(player, other) != null
                    && comboable(other, target)) out.add(other);
        return out;
    }

    private static boolean valid(Invite invite) {
        return invite.starter.isAlive() && !invite.starter.isRemoved() && invite.target.isAlive() && !invite.target.isRemoved()
                && invite.starter.level() == invite.target.level() && now(invite.starter) <= invite.until
                && ready(invite.starter) && near(invite.starter, invite.target, SLACK + 4);
    }

    private static boolean snuffed(ServerPlayer player) {
        for (Combo c : COMBOS) for (ResourceLocation power : List.of(c.first(), c.second()))
            if (wields(player, power) && Elements.snuffed(player, power)) {
                Elements.fizzle(player, power, false);
                player.displayClientMessage(Elements.reason(power), true);
                return true;
            }
        return false;
    }

    /** The second press: both pay, and the combo starts. */
    private static boolean join(Invite invite, ServerPlayer joiner) {
        Match m = match(invite.starter, joiner);
        if (m == null) return false;
        if (snuffed(joiner)) return false;
        int cost = cost(m.combo());
        // Too tired to pay: the joiner is turned away and the window stays open for another partner (a tired press
        // closing it let one player shut every window near them); a starter who can no longer pay closes it.
        for (ServerPlayer p : List.of(joiner, invite.starter)) {
            if (cost > 0 && PlayerEnergyService.getStamina(p) < cost) {
                PlayerEnergyService.refused(p);
                Component tired = Component.translatable("combo.heroesevolved.tired", p.getDisplayName());
                for (ServerPlayer q : List.of(m.first(), m.second())) q.displayClientMessage(tired, true);
                if (p == invite.starter) close(invite, false);
                return false;
            }
        }
        for (ServerPlayer p : List.of(m.first(), m.second())) {
            if (cost > 0 && PlayerEnergyService.tryConsume(p, cost)) MasteryService.awardEnergySpent(p, cost);
        }
        close(invite, true);
        start(m, invite.target);
        return true;
    }

    /** Ends a window, telling everyone who was told it opened. */
    private static void close(Invite invite, boolean played) {
        if (invite == null || INVITES.get(invite.starter.getUUID()) != invite) return;
        INVITES.remove(invite.starter.getUUID());
        for (ServerPlayer p : invite.told)
            if (p.connection != null)
                PacketDistributor.sendToPlayer(p, new ComboWindowPayload(invite.starter.getId(), invite.target.getId(), "", 0, played));
    }

    private static void tell(ServerPlayer p, Invite invite) {
        if (p.connection == null) return;
        Match m = match(invite.starter, p == invite.starter ? firstPartner(invite) : p);
        String id = m == null ? "" : m.combo().id();
        PacketDistributor.sendToPlayer(p, new ComboWindowPayload(invite.starter.getId(), invite.target.getId(), id,
                (int) Math.max(1, invite.until - now(p)), false));
    }

    private static ServerPlayer firstPartner(Invite invite) {
        for (ServerPlayer p : invite.told) if (p != invite.starter) return p;
        return invite.starter;
    }

    /** The balance entry for a combo. */
    public static String action(Combo c) { return "combo_" + c.id(); }

    public static int cost(Combo c) { return PowerBalance.energy(action(c), BASE_ENERGY); }

    public static int cooldown(Combo c) { return PowerBalance.cooldown(action(c), BASE_COOLDOWN); }

    /** The blow for this pair: {@link #BASE_DAMAGE} plus {@link #PER_LEVEL} times their average Power Level. */
    public static float damage(ServerPlayer a, ServerPlayer b) {
        float level = (PlayerProgressionService.getPowerLevel(a) + PlayerProgressionService.getPowerLevel(b)) * .5F;
        return BASE_DAMAGE + PER_LEVEL * level;
    }

    // ------------------------------------------------------------------
    // Starting one
    // ------------------------------------------------------------------

    /** Starts {@code m} on {@code target} without the press's checks or cost (tests, previews, the admin console). */
    public static Run start(Match m, LivingEntity target) {
        Combo c = m.combo();
        Run run = new Run(c, m.first(), m.second(), target);
        for (ServerPlayer p : run.players()) {
            Run old = RUNS.get(p.getUUID());
            if (old != null) end(old, true);
            close(INVITES.get(p.getUUID()), false);
        }
        long readyAt = now(run.first) + cooldown(c);
        for (ServerPlayer p : run.players()) {
            RUNS.put(p.getUUID(), run);
            READY_AT.put(p.getUUID(), readyAt);
            face(p, middle(target, 1));
        }
        // The foe's own mind is switched off for the move (it can't turn, swing or wander), unless it fights on (a boss).
        if (run.held && target instanceof Mob mob && !mob.isNoAi()) {
            mob.setNoAi(true);
            mob.getPersistentData().putBoolean(HELD, true);
            run.aiOff = true;
        }
        for (ServerPlayer p : run.players()) {
            if (p.connection != null)
                PacketDistributor.sendToPlayer(p, new ComboRunPayload(target.getId(), run.other(p).getId(), c.ticks(), c.id()));
            sync(p, true);
        }
        com.jayptucker.heroesevolved.sounds.PowerSounds.play(run.first, c.first().getPath(),
                com.jayptucker.heroesevolved.sounds.PowerCue.HEAVY, 1.0F, false);
        com.jayptucker.heroesevolved.sounds.PowerSounds.play(run.second, c.second().getPath(),
                com.jayptucker.heroesevolved.sounds.PowerCue.HEAVY, 1.0F, false);
        Component name = Component.translatable("combo.heroesevolved." + c.id()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        for (ServerPlayer p : run.players()) p.displayClientMessage(name, true);
        c.start(run);
        return run;
    }

    // ------------------------------------------------------------------
    // Helpers for a combo's beats (the class Ultimates use the body helpers too)
    // ------------------------------------------------------------------

    /**
     * The blow: {@code hit} deals a power's own kind of damage (so statuses and cross-power rules apply). A foe held in
     * someone else's stopped time is let go first, or the blow would only be stored.
     */
    public static void strike(Run run, ServerPlayer by, java.util.function.Consumer<Float> hit) {
        LivingEntity target = run.target;
        if (!target.isAlive()) return;
        UUID holder = SpaceTimeService.holder(target);
        if (holder != null && !holder.equals(by.getUUID())) TimeStopService.release(by.getServer(), holder, target);
        target.invulnerableTime = 0;
        hit.accept(run.damage);
    }

    /** {@link #SPLASH} of the blow on up to {@link #SPLASH_COUNT} other foes near the struck one, each hit with {@code hit}. */
    public static List<LivingEntity> splash(Run run, ServerPlayer by, java.util.function.BiConsumer<LivingEntity, Float> hit) {
        List<LivingEntity> near = others(run, by, SPLASH_RADIUS, SPLASH_COUNT);
        for (LivingEntity other : near) {
            other.invulnerableTime = 0;
            hit.accept(other, run.damage * SPLASH);
        }
        return near;
    }

    /** The nearest foes to the struck one, nearest first (never the struck one, never either player). */
    public static List<LivingEntity> others(Run run, ServerPlayer by, double radius, int count) {
        Vec3 at = run.foe();
        List<LivingEntity> near = new ArrayList<>(StyleHits.foes(by, at, radius));
        near.removeIf(e -> e == run.target || e == run.first || e == run.second || !e.isAlive()
                || e instanceof ServerPlayer p && !StyleHits.hostile(run.other(by), p));
        near.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(at)));
        return near.size() > count ? near.subList(0, count) : near;
    }

    /** A flinch the foe shows without being hurt: the red flash and the hurt sound, for the beats before the blow. */
    public static void flinch(LivingEntity target) {
        if (!(target.level() instanceof ServerLevel level)) return;
        level.getChunkSource().broadcastAndSend(target, new ClientboundHurtAnimationPacket(target));
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_STRONG,
                SoundSource.PLAYERS, .55F, .9F + target.getRandom().nextFloat() * .2F);
    }

    /** A flinch with no sound at all. */
    public static void shudder(LivingEntity target) {
        if (target.level() instanceof ServerLevel level)
            level.getChunkSource().broadcastAndSend(target, new ClientboundHurtAnimationPacket(target));
    }

    /** Turns a player to look at {@code at} without moving them (the position passed is their own, as AGENTS.md says). */
    public static void face(ServerPlayer player, Vec3 at) {
        Vec3 d = at.subtract(player.getEyePosition());
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
        player.setXRot(pitch);
        if (player.connection != null)
            player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch);
    }

    /**
     * Two set pieces for a combo, one bound to each player so each power draws its own half from its own hand, both
     * carrying the foe's entity id in the seed and its feet as the origin ({@code target}: the partner's feet).
     */
    public static void show(Run run, Piece firstHalf, Piece secondHalf, float scale) {
        if (firstHalf != null) show(run.level(), firstHalf, run.anchor, run.second.position(), scale, run.first, run.target.getId());
        if (secondHalf != null) show(run.level(), secondHalf, run.anchor, run.first.position(), scale, run.second, run.target.getId());
    }

    /** A set piece with a chosen seed (a move passes an entity id through it, so the art can find both bodies). */
    public static void show(ServerLevel level, Piece piece, Vec3 origin, Vec3 target, float scale, Entity bound, int seed) {
        SetPiecePayload payload = new SetPiecePayload(piece.ordinal(), origin, target, scale, bound == null ? -1 : bound.getId(), seed, 0);
        double range = 128 + scale * 4;
        for (ServerPlayer viewer : level.players())
            if (viewer.position().distanceToSqr(origin) <= range * range
                    && !com.jayptucker.heroesevolved.time.TimeVeil.masks(viewer, origin))
                PacketDistributor.sendToPlayer(viewer, payload);
    }

    /** A sound at {@code at}. */
    public static void sound(ServerLevel level, Vec3 at, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Moves a body to {@code at} at once (a move that carries the foe or the player itself; test players too). */
    public static void move(LivingEntity body, Vec3 at) {
        if (body instanceof ServerPlayer p) { StyleHits.blink(p, at); return; }
        body.teleportTo(at.x, at.y, at.z);
        body.absMoveTo(at.x, at.y, at.z);
        body.setDeltaMovement(Vec3.ZERO);
    }

    /**
     * Puts a held foe at {@code at}, or as far toward it from where it is as open air allows (Comet's lift and throw). A
     * mob with its AI off hangs where it is put; call this every tick it moves.
     */
    public static void carry(Run run, Vec3 at) {
        LivingEntity foe = run.target;
        if (!run.held || !foe.isAlive()) return;
        Vec3 from = foe.position();
        Vec3 want = at;
        for (int i = 0; i < 6 && !run.level().noCollision(foe, foe.getDimensions(foe.getPose()).makeBoundingBox(want)); i++)
            want = from.lerp(want, .5);
        if (run.level().noCollision(foe, foe.getDimensions(foe.getPose()).makeBoundingBox(want))) move(foe, want);
        foe.resetFallDistance();
    }

    /**
     * One tick of the player's own body along a path, smoothly: {@code now} is where the path is this tick and
     * {@code next} where it is next tick. The player's client is given {@code next} ({@link
     * com.jayptucker.heroesevolved.network.GlidePayload}) and moves itself there from wherever it really is, drawing every
     * frame in between instead of jumping once a tick as a teleport would; its own collision stops it at a wall. (Given
     * the step as a velocity, a client whose tick got no packet lost that step for good: two to four blocks over a long
     * climb.) The server's copy of the velocity is swept, with a gentle pull toward the path. A test's FakePlayer has no
     * client to move it, so it is moved here.
     */
    public static void glide(ServerPlayer player, Vec3 now, Vec3 next) {
        Run run = RUNS.get(player.getUUID());
        if (run != null) run.glided.add(player);
        Vec3 error = now.subtract(player.position());
        double off = error.length();
        if (off > .5) error = error.scale(.5 / off);
        Vec3 want = next.subtract(now).add(error.scale(.25));
        Vec3 velocity = com.jayptucker.heroesevolved.speed.SpeedService.swept(player, want).subtract(player.position());
        player.resetFallDistance();
        player.setDeltaMovement(velocity);
        if (player instanceof net.neoforged.neoforge.common.util.FakePlayer || player.connection == null) {
            player.setPos(player.position().add(velocity));
        } else {
            PacketDistributor.sendToPlayer(player, new com.jayptucker.heroesevolved.network.GlidePayload(next));
        }
    }

    /** Stops a glide: the client's own velocity is zeroed, so the body doesn't coast on after the path ends. */
    public static void still(ServerPlayer player) {
        player.setDeltaMovement(Vec3.ZERO);
        if (!(player instanceof net.neoforged.neoforge.common.util.FakePlayer) && player.connection != null)
            PacketDistributor.sendToPlayer(player, new com.jayptucker.heroesevolved.network.SkyburstMotionPayload(Vec3.ZERO));
    }

    /**
     * Holds the player up (no gravity) for a move that flies them, or lets them fall again. Marked on the player, so a
     * crash mid-move can't leave them floating: the mark is cleared, with the gravity, when they log in.
     */
    public static void hover(ServerPlayer player, boolean on) {
        player.setNoGravity(on);
        if (on) player.getPersistentData().putBoolean(FLOATING, true);
        else player.getPersistentData().remove(FLOATING);
    }

    /** A job {@code ticks} from now, for what a move leaves behind after it ends (blocks put back). */
    public static void later(MinecraftServer server, int ticks, Runnable job) {
        LATER.add(new Later(server.getTickCount() + Math.max(1, ticks), job));
    }

    private record Later(long at, Runnable job) {}
    private static final List<Later> LATER = new ArrayList<>();

    // ------------------------------------------------------------------
    // Ticking, holding, ending
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!LATER.isEmpty()) {
            long now = server.getTickCount();
            for (Later job : List.copyOf(LATER)) {
                if (job.at > now) continue;
                LATER.remove(job);
                try { job.job.run(); } catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("A scripted move's later job failed", broken); }
            }
        }
        for (Invite invite : List.copyOf(INVITES.values())) if (!valid(invite)) close(invite, false);
        Set<Run> seen = new HashSet<>();
        for (Run run : List.copyOf(RUNS.values())) {
            if (!seen.add(run)) continue;
            try {
                step(run);
            } catch (RuntimeException broken) {
                HeroesEvolved.LOGGER.error("Combo {} failed", run.combo.id(), broken);
                end(run, true);
            }
        }
        if (server.getTickCount() % 10 == 0)
            for (ServerPlayer player : server.getPlayerList().getPlayers()) sync(player, false);
        // Spent cooldowns (a logout keeps one that is still running); every world shares the Overworld's game time.
        if (server.getTickCount() % 1200 == 0 && !READY_AT.isEmpty()) {
            long now = server.overworld().getGameTime();
            READY_AT.values().removeIf(at -> at <= now);
        }
    }

    private static void step(Run run) {
        for (ServerPlayer p : run.players()) {
            if (p.isRemoved() || !p.isAlive() || p.isSpectator() || p.level() != run.target.level()) { end(run, true); return; }
            if (!run.landed && !PowerRules.canAct(p)) { interrupt(run); return; }
        }
        if (!run.landed && (!run.target.isAlive() || run.target.isRemoved())) { end(run, true); return; }
        run.age++;
        if (run.held && !run.landed && run.target.isAlive() && run.combo.pins()) pin(run);
        run.combo.tick(run);
        if (run.age == run.combo.landAt()) land(run);
        if (run.age >= run.combo.ticks()) end(run, false);
    }

    private static void pin(Run run) {
        LivingEntity target = run.target;
        target.setDeltaMovement(Vec3.ZERO);
        if (target.position().distanceToSqr(run.stood) < 1e-4) return;
        target.teleportTo(run.stood.x, run.stood.y, run.stood.z);
        target.absMoveTo(run.stood.x, run.stood.y, run.stood.z);
    }

    private static void land(Run run) {
        run.landed = true;
        for (ServerPlayer p : run.players()) com.jayptucker.heroesevolved.journal.Objectives.complete(p, com.jayptucker.heroesevolved.journal.Objectives.COMBO);
        // Let go before the blow: the foe falls the way it is hit.
        restoreAi(run);
        run.combo.land(run);
        ServerLevel level = run.level();
        Vec3 at = run.foe();
        boolean dead = !run.target.isAlive() || run.target.getHealth() <= 0;
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.4F, dead ? .55F : .8F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, .7F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(level, at, 24, .26F, 8);
    }

    private static void interrupt(Run run) {
        for (ServerPlayer p : run.players())
            p.displayClientMessage(Component.translatable("combo.heroesevolved.broken").withStyle(ChatFormatting.RED), true);
        end(run, true);
    }

    /** Ends a run: the foe and the players are let go, the cameras come back, the combo tidies up. */
    public static void end(Run run, boolean broken) {
        boolean live = false;
        for (ServerPlayer p : run.players()) if (RUNS.get(p.getUUID()) == run) { RUNS.remove(p.getUUID()); live = true; }
        if (!live) return;
        restoreAi(run);
        // Cut short: every piece of it stops drawing (the art checks for a newer ULT_CUT on the same body). Sent in the
        // move's own world, to everyone who saw it: a body gone to another world is cut where the move was.
        if (broken) for (LivingEntity body : List.of(run.first, run.second, run.target)) {
            Vec3 at = body.level() == run.level() ? body.position() : run.anchor;
            SetPiecePayload.sendSeeded(run.level(), Piece.ULT_CUT, at, at, 1, body, 0, 0);
        }
        for (ServerPlayer p : run.players()) {
            if (broken) ArmPosePayload.clear(p);
            // A move cut short mid-glide stops there, or the client coasts on its last full-speed step.
            if (broken && run.glided.contains(p)) still(p);
            if (p.connection != null)
                PacketDistributor.sendToPlayer(p, new ComboRunPayload(run.target.getId(), run.other(p).getId(), 0, run.combo.id()));
        }
        try {
            run.combo.end(run, broken);
        } catch (RuntimeException e) {
            HeroesEvolved.LOGGER.error("Combo {} failed to end", run.combo.id(), e);
        }
        if (run.target.isAlive()) run.target.resetFallDistance();
    }

    private static void restoreAi(Run run) {
        if (!run.aiOff) return;
        run.aiOff = false;
        if (run.target instanceof Mob mob) {
            mob.setNoAi(false);
            mob.getPersistentData().remove(HELD);
        }
    }

    /**
     * While a combo plays, the foe can't hurt either player and everything else they take is halved. Nothing breaks it
     * but losing the power (a dampener, a stun) or leaving: it has cost them both a minute. Low priority, after evasion
     * and braces have had their say.
     *
     * <p>Only the blow may kill: a held foe takes no fire nobody threw (fire ticks, a fire block) until it lands. Comet
     * sets its foe alight as it rises, and two fire ticks took a weak foe's last heart before the blow, breaking the
     * move with nothing landed after both had paid.</p>
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void incoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            if (!RUNS.isEmpty() && event.getSource().is(DamageTypeTags.IS_FIRE) && event.getSource().getEntity() == null) {
                Run move = playing(event.getEntity());
                if (move != null && move.held && !move.landed) event.setCanceled(true);
            }
            return;
        }
        Run run = RUNS.get(player.getUUID());
        if (run == null || run.landed) return;
        DamageSource source = event.getSource();
        if (source.getEntity() == run.target || source.getDirectEntity() == run.target) {
            event.setCanceled(true);
            return;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setAmount(event.getAmount() * .5F);
    }

    /** A mob saved while a combo held it (a crash mid-move) gets its AI back when it loads. */
    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob)) return;
        var data = mob.getPersistentData();
        // The finishers' old mark too, for a mob saved mid-finisher before combos replaced them.
        if (!data.getBoolean(HELD) && !data.getBoolean("heroesevolved_finisher_held")) return;
        if (playing(mob) != null) return;
        data.remove(HELD);
        data.remove("heroesevolved_finisher_held");
        mob.setNoAi(false);
    }

    private static void forget(ServerPlayer player) {
        Run run = RUNS.get(player.getUUID());
        if (run != null) end(run, true);
        close(INVITES.get(player.getUUID()), false);
        SENT.remove(player.getUUID());
    }

    /**
     * The cooldown outlasts a logout (dropping it here let a relog skip the minute); spent cooldowns are dropped in
     * {@link #tick}, so the map never holds anyone for long.
     */
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
    }

    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
    }

    @SubscribeEvent public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.getPersistentData().getBoolean(FLOATING)) hover(player, false);
        sync(player, true);
    }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) {
        for (Run run : List.copyOf(RUNS.values())) end(run, true);
        // Anything waiting to be put back is put back now.
        for (Later job : List.copyOf(LATER)) {
            try { job.job.run(); } catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("A scripted move's later job failed", broken); }
        }
        LATER.clear();
        RUNS.clear();
        READY_AT.clear();
        INVITES.clear();
        SENT.clear();
    }

    // ------------------------------------------------------------------
    // What the client needs to know
    // ------------------------------------------------------------------

    /**
     * Tells the player's client whether combos are on and open to them at all, PvP, the cooldown, and which players near
     * them they could combo with (and as which combo), so it can light the foes near both.
     */
    public static void sync(ServerPlayer player, boolean force) {
        if (player.connection == null) return;
        // (Taught True Blue by the story, its ring is theirs before any other combo is.)
        boolean able = PlayerProgressionService.getPowerLevel(player) >= UNLOCK_LEVEL || com.jayptucker.heroesevolved.reborn.ColdRoom.teaches(player);
        List<Integer> ids = new ArrayList<>();
        List<String> combos = new ArrayList<>();
        if (able && enabled(player))
            for (ServerPlayer other : player.serverLevel().players()) {
                if (other == player || other.distanceToSqr(player) > PARTNER_RANGE * PARTNER_RANGE || !partners(player, other)
                        || !enabled(other) || now(other) < readyAt(other)) continue;
                Match m = match(player, other);
                if (m == null) continue;
                ids.add(other.getId());
                combos.add(m.combo().id());
            }
        long left = Math.max(0, readyAt(player) - now(player));
        int total = 0;
        Run running = RUNS.get(player.getUUID());
        for (Combo c : COMBOS) total = Math.max(total, cooldown(c));
        if (left > total) total = Math.max((int) left, com.jayptucker.heroesevolved.combo.TrueBlue.cooldown());
        ComboStatePayload state = new ComboStatePayload(able, enabled(player),
                player.getServer() != null && player.getServer().isPvpAllowed(), (int) left, total, ids, combos);
        ComboStatePayload sent = SENT.get(player.getUUID());
        // The cooldown counts down on the client; only a jump in it (a reset, a new combo) is news.
        boolean same = sent != null && sent.able() == state.able() && sent.enabled() == state.enabled() && sent.pvp() == state.pvp()
                && sent.partners().equals(state.partners()) && sent.combos().equals(state.combos())
                && Math.abs((sent.cooldown() - 10) - state.cooldown()) <= 12 && running == null;
        if (!force && same) {
            SENT.put(player.getUUID(), new ComboStatePayload(sent.able(), sent.enabled(), sent.pvp(), state.cooldown(), total, sent.partners(), sent.combos()));
            return;
        }
        SENT.put(player.getUUID(), state);
        PacketDistributor.sendToPlayer(player, state);
    }

    /** When this player's combo cooldown ends (game time), for tests and the HUD. */
    public static long readyAt(ServerPlayer player) { return READY_AT.getOrDefault(player.getUUID(), -1000L); }

    /** Makes this player wait {@code ticks} from now before any combo (True Blue's own wait is on the same ring). */
    public static void rest(ServerPlayer player, int ticks) {
        READY_AT.put(player.getUUID(), now(player) + ticks);
        sync(player, true);
    }

    /** Forgets this player's cooldown (tests, the admin console). */
    public static void resetCooldown(ServerPlayer player) {
        READY_AT.remove(player.getUUID());
        sync(player, true);
    }

    /** Whether this player has a window open, waiting for a partner (tests, the admin console). */
    public static boolean waiting(ServerPlayer player) {
        Invite invite = INVITES.get(player.getUUID());
        return invite != null && valid(invite);
    }

    private static long now(ServerPlayer player) { return player.serverLevel().getGameTime(); }
}
