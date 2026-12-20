package ink.astrius.create_avionics.compat.thermoo;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.content.instrument.AtmosphereSources;

/** Thermoo: temperature and humidity for the instruments. */
public final class ThermooModule implements CompatModule {

    @Override
    public String modId() {
        return "thermoo";
    }

    @Override
    public void register() {
        AtmosphereSources.register(new ThermooSource());
    }
}
