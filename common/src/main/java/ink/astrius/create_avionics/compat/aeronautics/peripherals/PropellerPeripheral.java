package ink.astrius.create_avionics.compat.aeronautics.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.compat.simulated.peripherals.SimKineticPeripheral;

import java.util.Set;

/**
 * Shared peripheral for all small propeller variants (wooden, andesite, smart).
 * Reports axis, kinetic and rotation speed, thrust output, and active state.
 * Primary type follows the block id; the additional "propeller" type lets
 * scripts target every variant uniformly.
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
     * Get the propeller's mounted direction.
     *
     * @return The serialized direction name.
     */
    @LuaFunction
    public final String getAxis() {
        return this.blockEntity.getBlockDirection().getSerializedName();
    }

    /**
     * Get the propeller's smoothed rotation speed.
     * Smoothed angular speed used for visuals; lags {@code getSpeed} by
     * ~0.15 exponential lerp.
     *
     * @return The smoothed rotation speed.
     */
    @LuaFunction
    public final double getRotationSpeed() {
        return TickFrame.read(this.blockEntity, "getRotationSpeed", () -> this.blockEntity.rotationSpeed);
    }

    /**
     * Get the propeller's thrust output.
     * Direction-independent thrust (config-driven × current speed). Sign
     * tracks the kinetic input. This is the raw, unscaled thrust; the in-game
     * goggle tooltip shows {@code thrust × airflow-scaling × air-pressure}.
     * <p>
     * Positive blows air towards {@link #getAxis} and pushes the ship the opposite way; negative
     * the reverse.
     *
     * @return The thrust in pixel-Newtons (pN), Sable's force unit.
     */
    @LuaFunction
    public final double getThrust() {
        return TickFrame.read(this.blockEntity, "getThrust", () -> this.blockEntity.getThrust());
    }

    /**
     * Get the propeller's airflow.
     *
     * @return The airflow in m/s.
     */
    @LuaFunction
    public final double getAirflow() {
        return TickFrame.read(this.blockEntity, "getAirflow", () -> this.blockEntity.getAirflow());
    }

    /**
     * Check whether the propeller is currently active.
     *
     * @return True if active.
     */
    @LuaFunction
    public final boolean isActive() {
        return this.blockEntity.isActive();
    }
}
