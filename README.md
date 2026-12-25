# Мониторинг серверных помещений

Учебный проект по дисциплине «Базы данных для распределённых систем». Один REST-сервис на Java 21 и Spring Boot 3.4.5, один PostgreSQL 17, три узла CouchDB 3.5.4 и три узла Cassandra 5.0.9. Схемы и журналы входят в архив. Все люди, адреса и показания вымышлены.

## 1. Чистый стенд

Потребуются Docker с Compose v2, доступ к реестрам образов и Maven Central. Для полного стенда желательно выделить Docker 8–10 ГБ памяти. Это ориентир, пиковое потребление Docker не измерялось. Из каталога с `docker-compose.yaml` выполните команды ниже. Используйте отдельное имя проекта для каждого чистого запуска, чтобы не смешать старые тома с новыми. Порты 5432, 5984, 8080 и 9042 должны быть свободны.

```sh
export COMPOSE_PROJECT_NAME=monitor_lab01
docker compose config -q
docker compose up -d --build
docker compose ps -a
docker compose logs couch-init
docker compose logs lab
curl -fsS http://localhost:8080/sensors
```

Запуск узлов Cassandra последовательный и может занять несколько минут. Сервис couch-init объединяет узлы CouchDB и создаёт служебные базы и configs сразу после готовности трёх HTTP-интерфейсов, независимо от Cassandra. Сервис lab создаёт схему Cassandra после её запуска и успешного завершения couch-init. Оба сервиса завершаются с кодом 0 — это нормальное состояние. API запускается после lab. Если он ещё не отвечает, проверьте `docker compose logs api` и дождитесь Started Application. Не публикуйте стенд в интернете. Порты баз данных открыты на всех интерфейсах хоста, API доступен только через loopback. Роли демонстрационные, пароли учебные. Проверка роли при закрытии не подтверждает личность оператора.

Для запуска и проверки только CouchDB:

```sh
docker compose up -d --build couch-init
docker compose logs couch-init
docker compose exec -T couch1 sh -c 'curl -fsS -u "$COUCHDB_USER:$COUCHDB_PASSWORD" http://localhost:5984/_membership http://localhost:5984/_all_dbs'
```

