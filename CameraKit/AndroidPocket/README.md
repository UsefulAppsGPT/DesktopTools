# CameraKit Pocket 0.13.2 Liquid Glass (vývojová varianta)

Aktuální změny, omezení, testy a postup sestavení: [SECURITY_REPORT.md](SECURITY_REPORT.md). Níže jsou historické poznámky k 0.13-dev; instalační funkce již byly odstraněny.

# CameraKit Pocket 0.13-dev

## 0.13-dev – Diamond upgrade (Android)

Vývojový projekt, nikoli sestavené APK. Android build a lint musí projít na GitHubu, potom test na Moto G84. Trvalý podpis a OAuth stále nevyřešeny. Nové externí knihovny: AndroidX Media3 Transformer 1.5.1 a ZXing core 3.5.3 (QR lokálně).

- Detail videa: kompatibilní kopie MP4 H.264/AAC přes Media3. Výsledek se vytvoří v cache a nabídne ke sdílení; ulož ho jinam. Původní soubor se nemění. 4K/HDR, přehratelnost v Instagramu a kompatibilitu kodeku musí prověřit zařízení. Konverze není zaručená; neodstraňuje se žádný originál. Cache se může vyprázdnit.
- Kalendář: měsíční mřížka, počty videí v jednotlivých dnech a filtr na datum. QR kódy pro platné odkazy, bez síťové služby, s upozorněním na soukromí. Widget na plochu: pouze počty videí a YouTube odkazů, klik otevře Pocket.
- USB: systémový výběr souboru z kamery, SD či USB, pokud Android zařízení zpřístupní; kopie do vybrané složky. Nejde o implementaci vlastního MTP/PTP ovladače. Pak zvol kabelovou složku a naskenuj ji v Pocketu.
- Zálohy originálů: jednotlivě přes systémové Uložit jako (může nabídnout cloud), hromadně do vybrané složky/USB. Nové soubory mají náhodný prefix, velikost se kontroluje, pokud ji zdroj hlásí, výsledek se znovu čte a porovnává pomocí SHA-256. Neověřený/částečný soubor může zůstat v cíli; nepovažuj jej za zálohu. Cloudový poskytovatel může vracet lokální cache; úspěšné vzdálené uložení ověř v cílové aplikaci. Žádné automatické mazání.
- YouTube resume: při novém přenosu se před založením relace vypočte SHA-256. Relace se uloží před první dávkou bajtů do soukromého no-backup souboru šifrovaného AES-GCM s Android Keystore. Po přerušení nebo restartu lze ručně znovu autorizovat stejný Google účet a pokračovat po kontrole SHA-256, velikosti a MIME. Dotaz na stav využije původní relaci, nikdy nevytváří druhý upload při resume. Pokud relace vyprší nebo výsledek není jasný, ověř Studio. Token se neukládá na disk. Při výpadku před získáním relace nelze bezpečně pokračovat automaticky.
- Dávka YouTube: vyber místní videa bez odkazu a nejasného pokusu; jedna společná volba Made for Kids musí odpovídat všem. Po schválení účtu se videa nahrávají po jednom, další jen při otevřeném Pocketu po potvrzeném úspěchu předchozího. Chyba, stop nebo opuštění aplikace vyprázdní čekající frontu. Běžící upload může pokračovat na pozadí. Fronta ani token se neukládají. Identické kopie evidované jako různé položky nejdřív porovnej; dávka nepředstavuje úplný deduplikátor podle obsahu.
- PC sync: v obou aplikacích export/import soukromého CameraKit-Sync JSON (formát CameraKitLinkSync, verze 1, řádky sha256/youtube/original/expiry). V Pocketu označ max. 50 místních videí; obě strany spárují soubory podle SHA-256, doplní jen chybějící odkazy, nepřepíšou stávající ani nejasné YouTube pokusy. Viditelnost importovaného YouTube odkazu není ověřená. Nevyměňují se originály, přihlášení ani celé metadata. Soubor lze přenést kabelem nebo ručně přes soukromý cloud; není to živá synchronizace.

Testy v CI: zachováno 282 kontrol, přidáno 14 ArchiveRules, 8 ResumeRules, 12 BatchRules = 316 čistě JVM kontrol. V lokálním prostředí proběhly všechny, syntaktická kontrola 25 Android Java souborů a validace XML/YAML. Není to ověření nativní kompilace ani end-to-end integrace.

