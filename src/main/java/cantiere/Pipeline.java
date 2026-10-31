// Copyright (c) Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package cantiere;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Pipeline nel formato nostro ".cantiere" (vedi SPEC.md). */
public record Pipeline(String name, int timeout, List<Step> steps, List<String> artifacts) {

    public static final int DEFAULT_TIMEOUT = 600;

    public record Step(String name, String run, int timeout) {}

    /** Legge il formato a righe: direttive pipeline, timeout, step, run, artifact; "#" commento. */
    public static Pipeline parse(String text) {
        String name = null;
        int timeout = DEFAULT_TIMEOUT;
        List<Step> steps = new ArrayList<>();
        List<String> artifacts = new ArrayList<>();
        String stepName = null;
        String run = null;
        int stepTimeout = 0;
        int n = 0;
        for (String raw : text.split("\\R", -1)) {
            n++;
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            int sp = line.indexOf(' ');
            String key = sp < 0 ? line : line.substring(0, sp);
            String val = sp < 0 ? "" : line.substring(sp + 1).strip();
            if (val.isEmpty()) throw err(n, "manca il valore di '" + key + "'");
            switch (key) {
                case "pipeline" -> name = val;
                case "timeout" -> {
                    int t = seconds(n, val);
                    if (stepName == null) timeout = t; else stepTimeout = t;
                }
                case "step" -> {
                    if (stepName != null) steps.add(close(n, stepName, run, stepTimeout));
                    stepName = val;
                    run = null;
                    stepTimeout = 0;
                }
                case "run" -> {
                    if (stepName == null) throw err(n, "'run' fuori da uno step");
                    if (run != null) throw err(n, "'run' doppio nello step '" + stepName + "'");
                    run = val;
                }
                case "artifact" -> artifacts.add(checkRelative(n, val));
                default -> throw err(n, "direttiva sconosciuta '" + key + "'");
            }
        }
        if (stepName != null) steps.add(close(n, stepName, run, stepTimeout));
        if (name == null) throw err(0, "manca 'pipeline <nome>'");
        if (steps.isEmpty()) throw err(0, "nessuno step");
        return new Pipeline(name, timeout, List.copyOf(steps), List.copyOf(artifacts));
    }

    private static Step close(int n, String name, String run, int timeout) {
        if (run == null) throw err(n, "lo step '" + name + "' non ha 'run'");
        return new Step(name, run, timeout);
    }

    private static int seconds(int n, String v) {
        try {
            int t = Integer.parseInt(v);
            if (t > 0) return t;
        } catch (NumberFormatException e) {
            // cade nell'errore sotto
        }
        throw err(n, "timeout non valido (secondi interi > 0): " + v);
    }

    /** Un artefatto deve restare dentro la cartella di lavoro. */
    private static String checkRelative(int n, String p) {
        String s = p.replace('\\', '/');
        if (s.startsWith("/") || s.matches("^[A-Za-z]:.*") || Arrays.asList(s.split("/")).contains(".."))
            throw err(n, "percorso artefatto non ammesso: " + p);
        return s;
    }

    private static IllegalArgumentException err(int n, String msg) {
        return new IllegalArgumentException(n > 0 ? "riga " + n + ": " + msg : msg);
    }
}
