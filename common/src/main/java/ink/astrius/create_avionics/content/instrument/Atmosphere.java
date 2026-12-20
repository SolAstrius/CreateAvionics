package ink.astrius.create_avionics.content.instrument;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.joml.Vector3d;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * What the instruments measure. Every reading is taken at the block's world position, projected out
 * of any Sable sub-level, so an instrument on an airship reads the air the airship is flying through.
 * <p>
 * Instruments never talk to a climate mod directly: temperature, humidity, precipitation and the
 * weather's effect on pressure come from the registered {@link AtmosphereSources}, in priority
 * order, and fall back to an estimate from vanilla data. Pressure itself always follows Sable's
 * dimension physics (the same value airship buoyancy uses); a source only shifts it for weather.
 */
public final class Atmosphere {

    /** Sea-level pressure that Sable's pressure fraction of 1.0 corresponds to. */
    public static final double SEA_LEVEL_HPA = 1013.25;
    /** Pressure drop under rain and thunder, on top of Sable's altitude curve. */
    private static final double RAIN_HPA = -8;
    private static final double THUNDER_HPA = -22;

    private Atmosphere() {
    }

    public record Reading(double value, String source) {
    }

    public enum Precipitation {
        NONE, RAIN, SNOW
    }

    /** The block's position in the world, outside any Sable sub-level. */
    public static BlockPos worldPos(final Level level, final BlockPos pos) {
        final Vector3d world = Sable.HELPER.projectOutOfSubLevel(level, JOMLConversion.atCenterOf(pos));
        return BlockPos.containing(world.x, world.y, world.z);
    }

    /** Air temperature in degrees Celsius. */
    public static Reading temperature(final Level level, final BlockPos world) {
        final Optional<Reading> sourced = AtmosphereSources.first(s -> s.temperature(level, world));
        if (sourced.isPresent()) {
            return sourced.get();
        }
        // Vanilla biome temperature, cooled above y = 80 the way vanilla does (minus its noise).
        // Roughly 0 at the snow line (0.15), 13 in plains (0.8), 37 in deserts (2.0), plus a few
        // degrees of day/night swing.
        final float biome = level.getBiome(world).value().getBaseTemperature()
                - Math.max(0, world.getY() - 80) * 0.05f / 40f;
        final double day = Math.cos(2 * Math.PI * ((level.getDayTime() % 24000) - 8000) / 24000.0);
        final double sky = level.canSeeSky(world) ? 1 : 0.3;
        return new Reading(20 * biome - 3 + 3 * day * sky, "vanilla");
    }

    /** Relative humidity, 0..1. */
    public static Reading humidity(final Level level, final BlockPos world) {
        final Optional<Reading> sourced = AtmosphereSources.first(s -> s.humidity(level, world));
        if (sourced.isPresent()) {
            return new Reading(Mth.clamp(sourced.get().value(), 0, 1), sourced.get().source());
        }
        final Holder<Biome> biome = level.getBiome(world);
        double rh = Mth.clamp(InstrumentSources.downfall.applyAsDouble(biome.value()), 0, 1) * 0.8 + 0.1;
        if (level.isRainingAt(world.above()) || level.isRainingAt(world)) {
            rh = Math.max(rh, 0.95);
        }
        return new Reading(rh, "vanilla");
    }

    /**
     * Static pressure in hectopascals: Sable's altitude curve, shifted by the weather. A source's
     * offset when one answers (the reading then names that source), otherwise a drop that follows
     * the dimension's rain and thunder, under a roof or in a dry biome too.
     */
    public static Reading pressure(final Level level, final BlockPos world) {
        final double fraction = DimensionPhysicsData.getAirPressure(level, JOMLConversion.atCenterOf(world));
        final double hpa = fraction * SEA_LEVEL_HPA;
        final Optional<Reading> offset = AtmosphereSources.first(s -> s.pressureOffset(level, world));
        if (offset.isPresent()) {
            return new Reading(hpa + offset.get().value(), offset.get().source());
        }
        // Pressure is a property of the air mass, not of what lands on the block: a barometer
        // indoors or in a desert still feels the storm. The rain and thunder levels ramp in and
        // out with the weather, so the needle moves smoothly instead of jumping.
        final double rain = level.getRainLevel(1.0f);
        final double thunder = level.getThunderLevel(1.0f);
        return new Reading(hpa + rain * RAIN_HPA + thunder * (THUNDER_HPA - RAIN_HPA), "sable");
    }

    /** What is falling on the block: nothing under a roof; otherwise a source's answer, or vanilla's. */
    public static Precipitation precipitation(final Level level, final BlockPos world) {
        if (!level.canSeeSky(world.above())) {
            return Precipitation.NONE;
        }
        return AtmosphereSources.precipitation(level, world).orElseGet(() -> vanillaPrecipitation(level, world));
    }

    /**
     * What vanilla weather drops on the block: rain or snow by the biome, nothing under a roof or in
     * clear weather. For sources that only grade vanilla's rain or snow.
     */
    public static Precipitation vanillaPrecipitation(final Level level, final BlockPos world) {
        final BlockPos sky = world.above();
        if (!level.isRaining() || !level.canSeeSky(sky)) {
            return Precipitation.NONE;
        }
        return switch (level.getBiome(sky).value().getPrecipitationAt(sky)) {
            case RAIN -> Precipitation.RAIN;
            case SNOW -> Precipitation.SNOW;
            case NONE -> Precipitation.NONE;
        };
    }

    /** Precipitation rate in millimetres per hour (as liquid water for snow). */
    public static Reading precipitationRate(final Level level, final BlockPos world) {
        if (!level.canSeeSky(world.above())) {
            return new Reading(0, "vanilla");
        }
        final Optional<Reading> sourced = AtmosphereSources.first(s -> s.precipitationRate(level, world));
        if (sourced.isPresent()) {
            return new Reading(Math.max(0, sourced.get().value()), sourced.get().source());
        }
        final Precipitation type = vanillaPrecipitation(level, world);
        if (type == Precipitation.NONE) {
            return new Reading(0, "vanilla");
        }
        final double rate = level.isThundering() ? 8 : 2.5;
        return new Reading(type == Precipitation.SNOW ? rate * 0.5 : rate, "vanilla");
    }
}
