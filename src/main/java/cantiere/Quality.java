// Copyright (c) Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package cantiere;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Prime metriche di qualità: righe, complessità approssimata, duplicazioni. */
public final class Quality {
    public record FileMetrics(String path, int lines, int code, int comment, int blank, int complexity, int duplicated) {}

    /**
     * Soglie di qualità usate per il controllo con codice d'uscita. Zero disabilita il limite
     * sul conteggio; per la duplicazione il valore 100 equivale a «nessun limite».
     */
    public record Soglie(int maxRigheCodice, int maxComplessita, double maxDuplicazionePercent) {
        public static final Soglie NESSUNA = new Soglie(0, 0, 100.0);

        public Soglie {
            if (maxRigheCodice < 0 || maxComplessita < 0
                    || maxDuplicazionePercent < 0 || maxDuplicazionePercent > 100) {
                throw new IllegalArgumentException("soglie fuori intervallo");
            }
        }
    }

    public record Report(List<FileMetrics> files) {
        public int sum(java.util.function.ToIntFunction<FileMetrics> f) {
            return files.stream().mapToInt(f).sum();
        }

        /** Percentuale di righe di codice duplicate, 0 se non c'è codice. */
        public double duplicationPercent() {
            int code = sum(FileMetrics::code);
            return code == 0 ? 0 : 100.0 * sum(FileMetrics::duplicated) / code;
        }

        /** Violazioni delle soglie: lista vuota quando il progetto è conforme. */
        public List<String> violazioni(Soglie s) {
            Objects.requireNonNull(s, "soglie");
            List<String> v = new ArrayList<>();
            for (FileMetrics m : files) {
                if (s.maxRigheCodice() > 0 && m.code() > s.maxRigheCodice()) {
                    v.add(m.path() + ": righe di codice " + m.code() + " > " + s.maxRigheCodice());
                }
                if (s.maxComplessita() > 0 && m.complexity() > s.maxComplessita()) {
                    v.add(m.path() + ": complessità " + m.complexity() + " > " + s.maxComplessita());
                }
            }
            if (duplicationPercent() > s.maxDuplicazionePercent()) {
                v.add("duplicazione " + String.format(Locale.ROOT, "%.2f", duplicationPercent())
                        + "% > " + s.maxDuplicazionePercent() + "%");
            }
            return List.copyOf(v);
        }

        public String toText() {
            StringBuilder sb = new StringBuilder();
            for (FileMetrics m : files) {
                sb.append(String.format(Locale.ROOT, "%-50s righe %5d codice %5d commenti %4d vuote %4d complessità %4d duplicate %4d%n",
                        m.path(), m.lines(), m.code(), m.comment(), m.blank(), m.complexity(), m.duplicated()));
            }
            sb.append(String.format(Locale.ROOT, "TOTALE file %d righe %d codice %d commenti %d vuote %d complessità %d duplicate %d (%.1f%%)%n",
                    files.size(), sum(FileMetrics::lines), sum(FileMetrics::code), sum(FileMetrics::comment),
                    sum(FileMetrics::blank), sum(FileMetrics::complexity), sum(FileMetrics::duplicated), duplicationPercent()));
            return sb.toString();
        }

        public String toJson() {
            StringBuilder sb = new StringBuilder("{\"files\":[");
            for (int i = 0; i < files.size(); i++) {
                FileMetrics m = files.get(i);
                if (i > 0) sb.append(',');
                sb.append(String.format(Locale.ROOT,
                        "{\"path\":\"%s\",\"lines\":%d,\"code\":%d,\"comment\":%d,\"blank\":%d,\"complexity\":%d,\"duplicated\":%d}",
                        esc(m.path()), m.lines(), m.code(), m.comment(), m.blank(), m.complexity(), m.duplicated()));
            }
            return sb.append(String.format(Locale.ROOT,
                    "],\"total\":{\"files\":%d,\"lines\":%d,\"code\":%d,\"comment\":%d,\"blank\":%d,\"complexity\":%d,\"duplicated\":%d,\"duplicationPercent\":%.2f}}",
                    files.size(), sum(FileMetrics::lines), sum(FileMetrics::code), sum(FileMetrics::comment),
                    sum(FileMetrics::blank), sum(FileMetrics::complexity), sum(FileMetrics::duplicated), duplicationPercent())).toString();
        }

