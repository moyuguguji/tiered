package draylar.tiered.network;

import draylar.tiered.Tiered;
import draylar.tiered.api.PotentialAttribute;
import draylar.tiered.data.AttributeDataLoader;
import draylar.tiered.reforge.ReforgeMenu;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.HashMap;
import java.util.Map;

public final class TieredPayloads {
    private TieredPayloads() {
    }

    public record AttributeSyncPayload(Map<ResourceLocation, String> attributesJson) implements CustomPacketPayload {
        public static final Type<AttributeSyncPayload> TYPE = new Type<>(Tiered.id("attribute_sync"));

        public static final StreamCodec<ByteBuf, AttributeSyncPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.stringUtf8(262144)),
                AttributeSyncPayload::attributesJson,
                AttributeSyncPayload::new
        );

        public static AttributeSyncPayload fromLoader(AttributeDataLoader loader) {
            Map<ResourceLocation, String> jsonMap = new HashMap<>();
            loader.getItemAttributes().forEach((id, attr) -> jsonMap.put(id, AttributeDataLoader.GSON.toJson(attr)));
            return new AttributeSyncPayload(jsonMap);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record OpenScreenPayload(int mouseX, int mouseY, boolean reforgingScreen) implements CustomPacketPayload {
        public static final Type<OpenScreenPayload> TYPE = new Type<>(Tiered.id("open_screen"));

        public static final StreamCodec<ByteBuf, OpenScreenPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, OpenScreenPayload::mouseX,
                ByteBufCodecs.VAR_INT, OpenScreenPayload::mouseY,
                ByteBufCodecs.BOOL, OpenScreenPayload::reforgingScreen,
                OpenScreenPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ReforgePayload() implements CustomPacketPayload {
        public static final Type<ReforgePayload> TYPE = new Type<>(Tiered.id("reforge"));
        public static final StreamCodec<ByteBuf, ReforgePayload> STREAM_CODEC = StreamCodec.unit(new ReforgePayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ReforgeReadyPayload(boolean disableButton) implements CustomPacketPayload {
        public static final Type<ReforgeReadyPayload> TYPE = new Type<>(Tiered.id("reforge_ready"));

        public static final StreamCodec<ByteBuf, ReforgeReadyPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, ReforgeReadyPayload::disableButton,
                ReforgeReadyPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SetMousePositionPayload(int mouseX, int mouseY) implements CustomPacketPayload {
        public static final Type<SetMousePositionPayload> TYPE = new Type<>(Tiered.id("set_mouse_position"));

        public static final StreamCodec<ByteBuf, SetMousePositionPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SetMousePositionPayload::mouseX,
                ByteBufCodecs.VAR_INT, SetMousePositionPayload::mouseY,
                SetMousePositionPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToClient(
                AttributeSyncPayload.TYPE,
                AttributeSyncPayload.STREAM_CODEC,
                TieredClientPayloadHandler::handleAttributeSync
        );

        registrar.playToClient(
                ReforgeReadyPayload.TYPE,
                ReforgeReadyPayload.STREAM_CODEC,
                TieredClientPayloadHandler::handleReforgeReady
        );

        registrar.playToClient(
                SetMousePositionPayload.TYPE,
                SetMousePositionPayload.STREAM_CODEC,
                TieredClientPayloadHandler::handleSetMousePosition
        );

        registrar.playToServer(
                OpenScreenPayload.TYPE,
                OpenScreenPayload.STREAM_CODEC,
                TieredPayloads::handleOpenScreen
        );

        registrar.playToServer(
                ReforgePayload.TYPE,
                ReforgePayload.STREAM_CODEC,
                TieredPayloads::handleReforge
        );
    }

    private static void handleOpenScreen(OpenScreenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (payload.reforgingScreen()) {
                if (!(player.containerMenu instanceof AnvilMenu anvilMenu)) {
                    return;
                }
                BlockPos pos = anvilMenu.access.evaluate((level, blockPos) -> blockPos, player.blockPosition());
                player.openMenu(
                        new SimpleMenuProvider(
                                (syncId, inv, p) -> new ReforgeMenu(syncId, inv, ContainerLevelAccess.create(p.level(), pos)),
                                Component.translatable("container.reforge")
                        ),
                        buf -> buf.writeBlockPos(pos)
                );
                PacketDistributor.sendToPlayer(player, new SetMousePositionPayload(payload.mouseX(), payload.mouseY()));
            } else {
                if (!(player.containerMenu instanceof ReforgeMenu reforgeMenu)) {
                    return;
                }
                BlockPos pos = reforgeMenu.getPos() != null ? reforgeMenu.getPos() : player.blockPosition();
                player.openMenu(
                        new SimpleMenuProvider(
                                (syncId, inv, p) -> new AnvilMenu(syncId, inv, ContainerLevelAccess.create(p.level(), pos)),
                                Component.translatable("container.repair")
                        )
                );
                PacketDistributor.sendToPlayer(player, new SetMousePositionPayload(payload.mouseX(), payload.mouseY()));
            }
        });
    }

    private static void handleReforge(ReforgePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof ReforgeMenu reforgeMenu) {
                reforgeMenu.reforge();
            }
        });
    }

    public static void sendReforgeReady(ServerPlayer player, boolean disableButton) {
        PacketDistributor.sendToPlayer(player, new ReforgeReadyPayload(disableButton));
    }

    public static void sendAttributeSync(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, AttributeSyncPayload.fromLoader(Tiered.ATTRIBUTE_DATA_LOADER));
    }
}
