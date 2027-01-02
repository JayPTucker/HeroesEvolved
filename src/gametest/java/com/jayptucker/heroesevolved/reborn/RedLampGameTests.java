package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.dungeon.Tunnel;
import com.jayptucker.heroesevolved.dungeon.TunnelGameTests;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.item.Relics;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTestSupport;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static com.jayptucker.heroesevolved.dungeon.TunnelGeometry.*;


/** Hugh and his lamp ({@link RedLamp}): what the story asks of the tunnel, and who has the lamp at the end of it. What is in the tunnel is {@link TunnelGameTests}'s. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RedLampGameTests {
    private RedLampGameTests() {}

    /** Everything they say, at every point of it; nothing of it too long for the box, or about what is to come. */
    @GameTest(template = "rewind_empty", batch = "reborn.lamp.words", timeoutTicks = 100)
    public static void whatHughSays(GameTestHelper h) {
        try (BeamGameTests.Told s = new BeamGameTests.Told(h, true)) {
            s.data.beat = Beat.COUNTED;
            List<String> all = new ArrayList<>(RedLamp.LOST);
            for (RedLamp.Said l : RedLamp.HANDS) all.add(l.text());
            for (String flag : List.of("", RedLamp.TOLD, RedLamp.IN, RedLamp.HOME)) {
                if (!flag.isEmpty()) s.data.flag(flag, true);
                List<String> now = new ArrayList<>(DialogueTestSupport.lines(RedLamp.script(s.left, Role.HUGH)));
                List<Dialogue.Option> asks = new ArrayList<>();
                RedLamp.peters(s.server, s.left, asks, new HashSet<>(), then -> {});
                h.assertTrue(asks.size() == 1, "Peter has one thing to say about him: " + asks.size() + " at " + flag);
                Dialogue.Script counter = new Dialogue.Script();
                counter.ask("What else?", null, asks.toArray(Dialogue.Option[]::new));
                now.addAll(DialogueTestSupport.lines(counter));
                h.assertTrue(now.size() > 9, "They have something to say at " + flag + ": " + now);
                all.addAll(now);
            }
            all.addAll(DialogueTestSupport.lines(RedLamp.script(s.left, Role.NELL)));
            all.forEach(l -> ChapterTwoGameTests.said(h, l));
            h.assertTrue(new HashSet<>(RedLamp.LOST).size() == NELL, "Something from each of the six");
            for (String key : List.of("given", "passenger", "busy")) h.assertTrue(Language.getInstance().has("reborn.heroesevolved.red_lamp." + key), "It is written down: " + key);
            h.assertTrue(Language.getInstance().has("item.heroesevolved.tunnel_map") && Language.getInstance().has("dungeon.heroesevolved.tunnel.beaten.lamp"), "and the map, and the lamp on the line");
            for (int i = 1; i < RedLamp.HANDS.size(); i++) h.assertTrue(RedLamp.HANDS.get(i).at() - RedLamp.HANDS.get(i - 1).at() >= RedLamp.HANDS.get(i - 1).text().length() / 1.5 + 25, "Each is read before the next: " + i);
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    /** All of it: he is by the bell and says where; he is at the mouth, and nobody gets in without Redshift; the train is in, and it is Redshift's; and they all live in the town. */
    @GameTest(template = "rewind_empty", batch = "reborn.lamp.played", timeoutTicks = 24000)
    public static void theLampIsWhoeversHasRedshift(GameTestHelper h) {
        BeamGameTests.Told s = new BeamGameTests.Told(h, true);
        Run[] run = {null};
        s.after = () -> { RedLamp.forget(s.server); Relics.reset(s.server, Relics.Relic.RED_SIGNAL_LAMP); TunnelGameTests.clean(h); };
        try {
            s.right_ = NewPowers.REDSHIFT;
            Relics.reset(s.server, Relics.Relic.RED_SIGNAL_LAMP);
            RedLamp.forget(s.server);
            BlockPos bell = FirstTown.bell(s.world), far = bell.offset(-400, 0, 500).atY(170);
            s.hold(bell, 4);
            for (int x = -2; x <= 11; x++) for (int z = -2; z <= 2; z++) s.hold(far.offset(x * 16, 0, z * 16), 0);
            for (ServerPlayer p : s.both()) { s.into(p, bell.above(2)); p.setInvulnerable(true); }
            s.server.overworld().setDayTime(30 * Days.DAY + 3_000);
            s.data.beat = Beat.COUNTED;
            run[0] = Dungeons.build(s.world, Dungeons.byName(Tunnel.NAME), far);
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        Vec3 bell = Vec3.atBottomCenterOf(FirstTown.bell(s.world).above(2)), step = run[0].world(DOORSTEP.x - 4, DOORSTEP.y, DOORSTEP.z);
        s.play(h, List.of(
                () -> { s.keep(bell); return RedLamp.actor(Role.HUGH) != null; },
                () -> {
                    StoryActorEntity him = RedLamp.actor(Role.HUGH);
                    h.assertTrue(!RedLamp.stands(s.server) && RedLamp.actor(Role.NELL) == null && RedLamp.others().isEmpty(), "He is by himself, and the tunnel isn't there to be found yet");
                    RedLamp.interact(new PlayerInteractEvent.EntityInteract(s.left, InteractionHand.MAIN_HAND, him));
                    h.assertTrue(Dialogue.of(s.left) != null, "He has something to say");
                    return true;
                },
                () -> Dialogue.of(s.left) == null,
                () -> {
                    h.assertTrue(RedLamp.stands(s.server) && RedLamp.wanted(s.server) && s.left.getInventory().countItem(Items.FILLED_MAP) == 1, "It is there from then on, and marked on a map");
                    return RedLamp.actor(Role.HUGH) == null;
                },
                () -> { for (ServerPlayer p : s.both()) p.moveTo(step.x, step.y, step.z); return RedLamp.actor(Role.HUGH) != null; },
                () -> {
                    StoryActorEntity him = RedLamp.actor(Role.HUGH);
                    h.assertTrue(him.pose() == Pose.WAITS && him.position().distanceTo(step) < 6, "He is at the mouth of it, waiting: " + him.pose() + ", " + him.position().distanceTo(step));
                    h.assertTrue(RedLamp.bars(run[0], s.left) == null, "Anybody may stand out here with him");
                    s.left.setPos(run[0].world(MOUTH + 6., FEET, MZ));
                    h.assertTrue(RedLamp.bars(run[0], s.left) != null && s.left.getX() < run[0].world(MOUTH, 0, 0).getX(), "Nobody goes in without Redshift");
                    s.right.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(NewPowers.REDSHIFT));
                    s.left.setPos(run[0].world(MOUTH + 6., FEET, MZ));
                    h.assertTrue(RedLamp.bars(run[0], s.left) == null, "and with it they do");
                    for (ServerPlayer p : s.both()) p.moveTo(step.x, step.y, step.z);
                    Tunnel.beaten(run[0], s.both());
                    h.assertTrue(RedLamp.in(s.server) && !RedLamp.home(s.server) && RedLamp.actor(Role.NELL) != null && RedLamp.others().size() == NELL, "They are all out: " + RedLamp.others().size());
                    h.assertTrue(Relics.available(s.server, Relics.Relic.RED_SIGNAL_LAMP), "He has the lamp still, and it is nowhere else");
                    for (ServerPlayer p : s.both()) h.assertTrue(s.data.did(Deed.LAMP, p.getUUID()), "It counts");
                    return true;
                },
                () -> RedLamp.home(s.server),
                () -> {
                    h.assertTrue(s.right.getInventory().countItem(ModItems.RED_SIGNAL_LAMP.get()) == 1 && s.left.getInventory().countItem(ModItems.RED_SIGNAL_LAMP.get()) == 0, "It is Redshift's");
                    h.assertTrue(RedLamp.bars(run[0], s.left) == null && !RedLamp.theirs(s.server), "and the tunnel is anybody's");
                    return true;
                },
                s.wait(RedLamp.DONE - RedLamp.GIVES + 20),
                () -> { for (ServerPlayer p : s.both()) p.moveTo(bell.x, bell.y, bell.z); return RedLamp.actor(Role.HUGH) != null && RedLamp.actor(Role.HUGH).position().distanceTo(bell) < 20 && RedLamp.others().size() == NELL; },
                () -> {
                    StoryActorEntity her = RedLamp.actor(Role.NELL), him = RedLamp.actor(Role.HUGH);
                    h.assertTrue(her != null && her.position().distanceTo(him.position()) < 4, "She is beside him: " + (her == null ? "nobody" : her.position().distanceTo(him.position())));
                    RedLamp.interact(new PlayerInteractEvent.EntityInteract(s.right, InteractionHand.MAIN_HAND, her));
                    h.assertTrue(Dialogue.of(s.right) != null, "She has something to say too");
                    return true;
                },
                () -> Dialogue.of(s.right) == null));
    }
}
