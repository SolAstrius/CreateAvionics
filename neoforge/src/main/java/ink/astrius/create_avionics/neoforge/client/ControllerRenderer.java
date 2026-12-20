package ink.astrius.create_avionics.neoforge.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import ink.astrius.create_avionics.CreateAvionics;
import ink.astrius.create_avionics.content.controller.AvionicsControllerBlock;
import ink.astrius.create_avionics.content.controller.AvionicsControllerBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.List;

/**
 * Draws what stands on top of the controller: the arrow pointing to the bow and the transponder's
 * antenna. They stand above the block, so they take the light of the block above; drawn as part of
 * the block's own model, they'd take the light inside this solid block, which is none.
 */
public class ControllerRenderer implements BlockEntityRenderer<AvionicsControllerBlockEntity> {

    public static final ModelResourceLocation ARROW = partial("arrow");
    public static final ModelResourceLocation ANTENNA_ON = partial("antenna_on");
    public static final ModelResourceLocation ANTENNA_OFF = partial("antenna_off");
    public static final List<ModelResourceLocation> PARTIALS = List.of(ARROW, ANTENNA_ON, ANTENNA_OFF);

    private static ModelResourceLocation partial(final String path) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(CreateAvionics.MOD_ID, "block/avionics_controller/" + path));
    }

    @Override
    public void render(final AvionicsControllerBlockEntity be, final float partialTick, final PoseStack pose,
                       final MultiBufferSource buffers, final int light, final int overlay) {
        final Level level = be.getLevel();
        if (level == null) {
            return;
        }
        final BlockState state = be.getBlockState();
        final Direction facing = state.getValue(AvionicsControllerBlock.FACING);
        final int above = LevelRenderer.getLightColor(level, be.getBlockPos().above());
        final VertexConsumer buffer = buffers.getBuffer(RenderType.cutout());

        pose.pushPose();
        // Turn the north-facing models to the block's facing, like the blockstate's Y rotation
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot() + 180));
        pose.translate(-0.5, -0.5, -0.5);
        this.draw(pose, buffer, state, state.getValue(AvionicsControllerBlock.TRANSPONDER) ? ANTENNA_ON : ANTENNA_OFF,
                above, overlay);

        // The arrow is drawn pointing fore; the other bows are quarter turns clockwise from it
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-90 * state.getValue(AvionicsControllerBlock.BOW).ordinal()));
        pose.translate(-0.5, 0, -0.5);
        this.draw(pose, buffer, state, ARROW, above, overlay);
        pose.popPose();
    }

    /** The antenna stands up to 10 pixels above the block: keep drawing while only it is in view. */
    @Override
    public AABB getRenderBoundingBox(final AvionicsControllerBlockEntity be) {
        return new AABB(be.getBlockPos()).expandTowards(0, 10 / 16.0, 0);
    }

    private void draw(final PoseStack pose, final VertexConsumer buffer, final BlockState state,
                      final ModelResourceLocation partial, final int light, final int overlay) {
        final ModelBlockRenderer renderer = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        renderer.renderModel(pose.last(), buffer, state, Minecraft.getInstance().getModelManager().getModel(partial),
                1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.cutout());
    }
}
