package com.pudgehook.client;

import com.pudgehook.PudgeHookMod;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;

public class MeatHookModel extends Model<Unit> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "meat_hook"), "main");
    public static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "textures/entity/meat_hook_3d.png");

    public MeatHookModel(ModelPart root) {
        super(root, RenderTypes::entityCutoutNoCull);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Rear chain shackle (-Z)
        root.addOrReplaceChild(
                "shackle",
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.5F, -8.5F, 3.0F, 3.0F, 3.0F),
                PartPose.ZERO
        );

        // Chunky forged iron collar
        root.addOrReplaceChild(
                "collar",
                CubeListBuilder.create().texOffs(0, 6).addBox(-2.2F, -2.2F, -5.5F, 4.4F, 4.4F, 2.0F),
                PartPose.ZERO
        );

        // Heavy forged iron shank (+Z forward)
        root.addOrReplaceChild(
                "shank",
                CubeListBuilder.create().texOffs(0, 12).addBox(-1.4F, -1.4F, -3.5F, 2.8F, 2.8F, 8.5F),
                PartPose.ZERO
        );

        // Jagged spine spike sticking out the back edge
        root.addOrReplaceChild(
                "spine_spike",
                CubeListBuilder.create().texOffs(16, 0).addBox(-0.8F, -0.8F, 0.5F, 2.4F, 1.6F, 2.0F),
                PartPose.offsetAndRotation(0.9F, 0.0F, -1.0F, 0.0F, (float) Math.toRadians(22.0), 0.0F)
        );

        // Sweeping curved butcher's blade (curving toward -X)
        root.addOrReplaceChild(
                "curve_1",
                CubeListBuilder.create().texOffs(16, 0).addBox(-1.35F, -1.35F, 0.0F, 2.7F, 2.7F, 5.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 4.5F, 0.0F, (float) Math.toRadians(-32.0), 0.0F)
        );

        root.addOrReplaceChild(
                "curve_2",
                CubeListBuilder.create().texOffs(16, 0).addBox(-1.25F, -1.25F, 0.0F, 2.5F, 2.5F, 5.2F),
                PartPose.offsetAndRotation(-2.5F, 0.0F, 8.7F, 0.0F, (float) Math.toRadians(-78.0), 0.0F)
        );

        root.addOrReplaceChild(
                "curve_3",
                CubeListBuilder.create().texOffs(16, 12).addBox(-1.1F, -1.1F, 0.0F, 2.2F, 2.2F, 4.8F),
                PartPose.offsetAndRotation(-7.4F, 0.0F, 9.6F, 0.0F, (float) Math.toRadians(-128.0), 0.0F)
        );

        // Sharp blood-drenched hook tip
        root.addOrReplaceChild(
                "bloody_tip",
                CubeListBuilder.create().texOffs(0, 22).addBox(-0.85F, -0.85F, 0.0F, 1.7F, 1.7F, 4.2F),
                PartPose.offsetAndRotation(-10.2F, 0.0F, 6.4F, 0.0F, (float) Math.toRadians(-166.0), 0.0F)
        );

        // Jagged inner barb
        root.addOrReplaceChild(
                "inner_barb",
                CubeListBuilder.create().texOffs(0, 22).addBox(-0.7F, -0.7F, 0.0F, 1.4F, 1.4F, 2.6F),
                PartPose.offsetAndRotation(-8.0F, 0.0F, 7.6F, 0.0F, (float) Math.toRadians(-108.0), 0.0F)
        );

        return LayerDefinition.create(mesh, 32, 32);
    }
}
