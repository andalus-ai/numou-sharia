package tech.kayys.numou.sharia.domain;
import java.util.List; import java.util.Objects;
public record PolicyRule(String ruleReference,PolicyRuleKind kind,String statement,List<String> conditions){
 public PolicyRule{ruleReference=text(ruleReference,"ruleReference");Objects.requireNonNull(kind,"kind");statement=text(statement,"statement");conditions=List.copyOf(Objects.requireNonNull(conditions,"conditions")).stream().map(v->text(v,"condition")).toList();if(kind==PolicyRuleKind.CONDITIONAL&&conditions.isEmpty())throw new IllegalArgumentException("A conditional rule must declare its conditions");}
 private static String text(String v,String n){Objects.requireNonNull(v,n);if(v.isBlank())throw new IllegalArgumentException(n+" must not be blank");return v.trim();}
}
