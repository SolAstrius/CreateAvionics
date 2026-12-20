package ink.astrius.create_avionics.compat.projectatmosphere;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.AtmosphereSources;

import java.util.List;

/** Project Atmosphere: temperature, humidity, the weather's pressure and rain for the instruments. */
public final class ProjectAtmosphereModule implements CompatModule {

    @Override
    public String modId() {
        return "projectatmosphere";
    }

    @Override
    public void register() {
        AtmosphereSources.register(new ProjectAtmosphereSource());
    }

    @Override
    public List<Reflect.Need> needs() {
        final String instruments = "its weather on the instruments";
        return List.of(
                Reflect.Need.of(instruments, ProjectAtmosphereSource.SAMPLING, "getTemperatureC", "getHumidityPercent", "getPressureHpa"),
                Reflect.Need.of(instruments, ProjectAtmosphereSource.API, "getInstance", "getCurrentWeather"),
                Reflect.Need.of(instruments, ProjectAtmosphereSource.SNAPSHOT, "rainIntensity", "isSnowing"));
    }
}
