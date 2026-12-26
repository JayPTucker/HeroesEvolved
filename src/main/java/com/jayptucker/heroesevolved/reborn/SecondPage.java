package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.reborn.KiteGeometry.Who;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.travel.Wanderer;
import com.jayptucker.heroesevolved.turning.Masts;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.turning.TurningData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/**
 * What was on the back of Guynorman's drawing (docs/volume-two-chapter-two.md, "What the masts do"): Peter reads it out, sends them to the Bureau's
 * masts, and is on the radio with Claire as each of them turns. The masts themselves are {@link Masts}; the third is {@link ThirdMast}'s.
 */
public final class SecondPage {
    private SecondPage() {}

    // ------------------------------------------------------------------
    // At his counter
    // ------------------------------------------------------------------

    /** He has it on the counter, and has been waiting for somebody to show it to. */
    static void says(Dialogue.Script s, ServerPlayer p, StoryActorEntity him, Consumer<Dialogue.Script> back) {
        s.say("There you are. Come and look at this. It's the back of his drawing.", () -> him.pose(Pose.TALK));
        s.ask("I thought it was a shopping list. It is a shopping list. Eggs, candles, three masts.", () -> him.pose(Pose.IDLE), Dialogue.option("Three masts?", then -> {
            then.say("The Bureau's. Up on the hills. They've had their ears on the sun for years. He says anything that listens can shout, if you turn it round.", () -> him.pose(Pose.TALK));
            then.say("One's no good to anybody. Two's no good. He's underlined three, look. He's gone through the paper.");
            then.ask("And then the two on the front of it have got something to push with. So it's masts first. It's always eggs, and candles, and masts first.", () -> him.pose(Pose.IDLE),
                    Dialogue.option("How do you turn one round?", last -> {
                        last.say("Electricity, first. There's a socket at the bottom. Plug something in, or there's a crank on it, and I'm sorry about the crank.");
                        last.say("Then stand by it, all of you, and use whatever it is you've got. It'll take anything. You'll know when it's had enough. So will everybody for ten miles.");
                        last.say("The Bureau won't like it. They'll send somebody. Claire's going up on the roof with the radio. I did say be careful. She said \"of what?\", and then she looked at her hand.");
                        last.then(() -> begin(p.server));
                        next(last, p, true);
                        back.accept(last);
                    }));
        }));
    }
    /** They know what they are for: the masts can be turned. */
    static void begin(MinecraftServer server) {
        TurningData data = TurningData.get(server);
        data.plan = true;
        data.setDirty();
        Reborn.go(server, Beat.MASTS);
    }

    /** Where the next one is, and a cross on a map for whoever asks. */
    static void next(Dialogue.Script s, ServerPlayer p, boolean first) {
        ServerLevel world = NewWorld.world(p.server);
        BlockPos foot = world == null ? null : mast(world);
        if (foot == null) { s.say("I can't find another one on any map I've got. Walk a good way out, and ask me again when you're back."); return; }
        int done = TurningData.get(p.server).masts.size();
        long far = Math.round(Math.sqrt(foot.distSqr(p.blockPosition())) / 10) * 10;
        s.say((first && done == 0 ? "The nearest one's " : done >= Masts.NEEDED - 1 ? "One more. It's " : "The next one's ") + Wanderer.compassFrom(p.blockPosition(), foot) + " of here, about " + far + " blocks. I've put a cross on this for you.",
                () -> { ItemStack map = Neighbour.map(world, foot, "item.heroesevolved.mast_map"); if (!p.getInventory().add(map)) p.drop(map, false); });
    }

    // ------------------------------------------------------------------
    // Which mast
    // ------------------------------------------------------------------

    private static @Nullable BlockPos found;
    /** How many were turned when {@link #found} was looked for: the looking is slow. */
    private static int foundAt = -1;

    /** The foot of the mast that is next: the nearest to the town, or to the one before it, that is still listening. After the last, the last. */
    static @Nullable BlockPos mast(ServerLevel world) {
        List<BlockPos> masts = TurningData.get(world.getServer()).masts;
        if (masts.size() >= Masts.NEEDED) return masts.get(Masts.NEEDED - 1);
        if (foundAt == masts.size()) return found;
        BlockPos from = masts.isEmpty() ? com.jayptucker.heroesevolved.town.FirstTown.bell(world) : masts.getLast();
        OutpostStructure.Site site = from == null ? null : Masts.nearest(world, from);
        found = site == null ? null : Masts.foot(site);
        foundAt = masts.size();
        return found;
    }
    /** For another world, or the same one put back. */
    static void forget() { found = null; foundAt = -1; }

    // ------------------------------------------------------------------
    // On the radio
    // ------------------------------------------------------------------

    /** The {@code n}th of them has gone up, and it is seen from the roof of the shop. */
    public static void turned(Collection<ServerPlayer> all, int n) {
        for (ServerPlayer p : all) if (Radios.has(p)) { Radios.crackle(p); break; }
        if (n == 1) {
            radio(all, Who.CLAIRE, "Oh my God. Okay. I can see it. It's green, it goes all the way up. ...It's really pretty. Is it supposed to be pretty?");
            radio(all, Who.PETER, "That's one. It's pushing. The needle's come right off the peg. Two more.");
        } else if (n == 2) {
            radio(all, Who.CLAIRE, "That's two! There's people out in the road looking. There's a man in his slippers.");
            radio(all, Who.PETER, "One more. And then come home, and we'll have a think about the two of you on the front.");
        }
    }
    private static void radio(Collection<ServerPlayer> all, Who who, String line) {
        Component name = who == Who.PETER ? Radios.peter() : Radios.claire();
        for (ServerPlayer p : all) if (Radios.has(p)) Speech.aside(p, name, line);
    }
}
