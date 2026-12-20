package ink.astrius.create_avionics.compat.propulsion;

import ink.astrius.create_avionics.compat.CompatModule;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.compat.cc.PeripheralComposition;
import ink.astrius.create_avionics.compat.cc.PeripheralExtensions;
import ink.astrius.create_avionics.content.controller.Thrust;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;

/**
 * Create Propulsion: which way its thrusters, vector thrusters and RCS thrusters push, and its
 * redstone transmission handed back to redstone ({@link RedstoneTransmissionControl}).
 */
public final class PropulsionModule implements CompatModule {

    /** Set on every block of a multi-block thruster but its controller; only the controller pushes. */
    private static final String CONTROLLER_FIELD = "controllerPos";

    private static final String TRANSMISSION = "dev.propulsionteam.propulsionsimulated.content.redstone_transmission.RedstoneTransmissionBlockEntity";
    private static final ResourceLocation TRANSMISSION_ID = ResourceLocation.parse("createpropulsion:redstone_transmission_block_entity");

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
        // releaseSignal and isExternallyControlled, added to Propulsion's own transmission peripheral
        PeripheralComposition.register(() -> BuiltInRegistries.BLOCK_ENTITY_TYPE.get(TRANSMISSION_ID));
        PeripheralExtensions.register(RedstoneTransmissionControl::of);
    }

    @Override
    public List<Reflect.Need> needs() {
        // The mixin reaches these; without them the transmission ignores redstone on a bridged ship again
        return List.of(Reflect.Need.of("the redstone transmission following redstone on a bridged ship",
                TRANSMISSION, "setShiftFromPeripheral", "tick"));
    }

    /** Whether a thruster is an outer block of a bigger thruster; a block without the field pushes on its own. */
    private static boolean member(final BlockEntity be) {
        return Reflect.field(be, CONTROLLER_FIELD) != null;
    }
}