Níže jsou starší poznámky k předchozím verzím. Pokud se liší, platí nejnovější sekce.

Zdrojový projekt Android, navazuje na 0.11-dev. Není sestavené APK. Windows verze není změněna.

## Novinky v 0.12-dev – kabelové kopie
- Samostatný výběr složky pro kabelové kopie vedle původní složky DJI. Po dokončení kopírování do telefonu (např. Movies/CameraKit) použij Videotéka → Najít videa z kabelu. Po potvrzení až 50 přímých MP4/MOV/M4V bez nutnosti prefixu DJI. Není to MTP klient, přímé ovládání kamery, automatické kopírování, sledovač složky ani sken celého telefonu. Pokud je připojená kamera/USB disk pouze dočasně dostupný, nejprve zkopíruj do telefonu. Originály se nemažou ani neupravují.
- Duplicity URI a document ID se nadále přeskočí. Pro dvě vybrané místní položky je v Přenosech ruční porovnání celého obsahu SHA-256, mimo UI vlákno. Stejný hash značí stejný přečtený obsah, nikoliv shodu obrazu po překódování. Porovnání může být pomalé, nic automaticky neslučuje a neověřuje stabilitu souboru měněného při čtení. Kopírování nejprve dokonči.
- Detail → Technické údaje a kodek: video MIME, dostupné rozměry, snímková frekvence, bitrate, profil a jméno systémem nalezeného dekodéru. Chybějící údaje se nezobrazí. Jde o diagnostiku, ne o úplný test dekódování; Pocket nekonvertuje H.265/HEVC ani jiné formáty. Přehrávání otevře systémový výběr přehrávače. Generický MIME je u podporované přípony ověřen pomocí video stopy, a použije se odpovídající MIME pro YouTube. SwissTransfer může mít vlastní omezení. Prázdný soubor se odmítne, ale není zaručeno rozpoznání každého neúplného přenosu.
- Datum: rozpoznaný název má přednost, jinak validní datum z vložených metadat videa, jinak datum importu. Metadata mohou být změněna exportem; datum lze upravit ručně.
- 31 nových samostatných kontrol JDK (celkem 282); Android build, lint, přehrávání, USB/SAF a upload zatím neověřeny. Žádné nové oprávnění. Trvalý podpis, OAuth a feed zůstávají nedokončené.

## Novinky v 0.11-dev – chytrý import a ochrana uploadu
- Nastavení → Vybrat složku DJI: systémový výběr složky s trvalým oprávněním pouze ke čtení. Videotéka → Najít nová DJI videa: kontrola přímých souborů ve zvolené složce, bez procházení podsložek. Přijímá video MIME a název DJI_*.MP4/MOV bez ohledu na velikost písmen. Po potvrzení importuje nejvýše 50 položek; kontrola má limit 10 000 řádků. Nejde o přímé spojení s kamerou ani automatický sledovač složky. Skutečné názvy a umístění exportů DJI Mimo je nutné ověřit na telefonu; pro ostatní soubory použij ruční import. Původní soubory se nekopírují ani nemažou.
- Duplicity dokumentů se rozpoznávají podle authority a document ID tam, kde je poskytovatel zpřístupňuje, i mezi ručním výběrem a složkou. Nejde o hash obsahu a jiná kopie nebo URI od jiného poskytovatele může být importována znovu. Staré oprávnění ke složce zůstává kvůli dříve připojeným videím; lze odebrat systémem, ovšem s dopadem na přístup k originálům. Pokud první dávka obsahuje mnoho poškozených souborů, může být třeba použít menší složku nebo ruční import.
- Nastavení → Podmínky YouTube uploadu: výchozí neomezená Wi-Fi (bez VPN a mobilního transportu), alespoň 20 % baterie, volitelně pouze při připojeném napájení. Podmínky se kontrolují před autorizací, před startem a během přenosu. HTTP požadavky jsou vázané na zvolenou síť pomocí Network.openConnection; při výpadku není automatický přechod na jinou síť. Průběžná kontrola je intervalová (500 ms při zpracování), není absolutní garancí nulového využití dat při změně stavu sítě nebo během blokujícího I/O. Při porušení podmínek se upload zastaví s dosavadní ochranou nejasného pokusu; před opakováním zkontroluj YouTube Studio. Google autorizace sama používá vlastní síťovou vrstvu. Oprávnění ACCESS_NETWORK_STATE je nově potřebné. Bez automatického plánování, obnovení po restartu nebo uploadu bez potvrzení. SwissTransfer tímto nastavením není řízen.
- 30 nových kontrol pravidel, celkem 251 JDK kontrol. Syntaktický parser prošel pro všechny Java soubory; Android build, lint, přístup ke složce a síťové chování na skutečném zařízení nejsou ověřené. Trvalý podpis, OAuth a feed zůstávají nedokončené.

