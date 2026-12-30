package com.example.client.module.hud;

import net.minecraft.client.Minecraft;

public class Coordinates extends HudElement {
	public Coordinates() {
		super("Coordinates", 4, 4);
	}

	@Override
	public String text(Minecraft client) {
		return "XYZ " + client.player.getBlockX() + " " + client.player.getBlockY() + " " + client.player.getBlockZ();
	}
}
