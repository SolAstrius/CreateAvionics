package ink.astrius.create_avionics.compat.sereneseasons;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.content.instrument.AtmosphereSources;

/** Serene Seasons: the almanac's calendar. */
public final class SereneSeasonsModule implements CompatModule {

    @Override
    public String modId() {
        return "sereneseasons";
    }

    @Override
    public void register() {
        AtmosphereSources.register(new SereneSeasonsSource());
    }
}
