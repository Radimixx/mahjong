# Mahjong Solitaire (Android)

Klasický Mahjong Solitaire v Kotlinu a Jetpack Compose.

**Stažení APK:** https://github.com/Radimixx/mahjong/releases/latest/download/mahjong.apk

## Co umí
- 7 rozložení (Malý čtverec, Kříž, Pyramida, Motýl, Drak, Hrad, Želva se 144 kameny), 14 levelů s rostoucí obtížností a postupným odemykáním
- generátor desek se zárukou řešitelnosti (pozpátku simulované odebírání párů), ověřený unit testy
- okamžitá detekce mrtvého bodu a dialog „Žádné další tahy“ se záchranou
- Zpět, Nápověda (solver navrhne tah, po kterém je deska stále řešitelná), Zamíchání (znovu řešitelné rozložení), Blesk (odstraní pár)
- Druhá šance při vypršení času (+60 s za mince nebo „reklamu“ – placeholder pro AdMob)
- mince, drahokamy, combo bonus, denní odměny
- obchod: startovní balíček (1–5), combo multiplikátor (1–5), skiny kamenů (klasické, minimalistické, neonové), pozadí stolu
- `BillingManager` rozhraní + `FakeBillingManager` (testovací nákupy fungují lokálně)
- ukládání rozehrané partie a postupu (DataStore), zvuky, vibrace, jednoruční režim, automatické otočení rozložení podle displeje

## Struktura
```
app/src/main/java/cz/radimixx/mahjong/
  MainActivity.kt        – vstup, navigace mezi obrazovkami
  AppViewModel.kt        – stav hry, ekonomika, obchod, power-upy
  game/                  – čistý Kotlin: layouty, levely, geometrie, generátor, solver, GameSession
  data/                  – PlayerState, Economy (ceny), PlayerRepository (DataStore)
  billing/               – BillingManager + FakeBillingManager, AdManager (placeholder)
  audio/SoundManager.kt  – syntetizované zvuky přes SoundPool
  ui/                    – BoardView (Canvas), TileArt (kreslení kamenů a skinů), obrazovky a dialogy
app/src/test/            – unit testy řešitelnosti a ukládání
```

## Spuštění v Android Studiu
1. `File → Open` a vyber složku projektu (případně `Get from VCS` s URL tohoto repa).
2. Počkej na Gradle sync (Android Studio si samo stáhne Gradle 8.11.1 a závislosti).
3. Připoj telefon s USB laděním nebo spusť emulátor a klikni na ▶ Run.
4. Testy: pravým na `app/src/test` → Run tests.

Každý push do `main` sestaví APK přes GitHub Actions a vystaví ho v Releases.
