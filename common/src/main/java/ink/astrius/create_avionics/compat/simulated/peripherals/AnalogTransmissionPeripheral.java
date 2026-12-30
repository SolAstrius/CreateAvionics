package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.analog_transmission.AnalogTransmissionBlock;
import dev.simulated_team.simulated.content.blocks.analog_transmission.AnalogTransmissionBlockEntity;
import ink.astrius.create_avionics.api.simulated.AnalogTransmissionExt;
import ink.astrius.create_avionics.compat.TickFrame;
import net.minecraft.util.Mth;

/**
 * A variable-ratio gearbox controlled by a 0 to 15 signal. It follows redstone until you call
 * {@code setSignal}, then holds that setting until {@code releaseSignal}.
 *
 * @cc.module analog_transmission
 */
public class AnalogTransmissionPeripheral extends SimKineticPeripheral<AnalogTransmissionBlockEntity> {

    public AnalogTransmissionPeripheral(final AnalogTransmissionBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "analog_transmission";
    }

    // --- Control ---

    private AnalogTransmissionExt ext() {
        return (AnalogTransmissionExt) this.blockEntity;
    }

    /**
     * The signal driving the transmission ratio, from 0 to 15.
     */
    @LuaFunction
    public final int getSignal() {
        return this.ext().getSignal();
    }

    /**
     * Set the transmission signal and hold it against redstone until {@code releaseSignal}. Calling
     * {@code setSignal(getSignal())} locks the current ratio without changing it.
     * <p>
     * Every change stops everything behind it for a moment and starts it again. Do that more than
     * about twice a second for long and Create breaks the blocks.
     *
     * @param signal Clamped to 0..15.
     */
    @LuaFunction(mainThread = true)
    public final void setSignal(final int signal) {
        this.ext().setExternallyControlled(true);
        this.ext().applySignal(Mth.clamp(signal, 0, 15));
    }

    /**
     * Hand control back to redstone.
     */
    @LuaFunction(mainThread = true)
    public final void releaseSignal() {
        this.ext().setExternallyControlled(false);
    }

    /**
     * True if a script holds the signal with {@code setSignal}, {@code false} if it follows
     * redstone.
     */
    @LuaFunction
    public final boolean isExternallyControlled() {
        return this.ext().isExternallyControlled();
    }

    // --- Rotation state ---

    /**
     * The output-to-input speed ratio.
     */
    @LuaFunction
    public final double getRotationModifier() {
        return this.blockEntity.getRotationModifier();
    }

    /**
     * The output shaft speed.
     */
    @LuaFunction
    public final double getOutputSpeed() {
        return TickFrame.read(this.blockEntity, "getOutputSpeed", () -> this.blockEntity.getExtraKinetics().getSpeed());
    }

    /**
     * The output shaft's target speed.
     */
    @LuaFunction
    public final double getOutputTheoreticalSpeed() {
        return TickFrame.read(this.blockEntity, "getOutputTheoreticalSpeed", () -> this.blockEntity.getExtraKinetics().getTheoreticalSpeed());
    }

    // --- Stress ---

    /**
     * Stress impact of the output side per RPM of {@link #getOutputSpeed}.
     */
    @LuaFunction
    public final double getOutputStressImpact() {
        return TickFrame.read(this.blockEntity, "getOutputStressImpact", () -> this.blockEntity.getExtraKinetics().calculateStressApplied());
    }

    // --- Health ---

    /**
     * True if the transmission is oversaturated.
     */
    @LuaFunction
    public final boolean isOversaturated() {
        return this.ext().isOversaturated();
    }

    // --- Orientation ---

    /**
     * The shaft axis: {@code "x"}, {@code "y"}, or {@code "z"}.
     */
    @LuaFunction
    public final String getAxis() {
        return this.blockEntity.getBlockState().getValue(AnalogTransmissionBlock.AXIS).getSerializedName();
    }
}
