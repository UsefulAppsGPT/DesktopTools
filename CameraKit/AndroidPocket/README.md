# CameraKit Pocket — Android prototyp

Nativní Android aplikace (Java), oddělená od Windows EXE. Pro lokální sestavení: Android Studio, JDK 17, Android SDK 35, Gradle 8.9, Android Gradle Plugin 8.7.3. Min SDK 26, target SDK 35. Gradle wrapper ani podpisové klíče nejsou součástí.

# 0.3-dev — hromadné předávání SwissTransferu

Tento zdrojový projekt navazuje na Android prototyp 0.2. PC aplikaci nemění. APK ještě nebylo sestaveno. Žádné soubory ani odkazy nejsou automaticky odesílány na server.

## Použití po sestavení a instalaci testovacího APK
1. V DJI Mimo stáhni krátké necitlivé video do telefonu.
2. V Pocketu klikni na „Přidat video z telefonu“ a vyber soubor. Pocket uloží pouze identifikaci souboru a katalogová metadata pomocí systémového výběru (SAF). Vyžaduje poskytovatele s trvalým oprávněním ke čtení; video neduplikuje.
3. U záznamu můžeš upravit název, kategorii a přidat ručně získaný YouTube odkaz. Video zůstává beze změny. Datum pochází z názvu DJI, jinak z data importu.
4. Zvol „Odeslat originál přes SwissTransfer“. Android otevře výběr aplikací. Pokud SwissTransfer podporuje daný typ souboru, vyber ho a potvrď přenos v něm. Pokud se nezobrazí, otevři SwissTransfer a přidej soubor ručně.
5. Po dokončení přenosu zkus sdílet text s odkazem do CameraKit Pocket. Pokud to SwissTransfer neumožňuje, zkopíruj odkaz a v Pocketu použij „Vložit odkaz SwissTransfer“. Vyber příslušné video, případně doplň datum platnosti a potvrď uložení.
6. Import CameraKit JSON z PC nyní slučuje záznamy podle ID a zachovává místní videa a lokálně upravené odkazy SwissTransfer. Neprovádí síťovou synchronizaci ani deduplikaci podle obsahu mezi PC a mobilem.

## Sestavení na GitHubu (bez notebooku)
- Umísti obsah projektu (kromě `.github`) do `CameraKit/AndroidPocket/` v existujícím repozitáři DesktopTools. Soubor `.github/workflows/pocket-debug.yml` patří do kořene repozitáře, nikoli do složky AndroidPocket.
- Workflow je ručně spouštěné, pouze čte repozitář a vytváří testovací APK jako GitHub Actions artifact. Po nahrání souborů spusť Actions → CameraKit Pocket test APK → Run workflow.
- Po úspěchu stáhni artifact `CameraKit-Pocket-debug`, rozbal ZIP a najdi `app-debug.apk`. Instaluj pouze z vlastního ověřeného běhu. Pokud workflow selže, předej log; nepovažuj testovací APK za stabilní vydání.
- Debug podpis se může mezi běhy změnit a Android potom nepovolí přímou aktualizaci. Neodinstalovávej aplikaci s daty jen kvůli novému testovacímu APK. Pro trvalé vydávání je nutný stálý podpisový klíč pod kontrolou vlastníka a plán záloh. Nevkládej soukromé klíče, osobní katalogy, videa ani OAuth údaje do repozitáře.

## Kontroly a omezení
- 25 kontrol validace odkazů a 13 kontrol limitu velikosti dávky prošlo pod místním JDK; Java syntaktická analýza, XML a YAML prošly. Android typová kontrola ani lint zde neproběhly. Android SDK není dostupné, takže sestavení APK ani skutečný test na zařízení neproběhly. GitHub workflow je připravené, nebylo spuštěné. 
- SwissTransfer API ani automatický upload nejsou použity. Kompatibilita share intentů se skutečnou verzí SwissTransferu se musí ověřit na telefonu. Datum expirace zadává uživatel a není kontrolováno serverem.
- Android aplikace nemá INTERNET permission, nenačítá cizí HTML, nepoužívá YouTube OAuth. YouTube upload a synchronizace na Androidu zatím chybí. Místní videa se přidávají ručně po jednom. Přesun nebo smazání zdrojového souboru může zneplatnit přístup.
- Před běžným používáním prověř: import → předání SwissTransferu → přijetí odkazu → restart → opětovný import PC JSON → zachování odkazu, expirace, neplatná doména, zrušení dialogu, rotace, nedostupný soubor a velké video. Testy prováděj pouze s necitlivými soubory.

## Novinky 0.3: více videí v jednom přenosu
- Označ 1–50 místních videí a zvol „Odeslat výběr“. Při výběru z jiného filtru zůstávají označená videa vybraná, jejich počet je zobrazen. Android použije ACTION_SEND pro jedno a ACTION_SEND_MULTIPLE pro více videí; URI předává pouze s dočasným oprávněním ke čtení.
- Před předáním se kontroluje čitelnost souborů a známá velikost (nejvýše 50 GB v desetinných jednotkách). Neznámé velikosti vyžadují kontrolu v cílové aplikaci. Žádné soubory se nekopírují do katalogu.
- Rozpracovaný seznam ID přetrvá restart. Neznamená, že přenos byl skutečně vytvořen, dokončen ani že uživatel vybral SwissTransfer. Klepnutím na stav lze rozpracovaný výběr zapomenout. Nový přenos jej nahradí po upozornění.
- Sdílej hotový odkaz zpět nebo jej vlož ručně. Rozpracovaná videa jsou předvybrána jako návrh; ověř seznam a výslovně potvrď přiřazení. Jeden odkaz lze přidat k více položkám. Před přepsáním existujících odkazů je upozornění. Datum expirace zadá uživatel, bez potvrzení poskytovatelem se automaticky neodhaduje.
- Přibyly filtry bez platného originálu, vypršelé odkazy, místní videa a místní přehrávání. Úpravy názvu, aktivity a YouTube odkazu provedené v 0.3 se při importu shodného ID z PC zachovají. Změny z dřívější verze bez nového příznaku nelze takto zpětně identifikovat.
- Přenos není ověřen na skutečném zařízení. Zejména ověř podporu ACTION_SEND_MULTIPLE ve SwissTransferu, přístup k URI po přepnutí aplikace, návrat sdíleného textu, zrušení výběru, restart, opakované importy, zápis dávky, datum expirace, případ přenosu nad 50 GB a chybějící soubor. Při nepodporované dávce použij jednotlivý přenos nebo ruční výběr v SwissTransferu.
- Zatím žádné přímé API, internetové oprávnění, YouTube upload, synchronizace ani automatické aktualizace. Debug APK není stabilní distribuce. Pokud již máš testovací APK s jiným klíčem, neodinstalovávej jej bez zálohy: 0.3 zatím nemá úplný export místního katalogu včetně oprávnění k souborům.
