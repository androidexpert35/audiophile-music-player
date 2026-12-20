# Dettagli audio · Liquid Glass

> **Superato.** Questo design non è più in uso: la sheet segue ora il layout Editorial in
> [`docs/design/audio-details-editorial/`](../audio-details-editorial/). Conservato solo come storico.

![Esempio USB con bit-perfect confermato](mockup.png)

## Brief per gli agenti

Ridisegna la bottom sheet di AudioTelemetryDialog nel package presentation/screen/player/components/telemetrydialog. Leggi AGENTS.md e docs/ai/presentation.md. Mantieni i mapper, le regole della telemetria e i dati espandibili esistenti. Il PNG illustra una singola sessione USB. Ricrea i componenti in Compose con stringhe localizzate.

- Usa lo sfondo sfocato della copertina, con fondo scuro di riserva. Riprendi LiquidGlassTokens. Concentra la rifrazione sul pannello principale e simula i dischi delle icone con un bordo e un gradiente leggero.
- Mostra lo stato dell’uscita e il formato effettivamente noto. Riserva sigillo e linea verde alla conferma bit-perfect. Per gli altri stati usa una linea neutra e il testo specifico del mapper. Se il formato finale è ignoto, indica esplicitamente lo stadio osservato, per esempio “Inviato ad Android”.
- Disegna l’onda come motivo decorativo statico, escluso da TalkBack. Non analizzare i campioni audio.
- Collega le fasi presenti nella sessione. Allinea i valori a destra per confrontare sorgente e uscita. Con testo grande sposta i valori sotto il nome. Mantieni la distinzione tra uscita motore, percorso Android e DAC USB.
- Conserva i dettagli file, hardware e diagnostica nel pannello espandibile. Mantieni visibili le informazioni specifiche DSD, inclusa la distinzione tra DSD nativo, DoP e conversione PCM quando applicabile.
- Verifica anche Bluetooth, uscita diretta senza conferma, verifica in corso, copertina assente e nomi DAC lunghi. Mantieni scorrimento, chiusura e aree di tocco di almeno 48 dp.
