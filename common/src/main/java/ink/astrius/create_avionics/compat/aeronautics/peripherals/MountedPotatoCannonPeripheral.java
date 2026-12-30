package ink.astrius.create_avionics.compat.aeronautics.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.eriksonn.aeronautics.content.blocks.mounted_potato_cannon.MountedPotatoCannonBlockEntity;
import dev.eriksonn.aeronautics.content.blocks.mounted_potato_cannon.MountedPotatoCannonInventory;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.compat.simulated.peripherals.SimKineticPeripheral;
import ink.astrius.create_avionics.compat.simulated.peripherals.SimPeripheral;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * A mounted potato cannon.
 *
 * @cc.module mounted_potato_cannon
 */
public class MountedPotatoCannonPeripheral extends SimKineticPeripheral<MountedPotatoCannonBlockEntity> {

    public MountedPotatoCannonPeripheral(final MountedPotatoCannonBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "mounted_potato_cannon";
    }

    // --- Aim & geometry ---

    /**
     * Unit vector {@code {x, y, z}} along the barrel in world coordinates.
     */
    @LuaFunction(mainThread = true)
    public final List<Double> getAimingVector() {
        final Vec3 local = this.blockEntity.getAimingVector();
        final SubLevel subLevel = Sable.HELPER.getContaining(this.blockEntity);
        // transformNormal: rotation only (no translation), so a unit aim stays a unit.
        return SimPeripheral.vecList(subLevel == null ? local : subLevel.logicalPose().transformNormal(local));
    }

    /**
     * World position {@code {x, y, z}} of the muzzle.
     */
    @LuaFunction(mainThread = true)
    public final List<Double> getBarrelPos() {
        final Vec3 local = this.blockEntity.getBarrelPos();
        final SubLevel subLevel = Sable.HELPER.getContaining(this.blockEntity);
        // transformPosition: full pose (rotation + translation) for a point.
        return SimPeripheral.vecList(subLevel == null ? local : subLevel.logicalPose().transformPosition(local));
    }

    // --- Drive ---

    /**
     * Speed of the driving cogwheel.
     */
    @LuaFunction
    public final double getCogwheelSpeed() {
        return TickFrame.read(this.blockEntity, "getCogwheelSpeed", () -> this.blockEntity.getCogwheelSpeed());
    }

    // --- Obstruction ---

    /**
     * True if the barrel is obstructed.
     */
    @LuaFunction
    public final boolean isBlocked() {
        return TickFrame.read(this.blockEntity, "isBlocked", () -> this.blockEntity.isBlocked());
    }

    /**
     * Distance along the barrel to the obstruction, or {@code nil} if clear.
     */
    @LuaFunction
    public final Double getBlockedLength() {
        return TickFrame.read(this.blockEntity, "getBlockedLength", () -> this.blockEntity.isBlocked() ? this.blockEntity.getBlockedLength() : null);
    }

    // --- Ammo ---

    /**
     * True if ammo is loaded.
     */
    @LuaFunction
    public final boolean hasAmmo() {
        return !this.ammoStack().isEmpty();
    }

    /**
     * Number of ammo items loaded.
     */
    @LuaFunction
    public final int getAmmoCount() {
        return this.ammoStack().getCount();
    }

    /**
     * Item id of the loaded ammo, such as {@code "minecraft:potato"}, or {@code nil} if empty.
     */
    @LuaFunction
    public final String getAmmoType() {
        final ItemStack stack = this.ammoStack();
        if (stack.isEmpty()) return null;
        final ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key == null ? null : key.toString();
    }

    private ItemStack ammoStack() {
        final MountedPotatoCannonInventory inv = this.blockEntity.getInventory();
        return inv == null ? ItemStack.EMPTY : inv.slot.getStack();
    }
}