В обоих списках `_membership` должны быть couchdb@couch1.local, couchdb@couch2.local и couchdb@couch3.local. Среди баз ожидаются `_users`, `_replicator`, `_global_changes` и `configs`. На первом запуске до завершения couch-init возможны сообщения `database_does_not_exist` для `_users`. Если они продолжаются, проверьте журнал couch-init. Ответ `GET /_up 200` подтверждает только готовность HTTP-интерфейса. Порядок объединения узлов и создания служебных баз описан в [документации CouchDB](https://docs.couchdb.org/en/stable/setup/cluster.html).

Логин и пароль для [Fauxton](http://127.0.0.1:5984/_utils/) заданы в блоке `x-couch-credentials` файла `docker-compose.yaml`. Оттуда их получают узлы CouchDB, проверка готовности, `couch-init`, `lab` и API. После изменения пароля выполните `docker compose up -d`. Удалять тома не нужно. При запуске API или скриптов для CouchDB вне Compose задайте переменные окружения `COUCHDB_USER` и `COUCHDB_PASSWORD`.

## 2. Сначала SQL, затем интеграция

```sh
docker compose exec -T postgres psql -X -U monitor -d monitoring -v ON_ERROR_STOP=1 -f /sql/queries.sql
docker compose exec -T postgres psql -X -U monitor -d monitoring -v ON_ERROR_STOP=1 -f /sql/checks.sql
docker compose run --rm --no-deps lab python scripts/demo.py
docker compose run --rm --no-deps lab python scripts/recovery.py
docker compose run --rm --no-deps lab python scripts/generate.py 30
```

В начале 2 здания, 4 помещения, 4 типа, 7 датчиков, 4 пользователя, 8 инцидентов. Контрольные результаты SQL приведены в docs/postgres-test.log. Проверки в checks.sql откатывают изменения, номера последовательностей могут увеличиваться. Ожидаемые сообщения в конце опытов — OK, DEMO OK, RECOVERY OK и GENERATOR OK 30.

- demo.py меняет ревизию документа, проверяет возврат 409 при старой ревизии, порог температуры, повторы, закрытие оператором, отключённый датчик и протечку. Опыты используют фиксированное время UTC. При повторном запуске у ранее принятого измерения repeated=true.
- recovery.py временно создаёт триггер только для тестового измерения датчика 102. После ошибки он удаляет триггер, меняет порог, повторяет запрос и восстанавливает настройку. Для нового опыта нужен свежий стенд. Если процесс прервали во время опыта, запустите чистый экземпляр с другим именем проекта.
- generate.py отправляет 30 синтетических показаний через границу суток и сверяет число записей. Шаг времени берётся из CouchDB. Реального ожидания между измерениями нет.
- Для отдельной проверки сборки на машине с JDK 21 и Maven 3.9 запустите `mvn clean package`. В контейнере тесты выполняются на этапе сборки.

## 3. Отказ узла и восстановление

```sh
sh scripts/failover.sh
```

Сценарий проверяет состояние кластера, выполняет чтение и запись на ONE, QUORUM и ALL, останавливает только cass3, ждёт двух доступных узлов, повторяет проверки и запускает узел обратно. На двух узлах ожидается Unavailable для ALL. Проверяется чтение на ALL записи, созданной на QUORUM во время отказа. Команда `docker compose start cass3` восстанавливает узел при ручном прерывании. Скрипт запускайте в том же окружении COMPOSE_PROJECT_NAME.

Для проверки CouchDB выполните `sh scripts/couch-outage.sh`. Он остановит couch3, прочитает конфигурацию через couch1 и после запуска третьего узла запросит документ через него. Сравните _rev и состав _membership с docs/couch-outage.log.

Для ручного осмотра используйте следующие команды.

```sh
docker compose exec -T cass1 nodetool status monitoring
docker compose exec -T couch1 sh -c 'curl -fsS -u "$COUCHDB_USER:$COUCHDB_PASSWORD" http://localhost:5984/_membership http://localhost:5984/configs/_shards/sensor:101'
docker compose exec -T cass1 sh -c 'cqlsh "$(hostname -i | cut -d" " -f1)" -e "DESCRIBE KEYSPACE monitoring"'
```

## 4. Дополнительные операции

Регистрация T-004 выполняется в два этапа. Сначала надо создать неактивную запись, затем сохранить настройки и включить датчик. Обе команды можно повторять.

```sh
docker compose exec -T postgres psql -X -U monitor -d monitoring -v ON_ERROR_STOP=1 -f /sql/register.sql
docker compose run --rm --no-deps lab python scripts/register.py
curl -fsS http://localhost:8080/configs/101
curl -fsS 'http://localhost:8080/incidents?openOnly=true'
curl -fsS 'http://localhost:8080/readings?sensorId=101&from=2026-12-21T12:00:00Z&to=2026-12-21T12:03:00Z'
```

API поддерживает POST /readings, GET /readings, GET /sensors, GET и PUT /configs/{id}, GET /incidents, POST /incidents/{id}/resolve. Примеры тел запросов есть в scripts/demo.py. PUT принимает документ с исходными _id и _rev. История возвращается в обратном порядке за период [from, to), максимум 7 суток и 1000 строк. Инциденты выводятся по последним 200 записям. Остановка без удаления томов — `docker compose stop`. Для продолжения — `docker compose start`. Для повторного чистого стенда остановите старый и задайте другое имя проекта.

## 5. Границы проверки

Сборка, SQL, REST, CouchDB, Cassandra, регистрация, генерация и восстановление первоначально проверены в одной среде Linux с отдельными процессами СУБД. Docker Compose v2.39.4 успешно разобрал конфигурацию. Дополнительно 22.12.2026 проверены запуск контейнеров основного стенда, успешное завершение couch-init и lab, ответы API /sensors и /configs/101. На отдельном контейнерном стенде с новыми томами проверены настройка CouchDB без Cassandra, состав кластера на каждом узле, служебные базы, 7 конфигураций, 4 шарда с 3 репликами и сохранение документа при повторной инициализации. Сводка — в docs/couch-startup.log. Остальные журналы в docs относятся к исходному процессному стенду; время операций в них относится к единичным запросам. Сценарии отказа и восстановления в контейнерах в этой проверке не выполнялись.

Для одновременной проверки PostgreSQL откройте два сеанса psql на чистом наборе. В первом выполните BEGIN и вызов `SELECT register_incident(101,'2026-12-21 12:01Z',38.5,'ABOVE',35,'2-demo');`. Во втором выполните тот же SELECT. После COMMIT в первом сеансе второй получит NULL. Этот тест меняет данные, проводите его на отдельном экземпляре.

Проект рассчитан на последовательную доставку показаний конкретного датчика. Повтор после сбоя обязателен. Без него возможна запись в Cassandra без инцидента в PostgreSQL. Отказ единственного API, PostgreSQL или адреса couch1.local ограничивает доступность системы. Кластер Cassandra проверялся отдельно от этого ограничения.
