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
        test("qualità: soglie e codice d'uscita", () -> {
            Path d = tmp();
            Files.writeString(d.resolve("A.java"), "class A {\n  void f(int x) {\n"
                    + "    if (x > 0 && x < 9) { return; }\n  }\n}\n");
            Quality.Report r = Quality.analyze(d);
            check(r.violazioni(Quality.Soglie.NESSUNA).isEmpty(), "nessuna soglia");
            check(r.violazioni(new Quality.Soglie(2, 99, 100)).size() == 1, "soglia righe");
            check(r.violazioni(new Quality.Soglie(99, 2, 100)).size() == 1, "soglia complessità");
            List<String> v = r.violazioni(new Quality.Soglie(2, 2, 100));
            check(v.size() == 2 && v.get(0).contains("A.java"), "violazioni: " + v);
            try {
                new Quality.Soglie(-1, 0, 100);
                check(false, "soglia negativa accettata");
            } catch (IllegalArgumentException e) {
                check(e.getMessage().contains("intervallo"), e.getMessage());
            }
            eq(0, Main.run(new String[] {"quality", d.toString()}), "quality senza soglie");
            eq(1, Main.run(new String[] {"quality", d.toString(), "--max-code", "2"}), "quality con soglia superata");
            eq(2, Main.run(new String[] {"quality", d.toString(), "--max-code", "x"}), "soglia non numerica");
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
        test("pipeline: righe incomplete e run doppio", () -> {
            throwsIae("manca il valore", () -> pipe("pipeline"));
            throwsIae("'run' doppio", () -> pipe("pipeline a\nstep s\nrun x\nrun y\n"));
            throwsIae("timeout non valido", () -> pipe("pipeline a\ntimeout abc\n"));
        });
        test("runner: comandi per Windows e Linux", () -> {
            eq("step.cmd", Runner.scriptName(true), "nome Windows");
            eq("step.sh", Runner.scriptName(false), "nome Linux");
            eq("@echo off\r\nx\n", Runner.scriptText(true, "x"), "testo Windows");
            eq("x\n", Runner.scriptText(false, "x"), "testo Linux");
            eq(List.of("cmd.exe", "/d", "/c", "s"), Runner.command(true, Path.of("s")), "comando Windows");
            eq(List.of("sh", "s"), Runner.command(false, Path.of("s")), "comando Linux");
        });
        test("runner: ambiente ripulito, variabili ammesse e assenti", () -> {
            java.util.Map<String, String> env = new java.util.HashMap<>(java.util.Map.of("Path", "/bin", "SEGRETO", "x"));
            Runner.sanitize(env, "/t");
            eq("/bin", env.get("PATH"), "PATH conservato");
            check(!env.containsKey("SEGRETO") && !env.containsKey("JAVA_HOME"), "solo variabili ammesse");
            eq("/t", env.get("HOME"), "HOME nella cartella temporanea");
        });
        test("runner: timeout della pipeline tra uno step e l'altro", () -> {
            Path src = tmp(), runs = tmp();
            // il tempo residuo e in secondi interi per difetto: con timeout 1 vale 0 gia al primo step
            Runner.Result r = Runner.run(pipe("pipeline t\ntimeout 1\nstep a\nrun echo mai\n"), src, runs);
            check(!r.ok() && r.status().contains("timeout della pipeline"), r.status());
            check(Files.readString(r.runDir().resolve("log.txt")).contains("== timeout della pipeline"), "log");
            rm(src);
            rm(runs);
        });
        test("runner: thread interrotto durante uno step", () -> {
            Path src = tmp(), runs = tmp();
            String attesa = "java -cp \"" + cp + "\" cantiere.Tests sleep";
            Runner.Result[] out = new Runner.Result[1];
            Thread t = new Thread(() -> {
                try {
                    out[0] = Runner.run(pipe("pipeline t\nstep s\nrun " + attesa + "\n"), src, runs);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
            t.start();
            Thread.sleep(1500);
            t.interrupt();
            t.join();
            check(out[0] != null && out[0].status().contains("interrotto"), String.valueOf(out[0]));
            rm(src);
        });
        test("runner: artefatto fuori dalla cartella e cartelle escluse", () -> {
            Path src = tmp(), runs = tmp();
            Files.createDirectories(src.resolve("out"));
            Files.writeString(src.resolve("out/x"), "no");
            Files.createDirectories(src.resolve("sub"));
            Files.writeString(src.resolve("sub/y"), "si");
            Runner.Result r = Runner.run(new Pipeline("t", 60, List.of(new Pipeline.Step("s", "echo x", 0)), List.of("../fuori")), src, runs);
            check(!r.ok() && r.status().contains("mancante"), r.status());
            check(!Files.exists(r.runDir().resolve("work/out")) && Files.exists(r.runDir().resolve("work/sub/y")), "copia con esclusioni");
            rm(src);
            rm(runs);
        });
        test("runner: i collegamenti simbolici non vengono copiati", () -> {
            Path src = tmp(), runs = tmp();
            Files.writeString(src.resolve("vero"), "v");
            try {
                Files.createSymbolicLink(src.resolve("link"), src.resolve("vero"));
            } catch (IOException | UnsupportedOperationException e) {
                System.out.println("       (collegamenti simbolici non creabili qui: caso verificato altrove)");
            }
            Runner.Result r = Runner.run(pipe("pipeline t\nstep s\nrun echo x\n"), src, runs);
            check(r.ok() && !Files.exists(r.runDir().resolve("work/link")), r.status());
            rm(src);
            rm(runs);
        });
        test("runner: verify rileva righe non valide, percorsi e file mancanti", () -> {
            Path run = tmp();
            Files.createDirectories(run.resolve("artifacts"));
            Files.writeString(run.resolve("manifest.sha256"), "senza-separatore\nabc  ../fuori\nabc  manca.txt\n");
            List<String> bad = Runner.verify(run);
            eq(3, bad.size(), "tre anomalie");
            check(bad.get(0).startsWith("riga non valida") && bad.get(1).startsWith("percorso non ammesso") && bad.get(2).startsWith("mancante"), bad.toString());
            rm(run);
        });
        test("qualità: cartella vuota, testo, commenti e cartelle escluse", () -> {
            Path d = tmp();
            Quality.Report vuoto = Quality.analyze(d);
            eq(0.0, vuoto.duplicationPercent(), "nessun codice");
            check(vuoto.toText().startsWith("TOTALE file 0"), vuoto.toText());
            Files.createDirectories(d.resolve("node_modules"));
            Files.writeString(d.resolve("node_modules/x.js"), "var a;\n");
            Files.writeString(d.resolve("nota.txt"), "testo\n");
            Files.writeString(d.resolve("s.py"), "# c\nx = 1 if y else 2\n");
            Files.writeString(d.resolve("t.js"), "/* a */\n/* b\nmezzo\nc */\n// d\nlet q = 1; # non e commento in js\n");
            Files.writeString(d.resolve("u.rs"), "fn main() {}\n");
            Quality.Report r = Quality.analyze(d);
            eq(3, r.files().size(), "solo sorgenti riconosciuti fuori dalle cartelle escluse");
            Quality.FileMetrics py = r.files().get(0);
            eq(1, py.comment(), "commento con #");
            eq(2, py.complexity(), "if");
            Quality.FileMetrics js = r.files().get(1);
            eq(5, js.comment(), "commenti a blocco e riga");
            eq(1, js.code(), "una riga di codice");
            String t = r.toText();
            check(t.contains("s.py") && t.contains("TOTALE file 3"), t);
            check(r.toJson().contains("\"path\":\"s.py\""), "json");
            check(Quality.analyze(d).files().size() == 3, "ripetibile");
            Files.writeString(d.resolve("noext"), "x\n");
            check(Quality.analyze(d).files().size() == 3, "file senza estensione ignorato");
            String json = new Quality.Report(List.of(new Quality.FileMetrics("a\"b\\c.py", 1, 1, 0, 0, 1, 0))).toJson();
            check(json.contains("a\\\"b\\\\c.py"), "escape nel json: " + json);
            String jsonCtrl = new Quality.Report(List.of(new Quality.FileMetrics("a\nb\tc.py", 1, 1, 0, 0, 1, 0))).toJson();
            check(jsonCtrl.contains("a\\nb\\tc.py"), "escape controlli nel json: " + jsonCtrl);
            rm(d);
        });
        test("qualità: finestre troppo corte non contano come duplicati", () -> {
            Path d = tmp();
            Files.writeString(d.resolve("A.java"), "a;\nb;\nc;\nd;\ne;\nf;\n");
            Files.writeString(d.resolve("B.java"), "a;\nb;\nc;\nd;\ne;\nf;\n");
            Quality.Report r = Quality.analyze(d);
            eq(0, r.files().get(0).duplicated(), "A");
            eq(0, r.files().get(1).duplicated(), "B");
            rm(d);
        });
        test("cli: errori, quality, uso errato e I/O", () -> {
            eq(0, Main.run(new String[] {"-h"}), "-h");
            eq(2, Main.run(new String[] {}), "senza argomenti");
            eq(2, Main.run(new String[] {"verify"}), "verify senza cartella");
            eq(2, Main.run(new String[] {"run", "--dir", "."}), "run senza pipeline");
            eq(1, Main.run(new String[] {"run", "/non/esiste.cantiere"}), "pipeline illeggibile");
            Path d = tmp();
            Files.writeString(d.resolve("A.java"), "class A {}\n");
            eq(0, Main.run(new String[] {"quality", d.toString()}), "quality testo");
            eq(0, Main.run(new String[] {"quality", "--json", d.toString()}), "quality json");
            Path p = d.resolve("p.cantiere");
            Path fuori = tmp();
            Files.writeString(p, "pipeline x\nstep s\nrun exit 1\n");
            eq(1, Main.run(new String[] {"run", p.toString(), "--dir", d.toString(), "--out", fuori.toString()}), "pipeline fallita");
            eq(2, Main.run(new String[] {"run", p.toString(), "--out"}), "opzione senza valore");
            Path manomesso = tmp();
            Files.writeString(manomesso.resolve("manifest.sha256"), "x\n");
            eq(1, Main.run(new String[] {"verify", manomesso.toString()}), "verify negativo");
            rm(d);
            rm(fuori);
            rm(manomesso);
        });

        System.out.println(passed + " passati, " + failed + " falliti");
        System.exit(failed == 0 ? 0 : 1);
    }
}
