package com.fluxgrid.fluxgrid.benchmark;

import static com.fluxgrid.fluxgrid.failure.FailureCategory.CODE_BUG;
import static com.fluxgrid.fluxgrid.failure.FailureCategory.DEPENDENCY;
import static com.fluxgrid.fluxgrid.failure.FailureCategory.PERMANENT;
import static com.fluxgrid.fluxgrid.failure.FailureCategory.RESOURCE;
import static com.fluxgrid.fluxgrid.failure.FailureCategory.TRANSIENT;

import com.fluxgrid.fluxgrid.failure.FailureCategory;
import java.util.List;

public final class BenchmarkDataset {

    private static final String FRAME = "\tat com.acme.jobs.Worker.run(Worker.java:42)"; //sample stack-trace line

    private BenchmarkDataset() {
    }

    private static BenchmarkCase clear(String id, String message, FailureCategory expected) {
        return new BenchmarkCase(id, message, FRAME, expected, false);
    }

    private static BenchmarkCase ambiguous(String id, String message, FailureCategory expected) {
        return new BenchmarkCase(id, message, FRAME, expected, true);
    }

    public static List<BenchmarkCase> cases() {
        return List.of(
                // TRANSIENT
                clear("T01", "java.net.SocketTimeoutException: Read timed out", TRANSIENT),
                clear("T02", "HTTP 503 Service Unavailable from https://api.partner.example/v1/orders", TRANSIENT),
                clear("T03", "HTTP 429 Too Many Requests: rate limit exceeded, retry after 30s", TRANSIENT),
                clear("T04", "java.net.http.HttpTimeoutException: request timed out", TRANSIENT),
                clear("T05", "Gateway Timeout (504) while calling the pricing service", TRANSIENT),
                clear("T06", "io.grpc.StatusRuntimeException: DEADLINE_EXCEEDED: deadline exceeded after 9.99s", TRANSIENT),
                ambiguous("T07", "The remote server returned an error: (500) Internal Server Error.", TRANSIENT),
                clear("T08", "HTTP 502 Bad Gateway", TRANSIENT),
                clear("T09", "Temporary failure in name resolution", TRANSIENT),
                clear("T10", "Lock wait timeout exceeded; try restarting transaction", TRANSIENT),

                // DEPENDENCY
                clear("D01", "java.net.ConnectException: Connection refused", DEPENDENCY),
                clear("D02", "java.net.SocketException: Connection reset", DEPENDENCY),
                clear("D03", "java.io.IOException: Broken pipe", DEPENDENCY),
                clear("D04", "java.net.UnknownHostException: payments.internal.example", DEPENDENCY),
                clear("D05", "org.postgresql.util.PSQLException: Connection to localhost:5432 refused. Check that the hostname and port are correct", DEPENDENCY),
                clear("D06", "com.mysql.cj.jdbc.exceptions.CommunicationsException: Communications link failure", DEPENDENCY),
                ambiguous("D07", "org.apache.kafka.common.errors.TimeoutException: Failed to update metadata after 60000 ms", DEPENDENCY),
                clear("D08", "Could not connect to Redis at redis-cache:6379: Name or service not known", DEPENDENCY),

                // RESOURCE
                clear("R01", "java.lang.OutOfMemoryError: Java heap space", RESOURCE),
                clear("R02", "java.lang.OutOfMemoryError: GC overhead limit exceeded", RESOURCE),
                clear("R03", "java.io.IOException: No space left on device", RESOURCE),
                clear("R04", "java.lang.OutOfMemoryError: unable to create native thread: possibly out of memory or too many processes", RESOURCE),
                clear("R05", "Container killed by the platform: OOMKilled (exit code 137)", RESOURCE),
                clear("R06", "java.lang.OutOfMemoryError: Metaspace", RESOURCE),
                clear("R07", "Failed to allocate 536870912 bytes for the buffer", RESOURCE),
                clear("R08", "Disk quota exceeded while writing /var/data/output.csv", RESOURCE),

                // PERMANENT
                clear("P01", "HTTP 401 Unauthorized: invalid api key", PERMANENT),
                clear("P02", "HTTP 403 Forbidden: insufficient permissions for bucket reports-prod", PERMANENT),
                clear("P03", "java.lang.NumberFormatException: For input string: \"12,5\"", PERMANENT),
                clear("P04", "javax.validation.ConstraintViolationException: Validation failed: email must not be blank", PERMANENT),
                clear("P05", "com.fasterxml.jackson.core.JsonParseException: Unexpected character ('}' (code 125))", PERMANENT),
                clear("P06", "java.lang.IllegalArgumentException: amount must be positive", PERMANENT),
                clear("P07", "org.postgresql.util.PSQLException: ERROR: password authentication failed for user \"app_user\"", PERMANENT),
                clear("P08", "Invalid date format: expected yyyy-MM-dd but got 2026-13-45", PERMANENT),
                clear("P09", "HTTP 400 Bad Request: field 'currency' is required", PERMANENT),
                ambiguous("P10", "java.nio.file.NoSuchFileException: /data/input/missing.csv", PERMANENT),

                // CODE_BUG
                clear("C01", "java.lang.NullPointerException: Cannot invoke \"String.length()\" because \"name\" is null", CODE_BUG),
                clear("C02", "java.lang.ClassCastException: class java.lang.String cannot be cast to class java.lang.Integer", CODE_BUG),
                clear("C03", "java.lang.ArrayIndexOutOfBoundsException: Index 5 out of bounds for length 3", CODE_BUG),
                clear("C04", "java.lang.ArithmeticException: / by zero", CODE_BUG),
                clear("C05", "java.lang.StackOverflowError", CODE_BUG),
                clear("C06", "java.lang.UnsupportedOperationException: remove", CODE_BUG),
                clear("C07", "java.util.ConcurrentModificationException", CODE_BUG),
                clear("C08", "java.lang.IllegalStateException: Cannot process record in state CLOSED", CODE_BUG),

                // Ambiguous or hard on purpose
                ambiguous("A01", "java.sql.SQLTransientConnectionException: HikariPool-1 - Connection is not available, request timed out after 30000ms", DEPENDENCY),
                ambiguous("A02", "Job failed: upstream returned an empty response", TRANSIENT),
                ambiguous("A03", "java.lang.RuntimeException: Unexpected error", CODE_BUG),
                ambiguous("A04", "Request failed with status code 404 Not Found: resource /v2/customers/8841 does not exist", PERMANENT)
        );
    }
}