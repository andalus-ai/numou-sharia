package tech.kayys.numou.sharia.domain;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
public record OpinionRelation(OpinionId sourceOpinionId,OpinionId targetOpinionId,OpinionRelationType relationType,Optional<String> explanation,Instant recordedAt) {
 public OpinionRelation { Objects.requireNonNull(sourceOpinionId,"sourceOpinionId");Objects.requireNonNull(targetOpinionId,"targetOpinionId");Objects.requireNonNull(relationType,"relationType");explanation=Objects.requireNonNull(explanation,"explanation").map(v->text(v,"explanation"));Objects.requireNonNull(recordedAt,"recordedAt");if(sourceOpinionId.equals(targetOpinionId))throw new IllegalArgumentException("An opinion cannot be related to itself");if(relationType==OpinionRelationType.SUPERSEDES&&explanation.isEmpty())throw new IllegalArgumentException("A supersession relation requires an explanation"); }
 private static String text(String v,String n){Objects.requireNonNull(v,n);if(v.isBlank())throw new IllegalArgumentException(n+" must not be blank");return v.trim();}
}
