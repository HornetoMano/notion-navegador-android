# Notion — app em tela cheia

App Android mínimo (Java, só framework, sem dependências) que abre o
[Notion](https://app.notion.com) **dentro do próprio app, em tela cheia** —
sem abrir aba no navegador.

## Como funciona

1. Ao tocar no ícone, `MainActivity` carrega `https://app.notion.com/`
   num WebView do sistema em modo imersivo (barras de status/navegação
   ocultas; reaparecem ao deslizar da borda da tela).
2. JavaScript, DOM storage e cookies estão ativos: o login fica salvo
   **nos dados do WebView deste app** (separado do navegador). Na primeira
   abertura, faça login dentro do app.
3. Links `http(s)` e `window.open()` ficam no mesmo WebView (nada de aba
   nova); esquemas como `mailto:`/`tel:` vão para o app correspondente.
4. Botão **Voltar** navega no histórico do WebView e sai do app na raiz.
   Uploads de arquivos, downloads (pasta Downloads) e barra de progresso
   de carregamento estão incluídos; falha de rede mostra uma tela com
   **Tentar novamente** em vez de uma página de erro crua.
5. O user-agent padrão do WebView é normalizado (`normalizeUserAgent`):
   remove o marcador `; wv)` e eleva o major do Chrome para 140 quando
   ele é ≤ 129 — o script inline do `app.notion.com` redireciona
   Chrome ≤ 129 para `/unsupported-browser.html` (“Your browser is not
   compatible”), o que acontecia com provedores de WebView antigos
   (ex.: Chrome 123 no `/e/OS`).

Para abrir outra URL inicial, troque a constante `NOTION_URL` em
`app/src/main/java/br/felipe/notionbrowser/MainActivity.java`.

> Observações: é preciso um provedor de WebView/Chromium no aparelho
> (Android System WebView, Trichrome ou Chromium — presente na maioria
> das ROMs, incluindo `/e/OS`). Login com conta Google pode ser bloqueado
> pelo Google dentro de WebViews; nesse caso use o login por e-mail/
> link mágico do próprio Notion.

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

- `MainActivity.java` — WebView em tela cheia (`app.notion.com`), imersivo, uploads/downloads, tratamento de erro
- `AndroidManifest.xml` — Activity do launcher em tela cheia (`configChanges` + `adjustResize`), permissões `INTERNET`/`ACCESS_NETWORK_STATE`
- `res/` — layout (WebView + progresso + erro), tema do framework e ícone adaptativo ("N")
