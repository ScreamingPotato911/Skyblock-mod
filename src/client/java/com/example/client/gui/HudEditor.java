package com.example.client.gui;

import com.example.client.module.Feature;
import com.example.client.module.Features;
import com.example.client.module.hud.HudElement;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class HudEditor extends Screen {
	private HudElement dragged;
	private int dragX, dragY;

	public HudEditor() {
		super(Component.literal("HUD Editor"));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		graphics.centeredText(font, "Drag to move, Esc to save", width / 2, height / 2, 0xFFFFFFFF);
		for (Feature f : Features.ALL) {
			if (!(f instanceof HudElement e)) continue;
			String text = e.text(minecraft);
			graphics.fill(e.x - 2, e.y - 2, e.x + font.width(text) + 2, e.y + 11, 0x80000000);
			graphics.text(font, text, e.x, e.y, e.isEnabled() ? 0xFFFFFFFF : 0xFF888888, true);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		for (Feature f : Features.ALL) {
			if (!(f instanceof HudElement e)) continue;
			double mx = event.x(), my = event.y();
			if (mx >= e.x - 2 && mx < e.x + font.width(e.text(minecraft)) + 2 && my >= e.y - 2 && my < e.y + 11) {
				dragged = e;
				dragX = (int) mx - e.x;
				dragY = (int) my - e.y;
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragged == null) return super.mouseDragged(event, dx, dy);
		dragged.x = Math.clamp((int) event.x() - dragX, 0, width - 20);
		dragged.y = Math.clamp((int) event.y() - dragY, 0, height - 10);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragged = null;
		return super.mouseReleased(event);
	}

	@Override
	public void removed() {
		for (Feature f : Features.ALL) {
			if (f instanceof HudElement e) e.save();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
