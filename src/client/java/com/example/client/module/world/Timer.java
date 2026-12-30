package com.example.client.module.world;

import com.example.client.module.Feature;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Singleplayer only: works through the built-in server. */
public class Timer extends Feature {
	private static final Identifier BOOST = Identifier.fromNamespaceAndPath("mymod", "timer");
	private final Setting tps = setting("Ticks per second", 40, 1, 100);

	public Timer() {
		super("Timer", "World");
	}

	@Override
	public void tick(Minecraft client) {
		apply(client, tps.value);
	}

	@Override
	public void onDisable(Minecraft client) {
		apply(client, 20);
	}

	private void apply(Minecraft client, int rate) {
		MinecraftServer server = client.getSingleplayerServer();
		if (server == null || client.player == null) return;
		var id = client.player.getUUID();
		server.execute(() -> {
			if (server.tickRateManager().tickrate() != rate) {
				server.tickRateManager().setTickRate(rate);
			}
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player == null) return;
			// Below 20 the player already slows with the world
			double extra = Math.max(0, rate / 20.0 - 1);
			boost(player, Attributes.MOVEMENT_SPEED, extra);
			boost(player, Attributes.BLOCK_BREAK_SPEED, extra);
		});
	}

	private static void boost(ServerPlayer player, Holder<Attribute> attribute, double extra) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance == null) return;
		if (extra == 0) {
			instance.removeModifier(BOOST);
		} else {
			instance.addOrUpdateTransientModifier(
					new AttributeModifier(BOOST, extra, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}
}
