package ink.astrius.create_avionics.content.instrument;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * The registered {@link AtmosphereSource}s, asked in priority order. The loader registers one per
 * installed mod it supports; another mod can register its own. Sources can be turned off by id.
 */
public final class AtmosphereSources {

    private static final List<AtmosphereSource> SOURCES = new CopyOnWriteArrayList<>();
    /** Ids of sources the server config turns off. */
    private static volatile Set<String> disabled = Set.of();

    private AtmosphereSources() {
    }

    public static void register(final AtmosphereSource source) {
        SOURCES.add(source);
        final List<AtmosphereSource> sorted = new ArrayList<>(SOURCES);
        sorted.sort(Comparator.comparingInt(AtmosphereSource::priority).reversed());
        SOURCES.clear();
        SOURCES.addAll(sorted);
    }

    /**
     * Turn sources off by id. Case and underscores don't count, so {@code serene_seasons} (the name
     * readings report) and {@code sereneseasons} (the mod id) both turn Serene Seasons off.
     */
    public static void disable(final Set<String> ids) {
        disabled = ids.stream().map(AtmosphereSources::key).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    private static boolean off(final AtmosphereSource source) {
        return disabled.contains(key(source.id()));
    }

    private static String key(final String id) {
        return id.toLowerCase(java.util.Locale.ROOT).replace("_", "");
    }

    /** The ids of the registered sources, in the order they are asked. */
    public static List<String> ids() {
        return SOURCES.stream().map(AtmosphereSource::id).toList();
    }

    /** The first answer for a quantity, with the id of the source that gave it. */
    static Optional<Atmosphere.Reading> first(final Function<AtmosphereSource, OptionalDouble> quantity) {
        for (final AtmosphereSource source : SOURCES) {
            if (off(source)) {
                continue;
            }
            final OptionalDouble value;
            try {
                value = quantity.apply(source);
            } catch (final RuntimeException | LinkageError e) {
                continue;
            }
            if (value.isPresent() && Double.isFinite(value.getAsDouble())) {
                return Optional.of(new Atmosphere.Reading(value.getAsDouble(), source.id()));
            }
        }
        return Optional.empty();
    }

    /** The first source's precipitation type, if any source decides it. */
    static Optional<Atmosphere.Precipitation> precipitation(final Level level, final BlockPos world) {
        for (final AtmosphereSource source : SOURCES) {
            if (off(source)) {
                continue;
            }
            try {
                final Optional<Atmosphere.Precipitation> type = source.precipitation(level, world);
                if (type.isPresent()) {
                    return type;
                }
            } catch (final RuntimeException | LinkageError e) {
                // a source that fails leaves the next one to answer
            }
        }
        return Optional.empty();
    }

    /** The first source's wind, if any source has wind. */
    static Optional<Vec3> wind(final Level level, final Vec3 world) {
        for (final AtmosphereSource source : SOURCES) {
            if (off(source)) {
                continue;
            }
            try {
                final Optional<Vec3> wind = source.wind(level, world);
                if (wind.isPresent() && Double.isFinite(wind.get().lengthSqr())) {
                    return wind;
                }
            } catch (final RuntimeException | LinkageError e) {
                // a source that fails leaves the next one to answer
            }
        }
        return Optional.empty();
    }

    /** The first source's date, if any source has a calendar. */
    static Optional<Calendar.Date> date(final Level level, final BlockPos world) {
        for (final AtmosphereSource source : SOURCES) {
            if (off(source)) {
                continue;
            }
            try {
                final Optional<Calendar.Date> date = source.date(level, world);
                if (date.isPresent()) {
                    return date;
                }
            } catch (final RuntimeException | LinkageError e) {
                // a source that fails leaves the next one to answer
            }
        }
        return Optional.empty();
    }
}
