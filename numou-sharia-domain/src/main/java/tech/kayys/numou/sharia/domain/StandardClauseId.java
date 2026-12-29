package tech.kayys.numou.sharia.domain;
import java.util.Objects; import java.util.UUID;
public record StandardClauseId(UUID value){public StandardClauseId{Objects.requireNonNull(value,"value");}public static StandardClauseId newId(){return new StandardClauseId(UUID.randomUUID());}}
