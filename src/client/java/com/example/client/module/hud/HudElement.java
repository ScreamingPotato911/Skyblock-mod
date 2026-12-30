package com.example.client.module.hud;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import com.example.client.module.Feature;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A draggable line of HUD text. Positions are saved in the config folder. */
public abstract class HudElement extends Feature {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("mymod-hud.properties");
	private static final Properties SAVED = load();

	public int x, y;

	protected HudElement(String name, int defaultX, int defaultY) {
		super(name, "HUD");
		x = Integer.parseInt(SAVED.getProperty(name + ".x", String.valueOf(defaultX)));
		y = Integer.parseInt(SAVED.getProperty(name + ".y", String.valueOf(defaultY)));
	}

	public abstract String text(Minecraft client);

	@Override
	public void render(GuiGraphicsExtractor graphics, Minecraft client) {
		graphics.text(client.font, text(client), x, y, 0xFFFFFFFF, true);
	}

	public void save() {
		SAVED.setProperty(name + ".x", String.valueOf(x));
		SAVED.setProperty(name + ".y", String.valueOf(y));
		try (Writer out = Files.newBufferedWriter(FILE)) {
			SAVED.store(out, "HUD positions");
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	private static Properties load() {
		Properties p = new Properties();
		if (Files.exists(FILE)) {
			try (Reader in = Files.newBufferedReader(FILE)) {
				p.load(in);
			} catch (IOException e) {
				e.printStackTrace();
			}
		}
		return p;
	}
}
