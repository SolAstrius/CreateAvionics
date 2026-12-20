package ink.astrius.create_avionics.content.controller;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    void anyModsCamelCasePrefixGoes() {
        assertEquals("physics_bogey", ShipBridge.handleType("Simurail_PhysicsBogey"));
        assertEquals("track_switch", ShipBridge.handleType("Simurail_TrackSwitch"));
        // a plain snake-case type with an underscore keeps all of it
        assertEquals("propeller_bearing", ShipBridge.handleType("propeller_bearing"));
    }

    @Test
    void carNamesBecomeHandleWords() {
        assertEquals("dining_car", ShipBridge.snake("Dining Car"));
        assertEquals("loco_1", ShipBridge.snake("Loco 1"));
        assertEquals("", ShipBridge.snake("  !!"));
    }

    @Test
    void oddInputStillGivesAName() {
        assertEquals("fe_cable", ShipBridge.handleType("FECable"));
        assertEquals("peripheral", ShipBridge.handleType("::"));
    }

    @Test
    void oldSpellingsAreThe070NamesOfRenamedTypes() {
        assertTrue(ShipBridge.oldSpelling("Create_SequencedGearshift", "ship_Create_SequencedGearshift_7"));
        assertTrue(ShipBridge.oldSpelling("create:clutch", "ship_create:clutch_0"));
        assertTrue(ShipBridge.oldSpelling("Create_Stressometer", "ship_Create_Stressometer_fore_port_2"));
    }

    @Test
    void namesTheSpellingDidNotChangeAreNotOld() {
        // the type is already spelled as handles spell it: a rename there is a bow or role change
        assertFalse(ShipBridge.oldSpelling("thermometer", "ship_thermometer_3"));
        // already renamed
        assertFalse(ShipBridge.oldSpelling("Create_SequencedGearshift", "ship_sequenced_gearshift_7"));
        // another vehicle's prefix was never a 0.7.0 name
        assertFalse(ShipBridge.oldSpelling("Create_SequencedGearshift", "train_wagon_1_Create_SequencedGearshift_0"));
    }
}
