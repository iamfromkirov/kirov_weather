# Погода Кировской области

Android 7.0+. Данные — блок «Сейчас» Gismeteo.

Нажатие на пункт открывает прогноз на 3 дня (кэш 3 часа).

## Подпись
Секреты репозитория (Settings → Secrets and variables → Actions):
`KEYSTORE_FILE` (файл keystore в base64), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

Получить base64: `base64 -w0 my.keystore` (Linux) или в PowerShell
`[Convert]::ToBase64String([IO.File]::ReadAllBytes("my.keystore"))`.

## Сборка
1. Залить содержимое папки в репозиторий GitHub (вместе с папкой `.github`).
2. Actions → Build APK → после сборки скачать артефакт KirovWeather-apk.

## Виджет
Долгое нажатие на рабочем столе → Виджеты → «ПОГОДА» → выбрать пункт.

Второй виджет 4×1 («ПОГОДА: часы и температура»): часы цифрами DSEG (лицензия SIL OFL, см. DSEG_LICENSE.txt); нажатие на часы открывает будильник, на температуру — программу.

Значки погоды (res/drawable/w_*.xml) сгенерированы из SVG-спрайта Gismeteo; код значка берётся со страницы «Сейчас».

Фоновое обновление раз в час; Android может сдвигать запуск для экономии батареи.
