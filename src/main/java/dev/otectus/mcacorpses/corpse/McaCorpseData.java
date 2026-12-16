package dev.otectus.mcacorpses.corpse;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;

import java.util.LinkedHashSet;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent metadata attached to an MCA villager {@code CorpseEntity} under
 * {@code persistentData.getCompound("mcacorpses:data")}.
 */
public final class McaCorpseData {

    public static final String DATA_KEY = "mcacorpses:data";
    public static final int SCHEMA_VERSION = 1;

    private int schemaVersion = SCHEMA_VERSION;
    private String villagerEntityType;
    private UUID villagerUuid;
    private String villagerName;
    private VillagerKind kind;
    private boolean hostile;
    private UUID owner;
    private String roleOutfit;
    private OptionalInt homeVillageId = OptionalInt.empty();
    private String homeVillageName;
    private CompoundTag snapshotNbt = new CompoundTag();
    private CompoundTag revivalNbt = new CompoundTag();
    private int mcaAge;
    private int mcaEmptyAge = -1;
    private boolean revived;
    private final Set<UUID> looters = new LinkedHashSet<>();

    public McaCorpseData(
            String villagerEntityType,
            UUID villagerUuid,
            String villagerName,
            VillagerKind kind,
            boolean hostile,
            String roleOutfit,
            OptionalInt homeVillageId,
            String homeVillageName,
            CompoundTag snapshotNbt,
            CompoundTag revivalNbt) {
        this.villagerEntityType = villagerEntityType == null ? "mca:male_villager" : villagerEntityType;
        this.villagerUuid = villagerUuid == null ? UUID.randomUUID() : villagerUuid;
        this.villagerName = villagerName == null ? "" : villagerName;
        this.kind = kind == null ? VillagerKind.VILLAGER : kind;
        this.hostile = hostile;
        this.roleOutfit = roleOutfit;
        this.homeVillageId = homeVillageId == null ? OptionalInt.empty() : homeVillageId;
        this.homeVillageName = homeVillageName;
        this.snapshotNbt = snapshotNbt == null ? new CompoundTag() : snapshotNbt.copy();
        this.revivalNbt = revivalNbt == null ? new CompoundTag() : revivalNbt.copy();
    }

    public static boolean isMcaCorpse(Entity entity) {
        return entity != null
                && CorpseBinding.isCorpseEntity(entity)
                && entity.getPersistentData().contains(DATA_KEY, Tag.TAG_COMPOUND);
    }

    public static McaCorpseData read(Entity entity) {
        if (!isMcaCorpse(entity)) {
            return null;
        }
        return fromNbt(entity.getPersistentData().getCompound(DATA_KEY));
    }

    public static void write(Entity entity, McaCorpseData data) {
        if (entity == null || data == null) {
            return;
        }
        entity.getPersistentData().put(DATA_KEY, data.toNbt());
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("SchemaVersion", schemaVersion);
        tag.putString("EntityType", villagerEntityType);
        tag.putUUID("VillagerUuid", villagerUuid);
        tag.putString("VillagerName", villagerName);
        tag.putString("Kind", kind.name());
        tag.putBoolean("Hostile", hostile);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        if (roleOutfit != null && !roleOutfit.isBlank()) {
            tag.putString("RoleOutfit", roleOutfit);
        }
        homeVillageId.ifPresent(id -> tag.putInt("HomeVillageId", id));
        if (homeVillageName != null && !homeVillageName.isBlank()) {
            tag.putString("HomeVillageName", homeVillageName);
        }
        tag.put("SnapshotNbt", snapshotNbt);
        tag.put("RevivalNbt", revivalNbt);
        tag.putInt("McaAge", mcaAge);
        tag.putInt("McaEmptyAge", mcaEmptyAge);
        tag.putBoolean("Revived", revived);
        if (!looters.isEmpty()) {
            ListTag list = new ListTag();
            for (UUID id : looters) {
                list.add(StringTag.valueOf(id.toString()));
            }
            tag.put("Looters", list);
        }
        return tag;
    }

    public static McaCorpseData fromNbt(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) {
            return null;
        }
        String type = tag.getString("EntityType");
        UUID uuid = tag.hasUUID("VillagerUuid") ? tag.getUUID("VillagerUuid") : UUID.randomUUID();
        String name = tag.getString("VillagerName");
        VillagerKind kind = VillagerKind.fromId(tag.getString("Kind"));
        boolean hostile = tag.getBoolean("Hostile");
        String outfit = tag.contains("RoleOutfit", Tag.TAG_STRING) ? tag.getString("RoleOutfit") : null;
        OptionalInt villageId = tag.contains("HomeVillageId", Tag.TAG_INT)
                ? OptionalInt.of(tag.getInt("HomeVillageId"))
                : OptionalInt.empty();
        String villageName = tag.contains("HomeVillageName", Tag.TAG_STRING) ? tag.getString("HomeVillageName") : null;
        CompoundTag snapshot = tag.getCompound("SnapshotNbt");
        CompoundTag revival = tag.getCompound("RevivalNbt");

        McaCorpseData data = new McaCorpseData(type, uuid, name, kind, hostile, outfit, villageId, villageName, snapshot, revival);
        if (tag.contains("SchemaVersion", Tag.TAG_INT)) {
            data.schemaVersion = tag.getInt("SchemaVersion");
        }
        data.owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        data.mcaAge = tag.getInt("McaAge");
        data.mcaEmptyAge = tag.contains("McaEmptyAge", Tag.TAG_INT) ? tag.getInt("McaEmptyAge") : -1;
        data.revived = tag.getBoolean("Revived");
        if (tag.contains("Looters", Tag.TAG_LIST)) {
            ListTag list = tag.getList("Looters", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                try {
                    data.looters.add(UUID.fromString(list.getString(i)));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return data;
    }

    public int schemaVersion() {
        return schemaVersion;
    }

    public String villagerEntityType() {
        return villagerEntityType;
    }

    public UUID villagerUuid() {
        return villagerUuid;
    }

    public String villagerName() {
        return villagerName;
    }

    public VillagerKind kind() {
        return kind;
    }

    public boolean hostile() {
        return hostile;
    }

    public UUID owner() {
        return owner;
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
    }

    public String roleOutfit() {
        return roleOutfit;
    }

    public OptionalInt homeVillageId() {
        return homeVillageId;
    }

    public String homeVillageName() {
        return homeVillageName;
    }

    public CompoundTag snapshotNbt() {
        return snapshotNbt;
    }

    public CompoundTag revivalNbt() {
        return revivalNbt;
    }

    public int mcaAge() {
        return mcaAge;
    }

    public void setMcaAge(int mcaAge) {
        this.mcaAge = mcaAge;
    }

    public int mcaEmptyAge() {
        return mcaEmptyAge;
    }

    public void setMcaEmptyAge(int mcaEmptyAge) {
        this.mcaEmptyAge = mcaEmptyAge;
    }

    public boolean revived() {
        return revived;
    }

    public void setRevived(boolean revived) {
        this.revived = revived;
    }

    public Set<UUID> looters() {
        return looters;
    }

    public boolean hasLooted(UUID playerUuid) {
        return playerUuid != null && looters.contains(playerUuid);
    }

    public void markLooted(UUID playerUuid) {
        if (playerUuid != null) {
            looters.add(playerUuid);
        }
    }
}
