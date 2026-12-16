package dev.otectus.mcacorpses.network;

import dev.otectus.mcacorpses.client.ClientCorpseRegistry;
import dev.otectus.mcacorpses.corpse.McaCorpseData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Syncs an MCA corpse's sanitized visual snapshot, entity type, name, and role outfit to clients
 * so {@code CorpseRendererHook} can render an exact detached MCA villager model.
 */
public record CorpseAppearancePacket(
        int corpseEntityId,
        String villagerEntityType,
        String villagerName,
        String roleOutfit,
        CompoundTag snapshotNbt) {

    private static final long MAX_NBT_BYTES = 524_288L;

    public static CorpseAppearancePacket from(int entityId, McaCorpseData data) {
        CompoundTag visual = data.snapshotNbt();
        if (visual.sizeInBytes() > MAX_NBT_BYTES) {
            visual = new CompoundTag();
        }
        return new CorpseAppearancePacket(
                entityId,
                data.villagerEntityType(),
                limit(data.villagerName(), 128),
                limit(data.roleOutfit(), 256),
                visual);
    }

    private static String limit(String value, int length) {
        if (value == null) {
            return "";
        }
        return value.length() > length ? value.substring(0, length) : value;
    }

    public static void encode(CorpseAppearancePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.corpseEntityId);
        buf.writeUtf(msg.villagerEntityType == null ? "mca:male_villager" : msg.villagerEntityType, 128);
        buf.writeUtf(msg.villagerName == null ? "" : msg.villagerName, 128);
        buf.writeUtf(msg.roleOutfit == null ? "" : msg.roleOutfit, 256);
        buf.writeNbt(msg.snapshotNbt == null ? new CompoundTag() : msg.snapshotNbt);
    }

    public static CorpseAppearancePacket decode(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        String type = buf.readUtf(128);
        String name = buf.readUtf(128);
        String outfit = buf.readUtf(256);
        CompoundTag tag = buf.readNbt(new NbtAccounter(MAX_NBT_BYTES));
        return new CorpseAppearancePacket(id, type, name, outfit.isBlank() ? null : outfit,
                tag == null ? new CompoundTag() : tag);
    }

    public static void handle(CorpseAppearancePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientCorpseRegistry.put(
                        msg.corpseEntityId,
                        msg.villagerEntityType,
                        msg.villagerName,
                        msg.roleOutfit,
                        msg.snapshotNbt)));
        ctx.setPacketHandled(true);
    }
}
