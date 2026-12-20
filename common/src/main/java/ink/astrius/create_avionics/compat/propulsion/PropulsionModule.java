package ink.astrius.create_avionics.compat.propulsion;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.controller.Thrust;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Create Propulsion: which way its thrusters, vector thrusters and RCS thrusters push. */
public final class PropulsionModule implements CompatModule {

    /** Set on every block of a multi-block thruster but its controller; only the controller pushes. */
    private static final String CONTROLLER_FIELD = "controllerPos";

    @Override
    public String modId() {
        return "createpropulsion";
    }

    @Override
    public void register() {
        Thrust.register("createpropulsion:rcs_thruster", (s, be) -> Thrust.rcs(s));
        Thrust.register("createpropulsion:single_rcs_thruster", (s, be) -> Thrust.singleRcs(s));
        // Thrusters push the ship towards their facing (ThrusterForceProvider)
        for (final String id : new String[]{"thruster", "ion_thruster", "solid_fuel_thruster", "creative_thruster"}) {
            Thrust.register("createpropulsion:" + id, (s, be) -> member(be) ? null : Thrust.along(s, false, false));
        }
        // ...and vector thrusters around it, tilted within a cone
        for (final String id : new String[]{"vector_thruster", "liquid_vector_thruster", "creative_vector_thruster"}) {
            Thrust.register("createpropulsion:" + id, (s, be) -> member(be) ? null : Thrust.along(s, false, true));
        }
    }

    /** Whether a thruster is an outer block of a bigger thruster; a block without the field pushes on its own. */
    private static boolean member(final BlockEntity be) {
        return Reflect.field(be, CONTROLLER_FIELD) != null;
    }
}
