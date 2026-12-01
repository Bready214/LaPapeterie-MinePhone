package com.minephone.network;

import com.minephone.MinePhone;
import com.minephone.server.CallManager;
import com.minephone.server.ServerPhone;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/**
 * Deux canaux simples : des actions (un CompoundTag avec un champ "a") dans les deux sens,
 * et la voix des appels (IMA-ADPCM mono 16 kHz) relayée par le serveur.
 */
public final class Net {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MinePhone.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public record ToServer(CompoundTag tag) {}
    public record ToClient(CompoundTag tag) {}
    public record VoiceUp(byte[] data) {}
    public record VoiceDown(byte[] data) {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(ToServer.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, b) -> b.writeNbt(m.tag()))
                .decoder(b -> new ToServer(b.readNbt()))
                .consumerMainThread((ToServer m, Supplier<NetworkEvent.Context> ctx) -> {
                    ServerPlayer p = ctx.get().getSender();
                    if (p != null && m.tag() != null) ServerPhone.handle(p, m.tag());
                }).add();
        CHANNEL.messageBuilder(ToClient.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> b.writeNbt(m.tag()))
                .decoder(b -> new ToClient(b.readNbt()))
                .consumerMainThread((ToClient m, Supplier<NetworkEvent.Context> ctx) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.minephone.client.ClientPhone.handle(m.tag())))
                .add();
        CHANNEL.messageBuilder(VoiceUp.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, b) -> b.writeByteArray(m.data()))
                .decoder(b -> new VoiceUp(b.readByteArray(4096)))
                .consumerMainThread((VoiceUp m, Supplier<NetworkEvent.Context> ctx) -> {
                    ServerPlayer p = ctx.get().getSender();
                    if (p != null) CallManager.voice(p, m.data());
                }).add();
        CHANNEL.messageBuilder(VoiceDown.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> b.writeByteArray(m.data()))
                .decoder(b -> new VoiceDown(b.readByteArray(4096)))
                .consumerMainThread((VoiceDown m, Supplier<NetworkEvent.Context> ctx) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.minephone.client.VoiceClient.receive(m.data())))
                .add();
    }

    public static void toPlayer(ServerPlayer p, CompoundTag tag) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new ToClient(tag));
    }

    public static void toServer(CompoundTag tag) {
        CHANNEL.sendToServer(new ToServer(tag));
    }

    @SuppressWarnings("unused")
    private static void unused(FriendlyByteBuf b) {}
}
