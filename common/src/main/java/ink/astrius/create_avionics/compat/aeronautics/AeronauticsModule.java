package ink.astrius.create_avionics.compat.aeronautics;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.content.controller.Thrust;

/** Create: Aeronautics: which way its propellers push. Its peripherals come through Simulated's service. */
public final class AeronauticsModule implements CompatModule {

    @Override
    public String modId() {
        return "aeronautics";
    }

    @Override
    public void register() {
        // Propellers push along their facing, either way with the spin; the gyroscopic one tilts
        Thrust.register("aeronautics:propeller_bearing", (s, be) -> Thrust.along(s, true, false));
        Thrust.register("aeronautics:gyroscopic_propeller_bearing", (s, be) -> Thrust.along(s, true, true));
        Thrust.register("aeronautics:andesite_propeller", (s, be) -> Thrust.along(s, true, false));
        Thrust.register("aeronautics:wooden_propeller", (s, be) -> Thrust.along(s, true, false));
        Thrust.register("aeronautics:smart_propeller", (s, be) -> Thrust.along(s, true, false));
    }
}
