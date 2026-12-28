# Aesthetic Visuals

Wizualny mod kliencki dla **Minecraft 1.21.11 (Fabric)**: shaderowe niebo z presetami, własne
animowane menu główne, Click GUI z liquid glass, HUD i efekty PvP. Cały interfejs
jest rysowany przez własny renderer: zaokrąglone kształty liczone jako SDF (idealnie gładkie
krawędzie w każdej skali GUI), rozmyte "szklane" panele i własne fonty renderowane jako
**signed distance field** – ostre przy każdym rozmiarze.

## Funkcje

### Menu główne
- **Ekran blokady** jak w iOS: kłódka, data nad dużym, pogrubionym zegarem w kolorze motywu (styl
  Bold albo Light), pod nim szklane widżety: co teraz gra (okładka, tytuł, postęp, pauza), ostatni
  świat lub serwer z pingiem (kliknięcie od razu do niego dołącza) i głowa gracza z wersją gry.
  Niżej powiadomienie z powitaniem zależnym od pory dnia („Dzień dobry”, „Dobry wieczór”,
  „Dobranoc” + nick) i wskazówką dnia, a w rogach okrągłe szybkie akcje: gra jednoosobowa
  i wieloosobowa. Przeciągnij w górę (albo kółko, dowolny klawisz, klik w napis na dole lub
  w powiadomienie): zawartość lekko się powiększa i znika, a menu wysuwa się z animacją.
- **Ekran główny**: duży zegar ze szkła, w którym widać tapetę, data i powitanie, a na dole **dok** z miejscami gry –
  Kontynuuj (ostatni świat albo serwer ze zdjęciem), Jeden gracz, Wielu graczy, Realms, Opcje, Wyjście. Kafelki rosną pod
  kursorem jak w docku macOS, a nazwa wysuwa się nad nimi. U góry po lewej konto (kliknięcie otwiera listę kont), po
  prawej wiadomości, Discord, język i tapeta. Wszystko działa też z klawiatury (Tab / strzałki / Enter) i z pada.
- Miejsce **otwiera się ze swojego kafelka**: kafelek rośnie w szklaną taflę na cały ekran, a po powrocie w niego wraca.
  Listy światów i serwerów, opcje, tworzenie świata i paczki leżą na tej samej, zmiękczonej tapecie.
- Osobna tapeta dla ekranu blokady (domyślnie **Lake**) i ekranu głównego (domyślnie **Liquid**). Sześć nowych, własnych
  tapet na żywo w stylu macOS: **Liquid**, **Flow** i **Bloom** (miękkie, świecące wstęgi i płatki) oraz **Hills**, **Ridge**
  i **Lake** (wzgórza, góry i jezioro), które idą za porą dnia u ciebie: świt, dzień, zachód, noc z gwiazdami i księżycem.
  Do tego wcześniejsze tapety na żywo, wszystkie niebiosa shadera oraz własne obrazy PNG / JPG / animowane GIF, a także
  **filmy** (MP4, WebM, MKV, MOV, AVI) z `config/v1zir/wallpapers`:
  film gra w pętli jako tapeta, a karta w wyborze tapet pokazuje jego klatkę. Na Windowsie mod ma w sobie małego
  ffmpeg (tylko do czytania filmów, LGPL; H.264, HEVC, AV1, VP8, VP9, MPEG-4), więc niczego nie trzeba instalować;
  gdzie indziej używa ffmpeg z systemu. Film, którego nie da się odtworzyć, mówi na swojej karcie dlaczego (np.
  ffmpeg zablokowany przez antywirusa albo format, którego ffmpeg nie czyta).
- **Przytrzymaj** lewy przycisk myszy przez 3 s na pustym miejscu ekranu (albo kliknij obrazek w rogu), żeby zmienić
  jego tapetę: karuzela kart z podglądem na żywo, rozmycie i przyciemnienie, dla obrazów Wypełnij / Dopasuj i ruch,
  „Dodaj obraz…”, folder, usuwanie oraz opcja „Na obu ekranach”.
- Całość ma oba wyglądy: **Liquid Glass** (dok, kafelki, zegar i panele z prawdziwego szkła) i **Dark** (czarne, matowe).
- Ustawienia w module **Main Menu**: ekran blokady, blokada po wyjściu ze świata, widżety
  i powiadomienie ekranu blokady, styl zegara, 12/24 h, sekundy, powitanie.
- **Ekran ładowania**: przy starcie gry logo AV układa się z drobinek światła, które zlatują się wirem
  z całego ekranu (w kolorach motywu), po czym logo staje się ostre, a wokół krąży kilka drobinek;
  każde późniejsze ładowanie ma zwykły, spokojny ekran.

### Menu w grze
- **Menu pauzy** (Esc) jest zrobione jak ekran główny i leży nad czystym, nierozmytym światem: u góry szeroki kafelek ze
  zdjęciem świata, który wraca do gry, pod nim kafelki miejsc (Osiągnięcia, Statystyki, Opcje, LAN, Wiadomości, a także
  przyciski innych modów), na dole wyjście. Kafelki wchodzą po kolei, a po powrocie do gry miękko znikają.
- Przejścia między menu w świecie są płynne: rozmycie i przyciemnienie narastają i opadają, a strony przenikają się
  zamiast przeskakiwać.
- **Listy, zakładki, pola wyboru, okno osiągnięć, statystyki i kontakty społecznościowe** mają ten sam wygląd co reszta:
  karta z zaokrąglonymi rogami, płynne przewijanie, podświetlenie, które przepływa z wiersza na wiersz, miękkie krawędzie.
