# Discord Overlay – Discord w grze bez bota

Moduł **Discord Overlay** (ikona Discorda, Click GUI → **HUD → Media**) jest **włączony od razu**. Nie ma bota,
logowania ani tokena.

- **Status na profilu (Rich Presence)**, jak w innych klientach: na twoim profilu Discord
  widać „Gra w Aesthetic Visuals”, gdzie grasz (menu, świat albo serwer), od kiedy i logo moda. Działa na Windowsie,
  Linuksie i macOS, przez aplikację Discord na komputerze.
- Wiadomości z Discorda przychodzą w grze jako powiadomienia z ikonką Discorda. Mod bierze je z **aplikacji
  Discord na twoim komputerze**: czyta powiadomienia, które Discord i tak pokazuje w Windowsie.
- Kliknięcie powiadomienia albo **ikony Discorda** (prawy górny róg Click GUI i menu głównego) otwiera zaokrąglone
  okno z twoim Discordem na żywo. Klikasz, przewijasz i piszesz w nim jak w prawdziwym oknie.
- Wyłączony moduł chowa przyciski Discorda i nie pokazuje powiadomień.

## Status na profilu (Rich Presence)

Status idzie przez aplikację Discord na komputerze jako aplikacja moda w Discordzie. Ta aplikacja ma **publiczne ID**
(Discord pokazuje je każdemu, kto widzi status), więc to nie jest sekret ani bot. Zakłada ją **raz właściciel moda**,
a znajomi dostają je w zbudowanym `.jar` i nic nie robią.

**Właściciel moda (raz, około minuty):**

1. Otwórz <https://discord.com/developers/applications>, kliknij **New Application** i nazwij ją
   **Aesthetic Visuals**. Ta nazwa pokaże się na profilu jako „Gra w Aesthetic Visuals”.
2. Na stronie **General Information** skopiuj **Application ID**.
3. Otwórz plik **`discord-presence.properties` w głównym katalogu projektu** i wpisz ID po znaku `=`:
   ```
   application_id=TWOJE_APPLICATION_ID
   ```
   To ID można spokojnie wrzucić na GitHuba.
4. Logo (nieobowiązkowe): w tej aplikacji wejdź w **Rich Presence → Art Assets**, wgraj
   [`docs/discord-logo.png`](discord-logo.png) i nazwij go **`logo`**. Discord potrzebuje chwili, zanim pokaże nowe logo.
5. Zbuduj moda (`./gradlew build` albo GitHub Actions) i daj znajomym nowy `.jar`.

Gracz może też użyć własnej aplikacji bez budowania: `config/v1zir/discord-presence.properties` z tym samym polem
`application_id` (działa po ponownym uruchomieniu gry).

Ustawienia w module: **Rich Presence** (włącza status) i **Show where I play** (nazwa świata albo adres serwera;
wyłączone = tylko „Gra jednoosobowa” albo „Gra na serwerze”). Adres pokazuje się tylko jako nazwa (np.
`play.example.com`): numer IP (np. serwer u znajomego w domu), `localhost` i nazwy z sieci domowej nigdy nie trafiają
na profil, wtedy jest samo „Gra na serwerze”.

## Czego potrzebujesz (wiadomości w grze)

- **Windows 10 albo 11.**
- **Aplikacji Discord** (zwykłej, PTB albo Canary) włączonej na tym komputerze. Wystarczy ikonka w zasobniku.
  Discord w przeglądarce się tu nie liczy.
- **Powiadomień na pulpicie w Discordzie:** Ustawienia użytkownika → Powiadomienia → włącz „Włącz powiadomienia
  na pulpicie”. Status „Nie przeszkadzać” w Discordzie wyłącza powiadomienia, więc te w grze też.
- **Powiadomień w Windowsie:** Ustawienia → System → Powiadomienia. Włączone muszą być powiadomienia i Discord na
  liście aplikacji. Tryb „Nie przeszkadzać” w Windowsie może zostać włączony: wiadomości i tak przyjdą do gry.

To samo pokazuje poradnik w grze: moduł Discord Overlay → **Guide** albo przycisk ustawień w oknie Discorda.
Poradnik ma przyciski „Otwórz Discorda” i „Ustawienia Windows” i pokazuje, czy wszystko działa.

## Jak tego używać

- **Powiadomienia:** w prawym górnym rogu pojawia się dymek z nickiem, treścią, zdjęciem (gdy Discord je dał)
  i ikonką Discorda. Kiedy masz otwarty ekran (Esc, czat, menu), po prostu go kliknij. W samej grze najnowsze
  powiadomienie otwiera klawisz **Y** (Open key z modułu Messages).
- **Okno Discorda:** otwiera się po kliknięciu powiadomienia albo ikony Discorda. Możesz też ustawić klawisz
  w module Discord Overlay → **Open key**.
  - Klik w obraz Discorda działa jak klik w Discorda.
  - Po kliknięciu Discord dostaje klawiaturę. Na dole pojawi się „Piszesz w Discordzie”: pisz normalnie
    (Enter wysyła, Ctrl+V wkleja). **Esc** oddaje klawiaturę grze, a drugie Esc zamyka okno.
  - Mikrofon, słuchawki i rozłączanie są w samym Discordzie (na dole po lewej w jego oknie).
