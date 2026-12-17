package uthw.bpaddon.mixin;

import etcodehome.freeterraforged.world.worldgen.biome.FTFClimateSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uthw.bpaddon.integration.FreeTerraForgedSpawnHelper;

import java.util.List;

@Mixin(value = Climate.Sampler.class, priority = 900)
public class MixinFTFClimateSamplerSpawn {
    @Shadow
    @Final
    private List<Climate.ParameterPoint> spawnTarget;

    @Inject(method = "findSpawnPosition", at = @At("HEAD"), cancellable = true)
    private void bpaddon$handleEmptyFTFSpawnTarget(CallbackInfoReturnable<BlockPos> cir) {
        if (this.spawnTarget.isEmpty()) {
            Climate.Sampler self = (Climate.Sampler) (Object) this;
            if (FreeTerraForgedSpawnHelper.isActiveFTFOverworld(self)) {
                FTFClimateSampler ftfSampler = (FTFClimateSampler) (Object) self;
                cir.setReturnValue(FreeTerraForgedSpawnHelper.findTemperateSpawnPosition(
                        self,
                        ftfSampler.getSpawnSearch().center()
                ));
            }
        }
    }
}
