package ink.astrius.create_avionics.compat.aeronautics;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.content.controller.Thrust;
import net.minecraft.core.Direction;

/** Create: Aeronautics: which way its propellers push. Its peripherals come through Simulated's service. */
public final class AeronauticsModule implements CompatModule {

    @Override
    public String modId() {
        return "aeronautics";
    }

    @Override
    public void register() {
        // Propellers push away from their facing while their thrust is positive; the gyroscopic one tilts
        Thrust.register("aeronautics:propeller_bearing", (s, be) -> Thrust.propeller(s, true, false));
        Thrust.register("aeronautics:gyroscopic_propeller_bearing", (s, be) -> Thrust.propeller(s, true, true));
        Thrust.register("aeronautics:andesite_propeller", (s, be) -> Thrust.propeller(s, true, false));
        Thrust.register("aeronautics:wooden_propeller", (s, be) -> Thrust.propeller(s, true, false));
        // The smart propeller has no facing: it always points up, and its hinge tilts it to stay so
        Thrust.register("aeronautics:smart_propeller", (s, be) -> Thrust.propeller(Direction.UP, true, true));
    }
}