- Zielona kropka przy ikonie Discorda = wiadomości przychodzą, liczba = nowe wiadomości. Bez zielonej kropki
  czegoś brakuje: otwórz poradnik, on pokaże co.

Ustawienia modułu **Discord Overlay**:

- **Only private messages:** powiadomienia tylko z wiadomości prywatnych i grupowych. Wyłączone = także wzmianki
  z serwerów.
- **Show message text:** treść wiadomości w powiadomieniu. Wyłączone = tylko kto napisał.
- **Sound:** dźwięk powiadomienia.
- **Open key:** klawisz otwierający okno Discorda.
- **Window FPS:** jak płynny jest obraz Discorda w oknie.
- **Guide:** otwiera poradnik.
- **Rich Presence:** status na profilu Discord.
- **Show where I play:** nazwa świata albo adres serwera w statusie (nigdy numer IP).

Gdy Discord działa, ale wiadomości nie mogą przychodzić (albo status nie może się pokazać), mod raz na grę, po około
45 sekundach, pokazuje dymek Discorda z powodem. Kliknięcie dymka otwiera poradnik.

## Nakładka samego Discorda (kto mówi na kanale głosowym)

Discord ma też własną nakładkę w grze: kto mówi na kanale głosowym, jego powiadomienia. Mod nie może jej włączyć ani
wyłączyć: to ustawienie jest w Discordzie i Discord nie daje do niego dostępu innym programom. Włączasz ją tak:

1. Discord → Ustawienia użytkownika → **Nakładka w grze**: włącz nakładkę.
2. Gdy Discord nie widzi Minecrafta: Ustawienia aktywności → **Zarejestrowane gry** → **Dodaj ją**, wybierz okno
   Minecrafta (Java) i włącz przy nim nakładkę.

Czy nakładka Discorda pokaże się nad Minecraftem Java, zależy od Discorda (mod tego nie zmienia). Jeśli widzisz
powiadomienia podwójnie (z nakładki Discorda i z moda), wyłącz jedno z nich: nakładkę w Discordzie albo moduł
Discord Overlay.

## Gdy coś nie działa

Stan widać w poradniku i pod nazwą Discorda w oknie Discorda.

| Komunikat w grze | Co zrobić |
| --- | --- |
| Brak ID aplikacji Discord | Właściciel moda wpisuje ID w `discord-presence.properties` (wyżej) i buduje moda. |
| Discord odrzucił ID aplikacji | Skopiuj ID jeszcze raz: Developer Portal → General Information → Application ID. |
| Włącz aplikację Discord, a status pojawi się na profilu | Włącz aplikację Discord (nie w przeglądarce). |
| Włącz aplikację Discord… | Włącz aplikację Discord na tym komputerze (nie w przeglądarce). |
| Windows nie ma jeszcze listy powiadomień | Włącz powiadomienia w Windowsie: Ustawienia → System → Powiadomienia. |
| Discord nie pokazał jeszcze powiadomienia | Włącz powiadomienia na pulpicie w Discordzie. Stan zmieni się po pierwszej wiadomości. |
| Windows wyłączył powiadomienia Discorda | Włącz Discorda w Ustawienia → System → Powiadomienia (i same powiadomienia). |
| Nie mogę odczytać powiadomień: … | Przyczyna jest po dwukropku i w logu gry. |
| Wiadomości z Discorda działają na Windowsie 10 i 11 | Na innych systemach ta część nie działa. |
| Nie widzę okna Discorda | Otwórz okno Discorda (nie tylko ikonę w zasobniku). W grze jest przycisk „Otwórz Discorda”. |
| Discord jest zminimalizowany | Kliknij „Pokaż okno”: Discord wróci za grę, a gra zostanie na wierzchu. |

Ograniczenie: skróty z Ctrl (oprócz Ctrl+V) nie dochodzą do Discorda, bo Ctrl trafia do gry.

## Prywatność

- Status na profilu mod przekazuje tylko aplikacji Discord na tym komputerze (lokalny socket Discorda). Discord sam
  wysyła go dalej, jak przy każdej grze. Po wyłączeniu modułu albo gry status znika.
- Mod tylko czyta listę powiadomień Windowsa (`%LOCALAPPDATA%\Microsoft\Windows\Notifications\wpndatabase.db`).
  Bierze z niej wyłącznie powiadomienia Discorda, które przyszły po włączeniu gry. Niczego nie wysyła i niczego
  w Discordzie ani w Windowsie nie zmienia.
- Kiedy Windows trzyma tę listę zablokowaną, mod czyta jej kopię w folderze tymczasowym i od razu ją usuwa.
- Poprzednia wersja łączyła się przez aplikację z Developer Portalu. Jej zapisane logowanie
  (`config/v1zir/discord.json`) mod usuwa sam przy starcie. Tę aplikację możesz usunąć w Developer Portalu,
  a jej dostęp cofnąć w Discordzie: Ustawienia użytkownika → Autoryzowane aplikacje.
