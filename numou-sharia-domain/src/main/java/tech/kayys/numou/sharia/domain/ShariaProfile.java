package tech.kayys.numou.sharia.domain;
import java.util.Objects;
public record ShariaProfile(ShariaProfileId id, ProfileScope scope, String name, String description) {
    public ShariaProfile {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(scope, "scope");
        name = required(name, "name");
        description = description == null ? "" : description.trim();
    }
    private static String required(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value.trim();
    }
}
