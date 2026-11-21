# Sicurezza

[![Telegram: @LightYagami28](https://img.shields.io/badge/Telegram-%40LightYagami28-2AABEE?logo=telegram&logoColor=white)](https://t.me/lightyagami28)

## Segnalazioni
Software proprietario di Light. Segnala le vulnerabilità in privato al titolare ([@LightYagami28](https://t.me/lightyagami28) o [developer@lightyagami.dev](mailto:developer@lightyagami.dev)), senza aprire issue pubbliche.

## Stato del nucleo 0.1.0
- Gli step sono comandi di shell scritti dall'autore della pipeline: **eseguire solo pipeline di cui ti fidi**. L'isolamento di 0.1.0 è per cartella e ambiente, non è una sandbox.
- Ambiente ripulito: ereditano solo `PATH`, `SystemRoot`, `COMSPEC`, `PATHEXT`, `JAVA_HOME`; `HOME`, `TEMP`, `TMP`, `TMPDIR`, `USERPROFILE` puntano a `work/.tmp`. Nessun altro segreto dell'host passa agli step.
- I percorsi degli artefatti assoluti o con `..` sono rifiutati dal lettore; in raccolta il percorso risolto deve restare dentro la cartella di lavoro.
- Un comando può comunque scrivere o leggere fuori dalla cartella di lavoro con percorsi assoluti: non c'è ancora utente dedicato, container o limite di memoria/CPU (roadmap in SPEC.md).
- Gli hash SHA-256 rilevano alterazioni accidentali del manifest e degli artefatti, non un attaccante che riscrive entrambi: la firma è in roadmap.
- I segreti delle pipeline non esistono ancora; non scrivere segreti in `run`, finirebbero nel log.

## Checklist applicate (2026-11-21)

Data: 2026-11-21. Protocollo: `Sistema riscrittura completa` (riscrittura completa ma non integrale, API e comportamento preservati; HTTPS obbligatorio; OWASP Top 10 2025; NIST CSF 2.0 / SSDF SP 800-218; PR atomiche). Stack: Java 25 LTS, solo JDK, esecutore CI locale senza rete e senza dipendenze di terzi.

### Checklist esaminate

| Checklist | Esito |
|---|---|
| `Checklist sicurezza Java e Kotlin.md` | applicata — dettaglio sotto |
| `Checklist sicurezza database.md` | non applicabile: nessun DBMS, SQL o credenziali DB; gli artefatti sono file con manifest SHA-256 |
| `Checklist sicurezza codice siti web.md` | non applicabile: nessun server HTTP, endpoint, cookie, CORS o CSRF |
| `Checklist sicurezza codice C#.md`, `... codice Go.md`, `... libreria PHP.md`, `... Python.md`, `... TypeScript e JavaScript.md`, `... Rust.md`, `... Lua.md`, `... C e C++.md` | non applicabile: nessun codice in queste lingue |
| `Checklist sicurezza PowerShell.md` | applicabile a `build.ps1`: `$ErrorActionPreference = 'Stop'`, argomenti separati, nessun `Invoke-Expression`, nessun segreto |
| `Checklist sicurezza Shell e Bash.md` | applicabile a `build.sh`: `set -Eeuo pipefail`, percorso risolto, argomenti separati, nessun `eval`/`source` |
| `Checklist sicurezza CI CD e container.md` | non applicabile al codice: workflow CI rimossi dai repo privati su richiesta, nessun container; Cantiere è esso stesso il controllo di build locale |
| `security_rules_max.txt` | applicata — regole A–G |

### Dettaglio — Java e Kotlin

**1. Build e dipendenze.** JDK 25 LTS con `--release 25`; zero dipendenze di terzi, quindi lockfile/SBOM/dependency-check non applicabili. SAST: `javac -Xlint:all -Werror`. SpotBugs/Checkstyle non applicabili (zero librerie). Nessuna soppressione.

**2. Validazione e injection.** Pipeline testuale con direttive chiuse, valori obbligatori, timeout interi positivi e percorsi artefatto relativi verificati (`Pipeline.parse`; rifiuto di assoluti e `..`). In raccolta il percorso risolto deve restare dentro la cartella di lavoro (`Runner.collect`). Nessun JSON/XML. SQL parametrizzato, colonne dinamiche e deserializzazione: non applicabili — nessun database e nessun `ObjectInputStream`.

**3. Autenticazione e autorizzazione.** Spring Security, ruoli, BCrypt, MFA, sessioni, CSRF/CORS: non applicabili — strumento locale monoutente senza endpoint. I segreti non sono ancora supportati nelle pipeline e non vanno scritti nei comandi (finirebbero nel log): limite noto in `SPEC.md`.

**4. Crittografia, log e risorse.** SHA-256 (`Sha256`) per il manifest degli artefatti; nessun MD5/SHA-1. `ProcessBuilder` con argomenti separati, ambiente ripulito (`Runner.sanitize`) e timeout con `waitFor`; nessun `Runtime.exec`. Log su file con redirect esplicito; nessun segreto nei log. `try-with-resources` per stream.

**5. JVM e container.** JDK 25 LTS; JMX/debug non attivi. Container non applicabile (esecutore locale; isolamento per cartella e ambiente, non per utente/risorse — limite documentato). Test: 26 prove, inclusi casi negativi, I/O e uso errato; zero test saltati.

**Nota A06/A08 — esecuzione comandi.** Gli step `run` della pipeline sono comandi di shell scritti dall'autore della pipeline ed eseguiti come script in cartella isolata. Non sono input utente interpolati in una riga di comando: lo script è un file e `ProcessBuilder` riceve argomenti separati. È un confine di fiducia esplicito ("eseguire solo pipeline di cui ti fidi"), documentato in `SPEC.md`: non è una sandbox e non riceve credenziali dell'host.

### Regole trasversali obbligatorie

- **HTTPS:** nessun URL di rete nel codice; zero `http://` nei sorgenti e nelle configurazioni. Nessun redirect o callback.
- **OWASP Top 10 2025:** A01/A02/A03/A07 non applicabili (locale, zero dipendenze, zero auth); A04 coperto da SHA-256; A05 coperto da validazione direttive e percorsi; A06 coperto da ambiente ripulito, timeout e confine di fiducia documentato; A08 coperto da verifica manifest; A09 coperto da log senza segreti; A10 coperto da fail-closed e codici d'uscita espliciti.
- **OWASP LLM Top 10 2025:** non applicabile — nessun LLM/GenAI/RAG.
- **NIST CSF 2.0 / SSDF:** threat model e limiti in `SPEC.md`, build riproducibile con JDK pinnato.
- **ZERO errori, warning, soppressioni:** build con `-Xlint:all -Werror`; nessuna direttiva di soppressione.
- **Commit atomici:** firmati GPG come Light Yagami, senza tracce di AI; workflow non aggiunti.

### Approfondimento avanzato

Voci di processo (threat modeling, ASVS, Cheat Sheet, Secure SDLC, gestione segreti, SBOM, firma artifact, CI rafforzato, incident response, backup, conformità, matrice di test, prerilascio): applicabili come procedure al progetto, non come codice. Stato e limiti in `SPEC.md`. La firma degli artefatti è in roadmap: gli hash SHA-256 rilevano alterazioni accidentali, non un attaccante che riscrive manifest e artefatti.

### Verifica (2026-11-21)

Comando: `powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 test` (javac 25.0.5, `--release 25 -Xlint:all -Werror`).
Esito: `26 passati, 0 falliti`; `EXIT=0`. Warning: 0. Soppressioni: 0.
Comando aggiuntivo: `bash -n build.sh` → `BASH_N_EXIT=0`. `bash build.sh test` non verificato in questo ambiente (bash WSL: solo `javac.exe`); verifica ufficiale via `build.ps1`.
