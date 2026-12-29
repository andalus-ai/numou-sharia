package tech.kayys.numou.sharia.domain;
import java.util.Objects;
import java.util.UUID;
public record ShariaProfileVersionId(UUID value) {
    public ShariaProfileVersionId { Objects.requireNonNull(value, "value"); }
    public static ShariaProfileVersionId newId() { return new ShariaProfileVersionId(UUID.randomUUID()); }
}
