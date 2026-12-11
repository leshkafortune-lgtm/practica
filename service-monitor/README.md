## Настройка подключения и пользователей

Настройки подключения к PostgreSQL и учётные данные API передаются через переменные окружения.

| Переменная | Значение по умолчанию | Назначение |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/service_monitor` | URL базы данных |
| `DB_USERNAME` | `postgres` | Пользователь PostgreSQL |
| `DB_PASSWORD` | Не задано | Пароль PostgreSQL |
| `APP_ADMIN_USERNAME` | `admin` | Имя администратора API |
| `APP_ADMIN_PASSWORD` | Не задано | Пароль администратора API |
| `APP_USER_USERNAME` | `monitor` | Имя пользователя API |
| `APP_USER_PASSWORD` | Не задано | Пароль пользователя API |

Перед запуском приложения необходимо задать переменные `DB_PASSWORD`, `APP_ADMIN_PASSWORD` и `APP_USER_PASSWORD`. Не храните реальные пароли в исходном коде и публичном репозитории.

Учётные записи API хранятся в конфигурации приложения в памяти. Пароли кодируются с помощью BCrypt при создании пользователей. Это демонстрационная Basic Auth-конфигурация: пользователи API не хранятся в таблице PostgreSQL.

Роль `USER` может выполнять GET-запросы. Роль `ADMIN` может выполнять GET-запросы и изменяющие операции. `/actuator/health` доступен без авторизации.
## Запуск

Windows PowerShell:

```powershell
$env:DB_PASSWORD="ваш-пароль-postgres"
$env:APP_ADMIN_PASSWORD="ваш-пароль-администратора"
$env:APP_USER_PASSWORD="ваш-пароль-пользователя"
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

Linux/macOS:

```bash
export DB_PASSWORD='your-postgres-password'
export APP_ADMIN_PASSWORD='your-admin-password'
export APP_USER_PASSWORD='your-user-password'
./mvnw clean test
./mvnw spring-boot:run
```

Приложение запускается на `http://localhost:8080`.

## REST API

Для примеров используется администратор `admin`. Замените пароль на установленный вами.

Получить список приложений:

```bash
curl -u admin:YOUR_ADMIN_PASSWORD http://localhost:8080/api/apps
```

Добавить приложение:

```bash
curl -u admin:YOUR_ADMIN_PASSWORD -X POST http://localhost:8080/api/apps \
  -H "Content-Type: application/json" \
  -d '{"name":"Example","url":"https://example.com"}'
```

Получить приложение по ID:

```bash
curl -u monitor:YOUR_USER_PASSWORD http://localhost:8080/api/apps/1
```

Получить историю проверок:

```bash
curl -u monitor:YOUR_USER_PASSWORD http://localhost:8080/api/apps/1/history
```

Получить статистику:

```bash
curl -u monitor:YOUR_USER_PASSWORD http://localhost:8080/api/apps/1/statistics
```

Получить периоды простоя:

```bash
curl -u monitor:YOUR_USER_PASSWORD http://localhost:8080/api/apps/1/downtime
```

Запустить проверку вручную:

```bash
curl -u admin:YOUR_ADMIN_PASSWORD -X POST http://localhost:8080/api/apps/1/check
```

Изменить активность приложения:

```bash
curl -u admin:YOUR_ADMIN_PASSWORD -X PATCH \
  "http://localhost:8080/api/apps/1/active?active=false"
```

Удалить приложение:

```bash
curl -u admin:YOUR_ADMIN_PASSWORD -X DELETE http://localhost:8080/api/apps/1
```

Проверка состояния самого сервиса (без авторизации):

```bash
curl http://localhost:8080/actuator/health
```

## Структура проекта

- `src/main/java/.../controller` — REST-контроллеры;
- `src/main/java/.../entity` — JPA-сущности;
- `src/main/java/.../repository` — репозитории;
- `src/main/java/.../service` — логика мониторинга;
- `src/main/java/.../config` — конфигурация безопасности;
- `src/main/resources/application.properties` — настройки приложения;
- `src/main/resources/schema.sql` — SQL-схема PostgreSQL;
- `src/test/java` — автоматические тесты.

## Тестирование

Запуск всех тестов:

```bash
./mvnw clean test
```

В Windows используйте `mvnw.cmd`. В исходной версии проекта 13 тестов проходили успешно до добавления Spring Security. После добавления безопасности тесты необходимо выполнить повторно.
