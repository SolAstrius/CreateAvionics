package ink.astrius.create_avionics.content.goggles;

import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.core.computer.ComputerSide;
import dan200.computercraft.shared.computer.blocks.AbstractComputerBlockEntity;
import dan200.computercraft.shared.computer.core.ServerComputer;
import dan200.computercraft.shared.computer.core.ServerContext;
import dan200.computercraft.shared.peripheral.modem.wired.CableBlockEntity;
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemFullBlockEntity;
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemPeripheral;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.controller.AvionicsControllerBlockEntity;
import ink.astrius.create_avionics.content.controller.ShipBridge;
import ink.astrius.create_avionics.content.controller.ShipControllers;
import ink.astrius.create_avionics.content.controller.ShipScan;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * What goggles show about the block at a position, as a computer sees it: every name it goes by
 * (the ship bridge's, each wired modem's next to it, a computer's side), where each comes from, its
 * peripheral types, where a bridged part sits, and which computers reach it. Server side; CC keeps
 * these names only on the server. Styled like Create's own goggle lines: a white header, names in
 * gold, grey labels with aqua values, indented to clear the goggles icon.
 */
public final class PeripheralNamesLookup {

    private static final String HEADER = "    ";
    private static final String NAME = "     ";
    private static final String DETAIL = "      ";
    private static final int MAX_COMPUTERS = 8;

    private PeripheralNamesLookup() {
    }

    public static List<Component> at(final ServerLevel level, final BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return List.of();
        }
        final List<Component> names = new ArrayList<>();
        // The networks the block is published on, and computers it touches, to say who reaches it
        final Set<Object> networks = Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<Integer> computers = new TreeSet<>();

        final AvionicsControllerBlockEntity controller = ShipControllers.bridging(pos);
        if (controller != null) {
            names.add(name(controller.bridge().names().get(pos)));
            final Map<String, Object> part = controller.parts().at(pos);
            if (part != null) {
                final MutableComponent where = detail("create_avionics.goggles.on", value(String.valueOf(part.get("car"))));
                if (part.get("zone") instanceof final String zone && !"centre".equals(zone)) {
                    where.append(Component.literal(", ").withStyle(ChatFormatting.GRAY))
                            .append(Component.translatable("create_avionics.goggles.zone", value(zone)).withStyle(ChatFormatting.GRAY));
                }
                if (part.get("faces") instanceof final String faces) {
                    where.append(Component.literal(", ").withStyle(ChatFormatting.GRAY))
                            .append(Component.translatable("create_avionics.goggles.faces", value(faces)).withStyle(ChatFormatting.GRAY));
                }
                names.add(where);
            }
            networkOf(controller.bridge(), networks);
        }

        for (final Direction dir : Direction.values()) {
            final BlockPos next = pos.relative(dir);
            if (!level.isLoaded(next)) {
                continue;
            }
            final BlockEntity be = level.getBlockEntity(next);
            // The face of the neighbour that touches this block
            final Direction toward = dir.getOpposite();
            if (be instanceof CableBlockEntity && modemFacing(be) == toward) {
                final String name = connectedName(Reflect.field(be, "peripheral"));
                if (name != null) {
                    names.add(name(name));
                    names.add(detail("create_avionics.goggles.via_modem", value(dirName(dir))));
                    networkOf(Reflect.field(be, "cable"), networks);
                }
            } else if (be instanceof WiredModemFullBlockEntity) {
                if (Reflect.field(be, "peripherals") instanceof final Object[] faces && faces.length > toward.ordinal()) {
                    final String name = connectedName(faces[toward.ordinal()]);
                    if (name != null) {
                        names.add(name(name));
                        names.add(detail("create_avionics.goggles.via_modem", value(dirName(dir))));
                        networkOf(Reflect.field(be, "element"), networks);
                    }
                }
            } else if (be instanceof final AbstractComputerBlockEntity computer) {
                final ServerComputer sc = computer.getServerComputer();
                // CC's own mapping from a world direction to the computer's side (turtles remap theirs)
                if (sc != null && Reflect.callDeclared(computer, "remapToLocalSide", toward) instanceof final ComputerSide side
                        && sc.getPeripheral(side) != null) {
                    names.add(name(side.getName()));
                    final String label = sc.getLabel();
                    names.add(detail("create_avionics.goggles.side_of", value("#" + sc.getID()
                            + (label == null || label.isBlank() ? "" : " " + label))));
                    computers.add(sc.getID());
                }
            }
        }
        if (names.isEmpty()) {
            return List.of();
        }

        final List<Component> out = new ArrayList<>();
        out.add(Component.literal(HEADER).append(Component.translatable("create_avionics.goggles.header")).withStyle(ChatFormatting.WHITE));
        out.addAll(names);
        final IPeripheral peripheral = ShipScan.lookup.apply(level, pos);
        if (peripheral != null) {
            final Set<String> types = new LinkedHashSet<>();
            types.add(ShipBridge.handleType(peripheral.getType()));
            peripheral.getAdditionalTypes().forEach(t -> types.add(ShipBridge.handleType(t)));
            out.add(labelled("create_avionics.goggles.types", String.join(", ", types)));
        }
        computers.addAll(reaching(level, networks));
        if (!computers.isEmpty()) {
            final List<String> ids = computers.stream().limit(MAX_COMPUTERS).map(id -> "#" + id).toList();
            out.add(labelled("create_avionics.goggles.reached_by",
                    String.join(", ", ids) + (computers.size() > MAX_COMPUTERS ? ", ..." : "")));
        }
        return out;
    }

    private static Component name(final String name) {
        return Component.literal(NAME + name).withStyle(ChatFormatting.GOLD);
    }

    private static MutableComponent detail(final String key, final Component arg) {
        return Component.literal(DETAIL).append(Component.translatable(key, arg)).withStyle(ChatFormatting.GRAY);
    }

    private static Component labelled(final String key, final String value) {
        return Component.literal(NAME).append(Component.translatable(key, value(value))).withStyle(ChatFormatting.GRAY);
    }

    private static Component value(final String text) {
        return Component.literal(text).withStyle(ChatFormatting.AQUA);
    }

    private static Component dirName(final Direction dir) {
        return Component.translatable("create_avionics.goggles.direction." + dir.getSerializedName());
    }

    private static MutableComponent value(final Component text) {
        return text.copy().withStyle(ChatFormatting.AQUA);
    }

    /** Which way a cable's modem faces, from its {@code modem} property; null without a modem. */
    private static @Nullable Direction modemFacing(final BlockEntity cable) {
        for (final var property : cable.getBlockState().getProperties()) {
            if ("modem".equals(property.getName())) {
                return Reflect.call(cable.getBlockState().getValue(property), "getFacing") instanceof final Direction d ? d : null;
            }
        }
        return null;
    }

    private static @Nullable String connectedName(final @Nullable Object local) {
        return local == null ? null : Reflect.call(local, "getConnectedName") instanceof final String s ? s : null;
    }

    /** Add the wired network of an element (a modem's, the bridge's) to the set. */
    private static void networkOf(final @Nullable Object element, final Set<Object> networks) {
        final Object node = element == null ? null : Reflect.call(element, "getNode");
        final Object network = node == null ? null : Reflect.call(node, "getNetwork");
        if (network != null) {
            networks.add(network);
        }
    }

    /** The computers with a wired modem (or an avionics controller) on one of these networks. */
    private static Set<Integer> reaching(final ServerLevel level, final Set<Object> networks) {
        final Set<Integer> out = new TreeSet<>();
        if (networks.isEmpty()) {
            return out;
        }
        for (final ServerComputer sc : ServerContext.get(level.getServer()).registry().getComputers()) {
            for (final ComputerSide side : ComputerSide.values()) {
                if (sc.getPeripheral(side) instanceof final WiredModemPeripheral modem) {
                    final Object network = Reflect.call(modem.getNode(), "getNetwork");
                    if (network != null && networks.contains(network)) {
                        out.add(sc.getID());
                    }
                }
            }
        }
        return out;
    }
}
