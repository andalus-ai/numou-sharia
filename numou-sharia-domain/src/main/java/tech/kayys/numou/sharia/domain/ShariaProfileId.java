package tech.kayys.numou.sharia.domain;
import java.util.Objects;
import java.util.UUID;
public record ShariaProfileId(UUID value) {
    public ShariaProfileId { Objects.requireNonNull(value, "value"); }
    public static ShariaProfileId newId() { return new ShariaProfileId(UUID.randomUUID()); }
}
