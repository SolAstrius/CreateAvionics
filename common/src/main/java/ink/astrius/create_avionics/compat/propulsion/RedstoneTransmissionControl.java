package ink.astrius.create_avionics.compat.propulsion;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import ink.astrius.create_avionics.api.create.ExternallyControlled;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Adds redstone release control to Create Propulsion's redstone transmission peripheral
 * ({@code getShiftLevel}, {@code setShiftLevel}, {@code getTransmissionMode},
 * {@code setTransmissionMode}).
 * <p>
 * The transmission follows redstone until a script calls {@code setShiftLevel}, then holds that
 * shift level until {@link #releaseSignal}. Without this, Propulsion stops reading redstone as soon
 * as any computer is attached, which on a bridged ship is every computer on the ship.
 *
 * @cc.module redstone_transmission
 */
public final class RedstoneTransmissionControl implements IPeripheral {

    private final BlockEntity blockEntity;

    private RedstoneTransmissionControl(final BlockEntity blockEntity) {
        this.blockEntity = blockEntity;
    }

    /** For {@code PeripheralExtensions}: this, for a redstone transmission; null for any other block. */
    static @Nullable IPeripheral of(final BlockEntity blockEntity) {
        return blockEntity instanceof ExternallyControlled ? new RedstoneTransmissionControl(blockEntity) : null;
    }

    private ExternallyControlled block() {
        return (ExternallyControlled) this.blockEntity;
    }

    /**
     * Give the transmission back to redstone until a script next calls {@code setShiftLevel}.
     */
    @LuaFunction(mainThread = true)
    public final void releaseSignal() {
        this.block().createAvionics$setExternallyControlled(false);
    }

    /**
     * True if a script holds the shift level with {@code setShiftLevel}, ignoring redstone until
     * {@link #releaseSignal}.
     */
    @LuaFunction
    public final boolean isExternallyControlled() {
        return this.block().createAvionics$isExternallyControlled();
    }

    @Override
    public String getType() {
        return "redstone_transmission";
    }

    @Override
    public @Nullable Object getTarget() {
        return this.blockEntity;
    }

    @Override
    public boolean equals(final @Nullable IPeripheral other) {
        return other instanceof final RedstoneTransmissionControl control && control.blockEntity == this.blockEntity;
    }
}
