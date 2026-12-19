package ink.astrius.create_avionics.content.controller;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.shared.peripheral.modem.ModemState;
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemLocalPeripheral;
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemPeripheral;
import net.minecraft.world.phys.Vec3;

/**
 * The avionics controller: the ship's own full-block wired modem, plus its transponder. A computer
 * placed against the controller, or cabled to it, reaches every peripheral on the ship through
 * {@code peripheral.getNames()}, and has the usual wired modem methods ({@code getNamesRemote},
 * {@code callRemote}, {@code open}, {@code transmit}...) on the controller itself.
 * <p>
 * The transponder is the ship's: switching any controller switches every controller on that ship.
 * While it is on, a radar that hits this ship reads its name; while it is off, the ship shows up
 * as an unidentified contact.
 *
 * @cc.module avionics_controller
 */
public class AvionicsControllerPeripheral extends WiredModemPeripheral {

    private final AvionicsControllerBlockEntity blockEntity;

    public AvionicsControllerPeripheral(final AvionicsControllerBlockEntity blockEntity) {
        // The controller shares no block of its own, so its local peripheral is always empty
        super(new ModemState(), blockEntity.bridge(), new WiredModemLocalPeripheral(side -> null), blockEntity);
        this.blockEntity = blockEntity;
    }

    @Override
    public String getType() {
        return "avionics_controller";
    }

    @Override
    public Vec3 getPosition() {
        return Vec3.atCenterOf(this.blockEntity.getBlockPos());
    }

    /**
     * The publishing controller is also on the network as {@link ShipBridge#CONTROLLER_NAME}. A
     * computer that reaches it that way is already on the network, so it gets the transponder
     * only, not a second copy of every ship peripheral through it.
     */
    @Override
    public void attach(final IComputerAccess computer) {
        if (!ShipBridge.CONTROLLER_NAME.equals(computer.getAttachmentName())) {
            super.attach(computer);
        }
    }

    @Override
    public void detach(final IComputerAccess computer) {
        if (!ShipBridge.CONTROLLER_NAME.equals(computer.getAttachmentName())) {
            super.detach(computer);
        }
    }

    /**
     * Check whether the ship's transponder is on.
     *
     * @return True if it is transmitting.
     */
    @LuaFunction
    public final boolean isTransponderOn() {
        return this.blockEntity.transponderOn();
    }

    /**
     * Switch the ship's transponder on or off.
     *
     * @param on True to transmit, false for radio silence.
     */
    @LuaFunction(mainThread = true)
    public final void setTransponder(final boolean on) {
        this.blockEntity.setShipTransponder(on);
    }
}
