package tech.kayys.numou.sharia.domain;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
public record SourceVersion(SourceVersionId id, KnowledgeSourceId sourceId, String editionLabel, String languageTag, EditionKind editionKind, Optional<String> originalLanguageTag, Optional<String> contentDigest, Instant publishedAt) {
 public SourceVersion { Objects.requireNonNull(id,"id");Objects.requireNonNull(sourceId,"sourceId");editionLabel=text(editionLabel,"editionLabel");languageTag=language(languageTag,"languageTag");Objects.requireNonNull(editionKind,"editionKind");originalLanguageTag=Objects.requireNonNull(originalLanguageTag,"originalLanguageTag").map(v->language(v,"originalLanguageTag"));contentDigest=Objects.requireNonNull(contentDigest,"contentDigest").map(v->text(v,"contentDigest"));Objects.requireNonNull(publishedAt,"publishedAt");if(editionKind==EditionKind.TRANSLATION&&originalLanguageTag.isEmpty())throw new IllegalArgumentException("A translation must identify its original language");if(editionKind==EditionKind.ORIGINAL&&originalLanguageTag.isPresent())throw new IllegalArgumentException("An original edition cannot declare a separate original language"); }
 private static String language(String v,String n){String t=text(v,n);Locale l=Locale.forLanguageTag(t);if(l.getLanguage().isBlank()||l.toLanguageTag().equals("und"))throw new IllegalArgumentException(n+" must be a valid BCP 47 language tag");return l.toLanguageTag();}
 private static String text(String v,String n){Objects.requireNonNull(v,n);if(v.isBlank())throw new IllegalArgumentException(n+" must not be blank");return v.trim();}
}
