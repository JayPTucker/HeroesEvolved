package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.structure.Blueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Small rooted ruins over the native island, never an island replacement. Every placed cell has a durable receipt. */
public final class EndScenery {
    private static final Set<Long> HELD=new HashSet<>();
    private static java.lang.ref.WeakReference<ServerLevel> heldIn=new java.lang.ref.WeakReference<>(null);
    private EndScenery(){}
    /**
     * Keeps the island loaded for the fight. Tickets only: the chunks load in the background. Waiting here for all 256
     * stalled a hosted server's tick on a first arrival (generating the island at once in a large pack); the few cells
     * the scenery writes are loaded on their own ({@link #ready}).
     */
    public static void hold(ServerLevel level){
        // What another world's island held (one that never got to let go of it) says nothing about this one.
        if(heldIn.get()!=level){HELD.clear();heldIn=new java.lang.ref.WeakReference<>(level);}
        // (setChunkForced loads its chunk on the spot, so only the middle goes that way: it keeps a level with nobody in it ticking.)
        for(int x=-8;x<=7;x++)for(int z=-8;z<=7;z++){
            long key=ChunkPos.asLong(x,z);if(level.getForcedChunks().contains(key)||!HELD.add(key))continue;
            if(x==0&&z==0)level.setChunkForced(x,z,true);else level.getChunkSource().updateChunkForced(new ChunkPos(x,z),true);
        }
    }
    /** Someone is about to come: the island loads in the background for a minute, whether they do or not. */
    public static void ahead(ServerLevel level){level.getChunkSource().addRegionTicket(AHEAD,new ChunkPos(0,0),9,new ChunkPos(0,0));}
    private static final net.minecraft.server.level.TicketType<ChunkPos> AHEAD=net.minecraft.server.level.TicketType.create("heroes_end_ahead",Comparator.comparingLong(ChunkPos::toLong),20*60);
    /** Loads now only the chunks these cells stand in. */
    public static void ready(ServerLevel level,Collection<BlockPos> cells){
        Set<Long> seen=new HashSet<>();
        for(BlockPos at:cells){int cx=at.getX()>>4,cz=at.getZ()>>4;if(seen.add(ChunkPos.asLong(cx,cz))&&!level.hasChunk(cx,cz))level.getChunk(cx,cz);}
    }
    public static void release(ServerLevel level){for(long key:HELD){ChunkPos at=new ChunkPos(key);if(at.x==0&&at.z==0)level.setChunkForced(0,0,false);else level.getChunkSource().updateChunkForced(at,false);}HELD.clear();}
    public static int surface(ServerLevel level,int x,int z){
        ready(level,List.of(new BlockPos(x,64,z)));
        if(!level.hasChunkAt(new BlockPos(x,64,z)))return 64;
        int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        return y<48||y>100?64:y;
    }
    public static void build(ServerLevel level,EndData data){
        restore(level,data);data.floor=64;data.anchors.clear();data.crowns.clear();
        for(Vec3 offset:EndGeometry.ALTAR_OFFSETS){
            int x=(int)offset.x,z=(int)offset.z,y=surface(level,x,z);
            BlockPos at=new BlockPos(x,y,z);place(level,data,"end_grounding_altar",at);
            data.anchors.add(Vec3.atCenterOf(at.above(3)));
        }
        Vec3 refuge=new Vec3(76.5,surface(level,76,0),.5);
        for(Vec3 offset:List.of(new Vec3(76,0,0),new Vec3(0,0,76),new Vec3(-76,0,0),new Vec3(0,0,-76))){
            BlockPos at=new BlockPos((int)offset.x,surface(level,(int)offset.x,(int)offset.z),(int)offset.z);
            if(place(level,data,"end_refuge",at)){refuge=Vec3.atBottomCenterOf(at);break;}
        }
        data.refuge=refuge;data.changed();
    }
    public static boolean place(ServerLevel level,EndData data,String name,BlockPos at){
        Blueprint bp=Blueprint.load(name);var states=bp.statesMatching(s->true);
        ready(level,states.keySet().stream().map(at::offset).toList());
        for(BlockPos offset:states.keySet()){
            BlockPos pos=at.offset(offset);if(!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos))return false;
            var old=level.getBlockState(pos);
            if(level.getBlockEntity(pos)!=null||!old.isAir()&&!old.is(Blocks.END_STONE))return false;
        }
        Map<BlockPos,net.minecraft.world.level.block.state.BlockState> before=new LinkedHashMap<>();
        for(BlockPos offset:states.keySet()){BlockPos pos=at.offset(offset);before.put(pos,level.getBlockState(pos));}
        bp.place(level,at,Rotation.NONE);
        before.forEach((pos,old)->{var after=level.getBlockState(pos);if(!after.equals(old))data.scenery.put(pos,new EndData.Change(old,after));});
        data.changed();return true;
    }
    /**
     * The wide flat tops of the two linked pillars (SpireGeometry), while the Dragon fights: round vanilla's own obsidian,
     * into empty cells only, and in place of the iron cage two of the pillars have. Every cell has its receipt, as the rest.
     */
    public static void crowns(ServerLevel level,EndData data){
        data.crowns.clear();
        var cells=Blueprint.load("end_spire_crown").statesMatching(s->true);
        for(var spike:SpireGeometry.pair(level)){
            BlockPos at=new BlockPos(spike.getCenterX(),spike.getHeight(),spike.getCenterZ());
            ready(level,cells.keySet().stream().map(at::offset).toList());
            if(!level.hasChunkAt(at)||level.getBlockState(at.below()).isAir())continue;
            for(BlockPos pos:BlockPos.betweenClosed(at.offset(-3,0,-3),at.offset(3,4,3)))if(level.getBlockState(pos).is(Blocks.IRON_BARS))swap(level,data,pos.immutable(),Blocks.AIR.defaultBlockState());
            for(var cell:cells.entrySet()){
                BlockPos pos=at.offset(cell.getKey());
                if(level.hasChunkAt(pos)&&!level.isOutsideBuildHeight(pos)&&level.getBlockState(pos).isAir())swap(level,data,pos,cell.getValue());
            }
            data.crowns.add(SpireGeometry.top(spike));
        }
        data.changed();
    }
    private static void swap(ServerLevel level,EndData data,BlockPos pos,net.minecraft.world.level.block.state.BlockState to){
        var had=data.scenery.get(pos);var old=had==null?level.getBlockState(pos):had.before();
        level.setBlock(pos,to,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);data.scenery.put(pos,new EndData.Change(old,to));
    }
    /**
     * What is left of a tower's top, stood where it fell (Inheritance, "Towerfall"): a leaning slab of obsidian, four high and
     * tall enough to hide behind, its foot in the ground. It goes only into empty cells, each with its receipt, and never
     * where anything is built. The cells it took, or none.
     */
    public static List<BlockPos> stone(ServerLevel level,EndData data,BlockPos at,int seed){
        boolean across=(seed&1)==0;int lean=(seed>>1&1)==0?1:-1;
        Map<BlockPos,net.minecraft.world.level.block.state.BlockState> cells=new LinkedHashMap<>();
        for(int up=-1;up<=3;up++){
            int half=up<=1?1:up==2?1:0;
            for(int i=-half;i<=half;i++)for(int depth=0;depth<=(up<=0?1:0);depth++){
                if(up==2&&i==-lean)continue;
                int side=i+(up>=2?lean:0),back=depth;
                BlockPos cell=at.offset(across?side:back,up,across?back:side);
                int pick=(int)((cell.asLong()*31+seed*17L)&7);
                cells.put(cell,(pick==0?Blocks.CRYING_OBSIDIAN:pick==5&&up<=0?Blocks.END_STONE:Blocks.OBSIDIAN).defaultBlockState());
            }
        }
        ready(level,cells.keySet());
        List<BlockPos> placed=new ArrayList<>();
        for(var cell:cells.entrySet()){
            BlockPos pos=cell.getKey();if(data.scenery.containsKey(pos)||!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos)||!level.getBlockState(pos).isAir())continue;
            var old=level.getBlockState(pos);
            level.setBlock(pos,cell.getValue(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);data.scenery.put(pos,new EndData.Change(old,cell.getValue()));placed.add(pos);
        }
        data.changed();return placed;
    }
    /** Puts {@code cells} back as they were before something of ours stood there. */
    public static void take(ServerLevel level,EndData data,Collection<BlockPos> cells){
        for(BlockPos at:cells){
            var change=data.scenery.get(at);if(change==null||!level.hasChunkAt(at))continue;
            if(level.getBlockState(at).equals(change.after()))level.setBlock(at,change.before(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
            data.scenery.remove(at);
        }
        data.changed();
    }
    public static void restore(ServerLevel level,EndData data){
        for(var entry:List.copyOf(data.scenery.entrySet())){
            BlockPos at=entry.getKey();if(!level.hasChunkAt(at))continue;
            if(level.getBlockState(at).equals(entry.getValue().after()))level.setBlock(at,entry.getValue().before(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
            data.scenery.remove(at);
        }
        data.changed();
    }
    public static void phase(ServerLevel level,EndData data,int phase){
        for(var entry:List.copyOf(data.scenery.entrySet()))if(entry.getValue().after().is(Blocks.SEA_LANTERN)&&phase==3){
            var after=Blocks.SHROOMLIGHT.defaultBlockState();BlockPos at=entry.getKey();
            if(level.hasChunkAt(at)&&level.getBlockState(at).equals(entry.getValue().after())){
                level.setBlock(at,after,3);data.scenery.put(at,new EndData.Change(entry.getValue().before(),after));
            }
        }
        data.changed();
    }
}
