# Сервер StalZone Companion

Домашний сервер мобильного приложения. Отдаёт то, чего нет в официальном API EXBO:

- токен для запросов к API EXBO (секрет приложения хранится только здесь, в APK его нет);
- поиск кланов по части названия (список кланов загружается из API EXBO раз в час);
- справочник предметов из [открытой базы EXBO](https://github.com/EXBO-Studio/stalcraft-database) (обновляется раз в сутки) и картинки;
- каталог 3D-моделей оружия: чтение для приложения, создание, изменение и удаление для администратора;
- журнал ошибок.

Описание запросов: [`../openapi.yaml`](../openapi.yaml), на запущенном сервере – Swagger UI по адресу `/docs`.
Проектирование: [`../docs/08-backend.docx`](../docs/08-backend.docx).

## Технологии

Kotlin 2.1, Ktor 3, PostgreSQL 16, Exposed, Flyway, kotlinx.serialization, Docker Compose.

## Запуск через Docker (рекомендуется)

Нужен установленный Docker Desktop.

```bash
cd server
cp .env.example .env      # заполните DB_PASSWORD, ADMIN_TOKEN, TOKEN_ENCRYPTION_KEY, EXBO_DEMO_TOKEN
docker compose up -d --build
```

Сервер: http://localhost:8080/api/v1/health, документация: http://localhost:8080/docs.
Через 5–10 секунд после старта сервер получает токен EXBO и скачивает справочник предметов, через 15 секунд начинает загружать кланы.

Остановить: `docker compose down` (данные сохраняются в томах Docker).

## Запуск без Docker (для разработки)

Нужны JDK 21 и PostgreSQL 16 с базой `stalzone`.

```bash
cd server
export $(grep -v '^#' .env | xargs)       # Windows PowerShell: задайте переменные вручную
export DB_URL=jdbc:postgresql://localhost:5432/stalzone
./gradlew run
```

Схема базы создаётся автоматически миграцией `src/main/resources/db/migration/V1__init.sql`.

## Переменные окружения

| Переменная | Обязательна | Назначение |
|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | да (пароль) | Подключение к PostgreSQL |
| `ADMIN_TOKEN` | да | Токен администратора, не короче 24 символов |
| `TOKEN_ENCRYPTION_KEY` | да | Ключ шифрования токена EXBO в базе |
| `EXBO_CLIENT_ID`, `EXBO_CLIENT_SECRET` | нет | Ключи приложения EXBO; пока пустые – выдаётся демо-токен |
| `EXBO_DEMO_TOKEN` | пока нет ключей | Публичный App Access Token из документации EXBO (раздел Demo API) |
| `EXBO_API_URL`, `EXBO_DEMO_API_URL` | нет | Адреса API (по умолчанию eapi.stalzone.com и dapi.stalzone.com) |
| `CATALOG_ARCHIVE_URL`, `CATALOG_REALM` | нет | Откуда брать базу предметов (по умолчанию GitHub, realm `ru`) |
| `MODELS_DIR`, `ICONS_DIR`, `MAX_MODEL_MB` | нет | Папки файлов и максимальный размер модели (20 МБ) |
| `RATE_LIMIT_DEVICE`, `RATE_LIMIT_IP`, `RATE_LIMIT_EXBO_TOKEN` | нет | Лимиты: 60/мин на устройство, 300/мин на IP, 10/час на выдачу токена EXBO |
| `REGIONS` | нет | Регионы для загрузки кланов (по умолчанию RU,EU,NA,SEA) |
| `CLOUDFLARE_TUNNEL_TOKEN` | для туннеля | Доступ из интернета (практика 10) |

## Проверка вручную

```bash
B=http://localhost:8080/api/v1
# токен устройства
curl -X POST $B/auth/device -H 'Content-Type: application/json' \
     -d '{"installId":"3f1c9a2e-7b4d-4e8a-9c21-5d6f7a8b9c0d","appVersion":"0.9.0"}'
T=<токен из ответа>
curl $B/auth/exbo-token -H "Authorization: Bearer $T"
curl -G $B/regions/RU/clans --data-urlencode "query=свобода" -H "Authorization: Bearer $T"
curl --compressed $B/catalog/version -H "Authorization: Bearer $T"
# администратор добавляет 3D-модель
curl -X POST $B/models -H "Authorization: Bearer $ADMIN_TOKEN" \
     -F itemId=5ldwg -F title="АКС-74У" -F license=CC-BY-4.0 -F file=@ak.glb
```

## Устройство кода

```
src/main/kotlin/ru/stalzone/server/
├── Application.kt        запуск, плагины и маршруты /api/v1
├── Dependencies.kt       сборка сервисов (ручное внедрение зависимостей)
├── BackgroundJobs.kt     фоновые задачи: токен EXBO, справочник, кланы, очистка
├── config/               настройки из переменных окружения
├── db/                   подключение к PostgreSQL, миграции, таблицы Exposed
├── error/                коды ошибок и единый формат ответа с ошибкой
├── plugins/              JSON, X-Request-Id, gzip, ошибки, авторизация, лимиты
├── auth/                 токены устройств (POST /auth/device)
├── exbo/                 токен EXBO, клиент API EXBO (GET /auth/exbo-token)
├── clans/                поиск кланов (GET /regions/{region}/clans)
├── catalog/              справочник предметов (GET /catalog, /catalog/version, /catalog/icons)
├── models/               3D-модели, CRUD (/models)
└── admin/                журнал ошибок (GET /admin/errors)
```

Каждая область разделена на маршруты (`*Routes.kt`), сервис с логикой (`*Service.kt`) и репозиторий
(интерфейс + реализация на Exposed). Сервисы зависят от интерфейсов репозиториев, поэтому в тестах
вместо базы подставляются фейки.
