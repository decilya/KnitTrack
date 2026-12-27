# KnitTrack — правила R8 для release-сборки (isMinifyEnabled в app/build.gradle.kts).
# Room, Hilt, coroutines и Compose приносят свои правила сами.

# Gson читает поля DTO рефлексией: переименованное поле сделало бы старые бэкапы нечитаемыми.
-keepattributes Signature, *Annotation*, InnerClasses, EnclosingMethod
-keep class com.knittrack.app.data.dto.** { *; }
