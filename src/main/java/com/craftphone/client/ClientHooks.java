package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.Minecraft;

public class ClientHooks {
    public static void openPhone() {
        Minecraft.getInstance().setScreen(new HomeScreen());
        Net.send(Net.OPEN, 0, null, "");
    }
}
