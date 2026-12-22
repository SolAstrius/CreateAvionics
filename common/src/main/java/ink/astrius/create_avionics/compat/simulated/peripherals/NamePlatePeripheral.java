package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.nameplate.NameplateBlockEntity;

/**
 * A name plate, or a row of them that shows one name.
 *
 * @cc.module name_plate
 */
public class NamePlatePeripheral extends dev.simulated_team.simulated.compat.computercraft.peripherals.NamePlatePeripheral {

    public NamePlatePeripheral(final NameplateBlockEntity blockEntity) {
        super(blockEntity);
    }

    /**
     * Set the name. It takes effect on the next tick, on every plate of a row.
     *
     * @param newName The name to show.
     */
    @Override
    @LuaFunction(mainThread = true)
    public final void setName(final String newName) {
        super.setName(newName);
    }

    /**
     * Get the name.
     *
     * @return The name shown.
     */
    @Override
    @LuaFunction
    public final String getName() {
        return super.getName();
    }
}
