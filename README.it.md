<div align="right">

🌐 **[🇮🇹 IT](README.it.md)** | **[🇬🇧 ENG](README.md)**

</div>

# Network Speed Indicator

App Android nativa e leggera (Android 14–17) che mostra in tempo reale la velocità di upload e download direttamente nell'**angolo in alto a destra della status bar**, posizionata in modo ordinato a sinistra delle icone di sistema esistenti (Wi-Fi, rete cellulare e batteria).

Sviluppata con **Jetpack Compose**, **Material 3** e temi dinamici **Material You** per integrarsi in modo coerente con lo stile grafico moderno di Android.

---

## Funzionalità principali

- **Posizionamento nativo nella Status Bar** — Utilizza `TYPE_ACCESSIBILITY_OVERLAY` (`FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS` + `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`) per disegnare direttamente nella fascia della status bar invece di aggiungere una notifica persistente a sinistra.
- **Numeri tabulari (`tnum`)** — Evita oscillazioni orizzontali del testo quando i valori cambiano ogni secondo.
- **Unità di misura e scala**
  - Multipli del **Bit** (`bps`, `Kbps`, `Mbps`, `Gbps`) o del **Byte** (`B/s`, `KB/s`, `MB/s`, `GB/s`)
  - Base **Decimale (`1000` SI)** o **Binaria (`1024` IEC)**
  - Opzione **suffisso compatto** (es. `12.4M` invece di `12.4 MB/s`)
- **Layout e frecce direzionali**
  - **Entrambe impilate** (Upload sopra Download predefinito, oppure Download sopra Upload), **Solo Download** oppure **Solo Upload**
  - Frecce attivabili/disattivabili con stile **Piene (`▼` `▲`, predefinito)** o **Sottili (`↓` `↑`)**
- **Allineamento Status Bar e stile adattivo**
  - Colore **Auto** (si adatta a tema chiaro/scuro e colori dello sfondo sul launcher), oppure **Bianco**, **Scuro** e **Dinamico**
  - Regolazione di spessore font (`Normale`, `Medio`, `Semi-bold`), dimensione (`7.5–14 sp`, predefinita `8.5 sp`), spaziatura/margine orizzontale e allineamento verticale (`-8..+8 dp`)
  - **Adatta alle icone di sistema** (attivo di default): sposta dinamicamente l'indicatore in tempo reale quando compaiono o scompaiono icone nella status bar (vibrazione/silenzioso, Wi-Fi, rete cellulare, VPN, ecc.), con distanza configurabile (`0–24 dp`, predefinita `6 dp`) e fallback manuale dal bordo destro (`0–200 dp`)
  - **Anteprima live della status bar** integrata nell'app
- **Visibilità intelligente e Tile Quick Settings**
  - Si nasconde automaticamente quando **abbassi la tendina delle notifiche o i Quick Settings** (visibile solo nella status bar)
  - Toggle **Mostra nella schermata di blocco** (disattivato di default)
  - **Nascondi senza internet** (attivo di default): nasconde l'indicatore quando non c'è connessione Wi-Fi o dati validata
  - **Nascondi se inattivo** (`< 1 KB/s`)
  - Si nasconde automaticamente **a schermo intero** (quando la status bar di sistema scompare)
  - Frequenza di aggiornamento configurabile (`1 s`, `2 s`, `3 s`)
  - **Tile nei Quick Settings** (`Velocità rete`) per attivare/mettere in pausa l'indicatore al volo

---

## Stack tecnico e requisiti

| Proprietà | Valore |
| :--- | :--- |
| **Package ID** | `com.networkspeed.indicator` |
| **Min SDK** | `34` (Android 14) |
| **Compile / Target SDK** | `37.2` / `37` (Android 17) |
| **UI** | Jetpack Compose + Material 3 (`1.5.0`) + Material You Dynamic Color |
| **Toolchain** | Gradle `9.9.4`, AGP `9.5.3`, JDK `21` |

---

## Installazione

### Metodo A — Tramite ADB (Consigliato, evita blocchi su Accessibilità)

Con **Debug USB** attivo sul dispositivo Android, collegalo al PC ed esegui dalla cartella in cui hai scaricato l'APK (sostituendo `app.apk` con il nome del file scaricato):

