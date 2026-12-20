package draylar.tiered.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public record TierData(ResourceLocation tier, int hash, int durableDelta) {
    public static final Codec<TierData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("tier").forGetter(TierData::tier),
            Codec.INT.optionalFieldOf("hash", 0).forGetter(TierData::hash),
            Codec.INT.optionalFieldOf("durable_delta", 0).forGetter(TierData::durableDelta)
    ).apply(instance, TierData::new));

    public static final StreamCodec<ByteBuf, TierData> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, TierData::tier,
            ByteBufCodecs.VAR_INT, TierData::hash,
            ByteBufCodecs.VAR_INT, TierData::durableDelta,
            TierData::new
    );

    public TierData withHash(int newHash) {
        return new TierData(this.tier, newHash, this.durableDelta);
    }

    public TierData withDurableDelta(int newDurableDelta) {
        return new TierData(this.tier, this.hash, newDurableDelta);
    }
}