## Novinky v 0.10-dev – experimentální updater
- Nastavení nabízí kontrolu stabilního kanálu, stažení po potvrzení, ověření a otevření systémové instalace po druhém potvrzení. Nic se nestahuje bez kliknutí, nic se neinstaluje potichu. Kontrola je mimo UI vlákno. Během aktivního uploadu, nevyřízeného výsledku, autorizace nebo zápisu katalogu se instalace neotevře.
- Nový kontrakt pro GitHub feed viz UPDATER_KONTRAKT.md. Feed zatím není ověřený ani publikovaný touto změnou. Pouze přesná adresa našeho repozitáře, HTTPS, omezený seznam přesměrování GitHub CDN, limit 100 MiB, kontrola velikosti a SHA-256, novější versionCode, stejný applicationId a sada podpisových certifikátů. Ladicí APK a změny podpisu jsou blokované. Android provede vlastní ověření a vyžádá potvrzení instalace. Manifest nemá samostatný kryptografický podpis: autenticita instalovaného kódu závisí na trvalém APK podpisu. Windows Ed25519 systém není tímto změněn.
- Dočasné APK je pouze v soukromé cache, před instalací se znovu ověří; nedokončené stažení se maže. Při zániku Activity je nutné znovu zkontrolovat aktualizaci. FileProvider poskytuje jen výslovně předaný soubor instalátoru. Nové oprávnění REQUEST_INSTALL_PACKAGES; uživatel ho musí pro instalaci povolit v Androidu. Bez automatického rollbacku, protože návrat na nižší versionCode Android standardně blokuje.
- 44 nových JDK kontrol pravidel updateru, celkem 221. Android sestavení, PackageManager ověření a instalace nebyly provedeny. Důležité: trvalý klíč zatím nebyl vytvořen, feed se nesmí publikovat s dočasným debug klíčem. Viz dokumentace.

## Novinky v 0.9-dev – experimentální přenos na pozadí
- Uživatelem výslovně potvrzený upload běží v neveřejné službě Android `dataSync` (foreground service), nikoliv v životním cyklu Activity. Umožňuje zhasnout displej nebo přepnout aplikaci, ale Android, úspora baterie, síť či vypršení tokenu mohou přenos přerušit. Přenos se nespouští po restartu ani bez potvrzení. Jeden upload najednou; během něj jsou úpravy katalogu blokované.
- Oznámení obsahuje procenta a akci Zastavit; neobsahuje název, URI ani odkaz. Android 13+ může vyžadovat povolení oznámení (tlačítko v Nastavení). Při zamítnutí používej sekci Přenosy. Částečný wake lock s limitem šesti hodin, uvolňovaný v finally. Android 15 může službu časově omezit; onTimeout vyžádá zastavení.
- OAuth token a URI úlohy jsou pouze v paměti. Před startem se uloží značka nejasného pokusu; služba zapíše dokončený výsledek do soukromých SharedPreferences. Po návratu aplikace se ověřený neveřejný odkaz atomicky doplní ke správnému záznamu. Jiný existující odkaz se nepřepíše. Při chybě zápisu se nový upload blokuje, dokud není výsledek vyřešen. Samotné video se nemění.
- Nejasný výsledek se nikdy automaticky neopakuje. Kontrola YouTube Studio zůstává nutná. Zastavení není smazání již přijatého videa. Žádné automatické obnovení po zabití procesu, žádné obnovení vypršeného OAuth tokenu, Wi-Fi-only zatím není vynuceno.
- Nová oprávnění: FOREGROUND_SERVICE, FOREGROUND_SERVICE_DATA_SYNC, POST_NOTIFICATIONS, WAKE_LOCK. Android OAuth, trvalý podpis a updater stále vyžadují další ověření / implementaci. SwissTransfer zůstává poloautomatický. Verze Windows beze změny.
- 23 nových kontrol validace výsledku a průběhu, celkem 177 samostatných kontrol JDK. Android služba nebyla sestavena ani spuštěna.

