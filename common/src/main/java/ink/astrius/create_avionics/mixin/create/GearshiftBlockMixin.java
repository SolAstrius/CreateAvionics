package ink.astrius.create_avionics.mixin.create;

import com.simibubi.create.content.kinetics.transmission.ClutchBlock;
import com.simibubi.create.content.kinetics.transmission.GearshiftBlock;
import ink.astrius.create_avionics.compat.create.RedstoneHold;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A clutch or gearshift a script holds doesn't follow redstone; see {@link RedstoneHold}. */
@Mixin(value = {GearshiftBlock.class, ClutchBlock.class}, remap = false)
public abstract class GearshiftBlockMixin {

    @Inject(method = "neighborChanged", at = @At("HEAD"), cancellable = true)
    private void createAvionics$hold(final BlockState state, final Level level, final BlockPos pos, final Block block,
                                     final BlockPos from, final boolean moving, final CallbackInfo ci) {
        if (!level.isClientSide() && RedstoneHold.held(level, pos)) {
            ci.cancel();
        }
    }
}
