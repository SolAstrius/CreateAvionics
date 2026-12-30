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
 * Shared peripheral type for burners and vents that fill balloons. Use {@code gas_provider} to find
 * and control every heater regardless of block type.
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
     * Gas output rate in m³ per tick, added to the balloon's target volume each tick. Equal to
     * {@code target * signal / 15} on a burner, or {@code target * efficiency * signal / 15} on a
     * vent.
     */
    @LuaFunction
    public final double getGasOutput() {
        return this.data().getGasOutput();
    }

    /**
     * True if the heater can output gas right now.
     */
    @LuaFunction
    public final boolean isActive() {
        return this.data().canOutputGas();
    }

    /**
     * Redstone signal strength driving the heater, from 0 to 15.
     */
    @LuaFunction
    public final int getSignalStrength() {
        return this.data().getSignalStrength();
    }

    /**
     * The gas type id, such as {@code "default"} or {@code "steam"}.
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
     * The target gas output setting.
     */
    @LuaFunction
    public final int getTargetAmount() {
        return this.data().getTargetAmount();
    }

    /**
     * Set the target gas output, clamped to the block's limits.
     *
     * @param amount Target amount.
     */
    @LuaFunction(mainThread = true)
    public final void setTargetAmount(final int amount) {
        this.data().setTargetAmount(amount);
    }

    /**
     * Boiler efficiency from 0 to 1. Always 1.0 on burners, and follows boiler heat on vents.
     */
    @LuaFunction
    public final double getBoilerEfficiency() {
        return TickFrame.read(this.blockEntity, "getBoilerEfficiency", () -> this.data().getBoilerEfficiency());
    }

    /**
     * True if a balloon is attached.
     */
    @LuaFunction
    public final boolean hasBalloon() {
        return this.data().getBalloon() != null;
    }

    /**
     * The attached balloon's capacity, or 0 if none.
     */
    @LuaFunction
    public final int getBalloonCapacity() {
        final Balloon b = this.data().getBalloon();
        return b != null ? b.getCapacity() : 0;
    }

    /**
     * How much gas is in the balloon, or 0 if none is attached.
     */
    @LuaFunction
    public final double getBalloonFilledVolume() {
        return TickFrame.read(this.blockEntity, "getBalloonFilledVolume", () -> {
            final Balloon b = this.data().getBalloon();
            return (b instanceof final ServerBalloon sb) ? sb.getTotalFilledVolume() : 0.0;
        });
    }

    /**
     * The balloon's target volume, or 0 if none is attached.
     */
    @LuaFunction
    public final double getBalloonTargetVolume() {
        return TickFrame.read(this.blockEntity, "getBalloonTargetVolume", () -> {
            final Balloon b = this.data().getBalloon();
            return (b instanceof final ServerBalloon sb) ? sb.getTotalTargetVolume() : 0.0;
        });
    }

    /**
     * Signed change in the balloon's volume per tick, or 0 if none is attached.
     */
    @LuaFunction
    public final double getBalloonVolumeChange() {
        return TickFrame.read(this.blockEntity, "getBalloonVolumeChange", () -> {
            final Balloon b = this.data().getBalloon();
            return (b instanceof final ServerBalloon sb) ? sb.getTotalVolumeChange() : 0.0;
        });
    }

    /**
     * The balloon's lift force, or 0 if none is attached.
     */
    @LuaFunction
    public final double getBalloonLift() {
        return TickFrame.read(this.blockEntity, "getBalloonLift", () -> {
            final Balloon b = this.data().getBalloon();
            return (b instanceof final ServerBalloon sb) ? sb.getTotalLift() : 0.0;
        });
    }

    /**
     * The balloon's height, or 0 if none is attached.
     */
    @LuaFunction
    public final double getBalloonHeight() {
        return TickFrame.read(this.blockEntity, "getBalloonHeight", () -> {
            final Balloon b = this.data().getBalloon();
            return b != null ? b.getHeight() : 0.0;
        });
    }

    /**
     * The gases in the balloon, as a list of tables with {@code type} and {@code amount}.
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
