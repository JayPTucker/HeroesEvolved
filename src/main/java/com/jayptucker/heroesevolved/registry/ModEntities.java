package com.jayptucker.heroesevolved.registry;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.entity.CarryAnchorEntity;
import com.jayptucker.heroesevolved.entity.QuakeDebrisEntity;
import com.jayptucker.heroesevolved.entity.TemporalGhostBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers server entities that also have dedicated client renderers. */
public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, HeroesEvolved.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<CarryAnchorEntity>>
            CARRY_ANCHOR = ENTITY_TYPES.register("carry_anchor", id ->
                    EntityType.Builder.<CarryAnchorEntity>of(
                                    CarryAnchorEntity::new,
                                    MobCategory.MISC
                            )
                            .sized(0.01F, 0.01F)
                            .noSummon()
                            .noSave()
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build(id.toString())
            );

    public static final DeferredHolder<
            EntityType<?>, EntityType<TemporalGhostBlockEntity>>
            TEMPORAL_GHOST_BLOCK = ENTITY_TYPES.register(
                    "temporal_ghost_block", id ->
                            EntityType.Builder.<TemporalGhostBlockEntity>of(
                                            TemporalGhostBlockEntity::new,
                                            MobCategory.MISC
                                    )
                                    .sized(1.0F, 1.0F)
                                    .noSummon()
                                    .noSave()
                                    .clientTrackingRange(64)
                                    .updateInterval(1)
                                    .build(id.toString())
            );

    /** One thing a Heavyweight has hold of, or has thrown (heavyweight/Load). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.entity.HeftEntity>> HEFT =
            ENTITY_TYPES.register("heft", id -> EntityType.Builder.<com.jayptucker.heroesevolved.entity.HeftEntity>of(
                    com.jayptucker.heroesevolved.entity.HeftEntity::new, MobCategory.MISC)
                    .sized(.8F, .8F).noSummon().noSave().clientTrackingRange(96).updateInterval(1).build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<QuakeDebrisEntity>>
            QUAKE_DEBRIS = ENTITY_TYPES.register("quake_debris", id ->
                    EntityType.Builder.<QuakeDebrisEntity>of(
                                    QuakeDebrisEntity::new,
                                    MobCategory.MISC
                            )
                            .sized(0.5F, 0.5F)
                            .noSummon()
                            .noSave()
                            .clientTrackingRange(64)
                            // Clients simulate the arc themselves; occasional
                            // corrections are enough.
                            .updateInterval(10)
                            .build(id.toString())
            );

    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.wither.RiftWitherEntity>> RIFT_WITHER =
            ENTITY_TYPES.register("rift_wither", id -> EntityType.Builder.<com.jayptucker.heroesevolved.wither.RiftWitherEntity>of(
                    com.jayptucker.heroesevolved.wither.RiftWitherEntity::new, MobCategory.MISC)
                    .sized(4.6F, 5F).noSave().noSummon().clientTrackingRange(128).updateInterval(1).build(id.toString()));
    /** A Hunger Heart in one of the Ossuary's pylons: the Wither's ward and its feeding anchors. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.wither.HungerHeart>> HUNGER_HEART =
            ENTITY_TYPES.register("hunger_heart", id -> EntityType.Builder.<com.jayptucker.heroesevolved.wither.HungerHeart>of(
                    com.jayptucker.heroesevolved.wither.HungerHeart::new, MobCategory.MISC)
                    .sized(1.1F, 1.5F).noSave().noSummon().fireImmune().clientTrackingRange(128).updateInterval(2).build(id.toString()));
    /** The brass spool Claire's thread runs through in the Ossuary (wither/ClaireSpool): a lock that cuts the drink. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.wither.ClaireSpool>> CLAIRE_SPOOL =
            ENTITY_TYPES.register("claire_spool", id -> EntityType.Builder.<com.jayptucker.heroesevolved.wither.ClaireSpool>of(
                    com.jayptucker.heroesevolved.wither.ClaireSpool::new, MobCategory.MISC)
                    .sized(1.1F, 1.2F).noSave().noSummon().fireImmune().clientTrackingRange(128).updateInterval(2).build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.wither.RiftSkull>> RIFT_SKULL =
            ENTITY_TYPES.register("rift_skull", id -> EntityType.Builder.<com.jayptucker.heroesevolved.wither.RiftSkull>of(
                    com.jayptucker.heroesevolved.wither.RiftSkull::new, MobCategory.MISC)
                    .sized(.3125F, .3125F).noSave().noSummon().clientTrackingRange(128).updateInterval(1).build(id.toString()));

    /**
     * A meteor's body in the sky ({@code meteor/Meteors} places it on its path every tick and keeps its health): what blows
     * strike. Never saved; drawn by the meteor's art. Its size follows the rock that is left.
     */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.meteor.MeteorEntity>> METEOR =
            ENTITY_TYPES.register("meteor", id -> EntityType.Builder.<com.jayptucker.heroesevolved.meteor.MeteorEntity>of(
                    com.jayptucker.heroesevolved.meteor.MeteorEntity::new, MobCategory.MISC)
                    .sized(2.3F, 2.3F).noSave().noSummon().fireImmune().clientTrackingRange(16).updateInterval(1).build(id.toString()));

    /** A Seal Knot at a grounding altar: the Living Seal's ward and its feeding anchors. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.endgame.SealKnot>> SEAL_KNOT =
            ENTITY_TYPES.register("seal_knot", id -> EntityType.Builder.<com.jayptucker.heroesevolved.endgame.SealKnot>of(
                    com.jayptucker.heroesevolved.endgame.SealKnot::new, MobCategory.MISC)
                    .sized(1.2F, 1.2F).noSave().noSummon().fireImmune().clientTrackingRange(160).updateInterval(2).build(id.toString()));
    /** The Endborn (dungeon/EndbornEntity): half enderman, half somebody. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.dungeon.EndbornEntity>> ENDBORN =
            ENTITY_TYPES.register("endborn", id -> EntityType.Builder.<com.jayptucker.heroesevolved.dungeon.EndbornEntity>of(
                    com.jayptucker.heroesevolved.dungeon.EndbornEntity::new, MobCategory.MONSTER)
                    .sized(.6F, 2.8F).eyeHeight(2.5F).clientTrackingRange(80).updateInterval(2).build(id.toString()));
    /** The Sealbound (endgame/SealboundEntity): the endermen that hold up the domes over the End's two linked crystals. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.endgame.SealboundEntity>> SEALBOUND =
            ENTITY_TYPES.register("sealbound", id -> EntityType.Builder.<com.jayptucker.heroesevolved.endgame.SealboundEntity>of(
                    com.jayptucker.heroesevolved.endgame.SealboundEntity::new, MobCategory.MONSTER)
                    .sized(.6F, 2.8F).eyeHeight(2.5F).noSave().noSummon().fireImmune().clientTrackingRange(128).updateInterval(2).build(id.toString()));
    /** The Navigator, the freighter's keeper, and the coils that feed her. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.dungeon.NavigatorEntity>> NAVIGATOR =
            ENTITY_TYPES.register("navigator", id -> EntityType.Builder.<com.jayptucker.heroesevolved.dungeon.NavigatorEntity>of(
                    com.jayptucker.heroesevolved.dungeon.NavigatorEntity::new, MobCategory.MONSTER)
                    .sized(.8F, 2.9F).eyeHeight(2.6F).noSave().noSummon().fireImmune().clientTrackingRange(128).updateInterval(1).build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.dungeon.CoilEntity>> FREIGHTER_COIL =
            ENTITY_TYPES.register("freighter_coil", id -> EntityType.Builder.<com.jayptucker.heroesevolved.dungeon.CoilEntity>of(
                    com.jayptucker.heroesevolved.dungeon.CoilEntity::new, MobCategory.MISC)
                    .sized(1.2F, 2.2F).noSave().noSummon().fireImmune().clientTrackingRange(128).updateInterval(2).build(id.toString()));
    /** The lighthouse's mirrors, and the rusted plates over its cellar floors. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.dungeon.MirrorEntity>> LIGHTHOUSE_MIRROR =
            ENTITY_TYPES.register("lighthouse_mirror", id -> EntityType.Builder.<com.jayptucker.heroesevolved.dungeon.MirrorEntity>of(
                    com.jayptucker.heroesevolved.dungeon.MirrorEntity::new, MobCategory.MISC)
                    .sized(1.3F, 2.3F).noSave().noSummon().fireImmune().clientTrackingRange(128).updateInterval(2).build(id.toString()));
    /** The levers by the line of the 9:14 (signal/SignalLever), drawn by TunnelArt. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.signal.SignalLever>> SIGNAL_LEVER =
            ENTITY_TYPES.register("signal_lever", id -> EntityType.Builder.<com.jayptucker.heroesevolved.signal.SignalLever>of(
                    com.jayptucker.heroesevolved.signal.SignalLever::new, MobCategory.MISC)
                    .sized(.9F, 1.7F).noSave().noSummon().fireImmune().clientTrackingRange(128).updateInterval(2).build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.reborn.SeamEntity>> ENDBORN_SEAM =
            ENTITY_TYPES.register("endborn_seam", id -> EntityType.Builder.<com.jayptucker.heroesevolved.reborn.SeamEntity>of(
                    com.jayptucker.heroesevolved.reborn.SeamEntity::new, MobCategory.MISC)
                    .sized(1.5F, 3.2F).noSave().noSummon().fireImmune().clientTrackingRange(128).updateInterval(2).build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.endgame.EndBolt>> END_BOLT =
            ENTITY_TYPES.register("end_bolt", id -> EntityType.Builder.<com.jayptucker.heroesevolved.endgame.EndBolt>of(
                    com.jayptucker.heroesevolved.endgame.EndBolt::new, MobCategory.MISC)
                    .sized(.4F,.4F).noSave().noSummon().clientTrackingRange(160).updateInterval(1).build(id.toString()));
    /** The Living Seal's brood (December 2026): a small Dragon that spits breath (entity/client/RiftwingRenderer). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.endgame.Riftwing>> RIFTWING =
            ENTITY_TYPES.register("riftwing", id -> EntityType.Builder.<com.jayptucker.heroesevolved.endgame.Riftwing>of(
                    com.jayptucker.heroesevolved.endgame.Riftwing::new, MobCategory.MONSTER)
                    .sized(1.4F, .6F).noSave().noSummon().clientTrackingRange(160).updateInterval(1).build(id.toString()));
    /** A Riftwing's glob of breath: a Starfall shard's body (EndBolt) in its own type, drawn by RiftwingArt. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.endgame.EndBolt>> RIFT_GLOB =
            ENTITY_TYPES.register("rift_glob", id -> EntityType.Builder.<com.jayptucker.heroesevolved.endgame.EndBolt>of(
                    com.jayptucker.heroesevolved.endgame.EndBolt::new, MobCategory.MISC)
                    .sized(.5F,.5F).noSave().noSummon().clientTrackingRange(160).updateInterval(1).build(id.toString()));
    private ModEntities() {
    }

    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.story.sylar.SylarEntity>> SYLAR =
            ENTITY_TYPES.register("sylar", id -> EntityType.Builder.<com.jayptucker.heroesevolved.story.sylar.SylarEntity>of(
                    com.jayptucker.heroesevolved.story.sylar.SylarEntity::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).noSave().noSummon().clientTrackingRange(96).updateInterval(2).build(id.toString()));

    /**
     * Sylar's clockwork (story/sylar/ClockworkCharge): the Ultimatum's bomb in a village, or the collar on its hostage.
     * Never saved; drawn by ChargeArt.
     */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.story.sylar.ClockworkCharge>> CLOCKWORK_CHARGE =
            ENTITY_TYPES.register("clockwork_charge", id -> EntityType.Builder.<com.jayptucker.heroesevolved.story.sylar.ClockworkCharge>of(
                    com.jayptucker.heroesevolved.story.sylar.ClockworkCharge::new, MobCategory.MISC)
                    .sized(.5F, .45F).noSave().noSummon().clientTrackingRange(10).updateInterval(2).build(id.toString()));

    /** Company agents: guards with tranquilizer rifles, and the Suppressor. Summonable for testing and building scenes. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.company.CompanyAgentEntity>> COMPANY_AGENT =
            ENTITY_TYPES.register("company_agent", id -> EntityType.Builder.<com.jayptucker.heroesevolved.company.CompanyAgentEntity>of(
                    com.jayptucker.heroesevolved.company.CompanyAgentEntity::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).clientTrackingRange(64).updateInterval(2).build(id.toString()));

    /**
     * The Company's eyes (company/CompanyDrone): a drone an operation flies over a village, a convoy's road or a house it
     * raids. Never saved; drawn by CompanyArt. Summonable for building scenes (it hovers where it appears).
     */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.company.CompanyDrone>> COMPANY_DRONE =
            ENTITY_TYPES.register("company_drone", id -> EntityType.Builder.<com.jayptucker.heroesevolved.company.CompanyDrone>of(
                    com.jayptucker.heroesevolved.company.CompanyDrone::new, MobCategory.MISC)
                    .sized(.9F, .4F).noSave().clientTrackingRange(10).updateInterval(1).build(id.toString()));

    /** Noah, Claire, Peter and Ted, as scenes move them (story/actor). Never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.story.actor.StoryActorEntity>> STORY_ACTOR =
            ENTITY_TYPES.register("story_actor", id -> EntityType.Builder.<com.jayptucker.heroesevolved.story.actor.StoryActorEntity>of(
                    com.jayptucker.heroesevolved.story.actor.StoryActorEntity::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).noSave().noSummon().clientTrackingRange(128).updateInterval(1).build(id.toString()));

    /** Peter (and later Claire) at home, after the way back (story/companion/CompanionEntity). Saved, one per world. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.story.companion.CompanionEntity>> COMPANION =
            ENTITY_TYPES.register("companion", id -> EntityType.Builder.<com.jayptucker.heroesevolved.story.companion.CompanionEntity>of(
                    com.jayptucker.heroesevolved.story.companion.CompanionEntity::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).eyeHeight(1.62F).noSummon().clientTrackingRange(10).updateInterval(2).build(id.toString()));

    /** Odessa's people (story/actor/CivilianEntity): the crowd, the trapped, the sheltered and the sleepers in the pods. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.story.actor.CivilianEntity>> CIVILIAN =
            ENTITY_TYPES.register("civilian", id -> EntityType.Builder.<com.jayptucker.heroesevolved.story.actor.CivilianEntity>of(
                    com.jayptucker.heroesevolved.story.actor.CivilianEntity::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).eyeHeight(1.62F).noSummon().clientTrackingRange(10).updateInterval(2).build(id.toString()));

    /** The police of a town of the new world (town/PoliceOfficerEntity): two at each station. Saved; summonable. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.town.PoliceOfficerEntity>> POLICE_OFFICER =
            ENTITY_TYPES.register("police_officer", id -> EntityType.Builder.<com.jayptucker.heroesevolved.town.PoliceOfficerEntity>of(
                    com.jayptucker.heroesevolved.town.PoliceOfficerEntity::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10).updateInterval(2).build(id.toString()));

    /** The Director of the Bureau of Meridian Survey, and the mirrors that come up round him (turning/NoonFight). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.turning.DirectorEntity>> DIRECTOR =
            ENTITY_TYPES.register("director", id -> EntityType.Builder.<com.jayptucker.heroesevolved.turning.DirectorEntity>of(
                    com.jayptucker.heroesevolved.turning.DirectorEntity::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).eyeHeight(1.62F).noSave().noSummon().fireImmune().clientTrackingRange(96).updateInterval(2).build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.turning.NoonMirror>> NOON_MIRROR =
            ENTITY_TYPES.register("noon_mirror", id -> EntityType.Builder.<com.jayptucker.heroesevolved.turning.NoonMirror>of(
                    com.jayptucker.heroesevolved.turning.NoonMirror::new, MobCategory.MISC)
                    .sized(1.8F, 3.2F).noSave().noSummon().fireImmune().clientTrackingRange(96).updateInterval(4).build(id.toString()));

    /** Guynorman as the arm has him, and whatever of his can be struck by itself (guynorman/GuyFight). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.guynorman.GuyEntity>> GUYNORMAN =
            ENTITY_TYPES.register("guynorman", id -> EntityType.Builder.<com.jayptucker.heroesevolved.guynorman.GuyEntity>of(
                    com.jayptucker.heroesevolved.guynorman.GuyEntity::new, MobCategory.MISC)
                    .sized(2.8F, 5.2F).eyeHeight(4.3F).noSave().noSummon().fireImmune().clientTrackingRange(96).updateInterval(1).build(id.toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.guynorman.GuyPiece>> GUYNORMAN_PIECE =
            ENTITY_TYPES.register("guynorman_piece", id -> EntityType.Builder.<com.jayptucker.heroesevolved.guynorman.GuyPiece>of(
                    com.jayptucker.heroesevolved.guynorman.GuyPiece::new, MobCategory.MISC)
                    .sized(1.7F, 1.9F).noSave().noSummon().fireImmune().clientTrackingRange(96).updateInterval(1).build(id.toString()));

    /** The keeper of the lighthouse with no sea (keeper/KeeperFight). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.keeper.KeeperEntity>> LIGHTHOUSE_KEEPER =
            ENTITY_TYPES.register("lighthouse_keeper", id -> EntityType.Builder.<com.jayptucker.heroesevolved.keeper.KeeperEntity>of(
                    com.jayptucker.heroesevolved.keeper.KeeperEntity::new, MobCategory.MISC)
                    .sized(1.2F, 3.6F).eyeHeight(3.2F).noSave().noSummon().fireImmune().clientTrackingRange(96).updateInterval(1).build(id.toString()));
    /** One blow of the Signalman's, hanging in the red (signal/HangingBlow), drawn by SignalmanArt. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.signal.HangingBlow>> SIGNAL_BLOW =
            ENTITY_TYPES.register("signal_blow", id -> EntityType.Builder.<com.jayptucker.heroesevolved.signal.HangingBlow>of(
                    com.jayptucker.heroesevolved.signal.HangingBlow::new, MobCategory.MISC)
                    .sized(1.3F, 1.3F).noSave().noSummon().fireImmune().clientTrackingRange(96).updateInterval(2).build(id.toString()));
    /** The Signalman of the 9:14 (signal/SignalFight). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.signal.SignalmanEntity>> SIGNALMAN =
            ENTITY_TYPES.register("signalman", id -> EntityType.Builder.<com.jayptucker.heroesevolved.signal.SignalmanEntity>of(
                    com.jayptucker.heroesevolved.signal.SignalmanEntity::new, MobCategory.MISC)
                    .sized(1.2F, 3.6F).eyeHeight(3.2F).noSave().noSummon().fireImmune().clientTrackingRange(128).updateInterval(1).build(id.toString()));

    /** The Bureau of Meridian Survey's guards at Noonday, in the new world (outpost/MeridianGuard). Saved; summonable. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.outpost.MeridianGuard>> MERIDIAN_GUARD =
            ENTITY_TYPES.register("meridian_guard", id -> EntityType.Builder.<com.jayptucker.heroesevolved.outpost.MeridianGuard>of(
                    com.jayptucker.heroesevolved.outpost.MeridianGuard::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10).updateInterval(2).build(id.toString()));

    /** The EMP grenade in flight (weapons/EmpGrenade): thrown, stuck where it lands, then a pulse. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.weapons.EmpGrenade.Thrown>> EMP_GRENADE =
            ENTITY_TYPES.register("emp_grenade", id -> EntityType.Builder.<com.jayptucker.heroesevolved.weapons.EmpGrenade.Thrown>of(
                    com.jayptucker.heroesevolved.weapons.EmpGrenade.Thrown::new, MobCategory.MISC)
                    .sized(.25F, .25F).clientTrackingRange(64).updateInterval(5).build(id.toString()));

    /** A thrown vial of the Shanti strain (formula/ShantiVialItem): it bursts on whatever it meets. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.formula.ShantiVialItem.Thrown>> SHANTI_STRAIN =
            ENTITY_TYPES.register("shanti_strain", id -> EntityType.Builder.<com.jayptucker.heroesevolved.formula.ShantiVialItem.Thrown>of(
                    com.jayptucker.heroesevolved.formula.ShantiVialItem.Thrown::new, MobCategory.MISC)
                    .sized(.25F, .25F).clientTrackingRange(4).updateInterval(10).build(id.toString()));

    /** Shapeshifting's Decoy: the empty shell left where its maker stood (shapeshift/ShapeDecoy). Never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.shapeshift.ShapeDecoy>> SHAPE_DECOY =
            ENTITY_TYPES.register("shape_decoy", id -> EntityType.Builder.<com.jayptucker.heroesevolved.shapeshift.ShapeDecoy>of(
                    com.jayptucker.heroesevolved.shapeshift.ShapeDecoy::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).noSave().noSummon().clientTrackingRange(64).updateInterval(2).build(id.toString()));

    /** What foes go for when they hunt a Redshift: the light they left on their road (redshift/LateLight). Never saved, never told to clients. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.redshift.LateLight>> LATE_LIGHT =
            ENTITY_TYPES.register("late_light", id -> EntityType.Builder.<com.jayptucker.heroesevolved.redshift.LateLight>of(
                    com.jayptucker.heroesevolved.redshift.LateLight::new, MobCategory.MISC)
                    .sized(.6F, 1.8F).noSave().noSummon().clientTrackingRange(0).updateInterval(40).build(id.toString()));

    /** A hero's golden statue by a village's bell (village/Statues, Trello #269): 1.5 times a player's size. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jayptucker.heroesevolved.village.HeroStatue>>
            HERO_STATUE = ENTITY_TYPES.register("hero_statue", id ->
                    EntityType.Builder.<com.jayptucker.heroesevolved.village.HeroStatue>of(
                                    com.jayptucker.heroesevolved.village.HeroStatue::new, MobCategory.MISC)
                            .sized(0.9F, 2.7F)
                            .noSummon()
                            .fireImmune()
                            .clientTrackingRange(10)
                            .updateInterval(20)
                            .build(id.toString()));

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
        modEventBus.addListener(ModEntities::registerAttributes);
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(RIFT_WITHER.get(), com.jayptucker.heroesevolved.wither.RiftWitherEntity.createAttributes().build());
        event.put(HUNGER_HEART.get(), com.jayptucker.heroesevolved.wither.HungerHeart.createAttributes().build());
        event.put(CLAIRE_SPOOL.get(), com.jayptucker.heroesevolved.wither.ClaireSpool.createAttributes().build());
        event.put(SEALBOUND.get(), com.jayptucker.heroesevolved.endgame.SealboundEntity.createAttributes().build());
        event.put(ENDBORN.get(), com.jayptucker.heroesevolved.dungeon.EndbornEntity.createAttributes().build());
        event.put(NAVIGATOR.get(), com.jayptucker.heroesevolved.dungeon.NavigatorEntity.createAttributes().build());
        event.put(FREIGHTER_COIL.get(), com.jayptucker.heroesevolved.dungeon.CoilEntity.createAttributes().build());
        event.put(LIGHTHOUSE_MIRROR.get(), com.jayptucker.heroesevolved.dungeon.MirrorEntity.createAttributes().build());
        event.put(SIGNAL_LEVER.get(), com.jayptucker.heroesevolved.signal.SignalLever.createAttributes().build());
        event.put(ENDBORN_SEAM.get(), com.jayptucker.heroesevolved.reborn.SeamEntity.createAttributes().build());
        event.put(SEAL_KNOT.get(), com.jayptucker.heroesevolved.endgame.SealKnot.createAttributes().build());
        event.put(RIFTWING.get(), com.jayptucker.heroesevolved.endgame.Riftwing.createAttributes().build());
        event.put(METEOR.get(), com.jayptucker.heroesevolved.meteor.MeteorEntity.createAttributes().build());
        event.put(SYLAR.get(), com.jayptucker.heroesevolved.story.sylar.SylarEntity.createAttributes().build());
        event.put(CLOCKWORK_CHARGE.get(), com.jayptucker.heroesevolved.story.sylar.ClockworkCharge.createAttributes().build());
        event.put(COMPANY_AGENT.get(), com.jayptucker.heroesevolved.company.CompanyAgentEntity.createAttributes().build());
        event.put(COMPANY_DRONE.get(), com.jayptucker.heroesevolved.company.CompanyDrone.createAttributes().build());
        event.put(STORY_ACTOR.get(), com.jayptucker.heroesevolved.story.actor.StoryActorEntity.createAttributes().build());
        event.put(CIVILIAN.get(), com.jayptucker.heroesevolved.story.actor.CivilianEntity.createAttributes().build());
        event.put(POLICE_OFFICER.get(), com.jayptucker.heroesevolved.town.PoliceOfficerEntity.createAttributes().build());
        event.put(DIRECTOR.get(), com.jayptucker.heroesevolved.turning.DirectorEntity.createAttributes().build());
        event.put(NOON_MIRROR.get(), com.jayptucker.heroesevolved.turning.NoonMirror.createAttributes().build());
        event.put(GUYNORMAN.get(), com.jayptucker.heroesevolved.guynorman.GuyEntity.createAttributes().build());
        event.put(LIGHTHOUSE_KEEPER.get(), com.jayptucker.heroesevolved.keeper.KeeperEntity.createAttributes().build());
        event.put(SIGNAL_BLOW.get(), com.jayptucker.heroesevolved.signal.HangingBlow.createAttributes().build());
        event.put(SIGNALMAN.get(), com.jayptucker.heroesevolved.signal.SignalmanEntity.createAttributes().build());
        event.put(GUYNORMAN_PIECE.get(), com.jayptucker.heroesevolved.guynorman.GuyPiece.createAttributes().build());
        event.put(MERIDIAN_GUARD.get(), com.jayptucker.heroesevolved.outpost.MeridianGuard.createAttributes().build());
        event.put(COMPANION.get(), com.jayptucker.heroesevolved.story.companion.CompanionEntity.createAttributes().build());
        event.put(SHAPE_DECOY.get(), com.jayptucker.heroesevolved.shapeshift.ShapeDecoy.createAttributes().build());
        event.put(LATE_LIGHT.get(), com.jayptucker.heroesevolved.redshift.LateLight.createAttributes().build());
    }
}
