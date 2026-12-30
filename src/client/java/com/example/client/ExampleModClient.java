package com.example.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.example.client.gui.ClickGui;
import com.example.client.module.Feature;
import com.example.client.module.Features;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public class ExampleModClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.mymod.gui", InputConstants.Type.KEYBOARD, InputConstants.KEY_RSHIFT, KeyMapping.Category.MISC));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (open.consumeClick()) {
				client.gui.setScreen(new ClickGui());
			}
			for (Feature f : Features.ALL) {
				if (!f.isEnabled()) continue;
				if (client.player == null || client.player.isDeadOrDying()) {
					f.toggle();
				} else if (client.gui.screen() == null) {
					f.tick(client);
				}
			}
		});

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("mymod", "modules"), (graphics, tracker) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.player == null) return;
			for (Feature f : Features.ALL) {
				if (f.isEnabled()) f.render(graphics, client);
			}
		});
	}
}
