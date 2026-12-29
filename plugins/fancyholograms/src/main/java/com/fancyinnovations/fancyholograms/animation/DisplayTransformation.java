package com.fancyinnovations.fancyholograms.animation;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The transformation of a display entity. Instances must not be modified, as they are shared with the packets.
 */
public record DisplayTransformation(Vector3f translation, Quaternionf leftRotation, Vector3f scale) {

    /**
     * Applies a pose on top of this transformation.
     *
     * @param pose   the pose to apply
     * @param up     the upwards direction in the coordinate system of the display entity
     * @param center the center of the unscaled model, which stays in place when rotating and scaling
     */
    public DisplayTransformation apply(AnimationPose pose, Vector3f up, Vector3f center) {
        Quaternionf newRotation = leftRotation.mul(pose.rotation(), new Quaternionf());
        Vector3f newScale = scale.mul(pose.scale(), new Vector3f());

        Vector3f centerBefore = leftRotation.transform(scale.mul(center, new Vector3f()));
        Vector3f centerAfter = newRotation.transform(newScale.mul(center, new Vector3f()));

        Vector3f newTranslation = new Vector3f(translation)
                .add(centerBefore)
                .sub(centerAfter)
                .fma(pose.height(), up);

        return new DisplayTransformation(newTranslation, newRotation, newScale);
    }
}
