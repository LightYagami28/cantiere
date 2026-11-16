# Risoluzione dei problemi

I messaggi sono quelli stampati dal programma (Cantiere); cerca il testo nel sorgente con `grep -rn "<testo>" src/main/java`.

## Prima di tutto
- `java -version` deve riportare 25 (provato con Temurin 25.0.5).
- `./build.sh` (Linux, macOS, Git Bash) o `./build.ps1` (Windows PowerShell) dalla radice del repository: compila con `-Xlint:all -Werror`, quindi anche un avviso blocca la build.

### `comando sconosciuto: ... (vedi --help)`
Primo argomento sbagliato: i comandi sono `run`, `verify`, `quality`.

### `manca il file pipeline  /  manca la cartella della run`
`run` vuole il file `.cantiere`, `verify` la cartella di una run.

### `<opzione> vuole un valore`
`--dir`, `--out` richiedono un argomento.

### `riga N: ... (errore del formato pipeline)`
Direttiva sconosciuta, valore mancante, `run` fuori da uno `step` o doppio, `timeout` non intero o <= 0, `artifact` assoluto o con `..`, nessuno step.

### `Esito 1 con la pipeline che si ferma`
Il primo step che fallisce ferma la pipeline; leggi `log.txt` nella cartella della run.

### `Processo che sopravvive al timeout`
Il timeout termina anche i discendenti, ma un processo che si stacca esplicitamente può sfuggire (limite noto in SPEC.md).

### `errore di I/O: ...`
Percorso inesistente o non scrivibile (cartella delle run, sorgenti).
