package dev.sunrise;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.locks.LockSupport;

import static dev.sunrise.Inspection.*;

final class ScanJob implements Runnable {
    enum State { RUNNING, PAUSED, CANCELLING, WRITING, CANCELLED, COMPLETE, FAILED }
    private final Config.Scan config;
    private final Area area;
    private final Path region, reports;
    private final Set<String> unknown;
    private final String identity;
    private final Instant started = Instant.now();
    private final Map<String, Hit> hits = new HashMap<>();
    private final List<String> problems = new ArrayList<>();
    private volatile State state = State.RUNNING;
    private volatile long processed, missing, errors;
    private volatile Path report;

    ScanJob(Config.Scan config, Area area, Path region, Path reports, Set<String> unknown, String identity) {
        this.config = config;
        this.area = area;
        this.region = region;
        this.reports = reports;
        this.unknown = Set.copyOf(unknown);
        this.identity = identity;
    }

    synchronized boolean control(State request) {
        if (request == State.PAUSED && state == State.RUNNING
            || request == State.RUNNING && state == State.PAUSED
            || request == State.CANCELLING && (state == State.RUNNING || state == State.PAUSED)) {
            state = request;
            notifyAll();
            return true;
        }
        return false;
    }

    boolean active() {
        State current = state;
        return current == State.RUNNING || current == State.PAUSED || current == State.CANCELLING || current == State.WRITING;
    }

    String status() {
        return state + " " + progress() + (report == null ? "" : " report=" + report.getFileName());
    }

    private String progress() {
        return String.format(Locale.ROOT, "%d/%d (%.3f%%) missing=%d errors=%d",
            processed, area.total(), processed * 100.0 / area.total(), missing, errors);
    }

    private synchronized boolean proceed() throws InterruptedException {
        while (state == State.PAUSED) wait();
        return state == State.RUNNING && !Thread.currentThread().isInterrupted();
    }

    @Override public void run() {
        try {
            while (processed < area.total() && proceed()) {
                long start = System.nanoTime();
                int x = (area.minX() >> 4) + (int) (processed % area.columns());
                int z = (area.minZ() >> 4) + (int) (processed / area.columns());
                try {
                    Map<?,?> chunk = RegionReader.read(region, x, z);
                    if (chunk == null) {
                        missing++;
                        problem(x, z, "missing");
                    } else {
                        inspect(chunk, x, z, area, config.targets().keySet())
                            .forEach((key, hit) -> hits.merge(key, hit, Hit::add));
                    }
                } catch (IOException | RuntimeException e) {
                    errors++;
                    problem(x, z, e.getClass().getSimpleName());
                }
                processed++;
                if (processed < area.total()) {
                    long deadline = start + 1_000_000_000L / config.rate();
                    while (state == State.RUNNING && !Thread.currentThread().isInterrupted()
                            && System.nanoTime() < deadline) LockSupport.parkNanos(deadline - System.nanoTime());
                }
            }
            finish();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            state = State.CANCELLED;
        } catch (IOException | RuntimeException e) {
            state = State.FAILED;
        }
    }

    private void problem(int x, int z, String kind) {
        if (problems.size() < 100) problems.add("chunk " + x + "," + z + " " + kind);
    }

    private void finish() throws IOException {
        State outcome;
        synchronized (this) {
            outcome = processed == area.total() && state != State.CANCELLING ? State.COMPLETE : State.CANCELLED;
            // Do not accept further changes while the final snapshot is written.
            state = State.WRITING;
        }
        boolean pass = outcome == State.COMPLETE && errors + missing == 0 && unknown.isEmpty();
        StringBuilder body = new StringBuilder();
        for (var requirement : new TreeMap<>(config.targets()).entrySet()) {
            String key = requirement.getKey();
            Hit hit = hits.getOrDefault(key, new Hit(0, "-"));
            String result;
            if (unknown.contains(key)) result = "UNREGISTERED";
            else if (hit.count() >= requirement.getValue()) result = "FOUND";
            else if (outcome != State.COMPLETE || missing + errors > 0) result = "UNKNOWN";
            else result = hit.count() == 0 ? "ABSENT" : "BELOW_MINIMUM";
            pass &= result.equals("FOUND");
            body.append(key).append(" ").append(result).append(" ").append(hit.count())
                .append("/").append(requirement.getValue()).append(" sample=").append(hit.sample()).append('\n');
        }
        String text = outcome + " pass=" + pass + "\n" + started + " .. " + Instant.now() + "\n"
            + identity + "\n" + config + "\n" + area + "\n" + progress() + "\n" + body
            + "issues (first 100)\n" + String.join("\n", problems) + "\n";
        Files.createDirectories(reports);
        Path tmp = FileSystems.getDefault().supportedFileAttributeViews().contains("posix")
            ? Files.createTempFile(reports, "scan-", ".part", PosixFilePermissions.asFileAttribute(
                PosixFilePermissions.fromString("rw-------")))
            : Files.createTempFile(reports, "scan-", ".part");
        Files.writeString(tmp, text);
        report = Files.move(tmp, tmp.resolveSibling(tmp.getFileName().toString().replace(".part", ".txt")), StandardCopyOption.ATOMIC_MOVE);
        state = outcome;
    }
}