## Novinky v 0.8-dev
- Alba podle aktivity (normalizace velikosti písmen, diakritiky a mezer), včetně počtů a kombinování s vyhledáváním a filtry. Nejde o nové ručně vytvářené složky.
- Filtry Bez YouTube a Chybějící originál, kontrola dostupnosti připojených originálů po dávkách do 100 mimo UI vlákno. Stav je pouze výsledek poslední kontroly v otevřené aplikaci, nikoliv důkaz odstranění souboru. Další stisk kontroluje další dávku.
- Připojení náhradního URI i k existujícímu záznamu, zachování názvů, dat a odkazů, návrat původní hodnoty při chybě zápisu. Uživatel ověřuje, že jde o stejné video; shoda obsahu ani nové rozlišení se neověřují.
- Odebrání z katalogu po potvrzení: neodstraňuje místní ani online soubor, uvolní pouze nepotřebné oprávnění. Rozpracované přenosy a nejasné YouTube pokusy je nutno nejprve vyřešit.
- Sdílení odkazů výběru (i položek bez lokálního originálu), po potvrzení; SwissTransfer stále vyžaduje místní soubory. Přeskočí videa bez použitelného odkazu.
- Přehled volného místa interního úložiště, upozornění při méně než 5 GB a orientační součet evidovaných velikostí. Nejde o skutečnou obsazenost Pocketu ani o velikost na jednotlivých SD kartách.
- Stav nejasného pokusu o upload se ukládá i do katalogu a přenosné zálohy; při obnově zůstává varování zachováno. Starší značky z Preferences jsou zohledněny. Stav neznamená automatické ověření serveru; před dalším pokusem je nutné zkontrolovat Studio. Starší zálohy bez značky neumožňují zpětně určit nejasný pokus.
- Žádné nové oprávnění ani nový přenos na pozadí. Přiložen postup pro dlouhodobý podpis; klíč se negeneruje ani nepřikládá.

## Novinky v 0.7-dev
- Hromadný import až 50 videí přes Android systémový výběr. Odmítnuté a již evidované URI se přeskočí, výsledný katalog se uloží atomicky. Kontrola duplicit se týká URI, nikoliv shody obsahu. Originály se nekopírují ani nemažou.
- Souhrn počtu videí, YouTube odkazů, oblíbených a připojených originálů. Počty neověřují dostupnost online ani fyzickou existenci souboru.
- Řazení podle data, názvu, známé velikosti a délky. Vyhledávání podle všech slov v libovolném pořadí bez diakritiky.
- Rozlišení nově importovaných videí z metadat, včetně otočení o 90/270 stupňů. Staré položky zůstávají zachovány, rozlišení se jim automaticky nedoplňuje.
- Přehled uložených přenosů seskupený podle shodného odkazu na originál; zobrazení zadané platnosti a kopírování odkazu. Není to online ověření ani úplná historie nahrazených odkazů.
- Kopírování odkazů z detailu, větší dotykové cíle (48 dp).
- Žádná nová služba ani oprávnění v manifestu; nahrávání na YouTube, SwissTransfer a zálohování zůstávají jako v 0.6.

