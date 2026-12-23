package dev.aero.client.mixin;

import dev.aero.client.AeroClient;
import dev.aero.client.Visuals;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ChatHud.class, priority = 2000)
public class ChatHudMixin {
    @org.spongepowered.asm.mixin.Unique
    private Text aero$raw;

    /** On the long overload: player chat calls it directly, everything else goes through it as well. */
    @ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"), argsOnly = true, require = 0)
    private Text aero$stamp(Text message) {
        aero$raw = message;
        if (message == null) {
            return message;
        }
        try {
            message = dev.aero.client.social.ClientUsers.badgeChat(message);
        } catch (Throwable ignored) {
        }
        if (AeroClient.CONFIG != null && AeroClient.CONFIG.chatHeads) {
            try {
                message = dev.aero.client.Extras.withHead(message);
            } catch (Throwable ignored) {
            }
        }
        if (AeroClient.CONFIG == null || !AeroClient.CONFIG.chatTimestamps) {
            return message;
        }
        return Text.literal(Visuals.clockPrefix()).append(message);
    }

    /** 1.21.11 draws the chat background through ChatHud.Backend; its black fills are the background. */
    @ModifyArg(method = "render(Lnet/minecraft/client/gui/hud/ChatHud$Backend;IIZ)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/ChatHud$Backend;fill(IIIII)V"), index = 4, require = 0)
    private int aero$noChatBg(int color) {
        if (AeroClient.CONFIG != null && AeroClient.CONFIG.noChatBg && ((color & 0x00FFFFFF) == 0)) {
            return 0;
        }
        return color;
    }

    @Inject(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("TAIL"), require = 0)
    private void aero$translate(Text message, net.minecraft.network.message.MessageSignatureData signature,
                                net.minecraft.client.gui.hud.MessageIndicator indicator, CallbackInfo ci) {
        try {
            dev.aero.client.ChatTranslate.onIncoming(aero$raw); // as sent, without timestamp, badge and head
        } catch (Throwable ignored) {
        }
    }

    @Inject(method = "addMessage(Lnet/minecraft/text/Text;)V", at = @At("HEAD"), require = 0)
    private void aero$autoText(Text message, CallbackInfo ci) {
        if (message == null) {
            return;
        }
        String line = message.getString();
        dev.aero.client.Visuals.onChatLine(line);
        if (dev.aero.client.Visuals.isOwnKillLine(line)) {
            dev.aero.client.Extras.streak++;
            dev.aero.client.FightRecap.onKillLine(line);
            dev.aero.client.cosmetic.CosmeticEffects.onKill();
        }
    }
}
