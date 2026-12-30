package com.example.client.module.hud;

import com.example.client.module.Feature;
import net.minecraft.client.Minecraft;

public class Ping extends HudElement {
    public Ping() {super("Ping",4,40);}

    @Override
    public String text(Minecraft client) {
        //if (client.player != null) return "no";
        return client.getConnection().getOnlinePlayers().size() + " ms";
    }
}
