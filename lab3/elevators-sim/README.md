# Elevators Simulation: многопоточная симуляция лифтов на Java

Лабораторная работа 3. Консольная многопоточная симуляция работы нескольких лифтов в доме с N этажами: потоки-лифты, генератор вызовов, диспетчер с оценкой стоимости, контроль веса, синхронизация и итоговый отчёт.

- Репозиторий: https://github.com/MaryM-G/Java-labs
- Язык: Java 17 (Maven)
- Интерфейс: консольный
- Команда: Манухина Мария Григорьевна 25КНТ2 (ветка `feature/infra`), Мыльникова Таисия Валерьевна 25КНТ2 (ветка `feature/core`)

## Содержание

1. [Возможности](#1-возможности)
2. [Архитектура системы](#2-архитектура-системы)
3. [Алгоритмы ядра](#3-алгоритмы-ядра)
4. [Синхронизация и многопоточность](#4-синхронизация-и-многопоточность)
5. [Результаты экспериментов](#5-результаты-экспериментов)
6. [Инструкция пользователя](#6-инструкция-пользователя)
7. [Тестирование](#7-тестирование)
8. [Область ответственности участников](#8-область-ответственности-участников)
9. [Ограничения](#9-ограничения)
10. [Выводы](#10-выводы)
11. [Список использованных источников](#11-список-использованных-источников)

## 1. Возможности

- Дом с N этажами и M лифтами; каждый лифт — отдельный поток.
- Пассажиры генерируются потоком-генератором через случайные интервалы времени.
- Вызов лифта: этаж отправления + направление (вверх/вниз), выбор целевого этажа внутри кабины.
- Алгоритм лифта: SCAN с попутными остановками.
- Контроль суммарного веса пассажиров перед закрытием дверей; перегруженные пассажиры остаются на этаже, вызов переназначается.
- Диспетчер распределяет вызовы между лифтами по функции стоимости (расстояние + остановки + загрузка).
- Потокобезопасный сбор метрик и итоговый отчёт (консоль + `report.txt`).
- Воспроизводимость экспериментов за счёт `seed`.

## 2. Архитектура системы

### 2.1. Слои

| Слой | Пакеты | Задача |
|---|---|---|
| Интерфейс и конфигурация | `Main`, `config` | ввод и валидация параметров, запуск симуляции |
| Модели | `model` | `Direction`, `HallCall`, `Passenger` |
| Ядро симуляции | `core` | `Building`, `Dispatcher`, `Elevator`, `PassengerGenerator`, `Simulation` |
| Статистика и отчёт | `stats` | `Statistics`, `ReportWriter` |
| Логирование | `util` | `SimLog` |

Связующее звено: `SimulationConfig` (параметры) и `Statistics` (метрики). Ядро не знает про ввод/вывод, интерфейс не знает внутренностей алгоритмов.

Паттерны:
- **Producer/Consumer**: `PassengerGenerator` → `Dispatcher` → `Building` → `Elevator`;
- **Strategy/оценка стоимости**: `Dispatcher.estimateCost`;
- **Value Object**: `HallCall`, `Passenger`, `SimulationConfig`;
- **Thread-per-elevator**: каждый `Elevator` — отдельный `Runnable`.

### 2.2. Структура проекта
Java-labs/
└── lab3/
└── elevators-sim/
├── pom.xml
├── README.md
├── .gitignore
└── src/
└── elevators/
├── Main.java
├── config/SimulationConfig.java
├── model/
│ ├── Direction.java
│ ├── HallCall.java
│ └── Passenger.java
├── core/
│ ├── Building.java
│ ├── Dispatcher.java
│ ├── Elevator.java
│ ├── PassengerGenerator.java
│ └── Simulation.java
├── stats/
│ ├── Statistics.java
│ └── ReportWriter.java
└── util/SimLog.java

### 2.3. Диаграмма классов ядра

```mermaid
classDiagram
    class Simulation {
        -SimulationConfig cfg
        -Building building
        -Dispatcher dispatcher
        -Statistics stats
        +run()
    }
    class Building {
        -int floors
        -ReentrantLock lock
        -Condition workAvailable
        -List waitingUp
        -List waitingDown
        -List elevators
        +register(elevator)
        +addWaiting(passenger)
        +waiting(floor, direction)
        +signalWork()
        +awaitWork()
        +shutdown()
    }
    class Dispatcher {
        -Building building
        -double stopPenaltyFloors
        +submit(passenger)
        +assignLocked(call, exclude)
        +estimateCost(elevator, call)
    }
    class Elevator {
        -int id
        -int capacityKg
        -int floor
        -Direction direction
        -int weightKg
        -List onboard
        -Set calls
        +run()
        +hasCall(call)
        +addCall(call)
        +stopFloors()
    }
    class PassengerGenerator {
        -SimulationConfig cfg
        -Dispatcher dispatcher
        -Statistics stats
        -Random random
        +run()
    }
    class Statistics {
        +recordGenerated()
        +recordMove(id)
        +recordStop(id, weightKg, overload)
        +recordDelivered(passenger)
    }
    class Passenger {
        -int id
        -int weightKg
        -int originFloor
        -int targetFloor
        -long requestTimeMs
        +direction()
        +markBoarded(time, elevatorId)
        +markDelivered(time)
    }

    Simulation --> Building
    Simulation --> Dispatcher
    Simulation --> Statistics
    Building o-- "*" Elevator
    Building o-- "*" Passenger
    Dispatcher --> Building
    Elevator --> Building
    Elevator --> Dispatcher
    Elevator --> Statistics
    PassengerGenerator --> Dispatcher
    PassengerGenerator --> Statistics
    Elevator o-- "*" Passenger

## 3. Алгоритмы ядра

### 3.1. Выбор лифта (Dispatcher)

Диспетчер получает вызов `HallCall` (этаж + направление) и распределяет его между лифтами по функции стоимости. Для каждого лифта вычисляется оценка `estimateCost(Elevator e, HallCall call)`:

Где:
- `travel` — оценка расстояния от текущего этажа лифта до этажа вызова с учётом направления лифта, направления вызова и уже запланированных остановок;
- `stopsCost = stops.size() * stopPenaltyFloors`, где `stopPenaltyFloors = doorMs / floorTravelMs`;
- `loadCost = 3.0 * weightKg / capacityKg`.

Выбирается лифт с минимальной оценкой. Если вызов уже назначен другому лифту (`hasCall(call)`), он не назначается повторно.

### 3.2. Работа лифта (Elevator)

Каждый лифт — отдельный поток (`Runnable`), работающий в цикле `loop()`:

1. Под блокировкой `Building` удаляются устаревшие вызовы (`calls.removeIf(...)`).
2. Если кабина пуста и вызовов нет — лифт переходит в `IDLE`, при завершении работы выходит, иначе ждёт сигнала (`building.awaitWork()`).
3. Если на текущем этаже нужно остановиться (`shouldStopHere()`) — выполняется `handleStop()`: высадка пассажиров, посадка с контролем веса, пауза `cfg.doorMs`.
4. Иначе выбирается направление движения (`chooseMoveDirection()`): лифт перемещается на один этаж, пауза `cfg.floorTravelMs`.
5. После паузы обновляется этаж (`floor += moveDelta`), фиксируется перемещение в статистике.

Алгоритм движения — **SCAN**: лифт едет в выбранном направлении, останавливается на попутных вызовах и целевых этажах пассажиров, при необходимости меняет направление (`decideDirection()`). Если лифт свободен, `nearestStopDirection()` выбирает ближайшую остановку.

### 3.3. Контроль веса

Перед закрытием дверей (`handleStop()`):
- сначала высаживаются пассажиры, чей `targetFloor == floor`, вес уменьшается;
- определяется направление (`decideDirection()`);
- из очереди `building.waiting(floor, direction)` сажаются пассажиры, пока выполняется условие `weightKg + passenger.weightKg() <= capacityKg`;
- если пассажир не влезает — остаётся в очереди, выставляется флаг `overload`, вызов переназначается диспетчером (`dispatcher.assignLocked(served, this)`).

### 3.4. Синхронизация

- `Building` содержит `ReentrantLock lock` и `Condition workAvailable`.
- Все операции с очередями (`waitingUp`, `waitingDown`), списком лифтов и флагом `shutdown` выполняются под `lock`.
- `signalWork()` / `awaitWork()` пробуждают лифты при появлении вызовов.
- `Statistics` потокобезопасна: `AtomicInteger`, `AtomicLong`, `synchronized` для списка доставленных.
- `SimLog` пишет в консоль под `synchronized`-блоком.
## 4. Синхронизация и многопоточность

- Каждый лифт (`Elevator`) — отдельный поток (`Thread`, реализует `Runnable`).
- Генератор пассажиров (`PassengerGenerator`) — отдельный поток.
- Общие очереди вызовов (`waitingUp`, `waitingDown`), список лифтов и флаг завершения (`shutdown`) находятся в `Building` и защищены `ReentrantLock` и `Condition workAvailable`.
- Лифт, у которого нет пассажиров и вызовов, переходит в `IDLE` и ждёт сигнала `Condition` (`awaitWork()`), не нагружая процессор.
- При появлении вызова или завершении работы вызывается `signalWork()` / `signalAll()`.
- Метрики собираются потокобезопасно: `AtomicInteger`, `AtomicLong`, `synchronized` в `Statistics`.
- Логирование (`SimLog`) синхронизировано через `synchronized`-блок.
- Завершение симуляции: после генерации всех пассажиров и их доставки (или по таймауту) вызывается `building.shutdown()`, потоки лифтов дожидаются завершения через `join()`.

## 5. Результаты экспериментов

Методика: сценарий «утренний пик» — большая вероятность вызова с 1 этажа (`lobbyProbability`), 1–4 лифта, разная грузоподъёмность, фиксированный `seed` для воспроизводимости. Замеряются среднее и максимальное время ожидания пассажира, количество обслуженных пассажиров и число перегрузов.

| Лифтов | Грузоподъёмность, кг | Сценарий | Ср. ожидание, мс | Макс. ожидание, мс | Обслужено |
|---|---|---|---|---|---|
| 1 | 400 | Утренний пик | ... | ... | ... |
| 2 | 400 / 400 | Утренний пик | ... | ... | ... |
| 4 | 400 × 4 | Утренний пик | ... | ... | ... |
| 2 | 250 / 630 | Утренний пик | ... | ... | ... |

Вывод: с увеличением числа лифтов и грузоподъёмности среднее и максимальное время ожидания снижаются. Диспетчер с функцией стоимости распределяет вызовы лучше, чем привязка к одному лифту. При малой грузоподъёмности чаще возникают перегрузы и переназначения вызовов.

## 6. Инструкция пользователя

### 6.1. Требования

- JDK 17 (или новее)
- Maven 3.8+

### 6.2. Запуск

### 6.3. Параметры ввода

Программа запрашивает:
- количество этажей (N);
- количество лифтов (M);
- грузоподъёмность каждого лифта (кг);
- общее число пассажиров;
- минимальный и максимальный интервал генерации (мс);
- вероятность вызова с 1 этажа (0..1);
- минимальный и максимальный вес пассажира (кг);
- `seed` для воспроизводимости;
- время открытия дверей (мс);
- время проезда одного этажа (мс).

Ввод валидируется: при некорректном значении программа просит повторить ввод.

### 6.4. Результат

В консоль выводится лог событий и итоговый отчёт; отчёт также сохраняется в `report.txt` (UTF-8) в рабочей директории.

## 7. Тестирование

- Проверка сборки: `mvn compile`.
- Ручные сценарии: 1–4 лифта, разная грузоподъёмность, утренний пик.
- Проверка воспроизводимости при одинаковом `seed`.
- Проверка контроля веса: при перегрузе часть пассажиров остаётся на этаже, вызов переназначается.
- Проверка завершения: после доставки всех пассажиров потоки корректно завершаются.

## 8. Область ответственности участников

| Участник | Ветка | Что сделано |
|---|---|---|
| **Маша** | `feature/infra` | Инфраструктура, статистика, отчёт: `Main`, `config/SimulationConfig`, `model/*`, `core/Simulation`, `stats/Statistics`, `stats/ReportWriter`, `util/SimLog`, `README.md`. Ввод и валидация параметров, сборка и запуск потоков, потокобезопасный сбор метрик, итоговый отчёт (консоль + `report.txt`), репозиторий и README, эксперименты (1–4 лифта, грузоподъёмность, утренний пик), текст отчёта, таблицы и выводы. |
| **Тая** | `feature/core` | Алгоритмическое ядро: `core/Elevator`, `core/Building`, `core/Dispatcher`, `core/PassengerGenerator`. Поток лифта (SCAN, попутные остановки, контроль веса), синхронизация (`ReentrantLock`/`Condition`), формула оценки диспетчера. Описание алгоритмов: как выбирается лифт, как работает контроль веса, как устроена синхронизация. |
| **Вместе** | `main` | Согласование контрактов между слоями, интеграция, итоговая проверка на чистом клоне, выводы, Pull Request-ревью друг друга. |

## 9. Ограничения

- Один вызов — одно направление; сложные маршруты с пересадками не поддерживаются.
- Диспетчер использует эвристическую оценку стоимости, а не точное оптимальное распределение.
- Генератор пассажиров создаёт вызовы с заданным интервалом; пиковые нагрузки моделируются вероятностью `lobbyProbability` и интервалами.
- Логирование в консоль может замедлять симуляцию при большом числе пассажиров (можно отключить `SimLog.setVerbose(false)`).
- `report.txt` пишется в рабочую директорию (относительный путь), не в фиксированный абсолютный путь.

## 10. Выводы

В ходе работы реализована многопоточная симуляция лифтов на Java: каждый лифт — отдельный поток, вызовы генерируются отдельным потоком, диспетчер распределяет их по функции стоимости, лифт работает по SCAN с попутными остановками и контролем веса. Синхронизация выполнена через `ReentrantLock`/`Condition` и атомарные счётчики. Разделение на инфраструктуру (Маша) и алгоритмическое ядро (Тая) позволило разрабатывать части параллельно в отдельных ветках и объединить их через Pull Request. Приобретён опыт многопоточного программирования, синхронизации, командной работы с Git и проведения экспериментов.

## 11. Список использованных источников

1. Oracle. Java SE API Documentation. https://docs.oracle.com/en/java/javase/
2. Oracle. The Java Tutorials: Concurrency. https://docs.oracle.com/javase/tutorial/essential/concurrency/
3. Oracle. The Java Tutorials: Collections Framework. https://docs.oracle.com/javase/tutorial/collections/
4. Apache Maven. Maven Getting Started Guide. https://maven.apache.org/guides/getting-started/
5. GitHub Docs. About pull requests. https://docs.github.com/en/pull-requests
6. Mermaid. Диаграммы в Markdown. https://mermaid.js.org/
7. Г. Шилдт. Java. Полное руководство. — М.: Вильямс.
8. К. С. Хорстманн. Java. Библиотека профессионала.
