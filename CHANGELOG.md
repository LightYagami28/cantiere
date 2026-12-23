# Changelog

Tutte le modifiche rilevanti sono qui, nel formato di [Keep a Changelog](https://keepachangelog.com/it-IT/1.1.0/).

## [Non rilasciato]

### Aggiunto
- Modello di issue per richieste di funzionalità in `.github/ISSUE_TEMPLATE/`.
- Analisi SonarQube Cloud in CI con copertura JaCoCo 0.8.16 (checksum verificato).
- File di progetto: ROADMAP, FAQ, ARCHITECTURE, TROUBLESHOOTING, GLOSSARY, ADR, AUTHORS, ACKNOWLEDGMENTS, CITATION.cff, THIRD_PARTY_NOTICES, VERSION, Makefile, dev container, modelli per le Discussions, etichette e loro sincronizzazione.

### Modificato
- README: badge della versione e sezioni per contribuire e per la sicurezza.
- SPEC aggiornata e verificabile contro il codice (2026-11-11).
- Dependabot: controllo settimanale, massimo 5 PR aperte, cooldown di 7 giorni.

### Corretto
- Dopo il timeout o l'interruzione si attende l'uscita dei processi uccisi, così il log torna libero.
- L'interruzione di uno step chiude anche i processi figli; comando, script e ambiente per sistema operativo sono collaudabili.
- Test estesi a runner, timeout e interruzione, qualità, riga di comando.

## 0.1.0 - 2026-10-31
Primo nucleo funzionante.
- Formato pipeline `.cantiere` e relativo lettore con errori per riga.
- Esecutore locale: copia dei sorgenti in cartella di lavoro dedicata, ambiente ripulito, limiti di tempo per step e per pipeline, log.
- Artefatti copiati nella run con manifest SHA-256 e comando `verify`.
- Metriche di qualità: righe, complessità approssimata, duplicazioni (testo e JSON).
- CLI con `--help`, mini harness di test nostro, script `build.sh` e `build.ps1`.
- CI transitoria su GitHub Actions (solo Linux per contenere i minuti; Windows verificato in locale con build.ps1).
