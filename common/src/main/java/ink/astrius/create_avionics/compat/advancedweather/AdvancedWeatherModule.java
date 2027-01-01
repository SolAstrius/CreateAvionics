package ink.astrius.create_avionics.compat.advancedweather;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.AtmosphereSources;

import java.util.List;

/** Advanced Weather: temperature, humidity, the weather's pressure, precipitation and wind for the instruments. */
public final class AdvancedWeatherModule implements CompatModule {

    @Override
    public String modId() {
        return "advancedweather";
    }

    @Override
    public void register() {
        AtmosphereSources.register(new AdvancedWeatherSource());
    }

    @Override
    public List<Reflect.Need> needs() {
        final String instruments = "its weather on the instruments";
        final String barometer = "its highs and lows on the barometer";
        return List.of(
                Reflect.Need.of(instruments, AdvancedWeatherSource.API, "getLocalTemperature", "getLocalHumidity", "getCurrentWeather"),
                Reflect.Need.of(instruments, AdvancedWeatherSource.WEATHER, "precipitation"),
                Reflect.Need.of("its wind in the velocity sensor's airspeed", AdvancedWeatherSource.API, "getWindVelocity"),
                Reflect.Need.of(barometer, AdvancedWeatherSource.API, "getAtmosphere"),
                Reflect.Need.of(barometer, AdvancedWeatherSource.SNAPSHOT, "pressure"),
                Reflect.Need.of(barometer, AdvancedWeatherSource.PROFILE, "of", "pNominal"));
    }
}
