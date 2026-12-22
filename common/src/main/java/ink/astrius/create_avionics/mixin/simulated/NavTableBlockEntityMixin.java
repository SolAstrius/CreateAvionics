package ink.astrius.create_avionics.mixin.simulated;

import dev.simulated_team.simulated.content.blocks.nav_table.NavTableBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import ink.astrius.create_avionics.api.simulated.NavTableExt;
import ink.astrius.create_avionics.content.ship.ShipState;
import ink.astrius.create_avionics.content.ship.ShipStates;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * Derives the bearing rate -- how fast the needle is swinging -- which upstream
 * never computes. The table recomputes {@code relativeAngle} every server tick
 * (only the distance pair is on the 11-tick cycle), so this differences it at
 * the same cadence the value actually changes.
 *
 * <p>Also keeps what the peripheral needs of the ship and the target, so its getters never touch
 * Sable from CC's thread: the ship the table is on (its pose is the ship's {@link ShipState},
 * shared with every other reader on the ship) and the target's world position. Both are replaced
 * whole each server tick.</p>
 */
@Mixin(value = NavTableBlockEntity.class, remap = false)
public abstract class NavTableBlockEntityMixin implements NavTableExt {

    @Unique
    private double createAvionics$bearingRate = 0;

    @Unique
    private float createAvionics$lastAngle = 0;

    @Unique
    private boolean createAvionics$hasLastAngle = false;

    @Unique
    private ItemStack createAvionics$lastHeld = ItemStack.EMPTY;

    @Unique
    private volatile UUID createAvionics$ship;

    @Unique
    private volatile Vec3 createAvionics$targetWorld;

    /** Distances to the target over the last ticks, newest at {@code samples - 1}; the closing speed is across them. */
    @Unique
    private final double[] createAvionics$distances = new double[12];

    @Unique
    private int createAvionics$samples = 0;

    @Unique
    private volatile double createAvionics$distance = -1;

    @Unique
    private volatile double createAvionics$closureRate = 0;

    @Override
    public double getDistance() {
        return this.createAvionics$distance;
    }

    @Override
    public double getClosureRate() {
        return this.createAvionics$closureRate;
    }

    @Unique
    private void createAvionics$forgetDistances() {
        this.createAvionics$samples = 0;
        this.createAvionics$distance = -1;
        this.createAvionics$closureRate = 0;
    }

    @Unique
    private void createAvionics$sampleDistance(final double distance) {
        final double[] past = this.createAvionics$distances;
        if (this.createAvionics$samples == past.length) {
            System.arraycopy(past, 1, past, 0, past.length - 1);
            this.createAvionics$samples--;
        }
        past[this.createAvionics$samples++] = distance;
        final int ticks = this.createAvionics$samples - 1;
        this.createAvionics$distance = distance;
        this.createAvionics$closureRate = ticks == 0 ? 0 : (past[0] - distance) * 20.0 / ticks;
    }

    @Override
    public @Nullable UUID getShip() {
        return this.createAvionics$ship;
    }

    @Override
    public @Nullable Vec3 getTargetWorld() {
        return this.createAvionics$targetWorld;
    }

    @Override
    public double getBearingRate() {
        return this.createAvionics$bearingRate;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void createAvionics$updateBearingRate(final CallbackInfo ci) {
        final NavTableBlockEntity self = (NavTableBlockEntity) (Object) this;
        if (self.getLevel() == null || self.getLevel().isClientSide()) {
            return;
        }

        final SubLevel subLevel = Sable.HELPER.getContaining(self);
        final ShipState state = subLevel instanceof final ServerSubLevel ship
                ? ShipStates.refresh(ship, self.getLevel().getGameTime())
                : null;
        this.createAvionics$ship = state == null ? null : state.id();
        this.createAvionics$targetWorld = self.getTargetPosition(true);

        // A swap of the held item re-aims the needle in one tick. Differencing
        // across that discontinuity would report hundreds of degrees per second
        // of swing that the vehicle never flew, so the sample is dropped and
        // re-seeded instead.
        final ItemStack held = self.getHeldItem();
        if (!ItemStack.matches(held, this.createAvionics$lastHeld)) {
            this.createAvionics$lastHeld = held.copy();
            this.createAvionics$hasLastAngle = false;
            this.createAvionics$bearingRate = 0;
            this.createAvionics$forgetDistances();
        }

        if (self.currentTarget == null) {
            this.createAvionics$hasLastAngle = false;
            this.createAvionics$bearingRate = 0;
            this.createAvionics$forgetDistances();
            return;
        }

        final Vec3 target = this.createAvionics$targetWorld;
        if (target == null) {
            this.createAvionics$forgetDistances();
        } else {
            this.createAvionics$sampleDistance(self.getProjectedSelfPos().distanceTo(target));
        }

        final float angle = self.getRelativeAngle();
        if (this.createAvionics$hasLastAngle) {
            // Bearing is relativeAngle minus a constant, so their rates are
            // identical; wrapping the delta to +/-180 keeps a sweep past the
            // +/-180 seam from reading as a full turn in the other direction.
            final double delta = ((angle - this.createAvionics$lastAngle) % 360.0 + 540.0) % 360.0 - 180.0;
            this.createAvionics$bearingRate = delta * 20.0;
        }
        this.createAvionics$lastAngle = angle;
        this.createAvionics$hasLastAngle = true;
    }
}
