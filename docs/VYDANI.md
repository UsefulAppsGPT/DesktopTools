# Vydávání verzí

## Jednorázové nastavení

1. Použij veřejný GitHub repozitář **DesktopTools** s výchozí větví **main**. Zkontroluj, že Actions jsou povolené a tento workflow smí zapsat commit manifestu do `main` přes vlastní `GITHUB_TOKEN` (`contents: write`). Pokud pravidla větve přímý zápis odmítnou, workflow bezpečně selže; nepřidávej dlouhodobý osobní token ani nevypínej ochranu naslepo.
2. Na důvěryhodném počítači, mimo pracovní kopii, vytvoř pro každou aplikaci vlastní šifrovaný Ed25519 klíč (OpenSSL 3). Příklad pro DesktopKit, spusť z kořene repozitáře a uprav cestu:
   ```sh
   openssl genpkey -algorithm ED25519 -aes-256-cbc -out /BEZPECNA-CESTA/DesktopKit.private.pem
   openssl pkey -in /BEZPECNA-CESTA/DesktopKit.private.pem -pubout -out keys/DesktopKit.pub.pem
   ```
   Pro ScreenOff a CameraKit použij vlastní klíče a odpovídající názvy. Chraň soukromé soubory oprávněními OS a zálohuj je šifrovaně mimo GitHub. Veřejné PEM lze commitnout. Klíč získaný z repozitáře během aktualizace nesmí být automaticky považován za důvěryhodný: veřejný klíč musí být pevně vložený už do instalované aplikace.
3. Je-li dostupné nastavení **Immutable releases**, zapni ho před prvním vydáním. Všechny assety pak připrav v konceptu. Zapni 2FA, zkontroluj přístupy a používej GitHubem poskytnutý noreply e-mail u veřejných commitů. Zdrojové kódy a EXE do Git historie přidávej jen záměrně; EXE patří do Releases.
4. Až bude repozitář skutečně vytvořený, může správce v README přidat ověřený absolutní odkaz na jeho stránku Releases. Před publikací prvního EXE nic nevkládej do manifestu ručně.

## Každé vydání

1. Použij nové, vzestupné číslo verze pro aplikaci a kanál. Tvar tagu je `<Aplikace>-v<MAJOR.MINOR.PATCH>`, pro experimentální verzi končí `-beta.<N>`. Přiřaď testovaný EXE s názvem přesně `DesktopKit.exe`, `ScreenOff.exe` nebo `CameraKit.exe`. Je-li binárka podepsaná Authenticode, použij už finální podepsané bajty.
2. Připrav UTF-8 soubor se seznamem změn (jeden bod na řádek) a z finálního souboru **lokálně** vytvoř podepsaný manifest. Ukázka parametrů (proměnné nastav na skutečné hodnoty):
   ```sh
   python tools/release.py prepare --repo "$REPO" --tag "$TAG" --exe "$EXE" \
     --date "$RELEASE_DATE_UTC" --notes "$NOTES" --key "$LOCAL_PRIVATE_KEY" --out out/release
   ```
   `REPO` musí mít podobu `OWNER/DesktopTools`, velikost písmen vlastníka použij přesně podle GitHubu. `RELEASE_DATE_UTC` je deklarované datum vydání jako YYYY-MM-DD v UTC, ne čas běhu workflow. `out/release` musí být nová složka. Zkontroluj změny v JSON ještě před podepsáním / publikací; žádná hesla ani osobní údaje.
3. V **Releases → Draft a new release** použij stejný tag, jako cíl vyber `main` (nebo konkrétní zkontrolovaný commit), uveď podporovaný Windows, architekturu, typ instalace a změny. Ke konceptu nahraj EXE, `updates.json` a binární `updates.json.sig`; u bety zaškrtni **Set as a pre-release**. Publikuj ručně z GitHubu. Neměň assety již vydané verze; opravy vydej pod novým tagem.
4. Akce **Ověření a zveřejnění manifestu** znovu spočítá hash a velikost skutečně staženého EXE a porovná je s podepsaným manifestem. Zapíše ho beze změny do příslušného kanálu spolu s podpisem. Commit vznikne jen po úspěchu. Pokud událost vůbec nespustila workflow (např. release vytvořený jiným workflow pomocí `GITHUB_TOKEN`), spusť akci ručně na `main` se stejným tagem.
5. Ověř v **Actions**, že proběhl zápis, pak bez přihlášení otevři raw JSON i jeho podpis a stáhni EXE z uvedeného URL. Porovnej velikost, hash a ověř podpis. Otestuj instalaci, aktualizaci a obnovu ve Windows VM. Při chybě před zápisem zůstává předchozí aktualizace aktivní, ale GitHub release už může být viditelný: upozorni uživatele a vydání oprav novým tagem.

Na veřejném GitHubu stačí standardní GitHub-hosted runner; žádný vlastní server ani placené podepisování nejsou potřeba. Tento podpis není Authenticode a nevytváří reputaci SmartScreen.
