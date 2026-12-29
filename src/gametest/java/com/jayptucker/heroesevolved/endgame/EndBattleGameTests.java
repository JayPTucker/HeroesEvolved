package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.Connection;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.boss.enderdragon.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;
import java.lang.reflect.Field;
import java.util.*;

/** The actual native End, the Living Seal on the native multipart Dragon (its locks, moves and windows), Sylar's stage, and progression. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class EndBattleGameTests {
    private static final List<ServerPlayer> LIVE=new ArrayList<>();
    /** What each test fighter was told in chat. */
    private static final Map<UUID,List<String>> HEARD=new HashMap<>();
    public static long heard(ServerPlayer p,String part){return HEARD.getOrDefault(p.getUUID(),List.of()).stream().filter(m->m.contains(part)).count();}
    private static ServerLevel end(GameTestHelper h){return h.getLevel().getServer().getLevel(Level.END);}
    public static void clean(GameTestHelper h){
        EndBattle.reset(h.getLevel().getServer(),false);com.jayptucker.heroesevolved.endgame.hole.BlackHole.reset(h.getLevel().getServer());com.jayptucker.heroesevolved.time.TimeCrack.mend(h.getLevel().getServer());com.jayptucker.heroesevolved.newworld.NewWorldData.get(h.getLevel().getServer()).wounded(null,-1);com.jayptucker.heroesevolved.newworld.NewWorldData.get(h.getLevel().getServer()).bearer(null,"");EndChannel.clear();com.jayptucker.heroesevolved.time.FixedInTime.clear();SHRUGS.clear();com.jayptucker.heroesevolved.flare.SolarFlare.clear(h.getLevel().getServer());
        for(ServerPlayer p:LIVE){p.discard();if(p.connection.getConnection().channel()!=null)p.connection.getConnection().channel().close();}LIVE.clear();HEARD.clear();
        ServerLevel level=end(h);if(level!=null){
            for(Entity e:java.util.stream.StreamSupport.stream(level.getAllEntities().spliterator(),false).toList())
                if(e instanceof EnderDragon||e instanceof EndCrystal||e instanceof EndBolt||e instanceof SealKnot||e instanceof Riftwing||e instanceof SealboundEntity||e instanceof ExperienceOrb)e.discard();
        }
        h.getLevel().getServer().overworld().getDataStorage().set(EndData.NAME,new EndData());
    }
    public static ServerPlayer player(GameTestHelper h,int powerLevel){
        return player(h,powerLevel,false);
    }
    static ServerPlayer player(GameTestHelper h,int powerLevel,boolean real){
        ServerLevel level=end(h);GameProfile profile=new GameProfile(UUID.randomUUID(),"SealTester");
        ServerPlayer p=real?new ServerPlayer(level.getServer(),level,profile,ClientInformation.createDefault()):new FakePlayer(level,profile){@Override public boolean isInvulnerableTo(DamageSource s){return false;}
            @Override public void sendSystemMessage(net.minecraft.network.chat.Component m){HEARD.computeIfAbsent(getUUID(),k->new ArrayList<>()).add(m.getString());}
            // As an item from another mod that makes its wearer immune to potion effects.
            @Override public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect){return !SHRUGS.contains(getUUID())&&super.canBeAffected(effect);}};
        try{
            Field grace=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");grace.setAccessible(true);grace.setInt(p,0);
            Connection connection=p.connection==null?new Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND):p.connection.getConnection();Field channel=Connection.class.getDeclaredField("channel");channel.setAccessible(true);channel.set(connection,new EmbeddedChannel());
            if(p.connection==null)p.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(p.getServer(),connection,p,net.minecraft.server.network.CommonListenerCookie.createInitial(profile,false)){@Override public void send(net.minecraft.network.protocol.Packet<?> packet){}};
        }catch(ReflectiveOperationException error){throw new AssertionError(error);}
        p.setGameMode(GameType.SURVIVAL);p.setPos(12.5,66,.5);p.setHealth(20);
        p.setData(ModDataAttachments.PLAYER_ABILITIES,PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));
        PlayerProgressionService.setPowerLevel(p,powerLevel);p.hasChangedDimension();LIVE.add(p);return p;
    }
    /** One tick of the fight that is on, and whether its bar shows (tests in other packages). */
    public static void tick(){if(EndBattle.current()!=null)EndBattle.current().tick();}
    public static boolean bar(){return EndBattle.current()!=null&&EndBattle.current().bar.isVisible();}
    /** The End's own Dragon, alive and unfought, its chunks held. */
    public static EnderDragon nativeDragon(GameTestHelper h){
        ServerLevel level=end(h);var fight=level.getDragonFight();var access=(EndFightAccess)fight;
        access.heroes$needsScan(false);access.heroes$dragonKilled(false);
        // Nobody real stands by it, so hold its chunks: in an unloaded chunk the level can't see the Dragon's parts, and shards, globs and breaches pass through it.
        for(int x=-1;x<=0;x++)for(int z=-1;z<=0;z++){level.setChunkForced(x,z,true);level.getChunk(x,z);}
        EnderDragon dragon=EntityType.ENDER_DRAGON.create(level);dragon.setPos(.5,90,.5);dragon.setDragonFight(fight);access.heroes$dragonUUID(dragon.getUUID());level.addFreshEntity(dragon);return dragon;
    }
    static EndBattle.Encounter fight(GameTestHelper h,ServerPlayer p){
        ServerLevel level=end(h);EnderDragon dragon=nativeDragon(h);
        List<EndCrystal> added=new ArrayList<>();for(int i=0;i<4;i++){EndCrystal c=EntityType.END_CRYSTAL.create(level);c.setPos(Math.cos(i*Math.PI/2)*42,86,Math.sin(i*Math.PI/2)*42);level.getChunk(c.blockPosition());level.addFreshEntity(c);added.add(c);}
        var e=EndBattle.begin(dragon,List.of(p));for(EndCrystal c:added)if(!e.crystals.contains(c))e.crystals.add(c);
        e.still(true);dragon.aiStep();e.holdOff(10000);return e;
    }
    private static void done(GameTestHelper h){clean(h);h.succeed();}
    /** Straight to Sylar's Inheritance: the Dragon ended outright (no body to change), then his fight. */
    static void toSylar(EndBattle.Encounter e){e.unmasked(new Vec3(0,64,0));e.beginSylar();}
    /** Test fighters who refuse every potion effect, as some items from other mods make their wearers. */
    private static final Set<UUID> SHRUGS=new HashSet<>();
    /** What one blow takes from a fighter healed to full. */
    private static float dealt(ServerPlayer p,Runnable blow){p.setHealth(p.getMaxHealth());p.invulnerableTime=0;blow.run();return p.getMaxHealth()-p.getHealth();}
    /** Armour as good as a full set of netherite (a test player isn't ticked, so worn armour would never count). */
    private static void netherite(ServerPlayer p,boolean on){
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(on?20:0);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS).setBaseValue(on?12:0);
    }
    private static void hearts(ServerPlayer p,float max){p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(max);p.setHealth(max);}
    /** Stand a player on the island's real surface. */
    static void stand(EndBattle.Encounter e,ServerPlayer p,double x,double z){p.setPos(x,e.seal.ground(x,z),z);p.setDeltaMovement(Vec3.ZERO);}
    /** Put the Dragon down on the surface facing yaw, as a landing leaves it. */
    static Vec3 landed(EndBattle.Encounter e,double x,double z,float yaw){
        Vec3 at=new Vec3(x,e.seal.ground(x,z),z);e.seal.landAt(at,yaw);return at;
    }
    @GameTest(template="rewind_empty",batch="endgame_01",timeoutTicks=400)
    public static void nativeDragonAcceptsSoloAndPreservesMultipartIdentity(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,15);h.assertTrue(!EndBattle.eligible(p),"Level 15 refused");PlayerProgressionService.setPowerLevel(p,16);var e=fight(h,p);
        h.assertTrue(EndBattle.nativeDragon(e.dragon)&&EndBattle.managed(e.dragon)&&e.dragon.getSubEntities().length==8,"Original multipart dragon owns encounter");
        h.assertTrue(Math.abs(e.damage.effective()-SealGeometry.BASE_HEALTH)<.01&&e.fighters().size()==1,"Solo fight scaled to one awakened player at the baseline level");
        h.assertTrue(e.seal.warding()==4&&e.seal.warded(),"It arrives warded by four knots");
        e.grounded=200;p.setPos(e.dragon.position().add(0,0,10));float hp=e.dragon.getHealth();e.dragon.hurt(e.dragon.damageSources().playerAttack(p),20);
        h.assertTrue(e.dragon.getHealth()<hp,"Parent-body ability damage reaches native head path");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_02",timeoutTicks=400)
    public static void lateJoinPreservesHealthFractionAboveVanillaAttributeCeiling(GameTestHelper h){clean(h);try{
        var e=fight(h,player(h,16));e.seal.shattered=true;e.dragon.setHealth(450);float share=e.dragon.getHealth()/e.dragon.getMaxHealth();ServerPlayer q=player(h,17);e.join(q);
        float weight=1+com.jayptucker.heroesevolved.combat.BossScaling.strength(true,17,16),wanted=SealGeometry.BASE_HEALTH*Crowd.health(weight);
        h.assertTrue(e.dragon.getMaxHealth()==1000&&Math.abs(e.dragon.getHealth()/e.dragon.getMaxHealth()-share)<.001,"Party health past the attribute ceiling keeps its fraction");
        h.assertTrue(Math.abs(e.damage.effective()-wanted)<.01,"Virtual health follows the party's strength ("+e.damage.effective()+" vs "+wanted+")");
        e.grounded=200;q.setPos(e.dragon.position().add(0,0,10));float hp=e.dragon.getHealth();
        e.dragon.hurt(e.dragon.damageSources().playerAttack(q),10000);float first=hp-e.dragon.getHealth();h.assertTrue(first<=e.dragon.getMaxHealth()*SealGeometry.HIT_CAP+.01F&&first>0,"One enormous hit capped to five percent");
        hp=e.dragon.getHealth();for(int i=0;i<30;i++){e.dragon.invulnerableTime=0;e.dragon.hurt(e.dragon.damageSources().playerAttack(q),10000);}h.assertTrue(e.dragon.getHealth()==hp,"Same-tick burst shares the per-second budget");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_03",timeoutTicks=400)
    public static void towerCrystalBreaksQuietlyAndWithTheLastNoKnotMends(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);h.assertTrue(e.crystals.size()>=4,"Native tower crystals discovered");
        var crystal=e.crystals.stream().filter(c->!c.isRemoved()&&c.getY()==86).findFirst().orElseThrow();BlockPos marker=crystal.blockPosition().below();e.level.setBlock(marker,Blocks.DIAMOND_BLOCK.defaultBlockState(),3);
        h.assertTrue(crystal.hurt(crystal.damageSources().playerAttack(p),1)&&crystal.isRemoved(),"A fighter breaks a tower crystal");
        h.assertTrue(e.level.getBlockState(marker).is(Blocks.DIAMOND_BLOCK)&&e.seal.crystals()>0,"It goes dark without a native explosion, and the others stand");e.level.removeBlock(marker,false);
        breakKnot(e.seal.knots[0],p);h.assertTrue(e.seal.mend[0]==SealGeometry.KNOT_MEND,"A knot mends while any crystal stands");
        e.seal.spires.operatorBreak();h.assertTrue(e.seal.crystals()==0&&e.seal.mend[0]==0,"With the last of them gone it stays broken");
        breakKnot(e.seal.knots[1],p);h.assertTrue(e.seal.mend[1]==0,"And so does the next");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_04",timeoutTicks=400)
    public static void breathRunIsFixedDodgeableAndLeavesBurningPools(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);stand(e,p,16.5,15.5);h.assertTrue(e.seal.start(SealGeometry.Move.BREATH),"It can breathe from the air");var fixed=List.copyOf(e.marks);
        h.assertTrue(fixed.size()==SealGeometry.RUN_POOLS&&EndGeometry.stripDistance(e.seal.runA,e.seal.runB,p.position())<.6,"The run's strip is laid through the fighter");
        Vec3 side=new Vec3(-e.seal.dir.z,0,e.seal.dir.x);Vec3 away=p.position().add(side.scale(12));stand(e,p,away.x,away.z);float hp=p.getHealth();
        for(int i=0;i<e.seal.castTotal+SealGeometry.RUN_TICKS+2;i++)e.tick();
        h.assertTrue(p.getHealth()==hp&&e.marks.equals(fixed),"The strip stays where it was marked and stepping off it is safe");
        h.assertTrue(e.seal.pools.size()==SealGeometry.RUN_POOLS&&!e.seal.busy(),"The Dragon really flew the strip and left every pool");
        Vec3 pool=fixed.get(SealGeometry.RUN_POOLS/2).add(0,-.9,0);stand(e,p,pool.x,pool.z);for(int i=0;i<21;i++)e.tick();h.assertTrue(p.getHealth()<hp,"A pool keeps burning anyone who stands in it");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_06",timeoutTicks=400)
    public static void endedDragonDefersNativeExitAndSurvivesRuntimeRestart(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);var dragon=e.dragon;
        e.level.getDragonFight().setDragonKilled(dragon);e.tick();h.assertTrue(e.stage==EndBattle.CHANGE&&e.sylar!=null,"Native completion intercepted: Sylar stands where it was");
        h.assertTrue(!e.data.completed&&EndBattle.holdNativeFight(e.level),"Exit progression held while inheritance remains");
        CompoundTag saved=e.data.save(new CompoundTag(),e.level.registryAccess());var loaded=EndData.load(saved,e.level.registryAccess());h.assertTrue(loaded.checkpoint==EndBattle.SYLAR&&loaded.dragon.equals(dragon.getUUID()),"Checkpoint survives NBT");
        EndBattle.reset(p.getServer(),true);h.assertTrue(EndData.get(p.getServer()).checkpoint==EndBattle.SYLAR,"Runtime reset preserves defeated Dragon checkpoint");
        var resumed=new EndBattle.Encounter(end(h),EndData.get(p.getServer()),null);resumed.waiting();h.assertTrue(resumed.sylar!=null&&resumed.stage==EndBattle.CHANGE,"Reload brings him back waiting, without the original Dragon");resumed.cleanup();
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_09",timeoutTicks=400)
    public static void savedSceneryRestoresOnlyOwnedBlocks(GameTestHelper h){clean(h);try{
        var e=fight(h,player(h,16));BlockPos a=new BlockPos(110,67,0),b=a.east();e.level.setBlock(a,Blocks.PURPUR_BLOCK.defaultBlockState(),3);e.level.setBlock(b,Blocks.DIAMOND_BLOCK.defaultBlockState(),3);
        e.data.scenery.put(a,new EndData.Change(Blocks.END_STONE.defaultBlockState(),Blocks.PURPUR_BLOCK.defaultBlockState()));e.data.scenery.put(b,new EndData.Change(Blocks.END_STONE.defaultBlockState(),Blocks.PURPUR_BLOCK.defaultBlockState()));
        EndScenery.restore(e.level,e.data);h.assertTrue(e.level.getBlockState(a).is(Blocks.END_STONE)&&e.level.getBlockState(b).is(Blocks.DIAMOND_BLOCK),"Expected state restored, player replacement preserved");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_10",timeoutTicks=400)
    public static void deathXpCapturedOncePerNativeAwardTick(GameTestHelper h){clean(h);try{
        var e=fight(h,player(h,16));e.dragon.dragonDeathTime=160;EndBattle.captureXP(e.dragon,960);EndBattle.captureXP(e.dragon,960);e.dragon.dragonDeathTime=165;EndBattle.captureXP(e.dragon,960);
        h.assertTrue(e.data.pendingXP==1920,"Reload or repeated callbacks cannot duplicate Dragon XP");
    }finally{clean(h);}h.succeed();}
    private static void face(ServerPlayer p,Vec3 focus){p.setPos(focus.add(0,-3.5,2.4));Vec3 d=focus.subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,Math.sqrt(d.x*d.x+d.z*d.z))));}
    private static void fill(ServerPlayer p){com.jayptucker.heroesevolved.energy.PlayerEnergyService.consumeUpTo(p,100000);com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(p,100);}
    /** The altars are Sylar's counter-resonators: move a fresh fight to his stage. */
    private static EndBattle.Encounter sylarStage(GameTestHelper h,ServerPlayer p){var e=fight(h,p);toSylar(e);return e;}
    @GameTest(template="rewind_empty",batch="endgame_11",timeoutTicks=400)
    public static void soloChannelPaysFractionalStaminaAndSwallowsKeyUp(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=sylarStage(h,p);face(p,e.data.anchors.get(0));fill(p);
        h.assertTrue(EndChannel.press(p,"slot:0")==com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS&&EndChannel.active(p),"Ordinary ability input begins a solo counter-resonance");
        for(int i=0;i<EndTuning.CHANNEL_TICKS;i++)EndChannel.tick();
        h.assertTrue(e.duel.broken>0&&!EndChannel.active(p),"One player completes the overload and the chains have Sylar on a knee");h.assertTrue(Math.abs(com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(p)-76)<.001,"Exact 24 fractional stamina paid");
        h.assertTrue(EndChannel.release(p,"slot:0")&&!EndChannel.release(p,"slot:0"),"Completion owns precisely one release receipt");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_12",timeoutTicks=400)
    public static void cooperatingPlayersShareChargeAndDamageCancelsChannel(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=sylarStage(h,p);var q=player(h,16);e.join(q);Vec3 focus=e.data.anchors.get(0);face(p,focus);face(q,focus);
        fill(p);fill(q);
        EndChannel.press(p,"key:primary");EndChannel.press(q,"key:primary");for(int i=0;i<30;i++)EndChannel.tick();
        h.assertTrue(e.duel.broken>0&&!EndChannel.active(p)&&!EndChannel.active(q),"Partners finish in half the time");
        h.assertTrue(Math.abs(com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(p)+com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(q)-176)<.001,"Cooperation shares total cost");
        face(p,e.data.anchors.get(1));h.assertTrue(!e.canChannel(1),"While he is on his knee there is nothing for an altar to pull on");e.duel.broken=0;EndChannel.press(p,"slot:1");h.assertTrue(EndChannel.active(p),"Once he stands, another focus can be held");p.hurt(p.damageSources().mobAttack(e.sylar),1);h.assertTrue(!EndChannel.active(p),"Real incoming damage releases held channel");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_13",timeoutTicks=400)
    public static void movementAndSuppressionCancelWithoutSpendingWholeCost(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=sylarStage(h,p);face(p,e.data.anchors.get(0));fill(p);EndChannel.press(p,"slot:0");
        for(int i=0;i<10;i++)EndChannel.tick();p.setPos(p.position().add(1,0,0));EndChannel.tick();h.assertTrue(!EndChannel.active(p)&&Math.abs(com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(p)-96)<.001,"Moving interrupts and only paid ticks are charged");
        face(p,e.data.anchors.get(0));EndChannel.press(p,"slot:1");e.suppressed.put(p.getUUID(),e.clock+40);EndChannel.tick();h.assertTrue(!EndChannel.active(p),"Canonical PowerRules suppression stops channel");
        var d=fight(h,p);face(p,d.data.anchors.get(0));h.assertTrue(EndChannel.press(p,"slot:0")!=com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS,"While the Dragon lives the altars hold its knots, not a channel");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_14",timeoutTicks=400)
    public static void threeChargedHitsBreakItsStanceButNotTheUnmaking(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);Vec3 body=landed(e,10.5,.5,0);stand(e,p,body.x,body.z+8);e.seal.start(SealGeometry.Move.SCORCH);
        for(int i=0;i<3;i++){e.clock+=25;e.dragon.invulnerableTime=0;e.dragon.hurt(e.dragon.damageSources().playerAttack(p),9);}
        h.assertTrue(e.seal.casting==null&&e.seal.stagger>0,"Three charged hits in its windups break its stance");
        e.clock+=200;e.seal.stagger=0;e.seal.start(SealGeometry.Move.UNMAKING);
        for(int i=0;i<3;i++){e.clock+=25;e.dragon.invulnerableTime=0;e.dragon.hurt(e.dragon.damageSources().playerAttack(p),9);}
        h.assertTrue(e.seal.casting==SealGeometry.Move.UNMAKING,"The Unmaking keeps its whole warning");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_15",timeoutTicks=400)
    public static void refugeCannotDamageBossAndDistantDamageFallsOff(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);p.setPos(e.data.refuge);float hp=e.dragon.getHealth();e.dragon.hurt(e.dragon.damageSources().playerAttack(p),100);h.assertTrue(e.dragon.getHealth()==hp,"Refuge is no firing platform");
        e.grounded=200;p.setPos(e.dragon.position().add(200,0,0));e.dragon.hurt(e.dragon.damageSources().playerAttack(p),100);h.assertTrue(e.dragon.getHealth()==hp,"Outside arena cannot snipe");
        e.dragon.setPos(-90,80,0);p.setPos(90,80,0);e.dragon.hurt(e.dragon.damageSources().playerAttack(p),100);h.assertTrue(e.dragon.getHealth()==hp,"Distant hits inside opposing arena edges fall to zero");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_16",timeoutTicks=400)
    /**
     * The fall (docs/the-living-seal.md, "The fall"; 2.0 part one): at zero health the Dragon crashes and lies still, with
     * no vanilla death; the checkpoint is saved and its experience held; then it laughs, changes into Sylar and his fight
     * starts.
     */
    public static void lethalHitFellsTheDragonAndItChangesIntoSylar(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);e.seal.shattered=true;e.grounded=200;e.dragon.setHealth(2);p.setPos(e.dragon.position().add(0,0,10));e.dragon.hurt(e.dragon.damageSources().playerAttack(p),10);
        h.assertTrue(e.stage==EndBattle.FALL&&e.data.checkpoint==EndBattle.SYLAR&&e.dragon.getHealth()==1&&e.dragon.isAlive(),"Lethal hit fells it: checkpoint saved, the body kept");
        h.assertTrue(e.dragon.getPhaseManager().getCurrentPhase().getPhase()!=net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.DYING,"No vanilla death");
        h.assertTrue(e.data.pendingXP==e.data.expectedXP,"Its experience is held for the end");
        for(int i=0;i<EndGeometry.FALL_TICKS+2&&e.stage==EndBattle.FALL;i++)e.tick();
        h.assertTrue(e.stage==EndBattle.CHANGE&&e.dragon.dragonDeathTime==0,"It lies still, laughs, and begins to change ("+e.stage+")");
        for(int i=0;i<EndGeometry.SYLAR_AT+1;i++)e.tick();
        h.assertTrue(e.dragon.isRemoved()&&e.sylar!=null&&e.sylar.isAlive(),"The Dragon's body is gone and Sylar stands in its place");
        while(e.stageAge<EndGeometry.CHANGE_TICKS&&e.stage==EndBattle.CHANGE)e.tick();
        h.assertTrue(e.stage==EndBattle.CHANGE&&e.closing!=null&&e.closing.length>60,"He has one more thing to say, and nobody fights until he has said it");
        for(int i=0;i<=e.closing.length+2&&e.stage==EndBattle.CHANGE;i++){h.assertTrue(EndBattle.speaking(e.sylar),"Nothing goes for him while he does");e.tick();if(e.closing==null)break;}
        h.assertTrue(e.stage==EndBattle.SYLAR&&e.sylar.isAlive(),"His reveal ends in the Inheritance");
        h.assertTrue(e.level.getEntitiesOfClass(ExperienceOrb.class,new AABB(-40,30,-40,40,140,40)).isEmpty(),"No early XP escape");
    }finally{clean(h);}h.succeed();}
    /** No hint before the fall (2.0 part one): the Guide, the item pages and the advancement tree keep the secret. */
    @GameTest(template="rewind_empty",batch="endgame_secret",timeoutTicks=100)
    public static void nothingHintsAtSylarBeforeTheFall(GameTestHelper h){
        var lang=net.minecraft.locale.Language.getInstance();
        for(String key:new String[]{"jei.heroesevolved.info.inheritance_core","advancement.heroesevolved.false_victory","advancement.heroesevolved.inheritance",
                "endgame.heroesevolved.dragon.1","endgame.heroesevolved.dragon.2","endgame.heroesevolved.dragon.3","endgame.heroesevolved.arrive"}){
            String text=lang.getOrDefault(key);
            h.assertTrue(!text.equals(key)&&!text.contains("Sylar")&&!text.toLowerCase(java.util.Locale.ROOT).contains("human"),"No hint in "+key+": "+text);
        }
        for(int i=0;i<40;i++){String key="guide.heroesevolved.dragon."+i;String text=lang.getOrDefault(key);
            h.assertTrue(text.equals(key)||!text.contains("Sylar")&&!text.toLowerCase(java.util.Locale.ROOT).contains("mask"),"No hint in the Guide's "+key+": "+text);}
        var advancements=h.getLevel().getServer().getAdvancements();
        for(String id:new String[]{"false_victory","inheritance"}){
            var held=advancements.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved",id));
            h.assertTrue(held!=null&&held.value().display().map(d->d.isHidden()).orElse(false),"The "+id+" advancement is hidden until it is earned");
        }
        h.succeed();
    }
    /**
     * Each of Sylar's lines in the change and his last words gets its whole time in the dialogue box (typing plus
     * Speech.LINGER) before his next beat: lines said sooner pile up in the box and play late (his reveal ran into his
     * fight, and his last words were still typing after the hole had swallowed him).
     */
    @GameTest(template="rewind_empty",batch="endgame_secret",timeoutTicks=100)
    public static void hisLinesHaveTimeToBeRead(GameTestHelper h){
        var lang=net.minecraft.locale.Language.getInstance();
        java.util.function.Function<String,String> text=key->{String t=lang.getOrDefault(key);if(t.equals(key))throw new GameTestAssertException("No English for "+key);return t;};
        int[] reveal=EndGeometry.REVEAL_AT;
        h.assertTrue(reveal[0]>EndGeometry.SYLAR_AT,"He speaks once he stands in the shell");
        for(int i=0;i<reveal.length;i++){
            // (What he watched of each of them comes after his fourth line, and after the last their suits, or his last words.)
            boolean last=i+1==reveal.length;int next=last?EndGeometry.CHANGE_TICKS:reveal[i]<EndGeometry.ARRIVAL_AT&&reveal[i+1]>EndGeometry.ARRIVAL_AT?EndGeometry.ARRIVAL_AT:reveal[i+1];
            int needs=com.jayptucker.heroesevolved.story.dialogue.Speech.ticks(text.apply("endgame.heroesevolved.reveal."+i));
            h.assertTrue(next-reveal[i]>=needs,"Reveal line "+i+" needs "+needs+" ticks in the box before his next line, and has "+(next-reveal[i]));
        }
        // What he watched of them, with numbers as long as a real stalk's: said and read before his fight begins.
        String watched=String.format(text.apply("endgame.heroesevolved.arrival.watched"),"12","3");
        for(String arrival:new String[]{watched,text.apply("endgame.heroesevolved.arrival.new"),text.apply("endgame.heroesevolved.arrival.remembered")}){
            int needs=com.jayptucker.heroesevolved.story.dialogue.Speech.ticks(arrival);
            int next=java.util.Arrays.stream(reveal).filter(t->t>EndGeometry.ARRIVAL_AT).min().orElse(EndGeometry.CHANGE_TICKS);
            h.assertTrue(next-EndGeometry.ARRIVAL_AT>=needs,"His arrival line has its time in the box before his next ("+needs+" ticks): "+arrival);
            h.assertTrue(EndGeometry.RETURN_TICKS-EndGeometry.RETURN_LINE>=needs,"And before it begins again for a party that comes back");
        }
        // What he says when they walk in wearing a charge (FreeEnergy), the first time and when they come back.
        for(String[] free:new String[][]{{"heard","taken"},{"again","again_taken"}}){
            int needs=com.jayptucker.heroesevolved.story.dialogue.Speech.ticks(text.apply("endgame.heroesevolved.free."+free[0]));
            h.assertTrue(EndGeometry.FREE_LINE>=needs,"free."+free[0]+" needs "+needs+" ticks in the box before his next line, and has "+EndGeometry.FREE_LINE);
            h.assertTrue(EndGeometry.FREE_REACH>=com.jayptucker.heroesevolved.story.dialogue.DialogueTiming.ticks(text.apply("endgame.heroesevolved.free."+free[0]))-2,"His hand goes out as he finishes it");
            int said=com.jayptucker.heroesevolved.story.dialogue.Speech.ticks(text.apply("endgame.heroesevolved.free."+free[1]));
            h.assertTrue(EndGeometry.FREE_TICKS-EndGeometry.FREE_LINE>=said,"free."+free[1]+" is said and read before anything else is ("+said+" ticks)");
        }
        int[] words=EndGeometry.WORD_AT;
        for(int i=0;i<words.length;i++){
            int needs=com.jayptucker.heroesevolved.story.dialogue.Speech.ticks(text.apply("endgame.heroesevolved.last_words."+i));
            // The last one's time ends where he next says anything: that he isn't healing.
            int next=i+1<words.length?words[i+1]:EndGeometry.WORDS_TICKS+EndGeometry.PANICS;
            h.assertTrue(next-words[i]>=needs,"Last words line "+i+" needs "+needs+" ticks in the box, and has "+(next-words[i]));
        }
        h.assertTrue(EndGeometry.WORDS_TICKS-words[words.length-1]>=com.jayptucker.heroesevolved.story.dialogue.DialogueTiming.ticks(text.apply("endgame.heroesevolved.last_words."+(words.length-1))),
                "He finishes his last words before the dying strike");
        // What he says after them, as it gets away from him: ReckoningGameTests.itGetsAwayFromHimAStepAtATime.
        h.succeed();
    }
    @GameTest(template="rewind_empty",batch="endgame_17",timeoutTicks=400)
    public static void aDeathInTheFightKeepsEverythingCostsALifeAndWakesAtTheRefuge(GameTestHelper h){clean(h);ServerPlayer woken=null;
        var bossLives=com.jayptucker.heroesevolved.combat.BossLives.Fight.FINALE;
        try{for(int stage=0;stage<2;stage++){
            // Against the Dragon, and then against Sylar.
            var p=player(h,16,true);var e=fight(h,p);if(stage==1)toSylar(e);p.setPos(15,72,15);
            for(var left:e.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(14)))left.discard(); // another test's
            p.getInventory().setItem(20,new ItemStack(Items.DIAMOND,7));p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(Items.GOLDEN_HELMET));p.setExperienceLevels(12);
            float health=e.boss().getMaxHealth()*.5F;e.boss().setHealth(health);
            p.hurt(p.damageSources().genericKill(),10000);
            String who=stage==0?"Against the Dragon: ":"Against Sylar: ";
            h.assertTrue(p.isDeadOrDying()&&com.jayptucker.heroesevolved.combat.BossLives.lost(p,bossLives)==1,who+"one life of the three is gone");
            h.assertTrue(e.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(12)).isEmpty()&&e.data.take(p.getUUID(),p.registryAccess()).isEmpty(),who+"nothing is dropped");
            var saved=EndData.load(e.data.save(new net.minecraft.nbt.CompoundTag(),p.registryAccess()),p.registryAccess());
            h.assertTrue(saved.fallen.contains(p.getUUID()),who+"a server that stops now still knows what is owed to them");
            for(int i=0;i<450;i++)e.tick();
            h.assertTrue(EndBattle.current()==e&&e.boss().getHealth()<=health+.01F,who+"the fight waits for them, and its boss doesn't mend ("+e.boss().getHealth()+" from "+health+")");
            woken=p.getServer().getPlayerList().respawn(p,false,net.minecraft.world.entity.Entity.RemovalReason.KILLED);LIVE.add(woken);
            h.assertTrue(woken.level()==e.level&&woken.position().distanceTo(e.data.refuge)<14&&EndBattle.sheltered(woken),who+"they wake at the refuge in the End, at "+woken.position());
            h.assertTrue(woken.getInventory().getItem(20).is(Items.DIAMOND)&&woken.getInventory().getItem(20).getCount()==7&&woken.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET)&&woken.experienceLevel==12,
                    who+"everything is where it was, and their levels with it");
            h.assertTrue(com.jayptucker.heroesevolved.combat.BossLives.left(woken,bossLives)==2&&e.data.fallen.isEmpty(),who+"two lives are left");
            EndBattle.tick(woken.getServer());h.assertTrue(e.party.get(woken.getUUID())==woken,who+"and they are in the fight again");
            woken.getServer().getPlayerList().remove(woken);woken=null;clean(h);
        }}finally{if(woken!=null)woken.getServer().getPlayerList().remove(woken);clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_17b",timeoutTicks=400)
    public static void aDeathOutsideTheFightIsAnOrdinaryOne(GameTestHelper h){clean(h);try{
        var p=player(h,16,true);p.setPos(15,72,15);p.getInventory().setItem(20,new ItemStack(Items.DIAMOND,7));p.hurt(p.damageSources().genericKill(),10000);
        h.assertTrue(!FallenFighter.keeps(p)&&p.getInventory().getItem(20).isEmpty()&&com.jayptucker.heroesevolved.combat.BossLives.lost(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.FINALE)==0,"With no fight on, a death costs what it always does, and no life");
        for(var item:p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(12)))item.discard();
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_18",timeoutTicks=400)
    public static void anchorConsumesOnlyOnFatalEndVoidFall(GameTestHelper h){clean(h);try{
        var p=player(h,16,true);fight(h,p);p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(ModItems.ANCHOR_OF_RETURN.get()));p.setHealth(1);p.hurt(p.damageSources().fellOutOfWorld(),100);
        h.assertTrue(p.isAlive()&&p.getOffhandItem().isEmpty()&&p.getY()>50,"Fatal void fall consumes anchor and returns player alive");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_19",timeoutTicks=400)
    public static void riftdiveFliesThroughItsMarkAndHitsOnce(GameTestHelper h){clean(h);try{
        var p=player(h,16);hearts(p,40);var e=fight(h,p);stand(e,p,30.5,.5);e.seal.start(SealGeometry.Move.RIFTDIVE);Vec3 spot=e.seal.spot;
        h.assertTrue(spot.multiply(1,0,1).distanceTo(p.position().multiply(1,0,1))<.6,"The dive marks the ground under its target");
        h.assertTrue(com.jayptucker.heroesevolved.combat.Telegraphs.over(e.level,spot,0)!=null,"And whoever fights beside them is told to step out of it");
        int whole=e.seal.castTotal+SealGeometry.DIVE_APPROACH+SealGeometry.DIVE_PULLOUT+2;
        for(int i=0;i<whole;i++)e.tick();
        h.assertTrue(p.getHealth()<40&&p.getHealth()>0,"The body and the slam hit the marked fighter exactly once ("+p.getHealth()+" left)");
        h.assertTrue(!e.seal.busy()&&e.dragon.position().multiply(1,0,1).distanceTo(spot.multiply(1,0,1))>20,"It flew through the mark and pulled out beyond it");
        p.setHealth(40);stand(e,p,30.5,.5);e.dragon.setPos(.5,90,.5);e.seal.start(SealGeometry.Move.RIFTDIVE);Vec3 side=new Vec3(-e.seal.dir.z,0,e.seal.dir.x);
        Vec3 away=p.position().add(side.scale(SealGeometry.DIVE_RADIUS+SealGeometry.DIVE_IMPACT));stand(e,p,away.x,away.z);
        whole=e.seal.castTotal+SealGeometry.DIVE_APPROACH+SealGeometry.DIVE_PULLOUT+2;
        for(int i=0;i<whole;i++)e.tick();h.assertTrue(p.getHealth()==40,"Stepping sideways off the marked lane beats the dive");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_20",timeoutTicks=400)
    public static void finishingVictoryReleasesNativeExitAndPaysOnce(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);toSylar(e);e.transition=0;e.phase=3;e.sylar.setHealth(1);EndBattle.sylarHit(e.sylar,e.sylar.damageSources().playerAttack(p),20);
        h.assertTrue(e.stage==EndBattle.VICTORY&&!e.data.completed,"The killing blow starts a death scene before reward");for(int i=0;i<LastCutGeometry.CUT_TICKS+EndGeometry.WORDS_TICKS+EndGeometry.PAID+1;i++)e.tick();
        h.assertTrue(e.data.completed&&e.data.paid&&e.data.checkpoint==0,"Final win clears checkpoint and pays captured XP");h.assertTrue(e.level.getDragonFight().hasPreviouslyKilledDragon(),"Native egg/gateway/exit progression completed");
        int cores=p.getInventory().countItem(ModItems.INHERITANCE_CORE.get()),anchors=p.getInventory().countItem(ModItems.ANCHOR_OF_RETURN.get());e.complete();
        h.assertTrue(cores==1&&anchors==1,"One core and first anchor, straight into the pack (the hole leaves nothing to pick up): "+cores+" "+anchors);
        h.assertTrue(p.getInventory().countItem(ModItems.INHERITANCE_CORE.get())==1&&p.getInventory().countItem(ModItems.ANCHOR_OF_RETURN.get())==1,"No duplicate completion");
        var server=h.getLevel().getServer();
        h.assertTrue(!com.jayptucker.heroesevolved.flare.SolarFlare.begun(server),"No flare in the old world (2.0 part one): it belongs to the new one");
        h.assertTrue(com.jayptucker.heroesevolved.endgame.hole.BlackHole.open(server)&&e.sylar.isRemoved(),"His black hole is open, and it has taken him");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_21",timeoutTicks=400)
    public static void deathSceneLeavesPlayersAndTerrainIntact(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);toSylar(e);e.sylar.setPos(12,70,0);p.setPos(14,70,0);BlockPos marker=new BlockPos(12,69,0);e.level.setBlock(marker,Blocks.DIAMOND_BLOCK.defaultBlockState(),3);
        var lingering=com.jayptucker.heroesevolved.registry.ModEntities.END_BOLT.get().create(e.level);e.bolts.add(lingering);e.startVictory();h.assertTrue(lingering.isRemoved()&&!EndMoves.hit(e,p,8,false),"Victory clears lingering boss hazards and rejects cinematic damage");
        for(int i=0;i<LastCutGeometry.CUT_TICKS+EndGeometry.WORDS_TICKS+EndGeometry.HOLE_OPEN+1;i++)e.tick();
        h.assertTrue(!e.data.completed&&e.sylar.isAlive()&&e.sylar.castPose()==com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose.RUPTURE,"The hole opens and draws him before the rewards");
        h.assertTrue(p.getHealth()==20&&e.level.getBlockState(marker).is(Blocks.DIAMOND_BLOCK),"His death scene does not damage players or their builds");
    }finally{clean(h);}h.succeed();}
    /**
     * His death (docs/the-living-seal.md, "His death and the black hole"): the killing blow starts the last cut, the one
     * who struck it running him through with Hiro's sword; he takes hold of the blade, it bursts off the hilt and time
     * cracks; he cracks and goes to one knee for four lines, one a beat, untouchable and with nothing of his left to hurt
     * anyone; then the black hole opens and takes him (2.0 part one). The flare's own film never plays in the old world.
     */
    @GameTest(template="rewind_empty",batch="endgame_words",timeoutTicks=400)
    public static void hisLastWordsComeAfterTheLastCut(GameTestHelper h){clean(h);try{
        var server=h.getLevel().getServer();com.jayptucker.heroesevolved.flare.SolarFlare.clear(server);
        var p=player(h,16);var e=fight(h,p);toSylar(e);e.transition=0;e.phase=3;e.sylar.setHealth(1);
        p.getInventory().add(new ItemStack(ModItems.HIRO_SWORD.get()));
        EndBattle.sylarHit(e.sylar,e.sylar.damageSources().playerAttack(p),20);
        int cut=LastCutGeometry.CUT_TICKS+EndGeometry.WORDS_TICKS;
        h.assertTrue(e.stage==EndBattle.VICTORY&&e.stageAge==-cut&&e.sylar.castPose()==com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose.STAGGER,
                "The killing blow starts the last cut, him reeling: "+e.stageAge+" "+e.sylar.castPose());
        h.assertTrue(EndBattle.status(server).contains("The last cut"),"The console says so: "+EndBattle.status(server));
        h.assertTrue(e.cut!=null&&e.cut.stabber()==p&&LastCut.watching(p),"Whoever struck last runs him through, and watches it as a film");
        h.assertTrue(p.getMainHandItem().is(ModItems.HIRO_SWORD.get()),"With Hiro's sword in the hand it strikes with");
        while(e.stageAge+cut<=LastCutGeometry.THRUST)e.tick();
        h.assertTrue(e.sylar.castPose()==com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose.IMPALED,"The blade goes in: "+e.sylar.castPose());
        h.assertTrue(p.position().distanceTo(LastCutGeometry.front(e.cut.ground,e.cut.facing))<.3,"Face to face before him: "+p.position());
        h.assertTrue(com.jayptucker.heroesevolved.time.TimeCrack.carries(p)&&!com.jayptucker.heroesevolved.time.TimeCrack.cracked(server),"Time is whole while the blade is in him");
        h.assertTrue(!EndBattle.sylarHit(e.sylar,e.sylar.damageSources().playerAttack(p),50)&&e.sylar.isAlive(),"Nothing hurts him in it");
        while(e.stageAge+cut<=LastCutGeometry.GRAB)e.tick();
        h.assertTrue(e.sylar.castPose()==com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose.GRAB,"He takes hold of the blade");
        while(e.stageAge+cut<=LastCutGeometry.BLAST)e.tick();
        h.assertTrue(com.jayptucker.heroesevolved.time.TimeCrack.cracked(server),"It bursts: time cracks");
        h.assertTrue(p.getInventory().countItem(ModItems.HIRO_SWORD.get())==0&&p.getMainHandItem().is(ModItems.HIRO_SWORD_SHARDS.get()),"Hiro's sword is left a hilt in their hand");
        while(e.stageAge+cut<=LastCutGeometry.STOPPED+4)e.tick();
        h.assertTrue(p.position().distanceTo(LastCutGeometry.front(e.cut.ground,e.cut.facing))>2,"The burst throws them back: "+p.position());
        h.assertTrue(e.sylar.castPose()==com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose.CRACKING,"Then he cracks");
        while(e.stageAge+cut<=LastCutGeometry.KNELT)e.tick();
        h.assertTrue(e.sylar.castPose()==com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose.KNEEL,"And goes down on one knee");
        for(int i=0;i<EndGeometry.WORD_AT.length;i++){
            while(e.stageAge+EndGeometry.WORDS_TICKS<EndGeometry.WORD_AT[i])e.tick();
            h.assertTrue(e.words==i+1,"Line "+(i+1)+" at its beat ("+e.words+" said)");
            h.assertTrue(!EndBattle.sylarHit(e.sylar,e.sylar.damageSources().playerAttack(p),50)&&e.sylar.isAlive(),"Nothing hurts him while he speaks");
            h.assertTrue(e.sylar.castPose()==com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose.KNEEL,"Still on one knee");
        }
        h.assertTrue(EndBattle.status(server).contains("His last words"),"The console says so: "+EndBattle.status(server));
        for(String key:new String[]{"endgame.heroesevolved.last_words.0","endgame.heroesevolved.last_words.3"})
            h.assertTrue(!net.minecraft.locale.Language.getInstance().getOrDefault(key).equals(key),"His lines are written: "+key);
        h.assertTrue(net.minecraft.locale.Language.getInstance().getOrDefault("endgame.heroesevolved.last_words.3").contains("Dead or alive"),"He isn't finished with them, dead or alive");
        while(e.stageAge<=EndGeometry.WAVE)e.tick();
        h.assertTrue(e.sylar.castPose()==com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose.CRACKING&&!e.data.completed,"Then it gets away from him: "+e.sylar.castPose());
        while(e.stageAge<=GripGeometry.RISE_FROM)e.tick();
        h.assertTrue(e.sylar.castPose()==com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose.RISING,"and takes him up");
        while(e.stageAge<=EndGeometry.HOLE_OPEN)e.tick();
        h.assertTrue(com.jayptucker.heroesevolved.endgame.hole.BlackHole.open(server)&&EndBattle.status(server).contains("black hole"),"Then he is the black hole: "+EndBattle.status(server));
        h.assertTrue(LastCut.watching(p),"They still watch: the hole hasn't taken them");
        while(!e.data.completed)e.tick();
        h.assertTrue(e.sylar.isRemoved()&&com.jayptucker.heroesevolved.flare.SolarFlare.filmPlayed(server)<0&&!com.jayptucker.heroesevolved.flare.SolarFlare.begun(server),"It takes him; no flare starts");
    }finally{clean(h);com.jayptucker.heroesevolved.flare.SolarFlare.clear(h.getLevel().getServer());}h.succeed();}
    /** The console calls the fight off while his death's film plays: nobody is left in it, unhurt and with no powers or portals. */
    @GameTest(template="rewind_empty",batch="endgame_called_off",timeoutTicks=200)
    public static void calledOffInTheLastCutItLetsEveryoneGo(GameTestHelper h){clean(h);try{
        var server=h.getLevel().getServer();var p=player(h,16);var e=fight(h,p);toSylar(e);e.transition=0;e.phase=3;e.sylar.setHealth(1);
        EndBattle.sylarHit(e.sylar,e.sylar.damageSources().playerAttack(p),20);for(int i=0;i<10;i++)e.tick();
        h.assertTrue(e.stage==EndBattle.VICTORY&&LastCut.watching(p),"They are watching his death's film");
        EndBattle.reset(server,true);
        h.assertTrue(!LastCut.watching(p)&&LastCut.scene().isEmpty(),"Called off, nobody is left watching it");
        p.invulnerableTime=0;h.assertTrue(p.hurt(p.damageSources().magic(),2),"and they can be hurt again");
    }finally{clean(h);}h.succeed();}
    /** The world closed while he dies: whoever comes back sees the rest of it and is paid, and never fights him again. */
    @GameTest(template="rewind_empty",batch="endgame_quit_death",timeoutTicks=400)
    public static void quittingWhileHeDiesKeepsTheWin(GameTestHelper h){clean(h);try{
        var server=h.getLevel().getServer();var p=player(h,16);var e=fight(h,p);toSylar(e);e.transition=0;e.phase=3;e.sylar.setHealth(1);
        EndBattle.sylarHit(e.sylar,e.sylar.damageSources().playerAttack(p),20);for(int i=0;i<10;i++)e.tick();
        int wins=com.jayptucker.heroesevolved.combat.BossRematch.wins(p,com.jayptucker.heroesevolved.combat.BossRematch.Boss.END);
        h.assertTrue(e.stage==EndBattle.VICTORY&&!com.jayptucker.heroesevolved.time.TimeCrack.cracked(server)&&wins==1,"He has had his last hit, and the blade is still whole");
        EndBattle.reset(server,true);
        var data=EndData.load(EndData.get(server).save(new CompoundTag(),e.level.registryAccess()),e.level.registryAccess());
        h.assertTrue(data.stage==EndBattle.VICTORY&&data.checkpoint==EndBattle.SYLAR&&EndBattle.status(server).contains("beaten"),"That he is beaten is saved: "+EndBattle.status(server));
        // Closed before the blade burst: the last cut starts over, and the win isn't counted twice.
        e=EndBattle.resume(e.level,EndData.get(server),List.of(p));
        h.assertTrue(e.stage==EndBattle.VICTORY&&e.cut!=null&&e.duel==null&&e.stageAge==-e.before(),"The last cut starts over: stage "+e.stage+", "+e.stageAge);
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossRematch.wins(p,com.jayptucker.heroesevolved.combat.BossRematch.Boss.END)==wins,"One win, counted once");
        while(e.stageAge<=-EndGeometry.WORDS_TICKS)e.tick();
        h.assertTrue(com.jayptucker.heroesevolved.time.TimeCrack.cracked(server),"Now it has burst");
        // Closed during his last words: he gets up and opens the hole.
        EndBattle.reset(server,true);e=EndBattle.resume(e.level,EndData.get(server),List.of(p));
        h.assertTrue(e.stage==EndBattle.VICTORY&&e.cut==null&&e.stageAge==-1&&e.sylar!=null,"No second cut: he gets up");
        while(e.stageAge<=EndGeometry.HOLE_OPEN)e.tick();
        h.assertTrue(com.jayptucker.heroesevolved.endgame.hole.BlackHole.open(server)&&!e.data.completed,"and opens the hole");
        // Closed with it open: only the win is left to pay.
        EndBattle.reset(server,true);e=EndBattle.resume(e.level,EndData.get(server),List.of(p));
        h.assertTrue(e.stage==EndBattle.COMPLETE&&e.data.completed&&e.data.paid&&e.sylar==null,"The win is paid at once, and he isn't there to fight");
        h.assertTrue(p.getInventory().countItem(ModItems.INHERITANCE_CORE.get())==1,"with what it gives, once");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_22",timeoutTicks=400)
    public static void ordinaryJumpClearsTerrainFollowingPressureWave(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);landed(e,.5,.5,0);double ground=EndGeometry.waveHeight(e.level,12,.5,64);p.setPos(12,ground+1.15,.5);e.seal.start(SealGeometry.Move.BUFFET);for(int i=0;i<e.seal.castTotal+14;i++)e.tick();
        h.assertTrue(p.getHealth()==20,"Normal jump apex clears wave on actual End terrain");e.seal.rings.clear();landed(e,.5,.5,0);e.clock+=40;p.setPos(12,ground,.5);e.seal.start(SealGeometry.Move.BUFFET);for(int i=0;i<e.seal.castTotal+14;i++)e.tick();h.assertTrue(p.getHealth()<20,"Standing in the same spot is hit");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_23",timeoutTicks=400)
    public static void unloadedInheritanceActorIsNotCountedAsDefeated(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);toSylar(e);e.sylar.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);e.tick();
        h.assertTrue(EndBattle.current()==null&&!e.data.completed&&e.data.checkpoint==EndBattle.SYLAR&&!e.data.paid,"Chunk unload preserves checkpoint without awarding a victory");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_24",timeoutTicks=220)
    public static void craftedSigilStartsActualNativeResurrection(GameTestHelper h){clean(h);
        ServerPlayer p=player(h,16);try{var e=fight(h,p);toSylar(e);e.complete();}
        catch(RuntimeException|Error failure){clean(h);throw failure;}
        h.runAtTickTime(100,()->{try{
            var level=end(h);var access=(EndFightAccess)level.getDragonFight();BlockPos fountain=access.heroes$portal();h.assertTrue(fountain!=null,"Native final victory created its fountain");
            p.setPos(Vec3.atBottomCenterOf(fountain).add(4,2,0));p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(ModItems.WORLDLINE_SIGIL.get()));
            var result=ModItems.WORLDLINE_SIGIL.get().use(level,p,net.minecraft.world.InteractionHand.MAIN_HAND);
            h.assertTrue(result.getResult()==net.minecraft.world.InteractionResult.CONSUME&&p.getMainHandItem().isEmpty(),"One crafted sigil is consumed on success");
            h.assertTrue(access.heroes$respawn()!=null,"The actual native four-crystal resurrection has started");
        }finally{clean(h);}h.succeed();});
    }
    @GameTest(template="rewind_empty",batch="endgame_26",timeoutTicks=400)
    public static void retreatReturnsBesideSourcePortalInsteadOfReenteringIt(GameTestHelper h){clean(h);
        var source=h.getLevel();BlockPos base=h.absolutePos(new BlockPos(5,2,5));Map<BlockPos,net.minecraft.world.level.block.state.BlockState> before=new HashMap<>();
        try{
            for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)for(int y=-1;y<=2;y++){BlockPos at=base.offset(x,y,z);before.put(at,source.getBlockState(at));source.setBlock(at,y==-1?Blocks.STONE.defaultBlockState():y==0&&Math.abs(x)<=1&&Math.abs(z)<=1?Blocks.END_PORTAL.defaultBlockState():Blocks.AIR.defaultBlockState(),3);}
            var p=player(h,16);var e=fight(h,p);e.data.home(p.getUUID(),new EndData.Home(source.dimension(),Vec3.atBottomCenterOf(base),0,0));EndBattle.returnHome(p);
            h.assertTrue(p.level()==source&&!source.getBlockState(p.blockPosition()).is(Blocks.END_PORTAL)&&!source.getBlockState(p.blockPosition().below()).is(Blocks.END_PORTAL),"Retreat finds walkable ground beside the saved source portal");
            h.assertTrue(p.isOnPortalCooldown()&&source.noCollision(p,p.getBoundingBox()),"Return is unobstructed and has portal cooldown");
        }finally{before.forEach((at,state)->source.setBlock(at,state,3));clean(h);}h.succeed();
    }
    @GameTest(template="rewind_empty",batch="endgame_27",timeoutTicks=400)
    public static void returnedShardSparesAlliesAndHitsTheDragonPastTheSeal(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);var q=player(h,16);e.join(q);q.setPos(14,90,10);
        var reflected=com.jayptucker.heroesevolved.registry.ModEntities.END_BOLT.get().create(e.level);reflected.setOwner(p);reflected.setPos(q.position());reflected.onHit(new EntityHitResult(q));
        h.assertTrue(q.getHealth()==20,"A shard sent back never hurts a fighter");
        var hostile=com.jayptucker.heroesevolved.registry.ModEntities.END_BOLT.get().create(e.level);hostile.setOwner(e.dragon);hostile.setPos(q.position());hostile.onHit(new EntityHitResult(q));
        h.assertTrue(q.getHealth()<20,"The Dragon's own shard still hits fighters");
        float hp=e.dragon.getHealth();var back=com.jayptucker.heroesevolved.registry.ModEntities.END_BOLT.get().create(e.level);back.setOwner(p);back.setPos(SealGeometry.chest(e.dragon));back.onHit(new EntityHitResult(e.dragon));
        h.assertTrue(hp-e.dragon.getHealth()>=e.dragon.getMaxHealth()*SealGeometry.RETURNED_SHARE*.95F,"A returned shard takes its share past the Seal ("+(hp-e.dragon.getHealth())+")");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_28",timeoutTicks=400)
    public static void descentSlamsOnlyTheMarkedCircleThenFightsOnFoot(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);stand(e,p,20.5,.5);e.seal.start(SealGeometry.Move.DESCENT);Vec3 spot=e.seal.spot;
        stand(e,p,spot.x+SealGeometry.LAND_RADIUS+2,spot.z);for(int i=0;i<e.seal.castTotal+SealGeometry.LAND_DROP+2;i++)e.tick();
        h.assertTrue(p.getHealth()==20,"Outside the gold circle is safe");
        h.assertTrue(e.grounded>0&&e.dragon.position().distanceTo(spot)<1&&!e.seal.busy(),"It lands exactly on the mark and stays down to fight");
        h.assertTrue(e.view().grounded()>0&&!e.view().seal().has(SealView.AIRBORNE),"Clients are told it is down, so it sits instead of flapping");
        e.seal.liftTo(new Vec3(.5,90,.5));stand(e,p,20.5,.5);e.seal.start(SealGeometry.Move.DESCENT);for(int i=0;i<e.seal.castTotal+SealGeometry.LAND_DROP+2;i++)e.tick();
        h.assertTrue(p.getHealth()<20,"Staying in the circle is hit by the landing");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_29",timeoutTicks=400)
    public static void tailSweepsBehindAndBiteReachesAhead(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);Vec3 body=landed(e,10.5,.5,0);Vec3 ahead=SealGeometry.forward(0);
        stand(e,p,body.x-ahead.x*8,body.z-ahead.z*8);e.seal.start(SealGeometry.Move.TAIL);for(int i=0;i<=e.seal.castTotal;i++)e.tick();
        h.assertTrue(p.getHealth()<20,"The tail sweeps the arc behind it");
        p.setHealth(20);body=landed(e,10.5,.5,0);e.clock+=200;stand(e,p,body.x+ahead.x*8,body.z+ahead.z*8);e.seal.start(SealGeometry.Move.TAIL);for(int i=0;i<=e.seal.castTotal;i++)e.tick();
        h.assertTrue(p.getHealth()==20,"Standing in front of it is safe from the tail");
        body=landed(e,10.5,.5,0);stand(e,p,body.x+ahead.x*9,body.z+ahead.z*9);e.seal.start(SealGeometry.Move.BITE);for(int i=0;i<=e.seal.castTotal;i++)e.tick();
        h.assertTrue(p.getHealth()<20,"The bite reaches along the lane ahead");
        for(int i=0;i<12;i++)e.tick();h.assertTrue(e.dragon.position().distanceTo(body)<.05,"The lunge returns the body to where it stood");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_30",timeoutTicks=400)
    public static void powersReachItInTheAirBladesDoLittleAndItsHeadIsTheWeakPoint(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);e.seal.shattered=true;p.setPos(e.dragon.position().add(0,0,10));
        float hp=e.dragon.getHealth();e.dragon.hurt(e.dragon.damageSources().playerAttack(p),10);float air=hp-e.dragon.getHealth();
        e.clock+=40;e.dragon.invulnerableTime=0;p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));hp=e.dragon.getHealth();e.dragon.hurt(e.dragon.damageSources().playerAttack(p),10);float blade=hp-e.dragon.getHealth();
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        e.clock+=40;e.grounded=200;e.dragon.invulnerableTime=0;hp=e.dragon.getHealth();e.dragon.hurt(e.dragon.damageSources().playerAttack(p),10);float ground=hp-e.dragon.getHealth();
        e.clock+=40;e.dragon.invulnerableTime=0;hp=e.dragon.getHealth();e.dragon.head.hurt(e.dragon.damageSources().playerAttack(p),10);float head=hp-e.dragon.getHealth();
        e.clock+=40;e.dragon.invulnerableTime=0;hp=e.dragon.getHealth();e.dragon.getSubEntities()[6].hurt(e.dragon.damageSources().playerAttack(p),10);float wing=hp-e.dragon.getHealth();
        float reach=com.jayptucker.heroesevolved.combat.BossLocks.STRONG_HITS*SealGeometry.AIR_TAKES,u=e.damage.units(e.dragon);air*=u;blade*=u;ground*=u;head*=u;wing*=u;
        h.assertTrue(Math.abs(air-10*reach)<.01&&Math.abs(ground-10)<.01,"A fire jet's blows reach it in the air ("+air+"), and a power does full damage on the ground ("+ground+")");
        h.assertTrue(Math.abs(blade-10*com.jayptucker.heroesevolved.combat.BossLocks.PLAIN*SealGeometry.AIR_TAKES)<.01,"A blade does a quarter to it in the air ("+blade+")");
        h.assertTrue(Math.abs(head-10*SealGeometry.HEAD_TAKES)<.01&&Math.abs(wing-10*SealGeometry.BODY_TAKES)<.01,"Head takes "+head+", a wing "+wing);
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_31",timeoutTicks=400)
    public static void itHuntsInChainsLandsTakesOffAndStaysDownInTheLastPhase(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);stand(e,p,20.5,.5);
        e.seal.choose();h.assertTrue(e.seal.chain.stream().allMatch(m->m.air)&&e.seal.chain.size()>=2,"It opens in the air with a chain of air moves");
        e.seal.choose();e.seal.choose();h.assertTrue(e.seal.chain.peekFirst()==SealGeometry.Move.DESCENT,"After its air chains it comes down");
        Vec3 body=landed(e,10.5,.5,0);Vec3 ahead=SealGeometry.forward(0);
        stand(e,p,body.x-ahead.x*6,body.z-ahead.z*6);e.seal.action=null;e.seal.choose();h.assertTrue(e.seal.chain.peekFirst()==SealGeometry.Move.TAIL,"Someone hugging its back meets the tail first");
        stand(e,p,body.x+ahead.x*6,body.z+ahead.z*6);e.seal.choose();h.assertTrue(e.seal.chain.contains(SealGeometry.Move.BITE),"Someone close in front gets the bite");
        e.grounded=SealGeometry.Move.TAKEOFF.windup;e.seal.choose();h.assertTrue(e.seal.chain.peekFirst()==SealGeometry.Move.TAKEOFF,"Its time on the ground ends with a take-off");
        e.seal.chain.clear();e.seal.start(SealGeometry.Move.TAKEOFF);for(int i=0;i<=e.seal.castTotal+26;i++)e.tick();
        h.assertTrue(e.grounded==0&&e.dragon.getY()>body.y+15,"It climbs away and starts a new hunt");
        landed(e,10.5,.5,0);e.phase=3;e.grounded=1;boolean unmaking=false,takeoff=false;
        for(int i=0;i<8;i++){e.seal.choose();unmaking|=e.seal.chain.contains(SealGeometry.Move.UNMAKING);takeoff|=e.seal.chain.contains(SealGeometry.Move.TAKEOFF);}
        h.assertTrue(unmaking&&!takeoff,"In the last phase its wings are torn: it stays down, and The Unmaking comes every fourth chain");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_32",timeoutTicks=400)
    public static void sealRushChargesWhoeverStandsOutOfReach(GameTestHelper h){clean(h);
        // The charge only runs over loaded island, so keep the fight's ground loaded.
        var level=end(h);for(int x=0;x<=3;x++)for(int z=-1;z<=0;z++)level.setChunkForced(x,z,true);try{
        var p=player(h,16);var e=fight(h,p);
        // A flat stretch of island for the lane (other tests leave altars and markers standing here).
        int top=(int)Math.floor(e.data.floor)-1;
        for(int x=4;x<=44;x++)for(int z=-6;z<=6;z++){level.setBlock(new BlockPos(x,top,z),Blocks.END_STONE.defaultBlockState(),2);for(int y=top+1;y<=top+12;y++)level.setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),2);}
        Vec3 body=landed(e,10.5,.5,0);stand(e,p,body.x+20,body.z);e.seal.choose();
        h.assertTrue(e.seal.chain.peekFirst()==SealGeometry.Move.RUSH,"Someone far off at its side gets charged (lane "+e.seal.lane(p)+")");
        e.seal.chain.clear();h.assertTrue(e.seal.start(SealGeometry.Move.RUSH),"The lane reaches them");Vec3 end=e.target;
        h.assertTrue(end!=null&&end.x>body.x+20&&Math.abs(end.z-body.z)<.5,"The lane runs through them and on past");
        int run=e.seal.castTotal+SealGeometry.RUSH_TICKS+2,ground=e.grounded;for(int i=0;i<run;i++)e.tick();
        h.assertTrue(p.getHealth()<20,"Standing in the marked lane is a hit");
        h.assertTrue(e.dragon.position().multiply(1,0,1).distanceTo(end.multiply(1,0,1))<.5,"It skids to a stop at the lane's end");
        h.assertTrue(ground-e.grounded<=3,"Its time on the ground waits while a ground move plays out ("+(ground-e.grounded)+" of "+run+" ticks spent)");
        p.setHealth(20);body=landed(e,10.5,.5,0);e.clock+=200;stand(e,p,body.x+20,body.z);e.seal.start(SealGeometry.Move.RUSH);run=e.seal.castTotal+SealGeometry.RUSH_TICKS+2;
        stand(e,p,body.x+20,body.z+7);for(int i=0;i<run;i++)e.tick();
        h.assertTrue(p.getHealth()==20,"Stepping out of the lane once it is marked beats the charge");
    }finally{for(int x=0;x<=3;x++)for(int z=-1;z<=0;z++)level.setChunkForced(x,z,false);clean(h);}h.succeed();}
    private static ServerPlayer gifted(GameTestHelper h,net.minecraft.resources.ResourceLocation power,int level){
        var p=player(h,level);p.setData(ModDataAttachments.PLAYER_ABILITIES,PlayerAbilityData.empty().replaceWithUnlockedPower(power));return p;
    }
    static void toPhase(EndBattle.Encounter e,int phase){e.dragon.setHealth(e.dragon.getMaxHealth()*(phase==2?.6F:.3F));e.phaseChange();e.transition=0;}
    private static void breakKnot(SealKnot knot,ServerPlayer p){for(int i=0;i<20&&!knot.isRemoved();i++)knot.hurt(knot.damageSources().playerAttack(p),1000);}
    @GameTest(template="rewind_empty",batch="endgame_33",timeoutTicks=100)
    public static void everyPowerHasAStrongAnswerInEveryPhase(GameTestHelper h){
        var all=List.of(ModAbilities.PYROKINESIS_ID,ModAbilities.CRYOKINESIS_ID,ModAbilities.ELECTROKINESIS_ID,ModAbilities.HYDROKINESIS_ID,ModAbilities.SUPERSPEED_ID,
                ModAbilities.FLIGHT_ID,ModAbilities.PHASING_ID,ModAbilities.SONIC_RESONANCE_ID,ModAbilities.TELEPATHY_ID,ModAbilities.TELEKINESIS_ID,ModAbilities.TIME_MANIPULATION_ID,
                ModAbilities.RADIATION_ID,ModAbilities.REGENERATION_ID,ModAbilities.PHASING_ID,ModAbilities.INVISIBILITY_ID,ModAbilities.MIMICRY_ID,ModAbilities.SHAPESHIFTING_ID,
                ModAbilities.MATTER_ASSEMBLY_ID,ModAbilities.VIBE_ID,ModAbilities.AMPLIFICATION_ID);
        for(var power:all)for(int phase=1;phase<=3;phase++){
            boolean strong=false;for(var lock:SealGeometry.locks(phase)){var key=com.jayptucker.heroesevolved.combat.BossLocks.key(power,lock);strong|=key!=null&&key.strong();}
            h.assertTrue(strong,power+" has a strong answer to the Living Seal in phase "+phase);
        }
        for(int phase=1;phase<=3;phase++)for(var lock:SealGeometry.locks(phase)){
            Set<com.jayptucker.heroesevolved.combat.BossLocks.Role> roles=new HashSet<>();int keys=0;
            for(var power:all){var key=com.jayptucker.heroesevolved.combat.BossLocks.key(power,lock);if(key!=null){keys++;roles.add(key.role());}}
            h.assertTrue(keys>=3&&roles.size()>=2,lock+" has at least three power answers in more than one role");
        }
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossLocks.curses().contains(ModItems.RIFTBRAND),"Riftbrand is a boss curse every cleansing power and milk lift");
        h.succeed();
    }
    @GameTest(template="rewind_empty",batch="endgame_34",timeoutTicks=400)
    public static void sealQuartersBlowsAndHoldsTheGateUntilEveryKnotBreaks(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);Vec3 body=landed(e,10.5,.5,0);stand(e,p,body.x,body.z+10);
        float hp=e.dragon.getHealth();e.dragon.hurt(e.dragon.damageSources().playerAttack(p),20);
        h.assertTrue(Math.abs((hp-e.dragon.getHealth())*e.damage.units(e.dragon)-20*SealGeometry.SEAL_TAKES[4])<.01,"With four knots standing it takes a quarter");
        e.dragon.setHealth(e.dragon.getMaxHealth()*(SealGeometry.SEAL_GATE+.005F));
        for(int i=0;i<20;i++){e.clock+=21;e.dragon.invulnerableTime=0;e.dragon.hurt(e.dragon.damageSources().playerAttack(p),40);}
        h.assertTrue(e.dragon.getHealth()>=e.dragon.getMaxHealth()*SealGeometry.SEAL_GATE-.01F&&e.phase==1,"The Seal holds the line: it can't be brought below seven tenths");
        for(int i=0;i<3;i++)breakKnot(e.seal.knots[i],p);
        h.assertTrue(e.seal.warding()==1&&!e.seal.shattered,"Three broken knots leave one warding");
        breakKnot(e.seal.knots[3],p);
        h.assertTrue(e.seal.shattered&&e.seal.crash>0&&!e.seal.warded(),"The fourth shatters the Seal and throws it down stunned");
        e.clock+=21;e.dragon.invulnerableTime=0;hp=e.dragon.getHealth();e.dragon.hurt(e.dragon.damageSources().playerAttack(p),10);
        h.assertTrue(e.dragon.getHealth()<hp,"With the Seal shattered the gate is gone");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_35",timeoutTicks=900)
    public static void aKnotMendsWhileATowerCrystalStands(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);int fed=0;h.assertTrue(e.seal.crystals()>0,"Tower crystals stand");
        breakKnot(e.seal.knots[fed],p);h.assertTrue(e.seal.knots[fed]==null&&e.seal.mend[fed]==SealGeometry.KNOT_MEND,"A broken knot starts to mend");
        for(int i=0;i<SealGeometry.KNOT_MEND+1;i++)e.tick();
        h.assertTrue(e.seal.knots[fed]!=null&&e.seal.knots[fed].state()==SealView.WARDING,"It re-forms while they do");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_36",timeoutTicks=400)
    public static void bladesDoHalfToAKnotPowersDoAllAndKeysMore(GameTestHelper h){clean(h);try{
        var pyro=player(h,16);var e=fight(h,pyro);var mind=gifted(h,ModAbilities.TELEPATHY_ID,16);e.join(mind);
        var knot=e.seal.knots[0];float max=knot.getMaxHealth();
        knot.hurt(knot.damageSources().playerAttack(mind),4);float power=max-knot.getHealth();knot.setHealth(max);
        mind.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));knot.hurt(knot.damageSources().playerAttack(mind),4);float blade=max-knot.getHealth();knot.setHealth(max);
        knot.hurt(knot.damageSources().playerAttack(pyro),4);float key=max-knot.getHealth();
        h.assertTrue(Math.abs(power-4)<.01&&Math.abs(blade-2)<.01&&Math.abs(key-10)<.01,"A power's blow does it all ("+power+"), a blade half ("+blade+"), a breaking key two and a half times ("+key+")");
        knot.setHealth(max);var aimed=com.jayptucker.heroesevolved.combat.BossLocks.key(mind,com.jayptucker.heroesevolved.combat.BossLocks.Lock.SHIELD);knot.answered(mind,aimed);
        h.assertTrue(Math.abs(max-knot.getHealth()-max*com.jayptucker.heroesevolved.combat.BossLocks.STRONG_AIMED)<.01,"A telepath severs two fifths of a knot with one aimed use");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_37",timeoutTicks=300)
    public static void aimedBringDownsDragItOutOfTheSky(GameTestHelper h){clean(h);
        // An aimed use finds its target through the level's entity lists, which stay empty in a freshly loaded chunk
        // until it is entity-ticking: keep the island's middle loaded and aim at tick 100 (as the Wither's lock tests do).
        var level=end(h);for(int x=-2;x<=1;x++)for(int z=-2;z<=1;z++)level.setChunkForced(x,z,true);
        ServerPlayer p;EndBattle.Encounter e;
        try{p=gifted(h,ModAbilities.TELEKINESIS_ID,16);e=fight(h,p);e.dragon.setPos(.5,85,.5);e.dragon.aiStep();}
        catch(RuntimeException|Error failure){for(int x=-2;x<=1;x++)for(int z=-2;z<=1;z++)level.setChunkForced(x,z,false);clean(h);throw failure;}
        h.runAtTickTime(100,()->{try{
            h.assertTrue(((com.jayptucker.heroesevolved.combat.BossLocks.Lockable)e.dragon).lock()==com.jayptucker.heroesevolved.combat.BossLocks.Lock.OUT_OF_REACH,"In the air the Dragon is out of reach");
            Vec3 chest=SealGeometry.chest(e.dragon);p.setPos(chest.add(0,-4,14));Vec3 d=chest.subtract(p.getEyePosition());
            p.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,Math.sqrt(d.x*d.x+d.z*d.z))));
            com.jayptucker.heroesevolved.combat.BossLocks.used(p,ModAbilities.TELEKINESIS_ID,"test",20);
            h.assertTrue(Math.abs(e.seal.drag-SealGeometry.DRAG_STRONG)<.02,"An aimed telekinetic finds it in the air and takes hold ("+e.seal.drag+")");
            e.seal.answered(p,com.jayptucker.heroesevolved.combat.BossLocks.key(p,com.jayptucker.heroesevolved.combat.BossLocks.Lock.OUT_OF_REACH));
            h.assertTrue(e.seal.busy()&&e.seal.view().has(SealView.FALLING),"Two strong pulls drag it out of the sky");
            for(int i=0;i<20;i++)e.tick();
            h.assertTrue(e.grounded>0&&!e.seal.airborne()&&((com.jayptucker.heroesevolved.combat.BossLocks.Lockable)e.dragon).lock()==null,"It hits the island and fights on foot");
        }finally{for(int x=-2;x<=1;x++)for(int z=-2;z<=1;z++)level.setChunkForced(x,z,false);clean(h);}h.succeed();});
    }
    @GameTest(template="rewind_empty",batch="endgame_38",timeoutTicks=400)
    public static void breakingTheKnotItDrinksFromBackfires(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);toPhase(e,2);
        h.assertTrue(e.phase==2&&e.seal.warding()==0&&Arrays.stream(e.seal.knots).allMatch(k->k!=null&&k.state()==SealView.DORMANT),"From the second phase the knots sleep");
        var sleeping=e.seal.knots[0];float max=sleeping.getHealth();sleeping.hurt(sleeping.damageSources().playerAttack(p),10);h.assertTrue(sleeping.getHealth()==max,"A sleeping knot rings off blows");
        stand(e,p,16.5,15.5);h.assertTrue(e.seal.start(SealGeometry.Move.BREATH)&&e.seal.feeding>=0,"Severing Breath drinks from a knot");
        var feeding=e.seal.knots[e.seal.feeding];h.assertTrue(feeding.lock()==com.jayptucker.heroesevolved.combat.BossLocks.Lock.ROOM_WEAPON,"The feeding knot is the room's weapon");
        float hp=e.dragon.getHealth();breakKnot(feeding,p);
        h.assertTrue(e.seal.casting==null&&e.seal.crash>0&&e.seal.feeding<0,"Breaking it mid-drink cancels the move and crashes it");
        h.assertTrue(hp-e.dragon.getHealth()>=e.dragon.getMaxHealth()*SealGeometry.BACKFIRE_SHARE*.95F,"The backfire takes a tenth of its health past the caps");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_39",timeoutTicks=400)
    public static void riftbrandDrinksWhileSeenAndBreaksWhenUnseen(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);toPhase(e,2);landed(e,.5,.5,0);stand(e,p,10.5,.5);e.dragon.setHealth(e.dragon.getMaxHealth()*.5F);
        e.seal.brand(p);h.assertTrue(p.hasEffect(ModItems.RIFTBRAND),"Its breath brands");
        float hp=e.dragon.getHealth();for(int i=0;i<21;i++)e.tick();
        h.assertTrue(p.getHealth()<20&&e.dragon.getHealth()>hp,"While it sees you the Seal drinks from you and mends");
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossLocks.lift(p)&&!p.hasEffect(ModItems.RIFTBRAND),"Milk and cleansing powers lift it");
        e.seal.brand(p);BlockPos at=BlockPos.containing(p.position());
        for(int x=-1;x<=1;x++)for(int y=-1;y<=2;y++)for(int z=-1;z<=1;z++)if(x!=0||z!=0||y<0||y>1)e.level.setBlock(at.offset(x,y,z),Blocks.OBSIDIAN.defaultBlockState(),3);
        for(int i=0;i<SealGeometry.BRAND_UNSEEN+25;i++)e.tick();
        h.assertTrue(!p.hasEffect(ModItems.RIFTBRAND),"Out of its sight for three seconds the brand breaks");
        for(int x=-1;x<=1;x++)for(int y=-1;y<=2;y++)for(int z=-1;z<=1;z++)e.level.setBlock(at.offset(x,y,z),y<0?Blocks.END_STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_40",timeoutTicks=400)
    public static void theOpenStarTakesMoreAndCracksAfterThree(GameTestHelper h){clean(h);try{
        var p=player(h,16);var e=fight(h,p);toPhase(e,3);Vec3 body=landed(e,10.5,.5,0);stand(e,p,body.x,body.z+8);
        var chest=SealGeometry.body(e.dragon);float hp=e.dragon.getHealth();chest.hurt(e.dragon.damageSources().playerAttack(p),10);float star=hp-e.dragon.getHealth();
        e.clock+=25;e.dragon.invulnerableTime=0;hp=e.dragon.getHealth();e.dragon.getSubEntities()[6].hurt(e.dragon.damageSources().playerAttack(p),10);float wing=hp-e.dragon.getHealth();
        h.assertTrue(star>wing*2,"A fire-wielder's blow on the open star does far more ("+star+") than on a wing ("+wing+")");
        e.clock+=25;e.dragon.invulnerableTime=0;chest.hurt(e.dragon.damageSources().playerAttack(p),10);
        e.clock+=25;e.dragon.invulnerableTime=0;chest.hurt(e.dragon.damageSources().playerAttack(p),10);
        h.assertTrue(e.seal.stagger>=SealGeometry.STAR_REEL,"Three on the star in quick succession crack it and it reels");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_42",timeoutTicks=100)
    public static void feintsHoldLongerAndNoWindupFallsUnderItsFloor(GameTestHelper h){
        for(var move:SealGeometry.Move.values())for(int phase=1;phase<=3;phase++)for(int cast=0;cast<6;cast++)for(float avg:new float[]{.5F,1,1.3F}){
            int w=SealGeometry.castWindup(move,phase,cast,avg);
            h.assertTrue(w>=SealGeometry.floor(move),move+" in phase "+phase+" never warns under its floor ("+w+")");
        }
        h.assertTrue(SealGeometry.castWindup(SealGeometry.Move.BITE,2,2,1)>SealGeometry.castWindup(SealGeometry.Move.BITE,2,1,1),"Every third bite from the second phase is a feint that holds longer");
        h.assertTrue(SealGeometry.castWindup(SealGeometry.Move.SCORCH,3,0,1)<SealGeometry.castWindup(SealGeometry.Move.SCORCH,1,0,1),"Moves come faster each phase");
        h.assertTrue(SealGeometry.castWindup(SealGeometry.Move.SCORCH,1,0,.6F)>SealGeometry.castWindup(SealGeometry.Move.SCORCH,1,0,1),"Weaker parties get longer warnings");
        h.succeed();
    }
    @GameTest(template="rewind_empty",batch="endgame_43",timeoutTicks=400)
    public static void itScalesToThePartysStrengthAndNeverWeakens(GameTestHelper h){clean(h);try{
        var p=player(h,20);var e=fight(h,p);float strong=e.damage.effective();
        h.assertTrue(Math.abs(strong-SealGeometry.BASE_HEALTH*Crowd.health(com.jayptucker.heroesevolved.combat.BossScaling.strength(true,20,16)))<.01,"An Evolved fighter faces a tougher Seal");
        var q=player(h,16);e.join(q);h.assertTrue(e.damage.effective()>strong,"A second fighter raises its health");float two=e.damage.effective();
        q.discard();e.join(p);h.assertTrue(e.damage.effective()==two,"Leaving never weakens it");
        h.assertTrue(e.seal.fracture().is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR),"The Seal's fracture goes through armour");
        stand(e,p,10.5,.5);landed(e,.5,.5,0);float before=p.getHealth();e.seal.hit(p,SealGeometry.Move.TAIL,4);
        h.assertTrue(before-p.getHealth()>=4+p.getMaxHealth()*SealGeometry.HEAVY_SHARE-.01F,"A heavy blow also takes a share of the target's own health");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_44",timeoutTicks=400)
    public static void adminConsoleStartsControlsAndCancelsTheEndFight(GameTestHelper h){clean(h);try{
        var p=player(h,16);var entry=com.jayptucker.heroesevolved.admin.AdminEvents.describe(p.getServer(),p).stream().filter(x->x.id().equals("dragon")).findFirst().orElseThrow();
        h.assertTrue(entry.starts().size()==19&&!entry.active(),"The End fight is listed with its nineteen controls (six for the Dragon, three for the tower crystals, two for who is out of lives, six for the beats after its fall, one for Peter and Claire, one for the portal's pull)");
        h.assertTrue(entry.starts().get(com.jayptucker.heroesevolved.admin.AdminEvents.END_PLUNGE).equals("Drag in everyone near them"),"The portal's pull is where its button says");
        h.assertTrue(entry.starts().get(EndBattle.FREE_ENERGY).equals("Skip to him draining their armor"),"The charge he takes is where its button says");
        String bring=com.jayptucker.heroesevolved.admin.AdminEvents.start(p.getServer(),p,"dragon",com.jayptucker.heroesevolved.admin.AdminEvents.END_ALLIES);
        h.assertTrue(entry.starts().get(com.jayptucker.heroesevolved.admin.AdminEvents.END_ALLIES).equals("Bring Peter and Claire")&&bring.equals("Nobody is fighting in the End now."),"Bring Peter and Claire needs a fight ("+bring+")");
        String started=com.jayptucker.heroesevolved.admin.AdminEvents.start(p.getServer(),p,"dragon",0);
        h.assertTrue(EndBattle.active()&&EndBattle.current().stage==EndBattle.DRAGON,"Start wakes the Living Seal ("+started+")");
        h.assertTrue(EndBattle.status(p.getServer()).contains("Living Seal"),"Its status reads live");
        com.jayptucker.heroesevolved.admin.AdminEvents.start(p.getServer(),p,"dragon",2);h.assertTrue(EndBattle.current().seal.shattered,"Break its locks shatters the Seal");
        com.jayptucker.heroesevolved.admin.AdminEvents.start(p.getServer(),p,"dragon",1);h.assertTrue(EndBattle.current().phase==2,"Advance phase moves it on");
        com.jayptucker.heroesevolved.admin.AdminEvents.cancel(p.getServer(),p,"dragon");h.assertTrue(!EndBattle.active(),"Cancel ends the attempt");
        h.assertTrue(com.jayptucker.heroesevolved.admin.AdminEvents.start(p.getServer(),p,"dragon",999).equals("Unknown event or start option."),"Unknown options are refused");
    }finally{clean(h);}h.succeed();}
    /** December 2026: a hosted server went down about 20 s after the only fighter left the End through a Vibe breach. */
    @GameTest(template="rewind_empty",batch="endgame_45",timeoutTicks=600)
    public static void fighterWhoLeavesTheEndLetsTheFightGoQuietly(GameTestHelper h){clean(h);try{
        var p=player(h,16,true);var e=fight(h,p);e.still(false);e.holdOff(0);
        var server=h.getLevel().getServer();ServerLevel home=server.overworld();
        p.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(home,new Vec3(.5,100,.5),Vec3.ZERO,0,0,net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
        h.assertTrue(p.level()==home,"The fighter left the End");
        for(int i=0;i<450&&EndBattle.current()!=null;i++)EndBattle.tick(server);
        h.assertTrue(EndBattle.current()==null,"With nobody left in the arena the attempt is given up");
        for(int i=0;i<40;i++)EndBattle.tick(server);
    }finally{clean(h);}h.succeed();}
    /** The crash itself: a breach's view of the End copied the Dragon's body parts, whose spawn packet throws. */
    @GameTest(template="rewind_empty",batch="endgame_46",timeoutTicks=200)
    public static void breachViewOfTheDragonLeavesItsPartsOut(GameTestHelper h){clean(h);try{
        var e=fight(h,player(h,16));var dragon=e.dragon;
        var near=e.level.getEntities((Entity)null,dragon.getBoundingBox().inflate(30),x->true);
        h.assertTrue(near.stream().anyMatch(x->x instanceof net.minecraft.world.entity.boss.EnderDragonPart),"The level lists the Dragon's parts beside it");
        for(var part:dragon.getSubEntities())h.assertTrue(com.jayptucker.heroesevolved.network.BreachActorsPayload.Actor.capture(e.level,part)==null,"A part is left out, not thrown on");
        h.assertTrue(com.jayptucker.heroesevolved.network.BreachActorsPayload.Actor.capture(e.level,dragon)!=null,"The Dragon itself is still shown");
    }finally{clean(h);}h.succeed();}
    /** Apotheosis's Pinnacle tier (and vanilla's Free the End) waits for vanilla's Dragon kill: the whole party gets it, whatever felled it. */
    @GameTest(template="rewind_empty",batch="endgame_49",timeoutTicks=400)
    public static void dragonDownCreditsTheVanillaKillToEveryFighter(GameTestHelper h){clean(h);try{
        var p=player(h,16,true);var q=player(h,16,true);var e=fight(h,p);e.join(q);
        e.dragonDown(e.dragon.damageSources().magic());
        var kills=p.getServer().getAdvancements().get(net.minecraft.resources.ResourceLocation.withDefaultNamespace("end/kill_dragon"));
        for(ServerPlayer x:List.of(p,q))h.assertTrue(x.getAdvancements().getOrStartProgress(kills).isDone(),"Each fighter is credited with killing the Ender Dragon, even by a blow that is nobody's");
    }finally{clean(h);}h.succeed();}
    /** December 18, 2026: at the End, Sylar's blows and the Seal's go past armour and grow with hearts, and a refused brand is paid at once. */
    @GameTest(template="rewind_empty",batch="endgame_47",timeoutTicks=400)
    public static void bossBlowsAtTheEndAnswerArmourHeartsAndPotionImmunity(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var e=sylarStage(h,p);
        float bare=dealt(p,()->EndMoves.hit(e,p,10,false));
        netherite(p,true);float armoured=dealt(p,()->EndMoves.hit(e,p,10,false));
        float met=dealt(p,()->p.hurt(e.sylar.damageSources().mobAttack(e.sylar),bare));
        h.assertTrue(armoured>=bare*SealGeometry.PIERCE-.01F&&armoured>met+.5F,"A share of Sylar's blow goes past netherite ("+armoured+" of "+bare+"; armour alone left "+met+")");
        netherite(p,false);hearts(p,80);
        float big=dealt(p,()->EndMoves.hit(e,p,10,false));
        h.assertTrue(Math.abs(big-2*bare)<.6F,"Four times the hearts, twice the blow ("+big+" against "+bare+")");
        float heavy=dealt(p,()->EndMoves.hit(e,p,10,true));
        h.assertTrue(Math.abs(heavy-big-80*SealGeometry.HEAVY_SHARE)<.6F,"A heavy blow also takes a share of the pool ("+heavy+")");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="endgame_48",timeoutTicks=400)
    public static void theSealsBlowsPierceAndARefusedBrandIsPaidAtOnce(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var e=fight(h,p);
        netherite(p,true);float armoured=dealt(p,()->EndMoves.hit(e,p,10,false));
        h.assertTrue(armoured>=10*SealGeometry.PIERCE-.01F,"Its waves and charges in the Dragon's stage go past armour too ("+armoured+")");
        netherite(p,false);toPhase(e,2);
        e.seal.brand(p);h.assertTrue(p.hasEffect(ModItems.RIFTBRAND),"Its breath brands");
        ServerPlayer proof=player(h,16);SHRUGS.add(proof.getUUID());e.join(proof);
        float refused=dealt(proof,()->e.seal.brand(proof));
        h.assertTrue(!proof.hasEffect(ModItems.RIFTBRAND)&&refused>=SealGeometry.BRAND_DRAIN*SealGeometry.BRAND_REFUSED-.01F,
                "A fighter who refuses the brand pays its drink at once ("+refused+")");
        e.seal.brand(proof);
        h.assertTrue(e.damage.gear.proof(proof)&&EndBattle.status(h.getLevel().getServer()).contains("effect-proof"),"Twice, and the console counts them effect-proof");
    }finally{clean(h);}h.succeed();}

    // ---------------------------------------------------------------- Rewind (time/FixedInTime)

    /** A Space-Time fighter at Power Level 16, in the arena, with Rewind (Level 4) theirs. */
    private static ServerPlayer timeUser(GameTestHelper h){
        ServerPlayer p=player(h,16);
        p.setData(ModDataAttachments.PLAYER_ABILITIES,PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY,com.jayptucker.heroesevolved.intro.PowerIntroHistory.empty().with(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setPowerLevel(p,16);
        return p;
    }
    /** Fifteen seconds of history, as Rewind keeps it: a sample then, {@code between}, and a sample a moment ago. */
    private static void history(ServerPlayer p,Runnable between){com.jayptucker.heroesevolved.time.RewindHistory.record(p,between);}
    private static int dragons(ServerLevel level){return level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(EnderDragon.class),d->true).size();}

    /**
     * A rewind near the Living Seal leaves it as it is. Its eight parts are entities of the Dragon's type, so each rewind
     * used to bring every part back as a whole new Dragon (and give the Seal its old health back).
     */
    @GameTest(template="rewind_empty",batch="endgame_rewind_1",timeoutTicks=400)
    public static void rewindNearTheSealMakesNoMoreDragons(GameTestHelper h){clean(h);try{
        ServerPlayer p=timeUser(h);var e=fight(h,p);ServerLevel level=end(h);
        e.grounded=200;p.setPos(e.dragon.position().add(0,0,10));
        float[] hurt=new float[1];
        history(p,()->{e.dragon.hurt(e.dragon.damageSources().playerAttack(p),20);hurt[0]=e.dragon.getHealth();});
        h.assertTrue(hurt[0]<e.dragon.getMaxHealth(),"The blow lands");
        h.assertTrue(com.jayptucker.heroesevolved.time.TimeRewindService.rewind(p),"Rewind folds back fifteen seconds beside it");
        h.assertTrue(dragons(level)==1,"Still one Dragon: "+dragons(level));
        h.assertTrue(!e.dragon.isRemoved()&&EndBattle.current()==e&&EndBattle.managed(e.dragon),"The same Dragon, still the Seal's");
        h.assertTrue(e.dragon.getHealth()==hurt[0],"It keeps its wound: "+e.dragon.getHealth()+", was "+hurt[0]);
    }finally{clean(h);}h.succeed();}

    /** A rewind to before Inheritance Sylar rose leaves him standing: un-made, he counted as beaten and the finale was won for free. */
    @GameTest(template="rewind_empty",batch="endgame_rewind_2",timeoutTicks=400)
    public static void rewindCannotUnmakeInheritanceSylar(GameTestHelper h){clean(h);try{
        ServerPlayer p=timeUser(h);
        EndBattle.Encounter[] e=new EndBattle.Encounter[1];
        history(p,()->e[0]=sylarStage(h,p));
        h.assertTrue(e[0].sylar!=null&&e[0].stage==EndBattle.SYLAR,"He has risen");
        h.assertTrue(com.jayptucker.heroesevolved.time.TimeRewindService.rewind(p),"Rewind folds back to before he rose");
        h.assertTrue(e[0].sylar.isAlive()&&!e[0].sylar.isRemoved(),"He is still there");
        for(int i=0;i<5;i++)EndBattle.tick(h.getLevel().getServer());
        h.assertTrue(EndBattle.current()==e[0]&&e[0].stage==EndBattle.SYLAR,"and the finale goes on, not won: stage "+e[0].stage);
    }finally{clean(h);}h.succeed();}

    /** A fighter's death that can still be rewound holds the finale: it neither calls itself abandoned nor mends the Seal meanwhile. */
    @GameTest(template="rewind_empty",batch="endgame_rewind_3",timeoutTicks=400)
    public static void aDeathThatCanBeRewoundHoldsTheFinale(GameTestHelper h){clean(h);try{
        ServerPlayer p=timeUser(h);var e=fight(h,p);var server=h.getLevel().getServer();
        e.grounded=200;p.setPos(e.dragon.position().add(0,0,10));
        history(p,()->{});
        e.dragon.hurt(e.dragon.damageSources().playerAttack(p),20);float wounded=e.dragon.getHealth();
        // Dead (a FakePlayer skips the death itself), and offered the rewind.
        p.setHealth(0);com.jayptucker.heroesevolved.time.TimeRewindService.died(p);
        h.assertTrue(com.jayptucker.heroesevolved.time.TimeRewindService.canRewindDeath(p),"The death can be rewound");
        for(int i=0;i<450;i++)EndBattle.tick(server);
        h.assertTrue(EndBattle.current()==e&&!e.dragon.isRemoved(),"The finale waits for them");
        h.assertTrue(e.dragon.getHealth()<=wounded,"and the Seal doesn't mend meanwhile: "+e.dragon.getHealth()+", was "+wounded);
        p.setHealth(20);
        h.assertTrue(com.jayptucker.heroesevolved.time.TimeRewindService.rewind(p),"The death is rewound");
        EndBattle.tick(server);
        h.assertTrue(e.fighters().contains(p),"and they fight on in it");
    }finally{clean(h);}h.succeed();}
}