- **Smooth text**: napisy gry (menu, podpowiedzi, liczby przedmiotów, tytuły, pasek akcji, F3) ostrym, gładkim fontem
  zamiast pikselowego. Znaki, których ten font nie ma, zostają w foncie gry.
- Wszystko to włącza i wyłącza się w module **Custom UI** (przyciski, listy, napisy, ekwipunek osobno).

### Click GUI (Right Shift)
- **Wisi w świecie** jak prawdziwa rzecz: prawy Shift zawiesza okno w powietrzu przed tobą, podnosi się ono i rozkłada
  w 3D, a pod nim odchyla się dok z zakładkami. Gra toczy się dalej: chodzisz wokół, widzisz okno z boku, chowa się za
  blokami, a jego szkło rozmywa to, co naprawdę za nim stoi. Celownik jest jego kursorem: gdy na nie patrzysz, przyciski
  i kółko myszy należą do niego, a ręka i te części HUD, które by je zasłaniały, usuwają się na bok; gdy patrzysz obok,
  wszystko należy do gry. Za nagłówek przenosisz je tam, gdzie patrzysz (kółko przysuwa je i odsuwa), a podwójne
  kliknięcie w nagłówek stawia je z powrotem przed tobą. Obraca się do ciebie, gdy obejdziesz je z boku, i jedzie z tobą
  wagonikiem, łódką, konno i na elytrze. Składa je prawy Shift (gdy masz je za plecami, najpierw wraca przed ciebie)
  albo Esc, gdy na nie patrzysz. Zwykłe okno na ekranie: Settings → Click GUI → **Window** → On the screen.
- Jedno czyste okno i dok pod nim: jedenaście zakładek z ikoną i podpisem (Visuals, Combat, Shaders, HUD, Knives,
  Cosmetics, Characters, Pets, Emotes, Packs, Settings), a pod wybraną zakładką kropla szkła, która płynnie przepływa
  z miejsca na miejsce i rozciąga się po drodze. Strony wjeżdżają od strony, w którą idziesz.
- Moduły to proste wiersze w dwóch kolumnach, w grupach: nazwa i przełącznik. **Lewy przycisk** włącza i wyłącza,
  **prawy** wysuwa ustawienia modułu pod nim, w jego kolumnie (reszta listy idzie dalej obok), a **środkowy**
  przypisuje klawisz (jest też jako **Bind** w ustawieniach). Opis modułu pokazuje się w nagłówku, gdy na niego
  najedziesz.
- Wyszukiwarka w nagłówku: Ctrl+F albo po prostu pisz, wyniki są ze wszystkich zakładek naraz, z zaznaczonymi literami.
  Wszystko działa też z klawiatury (strzałki, Enter włącza, Shift+Enter otwiera ustawienia, Tab zmienia zakładkę)
  i z pada (pad otwiera okno na ekranie). Okno na ekranie też przesuwa się za nagłówek, a podwójne kliknięcie stawia je
  z powrotem na środku.
- **Dwa wyglądy**: **Liquid Glass** (domyślny) – okno, dok i wiersze to prawdziwe szkło: świat za nimi jest zmiękczony
  i lekko przydymiony, krawędź załamuje go jak soczewka i łapie światło – oraz **Dark**, zwykły, ciemny i matowy. Przełącza
  się je na górze zakładki Settings, a obok nich 14 motywów kolorów (domyślny Aesthetic; także Midnight, Sakura, Ocean,
  Aurora, Sunset i inne, a Custom to twoje własne dwa kolory). Ten sam wygląd ma wszystko inne: hotbar (zaznaczony slot
  to kropla szkła, która płynie między slotami), ekwipunek i jego sloty, przyciski, suwaki, pola tekstowe, dymki, menu
  pauzy, HUD, czat i powiadomienia. Siłę odcienia ustawia Panel opacity, a rozmycie Blur strength.
- Animacje liczą się na sprężynach, więc nic nie przeskakuje, nawet przerwane w połowie: wiersze wchodzą po kolei,
  przełącznik rozciąga się w ruchu, ikony doka ruszają się częściami (oko mruga, miecze się zderzają, zębatka się obraca).
  Okno na ekranie zamyka się (Esc albo prawy Shift) na dwa sposoby: **Smooth** – lekko odpływa i znika – albo
  **Shatter** – pęka jak tafla szkła.
- **Profile konfiguracji** (nagłówek zakładki Settings): przełączanie, nowy profil (kopia obecnych ustawień), zmiana
  nazwy i usuwanie; zapisywane w `config/v1zir/configs`. **Edit layout** na zakładce HUD otwiera edytor HUD.

### Visuals
View Model, Swing Animations, Hand Chams (zabarwienie albo świecący obrys), Zoom (C), Free Look (Left Alt), Camera Tweaks
(kamera przez bloki, dystans w trzeciej osobie, bez trzęsienia), Aspect Ratio, No Render,
Jump Circles (tylko przy skoku), China Hat, Trails, Block Highlight, Break Effects, Item Physics,
**Cobwebs** (półprzezroczyste pajęczyny z obrysem od fioletu u góry do czerni u dołu; działa też z Sodium),
**TNT Timer** (czas do wybuchu nad zapalonym TNT i wagonikiem z TNT, z paskiem lontu; biały, potem bursztynowy
i czerwony, a w ostatniej sekundzie pulsuje na czerwono; z bliska większy, z daleka mniejszy),
**Chunk Animator** (nowe chunki wjeżdżają na swoje miejsce: wyrastają spod ziemi, opadają z góry albo dosuwają się
z oddali; czas, odległość i wygładzenie: płynne, z odbiciem albo z lekkim przestrzeleniem; chunki tuż przy graczu stoją,
więc ziemia pod nogami się nie rusza; działa w zwykłym rendererze gry i w Sodium).

