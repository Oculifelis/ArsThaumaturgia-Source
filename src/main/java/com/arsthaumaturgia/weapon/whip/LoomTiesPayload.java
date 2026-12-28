package com.arsthaumaturgia.weapon.whip;

import com.arsthaumaturgia.ArsThaumaturgia;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The creatures one player has tied together, in order. None when the threads let go. */
public record LoomTiesPayload(int owner, int[] tied) implements CustomPacketPayload {
    public static final Type<LoomTiesPayload> TYPE = new Type<>(ArsThaumaturgia.id("loom_ties"));
    private static final int MOST = 64;
    private static final StreamCodec<ByteBuf, int[]> IDS = new StreamCodec<>() {
        @Override
        public int[] decode(ByteBuf in) {
            int[] out = new int[ByteBufCodecs.readCount(in, MOST)];
            for (int i = 0; i < out.length; i++) out[i] = ByteBufCodecs.VAR_INT.decode(in);
            return out;
        }

        @Override
        public void encode(ByteBuf out, int[] ids) {
            ByteBufCodecs.writeCount(out, ids.length, MOST);
            for (int id : ids) ByteBufCodecs.VAR_INT.encode(out, id);
        }
    };
    public static final StreamCodec<ByteBuf, LoomTiesPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, LoomTiesPayload::owner, IDS, LoomTiesPayload::tied, LoomTiesPayload::new);

    @Override
    public Type<LoomTiesPayload> type() {
        return TYPE;
    }
}
