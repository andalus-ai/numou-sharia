package tech.kayys.numou.sharia.domain;
import java.util.Objects;
import java.util.UUID;
public record SourceVersionId(UUID value) { public SourceVersionId { Objects.requireNonNull(value, "value"); } public static SourceVersionId newId() { return new SourceVersionId(UUID.randomUUID()); } }
