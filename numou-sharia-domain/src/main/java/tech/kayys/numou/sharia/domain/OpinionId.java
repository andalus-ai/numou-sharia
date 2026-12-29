package tech.kayys.numou.sharia.domain;
import java.util.Objects;
import java.util.UUID;
public record OpinionId(UUID value) { public OpinionId { Objects.requireNonNull(value, "value"); } public static OpinionId newId() { return new OpinionId(UUID.randomUUID()); } }
