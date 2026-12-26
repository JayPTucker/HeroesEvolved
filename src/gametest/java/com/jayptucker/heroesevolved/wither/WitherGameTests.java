package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.Connection;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;
import java.lang.reflect.Field;
import java.util.*;

/** One cage per world: each integration test has its own batch and cleans up before and after using it. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class WitherGameTests {
    private static final List<ServerPlayer> LIVE=new ArrayList<>();
    private static void clean(GameTestHelper h){
        WitherArena.reset(h.getLevel().getServer(),false);
        // A fight another test settled must not refuse this one's rewinds (time/FixedInTime).
        com.jayptucker.heroesevolved.time.FixedInTime.clear();
        for(ServerPlayer p:LIVE){p.discard();if(p.connection.getConnection().channel()!=null)p.connection.getConnection().channel().close();}
        LIVE.clear();SHRUGS.clear();h.getLevel().getServer().overworld().getDataStorage().set("heroesevolved_wither",new WitherData());
        // Claire is caged only in the tests of her fight (below), never leaking into another.
        com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(h.getLevel().getServer());
    }
    /** Test fighters who refuse every potion effect, as some items from other mods make their wearers. */
    private static final Set<UUID> SHRUGS=new HashSet<>();
    /** What one blow takes from a fighter healed to full. */
    private static float dealt(ServerPlayer p,Runnable blow){p.setHealth(p.getMaxHealth());p.invulnerableTime=0;blow.run();return p.getMaxHealth()-p.getHealth();}
    private static ServerPlayer player(GameTestHelper h,int level){
        return player(h,level,false);
    }
    private static ServerPlayer player(GameTestHelper h,int level,net.minecraft.resources.ResourceLocation power){
        ServerPlayer p=player(h,level,false);p.setData(ModDataAttachments.PLAYER_ABILITIES,PlayerAbilityData.empty().replaceWithUnlockedPower(power));return p;
    }
    private static ServerPlayer player(GameTestHelper h,int level,boolean real){
        return player(h,level,real,new GameProfile(UUID.randomUUID(),"CageTester"));
    }
    private static ServerPlayer player(GameTestHelper h,int level,boolean real,GameProfile profile){
        // FakePlayer.die deliberately does nothing: death/drop integration needs an actual ServerPlayer.
        ServerPlayer p=real?new ServerPlayer(h.getLevel().getServer(),h.getLevel(),profile,ClientInformation.createDefault()):new FakePlayer(h.getLevel(),profile){
            @Override public boolean isInvulnerableTo(DamageSource s){return false;}
            @Override public void teleportTo(ServerLevel l,double x,double y,double z,float yaw,float pitch){super.teleportTo(l,x,y,z,yaw,pitch);absMoveTo(x,y,z,yaw,pitch);}
            // As an item from another mod that makes its wearer immune to potion effects.
            @Override public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect){return !SHRUGS.contains(getUUID())&&super.canBeAffected(effect);}
        };
        try{
            Field grace=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");grace.setAccessible(true);grace.setInt(p,0);
            Connection connection=p.connection==null?new Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND):p.connection.getConnection();
            Field channel=Connection.class.getDeclaredField("channel");channel.setAccessible(true);if(connection.channel()==null)channel.set(connection,new EmbeddedChannel());
            if(p.connection==null)p.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(p.getServer(),connection,p,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(profile,false)){
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet){}
            };
        }catch(ReflectiveOperationException error){throw new AssertionError(error);}
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4,2,4))));p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES,PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));
        // (The chapter's title over Claire's fight has its own tests: ChapterFourGameTests.)
        com.jayptucker.heroesevolved.cutscene.ChapterTitles.mark(p,com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter.FOUR);
        PlayerProgressionService.setPowerLevel(p,level);LIVE.add(p);return p;
    }
    private static void ready(GameTestHelper h){
        WitherData.get(h.getLevel().getServer()).source(new WitherData.Home(h.getLevel().dimension(),Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5,2,5))),0,0));
        WitherArena.tick(h.getLevel().getServer());
    }
    /** The fight without its ward, for tests of everything else. */
    private static RiftWitherEntity fight(GameTestHelper h,ServerPlayer p){RiftWitherEntity b=warded(h,p);b.unward();return b;}
    /** The fight as it begins: warded, its three hearts in their pylons. */
    private static RiftWitherEntity warded(GameTestHelper h,ServerPlayer p){ready(h);h.assertTrue(WitherArena.enter(p),"Eligible solo fighter enters");RiftWitherEntity b=WitherArena.boss();b.skipArrival();b.still(true);b.holdOff(10000);b.tick();return b;}
    private static void look(ServerPlayer p,Vec3 at){p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,at);}
    private static void done(GameTestHelper h){clean(h);h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_01",timeoutTicks=1200)
    public static void nativeFormationBecomesBreachWithoutExplosion(GameTestHelper h){
        clean(h);ServerLevel level=h.getLevel();BlockPos base=h.absolutePos(new BlockPos(5,2,5));
        level.setBlock(base.below(),Blocks.DIAMOND_BLOCK.defaultBlockState(),3);
        level.setBlock(base,Blocks.SOUL_SAND.defaultBlockState(),3);
        for(int x=-1;x<=1;x++){
            level.setBlock(base.offset(x,1,0),Blocks.SOUL_SAND.defaultBlockState(),3);
            level.setBlock(base.offset(x,2,0),Blocks.WITHER_SKELETON_SKULL.defaultBlockState(),3);
        }
        BlockPos last=base.offset(1,2,0);
        WitherSkullBlock.checkSpawn(level,last,(net.minecraft.world.level.block.entity.SkullBlockEntity)level.getBlockEntity(last));
        h.assertTrue(level.getBlockState(base).isAir()&&level.getBlockState(last).isAir(),"Real T-shaped summoning consumed its blocks");
        h.assertTrue(level.getEntitiesOfClass(WitherBoss.class,new AABB(base).inflate(8)).isEmpty(),"Native forming Wither intercepted before explosion");
        Vec3 gate=WitherData.get(level.getServer()).source.at();
        h.assertTrue(gate.distanceTo(Vec3.atBottomCenterOf(base))>2&&gate.distanceTo(Vec3.atBottomCenterOf(base))<5.5,"The breach opens a few blocks behind where it formed");
        // Its last ticks are eight blocks behind where it formed, which may be the next chunk over: test ticks are a millisecond long, and until
        // that chunk is awake it hangs at the edge. Only ticks with somewhere to go count.
        Vec3 back=gate.subtract(Vec3.atBottomCenterOf(base)).multiply(1,0,1).normalize();BlockPos end=BlockPos.containing(gate.add(back.scale(WitherGeometry.SWALLOW_DEPTH)));
        int[] awake={0};
        h.onEachTick(()->{if(awake[0]>=175||!level.isPositionEntityTicking(end)||++awake[0]<175)return;
            try{h.assertTrue(WitherArena.ready(),"Seven-and-a-half-second dragging sequence leaves a usable breach");h.assertTrue(level.getBlockState(base.below()).is(Blocks.DIAMOND_BLOCK),"Summoning terrain survives");h.assertTrue(WitherData.get(level.getServer()).source!=null,"Entrance persisted");}finally{clean(h);}h.succeed();});
    }
    @GameTest(template="rewind_empty",batch="wither_02")
    public static void levelGateSoloAndExactReturn(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,1);p.setData(ModDataAttachments.PLAYER_ABILITIES,PlayerAbilityData.empty());Vec3 home=p.position();ready(h);
        h.assertTrue(WitherArena.enter(p)&&WitherArena.inside(p),"Anyone may enter: a Power Level 1 player without a power walks in");
        h.assertTrue(Math.abs(WitherArena.boss().getMaxHealth()-(float)(RiftWitherEntity.BASE_HEALTH*WitherGeometry.healthScale(WitherGeometry.UNGIFTED)))<.5F,"...and faces a Wither eased for them");WitherArena.sendHome(p);h.assertTrue(p.level()==h.getLevel()&&p.position().distanceTo(home)<.01,"Exact dimensional return");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_03")
    public static void arenaMarkersAndFlightVolume(GameTestHelper h){clean(h);try{
        var bp=Blueprint.load("wither_cage");ServerPlayer p=player(h,16);fight(h,p);
        for(int i=0;i<3;i++)h.assertTrue(bp.markerOffsets("anchor:"+i).contains(WitherGeometry.ANCHORS.get(i).subtract(WitherGeometry.ORIGIN)),"Anchor marker matches shared geometry");
        ServerLevel cage=p.serverLevel();
        for(int y=6;y<=44;y+=2)for(int x=-10;x<=10;x+=2)for(int z=-10;z<=10;z+=2)
            h.assertTrue(cage.getBlockState(WitherGeometry.ORIGIN.offset(x,y,z)).getCollisionShape(cage,WitherGeometry.ORIGIN.offset(x,y,z)).isEmpty(),"Central aerial dogfight volume stays clear");
        for(int[] pillar:WitherGeometry.PILLARS)h.assertTrue(!cage.getBlockState(WitherGeometry.ORIGIN.offset(pillar[0],4,pillar[1])).isAir(),"Every pillar the geometry lists stands as cover");
        h.assertTrue(!cage.getBlockState(BlockPos.containing(WitherGeometry.floor().add(30.5,4,0))).isAir()&&!cage.getBlockState(BlockPos.containing(WitherGeometry.floor().add(0,4,30.5))).isAir(),"The charnel wall encloses the floor");
        p.setPos(WitherGeometry.floor().add(20,35,0));WitherArena.tick(p.getServer());h.assertTrue(p.getY()>WitherGeometry.floor().y+34,"Flight at 35 blocks is not leashed to floor");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_04")
    public static void lateJoinScalesWithoutHealingAndCapsBurst(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);b.setHealth((float)(RiftWitherEntity.BASE_HEALTH/2));ServerPlayer q=player(h,18);h.assertTrue(WitherArena.enter(q),"Late join allowed");
        h.assertTrue(b.getMaxHealth()==(float)Math.min(1000,RiftWitherEntity.BASE_HEALTH*1.5)&&Math.abs(b.getHealth()/b.getMaxHealth()-.5)<.001,"Party scaling preserves fraction");
        p.setPos(b.position().add(0,0,6));float health=b.getHealth();b.hurt(b.damageSources().playerAttack(p),1000);h.assertTrue(health-b.getHealth()<=b.getMaxHealth()*.061,"One huge hit cannot skip boss");
        float after=b.getHealth();for(int i=0;i<20;i++){b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),1000);}h.assertTrue(after-b.getHealth()<1,"Burst budget is shared across hits");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_05")
    public static void markedLaneCanBeDodgedAndReachesFlight(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);b.setPos(WitherGeometry.floor().add(0,24,0));p.setPos(b.position().add(0,0,14));
        b.start(WitherGeometry.Move.VERDICT);var fixed=List.copyOf(b.marks);float health=p.getHealth();p.setPos(p.position().add(8,0,0));
        for(int i=0;i<28;i++)b.tick();h.assertTrue(p.getHealth()==health&&b.marks.equals(fixed),"Moving out of fixed air lanes beats attack");
        p.setPos(fixed.get(1).add(0,-.8,0));b.start(WitherGeometry.Move.VERDICT);for(int i=0;i<28;i++)b.tick();h.assertTrue(p.getHealth()<health,"Lane hits airborne target on warning");
    }finally{clean(h);}h.succeed();}
    /**
     * Peter in the Wither's fight (docs/time-travel-plan.md, "Peter's pick and the boss scaling"): he weighs a third of a
     * fighter in its party, goes for a warding heart before its body, copies the strongest hitting key to it from the
     * powers near him, his hits count with that key, and he wears the heart down but leaves its breaking to the player.
     */
    @GameTest(template="rewind_empty",batch="wither_peter",timeoutTicks=100)
    public static void peterGoesForTheHeartsAndCountsInTheParty(GameTestHelper h){clean(h);var server=h.getLevel().getServer();
        com.jayptucker.heroesevolved.story.companion.PeterHome.reset(server);
        ServerPlayer p=player(h,16);var b=warded(h,p);var cage=p.serverLevel();var chunk=p.chunkPosition();cage.setChunkForced(chunk.x,chunk.z,true);
        // The Ossuary has only just been loaded, and a creature added to it before its creatures are can't be found yet.
        h.startSequence().thenWaitUntil(()->h.assertTrue(cage.areEntitiesLoaded(chunk.toLong())&&cage.isPositionEntityTicking(p.blockPosition()),"Waiting for the Ossuary's creatures to load"))
                .thenExecute(()->{try{peterInTheOssuary(h,p,b);}finally{cage.setChunkForced(chunk.x,chunk.z,false);com.jayptucker.heroesevolved.story.companion.PeterHome.reset(server);clean(h);}}).thenSucceed();
    }
    private static void peterInTheOssuary(GameTestHelper h,ServerPlayer p,RiftWitherEntity b){var server=h.getLevel().getServer();
        float alone=b.partyWeight(),health=b.getMaxHealth();
        com.jayptucker.heroesevolved.story.companion.PeterHome.summon(p);
        var peter=com.jayptucker.heroesevolved.story.companion.PeterHome.find(server);
        h.assertTrue(peter!=null&&peter.level()==p.level(),"Peter is in the Ossuary with them");
        b.join(p);
        h.assertTrue(Math.abs(b.partyWeight()-alone-com.jayptucker.heroesevolved.combat.BossScaling.COMPANION)<1e-4&&b.getMaxHealth()>health,
                "He weighs a third of a fighter: "+alone+" -> "+b.partyWeight()+", health "+health+" -> "+b.getMaxHealth());
        HungerHeart heart=b.hearts[0];
        h.assertTrue(heart!=null&&heart.lock()==com.jayptucker.heroesevolved.combat.BossLocks.Lock.SHIELD,"Its hearts are its ward");
        var target=com.jayptucker.heroesevolved.story.companion.PeterPick.lockTarget(peter,p.position(),64);
        h.assertTrue(target instanceof HungerHeart,"He goes for a heart before its body: "+target);
        var pick=com.jayptucker.heroesevolved.story.companion.PeterPick.against(peter,heart);
        h.assertTrue(pick.power().equals(ModAbilities.PYROKINESIS_ID)&&pick.from()==p,"Her fire breaks a ward strongly through hits: "+pick.power());
        var gift=com.jayptucker.heroesevolved.gifted.GiftedMobs.of(peter);gift.imprint(pick.power(),pick.from());
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossLocks.hitFactor(b.damageSources().mobAttack(peter),heart.lock())==com.jayptucker.heroesevolved.combat.BossLocks.STRONG_HITS,
                "His hits count with her key");
        float full=heart.getHealth();
        for(int i=0;i<40&&!heart.isRemoved();i++){heart.invulnerableTime=0;com.jayptucker.heroesevolved.story.companion.CompanionFight.strike(peter,heart,1000);}
        h.assertTrue(!heart.isRemoved()&&heart.getHealth()<full&&heart.getHealth()>=heart.getMaxHealth()*com.jayptucker.heroesevolved.story.companion.CompanionFight.BOSS_FLOOR-.01F,
                "He wears it down and leaves the breaking to her: "+full+" -> "+heart.getHealth());
    }
    @GameTest(template="rewind_empty",batch="wither_06")
    public static void anchorsBackfireOnceAndForcePhase(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);
        b.start(WitherGeometry.Move.RAIN);h.assertTrue(b.anchor()<0,"In the first phase its hearts are its ward, not its fuel");b.cancelChain();
        b.setHealth(b.getMaxHealth()*.65F);b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),1);h.assertTrue(b.phase()==2&&b.transition>0,"Threshold changes phase");
        b.transition=0;b.tick();
        for(int i=0;i<3;i++)h.assertTrue(b.hearts[i]!=null&&b.hearts[i].state()==HungerHeart.DORMANT&&b.hearts[i].lock()==null,"The broken vessel's hearts re-form asleep");
        float sleeping=b.hearts[0].getHealth();b.hearts[0].hurt(b.damageSources().playerAttack(p),20);h.assertTrue(b.hearts[0].getHealth()==sleeping,"A sleeping heart cannot be broken");
        p.setPos(WitherGeometry.heart(1).add(0,-3,3));b.start(WitherGeometry.Move.RAIN);int index=b.anchor();
        h.assertTrue(index==1&&b.hearts[index].state()==HungerHeart.FEEDING,"A heavy move lights the heart nearest its focus");
        float hp=b.getHealth();var lit=b.hearts[index];for(int i=0;i<6&&!lit.isRemoved();i++)lit.hurt(b.damageSources().playerAttack(p),20);
        h.assertTrue(lit.isRemoved()&&b.getHealth()<hp-b.getMaxHealth()*.07&&b.stagger>0,"A broken feeding heart backfires and exposes the core");
        h.assertTrue(!b.backfire(index,p)&&b.hearts[index]==null,"A spent heart cannot be farmed this phase");
        b.setHealth(b.getMaxHealth()*.32F);b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),1);b.transition=0;b.tick();
        h.assertTrue(b.phase()==3&&b.burnt()==0&&b.hearts[index]!=null,"Each later phase re-forms every heart");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_07")
    public static void solidCoverStopsNovaAndDoorwayCannotSnipe(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);ServerLevel l=(ServerLevel)b.level();b.setPos(WitherGeometry.floor().add(0,1,0));p.setPos(WitherGeometry.floor().add(0,0,9));
        for(int x=-3;x<=3;x++)for(int y=0;y<8;y++)l.setBlock(WitherGeometry.ORIGIN.offset(x,y+3,5),Blocks.BLACKSTONE.defaultBlockState(),3);
        float health=p.getHealth();b.start(WitherGeometry.Move.HORIZON);for(int i=0;i<WitherGeometry.Move.HORIZON.windup;i++)b.tick();h.assertTrue(p.getHealth()==health,"Real cover blocks the released star discharge");
        p.setPos(WitherGeometry.exit());float hp=b.getHealth();h.assertTrue(!b.hurt(b.damageSources().playerAttack(p),20)&&b.getHealth()==hp,"Return alcove cannot be used to snipe");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_08")
    public static void heavyHitsInterruptTheChain(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);p.setPos(b.position().add(0,0,6));b.start(WitherGeometry.Move.TETHER);
        for(int i=0;i<3;i++){b.clock+=8;WitherEvents.swing(p);b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),4);}
        h.assertTrue(b.casting==null&&b.stagger>0,"Three charged hits crack the stance and interrupt the chain");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_09")
    public static void retreatResetsAbandonedAttempt(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);WitherArena.sendHome(p);for(int i=0;i<401;i++)WitherArena.tick(p.getServer());
        h.assertTrue(WitherArena.boss()==null&&WitherArena.ready(),"Abandoned attempt resets but entrance remains");h.assertTrue(WitherArena.enter(p)&&WitherArena.boss()!=b,"A fresh solo attempt can follow retreat");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_10")
    public static void deathSceneDetonatesThenExitOpensWhereItDied(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);b.setPos(WitherGeometry.floor().add(6,.35,4));b.setHealth(1);p.setPos(b.position().add(0,0,6));b.hurt(b.damageSources().playerAttack(p),3);
        h.assertTrue(b.dying(),"Lethal blow starts death scene");
        for(int i=0;i<WitherGeometry.DETONATE;i++)b.tick();
        h.assertTrue(b.dying()&&WitherArena.down(p)&&p.getForcedPose()==Pose.SLEEPING,"The star's detonation knocks the fighter flat before the reward");
        for(int i=WitherGeometry.DETONATE;i<WitherGeometry.DEATH_TICKS-1;i++)b.tick();h.assertTrue(b.dying(),"Reward waits for the end of the scene");b.tick();
        h.assertTrue(!b.dying(),"Death scene ends once");
        for(int i=0;i<WitherGeometry.EXIT_OPENS+WitherGeometry.EXIT_OPEN_TICKS;i++)WitherArena.tick(p.getServer());
        Vec3 exit=WitherArena.exitPortal();
        h.assertTrue(exit!=null&&exit.multiply(1,0,1).distanceTo(new Vec3(6.5,0,4.5))<1.5,"The exit tears open where it died");
        h.assertTrue(WitherArena.inside(p)&&WitherArena.down(p),"Nobody is thrown out while still on the ground");
        for(int i=0;i<WitherGeometry.DAZE;i++)WitherArena.tick(p.getServer());
        h.assertTrue(!WitherArena.down(p)&&p.getForcedPose()!=Pose.SLEEPING,"The fighter comes to");
        p.setPos(new Vec3(exit.x,WitherGeometry.floor().y,exit.z));WitherArena.tick(p.getServer());
        h.assertTrue(!WitherArena.inside(p),"Walking into the exit goes home");
        for(int i=0;i<30;i++)WitherArena.tick(p.getServer());
        h.assertTrue(!WitherArena.busy(p.getServer()),"The Ossuary and its breach close once everyone has left");
        h.assertTrue(p.getInventory().countItem(Items.NETHER_STAR)==1&&p.getInventory().countItem(ModItems.FRACTURED_STAR.get())==1,"One Nether Star and participant fragment go home with the fighter");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_11")
    public static void savedReturnsAndDropsSurviveReload(GameTestHelper h){
        var data=new WitherData();UUID id=UUID.randomUUID();var home=new WitherData.Home(h.getLevel().dimension(),new Vec3(100,72,-20),35,-10);data.source(home);data.home(id,home);data.stash(id,new ItemStack(Items.DIAMOND,4),h.getLevel().registryAccess());data.win(id);
        var loaded=WitherData.load(data.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(loaded.source.equals(home)&&loaded.home(id).equals(home),"Entrance and exact home survive NBT reload");h.assertTrue(loaded.take(id,h.getLevel().registryAccess()).getFirst().getCount()==4&&!loaded.win(id),"Items and first-victory record survive restart");h.assertTrue(loaded.take(id,h.getLevel().registryAccess()).isEmpty(),"Stash pays only once");h.succeed();
    }
    @GameTest(template="rewind_empty",batch="wither_12")
    public static void secondSummoningRefundsInsteadOfEscaping(GameTestHelper h){
        clean(h);ready(h);Vec3 at=Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5,2,5)));
        WitherBoss duplicate=EntityType.WITHER.create(h.getLevel());duplicate.moveTo(at);duplicate.makeInvulnerable();
        h.assertTrue(!h.getLevel().addFreshEntity(duplicate),"Second summoning cannot create unsafe vanilla boss");
        h.runAtTickTime(3,()->{try{
            var drops=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(BlockPos.containing(at)).inflate(8));
            h.assertTrue(drops.stream().filter(e->e.getItem().is(Items.SOUL_SAND)).mapToInt(e->e.getItem().getCount()).sum()==4,"Soul body refunded");
            h.assertTrue(drops.stream().filter(e->e.getItem().is(Items.WITHER_SKELETON_SKULL)).mapToInt(e->e.getItem().getCount()).sum()==3,"Three skulls refunded");
        }finally{clean(h);}h.succeed();});
    }
    @GameTest(template="rewind_empty",batch="wither_13")
    public static void powerAnswersAndOwnedChunkTickets(GameTestHelper h){clean(h);
        ServerLevel cage=h.getLevel().getServer().getLevel(WitherGeometry.DIMENSION);cage.setChunkForced(-3,-3,true);
        ServerPlayer p=null;
        try{
            p=player(h,16);var b=fight(h,p);
            h.assertTrue(!com.jayptucker.heroesevolved.cryo.CryoService.freezeSolid(b,120,p)&&!com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(b),"Boss chills instead of being frozen solid");
            h.assertTrue(com.jayptucker.heroesevolved.phasing.DensityService.immovable(b),"Boss is not embedded or lifted");
            p.setPos(WitherGeometry.floor().add(0,2,12));p.setYRot(0);p.setXRot(0);
            com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(p,999);
            h.assertTrue(com.jayptucker.heroesevolved.speed.SpeedWindArms.start(p),"Wind Arms can answer skull rain");
            var skull=ModEntities.RIFT_SKULL.get().create(cage);skull.setOwner(b);skull.setPos(p.getEyePosition().add(0,0,5));skull.setDeltaMovement(0,0,-1);
            h.assertTrue(com.jayptucker.heroesevolved.speed.SpeedWindArms.catchShot(cage,skull,skull.position(),skull.position().add(0,0,-1))&&skull.getOwner()==p,"Real boss skull can be redirected by Wind Arms");skull.discard();
            WitherArena.reset(p.getServer(),false);h.assertTrue(cage.getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(-3,-3)),"Operator-owned ticket survives encounter cleanup");
        }finally{if(p!=null)com.jayptucker.heroesevolved.speed.SpeedWindArms.stop(p);clean(h);cage.setChunkForced(-3,-3,false);}h.succeed();
    }
    @GameTest(template="rewind_empty",batch="wither_14")
    public static void actualDeathDropsAreReturnedOnce(GameTestHelper h){clean(h);
        boolean keep=h.getLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY);
        try{
            ServerPlayer p=player(h,16,true);fight(h,p);p.serverLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY).set(false,p.getServer());
            p.hasChangedDimension(); // Stand in for the client's completed dimension-transfer acknowledgement.
            p.getInventory().add(new ItemStack(Items.DIAMOND,5));p.hurt(p.damageSources().genericKill(),1000);
            h.assertTrue(!p.isAlive(),"Fighter actually died");
            var returned=WitherData.get(p.getServer()).take(p.getUUID(),p.registryAccess());
            h.assertTrue(returned.stream().filter(s->s.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum()==5,"Real death event saved belongings before arena reset");
            h.assertTrue(WitherData.get(p.getServer()).take(p.getUUID(),p.registryAccess()).isEmpty(),"Death stash cannot pay twice");
        }finally{h.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY).set(keep,h.getLevel().getServer());clean(h);}h.succeed();
    }
    @GameTest(template="rewind_empty",batch="wither_15",timeoutTicks=180)
    public static void skullImpactHonorsCircularWarning(GameTestHelper h){clean(h);
        ServerPlayer p=player(h,16);var boss=fight(h,p);Vec3 impact=WitherGeometry.floor().add(0,.8,20);
        p.setPos(impact.add(2.1,-.8,2.1));
        h.runAtTickTime(100,()->{try{
            float before=p.getHealth();RiftSkull first=ModEntities.RIFT_SKULL.get().create(p.level());first.setOwner(boss);first.setPos(impact);
            first.onHit(new BlockHitResult(impact,net.minecraft.core.Direction.UP,BlockPos.containing(impact),false));
            h.assertTrue(p.getHealth()==before,"Corner of broad-phase box is outside circular rain warning");
            p.setPos(impact.add(0,-.8,0));p.invulnerableTime=0;
            RiftSkull second=ModEntities.RIFT_SKULL.get().create(p.level());second.setOwner(boss);second.setPos(impact);
            second.onHit(new BlockHitResult(impact,net.minecraft.core.Direction.UP,BlockPos.containing(impact),false));
            h.assertTrue(p.getHealth()<before,"Standing inside impact circle is hit");
        }finally{clean(h);}h.succeed();});
    }
    @GameTest(template="rewind_empty",batch="wither_16")
    public static void lungeFollowsItsMarkedAirLane(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);b.setPos(WitherGeometry.floor().add(0,25,0));p.setPos(b.position().add(0,0,14));
        float health=p.getHealth();b.start(WitherGeometry.Move.LUNGE);Vec3 mark=b.marks.getFirst(),from=b.castFrom;
        for(int i=0;i<WitherGeometry.Move.LUNGE.windup+WitherGeometry.LUNGE_TICKS;i++)b.tick();
        h.assertTrue(b.position().add(0,3,0).distanceTo(mark)<.5,"Actual swept lunge follows fixed warning endpoint");
        h.assertTrue(b.getY()>WitherGeometry.floor().y+20&&p.getHealth()<health,"Lunge engages a flying opponent without dropping to ground");
        h.assertTrue(Math.abs(from.y-mark.y)<4,"Warning commits to the opponent's aerial body height");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_17")
    public static void activeBossClosesDistanceAndChainsAttacks(GameTestHelper h){clean(h);try{
        var p=player(h,16);var b=fight(h,p);b.still(false);b.rest=0;p.setPos(WitherGeometry.floor().add(0,0,27));double initial=b.distanceTo(p),closest=initial;
        for(int i=0;i<600;i++){p.setHealth(20);b.tick();closest=Math.min(closest,b.distanceTo(p));}
        h.assertTrue(closest<initial-8,"Active pursuit closes a meaningful part of the arena");h.assertTrue(b.attacksLanded()>=8,"Thirty seconds contains multiple complete attack chains");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_18")
    public static void phaseChainsChangeTheirJobsAndBodyHasBossScale(GameTestHelper h){clean(h);try{
        var b=fight(h,player(h,16));h.assertTrue(b.getBbHeight()>8&&b.getBbWidth()>5,"Arena creature is visibly and physically imposing");
        var close=List.of(WitherGeometry.chain(1,0,5,false));var far=List.of(WitherGeometry.chain(1,0,25,false));var high=List.of(WitherGeometry.chain(1,0,12,true));
        h.assertTrue(close.getFirst()==WitherGeometry.Move.BITE&&far.getFirst()==WitherGeometry.Move.RAIN&&high.getFirst()==WitherGeometry.Move.TETHER,"Close, distant and airborne fighters get different openings");
        h.assertTrue(List.of(WitherGeometry.chain(2,0,5,false)).contains(WitherGeometry.Move.SLAM)&&List.of(WitherGeometry.chain(2,0,12,false)).contains(WitherGeometry.Move.SPIRES)
                &&List.of(WitherGeometry.chain(3,2,5,false)).contains(WitherGeometry.Move.HORIZON),"Later phases add distinct linked threats");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_19")
    public static void chargeTravelsOverTicksAndCannotHitOnePlayerRepeatedly(GameTestHelper h){clean(h);try{
        var p=player(h,16);var b=fight(h,p);p.setPos(WitherGeometry.floor().add(0,0,22));b.start(WitherGeometry.Move.LUNGE);Vec3 initial=b.position();
        for(int i=0;i<WitherGeometry.Move.LUNGE.windup;i++)b.tick();h.assertTrue(b.position().distanceTo(initial)<.01&&b.motionTicks>0,"Windup starts a committed motion rather than teleporting");
        for(int i=0;i<WitherGeometry.LUNGE_TICKS;i++){Vec3 before=b.position();b.tick();h.assertTrue(b.position().distanceTo(before)<=3.61,"Every charge step fits native motion bounds");}
        h.assertTrue(b.motionTicks==0&&(b.spent>0||b.crash>0)&&b.motionHit.size()<=1,"Charge brakes (or crashes) into recovery and hits a fighter at most once");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_20")
    public static void slamReallyLiftsAndLandsAtItsFixedMark(GameTestHelper h){clean(h);try{
        var p=player(h,16);var b=fight(h,p);p.setPos(WitherGeometry.floor().add(0,0,12));double start=b.getY();b.start(WitherGeometry.Move.SLAM);Vec3 fixed=b.marks.getFirst();
        for(int i=0;i<WitherGeometry.Move.SLAM.windup;i++)b.tick();h.assertTrue(b.getY()>start+8&&p.getHealth()==20,"Body lifts before descent and cannot hit early");
        p.setPos(p.position().add(12,0,0));for(int i=0;i<WitherGeometry.SLAM_TICKS;i++)b.tick();h.assertTrue(b.position().distanceTo(fixed.add(0,.3,0))<.5&&p.getHealth()==20,"Slam lands on the original warning and a dodge works");
        b.cancelChain();b.recovery=0;b.setPos(WitherGeometry.floor().add(0,.35,0));p.setPos(WitherGeometry.floor().add(0,0,12));b.start(WitherGeometry.Move.SLAM);
        for(int i=0;i<WitherGeometry.Move.SLAM.windup;i++)b.tick();p.serverLevel().setBlock(p.blockPosition().above(4),Blocks.BLACKSTONE.defaultBlockState(),3);
        for(int i=0;i<WitherGeometry.SLAM_TICKS;i++)b.tick();h.assertTrue(b.getY()>p.getY()+3&&p.getHealth()==20,"A blocked descent cannot deliver a phantom impact through cover");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_21")
    public static void ordinaryJumpClearsPulse(GameTestHelper h){clean(h);try{
        var p=player(h,16);var b=fight(h,p);p.setPos(WitherGeometry.floor().add(0,1.15,12));b.start(WitherGeometry.Move.PULSE);for(int i=0;i<50;i++)b.tick();h.assertTrue(p.getHealth()==20,"Normal jump height clears the pressure front");
        p.setPos(WitherGeometry.floor().add(0,0,12));b.start(WitherGeometry.Move.PULSE);for(int i=0;i<50;i++)b.tick();h.assertTrue(p.getHealth()<20,"Standing in the same lane is struck");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_22")
    public static void anchorRemainsCounterableAfterItsInitialAttack(GameTestHelper h){clean(h);try{
        var p=player(h,16);var b=fight(h,p);b.operatorPhase();b.transition=0;b.tick();b.start(WitherGeometry.Move.RAIN);int anchor=b.anchor();for(int i=0;i<80;i++)b.tick();
        h.assertTrue(b.casting==null&&b.anchor()==anchor,"Feed remains visible beyond the short rain windup");h.assertTrue(b.backfire(anchor,p)&&b.stagger>0,"A solo fighter can reach the focus and still backfire it");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_23")
    public static void oneHeavyHitCannotKeepBossPermanentlyInterrupted(GameTestHelper h){clean(h);try{
        var p=player(h,16);var b=fight(h,p);p.setPos(b.position().add(0,0,6));b.start(WitherGeometry.Move.VERDICT);WitherEvents.swing(p);b.hurt(b.damageSources().playerAttack(p),4);
        h.assertTrue(b.casting==WitherGeometry.Move.VERDICT&&b.stance()==1,"Single routine charged hit cracks stance without deleting the attack");
        b.clock+=8;b.invulnerableTime=0;WitherEvents.swing(p);b.hurt(b.damageSources().playerAttack(p),4);b.clock+=8;b.invulnerableTime=0;WitherEvents.swing(p);b.hurt(b.damageSources().playerAttack(p),4);
        h.assertTrue(b.casting==null&&b.stagger>0&&b.stance()==0,"Sustained coordinated pressure earns a true chain break");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_24")
    public static void exposedRainWarnsAllSkullLandingPositions(GameTestHelper h){clean(h);try{
        var p=player(h,16);var b=fight(h,p);b.start(WitherGeometry.Move.RAIN);h.assertTrue(b.marks.size()==3,"Solo rain has a readable small constellation");var fixed=List.copyOf(b.marks);
        h.assertTrue(fixed.stream().anyMatch(mark->mark.distanceTo(p.position().add(0,.8,0))<.01),"Rain threatens the original position, so standing still is not a free safe spot");
        for(int i=0;i<WitherGeometry.Move.RAIN.windup;i++)b.tick();h.assertTrue(b.skulls.size()==fixed.size(),"Each released skull had its own warning");
        for(int i=0;i<fixed.size();i++)h.assertTrue(b.skulls.get(i).position().multiply(1,0,1).distanceTo(fixed.get(i).multiply(1,0,1))<.01,"Skull falls on the committed horizontal mark");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_25")
    public static void largePartyPreservesEffectiveHealthAboveAttributeCeiling(GameTestHelper h){clean(h);try{
        var p=player(h,16);var b=fight(h,p);b.setHealth((float)(RiftWitherEntity.BASE_HEALTH/2));for(int i=0;i<4;i++)WitherArena.enter(player(h,16));
        h.assertTrue(b.getMaxHealth()==1000&&Math.abs(b.getHealth()/b.getMaxHealth()-.5)<.001&&b.effectiveHealth==(float)(RiftWitherEntity.BASE_HEALTH*3),"Five fighters keep the full effective pool and existing health fraction");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_26")
    public static void anchorGlassHasRealReachableOpenFaces(GameTestHelper h){clean(h);try{
        var p=player(h,16);var b=warded(h,p);for(int i=0;i<3;i++){
            h.assertTrue(b.hearts[i]!=null&&b.hearts[i].state()==HungerHeart.WARDING&&b.hearts[i].position().distanceTo(WitherGeometry.heart(i))<.01,"Each pylon holds a warding heart in its cradle");
            for(Vec3 side:List.of(new Vec3(0,-.88,2.4),new Vec3(2.4,-.88,0),new Vec3(0,-.88,-2.4),new Vec3(-2.4,-.88,0))){
                Vec3 eye=WitherGeometry.heartCenter(i).add(side);
                var hit=p.serverLevel().clip(new net.minecraft.world.level.ClipContext(eye,WitherGeometry.heartCenter(i),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,net.minecraft.world.phys.shapes.CollisionContext.empty()));
                h.assertTrue(hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS,"The cradle is open on every side: nothing between a fighter on the plate and the heart");
            }
        }
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_27")
    public static void sideHeadShotWarnsThenUsesItsCommittedTarget(GameTestHelper h){clean(h);try{
        var p=player(h,16);var b=fight(h,p);p.setPos(WitherGeometry.floor().add(10,0,12));Vec3 target=p.position().add(0,.8,0);b.startSideShot(1,target);Vec3 mouth=b.sideOrigin;
        for(int i=0;i<WitherGeometry.HEAD_WINDUP-1;i++)b.tick();h.assertTrue(b.skulls.isEmpty(),"Independent side head does not fire before its cue finishes");p.setPos(p.position().add(6,0,0));b.tick();
        h.assertTrue(b.skulls.size()==1&&b.skulls.getFirst().position().distanceTo(mouth)<.01,"Skull comes from the actual prepared mouth");h.assertTrue(b.skulls.getFirst().getDeltaMovement().normalize().dot(target.subtract(mouth).normalize())>.999,"Projectile uses the fixed warning, not a late retarget");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_28",timeoutTicks=180)
    public static void adminCatalogueAndPermissionChecksCoverWither(GameTestHelper h){clean(h);try{
        var p=player(h,16);var entries=com.jayptucker.heroesevolved.admin.AdminEvents.describe(p.getServer(),p);var entry=entries.stream().filter(e->e.id().equals("wither")).findFirst().orElseThrow();
        h.assertTrue(entry.starts().size()==7&&entry.scope().contains("all fighters"),"Console exposes scoped start, entry, phase, finish, ward, speech and hard-mode controls");
        com.jayptucker.heroesevolved.admin.AdminService.handle(p,new com.jayptucker.heroesevolved.network.AdminActionPayload(com.jayptucker.heroesevolved.network.AdminActionPayload.Action.EVENT_START,p.getUUID(),"wither",0));
        h.assertTrue(!WitherArena.busy(p.getServer()),"An untrusted event payload cannot create a breach");ready(h);
        com.jayptucker.heroesevolved.admin.AdminService.handle(p,new com.jayptucker.heroesevolved.network.AdminActionPayload(com.jayptucker.heroesevolved.network.AdminActionPayload.Action.EVENT_CANCEL,p.getUUID(),"wither",0));
        h.assertTrue(WitherArena.busy(p.getServer()),"An untrusted event payload cannot cancel another party's encounter");
        h.assertTrue(com.jayptucker.heroesevolved.admin.AdminEvents.start(p.getServer(),p,"wither",999).equals("Unknown event or start option."),"Unknown variants are rejected");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_29",timeoutTicks=180)
    public static void cancellationAlsoStopsQueuedFormation(GameTestHelper h){clean(h);var p=player(h,16);
        h.assertTrue(WitherArena.start(p.serverLevel(),p.position().add(7,0,0),0),"Formation queued");WitherArena.reset(p.getServer(),false);
        h.runAtTickTime(145,()->{try{h.assertTrue(!WitherArena.busy(p.getServer())&&!WitherArena.ready(),"Cancelled queued formation cannot reopen a breach");}finally{clean(h);}h.succeed();});
    }
    @GameTest(template="rewind_empty",batch="wither_30")
    public static void arrivalFallsOutOfItsTearAndCannotBeHurtUntilItLands(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);ready(h);h.assertTrue(WitherArena.enter(p),"Entry");var b=WitherArena.boss();b.still(true);b.holdOff(10000);
        h.assertTrue(b.arriving()&&b.getY()>WitherGeometry.floor().y+5&&b.gate()!=null,"It begins up in the tear over the dais");
        float hp=b.getHealth();h.assertTrue(!b.hurt(b.damageSources().playerAttack(p),5)&&b.getHealth()==hp,"Invulnerable while it arrives");
        for(int i=0;i<WitherGeometry.ARRIVAL_LAND+1;i++)b.tick();
        h.assertTrue(Math.abs(b.getY()-WitherGeometry.floor().y-.3)<.2,"It lands on the dais");
        for(int i=WitherGeometry.ARRIVAL_LAND+1;i<WitherGeometry.ARRIVAL_TICKS+1;i++)b.tick();
        h.assertTrue(!b.arriving()&&b.gate()==null,"The arrival ends and its tear shuts");
        b.invulnerableTime=0;h.assertTrue(b.speaking()&&!b.hurt(b.damageSources().playerAttack(p),5),"Then it speaks, and can't be hurt while it does");
        b.tick();h.assertTrue(b.told.getOrDefault(p.getUUID(),-1)==0,"Its first line reaches the fighter");
        for(int i=0;i<WitherSpeech.GAP*3;i++)b.tick();
        ServerPlayer q=player(h,16);h.assertTrue(WitherArena.enter(q),"A second fighter comes in partway");b.tick();
        h.assertTrue(b.told.getOrDefault(q.getUUID(),-1)==3,"They hear the line it is on, not the start ("+b.told.get(q.getUUID())+")");
        q.teleportTo(WitherGeometry.floor().x,WitherGeometry.floor().y,WitherGeometry.floor().z-4);b.tick();
        h.assertTrue(q.position().subtract(WitherGeometry.floor()).horizontalDistance()>WitherSpeech.HOLD-1.5,"Nobody may come near it while it speaks");
        while(b.speaking())b.tick();
        b.invulnerableTime=0;h.assertTrue(b.hurt(b.damageSources().playerAttack(p),5),"Then it can be fought");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_31")
    public static void raisedShieldStandsUpToTheDetonation(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16),q=player(h,16);var b=fight(h,p);WitherArena.enter(q);
        p.setPos(b.position().add(0,0,8));q.setPos(b.position().add(0,0,-8));
        q.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.SHIELD));
        q.setYRot(0);q.setYHeadRot(0);q.setXRot(0);q.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
        try{Field held=LivingEntity.class.getDeclaredField("useItemRemaining");held.setAccessible(true);held.setInt(q,q.getUseItem().getUseDuration(q)-10);}catch(ReflectiveOperationException e){throw new AssertionError(e);}
        h.assertTrue(q.isBlocking(),"The second fighter has a shield raised toward the star");
        b.operatorDefeat();for(int i=0;i<=WitherGeometry.DETONATE;i++)b.tick();
        h.assertTrue(WitherArena.down(p)&&p.getForcedPose()==Pose.SLEEPING,"Without a shield the blast knocks a fighter flat");
        h.assertTrue(!WitherArena.down(q)&&q.getForcedPose()!=Pose.SLEEPING,"A raised shield facing the blast keeps its holder standing");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_32")
    public static void chargeBaitedIntoAPillarCrashesAndStuns(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);int[] pillar=WitherGeometry.PILLARS[0];
        Vec3 face=WitherGeometry.floor().add(pillar[0]+.5,0,pillar[1]+.5-pillar[2]-1.5);
        b.setPos(face.add(0,.35,-13));p.setPos(face);b.start(WitherGeometry.Move.LUNGE);
        h.assertTrue(b.lungeCrash,"The warning already knows the lane ends in stone");
        for(int i=0;i<WitherGeometry.Move.LUNGE.windup+WitherGeometry.LUNGE_TICKS;i++)b.tick();
        h.assertTrue(b.crash>0&&b.exposed(),"It crashes into the pillar and is stunned with its chest open");
        float hp=b.getHealth();b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),4);
        h.assertTrue(hp-b.getHealth()>4.0F,"A crashed Wither takes more (4 through its armour alone would be under 3.5)");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_33")
    public static void phaseRoarThrowsFightersBackAndLightsTheChannels(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);p.setPos(b.position().add(0,0,5));
        b.setHealth(b.getMaxHealth()*.65F);b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),1);
        h.assertTrue(b.phase()==2&&b.transition>0&&p.getDeltaMovement().horizontalDistance()>.5,"The roar throws a close fighter back");
        h.assertTrue(b.minions.size()>=1,"Skeletal flankers answer the broken vessel");
        for(int i=0;i<WitherGeometry.CHANNEL_RUN+4;i++)WitherArena.tick(p.getServer());
        var bp=Blueprint.load("wither_cage");BlockPos channel=WitherGeometry.ORIGIN.offset(bp.markerOffsets("wither:channel").getFirst());
        h.assertTrue(p.serverLevel().getBlockState(channel).is(Blocks.PURPLE_STAINED_GLASS)&&p.serverLevel().getBlockState(channel.below()).is(Blocks.PEARLESCENT_FROGLIGHT),
                "The star's light runs down the floor's channels in the second phase: lit glass over a bed of light");
        h.assertTrue(p.serverLevel().getBlockState(WitherGeometry.ORIGIN.offset(bp.markerOffsets("wither:node").getFirst())).is(Blocks.PEARLESCENT_FROGLIGHT),"Its lamps turn with it");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_34")
    public static void broodIsSpewedOntoItsMarksFightsAndLeavesNothing(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);p.setPos(WitherGeometry.floor().add(0,0,12));
        h.assertTrue(List.of(WitherGeometry.chain(1,0,25,false)).contains(WitherGeometry.Move.BROOD),"It spews its brood at distant fighters");
        b.start(WitherGeometry.Move.BROOD);var marks=List.copyOf(b.marks);
        h.assertTrue(marks.size()==WitherGeometry.broodCount(1,1),"Phase one spews two for a solo fighter");
        h.assertTrue(marks.stream().allMatch(m->m.distanceTo(p.position())<5&&m.distanceTo(p.position())>1.5),"Every mark is beside the fighter, not on them");
        for(int i=0;i<WitherGeometry.Move.BROOD.windup;i++)b.tick();
        h.assertTrue(b.spews.size()==marks.size()&&b.minions.size()==marks.size(),"They are thrown out of its mouth");
        h.assertTrue(b.spews.getFirst().mob().getY()>WitherGeometry.floor().y+4,"In flight they leave from up at its mouth");
        for(int i=0;i<WitherGeometry.BROOD_FLIGHT;i++)b.tick();
        h.assertTrue(b.spews.isEmpty(),"Every one has landed");
        for(int i=0;i<marks.size();i++){var m=b.minions.get(i);
            h.assertTrue(m.position().distanceTo(marks.get(i))<.6&&!m.isNoAi()&&!m.isInvulnerable()&&m.getPersistentData().getBoolean(WitherMoves.BROOD),"Each lands on its own mark and then fights");}
        h.assertTrue(!b.broodReady(),"A cooldown follows a brood");
        var first=b.minions.getFirst();Vec3 at=first.position();first.hurt(first.damageSources().playerAttack(p),1000);
        h.assertTrue(p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(BlockPos.containing(at)).inflate(3)).isEmpty(),"The brood drops nothing to farm");
        var second=b.minions.get(1);second.tickCount=WitherGeometry.BROOD_LIFE+1;b.tick();
        h.assertTrue(second.isRemoved(),"It crumbles when its time is up");
        b.clock+=100000;
        for(int i=0;i<WitherGeometry.broodCap(1);i++){var extra=EntityType.WITHER_SKELETON.create(p.serverLevel());extra.moveTo(WitherGeometry.floor().add(i,0,-6));p.serverLevel().addFreshEntity(extra);b.minions.add(extra);}
        h.assertTrue(!b.broodReady(),"Never more than the cap on the floor at once");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_35")
    public static void laterPhasesAreFasterAndFeintsHoldLonger(GameTestHelper h){
        var bite=WitherGeometry.Move.BITE;
        int one=WitherGeometry.castWindup(bite,1,1,false),two=WitherGeometry.castWindup(bite,2,1,false),three=WitherGeometry.castWindup(bite,3,1,false);
        h.assertTrue(one==bite.windup&&two<one&&three<two,"Each phase winds up faster");
        h.assertTrue(WitherGeometry.castWindup(bite,2,3,false)>two&&WitherGeometry.castWindup(bite,1,3,false)==one,"From the second phase every third bite is a held feint");
        h.assertTrue(WitherGeometry.castWindup(WitherGeometry.Move.VERDICT,2,3,false)==WitherGeometry.castWindup(WitherGeometry.Move.VERDICT,2,1,false),"Beams never feint");
        h.assertTrue(WitherGeometry.castWindup(WitherGeometry.Move.VERDICT,3,1,true)<WitherGeometry.castWindup(WitherGeometry.Move.VERDICT,3,1,false),"Starving is faster still");
        h.assertTrue(WitherGeometry.castWindup(bite,3,1,true)>=WitherGeometry.floor(bite),"...but never under a move's reading time");
        h.assertTrue(WitherGeometry.damage(WitherGeometry.Move.SLAM,3)>WitherGeometry.damage(WitherGeometry.Move.SLAM,1)&&WitherGeometry.damage(WitherGeometry.Move.HORIZON,1)>=20,"Its hits grow with the phases, and its discharge is near-lethal");
        h.succeed();
    }
    @GameTest(template="rewind_empty",batch="wither_36")
    public static void itsBiteReallyHurtsAndWithers(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);b.setYRot(0);p.setPos(b.position().add(0,0,6));float before=p.getHealth();
        b.start(WitherGeometry.Move.BITE);for(int i=0;i<WitherGeometry.Move.BITE.windup;i++)b.tick();
        h.assertTrue(before-p.getHealth()>=5.5F&&p.hasEffect(net.minecraft.world.effect.MobEffects.WITHER),"A bite takes a big bite out of a fighter and withers them");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_38")
    public static void everyPowerHasAStrongAnswerInEveryPhase(GameTestHelper h){
        var all=List.of(ModAbilities.PYROKINESIS_ID,ModAbilities.CRYOKINESIS_ID,ModAbilities.ELECTROKINESIS_ID,ModAbilities.HYDROKINESIS_ID,ModAbilities.SUPERSPEED_ID,
                ModAbilities.FLIGHT_ID,ModAbilities.PHASING_ID,ModAbilities.SONIC_RESONANCE_ID,ModAbilities.TELEPATHY_ID,ModAbilities.TELEKINESIS_ID,ModAbilities.TIME_MANIPULATION_ID,
                ModAbilities.RADIATION_ID,ModAbilities.REGENERATION_ID,ModAbilities.PHASING_ID,ModAbilities.INVISIBILITY_ID,ModAbilities.MIMICRY_ID,ModAbilities.SHAPESHIFTING_ID,
                ModAbilities.MATTER_ASSEMBLY_ID,ModAbilities.VIBE_ID,ModAbilities.AMPLIFICATION_ID);
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossLocks.powers().containsAll(all)&&all.size()==20,"The lock table knows all twenty powers");
        for(var power:all)for(int phase=1;phase<=3;phase++){
            boolean strong=false;
            for(var lock:WitherGeometry.locks(phase)){var key=com.jayptucker.heroesevolved.combat.BossLocks.key(power,lock);strong|=key!=null&&key.strong();}
            h.assertTrue(strong,power+" has a strong answer in phase "+phase);
        }
        for(int phase=1;phase<=3;phase++)for(var lock:WitherGeometry.locks(phase)){
            Set<com.jayptucker.heroesevolved.combat.BossLocks.Role> roles=new HashSet<>();int keys=0;
            for(var power:all){var key=com.jayptucker.heroesevolved.combat.BossLocks.key(power,lock);if(key!=null){keys++;roles.add(key.role());}}
            h.assertTrue(keys>=3&&roles.size()>=2,lock+" has at least three power answers in more than one role");
        }
        h.succeed();
    }
    @GameTest(template="rewind_empty",batch="wither_39")
    public static void wardQuartersBlowsAndHoldsTheGate(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=warded(h,p);p.setPos(b.position().add(0,0,6));
        h.assertTrue(b.ward&&b.wardHearts()==3&&b.warded(),"It arrives warded by three hearts");
        float hp=b.getHealth();b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),20);float warded=hp-b.getHealth();
        b.setHealth(b.getMaxHealth()*.705F);
        for(int i=0;i<20;i++){b.clock+=20;b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),40);}
        h.assertTrue(b.getHealth()>=b.getMaxHealth()*WitherGeometry.WARD_GATE-.01F&&b.phase()==1,"The ward holds the line: it cannot be brought below seven tenths");
        b.setHealth(b.getMaxHealth());b.clock+=40;b.unward();hp=b.getHealth();b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),20);float open=hp-b.getHealth();
        h.assertTrue(warded>0&&warded<open*.3F,"While three hearts feed it, the ward takes three quarters of every blow ("+warded+" vs "+open+")");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_40")
    public static void heartsCountPowersOverPlainWeapons(GameTestHelper h){clean(h);try{
        ServerPlayer pyro=player(h,16),mind=player(h,16,ModAbilities.TELEPATHY_ID);var b=warded(h,pyro);WitherArena.enter(mind);
        var heart=b.hearts[0];float max=heart.getMaxHealth();
        heart.hurt(b.damageSources().playerAttack(pyro),4);h.assertTrue(Math.abs(max-heart.getHealth()-4*com.jayptucker.heroesevolved.combat.BossLocks.STRONG_HITS)<.01,"A pyrokinetic's blows break a heart two and a half times over");
        float before=heart.getHealth();heart.hurt(b.damageSources().playerAttack(mind),4);h.assertTrue(Math.abs(before-heart.getHealth()-4)<.01,"Any power's blow counts in full");
        pyro.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));before=heart.getHealth();heart.hurt(b.damageSources().playerAttack(pyro),4);
        h.assertTrue(Math.abs(before-heart.getHealth()-2)<.01,"A blade does half: plain weapons are the slow answer");
        float boss=b.getHealth();b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(pyro),10);float blade=boss-b.getHealth();
        pyro.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);b.clock+=40;boss=b.getHealth();b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(pyro),10);
        h.assertTrue(blade<(boss-b.getHealth())*.7F,"Its body takes less from a blade than from a power");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_41",timeoutTicks=200)
    public static void aimedPowersAnswerAHeart(GameTestHelper h){clean(h);
        ServerPlayer tech=player(h,16,ModAbilities.MIMICRY_ID);var b=warded(h,tech);var heart=b.hearts[2];
        h.runAtTickTime(100,()->{try{
        tech.setPos(WitherGeometry.heart(2).add(0,-2.5,-7));look(tech,heart.aimPoint());float max=heart.getMaxHealth();
        com.jayptucker.heroesevolved.combat.BossLocks.used(tech,ModAbilities.MIMICRY_ID,"test",20);
        h.assertTrue(Math.abs(max*(1-com.jayptucker.heroesevolved.combat.BossLocks.STRONG_AIMED)-heart.getHealth())<.01,"An empath severs a heart it looks at: two fifths at once ("+heart.getHealth()+" of "+max+", lock "+heart.lock()+", key "+com.jayptucker.heroesevolved.combat.BossLocks.key(tech,com.jayptucker.heroesevolved.combat.BossLocks.Lock.SHIELD)+", level "+(tech.level()==heart.level())+", eye "+tech.getEyePosition()+" look "+tech.getLookAngle()+" heart "+heart.aimPoint()+")");
        float after=heart.getHealth();com.jayptucker.heroesevolved.combat.BossLocks.used(tech,ModAbilities.MIMICRY_ID,"test",20);
        h.assertTrue(heart.getHealth()==after,"The same heart can't be answered again at once");
        tech.setPos(WitherGeometry.heart(1).add(0,-2.5,7));look(tech,b.hearts[1].aimPoint());com.jayptucker.heroesevolved.combat.BossLocks.used(tech,ModAbilities.MIMICRY_ID,"test",2);
        h.assertTrue(b.hearts[1].getHealth()==b.hearts[1].getMaxHealth(),"A trifling use (under eight stamina) is not an answer");
        look(tech,tech.position().add(0,0,-10));com.jayptucker.heroesevolved.combat.BossLocks.used(tech,ModAbilities.MIMICRY_ID,"test",20);
        h.assertTrue(b.hearts[1].getHealth()==b.hearts[1].getMaxHealth(),"It must be aimed at the heart");
        ServerPlayer pyro=player(h,16);WitherArena.enter(pyro);pyro.setPos(tech.position());look(pyro,b.hearts[1].aimPoint());
        com.jayptucker.heroesevolved.combat.BossLocks.used(pyro,ModAbilities.PYROKINESIS_ID,"test",20);
        h.assertTrue(b.hearts[1].getHealth()==b.hearts[1].getMaxHealth(),"A power whose key is its blows has nothing to aim");
    
        }finally{clean(h);}h.succeed();});
    }
    @GameTest(template="rewind_empty",batch="wither_42")
    public static void breakingAllHeartsShattersTheWardAndAHeartReforms(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=warded(h,p);
        var first=b.hearts[0];first.take(first.getMaxHealth()+1,p);
        h.assertTrue(b.hearts[0]==null&&b.mendAt[0]>b.clock&&b.ward&&b.wardHearts()==2,"One broken heart thins the ward and starts to re-form");
        b.clock=b.mendAt[0];b.tick();h.assertTrue(b.hearts[0]!=null&&b.hearts[0].state()==HungerHeart.WARDING,"Left alone, a broken heart re-forms while the ward stands");
        b.setPos(WitherGeometry.floor().add(0,9,0));double high=b.getY();
        for(int i=0;i<3;i++)b.hearts[i].take(1000,p);
        h.assertTrue(!b.ward&&b.crash>0&&b.exposed()&&!b.warded(),"Break all three and the ward shatters, throwing it down");
        for(int i=0;i<12;i++)b.tick();
        h.assertTrue(b.getY()<high-5&&!b.warded(),"It falls to the floor");
        for(int i=0;i<3;i++)h.assertTrue(b.hearts[i]==null&&b.mendAt[i]<0,"With the ward gone, the cradles stay dark for the rest of the phase");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_43",timeoutTicks=200)
    public static void returnedSkullShattersAHeartAndHitsPastTheWard(GameTestHelper h){clean(h);
        ServerPlayer p=player(h,16);var b=warded(h,p);ServerLevel cage=p.serverLevel();
        h.runAtTickTime(100,()->{try{
        var mine=ModEntities.RIFT_SKULL.get().create(cage);mine.setOwner(b);Vec3 at=WitherGeometry.heartCenter(1);mine.setPos(at);
        mine.onHit(new BlockHitResult(at,net.minecraft.core.Direction.UP,BlockPos.containing(at),false));
        h.assertTrue(b.hearts[1]!=null&&b.hearts[1].getHealth()==b.hearts[1].getMaxHealth(),"Its own skulls never break its hearts");
        var back=ModEntities.RIFT_SKULL.get().create(cage);back.setOwner(p);back.setPos(at);
        back.onHit(new BlockHitResult(at,net.minecraft.core.Direction.UP,BlockPos.containing(at),false));
        h.assertTrue(b.hearts[1]==null&&b.wardHearts()==2,"A skull sent back shatters a heart outright");
        float hp=b.getHealth();var into=ModEntities.RIFT_SKULL.get().create(cage);into.setOwner(p);Vec3 core=b.core();into.setPos(core);
        into.onHit(new BlockHitResult(core,net.minecraft.core.Direction.UP,BlockPos.containing(core),false));
        h.assertTrue(hp-b.getHealth()>=b.getMaxHealth()*WitherGeometry.RETURNED_SHARE*.9F,"A skull sent into it hits for a twenty-fifth of its health, past the ward ("+(hp-b.getHealth())+" of "+b.getMaxHealth()+")");
    
        }finally{clean(h);}h.succeed();});
    }
    @GameTest(template="rewind_empty",batch="wither_44")
    public static void broodCarriesBoneBackToMendItInTheSecondPhase(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);ServerLevel cage=p.serverLevel();
        java.util.function.Supplier<net.minecraft.world.entity.monster.WitherSkeleton> brood=()->{var s=EntityType.WITHER_SKELETON.create(cage);WitherMoves.brood(s);
            s.moveTo(b.position().add(2.5,0,0));cage.addFreshEntity(s);b.minions.add(s);s.tickCount=WitherGeometry.BROOD_FLIGHT+WitherGeometry.BROOD_RETURN+1;return s;};
        var early=brood.get();b.setHealth(b.getMaxHealth()*.8F);float hp=b.getHealth();b.tick();
        h.assertTrue(!early.isRemoved()&&b.getHealth()==hp,"In the first phase its brood only fights");
        early.discard();b.minions.clear();b.operatorPhase();b.transition=0;b.setHealth(b.getMaxHealth()*.5F);
        var carrier=brood.get();hp=b.getHealth();b.tick();
        h.assertTrue(carrier.isRemoved()&&!b.minions.contains(carrier)&&Math.abs(b.getHealth()-hp-b.getMaxHealth()*WitherGeometry.MEND_SHARE)<.05,"A skeleton that reaches it climbs in and mends it");
        b.setHealth(b.getMaxHealth()*2/3F-1);brood.get();b.tick();
        h.assertTrue(b.getHealth()<=b.getMaxHealth()*2/3F+.01,"Mending never lifts it back into a beaten phase");
        var young=EntityType.WITHER_SKELETON.create(cage);WitherMoves.brood(young);young.moveTo(b.position().add(2.5,0,0));cage.addFreshEntity(young);b.minions.add(young);young.tickCount=10;b.tick();
        h.assertTrue(!young.isRemoved(),"A fresh skeleton fights before it carries bone back");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_45",timeoutTicks=200)
    public static void hungerMarkDrainsWhileSeenAndSnapsOutOfSight(GameTestHelper h){clean(h);
        ServerPlayer p=player(h,16);var b=fight(h,p);b.operatorPhase();b.transition=0;b.setYRot(0);p.setPos(b.position().add(0,0,6));
        h.runAtTickTime(100,()->{try{
        b.cancelChain();b.casts=1;b.start(WitherGeometry.Move.BITE);for(int i=0;i<b.actionWindup();i++)b.tick();
        h.assertTrue(p.hasEffect(com.jayptucker.heroesevolved.registry.ModItems.HUNGERING),"From the second phase its bite leaves the Hunger Mark");
        p.setHealth(20);b.setHealth(b.getMaxHealth()*.5F);float hp=b.getHealth();p.invulnerableTime=0;
        for(int i=0;i<41;i++)b.tick();
        h.assertTrue(p.getHealth()<20&&b.getHealth()>hp,"While it can see you, its star drinks from you and heals it");
        ServerLevel l=p.serverLevel();for(int x=-3;x<=3;x++)for(int y=0;y<6;y++)l.setBlock(BlockPos.containing(p.position().add(x,y,-1.5)),Blocks.BLACKSTONE.defaultBlockState(),3);
        for(int i=0;i<WitherGeometry.MARK_UNSEEN+1;i++)b.tick();
        h.assertTrue(!p.hasEffect(com.jayptucker.heroesevolved.registry.ModItems.HUNGERING),"Out of its sight long enough, the thread snaps");
        ServerPlayer healer=player(h,16,ModAbilities.REGENERATION_ID);WitherArena.enter(healer);
        healer.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.jayptucker.heroesevolved.registry.ModItems.HUNGERING,200));
        com.jayptucker.heroesevolved.combat.BossLocks.used(healer,ModAbilities.REGENERATION_ID,"test",20);
        h.assertTrue(!healer.hasEffect(com.jayptucker.heroesevolved.registry.ModItems.HUNGERING),"A cleansing power lifts its own mark");
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.jayptucker.heroesevolved.registry.ModItems.HUNGERING,200));
        healer.setPos(p.position().add(0,0,4));look(healer,p.getBoundingBox().getCenter());
        com.jayptucker.heroesevolved.combat.BossLocks.used(healer,ModAbilities.REGENERATION_ID,"test",20);
        h.assertTrue(!p.hasEffect(com.jayptucker.heroesevolved.registry.ModItems.HUNGERING),"...or a marked friend's, by looking at them");
    
        }finally{clean(h);}h.succeed();});
    }
    @GameTest(template="rewind_empty",batch="wither_46")
    public static void eventHorizonIsAnsweredByPower(GameTestHelper h){clean(h);try{
        ServerPlayer pyro=player(h,16),ice=player(h,16,ModAbilities.CRYOKINESIS_ID),speed=player(h,16,ModAbilities.SUPERSPEED_ID),regen=player(h,16,ModAbilities.REGENERATION_ID);
        var b=fight(h,pyro);for(var q:List.of(ice,speed,regen))WitherArena.enter(q);b.operatorPhase();b.transition=0;b.operatorPhase();b.transition=0;b.unward();
        int n=0;for(var q:List.of(pyro,ice,speed,regen)){q.setPos(WitherGeometry.floor().add(-9+6*n++,0,12));q.setHealth(20);}regen.setHealth(10);
        b.start(WitherGeometry.Move.HORIZON);int windup=b.actionWindup();
        for(int i=0;i<windup;i++){if(i==windup-5)com.jayptucker.heroesevolved.combat.BossLocks.markUsed(speed);b.tick();}
        h.assertTrue(ice.getHealth()==20,"A shield power holds the discharge");
        h.assertTrue(speed.getHealth()==20,"A speedster who uses their power as it lands slips out of it");
        h.assertTrue(regen.getHealth()>=WitherGeometry.OUTLAST_LEFT-.5F&&regen.isAlive(),"A regenerator outlasts it");
        h.assertTrue(pyro.getHealth()<10,"A pyrokinetic who did not move in time takes it in full");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_47")
    public static void openStarTakesMoreAndThreeBlowsCrackIt(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);b.operatorPhase();b.transition=0;b.operatorPhase();b.transition=0;b.unward();p.setPos(b.position().add(0,0,14));look(p,p.position().add(10,0,0));
        ServerLevel l=p.serverLevel();
        var wide=EntityType.ARROW.create(l);wide.setPos(b.position().add(0,1,2));float hp=b.getHealth();b.invulnerableTime=0;b.hurt(b.damageSources().arrow(wide,p),6);float body=hp-b.getHealth();
        b.clock+=40;var onStar=EntityType.ARROW.create(l);onStar.setPos(b.core());hp=b.getHealth();b.invulnerableTime=0;b.hurt(b.damageSources().arrow(onStar,p),6);float star=hp-b.getHealth();
        h.assertTrue(star>body*1.5F,"A shot on its open star does more ("+star+" vs "+body+")");
        b.starHits.clear();b.cancelChain();b.start(WitherGeometry.Move.VERDICT);
        for(int i=0;i<3;i++){b.clock+=10;b.invulnerableTime=0;b.hurt(b.damageSources().arrow(onStar,p),6);}
        h.assertTrue(b.stagger>0&&b.casting==null,"Three blows on the star in quick succession crack it and it reels");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_48")
    public static void wardShowsInStatusAndBreaksFromTheConsole(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=warded(h,p);
        h.assertTrue(WitherArena.status(p.getServer()).contains("Star Ward up: 3 / 3"),"Live status names the ward and its hearts");
        h.assertTrue(WitherArena.operatorStart(p,4).contains("shatters")&&!b.ward&&b.crash>0,"The console can break its ward");
        h.assertTrue(WitherArena.operatorStart(p,4).contains("No live Wither"),"...once");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_49")
    public static void breachStepComesOutPastItsFocusAndShakesTheRing(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);p.setPos(WitherGeometry.floor().add(0,0,-12));
        b.start(WitherGeometry.Move.STEP);Vec3 mark=b.marks.getFirst();
        h.assertTrue(mark.z<p.getZ()-3.5&&Math.abs(mark.x-p.getX())<.5,"It marks a spot past its focus, on the far side from it ("+mark+")");
        ServerPlayer q=player(h,16);WitherArena.enter(q);q.setPos(mark.add(.6,0,.4));
        for(int i=0;i<b.actionWindup();i++)b.tick();
        h.assertTrue(b.gate()!=null&&b.gateDepth(1)>1,"It is behind the far tear's plane, coming through it");
        for(int i=0;i<WitherGeometry.STEP_TICKS;i++)b.tick();
        h.assertTrue(b.position().distanceTo(mark.add(0,.3,0))<.2&&b.gate()==null,"It comes out on its mark, and the tear shuts behind it");
        h.assertTrue(q.getHealth()<20&&p.getHealth()==20,"The arrival shakes whoever stands on the ring, not its focus outside it");
        h.assertTrue(Math.abs(Mth.wrapDegrees(b.getYRot()-b.yawTo(p.position())))<30,"It comes out facing the one it stepped behind");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_50")
    public static void tailReapSweepsItsBackAndAJumpClearsIt(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16),q=player(h,16);var b=fight(h,p);WitherArena.enter(q);b.setYRot(0);b.yBodyRot=0;
        p.setPos(b.position().add(0,-.35,-5));q.setPos(b.position().add(5,.8,0));
        h.assertTrue(b.atItsBack(),"A fighter hugging its back is noticed, so its next chain opens with the tail");
        b.start(WitherGeometry.Move.TAIL);float start=b.getYRot();
        for(int i=0;i<b.actionWindup()+WitherGeometry.TAIL_TICKS;i++)b.tick();
        h.assertTrue(p.getHealth()<20,"The tail sweeps a full circle and catches the one at its back");
        h.assertTrue(q.getHealth()==20,"A jump clears it");
        h.assertTrue(b.motion==null,"It spins once and stops");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_51")
    public static void boneCageHoldsUntilAPowerBreaksIt(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);b.operatorPhase();b.transition=0;p.setPos(WitherGeometry.floor().add(0,0,10));
        b.cancelChain();b.start(WitherGeometry.Move.CAGE);
        h.assertTrue(b.marks.getFirst().distanceTo(new Vec3(p.getX(),WitherGeometry.floor().y,p.getZ()))<.01,"Its ribs are thrown round where the fighter stood when it began");
        for(int i=0;i<b.actionWindup();i++)b.tick();
        h.assertTrue(b.cage!=null&&b.cage.held.containsKey(p.getUUID())&&p.getHealth()<20,"Standing inside when it closes, they are caged");
        h.assertTrue(b.chain.peekFirst()==WitherGeometry.Move.VERDICT,"Its three mouths come next for the caged");
        Vec3 at=p.position();p.setPos(at.add(1.5,0,0));b.tick();
        h.assertTrue(p.position().distanceTo(at)<.35,"The cage holds them where they stood");
        com.jayptucker.heroesevolved.combat.BossLocks.markUsed(p);b.tick();
        h.assertTrue(b.cage==null,"A power used breaks the bars at once");
        b.cancelChain();b.start(WitherGeometry.Move.CAGE);float health=p.getHealth();
        p.setPos(p.position().add(8,0,0));for(int i=0;i<b.actionWindup();i++)b.tick();
        h.assertTrue(b.cage!=null&&b.cage.held.isEmpty()&&p.getHealth()==health,"Stepping out of the ring before it closes beats it");
        for(int i=0;i<14;i++)b.tick();h.assertTrue(b.cage==null,"An empty cage sinks soon");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_52")
    public static void starvingWellDriftsPullsAndCollapses(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);b.operatorPhase();b.transition=0;b.operatorPhase();b.transition=0;b.unward();
        p.setPos(WitherGeometry.floor().add(0,0,20));b.cancelChain();b.start(WitherGeometry.Move.WELL);
        for(int i=0;i<b.actionWindup();i++)b.tick();
        h.assertTrue(b.wells.size()==1,"It spits a starving star");
        var w=b.wells.getFirst();Vec3 target=p.position();double before=w.at.distanceTo(target);
        for(int i=0;i<20;i++)b.tick();
        h.assertTrue(w.at.distanceTo(target)<before-2,"It drifts after the fighter farthest from the Wither");
        p.setDeltaMovement(Vec3.ZERO);w.at=new Vec3(p.getX()+4,WitherGeometry.floor().y+WitherGeometry.WELL_HEIGHT,p.getZ());b.tick();
        h.assertTrue(p.getDeltaMovement().x>0,"It pulls whoever is near toward it");
        ServerPlayer q=player(h,16);WitherArena.enter(q);q.setPos(p.position().add(-10,0,0));
        w.age=WitherGeometry.WELL_LIFE-1;w.at=new Vec3(p.getX(),WitherGeometry.floor().y+WitherGeometry.WELL_HEIGHT,p.getZ());p.setHealth(20);b.tick();
        h.assertTrue(b.wells.isEmpty()&&p.getHealth()<20&&q.getHealth()==20,"It collapses on whoever it caught, and only them");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_53")
    public static void gearFromOtherModsCannotTrivialiseIt(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);
        for(var slot:new EquipmentSlot[]{EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET})
            p.setItemSlot(slot,new ItemStack(switch(slot){case HEAD->Items.NETHERITE_HELMET;case CHEST->Items.NETHERITE_CHESTPLATE;case LEGS->Items.NETHERITE_LEGGINGS;default->Items.NETHERITE_BOOTS;}));
        float before=p.getHealth();WitherMoves.hit(b,p,10,WitherGeometry.Move.BITE);
        h.assertTrue(before-p.getHealth()>=10*WitherGeometry.PIERCE-.01F,"Its star's hunger goes through the best armour ("+(before-p.getHealth())+")");
        ServerPlayer big=player(h,16);WitherArena.enter(big);big.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);big.setHealth(100);
        WitherMoves.hit(b,big,16,WitherGeometry.Move.SLAM);
        h.assertTrue(100-big.getHealth()>=16+100*WitherGeometry.HEAVY_SHARE-.5F,"A heavy blow takes a share of a big health pool too");
        float hp=b.getHealth();b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),100000);
        h.assertTrue(hp-b.getHealth()<=b.getMaxHealth()*RiftWitherEntity.HIT_CAP+.01F,"No weapon takes more than a twentieth of it in one blow");
        float after=b.getHealth();for(int i=0;i<30;i++){b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),100000);}
        h.assertTrue(after-b.getHealth()<.01F,"And nothing more in that second, however many blows");
        h.assertTrue(1/RiftWitherEntity.SECOND_CAP>=40,"A flawless fight is at least forty seconds of damage");
    }finally{clean(h);}h.succeed();}
    /** December 18, 2026: another mod's "true damage" is capped like any blow; only /kill and the void end it outright. */
    @GameTest(template="rewind_empty",batch="wither_64")
    public static void trueDamageFromOtherModsIsCappedLikeAnyBlow(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);
        var types=h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE);
        DamageSource truth=new DamageSource(types.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("gear_test","true_damage"))),p);
        h.assertTrue(truth.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)&&!com.jayptucker.heroesevolved.combat.BossGear.unstoppable(truth),
                "Another mod's true damage skips invulnerability, but it doesn't end bosses");
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossGear.unstoppable(b.damageSources().genericKill())
                &&com.jayptucker.heroesevolved.combat.BossGear.unstoppable(b.damageSources().fellOutOfWorld()),"/kill and the void still do");
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossLocks.plain(truth),"A player's blow through another mod's damage type is a plain one");
        float hp=b.getHealth();b.invulnerableTime=0;b.hurt(truth,100000);
        h.assertTrue(b.isAlive()&&hp-b.getHealth()>0&&hp-b.getHealth()<=b.getMaxHealth()*RiftWitherEntity.HIT_CAP+.01F,"It takes no more than a blow's cap ("+(hp-b.getHealth())+")");
    }finally{clean(h);}h.succeed();}
    /** December 18, 2026: a modded sword "so strong that the wither fight is easy" only makes it longer. */
    @GameTest(template="rewind_empty",batch="wither_65")
    public static void overpoweredWeaponsTightenItsCapsOnPlainBlows(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);
        ItemStack blade=new ItemStack(Items.STICK);
        blade.set(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,net.minecraft.world.item.component.ItemAttributeModifiers.builder()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("gear_test","blade"),500,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND).build());
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossLocks.weapon(blade)&&!com.jayptucker.heroesevolved.combat.BossLocks.weapon(new ItemStack(Items.STICK)),
                "Anything held that hits harder than a fist is a weapon, whichever mod made it");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,blade);DamageSource swing=b.damageSources().playerAttack(p);
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossLocks.plain(swing),"...and its blows are plain ones");
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossGear.capFor(1)==1&&com.jayptucker.heroesevolved.combat.BossGear.capFor(4)<1
                &&com.jayptucker.heroesevolved.combat.BossGear.capFor(1e9F)==com.jayptucker.heroesevolved.combat.BossGear.PLAIN_TIGHTEST,"Caps tighten with each doubling past them, down to a floor");
        h.assertTrue(b.gearBrood()==0&&!b.gear.overgeared(),"An attempt starts as listed");
        for(int i=0;i<6;i++){b.invulnerableTime=0;b.hurt(swing,100000);b.clock+=5;}
        h.assertTrue(b.gear.plainCap()==com.jayptucker.heroesevolved.combat.BossGear.PLAIN_TIGHTEST,"A weapon running far past its caps tightens them ("+b.gear.plainCap()+")");
        b.clock+=40;float hp=b.getHealth();b.invulnerableTime=0;b.hurt(swing,100000);
        float tight=Math.max(10*com.jayptucker.heroesevolved.combat.BossGear.PLAIN_TIGHTEST,b.getMaxHealth()*RiftWitherEntity.HIT_CAP*com.jayptucker.heroesevolved.combat.BossGear.PLAIN_TIGHTEST);
        h.assertTrue(hp-b.getHealth()>0&&hp-b.getHealth()<=tight+.01F,"Its blows now take half a cap ("+(hp-b.getHealth())+" of "+tight+")");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);b.clock+=40;hp=b.getHealth();b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),100000);
        h.assertTrue(hp-b.getHealth()>tight+.5F,"A power's blow keeps the listed cap ("+(hp-b.getHealth())+")");
        h.assertTrue(b.gearBrood()==1&&WitherArena.status(h.getLevel().getServer()).contains("plain weapons ran"),"It adds a skeleton to each brood, and the console says why");
        b.clock+=com.jayptucker.heroesevolved.combat.BossGear.PLAIN_WINDOW*3;
        h.assertTrue(b.gear.overgeared(),"Its caps never loosen during the attempt");
    }finally{clean(h);}h.succeed();}
    /** December 18, 2026: items that "negate potion effects such as wither" don't negate the Wither. */
    @GameTest(template="rewind_empty",batch="wither_66")
    public static void effectProofFightersMeetItsHarmAnotherWayAndMoreBrood(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);
        ServerPlayer proof=player(h,16);SHRUGS.add(proof.getUUID());WitherArena.enter(proof);
        float plain=dealt(p,()->WitherMoves.hit(b,p,4,WitherGeometry.Move.BITE));
        h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.WITHER),"Its blows wither");
        float refused=dealt(proof,()->WitherMoves.hit(b,proof,4,WitherGeometry.Move.BITE));
        h.assertTrue(!proof.hasEffect(net.minecraft.world.effect.MobEffects.WITHER)&&refused>=plain+WitherGeometry.WITHERED-.01F,
                "A fighter who refuses the withering takes its harm at once ("+refused+" against "+plain+")");
        h.assertTrue(b.gearBrood()==0,"One refusal is not yet a pattern");
        dealt(proof,()->WitherMoves.hit(b,proof,4,WitherGeometry.Move.BITE));
        h.assertTrue(b.gear.proof(proof)&&!b.gear.proof(p)&&b.gearBrood()==1,"Twice, and it throws them more brood");
        h.assertTrue(WitherArena.status(h.getLevel().getServer()).contains("1 effect-proof"),"The console names it");
        // An item that strips effects as soon as they land is read the same way, a tick or two later.
        p.removeAllEffects();float stripped=dealt(p,()->{WitherMoves.hit(b,p,4,WitherGeometry.Move.BITE);p.removeEffect(net.minecraft.world.effect.MobEffects.WITHER);b.gear.tick(b.clock+1);});
        h.assertTrue(stripped>=plain+WitherGeometry.WITHERED-.01F,"Stripped at once, it is paid at once ("+stripped+")");
        h.assertTrue(WitherGeometry.broodCount(1,1,1)==WitherGeometry.broodCount(1,1)+1&&WitherGeometry.broodCap(1,1)==WitherGeometry.broodCap(1)+2
                &&WitherGeometry.broodCount(1,1,9)==WitherGeometry.broodCount(1,1)+WitherGeometry.BROOD_GEAR_MAX,"Each counts one more skeleton and room for two, up to a limit");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_54")
    public static void fasterPaceNeverCutsAWarningUnderItsFloor(GameTestHelper h){
        for(var move:WitherGeometry.Move.values())for(int phase=1;phase<=3;phase++)for(int cast=0;cast<3;cast++)for(boolean starving:new boolean[]{false,true})
            h.assertTrue(WitherGeometry.castWindup(move,phase,cast,starving)>=WitherGeometry.floor(move),move+" keeps its reading time in phase "+phase);
        for(int phase=1;phase<=3;phase++)for(int turn=0;turn<6;turn++)for(double d:new double[]{4,12,25}){
            var chain=WitherGeometry.chain(phase,turn,d,false);
            if(chain[0]!=WitherGeometry.Move.HORIZON)h.assertTrue(chain.length>=3,"Every chain but the discharge is three moves or more");
        }
        h.assertTrue(WitherGeometry.restScale(1)<=.6F&&WitherGeometry.headShotGap(1)<=60&&WitherGeometry.Move.STEP.rest==0,"It rests less, its side heads fire more often, and a Breach Step strikes on");
        h.assertTrue(List.of(WitherGeometry.chain(1,1,25,false)).contains(WitherGeometry.Move.STEP)&&List.of(WitherGeometry.chain(2,1,5,false)).contains(WitherGeometry.Move.CAGE)
                &&List.of(WitherGeometry.chain(3,1,12,false)).contains(WitherGeometry.Move.WELL)&&List.of(WitherGeometry.chain(1,0,5,false)).contains(WitherGeometry.Move.TAIL),"Its new ways to fight are in its chains");
        h.succeed();
    }
    @GameTest(template="rewind_empty",batch="wither_55")
    public static void scalesToTheFightersPowersAndLevels(GameTestHelper h){clean(h);try{
        h.assertTrue(WitherGeometry.strength(true,16)==1&&Math.abs(WitherGeometry.strength(true,20)-1.24F)<1e-4&&WitherGeometry.strength(false,20)==WitherGeometry.UNGIFTED
                &&WitherGeometry.strength(true,1)==WitherGeometry.WEAKEST_GIFT&&WitherGeometry.UNGIFTED<WitherGeometry.WEAKEST_GIFT,"A fighter counts 1 at level 16, more above, less below, and least without a power");
        h.assertTrue(WitherGeometry.healthScale(1)==1&&WitherGeometry.healthScale(WitherGeometry.UNGIFTED)>=.7F&&WitherGeometry.healthScale(10)==3,"Health follows the party's worth, from 70% to three times");
        h.assertTrue(WitherGeometry.blowScale(1)==1&&WitherGeometry.blowScale(1.24F)>1&&WitherGeometry.blowScale(WitherGeometry.UNGIFTED)<1
                &&WitherGeometry.windupScale(1)==1&&WitherGeometry.windupScale(1.24F)==1&&WitherGeometry.windupScale(WitherGeometry.UNGIFTED)>1,"Weaker fighters are hit softer and warned longer; stronger ones are hit harder");
        // An Evolved fighter alone faces a tougher Wither than a level-16 one would.
        ServerPlayer strong=player(h,20);var b=fight(h,strong);
        h.assertTrue(Math.abs(b.getMaxHealth()-(float)(RiftWitherEntity.BASE_HEALTH*1.12))<.5F,"A lone Evolved fighter faces 12% more health ("+b.getMaxHealth()+")");
        // A fighter without a power adds less than a gifted one would.
        ServerPlayer plain=player(h,20);plain.setData(ModDataAttachments.PLAYER_ABILITIES,PlayerAbilityData.empty());
        plain.teleportTo(strong.serverLevel(),WitherGeometry.entrance().x,WitherGeometry.entrance().y,WitherGeometry.entrance().z,0,0);b.join(plain);
        float weight=1.24F+WitherGeometry.UNGIFTED;
        h.assertTrue(Math.abs(b.partyWeight()-weight)<1e-3&&Math.abs(b.effectiveHealth-(float)(RiftWitherEntity.BASE_HEALTH*WitherGeometry.healthScale(weight)))<.5F,
                "A fighter without a power adds a little over half a fighter's health ("+b.effectiveHealth+")");
        h.assertTrue(b.fightersAverage()<1&&b.blowScale()<1,"With a powerless fighter inside, its blows soften");
        float before=plain.getHealth();WitherMoves.hit(b,plain,10);
        h.assertTrue(before-plain.getHealth()<10&&before-plain.getHealth()>7,"...measurably ("+(before-plain.getHealth())+" of 10)");
        Vec3 inside=strong.position();strong.teleportTo(h.getLevel(),0,0,0,0,0);b.start(WitherGeometry.Move.VERDICT);
        h.assertTrue(b.actionWindup()>WitherGeometry.castWindup(WitherGeometry.Move.VERDICT,1,b.casts-1,false),"...and with only a powerless fighter inside, its warnings run longer ("+b.actionWindup()+")");
        b.cancelChain();strong.teleportTo(plain.serverLevel(),inside.x,inside.y,inside.z,0,0);
        // Leaving never shrinks it, and a fighter who levels up mid-fight counts for more.
        float max=b.effectiveHealth;plain.teleportTo(h.getLevel(),0,0,0,0,0);b.clock=100;b.tick();
        h.assertTrue(b.effectiveHealth==max,"Leaving cannot weaken it");
        PlayerProgressionService.setPowerLevel(strong,20);strong.setData(ModDataAttachments.PLAYER_ABILITIES,PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.SONIC_RESONANCE_ID));
        h.assertTrue(WitherArena.status(strong.getServer()).contains("Scaled for a party worth"),"The console shows how it is scaled");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_37")
    public static void tetherIntoBiteAndDoubleCharge(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);b.operatorPhase();b.transition=0;p.setPos(b.position().add(0,0,12));
        b.chain.clear();b.start(WitherGeometry.Move.TETHER);for(int i=0;i<b.actionWindup();i++)b.tick();
        h.assertTrue(b.chain.peekFirst()==WitherGeometry.Move.BITE&&b.spent==0,"From the second phase a hauled-in fighter is bitten next, at once");
        b.cancelChain();b.operatorPhase();b.transition=0;b.setPos(WitherGeometry.floor().add(0,.35,-4));p.setPos(WitherGeometry.floor().add(0,0,-12));p.setHealth(20);p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,400,4));
        b.start(WitherGeometry.Move.LUNGE);h.assertTrue(!b.lungeCrash,"An open lane");
        for(int i=0;i<b.actionWindup()+WitherGeometry.LUNGE_TICKS;i++)b.tick();
        h.assertTrue(b.chain.peekFirst()==WitherGeometry.Move.LUNGE&&b.crash==0,"In Critical Mass a charge that misses turns and comes again");
    }finally{clean(h);}h.succeed();}
    // ---------------------------------------------------------------- the room comes apart (wither/Ossuary)
    private static void room(ServerPlayer p,int ticks){for(int i=0;i<ticks;i++)WitherArena.tick(p.getServer());}
    private static boolean near(ServerLevel level,BlockPos at,int reach,Block block){
        for(BlockPos c:BlockPos.betweenClosed(at.offset(-reach,-reach,-reach),at.offset(reach,reach,reach)))if(level.getBlockState(c).is(block))return true;
        return false;
    }
    /** A brick of the open paving near {@code x, z} blocks from the floor's middle, with air over it. */
    private static BlockPos paving(GameTestHelper h,ServerLevel cage,int x,int z){
        for(int dx=0;dx<7;dx++)for(int dz=0;dz<3;dz++){BlockPos at=WitherGeometry.ORIGIN.offset(x+dx,2,z+dz);
            if(cage.getBlockState(at).is(Blocks.POLISHED_BLACKSTONE_BRICKS)&&cage.getBlockState(at.above()).isAir())return at;}
        h.fail("No plain paving near "+x+", "+z);return null;
    }
    @GameTest(template="rewind_empty",batch="wither_56")
    public static void theVaultIsClosedByAHideTheFightNeverTouches(GameTestHelper h){clean(h);try{
        var bp=Blueprint.load("wither_cage");ServerPlayer p=player(h,16);fight(h,p);ServerLevel cage=p.serverLevel();
        var skin=bp.markerOffsets("wither:skin");
        h.assertTrue(skin.size()>4000,"A hide of thousands of cells closes the vault between its ribs");
        h.assertTrue(skin.stream().allMatch(c->c.getY()>=2+WitherGeometry.WALL_HEIGHT),"All of it hangs from the wall's top course up");
        h.assertTrue(skin.stream().noneMatch(c->Math.abs(c.getX())<=10&&Math.abs(c.getZ())<=10&&c.getY()<=WitherGeometry.FLIGHT_HEIGHT+3),"None of it is in the air a flyer fights in");
        h.assertTrue(bp.markerOffsets("wither:fissure").size()>80&&bp.markerOffsets("wither:bed").containsAll(bp.markerOffsets("wither:channel").stream().map(BlockPos::below).toList()),"The floor carries its fissures, and a bed under every pane of its channels");
        for(BlockPos c:bp.markerOffsets("wither:channel"))h.assertTrue(cage.getBlockState(WitherGeometry.ORIGIN.offset(c)).is(Blocks.BLACK_STAINED_GLASS)&&c.getY()==2,"The channels are glass, flush with the floor");
        for(int rib:WitherGeometry.RIBS)h.assertTrue(near(cage,BlockPos.containing(WitherGeometry.floor().add(WitherGeometry.ribFoot(rib),WitherGeometry.WALL_HEIGHT+2,rib)),2,Blocks.BONE_BLOCK),"Every rib the geometry lists rises from the wall");
        h.assertTrue(Ossuary.broken()==1&&Ossuary.pending()==0,"Nothing is broken before the fight breaks it");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_57")
    public static void brokenVesselDropsTheWallAndTheMiddleRib(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);ServerLevel cage=p.serverLevel();
        BlockPos east=BlockPos.containing(WitherGeometry.floor().add(30.5,4,0)),south=BlockPos.containing(WitherGeometry.floor().add(0,4,30.5));
        BlockPos pier=BlockPos.containing(WitherGeometry.floor().add(WitherGeometry.ribFoot(8),4,8)),rib=WitherGeometry.ORIGIN.offset(29,3+WitherGeometry.WALL_HEIGHT+4,0);
        h.assertTrue(!cage.getBlockState(east).isAir()&&!cage.getBlockState(rib).isAir()&&cage.getBlockState(WitherGeometry.ORIGIN.offset(WitherGeometry.FALLEN_R,4,0)).isAir(),"The wall and the middle rib stand at first, and nothing lies on the rim");
        p.setPos(WitherGeometry.floor().add(WitherGeometry.FALLEN_R,0,2));float health=p.getHealth();
        b.setHealth(b.getMaxHealth()*.65F);b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),1);
        h.assertTrue(b.phase()==2&&Ossuary.broken()==2&&Ossuary.pending()>0,"The vessel breaks, and the room's breaks are on the clock");
        room(p,WitherGeometry.RIB_CRACK+2);
        h.assertTrue(cage.getBlockState(rib).isAir()&&cage.getBlockState(WitherGeometry.ORIGIN.offset(WitherGeometry.FALLEN_R,4,0)).isAir(),"The rib cracks first: its lower length is gone from the wall and still in the air");
        p.setPos(WitherGeometry.floor().add(WitherGeometry.FALLEN_R,0,2));
        room(p,WitherGeometry.WALL_AT+WitherGeometry.WALL_FALL+WitherGeometry.RIB_FALL+6);
        h.assertTrue(Ossuary.pending()==0,"Every break of the phase has happened");
        h.assertTrue(cage.getBlockState(east).isAir()&&cage.getBlockState(east.below(4)).isAir(),"The east arc of the wall has fallen into the breach, floor and all");
        h.assertTrue(!cage.getBlockState(south).isAir()&&!cage.getBlockState(pier).isAir(),"The arc behind the south pylon stands, and so does the pier under a rib's foot");
        for(int side:new int[]{1,-1}){BlockPos lies=WitherGeometry.ORIGIN.offset(side*WitherGeometry.FALLEN_R,4,0);
            h.assertTrue(!cage.getBlockState(lies).getCollisionShape(cage,lies).isEmpty(),"A length of the rib lies along the rim on each side: new cover");}
        h.assertTrue(Math.abs(p.getX()-WitherGeometry.floor().x)<WitherGeometry.FALLEN_R-3.5&&p.getHealth()>=health,"Whoever stood where it landed is set down inside it, unhurt");
        for(int y=6;y<=44;y+=2)for(int x=-10;x<=10;x+=2)for(int z=-10;z<=10;z+=2)
            h.assertTrue(cage.getBlockState(WitherGeometry.ORIGIN.offset(x,y,z)).getCollisionShape(cage,WitherGeometry.ORIGIN.offset(x,y,z)).isEmpty(),"The air a flyer fights in stays clear");
        // The fallen rib is stone: a charge baited at the breach now ends in it.
        b.transition=0;b.cancelChain();b.setPos(WitherGeometry.floor().add(4,.35,0));p.setPos(WitherGeometry.floor().add(18,0,0));b.clock+=1000;b.start(WitherGeometry.Move.LUNGE);
        h.assertTrue(b.lungeCrash&&!WitherGeometry.offFloor(b.marks.getFirst()),"A charge at the east breach crashes into the fallen rib");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_58")
    public static void criticalMassShedsTheHideAndOpensTheFloor(GameTestHelper h){clean(h);try{
        var bp=Blueprint.load("wither_cage");ServerPlayer p=player(h,16);var b=fight(h,p);ServerLevel cage=p.serverLevel();
        p.setPos(WitherGeometry.floor().add(0,0,10));
        b.setHealth(b.getMaxHealth()*.3F);b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),1);
        h.assertTrue(b.phase()==3&&Ossuary.broken()==3,"A phase skipped still breaks what it would have");
        room(p,WitherGeometry.SHED_AT+WitherGeometry.SHED_RUN+WitherGeometry.FISSURE_RUN+WitherGeometry.WALL_AT+WitherGeometry.WALL_FALL+30);
        h.assertTrue(Ossuary.pending()==0,"Every break has happened");
        h.assertTrue(bp.markerOffsets("wither:skin").stream().allMatch(c->cage.getBlockState(WitherGeometry.ORIGIN.offset(c)).isAir()),"The whole hide is shed");
        var fissures=bp.markerOffsets("wither:fissure");
        long burning=fissures.stream().filter(c->cage.getBlockState(WitherGeometry.ORIGIN.offset(c)).is(Blocks.MAGMA_BLOCK)).count();
        h.assertTrue(burning>fissures.size()*.8,"The floor's fissures burn (those nothing stands on)");
        BlockPos channel=WitherGeometry.ORIGIN.offset(bp.markerOffsets("wither:channel").getFirst());
        h.assertTrue(cage.getBlockState(channel).is(Blocks.ORANGE_STAINED_GLASS)&&cage.getBlockState(channel.below()).is(Blocks.LAVA),"The channels run with fire under their glass");
        double angle=Math.toRadians(42);
        h.assertTrue(cage.getBlockState(BlockPos.containing(WitherGeometry.floor().add(Math.cos(angle)*30.5,4,Math.sin(angle)*30.5))).isAir()
                &&cage.getBlockState(BlockPos.containing(WitherGeometry.floor().add(30.5,4,0))).isAir(),"Four more arcs of the wall have gone, with the first two");
        h.assertTrue(!cage.getBlockState(BlockPos.containing(WitherGeometry.floor().add(0,4,30.5))).isAir()&&!cage.getBlockState(BlockPos.containing(WitherGeometry.floor().add(0,4,-30.5)).above(5)).isAir(),"The south arc and the arch with the way in always stand");
        BlockPos crack=WitherGeometry.ORIGIN.offset(fissures.stream().filter(c->cage.getBlockState(WitherGeometry.ORIGIN.offset(c)).is(Blocks.MAGMA_BLOCK)).findFirst().orElseThrow());
        p.setPos(Vec3.atBottomCenterOf(crack.above()));float health=p.getHealth();p.invulnerableTime=0;p.hurt(p.damageSources().hotFloor(),4);
        h.assertTrue(p.getHealth()==health,"The Ossuary's cracks burn light, not feet");
        // Where the wall is gone and nothing lies in the way, a charge's lane ends at the floor's rim: it never goes out into the breach.
        Vec3 out=new Vec3(Math.cos(angle),0,Math.sin(angle));
        b.transition=0;b.cancelChain();b.setPos(WitherGeometry.floor().add(out.scale(8)).add(0,.35,0));p.setPos(WitherGeometry.floor().add(out.scale(22)));b.clock+=1000;b.start(WitherGeometry.Move.LUNGE);
        h.assertTrue(!WitherGeometry.offFloor(b.marks.getFirst()),"A charge at a breach ends on the floor, in stone or at the rim");
        h.assertTrue(WitherGeometry.offFloor(WitherGeometry.floor().add(out.scale(WitherGeometry.RADIUS-2)))&&!WitherGeometry.offFloor(WitherGeometry.floor().add(out.scale(WitherGeometry.RADIUS-3))),"The rim its lane stops at is just inside the floor's edge");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_59")
    public static void theFightLeavesScarsAndTheNextAttemptFindsTheRoomWhole(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);ServerLevel cage=p.serverLevel();int[] pillar=WitherGeometry.PILLARS[0];
        BlockPos top=WitherGeometry.ORIGIN.offset(pillar[0],pillar[3],pillar[1]),stump=WitherGeometry.ORIGIN.offset(pillar[0],4+1,pillar[1]);
        h.assertTrue(!cage.getBlockState(top).isAir(),"The pillar stands tall");
        Vec3 face=WitherGeometry.floor().add(pillar[0]+.5,0,pillar[1]+.5-pillar[2]-1.5);
        b.setPos(face.add(0,.35,-13));p.setPos(face);b.start(WitherGeometry.Move.LUNGE);
        for(int i=0;i<WitherGeometry.Move.LUNGE.windup+WitherGeometry.LUNGE_TICKS;i++)b.tick();
        h.assertTrue(b.crash>0&&Ossuary.stump(0),"It crashes into the pillar");
        h.assertTrue(cage.getBlockState(top).isAir()&&!cage.getBlockState(stump).isAir(),"The pillar is broken to a stump that is still cover");
        // The stump is still stone to bait it into.
        b.crash=0;b.clock+=1000;b.setPos(face.add(0,.35,-13));p.setPos(face);b.start(WitherGeometry.Move.LUNGE);
        h.assertTrue(b.lungeCrash,"A charge into the stump still ends in stone");
        b.cancelChain();
        // A slam shatters the paving under it, flush: nothing rises for a hovering body to catch on.
        BlockPos under=paving(h,cage,-6,-17);Vec3 ground=Vec3.atBottomCenterOf(under.above());
        Ossuary.slam(cage,ground,WitherGeometry.SLAM_RADIUS,7);
        h.assertTrue(cage.getBlockState(under).is(Blocks.SMOOTH_BASALT)&&cage.getBlockState(under.above()).isAir(),"A dark hollow where it landed, flush with the floor");
        // A beam's end glows, then cools.
        BlockPos struck=paving(h,cage,5,-19);
        Ossuary.scorch(cage,Vec3.atBottomCenterOf(struck.above()).add(0,8,0),Vec3.atBottomCenterOf(struck.above()));
        h.assertTrue(cage.getBlockState(struck).is(Blocks.MAGMA_BLOCK),"The stone a beam strikes glows");
        room(p,WitherGeometry.SCORCH_COOL+24);
        h.assertTrue(cage.getBlockState(struck).is(Blocks.BLACKSTONE),"It cools to dark stone");
        // Falling into the breach costs a bite, never the last of you, and sets you down at the way in.
        p.setHealth(p.getMaxHealth());p.invulnerableTime=0;p.setPos(WitherGeometry.floor().add(33,-12,0));room(p,1);
        h.assertTrue(p.position().distanceTo(WitherGeometry.entrance())<2&&p.getHealth()<p.getMaxHealth()&&p.getHealth()>=p.getMaxHealth()*(1-WitherGeometry.FALL_SHARE)-.01F,"A fall costs a fifth and the walk back");
        p.setHealth(2);p.invulnerableTime=0;p.setPos(WitherGeometry.floor().add(33,-12,0));room(p,1);
        h.assertTrue(p.isAlive()&&p.getHealth()>=1,"It never takes the last of you");
        // The next attempt finds the room whole.
        WitherArena.sendHome(p);room(p,420);
        h.assertTrue(WitherArena.enter(p),"A second attempt");
        h.assertTrue(!cage.getBlockState(top).isAir()&&cage.getBlockState(under).is(Blocks.POLISHED_BLACKSTONE_BRICKS)&&cage.getBlockState(struck).is(Blocks.POLISHED_BLACKSTONE_BRICKS),"The pillar and the paving are whole again");
        h.assertTrue(Ossuary.broken()==1&&!Ossuary.stump(0),"And nothing is remembered");
    }finally{clean(h);}h.succeed();}
    // ---------------------------------------------------------------- it fights with the room it broke (Undertow, Vaultfall)
    private static void still(ServerPlayer... all){for(ServerPlayer q:all){q.setDeltaMovement(Vec3.ZERO);q.setOnGround(true);}}
    @GameTest(template="rewind_empty",batch="wither_60")
    public static void undertowDragsTheRoomTowardAFallenArc(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16),ice=player(h,16,ModAbilities.CRYOKINESIS_ID),speed=player(h,16,ModAbilities.SUPERSPEED_ID),hid=player(h,16);
        var b=fight(h,p);ServerLevel cage=p.serverLevel();for(var q:List.of(ice,speed,hid))WitherArena.enter(q);
        h.assertTrue(!b.undertowReady()&&WitherGeometry.nearestGap(WitherGeometry.floor(),1)==-1,"While the wall is whole the breach has nothing to pull through");
        b.setHealth(b.getMaxHealth()*.65F);b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),1);
        room(p,WitherGeometry.RIB_CRACK+WitherGeometry.WALL_AT+WitherGeometry.WALL_FALL+WitherGeometry.RIB_FALL+10);
        h.assertTrue(b.phase()==2&&Ossuary.pending()==0&&b.undertowReady(),"With an arc of the wall fallen, it can");
        h.assertTrue(List.of(WitherGeometry.chain(2,2,12,false)).contains(WitherGeometry.Move.UNDERTOW)&&List.of(WitherGeometry.chain(3,3,12,false)).contains(WitherGeometry.Move.UNDERTOW)
                &&!List.of(WitherGeometry.chain(1,2,12,false)).contains(WitherGeometry.Move.UNDERTOW),"The tide is in its chains from the second phase");
        // Everyone on the west side: the west arc is the nearest, and it is fixed as the warning starts.
        Vec3 floor=WitherGeometry.floor();int[] pillar=WitherGeometry.PILLARS[0];
        b.transition=0;b.cancelChain();b.setPos(floor.add(-2,.35,-6));b.clock+=1000;
        p.setPos(floor.add(-4,0,11));ice.setPos(floor.add(-4,0,14));speed.setPos(floor.add(-6,0,-12));hid.setPos(floor.add(pillar[0]+pillar[2]+1.5,0,pillar[1]));
        b.start(WitherGeometry.Move.UNDERTOW);
        h.assertTrue(b.tideGap==1&&b.marks.getFirst().distanceTo(WitherGeometry.gap(1))<.01,"It picks the fallen arc nearest its focus (the west one)");
        h.assertTrue(WitherGeometry.forward(b.lockedYaw).dot(WitherGeometry.undertow(b.position(),1))<-.9,"It turns its back to the gap to dig in");
        h.assertTrue(!WitherGeometry.lee(cage,p.position(),1)&&WitherGeometry.lee(cage,hid.position(),1),"Open floor is no shelter; the far side of a pillar is");
        still(p,ice,speed,hid);
        for(int i=0;i<b.actionWindup();i++)b.tick();
        h.assertTrue(b.dragged.isEmpty()&&p.getDeltaMovement().lengthSqr()==0&&b.motion==WitherGeometry.Move.UNDERTOW,"Nothing drags during the warning; then the tide holds");
        h.assertTrue(b.getY()-floor.y<1.2,"It has come down onto the floor to hold on");
        com.jayptucker.heroesevolved.combat.BossLocks.markUsed(speed);still(p,ice,speed,hid);
        Vec3 held=b.position();
        for(int i=0;i<20;i++)b.tick();
        Vec3 pull=WitherGeometry.undertow(p.position(),1);
        // The push goes to each fighter's own client, which adds it to their steps; the server never moves them itself.
        Vec3 given=b.dragged.get(p.getUUID());
        double open=given==null?0:given.dot(pull),braced=b.dragged.containsKey(ice.getUUID())?b.dragged.get(ice.getUUID()).dot(WitherGeometry.undertow(ice.position(),1)):0;
        h.assertTrue(Math.abs(open-WitherGeometry.UNDERTOW_PULL)<1e-4&&given.y==0,"At full tide a fighter in the open is pushed flat toward the gap ("+open+")");
        h.assertTrue(p.getDeltaMovement().lengthSqr()==0&&!p.hurtMarked,"...by a push their own client adds: no velocity packet replaces their steps");
        h.assertTrue(!b.dragged.containsKey(hid.getUUID()),"A fighter with stone between them and the gap is not");
        h.assertTrue(Math.abs(braced-open*WitherGeometry.UNDERTOW_BRACED)<1e-4,"A raised shield braces against most of it ("+braced+" of "+open+")");
        h.assertTrue(!b.dragged.containsKey(speed.getUUID()),"A dash carries its user clear of the current");
        h.assertTrue(b.position().subtract(held).dot(WitherGeometry.undertow(held,1))>.2,"It is dragged too, a little: its claws scrape");
        // In the air nothing slows a body, so the pull there is a fraction.
        still(p);b.tick();double ground=b.dragged.get(p.getUUID()).dot(pull);
        p.setOnGround(false);b.tick();double air=b.dragged.get(p.getUUID()).dot(pull);
        h.assertTrue(air>0&&Math.abs(air-ground*WitherGeometry.UNDERTOW_AIR)<1e-3,"The air gives a fifth of the ground's pull ("+air+" of "+ground+")");
        // Its own brood is dragged hardest, and whatever goes over the rim is gone.
        var bone=EntityType.WITHER_SKELETON.create(cage);bone.moveTo(floor.add(-4,0,8));cage.addFreshEntity(bone);b.minions.add(bone);bone.setOnGround(true);
        still(p);b.tick();
        h.assertTrue(bone.getDeltaMovement().dot(pull)>b.dragged.get(p.getUUID()).dot(pull)*1.4,"Its brood is lighter than a fighter");
        bone.setPos(floor.add(-33,-8,0));b.tick();
        h.assertTrue(!bone.isAlive()&&!b.minions.contains(bone),"Bone that goes into the breach does not come back");
        // It ends on its own clock and leaves the opening every move leaves.
        for(int i=0;i<WitherGeometry.UNDERTOW_TICKS;i++)b.tick();
        h.assertTrue(b.motion==null&&b.motionTicks==0,"The tide dies away");
        still(p);b.tick();
        h.assertTrue(b.dragged.isEmpty(),"...and nothing drags afterwards");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_61")
    public static void theVaultsRibsAreMarkedOnTheCurveTheBlowsFollow(GameTestHelper h){
        var cells=Blueprint.load("wither_cage").markerOffsets("wither:rib");
        h.assertTrue(cells.size()>1500,"The four ribs it can pull down are marked ("+cells.size()+" cells)");
        for(BlockPos c:cells)h.assertTrue(java.util.stream.IntStream.of(WitherGeometry.VAULT_RIBS).anyMatch(z->Math.abs(c.getZ()-z)<=1),"Every marked cell belongs to one of them: "+c);
        for(int z:WitherGeometry.VAULT_RIBS){
            h.assertTrue(List.of(-24,-16,-8,0,8,16,24).contains(z)&&z!=0&&Math.abs(z)!=24,"It never pulls the middle rib (already fallen) or the ones over the way in and the south pylon");
            for(double t=.08;t<.9;t+=.06){double[] at=WitherGeometry.vault(z,t);
                for(int side:new int[]{-1,1}){double x=side*at[0]+.5,y=3+at[1];
                    h.assertTrue(cells.stream().anyMatch(c->c.getZ()==z&&Math.abs(c.getX()+.5-x)<=2.6&&Math.abs(c.getY()+.5-y)<=2.6),"The curve its blows follow runs through the rib's real bone (z "+z+", t "+t+")");}
            }
            h.assertTrue(Math.abs(WitherGeometry.vaultOver(z,WitherGeometry.vault(z,.5)[0])-WitherGeometry.vault(z,.5)[1])<.05,"Height over a point and the curve agree");
            h.assertTrue(WitherGeometry.vaultLands(z,WitherGeometry.vaultChord(z))<WitherGeometry.vaultLands(z,0)&&WitherGeometry.vaultLands(z,0)<=WitherGeometry.VAULT_DROP,"Its feet strike before its crown");
        }
        h.assertTrue(WitherGeometry.floor(WitherGeometry.Move.VAULT)>=20&&WitherGeometry.Move.VAULT.windup>=WitherGeometry.floor(WitherGeometry.Move.VAULT),"A second and more to read it and leave the band");
        h.succeed();
    }
    @GameTest(template="rewind_empty",batch="wither_62")
    public static void vaultfallPullsARibDownAcrossTheFloor(GameTestHelper h){clean(h);try{
        var bp=Blueprint.load("wither_cage");ServerPlayer p=player(h,16),beside=player(h,16),far=player(h,16);
        var b=fight(h,p);ServerLevel cage=p.serverLevel();WitherArena.enter(beside);WitherArena.enter(far);
        Vec3 floor=WitherGeometry.floor();int rib=8;double line=WitherGeometry.vaultLine(rib);
        p.setPos(floor.add(4,0,rib));
        h.assertTrue(!b.vaultReady(),"While its hide hangs between them, the ribs are out of its reach");
        b.setHealth(b.getMaxHealth()*.3F);b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),1);
        h.assertTrue(b.phase()==3&&!b.vaultReady(),"...and while the room is still coming apart");
        room(p,WitherGeometry.SHED_AT+WitherGeometry.SHED_RUN+WitherGeometry.FISSURE_RUN+WitherGeometry.WALL_AT+WitherGeometry.WALL_FALL+30);
        h.assertTrue(Ossuary.pending()==0&&Ossuary.bare()&&b.vaultReady(),"Bare, they are its to pull down");
        h.assertTrue(List.of(WitherGeometry.chain(3,1,12,false)).contains(WitherGeometry.Move.VAULT)&&!List.of(WitherGeometry.chain(2,1,12,false)).contains(WitherGeometry.Move.VAULT),"Vaultfall is in Critical Mass's chains only");
        var ribCells=bp.markerOffsets("wither:rib").stream().filter(c->Math.abs(c.getZ()-rib)<=1).map(WitherGeometry.ORIGIN::offset).toList();
        h.assertTrue(ribCells.size()>300&&ribCells.stream().noneMatch(c->cage.getBlockState(c).isAir()),"The rib stands, whole");
        int[] under=WitherGeometry.PILLARS[0];BlockPos top=WitherGeometry.ORIGIN.offset(under[0],under[3],under[1]);
        h.assertTrue(!cage.getBlockState(top).isAir()&&Math.abs(under[1]-rib)<=WitherGeometry.VAULT_HALF+under[2],"A pillar stands under it");
        // The warning: the band is fixed on the rib nearest its focus, and it backs out from under it.
        b.transition=0;b.cancelChain();b.setPos(floor.add(0,.35,rib+1));b.clock+=1000;
        p.setPos(floor.add(4,0,rib));beside.setPos(floor.add(4,0,rib+WitherGeometry.VAULT_HALF+1.5));far.setPos(floor.add(4,0,rib+WitherGeometry.VAULT_HALF+9));
        for(var q:List.of(p,beside,far)){q.setHealth(q.getMaxHealth());q.invulnerableTime=0;}
        b.start(WitherGeometry.Move.VAULT);
        h.assertTrue(b.vaultRib==rib&&Math.abs(b.marks.getFirst().z-line)<.01,"It hooks the rib over its focus");
        p.setPos(floor.add(4,0,-20));      // the band does not follow them
        for(int i=0;i<b.actionWindup();i++){h.assertTrue(ribCells.stream().noneMatch(c->cage.getBlockState(c).isAir())||i==b.actionWindup()-1,"The rib holds through the warning");b.tick();}
        h.assertTrue(!WitherGeometry.inVaultBand(rib,b.position()),"It has backed out from under its own rib");
        h.assertTrue(b.fall!=null&&ribCells.stream().allMatch(c->cage.getBlockState(c).isAir())&&!Ossuary.ribStands(rib)&&Ossuary.ribsDown()==1,"The rib is torn out of the vault, every cell of it");
        // Walk back under it: it strikes as it reaches a head, not before.
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(60);p.setHealth(60);
        p.setPos(floor.add(4,0,rib));p.invulnerableTime=0;float health=p.getHealth();
        int lands=WitherGeometry.vaultLands(rib,4);
        b.tick();
        h.assertTrue(p.getHealth()==health,"The crown is still far overhead a tick after it tears loose");
        for(int i=1;i<WitherGeometry.VAULT_DROP;i++)b.tick();
        h.assertTrue(p.getHealth()<health,"Whoever stands in the band when the rib reaches them is struck ("+(health-p.getHealth())+")");
        h.assertTrue(beside.getHealth()==beside.getMaxHealth()&&far.getHealth()==far.getMaxHealth(),"A step out of the band is enough to be missed by the bone");
        h.assertTrue(b.fall==null&&lands<=WitherGeometry.VAULT_DROP,"It has landed");
        // What it leaves: a flush scar along its line, the pillar under it a stump, and a straight wave each side.
        BlockPos scar=BlockPos.containing(floor.x+6,floor.y-.5,line);
        h.assertTrue(!cage.getBlockState(scar).is(Blocks.POLISHED_BLACKSTONE_BRICKS)&&cage.getBlockState(scar.above()).getCollisionShape(cage,scar.above()).isEmpty(),"The floor keeps the scar, flush: nothing to catch a hovering body");
        h.assertTrue(Ossuary.stump(0)&&cage.getBlockState(top).isAir(),"The pillar it fell across is a stump");
        h.assertTrue(b.ripples.size()==2&&b.ripples.stream().allMatch(r->r.dir!=0),"Two straight waves roll out from its line");
        // The wave: jumpable, as every rolling shock is.
        beside.invulnerableTime=0;far.invulnerableTime=0;far.setPos(far.getX(),floor.y+WitherGeometry.WAVE_HEIGHT+.6,far.getZ());
        for(int i=0;i<30;i++)b.tick();
        h.assertTrue(beside.getHealth()<beside.getMaxHealth(),"The wave catches whoever stood beside the band on the floor");
        h.assertTrue(far.getHealth()==far.getMaxHealth(),"...and passes under whoever is over it");
        h.assertTrue(b.ripples.isEmpty(),"It runs out");
        // Each rib falls once, and it does not reach for one that is too far from anyone.
        p.setPos(floor.add(4,0,rib));
        h.assertTrue(WitherGeometry.vaultRib(p.position(),Ossuary::ribStands,WitherGeometry.VAULT_NEAR)==16,"The next time it is the next rib along");
        for(var q:List.of(p,beside,far))q.setPos(floor.add(0,0,-28));
        h.assertTrue(WitherGeometry.vaultRib(p.position(),Ossuary::ribStands,WitherGeometry.VAULT_NEAR)==WitherGeometry.NO_RIB&&!b.vaultReady(),"With no rib over anyone it does something else");
        h.assertTrue(WitherArena.status(p.getServer()).contains("1 rib"),"The console counts the ribs it has pulled down");
        // The next attempt finds the vault whole.
        for(var q:List.of(p,beside,far))WitherArena.sendHome(q);room(p,420);
        h.assertTrue(WitherArena.enter(p),"A second attempt");
        h.assertTrue(ribCells.stream().noneMatch(c->cage.getBlockState(c).isAir())&&Ossuary.ribStands(rib)&&cage.getBlockState(scar).is(Blocks.POLISHED_BLACKSTONE_BRICKS)&&!cage.getBlockState(top).isAir(),"The rib, the floor and the pillar are whole again");
    }finally{clean(h);}h.succeed();}
    @GameTest(template="rewind_empty",batch="wither_63")
    public static void movesThatNeedTheBrokenRoomGiveWayWhenItIsWhole(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16);var b=fight(h,p);p.setPos(b.position().add(0,0,12));
        // Staged outside what they need (an operator's console, a preview): they do nothing harmful and end.
        float health=p.getHealth();b.start(WitherGeometry.Move.UNDERTOW);
        h.assertTrue(b.tideGap==-1,"No arc has fallen");
        for(int i=0;i<b.actionWindup()+5;i++)b.tick();
        h.assertTrue(b.motion==null&&b.dragged.isEmpty()&&p.getHealth()==health,"A tide with nowhere to go is only a roar");
        b.cancelChain();b.clock+=1000;
        int seed=WitherGeometry.Move.VAULT.ordinal();
        h.assertTrue(seed<32&&WitherGeometry.Move.UNDERTOW.ordinal()<32,"A warning's seed has five bits for its move");
        h.assertTrue(WitherGeometry.damage(WitherGeometry.Move.UNDERTOW,2)==0&&WitherGeometry.damage(WitherGeometry.Move.VAULT,3)>=WitherGeometry.damage(WitherGeometry.Move.SLAM,3)&&WitherGeometry.heavy(WitherGeometry.Move.VAULT),"The tide does no harm itself; a rib is a heavy blow");
    }finally{clean(h);}h.succeed();}
    // ---------------------------------------------------------------- Claire in its fight (wither/ClaireCage, story/claire)

    /** Caged over the dais, fresh lives once, capped rematch, its lines about her, and the drink paid out of her life. */
    @GameTest(template="rewind_empty",batch="wither_claire_1",timeoutTicks=200)
    public static void claireHangsOverTheDaisAndTheWitherDrinksHer(GameTestHelper h){clean(h);try{
        var server=h.getLevel().getServer();
        ServerPlayer p=player(h,16);
        com.jayptucker.heroesevolved.combat.BossLives.set(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER,2);
        com.jayptucker.heroesevolved.combat.BossRematch.set(p,com.jayptucker.heroesevolved.combat.BossRematch.Boss.WITHER,5);
        h.assertTrue(com.jayptucker.heroesevolved.story.claire.ClaireStory.cageNow(server).startsWith("Claire is caged"),"The console cages her");
        var b=fight(h,p);
        h.assertTrue(b.claire!=null,"Her fight has her in it");
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossLives.lost(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER)==0,"Entering her fight gives the lives back");
        com.jayptucker.heroesevolved.combat.BossLives.set(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER,1);
        ClaireCage.entered(p);
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossLives.lost(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER)==1,"Only the first time");
        h.assertTrue(b.rematch()<=WitherGeometry.CLAIRE_REMATCH_CAP,"Five old wins count for one at most: "+b.rematch());
        b.tick();
        h.assertTrue(b.holdsClaire()&&b.claireLife()>.99F,"The drawing knows she's there, whole");
        var actor=b.claire.actor;
        h.assertTrue(actor!=null&&actor.role()==com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role.CLAIRE
                &&actor.position().distanceTo(WitherGeometry.claireCage())<.5,"She stands in her cage over the dais");
        h.assertTrue(actor.isInvulnerable()||!actor.hurt(actor.damageSources().playerAttack(p),10),"Blows on her do nothing");
        h.assertTrue(b.claire.parts.size()>=40,"Bars, bands, floor, cap and chain: "+b.claire.parts.size());
        h.assertTrue(b.claire.spool!=null&&b.claire.spool.position().distanceTo(WitherGeometry.spool())<.1,"The spool sits north of the dais");
        h.assertTrue(b.claire.bar.getPlayers().contains(p),"Her bar shows to the fighter");
        h.assertTrue(WitherSpeech.key(b,1).contains("claire")&&WitherSpeech.key(b,2).contains("claire")&&!WitherSpeech.key(b,0).contains("claire"),
                "Its second and third lines are about her");
        // A blow, then the drink.
        float before=b.getHealth();b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),40);
        float landed=before-b.getHealth();h.assertTrue(landed>0,"The blow lands");
        float hit=b.getHealth();
        for(int i=0;i<=WitherGeometry.CLAIRE_DRINK_EVERY;i++)b.tick();
        h.assertTrue(b.getHealth()>hit+.01F,"It drank: "+hit+" -> "+b.getHealth());
        h.assertTrue(b.getHealth()<=hit+landed*WitherGeometry.CLAIRE_DRINK_SHARE+.01F,"No more than its share of the blow: "+hit+" -> "+b.getHealth()+" of "+landed);
        h.assertTrue(b.claire.drinks==1&&b.claire.life<b.claire.pool,"Her life paid for it");
        h.assertTrue(b.claire.bar.getProgress()<1&&b.claireDrinks()==1,"Her bar and the thread show it");
        // Drunk dry, she has nothing to give.
        b.claire.life=0;b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),40);float dry=b.getHealth();
        for(int i=0;i<=WitherGeometry.CLAIRE_DRINK_EVERY;i++)b.tick();
        float refill=b.claire.pool*WitherGeometry.CLAIRE_REFILL*(WitherGeometry.CLAIRE_DRINK_EVERY+1)/20F;
        h.assertTrue(b.getHealth()<=dry+refill+.01F,"Nothing left to drink but the little she has mended since: "+dry+" -> "+b.getHealth());
    }finally{clean(h);}h.succeed();}

    /** The spool is a shield lock; broken, her thread is cut for a while, it can't drink, and it reels. */
    @GameTest(template="rewind_empty",batch="wither_claire_2",timeoutTicks=200)
    public static void breakingTheSpoolCutsHerThreadAndTheWitherReels(GameTestHelper h){clean(h);try{
        var server=h.getLevel().getServer();
        ServerPlayer p=player(h,16);
        com.jayptucker.heroesevolved.story.claire.ClaireStory.cageNow(server);
        var b=fight(h,p);b.tick();
        var spool=b.claire.spool;
        h.assertTrue(spool!=null&&spool.lock()==com.jayptucker.heroesevolved.combat.BossLocks.Lock.SHIELD,"The spool is a shield lock while the thread holds");
        h.assertTrue(com.jayptucker.heroesevolved.combat.BossLocks.powers().size()>=20,"The lock table knows the twenty powers");
        for(var power:com.jayptucker.heroesevolved.combat.BossLocks.powers())
            h.assertTrue(com.jayptucker.heroesevolved.combat.BossLocks.key(power,com.jayptucker.heroesevolved.combat.BossLocks.Lock.SHIELD)!=null,"Every power answers it: "+power);
        float max=spool.getMaxHealth();spool.invulnerableTime=0;
        h.assertTrue(spool.hurt(b.damageSources().playerAttack(p),max*.3F)&&spool.getHealth()<max,"A blow cracks it");
        spool.take(max*2,p);
        h.assertTrue(spool.isRemoved()&&b.claire.cut(),"Broken, her thread is cut");
        h.assertTrue(b.stagger>0,"The Wither reels");
        b.tick();h.assertTrue(b.claireCut(),"The drawing shows it cut");
        b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),40);float after=b.getHealth();
        for(int i=0;i<=WitherGeometry.CLAIRE_DRINK_EVERY;i++)b.tick();
        h.assertTrue(b.getHealth()<=after+.01F&&b.claire.drinks==0,"Cut, it can't drink");
        for(int i=0;i<WitherGeometry.CLAIRE_CUT;i++)b.tick();
        h.assertTrue(!b.claire.cut(),"The thread knits again");
        b.tick();h.assertTrue(b.claire.spool!=null&&!b.claire.spool.isRemoved(),"And a new spool forms");
    }finally{clean(h);}h.succeed();}

    /** Its death frees her: the world remembers, her scene and talk play, and she lands beside her leader at home. */
    @GameTest(template="rewind_empty",batch="wither_claire_3",timeoutTicks=600)
    public static void itsDeathFreesHerAndSheTalksThenComesHome(GameTestHelper h){
        clean(h);
        var server=h.getLevel().getServer();
        ServerPlayer p=player(h,16);
        com.jayptucker.heroesevolved.story.claire.ClaireStory.cageNow(server);
        var b=fight(h,p);b.tick();
        h.runAtTickTime(598,()->clean(h));
        // The killer stands well off the dais: her talk must draw them in (a talk ends past its reach).
        b.setHealth(1);b.invulnerableTime=0;p.setPos(WitherGeometry.floor().add(0,0,-20));b.hurt(b.damageSources().playerAttack(p),3);
        h.assertTrue(b.dying(),"The killing blow starts its death");
        for(int i=0;i<WitherGeometry.DEATH_TICKS;i++)b.tick();
        var claire=com.jayptucker.heroesevolved.story.claire.ClaireData.get(server);
        h.assertTrue(claire.freed()&&claire.savers().contains(p.getUUID()),"Its death frees her, and the world remembers who did");
        h.assertTrue(com.jayptucker.heroesevolved.journal.Objectives.progress(p).done().contains("claire"),"The Journal marks it");
        h.assertTrue(com.jayptucker.heroesevolved.endgame.EndBattle.storyReady(server),"The End is open to the story now");
        h.startSequence()
                .thenWaitUntil(()->h.assertTrue(com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p)!=null,"Waiting for her talk"))
                .thenExecute(()->{
                    var talk=com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p);
                    h.assertTrue(talk.player==p,"The one who killed it leads her talk");
                    h.assertTrue(p.distanceTo(talk.speaker)<=6.5,"Drawn in front of her to hear it: "+p.distanceTo(talk.speaker));
                    com.jayptucker.heroesevolved.story.dialogue.Dialogue.end(talk);
                    WitherArena.sendHome(p);
                })
                .thenWaitUntil(()->h.assertTrue(com.jayptucker.heroesevolved.story.claire.ClaireHome.find(server)!=null,"Waiting for her to land"))
                .thenExecute(()->{
                    var c=com.jayptucker.heroesevolved.story.claire.ClaireHome.find(server);
                    h.assertTrue(c.role()==com.jayptucker.heroesevolved.story.companion.CompanionEntity.Role.CLAIRE&&c.distanceTo(p)<5,"She lands beside her leader: "+c.distanceTo(p));
                    h.assertTrue(p.getUUID().equals(c.leader()),"Following them first");
                    h.assertTrue(c.getPose()!=Pose.SLEEPING&&c.landing()>0,"She steps out on her feet and stands a moment, not flat as Peter lands");
                    var toward=p.position().subtract(c.position()).multiply(1,0,1).normalize();
                    h.assertTrue(c.getLookAngle().multiply(1,0,1).normalize().dot(toward)>.9,"Turned to the one she arrived beside");
                    var gift=com.jayptucker.heroesevolved.gifted.Gift.read(c);
                    h.assertTrue(gift!=null&&gift.power().equals(ModAbilities.REGENERATION_ID)&&com.jayptucker.heroesevolved.gifted.GiftedMobs.isGood(c),"She heals: Regeneration, a good gift");
                    h.assertTrue(com.jayptucker.heroesevolved.formula.GiftedBlood.claire(c)&&!com.jayptucker.heroesevolved.formula.GiftedBlood.regenerative(c),"And refuses needles");
                    clean(h);
                })
                .thenSucceed();
    }
    /** Apotheosis's Summit tier (and vanilla's Monster Hunter) waits for vanilla's Wither kill: ours must count as it, for every fighter. */
    @GameTest(template="rewind_empty",batch="wither_64",timeoutTicks=400)
    public static void defeatCountsAsTheVanillaWitherForEveryFighter(GameTestHelper h){clean(h);try{
        ServerPlayer p=player(h,16,true),q=player(h,16,true);var b=fight(h,p);WitherArena.enter(q);
        b.operatorDefeat();for(int i=0;i<WitherGeometry.DEATH_TICKS+2&&b.dying();i++)b.tick();h.assertTrue(!b.dying(),"The death scene ends");
        var kills=p.getServer().getAdvancements().get(net.minecraft.resources.ResourceLocation.withDefaultNamespace("adventure/kill_a_mob"));
        for(ServerPlayer x:List.of(p,q)){
            h.assertTrue(x.getAdvancements().getOrStartProgress(kills).getCriterion("minecraft:wither").isDone(),"Each fighter is credited with killing the vanilla Wither");
            h.assertTrue(x.getStats().getValue(net.minecraft.stats.Stats.ENTITY_KILLED.get(EntityType.WITHER))==1,"The kill is counted once in the Wither's statistic");
        }
        h.assertTrue(h.getLevel().getEntitiesOfClass(WitherBoss.class,new AABB(b.blockPosition()).inflate(64)).isEmpty(),"The stand-in body never enters the world");
    }finally{clean(h);}h.succeed();}

    // ---------------------------------------------------------------- Rewind (time/FixedInTime)

    /** A Space-Time fighter at Power Level 16, so Rewind (Level 4) is theirs. */
    private static ServerPlayer timeUser(GameTestHelper h,boolean real,GameProfile profile){
        ServerPlayer p=player(h,16,real,profile);
        p.setData(ModDataAttachments.PLAYER_ABILITIES,PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY,com.jayptucker.heroesevolved.intro.PowerIntroHistory.empty().with(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setPowerLevel(p,16);
        return p;
    }
    /** Fifteen seconds of history, as Rewind keeps it: a sample then, {@code between}, and a sample a moment ago. */
    private static void history(ServerPlayer p,Runnable between){com.jayptucker.heroesevolved.time.RewindHistory.record(p,between);}

    /** A rewind in the Ossuary leaves the Wither as it is: it used to load its old save, health and all, and keep its new phase. */
    @GameTest(template="rewind_empty",batch="wither_rewind_1",timeoutTicks=100)
    public static void rewindLeavesTheWitherAsItIs(GameTestHelper h){clean(h);
        ServerPlayer p=timeUser(h,false,new GameProfile(UUID.randomUUID(),"CageRewinder"));var b=fight(h,p);
        // Its chunk loads a moment after the cage is held; until then the level can't see it, and a rewind wouldn't either.
        h.runAfterDelay(40,()->{try{
            h.assertTrue(((ServerLevel)b.level()).getEntity(b.getUUID())==b,"The cage has loaded round the Wither");
            float[] hurt=new float[1];
            history(p,()->{b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),40);hurt[0]=b.getHealth();});
            h.assertTrue(hurt[0]<b.getMaxHealth(),"The blow lands: "+hurt[0]);
            h.assertTrue(com.jayptucker.heroesevolved.time.TimeRewindService.rewind(p),"Rewind folds back fifteen seconds in the cage");
            h.assertTrue(WitherArena.boss()==b&&!b.isRemoved()&&b.getHealth()==hurt[0],"The Wither keeps its wound: "+b.getHealth()+", was "+hurt[0]);
            h.assertTrue(b.fighters().contains(p),"And the fighter is still in its fight");
        }finally{clean(h);}h.succeed();});
    }

    /**
     * A Space-Time fighter dies in the Ossuary and rewinds the death. The respawned body is a new player object the fight
     * never knew: it counted nobody fighting, reset twenty seconds later and took the Wither with it (December 2026). Now
     * it waits while the death can be undone, doesn't heal meanwhile, and takes them back when they land.
     */
    @GameTest(template="rewind_empty",batch="wither_rewind_2",timeoutTicks=100)
    public static void deathRewindBringsTheFighterBackIntoTheSameFight(GameTestHelper h){clean(h);
        var server=h.getLevel().getServer();
        try{
            GameProfile profile=new GameProfile(UUID.randomUUID(),"CageReturner");
            // Test players: a real one, not in the server's player list, would land from the trip back as if logged out.
            ServerPlayer p=timeUser(h,false,profile);var b=fight(h,p);
            history(p,()->{});
            b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(p),40);float wounded=b.getHealth();
            // A test player skips dying; a real one's death starts with this event, which counts the life and offers the rewind.
            var death=new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(p,p.damageSources().genericKill());
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(death);p.setHealth(0);
            h.assertTrue(!death.isCanceled()&&!p.isAlive()&&com.jayptucker.heroesevolved.time.TimeRewindService.canRewindDeath(p),"The fighter died, and the death can be rewound");
            h.assertTrue(com.jayptucker.heroesevolved.combat.BossLives.lost(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER)==1,"It cost a life");
            // The respawn: a new body with the same id, back in the Overworld.
            ServerPlayer back=timeUser(h,false,profile);back.restoreFrom(p,false);
            var respawned=new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent(back,false);
            WitherEvents.respawn(respawned);com.jayptucker.heroesevolved.events.TimeRewindEvents.onRespawn(respawned);
            h.assertTrue(!WitherArena.inside(back)&&WitherData.get(server).home(profile.getId())!=null,"Home, with the way back kept while the death can be undone");
            // Longer than the fight waits for an empty room, and quiet long enough to mend: it does neither.
            for(int i=0;i<450;i++){WitherArena.tick(server);b.tick();}
            h.assertTrue(WitherArena.boss()==b&&b.isAlive(),"The fight waits for them");
            h.assertTrue(b.getHealth()==wounded,"and doesn't mend meanwhile: "+b.getHealth()+", was "+wounded);
            h.assertTrue(com.jayptucker.heroesevolved.time.TimeRewindService.rewind(back),"The death is rewound");
            com.jayptucker.heroesevolved.time.RewindTravel.finish(server,back.getUUID());
            h.assertTrue(WitherArena.inside(back)&&b.fighters().contains(back),"Back in the cage and in its fight, as the body they have now: in "
                    +back.level().dimension().location()+" at "+back.position()+", alive "+back.isAlive()+", removed "+back.isRemoved()+", spectator "+back.isSpectator()
                    +", fighters "+b.fighters().size()+", boss's level "+b.level().dimension().location());
            h.assertTrue(b.getHealth()==wounded,"The same Wither, still wounded: "+b.getHealth());
            h.assertTrue(com.jayptucker.heroesevolved.combat.BossLives.lost(back,com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER)==0,
                    "and the death undone gives back the life it cost");
            for(int i=0;i<450;i++)WitherArena.tick(server);
            h.assertTrue(WitherArena.boss()==b&&!b.isRemoved(),"And the fight goes on with them in it");
        }finally{clean(h);}h.succeed();
    }

    /** A rewind can't reach back past the Wither's fall: its prizes and its rematch tier are settled. */
    @GameTest(template="rewind_empty",batch="wither_rewind_3",timeoutTicks=100)
    public static void rewindCannotReachBackPastTheWithersFall(GameTestHelper h){clean(h);try{
        ServerPlayer p=timeUser(h,false,new GameProfile(UUID.randomUUID(),"CageVictor"));var b=fight(h,p);
        history(p,()->{
            b.setPos(WitherGeometry.floor().add(6,.35,4));b.setHealth(1);p.setPos(b.position().add(0,0,6));b.hurt(b.damageSources().playerAttack(p),3);
            for(int i=0;i<WitherGeometry.DEATH_TICKS;i++)b.tick();
        });
        h.assertTrue(!b.dying()&&WitherArena.exitPortal()==null,"The Wither has fallen and its exit is opening");
        h.assertTrue(!com.jayptucker.heroesevolved.time.TimeRewindService.rewind(p),"A rewind back across its fall is refused");
        h.assertTrue(WitherArena.inside(p),"and the fighter stays where they are");
    }finally{clean(h);}h.succeed();}

    /**
     * A last life spent is the last light, not a death: the rewind must not offer to undo it, whichever of the two LOWEST
     * listeners runs first (offered, the rewind carried them out of the Asylum and back into the fight).
     */
    @GameTest(template="rewind_empty",batch="wither_rewind_4",timeoutTicks=100)
    public static void theLastLightIsNoDeathToRewind(GameTestHelper h){clean(h);try{
        ServerPlayer p=timeUser(h,false,new GameProfile(UUID.randomUUID(),"CageLastLight"));fight(h,p);
        history(p,()->{});
        var source=p.damageSources().genericKill();
        com.jayptucker.heroesevolved.combat.BossLives.set(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER,2);
        // The rewind's listener first, as if it had been registered before BossLives.
        com.jayptucker.heroesevolved.events.TimeRewindEvents.onDeath(new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(p,source));
        h.assertTrue(!com.jayptucker.heroesevolved.time.TimeRewindService.canRewindDeath(p),"The last life is no death to undo");
        // A life that isn't the last: BossLives counts it first, and the death goes on, so it can be undone.
        com.jayptucker.heroesevolved.combat.BossLives.set(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER,1);
        var death=new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(p,source);
        com.jayptucker.heroesevolved.combat.BossLives.died(death);
        h.assertTrue(!death.isCanceled()&&com.jayptucker.heroesevolved.combat.BossLives.lost(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER)==2,"A life is spent");
        com.jayptucker.heroesevolved.events.TimeRewindEvents.onDeath(death);
        h.assertTrue(com.jayptucker.heroesevolved.time.TimeRewindService.canRewindDeath(p),"and that death can be rewound");
    }finally{clean(h);}h.succeed();}
}
