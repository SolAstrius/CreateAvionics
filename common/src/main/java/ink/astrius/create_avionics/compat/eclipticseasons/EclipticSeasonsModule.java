package ink.astrius.create_avionics.compat.eclipticseasons;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.AtmosphereSources;

import java.util.List;

/** Ecliptic Seasons: the almanac's solar terms, and its regional weather for the instruments. */
public final class EclipticSeasonsModule implements CompatModule {

    @Override
    public String modId() {
        return "eclipticseasons";
    }

    @Override
    public void register() {
        AtmosphereSources.register(new EclipticSeasonsSource());
    }

    @Override
    public List<Reflect.Need> needs() {
        return List.of(
                Reflect.Need.of("its solar terms on the almanac", EclipticSeasonsSource.API,
                        "getInstance", "isSeasonEnabled", "getSolarTerm", "getDayInTerm", "getLastingDaysOfEachTerm"),
                Reflect.Need.of("its regional weather on the rain gauge, barometer and hygrometer", EclipticSeasonsSource.API,
                        "hasLocalWeather", "isRainAt", "isSnowAt", "isThunderAt", "isRainingOrSnowing", "isThundering",
                        "getBaseHumidity"));
    }
}
