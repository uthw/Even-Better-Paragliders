package uthw.bpaddon.integration;

import etcodehome.freeterraforged.data.worldgen.preset.settings.SpawnType;
import etcodehome.freeterraforged.world.worldgen.biome.FTFClimateSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Climate;
import uthw.bpaddon.BPAddonMain;
import uthw.bpaddon.config.BPAddonConfig;

import java.util.List;

/**
 * Injects temperate inland spawn rules into FreeTerraForged world creation and spawn finding.
 */
public final class FreeTerraForgedSpawnHelper {
    private static final Climate.Parameter FULL_RANGE = Climate.Parameter.span(-1.0F, 1.0F);
    private static final Climate.Parameter INLAND_CONTINENTALNESS = Climate.Parameter.span(-0.11F, 1.0F);
    private static final Climate.Parameter SURFACE_DEPTH = Climate.Parameter.point(0.0F);
    private static final Climate.Parameter NEGATIVE_WEIRDNESS = Climate.Parameter.span(-1.0F, -0.16F);
    private static final Climate.Parameter POSITIVE_WEIRDNESS = Climate.Parameter.span(0.16F, 1.0F);

    private FreeTerraForgedSpawnHelper() {
    }

    public static boolean shouldOverrideSpawn(SpawnType spawnType) {
        if (!BPAddonConfig.forceTemperateSpawn()) {
            return false;
        }
        return spawnType != SpawnType.USER_SELECTED || BPAddonConfig.overrideUserSelectedSpawn();
    }

    public static boolean isActiveFTFOverworld(Climate.Sampler sampler) {
        if (!((Object) sampler instanceof FTFClimateSampler ftfSampler)) {
            return false;
        }
        if (ftfSampler.getWorldgenPlan() == null) {
            return false;
        }
        FTFClimateSampler.SpawnSearch spawnSearch = ftfSampler.getSpawnSearch();
        return spawnSearch != null && shouldOverrideSpawn(spawnSearch.type());
    }

    public static Climate.Parameter getTemperateRange() {
        float rawMin = Mth.clamp((float) BPAddonConfig.temperateMinTemperature(), -1.0F, 1.0F);
        float rawMax = Mth.clamp((float) BPAddonConfig.temperateMaxTemperature(), -1.0F, 1.0F);
        return Climate.Parameter.span(Math.min(rawMin, rawMax), Math.max(rawMin, rawMax));
    }

    public static List<Climate.ParameterPoint> buildTemperateSpawnTarget() {
        Climate.Parameter temp = getTemperateRange();
        return List.of(
                new Climate.ParameterPoint(temp, FULL_RANGE, INLAND_CONTINENTALNESS, FULL_RANGE, SURFACE_DEPTH, NEGATIVE_WEIRDNESS, 0L),
                new Climate.ParameterPoint(temp, FULL_RANGE, INLAND_CONTINENTALNESS, FULL_RANGE, SURFACE_DEPTH, POSITIVE_WEIRDNESS, 0L)
        );
    }

    public static BlockPos findTemperateSpawnPosition(Climate.Sampler sampler, BlockPos searchCenter) {
        Climate.Parameter tempRange = getTemperateRange();
        List<Climate.ParameterPoint> points = buildTemperateSpawnTarget();
        int centerX = searchCenter.getX();
        int centerZ = searchCenter.getZ();

        Candidate best = evaluate(sampler, points, tempRange, centerX, centerZ, centerX, centerZ);
        if (best.tier() == 0) {
            BPAddonMain.LOGGER.info("FreeTerraForged temperate spawn selected at ({}, {}) from center ({}, {}) [tier=0]",
                    best.x(), best.z(), centerX, centerZ);
            return new BlockPos(best.x(), 0, best.z());
        }

        best = searchRings(sampler, points, tempRange, centerX, centerZ, best, 96, 2048, 96);
        if (best.tier() != 0) {
            best = searchRings(sampler, points, tempRange, centerX, centerZ, best, 2176, 8192, 128);
        }
        if (best.tier() != 0) {
            best = searchRings(sampler, points, tempRange, centerX, centerZ, best, 8448, 16384, 256);
        }

        // Refine locally around the best match to avoid edges and stay close to the search center.
        int baseX = best.x();
        int baseZ = best.z();
        for (int dx = -96; dx <= 96; dx += 16) {
            for (int dz = -96; dz <= 96; dz += 16) {
                Candidate candidate = evaluate(sampler, points, tempRange, centerX, centerZ, baseX + dx, baseZ + dz);
                if (isBetter(candidate, best)) {
                    best = candidate;
                }
            }
        }

        BPAddonMain.LOGGER.info("FreeTerraForged temperate spawn selected at ({}, {}) from center ({}, {}) [tier={}]",
                best.x(), best.z(), centerX, centerZ, best.tier());
        return new BlockPos(best.x(), 0, best.z());
    }

