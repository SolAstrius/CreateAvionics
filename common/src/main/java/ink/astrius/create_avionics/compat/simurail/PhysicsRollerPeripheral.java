package ink.astrius.create_avionics.compat.simurail;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.compat.create.peripherals.KineticReadback;
import ink.astrius.create_avionics.content.controller.ShipControllers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Create Simurail's mechanical roller for a rail car. When powered by redstone and linked to a
 * bogey on a track, it paves along the track as the car moves, pulling the filtered material from
 * adjacent inventories.
 *
 * @cc.module physics_roller
 */
public final class PhysicsRollerPeripheral implements IPeripheral {

    private final SmartBlockEntity roller;

    private PhysicsRollerPeripheral(final SmartBlockEntity roller) {
        this.roller = roller;
    }

    /** The roller's peripheral, or null if it isn't one. A new one on every lookup; two are equal while they are of the same roller. */
    public static @Nullable PhysicsRollerPeripheral of(final BlockEntity roller) {
        return roller instanceof final SmartBlockEntity smart ? new PhysicsRollerPeripheral(smart) : null;
    }

    @Override
    public String getType() {
        return "physics_roller";
    }

    @Override
    public boolean equals(@Nullable final IPeripheral other) {
        return other instanceof final PhysicsRollerPeripheral o && o.roller == this.roller;
    }

    /**
     * True while the roller is paving: powered, on a track, and moving.
     */
    @LuaFunction(mainThread = true)
    public final boolean isPaving() {
        final Level level = this.roller.getLevel();
        return level != null && level.hasNeighborSignal(this.roller.getBlockPos())
                && Reflect.field(this.roller, "visualSpeed") instanceof final Float speed && speed != 0;
    }

    /**
     * The paving mode: {@code "tunnel_pave"}, {@code "straight_fill"} or {@code "wide_fill"}.
     */
    @LuaFunction
    public final @Nullable String getMode() {
        final ScrollOptionBehaviour<?> mode = this.mode();
        return mode == null ? null : mode.get().name().toLowerCase(Locale.ROOT);
    }

    /**
     * Set how the roller paves.
     *
     * @param mode {@code "tunnel_pave"}, {@code "straight_fill"} or {@code "wide_fill"}.
     * @throws LuaException If {@code mode} isn't one of those.
     */
    @LuaFunction(mainThread = true)
    public final void setMode(final String mode) throws LuaException {
        final ScrollOptionBehaviour<?> behaviour = this.mode();
        if (behaviour == null) {
            throw new LuaException("setMode: this roller has no mode setting");
        }
        final Enum<?>[] modes = behaviour.get().getDeclaringClass().getEnumConstants();
        final List<String> names = new ArrayList<>();
        for (final Enum<?> m : modes) {
            final String name = m.name().toLowerCase(Locale.ROOT);
            if (name.equals(mode)) {
                behaviour.setValue(m.ordinal());
                return;
            }
            names.add(name);
        }
        throw new LuaException("setMode: unknown mode " + mode + " (known: " + String.join(", ", names) + ")");
    }

    /**
     * The item id in the roller's filter, such as {@code "minecraft:gravel"}, or {@code nil} if the
     * filter is empty.
     */
    @LuaFunction
    public final @Nullable String getMaterial() {
        final FilteringBehaviour filter = this.roller.getBehaviour(FilteringBehaviour.TYPE);
        final ItemStack stack = filter == null ? ItemStack.EMPTY : filter.getFilter();
        return stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    /**
     * Set the material in the roller's filter. Only accepts blocks the roller can pave with.
     *
     * @param item An item id such as {@code "minecraft:gravel"}, or nil to clear the filter.
     * @return True if the roller accepted it.
     * @throws LuaException If the item id doesn't exist.
     * @cc.tparam string|nil item Item id, or {@code nil} to clear the filter.
     */
    @LuaFunction(mainThread = true)
    public final boolean setMaterial(final Optional<String> item) throws LuaException {
        final FilteringBehaviour filter = this.roller.getBehaviour(FilteringBehaviour.TYPE);
        if (filter == null) {
            return false;
        }
        if (item.isEmpty()) {
            return filter.setFilter(ItemStack.EMPTY);
        }
        final ResourceLocation id = ResourceLocation.tryParse(item.get());
        final Optional<Item> found = id == null ? Optional.empty() : BuiltInRegistries.ITEM.getOptional(id);
        if (found.isEmpty() || found.get() == Items.AIR) {
            throw new LuaException("setMaterial: no such item " + item.get());
        }
        return filter.setFilter(new ItemStack(found.get()));
    }

    /**
     * How many items matching the filter are in the inventories around the roller.
     */
    @LuaFunction(mainThread = true)
    public final int getMaterialCount() {
        final FilteringBehaviour filter = this.roller.getBehaviour(FilteringBehaviour.TYPE);
        if (filter == null || filter.getFilter().isEmpty()
                || !(Reflect.call(this.roller, "getMaterialSources") instanceof final List<?> sources)) {
            return 0;
        }
        // One inventory may touch several rollers, or one roller on several sides, and is listed each time
        final Set<ItemStack> counted = Collections.newSetFromMap(new IdentityHashMap<>());
        int count = 0;
        for (final Object source : sources) {
            if (source instanceof final IItemHandler handler) {
                for (int slot = 0; slot < handler.getSlots(); slot++) {
                    final ItemStack stack = handler.getStackInSlot(slot);
                    if (!stack.isEmpty() && filter.test(stack) && counted.add(stack)) {
                        count += stack.getCount();
                    }
                }
            }
        }
        return count;
    }

    /**
     * The bogey the roller follows: its peripheral name if the bridge lists it, its drivetrain id
     * otherwise, or {@code nil} if unlinked.
     */
    @LuaFunction(mainThread = true)
    public final @Nullable String getBogey() {
        if (!(Reflect.field(this.roller, "bogeyPos") instanceof final BlockPos pos)) {
            return null;
        }
        final SubLevel ship = Sable.HELPER.getContaining(this.roller);
        final String name = ship == null ? null : ShipControllers.nameOf(ship.getUniqueId(), pos);
        return name != null ? name : KineticReadback.idOf(pos);
    }

    private @Nullable ScrollOptionBehaviour<?> mode() {
        return this.roller.getBehaviour(ScrollValueBehaviour.TYPE) instanceof final ScrollOptionBehaviour<?> option ? option : null;
    }
}
