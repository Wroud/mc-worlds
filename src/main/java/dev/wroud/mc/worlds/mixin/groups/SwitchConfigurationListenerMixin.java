package dev.wroud.mc.worlds.mixin.groups;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.authlib.GameProfile;

import dev.wroud.mc.worlds.manager.group.transition.GroupTransitions;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerConfigurationPacketListenerImpl.class)
public abstract class SwitchConfigurationListenerMixin extends ServerCommonPacketListenerImpl {

    @Shadow
    @Final
    private GameProfile gameProfile;

    private SwitchConfigurationListenerMixin(MinecraftServer server, Connection connection,
            CommonListenerCookie cookie) {
        super(server, connection, cookie);
    }

    @WrapWithCondition(
            method = "startConfiguration",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerConfigurationPacketListenerImpl;addOptionalTasks()V"))
    private boolean mcworlds$switchKeepsAcceptedPacks(ServerConfigurationPacketListenerImpl listener) {
        return !GroupTransitions.isSwitching(this.server, this.gameProfile.id());
    }
}
