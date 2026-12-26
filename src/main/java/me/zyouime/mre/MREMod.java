package me.zyouime.mre;

import me.zyouime.mre.utils.CRenderPipelines;
import net.fabricmc.api.ClientModInitializer;

public final class MREMod implements ClientModInitializer {
    public static final String MOD_ID = "mre";

    @Override
    public void onInitializeClient() {
        CRenderPipelines.register();
    }
}
