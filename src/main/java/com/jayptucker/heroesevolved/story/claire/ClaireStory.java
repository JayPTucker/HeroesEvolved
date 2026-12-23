package com.jayptucker.heroesevolved.story.claire;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.StoryJournalPayload;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.radio.RadioVoice;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import com.jayptucker.heroesevolved.wither.WitherArena;
import com.jayptucker.heroesevolved.wither.WitherData;
import com.jayptucker.heroesevolved.wither.WitherGeometry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Claire's broken call (docs/time-travel-plan.md, "The story to the flare", beat 5). Sylar learned to
 * travel in the frozen city (WayBackButterfly) and took her out of the Last Day's hall (WayBackTheft): about a minute after a won trip lands
 * ({@link #CALL_DELAY}), a call breaks in on every radio. Static, cut words, one line per beat in chat (and the static on
 * the frequency of every tuned radio, through {@link RadioVoice}); as it ends the air tears open beside the Space-Time
 * owner, a Wither breach her signal opened ({@link WitherArena#openForSignal}), and she hangs in the Wither's Ossuary
 * until a fight there is won ({@code ClaireCage}).
 *
 * <p>Nobody online when it is due: it waits for someone. Anyone who logs in after it gets a short catch-up, and the
 * bunker's receiver replays it ({@link #replay}). A world whose way back was won before this was built gets the call the
 * first time this update loads it. The console calls, cages, frees and resets her ({@link #callNow}, {@link #cageNow},
 * {@link #freeNow}, {@link #reset}).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ClaireStory {
    /** The pitch of her voice in the dialogue box (her talks, ClaireTalks, use the same). */
    static final int CLAIRE_VOICE = 112;
    /** A minute after the party lands home. */
    public static final int CALL_DELAY = 1200;
    /** Someone logging in after the call was due: it comes half a minute after they arrive. */
    public static final int LOGIN_DELAY = 600;
    /** The call's beats, in ticks after it goes on the air; the last tears the breach open. */
    public static final int[] BEATS = {0, 60, 140, 220, 300, 380, 450};
    public static final int CALL_TICKS = BEATS[BEATS.length - 1];
    /**
     * How much static eats of each spoken beat (1 to 5): the length of each cut, in characters, for the lang line's
     * {@code %s} places. Beat 0 and the last are narration.
     */
    static final int[][] CUTS = {{}, {4, 6, 5}, {5, 3, 6}, {4, 5, 3}, {6, 4, 5}, {5, 4, 6}, {}};
    /** Where the breach opens: this far in front of whoever it is beside, on clear ground. */
    public static final double BREACH_DISTANCE = 6;
    /** How loud the call's static is on a radio (a share of full scale): the distress band's, a little rougher. */
    static final double STATIC = .07;

    /**
     * Who the call was scheduled beside and the party home from the trip, as they were: game-test and other mods' fake
     * players are never in the player list, so a UUID alone can't find them. Not saved: after a restart the call finds
     * whoever is online.
     */
    private static @Nullable ServerPlayer anchorNow;
    private static final List<ServerPlayer> PARTY = new ArrayList<>();
    /** The console asked for the call in a world whose way back isn't won (a test of the scene): it isn't undone. */
    private static boolean forced;

    private ClaireStory() {}

    // ------------------------------------------------------------------
    // Scheduling
    // ------------------------------------------------------------------

    /**
     * A trip was won (time/wayback/WayBack.home): her call is due {@link #CALL_DELAY} from now, beside {@code owner} (or
     * the first of {@code party} if the owner isn't here). Only once a world.
     */
    public static void schedule(MinecraftServer server, @Nullable ServerPlayer owner, List<ServerPlayer> party) {
        ServerPlayer by = owner != null ? owner : party.isEmpty() ? null : party.getFirst();
        ClaireData data = ClaireData.get(server);
        if (data.stage() != ClaireData.Stage.NONE) return;
        data.schedule(server.overworld().getGameTime() + CALL_DELAY, by == null ? null : by.getUUID(), by == null ? "" : by.getGameProfile().getName());
        anchorNow = by;
        PARTY.clear();
        PARTY.addAll(party);
        if (owner != null && !PARTY.contains(owner)) PARTY.add(owner);
    }

    /**
     * Whether Sylar has taken Claire out of the Last Day (December 19, 2026, docs/time-travel-plan.md, "The theft"): the
     * timeline is changed, and the years she lived after that night never happened. Her books fade (ClaireEchoes), the
     * hall holds nobody in Noah's arms, and the Claire who is caged and freed is the sixteen-year-old from the hall. True
     * once the theft was seen ({@link ClaireData#stolenAt}), and in any world whose story got past it some other way (a
     * trip won before the theft existed, or the console).
     */
    public static boolean stolen(@Nullable MinecraftServer server) {
        if (server == null) return false;
        ClaireData data = ClaireData.get(server);
        return data.stolenAt() >= 0 || data.stage() != ClaireData.Stage.NONE;
    }

    /** Sylar has just taken her from the hall (time/wayback/WayBackTheft). */
    public static void steal(MinecraftServer server) {
        ClaireData.get(server).steal(server.overworld().getGameTime());
    }

    /** The console's Sylar took her: the timeline changes now, as if the theft had been seen. */
    public static String stealNow(MinecraftServer server) {
        if (stolen(server)) return "Sylar has already taken her: the timeline is changed.";
        steal(server);
        return "Sylar has taken Claire out of the Last Day: her books fade from now on.";
    }

    /** The console's Hand me one of her books: the first day of her log, to watch it fade (or not, before the theft). */
    public static String bookNow(ServerPlayer target) {
        var day = com.jayptucker.heroesevolved.story.bunker.ClaireJournals.DAYS.getFirst();
        target.getInventory().placeItemBackInInventory(com.jayptucker.heroesevolved.story.bunker.ClaireJournals.book(day));
        return "Gave " + target.getGameProfile().getName() + " Claire's first day"
                + (stolen(target.getServer()) ? ": it fades in " + ClaireEchoes.FADE / 20 + " s." : ". Sylar hasn't taken her, so it stays.");
    }

    /** Everyone the call reaches: the player list, and the party home from the trip (fake players among them). */
    static List<ServerPlayer> listeners(MinecraftServer server) {
        java.util.LinkedHashSet<ServerPlayer> all = new java.util.LinkedHashSet<>(server.getPlayerList().getPlayers());
        for (ServerPlayer p : PARTY) if (here(p)) all.add(p);
        if (anchorNow != null && here(anchorNow)) all.add(anchorNow);
        return List.copyOf(all);
    }

    private static boolean here(ServerPlayer p) {
        return p.isAlive() && !(p.isRemoved() && p.getRemovalReason() != null && p.getRemovalReason().shouldDestroy()) && !p.hasDisconnected();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    static void tick(MinecraftServer server) {
        ClaireData data = ClaireData.get(server);
        long now = server.overworld().getGameTime();
        // A world whose trip was won before this was built: Sylar took her then. Her call is owed, and comes once
        // someone is online. Looked at once, on the world's first tick after the update.
        if (!data.checkedOld()) data.checkOld(data.stage() == ClaireData.Stage.NONE && WayBackData.get(server).won());
        if (data.stage() == ClaireData.Stage.NONE) {
            if (data.owed() && now % 20 == 0 && WayBackData.get(server).won() && !server.getPlayerList().getPlayers().isEmpty()) {
                UUID owner = WayBackData.get(server).owner();
                data.schedule(now + LOGIN_DELAY, owner, WayBackData.get(server).ownerName());
            }
            return;
        }
        // The way back was undone (the console, a test) before her call came: Sylar never took her.
        if (data.stage() == ClaireData.Stage.CALLING && !forced && !WayBackData.get(server).won()) { data.reset(); anchorNow = null; PARTY.clear(); return; }
        if (data.stage() == ClaireData.Stage.CAGED && now % 20 == 0) keepBreach(server, data);
        if (data.stage() != ClaireData.Stage.CALLING || now < data.callAt()) return;
        if (data.onAir() < 0) {
            if (now % 20 != 0 || anchor(server, data) == null) return;
            data.onAir(now);
        }
        long age = now - data.onAir();
        for (int beat = 0; beat < BEATS.length; beat++) if (age == BEATS[beat]) beat(server, data, beat);
        // A beat missed (a lag spike, a restart mid-call): the call goes on from where it is.
        if (age > CALL_TICKS) beat(server, data, BEATS.length - 1);
    }

    /** Whoever the breach opens beside: the one it was meant for if they are here, else one of the party, else anyone. */
    static @Nullable ServerPlayer anchor(MinecraftServer server, ClaireData data) {
        if (anchorNow != null && here(anchorNow) && standing(anchorNow) && (data.anchor() == null || data.anchor().equals(anchorNow.getUUID()))) return anchorNow;
        if (data.anchor() != null) {
            ServerPlayer p = server.getPlayerList().getPlayer(data.anchor());
            if (p != null && standing(p)) return p;
        }
        UUID owner = WayBackData.get(server).owner();
        ServerPlayer o = owner == null ? null : server.getPlayerList().getPlayer(owner);
        if (o != null && standing(o)) return o;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (standing(p) && com.jayptucker.heroesevolved.ability.service.PlayerAbilityService
                .getData(p).assignedPower().filter(e -> e.getKey().equals(ModAbilities.TIME_MANIPULATION_ID)).isPresent()) return p;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (standing(p) && p.level().dimension().equals(Level.OVERWORLD)) return p;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (standing(p)) return p;
        return null;
    }

    /**
     * Her breach is the way to her until she is free. A breach that shut without her (her call ended while a fight won
     * before it was still closing) opens again where it was: the Journal went on sending players to a breach that was gone.
     */
    private static void keepBreach(MinecraftServer server, ClaireData data) {
        ServerLevel level = data.breach() == null || WitherArena.busy(server) ? null : server.getLevel(data.breachWorld());
        if (level != null && WitherArena.openForSignal(level, Vec3.atBottomCenterOf(data.breach()), 0))
            HeroesEvolved.LOGGER.info("Claire is still caged: her breach at {} opens again", data.breach().toShortString());
    }

    /** The console shut the breach while she is caged: it stays shut, and she is reached by building a Wither again. */
    public static void breachShut(MinecraftServer server) {
        ClaireData data = ClaireData.get(server);
        if (data.caged() && data.breach() != null) data.caged(null, null);
    }

    /** Somewhere a breach can open (or Peter or she can land) beside them: alive, playing, in the Overworld or the Nether. */
    public static boolean standing(ServerPlayer p) {
        var d = p.level().dimension();
        return p.isAlive() && !p.isSpectator() && (d.equals(Level.OVERWORLD) || d.equals(Level.NETHER));
    }

    // ------------------------------------------------------------------
    // The call
    // ------------------------------------------------------------------

    /** Beat {@code beat} of the call, to everyone online. */
    static void beat(MinecraftServer server, ClaireData data, int beat) {
        if (data.stage() != ClaireData.Stage.CALLING) return;
        List<ServerPlayer> everyone = listeners(server);
        // MUSIC HOOK (the user's own cue): Claire's call, from its first crackle to the breach. No music is made here.
        if (beat == 0) {
            for (ServerPlayer p : everyone) {
                p.sendSystemMessage(Component.translatable("story.heroesevolved.claire.call.0").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                p.playNotifySound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.AMBIENT, .4F, .5F);
                data.hear(p.getUUID());
            }
            return;
        }
        if (beat < BEATS.length - 1) {
            Component speaker = Component.literal(beat == 1 ? "???" : "Claire").withStyle(ChatFormatting.GOLD);
            Component words = line(beat);
            short[] pcm = crackle(server.overworld().getRandom().nextLong(), 3.2F);
            // Her words in the dialogue box, a voice with no face (no character speaks in chat); the crackle on any radio tuned.
            Component over = Component.literal("\uD83D\uDCFB ").append(speaker);
            for (ServerPlayer p : everyone) {
                RadioVoice.hiss(p, pcm);
                com.jayptucker.heroesevolved.story.dialogue.Speech.voice(p, over, CLAIRE_VOICE, words, false);
                data.hear(p.getUUID());
            }
            return;
        }
        // The last beat: the static screams and cuts, and the air tears open.
        ServerPlayer by = anchor(server, data);
        BlockPos breach = null;
        ServerLevel where = null;
        boolean already = WitherArena.busy(server);
        if (!already && by != null) {
            where = by.serverLevel();
            Vec3 ground = ground(where, by);
            Vec3 d = by.position().subtract(ground);
            float facing = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            if (WitherArena.openForSignal(where, ground, facing)) breach = BlockPos.containing(ground);
            else where = null;
        }
        if (breach == null && already) {
            var source = WitherData.get(server).source;
            if (source != null) { breach = BlockPos.containing(source.at()); where = server.getLevel(source.dimension()); }
        }
        if (by != null) data.anchor(by.getUUID(), by.getGameProfile().getName());
        data.caged(where == null ? null : where.dimension(), breach);
        forced = false;
        anchorNow = null;
        PARTY.clear();
        for (ServerPlayer p : everyone) {
            ScreenTintPayload.send(p, 0x50B8F0E0, 12, ScreenTintPayload.Style.FLASH);
            p.sendSystemMessage(Component.translatable(by == null ? "story.heroesevolved.claire.call.cut" : "story.heroesevolved.claire.call.6",
                    by == null ? "" : by.getDisplayName()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            p.sendSystemMessage(where(p, data).withStyle(ChatFormatting.YELLOW));
            StoryJournalPayload.send(p);
        }
        HeroesEvolved.LOGGER.info("Claire's call ended: she is caged{}", breach == null ? " (no breach of her own)" : " (her breach at " + breach.toShortString() + ")");
    }

    /** Beat {@code beat}'s words, with the static's cuts in their places. */
    static MutableComponent line(int beat) {
        int[] cuts = CUTS[beat];
        Object[] args = new Object[cuts.length];
        for (int i = 0; i < cuts.length; i++) args[i] = Component.literal("#".repeat(cuts[i])).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.OBFUSCATED);
        return Component.translatable("story.heroesevolved.claire.call." + beat, args);
    }

    /** Where her breach is, for this player: its place, or the cage they reach by building a Wither. */
    static MutableComponent where(ServerPlayer p, ClaireData data) {
        BlockPos at = data.breach();
        if (at == null) return Component.translatable("story.heroesevolved.claire.where.none", journal());
        String world = data.breachWorld().equals(Level.NETHER) ? " (the Nether)" : "";
        return Component.translatable("story.heroesevolved.claire.where", at.getX() + " " + at.getY() + " " + at.getZ() + world, journal());
    }

    private static Component journal() { return com.jayptucker.heroesevolved.story.StoryLead.journalKey(); }

    /** An open spot in front of {@code p} for the breach: {@link #BREACH_DISTANCE} out, nearer if a wall is in the way. */
    static Vec3 ground(ServerLevel level, ServerPlayer p) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
        for (double d = BREACH_DISTANCE; d >= 2.5; d -= 1) {
            Vec3 ground = p.position().add(look.scale(d));
            AABB door = new AABB(ground.x - .6, ground.y + .2, ground.z - .6, ground.x + .6, ground.y + 3.6, ground.z + .6);
            if (level.hasChunkAt(BlockPos.containing(ground)) && level.noCollision(door)) return ground;
        }
        return p.position().add(look.scale(2.5));
    }

    /**
     * The call's static on a radio: noise through a soft low-pass that drops out and crackles, as a signal does at
     * the edge of its reach. A sound effect, never music.
     */
    public static short[] crackle(long seed, float seconds) {
        RandomSource random = RandomSource.create(seed);
        int n = Math.min(RadioVoice.MAX_SAMPLES, (int) (EmergencyBand.SAMPLE_RATE * seconds));
        short[] out = new short[n];
        float low = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) EmergencyBand.SAMPLE_RATE;
            float white = random.nextFloat() * 2 - 1;
            low += (white - low) * .45F;
            // The signal drops out for a moment every so often, and crackles as it comes back.
            double gate = .35 + .65 * Math.abs(Math.sin(t * 2.3 + Math.sin(t * 7.1)));
            double crack = random.nextFloat() < .0015 ? (random.nextFloat() * 2 - 1) * 4 : 0;
            double fade = Math.min(1, Math.min(t * 8, (seconds - t) * 8));
            out[i] = (short) Mth.clamp((int) ((low * gate + crack * STATIC) * STATIC * fade * 32767 * 1.6), Short.MIN_VALUE, Short.MAX_VALUE);
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Coming back to it
    // ------------------------------------------------------------------

    /** Someone who missed the call (offline, or joined since) is told it came, once; and a due call waits for them. */
    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.getServer() == null) return;
        ClaireData data = ClaireData.get(p.getServer());
        long now = p.getServer().overworld().getGameTime();
        if (data.stage() == ClaireData.Stage.CALLING && data.onAir() < 0 && data.callAt() < now) data.moveCall(now + LOGIN_DELAY);
        if (data.stage() != ClaireData.Stage.CAGED || data.heard(p.getUUID())) return;
        data.hear(p.getUUID());
        p.sendSystemMessage(Component.translatable("story.heroesevolved.claire.missed").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        p.sendSystemMessage(where(p, data).withStyle(ChatFormatting.YELLOW));
    }

    /** The bunker's receiver, used after her call: its log of what came in, and where her breach is. False before it. */
    public static boolean replay(ServerPlayer p) {
        ClaireData data = ClaireData.get(p.getServer());
        if (data.stage() != ClaireData.Stage.CAGED) return false;
        data.hear(p.getUUID());
        p.sendSystemMessage(Component.translatable("story.heroesevolved.claire.receiver").withStyle(ChatFormatting.AQUA));
        // The recording plays back in the dialogue box, line after line, as she said it.
        for (int beat = 1; beat < BEATS.length - 1; beat++)
            com.jayptucker.heroesevolved.story.dialogue.Speech.voice(p, Component.literal("\uD83D\uDCFB ").append(Component.literal(beat == 1 ? "???" : "Claire").withStyle(ChatFormatting.GOLD)),
                    CLAIRE_VOICE, line(beat), false);
        p.sendSystemMessage(where(p, data).withStyle(ChatFormatting.YELLOW));
        StoryJournalPayload.send(p);
        return true;
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    public static String status(MinecraftServer server) {
        ClaireData data = ClaireData.get(server);
        long now = server.overworld().getGameTime();
        return switch (data.stage()) {
            case NONE -> data.stolenAt() >= 0 ? "Taken out of the Last Day by Sylar; her call waits for a trip that is won"
                    : WayBackData.get(server).won() ? "Not taken yet: her call is about to be scheduled" : "Not taken: nobody has won the way back";
            case CALLING -> data.onAir() >= 0 ? "Her call is on the air (" + (now - data.onAir()) / 20 + " s in)"
                    : "Her call comes " + (data.callAt() - now < 20 ? "any moment" : "in " + (data.callAt() - now) / 20 + " s") + ", beside " + (data.anchorName().isEmpty() ? "whoever is online" : data.anchorName());
            case CAGED -> "Caged in the Wither's Ossuary" + (data.breach() == null ? " (no breach of her own: build a Wither)"
                    : ", her breach at " + data.breach().toShortString() + " in " + data.breachWorld().location().getPath())
                    + "; " + com.jayptucker.heroesevolved.wither.ClaireCage.status(server);
            case FREED -> "Freed by " + data.savers().size() + " player(s); " + ClaireHome.status(server);
        };
    }

    /** The console's Claire's call: it comes now, beside {@code target}. */
    public static String callNow(ServerPlayer target) {
        MinecraftServer server = target.getServer();
        ClaireData data = ClaireData.get(server);
        if (data.stage() == ClaireData.Stage.CAGED || data.stage() == ClaireData.Stage.FREED)
            return "Her call has already come (" + data.stage().name().toLowerCase(java.util.Locale.ROOT) + "). Reset Claire first.";
        long now = server.overworld().getGameTime();
        if (data.stage() == ClaireData.Stage.NONE) data.schedule(now, target.getUUID(), target.getGameProfile().getName());
        else { data.moveCall(now); data.anchor(target.getUUID(), target.getGameProfile().getName()); }
        forced = !WayBackData.get(server).won();
        anchorNow = target;
        if (!PARTY.contains(target)) PARTY.add(target);
        return "Claire's call is on the air; its breach opens beside " + target.getGameProfile().getName() + " in " + CALL_TICKS / 20 + " s.";
    }

    /** The console's Cage Claire: she is in the Wither's cage now, with no call (and no breach of her own). */
    public static String cageNow(MinecraftServer server) {
        ClaireData data = ClaireData.get(server);
        if (data.caged()) return "She is already caged.";
        if (data.freed()) ClaireHome.remove(server);
        data.reset();
        data.schedule(server.overworld().getGameTime(), null, "");
        data.caged(null, null);
        return "Claire is caged in the Wither's Ossuary: the next fight has her in it.";
    }

    /** The console's Free Claire: as if a fight with her in it was won, beside {@code target}. */
    public static String freeNow(ServerPlayer target) {
        ClaireData data = ClaireData.get(target.getServer());
        if (data.freed()) return "She is already free.";
        free(target.getServer(), List.of(target), target);
        return "Claire is free, and following " + target.getGameProfile().getName() + ".";
    }

    /** She is freed by {@code savers}: the world remembers it, and she comes home with {@code leader}. */
    public static void free(MinecraftServer server, List<ServerPlayer> savers, @Nullable ServerPlayer leader) {
        ClaireData data = ClaireData.get(server);
        List<UUID> ids = new ArrayList<>();
        for (ServerPlayer p : savers) ids.add(p.getUUID());
        data.freed(ids, leader == null ? ids.isEmpty() ? null : ids.getFirst() : leader.getUUID());
        for (ServerPlayer p : savers) com.jayptucker.heroesevolved.journal.Objectives.complete(p, "claire");
        ClaireHome.land(server, leader);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) StoryJournalPayload.send(p);
    }

    /**
     * For previews, checks and tests that start at the End: the story before it is done (the way back won, Claire freed),
     * with no call, no breach and nobody landing anywhere.
     */
    public static void storyDone(MinecraftServer server) {
        WayBackData.get(server).win();
        ClaireData data = ClaireData.get(server);
        if (!data.freed()) data.freedOffstage();
    }

    /** The console's Reset Claire: Sylar never took her; a won trip calls again. */
    public static String reset(MinecraftServer server) {
        ClaireHome.remove(server);
        ClaireData.get(server).reset();
        forced = false;
        anchorNow = null;
        PARTY.clear();
        return "Claire is reset: Sylar hasn't taken her" + (WayBackData.get(server).won() ? " (the way back is won, so her call is scheduled again)." : ".");
    }
}
