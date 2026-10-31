# SPEC - Cantiere 0.1.0

## Scopo
Integrazione continua e qualità del codice proprietarie di Light (al posto di GitHub Actions e SonarQube Cloud). Il nucleo 0.1.0 copre l'esecuzione locale di una pipeline e tre metriche base. Il resto del README è roadmap.

## Funzioni del nucleo
1. Formato pipeline nostro e lettore.
2. Esecutore locale isolato in cartella, con limiti di tempo e log.
3. Artefatti con hash SHA-256 e verifica.
4. Metriche di qualità: righe, complessità approssimata, duplicazioni.

## Formato pipeline (`.cantiere`)
File di testo UTF-8, una direttiva per riga, `chiave valore`; spazi ai bordi ignorati; `#` inizia un commento (solo a inizio riga).

| Direttiva | Significato |
|---|---|
| `pipeline <nome>` | obbligatoria, nome della pipeline |
| `timeout <secondi>` | prima di ogni `step`: limite dell'intera pipeline (default 600); dopo uno `step`: limite di quello step (default: il tempo residuo della pipeline) |
| `step <nome>` | apre uno step; gli step vanno in ordine e il primo che fallisce ferma la pipeline |
| `run <comando>` | comando dello step (uno solo per step), eseguito da `cmd.exe` su Windows e da `sh` altrove |
| `artifact <percorso>` | file o cartella (relativo alla cartella di lavoro) da conservare dopo il successo |

Errori (direttiva sconosciuta, valore mancante, `run` fuori o doppio, timeout non intero o <= 0, artefatto assoluto o con `..`, nessuno step) interrompono con `riga N: ...`.

## Esecuzione
`cantiere run <pipeline> [--dir <sorgenti>] [--out <cartella>]`
1. Crea `<out>/<AAAAMMGG-HHMMSS-mmm>/` (default `.cantiere/runs`).
2. Copia `--dir` in `work/` escludendo `.git`, `.cantiere`, `out`. I sorgenti originali non sono mai modificati.
3. Per ogni step scrive il comando in `work/.tmp/step.{cmd,sh}` e lo avvia con cwd `work/`, ambiente ripulito (vedi SECURITY.md), stdout e stderr in `log.txt`. Allo scadere del limite termina il processo e i discendenti.
4. Se tutti gli step riescono, copia gli artefatti in `artifacts/` e scrive `manifest.sha256`.
5. Scrive `result.txt` e restituisce 0 (ok) o 1 (fallita).

Struttura di una run:
```
<run>/log.txt          log degli step (con orari UTC)
<run>/result.txt       "ok" oppure "fallito: ..."
<run>/work/            copia di lavoro
<run>/artifacts/       artefatti raccolti
<run>/manifest.sha256  righe "<sha256 esadecimale>  <percorso relativo>", ordinate per percorso
```
`cantiere verify <run>` ricalcola gli hash di `artifacts/` e confronta con il manifest (0 integra, 1 anomalie).

## Qualità
`cantiere quality [<cartella>] [--json]` analizza file `.java .js .ts .c .cpp .h .cs .go .rs .kt .php .swift` (commenti `//` e `/* */`) e `.py .sh .ps1 .rb` (commenti `#`), saltando `.git .cantiere out node_modules build target`.
- **Righe**: totali, di codice, di commento (solo righe intere), vuote. I commenti a fine riga contano come codice.
- **Complessità approssimata**: per file `1 + occorrenze` di `if for while case catch elif except && || ?` nelle righe di codice. Non è un parser: conta anche parole dentro stringhe.
- **Duplicazioni**: finestre di 6 righe di codice consecutive (spazi ai bordi ignorati, almeno 60 caratteri) presenti in 2 o più posizioni, anche nello stesso file; `duplicated` conta le righe di codice coperte da almeno una finestra. Percentuale = duplicate / righe di codice.

JSON: `{"files":[{"path","lines","code","comment","blank","complexity","duplicated"}],"total":{...,"duplicationPercent"}}`.

## Architettura
Pacchetto `cantiere`: `Pipeline` (formato), `Runner` (esecuzione e verifica), `Sha256`, `Quality`, `Main` (CLI). Solo JDK standard, nessuna libreria di terzi. Dettagli in `docs/architettura.md`.

## Stack
Java 25 LTS (Temurin 25.0.5), `javac` e `jar`, script `build.sh` e `build.ps1`. Test con harness nostro (`src/test/java/cantiere/Tests.java`). CI: GitHub Actions (azioni fissate per SHA), transitoria.

## Limiti noti
- Isolamento solo per cartella e ambiente; nessun utente dedicato, container, limite di memoria/CPU o rete.
- Un solo esecutore locale, nessuna coda né avvio automatico.
- Hash non firmati. Nessuna cache, nessun segreto di pipeline.
- Step in sequenza; niente job paralleli, matrici, condizioni.
- Metriche approssimate; nessuna soglia, storico o cruscotto.
- Il timeout termina anche i discendenti, ma un processo che si stacca esplicitamente può sfuggire.

## Roadmap verso il README
1. Soglie di qualità per progetto e cartella con codice d'uscita, e storico delle metriche.
2. Esecutori con utente dedicato e limiti di risorse (cgroups su Linux, job objects su Windows), esecutori remoti.
3. Cache per contenuto e build riproducibili verificate (doppia esecuzione e confronto degli hash).
4. Firma degli artefatti con la crittografia nostra; segreti cifrati e oscurati nei log.
5. Avvio da Trama, coda d'integrazione, esito verso Vaglio; controllo Sentinella obbligatorio.
6. Altri analizzatori: codice morto, convenzioni, copertura, regressioni di prestazioni.
7. Test di gioco automatici, interfaccia web e cruscotto.
