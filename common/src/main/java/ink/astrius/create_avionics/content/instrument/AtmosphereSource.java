package ink.astrius.create_avionics.content.instrument;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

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

    /**
     * How far the weather moves the pressure from the standard atmosphere at this height, in
     * hectopascals: negative in a low, positive in a high. The barometer adds it to Sable's altitude
     * curve, which is what airships float on, so a source never replaces that curve.
     */
    default OptionalDouble pressureOffset(final Level level, final BlockPos world) {
        return OptionalDouble.empty();
    }

    /**
     * The velocity of the air at this point of the world, in metres per second. The open wind: walls
     * and hulls don't count. Asked on the server thread only.
     */
    default Optional<Vec3> wind(final Level level, final Vec3 world) {
        return Optional.empty();
    }

    /** What is falling here, if this source decides it; the sky above is checked by the instrument. */
    default Optional<Atmosphere.Precipitation> precipitation(final Level level, final BlockPos world) {
        return Optional.empty();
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
