package dev.onebody;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.world.GameMode;

import java.util.UUID;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public class OneBody implements ModInitializer {
    private static UUID[] team;                 // team[0] - хозяин тела
    private static final GameMode[] oldModes = new GameMode[3];
    private static final int[] masks = new int[3];
    private static final int[] owner = new int[Control.values().length];  // номер игрока в team

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(Payloads.Keys.ID, Payloads.Keys.CODEC);
        PayloadTypeRegistry.playS2C().register(Payloads.Input.ID, Payloads.Input.CODEC);
        PayloadTypeRegistry.playS2C().register(Payloads.Role.ID, Payloads.Role.CODEC);

        PayloadTypeRegistry.playS2C().register(Payloads.Skin.ID, Payloads.Skin.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sender.sendPacket(skin()));

        PayloadTypeRegistry.playC2S().register(Payloads.Look.ID, Payloads.Look.CODEC);
        PayloadTypeRegistry.playS2C().register(Payloads.Look.ID, Payloads.Look.CODEC);
        PayloadTypeRegistry.playC2S().register(Payloads.Cursor.ID, Payloads.Cursor.CODEC);
        PayloadTypeRegistry.playS2C().register(Payloads.Cursor.ID, Payloads.Cursor.CODEC);
        PayloadTypeRegistry.playC2S().register(View.ID, View.CODEC);
        PayloadTypeRegistry.playS2C().register(View.ID, View.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(Payloads.Look.ID, (payload, context) ->
                toBody(context.player(), Control.LOOK, payload));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Cursor.ID, (payload, context) ->
                toBody(context.player(), Control.CLICK, payload));
        ServerPlayNetworking.registerGlobalReceiver(View.ID, (payload, context) -> {
            if (indexOf(context.player().getUuid()) != 0) return;
            for (int i = 1; i < team.length; i++) {
                ServerPlayerEntity p = context.player().server.getPlayerManager().getPlayer(team[i]);
                if (p != null) ServerPlayNetworking.send(p, payload);
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
            var give = literal("give");
            for (Control c : Control.values()) {
                give.then(literal(c.id).then(argument("player", EntityArgumentType.player()).executes(ctx -> {
                    ServerPlayerEntity p = EntityArgumentType.getPlayer(ctx, "player");
                    int i = indexOf(p.getUuid());
                    if (i < 0) {
                        ctx.getSource().sendError(Text.literal("Этот игрок не в теле, сначала /body start"));
                        return 0;
                    }
                    owner[c.ordinal()] = i;
                    sync(ctx.getSource().getServer());
                    return 1;
                })));
            }
            dispatcher.register(literal("body")
                .then(literal("start")
                    .then(argument("body", EntityArgumentType.player())
                    .then(argument("second", EntityArgumentType.player())
                    .executes(ctx -> start(ctx.getSource().getServer(),
                            EntityArgumentType.getPlayer(ctx, "body"),
                            EntityArgumentType.getPlayer(ctx, "second")))
                    .then(argument("third", EntityArgumentType.player())
                    .executes(ctx -> start(ctx.getSource().getServer(),
                            EntityArgumentType.getPlayer(ctx, "body"),
                            EntityArgumentType.getPlayer(ctx, "second"),
                            EntityArgumentType.getPlayer(ctx, "third")))))))
                .then(give)
                .then(literal("stop").executes(ctx -> {
                    stop(ctx.getSource().getServer());
                    return 1;
                })));
        });

        ServerPlayNetworking.registerGlobalReceiver(Payloads.Keys.ID, (payload, context) -> {
            int i = indexOf(context.player().getUuid());
            if (i <= 0) return;
            masks[i] = payload.mask();
            int mask = 0;
            for (Control c : Control.values()) mask |= masks[owner[c.ordinal()]] & c.mask;
            ServerPlayerEntity body = context.player().server.getPlayerManager().getPlayer(team[0]);
            if (body != null) ServerPlayNetworking.send(body, new Payloads.Input(mask, 0, 0, 0));
        });

        // Шифт или клик не должны выкидывать наблюдателя из головы
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (team == null) return;
            ServerPlayerEntity body = server.getPlayerManager().getPlayer(team[0]);
            if (body == null || !body.isAlive()) return;
            for (int i = 1; i < team.length; i++) {
                ServerPlayerEntity viewer = server.getPlayerManager().getPlayer(team[i]);
                if (viewer != null && viewer.getCameraEntity() != body) viewer.setCameraEntity(body);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (team == null) return;
            for (UUID id : team) {
                if (id.equals(handler.player.getUuid())) { stop(server); return; }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(OneBody::stop);
    }

    private static void toBody(ServerPlayerEntity from, Control control, net.minecraft.network.packet.CustomPayload payload) {
        int i = indexOf(from.getUuid());
        if (i <= 0 || owner[control.ordinal()] != i) return;
        ServerPlayerEntity body = from.server.getPlayerManager().getPlayer(team[0]);
        if (body != null) ServerPlayNetworking.send(body, payload);
    }

    private static int indexOf(UUID id) {
        if (team != null) for (int i = 0; i < team.length; i++) if (team[i].equals(id)) return i;
        return -1;
    }

    private static int start(MinecraftServer server, ServerPlayerEntity... players) {
        if (java.util.Arrays.stream(players).distinct().count() != players.length) return 0;
        stop(server);
        team = new UUID[players.length];
        for (int i = 0; i < players.length; i++) {
            team[i] = players[i].getUuid();
            oldModes[i] = players[i].interactionManager.getGameMode();
            if (i > 0) {
                players[i].changeGameMode(GameMode.SPECTATOR);
                players[i].setCameraEntity(players[0]);
            }
        }
        // По умолчанию: первый - мышь, второй - ходьба и прыжок, третий - все остальные кнопки
        int third = players.length - 1;
        owner[Control.LOOK.ordinal()] = 0;
        owner[Control.CLICK.ordinal()] = 0;
        owner[Control.WALK.ordinal()] = 1;
        owner[Control.JUMP.ordinal()] = 1;
        owner[Control.KEYS.ordinal()] = third;
        sync(server);
        return 1;
    }

    /** Чей скин где: голова - у кого обзор, тело и руки - у кого E/Q/F, ноги - у кого ходьба */
    private static Payloads.Skin skin() {
        if (team == null) {
            UUID none = new UUID(0, 0);
            return new Payloads.Skin(false, none, none, none, none);
        }
        return new Payloads.Skin(true, team[0], team[owner[Control.LOOK.ordinal()]],
                team[owner[Control.KEYS.ordinal()]], team[owner[Control.WALK.ordinal()]]);
    }

    private static void sendSkin(MinecraftServer server) {
        Payloads.Skin skin = skin();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) ServerPlayNetworking.send(p, skin);
    }

    private static void sync(MinecraftServer server) {
        sendSkin(server);
        java.util.Arrays.fill(masks, 0);
        for (int i = 0; i < team.length; i++) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(team[i]);
            if (p == null) continue;
            int groups = 0;
            for (Control c : Control.values()) if (owner[c.ordinal()] == i) groups |= c.bit();
            ServerPlayNetworking.send(p, new Payloads.Role(i == 0 ? 1 : 2, groups));
        }
    }

    private static void stop(MinecraftServer server) {
        if (team == null) return;
        for (int i = 0; i < team.length; i++) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(team[i]);
            if (p == null) continue;
            if (i > 0) {
                p.setCameraEntity(p);
                p.changeGameMode(oldModes[i]);
            }
            ServerPlayNetworking.send(p, new Payloads.Role(0, 0));
        }
        team = null;
        java.util.Arrays.fill(masks, 0);
        sendSkin(server);
    }
}
