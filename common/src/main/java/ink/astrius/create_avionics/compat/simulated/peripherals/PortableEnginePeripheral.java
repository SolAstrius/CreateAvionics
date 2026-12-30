package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.portable_engine.PortableEngineBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * A fuel-burning engine that drives a shaft.
 *
 * @cc.module portable_engine
 */
public class PortableEnginePeripheral extends SimKineticPeripheral<PortableEngineBlockEntity> {

    public PortableEnginePeripheral(final PortableEngineBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "portable_engine";
    }

    // --- Fuel state ---

    /**
     * Ticks left on the fuel item that's burning now. {@code getTotalBurnTime} counts the rest of
     * the stack too.
     */
    @LuaFunction
    public final int getBurnTime() {
        return TickFrame.read(this.blockEntity, "getBurnTime", () -> this.blockEntity.getCurrentBurnTime());
    }

    /**
     * Ticks of fuel left across the burning item and the stack in the inventory.
     */
    @LuaFunction
    public final int getTotalBurnTime() {
        return TickFrame.read(this.blockEntity, "getTotalBurnTime", () -> this.blockEntity.getTotalBurnTime());
    }

    /**
     * True if the engine is superheated.
     */
    @LuaFunction
    public final boolean isSuperHeated() {
        return this.blockEntity.isSuperHeated();
    }

    /**
     * True if the active fuel item is infinite.
     */
    @LuaFunction
    public final boolean isCurrentFuelInfinite() {
        return this.blockEntity.isCurrentFuelInfinite();
    }

    /**
     * True if the engine's fuel supply is infinite.
     */
    @LuaFunction
    public final boolean isTotalFuelInfinite() {
        return this.blockEntity.isTotalFuelInfinite();
    }

    // --- Engine state ---

    /**
     * True if the engine is lit.
     */
    @LuaFunction
    public final boolean isLit() {
        return this.blockEntity.getBlockState().getValue(BlockStateProperties.LIT);
    }

    // --- Kinetic output ---

    /**
     * The speed the engine puts into its network when running.
     */
    @LuaFunction
    public final double getGeneratedSpeed() {
        return TickFrame.read(this.blockEntity, "getGeneratedSpeed", () -> this.blockEntity.getGeneratedSpeed());
    }
}
