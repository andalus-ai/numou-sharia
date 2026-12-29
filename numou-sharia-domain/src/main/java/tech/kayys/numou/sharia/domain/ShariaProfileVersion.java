package tech.kayys.numou.sharia.domain;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
public record ShariaProfileVersion(
        ShariaProfileVersionId id, ShariaProfileId profileId, int versionNumber, ProfileScope scope,
        String jurisdiction, List<ProfilePolicyBinding> policyBindings, List<PolicyVersionId> excludedPolicyVersions,
        ShariaProfileStatus status, Instant effectiveFrom, Optional<Instant> effectiveUntil,
        Optional<Instant> publishedAt, Optional<Instant> withdrawnAt) {
    public ShariaProfileVersion {
        Objects.requireNonNull(id, "id"); Objects.requireNonNull(profileId, "profileId");
        if (versionNumber < 1) throw new IllegalArgumentException("versionNumber must be positive");
        Objects.requireNonNull(scope, "scope");
        jurisdiction = required(jurisdiction, "jurisdiction");
        policyBindings = List.copyOf(Objects.requireNonNull(policyBindings, "policyBindings"));
        excludedPolicyVersions = List.copyOf(Objects.requireNonNull(excludedPolicyVersions, "excludedPolicyVersions"));
        if (policyBindings.stream().map(ProfilePolicyBinding::policyVersionId).distinct().count() != policyBindings.size())
            throw new IllegalArgumentException("Policy bindings must be unique");
        if (excludedPolicyVersions.stream().distinct().count() != excludedPolicyVersions.size())
            throw new IllegalArgumentException("Excluded policy versions must be unique");
        if (policyBindings.stream().map(ProfilePolicyBinding::policyVersionId).anyMatch(excludedPolicyVersions::contains))
            throw new IllegalArgumentException("A policy version cannot be both included and excluded");
        Objects.requireNonNull(status, "status"); Objects.requireNonNull(effectiveFrom, "effectiveFrom");
        effectiveUntil = Objects.requireNonNull(effectiveUntil, "effectiveUntil");
        publishedAt = Objects.requireNonNull(publishedAt, "publishedAt");
        withdrawnAt = Objects.requireNonNull(withdrawnAt, "withdrawnAt");
        if (effectiveUntil.filter(t -> !t.isAfter(effectiveFrom)).isPresent())
            throw new IllegalArgumentException("effectiveUntil must be after effectiveFrom");
        switch (status) {
            case DRAFT -> {
                if (publishedAt.isPresent() || withdrawnAt.isPresent())
                    throw new IllegalArgumentException("Draft profile cannot carry publication metadata");
            }
            case PUBLISHED -> {
                if (publishedAt.isEmpty() || withdrawnAt.isPresent())
                    throw new IllegalArgumentException("Published profile requires publication time and no withdrawal time");
            }
            case WITHDRAWN -> {
                if (publishedAt.isEmpty() || withdrawnAt.isEmpty()
                        || withdrawnAt.orElseThrow().isBefore(publishedAt.orElseThrow()))
                    throw new IllegalArgumentException("Withdrawn profile requires valid publication and withdrawal times");
            }
        }
    }
    public ShariaProfileVersion publish(Instant at) {
        if (status != ShariaProfileStatus.DRAFT) throw new IllegalStateException("Only a draft profile can be published");
        Objects.requireNonNull(at, "at");
        return copy(ShariaProfileStatus.PUBLISHED, Optional.of(at), Optional.empty());
    }
    public ShariaProfileVersion withdraw(Instant at) {
        if (status != ShariaProfileStatus.PUBLISHED) throw new IllegalStateException("Only a published profile can be withdrawn");
        Objects.requireNonNull(at, "at");
        if (at.isBefore(publishedAt.orElseThrow())) throw new IllegalArgumentException("Withdrawal cannot predate publication");
        return copy(ShariaProfileStatus.WITHDRAWN, publishedAt, Optional.of(at));
    }
    public boolean effectiveAt(Instant at) {
        Objects.requireNonNull(at, "at");
        return status != ShariaProfileStatus.DRAFT
                && publishedAt.filter(published -> !at.isBefore(published)).isPresent()
                && !at.isBefore(effectiveFrom)
                && effectiveUntil.map(until -> at.isBefore(until)).orElse(true)
                && withdrawnAt.map(withdrawn -> at.isBefore(withdrawn)).orElse(true);
    }
    private ShariaProfileVersion copy(ShariaProfileStatus next, Optional<Instant> published, Optional<Instant> withdrawn) {
        return new ShariaProfileVersion(id, profileId, versionNumber, scope, jurisdiction, policyBindings,
                excludedPolicyVersions, next, effectiveFrom, effectiveUntil, published, withdrawn);
    }
    private static String required(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value.trim();
    }
}
