package dev.chestquest.mixin;

import dev.chestquest.ChestQuest;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenHandler.class)
abstract class ScreenHandlerMixin {
    @Inject(method = "updateSlotStacks", at = @At("TAIL"))
    private void chestquest$full(int revision, List<ItemStack> stacks, ItemStack cursor, CallbackInfo ci) {
        ChestQuest.synchronizedSlots((ScreenHandler) (Object) this, -1, stacks.size());
    }

    @Inject(method = "setStackInSlot", at = @At("TAIL"))
    private void chestquest$slot(int slot, int revision, ItemStack stack, CallbackInfo ci) {
        ChestQuest.synchronizedSlots((ScreenHandler) (Object) this, slot, -1);
    }
}
