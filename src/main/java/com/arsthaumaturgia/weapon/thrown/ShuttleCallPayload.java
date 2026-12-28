package com.arsthaumaturgia.weapon.thrown;

import com.arsthaumaturgia.ArsThaumaturgia;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player used an empty hand to call their Weaver's Shuttle back. */
public record ShuttleCallPayload() implements CustomPacketPayload {
    public static final Type<ShuttleCallPayload> TYPE = new Type<>(ArsThaumaturgia.id("shuttle_call"));
    public static final StreamCodec<ByteBuf, ShuttleCallPayload> CODEC = StreamCodec.unit(new ShuttleCallPayload());

    @Override
    public Type<ShuttleCallPayload> type() {
        return TYPE;
    }
}
