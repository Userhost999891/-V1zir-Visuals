# Discord w grze – jak to ustawić

Twoje wiadomości prywatne z Discorda przychodzą w grze jako powiadomienia z ikonką Discorda. Kliknięcie
powiadomienia otwiera zaokrąglone okno z twoim Discordem na żywo, od razu w tej rozmowie. Możesz w nim klikać,
przewijać i pisać, a przyciski u góry wyciszają mikrofon, wyłączają dźwięk i rozłączają cię z kanału głosowego.

Mod łączy się z **aplikacją Discord na twoim komputerze** przez oficjalne lokalne RPC Discorda. Robi to jako twoja
własna aplikacja z Developer Portalu, którą zatwierdzasz w okienku Discorda. **Nie ma tu bota ani tokena konta.**
Bot nie widzi cudzych wiadomości prywatnych, a tokena konta nie wolno nikomu dawać (to łamie zasady Discorda
i grozi banem). Ustawiasz to raz, zajmuje to około 2 minut.

## Jedna aplikacja dla znajomych (polecane)

Aplikację w Developer Portalu zakłada **jedna osoba** (właściciel moda). Znajomi dostają gotowy plik i klikają
tylko **Połącz**.

**Właściciel (raz):**

1. Zrób kroki 1–3 z sekcji „Krok po kroku” poniżej (aplikacja, Redirect `http://localhost`, Client ID i Secret).
2. W tej aplikacji wejdź w **App Testers** (menu po lewej) i dodaj nicki znajomych (do 50 osób). Każdy z nich musi
   przyjąć zaproszenie z maila od Discorda. Bez tego Discord nie pozwoli im się połączyć.
3. Uruchom grę raz z nowym modem. Mod utworzy pusty plik
   **`.minecraft/config/v1zir/discord-app.properties`**. Otwórz go Notatnikiem i wpisz:
   ```
   client_id=TWÓJ_CLIENT_ID
   client_secret=TWÓJ_CLIENT_SECRET
   ```
   Zapisz. Gra sama to wczyta, nie trzeba jej restartować.
4. Wyślij ten plik znajomym (tylko im, **nie na GitHub** ani publicznie). Możesz też wrzucić go do środka pliku
   `.jar` moda (otwórz `.jar` 7-Zipem i przeciągnij plik do głównego folderu). Wtedy znajomi dostają wszystko w jednym
   pliku, ale przy każdej nowej wersji moda trzeba to zrobić od nowa.

**Znajomy:**

1. Wrzuca `discord-app.properties` do `.minecraft/config/v1zir/`. Pomija ten krok, jeśli plik jest już w `.jar` moda.
2. Włącza aplikację Discord na komputerze.
3. W grze klika ikonę Discorda w prawym górnym rogu menu głównego, potem **Połącz**, a w Discordzie **Autoryzuj**.

Plik `discord-app.properties` jest w `.gitignore`, więc nie trafi przypadkiem do repozytorium. Kto wpisze
w poradniku w grze własną aplikację, używa swojej zamiast wspólnej.

## Czego potrzebujesz

- Aplikacji **Discord na komputerze** (zwykła, PTB albo Canary), zalogowanej i włączonej. Discord w przeglądarce
  nie wystarczy. Na Linuksie działają też wersje Flatpak i Snap.
- Okno Discorda w grze działa na **Windowsie**. Na innych systemach działają powiadomienia i przyciski głosu.

## Krok po kroku (własna aplikacja)

1. Otwórz <https://discord.com/developers/applications> i zaloguj się tym samym kontem, co w aplikacji Discord.
   Kliknij **New Application**, wpisz dowolną nazwę (np. `Minecraft`), zaznacz zgodę i kliknij **Create**.
2. Po lewej wejdź w **OAuth2**. W sekcji **Redirects** kliknij **Add Redirect**, wpisz dokładnie `http://localhost`
   i kliknij **Save Changes** na dole.
3. W tej samej zakładce **OAuth2** skopiuj **Client ID** (przycisk Copy). Potem przy **Client Secret** kliknij
   **Reset Secret** i skopiuj nowy sekret. Discord pokazuje go tylko raz.
