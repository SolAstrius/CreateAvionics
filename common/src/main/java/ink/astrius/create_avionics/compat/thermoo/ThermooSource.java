package ink.astrius.create_avionics.compat.thermoo;

import ink.astrius.create_avionics.content.instrument.AtmosphereSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.OptionalDouble;

/** Thermoo's environment: temperature and humidity from whatever mods plug into Thermoo. */
public final class ThermooSource implements AtmosphereSource {

    @Override
    public String id() {
        return "thermoo";
    }

    @Override
    public int priority() {
        return 100;
    }

    @Override
    public OptionalDouble temperature(final Level level, final BlockPos world) {
        return ThermooAtmosphere.temperature(level, world);
    }

    @Override
    public OptionalDouble humidity(final Level level, final BlockPos world) {
        return ThermooAtmosphere.humidity(level, world);
    }
}
