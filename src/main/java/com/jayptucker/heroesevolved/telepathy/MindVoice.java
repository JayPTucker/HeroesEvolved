package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cryo.IcedVoice;
import com.jayptucker.heroesevolved.vibe.BreachVoiceRoutes;
import com.jayptucker.heroesevolved.time.TemporalVoice;
import com.jayptucker.heroesevolved.time.TemporalVoiceState;
import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.EntitySoundPacketEvent;
import de.maxhenkel.voicechat.api.events.LocationalSoundPacketEvent;
import de.maxhenkel.voicechat.api.events.StaticSoundPacketEvent;
import de.maxhenkel.voicechat.api.events.SoundPacketEvent;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.PlayerDisconnectedEvent;
import de.maxhenkel.voicechat.api.events.VoiceDistanceEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import de.maxhenkel.voicechat.api.opus.OpusEncoder;
import de.maxhenkel.voicechat.api.opus.OpusEncoderMode;
import de.maxhenkel.voicechat.api.packets.MicrophonePacket;
import de.maxhenkel.voicechat.api.packets.SoundPacket;
import de.maxhenkel.voicechat.api.packets.EntitySoundPacket;
import de.maxhenkel.voicechat.api.packets.LocationalSoundPacket;
import de.maxhenkel.voicechat.api.packets.StaticSoundPacket;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.Arrays;

/**
 * The one place that speaks to Simple Voice Chat (henkelmax), found by its {@code @ForgeVoicechatPlugin} scan. For every
 * microphone packet it looks up the telepathic routes the server worked out ({@link MindVoiceRoutes}) and sends the voice
 * on inside the listener's head or from a point in the speaker's direction. Public proximity speech can also pass
 * through open Vibe breaches. Each kind of relay uses its own channel and volume category.
 *
 * <p>A voice heard inside the head is decoded, run through {@link PsychicVoice} and encoded again (one codec pair per
 * speaker, so the stream stays continuous), so it sounds like a thought rather than a voice in the room. A telepath
 * speaking with their inner voice has their ordinary broadcast cancelled: only the minds they reach hear them.
 *
 * <p>A player frozen solid speaks from inside the ice: their microphone frame is muffled ({@link IcedVoice}) before
 * proximity, groups, radios or Far Hearing read it, while a voice heard inside the head keeps the clear frame.
 *
 * <p>This runs on the voice chat's thread and reads only the routes' snapshot. Every call is guarded: if the voice chat
 * changes and something here breaks, it logs once and telepathic voices stop, and nothing else does.
 */
@ForgeVoicechatPlugin
public final class MindVoice implements VoicechatPlugin {
    static final String CATEGORY = "telepathy";
    private static final String BREACH_CATEGORY = "breach", HOLOGRAM_CATEGORY = "vibe_hologram", VISION_CATEGORY = "vibe_vision";
    private static volatile boolean broken;
    private static volatile boolean breachBroken;
    private static final Map<UUID, UUID> FAR_CHANNELS = new ConcurrentHashMap<>(), HEAD_CHANNELS = new ConcurrentHashMap<>();
    private static final Map<UUID, UUID> BREACH_CHANNELS = new ConcurrentHashMap<>(), HOLOGRAM_CHANNELS = new ConcurrentHashMap<>();
    private static final Map<UUID, UUID> PUPPET_CHANNELS = new ConcurrentHashMap<>();
    private static volatile boolean puppetBroken;
    private static volatile boolean hologramBroken;
    /** A viber's voice from their body, home voices carried to them, and voices heard in the vision, each per speaker. */
    private static final Map<UUID, UUID> VISION_CHANNELS = new ConcurrentHashMap<>(), SEEN_CHANNELS = new ConcurrentHashMap<>();
    private static volatile boolean visionBroken;
    private static volatile VoicechatServerApi visionApi;
    private record Pair(UUID speaker, UUID listener) {}
    /** One codec pair and one {@code VisionVoice} for each voice a viber hears in a vision, and when it was last used. */
    private static final Map<Pair, Seen> SEEN = new ConcurrentHashMap<>();
    private static final class Seen {
        final OpusDecoder decoder;
        final OpusEncoder encoder;
        final com.jayptucker.heroesevolved.vibe.VisionVoice voice = new com.jayptucker.heroesevolved.vibe.VisionVoice();
        volatile long used;

        Seen(VoicechatServerApi api) {
            decoder = api.createDecoder();
            encoder = api.createEncoder(OpusEncoderMode.VOIP);
        }

        synchronized void close() {
            if (!decoder.isClosed()) decoder.close();
            if (!encoder.isClosed()) encoder.close();
        }
    }
    /** Each speaker's codecs and distortion, kept while they speak into minds. */
    private static final Map<UUID, Head> HEADS = new ConcurrentHashMap<>();
    private static final TemporalAudio TEMPORAL = new TemporalAudio();
    private static final IceAudio ICE = new IceAudio();
    private static final BorrowedAudio BORROWED = new BorrowedAudio();

    private record Head(OpusDecoder decoder, OpusEncoder encoder, PsychicVoice voice) {
        void close() {
            if (!decoder.isClosed()) decoder.close();
            if (!encoder.isClosed()) encoder.close();
        }
    }

    public MindVoice() {}

    @Override public String getPluginId() { return HeroesEvolved.MOD_ID; }

