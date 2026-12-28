# Выпуск в Google Play: что сделать владельцу

Код к выпуску готовит репозиторий, а ключ, аккаунт и тексты остаются за владельцем. Пароли и ключ не должны попадать в репозиторий и в переписку.

## 1. Ключ загрузки

1. Создать ключ. Команда спросит пароль, его нужно придумать и сохранить в менеджере паролей:

   ```powershell
   keytool -genkeypair -v -keystore "$HOME\knittrack-upload.jks" -alias upload -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Сохранить копию файла и пароля вне компьютера.
3. В Play Console согласиться на Play App Signing. Тогда потерянный ключ загрузки можно заменить.

## 2. Секреты GitHub

Settings → Secrets and variables → Actions:

| Секрет | Что в нём |
|---|---|
| `UPLOAD_KEYSTORE_BASE64` | файл ключа в base64 |
| `UPLOAD_KEYSTORE_PASSWORD` | пароль хранилища |
| `UPLOAD_KEY_ALIAS` | `upload` |
| `UPLOAD_KEY_PASSWORD` | пароль ключа |
| `GOOGLE_SERVICES_JSON` | содержимое `google-services.json` из консоли Firebase; приложение там создать с именем `com.decilya.knittrack` |

Файл ключа в base64 (попадёт в буфер обмена):

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\knittrack-upload.jks")) | Set-Clipboard
```

Без `google-services.json` приложение работает, но отчёты о сбоях никуда не уходят.

## 3. Политика и контакты

1. Прочитать политику на обоих языках, вписать почту и дату. Почту завести отдельную: она будет видна всем.
   Google Play сам покажет ваше [имя по документам, страну и почту](https://support.google.com/googleplay/android-developer/answer/13628312), а если приложение начнёт зарабатывать — и полный адрес.
2. Выложить обе версии обычными веб-страницами, поправить ссылки между ними. PDF и документ с правом правки Google не принимает.
3. Вписать адрес страницы и почту в `app/src/main/res/values/about.xml`. Пока там пусто, в настройках видна только версия, а выпуск в CI останавливается.

## 4. Сборка

Actions → Release AAB → Run workflow, или тег `v1.0.0`. Готовый файл лежит в артефактах запуска. Перед каждой загрузкой в Play нужно увеличить `versionCode`.

Локально подписанная сборка берёт те же четыре значения из `~/.gradle/gradle.properties`: `knittrackKeystoreFile`, `knittrackKeystorePassword`, `knittrackKeyAlias`, `knittrackKeyPassword`. Без них сборка получится неподписанной.

## 5. Форма Data safety

Ответы соответствуют тому, что делает код: Firebase Crashlytics и окно оценки Google Play. Основание: [справка Firebase](https://firebase.google.com/docs/android/play-data-disclosure).

| Вопрос | Ответ |
|---|---|
| Приложение собирает данные? | Да |
| Данные шифруются при передаче? | Да |
| Можно ли запросить удаление? | Нет: отчёты не связаны с человеком и хранятся 90 дней |
| Есть ли аккаунты? | Нет |
| App info and performance → Crash logs | собираются, не передаются третьим лицам, необязательны: их можно отключить в настройках; цель: App functionality, Analytics |
| App info and performance → Diagnostics | то же |
| Device or other IDs | то же: идентификатор установки Firebase |
| App activity → App interactions | время открытия приложения: его собирает [Firebase sessions](https://firebase.google.com/docs/android/play-data-disclosure) внутри Crashlytics |
| Отзыв через окно Google Play | сверить с [описанием библиотеки](https://developer.android.com/guide/playcore/in-app-review): оценку и текст отправляет сам пользователь, для публикации в Play |
| Остальные типы данных | не собираются |

Проекты, сеансы и схемы в форму не вносятся: они не покидают телефон. Google как обработчик по нашему поручению не считается третьим лицом.

Перед отправкой сверить с текущей версией формы: Google меняет вопросы.

## 6. Остальные формы Play Console

- Реклама: нет. Доступ к приложению: без входа.
- Возраст: аудитория от 13 лет, как в политике; пройти опрос IARC.
- Foreground service: не заявлять, сервиса в приложении нет.
- Личный аккаунт, созданный после 13.11.2023: закрытый тест, 12 участников, 14 дней подряд.
