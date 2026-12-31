package com.example.client.module.combat;

import com.example.client.module.Feature;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.Enderman;

public class NoHit extends Feature {

    private final Setting mode = modeSetting("Mode", "Enderman");

    public NoHit() {
        super("NoHit", "Combat");

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!isEnabled()) {
                return InteractionResult.PASS;
            }

            if (mode.display().equals("Enderman") && entity instanceof Enderman) {
                return InteractionResult.FAIL;
            }

            return InteractionResult.PASS;
        });
    }
}