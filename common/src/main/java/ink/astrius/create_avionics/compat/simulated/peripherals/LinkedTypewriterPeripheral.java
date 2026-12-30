package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterBlockEntity;
import ink.astrius.create_avionics.api.simulated.LinkedTypewriterExt;
import org.jetbrains.annotations.Nullable;


/**
 * A typewriter that sends keypresses to attached computers as events:
 * <ul>
 *   <li>{@code key}: {@code key} (number, GLFW key code), {@code held} (boolean, whether the key is
 *       still held)</li>
 *   <li>{@code key_up}: {@code key} (number, GLFW key code)</li>
 * </ul>
 *
 * @cc.module linked_typewriter
 */
public class LinkedTypewriterPeripheral extends dev.simulated_team.simulated.compat.computercraft.peripherals.LinkedTypewriterPeripheral {

    public LinkedTypewriterPeripheral(final LinkedTypewriterBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public boolean equals(final @Nullable IPeripheral other) {
        return other instanceof final LinkedTypewriterPeripheral o && o.blockEntity == this.blockEntity; // see SimPeripheral
    }

    @Override
    public String getType() {
        return "linked_typewriter";
    }

    @Override
    public void attach(IComputerAccess computer) {
        ((LinkedTypewriterExt) this.blockEntity).getComputerHandler().add(computer);
    }

    @Override
    public void detach(IComputerAccess computer) {
        ((LinkedTypewriterExt) this.blockEntity).getComputerHandler().remove(computer);
    }
}
