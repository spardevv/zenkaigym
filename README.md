# Zenkaigym 禅

App Android de treino e dieta com visual de mangá. Você informa seus dados, e o app sugere metas, treino e dieta; **a decisão é sempre sua**: ajuste, troque itens, aceite ou descarte. Funciona **offline**, sem login e sem anúncios, e os dados ficam **só no aparelho**. A internet só é usada quando você toca em "Verificar", em Ajustes, para procurar uma versão nova.

<p align="center">
  <img src="docs/img/dojo.webp" width="230" alt="Dojo: água do dia, treino de hoje e próxima refeição">
  <img src="docs/img/modo.webp" width="230" alt="Modo treino: séries, carga, repetições e descanso">
  <img src="docs/img/conclusao.webp" width="230" alt="Treino concluído, com séries, volume e XP ganho">
</p>

## Instalar

O app ainda não está na Play Store. Em um celular com Android 7.0 ou mais novo:

1. Abra a [última versão](https://github.com/spardevv/zenkaigym/releases/latest) e baixe o arquivo `.apk`.
2. Abra o arquivo e, se o Android pedir, permita instalar apps dessa origem.
3. Informe seus dados, escolha o estilo e revise as sugestões de treino e dieta.

Para atualizar, instale a versão nova por cima: os dados continuam no app. Vale exportar um backup antes, em Ajustes → Backup.

## Funcionalidades

### Dojo (tela inicial)

- **O dia em uma tela:** a água, o treino de hoje, a próxima refeição e a sua semana. Um toque em **Feito ✓** marca a refeição.
- **Treino livre:** no dia de descanso, "Treinar mesmo assim" abre uma sessão da ficha como extra, sem mexer no resto da semana.
- **Marcar ontem:** esqueceu de registrar? O menu "…" do treino e da refeição marca o que foi feito no dia anterior.
- **Comi outra coisa:** anote um alimento da lista ou um prato livre (nome e kcal estimadas); as refeições que faltam no dia se reajustam para fechar a meta, sem mudar o cardápio.
- **Água:** meta diária pelo seu peso, com um toque para somar 250 ml.
- **Widget:** treino, próxima refeição e água na tela inicial do celular.

### Treino

- **Ficha sugerida** conforme os dias e horários disponíveis, o objetivo, o nível e o equipamento: corpo inteiro, superiores/inferiores ou push/pull/pernas. Séries, repetições, ordem e exercícios podem ser mudados.
- **Modo treino:** um exercício por vez, na ordem que você quiser, com aquecimento, esforço (RIR), cardio e troca de exercício só para aquele dia. O descanso continua na notificação, mesmo com a tela apagada.
- **Dica de carga:** o app diz quando subir a carga, buscar mais repetições ou aliviar (deload). Um toque na dica preenche as séries que faltam; registrar continua sendo com você.

### Dieta e receitas

- **Meta diária** calculada (Mifflin-St Jeor) e de 3 a 6 refeições com horário.
- **Cardápio da semana** sugerido, com receitas ou montado à mão, com alimentos adequados a cada refeição e dia do lixo opcional.
- **Receitas:** 18 receitas fit prontas e as suas, com ingredientes, modo de preparo e como guardar e esquentar. As calorias e os macros são calculados pelos ingredientes.
- **Trocas:** toque em um alimento para ajustar a quantidade, trocar por uma alternativa com a porção equivalente, cadastrar o seu ou remover.
- **Lista de compras:** soma o cardápio da semana, da quinzena ou do mês, transforma as receitas em ingredientes e permite compartilhar ou copiar o texto.

### Evolução

- **Gráficos** de treino, dieta e peso, com recordes e o histórico de cada exercício. Nos exercícios que nunca tiveram carga, o recorde é de repetições ou de segundos.
- **Medidas corporais:** cintura, quadril, peito, braço, coxa e panturrilha, com a mudança desde o início.
- **Nível e títulos:** treinos, séries, refeições, recordes e pesos registrados rendem XP, e cada grupo muscular tem o próprio título.
- **Desafios, sequências e 17 conquistas**, com escudos que protegem a sequência em um deslize e uma imagem com o resumo da semana para compartilhar.

### Ajustes

- **Três estilos:** Shōnen (mangá de ação), Kawaii (tons pastel e cantos redondos) e Isekai (interface de jogo com neon), no tema claro, escuro ou do sistema.
- **Três idiomas:** português, inglês e japonês.
- **Lembretes opcionais** de refeição, treino e água.
- **Backup:** exporta tudo em um `.zip`, inclusive os ajustes, com planilhas CSV dentro, e importa o mesmo arquivo para restaurar ou trocar de celular. O Dojo lembra de guardar um backup a cada 30 dias.

Ao mudar o perfil, os dias de treino, a meta ou o número de refeições, o app monta novas sugestões para você revisar. Registrar o peso só recalcula a meta: a ficha e a dieta ativas não mudam.

As sugestões são gerais e não substituem a orientação de profissionais de saúde. Veja também a [política de privacidade](PRIVACY.md).

## Tecnologias

Kotlin · Jetpack Compose (Material 3) · Room · Navigation Compose · Coroutines/Flow. `minSdk 24`, `targetSdk 35`.

## Estrutura

```
app/src/main/java/com/zenkaigym/
├── data/      Room (entidades, DAOs, migrações), catálogos, backup, repositório e preferências
├── domain/    Regras puras e testáveis: planejadores, nutrição, progressão de carga, XP e traduções
├── notify/    Lembretes e descanso na notificação
├── ui/        Telas, componentes e tema em Compose, ViewModel e navegação
├── util/      Datas
└── widget/    Widget do Dojo
```

Os textos são escritos em português com `tr("…")` e traduzidos em `domain/Translations.kt`; um teste unitário falha se faltar alguma tradução. Os esquemas do banco ficam em `app/schemas/`. A página do projeto é o arquivo `docs/index.html`.

## Como rodar

Pré-requisitos: Android Studio recente e JDK 17+.

```bash
# testes unitários (JVM, sem emulador): regras de domínio, validadores, traduções, datas
./gradlew testDebugUnitTest

# testes instrumentados e de interface (Compose + Room): exigem emulador ou aparelho conectado
./gradlew connectedDebugAndroidTest

# toda a suíte de uma vez
./gradlew testAll

# gerar o APK de debug (app/build/outputs/apk/debug/app-debug.apk)
./gradlew assembleDebug
```

No Windows, use `gradlew.bat`. Também dá para abrir o projeto no Android Studio e executar no emulador ou em um aparelho.

## APK pelo GitHub Actions

O workflow [`.github/workflows/apk.yml`](.github/workflows/apk.yml) roda os testes unitários e gera o APK de release assinado:

- **Tag `vX.Y.Z`** (ex.: `git tag -a v1.9.0 -m "v1.9.0: resumo" && git push origin v1.9.0`): cria uma Release com o APK, o AAB e o `mapping.txt`. A versão do app sai da tag.
- **Manual** (aba Actions → APK → Run workflow): os arquivos ficam como artifact da execução (baixado em `.zip`).

Configuração única, em Settings → Secrets and variables → Actions:

| Secret | Valor |
| --- | --- |
| `KEYSTORE_BASE64` | o arquivo `.jks` em base64 |
| `KEYSTORE_PASSWORD` | `storePassword` do `keystore.properties` |
| `KEY_ALIAS` | `keyAlias` do `keystore.properties` |
| `KEY_PASSWORD` | `keyPassword` do `keystore.properties` |

Para copiar o keystore em base64 no Windows (PowerShell):

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("keystore\zenkaigym-release.jks")) | Set-Clipboard
```

Use sempre o mesmo keystore: o Android só instala uma atualização por cima se ela tiver a mesma assinatura.

## Licença

[MIT](LICENSE) © 2026 Gabriel Ramos
