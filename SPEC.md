# SPEC: Cantiere (nucleo v0.1.0)

## Obiettivo

Il nucleo di Cantiere è finito quando una CLI senza dipendenze di terzi esegue
localmente una pipeline in una copia isolata dei sorgenti, con limiti di tempo,
log e artefatti verificabili con hash SHA-256, e calcola le metriche base di
qualità (righe, complessità approssimata, duplicazioni), con coverage 100%,
SonarCloud A/A/A e zero avvisi in compilazione e test. Esecutori isolati, cache,
firma, avvio da Trama e cruscotto sono nella roadmap.

## Stato attuale verificato

Letto dai file e provato il 2026-11-11, ramo `main`. Software proprietario
(`LICENSE`), solo JDK.

| Funzione | Classe | Sorgente |
| --- | --- | --- |
| Formato pipeline `.cantiere` e lettore | `Pipeline` | `src/main/java/cantiere/Pipeline.java` |
| Esecuzione, artefatti, verifica | `Runner` | `Runner.java` |
| Hash SHA-256 | `Sha256` | `Sha256.java` |
| Metriche di qualità | `Quality` | `Quality.java` |
| CLI (`run`, `verify`, `quality`) | `Main` | `Main.java` |
| Test con harness proprio | `Tests` | `src/test/java/cantiere/Tests.java` |
| Pipeline di esempio | - | `examples/ci.cantiere` |

Versioni lette dai file:

| Componente | Versione | File |
| --- | --- | --- |
| Java | 25 LTS (`--release 25`, Temurin in CI) | `build.sh`, workflow |
| actions/checkout | v7.0.1 (SHA) | `ci.yml`, `sonarcloud.yml` |
| actions/setup-java | v6.2.0 (SHA) | `ci.yml`, `sonarcloud.yml` |
| SonarSource/sonarqube-scan-action | v8.4.1 (SHA) | `sonarcloud.yml` |
| JaCoCo (solo in CI, scaricato da Maven Central) | 0.8.13 (ultima: 0.8.16) | `sonarcloud.yml` |

Esito del 2026-11-11 con JDK 25.0.5: `./build.sh` compila con `-Xlint:all
-Werror` e riporta «14 passati, 0 falliti». Il codice conta 709 righe tra
`src/main` e `src/test`. Coverage misurata in locale con JaCoCo 0.8.16 sui 14
test: righe 89,0% (251 su 282), rami 75,4% (150 su 199), istruzioni 86,0% (1746
su 2030). Il 100% richiesto non è raggiunto.

CI: `ci.yml` (matrice con il solo `ubuntu-latest`; il passo Windows esiste ma la
matrice non lo usa) e `sonarcloud.yml` (compilazione, test con agente JaCoCo,
report XML `out/jacoco.xml`, scansione Sonar solo con `SONAR_TOKEN`).

Incongruenze trovate:

- JaCoCo in CI è alla 0.8.13, l'ultima è la 0.8.16.
- JaCoCo è scaricato in CI da Maven Central: è uno strumento di misura che non
  entra nel codice, ma è una dipendenza di terzi da confermare con il
  proprietario (vedi decisioni aperte).

## Architettura

Pacchetto `cantiere`, solo JDK. Dipendenze: `Main -> Pipeline, Runner, Quality`;
`Runner -> Pipeline, Sha256`. Dettagli in
[docs/architettura.md](docs/architettura.md).

### Formato pipeline (`.cantiere`)

Testo UTF-8, una direttiva per riga (`chiave valore`); `#` a inizio riga è
commento.

| Direttiva | Significato |
| --- | --- |
| `pipeline <nome>` | obbligatoria |
| `timeout <secondi>` | prima di uno `step`: limite dell'intera pipeline (predefinito 600); dopo uno `step`: limite dello step |
| `step <nome>` | apre uno step, in ordine; il primo che fallisce ferma la pipeline |
| `run <comando>` | comando dello step (uno solo), eseguito da `cmd.exe` su Windows e da `sh` altrove |
| `artifact <percorso>` | file o cartella relativi alla cartella di lavoro, conservati dopo il successo |

Errori (direttiva sconosciuta, valore mancante, `run` fuori o doppio, timeout
non intero o minore o uguale a 0, artefatto assoluto o con `..`, nessuno step)
interrompono con `riga N: ...`.

### Esecuzione

