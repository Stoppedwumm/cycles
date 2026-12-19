package cycle;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.commands.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.function.*;

public final class SeasonCommand {
    public interface World {
        CompoundTag read();
        void write(CompoundTag data);
        long time();
        void reply(String text);
    }
    public static void register(Commands commands) {
        bind(commands.getDispatcher(), Commands.hasPermission(Commands.LEVEL_GAMEMASTERS),
            source -> new World() {
                public CompoundTag read() { return source.getServer().getCommandStorage().get(Cycle.CONFIG).copy(); }
                public void write(CompoundTag data) { source.getServer().getCommandStorage().set(Cycle.CONFIG,data); }
                public long time() { return source.getServer().overworld().getDayTime(); }
                public void reply(String text) { source.sendSuccess(()->Component.literal(text),false); }
            });
    }
    record Range(int min,int max,int normal) {}
    static final Map<String,Range> numbers=new LinkedHashMap<>();
    static final List<String> flags=List.of("enabled","hud","damage","colors","resourcepack","particles","litter","drifts",
        "growthlock","snow","avalanche","roofs","shedding","freezing","thinice","thunderstorms",
        "blizzard","thaw","flooding","evaporation","wildfires","regrowth");
    static final List<String> directions=List.of("east","south","west","north","auto");
    static {
        numbers.put("days",new Range(1,365,7));
        numbers.put("radius",new Range(1,64,24));
        numbers.put("samples",new Range(1,192,48));
        numbers.put("cushion",new Range(1,4,3));
        numbers.put("rooflayers",new Range(2,8,8));
        numbers.put("slidegap",new Range(1,16,2));
        numbers.put("heatlight",new Range(1,16,10));
        numbers.put("cold",new Range(0,20,1));
        numbers.put("hunger",new Range(0,10,2));
        numbers.put("pondsize",new Range(1,128,24));
        numbers.put("snowchance",new Range(0,100,20));
        numbers.put("leafchance",new Range(0,100,20));
        numbers.put("drychance",new Range(0,100,5));
        numbers.put("sunchance",new Range(0,100,33));
        numbers.put("shadechance",new Range(0,100,4));
    }
    static boolean flag(CompoundTag t,String key) {
        return t.getBooleanOr(key,!key.equals("enabled") && !key.equals("blizzard"));
    }
    static int number(CompoundTag t,String key) {
        Range r=numbers.get(key);
        return Math.clamp(t.getIntOr(key,r.normal),r.min,r.max);
    }
    static String value(CompoundTag t,String key) {
        if(key.equals("wind")) return directions.get(Math.clamp(t.getIntOr(key,4),0,4));
        if(key.equals("season")) return t.getStringOr(key,"auto");
        return flags.contains(key)?Boolean.toString(flag(t,key)):Integer.toString(number(t,key));
    }
    static int tell(World w,String message) { w.reply(message); return 1; }
    static int change(World w,String key,Consumer<CompoundTag> edit) {
        CompoundTag tag=w.read().copy();
        edit.accept(tag);
        w.write(tag);
        return tell(w,key+" = "+value(tag,key)+(flag(tag,"enabled")?"":" (simulation disabled)"));
    }
    static int status(World w) {
        CompoundTag t=w.read();
        long time=w.time();
        int phase=Rules.phase(time,number(t,"days"),value(t,"season"));
        String wind=value(t,"wind");
        if(wind.equals("auto")) wind=directions.get(Math.floorMod(time/24000,4))+" (auto)";
        return tell(w,"Cycle "+(flag(t,"enabled")?"ON":"OFF")+" | "+Rules.NAMES[phase/16]+
            " ("+value(t,"season")+") | "+number(t,"days")+" days per season | wind "+wind+
            "\n/season help for controls");
    }
    static <S> LiteralArgumentBuilder<S> lit(String s) { return LiteralArgumentBuilder.literal(s); }
    public static <S> void bind(CommandDispatcher<S> dispatcher,Predicate<S> admin,Function<S,World> world) {
        var root=SeasonCommand.<S>lit("season").executes(c->status(world.apply(c.getSource())));
        root.then(SeasonCommand.<S>lit("status").executes(c->status(world.apply(c.getSource()))));
        root.then(SeasonCommand.<S>lit("help").executes(c->tell(world.apply(c.getSource()),
            "Everyone can use /season status. Operators can use enable, disable, set, days, wind, blizzard, resourcepack, config and reset confirm. Use Tab for choices.")));
        for(String action:List.of("enable","disable"))
            root.then(SeasonCommand.<S>lit(action).requires(admin).executes(c->change(world.apply(c.getSource()),
                "enabled",t->t.putBoolean("enabled",action.equals("enable")))));
        var set=SeasonCommand.<S>lit("set").requires(admin);
        for(String name:List.of("auto","fall","autumn","winter","spring","summer"))
            set.then(SeasonCommand.<S>lit(name).executes(c->change(world.apply(c.getSource()),"season",t->{
                t.putString("season",name.equals("autumn")?"fall":name);
                t.putBoolean("enabled",true);
            })));
        root.then(set);
        var wind=SeasonCommand.<S>lit("wind").requires(admin);
        for(String dir:directions)
            wind.then(SeasonCommand.<S>lit(dir).executes(c->change(world.apply(c.getSource()),"wind",t->{
                if(dir.equals("auto")) t.remove("wind"); else t.putInt("wind",directions.indexOf(dir));
            })));
        root.then(wind);
        var storm=SeasonCommand.<S>lit("blizzard").requires(admin);
        for(String mode:List.of("on","off","auto"))
            storm.then(SeasonCommand.<S>lit(mode).executes(c->{
                World w=world.apply(c.getSource());
                CompoundTag data=w.read().copy();
                data.putBoolean("blizzard",mode.equals("on"));
                data.putBoolean("thunderstorms",mode.equals("auto"));
                w.write(data);
                return tell(w,"Winter blizzards = "+mode);
            }));
        root.then(storm);
        var config=SeasonCommand.<S>lit("config").requires(admin).executes(c->{
            World w=world.apply(c.getSource());
            CompoundTag t=w.read();
            StringJoiner list=new StringJoiner("  ");
            for(String key:flags) list.add(key+"="+flag(t,key));
            for(String key:numbers.keySet()) list.add(key+"="+number(t,key));
            return tell(w,list.toString());
        });
        List<String> keys=new ArrayList<>(flags);
        keys.addAll(numbers.keySet());
        for(String key:keys) {
            Range r=numbers.get(key);
            var node=SeasonCommand.<S>lit(key).requires(admin).executes(c->{
                World w=world.apply(c.getSource());
                return tell(w,key+" = "+value(w.read(),key)+(r==null?" (true/false)":" ("+r.min+".."+r.max+")"));
            });
            if(r==null) node.then(RequiredArgumentBuilder.<S,Boolean>argument("value",BoolArgumentType.bool())
                .executes(c->change(world.apply(c.getSource()),key,t->t.putBoolean(key,BoolArgumentType.getBool(c,"value")))));
            else node.then(RequiredArgumentBuilder.<S,Integer>argument("value",IntegerArgumentType.integer(r.min,r.max))
                .executes(c->change(world.apply(c.getSource()),key,t->t.putInt(key,IntegerArgumentType.getInteger(c,"value")))));
            node.then(SeasonCommand.<S>lit("reset").executes(c->change(world.apply(c.getSource()),key,t->t.remove(key))));
            config.then(node);
            if(key.equals("resourcepack")||key.equals("days")||key.equals("hud")||key.equals("damage")) root.then(node);
        }
        root.then(config);
        root.then(SeasonCommand.<S>lit("reset").requires(admin).then(SeasonCommand.<S>lit("confirm").executes(c->{
            World w=world.apply(c.getSource());
            w.write(new CompoundTag());
            return tell(w,"Defaults restored. Cycle is off. Existing terrain changes remain.");
        })));
        dispatcher.register(root);
    }
}
