package com.minephone.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;

/** Pose du bras qui tient le téléphone : levé devant la poitrine, légèrement vers l'intérieur, suit un peu la tête. */
public final class PhonePose {
    public static final HumanoidModel.ArmPose POSE = HumanoidModel.ArmPose.create("MINEPHONE_HOLD", false, (model, entity, arm) -> {
        ModelPart a = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        a.xRot = -1.1f + Math.max(-0.4f, Math.min(0.5f, model.head.xRot * 0.5f));
        a.yRot = arm == HumanoidArm.RIGHT ? -0.4f : 0.4f;
        a.zRot = 0;
    });

    private PhonePose() {}

    /** Crée la pose dès le chargement du mod. */
    public static void init() {}
}
