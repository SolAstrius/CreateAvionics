package ink.astrius.create_avionics.compat.cc;

import dan200.computercraft.api.lua.IArguments;
import dan200.computercraft.api.lua.ILuaContext;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IDynamicPeripheral;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import dan200.computercraft.core.methods.MethodSupplier;
import dan200.computercraft.core.methods.PeripheralMethod;
import dan200.computercraft.shared.computer.core.ServerContext;
import dan200.computercraft.shared.peripheral.generic.GenericPeripheralProvider;
import ink.astrius.create_avionics.mixin.cc.PeripheralsGenericProviderAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A peripheral that composes a primary {@link IPeripheral} with extra methods
 * harvested from CC's {@link GenericPeripheralProvider}. The generic pass
 * covers both {@code GenericSource} implementations whose first-parameter type
 * matches the BE (e.g. {@code KineticSource}) and methods reached via
 * registered {@code ComponentLookup}s (e.g. {@code InventoryMethods} on the
 * BE's {@code IItemHandler} capability).
 *
 * <p>Primary methods win on name collision; {@link #getType()} and
 * {@link #getTarget()} delegate to the primary; {@link #getAdditionalTypes()}
 * is the union.</p>
 *
 * <p>Created on-demand by {@code PeripheralAccessMixin} when the BE is
 * registered via {@link PeripheralComposition}. Returns {@code null} from
 * {@link #build} when the generic pass contributes no new methods, so callers
 * can fall back to the primary unchanged.</p>
 */
public final class ComposingPeripheral implements IDynamicPeripheral {

    private final IPeripheral primary;
    /** The other mods' peripherals composed in, told of attaching computers like the primary. */
    private final List<IPeripheral> extras;
    private final List<Entry> entries;
    private final String[] methodNames;
    private final Set<String> additionalTypes;
    private final Object target;

    private ComposingPeripheral(final IPeripheral primary, final List<IPeripheral> extras, final List<Entry> entries,
                                final Set<String> additionalTypes, final Object target) {
        this.primary = primary;
        this.extras = extras;
        this.entries = entries;
        this.methodNames = entries.stream().map(Entry::name).toArray(String[]::new);
        this.additionalTypes = additionalTypes;
        this.target = target;
    }

    /**
     * The peripheral a computer should see for this block: {@code primary} composed with the
     * generic-source methods if the BE type is registered via {@link PeripheralComposition}, else
     * {@code primary} unchanged. Shared by {@code PeripheralAccessMixin} (a computer or modem next
     * to the block) and the ship bridge (no side; {@code null} asks lookups for the unsided view),
     * so a block offers the same methods however a computer reaches it.
     */
    public static IPeripheral composeIfRegistered(
        final IPeripheral primary,
        final BlockEntity blockEntity,
        final ServerLevel level,
        final BlockPos pos,
        final @Nullable Direction side
    ) {
        if (!PeripheralComposition.isRegistered(blockEntity.getType())) return primary;
        final ComposingPeripheral composed = build(
            primary,
            blockEntity,
            level,
            pos,
            side,
            ServerContext.get(level.getServer()).peripheralMethods(),
            PeripheralsGenericProviderAccessor.createAvionics$getGenericProvider()
        );
        return composed != null ? composed : primary;
    }

    public static @Nullable ComposingPeripheral build(
        final IPeripheral primary,
        final BlockEntity blockEntity,
        final ServerLevel level,
        final BlockPos pos,
        final @Nullable Direction side,
        final MethodSupplier<PeripheralMethod> supplier,
        final GenericPeripheralProvider provider
    ) {
        final List<Entry> entries = new ArrayList<>();
        final Set<String> seen = new HashSet<>();
        final Set<String> additionalTypes = new HashSet<>(primary.getAdditionalTypes());

        // Primary first: those methods win on collision.
        supplier.forEachMethod(primary, (obj, name, method, info) -> {
            if (seen.add(name)) entries.add(new Entry(obj, name, method));
        });
        final int primaryCount = entries.size();

        // Generic pass: GenericSources matching the BE plus all registered
        // ComponentLookups (capability-backed targets like IItemHandler).
        // Each method's NamedMethod carries the contributing source's
        // PeripheralType (e.g. "inventory"); union it so hasType/find work.
        provider.forEachMethod(supplier, level, pos, side, blockEntity, (obj, name, method, info) -> {
            if (seen.add(name)) entries.add(new Entry(obj, name, method));
            if (info == null) return;
            final PeripheralType generic = info.genericType();
            if (generic == null) return;
            if (generic.getPrimaryType() != null) additionalTypes.add(generic.getPrimaryType());
            additionalTypes.addAll(generic.getAdditionalTypes());
        });

        // Other mods' peripherals for this block (PeripheralExtensions): their methods after
        // ours and the generic sources', their type names added to ours.
        final List<IPeripheral> extras = new ArrayList<>();
        for (final IPeripheral extra : PeripheralExtensions.of(blockEntity)) {
            if (extra.getClass() == primary.getClass()) continue;
            extras.add(extra);
            supplier.forEachMethod(extra, (obj, name, method, info) -> {
                if (seen.add(name)) entries.add(new Entry(obj, name, method));
            });
            additionalTypes.add(extra.getType());
            additionalTypes.addAll(extra.getAdditionalTypes());
        }
        additionalTypes.remove(primary.getType());

        if (entries.size() == primaryCount) return null;

        return new ComposingPeripheral(primary, List.copyOf(extras), entries, additionalTypes, blockEntity);
    }

    @Override
    public String[] getMethodNames() {
        return this.methodNames;
    }

    @Override
    public MethodResult callMethod(final IComputerAccess computer, final ILuaContext context, final int method,
                                   final IArguments arguments) throws LuaException {
        final Entry e = this.entries.get(method);
        return e.method.apply(e.target, context, computer, arguments);
    }

    /** Computers attach to the composed peripheral; the ones inside need to know, e.g. to queue events. */
    @Override
    public void attach(final IComputerAccess computer) {
        this.primary.attach(computer);
        this.extras.forEach(e -> e.attach(computer));
    }

    @Override
    public void detach(final IComputerAccess computer) {
        this.primary.detach(computer);
        this.extras.forEach(e -> e.detach(computer));
    }

    @Override
    public String getType() {
        return this.primary.getType();
    }

    @Override
    public Set<String> getAdditionalTypes() {
        return this.additionalTypes;
    }

    @Override
    public Object getTarget() {
        return this.target;
    }

    @Override
    public boolean equals(final @Nullable IPeripheral other) {
        if (other == this) return true;
        if (!(other instanceof final ComposingPeripheral c)) return false;
        return this.target.equals(c.target)
            && this.primary.equals(c.primary)
            && Arrays.equals(this.methodNames, c.methodNames);
    }

    private record Entry(Object target, String name, PeripheralMethod method) {
    }
}
