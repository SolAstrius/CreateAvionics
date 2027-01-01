package ink.astrius.create_avionics.compat.pmweather;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.AtmosphereSources;

import java.util.List;

/**
 * ProtoManly's Weather: temperature, humidity, the weather's pressure, precipitation, wind and
 * its calendar for the instruments.
 */
public final class PmWeatherModule implements CompatModule {

    @Override
    public String modId() {
        return "pmweather";
    }

    @Override
    public void register() {
        AtmosphereSources.register(new PmWeatherSource());
    }

    @Override
    public List<Reflect.Need> needs() {
        final String instruments = "its weather on the instruments";
        return List.of(
                Reflect.Need.of(instruments, PmWeatherSource.EVENTS, "MANAGERS"),
                Reflect.Need.of(instruments, PmWeatherSource.ENGINE, "samplePoint", "getHumidity", "getPressureAtHeight", "getPrecipitationType"),
                Reflect.Need.of(instruments, PmWeatherSource.ENGINE + "$AtmosphericDataPoint", "temperature", "dewpoint", "pressure"),
                Reflect.Need.of(instruments, "dev.protomanly.pmweather.weather.WeatherHandler", "getPrecipitation"),
                Reflect.Need.of(instruments, PmWeatherSource.CONFIG, "validDimensions"),
                Reflect.Need.of("its wind in the velocity sensor's airspeed", PmWeatherSource.WIND, "getWind"),
                Reflect.Need.of("its calendar on the almanac", PmWeatherSource.CONFIG, "doSeasons", "monthLength"),
                Reflect.Need.of("its calendar on the almanac", PmWeatherSource.SEASONS, "getMonth", "getDayInMonth"));
    }
}
