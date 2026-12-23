# Cantiere
![License](https://img.shields.io/github/license/LightYagami28/cantiere) ![Stars](https://img.shields.io/github/stars/LightYagami28/cantiere) ![Versione](https://img.shields.io/badge/versione-0.1.0-blue)

Sistema proprietario di **integrazione continua e qualità del codice** di Light:
sostituisce GitHub Actions e SonarQube Cloud. Codice tutto nostro (solo JDK), per Windows,
Linux e macOS. Prodotto indipendente al servizio di tutti i progetti.

**Stato: nucleo 0.1.0 funzionante.** Disponibile oggi: formato pipeline nostro, esecutore
locale isolato in cartella con limiti di tempo e log, artefatti con hash SHA-256 e
verifica, prime metriche di qualità (righe, complessità approssimata, duplicazioni).
Tutto il resto di questo documento è roadmap: vedi `SPEC.md`.

## Requisiti
JDK 25 (Temurin 25.0.5 LTS provato). Nessuna libreria di terzi, nessun Gradle/Maven.

## Costruzione e test
```
./build.sh          # Linux, macOS, Git Bash
./build.ps1         # Windows
./build.ps1 build   # solo compilazione
./build.ps1 test    # compilazione e test
```
Compila in `out/classes`, crea `out/cantiere.jar` e lancia i test.

## Uso
```
java -jar out/cantiere.jar --help
java -jar out/cantiere.jar run examples/ci.cantiere [--dir <sorgenti>] [--out <cartella>]
java -jar out/cantiere.jar verify .cantiere/runs/<run>
java -jar out/cantiere.jar quality src [--json]
```
Pipeline di esempio (`examples/ci.cantiere`):
```
pipeline cantiere-ci
timeout 600
step compila
  timeout 300
  run javac --release 25 -d out/classes src/main/java/cantiere/*.java
artifact out/classes/cantiere/Main.class
```
Ogni esecuzione crea una cartella con `log.txt`, `result.txt`, `work/`, `artifacts/` e
`manifest.sha256`. Codici d'uscita: 0 ok, 1 fallimento, 2 uso errato.

## Configurazione
Nessuna variabile d'ambiente: tutto passa dalla riga di comando e dal file pipeline.

## Documentazione
`SPEC.md` (formati, CLI, sicurezza, limiti, roadmap), `docs/architettura.md`,
`docs/sviluppo.md`, `SECURITY.md`, `CHANGELOG.md`.

## Visione (roadmap)
### Integrazione continua (al posto di GitHub Actions)
- Pipeline versionate in Trama insieme al codice.
- Esecutori su PC, Proxmox e macchine Windows/Linux/macOS, con utenti dedicati e limiti di risorse.
- Build ermetiche e riproducibili; cache per contenuto; artefatti firmati.
- Avvio da Trama, da orario o a mano; test di gioco automatici; segreti cifrati.

### Qualità del codice (al posto di SonarQube Cloud)
- Codice morto, convenzioni, manutenibilità, copertura, regressioni di prestazioni.
- Soglie di qualità per progetto e per cartella; storico, tendenze e cruscotto.
- Risultati in Vaglio durante la revisione.

### Collegamenti
Trama (eventi e coda d'integrazione), Vaglio (revisione), Sentinella (controllo di
sicurezza obbligatorio), Bastione (prove di build riproducibili).

## Altri documenti
[ROADMAP.md](ROADMAP.md), [FAQ.md](FAQ.md), [ARCHITECTURE.md](ARCHITECTURE.md), [TROUBLESHOOTING.md](TROUBLESHOOTING.md), [GLOSSARY.md](GLOSSARY.md), [docs/adr/](docs/adr/README.md), [SUPPORT.md](SUPPORT.md), [AUTHORS.md](AUTHORS.md), [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Con `make` (vedi `Makefile`) si richiamano gli stessi script di build e test.

## Contribuire

Vedi [CONTRIBUTING.md](CONTRIBUTING.md) e il [codice di comportamento](CODE_OF_CONDUCT.md): branch dedicato, commit firmati GPG, build e test verdi prima della pull request.

## Sicurezza

Per una vulnerabilità non aprire una issue pubblica: segui [SECURITY.md](SECURITY.md).

## Licenza
Proprietaria, tutti i diritti riservati a Light. Vedi `LICENSE`.

[Indice documentazione](docs/README.md).
