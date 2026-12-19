package ink.astrius.create_avionics.content.controller;

import dan200.computercraft.api.lua.IArguments;
import dan200.computercraft.api.lua.ILuaContext;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IDynamicPeripheral;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.core.methods.PeripheralMethod;
import dan200.computercraft.shared.computer.core.ServerContext;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The controller as the network sees it, under {@code <prefix>_avionics_controller}: its own
 * methods (parts, drivetrain, transponder) and none of the wired modem's. A computer placed
 * against the controller gets the modem itself, which rednet can open; computers elsewhere on
 * the network get this, so they don't see every controller on a train as a modem they can't
 * receive through.
 */
final class ControllerFacePeripheral implements IDynamicPeripheral {

    /** The Lua methods {@link AvionicsControllerPeripheral} declares itself, not the ones it inherits from the modem. */
    private static final Set<String> OWN = own();

    private record Entry(Object target, PeripheralMethod method) {
    }

    private final AvionicsControllerBlockEntity controller;
    private final List<Entry> entries = new ArrayList<>();
    private final String[] names;

    /** Built on the server thread, from the controller's own peripheral. */
    ControllerFacePeripheral(final AvionicsControllerBlockEntity controller, final MinecraftServer server) {
        this.controller = controller;
        final List<String> names = new ArrayList<>();
        ServerContext.get(server).peripheralMethods().forEachMethod(controller.peripheral(), (target, name, method, info) -> {
            if (OWN.contains(name)) {
                this.entries.add(new Entry(target, method));
                names.add(name);
            }
        });
        this.names = names.toArray(String[]::new);
    }

    private static Set<String> own() {
        final Set<String> out = new HashSet<>();
        for (final Method m : AvionicsControllerPeripheral.class.getDeclaredMethods()) {
            if (m.isAnnotationPresent(LuaFunction.class)) {
                out.add(m.getName());
            }
        }
        return Set.copyOf(out);
    }

    @Override
    public String[] getMethodNames() {
        return this.names;
    }

    @Override
    public MethodResult callMethod(final IComputerAccess computer, final ILuaContext context, final int method,
                                   final IArguments arguments) throws LuaException {
        final Entry e = this.entries.get(method);
        return e.method().apply(e.target(), context, computer, arguments);
    }

    @Override
    public String getType() {
        return AvionicsControllerPeripheral.TYPE;
    }

    @Override
    public Object getTarget() {
        return this.controller;
    }

    @Override
    public boolean equals(final @Nullable IPeripheral other) {
        return other instanceof final ControllerFacePeripheral o && o.controller == this.controller;
    }
}
