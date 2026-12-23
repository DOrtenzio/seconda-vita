# Seconda Vita

**A calm, personal recipe book for planning meals and cooking with confidence. Because apparently even cooking deserves a decent app.**

Seconda Vita is an Android app for collecting recipes, planning weekly meals, and turning them into a shopping list without having to negotiate with twelve different apps, three notebooks, and a suspiciously greasy piece of paper.

It started with a column published on [moneoo.top](https://moneoo.top) and eventually became an actual application. Not another Figma prototype waiting for someone to discover that buttons need to do things.

The idea is simple: build something useful, make it work, and don't spend six months discussing the philosophical implications of a rounded card.
<p align="center">
  <img width="500" height="500" alt="Blue Handdrawn Vintage Aesthetic Creative Studio Logo" src="https://github.com/user-attachments/assets/06ed59f6-2d9f-489b-810a-629fda91dc68" />
</p>
---

## English

### What it does

- Keep recipes, ingredients, preparation steps, tags, and photos together.
- Search and sort your recipe collection. Revolutionary stuff.
- Scale ingredient quantities by serving size, so dinner for six doesn't accidentally become dinner for a small village.
- Organize recipes into a weekly lunch and dinner plan.
- Build a shopping list from your plan, with manual additions and check-off items.
- Follow cooking steps with optional text-to-speech and voice controls. Spoken ingredient quantities automatically scale to the selected serving count.
- Import recipes from a web page: browse inside the app, tap **Save offline**, review and edit the parsed ingredients and steps in a scrollable sheet, then save the recipe for offline use.
- Import shared recipe links directly from other apps, with Schema.org JSON-LD extraction before the text-based fallback.
- Start with 25 Italian recipes, including ingredients and instructions in English.
- Open the in-app recipe browser from the home navigation with one tap.
- Export and restore recipe-book backups as ZIP files.
- Choose light, dark, or system appearance.
- Open Wi-Fi and mobile-data settings from a dedicated in-app screen.
- Ask the built-in assistant for recipe and shopping-list suggestions, locally or through a compatible chat-completions API.

### About the graphics

<p align="center">
  <img width="432" height="576" alt="image" src="https://github.com/user-attachments/assets/b0ad0125-fcad-43a0-9d48-34ced9cc8823" />
</p>

Yes, the graphics are AI-generated.

And?

I genuinely don't understand why this should be a controversial topic.

I'm a developer, not someone trying to win an imaginary award for the most aesthetically pleasing XML layout.

I have a social life. I have other things to do. I don't spend my evenings getting sexually excited over perfectly aligned CSS grids, XML constraints, 24px margins or another unnecessarily complicated design system.

If AI can help me get a decent-looking interface without spending three weeks moving buttons two pixels to the left, I'll happily use it.

My priorities are pretty straightforward:

- Does the app work?
- Is it useful?
- Is the code maintainable?
- Does it solve an actual problem?

If the answer is yes, I'm happy.

If you think the graphics could be better, congratulations: you're welcome to improve them. The source code is right here.

This is an open-source recipe app, not an application to get accepted into a graphic design cult.

### Built with

- Kotlin
- Android Views and View Binding
- Material Components for Android (Material 3)
- AndroidX libraries
- Jsoup (HTML parsing for recipe import)
- Android WebView (in-app browser)

No army of frontend developers was harmed during development. Mostly just me, Gradle, and the occasional existential crisis.

### Requirements

- JDK 17
- Android SDK 34
- Android Gradle Plugin 8.2.2 (downloaded by Gradle)

### Build

Clone the repository, then build the debug APK with the Gradle wrapper:

```bash
git clone https://github.com/DOrtenzio/seconda-vita.git
cd seconda-vita
./gradlew :app:assembleDebug
```

The APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Open the project in Android Studio to install it on a device or emulator. The app supports Android 9 (API 28) and later.

Yes, you can build it yourself. That's the beautiful thing about having the source code available.

### Optional AI assistant

The app works without an API key using its local assistant.

To enable AI replies, open **Assistant → More options** and enter an API key, a compatible chat-completions endpoint, and a model. The default endpoint and model are configured for Groq.

Keep API keys private. They are entered on the device and should never be committed to this repository.

The AI is optional. The application is still perfectly capable of helping you decide what to cook without asking a language model for permission to boil pasta.

### Data and privacy

Recipes, photos, shopping-list items, meal plans, and chat history are stored locally by the app.

Recipe import and AI features require an internet connection. When AI is enabled, prompts and the relevant recipe, meal-plan, and shopping-list context are sent to the configured endpoint.

Use the in-app backup screen to export or restore your recipes.

Your recipes belong to you. Your questionable food combinations too. I'm not here to judge.

### Optional kiosk setup

The app only blocks the system pull-down when Android has explicitly provisioned it as the device owner.

This is intended for a dedicated, managed device; ordinary installations leave the system panel untouched. The network screen remains available in the app and temporarily restores system UI access before opening Android's Wi-Fi or data-usage settings.

Device-owner provisioning requires a fresh or factory-reset device with no accounts or other device owner configured.

After installing the app, provision it from a development computer:

```bash
adb shell dpm set-device-owner top.moneoo.secondavita/.KioskAdminReceiver
```

In the app, use the network button to review the kiosk state and re-enable the system pull-down at any time.

Android owns the actual Wi-Fi and mobile-data controls. The app does not silently toggle connectivity. We're building a recipe book, not a covert government surveillance system.

### Project layout

```text
app/
  src/main/java/       Kotlin application code
  src/main/res/        Layouts, themes, icons, and animations
  build.gradle.kts     Android module configuration
gradle/                Gradle wrapper
```

### License

Released under **CC0 1.0 Universal** (public domain dedication). See [LICENSE](LICENSE).

You can use, modify, redistribute, fork, remix, dismantle, and improve the code without asking permission.

No royalties. No licensing negotiations. No corporate lawyers hiding behind a 47-page agreement.

If you make something better, fantastic. If you make something worse, well, at least you had fun.

---

## Italiano

### Cosa fa

- Raccoglie ricette, ingredienti, passaggi di preparazione, tag e foto in un unico posto.
- Cerca e ordina la tua collezione di ricette. Sì, funziona davvero.
- Scala le quantità degli ingredienti in base al numero di porzioni, evitando di cucinare per un reggimento quando hai invitato due amici.
- Organizza le ricette in un piano settimanale per pranzo e cena.
- Crea una lista della spesa dal piano, con aggiunte manuali e voci da spuntare.
- Segui i passaggi di cottura con sintesi vocale e controlli vocali opzionali. Le quantità lette ad alta voce si scalano automaticamente in base alle porzioni selezionate.
- Importa ricette da una pagina web: naviga dentro l'app, tocca **Porta offline**, controlla e modifica ingredienti e passaggi nella finestra scorrevole, poi salva la ricetta per l'uso offline.
- Importa link di ricette condivisi da altre app, con estrazione Schema.org JSON-LD prima del fallback testuale.
- Parte con 25 ricette italiane, con ingredienti e istruzioni in inglese.
- Apre il browser integrato dalla navigazione della home con un tocco.
- Esporta e ripristina backup del ricettario in file ZIP.
- Scegli tra tema chiaro, scuro o di sistema.
- Apre le impostazioni Wi-Fi e dati mobili da una schermata dedicata dell'app.
- Chiedi all'assistente integrato suggerimenti su ricette e lista della spesa, in locale o tramite un'API chat-completions compatibile.

### Due parole sulla grafica

<p align="center">
  <img width="432" height="576" alt="image" src="https://github.com/user-attachments/assets/b0ad0125-fcad-43a0-9d48-34ced9cc8823" />
</p>

Sì, la grafica è fatta con l'intelligenza artificiale.

E quindi?

Sono uno sviluppatore, non un designer che deve vincere il premio internazionale per il layout XML più bello del pianeta.

Ho una vita sociale, esco, faccio altre cose e, soprattutto, non passo le mie serate ad avere un'erezione davanti a una CSS Grid perfettamente allineata o a un ConstraintLayout con 47 vincoli.

Se l'intelligenza artificiale mi permette di ottenere una grafica decente senza perdere tre settimane a spostare pulsanti di due pixel, ben venga.

Le mie priorità sono abbastanza semplici:

- L'app funziona?
- È utile?
- Il codice è mantenibile?
- Risolve un problema concreto?

Se la risposta è sì, sono contento.

Se pensi di poter fare una grafica migliore, complimenti: il codice è pubblico, accomodati.

Questo è un ricettario open source, non un concorso per entrare nella setta dei graphic designer.

### Realizzato con

- Kotlin
- Android Views e View Binding
- Material Components for Android (Material 3)
- Librerie AndroidX
- Jsoup (parsing HTML per l'import delle ricette)
- Android WebView (browser integrato)

Sviluppato senza un team di 37 designer, 12 product manager e un comitato incaricato di decidere se il pulsante dovesse avere 16 o 18 pixel di padding.

Principalmente io, Kotlin e Gradle che ogni tanto decideva di rovinarmi la giornata.

### Requisiti

- JDK 17
- Android SDK 34
- Android Gradle Plugin 8.2.2 (scaricato da Gradle)

### Build

Clona il repository e compila l'APK di debug con il wrapper Gradle:

```bash
git clone https://github.com/DOrtenzio/seconda-vita.git
cd seconda-vita
./gradlew :app:assembleDebug
```

L'APK viene scritto in:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Apri il progetto in Android Studio per installarlo su un dispositivo o emulatore. L'app supporta Android 9 (API 28) e versioni successive.

Se vuoi controllare il codice, modificarlo o semplicemente capire come funziona, sei il benvenuto.

Non serve compilare un modulo di richiesta in triplice copia.

### Assistente AI opzionale

L'app funziona senza chiave API usando l'assistente locale.

Per abilitare le risposte AI, apri **Assistant → Altre opzioni** e inserisci una chiave API, un endpoint chat-completions compatibile e un modello. L'endpoint e il modello predefiniti sono configurati per Groq.

Tieni private le chiavi API. Vengono inserite sul dispositivo e non devono mai essere committate nel repository.

L'assistente è opzionale. Per decidere se mettere il rosmarino sulle patate non è obbligatorio consultare un modello linguistico da 70 miliardi di parametri.

### Dati e privacy

Ricette, foto, voci della lista della spesa, piani pasto e cronologia chat sono salvati localmente dall'app.

L'import delle ricette e le funzioni AI richiedono una connessione internet. Quando l'AI è abilitata, i prompt e il contesto rilevante di ricette, piano pasto e lista della spesa vengono inviati all'endpoint configurato.

Usa la schermata di backup dell'app per esportare o ripristinare le ricette.

Le tue ricette sono tue. Anche quelle discutibili. Non giudico.

### Configurazione kiosk opzionale

L'app blocca il pannello di sistema solo quando Android l'ha esplicitamente configurata come device owner.

È pensata per un dispositivo dedicato e gestito; le installazioni normali lasciano il pannello di sistema intatto.

La schermata di rete resta disponibile nell'app e ripristina temporaneamente l'accesso all'interfaccia di sistema prima di aprire le impostazioni Wi-Fi o utilizzo dati di Android.

Il provisioning come device owner richiede un dispositivo nuovo o ripristinato di fabbrica, senza account né altri device owner configurati.

Dopo aver installato l'app, esegui il provisioning da un computer di sviluppo:

```bash
adb shell dpm set-device-owner top.moneoo.secondavita/.KioskAdminReceiver
```

Nell'app, usa il pulsante di rete per controllare lo stato kiosk e riabilitare il pannello di sistema in qualsiasi momento.

Android controlla realmente Wi-Fi e dati mobili; l'app non attiva o disattiva la connettività di nascosto.

### Struttura del progetto

```text
app/
  src/main/java/       Codice applicativo Kotlin
  src/main/res/        Layout, temi, icone e animazioni
  build.gradle.kts     Configurazione del modulo Android
gradle/                Gradle wrapper
```

### Licenza

Rilasciato sotto **CC0 1.0 Universal** (dedica al pubblico dominio). Vedi [LICENSE](LICENSE).

Puoi usare, modificare e ridistribuire il codice senza chiedere permesso.

Non devi pagare, chiedere autorizzazioni o mandarmi una PEC.

Se ne fai una versione migliore, buon per te. Se ne fai una peggiore, almeno non avrai sprecato tempo a discutere di CSS Grid su internet.

**Buona cucina e buon codice.**# seconda-vita
