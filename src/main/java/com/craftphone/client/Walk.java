package com.craftphone.client;

import com.craftphone.CraftPhone;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.player.Input;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Ходьба с открытым телефоном. В играх и при наборе текста клавиши заняты телефоном. */
@Mod.EventBusSubscriber(modid = CraftPhone.ID, value = Dist.CLIENT)
public class Walk {
    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof PhoneScreen phone) || phone instanceof GameScreen || ClientState.laptop != null
                || phone.getFocused() instanceof EditBox) return;
        boolean up = down(mc, mc.options.keyUp), back = down(mc, mc.options.keyDown);
        boolean left = down(mc, mc.options.keyLeft), right = down(mc, mc.options.keyRight);
        boolean sneak = down(mc, mc.options.keyShift);
        float slow = sneak ? 0.3f : 1f;
        Input input = event.getInput();
        input.up = up;
        input.down = back;
        input.left = left;
        input.right = right;
        input.forwardImpulse = ((up ? 1 : 0) - (back ? 1 : 0)) * slow;
        input.leftImpulse = ((left ? 1 : 0) - (right ? 1 : 0)) * slow;
        input.jumping = down(mc, mc.options.keyJump);
        input.shiftKeyDown = sneak;
        if (up && !sneak && down(mc, mc.options.keySprint)) event.getEntity().setSprinting(true);
    }

    private static boolean down(Minecraft mc, KeyMapping key) {
        InputConstants.Key k = key.getKey();
        return k.getType() == InputConstants.Type.KEYSYM && k.getValue() >= 0
                && InputConstants.isKeyDown(mc.getWindow().getWindow(), k.getValue());
    }
}
