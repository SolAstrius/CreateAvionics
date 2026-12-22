package ink.astrius.create_avionics.mixin.simulated;

import dev.simulated_team.simulated.content.blocks.directional_gearshift.DirectionalGearshiftBlock;
import ink.astrius.create_avionics.compat.create.RedstoneHold;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A directional gearshift a script holds doesn't follow redstone, wrenched or not; see {@link RedstoneHold}. */
@Mixin(value = DirectionalGearshiftBlock.class, remap = false)
public abstract class DirectionalGearshiftBlockMixin {

    @Inject(method = "getPoweredState", at = @At("HEAD"), cancellable = true)
    private void createAvionics$hold(final Level level, final BlockState state, final BlockPos pos,
                                     final CallbackInfoReturnable<BlockState> cir) {
        if (RedstoneHold.held(level, pos)) {
            cir.setReturnValue(state);
        }
    }
}
