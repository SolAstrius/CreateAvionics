/*
 * Portions of this file are derived from Create
 * (com.simibubi.create.compat.computercraft.implementation.peripherals.SpeedControllerPeripheral),
 * licensed under the MIT License.
 *
 * MIT License
 *
 * Copyright (c) The Create Team / The Creators of Create
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.kinetics.speedController.SpeedControllerBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dan200.computercraft.api.lua.LuaFunction;
import org.jetbrains.annotations.NotNull;

/**
 * Create's rotation speed controller, with the Avionics kinetic methods added. Its {@code getKind}
 * is {@code "split_shaft"}, and blocks driven by it report its {@code getSelfId} as their
 * {@code getSubnetworkAnchorId}.
 *
 * @cc.module Create_RotationSpeedController
 */
public class SpeedControllerPeripheral extends KineticPeripheral<SpeedControllerBlockEntity> {

    private final ScrollValueBehaviour targetSpeed;

    public SpeedControllerPeripheral(final SpeedControllerBlockEntity blockEntity, final ScrollValueBehaviour targetSpeed) {
        super(blockEntity);
        this.targetSpeed = targetSpeed;
    }

    @NotNull
    @Override
    public String getType() {
        return "Create_RotationSpeedController";
    }

    /**
     * Set the target output speed in RPM, clamped to -256..256. The sign sets the direction.
     * <p>
     * Every change stops everything behind it for a moment and starts it again. Do that more than
     * about twice a second for long and Create breaks the blocks.
     *
     * @param speed
     */
    @LuaFunction(mainThread = true)
    public final void setTargetSpeed(int speed) {
        this.targetSpeed.setValue(speed);
    }

    /**
     * The target output speed in RPM, as set by {@link #setTargetSpeed} or on the block. Use
     * {@code getSpeed} for the actual shaft speed.
     */
    @LuaFunction
    public final double getTargetSpeed() {
        return this.targetSpeed.getValue();
    }
}
