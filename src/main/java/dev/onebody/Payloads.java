package dev.onebody;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class Payloads {
    /** Сдвиг мыши помощника */
    public record Look(float dx, float dy) implements CustomPayload {
        public static final Id<Look> ID = new Id<>(Identifier.of("onebody", "look"));
        public static final PacketCodec<RegistryByteBuf, Look> CODEC = PacketCodec.tuple(
                PacketCodecs.FLOAT, Look::dx, PacketCodecs.FLOAT, Look::dy, Look::new);
        public Id<Look> getId() { return ID; }
    }

    /** Курсор в инвентаре; action: 0 - движение, 1 - нажал, 2 - отпустил, 3 - колесо */
    public record Cursor(float x, float y, int button, int action, float wheel) implements CustomPayload {
        public static final Id<Cursor> ID = new Id<>(Identifier.of("onebody", "cursor"));
        public static final PacketCodec<RegistryByteBuf, Cursor> CODEC = PacketCodec.tuple(
                PacketCodecs.FLOAT, Cursor::x, PacketCodecs.FLOAT, Cursor::y,
                PacketCodecs.VAR_INT, Cursor::button, PacketCodecs.VAR_INT, Cursor::action,
                PacketCodecs.FLOAT, Cursor::wheel, Cursor::new);
        public Id<Cursor> getId() { return ID; }
    }

    public record Keys(int mask, float yaw, float pitch, float scroll) implements CustomPayload {
        public static final Id<Keys> ID = new Id<>(Identifier.of("onebody", "keys"));
        public static final PacketCodec<RegistryByteBuf, Keys> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Keys::mask, PacketCodecs.FLOAT, Keys::yaw,
                PacketCodecs.FLOAT, Keys::pitch, PacketCodecs.FLOAT, Keys::scroll, Keys::new);
        public Id<Keys> getId() { return ID; }
    }

    public record Input(int mask, float yaw, float pitch, float scroll) implements CustomPayload {
        public static final Id<Input> ID = new Id<>(Identifier.of("onebody", "input"));
        public static final PacketCodec<RegistryByteBuf, Input> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Input::mask, PacketCodecs.FLOAT, Input::yaw,
                PacketCodecs.FLOAT, Input::pitch, PacketCodecs.FLOAT, Input::scroll, Input::new);
        public Id<Input> getId() { return ID; }
    }

    /** Из чьих скинов собрать тело */
    public record Skin(boolean on, java.util.UUID body, java.util.UUID head, java.util.UUID torso,
                       java.util.UUID legs) implements CustomPayload {
        public static final Id<Skin> ID = new Id<>(Identifier.of("onebody", "skin"));
        public static final PacketCodec<RegistryByteBuf, Skin> CODEC = PacketCodec.of(Skin::write, Skin::read);

        private static void write(Skin s, RegistryByteBuf buf) {
            buf.writeBoolean(s.on);
            buf.writeUuid(s.body);
            buf.writeUuid(s.head);
            buf.writeUuid(s.torso);
            buf.writeUuid(s.legs);
        }

        private static Skin read(RegistryByteBuf buf) {
            return new Skin(buf.readBoolean(), buf.readUuid(), buf.readUuid(), buf.readUuid(), buf.readUuid());
        }

        public Id<Skin> getId() { return ID; }
    }

    /** state: 0 - выключено, 1 - хозяин тела, 2 - помощник; groups: биты Control */
    public record Role(int state, int groups) implements CustomPayload {
        public static final Id<Role> ID = new Id<>(Identifier.of("onebody", "role"));
        public static final PacketCodec<RegistryByteBuf, Role> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Role::state, PacketCodecs.VAR_INT, Role::groups, Role::new);
        public Id<Role> getId() { return ID; }
    }
}
