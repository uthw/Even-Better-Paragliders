package uthw.bpaddon.mixin;

import etcodehome.freeterraforged.world.worldgen.biome.FTFClimateSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uthw.bpaddon.integration.FreeTerraForgedSpawnHelper;

import java.util.List;

@Mixin(value = Climate.class, priority = 900)
public class MixinFTFClimateSpawnFinder {
    @Inject(method = "findSpawnPosition", at = @At("HEAD"), cancellable = true)
    private static void bpaddon$findTemperateFTFSpawn(
            List<Climate.ParameterPoint> list,
            Climate.Sampler sampler,
            CallbackInfoReturnable<BlockPos> cir
    ) {
        if (FreeTerraForgedSpawnHelper.isActiveFTFOverworld(sampler)) {
            FTFClimateSampler ftfSampler = (FTFClimateSampler) (Object) sampler;
            cir.setReturnValue(FreeTerraForgedSpawnHelper.findTemperateSpawnPosition(
                    sampler,
                    ftfSampler.getSpawnSearch().center()
            ));
        }
    }
}
