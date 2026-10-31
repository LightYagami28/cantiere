// Copyright (c) Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package cantiere;

import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.stream.Stream;

/** Mini harness di test nostro: ogni test è un metodo registrato in main; esce con 1 se ne fallisce uno. */
public final class Tests {
    private static int failed = 0;
    private static int passed = 0;

    interface Body { void run() throws Exception; }

    static void test(String name, Body b) {
        try {
            b.run();
            passed++;
            System.out.println("ok     " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("FALLITO " + name + ": " + t);
        }
    }

    static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    static void eq(Object expected, Object actual, String msg) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(msg + " atteso=" + expected + " ottenuto=" + actual);
        }
    }

    static void throwsIae(String msgPart, Body b) throws Exception {
        try {
            b.run();
        } catch (IllegalArgumentException e) {
            check(e.getMessage().contains(msgPart), "messaggio: " + e.getMessage());
            return;
        }
        throw new AssertionError("attesa IllegalArgumentException");
    }

    static Path tmp() throws IOException {
        return Files.createTempDirectory("cantiere-test");
    }

    static void rm(Path p) throws IOException {
        try (Stream<Path> w = Files.walk(p)) {
            for (Path x : w.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(x);
        }
    }

    static Pipeline pipe(String text) {
        return Pipeline.parse(text);
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("sleep")) { // processo figlio per il test del timeout
            Thread.sleep(60_000);
            return;
        }
        String cp = String.join(java.io.File.pathSeparator, java.util.Arrays.stream(System.getProperty("java.class.path")
                .split(java.io.File.pathSeparator)).map(e -> Path.of(e).toAbsolutePath().toString()).toList());

        test("pipeline: parse completo", () -> {
            Pipeline p = pipe("# c\npipeline demo\ntimeout 30\nstep a\n  run echo ciao\n  timeout 5\nstep b\n  run echo due\nartifact out/x.txt\n");
            eq("demo", p.name(), "nome");
            eq(30, p.timeout(), "timeout");
            eq(2, p.steps().size(), "step");
            eq(5, p.steps().get(0).timeout(), "timeout step");
            eq(0, p.steps().get(1).timeout(), "timeout step default");
            eq(List.of("out/x.txt"), p.artifacts(), "artefatti");
        });
        test("pipeline: errori con numero di riga", () -> {
            throwsIae("riga 2", () -> pipe("pipeline a\nfoo bar\n"));
            throwsIae("manca 'pipeline", () -> pipe("step a\nrun x\n"));
            throwsIae("non ha 'run'", () -> pipe("pipeline a\nstep s\n"));
            throwsIae("timeout non valido", () -> pipe("pipeline a\ntimeout -3\n"));
            throwsIae("fuori da uno step", () -> pipe("pipeline a\nrun x\n"));
            throwsIae("nessuno step", () -> pipe("pipeline a\n"));
        });
        test("pipeline: artefatti fuori dalla cartella rifiutati", () -> {
            for (String bad : new String[] {"../x", "/etc/passwd", "C:/x", "a/../../b", "..\\x"}) {
                throwsIae("non ammesso", () -> pipe("pipeline a\nstep s\nrun x\nartifact " + bad + "\n"));
            }
        });
        test("sha256: vettore noto (abc)", () -> {
            Path d = tmp();
            Files.writeString(d.resolve("f"), "abc");
            eq("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Sha256.of(d.resolve("f")), "hash");
            rm(d);
        });
        test("runner: esegue, logga, hash artefatti, verify", () -> {
            Path src = tmp(), runs = tmp();
            Files.writeString(src.resolve("in.txt"), "dati");
            Runner.Result r = Runner.run(pipe("pipeline t\nstep s\nrun echo ciao > prodotto.txt\nartifact prodotto.txt\n"), src, runs);
            check(r.ok(), r.status());
            check(Files.readString(r.runDir().resolve("log.txt")).contains("== esito ok"), "log");
            String manifest = Files.readString(r.runDir().resolve("manifest.sha256"));
            check(manifest.matches("(?s)[0-9a-f]{64}  prodotto\\.txt\n"), "manifest: " + manifest);
            eq(List.of(), Runner.verify(r.runDir()), "verify integra");
            Files.writeString(r.runDir().resolve("artifacts/prodotto.txt"), "manomesso");
            eq(1, Runner.verify(r.runDir()).size(), "verify rileva manomissione");
            rm(src);
            rm(runs);
        });
        test("runner: isolamento, i sorgenti non vengono modificati", () -> {
            Path src = tmp(), runs = tmp();
            Files.writeString(src.resolve("in.txt"), "dati");
            Runner.Result r = Runner.run(pipe("pipeline t\nstep s\nrun echo x > nuovo.txt\n"), src, runs);
            check(r.ok(), r.status());
            check(!Files.exists(src.resolve("nuovo.txt")), "nuovo.txt nei sorgenti");
            check(Files.exists(r.runDir().resolve("work/nuovo.txt")), "nuovo.txt nel lavoro");
            check(Files.exists(r.runDir().resolve("work/in.txt")), "copia sorgenti");
            rm(src);
            rm(runs);
        });
        test("runner: ambiente ripulito", () -> {
            Path src = tmp(), runs = tmp();
            String cmd = System.getProperty("os.name").toLowerCase().contains("win") ? "if defined USERNAME exit 7" : "test -z \"$USER\" || exit 7";
            Runner.Result r = Runner.run(pipe("pipeline t\nstep s\nrun " + cmd + "\n"), src, runs);
            check(r.ok(), "variabile utente ereditata: " + r.status());
            rm(src);
            rm(runs);
        });
        test("runner: step fallito ferma la pipeline", () -> {
            Path src = tmp(), runs = tmp();
            Runner.Result r = Runner.run(pipe("pipeline t\nstep a\nrun exit 3\nstep b\nrun echo mai > b.txt\n"), src, runs);
            check(!r.ok() && r.status().contains("codice 3"), r.status());
            check(!Files.exists(r.runDir().resolve("work/b.txt")), "step b eseguito");
            rm(src);
            rm(runs);
        });
        test("runner: timeout uccide il processo", () -> {
            Path src = tmp(), runs = tmp();
            long t0 = System.nanoTime();
            Runner.Result r = Runner.run(pipe("pipeline t\nstep lento\ntimeout 2\nrun java -cp \"" + cp + "\" cantiere.Tests sleep\n"), src, runs);
            check(!r.ok() && r.status().contains("timeout"), r.status());
            check((System.nanoTime() - t0) / 1_000_000_000L < 30, "timeout non rispettato");
            rm(src);
            rm(runs);
        });
        test("runner: artefatto mancante fa fallire", () -> {
            Path src = tmp(), runs = tmp();
            Runner.Result r = Runner.run(pipe("pipeline t\nstep s\nrun echo x\nartifact non-c-e.bin\n"), src, runs);
            check(!r.ok() && r.status().contains("mancante"), r.status());
            rm(src);
            rm(runs);
        });
        test("qualità: righe e complessità", () -> {
            Path d = tmp();
            Files.writeString(d.resolve("A.java"), "// c\n\nclass A {\n  /* b\n  b */\n  void f(int x) {\n    if (x > 0 && x < 9) { return; }\n    for (;;) { break; }\n  }\n}\n");
            Quality.FileMetrics m = Quality.analyze(d).files().get(0);
            eq(10, m.lines(), "righe");
            eq(1, m.blank(), "vuote");
            eq(3, m.comment(), "commenti");
            eq(6, m.code(), "codice");
            eq(4, m.complexity(), "complessità: 1 + if + && + for");
            rm(d);
        });
        test("qualità: duplicazioni tra file", () -> {
            Path d = tmp();
            String blocco = "int a = compute(alpha, beta);\nint b = compute(beta, gamma);\nint c = compute(gamma, delta);\n"
                    + "int d = compute(delta, epsilon);\nint e = compute(epsilon, zeta);\nint f = compute(zeta, eta);\n";
            Files.writeString(d.resolve("A.java"), "class A {\n" + blocco + "}\n");
            Files.writeString(d.resolve("B.java"), "class B {\n  void x() {}\n" + blocco + "int z;\n}\n");
            Files.writeString(d.resolve("C.java"), "class C {\n int unico = 1;\n}\n");
            Quality.Report r = Quality.analyze(d);
            eq(6, r.files().get(0).duplicated(), "A");
            eq(6, r.files().get(1).duplicated(), "B");
            eq(0, r.files().get(2).duplicated(), "C");
            check(r.toJson().contains("\"duplicated\":6"), "json");
            rm(d);
        });
        test("cli: help, versione, uso errato", () -> {
            eq(0, Main.run(new String[] {"--help"}), "help");
            eq(0, Main.run(new String[] {"--version"}), "versione");
            eq(2, Main.run(new String[] {"boh"}), "sconosciuto");
            eq(2, Main.run(new String[] {"run"}), "run senza file");
        });
        test("cli: run e verify end-to-end", () -> {
            Path src = tmp(), runs = tmp();
            Files.writeString(src.resolve("p.cantiere"), "pipeline e2e\nstep s\nrun echo ok > r.txt\nartifact r.txt\n");
            eq(0, Main.run(new String[] {"run", src.resolve("p.cantiere").toString(), "--dir", src.toString(), "--out", runs.toString()}), "run");
            Path run;
            try (Stream<Path> s = Files.list(runs)) { run = s.findFirst().orElseThrow(); }
            eq(0, Main.run(new String[] {"verify", run.toString()}), "verify");
            rm(src);
            rm(runs);
        });

        System.out.println(passed + " passati, " + failed + " falliti");
        System.exit(failed == 0 ? 0 : 1);
    }
}
