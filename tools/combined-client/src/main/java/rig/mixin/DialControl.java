package rig.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rig.Benchmark;

/** Test fixture only. Keep the same machines, housings and synchronization
 * while isolating the cost of the dynamic gauge layer on the benchmark wall. */
@Mixin(targets = "com.nstut.machinometry.api.ProbeRenderer", remap = false)
abstract class DialControl {
    @Inject(method = "shouldRender(Lcom/nstut/machinometry/api/ProbeData;Lnet/minecraft/world/phys/Vec3;)Z",
            at = @At("HEAD"), cancellable = true)
    private void inspectionRigHidePointers(CallbackInfoReturnable<Boolean> callback) {
        if (Benchmark.hidePointers) callback.setReturnValue(false);
    }
}
