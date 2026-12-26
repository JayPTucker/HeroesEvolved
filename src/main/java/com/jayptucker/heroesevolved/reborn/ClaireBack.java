package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.village.VillageTickets;
import com.jayptucker.heroesevolved.worldwalking.Hilt;
import com.jayptucker.heroesevolved.worldwalking.ShopDoor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Claire, out of the black hole forty-one years after Peter and a second after she went in
 * (docs/volume-two-chapter-two.md, "The crash site and the reunion"). Once what was listening for her is dealt with
 * ({@link Listeners}) she comes out from behind her tree; then she goes wherever they go, until she is at Peter's
 * ({@link Reunion}); and from then on she lives there. She can't heal any more, and she doesn't know it yet.
 *
 * <p>A story actor: nothing can hurt her and she is never saved, so there is no way to lose her. Left behind, stuck or in a place
 * nobody is, she is simply with them again. Nobody may say in any of it that anything will need her.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ClaireBack {
    /** The flag of {@link RebornData} for each of them she has said her first words to, before their id. */
    static final String MET = "claire:met:";
    public static final String TAG = HeroesEvolved.MOD_ID + "_claire_back";
    /** She is behind the tree while somebody is this near, and at Peter's while somebody is. */
    private static final double SEEN = 90, NEAR = 64, FAR = 96;
    /** Everyone it waits for has to be this near for her to come out. */
    static final double REACH = 16;
    /** She walks when they are further than the first, runs past the second, and is with them again past the third (or held up this many looks). */
    private static final double WALKS = 4.2, RUNS = 9, LOST = 30;
    private static final int HELD_UP = 16;

    private enum Doing { NOTHING, HIDING, COMING, TALKING }
    private static Doing doing = Doing.NOTHING;
    private static @Nullable StoryActorEntity claire;
    private static boolean lent;
    private static int since, held;
    /** Where she had got to when she was last getting anywhere. */
    private static @Nullable Vec3 got;

    private ClaireBack() {}

    static @Nullable StoryActorEntity actor() { return claire != null && claire.isAlive() && !claire.isRemoved() ? claire : null; }
    /** A scene has her now, or gives her back. */
    static void lend(boolean now) { lent = now; held = 0; }

    /** She is there, at {@code at}: the same one if there is one. */
    static @Nullable StoryActorEntity bring(ServerLevel world, Vec3 at, float yaw) {
        StoryActorEntity her = actor();
        if (her != null && her.level() == world && her.role() == looks(world.getServer())) { her.place(at, yaw); return her; }
        leave();
        claire = StoryActorEntity.spawn(world, looks(world.getServer()), at, yaw, TAG);
        if (claire != null) claire.opensDoors();
        return claire;
    }
    /** Bleeding, until the night he mends her. */
    private static Role looks(MinecraftServer server) { return Reborn.on(server) && !Reborn.beat(server).before(Beat.MENDING) ? Role.CLAIRE_MENDED : Role.CLAIRE_FALLEN; }
    private static void leave() { if (claire != null) { claire.stopRiding(); claire.discard(); claire = null; } held = 0; }

    // ------------------------------------------------------------------
    // Where she is
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        StoryActorEntity her = actor();
        Dialogue.Talk talk = her == null ? null : Dialogue.with(her);
        if (talk != null && !lent && doing != Doing.TALKING) her.meet(talk.player.position());
        if (server.getTickCount() % 5 != 2) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null || lent) return;
        if (!Reborn.on(server) || Reborn.beat(server).before(Beat.FALL) || Reborn.at(server, Beat.FALL) && !Listeners.won(server)) { if (doing != Doing.NOTHING) stop(); leave(); return; }
        if (her != null && talk == null && her.role() != looks(server)) leave();
        switch (Reborn.beat(server)) {
            case FALL -> behind(world);
            case CLAIRE -> { if (talk == null) with(world, world.players()); }
            case HOME -> {
                // (To Guynorman's, with whoever of them is in the town; and while nobody is, she is at Peter's.)
                List<ServerPlayer> there = world.players().stream().filter(p -> Reborn.waitsFor(server, p.getUUID()) && FirstTown.inTown(world, p.blockPosition())).toList();
                if (talk != null) break;
                if (there.isEmpty()) home(world); else with(world, there);
            }
            default -> { if (talk == null) home(world); }
        }
    }

    // ---- behind her tree

    private static void behind(ServerLevel world) {
        MinecraftServer server = world.getServer();
        CrashGeometry.Place place = CrashSite.place(server);
        if (place == null || doing == Doing.TALKING) return;
        Vec3 out = CrashSite.stand(world, place, CrashGeometry.OUT);
        StoryActorEntity her = actor();
        if (her == null) {
            if (!world.isPositionEntityTicking(place.crater()) || Gathering.round(world, out, SEEN).isEmpty()) return;
            her = bring(world, CrashSite.stand(world, place, CrashGeometry.BEHIND), 0);
            if (her == null) return;
            her.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
            her.pose(Pose.BAT);
            her.meet(out);
            doing = Doing.HIDING;
        }
        if (doing == Doing.NOTHING) doing = Doing.HIDING;
        if (doing == Doing.HIDING) {
            List<BlockPos> spots = Arrays.stream(CrashGeometry.STAND).map(s -> BlockPos.containing(CrashSite.stand(world, place, s))).toList();
            if (!Gathering.here(world, "claire", Team.Quest.CRASH, out, REACH, spots, Component.translatable("reborn.heroesevolved.crash.voice").withStyle(ChatFormatting.GRAY), 100,
                    "It's gone quiet at the crash site, and there's somebody behind one of the trees. Go over there?")) return;
            if (Gathering.round(world, out, REACH).stream().anyMatch(p -> Dialogue.of(p) != null)) return;
            her.walkTo(out, .55);
            world.playSound(null, her.blockPosition(), SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.NEUTRAL, 1.2F, .7F);
            doing = Doing.COMING;
            since = server.getTickCount();
            return;
        }
        List<ServerPlayer> round = Gathering.round(world, out, REACH + 4);
        if (round.isEmpty()) { back(world, place, her); return; }
        her.meet(round.getFirst().position());
        if (!her.arrived() && server.getTickCount() - since < 70) return;
        if (her.position().distanceToSqr(out) > 1.5) her.place(out, 0);
        ServerPlayer lead = lead(world, her.position(), round);
        her.meet(lead.position());
        doing = Doing.TALKING;
        StoryActorEntity who = her;
        Dialogue.Talk talk = Dialogue.group(lead, round, her, Component.translatable("reborn.heroesevolved.crash.unknown").withStyle(ChatFormatting.GOLD), her.voice(), out(who, lead), null);
        talk.again(() -> Reborn.at(server, Beat.FALL));
        Tour.ended(server, talk, () -> {
            if (talk.broken() || !Reborn.at(server, Beat.FALL)) { doing = Doing.HIDING; if (actor() != null) back(world, place, actor()); return; }
            found(server);
        });
    }
    private static void back(ServerLevel world, CrashGeometry.Place place, StoryActorEntity her) {
        her.place(CrashSite.stand(world, place, CrashGeometry.BEHIND), 0);
        her.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
        her.pose(Pose.BAT);
        doing = Doing.HIDING;
    }

    /** She sees who it is. */
    static Dialogue.Script out(StoryActorEntity her, ServerPlayer lead) {
        Dialogue.Script s = new Dialogue.Script();
        s.narrate(Component.translatable("reborn.heroesevolved.crash.branch"));
        s.say("Stay back. I mean it. I've had a really bad...", () -> { her.pose(Pose.BAT); her.meet(lead.position()); });
        s.by(her, her.speakerName(), her.voice());
        s.say("...Oh my God. It's you.", () -> {
            her.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            her.level().playSound(null, her.blockPosition(), SoundEvents.WOOD_FALL, SoundSource.NEUTRAL, 1, .8F);
            her.pose(Pose.DROPS);
        });
        s.say("How long was I falling? It felt like a second.", () -> { her.pose(Pose.TALK); her.meet(lead.position()); });
        s.narrate(Component.translatable("reborn.heroesevolved.crash.hand"));
        s.say("Huh. Give it a minute.", () -> her.pose(Pose.HAND));
        return s;
    }

    /** They have found her. */
    static void found(MinecraftServer server) {
        doing = Doing.NOTHING;
        StoryActorEntity her = actor();
        if (her != null) { her.pose(Pose.IDLE); her.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY); }
        if (Reborn.at(server, Beat.FALL)) Reborn.go(server, Beat.CLAIRE);
    }

    // ---- with them

    /** Whom she goes with: whoever can open the door home, if they are near; else whoever is nearest of those the story waits for. */
    static @Nullable ServerPlayer lead(ServerLevel world, @Nullable Vec3 at, List<ServerPlayer> among) {
        ServerPlayer best = null;
        double least = Double.MAX_VALUE;
        for (ServerPlayer p : among) {
            if (!p.isAlive() || p.isSpectator() || CutsceneGuard.watching(p)) continue;
            double off = at == null ? 0 : p.position().distanceTo(at);
            if (!NewPowers.wields(p, NewPowers.WORLDWALKING)) off += 48;
            if (!Reborn.cast(world.getServer()).containsKey(p.getUUID())) off += 400;
            if (off < least) { best = p; least = off; }
        }
        return best;
    }

    private static void with(ServerLevel world, List<ServerPlayer> among) {
        StoryActorEntity her = actor();
        ServerPlayer lead = lead(world, her == null ? null : her.position(), among);
        if (lead == null) { if (her != null && !world.isPositionEntityTicking(her.blockPosition())) leave(); return; }
        if (her == null) {
            Vec3 by = beside(world, lead);
            if (by != null) bring(world, by, lead.getYRot());
            return;
        }
        double off = her.position().distanceTo(lead.position());
        if (off > LOST || held > HELD_UP) {
            // (Not into the air after somebody who flies, nor into the water: as soon as they stand somewhere.)
            Vec3 by = beside(world, lead);
            if (by != null) { her.place(by, 0); her.meet(lead.position()); }
            held = 0;
            return;
        }
        // They are in the shop and she isn't: she goes on in past them, however near its door they have stopped. (Two steps behind whoever stood
        // just inside, she waited out on the step, and never saw who was at the counter.)
        Vec3 in = indoors(world, her, lead);
        if (in != null) {
            if (her.pose() != Pose.IDLE) her.pose(Pose.IDLE);
            if (++held > HELD_UP) { her.place(in, 0); held = 0; }
            else if (her.arrived()) her.walkTo(in, .75);
            return;
        }
        if (off < WALKS) {
            held = 0;
            if (!her.arrived()) her.place(her.position(), her.getYRot());
            her.meet(lead.position());
            // Now and then she looks at it again.
            int t = world.getServer().getTickCount() % 420;
            Pose pose = t < 90 ? Pose.HAND : Pose.IDLE;
            if (her.pose() != pose) her.pose(pose);
            return;
        }
        if (her.pose() != Pose.IDLE) her.pose(Pose.IDLE);
        // (To and fro on one spot is held up too: at the edge of the crater, with them on the other side of it.)
        if (got == null || got.distanceToSqr(her.position()) > 1.5 * 1.5) { got = her.position(); held = 0; } else held++;
        her.walkTo(lead.position(), off > RUNS ? 1.15 : .75);
    }

    /** Just inside Peter's door, while {@code lead} is in there and she is still out in the street; else null. */
    private static @Nullable Vec3 indoors(ServerLevel world, StoryActorEntity her, ServerPlayer lead) {
        OldPeter.Front front = OldPeter.there(world) == null ? null : OldPeter.front(world.getServer());
        PictureHouse.Spot shop = front == null || !front.inside(world, lead.position()) || front.inside(world, her.position()) ? null : Reunion.spot(world);
        return shop == null ? null : shop.at(ReunionGeometry.HERS.x, ReunionGeometry.HERS.y, ReunionGeometry.HERS.z);
    }

    /** Room to stand a step or two from {@code p}, behind them first; null if they aren't on any ground themselves. */
    static @Nullable Vec3 beside(ServerLevel world, ServerPlayer p) {
        if (!p.onGround() && !p.isPassenger()) return null;
        for (double r : new double[] {2.2, 1.5, 3.2}) for (int turn : new int[] {180, 140, 220, 100, 260, 60, 300, 0}) {
            Vec3 at = standing(world, p.position().add(Vec3.directionFromRotation(0, p.getYRot() + turn).scale(r)));
            if (at != null) return at;
        }
        return standing(world, p.position());
    }
    /** Room for a person on the ground within a step or two of {@code at}, up or down; null if there is none. */
    static @Nullable Vec3 standing(Level world, Vec3 at) {
        int x = Mth.floor(at.x), z = Mth.floor(at.z), y0 = Mth.floor(at.y + .01);
        if (world instanceof ServerLevel server ? !VillageTickets.there(server, x >> 4, z >> 4) : !world.hasChunk(x >> 4, z >> 4)) return null;
        for (int dy : new int[] {0, 1, -1, -2}) {
            BlockPos b = new BlockPos(x, y0 + dy, z), under = b.below();
            var floor = world.getBlockState(under).getCollisionShape(world, under);
            if (floor.isEmpty() || !world.getFluidState(b).isEmpty()) continue;
            double top = under.getY() + floor.max(net.minecraft.core.Direction.Axis.Y);
            Vec3 feet = new Vec3(x + .5, top, z + .5);
            if (top <= b.getY() + .01 && world.noCollision(net.minecraft.world.phys.AABB.ofSize(feet.add(0, .92, 0), .6, 1.8, .6))) return feet;
        }
        return null;
    }

    // ---- at home

    /** By day at the window, on the end of his bench at dusk, and upstairs for the night. */
    private static void home(ServerLevel world) {
        OldPeter.Shop shop = OldPeter.there(world);
        StoryActorEntity her = actor();
        if (shop == null || !OldPeter.here(world.getServer())) { leave(); return; }
        double far = her == null ? NEAR : FAR;
        if (!world.isPositionEntityTicking(shop.counter()) || world.players().stream().noneMatch(p -> p.blockPosition().closerThan(shop.counter(), far))) { leave(); return; }
        long time = world.getDayTime() % 24_000;
        boolean bench = time >= OldPeter.BENCH && time < OldPeter.IN;
        BlockPos post = bench ? shop.bench().getFirst() : time >= OldPeter.OPENS && time < OldPeter.BENCH ? Smoke.window(shop) : null;
        if (her == null) {
            if (post == null) return;
            her = bring(world, Vec3.atBottomCenterOf(bench ? post.relative(shop.out()) : post), shop.out().toYRot());
            if (her == null) return;
        }
        if (her.getVehicle() instanceof Prop.Seat) { if (bench) return; her.stopRiding(); }
        if (her.pose() != Pose.IDLE) her.pose(Pose.IDLE);
        Vec3 at = Vec3.atBottomCenterOf(post == null ? shop.back() : bench ? post.relative(shop.out()) : post);
        if (her.position().distanceToSqr(at) < 1.2) {
            held = 0;
            if (post == null) { leave(); return; }
            if (bench) { if (!Prop.sit(world, her, post, shop.out().toYRot())) shop.bench().stream().filter(b -> !Prop.taken(world, b)).findFirst().ifPresent(b -> Prop.sit(world, actor(), b, shop.out().toYRot())); }
            else if (world.getNearestPlayer(her, 5) instanceof ServerPlayer near) her.meet(near.position());
            else her.meet(at.add(Vec3.atLowerCornerOf(shop.out().getNormal()).scale(8)));
            return;
        }
        if (her.arrived() || her.getNavigation().isDone()) her.walkTo(at, .6);
        if (++held > 60) { her.place(at, 0); held = 0; }
    }

    // ------------------------------------------------------------------
    // Talking to her
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof StoryActorEntity who) || !who.getTags().contains(TAG)) return;
        // (She walks at their elbow: whoever has the hilt in their hand is turning it in the air in front of her, not talking to her.)
        if (Hilt.is(event.getEntity().getItemInHand(event.getHand())) && event.getEntity() instanceof ServerPlayer p && (Reborn.at(p.server, Beat.CLAIRE) || Reborn.at(p.server, Beat.HOME)) && ShopDoor.knows(p)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || p.isSpectator() || lent || Dialogue.of(p) != null || Reborn.at(p.server, Beat.FALL)) return;
        if (Dialogue.with(who) != null) { p.displayClientMessage(Component.literal("Claire is talking to someone else."), true); return; }
        who.pose(who.isPassenger() ? Pose.IDLE : Pose.TALK);
        Dialogue.start(p, who, who.speakerName(), who.voice(), script(p, who), () -> { if (who.isAlive()) who.pose(Pose.IDLE); });
    }

    static Dialogue.Script script(ServerPlayer p, StoryActorEntity her) {
        Dialogue.Script s = new Dialogue.Script();
        if (Reborn.from(p.server, Beat.HOME)) {
            boolean sewn = Reborn.from(p.server, Beat.QUIET);
            menu(s, her.isPassenger() ? "He says this is the good bit of the day. We just sit here. It's actually kind of nice." : "Don't tell him, but I can't eat any more eggs.", new HashSet<>(), "I'll let you get on.",
                    her.isPassenger() ? "Get on with what? I'm sitting on a bench." : "Mind the step! ...Oh my God. I work here.",
                    Reborn.at(p.server, Beat.NIGHT) ? topic("Did you see him?", "It was his face. It was just his normal face, all the way up there.", "He looked so sorry to bother us.")
                            : Reborn.at(p.server, Beat.TAKEN) ? topic("Are you okay?", "I was counting. That's what you do now, you count. And then the last light came on, and it was just road.",
                            "I've been the one who's missing. Go and get them. And don't take forty-one years.")
                            : Reborn.at(p.server, Beat.COUNTED) ? topic("What did Dorrie say to you?", "She asked me where Lily was. And I always say something. I always, always say something. And I just stood there.",
                                    "She figured it out from my face. She was really nice about it. That was worse.")
                            : Reborn.at(p.server, Beat.MASTS) ? topic("What can you see from the roof?", "Everything! You can see the lights go up. You can see the whole street looking at them.", "Peter says get down. I said, I've fallen off way higher than this. And he said, not lately.")
                            : Reborn.at(p.server, Beat.KITE) ? topic("Can you see him?", "I can see the light. It keeps getting shorter. Like somebody's reeling it in.", "Go. Why are you talking to me? Go!")
                            : Reborn.at(p.server, Beat.FOLLOWS) ? topic("Did you see him go?", "He walked right along under it. He never looked down once. He went through a hedge.", "That's what it looks like, isn't it? Someone who's still looking. I used to think it'd look sad.")
                            : Reborn.at(p.server, Beat.NOON) ? topic("Are you two staying here?", "He says we are. He's said it four times.", "He's put his coat on twice. So.")
                            : Reborn.at(p.server, Beat.WORN) ? topic("You came to the gate.", "He had his coat on before you were out of the street. He goes, I'm only going to look.", "...Did it look at me? The light? It felt like it looked at me. That's dumb. Forget it.")
                            : Reborn.at(p.server, Beat.MENDING) ? topic("Is Peter okay?", "He had the stove going in the middle of the night. It's like a thousand degrees out. He said he was cold.", "And then he put a blanket on me. I was awake. Don't tell him.") : null,
                    Reborn.at(p.server, Beat.COUNTED) ? topic("Can he draw?", "No! It's a potato! It's got arms!", "...He's done me one as well. I've got three fingers. I put it up over my bed.") : null,
                    Reborn.at(p.server, Beat.MENDING) ? topic("How's the hand?", "The bandage came off. It's going to scar. Look! ...No, look, right there. I did that. That one's mine.", "Peter won't look at it. It's just a scar.")
                            : sewn ? topic("How's the hand?", "Nine stitches. He talked about soup the whole way through.", "He was so nice to me.")
                            : topic("How's the hand?", "It throbs. Does it always throb? How do you people live like this?"),
                    topic("What's it like, seeing him?", "One second he's hauling me out of a hole in the sky. The next he can't get the lid off a jar.", "But he does this thing with his eyebrows when he's worried. That's him. That's completely him."),
                    topic("Forty-one years.", "I know. He keeps saying it like it's nothing. He painted my name on a sign. I'd only been gone a second."),
                    topic("Do you remember any of it?", "Falling? No. It was loud, and then it was trees."));
            return s;
        }
        menu(s, RebornData.get(p.server).flag(MET + p.getUUID(), true) ? "I can walk. I'm fine. Everything's fine. Why are you all looking at me like that?" : "Where are we going? Is it far?", new HashSet<>(),
                "Stay close.", "I'm close. I'm so close. Go.",
                topic("What do you remember?", "Peter had my arm. Then he didn't. Then there were trees. That's the whole thing.", "Is he here? ...You're all doing the same face. Stop doing the face."),
                topic("How's your hand?", "Still going. Which is weird, right? It never does this."),
                topic("There's somebody you should see.", "Who? ...Okay. Don't tell me. Nobody ever tells me anything till I'm standing in it anyway."),
                topic("What were those things?", "I was hoping you knew. They just stood there. For hours. I don't think I breathed."));
        return s;
    }
    private record Topic(String question, String... answers) {}
    private static Topic topic(String question, String... answers) { return new Topic(question, answers); }
    private static void menu(Dialogue.Script s, String prompt, Set<String> asked, String leaves, String last, Topic... topics) {
        List<Dialogue.Option> options = new ArrayList<>();
        Consumer<Dialogue.Script> back = then -> menu(then, "What?", asked, leaves, last, topics);
        for (Topic t : topics) if (t != null && !asked.contains(t.question)) options.add(Dialogue.option(t.question, then -> { asked.add(t.question); for (String a : t.answers) then.say(a); back.accept(then); }));
        options.add(Dialogue.option(leaves, then -> then.say(last)));
        s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** Whatever she is saying is broken off. */
    static void stop() {
        StoryActorEntity her = actor();
        Dialogue.Talk talk = her == null ? null : Dialogue.with(her);
        if (talk != null) { Tour.forget(talk); Dialogue.end(talk); }
        doing = Doing.NOTHING;
        lent = false;
        leave();
    }
    /** It is as if she had been found, by whoever is near. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (world == null || !Reborn.at(server, Beat.FALL) || !Listeners.won(server)) return "Claire isn't behind a tree now.";
        StoryActorEntity her = actor();
        Dialogue.Talk talk = her == null ? null : Dialogue.with(her);
        if (talk != null) { Tour.forget(talk); Dialogue.end(talk); }
        found(server);
        return "They have found Claire. She goes where they go.";
    }
    static String describe(MinecraftServer server) {
        StoryActorEntity her = actor();
        if (her == null) return "she isn't anywhere to be seen now";
        return "she is at " + her.blockPosition().toShortString() + (doing == Doing.HIDING ? ", behind her tree" : "");
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { claire = null; lent = false; held = since = 0; doing = Doing.NOTHING; }
}
