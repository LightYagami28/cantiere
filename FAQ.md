# Domande frequenti

### Cantiere sostituisce già GitHub Actions e SonarQube Cloud?
No: è un nucleo. Esegue una pipeline locale e calcola metriche approssimate. Sostituire quei servizi è fuori ambito per ora (SPEC.md); il repository usa ancora GitHub Actions e SonarQube Cloud.

### Come scrivo una pipeline?
Un file di testo con `pipeline <nome>`, `step <nome>`, `run <comando>`, `timeout <secondi>`, `artifact <percorso>`. Esempio funzionante: `examples/ci.cantiere`; formato completo in SPEC.md.

### Posso eseguire codice di altri?
No. L'isolamento è una cartella di lavoro con ambiente ripulito e limiti di tempo: niente utente dedicato, container, limiti di memoria o di rete.

### Dove trovo l'esito di una esecuzione?
In `.cantiere/runs/<AAAAMMGG-HHMMSS-mmm>/` (o in `--out`): `log.txt`, `result.txt`, `work/`, `artifacts/`, `manifest.sha256`.

### Come controllo che un artefatto non sia cambiato?
`java -jar out/cantiere.jar verify <cartella-run>` ricalcola gli SHA-256 e li confronta col manifest (formato di `sha256sum`). Esce 0 se integro, 1 se ci sono anomalie.

### Le metriche di qualità sono precise?
No, sono approssimate: la complessità conta le occorrenze di `if for while case catch elif except && || ?`, le duplicazioni sono finestre di 6 righe di codice (almeno 60 caratteri).

### Funziona su Windows?
Sì: gli step girano con `cmd.exe` su Windows e `sh` altrove. La CI prova solo Linux; Windows si verifica in locale con `build.ps1`.

Non trovi la risposta? Vedi [TROUBLESHOOTING.md](TROUBLESHOOTING.md) per gli errori e le [Discussions](https://github.com/LightYagami28/cantiere/discussions) per il resto.
