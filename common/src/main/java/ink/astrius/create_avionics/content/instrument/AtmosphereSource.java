package ink.astrius.create_avionics.content.instrument;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Something that knows the weather at a position: a climate, season or weather mod. The
 * instruments ask every registered source in order of {@link #priority} and take the first answer
 * for each quantity; vanilla answers when none does. A source answers only what it knows.
 */
public interface AtmosphereSource {

    /** What readings from this source report as their source, and what config turns it off by. */
    String id();

    /** Higher is asked first. */
    default int priority() {
        return 0;
    }

    /** Air temperature in degrees Celsius. */
    default OptionalDouble temperature(final Level level, final BlockPos world) {
        return OptionalDouble.empty();
    }

    /** Relative humidity, 0..1. */
    default OptionalDouble humidity(final Level level, final BlockPos world) {
        return OptionalDouble.empty();
    }

    /** Precipitation rate in millimetres per hour (as liquid water for snow); 0 when dry. */
    default OptionalDouble precipitationRate(final Level level, final BlockPos world) {
        return OptionalDouble.empty();
    }

    /** Where in the year it is, for the almanac. */
    default Optional<Calendar.Date> date(final Level level, final BlockPos world) {
        return Optional.empty();
    }
}
