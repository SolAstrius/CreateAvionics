package ink.astrius.create_avionics.compat.advancedweather;

import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.Atmosphere;
import ink.astrius.create_avionics.content.instrument.AtmosphereSource;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Advanced Weather, through its public API: temperature and humidity at the block, by its biome and
 * height, and the one weather each dimension has, whose rain or snow falls in every biome.
 * <p>
 * Its pressure swings around a nominal value of the dimension's own (1013 hPa in the Overworld, 1150
 * in the Nether, 900 in the End). The barometer takes only that swing, and keeps Sable's altitude
 * curve. The nominal value isn't in the API, so it is read from the dimension's profile.
 */
final class AdvancedWeatherSource implements AtmosphereSource {

    static final String API = "net.antopfr.advancedweather.api.AdvancedWeatherAPI";
    static final String SNAPSHOT = "net.antopfr.advancedweather.api.AtmosphereSnapshot";
    static final String WEATHER = "net.antopfr.advancedweather.weather.WeatherTypes";
    static final String PROFILE = "net.antopfr.advancedweather.weather.DimensionProfile";
    private static final double TICKS_PER_SECOND = 20;

    @Override
    public String id() {
        return "advancedweather";
    }

    @Override
    public int priority() {
        return 150;
    }

    @Override
    public OptionalDouble temperature(final Level level, final BlockPos world) {
        return level instanceof final ServerLevel server
                && Reflect.callStatic(API, "getLocalTemperature", server, world) instanceof final Float celsius
                ? OptionalDouble.of(celsius) : OptionalDouble.empty();
    }

    @Override
    public OptionalDouble humidity(final Level level, final BlockPos world) {
        return level instanceof final ServerLevel server
                && Reflect.callStatic(API, "getLocalHumidity", server, world) instanceof final Float percent
                ? OptionalDouble.of(percent / 100) : OptionalDouble.empty();
    }

    @Override
    public OptionalDouble pressureOffset(final Level level, final BlockPos world) {
        if (!(level instanceof final ServerLevel server)) {
            return OptionalDouble.empty();
        }
        final Object air = Reflect.callStatic(API, "getAtmosphere", server);
        final Object profile = Reflect.callStatic(PROFILE, "of", server);
        return air != null && profile != null
                && Reflect.call(air, "pressure") instanceof final Float pressure
                && Reflect.field(profile, "pNominal") instanceof final Float nominal
                ? OptionalDouble.of(pressure - nominal) : OptionalDouble.empty();
    }

    /** Its wind is in blocks per tick. */
    @Override
    public Optional<Vec3> wind(final Level level, final Vec3 world) {
        return level instanceof final ServerLevel server
                && Reflect.callStatic(API, "getWindVelocity", server, world) instanceof final Vec3 wind
                ? Optional.of(wind.scale(TICKS_PER_SECOND)) : Optional.empty();
    }

    @Override
    public Optional<Atmosphere.Precipitation> precipitation(final Level level, final BlockPos world) {
        return Optional.ofNullable(falling(weather(level)));
    }

    @Override
    public OptionalDouble precipitationRate(final Level level, final BlockPos world) {
        final Enum<?> weather = weather(level);
        final Atmosphere.Precipitation falling = falling(weather);
        return falling == null ? OptionalDouble.empty() : OptionalDouble.of(rate(weather.name(), falling));
    }

    /**
     * Millimetres per hour (as liquid water for snow) for each kind of its weather, on the scale the
     * vanilla estimate and Petrichor's kinds use. A kind it adds later counts as plain rain or snow.
     */
    private static double rate(final String weather, final Atmosphere.Precipitation falling) {
        return switch (falling) {
            case NONE -> 0;
            case RAIN -> switch (weather) {
                case "DRIZZLE" -> 0.5;
                case "FREEZING_RAIN", "HAIL" -> 4;
                case "HEAVY_RAIN" -> 8;
                case "THUNDERSTORM" -> 16;
                default -> 2.5;
            };
            case SNOW -> "BLIZZARD".equals(weather) ? 4 : 1.25;
        };
    }

    private static @Nullable Enum<?> weather(final Level level) {
        return level instanceof final ServerLevel server
                && Reflect.callStatic(API, "getCurrentWeather", server) instanceof final Enum<?> weather ? weather : null;
    }

    private static @Nullable Atmosphere.Precipitation falling(final @Nullable Enum<?> weather) {
        if (weather == null || !(Reflect.call(weather, "precipitation") instanceof final Biome.Precipitation type)) {
            return null;
        }
        return switch (type) {
            case NONE -> Atmosphere.Precipitation.NONE;
            case RAIN -> Atmosphere.Precipitation.RAIN;
            case SNOW -> Atmosphere.Precipitation.SNOW;
        };
    }
}
