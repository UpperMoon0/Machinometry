package rig;

import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class RecipeInspection implements IModPlugin {
    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.parse("inspection_rig:recipes");
    }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
        Rig.inspectRecipes = () -> verify(runtime);
    }

    @Override public void onRuntimeUnavailable() {
        Rig.inspectRecipes = null;
    }

    private static void verify(IJeiRuntime runtime) {
        var mc = Minecraft.getInstance();
        var factory = runtime.getJeiHelpers().getFocusFactory();
        var missing = new ArrayList<ResourceLocation>();
        int checked = 0;
        for (var id : BuiltInRegistries.ITEM.keySet()) {
            if (!id.getNamespace().equals("machinometry") && !id.getNamespace().startsWith("machinometry_")) continue;
            var item = BuiltInRegistries.ITEM.get(id);
            var output = factory.createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, item.getDefaultInstance());
            boolean found = runtime.getRecipeManager().createRecipeLookup(RecipeTypes.CRAFTING)
                    .limitFocus(List.of(output)).get()
                    .anyMatch(holder -> holder.value().getResultItem(mc.level.registryAccess()).is(item));
            if (!found) missing.add(id);
            checked++;
        }
        if (checked != 121 || !missing.isEmpty()) {
            throw new AssertionError("JEI checked " + checked + " instruments, missing crafting outputs " + missing);
        }
        System.out.println("RIG JEI crafting outputs " + checked);
        var sample = BuiltInRegistries.ITEM.get(ResourceLocation.parse("machinometry_mekanism:chemical_tank"));
        runtime.getRecipesGui().show(factory.createFocus(RecipeIngredientRole.OUTPUT,
                VanillaTypes.ITEM_STACK, sample.getDefaultInstance()));
    }
}
