package dev.shadowsoffire.placebo.patreon.wings;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.shadowsoffire.placebo.patreon.PatreonUtils.WingType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

public interface IWingModel {

    /**
     * Submits a set of wings for rendering on the given entity.
     * <p>
     * The entity is not available at submit time, so the texture must be resolved through {@link WingType#textureGetter}
     * while the entity's render state is being extracted.
     *
     * @param stack         The pose stack, positioned at the top-center of the entity's torso. For a player, this is the model origin.
     * @param collector     The feature submission collector from the render layer.
     * @param lightCoords   Packed light coordinates for the entity.
     * @param overlayCoords Packed overlay coordinates for the entity.
     * @param state         The render state of the entity wearing the wings.
     * @param type          The wing type being rendered, which supplies the y-offset and flap speed.
     * @param texture       The wing texture that was resolved for the entity.
     */
    void submit(PoseStack stack, SubmitNodeCollector collector, int lightCoords, int overlayCoords, LivingEntityRenderState state, WingType type, Identifier texture);
}
