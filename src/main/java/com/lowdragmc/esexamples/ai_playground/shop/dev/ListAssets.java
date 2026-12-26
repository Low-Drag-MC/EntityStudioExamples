package com.lowdragmc.esexamples.ai_playground.shop.dev;

import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.HUDLayer;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;

/** Makes what a customer on an errand wears: their list, their purse and how the keeper looks at them. */
final class ListAssets {

    private ListAssets() {}

    static void build() {
        HUDComponent list = new HUDComponent();
        list.setTemplate(AssetRef.of(ShopRoom.LIST));
        list.setLayer(HUDLayer.BELOW_VANILLA);
        ESObject root = new ESObject("customer");
        root.addComponent(list);
        Files.prefab(ShopRoom.CUSTOMER, root);
    }
}
