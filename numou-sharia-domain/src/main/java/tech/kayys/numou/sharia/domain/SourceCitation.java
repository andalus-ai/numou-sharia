package tech.kayys.numou.sharia.domain;
import java.util.Objects;
import java.util.Optional;
public record SourceCitation(KnowledgeSourceId sourceId, SourceVersionId sourceVersionId, String locator, Optional<String> note) {
 public SourceCitation { Objects.requireNonNull(sourceId,"sourceId");Objects.requireNonNull(sourceVersionId,"sourceVersionId");locator=text(locator,"locator");note=Objects.requireNonNull(note,"note").map(v->text(v,"note")); }
 private static String text(String v,String n){Objects.requireNonNull(v,n);if(v.isBlank())throw new IllegalArgumentException(n+" must not be blank");return v.trim();}
}
