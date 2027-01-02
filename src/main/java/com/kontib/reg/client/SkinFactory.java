package com.kontib.reg.client;

import com.kontib.reg.Appearance;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** Рисует скин-бланк кодом. Персонаж всегда в нижнем белье. */
public class SkinFactory {
    private static final Map<Appearance, ResourceLocation> CACHE = new HashMap<>();
    private static final int[] SKIN = {0xF1C7A5, 0xC68E65, 0x7A4B30};
    private static final int HAIR = 0x4A2E1B, CLOTH = 0x8C8C96;

    public static ResourceLocation get(Appearance look) {
        return CACHE.computeIfAbsent(look, a -> {
            ResourceLocation id = new ResourceLocation("kontibreg",
                    "skin/" + (a.female() ? 1 : 0) + "_" + a.face() + "_" + a.hair() + "_" + a.beard() + "_" + a.tone());
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(draw(a)));
            return id;
        });
    }

    private static void rect(NativeImage img, int x, int y, int w, int h, int rgb) {
        // NativeImage хранит цвет в порядке ABGR
        int abgr = 0xFF000000 | (rgb & 0xFF) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 0xFF);
        for (int i = x; i < x + w; i++)
            for (int j = y; j < y + h; j++) img.setPixelRGBA(i, j, abgr);
    }

    private static void box(NativeImage img, int u, int v, int w, int h, int d, int rgb) {
        rect(img, u + d, v, w * 2, d, rgb);
        rect(img, u, v + d, 2 * (w + d), h, rgb);
    }

    private static int shade(int rgb, float k) {
        return (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k);
    }

    private static NativeImage draw(Appearance a) {
        NativeImage img = new NativeImage(64, 64, true);
        int skin = SKIN[a.tone()];
        int arm = a.female() ? 3 : 4;

        box(img, 0, 0, 8, 8, 8, skin);       // голова
        box(img, 16, 16, 8, 12, 4, skin);    // тело
        box(img, 40, 16, arm, 12, 4, skin);  // руки
        box(img, 32, 48, arm, 12, 4, skin);
        box(img, 0, 16, 4, 12, 4, skin);     // ноги
        box(img, 16, 48, 4, 12, 4, skin);

        // Бельё
        rect(img, 16, 29, 24, 3, CLOTH);
        rect(img, 0, 20, 16, 4, CLOTH);
        rect(img, 16, 52, 16, 4, CLOTH);
        if (a.female()) rect(img, 16, 22, 24, 4, CLOTH);

        // Лицо (перед головы начинается в 8,8)
        rect(img, 9, 12, 2, 1, 0xFFFFFF);
        rect(img, 13, 12, 2, 1, 0xFFFFFF);
        rect(img, 10, 12, 1, 1, 0x3B5B8C);
        rect(img, 13, 12, 1, 1, 0x3B5B8C);
        rect(img, 11, 14, 2, 1, shade(skin, 0.7f));
        int jaw = shade(skin, 0.78f);
        if (a.face() == 0) {            // овальное
            rect(img, 8, 15, 1, 1, jaw);
            rect(img, 15, 15, 1, 1, jaw);
        } else if (a.face() == 1) {     // квадратное
            rect(img, 8, 13, 1, 3, jaw);
            rect(img, 15, 13, 1, 3, jaw);
        } else {                        // острое
            rect(img, 8, 14, 2, 2, jaw);
            rect(img, 14, 14, 2, 2, jaw);
            rect(img, 10, 15, 1, 1, jaw);
            rect(img, 13, 15, 1, 1, jaw);
        }

        // Растительность на лице
        if (a.beard() == 1) rect(img, 10, 13, 4, 1, HAIR);
        if (a.beard() == 2) {
            rect(img, 10, 13, 4, 1, HAIR);
            rect(img, 11, 15, 2, 1, HAIR);
        }
        if (a.beard() == 3) {
            rect(img, 8, 14, 3, 2, HAIR);
            rect(img, 13, 14, 3, 2, HAIR);
            rect(img, 11, 15, 2, 1, HAIR);
            rect(img, 10, 13, 4, 1, HAIR);
        }

        // Волосы: внешний слой головы (u + 32)
        if (a.hair() == 1 || a.hair() == 2) {
            int side = a.hair() == 1 ? 3 : 8;
            rect(img, 40, 0, 8, 8, HAIR);                // макушка
            rect(img, 40, 8, 8, 2, HAIR);                // чёлка
            rect(img, 32, 8, 8, side, HAIR);             // бок
            rect(img, 48, 8, 8, side, HAIR);             // бок
            rect(img, 56, 8, 8, a.hair() == 1 ? 5 : 8, HAIR); // затылок
            if (a.hair() == 2) rect(img, 32, 36, 8, 5, HAIR); // пряди по спине
        } else if (a.hair() == 3) {
            rect(img, 43, 0, 2, 8, HAIR);
            rect(img, 43, 8, 2, 2, HAIR);
            rect(img, 59, 8, 2, 7, HAIR);
        }
        return img;
    }
}
