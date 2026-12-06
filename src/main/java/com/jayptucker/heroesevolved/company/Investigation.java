package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.telepathy.TelepathyFocus;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The first thing the Company does about someone it has noticed: a man in a dark suit walks into the village where a
 * big move was seen, lets a drone up to circle the spot ({@link CompanyDrone}), questions three of the villagers who were
 * there (question and answer over their heads), makes notes at the spot and walks away. What he leaves with depends on
 * the player: his notes (only what he was told, if his drone was shot down), nothing (a village that owes them covers for
 * them; a telepath takes the afternoon out of his head; someone lifted his notebook where he couldn't see), or nothing
 * ever again (killed). His notebook is the Company's file on them ({@link #file}): whoever takes it can read it.
 */
public final class Investigation extends CompanyOps.Op {
    public enum Stage { ARRIVING, QUESTIONING, NOTES, FIGHTING, LEAVING }
    public static final int QUESTIONS = 3, ASK = 60, ANSWER = 60, NOTES_TICKS = 80, WALK_MAX = 1200, ASK_REACH = 32;
    public static final double START_DISTANCE = 30, TALK = 2.8, GREET = 6;
    /** A telepath with a thread this deep on him can wipe what he learnt. */
    public static final int WIPE_FOCUS = 30;
    private static final String[] QUESTION = {"Did you see who did this?", "Anyone round here with... unusual talents?",
            "Take your time. What did you see?"};
    private static final String[] COVER = {"Never saw a thing, mister.", "Nothing happened here.", "Must've been the weather."};
    /** An investigator's name, for the file he signs. */
    private static final String[] SURNAME = {"Halloran", "Mercer", "Dunleavy", "Okafor", "Price", "Lindqvist", "Varga", "Teague"};
    /** Within this, a hand can reach his notebook. */
    public static final double REACH = 3.5;

    final BlockPos site, bell;
    final String village;
    CompanyAgentEntity agent;
    Stage stage = Stage.ARRIVING;
    int stageAge, askAge, calmFor;
    final List<Villager> asked = new ArrayList<>();
    Villager asking;
    boolean covered, wiped, sawPower, spoke, fought, killed, lifted, noticedLift, droneTried;
    /** Whether his drone is still up to photograph the spot (shot down, he has only what he is told). */
    boolean photos = true;
    CompanyDrone drone;
    /** What the villagers told him, in order: his file's statements. */
    final List<String> said = new ArrayList<>();
    Vec3 exit;

    private Investigation(ServerLevel level, ServerPlayer subject, BlockPos site, BlockPos bell) {
        super(level, subject);
        this.site = site.immutable();
        this.bell = bell.immutable();
        this.village = VillageMemory.of(level, bell).name();
    }

    @Override public CompanyOps.Kind kind() { return CompanyOps.Kind.INVESTIGATION; }
    public Stage stage() { return stage; }
    public CompanyAgentEntity agent() { return agent; }
    public boolean covered() { return covered; }
    public boolean wiped() { return wiped; }
    public int questioned() { return asked.size(); }
    /** The villager he is questioning now, or null. */
    public Villager asking() { return asking; }
    public BlockPos site() { return site; }
    public boolean lifted() { return lifted; }
    public boolean photos() { return photos; }
    public CompanyDrone drone() { return drone; }

    /**
     * Sends an investigator to {@code site} in the village round {@code bell}, about {@code subject}, walking in from
     * {@code from} (null: thirty blocks out, on the far side from them). Null if they already have an operation.
     */
    public static Investigation start(ServerLevel level, ServerPlayer subject, BlockPos site, BlockPos bell, Vec3 from) {
        if (CompanyOps.current(subject) != null || !CompanyOps.prepare(level, site, subject)) return null;
        Investigation op = new Investigation(level, subject, site, bell);
        // The village stays loaded while he is there, wherever the player has gone.
        op.keep(bell, "village");
        Vec3 spot = Vec3.atBottomCenterOf(site);
        if (from == null) {
            double angle = Math.atan2(spot.z - subject.getZ(), spot.x - subject.getX()) + (level.random.nextDouble() - 0.5);
            from = CompanyOps.out(level, spot, angle, START_DISTANCE);
            if (!CompanyOps.ready(level, BlockPos.containing(from))) from = CompanyOps.out(level, spot, angle, 12);
        }
        op.exit = from;
        op.agent = op.spawn(CompanyAgentEntity.Role.GUARD, from, CompanyOps.yaw(from, spot));
        if (op.agent == null) { op.finish(0); return null; }
        // His gun on his hip, his notebook in his hand.
        op.agent.holster();
        op.agent.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WRITABLE_BOOK));
        VillageMemory.Village v = VillageMemory.near(level, bell);
        op.covered = v != null && v.owes(subject.getUUID());
        CompanyOps.add(op);
        if (subject.distanceToSqr(spot) <= 96 * 96)
            op.tell(spot, 96, "A man in a dark suit is walking into " + op.village + ", toward where you were seen.");
        return op;
    }

    private Vec3 spot() { return Vec3.atBottomCenterOf(site); }

    private void to(Stage next) {
        stage = next;
        stageAge = 0;
    }

    @Override void tick() {
        if (agent == null || CompanyOps.downed(agent)) {
            if (!killed) callOff();
            return;
        }
        stageAge++;
        // His drone goes up as he comes into the village, and circles the spot while he works.
        if (!droneTried && stage != Stage.LEAVING && (agent.distanceToSqr(spot()) <= 24 * 24 || stageAge > 100)) {
            droneTried = true;
            drone = launch(agent.position());
            if (drone != null) {
                drone.orbit(spot(), CompanyGeometry.INVESTIGATION_ORBIT, CompanyGeometry.INVESTIGATION_HEIGHT);
                if (subject.distanceToSqr(spot()) <= 96 * 96)
                    tell(spot(), 64, "He opens a case and lets something go: a drone climbs over the roofs and circles where you were seen.");
            }
        }
        if (stage != Stage.FIGHTING && stage != Stage.LEAVING && agent.getTarget() != null) {
            letGo();
            fought = true;
            to(Stage.FIGHTING);
        }
        if (!wiped && stage != Stage.LEAVING && age % 10 == 0) wipe();
        if (over) return;
        switch (stage) {
            case ARRIVING -> {
                agent.walkTo(spot(), 0.9);
                if (agent.distanceToSqr(spot()) <= 16 || stageAge > WALK_MAX) to(Stage.QUESTIONING);
            }
            case QUESTIONING -> question();
            case NOTES -> notes();
            case FIGHTING -> {
                agent.stopWalking();
                if (agent.getTarget() == null || !agent.getTarget().isAlive()) {
                    if (++calmFor > 200) to(Stage.LEAVING);
                } else calmFor = 0;
            }
            case LEAVING -> {
                agent.walkTo(exit, 1.0);
                if (agent.distanceToSqr(exit) <= 9 || stageAge > WALK_MAX) resolve();
            }
        }
        if (!spoke && stage != Stage.FIGHTING && stage != Stage.LEAVING && subject.distanceToSqr(agent) <= GREET * GREET
                && !CompanyAttention.hidden(subject)) {
            spoke = true;
            speak(agent, "Afternoon. Quite a mess. You wouldn't know anything about it?", 12);
        }
    }

    // ------------------------------------------------------------------
    // Questions
    // ------------------------------------------------------------------

    private void question() {
        if (asking == null) {
            if (asked.size() >= QUESTIONS || (asking = next()) == null) { to(Stage.NOTES); return; }
            askAge = 0;
        }
        if (!asking.isAlive()) { asking = null; return; }
        boolean close = agent.distanceTo(asking) <= TALK;
        if (askAge == 0 && !close && stageAge < 400) {
            agent.walkTo(asking.position(), 0.9);
            hold(asking);
            return;
        }
        // Talking: both stand still and face each other.
        agent.stopWalking();
        agent.face(asking);
        hold(asking);
        askAge++;
        if (askAge == 1) Shouts.talk(level, agent, QUESTION[asked.size() % QUESTION.length], ASK);
        if (askAge == ASK) {
            String a = answer(asked.size());
            said.add(a);
            Shouts.talk(level, asking, a, ANSWER);
        }
        if (askAge >= ASK + ANSWER) {
            asked.add(asking);
            asking = null;
            stageAge = 0;
        }
    }

    /** The nearest villager who was there and hasn't been asked: awake, grown, within reach of the spot. */
    private Villager next() {
        Villager best = null;
        for (Villager v : level.getEntitiesOfClass(Villager.class, agent.getBoundingBox().inflate(ASK_REACH + 16),
                v -> v.isAlive() && !v.isBaby() && !v.isSleeping() && !com.jayptucker.heroesevolved.village.Villagers.inStasis(v)
                        && !asked.contains(v) && v.distanceToSqr(spot()) <= ASK_REACH * ASK_REACH
                        && !v.getTags().contains(CompanyOps.PRISONER_TAG)))
            if (best == null || v.distanceToSqr(agent) < best.distanceToSqr(agent)) best = v;
        return best;
    }

    /** Keeps {@code v} where they are, looking at him. */
    private void hold(Villager v) {
        var brain = v.getBrain();
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(agent, true));
        v.getNavigation().stop();
    }

    private void letGo() {
        if (asking != null) asking.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
        asking = null;
    }

    /** What the {@code n}th villager says: nothing, if the village owes the subject; otherwise, the truth. */
    String answer(int n) {
        if (covered && !sawPower) return COVER[n % COVER.length];
        String name = subject.getName().getString();
        return switch (n % 3) {
            case 0 -> "It was " + name + "! " + seen() + "!";
            case 1 -> "Everyone saw. " + name + ".";
            default -> "Ask " + name + ". They live up the way.";
        };
    }

    /** What a villager saw the subject's power do. */
    private String seen() {
        ResourceLocation power = PlayerAbilityService.getData(subject).assignedPower().map(e -> e.getKey()).orElse(null);
        if (power == null) return "They did things nobody should do";
        String[][] said = {
                {"pyrokinesis", "Fire, out of their hands"}, {"cryokinesis", "Ice, out of nowhere"},
                {"electrokinesis", "Lightning from their fingers"}, {"flight", "They flew right over the roofs"},
                {"superspeed", "Too fast to see"}, {"radiation", "They glowed like the sun"},
                {"quake", "The ground shook under us"}, {"hydrokinesis", "The water moved for them"},
                {"telekinesis", "Things flew about on their own"}, {"sonic", "A sound that broke every window"},
                {"time", "They were here, then they were there"}, {"phasing", "The earth stood up for them"}};
        for (String[] s : said) if (power.getPath().contains(s[0])) return s[1];
        return "They did things nobody should do";
    }

    private void notes() {
        // He reaches for his notebook to write, and it isn't there.
        if (lifted) {
            noticedLift = true;
            agent.stopWalking();
            speak(agent, "...Where's my notebook?", 16);
            to(Stage.LEAVING);
            return;
        }
        if (agent.distanceToSqr(spot()) > 9 && stageAge < 200) { agent.walkTo(spot(), 0.9); return; }
        agent.stopWalking();
        if (stageAge % 20 == 1) level.playSound(null, agent.getX(), agent.getY(), agent.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 1, 1);
        if (stageAge % 40 == 20) {
            // A photograph of the spot.
            Vec3 eye = agent.getEyePosition();
            level.sendParticles(ParticleTypes.FLASH, eye.x, eye.y, eye.z, 1, 0, 0, 0, 0);
            level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.NEUTRAL, 1, 1.6F);
        }
        if (stageAge >= NOTES_TICKS + 200 || (stageAge >= NOTES_TICKS && agent.distanceToSqr(spot()) <= 9)) to(Stage.LEAVING);
    }

    // ------------------------------------------------------------------
    // How it ends
    // ------------------------------------------------------------------

    /** A telepath with a deep thread on him takes what he learnt. */
    private void wipe() {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(agent) > 48 * 48 || TelepathyFocus.focus(p, agent) < WIPE_FOCUS) continue;
            wiped = true;
            letGo();
            agent.setTarget(null);
            p.sendSystemMessage(Component.literal("You take the afternoon out of the agent's head. He looks round as if he has forgotten why he came.")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            to(Stage.LEAVING);
            return;
        }
    }

    @Override boolean powerUsed(ServerPlayer p, int cost) {
        if (sawPower || wiped || stage == Stage.LEAVING || CompanyAttention.hidden(p)) return false;
        boolean eyes = p.distanceToSqr(agent) <= 32 * 32 && agent.hasLineOfSight(p), camera = drone != null && drone.sees(p);
        if (!eyes && !camera) return false;
        if (p != subject) return true;
        sawPower = true;
        letGo();
        if (camera) drone.track(p);
        speak(agent, eyes ? "There you are." : "Got you on camera. That'll do.", 24);
        to(Stage.LEAVING);
        return true;
    }

    @Override void droneDown(CompanyDrone d, DamageSource source) {
        if (d != drone) return;
        photos = false;
        drone = null;
        if (over || stage == Stage.LEAVING) return;
        if (subject.distanceToSqr(spot()) <= 96 * 96) tell(spot(), 64, "The drone over " + village + " drops out of the sky in a shower of sparks.");
        speak(agent, "...That was Company property.", 24);
    }

    // ------------------------------------------------------------------
    // His notebook
    // ------------------------------------------------------------------

    /**
     * Whether he can't see {@code p}'s hand at his pocket: they are hidden (Invisibility's cloak, invisible), he is held
     * in stopped time or stunned, or they are behind him.
     */
    public boolean unseen(ServerPlayer p) {
        if (CompanyAttention.hidden(p) || com.jayptucker.heroesevolved.time.TimeStopService.isStopped(agent)
                || com.jayptucker.heroesevolved.weapons.Stun.held(agent)) return true;
        Vec3 look = agent.getViewVector(1).multiply(1, 0, 1), to = p.position().subtract(agent.position()).multiply(1, 0, 1);
        if (look.lengthSqr() < 1e-6 || to.lengthSqr() < 1e-6) return false;
        return look.normalize().dot(to.normalize()) < CompanyGeometry.BEHIND;
    }

    /**
     * {@code p} reaches for his notebook. Where he can't see them ({@link #unseen}), they have it: the Company's file on
     * the subject, and he goes on without noticing until he next reaches for it to write. To his face, he keeps it, and
     * if they are the subject, he knows them now. True if they got it.
     */
    public boolean lift(ServerPlayer p) {
        if (over || lifted || wiped || killed || stage == Stage.FIGHTING || stage == Stage.LEAVING || p.isSpectator()
                || p.distanceToSqr(agent) > REACH * REACH) return false;
        if (!unseen(p)) {
            agent.face(p);
            speak(agent, "I'll keep that, thank you.", 12);
            if (p == subject && !sawPower) {
                sawPower = true;
                letGo();
                CompanyAttention.raise(p, CompanyAttention.AGENT_SAW, site, "an investigator caught you reaching for his notes");
                speak(agent, "And I know your face now.", 12);
                to(Stage.LEAVING);
            }
            return false;
        }
        lifted = true;
        agent.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        ItemStack file = file();
        if (!p.getInventory().add(file)) p.drop(file, false);
        level.playSound(null, agent.getX(), agent.getY() + 1, agent.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, .4F, 1.4F);
        p.sendSystemMessage(Component.literal("You lift the notebook out of his hand. He hasn't noticed. Yet.")
                .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        return true;
    }

    /**
     * The file he is keeping on the subject (a written book): what was seen and where, who said what, and what the Company
     * means to do next. What a player who takes it learns of how the Company works.
     */
    public ItemStack file() {
        String name = subject.getName().getString(), power = seen();
        String surname = SURNAME[Math.floorMod(agent.getUUID().hashCode(), SURNAME.length)];
        long day = level.getDayTime() / 24_000 + 1;
        List<String> pages = new ArrayList<>();
        pages.add("PRIMATECH PAPER\nInternal. Not for distribution.\n\nSUBJECT: " + name + "\nSTATUS: "
                + CompanyAttention.band(subject).name() + "\nOPENED: day " + day + "\n\nSeen at " + village + ", near "
                + site.getX() + ", " + site.getZ() + ".");
        pages.add("WHAT WAS SEEN\n" + power + ".\n\nWitnesses questioned: " + asked.size() + "."
                + (photos ? "\nPhotographs: taken from the air." : "\nPhotographs: none (drone lost)."));
        StringBuilder statements = new StringBuilder("STATEMENTS");
        if (said.isEmpty()) statements.append("\n(none yet)");
        for (String s : said) statements.append("\n- \"").append(s).append("\"");
        pages.add(statements.toString());
        String next = switch (CompanyAttention.band(subject)) {
            case HUNTED -> "Bring the subject in. At night, at home. Suppressor goes in first.";
            case WATCHED -> "Escalate. Remove the gifted from villages near the subject before the subject finds them first.";
            default -> "Keep watching. If it goes on, we start with the gifted around them, and then we come for them.";
        };
        pages.add("ASSESSMENT\nGift confirmed. Used in front of witnesses.\n\nRECOMMEND\n" + next + "\n\n- Agent " + surname);
        List<net.minecraft.server.network.Filterable<Component>> content = new ArrayList<>();
        for (String page : pages) content.add(net.minecraft.server.network.Filterable.passThrough(Component.literal(page)));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        String title = "Company File: " + name;
        book.set(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT, new net.minecraft.world.item.component.WrittenBookContent(
                net.minecraft.server.network.Filterable.passThrough(title.length() > 32 ? title.substring(0, 32) : title),
                "Agent " + surname, 0, content, true));
        return book;
    }

    @Override void down(CompanyAgentEntity a, DamageSource source) {
        if (killed) return;
        killed = true;
        ServerPlayer killer = source.getEntity() instanceof ServerPlayer p ? p : null;
        if (killer != null) CompanyAttention.raise(killer, CompanyAttention.KILLED, null, "killed an investigator");
        // His notebook falls with him: whoever picks it up can read it.
        if (!lifted) CompanyOps.drop(level, a.position(), List.of(file()));
        tell(a.position(), 64, "The man who came asking about you won't be going back. The Company will notice that.");
        finish(CompanyOps.AFTER_INVESTIGATION);
    }

    private void resolve() {
        String line;
        if (lifted) {
            CompanyAttention.lower(subject, CompanyAttention.LIFTED);
            line = "The man in the dark suit leaves " + village + " patting his empty pockets. Somebody has the Company's file on you.";
        } else if (wiped) {
            CompanyAttention.lower(subject, CompanyAttention.WIPED);
            line = "The man in the dark suit leaves " + village + " with an empty notebook, and no idea why he came.";
        } else if (covered && !sawPower && !fought && !com.jayptucker.heroesevolved.trace.Traces.fresh(level, subject.getUUID(), site, 32, 0.3F)) {
            CompanyAttention.lower(subject, CompanyAttention.COVERED);
            line = village + "'s people told the man in the dark suit nothing. He leaves with an empty notebook.";
        } else if (covered && !sawPower && !fought) {
            // The village said nothing, but what they left behind them did (trace/Traces).
            CompanyAttention.raise(subject, CompanyAttention.FILED, null, "an investigator read the traces");
            line = "The villagers said nothing. The ground said plenty. The man in the dark suit leaves " + village + " with his notes.";
        } else if (!photos && !sawPower) {
            // His drone was shot down: he files only what he was told.
            CompanyAttention.raise(subject, CompanyAttention.FILED / 2, null, "an investigator filed what he was told");
            line = "The man in the dark suit leaves " + village + " with what the villagers told him, and no photographs.";
        } else {
            CompanyAttention.raise(subject, CompanyAttention.FILED, null, "an investigator filed his notes");
            line = "The man in the dark suit closes his notebook and leaves " + village + ". He has what he came for.";
        }
        tell(spot(), 96, line);
        com.jayptucker.heroesevolved.radio.BandChatter.news(level, site, "A man in a suit came asking about "
                + subject.getName().getString() + ". He's gone now. Didn't say where.", 48_000);
        CompanyOps.leave(agent);
        finish(CompanyOps.AFTER_INVESTIGATION);
    }

    @Override void callOff() {
        letGo();
        super.callOff();
    }
}
