package com.kontib.reg;

import net.minecraftforge.fml.common.Mod;

@Mod(KontibMod.ID)
public class KontibMod {
    public static final String ID = "kontibreg";

    public KontibMod() {
        Net.register();
    }
}