4. W grze kliknij **ikonę Discorda w prawym górnym rogu menu głównego**. Otworzy się poradnik z tymi samymi
   krokami. Wklej Client ID (Ctrl+V), wciśnij Tab i wklej Client Secret.
   Ten sam poradnik otworzysz też w Click GUI → moduł **Discord** → **Set up**.
5. Kliknij **Połącz** (albo wciśnij Enter). Discord pokaże okienko **Autoryzuj**: kliknij je.
6. Gotowe: przy ikonie Discorda w menu pojawi się zielona kropka. Mod pamięta połączenie, więc następnym razem
   łączy się sam, kiedy Discord jest włączony.

Każdy gracz zakłada swoją aplikację, bo Discord pozwala na takie połączenie tylko właścicielowi aplikacji.

## Jak tego używać

- **Powiadomienia:** gdy ktoś do ciebie napisze, w prawym górnym rogu pojawi się dymek z jego zdjęciem, nickiem,
  treścią i ikonką Discorda. Kiedy masz otwarty ekran (Esc, czat, menu), po prostu go kliknij. W samej grze
  najnowsze powiadomienie otwiera klawisz **Y** (Open key z modułu Messages).
- **Okno Discorda:** otwiera się po kliknięciu powiadomienia albo ikony Discorda. Możesz też ustawić klawisz
  w module Discord → **Open key**.
  - Klik w obraz Discorda działa jak klik w Discorda.
  - Po kliknięciu Discord dostaje klawiaturę. Na dole pojawi się „Piszesz w Discordzie”: pisz normalnie
    (Enter wysyła, Ctrl+V wkleja). **Esc** oddaje klawiaturę grze, a drugie Esc zamyka okno.
  - Przyciski u góry: mikrofon, słuchawki, rozłącz z kanału głosowego (gdy na nim jesteś), ustawienia
    (poradnik) i zamknij.
- **Window HUD:** po powiększeniu okna kliknięciem możesz też pisać w tej aplikacji z klawiatury. Esc oddaje
  klawiaturę czatowi.

Ustawienia modułu **Discord** (Click GUI):

- **Only private messages:** powiadomienia tylko z wiadomości prywatnych i grupowych. Wyłączone = także wzmianki
  z serwerów.
- **Show message text:** treść wiadomości w powiadomieniu. Wyłączone = tylko kto napisał.
- **Sound:** dźwięk powiadomienia.
- **Open key:** klawisz otwierający okno Discorda.
- **Window FPS:** jak płynny jest obraz Discorda w oknie.

## Gdy coś nie działa

| Komunikat w grze | Co zrobić |
| --- | --- |
| Czekam na aplikację Discord… | Włącz aplikację Discord na tym komputerze (nie w przeglądarce). |
| Discord nie zna tego Client ID | Skopiuj Client ID jeszcze raz (OAuth2 albo General Information → Application ID). |
| Discord odrzucił Client Secret | Kliknij Reset Secret, skopiuj nowy i wklej go w grze. |
| Brakuje http://localhost w Redirects | Dodaj `http://localhost` w OAuth2 → Redirects i kliknij Save Changes. |
| Anulowano w Discordzie / okno nie zostało zatwierdzone | Kliknij Połącz jeszcze raz i wybierz Autoryzuj w Discordzie. |
| Nie widzę okna Discorda | Otwórz okno Discorda (nie tylko ikonę w zasobniku). W grze jest przycisk „Otwórz Discorda”. |
| Discord jest zminimalizowany | Kliknij „Pokaż okno”: Discord wróci za grę, a gra zostanie na wierzchu. |

Ograniczenie: skróty z Ctrl (oprócz Ctrl+V) nie dochodzą do Discorda, bo Ctrl trafia do gry.

## Bezpieczeństwo

- Client ID, Client Secret i tokeny od Discorda są zapisane tylko u ciebie, w `config/v1zir/discord.json`.
  Nie trafiają do logów i nigdzie ich nie wysyłamy, poza Discordem przy logowaniu. Nie pokazuj nikomu tego pliku
  ani sekretu.
- **Rozłącz** w poradniku usuwa tokeny. Dostęp możesz też cofnąć w Discordzie: Ustawienia użytkownika →
  Autoryzowane aplikacje.
