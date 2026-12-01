package dev.chestquest.mixin;

import dev.chestquest.ChestQuest;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerInteractionManager.class)
abstract class InteractionMixin {
    @Inject(method = "interactBlock", at = @At("RETURN"))
    private void chestquest$block(ClientPlayerEntity player, Hand hand, BlockHitResult hit,
                                  CallbackInfoReturnable<ActionResult> cir) {
        if (cir.getReturnValue().isAccepted()) ChestQuest.interacted(hit.getBlockPos());
        else ChestQuest.unrelatedInteraction();
    }

    @Inject(method = "interactItem", at = @At("HEAD"))
    private void chestquest$item(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        ChestQuest.unrelatedInteraction();
    }

    @Inject(method = "interactEntity", at = @At("HEAD"))
    private void chestquest$entity(PlayerEntity player, Entity entity, Hand hand,
                                   CallbackInfoReturnable<ActionResult> cir) {
        ChestQuest.unrelatedInteraction();
    }

    @Inject(method = "interactEntityAtLocation", at = @At("HEAD"))
    private void chestquest$entityAt(PlayerEntity player, Entity entity, EntityHitResult hit, Hand hand,
                                     CallbackInfoReturnable<ActionResult> cir) {
        ChestQuest.unrelatedInteraction();
    }

    @Inject(method = "clickSlot", at = @At("TAIL"))
    private void chestquest$click(int syncId, int slot, int button, SlotActionType action, PlayerEntity player,
                                  CallbackInfo ci) {
        ChestQuest.clicked(syncId);
    }
}
