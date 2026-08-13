package me.zyouime.mre;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import me.zyouime.mre.msdf.MsdfFont;
import net.fabricmc.api.ModInitializer;

public final class MREMod implements ModInitializer {

	public static final String MOD_ID = "mre";

    private static final Supplier<MsdfFont> BIKO_FONT = Suppliers.memoize(() -> MsdfFont.builder().atlas("biko").data("biko").build());

    @Override
    public void onInitialize() {
    }

}