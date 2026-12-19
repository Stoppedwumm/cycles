package cycle;

import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.scores.PlayerTeam;
import java.util.*;

import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.SEGMENT_AMOUNT;
import static net.minecraft.world.level.block.SnowLayerBlock.LAYERS;

public final class Cycle {
    public static final String TEAM="cycle_weather";
    static final Identifier CONFIG=Identifier.fromNamespaceAndPath("cycle","settings");
    private static final Map<ServerLevel,Cycle> worlds=new WeakHashMap<>();
    private static final Direction[] COMPASS={Direction.EAST,Direction.SOUTH,Direction.WEST,Direction.NORTH};
    private final SeasonPacks packs=new SeasonPacks();
    private final Random rng=new Random();
    private final Set<BlockPos> front=new LinkedHashSet<>();
    // Do not retain player or connection objects after a disconnect.
    private Set<UUID> viewers=new HashSet<>();
    private int phase=-1, cursor;
    private Direction wind=Direction.EAST;
    private boolean storm, damage;
    private CompoundTag options=new CompoundTag();
    private boolean on(String key) { return SeasonCommand.flag(options,key); }
    private int num(String key) { return SeasonCommand.number(options,key); }
    public static boolean feature(Level level,String key) {
        Cycle c=get(level);
        return c!=null && c.phase>=0 && c.on(key);
    }
    public static int setting(Level level,String key) { return get(level).num(key); }

