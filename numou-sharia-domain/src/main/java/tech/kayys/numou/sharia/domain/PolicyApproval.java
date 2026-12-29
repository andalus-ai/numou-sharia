package tech.kayys.numou.sharia.domain;
import java.time.Instant; import java.util.Objects;
public record PolicyApproval(String authorityReference,String decisionReference,Instant approvedAt){
 public PolicyApproval{authorityReference=text(authorityReference,"authorityReference");decisionReference=text(decisionReference,"decisionReference");Objects.requireNonNull(approvedAt,"approvedAt");}
 private static String text(String v,String n){Objects.requireNonNull(v,n);if(v.isBlank())throw new IllegalArgumentException(n+" must not be blank");return v.trim();}
}
