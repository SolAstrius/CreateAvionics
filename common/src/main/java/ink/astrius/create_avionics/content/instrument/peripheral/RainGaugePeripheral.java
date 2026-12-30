package ink.astrius.create_avionics.content.instrument.peripheral;

import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.content.instrument.InstrumentBlockEntity;

import java.util.Locale;

/**
 * Measures the rate and total depth of rain or snow falling on the block. Snow counts as its melted
 * water.
 *
 * @cc.module rain_gauge
 */
public class RainGaugePeripheral extends InstrumentPeripheral {

    public RainGaugePeripheral(final InstrumentBlockEntity blockEntity) {
        super(blockEntity);
    }

    /**
     * What is falling on the gauge right now: {@code "none"}, {@code "rain"} or {@code "snow"}.
     */
    @LuaFunction
    public final String getPrecipitation() {
        return this.blockEntity.precipitation().name().toLowerCase(Locale.ROOT);
    }

    /**
     * Water collected since the gauge was placed or last emptied, in millimetres.
     */
    @LuaFunction
    public final double getTotal() {
        return this.blockEntity.totalMm();
    }

    /**
     * Empty the gauge and reset {@code getTotal} to 0.
     */
    @LuaFunction(mainThread = true)
    public final void empty() {
        this.blockEntity.resetTotal();
    }
}
