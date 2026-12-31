package com.aminio.medicare.domain;

/** A single safety-constraint result. Severity is BLOCK or WARNING. */
public class ConstraintViolation {
    public enum Severity { BLOCK, WARNING }

    public final String code;
    public final String message;
    public final Severity severity;

    public ConstraintViolation(String code, String message, Severity severity) {
        this.code = code;
        this.message = message;
        this.severity = severity;
    }

    public boolean isBlock() { return severity == Severity.BLOCK; }
}
