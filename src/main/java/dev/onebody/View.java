package dev.onebody;

import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** То, что видит тело: HUD и открытое меню. Координаты от левого верхнего угла меню. */
public record View(boolean open, int width, int height, List<Item> slots, ItemStack held, float x, float y,
                   List<ItemStack> hotbar, int selected, float health, int food, int armor, int level)
        implements CustomPayload {
    public record Item(int x, int y, ItemStack stack) {}

    public static final Id<View> ID = new Id<>(Identifier.of("onebody", "view"));
    public static final PacketCodec<RegistryByteBuf, View> CODEC = PacketCodec.of(View::write, View::read);

    private static void write(View v, RegistryByteBuf buf) {
        buf.writeBoolean(v.open);
        buf.writeVarInt(v.width);
        buf.writeVarInt(v.height);
        buf.writeVarInt(v.slots.size());
        for (Item item : v.slots) {
            buf.writeInt(item.x());
            buf.writeInt(item.y());
            ItemStack.OPTIONAL_PACKET_CODEC.encode(buf, item.stack());
        }
        ItemStack.OPTIONAL_PACKET_CODEC.encode(buf, v.held);
        buf.writeFloat(v.x);
        buf.writeFloat(v.y);
        buf.writeVarInt(v.hotbar.size());
        for (ItemStack stack : v.hotbar) ItemStack.OPTIONAL_PACKET_CODEC.encode(buf, stack);
        buf.writeVarInt(v.selected);
        buf.writeFloat(v.health);
        buf.writeVarInt(v.food);
        buf.writeVarInt(v.armor);
        buf.writeVarInt(v.level);
    }

    private static View read(RegistryByteBuf buf) {
        boolean open = buf.readBoolean();
        int width = buf.readVarInt(), height = buf.readVarInt();
        int count = buf.readVarInt();
        List<Item> slots = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int sx = buf.readInt(), sy = buf.readInt();
            slots.add(new Item(sx, sy, ItemStack.OPTIONAL_PACKET_CODEC.decode(buf)));
        }
        ItemStack held = ItemStack.OPTIONAL_PACKET_CODEC.decode(buf);
        float x = buf.readFloat(), y = buf.readFloat();
        int bar = buf.readVarInt();
        List<ItemStack> hotbar = new ArrayList<>();
        for (int i = 0; i < bar; i++) hotbar.add(ItemStack.OPTIONAL_PACKET_CODEC.decode(buf));
        return new View(open, width, height, slots, held, x, y, hotbar,
                buf.readVarInt(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public Id<View> getId() { return ID; }
}
