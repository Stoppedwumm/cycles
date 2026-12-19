package cycle.mixin;

import cycle.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Minecraft.class)
abstract class ClientClock {
    @Inject(method="tick",at=@At("TAIL"))
    private void cycle$sync(CallbackInfo ci) {
        Minecraft mc=(Minecraft)(Object)this;
        int next=-1;
        if(mc.level!=null && mc.level.dimension()==net.minecraft.world.level.Level.OVERWORLD) {
            var team=mc.level.getScoreboard().getPlayerTeam(Cycle.TEAM);
            if(team!=null) try { next=Integer.parseInt(team.getPlayerPrefix().getString()); }
            catch(NumberFormatException ignored) {}
        }
        if(Palette.phase!=next) {
            Palette.phase=next;
            if(mc.level!=null) mc.levelRenderer.allChanged();
        }
    }
}

@Mixin(BiomeColors.class)
abstract class Colors {
    @Inject(method="getAverageGrassColor",at=@At("RETURN"),cancellable=true)
    private static void cycle$grass(BlockAndTintGetter w,BlockPos p,CallbackInfoReturnable<Integer> ci) {
        if(p!=null && Palette.phase>=48) ci.setReturnValue(Rules.color(Palette.phase,p.getY(),true,ci.getReturnValue()));
    }
    @Inject(method="getAverageFoliageColor",at=@At("RETURN"),cancellable=true)
    private static void cycle$leaves(BlockAndTintGetter w,BlockPos p,CallbackInfoReturnable<Integer> ci) {
        if(p!=null && Palette.phase>=0) ci.setReturnValue(Rules.color(Palette.phase,p.getY(),false,ci.getReturnValue()));
    }
}
