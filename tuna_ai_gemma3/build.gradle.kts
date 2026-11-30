plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName.set("tuna_ai_gemma3")
    dynamicDelivery {
        deliveryType.set("on-demand")
    }
}