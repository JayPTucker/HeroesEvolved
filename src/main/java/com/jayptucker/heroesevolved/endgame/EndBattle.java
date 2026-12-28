package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.mixin.EndDragonAccess;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.network.*;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.*;
import com.jayptucker.heroesevolved.story.sylar.*;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.*;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** One native End fight and its worldline continuation. Native completion is deferred, never emulated with an egg. */
public final class EndBattle {
    /**
     * The stages: the Dragon speaks to whoever the portal has just dragged in (GREETING: endgame/Greeting; nobody else's
     * fight has it), fights, falls (FALL), turns back into Sylar (CHANGE), he fights, dies (VICTORY), and it is over.
     */
    public static final int GREETING=0,DRAGON=1,FALL=2,CHANGE=3,SYLAR=4,VICTORY=5,COMPLETE=6;
    private static Encounter current;
    private static boolean rawDragon,releasing;
    private static final Set<UUID> MOVING=new HashSet<>();
    private static final Map<UUID,Long> SWINGS=new HashMap<>();
    private EndBattle(){}
    public static Encounter current(){return current;}
    /** Whether the Dragon's talons still grip {@code p} too hard to slip by crouching (mixin/TalonGripMixin). */
    public static boolean gripped(net.minecraft.world.entity.player.Player p){return current!=null&&current.seal!=null&&!p.level().isClientSide&&current.seal.gripping(p);}
    public static boolean active(){return current!=null&&current.stage<=VICTORY;}
    public static boolean moving(ServerPlayer p){return MOVING.contains(p.getUUID());}
    public static boolean eligible(ServerPlayer p){return !(p instanceof Understudy)&&p.isAlive()&&!p.isSpectator()&&PlayerProgressionService.getPowerLevel(p)>=EndGeometry.MIN_LEVEL
            &&PlayerAbilityService.getData(p).assignedPower().filter(e->e.getValue().isUnlocked()).isPresent();}
    /**
     * The story comes first: the End stays shut until Claire is freed from the Wither's cage, which waits on the way
     * back (docs/time-travel-plan.md, "The story to the flare"); a world that already won its End stays open.
     */
    public static boolean storyReady(MinecraftServer server){
        return com.jayptucker.heroesevolved.story.claire.ClaireData.get(server).freed()||EndData.get(server).completed;}
    /** What the End says when it refuses for the story: "story" before the way back is won, "story_claire" after. */
    public static String storyKey(MinecraftServer server){
        return com.jayptucker.heroesevolved.time.wayback.WayBackData.get(server).won()?"story_claire":"story";}
    public static boolean nativeDragon(EnderDragon dragon){
        if(!(dragon.level() instanceof ServerLevel level)||!level.dimension().equals(Level.END)||level.getDragonFight()==null)return false;
        return dragon.getUUID().equals(level.getDragonFight().getDragonUUID());
    }
    public static boolean managed(EnderDragon dragon){
        if(dragon.level().isClientSide){var v=EndClientState.view();return (dragon.level().dimension().equals(Level.END)&&v.active()||v.greeting()||v.stage()==FALL||v.stage()==CHANGE)&&v.dragon()==dragon.getId();}
        return current!=null&&current.dragon==dragon&&current.stage<=CHANGE||Greeting.standIn(dragon);
    }
    /** Whether {@code p} is living the reveal: from the Dragon's fall until he fights in his own shape (cutscene/CutsceneGuard). */
    public static boolean revealing(ServerPlayer p){
        return current!=null&&(current.stage==FALL||current.stage==CHANGE)&&p.level()==current.level&&(current.party.containsKey(p.getUUID())||inArena(p));
    }
    /** Whether {@code c} is there for the reveal: they stand and hear it, as everyone does (story/companion/CompanionEntity). */
    public static boolean revealing(com.jayptucker.heroesevolved.story.companion.CompanionEntity c){
        return current!=null&&(current.stage==FALL||current.stage==CHANGE)&&com.jayptucker.heroesevolved.story.companion.EndArrival.atFight(current.level,c);
    }
    /** Whether {@code e} is the fallen Dragon, or him with something to say first: nothing goes for him yet (cutscene/CutsceneGuard). */
    public static boolean speaking(Entity e){return current!=null&&(current.stage==FALL||current.stage==CHANGE)&&(e==current.dragon||e==current.sylar);}
    public static boolean rawDragon(){return rawDragon;}
    public static Vec3 flyTarget(EnderDragon dragon){return current!=null&&current.dragon==dragon?current.flyTarget():Greeting.standIn(dragon)?null:dragon.position();}
    public static boolean grounded(EnderDragon dragon){return dragon.level().isClientSide?EndClientState.view().grounded()>0:current!=null&&current.dragon==dragon&&current.grounded>0;}
    public static boolean holdNativeFight(ServerLevel level){return !releasing&&level.dimension().equals(Level.END)&&EndData.get(level.getServer()).checkpoint==SYLAR&&!EndData.get(level.getServer()).completed;}
    public static boolean hideNativeBar(ServerLevel level){return level.dimension().equals(Level.END)&&(active()||holdNativeFight(level));}
    public static boolean sheltered(Entity e){return current!=null&&e.level()==current.level&&e.position().distanceToSqr(current.data.refuge)<8*8;}
    public static boolean inArena(Entity e){return e.level().dimension().equals(Level.END)&&inArena(e.position());}
    /** Is this spot (in the End) inside the arena's ring? */
    public static boolean inArena(Vec3 at){return at.multiply(1,0,1).distanceToSqr(new Vec3(.5,0,.5))<=EndGeometry.ARENA_RADIUS*EndGeometry.ARENA_RADIUS;}
    public static void swing(ServerPlayer p){SWINGS.put(p.getUUID(),p.level().getGameTime());}
    public static void unchargedSwing(ServerPlayer p){SWINGS.remove(p.getUUID());}
    private static boolean charged(DamageSource source,float amount){
        boolean full=false;if(source.getEntity() instanceof Player p){Long at=SWINGS.remove(p.getUUID());full=at!=null&&p.level().getGameTime()-at<=1;}
        return full||amount>=8||source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow&&arrow.isCritArrow();
    }
    /** Explicit entry for preview/test drivers; the gameplay path discovers the native UUID through EndDragonFight. */
    public static Encounter begin(EnderDragon dragon,List<ServerPlayer> players){
        if(current!=null)reset(dragon.level().getServer(),true);
        var level=(ServerLevel)dragon.level();var data=EndData.get(level.getServer());
        if(data.dragon==null||!data.dragon.equals(dragon.getUUID())){
            data.dragon=dragon.getUUID();data.checkpoint=0;data.stage=DRAGON;data.completed=false;data.paid=false;data.pendingXP=0;data.deathTick=0;data.xpTicks.clear();data.participants.clear();data.crystals.clear();
            data.expectedXP=level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT)?level.getDragonFight()!=null&&!level.getDragonFight().hasPreviouslyKilledDragon()?12000:500:0;
        }
        current=new Encounter(level,data,dragon);for(ServerPlayer p:players)current.join(p);return current;
    }
    /**
     * The fight as the portal's pull begins it (endportal/Plunge): the Dragon has something to say to {@code people} first,
     * whom {@code who} says are still there to hear it, on the ground at {@code at}, {@code in} the way to the middle.
     */
    public static Greeting greet(EnderDragon dragon,List<ServerPlayer> people,java.util.function.Supplier<List<ServerPlayer>> who,Vec3 at,Vec3 in){
        begin(dragon,List.of());var e=current;
        e.stage=GREETING;e.greeting=new Greeting(e.level,dragon,at,in,who);e.still=true;
        for(ServerPlayer p:people)e.join(p);e.updateBar();e.broadcast();return e.greeting;
    }
    /** Whether the Dragon has yet to fight: it is speaking, or about to. */
    public static boolean greeting(){return current!=null&&current.stage==GREETING;}
    private static boolean ensure(EnderDragon dragon,DamageSource source){
        if(managed(dragon))return true;if(!nativeDragon(dragon))return false;
        if(current!=null&&current.dragon==dragon||EndData.get(dragon.getServer()).checkpoint==SYLAR)return false;
        if(source.getEntity() instanceof ServerPlayer p&&eligible(p)&&TimeNeeded.may((ServerLevel)dragon.level(),List.of(p),false)){begin(dragon,List.of(p));return true;}
        return false;
    }
    /** Whether the Dragon has nobody to fight yet, and leaves whoever is there alone (TimeNeeded). */
    public static boolean waits(EnderDragon dragon){return current==null&&nativeDragon(dragon)&&!TimeNeeded.enough((ServerLevel)dragon.level());}
    public static boolean dragonHit(EnderDragon dragon,DamageSource source,float incoming){
        if(!ensure(dragon,source))return false;
        return current.hit(dragon,source,incoming,true,null);
    }
    /** A blow on one of the body's parts: the Living Seal weighs it (its head is the weak point; vanilla's quarter is replaced). */
    public static boolean dragonPartHit(EnderDragon dragon,net.minecraft.world.entity.boss.EnderDragonPart part,DamageSource source,float incoming){
        if(!ensure(dragon,source))return false;
        return current.hit(dragon,source,incoming,true,part);
    }
    /** The Living Seal as a lock target (EnderDragonLockMixin): out of reach while it flies. */
    public static com.jayptucker.heroesevolved.combat.BossLocks.Lock dragonLock(EnderDragon dragon){
        return current!=null&&current.dragon==dragon&&current.seal!=null?current.seal.lock():null;
    }
    public static void dragonAnswered(EnderDragon dragon,ServerPlayer player,com.jayptucker.heroesevolved.combat.BossLocks.Key key){
        if(current!=null&&current.dragon==dragon&&current.seal!=null)current.seal.answered(player,key);
    }
    /** What an aimed power can answer about Sylar now: his wings shut round him, or him out of reach. */
    public static com.jayptucker.heroesevolved.combat.BossLocks.Lock sylarLock(SylarEntity sylar){if(copy(sylar)!=null)return com.jayptucker.heroesevolved.combat.BossLocks.Lock.SHIELD;Inheritance duel=sylarDuel(sylar);return duel==null?null:duel.lock();}
    public static void sylarAnswered(SylarEntity sylar,ServerPlayer player,com.jayptucker.heroesevolved.combat.BossLocks.Key key){InheritanceCopies.Copy copy=copy(sylar);if(copy!=null){InheritanceCopies.answered(copy,player,key);return;}Inheritance duel=sylarDuel(sylar);if(duel!=null)duel.answered(player,key);}
    /** His fight, if {@code sylar} is the one fighting it (not a second of him it left behind). */
    public static Inheritance duelIn(ServerLevel level){return current!=null&&current.level==level&&current.stage==SYLAR?current.duel:null;}
    /** The hand-to-hand fight {@code body} is in: his, or one of his copies'. */
    public static com.jayptucker.heroesevolved.combat.duel.Duel duelOf(SylarEntity body){InheritanceCopies.Copy copy=copy(body);return copy!=null?copy:sylarDuel(body);}
    /** His island, for getting loose on it (story/sylar/Unbound): only while he is the one fighting on it. */
    public static com.jayptucker.heroesevolved.story.sylar.Unbound.Ring ringOf(SylarEntity body){return current!=null&&current.stage==SYLAR&&current.sylar==body&&current.duel!=null?current.duel.ring:null;}
    public static Inheritance sylarDuel(SylarEntity sylar){return current!=null&&(current.sylar==sylar||current.duel!=null&&InheritanceCopies.place(current.duel,sylar))?current.duel:null;}
    /** The stones he has torn off the towers and not yet dropped: a power can turn one round (combat/BossLocks). */
    public static List<com.jayptucker.heroesevolved.combat.BossLocks.Lockable> lockables(ServerLevel level,AABB box){
        if(current==null||current.duel==null||current.level!=level)return List.of();
        List<com.jayptucker.heroesevolved.combat.BossLocks.Lockable> out=new ArrayList<>();
        for(var stone:current.duel.stones)if(box.contains(stone.at()))out.add(stone);
        for(var rock:current.duel.rocks)if(box.contains(rock.at()))out.add(rock);
        return out;
    }
    /** The native body's own hurt, past every rule (the fight has already weighed the blow). */
    static boolean reallyHurt(EnderDragon dragon,DamageSource source,float amount){
        rawDragon=true;try{return ((EndDragonAccess)dragon).heroes$reallyHurt(source,amount);}finally{rawDragon=false;}
    }
    public static boolean sylarHit(SylarEntity sylar,DamageSource source,float incoming){
        InheritanceCopies.Copy copy=copy(sylar);if(copy!=null)return InheritanceCopies.hit(copy,source,incoming);
        Inheritance duel=sylarDuel(sylar);
        if(duel!=null&&sylar.places()>0){
            // He is splitting, and in one place after another: a blow finds him only in the one he is in (or was a moment ago).
            if(!InheritanceCopies.reaches(duel,sylar)&&!com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source))return false;
            if(!current.hit(current.sylar,source,incoming,false))return false;
            if(sylar!=current.sylar&&!sylar.isRemoved())sylar.level().broadcastDamageEvent(sylar,source);
            return true;
        }
        return current!=null&&current.sylar==sylar&&current.hit(sylar,source,incoming,false);
    }
    /** Whose power {@code body}'s is: in the last fight his copies, and the places he flickers through, are all him. */
    public static SylarEntity himself(SylarEntity body){return current!=null&&current.duel!=null&&current.level==body.level()?current.duel.sylar:body;}
    /** The copy of him that stands in {@code body} (InheritanceCopies), or null for him himself. */
    static InheritanceCopies.Copy copy(SylarEntity body){return current==null||current.duel==null||!body.copy()?null:InheritanceCopies.of(current.duel,body);}
    public static boolean interference(ServerPlayer p){return current!=null&&current.level==p.level()&&current.suppressed.getOrDefault(p.getUUID(),-1000)>current.clock;}
    public static String mindLine(){return current==null?"An immense, borrowed silence.":current.stage==SYLAR&&current.duel!=null?current.duel.mind():"He is watching how you move. His next pattern is fixed before it lands.";}
    /**
     * Vanilla's fight was told the Dragon is dead (EndFightBattleMixin). The Living Seal never dies the vanilla way (it
     * falls and changes: {@link Encounter#dragonDown}), so this is a body ended outright, by a kill command or a dying
     * vanilla Dragon nobody fought for the story: there is no body left to change, so Sylar stands where it was.
     */
    public static boolean deferDragonCompletion(EnderDragon dragon){
        if(releasing||!nativeDragon(dragon))return false;
        var level=(ServerLevel)dragon.level();var data=EndData.get(level.getServer());
        if(data.completed)return false;
        if(current!=null&&current.stage>=CHANGE)return true;
        if(current==null)current=new Encounter(level,data,null);
        data.dragon=dragon.getUUID();data.checkpoint=SYLAR;data.pendingXP=Math.max(data.pendingXP,data.expectedXP);data.changed();
        current.unmasked(dragon.position());return true;
    }
    public static void dragonDeathTick(EnderDragon dragon){
        if(!managed(dragon))return;var data=current.data;
        if(dragon.dragonDeathTime<data.deathTick)dragon.dragonDeathTime=data.deathTick;
        data.deathTick=dragon.dragonDeathTime;data.changed();
    }
    public static boolean captureXP(EnderDragon dragon,int amount){
        if(current==null||current.dragon!=dragon)return false;
        if(current.data.xpTicks.add(dragon.dragonDeathTime)){current.data.pendingXP+=amount;current.data.changed();}return true;
    }
    /** Null leaves an ordinary vanilla crystal alone. */
    public static Boolean crystalHit(EndCrystal crystal,DamageSource source,float amount){
        if(current==null||crystal.level()!=current.level)return null;
        if(!current.crystals.contains(crystal))return null;
        if(com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source))return null;
        if(current.stage!=DRAGON||!(source.getEntity() instanceof ServerPlayer p)||!eligible(p)||sheltered(p))return false;
        // Every tower crystal mends the Dragon; anyone in the fight may break one (no blast), the two linked ones only by hand and together.
        Boolean linked=current.seal.spires.struck(crystal,p,source);if(linked!=null)return linked;
        current.seal.crystalBroken(crystal,p);return true;
    }
    public static void tick(MinecraftServer server){
        ServerLevel level=server.getLevel(Level.END);if(level==null)return;
        if(current==null){
            EndData data=EndData.get(server);
            // (Not whoever the portal is still bringing in: it begins the fight for them, endportal/Plunge.)
            List<ServerPlayer> people=level.players().stream().filter(p->eligible(p)&&inArena(p)&&!com.jayptucker.heroesevolved.endportal.Plunge.crossing(p)).toList();
            if(people.isEmpty())return;
            // It takes somebody who can bend time (TimeNeeded); not what is left of his death, which whoever is here sees out.
            if(data.checkpoint==SYLAR&&!data.completed){if(data.stage==VICTORY||TimeNeeded.may(level,people,true))resume(level,data,people);}
            else if(level.getDragonFight()!=null){
                Entity e=level.getDragonFight().getDragonUUID()==null?null:level.getEntity(level.getDragonFight().getDragonUUID());
                if(e instanceof EnderDragon dragon&&dragon.isAlive()){
                    if(!TimeNeeded.may(level,people,false))TimeNeeded.circle(dragon);
                    else if(level.getGameTime()%10==0)begin(dragon,people);
                }
            }
        }
        if(current!=null){for(ServerPlayer p:level.players())if(eligible(p)&&inArena(p)&&!com.jayptucker.heroesevolved.endportal.Plunge.crossing(p))current.join(p);current.tick();}
    }
    /**
     * {@code people} come back to a saved checkpoint: Sylar waiting to be fought, or, if he had already taken his last hit
     * when the world was closed, the rest of his death ({@link Encounter#dieAgain}). Beaten once, he is never fought again.
     */
    static Encounter resume(ServerLevel level,EndData data,List<ServerPlayer> people){
        // (Asked first: a new encounter writes its own stage over the saved one.)
        boolean beaten=data.stage==VICTORY;
        current=new Encounter(level,data,null);for(ServerPlayer p:people)current.join(p);
        if(beaten)current.dieAgain();else current.waiting();
        return current;
    }
    // ---------------------------------------------------------------- the admin console (admin/AdminEvents)

    /** One line for the admin menu: what stage the End is at and what the Living Seal is doing. */
    public static String status(MinecraftServer server){
        EndData data=EndData.get(server);
        if(current==null)return data.checkpoint==SYLAR&&!data.completed?data.stage==VICTORY?"Sylar is beaten, his death cut short: the next eligible arrival sees the rest of it, and the win is paid."
                :"Sylar checkpoint saved: the next eligible arrival starts a fresh Inheritance attempt."+TimeNeeded.status(server)
                :data.completed?"The End is complete. Start summons a fresh Dragon fight on the main island.":"No End fight. Start brings the selected player to the main island and wakes the Dragon."+TimeNeeded.status(server);
        var e=current;
        String who=e.fighters().size()+" fighter(s)"+Spent.status(e);
        if(e.stage==DRAGON&&e.dragon!=null&&e.seal!=null){
            var s=e.seal;float units=e.damage.units(e.dragon);
            return "The Living Seal, phase "+e.phase+"; "+Math.round(e.dragon.getHealth()*units)+" / "+Math.round(e.damage.effective())+" health; "+who+". "
                    +String.format(java.util.Locale.ROOT,"Scaled for a party worth %.2f (its blows x%.2f, warnings x%.2f). ",s.partyWeight(),
                    com.jayptucker.heroesevolved.combat.BossScaling.blowScale(s.fightersAverage()),com.jayptucker.heroesevolved.combat.BossScaling.windupScale(s.fightersAverage()))
                    +e.damage.gear.describe(e.fighters())+e.suits.status(e.fighters())+s.brood.status()
                    +(e.phase==1?(s.shattered?"Seal shattered. ":"Seal: "+s.warding()+" / 4 knots warding (gate at "+Math.round(SealGeometry.SEAL_GATE*100)+"%). "):s.feeding>=0?"Drinking from knot "+s.feeding+". ":"Knots sleeping. ")
                    +(s.crash>0?"Crashed, stunned. ":s.airborne()?"Hunting in the air"+(s.drag>0?String.format(java.util.Locale.ROOT," (dragged %.0f%%)",s.drag*100):"")+". ":"On the ground. ")
                    +(s.casting!=null?s.casting.name()+" winding up"+(s.feint?" (feint)":"")+"; ":"")+"stance "+s.stance+" / "+SealGeometry.STANCE_HITS+". Cancel ends the attempt; fighters keep their belongings.";
        }
        String stage=switch(e.stage){case GREETING->e.castOff!=null?e.castOff.status():"The Dragon is speaking to them, before the fight ("+(e.greeting==null?0:e.greeting.t())+" / "+(e.greeting==null?0:e.greeting.length())+" ticks)";case FALL->"The Dragon has fallen ("+e.stageAge+" / "+EndGeometry.FALL_TICKS+" ticks)";case CHANGE->e.free!=null?e.free.status():"The Dragon is changing back into Sylar ("+e.stageAge+" / "+(e.returning?EndGeometry.RETURN_TICKS:EndGeometry.CHANGE_TICKS)+" ticks)";case SYLAR->"Sylar's Inheritance, phase "+e.phase;case VICTORY->e.cut!=null&&e.stageAge<-e.before()?"How it would have ended ("+(e.stageAge+e.before()+e.cut.lead())+" / "+e.cut.lead()+" ticks)":e.stageAge<-EndGeometry.WORDS_TICKS-e.talk()?"The last cut ("+(e.stageAge+e.before())+" / "+LastCutGeometry.CUT_TICKS+" ticks)":e.stageAge<-EndGeometry.WORDS_TICKS?"Peter and Claire face him ("+(e.stageAge+e.talk()+EndGeometry.WORDS_TICKS)+" / "+e.talk()+" ticks)":e.stageAge<0?"His last words":e.stageAge<EndGeometry.WAVE?"His last line":e.stageAge<EndGeometry.HOLE_OPEN?"His wave, and he rises":"The black hole";default->"Complete";};
        if(Understudy.now()!=null)stage+="; somebody plays "+Understudy.now().getGameProfile().getName()+", who isn't here";
        return stage+(e.boss()!=null?"; "+Math.round(e.boss().getHealth())+" / "+Math.round(e.boss().getMaxHealth())+" health":"")+(e.duel!=null?"; "+e.duel.status():"")+"; "+who+". "+e.damage.gear.describe(e.fighters())+e.suits.status(e.fighters());
    }
    /** The admin menu's starts: wake the Dragon, advance a phase, break its locks, ground it, finish the Dragon. */
    public static final int FREE_ENERGY=13;
    public static String operatorStart(ServerPlayer target,int variant){
        var server=target.getServer();ServerLevel end=server.getLevel(Level.END);
        if(end==null)return "This server has no End dimension.";
        if(variant==0){
            if(active())return "An End fight is already running; cancel it first.";
            if(!eligible(target))return "The End answers awakened players at Power Level "+EndGeometry.MIN_LEVEL+" or above; raise the selected player's level first.";
            var fight=end.getDragonFight();if(fight==null)return "The End here has no dragon fight.";
            if(target.level()!=end){double y=EndGeometry.waveHeight(end,17,21,65);end.getChunk(BlockPos.containing(17,y,21));place(target,end,new Vec3(17.5,y,21.5),target.getYRot(),0);}
            Entity body=fight.getDragonUUID()==null?null:end.getEntity(fight.getDragonUUID());
            EnderDragon dragon=body instanceof EnderDragon d&&d.isAlive()?d:null;
            if(dragon==null){
                var access=(EndFightAccess)fight;access.heroes$needsScan(false);access.heroes$dragonKilled(false);
                dragon=EntityType.ENDER_DRAGON.create(end);if(dragon==null)return "Could not create the Dragon.";
                dragon.setPos(.5,89,.5);dragon.setDragonFight(fight);access.heroes$dragonUUID(dragon.getUUID());end.addFreshEntity(dragon);
                EndData.get(server).completed=false;
            }
            begin(dragon,List.of(target));return "The Living Seal wakes over the main island.";
        }
        var e=current;
        // The beats after the fall (2.0 part one), for testing: each moves the running fight on to its next beat.
        if(variant>=6&&e!=null)switch(variant){
            case 6->{if(e.stage!=FALL)return "The Dragon isn't lying fallen now.";e.startChange();return "The Dragon begins to change back into Sylar.";}
            case 7->{if(e.stage!=CHANGE)return "Nothing is changing now.";if(e.sylar==null||e.sylar.isRemoved())e.standUp();if(e.dragon!=null&&!e.dragon.isRemoved())e.dragon.discard();e.beginSylar();return "Sylar's Inheritance begins.";}
            case FREE_ENERGY->{if(e.stage!=CHANGE)return "Only while he reveals himself, before his fight.";return e.toFreeEnergy()?"He goes for the charge in what they wear.":"Nobody here is wearing charged armor, or he is already taking it.";}
            case 8->{if(e.stage!=SYLAR)return "Sylar isn't fighting now.";e.killingBlow=target.damageSources().playerAttack(target);e.startVictory();return "Sylar is beaten: the last cut.";}
            case 9->{if(e.stage!=VICTORY||e.stageAge>=0)return "Not during the last cut or his last words.";if(e.cut!=null)e.cut.finish();e.stageAge=-1;e.hush();
                if(e.cut!=null)e.cut.moveTo(e.before()-1);return "The last cut and his last words are cut short: it gets away from him.";}
            case 10->{if(e.stage!=VICTORY||e.stageAge>=EndGeometry.HOLE_OPEN)return "Only after he is beaten, before the hole opens.";e.hush();
                if(e.cut!=null)e.cut.finish();else if(e.stageAge<0)e.crack();e.stageAge=EndGeometry.HOLE_OPEN-1;
                if(e.cut!=null)e.cut.moveTo(e.before()+EndGeometry.HOLE_OPEN-1);return "The black hole opens.";}
            // The two linked pillars and the tower crystals (SealSpires).
            case 14,15,16->{if(e.stage!=DRAGON||e.seal==null)return "Only while the Dragon fights.";
                return variant==14?e.seal.spires.operatorOpen():variant==15?e.seal.spires.operatorBreak():e.seal.spires.operatorUp(target);}
            // Out of lives (Spent).
            case 17,18->{if(e.stage!=DRAGON&&e.stage!=SYLAR)return "Only while the Dragon or Sylar fights.";return variant==17?Spent.operatorOne(target):Spent.operatorAll(e);}
            default->{}
        }
        if(variant>=6)return "No End fight is running.";
        if(e==null||e.boss()==null||e.stage!=DRAGON&&e.stage!=SYLAR)return "No live End boss.";
        switch(variant){
            case 1->{if(e.phase>=3)return "Already in the last phase.";e.boss().setHealth(e.boss().getMaxHealth()*(e.phase==1?.6F:.27F));e.phaseChange();return "Advanced to phase "+e.phase+".";}
            case 2->{if(e.stage!=DRAGON)return "Sylar has no knots.";return e.seal.operatorBreak();}
            case 3->{if(e.stage!=DRAGON)return "Only the Dragon can be grounded.";e.seal.interrupt();e.seal.crashDown(SealGeometry.CRASH_TICKS);return "The Dragon crashes to the island, stunned.";}
            case 4->{if(e.stage!=DRAGON)return "The Dragon has already fallen.";e.dragonDown(e.dragon.damageSources().magic());return "The Dragon falls.";}
            case 5->{if(e.stage!=DRAGON)return "Only the Dragon has a brood.";return e.seal.brood.spewNow();}
            default->{return "Unknown start option.";}
        }
    }
    /** The console's row of Sylar's own moves in the last fight, by name ({@link Inheritance#OPERATOR}). */
    public static String operatorMove(ServerPlayer target,int variant){
        var e=current;
        if(e==null||e.stage!=SYLAR||e.duel==null)return "Sylar isn't fighting now; use Skip to Sylar's fight first.";
        return e.duel.operator(variant,target);
    }
    /** The console's row of the Dragon's own moves, by name ({@link SealFight#OPERATOR}). */
    public static String operatorDragon(ServerPlayer target,int variant){
        var e=current;
        if(e==null||e.stage!=DRAGON||e.seal==null||e.dragon==null)return "The Dragon isn't fighting now; start the End fight first.";
        return e.seal.operator(variant,target);
    }
    public static boolean dragonFights(){return current!=null&&current.stage==DRAGON&&current.seal!=null&&current.dragon!=null;}
    public static String dragonStatus(){return dragonFights()?"Phase "+current.phase+"; "+current.seal.status():"The Dragon isn't fighting. Start the End fight.";}
    /** Whether he is taking the charge out of what they wear, the end of his reveal; whether {@code p} wears any such armor; and a charge back in it. */
    public static boolean drainsArmor(){return current!=null&&current.free!=null;}
    /** The console, going back to that beat: as he does it the first time, not as he does to a party that has come back to him. */
    public static String drainArmor(ServerPlayer target){if(current!=null&&current.stage==CHANGE)current.returning=false;return operatorStart(target,FREE_ENERGY);}
    public static boolean wearsPower(ServerPlayer p){return SuitDrain.wears(p);}
    public static void recharge(ServerPlayer p){SuitDrain.recharge(p);}
    public static boolean sylarFights(){return current!=null&&current.stage==SYLAR&&current.duel!=null;}
    public static String sylarStatus(){return sylarFights()?"Phase "+current.phase+"; "+current.duel.status():"Sylar isn't fighting. Start the End fight, then skip to his.";}
    public static void returnHome(ServerPlayer p){
        var data=EndData.get(p.getServer());var home=data.home(p.getUUID());ServerLevel level=home==null?null:p.getServer().getLevel(home.dimension());
        if(level==null||level.dimension().equals(Level.END))level=p.getServer().overworld();
        Vec3 at=home==null||home.dimension().equals(Level.END)?Vec3.atBottomCenterOf(level.getSharedSpawnPos()):home.at();
        level.getChunk(BlockPos.containing(at));if(!level.noCollision(p,p.getBoundingBox().move(at.subtract(p.position()))))at=Vec3.atBottomCenterOf(level.getSharedSpawnPos());
        if(onEndPortal(level,at)){
            BlockPos origin=BlockPos.containing(at);
            escape:for(int radius=1;radius<=5;radius++)for(int dy=0;dy<=2;dy++)for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
                if(Math.max(Math.abs(dx),Math.abs(dz))!=radius)continue;BlockPos cell=origin.offset(dx,dy,dz);if(!level.hasChunkAt(cell))continue;
                Vec3 candidate=Vec3.atBottomCenterOf(cell).add(0,.02,0);
                if(!onEndPortal(level,candidate)&&!level.getBlockState(cell.below()).getCollisionShape(level,cell.below()).isEmpty()
                        &&level.noCollision(p,p.getBoundingBox().move(candidate.subtract(p.position())))){at=candidate;break escape;}
            }
        }
        place(p,level,at,home==null?p.getYRot():home.yaw(),home==null?0:home.pitch());p.setPortalCooldown();data.forgetHome(p.getUUID());deliver(p);
    }
    private static boolean onEndPortal(ServerLevel level,Vec3 at){BlockPos cell=BlockPos.containing(at);return level.getBlockState(cell).is(net.minecraft.world.level.block.Blocks.END_PORTAL)||level.getBlockState(cell.below()).is(net.minecraft.world.level.block.Blocks.END_PORTAL);}
    public static void place(ServerPlayer p,ServerLevel level,Vec3 at,float yaw,float pitch){
        MOVING.add(p.getUUID());try{p.teleportTo(level,at.x,at.y,at.z,yaw,pitch);p.absMoveTo(at.x,at.y,at.z,yaw,pitch);p.setYHeadRot(yaw);p.yBodyRot=yaw;}finally{MOVING.remove(p.getUUID());}
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
    }
    public static void rescue(ServerPlayer p){
        ServerLevel level=p.getServer().getLevel(Level.END);if(level==null)return;Vec3 at=FallenFighter.refuge(level,EndData.get(p.getServer()),p);
        place(p,level,at,p.getYRot(),0);p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING,100));
    }
    public static void deliver(ServerPlayer p){for(ItemStack stack:EndData.get(p.getServer()).take(p.getUUID(),p.registryAccess()))if(!p.getInventory().add(stack))p.drop(stack,false);}
    public static void reset(MinecraftServer server,boolean preserve){
        EndChannel.cancelAll();if(current!=null){current.cleanup();current=null;}
        ServerLevel level=server.getLevel(Level.END);EndData data=EndData.get(server);
        if(level!=null){if(!data.scenery.isEmpty()){EndScenery.ready(level,data.scenery.keySet());EndScenery.restore(level,data);}EndScenery.release(level);}
        if(!preserve){data.stage=0;data.checkpoint=0;data.completed=false;data.dragon=null;data.pendingXP=0;data.xpTicks.clear();data.participants.clear();}
        data.changed();SWINGS.clear();MOVING.clear();
    }
    public static final class Encounter {
        public final ServerLevel level;public final EndData data;
        public final EnderDragon dragon;public SylarEntity sylar;public final SealFight seal;
        /** Sylar's own fight, from the reveal's end until his last hit. */
        public Inheritance duel;
        public final Map<UUID,ServerPlayer> party=new LinkedHashMap<>();
        /** What the two of them take out of powered armor. */
        final SuitDrain suits=new SuitDrain(this);
        final EndDamage damage=new EndDamage();final ServerBossEvent bar=new ServerBossEvent(Component.translatable("endgame.heroesevolved.dragon.1"),BossEvent.BossBarColor.PURPLE,BossEvent.BossBarOverlay.NOTCHED_10);
        final List<EndCrystal> crystals=new ArrayList<>();
        final List<Vec3> marks=new ArrayList<>();final List<EndBolt> bolts=new ArrayList<>();
        final Map<UUID,Integer> suppressed=new HashMap<>();final Map<ItemEntity,UUID> prizes=new LinkedHashMap<>();
        public int stage=DRAGON,phase=1,clock,stageAge,grounded,stagger,spent,transition,rest=140,active,windup,empty,lastHurt=-1000;
        int crystalCursor,closeIn=-1;boolean bypass,still;
        /** Server ticks its own time has missed: stopped, or between the ticks of slowed time ({@link #bossTime}). */
        int held;
        /**
         * Server ticks since the fight began. {@code clock} is the boss's own time, which stopped and slowed time hold:
         * its moves, cooldowns and marks run on it. Whatever is really about the players runs on this instead: the damage
         * caps' windows, how long since anyone hit it, the bar and the view sent to clients.
         */
        int now(){return clock+held;}
        /**
         * Whether the boss's own time runs this tick, by the one question every creature's time answers
         * (time/TemporalMobTime). The fight ticks on the server, outside the boss's own entity tick, so stopping that
         * alone once froze the picture while the unseen fight went on moving and hitting (the user, December 21, 2026).
         * The scripted beats (the fall, the change, his death) are nobody's to stop.
         */
        private boolean bossTime(){return stage!=DRAGON&&stage!=SYLAR||boss()==null||com.jayptucker.heroesevolved.time.TemporalMobTime.advances(boss());}
        /** Whether time runs at {@code at} this tick: a pool or a running ring keeps the pace of the field it lies in, as its drawing does (SetPieceClient.rate). */
        boolean runs(Vec3 at){int every=com.jayptucker.heroesevolved.time.TimeFlow.interval(level,at.x,at.z);return every==1||every>1&&Math.floorMod(level.getGameTime(),every)==0;}
        public final float[] charge=new float[4];final int[] altarCooldown=new int[4];
        public Vec3 castFrom=Vec3.ZERO,target=Vec3.ZERO;
                DamageSource killingBlow;UUID killer;
        /** Who still gets a life back for the Dragon's fall, if they have none (Spent.secondWind); and how long everyone has been down. */
        final Set<UUID> owed=new HashSet<>();int beaten;
        /** The Dragon throwing everyone off the End, once they are all down (CastOff); null before. */
        CastOff castOff;
        /** How many of his last words he has said (EndGeometry.WORD_AT). */
        int words;
        /** His death's first beat: the last cut (LastCut), from his last hit until his last words. */
        LastCut cut;
        /** What the Dragon says before the fight (GREETING), or null. */
        Greeting greeting;
        Encounter(ServerLevel level,EndData data,EnderDragon dragon){
            if(data.stage!=VICTORY)data.look=null;
            this.level=level;this.data=data;this.dragon=dragon;seal=dragon==null?null:new SealFight(this);EndScenery.hold(level);EndScenery.build(level,data);
            if(dragon!=null){
                EndScenery.crowns(level,data);seal.spires.raise();
                stage=DRAGON;data.stage=DRAGON;dragon.setNoAi(false);dragon.setSilent(false);dragon.getPhaseManager().setPhase(EnderDragonPhase.HOVERING);
                damage.scaleTo(dragon,SealGeometry.BASE_HEALTH*Crowd.health(1));dragon.setHealth(dragon.getMaxHealth());dragon.setCustomName(Component.translatable("endgame.heroesevolved.dragon.1"));
                discoverCrystals();seal.formKnots();
            }else{stage=CHANGE;data.stage=CHANGE;}
            updateBar();data.changed();
        }
        public LivingEntity boss(){return stage<=FALL||stage==CHANGE&&(sylar==null||sylar.isRemoved())?dragon:sylar;}
        public void still(boolean value){still=value;if(boss()!=null)boss().setDeltaMovement(Vec3.ZERO);}
        public void holdOff(int ticks){rest=Math.max(rest,ticks);}
        /** The rematch tier (combat/BossRematch): the most any fighter has beaten the End, only raised during an attempt. */
        int rematch;
        public int rematch(){rematch=Math.max(rematch,com.jayptucker.heroesevolved.combat.BossRematch.tier(fighters(),com.jayptucker.heroesevolved.combat.BossRematch.Boss.END));return rematch;}
        /** Inheritance Sylar's health for everyone who has joined, by their powers and levels as the Seal's (BossScaling, Crowd), and his wins. */
        float sylarHealth(){float w=0;for(ServerPlayer p:party.values())w+=com.jayptucker.heroesevolved.combat.BossScaling.strength(p,SealGeometry.BASELINE_LEVEL);
            w+=com.jayptucker.heroesevolved.combat.BossScaling.companionWeight(party.values());
            return EndGeometry.SYLAR_HEALTH*Crowd.health(party.isEmpty()?1:w)*com.jayptucker.heroesevolved.combat.BossRematch.health(rematch());}
        /** Everyone on their feet in it: whoever is out of lives, down on one knee, is no longer counted (Spent). */
        public List<ServerPlayer> fighters(){return party.values().stream().filter(p->eligible(p)&&!p.isRemoved()&&p.level()==level&&inArena(p)&&!sheltered(p)&&!Spent.down(p)).toList();}
        public void join(ServerPlayer p){
            if(!eligible(p)||p.level()!=level)return;
            var was=party.put(p.getUUID(),p);boolean added=was==null;if(was!=null&&was!=p)bar.removePlayer(was);data.participants.add(p.getUUID());bar.addPlayer(p);
            if(stage==DRAGON&&seal!=null)seal.join(p);
            // Every attempt at the End begins with all three lives (Spent: running out of them is no longer for good).
            if(added&&com.jayptucker.heroesevolved.combat.BossLives.lost(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.FINALE)>0)
                com.jayptucker.heroesevolved.combat.BossLives.set(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.FINALE,0);
            if(added){if(boss()!=null&&stage==SYLAR)damage.scaleTo(boss(),sylarHealth());
                if(stage!=GREETING)SylarVoice.narrate(p,"endgame.heroesevolved.arrive");data.changed();}
        }
        /**
         * Everyone is out of lives (Spent). The Dragon throws them all off the End, back to the Overworld, and the fight is
         * lost (CastOff). Sylar has them where he wants them, and it ends as it does when he is beaten: they undo it (LastCut).
         */
        void allDown(){
            if(stage==SYLAR){startVictory(true);return;}
            if(dragon==null)return;
            List<ServerPlayer> all=audience().stream().filter(p->p.isAlive()&&!p.isSpectator()).toList();
            cancelCast();clearHazards();seal.cancelAll();
            stage=GREETING;still=true;Spent.release();castOff=new CastOff(level,dragon,all,data.floor,false);
            updateBar();broadcast();
        }
        private void castTick(){
            if(castOff.tick()){castOff=null;still=false;stage=DRAGON;abandon();return;}
            stageAge=castOff.t();grounded=castOff.grounded()?1:0;
            if(castOff.changed()||now()%5==0)broadcast();
        }
        /** It speaks; and once it has, the fight begins as any other does. */
        private void greetTick(){
            if(castOff!=null){castTick();return;}
            if(dragon==null||dragon.isRemoved()&&dragon.getRemovalReason()!=null&&!dragon.getRemovalReason().shouldDestroy()){abandon();return;}
            if(clock%10==0){discoverCrystals();SetPiecePayload.send(level,Piece.END_BATTLE_REFUGE,data.refuge.add(0,1.6,-3),data.refuge.add(0,1.6,-2),1,null);}
            boolean over=greeting==null||greeting.tick();
            stageAge=greeting==null?0:greeting.t();grounded=greeting!=null&&greeting.grounded()?1:0;
            if(over){
                greeting=null;still=false;stage=DRAGON;stageAge=clock=0;grounded=0;rest=Math.max(rest,60);updateBar();
                for(ServerPlayer p:party.values()){seal.join(p);if(p.level()==level)SylarVoice.narrate(p,"endgame.heroesevolved.arrive");}
                broadcast();
            }else if(greeting.changed()||now()%5==0)broadcast();
        }
        /** Peter or Claire stepped in part way (story/companion/EndArrival): their weight counts from now, as a late fighter's does. */
        public void companionsCame(){
            if(stage==DRAGON&&seal!=null)for(ServerPlayer p:fighters())seal.join(p);
            else if(stage==SYLAR&&boss()!=null){float health=sylarHealth();if(health>damage.effective())damage.scaleTo(boss(),health);}
        }
        void discoverCrystals(){
            // A player can arrive before the pillar chunks become entity-ticking. Discover their crystals as they wake.
            for(var spike:net.minecraft.world.level.levelgen.feature.SpikeFeature.getSpikesForLevel(level))
                for(EndCrystal crystal:level.getEntitiesOfClass(EndCrystal.class,spike.getTopBoundingBox(),c->true))
                    if(!crystals.contains(crystal)){crystals.add(crystal);if(data.crystals.stream().noneMatch(at->at.distanceToSqr(crystal.position())<1))data.crystals.add(crystal.position());}
            if(seal!=null)seal.spires.find();
            if(crystalCursor==0)crystals.sort(Comparator.comparingDouble(c->Math.atan2(c.getZ(),c.getX())));data.changed();
        }
        /** The altars are counter-resonators against Sylar; while the Dragon lives they hold its knots instead. */
        public boolean canChannel(int index){return stage==SYLAR&&index>=0&&index<data.anchors.size()&&clock>=altarCooldown[index]&&duel!=null&&duel.changing<0&&duel.broken==0;}
        public void overloaded(int index,ServerPlayer p){
            if(!canChannel(index))return;altarCooldown[index]=clock+400;charge[index]=0;active=(index+1)%4;
            Vec3 altar=data.anchors.get(index);
            SetPiecePayload.send(level,Piece.INHERIT_CHAINS,altar,sylar.position().add(0,1.2,0),1,sylar);
            level.playSound(null,altar.x,altar.y,altar.z,SoundEvents.CHAIN_BREAK,SoundSource.HOSTILE,3,.5F);
            level.playSound(null,sylar.getX(),sylar.getY(),sylar.getZ(),SoundEvents.CHAIN_PLACE,SoundSource.HOSTILE,3,.6F);
            roomDamage(.05F,p);if(stage==SYLAR&&duel!=null&&duel.changing<0)duel.chained(altar);
        }
        /** A designed bite out of the Dragon (a backfire): {@code fraction} of its health, past the caps. */
        void bypassDragon(float fraction,ServerPlayer p){
            if(stage!=DRAGON||dragon==null||!dragon.isAlive())return;
            ServerPlayer credit=p!=null?p:fighters().stream().findFirst().orElse(null);
            DamageSource source=credit==null?dragon.damageSources().magic():dragon.damageSources().indirectMagic(dragon,credit);
            float amount=damage.effective()*fraction/Math.max(1,damage.units(dragon));
            boolean lethal=amount>=dragon.getHealth();float actual=Math.min(amount,Math.max(0,dragon.getHealth()-1));
            if(actual>0)reallyHurt(dragon,source,lethal?amount:actual);lastHurt=now();
            if(credit!=null)killer=credit.getUUID();
            if(lethal)dragonDown(source);else phaseChange();
        }
        /**
         * The Dragon falls (docs/the-living-seal.md, "The fall"): out of the sky onto the island, where it lies still, with
         * no vanilla death and no light show. Every fighter is credited with killing it now, and the checkpoint is saved:
         * from here a wipe comes back to Sylar waiting ({@link #waiting}).
         */
        void dragonDown(DamageSource source){
            if(stage!=DRAGON||dragon==null)return;
            killingBlow=source;cancelCast();clearHazards();
            stage=FALL;stageAge=0;data.stage=FALL;data.checkpoint=SYLAR;data.pendingXP=Math.max(data.pendingXP,data.expectedXP);data.changed();
            dragon.setHealth(1);dragon.getPhaseManager().setPhase(EnderDragonPhase.HOVERING);
            // Every fighter killed the Ender Dragon, for vanilla's advancements and Apotheosis's world tiers (vanilla credits only the last blow, and only through die).
            com.jayptucker.heroesevolved.combat.BossCredit.slain(party.values(),dragon,false);
            Spent.secondWind(this);
            stage(0,dragon.position());
            if(seal!=null)seal.fall(scene!=null);
            // MUSIC HOOK (the user's own cue): the victory chord as it falls, broken off at EndGeometry.CHORD_BREAK (client/sound/EndBattleMusic).
            updateBar();broadcast();
        }
        /** Everyone in the End who sees the fall and the change: the party, and anyone else on the island. */
        List<ServerPlayer> audience(){
            List<ServerPlayer> out=new ArrayList<>();for(UUID id:party.keySet()){ServerPlayer p=live(id);if(p!=null&&p.level()==level&&!p.hasDisconnected()&&!out.contains(p))out.add(p);}
            for(ServerPlayer p:level.players())if(!out.contains(p)&&inArena(p)&&!(p instanceof Understudy))out.add(p);return out;
        }
        /** Where the Dragon lies, and the way it faces: the change's feet. */
        Vec3 lay=Vec3.ZERO;float layYaw;
        /** The fall and all he says after it, as one cutscene for everybody here (Reveal); null where it is switched off, and for a party that has seen it. */
        Reveal scene;
        /** What he says last before he fights (Reveal.Words); null until he gets to it. */
        Reveal.Words closing;
        /** They all have places to see it from, {@code from} ticks into it; near {@code near}. */
        private void stage(int from,Vec3 near){
            if(scene!=null)scene.stop();
            scene=null;closing=null;
            List<ServerPlayer> all=audience().stream().filter(p->p.isAlive()&&!p.isSpectator()&&!sheltered(p)).toList();
            if(all.isEmpty()||!com.jayptucker.heroesevolved.cutscene.Cutscenes.on(com.jayptucker.heroesevolved.cutscene.Cutscene.REVEAL))return;
            for(ServerPlayer p:all){LastCut.letGo(p);p.stopRiding();}
            scene=new Reveal(level,all,com.jayptucker.heroesevolved.story.companion.EndArrival.atFight(level),near,data.floor,grounded>0,from);
        }
        /** One tick of that: {@code t} ticks into it. */
        private void film(int t){
            if(scene==null)return;
            if(scene.enough()){skipReveal();return;}
            // (Whether he goes for their suits is settled once he has listened: until then it is what he would hear now.)
            boolean suits=free!=null||(stage==FALL||stageAge<EndGeometry.CHANGE_TICKS)&&!FreeEnergy.charged(this).isEmpty();
            var last=closing!=null?closing:lastWords();
            if(t==RevealGeometry.LANDS&&stage==FALL&&seal!=null){seal.down();broadcast();}
            scene.tick(t,dragon==null||dragon.isRemoved()?null:dragon,sylar==null||sylar.isRemoved()?null:sylar,Reveal.Plan.of(suits,last));
        }
        private Reveal.Words lastWords(){return new Reveal.Words(SylarStalk.studiedPage(level.getServer(),fighters()),peterLine(level.getServer()),returning);}
        /** They have all seen enough: he has said it, he has what was in their suits, and he fights. */
        void skipReveal(){
            com.jayptucker.heroesevolved.story.dialogue.Speech.cut(audience());
            if(dragon!=null&&!dragon.isRemoved())dragon.discard();
            if(stage==FALL){if(seal!=null)seal.cleanup();stage=CHANGE;returning=false;}
            if(scene!=null)lay=scene.stood();
            standUp();if(sylar!=null&&scene!=null)sylar.moveTo(lay.x,lay.y,lay.z,Reveal.turned(scene.to),0);
            for(ServerPlayer p:live())if(p.level()==level)award(p,"false_victory");
            if(free==null)free=FreeEnergy.listen(this);
            if(free!=null)free.atOnce();
            beginSylar();
        }
        /** A party that wiped against him come back to him waiting (the Sylar checkpoint): no Dragon, no reveal. */
        boolean returning;
        /** He is taking the charge out of what they wear, the end of his reveal (FreeEnergy); null before, and with nothing to take. */
        FreeEnergy free;
        /** The fall's beats (EndGeometry.FALL_TICKS): it lands and lies still, the chord breaks off, and it laughs. */
        void fallTick(){
            if(dragon==null||dragon.isRemoved()){unmasked(scene!=null?scene.lay:lay.equals(Vec3.ZERO)?EndGeometry.center(data.floor):lay);return;}
            if(scene!=null){film(stageAge);if(stage!=FALL)return;}else if(seal!=null)seal.fallTick();
            Reveal.laughs(dragon,audience(),stageAge-EndGeometry.LAUGH_AT);
            if(stageAge>=EndGeometry.FALL_TICKS)startChange();
        }
        /** The change begins (EndGeometry, "The change"): Shapeshifting's shell, scaled up, closes over the coiled Dragon. */
        void startChange(){
            stage=CHANGE;stageAge=0;data.stage=CHANGE;data.changed();returning=false;
            lay=dragon.position();layYaw=dragon.getYRot();
            change(dragon,SealGeometry.chest(dragon),0);updateBar();broadcast();
        }
        /** The change's drawing: {@code flags} 1 for his return (no shell), 2 for no Dragon to change (the shell from his size). */
        private void change(Entity bound,Vec3 chest,int flags){
            SetPiecePayload.sendSeeded(level,Piece.END_CHANGE,lay,chest,1,bound,0,flags|(Math.floorMod(Math.round(layYaw),360)<<2));
        }
        /** No body to change (it was ended outright): he stands where it lay, the shell already round him and shedding. */
        void unmasked(Vec3 at){
            if(stage>=CHANGE&&sylar!=null&&!sylar.isRemoved()||stage>=SYLAR)return;
            cancelCast();clearHazards();if(seal!=null)seal.cleanup();
            if(dragon!=null&&!dragon.isRemoved())dragon.discard();
            stage=CHANGE;data.stage=CHANGE;data.checkpoint=SYLAR;data.changed();returning=false;
            lay=new Vec3(at.x,EndGeometry.waveHeight(level,at.x,at.z,data.floor),at.z);layYaw=0;
            if(scene==null)stage(RevealGeometry.SWAP-1,lay);
            if(scene!=null){lay=scene.lay;layYaw=EndGeometry.yaw(scene.to);}
            stageAge=EndGeometry.SYLAR_AT-1;change(null,lay.add(0,1.3,0),2);updateBar();broadcast();
        }
        /** The party that wiped against him comes back (the Sylar checkpoint): he is waiting for them, the Seal's rings closing on him. */
        void waiting(){
            stage=CHANGE;stageAge=0;returning=true;closing=null;data.stage=CHANGE;data.checkpoint=SYLAR;data.changed();
            Vec3 at=EndGeometry.center(data.floor);lay=new Vec3(at.x,EndGeometry.waveHeight(level,at.x,at.z,data.floor),at.z+6);layYaw=180;
            standUp();change(sylar,lay.add(0,1.3,0),1);updateBar();broadcast();
        }
        /** He is dying for the second time ({@link #dieAgain}): the win is already on everyone's rematch count. */
        boolean counted;
        /**
         * The world was closed while he died, so what is left of his death plays, with no second fight. Before the blade
         * burst, the last cut starts over; after it (time is cracked, the sword a hilt, its shards given), he gets up and
         * opens the hole; and with the hole already open there is only the win to pay, for it goes on by itself.
         */
        void dieAgain(){
            Vec3 at=EndGeometry.center(data.floor);lay=new Vec3(at.x,EndGeometry.waveHeight(level,at.x,at.z,data.floor),at.z+6);layYaw=180;
            phase=3;counted=true;
            if(com.jayptucker.heroesevolved.endgame.hole.BlackHole.open(level.getServer())){complete();closeIn=1;return;}
            standUp();if(sylar==null){waiting();return;}
            sylar.setHealth(1);sylar.inheritancePose(phase,SylarEntity.Pose.NONE,false,false);
            if(!com.jayptucker.heroesevolved.time.TimeCrack.cracked(level.getServer())){startVictory();return;}
            stage=VICTORY;stageAge=-1;data.stage=VICTORY;data.changed();updateBar();broadcast();
        }
        /** He stands where the Dragon lay, facing the nearest of them. */
        void standUp(){
            if(sylar!=null&&!sylar.isRemoved())return;
            sylar=ModEntities.SYLAR.get().create(level);if(sylar==null)return;
            ServerPlayer near=audience().stream().min(Comparator.comparingDouble(p->p.distanceToSqr(lay))).orElse(null);
            float yaw=near==null?layYaw:(float)Math.toDegrees(Math.atan2(-(near.getX()-lay.x),near.getZ()-lay.z));
            sylar.moveTo(lay.x,lay.y,lay.z,yaw,0);sylar.setYHeadRot(yaw);sylar.yBodyRot=yaw;sylar.beginInheritance();
            level.addFreshEntity(sylar);sylar.inheritancePose(1,SylarEntity.Pose.NONE,false,false);
        }
        /** The change's beats: the swap, the reveal, his arrival line, then the Inheritance. */
        /** The console cut his words short: what he hasn't said yet leaves the box with what he is saying. */
        void hush(){
            if(sylar==null)return;
            if(cut!=null&&cut.reckoning!=null)cut.reckoning.hush();
            for(ServerPlayer p:audience()){var talk=com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p);if(talk!=null&&talk.passing()&&talk.speaker==sylar)com.jayptucker.heroesevolved.story.dialogue.Dialogue.end(talk);}
        }
        void changeTick(){
            if(returning){
                if(sylar==null||sylar.isRemoved())standUp();
                if(stageAge==EndGeometry.RETURN_LINE)for(ServerPlayer p:party.values())SylarStalk.arrival(p,sylar);
                if(free==null)face();if(stageAge>=EndGeometry.RETURN_TICKS)lastBeat(stageAge==EndGeometry.RETURN_TICKS);return;
            }
            if(stageAge==EndGeometry.SYLAR_AT){
                if(dragon!=null&&!dragon.isRemoved())dragon.discard();
                standUp();for(ServerPlayer p:live())if(p.level()==level)award(p,"false_victory");
            }
            if(stageAge>=EndGeometry.SYLAR_AT&&(sylar==null||sylar.isRemoved()))standUp();
            if(scene!=null){film(EndGeometry.FALL_TICKS+stageAge);if(stage!=CHANGE)return;}
            Reveal.says(sylar,audience(),party.values(),stageAge);
            if(stageAge>EndGeometry.SYLAR_AT&&free==null&&scene==null)face();
            if(stageAge>=EndGeometry.CHANGE_TICKS)lastBeat(stageAge==EndGeometry.CHANGE_TICKS);
        }
        /** Where his fight would begin: first he has whatever charge they walked in wearing ({@code listens}: the tick he hears it, or doesn't), and his last words. */
        private void lastBeat(boolean listens){
            if(listens)free=FreeEnergy.listen(this);
            if(closing==null){
                if(free!=null&&!free.tick())return;
                closing=lastWords();
            }
            if(free!=null)free.keeps();
            // (Not a word of it into a fight that is already on, nor into Peter's and Claire's blows: the user, December 28, 2026.)
            if(closing.tick(sylar,audience()))beginSylar();
        }
        /** The console: on to that beat. Whether anyone here is wearing a charge for it. */
        boolean toFreeEnergy(){
            if(stage!=CHANGE||free!=null||closing!=null)return false;
            if(sylar==null||sylar.isRemoved())standUp();
            if(sylar==null||FreeEnergy.charged(this).isEmpty())return false;
            if(dragon!=null&&!dragon.isRemoved())dragon.discard();
            hush();stageAge=(returning?EndGeometry.RETURN_TICKS:EndGeometry.CHANGE_TICKS)-1;broadcast();return true;
        }
        /** Through the change he stays where he stood, turned to whoever is nearest. */
        private void face(){
            if(sylar==null)return;sylar.setDeltaMovement(Vec3.ZERO);
            ServerPlayer near=fighters().stream().min(Comparator.comparingDouble(p->p.distanceToSqr(sylar))).orElse(null);
            if(near!=null)sylar.getLookControl().setLookAt(near,30,30);
        }
        void roomDamage(float fraction,ServerPlayer p){
            LivingEntity boss=boss();if(boss==null||!boss.isAlive())return;
            ServerPlayer credit=p!=null?p:fighters().stream().findFirst().orElse(null);
            bypass=true;boss.invulnerableTime=0;try{hit(boss,credit==null?boss.damageSources().magic():boss.damageSources().indirectMagic(boss,credit),damage.effective()*fraction,stage==DRAGON);}finally{bypass=false;}
        }
        boolean hit(LivingEntity boss,DamageSource source,float incoming,boolean isDragon){return hit(boss,source,incoming,isDragon,null);}
        boolean hit(LivingEntity boss,DamageSource source,float incoming,boolean isDragon,net.minecraft.world.entity.boss.EnderDragonPart part){
            if(stage!=(isDragon?DRAGON:SYLAR)||boss==null||!Float.isFinite(incoming)||incoming<=0)return false;
            if(source.getEntity() instanceof ServerPlayer p){if(!eligible(p)||!inArena(p)||sheltered(p)||p.level()!=level)return false;join(p);}
            if(source.is(DamageTypeTags.IS_FALL)||source.is(DamageTypes.IN_WALL)||source.is(DamageTypes.DROWN)||source.is(DamageTypes.CRAMMING))return false;
            boolean heavy=charged(source,incoming);
            if(isDragon){
                if(com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source)){boolean landed=reallyHurt(dragon,source,incoming);if(dragon.getHealth()<=1)dragonDown(source);return landed;}
                return seal.hurt(source,incoming,part,heavy);
            }
            if(duel==null||duel.changing>=0)return false;
            float bonus=bypass?1:duel.open(source);
            float amount=damage.amount(boss,source,incoming,now(),bonus,bypass,Crowd.hitCap(EndGeometry.HIT_CAP,fighters().size()),Crowd.secondCap(EndGeometry.SECOND_CAP,fighters().size()));
            if(com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source))amount=incoming;
            if(amount<=0){jolt(boss,source,heavy);return false;}
            // At the last of his strength he doesn't fall: his end begins (LastCut).
            float last=boss.getMaxHealth()*EndGeometry.LAST_STRENGTH;boolean lethal=boss.getHealth()-amount<=last;float actual=Math.min(amount,Math.max(0,boss.getHealth()-Math.max(1,last)));
            boolean landed=actual<=0||((SylarEntity)boss).inheritanceDamage(source,actual);
            if(!landed){jolt(boss,source,heavy);return false;}
            if(!bypass)damage.paid(now(),amount);lastHurt=now();
            if(source.getEntity() instanceof Player p)killer=p.getUUID();
            if(lethal){killingBlow=source;startVictory();return true;}
            phaseChange();
            if(!bypass&&stage==SYLAR&&duel!=null&&duel.changing<0)duel.struckBy(source,amount,heavy);
            return true;
        }
        /** A charged blow that took nothing off him, landing on top of a friend's: it still counts towards breaking off what he is doing. */
        private void jolt(LivingEntity boss,DamageSource source,boolean heavy){
            if(!bypass&&heavy&&duel!=null&&source.getEntity() instanceof ServerPlayer p&&p.distanceTo(boss)<EndGeometry.FALLOFF_NONE)duel.jolt(p);
        }
        void phaseChange(){
            if(boss()==null)return;float fraction=boss().getHealth()/boss().getMaxHealth();int next=fraction>2/3F?1:fraction>1/3F?2:3;
            if(next<=phase)return;
            // Each part of the Dragon comes out of him in turn, however fast he falls (Inheritance.nextPhase).
            if(stage==SYLAR){if(duel==null||duel.changing>=0)return;phase++;EndScenery.phase(level,data,phase);updateBar();duel.nextPhase();return;}
            phase=next;transition=SealGeometry.TRANSITION_TICKS;cancelCast();rest=Math.max(rest,80);EndScenery.phase(level,data,phase);
            SetPiecePayload.send(level,Piece.END_BATTLE_PHASE,EndGeometry.center(data.floor),boss().position(),phase,boss());
            CameraShakePayload.sendAround(level,boss().position(),180,.32F,28);updateBar();if(seal!=null)seal.phaseChange();
            for(ServerPlayer p:party.values())SylarVoice.narrate(p,"endgame.heroesevolved.phase.dragon."+phase);
        }
        void cancelCast(){
            windup=0;if(seal!=null&&stage==DRAGON)seal.interrupt();
        }
        Vec3 flyTarget(){return seal==null?null:seal.flyTarget();}
        void beginSylar(){
            stage=SYLAR;stageAge=0;phase=1;data.stage=SYLAR;data.checkpoint=SYLAR;data.changed();
            if(sylar==null||sylar.isRemoved()){sylar=ModEntities.SYLAR.get().create(level);sylar.moveTo(EndGeometry.center(data.floor).add(0,2,0));sylar.beginInheritance();level.addFreshEntity(sylar);}
            damage.clear();damage.scaleTo(sylar,sylarHealth());sylar.setHealth(sylar.getMaxHealth());
            // What the stalking left him: hurt by every time he was caught watching (and by a lost duel), and sure he knows the
            // power he studied last, which its first blow shows him he doesn't (SylarStalk, "The End remembers").
            float head=SylarStalk.headStart(level.getServer(),fighters());if(head>0)sylar.setHealth(sylar.getMaxHealth()*(1-head));
            duel=new Inheritance(this,sylar);
            // What he took out of their suits is in him now (skipped by the console before it burst out of him, it isn't).
            if(free!=null){duel.supercharge(free.worth());free=null;}
            // (He has said so already, and the rest of what he had to say: Reveal.Words.)
            var page=closing!=null?closing.page:SylarStalk.studiedPage(level.getServer(),fighters());
            if(page!=null)duel.studied=page;
            closing=null;if(scene!=null){scene.stop();scene=null;}
            updateBar();broadcast();
        }
        /** His line about Peter at the end of his reveal, once the way back has brought him home (he remembers what you did with him on the night he fell); null in a world where it hasn't. */
        public static String peterLine(net.minecraft.server.MinecraftServer server){
            return com.jayptucker.heroesevolved.story.companion.PeterData.taken(server)?"endgame.heroesevolved.inheritance.peter_taken":null;
        }
        /**
         * His last hit has landed: the last cut first (LastCut, the victory's clock from minus {@link #before}), as a film
         * for everyone here; then Peter and Claire, if they came, telling him what he did (Reckoning); then his last words
         * (below zero), on one knee with light leaking through him, his hazards gone and nothing able to hurt him; then the
         * hole.
         */
        void startVictory(){startVictory(false);}
        /** {@code spent}: nobody beat him. They are all out of lives, and get up off their knees for one last try at him (UndoneGeometry). */
        void startVictory(boolean spent){
            if(stage==VICTORY||stage==COMPLETE)return;
            // Peter and Claire, still on their way or mending, are here for it.
            com.jayptucker.heroesevolved.story.companion.EndArrival.lastMoment(this);
            settle();if(!counted)for(ServerPlayer p:live())com.jayptucker.heroesevolved.combat.BossRematch.won(p,com.jayptucker.heroesevolved.combat.BossRematch.Boss.END);cancelCast();clearHazards();if(duel!=null){duel.end();duel=null;}stage=VICTORY;stageAge=-(LastCutGeometry.CUT_TICKS+EndGeometry.WORDS_TICKS);data.stage=VICTORY;data.changed();
            // Won: nobody is out of anything any more.
            for(ServerPlayer p:live())if(com.jayptucker.heroesevolved.combat.BossLives.lost(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.FINALE)>0)
                com.jayptucker.heroesevolved.combat.BossLives.set(p,com.jayptucker.heroesevolved.combat.BossLives.Fight.FINALE,0);
            Spent.release();
            sylar.setDeltaMovement(Vec3.ZERO);
            List<ServerPlayer> here=audience();
            // Whoever can stop time dropped out of the fight: somebody plays their part.
            if(data.look!=null&&Understudy.needed(here))here.add(Understudy.enter(level,data.look,sylar.position(),sylar.getYRot()));
            cut=LastCut.begin(level,sylar,here,killingBlow==null?null:killingBlow.getEntity(),data.floor,spent);
            stageAge=-before()-cut.lead();
            // Its film is off: what the cut does is done at once, and he opens the hole.
            if(!com.jayptucker.heroesevolved.cutscene.Cutscenes.on(com.jayptucker.heroesevolved.cutscene.Cutscene.DEATH)){cut.finish();stageAge=EndGeometry.HOLE_OPEN-1;}
            updateBar();broadcast();
        }
        // ------------------------------------------------------------------
        // His death (2.0 part one; docs/the-living-seal.md, "His death"): the dying strike, the sword, the hole.
        // ------------------------------------------------------------------

        /** How long Peter and Claire face him between the last cut and his last words (0 with neither here). */
        int talk(){return cut==null?0:cut.talk();}
        /** From his last hit until his last words are over: the victory's clock starts at minus this. */
        int before(){return cut==null?LastCutGeometry.CUT_TICKS+EndGeometry.WORDS_TICKS:cut.before();}
        /** Where he was when the hole opened, and so where it pulls him from. */
        Vec3 pulledFrom;
        /**
         * With nobody here carrying a sword to run him through, he cracks on his own as the last cut's burst would come
         * (LastCut.burst): a strike of his energy from his chest at whoever carries Hiro's sword here (straight up, toward
         * wherever it is, with nobody here carrying it).
         */
        void strike(){
            if(sylar==null)return;
            Vec3 chest=sylar.position().add(0,1.3,0);List<ServerPlayer> holders=new ArrayList<>();
            for(ServerPlayer p:audience())if(com.jayptucker.heroesevolved.time.TimeCrack.carries(p))holders.add(p);
            if(holders.isEmpty())SetPiecePayload.send(level,Piece.END_DYING_STRIKE,chest,chest.add(0,60,0),1,null);
            for(ServerPlayer p:holders)SetPiecePayload.send(level,Piece.END_DYING_STRIKE,chest,p.getEyePosition(),1,p);
            ServerPlayer aim=holders.isEmpty()?null:holders.getFirst();
            if(aim!=null)sylar.getLookControl().setLookAt(aim,60,60);
            sylar.inheritancePose(phase,SylarEntity.Pose.ONE_HAND,false,false);sylar.setDeltaMovement(Vec3.ZERO);
            level.playSound(null,chest.x,chest.y,chest.z,SoundEvents.EVOKER_CAST_SPELL,SoundSource.HOSTILE,3,.5F);
            level.playSound(null,chest.x,chest.y,chest.z,SoundEvents.LIGHTNING_BOLT_THUNDER,SoundSource.HOSTILE,2,1.4F);
            broadcast();
        }
        /** Time cracks, and Hiro's sword is left a hilt wherever it is (time/TimeCrack): the console's skip with no cut. */
        void crack(){com.jayptucker.heroesevolved.time.TimeCrack.crack(level.getServer(),audience());}
        /** He opens the hole over where he stood, and it draws everyone in the End (endgame/hole/BlackHole). */
        void openHole(){
            if(sylar==null)return;
            // (Over where he stood, not over where he has risen to: the film and Peter and Claire's scene have it there.)
            Vec3 at=cut==null?com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.spot(sylar.position(),data.floor):cut.core;
            Set<ServerPlayer> everyone=new LinkedHashSet<>(level.players());
            for(UUID id:party.keySet()){ServerPlayer p=live(id);if(p!=null&&p.level()==level)everyone.add(p);}
            com.jayptucker.heroesevolved.endgame.hole.BlackHole.open(level,at,everyone);
            // As it takes him it begins to eat the End, everyone it drew held round it to watch (endgame/hole/HoleEater).
            // It begins to eat as it sweeps the first of them off their feet (endgame/hole/Inrush).
            // (Peter and Claire, if they came, go in before that.)
            com.jayptucker.heroesevolved.endgame.hole.HoleEater.begin(level,level.getServer().overworld().getGameTime()+com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.SWEEP_FROM+Reckoning.pairing());
            if(cut!=null)cut.open();
            pulledFrom=sylar.position();
            sylar.inheritancePose(phase,SylarEntity.Pose.RUPTURE,false,false);sylar.setDeltaMovement(Vec3.ZERO);broadcast();
        }
        /** It is where he was: he is in its heart by {@link EndGeometry#SWALLOWED}. */
        void pullSylar(){
            var hole=com.jayptucker.heroesevolved.endgame.hole.BlackHole.at(level.getServer());
            if(sylar==null||sylar.isRemoved()||hole==null||pulledFrom==null)return;
            sylar.setPos(GripGeometry.pulled(pulledFrom,hole,stageAge));sylar.setDeltaMovement(Vec3.ZERO);
        }
        /** He is gone into it: his death (the kill's credit), a flash on its heart, and no body left. */
        void swallowSylar(){
            if(sylar==null||sylar.isRemoved())return;
            sylar.setHealth(0);sylar.inheritanceDeath(killingBlow==null?sylar.damageSources().generic():killingBlow);
            com.jayptucker.heroesevolved.endgame.hole.BlackHole.swallow(level,sylar);
            CameraShakePayload.sendAround(level,sylar.position(),220,.6F,40);
            sylar.discard();
        }
        void tick(){
            boolean runs=bossTime();if(runs){clock++;stageAge++;}else held++;
            suits.tick();
            if(stage==GREETING){greetTick();return;}
            if(stage==COMPLETE){if(closeIn>0&&--closeIn==0){cleanup();current=null;}return;}
            for(ServerPlayer p:party.values())if(p.isAlive()&&p.level()==level){
                if(p.getY()<data.floor-24)rescue(p);
                if(sheltered(p)&&p.isShiftKeyDown()&&p.position().distanceToSqr(data.refuge.add(0,0,-3))<9)returnHome(p);
                if(p.getY()>data.floor+EndGeometry.FLIGHT_HEIGHT+4&&inArena(p)){place(p,level,new Vec3(p.getX(),data.floor+EndGeometry.FLIGHT_HEIGHT-2,p.getZ()),p.getYRot(),p.getXRot());}
            }
            // How they look, for if they are gone by the end of it (Understudy).
            if(now()%20==0&&stage<VICTORY)for(ServerPlayer p:party.values())if(p.isAlive()&&!p.isSpectator()&&!p.hasDisconnected()&&p.level()==level&&com.jayptucker.heroesevolved.time.SpaceTimeService.awakened(p)){data.look=Understudy.Look.of(p);data.changed();break;}
            if(now()%5==0){broadcast();for(ServerPlayer p:party.values())if(p.level()==level)bar.setProgress(boss()==null?0:Math.clamp(boss().getHealth()/boss().getMaxHealth(),0,1));}
            if(now()%10==0){
                if(boss()!=null&&stage!=CHANGE)SetPiecePayload.send(level,Piece.END_BATTLE_FIELD,EndGeometry.center(data.floor),boss().position(),phase,boss());
                SetPiecePayload.send(level,Piece.END_BATTLE_REFUGE,data.refuge.add(0,1.6,-3),data.refuge.add(0,1.6,-2),1,null);
            }
            // Out of lives, they are down on one knee; with everyone down, the fight turns.
            Spent.tick(this);
            int grace=stage==DRAGON||stage==SYLAR?Spent.grace(this):-1;
            if(grace<0)beaten=0;else{empty=0;if(++beaten>=grace){beaten=0;allDown();return;}}
            // Nobody fighting counts toward abandoning it, but not while someone's death can still be undone (time/FixedInTime).
            for(ServerPlayer p:fighters())FallenFighter.back(p.getUUID());
            if(!fighters().isEmpty()||stage==VICTORY)empty=0;else if(!returning())empty++;
            if(empty>=400){abandon();return;}
            if(stage==FALL){fallTick();return;}
            if(stage==CHANGE){changeTick();return;}
            if(stage==VICTORY){
                var reckoning=cut==null||sylar==null?null:cut.reckoning;
                // After the cut's own ticks: the wounded one stays on the ground until the hole pulls at them.
                if(cut!=null&&stageAge>=-EndGeometry.WORDS_TICKS-talk()&&stageAge<EndGeometry.HOLE_OPEN+com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.INRUSH_FROM-2)cut.keep();
                if(stageAge<-EndGeometry.WORDS_TICKS-talk()){
                    if(cut!=null&&sylar!=null)cut.tick(stageAge+before());
                    return;
                }
                if(stageAge<-EndGeometry.WORDS_TICKS){
                    if(sylar!=null)sylar.setDeltaMovement(Vec3.ZERO);
                    if(reckoning!=null)reckoning.talk(stageAge+talk()+EndGeometry.WORDS_TICKS);
                    return;
                }
                if(reckoning!=null&&stageAge<0)reckoning.words(stageAge+EndGeometry.WORDS_TICKS);
                if(stageAge<0){
                    int line=EndGeometry.word(stageAge+EndGeometry.WORDS_TICKS);
                    if(line>=0){words=line+1;for(ServerPlayer p:party.values())SylarVoice.tell(p,sylar,"endgame.heroesevolved.last_words."+line);}
                    if(sylar!=null)sylar.setDeltaMovement(Vec3.ZERO);
                    return;
                }
                if(stageAge==0&&cut==null)crack();
                // What gets away from him, the wave that breaks Peter's hold on him, and his way up to be the hole (GripGeometry; LastCut has his lines).
                if(cut!=null&&sylar!=null&&stageAge<EndGeometry.HOLE_OPEN)cut.after(stageAge);
                if(stageAge==EndGeometry.HOLE_OPEN)openHole();
                if(stageAge>EndGeometry.HOLE_OPEN&&stageAge<EndGeometry.SWALLOWED)pullSylar();
                if(stageAge==EndGeometry.SWALLOWED)swallowSylar();
                if(stageAge>=EndGeometry.PAID)complete();return;
            }
            LivingEntity boss=boss();
            if(boss!=null&&boss.isRemoved()&&boss.getRemovalReason()!=null&&!boss.getRemovalReason().shouldDestroy()){abandon();return;}
            if(boss==null||!boss.isAlive()){if(stage==SYLAR)startVictory();return;}
            // Its time is stopped (or this tick isn't one of its own): it does nothing at all, and only what lies on the ground goes on, where time runs there.
            if(!runs){EndMoves.lift(this);if(stage==DRAGON)seal.ground();else if(duel!=null)duel.ground(false);return;}
            if(!inArena(boss)||boss.getY()<data.floor-(stage==DRAGON&&seal.under?SealGeometry.UNDER_DEPTH+6:8)||boss.getY()>data.floor+EndGeometry.FLIGHT_HEIGHT){
                boss.setPos(EndGeometry.center(data.floor).add(0,stage==DRAGON?24:1,stage==DRAGON?0:8));boss.setDeltaMovement(Vec3.ZERO);cancelCast();rest=Math.max(rest,60);
                if(duel!=null)duel.lost();
                if(stage==DRAGON){seal.cancelAll();seal.interrupt();grounded=0;}
            }
            phaseChange();if(stage==DRAGON&&clock<=100&&clock%10==0)discoverCrystals();EndMoves.lift(this);
            // Left alone it recovers; the Dragon only while something still feeds it (SealFight.mends).
            if(clock%20==0&&now()-lastHurt>=200&&fighters().isEmpty()&&(stage!=DRAGON||seal.mends())&&!returning())boss.heal(boss.getMaxHealth()*.05F);
            if(stage==DRAGON){seal.tick();return;}
            if(duel!=null)duel.tick();
        }
        public void broadcast(){var packet=new EndBattlePayload(view());for(ServerPlayer p:level.players())if(p.position().lengthSqr()<400*400)PacketDistributor.sendToPlayer(p,packet);for(ServerPlayer p:party.values())if(!level.players().contains(p)&&p.level()==level)PacketDistributor.sendToPlayer(p,packet);}
        public EndView view(){return new EndView(stage,phase,clock,stageAge,boss()==null?-1:boss().getId(),dragon==null||dragon.isRemoved()?-1:dragon.getId(),active,
                crystals.size()-(int)crystals.stream().filter(c->!c.isRemoved()).count(),grounded,charge[Math.clamp(active,0,3)],data.floor,data.refuge,seal==null||stage!=DRAGON&&stage!=GREETING?SpireView.EMPTY:seal.spires.view(),
                List.copyOf(data.anchors),seal==null||stage==SYLAR?SealView.EMPTY:castOff!=null?castOff.view(seal.view()):greeting!=null?greeting.view(seal.view()):seal.view(),duel==null?InheritanceView.EMPTY:duel.view());}
        void updateBar(){
            // The bar goes as the Dragon falls, as if it were over, and comes back with the Inheritance.
            bar.setVisible(stage!=FALL&&stage!=CHANGE&&stage!=GREETING);
            bar.setName(Component.translatable("endgame.heroesevolved."+(stage<=FALL?"dragon.":stage==VICTORY?"release":stage==COMPLETE?"complete":"sylar.")+(stage>=VICTORY?"":phase)));bar.setColor(stage==VICTORY?BossEvent.BossBarColor.WHITE:phase==1?BossEvent.BossBarColor.PURPLE:phase==2?BossEvent.BossBarColor.BLUE:BossEvent.BossBarColor.RED);}
        /** Someone who died here may still come back: by a rewind (time/FixedInTime), or with a life left (FallenFighter). */
        boolean returning(){return com.jayptucker.heroesevolved.time.FixedInTime.anyReturning(party.keySet())||FallenFighter.returning(level.getServer(),party.keySet());}
        void abandon(){
            boolean checkpoint=data.checkpoint==SYLAR;
            cleanup();data.stage=checkpoint?SYLAR:0;data.changed();current=null;
        }
        /** A prize straight into its winner's pack (the hole is taking them), or kept for them if it is full or they are away. */
        void prize(ItemStack stack,UUID id){ServerPlayer p=live(id);if(p==null||!p.isAlive()||!p.getInventory().add(stack))data.stash(id,stack,level.registryAccess());}
        /**
         * The egg the native fight leaves on the exit portal would go into the hole with the island: it goes into the pack
         * of whoever struck the last blow instead (or the first who fought).
         */
        void takeEgg(){
            for(int y=level.getMinBuildHeight();y<level.getMaxBuildHeight();y++){
                BlockPos at=new BlockPos(0,y,0);if(!level.hasChunkAt(at))return;
                if(!level.getBlockState(at).is(net.minecraft.world.level.block.Blocks.DRAGON_EGG))continue;
                level.setBlock(at,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
                UUID to=killingBlow!=null&&killingBlow.getEntity() instanceof ServerPlayer p?p.getUUID():data.participants.isEmpty()?null:data.participants.iterator().next();
                if(to!=null)prize(new ItemStack(net.minecraft.world.item.Items.DRAGON_EGG),to);return;
            }
        }
        void complete(){
            if(data.completed)return;settle();stage=COMPLETE;data.stage=COMPLETE;data.completed=true;data.checkpoint=0;data.changed();
            if(sylar!=null&&!sylar.isRemoved()){sylar.setHealth(0);sylar.inheritanceDeath(killingBlow==null?sylar.damageSources().generic():killingBlow);}
            var fight=level.getDragonFight();if(fight!=null&&data.dragon!=null){EnderDragon nativeBody=dragon;if(nativeBody==null){nativeBody=EntityType.ENDER_DRAGON.create(level);nativeBody.setUUID(data.dragon);}releasing=true;try{fight.setDragonKilled(nativeBody);}finally{releasing=false;}}
            takeEgg();
            // The experience goes straight to those here, shared (the hole is taking them); with nobody here, it waits on the island.
            if(!data.paid){data.paid=true;List<ServerPlayer> here=live().stream().filter(p->p.isAlive()&&p.level()==level).toList();
                if(here.isEmpty())ExperienceOrb.award(level,EndGeometry.center(data.floor).add(0,2,0),data.pendingXP);
                else for(ServerPlayer p:here)p.giveExperiencePoints(data.pendingXP/here.size());
                data.pendingXP=0;data.changed();}
            for(UUID id:data.participants){prize(new ItemStack(ModItems.INHERITANCE_CORE.get()),id);if(data.win(id))prize(new ItemStack(ModItems.ANCHOR_OF_RETURN.get()),id);else if(level.random.nextFloat()<.1F)prize(new ItemStack(ModItems.MUSIC_DISC_INHERITANCE.get()),id);ServerPlayer p=party.containsKey(id)?live(id):null;if(p!=null){award(p,"inheritance");SylarVoice.narrate(p,"endgame.heroesevolved.won");}}
            closeIn=EndGeometry.END_TICKS;bar.setProgress(0);updateBar();broadcast();
            // No flare here: his explosion inside the hole starts the new world's (2.0); the film plays for whoever it takes.
        }
        /**
         * The fight is over (won, lost or called off): a rewind can't reach back across it here (time/FixedInTime), so the
         * prizes, the rematch tier, the checkpoint and the scenery put back stay as they are.
         */
        void settle(){com.jayptucker.heroesevolved.time.FixedInTime.settle(level,EndGeometry.center(data.floor),EndGeometry.ARENA_RADIUS+16,com.jayptucker.heroesevolved.combat.BossLives.Fight.FINALE.title(),party.keySet());}
        /** This party member as the player they are now: dying makes a new player object, and one who didn't come back is still held as the old one. */
        ServerPlayer live(UUID id){ServerPlayer now=level.getServer().getPlayerList().getPlayer(id);return now!=null?now:party.get(id);}
        List<ServerPlayer> live(){List<ServerPlayer> out=new ArrayList<>();for(UUID id:party.keySet())out.add(live(id));return out;}
        void cleanup(){
            if(greeting!=null){greeting.hush();greeting=null;}
            if(scene!=null){if(stage==FALL||stage==CHANGE)com.jayptucker.heroesevolved.story.dialogue.Speech.cut(audience());scene.stop();scene=null;}
            Spent.release();if(castOff!=null){castOff.stop();castOff=null;}
            settle();EndChannel.cancelAll();cancelCast();clearHazards();suits.clear();if(duel!=null){duel.end();duel=null;}if(seal!=null)seal.cleanup();
            // Called off before the hole had them: nobody is left in his death's film, unhurt and with no powers, and Peter
            // and Claire are back at home. (Won, the hole still has them all to take.)
            if(stage!=COMPLETE){LastCut.forget();Reckoning.abort();}
            if(sylar!=null)sylar.discard();
            for(var entry:prizes.entrySet())if(!entry.getKey().isRemoved()&&!entry.getKey().getItem().isEmpty()){data.stash(entry.getValue(),entry.getKey().getItem(),level.registryAccess());entry.getKey().discard();}prizes.clear();
            for(ServerPlayer p:party.values())if(p.isAlive())deliver(p);
            // A fallen or changing Dragon never gets up again: the checkpoint brings Sylar back instead.
            if(dragon!=null&&!dragon.isRemoved()&&(stage==FALL||stage==CHANGE))dragon.discard();
            if(dragon!=null&&dragon.isAlive()&&stage==DRAGON){
                dragon.setHealth(dragon.getMaxHealth());dragon.getPhaseManager().setPhase(EnderDragonPhase.HOLDING_PATTERN);
                for(Vec3 pos:data.crystals)if(crystals.stream().noneMatch(c->!c.isRemoved()&&c.position().distanceToSqr(pos)<4)){var c=EntityType.END_CRYSTAL.create(level);c.setPos(pos);level.addFreshEntity(c);}
            }
            bar.removeAllPlayers();EndScenery.restore(level,data);EndScenery.release(level);data.changed();
            for(ServerPlayer p:level.players())PacketDistributor.sendToPlayer(p,new EndBattlePayload(EndView.EMPTY));
        }
        void clearHazards(){for(EndBolt bolt:List.copyOf(bolts))bolt.discard();bolts.clear();suppressed.clear();if(seal!=null)seal.clear();}
    }
    private static void award(ServerPlayer p,String id){var a=p.getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath("heroesevolved",id));if(a!=null)p.getAdvancements().award(a,"observed");}
}
