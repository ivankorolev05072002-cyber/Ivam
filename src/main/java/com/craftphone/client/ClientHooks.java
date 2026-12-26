package com.craftphone.client;

import com.craftphone.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public class ClientHooks {
    public static void openLaptop(BlockPos pos) {
        open(pos);
    }

    public static void openPhone() {
        open(null);
    }

    private static void open(BlockPos laptop) {
        ClientState.laptop = laptop;
        ClientState.data = ClientState.EMPTY; // это может быть телефон другого аккаунта
        Minecraft.getInstance().setScreen(new HomeScreen());
        Net.send(Net.OPEN, 0, null, "");
    }
}
