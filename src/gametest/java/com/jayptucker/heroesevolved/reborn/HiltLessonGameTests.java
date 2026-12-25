package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTestSupport;
import com.jayptucker.heroesevolved.worldwalking.Hilt;
import com.jayptucker.heroesevolved.worldwalking.ShopDoor;
import com.jayptucker.heroesevolved.worldwalking.WalkerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What Peter and a Worldwalker work out between them about Hiro's hilt: what is said, and what they know and hold afterwards. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class HiltLessonGameTests {
    /** The most that fits the dialogue box, as in {@link RebornSceneGameTests}. */
    private static final int LONGEST = 330;

    @GameTest(template = "rewind_empty", batch = "reborn.scenes.hilt", timeoutTicks = 60)
    public static void heFindsOutWhatTheHiltOpens(GameTestHelper h) {
        NewHero hero = new NewHero(h, NewPowers.WORLDWALKING, 1, true);
        BlockPos door = h.absolutePos(new BlockPos(5, 2, 10));
        OldPeter.Front shop = new OldPeter.Front(h.getLevel(), door, Direction.SOUTH, new BoundingBox(door.getX() - 5, door.getY() - 1, door.getZ() - 9, door.getX() + 5, door.getY() + 4, door.getZ()));
        StoryActorEntity him = StoryActorEntity.spawn(h.getLevel(), Role.PETER_OLD, hero.at(5, 2, 5), 0, "hilt_test");
        hero.check(() -> {
            // With the hilt in their bag, and without it: every line fits, is written, and says nothing he couldn't know.
            List<String> without = DialogueTestSupport.lines(HiltLesson.script(hero.p, him, shop));
            Hilt.hand(hero.p);
            List<String> with = DialogueTestSupport.lines(HiltLesson.script(hero.p, him, shop));
            hero.ok(without.stream().anyMatch(l -> l.startsWith("Is this yours?")) && with.stream().noneMatch(l -> l.startsWith("Is this yours?")), "He has it only if they haven't");
            hero.ok(with.contains("And you've been walking about with a handle in your bag."), "and says where it was if they have");
            List<String> all = new ArrayList<>(without);
            all.addAll(with);
            for (String l : all) {
                String low = l.toLowerCase(Locale.ROOT);
                hero.ok(!l.isBlank() && !l.contains("heroesevolved.") && l.length() <= LONGEST, "(" + l.length() + "): " + l);
                for (String no : List.of("flare", "endborn", "suresh", "noonday", "catalyst", "sword is whole")) hero.ok(!low.contains(no), "Not here: " + l);
            }
            // Held for real: "not now" leaves them as they were, and showing him teaches them, and leaves the hilt with them.
            hero.p.getInventory().clearContent();
            hero.ok(!ShopDoor.knows(hero.p) && !Hilt.has(hero.p), "They don't know yet");
            Runnable open = () -> Dialogue.group(hero.p, List.of(), him, him.speakerName(), him.voice(), HiltLesson.script(hero.p, him, shop), () -> {});
            var said = Dialogue.explore(hero.p, open, talk -> {});
            hero.ok(said.contains("[Cut the air open]") && said.contains("Not now."), "Asked: " + said);
            hero.ok(ShopDoor.knows(hero.p) && Hilt.has(hero.p), "They know what it opens, and have it");
            hero.ok(!HiltLesson.lost(hero.p), "Nothing is lost");
            hero.p.getInventory().clearContent();
            hero.ok(HiltLesson.lost(hero.p), "until it is");
            Dialogue.Script s = new Dialogue.Script();
            HiltLesson.found(s, hero.p);
            DialogueTestSupport.play(s);
            hero.ok(Hilt.has(hero.p) && !HiltLesson.lost(hero.p), "and he has it again");
        });
        hero.finish(4, () -> {
            WalkerData.get(hero.p.getServer()).forget(hero.p.getUUID());
            Hilt.broke(hero.p.getServer());
            him.discard();
        });
    }
}
