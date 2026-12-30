package com.example.client.module.world;

import com.example.client.module.Feature;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public class AutoMine extends Feature {
	private final Setting minDurability = setting("Stop at durability", 20, 1, 200);
	private final Setting yawMode = modeSetting("Yaw mode", "Off", "Lock", "Spin");
	private final Setting yaw = setting("Yaw (x5 deg)", 0, -36, 36);
	private final Setting spinSpeed = decimalSetting("Spin speed", 5.0, -30.0, 30.0);
	private final Setting lockPitch = toggleSetting("Lock pitch", false);
	private final Setting pitch = setting("Pitch (x5 deg)", 0, -18, 18);
	private final Setting speed = setting("Max turn speed", 10, 1, 30);

	public AutoMine() {
		super("Auto Mine", "World");
	}

	@Override
	public void tick(Minecraft client) {
		ItemStack tool = client.player.getMainHandItem();
		if (tool.isDamageableItem() && tool.getMaxDamage() - tool.getDamageValue() <= minDurability.value) {
			toggle();
			return;
		}
		float currentYaw = client.player.getYRot();
		if (yawMode.value == 1) {
			// wrapDegrees picks the shortest way round
			client.player.setYRot(currentYaw + step(Mth.wrapDegrees(yaw.value * 5 - currentYaw)));
		} else if (yawMode.value == 2) {
			client.player.setYRot(currentYaw + spinSpeed.decimal());
		}
		if (lockPitch.on()) {
			float currentPitch = client.player.getXRot();
			client.player.setXRot(currentPitch + step(pitch.value * 5 - currentPitch));
		}
		client.options.keyAttack.setDown(true);
	}

	private float step(float diff) {
		if (Math.abs(diff) < 0.5f) return diff;
		return Math.clamp(diff * 0.35f, -speed.value, speed.value);
	}

	@Override
	public void onDisable(Minecraft client) {
		client.options.keyAttack.setDown(false);
	}
}
