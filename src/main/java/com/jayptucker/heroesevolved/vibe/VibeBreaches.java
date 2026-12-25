package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.BreachActorsPayload;
import com.jayptucker.heroesevolved.network.BreachViewPayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.telepathy.MindVoiceRoutes;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Comparator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Breaches: two linked mouths anyone friendly can walk through, either way. The Breach key works in three ways: a tap
 * marks where the viber looks (the far mouth's outline waits there for {@link VibeGeometry#MARKER_TICKS}); Shift + the
 * key opens the frequency wheel to pick or tune a destination ({@link VibeFrequencies}); and a hold channels a breach
 * open beside the viber, to the marker, else what a vision showed, else the pick, else where they look. One pick is
 * where they last died ({@link WayBack}). Glimpse opens one that can be looked through but not crossed. Each mouth
 * shows the terrain round the other one: when a breach opens, the server captures a {@link BreachSnapshot} round each
 * mouth and sends it to players near the other, and the client draws it through the opening.
 */
public final class VibeBreaches {
    private static final int LOAD_TIMEOUT = 160, LIFETIME = 180, FAR_LIFETIME = 300, GLIMPSE_LIFETIME = 200;
    /** Hold the Door: how long a breach stands, until it is shut. */
    static final int HELD_LIFETIME = 1200;
    /** Reaching a place on the wheel opens at this Level; before it a breach goes where the viber looks. */
    public static final int WHEEL_LEVEL = 3;
    private static final int TICKET_RADIUS = 3;
    /** How far from a mouth players are shown the view through it. */
    static final double VIEW_RANGE = 112;
    private static final TicketType<UUID> BREACH_TICKET = TicketType.create("heroesevolved_breach", Comparator.<UUID>naturalOrder());
    static final Map<UUID, Gate> GATES = new HashMap<>();
    /** Real doors standing by the same machinery ({@link Doorway}): nobody's breach, so no viber's key or skill touches them. */
    static final List<Gate> DOORWAYS = new ArrayList<>();
    private static final Set<UUID> CROSSING = new HashSet<>();
    private static int serial;

    /** A grounded or floating opening, with a special floor/ceiling pair for dropping through a surface. */
    record Mouth(ServerLevel level, Vec3 feet, Vec3 direction, boolean flat, boolean airborne, float yaw, double rise) {
        Mouth(ServerLevel level, Vec3 feet, Vec3 direction, boolean flat, boolean airborne, float yaw) { this(level, feet, direction, flat, airborne, yaw, VibeGeometry.PORTAL_HEIGHT); }

        static Mouth upright(ServerLevel level, Vec3 feet, Vec3 direction) {
            return grounded(level, feet, direction, VibeGeometry.yaw(direction));
        }

        static Mouth grounded(ServerLevel level, Vec3 feet, Vec3 direction, float yaw) {
            return new Mouth(level, feet, direction, false, false, yaw);
        }

        static Mouth floating(ServerPlayer player, Vec3 center, Vec3 direction) {
            return new Mouth(player.serverLevel(), center, direction, false, true, player.getYRot());
        }

        static Mouth flat(ServerLevel level, Vec3 feet, float heading) {
            // Preserve the opening's axes at vertical pitch, including the yaw of a tuned frequency.
            return new Mouth(level, feet, Vec3.directionFromRotation(89.99F, heading), true, false, heading);
        }

        Vec3 center() {
            if (airborne) return feet;
            return feet.add(0, flat ? .04 : rise * direction.horizontalDistance(), 0);
        }

        Vec3 arrival(LivingEntity traveler, double side) {
            if (!airborne) return feet.add(Vec3.directionFromRotation(0, yaw).scale(1.14 * side));
            double halfHeight = dimensions(traveler).height() / 2;
            return center().add(direction.scale(1.14 * side)).subtract(0, halfHeight, 0);
        }

        Vec3 rotate(Vec3 vector, Mouth to) {
            return VibeGeometry.rotate(vector, direction, yaw, to.direction, to.yaw);
        }

        ChunkPos chunk() { return new ChunkPos(BlockPos.containing(feet)); }
    }

    static final Vec3 DOWN = new Vec3(0, -1, 0);
    /** How far above a destination's ground a ceiling mouth opens, and the pitch past which a breach opens underfoot. */
    static final double DROP = 3, FLOOR_PITCH = 60;
    /** Ticks after a drop before the same traveler can be taken by a flat mouth again (no falling straight back). */
    private static final int DROP_GAP = 30;

    /**
     * An aimed breach (where you look, or a marker), a breach to a frequency, a glimpse (a window you can't cross), or
     * The Way Back (where the viber last died: a frequency that stays open longer, drawn in the colour of the past). Or no
     * breach at all but a real door of another power's, by the same way through ({@link Doorway}).
     */
    enum Kind { AIMED, FREQUENCY, GLIMPSE, WAY_BACK, DOORWAY }

    private record Approach(ServerLevel world, Vec3 center) {}

    /** Where a wave passes into one mouth ({@code through}) and where, heading which way, it leaves the other. */
    record Seam(Vec3 through, Vec3 out, Vec3 direction) {}

    /** A physical projectile's nearest crossing, independent of who fired it. */
    record ShotCrossing(Gate gate, Mouth from, Mouth to, Vec3 hit) {
        Vec3 rotate(Vec3 vector) { return from.rotate(vector, to); }

        Vec3 map(Vec3 point) {
            return to.center().add(rotate(point.subtract(from.center())));
        }
    }

    /** What one mouth shows: the terrain round the other mouth, and who has been sent it. */
    static final class View {
        final int id;
        final Mouth here, there;
        BreachSnapshot snapshot;
        final Map<UUID, ServerPlayer> sent = new HashMap<>();

        View(int id, Mouth here, Mouth there) {
            this.id = id;
            this.here = here;
            this.there = there;
        }
    }

    private record Ticket(ServerLevel level, ChunkPos chunk) {}

    static final class Gate {
        final ServerPlayer owner;
        /** The near mouth turns with the viber's look while a keyed breach is still opening, so neither mouth is final. */
        Mouth entry, exit;
        /** Third Door's, or null. What goes in one mouth comes out of the {@link #next}. */
        Mouth third;
        /** Wide Load: how many times as wide as a plain one its mouths stand ({@link VibeGeometry#WIDE}). */
        float wide = 1;
        /** A friend knocked on it from the other side: it stands for as long as they are both here (Handshake). */
        ServerPlayer shaken;
        final Kind kind;
        final long started;
        final int id;
        int lifetime;
        /** How long the breach takes to open: a keyed breach is channelled ({@link VibeGeometry#channelTicks}). */
        int channel = VibeGeometry.BREACH_OPEN_TICKS;
        /** Opened from the Breach key (held or from the wheel): it is channelled from the palm and follows the look. */
        boolean keyed;
        /** Held open by the key: letting go before it opens collapses it (and gives the stamina back). */
        boolean held;
        /** Punched open (from {@link VibeGeometry#PUNCH_LEVEL}): no beam, no need to hold, and it opens ahead of a runner. */
        boolean punch;
        double paid;
        /** Where the viber looked when it began: a keyed aimed breach re-aims its exit only if that changed. */
        Vec3 look = Vec3.ZERO;
        /** Its far mouth is a marker's: it never re-aims, and opening uses the marker up. */
        boolean marked;
        View[] views;
        final List<Ticket> tickets = new ArrayList<>();
        final Map<UUID, Approach> previous = new HashMap<>();
        final Map<UUID, Long> dropped = new HashMap<>();
        long opened = -1;
        /** A real door's, which another power stands and shuts by rules of its own; null for a breach. */
        final Doorway door;

        Gate(ServerPlayer owner, Mouth entry, Mouth exit, Kind kind) {
            this.owner = owner;
            this.entry = entry;
            this.exit = exit;
            this.kind = kind;
            door = null;
            started = entry.level().getGameTime();
            lifetime = (kind == Kind.GLIMPSE ? GLIMPSE_LIFETIME : kind == Kind.FREQUENCY ? FAR_LIFETIME
                    : kind == Kind.WAY_BACK ? WayBack.LIFETIME : LIFETIME)
                    * (com.jayptucker.heroesevolved.amplify.Amplification.surged(owner) ? 2 : 1);
            if (kind != Kind.GLIMPSE && VibeMoves.has(owner, "hold_the_door")) lifetime = Math.max(lifetime, HELD_LIFETIME);
            id = ++serial & 0x1FFFFFFF;
            views = views();
        }

        /** A door's, open from the start. */
        Gate(ServerPlayer owner, Doorway door, int lifetime) {
            this.owner = owner;
            this.door = door;
            entry = door.front;
            exit = door.inside;
            kind = Kind.DOORWAY;
            started = opened = entry.level().getGameTime();
            this.lifetime = lifetime;
            id = ++serial & 0x1FFFFFFF;
            views = views();
        }

        List<Mouth> mouths() { return door != null ? door.mouths() : third == null ? List.of(entry, exit) : List.of(entry, exit, third); }

        /** Where what goes into {@code from} comes out. */
        Mouth next(Mouth from) { return door != null ? door.next(from) : from == entry ? exit : from == exit && third != null ? third : entry; }

        /** One window for each mouth. A mouth that still shows the same place keeps the one it has. */
        View[] views() {
            List<Mouth> mouths = mouths();
            View[] out = new View[mouths.size()];
            for (int i = 0; i < out.length; i++) {
                Mouth here = mouths.get(i), there = next(here);
                View was = views != null && i < views.length ? views[i] : null;
                out[i] = was != null && was.here == here && was.there == there ? was : new View(id * 4 + i, here, there);
            }
            return out;
        }

        boolean shaken() { return shaken != null && !shaken.isRemoved() && VibeMoves.wields(shaken); }

        double width() { return door != null ? Doorway.WIDTH : VibeGeometry.PORTAL_WIDTH * wide; }
        double height() { return door != null ? Doorway.HEIGHT : VibeGeometry.PORTAL_HEIGHT * (wide > 1 ? VibeGeometry.WIDE_TALL : 1); }

        boolean flat() { return entry.flat(); }

        /** Where a body whose middle goes from {@code from} to {@code to} goes through {@code mouth}, or null. A door has a way in: from behind it is no way through. */
        Vec3 crossing(Vec3 from, Vec3 to, Mouth mouth) {
            if (door != null && to.subtract(from).dot(mouth.direction()) <= 0) return null;
            return VibeGeometry.crossing(from, to, mouth.center(), mouth.direction(), width(), height(), door != null);
        }

        /** Keeps both mouths' chunks loaded. Each ticket is remembered, so the ones released are exactly those added. */
        void ticket(boolean open) {
            if (open) {
                hold(entry);
                hold(exit);
                return;
            }
            for (Ticket ticket : tickets) VibeBreaches.ticket(ticket.level(), ticket.chunk(), owner.getUUID(), false);
            tickets.clear();
        }

        void hold(Mouth mouth) {
            Ticket ticket = new Ticket(mouth.level(), mouth.chunk());
            if (tickets.contains(ticket)) return;
            tickets.add(ticket);
            VibeBreaches.ticket(ticket.level(), ticket.chunk(), owner.getUUID(), true);
        }
    }

    /** A press of the Breach key, until it is let go: a tap marks where the viber looks, a hold channels a breach. */
    private static final class Press {
        /** Kept, not looked up: game-test players aren't in the player list. */
        final ServerPlayer player;
        final long at;
        final boolean shift;
        /** The press already did something (closed a breach): its release does nothing. */
        final boolean handled;
        /** Third Door: pressed with one already open. Let go it shuts that one, held it opens a third mouth. */
        boolean third;
        boolean fired;
        /** Thrown the moment the key went down, from {@link VibeGeometry#INSTANT_LEVEL}: the door is open as the fist lands. */
        boolean jab;
        /**
         * Where the viber was last tick, and how far they moved since: a player's server-side motion is not their
         * running (the client moves them), so a punched breach leads a runner by this.
         */
        Vec3 was, pace = Vec3.ZERO;

        Press(ServerPlayer player, long at, boolean shift, boolean handled) {
            this.player = player;
            this.at = at;
            this.shift = shift;
            this.handled = handled;
            was = player.position();
        }
    }

    /** Whether one fast punch opens their door at once ({@link VibeGeometry#INSTANT_LEVEL}). */
    static boolean instant(ServerPlayer player) {
        return VibeGeometry.punchTicks(com.jayptucker.heroesevolved.mimicry.MimicryService.unlockLevel(player,
                com.jayptucker.heroesevolved.ability.registry.ModAbilities.VIBE_ID)) == 0 && !HURRIED.contains(player.getUUID());
    }

    /** How long the Breach key must be held before it starts channelling a breach instead of opening the wheel. */
    public static final int HOLD_TICKS = 5;
    private static final Map<UUID, Press> PRESSES = new HashMap<>();
    /** True while the Breach key's own paid press runs, so the breach it opens is channelled. */
    private static boolean keyed;

    private VibeBreaches() {}

    static void ticket(ServerLevel level, ChunkPos chunk, UUID owner, boolean open) {
        var chunks = level.getChunkSource();
        if (open) chunks.addRegionTicket(BREACH_TICKET, chunk, TICKET_RADIUS, owner, true);
        else chunks.removeRegionTicket(BREACH_TICKET, chunk, TICKET_RADIUS, owner, true);
    }

    /**
     * The Breach key's paid press, which always comes from a pick: -1 for where you look, a slot picked on the
     * frequency wheel, {@link VibeFrequencies#VISION} for what a vision just showed, {@link VibeFrequencies#DEATH} for
     * where the viber last died, or {@link VibeFrequencies#MARKER} for a tap's marker. A hold picks for itself
     * ({@link #fire}). The breach it opens is channelled from the palm and opens slowly.
     */
    public static boolean breach(AbilityUseContext context) {
        ServerPlayer player = context.player();
        Integer pick = VibeFrequencies.picked(player, false);
        boolean was = keyed;
        keyed = true;
        try {
            boolean opened;
            if (pick == null || pick == -1) opened = open(player);
            else if (pick == VibeFrequencies.VISION) opened = openToVision(player);
            else if (pick == VibeFrequencies.MARKER) opened = openToMarker(player);
            else opened = openTo(player, pick, Kind.FREQUENCY);
            if (opened && pick != null && (pick >= 0 || pick == VibeFrequencies.DEATH)) VibeFrequencies.remember(player, pick);
            return opened;
        } finally {
            keyed = was;
        }
    }

    /**
     * The Breach key going down, always free. A press while a breach is open (or a destination is loading) closes it.
     * Shift + the key opens the frequency wheel at once (a borrowed Vibe has none, so for it Shift changes nothing).
     * Otherwise the press is remembered: let go quickly and it marks where the viber looks ({@link #breachRelease});
     * keep holding for {@link #HOLD_TICKS} and a breach starts to channel ({@link #fire}). False lets a glimpse's pick
     * go on to {@link #breach}.
     */
    public static boolean breachFollowUp(AbilityUseContext context) {
        ServerPlayer player = context.player();
        if (VibeFrequencies.picked(player, false) != null) return false;
        long now = player.serverLevel().getGameTime();
        if (Doors.knock(player)) {
            PRESSES.put(player.getUUID(), new Press(player, now, context.modifierHeld(), true));
            return true;
        }
        Gate gate = GATES.get(player.getUUID());
        if (gate != null && gate.opened >= 0 && gate.third == null && !gate.flat() && gate.kind != Kind.GLIMPSE
                && gate.entry.level() == player.level() && VibeMoves.has(player, "third_door")) {
            Press press = new Press(player, now, context.modifierHeld(), false);
            press.third = true;
            PRESSES.put(player.getUUID(), press);
            return true;
        }
        if (close(player)) {
            PRESSES.put(player.getUUID(), new Press(player, now, context.modifierHeld(), true));
            return true;
        }
        if (!canOpen(player)) return false;
        boolean wheel = context.modifierHeld() && reaches(player)
                && VibeFrequencies.wheel(player, com.jayptucker.heroesevolved.network.FrequencyListPayload.BREACH);
        Press press = new Press(player, now, context.modifierHeld(), wheel);
        press.jab = !wheel && instant(player);
        PRESSES.put(player.getUUID(), press);
        // A tap turns the fist into a pointing hand (mark); a hold lands it.
        if (press.jab) ArmPosePayload.show(player, ArmPose.VIBE_PUNCH, 12);
        return true;
    }

    /** The Breach key let go: a tap marks where the viber looks, and a held breach that hasn't opened yet collapses. */
    public static void breachRelease(AbilityUseContext context) {
        ServerPlayer player = context.player();
        Press press = PRESSES.remove(player.getUUID());
        if (press == null || press.handled) return;
        if (press.third) {
            if (!press.fired) close(player);
            return;
        }
        if (!press.fired) {
            mark(player);
            return;
        }
        if (VibeFrequencies.cancelPending(player)) {
            fail(player, "let_go");
            return;
        }
        Gate gate = GATES.get(player.getUUID());
        if (gate == null || !gate.held || gate.opened >= 0) return;
        // Let go too soon: the tear pinches shut, and nothing was spent.
        double paid = gate.paid;
        close(player);
        if (paid > 0) com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(player, paid);
        com.jayptucker.heroesevolved.cooldown.CooldownService.reset(player,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "vibe_breach"));
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(player);
        fail(player, "let_go");
    }

    /**
     * A hold long enough to be one: open toward the marker a tap left, else what a vision just showed, else the
     * frequency picked on the wheel, else where you look ({@link VibeFrequencies#holdTarget}). A borrowed Vibe has no
     * frequencies: its hold opens to its marker or where it looks. The breach goes through the key's normal paid press,
     * so stamina, cooldown and distance cost apply.
     */
    private static void fire(ServerPlayer player, Press press) {
        if (press.third) {
            press.fired = true;
            thirdDoor(player);
            return;
        }
        fire(player, press, target(player));
    }

    /** What a hold (or, from Level 20, a run) opens toward. */
    static int target(ServerPlayer player) {
        return !VibeService.nativePower(player) || VibeMoves.level(player) < WHEEL_LEVEL ? marked(player) ? VibeFrequencies.MARKER : -1
                : VibeFrequencies.holdTarget(player);
    }

    /** Whether they can reach places on the wheel yet; says when if not. */
    static boolean reaches(ServerPlayer player) {
        if (VibeMoves.level(player) >= WHEEL_LEVEL || !VibeService.nativePower(player)) return true;
        VibeMoves.say(player, "vibe.heroesevolved.wheel_later", WHEEL_LEVEL);
        return false;
    }

    /** Third Door: another mouth where they look, between the far one and the near one. It costs what a breach does. */
    static boolean thirdDoor(ServerPlayer player) {
        Gate gate = GATES.get(player.getUUID());
        if (gate == null || gate.opened < 0 || gate.third != null || gate.entry.level() != player.level()) return false;
        Mouth beside = upright(player, 89.99F), third = aimedExit(player, beside);
        if (third != null) for (Mouth mouth : gate.mouths())
            if (mouth.level() == third.level() && mouth.center().distanceToSqr(third.center()) < 9) third = null;
        if (third == null) return fail(player, "no_exit");
        int cost = com.jayptucker.heroesevolved.ability.PowerBalance.energy("vibe_breach", 20);
        if (!Bands.BANDS.surging(player) && !com.jayptucker.heroesevolved.energy.PlayerEnergyService.tryConsume(player, cost)) return VibeBreaches.fail(player, "too_tired");
        gate.third = third;
        gate.hold(third);
        gate.lifetime += (int) (player.serverLevel().getGameTime() - gate.opened);
        gate.views = gate.views();
        ArmPosePayload.show(player, ArmPose.VIBE_PUNCH, 12);
        pop(gate, third, false);
        StyleOps.sound(third.level(), player.position(), ModSounds.VIBE_BREACH.get(), .85F, 1.42F);
        return true;
    }

    /** A mouth springs open: {@code already} for one that was channelled open and only flares. */
    private static void pop(Gate gate, Mouth mouth, boolean already) {
        SetPiecePayload.send(mouth.level(), Piece.VIBE_BREACH_ARRIVE, mouth.center(), mouth.center().add(mouth.direction()),
                (already ? 2 : 1) + (gate.wide > 1 ? VibeGeometry.WIDE_FLAG : 0), null);
        StyleOps.sound(mouth.level(), mouth.center(), SoundEvents.AMETHYST_BLOCK_CHIME, .44F, 1.65F);
    }

    private static void fire(ServerPlayer player, Press press, int target) {
        press.fired = true;
        double before = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(player);
        VibeFrequencies.press(player, target);
        Gate gate = GATES.get(player.getUUID());
        if (gate != null && gate.opened < 0)
            gate.paid = Math.max(0, before - com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(player));
    }

    /** Players whose breaches open as fast as an unkeyed one: tests that aren't about the channel. */
    private static final Set<UUID> HURRIED = new HashSet<>();

    /** Tests: this player's keyed breaches (now and later) open in {@link VibeGeometry#BREACH_OPEN_TICKS}. */
    static void hurry(ServerPlayer player) {
        HURRIED.add(player.getUUID());
        Gate gate = GATES.get(player.getUUID());
        if (gate != null && gate.opened < 0) gate.channel = Math.min(gate.channel, VibeGeometry.BREACH_OPEN_TICKS);
    }

    /**
     * Tests: the Breach key pressed and held long enough to open where the viber looks (no marker, vision or pick in
     * the way), with the channel hurried. True if it opened.
     */
    public static boolean aimHold(ServerPlayer player) {
        if (com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAssignedAction(player,
                com.jayptucker.heroesevolved.ability.AbilitySlot.SECONDARY, false)
                != com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS) return false;
        hurry(player);
        Press press = PRESSES.get(player.getUUID());
        if (press != null && !press.handled && !press.fired) fire(player, press, -1);
        return isOpen(player);
    }

    /**
     * Tests and previews: a wheel pick of {@code slot} (a frequency, -1, or {@link VibeFrequencies#DEATH}), then the
     * Breach key pressed and held long enough to channel toward it. True if a breach began (or its destination is
     * loading).
     */
    public static boolean pickAndHold(ServerPlayer player, int slot) {
        if (!VibeFrequencies.choose(player, com.jayptucker.heroesevolved.network.FrequencyChoicePayload.SELECT, slot, ""))
            return false;
        if (com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAssignedAction(player,
                com.jayptucker.heroesevolved.ability.AbilitySlot.SECONDARY, false)
                != com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS) return false;
        holdNow(player);
        return isOpen(player) || VibeFrequencies.pending(player);
    }

    /** Tests: the press waiting on the Breach key has been held long enough. */
    static void holdNow(ServerPlayer player) {
        Press press = PRESSES.get(player.getUUID());
        if (press != null && !press.handled && !press.fired) fire(player, press);
    }

    /** Tests: the Breach key let go. */
    static void letGo(ServerPlayer player) {
        breachRelease(new AbilityUseContext(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.VIBE_ID,
                Math.max(1, PlayerProgressionService.getLevel(player)), false));
    }

    /** Package-visible for tests: whether the Breach key is down and has started a breach. */
    static boolean holding(ServerPlayer player) {
        Press press = PRESSES.get(player.getUUID());
        return press != null && press.fired;
    }

    /** How far a channelled breach has opened, 0 to 1 (1 once open), or -1 with none. Package-visible for tests. */
    static float opening(ServerPlayer player) {
        Gate gate = GATES.get(player.getUUID());
        if (gate == null) return -1;
        if (gate.opened >= 0) return 1;
        return Mth.clamp((gate.entry.level().getGameTime() - gate.started) / (float) Math.max(1, gate.channel), 0, 1);
    }

    /** Package-visible for tests: which way the near mouth faces. */
    static Vec3 facing(ServerPlayer player) {
        Gate gate = GATES.get(player.getUUID());
        return gate == null ? null : gate.entry.direction();
    }

    /** Glimpse's free press: close an open window, or open the wheel to choose where to look. */
    public static boolean glimpseFollowUp(ServerPlayer player) {
        if (VibeFrequencies.picked(player, true) != null) return false;
        if (close(player)) return true;
        return VibeFrequencies.wheel(player, com.jayptucker.heroesevolved.network.FrequencyListPayload.GLIMPSE);
    }

    /** Glimpse (Attune Frequency's slot): a window to a frequency picked on the wheel. */
    public static boolean glimpse(ServerPlayer player) {
        Integer pick = VibeFrequencies.picked(player, true);
        if (pick == null || pick < 0) return fail(player, "pick_frequency");
        return openTo(player, pick, Kind.GLIMPSE);
    }

    /** The extra stamina a press will cost: the distance to a frequency picked on the wheel, or to where you fell. */
    public static int travelCost(AbilityUseContext context) {
        Integer pick = VibeFrequencies.picked(context.player(), false);
        if (pick == null || pick == -1 || pick == VibeFrequencies.MARKER
                || com.jayptucker.heroesevolved.amplify.Amplification.surged(context.player())) return 0;
        var frequency = pick == VibeFrequencies.VISION ? VibeVisions.spot(context.player()) : VibeFrequencies.get(context.player(), pick);
        return frequency == null ? 0 : VibeFrequencies.travel(context.player(), frequency);
    }

    public static boolean isOpen(ServerPlayer player) { return GATES.containsKey(player.getUUID()); }

    /** Package-visible for tests: whether this player's breach was punched open rather than channelled. */
    static boolean punched(ServerPlayer player) {
        Gate gate = GATES.get(player.getUUID());
        return gate != null && gate.punch;
    }

    static boolean hasGates() { return !GATES.isEmpty(); }
    /** Everything a body can go through now: breaches, and doors that stand by the same machinery. */
    static List<Gate> open() {
        List<Gate> out = new ArrayList<>(GATES.values());
        out.addAll(DOORWAYS);
        return out;
    }

    static final float FREQUENCY_TILT = 30;

    /** Looking down steeply opens the near mouth in the ground under the viber's feet. */
    static boolean downward(ServerPlayer player) { return player.getXRot() >= FLOOR_PITCH; }

    /** A walking-height opening, an opening in the air along the aim, or a hole underfoot. */
    private static Mouth entry(ServerPlayer player) {
        if (downward(player) && player.onGround()) {
            return Mouth.flat(player.serverLevel(), player.position(), player.getYRot());
        }
        return upright(player, 89.99F);
    }

    /** How far ahead, how high and how far aside a near mouth may be nudged to find a place it fits (December 2026). */
    private static final double[] REACHES = {2, 1.5, 2.5, 1.1, 3}, LIFTS = {0, .5, 1, -.5}, ASIDE = {0, .6, -.6};

    /**
     * A near mouth facing along the look, tilted to its pitch (at most {@code tilt}, which is any angle): on the ground
     * two steps ahead, or in the air. If that spot is blocked (a low ceiling, a wall in the way, a tight corridor) it is
     * nudged nearer, farther, higher or aside, then tilted less, to the nearest place a body can pass through it. If
     * nothing fits, the first spot is returned, and {@link #entryFits} refuses it.
     */
    private static Mouth upright(ServerPlayer player, float tilt) {
        return upright(player, tilt, player.getYRot(), player.getXRot());
    }

    /** As {@link #upright(ServerPlayer, float)}, facing {@code yaw} and {@code pitch} instead of the look. */
    private static Mouth upright(ServerPlayer player, float tilt, float yaw, float pitch) {
        Mouth first = null;
        float[] tilts = tilt > FREQUENCY_TILT ? new float[]{tilt, FREQUENCY_TILT, 0} : tilt > 0 ? new float[]{tilt, 0} : new float[]{0};
        for (float limit : tilts) {
            Vec3 normal = Vec3.directionFromRotation(Mth.clamp(pitch, -limit, limit), yaw);
            Vec3 forward = Vec3.directionFromRotation(0, yaw), side = new Vec3(-forward.z, 0, forward.x);
            for (double reach : REACHES) {
                for (double aside : ASIDE) {
                    if (player.onGround() && normal.y <= .15) {
                        Vec3 foot = player.position().add(forward.scale(reach)).add(side.scale(aside));
                        Vec3 floor = Math.abs(aside) < 1e-6 && reach == 2 ? foot : ground(player, foot.add(0, 1.2, 0));
                        if (floor != null && Math.abs(floor.y - player.getY()) <= 1.25) {
                            // Standing on the ground it stays one you can walk into, whatever the pitch.
                            Vec3 walkable = Vec3.directionFromRotation(Mth.clamp(pitch, -FREQUENCY_TILT, FREQUENCY_TILT), yaw);
                            Mouth grounded = Mouth.grounded(player.serverLevel(), floor, walkable, yaw);
                            if (first == null) first = grounded;
                            if (entryFits(player, grounded) && safe(player, grounded, grounded.arrival(player, 1))) return grounded;
                        }
                    }
                    for (double lift : LIFTS) {
                        Vec3 center = player.getEyePosition().add(normal.scale(reach)).add(side.scale(aside)).add(0, lift, 0);
                        Mouth floating = new Mouth(player.serverLevel(), center, normal, false, true, yaw);
                        if (first == null) first = floating;
                        if (entryFits(player, floating)) return floating;
                    }
                }
            }
        }
        return first;
    }

    /** Headings a near mouth may turn to, nearest the look first, when the look has no room (December 2026). */
    private static final int[] TURNS = {45, -45, 90, -90, 135, -135, 180};

    /**
     * The near mouth of a breach whose far end doesn't hang on the look (a frequency, a glimpse, the way back, a vision):
     * along the look as usual, else turned to the nearest heading with room, level. A viber facing the wall of a
     * corridor or a nook was refused though there was room at their side, and a vision had just told them to hold
     * Breach (Trello #232). If nothing fits, the look's mouth is returned, and {@link #entryFits} refuses it.
     */
    static Mouth nearMouth(ServerPlayer player) {
        Mouth ahead = upright(player, 89.99F);
        if (entryFits(player, ahead)) return ahead;
        for (int turn : TURNS) {
            Mouth turned = upright(player, 0, player.getYRot() + turn, 0);
            if (entryFits(player, turned)) return turned;
        }
        return ahead;
    }

    /** Whether a breach to a fixed place could open from where the viber stands now, facing any way. */
    static boolean roomHere(ServerPlayer player) {
        return entryFits(player, nearMouth(player));
    }

    /** A near mouth can be walked (or jumped, or fallen) into: a body fits at its plane and the viber can see it. */
    private static boolean entryFits(ServerPlayer player, Mouth entry) {
        if (entry.flat()) return player.onGround() && safe(player, entry, entry.feet());
        return passable(player, entry) && clearLine(player, entry.center());
    }

    /**
     * Can the exit stay open: an upright or slanted mouth needs only its own centre in open air (so it can sit flush on
     * a wall or under a ceiling) and a safe place for a body to come out on its far side; a ceiling mouth over a floor
     * breach needs open air down to safe ground. The rim may cut into the blocks round it.
     */
    static boolean exitFits(ServerPlayer player, Mouth mouth) {
        if (!mouth.flat()) return openCenter(player, mouth) && safeArrival(player, mouth, mouth.arrival(player, 1));
        ServerLevel level = mouth.level();
        Vec3 ground = mouth.feet().subtract(0, DROP, 0);
        var column = new net.minecraft.world.phys.AABB(ground.x - .35, ground.y + .05, ground.z - .35,
                ground.x + .35, mouth.feet().y + .3, ground.z + .35);
        return clear(player, level, column) && safe(player, mouth, ground);
    }

    private static boolean openTo(ServerPlayer player, int slot, Kind kind) {
        if (!canOpen(player) || GATES.containsKey(player.getUUID())) return false;
        if (!travelWorld(player.serverLevel())) return fail(player, sealedHere(player.serverLevel()));
        boolean back = slot == VibeFrequencies.DEATH;
        if (back && kind == Kind.GLIMPSE) return fail(player, "pick_frequency");
        var frequency = VibeFrequencies.get(player, slot);
        String refused = back ? WayBack.refusal(player) : VibeFrequencies.refusal(player, frequency);
        if (refused != null) return fail(player, refused);
        Mouth entry = nearMouth(player);
        if (!entryFits(player, entry)) return fail(player, "blocked");
        ServerLevel target = back ? WayBack.world(player, frequency) : VibeFrequencies.world(player, frequency);
        if (target == null) return fail(player, "restricted");
        if (!VibeFrequencies.loaded(target, frequency, slot)) {
            // The normal ability path has checked cooldown and stamina. Spend them when a clear exit is ready.
            VibeFrequencies.prepare(player, target, frequency, slot, kind == Kind.GLIMPSE);
            return false;
        }
        if (back) {
            // Where the viber fell is often why they fell: the exit goes to the nearest ground they could stand on.
            Mouth exit = WayBack.exit(player, target, frequency);
            if (exit == null) return fail(player, "way_back.no_ground");
            if (WayBack.protectedAt(player, exit)) return fail(player, "way_back.protected");
            return begin(player, new Gate(player, entry, exit, Kind.WAY_BACK));
        }
        Mouth exit = frequencyExit(player, target, frequency);
        if (exit == null) return fail(player, "no_exit");
        return begin(player, new Gate(player, entry, exit, kind));
    }

    // --- The marker a tap leaves ---

    /** Where a tapped Breach will come out, kept for {@link VibeGeometry#MARKER_TICKS}. Holds its {@code ServerPlayer}. */
    private record Marker(ServerPlayer player, Mouth exit, long until) {}

    private static final Map<UUID, Marker> MARKERS = new HashMap<>();

    /**
     * A tap of the Breach key: works out where a breach along the look would come out, now, and keeps it as the far
     * mouth of the next hold. The viber alone sees its outline there ({@code VIBE_MARKER}). Free; a new tap replaces it.
     */
    static boolean mark(ServerPlayer player) {
        if (!canOpen(player)) return false;
        if (!breachWorld(player.serverLevel())) return fail(player, "restricted");
        // While the wind still shows the doors that were opened here, looking at one marks that.
        DoorMemory.Door old = Listening.looked(player);
        Mouth exit = old != null ? Mouth.grounded(player.serverLevel(), old.feet(), Vec3.directionFromRotation(0, old.yaw()), old.yaw()) : aimedExit(player, upright(player, 89.99F));
        if (exit == null) return fail(player, "no_exit");
        unmark(player, false);
        long until = player.serverLevel().getGameTime() + VibeGeometry.MARKER_TICKS;
        MARKERS.put(player.getUUID(), new Marker(player, exit, until));
        PacketDistributor.sendToPlayer(player, new SetPiecePayload(Piece.VIBE_MARKER.ordinal(), exit.center(),
                exit.center().add(exit.direction()), 1, player.getId(), player.getRandom().nextInt(), 0));
        ArmPosePayload.show(player, ArmPose.VIBE_MARK, 9);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, net.minecraft.sounds.SoundSource.PLAYERS, .7F, 1.6F);
        player.displayClientMessage(Component.translatable("vibe.heroesevolved.marked",
                (int) Math.round(exit.center().distanceTo(player.getEyePosition()))), true);
        return true;
    }

    /** Whether the viber has a live marker in the world they stand in. */
    static boolean marked(ServerPlayer player) {
        Marker marker = MARKERS.get(player.getUUID());
        if (marker == null) return false;
        if (marker.until() > player.serverLevel().getGameTime() && marker.exit().level() == player.serverLevel()) return true;
        MARKERS.remove(player.getUUID());
        return false;
    }

    /** Package-visible for tests: where the live marker's far mouth stands, or null. */
    static Vec3 markerAt(ServerPlayer player) {
        return marked(player) ? MARKERS.get(player.getUUID()).exit().feet() : null;
    }

    /**
     * Drops the viber's marker, telling their client to let the outline go: {@code used} when a breach opens into it
     * (the outline fills), otherwise it simply fades.
     */
    static void unmark(ServerPlayer player, boolean used) {
        Marker marker = MARKERS.remove(player.getUUID());
        if (marker == null) return;
        PacketDistributor.sendToPlayer(player, new SetPiecePayload(Piece.VIBE_MARKER_END.ordinal(), marker.exit().center(),
                marker.exit().center().add(marker.exit().direction()), used ? 2 : 1, player.getId(), 0, 0));
    }

    /**
     * A hold with a marker live: the near mouth beside the viber as always, the far one at the marker. Looking steeply
     * down drops through the floor and out of a mouth over the marker's ground instead.
     */
    private static boolean openToMarker(ServerPlayer player) {
        if (!canOpen(player) || GATES.containsKey(player.getUUID())) return false;
        if (!breachWorld(player.serverLevel())) return fail(player, "restricted");
        if (!marked(player)) return open(player);
        Mouth exit = MARKERS.get(player.getUUID()).exit();
        Mouth entry = entry(player);
        if (!entryFits(player, entry)) return fail(player, "blocked");
        if (entry.flat()) {
            Vec3 ground = ground(player, exit.feet().add(0, .75, 0));
            exit = ground == null ? null : Mouth.flat(player.serverLevel(), ground.add(0, DROP, 0), player.getYRot());
            if (exit == null || ground.distanceToSqr(entry.feet()) < 25 || !exitFits(player, exit)) return fail(player, "no_exit");
        } else if (exit.center().distanceToSqr(entry.center()) < 9) {
            return fail(player, "at_marker");
        } else if (!exitFits(player, exit)) {
            return fail(player, "no_exit");
        }
        Gate gate = new Gate(player, entry, exit, Kind.AIMED);
        gate.marked = true;
        return begin(player, gate);
    }

    /**
     * A breach to the place a vision just showed ({@link VibeVisions#spot}): on the nearest open ground beside the ally,
     * or in the village. Its two refusals say what to do instead, as the vision's closing line did (Trello #232): no room
     * round the viber (step into the open, while what was seen is still in reach), or none near what was seen (go on
     * foot, and which way).
     */
    private static boolean openToVision(ServerPlayer player) {
        if (!canOpen(player) || GATES.containsKey(player.getUUID())) return false;
        var spot = VibeVisions.spot(player);
        if (spot == null) return fail(player, "no_frequency");
        ServerLevel target = VibeFrequencies.world(player, spot);
        if (target == null || target != player.serverLevel()) return fail(player, "restricted");
        if (VibeVisions.reached(player)) return fail(player, "at_frequency");
        Mouth entry = nearMouth(player);
        if (!entryFits(player, entry)) return VibeVisions.noRoom(player);
        if (!VibeFrequencies.loaded(target, spot, VibeFrequencies.VISION)) {
            // A village seen far off unloads once the viber is back in their body (an ally keeps their own chunks
            // loaded): load it first, as a far frequency does, and open (and pay) once it is there.
            VibeFrequencies.prepare(player, target, spot, VibeFrequencies.VISION, false);
            return false;
        }
        // Where the vision found room when it ended; else the nearest that has room now.
        Mouth exit = frequencyExit(player, target, spot);
        if (exit == null) exit = VibeVisions.exitNow(player, target);
        if (exit == null) return VibeVisions.onFoot(player);
        return begin(player, new Gate(player, entry, exit, Kind.FREQUENCY));
    }

    /**
     * A far mouth at a frequency (or, overcharged, past it): on the ground within three blocks of its spot, facing its
     * saved way first. Package-visible for tests.
     */
    static Mouth frequencyExit(ServerPlayer player, ServerLevel level, VibeFrequencies.Frequency frequency) {
        // An overcharged breach overshoots (Power Amplification), unless nothing fits out there.
        Vec3 aimed = com.jayptucker.heroesevolved.amplify.Amplification.overshoot(player, frequency.feet());
        if (aimed != frequency.feet()) {
            Mouth wide = frequencyExit(player, level, frequency, aimed);
            if (wide != null) return wide;
        }
        return frequencyExit(player, level, frequency, frequency.feet());
    }

    private static Mouth frequencyExit(ServerPlayer player, ServerLevel level, VibeFrequencies.Frequency frequency, Vec3 saved) {
        BlockPos base = BlockPos.containing(saved);
        for (BlockPos cell : BlockPos.spiralAround(base, 3, Direction.EAST, Direction.SOUTH)) {
            Vec3 column = saved.add(cell.getX() - base.getX(), 0, cell.getZ() - base.getZ());
            Vec3 ground = StyleOps.ground(level, column.add(0, 1.5, 0));
            if (ground.equals(column.add(0, 1.5, 0)) || Math.abs(ground.y - saved.y) > 2) continue;
            for (int turn : new int[]{0, 90, -90, 180}) {
                Vec3 direction = Vec3.directionFromRotation(0, frequency.yaw() + turn);
                Mouth mouth = Mouth.upright(level, ground, direction);
                if (level == player.serverLevel() && mouth.feet().distanceToSqr(player.position()) < 16) continue;
                if (exitFits(player, mouth)) return mouth;
            }
        }
        return null;
    }

    /** Early aimed breaches reach 30 blocks. Higher tiers use the corresponding configured Fold Space range. */
    static int aimRange(ServerPlayer player) {
        int tier = com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.VIBE_ID);
        return tier >= 4 ? SpaceTimeService.blinkRange(tier) : 30;
    }

    static boolean canOpen(ServerPlayer player) {
        return VibeService.active(player) && !player.isPassenger()
                && (!player.isVehicle() || EntityCarryService.isCarrying(player));
    }

    /** A breach to where the viber looks. */
    public static boolean open(ServerPlayer player) {
        if (!canOpen(player) || GATES.containsKey(player.getUUID())) return false;
        if (!breachWorld(player.serverLevel())) return fail(player, "restricted");
        Mouth entry = entry(player);
        // No angle is refused while there is room anywhere round the viber (Trello #262): no floor to open underfoot
        // tries the upright mouth along the look, and no room along the look tries the nearest heading that has it.
        if (!entryFits(player, entry) && entry.flat()) entry = upright(player, 89.99F);
        if (!entryFits(player, entry)) entry = nearMouth(player);
        if (!entryFits(player, entry)) return fail(player, "blocked");
        if (entry.flat()) return dropAhead(player, entry);
        Mouth exit = aimedExit(player, entry);
        if (exit == null) return fail(player, "no_exit");
        return begin(player, new Gate(player, entry, exit, Kind.AIMED));
    }

    private static Mouth aimedExit(ServerPlayer player, Mouth entry) {
        Vec3 normal = entry.direction(), eye = player.getEyePosition();
        BlockHitResult hit = aimHit(player, normal, aimRange(player));
        Vec3 target = hit.getLocation();
        boolean surface = hit.getType() == HitResult.Type.BLOCK;
        boolean groundHit = surface && hit.getDirection() == Direction.UP;
        if (groundHit || Math.abs(normal.y) < .08) {
            Vec3 probe = surface ? target.subtract(normal.scale(.65)) : target;
            Vec3 landing = ground(player, probe);
            // Under a roof two blocks high the probe starts inside the roof: look again from waist height.
            if (landing == null) landing = ground(player, new Vec3(probe.x, Math.min(probe.y, player.getY() + 1), probe.z));
            Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
            if (groundHit && !entry.airborne() && landing != null && landing.distanceToSqr(entry.feet()) < 9) {
                // The ray meets the floor too close to fit two mouths. Keep the tilt and open farther along the floor.
                landing = ground(player, player.position().add(forward.scale(7)).add(0, .75, 0));
            }
            if (landing != null) {
                for (int offset = 0; offset < 4; offset++) {
                    Vec3 floor = offset == 0 ? landing : ground(player, landing.subtract(forward.scale(offset)).add(0, .7, 0));
                    if (floor == null) continue;
                    Mouth candidate = Mouth.grounded(player.serverLevel(), floor, normal, player.getYRot());
                    if (candidate.center().distanceToSqr(entry.center()) >= 9 && clearLine(player, candidate.center())
                            && exitFits(player, candidate)) return candidate;
                }
            }
        }
        // A ceiling: the far mouth opens flush under it, facing down, and travellers drop out of it.
        if (surface && hit.getDirection() == Direction.DOWN) {
            Mouth under = surfaceExit(player, hit, entry);
            if (under != null) return under;
        }
        // Leave space past an exit on the ray for the traveler's whole body, even at ceilings and steep slopes.
        double reach = eye.distanceTo(target);
        for (double d = reach - (surface ? 1.5 : 0); d >= 3 && d >= reach - 6; d -= .5) {
            Mouth candidate = Mouth.floating(player, eye.add(normal.scale(d)), normal);
            if (candidate.center().distanceToSqr(entry.center()) >= 9 && exitFits(player, candidate)) return candidate;
        }
        // Nothing along the ray: flush on the surface it met (a wall or floor), facing out of it.
        return surface ? surfaceExit(player, hit, entry) : null;
    }

    /**
     * A far mouth flat against the face the aim met, facing out of it: under a ceiling (travellers drop out), on a wall
     * (they step out of it) or on a floor (they rise out of it). Nudged along the face to the nearest spot with room.
     */
    private static Mouth surfaceExit(ServerPlayer player, BlockHitResult hit, Mouth entry) {
        Vec3 face = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        Vec3 across = VibeGeometry.side(face), along = across.cross(face).normalize();
        for (double off = 0; off <= 2; off += .5) {
            for (Vec3 step : off == 0 ? List.of(Vec3.ZERO) : List.of(across.scale(off), across.scale(-off), along.scale(off), along.scale(-off))) {
                Vec3 center = hit.getLocation().add(face.scale(.06)).add(step);
                Mouth mouth = Mouth.floating(player, center, face);
                if (mouth.center().distanceToSqr(entry.center()) >= 9 && clearLine(player, center.add(face.scale(.3)))
                        && exitFits(player, mouth)) return mouth;
            }
        }
        return null;
    }

    /** A floor breach where you look down: you drop out of the air about twelve blocks ahead (nearer if that's blocked). */
    private static boolean dropAhead(ServerPlayer player, Mouth entry) {
        Vec3 target = aimedGround(player, aimRange(player));
        if (target != null && target.distanceToSqr(entry.feet()) >= 25) {
            Mouth exit = Mouth.flat(player.serverLevel(), target.add(0, DROP, 0), player.getYRot());
            if (exitFits(player, exit)) return begin(player, new Gate(player, entry, exit, Kind.AIMED));
        }
        Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot());
        for (double reach = 12; reach >= 5; reach -= 1.5) {
            Vec3 ground = ground(player, player.position().add(ahead.scale(reach)).add(0, 1.2, 0));
            if (ground == null || Math.abs(ground.y - player.getY()) > 6) continue;
            Mouth exit = Mouth.flat(player.serverLevel(), ground.add(0, DROP, 0), player.getYRot());
            if (exitFits(player, exit)) return begin(player, new Gate(player, entry, exit, Kind.AIMED));
        }
        return fail(player, "no_exit");
    }

    private static boolean begin(ServerPlayer player, Gate gate) {
        VibeFrequencies.cancelPending(player);
        GATES.put(player.getUUID(), gate);
        gate.ticket(true);
        // Feedback opens it at a touch and gives back what it cost.
        if (Bands.BANDS.surging(player) && keyed) VibeMoves.after(player, 1, () -> giveBack(player));
        if (keyed && (ahead || !HURRIED.contains(player.getUUID()) && VibeGeometry.punches(com.jayptucker.heroesevolved.mimicry.MimicryService.unlockLevel(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.VIBE_ID)))) {
            // A practised viber doesn't stand and channel: one quick punch cracks the air open, and it opens ahead of
            // where they are running, so they can keep going straight into it.
            gate.keyed = gate.punch = true;
            gate.look = player.getLookAngle();
            gate.channel = quick(player, VibeGeometry.punchTicks(com.jayptucker.heroesevolved.mimicry.MimicryService.unlockLevel(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.VIBE_ID)));
            lead(gate);
            punch(gate);
            return true;
        }
        if (keyed) {
            // Cisco's way: a vibe blast leaves the palm and tears the breach open slowly where he looks.
            gate.keyed = true;
            gate.held = holding(player);
            gate.look = player.getLookAngle();
            gate.channel = HURRIED.contains(player.getUUID()) ? VibeGeometry.BREACH_OPEN_TICKS
                    : quick(player, VibeGeometry.channelTicks(com.jayptucker.heroesevolved.mimicry.MimicryService.unlockLevel(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.VIBE_ID)));
            ArmPosePayload.show(player, ArmPose.VIBE_CHANNEL, 6);
            channel(gate, gate.started);
            StyleOps.sound(gate.entry.level(), gate.entry.center(), ModSounds.VIBE_BREACH.get(), .85F,
                    gate.kind == Kind.GLIMPSE ? 1.3F : 1.02F);
            StyleOps.sound(gate.entry.level(), gate.entry.center(), ModSounds.VIBE_PULSE.get(), .7F, .62F);
            return true;
        }
        ArmPosePayload.show(player, ArmPose.VIBE_OPEN, 18);
        SetPiecePayload.send(gate.entry.level(), Piece.VIBE_BREACH_SEED, gate.entry.center().subtract(gate.entry.direction()),
                gate.entry.center(), 1, player);
        StyleOps.sound(gate.entry.level(), gate.entry.center(), ModSounds.VIBE_BREACH.get(), .85F,
                gate.kind == Kind.GLIMPSE ? 1.7F : 1.42F);
        return true;
    }

    /** Bands open a door sooner, and with every one of them on it opens at a touch. */
    static int quick(ServerPlayer player, int ticks) {
        double share = Bands.BANDS.share(player);
        return share >= .999 ? Math.min(ticks, 1) : Math.max(Math.min(ticks, 1), (int) Math.round(ticks * (1 - .6 * share)));
    }

    /** What the last press of the key cost, given back, and the key ready again. */
    static void giveBack(ServerPlayer player) {
        Gate gate = GATES.get(player.getUUID());
        com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(player,
                gate != null && gate.paid > 0 ? gate.paid : com.jayptucker.heroesevolved.ability.PowerBalance.energy("vibe_breach", 20));
        com.jayptucker.heroesevolved.cooldown.CooldownService.reset(player,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "vibe_breach"));
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(player);
    }

    /** True while a running press opens: it is punched open ahead of them whatever their Level. */
    private static boolean ahead;

    /** Breach at a run: it opens ahead of them, onto where they look, or from Level 20 the place they have picked. */
    static boolean run(ServerPlayer player) {
        close(player);
        Press press = new Press(player, player.serverLevel().getGameTime(), false, true);
        press.pace = VibeMoves.pace(player);
        PRESSES.put(player.getUUID(), press);
        ahead = keyed = true;
        try {
            int target = VibeMoves.level(player) >= 20 ? target(player) : marked(player) ? VibeFrequencies.MARKER : -1;
            boolean opened = target == VibeFrequencies.MARKER ? openToMarker(player)
                    : target >= 0 || target == VibeFrequencies.DEATH ? openTo(player, target, Kind.FREQUENCY) : open(player);
            return opened;
        } finally {
            ahead = keyed = false;
        }
    }

    /**
     * The punch that cracks a breach open: the fist thrown at the spot, a flash and a ring on the mouth's plane with chips
     * thrown off it, and the seed of the tear, which opens in {@link Gate#channel} ticks.
     */
    private static void punch(Gate gate) {
        ServerPlayer player = gate.owner;
        Mouth mouth = gate.entry;
        Press press = PRESSES.get(player.getUUID());
        // A jab was thrown as the key went down, and has cracked the air already.
        if (press == null || !press.jab) {
            ArmPosePayload.show(player, ArmPose.VIBE_PUNCH, 12);
            struck(player, mouth);
        }
        StyleOps.sound(mouth.level(), mouth.center(), ModSounds.VIBE_BREACH.get(), .85F,
                gate.kind == Kind.GLIMPSE ? 1.7F : 1.42F);
    }

    /** Where the fist lands: a flash and a ring on the mouth's plane, chips thrown off it, and the seed of the tear. */
    private static void struck(ServerPlayer player, Mouth mouth) {
        SetPiecePayload.send(mouth.level(), Piece.VIBE_HIT, mouth.center(), mouth.center().add(mouth.direction()), 1.3F, null);
        SetPiecePayload.send(mouth.level(), Piece.VIBE_BREACH_SEED, mouth.center().subtract(mouth.direction()), mouth.center(), 2, player);
        StyleOps.sound(mouth.level(), mouth.center(), SoundEvents.AMETHYST_CLUSTER_BREAK, .9F, .8F);
    }

    /** Halfway through a jab: the air cracks where the door is about to be. */
    private static void crack(ServerPlayer player) {
        Mouth mouth = entry(player);
        if (breachWorld(player.serverLevel()) && !GATES.containsKey(player.getUUID()) && entryFits(player, mouth)) struck(player, mouth);
    }

    /**
     * A punched near mouth opens where a moving viber will be, plus its usual two steps: their ground speed times the
     * time it takes to open (at most {@link #LEAD_MAX} blocks), if a body fits there; else where it was.
     */
    private static void lead(Gate gate) {
        ServerPlayer player = gate.owner;
        Mouth mouth = gate.entry;
        Press press = PRESSES.get(player.getUUID());
        Vec3 velocity = (press != null && press.pace.horizontalDistanceSqr() > 1e-6 ? press.pace : player.getDeltaMovement())
                .multiply(1, 0, 1);
        if (velocity.lengthSqr() > 4) return;
        if (mouth.flat() || velocity.lengthSqr() < .0025) return;
        Vec3 shift = velocity.scale(gate.channel + 2);
        if (shift.length() > LEAD_MAX) shift = shift.normalize().scale(LEAD_MAX);
        Mouth ahead;
        if (mouth.airborne()) ahead = new Mouth(mouth.level(), mouth.feet().add(shift), mouth.direction(), false, true, mouth.yaw());
        else {
            Vec3 floor = ground(player, mouth.feet().add(shift).add(0, 1.2, 0));
            if (floor == null || Math.abs(floor.y - mouth.feet().y) > 1.25) return;
            ahead = Mouth.grounded(mouth.level(), floor, mouth.direction(), mouth.yaw());
        }
        if (!entryFits(player, ahead)) return;
        gate.entry = ahead;
        gate.views = gate.views();
        gate.hold(ahead);
    }

    /** The farthest a punched mouth is moved ahead of a runner. */
    static final double LEAD_MAX = 6;

    /**
     * One beat of a channelled opening: the blast from the palm and the tear growing at the end of it. Re-sent every two
     * ticks as a short piece bound to the viber (so it leaves the hand they see); the newest copy takes over from the
     * last. Its scale is 1 plus how far the tear has opened, and its seed the whole channel's length, so the client
     * grows it smoothly between copies.
     */
    private static void channel(Gate gate, long now) {
        float progress = Mth.clamp((now - gate.started) / (float) gate.channel, 0, 1);
        Mouth mouth = gate.entry;
        float scale = 1 + progress + (gate.kind == Kind.WAY_BACK ? VibeGeometry.WAY_BACK_FLAG : 0);
        var payload = new SetPiecePayload(Piece.VIBE_BREACH_CHANNEL.ordinal(), mouth.center(),
                mouth.center().add(mouth.direction()), scale, gate.owner.getId(), gate.channel, 0);
        for (ServerPlayer viewer : mouth.level().players())
            if (viewer.position().distanceToSqr(mouth.center()) <= 128 * 128
                    && !com.jayptucker.heroesevolved.time.TimeVeil.masks(viewer, mouth.center()))
                PacketDistributor.sendToPlayer(viewer, payload);
        if (gate.owner.level() == mouth.level() && !mouth.level().players().contains(gate.owner))
            PacketDistributor.sendToPlayer(gate.owner, payload);
    }

    /** While a keyed breach opens, its near mouth turns with the viber's look (a floor breach stays in the floor). */
    private static void follow(Gate gate) {
        if (gate.flat() || gate.owner.level() != gate.entry.level()) return;
        Mouth next = upright(gate.owner, 89.99F);
        if (next.center().distanceToSqr(gate.entry.center()) < 1e-6 && next.direction().distanceToSqr(gate.entry.direction()) < 1e-6) return;
        if (entryFits(gate.owner, next)) {
            gate.entry = next;
            gate.hold(next);
        }
    }

    /** Where a frequency can be tuned: on the ground where the viber stands, with room for a mouth. Null (and told) if not. */
    static Mouth markable(ServerPlayer player) {
        if (!travelWorld(player.serverLevel())) {
            fail(player, sealedHere(player.serverLevel()));
            return null;
        }
        Mouth mouth = Mouth.upright(player.serverLevel(), player.position(), StyleOps.facing(player));
        if (!player.onGround() || !exitFits(player, mouth)) {
            fail(player, "no_mark");
            return null;
        }
        return mouth;
    }

    /**
     * Whether a breach may lead into or out of this world: frequencies, the way back, visions and tuning. The mod's
     * story and rewind worlds own their own entrances and exits.
     */
    static boolean travelWorld(ServerLevel level) {
        return !level.dimension().location().getNamespace().equals(HeroesEvolved.MOD_ID);
    }

    /**
     * Whether a breach may open within this world: every travel world, and the Wither's Ossuary, whose fight asks for
     * breaches (hopping out of the discharge, crossing the floor), though none leads in or out: the return breach is
     * still the way home. A breach there stays inside it, since its far mouth is found in the viber's own world.
     */
    public static boolean breachWorld(ServerLevel level) {
        return travelWorld(level) || level.dimension().equals(com.jayptucker.heroesevolved.wither.WitherGeometry.DIMENSION);
    }

    /** Why a breach to or from elsewhere is refused here: the Ossuary says breaches stay inside it. */
    static String sealedHere(ServerLevel level) {
        return breachWorld(level) ? "sealed_in" : "restricted";
    }

    static Vec3 aimedGround(ServerPlayer player, double range) {
        Vec3 aim = player.getLookAngle();
        BlockHitResult hit = aimHit(player, aim, range);
        return ground(player, hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().subtract(aim.scale(.65)) : hit.getLocation());
    }

    private static Vec3 aim(ServerPlayer player) {
        return Vec3.directionFromRotation(Mth.clamp(player.getXRot(), -89.99F, 89.99F), player.getYRot());
    }

    private static BlockHitResult aimHit(ServerPlayer player, Vec3 aim, double range) {
        Vec3 eye = player.getEyePosition();
        ServerLevel level = player.serverLevel();
        if (aim.y > 0) range = Math.min(range, Math.max(0, (level.getMaxBuildHeight() - 2.5 - eye.y) / aim.y));
        else if (aim.y < 0) range = Math.min(range, Math.max(0, (level.getMinBuildHeight() + .1 - eye.y) / aim.y));
        // March only through chunks already on the server, before asking for block collision.
        for (int d = 1; d <= Math.ceil(range); d++) {
            if (!level.hasChunkAt(BlockPos.containing(eye.add(aim.scale(Math.min(d, range)))))) {
                range = d - 1;
                break;
            }
        }
        return level.clip(new ClipContext(eye, eye.add(aim.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
    }

    private static Vec3 ground(ServerPlayer player, Vec3 point) {
        if (!player.serverLevel().hasChunkAt(BlockPos.containing(point))) return null;
        Vec3 floor = StyleOps.ground(player.serverLevel(), point);
        if (floor.equals(point) || !SpaceTimeService.safe(player, floor)) return null;
        return floor;
    }

    public static boolean flash(ServerPlayer player) {
        if (!VibeService.ready(player) || !breachWorld(player.serverLevel())) return false;
        Vec3 point = aimedGround(player, 11);
        if (point == null || point.distanceToSqr(player.position()) < 4) return fail(player, "no_exit");
        Vec3 facing = StyleOps.facing(player);
        Vec3 origin = player.position().add(0, VibeGeometry.PORTAL_HEIGHT, 0);
        ArmPosePayload.show(player, ArmPose.VIBE_STEP, 13);
        SetPiecePayload.send(player.serverLevel(), Piece.VIBE_BREACH_ARRIVE, origin, origin.add(facing), 1, null);
        if (!move(player, player.serverLevel(), point)) return false;
        arrival(player, facing);
        return true;
    }

    /** Ticks from an awakening's breach opening under someone to their dropping through it. */
    public static final int AWAKEN_DROP = 6;
    /** How far a breach takes an awakening traveller from the fight when they are alone: the first safe spot from the far end. */
    public static final double[] AWAKEN_DISTANCES = {28, 24, 20, 16};
    private static final int[] AWAKEN_TURNS = {0, 25, -25, 50, -50, 90, -90};

    /**
     * Vibe's awakening (December 2026). A breach opens flat in the ground under {@code ward} (the owner themself, or
     * the ally they woke for), and {@link #AWAKEN_DROP} ticks later they drop through it and out of another breach
     * overhead: alone, the first safe spot {@link #AWAKEN_DISTANCES} away from the threats; an ally, beside the owner.
     * Whatever was hunting them loses them.
     */
    static void rescue(ServerPlayer owner, net.minecraft.world.entity.LivingEntity ward, List<net.minecraft.world.entity.LivingEntity> threats) {
        ServerLevel level = owner.serverLevel();
        Vec3 under = ward.position().add(0, .06, 0);
        SetPiecePayload.send(level, Piece.VIBE_BREACH_ARRIVE, under, under.add(0, 1, 0), 1, null);
        StyleOps.sound(level, under, ModSounds.VIBE_BREACH.get(), .9F, .8F);
        boolean alone = ward == owner;
        Vec3 away = com.jayptucker.heroesevolved.intro.Danger.away(ward.position(), threats, StyleOps.facing(owner));
        com.jayptucker.heroesevolved.combat.PowerCombos.later(owner.getServer(), AWAKEN_DROP, () -> {
            if (!ward.isAlive() || ward.level() != level || owner.isRemoved() || owner.level() != level) return;
            Vec3 to = alone ? far(owner, away, threats) : beside(owner, ward);
            if (to == null) return;
            if (ward.isPassenger()) ward.stopRiding();
            SetPiecePayload.send(level, Piece.VIBE_BREACH_CLOSE, under, under.add(0, 1, 0), 1, null);
            Vec3 exit = to.add(0, ward.getBbHeight() + 1.3, 0);
            SetPiecePayload.send(level, Piece.VIBE_BREACH_ARRIVE, exit, exit.add(0, -1, 0), 1, null);
            // Dropped out of the mouth overhead, a little above the ground.
            Vec3 arrive = to.add(0, .5, 0);
            Vec3 direction = alone ? away : StyleOps.facing(owner).scale(-1);
            for (Mob mob : level.getEntitiesOfClass(Mob.class, ward.getBoundingBox().inflate(32), mob -> mob.getTarget() == ward))
                mob.setTarget(null);
            if (ward instanceof ServerPlayer player) {
                if (move(player, level, arrive)) arrival(player, direction);
            } else {
                ward.teleportTo(arrive.x, arrive.y, arrive.z);
                ward.resetFallDistance();
                arrival(ward, direction);
            }
        });
    }

    /** The first safe place to stand far from the fight along {@code away}, turning off it if that way is blocked. */
    private static Vec3 far(ServerPlayer owner, Vec3 away, List<net.minecraft.world.entity.LivingEntity> threats) {
        for (double distance : AWAKEN_DISTANCES) {
            for (int turn : AWAKEN_TURNS) {
                double angle = Math.toRadians(turn), cos = Math.cos(angle), sin = Math.sin(angle);
                Vec3 dir = new Vec3(away.x * cos - away.z * sin, 0, away.x * sin + away.z * cos);
                Vec3 spot = landing(owner, owner.position().add(dir.scale(distance)));
                if (spot == null) continue;
                boolean hunted = false;
                for (var threat : threats) if (threat.isAlive() && threat.distanceToSqr(spot) < 64) hunted = true;
                if (!hunted) return spot;
            }
        }
        return null;
    }

    /** A safe place for {@code ward} to stand at the owner's side (in front, to either side, behind, or where they stand). */
    private static Vec3 beside(ServerPlayer owner, net.minecraft.world.entity.LivingEntity ward) {
        Vec3 facing = StyleOps.facing(owner), side = new Vec3(-facing.z, 0, facing.x);
        double gap = Math.max(1.4, (owner.getBbWidth() + ward.getBbWidth()) * .5 + .8);
        for (Vec3 offset : List.of(facing.scale(gap), side.scale(gap), side.scale(-gap), facing.scale(-gap))) {
            Vec3 spot = landing(ward, owner.position().add(offset));
            if (spot != null) return spot;
        }
        return owner.position();
    }

    /** The ground under {@code at} (looked for from a few blocks above it) if {@code body} could stand there, or null. */
    private static Vec3 landing(net.minecraft.world.entity.LivingEntity body, Vec3 at) {
        ServerLevel level = (ServerLevel) body.level();
        if (!level.hasChunkAt(BlockPos.containing(at))) return null;
        Vec3 spot = StyleOps.ground(level, at.add(0, 6, 0));
        if (spot.y > at.y + 6 - 1e-3 && spot.y < at.y + 6 + 1e-3) return null;
        return SpaceTimeService.safe(body, spot) && SpaceTimeService.safe(body, spot.add(0, .5, 0)) ? spot : null;
    }

    public static boolean close(ServerPlayer player) {
        Gate gate = GATES.remove(player.getUUID());
        if (gate == null) return VibeFrequencies.cancelPending(player);
        if (GATES.isEmpty() && DOORWAYS.isEmpty()) BreachVoiceRoutes.clear();
        if (gate.opened >= 0) Doors.shut(gate);
        gate.ticket(false);
        for (View view : gate.views)
            for (ServerPlayer viewer : view.sent.values()) PacketDistributor.sendToPlayer(viewer, BreachViewPayload.ended(view.id));
        if (gate.opened >= 0) {
            for (Mouth mouth : gate.mouths()) {
                show(gate, mouth, Piece.VIBE_BREACH_CLOSE);
                StyleOps.sound(mouth.level(), mouth.center(), ModSounds.VIBE_SHUT.get(), .65F, 1.55F);
            }
        } else {
            SetPiecePayload.send(gate.entry.level(), Piece.VIBE_BREACH_CLOSE, gate.entry.center(),
                    gate.entry.center().add(gate.entry.direction()), 1, null);
        }
        return true;
    }

    static void tick(MinecraftServer server) {
        VibeFrequencies.tick(server);
        for (var entry : List.copyOf(PRESSES.entrySet())) {
            Press press = entry.getValue();
            if (press.handled || press.fired) continue;
            ServerPlayer player = press.player;
            if (player.server != server) continue;
            if (player.isRemoved() || !canOpen(player)) {
                PRESSES.remove(entry.getKey());
                continue;
            }
            press.pace = player.position().subtract(press.was);
            press.was = player.position();
            long age = player.serverLevel().getGameTime() - press.at;
            if (press.jab && age == VibeGeometry.JAB_TICKS / 2) crack(player);
            if (age >= (press.jab ? VibeGeometry.JAB_TICKS : HOLD_TICKS)) fire(player, press);
        }
        for (Gate gate : List.copyOf(GATES.values())) {
            if (gate.owner.server != server) continue;
            long now = gate.entry.level().getGameTime();
            if (!VibeService.active(gate.owner) || gate.owner.isPassenger()
                    || !gate.shaken() && gate.mouths().stream().noneMatch(mouth -> gate.owner.level() == mouth.level())
                    || gate.opened >= 0 && now - gate.opened >= gate.lifetime && !gate.shaken()) {
                close(gate.owner);
                continue;
            }
            if (gate.opened < 0) {
                if (gate.punch && now - gate.started < gate.channel) {
                    // Punched: it cracks open on its own, where it was struck; the viber is free to move.
                    if (!canOpen(gate.owner)) close(gate.owner);
                    continue;
                }
                if (gate.keyed && !gate.punch && now - gate.started <= gate.channel) {
                    // Channelling: the viber has to keep at it, and the tear turns with their look.
                    if (!canOpen(gate.owner) || gate.owner.level() != gate.entry.level()) {
                        close(gate.owner);
                        continue;
                    }
                    follow(gate);
                    if ((now - gate.started) % 2 == 0) channel(gate, now);
                    if ((now - gate.started) % 4 == 0) ArmPosePayload.show(gate.owner, ArmPose.VIBE_CHANNEL, 6);
                    if ((now - gate.started) % 6 == 3)
                        StyleOps.sound(gate.entry.level(), gate.entry.center(), SoundEvents.AMETHYST_BLOCK_RESONATE, .5F,
                                .7F + .9F * (now - gate.started) / gate.channel);
                    if (now - gate.started < gate.channel) continue;
                }
                if (now - gate.started < gate.channel) continue;
                if (!gate.entry.level().isPositionEntityTicking(BlockPos.containing(gate.entry.feet()))
                        || !gate.exit.level().isPositionEntityTicking(BlockPos.containing(gate.exit.feet()))) {
                    if (now - gate.started < LOAD_TIMEOUT) continue;
                    fail(gate.owner, "no_exit");
                    close(gate.owner);
                    continue;
                }
                if (gate.keyed && !gate.punch && gate.kind == Kind.AIMED && !gate.marked && !gate.flat()
                        && gate.owner.getLookAngle().dot(gate.look) < .999) {
                    // The tear turned as it opened: the far mouth goes where the viber looks now.
                    Mouth exit = aimedExit(gate.owner, gate.entry);
                    if (exit != null) {
                        gate.exit = exit;
                        gate.hold(exit);
                    }
                }
                if (gate.kind != Kind.GLIMPSE && VibeMoves.has(gate.owner, "wide_load") && Doors.roomy(gate.owner, gate.entry) && Doors.roomy(gate.owner, gate.exit))
                    gate.wide = VibeGeometry.WIDE;
                gate.views = gate.views();
                boolean entryClear = gate.flat() ? safe(gate.owner, gate.entry, gate.entry.feet()) : passable(gate.owner, gate.entry);
                if (!entryClear || !exitFits(gate.owner, gate.exit)) {
                    fail(gate.owner, "no_exit");
                    close(gate.owner);
                    continue;
                }
                gate.opened = now;
                if (gate.marked) unmark(gate.owner, true);
                gate.entry.level().resetEmptyTime();
                gate.exit.level().resetEmptyTime();
                // Each mouth shows the terrain round the other one. A channelled mouth is already open: it only flares.
                for (Mouth mouth : gate.mouths()) {
                    pop(gate, mouth, gate.keyed && !gate.punch && mouth == gate.entry);
                    Doors.opened(gate.owner, mouth);
                }
                if (gate.keyed && !gate.punch) ArmPosePayload.show(gate.owner, ArmPose.VIBE_OPEN, 12);
            }
            if ((now - gate.opened) % 10 == 0) {
                boolean obstructed = gate.flat()
                        ? !safe(gate.owner, gate.entry, gate.entry.feet()) || !exitFits(gate.owner, gate.exit)
                        : !passable(gate.owner, gate.entry) || !exitFits(gate.owner, gate.exit);
                if (!obstructed && gate.third != null && !exitFits(gate.owner, gate.third)) { gate.third = null; gate.views = gate.views(); }
                if (obstructed) {
                    close(gate.owner);
                    continue;
                }
                for (Mouth mouth : gate.mouths()) show(gate, mouth, Piece.VIBE_BREACH_OPEN);
                share(gate, now);
            }
            if ((now - gate.opened) % BreachActorsPayload.UPDATE_TICKS == 0) {
                for (View view : gate.views) shareActors(view);
            }
            if (gate.kind != Kind.GLIMPSE) {
                if (gate.flat()) drops(gate, now);
                else {
                    transit(gate, now);
                    if (gate.wide > 1) Passage.rides(gate);
                }
            }
        }
        for (Gate gate : List.copyOf(DOORWAYS)) {
            if (gate.owner.server != server) continue;
            long now = gate.entry.level().getGameTime();
            if (now - gate.opened >= gate.lifetime || !gate.door.rules.stands()) {
                gate.door.shut();
                continue;
            }
            if ((now - gate.opened) % 10 == 0) share(gate, now);
            if ((now - gate.opened) % BreachActorsPayload.UPDATE_TICKS == 0) for (View view : gate.views) shareActors(view);
            if (now - gate.opened >= Doorway.OPEN) transit(gate, now);
        }
        BreachVoiceRoutes.publish(open().stream()
                .filter(gate -> gate.owner.server == server && gate.kind != Kind.GLIMPSE && gate.opened >= 0)
                .flatMap(gate -> gate.third == null ? java.util.stream.Stream.of(new BreachVoiceRoutes.Link(gate.entry, gate.exit))
                        : gate.mouths().stream().map(mouth -> new BreachVoiceRoutes.Link(mouth, gate.next(mouth)))).toList(), MindVoiceRoutes.voiceDistance());
    }

    /** Sends a bounded, live view of entities even when the viewer isn't tracking the destination's chunks. */
    private static void shareActors(View view) {
        if (view.sent.isEmpty()) return;
        ServerLevel far = view.there.level();
        Vec3 center = view.there.center();
        ChunkPos chunk = view.there.chunk();
        if (far.getChunkSource().getChunkNow(chunk.x, chunk.z) == null) return;
        var volume = new AABB(center, center).inflate(BreachSnapshot.REACH);
        var actors = far.getEntities((Entity) null, volume, entity -> entity.isAlive() && !entity.isSpectator() && !entity.isInvisible()
                && BreachActorsPayload.Actor.showable(entity) && entity.distanceToSqr(center) <= BreachSnapshot.REACH * BreachSnapshot.REACH);
        actors.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(center)));
        // Reserve room for both sides of the mouth, even when a crowd stands on one side.
        int front = 0, back = 0;
        var visible = new java.util.ArrayList<Entity>(BreachActorsPayload.LIMIT);
        for (Entity actor : actors) {
            boolean ahead = actor.getBoundingBox().getCenter().subtract(center).dot(view.there.direction()) >= 0;
            if (ahead ? front >= BreachActorsPayload.LIMIT / 2 : back >= BreachActorsPayload.LIMIT / 2) continue;
            visible.add(actor);
            if (ahead) front++;
            else back++;
        }
        var payload = new BreachActorsPayload(view.id, visible.stream()
                .map(entity -> BreachActorsPayload.Actor.capture(far, entity)).filter(java.util.Objects::nonNull).toList());
        for (ServerPlayer viewer : view.sent.values()) {
            if (viewer.level() == view.here.level() && viewer.distanceToSqr(view.here.center()) <= VIEW_RANGE * VIEW_RANGE) {
                PacketDistributor.sendToPlayer(viewer, payload);
            }
        }
    }

    /** Sends each mouth's view to players near it who don't have it yet, and forgets those who left its world. */
    private static void share(Gate gate, long now) {
        int left = (int) Math.max(1, gate.lifetime - (now - gate.opened)) + VibeGeometry.VIEW_LINGER_TICKS;
        for (View view : gate.views) {
            view.sent.values().removeIf(viewer -> viewer.isRemoved() || viewer.level() != view.here.level());
            Vec3 center = view.here.center();
            List<ServerPlayer> near = new java.util.ArrayList<>(view.here.level().players());
            // The owner always sees through their own breach, even when the level doesn't list them (test players).
            if (gate.owner.level() == view.here.level() && !near.contains(gate.owner)) near.add(gate.owner);
            for (ServerPlayer viewer : near) {
                if (view.sent.containsKey(viewer.getUUID()) || viewer.position().distanceToSqr(center) > VIEW_RANGE * VIEW_RANGE) continue;
                if (view.snapshot == null) {
                    if (!BreachSnapshot.ready(view.there.level(), view.there.center())) break;
                    // Both faces of a door look on the same place.
                    for (View other : gate.views) if (other.there == view.there && other.snapshot != null) view.snapshot = other.snapshot;
                    if (view.snapshot == null) view.snapshot = gate.door == null ? BreachSnapshot.capture(view.there.level(), view.there.center())
                            : BreachSnapshot.capture(view.there.level(), view.there.center(), gate.door.leaf);
                }
                view.sent.put(viewer.getUUID(), viewer);
                PacketDistributor.sendToPlayer(viewer, viewPayload(gate, view, left));
            }
        }
    }

    /** What a viewer is sent of one mouth: both mouths' frames, how long to show it, where shots through it go, the far side. */
    static BreachViewPayload viewPayload(Gate gate, View view, int ticks) {
        int route = gate.kind == Kind.GLIMPSE ? BreachViewPayload.ROUTE_NONE
                : view.here.level() == view.there.level() ? BreachViewPayload.ROUTE_SAME_WORLD : BreachViewPayload.ROUTE_OTHER_WORLD;
        return new BreachViewPayload(view.id, view.here.center(), view.here.yaw(), view.here.direction(), view.there.center(),
                view.there.yaw(), view.there.direction(), ticks, route, gate.wide, gate.door != null, view.snapshot);
    }

    /** Package-visible for tests: the view clients are sent of one of a viber's open mouths (0 near, 1 far). */
    static BreachViewPayload viewPayload(ServerPlayer owner, int mouth) {
        Gate gate = GATES.get(owner.getUUID());
        return gate == null || gate.views == null ? null : viewPayload(gate, gate.views[mouth], gate.lifetime);
    }

    /** Package-visible for tests: what one of a viber's open mouths shows (0 the near mouth, 1 the far one). */
    static BreachSnapshot view(ServerPlayer owner, int mouth) {
        Gate gate = GATES.get(owner.getUUID());
        return gate == null ? null : gate.views[mouth].snapshot;
    }

    /** Package-visible for tests: where one of a viber's open mouths stands (0 near, 1 far), and whether it lies flat. */
    static Vec3 mouthAt(ServerPlayer owner, int mouth) {
        Gate gate = GATES.get(owner.getUUID());
        return gate == null ? null : (mouth == 0 ? gate.entry : gate.exit).feet();
    }

    static boolean flat(ServerPlayer owner) {
        Gate gate = GATES.get(owner.getUUID());
        return gate != null && gate.flat();
    }

    static boolean shown(ServerPlayer owner, int mouth, ServerPlayer viewer) {
        Gate gate = GATES.get(owner.getUUID());
        return gate != null && gate.views[mouth].sent.containsKey(viewer.getUUID());
    }

    static Kind kind(ServerPlayer owner) {
        Gate gate = GATES.get(owner.getUUID());
        return gate == null ? null : gate.kind;
    }

    /** Tests: the far mouth of this viber's breach, or null. */
    static Mouth entryOf(ServerPlayer owner) {
        Gate gate = GATES.get(owner.getUUID());
        return gate == null ? null : gate.entry;
    }

    static Mouth exitOf(ServerPlayer owner) {
        Gate gate = GATES.get(owner.getUUID());
        return gate == null ? null : gate.exit;
    }

    /** Tests: whether this viber's breach came out at a marker, and how long it stays open (ticks). */
    static boolean toMarker(ServerPlayer owner) {
        Gate gate = GATES.get(owner.getUUID());
        return gate != null && gate.marked;
    }

    static int lifetime(ServerPlayer owner) {
        Gate gate = GATES.get(owner.getUUID());
        return gate == null ? -1 : gate.lifetime;
    }

    /**
     * A floor breach drops travelers through the hole and out of the ceiling mouth above the destination. Jumping
     * into the ceiling mouth sends them back out beside the hole. A traveler isn't taken again for
     * {@link #DROP_GAP} ticks, so landing near a mouth never bounces them straight back.
     */
    private static void drops(Gate gate, long now) {
        gate.dropped.values().removeIf(at -> now - at > DROP_GAP);
        for (Mouth from : gate.mouths()) {
            Mouth to = gate.next(from);
            boolean down = from == gate.entry;
            for (LivingEntity traveler : travelers(gate, from, 2)) {
                if (gate.dropped.containsKey(traveler.getUUID())) continue;
                Vec3 offset = traveler.position().subtract(from.feet());
                if (!VibeGeometry.inside(offset, from.direction(), gate.width(), gate.height())) continue;
                // Down through a hole: feet on (or just above) the floor it is cut in. Up into a ceiling: head through it.
                boolean through = down ? offset.y > -.3 && offset.y < .8
                        : traveler.getEyeY() >= from.feet().y - .15 && traveler.getEyeY() < from.feet().y + 1.2;
                if (!through) continue;
                Vec3 arrival = down ? to.feet().subtract(0, Math.max(2.05, dimensions(traveler).height() + .15), 0)
                        : beside(traveler, to);
                if (down && !exitFits(gate.owner, to)) {
                    if (traveler instanceof ServerPlayer player) fail(player, "no_exit");
                    close(gate.owner);
                    return;
                }
                if (arrival == null || !clear(traveler, to.level(), dimensions(traveler).makeBoundingBox(arrival))) continue;
                float yaw = traveler.getYRot() + to.yaw() - from.yaw();
                // A door keeps your speed: whoever drops in at a run or out of the sky leaves the other the same way.
                Vec3 pace = Passage.pace(traveler), turned = from.rotate(pace.multiply(1, 0, 1), to).multiply(1, 0, 1);
                Vec3 velocity = down ? turned.add(0, Math.min(-.35, Math.max(-3, pace.y)), 0) : turned.add(0, .2, 0);
                LivingEntity crossed = moveTraveler(gate, from, traveler, to, arrival, yaw, traveler.getXRot(), velocity);
                if (crossed == null) continue;
                gate.dropped.put(crossed.getUUID(), now);
                arrived(gate, crossed, down ? DOWN : Vec3.directionFromRotation(0, to.yaw()));
            }
        }
    }

    /** Where someone coming back up through a ceiling lands: a step beside the hole they fell through, or on it. */
    private static Vec3 beside(LivingEntity traveler, Mouth hole) {
        Vec3 step = hole.feet().add(Vec3.directionFromRotation(0, hole.yaw()).scale(1.5));
        if (safe(traveler, hole, step)) return step;
        return safe(traveler, hole, hole.feet()) ? hole.feet() : null;
    }

    private static void arrived(Gate gate, LivingEntity traveler, Vec3 direction) {
        if (gate.door != null) { gate.door.rules.through(traveler, traveler.level() == gate.exit.level() && traveler.position().distanceToSqr(gate.exit.feet()) < 64); return; }
        stepped(traveler, direction);
        if (traveler == gate.owner) VibeService.prime(gate.owner);
        if (SkillTreeService.has(gate.owner, "vibe_horizon")) {
            traveler.clearFire();
            StyleOps.effect(traveler, net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 80, 0);
        }
    }

    /**
     * Walking (or running, riding, falling) through an upright mouth. A player's own client carries them through on the frame
     * their eye meets the opening ({@link Passage}), so this only follows it; everyone else is moved here, on the tick they
     * cross. Either way they come out at the same place across the far mouth as they went in at, at the pace they had.
     */
    private static void transit(Gate gate, long now) {
        Map<UUID, Approach> next = new HashMap<>();
        Set<UUID> moved = new HashSet<>();
        for (Mouth from : gate.mouths()) {
            Mouth to = gate.next(from);
            for (LivingEntity traveler : travelers(gate, from, 14)) {
                if (moved.contains(traveler.getUUID())) continue;
                Vec3 center = traveler.getBoundingBox().getCenter();
                if (center.distanceToSqr(from.center()) > 196) continue;
                next.put(traveler.getUUID(), new Approach(from.level(), center));
                double side;
                Approach previous = gate.previous.get(traveler.getUUID());
                Passage.Due due = Passage.due(traveler, gate, from, now);
                if (due != null) side = due.side();
                else {
                    if (previous == null || previous.world() != from.level() || previous.center().distanceToSqr(center) > 196) continue;
                    if (gate.crossing(previous.center(), center, from) == null) continue;
                    // Come out on the side you were heading for, turned by the angle between the mouths, so walking
                    // back through the exit lands you behind the entry instead of in front of it (and bouncing back).
                    side = center.subtract(previous.center()).dot(from.direction()) < 0 ? -1 : 1;
                    // Their client will take them through itself, any moment now.
                    if (Passage.leads(traveler, gate, from, to) && Passage.wait(traveler, gate, from, side, now)) continue;
                }
                Vec3 pace = previous == null ? traveler.getDeltaMovement() : Passage.pace(traveler, center.subtract(previous.center()));
                Vec3 arrival = Passage.arrival(traveler, from, to, side, traveler.position());
                if (arrival == null) {
                    if (traveler instanceof ServerPlayer player) fail(player, "no_exit");
                    continue;
                }
                Vec3 heading = from.rotate(traveler.getLookAngle(), to);
                float yaw = heading.horizontalDistanceSqr() < 1e-8 ? traveler.getYRot() + to.yaw() - from.yaw() : VibeGeometry.yaw(heading);
                LivingEntity crossed = moveTraveler(gate, from, traveler, to, arrival, yaw, VibeGeometry.pitch(heading), from.rotate(pace, to));
                if (crossed == null) continue;
                moved.add(crossed.getUUID());
                next.put(crossed.getUUID(), new Approach(to.level(), crossed.getBoundingBox().getCenter()));
                arrived(gate, crossed, to.direction().scale(side));
            }
        }
        gate.previous.clear();
        gate.previous.putAll(next);
    }

    /**
     * A player's client took them through the mouth whose window is {@code view} ({@code back}: they changed their mind in the
     * doorway) and says where that put them. Believed if they could have crossed it, and the place is one they could be
     * in; otherwise they are put back where the server has them. False if it was refused.
     */
    static boolean walked(ServerPlayer player, int view, boolean back, Vec3 at, Vec3 velocity, float yaw, float pitch) {
        for (Gate gate : open()) {
            if (gate.owner.server != player.server || gate.opened < 0 || gate.kind == Kind.GLIMPSE || gate.flat()) continue;
            for (View window : gate.views) {
                if (window.id != view) continue;
                Mouth from = back ? window.there : window.here, to = back ? window.here : window.there;
                double reach = 5 + gate.width();
                if (from.level() != to.level() || player.level() != from.level() || !canCross(gate, player)
                        || player.position().distanceToSqr(from.feet()) > reach * reach || at.distanceToSqr(to.feet()) > reach * reach) return false;
                // Past the land their client has loaded it can't see the floor, and may put their feet in it: a nudge up, not a refusal.
                double lift = 0;
                for (double up : new double[]{0, .1, .25, .55, 1.05, -1}) {
                    lift = up;
                    if (up >= 0 && clear(player, to.level(), dimensions(player).makeBoundingBox(at.add(0, up, 0)).deflate(.01))) break;
                }
                if (lift < 0) return false;
                Vec3 flat = velocity.length() > 4 ? velocity.normalize().scale(4) : velocity;
                if (!EntityCarryService.travelWithCargo(player, to.level(), at, yaw, () -> Passage.follow(player, at, flat, yaw, pitch))) return false;
                if (lift > 0) player.connection.teleport(at.x, at.y + lift, at.z, yaw, pitch, net.minecraft.world.entity.RelativeMovement.ALL);
                Passage.seen(gate, window, player, back);
                gate.previous.put(player.getUUID(), new Approach(to.level(), player.getBoundingBox().getCenter()));
                if (!back) arrived(gate, player, to.direction());
                return true;
            }
        }
        return false;
    }

    /** Which window of a gate looks through {@code from}. */
    static int window(Gate gate, Mouth from) {
        for (View view : gate.views) if (view.here == from) return view.id;
        return -1;
    }
    static boolean sees(Gate gate, Mouth from, ServerPlayer player) {
        for (View view : gate.views) if (view.here == from) return view.sent.containsKey(player.getUUID());
        return false;
    }

    private static List<LivingEntity> travelers(Gate gate, Mouth mouth, double range) {
        Vec3 center = mouth.center();
        List<LivingEntity> nearby = new ArrayList<>(mouth.level().getEntitiesOfClass(Mob.class,
                new AABB(center, center).inflate(range), Mob::isAlive));
        nearby.addAll(mouth.level().players());
        if (gate.owner.level() == mouth.level() && !nearby.contains(gate.owner)) nearby.add(gate.owner);
        nearby.removeIf(entity -> !canCross(gate, entity));
        return nearby;
    }

    private static boolean canCross(Gate gate, LivingEntity entity) {
        if (!entity.isAlive() || entity.isSpectator() || entity.isPassenger() || entity.isSleeping() || gate.door != null && !gate.door.rules.lets(entity)) return false;
        // An open breach is a door for anyone (Trello #284): foes and strangers cross it as friends and mobs do. Only
        // allies could before, so a foe chasing the viber hit an invisible wall where everything else walked through.
        // Someone else walking through needs only to be free to move, not to have powers that work right now.
        if (entity instanceof ServerPlayer player)
            return (player == gate.owner && gate.door == null ? PowerRules.canAct(player) : !PowerRules.immobilized(player))
                    && (!player.isVehicle() || EntityCarryService.isCarrying(player));
        var size = dimensions(entity);
        return !entity.isVehicle() && size.width() <= gate.width() * 2 && size.height() <= gate.height() * 2
                && !com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(entity)
                && !com.jayptucker.heroesevolved.time.TimeStopService.isStopped(entity);
    }

    private static LivingEntity moveTraveler(Gate gate, Mouth from, LivingEntity entity, Mouth to, Vec3 at, float yaw, float pitch, Vec3 velocity) {
        // First, so every client that watches it go carries its own copy through, and never sees it slide from door to door.
        Passage.tell(gate, from, entity, to, at, yaw, pitch, velocity);
        if (entity instanceof ServerPlayer player) {
            if (!EntityCarryService.travelWithCargo(player, to.level(), at, yaw, () -> move(player, to.level(), at, yaw, pitch))) {
                fail(player, "no_exit");
                return null;
            }
            if (velocity.lengthSqr() > 1e-4) StyleOps.push(player, velocity);
            return player;
        }
        LivingEntity arrived = entity;
        if (entity.level() == to.level()) {
            entity.moveTo(at.x, at.y, at.z, yaw, pitch);
        } else {
            if (!entity.canChangeDimensions((ServerLevel) entity.level(), to.level()) || VibeBeast.isBeast(entity)
                    || !(entity.changeDimension(new DimensionTransition(to.level(), at, velocity, yaw, pitch,
                    DimensionTransition.DO_NOTHING)) instanceof LivingEntity moved)) return null;
            arrived = moved;
            arrived.setXRot(pitch);
        }
        arrived.setYHeadRot(yaw);
        arrived.setYBodyRot(yaw);
        arrived.resetFallDistance();
        if (arrived instanceof Mob mob) {
            // Whoever it was after may be a step away now: it looks again at once and doesn't stand in the doorway.
            mob.getNavigation().stop();
            if (mob.getTarget() != null) mob.getNavigation().moveTo(mob.getTarget(), 1);
            else mob.getMoveControl().setWantedPosition(at.x + velocity.x * 20, at.y, at.z + velocity.z * 20, 1);
        }
        StyleOps.push(arrived, velocity);
        return arrived;
    }

    private static boolean move(ServerPlayer player, ServerLevel level, Vec3 to) {
        return move(player, level, to, player.getYRot());
    }

    private static boolean move(ServerPlayer player, ServerLevel level, Vec3 to, float yaw) {
        return move(player, level, to, yaw, player.getXRot());
    }

    private static boolean move(ServerPlayer player, ServerLevel level, Vec3 to, float yaw, float pitch) {
        CROSSING.add(player.getUUID());
        boolean moved;
        try {
            yaw = Mth.wrapDegrees(yaw);
            moved = player.serverLevel() == level
                    ? player.teleportTo(level, to.x, to.y, to.z, Set.of(), yaw, pitch)
                    : player.changeDimension(new DimensionTransition(level, to, Vec3.ZERO, yaw, pitch,
                            DimensionTransition.DO_NOTHING)) == player;
        } finally {
            CROSSING.remove(player.getUUID());
        }
        if (!moved) return false;
        player.resetFallDistance();
        StyleOps.push(player, Vec3.ZERO);
        return true;
    }

    /**
     * A step of the viber's own through a door that only they use (a leap, a stride, a hop): to {@code at}, going
     * {@code velocity}. Their client keeps its own look and glides its eye there over {@code glide} ticks, so nothing jumps;
     * less than nothing, and the eye goes in at one door and comes out of the other behind them, settling over that many.
     */
    static void slip(ServerPlayer player, Vec3 at, Vec3 velocity, int glide) {
        Passage.glide(player, at, glide);
        CROSSING.add(player.getUUID());
        try {
            player.connection.teleport(at.x, at.y, at.z, player.getYRot(), player.getXRot(),
                    Set.of(net.minecraft.world.entity.RelativeMovement.Y_ROT, net.minecraft.world.entity.RelativeMovement.X_ROT));
        } finally {
            CROSSING.remove(player.getUUID());
        }
        // Nobody's client is behind a stand-in player, and its connection carries nothing.
        if (player instanceof net.neoforged.neoforge.common.util.FakePlayer) player.setPos(at);
        player.resetFallDistance();
        StyleOps.push(player, velocity);
        VibeService.prime(player);
    }

    static boolean crossing(ServerPlayer player) { return CROSSING.contains(player.getUUID()); }

    static ShotCrossing shotCrossing(Projectile shot, Vec3 from, Vec3 to) {
        ShotCrossing nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (Gate gate : GATES.values()) {
            if (gate.opened < 0 || gate.kind == Kind.GLIMPSE) continue;
            for (Mouth mouth : gate.mouths()) {
                if (shot.level() != mouth.level()) continue;
                Vec3 hit = VibeGeometry.crossing(from, to, mouth.center(), mouth.direction(), gate.width(), gate.height());
                if (hit == null) continue;
                double along = hit.distanceToSqr(from);
                if (along >= distance) continue;
                nearest = new ShotCrossing(gate, mouth, gate.next(mouth), hit);
                distance = along;
            }
        }
        return nearest;
    }

    /**
     * Through the Seam: the first of the owner's open mouths the segment crosses, mapped onto the other mouth at the
     * same place across its face. Only links whose two mouths are in the owner's world carry a wave; a glimpse
     * carries nothing.
     */
    static Seam seam(ServerPlayer owner, Vec3 from, Vec3 to) {
        Gate gate = GATES.get(owner.getUUID());
        if (gate == null || gate.opened < 0 || gate.kind == Kind.GLIMPSE || gate.flat() || gate.entry.level() != owner.serverLevel()
                || gate.exit.level() != owner.serverLevel()) return null;
        Seam best = null;
        double nearest = Double.MAX_VALUE;
        for (Mouth mouth : gate.mouths()) {
            Vec3 hit = VibeGeometry.crossing(from, to, mouth.center(), mouth.direction(), gate.width(), gate.height());
            if (hit == null || hit.distanceToSqr(from) >= nearest) continue;
            Mouth other = gate.next(mouth);
            if (other.level() != owner.serverLevel()) continue;
            Vec3 out = other.center().add(mouth.rotate(hit.subtract(mouth.center()), other));
            best = new Seam(hit, out, mouth.rotate(to.subtract(from).normalize(), other));
            nearest = hit.distanceToSqr(from);
        }
        return best;
    }

    private static void arrival(LivingEntity traveler, Vec3 direction) {
        ServerLevel level = (ServerLevel) traveler.level();
        Vec3 center = traveler.position().add(0, VibeGeometry.PORTAL_HEIGHT, 0);
        SetPiecePayload.send(level, Piece.VIBE_TRANSIT, center, center.add(direction), 1, traveler);
        if (traveler instanceof ServerPlayer player) ScreenTintPayload.send(player, 0x4329B8FF, 12, ScreenTintPayload.Style.VIGNETTE);
        StyleOps.sound(level, center, ModSounds.VIBE_SHUT.get(), .65F, 1.55F);
    }

    /** Through an open door on their own feet: a soft ring for those watching, and nothing over the walker's own eyes. */
    private static void stepped(LivingEntity traveler, Vec3 direction) {
        ServerLevel level = (ServerLevel) traveler.level();
        Vec3 center = traveler.position().add(0, VibeGeometry.PORTAL_HEIGHT, 0);
        var piece = new SetPiecePayload(Piece.VIBE_TRANSIT.ordinal(), center, center.add(direction), .7F, traveler.getId(), traveler.getRandom().nextInt(), 0);
        for (ServerPlayer viewer : level.players())
            if (viewer != traveler && viewer.distanceToSqr(center) < 64 * 64 && !com.jayptucker.heroesevolved.time.TimeVeil.masks(viewer, center)) PacketDistributor.sendToPlayer(viewer, piece);
        StyleOps.sound(level, center, ModSounds.VIBE_SHUT.get(), .3F, 1.7F);
    }

    /**
     * A body fits at the opening's plane: standing on a grounded mouth's feet, or centred on a floating one. This, not
     * the whole rim, is what an opening needs (December 2026: "less obstructed"); the rim may cut into a wall, a low
     * ceiling or a corridor's sides.
     */
    private static boolean passable(LivingEntity body, Mouth mouth) {
        var size = dimensions(body);
        Vec3 at = mouth.airborne() ? mouth.center().subtract(0, size.height() / 2, 0) : mouth.feet();
        return clear(body, mouth.level(), size.makeBoundingBox(at));
    }

    /** The opening's own centre is in open air (no block, fluid or fire), loaded and inside the world border. */
    static boolean openCenter(LivingEntity body, Mouth mouth) {
        Vec3 c = mouth.center();
        return clear(body, mouth.level(), new AABB(c.x - .04, c.y - .04, c.z - .04, c.x + .04, c.y + .04, c.z + .04));
    }

    static net.minecraft.world.entity.EntityDimensions dimensions(LivingEntity entity) {
        return entity.getDimensions(entity instanceof ServerPlayer ? Pose.STANDING : entity.getPose());
    }

    static boolean safeArrival(LivingEntity player, Mouth mouth, Vec3 at) {
        return mouth.airborne() ? clear(player, mouth.level(), dimensions(player).makeBoundingBox(at))
                : safe(player, mouth, at);
    }

    private static boolean safe(LivingEntity player, Mouth mouth, Vec3 at) {
        var box = dimensions(player).makeBoundingBox(at);
        BlockPos floor = BlockPos.containing(at.subtract(0, .05, 0));
        var level = mouth.level();
        if (!clear(player, level, box) || !level.hasChunkAt(floor)) return false;
        var state = level.getBlockState(floor);
        return !state.getCollisionShape(level, floor).isEmpty() && !state.is(BlockTags.FIRE)
                && !state.is(Blocks.MAGMA_BLOCK) && !state.is(Blocks.CACTUS) && !state.is(Blocks.POWDER_SNOW);
    }

    /** Whether they could stand with their feet here: room for them, and a floor that won't burn or swallow them. */
    static boolean standsAt(ServerPlayer player, Vec3 at) {
        return safe(player, Mouth.upright(player.serverLevel(), at, Vec3.directionFromRotation(0, player.getYRot())), at);
    }

    static boolean clear(LivingEntity player, ServerLevel level, AABB box) {
        if (box.minY < level.getMinBuildHeight() || box.maxY >= level.getMaxBuildHeight()
                || !level.getWorldBorder().isWithinBounds(box)) return false;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (!level.hasChunkAt(pos) || !level.getFluidState(pos).isEmpty() || level.getBlockState(pos).is(BlockTags.FIRE)
                    || level.getBlockState(pos).is(Blocks.POWDER_SNOW)) return false;
        }
        return !level.getBlockCollisions(player, box).iterator().hasNext();
    }

    private static boolean clearLine(ServerPlayer player, Vec3 to) {
        return VibeGeometry.clip(player, player.getEyePosition(), to).distanceToSqr(to) < .0001;
    }

    private static void show(Gate gate, Mouth mouth, Piece piece) {
        SetPiecePayload.send(mouth.level(), piece, mouth.center(), mouth.center().add(mouth.direction()), gate.wide, null);
    }

    static boolean fail(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("vibe.heroesevolved." + key), true);
        return false;
    }

    static void dropPress(ServerPlayer player) {
        PRESSES.remove(player.getUUID());
        HURRIED.remove(player.getUUID());
        MARKERS.remove(player.getUUID());
        Passage.forget(player);
    }

    static void clear() {
        PRESSES.clear();
        HURRIED.clear();
        MARKERS.clear();
        for (Gate gate : List.copyOf(GATES.values())) close(gate.owner);
        for (Gate gate : List.copyOf(DOORWAYS)) gate.door.shut();
        BreachVoiceRoutes.clear();
        CROSSING.clear();
        Passage.clear();
        VibeFrequencies.clear();
    }
}
