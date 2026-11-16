# ADR 0003: Solo JDK, nessuna libreria di terzi

- Stato: accettata
- Data: 2026-10-31

## Contesto
Cantiere esegue comandi dei progetti e deve avere una superficie minima.

## Decisione
Solo la libreria standard; JaCoCo solo in CI per misurare la copertura.

## Conseguenze
Nessuna catena di fornitura nel codice; funzioni come il parser vanno scritte in proprio.