        private static String esc(String s) {
            StringBuilder sb = new StringBuilder(s.length() + 8);
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                switch (c) {
                    case '\\' -> sb.append("\\\\");
                    case '"' -> sb.append("\\\"");
                    case '\b' -> sb.append("\\b");
                    case '\f' -> sb.append("\\f");
                    case '\n' -> sb.append("\\n");
                    case '\r' -> sb.append("\\r");
                    case '\t' -> sb.append("\\t");
                    default -> {
                        if (c < 0x20) sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                        else sb.append(c);
                    }
                }
            }
            return sb.toString();
        }
    }

    static final int WINDOW = 6;
    private static final int MIN_WINDOW_CHARS = 60;
    private static final Set<String> SKIP = Set.of(".git", ".cantiere", "out", "node_modules", "build", "target");
    private static final Set<String> SLASH = Set.of("java", "js", "ts", "c", "cpp", "h", "cs", "go", "rs", "kt", "php", "swift");
    private static final Set<String> HASH = Set.of("py", "sh", "ps1", "rb");
    /** Complessità ciclomatica approssimata: 1 + punti di decisione trovati nel codice (anche dentro stringhe). */
    private static final Pattern DECISION = Pattern.compile("\\b(?:if|for|while|case|catch|elif|except)\\b|&&|\\|\\||\\?");

    private Quality() {}

    public static Report analyze(Path root) throws IOException {
        List<Path> paths;
        try (Stream<Path> w = Files.walk(root)) {
            paths = w.filter(p -> Files.isRegularFile(p) && ok(root, p)).sorted().toList();
        }
        Map<String, List<int[]>> windows = new HashMap<>();
        List<String> names = new ArrayList<>();
        List<int[]> raw = new ArrayList<>();
        List<List<String>> codeLines = new ArrayList<>();
        for (Path p : paths) {
            String ext = ext(p);
            List<String> code = new ArrayList<>();
            int lines = 0, comment = 0, blank = 0, cx = 1;
            boolean block = false;
            for (String l : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                lines++;
                String t = l.strip();
                if (t.isEmpty()) { blank++; continue; }
                if (block) {
                    comment++;
                    if (t.contains("*/")) block = false;
                    continue;
                }
                if (HASH.contains(ext) && t.startsWith("#") || SLASH.contains(ext) && t.startsWith("//")) { comment++; continue; }
                if (SLASH.contains(ext) && t.startsWith("/*")) {
                    comment++;
                    block = !t.contains("*/");
                    continue;
                }
                code.add(t);
                var m = DECISION.matcher(t);
                while (m.find()) cx++;
            }
            names.add(root.relativize(p).toString().replace('\\', '/'));
            raw.add(new int[] {lines, code.size(), comment, blank, cx});
            codeLines.add(code);
        }
        // Duplicazioni: finestre di WINDOW righe di codice consecutive (spazi ai bordi ignorati) uguali in 2+ posizioni.
        for (int f = 0; f < codeLines.size(); f++) {
            List<String> c = codeLines.get(f);
            for (int i = 0; i + WINDOW <= c.size(); i++) {
                String key = String.join("\n", c.subList(i, i + WINDOW));
                if (key.length() >= MIN_WINDOW_CHARS) windows.computeIfAbsent(key, k -> new ArrayList<>()).add(new int[] {f, i});
            }
        }
        boolean[][] dup = new boolean[codeLines.size()][];
        for (int f = 0; f < dup.length; f++) dup[f] = new boolean[codeLines.get(f).size()];
        for (List<int[]> at : windows.values()) {
            if (at.size() < 2) continue;
            for (int[] pos : at) for (int k = 0; k < WINDOW; k++) dup[pos[0]][pos[1] + k] = true;
        }
        List<FileMetrics> out = new ArrayList<>();
        for (int f = 0; f < names.size(); f++) {
            int d = 0;
            for (boolean b : dup[f]) if (b) d++;
            int[] r = raw.get(f);
            out.add(new FileMetrics(names.get(f), r[0], r[1], r[2], r[3], r[4], d));
        }
        return new Report(out);
    }

    private static boolean ok(Path root, Path p) {
        for (Path part : root.relativize(p)) if (SKIP.contains(part.toString())) return false;
        String e = ext(p);
        return SLASH.contains(e) || HASH.contains(e);
    }

    private static String ext(Path p) {
        String n = p.getFileName().toString();
        int i = n.lastIndexOf('.');
        return i < 0 ? "" : n.substring(i + 1).toLowerCase(Locale.ROOT);
    }
}
