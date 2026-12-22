package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.redstone.modulating_receiver.ModulatingLinkedReceiverBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;

/**
 * A modulating redstone link receiver.
 *
 * @cc.module modulating_link
 */
public class ModulatingLinkPeripheral extends dev.simulated_team.simulated.compat.computercraft.peripherals.ModulatingLinkPeripheral {

    public ModulatingLinkPeripheral(final ModulatingLinkedReceiverBlockEntity blockEntity) {
        super(blockEntity);
    }

    /**
     * Get the distance to the closest transmitter it hears.
     *
     * @return The distance in blocks.
     */
    @Override
    @LuaFunction
    public final double getClosestDistance() {
        return TickFrame.read(this.blockEntity, "getClosestDistance", () -> super.getClosestDistance());
    }
}
