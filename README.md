# Мониторинг серверных помещений

Учебный проект по дисциплине «Базы данных для распределённых систем». Один REST-сервис на Java 21 и Spring Boot 3.4.5, один PostgreSQL 17, три узла CouchDB 3.5.4 и три узла Cassandra 5.0.9. Схемы и журналы входят в архив. Все люди, адреса и показания вымышлены.

## 1. Чистый стенд

Потребуются Docker с Compose v2, доступ к реестрам образов и Maven Central. Для полного стенда желательно выделить Docker 8–10 ГБ памяти. Это ориентир, пиковое потребление Docker не измерялось. Из каталога с compose.yaml выполните команды ниже. Используйте отдельное имя проекта для каждого чистого запуска, чтобы не смешать старые тома с новыми. Порт 8080 должен быть свободен.

```sh
export COMPOSE_PROJECT_NAME=monitor_lab01
docker compose config -q
docker compose up -d --build
docker compose ps -a
docker compose logs lab
curl -fsS http://localhost:8080/sensors
```

Запуск узлов Cassandra последовательный и может занять несколько минут. Сервис lab завершает инициализацию с кодом 0. API запускается после этого. Если он ещё не отвечает, проверьте `docker compose logs api` и дождитесь Started Application. Не публикуйте стенд в интернете. Доступ с хоста открыт только по loopback, роли демонстрационные, пароли учебные. Проверка роли при закрытии не подтверждает личность оператора.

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
docker compose exec -T couch1 curl -fsS -u admin:monitoring-demo http://localhost:5984/_membership
docker compose exec -T couch1 curl -fsS -u admin:monitoring-demo http://localhost:5984/configs/_shards/sensor:101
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

Сборка, SQL, REST, CouchDB, Cassandra, регистрация, генерация и восстановление проверены в одной среде Linux с отдельными процессами СУБД. Docker Compose v2.39.4 успешно разобрал конфигурацию. Запуск самих контейнеров не проверен. Имена узлов и адреса в журналах относятся к процессному стенду. Все журналы расположены в docs. Время операций в них относится к единичным запросам.

Для одновременной проверки PostgreSQL откройте два сеанса psql на чистом наборе. В первом выполните BEGIN и вызов `SELECT register_incident(101,'2026-12-21 12:01Z',38.5,'ABOVE',35,'2-demo');`. Во втором выполните тот же SELECT. После COMMIT в первом сеансе второй получит NULL. Этот тест меняет данные, проводите его на отдельном экземпляре.

Проект рассчитан на последовательную доставку показаний конкретного датчика. Повтор после сбоя обязателен. Без него возможна запись в Cassandra без инцидента в PostgreSQL. Отказ единственного API, PostgreSQL или адреса couch1.local ограничивает доступность системы. Кластер Cassandra проверялся отдельно от этого ограничения.
