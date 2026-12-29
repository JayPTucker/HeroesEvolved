package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.network.*;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import com.mojang.brigadier.ParseResults;
import com.jayptucker.heroesevolved.HeroesEvolved;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.function.Consumer;

/** Real-body possession. Inventory and interactions execute through the victim's normal server handler. */
public final class PossessionService {
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final Map<UUID, Long> RESISTANT = new HashMap<>();
    private static boolean forwarding, mirroring;
    static final class Session {
        final ServerPlayer owner; final LivingEntity body; final int tier; final long started; Vec3 anchor;
        final boolean sight;
        int resistance, cue, nonce; long lastPress = -100, lastInput, lastAttack = -100; boolean active;
        float forward, strafe; boolean jump, sneak; String typed="";
        /** Held keys for a body's held trick (a creeper's swell). */
        boolean attackHeld, useHeld;
        /**
         * Puppet walks the body on the controller's client ({@link #move}). {@code lastMove} is when its last step came,
         * {@code snap} the number of the server's last correction (steps sent before it are ignored), {@code expected}
         * the body's velocity if nothing else touches it this tick (anything more is a push to send back), and
         * {@code steadied} where a player body was put (its own tick would let it sag between steps).
         */
        long lastMove = -100; int snap; Vec3 expected = Vec3.ZERO, steadied;
        /** Whether Puppet switched the body's gravity off (a bee or a parrot flies for you), to give it back. */
        /** Which way their own body goes on running while they're in here (null when it stands), and how long it hasn't got anywhere. */
        Vec3 going; int stuck;
        /** Two Hats: another empty head, doing what this one does. */
        Mob second;
        final Set<Integer> heldKeys = new HashSet<>(); final Set<String> heldActions = new HashSet<>();
        Session(ServerPlayer p, LivingEntity b, int t, boolean sight) {
            owner=p; body=b; tier=t; this.sight=sight; started=now(p); anchor=p.position();
            cue=p.getRandom().nextInt(4); nonce=p.getRandom().nextInt(Integer.MAX_VALUE-1000);
        }
    }
    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }
    public static boolean controlling(ServerPlayer p) { Session s=SESSIONS.get(p.getUUID()); return s!=null && s.active && !s.sight; }
    public static boolean occupied(ServerPlayer p) { return SESSIONS.containsKey(p.getUUID()) || victim(p)!=null; }
    private static Session victim(ServerPlayer p) { return SESSIONS.values().stream().filter(s->s.body==p && !s.sight).findFirst().orElse(null); }
    public static boolean locked(ServerPlayer p) { return !forwarding && (SESSIONS.containsKey(p.getUUID()) || victim(p)!=null && victim(p).active); }
    public static ServerPlayer actionActor(ServerPlayer p) {
        if (forwarding) return p;
        Session s=SESSIONS.get(p.getUUID());
        if (s!=null) return s.active && !s.sight && s.body instanceof ServerPlayer b ? b : null;
        return victim(p)!=null && victim(p).active ? null : p;
    }
    public static boolean start(ServerPlayer owner, LivingEntity body, int tier, boolean sight) {
        if (body==null || body==owner || !body.isAlive() || body.level()!=owner.level() || occupied(owner)
            || !PowerRules.canAct(owner) || owner.isPassenger() || body.isPassenger() || !owner.hasLineOfSight(body)
            || body.distanceToSqr(owner)>48*48 || body instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon || body instanceof net.minecraft.world.entity.boss.wither.WitherBoss) return false;
        if(!sight && SESSIONS.values().stream().anyMatch(s -> !s.sight && s.body==body))return false;
        if (body instanceof ServerPlayer p && (occupied(p) || p.isCreative() || p.isSpectator() || !PowerRules.canAct(p)
            || !sight && (!owner.canHarmPlayer(p) || !owner.server.isPvpAllowed() || RESISTANT.getOrDefault(p.getUUID(),0L)>now(owner)))) return false;
        // There has to be room in there: nobody home, or a player they've read deep.
        if (!sight && !Puppets.open(owner,body,true)) return false;
        owner.closeContainer();
        Session s=new Session(owner,body,tier,sight); SESSIONS.put(owner.getUUID(),s);
        if (sight) s.active=true;
        sync(s); return true;
    }
    /** Their own body goes on the way it was going: it's walked by their client, and stops where it can't. */
    static void keepsGoing(ServerPlayer p, Vec3 way) { Session s=SESSIONS.get(p.getUUID()); if(s!=null){s.going=way.multiply(1,0,1).normalize();sync(s);} }
    static boolean going(ServerPlayer p) { Session s=SESSIONS.get(p.getUUID()); return s!=null && s.going!=null; }
    /** The last mind each of them walked. */
    private static final Map<UUID, LivingEntity> LAST = new HashMap<>();
    /** Whether somebody is in there, doing the hitting for it. */
    static boolean held(LivingEntity body) { for (Session s : SESSIONS.values()) if (s.body==body && s.active && !s.sight) return true; return false; }
    static LivingEntity last(ServerPlayer p) { return LAST.get(p.getUUID()); }
    static Mob second(ServerPlayer p) { Session s=SESSIONS.get(p.getUUID()); return s==null?null:s.second; }

    public static void input(ServerPlayer p, MindInputPayload in) {
        if(in.operation()==3){SuggestionService.choose(p,in.cue());return;}
        if (in.operation()==1) {
            Session s=victim(p);
            if (s==null || in.nonce()!=s.nonce || now(p)-s.lastPress<5 || in.cue()<0 || in.cue()>3) return;
            s.lastPress=now(p);
            if(in.cue()==s.cue) s.resistance=Math.min(100,s.resistance+MentalContest.gain(com.jayptucker.heroesevolved.mimicry.MimicryService.workingLevel(s.owner,com.jayptucker.heroesevolved.ability.registry.ModAbilities.TELEPATHY_ID),PlayerProgressionService.getPowerLevel(p)));
            else s.resistance=Math.max(0,s.resistance-5);
            s.cue=(s.cue+1+p.getRandom().nextInt(3))%4; s.nonce++;
            if(s.resistance>=100) end(s.owner,"The strings snap. You are free."); else sync(s);
            return;
        }
        Session s=SESSIONS.get(p.getUUID()); if(s==null) return;
        if(in.operation()==2) {
            // Let go of it crouching, and there's something left behind.
            boolean leaves=s.active && !s.sight && s.sneak; LivingEntity body=s.body;
            end(p,"You return to your own mind.");
            if(leaves && body.isAlive()) Puppets.behind(p,body);
            return;
        }
        if((in.operation()==6 || in.operation()==7) && s.active && !s.sight && s.body instanceof Mob mob){
            if(!Float.isFinite(in.yaw()) || !Float.isFinite(in.pitch()))return;
            PuppetBodies.Trick trick=in.operation()==6?PuppetBodies.attack(mob):PuppetBodies.use(mob);
            if(trick==PuppetBodies.Trick.NONE || trick==PuppetBodies.Trick.SWELL || now(p)-s.lastAttack<trick.cooldown)return;
            mob.setYRot(in.yaw()%360);mob.setXRot(Math.clamp(in.pitch(),-90,90));mob.setYHeadRot(mob.getYRot());
            if(trick!=PuppetBodies.Trick.STRIKE){
                if(PuppetBodies.perform(p,mob,trick)){s.lastAttack=now(p);if(trick==PuppetBodies.Trick.BLINK)snap(s);}
                return;
            }
            s.lastAttack=now(p);
            if(s.second!=null){ Mob other=s.second; TelepathyMoves.after(p,BEHIND,()->{ if(other.isAlive()) Puppets.strike(p,other,1); }); }
            Vec3 from=mob.getEyePosition(), to=from.add(mob.getLookAngle().scale(3));
            var hit=net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(mob,from,to,mob.getBoundingBox().expandTowards(mob.getLookAngle().scale(3)).inflate(1),
                target->target instanceof LivingEntity && target!=mob && target!=p && target.isAlive() && mob.hasLineOfSight(target)
                && (!(target instanceof ServerPlayer other)||p.server.isPvpAllowed()&&p.canHarmPlayer(other)),9);
            if(hit!=null){
                mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                if(mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)!=null)mob.doHurtTarget(hit.getEntity());
                else hit.getEntity().hurt(mob.damageSources().mobAttack(mob),2.0f);
            }return;
        }
        if(in.operation()!=0 || !s.active || s.sight || !Float.isFinite(in.forward()) || !Float.isFinite(in.strafe()) || !Float.isFinite(in.yaw()) || !Float.isFinite(in.pitch())) return;
        s.forward=Math.clamp(in.forward(),-1,1); s.strafe=Math.clamp(in.strafe(),-1,1); s.lastInput=now(p);
        // cue's bits: 1 sprinting, 2 the attack key held, 4 the use key held.
        s.body.setSprinting((in.cue()&1)!=0 && !in.sneak());
        s.attackHeld=(in.cue()&2)!=0; s.useHeld=(in.cue()&4)!=0;
        s.jump=in.jump(); s.sneak=in.sneak(); s.body.setYRot(in.yaw()%360); s.body.setXRot(Math.clamp(in.pitch(),-90,90)); s.body.setYHeadRot(s.body.getYRot());
    }
    /** The longest a step may carry a body: well over a sprint-jump or a blow's knockback, under a free fall's top speed. */
    static final double MAX_STEP = 1.8, MAX_DROP = 4;
    /** How far the body may end up from where the client put it before the server corrects the client. */
    static final double SNAP_TOLERANCE = .3;
    /** A change in the body's velocity bigger than this that the client didn't make is a push the client must hear of. */
    static final double PUSH = .12;
    /** Ticks without a step from the client before the server walks the body itself from the keys. */
    static final int STEP_TIMEOUT = 4;

    /**
     * A step the controller's client took with the body. The server takes it through the body's own collisions (so it
     * can't walk through a wall), no longer than {@link #MAX_STEP}; if the body ends up elsewhere the client is told
     * ({@link #snap}). The body faces the way the controller looks.
     */
    public static void move(ServerPlayer p, PuppetMovePayload m) {
        Session s=SESSIONS.get(p.getUUID());
        if(s==null || !s.active || s.sight || m.snap()!=s.snap) return;
        if(!Double.isFinite(m.x()) || !Double.isFinite(m.y()) || !Double.isFinite(m.z()) || !Float.isFinite(m.vx()) || !Float.isFinite(m.vy())
            || !Float.isFinite(m.vz()) || !Float.isFinite(m.yaw()) || !Float.isFinite(m.pitch())) return;
        LivingEntity body=s.body;
        Vec3 target=new Vec3(m.x(),m.y(),m.z());
        Vec3 step=limit(target.subtract(body.position()));
        body.setYRot(m.yaw()%360); body.setXRot(Math.clamp(m.pitch(),-90,90)); body.setYHeadRot(body.getYRot());
        if(step.lengthSqr()>1e-8) body.move(MoverType.SELF,step);
        Vec3 velocity=limit(new Vec3(m.vx(),m.vy(),m.vz()));
        s.lastMove=now(p);
        if(body.position().distanceToSqr(target)>SNAP_TOLERANCE*SNAP_TOLERANCE){snap(s);return;}
        if(body instanceof ServerPlayer b){
            // A player's own tick runs their physics too: hold them still between steps and tell them where they are.
            b.setDeltaMovement(Vec3.ZERO); s.expected=Vec3.ZERO; s.steadied=b.position();
            pose(s);
        }else{
            body.setDeltaMovement(velocity);
            // A held mob's tick only slows it (no AI, so no walking of its own).
            s.expected=velocity.scale(.98);
        }
    }
    private static Vec3 limit(Vec3 v){
        Vec3 flat=new Vec3(v.x,0,v.z);
        if(flat.lengthSqr()>MAX_STEP*MAX_STEP) flat=flat.normalize().scale(MAX_STEP);
        return new Vec3(flat.x,Math.clamp(v.y,-MAX_DROP,MAX_STEP),flat.z);
    }
    /** Tells the controller's client where the body really is; its steps from before this are ignored. */
    static void snap(Session s){
        s.snap++;
        Vec3 v=s.body.getDeltaMovement();
        s.expected=v; s.steadied=s.body instanceof ServerPlayer?s.body.position():null;
        PacketDistributor.sendToPlayer(s.owner,new PuppetCorrectionPayload(PuppetCorrectionPayload.SNAP,s.snap,s.body.getX(),s.body.getY(),s.body.getZ(),
            (float)v.x,(float)v.y,(float)v.z,s.body.getYRot(),s.body.getXRot()));
        if(s.body instanceof ServerPlayer b) pose(s);
    }
    /** A possessed player is told where their own body is and which way it faces, every tick, so their view glides. */
    private static void pose(Session s){
        if(s.body instanceof ServerPlayer b) PacketDistributor.sendToPlayer(b,new PuppetCorrectionPayload(PuppetCorrectionPayload.POSE,s.snap,b.getX(),b.getY(),b.getZ(),0,0,0,b.getYRot(),b.getXRot()));
    }
    /** The stamina drain that pays for a held body (the balance table's {@code drain}, at Puppet's unlock level). */
    public static final String DRAIN = "telepathy_puppet";
    /** Shared sight through a linked friend's eyes lasts five seconds; Puppet lasts as long as it is paid for. */
    private static final int SIGHT_TICKS = 100;

    /**
     * Stamina a second to hold a body with Puppet: the table's drain (6) at the Level Puppet unlocks, falling evenly to
     * half of it (3) at Level 20, so a practised telepath holds a body twice as long on the same bar.
     */
    public static double drainPerSecond(int powerLevel) {
        double base = com.jayptucker.heroesevolved.ability.PowerBalance.drain(DRAIN, 6);
        int unlock = com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(4), top = com.jayptucker.heroesevolved.progression.PowerLevels.MAX;
        double practice = Math.clamp((powerLevel - unlock) / (double) (top - unlock), 0, 1);
        return base * (1 - .5 * practice);
    }
    /** Two Hats: how far off the other one can be, how far behind it walks, and how long after it does what the first one did. */
    static final double HAT = 10, HAT_BEHIND = 1.8;
    static final int BEHIND = 5;
    /** Another empty head comes along, and does everything a step behind. */
    private static void second(Session s, long age) {
        if(s.second!=null && (!s.second.isAlive() || s.second.isRemoved() || s.second.level()!=s.body.level() || s.second.distanceToSqr(s.body)>24*24 || !Minds.blank(s.second))) s.second=null;
        if(s.second==null) {
            if(age%10!=0 || !TelepathySkills.has(s.owner,TelepathySkills.TWO_HATS)) return;
            s.second=s.body.level().getEntitiesOfClass(Mob.class,s.body.getBoundingBox().inflate(HAT),m->m!=s.body && m.isAlive() && Minds.blank(m) && !Minds.strong(m)).stream()
                .min(Comparator.comparingDouble(m->m.distanceToSqr(s.body))).orElse(null);
            if(s.second==null) return;
        }
        Mob m=s.second;
        Minds.longer(s.owner,m,12);
        Vec3 behind=s.body.position().subtract(Vec3.directionFromRotation(0,s.body.getYRot()).scale(HAT_BEHIND+(m.getBbWidth()+s.body.getBbWidth())/2)), d=behind.subtract(m.position()).multiply(1,0,1);
        double step=Math.min(d.length(),.3);
        if(step>.05) { m.move(MoverType.SELF,d.normalize().scale(step)); if(m.horizontalCollision && m.onGround()) m.setDeltaMovement(m.getDeltaMovement().add(0,.42,0)); }
        m.setYRot(s.body.getYRot()); m.setYHeadRot(s.body.getYHeadRot()); m.setYBodyRot(s.body.getYRot());
        if(age%6==0) com.jayptucker.heroesevolved.network.SetPiecePayload.sendSeeded(s.owner.serverLevel(),com.jayptucker.heroesevolved.styles.Piece.TELEPATHY_STRINGS,m.position(),s.owner.position(),m.getBbHeight(),m,0,s.owner.getId());
    }
    /** Where their own body is while they're elsewhere: put back if it's moved, unless it's falling, or running on by itself. */
    private static void stay(Session s) {
        ServerPlayer p=s.owner;
        if(s.going!=null) {
            Vec3 on=p.position().subtract(s.anchor).multiply(1,0,1);
            s.stuck=on.length()<.04?s.stuck+1:0;
            if(on.length()<1.2 && s.stuck<30) { s.anchor=p.position(); return; }
            s.going=null; sync(s);
        }
        // Down to the ground, if that's where they were going.
        if(p.getY()<s.anchor.y) s.anchor=new Vec3(s.anchor.x,p.getY(),s.anchor.z);
        p.setDeltaMovement(0,Math.min(0,p.getDeltaMovement().y),0);
        if(p.position().distanceToSqr(s.anchor)>.01) p.connection.teleport(s.anchor.x,s.anchor.y,s.anchor.z,p.getYRot(),p.getXRot());
    }

    public static void tick(MinecraftServer server) {
        RESISTANT.entrySet().removeIf(e->e.getValue()<server.overworld().getGameTime());
        Map<UUID,PuppetVoice.Thrown> voices=PuppetVoice.collector();
        for(Session s:List.copyOf(SESSIONS.values())) {
            long age=now(s.owner)-s.started;
            if(s.active && !s.sight && (!s.body.isAlive() || s.body.isRemoved() && s.body.getRemovalReason()!=null && s.body.getRemovalReason().shouldDestroy())) {
                end(s.owner,"Its mind goes dark. You wake in your own body."); continue;
            }
            if(!s.owner.isAlive() || !s.body.isAlive() || s.owner.hasDisconnected() || s.body.isRemoved()
                || s.body instanceof ServerPlayer p && p.hasDisconnected() || s.owner.level()!=s.body.level()
                || s.owner.distanceToSqr(s.body)>64*64 || !PowerRules.canAct(s.owner)
                || s.body instanceof ServerPlayer p && !PowerRules.canAct(p)
                || s.sight && age>SIGHT_TICKS) { end(s.owner,"The connection fades."); continue; }
            if(!s.active && !s.owner.hasLineOfSight(s.body)) {end(s.owner,"The mind slips out of reach.");continue;}
            stay(s);
            if(!s.active && age>=MentalContest.windup(s.tier)) {
                s.active=true;
                if(s.body instanceof Mob m) {
                    com.jayptucker.heroesevolved.newpower.Lent.WILL.take(m);m.getNavigation().stop();m.setTarget(null);
                    // A bee or a parrot holds itself up with its AI; held, it flies for you.
                    if(m instanceof net.minecraft.world.entity.animal.FlyingAnimal && !m.isNoGravity()) com.jayptucker.heroesevolved.newpower.Lent.WEIGHT.take(m);
                }
                if(s.body instanceof ServerPlayer b) {
                    b.closeContainer(); b.stopUsingItem();
                    mirrorInventory(b); PlayerPowerSyncService.forget(b); PlayerPowerSyncService.sync(b);
                }
                // Held for as long as it is paid for: stamina a second (less with practice), recovery held meanwhile.
                if(!s.sight) com.jayptucker.heroesevolved.energy.StaminaDrain.start(s.owner,DRAIN,
                        drainPerSecond(com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(s.owner,com.jayptucker.heroesevolved.ability.registry.ModAbilities.TELEPATHY_ID)),true,
                        ()->{ if(SESSIONS.get(s.owner.getUUID())==s) end(s.owner,"Your stamina gives out. You wake in your own body."); });
                // At once, so the controller's view flies in and their client starts walking the body now.
                sync(s);
            }
            if(s.active) TelepathyTravel.crow(s.owner,s.body,now(s.owner));
            if(s.active && !s.sight) {
                second(s,age);
                if(now(s.owner)-s.lastInput>5) {s.forward=0;s.strafe=0;s.jump=false;s.attackHeld=false;s.useHeld=false;}
                s.body.setShiftKeyDown(s.sneak);
                if(now(s.owner)-s.lastMove>STEP_TIMEOUT) {
                    // No steps from the controller's client (a test, or a stall): walk the body here from the keys.
                    if(s.jump && s.body.onGround()) s.body.setDeltaMovement(s.body.getDeltaMovement().x,.42,s.body.getDeltaMovement().z);
                    travel(s,PuppetBodies.steering(s.body,s.forward,s.strafe,s.body.getXRot(),false,s.sneak));
                    s.expected=s.body.getDeltaMovement(); s.steadied=null;
                } else pushes(s);
                if(s.body instanceof ServerPlayer) pose(s);
                // A creeper swells while the attack key is held and calms when it is let go; full, it blows.
                if(s.body instanceof net.minecraft.world.entity.monster.Creeper creeper) creeper.setSwellDir(s.attackHeld?1:-1);
                voices.put(s.owner.getUUID(),PuppetVoice.compute(s.owner,s.body,com.jayptucker.heroesevolved.telepathy.MindVoiceRoutes.voiceDistance()));
            }
            if(age%4==0) {
                // Entering, a thread of thought reaches into the mind; held, the body hangs on a marionette's strings.
                if(!s.active || s.sight) TelepathyGeometry.show(s.owner.serverLevel(),com.jayptucker.heroesevolved.styles.Piece.MIND_INTO,s.owner.getEyePosition(),s.body.getEyePosition(),s.active?2:Math.min(1,age/(double)MentalContest.windup(s.tier)),s.body,s.owner);
                com.jayptucker.heroesevolved.network.ArmPosePayload.show(s.owner,s.sight?com.jayptucker.heroesevolved.ability.ArmPose.TELE_READ:com.jayptucker.heroesevolved.ability.ArmPose.TELE_PUPPET,8);
                sync(s);
            }
            if(s.active && !s.sight && age%6==0)
                com.jayptucker.heroesevolved.network.SetPiecePayload.sendSeeded(s.owner.serverLevel(),com.jayptucker.heroesevolved.styles.Piece.TELEPATHY_STRINGS,
                    s.body.position(),s.owner.position(),s.body.getBbHeight(),s.body,0,s.owner.getId());
        }
        PuppetVoice.publish(voices);
    }
    /**
     * Whatever moved the held body this tick that its controller didn't (a blow's knockback, a blast, a shove) is sent
     * to their client to add, since it walks the body and ignores the ordinary motion packets. A player body is put
     * back where its last step left it: its own tick runs gravity on it between steps.
     */
    private static void pushes(Session s){
        Vec3 v=s.body.getDeltaMovement(), push=v.subtract(s.expected);
        if(s.body instanceof ServerPlayer b){
            // The gravity its own tick adds (vanilla keeps it on a player even standing) is not a push.
            push=push.add(0,.0784,0);
            if(s.steadied!=null && push.lengthSqr()<=PUSH*PUSH) {b.setPos(s.steadied);b.setDeltaMovement(Vec3.ZERO);}
        }
        if(push.lengthSqr()>PUSH*PUSH)
            PacketDistributor.sendToPlayer(s.owner,new PuppetCorrectionPayload(PuppetCorrectionPayload.IMPULSE,s.snap,0,0,0,(float)push.x,(float)push.y,(float)push.z,0,0));
        s.expected=s.body instanceof ServerPlayer?Vec3.ZERO:v;
        if(s.body instanceof ServerPlayer b && push.lengthSqr()>PUSH*PUSH) {b.setDeltaMovement(Vec3.ZERO);s.steadied=null;}
    }
    private static void travel(Session session, Vec3 input) {
        if (!(session.body instanceof Mob mob)) { session.body.travel(input); return; }
        // NoAI also disables Entity.isControlledByLocalInstance(), so ordinary travel becomes a no-op.
        // Enable only the synchronous physics step. No brain, goals or navigation are ticked here.
        boolean noAi = mob.isNoAi();
        float speed = mob.getSpeed();
        try {
            mob.setNoAi(false);
            mob.setSpeed(PuppetBodies.walkSpeed(mob)*(mob.isSprinting()?1.3F:1));
            mob.travel(input);
        } finally {
            mob.setSpeed(speed);
            mob.setXxa(0); mob.setYya(0); mob.setZza(0);
            mob.setNoAi(noAi);
        }
    }
    /**
     * Ticks left: of shared sight, of the windup, or (held) how long the stamina bar pays at this rate; -1 when it never
     * runs out (unlimited stamina).
     */
    private static int left(Session s){
        long age=now(s.owner)-s.started;
        if(s.sight) return (int)Math.max(0,SIGHT_TICKS-age);
        if(!s.active) return (int)Math.max(0,MentalContest.windup(s.tier)-age);
        double rate=com.jayptucker.heroesevolved.energy.StaminaDrain.rate(s.owner);
        if(rate<=0) return -1;
        return (int)Math.min(Integer.MAX_VALUE/2,com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(s.owner)/rate*20);
    }
    private static void sync(Session s) {
        int left=left(s);
        PacketDistributor.sendToPlayer(s.owner,new MindStatePayload(s.sight?4:s.active?2:1,s.body.getId(),left,s.resistance,s.cue,s.nonce,0,s.going==null?0:1+(int)Math.round(Math.toDegrees(Math.atan2(-s.going.x,s.going.z))+360)%360));
        if(!s.sight && s.body instanceof ServerPlayer p) PacketDistributor.sendToPlayer(p,new MindStatePayload(3,s.owner.getId(),left,s.resistance,s.cue,s.nonce,s.active?1:0,0));
    }
    public static void hurt(ServerPlayer p,float amount) { if(amount>=2 && SESSIONS.containsKey(p.getUUID())) end(p,"Pain tears you back into your own body."); }
    public static void forget(ServerPlayer p) { Session v=victim(p); if(v!=null) end(v.owner,"The connection ends."); end(p,"The connection ends."); LAST.remove(p.getUUID()); }
    public static void clear() { for(Session s:List.copyOf(SESSIONS.values())) end(s.owner,"The connection ends."); RESISTANT.clear(); LAST.clear(); PuppetVoice.clear(); }
    public static void end(ServerPlayer owner,String reason) {
        Session s=SESSIONS.remove(owner.getUUID()); if(s==null)return;
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(owner,DRAIN);
        if(!s.sight && s.active) { TelepathySkills.released(owner, s.body); LAST.put(owner.getUUID(), s.body); }
        PuppetVoice.drop(owner.getUUID());
        if(!s.sight) {
            if(s.body instanceof Mob m) {com.jayptucker.heroesevolved.newpower.Lent.WILL.back(m);com.jayptucker.heroesevolved.newpower.Lent.WEIGHT.back(m);}
            if(s.body instanceof net.minecraft.world.entity.monster.Creeper creeper && creeper.isAlive()) creeper.setSwellDir(-1);
            s.body.setShiftKeyDown(false); s.body.setSprinting(false);
            // The strings are cut where everyone can see.
            if(s.active && s.body.isAlive()) com.jayptucker.heroesevolved.network.SetPiecePayload.sendSeeded(owner.serverLevel(),com.jayptucker.heroesevolved.styles.Piece.TELEPATHY_SNIP,
                s.body.position(),owner.position(),s.body.getBbHeight(),s.body,0,owner.getId());
            if(s.body instanceof ServerPlayer p) {
                // Release the exact held inputs before restoring either UI; toggles keep their native ownership.
                s.heldKeys.forEach(k->AbilityUseService.releaseKey(p,k)); s.heldActions.forEach(k->AbilityUseService.releaseAction(p,k));
                com.jayptucker.heroesevolved.flight.FlightService.setForwardInput(p,false);
                p.stopUsingItem(); p.closeContainer(); RESISTANT.put(p.getUUID(),now(owner)+400);
                // Their client stopped reporting while it was held: start the server's check of their movement afresh.
                if(s.active && !p.hasDisconnected()) {p.connection.teleport(p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot());com.jayptucker.heroesevolved.ability.Airborne.moved(p);}
                if(!s.typed.isEmpty()) PacketDistributor.sendToPlayer(p,new MindTypingPayload(""));
                PacketDistributor.sendToPlayer(p,new MindStatePayload(0,-1,0,0,0,0,0,0));
                p.displayClientMessage(Component.literal(reason),true); p.inventoryMenu.sendAllDataToRemote();
            }
        }
        ArmPosePayload.clear(owner);
        owner.closeContainer(); owner.inventoryMenu.sendAllDataToRemote();
        owner.connection.send(new ClientboundSetCarriedItemPacket(owner.getInventory().selected));
        owner.connection.send(new ClientboundSetHealthPacket(owner.getHealth(),owner.getFoodData().getFoodLevel(),owner.getFoodData().getSaturationLevel()));
        PlayerPowerSyncService.forget(owner); PlayerPowerSyncService.sync(owner);
        PacketDistributor.sendToPlayer(owner,new MindStatePayload(0,-1,0,0,0,0,0,0));
        owner.displayClientMessage(Component.literal(reason),true);
        AbilityEffects.send(owner.serverLevel(),AbilityEffectPayload.Kind.MIND_PULSE,s.body.getEyePosition(),owner.getEyePosition(),1.5);
    }
    public static void action(ServerPlayer sender, ActionInputPayload p) {
        ServerPlayer actor=actionActor(sender); if(actor==null)return;
        Session s=SESSIONS.get(sender.getUUID());
        if(s!=null) { if(p.key()==0) {if(p.down())s.heldActions.add(p.actionKey());else s.heldActions.remove(p.actionKey());} else {if(p.down())s.heldKeys.add(p.key());else s.heldKeys.remove(p.key());} }
        if(p.down()) PowerFeedback.report(actor,p.key()==0?AbilityUseService.activateAction(actor,p.actionKey(),p.overexert()):AbilityUseService.activateKey(actor,p.key(),p.overexert()));
        else if(p.key()==0) AbilityUseService.releaseAction(actor,p.actionKey()); else AbilityUseService.releaseKey(actor,p.key());
    }
    /**
     * Whitelisted gameplay packets only. Creative slots and permissions never transfer; chat and
     * commands go through {@link #speak} and {@link #command} instead.
     */
    public static boolean route(ServerPlayer sender, Packet<ServerGamePacketListener> packet) {
        if(forwarding || !sender.server.isSameThread())return false;
        Session s=SESSIONS.get(sender.getUUID());
        if(s==null)return victim(sender)!=null && victim(sender).active;
        if(!s.active || s.sight || !(s.body instanceof ServerPlayer body))return true;
        forwarding=true;
        try {packet.handle(body.connection);} finally {forwarding=false;}
        return true;
    }
    private static boolean mirrored(Packet<?> p) {
        if(p instanceof ClientboundBlockChangedAckPacket || p instanceof ClientboundContainerSetContentPacket || p instanceof ClientboundContainerSetSlotPacket || p instanceof ClientboundContainerSetDataPacket || p instanceof ClientboundOpenScreenPacket || p instanceof ClientboundContainerClosePacket || p instanceof ClientboundSetCarriedItemPacket || p instanceof ClientboundSetHealthPacket) return true;
        if(p instanceof ClientboundCustomPayloadPacket c) return c.payload() instanceof PlayerPowerSyncPayload || c.payload() instanceof LoadoutPayload || c.payload() instanceof MomentumPayload || c.payload() instanceof DensityPayload || c.payload() instanceof RadiationStatePayload || c.payload() instanceof RegenerationStatePayload || c.payload() instanceof PyroStatePayload || c.payload() instanceof OpticalStatePayload;
        return false;
    }
    /** Returns true only for the controller's superseded personal UI updates. */
    public static boolean mirror(ServerPlayer recipient,Packet<?> packet) {
        if(mirroring || !recipient.server.isSameThread() || !mirrored(packet))return false;
        Session own=SESSIONS.get(recipient.getUUID());
        if(own!=null && own.active && !own.sight && own.body instanceof ServerPlayer)return true;
        Session s=victim(recipient);
        if(s!=null && s.active) {mirroring=true;try{s.owner.connection.send(packet);}finally{mirroring=false;}}
        return false;
    }
    private static void mirrorInventory(ServerPlayer p) { p.inventoryMenu.sendAllDataToRemote(); p.connection.send(new ClientboundSetCarriedItemPacket(p.getInventory().selected)); p.connection.send(new ClientboundSetHealthPacket(p.getHealth(),p.getFoodData().getFoodLevel(),p.getFoodData().getSaturationLevel())); }
    /** The player whose body {@code p} drives right now, or null. Mobs and shared sight have no voice to borrow. */
    private static ServerPlayer voice(ServerPlayer p) {
        Session s=SESSIONS.get(p.getUUID());
        return s!=null && s.active && !s.sight && s.body instanceof ServerPlayer b ? b : null;
    }
    /**
     * A possessor's chat line is said by the body. The possessor's signature only vouches for the
     * possessor, so the line goes out unsigned, as the body's ordinary-looking chat; the log keeps
     * the real author. Returns false when the sender speaks for themself.
     */
    public static boolean speak(ServerPlayer sender, PlayerChatMessage message) {
        ServerPlayer body=voice(sender); if(body==null) return false;
        HeroesEvolved.LOGGER.info("[Possession] {} speaks through {}: {}",sender.getGameProfile().getName(),body.getGameProfile().getName(),message.signedContent());
        typed(sender,"");
        PlayerChatMessage spoken=PlayerChatMessage.system(message.signedContent()).withUnsignedContent(message.decoratedContent());
        sender.server.getPlayerList().broadcastChatMessage(spoken,body,ChatType.bind(ChatType.CHAT,body));
        return true;
    }
    /** The body running a possessor's command right now, and the permission level it may not exceed. */
    private static ServerPlayer commandBody; private static int commandLevel;
    /**
     * Runs a possessor's command as the body, at no more than the lower of the two players'
     * permission levels. The command is parsed again with the body as its source so every
     * permission check sees the capped level; signed arguments keep the possessor's signatures.
     * Returns false when the sender is not possessing a player.
     */
    public static boolean command(ServerPlayer sender, ParseResults<CommandSourceStack> parsed, String command, Consumer<ParseResults<CommandSourceStack>> perform) {
        ServerPlayer body=voice(sender); if(body==null) return false;
        int level=Math.min(sender.server.getProfilePermissions(sender.getGameProfile()),sender.server.getProfilePermissions(body.getGameProfile()));
        CommandSourceStack own=parsed.getContext().getSource();
        CommandSourceStack source=body.createCommandSourceStack().withSource(new Voice(body,sender)).withPermission(level);
        ParseResults<CommandSourceStack> asBody=Commands.mapSource(sender.server.getCommands().getDispatcher().parse(command,source),
            s->s.withSigningContext(own.getSigningContext(),own.getChatMessageChainer()));
        HeroesEvolved.LOGGER.info("[Possession] {} runs /{} as {} at permission level {}",sender.getGameProfile().getName(),command,body.getGameProfile().getName(),level);
        typed(sender,"");
        ServerPlayer previousBody=commandBody; int previousLevel=commandLevel;
        commandBody=body; commandLevel=level;
        try {perform.accept(asBody);} finally {commandBody=previousBody; commandLevel=previousLevel;}
        return true;
    }
    /** The body's own permission checks stay capped while it runs a possessor's command. */
    public static int permissionLevel(ServerPlayer player, int level) { return player==commandBody ? Math.min(level,commandLevel) : level; }
    /** Feedback from a possessed command reaches both minds. */
    private record Voice(ServerPlayer body, ServerPlayer owner) implements CommandSource {
        @Override public void sendSystemMessage(Component message) { body.sendSystemMessage(message); owner.sendSystemMessage(message); }
        @Override public boolean acceptsSuccess() { return body.acceptsSuccess(); }
        @Override public boolean acceptsFailure() { return true; }
        @Override public boolean shouldInformAdmins() { return body.shouldInformAdmins(); }
    }
    /** What the possessor's chat box holds right now, shown live on the possessed player's screen. Empty clears it. */
    public static void typed(ServerPlayer sender, String text) {
        Session s=SESSIONS.get(sender.getUUID());
        if(s==null || !(s.body instanceof ServerPlayer body)) return;
        String line=voice(sender)==null ? "" : net.minecraft.util.StringUtil.filterText(text.length()>MindTypingPayload.MAX_LENGTH ? text.substring(0,MindTypingPayload.MAX_LENGTH) : text);
        if(line.equals(s.typed)) return;
        s.typed=line;
        PacketDistributor.sendToPlayer(body,new MindTypingPayload(line));
    }
    private PossessionService(){}
}
