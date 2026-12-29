package tech.kayys.numou.sharia.domain;
import java.util.List; import java.util.Objects;
public record StandardClause(StandardClauseId id,StandardVersionId standardVersionId,String clauseReference,String title,String requirementText,List<SourceCitation> citations){
 public StandardClause{Objects.requireNonNull(id,"id");Objects.requireNonNull(standardVersionId,"standardVersionId");clauseReference=text(clauseReference,"clauseReference");title=text(title,"title");requirementText=text(requirementText,"requirementText");citations=List.copyOf(Objects.requireNonNull(citations,"citations"));}
 private static String text(String v,String n){Objects.requireNonNull(v,n);if(v.isBlank())throw new IllegalArgumentException(n+" must not be blank");return v.trim();}
}
