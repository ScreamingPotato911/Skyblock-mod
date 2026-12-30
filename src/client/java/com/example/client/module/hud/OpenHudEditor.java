package com.example.client.module.hud;

import com.example.client.gui.HudEditor;
import com.example.client.module.Feature;
import net.minecraft.client.Minecraft;

/** Acts as a button: opens the editor instead of staying enabled. */
public class OpenHudEditor extends Feature {
	public OpenHudEditor() {
		super("HUD Editor", "HUD");
	}

	@Override
	public void toggle() {
		Minecraft.getInstance().gui.setScreen(new HudEditor());
	}
}
