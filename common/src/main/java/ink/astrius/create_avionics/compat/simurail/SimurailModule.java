package ink.astrius.create_avionics.compat.simurail;

import ink.astrius.create_avionics.compat.Compat;
import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.controller.Couplers;

import java.util.List;

/** Create Simurail: its automatic couplers join cars into trains, and its couplers and physics rollers get peripherals. */
public final class SimurailModule implements CompatModule {

    private static final String COUPLER = "com.crystaelix.simurail.content.automatic_coupler.AutomaticCoupler";
    private static final String COUPLER_BE = "com.crystaelix.simurail.content.automatic_coupler.AutomaticCouplerBlockEntity";
    private static final String ROLLER_BE = "com.crystaelix.simurail.content.physics_roller.PhysicsRollerBlockEntity";

    @Override
    public String modId() {
        return "simurail";
    }

    @Override
    public void register() {
        Couplers.register(new Couplers.Kind(COUPLER, "getCouplerPartnerSubLevelID", "getCouplerPartner", null));
        Compat.peripheral("simurail:coupler", CouplerPeripheral::of);
        Compat.peripheral("simurail:copycat_coupler", CouplerPeripheral::of);
        Compat.peripheral("simurail:physics_roller", PhysicsRollerPeripheral::of);
    }

    @Override
    public List<Reflect.Need> needs() {
        return List.of(
                Reflect.Need.of("trains coupled by automatic couplers", COUPLER_BE,
                        "getCouplerPartnerSubLevelID", "getCouplerPartner"),
                Reflect.Need.of("the automatic_coupler peripheral", COUPLER_BE,
                        "getCouplerType", "getCouplerLength", "getGangwayPartner", "getConnectedBogeyPos",
                        "getCouplerJointPos", "tryDisconnectGangway"),
                Reflect.Need.of("the physics_roller peripheral", ROLLER_BE, "visualSpeed", "getMaterialSources", "bogeyPos"));
    }
}
