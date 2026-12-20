package ink.astrius.create_avionics.compat.coldsweat;

import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.AtmosphereSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.OptionalDouble;

/**
 * Cold Sweat's world temperature: biome, altitude, season and the heat of blocks nearby (a furnace
 * next to the thermometer warms it). Cold Sweat works in its own units; its converter gives Celsius.
 */
final class ColdSweatSource implements AtmosphereSource {

    static final String WORLD = "com.momosoftworks.coldsweat.util.world.WorldHelper";
    static final String TEMPERATURE = "com.momosoftworks.coldsweat.api.util.Temperature";
    static final String UNITS = TEMPERATURE + "$Units";

    @Override
    public String id() {
        return "cold_sweat";
    }

    @Override
    public int priority() {
        return 120;
    }

    @Override
    public OptionalDouble temperature(final Level level, final BlockPos world) {
        if (level.isClientSide() || !(Reflect.callStatic(WORLD, "getTemperatureAt", level, world) instanceof final Double mc)) {
            return OptionalDouble.empty();
        }
        final Object from = Reflect.staticField(UNITS, "MC");
        final Object to = Reflect.staticField(UNITS, "C");
        if (from == null || to == null) {
            return OptionalDouble.empty();
        }
        return Reflect.callStatic(TEMPERATURE, "convert", mc, from, to, true) instanceof final Double c
                ? OptionalDouble.of(c) : OptionalDouble.empty();
    }
}
