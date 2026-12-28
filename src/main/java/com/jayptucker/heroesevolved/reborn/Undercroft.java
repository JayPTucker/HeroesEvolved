package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.Fought;
import com.jayptucker.heroesevolved.dungeon.Lighthouse;
import com.jayptucker.heroesevolved.dungeon.LighthouseGeometry;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock;
import com.jayptucker.heroesevolved.story.bunker.PodSleepers;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.sunborn.Daylight;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.dungeon.LighthouseGeometry.*;

/**
 * Sunborn's half of the lighthouse (docs/volume-two-chapter-two.md, "The lighthouse with no sea"), and all the story asks of the tower:
 * when it may stand, who may come near it, and who it has.
 * <ul>
 *   <li><b>Whoever has Sunborn is taken</b> as the lamps come on again ({@link NightCall}), and wakes in the tenth pod in the cellar, in the
 *   dark, with nothing left in their veins. Somebody in the dark asks if they are real. They knock; nine others knock back, one after another
 *   round the room, and that is how they learn how many there are.</li>
 *   <li><b>The light comes down from upstairs</b>: one share of it for each mirror the others have turned ({@link Lighthouse#turned}). They
 *   stand in it, it fills them, and what it fills them with goes through the iron over their heads: a floor for every mirror.</li>
 *   <li><b>They can hear each other</b>: a knock on anything in the cellar is heard in the house, and one on the glass in the middle of any
 *   floor is heard down here.</li>
 *   <li>Whoever dies in the cellar, or comes back to the world, wakes in their pod again, its door open and the iron as they left it. Once
 *   they are up through the hall's floor they are one of the others, and the cellar is open to everybody.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Undercroft {
    static final String FLAGS = "lighthouse:";
    /** Who it has; that they have knocked and been answered; that their door is open; that they are up; and each plate that is gone. */
    static final String HELD = FLAGS + "held:", ANSWERED = FLAGS + "answered", OUT = FLAGS + "out", UP = FLAGS + "up", BURNED = FLAGS + "burned:";
    /** Their pod is the last; the others are the first nine. */
    public static final int THEIRS = 9;
    /** From the last of them seeing anything to the pod, and between one answer and the next, in ticks. */
    static final int DARK = 40, ANSWERS = 17, SPEAKS = 50;
    /** How far a knock is heard, as a sound's volume: from one end of the tower to the other. */
    private static final float LOUD = 5;

    /** The nine, by their pod: each has a voice of their own and one thing to say. The one two along is who speaks first. */
    enum Sleeper {
        DELL("Mr. Dell", 74, "Is it still Tuesday?"),
        MARGUERITE("Marguerite", 116, "There's nine of us. I count us every night, so that nobody stops."),
        ODELL("Odell", 82, "He lays a table upstairs. Nine places, every evening. Then he sits down at the end of it and waits, and then he clears it all away again."),
        PRU("Pru", 124, "It's not his eyes. He hasn't got any. It's the lamp that sees. When it's on you, he knows where you are, and when it isn't, he's just an old man with a stick."),
        BARNEY("Barney", 70, "When the lamp's looking the other way, a bit of it comes down the middle there. It isn't the sun. It's warm, though."),
        CASS("Cass", 104, "Go on. We'll knock if anything comes."),
        DORRIE("Dorrie", 132, "There's a girl in town who draws. She did me the week before. If they've put me up on that board, I hope it's hers they used."),
        HUGH("Hugh", 88, "I had a lamp with me when he got me. A red one, off the railway. I know just where I dropped it, and I'm not telling anybody till I've had a sandwich."),
        LITTLE_MAE("Mae", 140, "If you get up there, tell him there's a draught.");

        final String name, line;
        final int voice;
        Sleeper(String name, int voice, String line) { this.name = name; this.voice = voice; this.line = line; }
        Component said() { return Component.literal(name).withStyle(c -> c.withColor(0xC9D6DE)); }
    }
    private static final Sleeper FIRST = Sleeper.CASS;
    private static final Component NOBODY = Component.translatable("dungeon.heroesevolved.lighthouse.dark").withStyle(ChatFormatting.DARK_GRAY);

    /** Ticks of the waking: until the pod; since it; since they knocked. -1 for not yet. */
    private static int taking = -1, waking = -1, answered = -1;
    private static int light = -1;
    /** The Endborn of the oil store and the works, and whether they have come out for whoever is down here. */
    private static final List<EndbornEntity> FOES = new ArrayList<>();
    private static final boolean[] woke = new boolean[CELLAR.length];
    private static final Map<UUID, Long> KNOCKED = new HashMap<>();
    private static boolean heard;

    private Undercroft() {}

    // ------------------------------------------------------------------
    // What the story asks of the tower
    // ------------------------------------------------------------------

    private static RebornData data(MinecraftServer server) { return RebornData.get(server); }
    /** It isn't there until the night Guynorman comes; nobody saw it before. Where there is no story it always was. */
    public static boolean stands(MinecraftServer server) { return !Reborn.on(server) || Reborn.beat(server).from(Beat.PLAN); }
    /** It has to be there by the end of that night, whoever is near it. */
    public static boolean wanted(MinecraftServer server) { return Reborn.on(server) && Reborn.beat(server).from(Beat.PLAN) && Reborn.beat(server).before(Beat.MORNING); }
    /** Whether the story still has it: somebody is in there, or is about to be. */
    static boolean kept(MinecraftServer server) { return Reborn.on(server) && Reborn.beat(server).before(Beat.MORNING); }
    /** Where the way into it begins, or null while it has no place. */
    static @Nullable BlockPos door(ServerLevel world) { return Dungeons.door(world, Lighthouse.NAME); }
    /** Nothing of the story's is in the way of it at {@code at}. */
    public static boolean free(ServerLevel level, BlockPos at) {
        BlockPos crater = CrashSite.crater(level), bell = com.jayptucker.heroesevolved.town.FirstTown.bell(level);
        return (crater == null || Math.hypot(at.getX() - crater.getX(), at.getZ() - crater.getZ()) > 190) && (bell == null || Math.hypot(at.getX() - bell.getX(), at.getZ() - bell.getZ()) > 380);
    }

    /** Whoever it has, or null: nobody yet, or they are up and one of the others. */
    public static @Nullable UUID held(MinecraftServer server) {
        String flag = data(server).flagged(HELD);
        return flag == null ? null : UUID.fromString(flag.substring(HELD.length()));
    }
    private static @Nullable ServerPlayer there(MinecraftServer server) {
        UUID id = held(server);
        ServerPlayer p = id == null ? null : server.getPlayerList().getPlayer(id);
        return p == null || p.hasDisconnected() ? null : p;
    }
    /** Whether everybody the story takes is in the house: the last stair waits for whoever is still under it. */
    public static boolean together(Run run) {
        MinecraftServer server = run.level.getServer();
        return !kept(server) || data(server).flag(UP) || held(server) == null && Team.enough(server, Team.everyone(server), Team.Quest.LIGHTHOUSE) && !waits(server);
    }
    /** Somebody has Sunborn and is still to be taken. */
    private static boolean waits(MinecraftServer server) { return Reborn.at(server, Beat.TAKEN) && !data(server).flag(UP) && held(server) == null && next(server) != null; }
    private static @Nullable ServerPlayer next(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        return world == null ? null : world.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && NewPowers.wields(p, NewPowers.SUNBORN)).findFirst().orElse(null);
    }

    /** {@code p} wasn't under any of the lamps. */
    static void takes(ServerPlayer p) {
        RebornData d = data(p.server);
        if (d.flagged(HELD) != null || d.flag(UP)) return;
        d.flag(HELD + p.getUUID(), true);
        taking = 0;
    }

    /** Each tick somebody is near it, or it has somebody. */
    public static void tick(Run run) {
        MinecraftServer server = run.level.getServer();
        if (!kept(server)) { if (!FOES.isEmpty()) gone(); return; }
        if (server.getTickCount() % 20 == 5) sleepers(run);
        ServerPlayer p = there(server);
        if (p == null) { if (!FOES.isEmpty()) gone(); return; }
        if (!p.isAlive()) { gone(); return; }
        if (taking >= 0 || p.level() != run.level || !Lighthouse.under(run, p.position())) return;
        waking(run, p);
        light(run, p);
        fights(run, p);
    }
    /** Taking them, wherever they are: asked by {@link NightCall}'s own clock, as the tower may have nobody near it. */
    static void clock(MinecraftServer server) {
        if (!kept(server)) { taking = -1; return; }
        Run run = Dungeons.run(Lighthouse.NAME);
        if (server.getTickCount() % 20 == 7 && waits(server) && !NightCall.playing()) { ServerPlayer p = next(server); if (p != null && free(p)) takes(p); }
        ServerPlayer p = there(server);
        if (p == null || run == null || !p.isAlive() || p.isSpectator() || p.isCreative()) return;
        if (taking < 0) {
            // Out of it by any way but up, back from the dead, or back in the world: it is where they belong.
            if (p.level() == run.level && (Lighthouse.under(run, p.position()) || run.room(p.position()) == HALL && data(server).flag(BURNED + 2))) return;
            taking = 0;
        }
        if (!free(p)) return;
        if (taking++ == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, DARK + 30, 0, false, false, false));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(Component.empty()));
            p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDERMAN_STARE, SoundSource.HOSTILE, .7F, .4F);
        }
        if (taking < DARK) return;
        taking = -1;
        BlockPos base = pod(run, THEIRS);
        run.level.getChunk(base);
        boolean out = data(server).flag(OUT);
        Sealed.working(() -> CryoChamberBlock.setOpen(run.level, base, out));
        KeepOut.put(run.level, p, Vec3.atBottomCenterOf(base).add(0, .13, 0), CryoChamberBlock.yaw(run.level.getBlockState(base).getValue(CryoChamberBlock.FACING)), Vec3.ZERO);
        Dungeons.rightly(p, p.position());
        if (!out) {
            // Not a drop of sun left in them.
            Daylight.DAYLIGHT.spend(p, Daylight.DAYLIGHT.capacity(p) * 2);
            waking = 0;
            answered = -1;
        }
        light = -1;
        gone();
    }
    private static boolean free(ServerPlayer p) { return !com.jayptucker.heroesevolved.cutscene.CutsceneGuard.watching(p) && !p.isSleeping(); }

    /** Where each person near it may be; what its dungeon asks every tick ({@code dungeon/Dungeon.bars}). */
    public static @Nullable Vec3 bars(Run run, ServerPlayer p) {
        MinecraftServer server = run.level.getServer();
        if (com.jayptucker.heroesevolved.cutscene.Cutscenes.showing(p)) return null;
        boolean under = Lighthouse.under(run, p.position());
        if (!kept(server)) return under ? p.position() : null;
        RebornData d = data(server);
        if (p.getUUID().equals(held(server))) {
            if (under) return p.position();
            if (run.room(p.position()) == HALL && d.flag(BURNED + 2)) up(run, p);
            return null;
        }
        if (under && d.flag(UP)) return p.position();
        // (A floor they have begun is theirs to finish, and so is the keeper's film: with whoever has Sunborn dropped out of the game, all the
        // others were put out at the door, and he was up there again with nothing of it done.)
        if (!under && run.fight() != null && run.room(p.position()) >= 0) return null;
        if (!under && (run.room(p.position()) < 0 || p.getX() < run.world(CX - 13.0, 0, 0).x || Team.may(server, Team.everyone(server), Team.Quest.LIGHTHOUSE))) return null;
        Vec3 to = run.world(4.5, GROUND + 1, MZ);
        KeepOut.put(run.level, p, to, 90, Vec3.ZERO);
        run.level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 1, .5F);
        return to;
    }

    // ------------------------------------------------------------------
    // The pod
    // ------------------------------------------------------------------

    private static BlockPos pod(Run run, int n) { return run.marked("pod:" + n).getFirst(); }

    /** The nine are in theirs, behind the frost, for as long as he has them. */
    private static void sleepers(Run run) {
        for (int i = 0; i < Sleeper.values().length; i++) {
            BlockPos base = pod(run, i);
            if (!run.level.isLoaded(base) || !run.level.areEntitiesLoaded(ChunkPos.asLong(base)) || PodSleepers.occupied(run.level, base)) continue;
            CivilianEntity who = CivilianEntity.create(run.level, look(i));
            if (who == null) continue;
            who.child(i == Sleeper.LITTLE_MAE.ordinal());
            float yaw = CryoChamberBlock.yaw(run.level.getBlockState(base).getValue(CryoChamberBlock.FACING));
            who.setNoAi(true);
            who.setInvulnerable(true);
            who.setSilent(true);
            who.setPersistenceRequired();
            who.addTag(PodSleepers.TAG);
            Vec3 at = Vec3.atBottomCenterOf(base);
            who.moveTo(at.x, at.y, at.z, yaw, 0);
            who.setYHeadRot(yaw);
            who.setYBodyRot(yaw);
            run.level.addFreshEntity(who);
        }
    }
    /** What the {@code i}th of the nine looks like: the same in the pod, in the street and in her drawings. */
    static int look(int i) { return CountedGeometry.look(i); }

    private static void waking(Run run, ServerPlayer p) {
        if (waking < 0 && !data(p.server).flag(OUT)) waking = 0;
        if (waking < 0) return;
        waking++;
        if (waking == SPEAKS) says(p, NOBODY, FIRST.voice, "Are you real?");
        if (waking == SPEAKS + 46) says(p, NOBODY, FIRST.voice, "Knock if you're real.");
        if (answered < 0) {
            if (waking > SPEAKS + 60 && waking % 60 == 0) tell(p, "knock");
            return;
        }
        // Round the room from their left, each from where they are, until there is nobody left to.
        int n = answered++ - 26, i = n / ANSWERS;
        if (n >= 0 && n % ANSWERS == 0 && i < Sleeper.values().length) knock(run, Vec3.atCenterOf(pod(run, (FIRST.ordinal() + i) % Sleeper.values().length)), .75F + .06F * (i * 5 % 7));
        int all = 26 + ANSWERS * Sleeper.values().length;
        if (answered == all + 20) { data(p.server).flag(ANSWERED, true); says(p, FIRST.said(), FIRST.voice, "That's nine of us. You're ten. I'm Cass, I'm next to you."); }
        if (answered == all + 110) says(p, FIRST.said(), FIRST.voice, "Ours are frozen shut. Yours hasn't had time. Hit it again, and mean it.");
        if (answered > all + 130 && answered % 60 == 0) tell(p, "door");
    }
    private static void out(Run run, ServerPlayer p) {
        BlockPos base = pod(run, THEIRS);
        data(p.server).flag(OUT, true);
        waking = -1;
        Sealed.working(() -> CryoChamberBlock.setOpen(run.level, base, true));
        run.level.playSound(null, base, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1, .6F);
        run.level.playSound(null, base, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.4F, .6F);
        run.level.sendParticles(ParticleTypes.SNOWFLAKE, base.getX() + .5, base.getY() + 1.2, base.getZ() + .5, 40, .4, .7, .4, .05);
        says(p, Sleeper.PRU.said(), Sleeper.PRU.voice, "One of us is out. One of us is out!");
        says(p, FIRST.said(), FIRST.voice, "Sh. There's something upstairs. And your lot have only just come in at the door. Listen.");
    }

    // ------------------------------------------------------------------
    // The light, and the iron
    // ------------------------------------------------------------------

    /** How much light is on {@code p} from the lamp, 0 to 1: what {@link Daylight} asks. Any of the glass in the middle of a floor lets it down. */
    public static double light(ServerPlayer p) {
        Run run = Dungeons.run(Lighthouse.NAME);
        if (run == null || run.level != p.level()) return 0;
        Vec3 at = p.position().subtract(Vec3.atLowerCornerOf(run.corner));
        if (at.y < 0 || at.y > LAMP || Math.hypot(at.x - MX, at.z - MZ) > SHAFT + .5) return 0;
        return at.y >= GROUND + 1 ? 1 : strength(Lighthouse.turned(run));
    }
    /** What {@code mirrors} of the house send down into the cellar. */
    public static double strength(int mirrors) { return mirrors <= 0 ? 0 : .3 + .7 * mirrors / LighthouseGeometry.HOUSE.length; }

    /** As the light grows they are told what it is, by whoever can see it. */
    private static void light(Run run, ServerPlayer p) {
        int now = Lighthouse.turned(run);
        if (light < 0) light = data(p.server).flag(OUT) && now > 0 ? now : 0;
        if (now <= light) { light = now; return; }
        light = now;
        run.level.playSound(null, p.getX(), p.getY() + 4, p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.6F, .7F + .15F * now);
        if (now == 1) {
            says(p, Sleeper.MARGUERITE.said(), Sleeper.MARGUERITE.voice, "Oh. Look at that. I'd forgotten I had hands.");
            says(p, Sleeper.BARNEY.said(), Sleeper.BARNEY.voice, "That's them up there! They've turned one round! Go and stand in it!");
        }
        tell(p, now == 1 ? "light" : "more");
    }

    /** Whether the iron over cellar floor {@code i} is still there. */
    public static boolean plated(Run run, int i) { return !data(run.level.getServer()).flag(BURNED + i) || !Reborn.on(run.level.getServer()); }

    /** {@code p} heats the plate over floor {@code i} as far as {@code to}: whether it takes it. */
    public static boolean burns(Run run, int i, @Nullable ServerPlayer p, float to) {
        MinecraftServer server = run.level.getServer();
        if (p == null || !kept(server) || !Lighthouse.under(run, p.position())) return false;
        // Each is thicker than the last: a mirror's worth of light more for it.
        if (Lighthouse.turned(run) <= i) { tell(p, "cold"); return false; }
        List<BlockPos> plate = run.marked("burn:" + i);
        run.level.sendParticles(ParticleTypes.LAVA, plate.getFirst().getX() + 1.5, plate.getFirst().getY() - .1, plate.getFirst().getZ() + 1.5, 6, .8, .05, .8, 0);
        if (to < NOTCHES) return true;
        opens(run, i);
        if (i == 0) says(p, FIRST.said(), FIRST.voice, FIRST.line);
        tell(p, i == CELLAR.length - 1 ? "through_last" : "through");
        return true;
    }
    /** The iron over cellar floor {@code i} is gone, and there is a ladder through where it was. */
    private static void opens(Run run, int i) {
        data(run.level.getServer()).flag(BURNED + i, true);
        List<BlockPos> plate = run.marked("burn:" + i);
        Sealed.working(() -> {
            for (BlockPos at : plate) { run.level.levelEvent(2001, at, Block.getId(run.level.getBlockState(at))); run.level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL); }
            // The ladder they shut it over comes out where it always did.
            BlockPos rung = run.marked("rung:" + i).getFirst();
            BlockState ladder = run.level.getBlockState(rung);
            if (ladder.getBlock() instanceof LadderBlock) run.level.setBlock(rung.above(), ladder, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        run.level.playSound(null, plate.getFirst(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.6F, .5F);
        run.level.playSound(null, plate.getFirst(), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.6F, .6F);
    }

    /** Whoever was under it is up in the hall: from here on they are one of the others. */
    private static void up(Run run, ServerPlayer p) {
        RebornData d = data(p.server);
        d.flag(HELD + p.getUUID(), false);
        d.flag(UP, true);
        waking = taking = -1;
        gone();
        for (ServerPlayer q : run.inside()) q.displayClientMessage(Component.translatable("dungeon.heroesevolved.lighthouse.up", p.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
    }

    // ------------------------------------------------------------------
    // What else is down there
    // ------------------------------------------------------------------

    private static void fights(Run run, ServerPlayer p) {
        FOES.removeIf(e -> e.isRemoved() || !e.isAlive());
        int floor = (p.blockPosition().getY() - run.corner.getY()) / DEEP_RISE;
        for (EndbornEntity e : FOES) if (e.getTarget() == null && p.isAlive()) e.setTarget(p);
        if (floor <= 0 || floor >= CELLAR.length || woke[floor]) return;
        woke[floor] = true;
        List<BlockPos> at = run.marked(floor == 1 ? "spawn:store" : "spawn:works");
        // One of them alone, with nobody to help: two at a time is plenty.
        for (int i = 0; i < 2; i++) {
            EndbornEntity e = Fought.endborn(run, at.get(i % at.size()), floor == 2 && i == 0 ? EndbornEntity.Kind.HAULER : EndbornEntity.Kind.STRIDER, false, p);
            if (e != null) FOES.add(e);
        }
        tell(p, floor == 1 ? "store" : "works");
    }
    private static void gone() {
        for (EndbornEntity e : List.copyOf(FOES)) e.discard();
        FOES.clear();
        java.util.Arrays.fill(woke, false);
    }

    /** The keeper is gone: every pod in the cellar opens, and the nine of them go home by themselves ({@link CountedIn} is how that goes). */
    public static void beaten(Run run) {
        MinecraftServer server = run.level.getServer();
        gone();
        Sealed.working(() -> {
            for (int i = 0; i <= THEIRS; i++) {
                BlockPos base = pod(run, i);
                if (!run.level.isLoaded(base)) continue;
                for (var body : PodSleepers.in(run.level, base)) body.discard();
                CryoChamberBlock.setOpen(run.level, base, true);
            }
        });
        if (Reborn.at(server, Beat.TAKEN)) Reborn.go(server, Beat.MORNING);
    }

    /** It is built whole again: the iron is back, and whoever it had is still in it. */
    public static void built(Run run) {
        RebornData d = data(run.level.getServer());
        d.unflag(BURNED);
        light = -1;
        gone();
        for (int i = 0; i <= THEIRS; i++) for (var body : PodSleepers.in(run.level, pod(run, i))) body.discard();
    }

    // ------------------------------------------------------------------
    // Knocking
    // ------------------------------------------------------------------

    private static void knock(Run run, Vec3 at, float pitch) {
        run.level.playSound(null, at.x, at.y, at.z, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.PLAYERS, .55F, pitch + .35F);
        run.level.playSound(null, at.x, at.y, at.z, SoundEvents.NETHERITE_BLOCK_HIT, SoundSource.PLAYERS, 1.2F, pitch);
    }

    /** A hand on anything down here is a knock, and on the pods it is a question. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hand(PlayerInteractEvent.RightClickBlock event) {
        Run run = Dungeons.run(Lighthouse.NAME);
        if (run == null || event.getLevel() != run.level && !event.getLevel().isClientSide()) return;
        Sealed.Area area = Sealed.at(event.getLevel(), event.getPos());
        if (area == null || !area.name().equals(Lighthouse.NAME)) return;
        boolean pod = event.getLevel().getBlockState(event.getPos()).getBlock() instanceof CryoChamberBlock;
        if (pod) { event.setCanceled(true); event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide())); }
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isSpectator() || event.getHand() != InteractionHand.MAIN_HAND || !kept(p.server)) return;
        touches(run, p, event.getPos(), pod);
    }
    /** (A pod from inside, or anything too near to be aimed at.) */
    @SubscribeEvent
    public static void empty(PlayerInteractEvent.RightClickItem event) {
        Run run = Dungeons.run(Lighthouse.NAME);
        if (run != null && event.getEntity() instanceof ServerPlayer p && p.getUUID().equals(held(p.server)) && waking >= 0 && Lighthouse.under(run, p.position())) touches(run, p, p.blockPosition(), true);
    }

    static void touches(Run run, ServerPlayer p, BlockPos on, boolean pod) {
        long now = run.level.getGameTime();
        if (now - KNOCKED.getOrDefault(p.getUUID(), -1000L) < 8) return;
        KNOCKED.put(p.getUUID(), now);
        boolean under = Lighthouse.under(run, p.position());
        if (under && p.getUUID().equals(held(p.server)) && waking >= 0) {
            knock(run, Vec3.atCenterOf(on), 1);
            p.swing(InteractionHand.MAIN_HAND, true);
            if (answered < 0) { if (waking > SPEAKS) answered = 0; }
            else if (answered > 26 + ANSWERS * Sleeper.values().length + 60) out(run, p);
            return;
        }
        if (under) {
            if (pod) for (int i = 0; i < Sleeper.values().length; i++) if (pod(run, i).equals(on) || pod(run, i).above().equals(on)) {
                Sleeper s = Sleeper.values()[i];
                says(p, s.said(), s.voice, i == FIRST.ordinal() && data(p.server).flag(UP) ? "You came back down. Nobody comes back down." : s.line);
                return;
            }
            if (!p.getMainHandItem().isEmpty()) return;
            knock(run, Vec3.atCenterOf(on), 1);
            if (data(p.server).flag(UP)) return;
            // Heard on whichever floor they have got to.
            Vec3 there = run.world(MX, HOUSE[Math.min(run.open(), HOUSE.length - 1)] + .5, MZ);
            run.level.playSound(null, there.x, there.y, there.z, SoundEvents.NETHERITE_BLOCK_HIT, SoundSource.PLAYERS, LOUD, .7F);
            for (ServerPlayer q : run.inside()) if (q != p) { tell(q, heard ? "heard" : "heard_first"); }
            heard = heard || !run.inside().isEmpty();
            return;
        }
        BlockPos cell = on.subtract(run.corner);
        ServerPlayer below = there(p.server);
        if (below == null || !p.getMainHandItem().isEmpty() || Math.hypot(cell.getX() - CX, cell.getZ() - CZ) > SHAFT + 1) return;
        knock(run, Vec3.atCenterOf(on), 1);
        run.level.playSound(null, below.getX(), below.getY() + 6, below.getZ(), SoundEvents.NETHERITE_BLOCK_HIT, SoundSource.PLAYERS, 2, .7F);
        tell(below, "answered");
    }

    // ------------------------------------------------------------------

    private static void says(ServerPlayer p, Component who, int voice, String line) { Speech.voice(p, who, voice, Component.literal(line), false); }
    private static void tell(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable("dungeon.heroesevolved.lighthouse." + key, Component.keybind("key.use")).withStyle(ChatFormatting.AQUA), true);
    }

    /** For the console, and only once the night is over: it takes whoever has Sunborn; and with somebody under it, all the iron over them is gone and they are up with the others. */
    static String skip(MinecraftServer server) {
        Run run = Dungeons.run(Lighthouse.NAME);
        if (run == null) return "No lighthouse stands in this world yet: it is built out past the town, within a minute or two of the night he comes.";
        if (data(server).flag(UP)) return "Whoever was under it is up with the others already. Its rooms are on the Dungeons row.";
        if (held(server) == null) {
            ServerPlayer p = next(server);
            if (p == null) return "Nobody here has Sunborn (or whoever has isn't in Survival), so it takes nobody.";
            takes(p);
            return p.getGameProfile().getName() + " is under the lighthouse.";
        }
        ServerPlayer p = there(server);
        if (p == null) return "Whoever it has isn't on the server.";
        for (int i = 0; i < CELLAR.length; i++) if (!data(server).flag(BURNED + i)) opens(run, i);
        data(server).flag(OUT, true);
        stands(run, p);
        up(run, p);
        return p.getGameProfile().getName() + " is up in the hall with the others.";
    }
    private static void stands(Run run, ServerPlayer p) {
        Vec3 in = Lighthouse.inside(run);
        run.level.getChunk(BlockPos.containing(in));
        KeepOut.put(run.level, p, in, -90, Vec3.ZERO);
        Dungeons.rightly(p, p.position());
    }
    /** The story has been put to {@code beat} by hand. Before that night nobody has been taken; after it nobody is still under there. */
    static void to(MinecraftServer server, Beat beat) {
        taking = waking = answered = light = -1;
        heard = false;
        KNOCKED.clear();
        gone();
        Run run = Dungeons.run(Lighthouse.NAME);
        if (beat.from(Beat.MORNING)) {
            if (run != null) for (ServerPlayer p : run.inside()) if (Lighthouse.under(run, p.position())) stands(run, p);
            return;
        }
        data(server).unflag(FLAGS);
        if (run != null) Dungeons.reset(run);
    }

    static String describe(MinecraftServer server) {
        ServerPlayer p = there(server);
        if (held(server) == null) return data(server).flag(UP) ? "whoever was under it is up with the others" : "it has nobody";
        int n = 0;
        for (int i = 0; i < CELLAR.length; i++) if (data(server).flag(BURNED + i)) n++;
        return "it has " + (p == null ? "somebody who isn't on the server" : p.getGameProfile().getName()) + (data(server).flag(OUT) ? ", out of their pod, " + n + " of " + CELLAR.length + " floors up" : ", in their pod");
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { taking = waking = answered = light = -1; heard = false; FOES.clear(); KNOCKED.clear(); java.util.Arrays.fill(woke, false); }
}