    private static Candidate searchRings(
            Climate.Sampler sampler,
            List<Climate.ParameterPoint> points,
            Climate.Parameter tempRange,
            int centerX,
            int centerZ,
            Candidate best,
            int startRadius,
            int maxRadius,
            int step
    ) {
        for (int radius = startRadius; radius <= maxRadius; radius += step) {
            double angleStep = (double) step / (double) radius;
            for (double angle = 0.0D; angle < Math.PI * 2.0D; angle += angleStep) {
                int x = centerX + (int) Math.round(Math.sin(angle) * radius);
                int z = centerZ + (int) Math.round(Math.cos(angle) * radius);
                Candidate candidate = evaluate(sampler, points, tempRange, centerX, centerZ, x, z);
                if (isBetter(candidate, best)) {
                    best = candidate;
                }
            }
            if (best.tier() == 0) {
                return best;
            }
        }
        return best;
    }

    private static Candidate evaluate(
            Climate.Sampler sampler,
            List<Climate.ParameterPoint> points,
            Climate.Parameter tempRange,
            int centerX,
            int centerZ,
            int x,
            int z
    ) {
        Climate.TargetPoint sampled = sampler.sample(QuartPos.fromBlock(x), 0, QuartPos.fromBlock(z));
        Climate.TargetPoint surface = new Climate.TargetPoint(
                sampled.temperature(),
                sampled.humidity(),
                sampled.continentalness(),
                sampled.erosion(),
                0L,
                sampled.weirdness()
        );

        long totalFitness = Long.MAX_VALUE;
        for (Climate.ParameterPoint point : points) {
            totalFitness = Math.min(totalFitness, computeFitness(point, surface));
        }

        long tempDist = tempRange.distance(sampled.temperature());
        long contDist = INLAND_CONTINENTALNESS.distance(sampled.continentalness());
        long coreFitness = tempDist * tempDist + contDist * contDist;

        int tier;
        if (totalFitness == 0L) {
            tier = 0;
        } else if (coreFitness == 0L) {
            tier = 1;
        } else {
            tier = 2;
        }

        long dx = (long) x - centerX;
        long dz = (long) z - centerZ;
        long distSq = dx * dx + dz * dz;
        return new Candidate(x, z, tier, coreFitness, totalFitness, distSq);
    }

    private static long computeFitness(Climate.ParameterPoint point, Climate.TargetPoint target) {
        return Mth.square(point.temperature().distance(target.temperature()))
                + Mth.square(point.humidity().distance(target.humidity()))
                + Mth.square(point.continentalness().distance(target.continentalness()))
                + Mth.square(point.erosion().distance(target.erosion()))
                + Mth.square(point.depth().distance(target.depth()))
                + Mth.square(point.weirdness().distance(target.weirdness()))
                + Mth.square(point.offset());
    }

    private static boolean isBetter(Candidate a, Candidate b) {
        if (a.tier() != b.tier()) {
            return a.tier() < b.tier();
        }
        if (a.tier() <= 1) {
            if (a.distSq() != b.distSq()) {
                return a.distSq() < b.distSq();
            }
            return a.totalFitness() < b.totalFitness();
        }
        if (a.coreFitness() != b.coreFitness()) {
            return a.coreFitness() < b.coreFitness();
        }
        if (a.totalFitness() != b.totalFitness()) {
            return a.totalFitness() < b.totalFitness();
        }
        return a.distSq() < b.distSq();
    }

    private record Candidate(int x, int z, int tier, long coreFitness, long totalFitness, long distSq) {
    }
}
