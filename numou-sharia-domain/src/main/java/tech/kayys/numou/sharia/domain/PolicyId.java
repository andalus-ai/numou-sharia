package tech.kayys.numou.sharia.domain;
import java.util.Objects; import java.util.UUID;
public record PolicyId(UUID value){public PolicyId{Objects.requireNonNull(value,"value");}public static PolicyId newId(){return new PolicyId(UUID.randomUUID());}}
