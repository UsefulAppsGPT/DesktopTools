# Aktualizační protokol v1

## Umístění a formát

Základ je `https://raw.githubusercontent.com/<OWNER>/DesktopTools/main/`. Pro aplikaci je stabilní cesta `<APP>/updates.json`, beta má `<APP>/experimental/updates.json`. `<APP>` je přesně `DesktopKit`, `ScreenOff` nebo `CameraKit`. Vedle platného manifestu existuje `updates.json.sig`.

| Pole | Typ a význam |
| --- | --- |
| `schemaVersion` | číslo, v této verzi přesně 1 |
| `app`, `channel` | neměnná identita aplikace a kanálu; `stable` nebo `experimental` |
| `release` | `null` pokud zatím nic není, jinak objekt s následujícími poli |
| `release.version` | `MAJOR.MINOR.PATCH`, pro beta `MAJOR.MINOR.PATCH-beta.N`; součásti 0–999999999 bez počátečních nul |
| `release.url` | přesné HTTPS URL `https://github.com/<OWNER>/DesktopTools/releases/download/<APP>-v<VERSION>/<APP>.exe` |
| `release.sha256`, `release.sizeBytes` | hash jako 64 malých hex znaků a velikost v bajtech (kladné celé číslo pod 2 GiB) |
| `release.releasedOn` | deklarované datum vydání v UTC jako `YYYY-MM-DD` |
| `release.changes` | seznam 1 až 100 řetězců, zobrazovat jako prostý text; jedna změna max. 500 znaků |

JSON je UTF-8 (nejvýše 64 KiB). Bezprostředně po stažení ověř **64 bajtů surového odděleného podpisu Ed25519 nad přesnými bajty JSON**. Žádná normalizace konců řádků, serializace, hashování místo zprávy, Base64 ani Ed25519ph. Důvěryhodný Ed25519 veřejný klíč v PEM je SPKI (`BEGIN PUBLIC KEY`); pokud knihovna vyžaduje surový 32bajtový klíč, vyexportuj jej při sestavení z důvěryhodného SPKI. Na Windows použij knihovnu s ověřenou implementací Ed25519, ne vlastní kryptografii. Příklad nezávislé verifikace:
```sh
openssl pkeyutl -verify -rawin -pubin -inkey DesktopKit.pub.pem -in updates.json -sigfile updates.json.sig
```

## Postup v aplikaci

1. Začni stabilním kanálem. Beta je jen po výslovném zapnutí; změna kanálu nesmí automaticky snížit verzi instalované aplikace. Manifest stahuj výhradně z pevně nakonfigurované adresy s časovým i velikostním limitem. Chybná odpověď, chybějící podpis nebo `release: null` nesmí zahájit aktualizaci. Při neúspěchu lze později zkusit znovu odběr obou souborů (oddělené cache).
2. Ověř podpis klíčem vestavěným do aplikace. Teprve potom interpretuj data: odmítni duplicitní klíče, chybějící i neznámá pole v1, jinou aplikaci, kanál a URL, které není přesně sestavené z připnutého repozitáře, tagu a souboru. Vyžaduj HTTPS i v přesměrováních. Povol jen start na `github.com` a oficiální GitHub asset hosty (např. `release-assets.githubusercontent.com` nebo `objects.githubusercontent.com`); omezený počet přesměrování, bez tokenů nebo cookies.
3. Porovnávej číselné části verze, ne řetězce; finální verze je vyšší než beta se stejnými čísly. Porovnej s instalovanou verzí, s minimem zabudovaným v updateru a s nejvyšším dříve přijatým manifestem v daném kanálu. V lokálním stavu ulož také hash přijatého manifestu a odmítni jiný obsah se stejnou verzí. Výjimkou je ručně řízený místní návrat, nikdy automatická instalace starého manifestu ze sítě.
4. Streamuj kandidáta do unikátního souboru ve složce pod kontrolou téhož uživatele, s limitem `sizeBytes`. Před použitím ověř finální délku a SHA-256. Nevykonávej ho před všemi kontrolami. Pro instalátor používej jen pevně zvolené argumenty kompatibilní se skutečným instalátorem; nelze je bezpečně odvodit bez aplikace. Pokud je k dispozici Authenticode, doplň ověření povoleného vydavatele. Nespouštěj automaticky s vyšším oprávněním.
5. Přenosný EXE vyměň po korektním ukončení procesu odděleným updaterem: ponech ověřenou předchozí kopii i její podepsaný manifest, použij staging na stejném svazku a atomickou výměnu (např. Windows `ReplaceFileW`). Podle kontrolního startu potvrď zdravou verzi nebo obnov místní zálohu, jejíž podpis a hash znovu ověříš. Zálohuj migrovaná uživatelská data zvlášť. U instalátoru použij jím podporovaný downgrade/restore postup; pouhá výměna EXE nestačí. Zablokuj opakování neúspěšné verze, zachovej anti-rollback stav a informuj uživatele.
6. Pro centrální obnovu vydej známou dobrou binárku sestavenou a označenou vyšší verzí. Staré release assety ponech pro ruční obnovu; neupravuj je a nepřepisuj feed na starší verzi.

## Hranice ochrany

Podpis chrání proti podvržení, i kdyby se útočník dostal k zápisu do GitHubu, pokud nemá offline klíč. Nezajišťuje dostupnost a bez expirace nebo nezávislého zdroje nemůže zaručit čerstvost první kontroly; monotónní verze chrání jen tam, kde updater zná důvěryhodné minimum nebo historii. Ověřenou cache lze použít k informování, ne k obcházení kontrol. Při odcizení klíče vypni vydávání a doruč důvěryhodnou novou aplikaci s novým klíčem nezávislým kanálem. Běžná rotace vyžaduje předem distribuovaný důvěryhodný nástupnický klíč; nahrazení PEM v repozitáři samo nestačí. Návod je integrační smlouva, ne hotová implementace updateru.
