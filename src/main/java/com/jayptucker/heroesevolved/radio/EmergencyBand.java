package com.jayptucker.heroesevolved.radio;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.network.DistressPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * The emergency band: villages in trouble call for help on {@link #FREQUENCY} FM. A call goes out from a point (a
 * village's bell) as radio static with an SOS tone in it, through Simple Radio to every radio tuned to the band, and its
 * words come up as a subtitle for whoever is listening, with which way and how far the call is.
 * <p>
 * Calls carry a long way, but only to those with a radio ({@link #hasRadio}): within {@link #range()} blocks (768 by
 * default) they hear that a village is calling when it starts, with a line in chat and a far-off bell, are reminded
 * every thirty seconds which way it is, and see a flare burning over it from far off ({@link DistressPayload}, drawn by
 * the client's {@code ClientDistress}). Without a radio a call is never seen, and neither is the line each village event
 * puts in chat as it starts ({@link #withRadio}); how it goes on and ends reaches those with a radio and those near
 * enough to see it ({@link #sawOrHeard}). A radio tuned to the band gets the words
 * every three seconds, anywhere in the same world. Village events keep their village loaded
 * while they last ({@code village/VillageTickets}), so a call from hundreds of blocks away is still in trouble when help
 * arrives.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class EmergencyBand {
    /** The emergency band, in Simple Radio's format (three whole places, two decimal). Tune a radio to 101.10 FM. */
    public static final String FREQUENCY = "101.10";
    /** Subtitles reach radio listeners this often, and everyone else in range a reminder this often. */
    static final int SUBTITLE_EVERY = 60, REMINDER_EVERY = 600, FLARE_EVERY = 100;
    /** Closer than this, a player can see what is happening: no reminders. */
    static final int NEAR = 96;
    public static final int SAMPLE_RATE = 48000, SAMPLES_PER_TICK = SAMPLE_RATE / 20;

    /** What kind of trouble: the flare's colour on the client (by ordinal; append new kinds at the end). Meltdowns, the three storms, the Company's and Sylar's were Volume One's: nothing calls
     *  with them now, and their places are kept. */
    public enum Trouble { OTHER, MELTDOWN, RENEGADE, RAID, WILDFIRE, SUPERCELL, BLIZZARD, METEOR, COMPANY, SYLAR }

    /** One call going out. */
    public static final class Call {
        final UUID id;
        final ServerLevel level;
        final BlockPos at;
        final Trouble trouble;
        Component words;
        final long until;
        final Object transmitter;
        long sample;
        final Random noise;
        float low;
        final Set<UUID> told = new HashSet<>();
        /** Who silenced it ({@link #silence}): no more lines or reminders for them, and no SOS once all who hear it have. */
        final Set<UUID> silenced = new HashSet<>();
        /** The village calling, by name (village/VillageMemory), or null where there is no village. */
        final String place;
        /**
         * How it ended, for its last flare: 0 not known (it just goes out), else {@code VillageMemory.Outcome} ordinal + 1
         * (saved: an all-clear burst; hit: an amber one; fallen: the column goes dark). See {@link #settle}.
         */
        int outcome;
        /** When it went off the air, while its last flare waits for an outcome ({@link #SETTLE_TICKS}). */
        long ended;
        /** When it went out. */
        final long started;
        Call(UUID id, ServerLevel level, BlockPos at, Trouble trouble, Component words, long until, Object transmitter) {
            this.id = id; this.level = level; this.at = at; this.trouble = trouble; this.words = words; this.until = until;
            this.transmitter = transmitter;
            this.noise = new Random(id.getLeastSignificantBits());
            this.place = com.jayptucker.heroesevolved.village.VillageMemory.name(level, at);
            this.started = level.getGameTime();
        }
        public String place() { return place; }
        public UUID id() { return id; }
        public BlockPos at() { return at; }
        public Trouble trouble() { return trouble; }
        public ServerLevel level() { return level; }
        /** How long it has been going out, in ticks. */
        public long age() { return level.getGameTime() - started; }
        /** How it ended (0 not known; else {@code VillageMemory.Outcome} ordinal + 1). */
        public int outcome() { return outcome; }
        /** Changes what the caller is saying (the countdown, say). */
        public void say(Component words) { this.words = words; }
    }

    private static final List<Call> CALLS = new ArrayList<>();
    /** Calls off the air whose last flare waits a moment for how it ended. */
    private static final List<Call> SETTLING = new ArrayList<>();
    /**
     * How long a call's last flare waits, after it goes off the air, for its village to say how it ended: the trouble
     * ends its call and records its outcome in the same tick, but in either order.
     */
    public static final int SETTLE_TICKS = 40;

    private EmergencyBand() {}

    /** How far a call carries without a radio. */
    public static int range() { return HeroesEvolvedConfig.COMMON.distressRange.get(); }

    /** Starts a call from {@code at} saying {@code words}, for {@code ticks} ticks. */
    public static Call call(ServerLevel level, BlockPos at, Component words, int ticks) {
        return call(level, at, Trouble.OTHER, words, ticks);
    }

    public static Call call(ServerLevel level, BlockPos at, Trouble trouble, Component words, int ticks) {
        UUID id = UUID.randomUUID();
        Call call = new Call(id, level, at, trouble, words, level.getGameTime() + ticks, RadioLink.open(level, at, id, FREQUENCY));
        CALLS.add(call);
        subtitles(call);
        announce(call);
        flare(call, true);
        return call;
    }

    /** Ends a call now. Its flare goes out with how it ended, if its village has said ({@link #settle}). */
    public static void end(Call call) {
        if (!CALLS.remove(call)) return;
        RadioLink.close(FREQUENCY, call.id);
        if (call.outcome != 0) { flare(call, false); return; }
        call.ended = call.level.getGameTime();
        SETTLING.add(call);
    }

    /**
     * The trouble at the village round {@code at} is over, and it ended so ({@code VillageMemory.record} calls this): its
     * call's last flare bursts green for all clear, amber if some were lost, or goes dark if the village fell, for
     * everyone who could see it. A call still on the air keeps the outcome until it ends.
     */
    public static void settle(ServerLevel level, BlockPos at, com.jayptucker.heroesevolved.village.VillageMemory.Outcome outcome) {
        for (Call c : CALLS) if (c.level == level && com.jayptucker.heroesevolved.village.Villages.within(level, at, c.at)) { c.outcome = outcome.ordinal() + 1; return; }
        for (Call c : List.copyOf(SETTLING)) {
            if (c.level != level || !com.jayptucker.heroesevolved.village.Villages.within(level, at, c.at)) continue;
            c.outcome = outcome.ordinal() + 1;
            SETTLING.remove(c);
            flare(c, false);
            return;
        }
    }

    public static boolean live(Call call) { return CALLS.contains(call); }

    /**
     * Whether the village round {@code at} is calling for help already, for anything (a siege, a raid, a meteor): one trouble at a time in a village. Every world event asks this before it starts.
     */
    public static boolean troubled(ServerLevel level, BlockPos at) {
        for (Call c : CALLS) if (c.level == level && com.jayptucker.heroesevolved.village.Villages.within(level, at, c.at)) return true;
        return false;
    }

    /** A walkie-talkie tuned to the emergency band, or an empty stack if the radio mod can't make one. */
    public static net.minecraft.world.item.ItemStack radio() { return RadioLink.tuned(FREQUENCY); }

    /** As {@link #radio()}, tuned to a channel of its own (Guynorman's: reborn/Radios). */
    public static net.minecraft.world.item.ItemStack radio(String frequency) { return RadioLink.tuned(frequency); }

    /** Whether {@code stack} is a radio of any kind, and what it is tuned to ("" for nothing). */
    public static boolean isRadio(net.minecraft.world.item.ItemStack stack) { return RadioLink.isRadio(stack); }
    public static boolean isRadioId(String id) { return id.startsWith("simpleradio:") && RadioLink.RADIO_ITEMS.contains(id.substring(12)); }
    public static String frequency(net.minecraft.world.item.ItemStack stack) { return RadioLink.frequency(stack); }

    /** Calls on the air now. */
    public static int calls() { return CALLS.size(); }

    public static List<Call> all() { return List.copyOf(CALLS); }

    /** Is the radio network reachable (so calls are heard as sound on tuned radios, not only as subtitles)? */
    public static boolean onAir() { return RadioLink.available(); }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    static void tick(MinecraftServer server) {
        // Nobody said how it ended: the flare just goes out.
        for (Call c : List.copyOf(SETTLING))
            if (c.level.getServer() != server || c.level.getGameTime() - c.ended >= SETTLE_TICKS) { SETTLING.remove(c); flare(c, false); }
        for (Call c : List.copyOf(CALLS)) {
            long now = c.level.getGameTime();
            if (now >= c.until || c.level.getServer() != server) { end(c); continue; }
            // Simple Radio mixes everything on a frequency at each radio, so a call can't go quiet for one listener
            // alone: it goes off the air once everyone hearing the band has silenced it (Trello #268).
            if (c.transmitter != null) {
                if (audible(c)) RadioLink.push(c.transmitter, audio(c, SAMPLES_PER_TICK));
                else c.sample += SAMPLES_PER_TICK;
            }
            if (now % SUBTITLE_EVERY == 0) subtitles(c);
            if (now % FLARE_EVERY == 0) { flare(c, true); announce(c); }
            if (now % REMINDER_EVERY == 0) remind(c);
        }
    }

    /**
     * The sound of a call: radio static (noise, softened), a slow wash in and out, and an SOS tone at 820 Hz keyed in it
     * (three short, three long, three short, then a pause). A tester found it too loud at an RMS of about 4,600, then
     * still too loud at half that (Trello #268); it is now about a quarter ({@link #STATIC}, {@link #TONE}), each beep
     * fades in and out over {@link #EDGE} seconds instead of clicking on and off, and the SOS is keyed only in bursts
     * ({@link #burst}): three times as the call opens, then once about every minute, with soft static between.
     */
    static short[] audio(Call c, int count) {
        short[] out = new short[count];
        for (int i = 0; i < count; i++, c.sample++) {
            double t = c.sample / (double) SAMPLE_RATE;
            // Static: white noise through a gentle low-pass, swelling and fading as if the signal drifts.
            float white = (float) (c.noise.nextDouble() * 2 - 1);
            c.low += (white - c.low) * 0.35F;
            double drift = 0.55 + 0.45 * Math.sin(t * 0.7) * Math.sin(t * 1.9 + 1);
            double sample = c.low * STATIC * drift;
            // SOS: a dot is 0.12 s; dashes are three dots; gaps of a dot between, three between letters, seven after.
            if (burst(t)) sample += Math.sin(t * Math.PI * 2 * 820) * TONE * key(t);
            out[i] = (short) Mth.clamp((int) (sample * 32767), Short.MIN_VALUE, Short.MAX_VALUE);
        }
        return out;
    }

    /** How loud the static and the tone are, as a share of full scale. */
    static final double STATIC = 0.06, TONE = 0.075;
    /** The SOS is keyed for the first {@link #OPENING} rounds, then one round in every {@link #EVERY} (about a minute). */
    static final int OPENING = 3, EVERY = 14;

    /** Whether the SOS is being keyed at {@code t} seconds into the call (else only static). */
    static boolean burst(double t) {
        long round = (long) Math.floor(t / round());
        return round < OPENING || round % EVERY == 0;
    }

    /** One round of S-O-S and its gap, in seconds. */
    static double round() {
        int total = 0;
        for (int d : SOS) total += d;
        return total * DOT;
    }

    /** Whether {@code c} is still on the air: nobody silenced it, or someone hearing the band now hasn't. */
    static boolean audible(Call c) {
        if (c.silenced.isEmpty()) return true;
        for (UUID id : onTheBand(c.level)) if (!c.silenced.contains(id)) return true;
        return false;
    }

    /**
     * {@code p} silences every call on the air that has reached them (Trello #268, the [Silence] button in the call's
     * chat line, or {@code /radio silence}): no more lines on their hotbar or reminders, and its SOS goes off the air
     * once everyone hearing the band has silenced it. The flare stays over the village. Returns how many.
     */
    public static int silence(ServerPlayer p) {
        int n = 0;
        for (Call c : CALLS) if (c.level == p.level() && (c.told.contains(p.getUUID()) || inRange(c).contains(p)) && c.silenced.add(p.getUUID())) n++;
        p.sendSystemMessage(Component.literal(n == 0 ? "No distress call to silence." : n == 1 ? "Distress call silenced. Its flare still burns over the village."
                : n + " distress calls silenced. Their flares still burn.").withStyle(ChatFormatting.GRAY));
        return n;
    }

    /** Whether {@code p} silenced {@code c} (tests). */
    public static boolean silenced(Call c, ServerPlayer p) { return c.silenced.contains(p.getUUID()); }
    /** How long each beep takes to fade in and out, in seconds. */
    static final double EDGE = 0.006;
    private static final double DOT = 0.12;
    /** The SOS pattern in dots: on/off runs. */
    private static final int[] SOS = {1, 1, 1, 1, 1, 3, 3, 1, 3, 1, 3, 3, 1, 1, 1, 1, 1, 7};

    /** How far the key is down at {@code t}: 1 inside a beep, 0 between, ramped over {@link #EDGE} at each end. */
    static double key(double t) {
        int total = 0;
        for (int d : SOS) total += d;
        double unit = ((t / DOT) % total + total) % total;
        boolean on = true;
        for (int d : SOS) {
            if (unit < d) return on ? Math.min(1, Math.min(unit, d - unit) * DOT / EDGE) : 0;
            unit -= d;
            on = !on;
        }
        return 0;
    }

    static boolean keyed(double t) {
        int total = 0;
        for (int d : SOS) total += d;
        double unit = ((t / DOT) % total + total) % total;
        boolean on = true;
        for (int d : SOS) {
            if (unit < d) return on;
            unit -= d;
            on = !on;
        }
        return false;
    }

    /** Everyone listening on a radio hears the words, with which way and how far the call is. */
    private static void subtitles(Call c) {
        Set<UUID> told = new HashSet<>();
        for (RadioLink.Listening l : RadioLink.listeners(c.level, FREQUENCY)) {
            if (l.holder() instanceof ServerPlayer p) tell(p, c, told);
            else for (Player p : c.level.players())
                if (p instanceof ServerPlayer sp && sp.position().distanceToSqr(l.at()) <= 8 * 8) tell(sp, c, told);
        }
        if (!RadioLink.available())
            for (ServerPlayer sp : c.level.players())
                if (sp.blockPosition().distSqr(c.at) <= (long) NEAR * NEAR) tell(sp, c, told);
    }

    private static void tell(ServerPlayer p, Call c, Set<UUID> told) {
        if (!told.add(p.getUUID()) || c.silenced.contains(p.getUUID())) return;
        p.displayClientMessage(Component.literal("📻 " + FREQUENCY + " FM  " + (c.place == null ? "" : c.place + ": ")).withStyle(ChatFormatting.DARK_AQUA)
                .append(c.words.copy().withStyle(ChatFormatting.WHITE))
                .append(Component.literal("  (" + where(p, c) + " · " + coords(c.at) + ")").withStyle(ChatFormatting.GRAY)), true);
    }

    /**
     * Where something is, as the band says it: "X 1203, Z -884" (Trello #236, December 2026: radio talk gives
     * coordinates, so a call or a rumour can be followed without the flare). Every line on the band that names a place
     * uses this.
     */
    public static String coords(BlockPos at) { return "X " + at.getX() + ", Z " + at.getZ(); }

    /**
     * Extra time for trouble far from anyone (Trello #236: "if they are very far away, players are given a bit more
     * time"): how many ticks a countdown is lengthened when it starts, from the nearest player's distance to {@code at}.
     * Nobody within {@link #GRACE_FROM} blocks of it gets the walk at {@link #GRACE_PACE} blocks a second, at most
     * {@link #GRACE_MOST} ticks; nobody in the call's reach at all means nobody is coming, and nothing is added. Meltdowns,
     * overloads, a renegade's first take and a great meteor's fall ask it.
     */
    public static int grace(ServerLevel level, BlockPos at) {
        double nearest = Double.MAX_VALUE;
        for (ServerPlayer p : level.players())
            if (!p.isSpectator()) nearest = Math.min(nearest, Math.sqrt(p.position().subtract(Vec3.atCenterOf(at)).horizontalDistanceSqr()));
        if (nearest > range()) return 0;
        return (int) Mth.clamp((nearest - GRACE_FROM) / GRACE_PACE * 20, 0, GRACE_MOST);
    }

    /** Within this, a countdown is as it always was; past it, {@link #grace} adds the walk at this pace, up to this. */
    public static final int GRACE_FROM = 128, GRACE_MOST = 4800;
    public static final double GRACE_PACE = 6;

    /** "north-east, 212 blocks" from {@code p} to the call. */
    static String where(ServerPlayer p, Call c) {
        Vec3 to = Vec3.atCenterOf(c.at).subtract(p.position());
        return bearing(to) + ", " + Math.round(to.horizontalDistance()) + " blocks";
    }

    /** Whether someone at {@code at} is within this call's reach without a radio. */
    public static boolean reaches(Call c, Vec3 at) {
        double range = range(), dx = at.x - (c.at.getX() + .5), dz = at.z - (c.at.getZ() + .5);
        return dx * dx + dz * dz <= range * range;
    }

    /** Players in this call's reach who have a radio: the only ones a call is shown to (Trello, November 2026). */
    static List<ServerPlayer> inRange(Call c) {
        Set<UUID> band = onTheBand(c.level);
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : c.level.players())
            if (!p.isSpectator() && reaches(c, p.position()) && hasRadio(p, band)) out.add(p);
        return out;
    }

    /**
     * Whether {@code p} has a radio: one carried anywhere on them, tuned or not, or one tuned to the band that they hold
     * or stand within 8 blocks of. {@code band} is {@link #onTheBand}, asked once per call.
     */
    public static boolean hasRadio(ServerPlayer p, Set<UUID> band) {
        return band.contains(p.getUUID()) || RadioLink.carriesRadio(p);
    }
    public static boolean hasRadio(ServerPlayer p) { return hasRadio(p, onTheBand(p.serverLevel())); }

    /**
     * Closer than this to a village's trouble, a player sees it for themself: how it goes on and how it ends reach them in
     * chat with or without a radio ({@link #sawOrHeard}).
     */
    public static final int SIGHT = 48;

    /**
     * Of {@code players} (those near a village's trouble), the ones told in chat that it has begun: only those with a
     * radio. Without one, a village's trouble is never news in chat, however near they are (Trello, December 2026: the
     * line each event put in chat as it started still reached everyone within a hundred blocks or more).
     */
    public static List<ServerPlayer> withRadio(Collection<ServerPlayer> players) {
        List<ServerPlayer> out = new ArrayList<>();
        Set<UUID> band = null;
        for (ServerPlayer p : players) {
            if (band == null) band = onTheBand(p.serverLevel());
            if (hasRadio(p, band)) out.add(p);
        }
        return out;
    }

    /**
     * Of {@code players}, the ones told in chat (or over the hotbar) how a village's trouble goes on and ends: those with a
     * radio, and those within {@link #SIGHT} blocks of any of {@code at} (where it is happening), who can see it.
     */
    public static List<ServerPlayer> sawOrHeard(Collection<ServerPlayer> players, Vec3... at) {
        List<ServerPlayer> out = new ArrayList<>();
        Set<UUID> band = null;
        for (ServerPlayer p : players) {
            boolean saw = false;
            for (Vec3 a : at) saw |= p.position().distanceToSqr(a) <= (double) SIGHT * SIGHT;
            if (!saw && band == null) band = onTheBand(p.serverLevel());
            if (saw || hasRadio(p, band)) out.add(p);
        }
        return out;
    }

    /** Players listening on the band: holding a radio tuned to it, or within 8 blocks of a radio block tuned to it. */
    static Set<UUID> onTheBand(ServerLevel level) {
        Set<UUID> out = new HashSet<>();
        for (RadioLink.Listening l : RadioLink.listeners(level, FREQUENCY)) {
            if (l.holder() instanceof ServerPlayer p) out.add(p.getUUID());
            else for (Player p : level.players())
                if (p.position().distanceToSqr(l.at()) <= 8 * 8) out.add(p.getUUID());
        }
        return out;
    }

    /**
     * Everyone in reach with a radio who hasn't heard this call yet hears it start: a line in chat with which way and how
     * far, and a bell tolling faintly from that direction. Players who ride into reach, or pick up a radio, later hear it
     * then.
     */
    private static void announce(Call c) {
        for (ServerPlayer p : inRange(c)) {
            if (!c.told.add(p.getUUID())) continue;
            // The cry itself in the dialogue box, a voice over the radio (no character speaks in chat); where to go, in chat.
            com.jayptucker.heroesevolved.story.dialogue.Speech.voice(p, Component.literal("\uD83D\uDCFB " + (c.place == null ? "Distress call" : c.place)).withStyle(ChatFormatting.RED),
                    96, c.words.copy(), true);
            p.sendSystemMessage(Component.literal("📻 Distress call" + (c.place == null ? "" : " from " + c.place) + ".").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                    .append(Component.literal("  Send help to " + coords(c.at) + ".").withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal("  (" + where(p, c) + "). Follow the flare, or tune a radio to " + FREQUENCY + " FM.")
                            .withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("  [Silence]").withStyle(style -> style.withColor(ChatFormatting.AQUA)
                            .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/radio silence"))
                            .withHoverEvent(new net.minecraft.network.chat.HoverEvent(net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT,
                                    Component.literal("Stop this call's SOS and reminders. Its flare stays."))))));
            Vec3 toward = Vec3.atCenterOf(c.at).subtract(p.position());
            Vec3 at = toward.lengthSqr() > 1 ? p.position().add(toward.normalize().scale(12)) : p.position();
            p.connection.send(new ClientboundSoundPacket(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.BELL_BLOCK), SoundSource.AMBIENT, at.x, at.y, at.z, .7F, .8F, p.getRandom().nextLong()));
        }
    }

    /** Every thirty seconds, those in reach with a radio that isn't tuned to the band are reminded which way it is. */
    private static void remind(Call c) {
        Set<UUID> radios = new HashSet<>();
        for (RadioLink.Listening l : RadioLink.listeners(c.level, FREQUENCY)) if (l.holder() != null) radios.add(l.holder().getUUID());
        for (ServerPlayer p : inRange(c))
            if (!radios.contains(p.getUUID()) && !c.silenced.contains(p.getUUID()) && p.blockPosition().distSqr(c.at) > (long) NEAR * NEAR)
                p.displayClientMessage(Component.literal("Distress call: ").withStyle(ChatFormatting.RED)
                        .append(Component.literal(where(p, c) + " · " + coords(c.at)).withStyle(ChatFormatting.WHITE)), true);
    }

    /** The flare over the call, for everyone in reach with a radio (and its end for everyone in the world). */
    private static void flare(Call c, boolean live) {
        Vec3 at = Vec3.atBottomCenterOf(c.at);
        if (live) {
            DistressPayload payload = new DistressPayload(c.id, at, c.trouble.ordinal(), true, 0);
            for (ServerPlayer p : inRange(c)) PacketDistributor.sendToPlayer(p, payload);
            return;
        }
        // Its last flare: how it ended, for those who could see it; everyone else just forgets it.
        List<ServerPlayer> saw = c.outcome == 0 ? List.of() : inRange(c);
        for (ServerPlayer p : c.level.players())
            PacketDistributor.sendToPlayer(p, new DistressPayload(c.id, at, c.trouble.ordinal(), false, saw.contains(p) ? c.outcome : 0));
    }

    /** A compass point for a direction on the ground. */
    static String bearing(Vec3 to) {
        double angle = Math.toDegrees(Math.atan2(to.x, -to.z));
        String[] points = {"north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"};
        return points[(int) Math.floorMod(Math.round(angle / 45), 8)];
    }

    /** Players who would hear this call on a radio right now (for tests and the HUD). */
    public static List<ServerPlayer> hearing(Call c) {
        Set<UUID> told = new HashSet<>();
        List<ServerPlayer> out = new ArrayList<>();
        for (RadioLink.Listening l : RadioLink.listeners(c.level, FREQUENCY)) {
            if (l.holder() instanceof ServerPlayer p && told.add(p.getUUID())) out.add(p);
        }
        return out;
    }

    /** Whether {@code p} has been told this call started (tests). */
    public static boolean told(Call c, ServerPlayer p) { return c.told.contains(p.getUUID()); }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) {
        for (Call c : List.copyOf(CALLS)) end(c);
        SETTLING.clear();
    }
}
