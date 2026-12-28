package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.nights.Nights;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.Barn;
import com.jayptucker.heroesevolved.town.FirstTown;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Laying low (docs/volume-two-chapter-one.md, "The barn"). Peter has run them out here: at its door he says whose it is and what they are
 * to do in it, and goes back for Lily. After dark he comes again with a lamp and an armful of
 * blankets, says what has to be said, and leaves them its key; at first light he is back with bread, and sees what stirs in
 * the ones Aurora and Sunborn sleep in ({@link Stirring}). In a world without him the first night passes in one line.
 * <ul>
 *   <li>He comes once everyone the story waits for is in there ({@link Gathering}). If they slept the night through first, or
 *   went off, he comes when they are all back, whatever the hour.</li>
 *   <li>The morning is only his to see: nothing waits for it, and nothing is lost if nobody is there.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BarnNight {
    /** From this hour he comes, and this long after they got there he comes by day too (in days). He has to have been to town and back first. */
    static final int DARK = 13_700, THERE_AND_BACK = 20 * 40;
    static final float MISSED = .45F;
    /** At first light he is back until this hour. */
    static final int MORNING = 2_400;
    /** How near the middle of the barn's floor everyone has to be, and how far off he comes from and goes to. */
    private static final double REACH = 11;
    /** Anybody this near it is laying low there. */
    static final double ROUND = 32;
    private static final int OFF = 16;
    private static final String DAWN = "barn:dawn";
    /** How long he watches what stirs in them before he says a word: nobody else is drawn while the box is up. */
    private static final int SEES = 74;

    private enum Doing { NOTHING, SHOWING, WAITING, COMING, TALKING, MORNING_IN, MORNING_SEES, MORNING_LOOKS, GOING }
    private static Doing doing = Doing.NOTHING;
    private static int since;
    /** When he went back for her, by the server's clock. */
    private static int went = -THERE_AND_BACK;

    /** Where the light of his lamp is while he carries it: a held one lights nothing, and the barn has no other. */
    private static @Nullable BlockPos lit;

    private BarnNight() {}

    static boolean playing() { return doing != Doing.NOTHING; }
    /** Whether he is in at first light and watches what stirs in them. */
    static boolean stirs() { return doing == Doing.MORNING_SEES; }

    /** Whether {@code p} is at the barn on the first night there ({@code mission/Missions}). */
    public static boolean in(ServerPlayer p) {
        if (!Reborn.at(p.server, Beat.BARN) || p.level() != NewWorld.world(p.server)) return false;
        Barn.Spot barn = FirstTown.barn(p.serverLevel());
        return barn != null && middle(barn).closerThan(p.position(), ROUND);
    }

    private static void to(MinecraftServer server, Doing next) { doing = next; since = server.getTickCount(); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 != 3) return;
        ServerLevel world = NewWorld.world(server);
        Barn.Spot barn = world == null ? null : FirstTown.barn(world);
        if (barn == null) { if (playing()) over(); return; }
        int waited = server.getTickCount() - since;
        StoryActorEntity peter = OldPeter.actor();
        shine(world, peter);
        switch (doing) {
            case NOTHING -> {
                if (Girders.playing() || Leaving.playing()) return;
                // (Whoever's game went as he gave the keys out, or who was off somewhere, finds theirs in there.)
                if (Reborn.from(server, Beat.LOW)) for (ServerPlayer p : Gathering.round(world, middle(barn), REACH)) if (Reborn.waitsFor(server, p.getUUID())) give(p);
                if (due(server) && server.getTickCount() - went >= THERE_AND_BACK) { if (OldPeter.here(server)) to(server, Doing.WAITING); else alone(world, barn); }
                else if (dawn(server) && OldPeter.here(server) && OldPeter.actor() == null) morning(world, barn);
            }
            case WAITING -> {
                if (!Reborn.at(server, Beat.BARN)) { over(); return; }
                Vec3 middle = middle(barn);
                if (!Gathering.here(world, "barn", middle, REACH, FirstTown.marked(world, "barn_arrive"), Component.literal("Peter").withStyle(Role.PETER_OLD.color), 88,
                        "It's Peter. She's home. I'm on my way to the barn, and I'd sooner say this once. Will you be there?")) return;
                if (Gathering.round(world, middle, REACH).stream().anyMatch(p -> Dialogue.of(p) != null || p.isSleeping())) return;
                if (come(world, barn, true)) to(server, Doing.COMING);
            }
            case COMING -> {
                if (peter == null) { to(server, Doing.WAITING); return; }
                if (in(world, barn, peter, waited)) { to(server, Doing.TALKING); talk(world, barn, peter, 0); }
            }
            case MORNING_IN -> {
                if (peter == null) { over(); return; }
                if (!in(world, barn, peter, waited)) return;
                for (ServerPlayer p : stirred(world, barn)) Stirring.show(p, Stirring.When.DAWN);
                peter.pose(Pose.STARTLE);
                to(server, Doing.MORNING_SEES);
            }
            case MORNING_SEES -> {
                if (peter == null) { over(); return; }
                if (waited >= SEES) { to(server, Doing.MORNING_LOOKS); looks(world, barn, peter); }
            }
            case GOING -> {
                Vec3 off = outside(world, barn);
                if (peter == null || peter.position().distanceToSqr(off) < 4 || waited > 20 * 25) { if (peter != null) peter.discard(); over(); }
                else if (peter.arrived() || peter.getNavigation().isDone()) peter.walkTo(off, .8);
            }
            default -> {}
        }
    }

    /** Whether he is to come now: they are at the barn, and it is dark, or was. */
    static boolean due(MinecraftServer server) {
        if (!Reborn.at(server, Beat.BARN)) return false;
        long hour = server.overworld().getDayTime() % 24_000;
        return hour >= DARK && hour < 23_000 || Reborn.days(server) > MISSED;
    }
    static boolean dawn(MinecraftServer server) {
        return Reborn.at(server, Beat.LOW) && server.overworld().getDayTime() % 24_000 < MORNING && !RebornData.get(server).flag(DAWN);
    }

    /** His lamp lights where he is, as long as it is in his hand. */
    private static void shine(ServerLevel world, @Nullable StoryActorEntity peter) {
        BlockPos now = playing() && peter != null && peter.getMainHandItem().is(Items.LANTERN) ? peter.blockPosition().above() : null;
        if (java.util.Objects.equals(now, lit)) return;
        if (lit != null && world.getBlockState(lit).is(Blocks.LIGHT)) world.removeBlock(lit, false);
        lit = null;
        if (now == null || !world.getBlockState(now).isAir()) return;
        world.setBlock(now, Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 13), 3);
        lit = now;
    }

    // ------------------------------------------------------------------
    // Where
    // ------------------------------------------------------------------

    /** Just outside its doors, with everybody who has run there in front of him. */
    static BlockPos doors(Barn.Spot barn) { return barn.cell(8, 1, 3); }
    static Vec3 middle(Barn.Spot barn) { return Vec3.atBottomCenterOf(barn.cell(7, 1, 9)); }
    private static Vec3 stands(ServerLevel world, Barn.Spot barn) { return Vec3.atBottomCenterOf(FirstTown.marked(world, "barn_peter").stream().findFirst().orElse(barn.cell(7, 1, 6))); }
    private static Vec3 outside(ServerLevel world, Barn.Spot barn) { return Vec3.atBottomCenterOf(Tour.ground(world, barn.door().relative(barn.facing(), OFF))); }

    /** He is out in the wheat, on his way in: with the lamp and the blankets, or with bread. */
    private static boolean come(ServerLevel world, Barn.Spot barn, boolean night) {
        OldPeter.lend(true);
        StoryActorEntity old = OldPeter.actor();
        if (old != null) old.discard();
        Vec3 from = outside(world, barn);
        StoryActorEntity peter = OldPeter.bring(world, BlockPos.containing(from));
        if (peter == null) { OldPeter.lend(false); return false; }
        peter.place(from, 0);
        peter.face(stands(world, barn));
        peter.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(night ? Items.LANTERN : Items.BREAD));
        if (night) peter.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.BROWN_WOOL));
        peter.walkTo(stands(world, barn), .8);
        return true;
    }
    /** Whether he is where he talks from; put there if the way in was too much for him. */
    private static boolean in(ServerLevel world, Barn.Spot barn, StoryActorEntity peter, int waited) {
        Vec3 at = stands(world, barn);
        if (waited > 20 * 20) peter.place(at, 0);
        if (peter.position().distanceToSqr(at) > 1.4) { if (peter.arrived() || peter.getNavigation().isDone()) peter.walkTo(at, .8); return false; }
        world.getEntitiesOfClass(ServerPlayer.class, peter.getBoundingBox().inflate(10)).stream().findFirst().ifPresent(p -> peter.face(p.position()));
        return true;
    }
    private static void leaves(MinecraftServer server) {
        StoryActorEntity peter = OldPeter.actor();
        if (peter != null) peter.pose(Pose.IDLE);
        went = server.getTickCount();
        to(server, Doing.GOING);
    }

    // ------------------------------------------------------------------
    // Getting there
    // ------------------------------------------------------------------

    /** They have run all the way after him ({@link Leaving}): he tells {@code who} where they are, and goes back for Lily. */
    static void arrived(ServerLevel world, List<ServerPlayer> who) {
        MinecraftServer server = world.getServer();
        Barn.Spot barn = FirstTown.barn(world);
        if (barn == null || playing() || !OldPeter.here(server)) return;
        OldPeter.lend(true);
        Vec3 stands = Vec3.atBottomCenterOf(doors(barn));
        StoryActorEntity peter = OldPeter.bring(world, BlockPos.containing(stands));
        if (peter == null) { OldPeter.lend(false); return; }
        peter.stopRiding();
        peter.land();
        peter.place(stands, 0);
        peter.pose(Pose.IDLE);
        to(server, Doing.SHOWING);
        shows(world, barn, peter, 0);
    }
    private static void shows(ServerLevel world, Barn.Spot barn, StoryActorEntity peter, int tries) {
        MinecraftServer server = world.getServer();
        List<ServerPlayer> round = Gathering.round(world, Vec3.atBottomCenterOf(barn.door()), REACH);
        // (Nobody to say it to, or nobody who will listen: they will find it out at night.)
        if (round.isEmpty() || tries > 2) { leaves(server); return; }
        ServerPlayer lead = round.stream().filter(p -> NewPowers.wields(p, NewPowers.REDSHIFT)).findFirst().orElse(round.getFirst());
        peter.face(lead.position());
        Dialogue.Talk talk = Dialogue.group(lead, round, peter, peter.speakerName(), peter.voice(), placeScript(peter, lead), null);
        talk.again(() -> doing == Doing.SHOWING);
        Tour.ended(server, talk, () -> {
            if (doing != Doing.SHOWING) return;
            if (talk.broken() && peter.isAlive()) shows(world, barn, peter, tries + 1);
            else leaves(server);
        });
    }
    /** Whose it is, and what they are to do in it. */
    static Dialogue.Script placeScript(StoryActorEntity peter, ServerPlayer lead) {
        Dialogue.Script s = new Dialogue.Script();
        s.say("...Here. This is my place. Nobody comes out here but me.", () -> { peter.pose(Pose.TALK); peter.face(lead.position()); });
        s.ask("You need to lay low for a while. All of you. Stay inside, and stay off that road.", () -> peter.pose(Pose.TALK),
                Dialogue.option("What hit the sun?", then -> then.say("I don't know. I've seen things come out of a sky before. I never saw one go in.", () -> peter.pose(Pose.IDLE))),
                Dialogue.option("How long is a while?", then -> then.say("Until they've got something else to talk about. After today, that might not be long.", () -> peter.pose(Pose.IDLE))));
        s.say("I'm going back for Lily. I'll see her home, and then I'll come and tell you she's all right. After dark. ...Go on. Get in.", () -> peter.pose(Pose.TALK));
        return s;
    }

    // ------------------------------------------------------------------
    // The night
    // ------------------------------------------------------------------

    private static void talk(ServerLevel world, Barn.Spot barn, StoryActorEntity peter, int tries) {
        MinecraftServer server = world.getServer();
        List<ServerPlayer> round = Gathering.round(world, middle(barn), REACH + 4);
        ServerPlayer ran = round.stream().filter(p -> NewPowers.wields(p, NewPowers.REDSHIFT)).findFirst().orElse(null), lead = ran != null ? ran : round.isEmpty() ? null : round.getFirst();
        // Nobody left to say it to: he goes, and comes again once they are all back. (Asked to stop three times, he puts the things down.)
        if (lead == null) { stop(); return; }
        if (tries > 2) { done(world, barn, round); return; }
        Dialogue.Talk talk = Dialogue.group(lead, round, peter, peter.speakerName(), peter.voice(), script(world, barn, peter, lead, ran != null, round.size() > 1, RebornData.get(server).flag(PeterScene.SOME)), null);
        talk.again(() -> Reborn.at(server, Beat.BARN));
        Tour.ended(server, talk, () -> {
            if (!talk.broken()) done(world, barn, Gathering.round(world, middle(barn), REACH + 8));
            else if (peter.isAlive()) talk(world, barn, peter, tries + 1);
            else stop();
        });
    }

    /** What he says. {@code ran}: {@code lead} is the one it came back for; {@code more}: they aren't alone; {@code some}: they had told him that one of them had something. */
    static Dialogue.Script script(ServerLevel world, Barn.Spot barn, StoryActorEntity peter, ServerPlayer lead, boolean ran, boolean more, boolean some) {
        Dialogue.Script s = new Dialogue.Script();
        s.say("She's home. She's had a cup of tea, and she isn't saying a word. I told her father a rope went.", () -> { peter.pose(Pose.IDLE); peter.face(lead.position()); });
        if (ran) {
            s.narrate(Component.translatable("reborn.heroesevolved.barn.lamp", lead.getDisplayName()));
            s.say("Forty-one years I've waited to see somebody do that. I could have done without it being in the middle of the street.", () -> peter.pose(Pose.REACH));
            if (some) s.ask("You said it wasn't what you had. You didn't say it was that.", () -> peter.pose(Pose.TALK), Dialogue.option("We didn't know. Not until then.", then -> {}));
            else s.ask("You said none of you had any.", () -> peter.pose(Pose.TALK), Dialogue.option("We didn't. Not until then.", then -> {}));
        } else if (some) s.ask("You got her out from under that. And then you ran, in front of half the town.", () -> peter.pose(Pose.TALK), Dialogue.option("There wasn't time to think.", then -> {}));
        else s.ask("You pulled her out of that on your own two feet. You did tell me none of you had any.", () -> peter.pose(Pose.TALK), Dialogue.option("We haven't.", then -> {}));
        s.say(ran ? "Then it isn't finished. ...All right. All right." : some ? "No. There never is. ...All right. All right." : "Then it may not be finished with you yet. ...All right. All right.", () -> peter.pose(Pose.IDLE));
        s.then(() -> lay(world, barn, peter));
        s.say("Beds are up the ladder and down here. They're dry. The door sticks, so lift it. That's the key. It's yours, if you want it: I've a shop to sleep in.", () -> peter.pose(Pose.TALK));
        s.say("You stay out of sight tomorrow. They're good people, but they're frightened of anything they can't put a name to, and I don't want that to be you.");
        s.say("After that, come in" + (more ? " one or two at a time" : "") + ". And walk.", () -> peter.pose(Pose.POINT));
        return s;
    }

    /** The lamp goes on the table, the blankets on the hay, and everybody has a key. */
    private static void lay(ServerLevel world, Barn.Spot barn, @Nullable StoryActorEntity peter) {
        for (BlockPos at : FirstTown.marked(world, "barn_lamp")) if (world.getBlockState(at).isAir()) {
            world.setBlock(at, Blocks.LANTERN.defaultBlockState(), 3);
            world.playSound(null, at, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS, 1, 1);
        }
        if (peter != null) { peter.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY); peter.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY); }
        shine(world, peter);
        for (ServerPlayer p : Gathering.round(world, middle(barn), REACH + 8)) give(p);
    }
    /** The barn's key: something to keep, once for each of them. */
    static ItemStack key() {
        ItemStack key = new ItemStack(Items.TRIPWIRE_HOOK);
        key.set(DataComponents.ITEM_NAME, Component.translatable("reborn.heroesevolved.barn.key"));
        key.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("reborn.heroesevolved.barn.key.lore").withStyle(ChatFormatting.GRAY))));
        return key;
    }
    private static void give(ServerPlayer p) {
        if (!RebornData.get(p.server).flag("key:" + p.getUUID(), true)) return;
        ItemStack key = key();
        if (!p.getInventory().add(key)) p.drop(key, false);
        p.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, .6F, 1.5F);
    }

    private static void done(ServerLevel world, Barn.Spot barn, List<ServerPlayer> round) {
        MinecraftServer server = world.getServer();
        lay(world, barn, OldPeter.actor());
        Reborn.go(server, Beat.LOW);
        leaves(server);
    }

    /** A world whose Peter never came through: nobody comes, and that is said in a line. */
    private static void alone(ServerLevel world, Barn.Spot barn) {
        MinecraftServer server = world.getServer();
        List<ServerPlayer> round = Gathering.round(world, middle(barn), REACH + 8);
        if (round.isEmpty()) return;
        for (ServerPlayer p : round) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.barn.alone").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lay(world, barn, null);
        Reborn.go(server, Beat.LOW);
    }

    // ------------------------------------------------------------------
    // First light
    // ------------------------------------------------------------------

    /** Those near the barn who one of the two sleeps in, up and about. */
    private static List<ServerPlayer> stirred(ServerLevel world, Barn.Spot barn) {
        return Gathering.round(world, middle(barn), 40).stream().filter(p -> Stirring.which(p) >= 0 && !p.isSleeping()).toList();
    }

    private static void morning(ServerLevel world, Barn.Spot barn) {
        if (stirred(world, barn).stream().noneMatch(p -> Gathering.near(p, world, middle(barn), REACH + 3))) return;
        RebornData.get(world.getServer()).flag(DAWN, true);
        if (come(world, barn, false)) to(world.getServer(), Doing.MORNING_IN);
    }

    private static void looks(ServerLevel world, Barn.Spot barn, StoryActorEntity peter) {
        MinecraftServer server = world.getServer();
        List<ServerPlayer> all = stirred(world, barn);
        ServerPlayer first = all.stream().filter(p -> Dialogue.of(p) == null).min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(peter))).orElse(null);
        if (first == null) { leaves(server); return; }
        peter.face(first.position());
        for (ServerPlayer p : Gathering.round(world, middle(barn), REACH + 3)) {
            ItemStack bread = new ItemStack(Items.BREAD, 2);
            if (!p.getInventory().add(bread)) p.drop(bread, false);
        }
        peter.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        Dialogue.Talk talk = Dialogue.group(first, Gathering.round(world, middle(barn), REACH + 3), peter, peter.speakerName(), peter.voice(), dawnScript(peter, first, Nights.behind(world)), null);
        Tour.ended(server, talk, () -> leaves(server));
    }
    /** {@code came}: the Endborn have been in the night ({@code nights/Nights}). He hears that much of it now, and the rest at his shop ({@link OldPeter}). */
    static Dialogue.Script dawnScript(StoryActorEntity peter, ServerPlayer first, boolean came) {
        Dialogue.Script s = new Dialogue.Script();
        s.say("Morning. I've brought bread. It's yesterday's, but so am I.", () -> peter.pose(Pose.IDLE));
        if (came) {
            s.ask("...None of you slept.", () -> peter.pose(Pose.TALK), Dialogue.option("The tall ones came.", then -> {}));
            s.say("Out here? ...Is anybody hurt? Then sit down and eat. When the shop's open again, you'll tell me all of it.", () -> peter.pose(Pose.STARTLE));
        }
        s.narrate(Component.translatable("reborn.heroesevolved.barn.stirs." + (Stirring.which(first) == 1 ? "sunborn" : "aurora"), first.getDisplayName()));
        s.say("...There. Did you feel that?", () -> { peter.pose(Pose.REACH); peter.face(first.position()); });
        s.say("Give it time. Mine always came when I'd stopped asking.", () -> peter.pose(Pose.TALK));
        return s;
    }

    // ------------------------------------------------------------------

    static void over() {
        ServerLevel world = lit == null ? null : NewWorld.world(net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer());
        doing = Doing.NOTHING;
        if (world != null) shine(world, null);
        OldPeter.lend(false);
    }
    /** The console: it is as if he had been. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        Barn.Spot barn = world == null ? null : FirstTown.barn(world);
        if (barn == null) return "This world has no barn.";
        if (!Reborn.at(server, Beat.BARN)) return "It isn't the first night: go to \"" + Beat.BARN.says + "\" first.";
        stop();
        went = -THERE_AND_BACK;
        if (world.isLoaded(barn.door())) lay(world, barn, null);
        Reborn.go(server, Beat.LOW);
        return "Peter has been: the barn is theirs, and they are laying low.";
    }
    /** The console put the story back before his shop opens: his morning is still to come. */
    static void again(MinecraftServer server) { RebornData.get(server).flag(DAWN, false); }
    /** Whatever plays of it stops, and nothing has happened. */
    static void stop() {
        StoryActorEntity peter = OldPeter.actor();
        if (playing() && peter != null) { Dialogue.Talk talk = Dialogue.with(peter); if (talk != null) { Tour.forget(talk); Dialogue.end(talk); } peter.discard(); }
        over();
    }

    /** The world is about to be saved for the last time: his lamp's light isn't part of it. */
    @SubscribeEvent public static void stopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) { if (lit != null) over(); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { doing = Doing.NOTHING; lit = null; went = -THERE_AND_BACK; }
}
