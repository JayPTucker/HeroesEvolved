package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.capture.DampenerCuffsItem;
import com.jayptucker.heroesevolved.data.LifelongFlags;
import com.jayptucker.heroesevolved.flare.FlareNews;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.formula.FormulaSyringeItem;
import com.jayptucker.heroesevolved.formula.ShantiCureItem;
import com.jayptucker.heroesevolved.formula.SyringeItem;
import com.jayptucker.heroesevolved.radio.BandChatter;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.travel.Wanderer;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.Growth;
import com.jayptucker.heroesevolved.village.Markets;
import com.jayptucker.heroesevolved.village.Mayors;
import com.jayptucker.heroesevolved.village.Projects;
import com.jayptucker.heroesevolved.village.Settlers;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Talking to the people of a town of the new world. Using one opens the dialogue box, as with Peter or Claire, before any
 * trading screen or Minecraft Comes Alive's own menu; those are a reply in it, and crouching still goes straight to them.
 * What someone says is theirs for the day: ask them again and it's the same, ask next door and it isn't.
 * <p>
 * Nobody in the new world has heard of Sylar, the old city or the explosion ({@code docs/2.0-plan.md}): no line here may
 * know more than its speaker could.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TownTalk {
    static final String TALL = "What do you know about the tall ones?";
    static final String CITY = "Do you know anything about an old city that exploded?", WEIRD = "Have you seen anything weird happening around here?",
            BUY = "Do you know where I can go to buy stuff?", SHOP = "What have you got today?", BYE = "Never mind.",
            SCIENCE = "Who would know about the sky, or about powers?";

    /** What people have heard of the Endborn, who has gone looking, and what keeps them off: no two of them tell the same one. */
    static final String[] TALL_TALES = {"Tall ones? I've heard of them. Everybody's heard of them. You won't find anybody who's seen one and can tell you.",
            "My uncle went out to prove there was no such thing. That was six winters ago. We still set his place on Sundays.",
            "Three survey men went looking in the spring, with a map and a lamp each. Nice boys. Bought all my string.",
            "You leave a bowl of water on the step. Not for drinking. Don't ask me, it's just what you do.",
            "They say one of them stood in the road at Harrow's farm, and then it was standing in the kitchen. Nobody opened a door. Well. That's what they say.",
            "There was a ship called the Halcyon Drift, years back, that never came in. Some say weather. The ones who say it isn't weather don't say it after dark.",
            "My gran said they were people who got lost and never stopped being lost. She only told that one in the rain. She felt safer in the rain.",
            "I don't talk about them, and I'll tell you why. The ones who talked about them most are the ones who went to see."},
            TALL_CHILD = {"Mum says if you go looking for them they find you first.", "They're as tall as the lamp posts. Nobody's ever seen one. That's how you know it's true.",
                    "We put a bowl of water out so they can't come in. The cat drinks it."},
            TALL_POLICE = {"There's a file. I've read it once. We used to send people out to look, and then we stopped sending people.",
                    "Three survey men, a baker, somebody's uncle. All of them went to have a look. Don't go and have a look.",
                    "If you're asking whether they're real, I couldn't say. If you're asking whether I lock my door, I do."};

    /** The same once the three survey men are home ({@code reborn/ColdRoom}): instead of whatever said they weren't. */
    static final String[] TALL_BACK = {"Did you hear? The three survey men walked in. On their own feet, in the same coats, and not a day older.",
            "Ned's home. All that time behind a piece of glass, he says, and the first thing he asked for was soup.",
            "Wendell's mother hit him with a tea towel, and then she wouldn't let go of him for an hour."},
            TALL_BACK_CHILD = {"Arlo let me hold his lamp! He was frozen, like a pea. He says it doesn't hurt."},
            TALL_BACK_POLICE = {"Three men I'd stopped looking for walked into my station, one after another. I've torn up the form. I kept the pieces."};
    private static final String SURVEY_MEN = "survey men";

    /** Names for those who have none: a plain villager's name is only their trade. */
    private static final String[] NAMES = {"Ada", "Ruth", "Walter", "June", "Hollis", "Marta", "Eddie", "Pearl", "Simon", "Greta", "Otis", "Vera", "Lyle", "Nora", "Felix",
            "Iris", "Carl", "Dolores", "Hank", "Mabel", "Victor", "Elsie", "Ray", "Tilda", "Jonas", "Bea", "Arthur", "Lena", "Russ", "Coral", "Desmond", "Opal"};

    /** Set once a player has been told that crouching skips the talk. */
    private static final String TOLD = "heroesevolved.told_town_talk";

    private static final List<Dialogue.Talk> TALKING = new ArrayList<>();
    /** Who has met whom, until the server stops. */
    private static final Set<String> MET = new HashSet<>();

    private TownTalk() {}

    // ------------------------------------------------------------------
    // Starting
    // ------------------------------------------------------------------

    /** After everything else a player can do to someone (a favour, a syringe, a story), and before their own menu. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || p.isShiftKeyDown() || p.isSpectator()
                || !(event.getTarget() instanceof Mob who) || !talks(who) || meant(p.getMainHandItem())) return;
        VillageMemory.Village v = town(p.serverLevel(), who);
        if (v == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        talk(p, who, v);
    }

    /** Whether {@code who} is one of a town's people, or its police, and awake. */
    private static boolean talks(Mob who) {
        if (!who.isAlive() || who.isSleeping()) return false;
        return who instanceof PoliceOfficerEntity || who instanceof Villager x && Settlers.counts(x) && !x.isTrading() && Police.protects(x);
    }

    /** Something held out to someone does what it always did to them. */
    private static boolean meant(ItemStack held) {
        var item = held.getItem();
        return held.is(Items.NAME_TAG) || held.is(Items.LEAD) || item instanceof SpawnEggItem || item instanceof SyringeItem || item instanceof FormulaSyringeItem
                || item instanceof ShantiCureItem || item instanceof DampenerCuffsItem || BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("mca");
    }

    /** The town of the new world {@code who} is in, or null: an old village's people keep to their trading. */
    private static @Nullable VillageMemory.Village town(ServerLevel level, Mob who) {
        VillageMemory.Village v = VillageMemory.near(level, who.blockPosition());
        return v == null || TownStructure.planAt(level, v.bell()) == null ? null : v;
    }

    /** Opens the box between {@code p} and {@code who}. */
    static void talk(ServerPlayer p, Mob who, VillageMemory.Village v) {
        ServerLevel level = p.serverLevel();
        if (Dialogue.with(who) != null) { p.displayClientMessage(Component.literal(name(who) + " is talking to someone else."), true); return; }
        if (who.getTarget() != null || who instanceof Villager x && x.getBrain().isActive(Activity.PANIC)) { Shouts.talk(level, who, "Not now!", 40); return; }
        Dialogue.face(who, p);
        Chat chat = new Chat(p, who, v);
        Dialogue.Script s = new Dialogue.Script();
        if (Police.inTrouble(p)) s.say(who instanceof PoliceOfficerEntity ? "You've had your warning. Keep your hands to yourself today and we'll forget it." : "Stay away from me.");
        else chat.menu(s, chat.greeting());
        TALKING.add(Dialogue.start(p, who, Component.literal(name(who)), chat.child ? 128 : 88 + Math.floorMod(who.getUUID().hashCode(), 24), s, chat::done));
    }

    /** What they're called. */
    static String name(Mob who) {
        if (who.hasCustomName() || who.getClass() != Villager.class) return who.getName().getString();
        return NAMES[Math.floorMod(who.getUUID().hashCode(), NAMES.length)];
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        TALKING.removeIf(t -> t.over() || t.player == null || !(t.speaker instanceof Mob));
        for (Dialogue.Talk t : TALKING) Dialogue.face((Mob) t.speaker, t.player);
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { TALKING.clear(); MET.clear(); }

    // ------------------------------------------------------------------
    // One conversation
    // ------------------------------------------------------------------

    private static final class Chat {
        final ServerPlayer p;
        final ServerLevel level;
        final Mob who;
        final VillageMemory.Village v;
        final Shops.@Nullable Trade keeps;
        final boolean officer, child, met;
        final Set<String> asked = new HashSet<>();
        /** What opens once the box has shut. */
        private @Nullable Runnable then;

        Chat(ServerPlayer p, Mob who, VillageMemory.Village v) {
            this.p = p;
            this.level = p.serverLevel();
            this.who = who;
            this.v = v;
            keeps = who instanceof Villager x ? Shops.trade(x) : null;
            officer = who instanceof PoliceOfficerEntity;
            child = who.isBaby();
            met = !MET.add(p.getUUID() + "/" + who.getUUID());
        }

        void done() {
            if (then != null) then.run();
            if (who instanceof Villager && !LifelongFlags.has(p, TOLD)) {
                LifelongFlags.set(p, TOLD);
                p.sendSystemMessage(Component.translatable("message.heroesevolved.town_talk.crouch"));
            }
        }

        /** One of {@code lines}, theirs for today. */
        String pick(int about, String... lines) {
            long day = Days.today(level);
            return lines[(int) Math.floorMod((who.getUUID().getLeastSignificantBits() ^ day * 0x9E3779B97F4A7C15L) * 31 + about * 0x2545F491L >> 7, (long) lines.length)]
                    .replace("{town}", v.name());
        }

        String greeting() {
            long time = level.getDayTime() % 24_000;
            String hour = time < 6_000 ? "Morning" : time < 12_000 ? "Afternoon" : "Evening";
            if (child) return pick(1, "Are you lost?", "Mum says I shouldn't talk to strangers. You don't look that strange.", "Hi! Did you come a long way?");
            if (officer) return pick(1, hour + ". Everything all right?", "Can I help you?", hour + ". You're new in {town}.", "Something you want to report?");
            if (keeps != null) return Shops.open(level) ? pick(1, "Come on in. Can I help you?", hour + "! What can I get you?", "Have a look round. Can I help you find something?")
                    : LastDays.shut(level) ? pick(1, "We're shut. Not for the night. I couldn't tell you for what.", "There's nothing left on the shelves. I heard the windows go, and I stayed where I was.", "Shut. Go indoors. Please go indoors.")
                    : LastDays.late(level) ? pick(1, "Mornings only, now. I want to be home by noon.", "We've shut. Half of it's gone anyway.") : "We're shut for the night. Was it something quick?";
            if (v.standing(p.getUUID()) >= Markets.FRIEND) return pick(1, "It's you! After what you did for us? Ask me anything.", hour + ", friend. What can I do for you?");
            if (met) return pick(2, "Back again? What is it this time?", "You found me again. Can I help you?", "Hello again. Did you get where you were going?");
            return pick(1, "Can I help you?", "Can I help you?", hour + ". Can I help you?", "Hello. You're not from {town}, are you?", "You look lost. Can I help?",
                    hour + ". Don't think I know your face.", "Oh! You made me jump. Can I help you?");
        }

        /** What {@code p} can ask, less what they have already; each answer comes back here. */
        void menu(Dialogue.Script s, String prompt) {
            List<Dialogue.Option> options = new ArrayList<>();
            if (keeps != null && who instanceof Villager keeper) {
                if (Shops.open(level)) options.add(Dialogue.option(SHOP, then -> {
                    then.say(pick(3, "Fresh in this morning. Have a look.", "Here's what's on the shelves. I buy, too.", "Take your time. Prices are on the tags."));
                    this.then = () -> Shops.trade(p, v, keeper, keeps);
                }));
                else topic(options, "When do you open?", then -> then.say(LastDays.shut(level) ? "When that's done with us. If you know when that is, you know more than I do."
                        : LastDays.late(level) ? "First thing in the morning, and shut by noon. What's left, you're welcome to." : "First thing in the morning, and we shut at dusk. Every day."));
            }
            topic(options, CITY, then -> then.say(city()));
            topic(options, WEIRD, then -> then.say(weird()));
            // Only where they have been told of them: by Lily, at the diner (reborn/Reborn).
            if (com.jayptucker.heroesevolved.reborn.Reborn.on(level.getServer()) && tall()) topic(options, TALL, then -> then.say(rumour()));
            if (!asked.contains(BUY)) options.add(Dialogue.option(BUY, then -> { asked.add(BUY); shops(then); }));
            topic(options, SCIENCE, then -> {
                String where = com.jayptucker.heroesevolved.turning.Neighbour.directions(level, v);
                then.say(where == null ? child ? "My teacher. She knows everything." : "Round here? Nobody. Try the bookshop, if we've got one." : child ? "Mister Guynorman! " + where.substring(where.indexOf('.') + 1).trim() : where);
            });
            // Two more things to talk about, different for each of them and each day.
            List<Runnable> more = small(options);
            for (int i = 0, n = 0, from = Integer.parseInt(pick(4, "0", "1", "2", "3", "4", "5", "6", "7")); i < more.size() && n < 2; i++) {
                int before = options.size();
                more.get((from + i) % more.size()).run();
                n += options.size() - before;
            }
            if (who instanceof Villager x) {
                // Their own menu, where they have one: Minecraft Comes Alive's, or a villager's trading.
                boolean person = x.getClass() != Villager.class;
                var job = x.getVillagerData().getProfession();
                if (person || keeps == null && !child && job != VillagerProfession.NONE && job != VillagerProfession.NITWIT)
                    options.add(Dialogue.option(person ? "Can we talk about something else?" : "Would you trade with me?", then -> {
                        then.say(pick(5, "Sure. What is it?", "All right. Go on, then.", "I suppose I've got a minute."));
                        this.then = () -> own(x);
                    }));
            }
            options.add(Dialogue.option(asked.isEmpty() ? BYE : "That's all. Thanks.", then -> then.say(officer ? "Stay safe." : child ? "Bye!"
                    : pick(6, "Take care of yourself.", "See you around.", "Mind how you go.", "Any time."))));
            s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
        }

        private void topic(List<Dialogue.Option> options, String question, Consumer<Dialogue.Script> answer) {
            if (asked.contains(question)) return;
            options.add(Dialogue.option(question, then -> { asked.add(question); answer.accept(then); menu(then, pick(7, "Anything else?", "Was there something else?", "What else?")); }));
        }

        private void own(Villager x) {
            if (!x.isAlive() || x.isTrading() || p.distanceToSqr(x) > 64) return;
            if (!x.interactAt(p, new Vec3(0, 1.2, 0), InteractionHand.MAIN_HAND).consumesAction()) x.interact(p, InteractionHand.MAIN_HAND);
        }

        // --------------------------------------------------------------
        // Answers
        // --------------------------------------------------------------

        private String city() {
            if (child) return pick(10, "Whoa. Exploded? Like, all of it?", "No! Was anyone in it?", "There's a city? With lifts?");
            if (officer) return pick(10, "If a city had blown up, I'd have a form for it. I don't have a form for it.", "Not in my district, and not in anyone else's I've heard of. Where did you get that?",
                    "No. But if you know something about explosives, I'd like you to tell me now.");
            return pick(10, "An old city? No. The oldest thing round here is the town hall.", "Exploded? I think I'd have heard that.",
                    "There's no city out there. There's us, and then a long walk, and then the next town.", "Are you feeling all right? You look like you fell out of something.",
                    "My gran had a story for everything: floods, wolves, a cow that could count. Never a city blowing up.", "Is this from a book? Try the bookshop. It sounds like a book.",
                    "No. And I've lived in {town} long enough to have heard it from somebody.", "What a thing to ask a person before lunch. No, never.");
        }

        /** Whether anybody here talks about the tall ones yet: not before Lily has ({@code reborn/Reborn.rumours}). */
        private boolean tall() { return com.jayptucker.heroesevolved.reborn.Reborn.rumours(level.getServer()); }

        /** What they have heard of the Endborn. Nobody has met one and come back to say so, and nobody links them to {@code p}. Every line is a clue. */
        private String rumour() {
            String[] all = child ? TALL_CHILD : officer ? TALL_POLICE : TALL_TALES;
            if (!com.jayptucker.heroesevolved.reborn.Reborn.from(level.getServer(), com.jayptucker.heroesevolved.reborn.Beat.FAR)) return pick(21, all);
            List<String> now = new ArrayList<>(List.of(child ? TALL_BACK_CHILD : officer ? TALL_BACK_POLICE : TALL_BACK));
            for (String line : all) if (!line.contains(SURVEY_MEN)) now.add(line);
            return pick(21, now.toArray(String[]::new));
        }

        /** What they say once the readings are out (flare/FlareWatch); before that nobody in town may say a flare is coming. */
        private String flare() {
            if (child) return pick(13, "The sun's going to burp. A big one. Mum says it's not funny.", "Are you digging a cellar too? Ours has a shelf for the cat.", "The survey men knew and didn't tell. That's lying.");
            if (officer) return pick(13, "A flare. " + (FlareWatch.counting(level.getServer()) && FlareNews.stage(level.getServer()) == FlareNews.Stage.WEEKS ? "Two weeks and a bit" : "It's coming") + ", the papers said. I've had the survey's men in my station telling me it was a clerical error.",
                    "I asked the Bureau for a comment. They asked me for my badge number. So I believe it.", "Nobody panics in {town}. That's an order, and I'm saying it to myself as well.");
            return pick(13, FlareNews.street(level.getServer()));
        }

        private String weird() {
            if (FlareWatch.turned(level.getServer())) return child ? pick(13, "The sun's better now. I drew it.", "Mum cried. Good crying.") : officer
                    ? pick(13, "Nothing to report. I can't tell you how much I like saying that.") : pick(13, FlareNews.street(level.getServer()));
            if (FlareWatch.revealed(level.getServer())) return flare();
            // One in four has something older than the sky on their mind.
            if (tall() && pick(22, "", "", "", "tall").equals("tall")) return rumour();
            if (child) return pick(11, "A star fell down and it was PURPLE. Nobody believes me.", "My friend saw a person fall out of the sky. A whole person!", "The rock from the hill floats if you let go. I had some. It floated away.");
            if (officer) return pick(11, "I've got nine reports of people falling out of the sky and one of a missing goat. We found the goat.",
                    "Lights coming down at night, purple ones. We went out and looked. Just a big hole and some rock that wouldn't stay in the evidence box.",
                    "You mean apart from strangers asking me about weird things?");
            // Half of them talk about the sky as it is now, half about the night it tore.
            if (pick(20, "sky", "tear").equals("sky")) return pick(11, FlareNews.street(level.getServer()));
            return pick(11, "Purple lights came down out of the sky a while back. My windows shook. Nobody at the hall will say what they were.",
                    "There's rock out where the lights came down that falls up. I'm not joking. Let go of a bit and it leaves.",
                    "Somebody told me they saw a person drop out of the clouds, get up, and walk off. I asked them to go easy on the cider.",
                    "The sky tore open. That's the only way I can put it. Then it shut again, and everyone went to work.", "Weird? My cat watched one bit of the sky for a week after that night. There was nothing there. I looked.",
                    "No compass here points north. They all lean the same way. My lad says it's the sea.", "Not since I moved the mirror out of the hall.",
                    "People keep turning up with no bags, no coat and no idea where they are. You, for one.");
        }

        /** Where to buy things: every shop in town, and how to get to the one they want. */
        private void shops(Dialogue.Script s) {
            List<Shops.Post> posts = new ArrayList<>(Shops.posts(level, v, "keeper:"));
            posts.sort(Comparator.comparingDouble(x -> x.at().distSqr(who.blockPosition())));
            List<Shops.Post> found = new ArrayList<>();
            for (Shops.Post x : posts) if (x.trade() != null && found.stream().noneMatch(f -> f.trade() == x.trade())) found.add(x);
            if (found.isEmpty()) { s.say("Not any more. The shops all shut."); menu(s, "Anything else?"); return; }
            String day = market();
            List<Dialogue.Option> options = new ArrayList<>();
            for (Shops.Post x : found) {
                String sells = x.trade().sells;
                options.add(Dialogue.option(Character.toUpperCase(sells.charAt(0)) + sells.substring(1) + ".", then -> { then.say(way(x)); menu(then, "Anything else?"); }));
            }
            options.add(Dialogue.option("Just looking.", then -> menu(then, "All right. Anything else?")));
            s.ask((keeps != null ? "You're looking at it, if you want " + keeps.sells + ". The rest is up and down the street." : child ? "There's loads of shops!"
                    : pick(12, "Main street's got most of it.", "You won't go short in {town}.", "Plenty of places.")) + day + " What are you after?", null, options.toArray(Dialogue.Option[]::new));
        }

        private String way(Shops.Post shop) {
            double away = Math.sqrt(shop.at().distSqr(who.blockPosition()));
            String title = shop.trade().title;
            String where = keeps == shop.trade() ? "That's me. You're in it." : away < 14 ? "That's the " + title + ". It's right here."
                    : "You want the " + title + ". " + capital(Wanderer.compassFrom(who.blockPosition(), shop.at())) + " of here, about " + Math.round(away / 10) * 10 + " blocks.";
            Villager keeper = Shops.keeper(level, shop.at());
            if (keeper != null && keeper != who) where += " Ask for " + name(keeper) + ".";
            return where + (Shops.open(level) ? "" : LastDays.shut(level) ? " But they're shut. They're all shut, and somebody's been round putting the windows in." : " They won't open till morning, mind.");
        }

        private String market() {
            if (LastDays.shut(level)) return " Not that you'll find one open.";
            if (Projects.tier(level, v) == Projects.Tier.HAMLET || LastDays.late(level)) return "";
            if (v.market() != null) return " And it's market day: the stalls are up by the bell.";
            for (int in = 1; in < Markets.EVERY; in++)
                if (Markets.marketDay(v, Days.today(level) + in)) return " There's a market by the bell " + (in == 1 ? "tomorrow" : "in " + in + " days") + ", too.";
            return "";
        }

        /** Each adds one more question to {@code options}, unless it's been asked. */
        private List<Runnable> small(List<Dialogue.Option> options) {
            List<Runnable> out = new ArrayList<>();
            out.add(() -> topic(options, "What do you do here?", then -> then.say(job())));
            out.add(() -> topic(options, "What's it like, living in " + v.name() + "?", then -> then.say(life())));
            out.add(() -> topic(options, "Who's in charge around here?", then -> then.say(charge())));
            out.add(() -> topic(options, "Heard any news?", then -> then.say(news())));
            out.add(() -> topic(options, "Is it safe here at night?", then -> then.say(night())));
            out.add(() -> topic(options, "What do people do for fun?", then -> then.say(child ? "We throw things in the pond." : pick(14, "Sit on the green and talk about whoever isn't there.",
                    "Pie at the diner. That's the whole list.", "Market day. You'd think it was a parade.", "Some of us climb up to look at the stars. The rest of us sleep, like normal people."))));
            out.add(() -> topic(options, "Have you always lived here?", then -> then.say(child ? "Since I was born!" : officer ? "Posted here. Asked for somewhere quiet, and they gave me {town}.".replace("{town}", v.name())
                    : pick(15, "Born two streets over.", "Came for a week. That was years ago.", "Long enough to have painted the fence four times.", "No, I moved here for the quiet. Then the lights came down."))));
            out.add(() -> topic(options, level.isRaining() ? "Does it always rain like this?" : "Nice day, isn't it?", then -> then.say(level.isRaining()
                    ? pick(16, "Only on days I hang the washing out.", "Good for the gardens. That's what I tell myself.") : level.isDay()
                    ? pick(16, "It'll do. I'd say rain by the end of the week.", "It is, now you say so. I hadn't looked up.") : "It's the middle of the night. Are you sure you're all right?")));
            return out;
        }

        private String job() {
            if (child) return "I'm the fastest runner in {town}.".replace("{town}", v.name());
            if (officer) return pick(13, "I walk up and down and hope for a dull shift.", "Two of us keep the station. One on the desk, one on the street, and both out at night.");
            if (keeps != null) return "I keep the " + keeps.title + ". " + pick(13, "Morning to dusk, every day.", "Someone has to, and I like the company.", "It was my father's before me.");
            String job = who instanceof Villager x ? BuiltInRegistries.VILLAGER_PROFESSION.getKey(x.getVillagerData().getProfession()).getPath() : "none";
            return switch (job.toLowerCase(Locale.ROOT)) {
                case "farmer" -> "I grow things. If you ate today, thank a farmer.";
                case "fisherman" -> "I fish. Some days I just hold the rod.";
                case "librarian" -> "I look after the books. People bring them back, mostly.";
                case "cartographer" -> "Maps. Turns out nobody ever drew one of what's past the hills.";
                case "cleric" -> "I patch people up. Try not to need me.";
                case "armorer", "weaponsmith", "toolsmith" -> "Metalwork. You can hear me from across town.";
                case "butcher" -> "Butcher. Don't ask if you don't want to know.";
                case "leatherworker", "shepherd" -> "I make the coats. Yours could use some help.";
                case "mason" -> "Stone and brick. Half this street's mine.";
                case "fletcher" -> "I make arrows. Less call for them these days.";
                case "guard", "archer" -> "I keep watch, along with the police.";
                default -> pick(13, "A bit of this and a bit of that.", "I'm between things. I'll take a lot when the town lays a new street.", "Today? As little as I can get away with.");
            };
        }

        private String life() {
            if (child) return "Boring. But the bell's fun.";
            int people = v.people().people();
            String mood = switch (Growth.mood(level, v)) {
                case THRIVING -> "Never better. " + people + " of us now, and people keep coming.";
                case STEADY -> "Quiet. There's " + people + " of us, and I could tell you most of their birthdays.";
                case STRUGGLING -> "It's been hard lately. " + people + " of us left, and we're holding on.";
            };
            return people < 2 ? "Very quiet." : mood + pick(17, "", " We look after each other.", " The board in the town hall says what we're short of, if you want to help.");
        }

        private String charge() {
            Villager mayor = Mayors.mayor(level, v);
            if (mayor == who) return "I am. Don't tell anyone, they'll want something.";
            return mayor == null ? "Nobody, just now. Things get written on the board in the town hall, and then they get done."
                    : name(mayor) + "'s the mayor. A good one, too. The town hall's the big one behind the green.";
        }

        private String news() {
            List<BandChatter.News> heard = new ArrayList<>(BandChatter.news());
            heard.removeIf(n -> n.level() != level || n.at().distSqr(v.bell()) > (long) BandChatter.KNOWS * BandChatter.KNOWS);
            return heard.isEmpty() ? pick(18, "Nothing you'd call news.", "Same as yesterday. That's how we like it.", "If there was any, it'd be on the radio before it got to me.")
                    : "It was on the radio. \"" + heard.getLast().line() + "\"";
        }

        private String night() {
            if (child) return "I'm not allowed out at night.";
            if (officer) return "Stay under the lamps. If you hear shooting, that's us, so get indoors.";
            boolean police = !Shops.posts(level, v, "officer").isEmpty();
            return police ? pick(19, "There's police at the station, and they carry. I've never seen one draw on a person.", "Keep to the lamps. The police walk the streets after dark, both of them.")
                    : pick(19, "Keep to the lamps and lock your door.", "Safe enough indoors.");
        }

        private static String capital(String s) { return Character.toUpperCase(s.charAt(0)) + s.substring(1); }
    }
}
