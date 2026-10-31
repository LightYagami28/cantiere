# Changelog

## 0.1.0 - 2026-10-31
Primo nucleo funzionante.
- Formato pipeline `.cantiere` e relativo lettore con errori per riga.
- Esecutore locale: copia dei sorgenti in cartella di lavoro dedicata, ambiente ripulito, limiti di tempo per step e per pipeline, log.
- Artefatti copiati nella run con manifest SHA-256 e comando `verify`.
- Metriche di qualità: righe, complessità approssimata, duplicazioni (testo e JSON).
- CLI con `--help`, mini harness di test nostro, script `build.sh` e `build.ps1`.
- CI transitoria su GitHub Actions (solo Linux per contenere i minuti; Windows verificato in locale con build.ps1).
