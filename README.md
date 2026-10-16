# Cantiere

Sistema proprietario di **integrazione continua e qualità del codice** di Light:
sostituisce GitHub Actions e SonarQube Cloud. Codice tutto nostro, per Windows, Linux
e macOS. Prodotto indipendente al servizio di tutti i progetti.

Stato: progetto. Nessun codice ancora.

## Integrazione continua (al posto di GitHub Actions)
- **Pipeline** descritte in un formato nostro, versionate in Trama insieme al codice.
- **Esecutori** sul PC di Light, sul Proxmox e su macchine Windows/Linux/macOS, con
  isolamento (cartelle e utenti dedicati, limiti di risorse).
- **Build ermetiche e riproducibili**: stessi ingressi → stesso risultato, verificato.
- **Cache** condivisa per contenuto (immutabile, come Trama).
- **Artefatti firmati** e rilasci collegati alla distribuzione delle mod.
- **Avvio** da Trama (nuove modifiche, coda d'integrazione), da orario o a mano.
- **Test di gioco automatici**: server e client Minecraft avviati, screenshot
  confrontati, prestazioni misurate.
- **Segreti delle pipeline** cifrati con la crittografia nostra, mai nei log.

## Qualità del codice (al posto di SonarQube Cloud)
- Analizzatori nostri: complessità, duplicazioni, codice morto, convenzioni,
  manutenibilità, copertura dei test, regressioni di prestazioni.
- **Soglie di qualità** per progetto e per cartella: una modifica che peggiora oltre
  la soglia non entra.
- Storico delle metriche, tendenze e cruscotto.
- Risultati mostrati in Vaglio durante la revisione.

## Collegamenti
- **Trama**: riceve gli eventi e comunica l'esito alla coda d'integrazione.
- **Vaglio**: mostra test, qualità e prestazioni nella revisione.
- **Sentinella**: controllo di sicurezza obbligatorio in ogni pipeline.
- **Bastione**: prove di build riproducibili, test e rilasci per la conformità.

## Moduli previsti
`cantiere-pipeline` (formato e motore), `cantiere-esecutori`, `cantiere-cache`,
`cantiere-artefatti`, `cantiere-qualita`, `cantiere-test-gioco`, `cantiere-segreti`,
`cantiere-web`, `cantiere-cli`.

Licenza: proprietaria, tutti i diritti riservati a Light.
