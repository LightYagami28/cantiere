# Sicurezza

## Segnalazioni
Software proprietario di Light. Segnala le vulnerabilità in privato al titolare (maule2703@gmail.com), senza aprire issue pubbliche.

## Stato del nucleo 0.1.0
- Gli step sono comandi di shell scritti dall'autore della pipeline: **eseguire solo pipeline di cui ti fidi**. L'isolamento di 0.1.0 è per cartella e ambiente, non è una sandbox.
- Ambiente ripulito: ereditano solo `PATH`, `SystemRoot`, `COMSPEC`, `PATHEXT`, `JAVA_HOME`; `HOME`, `TEMP`, `TMP`, `TMPDIR`, `USERPROFILE` puntano a `work/.tmp`. Nessun altro segreto dell'host passa agli step.
- I percorsi degli artefatti assoluti o con `..` sono rifiutati dal lettore; in raccolta il percorso risolto deve restare dentro la cartella di lavoro.
- Un comando può comunque scrivere o leggere fuori dalla cartella di lavoro con percorsi assoluti: non c'è ancora utente dedicato, container o limite di memoria/CPU (roadmap in SPEC.md).
- Gli hash SHA-256 rilevano alterazioni accidentali del manifest e degli artefatti, non un attaccante che riscrive entrambi: la firma è in roadmap.
- I segreti delle pipeline non esistono ancora; non scrivere segreti in `run`, finirebbero nel log.
