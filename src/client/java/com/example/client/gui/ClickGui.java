package com.example.client.gui;

import com.example.client.module.Feature;
import com.example.client.module.Features;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Draggable category panels. Left click toggles, right click opens settings. */
public class ClickGui extends Screen {
	private static final int W = 150, H = 16;
	private static final int ACCENT = 0xFF2F9E8F, HEADER = 0xF0151A1F, ROW = 0xD0222A31, TEXT = 0xFFFFFFFF;

	private static final Map<String, Panel> PANELS = new LinkedHashMap<>();
	private static Feature expanded;

	private Panel dragged;
	private int dragX, dragY;
	private Feature.Setting slider;
	private int sliderX;

	private static class Panel {
		int x, y = 20;
		final List<Feature> features = new ArrayList<>();
	}

	static {
		for (Feature f : Features.ALL) {
			PANELS.computeIfAbsent(f.category, c -> {
				Panel p = new Panel();
				p.x = 20 + PANELS.size() * (W + 10);
				return p;
			}).features.add(f);
		}
	}

	public ClickGui() {
		super(Component.literal("Click GUI"));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		PANELS.forEach((title, p) -> {
			int y = p.y;
			row(graphics, p.x, y, HEADER, title);
			graphics.fill(p.x, y + H - 1, p.x + W, y + H, ACCENT);
			for (Feature f : p.features) {
				y += H;
				row(graphics, p.x, y, f.isEnabled() ? ACCENT : ROW, f.name);
				if (f != expanded) continue;
				for (Feature.Setting s : f.settings) {
					y += H;
					row(graphics, p.x, y, HEADER, s.label + ": " + s.display());
					if (s.options != null) continue;
					int filled = (s.value - s.min) * W / (s.max - s.min);
					graphics.fill(p.x, y + H - 2, p.x + filled, y + H, ACCENT);
				}
			}
		});
	}

	private void row(GuiGraphicsExtractor graphics, int x, int y, int color, String label) {
		graphics.fill(x, y, x + W, y + H, color);
		graphics.text(font, label, x + 4, y + 4, TEXT, true);
	}

	private static boolean over(double mx, double my, int x, int y) {
		return mx >= x && mx < x + W && my >= y && my < y + H;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x(), my = event.y();
		for (Panel p : PANELS.values()) {
			int y = p.y;
			if (over(mx, my, p.x, y)) {
				dragged = p;
				dragX = (int) mx - p.x;
				dragY = (int) my - p.y;
				return true;
			}
			for (Feature f : p.features) {
				y += H;
				if (over(mx, my, p.x, y)) {
					if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
						expanded = expanded == f ? null : f;
					} else {
						f.toggle();
					}
					return true;
				}
				if (f != expanded) continue;
				for (Feature.Setting s : f.settings) {
					y += H;
					if (over(mx, my, p.x, y)) {
						if (s.options != null) {
							s.cycle(event.button() == InputConstants.MOUSE_BUTTON_RIGHT ? -1 : 1);
							return true;
						}
						slider = s;
						sliderX = p.x;
						slide(mx);
						return true;
					}
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void slide(double mx) {
		double t = Math.clamp((mx - sliderX) / W, 0.0, 1.0);
		slider.value = (int) Math.round(slider.min + t * (slider.max - slider.min));
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragged != null) {
			dragged.x = (int) event.x() - dragX;
			dragged.y = (int) event.y() - dragY;
			return true;
		}
		if (slider != null) {
			slide(event.x());
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	/** Scroll over a slider to change it by one step (0.01 on decimals). */
	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		for (Panel p : PANELS.values()) {
			int y = p.y;
			for (Feature f : p.features) {
				y += H;
				if (f != expanded) continue;
				for (Feature.Setting s : f.settings) {
					y += H;
					if (s.options == null && over(mx, my, p.x, y)) {
						s.value = Math.clamp(s.value + (int) Math.signum(scrollY), s.min, s.max);
						return true;
					}
				}
			}
		}
		return super.mouseScrolled(mx, my, scrollX, scrollY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragged = null;
		slider = null;
		return super.mouseReleased(event);
	}

	@Override
	public void removed() {
		for (Feature f : Features.ALL) f.saveSettings();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
