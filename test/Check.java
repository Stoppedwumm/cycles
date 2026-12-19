import java.util.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public class Check {
    static Map<String,ClassNode> classes=new HashMap<>();
    static ZipFile game;
    static ClassNode read(ZipFile jar,String file) throws Exception {
        ClassNode node=new ClassNode();
        new ClassReader(jar.getInputStream(jar.getEntry(file))).accept(node,0);
        return node;
    }
    static ClassNode find(String owner) {
        if(owner==null || game.getEntry(owner+".class")==null) return null;
        try {
            if(!classes.containsKey(owner)) classes.put(owner,read(game,owner+".class"));
            return classes.get(owner);
        } catch(Exception e) {throw new RuntimeException(e);}
    }
    static boolean exists(String owner,String name,String desc) {
        ClassNode c=find(owner);
        if(c==null)return false;
        for(MethodNode m:c.methods)if(m.name.equals(name)&&m.desc.equals(desc))return true;
        for(FieldNode f:c.fields)if(f.name.equals(name)&&f.desc.equals(desc))return true;
        for(String i:c.interfaces)if(exists(i,name,desc))return true;
        return exists(c.superName,name,desc);
    }
    static Object value(AnnotationNode a,String key) {return a.values.get(a.values.indexOf(key)+1);}
    public static void main(String[] args)throws Exception {
        game=new ZipFile(args[0]);
        ZipFile mod=new ZipFile(args[1]);
        int hooks=0,refs=0;
        for(var e:Collections.list(mod.entries())) {
            if(!e.getName().endsWith(".class"))continue;
            ClassNode c=read(mod,e.getName());
            ClassNode target=null;
            if(c.name.startsWith("cycle/mixin/")) {
                var a=c.invisibleAnnotations.stream().filter(x->x.desc.endsWith("/Mixin;")).findFirst().get();
                target=Objects.requireNonNull(find(((Type)((List<?>)value(a,"value")).getFirst()).getInternalName()));
            }
            for(MethodNode m:c.methods) {
                if(target!=null && m.visibleAnnotations!=null)for(var a:m.visibleAnnotations) {
                    if(!a.desc.contains("/injection/"))continue;
                    for(Object n:(List<?>)value(a,"method")) {
                        if(target.methods.stream().filter(x->x.name.equals(n)).count()!=1)
                            throw new Error(target.name+"."+n);
                        hooks++;
                    }
                }
                for(var ins:m.instructions) {
                    String owner,name,desc;
                    if(ins instanceof MethodInsnNode x){owner=x.owner;name=x.name;desc=x.desc;}
                    else if(ins instanceof FieldInsnNode x){owner=x.owner;name=x.name;desc=x.desc;}
                    else continue;
                    if(!owner.startsWith("net/minecraft/"))continue;
                    if(!exists(owner,name,desc))throw new Error(owner+"."+name+desc);
                    refs++;
                }
            }
        }
        if(hooks!=(args.length>2 ? 10 : 13))throw new Error("Hook count "+hooks);
        System.out.println("Verified "+hooks+" injection targets and "+refs+" game references");
    }
}
