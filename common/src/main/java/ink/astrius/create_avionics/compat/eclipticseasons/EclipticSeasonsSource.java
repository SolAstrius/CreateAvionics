package ink.astrius.create_avionics.compat.eclipticseasons;

import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.Atmosphere;
import ink.astrius.create_avionics.content.instrument.AtmosphereSource;
import ink.astrius.create_avionics.content.instrument.Calendar;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Ecliptic Seasons, through its public API only (no mixins): the year as 24 solar terms for the
 * almanac, and, where its weather is regional, what falls and how humid it is at the instrument
 * itself, plus the pressure drop of the local weather.
 * <p>
 * Ecliptic's year starts at the Beginning of Spring (立春), as the almanac's does, and each term
 * lasts the same number of days. Positions are world positions: an instrument on a ship asks about
 * the place the ship is flying over, never about its plot.
 */
final class EclipticSeasonsSource implements AtmosphereSource {

    static final String API = "com.teamtea.eclipticseasons.api.EclipticSeasonsApi";
    private static final int TERMS = 24;
    private static final int TERMS_PER_SUB_SEASON = 2;
    private static final List<String> SEASONS = List.of("spring", "summer", "autumn", "winter");
    private static final List<String> PARTS = List.of("early", "mid", "late");
    /** Relative humidity for its five humidity classes, ARID to HUMID. */
    private static final double[] HUMIDITY = {0.15, 0.3, 0.5, 0.7, 0.9};
    /** Millimetres per hour, matching the vanilla estimate. */
    private static final double RAIN_MM_H = 2.5;
    private static final double STORM_MM_H = 8;
    private static final double RAIN_HPA = -8;
    private static final double THUNDER_HPA = -22;

    @Override
    public String id() {
        return "eclipticseasons";
    }

    @Override
    public int priority() {
        // Below the weather simulations (PMWeather, Project Atmosphere) and Thermoo's humidity,
        // above vanilla.
        return 90;
    }

    @Override
    public Optional<Calendar.Date> date(final Level level, final BlockPos world) {
        final Object api = api();
        if (api == null || !Boolean.TRUE.equals(Reflect.call(api, "isSeasonEnabled", level))
                || !(Reflect.call(api, "getSolarTerm", level) instanceof final Enum<?> term) || term.ordinal() >= TERMS
                || !(Reflect.call(api, "getDayInTerm", level) instanceof final Integer dayInTerm)
                || !(Reflect.call(api, "getLastingDaysOfEachTerm", level) instanceof final Integer termLength)
                || termLength <= 0) {
            return Optional.empty();
        }
        final int index = term.ordinal();
        final int sub = index / TERMS_PER_SUB_SEASON;
        final String season = SEASONS.get(sub / PARTS.size());
        final double progress = (index + Math.clamp(dayInTerm, 0, termLength - 1) / (double) termLength) / TERMS;
        return Optional.of(new Calendar.Date(progress, Optional.of(season),
                Optional.of(PARTS.get(sub % PARTS.size()) + "_" + season),
                Optional.of(index * termLength + dayInTerm + 1), level.getMoonPhase(), this.id(),
                Optional.of(term.name().toLowerCase(Locale.ROOT))));
    }

    @Override
    public Optional<Atmosphere.Precipitation> precipitation(final Level level, final BlockPos world) {
        final Object api = localWeather(level);
        if (api == null) {
            return Optional.empty();
        }
        if (Boolean.TRUE.equals(Reflect.call(api, "isSnowAt", level, world))) {
            return Optional.of(Atmosphere.Precipitation.SNOW);
        }
        if (Boolean.TRUE.equals(Reflect.call(api, "isRainAt", level, world))) {
            return Optional.of(Atmosphere.Precipitation.RAIN);
        }
        return Optional.of(Atmosphere.Precipitation.NONE);
    }

    @Override
    public OptionalDouble precipitationRate(final Level level, final BlockPos world) {
        final Object api = localWeather(level);
        final Optional<Atmosphere.Precipitation> what = this.precipitation(level, world);
        if (api == null || what.isEmpty()) {
            return OptionalDouble.empty();
        }
        if (what.get() == Atmosphere.Precipitation.NONE) {
            return OptionalDouble.of(0);
        }
        final double rate = Boolean.TRUE.equals(Reflect.call(api, "isThunderAt", level, world)) ? STORM_MM_H : RAIN_MM_H;
        // Snow as its water equivalent, as the vanilla estimate counts it
        return OptionalDouble.of(what.get() == Atmosphere.Precipitation.SNOW ? rate * 0.5 : rate);
    }

    /** The weather over the region, not what lands on the block: a barometer indoors still feels it. */
    @Override
    public OptionalDouble pressureOffset(final Level level, final BlockPos world) {
        final Object api = localWeather(level);
        if (api == null) {
            return OptionalDouble.empty();
        }
        if (Boolean.TRUE.equals(Reflect.call(api, "isThundering", level, world))) {
            return OptionalDouble.of(THUNDER_HPA);
        }
        return OptionalDouble.of(Boolean.TRUE.equals(Reflect.call(api, "isRainingOrSnowing", level, world)) ? RAIN_HPA : 0);
    }

    @Override
    public OptionalDouble humidity(final Level level, final BlockPos world) {
        final Object api = api();
        if (api == null || !Boolean.TRUE.equals(Reflect.call(api, "isSeasonEnabled", level))
                || !(Reflect.call(api, "getBaseHumidity", level, world) instanceof final Enum<?> humidity)
                || humidity.ordinal() >= HUMIDITY.length) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(HUMIDITY[humidity.ordinal()]);
    }

    private static @Nullable Object api() {
        return Reflect.callStatic(API, "getInstance");
    }

    /** The API, only where Ecliptic keeps regional weather; elsewhere vanilla's global weather answers. */
    private static @Nullable Object localWeather(final Level level) {
        final Object api = api();
        return api != null && Boolean.TRUE.equals(Reflect.call(api, "hasLocalWeather", level)) ? api : null;
    }
}
