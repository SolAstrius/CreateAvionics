package ink.astrius.create_avionics.compat.create;

import com.simibubi.create.compat.computercraft.AbstractComputerBehaviour;
import com.simibubi.create.compat.computercraft.ComputerCraftProxy;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import java.util.List;

/** Gives Create block entities the {@code ComputerBehaviour} Create doesn't give them itself. */
public final class ComputerHooks {

    private ComputerHooks() {
    }

    /**
     * Add a computer behaviour to a block entity's behaviours, from a mixin into its
     * {@code addBehaviours}. Only for types with a peripheral in {@link CreatePeripheralRegistry}:
     * the behaviour looks its peripheral up at once and throws for any other.
     *
     * @param mixin The mixin's {@code this}, which is a {@link SmartBlockEntity} once applied.
     * @return The behaviour, for the mixin to keep.
     */
    public static AbstractComputerBehaviour attach(final Object mixin, final List<BlockEntityBehaviour> behaviours) {
        final AbstractComputerBehaviour behaviour = ComputerCraftProxy.behaviour((SmartBlockEntity) mixin);
        behaviours.add(behaviour);
        return behaviour;
    }
}
