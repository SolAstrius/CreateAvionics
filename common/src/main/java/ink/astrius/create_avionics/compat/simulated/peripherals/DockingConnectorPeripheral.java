package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.docking_connector.DockingConnectorBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;

/**
 * A docking connector.
 *
 * @cc.module docking_connector
 */
public class DockingConnectorPeripheral extends dev.simulated_team.simulated.compat.computercraft.peripherals.DockingConnectorPeripheral {

    public DockingConnectorPeripheral(final DockingConnectorBlockEntity blockEntity) {
        super(blockEntity);
    }

    /**
     * Get the name of the ship it is docked to.
     *
     * @return The name, or an empty string if it isn't docked or the other side has none.
     */
    @Override
    @LuaFunction
    public final String getConnectedName() {
        return TickFrame.read(this.blockEntity, "getConnectedName", () -> super.getConnectedName());
    }
}
