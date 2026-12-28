package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.endportal.PortalPact;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.TimeCrack;
import com.mojang.authlib.properties.Property;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.clean;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.fight;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.heard;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.nativeDragon;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.player;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.toSylar;

/**
 * How it would have ended (endgame/Undone; docs/the-living-seal.md, "The ending that is undone"), what the End's fight needs for
 * it (endgame/TimeNeeded), and somebody to play the part of whoever can stop time if they drop out (endgame/Understudy).
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class UndoneGameTests {
    private static void tidy(GameTestHelper h) {
        clean(h);
        if (Understudy.now() != null) Understudy.now().exit();
        PortalPact.get(h.getLevel().getServer()).time(true);
    }
    private static void spaceTime(ServerPlayer p) {
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
    }
    private static ServerPlayer friend(GameTestHelper h, EndBattle.Encounter e, double x, double z) {
        ServerPlayer q = player(h, 16);
        q.setPos(x, 66, z);
        e.join(q);
        return q;
    }
    private static void hit(EndBattle.Encounter e, ServerPlayer by, float amount) {
        e.sylar.invulnerableTime = 0;
        EndBattle.sylarHit(e.sylar, e.sylar.damageSources().playerAttack(by), amount);
    }
    /** What the one who dropped out of it is to the fight: gone from the world, their connection closed. */
    private static void drops(ServerPlayer p) {
        p.disconnect();
        p.discard();
    }
    private static List<Packet<?>> sentTo(ServerPlayer p) {
        List<Packet<?>> sent = new ArrayList<>();
        p.connection = new ServerGamePacketListenerImpl(p.getServer(), p.connection.getConnection(), p, CommonListenerCookie.createInitial(p.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) { sent.add(packet); }
        };
        return sent;
    }
    private static LastCutPayload film(List<Packet<?>> sent) {
        return sent.stream().filter(s -> s instanceof ClientboundCustomPayloadPacket c && c.payload() instanceof LastCutPayload)
                .map(s -> (LastCutPayload) ((ClientboundCustomPayloadPacket) s).payload()).reduce((a, b) -> b).orElse(null);
    }
    private static String line(String key) { return Component.translatable("endgame.heroesevolved.undone." + key).getString(); }
    private static int u(EndBattle.Encounter e) { return e.stageAge + e.before() + UndoneGeometry.LEAD; }

    /** At a hundredth of his health he doesn't die: it begins, with everyone in it, and none of it is done to them. */
    @GameTest(template = "rewind_empty", batch = "endgame_undone1", timeoutTicks = 800)
    public static void atOnePercentOfHisHealthItBegins(GameTestHelper h) {
        tidy(h);
        try {
            var owner = player(h, 16);
            spaceTime(owner);
            owner.getInventory().setItem(20, new ItemStack(ModItems.HIRO_SWORD.get()));
            var e = fight(h, owner);
            var q = friend(h, e, 15.5, 3.5);
            var r = friend(h, e, 9.5, -3.5);
            var sent = sentTo(q);
            toSylar(e);
            e.holdOff(10_000);
            e.transition = 0;
            e.phase = 3;
            float most = e.sylar.getMaxHealth();
            e.sylar.setHealth(most * .03F);
            hit(e, q, most * .001F);
            h.assertTrue(e.stage == EndBattle.SYLAR && e.cut == null, "Over a hundredth of it left, he fights on: " + e.sylar.getHealth() / most);
            e.sylar.setHealth(most * .0105F);
            hit(e, q, 20);
            h.assertTrue(e.stage == EndBattle.VICTORY && e.cut != null && e.sylar.isAlive() && e.sylar.getHealth() > 0, "At a hundredth of it he isn't dead: it begins");
            h.assertTrue(e.cut.undone != null && e.cut.lead() == UndoneGeometry.LEAD && e.stageAge == -e.before() - UndoneGeometry.LEAD, "with how it would have ended");
            var scene = e.cut.undone.scene;
            h.assertTrue(!scene.down() && scene.witness().who() == owner.getId() && scene.parts().size() == 3, "Everyone is in it, the one with Space-Time first: " + scene);
            var film = film(sent);
            h.assertTrue(film != null && film.undone().equals(scene) && film.lead() == UndoneGeometry.LEAD && film.start() == e.level.getGameTime() + UndoneGeometry.LEAD, "Every game has the same of it");
            Vec3 him = e.cut.ground;
            double far = scene.witness().rest().subtract(him).horizontalDistance();
            h.assertTrue(far >= 13, "The one with Space-Time is thrown a long way: " + far);
            Set<Vec3> spots = new HashSet<>();
            for (var part : scene.parts()) {
                h.assertTrue(part.who() == owner.getId() || part.rest().subtract(him).horizontalDistance() < far - 2, "further than anybody else");
                h.assertTrue(LastCut.rests(e.level, part.rest()) && LastCut.top(e.level, part.mark(), part.mark().y + 1, part.mark().y - 1) != null, "Everyone comes down on ground");
                spots.add(part.spot());
                for (var other : scene.parts()) if (other != part) h.assertTrue(other.mark().distanceTo(part.mark()) > 1.2, "and nobody hangs in anybody else");
            }
            h.assertTrue(spots.size() == 3, "They come at him from three sides");
            Vec3 stood = q.position();
            float health = q.getHealth();
            String shout = line("sylar"), no = line("no"), finish = line("finish");
            boolean shouted = false, said = false, called = false;
            // (Each is read and put away as it is heard: no server tick passes in here to do it.)
            while (u(e) < UndoneGeometry.LEAD) {
                e.tick();
                Dialogue.Talk talk = Dialogue.of(q);
                String now = talk == null ? "" : talk.line();
                if (!shouted && now.contains(shout)) { shouted = true; h.assertTrue(u(e) >= UndoneGeometry.SHOUT && talk.speaker == e.sylar, "He shouts it"); Dialogue.end(talk); }
                if (!said && now.equals(no)) { said = true; h.assertTrue(u(e) > UndoneGeometry.STOP && u(e) < UndoneGeometry.REWIND && talk.speaker == owner, "They say it with time stopped, at " + u(e)); Dialogue.end(talk); }
                if (!called && now.contains(finish)) { called = true; h.assertTrue(u(e) > UndoneGeometry.STABS && talk.speaker == owner, "They shout it once he is run through, at " + u(e)); }
                h.assertTrue(q.position().distanceTo(stood) < .01 && q.getHealth() == health && q.isAlive() && r.isAlive() && owner.isAlive(), "None of it is done to anybody, at " + u(e));
                h.assertTrue(!TimeCrack.cracked(owner.getServer()) && !BladeWounds.on(owner), "and the sword is whole through all of it");
            }
            h.assertTrue(shouted && said && called, "Every line is said: " + shouted + ", " + said + ", " + called);
            while (e.stageAge + e.before() <= LastCutGeometry.BLAST) e.tick();
            h.assertTrue(BladeWounds.on(owner) && TimeCrack.cracked(owner.getServer()) && owner.getInventory().countItem(ModItems.HIRO_SWORD_SHARDS.get()) == 1, "Then the last cut, as ever");
        } finally { tidy(h); }
        h.succeed();
    }

    /** The one with Space-Time crashed in the middle of the fight: somebody with their name, skin and clothes plays their part, to the hole. */
    @GameTest(template = "rewind_empty", batch = "endgame_undone2", timeoutTicks = 1200)
    public static void ifTheyDroppedOutOfTheFightSomebodyPlaysTheirPart(GameTestHelper h) {
        tidy(h);
        try {
            var server = h.getLevel().getServer();
            var owner = player(h, 16);
            spaceTime(owner);
            owner.getGameProfile().getProperties().put("textures", new Property("textures", "a skin", "a signature"));
            owner.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
            owner.getInventory().setItem(20, new ItemStack(ModItems.HIRO_SWORD.get()));
            var e = fight(h, owner);
            var q = friend(h, e, 15.5, 3.5);
            toSylar(e);
            e.holdOff(10_000);
            for (int i = 0; i < 25; i++) e.tick();
            h.assertTrue(e.data.look != null && e.data.look.profile().getId().equals(owner.getUUID()), "How they look is kept as they fight");
            var kept = EndData.load(e.data.save(new net.minecraft.nbt.CompoundTag(), server.registryAccess()), server.registryAccess()).look;
            h.assertTrue(kept.profile().getName().equals(owner.getGameProfile().getName()) && kept.worn().get(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET)
                    && kept.profile().getProperties().get("textures").iterator().next().value().equals("a skin"), "and written down with the world");
            drops(owner);
            var sent = sentTo(q);
            e.transition = 0;
            e.phase = 3;
            e.sylar.setHealth(1);
            hit(e, q, 20);
            Understudy u = Understudy.now();
            h.assertTrue(u != null && e.cut != null && e.cut.stabber() == u && e.cut.blink && e.cut.undone != null, "Somebody plays them, and it begins as it does with them there");
            h.assertTrue(!u.getUUID().equals(owner.getUUID()) && u.who.equals(owner.getUUID()) && u.getGameProfile().getName().equals(owner.getGameProfile().getName())
                    && u.getGameProfile().getProperties().get("textures").iterator().next().value().equals("a skin") && u.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET), "their name, their skin, what they wore");
            h.assertTrue(u.getMainHandItem().is(ModItems.HIRO_SWORD.get()) && LastCut.order().contains(u.getUUID()) && e.cut.undone.scene.witness().who() == u.getId() && film(sent).stabber() == u.getId(), "with Hiro's sword, in every game's film");
            h.assertTrue(!e.party.containsKey(u.getUUID()) && !EndBattle.eligible(u) && server.getPlayerList().getPlayer(u.getUUID()) == null, "They are no fighter, and nobody playing");
            h.assertTrue(EndBattle.status(server).contains("somebody plays SealTester") && EndBattle.status(server).contains("How it would have ended"), "The console says so: " + EndBattle.status(server));
            // (Single player never encodes a packet: a real client must be told of them whole, before it can be shown them.)
            var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), server.registryAccess());
            net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.STREAM_CODEC.encode(buffer, u.introduction());
            var told = net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.STREAM_CODEC.decode(buffer);
            h.assertTrue(buffer.readableBytes() == 0 && told.newEntries().getFirst().profileId().equals(u.getUUID())
                    && told.newEntries().getFirst().profile().getProperties().get("textures").iterator().next().signature().equals("a signature") && !told.newEntries().getFirst().listed(), "Every game is told who they are, and nobody new is in the list of who is playing");
            while (e.stageAge + e.before() <= LastCutGeometry.BLAST) e.tick();
            h.assertTrue(TimeCrack.cracked(server) && !u.getMainHandItem().is(ModItems.HIRO_SWORD.get()) && BladeWounds.on(u), "It bursts in their hands");
            h.assertTrue(!u.getUUID().equals(com.jayptucker.heroesevolved.newworld.NewWorldData.get(server).bearer()), "but whoever has the shards, it is never somebody who was never there");
            while (!BlackHole.open(server)) e.tick();
            h.assertTrue(Understudy.now() == u && LastCut.watching(u), "They are there until the hole has them");
            BlackHole.take(u, "swept in", false);
            h.assertTrue(!LastCut.watching(u) && !BlackHole.held(u), "It takes them, and nobody waits in it for them");
            Understudy.over(new net.neoforged.neoforge.event.tick.ServerTickEvent.Post(() -> true, server));
            h.assertTrue(Understudy.now() == null && u.isRemoved(), "and then there never was anybody there");
        } finally { tidy(h); }
        h.succeed();
    }

    /** The one with Space-Time crashes in the middle of the film: it goes on, from where they were. */
    @GameTest(template = "rewind_empty", batch = "endgame_undone3", timeoutTicks = 1200)
    public static void ifTheyDropOutOfTheFilmItGoesOn(GameTestHelper h) {
        for (int at : new int[]{UndoneGeometry.GLOW, UndoneGeometry.LEAD + LastCutGeometry.STOPPED + 6}) {
            tidy(h);
            try {
                var server = h.getLevel().getServer();
                var owner = player(h, 16);
                spaceTime(owner);
                owner.getInventory().setItem(20, new ItemStack(ModItems.HIRO_SWORD.get()));
                var e = fight(h, owner);
                var q = friend(h, e, 15.5, 3.5);
                var sent = sentTo(q);
                toSylar(e);
                e.transition = 0;
                e.phase = 3;
                e.sylar.setHealth(1);
                hit(e, q, 20);
                var parts = e.cut.undone.scene.parts();
                while (u(e) < at) e.tick();
                boolean burst = BladeWounds.on(owner);
                sent.clear();
                NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(owner));
                drops(owner);
                Understudy s = Understudy.now();
                h.assertTrue(s != null && e.cut.stabber() == s && !LastCut.watching(owner) && LastCut.watching(s) && LastCut.watching(q), "Somebody goes on in their place, at " + at);
                var witness = e.cut.undone.scene.witness();
                h.assertTrue(witness.who() == s.getId() && witness.rest().equals(parts.getFirst().rest()) && film(sent) != null && film(sent).undone().witness().who() == s.getId() && film(sent).holder() == s.getId(), "in every game");
                h.assertTrue(burst == BladeWounds.on(s) && burst != s.getMainHandItem().is(ModItems.HIRO_SWORD.get()), "as far into it as they were");
                for (int i = 0; i < 4000 && !BlackHole.open(server); i++) e.tick();
                h.assertTrue(BlackHole.open(server) && e.words == EndGeometry.WORD_AT.length && TimeCrack.cracked(server), "and his death goes on to its end");
                // Nobody left to see it: nobody plays anything.
            } finally { tidy(h); }
        }
        // Alone in it, there is nobody to go on for.
        try {
            var owner = player(h, 16);
            spaceTime(owner);
            var e = fight(h, owner);
            toSylar(e);
            e.transition = 0;
            e.phase = 3;
            e.sylar.setHealth(1);
            hit(e, owner, 20);
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(owner));
            h.assertTrue(Understudy.now() == null && LastCut.scene().isEmpty(), "Alone in it, nobody plays them to nobody");
        } finally { tidy(h); }
        h.succeed();
    }

    /** Neither the Dragon nor Sylar fights a party without Space-Time, unless an admin lets it. */
    /** Flat ground is told from a ledge: they come down where everyone they have been can stand, kneel and scratch their marks. */
    @GameTest(template = "rewind_empty", batch = "endgame_undone3")
    public static void flatGroundIsToldFromALedge(GameTestHelper h) {
        var level = h.getLevel();
        var mid = h.absolutePos(new BlockPos(0, 40, 0));
        for (BlockPos at : BlockPos.betweenClosed(mid.offset(-4, 0, -4), mid.offset(4, 0, 4))) level.setBlockAndUpdate(at, Blocks.END_STONE.defaultBlockState());
        Vec3 on = Vec3.atBottomCenterOf(mid.above());
        double flat = Undone.steps(level, on);
        for (BlockPos at : BlockPos.betweenClosed(mid.offset(2, 1, -4), mid.offset(4, 1, 4))) level.setBlockAndUpdate(at, Blocks.END_STONE.defaultBlockState());
        double ledge = Undone.steps(level, on);
        for (BlockPos at : BlockPos.betweenClosed(mid.offset(-4, 0, -4), mid.offset(4, 1, 4))) level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        h.assertTrue(flat == 0 && Math.abs(ledge - .4) < .001, "Ten of the twenty-five places are on the ledge: " + flat + ", " + ledge);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_undone4", timeoutTicks = 400)
    public static void theFightBeginsOnlyWithSpaceTimeThere(GameTestHelper h) {
        tidy(h);
        ServerPlayer p = null, owner = null;
        var server = h.getLevel().getServer();
        var end = server.getLevel(net.minecraft.world.level.Level.END);
        try {
            p = player(h, 16);
            end.addNewPlayer(p);
            var dragon = nativeDragon(h);
            for (int i = 0; i < 25; i++) EndBattle.tick(server);
            h.assertTrue(EndBattle.current() == null && !TimeNeeded.enough(end) && EndBattle.waits(dragon), "It doesn't begin");
            String need = Component.translatable("endgame.heroesevolved.time_needed").getString();
            h.assertTrue(heard(p, need) == 1, "They are told why, once: " + heard(p, need));
            h.assertTrue(dragon.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.HOLDING_PATTERN, "and it circles");
            float health = dragon.getHealth(), hers = p.getHealth();
            dragon.hurt(dragon.damageSources().playerAttack(p), 30);
            h.assertTrue(dragon.getHealth() == health && EndBattle.current() == null, "Nothing hurts it, and no blow begins it");
            h.assertTrue(EndBattle.status(server).contains("Without Space-Time"), "The console says what it waits for: " + EndBattle.status(server));
            // A saved second try at Sylar, too.
            var data = EndData.get(server);
            data.checkpoint = EndBattle.SYLAR;
            for (int i = 0; i < 25; i++) EndBattle.tick(server);
            h.assertTrue(EndBattle.current() == null && p.getHealth() == hers, "Nor does he come back for a second try");
            data.checkpoint = 0;
            // An admin's switch.
            PortalPact.get(server).time(false);
            h.assertTrue(TimeNeeded.enough(end), "An admin can let them do without");
            PortalPact.get(server).time(true);
            h.assertTrue(!TimeNeeded.enough(end), "and not");
            owner = player(h, 16);
            spaceTime(owner);
            end.addNewPlayer(owner);
            for (int i = 0; i < 25 && EndBattle.current() == null; i++) EndBattle.begin(dragon, List.of(p, owner));
            h.assertTrue(TimeNeeded.enough(end) && !EndBattle.waits(dragon) && EndBattle.current() != null, "With somebody who can bend time it begins");
        } finally {
            for (ServerPlayer x : new ServerPlayer[]{p, owner}) if (x != null) end.removePlayerImmediately(x, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            tidy(h);
        }
        h.succeed();
    }

    /** What the server and the film go by: nobody jumps, it goes back the way it came, and every line can be read. */
    @GameTest(template = "rewind_empty", batch = "endgame_undone5", timeoutTicks = 40)
    public static void nobodyJumpsAndEveryLineCanBeRead(GameTestHelper h) {
        var lang = Language.getInstance();
        for (String key : new String[]{"sylar", "no", "only", "shit", "finish", "butterfly", "sorry"}) h.assertTrue(lang.has("endgame.heroesevolved.undone." + key), "English for " + key);
        // (The user's own words.)
        h.assertTrue(line("sylar").equals("NO! I will do EXACTLY what Ted Sprague did to that city 103 years ago!") && line("finish").equals("FINISH IT!")
                && line("only").equals("Only one.. out of 2,473 timelines...") && line("shit").equals("Shit."), "What they say: " + line("sylar") + " " + line("only") + " " + line("shit") + " " + line("finish"));
        int shout = Speech.ticks(line("sylar")), no = Speech.ticks(line("no")), finish = Speech.ticks(line("finish"));
        h.assertTrue(UndoneGeometry.SHOUT + shout <= UndoneGeometry.BLAST, "He gets it out before he goes off: " + shout);
        h.assertTrue(UndoneGeometry.SAYS + no <= TriesGeometry.ONLY && UndoneGeometry.CALLS + finish <= UndoneGeometry.LEAD + LastCutGeometry.BLAST, "And they have time for theirs: " + no + ", " + finish);
        // (The second of these goes on in the first's box, once that has been read; and it is over by the time they go.)
        int only = DialogueTiming.ticks(line("only")), shit = DialogueTiming.ticks(line("shit"));
        h.assertTrue(TriesGeometry.ONLY + only + 30 <= TriesGeometry.SWEARS && TriesGeometry.SWEARS + shit + 30 <= UndoneGeometry.LEAVES, "And for how many it has been: " + only + ", " + shit);
        h.assertTrue(UndoneGeometry.WAVE + UndoneGeometry.WAVES * UndoneGeometry.EVERY <= UndoneGeometry.BLAST, "Every wave of it before he does");
        // The parting, once the one they were is hurt and seen to: Peter asks, they answer, he laughs, and they go, each with its time.
        h.assertTrue(line("butterfly").equals("W- what did you do?! You can't step on a butterfly…") && line("sorry").equals("I.. I'm so sorry..."), "What they say: " + line("butterfly") + " " + line("sorry"));
        int butterfly = Speech.ticks(line("butterfly")), sorry = Speech.ticks(line("sorry"));
        h.assertTrue(PartingGeometry.STANDS < PartingGeometry.ASKS && PartingGeometry.ASKS + butterfly <= PartingGeometry.HEARS && PartingGeometry.HEARS < PartingGeometry.ANSWERS && PartingGeometry.ANSWERS + DialogueTiming.ticks(line("sorry")) <= PartingGeometry.LAUGHS
                && PartingGeometry.ANSWERS + sorry <= PartingGeometry.GOES && PartingGeometry.LAUGHS < PartingGeometry.GOES && PartingGeometry.NEVER < PartingGeometry.TICKS, "Asked, answered, laughed at, gone: " + butterfly + ", " + sorry);
        // (Their eyes come up to him with the rest of it, once the stammer has been got past.)
        h.assertTrue(DialogueTiming.shown(line("sorry"), PartingGeometry.SORRY - PartingGeometry.ANSWERS) <= "I.. I".length() && DialogueTiming.shown(line("sorry"), PartingGeometry.SORRY - PartingGeometry.ANSWERS + 1) > "I..".length(), "The stammer, and then the rest");
        h.assertTrue(PartingGeometry.there(PartingGeometry.GOES) == 1 && PartingGeometry.there(PartingGeometry.NEVER) == 0 && PartingGeometry.laughs(PartingGeometry.LAUGHS) == 0 && PartingGeometry.laughs(PartingGeometry.GOES) == 1, "All of them until they go, and he laughs at them as they do");
        // Whoever came back goes round him, not through him, and never jumps; wherever they struck him from.
        for (Vec3 out : new Vec3[]{new Vec3(0, 0, -1), new Vec3(-1, 0, 0), new Vec3(.6, 0, -.8)}) {
            Vec3 middle = new Vec3(4, 64, -2), f = new Vec3(0, 0, 1), side = new Vec3(1, 0, 0), then = null;
            for (float u = UndoneGeometry.STABS; u <= UndoneGeometry.LEAD + LastCutGeometry.TEND_AT + PartingGeometry.TICKS; u += .5F) {
                Vec3 at = PartingGeometry.stands(middle, out, f, side, u, u - UndoneGeometry.LEAD - LastCutGeometry.TEND_AT);
                h.assertTrue(at.subtract(middle).horizontalDistance() > 1.2, "Clear of him at " + u + ": " + at.subtract(middle));
                h.assertTrue(then == null || at.distanceTo(then) < .35, "They jump " + (then == null ? 0 : at.distanceTo(then)) + " at " + u);
                then = at;
            }
            h.assertTrue(then.subtract(middle).dot(side) > 2, "And they end on Peter's side of him: " + then.subtract(middle));
        }
        // The scene's time: on, still, back, on again, and never a jump.
        float was = UndoneGeometry.scene(0);
        for (float u = 0; u <= UndoneGeometry.LEAD; u += .5F) {
            float s = UndoneGeometry.scene(u);
            h.assertTrue(Math.abs(s - was) < 18, "Time never jumps, at " + u + ": " + was + " to " + s);
            if (u > UndoneGeometry.STOP && u < UndoneGeometry.REWIND) h.assertTrue(s == UndoneGeometry.STOP, "Stopped is stopped");
            if (u > UndoneGeometry.REWIND && u <= UndoneGeometry.RETURN) h.assertTrue(s <= was, "Back is back");
            was = s;
        }
        h.assertTrue(UndoneGeometry.scene(UndoneGeometry.RETURN) == UndoneGeometry.ANEW && UndoneGeometry.ANEW > UndoneGeometry.HELD && UndoneGeometry.ANEW < UndoneGeometry.THROW, "Back to when he had hold of them");
        Vec3 him = new Vec3(0, 64, 0);
        var parts = List.of(new UndoneGeometry.Part(7, new Vec3(0, 64, 1.75), new Vec3(3, 64, 4.4), new Vec3(3, 63, 40), new Vec3(3, 62, 53)),
                new UndoneGeometry.Part(8, new Vec3(1.75, 64, 0), new Vec3(5, 64, 3), new Vec3(11, 64, 6), new Vec3(12.5, 64, 7)));
        for (boolean down : new boolean[]{false, true}) {
            var scene = new UndoneGeometry.Scene(parts, down);
            for (var part : parts) {
                Vec3 before = null;
                for (float u = 0; u <= UndoneGeometry.LEAD; u += .5F) {
                    Vec3 at = UndoneGeometry.at(scene, part, him, u);
                    float s = UndoneGeometry.scene(u);
                    boolean back = u > UndoneGeometry.REWIND && u < UndoneGeometry.RETURN;
                    h.assertTrue(before == null || back || at.distanceTo(before) < 2.4, part.who() + " jumps " + (before == null ? 0 : at.distanceTo(before)) + " blocks at " + u);
                    if (s >= UndoneGeometry.HELD && s < UndoneGeometry.THROW && !UndoneGeometry.again(u)) h.assertTrue(at.y > part.mark().y + 1.1, "He has them off the ground at " + u + ": " + at.y);
                    before = at;
                }
                h.assertTrue(before.distanceTo(part.mark()) < .01, "Down where they were held, for the last cut: " + before);
                h.assertTrue(UndoneGeometry.lies(part) < UndoneGeometry.SHOUT + 10, "and thrown, they lie still by the time he shouts: " + UndoneGeometry.lies(part));
                h.assertTrue(UndoneGeometry.at(scene, part, him, UndoneGeometry.STOP).distanceTo(part.rest()) < .01, "where he threw them");
            }
            // The front burns everyone but the one who stops it.
            h.assertTrue(UndoneGeometry.burnt(scene, parts.get(1), him, UndoneGeometry.STOP) >= 1 && UndoneGeometry.burnt(scene, parts.get(1), him, UndoneGeometry.BLAST) == 0, "It has the others down to the bone: " + UndoneGeometry.burnt(scene, parts.get(1), him, UndoneGeometry.STOP));
            double far = UndoneGeometry.far(scene, him);
            // What they wear burns, but not until it has had the others, and it has all it will by the time they stop it.
            h.assertTrue(UndoneGeometry.seared(UndoneGeometry.BLAST) == 0 && UndoneGeometry.seared(UndoneGeometry.STOP) == 1 && UndoneGeometry.SEARED - UndoneGeometry.SEARS >= 30, "Their armour burns before they stop it, slowly enough to see");
            for (float u = UndoneGeometry.STOP; u <= UndoneGeometry.LEAVES; u++) h.assertTrue(UndoneGeometry.scene(u) < UndoneGeometry.STOP - 1 || UndoneGeometry.seared(UndoneGeometry.scene(u)) == 1, "and stays burnt until they go, at " + u);
            h.assertTrue(UndoneGeometry.seared(UndoneGeometry.scene(UndoneGeometry.RETURN)) == 0, "and whoever they were then never had it happen");
            h.assertTrue(UndoneGeometry.burnt(scene, parts.get(0), him, UndoneGeometry.STOP) == 0 && UndoneGeometry.front(UndoneGeometry.STOP, far) < far && UndoneGeometry.front(UndoneGeometry.STOP, far) > far - 6, "and stops just short of the one who stops it: " + UndoneGeometry.front(UndoneGeometry.STOP, far) + " of " + far);
        }
        // However many of them there are, nobody is held where somebody else is.
        for (int i = 0; i < 24; i++) for (int j = 0; j < i; j++)
            h.assertTrue(UndoneGeometry.mark(i, him, new Vec3(0, 0, 1), new Vec3(1, 0, 0)).distanceTo(UndoneGeometry.mark(j, him, new Vec3(0, 0, 1), new Vec3(1, 0, 0))) > 1.2, "Marks " + i + " and " + j);
        h.succeed();
    }

    /** Every other time they tried: as many as they say, no two the same one after the other, none of them in the fire or in each other, and then only one. */
    @GameTest(template = "rewind_empty", batch = "endgame_undone5", timeoutTicks = 40)
    public static void thereAreAsManyOfThemAsTheySay(GameTestHelper h) {
        h.assertTrue(line("only").contains(String.format(java.util.Locale.ROOT, "%,d", TriesGeometry.TIMELINES)), "The line and the marks agree: " + line("only"));
        int was = 0;
        for (float u = 0; u <= UndoneGeometry.LEAD; u += .5F) {
            int n = TriesGeometry.tried(u);
            h.assertTrue(n >= was && (u < TriesGeometry.FIRST ? n == 0 : n > 0), "A mark for each, and none of them ever gone: " + n + " after " + was + " at " + u);
            was = n;
        }
        h.assertTrue(TriesGeometry.tried(TriesGeometry.ALL) == TriesGeometry.TIMELINES && was == TriesGeometry.TIMELINES, "All of them by the time all of them are there: " + was);
        List<TriesGeometry.Try> all = TriesGeometry.ALL_OF_THEM, again = TriesGeometry.again();
        for (int i = 0; i < all.size(); i++) {
            var t = all.get(i);
            h.assertTrue(t.id() == i && t.in() >= TriesGeometry.FIRST && t.out() > t.in() && t.out() <= TriesGeometry.ALONE && t.like() >= 0 && t.like() < TriesGeometry.LOOKS_LIKE.size(), "Gone again before there is only one: " + t);
            h.assertTrue(t.back() > -2.2, "The fire is three steps off, and none of them is in it: " + t);
        }
        float left = TriesGeometry.FIRST;
        for (int i = 0; i < again.size(); i++) {
            var t = again.get(i);
            h.assertTrue(t.along() == 0 && t.back() == 0 && t.in() >= left && t.in() - left <= 12, "One after another on the one spot, and never long between them: " + t);
            h.assertTrue(i == 0 || t.like() != again.get(i - 1).like() && t.out() - t.in() <= again.get(i - 1).out() - again.get(i - 1).in(), "Somebody else each time, and quicker each time: " + t);
            left = t.out();
        }
        // Nobody stands in anybody, whoever the lens has at once.
        for (float u = TriesGeometry.FIRST; u < TriesGeometry.ALONE; u += 1) {
            final float now = u;
            // (Those who aren't there are in nobody's way; and whoever is at the marks is where the mark is.)
            var here = all.stream().filter(t -> t.here(now) && !t.mirage() && t.act() != TriesGeometry.Act.PACES && t.act() != TriesGeometry.Act.TALLIES).toList();
            for (int i = 0; i < here.size(); i++) for (int j = 0; j < i; j++)
                h.assertTrue(Math.hypot(here.get(i).along() - here.get(j).along(), here.get(i).back() - here.get(j).back()) > .7, "Room for " + here.get(i) + " and " + here.get(j) + " at " + u);
        }
        long crowd = all.stream().filter(t -> t.here(TriesGeometry.ALL)).count();
        h.assertTrue(crowd == TriesGeometry.CROWD, "All of them at once: " + crowd);
        h.assertTrue(all.stream().filter(t -> t.here(TriesGeometry.ALL)).noneMatch(t -> Math.hypot(t.along(), t.back()) < 1), "with room among them for the one who will be left");
        // The user's own list: different armour, burnt skin, burnt armour, one whose sword is broken.
        var looks = TriesGeometry.LOOKS_LIKE;
        h.assertTrue(looks.stream().map(TriesGeometry.Like::worn).distinct().count() >= 10 && looks.stream().anyMatch(l -> l.skin() > .5F) && looks.stream().anyMatch(l -> l.skin() == 0) && looks.stream().anyMatch(l -> l.seared() > 0)
                && looks.stream().anyMatch(l -> l.blade() == TriesGeometry.Blade.BROKEN), "Every one of them ended up another way");
        for (int i = 0; i < looks.size(); i++) { int look = i; h.assertTrue(all.stream().anyMatch(t -> t.like() == look), "Look " + i + " is seen"); }
        h.succeed();
    }

    /** The user, December 27, 2026: mirages of them, a tally mark, "395... didn't work", an idea and what becomes of it, and "THINK. THINK!". */
    @GameTest(template = "rewind_empty", batch = "endgame_undone7", timeoutTicks = 40)
    public static void theyWearThemselvesOutLookingForAWay(GameTestHelper h) {
        String counts = line("counts"), idea = Component.translatable("endgame.heroesevolved.undone.idea", "Alex").getString(), stale = line("stale"), think = line("think"), again = line("think_again");
        h.assertTrue(counts.equals("395... didn't work") && idea.equals("But if Alex kills Peter...") && stale.equals("... no that didn't work") && think.equals("THINK.") && again.equals("THINK!"), "What they say: " + List.of(counts, idea, stale, think, again));
        // The number is the mark they have just scratched, which wasn't there before it and is all there when they say so.
        h.assertTrue(counts.startsWith(TriesGeometry.COUNTED + "...") && TriesGeometry.tried(TriesGeometry.SCORES - 1) == TriesGeometry.COUNTED - 1 && TriesGeometry.tried(TriesGeometry.COUNTS) == TriesGeometry.COUNTED, "It is the " + TriesGeometry.tried(TriesGeometry.COUNTS) + "th");
        h.assertTrue(TriesGeometry.scored(TriesGeometry.SCORES) == 0 && TriesGeometry.scored(TriesGeometry.SCORED) == 1 && TriesGeometry.SCORED < TriesGeometry.COUNTS, "Scratched while the lens is on it");
        for (float u = TriesGeometry.SCORES; u < TriesGeometry.SCORED; u += .5F) h.assertTrue(TriesGeometry.scored(u + .5F) >= TriesGeometry.scored(u), "and never back over it");
        // Everything is typed, and there to be read, before the next of it (at least a second; less only where they shout themselves down).
        int[] at = {TriesGeometry.COUNTS, TriesGeometry.ASKS, TriesGeometry.ANSWERS, TriesGeometry.TALK + 2, TriesGeometry.TALK_TWO + 2};
        String[] says = {counts, idea, stale, line("head"), line("grew")};
        for (int i = 0; i < at.length; i++) {
            int next = i + 1 < at.length ? at[i + 1] : TriesGeometry.HITS, typed = DialogueTiming.ticks(says[i]);
            h.assertTrue(at[i] + typed + 12 <= next, "Time for \"" + says[i] + "\": " + typed + " of " + (next - at[i]));
        }
        h.assertTrue(TriesGeometry.HITS + DialogueTiming.ticks(think) + 10 <= TriesGeometry.HITS_AGAIN && TriesGeometry.HITS_AGAIN + DialogueTiming.ticks(again) <= TriesGeometry.CLEARS, "THINK. And THINK! before there is nobody");
        // Who isn't there: at the marks, two of them where there is one; then all they have done here; then who they were, and none of them for long.
        var seen = TriesGeometry.ALL_OF_THEM.stream().filter(TriesGeometry.Try::mirage).toList();
        h.assertTrue(seen.stream().filter(t -> t.here(TriesGeometry.HITS_AGAIN)).count() >= 10 && seen.stream().noneMatch(t -> t.here(TriesGeometry.CLEARS)), "All round them, and gone at once");
        h.assertTrue(seen.stream().filter(t -> t.in() >= TriesGeometry.BREAKS).allMatch(t -> t.like() == TriesGeometry.UNHURT && t.out() < TriesGeometry.ALL), "And the last of them is who they were");
        for (var t : seen) for (float u = TriesGeometry.TALLY; u < TriesGeometry.ALL; u++) h.assertTrue(t.seen(u) >= 0 && t.seen(u) <= 1 && (t.here(u) || t.seen(u) == 0), "Never more than all there");
        h.assertTrue(TriesGeometry.LOOKS_LIKE.get(TriesGeometry.GONE_WHITE).grey() && TriesGeometry.LOOKS_LIKE.get(TriesGeometry.GONE_WHITE).tired() == 1 && !TriesGeometry.LOOKS_LIKE.get(TriesGeometry.COUNTING).grey(), "Whoever scratched the mark has gone white by the time there are two thousand of them");
        // Up and down, and never a jump, up to where they stand.
        var thinks = TriesGeometry.ALL_OF_THEM.stream().filter(t -> t.act() == TriesGeometry.Act.THINKS).findFirst().orElseThrow();
        Vec3 was = null;
        for (float u = TriesGeometry.THINK; u < TriesGeometry.BREAKS; u += .5F) {
            Vec3 now = thinks.at(Vec3.ZERO, new Vec3(1, 0, 0), new Vec3(0, 0, 1), u);
            h.assertTrue(was == null || now.distanceTo(was) < .1, "They walk, at " + u);
            h.assertTrue(u < TriesGeometry.HITS - 4 || now.distanceTo(new Vec3(thinks.back(), 0, thinks.along())) < .05, "and stand still for it, at " + u + ": " + now);
            was = now;
        }
        h.succeed();
    }
}
