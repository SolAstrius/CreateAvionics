package ink.astrius.create_avionics.compat.loconautics;

import ink.astrius.create_avionics.compat.Compat;
import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.controller.Couplers;

import java.util.List;

/**
 * Create: Loconautics: its knuckles join cars into trains, it says which sub-levels are its train
 * cars and what else couples them (screw links, cables, ropes), and its knuckles get a peripheral.
 */
public final class LoconauticsModule implements CompatModule {

    private static final String KNUCKLE = "com.lycoris.loconautics.content.knuckle.KnuckleBlockEntity";

    @Override
    public String modId() {
        return "loconautics";
    }

    @Override
    public void register() {
        Couplers.register(new Couplers.Kind(KNUCKLE, "getPartnerSubLevelId", "getPartnerLocalPos", "isConnected"));
        Compat.railCars(new LoconauticsTrains());
        Compat.peripheral("loconautics:knuckle", KnucklePeripheral::of);
    }

    @Override
    public List<Reflect.Need> needs() {
        return List.of(
                Reflect.Need.of("trains coupled by knuckles", KNUCKLE,
                        "getPartnerSubLevelId", "getPartnerLocalPos", "isConnected"),
                Reflect.Need.of("the knuckle peripheral", KNUCKLE, "isRedstoneLocked", "isReleasing", "hingePlot"),
                Reflect.Need.of("uncouple()", "com.lycoris.loconautics.content.knuckle.KnuckleConnectionManager", "disconnect"),
                Reflect.Need.of("its cars as rail cars", "com.lycoris.loconautics.trainphysics.state.SableTrainRegistry", "bySubLevel"),
                Reflect.Need.of("trains coupled by screw links, cables and ropes",
                        "com.lycoris.loconautics.trainphysics.TrainConsist", "neighbours"));
    }
}
