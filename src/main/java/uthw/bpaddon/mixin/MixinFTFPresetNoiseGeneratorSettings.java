package uthw.bpaddon.mixin;

import etcodehome.freeterraforged.data.worldgen.preset.PresetNoiseGeneratorSettings;
import etcodehome.freeterraforged.data.worldgen.preset.settings.SpawnType;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import uthw.bpaddon.integration.FreeTerraForgedSpawnHelper;

import java.util.List;

@Mixin(PresetNoiseGeneratorSettings.class)
public class MixinFTFPresetNoiseGeneratorSettings {
    @Redirect(
            method = "bootstrap",
            at = @At(
                    value = "INVOKE",
                    target = "Letcodehome/freeterraforged/data/worldgen/preset/settings/SpawnType;getParameterPoints()Ljava/util/List;"
            ),
            remap = false
    )
    private static List<Climate.ParameterPoint> bpaddon$injectTemperateSpawnTarget(SpawnType spawnType) {
        if (FreeTerraForgedSpawnHelper.shouldOverrideSpawn(spawnType)) {
            return FreeTerraForgedSpawnHelper.buildTemperateSpawnTarget();
        }
        return spawnType.getParameterPoints();
    }
}
