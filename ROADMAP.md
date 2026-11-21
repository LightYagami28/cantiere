# Roadmap

Stato: Cantiere è alla versione 0.1.0 (primo nucleo funzionante). La fonte di dettaglio è la sezione «Roadmap» di [SPEC.md](SPEC.md), riletta e confrontata con il codice il 2026-11-21; questo file ne è la vista corta.

Oggi l'isolamento è solo per cartella e ambiente: Cantiere **non** va usato per eseguire codice non fidato (SPEC.md, «Fuori ambito»).

## Completato

- Soglie di qualità (`Quality.Soglie`) e codice d'uscita 1 con `quality --max-code`, `--max-complexita`, `--max-duplicazione`: fatto il primo punto del piano; resta lo storico delle metriche.

## Prossimi passi, in ordine di priorità

1. Portare la copertura al 100% (oggi 89,0% delle righe secondo SPEC.md, misurata in locale con JaCoCo 0.8.16).
2. Storico delle metriche e soglie per singola cartella (le soglie globali con codice d'uscita sono già presenti).
3. Esecutori con utente dedicato e limiti di risorse (cgroups su Linux, job objects su Windows); esecutori remoti.
4. Cache per contenuto e build riproducibili verificate (doppia esecuzione e confronto degli hash).
5. Firma degli artefatti con la crittografia nostra; segreti cifrati e oscurati nei log.
6. Avvio da Trama, coda d'integrazione, esito verso Vaglio; controllo Sentinella obbligatorio.
7. Altri analizzatori (codice morto, convenzioni, copertura, regressioni di prestazioni), interfaccia web e cruscotto.

## Non previsto

Vedi la sezione «Fuori ambito» di [SPEC.md](SPEC.md). Le decisioni ancora aperte sono nella sezione «Decisioni aperte per il proprietario» dello stesso file.

## Come proporre una voce

Apri una discussione nella categoria Ideas ([Discussions](https://github.com/LightYagami28/cantiere/discussions)); le voci accettate ricevono l'etichetta `roadmap`.

## Verifica 2026-11-21

Rianalisi completata: `./build.ps1 test` con JDK 25 e `-Xlint:all -Werror`
(26 test superati, 0 falliti, 0 warning). Nessuna soppressione presente nei sorgenti.