# MiniProgress

Один плагин с тремя системами: боевой пропуск, ежедневные квесты, кланы.
Для Paper / Purpur 1.21+, Java 21.

## Команды
- `/bp` — боевой пропуск (ЛКМ — бесплатная награда, ПКМ — премиум)
- `/quests` — ежедневные квесты
- `/clan help` — кланы: create, invite, accept, leave, kick, disband, info, list, chat
- `/bpadmin addxp|setxp <игрок> <число>`, `/bpadmin reset <игрок>`, `/bpadmin reload`

## Права
- `miniprogress.premium` — премиум-ветка пропуска (выдавайте донатом, например `/lp user Ник permission set miniprogress.premium true`)
- `miniprogress.admin` — админ-команды (по умолчанию операторы)

## Плейсхолдеры (нужен PlaceholderAPI)
`%miniprogress_level%`, `%miniprogress_xp%`, `%miniprogress_premium%`, `%miniprogress_clan%`

## Как собрать .jar без установки программ (через GitHub)
1. Зарегистрируйтесь на github.com и создайте новый репозиторий (New repository, название любое).
2. Загрузите в него все файлы из этого архива: Add file → Upload files, перетащите содержимое папки (pom.xml, src и README.md).
3. Создайте файл с workflow: Add file → Create new file, в поле имени введите `.github/workflows/build.yml`
   и вставьте туда содержимое файла build.yml из архива. Нажмите Commit.
4. Откройте вкладку Actions: сборка запустится сама (если нет — выберите Build → Run workflow).
5. Через 1–2 минуты откройте завершённый запуск и внизу в разделе Artifacts скачайте MiniProgress.
   Внутри будет MiniProgress.jar — положите его в папку plugins сервера и перезапустите сервер.

## Как собрать на своём компьютере
Установите JDK 21 и Maven, в папке проекта выполните `mvn package`. Готовый файл: `target/MiniProgress.jar`.

## Настройка
Всё в `plugins/MiniProgress/config.yml`: уровни и награды, квесты, максимум участников клана.
Команды наград выполняются от имени консоли, `%player%` заменяется на ник.
После правки: `/bpadmin reload`.

## Ограничения версии 1.0
- Блоки, поставленные игроком, тоже засчитываются в квесты на добычу (антифарма нет).
- Данные хранятся в `data.yml` (для небольшого сервера этого достаточно).
