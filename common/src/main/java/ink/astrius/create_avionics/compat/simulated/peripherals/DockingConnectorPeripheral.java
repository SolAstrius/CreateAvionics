package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dev.simulated_team.simulated.content.blocks.docking_connector.DockingConnectorBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;
import org.jetbrains.annotations.Nullable;

/**
 * A docking connector.
 *
 * @cc.module docking_connector
 */
public class DockingConnectorPeripheral extends dev.simulated_team.simulated.compat.computercraft.peripherals.DockingConnectorPeripheral {

    public DockingConnectorPeripheral(final DockingConnectorBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public boolean equals(final @Nullable IPeripheral other) {
        return other instanceof final DockingConnectorPeripheral o && o.blockEntity == this.blockEntity; // see SimPeripheral
    }

    /**
     * The name of the ship this connector is docked to, or {@code ""} if undocked or the other ship
     * has no name.
     */
    @Override
    @LuaFunction
    public final String getConnectedName() {
        return TickFrame.read(this.blockEntity, "getConnectedName", () -> super.getConnectedName());
    }
}
