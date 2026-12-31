package com.example.client.module;

import java.util.List;

import com.example.client.module.combat.NoHit;
import com.example.client.module.hud.Coordinates;
import com.example.client.module.hud.Durability;
import com.example.client.module.hud.Fps;
import com.example.client.module.hud.OpenHudEditor;
import com.example.client.module.movement.AutoWalk;
import com.example.client.module.world.*;

/** Register new modules here. */
public final class Features {
	public static final Feature AUTO_TOOL = new AutoTool();
	public static final Feature ENDER_FINDER = new EnderFinder();
	public static final Feature AUTO_MINE = new AutoMine();
	public static final Feature AUTO_WALK = new AutoWalk();
	public static final Feature COORDS = new Coordinates();
	public static final Feature TIMER = new Timer();
	public static final Feature FPS = new Fps();
	public static final Feature DURABILITY = new Durability();
	public static final Feature HUD_EDITOR = new OpenHudEditor();
	public static final Feature NO_HIT = new NoHit();
	public static final Feature MITHRILMINER = new MithrilMiner();

	public static final List<Feature> ALL = List.of(AUTO_TOOL, ENDER_FINDER, AUTO_MINE, AUTO_WALK, TIMER,
			COORDS, FPS, DURABILITY, HUD_EDITOR, NO_HIT, MITHRILMINER);

	private Features() {
	}
}
