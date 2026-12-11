# Discord Overlay – Discord w grze bez bota

Moduł **Discord Overlay** (ikona Discorda, Click GUI → **HUD → Media**) jest **włączony od razu**. Nic nie trzeba
zakładać: nie ma bota, aplikacji w Developer Portalu, logowania ani tokena.

- Wiadomości z Discorda przychodzą w grze jako powiadomienia z ikonką Discorda. Mod bierze je z **aplikacji
  Discord na twoim komputerze**: czyta powiadomienia, które Discord i tak pokazuje w Windowsie.
- Kliknięcie powiadomienia albo **ikony Discorda** (prawy górny róg Click GUI i menu głównego) otwiera zaokrąglone
  okno z twoim Discordem na żywo. Klikasz, przewijasz i piszesz w nim jak w prawdziwym oknie.
- Wyłączony moduł chowa przyciski Discorda i nie pokazuje powiadomień.

## Czego potrzebujesz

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

## Nakładka samego Discorda

Discord ma też własną nakładkę w grze. Mod nie może jej włączyć ani wyłączyć: to ustawienie jest w Discordzie
i Discord nie daje do niego dostępu innym programom. Zmieniasz je w Discordzie: Ustawienia użytkownika →
**Nakładka w grze**. Discord sam decyduje, w których grach ją pokazuje. Jeśli widzisz powiadomienia podwójnie
(z nakładki Discorda i z moda), wyłącz jedno z nich: nakładkę w Discordzie albo moduł Discord Overlay.

## Gdy coś nie działa

Stan widać w poradniku i pod nazwą Discorda w oknie Discorda.

| Komunikat w grze | Co zrobić |
| --- | --- |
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

- Mod tylko czyta listę powiadomień Windowsa (`%LOCALAPPDATA%\Microsoft\Windows\Notifications\wpndatabase.db`).
  Bierze z niej wyłącznie powiadomienia Discorda, które przyszły po włączeniu gry. Niczego nie wysyła i niczego
  w Discordzie ani w Windowsie nie zmienia.
- Kiedy Windows trzyma tę listę zablokowaną, mod czyta jej kopię w folderze tymczasowym i od razu ją usuwa.
- Poprzednia wersja łączyła się przez aplikację z Developer Portalu. Jej zapisane logowanie
  (`config/v1zir/discord.json`) mod usuwa sam przy starcie. Tę aplikację możesz usunąć w Developer Portalu,
  a jej dostęp cofnąć w Discordzie: Ustawienia użytkownika → Autoryzowane aplikacje.