### Cosmetics (osobna zakładka)
**Cosmetics** (to, co nosi twoja postać; widzą to też gracze z Aesthetic Visuals wokół ciebie – patrz **Shared
Looks** niżej – a w ustawieniach można to pokazać też na innych graczach na swoim ekranie): kosmetyki z bkclient – 40 czapek, 20 par skrzydeł (anielskie, demoniczne i smocze machają same, szybciej
w locie, a na elytrze szybują), na plecy Labubu, Snoopy i laska maga, 16 par uszu, 16 ogonów, 16 par łapek, 12 par
pończoch i 16 zwierzęcych głów; 30 peleryn z bkclient, które falują tak jak w bkclient (16 pasów na łańcuchu z fizyką:
zostają w tyle przy biegu, podrywają się przy kucnięciu i spadaniu, kołyszą na boki, lekko falują od wiatru; ciężar
jak suwak Gravity w bkclient – **Cape gravity**, 2–10, im większy, tym szybciej peleryna opada i się uspokaja). Dwie
rzeczy są nasze, przeciw błędom tej fizyki: peleryna nie składa się w harmonijkę (np. przy chodzeniu do tyłu po
biegu) i nie sterczy w bok po chodzeniu na boki – bujanie na boki jest osobne i samo wygasa – oraz nasze własne czapki
i skrzydła. **Własne peleryny**: wrzuć zdjęcie albo GIF do `config/v1zir/capes` (nazwa pliku to nazwa peleryny),
a pojawi się na półce Capes przy następnym otwarciu Click GUI. Obrazek 2:1 to gotowa tekstura peleryny (64×32
albo większa), 22×17 to sama jej część z szablonu, a każde inne zdjęcie zostaje przycięte do kształtu peleryny
(środek kadru) i dostaje podszewkę i brzegi w swoim kolorze; GIF się odtwarza (do 240 klatek). Każda rzecz rusza
się razem z ciałem i ma swoją animację; czapki, głowy i uszy chowają się pod hełmem, a plecak ustępuje elytrze.
Zakładka: twoja postać w tym, co ma na sobie (obracana myszą), półki Hats, Wings, Capes, Back, Ears, Tails, Paws,
Stockings i Heads oraz karta każdej rzeczy z żywym podglądem tego, jak leży na postaci. Modele z zakładek Cosmetics,
Characters i Pets wczytują się w tle zaraz po starcie gry, a karty pojawiają się płynnie, jedna po drugiej.

### Characters (osobna zakładka)
**Characters** (zamień się w postać: 32 postacie, m.in. Tralalero Tralala, Tung Tung Tung Sahur, Bombardino
Coccodrillo, Ballerina Cappuccina czy Brr Brr Patapim; postać stoi tam, gdzie ty, jest wysoka jak gracz i ma swoje
animacje – stoi, chodzi, gdy idziesz, i atakuje, gdy machasz ręką; głową rozgląda się za twoim wzrokiem; widzą ją
też gracze z Aesthetic Visuals wokół ciebie). Zakładka jak Knives: duży podgląd wybranej postaci (Idle, Walk, Attack, obracany myszą) i karta każdej
postaci z jej żywym podglądem.

### Pets (osobna zakładka)
**Pets** (zwierzak, który chodzi obok ciebie – kot, pies, lis, papuga, królik, żaba, aksolotl, pszczoła, panda,
nietoperz, kurczak albo żółw, z rasami i kolorami, także jako młode; papuga krąży wokół głowy, pszczoła i nietoperz
fruwają niżej, a kot i pies potrafią usiąść, a gdy chwilę stoisz, siadają same; chodzą jak zwierzęta – ruszają, gdy
zostaną trochę w tyle, chodzą po terenie, wskakują na stopień, a głowę obracają tylko tak, jak pozwala szyja, i patrzą
ci w twarz; albo pet z bkclient – Big Cat, Capybara, Guinea Pig, Bamboo Panda, Perch, Piggy, Dragon
lub Owl – który unosi się przy twoim ramieniu i ma swoją animację; peta z bkclient widzą też gracze z Aesthetic
Visuals wokół ciebie, a zwierzaka, który chodzi obok, na razie tylko ty). Zakładka jak Knives: duży
podgląd i karta każdego peta.

### Emotes (osobna zakładka)
**Emotes** (koło emotek pod klawiszem B: machanie, klaskanie, wiwat, ukłon, salut, wzruszenie ramion, taniec
i obrót). Koło to jeden kawałek liquid glass (albo czerni w trybie Dark): pierścień, na którym każda emotka jest małą
ruszającą się figurką, i krąg z twoją postacią, która robi wskazaną emotkę i płynnie przechodzi z jednej w drugą.
Kafelek w kolorze motywu sunie po pierścieniu za myszką, a krąg sięga do niego jak kropla. Przytrzymaj klawisz, wskaż
i puść, albo stuknij klawisz i kliknij; wybierają też cyfry 1–8, a prawy klik i Esc zamykają. Kamera sama przechodzi na
trzecią osobę, a ruch przerywa emotkę; widzą je też gracze z Aesthetic Visuals wokół ciebie.
Zakładka jak Knives: wybrana emotka w dużym podglądzie z przyciskiem Play i karta każdej emotki.

