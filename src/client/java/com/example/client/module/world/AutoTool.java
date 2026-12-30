package com.example.client.module.world;

import com.example.client.module.Feature;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Picks the fastest hotbar tool for the block you are mining. */
public class AutoTool extends Feature {
	private final Setting keep = setting("Spare durability", 10, 1, 100);

	public AutoTool() {
		super("Auto Tool", "World");
	}

	@Override
	public void tick(Minecraft client) {
		if (!client.options.keyAttack.isDown()) return;
		if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
		BlockState state = client.level.getBlockState(hit.getBlockPos());
		Inventory inventory = client.player.getInventory();

		int best = inventory.getSelectedSlot();
		float bestScore = score(inventory.getItem(best), state);
		for (int slot = 0; slot < 9; slot++) {
			float score = score(inventory.getItem(slot), state);
			if (score > bestScore) {
				best = slot;
				bestScore = score;
			}
		}
		inventory.setSelectedSlot(best);
	}

	private float score(ItemStack stack, BlockState state) {
		if (stack.isDamageableItem() && stack.getMaxDamage() - stack.getDamageValue() <= keep.value) return 0;
		float speed = stack.getDestroySpeed(state);
		// Prefer tools that actually make the block drop
		return stack.isCorrectToolForDrops(state) ? speed + 1000 : speed;
	}
}
