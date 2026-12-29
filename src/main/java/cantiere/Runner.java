// Copyright (c) Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package cantiere;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.Objects;
import java.util.stream.Stream;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Esecutore locale. Copia i sorgenti in una cartella di lavoro dedicata, esegue gli step
 * con ambiente ripulito e limite di tempo, scrive log e manifest SHA-256 degli artefatti.
 * Limite noto: isola per cartella e ambiente, non per utente o risorse (vedi SPEC.md).
 */
public final class Runner {
    private static final Logger LOGGER = Logger.getLogger(Runner.class.getName());

    public record Result(Path runDir, boolean ok, String status) {}

    private static final Set<String> SKIP = Set.of(".git", ".cantiere", "out");
    private static final List<String> KEEP_ENV = List.of("PATH", "SystemRoot", "COMSPEC", "PATHEXT", "JAVA_HOME");
    private static final boolean WINDOWS = System.getProperty("os.name").toLowerCase().contains("win");

    private Runner() {}

    public static Result run(Pipeline p, Path source, Path runsRoot) throws IOException {
        Objects.requireNonNull(p, "pipeline");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(runsRoot, "runsRoot");
        String id = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
        Path runDir = runsRoot.resolve(id).toAbsolutePath();
        Path work = runDir.resolve("work");
        Files.createDirectories(work.resolve(".tmp"));
        copyTree(source.toAbsolutePath(), work);
        Path log = runDir.resolve("log.txt");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(p.timeout());
        String status = "ok";
        for (Pipeline.Step s : p.steps()) {
            append(log, "== step " + s.name() + " (" + Instant.now() + ")\n");
            long left = TimeUnit.NANOSECONDS.toSeconds(deadline - System.nanoTime());
            long limit = s.timeout() > 0 ? Math.min(s.timeout(), left) : left;
            if (limit <= 0) {
                status = "fallito: timeout della pipeline";
                append(log, "== timeout della pipeline\n");
                break;
            }
            String r = runStep(s, work, log, limit);
            append(log, "== esito " + r + "\n");
            if (!r.equals("ok")) {
                status = "fallito: step '" + s.name() + "' (" + r + ")";
                break;
            }
        }
        if (status.equals("ok")) status = collect(p, work, runDir, log);
        Files.writeString(runDir.resolve("result.txt"), status + "\n");
        return new Result(runDir, status.equals("ok"), status);
    }

    static String scriptName(boolean windows) { return windows ? "step.cmd" : "step.sh"; }

    static String scriptText(boolean windows, String run) { return (windows ? "@echo off\r\n" : "") + run + "\n"; }

    static List<String> command(boolean windows, Path script) {
        return windows ? List.of("cmd.exe", "/d", "/c", script.toString()) : List.of("sh", script.toString());
    }

    /** Lascia nell'ambiente solo le variabili ammesse e punta le cartelle personali alla cartella temporanea. */
    static void sanitize(Map<String, String> env, String tmp) {
        Map<String, String> old = new TreeMap<>(String.CASE_INSENSITIVE_ORDER); // su Windows "Path" = "PATH"
        old.putAll(env);
        env.clear();
        for (String k : KEEP_ENV) {
            String v = old.get(k);
            if (v != null) env.put(k, v);
        }
        for (String k : List.of("HOME", "TMPDIR", "TEMP", "TMP", "USERPROFILE")) env.put(k, tmp);
    }

