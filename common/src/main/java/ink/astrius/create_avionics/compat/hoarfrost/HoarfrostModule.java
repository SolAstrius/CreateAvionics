package ink.astrius.create_avionics.compat.hoarfrost;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.AtmosphereSources;

import java.util.List;

/** Hoarfrost: Snow &amp; Blizzards: how hard it snows, for the rain gauge. */
public final class HoarfrostModule implements CompatModule {

    @Override
    public String modId() {
        return "hoarfrost";
    }

    @Override
    public void register() {
        AtmosphereSources.register(new HoarfrostSource());
    }

    @Override
    public List<Reflect.Need> needs() {
        return List.of(Reflect.Need.of("its snow on the rain gauge", HoarfrostSource.SNOW_DATA, "get", "currentKind"));
    }
}