### Shared Looks (Settings → Shared Looks, domyślnie włączony)
Gracze, którzy też mają Aesthetic Visuals, widzą na tobie to, co ty: kosmetyki (czapki, skrzydła, peleryny z moda,
uszy, ogony, łapki, pończochy, głowy i rzeczy na plecy), postać, w którą się zamieniasz, peta z bkclient przy ramieniu
i emotki – w tym samym tempie, z płynnym wejściem i wyjściem – a ty widzisz ich. Idzie to przez ten sam przekaźnik co
Messages (Settings → Messages → Server), osobnym połączeniem: leci tylko mała wiadomość z nazwami rzeczy z moda, bez
nicku i adresu serwera (gracza poznaje się po skrócie jego id), a to, co przychodzi, jest sprawdzane z listą rzeczy
z moda – nic spoza niej się nie pokaże. Twoje własne peleryny (z `config/v1zir/capes`) nie są wysyłane, widzisz je
tylko ty. Wygląd znika z przekaźnika, gdy wychodzisz ze świata, wyłączasz **Show my look** albo zamykasz grę (także
gdy gra zamknie się nagle), a sam w świecie (singleplayer) mod w ogóle się nie łączy. **See others' looks** wyłącza
oglądanie cudzych wyglądów; brani są gracze do 96 bloków od ciebie.

### Packs (osobna zakładka, Pack Mixer)
**Pack Mixer** (podmiana pojedynczych tekstur z dowolnego resource packa z folderu `resourcepacks` – także takiego,
który nie jest włączony, i starych paczek PvP sprzed 1.13: każda tekstura gry ma listę swoich wersji ze wszystkich
paczek, z podglądem; klikasz wersję, np. miecz z jednej paczki, siekierę z drugiej, a resztę zostawiasz; zakładki jak
w paczkach PvP – miecze, siekiery, kilofy, narzędzia, łuki, zbroja, jedzenie, mikstury, bloki, rudy, GUI…; Apply albo
zamknięcie menu wczytuje wybrane tekstury, Reset wraca do zwykłych).

### Combat
**Chams** (gracze i opcjonalnie moby jako Glass – szkło z jasną krawędzią, Glow – świecąca
sylwetka albo Flat, także przez ściany), **ESP** (Box 2D, Corners, Box 3D, z paskiem zdrowia; ramki płynnie się pojawiają i znikają),
Target ESP (tryby z bkclient: Souls, Circles, Ring 2, Ghost Orbits, Glass Ghosts, Ring Band, Crystal Ring,
Cubes i Gravity), **Hit Particles** (płynne, miękko świecące cząsteczki z miejsca uderzenia, z błyskiem; przy krycie
dwa razy więcej, większe i jaśniejsze, z białym błyskiem i iskierkami; styl Sparks to dawne iskry), **Blood** (krople krwi i plamy na ziemi przy uderzeniach), Crosshair,
Hit Color, Damage Numbers, Hit Marker, **Kill Effects** (finishery: ciało ofiary, z jej skinem, zbroją i mieczem,
kończy w małej scence 3D z trzęsieniem kamery i dźwiękami z samego Minecrafta. **Tung Tung Tung Sahur** okłada ją
kijem i wybija w powietrze, **Firing Squad** podnosi ją do góry i rozstrzeliwuje ze świetlnych bram, **Bobrito
Bandito** strzela z tommy guna, **Bombardino Coccodrillo** nadlatuje i zrzuca bomby, **Tralalero Tralala** wykopuje
ją za horyzont, **Cappuccino Assassino** tnie na plasterki, **Black Hole** wciąga ją kawałek po kawałku,
**Lightning** razi piorunem z chmury, **Freeze** zamraża i rozbija, **Dust** rozwiewa w pył w kolorach jej skina,
**Frag** ściska do kreski jak wyłączony telewizor i puszcza falę po terenie, **Dismember** rozrzuca na części;
Random losuje; dla twoich zabójstw albo każdej śmierci w pobliżu, z regulacją rozmiaru, czasu, koloru i dźwięku), Pop Chams (duch gracza
albo Cubes – ciało rozpryskuje się na wirujące kostki), Totem Animation, Crystal Chams, Trajectories (łuk, kusza,
trójząb, perły, mikstury…), Damage Tint, **Nametags** (jak w bkclient: czarna pigułka z przedrostkiem,
nickiem, kolorowym HP i ikonami przedmiotów z zaklęciami i wytrzymałością; tag płynnie się pojawia i znika), Health Indicator (dokładne zdrowie w sercach
nad graczami, z połówkami i złotymi sercami absorpcji), Entity Glow.

### Shaders
**Shader Sky** – niebo z presetami: Realistic (wolumetryczne chmury, atmosfera, księżyc
z kraterami), Magma, Aurora (kurtyny zorzy), Nebula, Sunset, Ink, Synthwave, Blood Moon, Custom.
Niebo jest liczone do panoram w tle i składane z nich, więc kosztuje mało i nie zależy od
rozdzielczości. Oprócz tego: **Block Reflection** (Normal – odbicia na wodzie i gładkich blokach,
Metal – wypolerowana, satynowa powierzchnia), **Rain Effects** (mokra ziemia w deszczu,
chlapnięcia przy skoku i lądowaniu), **Motion Blur** (rozmycie przy obracaniu kamery, tylko
świat, bez kosztu gdy kamera stoi), **Bloom** (miękka poświata jasnych miejsc), **Shooting Stars**
(spadające gwiazdy ze świecącymi smugami nocą), Color Grading, Ambience, Full Bright, World
Particles (także unoszące się szklane kostki), Sky Lanterns, Glint Color.

