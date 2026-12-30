package com.jayptucker.heroesevolved.story.prologue;

import com.jayptucker.heroesevolved.effects.SpeechBubble;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.bunker.BunkerBuilder;
import com.jayptucker.heroesevolved.story.bunker.BunkerData;
import com.jayptucker.heroesevolved.story.bunker.BunkerLayout;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock;
import com.jayptucker.heroesevolved.story.bunker.PodSleepers;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import com.jayptucker.heroesevolved.time.intro.city.Market;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Guynorman, a neighbour from the Odessa Arms, and his wife Theresa: the Last Day's people to care about. What the player
 * sees is in {@code docs/the-last-day.md}.
 * <ol>
 *   <li><b>The evening.</b> He's inside the City Market at the end of an aisle by the checkout. The thread of light leads to
 *   the spot in front of him ({@link #stage}); when someone gets there, everyone is brought to it, facing him, and they
 *   talk with him together in the dialogue box ({@link Dialogue#group}): how they've been, Theresa up the street, twelve
 *   years married. Once everyone has their groceries he starts telling them about the fireworks Theresa was promised.</li>
 *   <li><b>The rumble.</b> The light comes as that line's dash is typed ({@link #cutOff}): "What was that??", Theresa's out
 *   there, and he makes for the door; the wave comes as they step out ({@link PrologueTimeline#lookedAt}).</li>
 *   <li><b>Under the slab.</b> The wave brings the market's front down on him, his legs under stone nobody can lift. He
 *   calls them over, and begs them to find Theresa ({@link #pleaStage}).</li>
 *   <li><b>Theresa.</b> She's dead under the facade's stone up the avenue. Whoever finds her is told so; on the way back to
 *   him, Sylar may take one of them ({@link LastDaySnatch}). Back at the slab he asks if they found her.</li>
 *   <li><b>Freed.</b> The stone won't move by hand; Peter comes once the fight is over and throws it off him with his
 *   power ({@link #free}, timed by {@link LastDayBreach}). He can't walk: carried through Peter's breach into the bunker,
 *   he's laid in the stasis hall, and sealed in a pod with everyone else ({@link #seal}). A hundred and three years later
 *   his pod stands open: he woke first, and took one of them into the Helix Ward.</li>
 * </ol>
 * Words said face to face go in the dialogue box; words called out are bubbles over his head. The actors move on the
 * shared rig ({@code story/actor/ActorMotion}).
 */
final class LastDayFamily {
    /** The replies to "Doing all right?" (also {@code /lastday reply}). */
    static final String[] REPLIES = {"Doing great, thanks!", "Long day.", "Honestly? Not great."};
    /** The story he never finishes: the light comes as its dash is typed. */
    static final String FIREWORKS = "Theresa's been on about the fireworks all week. Somebody told her there'd be fireworks over the plaza "
            + "tonight, and now she won't stop—";
    /** His voice in the box: the pitch of the typing blips, in hundredths. */
    static final int GUY_VOICE = 82;
    /** How close someone comes for a word face to face; how far he calls out across the store. */
    static final double TALK_REACH = 3.5, CALL_REACH = 14;
    /**
     * How far his conversations reach for whoever lagged behind (they're brought before him for it): the market and its
     * street. Never further: with friends playing, it once pulled someone out of their flat in the Arms (85 blocks off) the
     * moment a friend reached him, and after the wave pulled people away from someone they were digging out. Asking after
     * Theresa reaches only whoever is with him ({@link #CALL_REACH}); the others carry on.
     */
    static final double GATHER = 40;
    /** After a group walks out on his hello, how long before he calls them back over himself (ticks of the evening). */
    static final int RESUME = 300;
    /** How far in front of him everyone stands to talk with him. */
    static final double STAGE = 3.2;
    /** Up the avenue, where Theresa is and the light is. */
    static final Vec3 UP_THE_AVENUE = new Vec3(4.5, CityGrid.STREET_Y + 3, -60);

    /**
     * If nobody is with him when the light comes, the beats go out loud, in ticks from it: how long after the fireworks
     * line the light cuts it off; flinch, "What was that??", "Theresa's out there", for the door.
     */
    static final int CUT_OFF = 34, FLINCH = 32, WHAT = 46, OUT_THERE = 100, FOR_THE_DOOR = 118;
    /** However the talk goes, he's out of the door by then. */
    static final int HEAD_OUT_BY = 330;

    StoryActorEntity guy, theresa;
    /** Where he browses (inside, at the end of an aisle), the door he goes out of, and where he lies under the slab. */
    final Vec3 browse, door, pinned;
    /** Which way he faces to look over the shelves. */
    final float browseYaw;
    /** Where Theresa lies (her head). */
    final Vec3 mother;
    /** The stone on him (nobody can move it by hand) and on her. */
    final Set<BlockPos> slab = new LinkedHashSet<>(), stone = new LinkedHashSet<>();
    /** The paving the stone on him replaced, put back when it's lifted. */
    private final java.util.Map<BlockPos, BlockState> under = new java.util.HashMap<>();

    /**
     * The evening clock tick he started talking (-1 until he has), the reply (-1, or 0 to 2, or 3 for none), when the
     * fireworks line showed and how long after it the light comes, when everyone had shopped, and the last clock seen.
     */
    int greetedAt = -1, choice = -1, firesAt = -1, cutOff = CUT_OFF, shoppedAt = -1, clock;
    String chooser;
    boolean called, asked, talked;
    /** After the light. */
    boolean flinched, alarmHeard, inChat, headedOut, buried, theresaDown, pleaded, begged, theresaSeen, told, freed, saved, triedSlab;
    /**
     * The talk at the slab where he learns Theresa is gone is over ({@code told} is set as it begins). Peter is sent for
     * only after this: he once came as it began, and his box cut Guynorman off two lines in.
     */
    boolean mourned;
    /** He has begun the story the light cuts off: the evening is nearly over, and nobody new joins it. */
    boolean telling;
    /**
     * A group's leader walked out of a talk with him (it ended for everyone): he doesn't start it again by himself when
     * someone stands near; a right-click on him does. In the evening he calls them over again only from
     * {@link #resumeAt} on.
     */
    boolean clickToTalk;
    int resumeAt = -1;
    int calls, nextCall = -1, nextPlea = -1, nextMourn = -1, guyPod = -1, now;
    /** Whoever has him in their arms. */
    UUID carrier;
    /** Whoever carried him into the hall (null if Peter sent him through): his pod is beside theirs. */
    UUID broughtBy;
    private final LastDayDamage damage;

    private LastDayFamily(LastDayDamage damage, Vec3 browse, float browseYaw, Vec3 door, Vec3 pinned, Vec3 mother) {
        this.damage = damage;
        this.browse = browse; this.browseYaw = browseYaw; this.door = door; this.pinned = pinned; this.mother = mother;
    }

    // ------------------------------------------------------------------
    // Where they are
    // ------------------------------------------------------------------

    /** The market's door on the avenue nearest its middle, or its middle if the city has none there. */
    static BlockPos marketDoor(ServerLevel city) {
        BlockPos best = null;
        Vec3 front = Market.front();
        for (BlockPos pos : Market.doors(city))
            if (pos.getX() == Market.X0 && (best == null || Math.abs(pos.getZ() + .5 - front.z) < Math.abs(best.getZ() + .5 - front.z))) best = pos;
        return best != null ? best : BlockPos.containing(Market.X0, CityGrid.STREET_Y + 1, front.z);
    }

    /**
     * A run of {@code length} cells along the sidewalk at column {@code x}, starting at {@code z} (or as near as there is
     * one): clear of lamp posts, benches and produce, on something solid. Returns the first cell's z.
     */
    static int run(ServerLevel city, int x, int z, int length, int dir) {
        for (int r = 0; r <= 8; r++)
            for (int sign : new int[] {1, -1}) {
                int from = z + r * sign * dir;
                boolean ok = true;
                for (int k = 0; k < length && ok; k++) {
                    BlockPos feet = new BlockPos(x, CityGrid.STREET_Y + 1, from + k * dir);
                    ok = clear(city, feet) && clear(city, feet.above()) && sturdy(city, feet.below());
                }
                if (ok) return from;
            }
        return z;
    }

    /**
     * Where he can lie along the sidewalk at column {@code x} near {@code z}: three cells clear for him and his slab, and
     * the curb beside him and the cell past his head open too, so no street tree or lamp post hides him from the road.
     */
    static int lyingRun(ServerLevel city, int x, int z) {
        for (int r = 0; r <= 8; r++)
            for (int sign : new int[] {1, -1}) {
                int from = z + r * sign;
                boolean ok = true;
                for (int k = 0; k < 3 && ok; k++) {
                    BlockPos feet = new BlockPos(x, CityGrid.STREET_Y + 1, from + k);
                    ok = clear(city, feet) && clear(city, feet.above()) && sturdy(city, feet.below());
                }
                for (int k = -1; k < 3 && ok; k++) {
                    BlockPos curb = new BlockPos(x - 1, CityGrid.STREET_Y + 1, from + k);
                    ok = clear(city, curb) && clear(city, curb.above()) && clear(city, curb.above(2));
                }
                BlockPos past = new BlockPos(x, CityGrid.STREET_Y + 1, from - 1);
                if (ok && clear(city, past) && clear(city, past.above())) return from;
            }
        return run(city, x, z, 3, 1);
    }

    /** Where Theresa can lie on the west sidewalk near {@code z}: two cells for her and one past her feet, the curb open. */
    static int motherRow(ServerLevel city, int z) {
        for (int r = 0; r <= 8; r++)
            for (int sign : new int[] {1, -1}) {
                int from = z + r * sign;
                boolean ok = true;
                for (int k = 0; k < 3 && ok; k++) {
                    BlockPos feet = new BlockPos(-2, CityGrid.STREET_Y + 1, from + k);
                    ok = clear(city, feet) && clear(city, feet.above()) && sturdy(city, feet.below());
                }
                BlockPos curb = new BlockPos(-1, CityGrid.STREET_Y + 1, from);
                if (ok && clear(city, curb) && clear(city, curb.above()) && sturdy(city, curb.below())) return from;
            }
        return z;
    }

    private static boolean clear(ServerLevel city, BlockPos pos) {
        BlockState state = city.getBlockState(pos);
        return state.isAir() || state.canBeReplaced();
    }

    private static boolean sturdy(ServerLevel city, BlockPos pos) {
        BlockState state = city.getBlockState(pos);
        return !state.isAir() && !state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    /**
     * Where he browses: inside, at the mouth of the first aisle between the door and the checkout counter, on the strip the
     * thread of light leads everyone along.
     */
    static Vec3 aisle(ServerLevel city) {
        // The aisles' shelves run east from X0 + 3 every fourth row from Z0 + 4; the strip along the front is open.
        for (int row : new int[] {Market.Z0 + 6, Market.Z0 + 5, Market.Z0 + 7, Market.Z0 + 10, Market.Z0 + 9})
            for (int x : new int[] {Market.X0 + 2, Market.X0 + 1}) {
                BlockPos feet = new BlockPos(x, CityGrid.STREET_Y + 1, row);
                if (clear(city, feet) && clear(city, feet.above()) && sturdy(city, feet.below())) return new Vec3(x + .5, CityGrid.STREET_Y + 1, row + .5);
            }
        return new Vec3(Market.X0 + 5.5, CityGrid.STREET_Y + 1, Market.Z0 + 6.5);
    }

    /** Puts him in the market for the evening, and works out every place the day will need. */
    static LastDayFamily start(ServerLevel city, LastDayDamage damage, String tag) {
        BlockPos door = marketDoor(city);
        int x = 9, z = door.getZ();
        // Browsing inside, facing down the aisle (east); under the slab two steps south of the door, lying along the
        // sidewalk with his feet to the south, so the door and the curb stay open.
        Vec3 browse = aisle(city);
        int lie = lyingRun(city, x, z + 2);
        Vec3 pinned = new Vec3(x + .5, CityGrid.STREET_Y + 1, lie + .5);
        // Theresa, a block and a half up the avenue toward the plaza, on the west sidewalk opposite the crash.
        int mz = motherRow(city, 13);
        Vec3 mother = new Vec3(-1.5, CityGrid.STREET_Y + 1, mz + .5);
        // The sidewalks are bottom slabs: everyone stands on what is really under them, not a block above the road.
        LastDayFamily family = new LastDayFamily(damage, onFloor(city, browse), -90, onFloor(city, pinned),
                onFloor(city, pinned), onFloor(city, mother));
        family.guy = StoryActorEntity.spawn(city, Role.GUYNORMAN, family.browse, family.browseYaw, tag);
        return family;
    }

    /** {@code at} with its height on top of whatever is really under it (a slab's half, a full block's top). */
    static Vec3 onFloor(ServerLevel city, Vec3 at) {
        BlockPos feet = BlockPos.containing(at);
        for (BlockPos pos : new BlockPos[] {feet, feet.below()}) {
            var shape = city.getBlockState(pos).getCollisionShape(city, pos);
            if (!shape.isEmpty() && shape.max(net.minecraft.core.Direction.Axis.Y) <= 1) return new Vec3(at.x, pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), at.z);
        }
        return at;
    }

    /** Where everyone stands to talk with him in the store: a few steps in front of him, down the aisle. */
    Vec3 stage() {
        float yaw = browseYaw * Mth.DEG_TO_RAD;
        return browse.add(-Math.sin(yaw) * STAGE, 0, Math.cos(yaw) * STAGE);
    }

    /** Where everyone stands to talk with him under the slab: out on the road beside his head. */
    Vec3 pleaStage() { return new Vec3(pinned.x - 2.4, pinned.y, pinned.z - 0.4); }

    // ------------------------------------------------------------------
    // Talking with everyone
    // ------------------------------------------------------------------

    /**
     * Everyone who can be brought into a conversation with him now: not knocked down, not already talking, not hanging in
     * Sylar's grip, not underground.
     */
    private static List<ServerPlayer> group(List<ServerPlayer> members, Predicate<ServerPlayer> down, Vec3 near, double reach) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : members)
            if (!down.test(p) && Dialogue.of(p) == null && !PrologueService.held(p) && p.getY() > CityGrid.STREET_Y - 3
                    && p.position().distanceToSqr(near) < reach * reach) out.add(p);
        return out;
    }

    /**
     * Everyone in the conversation stands on the same spot, facing him (their boxes hide each other: they see through one
     * another), so whoever lagged behind is in it too.
     */
    private static void gather(List<ServerPlayer> group, Vec3 spot, Vec3 faceAt) {
        Vec3 d = faceAt.subtract(spot.add(0, 1.62, 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        for (ServerPlayer p : group) {
            if (EntityCarryService.isCarrying(p) || p.isPassenger()) continue;
            p.teleportTo(p.serverLevel(), spot.x, spot.y, spot.z, yaw, pitch);
            p.absMoveTo(spot.x, spot.y, spot.z, yaw, pitch);
            p.setDeltaMovement(Vec3.ZERO);
        }
    }

    /**
     * A conversation with him, face to face, for {@code lead} and everyone else in {@code members} within {@code reach} of
     * him, all on {@code spot}.
     */
    private Dialogue.Talk talkWith(ServerPlayer lead, List<ServerPlayer> members, Predicate<ServerPlayer> down, Vec3 spot, double reach,
                                   Dialogue.Script script, Runnable onEnd) {
        List<ServerPlayer> everyone = group(members, down, guy.position(), reach);
        if (!everyone.contains(lead)) everyone.addFirst(lead);
        gather(everyone, spot, guy.getEyePosition());
        guy.face(spot.add(0, 1.6, 0));
        return Dialogue.group(lead, everyone, guy, name(), GUY_VOICE, script, onEnd);
    }

    private static final Predicate<ServerPlayer> UP = p -> false;

    // ------------------------------------------------------------------
    // The evening
    // ------------------------------------------------------------------

    /**
     * The evening, every tick: he calls out to whoever comes in, talks with everyone once someone comes up to him, and once
     * everyone has their groceries tells them about the fireworks. {@code shopped}: whether a member has been to the
     * checkout.
     */
    void evening(ServerLevel city, int clock, List<ServerPlayer> members, Predicate<ServerPlayer> shopped) {
        this.clock = clock;
        calls(city);
        StoryActorEntity g = guy;
        if (g == null || g.isRemoved() || Dialogue.with(g) != null) return;
        ServerPlayer coming = nearestInside(members, g.position(), CALL_REACH);
        if (!called) {
            if (coming == null) return;
            // Whoever comes in the door: a wave and a call across the store.
            called = true;
            g.face(coming.getEyePosition());
            g.pose(Pose.WAVE);
            say(members, g, "Hey! Over here, neighbor!", false);
            return;
        }
        boolean all = !members.isEmpty() && members.stream().allMatch(shopped);
        if (all && shoppedAt < 0) shoppedAt = clock;
        if (!talked) {
            ServerPlayer close = clickToTalk ? null : free(members, stage(), 1.6);
            if (close == null && !clickToTalk) close = free(members, g.position(), TALK_REACH);
            if (close != null) { greet(close, members); return; }
            if (coming != null && clock % 10 == 0) g.face(coming.getEyePosition());
            // Everyone has their groceries and still nobody has come over: he calls them to him.
            if (all && clock - shoppedAt >= 60 && clock >= resumeAt && coming != null) greet(coming, members);
            return;
        }
        if (!all || firesAt >= 0) return;
        if (clock - shoppedAt < 40) return;
        // The story he never finishes, to everyone.
        if (coming == null) {
            // Everyone's gone out: he calls it after them, and the light cuts it off there.
            if (clock - shoppedAt >= 300) {
                telling = true;
                firesAt = clock;
                cutOff = CUT_OFF;
                say(members, g, FIREWORKS, false);
            }
            return;
        }
        fireworks(coming, members);
    }

    /** The first conversation: hello, how have you been, Theresa up the street, and the groceries. */
    private void greet(ServerPlayer p, List<ServerPlayer> members) {
        StoryActorEntity g = guy;
        greetedAt = clock;
        called = true;
        clickToTalk = false;
        g.getNavigation().stop();
        String name = p.getGameProfile().getName();
        Dialogue.Script s = new Dialogue.Script()
                .say("Well, look who it is! " + name + "! I thought that was you.", () -> g.pose(Pose.WAVE))
                .say("Haven't seen you around the Arms all week. Theresa was starting to think you'd moved out on us.", () -> g.pose(Pose.TALK))
                .ask("So how've you been? Doing all right?", () -> asked = true,
                        Dialogue.option(REPLIES[0], b -> { answered(p, 0); b
                                .say("Good! Good. Somebody around here ought to be.")
                                .say("Me, I'm just glad to be out of the house for once."); }),
                        Dialogue.option(REPLIES[1], b -> { answered(p, 1); b
                                .say("Tell me about it. Feels like the whole city's been holding its breath all afternoon.")
                                .say("Dogs barking at nothing. Not a bird anywhere. You notice that?"); }),
                        Dialogue.option(REPLIES[2], b -> { answered(p, 2); b
                                .say("Yeah? ...Well, hey.", () -> g.pose(Pose.IDLE))
                                .say("Whatever it is, it'll keep till tomorrow. It always does. That's what Theresa says, anyway.", () -> g.pose(Pose.TALK)); }))
                .say("Theresa and I took the day off. A whole day, just the two of us, if you can believe it.", () -> g.pose(Pose.TALK))
                .say("She's just up the street. Spotted a flower stall and that was the end of that.", () -> {
                    g.pose(Pose.POINT);
                    g.face(UP_THE_AVENUE);
                })
                .ask("Twelve years next month. Twelve! Where does it go?", () -> { g.pose(Pose.TALK); g.face(stage().add(0, 1.6, 0)); },
                        Dialogue.option("Tell Theresa I said hi.", b -> b
                                .say("Ha! I will. She'll want to know when you're coming over for dinner. You still owe us one.")),
                        Dialogue.option("Sounds like a perfect day.", b -> b
                                .say("It has been. It really has. Haven't had one like it in a long time.")))
                .say("Anyway, I'm on milk duty. Go on, grab your things. I'll catch you at the counter.", () -> g.pose(Pose.IDLE));
        talkWith(p, members, UP, stage(), GATHER, s, () -> {
            talked = true;
            if (flinched) alarmHeard = true;
            if (choice < 0) choice = 3;
            if (!g.isRemoved() && !flinched) { g.pose(Pose.IDLE); browse(g); }
        }).again(() -> {
            // Their leader walked out on his hello: it's as if it never began, until someone right-clicks him.
            if (flinched || g.isRemoved()) return false;
            talked = asked = false;
            choice = -1;
            chooser = null;
            greetedAt = -1;
            waitForClick();
            return true;
        });
    }

    /** After a walk-out, a talk starts again on a right-click, and in the evening he calls them over only later. */
    private void waitForClick() {
        clickToTalk = true;
        resumeAt = clock + RESUME;
    }

    /** {@code p} (or whoever leads the talk by now) answered "Doing all right?" with reply {@code k}. */
    private void answered(ServerPlayer p, int k) {
        choice = k;
        Dialogue.Talk talk = guy == null ? null : Dialogue.with(guy);
        chooser = (talk != null ? talk.player : p).getGameProfile().getName();
    }

    /** Back to the shelves. */
    private void browse(StoryActorEntity g) {
        float yaw = browseYaw * Mth.DEG_TO_RAD;
        g.face(g.position().add(-Math.sin(yaw) * 4, 1.4, Math.cos(yaw) * 4));
    }

    /**
     * The second conversation, once they have their groceries: the story he never finishes. The light comes as the
     * fireworks line's dash is typed (its last page can't be clicked past).
     */
    private void fireworks(ServerPlayer p, List<ServerPlayer> members) {
        StoryActorEntity g = guy;
        telling = true;
        g.getNavigation().stop();
        Dialogue.Script s = new Dialogue.Script()
                .say("Oranges! Good call. Theresa won't eat anything else this week.", () -> g.pose(Pose.TALK))
                .say("Oh, hey, before I forget. You doing anything tonight?")
                .hold(FIREWORKS, () -> {
                    firesAt = clock;
                    // So the floor shakes as the dash appears.
                    cutOff = Math.max(0, DialogueTiming.ticks(FIREWORKS) - FLINCH);
                }, 0, false);
        talkWith(p, members, UP, stage(), GATHER, s, () -> {
            // Left before he got to it: the light comes all the same.
            if (firesAt < 0) { firesAt = clock; cutOff = 10; }
            // Left while he was telling them what that was: he goes all the same.
            if (flinched) alarmHeard = true;
        });
    }

    /** {@code /lastday reply}: picks a reply to his question, for anyone he's asking. True if it was taken. */
    boolean reply(ServerPlayer player, int pick) {
        Dialogue.Talk talk = Dialogue.of(player);
        if (talk == null || talk.speaker != guy || !talk.asking()) return false;
        return Dialogue.choose(player, pick - 1);
    }

    /** Someone right-clicks him: a word face to face, if there's one to have. True if a conversation began. */
    boolean talk(ServerPlayer player, net.minecraft.world.entity.Entity target, List<ServerPlayer> members, Predicate<ServerPlayer> down,
                 boolean lit) {
        if (Dialogue.of(player) != null || target != guy || guy == null || Dialogue.with(guy) != null) return false;
        if (!lit && !talked) { greet(player, members); return true; }
        if (buried && !pleaded) { plead(player, members, down); return true; }
        if (theresaSeen && !told && !freed) { mourn(player, members, down); return true; }
        return false;
    }

    /** Whether the light should come now: he's got to the story he never finishes. */
    boolean lightDue(int clock) { return firesAt >= 0 && clock >= firesAt + cutOff; }

    // ------------------------------------------------------------------
    // The light
    // ------------------------------------------------------------------

    /** The light has come: Theresa appears where she stands up the avenue, staring at it. */
    void light(ServerLevel city, String tag) {
        if (guy != null) guy.getNavigation().stop();
        // A hello walked out on is behind them now: under the slab he talks to whoever comes, as ever.
        clickToTalk = false;
        theresa = StoryActorEntity.spawn(city, Role.THERESA, mother, 180, tag);
    }

    /**
     * Every tick of the light. {@code t}: ticks since it. {@code down}: whether a member is still on the ground after the
     * wave; {@code inside}: through the breach (or down the stair); {@code hall}: where to lay him in the stasis hall.
     */
    void tick(ServerLevel city, int t, List<ServerPlayer> members, Predicate<ServerPlayer> down, Predicate<ServerPlayer> inside,
              java.util.function.Supplier<Vec3> hall) {
        now = t;
        calls(city);
        StoryActorEntity g = guy;
        if (g != null && !g.isRemoved() && !buried) {
            if (t >= FLINCH && !flinched) {
                flinched = true;
                g.pose(Pose.STARTLE);
                g.getNavigation().stop();
                // An earthquake under the market: the floor heaves for three seconds, a long deep roll of the ground
                // (the earth splitting as a warden climbs out of it, slowed), a heavy blow under it, the shelves rattling.
                for (ServerPlayer p : members)
                    if (p.distanceToSqr(g) < 48 * 48) PacketDistributor.sendToPlayer(p, new CameraShakePayload(0.55F, 60));
                BlockPos at = g.blockPosition();
                city.playSound(null, at, SoundEvents.WARDEN_EMERGE, SoundSource.BLOCKS, 2.5F, 0.6F);
                city.playSound(null, at, SoundEvents.WARDEN_DIG, SoundSource.BLOCKS, 2.0F, 0.5F);
                com.jayptucker.heroesevolved.sounds.PowerSounds.play(city, g.position(), "phasing",
                        com.jayptucker.heroesevolved.sounds.PowerCue.HEAVY, 0.8F);
                city.playSound(null, at, SoundEvents.DECORATED_POT_SHATTER, SoundSource.BLOCKS, 0.7F, 0.7F);
                city.playSound(null, at, SoundEvents.CHAIN_FALL, SoundSource.BLOCKS, 0.8F, 0.6F);
                alarm(members);
            }
            if (inChat) {
                // Nobody was with him: he calls it out.
                if (t == WHAT) say(members, g, "What was that??", true);
                if (t == OUT_THERE) {
                    g.pose(Pose.POINT);
                    g.face(UP_THE_AVENUE);
                    say(members, g, "That came from up the street. Theresa's out there.", false);
                }
                if (t >= FOR_THE_DOOR) headOut(g, members, true);
            } else if (flinched && (alarmHeard || t >= HEAD_OUT_BY)) headOut(g, members, false);
        }
        // Buried as the wave reaches the market's front.
        if (g != null && !buried && t >= PrologueTimeline.hits(pinned.x, pinned.z)) bury(city, g);
        if (theresa != null && !theresaDown && t >= PrologueTimeline.hits(mother.x, mother.z) + 20) killed(city);
        if (g == null || g.isRemoved()) return;
        if (buried && !freed) pleas(t, members, down);
        if (begged && !theresaSeen) seek(members, down);
        if (freed && !saved) carried(members, inside, hall);
    }

    /**
     * The floor shakes: "What was that??". Whoever he was talking to hears it in the box, cutting into his story; if
     * nobody was, everyone in the store; with nobody inside, he calls it out.
     */
    private void alarm(List<ServerPlayer> members) {
        StoryActorEntity g = guy;
        Dialogue.Talk talk = Dialogue.with(g);
        ServerPlayer p = talk != null ? talk.player : nearestInside(members, g.position(), 12);
        if (p == null) { inChat = true; return; }
        Dialogue.Script s = new Dialogue.Script()
                .shout("Whoa— WHOA! What was that??", () -> g.pose(Pose.STARTLE))
                .say("That came from up the street. Did you feel that? The whole floor...", () -> g.face(UP_THE_AVENUE))
                .say("Theresa... Theresa's out there. She's right up there.", () -> g.pose(Pose.POINT))
                .shout("I have to go get her!", () -> g.pose(Pose.IDLE))
                .then(() -> alarmHeard = true);
        if (talk != null) Dialogue.interrupt(talk, s);
        else {
            List<ServerPlayer> inStore = new ArrayList<>();
            for (ServerPlayer m : members) if (Market.inside(m.position())) inStore.add(m);
            talkWith(p, inStore, UP, stage(), GATHER, s, () -> alarmHeard = true);
        }
    }

    /** He makes for the door to go and find her. */
    private void headOut(StoryActorEntity g, List<ServerPlayer> members, boolean aloud) {
        if (headedOut) return;
        headedOut = true;
        Dialogue.end(Dialogue.with(g));
        g.pose(Pose.IDLE);
        g.walkTo(door, 0.95);
        if (aloud) say(members, g, "I have to go get her.", false);
    }

    /** Whether he's made for the door, so whoever is still in the store goes out after him to look. */
    boolean outThere() { return headedOut; }

    /** The market's front comes down on him by the door: on his back, his legs under stone. */
    private void bury(ServerLevel city, StoryActorEntity g) {
        buried = true;
        g.getNavigation().stop();
        // Along the sidewalk, his head to the south down the clear run lyingRun found; his feet in this cell.
        g.place(pinned, LYING_SOUTH);
        g.setNoGravity(false);
        g.setPose(net.minecraft.world.entity.Pose.SLEEPING);
        g.pose(Pose.PINNED);
        BlockPos legs = BlockPos.containing(pinned);
        // A block of the market's front across his legs with a broken slab of it on top, a piece at his feet and one by
        // the curb, every one of them on the ground or on a whole block. His chest and head, a cell and two cells south,
        // stay clear: he's under it from the hips down.
        heavy(city, legs, Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), slab);
        heavy(city, legs.above(), Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), slab);
        heavy(city, legs.north(), Blocks.COBBLESTONE.defaultBlockState(), slab);
        heavy(city, legs.west(), Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), slab);
        dust(city, pinned.add(0, .5, 0.6), Blocks.STONE_BRICKS.defaultBlockState(), 70);
        city.playSound(null, legs, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 2.5F, 0.55F);
    }

    /**
     * The yaw that lays a body in the sleeping pose, with no bed, with its head to the south. Such a body pivots at its
     * feet (the entity's position) and its head lies about 1.5 blocks along {@link #headward}: the legs are in the feet's
     * own cell, the chest in the next, the head in the one after. Stone meant to pin someone goes on the feet's cell.
     */
    static final float LYING_SOUTH = 90;

    /**
     * Which way the head of a body lying with no bed points, for its body yaw: vanilla turns the standing model by the
     * yaw, 90 degrees about z (the head to the west at yaw 0), and 270 about y, so the head lies along (-cos yaw, sin yaw).
     */
    static net.minecraft.core.Direction headward(float yaw) {
        double r = Math.toRadians(yaw);
        return net.minecraft.core.Direction.getNearest(-Math.cos(r), 0, Math.sin(r));
    }

    /** She was standing under the facade when the wave came: dead under the stone, her face to the sky. */
    private void killed(ServerLevel city) {
        theresaDown = true;
        // Along the sidewalk, her head to the south down the clear run motherRow found; her feet in this cell.
        theresa.place(mother, LYING_SOUTH);
        theresa.setPose(net.minecraft.world.entity.Pose.SLEEPING);
        theresa.pose(Pose.DEAD);
        BlockPos legs = BlockPos.containing(mother);
        // Everything below her chest under the facade's stone, heaped against the building; her face left to the sky.
        heavy(city, legs, Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), stone);
        heavy(city, legs.above(), Blocks.GRAVEL.defaultBlockState(), stone);
        heavy(city, legs.west(), Blocks.STONE_BRICKS.defaultBlockState(), stone);
        heavy(city, legs.north(), Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), stone);
        heavy(city, legs.south().west(), Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), stone);
        dust(city, mother.add(0, .5, 0.6), Blocks.STONE_BRICKS.defaultBlockState(), 60);
    }

    /** Stone where there's room for it, logged so the day puts it back; never breakable ({@link #heavy(BlockPos)}). */
    private void heavy(ServerLevel city, BlockPos pos, BlockState state, Set<BlockPos> into) {
        BlockState there = city.getBlockState(pos);
        // The sidewalk is a bottom slab, and a body lies on its half: stone over the legs takes the slab's own cell, so it
        // sits on the road bed and covers them, rather than hanging half a block over the paving. What it replaced is put
        // back when Peter lifts it off.
        boolean paving = there.getBlock() instanceof SlabBlock && there.getValue(SlabBlock.TYPE) == SlabType.BOTTOM;
        if (!there.isAir() && !there.canBeReplaced() && !paving) return;
        if (paving) under.put(pos.immutable(), there);
        damage.set(city, pos, state);
        into.add(pos.immutable());
    }

    /** Whether this is stone on him or on her: nobody moves it by hand. */
    boolean heavy(BlockPos pos) { return slab.contains(pos) || stone.contains(pos); }

    /** Someone tried to dig him out: it won't move, and he tells them (once). */
    void tried(ServerPlayer player, List<ServerPlayer> members) {
        player.displayClientMessage(Component.translatable("prologue.heroesevolved.slab_heavy"), true);
        if (triedSlab || guy == null || guy.isRemoved() || freed || Dialogue.with(guy) != null) return;
        triedSlab = true;
        say(members, guy, "It's no use. Not by hand. I already tried.", true);
    }

    private static void dust(ServerLevel city, Vec3 at, BlockState state, int count) {
        city.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, count, 0.8, 0.6, 0.8, 0.12);
        city.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y, at.z, 8, 0.8, 0.4, 0.8, 0.01);
    }

    /** Under the slab, once they're up: he calls out until someone comes to him, then begs them to find Theresa. */
    private void pleas(int t, List<ServerPlayer> members, Predicate<ServerPlayer> down) {
        StoryActorEntity g = guy;
        if (Dialogue.with(g) != null) return;
        List<ServerPlayer> up = new ArrayList<>();
        for (ServerPlayer p : members) if (!down.test(p) && p.getY() > CityGrid.STREET_Y - 3) up.add(p);
        if (up.isEmpty()) return;
        if (!pleaded) {
            ServerPlayer close = clickToTalk ? null : free(up, g.position(), TALK_REACH);
            if (close != null && !EntityCarryService.isCarrying(close)) { plead(close, members, down); return; }
            if (nextCall < 0) { nextCall = t + 20; return; }
            if (t >= nextCall) {
                say(members, g, calls == 0 ? "Hey... hey! Over here! I'm stuck!" : "Help! Over here! By the market!", true);
                calls++;
                nextCall = t + 240;
            }
            return;
        }
        // Back from Theresa: he asks.
        if (theresaSeen && !told) {
            ServerPlayer close = clickToTalk ? null : free(up, g.position(), TALK_REACH);
            if (close != null && !EntityCarryService.isCarrying(close)) { mourn(close, members, down); return; }
        }
        // Still standing over him before they've looked for her: go!
        if (begged && !theresaSeen && t >= nextPlea && nearest(up, g.position(), 5) != null) {
            say(members, g, "Why are you still here? Find her! Please!", true);
            nextPlea = t + 300;
        }
        // Told: quiet, to himself.
        if (told && t >= nextMourn) {
            say(members, g, "Theresa...", false);
            nextMourn = t + 400;
        }
    }

    /** Face to face under the slab: find her. */
    private void plead(ServerPlayer p, List<ServerPlayer> members, Predicate<ServerPlayer> down) {
        pleaded = true;
        clickToTalk = false;
        Dialogue.Script s = new Dialogue.Script()
                .shout("Don't— don't try to lift it. You can't. I already tried.", null)
                .say("I can't feel my legs. It's okay. It doesn't matter. Listen to me.")
                .say("Theresa was up the avenue, toward the plaza. Right where that light was.")
                .ask("Find her. Please. Find my wife.", null,
                        Dialogue.option("I'll find her.", b -> b
                                .say("Thank you. Thank you...")
                                .say("Dark curly hair, a mustard cardigan. She'll be so scared.")
                                .say("Tell her I'm okay. Tell her I'm coming.")),
                        Dialogue.option("I'm not leaving you here.", b -> b
                                .shout("You have to! Nobody's moving this. Not by hand.", null)
                                .say("If you want to help me, find Theresa. Tell her I'm okay. Tell her I'm coming.")))
                .shout("Now GO!", null);
        talkWith(p, members, down, pleaStage(), GATHER, s, () -> {
            begged = true;
            nextPlea = now + 300;
        }).again(() -> {
            // Walked out on: he still calls for help, and pleads again when someone right-clicks him.
            if (freed) return false;
            pleaded = begged = false;
            nextCall = now + 120;
            waitForClick();
            return true;
        });
    }

    /** Back at the slab from Theresa: he asks, and he knows. */
    private void mourn(ServerPlayer p, List<ServerPlayer> members, Predicate<ServerPlayer> down) {
        told = true;
        clickToTalk = false;
        Dialogue.Script s = new Dialogue.Script()
                .say("You're back. Did you... did you find her?")
                .ask("Is she okay? Tell me she's okay.", null,
                        Dialogue.option("I'm so sorry. She's gone.", b -> b
                                .say("No. No, no, no...")
                                .say("She was just... she was just getting flowers.")
                                .say("I should have been with her. I should have gone with her.")),
                        Dialogue.option("Let's get you out of here first.", b -> b
                                .say("...She's gone. Isn't she.")
                                .say("I can see it on your face. Oh, God. Theresa...")));
        talkWith(p, members, down, pleaStage(), CALL_REACH, s, () -> { mourned = true; nextMourn = now + 300; }).again(() -> {
            // Walked out on before he knew: Peter isn't sent for yet; a right-click on him asks again.
            if (freed) return false;
            told = mourned = false;
            waitForClick();
            return true;
        });
    }

    /**
     * Up the avenue: whoever comes to Theresa finds her dead (told in the box, without a portrait). Then it's back to
     * Guynorman.
     */
    private void seek(List<ServerPlayer> members, Predicate<ServerPlayer> down) {
        if (theresa == null || !theresaDown) return;
        for (ServerPlayer p : members) {
            if (down.test(p) || Dialogue.of(p) != null || PrologueService.held(p) || p.position().distanceToSqr(mother) > 3.5 * 3.5) continue;
            theresaSeen = true;
            List<ServerPlayer> near = new ArrayList<>();
            for (ServerPlayer m : members) if (m != p && !down.test(m) && Dialogue.of(m) == null && m.position().distanceToSqr(mother) < 10 * 10) near.add(m);
            Dialogue.Script s = new Dialogue.Script()
                    .narrate(Component.translatable("prologue.heroesevolved.theresa"))
                    .narrate(Component.translatable("prologue.heroesevolved.theresa_back"));
            Dialogue.group(p, near, theresa, Component.literal(Role.THERESA.display).withStyle(Role.THERESA.color), 0, s, null);
            return;
        }
    }

    // ------------------------------------------------------------------
    // Freed, carried through, sealed in
    // ------------------------------------------------------------------

    /** Peter's power takes the stone off him (on {@link LastDayBreach}'s tick): the cells are emptied; he can't stand. */
    void free(ServerLevel city) {
        if (freed || guy == null) return;
        freed = true;
        for (BlockPos pos : List.copyOf(slab)) {
            damage.set(city, pos, under.getOrDefault(pos, Blocks.AIR.defaultBlockState()));
            slab.remove(pos);
        }
        dust(city, pinned.add(0, .4, 1), Blocks.STONE_BRICKS.defaultBlockState(), 40);
        Dialogue.end(Dialogue.with(guy));
        guy.pose(Pose.PINNED);
    }

    /** Lifts him into {@code player}'s arms, if he's free and within reach of {@code near}. True if this was about him. */
    boolean lift(ServerPlayer player, Vec3 near) {
        StoryActorEntity g = guy;
        if (g == null || g.isRemoved() || !freed || saved || carrier != null) return false;
        if (g.position().distanceToSqr(near) > 2.5 * 2.5 || player.position().distanceToSqr(g.position()) > 4.5 * 4.5) return false;
        hush();
        g.setPose(net.minecraft.world.entity.Pose.STANDING);
        g.pose(Pose.IDLE);
        if (!EntityCarryService.pickUpBeside(player, g)) {
            g.setPose(net.minecraft.world.entity.Pose.SLEEPING);
            g.pose(Pose.PINNED);
            player.displayClientMessage(Component.translatable("prologue.heroesevolved.no_room"), true);
        }
        return true;
    }

    /** In someone's arms: carried through to the hall, he's laid down there. Set down on the street, he lies where he is. */
    private void carried(List<ServerPlayer> members, Predicate<ServerPlayer> inside, java.util.function.Supplier<Vec3> hall) {
        StoryActorEntity g = guy;
        ServerPlayer holder = EntityCarryService.carrierOf(g);
        if (holder == null) {
            if (carrier != null) {
                carrier = null;
                g.setPose(net.minecraft.world.entity.Pose.SLEEPING);
                g.pose(Pose.PINNED);
            }
            return;
        }
        if (carrier == null) {
            carrier = holder.getUUID();
            say(members, g, "My legs... Okay. Okay. Go.", false);
        }
        if (inside.test(holder)) lay(hall.get());
    }

    /** Laid in the stasis hall, safe (carried there, or sent through by Peter at the last). */
    void lay(Vec3 at) {
        StoryActorEntity g = guy;
        if (g == null || saved) return;
        ServerPlayer holder = EntityCarryService.carrierOf(g);
        // Who brought him, for his pod beside theirs ({@code carrier} is cleared below).
        broughtBy = holder != null ? holder.getUUID() : carrier;
        if (holder != null) EntityCarryService.release(holder);
        g.stopRiding();
        g.place(at, 90);
        g.setNoGravity(false);
        g.setPose(net.minecraft.world.entity.Pose.SLEEPING);
        g.pose(Pose.PINNED);
        saved = true;
        carrier = null;
        hush();
    }

    /** Peter's last act: if nobody brought him, he's sent through the breach anyway. */
    void pull(Vec3 hall) { if (freed && !saved) lay(hall); }

    /** Him, if he was brought below: sealed in a hall pod of his own beside {@code near} (a member's), not in anyone's. */
    int seal(ServerLevel city, BunkerData data, int near) {
        if (guy == null || guy.isRemoved() || !saved) return -1;
        ServerPlayer holder = EntityCarryService.carrierOf(guy);
        if (holder != null) EntityCarryService.release(holder);
        int best = -1;
        for (int i = 0; i < BunkerLayout.HALL_PODS; i++) {
            if (!PodSleepers.hallPod(i) || data.pods.containsValue(i) || i == PrologueService.CLAIRE) continue;
            if (best < 0 || near >= 0 && Math.abs(i - near) < Math.abs(best - near)) best = i;
        }
        // An earlier Last Day already gave him a pod, the one standing open in the present: the same one again.
        if (data.guynorman >= 0 && !data.pods.containsValue(data.guynorman)) best = data.guynorman;
        if (best < 0) return -1;
        BlockPos o = PrologueService.LastDayData.origin();
        BlockPos base = o.offset(BunkerLayout.STASIS.podOffset(best));
        if (!city.getBlockState(base).is(com.jayptucker.heroesevolved.registry.ModBlocks.CRYOCHAMBER.get()))
            BunkerBuilder.placePod(city, o, BunkerLayout.STASIS, best, true);
        BlockState state = city.getBlockState(base);
        float yaw = state.hasProperty(CryoChamberBlock.FACING) ? CryoChamberBlock.yaw(state.getValue(CryoChamberBlock.FACING)) : 270;
        guy.stopRiding();
        guy.place(Vec3.atBottomCenterOf(base), yaw);
        guy.setNoGravity(true);
        guy.setDeltaMovement(Vec3.ZERO);
        guy.setPose(net.minecraft.world.entity.Pose.STANDING);
        guy.pose(Pose.SEALED);
        if (state.getBlock() instanceof CryoChamberBlock) CryoChamberBlock.setOpen(city, base, false);
        BunkerBuilder.signPod(city, o, BunkerLayout.STASIS, best, net.minecraft.world.item.DyeColor.GREEN,
                String.format("SUBJECT %02d", best + 1), "GUYNORMAN", "STASIS", "SEALED");
        guyPod = best;
        return best;
    }

    void discard() {
        hush();
        for (StoryActorEntity a : new StoryActorEntity[] {guy, theresa}) if (a != null) Dialogue.end(Dialogue.with(a));
        for (StoryActorEntity a : new StoryActorEntity[] {guy, theresa}) if (a != null && !a.isRemoved()) { a.ejectPassengers(); a.discard(); }
        guy = theresa = null;
    }

    // ------------------------------------------------------------------
    // Asked by the day
    // ------------------------------------------------------------------

    /**
     * Where the thread of light ends for someone lying at {@code at}: a couple of steps out toward the middle of the
     * avenue, so its glow on the ground is beside them, not over them.
     */
    Vec3 beside(Vec3 at) { return at.add(at.x > 4 ? -2.2 : 2.2, 0, 0); }

    /** Whether this member is carrying him. */
    boolean carrying(ServerPlayer player) { return guy != null && EntityCarryService.carrierOf(guy) == player; }

    /** Whether he still lies under the slab, unheard: the first place to go when they come to. */
    boolean calling() { return buried && !begged; }

    /** Whether they've been sent to find Theresa and haven't yet. */
    boolean seeking() { return begged && !theresaSeen; }

    /** Whether they've found her and should go back to him (and he's still under the stone). */
    boolean returning() { return theresaSeen && !freed; }

    /** Whether he's free of the stone and waiting to be carried. */
    boolean waiting() { return freed && !saved && carrier == null; }

    // ------------------------------------------------------------------
    // Speech
    // ------------------------------------------------------------------

    /** The nearest member within {@code reach} who isn't already in a conversation or in Sylar's grip. */
    private static ServerPlayer free(List<ServerPlayer> members, Vec3 at, double reach) {
        ServerPlayer best = null;
        for (ServerPlayer p : members)
            if (Dialogue.of(p) == null && !PrologueService.held(p) && p.position().distanceToSqr(at) < reach * reach
                    && (best == null || p.position().distanceToSqr(at) < best.position().distanceToSqr(at))) best = p;
        return best;
    }

    /** The nearest member inside the market within {@code reach}. */
    private static ServerPlayer nearestInside(List<ServerPlayer> members, Vec3 at, double reach) {
        List<ServerPlayer> in = new ArrayList<>();
        for (ServerPlayer p : members) if (Market.inside(p.position())) in.add(p);
        return nearest(in, at, reach);
    }

    /** His name for the box: in his colour. */
    private static Component name() { return Component.literal(Role.GUYNORMAN.display).withStyle(Role.GUYNORMAN.color); }

    private static ServerPlayer nearest(List<ServerPlayer> members, Vec3 at, double reach) {
        ServerPlayer best = null;
        for (ServerPlayer p : members)
            if (p.position().distanceToSqr(at) < reach * reach && (best == null || p.position().distanceToSqr(at) < best.position().distanceToSqr(at))) best = p;
        return best;
    }

    /** Something called out, not said face to face: a bubble over his head for a few seconds (no chat). */
    private void say(List<ServerPlayer> members, StoryActorEntity actor, String line, boolean shout) {
        if (actor == null || actor.isRemoved() || !(actor.level() instanceof ServerLevel level)) return;
        hush();
        // Nobody can be lifted or held with something riding them (the carry drops a passenger-laden cargo at once): while
        // he's free and not yet safe he says nothing aloud (and never to chat: the story's chat is only what to do).
        if (freed && !saved) return;
        call = SpeechBubble.show(level, actor, line, shout, PrologueService.TAG);
        callUntil = level.getGameTime() + 20 * 4 + line.length() * 2L;
    }

    /** His last call's bubble, and when it goes. */
    private Display.TextDisplay call;
    private long callUntil;

    /** Takes his call down once its time is up (or he's gone, or he's talking face to face). */
    private void calls(ServerLevel city) {
        if (call != null && (city.getGameTime() >= callUntil || call.isRemoved() || guy == null || guy.isRemoved()
                || Dialogue.with(guy) != null)) hush();
    }

    private void hush() { if (call != null) { call.discard(); call = null; } }

    /** For tests and previews: the stone on him. */
    List<BlockPos> slabs() { return List.copyOf(slab); }

    /** Every actor of theirs still in the world, for the cast check. */
    List<StoryActorEntity> cast() {
        List<StoryActorEntity> out = new ArrayList<>();
        for (StoryActorEntity a : new StoryActorEntity[] {guy, theresa}) if (a != null && !a.isRemoved()) out.add(a);
        return out;
    }

    /** How far from {@code at} the light is: for the drawing of the lines. */
    static double fromLight(Vec3 at) { return IntroBlast.distance(at.x, at.z); }
}
