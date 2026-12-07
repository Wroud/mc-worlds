package dev.wroud.mc.worlds.mixin.groups;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import dev.wroud.mc.worlds.manager.group.transition.GroupTransitions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SwitchGamePacketListenerMixin {

    @Shadow
    public ServerPlayer player;

    @Shadow
    private boolean waitingForSwitchToConfig;

    @WrapOperation(
            method = "removePlayerFromWorld",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void mcworlds$switchIsNoLeave(PlayerList playerList, Component message, boolean overlay,
            Operation<Void> original) {
        if (!GroupTransitions.isSwitching(this.player)) {
            original.call(playerList, message, overlay);
        }
    }

    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;tickPlayer()Z"))
    private boolean mcworlds$leftPlayerDoesNotTick(ServerGamePacketListenerImpl listener, Operation<Boolean> original) {
        return !this.waitingForSwitchToConfig && original.call(listener);
    }
}
