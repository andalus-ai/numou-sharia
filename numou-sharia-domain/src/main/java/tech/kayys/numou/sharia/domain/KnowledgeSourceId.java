package tech.kayys.numou.sharia.domain;
import java.util.Objects;
import java.util.UUID;
public record KnowledgeSourceId(UUID value) { public KnowledgeSourceId { Objects.requireNonNull(value, "value"); } public static KnowledgeSourceId newId() { return new KnowledgeSourceId(UUID.randomUUID()); } }
