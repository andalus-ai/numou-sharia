package tech.kayys.numou.sharia.domain;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
class KnowledgeDomainTest {
 @Test void translationMustLinkOriginalSourceEdition(){assertThrows(IllegalArgumentException.class,()->new SourceVersion(SourceVersionId.newId(),KnowledgeSourceId.newId(),"English translation","en",EditionKind.TRANSLATION,Optional.of("ar"),Optional.empty(),Optional.empty(),Instant.now()));}
 @Test void translationCanReferenceAnExactOriginalEdition(){SourceVersionId original=SourceVersionId.newId();SourceVersion translated=new SourceVersion(SourceVersionId.newId(),KnowledgeSourceId.newId(),"English translation","en",EditionKind.TRANSLATION,Optional.of("ar"),Optional.of(original),Optional.empty(),Instant.now());assertEquals(original,translated.translatedFromVersionId().orElseThrow());}
 @Test void languageTagsAreCanonicalized(){SourceVersion v=new SourceVersion(SourceVersionId.newId(),KnowledgeSourceId.newId(),"Original Arabic","AR",EditionKind.ORIGINAL,Optional.empty(),Optional.empty(),Optional.empty(),Instant.now());assertEquals("ar",v.languageTag());}
 @Test void publishedOpinionRequiresEvidence(){assertThrows(IllegalArgumentException.class,()->new ScholarlyOpinion(OpinionId.newId(),"Opinion","Position","Context of the opinion",List.of(),new ScholarAttribution("Scholar",Optional.empty(),Optional.empty(),Optional.empty(),Optional.empty()),List.of(),List.of(),OpinionStatus.PUBLISHED,Instant.parse("2026-01-01T00:00:00Z"),Instant.parse("2026-01-01T00:00:01Z")));}
}
