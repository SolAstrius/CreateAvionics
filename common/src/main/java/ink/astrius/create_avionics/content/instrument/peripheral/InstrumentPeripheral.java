package ink.astrius.create_avionics.content.instrument.peripheral;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.content.instrument.InstrumentBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Methods shared by the weather instruments, which sample the air at their world position once a
 * second:
 * <ul>
 *   <li>{@code thermometer}: degrees Celsius ({@code "C"})</li>
 *   <li>{@code hygrometer}: relative humidity from 0 to 1 ({@code "rh"})</li>
 *   <li>{@code barometer}: hectopascals ({@code "hPa"})</li>
 *   <li>{@code rain_gauge}: millimetres per hour ({@code "mm/h"})</li>
 *   <li>{@code almanac}: 0 to 1 through the year ({@code "year"}), or through the lunar cycle
 *       without seasons ({@code "moon"})</li>
 * </ul>
 *
 * @cc.module instrument
 */
public class InstrumentPeripheral implements IPeripheral {

    protected final InstrumentBlockEntity blockEntity;

    public InstrumentPeripheral(final InstrumentBlockEntity blockEntity) {
        this.blockEntity = blockEntity;
    }

    public static InstrumentPeripheral of(final InstrumentBlockEntity blockEntity) {
        return switch (blockEntity.instrument()) {
            case RAIN_GAUGE -> new RainGaugePeripheral(blockEntity);
            case ALMANAC -> new AlmanacPeripheral(blockEntity);
            default -> new InstrumentPeripheral(blockEntity);
        };
    }

    @Override
    public String getType() {
        return this.blockEntity.instrument().id();
    }

    @Override
    public boolean equals(@Nullable final IPeripheral other) {
        return other instanceof final InstrumentPeripheral o && o.blockEntity == this.blockEntity;
    }

    /**
     * The latest reading, in the unit from {@code getUnit}.
     */
    @LuaFunction
    public final double getValue() {
        return TickFrame.read(this.blockEntity, "getValue", this.blockEntity::value);
    }

    /**
     * The unit of {@code getValue}: {@code "C"}, {@code "rh"}, {@code "hPa"}, {@code "mm/h"},
     * {@code "year"} (season year) or {@code "moon"} (lunar cycle, when there are no seasons).
     */
    @LuaFunction
    public final String getUnit() {
        return this.blockEntity.unit();
    }

    /**
     * The latest reading and its metadata:
     * <ul>
     *   <li>{@code value}: the reading</li>
     *   <li>{@code unit}: unit string, as in {@code getUnit}</li>
     *   <li>{@code time}: game time when sampled, in ticks</li>
     *   <li>{@code source}: provider name, such as {@code "thermoo"}, {@code "sable"},
     *       {@code "serene_seasons"} or {@code "vanilla"}</li>
     * </ul>
     */
    @LuaFunction
    public final Map<String, Object> read() {
        return TickFrame.read(this.blockEntity, "read", () -> Map.of(
                "value", this.blockEntity.value(),
                "unit", this.blockEntity.unit(),
                "time", this.blockEntity.sampledAt(),
                "source", this.blockEntity.source()
        ));
    }
}
