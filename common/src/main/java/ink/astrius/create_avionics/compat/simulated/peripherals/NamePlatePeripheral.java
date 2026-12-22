package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.nameplate.NameplateBlockEntity;

/**
 * A name plate, or a row of them that shows one name.
 *
 * @cc.module name_plate
 */
public class NamePlatePeripheral extends SimPeripheral<NameplateBlockEntity> {

    /** It names the ship too, and a name too long for a packet disconnects everyone it is sent to. */
    private static final int MAX_LENGTH = 64;

    public NamePlatePeripheral(final NameplateBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "name_plate";
    }

    /**
     * Set the name. It takes effect on the next tick, on every plate of a row.
     *
     * @param newName The name to show, at most 64 characters.
     * @throws LuaException If it is longer.
     */
    @LuaFunction(mainThread = true)
    public final void setName(final String newName) throws LuaException {
        if (newName.length() > MAX_LENGTH) {
            throw new LuaException("name is too long (" + newName.length() + " characters, at most " + MAX_LENGTH + ")");
        }
        this.blockEntity.setName(newName, true, null);
    }

    /**
     * Get the name.
     *
     * @return The name shown.
     */
    @LuaFunction
    public final String getName() {
        return this.blockEntity.getName();
    }
}
