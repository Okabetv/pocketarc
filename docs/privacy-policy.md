# Retrodex – Privacy Policy

_Last updated: 18 December 2026 (data deletion and retention)_ · [Italiano più sotto](#informativa-sulla-privacy-italiano)

Retrodex is a free, open-source app (GPL v3) for playing games made with
RPG Maker XP that you already own. It is developed by niohammer as a hobby
project. This page explains which data the app sends over the internet and why.

## In short

- No account, no ads, no analytics, no tracking.
- Your games, patches and saves stay on your phone. They are never uploaded.
- The app sends only anonymous technical error reports (you can turn them off),
  game titles to find cover art, and update checks.

## What the app sends

### 1. Error reports (optional)

When something goes wrong (a game that does not start, a failed import, a crash),
Retrodex sends a technical report so the problem can be fixed. A report contains:

- the error message and the last lines of the technical log;
- the name of the game folder, the game title and the name of the translation patch, if any;
- the versions of the app, of the update and of the game engine;
- the phone model (for example "OPPO CPH2659") and the Android version;
- a random installation ID, created by the app, that is not linked to you,
  your Google account or your phone's hardware identifiers.

Reports **never** contain your saves, game files, name, e-mail, contacts,
location or Google account. They are sent over an encrypted connection (HTTPS)
and stored in a database hosted by Supabase, which processes them on our behalf.
Only the developer can read them. Reports are used only to fix bugs and are
never sold or shared with anyone.

You can turn error reports off at any time in **Settings → Error reports**.

### 2. Cover art

To show a cover for your games, Retrodex sends the **game title** to our server,
which looks it up on [SteamGridDB](https://www.steamgriddb.com/) and returns the
pictures. Only the title is sent. You can also pick a cover from your phone instead.

### 3. App updates

Retrodex checks for small updates of the app (Expo EAS Update). The update server
receives the app version and the platform (Android), as with any app download.
The Google Play version is updated by Google Play.

As for any internet connection, the servers above see your IP address; it is not
stored together with error reports.

## Permissions

- **Internet**: error reports, cover art and updates.
- **Vibration**: feedback of the on-screen buttons.
- Games, patches and covers are chosen by you with Android's file picker; the app
  has no access to your other files.

## Children

Retrodex is not directed to children under 13 and does not knowingly collect
data from them.

## Deleting your data

Retrodex (on Google Play: "Retrodex: Retro RPG Player") has no accounts. The only
data kept on our side are the error reports described above.

- **Automatic deletion**: every error report is deleted automatically 90 days
  after it is received.
- **Stop sending reports**: turn off **Settings → Error reports** in the app.
  Nothing more is sent from that moment.
- **Ask to delete your reports now**: write to the developer e-mail shown on the
  Google Play page of Retrodex, with your phone model and the approximate date of
  the problem. All matching error reports are deleted within 30 days and we
  confirm by e-mail. No other data about you is kept, so nothing else is retained.

For any other question, write to the same e-mail or open an issue on
[GitHub](https://github.com/nelloascioneweb/retrodex/issues).

## Changes

If this policy changes, the new version will be published on this page with a
new date.

---

# Informativa sulla privacy (italiano)

_Ultimo aggiornamento: 18 dicembre 2026_

Retrodex è un'app gratuita e open source (GPL v3) per giocare ai giochi creati con
RPG Maker XP che possiedi già. È sviluppata da niohammer come progetto amatoriale.
Questa pagina spiega quali dati l'app invia su internet e perché.

## In breve

- Nessun account, nessuna pubblicità, nessuna analisi statistica, nessun tracciamento.
- Giochi, patch e salvataggi restano sul telefono e non vengono mai caricati.
- L'app invia solo rapporti di errore tecnici anonimi (disattivabili), i titoli
  dei giochi per cercare le copertine e i controlli degli aggiornamenti.

## Cosa invia l'app

### 1. Rapporti di errore (facoltativi)

Quando qualcosa va storto (un gioco che non parte, un'importazione fallita, una
chiusura improvvisa), Retrodex invia un rapporto tecnico per poter correggere il
problema. Contiene:

- il messaggio di errore e le ultime righe del log tecnico;
- il nome della cartella del gioco, il titolo del gioco e il nome dell'eventuale patch di traduzione;
- le versioni dell'app, dell'aggiornamento e del motore di gioco;
- il modello del telefono (per esempio "OPPO CPH2659") e la versione di Android;
- un codice di installazione casuale, creato dall'app, non collegato a te, al tuo
  account Google o agli identificativi del telefono.

I rapporti **non** contengono mai salvataggi, file dei giochi, nome, e-mail,
contatti, posizione o account Google. Viaggiano su connessione cifrata (HTTPS) e
sono conservati in un database ospitato da Supabase, che li tratta per nostro
conto. Solo lo sviluppatore può leggerli. Servono solo a correggere gli errori e
non vengono mai venduti né condivisi.

Puoi disattivarli in qualsiasi momento in **Impostazioni → Rapporti di errore**.

### 2. Copertine

Per mostrare la copertina dei giochi, Retrodex invia il **titolo del gioco** al
nostro server, che la cerca su [SteamGridDB](https://www.steamgriddb.com/) e
restituisce le immagini. Viene inviato solo il titolo. Puoi anche scegliere una
copertina dal telefono.

### 3. Aggiornamenti

Retrodex controlla i piccoli aggiornamenti dell'app (Expo EAS Update). Il server
riceve la versione dell'app e la piattaforma (Android), come per qualsiasi
download. La versione del Google Play si aggiorna tramite Google Play.

Come per ogni connessione a internet, i server vedono il tuo indirizzo IP, che non
viene salvato insieme ai rapporti di errore.

## Permessi

- **Internet**: rapporti di errore, copertine e aggiornamenti.
- **Vibrazione**: risposta dei tasti sullo schermo.
- Giochi, patch e copertine li scegli tu con il selettore file di Android; l'app
  non accede agli altri tuoi file.

## Minori

Retrodex non è rivolta ai minori di 13 anni e non raccoglie consapevolmente i loro dati.

## Cancellazione dei dati

Retrodex (sul Google Play: "Retrodex: Retro RPG Player") non ha account. Gli unici
dati conservati da noi sono i rapporti di errore descritti sopra.

- **Cancellazione automatica**: ogni rapporto di errore viene cancellato in
  automatico 90 giorni dopo essere stato ricevuto.
- **Smettere di inviare rapporti**: disattiva **Impostazioni → Rapporti di errore**
  nell'app. Da quel momento non viene più inviato nulla.
- **Chiedere di cancellare subito i tuoi rapporti**: scrivi all'e-mail dello
  sviluppatore indicata nella pagina Google Play di Retrodex, con il modello del
  telefono e la data approssimativa del problema. Tutti i rapporti corrispondenti
  vengono cancellati entro 30 giorni e te lo confermiamo per e-mail. Non
  conserviamo altri dati su di te, quindi non resta nient'altro.

Per qualsiasi altra domanda scrivi alla stessa e-mail oppure apri una
segnalazione su [GitHub](https://github.com/nelloascioneweb/retrodex/issues).

## Modifiche

Se questa informativa cambia, la nuova versione sarà pubblicata in questa pagina
con una nuova data.
