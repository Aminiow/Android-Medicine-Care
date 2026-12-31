package com.aminio.medicare.domain;

/** Base for business-rule failures surfaced to the UI as messages. */
public class AppException extends RuntimeException {
    public final String code;
    public AppException(String code, String message) {
        super(message);
        this.code = code;
    }
    public static class Validation extends AppException {
        public Validation(String message) { super("VALIDATION", message); }
    }
    public static class NotFound extends AppException {
        public NotFound(String message) { super("NOT_FOUND", message); }
    }
    public static class Conflict extends AppException {
        public final java.util.List<ConstraintViolation> violations;
        public Conflict(String message) { this(message, java.util.Collections.emptyList()); }
        public Conflict(String message, java.util.List<ConstraintViolation> violations) {
            super("CONFLICT", message);
            this.violations = violations;
        }
    }
    public static class UnitMismatch extends AppException {
        public UnitMismatch(String message) { super("UNIT_MISMATCH", message); }
    }
    public static class InsufficientStock extends AppException {
        public InsufficientStock(String message) { super("INSUFFICIENT_STOCK", message); }
    }
}
