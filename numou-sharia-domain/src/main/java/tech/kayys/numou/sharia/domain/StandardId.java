package tech.kayys.numou.sharia.domain;
import java.util.Objects; import java.util.UUID;
public record StandardId(UUID value){public StandardId{Objects.requireNonNull(value,"value");}public static StandardId newId(){return new StandardId(UUID.randomUUID());}}
