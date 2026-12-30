package com.example.client.module.hud;

import net.minecraft.client.Minecraft;

public class Fps extends HudElement {
	public Fps() {
		super("FPS", 4, 16);
	}

	@Override
	public String text(Minecraft client) {
		return client.getFps() + " FPS";
	}
}
