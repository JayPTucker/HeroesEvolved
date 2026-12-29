package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(
    modid = HeroesEvolved.MOD_ID,
    bus = EventBusSubscriber.Bus.MOD
)
public final class ModPayloads {
    private ModPayloads() {
    }

    @SubscribeEvent
    public static void registerPayloadHandlers(
        RegisterPayloadHandlersEvent event
    ) {
        event.registrar(VersionMismatch.NETWORK)
            .playToClient(RelicsWornPayload.TYPE, RelicsWornPayload.STREAM_CODEC, RelicsWornPayload::handle)
            .playToClient(SwordWornPayload.TYPE, SwordWornPayload.STREAM_CODEC, SwordWornPayload::handle)
            .playToServer(SwordMovePayload.TYPE, SwordMovePayload.STREAM_CODEC, SwordMovePayload::handle)
            .playToClient(ConjurePayload.TYPE, ConjurePayload.STREAM_CODEC, ConjurePayload::handle)
            .playToClient(GuidanceStatePayload.TYPE, GuidanceStatePayload.STREAM_CODEC, GuidanceStatePayload::handle)
            .playToClient(ConfiguredTextPayload.TYPE, ConfiguredTextPayload.STREAM_CODEC, ConfiguredTextPayload::handle)
            .playToServer(GuidanceActionPayload.TYPE, GuidanceActionPayload.STREAM_CODEC, GuidanceActionPayload::handle)
            .playToClient(TeamStatePayload.TYPE, TeamStatePayload.STREAM_CODEC, TeamStatePayload::handle)
            .playToServer(TeamActionPayload.TYPE, TeamActionPayload.STREAM_CODEC, TeamActionPayload::handle)
            .playToClient(DialoguePayload.TYPE, DialoguePayload.STREAM_CODEC, DialoguePayload::handle)
            .playToServer(DialogueReplyPayload.TYPE, DialogueReplyPayload.STREAM_CODEC, DialogueReplyPayload::handle)
            .playToClient(DialogueGroupPayload.TYPE, DialogueGroupPayload.STREAM_CODEC, DialogueGroupPayload::handle)
            .playToClient(DialogueVotePayload.TYPE, DialogueVotePayload.STREAM_CODEC, DialogueVotePayload::handle)
            .playToServer(DialogueLeadPayload.TYPE, DialogueLeadPayload.STREAM_CODEC, DialogueLeadPayload::handle)
            .playToServer(VoiceConsentPayload.TYPE, VoiceConsentPayload.STREAM_CODEC, VoiceConsentPayload::handle)
            .playToClient(EndBattlePayload.TYPE, EndBattlePayload.STREAM_CODEC, EndBattlePayload::handle)
            .playToClient(FlarePayload.TYPE, FlarePayload.STREAM_CODEC, FlarePayload::handle)
            .playToClient(FlareWatchPayload.TYPE, FlareWatchPayload.STREAM_CODEC, FlareWatchPayload::handle)
            .playToClient(TurningPayload.TYPE, TurningPayload.STREAM_CODEC, TurningPayload::handle)
            .playToClient(EruptionPayload.TYPE, EruptionPayload.STREAM_CODEC, EruptionPayload::handle)
            .playToClient(HeldPayload.TYPE, HeldPayload.STREAM_CODEC, HeldPayload::handle)
            .playToServer(CrossReadyPayload.TYPE, CrossReadyPayload.STREAM_CODEC, CrossReadyPayload::handle)
            .playToServer(FilmSkippedPayload.TYPE, FilmSkippedPayload.STREAM_CODEC, FilmSkippedPayload::handle)
            .playToServer(FilmReadyPayload.TYPE, FilmReadyPayload.STREAM_CODEC, FilmReadyPayload::handle)
            .playToClient(LandfallPayload.TYPE, LandfallPayload.STREAM_CODEC, LandfallPayload::handle)
            .playToClient(com.jayptucker.heroesevolved.reborn.SmokePayload.TYPE, com.jayptucker.heroesevolved.reborn.SmokePayload.STREAM_CODEC, com.jayptucker.heroesevolved.reborn.SmokePayload::handle)
            .playToClient(com.jayptucker.heroesevolved.town.TownAheadPayload.TYPE, com.jayptucker.heroesevolved.town.TownAheadPayload.STREAM_CODEC, com.jayptucker.heroesevolved.town.TownAheadPayload::handle)
            .playToClient(com.jayptucker.heroesevolved.reborn.RebornLeadPayload.TYPE, com.jayptucker.heroesevolved.reborn.RebornLeadPayload.STREAM_CODEC, com.jayptucker.heroesevolved.reborn.RebornLeadPayload::handle)
            .playToClient(HoleEatPayload.TYPE, HoleEatPayload.STREAM_CODEC, HoleEatPayload::handle)
            .playToClient(GrimePayload.TYPE, GrimePayload.STREAM_CODEC, GrimePayload::handle)
            .playToClient(BladeWoundsPayload.TYPE, BladeWoundsPayload.STREAM_CODEC, BladeWoundsPayload::handle)
            .playToClient(PlungePayload.TYPE, PlungePayload.STREAM_CODEC, PlungePayload::handle)
            .playToServer(PlungeSeenPayload.TYPE, PlungeSeenPayload.STREAM_CODEC, PlungeSeenPayload::handle)
            .playToClient(CastOffPayload.TYPE, CastOffPayload.STREAM_CODEC, CastOffPayload::handle)
            .playToClient(RevealPayload.TYPE, RevealPayload.STREAM_CODEC, RevealPayload::handle)
            .playToClient(LastCutPayload.TYPE, LastCutPayload.STREAM_CODEC, LastCutPayload::handle)
            .playToClient(GodModePayload.TYPE, GodModePayload.STREAM_CODEC, GodModePayload::handle)
            .playToClient(MobTimePayload.TYPE, MobTimePayload.STREAM_CODEC, MobTimePayload::handle)
            .playToClient(SuperchargedPayload.TYPE, SuperchargedPayload.STREAM_CODEC, SuperchargedPayload::handle)
            .playToClient(AmpStatePayload.TYPE, AmpStatePayload.STREAM_CODEC, AmpStatePayload::handle)
            .playToClient(AmpSightPayload.TYPE, AmpSightPayload.STREAM_CODEC, AmpSightPayload::handle)
            .playToClient(TimeFlowPayload.TYPE, TimeFlowPayload.STREAM_CODEC, TimeFlowPayload::handle)
            .playToClient(TemporalProjectilePayload.TYPE, TemporalProjectilePayload.STREAM_CODEC, TemporalProjectilePayload::handle)
            .playToClient(TemporalCatchStatePayload.TYPE, TemporalCatchStatePayload.STREAM_CODEC, TemporalCatchStatePayload::handle)
            .playToClient(SkyburstMotionPayload.TYPE, SkyburstMotionPayload.STREAM_CODEC, SkyburstMotionPayload::handle)
            .playToClient(GlidePayload.TYPE, GlidePayload.STREAM_CODEC, GlidePayload::handle)
            .playToClient(BurnPayload.TYPE, BurnPayload.STREAM_CODEC, BurnPayload::handle)
            .playToClient(TimeHeldPayload.TYPE, TimeHeldPayload.STREAM_CODEC, TimeHeldPayload::handle)
            .playToClient(FrictionPayload.TYPE, FrictionPayload.STREAM_CODEC, FrictionPayload::handle)
            .playToClient(CycloneStatusPayload.TYPE, CycloneStatusPayload.STREAM_CODEC, CycloneStatusPayload::handle)
            .playToServer(CycloneSpeedInputPayload.TYPE, CycloneSpeedInputPayload.STREAM_CODEC, CycloneSpeedInputPayload::handle)
            .playToServer(TimeSpeedInputPayload.TYPE, TimeSpeedInputPayload.STREAM_CODEC, TimeSpeedInputPayload::handle)
            .playToServer(SpeedSkidPayload.TYPE, SpeedSkidPayload.STREAM_CODEC, SpeedSkidPayload::handle)
            .playToServer(SpeedWallRunPayload.TYPE, SpeedWallRunPayload.STREAM_CODEC, SpeedWallRunPayload::handle)
            .playToClient(MimicMemoryPayload.TYPE, MimicMemoryPayload.STREAM_CODEC, MimicMemoryPayload::handle)
            .playToClient(AbsorptionPayload.TYPE, AbsorptionPayload.STREAM_CODEC, AbsorptionPayload::handle)
            .playToClient(TimeVeilPayload.TYPE, TimeVeilPayload.STREAM_CODEC, TimeVeilPayload::handle)
            .playToClient(VibeVisionPayload.TYPE, VibeVisionPayload.STREAM_CODEC, VibeVisionPayload::handle)
            .playToClient(VibeHologramPayload.TYPE, VibeHologramPayload.STREAM_CODEC, VibeHologramPayload::handle)
            .playToServer(MimicChoicePayload.TYPE, MimicChoicePayload.STREAM_CODEC, MimicChoicePayload::handle)
            .playToServer(CryoRideInputPayload.TYPE, CryoRideInputPayload.STREAM_CODEC, CryoRideInputPayload::handle)
            .playToClient(CryoRideStatePayload.TYPE, CryoRideStatePayload.STREAM_CODEC, CryoRideStatePayload::handle)
            .playToServer(CryoShellInputPayload.TYPE, CryoShellInputPayload.STREAM_CODEC, CryoShellInputPayload::handle)
            .playToClient(CryoShellStatePayload.TYPE, CryoShellStatePayload.STREAM_CODEC, CryoShellStatePayload::handle)
            .playToClient(OpticalStatePayload.TYPE, OpticalStatePayload.STREAM_CODEC, OpticalStatePayload::handle)
            .playToClient(PyroStatePayload.TYPE, PyroStatePayload.STREAM_CODEC, PyroStatePayload::handle)
            .playToServer(PyroFlightInputPayload.TYPE, PyroFlightInputPayload.STREAM_CODEC, PyroFlightInputPayload::handle)
            .playToServer(FightingStylePayload.TYPE, FightingStylePayload.STREAM_CODEC, FightingStylePayload::handle)
            .playToClient(FistsPayload.TYPE, FistsPayload.STREAM_CODEC, FistsPayload::handle)
            .playToServer(ComboPayload.TYPE, ComboPayload.STREAM_CODEC, ComboPayload::handle)
            .playToClient(HandsPayload.TYPE, HandsPayload.STREAM_CODEC, HandsPayload::handle)
            .playToClient(TrueBluePayload.TYPE, TrueBluePayload.STREAM_CODEC, TrueBluePayload::handle)
            .playToServer(VisionReachPayload.TYPE, VisionReachPayload.STREAM_CODEC, VisionReachPayload::handle)
            .playToClient(ComboStatePayload.TYPE, ComboStatePayload.STREAM_CODEC, ComboStatePayload::handle)
            .playToClient(ComboWindowPayload.TYPE, ComboWindowPayload.STREAM_CODEC, ComboWindowPayload::handle)
            .playToClient(ComboRunPayload.TYPE, ComboRunPayload.STREAM_CODEC, ComboRunPayload::handle)
            .playToClient(UltimateCameraPayload.TYPE, UltimateCameraPayload.STREAM_CODEC, UltimateCameraPayload::handle)
            .playToClient(PitPayload.TYPE, PitPayload.STREAM_CODEC, PitPayload::handle)
            .playToClient(StillPayload.TYPE, StillPayload.STREAM_CODEC, StillPayload::handle)
            .playToClient(WaterPayload.TYPE, WaterPayload.STREAM_CODEC, WaterPayload::handle)
            .playToClient(CircuitPayload.TYPE, CircuitPayload.STREAM_CODEC, CircuitPayload::handle)
            .playToClient(BeatPayload.TYPE, BeatPayload.STREAM_CODEC, BeatPayload::handle)
            .playToServer(BeatSeenPayload.TYPE, BeatSeenPayload.STREAM_CODEC, BeatSeenPayload::handle)
            .playToServer(BreachWalkPayload.TYPE, BreachWalkPayload.STREAM_CODEC, BreachWalkPayload::handle)
            .playToClient(BreachPassPayload.TYPE, BreachPassPayload.STREAM_CODEC, BreachPassPayload::handle)
            .playToClient(HangingCutsPayload.TYPE, HangingCutsPayload.STREAM_CODEC, HangingCutsPayload::handle)
            .playToClient(QuietPayload.TYPE, QuietPayload.STREAM_CODEC, QuietPayload::handle)
            .playToClient(EchoLookPayload.TYPE, EchoLookPayload.STREAM_CODEC, EchoLookPayload::handle)
            .playToClient(MindsPayload.TYPE, MindsPayload.STREAM_CODEC, MindsPayload::handle)
            .playToClient(MindPicturePayload.TYPE, MindPicturePayload.STREAM_CODEC, MindPicturePayload::handle)
            .playToClient(GiftedMobPayload.TYPE, GiftedMobPayload.STREAM_CODEC, GiftedMobPayload::handle)
            .playToClient(DistressPayload.TYPE, DistressPayload.STREAM_CODEC, DistressPayload::handle)
            .playToClient(OverloadPayload.TYPE, OverloadPayload.STREAM_CODEC, OverloadPayload::handle)
            .playToClient(MeteorPayload.TYPE, MeteorPayload.STREAM_CODEC, MeteorPayload::handle)
            .playToClient(CloudHolePayload.TYPE, CloudHolePayload.STREAM_CODEC, CloudHolePayload::handle)
            .playToClient(MeteorBoomPayload.TYPE, MeteorBoomPayload.STREAM_CODEC, MeteorBoomPayload::handle)
            .playToClient(StarfallPayload.TYPE, StarfallPayload.STREAM_CODEC, StarfallPayload::handle)
            .playToClient(CompanyAttentionPayload.TYPE, CompanyAttentionPayload.STREAM_CODEC, CompanyAttentionPayload::handle)
            .playToClient(MindStatePayload.TYPE, MindStatePayload.STREAM_CODEC, MindStatePayload::handle)
            .playToServer(MindInputPayload.TYPE, MindInputPayload.STREAM_CODEC, MindInputPayload::handle)
            .playToServer(PuppetMovePayload.TYPE, PuppetMovePayload.STREAM_CODEC, PuppetMovePayload::handle)
            .playToClient(PuppetCorrectionPayload.TYPE, PuppetCorrectionPayload.STREAM_CODEC, PuppetCorrectionPayload::handle)
            .playBidirectional(MindTypingPayload.TYPE, MindTypingPayload.STREAM_CODEC, MindTypingPayload::handle)
            .playToServer(JournalRequestPayload.TYPE, JournalRequestPayload.STREAM_CODEC, JournalRequestPayload::handle)
            .playToServer(SpeedCatchPayload.TYPE, SpeedCatchPayload.STREAM_CODEC, SpeedCatchPayload::handle)
            .playToServer(SpeedStrideInputPayload.TYPE, SpeedStrideInputPayload.STREAM_CODEC, SpeedStrideInputPayload::handle)
            .playToClient(StoryJournalPayload.TYPE, StoryJournalPayload.STREAM_CODEC, StoryJournalPayload::handle)
            .playToClient(SonicVoicePayload.TYPE, SonicVoicePayload.STREAM_CODEC, SonicVoicePayload::handle)
            .playToClient(UnseenPayload.TYPE, UnseenPayload.STREAM_CODEC, UnseenPayload::handle)
            .playToClient(MorphStatePayload.TYPE, MorphStatePayload.STREAM_CODEC, MorphStatePayload::handle)
            .playToClient(SuspicionPayload.TYPE, SuspicionPayload.STREAM_CODEC, SuspicionPayload::handle)
            .playToClient(PartsPayload.TYPE, PartsPayload.STREAM_CODEC, PartsPayload::handle)
            .playToClient(FormLibraryPayload.TYPE, FormLibraryPayload.STREAM_CODEC, FormLibraryPayload::handle)
            .playToServer(MorphChoicePayload.TYPE, MorphChoicePayload.STREAM_CODEC, MorphChoicePayload::handle)
            .playToClient(FrequencyListPayload.TYPE, FrequencyListPayload.STREAM_CODEC, FrequencyListPayload::handle)
            .playToServer(FrequencyChoicePayload.TYPE, FrequencyChoicePayload.STREAM_CODEC, FrequencyChoicePayload::handle)
            .playToClient(BreachViewPayload.TYPE, BreachViewPayload.STREAM_CODEC, BreachViewPayload::handle)
            .playToClient(BreachActorsPayload.TYPE, BreachActorsPayload.STREAM_CODEC, BreachActorsPayload::handle)
            .playToClient(RegenerationStatePayload.TYPE, RegenerationStatePayload.STREAM_CODEC, RegenerationStatePayload::handle)
            .playToClient(GrowthPayload.TYPE, GrowthPayload.STREAM_CODEC, GrowthPayload::handle)
            .playToClient(MomentumPayload.TYPE, MomentumPayload.STREAM_CODEC, MomentumPayload::handle)
            .playToClient(DensityPayload.TYPE, DensityPayload.STREAM_CODEC, DensityPayload::handle)
            .playToClient(BodyStatePayload.TYPE, BodyStatePayload.STREAM_CODEC, BodyStatePayload::handle)
            .playToClient(TimeGhostPayload.TYPE, TimeGhostPayload.STREAM_CODEC, TimeGhostPayload::handle)
            .playToClient(SnapBodyPayload.TYPE, SnapBodyPayload.STREAM_CODEC, SnapBodyPayload::handle)
            .playToClient(MayorPayload.TYPE, MayorPayload.STREAM_CODEC, MayorPayload::handle)
            .playToClient(BossLivesPayload.TYPE, BossLivesPayload.STREAM_CODEC, BossLivesPayload::handle)
            .playToClient(ObjectivesPayload.TYPE, ObjectivesPayload.STREAM_CODEC, ObjectivesPayload::handle)
            .playToServer(ObjectiveActionPayload.TYPE, ObjectiveActionPayload.STREAM_CODEC, ObjectiveActionPayload::handle)
            .playToClient(LoadoutPayload.TYPE, LoadoutPayload.STREAM_CODEC, LoadoutPayload::handle)
            .playToServer(ActionInputPayload.TYPE, ActionInputPayload.STREAM_CODEC, ActionInputPayload::handle)
            .playToServer(BindKeyPayload.TYPE, BindKeyPayload.STREAM_CODEC, BindKeyPayload::handle)
            .playToServer(GiveUpPayload.TYPE, GiveUpPayload.STREAM_CODEC, GiveUpPayload::handle)
            .playToServer(TotalityPayload.TYPE, TotalityPayload.STREAM_CODEC, TotalityPayload::handle)
            .playToServer(RelicMovePayload.TYPE, RelicMovePayload.STREAM_CODEC, RelicMovePayload::handle)
            .playToClient(CuffsPayload.TYPE, CuffsPayload.STREAM_CODEC, CuffsPayload::handle)
            .playToServer(StrugglePayload.TYPE, StrugglePayload.STREAM_CODEC, StrugglePayload::handle)
            .playToClient(DownedPayload.TYPE, DownedPayload.STREAM_CODEC, DownedPayload::handle)
            .playBidirectional(DeathRewindPayload.TYPE, DeathRewindPayload.STREAM_CODEC, new net.neoforged.neoforge.network.handling.DirectionalPayloadHandler<>(DeathRewindPayload::handleClient, DeathRewindPayload::handleServer))
            .playToServer(SkillTreeActionPayload.TYPE, SkillTreeActionPayload.STREAM_CODEC, SkillTreeActionPayload::handle)
            .playToClient(SkillTreeStatePayload.TYPE, SkillTreeStatePayload.STREAM_CODEC, SkillTreeStatePayload::handle)
            .playToServer(FlightSpeedInputPayload.TYPE, FlightSpeedInputPayload.STREAM_CODEC, FlightSpeedInputPayload::handle)
            .playToClient(NuclearCloudPayload.TYPE, NuclearCloudPayload.STREAM_CODEC, NuclearCloudPayload::handle)
            .playToClient(RadiationStatePayload.TYPE, RadiationStatePayload.STREAM_CODEC, RadiationStatePayload::handle)
            .playToClient(BlizzardStatePayload.TYPE, BlizzardStatePayload.STREAM_CODEC, BlizzardStatePayload::handle)
            .playToClient(FrozenEntityPayload.TYPE, FrozenEntityPayload.STREAM_CODEC, FrozenEntityPayload::handle)
            .playToClient(PowerIntroPayload.TYPE, PowerIntroPayload.STREAM_CODEC, PowerIntroPayload::handle)
            .playToClient(TimeIntroPayload.TYPE, TimeIntroPayload.STREAM_CODEC, TimeIntroPayload::handle)
            .playToClient(LastDayGuidePayload.TYPE, LastDayGuidePayload.STREAM_CODEC, LastDayGuidePayload::handle)
            .playToClient(ChapterTitlePayload.TYPE, ChapterTitlePayload.STREAM_CODEC, ChapterTitlePayload::handle)
            .playToClient(GirdersPayload.TYPE, GirdersPayload.STREAM_CODEC, GirdersPayload::handle)
            .playToClient(NightPayload.TYPE, NightPayload.STREAM_CODEC, NightPayload::handle)
            .playToClient(KitePayload.TYPE, KitePayload.STREAM_CODEC, KitePayload::handle)
            .playToClient(LastNightPayload.TYPE, LastNightPayload.STREAM_CODEC, LastNightPayload::handle)
            .playToClient(MendPayload.TYPE, MendPayload.STREAM_CODEC, MendPayload::handle)
            .playToClient(ShieldPayload.TYPE, ShieldPayload.STREAM_CODEC, ShieldPayload::handle)
            .playToClient(WornOutPayload.TYPE, WornOutPayload.STREAM_CODEC, WornOutPayload::handle)
            .playToClient(LighthousePayload.TYPE, LighthousePayload.STREAM_CODEC, LighthousePayload::handle)
            .playToClient(SunStrikePayload.TYPE, SunStrikePayload.STREAM_CODEC, SunStrikePayload::handle)
            .playToClient(ShipDarkPayload.TYPE, ShipDarkPayload.STREAM_CODEC, ShipDarkPayload::handle)
            .playToClient(NoonLightPayload.TYPE, NoonLightPayload.STREAM_CODEC, NoonLightPayload::handle)
            .playToClient(DazePayload.TYPE, DazePayload.STREAM_CODEC, DazePayload::handle)
            .playToClient(LaidFlatPayload.TYPE, LaidFlatPayload.STREAM_CODEC, LaidFlatPayload::handle)
            .playToClient(SonicDazePayload.TYPE, SonicDazePayload.STREAM_CODEC, SonicDazePayload::handle)
            .playToClient(GridFieldPayload.TYPE, GridFieldPayload.STREAM_CODEC, GridFieldPayload::handle)
            .playToServer(
                ReleaseAbilitySlotPayload.TYPE,
                ReleaseAbilitySlotPayload.STREAM_CODEC,
                ReleaseAbilitySlotPayload::handle
            )
            .playToClient(
                ArmPosePayload.TYPE,
                ArmPosePayload.STREAM_CODEC,
                ArmPosePayload::handle
            )
            .playToClient(
                AbilityEffectPayload.TYPE,
                AbilityEffectPayload.STREAM_CODEC,
                AbilityEffectPayload::handle
            )
            .playToClient(
                ScreenTintPayload.TYPE,
                ScreenTintPayload.STREAM_CODEC,
                ScreenTintPayload::handle
            )
            .playToClient(
                AdminStatePayload.TYPE,
                AdminStatePayload.STREAM_CODEC,
                AdminStatePayload::handle
            )
            .playToServer(
                AdminActionPayload.TYPE,
                AdminActionPayload.STREAM_CODEC,
                AdminActionPayload::handle
            )
            .playToClient(
                CameraShakePayload.TYPE,
                CameraShakePayload.STREAM_CODEC,
                CameraShakePayload::handle
            )
            .playToClient(RoadPayload.TYPE, RoadPayload.STREAM_CODEC, RoadPayload::handle)
            .playToClient(SeamPayload.TYPE, SeamPayload.STREAM_CODEC, SeamPayload::handle)
            .playToClient(LiePayload.TYPE, LiePayload.STREAM_CODEC, LiePayload::handle)
            .playToClient(FootingPayload.TYPE, FootingPayload.STREAM_CODEC, FootingPayload::handle)
            .playToClient(PlantPayload.TYPE, PlantPayload.STREAM_CODEC, PlantPayload::handle)
            .playToClient(PanePayload.TYPE, PanePayload.STREAM_CODEC, PanePayload::handle)
            .playToClient(WorkPayload.TYPE, WorkPayload.STREAM_CODEC, WorkPayload::handle)
            .playToClient(FarHandsPayload.TYPE, FarHandsPayload.STREAM_CODEC, FarHandsPayload::handle)
            .playToClient(NotePayload.TYPE, NotePayload.STREAM_CODEC, NotePayload::handle)
            .playToClient(WakePayload.TYPE, WakePayload.STREAM_CODEC, WakePayload::handle)
            .playToClient(SpeedTurnPayload.TYPE, SpeedTurnPayload.STREAM_CODEC, SpeedTurnPayload::handle)
            .playToClient(NoteOresPayload.TYPE, NoteOresPayload.STREAM_CODEC, NoteOresPayload::handle)
            .playToClient(SoundWallPayload.TYPE, SoundWallPayload.STREAM_CODEC, SoundWallPayload::handle)
            .playToClient(OldLandPayload.TYPE, OldLandPayload.STREAM_CODEC, OldLandPayload::handle)
            .playToClient(BuildSkyPayload.TYPE, BuildSkyPayload.STREAM_CODEC, BuildSkyPayload::handle)
            .playToClient(BuildModelPayload.TYPE, BuildModelPayload.STREAM_CODEC, BuildModelPayload::handle)
            .playToClient(BuildFallPayload.TYPE, BuildFallPayload.STREAM_CODEC, BuildFallPayload::handle)
            .playToClient(BuildBoxPayload.TYPE, BuildBoxPayload.STREAM_CODEC, BuildBoxPayload::handle)
            .playToClient(HousePayload.TYPE, HousePayload.STREAM_CODEC, HousePayload::handle)
            .playToClient(StayedPayload.TYPE, StayedPayload.STREAM_CODEC, StayedPayload::handle)
            .playToClient(OldWalkPayload.TYPE, OldWalkPayload.STREAM_CODEC, OldWalkPayload::handle)
            .playToClient(ExilePayload.TYPE, ExilePayload.STREAM_CODEC, ExilePayload::handle)
            .playToClient(AgedPayload.TYPE, AgedPayload.STREAM_CODEC, AgedPayload::handle)
            .playToClient(AgedBlocksPayload.TYPE, AgedBlocksPayload.STREAM_CODEC, AgedBlocksPayload::handle)
            .playToClient(SelvesPayload.TYPE, SelvesPayload.STREAM_CODEC, SelvesPayload::handle)
            .playToClient(SelvesViewPayload.TYPE, SelvesViewPayload.STREAM_CODEC, SelvesViewPayload::handle)
            .playToClient(WaymarkPayload.TYPE, WaymarkPayload.STREAM_CODEC, WaymarkPayload::handle)
            .playToClient(WorldcutPayload.TYPE, WorldcutPayload.STREAM_CODEC, WorldcutPayload::handle)
            .playToClient(com.jayptucker.heroesevolved.dungeon.SealedPayload.TYPE, com.jayptucker.heroesevolved.dungeon.SealedPayload.STREAM_CODEC, com.jayptucker.heroesevolved.dungeon.SealedPayload::handle)
            .playToClient(com.jayptucker.heroesevolved.dungeon.TrainPayload.TYPE, com.jayptucker.heroesevolved.dungeon.TrainPayload.STREAM_CODEC, com.jayptucker.heroesevolved.dungeon.TrainPayload::handle)
            .playToClient(com.jayptucker.heroesevolved.signal.PassingPayload.TYPE, com.jayptucker.heroesevolved.signal.PassingPayload.STREAM_CODEC, com.jayptucker.heroesevolved.signal.PassingPayload::handle)
            .playToClient(com.jayptucker.heroesevolved.signal.HungPayload.TYPE, com.jayptucker.heroesevolved.signal.HungPayload.STREAM_CODEC, com.jayptucker.heroesevolved.signal.HungPayload::handle)
            .playToClient(com.jayptucker.heroesevolved.dungeon.NeedlePayload.TYPE, com.jayptucker.heroesevolved.dungeon.NeedlePayload.STREAM_CODEC, com.jayptucker.heroesevolved.dungeon.NeedlePayload::handle)
            .playToClient(ShadeLightsPayload.TYPE, ShadeLightsPayload.STREAM_CODEC, ShadeLightsPayload::handle)
            .playToClient(ShadeDuskPayload.TYPE, ShadeDuskPayload.STREAM_CODEC, ShadeDuskPayload::handle)
            .playToClient(ShadeUnderPayload.TYPE, ShadeUnderPayload.STREAM_CODEC, ShadeUnderPayload::handle)
            .playToClient(ShadeMarkPayload.TYPE, ShadeMarkPayload.STREAM_CODEC, ShadeMarkPayload::handle)
            .playToServer(ShadeCrawlPayload.TYPE, ShadeCrawlPayload.STREAM_CODEC, ShadeCrawlPayload::handle)
            .playToClient(SetPiecePayload.TYPE, SetPiecePayload.STREAM_CODEC, SetPiecePayload::handle)
            .playToClient(ImpulsePayload.TYPE, ImpulsePayload.STREAM_CODEC, ImpulsePayload::handle)
            .playToClient(FieldsPayload.TYPE, FieldsPayload.STREAM_CODEC, FieldsPayload::handle)
            .playToClient(FieldTouchPayload.TYPE, FieldTouchPayload.STREAM_CODEC, FieldTouchPayload::handle)
            .playToClient(FieldScreenPayload.TYPE, FieldScreenPayload.STREAM_CODEC, FieldScreenPayload::handle)
            .playToServer(FieldActionPayload.TYPE, FieldActionPayload.STREAM_CODEC, FieldActionPayload::handle)
            .playToClient(SylarGripPayload.TYPE, SylarGripPayload.STREAM_CODEC, SylarGripPayload::handle)
            .playToClient(SpeedCyclonePayload.TYPE, SpeedCyclonePayload.STREAM_CODEC, SpeedCyclonePayload::handle)
            .playToClient(OverrunPayload.TYPE, OverrunPayload.STREAM_CODEC, OverrunPayload::handle)
            .playToClient(OverrunStatusPayload.TYPE, OverrunStatusPayload.STREAM_CODEC, OverrunStatusPayload::handle)
            .playToClient(RewindTravelPayload.TYPE, RewindTravelPayload.STREAM_CODEC, RewindTravelPayload::handle)
            .playToClient(
                PlayerPowerSyncPayload.TYPE,
                PlayerPowerSyncPayload.STREAM_CODEC,
                PlayerPowerSyncPayload::handle
            )
            .playToClient(
                EclipseStatePayload.TYPE,
                EclipseStatePayload.STREAM_CODEC,
                EclipseStatePayload::handle
            )
            .playToServer(SunLeanPayload.TYPE, SunLeanPayload.STREAM_CODEC, SunLeanPayload::handle)
            .playToClient(StaminaPayload.TYPE, StaminaPayload.STREAM_CODEC, StaminaPayload::handle)
            .playToClient(ReserveStatePayload.TYPE, ReserveStatePayload.STREAM_CODEC, ReserveStatePayload::handle)
            .playToServer(SoarPayload.TYPE, SoarPayload.STREAM_CODEC, SoarPayload::handle)
            .playToClient(SuperMeterPayload.TYPE, SuperMeterPayload.STREAM_CODEC, SuperMeterPayload::handle)
            .playToClient(
                OverexertionEffectPayload.TYPE,
                OverexertionEffectPayload.STREAM_CODEC,
                OverexertionEffectPayload::handle
            )
            .playToClient(
                FlightVisualStatePayload.TYPE,
                FlightVisualStatePayload.STREAM_CODEC,
                FlightVisualStatePayload::handle
            )
            .playToServer(
                ActivateAbilitySlotPayload.TYPE,
                ActivateAbilitySlotPayload.STREAM_CODEC,
                ActivateAbilitySlotPayload::handle
            )
            .playToServer(
                FlightForwardInputPayload.TYPE,
                FlightForwardInputPayload.STREAM_CODEC,
                FlightForwardInputPayload::handle
            )
            .playToServer(
                FlightRollPayload.TYPE,
                FlightRollPayload.STREAM_CODEC,
                FlightRollPayload::handle
            );
    }
}
