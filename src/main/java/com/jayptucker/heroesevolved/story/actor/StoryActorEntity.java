package com.jayptucker.heroesevolved.story.actor;

import com.jayptucker.heroesevolved.effects.SpeechBubble;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;

/**
 * Someone from the story who acts in a scene: Noah Bennet, Claire, Peter Petrelli, Ted Sprague. Never saved, never
 * hurt, no will of their own: the scene moves them ({@link #walkTo}, {@link #face}), poses them ({@link #pose(Pose)})
 * and puts words in their mouths ({@link #say}). Their look comes from their {@link Role}, which every client sees.
 */
public final class StoryActorEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(StoryActorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(StoryActorEntity.class, EntityDataSerializers.INT);
    /** Whose skin a {@link Role#TRAVELER} wears: the player it is a double of. */
    private static final EntityDataAccessor<java.util.Optional<java.util.UUID>> PLAYER =
            SynchedEntityData.defineId(StoryActorEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    public enum Role {
        NOAH("Noah Bennet", ChatFormatting.GRAY), CLAIRE("Claire Bennet", ChatFormatting.GOLD),
        PETER("Peter Petrelli", ChatFormatting.DARK_AQUA), TED("Ted Sprague", ChatFormatting.RED),
        SYLAR("Sylar", ChatFormatting.DARK_RED),
        /** The vision's own time traveler, come back for Peter: a player's double, their skin and their name. */
        TRAVELER("Time Traveler", ChatFormatting.LIGHT_PURPLE),
        /** The Last Day's neighbour at the City Market, his wife and their little girl ({@code story/prologue/LastDayFamily}). */
        GUYNORMAN("Guynorman", ChatFormatting.GREEN), THERESA("Theresa", ChatFormatting.GREEN),
        /** Peter after the fight: soot and blood (the Last Day's ending). */
        PETER_WORN("Peter Petrelli", ChatFormatting.DARK_AQUA),
        /** Claire in her own clothes, once she has a home to change in (CompanionEntity.changed): at the End (endgame/Reckoning). */
        CLAIRE_REFUGE("Claire Bennet", ChatFormatting.GOLD),
        /** Peter as he lands from the way back: the Last Day's clothes, torn and bandaged where the sword went in. */
        PETER_BANDAGED("Peter Petrelli", ChatFormatting.DARK_AQUA),
        /** Peter in what he changes into at home, still bandaged: he faces Sylar at the End in it (endgame/Reckoning). */
        PETER_MENDING("Peter Petrelli", ChatFormatting.DARK_AQUA),
        /** Volume Two, Chapter One (reborn/): Guynorman's daughter, and Peter forty-one years on, who keeps the general store. */
        LILY("Lily", ChatFormatting.YELLOW), PETER_OLD("Peter", ChatFormatting.DARK_AQUA),
        /** Lily once she has thrown somebody her scarf (reborn/IronDoor). */
        LILY_BARE("Lily", ChatFormatting.YELLOW),
        /** Claire as the hole lets go of her, forty-one years late: soot, a torn sleeve, and a hand that won't stop bleeding (reborn/ClaireBack). */
        CLAIRE_FALLEN("Claire", ChatFormatting.GOLD),
        /** Her after supper in the barn (reborn/Mending): washed, the sleeve pushed up, and the first scar she has had. */
        CLAIRE_MENDED("Claire", ChatFormatting.GOLD),
        /** Hugh, off the railway, one of the lighthouse's nine; and his girl, who was on the 9:14 (reborn/NineFifteen). */
        HUGH("Hugh", ChatFormatting.BLUE), NELL("Nell", ChatFormatting.YELLOW);

        public final String display;
        public final ChatFormatting color;
        Role(String display, ChatFormatting color) { this.display = display; this.color = color; }
    }

    /**
     * IDLE stands; PLEAD reaches out with both hands; SHOVE pushes both palms forward; AIM raises a straight right arm;
     * REACH holds someone by the shoulders; KNEEL is down on one knee, doubled over; GLOW is Ted's: arms out, shaking;
     * HAND_ON_GLASS lays one palm flat in front of him. In the air: HOVER holds still with the legs hanging; FLY lies along
     * the line of flight, fist first; STRIKE throws a hand out at someone (a punch, a bolt, a telekinetic grip); TUMBLE is
     * thrown end over end. WATCH lifts the left wrist to the chest and looks down at it, as at a watch (Closed Loop's
     * double, checking the time before it goes back). SEALED is shut in a stasis pod: both palms flat on the glass in front, low
     * enough that the hands stay inside it.
     */
    public enum Pose {
        IDLE, PLEAD, SHOVE, AIM, REACH, KNEEL, GLOW, HAND_ON_GLASS, HOVER, FLY, STRIKE, TUMBLE, WATCH, SEALED,
        /**
         * WAVE says hello with a raised hand; TALK turns the hands over in conversation; STARTLE flinches at a blow felt
         * through the floor; POINT points along the look; PINNED lies on the back under rubble, pushing and reaching; DEAD
         * lies still; CRY sits in the road, face in the hands, sobbing; CLING holds on round someone's neck. In a fight:
         * WIND is the wind-up before a STRIKE; GRIP holds something across the sky by power; THROW flings it; BOLT drives
         * lightning out of both palms; HIT is a blow taken; SLAM hammers down with both fists; CRATER lies spread where he
         * was smashed into the road; RISE is lifted out of it.
         */
        WAVE, TALK, STARTLE, POINT, PINNED, DEAD, CRY, CLING, WIND, GRIP, THROW, BOLT, HIT, SLAM, CRATER, RISE,
        /**
         * The Last Day's ending (story/prologue/LastDayFinale): HOLD_BACK is Peter on one knee, both hands up against the
         * blast; STAND_UP is him getting up off the knee, spent; STAGGER is him stumbling for the breach, one hand out;
         * IMPALED is the blade going in; LIMP is him hanging off it. STAB is Sylar's thrust and SWORD_LIFT him lifting Peter
         * on the sword. RUN is running; PULLED_BACK and SCREAM are Claire straining toward the breach in Noah's arms,
         * RESTRAIN is Noah holding her. SURGE is Ted's last six seconds in the film: up off his knees, staggering open,
         * folded round the light, and thrown open as he goes.
         */
        HOLD_BACK, STAND_UP, STAGGER, IMPALED, LIMP, STAB, SWORD_LIFT, RUN, SCREAM, PULLED_BACK, RESTRAIN, SURGE,
        /**
         * Sylar's death (endgame/Reckoning): DEFY stands over him squared up, fists down; ACCUSE throws an arm out at him and
         * lets it fall again. In the black hole's pull: BRACE leans against it with both hands out; HOLD_ON is Peter hauling
         * back on Claire's arm with his heels dug in, and HELD is Claire at the end of it, stretched out in the air feet
         * first toward the hole; CRY_OUT is him as her hand goes, thrown back and then after her with the scream; LEAP is
         * him in the air after her, head first.
         */
        DEFY, ACCUSE, BRACE, HOLD_ON, HELD, CRY_OUT, LEAP,
        /**
         * The butterfly effect (time/wayback/WayBackButterfly): VANISH looks down at both hands as they go; LAUGH is
         * Sylar thrown back laughing, then leaning in to say what is so funny.
         */
        VANISH, LAUGH,
        /** After HOLD_ON, his power torn out of him: LOSING is Peter going down on one knee, still hanging on to her arm. */
        LOSING,
        /**
         * Sylar steps into the stopped second (time/wayback/WayBackWake), each the whole film long on its clock: WAKES is him
         * from the held thrust to the sword up between him and everyone; RELEASED is Peter sliding off the blade to the road.
         */
        WAKES, RELEASED,
        /** After CRY_OUT, her out of his reach: CALL is Peter round to whoever can stop time, one arm up at her and the other out to them, shouting it. */
        CALL,
        /** Lifted clean off the ground in somebody's arms, one of theirs round that neck ({@code entity/client/Carried} lays them in it). */
        CARRIED,
        /** At a window no bigger than a face (reborn/IronDoor): the right palm up against the foot of it, looking out over the fingers. */
        AT_WINDOW,
        /** The button by the iron door: the left hand drawn back, driven flat onto it out at that side, and all her weight left on it. */
        PRESS,
        /**
         * Sylar's death again (endgame/GripGeometry): SEIZE is Peter's hand flung out at him, shut on him from across the
         * ground, and hauling him up off his feet; GRASP is him holding him there (his legs are the game's: he walks up to
         * him like it); CLENCH shuts it harder as he throws a line at him; STRAIN is both hands on it as it is torn open.
         * BLOWN is either of them thrown by the wave, onto their back, up on their elbows, and onto one knee, looking up.
         */
        SEIZE, GRASP, CLENCH, STRAIN, BLOWN,
        /**
         * The day the sun is struck (reborn/Girders): AWED is the hands coming down out of a flinch and forgotten, one of them on
         * its way to her mouth, face to the sky; UNSTEADY is the ground going from under both feet; REELS is backing off from
         * somebody on legs that won't hold, one hand to her head and the other out at them, and then standing there with both hands open.
         */
        AWED, UNSTEADY, REELS,
        /** In Sylar's hand with everyone else (endgame/UndoneGeometry): hung by the ribs off the ground, dragging at what isn't there. */
        SNARED,
        /**
         * Claire comes back (reborn/ClaireBack, reborn/Reunion): BAT is a branch over the shoulder in both hands, ready to be swung;
         * HAND is her own cut hand held up by the wrist and looked at. Peter in his shop: WINDS winds string, hand over hand; DROPS is
         * what he had in them let go of, and nothing else moving; WEEPS is a hand over his eyes, on his feet; EMBRACE is both arms round
         * her and IN_ARMS hers round his neck; GIVES is her arm held out to him, and TAKES her hand turned over in both of his.
         */
        BAT, HAND, WINDS, DROPS, WEEPS, EMBRACE, IN_ARMS, GIVES, TAKES,
        /**
         * Guynorman, told about Lily (reborn/Supper): GLANCES is his hands closing on each other while he looks at something he
         * shouldn't; LEANS is both of them flat on the table and his head down between his shoulders; SWEEPS clears the table with
         * the whole of him, roars, and is left hanging on the edge of it.
         */
        GLANCES, LEANS, SWEEPS,
        /**
         * At a table (reborn/Supper), on a chair with their knees bent: AT_TABLE has both forearms on it; TELLS is a story with both
         * hands in it; LAUGHS is thrown back by one; PORES is bent over something small in pieces; DOZES is asleep on folded arms.
         * On their feet at one: BENDS is over that same small thing, helping; LAYS sets a bowl down at somebody's place, and then
         * looks up. LEFT is sat there afterwards: the scarf in one hand, the other put out a candle, and then a look round behind.
         */
        AT_TABLE, TELLS, LAUGHS, PORES, DOZES, BENDS, LAYS, LEFT,
        /**
         * Sylar's death once more: AGHAST is back a step from whoever came back to undo it, a hand out at them for it, and then to
         * his own head (endgame/PartingGeometry). BUFFETED is up off the knee into what is coming off him, a forearm over the eyes, and thrown
         * back by each wave of it; GASPS is both hands over the mouth at what he has turned into, and nearly a word (endgame/GripGeometry).
         */
        AGHAST, BUFFETED, GASPS,
        /**
         * Supper in Peter's barn (reborn/Mending): FLOOR is sat on it, hands in the lap; TENDS the same with both of them out before
         * her on something; BETWEEN has an arm out to somebody on either side; CURLED is asleep in an armchair with the head gone to one side.
         */
        FLOOR, TENDS, BETWEEN, CURLED,
        /**
         * Outside the tunnel (reborn/NineFifteen). WAITS is somebody with one hand in the other, who has stood there a long time; UNCAPS gets his cap off,
         * and has it in both hands before him; ANSWERS puts the other hand up to somebody who waves. LOW is on one knee with both arms out for
         * somebody small, and HOLDS_HER is her in them. HAND_UP is a child's arm straight up, in the middle of a wave; WAVES_ON is the rest of that wave, and
         * the hand coming down; ROUND_HIM is hers round his neck.
         */
        WAITS, UNCAPS, ANSWERS, LOW, HOLDS_HER, HAND_UP, WAVES_ON, ROUND_HIM
    }

    /** From this near, in blocks, whoever is walking goes straight to where they are sent. */
    private static final double LAST_STEP = 1.6;

    private Vec3 walkTarget;
    private double walkSpeed = 0.5;
    private net.minecraft.world.entity.Display.TextDisplay bubble;
    private int bubbleUntil;

    public StoryActorEntity(EntityType<? extends StoryActorEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        setInvulnerable(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .3)
                .add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    /** Puts a new actor in the world, facing {@code yaw}, tagged so the scene that made it can find and remove it. */
    public static StoryActorEntity spawn(ServerLevel level, Role role, Vec3 at, float yaw, String tag) {
        StoryActorEntity actor = ModEntities.STORY_ACTOR.get().create(level);
        if (actor == null) return null;
        actor.role(role);
        actor.moveTo(at.x, at.y, at.z, yaw, 0);
        actor.setYHeadRot(yaw);
        actor.setYBodyRot(yaw);
        actor.addTag(tag);
        actor.addTag(TAG);
        return level.addFreshEntity(actor) ? actor : null;
    }

    /** On every actor, whatever scene made it. */
    public static final String TAG = "heroesevolved_story_actor";

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLE, 0);
        builder.define(POSE, 0);
        builder.define(PLAYER, java.util.Optional.empty());
    }

    @Override protected void registerGoals() { }

    /** From now on it opens the doors on its way, and shuts them behind it (somebody at home in a town). */
    public StoryActorEntity opensDoors() {
        if (getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
            ground.setCanPassDoors(true);
            goalSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.OpenDoorGoal(this, true));
        }
        return this;
    }

    public Role role() { return Role.values()[Math.clamp(entityData.get(ROLE), 0, Role.values().length - 1)]; }
    public void role(Role role) {
        entityData.set(ROLE, role.ordinal());
        setCustomName(Component.literal(role.display));
        // Noah's glasses are a real pair on his face (the head item layer draws them), not pixels on his skin.
        setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, role == Role.NOAH
                ? new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HORN_RIMMED_GLASSES.get())
                : net.minecraft.world.item.ItemStack.EMPTY);
        setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 0);
    }

    /**
     * Makes this actor a double of {@code player}: their skin (looked up by each client) and their name, shown over the
     * head and used when it speaks. For {@link Role#TRAVELER}.
     */
    public void doubleOf(java.util.UUID player, String name) {
        entityData.set(PLAYER, java.util.Optional.of(player));
        setCustomName(Component.literal(name));
        setCustomNameVisible(true);
    }

    /**
     * A film's client-made double that shows no name over its head (the Last Day's strangers who take Peter). Never saved
     * or synced: set only on stand-ins a client makes for itself.
     */
    public boolean unnamed;

    /** The player this actor is a double of, if any. */
    public java.util.Optional<java.util.UUID> doubleOf() { return entityData.get(PLAYER); }

    /** The name it goes by in chat and over its head: a double's own name, otherwise its role's. */
    public String displayName() {
        return role() == Role.TRAVELER && getCustomName() != null ? getCustomName().getString() : role().display;
    }

    public Pose pose() { return Pose.values()[Math.clamp(entityData.get(POSE), 0, Pose.values().length - 1)]; }
    public void pose(Pose pose) { entityData.set(POSE, pose.ordinal()); }

    /**
     * On the client, for the body's motion ({@link ActorMotion}): the pose being drawn and the tick it began, and the one
     * before it with how far into it the actor was, so the renderer blends from one to the other.
     */
    public Pose shownPose = Pose.IDLE, previousPose = Pose.IDLE;
    /** Only drawn, in a film: a hand has hold of the right arm, and the film draws that arm itself. */
    public boolean armHeld;
    /** Only drawn, of Hugh's cap: on his head, in his hand, or somewhere else ({@code entity/client/HughsCap}). */
    public enum Cap { ON, IN_HAND, OFF }
    public Cap cap = Cap.ON;
    public float poseSince = -1000, previousAge;

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!POSE.equals(key) || !level().isClientSide) return;
        Pose now = pose();
        if (now == shownPose) return;
        previousAge = poseSince < -999 ? 0 : tickCount - poseSince;
        previousPose = shownPose;
        shownPose = now;
        poseSince = tickCount;
    }

    /** Ticks since the pose being drawn began. */
    public float poseAge(float partial) { return poseSince < -999 ? 1000 : tickCount + partial - poseSince; }

    /** Walks to {@code at} on the ground, at a walk ({@code 0.5}) or a hurry ({@code 0.8}). */
    public void walkTo(Vec3 at, double speed) {
        walkTarget = at;
        walkSpeed = speed;
        getNavigation().moveTo(at.x, at.y, at.z, speed);
    }

    public boolean arrived() { return walkTarget == null || position().distanceToSqr(walkTarget) < 0.5; }

    /** Stands where it is, and forgets where it was going: a path that is only stopped is asked for again half a second later. */
    public void halt() {
        walkTarget = null;
        getNavigation().stop();
    }

    /**
     * In the air, at {@code at}: the scene moves a flying actor every tick along its own path (SkyFight), and the actor
     * turns to its line of flight (pitch included, which the renderer leans into) or, if barely moving, to {@code look}.
     */
    public void glide(Vec3 at, Vec3 look) {
        Vec3 step = at.subtract(position());
        setNoGravity(true);
        noPhysics = true;
        walkTarget = null;
        getNavigation().stop();
        setPos(at);
        setDeltaMovement(Vec3.ZERO);
        fallDistance = 0;
        Vec3 aim = step.lengthSqr() > 0.04 ? step : look == null ? null : look.subtract(at);
        if (aim == null || aim.lengthSqr() < 1e-6) return;
        float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance()));
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
        setXRot(step.lengthSqr() > 0.04 ? pitch : 0);
    }

    /**
     * Held where the scene has it, turned exactly {@code yaw} and {@code pitch} whichever way it is being moved (the black
     * hole's pull carries someone feet first: a {@link #glide} would turn them to their line of flight).
     */
    public void hang(Vec3 at, float yaw, float pitch) {
        glide(at, null);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        setXRot(pitch);
    }

    /** Back on the ground after flying: gravity again, and upright. */
    public void land() {
        setNoGravity(false);
        noPhysics = false;
        setXRot(0);
    }

    /** Seen from far off: the sky fight is watched from the far end of the avenue (time/intro/SkyFight). */
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 256 * 256; }

    /** Turns body and head toward {@code at} at once. */
    public void face(Vec3 at) {
        Vec3 d = at.subtract(position());
        float yaw = (float) (Math.toDegrees(Math.atan2(-d.x, d.z)));
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        getLookControl().setLookAt(at.x, at.y, at.z, 60, 60);
    }

    /** Turns to whoever stands at {@code feet}, and looks them in the eye: {@link #face} at somebody's position looks at their shoes, and near to them shows the lens nothing but hair. */
    public void meet(Vec3 feet) { face(feet.add(0, 1.55, 0)); }

    /** Puts the actor exactly here, as when someone is pushed into a pod. */
    public void place(Vec3 at, float yaw) {
        getNavigation().stop();
        walkTarget = null;
        teleportTo(at.x, at.y, at.z);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /**
     * Speaks a line to {@code listeners}, in their dialogue box (story/dialogue/Speech: no character speaks in chat any
     * more). {@code shout} makes it bold and red, and the box jolts. For a line said in the background (mid-fight, across
     * a crowd), {@link #aside}.
     */
    public void say(String line, boolean shout, Collection<ServerPlayer> listeners, String bubbleTag) {
        com.jayptucker.heroesevolved.story.dialogue.Speech.say(this, speakerName(), voice(), line, shout, listeners);
    }

    /** A line said in the background (a taunt mid-fight, a cry across the street): in chat, as {@code <Name> line}. */
    public void aside(String line, Collection<ServerPlayer> listeners) {
        com.jayptucker.heroesevolved.story.dialogue.Speech.aside(speakerName(), line, listeners);
    }

    /** The name over the dialogue box and before a line in chat, in the role's colour. */
    public Component speakerName() { return Component.literal(displayName()).withStyle(role().color); }

    /** The pitch of the box's typing blips for this role, in hundredths (as each scene's own conversations use). */
    public int voice() { return voice(role()); }
    public static int voice(Role role) {
        return switch (role) {
            case NOAH -> 80;
            case CLAIRE, CLAIRE_REFUGE, CLAIRE_FALLEN, CLAIRE_MENDED -> 112;
            case PETER, PETER_WORN, PETER_BANDAGED, PETER_MENDING -> 95;
            case TED -> 70;
            case SYLAR -> 70;
            case GUYNORMAN -> 82;
            case THERESA -> 108;
            case TRAVELER -> 100;
            case LILY, LILY_BARE -> 118;
            case PETER_OLD, HUGH -> 88;
            case NELL -> 138;
        };
    }

    @Override public void remove(RemovalReason reason) {
        if (bubble != null) bubble.discard();
        super.remove(reason);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        // Lying down (under rubble, dead, in a pod's sleep), the head stays in line with the body: a head turned to look at
        // someone would twist round on the neck of a body laid flat.
        if (getPose() == net.minecraft.world.entity.Pose.SLEEPING) {
            setYHeadRot(yBodyRot);
            setXRot(0);
        }
        if (bubble != null && (tickCount >= bubbleUntil || bubble.isRemoved())) { bubble.discard(); bubble = null; }
        if (walkTarget == null) return;
        if (arrived()) { getNavigation().stop(); walkTarget = null; return; }
        if (!getNavigation().isDone()) return;
        // The game's own path counts the next block as there, and ends up to a block and a half short: the last step is walked straight.
        if (walkTarget.subtract(position()).horizontalDistanceSqr() < LAST_STEP * LAST_STEP && Math.abs(walkTarget.y - getY()) < 1.2) getMoveControl().setWantedPosition(walkTarget.x, walkTarget.y, walkTarget.z, walkSpeed);
        // A path can be dropped when a door shuts or a player stands in the way: ask again.
        else if (tickCount % 10 == 0) getNavigation().moveTo(walkTarget.x, walkTarget.y, walkTarget.z, walkSpeed);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source)) return super.hurt(source, amount);
        // A Vibe vision's double: the blow tears the viber back into their body, and lands there.
        if (!level().isClientSide) com.jayptucker.heroesevolved.vibe.VibeVisions.struck(this, source, amount);
        return false;
    }

    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) { }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean shouldShowName() { return role() == Role.TRAVELER; }
    @Override public boolean isAlliedTo(Entity other) { return other instanceof Player || super.isAlliedTo(other); }
}
