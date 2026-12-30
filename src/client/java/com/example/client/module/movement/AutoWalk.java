package com.example.client.module.movement;

import com.example.client.module.Feature;
import net.minecraft.client.Minecraft;

public class AutoWalk extends Feature {
	public AutoWalk() {
		super("Auto Walk", "Movement");
	}

	@Override
	public void tick(Minecraft client) {
		client.options.keyUp.setDown(true);
	}

	@Override
	public void onDisable(Minecraft client) {
		client.options.keyUp.setDown(false);
	}
}
