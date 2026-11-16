# Glossario

Termini usati in Cantiere e nella sua documentazione.

- **Pipeline**: sequenza di step descritta in un file `.cantiere`.
- **Step**: un comando della pipeline (`run`), con un limite di tempo proprio.
- **Run**: una esecuzione: cartella con `log.txt`, `result.txt`, `work/`, `artifacts/`, `manifest.sha256`.
- **Artefatto**: file o cartella (`artifact`) conservato dopo il successo, con hash SHA-256 nel manifest.
- **Manifest**: file `manifest.sha256`, nel formato di `sha256sum`.
- **Qualità**: metriche del comando `quality`: righe, complessità approssimata, duplicazioni.
- **Esecutore**: il componente (`Runner`) che esegue gli step; oggi uno solo, locale.
- **Nucleo**: la prima versione funzionante (0.1.0): solo ciò che il codice fa oggi; il resto è in ROADMAP.md.
- **Harness di test**: il piccolo programma di prova scritto nel repository (nessuna libreria di test di terzi).
- **Solo JDK**: regola del progetto: nessuna dipendenza di terzi nel codice, solo la libreria standard di Java.
