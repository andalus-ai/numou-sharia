package tech.kayys.numou.sharia.domain;
import java.util.Objects;
import java.util.Optional;
public record ScholarAttribution(String attributedName, Optional<String> institution, Optional<String> credentials, Optional<String> methodologyReference, Optional<String> jurisdiction) {
 public ScholarAttribution { attributedName=text(attributedName,"attributedName");institution=clean(institution,"institution");credentials=clean(credentials,"credentials");methodologyReference=clean(methodologyReference,"methodologyReference");jurisdiction=clean(jurisdiction,"jurisdiction"); }
 private static Optional<String> clean(Optional<String> v,String n){return Objects.requireNonNull(v,n).map(x->text(x,n));}
 private static String text(String v,String n){Objects.requireNonNull(v,n);if(v.isBlank())throw new IllegalArgumentException(n+" must not be blank");return v.trim();}
}