    @Override public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, this::started);
        registration.registerEvent(VoicechatServerStoppedEvent.class, event -> {
            BORROWED.stop();
            TEMPORAL.stop();
            ICE.stop();
            TemporalVoiceState.clear();
            MindVoiceRoutes.clear();
            BreachVoiceRoutes.clear();
            BREACH_CHANNELS.clear();
            visionApi = null;
            SEEN.values().forEach(Seen::close);
            SEEN.clear();
            HEADS.values().forEach(Head::close);
            HEADS.clear();
        });
        registration.registerEvent(PlayerDisconnectedEvent.class, event -> {
            BORROWED.forget(event.getPlayerUuid());
            TEMPORAL.forget(event.getPlayerUuid());
            ICE.forget(event.getPlayerUuid());
            Head head = HEADS.remove(event.getPlayerUuid());
            if (head != null) synchronized (head) { head.close(); }
            BREACH_CHANNELS.remove(event.getPlayerUuid());
            HOLOGRAM_CHANNELS.remove(event.getPlayerUuid());
            PUPPET_CHANNELS.remove(event.getPlayerUuid());
            VISION_CHANNELS.remove(event.getPlayerUuid());
            SEEN_CHANNELS.remove(event.getPlayerUuid());
            UUID gone = event.getPlayerUuid();
            SEEN.entrySet().removeIf(entry -> {
                boolean drop = entry.getKey().speaker().equals(gone) || entry.getKey().listener().equals(gone);
                if (drop) entry.getValue().close();
                return drop;
            });
        });
        // Last of all, and never cancelling: the last minute of a consenting player's own clear words, in memory only,
        // for Sylar to speak with while he wears their face (story/sylar/SylarMimicry). After every gate (stopped time,
        // ice, telepathy, Simple Radio at 0), so only what was really said aloud is kept, and the gates keep their order.
        registration.registerEvent(MicrophonePacketEvent.class, BORROWED::record, -1000);
        // Ahead of Simple Radio (priority 0): a frozen mouth must never enter a transmitter's buffer. Nor anyone in the
        // Last Day's cutscene: nobody talks over the film, the dark or the title.
        registration.registerEvent(MicrophonePacketEvent.class, event -> {
            var sender = event.getSenderConnection();
            if (sender == null || sender.getPlayer() == null) return;
            java.util.UUID id = sender.getPlayer().getUuid();
            if (TemporalVoiceState.frozen(id) || com.jayptucker.heroesevolved.story.prologue.PrologueService.silenced(id) || com.jayptucker.heroesevolved.invisibility.Sore.muffled(id)) event.cancel();
        }, 1000);
        // Overgrowth's plants like being talked to: only that somebody is speaking, never a word of it (overgrowth/Finds).
        registration.registerEvent(MicrophonePacketEvent.class, event -> {
            var sender = event.getSenderConnection();
            if (sender != null && sender.getPlayer() != null && event.getPacket().getOpusEncodedData().length > 0) com.jayptucker.heroesevolved.overgrowth.Finds.heard(sender.getPlayer().getUuid());
        }, 950);
        // Still ahead of Simple Radio, proximity and groups, so every way a frozen mouth is heard carries the ice.
        registration.registerEvent(MicrophonePacketEvent.class, ICE::microphone, 900);
        // Voice chat stops calling listeners once one cancels, so a puppeteer's voice is thrown into the body they hold
        // only after the links have carried it (and not at all when they speak in thought, which cancels first).
        registration.registerEvent(MicrophonePacketEvent.class, this::microphone);
        registration.registerEvent(MicrophonePacketEvent.class, this::puppet);
        registration.registerEvent(MicrophonePacketEvent.class, this::hologram);
        registration.registerEvent(MicrophonePacketEvent.class, this::vision);
        // These are separate concrete events in SVC, not a polymorphic SoundPacketEvent subscription.
        // Before the time gate, which records what was really delivered: a voice a viber hears in a vision is swapped
        // for the same words as a vision hears them.
        registration.registerEvent(EntitySoundPacketEvent.class, this::seen, -500);
        registration.registerEvent(EntitySoundPacketEvent.class, TEMPORAL::outgoing, -1000);
        registration.registerEvent(LocationalSoundPacketEvent.class, TEMPORAL::outgoing, -1000);
        registration.registerEvent(StaticSoundPacketEvent.class, TEMPORAL::outgoing, -1000);
        registration.registerEvent(VoiceDistanceEvent.class, this::breach, -100);
    }

    private static void fail(String what, Throwable t) {
        if (!broken) HeroesEvolved.LOGGER.warn("Simple Voice Chat link failed ({}); telepaths will no longer hear voices", what, t);
        broken = true;
    }

    private void started(VoicechatServerStartedEvent event) {
        broken = breachBroken = puppetBroken = false;
        ICE.failed = false;
        TEMPORAL.start(event.getVoicechat());
        BORROWED.start(event.getVoicechat());
        try {
            VoicechatServerApi api = event.getVoicechat();
            MindVoiceRoutes.voiceDistance(api.getVoiceChatDistance());
            api.registerVolumeCategory(api.volumeCategoryBuilder().setId(CATEGORY).setName("Telepathy")
                    .setDescription("Voices you hear in your head (Far Hearing, Hive Link, Mind Network) and puppeteers speaking through a body")
                    .setIcon(icon()).build());
        } catch (Throwable t) {
            fail("start", t);
        }
        try {
            VoicechatServerApi api = event.getVoicechat();
            api.registerVolumeCategory(api.volumeCategoryBuilder().setId(BREACH_CATEGORY).setName("Vibe Breach")
                    .setDescription("Proximity voices through an open breach").build());
        } catch (Throwable t) {
            failBreach(t);
        }
        try {
            VoicechatServerApi api = event.getVoicechat();
            visionBroken = false;
            visionApi = api;
            api.registerVolumeCategory(api.volumeCategoryBuilder().setId(VISION_CATEGORY).setName("Vibe Vision")
                    .setDescription("A viber's voice from their body during a vision, and the voices they hear in it").build());
        } catch (Throwable t) {
            failVision(t);
        }
        try {
            VoicechatServerApi api = event.getVoicechat();
            hologramBroken = false;
            api.registerVolumeCategory(api.volumeCategoryBuilder().setId(HOLOGRAM_CATEGORY).setName("Vibe Hologram")
                    .setDescription("A viber who appears to you in a vision").build());
        } catch (Throwable t) {
            failHologram(t);
        }
    }

    /**
     * A viber projecting a hologram during a vision is a spectator, whom Simple Voice Chat doesn't let ordinary players
     * hear; their voice is carried to the players near the hologram, as if from it ({@code vibe/VibeVisions#voices}).
     * Closed groups stay private, and whispers carry half as far.
     */
    private void hologram(MicrophonePacketEvent event) {
        if (hologramBroken || event.isCancelled()) return;
        try {
            VoicechatConnection sender = event.getSenderConnection();
            if (sender == null || sender.getPlayer() == null) return;
            UUID speaker = sender.getPlayer().getUuid();
            var routes = com.jayptucker.heroesevolved.vibe.VibeVisions.voices(speaker);
            if (routes.isEmpty()) return;
            Group group = sender.getGroup();
            if (group != null && group.getType() != Group.Type.OPEN) return;
            VoicechatServerApi voice = event.getVoicechat();
            MicrophonePacket packet = event.getPacket();
            for (var route : routes) {
                if (TemporalVoiceState.blocks(speaker, route.listener())) continue;
                VoicechatConnection to = voice.getConnectionOf(route.listener());
                if (to == null || !to.isConnected() || to.isDisabled()) continue;
                Group theirs = to.getGroup();
                if (theirs != null && (theirs.getType() == Group.Type.ISOLATED || group != null && theirs.getId().equals(group.getId()))) continue;
                var at = route.position();
                voice.sendLocationalSoundPacketTo(to, packet.locationalSoundPacketBuilder()
                        .channelId(channel(HOLOGRAM_CHANNELS, speaker, HOLOGRAM_CATEGORY))
                        .position(voice.createPosition(at.x, at.y, at.z))
                        .distance((float) (packet.isWhispering() ? route.range() / 2 : route.range()))
                        .category(HOLOGRAM_CATEGORY).build());
            }
        } catch (Throwable t) {
            failHologram(t);
        }
    }

    /**
     * A telepath holding a body with Puppet speaks from its mouth ({@link PuppetVoice}): everyone near the body hears
     * the voice there, and nobody hears it from the telepath's own entranced body, so the ordinary broadcast is
     * cancelled. Links have already carried it inside linked heads ({@link #microphone} runs first, because voice chat
     * calls nobody after a cancel); a voice spoken in thought was cancelled there and isn't thrown. A voice in a closed
     * group stays in its group and isn't thrown. Whispers carry half as far.
     */
    private void puppet(MicrophonePacketEvent event) {
        if (puppetBroken || event.isCancelled()) return;
        try {
            VoicechatConnection sender = event.getSenderConnection();
            if (sender == null || sender.getPlayer() == null) return;
            UUID speaker = sender.getPlayer().getUuid();
            PuppetVoice.Thrown thrown = PuppetVoice.of(speaker);
            if (thrown == null) return;
            Group group = sender.getGroup();
            if (group != null && group.getType() != Group.Type.OPEN) return;
            event.cancel();
            VoicechatServerApi voice = event.getVoicechat();
            MicrophonePacket packet = event.getPacket();
            float range = (float) (packet.isWhispering() ? thrown.range() / 2 : thrown.range());
            for (UUID listener : thrown.listeners()) {
                if (TemporalVoiceState.blocks(speaker, listener)) continue;
                VoicechatConnection to = voice.getConnectionOf(listener);
                if (to == null || !to.isConnected() || to.isDisabled()) continue;
                Group theirs = to.getGroup();
                if (theirs != null && theirs.getType() == Group.Type.ISOLATED) continue;
                voice.sendLocationalSoundPacketTo(to, packet.locationalSoundPacketBuilder()
                        .channelId(channel(PUPPET_CHANNELS, speaker, "puppet"))
                        .position(voice.createPosition(thrown.mouth().x, thrown.mouth().y, thrown.mouth().z))
                        .distance(range).category(CATEGORY).build());
            }
        } catch (Throwable t) {
            if (!puppetBroken) HeroesEvolved.LOGGER.warn("Simple Voice Chat is unable to carry a puppeteer's voice", t);
            puppetBroken = true;
        }
    }

    /**
     * A viber in a vision is in two places ({@code vibe/VibeVisions#carried}): they speak from their body, to the
     * players by it, and those players' voices are carried to them, placed round them as round the double. Closed
     * groups stay private, nobody already in the same group hears it twice, and whispers carry half as far.
     */
    private void vision(MicrophonePacketEvent event) {
        if (visionBroken || event.isCancelled()) return;
        try {
            VoicechatConnection sender = event.getSenderConnection();
            if (sender == null || sender.getPlayer() == null) return;
            UUID speaker = sender.getPlayer().getUuid();
            if (MindVoiceRoutes.inner(speaker)) return;
            var routes = com.jayptucker.heroesevolved.vibe.VibeVisions.carried(speaker);
            if (routes.isEmpty()) return;
            Group group = sender.getGroup();
            if (group != null && group.getType() != Group.Type.OPEN) return;
            VoicechatServerApi voice = event.getVoicechat();
            MicrophonePacket packet = event.getPacket();
            for (var route : routes) {
                if (TemporalVoiceState.blocks(speaker, route.listener())) continue;
                VoicechatConnection to = voice.getConnectionOf(route.listener());
                if (to == null || !to.isConnected() || to.isDisabled()) continue;
                Group theirs = to.getGroup();
                if (theirs != null && (theirs.getType() == Group.Type.ISOLATED || group != null && theirs.getId().equals(group.getId()))) continue;
                var at = route.position();
                voice.sendLocationalSoundPacketTo(to, packet.locationalSoundPacketBuilder()
                        .channelId(channel(VISION_CHANNELS, speaker, VISION_CATEGORY))
                        .position(voice.createPosition(at.x, at.y, at.z))
                        .distance((float) (packet.isWhispering() ? route.range() / 2 : route.range()))
                        .category(VISION_CATEGORY).build());
            }
        } catch (Throwable t) {
            failVision(t);
        }
    }

    /**
     * A voice the voice chat delivers to a viber in a vision, from someone who isn't by their body: someone they are
     * watching. The same words, from the same mouth, but as a vision hears them ({@code vibe/VisionVoice}): the
     * delivery is swapped for one run through the effect. If the codecs fail, it goes through as it was.
     */
    private void seen(EntitySoundPacketEvent event) {
        if (visionBroken || event.isCancelled()) return;
        try {
            EntitySoundPacket packet = event.getPacket();
            if (VISION_CATEGORY.equals(packet.getCategory()) || !SoundPacketEvent.SOURCE_PROXIMITY.equals(event.getSource())) return;
            VoicechatConnection receiver = event.getReceiverConnection();
            if (receiver == null || receiver.getPlayer() == null) return;
            UUID listener = receiver.getPlayer().getUuid(), speaker = packet.getSender();
            // A viber out of their body walks where they watch (Trello #278), but speaks only from their body: their
            // own voice is never delivered there (a spectator's never was).
            if (speaker != null && !speaker.equals(listener) && com.jayptucker.heroesevolved.vibe.VibeVisions.away(speaker)) {
                event.cancel();
                return;
            }
            var clear = com.jayptucker.heroesevolved.vibe.VibeVisions.heardClearly(listener);
            if (clear == null || speaker == null || speaker.equals(listener) || clear.contains(speaker)) return;
            VoicechatServerApi voice = visionApi;
            byte[] opus = packet.getOpusEncodedData();
            if (voice == null || opus == null || opus.length == 0) return;
            byte[] heard = dream(voice, speaker, listener, opus);
            if (heard == null) return;
            event.cancel();
            voice.sendEntitySoundPacketTo(receiver, packet.entitySoundPacketBuilder().opusEncodedData(heard)
                    .channelId(channel(SEEN_CHANNELS, speaker, "vibe_seen")).category(VISION_CATEGORY).build());
        } catch (Throwable t) {
            failVision(t);
        }
    }

    /** The frame as a vision hears it, with this speaker and listener's own codecs; null if they can't be made. */
    private static byte[] dream(VoicechatServerApi voice, UUID speaker, UUID listener, byte[] opus) {
        long now = System.nanoTime();
        if (SEEN.size() > 8) {
            SEEN.entrySet().removeIf(entry -> {
                boolean stale = now - entry.getValue().used > 30_000_000_000L;
                if (stale) entry.getValue().close();
                return stale;
            });
        }
        Seen seen = SEEN.computeIfAbsent(new Pair(speaker, listener), pair -> new Seen(voice));
        synchronized (seen) {
            seen.used = now;
            if (seen.decoder.isClosed() || seen.encoder.isClosed()) return null;
            short[] pcm = seen.decoder.decode(opus);
            if (pcm == null || pcm.length == 0) return null;
            seen.voice.process(pcm, now);
            byte[] out = seen.encoder.encode(pcm);
            return out == null || out.length == 0 ? null : out;
        }
    }

    private static void failVision(Throwable failure) {
        if (!visionBroken) HeroesEvolved.LOGGER.warn("Simple Voice Chat is unable to carry voices across a Vibe vision", failure);
        visionBroken = true;
    }

    private static void failHologram(Throwable failure) {
        if (!hologramBroken) HeroesEvolved.LOGGER.warn("Simple Voice Chat is unable to carry a Vibe hologram's voice", failure);
        hologramBroken = true;
    }

    private void breach(VoiceDistanceEvent event) {
        if (breachBroken || event.isCancelled()) return;
        try {
            VoicechatConnection sender = event.getSenderConnection();
            if (sender == null || sender.getPlayer() == null || sender.isDisabled()) return;
            Group group = sender.getGroup();
            if (group != null && group.getType() != Group.Type.OPEN) return;
            UUID speaker = sender.getPlayer().getUuid();
            if (MindVoiceRoutes.inner(speaker)) return;
            List<BreachVoiceRoutes.Route> routes = BreachVoiceRoutes.routes(speaker);
            if (routes.isEmpty()) return;
            var packet = event.getPacket();
            var voice = event.getVoicechat();
            float range = event.getDistance();
            for (BreachVoiceRoutes.Route route : routes) {
                if (TemporalVoiceState.blocks(speaker, route.listener())) continue;
                if (!route.audible(range)) continue;
                VoicechatConnection to = voice.getConnectionOf(route.listener());
                if (to == null || !to.isConnected() || to.isDisabled()) continue;
                Group theirs = to.getGroup();
                if (theirs != null && (theirs.getType() == Group.Type.ISOLATED
                        || group != null && theirs.getId().equals(group.getId()))) continue;
                if (!broken && MindVoiceRoutes.routes(speaker).stream().anyMatch(mind -> mind.listener().equals(route.listener())
                        && (!packet.isWhispering() || mind.kind() != MindVoiceRoutes.Kind.FAR
                        || mind.range() <= TelepathyGeometry.WHISPER_RANGE))) continue;
                var at = route.position();
                voice.sendLocationalSoundPacketTo(to, packet.locationalSoundPacketBuilder()
                        .channelId(channel(BREACH_CHANNELS, speaker, BREACH_CATEGORY))
                        .position(voice.createPosition(at.x, at.y, at.z)).distance(range).category(BREACH_CATEGORY).build());
            }
        } catch (Throwable t) {
            failBreach(t);
        }
    }

    private static void failBreach(Throwable failure) {
        if (!breachBroken) HeroesEvolved.LOGGER.warn("Simple Voice Chat is unable to relay voices through breaches", failure);
        breachBroken = true;
    }

    private void microphone(MicrophonePacketEvent event) {
        if (broken) return;
        try {
            VoicechatConnection sender = event.getSenderConnection();
            if (sender == null || sender.getPlayer() == null) return;
            UUID speaker = sender.getPlayer().getUuid();
            MindVoiceRoutes.spoke(speaker);
            // The inner voice: nobody hears it the ordinary way, in the room or in a group.
            boolean inner = MindVoiceRoutes.inner(speaker);
            if (inner) event.cancel();
            List<MindVoiceRoutes.Route> routes = MindVoiceRoutes.routes(speaker);
            if (routes.isEmpty()) return;
            VoicechatServerApi voice = event.getVoicechat();
            MicrophonePacket packet = event.getPacket();
            Group group = sender.getGroup();
            // A voice in a closed group is private: telepathy doesn't carry it unless the server says so. The inner voice
            // is the speaker's own choice to send, so it isn't held back.
            boolean closed = !inner && group != null && group.getType() != Group.Type.OPEN && !MindVoiceRoutes.hearsGroups();
            byte[] thought = null;
            for (MindVoiceRoutes.Route route : routes) {
                if (TemporalVoiceState.blocks(speaker, route.listener())) continue;
                VoicechatConnection to = voice.getConnectionOf(route.listener());
                if (to == null || !to.isConnected() || to.isDisabled()) continue;
                Group theirs = to.getGroup();
                if (!inner && group != null && theirs != null && theirs.getId().equals(group.getId())) continue;
                if (closed) continue;
                if (packet.isWhispering() && route.kind() == MindVoiceRoutes.Kind.FAR && route.range() > TelepathyGeometry.WHISPER_RANGE) continue;
                if (route.inHead()) {
                    // A thought isn't muffled by the ice round the mouth: in-head routes take the clear frame.
                    if (thought == null) thought = distort(voice, speaker, ICE.clear(speaker, packet.getOpusEncodedData()));
                    voice.sendStaticSoundPacketTo(to, packet.staticSoundPacketBuilder().opusEncodedData(thought)
                            .channelId(channel(HEAD_CHANNELS, speaker, "head")).category(CATEGORY).build());
                } else {
                    voice.sendLocationalSoundPacketTo(to, packet.locationalSoundPacketBuilder()
                            .channelId(channel(FAR_CHANNELS, speaker, "far"))
                            .position(voice.createPosition(route.x(), route.y(), route.z()))
                            .distance(route.distance()).category(CATEGORY).build());
                }
                MindVoiceRoutes.heard(route.listener(), speaker);
            }
        } catch (Throwable t) {
            fail("relay", t);
        }
    }

    /**
     * The speaker's frame as a voice inside your head: decoded, distorted and encoded again with the speaker's own codecs.
     * If the codecs can't be made, the voice goes through undistorted rather than not at all.
     */
    private static byte[] distort(VoicechatServerApi voice, UUID speaker, byte[] opus) {
        if (opus == null || opus.length == 0) return opus;
        Head head = HEADS.computeIfAbsent(speaker, s -> new Head(voice.createDecoder(), voice.createEncoder(OpusEncoderMode.VOIP), new PsychicVoice()));
        synchronized (head) {
            if (head.decoder.isClosed() || head.encoder.isClosed()) return opus;
            short[] pcm = head.decoder.decode(opus);
            if (pcm == null || pcm.length == 0) return opus;
            head.voice.process(pcm, System.nanoTime());
            byte[] out = head.encoder.encode(pcm);
            return out == null || out.length == 0 ? opus : out;
        }
    }

    /** A channel of its own for each speaker and way of hearing, so a relayed voice never shares a stream. */
    private static UUID channel(Map<UUID, UUID> channels, UUID speaker, String kind) {
        return channels.computeIfAbsent(speaker, s -> UUID.nameUUIDFromBytes(
                ("heroesevolved:telepathy:" + kind + ":" + s).getBytes(StandardCharsets.UTF_8)));
    }

    /** Drops what was kept of one player's voice, or of everyone's ({@code null}). Any thread. */
    public static void forgetBorrowed(UUID player) { BORROWED.forget(player); }

    /**
     * Plays the latest phrase {@code speaker} said to {@code listener} alone, from a point in {@code level} (a Minecraft
     * {@code ServerLevel}), with the metallic ring that gives it away. False if nothing usable is kept or the voice chat
     * isn't there; the caller then says it in chat only. Server thread.
     */
    public static boolean speakBorrowed(UUID speaker, UUID listener, Object level, double x, double y, double z) {
        return BORROWED.speak(speaker, listener, level, x, y, z);
    }

    /**
     * The latest phrase {@code speaker} said, decoded to 48 kHz mono with its metallic ring, for a radio to carry
     * ({@code radio/RadioVoice}); null if nothing usable is kept or the voice chat isn't there. Server thread.
     */
    public static short[] borrowedClip(UUID speaker) { return BORROWED.clip(speaker); }

    /**
     * Sylar's borrowed voices ({@code story/sylar/SylarMimicry}, which decides whose voice may be kept). The frames are
     * the speaker's own encoded words, held for a minute in memory and never written anywhere; a clip is decoded,
     * given its ring, and played once on a channel only its one listener hears. Guarded like the rest: a failure logs
     * once, drops everything kept, and he speaks in chat only.
     */
    private static final class BorrowedAudio {
        private static final String CATEGORY = "sylar_voice";
        private record Frame(long at, byte[] opus) {}
        private final Map<UUID, java.util.ArrayDeque<Frame>> kept = new ConcurrentHashMap<>();
        private volatile VoicechatServerApi api;
        private volatile boolean failed;

        void start(VoicechatServerApi voice) {
            kept.clear();
            api = voice;
            failed = false;
            try {
                voice.registerVolumeCategory(voice.volumeCategoryBuilder().setId(CATEGORY).setName("Borrowed voices")
                        .setDescription("A voice you know, from someone who isn't them (only if they agreed)").build());
            } catch (Throwable error) { fail(error); }
        }

        void stop() { api = null; kept.clear(); }

        private void fail(Throwable error) {
            if (!failed) HeroesEvolved.LOGGER.warn("Simple Voice Chat link failed (borrowed voices); Sylar will speak in chat only", error);
            failed = true;
            kept.clear();
        }

        void forget(UUID player) {
            if (player == null) kept.clear();
            else kept.remove(player);
        }

        void record(MicrophonePacketEvent event) {
            if (failed || event.isCancelled()) return;
            try {
                var sender = event.getSenderConnection();
                if (sender == null || sender.getPlayer() == null) return;
                UUID speaker = sender.getPlayer().getUuid();
                if (!com.jayptucker.heroesevolved.story.sylar.SylarMimicry.keeps(speaker)) {
                    if (!kept.isEmpty()) kept.remove(speaker);
                    return;
                }
                byte[] opus = event.getPacket().getOpusEncodedData();
                if (opus == null || opus.length == 0) return;
                long now = System.nanoTime();
                java.util.ArrayDeque<Frame> frames = kept.computeIfAbsent(speaker, id -> new java.util.ArrayDeque<>());
                synchronized (frames) {
                    frames.addLast(new Frame(now, opus.clone()));
                    while (frames.size() > com.jayptucker.heroesevolved.story.sylar.SylarMimicry.KEEP_FRAMES
                            || now - frames.peekFirst().at > com.jayptucker.heroesevolved.story.sylar.SylarMimicry.KEEP_NANOS)
                        frames.removeFirst();
                }
            } catch (Throwable error) { fail(error); }
        }

        /** The latest usable phrase, decoded and rung; null if none. */
        short[] clip(UUID speaker) {
            VoicechatServerApi voice = api;
            if (voice == null || failed) return null;
            try {
                java.util.ArrayDeque<Frame> frames = kept.get(speaker);
                if (frames == null) return null;
                List<Frame> copy;
                synchronized (frames) { copy = new ArrayList<>(frames); }
                long[] times = new long[copy.size()];
                for (int i = 0; i < times.length; i++) times[i] = copy.get(i).at;
                int[] span = com.jayptucker.heroesevolved.story.sylar.SylarMimicry.phrase(times);
                if (span == null) return null;
                List<short[]> parts = new ArrayList<>();
                int total = 0;
                OpusDecoder decoder = voice.createDecoder();
                try {
                    for (int i = span[0]; i < span[1]; i++) {
                        short[] part = decoder.decode(copy.get(i).opus);
                        if (part == null) continue;
                        parts.add(part);
                        total += part.length;
                    }
                } finally { if (!decoder.isClosed()) decoder.close(); }
                if (total == 0) return null;
                short[] pcm = new short[total];
                int at = 0;
                for (short[] part : parts) { System.arraycopy(part, 0, pcm, at, part.length); at += part.length; }
                return com.jayptucker.heroesevolved.story.sylar.SylarMimicry.ring(pcm);
            } catch (Throwable error) { fail(error); return null; }
        }

        boolean speak(UUID speaker, UUID listener, Object level, double x, double y, double z) {
            VoicechatServerApi voice = api;
            if (voice == null || failed) return false;
            try {
                short[] ringed = clip(speaker);
                if (ringed == null) return false;
                de.maxhenkel.voicechat.api.audiochannel.LocationalAudioChannel channel = voice.createLocationalAudioChannel(
                        UUID.randomUUID(), voice.fromServerLevel(level), voice.createPosition(x, y, z));
                if (channel == null) return false;
                channel.setCategory(CATEGORY);
                channel.setDistance(com.jayptucker.heroesevolved.story.sylar.SylarMimicry.RANGE);
                channel.setFilter(player -> player.getUuid().equals(listener));
                OpusEncoder encoder = voice.createEncoder(OpusEncoderMode.VOIP);
                de.maxhenkel.voicechat.api.audiochannel.AudioPlayer player = voice.createAudioPlayer(channel, encoder, ringed);
                player.setOnStopped(() -> { if (!encoder.isClosed()) encoder.close(); });
                player.startPlaying();
                return true;
            } catch (Throwable error) { fail(error); return false; }
        }
    }

    /**
     * The final delivery gate covers proximity, groups, telepathy, breaches and Simple Radio's output. A short rolling
     * buffer holds only audio that was actually sent; a single voice worker plays its dying tail even if PTT is released
     * at the instant time changes. No entity or mutable gameplay state is read here.
     */
    private static final class TemporalAudio {
        private static final String CATEGORY = "temporal_echo";
        private record StreamKey(UUID speaker, UUID channel) {}
        private record DeliveryKey(StreamKey stream, UUID listener) {}
        private final Map<StreamKey, HeardStream> streams = new java.util.HashMap<>();
        private final Map<DeliveryKey, Delivery> deliveries = new java.util.HashMap<>();
        private final List<DyingVoice> tails = new ArrayList<>();
        /** Voices speaking on inside slowed time, dragged out for those outside it, one per speaker/channel. */
        private final Map<StreamKey, DragStream> drags = new java.util.HashMap<>();
        private VoicechatServerApi api;
        private ScheduledExecutorService worker;
        private boolean failed;
        private long frame;

        synchronized void start(VoicechatServerApi voice) {
            stop();
            api = voice;
            failed = false;
            try {
                voice.registerVolumeCategory(voice.volumeCategoryBuilder().setId(CATEGORY).setName("Fading voices")
                        .setDescription("Speech slowing into reverb when time changes").build());
                worker = Executors.newSingleThreadScheduledExecutor(task -> {
                    Thread thread = new Thread(task, "Heroes temporal voice"); thread.setDaemon(true); return thread;
                });
                worker.scheduleAtFixedRate(this::tick, 20, 20, TimeUnit.MILLISECONDS);
            } catch (Throwable error) { fail(error); }
        }

        private void fail(Throwable error) {
            if (!failed) HeroesEvolved.LOGGER.warn("Temporal voice tails unavailable; time still silences speech", error);
            failed = true;
            streams.values().forEach(HeardStream::close); streams.clear();
            tails.forEach(DyingVoice::close); tails.clear(); deliveries.clear();
            drags.values().forEach(DragStream::close); drags.clear();
        }

        synchronized void outgoing(SoundPacketEvent<? extends SoundPacket> event) {
            SoundPacket packet = event.getPacket();
            if (CATEGORY.equals(packet.getCategory()) || event.isCancelled()) return;
            var receiver = event.getReceiverConnection();
            if (receiver == null || receiver.getPlayer() == null) return;
            UUID listener = receiver.getPlayer().getUuid(), speaker = packet.getSender();
            boolean blocked = TemporalVoiceState.blocks(speaker, listener);
            // A voice in slowed time isn't lost on those outside it: it reaches them dragged out (tick, below).
            boolean drag = blocked && TemporalVoiceState.dragged(speaker, listener);
            if (blocked) event.cancel();
            if (blocked && !drag) return;
            if (failed || packet.getOpusEncodedData().length == 0 || api == null) return;
            try {
                long now = System.nanoTime();
                StreamKey key = new StreamKey(speaker, packet.getChannelId());
                HeardStream stream = streams.get(key);
                if (stream == null) {
                    if (streams.size() >= 256) return;
                    stream = new HeardStream(api.createDecoder()); streams.put(key, stream);
                }
                short[] fresh = stream.hear(packet, now);
                if (drag) {
                    DragStream dragged = drags.get(key);
                    if (dragged == null) {
                        if (drags.size() >= 256) return;
                        dragged = new DragStream(api.createEncoder(OpusEncoderMode.VOIP)); drags.put(key, dragged);
                    }
                    if (fresh != null) { dragged.voice.feed(fresh); dragged.heard = now; }
                    dragged.listeners.put(listener, packet);
                    return;
                }
                DeliveryKey delivery = new DeliveryKey(key, listener);
                if (deliveries.size() < 2048 || deliveries.containsKey(delivery))
                    deliveries.put(delivery, new Delivery(packet, now));
            } catch (Throwable error) { fail(error); }
        }

        private synchronized void tick() {
            if (api == null || failed) return;
            try {
                long now = System.nanoTime();
                long tick = ++frame;
                Map<StreamKey, DyingAudio> starting = new java.util.HashMap<>();
                var heard = deliveries.entrySet().iterator();
                while (heard.hasNext()) {
                    var entry = heard.next(); var key = entry.getKey(); var delivery = entry.getValue();
                    boolean blocked = TemporalVoiceState.blocks(key.stream.speaker, key.listener);
                    // A slowed speaker doesn't die away: their voice carries on dragged out instead.
                    if (blocked && now - delivery.at < 300_000_000L && !TemporalVoiceState.dragged(key.stream.speaker, key.listener)) {
                        HeardStream stream = streams.get(key.stream);
                        if (stream != null) {
                            DyingAudio audio = starting.computeIfAbsent(key.stream, id -> new DyingAudio(TemporalVoice.tail(stream.recent()),
                                    api.createEncoder(OpusEncoderMode.AUDIO)));
                            tails.add(new DyingVoice(key, delivery.packet, audio));
                        }
                    }
                    if (blocked || now - delivery.at > 500_000_000L) heard.remove();
                }
                var playing = tails.iterator();
                while (playing.hasNext()) {
                    DyingVoice tail = playing.next();
                    var to = api.getConnectionOf(tail.key.listener);
                    if (!TemporalVoiceState.blocks(tail.key.stream.speaker, tail.key.listener) || to == null
                            || !to.isConnected() || to.isDisabled() || !tail.send(api, to, tick)) {
                        tail.close(); playing.remove();
                    }
                }
                var dragging = drags.entrySet().iterator();
                while (dragging.hasNext()) {
                    var entry = dragging.next(); UUID speaker = entry.getKey().speaker; DragStream drag = entry.getValue();
                    // Time runs again for the speaker: what still waits fades out to those who heard it (their own voice
                    // is back), instead of stopping dead mid-word.
                    if (!TemporalVoiceState.slowed(speaker)) drag.voice.release();
                    else drag.listeners.keySet().removeIf(listener -> !TemporalVoiceState.dragged(speaker, listener));
                    if (drag.listeners.isEmpty() || !drag.voice.playing() && (now - drag.heard > 2_000_000_000L || !TemporalVoiceState.slowed(speaker))) {
                        drag.close(); dragging.remove(); continue;
                    }
                    short[] pcm = drag.voice.frame(TemporalVoiceState.dragSpeed(speaker));
                    if (pcm == null) continue;
                    // After a pause the listeners' decoders start afresh, so ours does too.
                    if (now - drag.sent > 300_000_000L) drag.encoder.resetState();
                    drag.sent = now;
                    byte[] opus = drag.encoder.encode(pcm);
                    long sequence = drag.sequence++;
                    if (opus == null || opus.length == 0) continue;
                    for (var listener : drag.listeners.entrySet()) {
                        var to = api.getConnectionOf(listener.getKey());
                        if (to != null && to.isConnected() && !to.isDisabled())
                            send(api, to, listener.getValue(), drag.channel, opus, sequence);
                    }
                }
                var idle = streams.values().iterator();
                while (idle.hasNext()) {
                    HeardStream stream = idle.next();
                    if (now - stream.at > 2_000_000_000L) { stream.close(); idle.remove(); }
                }
            } catch (Throwable error) { fail(error); }
        }

        synchronized void forget(UUID player) {
            deliveries.keySet().removeIf(key -> key.listener.equals(player) || key.stream.speaker.equals(player));
            streams.entrySet().removeIf(entry -> {
                if (!entry.getKey().speaker.equals(player)) return false;
                entry.getValue().close(); return true;
            });
            tails.removeIf(tail -> {
                if (!tail.key.listener.equals(player) && !tail.key.stream.speaker.equals(player)) return false;
                tail.close(); return true;
            });
            drags.entrySet().removeIf(entry -> {
                entry.getValue().listeners.remove(player);
                if (!entry.getKey().speaker.equals(player)) return false;
                entry.getValue().close(); return true;
            });
        }

        synchronized void stop() {
            if (worker != null) worker.shutdownNow(); worker = null;
            streams.values().forEach(HeardStream::close); streams.clear();
            tails.forEach(DyingVoice::close); tails.clear(); deliveries.clear(); api = null;
            drags.values().forEach(DragStream::close); drags.clear();
        }

        /** {@code opus} to {@code to} as a packet like {@code original} (static, locational or from an entity), on our channel. */
        private static void send(VoicechatServerApi api, VoicechatConnection to, SoundPacket original, UUID channel,
                                 byte[] opus, long sequence) {
            if (original instanceof StaticSoundPacket)
                api.sendStaticSoundPacketTo(to, original.staticSoundPacketBuilder().channelId(channel)
                        .opusEncodedData(opus).sequenceNumber(sequence).category(CATEGORY).build());
            else if (original instanceof LocationalSoundPacket)
                api.sendLocationalSoundPacketTo(to, original.locationalSoundPacketBuilder().channelId(channel)
                        .opusEncodedData(opus).sequenceNumber(sequence).category(CATEGORY).build());
            else if (original instanceof EntitySoundPacket)
                api.sendEntitySoundPacketTo(to, original.entitySoundPacketBuilder().channelId(channel)
                        .opusEncodedData(opus).sequenceNumber(sequence).category(CATEGORY).build());
        }

        /**
         * A speaker in slowed time, dragged out ({@link TemporalVoice.Drag}) for everyone outside it who would have heard
         * them: one effect and one encode per stream, sent to each listener as their last ordinary packet was shaped.
         */
        private static final class DragStream {
            final TemporalVoice.Drag voice = new TemporalVoice.Drag();
            final OpusEncoder encoder;
            final UUID channel = UUID.randomUUID();
            final Map<UUID, SoundPacket> listeners = new java.util.HashMap<>();
            long heard = System.nanoTime(), sent = -1_000_000_000_000L, sequence;
            DragStream(OpusEncoder encoder) { this.encoder = encoder; }
            void close() { if (!encoder.isClosed()) encoder.close(); }
        }

        private record Delivery(SoundPacket packet, long at) {}

        private static final class HeardStream {
            final OpusDecoder decoder;
            final short[] history = new short[TemporalVoice.HISTORY];
            long sequence = Long.MIN_VALUE, at;
            int size;
            HeardStream(OpusDecoder decoder) { this.decoder = decoder; }
            /** Decodes this stream frame once, however many listeners it reaches: the new speech, or {@code null}. */
            short[] hear(SoundPacket packet, long now) {
                if (packet.getSequenceNumber() == sequence) return null;
                if (now - at > 300_000_000L) { size = 0; decoder.resetState(); }
                sequence = packet.getSequenceNumber(); at = now;
                short[] pcm = decoder.decode(packet.getOpusEncodedData());
                if (pcm == null || pcm.length == 0) return null;
                int length = Math.min(pcm.length, history.length), keep = Math.min(size, history.length - length);
                System.arraycopy(history, size - keep, history, 0, keep);
                System.arraycopy(pcm, pcm.length - length, history, keep, length); size = keep + length;
                return pcm;
            }
            short[] recent() { return Arrays.copyOf(history, size); }
            void close() { if (!decoder.isClosed()) decoder.close(); }
        }

        private static final class DyingVoice {
            final DeliveryKey key;
            final SoundPacket original;
            final DyingAudio audio;
            final UUID channel = UUID.randomUUID();
            DyingVoice(DeliveryKey key, SoundPacket original, DyingAudio audio) {
                this.key = key; this.original = original; this.audio = audio; audio.listeners++;
            }
            boolean send(VoicechatServerApi api, VoicechatConnection to, long tick) {
                byte[] opus = audio.frame(tick);
                if (opus == null) return false;
                TemporalAudio.send(api, to, original, channel, opus, audio.cursor / TemporalVoice.FRAME - 1);
                return true;
            }
            void close() { if (--audio.listeners == 0) audio.close(); }
        }

        /** One stretch and one encode per speaker/channel, shared by everyone who heard that stream. */
        private static final class DyingAudio {
            final short[] samples;
            final OpusEncoder encoder;
            int cursor, listeners;
            long lastFrame = -1;
            byte[] opus;
            DyingAudio(short[] samples, OpusEncoder encoder) { this.samples = samples; this.encoder = encoder; }
            byte[] frame(long tick) {
                if (lastFrame == tick) return opus;
                lastFrame = tick;
                if (cursor >= samples.length) return opus = null;
                opus = encoder.encode(Arrays.copyOfRange(samples, cursor, cursor + TemporalVoice.FRAME));
                cursor += TemporalVoice.FRAME;
                return opus;
            }
            void close() { if (!encoder.isClosed()) encoder.close(); }
        }
    }

    /**
     * A player frozen solid speaks from inside the ice ({@link IcedVoice}). Their microphone frame is decoded, muffled and
     * encoded again before anyone else reads it, so proximity, groups, Simple Radio, Far Hearing and breaches all hear
     * the ice. One codec pair and effect per speaker keeps the stream continuous; it is dropped at the first pause after
     * the ice lets go, so the stream returns to the speaker's own encoding at a silence. The clear frame is kept for the
     * rest of this packet's handlers, so a voice heard inside the head stays a clear thought.
     */
    private static final class IceAudio {
        private static final class Shell {
            final OpusDecoder decoder;
            final OpusEncoder encoder;
            final IcedVoice voice = new IcedVoice();
            long last = Long.MIN_VALUE / 2;
            Shell(OpusDecoder decoder, OpusEncoder encoder) { this.decoder = decoder; this.encoder = encoder; }
            boolean closed() { return decoder.isClosed() || encoder.isClosed(); }
            void close() {
                if (!decoder.isClosed()) decoder.close();
                if (!encoder.isClosed()) encoder.close();
            }
        }
        /** This packet's muffled bytes and the clear ones they replaced. */
        private record Frame(byte[] muffled, byte[] clear) {}
        private final Map<UUID, Shell> shells = new ConcurrentHashMap<>();
        private final Map<UUID, Frame> frames = new ConcurrentHashMap<>();
        private volatile boolean failed;

        void microphone(MicrophonePacketEvent event) {
            if (failed || event.isCancelled()) return;
            try {
                VoicechatConnection sender = event.getSenderConnection();
                if (sender == null || sender.getPlayer() == null) return;
                UUID speaker = sender.getPlayer().getUuid();
                frames.remove(speaker);
                boolean frozen = IcedVoice.muffled(speaker);
                Shell shell = shells.get(speaker);
                if (shell == null) {
                    if (!frozen || shells.size() >= 256) return;
                    VoicechatServerApi voice = event.getVoicechat();
                    shell = new Shell(voice.createDecoder(), voice.createEncoder(OpusEncoderMode.VOIP));
                    shells.put(speaker, shell);
                }
                MicrophonePacket packet = event.getPacket();
                byte[] opus = packet.getOpusEncodedData();
                if (opus == null || opus.length == 0) return;
                synchronized (shell) {
                    if (shell.closed()) return;
                    long now = System.nanoTime();
                    // A new sentence: the speaker's encoder started afresh, and so do ours (as the listeners' decoders do).
                    if (now - shell.last > IcedVoice.GAP) { shell.decoder.resetState(); shell.encoder.resetState(); }
                    shell.last = now;
                    short[] pcm = shell.decoder.decode(opus);
                    if (pcm == null || pcm.length == 0) return;
                    if (!shell.voice.process(pcm, frozen, now)) {
                        shells.remove(speaker, shell);
                        shell.close();
                        return;
                    }
                    byte[] muffled = shell.encoder.encode(pcm);
                    if (muffled == null || muffled.length == 0) return;
                    packet.setOpusEncodedData(muffled);
                    frames.put(speaker, new Frame(muffled, opus));
                }
            } catch (Throwable t) {
                if (!failed) HeroesEvolved.LOGGER.warn("Simple Voice Chat is unable to muffle frozen voices", t);
                failed = true;
                stop();
            }
        }

        /** The clear frame behind {@code current}, if this handler muffled it; otherwise {@code current}. */
        byte[] clear(UUID speaker, byte[] current) {
            Frame frame = frames.get(speaker);
            return frame != null && frame.muffled == current ? frame.clear : current;
        }

        void forget(UUID player) {
            frames.remove(player);
            Shell shell = shells.remove(player);
            if (shell != null) synchronized (shell) { shell.close(); }
        }

        void stop() {
            frames.clear();
            shells.values().forEach(shell -> { synchronized (shell) { shell.close(); } });
            shells.clear();
        }
    }

    /** A lilac eye for the volume slider: 16 by 16, ARGB. */
    private static int[][] icon() {
        int[][] pixels = new int[16][16];
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double dx = (x - 7.5) / 7.2, dy = (y - 7.5) / 4.2;
                double lid = dx * dx + dy * dy, iris = Math.hypot(x - 7.5, y - 7.5);
                int colour = 0;
                if (lid <= 1) colour = lid > 0.7 ? 0xFF5A2AA8 : 0xFFEADCFF;
                if (iris <= 3.1) colour = 0xFFB794FF;
                if (iris <= 1.4) colour = 0xFF241638;
                pixels[x][y] = colour;
            }
        return pixels;
    }
}
