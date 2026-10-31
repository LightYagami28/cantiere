# Architettura

```
Main (CLI) --> Pipeline.parse --> Runner.run --> Sha256
           --> Runner.verify --> Sha256
           --> Quality.analyze
```
- `Pipeline`: record immutabile (`name`, `timeout`, `steps`, `artifacts`) e lettore a righe. Nessuno stato globale.
- `Runner`: copia i sorgenti, esegue gli step con `ProcessBuilder`, ambiente ripulito, `waitFor(limite)` e, allo scadere, `descendants().forEach(destroyForcibly)`. Il comando passa da un file script per evitare i problemi di quoting di `cmd.exe`. Scrive log, artefatti e manifest.
- `Quality`: una passata per file (righe, complessità), poi indice di finestre di 6 righe per le duplicazioni.
- `Sha256`: `MessageDigest` del JDK, lettura a blocchi.
- Dipendenze: solo JDK. Codici d'uscita: 0 ok, 1 fallimento, 2 uso errato.

Decisioni: formato a righe invece di YAML o JSON (il JDK non ha parser per questi e il formato resta leggibile e privo di ambiguità); manifest nel formato di `sha256sum` (controllabile anche con strumenti di sistema).
