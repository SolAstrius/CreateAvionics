package ink.astrius.create_avionics.mixin.simulated;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.gimbal_sensor.GimbalSensorBlockEntity;
import ink.astrius.create_avionics.api.simulated.GimbalSensorExt;
import ink.astrius.create_avionics.content.ship.ShipState;
import ink.astrius.create_avionics.content.ship.ShipStates;
import net.minecraft.world.level.Level;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * The gimbal's readings come from its ship's {@link ShipState}, shared with every other reader on
 * the ship, and are worked out when Lua asks. The block itself keeps only what depends on where it
 * is: which ship it's on and the gravity at its own world position. Both are replaced whole each
 * server tick, never changed in place, so CC's thread always reads a value from one tick.
 */
@Mixin(value = GimbalSensorBlockEntity.class, remap = false)
public abstract class GimbalSensorBlockEntityMixin implements GimbalSensorExt {

    @Unique private volatile UUID createAvionics$ship;
    @Unique private volatile Vector3dc createAvionics$gravityWorld = new Vector3d();

    @Override
    public Vector3dc getAngularVelocityBody() {
        final ShipState s = ShipStates.get(this.createAvionics$ship);
        return s == null ? new Vector3d() : s.toBody(s.angularVelocity());
    }

    @Override
    public Vector3dc getGravityBody() {
        final ShipState s = ShipStates.get(this.createAvionics$ship);
        final Vector3dc g = this.createAvionics$gravityWorld;
        return s == null ? new Vector3d(g) : s.toBody(g);
    }

    @Override
    public Vector3dc getLinearAccelerationBody() {
        final ShipState s = ShipStates.get(this.createAvionics$ship);
        final Vector3dc g = this.createAvionics$gravityWorld;
        if (s == null) {
            // Not on a ship: held still by the ground, so it feels gravity's reaction alone
            return new Vector3d(g).negate();
        }
        final GimbalSensorBlockEntity self = (GimbalSensorBlockEntity) (Object) this;
        return s.accelerationAtBody(ShipState.center(self.getBlockPos())).sub(s.toBody(g));
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void createAvionics$refreshShipState(final CallbackInfo ci) {
        final GimbalSensorBlockEntity self = (GimbalSensorBlockEntity) (Object) this;
        final Level level = self.getLevel();
        if (level == null || level.isClientSide()) {
            return;
        }
        final SubLevel subLevel = Sable.HELPER.getContaining(self);
        final ShipState state = subLevel instanceof final ServerSubLevel ship
                ? ShipStates.refresh(ship, level.getGameTime())
                : null;
        final Vector3d center = ShipState.center(self.getBlockPos());
        final Vector3d world = state == null ? center : state.toWorld(center);
        this.createAvionics$gravityWorld = DimensionPhysicsData.getGravity(level, world, new Vector3d());
        this.createAvionics$ship = state == null ? null : state.id();
    }
}
