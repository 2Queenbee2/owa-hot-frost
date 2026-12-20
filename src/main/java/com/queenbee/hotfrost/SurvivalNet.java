package com.queenbee.hotfrost;


import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Server -> client: your temperature and thirst. Client -> server: "I'm sipping from the water I'm looking at". */
public final class SurvivalNet {

    /** flags: 1 = temperature on, 2 = thirst on (for this player), 4 = thirst sickness. */
    public record Sync(float temp, float air, int thirst, int flags) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HotFrost.MODID, "survival"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Sync::temp, ByteBufCodecs.FLOAT, Sync::air, ByteBufCodecs.VAR_INT, Sync::thirst, ByteBufCodecs.VAR_INT, Sync::flags, Sync::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Sip() implements CustomPacketPayload {
        public static final Type<Sip> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HotFrost.MODID, "sip"));
        public static final StreamCodec<ByteBuf, Sip> CODEC = StreamCodec.unit(new Sip());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar r) {
        r.playToClient(Sync.TYPE, Sync.CODEC, (p, ctx) -> SurvivalClientState.set(p));
        r.playToServer(Sip.TYPE, Sip.CODEC, (p, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer sp) SurvivalTick.sip(sp); }));
    }

    private SurvivalNet() {}
}
