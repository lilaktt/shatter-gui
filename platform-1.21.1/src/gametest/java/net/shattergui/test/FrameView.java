package net.shattergui.test;

import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.shattergui.platform.impl.Mc26;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

final class FrameView {
    private FrameView() {
    }

    static Matrix4f levelProjection(Minecraft mc) {
        return new Matrix4f(mc.gameRenderer.getProjectionMatrix(Mc26.fov(Mc26.camera())));
    }

    static void walk(LocalPlayer player, float step) {
        player.walkDistO = player.walkDist;
        player.walkDist += step;
        for (int i = 0; i < 2; i++) {
            player.oBob = player.bob;
            player.bob += (0.1f - player.bob) * 0.4f;
        }
    }

    static BobScenario.Pose pose(Minecraft mc) {
        Camera camera = Mc26.camera();
        float partialTick = mc.getTimer().getGameTimeDeltaPartialTick(true);
        Matrix4f projection = levelProjection(mc);
        Matrix4f bob = new Matrix4f();
        float hurt = 0f;
        float bobAmount = 0f;
        if (mc.getCameraEntity() instanceof LivingEntity living) {
            hurt = living.hurtTime - partialTick;
            bobHurt(living, partialTick, mc.options.damageTiltStrength().get(), bob);
        }
        if (mc.options.bobView().get() && mc.getCameraEntity() instanceof Player player) {
            bobAmount = Mth.lerp(partialTick, player.oBob, player.bob);
            bobView(player, partialTick, bob);
        }
        projection.mul(bob);
        Matrix4f view = new Matrix4f().rotation(new Quaternionf(camera.rotation()).conjugate());
        return new BobScenario.Pose(projection.mul(view), camera.getPosition(), Mc26.mainTarget().width,
                Mc26.mainTarget().height, bobAmount, hurt);
    }

    private static void bobHurt(LivingEntity living, float partialTick, double tiltStrength, Matrix4f pose) {
        float hurt = living.hurtTime - partialTick;
        if (living.isDeadOrDying()) {
            float duration = Math.min(living.deathTime + partialTick, 20.0F);
            pose.rotate(Axis.ZP.rotationDegrees(40.0F - 8000.0F / (duration + 200.0F)));
        }
        if (hurt < 0.0F) {
            return;
        }
        hurt /= living.hurtDuration;
        hurt = Mth.sin(hurt * hurt * hurt * hurt * (float) Math.PI);
        float dir = living.getHurtDir();
        pose.rotate(Axis.YP.rotationDegrees(-dir));
        float tilt = (float) (-hurt * 14.0 * tiltStrength);
        pose.rotate(Axis.ZP.rotationDegrees(tilt));
        pose.rotate(Axis.YP.rotationDegrees(dir));
    }

    private static void bobView(Player player, float partialTick, Matrix4f pose) {
        float delta = player.walkDist - player.walkDistO;
        float walk = -(player.walkDist + delta * partialTick);
        float bob = Mth.lerp(partialTick, player.oBob, player.bob);
        pose.translate(Mth.sin(walk * (float) Math.PI) * bob * 0.5F, -Math.abs(Mth.cos(walk * (float) Math.PI) * bob), 0.0F);
        pose.rotate(Axis.ZP.rotationDegrees(Mth.sin(walk * (float) Math.PI) * bob * 3.0F));
        pose.rotate(Axis.XP.rotationDegrees(Math.abs(Mth.cos(walk * (float) Math.PI - 0.2F) * bob) * 5.0F));
    }
}
