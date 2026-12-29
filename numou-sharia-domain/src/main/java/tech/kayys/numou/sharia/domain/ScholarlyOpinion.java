package tech.kayys.numou.sharia.domain;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
public record ScholarlyOpinion(OpinionId id,String title,String positionSummary,ScholarAttribution attribution,List<SourceCitation> citations,List<EvidenceReference> evidence,OpinionStatus status,Instant recordedAt,Instant publishedAt) {
 public ScholarlyOpinion { Objects.requireNonNull(id,"id");title=text(title,"title");positionSummary=text(positionSummary,"positionSummary");Objects.requireNonNull(attribution,"attribution");citations=List.copyOf(Objects.requireNonNull(citations,"citations"));evidence=List.copyOf(Objects.requireNonNull(evidence,"evidence"));Objects.requireNonNull(status,"status");Objects.requireNonNull(recordedAt,"recordedAt");if(status==OpinionStatus.DRAFT&&publishedAt!=null)throw new IllegalArgumentException("A draft opinion cannot have publishedAt");if(status!=OpinionStatus.DRAFT&&publishedAt==null)throw new IllegalArgumentException("A non-draft opinion must have publishedAt");if(publishedAt!=null&&publishedAt.isBefore(recordedAt))throw new IllegalArgumentException("publishedAt cannot be before recordedAt");if(status!=OpinionStatus.DRAFT&&citations.isEmpty()&&evidence.isEmpty())throw new IllegalArgumentException("A published opinion must reference evidence or a citation"); }
 public boolean isPublished(){return status==OpinionStatus.PUBLISHED||status==OpinionStatus.SUPERSEDED;}
 private static String text(String v,String n){Objects.requireNonNull(v,n);if(v.isBlank())throw new IllegalArgumentException(n+" must not be blank");return v.trim();}
}
