package com.devteria.identity_service.querylog;

import java.util.List;
import java.util.Optional;

/**
 * Names a query that runs outside an HTTP request after the application method that started the work: the
 * outermost frame of this application on the stack (proxies, this package and {@code *Application.main} skipped).
 * <ul>
 * <li>scheduler threads ({@code scheduling-*}) → {@code job.<class>.<method>}, e.g. {@code job.sessionJobs.generate};</li>
 * <li>the main thread (startup runners, schema update) → {@code startup.<class>.<method>};</li>
 * <li>anything else (@Async, other pools) → {@code background.<class>.<method>}.</li>
 * </ul>
 * With no application frame (e.g. Hibernate's own schema queries) the name ends in {@code .other}.
 */
final class BackgroundNames {
    private static final String APP_PACKAGE = "com.devteria.identity_service.";
    private static final String OWN_PACKAGE = BackgroundNames.class.getPackageName() + ".";

    record Origin(String source, String apiName) {
    }

    private BackgroundNames() {
    }

    static Origin origin(String thread) {
        String source;
        String prefix;
        if (thread.startsWith("scheduling")) {
            source = "JOB";
            prefix = "job";
        } else if (thread.equals("main") || thread.equals("restartedMain")) {
            source = "STARTUP";
            prefix = "startup";
        } else {
            source = "BACKGROUND";
            prefix = "background";
        }
        return new Origin(source, prefix + "." + outermostAppFrame().orElse("other"));
    }

    private static Optional<String> outermostAppFrame() {
        List<StackWalker.StackFrame> frames = StackWalker.getInstance().walk(s -> s
                .filter(f -> f.getClassName().startsWith(APP_PACKAGE))
                .filter(f -> !f.getClassName().startsWith(OWN_PACKAGE))
                .filter(f -> !f.getClassName().contains("$$"))
                .filter(f -> !(f.getMethodName().equals("main") && f.getClassName().endsWith("Application")))
                .toList());
        if (frames.isEmpty()) {
            return Optional.empty();
        }
        StackWalker.StackFrame frame = frames.get(frames.size() - 1);
        return Optional.of(name(frame.getClassName(), frame.getMethodName()));
    }

    /** com.x.SessionJobs, generate → sessionJobs.generate; lambda$applicationRunner$0 → applicationRunner. */
    static String name(String className, String methodName) {
        String simple = className.substring(className.lastIndexOf('.') + 1);
        int inner = simple.indexOf('$');
        if (inner > 0) {
            simple = simple.substring(0, inner);
        }
        String method = methodName;
        if (method.startsWith("lambda$")) {
            String[] parts = method.split("\\$");
            method = parts.length > 1 && !parts[1].isEmpty() ? parts[1] : "lambda";
        }
        return Character.toLowerCase(simple.charAt(0)) + simple.substring(1) + "." + method;
    }
}
