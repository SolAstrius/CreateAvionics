package ink.astrius.create_avionics.compat.gng;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.compat.cc.PeripheralExtensions;
import ink.astrius.create_avionics.content.controller.Thrust;

import java.util.List;

/**
 * Create Aeronautics: Gadgets &amp; Gizmos (mod id {@code createthrusters}, with its library): which way
 * its thrusters and RCS thrusters push, its peripherals for blocks Avionics also serves composed onto
 * Avionics', and the exact held angles its library keeps on kinetic blocks, for the drivetrain.
 */
public final class GadgetsModule implements CompatModule {

    private static final String CC = "com.rieno.gadgetsandgizmos.compat.computercraft.";

    @Override
    public String modId() {
        return "createthrusters";
    }

    @Override
    public void register() {
        // Every block of a thruster cluster exhausts towards its facing and pushes the ship the other way: it is
        // a Sable propeller, applying getScaledThrust (ThrusterBlockEntity#sable$physicsTick)
        Thrust.register("createthrusters:thruster", (s, be) -> Thrust.propeller(s, false, false));
        Thrust.register("createthrusters:celebration_thruster", (s, be) -> Thrust.propeller(s, false, false));
        // ...and its RCS thrusters along the face they stand on, one way per named nozzle
        Thrust.register("createthrusters:rcs_thruster", (s, be) -> Thrust.gngRcs(s));
        Thrust.register("createthrusters:creative_rcs_thruster", (s, be) -> Thrust.gngRcs(s));
        PeripheralExtensions.register(GadgetsPeripherals::of);
    }

    @Override
    public List<Reflect.Need> needs() {
        return List.of(
                Reflect.Need.of("its peripherals on shared blocks", CC + "ExternalMachinePeripheral"),
                Reflect.Need.of("its wheel controls", CC + "WheelMountPeripheral"),
                Reflect.Need.of("its throttle lever methods", CC + "SimulatedThrottleLeverPeripheral"),
                Reflect.Need.of("its gearshift methods", CC + "DirectionalGearshiftPeripheral"),
                Reflect.Need.of("its claw through a rope winch", CC + "RopeWinchCablePeripheral"),
                Reflect.Need.of("its claw through a rope winch", CC + "RopeWinchPeripheralBridge"),
                Reflect.Need.of("exact angles in drivetrain()", "com.simibubi.create.content.kinetics.base.KineticBlockEntity",
                        "ct$hasHeldAngle", "ct$getAbsoluteRotationAngle"));
    }
}
