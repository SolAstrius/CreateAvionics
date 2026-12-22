package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3dc;

import java.util.List;

public abstract class SimPeripheral<T extends BlockEntity> implements IPeripheral {

    protected final T blockEntity;

    public SimPeripheral(final T blockEntity) {
        this.blockEntity = blockEntity;
    }

    // Simulated makes a new wrapper each time the block is asked for its peripheral. If two of the same
    // block didn't count as one, whoever asks again would think it had been replaced, and detach it
    @Override
    public boolean equals(final @Nullable IPeripheral other) {
        return other instanceof final SimPeripheral<?> o && o.getClass() == this.getClass() && o.blockEntity == this.blockEntity;
    }

    public static List<Double> vecList(final Vec3 vec3) {
        return List.of(vec3.x(), vec3.y(), vec3.z());
    }

    public static List<Double> vecList(final Vector3dc vec3) {
        return List.of(vec3.x(), vec3.y(), vec3.z());
    }
}
