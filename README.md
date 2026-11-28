# ShareIt

Многомодульный Maven-проект на Java 21. Сервер обслуживает запросы пользователей, вещей, бронирований, комментариев и запросов на вещи на порту 9090. Gateway запускается отдельно на порту 8080. На этапе 2 пользовательские запросы отправляются напрямую на сервер.

## Сборка и тесты

Сборка и запуск проверок из корня проекта.

```sh
mvn clean install
mvn verify -Pcheck,coverage
```

Профиль `check` запускает Checkstyle и SpotBugs. Профиль `coverage` проверяет покрытие сервера через JaCoCo. Для серверных тестов Surefire включает профиль Spring `test` с H2 в памяти.

## Запуск с существующим PostgreSQL

В окружении серверного процесса задайте `DB_PASSWORD`. Для контейнера `shareit-postgres` с базой `shareit` на порту 5432 команда запуска сервера из корня проекта выглядит так.

```sh
DB_USERNAME=shareit java -jar server/target/shareit-server-0.0.1-SNAPSHOT.jar
```

Запустите Gateway во втором терминале.

```sh
java -jar gateway/target/shareit-gateway-0.0.1-SNAPSHOT.jar
```

Состояние приложений доступно по пути `/actuator/health` на соответствующем порту. Адрес сервера для HTTP-клиента Gateway задаётся через `SHAREIT_SERVER_URL` и по умолчанию равен `http://localhost:9090`. Адрес PostgreSQL для сервера можно переопределить через `DB_URL`.
