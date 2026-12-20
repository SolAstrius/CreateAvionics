package ink.astrius.create_avionics.mixin.create;

import com.simibubi.create.compat.computercraft.AbstractComputerBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import ink.astrius.create_avionics.api.create.ExternallyControlled;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * For a block that follows redstone until a script takes control ({@link ExternallyControlled}),
 * a computer counts as attached only while it has control. Blocks that give up redstone as soon as
 * any computer is attached then keep answering to redstone on a bridged ship. Every other block
 * keeps Create's behaviour.
 */
@Mixin(value = AbstractComputerBehaviour.class, remap = false)
public abstract class AbstractComputerBehaviourMixin {

    @Inject(method = "hasAttachedComputer", at = @At("HEAD"), cancellable = true)
    private void createAvionics$onlyWhenControlled(final CallbackInfoReturnable<Boolean> cir) {
        if (((BlockEntityBehaviour) (Object) this).blockEntity instanceof final ExternallyControlled block
                && !block.createAvionics$isExternallyControlled()) {
            cir.setReturnValue(false);
        }
    }
}
