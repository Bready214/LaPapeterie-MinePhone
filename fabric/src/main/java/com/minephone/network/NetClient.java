package com.minephone.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Partie client du réseau (jamais chargée sur le serveur). */
public final class NetClient {
    private NetClient() {}

    static void send(ResourceLocation id, CompoundTag tag, byte[] data) {
        FriendlyByteBuf b = PacketByteBufs.create();
        if (tag != null) b.writeNbt(tag); else b.writeByteArray(data);
        ClientPlayNetworking.send(id, b);
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Net.TO_CLIENT, (mc, h, buf, rs) -> {
            CompoundTag t = buf.readNbt();
            if (t != null) mc.execute(() -> com.minephone.client.ClientPhone.handle(t));
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.VOICE_DOWN, (mc, h, buf, rs) -> {
            byte[] d = buf.readByteArray(4096);
            mc.execute(() -> com.minephone.client.VoiceClient.receive(d));
        });
    }
}
