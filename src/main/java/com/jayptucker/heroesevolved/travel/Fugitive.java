package com.jayptucker.heroesevolved.travel;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.company.Pursuit;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftNames;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.gifted.Renegades;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.radio.BandChatter;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.Growth;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The fugitive (December 2026): someone alone on the road, running from the Company, their gift a week old. Meet them
 * and they stop and ask you, face to face, what to do, while two agents come up the road behind them ({@link Pursuit}).
 * <ul>
 *   <li><b>Hide here:</b> they lie down in the long grass. The agents stop and question you: say nobody came this way
 *   and they search, find nothing and go (a small mark in your file for lying to them); or tell them where to look.</li>
 *   <li><b>Fight with me:</b> their gift wakes and they stand with you. The agents bring them down first and take them
 *   worn out ({@link Pursuit#WORN}); put both agents down and they go on.</li>
 *   <li><b>Keep running:</b> they run on, and the agents ask you which way they went: send them the wrong way or the
 *   right one.</li>
 * </ul>
 * Brought safe to their village, they settle there, its guardian. Handed over, the Company is pleased with you (your file
 * lighter, an envelope of emeralds) and holds them in a camp ({@code company/Camp}), where anyone can still get them out.
 * What the player sees: {@code docs/travellers.md}, "A fugitive".
 */
public final class Fugitive extends Party {
    public enum Choice { NONE, HIDE, FIGHT, RUN }

    /** The agents come up the road this long after they are met (sooner if they stand and fight). */
    public static final int PURSUIT_AFTER = 260, FIGHT_PURSUIT = 80;
    /** The lead agent questions whoever met them once he is this near them. */
    public static final double QUESTION = 7;
    /** Hidden and lied for, the agents search this long before they give up. */
    public static final int SEARCH = 200;
    /** Lying to the Company; handing someone over to it (taken off your file); the envelope. */
    public static final float LIED = 3, HANDED_OVER = 10;
    public static final int ENVELOPE = 4;
    /** How fast they run along the road (a walking party is {@link Party#PACE}). */
    public static final double RUN = 0.085;
    /**
     * Met (anyone within {@link Party#TOLD}), they run up to whoever it was and ask once this near: a conversation only
     * holds within ten blocks, so one begun from further off shut at once. Further off than {@code GIVE_UP}, they run on.
     */
    public static final double ASK = 4, GIVE_UP = 40;

    Villager runner;
    ResourceLocation gift;
    String name, fullName;
    ServerPlayer met;
    Choice choice = Choice.NONE;
    int pursueAt = -1;
    Pursuit pursuit;
    boolean questioned, settled, handedOver, lied;
    Vec3 hideAt;

    private Fugitive(ServerLevel level, Vec3 start, BlockPos bell) { super(level, start, bell); }

    @Override public Party.Kind kind() { return Party.Kind.FUGITIVE; }
    public Villager runner() { return runner; }
    public Choice choice() { return choice; }
    public Pursuit pursuit() { return pursuit; }
    public boolean settled() { return settled; }
    public boolean handedOver() { return handedOver; }
    public String name() { return name; }
    public ServerPlayer met() { return met; }

    static Fugitive start(ServerLevel level, Vec3 at, BlockPos bell) {
        Fugitive f = new Fugitive(level, at, bell);
        do f.gift = GiftedMobs.randomPower(level.random);
        while (f.gift.equals(ModAbilities.RADIATION_ID));
        f.fullName = GiftNames.roll(f.gift, level.random);
        f.name = f.fullName.split(" ", 2)[0];
        Villager v = EntityType.VILLAGER.create(level);
        if (v == null) return null;
        v.moveTo(at.x, at.y, at.z, 0, 0);
        v.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        v.setCustomName(Component.literal(f.name));
        v = Travellers.add(level, v);
        if (v == null) return null;
        GiftedVillagers.give(v, f.gift);
        f.runner = v;
        f.members.add(v);
        return f;
    }

    @Override String intro() { return "Someone is running down the road toward " + village + ", alone, looking back over their shoulder."; }

    @Override double pace() {
        if (choice == Choice.HIDE && !handedOver || Dialogue.with(runner) != null || met != null && choice == Choice.NONE) return 0;
        return RUN;
    }

    @Override void met(ServerPlayer p) {
        if (met != null || runner == null) return;
        met = p;
        pursueAt = age + PURSUIT_AFTER;
        Shouts.say(level, runner, "You! Please, wait!", 40);
        approach();
    }

    /** Met and not yet asked: they run up to whoever it was, and ask face to face. */
    private void approach() {
        if (met.isRemoved() || !met.isAlive() || met.level() != level || runner.distanceTo(met) > GIVE_UP) {
            choose(Choice.RUN);
            return;
        }
        if (runner.distanceTo(met) > ASK) { goTo(runner, met.position(), 0.9F); return; }
        runner.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
        runner.getNavigation().stop();
        runner.getLookControl().setLookAt(met);
        talk(met);
    }

    /** Face to face: what happened to them, and what they should do. */
    void talk(ServerPlayer p) {
        Dialogue.Script s = new Dialogue.Script()
                .say("Please. You have to help me. Two men in suits. They've followed me since the river.")
                .say("Last week " + happened(gift) + ". The next morning, they were at my door.")
                .ask("They'll be here any second. What do I do?", null,
                        Dialogue.option("Hide here. I'll handle them.", then -> {
                            choose(Choice.HIDE);
                            then.say("In the grass, then. Don't let them look too close.");
                        }),
                        Dialogue.option("Stand and fight. I'm with you.", then -> {
                            choose(Choice.FIGHT);
                            then.say("Okay. Okay! I can do this. I think I can do this.");
                        }),
                        Dialogue.option("Keep running. Not my problem.", then -> {
                            choose(Choice.RUN);
                            then.say("...Right. Of course.");
                        }));
        Dialogue.start(p, runner, Component.literal(name), 112, s, () -> { if (choice == Choice.NONE) choose(Choice.RUN); });
    }

    /** What their gift did, the way they'd tell it. */
    static String happened(ResourceLocation gift) {
        String id = gift.getPath();
        if (id.contains("pyro")) return "my hands caught fire, and didn't burn";
        if (id.contains("cryo")) return "the river froze under my feet";
        if (id.contains("flight")) return "I woke up pressed against the ceiling";
        if (id.contains("speed")) return "I ran to the next village and back before the kettle boiled";
        if (id.contains("electro")) return "every lamp in the house blew when I lost my temper";
        if (id.contains("hydro")) return "the well water rose up to meet my bucket";
        if (id.contains("telekinesis")) return "the cups moved when I looked at them";
        if (id.contains("telepathy")) return "I heard what my neighbours were thinking";
        if (id.contains("regeneration")) return "I cut my hand to the bone, and it closed while I watched";
        if (id.contains("invisibility")) return "I looked in the mirror and nobody was there";
        if (id.contains("sonic")) return "I shouted, and every window in the street broke";
        if (id.contains("quake") || id.contains("phasing")) return "I stamped my foot and the ground answered";
        if (id.contains("shape")) return "I caught my reflection, and it was my brother's face";
        if (id.contains("time")) return "the clock stopped when I held my breath";
        if (id.contains("vibe")) return "I saw a fire two days before it happened";
        if (id.contains("aurora")) return "every nail in the barn wall turned to point at me";
        if (id.contains("sunborn")) return "I came in from the field at dusk, still shining";
        if (id.contains("worldwalking")) return "I cut a loaf, and there was a field behind the cut";
        if (id.contains("redshift")) return "I ran for the gate, and looked back, and I was still running";
        if (id.contains("heavyweight")) return "the cart rolled onto my boy, and I picked it up";
        if (id.contains("shade")) return "my shadow waved to me, and I hadn't waved";
        if (id.contains("overgrowth")) return "I leaned on a fence post, and it put out leaves";
        if (id.contains("entropy")) return "I shook a man's hand, and his watch fell to bits on the floor";
        if (id.contains("duplication")) return "I came home from the mill, and I was already sat at the table";
        if (id.contains("mirage")) return "they were coming up the lane, and I wished there was a wall there, and they walked round it";
        return "something woke up in me that I can't explain";
    }

    void choose(Choice c) {
        if (choice != Choice.NONE || runner == null) return;
        choice = c;
        switch (c) {
            case HIDE -> {
                // A few steps off the road, down in the long grass.
                Vec3 right = new Vec3(-heading.z, 0, heading.x);
                hideAt = com.jayptucker.heroesevolved.company.CompanyOps.ground(level, center.x + right.x * 5, center.z + right.z * 5, center.y);
                runner.addTag(Pursuit.HIDING);
                hide();
            }
            case FIGHT -> {
                GiftedMobs.bestow(runner, gift, Rarity.roll(runner.getRandom(), Rarity.RARE), false, Gift.Origin.GUARDIAN, bell, fullName);
                runner.addTag(Pursuit.RESISTS);
                pursueAt = Math.min(pursueAt, age + FIGHT_PURSUIT);
                Shouts.say(level, runner, "Let them come.", 60);
            }
            case RUN -> Shouts.say(level, runner, "They're coming!", 60);
            case NONE -> { }
        }
    }

    private void hide() {
        if (runner == null || !runner.isAlive()) return;
        runner.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60, 0, false, false));
        if (hideAt != null) goTo(runner, hideAt, 0.8F);
    }

    @Override void walk() {
        if (runner == null || !runner.isAlive() || runner.isRemoved()) return;
        if (choice == Choice.HIDE && !handedOver) { hide(); return; }
        if (choice == Choice.NONE && met != null && Dialogue.with(runner) == null) { approach(); return; }
        if (pace() <= 0) return;
        goTo(runner, slot(runner, 0), 0.85F);
    }

    @Override void business() {
        if (runner == null || !runner.isAlive()) return;
        if (choice == Choice.HIDE && !handedOver && age % 20 == 0) hide();
        if (pursueAt >= 0 && age >= pursueAt && pursuit == null && met != null && stage == Stage.ROAD) {
            pursueAt = -1;
            pursuit = Pursuit.start(level, met, List.of(runner), center.subtract(heading.scale(30)));
            if (pursuit != null) pursuit.headedFor(bell, village).called(name);
        }
        if (pursuit == null) return;
        if (!questioned && (choice == Choice.HIDE || choice == Choice.RUN) && met != null && !met.isRemoved()) {
            CompanyAgentEntity lead = pursuit.lead();
            if (lead != null && lead.distanceTo(met) <= QUESTION) question(lead);
        }
        // Hidden and lied for: once they've gone, they come out and go on.
        if (choice == Choice.HIDE && lied && pursuit.over() && runner.getTags().contains(Pursuit.HIDING)) {
            runner.removeTag(Pursuit.HIDING);
            runner.removeEffect(MobEffects.INVISIBILITY);
            choice = Choice.RUN;
            Shouts.say(level, runner, "They're gone? You didn't tell them. Thank you.", 80);
        }
    }

    /** The lead agent stops and asks whoever met them: the choice to lie for them, or hand them over. */
    void question(CompanyAgentEntity lead) {
        questioned = true;
        pursuit.hold(true);
        lead.face(met);
        boolean hidden = choice == Choice.HIDE;
        Dialogue.Script s = new Dialogue.Script()
                .say("Company business. We're looking for someone. Scared, running. They came this way.");
        if (hidden)
            s.ask("Seen anyone?", null,
                    Dialogue.option("No. Nobody came this way.", then -> { lie(); then.say("Hm. We'll have a look round all the same."); }),
                    Dialogue.option("They're in the grass, right there.", then -> { handOver(); then.say("The Company appreciates your cooperation."); }));
        else
            s.ask("Which way did they go?", null,
                    Dialogue.option("Never saw anyone.", then -> { lie(); then.say("Of course you didn't."); }),
                    Dialogue.option("That way. Toward " + village + ".", then -> { handOver(); then.say("The Company appreciates your cooperation."); }));
        Dialogue.start(met, lead, Component.literal("Agent"), 84, s, () -> {
            if (!lied && !handedOver) lie();
            if (pursuit != null) pursuit.hold(false);
        });
    }

    /** They're told nobody came by: hidden, they search and give up; running, they go after them anyway. */
    void lie() {
        if (lied || handedOver) return;
        lied = true;
        if (met != null) CompanyAttention.raise(met, LIED, null, "lied to the Company");
        if (pursuit != null) {
            pursuit.hold(false);
            if (choice == Choice.HIDE) pursuit.giveUp(SEARCH, "Nothing here. Keep moving.");
        }
    }

    /**
     * Handed over: they come out of hiding (or are run down), and the agents take them to a camp. The Company is pleased
     * with whoever did it: their file lighter, and an envelope.
     */
    void handOver() {
        if (handedOver || lied) return;
        handedOver = true;
        if (runner != null) {
            runner.removeTag(Pursuit.HIDING);
            runner.removeEffect(MobEffects.INVISIBILITY);
            Shouts.say(level, runner, "You... how could you?", 80);
        }
        if (pursuit != null) {
            if (met != null) pursuit.cooperated(met);
            pursuit.hold(false);
        }
        if (met != null && !met.isRemoved()) {
            CompanyAttention.set(met, Math.max(0, CompanyAttention.of(met) - HANDED_OVER));
            ItemStack envelope = new ItemStack(Items.EMERALD, ENVELOPE);
            if (!met.getInventory().add(envelope)) met.drop(envelope, false);
            met.sendSystemMessage(Component.literal("The agent presses an envelope into your hand. Inside: " + ENVELOPE + " emeralds.")
                    .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        }
    }

    /** Safe at the village: they settle there, its guardian, and the Company won't look for them there. */
    @Override void arrive() {
        if (runner == null || !runner.isAlive() || runner.isRemoved()) return;
        settled = true;
        runner.removeTag(Pursuit.HIDING);
        runner.removeTag(Pursuit.RESISTS);
        Travellers.release(runner, false);
        com.jayptucker.heroesevolved.village.Settlers.takeIn(level, bell, runner);
        Renegades.guard(runner, gift, bell, Rarity.roll(runner.getRandom(), Rarity.UNCOMMON), fullName, false);
        if (pursuit != null) pursuit.reached();
        Growth.sheltered(level, bell);
        List<ServerPlayer> there = near(24);
        ServerPlayer hero = met != null && there.contains(met) ? met
                : there.stream().min(java.util.Comparator.comparingDouble(p -> p.position().distanceToSqr(center))).orElse(null);
        VillageMemory.record(level, bell, "the stranger on the run", VillageMemory.Outcome.SAVED, hero, there, 1, 1);
        for (ServerPlayer p : there)
            p.sendSystemMessage(Component.literal(name + " reaches " + village + ". They'll stay, and their gift will guard it.").withStyle(ChatFormatting.GREEN));
        BandChatter.news(level, bell, village + " has a new face. Keeps to themselves. Nobody's asking questions.", 24_000);
        over();
    }

    @Override Mob lead() { return runner != null && runner.isAlive() && !runner.isRemoved() ? runner : null; }

    @Override boolean lost() { return runner == null || !runner.isAlive() || runner.isRemoved(); }

    @Override void gone() {
        if (pursuit != null && !pursuit.over()) pursuit.cancel();
        super.gone();
    }

    @Override void fell() {
        if (settled) return;
        for (ServerPlayer p : near(64))
            p.sendSystemMessage(Component.literal("The Company has " + name + ".").withStyle(ChatFormatting.GRAY));
        BandChatter.news(level, bell, "They caught someone on the road to " + village + ". Nobody knew their name.", 24_000);
    }

    /** Has them choose as if asked (tests, previews, admin). */
    public void decide(Choice c) { choose(c); }

    /** Brings the agents now (tests, previews). */
    public void pursueNow() { if (pursueAt >= 0 || pursuit == null) pursueAt = age; }

    /** As if asked by the agents: true to lie for them, false to hand them over (tests). */
    public void answer(boolean lieForThem) {
        questioned = true;
        if (lieForThem) lie();
        else handOver();
    }
}
