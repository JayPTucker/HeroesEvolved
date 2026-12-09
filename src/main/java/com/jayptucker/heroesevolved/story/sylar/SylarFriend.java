package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.radio.RadioVoice;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Sylar in a friend's face (Trello #241): he walks up like they would, says hi like they would ("waasssuppp", a crouch,
 * two), calls you what they call you ({@link Nicknames}: "egg", never "EgglessEggSalad"), and then does one of the things
 * friends do:
 * <ul>
 *     <li><b>Ask</b> for something you carry ("hey, do u have any spare gold??"). Throw it to him and he takes it: you
 *     trusted him, so he has studied you, and a note thanking you turns up in your pocket the next time you wake.</li>
 *     <li><b>Mine</b> beside you ("can we go mine?") with a real pickaxe, a real crack in the stone and real holes left
 *     behind: natural stone and ore only, never anything a player built, and only where mobs may grief. He finds ore
 *     too easily: he names what is behind a wall before anyone could see it.</li>
 *     <li><b>Chat</b>: small talk.</li>
 * </ul>
 * His tell is the one line he writes like himself: capitals, full stops, a sentence a friend would never type. If you
 * carry a radio, his first words come over it (and in their real voice, if both the server and the friend allowed it).
 *
 * <p>Up close he is no longer caught just for being near (a friend comes near): the real friend coming within
 * {@link SylarSightings#FRIEND_REAL}, a blow, a read, a Dampener round or saying his name in chat give him away.</p>
 */
final class SylarFriend {
    enum Script { ASK, MINE, CHAT }

    /** When things happen, in ticks of the sighting. */
    static final int RADIO_AT = 20, GREET_BY = 240, SCRIPT_AFTER = 50, ASK_NAG = 160, ASK_WAIT = 400, CHAT_EVERY = 200,
            MINE_CHAT_EVERY = 260, TELL_AFTER = 260, BYE_BEFORE = 70, BETWEEN_BLOCKS = 5;
    /** How near he comes, how near counts as met, when he sprints, how far he reaches with a pickaxe, how far he sees ore. */
    static final double STAND = 3.2, MET = 5, SPRINT = 14, REACH = 4.5, ORE_SEEK = 7, FOLLOW_MINING = 9, CATCH_THROW = 2.6, WALK_TO_THROW = 6;
    /** How near he steps to a block before he swings at it (a player stands close, not at the edge of their reach). */
    static final double DIG = 3.0;
    /** How long he may take walking up to a block before he picks another. */
    static final int WALK_TO_DIG = 120;

    /** Something to ask for, if you carry it. */
    record Ask(String key, Predicate<ItemStack> wants) {}

    static final List<Ask> ASKS = List.of(
            new Ask("gold", s -> s.is(Items.GOLD_INGOT) || s.is(Items.RAW_GOLD) || s.is(Items.GOLD_NUGGET)),
            new Ask("iron", s -> s.is(Items.IRON_INGOT) || s.is(Items.RAW_IRON)),
            new Ask("diamond", s -> s.is(Items.DIAMOND)),
            new Ask("emerald", s -> s.is(Items.EMERALD)),
            new Ask("coal", s -> s.is(Items.COAL) || s.is(Items.CHARCOAL)),
            new Ask("torch", s -> s.is(Items.TORCH)),
            new Ask("arrow", s -> s.is(ItemTags.ARROWS)),
            new Ask("food", s -> s.has(DataComponents.FOOD)));

    /** One friend's visit. */
    static final class State {
        Script script;
        String nick = "";
        int greetAt = -1, scriptAt = -1, nextLine = -1, tellAt = -1, byeAt = -1;
        boolean radioed, told, bye;
        Ask ask;
        int askedAt = -1;
        boolean nagged, gave;
        ItemStack given = ItemStack.EMPTY;
        // mining
        BlockPos dig, stand, ore;
        boolean oreNamed;
        int digTicks, digTotal, rest, mined, walked;
        ItemStack pick = ItemStack.EMPTY;
    }

    private SylarFriend() {}

    // ------------------------------------------------------------------
    // Starting: what he'll do
    // ------------------------------------------------------------------

    static State begin(SylarSightings.Sighting s) {
        State f = new State();
        ServerPlayer p = s.player;
        f.nick = Nicknames.of(p.getGameProfile().getName());
        f.script = choose(s);
        f.byeAt = s.length - BYE_BEFORE;
        if (f.script == Script.ASK) f.ask = ask(p);
        return f;
    }

    /** The next friend's script, chosen by an operator (or a preview); null to choose as usual. */
    static Script next;

    /** Mining if you're among stone and mobs may dig; otherwise asking (more often) or chatting. */
    static Script choose(SylarSightings.Sighting s) {
        RandomSource r = s.player.getRandom();
        if (next != null) {
            Script chosen = next;
            next = null;
            // Mining needs stone he may dig; with none, he asks instead.
            if (chosen != Script.MINE || mayDig(s) && countMinable(s.player.serverLevel(), s.player.blockPosition(), 6) >= 1) return chosen;
            return Script.ASK;
        }
        if (mayDig(s) && countMinable(s.player.serverLevel(), s.player.blockPosition(), 6) >= 4 && r.nextFloat() < .65F) return Script.MINE;
        return r.nextFloat() < .7F ? Script.ASK : Script.CHAT;
    }

    static boolean mayDig(SylarSightings.Sighting s) {
        return s.actor.level() instanceof ServerLevel level && net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, s.actor);
    }

    /** Something {@code p} carries that a friend might ask for; food if they carry nothing on the list. */
    static Ask ask(ServerPlayer p) {
        List<Ask> have = new ArrayList<>();
        for (Ask a : ASKS) {
            for (int i = 0; i < p.getInventory().getContainerSize(); i++)
                if (a.wants.test(p.getInventory().getItem(i))) { have.add(a); break; }
        }
        if (have.isEmpty()) return ASKS.getLast();
        return have.get(p.getRandom().nextInt(have.size()));
    }

    // ------------------------------------------------------------------
    // Each tick
    // ------------------------------------------------------------------

    static void tick(SylarSightings.Sighting s) {
        State f = s.friend;
        ServerPlayer p = s.player;
        SylarEntity a = s.actor;
        ServerLevel level = p.serverLevel();
        if (s.age == RADIO_AT && !f.radioed) {
            // A friend calling on the radio before they're in sight: "yo egg u there?"
            f.radioed = RadioVoice.say(p, name(s), line("radio", p, f.nick), SylarMimicry.clip(s.face.getId(), p.getUUID()));
        }
        double d = a.distanceTo(p);
        boolean mining = f.script == Script.MINE && f.scriptAt >= 0 && !f.bye;
        if (f.bye) {
            // Leaving: he walks off the way friends do.
            if (s.age % 10 == 0) {
                Vec3 away = a.position().add(SylarEntity.flat(a.position().subtract(p.position())).scale(10));
                a.getNavigation().moveTo(away.x, away.y, away.z, 1.0);
            }
        } else if (mining && d <= FOLLOW_MINING) {
            mine(s, f, level);
        } else {
            approach(s, d);
        }
        if (!mining || f.dig == null) a.getLookControl().setLookAt(p, 30, 30);
        s.placed = a.position();

        // Hello: when he reaches you, or after a while even if you kept walking.
        if (f.greetAt < 0 && (d <= MET || s.age >= GREET_BY)) {
            f.greetAt = s.age;
            speak(s, line("greet", p, f.nick));
        }
        if (f.greetAt >= 0) bob(a, s.age - f.greetAt);
        if (f.greetAt >= 0 && f.scriptAt < 0 && s.age >= f.greetAt + SCRIPT_AFTER) startScript(s, f);
        if (f.scriptAt >= 0 && !f.bye) script(s, f, level);

        // His tell: one sentence written like himself.
        if (!f.told && f.tellAt >= 0 && s.age >= f.tellAt && s.outcome == null) {
            f.told = true;
            speak(s, Component.translatable("story.heroesevolved.sylar.friend.tell." + p.getRandom().nextInt(3)));
        }
        if (!f.bye && s.age >= f.byeAt && f.greetAt >= 0) {
            f.bye = true;
            stopDigging(s, f, level);
            speak(s, line("bye", p, f.nick));
        }
    }

    /** Up to you, at a walk, at a run from far off. */
    private static void approach(SylarSightings.Sighting s, double d) {
        SylarEntity a = s.actor;
        if (d > STAND) {
            boolean run = d > SPRINT;
            a.setSprinting(run);
            if (s.age % 10 == 0 || a.getNavigation().isDone()) a.getNavigation().moveTo(s.player, run ? 1.25 : 1.0);
        } else {
            a.setSprinting(false);
            a.getNavigation().stop();
        }
    }

    /** A friend's hello: crouch, stand, crouch, stand. */
    private static void bob(SylarEntity a, int since) {
        if (since > 14) return;
        a.crouch(since < 14 && since % 7 < 3);
    }

    private static void startScript(SylarSightings.Sighting s, State f) {
        ServerPlayer p = s.player;
        f.scriptAt = s.age;
        f.nextLine = s.age + CHAT_EVERY;
        f.tellAt = s.age + TELL_AFTER + p.getRandom().nextInt(120);
        switch (f.script) {
            case ASK -> {
                f.askedAt = s.age;
                speak(s, Component.translatable("story.heroesevolved.sylar.friend.ask." + f.ask.key, f.nick));
            }
            case MINE -> {
                speak(s, line("mine", p, f.nick));
                f.pick = pickaxe(s);
                s.actor.setItemSlot(EquipmentSlot.MAINHAND, f.pick.copy());
                s.actor.setDropChance(EquipmentSlot.MAINHAND, 0);
                f.nextLine = s.age + MINE_CHAT_EVERY;
            }
            case CHAT -> speak(s, line("chat", p, f.nick));
        }
    }

    private static void script(SylarSightings.Sighting s, State f, ServerLevel level) {
        ServerPlayer p = s.player;
        switch (f.script) {
            case ASK -> {
                if (!f.gave) {
                    ItemEntity thrown = thrown(s);
                    if (thrown != null) { take(s, f, thrown); return; }
                    if (!f.nagged && s.age >= f.askedAt + ASK_NAG) { f.nagged = true; speak(s, line("nag", p, f.nick)); }
                    if (s.age >= f.askedAt + ASK_WAIT) {
                        // Nothing came: never mind, and small talk.
                        f.script = Script.CHAT;
                        f.nextLine = s.age + CHAT_EVERY;
                        speak(s, line("nevermind", p, f.nick));
                    }
                }
            }
            case MINE -> {
                if (s.age >= f.nextLine) { f.nextLine = s.age + MINE_CHAT_EVERY; speak(s, line("mining", p, f.nick)); }
            }
            case CHAT -> {
                if (s.age >= f.nextLine && s.age < f.byeAt - 40) { f.nextLine = s.age + CHAT_EVERY; speak(s, line("chat", p, f.nick)); }
            }
        }
    }

    // ------------------------------------------------------------------
    // Asking for something
    // ------------------------------------------------------------------

    /** Something {@code p} threw that landed near him (he walks over to anything that fell a few blocks short). */
    private static ItemEntity thrown(SylarSightings.Sighting s) {
        SylarEntity a = s.actor;
        ItemEntity near = null;
        for (ItemEntity item : a.level().getEntitiesOfClass(ItemEntity.class, a.getBoundingBox().inflate(WALK_TO_THROW),
                i -> i.isAlive() && !i.getItem().isEmpty() && s.player.equals(i.getOwner()))) {
            if (near == null || item.distanceToSqr(a) < near.distanceToSqr(a)) near = item;
        }
        if (near == null) return null;
        if (near.distanceTo(a) <= CATCH_THROW) return near;
        if (s.age % 10 == 0) a.getNavigation().moveTo(near.getX(), near.getY(), near.getZ(), 1.0);
        return null;
    }

    /** He picks it up, thanks you, and that's all he needed: you trusted him. */
    private static void take(SylarSightings.Sighting s, State f, ItemEntity item) {
        ServerPlayer p = s.player;
        ItemStack stack = item.getItem().copy();
        boolean right = f.ask.wants.test(stack);
        s.actor.take(item, stack.getCount());
        item.discard();
        f.gave = true;
        f.given = stack;
        SylarData data = SylarData.get(p.getServer());
        SylarData.Stalk stalk = data.stalk(p.getUUID());
        stalk.gift = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        stalk.giftCount = stack.getCount();
        data.changed();
        speak(s, line(right ? "thanks" : "thanks_wrong", p, f.nick));
        SylarSightings.study(s, "gift");
    }

    // ------------------------------------------------------------------
    // Mining
    // ------------------------------------------------------------------

    /** Their best pickaxe if the friend whose face he wears is online and has one; else an iron one. */
    private static ItemStack pickaxe(SylarSightings.Sighting s) {
        ServerPlayer friend = s.player.getServer().getPlayerList().getPlayer(s.face.getId());
        ItemStack best = ItemStack.EMPTY;
        if (friend != null) {
            for (int i = 0; i < friend.getInventory().getContainerSize(); i++) {
                ItemStack st = friend.getInventory().getItem(i);
                if (!st.is(ItemTags.PICKAXES)) continue;
                if (best.isEmpty() || st.getDestroySpeed(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState())
                        > best.getDestroySpeed(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState())) best = st;
            }
        }
        return best.isEmpty() ? new ItemStack(Items.IRON_PICKAXE) : best.copyWithCount(1);
    }

    /** Natural stone or ore he may mine here: no block entity, nothing a player placed, no fluid beside it to let loose. */
    static boolean minable(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        BlockState st = level.getBlockState(pos);
        if (st.isAir() || level.getBlockEntity(pos) != null || !level.getFluidState(pos).isEmpty()) return false;
        if (!st.is(BlockTags.BASE_STONE_OVERWORLD) && !st.is(net.neoforged.neoforge.common.Tags.Blocks.ORES)) return false;
        float hardness = st.getDestroySpeed(level, pos);
        if (hardness < 0 || hardness > 5) return false;
        if (PlayerBuilt.is(level, pos)) return false;
        for (Direction dir : Direction.values()) {
            BlockPos n = pos.relative(dir);
            if (level.hasChunkAt(n) && !level.getFluidState(n).isEmpty()) return false;
        }
        return true;
    }

    /** Whether one face of it is open (a face he could swing at). */
    static boolean exposed(ServerLevel level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockPos n = pos.relative(dir);
            if (level.hasChunkAt(n) && level.getBlockState(n).getCollisionShape(level, n).isEmpty()) return true;
        }
        return false;
    }

    static int countMinable(ServerLevel level, BlockPos around, int r) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(around.offset(-r, -2, -r), around.offset(r, 3, r)))
            if (minable(level, pos) && exposed(level, pos) && ++n >= 12) return n;
        return n;
    }

    /** Never the ground under someone's feet. */
    private static boolean supports(Entity e, BlockPos pos) {
        if (pos.getY() >= Mth.floor(e.getY() + .01)) return false;
        double dx = pos.getX() + .5 - e.getX(), dz = pos.getZ() + .5 - e.getZ();
        return dx * dx + dz * dz < 1.6 * 1.6;
    }

    /** The nearest ore within reach of seeing, exposed or not: he sees how the hill is put together. */
    private static BlockPos ore(ServerLevel level, BlockPos around) {
        BlockPos best = null;
        int r = (int) ORE_SEEK;
        for (BlockPos pos : BlockPos.betweenClosed(around.offset(-r, -3, -r), around.offset(r, 4, r))) {
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(net.neoforged.neoforge.common.Tags.Blocks.ORES) || !minable(level, pos)) continue;
            if (best == null || pos.distSqr(around) < best.distSqr(around)) best = pos.immutable();
        }
        return best;
    }

    /**
     * The next block to swing at, in the stone round you (he mines with you): toward an ore if there is one, else the
     * nearest at head or foot height. Only a block with open ground in front of it to stand on (not your spot, and
     * never under anyone's feet); where he will stand is kept in {@code f.stand}.
     */
    static BlockPos pick(ServerLevel level, SylarEntity a, ServerPlayer p, State f) {
        if (f.ore == null || !minable(level, f.ore)) f.ore = ore(level, p.blockPosition());
        BlockPos base = p.blockPosition(), best = null, bestStand = null;
        double bestScore = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-5, -1, -5), base.offset(5, 3, 5))) {
            if (supports(p, pos) || supports(a, pos) || !minable(level, pos) || !exposed(level, pos)) continue;
            BlockPos stand = footing(level, pos, a, p);
            if (stand == null) continue;
            double walk = Vec3.atBottomCenterOf(stand).distanceToSqr(a.position());
            double score = f.ore != null ? pos.distSqr(f.ore) * 4 + walk
                    : walk + (pos.getY() - stand.getY()) * (pos.getY() - stand.getY()) * 2;
            if (score < bestScore) { bestScore = score; best = pos.immutable(); bestStand = stand; }
        }
        f.stand = bestStand;
        return best;
    }

    /** Open ground in front of a face of {@code pos} he could stand on and swing from: the one nearest him, not where you stand. */
    static BlockPos footing(ServerLevel level, BlockPos pos, Entity a, Entity p) {
        BlockPos best = null;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos at = pos.relative(dir);
            for (int down = 0; down <= 3; down++) {
                BlockPos feet = at.below(down);
                if (!level.hasChunkAt(feet) || !level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) break;
                if (!level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) break;
                BlockPos ground = feet.below();
                if (!level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) continue;
                if (Vec3.atBottomCenterOf(feet).distanceToSqr(p.position()) < 1.5 * 1.5) break;
                if (Vec3.atCenterOf(pos).distanceTo(Vec3.atBottomCenterOf(feet).add(0, 1.62, 0)) > DIG) break;
                if (best == null || feet.distToCenterSqr(a.position()) < best.distToCenterSqr(a.position())) best = feet.immutable();
                break;
            }
        }
        return best;
    }

    /** How long a player would take to break it with this tool (efficiency aside). */
    static int breakTicks(ServerLevel level, BlockPos pos, ItemStack tool) {
        BlockState st = level.getBlockState(pos);
        float hardness = st.getDestroySpeed(level, pos);
        float speed = Math.max(1, tool.getDestroySpeed(st));
        boolean harvests = !st.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(st);
        return Math.max(1, Mth.ceil(hardness * (harvests ? 30 : 100) / speed));
    }

    private static void mine(SylarSightings.Sighting s, State f, ServerLevel level) {
        SylarEntity a = s.actor;
        ServerPlayer p = s.player;
        // Near enough to mine together: he keeps a step or two off, and digs.
        if (a.distanceTo(p) > STAND + 1.5 && f.dig == null) { approach(s, a.distanceTo(p)); return; }
        a.setSprinting(false);
        if (f.dig == null) {
            if (f.rest > 0) { f.rest--; return; }
            f.dig = pick(level, a, p, f);
            if (f.dig == null) { approach(s, a.distanceTo(p)); return; }
            f.digTicks = 0;
            f.walked = 0;
            f.digTotal = breakTicks(level, f.dig, a.getMainHandItem());
            if (f.ore != null && !f.oreNamed && !exposed(level, f.ore)) {
                // The tell in his mining: he names the ore behind the wall before anyone could see it.
                f.oreNamed = true;
                speak(s, Component.translatable("story.heroesevolved.sylar.friend.ore",
                        level.getBlockState(f.ore).getBlock().getName().getString().toLowerCase(java.util.Locale.ROOT)));
            }
        }
        BlockPos pos = f.dig;
        if (!minable(level, pos)) { stopDigging(s, f, level); return; }
        a.getLookControl().setLookAt(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
        double reach = Vec3.atCenterOf(pos).distanceTo(a.getEyePosition());
        if (f.digTicks == 0 && reach > DIG) {
            // He steps up to the face first, as a player does, rather than swinging from the edge of his reach.
            if (++f.walked > WALK_TO_DIG || f.stand == null) { stopDigging(s, f, level); f.rest = BETWEEN_BLOCKS; return; }
            if (f.walked % 10 == 1 || a.getNavigation().isDone()) a.getNavigation().moveTo(f.stand.getX() + .5, f.stand.getY(), f.stand.getZ() + .5, 1.0);
            return;
        }
        if (reach > REACH + .5) { stopDigging(s, f, level); return; }
        a.getNavigation().stop();
        f.digTicks++;
        BlockState st = level.getBlockState(pos);
        if (f.digTicks % 4 == 1) {
            a.swing(InteractionHand.MAIN_HAND);
            var sound = st.getSoundType();
            level.playSound(null, pos, sound.getHitSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 8, sound.getPitch() * .5F);
        }
        level.destroyBlockProgress(a.getId(), pos, Math.min(9, (int) (f.digTicks * 10F / f.digTotal)));
        if (f.digTicks >= f.digTotal) {
            level.destroyBlockProgress(a.getId(), pos, -1);
            // Real stone out of the real hill, in his pocket, not on the floor: a friend picks up what they mine.
            level.destroyBlock(pos, false, a);
            f.mined++;
            f.dig = null;
            f.rest = BETWEEN_BLOCKS;
        }
    }

    static void stopDigging(SylarSightings.Sighting s, State f, ServerLevel level) {
        if (f == null || f.dig == null) return;
        level.destroyBlockProgress(s.actor.getId(), f.dig, -1);
        f.dig = null;
    }

    // ------------------------------------------------------------------
    // Saying things
    // ------------------------------------------------------------------

    /** How many variants each casual line has. */
    static final java.util.Map<String, Integer> VARIANTS = java.util.Map.ofEntries(
            java.util.Map.entry("radio", 3), java.util.Map.entry("greet", 6), java.util.Map.entry("nag", 3),
            java.util.Map.entry("nevermind", 3), java.util.Map.entry("thanks", 3), java.util.Map.entry("thanks_wrong", 2),
            java.util.Map.entry("mine", 3), java.util.Map.entry("mining", 5), java.util.Map.entry("chat", 7),
            java.util.Map.entry("bye", 3));

    /** A casual line of {@code kind}, a random variant, with the nickname as its argument. */
    static Component line(String kind, ServerPlayer p, String nick) {
        int n = VARIANTS.getOrDefault(kind, 1);
        return Component.translatable("story.heroesevolved.sylar.friend." + kind + "." + p.getRandom().nextInt(n), nick);
    }

    static Component name(SylarSightings.Sighting s) {
        return s.faceName != null ? s.faceName : Component.literal(s.face.getName());
    }

    private static void speak(SylarSightings.Sighting s, Component words) { SylarSightings.speakAs(s, words); }
}
