package com.example.client.module.hud;

import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Minecraft;

public class Durability extends HudElement {
	public Durability() {
		super("Durability", 4, 28);
	}

	@Override
	public String text(Minecraft client) {
		ItemStack tool = client.player.getMainHandItem();
		if (!tool.isDamageableItem()) return "Durability -";
		return "Durability " + (tool.getMaxDamage() - tool.getDamageValue());
	}
}
