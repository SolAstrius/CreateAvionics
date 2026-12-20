package ink.astrius.create_avionics.compat.coldsweat;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.AtmosphereSources;

import java.util.List;

/** Cold Sweat: the thermometer reads its world temperature. */
public final class ColdSweatModule implements CompatModule {

    @Override
    public String modId() {
        return "cold_sweat";
    }

    @Override
    public void register() {
        AtmosphereSources.register(new ColdSweatSource());
    }

    @Override
    public List<Reflect.Need> needs() {
        return List.of(
                Reflect.Need.of("its temperature on the thermometer", ColdSweatSource.WORLD, "getTemperatureAt"),
                Reflect.Need.of("its temperature on the thermometer", ColdSweatSource.TEMPERATURE, "convert"),
                Reflect.Need.of("its temperature on the thermometer", ColdSweatSource.UNITS, "MC", "C"));
    }
}
