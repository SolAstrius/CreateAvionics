package ink.astrius.create_avionics.compat.cc;

import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * Other mods' peripherals for blocks Avionics already gives one, so a computer gets both:
 * {@link ComposingPeripheral} adds their methods and type names to Avionics' peripheral, ours
 * winning where a name is taken. For mods that register a whole peripheral on a block they don't
 * own instead of a generic source; a generic source needs nothing here.
 */
public final class PeripheralExtensions {

    private static final List<Function<BlockEntity, @Nullable IPeripheral>> EXTENSIONS = new CopyOnWriteArrayList<>();

    private PeripheralExtensions() {
    }

    /** Add a source of extra peripherals; it returns null for blocks it doesn't cover. */
    public static void register(final Function<BlockEntity, @Nullable IPeripheral> extension) {
        EXTENSIONS.add(extension);
    }

    /** The extra peripherals for a block, none if no extension covers it. */
    static List<IPeripheral> of(final BlockEntity blockEntity) {
        if (EXTENSIONS.isEmpty()) {
            return List.of();
        }
        final List<IPeripheral> out = new ArrayList<>();
        for (final Function<BlockEntity, @Nullable IPeripheral> extension : EXTENSIONS) {
            try {
                final IPeripheral extra = extension.apply(blockEntity);
                if (extra != null) {
                    out.add(extra);
                }
            } catch (final RuntimeException | LinkageError e) {
                // An extension that fails leaves the block with Avionics' methods only
            }
        }
        return out;
    }
}
