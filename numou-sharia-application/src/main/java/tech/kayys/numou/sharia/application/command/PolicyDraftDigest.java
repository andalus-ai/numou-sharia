package tech.kayys.numou.sharia.application.command;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import tech.kayys.numou.sharia.domain.PolicyVersion;

/** Stable SHA-256 binding for the complete immutable draft snapshot. */
final class PolicyDraftDigest {
    private PolicyDraftDigest() {}
    static String of(PolicyVersion version) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(version.toString().getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
