# Eternal Dream (Fabric 1.20.1)

Golpe 1: Esfera Fundida (cutscene de ~10 s com música). Tecla padrão: R.

Alma: cada golpe enche a barra; cheia + outro golpe = colapso. Botão direito com Totem da Imortalidade recarrega.

## Compilar
Precisa de JDK 17. Na pasta do projeto:
    ./gradlew build        (Windows: gradlew.bat build)
O mod sai em build/libs/eternaldream-0.1.0.jar
Instale na pasta mods junto com Fabric Loader 0.15+ e Fabric API 0.92.2+1.20.1.

## Ajustes
src/main/java/com/eternaldream/EDConfig.java (cooldown, raio da cratera, dano, destruir blocos)
Duração de cada fase: SkillTimeline.java
Texturas: src/main/resources/assets/eternaldream/textures/effect/ (troque pelos seus PNGs, mesmos nomes)

## Epic Fight
Opcional. Qualquer skill pode chamar SkillManager.tryCast(ServerPlayerEntity).
