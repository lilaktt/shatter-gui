package net.shattergui.test;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.shattergui.platform.impl.Mc26;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

final class FrameView {
    private FrameView() {
    }

    static Matrix4f levelProjection(Minecraft mc) {
        return new Matrix4f(McTest.renderState(mc).levelRenderState.cameraRenderState.projectionMatrix);
    }

    static void walk(LocalPlayer player, float step) {
        player.avatarState().addWalkDistance(step);
        player.avatarState().updateBob(0.1f);
        player.avatarState().updateBob(0.1f);
    }

    static BobScenario.Pose pose(Minecraft mc) {
        GameRenderState state = McTest.renderState(mc);
        CameraRenderState camera = state.levelRenderState.cameraRenderState;
        Matrix4f projection = new Matrix4f(camera.projectionMatrix);
        Matrix4f bob = new Matrix4f();
        bobHurt(camera, state.optionsRenderState.damageTiltStrength, bob);
        if (state.optionsRenderState.bobView) {
            bobView(camera, bob);
        }
        projection.mul(bob);
        Matrix4f view = new Matrix4f().rotation(new Quaternionf(camera.orientation).conjugate());
        return new BobScenario.Pose(projection.mul(view), camera.pos, Mc26.mainTarget().width, Mc26.mainTarget().height,
                camera.entityRenderState.bob, camera.entityRenderState.hurtTime);
    }

    private static void bobHurt(CameraRenderState camera, double tiltStrength, Matrix4f pose) {
        if (camera.entityRenderState.isLiving) {
            float hurt = camera.entityRenderState.hurtTime;
            if (camera.entityRenderState.isDeadOrDying) {
                float duration = Math.min(camera.entityRenderState.deathTime, 20.0F);
                pose.rotateZ((float) Math.toRadians(40.0F - 8000.0F / (duration + 200.0F)));
            }
            if (hurt < 0.0F) {
                return;
            }
            hurt /= camera.entityRenderState.hurtDuration;
            hurt = Mth.sin(hurt * hurt * hurt * hurt * (float) Math.PI);
            float dir = camera.entityRenderState.hurtDir;
            pose.rotateY((float) Math.toRadians(-dir));
            float tilt = (float) (-hurt * 14.0 * tiltStrength);
            pose.rotateZ((float) Math.toRadians(tilt));
            pose.rotateY((float) Math.toRadians(dir));
        }
    }

    private static void bobView(CameraRenderState camera, Matrix4f pose) {
        if (camera.entityRenderState.isPlayer) {
            float walk = camera.entityRenderState.backwardsInterpolatedWalkDistance;
            float bob = camera.entityRenderState.bob;
            pose.translate(Mth.sin(walk * (float) Math.PI) * bob * 0.5F, -Math.abs(Mth.cos(walk * (float) Math.PI) * bob),
                    0.0F);
            pose.rotateZ((float) Math.toRadians(Mth.sin(walk * (float) Math.PI) * bob * 3.0F));
            pose.rotateX((float) Math.toRadians(Math.abs(Mth.cos(walk * (float) Math.PI - 0.2F) * bob) * 5.0F));
        }
    }

}
