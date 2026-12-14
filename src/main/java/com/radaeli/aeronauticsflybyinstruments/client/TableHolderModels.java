package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * The moving parts of the Table Holder ball joint, drawn by the table renderer while the panel is tilted (the block
 * model then keeps only the foot). Authored facing UP in the holder's frame, like the block model.
 */
final class TableHolderModels {
    private TableHolderModels() {}

    static final ModelResourceLocation HEAD = model("table_holder_head");
    static final ModelResourceLocation BALL = model("table_holder_ball");
    static final ModelResourceLocation SLEEVE = model("table_holder_sleeve");
    static final ModelResourceLocation ROD = model("table_holder_rod");

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID,
                "block/" + name));
    }

    static void registerModels(ModelEvent.RegisterAdditional event) {
        for (var model : new ModelResourceLocation[]{HEAD, BALL, SLEEVE, ROD}) event.register(model);
    }
}