**Winter** – realistyczny śnieg bez spadku FPS: płatki niesione wirami powietrza i przechodzącymi
podmuchami, które przelatują przez liście (pod koroną drzew pada go mniej), a pod dachem nie pada
wcale. Leżący śnieg jest częścią samych chunków, więc sięga dokładnie tak daleko, jak rysowany jest świat (także przy
32 chunkach), wszędzie wygląda tak samo i nic nie kosztuje w klatce. Leży na blokach, liściach, schodach, płotach i na całej
ziemi pod drzewami, miękko spływa po stopniach terenu i zwisa z krawędzi, a mgła i niebo mają ten sam kolor, więc końca
świata nie widać. Liście bieleją od szronu, a trawa, paprocie, krzaki i wiosenne liście oraz kwiatki na ziemi są
przysypane (nie są rysowane). W deszczu śnieg zamienia się w mokrą breję, a płatki padają ciężej i szybciej; po deszczu
powoli wraca. Do tego szron na ekranie, który topnieje przy ognisku, chrzęst kroków w śniegu, świąteczne niebo, zimny
odcień, lampki choinkowe i śnieg w menu.

### HUD
Watermark (z logo), Array List (każdy włączony moduł w osobnej, zwykłej kapsule), Keybinds, Potions, Target HUD (twarz gracza albo moba wycięta
z jego tekstury; style Classic i Card – treść wjeżdża z lekkim odbiciem, pancerz wysuwa się spod panelu,
a jedzone jedzenie pulsuje), Custom Indicators (paski zdrowia, głodu, pancerza, powietrza i doświadczenia
z liczbami zamiast ikon), Coordinates, Compass, Clock, Speedrun Timer, Speed, Server Info (ping, TPS),
Performance (FPS i wykres czasu klatki), Keystrokes (z CPS), Inventory, Armor, Item Counter,
powiadomienia (**Dynamic Island** u góry ekranu albo klasyczne dymki), **Staff List** (z bkclient: administracja serwera
z listy graczy, rozpoznawana po randze w prefiksie drużyny albo w nicku z TAB-a – także po polsku i rosyjsku,
małymi kapitalikami i znaczkami z paczek serwerów – z głową gracza, rangą w plakietce, czerwoną dla adminów,
i stanem Online albo Spectator). Wszystko przesuwa się w edytorze HUD, a także **przy otwartym czacie**: chwyć element
i przeciągnij – unosi się z cieniem i szklaną poświatą, a jego krawędzie i środek przyciągają się do brzegów i środka
ekranu oraz do krawędzi innych elementów (z linią w kolorze motywu); tak samo w edytorze HUD.

Cały HUD ma wygląd **bkclient**: szklane
panele z ciemnym wypełnieniem i miękką poświatą koloru motywu od lewej, nagłówek-zakładka zlany z panelem
w jeden kształt (Keybinds, Potions, Cooldowns), wiersze z ikoną i wartością w kolorowej plakietce,
elementy wskakują z lekkim odbiciem, a wiersze rozwijają się i zwijają. Armor to małe pigułki z pierścieniem
wytrzymałości, a nowe moduły to **Cooldowns** (czas odnowienia przedmiotów z pierścieniem), **World Info**
(koordynaty, serwer i TPS w jednej pigułce; przy otwartym czacie kliknięcie kopiuje) i **Player Info**
(FPS i prędkość) oraz **Radar** (gracze wokół ciebie z twarzami, paskiem zdrowia, nickiem i odległością,
obracający się razem z tobą). Dynamic Island to mała pigułka z zegarem po lewej i paskami połączenia
po prawej: na co dzień logo i nazwa, przy powiadomieniu pierścień czasu, kreska i tekst na tle jego koloru,
przy muzyce okładka, tytuł wjeżdżający słowo po słowie i korektor; gdy pokazuje coś innego niż nazwę,
z jej prawego końca wypływa i odrywa się „bańka” z logo. Z bkclient wzięty jest tylko wygląd – napisy,
font i ikony są nasze. Pozostałe elementy HUD (Watermark, Coordinates, Compass, Clock, Speed, Server Info,
Performance, Inventory, Item Counter, Custom Indicators, Target HUD) mają te same panele; widżety Spotify
zostają w swoim wyglądzie. Miękką poświatę koloru motywu wyłącza Settings → Theme → HUD accent glow.

Napis **Aesthetic** na HUD-zie (w Watermarku i na Dynamic Island) **lśni w kolorach motywu**: robi to shader tekstu,
piksel po pikselu – dwa kolory motywu płyną po literach płynnym gradientem, a co kilka sekund przez napis przesuwa
się ukośny błysk z miękką poświatą wokół liter. Zmiana motywu od razu zmienia jego kolory.

