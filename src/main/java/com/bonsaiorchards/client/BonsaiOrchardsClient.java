package com.bonsaiorchards.client;

import com.bonsaiorchards.BonsaiOrchardsMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;

public class BonsaiOrchardsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRendererRegistry.register(BonsaiOrchardsMod.BONSAI_POT_BE, BonsaiPotBlockEntityRenderer::new);
    }
}