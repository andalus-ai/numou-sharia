package tech.kayys.numou.sharia.domain;
import java.net.URI;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
public record EvidenceReference(EvidenceId id, EvidenceKind kind, String reference, Optional<URI> uri, Optional<String> integrityDigest, Instant recordedAt) {
 public EvidenceReference { Objects.requireNonNull(id,"id");Objects.requireNonNull(kind,"kind");reference=text(reference,"reference");uri=Objects.requireNonNull(uri,"uri");integrityDigest=Objects.requireNonNull(integrityDigest,"integrityDigest").map(v->text(v,"integrityDigest"));Objects.requireNonNull(recordedAt,"recordedAt"); }
 private static String text(String v,String n){Objects.requireNonNull(v,n);if(v.isBlank())throw new IllegalArgumentException(n+" must not be blank");return v.trim();}
}
