# 🏆 FlexAchievements

![Version](https://img.shields.io/badge/version-1.3.8-blue)
![Spigot](https://img.shields.io/badge/Spigot-1.16.5+-orange)
![Java](https://img.shields.io/badge/Java-8+-red)
![License](https://img.shields.io/badge/license-Proprietary-lightgrey)

**Гибкая система достижений для Minecraft серверов** — создавайте уникальные достижения с условиями, цепочками, ежедневными/еженедельными сбросами, групповыми целями и наградами. Полная интеграция с PlaceholderAPI, Vault, VoidRift и системой уровней.

---

## ✨ Возможности

- 🎯 **30+ типов событий** — убийства, крафт, перемещение, зелья, взрывы, порталы и др.
- 🔗 **Цепочки достижений** — `requires` для последовательного открытия
- 📅 **Ежедневные / Еженедельные** — автоматический сброс прогресса
- 🔄 **Повторяемые** — можно выполнять многократно
- 👥 **Групповые** — требуют выполнения несколькими игроками
- 🔒 **Секретные** — скрыты до выполнения
- 🎁 **Награды** — команды, XP уровня, эффекты
- 📊 **Система уровней** — XP за достижения, награды за уровни
- 🌐 **Мультиязычность** — папка `lang/` с файлами переводов
- 📋 **GUI меню** — категории, прогресс-бары, иконки
- 🏅 **Vanilla Advancements** — синхронизация с ванильной системой
- 🔌 **API для разработчиков** — интеграция из других плагинов
- 📈 **PlaceholderAPI** — плейсхолдеры для табов, скорбордов, чата

---

## 📦 Установка

1. Скачайте `FlexAchievements.jar`
2. Поместите в папку `plugins/` вашего сервера
3. Установите зависимость **SopLib**
4. Перезапустите сервер
5. Настройте `config.yml`, `achievements.yml`, `categories.yml`

---

## 📚 Зависимости

| Плагин | Тип | Описание |
|--------|-----|----------|
| **SopLib** | Обязательный | Библиотека совместимости |
| PlaceholderAPI | Опциональный | Плейсхолдеры `%flexach_...%` |
| Vault | Опциональный | Баланс игрока в условиях |
| SopLocales | Опциональный | Расширенная локализация |

---

## 🎮 Команды

| Команда | Описание | Права |
|---------|----------|-------|
| `/ach` | Открыть меню достижений | — |
| `/ach stats` | Статистика игрока | — |
| `/ach top` | Топ-10 игроков | — |
| `/ach gui` / `vanilla` / `both` | Выбор режима отображения | — |
| `/ach lang <код>` | Сменить язык | — |
| `/fa reload` | Перезагрузить конфигурацию | `flexachievements.admin` |
| `/fa reload datapack` | Перезагрузить + пересобрать датапак | `flexachievements.admin` |

**Алиасы:** `/ach`, `/achievements`, `/dost`, `/dostizheniya`, `/fa`, `/fach`, `/flexachievements`

---

## 🔑 Права

| Право | Описание |
|-------|----------|
| `flexachievements.admin` | Доступ к `/fa reload` и управлению |
| `flexachievements.use` | Доступ к `/ach` (по умолчанию: все) |

---

## ⚙️ Конфигурация

### Структура файлов

```
plugins/FlexAchievements/
├── config.yml          # Основные настройки, GUI, уровни
├── achievements.yml    # Определения достижений
├── categories.yml      # Категории и их отображение
└── lang/
    ├── ru.yml          # Русский язык
    └── en.yml          # Английский язык
```

### config.yml — основные секции

- `gui.*` — настройки меню (размер, заголовки, иконки)
- `leveling.*` — система уровней (XP за уровень, награды)
- `commands.*` — включение/отключение команд
- `messages.chat.*` — управление уведомлениями
- `movement.min-distance` — минимальная дистанция для MOVE событий
- `display-mode` — режим отображения (gui / vanilla / both)

---

## 🏅 Формат достижений

```yaml
achievements:
  first_kill:
    name: "&6Первая кровь"
    category: combat
    icon: DIAMOND_SWORD
    locked-icon: IRON_SWORD
    unlocked-icon: DIAMOND_SWORD
    secret: false
    event: ENTITY_KILL
    target: 1
    description:
      - "&7Убейте любого моба"
    conditions:
      victim.type: "!PLAYER"
    requires: null
    daily: false
    weekly: false
    repeatable: false
    group-target: 0
    rewards:
      commands:
        - "give %player% diamond 1"
      level_xp: 10
```

### Все поля достижения

| Поле | Тип | Описание |
|------|-----|----------|
| `name` | String | Название (поддерживает `&` цвета) |
| `category` | String | ID категории |
| `icon` | String | Material иконки по умолчанию |
| `locked-icon` | String | Иконка невыполненного |
| `unlocked-icon` | String | Иконка выполненного |
| `secret` | Boolean | Скрыто до выполнения |
| `event` | String | Тип события-триггера |
| `custom-event` | String | Имя кастомного события (для CUSTOM) |
| `target` | Integer | Целевое значение прогресса |
| `description` | List | Описание (lore) |
| `conditions` | Map | Условия для засчитывания |
| `requires` | String | ID достижения-предпосылки |
| `daily` | Boolean | Ежедневный сброс |
| `weekly` | Boolean | Еженедельный сброс |
| `repeatable` | Boolean | Повторяемое |
| `group-target` | Integer | Кол-во игроков для группового (0 = обычное) |
| `rewards.commands` | List | Команды-награды |
| `rewards.level_xp` | Integer | XP уровня за выполнение |

---

## 📡 Типы событий

### Основные

| Событие | Описание | Контекст |
|---------|----------|----------|
| `JOIN` | Вход на сервер | `player.*` |
| `ENTITY_KILL` | Убийство моба/игрока | `victim.*`, `weapon.*` |
| `BLOCK_BREAK` | Разрушение блока | `block.*`, `tool.*` |
| `BLOCK_PLACE` | Установка блока | `block.*`, `item.*` |
| `ITEM_CRAFT` | Крафт предмета | `item.*` |
| `EAT` | Употребление еды | `item.*` |
| `FISH` | Рыбалка | `fish.state` |
| `ENCHANT` | Зачарование | `item.*`, `enchant.level_cost` |
| `CHAT` | Сообщение в чат | `chat.message`, `chat.length` |
| `COMMAND` | Выполнение команды | `command` |
| `DAMAGE` | Получение урона | `damage.cause`, `damage.amount` |
| `PLAYER_DEATH` | Смерть игрока | `death.cause` |

### Перемещение

| Событие | Описание |
|---------|----------|
| `MOVE_DISTANCE` | Любое перемещение (в блоках) |
| `MOVE_DISTANCE_WALK` | Пешком |
| `MOVE_DISTANCE_SPRINT` | Бегом |
| `MOVE_DISTANCE_SWIM` | Вплавь |
| `MOVE_DISTANCE_ELYTRA` | На элитрах |
| `MOVE_DISTANCE_HORSE` | Верхом |
| `NETHER_SHORTCUT` | Сокращение через Незер |

### Зелья и взрывы

| Событие | Описание |
|---------|----------|
| `POTION_EFFECT_GAIN` | Получение эффекта зелья |
| `POTION_GIVE_EFFECT` | Наложение эффекта на другого |
| `POTION_DAMAGE_DEALT` | Урон зельем |
| `EXPLOSION_DAMAGE_DEALT` | Урон взрывом |
| `TNT_DAMAGE_DEALT` | Урон TNT |
| `FIREBALL_DAMAGE_DEALT` | Урон огненным шаром |

### Специальные

| Событие | Описание |
|---------|----------|
| `ZOMBIE_VILLAGER_CURE` | Излечение зомби-жителя |
| `CUSTOM` | Кастомное событие (через API) |

### VoidRift интеграция

| Событие | Описание |
|---------|----------|
| `VOIDRIFT_EVENT_JOIN` | Вход в событие VoidRift |
| `VOIDRIFT_EVENT_COMPLETE` | Завершение события |
| `VOIDRIFT_BOSS_KILL` | Убийство босса |
| `VOIDRIFT_WAVE_CLEAR` | Прохождение волны |

---

## 🔍 Система условий

Условия проверяют контекст события перед засчитыванием прогресса.

### Операторы

| Оператор | Пример | Описание |
|----------|--------|----------|
| Точное совпадение | `victim.type: ZOMBIE` | Равно значению |
| `>=` | `damage.amount: ">=10"` | Больше или равно |
| `<=` | `player.health: "<=5"` | Меньше или равно |
| `>` | `chat.length: ">50"` | Строго больше |
| `<` | `player.food: "<5"` | Строго меньше |
| `==` | `player.world: "==world"` | Точное равенство |
| `!=` | `victim.type: "!=PLAYER"` | Не равно |
| `between:` | `time.hour: "between:18:23"` | В диапазоне |
| `contains:` | `command: "contains:/home"` | Содержит подстроку |
| `regex:` | `chat.message: "regex:(?i)hello.*"` | Регулярное выражение |

### Логические группы

```yaml
conditions:
  # OR-группа: любое из условий
  "OR:victim.type": "ZOMBIE,SKELETON,CREEPER"
  
  # AND (по умолчанию все условия — AND)
  victim.type: ZOMBIE
  player.world: world
```

### Доступные ключи контекста

| Ключ | Описание |
|------|----------|
| `player.name` | Имя игрока |
| `player.uuid` | UUID игрока |
| `player.world` | Мир игрока |
| `player.gamemode` | Режим игры |
| `player.health` | Здоровье |
| `player.food` | Голод |
| `player.exp_level` | Уровень опыта |
| `player.balance` | Баланс (Vault) |
| `location.x/y/z` | Координаты |
| `location.biome` | Биом |
| `victim.type` | Тип убитого моба |
| `victim.name` | Имя моба |
| `block.type` | Тип блока |
| `item.type` | Тип предмета |
| `item.name` | Название предмета |
| `weapon.type` | Тип оружия |
| `time.hour` | Текущий час (0-23) |
| `time.day_of_week` | День недели |

---

## 📊 PlaceholderAPI

Префикс: `%flexach_..%`

| Плейсхолдер | Описание |
|-------------|----------|
| `%flexach_total%` | Общее количество достижений |
| `%flexach_unlocked%` | Выполнено игроком |
| `%flexach_percent%` | Процент выполнения |
| `%flexach_level%` | Уровень игрока |
| `%flexach_level_xp%` | Текущий XP уровня |
| `%flexach_progress_<id>%` | Прогресс конкретного достижения |

---

## 🔌 API для разработчиков

```java
// Получение API
AchievementAPI api = FlexAchievementsPlugin.getApi();

// Добавить прогресс
api.addProgress(player, "achievement_id", 1);

// Получить прогресс
int progress = api.getProgress(player, "achievement_id");

// Проверить выполнение
boolean done = api.isUnlocked(player, "achievement_id");

// Сбросить прогресс
api.resetProgress(player, "achievement_id");

// Кастомное событие
Map<String, Object> context = new HashMap<>();
context.put("custom_key", "value");
api.fireCustomEvent(player, "my_event", context);

// VoidRift событие
Map<String, Object> ctx = new HashMap<>();
ctx.put("boss.name", "Void Reaver");
api.fireVoidRiftEvent(player, "VOIDRIFT_BOSS_KILL", ctx);

// Статистика
int unlocked = api.getUnlockedCount(player);
int total = api.getTotalCount();
```

---

## 🔗 Интеграции

### VoidRift
Автоматическое отслеживание событий VoidRift — вход, завершение, убийство боссов, прохождение волн. Используйте события `VOIDRIFT_*` в `achievements.yml`.

### Vault
Баланс игрока доступен в условиях как `player.balance`. Позволяет создавать достижения вида «Накопите 1000 монет».

### SopLocales
Расширенная система локализации. При наличии SopLocales язык игрока определяется автоматически.

### PlaceholderAPI
Регистрирует expansion `flexach` с плейсхолдерами для использования в любых плагинах, поддерживающих PAPI.

---

## 🛠 Сборка из исходников

```bash
mvn clean package
```

Результат: `target/FlexAchievements.jar`

---

## 📄 Лицензия

**Proprietary** © Reil. Все права защищены.

Запрещено копирование, распространение и модификация без письменного разрешения автора.