**Clock** to karta z tarczą w kolorach motywu: wskazówki idą płynnie, pierścień wokół tarczy wypełnia się sekundami
przez jedną minutę i opróżnia przez następną, a na początku każdej minuty tarcza na chwilę mocniej świeci. Obok
godzina dużymi cyframi, które przewijają się przy zmianie (dwukropek pulsuje co sekundę), a pod nią data w języku
gry i czas sesji. Ustawienia: 24 hour, Seconds (małe sekundy obok godziny), Date, Session i Dial (tarcza); bez daty
i sesji karta robi się niska i zwarta. **Inventory** jest prostsze: same przedmioty w równej siatce na gładkim
panelu, bez tytułu i kafelków – pusty slot to tylko słaba kropka (Empty slots), liczby w rogu, pasek wytrzymałości
pod zniszczonym przedmiotem, a slot, w którym coś się zmieni, na moment rozbłyska kolorem motywu.

**Speedrun Timer** – timer do speedrunów. W nowym świecie stoi na zerze z podpowiedzią „Move to start" i rusza
przy pierwszym kroku (albo skoku). Liczy czas gry: z Pause with game staje, gdy gra jest zapauzowana i między
światami. Wejście do Netheru i do Endu zapisuje międzyczasy (Splits), a bieg kończy się w chwili zabicia smoka
(Finish on dragon kill), najpóźniej gdy lecą napisy końcowe. Najlepszy ukończony bieg jest zapamiętany
(`config/v1zir/speedrun.json`): międzyczasy i czas końcowy pokazują, ile jesteś przed nim (na zielono) albo za nim
(na czerwono), a nowy rekord zmienia czas na złoty.
Po wyjściu i powrocie do tego samego świata bieg idzie dalej, a inny świat zaczyna nowy. Komendy:
`/av timer start` (start albo wznowienie), `/av timer stop`, `/av timer restart` (od zera, rusza przy następnym
kroku) i samo `/av timer` (co się dzieje). Wygląd: mały stoper w kolorach motywu, którego wskazówka obiega tarczę
raz na minutę, czas dużymi cyframi, które przewijają się przy zmianie, i mniejsze setne obok. Ustawienia: Start on
move, Pause with game, Decimals (0–3 miejsca po przecinku), Splits, Personal best i Restart key.

**Chat** (domyślnie włączony) – czat jak w bkclient: każda wiadomość to zaokrąglony dymek, twoje po prawej
w kolorze motywu, cudze po lewej w ciemnym szkle (z kolorami z wiadomości), wjeżdżają ze swojej strony
z lekkim odbiciem i bledną u góry; przy otwartym czacie wszystkie, płynnie przewijane, a pole wpisywania
to szklana pigułka z przyciskiem wysyłania. Linki i komendy klika się na dymku. Zamknięty czat pokazuje
tylko ostatnie 10 sekund, jak zwykły. Szerokość, wysokość i wielkość tekstu ustawia się w module.

**Browser** – mała przeglądarka Chromium na HUD z podglądem strony na żywo i skrótami do wyszukiwarki,
YouTube i Discorda; jej rozmiar idzie za oknem gry (Width – procent szerokości ekranu, strona w 16:9),
a strona ma w niej układ jak na komputerze, pomniejszony do okna (Page width, domyślnie 1280 px). Przy otwartym czacie kliknięcie w okno powiększa je na cały ekran, gdzie się w nim
klika, przewija i pisze (pasek z wstecz, dalej, odśwież i adresem); Escape zmniejsza je z powrotem.
Silnik to wbudowany MCEF Modern, a **Chromium jest w samym modzie** (dla 64-bitowego Windowsa): przy pierwszym
włączeniu zostaje tylko rozpakowany z jara do `config/mcef-modern`, nic się nie pobiera. Na innych systemach
pobiera się przy pierwszym włączeniu (ok. 150 MB). Do gry trafia tylko ta część strony, która się zmieniła,
a strona, której nie widać (inny ekran, ukryty HUD), rysuje się raz na sekundę, więc nie zabiera klatek.
Wyjście z gry czeka na zamknięcie Chromium najwyżej kilka sekund.

**Discord alerts** (w module Browser, domyślnie włączone) – gdy ktoś napisze do ciebie na Discordzie, w grze
pojawia się dymek z jego zdjęciem, nickiem i treścią; kliknięcie otwiera tę rozmowę w przeglądarce na cały ekran,
a przycisk Discord w oknie przeglądarki pokazuje liczbę nieprzeczytanych. Bez bota i bez tokena: Discord działa
w tle w przeglądarce moda, zalogowany raz na twoje konto, a mod pokazuje powiadomienia, które Discord i tak by
wyświetlił (wiadomości prywatne i wzmianki, według twoich ustawień powiadomień w Discordzie). Kiedy Discord
Overlay dostaje już wiadomości z aplikacji Discord, te z przeglądarki się nie dublują.

**Discord Overlay** (ikona Discorda, HUD → Media, domyślnie włączony) – Discord w grze bez bota, bez logowania
i bez tokena. Status na profilu (Rich Presence), jak w innych klientach: „Gra w Aesthetic Visuals”, menu, świat
albo serwer, czas gry i logo moda, przez aplikację Discord na komputerze (Windows, Linux, macOS); ID aplikacji
Discorda moda jest publiczne i wpisuje się je raz w `discord-presence.properties` w głównym katalogu projektu.
Wiadomości z Discorda przychodzą w grze jako powiadomienia z ikonką Discorda: mod bierze je
z aplikacji Discord na twoim komputerze, czytając powiadomienia, które Discord i tak pokazuje w Windowsie
(w Discordzie muszą być włączone powiadomienia na pulpicie). Kliknięcie powiadomienia albo ikony Discorda w prawym
górnym rogu Click GUI i menu głównego otwiera bardzo zaokrąglone okno z twoim Discordem na żywo: klikasz,
przewijasz i piszesz w nim jak w prawdziwym oknie (zielona kropka = wiadomości przychodzą, liczba = nowe
wiadomości). Wyłączony moduł chowa ikony Discorda i nie pokazuje powiadomień. Nakładkę samego Discorda włącza się
i wyłącza w Discordzie (Ustawienia użytkownika → Nakładka w grze), mod jej nie zmienia. Wiadomości i okno działają
na Windowsie 10 i 11. Gdy coś nie działa, mod raz na grę mówi dlaczego (dymek otwiera poradnik). Więcej:
poradnik w module (Guide) i [docs/discord.md](docs/discord.md).

