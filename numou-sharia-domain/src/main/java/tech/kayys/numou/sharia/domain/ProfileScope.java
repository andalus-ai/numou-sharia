package tech.kayys.numou.sharia.domain;
import java.util.Objects;
public record ProfileScope(Kind kind, String ownerReference) {
    public enum Kind { TENANT, ORGANIZATION }
    public ProfileScope {
        Objects.requireNonNull(kind, "kind");
        ownerReference = required(ownerReference, "ownerReference");
    }
    private static String required(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value.trim();
    }
}
