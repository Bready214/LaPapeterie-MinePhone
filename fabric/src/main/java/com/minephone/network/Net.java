package com.minephone.network;

import com.minephone.MinePhone;
import com.minephone.server.CallManager;
import com.minephone.server.ServerPhone;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Actions (CompoundTag avec un champ "a") dans les deux sens, et voix des appels (IMA-ADPCM) relayée par le serveur. */
public final class Net {
    public static final ResourceLocation TO_SERVER = new ResourceLocation(MinePhone.MODID, "to_server");
    public static final ResourceLocation TO_CLIENT = new ResourceLocation(MinePhone.MODID, "to_client");
    public static final ResourceLocation VOICE_UP = new ResourceLocation(MinePhone.MODID, "voice_up");
    public static final ResourceLocation VOICE_DOWN = new ResourceLocation(MinePhone.MODID, "voice_down");

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(TO_SERVER, (server, p, h, buf, rs) -> {
            CompoundTag t = buf.readNbt();
            if (t != null) server.execute(() -> ServerPhone.handle(p, t));
        });
        ServerPlayNetworking.registerGlobalReceiver(VOICE_UP, (server, p, h, buf, rs) -> {
            byte[] d = buf.readByteArray(4096);
            server.execute(() -> CallManager.voice(p, d));
        });
    }

    public static void toPlayer(ServerPlayer p, CompoundTag tag) {
        FriendlyByteBuf b = PacketByteBufs.create();
        b.writeNbt(tag);
        ServerPlayNetworking.send(p, TO_CLIENT, b);
    }

    public static void voiceTo(ServerPlayer p, byte[] data) {
        FriendlyByteBuf b = PacketByteBufs.create();
        b.writeByteArray(data);
        ServerPlayNetworking.send(p, VOICE_DOWN, b);
    }

    public static void toServer(CompoundTag tag) {
        NetClient.send(TO_SERVER, tag, null);
    }

    public static void voiceUp(byte[] data) {
        NetClient.send(VOICE_UP, null, data);
    }
}
