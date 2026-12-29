# M1 Domain Foundation: Knowledge and Scholarly Opinion

## Scope
This first implementation slice establishes framework-neutral domain records for source metadata, immutable source editions, precise citations, evidence references, and attributed scholarly opinions with explicit relationships.

It does not implement policy authoring/publication, profiles, applicability, assessment automation, board workflow or compliance execution. Those are subsequent M1 slices.

## Conceptual boundaries
| Concept | Meaning | Mutability |
| --- | --- | --- |
| Knowledge source | Stable identity and provenance of a publication, institution, regulation or research work | Identity is stable; metadata corrections require audited commands |
| Source version | A specific edition, revision or language representation | Immutable |
| Citation | A locator into one exact source version | Immutable reference |
| Evidence reference | Stable reference to supporting material and integrity metadata | Immutable reference |
| Scholarly opinion | Attributed interpretation with methodology, explicit context, conditions, reasoning summary and citations | Draft may evolve; published opinion is immutable |
| Opinion relation | Explicitly records support, qualification, disagreement or supersession | Append-only relationship |

## Initial model rules
1. A citation identifies both a source and an exact source version.
2. A source version records language and edition kind; a translation links to the exact original source edition and is not silently treated as the original.
3. An opinion requires attribution and at least one evidence/citation reference before publication.
4. A scholarly opinion is not itself a universal policy or executable business rule.
5. Differences between opinions are represented as relationships, not overwritten values.
6. This domain slice does not determine authenticity, rank scholars, select a madhhab or decide which opinion applies to a tenant.
7. Source content storage and document lifecycle remain external; this module stores stable references and provenance metadata.

## Next slices
- M1.2: standards and clauses, versioned policy and publication invariants.
- M1.3: tenant/organization Sharia profiles and applicability decisions.
- M1.4: application ports, persistence and audit integration after domain contracts are reviewed.
