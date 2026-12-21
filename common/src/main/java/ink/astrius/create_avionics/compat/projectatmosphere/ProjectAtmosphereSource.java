package ink.astrius.create_avionics.compat.projectatmosphere;

import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.Atmosphere;
import ink.astrius.create_avionics.content.instrument.AtmosphereSource;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Project Atmosphere's regional forecast: temperature, humidity and sea-level pressure of the
 * region the block is in, and rain from its clouds. Outside any region it has forecast yet it
 * reports zero pressure; then it answers nothing.
 */
final class ProjectAtmosphereSource implements AtmosphereSource {

    static final String SAMPLING = "net.Gabou.projectatmosphere.api.ForecastSampling";
    static final String API = "net.Gabou.projectatmosphere.api.AtmoApi";
    static final String SNAPSHOT = "net.Gabou.projectatmosphere.api.WeatherSnapshot";
    /** Millimetres per hour at its full rain intensity (1.0): a heavy downpour. */
    private static final double FULL_RATE = 16;

    @Override
    public String id() {
        return "projectatmosphere";
    }

    @Override
    public int priority() {
        return 150;
    }

    @Override
    public OptionalDouble temperature(final Level level, final BlockPos world) {
        return this.forecast(level, world, "getTemperatureC");
    }

    /** It names its humidity a percentage; a value of 1.5 or less is taken as already a fraction. */
    @Override
    public OptionalDouble humidity(final Level level, final BlockPos world) {
        final OptionalDouble rh = this.forecast(level, world, "getHumidityPercent");
        if (rh.isEmpty()) {
            return rh;
        }
        return OptionalDouble.of(rh.getAsDouble() > 1.5 ? rh.getAsDouble() / 100 : rh.getAsDouble());
    }

    @Override
    public OptionalDouble pressureOffset(final Level level, final BlockPos world) {
        final OptionalDouble p = this.pressure(level, world);
        return p.isEmpty() ? p : OptionalDouble.of(p.getAsDouble() - Atmosphere.SEA_LEVEL_HPA);
    }

    @Override
    public Optional<Atmosphere.Precipitation> precipitation(final Level level, final BlockPos world) {
        final Object weather = this.weather(level, world);
        if (weather == null || !(Reflect.call(weather, "rainIntensity") instanceof final Float rain)) {
            return Optional.empty();
        }
        if (rain < 0.01f) {
            return Optional.of(Atmosphere.Precipitation.NONE);
        }
        return Optional.of(Boolean.TRUE.equals(Reflect.call(weather, "isSnowing")) ? Atmosphere.Precipitation.SNOW : Atmosphere.Precipitation.RAIN);
    }

    @Override
    public OptionalDouble precipitationRate(final Level level, final BlockPos world) {
        final Object weather = this.weather(level, world);
        if (weather == null || !(Reflect.call(weather, "rainIntensity") instanceof final Float rain)) {
            return OptionalDouble.empty();
        }
        final double rate = Math.max(0, rain) * FULL_RATE;
        return OptionalDouble.of(Boolean.TRUE.equals(Reflect.call(weather, "isSnowing")) ? rate * 0.5 : rate);
    }

    /** Its sea-level pressure, which is zero where it has no forecast. */
    private OptionalDouble pressure(final Level level, final BlockPos world) {
        if (!(level instanceof final ServerLevel server)
                || !(Reflect.callStatic(SAMPLING, "getPressureHpa", server, world) instanceof final Float p) || p <= 0) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(p);
    }

    private OptionalDouble forecast(final Level level, final BlockPos world, final String method) {
        if (this.pressure(level, world).isEmpty()) {
            return OptionalDouble.empty();
        }
        return Reflect.callStatic(SAMPLING, method, level, world) instanceof final Float value
                ? OptionalDouble.of(value) : OptionalDouble.empty();
    }

    private @Nullable Object weather(final Level level, final BlockPos world) {
        if (this.pressure(level, world).isEmpty()) {
            return null;
        }
        final Object api = Reflect.callStatic(API, "getInstance");
        return api == null ? null : Reflect.call(api, "getCurrentWeather", level, world);
    }
}
