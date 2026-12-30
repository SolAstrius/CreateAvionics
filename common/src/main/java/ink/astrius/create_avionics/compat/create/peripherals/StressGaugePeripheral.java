/*
 * Portions of this file are derived from Create
 * (com.simibubi.create.compat.computercraft.implementation.peripherals.StressGaugePeripheral),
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

import com.simibubi.create.compat.computercraft.events.ComputerEvent;
import com.simibubi.create.compat.computercraft.events.KineticsChangeEvent;
import com.simibubi.create.content.kinetics.gauge.StressGaugeBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.compat.TickFrame;
import org.jetbrains.annotations.NotNull;

/**
 * Create's stressometer, with the Avionics kinetic methods added ({@code getKind} is
 * {@code "passthrough"}). Fires Create's {@code overstressed} and {@code stress_change} events.
 *
 * @cc.module Create_Stressometer
 */
public class StressGaugePeripheral extends KineticPeripheral<StressGaugeBlockEntity> {

    public StressGaugePeripheral(final StressGaugeBlockEntity blockEntity) {
        super(blockEntity);
    }

    @NotNull
    @Override
    public String getType() {
        return "Create_Stressometer";
    }

    /**
     * Total stress drawn by the whole kinetic network. {@code getStressImpact} only reports a
     * single block's draw, which is 0 on a gauge.
     */
    @LuaFunction
    public final double getStress() {
        return TickFrame.read(this.blockEntity, "getStress", () -> this.blockEntity.getNetworkStress());
    }

    /**
     * Total stress capacity of the whole kinetic network. {@code getStressContribution} only
     * reports a single block's capacity, which is 0 on a gauge.
     */
    @LuaFunction
    public final double getStressCapacity() {
        return TickFrame.read(this.blockEntity, "getStressCapacity", () -> this.blockEntity.getNetworkCapacity());
    }

    @Override
    public void prepareComputerEvent(@NotNull final ComputerEvent event) {
        if (event instanceof final KineticsChangeEvent kce) {
            if (kce.overStressed)
                queueEvent("overstressed");
            else
                queueEvent("stress_change", kce.stress, kce.capacity);
        }
    }
}
