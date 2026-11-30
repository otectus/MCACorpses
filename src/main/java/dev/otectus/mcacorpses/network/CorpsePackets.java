package dev.otectus.mcacorpses.network;

import dev.otectus.mcacorpses.McaCorpses;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/**
 * Network channel (`mcacorpses:main`, protocol 1) for syncing corpse visual snapshots.
 */
public final class CorpsePackets {

    private static final String PROTOCOL = "1";
    private static SimpleChannel channel;

    private CorpsePackets() {
    }

    public static void register() {
        if (channel != null) {
            return;
        }
        channel = NetworkRegistry.newSimpleChannel(
                McaCorpses.id("main"),
                () -> PROTOCOL,
                PROTOCOL::equals,
                PROTOCOL::equals);
        channel.registerMessage(
                0,
                CorpseAppearancePacket.class,
                CorpseAppearancePacket::encode,
                CorpseAppearancePacket::decode,
                CorpseAppearancePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendToPlayer(ServerPlayer player, CorpseAppearancePacket packet) {
        if (channel != null && player != null && packet != null) {
            channel.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }
    }

    public static void sendToTracking(Entity tracked, CorpseAppearancePacket packet) {
        if (channel != null && tracked != null && packet != null && !tracked.level().isClientSide) {
            channel.send(PacketDistributor.TRACKING_ENTITY.with(() -> tracked), packet);
        }
    }
}
