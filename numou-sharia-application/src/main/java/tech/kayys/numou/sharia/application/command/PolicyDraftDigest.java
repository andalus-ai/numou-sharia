package tech.kayys.numou.sharia.application.command;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import tech.kayys.numou.sharia.domain.PolicyApproval;
import tech.kayys.numou.sharia.domain.PolicyRule;
import tech.kayys.numou.sharia.domain.PolicyVersion;
import tech.kayys.numou.sharia.domain.SourceCitation;

/**
 * Versioned canonical SHA-256 binding for a complete immutable policy snapshot.
 *
 * <p>V1 uses a binary, length-prefixed UTF-8 encoding with explicit field order and
 * explicit optional/list markers. Collection order is preserved because it is part
 * of the authored policy snapshot. Never change this encoding in place: introduce
 * a new version and retain old-version verification for recorded evidence.</p>
 */
final class PolicyDraftDigest {
    static final String FORMAT = "numou-sharia-policy-draft:v1";

    private PolicyDraftDigest() {}

    static boolean matches(PolicyVersion version, String recordedDigest) {\n        return of(version).equals(recordedDigest) || legacyOf(version).equals(recordedDigest);\n    }\n\n    /** Compatibility verifier for approvals/reviews recorded before canonical v1. */\n    static String legacyOf(PolicyVersion version) {\n        try {\n            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")\n                    .digest(version.toString().getBytes(StandardCharsets.UTF_8)));\n        } catch (NoSuchAlgorithmException impossible) {\n            throw new IllegalStateException("SHA-256 is unavailable", impossible);\n        }\n    }\n\n    static String of(PolicyVersion version) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(bytes)) {
                string(out, FORMAT);
                string(out, version.id().value().toString());
                string(out, version.policyId().value().toString());
                out.writeInt(version.versionNumber());
                string(out, version.title());
                string(out, version.domainScope());
                string(out, version.policyStatement());

                out.writeInt(version.rules().size());
                for (PolicyRule rule : version.rules()) {
                    string(out, rule.ruleReference());
                    string(out, rule.kind().name());
                    string(out, rule.statement());
                    strings(out, rule.conditions());
                }

                out.writeInt(version.standardReferences().size());
                version.standardReferences().forEach(id -> uncheckedString(out, id.value().toString()));
                out.writeInt(version.standardClauseReferences().size());
                version.standardClauseReferences().forEach(id -> uncheckedString(out, id.value().toString()));
                out.writeInt(version.opinionReferences().size());
                version.opinionReferences().forEach(id -> uncheckedString(out, id.value().toString()));

                out.writeInt(version.sourceCitations().size());
                for (SourceCitation citation : version.sourceCitations()) {
                    string(out, citation.sourceId().value().toString());
                    string(out, citation.sourceVersionId().value().toString());
                    string(out, citation.locator());
                    optionalString(out, citation.note());
                }

                string(out, version.status().name());
                out.writeBoolean(version.approval().isPresent());
                if (version.approval().isPresent()) {
                    PolicyApproval approval = version.approval().orElseThrow();
                    string(out, approval.authorityReference());
                    string(out, approval.decisionReference());
                    instant(out, approval.approvedAt());
                }
                instant(out, version.effectiveFrom());
                optionalInstant(out, version.effectiveUntil());
                optionalInstant(out, version.publishedAt());
                optionalString(out, version.supersedesVersionId().map(id -> id.value().toString()));
                optionalString(out, version.supersededByVersionId().map(id -> id.value().toString()));
                optionalInstant(out, version.supersededAt());
                optionalInstant(out, version.withdrawnAt());
            }
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray()));
        } catch (IOException impossible) {
            throw new IllegalStateException("Unable to encode policy digest", impossible);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static void strings(DataOutputStream out, List<String> values) throws IOException {
        out.writeInt(values.size());
        for (String value : values) string(out, value);
    }

    private static void optionalString(DataOutputStream out, Optional<String> value) throws IOException {
        out.writeBoolean(value.isPresent());
        if (value.isPresent()) string(out, value.orElseThrow());
    }

    private static void optionalInstant(DataOutputStream out, Optional<Instant> value) throws IOException {
        out.writeBoolean(value.isPresent());
        if (value.isPresent()) instant(out, value.orElseThrow());
    }

    private static void instant(DataOutputStream out, Instant value) throws IOException {
        out.writeLong(value.getEpochSecond());
        out.writeInt(value.getNano());
    }

    private static void string(DataOutputStream out, String value) throws IOException {
        byte[] encoded = value.getBytes(StandardCharsets.UTF_8);
        out.writeInt(encoded.length);
        out.write(encoded);
    }

    private static void uncheckedString(DataOutputStream out, String value) {
        try {
            string(out, value);
        } catch (IOException impossible) {
            throw new IllegalStateException("Unable to encode policy digest", impossible);
        }
    }
}
