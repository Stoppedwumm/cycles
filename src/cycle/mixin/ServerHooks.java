package cycle.mixin;

import cycle.Cycle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(ServerLevel.class)
abstract class ServerClock {
    @Inject(method="tick",at=@At("HEAD"))
    private void cycle$clock(CallbackInfo ci) {
        ServerLevel level=(ServerLevel)(Object)this;
        if(level.dimension()==Level.OVERWORLD) Cycle.tick(level);
    }
}

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class Growth {
    @Inject(method="randomTick",at=@At("HEAD"),cancellable=true)
    private void cycle$growth(ServerLevel w,BlockPos p,RandomSource random,CallbackInfo ci) {
        if(!Cycle.winter(w) || !Cycle.feature(w,"growthlock")) return;
        BlockState s=(BlockState)(Object)this;
        Block b=s.getBlock();
        if(s.is(BlockTags.CROPS)||s.is(BlockTags.SAPLINGS)||b instanceof BonemealableBlock
            || b instanceof CactusBlock || b instanceof SugarCaneBlock || b instanceof GrowingPlantHeadBlock
            || b instanceof NetherWartBlock || b instanceof CocoaBlock || b instanceof VineBlock)
            ci.cancel();
    }
}

@Mixin(BoneMealItem.class)
abstract class BoneMeal {
    @Inject(method="growCrop",at=@At("HEAD"),cancellable=true)
    private static void cycle$crop(ItemStack item,Level w,BlockPos p,CallbackInfoReturnable<Boolean> ci) {
        if(Cycle.winter(w) && Cycle.feature(w,"growthlock")) ci.setReturnValue(false);
    }
    @Inject(method="growWaterPlant",at=@At("HEAD"),cancellable=true)
    private static void cycle$water(ItemStack item,Level w,BlockPos p,net.minecraft.core.Direction d,CallbackInfoReturnable<Boolean> ci) {
        if(Cycle.winter(w) && Cycle.feature(w,"growthlock")) ci.setReturnValue(false);
    }
}

@Mixin(Player.class)
abstract class PlayerWeather {
    @ModifyVariable(method="causeFoodExhaustion",at=@At("HEAD"),argsOnly=true)
    private float cycle$hunger(float value) {
        return (Object)this instanceof ServerPlayer p && Cycle.exposed(p) ? Cycle.setting(p.level(),"hunger")*value : value;
    }
    @Inject(method="causeFallDamage",at=@At("HEAD"),cancellable=true)
    private void cycle$fall(CallbackInfoReturnable<Boolean> ci) {
        Player p=(Player)(Object)this;
        if(!Cycle.active(p.level())) return;
        BlockState b=p.level().getBlockState(p.blockPosition());
        if(b.is(Blocks.LEAF_LITTER) && b.getValue(BlockStateProperties.SEGMENT_AMOUNT)>=Cycle.setting(p.level(),"cushion"))
            ci.setReturnValue(false);
    }
}

@Mixin(FrostedIceBlock.class)
abstract class Ice {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void cycle$ice(BlockState s,ServerLevel w,BlockPos p,RandomSource random,CallbackInfo ci) {
        if(Cycle.winter(w) && Cycle.feature(w,"freezing")) {
            w.scheduleTick(p,Blocks.FROSTED_ICE,100);
            ci.cancel();
        }
    }
}

@Mixin(LightningBolt.class)
abstract class Strike {
    @Inject(method="tick",at=@At("HEAD"))
    private void cycle$hit(CallbackInfo ci) {
        LightningBolt bolt=(LightningBolt)(Object)this;
        if(bolt.tickCount==1 && bolt.level() instanceof ServerLevel w) Cycle.lightning(w,bolt.blockPosition());
    }
}

@Mixin(ServerLevel.class)
abstract class Precipitation {
    @Inject(method="tickPrecipitation",at=@At("HEAD"),cancellable=true)
    private void cycle$weather(CallbackInfo ci) {
        ServerLevel level=(ServerLevel)(Object)this;
        if(Cycle.winter(level) && (Cycle.feature(level,"snow") || Cycle.feature(level,"freezing"))) ci.cancel();
    }
}

@Mixin(net.minecraft.commands.Commands.class)
abstract class CommandHook {
    @Inject(method="<init>",at=@At("RETURN"))
    private void cycle$commands(CallbackInfo ci) {
        cycle.SeasonCommand.register((net.minecraft.commands.Commands)(Object)this);
    }
}
