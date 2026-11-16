# ADR 0001: Formato pipeline a righe

- Stato: accettata
- Data: 2026-10-31

## Contesto
Il JDK non ha parser YAML o JSON e una libreria di terzi è esclusa.

## Decisione
Formato di testo `chiave valore`, una direttiva per riga, `#` commento; errori con numero di riga.

## Conseguenze
Leggibile e privo di ambiguità, ma senza condizioni né job paralleli (limite noto).
