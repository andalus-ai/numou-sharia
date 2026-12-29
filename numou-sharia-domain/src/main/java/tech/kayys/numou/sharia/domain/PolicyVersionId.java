package tech.kayys.numou.sharia.domain;
import java.util.Objects; import java.util.UUID;
public record PolicyVersionId(UUID value){public PolicyVersionId{Objects.requireNonNull(value,"value");}public static PolicyVersionId newId(){return new PolicyVersionId(UUID.randomUUID());}}
