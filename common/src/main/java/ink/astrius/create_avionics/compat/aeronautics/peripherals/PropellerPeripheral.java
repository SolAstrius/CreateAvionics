package ink.astrius.create_avionics.compat.aeronautics.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.compat.simulated.peripherals.SimKineticPeripheral;

import java.util.Set;

/**
 * A wooden, andesite or smart small propeller. Every variant also shares the {@code "propeller"}
 * peripheral type.
 *
 * @cc.module propeller
 */
public class PropellerPeripheral<T extends BasePropellerBlockEntity> extends SimKineticPeripheral<T> {

    private final String typeName;

    public PropellerPeripheral(final T blockEntity, final String typeName) {
        super(blockEntity);
        this.typeName = typeName;
    }

    @Override
    public String getType() {
        return this.typeName;
    }

    @Override
    public Set<String> getAdditionalTypes() {
        return Set.of("propeller");
    }

    /**
     * Which way the propeller faces.
     */
    @LuaFunction
    public final String getAxis() {
        return this.blockEntity.getBlockDirection().getSerializedName();
    }

    /**
     * Smoothed rotation speed, trailing a little behind {@code getSpeed}.
     */
    @LuaFunction
    public final double getRotationSpeed() {
        return TickFrame.read(this.blockEntity, "getRotationSpeed", () -> this.blockEntity.rotationSpeed);
    }

    /**
     * Raw thrust in pixel-Newtons (pN), before air pressure and airflow scaling. Positive blows air
     * toward {@link #getAxis} and pushes the ship the opposite way.
     * <p>
     * Scales linearly with speed and shares its sign.
     */
    @LuaFunction
    public final double getThrust() {
        return TickFrame.read(this.blockEntity, "getThrust", () -> this.blockEntity.getThrust());
    }

    /**
     * Airflow in m/s.
     */
    @LuaFunction
    public final double getAirflow() {
        return TickFrame.read(this.blockEntity, "getAirflow", () -> this.blockEntity.getAirflow());
    }

    /**
     * True if the propeller is active.
     */
    @LuaFunction
    public final boolean isActive() {
        return this.blockEntity.isActive();
    }
}
