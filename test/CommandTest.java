package cycle;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;

public class CommandTest implements SeasonCommand.World {
    CompoundTag tag=new CompoundTag();
    String last="";
    boolean op;
    CommandDispatcher<CommandTest> dispatcher=new CommandDispatcher<>();
    public CompoundTag read() { return tag; }
    public void write(CompoundTag t) { tag=t; }
    public long time() { return 0; }
    public void reply(String s) { last=s; }
    void run(String line) throws Exception {
        int result=dispatcher.execute("season "+line,this);
        assert result==1:line;
    }
    void reject(String line) throws Exception {
        var before=tag.copy();
        try { run(line); throw new AssertionError(line); }
        catch(CommandSyntaxException expected) { assert before.equals(tag); }
    }
    public static void main(String[] args) throws Exception {
        var t=new CommandTest();
        SeasonCommand.bind(t.dispatcher,s->s.op,s->s);
        t.run("status"); assert t.last.contains("OFF");
        for(String line:new String[]{"enable","config enabled true","set winter","reset confirm","days 1","wind north","blizzard on","hud false","damage true"})
            t.reject(line);
        t.op=true;
        t.run("set autumn"); assert t.tag.getStringOr("season","").equals("fall");
        t.run("set winter"); assert SeasonCommand.flag(t.tag,"enabled");
        t.run("wind west"); assert t.tag.getIntOr("wind",-1)==2;
        t.run("wind auto"); assert !t.tag.contains("wind");
        t.run("blizzard off"); assert !SeasonCommand.flag(t.tag,"thunderstorms");
        t.run("blizzard auto"); assert SeasonCommand.flag(t.tag,"thunderstorms");
        t.run("blizzard on"); assert SeasonCommand.flag(t.tag,"blizzard");
        for(String key:SeasonCommand.flags) {
            t.run("config "+key+" false"); assert !SeasonCommand.flag(t.tag,key);
            t.run("config "+key+" true"); assert SeasonCommand.flag(t.tag,key);
            t.run("config "+key+" reset"); assert !t.tag.contains(key);
        }
        for(var e:SeasonCommand.numbers.entrySet()) {
            String key=e.getKey(),path="config "+key+" ";
            var r=e.getValue();
            t.reject(path+(r.min()-1)); t.reject(path+(r.max()+1));
            t.run(path+r.min()); assert SeasonCommand.number(t.tag,key)==r.min();
            t.run(path+r.max()); assert SeasonCommand.number(t.tag,key)==r.max();
            t.run(path+"reset"); assert SeasonCommand.number(t.tag,key)==r.normal();
        }
        t.run("days 12"); t.run("set auto"); t.run("disable");
        assert !SeasonCommand.flag(t.tag,"enabled") && SeasonCommand.number(t.tag,"days")==12;
        t.reject("reset"); t.run("reset confirm"); assert t.tag.isEmpty();
        System.out.println("Command permissions, modes, settings, ranges and reset passed");
    }
}
