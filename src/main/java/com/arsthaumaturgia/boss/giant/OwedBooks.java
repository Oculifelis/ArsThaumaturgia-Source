package com.arsthaumaturgia.boss.giant;

import com.arsthaumaturgia.ArsThaumaturgia;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Burned books that could not be laid on their brazier. Each goes to its owner's inventory once they are online with room for it. */
public final class OwedBooks extends SavedData {
    public static final String ID = "ars_thaumaturgia_owed_books";
    public static final Factory<OwedBooks> FACTORY = new Factory<>(OwedBooks::new, OwedBooks::load);
    private static final int INTERVAL = 100;

    private record Owed(UUID owner, ItemStack book) {}

    private final List<Owed> books = new ArrayList<>();

    static void add(MinecraftServer server, UUID owner, ItemStack book) {
        OwedBooks data = server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
        data.books.add(new Owed(owner, book));
        data.setDirty();
    }

    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % INTERVAL != 0) return;
        OwedBooks data = server.overworld().getDataStorage().get(FACTORY, ID);
        if (data == null || data.books.isEmpty()) return;
        if (data.books.removeIf(owed -> {
            var player = server.getPlayerList().getPlayer(owed.owner);
            return player != null && player.isAlive() && player.getInventory().add(owed.book);
        })) data.setDirty();
    }

    public static OwedBooks load(CompoundTag tag, HolderLookup.Provider registries) {
        OwedBooks data = new OwedBooks();
        for (Tag entry : tag.getList("books", Tag.TAG_COMPOUND)) {
            CompoundTag owed = (CompoundTag) entry;
            ItemStack.parse(registries, owed.getCompound("book")).ifPresentOrElse(book -> data.books.add(new Owed(owed.getUUID("owner"), book)),
                    () -> ArsThaumaturgia.LOGGER.warn("A book from the Unwritten Hierophant could not be read: {}", owed));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Owed owed : books) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("owner", owed.owner);
            entry.put("book", owed.book.save(registries));
            list.add(entry);
        }
        tag.put("books", list);
        return tag;
    }
}
