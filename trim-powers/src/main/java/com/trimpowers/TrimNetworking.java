package com.trimpowers;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public class TrimNetworking {

    public static final ResourceLocation OPEN_HOST_MENU_ID =
        ResourceLocation.fromNamespaceAndPath("trim_powers", "open_host_menu");

    public record OpenHostMenuPayload() implements CustomPacketPayload {
        public static final Type<OpenHostMenuPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("trim_powers", "open_host_menu"));
        public static final StreamCodec<FriendlyByteBuf, OpenHostMenuPayload> CODEC =
            StreamCodec.unit(new OpenHostMenuPayload());

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void registerServer() {
        PayloadTypeRegistry.playC2S().register(OpenHostMenuPayload.TYPE, OpenHostMenuPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(OpenHostMenuPayload.TYPE,
            (payload, context) -> {
                ServerPlayer player = context.player();
                context.server().execute(() -> HostTrimAbility.openMenu(player));
            });
    }

    public static void registerClient() {
        PayloadTypeRegistry.playC2S().register(OpenHostMenuPayload.TYPE, OpenHostMenuPayload.CODEC);
    }
}
