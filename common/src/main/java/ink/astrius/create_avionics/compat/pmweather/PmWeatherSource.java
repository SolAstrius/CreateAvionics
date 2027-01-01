package ink.astrius.create_avionics.compat.pmweather;

import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.Atmosphere;
import ink.astrius.create_avionics.content.instrument.AtmosphereSource;
import ink.astrius.create_avionics.content.instrument.Calendar;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * ProtoManly's Weather: its atmosphere model at the block (temperature and dew point in Celsius,
 * pressure in hectopascals), its storms' precipitation, and its calendar of twelve months.
 * <p>
 * Its pressure is a barometric curve from a sea-level pressure that drifts by a few hectopascals;
 * the barometer takes only that drift, as its pressure minus the same curve from 1013.25 hPa, and
 * keeps Sable's altitude curve. Its model keeps scratch values in static fields, so it is asked
 * only on the server thread, where instruments take their readings.
 */
final class PmWeatherSource implements AtmosphereSource {

    static final String EVENTS = "dev.protomanly.pmweather.event.GameBusEvents";
    static final String ENGINE = "dev.protomanly.pmweather.weather.ThermodynamicEngine";
    static final String WIND = "dev.protomanly.pmweather.weather.WindEngine";
    static final String CONFIG = "dev.protomanly.pmweather.config.ServerConfig";
    static final String SEASONS = "dev.protomanly.pmweather.seasons.SeasonHandler";
    /** Millimetres per hour at its full precipitation (1.0): a heavy downpour. */
    private static final double FULL_RATE = 16;
    private static final double METRES_PER_SECOND_IN_MPH = 0.44704;
    private static final List<String> SEASON_NAMES = List.of("spring", "summer", "autumn", "winter");
    private static final List<String> PARTS = List.of("early", "mid", "late");

    @Override
    public String id() {
        return "pmweather";
    }

    @Override
    public int priority() {
        return 150;
    }

    @Override
    public OptionalDouble temperature(final Level level, final BlockPos world) {
        return number(this.point(level, world), "temperature");
    }

    @Override
    public OptionalDouble humidity(final Level level, final BlockPos world) {
        final Object point = this.point(level, world);
        final OptionalDouble t = number(point, "temperature");
        final OptionalDouble dew = number(point, "dewpoint");
        if (t.isEmpty() || dew.isEmpty()) {
            return OptionalDouble.empty();
        }
        return Reflect.callStatic(ENGINE, "getHumidity", (float) t.getAsDouble(), (float) dew.getAsDouble()) instanceof final Double rh
                ? OptionalDouble.of(rh) : OptionalDouble.empty();
    }

    @Override
    public OptionalDouble pressureOffset(final Level level, final BlockPos world) {
        final Object point = this.point(level, world);
        final OptionalDouble p = number(point, "pressure");
        final OptionalDouble t = number(point, "temperature");
        if (p.isEmpty() || t.isEmpty()) {
            return OptionalDouble.empty();
        }
        final float aboveSea = (float) (world.getCenter().y - level.getSeaLevel());
        return Reflect.callStatic(ENGINE, "getPressureAtHeight", aboveSea, (float) t.getAsDouble(), 0f,
                (float) Atmosphere.SEA_LEVEL_HPA) instanceof final Float calm
                ? OptionalDouble.of(p.getAsDouble() - calm) : OptionalDouble.empty();
    }

    /** Its wind is in miles per hour. Asked as it asks for the wind that pushes ships, shelter or not. */
    @Override
    public Optional<Vec3> wind(final Level level, final Vec3 world) {
        return this.handler(level) != null
                && Reflect.callStatic(WIND, "getWind", world, level, false, false, false, true) instanceof final Vec3 wind
                ? Optional.of(wind.scale(METRES_PER_SECOND_IN_MPH)) : Optional.empty();
    }

    @Override
    public Optional<Atmosphere.Precipitation> precipitation(final Level level, final BlockPos world) {
        final OptionalDouble amount = this.amount(level, world);
        if (amount.isEmpty()) {
            return Optional.empty();
        }
        if (amount.getAsDouble() < 0.01) {
            return Optional.of(Atmosphere.Precipitation.NONE);
        }
        return Optional.of(this.snowing(level, world) ? Atmosphere.Precipitation.SNOW : Atmosphere.Precipitation.RAIN);
    }

    @Override
    public OptionalDouble precipitationRate(final Level level, final BlockPos world) {
        final OptionalDouble amount = this.amount(level, world);
        if (amount.isEmpty()) {
            return OptionalDouble.empty();
        }
        final double rate = Math.max(0, amount.getAsDouble()) * FULL_RATE;
        return OptionalDouble.of(this.snowing(level, world) ? rate * 0.5 : rate);
    }

    /**
     * Its calendar starts the year in spring, as the almanac does: March is the first month of
     * spring, and the season's thirds are its three months. Only when its seasons are on.
     */
    @Override
    public Optional<Calendar.Date> date(final Level level, final BlockPos world) {
        if (!Boolean.TRUE.equals(Reflect.staticField(CONFIG, "doSeasons"))
                || !(Reflect.staticField(CONFIG, "monthLength") instanceof final Integer monthLength) || monthLength <= 0
                || !(Reflect.callStatic(SEASONS, "getMonth", level) instanceof final Integer month)
                || !(Reflect.callStatic(SEASONS, "getDayInMonth", level) instanceof final Integer dayInMonth)) {
            return Optional.empty();
        }
        final int fromSpring = Math.floorMod(month - 3, 12);
        final int day = fromSpring * monthLength + dayInMonth;
        final double progress = (fromSpring + (dayInMonth - 1) / (double) monthLength) / 12.0;
        final String season = SEASON_NAMES.get(fromSpring / 3);
        return Optional.of(new Calendar.Date(progress, Optional.of(season),
                Optional.of(PARTS.get(fromSpring % 3) + "_" + season), Optional.of(day), level.getMoonPhase(), this.id()));
    }

    /** Its weather handler for the level, if it simulates weather there. */
    private @Nullable Object handler(final Level level) {
        if (!(level instanceof ServerLevel)) {
            return null;
        }
        if (Reflect.staticField(CONFIG, "validDimensions") instanceof final List<?> dims && !dims.contains(level.dimension())) {
            return null;
        }
        return Reflect.staticField(EVENTS, "MANAGERS") instanceof final Map<?, ?> managers ? managers.get(level.dimension()) : null;
    }

    private @Nullable Object point(final Level level, final BlockPos world) {
        final Object handler = this.handler(level);
        return handler == null ? null : Reflect.callStatic(ENGINE, "samplePoint", handler, world.getCenter(), level, null, 0);
    }

    private OptionalDouble amount(final Level level, final BlockPos world) {
        final Object handler = this.handler(level);
        return handler != null && Reflect.call(handler, "getPrecipitation", world.getCenter()) instanceof final Float amount
                ? OptionalDouble.of(amount) : OptionalDouble.empty();
    }

    private boolean snowing(final Level level, final BlockPos world) {
        final Object handler = this.handler(level);
        final Vec3 at = world.getCenter();
        return handler != null && Reflect.callStatic(ENGINE, "getPrecipitationType", handler, at, level, 0) instanceof final Enum<?> type
                && "SNOW".equals(type.name());
    }

    private static OptionalDouble number(final @Nullable Object record, final String component) {
        return record != null && Reflect.call(record, component) instanceof final Float value
                ? OptionalDouble.of(value) : OptionalDouble.empty();
    }
}