## Zachované funkce z 0.6
- Videotéka, Přenosy a Nastavení mají samostatné sekce se spodní navigací. Kompaktní karty a nabídka Detail místo dlouhých řad tlačítek. Výběr pro SwissTransfer zůstává mezi sekcemi.
- Lokální náhledy videí vznikají mimo UI vlákno, na Androidu 8.1+; omezená paměťová cache a fronta. Nepodporovaný kodek nebo nedostupný soubor zobrazí symbol přehrávání. Náhled se neodesílá na internet.
- Datum se u nových importů čte také z běžných názvů screen-, VID_ a video-, jinak datum importu. Délka se pokusí načíst z metadat. Staré údaje se automaticky nepřepisují; datum lze upravit v Detailu. Při sloučení se ručně upravené datum zachová.
- SwissTransfer přijímá webové i mobilní odkazy (www.swisstransfer.com/d/… a swisstransfer.infomaniak.com/dl/…), také text obsahující odkaz. Při neplatném vstupu dialog zůstane otevřený. Dávky a přiřazení odkazu zůstávají poloautomatické.
- Zachováno zálohování katalogu JSON, obnova bez přepsání existujících položek, znovupřipojení originálu a oblíbené. Záloha není šifrovaná a nezahrnuje videa ani oprávnění k souborům; nesdílet veřejně.
- YouTube modul převzat z 0.5.1-dev. Jeden upload najednou, dva explicitní kroky potvrzení, požadovaná viditelnost unlisted, automatické uložení odkazu pouze při potvrzeném výsledku s touto viditelností. Při nejasném výsledku zkontrolovat Studio před dalším pokusem. Od 0.9 běží potvrzený upload ve foreground službě; žádné obnovení po restartu. Vyžaduje skutečný Android OAuth klient a ověření na telefonu. Windows JSON se nepoužívá. Pouze scope youtube.upload, token v paměti. Identitu kanálu prototyp nezávisle neověřuje; uživatel musí zkontrolovat správný účet a kanál. Neveřejné video může sdílet kdokoliv s odkazem.

## Sestavení (Dot)
- Navázat na skutečně fungující workflow Dota; doplnit testy PocketToolsTest, UploadOutcomeTest a UpdateRulesTest z přiloženého workflow. Neměnit neúspěšně ověřované staré vydání. Nový projekt otestovat na oddělené větvi.
- Viz PODPIS_A_AKTUALIZACE.md pro dlouhodobý podpis; nyní není vytvořený.
- Neměnit právě rozpracovanou opravu 0.3.1; nový projekt umístit ideálně na oddělenou větev. Obsah kromě .github patří do CameraKit/AndroidPocket. Zachovat funkční workflow v kořeni repozitáře, přidat všechny nové testy. Přiložený workflow je záložní návrh, nikoli kopie skutečně úspěšného běhu Dota. Gradle 8.9, Java 17, Android SDK 35, AGP 8.7.3. gradle.properties zapíná AndroidX.
- Spustit TransferLinksTest, TransferBatchTest, UploadProtocolTest, VideoMetadataTest, LibraryToolsTest, PocketToolsTest, UploadOutcomeTest a UpdateRulesTest, poté Android lint + assembleDebug. Ověřit podpis, zaznamenat SHA-1 certifikátu a SHA-256 APK. Nepublikovat stabilní vydání. Pro test nepoužívat osobní videa.
- applicationId cz.desktoptools.pocket, versionCode 14, versionName 0.13-dev. Před vytvořením Android OAuth klienta potřebujeme stálý podpis; otisk musí patřit konkrétnímu instalovanému APK. Nepublikovat soukromé klíče, hesla ani OAuth tokeny. Pokud se podpis liší, nepůjde aktualizovat instalace bez odinstalace. Neodinstalovávat Pocket s důležitými daty bez zálohy. Starší 0.3 nemá úplný export, zaznamenej si důležité odkazy ručně. Pro trvalé vydávání navrhnout podpis pod kontrolou vlastníka a testovat aktualizace s neměnným klíčem.

## Ověření v tomto prostředí
45 kontrol odkazů, 13 kontrol dávky, 32 kontrol protokolu a 15 kontrol metadat a 31 kontrol nástrojů videotéky = 136 původních + 18 nových kontrol alb a úložiště = 154 kontrol JDK. Navíc 23 kontrol UploadOutcome = 177. Syntaxe 17 Java souborů a XML/YAML prošla. Navíc 44 kontrol UpdateRules = 221. Android SDK chybí: Android typová kontrola, lint, sestavení APK, render nativního UI a živý upload nebyly ověřeny.

## Test na Motorole
1. Importovat krátké necitlivé video, ověřit datum, délku, náhled a Detail.
2. Přepnout sekce, vybrat více položek, předat do SwissTransferu a vrátit odkaz mobilního formátu. Ověřit přiřazení a restart.
3. Upravit datum, vytvořit zálohu a obnovit ji v testovacím katalogu. Zkontrolovat připojení originálu.
4. Až po správném podpisu a konfiguraci Android OAuth otestovat krátký YouTube upload a viditelnost ve Studio. Dlouhé uploady ani soukromé záběry zatím netestovat.
