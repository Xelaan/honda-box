# Third-party notices and asset provenance

Honda Box authored code is MIT licensed; see [LICENSE](LICENSE).

- Shizuku API 13.1.5 (API/provider/AIDL/shared): MIT, Copyright RikkaW. Vendored binaries, provenance and license are in [third_party/shizuku](third_party/shizuku/README.md). Upstream: https://github.com/RikkaApps/Shizuku-API.
- AndroidX Annotation 1.3.0: Apache 2.0. License: [AndroidX-LICENSE.txt](third_party/shizuku/AndroidX-LICENSE.txt).
- The optional standalone Shizuku application has its own Apache 2.0 license and is not included in the Git source tree. Install it from its official project.
- These dependency licenses are also included in the Honda Box APK under `assets/licenses/`.

Cabin backgrounds and soft source illustrations were generated for this project. Owner-supplied DUDU/Tesla pictures and stock-image references were visual references; original reference images, OEM firmware and decompiled OEM applications are not part of this repository. Native vector glyphs and interface rendering are project code. MIT does not override third-party licenses or grant rights to Honda, DUDU or Tesla trademarks. Honda Box is an independent project, not an official product of those companies.

## Settings typography and artwork

Settings use MiSans Latin Regular by Xiaomi, embedded unmodified under the [MiSans license](third_party/misans/LICENSE.pdf). See [font provenance](third_party/misans/README.md).


The six `res/drawable-nodpi/settings_section_*.png` illustrations were also generated for Honda Box using the built-in image-generation tool. [Prompts and asset paths](docs/settings-section-artwork.json) document their provenance.

## Optional OBD beta data

The full local beta includes adapted parameter definitions from [OBDb SAEJ1979](https://github.com/OBDb/SAEJ1979) and [OBDb Acura-TSX](https://github.com/OBDb/Acura-TSX), by their respective contributors, under CC BY-SA 4.0. The APK contains source attribution and the data license under `assets/obd/`; the Setup Pack also includes these notices. The public wrapper/UI does not contain those datasets. The optional provider implementation has its own license in its separate source directory.

No Torque/TorqueScan code or assets, proprietary Honda diagnostic database, vehicle recordings or firmware are included in the beta package. The Honda-derived research database remains local and ignored.

Optional OBD beta builds include generic diagnostic-code titles from [OBDex](https://github.com/foerbsnavi/OBDex), dedicated to the public domain under [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). English titles are extracted without repair advice; selected Russian translations are authored for Honda Box. The source data and attribution are bundled with the optional provider.

Overview and maintenance card illustrations (`overview_*.png`, `maintenance_*.png`) were generated for Honda Box using the built-in image-generation tool. Maintenance prompts are documented at https://github.com/Xelaan/honda-box/blob/v0.9-beta.11/docs/maintenance-illustrations.md .

## Offline petrol stations

Bundled Russia station database: © OpenStreetMap contributors, ODbL 1.0. See [data attribution](assets/stations/NOTICE.txt), [OpenStreetMap copyright](https://www.openstreetmap.org/copyright), and the reproducible extraction script `tools/build_station_pack.py`.