`cantiere run <pipeline> [--dir <sorgenti>] [--out <cartella>]`: crea
`<out>/<AAAAMMGG-HHMMSS-mmm>/` (predefinito `.cantiere/runs`), copia `--dir` in
`work/` escludendo `.git`, `.cantiere` e `out`, esegue gli step con ambiente
ripulito e log in `log.txt`, termina processo e discendenti allo scadere del
limite, copia gli artefatti in `artifacts/` e scrive `manifest.sha256` e
`result.txt`. Codici d'uscita: 0 ok, 1 fallita, 2 uso errato. `cantiere verify
<run>` ricalcola gli hash degli artefatti (0 integra, 1 anomalie).

### Qualità

`cantiere quality [<cartella>] [--json]`: righe (totali, codice, commento,
vuote), complessità approssimata per file (1 più le occorrenze di `if for while
case catch elif except && || ?`), duplicazioni su finestre di 6 righe di codice
(almeno 60 caratteri). Salta `.git .cantiere out node_modules build target`.

## Requisiti funzionali

1. Il lettore accetta le direttive valide e rifiuta le altre con `riga N: ...`.
   Accettazione: i test del formato in `Tests.java` passano.
2. Le pipeline girano in copia di lavoro e i sorgenti originali non cambiano.
   Accettazione: il test end-to-end `cli: run e verify` passa.
3. Il limite di tempo termina lo step e i discendenti. Accettazione: il test del
   timeout passa.
4. Gli artefatti hanno un manifest SHA-256 verificabile. Accettazione: `verify`
   dà 0 su una run integra e 1 se un artefatto è alterato (test).
5. Le metriche di qualità sono calcolate e disponibili in JSON. Accettazione: i
   test di `quality` passano.
6. Coverage 100%. Accettazione: JaCoCo sui test riporta 100% di righe e rami
   (oggi 89,0% e 75,4%).

## Requisiti non funzionali

- Sicurezza: ambiente dei processi ripulito (vedi `SECURITY.md`); artefatti
  senza `..` né percorsi assoluti; azioni di CI fissate per SHA. Segnalazioni:
  `SECURITY.md`.
- Prestazioni: limiti di tempo per pipeline e step; misure su progetti grandi da
  fare (da confermare).
- Accessibilità: non applicabile (CLI).
- Privacy: nessun dato personale; i log possono contenere ciò che stampano i
  comandi.
- Qualità: coverage 100%, SonarCloud A/A/A con hotspot A, zero avvisi
  (`-Xlint:all -Werror`), nessuna libreria di terzi nel codice, JDK all'ultima
  LTS.

## Limiti noti

- Isolamento solo per cartella e ambiente: nessun utente dedicato, container,
  limite di memoria o CPU, né di rete.
- Un solo esecutore locale, nessuna coda né avvio automatico; step in sequenza,
  niente job paralleli o condizioni.
- Hash non firmati; nessuna cache né segreti di pipeline.
- Metriche approssimate; nessuna soglia, storico o cruscotto.
- Il timeout termina anche i discendenti, ma un processo che si stacca
  esplicitamente può sfuggire.

## Roadmap

1. Portare la coverage al 100% (oggi 89,0% di righe) e aggiornare JaCoCo in CI
   alla 0.8.16.
2. Soglie di qualità per progetto e cartella con codice d'uscita; storico delle
   metriche.
3. Esecutori con utente dedicato e limiti di risorse (cgroups su Linux, job
   objects su Windows); esecutori remoti.
4. Cache per contenuto e build riproducibili verificate (doppia esecuzione e
   confronto degli hash).
5. Firma degli artefatti con la crittografia nostra; segreti cifrati e oscurati
   nei log.
6. Avvio da Trama, coda d'integrazione, esito verso Vaglio; controllo Sentinella
   obbligatorio.
7. Altri analizzatori (codice morto, convenzioni, copertura, regressioni di
   prestazioni), interfaccia web e cruscotto.

## Fuori ambito

- Sostituire subito GitHub Actions e SonarQube Cloud per tutti i progetti.
- Librerie di terzi nel nucleo.
- Esecuzione di codice non fidato senza un isolamento reale (oggi assente).

## Decisioni aperte per il proprietario

- Accettare JaCoCo come strumento di misura solo in CI, oppure costruire una
  misura nostra (la regola è «solo JDK» per il codice).
- Matrice di CI con Windows e macOS (oggi solo Linux).
- Ordine di sviluppo di isolamento, cache e firma.

## Come verificare

```bash
./build.sh                 # compila con -Xlint:all -Werror e lancia i 14 test
java -jar out/cantiere.jar run examples/ci.cantiere
java -jar out/cantiere.jar verify .cantiere/runs/<run>
java -jar out/cantiere.jar quality src --json
```

Su Windows: `build.ps1`. Coverage: eseguire i test con l'agente JaCoCo, come in
`.github/workflows/sonarcloud.yml`.
