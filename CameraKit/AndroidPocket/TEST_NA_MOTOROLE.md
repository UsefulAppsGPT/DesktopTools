> Historická dokumentace 0.13-dev. Aktuální postup a rozsah změn: [SECURITY_REPORT.md](SECURITY_REPORT.md). Interní stahování a instalace APK jsou odstraněny; starý instalační postup neplatí.

# Test Pocketu 0.13-dev na Moto G84

Před instalací zazálohuj katalog a nepřepisuj existující APK jiným podpisem. Nejprve build + lint + kontrola podpisu a testovací APK z GitHubu. Použij neosobní krátká testovací videa.

1. Ověř původní import, přehrávání, SwissTransfer link web/mobil a obnovu katalogu. Zkontroluj, že starý katalog přežije aktualizaci se stejným podpisem.
2. Vlož kabelový DJI klip, otevři detail, zkus H.264/AAC kopii. Porovnej originál (SHA-256), přehraj kopii v galerii a vyzkoušej Instagram koncept bez publikování. Otestuj i 4K/HDR; případné selhání zdokumentuj, nesmaž zdroj.
3. Připoj Osmo Nano/USB, zkus systémový výběr. Pokud se neukáže, použij původní kabelový postup přes Soubory a následný scan. Ověř kopii i velikost.
4. Zálohuj krátké video do jiné místní složky, USB a volitelného cloudového poskytovatele. Otevři kopii nezávisle, v cloudu zkontroluj dostupnost i na druhém zařízení. Zkus nedostatek místa, odpojení a chybu čtení; žádný neověřený soubor nesmí být označen jako potvrzená záloha.
5. Kalendář: přepínej měsíce, klepni na barevný den a zkontroluj správné položky. QR: načti kód druhým zařízením a porovnej adresu; zkus vypršelý SwissTransfer odkaz. Widget: přidej z launcheru, importuj video a ověř změnu počtu, klik otevře app.
6. S Windows 0.8-dev: oba katalogy musí mít identickou kopii klipu. Export CameraKit-Sync.json z jedné strany, import do druhé. Ověř doplnění pouze prázdného odkazu, žádné přepsání existujícího, žádný import při odlišných bajtech; test i opačným směrem. Poškozený JSON odmítnout, nepotvrzený upload ponechat.
7. Až po funkčním Android OAuth: nejprve jeden malý testovací neveřejný upload. Pak u většího testu přeruš Wi-Fi, restartuj app/telefon a obnov původní relaci stejným účtem. Ověř v Studio, že nevznikly dva záznamy. Zkus změnit zdroj, vypršelou relaci a jiný účet, vše musí odmítnout bez založení nového videa. Před každým novým pokusem ověř Studio.
8. Dávka: 2–3 krátká vybraná videa se stejným pravdivým Made for Kids nastavením. Zkontroluj neveřejnou viditelnost každého a uložení odkazu. Zkus Stop, výpadek Wi-Fi, zamknutí telefonu a odchod z aplikace; čekající fronta se má zastavit, aktivní může pokračovat při odchodu. Zkontroluj Studio před dalším pokusem.
9. Ověř správný podpis, SHA-256 APK a zálohu; nepublikuj stabilní kanál před praktickými testy.

---
Starší testovací postupy:

# Testy 0.12-dev – kabelové kopie
- Zkopíruj krátká necitlivá videa kabelem do vlastní podsložky v Movies (např. CameraKit), počkej na dokončení. V nastavení vyber kabelovou složku a v knihovně spusť její kontrolu. Ověř přejmenovaný MP4/MOV, odmítnutí obrázků a prázdného MP4, zachování samostatné DJI složky a opakovaný import bez duplicit URI. Zkus restart a odpojení kabelu. Originály musí zůstat čitelné, pokud jsou uložené v telefonu.
- Zkopíruj jedno video pod jiným názvem, vyber obě položky a v Přenosech porovnej obsah. Ověř shodu, potom dvě různá videa, nedostupný soubor a zachování katalogu. Zkus přejmenovaný klip s vloženým datem.
- Zkus DJI klip, který má černý obraz. V detailu otevři technické údaje, zaznamenej kodek a dostupný dekodér, zkus jiný přehrávač. Výsledek nemusí prokázat funkční dekódování. Originál neměň. Ověř SwissTransfer a až po OAuth krátký neveřejný upload kabelové kopie; zkontroluj, že sdílený obsah odpovídá.

# Testy 0.11-dev
- Připrav složku s krátkými necitlivými DJI_*.mp4 a jinými videi; vyber ji přes Nastavení. Ověř, že Pocket najde jen odpovídající soubory, před potvrzením nic nepřidá a po opakování nevytváří duplicity. Zkus stejný soubor ručním výběrem, restart a odebrání přístupu. Zkontroluj přehrávání i sdílení přes SwissTransfer z URI složky. Zkus skutečný export z DJI Mimo; pokud jméno nesedí, použij ruční import a nahlas anonymizovaný vzor názvu.
- Až po nastavení OAuth otestuj krátký upload na běžné Wi-Fi; mobilní data, měřená Wi-Fi a VPN mají ve výchozím nastavení blokovat start. Ověř vypnutí Wi-Fi během uploadu, nízkou baterii, připojení/odpojení nabíječky a zachování ochrany nejasného pokusu. Zkontroluj skutečný kanál v YouTube Studio před každým opakováním. Použij krátká testovací videa a neomezená data nebo vypnutá mobilní data pro první test. Není zaručeno, že síťová změna zastaví již probíhající I/O okamžitě.
- Ověř vypnutí omezení Wi-Fi, uložení nastavení po restartu a zachování předchozích dat při aktualizaci se stejným podpisem. SwissTransfer podmínky uploadu nepřebírá.

