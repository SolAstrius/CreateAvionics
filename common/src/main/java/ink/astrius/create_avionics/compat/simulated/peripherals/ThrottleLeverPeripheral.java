package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlock;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlockEntity;
import net.minecraft.util.Mth;

/**
 * A 16-step lever. Its state is the redstone strength it puts out, before any inversion on the
 * block.
 *
 * @cc.module throttle_lever
 */
public class ThrottleLeverPeripheral extends SimPeripheral<ThrottleLeverBlockEntity> {

    public ThrottleLeverPeripheral(final ThrottleLeverBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "throttle_lever";
    }

    /**
     * The lever's position, from 0 to 15.
     */
    @LuaFunction
    public final int getState() {
        return this.blockEntity.getState();
    }

    /**
     * Move the lever to a new position. A player can still move it by hand afterwards.
     *
     * @param signal Position from 0 to 15 (clamped).
     */
    @LuaFunction(mainThread = true)
    public final void setSignal(final int signal) {
        final int state = Mth.clamp(signal, 0, 15);
        // Simulated takes the place of the handle here, which an inverted lever turns round
        this.blockEntity.setSignal(this.blockEntity.getBlockState().getValue(ThrottleLeverBlock.INVERTED) ? 15 - state : state);
    }
}
