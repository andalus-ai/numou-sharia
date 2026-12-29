package tech.kayys.numou.sharia.domain;
import java.util.Objects;
public record StandardDocument(StandardId id,String title,String issuingBody,String standardFamily){
 public StandardDocument{Objects.requireNonNull(id,"id");title=text(title,"title");issuingBody=text(issuingBody,"issuingBody");standardFamily=text(standardFamily,"standardFamily");}
 private static String text(String v,String n){Objects.requireNonNull(v,n);if(v.isBlank())throw new IllegalArgumentException(n+" must not be blank");return v.trim();}
}
