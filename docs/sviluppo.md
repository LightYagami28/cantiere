# Sviluppo

Requisiti: JDK 25 (`javac`, `jar`, `java` nel `PATH`). Nessun altro strumento.

```
./build.sh [build|test|all]      # Linux, macOS, Git Bash
./build.ps1 [build|test|all]     # Windows PowerShell
```
Produce `out/classes` e `out/cantiere.jar` e lancia `cantiere.Tests`. Compilazione con `-Xlint:all -Werror`.

## Test
Il nostro harness (`Tests.java`) registra i test con `test("nome", () -> ...)`, stampa `ok` o `FALLITO` e termina con codice 1 se qualcuno fallisce. Il test del timeout rilancia la stessa JVM (`cantiere.Tests sleep`) come processo figlio da uccidere.

## Convenzioni
Intestazione di copyright in ogni sorgente, commenti e messaggi in italiano, nessuna libreria di terzi. Rami di lavoro e PR; la CI deve essere verde prima dell'unione.
