package tech.kayys.numou.sharia.domain;
import java.util.Objects; import java.util.UUID;
public record StandardVersionId(UUID value){public StandardVersionId{Objects.requireNonNull(value,"value");}public static StandardVersionId newId(){return new StandardVersionId(UUID.randomUUID());}}
