package ink.astrius.create_avionics.compat.gng;

import dan200.computercraft.api.peripheral.IPeripheral;
import ink.astrius.create_avionics.compat.Reflect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Gadgets &amp; Gizmos' peripherals for Simulated, Aeronautics and Offroad blocks that Avionics also
 * gives a peripheral. Both register one for the same block and only the first registered is used,
 * which is Avionics', so these are handed to {@code PeripheralExtensions} and composed onto ours:
 * a computer gets Avionics' methods and G&amp;G's ({@code getStatus}, the claw through a rope winch,
 * the wheel controls) and G&amp;G's type names. Built by class name, the way G&amp;G builds them itself,
 * so Gadgets &amp; Gizmos isn't a build dependency.
 */
public final class GadgetsPeripherals {

    private static final String PACKAGE = "com.rieno.gadgetsandgizmos.compat.computercraft.";
    private static final String MACHINE = PACKAGE + "ExternalMachinePeripheral";
    private static final String WINCH_BRIDGE = PACKAGE + "RopeWinchPeripheralBridge";

    /** How G&amp;G builds its peripheral for one block entity type: its class, and the type it passes, if any. */
    private record Made(String className, @Nullable String type) {
    }

    /** As G&amp;G's own registration pairs block entities with its peripherals. */
    private static final Map<String, Made> BY_BLOCK_ENTITY = Map.ofEntries(
            Map.entry("simulated:laser_pointer", new Made(MACHINE, "laser_pointer")),
            Map.entry("simulated:laser_sensor", new Made(MACHINE, "laser_sensor")),
            Map.entry("simulated:ir_sensor", new Made(MACHINE, "laser_sensor")),
            Map.entry("simulated:analogue_transmission", new Made(MACHINE, "analogue_transmission")),
            Map.entry("simulated:simple", new Made(MACHINE, "analogue_transmission")),
            Map.entry("simulated:optical_sensor", new Made(MACHINE, "optical_sensor")),
            Map.entry("simulated:docking_connector", new Made(MACHINE, "docking_connector")),
            Map.entry("simulated:altitude_sensor", new Made(MACHINE, "altitude_sensor")),
            Map.entry("aeronautics:adjustable_burner", new Made(MACHINE, "hot_air_burner")),
            Map.entry("aeronautics:steam_vent", new Made(MACHINE, "steam_vent")),
            Map.entry("aeronautics:mounted_potato_cannon", new Made(MACHINE, "mounted_potato_cannon")),
            Map.entry("simulated:throttle_lever", new Made(PACKAGE + "SimulatedThrottleLeverPeripheral", null)),
            Map.entry("simulated:directional_gearshift", new Made(PACKAGE + "DirectionalGearshiftPeripheral", null)),
            Map.entry("offroad:wheel_mount", new Made(PACKAGE + "WheelMountPeripheral", null)),
            Map.entry("simulated:rope_winch", new Made(PACKAGE + "RopeWinchCablePeripheral", null)));

    private GadgetsPeripherals() {
    }

    /** G&amp;G's peripheral for this block, or null if G&amp;G has none for it or can't build one. */
    public static @Nullable IPeripheral of(final BlockEntity blockEntity) {
        final ResourceLocation id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType());
        final Made made = id == null ? null : BY_BLOCK_ENTITY.get(id.toString());
        if (made == null) {
            return null;
        }
        final Object built;
        if (made.className().endsWith("RopeWinchCablePeripheral")) {
            // G&G reaches its claw through the winch, which it gives an interface of its own
            built = Reflect.isInstance(WINCH_BRIDGE, blockEntity) ? Reflect.construct(made.className(), blockEntity) : null;
        } else if (made.type() != null) {
            built = Reflect.construct(made.className(), blockEntity, made.type());
        } else {
            built = Reflect.construct(made.className(), blockEntity);
        }
        return built instanceof final IPeripheral peripheral ? peripheral : null;
    }
}
