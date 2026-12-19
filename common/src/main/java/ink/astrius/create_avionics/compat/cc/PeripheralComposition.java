package ink.astrius.create_avionics.compat.cc;

import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Block-entity types whose capability-supplied peripheral is composed with other mods' methods.
 * CC short-circuits its generic-source pass for any BE that already exposes an {@code IPeripheral}
 * via capability, and NeoForge hands out only the first peripheral registered for a block, so
 * without this a second mod's methods on the same block are lost.
 *
 * <p>The rule: wherever Avionics gives another mod's block a peripheral, the block is registered
 * here ({@code CCIntegration.add} and the loader do it), and other mods' methods are added to ours,
 * never shadowed: their generic sources, then their peripherals for the block from
 * {@link PeripheralExtensions}. The composition is performed by {@code PeripheralAccessMixin} and
 * the ship bridge's lookup: primary methods win on name collision, primary's type/getTarget are
 * preserved, additional types are unioned.</p>
 */
public final class PeripheralComposition {

    private static final Set<BlockEntityType<?>> TYPES = Collections.synchronizedSet(new HashSet<>());
    private static final Set<Supplier<? extends BlockEntityType<?>>> PENDING = Collections.synchronizedSet(new HashSet<>());

    private PeripheralComposition() {
    }

    public static void register(final BlockEntityType<?> type) {
        TYPES.add(type);
    }

    /**
     * Registration runs from mod constructors (Simulated's SPI init), before
     * block-entity registries are bound — resolving the supplier here would
     * throw "Trying to access unbound value". Park it and resolve on first
     * lookup, which can only happen once a level exists.
     */
    public static void register(final Supplier<? extends BlockEntityType<?>> type) {
        PENDING.add(type);
    }

    public static boolean isRegistered(final BlockEntityType<?> type) {
        if (!PENDING.isEmpty()) {
            synchronized (PENDING) {
                PENDING.forEach(s -> TYPES.add(s.get()));
                PENDING.clear();
            }
        }
        return TYPES.contains(type);
    }
}
