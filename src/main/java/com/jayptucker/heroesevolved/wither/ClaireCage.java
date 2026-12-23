package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.claire.ClaireData;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.claire.ClaireTalks;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Claire in the Wither's fight (docs/time-travel-plan.md, "Claire in the Wither's fight"): from her call until a fight is
 * won ({@code story/claire/ClaireData.caged}), every Wither fight in the Ossuary has her in a cage of bone bars bound with
 * brass, hung on a chain from the vault's crown over the dais. A gold thread runs from her chest to a brass spool on the
 * floor ({@link ClaireSpool}, a lock) and on to the Wither's star.
 * <ul>
 *   <li><b>It drinks when it is hurt.</b> Of each blow, {@link WitherGeometry#CLAIRE_DRINK_SHARE} is owed; every
 *   {@link WitherGeometry#CLAIRE_DRINK_EVERY} ticks it mends what is owed out of her life (never past the top of its
 *   phase), and she cries out over her head (never in chat). Her life is a second bar under the Wither's; it falls by
 *   what it drank and refills as she heals. Drunk dry, she has nothing to give until she mends.</li>
 *   <li><b>Cut the thread</b> (break the spool): it can't drink for {@link WitherGeometry#CLAIRE_CUT} ticks and reels.</li>
 *   <li><b>She can't be freed until it dies.</b> Her cage and her body can't be harmed.</li>
 *   <li><b>Its death frees her</b> ({@link #victory}): the bars burst, she drifts down to the dais, the chains fall off,
 *   and her talk opens for everyone in the Ossuary, led by whoever dealt the killing blow.</li>
 * </ul>
 * The cage is drawn with vanilla block displays (never saved), she is a story actor, and the thread and spool are drawn by
 * {@code WitherArt} from the Wither's synced state ({@link RiftWitherEntity#claireState}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ClaireCage {
    /** Tag on her actor and every piece of her cage, so anything left over is found and removed. */
    public static final String TAG = "heroesevolved_claire_cage";
    /** Her cries, over her head as it drinks. */
    static final String[] CRIES = {"Not again...", "Get me down!", "Hurry!"};
    /** The freed scene: the bars burst, she drifts down, lands, the chains fall, her talk opens. */
    public static final int SCENE_DRIFT = 50, SCENE_CHAINS = 70, SCENE_TALK = 150, SCENE_END = 6000;
    /** How long her talk waits for anyone still flat from the death blast, at most. */
    static final int SCENE_WAIT = 300;
    /** Anyone farther than this from her when she talks is drawn in (a talk's reach is 10). */
    static final double GATHER = 6;

    final List<Display> parts = new ArrayList<>();
    @Nullable StoryActorEntity actor;
    @Nullable ClaireSpool spool;
    @Nullable Display.TextDisplay bubble;
    final ServerBossEvent bar = new ServerBossEvent(Component.translatable("wither.heroesevolved.claire.bar").withStyle(ChatFormatting.GOLD),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
    float pool, life, owed;
    int clock, cutUntil = -1, drinks, cries, bubbleUntil, startle;

    private ClaireCage() {}

    // ------------------------------------------------------------------
    // Whether she is here
    // ------------------------------------------------------------------

    /** Whether {@code boss}'s fight should have her in it: she is caged, and it fights in the real Ossuary. */
    static boolean due(RiftWitherEntity boss) {
        MinecraftServer server = boss.getServer();
        return server != null && WitherArena.inside(boss) && boss.fighting() && ClaireData.get(server).caged();
    }

    /** She is hung over the dais for {@code boss}'s fight: the cage, her, her bar. */
    static ClaireCage join(RiftWitherEntity boss) {
        ServerLevel level = (ServerLevel) boss.level();
        clearLeftovers(level);
        ClaireCage c = new ClaireCage();
        c.pool = c.life = boss.getMaxHealth() * WitherGeometry.CLAIRE_POOL;
        c.build(level);
        c.hang(level);
        for (ServerPlayer p : boss.fighters()) c.bar.addPlayer(p);
        HeroesEvolved.LOGGER.info("Claire is caged over the dais for this Wither fight");
        return c;
    }

    /**
     * {@code p} came into her fight: the first time, their Wither lives are whole again (lives spent before the trip
     * changed things don't send them to the Asylum now). Returns whether that gave them any back, to be told of it
     * ({@code WitherArena.greet}).
     */
    static boolean entered(ServerPlayer p) {
        if (!ClaireData.get(p.getServer()).refresh(p.getUUID())) return false;
        if (com.jayptucker.heroesevolved.combat.BossLives.lost(p, com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER) == 0) return false;
        com.jayptucker.heroesevolved.combat.BossLives.set(p, com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER, 0);
        return true;
    }

    // ------------------------------------------------------------------
    // Every tick of the fight
    // ------------------------------------------------------------------

    void tick(RiftWitherEntity boss) {
        ServerLevel level = (ServerLevel) boss.level();
        clock++;
        if (actor == null || actor.isRemoved()) hang(level);
        if (clock % 20 == 0 && actor != null) actor.place(WitherGeometry.claireCage(), 180);
        // Her life grows with the Wither's (more fighters join), keeping her share.
        float wanted = boss.getMaxHealth() * WitherGeometry.CLAIRE_POOL;
        if (wanted > pool + .01F) { life *= wanted / pool; pool = wanted; }
        if (cut() && clock >= cutUntil) mend(level);
        boolean live = boss.fighting() && !boss.arriving() && !boss.speaking();
        if (live && !cut() && (spool == null || spool.isRemoved())) spool = ClaireSpool.form(boss, boss.heartHealthForSpool());
        if (live && clock % WitherGeometry.CLAIRE_DRINK_EVERY == 0) drink(boss, level);
        else if (life < pool) life = Math.min(pool, life + pool * WitherGeometry.CLAIRE_REFILL / 20);
        if (startle > 0 && --startle == 0 && actor != null) actor.pose(life < pool * .25F ? StoryActorEntity.Pose.CRY : StoryActorEntity.Pose.SEALED);
        if (bubble != null && clock >= bubbleUntil) { bubble.discard(); bubble = null; }
        bar.setProgress(pool <= 0 ? 0 : Math.clamp(life / pool, 0, 1));
        for (ServerPlayer p : boss.fighters()) if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!WitherArena.inside(p)) bar.removePlayer(p);
        sync(boss);
    }

    /** It lost {@code amount}: a share of it is owed, to drink from her. */
    void owe(float amount) {
        if (!cut() && amount > 0 && Float.isFinite(amount)) owed += amount * WitherGeometry.CLAIRE_DRINK_SHARE;
    }

    /** It drinks what it is owed out of her, if the thread holds and she has any left. */
    private void drink(RiftWitherEntity boss, ServerLevel level) {
        if (owed <= 0 || cut() || life <= .5F) { owed = 0; return; }
        float want = Math.min(owed, life), before = boss.getHealth();
        boss.mend(want);
        float drank = boss.getHealth() - before;
        owed = 0;
        if (drank <= 0) return;
        life = Math.max(0, life - drank);
        drinks++;
        Vec3 chest = WitherGeometry.claireChest();
        level.playSound(null, chest.x, chest.y, chest.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.4F, 1.6F);
        level.playSound(null, boss.getX(), boss.getY() + 4, boss.getZ(), SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 1.2F, .4F);
        if (actor != null) { actor.pose(StoryActorEntity.Pose.STARTLE); startle = 16; }
        if (bubble == null) cry(level, CRIES[cries++ % CRIES.length]);
    }

    /** A cry over her head, for a couple of seconds: never in chat. */
    private void cry(ServerLevel level, String line) {
        if (bubble != null) bubble.discard();
        bubble = new Bubble(level, Component.literal(line).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        Vec3 at = WitherGeometry.claireCage().add(0, WitherGeometry.CLAIRE_CAGE_HEIGHT + .9, 0);
        bubble.setPos(at);
        bubble.addTag(TAG);
        level.addFreshEntity(bubble);
        bubbleUntil = clock + 50;
    }

    /** Whether the thread hangs cut now. */
    boolean cut() { return cutUntil >= 0 && clock < cutUntil; }

    /** The spool bursts: the thread is cut, and the Wither reels. */
    void cut(RiftWitherEntity boss, @Nullable ServerPlayer by) {
        ServerLevel level = (ServerLevel) boss.level();
        cutUntil = clock + WitherGeometry.CLAIRE_CUT;
        owed = 0;
        spool = null;
        Vec3 at = WitherGeometry.spoolTop();
        SetPiecePayload.sendSeeded(level, Piece.WITHER_HEART_BREAK, at, boss.core(), 1, boss, 0, HungerHeart.FEEDING);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 2F, .6F);
        level.playSound(null, boss.getX(), boss.getY() + 4, boss.getZ(), SoundEvents.WITHER_HURT, SoundSource.HOSTILE, 2F, .5F);
        CameraShakePayload.sendAround(level, at, 40, .3F, 14);
        boss.reel(WitherGeometry.CLAIRE_REEL);
        for (ServerPlayer p : boss.fighters())
            p.sendSystemMessage(Component.translatable("wither.heroesevolved.claire.cut", by == null ? Component.literal("Someone") : by.getDisplayName())
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        sync(boss);
    }

    /** The cut thread knits again; a new spool forms next tick. */
    private void mend(ServerLevel level) {
        cutUntil = -1;
        Vec3 at = WitherGeometry.spoolTop();
        level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 1.6F, .7F);
    }

    /** What the drawing reads: present, cut, her life, the drinks so far, the spool's health. */
    void sync(RiftWitherEntity boss) {
        int lifeBits = pool <= 0 ? 0 : Math.round(Math.clamp(life / pool, 0, 1) * 127);
        int spoolBits = spool == null || spool.isRemoved() ? 0 : Math.round(Math.clamp(spool.getHealth() / spool.getMaxHealth(), 0, 1) * 127);
        boss.claireState(1 | (cut() ? 2 : 0) | lifeBits << 2 | (drinks & 15) << 9 | spoolBits << 13);
    }

    /** The fight ended without a win (a reset, everyone gone, the console): all of it goes. */
    void remove() {
        bar.removeAllPlayers();
        for (Display d : parts) d.discard();
        parts.clear();
        if (actor != null) actor.discard();
        if (spool != null) spool.discard();
        if (bubble != null) bubble.discard();
        actor = null; spool = null; bubble = null;
    }

    /** For the console and tests: where her fight stands. */
    String describe() {
        return String.format(java.util.Locale.ROOT, "her life %d%%%s, %d drink(s)", Math.round(pool <= 0 ? 0 : 100 * life / pool),
                cut() ? ", thread cut " + (cutUntil - clock) / 20 + " s" : spool != null ? ", spool " + Math.round(spool.getHealth()) + "/" + Math.round(spool.getMaxHealth()) : "",
                drinks);
    }

    // ------------------------------------------------------------------
    // The cage
    // ------------------------------------------------------------------

    /** She stands in her cage, hands on the bars. */
    private void hang(ServerLevel level) {
        if (actor != null && !actor.isRemoved()) return;
        // The girl from the Last Day's hall, in what she wore that night: Sylar took her straight out of it.
        actor = StoryActorEntity.spawn(level, StoryActorEntity.Role.CLAIRE, WitherGeometry.claireCage(), 180, TAG);
        if (actor == null) return;
        actor.setNoGravity(true);
        actor.noPhysics = true;
        actor.pose(StoryActorEntity.Pose.SEALED);
    }

    /** Bone bars, a bone floor and cap, three brass bands, and the chain up to the crown. */
    private void build(ServerLevel level) {
        Vec3 base = WitherGeometry.claireCage();
        double r = WitherGeometry.CLAIRE_CAGE_RADIUS, h = WitherGeometry.CLAIRE_CAGE_HEIGHT;
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState(), brass = Blocks.GOLD_BLOCK.defaultBlockState();
        BlockState chain = Blocks.CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        // The cap: a flat octagon (two squares turned an eighth to each other).
        for (int k = 0; k < 2; k++) {
            float turn = (float) (Math.PI / 4 * k);
            part(level, bone, base.add(0, h + .1, 0), new Vector3f((float) (r * 2.1), .2F, (float) (r * 2.1)), new Quaternionf().rotateY(turn));
        }
        // The floor is an open grate (a bone rim and three slats), never a plate: everyone sees her from below, and a
        // solid floor hid all of her but the top of her head (the multiplayer check's photograph, December 2026).
        double strap = 2 * r * Math.tan(Math.PI / 8) + .06, inset = r * Math.cos(Math.PI / 8);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + Math.PI / 8;
            part(level, bone, base.add(Math.cos(a) * inset, -.08, Math.sin(a) * inset), new Vector3f((float) strap + .08F, .18F, .24F),
                    new Quaternionf().rotateY((float) -(a + Math.PI / 2)));
        }
        for (double z : new double[] {-.42, 0, .42})
            part(level, bone, base.add(0, -.1, z), new Vector3f((float) (2 * inset * Math.sqrt(1 - z * z / (inset * inset))), .12F, .12F), new Quaternionf());
        // Eight bars.
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            part(level, bone, base.add(Math.cos(a) * r, h / 2, Math.sin(a) * r), new Vector3f(.17F, (float) h, .17F), new Quaternionf().rotateY((float) -a));
        }
        // Three brass bands, each eight short straps between the bars.
        for (double y : new double[] {.35, h * .55, h - .3}) for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + Math.PI / 8;
            part(level, brass, base.add(Math.cos(a) * inset, y, Math.sin(a) * inset), new Vector3f((float) strap, .1F, .07F),
                    new Quaternionf().rotateY((float) -(a + Math.PI / 2)));
        }
        // The bridle: four short chains from the cap's corners to a ring over it, then one chain up to the crown.
        Vec3 ring = base.add(0, h + 1.7, 0);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + Math.PI / 4;
            Vec3 foot = base.add(Math.cos(a) * r * .9, h + .2, Math.sin(a) * r * .9);
            Vec3 d = ring.subtract(foot);
            Vector3f dir = new Vector3f((float) d.x, (float) d.y, (float) d.z).normalize();
            part(level, chain, foot.add(d.scale(.5)), new Vector3f(1, (float) d.length(), 1), new Quaternionf().rotationTo(new Vector3f(0, 1, 0), dir));
        }
        part(level, brass, ring, new Vector3f(.45F, .18F, .45F), new Quaternionf());
        double top = WitherGeometry.floor().y + WitherGeometry.CROWN;
        for (double y = ring.y + .1; y < top; y += 1) part(level, chain, new Vec3(ring.x, Math.min(y + .5, top - .5), ring.z), new Vector3f(1, 1, 1), new Quaternionf());
    }

    /** One piece: {@code state} as a box of {@code size}, centred on {@code centre}, turned by {@code turn}. */
    private void part(ServerLevel level, BlockState state, Vec3 centre, Vector3f size, Quaternionf turn) {
        CagePart d = new CagePart(level, state, size, turn);
        d.setPos(centre);
        d.addTag(TAG);
        if (level.addFreshEntity(d)) parts.add(d);
    }

    /** A piece of her cage: vanilla's block display, centred on its position, never saved. */
    static final class CagePart extends Display.BlockDisplay {
        CagePart(ServerLevel level, BlockState state, Vector3f size, Quaternionf turn) {
            super(EntityType.BLOCK_DISPLAY, level);
            CompoundTag tag = new CompoundTag();
            tag.put("block_state", NbtUtils.writeBlockState(state));
            tag.putFloat("view_range", 2F);
            CompoundTag light = new CompoundTag();
            light.putInt("block", WitherGeometry.CLAIRE_LIGHT);
            light.putInt("sky", WitherGeometry.CLAIRE_LIGHT);
            tag.put("brightness", light);
            Vector3f shift = turn.transform(new Vector3f(-size.x / 2, -size.y / 2, -size.z / 2), new Vector3f());
            CompoundTag transform = new CompoundTag();
            transform.put("translation", floats(shift.x, shift.y, shift.z));
            transform.put("left_rotation", floats(turn.x, turn.y, turn.z, turn.w));
            transform.put("scale", floats(size.x, size.y, size.z));
            transform.put("right_rotation", floats(0, 0, 0, 1));
            tag.put("transformation", transform);
            readAdditionalSaveData(tag);
        }
        @Override public boolean shouldBeSaved() { return false; }
    }

    /** Her cry: a line of text over her head, facing whoever looks, never saved. */
    static final class Bubble extends Display.TextDisplay {
        Bubble(ServerLevel level, Component text) {
            super(EntityType.TEXT_DISPLAY, level);
            CompoundTag tag = new CompoundTag();
            tag.putString("text", Component.Serializer.toJson(text, level.registryAccess()));
            tag.putString("billboard", "center");
            tag.putInt("background", 0x90000000);
            tag.putFloat("view_range", 2F);
            CompoundTag transform = new CompoundTag();
            transform.put("translation", floats(0, 0, 0));
            transform.put("left_rotation", floats(0, 0, 0, 1));
            transform.put("scale", floats(2.6F, 2.6F, 2.6F));
            transform.put("right_rotation", floats(0, 0, 0, 1));
            tag.put("transformation", transform);
            readAdditionalSaveData(tag);
        }
        @Override public boolean shouldBeSaved() { return false; }
    }

    private static ListTag floats(float... values) {
        ListTag list = new ListTag();
        for (float v : values) list.add(FloatTag.valueOf(v));
        return list;
    }

    /** Anything of an earlier cage still in the Ossuary (a crash mid-fight, an actor saved before it could go). */
    static void clearLeftovers(ServerLevel level) {
        Vec3 c = WitherGeometry.claireCage();
        AABB around = new AABB(c, c).inflate(16, 30, 16);
        for (Entity e : level.getEntitiesOfClass(Entity.class, around, e -> e.getTags().contains(TAG))) e.discard();
    }

    // ------------------------------------------------------------------
    // Freed
    // ------------------------------------------------------------------

    /** The scene after a won fight, which outlives the Wither's body. */
    private static final List<Scene> SCENES = new ArrayList<>();

    private static final class Scene {
        final ClaireCage cage;
        final ServerLevel level;
        final List<ServerPlayer> party;
        final @Nullable UUID killer;
        int age;
        boolean talked;
        Vec3 from;
        /** Where she lands: in front of the way out (WitherGeometry.claireLanding). */
        final Vec3 land = WitherGeometry.claireLanding(WitherArena.exitSpot());

        Scene(ClaireCage cage, ServerLevel level, List<ServerPlayer> party, @Nullable UUID killer) {
            this.cage = cage; this.level = level; this.party = party; this.killer = killer;
            from = cage.actor == null ? WitherGeometry.claireCage() : cage.actor.position();
        }
    }

    /**
     * The Wither is dead with her in it: she is free (the world remembers, and she comes home with them), and the scene
     * plays: the bars burst, she drifts down to the dais, the chains fall, and her talk opens.
     */
    static void victory(RiftWitherEntity boss, List<ServerPlayer> party) {
        ClaireCage cage = boss.claire;
        boss.claire = null;
        if (cage == null || !(boss.level() instanceof ServerLevel level)) return;
        cage.bar.removeAllPlayers();
        if (cage.spool != null) { cage.spool.discard(); cage.spool = null; }
        if (cage.bubble != null) { cage.bubble.discard(); cage.bubble = null; }
        // MUSIC HOOK (the user's own cue): Claire is freed; the bars burst and she drifts down. No music is made here.
        // The bars burst.
        Vec3 mid = WitherGeometry.claireCage().add(0, WitherGeometry.CLAIRE_CAGE_HEIGHT / 2, 0);
        for (Display d : cage.parts) d.discard();
        cage.parts.clear();
        SetPiecePayload.sendSeeded(level, Piece.WITHER_HEART_BREAK, mid, mid.add(0, -1, 0), 1, null, 0, HungerHeart.WARDING);
        level.playSound(null, mid.x, mid.y, mid.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.HOSTILE, 3F, .6F);
        level.playSound(null, mid.x, mid.y, mid.z, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 3F, .7F);
        if (cage.actor != null) cage.actor.pose(StoryActorEntity.Pose.HOVER);
        UUID killer = boss.killer();
        SCENES.add(new Scene(cage, level, List.copyOf(party), killer));
        ServerPlayer leader = leader(level.getServer(), party, killer);
        ClaireStory.free(level.getServer(), party, leader);
    }

    private static @Nullable ServerPlayer leader(MinecraftServer server, List<ServerPlayer> party, @Nullable UUID killer) {
        for (ServerPlayer p : party) if (p.getUUID().equals(killer) && p.isAlive() && WitherArena.inside(p)) return p;
        for (ServerPlayer p : party) if (p.isAlive() && WitherArena.inside(p)) return p;
        return party.isEmpty() ? null : party.getFirst();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (Scene s : List.copyOf(SCENES)) scene(s);
    }

    /** Whether {@code p} is hearing her out in the Ossuary, from her landing until she goes (cutscene/CutsceneGuard). */
    public static boolean telling(ServerPlayer p) {
        for (Scene s : SCENES) if (s.age >= SCENE_DRIFT && s.party.contains(p) && WitherArena.inside(p)) return true;
        return false;
    }

    private static void scene(Scene s) {
        s.age++;
        StoryActorEntity actor = s.cage.actor;
        if (actor == null || actor.isRemoved() || s.age > SCENE_END || s.level.getServer() == null) { end(s); return; }
        Vec3 land = s.land;
        if (s.age <= SCENE_DRIFT) {
            float k = s.age / (float) SCENE_DRIFT, e = k * k * (3 - 2 * k);
            actor.glide(s.from.lerp(land, e), land.add(0, 0, -3));
        } else if (s.age == SCENE_DRIFT + 1) {
            actor.place(land, 180);
            actor.pose(StoryActorEntity.Pose.KNEEL);
            s.level.playSound(null, land.x, land.y, land.z, SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.NEUTRAL, 1.4F, .8F);
        } else if (s.age == SCENE_CHAINS) {
            s.level.playSound(null, land.x, land.y, land.z, SoundEvents.CHAIN_BREAK, SoundSource.NEUTRAL, 1.6F, 1.1F);
            s.level.playSound(null, land.x, land.y, land.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.2F, 1.4F);
        } else if (s.age >= SCENE_TALK && !s.talked) s.talked = talk(s, actor, s.age >= SCENE_TALK + SCENE_WAIT);
    }

    /**
     * Her talk, for everyone still in the Ossuary, led by whoever dealt the killing blow. It waits while anyone is still
     * flat from the death blast (a talk ends for whoever is down), then draws anyone far off into a half ring in front of
     * her, as Peter's scene does (a talk ends for whoever is out of its reach). False while it is still waiting; once
     * {@code waited}, she talks to whoever is up, and only those still flat miss it.
     */
    private static boolean talk(Scene s, StoryActorEntity actor, boolean waited) {
        List<ServerPlayer> inside = s.party.stream().filter(p -> p.isAlive() && WitherArena.inside(p)).toList();
        List<ServerPlayer> here = inside.stream().filter(p -> !flat(p)).toList();
        if (here.size() < inside.size() && !waited) return false;
        ServerPlayer leader = leader(s.level.getServer(), here, s.killer);
        // Nobody left inside to hear it (or nobody up when the wait ran out): no talk, and the scene goes on.
        if (leader == null) return true;
        gather(s, actor, here);
        actor.pose(StoryActorEntity.Pose.IDLE);
        actor.face(leader.getEyePosition());
        Dialogue.Script script = new Dialogue.Script()
                .narrate(Component.translatable("wither.heroesevolved.claire.freed"))
                .say("Is it... is it dead? Actually dead?", () -> actor.face(leader.getEyePosition()));
        ClaireTalks.peter(script, leader);
        ClaireTalks.sylar(script);
        ClaireTalks.end(script);
        script.say("Take me home. Wherever that is now.");
        Dialogue.group(leader, here, actor, Component.literal("Claire Bennet").withStyle(ChatFormatting.GOLD), ClaireTalks.VOICE, script, null);
        return true;
    }

    private static boolean flat(ServerPlayer p) {
        return p.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING || p.isSleeping();
    }

    /**
     * Anyone farther than {@link #GATHER} from her is drawn into a half ring in front of her, on the side of the way in
     * (north), so the way out stands behind her and never between them.
     */
    private static void gather(Scene s, StoryActorEntity actor, List<ServerPlayer> here) {
        Vec3 centre = actor.position();
        // Toward the way in (north, -Z): the side the fight came from.
        double facing = -Math.PI / 2;
        int ring = 0;
        for (ServerPlayer p : here) {
            if (p.distanceToSqr(centre) <= GATHER * GATHER) continue;
            double angle = facing + (ring % 2 == 0 ? 1 : -1) * ((ring + 1) / 2) * .55;
            ring++;
            Vec3 to = centre.add(Math.cos(angle) * 2.6, 0, Math.sin(angle) * 2.6);
            Vec3 look = centre.subtract(to);
            float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
            p.teleportTo(s.level, to.x, to.y, to.z, yaw, 10);
            if (p instanceof net.neoforged.neoforge.common.util.FakePlayer) p.moveTo(to.x, to.y, to.z, yaw, 10);
            com.jayptucker.heroesevolved.network.ScreenTintPayload.send(p, 0x70FFE2A0, 14, com.jayptucker.heroesevolved.network.ScreenTintPayload.Style.FLASH);
            p.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, .8F, 1.2F);
        }
    }

    private static void end(Scene s) {
        SCENES.remove(s);
        s.cage.remove();
    }

    /** The Ossuary is reset: any scene of hers there goes. */
    static void clear() {
        for (Scene s : List.copyOf(SCENES)) end(s);
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** Where her fight stands, for the console. */
    public static String status(MinecraftServer server) {
        RiftWitherEntity boss = WitherArena.boss();
        if (boss != null && boss.claire != null) return "in the fight now: " + boss.claire.describe();
        if (!SCENES.isEmpty()) return "her freed scene is playing";
        return "no fight running";
    }
}