    private static String runStep(Pipeline.Step s, Path work, Path log, long limitSec) throws IOException {
        Path script = work.resolve(".tmp").resolve(scriptName(WINDOWS));
        Files.writeString(script, scriptText(WINDOWS, s.run()));
        ProcessBuilder pb = new ProcessBuilder(command(WINDOWS, script)).directory(work.toFile()).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()));
        sanitize(pb.environment(), work.resolve(".tmp").toString());
        Process proc = pb.start();
        try {
            if (proc.waitFor(limitSec, TimeUnit.SECONDS)) {
                return proc.exitValue() == 0 ? "ok" : "codice " + proc.exitValue();
            }
            killTree(proc);
            return "timeout dopo " + limitSec + " s";
        } catch (InterruptedException e) {
            killTree(proc);
            Thread.currentThread().interrupt();
            return "interrotto";
        }
    }

    /** Uccide il processo e i suoi discendenti e aspetta che siano usciti (i file di log tornano liberi). */
    private static void killTree(Process proc) {
        // Raccoglie i discendenti in modo ricorsivo (il processo puo' spawnare figli in ritardo).
        List<ProcessHandle> tree = new ArrayList<>();
        collectDescendants(proc.toHandle(), tree);
        tree.forEach(ProcessHandle::destroyForcibly);
        for (ProcessHandle h : tree) {
            try { h.onExit().get(10, TimeUnit.SECONDS); } catch (Exception ignored) { }
        }
        // Su Windows il rilascio degli handle (directory di lavoro incluse) puo' essere ritardato.
        try { Thread.sleep(2000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private static void collectDescendants(ProcessHandle h, List<ProcessHandle> acc) {
        for (ProcessHandle c : h.children().toList()) {
            collectDescendants(c, acc);
            acc.add(c);
        }
        acc.add(h);
    }

    /** Copia gli artefatti in artifacts/ e scrive manifest.sha256 ("hash  percorso", ordinato). */
    private static String collect(Pipeline p, Path work, Path runDir, Path log) throws IOException {
        TreeMap<String, String> manifest = new TreeMap<>();
        for (String a : p.artifacts()) {
            Path src = work.resolve(a).normalize();
            if (!src.startsWith(work) || !Files.exists(src, LinkOption.NOFOLLOW_LINKS)) {
                return "fallito: artefatto mancante '" + a + "'";
            }
            List<Path> files;
            try (Stream<Path> w = Files.walk(src)) {
                files = w.filter(Files::isRegularFile).toList();
            }
            for (Path f : files) {
                String rel = work.relativize(f).toString().replace('\\', '/');
                Path dst = runDir.resolve("artifacts").resolve(rel);
                Files.createDirectories(dst.getParent());
                Files.copy(f, dst, StandardCopyOption.REPLACE_EXISTING);
                manifest.put(rel, Sha256.of(dst));
            }
        }
        StringBuilder sb = new StringBuilder();
        manifest.forEach((rel, h) -> sb.append(h).append("  ").append(rel).append('\n'));
        Files.writeString(runDir.resolve("manifest.sha256"), sb.toString());
        append(log, "== " + manifest.size() + " artefatti in manifest.sha256\n");
        return "ok";
    }

    /** Ricalcola gli hash di una run; restituisce le anomalie (lista vuota = integra). */
    public static List<String> verify(Path runDir) throws IOException {
        List<String> bad = new ArrayList<>();
        for (String line : Files.readAllLines(runDir.resolve("manifest.sha256"))) {
            int i = line.indexOf("  ");
            if (i < 0) {
                bad.add("riga non valida: " + line);
                continue;
            }
            String rel = line.substring(i + 2);
            Path f = runDir.resolve("artifacts").resolve(rel).normalize();
            if (!f.startsWith(runDir.resolve("artifacts").normalize())) bad.add("percorso non ammesso: " + rel);
            else if (!Files.isRegularFile(f)) bad.add("mancante: " + rel);
            else if (!Sha256.of(f).equals(line.substring(0, i))) bad.add("hash diverso: " + rel);
        }
        return bad;
    }

    private static void copyTree(Path from, Path to) throws IOException {
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) throws IOException {
                if (!d.equals(from) && SKIP.contains(d.getFileName().toString())) return FileVisitResult.SKIP_SUBTREE;
                Files.createDirectories(to.resolve(from.relativize(d).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                if (a.isRegularFile()) {
                    Files.copy(f, to.resolve(from.relativize(f).toString()), StandardCopyOption.REPLACE_EXISTING);
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void append(Path log, String s) throws IOException {
        Files.writeString(log, s, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }
}
