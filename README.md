# DesktopTools

Aplikace pro Windows: nástroje pro pracovní prostředí a videotéka CameraKit.

| Aplikace | K čemu slouží | Aktualizační manifest |
| --- | --- | --- |
| [DesktopKit](DesktopKit/README.md) | Správa plochy, aplikací, ikon a zástupců. | [Stabilní](DesktopKit/updates.json) · [Experimentální](DesktopKit/experimental/updates.json) |
| [CameraKit](CameraKit/README.md) | Plánovaná lokální videotéka a nahrávání na YouTube. | [Stabilní](CameraKit/updates.json) · [Experimentální](CameraKit/experimental/updates.json) |
| [ScreenOff](ScreenOff/README.md) | Správa displeje, klávesových zkratek a napájení. | [Stabilní](ScreenOff/updates.json) · [Experimentální](ScreenOff/experimental/updates.json) |

## Stažení a instalace

1. Na záložce [**Releases**](https://github.com/UsefulAppsGPT/DesktopTools/releases) vyber vydání pro správnou aplikaci. Tag vždy začíná jménem aplikace. Běžně zvol stabilní vydání bez přípony `-beta.N`; beta je v GitHubu označená jako **Pre-release**.
2. V části **Assets** stáhni `DesktopKit.exe`, `ScreenOff.exe` nebo `CameraKit.exe`, nikoli archiv **Source code**. Podporované verze Windows, architekturu a typ instalace ověř v poznámkách konkrétního vydání.
3. Přenosný EXE ulož do vlastní složky a spusť. Pokud vydání obsahuje instalátor, postupuj podle jeho pokynů. Bez potvrzeného původu nevypínej ochranu Windows ani neobcházej SmartScreen.

Manifest s `"release": null` znamená, že daná aplikace v daném kanálu zatím nemá publikovanou ověřenou verzi. V takovém případě není k dispozici žádný přímý odkaz na EXE.

## Pro správce a vývojáře

- [Jak publikovat novou verzi](docs/VYDANI.md)
- [Formát manifestu, ověřování a návrat](docs/UPDATER.md)
- [Veřejné klíče](keys/README.md)

Tento repozitář slouží k distribuci. Veřejná dostupnost souborů sama o sobě neuděluje licenci ke změnám nebo dalšímu šíření aplikací.
