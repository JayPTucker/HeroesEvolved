package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.dampener.DampenerGeometry;
import com.jayptucker.heroesevolved.dampener.Nullifier;
import com.jayptucker.heroesevolved.events.Blackout;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A knock at the door (the user, December 2026): now and then, by day, two Company agents walk up to a player's home,
 * knock, and ask whether they've seen anyone doing anything odd. Anyone the Company has Noticed gets a visit, and so do
 * their neighbours (anyone whose bed is within {@link #NEIGHBOURS} of where it last saw someone it watches), with a
 * power or without one, and anyone another player named at their own door.
 *
 * <p>Answered (walk out to them, or use the one who talks), it is a conversation in the dialogue box: give them a
 * name (another player, who is visited next; or Claire Bennet or Sylar, who have been on their list for centuries and
 * change nothing), say you saw nothing, say nothing at all, or tell them to leave. Saying nothing, or lying to a
 * Company that already has a file on you, brings a search: they go through the chests in the house and take back
 * Company property ({@link #contraband}). Saying nothing when they have no reason to search, or telling them to leave,
 * brings a threat: a Nullifier drawn and held on you. Each carries a Nullifier on his hip ({@code
 * CompanyAgentEntity.carryNullifier}), fired first at anyone with a power in a fight. Killed, an agent drops it, and
 * the one who talks drops his log ({@link CompanyRecords#log}).</p>
 *
 * <p>What the player sees: {@code docs/company-notices.md}, "At your door".</p>
 */
public final class Canvass extends CompanyOps.Op {
    public enum Stage { COMING, KNOCKING, TALKING, THREAT, SEARCHING, FIGHTING, LEAVING }
    /** What came of it at the door. */
    public enum Answer { NONE, NAMED, STORY_NAME, DENIED, SILENT, RUDE, IGNORED, AWAY, POWER, FOUGHT }

    /** Anyone whose bed is this close to where the Company last saw someone it has Noticed is canvassed too. */
    public static final double NEIGHBOURS = 96;
    /** They knock only while the subject is this close to their bed; this far off, they aren't in. */
    public static final double AT_HOME = 24, GONE = 64;
    /** They come from this far off; the subject this close to the one who talks (and in his sight) has answered. */
    public static final double START = 28, TALK = 4.5, CALL = 10;
    /** A container this close is in reach of a searching agent. */
    public static final double REACH = 2.6;
    public static final int KNOCK_EVERY = 200, KNOCKS = 6, COME_MAX = 1200, THREAT_TICKS = 70, SEARCH_MAX = 2400,
            REACH_MAX = 240, LOOK_TICKS = 40, CONTAINERS = 6, CALM = 200, LEAVE_MAX = 900;
    /** The search covers containers this far round the bed, across and up or down. */
    public static final int BOX = 10, BOX_UP = 4;
    /**
     * Calendar time (village/Days) before the first knock, between one and the next, and the sooner return after a threat,
     * a door nobody answered or a home nobody was in. Not too often (the user): about a week apart.
     */
    public static final long FIRST_MIN = Days.DAY / 4, FIRST_MAX = Days.DAY * 3 / 2, REST_MIN = 5 * Days.DAY,
            REST_MAX = 8 * Days.DAY, SOON_MIN = 2 * Days.DAY, SOON_MAX = 3 * Days.DAY;
    /** Game ticks before another Company operation for the subject. */
    public static final long AFTER = 2400;
    /** They call between these times of day: never at dawn or after dark. */
    public static final long FROM = 1000, UNTIL = 11000;
    public static final String CLAIRE = "Claire Bennet", SYLAR = "Sylar";

    final BlockPos home;
    /** The door's lower half (null: no door to knock at), the cell outside it they knock from, and the one inside. */
    final BlockPos door, outside, inside;
    /** The one who talks: what he calls himself, and signs his log with. */
    String surname = "";
    /** Whether they have reason to search: a file already open, a name they were given that led nowhere, traces. */
    final boolean suspicious;
    /** Whether someone gave the Company their name. */
    final boolean tipped;
    Vec3 from;
    CompanyAgentEntity lead, partner;
    CompanyDrone drone;
    Stage stage = Stage.COMING;
    int stageAge, knocks, calm;
    Answer answer = Answer.NONE;
    String named, record, threatLine;
    boolean threaten, search, menacing, threatSaid, sawPower, doorOpened, reported, talked, called, droneTried, wasted;
    final Set<UUID> fought = new HashSet<>(), dead = new HashSet<>();
    final ArrayDeque<BlockPos> containers = new ArrayDeque<>();
    final Map<CompanyAgentEntity, Searcher> searchers = new HashMap<>();
    /** What each agent took, dropped with him if he is killed. */
    final Map<CompanyAgentEntity, List<ItemStack>> evidence = new HashMap<>();
    final List<ItemStack> took = new ArrayList<>();
    int searched;

    /** One agent's place in a search: the container he is at, how long he has been on it, how long it has been open. */
    static final class Searcher { BlockPos at; int age, open; }

    private Canvass(ServerLevel level, ServerPlayer subject, BlockPos home, BlockPos[] door) {
        super(level, subject);
        this.home = home.immutable();
        this.door = door[0];
        this.outside = door[1];
        this.inside = door[2];
        CompanyAttention.File f = CompanyAttention.file(subject);
        this.tipped = f.namedBy != null;
        this.suspicious = f.attention >= CompanyAttention.NOTICED || f.wastedTip
                || com.jayptucker.heroesevolved.trace.Traces.fresh(level, subject.getUUID(), home, 32, 0.3F);
    }

    @Override public CompanyOps.Kind kind() { return CompanyOps.Kind.CANVASS; }
    public Stage stage() { return stage; }
    public Answer answer() { return answer; }
    public CompanyAgentEntity lead() { return lead; }
    public CompanyAgentEntity partner() { return partner; }
    public BlockPos door() { return door; }
    public BlockPos home() { return home; }
    public boolean suspicious() { return suspicious; }
    public String named() { return named; }
    public String surname() { return surname; }
    /** What they took from the house so far. */
    public List<ItemStack> took() { return List.copyOf(took); }

    // ------------------------------------------------------------------
    // When they come
    // ------------------------------------------------------------------

    /**
     * Whether the Company calls at {@code p}'s door now, and if so, starts the visit. Asked by {@code CompanyOps.consider}
     * every ten seconds, after its own checks (noticeable, no operation under way, rested); {@code timeOfDay} 0 to 23999.
     */
    static Canvass consider(ServerPlayer p, long timeOfDay) {
        ServerLevel level = p.serverLevel();
        CompanyAttention.File f = CompanyAttention.file(p);
        long clock = Days.clock(level);
        if (!eligible(p)) {
            // A knock that came due while they weren't of interest isn't owed: it starts over when they are again.
            if (f.knockDue >= 0 && clock >= f.knockDue) {
                f.knockDue = -1;
                CompanyAttention.get(p.server).setDirty();
            }
            return null;
        }
        if (f.knockDue < 0) {
            f.knockDue = clock + between(level, FIRST_MIN, FIRST_MAX);
            CompanyAttention.get(p.server).setDirty();
            return null;
        }
        if (clock < f.knockDue || timeOfDay < FROM || timeOfDay >= UNTIL || p.isSleeping() || Dialogue.of(p) != null) return null;
        BlockPos home = CompanyOps.home(p);
        if (home == null || home.distSqr(p.blockPosition()) > AT_HOME * AT_HOME) return null;
        return start(level, p, home, null);
    }

    /**
     * Whether the Company has a reason to knock on {@code p}'s door: it has Noticed them (not Hunted: then it doesn't
     * knock), someone gave it their name, or they live within {@link #NEIGHBOURS} of someone it watches.
     */
    public static boolean eligible(ServerPlayer p) {
        CompanyAttention.File f = CompanyAttention.file(p);
        if (CompanyAttention.band(f.attention) == CompanyAttention.Band.HUNTED) return false;
        if (f.attention >= CompanyAttention.NOTICED || f.namedBy != null) return true;
        BlockPos home = CompanyOps.home(p);
        if (home == null) return false;
        double r = NEIGHBOURS * NEIGHBOURS;
        for (BlockPos site : CompanyAttention.watchedSites(p.server, p.getUUID())) if (site.distSqr(home) <= r) return true;
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            if (o == p || CompanyAttention.of(o) < CompanyAttention.NOTICED) continue;
            BlockPos h = CompanyOps.home(o);
            if (h != null && h.distSqr(home) <= r) return true;
        }
        return false;
    }

    private static long between(ServerLevel level, long min, long max) {
        return min + (long) (level.random.nextDouble() * (max - min));
    }

    /** A door visit under way within {@code r} of {@code at}, or null: friends who share a home share one. */
    public static Canvass near(ServerLevel level, BlockPos at, double r) {
        for (CompanyOps.Op op : CompanyOps.all())
            if (op instanceof Canvass c && !c.over() && c.level == level && c.home.distSqr(at) <= r * r) return c;
        return null;
    }

    /**
     * Two agents come to {@code subject}'s door at {@code home} (their bed), walking up from {@code from} (null:
     * {@link #START} out, from the side the door faces). Null if the subject is busy or a visit is already under way there.
     */
    public static Canvass start(ServerLevel level, ServerPlayer subject, BlockPos home, @Nullable Vec3 from) {
        if (CompanyOps.current(subject) != null || near(level, home, CompanyOps.SHARED_HOME) != null
                || !CompanyOps.prepare(level, home, subject)) return null;
        Canvass op = new Canvass(level, subject, home, door(level, home));
        op.keep(home, "home");
        Vec3 knock = op.knockSpot();
        if (from == null) {
            Vec3 out = op.outward();
            double angle = Math.atan2(out.z, out.x) + (level.random.nextDouble() - .5) * 1.2;
            from = CompanyOps.approach(level, knock, angle, START, 20, 12);
            if (from == null) {
                from = CompanyOps.out(level, knock, angle, START);
                if (!CompanyOps.ready(level, BlockPos.containing(from))) from = CompanyOps.out(level, knock, angle, 12);
            }
        }
        op.from = from;
        // A Nullifier on each hip, the one who talks with his notebook in his hand: dressed before they are in the world,
        // or clients keep the Glock they were created holding.
        op.lead = op.spawn(CompanyAgentEntity.Role.GUARD, from, CompanyOps.yaw(from, knock), a -> {
            a.carryNullifier();
            a.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WRITABLE_BOOK));
        });
        // His partner a step to one side of him, square to the way they walk.
        Vec3 way = knock.subtract(from).multiply(1, 0, 1);
        way = way.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : way.normalize();
        Vec3 beside = CompanyOps.ground(level, from.x - way.z * 1.5, from.z + way.x * 1.5, from.y);
        op.partner = op.spawn(CompanyAgentEntity.Role.GUARD, beside, CompanyOps.yaw(beside, knock), CompanyAgentEntity::carryNullifier);
        if (op.lead == null || op.partner == null) { op.callOff(); return null; }
        op.surname = CompanyOps.surname(op.lead);
        CompanyOps.add(op);
        return op;
    }

    /** Where the one who talks stands to knock: just outside the door, or (no door) the home itself. */
    Vec3 knockSpot() { return outside != null ? Vec3.atBottomCenterOf(outside) : Vec3.atBottomCenterOf(home); }

    /** From inside the house to outside: the way they come and go. */
    Vec3 outward() {
        Vec3 d = outside != null ? Vec3.atCenterOf(outside).subtract(Vec3.atCenterOf(inside))
                : subject.position().subtract(Vec3.atCenterOf(home)).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) d = new Vec3(0, 0, 1);
        return d.normalize();
    }

    /** Where the partner waits: a few steps back from the door, to one side. */
    Vec3 gate() {
        Vec3 k = knockSpot(), out = outward(), side = new Vec3(-out.z, 0, out.x);
        return CompanyOps.ground(level, k.x + out.x * 3 + side.x * 1.5, k.z + out.z * 3 + side.z * 1.5, k.y);
    }

    /**
     * The door they knock at, round {@code home}: {lower half, the cell outside it, the cell inside}, or three nulls. A
     * door with open sky on one side and a roof on the other is a front door; the nearest one to the bed wins. With none
     * (a porch roofs both sides), the nearest door with room to stand, its outside the side further from the bed.
     */
    public static BlockPos[] door(ServerLevel level, BlockPos home) {
        BlockPos best = null, bestOut = null, bestIn = null;
        double bestD = Double.MAX_VALUE;
        boolean bestFront = false;
        for (BlockPos p : BlockPos.betweenClosed(home.offset(-BOX, -3, -BOX), home.offset(BOX, 3, BOX))) {
            if (!level.hasChunkAt(p)) continue;
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof DoorBlock) || s.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) continue;
            Direction f = s.getValue(DoorBlock.FACING);
            BlockPos a = p.relative(f), b = p.relative(f.getOpposite());
            boolean aSky = !Blackout.roofed(level, a), bSky = !Blackout.roofed(level, b);
            boolean front = aSky != bSky;
            BlockPos out = front ? (aSky ? a : b) : (a.distSqr(home) >= b.distSqr(home) ? a : b), in = out == a ? b : a;
            if (!standable(level, out)) continue;
            double d = p.distSqr(home);
            if (front && !bestFront || front == bestFront && d < bestD) {
                best = p.immutable();
                bestOut = out.immutable();
                bestIn = in.immutable();
                bestD = d;
                bestFront = front;
            }
        }
        return new BlockPos[]{best, bestOut, bestIn};
    }

    private static boolean standable(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty();
    }

    // ------------------------------------------------------------------
    // The visit
    // ------------------------------------------------------------------

    private void to(Stage next) {
        stage = next;
        stageAge = 0;
    }

    @Override void tick() {
        if (lead == null) { callOff(); return; }
        stageAge++;
        if (standing().isEmpty()) { finish(AFTER); return; }
        // A drone over the roof while they're at the door.
        if (!droneTried && stage == Stage.COMING && (lead.distanceToSqr(knockSpot()) <= 20 * 20 || stageAge > 100)) {
            droneTried = true;
            drone = launch(lead.position());
            if (drone != null) drone.orbit(Vec3.atBottomCenterOf(home), CompanyGeometry.CANVASS_ORBIT, CompanyGeometry.CANVASS_HEIGHT);
        }
        // A fight with someone comes first (a zombie at the gate is only dealt with).
        if (stage != Stage.FIGHTING && stage != Stage.LEAVING) for (CompanyAgentEntity a : standing())
            if (a.getTarget() instanceof net.minecraft.world.entity.player.Player) { fight(); break; }
        if (over) return;
        boolean leadUp = !CompanyOps.downed(lead);
        switch (stage) {
            case COMING -> coming();
            case KNOCKING -> knocking();
            case TALKING -> {
                if (!leadUp) { leaving(); return; }
                if (menacing && subject.isAlive()) lead.menace(subject);
                // The box shut without its onEnd reaching us (a restart of the conversation): treat it as over.
                if (Dialogue.with(lead) == null && stageAge > 20) afterTalk();
            }
            case THREAT -> {
                if (!leadUp) { leaving(); return; }
                lead.stopWalking();
                if (subject.isAlive() && subject.level() == level) lead.menace(subject);
                if (!threatSaid) {
                    threatSaid = true;
                    speak(lead, threatLine, 16);
                }
                if (stageAge >= THREAT_TICKS) {
                    menacing = false;
                    lead.standDown();
                    if (search) startSearch();
                    else leaving();
                }
            }
            case SEARCHING -> searching();
            case FIGHTING -> {
                boolean any = false;
                for (CompanyAgentEntity a : standing()) if (a.getTarget() != null && a.getTarget().isAlive()) any = true;
                if (any) calm = 0;
                else if (++calm > CALM) leaving();
            }
            case LEAVING -> {
                boolean gone = true;
                for (CompanyAgentEntity a : standing()) {
                    a.walkTo(from, 1.0);
                    if (a.distanceToSqr(from) > 9) gone = false;
                }
                // He pulls the door shut behind them.
                if (doorOpened && door != null) {
                    boolean clear = true;
                    for (CompanyAgentEntity a : standing()) if (a.distanceToSqr(Vec3.atCenterOf(door)) < 16) clear = false;
                    if (clear) closeDoor();
                }
                if (gone || stageAge > LEAVE_MAX) {
                    for (CompanyAgentEntity a : agents) CompanyOps.leave(a);
                    finish(AFTER);
                }
            }
        }
    }

    /** Whether the subject is out: off home, in another level, or gone. */
    private boolean away() {
        return !subject.isAlive() || subject.level() != level || subject.distanceToSqr(Vec3.atCenterOf(home)) > GONE * GONE;
    }

    /** Whether the subject has come to them: close to the one who talks, and in his sight. */
    private boolean answered() {
        return subject.isAlive() && subject.level() == level && !subject.isSpectator() && !CompanyAttention.hidden(subject)
                && CompanyOps.faceToFace(lead, subject, TALK);
    }

    private void coming() {
        if (away()) { notIn(); return; }
        Vec3 knock = knockSpot();
        if (answered()) { talk(); return; }
        if (door == null) {
            // No door to knock at: they come to you.
            lead.walkTo(subject.position(), .9);
            partner.walkTo(lead.position(), .9);
            if (!called && lead.distanceToSqr(subject) <= CALL * CALL && lead.hasLineOfSight(subject)) {
                called = true;
                speak(lead, "Hello? Company. A word, if you've got a minute.", 16);
            }
            if (stageAge > COME_MAX) giveUp();
            return;
        }
        lead.walkTo(knock, .9);
        if (!CompanyOps.downed(partner)) partner.walkTo(gate(), .9);
        if (lead.distanceToSqr(knock) <= 1.5 || stageAge > COME_MAX && lead.distanceToSqr(knock) <= 16 * 16) to(Stage.KNOCKING);
        else if (stageAge > COME_MAX) giveUp();
    }

    private void knocking() {
        if (away()) { notIn(); return; }
        if (answered()) { talk(); return; }
        lead.stopWalking();
        Vec3 d = Vec3.atCenterOf(door);
        lead.getLookControl().setLookAt(d.x, d.y + .5, d.z);
        if (!CompanyOps.downed(partner)) {
            partner.stopWalking();
            partner.getLookControl().setLookAt(d.x, d.y + .5, d.z);
        }
        int cycle = stageAge % KNOCK_EVERY;
        if (cycle == 1 || cycle == 7 || cycle == 13) knock();
        if (cycle == 1) {
            knocks++;
            if (knocks == 1) tell(d, 16, "Three knocks at your door. Open it and step out to them, or use the one who talks.");
            else if (knocks == 2) speak(lead, "Company. We'd like a word, if you've got a minute.", 24);
            else if (knocks == 4) speak(lead, "We can wait.", 24);
        }
        if (knocks >= KNOCKS && cycle == KNOCK_EVERY - 1) ignored();
    }

    /** Three raps on the door, in the door's own sound. */
    private void knock() {
        BlockState s = level.getBlockState(door);
        SoundEvent hit = s.getBlock() instanceof DoorBlock ? s.getSoundType().getHitSound() : SoundEvents.WOOD_HIT;
        level.playSound(null, door, hit, SoundSource.BLOCKS, 1.4F, .75F);
        lead.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    /** Nobody home: a card slid under the door, and they go. */
    private void notIn() {
        if (answer == Answer.NONE) answer = Answer.AWAY;
        record = "Not in. Left a card.";
        card();
        leaving();
    }

    /** They couldn't reach the door (fenced off, across water): they go quietly, to try another day. */
    private void giveUp() {
        if (answer == Answer.NONE) answer = Answer.AWAY;
        record = "Couldn't reach the door.";
        leaving();
    }

    /** Knocked and knocked, and nobody came. */
    private void ignored() {
        answer = Answer.IGNORED;
        if (suspicious) {
            record = "Didn't answer. Let ourselves in.";
            search = true;
            tell(Vec3.atCenterOf(door), 24, "The door opens. They let themselves in.");
            startSearch();
        } else {
            record = "Didn't answer. Left a card.";
            card();
            leaving();
        }
    }

    /** The calling card, slid under the door (or left where the home is). */
    private void card() {
        ItemStack card = new ItemStack(Items.PAPER);
        card.set(DataComponents.CUSTOM_NAME, Component.literal("Calling Card").withStyle(s -> s.withItalic(false)));
        card.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("PRIMATECH PAPER").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY)),
                Component.literal("Sorry we missed you. We'll call again.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC),
                Component.literal("- Agent " + surname).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC))));
        Vec3 at = inside != null ? Vec3.atBottomCenterOf(inside) : Vec3.atBottomCenterOf(home).add(0, 1, 0);
        CompanyOps.drop(level, at, List.of(card));
        if (!away()) tell(at, 16, "Something slides under your door.");
    }

    // ------------------------------------------------------------------
    // At the door
    // ------------------------------------------------------------------

    /**
     * {@code p} uses one of them: the subject answering the door (from {@link #TALK} plus a step). True if it was taken
     * as an answer, or a conversation is already going on.
     */
    public boolean answer(ServerPlayer p) {
        if (over || p != subject) return false;
        if (stage == Stage.TALKING) return true;
        if ((stage == Stage.COMING || stage == Stage.KNOCKING) && p.distanceToSqr(lead) <= (TALK + 1) * (TALK + 1)) {
            talk();
            return true;
        }
        return false;
    }

    /** The conversation, in the dialogue box. */
    void talk() {
        to(Stage.TALKING);
        talked = true;
        lead.stopWalking();
        lead.face(subject);
        if (!CompanyOps.downed(partner)) {
            partner.stopWalking();
            partner.face(subject);
        }
        Dialogue.start(subject, lead, Component.literal("Agent " + surname), 84, script(), this::afterTalk);
    }

    private Dialogue.Script script() {
        Dialogue.Script s = new Dialogue.Script()
                .say("Afternoon. Sorry to trouble you at home.")
                .narrate(Component.literal("He holds up a card: PRIMATECH PAPER, a name, and nothing else. His partner waits a few steps back, one hand near his hip."));
        if (tipped) s.say("Someone along here gave us your name. I'm sure it's nothing.");
        s.ask("Agent " + surname + ". We're asking everyone round here. Have you seen anyone doing anything... odd? Things people shouldn't be able to do?", null,
                Dialogue.option("I might have a name for you.", then -> then.ask("Go on. A name's all I need.", null, names())),
                Dialogue.option("No. Nothing.", then -> choose(Answer.DENIED, null, then)),
                Dialogue.option("(Say nothing.)", then -> choose(Answer.SILENT, null, then)),
                Dialogue.option("Get off my property.", then -> choose(Answer.RUDE, null, then)));
        return s;
    }

    /** The names on offer: a few other players, at random, then Claire Bennet and Sylar, then backing out. */
    private Dialogue.Option[] names() {
        List<Dialogue.Option> out = new ArrayList<>();
        for (ServerPlayer o : nameable()) {
            String name = o.getName().getString();
            out.add(Dialogue.option(name + ".", then -> choose(Answer.NAMED, o, then)));
        }
        out.add(Dialogue.option(CLAIRE + ".", then -> story(CLAIRE, then)));
        out.add(Dialogue.option(SYLAR + ".", then -> story(SYLAR, then)));
        out.add(Dialogue.option("...Forget it.", then -> choose(Answer.SILENT, null, then)));
        return out.toArray(Dialogue.Option[]::new);
    }

    /** Up to three other players the subject could name: in the overworld, not creative or spectating, picked at random. */
    List<ServerPlayer> nameable() {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer o : level.getServer().getPlayerList().getPlayers())
            if (o != subject && o.level().dimension() == net.minecraft.world.level.Level.OVERWORLD && !o.isCreative() && !o.isSpectator()) out.add(o);
        Util.shuffle(out, level.random);
        return out.size() > 3 ? List.copyOf(out.subList(0, 3)) : out;
    }

    /** A line of the agent's, in the box if there is one. */
    private static void line(Dialogue.Script then, String text) { if (then != null) then.say(text); }

    /** The threat: said with his Nullifier drawn on them (in the box as the page shows, or out loud after). */
    private void menaceLine(Dialogue.Script then, String text) {
        threatLine = text;
        if (then != null) {
            then.say(text, () -> menacing = true);
            threatSaid = true;
        }
    }

    /** What the subject answered ({@code target}: the player they named), and what it leads to. Lines go in {@code then}. */
    void choose(Answer a, @Nullable ServerPlayer target, @Nullable Dialogue.Script then) {
        if (answer != Answer.NONE) return;
        answer = a;
        String name = subject.getName().getString();
        switch (a) {
            case NAMED -> {
                named = target.getName().getString();
                give(target);
                line(then, named + ". Thank you. The Company appreciates your cooperation.");
                record = "Gave us " + named + ".";
            }
            case DENIED -> {
                if (suspicious) {
                    line(then, "That's what everyone says.");
                    line(then, "Then you won't mind if we have a look round.");
                    search = true;
                    record = "Saw nothing, they say. Searched.";
                } else {
                    line(then, "Thank you for your time. If you do see something, we'll know.");
                    record = "Saw nothing.";
                }
            }
            case SILENT -> {
                if (suspicious) {
                    line(then, "Nothing to say? That's an answer too.");
                    line(then, "We'll have a look round, then.");
                    search = true;
                    record = "Said nothing. Searched.";
                } else {
                    line(then, "Folks with nothing to hide usually say so.");
                    menaceLine(then, "We know where you sleep, " + name + ". Next time, we won't knock.");
                    threaten = true;
                    record = "Said nothing. Warned.";
                }
            }
            case RUDE -> {
                menaceLine(then, "Careful. We know where you sleep, " + name + ". Next time, we won't knock.");
                threaten = true;
                if (suspicious) {
                    line(then, "And now we'll have that look round.");
                    search = true;
                    record = "Told us to leave. Warned, searched.";
                } else record = "Told us to leave. Warned.";
            }
            default -> { }
        }
        if (threaten) CompanyAttention.hearsay(subject, CompanyAttention.THREAT, "threatened at their door");
    }

    /** They gave Claire Bennet or Sylar: on the list for centuries, so it changes nothing. */
    void story(String who, @Nullable Dialogue.Script then) {
        if (answer != Answer.NONE) return;
        answer = Answer.STORY_NAME;
        named = who;
        line(then, who.equals(CLAIRE) ? "Claire Bennet. She's been on our list since before your grandparents were born."
                : "...If you'd seen him, you wouldn't be standing here to tell me.");
        line(then, "Something newer next time. Thank you for your time.");
        record = "Gave us " + who + ". Nothing new.";
    }

    /**
     * {@code target} named: their file opens a little (never past what hearsay can do), the Company knocks on their door
     * next, and they hear someone gave it their name, but not who. The subject's own file is lighter. A name that leads
     * nowhere (someone with no power) comes back to them.
     */
    private void give(ServerPlayer target) {
        String by = subject.getName().getString(), who = target.getName().getString();
        CompanyRecords.tip(level, by, who);
        CompanyAttention.hearsay(target, CompanyAttention.TIP, "named at a door");
        CompanyAttention.File tf = CompanyAttention.file(target);
        tf.namedBy = by;
        tf.namedOn = Days.today(level);
        long clock = Days.clock(level);
        if (tf.knockDue < 0 || tf.knockDue > clock) tf.knockDue = clock;
        CompanyAttention.get(level.getServer()).setDirty();
        target.sendSystemMessage(Component.literal("Someone gave the Company your name.").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        CompanyAttention.lower(subject, CompanyAttention.NAMED_CREDIT);
        if (!BossLocks.gifted(target)) wasted = true;
    }

    /** The conversation is over, however it ended: what comes next. */
    void afterTalk() {
        if (over || stage != Stage.TALKING || sawPower) return;
        // Walked off without a word: that is saying nothing.
        if (answer == Answer.NONE) choose(Answer.SILENT, null, null);
        if (threaten) to(Stage.THREAT);
        else if (search) startSearch();
        else leaving();
    }

    /**
     * Has the subject answer as if they had picked it in the box (tests, previews): {@code target} for
     * {@link Answer#NAMED}, {@code story} ({@link #CLAIRE} or {@link #SYLAR}) for {@link Answer#STORY_NAME}.
     */
    public void decide(Answer a, @Nullable ServerPlayer target, @Nullable String story) {
        if (stage != Stage.TALKING) to(Stage.TALKING);
        if (a == Answer.STORY_NAME) story(story != null ? story : CLAIRE, null);
        else choose(a, target, null);
        Dialogue.Talk t = Dialogue.with(lead);
        if (t != null) Dialogue.end(t);
        else afterTalk();
    }

    // ------------------------------------------------------------------
    // The search
    // ------------------------------------------------------------------

    private void startSearch() {
        to(Stage.SEARCHING);
        menacing = false;
        lead.standDown();
        openDoor();
        containers.clear();
        containers.addAll(containers(level, home));
        for (CompanyAgentEntity a : standing()) {
            a.opensDoors();
            searchers.put(a, new Searcher());
        }
        if (talked) tell(Vec3.atCenterOf(home), 24, "They step past you into the house and start opening things.");
    }

    private void searching() {
        boolean busy = false;
        for (CompanyAgentEntity a : standing()) {
            Searcher s = searchers.computeIfAbsent(a, k -> new Searcher());
            if (s.at == null) {
                s.at = containers.poll();
                s.age = 0;
                s.open = 0;
                if (s.at == null) continue;
            }
            busy = true;
            s.age++;
            Vec3 c = Vec3.atCenterOf(s.at);
            if (s.open == 0) {
                if (a.distanceToSqr(c) <= REACH * REACH) {
                    a.stopWalking();
                    open(s.at, true);
                    s.open = 1;
                } else if (s.age > REACH_MAX) s.at = null;
                else a.walkTo(c, .9);
            } else {
                a.getLookControl().setLookAt(c.x, c.y, c.z);
                if (++s.open >= LOOK_TICKS) {
                    rummage(a, s.at);
                    open(s.at, false);
                    searched++;
                    s.at = null;
                }
            }
        }
        if (!busy || stageAge > SEARCH_MAX) {
            for (Searcher s : searchers.values()) if (s.at != null && s.open > 0) open(s.at, false);
            leaving();
        }
    }

    /**
     * The containers round {@code home} they go through: chests, barrels and shulker boxes within {@link #BOX} across
     * and {@link #BOX_UP} up or down of the bed, nearest first, {@link #CONTAINERS} at most. Only loaded chunks are read.
     */
    static List<BlockPos> containers(ServerLevel level, BlockPos home) {
        List<BlockPos> out = new ArrayList<>();
        for (int cx = (home.getX() - BOX) >> 4; cx <= (home.getX() + BOX) >> 4; cx++)
            for (int cz = (home.getZ() - BOX) >> 4; cz <= (home.getZ() + BOX) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    BlockPos p = be.getBlockPos();
                    if (!(be instanceof Container) || !(be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity
                            || be instanceof ShulkerBoxBlockEntity)) continue;
                    if (Math.abs(p.getX() - home.getX()) > BOX || Math.abs(p.getZ() - home.getZ()) > BOX
                            || Math.abs(p.getY() - home.getY()) > BOX_UP) continue;
                    out.add(p.immutable());
                }
            }
        out.sort(Comparator.comparingDouble(p -> p.distSqr(home)));
        return out.size() > CONTAINERS ? List.copyOf(out.subList(0, CONTAINERS)) : out;
    }

    /** Lifts a chest's lid (or opens a barrel) as an agent goes through it, and shuts it after. */
    private void open(BlockPos pos, boolean open) {
        BlockState s = level.getBlockState(pos);
        BlockEntity be = level.getBlockEntity(pos);
        SoundEvent sound;
        if (s.getBlock() instanceof BarrelBlock) {
            level.setBlock(pos, s.setValue(BarrelBlock.OPEN, open), 3);
            sound = open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE;
        } else {
            level.blockEvent(pos, s.getBlock(), 1, open ? 1 : 0);
            sound = be instanceof ShulkerBoxBlockEntity ? open ? SoundEvents.SHULKER_BOX_OPEN : SoundEvents.SHULKER_BOX_CLOSE
                    : open ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE;
        }
        level.playSound(null, pos, sound, SoundSource.BLOCKS, .6F, .95F);
    }

    /** Takes the Company's property out of the container at {@code pos}, into {@code a}'s keeping. */
    private void rummage(CompanyAgentEntity a, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof Container box)) return;
        List<ItemStack> bag = evidence.computeIfAbsent(a, k -> new ArrayList<>());
        boolean any = false;
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack s = box.getItem(i);
            if (!contraband(s)) continue;
            bag.add(s.copy());
            took.add(s.copy());
            box.setItem(i, ItemStack.EMPTY);
            any = true;
        }
        if (any) {
            box.setChanged();
            level.playSound(null, pos, SoundEvents.BUNDLE_INSERT, SoundSource.HOSTILE, .7F, .8F);
        }
    }

    /**
     * What a search takes back: Helixite (shards, ore, meteorite), dampener guns and their rounds, and the Company's own
     * paper (an investigator's file, an agent's log). Everything else is left where it was.
     */
    public static boolean contraband(ItemStack s) {
        if (s.isEmpty()) return false;
        if (s.is(ModItems.HELIXITE_SHARD.get()) || s.is(ModItems.HELIXITE_METEORITE.get()) || s.is(ModItems.HELIXITE_ORE.get())
                || s.is(ModItems.DEEPSLATE_HELIXITE_ORE.get())) return true;
        if (Nullifier.is(s) || PowerWeapons.isAmmo(s, PowerWeapons.DAMPENER_ROUND)) return true;
        if (!s.is(Items.WRITTEN_BOOK)) return false;
        CustomData data = s.get(DataComponents.CUSTOM_DATA);
        if (data != null && data.copyTag().getBoolean(CompanyRecords.PAPER)) return true;
        WrittenBookContent book = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return book != null && book.author().startsWith("Agent ") && book.title().raw().startsWith("Company File");
    }

    /** "4 Helixite Shard, Nullifier": what was taken, in a line. */
    static String describe(List<ItemStack> stacks) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (ItemStack s : stacks) counts.merge(s.getHoverName().getString(), s.getCount(), Integer::sum);
        List<String> parts = new ArrayList<>();
        counts.forEach((name, n) -> parts.add(n > 1 ? n + " " + name : name));
        return String.join(", ", parts);
    }

    private void openDoor() {
        if (door == null) return;
        BlockState s = level.getBlockState(door);
        if (s.getBlock() instanceof DoorBlock d && !d.isOpen(s)) {
            d.setOpen(lead, level, s, door, true);
            doorOpened = true;
        }
    }

    private void closeDoor() {
        if (!doorOpened || door == null) return;
        doorOpened = false;
        if (!level.hasChunkAt(door)) return;
        BlockState s = level.getBlockState(door);
        if (s.getBlock() instanceof DoorBlock d && d.isOpen(s)) d.setOpen(null, level, s, door, false);
    }

    // ------------------------------------------------------------------
    // Trouble
    // ------------------------------------------------------------------

    @Override boolean stops(CompanyAgentEntity agent, ServerPlayer p) { return fought.contains(p.getUUID()); }

    @Override void hurtBy(ServerPlayer p, CompanyAgentEntity agent) {
        if (fought.add(p.getUUID())) CompanyAttention.raise(p, CompanyAttention.ASSAULT, null, "hurt an agent at a door");
        for (CompanyAgentEntity a : standing()) if (a.getTarget() == null) a.setTarget(p);
        fight();
    }

    /** Someone started a fight: whatever was going on stops. */
    private void fight() {
        if (stage == Stage.FIGHTING || stage == Stage.LEAVING) return;
        if (answer == Answer.NONE) {
            answer = Answer.FOUGHT;
            record = "Attacked us at the door.";
        }
        menacing = false;
        to(Stage.FIGHTING);
        endTalk();
    }

    private void endTalk() {
        Dialogue.Talk t = lead == null ? null : Dialogue.with(lead);
        if (t != null) Dialogue.end(t);
    }

    @Override boolean powerUsed(ServerPlayer p, int cost) {
        if (sawPower || stage == Stage.FIGHTING || stage == Stage.LEAVING || CompanyAttention.hidden(p)) return false;
        boolean eyes = false;
        for (CompanyAgentEntity a : standing()) if (p.distanceToSqr(a) <= 32 * 32 && a.hasLineOfSight(p)) eyes = true;
        boolean camera = drone != null && drone.sees(p);
        if (!eyes && !camera) return false;
        if (p != subject) return true;
        sawPower = true;
        if (answer == Answer.NONE) answer = Answer.POWER;
        record = "Used a power in front of us.";
        menacing = false;
        endTalk();
        if (camera) drone.track(p);
        speak(lead, eyes ? "There it is. That's all we needed." : "Got that on camera. That's all we needed.", 24);
        leaving();
        return true;
    }

    @Override void droneDown(CompanyDrone d, DamageSource source) {
        if (d != drone) return;
        drone = null;
        if (!over && stage != Stage.LEAVING && !CompanyOps.downed(lead)) call(lead, "...That was Company property.", 24);
    }

    @Override void down(CompanyAgentEntity a, DamageSource source) {
        if (!dead.add(a.getUUID())) return;
        if (source.getEntity() instanceof ServerPlayer killer)
            CompanyAttention.raise(killer, CompanyAttention.KILLED, null, "killed an agent at a door");
        // His Nullifier, with what is left in its battery; what he took from the house; and, the one who talks, his log.
        List<ItemStack> drops = new ArrayList<>();
        drops.add(Nullifier.charged(2 + level.random.nextInt(DampenerGeometry.BATTERY_ROUNDS / 2)));
        List<ItemStack> bag = evidence.remove(a);
        if (bag != null) drops.addAll(bag);
        if (a == lead) drops.add(CompanyRecords.log(level, "Agent " + surname));
        CompanyOps.drop(level, a.position(), drops);
        if (answer == Answer.NONE) {
            answer = Answer.FOUGHT;
            record = "Attacked us at the door.";
        }
        if (standing().isEmpty()) {
            record = record + " Neither of us came back.";
            tell(Vec3.atCenterOf(home), 64, "The men who came to your door won't be going back. The Company will notice that.");
            finish(AFTER);
        }
    }

    // ------------------------------------------------------------------
    // How it ends
    // ------------------------------------------------------------------

    private void leaving() {
        if (stage == Stage.LEAVING) return;
        menacing = false;
        to(Stage.LEAVING);
        for (CompanyAgentEntity a : standing()) {
            a.setTarget(null);
            a.standDown();
            a.opensDoors();
            a.walkTo(from, 1.0);
        }
        report();
    }

    /** What they say they did, in their records and to the subject. */
    private void report() {
        if (reported) return;
        reported = true;
        String line = record != null ? record : "Spoke to them.";
        if (search) line += took.isEmpty() ? " Found nothing." : " Took " + describe(took) + ".";
        CompanyRecords.door(level, subject.getName().getString(), line);
        if (!search) return;
        if (took.isEmpty()) subject.sendSystemMessage(Component.literal("They went through your things, and took nothing.")
                .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        else {
            subject.sendSystemMessage(Component.literal("They went through your things. They took " + describe(took) + ".")
                    .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
            // The Company's property in your house: you have been fighting it, or picking up after those who do.
            CompanyAttention.raise(subject, CompanyAttention.FOUND, null, "Company property found in their home");
        }
    }

    /**
     * When they next knock, for the subject and anyone who shares their home: about a week, or two or three days after a
     * threat, a door nobody answered or a home nobody was in; a name that led nowhere brings them back the next day.
     */
    private void reschedule() {
        long clock = Days.clock(level);
        boolean soon = threaten || answer == Answer.AWAY || answer == Answer.IGNORED;
        long next = clock + (soon ? between(level, SOON_MIN, SOON_MAX) : between(level, REST_MIN, REST_MAX));
        CompanyAttention.File f = CompanyAttention.file(subject);
        // Named and found with no power to speak of: the Company drops it.
        if (tipped && !BossLocks.gifted(subject)) CompanyAttention.lower(subject, CompanyAttention.TIP);
        f.namedBy = null;
        f.wastedTip = wasted;
        f.knockDue = wasted ? clock + Days.DAY : next;
        double shared = CompanyOps.SHARED_HOME * CompanyOps.SHARED_HOME;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (p == subject) continue;
            BlockPos h = CompanyOps.home(p);
            CompanyAttention.File o = CompanyAttention.file(p);
            if (h != null && h.distSqr(home) <= shared && o.namedBy == null) o.knockDue = Math.max(o.knockDue, next);
        }
        CompanyAttention.get(level.getServer()).setDirty();
    }

    @Override void finish(long rest) {
        if (over) return;
        menacing = false;
        endTalk();
        if (!reported) report();
        closeDoor();
        reschedule();
        super.finish(rest);
    }

    @Override void callOff() {
        if (answer == Answer.NONE) answer = Answer.AWAY;
        if (record == null) record = "Called off.";
        super.callOff();
    }

    /**
     * Moves it on (admin, tests, previews): coming, they are at the door and knocking; knocking, the last knock goes
     * unanswered. Returns false if there is nothing to hurry.
     */
    public boolean hurry() {
        if (over) return false;
        if (stage == Stage.COMING) {
            Vec3 k = knockSpot(), g = gate();
            lead.teleportTo(k.x, k.y, k.z);
            if (!CompanyOps.downed(partner)) partner.teleportTo(g.x, g.y, g.z);
            if (door != null) to(Stage.KNOCKING);
            return true;
        }
        if (stage == Stage.KNOCKING) {
            knocks = KNOCKS;
            stageAge = KNOCK_EVERY * KNOCKS - 2;
            return true;
        }
        return false;
    }

    /** For the admin status. */
    public String describe() {
        return stage.name().toLowerCase() + (answer != Answer.NONE ? ", " + answer.name().toLowerCase() : "")
                + (stage == Stage.SEARCHING ? ", " + searched + " searched" : "");
    }
}
