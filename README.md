# MediaBlocks 0.2.0 (Minecraft 26.1.2 / Fabric)

Telewizory (mały, duży, ścienny) i radio. Film/dźwięk z linku YouTube odtwarza **WaterMedia**.

## Wymagane mody (na KAŻDYM kliencie, który ma widzieć/słyszeć)
1. Fabric Loader 0.19.x + Fabric API (wersja do 26.1.2)
2. **WATERMeDIA: Multimedia API** (wersja 3.0.x dla 26.1.2)
3. **WATERMeDIA: Binaries** (FFmpeg + yt-dlp; ta sama wersja 3.0.x co punkt 2)
4. MediaBlocks (ten mod) – także na serwerze (bez WaterMedii na serwerze też zadziała, ona jest potrzebna tylko klientom)

Uwaga: WaterMedia nie uruchomi się, jeśli grasz przez TLauncher. Jest to ograniczenie samej WaterMedii.

## Jak używać
1. Postaw telewizor (Shift+PPM = stawianie bloków obok bez otwierania okna).
2. PPM w telewizor → wklej link YouTube (Ctrl+V) → **Odtwórz**.
3. Okno zostaje otwarte: pokazuje status (Rozpoznawanie linku / Buforowanie / Odtwarzanie / Błąd),
   przyciski **Stop**, **Od początku** i regulację **głośności** i **jasności** (działają od razu).
4. Pierwsze odtworzenie YouTube może trwać dłużej – Binaries pobiera yt-dlp przy pierwszym użyciu.

## Jak to działa
- Serwer trzyma: link, głośność, jasność, włączone/wyłączone i licznik "od nowa" (blok jest zapisywany w świecie
  i synchronizowany do graczy, także przy dołączaniu).
- Każdy klient w zasięgu (TV 40 bloków, radio 24) sam odtwarza film przez WaterMedię (decode FFmpeg),
  obraz trafia do tekstury i jest rysowany na froncie telewizora, dźwięk idzie przez Java Sound, a głośność maleje z odległością.
- Klienci startują film niezależnie od siebie, więc nie są zsynchronizowani co do sekundy (są synchronizowane
  tylko "Odtwórz / Stop / Od początku").

## Budowanie
GitHub Actions (workflow `.github/workflows/main.yml`) → zakładka Actions → najnowszy run → Artifacts → `mediablocks-mod-jar`.
Workflow sprawdza, że JAR zawiera `fabric.mod.json`, klasy i assety.
Lokalnie (Java 25): `gradle build` → `build/libs/mediablocks-0.2.0.jar`.
