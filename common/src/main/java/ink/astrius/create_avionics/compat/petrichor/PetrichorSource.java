package ink.astrius.create_avionics.compat.petrichor;

import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.Atmosphere;
import ink.astrius.create_avionics.content.instrument.AtmosphereSource;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

import java.util.OptionalDouble;

/**
 * Petrichor's rain, for the rain gauge. Petrichor grades vanilla's rain with one level for the
 * world, from drizzle (0) through rain and downpour to thunderstorm (3); the gauge reads it where
 * vanilla rains, as millimetres per hour between those of the four kinds.
 */
final class PetrichorSource implements AtmosphereSource {

    static final String STORM_DATA = "com.pockyl.petrichor.weather.StormData";
    /** Millimetres per hour at levels 0 to 3: drizzle, rain, downpour, thunderstorm. */
    private static final double[] RATE = {0.5, 2.5, 8, 16};

    @Override
    public String id() {
        return "petrichor";
    }

    @Override
    public int priority() {
        return 50;
    }

    @Override
    public OptionalDouble precipitationRate(final Level level, final BlockPos world) {
        if (!(level instanceof final ServerLevel server) || Atmosphere.vanillaPrecipitation(level, world) != Atmosphere.Precipitation.RAIN) {
            return OptionalDouble.empty();
        }
        final Object data = Reflect.callStatic(STORM_DATA, "get", server);
        if (data == null || !(Reflect.call(data, "rainLevel") instanceof final Float raw)) {
            return OptionalDouble.empty();
        }
        final double at = Mth.clamp(raw, 0, RATE.length - 1);
        final int below = Math.min((int) at, RATE.length - 2);
        return OptionalDouble.of(Mth.lerp(at - below, RATE[below], RATE[below + 1]));
    }
}