# Testy navíc pro 0.8-dev (používej krátká necitlivá videa)
- Importuj dva klipy, dej jim aktivity Lyžování / lyzovani; zkontroluj jedno album, počty, kombinaci s vyhledáváním a reset filtru.
- V Nastavení zkontroluj interní volné místo. Přesuň testovací kopii videa mimo původní umístění a spusť kontrolu originálů; záleží na poskytovateli URI, zda zůstane dostupné. Znovu připoj správný soubor a ověř zachování odkazů. Neúspěšné připojení nesmí změnit původní záznam.
- Vyber položky s odkazy včetně položek bez souboru, vyzkoušej sdílení/kopírování a odmítnutí SwissTransferu, pokud chybí originál. Ověř, že neplatné odkazy nejsou prezentované jako aktivní.
- Odeber testovací položku z katalogu a ověř, že místní soubor zůstal dostupný v galerii. Zkus odebrání rozpracované položky – musí být odmítnuto.
- Nejasný YouTube pokus testuj až s nakonfigurovaným OAuth a kontrolovanými klipy: záloha a obnova musí zachovat varování. Před dalším pokusem ověř YouTube Studio. Zatím žádné důležité nahrávky.
- Trvalý podpis: viz PODPIS_A_AKTUALIZACE.md. Neodinstalovávej dřívější verzi bez zálohy.

# Doplnění testů pro 0.7-dev
- Vybrat 3 krátká necitlivá videa v systémovém výběru (vícenásobný výběr závisí na poskytovateli). Ověřit počet přidaných, opakovaný import stejného URI, přístup po restartu a zachování originálů.
- Vyzkoušet řazení, vyhledávání s více slovy a neznámou velikost/délku. Ověřit zobrazení rozlišení u nového videa na výšku i na šířku.
- Přiřadit stejný odkaz ke dvěma videím, ověřit jednu skupinu v Přenosech, kopírování, zobrazení zadané platnosti, různé expirace a restart.
- Zálohovat katalog a ověřit, že obnovená data zachovají rozlišení. Neodinstalovávat staré APK s důležitými daty bez zálohy. Zatím žádný test s důležitými originály.

# Test Pocket 0.6-dev
Viz README, sekce Test na Motorole. Nejprve ověř instalaci, kompatibilitu podpisu, import a SwissTransfer. Před odinstalací ulož důležité odkazy. YouTube až po konfiguraci Android OAuth s otiskem konkrétního APK. Nahlásit chyby a screenshoty bez přístupových tokenů nebo soukromých odkazů.

## 0.9 – experimentální služba na pozadí
- Až po sestavení, lint a nastavení OAuth pro skutečný podpis: potvrdit krátké necitlivé video. V Nastavení povolit oznámení, v průběhu uploadu přejít na plochu a zhasnout displej. Zkontrolovat postup a výsledek v oznámení i po návratu.
- Otevřít aplikaci během přenosu, ověřit blokování úprav katalogu a druhého uploadu. Otestovat tlačítko Zastavit v Přenosech i oznámení. Před opakováním zkontrolovat YouTube Studio.
- Ověřit přijaté neveřejné video, automatické doplnění odkazu, zachování katalogu po restartu. Při nuceném ukončení během uploadu ověřit značku nejasného pokusu a zákaz automatického opakování.
- Vyzkoušet zamítnutá oznámení, výpadek sítě, omezení baterie a časový limit služby. Ověřit, že se žádné citlivé údaje neobjevují v oznámeních.
- Nepoužívat osobní záběry ani velké dávky, dokud nejsou výše uvedené testy úspěšné.

## Updater 0.10-dev (až po bezpečném podpisu)
- V debug APK otevřít Nastavení → Zkontrolovat aktualizace; nepublikovaný feed má vyvolat bezpečné chybové hlášení, nic neinstalovat.
- Na testovacím katalogu vytvořit export. Ověřit dvě release APK se stejným vlastním klíčem a rostoucími versionCode, podepsaná mimo veřejné CI. Ověřit apksigner, shodu velikosti/hash a kanálu.
- Testovat na Android 8 a 13/14/15+ podle dostupnosti. Ověřit špatný hash, špatný podpis, jiný applicationId, starší verzi, výpadek sítě, nedostatek místa, nepovolený zdroj instalace, návrat z Nastavení. Žádné vypínání Play Protect.
- Instalace se nesmí otevřít při aktivním uploadu. Potvrdit aktualizaci v systémovém instalátoru. Zkontrolovat zachování katalogu, oblíbených, odkazů a oprávnění k souborům.
- Nepoužívat osobní záběry ani skutečnou videotéku pro první test.
