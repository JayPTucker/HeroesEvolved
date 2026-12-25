package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.vibe.Doorway;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * How a Worldwalker finds out what Hiro's hilt opens (the user, December 25, 2026: "very early on and peter can help guide the player to
 * it once peter learns what worldwalking can do"). The first time they walk into the shop with the power awake, every handle on Peter's
 * wall rattles, and between them the two work out that it is a handle, and whose door it is ({@link ShopDoor}). In a world that is past
 * that already it is the next time they come in. It is he who has the hilt, if they came without it. In a world whose shop somebody else
 * keeps, they work it out alone.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class HiltLesson {
    /** {@link RebornData}'s: he has looked up and seen somebody come in by a door that isn't there. */
    private static final String SEEN = "peter:shop_door";
    /** Whoever said "not now": they aren't asked again before they have been out of the shop. */
    private static final Set<UUID> LATER = new HashSet<>();
    /** What is still to happen in a scene, by the server's tick. */
    private record Step(int at, Runnable does) {}
    private static final List<Step> STEPS = new ArrayList<>();

    private HiltLesson() {}

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        if (!STEPS.isEmpty()) for (Step s : List.copyOf(STEPS)) if (now >= s.at) { STEPS.remove(s); s.does.run(); }
        if (now % 10 != 3) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null || world.players().isEmpty()) return;
        OldPeter.Front shop = null;
        for (ServerPlayer p : List.copyOf(world.players())) {
            if (ShopDoor.knows(p) || !NewPowers.wields(p, NewPowers.WORLDWALKING)) continue;
            if (shop == null && (shop = OldPeter.front(server)) == null) return;
            if (!shop.inside(world, p.position())) { LATER.remove(p.getUUID()); continue; }
            if (!LATER.contains(p.getUUID())) begin(p, shop);
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { LATER.clear(); STEPS.clear(); }

    /** Whether nothing that matters more is going on in there: the tour, a scene, news he hasn't had. */
    private static boolean quiet(ServerPlayer p) {
        MinecraftServer server = p.server;
        return p.isAlive() && !p.isSpectator() && FirstTown.shopOpen(p.serverLevel()) && Dialogue.of(p) == null && !CutsceneGuard.watching(p) && !PeterScene.playing()
                && !Reborn.at(server, Beat.TOUR) && !(Reborn.from(server, Beat.AFTER) && !RebornData.get(server).flag(Aftermath.TOLD));
    }

    /** Starts it for {@code p}, who is in the shop; false if this isn't the moment. */
    static boolean begin(ServerPlayer p, OldPeter.Front shop) {
        if (!quiet(p)) return false;
        if (!OldPeter.here(p.server)) { alone(p, shop); return true; }
        StoryActorEntity him = OldPeter.actor();
        // At night there is nobody to ask; and he has to be done with whoever is ahead of them.
        if (him == null || him.isPassenger() || Dialogue.with(him) != null || him.distanceToSqr(p) > 12 * 12 || !shop.inside(shop.world(), him.position())) return false;
        List<ServerPlayer> round = shop.world().players().stream().filter(q -> q != p && !q.isSpectator() && Dialogue.of(q) == null && shop.inside(shop.world(), q.position())).toList();
        him.face(p.position());
        Dialogue.group(p, round, him, him.speakerName(), him.voice(), script(p, him, shop), () -> { if (him.isAlive()) him.pose(Pose.IDLE); if (!ShopDoor.knows(p)) LATER.add(p.getUUID()); });
        return true;
    }

    /** What they all say: drafts of the plan's, which the user saw ({@code docs/worldwalking.md}). */
    static Dialogue.Script script(ServerPlayer p, StoryActorEntity him, OldPeter.Front shop) {
        Dialogue.Script s = new Dialogue.Script();
        Runnable talk = () -> { him.pose(Pose.TALK); him.face(p.position()); }, quiet = () -> { him.pose(Pose.IDLE); him.face(p.position()); };
        boolean brought = Hilt.has(p);
        s.then(() -> { rattle(shop, 0); him.pose(Pose.STARTLE); });
        s.narrate(Component.translatable("reborn.heroesevolved.hilt.rattle"));
        s.say("I've sold a lot of handles. Never known them do that.", quiet);
        s.say("Go and stand over there. ...Now come back.", () -> { him.pose(Pose.POINT); rattle(shop, 24); });
        s.say("It's you.", quiet);
        s.ask("Go on, then. Show me what you can do.", talk,
                Dialogue.option("[Cut the air open]", then -> {
                    then.then(() -> { ShopDoor.cut(p); him.pose(Pose.STARTLE); round(p, him); });
                    then.narrate(Component.translatable("reborn.heroesevolved.hilt.round"));
                    then.say("So it's a door. You make doors.", talk);
                    if (brought) then.say("And you've been walking about with a handle in your bag.", () -> { him.pose(Pose.POINT); him.face(p.position()); });
                    else {
                        then.say("Is this yours? It came down in the yard last night. Landed standing up.", () -> { him.pose(Pose.REACH); him.face(p.position()); give(p); });
                        then.say("So that's a handle.", quiet);
                    }
                    then.say("Go outside. Down the road, far as you like. Hold it out in front of you, think of here, and turn it.", talk);
                    then.then(() -> learn(p));
                }),
                Dialogue.option("Not now.", then -> then.say("All right. They'll keep. It's mostly handles, my trade. They're very patient.", talk)));
        return s;
    }
    private static void learn(ServerPlayer p) {
        ShopDoor.teach(p, true);
        p.sendSystemMessage(Component.translatable("worldwalking.heroesevolved.shop.how", Component.keybind("key.use")).withStyle(ChatFormatting.LIGHT_PURPLE));
    }
    private static void give(ServerPlayer p) { if (!Hilt.has(p)) Hilt.hand(p); }

    /** Nobody here has ever heard of any of this: the handles say it themselves. */
    private static void alone(ServerPlayer p, OldPeter.Front shop) {
        rattle(shop, 0);
        p.sendSystemMessage(Component.translatable("reborn.heroesevolved.hilt.alone").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        if (!Hilt.has(p)) {
            p.sendSystemMessage(Component.translatable("reborn.heroesevolved.hilt.counter").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            give(p);
        }
        learn(p);
    }

    /** Every handle on the wall, one after another and then all at once. */
    private static void rattle(OldPeter.Front shop, int in) {
        int now = shop.world().getServer().getTickCount() + in;
        Vec3 wall = Vec3.atCenterOf(shop.door()).subtract(Vec3.atLowerCornerOf(shop.out().getNormal()).scale(4)).add(0, 1, 0);
        var random = shop.world().random;
        for (int i = 0; i < 16; i++) {
            Vec3 at = wall.add((random.nextDouble() - .5) * 7, random.nextDouble() * .8, (random.nextDouble() - .5) * 4);
            float loud = Math.min(1, .35F + i * .06F), pitch = 1.1F + random.nextFloat() * .7F;
            STEPS.add(new Step(now + (int) (26 * Math.sqrt(i / 16.0)), () -> shop.world().playSound(null, at.x, at.y, at.z, random.nextInt(3) == 0 ? SoundEvents.CHAIN_HIT : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, loud * .6F, pitch)));
        }
    }
    /** He goes all the way round what they have cut, looking for what holds it up. */
    private static void round(ServerPlayer p, StoryActorEntity him) {
        int now = p.server.getTickCount();
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot()), side = new Vec3(-look.z, 0, look.x), cut = p.position().add(look.scale(1.6));
        // Behind it is the counter, if they stood at it: only where there is shop floor to walk on.
        List<Vec3> way = java.util.stream.Stream.of(cut.add(look.scale(1.6)), cut.add(side.scale(1.8)), cut.subtract(look.scale(2.8)).add(side.scale(.9)), cut.subtract(side.scale(1.8)))
                .filter(at -> floor(p, at)).toList();
        for (int i = 0; i < way.size(); i++) {
            Vec3 to = way.get(i);
            STEPS.add(new Step(now + 14 + i * 34, () -> { if (him.isAlive()) { him.pose(Pose.IDLE); him.walkTo(to, .55); } }));
        }
    }

    /** Whether somebody can stand at {@code at}, on the same floor as {@code p}. */
    private static boolean floor(ServerPlayer p, Vec3 at) {
        BlockPos feet = BlockPos.containing(at.x, p.getY() + .1, at.z);
        var level = p.serverLevel();
        return level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                && !level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty();
    }

    // ---- Afterwards

    /** Whether {@code p} would have the hilt if they hadn't lost it: he finds it again, every time. */
    static boolean lost(ServerPlayer p) { return ShopDoor.knows(p) && NewPowers.wields(p, NewPowers.WORLDWALKING) && !Hilt.has(p); }
    static void found(Dialogue.Script s, ServerPlayer p) { s.say("Is this yours? It came down in the yard last night. Landed standing up.", () -> give(p)); }

    /** {@code p}'s door has just opened on the shop: the first time, he looks up from the counter. */
    public static void opened(ServerPlayer p, ServerLevel world) {
        StoryActorEntity him = OldPeter.actor();
        OldPeter.Front shop = OldPeter.front(p.server);
        List<Doorway.End> ends = ShopDoor.ends(p);
        if (him == null || shop == null || ends == null || him.isPassenger() || !shop.inside(world, him.position()) || Dialogue.with(him) != null || !RebornData.get(p.server).flag(SEEN, true)) return;
        him.pose(Pose.STARTLE);
        him.face(Vec3.atBottomCenterOf(shop.door()));
        STEPS.add(new Step(p.server.getTickCount() + 60, () -> { if (him.isAlive() && Dialogue.with(him) == null) him.pose(Pose.IDLE); }));
        String line = "We're shut. ...Oh. Oh, that's clever.";
        for (ServerPlayer q : p.server.getPlayerList().getPlayers()) {
            if (shop.inside(q.serverLevel(), q.position())) Speech.say(q, him, him.speakerName(), him.voice(), line, false);
            else if (q.serverLevel() == ends.getFirst().level() && q.position().closerThan(ends.getFirst().sill(), 12)) Speech.voice(q, him.speakerName(), him.voice(), Component.literal(line), false);
        }
    }
}
