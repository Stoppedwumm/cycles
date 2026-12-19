package cycle;

import net.minecraft.SharedConstants;
import net.minecraft.commands.Commands;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.permissions.PermissionSet;

/** Exercise the real dedicated command tree without starting a world or opening a port. */
public final class DedicatedTest {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var context=Commands.createValidationContext(VanillaRegistries.createLookup());
        var commands=new Commands(Commands.CommandSelection.DEDICATED,context);
        SeasonCommand.register(commands);
        var dispatcher=commands.getDispatcher();
        var op=Commands.createCompilationContext(PermissionSet.ALL_PERMISSIONS);
        var guest=Commands.createCompilationContext(PermissionSet.NO_PERMISSIONS);
        for(String line:new String[]{"season enable","season set winter","season config cold 3","season reset confirm"}) {
            var parsed=dispatcher.parse(line,op);
            if(parsed.getReader().canRead() || parsed.getContext().getCommand()==null) throw new AssertionError(line);
            if(!dispatcher.parse(line,guest).getReader().canRead()) throw new AssertionError("Guest allowed "+line);
        }
        if(dispatcher.parse("season status",guest).getReader().canRead()) throw new AssertionError("Guest status");
        System.out.println("Dedicated Minecraft command tree and permissions passed");
    }
}
