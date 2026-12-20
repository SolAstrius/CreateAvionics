package ink.astrius.create_avionics.compat.hoarfrost;

import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.Atmosphere;
import ink.astrius.create_avionics.content.instrument.AtmosphereSource;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.OptionalDouble;

/**
 * Hoarfrost's snow, for the rain gauge. Hoarfrost picks one kind of snow for the world; the gauge
 * reads it where vanilla snows, as millimetres of melted snow per hour.
 */
final class HoarfrostSource implements AtmosphereSource {

    static final String SNOW_DATA = "com.pockyl.hoarfrost.weather.SnowData";
    /** Melted snow, millimetres per hour, by Hoarfrost's kind of snow. */
    private static final Map<String, Double> RATE = Map.of(
            "LIGHT_SNOW", 0.3,
            "SNOW", 1.0,
            "HEAVY_SNOW", 2.0,
            "HEAVY_LARGE_FLAKES", 2.5,
            "LIGHT_BLIZZARD", 1.5,
            "BLIZZARD", 2.5,
            "HEAVY_BLIZZARD", 3.5);

    @Override
    public String id() {
        return "hoarfrost";
    }

    @Override
    public int priority() {
        return 50;
    }

    @Override
    public OptionalDouble precipitationRate(final Level level, final BlockPos world) {
        if (!(level instanceof final ServerLevel server) || Atmosphere.vanillaPrecipitation(level, world) != Atmosphere.Precipitation.SNOW) {
            return OptionalDouble.empty();
        }
        final Object data = Reflect.callStatic(SNOW_DATA, "get", server);
        final Object kind = data == null ? null : Reflect.call(data, "currentKind", server);
        if (!(kind instanceof final Enum<?> named) || !RATE.containsKey(named.name())) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(RATE.get(named.name()));
    }
}
