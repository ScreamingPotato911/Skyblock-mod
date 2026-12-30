package com.example.client.module;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A toggleable module. Subclass it and override the hooks you need. */
public class Feature {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("mymod-settings.properties");
	private static final Properties SAVED = load();

	public final String name;
	public final String category;
	public final List<Setting> settings = new ArrayList<>();
	private boolean enabled;

	public Feature(String name, String category) {
		this.name = name;
		this.category = category;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public void toggle() {
		enabled = !enabled;
		if (!enabled) onDisable(Minecraft.getInstance());
	}

	public void tick(Minecraft client) {
	}

	public void onDisable(Minecraft client) {
	}

	public void render(GuiGraphicsExtractor graphics, Minecraft client) {
	}

	/** Number slider. */
	protected Setting setting(String label, int value, int min, int max) {
		return add(new Setting(label, value, min, max, null));
	}

	/** On/off switch. */
	protected Setting toggleSetting(String label, boolean value) {
		return add(new Setting(label, value ? 1 : 0, 0, 1, new String[] {"OFF", "ON"}));
	}

	/** Cycles through named options. */
	protected Setting modeSetting(String label, String... options) {
		return add(new Setting(label, 0, 0, options.length - 1, options));
	}

	/** Slider with two decimals, e.g. 0.05. Read it with decimal(). */
	protected Setting decimalSetting(String label, double value, double min, double max) {
		return add(new Setting(label, hundredths(value), hundredths(min), hundredths(max), null, true));
	}

	private static int hundredths(double v) {
		return (int) Math.round(v * 100);
	}

	private Setting add(Setting s) {
		String saved = SAVED.getProperty(name + "." + s.key());
		if (saved != null) {
			try {
				s.value = Math.clamp(Integer.parseInt(saved), s.min, s.max);
			} catch (NumberFormatException ignored) {
				// keep the default
			}
		}
		settings.add(s);
		return s;
	}

	public void saveSettings() {
		for (Setting s : settings) {
			SAVED.setProperty(name + "." + s.key(), String.valueOf(s.value));
		}
		try (Writer out = Files.newBufferedWriter(FILE)) {
			SAVED.store(out, "Module settings");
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

	public static class Setting {
		public final String label;
		public final int min, max;
		/** Null for number sliders. */
		public final String[] options;
		/** Decimal settings store hundredths here: 0.05 is 5. */
		public int value;
		private final boolean isDecimal;

		Setting(String label, int value, int min, int max, String[] options) {
			this(label, value, min, max, options, false);
		}

		Setting(String label, int value, int min, int max, String[] options, boolean isDecimal) {
			this.isDecimal = isDecimal;
			this.label = label;
			this.value = value;
			this.min = min;
			this.max = max;
			this.options = options;
		}

		public float decimal() {
			return value / 100f;
		}

		String key() {
			return isDecimal ? label + ".decimal" : label;
		}

		public boolean on() {
			return value == 1;
		}

		public String display() {
			if (options != null) return options[value];
			return isDecimal ? String.format(Locale.ROOT, "%.2f", value / 100.0) : String.valueOf(value);
		}

		public void cycle(int direction) {
			value = Math.floorMod(value + direction, max + 1);
		}
	}
}
