package dev.onebody;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class Payloads {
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

    /** state: 0 - выключено, 1 - хозяин тела, 2 - помощник; groups: биты Control */
    public record Role(int state, int groups) implements CustomPayload {
        public static final Id<Role> ID = new Id<>(Identifier.of("onebody", "role"));
        public static final PacketCodec<RegistryByteBuf, Role> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Role::state, PacketCodecs.VAR_INT, Role::groups, Role::new);
        public Id<Role> getId() { return ID; }
    }
}
