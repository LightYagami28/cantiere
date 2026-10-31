// Copyright (c) Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package cantiere;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Riga di comando di Cantiere. */
public final class Main {
    static final String VERSION = "0.1.0";

    static final String HELP = """
            Cantiere %s - integrazione continua e qualità del codice

            Uso:
              cantiere run <pipeline.cantiere> [--dir <sorgenti>] [--out <cartella-run>]
                  Esegue la pipeline in una cartella isolata. Default: --dir . --out .cantiere/runs
              cantiere verify <cartella-run>
                  Ricalcola gli hash SHA-256 degli artefatti e li confronta col manifest.
              cantiere quality [<cartella>] [--json]
                  Metriche: righe, complessità approssimata, duplicazioni.
              cantiere --help | --version

            Codici d'uscita: 0 ok, 1 pipeline fallita o verifica negativa, 2 uso errato.
            """.formatted(VERSION);

    private Main() {}

    public static void main(String[] args) {
        System.exit(run(args));
    }

    static int run(String[] args) {
        try {
            if (args.length == 0 || args[0].equals("--help") || args[0].equals("-h")) {
                System.out.print(HELP);
                return args.length == 0 ? 2 : 0;
            }
            List<String> a = List.of(args).subList(1, args.length);
            switch (args[0]) {
                case "--version" -> System.out.println(VERSION);
                case "run" -> {
                    return cmdRun(a);
                }
                case "verify" -> {
                    return cmdVerify(a);
                }
                case "quality" -> {
                    return cmdQuality(a);
                }
                default -> {
                    System.err.println("comando sconosciuto: " + args[0] + " (vedi --help)");
                    return 2;
                }
            }
            return 0;
        } catch (IllegalArgumentException e) {
            System.err.println("errore: " + e.getMessage());
            return 2;
        } catch (IOException e) {
            System.err.println("errore di I/O: " + e);
            return 1;
        }
    }

    private static String opt(List<String> a, String name, String def) {
        int i = a.indexOf(name);
        if (i < 0) return def;
        if (i + 1 >= a.size()) throw new IllegalArgumentException(name + " vuole un valore");
        return a.get(i + 1);
    }

    private static int cmdRun(List<String> a) throws IOException {
        if (a.isEmpty() || a.get(0).startsWith("--")) throw new IllegalArgumentException("manca il file pipeline");
        Pipeline p = Pipeline.parse(Files.readString(Path.of(a.get(0))));
        Runner.Result r = Runner.run(p, Path.of(opt(a, "--dir", ".")), Path.of(opt(a, "--out", ".cantiere/runs")));
        System.out.println("run: " + r.runDir());
        System.out.println("esito: " + r.status());
        return r.ok() ? 0 : 1;
    }

    private static int cmdVerify(List<String> a) throws IOException {
        if (a.isEmpty()) throw new IllegalArgumentException("manca la cartella della run");
        List<String> bad = Runner.verify(Path.of(a.get(0)));
        bad.forEach(System.out::println);
        System.out.println(bad.isEmpty() ? "integra" : "NON integra");
        return bad.isEmpty() ? 0 : 1;
    }

    private static int cmdQuality(List<String> a) throws IOException {
        String dir = a.stream().filter(s -> !s.startsWith("--")).findFirst().orElse(".");
        Quality.Report r = Quality.analyze(Path.of(dir));
        System.out.print(a.contains("--json") ? r.toJson() + "\n" : r.toText());
        return 0;
    }
}