    public static Cycle get(Level level) {
        return level instanceof ServerLevel s ? worlds.get(s) : null;
    }
    public static boolean active(Level level) { Cycle c=get(level); return c!=null && c.phase>=0; }
    public static boolean winter(Level level) {
        Cycle c=get(level);
        return c!=null && c.phase>=16 && c.phase<32;
    }
    public static boolean exposed(ServerPlayer p) {
        Cycle c=get(p.level());
        return c!=null && c.storm && p.level().canSeeSky(p.blockPosition().above());
    }
    public static void tick(ServerLevel w) {
        if(winter(w) && feature(w,"freezing") && feature(w,"thinice")) for(ServerPlayer p:w.players()) {
            if(p.isSpectator() || !p.isSprinting() || !p.onGround()) continue;
            BlockPos feet=p.blockPosition().below();
            if(w.getBlockState(feet).is(FROSTED_ICE))
                w.setBlockAndUpdate(feet,WATER.defaultBlockState());
        }
        if(w.getGameTime()%5!=0) return;
        Cycle c=worlds.computeIfAbsent(w,k->new Cycle());
        c.update(w);
    }
    private void update(ServerLevel w) {
        var storage=w.getServer().getCommandStorage();
        CompoundTag tag=storage.get(CONFIG);
        options=tag;
        phase=tag.getBooleanOr("enabled",false)?Rules.phase(w.getDayTime(),
            tag.getIntOr("days",7),tag.getStringOr("season","auto")):-1;
        packs.sync(w.getServer(),on("resourcepack") && on("colors") ? phase : -1);
        var board=w.getServer().getScoreboard();
        PlayerTeam team=board.getPlayerTeam(TEAM);
        if(phase<0) {
            if(team!=null && team.getDisplayName().getString().equals("Cycle weather")) board.removePlayerTeam(team);
            front.clear(); viewers.clear(); storm=false; return;
        }
        if(team==null) {
            team=board.addPlayerTeam(TEAM);
            team.setDisplayName(Component.literal("Cycle weather"));
        }
        String sync=Integer.toString(on("colors")?phase:-1);
        if(team.getDisplayName().getString().equals("Cycle weather") && !team.getPlayerPrefix().getString().equals(sync)) team.setPlayerPrefix(Component.literal(sync));
        int season=phase/16;
        wind=COMPASS[Math.floorMod(tag.getIntOr("wind",(int)(w.getDayTime()/24000)),4)];
        damage=tag.getBooleanOr("damage",true);
        storm=season==1 && ((on("thunderstorms") && w.isThundering())||tag.getBooleanOr("blizzard",false));
        if(season!=3 || !fireAllowed(w)) front.clear();
        else spread(w);
        // Spectators must not consume the shared sampling budget or generate weather.
        var players=w.players().stream().filter(p->!p.isSpectator()).toList();
        if(players.isEmpty()) { viewers.clear(); return; }
        Set<UUID> online=new HashSet<>();
        for(ServerPlayer p:players) {
            online.add(p.getUUID());
            if((!viewers.contains(p.getUUID()) || w.getGameTime()%200==0) && tag.getBooleanOr("hud",true))
                p.displayClientMessage(Component.literal(Rules.NAMES[season]+"  |  wind "+wind.getName()+(storm?"  |  BLIZZARD":"")),true);
            if(season==1) {
                if(num("cold")>0 && exposed(p) && !p.isCreative() && w.getGameTime()%40==0)
                    p.hurtServer(w,w.damageSources().freeze(),num("cold"));
                if(on("particles")) w.sendParticles(p,ParticleTypes.SNOWFLAKE,false,false,p.getX(),p.getY()+5,p.getZ(),storm?120:18,6,3,6,storm?0.12:0.01);
            }
        }
        viewers=online;
        int radius=num("radius");
        int count=Math.min(192,num("samples")*players.size());
        for(int i=0;i<count;i++) {
            ServerPlayer p=players.get(Math.floorMod(cursor++,players.size()));
            BlockPos center=p.blockPosition().offset(rng.nextInt(2*radius+1)-radius,0,rng.nextInt(2*radius+1)-radius);
            if(!loaded(w,center,8)) continue;
            BlockPos top=surface(w,center);
            if(top.getY()<=w.getMinY() || top.getY()>=w.getMaxY()) continue;
            BlockState b=w.getBlockState(top);
            switch(season) {
                case 0 -> fall(w,top,b);
                case 1 -> snow(w,top,b);
                case 2 -> { if(on("thaw")) thaw(w,top,b); }
                case 3 -> summer(w,top,b);
            }
        }
    }
    static boolean loaded(ServerLevel w,BlockPos p,int r) {
        return w.hasChunkAt(p.offset(r,0,r)) && w.hasChunkAt(p.offset(-r,0,r))
            && w.hasChunkAt(p.offset(r,0,-r)) && w.hasChunkAt(p.offset(-r,0,-r));
    }
    static BlockPos surface(ServerLevel w,BlockPos p) {
        return w.getHeightmapPos(Heightmap.Types.WORLD_SURFACE,p).below();
    }
    private BlockPos lee(ServerLevel w,BlockPos p) {
        for(int i=1;i<=5;i++) {
            BlockPos wall=p.relative(wind,i);
            if(w.getBlockState(wall).isSolidRender()) {
                BlockPos q=surface(w,wall.relative(wind));
                if(q.getY()<wall.getY()) return q;
                break;
            }
        }
        return null;
    }
    private void fall(ServerLevel w,BlockPos p,BlockState b) {
        if(!on("litter") || !b.is(BlockTags.LEAVES) || Rules.color(phase,p.getY(),false,0)==0 || rng.nextInt(100)>=num("leafchance")) return;
        if(on("particles")) w.sendParticles(ParticleTypes.PALE_OAK_LEAVES,p.getX()+0.5,p.getY(),p.getZ()+0.5,4,0.6,0.4,0.6,0.02);
        BlockPos q=p.relative(wind,rng.nextInt(3));
        for(int i=0;i<18;i++,q=q.below()) {
            BlockState s=w.getBlockState(q);
            if(s.isAir() || s.is(BlockTags.LEAVES)) continue;
            BlockPos behind=on("drifts")?lee(w,q.above()):null;
            if(behind!=null) q=behind;
            if(!w.getBlockState(q).is(LEAF_LITTER)) q=q.above();
            s=w.getBlockState(q);
            if(s.is(LEAF_LITTER) && s.getValue(SEGMENT_AMOUNT)<4)
                w.setBlockAndUpdate(q,s.setValue(SEGMENT_AMOUNT,s.getValue(SEGMENT_AMOUNT)+1));
            else if(s.isAir() && LEAF_LITTER.defaultBlockState().canSurvive(w,q))
                w.setBlockAndUpdate(q,LEAF_LITTER.defaultBlockState());
            return;
        }
    }
    static int depth(BlockState s) { return s.is(SNOW)?s.getValue(LAYERS):0; }
    boolean warm(ServerLevel w,BlockPos q) { return w.getBrightness(LightLayer.BLOCK,q)>=num("heatlight"); }
    private void snow(ServerLevel w,BlockPos p,BlockState b) {
        if(b.is(WATER)) {
            if(!on("freezing")) return;
            if(!b.getFluidState().isSource() || warm(w,p)) return;
            for(Direction d:COMPASS) {
                BlockState edge=w.getBlockState(p.relative(d));
                if(edge.isSolidRender() || edge.is(ICE) || edge.is(FROSTED_ICE)) {
                    w.setBlockAndUpdate(p,FROSTED_ICE.defaultBlockState()); return;
                }
            }
            return;
        }
        if(b.is(FROSTED_ICE)) {
            if(!on("freezing")) return;
            if(warm(w,p)) w.setBlockAndUpdate(p,WATER.defaultBlockState());
            else if(rng.nextInt(4)==0) w.setBlockAndUpdate(p,ICE.defaultBlockState());
            return;
        }
        if(!on("snow") || b.is(ICE) || b.is(BlockTags.LEAVES) || b.is(BlockTags.LOGS)) return;
        int n=depth(b);
        if(n>0 && warm(w,p)) { removeLayer(w,p,n); return; }
        if(n>0 && move(w,p,n)) return;
        if(num("snowchance")==0 || (!storm && !w.isRaining() && rng.nextInt(100)>=num("snowchance"))) return;
        if(b.getBlock() instanceof StairBlock) {
            if(!on("shedding")) return;
            Direction down=b.getValue(StairBlock.FACING).getOpposite();
            for(int i=1;i<=7;i++) {
                BlockPos q=surface(w,p.relative(down,i));
                if(q.getY()>=p.getY()) break;
                if(!(w.getBlockState(q).getBlock() instanceof StairBlock)) { deposit(w,q); break; }
            }
        } else deposit(w,p);
    }
    private boolean deposit(ServerLevel w,BlockPos top) {
        BlockState b=w.getBlockState(top);
        int n=depth(b);
        if(n==0 || n==8) {
            if(b.is(ICE)||b.is(FROSTED_ICE)||b.is(BlockTags.LEAVES)||b.is(BlockTags.LOGS)) return false;
            if(b.is(LEAF_LITTER)||b.is(SHORT_GRASS)) top=top.below();
            top=top.above();
            b=SNOW.defaultBlockState();
            if(!b.canSurvive(w,top) || warm(w,top) || top.getY()>w.getMaxY()) return false;
            BlockState space=w.getBlockState(top);
            if(!space.isAir() && !space.is(LEAF_LITTER) && !space.is(SHORT_GRASS)) return false;
            return w.setBlockAndUpdate(top,b);
        }
        if(warm(w,top)) return false;
        BlockPos roof=top.below();
        BlockState under=w.getBlockState(roof);
        if(n+1>=num("rooflayers") && on("roofs") && damage && (under.is(BlockTags.PLANKS)||under.is(GLASS))
            && !under.hasBlockEntity() && w.isEmptyBlock(roof.below()) && w.isEmptyBlock(roof.below(2))) {
            w.removeBlock(top,false);
            w.destroyBlock(roof,true);
            for(int i=1;i<=16;i++) if(!w.isEmptyBlock(roof.below(i))) {
                BlockPos q=roof.below(i-1);
                if(b.canSurvive(w,q)) w.setBlockAndUpdate(q,b.setValue(LAYERS,n+1));
                break;
            }
            return true;
        }
        return w.setBlockAndUpdate(top,b.setValue(LAYERS,n+1));
    }
    private void removeLayer(ServerLevel w,BlockPos p,int n) {
        if(n==1) w.removeBlock(p,false);
        else w.setBlockAndUpdate(p,SNOW.defaultBlockState().setValue(LAYERS,n-1));
    }
    private boolean move(ServerLevel w,BlockPos p,int n) {
        if(on("drifts") && rng.nextBoolean() && !w.getBlockState(p.relative(wind.getOpposite())).isSolidRender()) {
            BlockPos q=lee(w,p);
            if(q!=null && deposit(w,q)) { removeLayer(w,p,n); return true; }
        }
        if(!on("avalanche")) return false;
        int start=rng.nextInt(4);
        for(int i=0;i<4;i++) {
            BlockPos q=surface(w,p.relative(COMPASS[(start+i)%4]));
            int m=depth(w.getBlockState(q));
            if(Rules.slide(p.getY(),n,q.getY()+(m==0?1:0),m,num("slidegap")) && deposit(w,q)) {
                removeLayer(w,p,n); return true;
            }
        }
        return false;
    }
    private void thaw(ServerLevel w,BlockPos p,BlockState b) {
        // Sample below tree cover as well as exposed terrain.
        if(b.is(BlockTags.LEAVES)) {
            for(int i=1;i<=16;i++) {
                BlockState s=w.getBlockState(p.below(i));
                if(s.isAir() || s.is(BlockTags.LEAVES)) continue;
                p=p.below(i); b=s; break;
            }
        }
        if(!b.is(SNOW) && !b.is(ICE) && !b.is(FROSTED_ICE)) return;
        boolean sun=w.canSeeSky(p.above()) && w.getDayTime()%24000<12000
            && w.getBlockState(p.above().west()).isAir();
        if(rng.nextInt(100)>=num(sun?"sunchance":"shadechance")) return;
        if(!b.is(SNOW)) { w.setBlockAndUpdate(p,WATER.defaultBlockState()); return; }
        removeLayer(w,p,depth(b));
        if(!on("flooding")) return;
        // A persistent local catchment converts eight layers to a source.
        var store=w.getServer().getCommandStorage();
        Identifier key=Identifier.fromNamespaceAndPath("cycle","runoff/"+(p.getX()>>4)+"_"+(p.getZ()>>4));
        CompoundTag bucket=store.get(key).copy();
        int units=bucket.getIntOr("layers",0)+1;
        if(units>=8) {
            BlockPos low=null;
            for(int x=-4;x<=4;x++) for(int z=-4;z<=4;z++) {
                BlockPos q=surface(w,p.offset(x,0,z));
                BlockState floor=w.getBlockState(q);
                if(!floor.isFaceSturdy(w,q,Direction.UP) || floor.is(SNOW)
                    || floor.is(BlockTags.LEAVES) || q.getY()>=p.getY()) continue;
                if(low==null || q.getY()<low.getY()) low=q;
            }
            if(low!=null && w.isEmptyBlock(low.above()) && w.setBlockAndUpdate(low.above(),WATER.defaultBlockState())) units-=8;
        }
        bucket.putInt("layers",units);
        store.set(key,bucket);
    }
    private void summer(ServerLevel w,BlockPos p,BlockState b) {
        if(on("regrowth") && b.getBlock() instanceof SaplingBlock sapling && w.getBlockState(p.below()).is(COARSE_DIRT))
            sapling.advanceTree(w,p,b,w.random);
        if(!on("evaporation") || !b.is(WATER) || w.isRaining() || rng.nextInt(100)>=num("drychance")) return;
        Set<BlockPos> pond=new HashSet<>();
        ArrayDeque<BlockPos> queue=new ArrayDeque<>();
        queue.add(p);
        while(!queue.isEmpty()) {
            BlockPos q=queue.remove();
            if(!pond.add(q)) continue;
            if(pond.size()>num("pondsize") || Math.abs(q.getX()-p.getX())>=7 || Math.abs(q.getZ()-p.getZ())>=7
                || !w.getBlockState(q.below()).isFaceSturdy(w,q.below(),Direction.UP)) return;
            for(Direction d:COMPASS) {
                BlockPos next=q.relative(d);
                if(w.getBlockState(next).is(WATER)) queue.add(next);
            }
        }
        for(BlockPos q:pond) w.removeBlock(q,false);
    }
    private boolean fireAllowed(ServerLevel w) {
        return damage && on("wildfires") && w.getGameRules().get(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER)!=0;
    }
    public static void lightning(ServerLevel w,BlockPos pos) {
        Cycle c=get(w);
        if(c!=null && c.phase>=48 && c.fireAllowed(w) && loaded(w,pos,2))
            c.ignite(w,surface(w,pos));
    }
    private void ignite(ServerLevel w,BlockPos p) {
        BlockState b=w.getBlockState(p);
        if(b.is(FIRE)||b.is(SHORT_GRASS)||b.is(LEAF_LITTER)) { p=p.below(); b=w.getBlockState(p); }
        if(b.is(GRASS_BLOCK)) w.setBlockAndUpdate(p,COARSE_DIRT.defaultBlockState());
        else if(!b.is(BlockTags.LEAVES) && !b.is(BlockTags.LOGS) && !b.is(BlockTags.PLANKS) && !b.is(COARSE_DIRT)) return;
        BlockPos q=p.above();
        BlockState above=w.getBlockState(q);
        if(!above.isAir() && !above.is(FIRE) && !above.is(SHORT_GRASS) && !above.is(LEAF_LITTER)) return;
        if(FIRE.defaultBlockState().canSurvive(w,q)) {
            w.setBlockAndUpdate(q,FIRE.defaultBlockState());
            if(front.size()<64) front.add(p);
        }
    }
    private void spread(ServerLevel w) {
        if(w.getGameTime()%20!=0) return;
        var last=List.copyOf(front);
        front.clear();
        int radius=w.getGameRules().get(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER);
        for(BlockPos p:last) {
            if(!loaded(w,p,3) || !w.getBlockState(p.above()).is(FIRE)) continue;
            BlockPos q=surface(w,p.relative(wind));
            if(radius>0 && w.players().stream().noneMatch(player->player.blockPosition().closerThan(q,radius))) continue;
            if(Math.abs(q.getY()-p.getY())<=1) ignite(w,q);
        }
    }
}
