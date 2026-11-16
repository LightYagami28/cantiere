# Architettura

Pacchetto `cantiere`, solo JDK, circa 520 righe in `src/main/java`. Motivazioni in [docs/adr/](docs/adr/README.md) e [docs/architettura.md](docs/architettura.md).

| Classe | Ruolo |
|---|---|
| `Main` | CLI (`run`, `verify`, `quality`, `--help`, `--version`), codici d'uscita 0, 1, 2 |
| `Pipeline` | record immutabile (`name`, `timeout`, `steps`, `artifacts`) e lettore a righe con errori `riga N: ...` |
| `Runner` | copia i sorgenti in `work/`, esegue gli step con `ProcessBuilder`, ambiente ripulito, limiti di tempo; a scadenza termina anche i discendenti; scrive log, artefatti, manifest; `verify` ricalcola gli hash |
| `Quality` | una passata per file (righe, complessità), poi indice di finestre di 6 righe per le duplicazioni |
| `Sha256` | `MessageDigest` del JDK, lettura a blocchi |

## Flusso
`Main` → `Pipeline.parse` → `Runner.run` → (`Sha256`) → cartella della run. `Main` → `Runner.verify` → `Sha256`. `Main` → `Quality.analyze`.

## Scelte
Il comando di ogni step passa da un file script (evita i problemi di quoting di `cmd.exe`); ogni run è una cartella autonoma. Nessuno stato globale.

## Test
`src/test/java/cantiere/Tests.java`: harness proprio (`test("nome", () -> ...)`); il test del timeout rilancia la stessa JVM come processo figlio da uccidere.
