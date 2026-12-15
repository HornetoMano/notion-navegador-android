package br.felipe.notionbrowser;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Atalho para o Notion na web.
 *
 * <p>Ao abrir, envia um {@code ACTION_VIEW} para o endereco do Notion
 * usando o navegador padrao do Android (descoberto resolvendo um endereco
 * generico https, ver {@link #findDefaultBrowserPackage()}). Nao ha
 * WebView neste app: quem renderiza a pagina e o navegador padrao do
 * aparelho (Chrome, Firefox etc.).
 *
 * <p>Ao finalizar, esta Activity se encerra, entao o botao Voltar a partir
 * do navegador nao volta para esta tela (comportamento de atalho).
 */
public class MainActivity extends Activity {

    // Para abrir direto uma pagina especifica, basta trocar esta constante,
    // por exemplo "https://www.notion.so/login".
    static final String NOTION_URL = "https://www.notion.so/";

    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        statusText = findViewById(R.id.statusText);
        Button openButton = findViewById(R.id.openButton);
        // So e usado se a abertura automatica falhar (ex.: sem navegador).
        openButton.setOnClickListener(v -> openNotionInDefaultBrowser());

        // Ao tocar no icone, abre o Notion no navegador padrao na hora.
        openNotionInDefaultBrowser();
    }

    private void openNotionInDefaultBrowser() {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(NOTION_URL));
        intent.addCategory(Intent.CATEGORY_BROWSABLE);

        // Forca o navegador padrao. Sem isso, um app do Notion instalado
        // poderia interceptar o link https em vez do navegador.
        String browserPackage = findDefaultBrowserPackage();
        if (browserPackage != null) {
            intent.setPackage(browserPackage);
        }

        try {
            startActivity(intent);
            finish();
        } catch (ActivityNotFoundException e) {
            openWithChooserFallback();
        }
    }

    /** Se o navegador padrao nao puder ser aberto, deixa o usuario escolher um app. */
    private void openWithChooserFallback() {
        Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(NOTION_URL));
        view.addCategory(Intent.CATEGORY_BROWSABLE);
        try {
            startActivity(Intent.createChooser(view, getString(R.string.open_with)));
            finish();
        } catch (ActivityNotFoundException e) {
            statusText.setText(R.string.no_browser_found);
            Toast.makeText(this, R.string.no_browser_found, Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Descobre o pacote do navegador padrao do aparelho.
     *
     * @return nome do pacote do navegador padrao, ou {@code null} se nao for
     *         possivel determinar (nesse caso o sistema usa o padrao/chooser).
     */
    private String findDefaultBrowserPackage() {
        // A API publica do RoleManager (Android 10+) diz SE ha navegador
        // padrao, mas nao expoe qual pacote ele e. A forma publica e
        // universal de descobrir o navegador padrao e resolver a intencao
        // de um endereco generico https: o sistema responde com o app que
        // o usuario definiu como padrao para links.
        // Usar um endereco generico (e nao o do Notion) evita que outro app
        // que declara links do Notion (ex.: o app oficial) seja confundido
        // com navegador.
        Intent probe = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/"));
        probe.addCategory(Intent.CATEGORY_BROWSABLE);
        ResolveInfo resolved =
                getPackageManager().resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY);
        if (resolved != null && resolved.activityInfo != null) {
            String pkg = resolved.activityInfo.packageName;
            String cls = resolved.activityInfo.name;
            // Se nao houver padrao definido, o sistema devolve a tela de
            // escolha (ResolverActivity, pacote "android"). Nesse caso nao
            // forcamos pacote nenhum: o ACTION_VIEW do Notion mostrara o
            // seletor normalmente.
            if ("android".equals(pkg)
                    || (cls != null && (cls.endsWith("ResolverActivity")
                            || cls.endsWith("ChooserActivity")))) {
                return null;
            }
            return pkg;
        }
        return null;
    }
}
