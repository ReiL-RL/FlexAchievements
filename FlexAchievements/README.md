# FlexAchievements Clean

Отдельный чистый проект `FlexAchievements`, собранный полностью на исходниках без зависимости от `binary-classes`.

Что внутри:
- вся функциональность текущего плагина перенесена в `src/main/java`
- ресурсы и конфиги сохранены
- добавлена Maven-сборка
- добавлена интеграция с `SopLib` как compatibility-layer
- старый проект не затрагивается

Сборка:

```powershell
mvn package
```
