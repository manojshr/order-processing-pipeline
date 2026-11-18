package com.codlibs.oms.dto;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public record ValidationResults(Set<ValidationResult> successfulValidations, Set<ValidationResult> failedValidations) {
    public ValidationResults() {
        this(new HashSet<>(), new HashSet<>());
    }

    public void add(ValidationResult validationResult) {
        if (validationResult.isValid()) {
            this.successfulValidations.add(validationResult);
        } else {
            this.failedValidations.add(validationResult);
        }
    }

    public Integer failureCount() {
        return failedValidations.size();
    }

    public Integer successCount() {
        return successfulValidations.size();
    }

    public String mapSuccessful(Function<ValidationResult, String> mapper) {
        return successfulValidations.stream()
                .map(mapper)
                .collect(Collectors.joining("\n"));
    }

    public String mapFailed(Function<ValidationResult, String> mapper) {
        return successfulValidations.stream()
                .map(mapper)
                .collect(Collectors.joining("\n"));
    }

    public record ValidationResult(String orderId, boolean isValid, String errors) {

        public ValidationResult(String orderId, boolean isValid) {
            this(orderId, isValid, null);
        }

        public static ValidationResult failed(String orderId, String reason) {
            return new ValidationResult(orderId, false, reason);
        }

        public static ValidationResult success(String orderId) {
            return new ValidationResult(orderId, true);
        }
    }
}
