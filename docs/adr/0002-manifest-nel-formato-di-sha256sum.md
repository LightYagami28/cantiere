# ADR 0002: Manifest nel formato di sha256sum

- Stato: accettata
- Data: 2026-10-31

## Contesto
Gli artefatti devono essere verificabili anche senza Cantiere.

## Decisione
`manifest.sha256` come l'output di `sha256sum`; `verify` ricalcola e confronta.

## Conseguenze
Controllabile con strumenti di sistema; gli hash non sono ancora firmati.
