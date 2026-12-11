# Service Monitor

Сервис мониторинга доступности приложений на Java 17, Spring Boot и PostgreSQL.

## Возможности

- добавление, просмотр, отключение и удаление отслеживаемых приложений через REST API;
- периодическая проверка `GET /actuator/health` с интервалом 60 секунд;
- сохранение статусов `UP` и `DOWN`, HTTP-кода, времени ответа и причины ошибки;
- фиксация периодов недоступности;
- получение истории проверок, статистики и периодов простоя;
- HTTP Basic Authentication с ролями `ADMIN` и `USER`.

## Требования

- JDK 17 или новее;
- PostgreSQL;
- Maven (или Maven Wrapper, включённый в проект).

## Подготовка базы данных

Создайте базу данных:

```sql
CREATE DATABASE service_monitor;
```

Выполните файл `src/main/resources/schema.sql` в базе `service_monitor`.

Например, через `psql`:

```bash
psql -U postgres -d service_monitor -f src/main/resources/schema.sql
```

Hibernate настроен на `update`, поэтому при запуске он сверит и при необходимости обновит структуру таблиц.

## Настройка подключения и пользователей

Настройки можно передать через переменные окружения.

| Переменная | Значение по умолчанию | Назначение |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/service_monitor` | URL базы данных |
| `DB_USERNAME` | `postgres` | Пользователь PostgreSQL |
| `DB_PASSWORD` | `1` | Пароль PostgreSQL |
| `APP_ADMIN_USERNAME` | `admin` | Имя администратора API |
| `APP_ADMIN_PASSWORD` | `change-this-admin-password` | Пароль администратора API |
| `APP_USER_USERNAME` | `monitor` | Имя пользователя API |
| `APP_USER_PASSWORD` | `change-this-user-password` | Пароль пользователя API |

**Перед публикацией или реальным использованием обязательно задайте собственные пароли.** Не размещайте пароли в публичном репозитории.

Учётные записи API хранятся в конфигурации приложения в памяти. Пароли кодируются BCrypt при создании пользователей. Это демонстрационная Basic Auth-конфигурация; она не создаёт пользователей PostgreSQL и не хранит учётные записи API в таблице БД.

Роль `USER` может выполнять GET-запросы. Роль `ADMIN` может выполнять GET и изменяющие запросы. `/actuator/health` доступен без авторизации.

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