```bash
# 1. Installa l'APK
adb install -r app.apk

# 2. Sblocca le impostazioni con restrizioni di Android per Accessibilità
adb shell appops set com.networkspeed.indicator ACCESS_RESTRICTED_SETTINGS allow
```

Poi apri **Network Speed Indicator**, tocca **Apri accessibilità** e attiva **Network Speed Indicator**.

### Metodo B — Da Gestore File sul telefono (Guida Play Protect e Impostazioni con restrizioni)

Se scarichi e installi l'APK direttamente dal telefono:

1. **Google Play Protect (solo se blocca l'installazione dell'APK):**
   - Quando appare l'avviso, puoi toccare **Maggiori dettagli → Installa comunque**, **oppure** disattivare temporaneamente la scansione Play Protect:
     1. Apri **Google Play Store** → tocca la tua **immagine profilo** in alto a destra → **Play Protect**.
     2. Tocca l'icona **Impostazioni (⚙️)** in alto a destra.
     3. Disattiva **Analizza le app con Play Protect**.
     4. Installa l'APK dal Gestore File del telefono, poi **riattiva subito Play Protect**.
2. **Sbloccare "Impostazione con restrizioni" (blocco sicurezza Android 13+ per APK locali):**
   - Apri **Network Speed Indicator** → tocca **Apri accessibilità** → tocca una volta **Network Speed Indicator** per far comparire l'avviso *"Impostazione con restrizioni"*.
   - Torna in **Network Speed Indicator** e tocca **Info app** (oppure **Impostazioni → App → Network Speed Indicator**).
   - Tocca il menu **`⋮`** in alto a destra → **Consenti impostazioni con restrizioni** e conferma con PIN o impronta.
   - Torna in **Impostazioni → Accessibilità** e attiva **Network Speed Indicator**.
3. Se necessario, regola lo slider **Distanza dalle icone di sistema** (oppure disattiva l'adattamento automatico per regolare la distanza manuale dal bordo destro) dentro **Network Speed Indicator**.

---

## Compilazione da sorgente

```bash
./gradlew :app:assembleRelease
```

L'APK release compilato viene generato in `app/build/outputs/apk/release/`.

---

## Permessi e Privacy

- `ACCESS_NETWORK_STATE` — Verifica lo stato di rete insieme ai contatori `TrafficStats`.
- `BIND_ACCESSIBILITY_SERVICE` — Utilizzato **esclusivamente** per disegnare la finestra `TYPE_ACCESSIBILITY_OVERLAY` nella status bar e rilevare schermo intero e tendina di sistema. Network Speed Indicator **non** legge, raccoglie o trasmette testi dello schermo e non richiede il permesso `INTERNET`.
- `BIND_QUICK_SETTINGS_TILE` — Fornisce il tile rapido nelle impostazioni veloci.

---

## Struttura del repository

```text
Network-Speed-Indicator/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/                               # Icone adattive, stringhe IT/EN, config accessibilità
│       └── java/com/networkspeed/indicator/
│           ├── data/SpeedPreferences.kt       # Impostazioni tipizzate & StateFlow
│           ├── model/
│           │   ├── NetworkSpeedMonitor.kt     # Campionamento delta TrafficStats
│           │   └── SpeedFormatter.kt          # Formattazione Bit/Byte e frecce
│           ├── service/
│           │   ├── NetworkSpeedAccessibilityService.kt  # Overlay status bar & contrasto auto
│           │   └── NetworkSpeedTileService.kt           # Tile Quick Settings
│           └── ui/
│               ├── MainActivity.kt            # UI Material 3
│               ├── components/StatusBarPreviewCard.kt   # Simulatore live status bar
│               └── theme/Theme.kt             # Tema dinamico Material You
├── gradle/                                    # Version catalog & Gradle wrapper
├── .github/workflows/android.yml              # CI GitHub Actions
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── LICENSE
├── README.md
└── README.it.md
```

---

## Licenza

Distribuito sotto [Licenza MIT](LICENSE).

---

*Tutto il codice di questo progetto è stato creato mediante l'utilizzo di **Gemini 4 Hydrogen**.*
