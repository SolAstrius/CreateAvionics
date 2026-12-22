package ink.astrius.create_avionics.compat.aeronautics.peripherals;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.Balloon;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.ServerBalloon;
import dev.eriksonn.aeronautics.content.blocks.hot_air.lifting_gas.DefaultLiftingGas;
import dev.eriksonn.aeronautics.content.blocks.hot_air.lifting_gas.LiftingGasHolder;
import dev.eriksonn.aeronautics.content.blocks.hot_air.lifting_gas.LiftingGasType;
import dev.eriksonn.aeronautics.content.blocks.hot_air.lifting_gas.SteamLiftingGas;
import ink.astrius.create_avionics.api.aero.GasProviderData;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.compat.simulated.peripherals.SimPeripheral;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shared peripheral for gas-output blocks (burners, vents) that fill balloons.
 * Reports gas output, signal, gas type, target amount, and balloon state. The
 * shared additional type {@code gas_provider} lets scripts target every heater
 * regardless of block kind.
 *
 * @cc.module gas_provider
 */
public class GasProviderPeripheral<T extends SmartBlockEntity> extends SimPeripheral<T> {

    private final String typeName;

    public GasProviderPeripheral(final T blockEntity, final String typeName) {
        super(blockEntity);
        this.typeName = typeName;
    }

    @Override
    public String getType() {
        return this.typeName;
    }

    @Override
    public Set<String> getAdditionalTypes() {
        return Set.of("gas_provider");
    }

    private GasProviderData data() {
        return (GasProviderData) this.blockEntity;
    }

    /**
     * Get the current gas output rate.
     * Output = target × signal / 15 (burner), or target × efficiency × signal / 15 (vent).
     * Added to the attached balloon's target volume every game tick.
     *
     * @return The gas output rate in m³ per tick (multiply by 20 for m³/s).
     */
    @LuaFunction
    public final double getGasOutput() {
        return this.data().getGasOutput();
    }

    /**
     * Check whether the provider can currently output gas.
     *
     * @return True if active.
     */
    @LuaFunction
    public final boolean isActive() {
        return this.data().canOutputGas();
    }

    /**
     * Get the redstone signal strength driving output.
     *
     * @return The signal strength, 0..15.
     */
    @LuaFunction
    public final int getSignalStrength() {
        return this.data().getSignalStrength();
    }

    /**
     * Get the id of the gas this provider produces. Known stock types return
     * stable lowercase ids ({@code "steam"}, {@code "default"}). Third-party
     * {@code LiftingGasType} implementations fall through to their class's
     * simple name so the gas remains identifiable to scripts.
     *
     * @return The gas type id.
     */
    @LuaFunction
    public final String getGasType() {
        return gasTypeId(this.data().getLiftingGasType());
    }

    private static String gasTypeId(final LiftingGasType t) {
        if (t instanceof SteamLiftingGas) return "steam";
        if (t instanceof DefaultLiftingGas) return "default";
        return t.getClass().getSimpleName();
    }

    /**
     * Get the configured target gas amount.
     *
     * @return The target amount.
     */
    @LuaFunction
    public final int getTargetAmount() {
        return this.data().getTargetAmount();
    }

    /**
     * Set the target gas amount. Clamped internally to the scroll-value's min/max.
     *
     * @param amount The new target amount.
     */
    @LuaFunction(mainThread = true)
    public final void setTargetAmount(final int amount) {
        this.data().setTargetAmount(amount);
    }

    /**
     * Get the boiler efficiency. 0..1. Burners are always 1.0; vents track boiler heat.
     *
     * @return The boiler efficiency in [0, 1].
     */
    @LuaFunction
    public final double getBoilerEfficiency() {
        return TickFrame.read(this.blockEntity, "getBoilerEfficiency", () -> this.data().getBoilerEfficiency());
    }

    /**
     * Check whether a balloon is currently attached.
     *
     * @return True if a balloon is present.
     */
    @LuaFunction
    public final boolean hasBalloon() {
        return this.data().getBalloon() != null;
    }

    /**
     * Get the attached balloon's capacity.
     *
     * @return The balloon's capacity, or 0 if none.
     */
    @LuaFunction
    public final int getBalloonCapacity() {
        final Balloon b = this.data().getBalloon();
        return b != null ? b.getCapacity() : 0;
    }

    /**
     * Get the balloon's currently filled volume.
     *
     * @return The filled volume, or 0 if no balloon is attached.
     */
    @LuaFunction
    public final double getBalloonFilledVolume() {
        return TickFrame.read(this.blockEntity, "getBalloonFilledVolume", () -> {
            final Balloon b = this.data().getBalloon();
            return (b instanceof final ServerBalloon sb) ? sb.getTotalFilledVolume() : 0.0;
        });
    }

    /**
     * Get the balloon's target volume.
     *
     * @return The target volume, or 0 if no balloon is attached.
     */
    @LuaFunction
    public final double getBalloonTargetVolume() {
        return TickFrame.read(this.blockEntity, "getBalloonTargetVolume", () -> {
            final Balloon b = this.data().getBalloon();
            return (b instanceof final ServerBalloon sb) ? sb.getTotalTargetVolume() : 0.0;
        });
    }

    /**
     * Get the per-tick volume change of the balloon.
     *
     * @return The signed volume change, or 0 if no balloon is attached.
     */
    @LuaFunction
    public final double getBalloonVolumeChange() {
        return TickFrame.read(this.blockEntity, "getBalloonVolumeChange", () -> {
            final Balloon b = this.data().getBalloon();
            return (b instanceof final ServerBalloon sb) ? sb.getTotalVolumeChange() : 0.0;
        });
    }

    /**
     * Get the balloon's lift force.
     *
     * @return The lift, or 0 if no balloon is attached.
     */
    @LuaFunction
    public final double getBalloonLift() {
        return TickFrame.read(this.blockEntity, "getBalloonLift", () -> {
            final Balloon b = this.data().getBalloon();
            return (b instanceof final ServerBalloon sb) ? sb.getTotalLift() : 0.0;
        });
    }

    /**
     * Get the balloon's height.
     *
     * @return The height, or 0 if no balloon.
     */
    @LuaFunction
    public final double getBalloonHeight() {
        return TickFrame.read(this.blockEntity, "getBalloonHeight", () -> {
            final Balloon b = this.data().getBalloon();
            return b != null ? b.getHeight() : 0.0;
        });
    }

    /**
     * Get the balloon's gas mix as a list of {type, amount} entries.
     *
     * @return A list of gas mix entries.
     */
    @LuaFunction
    public final List<Map<String, Object>> getBalloonGasMix() {
        return TickFrame.read(this.blockEntity, "getBalloonGasMix", () -> {
            final Balloon b = this.data().getBalloon();
            if (!(b instanceof final ServerBalloon sb)) return List.of();
            final List<Map<String, Object>> out = new ArrayList<>();
            for (final LiftingGasHolder h : sb.getLiftingGasHolders()) {
                out.add(Map.of("type", gasTypeId(h.type()), "amount", h.data().amount));
            }
            return out;
        });
    }
}
