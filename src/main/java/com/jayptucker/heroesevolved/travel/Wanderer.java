package com.jayptucker.heroesevolved.travel;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.radio.BandChatter;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.Settlers;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A wanderer (Trello #236, December 2026): someone alone on the road between towns with everything they own on their
 * back, glad of anyone to talk to. Use on them and they talk face to face ({@link Dialogue}): stories of the old days,
 * what the sky is doing (when the sun next goes dark), news from the road with where it happened, and the towns that
 * need people. Bound for a town with room, they move in there; asked along, they follow whoever asked into the next town
 * they come to and make it their home. With Minecraft Comes Alive they are one of its people, and its menu still opens
 * when nobody is talking. What the player sees: {@code docs/travellers.md}, "A wanderer".
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Wanderer extends Party {
    private static final String[] NAMES = {"Hale", "Brigid", "Osric", "Juno", "Tamsin", "Abel", "Marisol", "Fenn", "Ida", "Caspar", "Nell", "Ezra"};
    /** Led by a player, they move into a town once they are this near its bell; further than {@code LOST} from them, they go on alone. */
    public static final double SETTLE_NEAR = 32, LOST = 48;
    /** A town this near is one they know about. */
    public static final int KNOWS = 512;

    /** Stories of the old days, as people tell them now: none of it from anyone's book. */
    static final String[] OLD_DAYS = {
            "My gran said there were cities once, glass and light, bigger than ten of our towns stacked up. One of them went up in a single flash. Odessa, she called it.",
            "They say there are people sleeping under the hills. Sealed in, waiting. A story to keep children in bed, I thought, till I saw one of the doors.",
            "Before the sun first went dark, nobody could do what folk do now. Fire from the hands, walking through walls. It all started with the sky.",
            "There was a company, back then. Men in suits who watched the gifted and took the ones they wanted. Some say they never went away. I'd believe it.",
            "A painter, long dead, drew things before they happened. Folk still turn up his canvases in old houses. Look close, if you find one. They're not done happening.",
            "Old towers out in the wilds still hum on the radio, if you listen. Calling for somebody. Nobody's answered in a hundred years.",
            "There was a man who took gifts from other people. Opened them up like clocks, the story goes. I hope that one stays a story.",
            "The old world didn't end in a day, whatever they tell you. It ended over a hundred years, one empty town at a time. That's why I tell folk: stay together.",
            "There are ruins on the coast with whole rooms still standing, journals and all. People wrote down the first days after the light. Worth a read, if you can stomach it.",
            "My grandfather swore the sun went dark the same day every few weeks, regular as a clock, even back then. He said it was looking for someone.",
    };

    Villager walker;
    String name;
    /** Who asked them along, and the town they'll make for alone if that player leaves them. */
    ServerPlayer leader;
    VillageMemory.Village bound;
    boolean settled;
    final Set<java.util.UUID> spoken = new HashSet<>();

    private Wanderer(ServerLevel level, Vec3 start, BlockPos bell) { super(level, start, bell); }

    @Override public Kind kind() { return Kind.WANDERER; }
    public Villager walker() { return walker; }
    public String name() { return name; }
    public ServerPlayer leader() { return leader; }
    public boolean settled() { return settled; }

    static Wanderer start(ServerLevel level, Vec3 at, BlockPos bell) {
        Wanderer w = new Wanderer(level, at, bell);
        Villager v = EntityType.VILLAGER.create(level);
        if (v == null) return null;
        w.name = NAMES[level.random.nextInt(NAMES.length)];
        v.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360, 0);
        v.setVillagerData(v.getVillagerData().setType(VillagerType.byBiome(level.getBiome(BlockPos.containing(at))))
                .setProfession(VillagerProfession.NONE));
        v.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        v.setCustomName(Component.literal(w.name));
        v = Travellers.add(level, v);
        if (v == null) return null;
        w.walker = v;
        w.members.add(v);
        // Minecraft Comes Alive's person may carry their own name.
        w.name = v.getName().getString();
        return w;
    }

    @Override String intro() {
        return name + ", a wanderer, is walking the road toward " + village + " with everything they own on their back. They wave you over to talk.";
    }

    @Override void met(ServerPlayer p) {
        if (walker == null || !walker.isAlive()) return;
        walker.getLookControl().setLookAt(p);
        Shouts.say(level, walker, level.random.nextBoolean() ? greeting(level).replace('.', '!') + " Walk with me a while?" : "Hello there! Not many on this road.", 60);
    }

    /** Stopped while they talk; led, they don't walk their road. */
    @Override double pace() { return walker != null && Dialogue.with(walker) != null ? 0 : PACE; }

    @Override boolean led() { return leader != null; }

    @Override void business() {
        if (walker == null) return;
        // Face to face while they talk: they turn to whoever they're talking with, and stay turned.
        Dialogue.Talk talking = Dialogue.with(walker);
        if (talking != null && talking.player != null) {
            Dialogue.face(walker, talking.player);
        }
        if (leader == null) return;
        if (age % 5 == 0) center = walker.position();
        if (leader.isRemoved() || !leader.isAlive() || leader.level() != level || walker.distanceTo(leader) > LOST) {
            alone();
            return;
        }
        // Into the first town they're led to (any remembered one): it's home now.
        if (age % 20 == 0) {
            VillageMemory.Village here = null;
            for (VillageMemory.Village v : VillageMemory.all(level))
                if (v.bell().distSqr(walker.blockPosition()) <= SETTLE_NEAR * SETTLE_NEAR) here = v;
            if (here != null) { settle(here, Settlers.Arrival.LED); return; }
        }
        if (age % 10 == 0 && Dialogue.with(walker) == null) {
            if (walker.distanceTo(leader) > 3) goTo(walker, leader.position(), 0.7F);
            else walker.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        }
    }

    /** Their leader has gone: they make for the town they were asked to, on their own. */
    void alone() {
        ServerPlayer was = leader;
        leader = null;
        if (was != null && !was.isRemoved() && was.level() == level && was.distanceTo(walker) <= 96)
            was.sendSystemMessage(Component.literal(name + " lost sight of you, and goes on to " + bound.name() + " alone.").withStyle(ChatFormatting.GRAY));
        Shouts.talk(level, walker, "I'll find my own way to " + bound.name() + ".", 60);
        // Off the road for good: they walk there out of sight (village/Settlers), and arrive when it's next loaded.
        if (Settlers.travel(level, walker, bound, "the road", walker.blockPosition())) {
            Travellers.LIVE.remove(walker.getUUID());
            over();
        } else gone();
    }

    /** At their village: a town with room is home; anywhere else, they stay a while and go on. */
    @Override void arrive() {
        VillageMemory.Village v = VillageMemory.of(level, bell);
        if (Settlers.wanting(level, bell, 1).contains(v)) { settle(v, Settlers.Arrival.WANDERER); return; }
        if (walker != null && walker.isAlive()) Shouts.talk(level, walker, "Nice place. Full up, though. I'll be on my way in the morning.", 80);
    }

    /** They live in {@code v} now. */
    void settle(VillageMemory.Village v, Settlers.Arrival how) {
        if (walker == null || !walker.isAlive()) return;
        settled = true;
        leader = null;
        Dialogue.Talk talk = Dialogue.with(walker);
        if (talk != null) Dialogue.end(talk);
        Travellers.release(walker, false);
        walker.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        Settlers.moveIn(level, v, walker, "the road", how);
        over();
    }

    /** Gone unseen on their way to a town with room: they still get there. */
    @Override void gone() {
        VillageMemory.Village to = bound != null ? bound : VillageMemory.find(level, bell);
        if (walker != null && !settled && to != null && Settlers.wanting(level, to.bell(), 1).contains(to)
                && Settlers.travel(level, walker, to, "the road", walker.blockPosition())) {
            Travellers.LIVE.remove(walker.getUUID());
            over();
            return;
        }
        super.gone();
    }

    // ------------------------------------------------------------------
    // Talking
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !(event.getTarget() instanceof Villager v)
                || !v.getTags().contains(Travellers.TAG) || p.isShiftKeyDown()) return;
        for (Party party : Travellers.all())
            if (party instanceof Wanderer w && w.walker == v && w.stage() != Stage.OVER) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                w.talk(p);
                return;
            }
    }

    /** Face to face with {@code p}: who they are, then whatever {@code p} asks, as long as they like. */
    public void talk(ServerPlayer p) {
        if (walker == null || !walker.isAlive() || Dialogue.with(walker) != null) return;
        walker.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        walker.getNavigation().stop();
        walker.getLookControl().setLookAt(p);
        Dialogue.Script s = new Dialogue.Script();
        if (spoken.add(p.getUUID())) s.say(greeting(level) + " I'm " + name + ". I walk the roads between the towns, mostly. You hear things, walking.");
        else s.say("You again! Good. I was hoping for someone to talk to.");
        menu(s, p, new HashSet<>());
        told.add(p.getUUID());
        Dialogue.start(p, walker, Component.literal(name), 96, s, null);
    }

    /** What {@code p} can ask, less what they already asked this time; each answer comes back here. */
    void menu(Dialogue.Script s, ServerPlayer p, Set<String> asked) {
        List<Dialogue.Option> options = new ArrayList<>();
        if (!asked.contains("old")) options.add(Dialogue.option("Tell me about the old days.", then -> {
            asked.add("old");
            then.say(OLD_DAYS[level.random.nextInt(OLD_DAYS.length)]);
            menu(then, p, asked);
        }));
        if (!asked.contains("sky")) options.add(Dialogue.option("Seen anything strange in the sky?", then -> {
            asked.add("sky");
            for (String line : sky(level)) then.say(line);
            menu(then, p, asked);
        }));
        if (!asked.contains("news")) options.add(Dialogue.option("Any news from the road?", then -> {
            asked.add("news");
            for (String line : news(level, walker.blockPosition())) then.say(line);
            menu(then, p, asked);
        }));
        if (!asked.contains("where")) options.add(Dialogue.option("Where are you headed?", then -> {
            asked.add("where");
            then.say(headed());
            menu(then, p, asked);
        }));
        VillageMemory.Village invite = invite(p);
        if (leader == null && !settled && invite != null) options.add(Dialogue.option("Come with me. I know a town with room.", then -> {
            asked.add("come");
            then.say(Settlers.deserted(invite) ? "Somewhere nobody lives? Well. Somebody has to be first. Lead on."
                    : "A roof and a bed? I won't say no. Lead the way.", () -> follow(p, invite));
        }));
        options.add(Dialogue.option("Safe travels.", then -> then.say(level.random.nextBoolean() ? "And you. Mind the dark." : "And you. Keep your eyes on the sky.")));
        s.ask(asked.isEmpty() ? "What's on your mind?" : "Anything else?", null, options.toArray(Dialogue.Option[]::new));
    }

    /** A town {@code p} could take them to: one with room near them, else the nearest one there is. Null if none. */
    VillageMemory.Village invite(ServerPlayer p) {
        List<VillageMemory.Village> room = Settlers.wanting(level, p.blockPosition(), KNOWS);
        if (!room.isEmpty()) return room.getFirst();
        return Settlers.nearest(level, p.blockPosition());
    }

    /** They follow {@code p} into the next town they reach; {@code to} if they lose them. */
    void follow(ServerPlayer p, VillageMemory.Village to) {
        if (walker == null || !walker.isAlive()) return;
        leader = p;
        bound = to;
        Shouts.talk(level, walker, "Right behind you.", 40);
        p.sendSystemMessage(Component.literal(name + " will follow you into the next town you reach, and make it home. "
                + to.name() + " (" + EmergencyBand.coords(to.bell()) + ") has room.").withStyle(ChatFormatting.YELLOW));
    }

    /** Where they're going, which way, and what they know of it. */
    String headed() {
        VillageMemory.Village v = VillageMemory.of(level, bell);
        String way = compassFrom(walker.blockPosition(), bell);
        String people = Settlers.populationLine(v);
        boolean room = Settlers.wanting(level, bell, 1).contains(v);
        return v.name() + ", " + way + " of here, at " + EmergencyBand.coords(bell) + ". " + people
                + (room ? " Might stay, if they'll have me." : " Just passing through, though.");
    }

    /** What they say about the sky: when the sun next goes dark, and what it does. */
    static List<String> sky(ServerLevel level) {
        var sun = com.jayptucker.heroesevolved.data.EclipseSky.of(level);
        long days = EclipseService.daysToNext(level.getServer(), sun);
        List<String> out = new ArrayList<>();
        if (days >= 0 && !com.jayptucker.heroesevolved.events.WorldEvent.ECLIPSE.on(level)) {
            out.add("The sun's been steady a good long while. No dark days coming, by my count.");
            return out;
        }
        boolean ring = days < 0 ? EclipseService.isRing(level.getServer(), sun) : EclipseService.nextIsRing(level.getServer(), sun);
        if (days < 0 && ring) out.add("You're standing under it! See how small the moon looks? It can't cover the sun, not this time. Stay out in the light, and keep your eyes off it.");
        else if (days < 0) out.add("You're standing under it! The sun's going dark right now. Whatever's in you will wake or it won't. Stay near your people.");
        else if (days == 0) out.add("Today. The sun goes dark at noon, by my count. If you've never stood under one, find somewhere open and watch.");
        else if (days == 1) out.add("Tomorrow, the sun goes dark at noon. The animals know it already. Listen to them.");
        else if (days <= 3) out.add("The sun goes dark again in " + days + " days, if my count's right. Always at noon.");
        else out.add("Not for a while yet: " + days + " days till the sun goes dark again. Plenty of time to be ready.");
        if (ring) out.add("But it won't go dark this time, by my count. The moon's too far off to cover it, so the sun burns all the way round it: a ring of fire. Nobody's gift goes quiet under one. The other way about. Stand out in it, and you could wrestle an ox.");
        else out.add("The moon thins to nothing before it happens. Always has. And at the very middle of it, when it's darkest, nobody's gift works. Not yours, not anyone's. Remember that if you've got enemies.");
        out.add((ring ? "And under it" : "And in the dark itself") + ", some folk wake up different. Nobody knows who till it happens.");
        // The falling stars are the old world's, and have had nothing to do with the Eclipse since December 2026.
        if (com.jayptucker.heroesevolved.events.WorldEvent.STARFALL.on(level)) out.add("Some nights the stars come down, and nobody can tell you which. Most burn out. The ones that land leave a strange stone in the crater, worth the digging.");
        return out;
    }

    /** Good morning, afternoon or evening, by the sun. */
    static String greeting(ServerLevel level) {
        long time = level.getDayTime() % 24000;
        return time < 6000 ? "Morning." : time < 12000 ? "Afternoon." : "Evening.";
    }

    /** News from the road: the freshest things the villages are saying, with where, and the towns that need people. */
    static List<String> news(ServerLevel level, BlockPos at) {
        List<String> out = new ArrayList<>();
        List<BandChatter.News> heard = new ArrayList<>(BandChatter.news());
        heard.removeIf(n -> n.level() != level || n.at().distSqr(at) > (long) KNOWS * KNOWS);
        for (int i = heard.size() - 1; i >= 0 && out.size() < 2; i--)
            out.add("Heard this a way back: " + heard.get(i).line() + " That was at " + EmergencyBand.coords(heard.get(i).at()) + ".");
        List<VillageMemory.Village> room = Settlers.wanting(level, at, KNOWS);
        for (int i = 0; i < Math.min(2, room.size()); i++) {
            VillageMemory.Village v = room.get(i);
            out.add(v.name() + ", " + compassFrom(at, v.bell()) + " at " + EmergencyBand.coords(v.bell()) + ": " + Settlers.populationLine(v)
                    + (Settlers.deserted(v) ? " Someone ought to move in." : " They'd take anyone willing to work."));
        }
        if (out.isEmpty()) out.add("Quiet, mostly. Nobody's calling for help on the radio, and every town I passed had its lights on.");
        return out;
    }

    /** Which way {@code to} is from {@code from}, in words. */
    public static String compassFrom(BlockPos from, BlockPos to) {
        double angle = Math.toDegrees(Math.atan2(to.getX() - from.getX(), -(to.getZ() - from.getZ())));
        String[] points = {"north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"};
        return points[(int) Math.floorMod(Math.round(angle / 45), 8)];
    }
}
