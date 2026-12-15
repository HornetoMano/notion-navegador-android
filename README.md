# Notion — atalho para o navegador padrão

App Android mínimo (Java, só framework, **sem WebView** e sem dependências)
cujo ícone abre o [Notion](https://www.notion.so) no **navegador padrão do
Android** — ou seja, o navegador que você configurou em
*Configurações → Apps → Apps padrão → Navegador* (Chrome, Firefox etc.).

## Como funciona

1. Ao tocar no ícone, `MainActivity` descobre qual é o navegador padrão
   resolvendo um endereço genérico `https://example.com/` (a API pública
   não expõe diretamente o pacote do navegador padrão; usar um endereço
   genérico evita confundir outro app — ex.: o app oficial do Notion —
   com navegador). Se nenhum padrão estiver definido, o seletor do
   sistema é exibido normalmente.
2. Dispara `ACTION_VIEW` para `https://www.notion.so/` com
   `setPackage()` apontando para esse navegador. Isso garante que:
   - abre no navegador padrão, mesmo se o app do Notion estiver instalado;
   - usa o login/sessão que o navegador já tem (nada de login dentro do app).
3. A Activity se encerra em seguida (comportamento de atalho): o botão
   Voltar a partir do navegador volta à tela inicial, e não para este app.
4. Se nenhum navegador puder ser aberto, aparece uma tela simples com um
   botão para tentar de novo / escolher um app, em vez do app fechar sozinho.

Sem WebView: nenhuma dependência, nenhuma permissão `INTERNET` — quem
renderiza a página e usa a rede é o navegador.

Para abrir uma página específica, troque a constante
`NOTION_URL` em `app/src/main/java/br/felipe/notionbrowser/MainActivity.java`
(ex.: `https://www.notion.so/login`).

## Requisitos

- Android SDK 34 (`compileSdk`/`targetSdk` 34), JDK 17+, Gradle 8.9 (wrapper incluso)
- `minSdk` 21 (Android 5.0+); o ícone adaptativo é usado no Android 8+ e
  ícones PNG (`mipmap-mdpi` a `mipmap-xxxhdpi`) fazem o fallback nas
  versões anteriores

## Build

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease   # release sem assinatura; assine antes de publicar
```

Instalar num aparelho/emulador conectado:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> Ajuste `sdk.dir` em `local.properties` para o caminho do seu Android SDK
> (este repositório usa `/opt/android-sdk`).

## Estrutura

- `MainActivity.java` — lógica do atalho (intenção para o navegador padrão)
- `AndroidManifest.xml` — Activity do launcher + `<queries>` para enxergar navegadores no Android 11+
- `res/` — layout mínimo de fallback, tema do framework e ícone adaptativo ("N")
