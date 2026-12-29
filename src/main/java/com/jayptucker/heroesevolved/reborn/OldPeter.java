package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.companion.PeterData;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.TownPlan;
import com.jayptucker.heroesevolved.town.TownWay;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Peter, forty-one years after the hole took him (docs/volume-two-chapter-one.md): old, with no powers, and keeping the
 * first town's general store with Claire's name on its sign, so she'd know which door. He is only here in a world whose
 * Peter went into the hole ({@link PeterData#crossed}); in any other the same shop is an ordinary one with somebody else in it
 * ({@code town/Shops}). Behind his counter by day, on the bench outside at dusk (you can sit with him), and away at night.
 * What he sells is {@link PeterShop}'s; how they meet is {@link PeterScene}'s; what he knows of this world is {@link PeterLand}'s. A story
 * actor: nothing can hurt him.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class OldPeter {
    public static final String TAG = HeroesEvolved.MOD_ID + "_peter_old";
    /** Behind the counter from the first of these times of day, out on the bench from the second, and gone in at the third. */
    static final int OPENS = 500, BENCH = 12_500, IN = 20_000;
    private static final double NEAR = 64, FAR = 96;

    /** The places of his shop, in the world. */
    record Shop(TownPlan plan, BlockPos counter, BlockPos doorway, BlockPos note, BlockPos shelf, BlockPos back, BlockPos front, List<BlockPos> players, List<BlockPos> bench, List<BlockPos> signs, Direction out) {
        Vec3 middle() {
            Vec3 sum = Vec3.ZERO;
            for (BlockPos p : players) sum = sum.add(Vec3.atBottomCenterOf(p));
            return sum.scale(1.0 / players.size());
        }
    }

    private static @Nullable StoryActorEntity peter;
    private static boolean lent;
    private static int held;
    private static @Nullable Shop shop;
    private static final List<Prop.Thing> SHELF = new ArrayList<>();
    private static long shelved = -1;
    /** How long he is up at the lab with Lily, once they have told him what came for them (ticks); and until when. */
    private static final int AT_THE_LAB = 20 * 60 * 6;
    private static int outUntil = -1;

    private OldPeter() {}

    /** Whether this world's Peter is the old man in the first town's shop. */
    public static boolean here(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        return world != null && FirstTown.plan(world) != null && PeterData.get(server).crossed();
    }
    public static @Nullable StoryActorEntity actor() { return peter != null && peter.isAlive() ? peter : null; }
    /** A scene has him now, or gives him back. */
    static void lend(boolean now) { lent = now; held = 0; }

    /** Out of sight, while a stand-in plays him to somebody ({@link Reunion.Showing}); and back. */
    static void away(boolean now) { lend(now); if (actor() != null) actor().setInvisible(now); }

    static @Nullable Shop shop(ServerLevel world) {
        TownPlan plan = FirstTown.plan(world);
        if (plan == null) return null;
        if (shop != null && shop.plan == plan) return shop;
        BlockPos counter = one(world, "shop_counter"), door = one(world, "shop_doorway"), note = one(world, "shop_note"), shelf = one(world, "fallen_shelf"), back = one(world, "shop_lily"), front = TownWay.front(plan, Tour.Stop.SHOP.building);
        if (counter == null || door == null || note == null || shelf == null || back == null || front == null) return null;
        // The note is one step to the side of the doorway: the shop's own "right" on its drawing.
        Direction right = Direction.fromDelta(Integer.signum(door.getX() - note.getX()), 0, Integer.signum(door.getZ() - note.getZ()));
        if (right == null) return null;
        List<BlockPos> signs = new ArrayList<>(FirstTown.marked(world, "shop_sign"));
        signs.sort(Comparator.comparingInt(p -> -(p.getX() * right.getStepX() + p.getZ() * right.getStepZ())));
        return shop = new Shop(plan, counter, door, note, shelf, back, Tour.ground(world, front), FirstTown.marked(world, "shop_player"), FirstTown.marked(world, "shop_bench"), signs, right.getCounterClockWise());
    }
    /**
     * The shop's front door, for whoever comes in by it from somewhere else ({@code worldwalking/ShopDoor}): its lower half, the way out
     * of it, and the whole building. It is there whoever keeps the shop.
     */
    public record Front(ServerLevel world, BlockPos door, Direction out, net.minecraft.world.level.levelgen.structure.BoundingBox building) {
        /** Whether {@code at} is indoors: in the building, and past its door. */
        public boolean inside(ServerLevel level, Vec3 at) {
            return level == world && building.isInside(BlockPos.containing(at)) && at.subtract(Vec3.atCenterOf(door)).dot(Vec3.atLowerCornerOf(out.getNormal())) < .2;
        }
    }
    /** Null in a world without the first town. */
    public static @Nullable Front front(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        Shop shop = world == null ? null : shop(world);
        var building = shop == null ? null : FirstTown.shop(world);
        return building == null ? null : new Front(world, shop.doorway.relative(shop.out.getOpposite()), shop.out, building);
    }
    /** Whether its street is there to be read ({@link #shop} looks for the paving): while the town is being made, that would hold up the whole server. */
    private static boolean made(ServerLevel world) {
        TownPlan plan = FirstTown.plan(world);
        if (plan == null || shop != null && shop.plan == plan) return plan != null;
        BlockPos front = TownWay.front(plan, Tour.Stop.SHOP.building);
        return front != null && VillageTickets.there(world, front.getX() >> 4, front.getZ() >> 4);
    }
    /** The shop, or null until its street is made: for whatever asks every tick, wherever everybody is. */
    static @Nullable Shop there(ServerLevel world) { return made(world) ? shop(world) : null; }
    private static @Nullable BlockPos one(ServerLevel world, String marker) { return FirstTown.marked(world, marker).stream().findFirst().orElse(null); }

    // ------------------------------------------------------------------
    // Where he is
    // ------------------------------------------------------------------

    /** Whether he keeps his shop now: from the day they meet him, but not while the town talks about the girders. */
    static boolean keeps(MinecraftServer server) {
        if (!here(server)) return false;
        if (!Reborn.on(server) || RebornData.get(server).beat.from(Beat.SHOP)) return true;
        return Reborn.at(server, Beat.TOUR) && Tour.past(server, Tour.Stop.SHOP);
    }
    /** Whether he has shut the till and gone up to the lab. */
    static boolean out(MinecraftServer server) { return server.getTickCount() < outUntil; }

    /** Where he should be, or null for nowhere anybody can find him. */
    private static @Nullable BlockPos post(ServerLevel world, Shop shop) {
        if (!keeps(world.getServer())) return null;
        if (out(world.getServer())) return null;
        // From the morning he lights the lamp until somebody comes back, he is at his window, day and night.
        if (Smoke.waits(world.getServer())) return Smoke.window(shop);
        long time = world.getDayTime() % 24_000;
        // He is waiting up for them, the night they come back without her.
        boolean waits = Reborn.from(world.getServer(), Beat.AFTER) && !RebornData.get(world.getServer()).flag(Aftermath.TOLD);
        return time >= OPENS && time < BENCH ? shop.counter : waits || time >= BENCH && time < IN ? shop.bench.get(shop.bench.size() / 2) : null;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        StoryActorEntity who = actor();
        Dialogue.Talk talk = who == null ? null : Dialogue.with(who);
        if (talk != null && !lent) who.meet(talk.player.position());
        if (server.getTickCount() % 20 != 7) return;
        ServerLevel world = NewWorld.world(server);
        Shop shop = world == null ? null : there(world);
        double far = who == null ? NEAR : FAR;
        if (shop == null || !world.isPositionEntityTicking(shop.counter) || world.players().stream().noneMatch(p -> p.blockPosition().closerThan(shop.counter, far)) && !com.jayptucker.heroesevolved.worldwalking.ShopDoor.any(server)) {
            if (!lent) leave();
            return;
        }
        if (!lent) opens(world);
        signs(world, shop);
        shelf(world, shop);
        if (lent || talk != null) return;
        BlockPos post = post(world, shop);
        if (who == null) {
            if (post == null) return;
            // Out of the back by day; already sitting there at dusk.
            who = bring(world, post == shop.counter ? post : post.relative(shop.out));
            if (who == null) return;
        }
        stand(world, shop, who, post);
    }

    static @Nullable StoryActorEntity bring(ServerLevel world, BlockPos at) {
        if (actor() != null) return peter;
        peter = StoryActorEntity.spawn(world, Role.PETER_OLD, Vec3.atBottomCenterOf(at), 0, TAG);
        if (peter != null) peter.opensDoors();
        held = 0;
        return peter;
    }

    private static void stand(ServerLevel world, Shop shop, StoryActorEntity him, @Nullable BlockPos post) {
        boolean bench = post != null && shop.bench.contains(post);
        if (him.getVehicle() instanceof Prop.Seat) {
            if (bench) return;
            him.stopRiding();
        }
        // In for the night: through the shop, and gone once he is in the back. Or up the street to the lab.
        BlockPos lab = out(world.getServer()) ? Reborn.place(world, Beat.Spot.LAB) : null;
        Vec3 at = Vec3.atBottomCenterOf(post == null ? lab != null ? lab : shop.back : bench ? post.relative(shop.out) : post);
        double d = him.position().distanceToSqr(at);
        if (d < 1.2) {
            held = 0;
            if (post == null) { leave(); return; }
            if (bench) { if (!Prop.sit(world, him, post, shop.out.toYRot())) shop.bench.stream().filter(b -> !Prop.taken(world, b)).findFirst().ifPresent(b -> Prop.sit(world, him, b, shop.out.toYRot())); }
            else if (Smoke.waits(world.getServer()) && !(world.getNearestPlayer(him, 4) instanceof ServerPlayer)) him.meet(at.add(Vec3.atLowerCornerOf(shop.out.getNormal()).scale(8)));
            else if (world.getNearestPlayer(him, 9) instanceof ServerPlayer near) him.meet(near.position());
            else him.meet(Vec3.atBottomCenterOf(shop.doorway));
            return;
        }
        if (him.arrived() || him.getNavigation().isDone()) him.walkTo(at, lab != null ? .85 : .6);
        if (++held > (lab != null ? 60 : 20)) { him.place(at, 0); held = 0; }
    }

    private static void leave() {
        if (peter != null) { peter.stopRiding(); peter.discard(); peter = null; }
        held = 0;
        clear();
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { peter = null; lent = false; held = 0; shop = null; SHELF.clear(); shelved = -1; outUntil = -1; PeterShop.close(); }

    // ------------------------------------------------------------------
    // The shop
    // ------------------------------------------------------------------

    /** Open or shut, as the story has it: also for a console that has just moved the story, before anybody has seen the street. */
    static void opens(ServerLevel world) { open(world, keeps(world.getServer()) || !here(world.getServer())); }
    static void open(ServerLevel world, boolean now) { if (FirstTown.shopOpen(world) != now) FirstTown.openShop(world, now); }

    /** Whose name is over the window, and the note on the door while it is shut. */
    private static void signs(ServerLevel world, Shop shop) {
        boolean his = here(world.getServer()), note = his && !FirstTown.shopOpen(world);
        for (int i = 0; i < shop.signs.size() && i < 3; i++) write(world, shop.signs.get(i), Component.translatable("reborn.heroesevolved.sign." + (his ? "peter." : "store.") + i), true);
        boolean up = world.getBlockState(shop.note).getBlock() instanceof WallSignBlock;
        if (note && !up && world.getBlockState(shop.note).isAir())
            world.setBlock(shop.note, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, shop.out), 3);
        else if (!note && up) world.removeBlock(shop.note, false);
        if (note) write(world, shop.note, null, false);
    }
    private static void write(ServerLevel world, BlockPos at, @Nullable Component one, boolean big) {
        if (!(world.getBlockEntity(at) instanceof SignBlockEntity sign)) return;
        SignText text = new SignText().setColor(big ? DyeColor.WHITE : DyeColor.BLACK).setHasGlowingText(big);
        if (one != null) text = text.setMessage(1, one);
        else for (int i = 0; i < 4; i++) text = text.setMessage(i, Component.translatable("reborn.heroesevolved.note." + i));
        for (int i = 0; i < 4; i++) if (!text.getMessage(i, false).equals(sign.getFrontText().getMessage(i, false))) { sign.setText(text, true); sign.setWaxed(true); return; }
    }

    /** What lies on the shelf by the window. */
    private static void shelf(ServerLevel world, Shop shop) {
        long now = !keeps(world.getServer()) && !lent ? -1 : com.jayptucker.heroesevolved.village.Days.today(world) / PeterShop.SHELF_DAYS;
        if (now == shelved && (now < 0 || SHELF.stream().allMatch(Prop.Thing::isAlive))) return;
        clear();
        shelved = now;
        if (now < 0) return;
        Direction right = shop.out.getClockWise();
        List<ItemStack> all = PeterShop.shelf(world);
        for (int i = 0; i < all.size(); i++) {
            Vec3 at = Vec3.atBottomCenterOf(shop.shelf).add(Vec3.atLowerCornerOf(right.getNormal()).scale(i - 1)).add(0, .03, 0);
            Prop.Thing t = Prop.lay(world, at, all.get(i).copyWithCount(1), .55F, shop.out.toYRot() + (i - 1) * 25);
            if (t != null) SHELF.add(t);
        }
    }
    private static void clear() { SHELF.forEach(net.minecraft.world.entity.Entity::discard); SHELF.clear(); shelved = -1; }

    /** His bench is for sitting on: with him, if he is out. */
    @SubscribeEvent
    public static void sit(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel world) || !(event.getEntity() instanceof ServerPlayer p) || event.getHand() != InteractionHand.MAIN_HAND || p.isSecondaryUseActive()) return;
        if (!(world.getBlockState(event.getPos()).getBlock() instanceof StairBlock) || p.isPassenger() || p.isSpectator()) return;
        Shop shop = world.dimension() == NewWorld.WORLD ? shop(world) : null;
        if (shop == null || !shop.bench.contains(event.getPos())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        Prop.sit(world, p, event.getPos(), shop.out.toYRot());
    }

    // ------------------------------------------------------------------
    // Talking to him
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof StoryActorEntity who) || !who.getTags().contains(TAG)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || p.isSpectator() || lent || Dialogue.of(p) != null) return;
        Dialogue.Talk talk = Dialogue.with(who);
        if (talk != null) {
            // Whoever fell comes in on it and hears the rest, instead of waiting for their turn behind six others.
            if (!PeterShop.friend(p, false) || !PeterShop.friend(talk.player, false) || !Dialogue.join(talk, p)) p.displayClientMessage(Component.literal("Peter is talking to someone else."), true);
            return;
        }
        who.pose(who.isPassenger() ? Pose.IDLE : Pose.TALK);
        Dialogue.start(p, who, who.speakerName(), who.voice(), script(p, who), () -> { if (who.isAlive()) who.pose(Pose.IDLE); });
    }

    /** Who leads the talk he is having, if {@code p} has handed it on; {@code p} if not. */
    static ServerPlayer leads(ServerPlayer p, StoryActorEntity him) {
        Dialogue.Talk talk = Dialogue.with(him);
        return talk == null ? p : talk.player;
    }

    static Dialogue.Script script(ServerPlayer p, StoryActorEntity him) {
        MinecraftServer server = p.server;
        Dialogue.Script s = new Dialogue.Script();
        if (!PeterShop.friend(p, false)) {
            // Somebody who was born here, for all he knows.
            s.ask("Afternoon. Nails on the left, seeds on the right. If it's not out, ask.", null, Dialogue.option("[See what he has]", then -> then.then(() -> server.execute(() -> PeterShop.open(p)))), Dialogue.option("Goodbye.", then -> {}));
            return s;
        }
        RebornData d = RebornData.get(server);
        if (Reborn.at(server, Beat.TOUR) && Tour.going()) { s.say("Go on, catch her up. She'll wait, but she'll make a face about it."); return s; }
        if (d.flag("peter:met:" + p.getUUID(), true) && !Reborn.waitsFor(server, p.getUUID())) s.say("You too? You fell as well? ...Then it isn't finished letting people out. That's the best news I've had in years. I'm Peter.");
        if (Reborn.from(server, Beat.SMOKE)) { second(s, p, him); return s; }
        if (Reborn.from(server, Beat.AFTER)) { after(s, p, him); return s; }
        if (Reborn.from(server, Beat.SHOP) && Reborn.beat(server).before(Beat.CALL) && d.flag("peter:lamp", true)) s.say("Lily was in. Lamp oil, string, a compass. For her drawings, she said.");
        // What came in the night can't wait behind the nails.
        if (Reborn.at(server, Beat.VISITED) && !d.flag(Reborn.TOLD_PETER)) {
            s.ask("Morning. You look like I did, my first year.", null, Dialogue.option("They came in the night. They knew our names.", then -> told(then, server, him)),
                    Dialogue.option("Not now.", then -> menu(then, p, him, "What do you need?", new HashSet<>())));
            return s;
        }
        if (gone(server)) {
            menu(s, p, him, him.isPassenger() ? "I've been looking at the wrong bit of sky for an hour. ...Is she home? No. Sit down a minute." : "Have you found her? ...No. What do you need for it?", new HashSet<>());
            return s;
        }
        if (d.flag("peter:asks:" + p.getUUID(), true)) s.say("And ask me things. What's out there, what's in the ground, what you can make of it. It took me forty-one years to find out, and it'll take you ten minutes.");
        menu(s, p, him, him.isPassenger() ? "Sit down, if you like. You can see where it isn't, from here. It's just past the water tower." : "What do you need? Don't say nothing. Everybody needs string.", new HashSet<>());
        return s;
    }

    /** Whether Lily is gone, and they are still out after her. */
    private static boolean gone(MinecraftServer server) { return Reborn.from(server, Beat.CALL) && Reborn.beat(server).before(Beat.AFTER); }

    /** They have come back without her, and he is the one who is in. */
    private static void after(Dialogue.Script s, ServerPlayer p, StoryActorEntity him) {
        MinecraftServer server = p.server;
        if (RebornData.get(server).flag(Aftermath.TOLD)) {
            menu(s, p, him, him.isPassenger() ? "Sit with me a while. You needn't say anything." : "Come in. You don't have to buy anything. Nobody has to buy anything today.", new HashSet<>());
            return;
        }
        s.say("He went out after her. I couldn't stop him.", () -> him.pose(Pose.IDLE));
        s.ask("...Come on. Sit down. Tell me.", null,
                Dialogue.option("We had her. She was out.", then -> then.ask("Was?", () -> him.pose(him.isPassenger() ? Pose.IDLE : Pose.STARTLE),
                        Dialogue.option("That door only shuts from the inside.", last -> last
                                .say("...", () -> him.pose(Pose.IDLE))
                                .say("I said I'd take care of her.")
                                .say("...Wait there. I went up to the house, after he'd gone. The door was open. This was on the kitchen table.")
                                .say("Twenty years I've known him, and every time I asked, there was no downstairs. Read that.")
                                .say("I've been over his floor on my hands and knees. I can't find the way down. You keep it.", () -> Notebook.give(leads(p, him)))
                                .then(() -> { if (Aftermath.told(server)) server.getPlayerList().getPlayers().forEach(Reborn::tell); })))),
                Dialogue.option("Not yet.", then -> then.say("All right. There's no hurry. I'm not going anywhere.")));
    }

    /** Chapter Two: he saw a light come down, and he is waiting to hear what it was; and then she is home. */
    private static void second(Dialogue.Script s, ServerPlayer p, StoryActorEntity him) {
        MinecraftServer server = p.server;
        switch (Reborn.beat(server)) {
            case SMOKE -> Smoke.says(s, server, him);
            case FALL -> menu(s, p, him, "Past the ridge. You can see the smoke from my step. ...I'll be here. I'm always here. What do you need?", new HashSet<>());
            case CLAIRE -> s.ask("Well? What was it?", null, Dialogue.option("You'll have to see for yourself.", then -> {
                then.say("That's what Noah used to say, and it was never good. ...All right. I'm not going anywhere.");
                menu(then, p, him, "Do you need anything? For whatever it is?", new HashSet<>());
            }));
            case COUNTED -> SecondPage.says(s, p, him, then -> menu(then, leads(p, him), him, "What do you need for it?", new HashSet<>()));
            case MASTS, KITE -> menu(s, p, him, him.isPassenger() ? "Sit down. You can see the lights from here." : "How many's that now? ...Don't tell me. I can count them from the step.", new HashSet<>());
            case FOLLOWS -> s.ask("I've had the kettle on. I keep putting it on. Is everybody in one piece?", () -> him.pose(Pose.IDLE), Dialogue.option("What do we do now?", then -> LastNight.sends(then, p, him, last ->
                    menu(last, leads(p, him), him, "What do you need for it? Take it. Take anything.", new HashSet<>()))), Dialogue.option("Just about.", then -> menu(then, p, him, "Good. That's good. Sit down a minute.", new HashSet<>())));
            case NOON -> menu(s, p, him, "Go on. I'll be on the radio. I'm no use to anybody up there. ...Go on, before I put my coat on.", new HashSet<>());
            case WORN -> menu(s, p, him, him.isPassenger() ? "Sit down. ...Look at that. You can see the stars." : "Sit. Both of you, sit. ...Everybody, sit. I'll bring it to you. What do you want?", new HashSet<>());
            case MENDING -> menu(s, p, him, him.isPassenger() ? "Sit down. Claire's counting stars. She's up to forty, and she's been up to forty twice." : "Morning. I haven't been up all night. Who said I'd been up all night? What can I get you?", new HashSet<>());
            // (From the morning the hammering stops until the nine are home he isn't smiling: Guynorman is out there, and then one of them is missing.)
            case DOWN, PLAN, NIGHT, TAKEN, MORNING -> menu(s, p, him, him.isPassenger() ? "Sit down. You can watch the road with me." : switch (Reborn.beat(server)) {
                case DOWN -> "It's stopped. I didn't like it when it was going, and I like this less. ...What do you need?";
                case PLAN -> "Stay close tonight. All of you. What do you need, before it gets dark?";
                case NIGHT -> "Is everybody in one piece? ...Good. What do you need? He'll be back when it's dark.";
                case TAKEN -> "I've counted again. It comes out the same. ...What do you need for out there? Take it.";
                default -> "I've put every cup I own out on the counter. It isn't enough cups. What do you need?";
            }, new HashSet<>());
            case QUIET -> menu(s, p, him, him.isPassenger() ? "Sit down. You get used to it. ...No, you don't." : "Come in. He was at it till it got light. ...What do you need?", new HashSet<>());
            default -> menu(s, p, him, him.isPassenger() ? "Sit down. I'm not looking for anything. It's just a nice bench. I'd never noticed." : "Morning! Or whatever it is. What do you need? ...Don't mind me. I can't stop smiling. My face hurts.", new HashSet<>());
        }
    }

    /** The night, the button and the needles. He goes straight up to the lab with it. */
    private static void told(Dialogue.Script s, MinecraftServer server, StoryActorEntity him) {
        s.say("They knew your names? ...I've heard about the tall ones for forty years. I never thought to ask who they used to be.", () -> him.pose(him.isPassenger() ? Pose.IDLE : Pose.STARTLE));
        s.ask("Did they say anything else?", () -> him.pose(Pose.IDLE), Dialogue.option("One of them left a button. The Halcyon Drift.", then -> then
                .say("That's a ship's name. ...So that's somebody's coat. Somebody sewed that on, the night before they sailed.")
                .ask("And that's all?", null, Dialogue.option("The first one only warned us. He said nobody who goes after the needles comes home.", last -> last
                        .say("The needles?", () -> him.pose(him.isPassenger() ? Pose.IDLE : Pose.STARTLE))
                        .say("...I sold her a compass.")
                        .say("I'm going up to the lab. Shut your doors tonight. All of you.", () -> him.pose(Pose.IDLE))
                        .then(() -> { if (RebornData.get(server).flag(Reborn.TOLD_PETER, true)) { outUntil = server.getTickCount() + AT_THE_LAB; server.getPlayerList().getPlayers().forEach(Reborn::tell); } })))));
    }

    private static void menu(Dialogue.Script s, ServerPlayer p, StoryActorEntity him, String prompt, Set<String> asked) {
        MinecraftServer server = p.server;
        List<Dialogue.Option> options = new ArrayList<>();
        if (!him.isPassenger()) {
            options.add(Dialogue.option("[See what he has]", then -> { ServerPlayer looks = leads(p, him); then.then(() -> server.execute(() -> PeterShop.open(looks))); }));
            if (HiltLesson.lost(p)) options.add(Dialogue.option("I've lost the hilt.", then -> { HiltLesson.found(then, leads(p, him)); menu(then, leads(p, him), him, "What else?", asked); }));
            if (PeterShop.owed(p)) options.add(Dialogue.option("[The shelf by the window]", then -> window(then, leads(p, him), him, asked)));
        }
        // (Another of them may be asking by then: what he has for somebody is for whoever that is.)
        Consumer<Dialogue.Script> back = then -> menu(then, leads(p, him), him, "What else?", asked);
        options.add(Dialogue.option("Tell me about this place.", then -> PeterLand.ask(then, p, him, back)));
        if (RebornData.get(server).flag(Reborn.TOLD_PETER) && Reborn.at(server, Beat.VISITED)) topic(options, asked, back, "What did Lily say?", then ->
                then.say("She promised me she won't go. She looked me in the eye and promised. ...I used to look at people like that."));
        if (Reborn.from(server, Beat.HOME)) topic(options, asked, back, "How is she?", then -> {
            then.say("She's had six eggs and she's asked me to turn round twice. She keeps looking at me like I'm a trick.");
            then.say("I made her put a glove on to cut the bread. Forty-one years I've been practising that conversation, and that's what I said. Put a glove on.");
        });
        else topic(options, asked, back, "Where do you think Claire is?", then -> {
            then.say("She went in a second ahead of me, and she wasn't here when I landed. So it doesn't let you out in the order you went in. I came out early. You've only just come out.");
            then.say("I've done it on paper a hundred times, and it keeps saying the same thing. She's not lost. She's late.");
        });
        if (RebornData.get(server).flag(Aftermath.TOLD) && !Notebook.has(p)) topic(options, asked, back, "Can I see his notebook?", then ->
                then.say("I've copied it out, one for each of you. Thirty years selling paper, and I've finally used some.", () -> Notebook.give(leads(p, him))));
        if (RebornData.get(server).flag(Aftermath.TOLD) && Reborn.beat(server).before(Beat.HOME)) topic(options, asked, back, "What do you think is down there?", then -> {
            then.say("Whatever he wanted a drop of my blood for. I said no. I've been asked for it before, by better liars.");
            then.say("But he wrote down that he knows what to do about the sun. And he's not here to ask. So when he comes home, we ask him.");
        });
        if (Reborn.from(server, Beat.HOME)) guynorman(server, leads(p, him), options, asked, back);
        else if (Reborn.from(server, Beat.AFTER)) topic(options, asked, back, "Where did Guynorman go?", then ->
                then.say("Out past the mill, the last anybody saw. He took a lamp, and he didn't take a coat. He'll walk till the oil runs out. Then he'll come back for more oil."));
        else topic(options, asked, back, "What's wrong with Guynorman?", then -> {
            then.say("Maybe nothing. He's kind. He's funny. I've sold him nails for twenty years. But there's a light under his floor at three in the morning, and if you ask him, there's no downstairs. He asked me for a drop of blood once. For a survey.");
            then.say(gone(server) ? "But nobody could put that on, what he's doing now. He loves that girl. Find her first. We'll worry about his floor after."
                    : "Lily's all right. Lily's the best of them. Just be careful what you leave on his table. ...I might be wrong. I'd like to be.");
        });
        // (Until they tell him, over supper.)
        if (Reborn.beat(server).before(Beat.QUIET)) topic(options, asked, back, "Does he know who you are?", then -> {
            then.say("No. And don't you tell him. What did you say about the, about that?");
            then.ask("What did he ask you?", null, Dialogue.option("We said it was a sword fight.", a -> a.say("...A sword fight? Good. Stick to it. It's even true. That's the best kind.")));
        });
        RedLamp.peters(server, p, options, asked, back);
        topic(options, asked, back, "Is Sylar dead?", then -> then.say("I never saw him come out. I look at people's hands. He never could leave a watch alone."));
        if (him.isPassenger() && Reborn.beat(server).before(Beat.HOME)) topic(options, asked, back, "What are you looking for?", then -> {
            then.say("A light coming down. I've sat here most nights since I bought the bench. Two hundred and six shooting stars, and one goose.");
            then.say("And then you all come down at once, and I'm in the back doing the stock. By the time I'd got my lamp lit, there was nobody in any of the holes.");
        });
        options.add(Dialogue.option("Goodbye.", then -> then.say(him.isPassenger() ? "Night. Mind the step." : "Mind the step. And shut the door, the bell goes on by itself.")));
        s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
    }
    /** How things stand up at the lab, once Guynorman has come home to it. */
    private static void guynorman(MinecraftServer server, ServerPlayer leads, List<Dialogue.Option> options, Set<String> asked, Consumer<Dialogue.Script> back) {
        switch (Reborn.beat(server)) {
            case HOME -> topic(options, asked, back, "Guynorman's back?", then -> {
                then.say("He came in for candles this morning. He's laying the table for her.");
                then.say("I couldn't say it. I sold him the candles.");
            });
            case QUIET -> topic(options, asked, back, "What's Guynorman doing in there?", then -> {
                then.say("Hammering. He hasn't been in for nails. He's always been in for nails.");
                then.say("I leave a loaf on his step every morning, and every night it's still there. Give him time.");
            });
            case DOWN -> topic(options, asked, back, "Have you been in to see him?", then -> {
                then.say("I got as far as the gate. The door's wide open and there isn't one clock ticking.");
                then.say("I'll be on the radio. Tell me what you see. Don't tell me what you think I want to hear.");
            });
            case NIGHT -> {
                topic(options, asked, back, "Was that Guynorman?", then -> {
                    then.say("He asked me if she was in. I said no. He said sorry to trouble me, and he shut the door after him. He's always shut the door after him.");
                    then.say("He'll be back tonight. He won't remember he's been. So everybody comes in here before he gets to them, and I'll say it again.");
                });
                topic(options, asked, back, "How do we stop him?", then -> {
                    then.say("You don't. I've seen what you lot can do, and it closes up again. But he only ever wanted the one thing. Six o'clock.");
                    then.say("There isn't a clock going in this town. There's the bell. Six times, and take your time over it. He'd know if it was rushed.");
                });
            }
            case TAKEN -> {
                topic(options, asked, back, "Is that still Guynorman?", then -> {
                    then.say("He stood that door back up. And then he knocked on it, so as not to be rude. Yes. That's him.");
                    then.say("The arm isn't. I don't know whose that is.");
                });
                topic(options, asked, back, "Who took them?", then -> {
                    then.say("Not him. He had his back to all of us, he was going home. Something else was out there, and it waited till we were all looking the other way.");
                    then.say("I count people when they come in. It's the shop, you can't help it. I counted again when the lamps came on.");
                });
                topic(options, asked, back, "What's a lighthouse doing out there?", then -> {
                    then.say("There's no sea for two hundred miles. I've asked. So whoever keeps it lit isn't doing it for the boats.");
                    then.say("They're meant to go round so that somebody out there can see you. That one goes round like it's looking.");
                });
            }
            case MORNING -> topic(options, asked, back, "Are they really all coming?", then -> {
                then.say("Nine of them. On foot. I've had the kettle on since you called.");
                then.say("Lily drew every one of those. She used to come in and ask me what colour people's eyes were. ...I didn't always know. I made some of them up.");
            });
            case COUNTED -> {
                topic(options, asked, back, "Where did they all go?", then -> {
                    then.say("Home. Dell went and stood outside the barber's. It hasn't been a barber's for years. So he came back here and I did it, with the kitchen scissors.");
                    then.say("Dorrie's got hers up in her front window. So whoever goes past can see it.");
                });
                topic(options, asked, back, "Why did you pin his up?", then -> {
                    then.say("Because he's not home yet. That's all the wall's for.");
                    then.say("I know what he did. I'll have it out with him, once he's sat down. But you count everybody. You don't get to leave one off because you're angry with them.");
                });
            }
            case MASTS -> {
                topic(options, asked, back, "Which mast is next?", then -> SecondPage.next(then, leads, false));
                topic(options, asked, back, "Is he still out there?", then -> {
                    then.say("The baker saw somebody very tall by the mill, looking up. He said good evening. He got a good evening back.");
                    then.say("So he's been looking up. Same as I did. ...I wish he'd look at his feet.");
                });
            }
            case KITE -> topic(options, asked, back, "What does he want with the light?", then -> {
                then.say("She had a kite. Red one, with a tail. He made it out of a tablecloth. He used to stand in the wheat and shout at her to give it more string.");
                then.say("So don't be rough with him. Get it off him. But don't be rough.");
            });
            case FOLLOWS -> {
                topic(options, asked, back, "Where do the lights go?", then -> {
                    then.say("The big mirror. On top of the tower, at Noonday. It's the last line on the shopping list. I thought it said marrow.");
                    then.say("They're holding, by the way. All three. If you put your hand flat on the counter you can feel it. Like a train a long way off.");
                });
                topic(options, asked, back, "He's gone to Noonday, hasn't he?", then -> {
                    then.say("On foot. He never could abide a cart.");
                    then.say("He thinks she's on the other end. And she is, that's the thing. That's what I can't get past. He's walked the right way.");
                });
            }
            case NOON -> {
                topic(options, asked, back, "Will it hold?", then -> {
                    then.say("It holds on paper. I've been round it eleven times. It comes out the same every time.");
                    then.say("There's a gap in the middle of the drawing I don't like the look of. ...That'll be his hands. He never could draw hands.");
                });
                topic(options, asked, back, "What if he won't let go?", then -> {
                    then.say("Then you'll have to make him. The arm, I mean. Hit the arm. He's only on the end of it.");
                    then.say("And if any of you goes down, you'll wake up in here. I've put a mattress behind the counter.");
                });
            }
            case WORN -> {
                topic(options, asked, back, "How is he?", then -> {
                    then.say("Asleep, in the barn. He went in through the big doors on a hay cart, and he never stirred. Theresa's out there with him. She's telling him about soup.");
                    then.say("What was in him's in a marmalade jar. I had it on my top shelf, and it hummed so hard it had the cups off their hooks. So it's out there on a crate by his head. They're both quieter.");
                    then.say("Go over when it gets dark. Theresa's doing supper out there, for everybody, so he isn't on his own for it.");
                });
                topic(options, asked, back, "Why didn't it hold?", then -> {
                    then.say("They'd nothing left to hold it with. That's all it was.");
                    then.say("...It was right on the paper. I'll go over it again. Not tonight.");
                });
                topic(options, asked, back, "How long will they be like this?", then -> {
                    then.say("Two days, if they rest. A night in bed counts. I held something up once that was too big for me, and I couldn't lift a spoon till the Thursday.");
                    then.say("And don't let them out after dark by themselves. If there was ever a night for the tall ones to come, it's one when those two can't lift their arms.");
                });
            }
            case MENDING -> {
                topic(options, asked, back, "Can you mend him?", then -> {
                    then.say("I've made a start. The arm's stopped growing. It hasn't got any smaller, but it's stopped. That's not nothing.");
                    then.say("Mohinder used to say a body keeps the plans for itself, even when it's lost the building. I'm hoping his are in there somewhere. I write down every time that hand shuts.");
                });
                topic(options, asked, back, "What was the last page about?", then -> {
                    then.say("What page? ...Oh, that. Nothing. More of his sums. I've put it down somewhere, you know what this place is like.");
                    then.say("Have you eaten?");
                });
                topic(options, asked, back, "How long have we got?", then -> {
                    then.say("Look up. It's gone back a bit, and it's stopped there. You did that. Three masts and those two.");
                    then.say("It isn't enough. I know it isn't. Let me think, will you? I'm thinking.");
                });
                if (!Worn.describe(server).isEmpty()) topic(options, asked, back, "How long will they be like this?", then ->
                        then.say("Two days, from when they put it up. A night in bed counts for a good bit of it. Don't let them out after dark by themselves."));
            }
            default -> topic(options, asked, back, "Where do you think he is?", then ->
                    then.say("You said the bricks were on the outside. ...He's five foot eight. He has to ask me for the top shelf. I've left my back door on the latch, anyway."));
        }
    }
    private static void topic(List<Dialogue.Option> options, Set<String> asked, Consumer<Dialogue.Script> back, String question, Consumer<Dialogue.Script> answer) {
        if (!asked.contains(question)) options.add(Dialogue.option(question, then -> { asked.add(question); answer.accept(then); back.accept(then); }));
    }

    /** One thing each, for nothing: what fell was theirs before it was his. */
    private static void window(Dialogue.Script s, ServerPlayer p, StoryActorEntity him, Set<String> asked) {
        List<Dialogue.Option> options = new ArrayList<>();
        for (ItemStack stack : PeterShop.shelf(p.serverLevel())) {
            String name = stack.getHoverName().getString() + (stack.getCount() > 1 ? " x" + stack.getCount() : "");
            options.add(Dialogue.option(name, then -> then.then(() -> PeterShop.took(leads(p, him), stack.copy())).say("Good choice. I'd have picked that one. I'd have picked all of them, that's why it's a shelf.")));
        }
        options.add(Dialogue.option("I'll think about it.", then -> menu(then, p, him, "It'll keep. What else?", asked)));
        s.ask("One each. What fell in the last few years, and nobody came for. Which?", null, options.toArray(Dialogue.Option[]::new));
    }
}
