package tech.kayys.numou.sharia.domain;
import java.net.URI;
import java.util.Objects;
import java.util.Optional;
public record KnowledgeSource(KnowledgeSourceId id, SourceKind kind, String title, String issuer, Optional<URI> canonicalUri, String provenanceNote) {
 public KnowledgeSource { Objects.requireNonNull(id,"id"); Objects.requireNonNull(kind,"kind"); title=text(title,"title"); issuer=text(issuer,"issuer"); canonicalUri=Objects.requireNonNull(canonicalUri,"canonicalUri"); provenanceNote=text(provenanceNote,"provenanceNote"); }
 private static String text(String v,String n){Objects.requireNonNull(v,n);if(v.isBlank())throw new IllegalArgumentException(n+" must not be blank");return v.trim();}
}
