package uthw.bpaddon.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;
import java.util.function.Predicate;

/**
 * In Caverns and Chasms, rats update their pack every tick, which causes minor performance issues.
 * This makes the scan happen once per second instead. It saves around 0.6% of the server thread from my testing in a large modpack.
 */
@Pseudo
@Mixin(targets = "com.teamabnormals.caverns_and_chasms.common.entity.animal.rat.Rat", remap = false)
public abstract class MixinRat {

    @Shadow(remap = false)
    private List<?> pack;

    @SuppressWarnings("unchecked")
    @Redirect(
            method = "m_8107_", // Corresponds to Rat.aiStep
            at = @At(
                    value = "INVOKE",
                    remap = false,
                    // Corresponds to Level.getEntitiesOfClass
                    target = "Lnet/minecraft/world/level/Level;m_6443_(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"
            )
    )
    private <T extends Entity> List<T> bpaddon$throttlePackScan(Level level, Class<T> type, AABB box, Predicate<? super T> filter) {
        Entity self = (Entity) (Object) this;
        if ((self.tickCount + self.getId()) % 20 == 0) {
            return level.getEntitiesOfClass(type, box, filter);
        }
        return (List<T>) this.pack; // Return the cached pack list if it's not time to scan
    }
}