package ink.astrius.create_avionics.content.controller;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HandleTypeTest {

    @Test
    void plainTypesStayAsTheyAre() {
        assertEquals("propeller_bearing", ShipBridge.handleType("propeller_bearing"));
        assertEquals("rcs_thruster", ShipBridge.handleType("rcs_thruster"));
    }

    @Test
    void genericPeripheralsLoseTheirNamespace() {
        assertEquals("clutch", ShipBridge.handleType("create:clutch"));
        assertEquals("chest", ShipBridge.handleType("minecraft:chest"));
    }

    @Test
    void createTypesBecomeSnakeCase() {
        assertEquals("sequenced_gearshift", ShipBridge.handleType("Create_SequencedGearshift"));
        assertEquals("rotation_speed_controller", ShipBridge.handleType("Create_RotationSpeedController"));
        assertEquals("stressometer", ShipBridge.handleType("Create_Stressometer"));
    }

    @Test
    void oddInputStillGivesAName() {
        assertEquals("fe_cable", ShipBridge.handleType("FECable"));
        assertEquals("peripheral", ShipBridge.handleType("::"));
    }
}