**Window Screen** (z bkclient) – aplikacja otwarta na Windowsie (Spotify, Discord, przeglądarka…) wisi w świecie
jako okno na żywo, w ciemnej szklanej ramce z obwódką w kolorach motywu. Aplikację wybiera się z listy otwartych
(App); okno zawisa przed tobą, a klawisz Place przenosi je tam, gdzie patrzysz. Celujesz w nie i klikasz: klik
trafia do aplikacji, a z Move cursor kursor aplikacji idzie za twoim celownikiem. Tylko na Windowsie.
Na liście App są tylko aplikacje z otwartym oknem (jak w Alt+Tab): procesy działające w tle, bez okna albo
zminimalizowane do zasobnika się nie pokazują. Po kliknięciu gra zostaje na wierzchu, nawet gdy aplikacja
(przeglądarka, Spotify, Discord) próbuje wyskoczyć przed nią.

**Window HUD** – to samo co Window Screen, ale na HUD: okno aplikacji na żywo w szklanym panelu, z nazwą
aplikacji i tytułem okna na pasku. Przy otwartym czacie **kliknięcie okna płynnie powiększa je na środek ekranu**
(gra lekko przyciemniona, czat dalej widać na dole) i tam działa jak zwykłe okno: klik (lewy i prawy),
przeciąganie i kółko myszy trafiają do aplikacji. Z powrotem na miejsce wraca przyciskiem `–` na pasku, kliknięciem
obok okna albo po zamknięciu czatu (Esc). Na swoim miejscu za pasek przesuwa się cały panel, a kółko myszy
przewija aplikację bez powiększania. Ustawienia: Click to enlarge (wyłączone = okno działa od razu na swoim
miejscu, jak wcześniej), Enlarged width (szerokość po powiększeniu, % ekranu), szerokość na miejscu (Width),
Capture FPS i przezroczystość (Opacity). Tylko na Windowsie.
Po kliknięciu w powiększone okno **aplikacja dostaje też klawiaturę**: piszesz w niej (Enter, Backspace,
strzałki, Tab, a Ctrl+V wkleja schowek), a gra nic nie robi z tymi klawiszami. Esc oddaje klawiaturę czatowi.

### Messages – emotki
W naszym czacie (Messages) emotki jak na Discordzie: `:sob:`, `:skull:`, `:heart:` i reszta nazw z Discorda
(ok. 1900 emotek). Dwukropek i dwie litery otwierają nad polem pisania listę pasujących emotek (strzałki
wybierają, Tab albo Enter wstawia), a `:nazwa:` zamienia się w emotkę od razu po wpisaniu drugiego dwukropka.
W dymkach, podglądzie rozmowy i powiadomieniach emotki są kolorowe. Czat Minecrafta zostaje bez zmian.

### Spotify
Bez konfiguracji: Windows 10/11 (systemowe sterowanie multimediami), macOS (aplikacja Spotify)
i Linux (`playerctl`). **Spotify** (HUD) – okładka, tytuł, wykonawca, pasek postępu, przyciski
działające przy otwartym czacie, style Card i Compact. **Spotify Lyrics** – zsynchronizowane
teksty z LRCLIB (zapisywane w `config/v1zir/lyrics`) w presetach **Window** (kliknięcie okładki
w rogu pokazuje na kilka sekund widok odtwarzacza), **3D** i **Karaoke**. Napisy 3D zostają w świecie
tam, gdzie się pojawiły, pojawiają się przed graczem z wyprzedzeniem jego ruchu, obracają się do
kamery także z góry i z dołu i są zawsze na wierzchu (przez bloki i nad ręką); style **Scatter**
(każde słowo w innym miejscu, świecące w kolorze okładki), Shine i Extruded. W Window i Karaoke podświetlenie
**Read**: linijka jest przyciemniona, a rozjaśnia się tylko śpiewane słowo i potem gaśnie, jakby ktoś czytał.
W Karaoke śpiewana linijka pokazuje się na **Dynamic Island** (jak w bkclient): przyciemniona, z jasnym
wypełnieniem tam, gdzie już zaśpiewana, poprzednia ucieka w górę, a dłuższa przewija się w trakcie. Tekst nad
hotbarem jest domyślnie wyłączony (ustawienie Text over hotbar).

