package ink.astrius.create_avionics.compat.petrichor;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.instrument.AtmosphereSources;

import java.util.List;

/** Petrichor: Rain &amp; Storms: how hard it rains, for the rain gauge. */
public final class PetrichorModule implements CompatModule {

    @Override
    public String modId() {
        return "petrichor";
    }

    @Override
    public void register() {
        AtmosphereSources.register(new PetrichorSource());
    }

    @Override
    public List<Reflect.Need> needs() {
        return List.of(Reflect.Need.of("its rain on the rain gauge", PetrichorSource.STORM_DATA, "get", "rainLevel"));
    }
}