### FPS Booster (Settings, domyślnie włączony)
Więcej FPS bez żadnej zmiany w wyglądzie gry. Najwięcej daje **HUD at screen rate**: przy setkach klatek na sekundę HUD
nie jest składany i rysowany w każdej z nich, tylko tak często, jak monitor pokazuje nowy obraz (najmniej 120 razy na
sekundę), a pozostałe klatki nakładają gotowy obrazek na świat. Świat, celownik, ręka, nazwy i ramki nad bytami są
rysowane w każdej klatce jak zawsze. **Fast GUI layers** przyspiesza układanie warstw całego GUI gry. Do tego ukrywanie
bytów i bloków z zawartością schowanych za ścianami, odcinanie z dystansu tekstu na znakach, wzorów banerów, przedmiotów
w ramkach i stojaków, limit nowych cząsteczek, 30 FPS gdy okno jest w tle i brak renderowania po zminimalizowaniu,
rozłożone wgrywanie chunków (bez przycięć przy ładowaniu), a przy wchodzeniu do świata (ekran ładowania i pierwsze
sekundy) chunki wgrywają się cztery razy szybciej, bo nikt jeszcze nie gra, więc teren pokazuje się od razu. Każdą część
można wyłączyć osobno w ustawieniach modułu; przy Sodium, Entity Culling, More Culling, Dynamic FPS czy Exordium
odpowiednie części same się wyłączają.

### Anti Crash (Settings → Client, domyślnie włączony)
Gra nie pada, gdy serwer wyśle coś, co by ją zawiesiło albo wywaliło: zalew cząsteczek (np. dwa miliardy
naraz) dostaje najwyżej 2000, wybuch czy prędkość, które wyrzuciłyby gracza poza świat, są odrzucane,
teleport w miejsce, w którym gra nie może być, jest cofany, zalew dźwięków jest przycinany, a wiadomość,
tytuł albo nagłówek listy graczy większy, niż wysyła ktokolwiek naprawdę, nie jest pokazywany (w czacie
zostaje o tym linijka). Byt, którego nie da się narysować, jest pomijany zamiast crasha, a moduł tego moda,
który rzuci błąd, sam się wyłącza z powiadomieniem. Każdą osłonę można wyłączyć osobno, tak jak powiadomienia.

Wszystkie funkcje są czysto wizualne.

## Budowanie

Wymagane: **JDK 21** i internet (Gradle pobiera Fabric Loom, mapowania Yarn i Minecrafta).

```
./gradlew build        # Linux / macOS
gradlew.bat build      # Windows
```

Gotowy plik: `build/libs/v1zir-visuals-1.0.0.jar` → wrzuć do folderu `mods` razem z
**Fabric API** dla 1.21.11. Test w środowisku deweloperskim: `./gradlew runClient`.

Automatyczny test klienta: `./gradlew runClientGameTest` uruchamia prawdziwego klienta, przechodzi
przez ekran blokady i menu główne, wszystkie presety nieba, odbicia i deszcz, HUD i Click GUI, a zrzuty ekranu zapisuje w
`build/run/clientGameTest/screenshots`. To samo robi GitHub Actions przy każdym PR (artefakty
`v1zir-visuals-jar` i `dev-client-screenshots`).

Konfiguracja zapisuje się w `config/v1zir/config.json`.

## Struktura

```
render/              renderer: pipeline'y, SDF kształty i tekst, rozmycie tła, sky
  font/              silnik fontów SDF (stb_truetype), atlasy, ikony Lucide
  sky/               Shader Sky + tło menu
  world/             efekty 3D (Target ESP, kółka, kapelusz, smugi, cząsteczki)
gui/menu/            menu główne, ekran blokady i menu pauzy
gui/custom/          wygląd menu gry (przyciski, listy, napisy, ekwipunek)
gui/clickgui/        Click GUI (na ekranie i w świecie: WorldGui) i edytor HUD
gui/hud/             renderowanie HUD i powiadomienia
module/              moduły i ustawienia
optimize/            to, z czego składa się FPS Booster
mixin/               podpięcia do Minecrafta
assets/v1zir/shaders GLSL: sky_lib.glsl (wszystkie presety nieba), kształty SDF, tekst SDF, blur
```

Licencje dołączonych fontów: zobacz `LICENSE-ASSETS.md`.

## Podziękowania

- **Przeglądarka w HUD** działa dzięki modowi **MCEF Modern** autorstwa **DimasKama** (na bazie MCEF od montoyo i
  CinemaMod Group), wbudowanemu w moda – nie trzeba niczego doinstalowywać. Licencja LGPL-2.1,
  https://github.com/DimasKama/mcef-modern
- **Emotki w Messages**: grafiki **Twemoji** (Twitter, Inc i współtwórcy, CC-BY 4.0), dane emotek z **emoji-data**
  (Cal Henderson, MIT) i skróty w stylu Discorda z **emojibase** (Miles Johnson, MIT).
- **bkclient** (Copyright (c) 2026 bkclient): część animacji i wyglądu jest zaadaptowana z jego kodu, za zgodą jego
  licencji, ze zmianami (lista w `THIRD_PARTY_NOTICES.md`, licencja w `LICENSE-bkclient.txt`): animacje i style
  Classic i Card w Target HUD, TNT Timer, Pets, Pop Chams Cubes, Kill Effects Dismember i fala skanu we Frag, Emotes
  (koło i odtwarzanie; same emotki są nasze), tryby Target ESP z bkclient, Characters, pety z modelami i kosmetyki
  z bkclient (z jego modelami, teksturami i animacjami postaci, petów i kosmetyków).
- **LiquidGlassMC** (ReGlass) autorstwa **RedxAx i Okil6**, licencja MIT (`LICENSE-LiquidGlassMC.txt`): liquid glass
  w stylu Glass (Click GUI, hotbar, ekwipunek, przyciski, suwaki, pola tekstowe, HUD, czat i menu pauzy) jest
  zaadaptowany z jego shadera i ustawień, ze zmianami (lista w `THIRD_PARTY_NOTICES.md`).
- Szczegóły i licencje: `THIRD_PARTY_NOTICES.md`.
