package backend;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Extrae enlaces (a href), recursos (img src, link href, script src) de un HTML
// y los convierte en URLs absolutas.
public class AnalizadorHTML {

    private static final Pattern P_ENLACES = Pattern.compile(
            "<a\\s+[^>]*href\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_IMG = Pattern.compile(
            "<img\\s+[^>]*src\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_CSS = Pattern.compile(
            "<link\\s+[^>]*href\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_SCRIPT = Pattern.compile(
            "<script\\s+[^>]*src\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

    // Recursos incrustados (imágenes, CSS, JS) — se descargan en paralelo
    public static List<String> extraerRecursos(String html, String urlBase) {
        Set<String> resultado = new LinkedHashSet<>();
        agregar(resultado, html, P_IMG, urlBase);
        agregar(resultado, html, P_CSS, urlBase);
        agregar(resultado, html, P_SCRIPT, urlBase);
        return new ArrayList<>(resultado);
    }

    // Enlaces de hipertexto (a href) — para recorrido recursivo
    public static List<String> extraerEnlaces(String html, String urlBase) {
        Set<String> resultado = new LinkedHashSet<>();
        agregar(resultado, html, P_ENLACES, urlBase);
        return new ArrayList<>(resultado);
    }

    private static void agregar(Set<String> resultado, String html, Pattern p, String urlBase) {
        Matcher m = p.matcher(html);
        while (m.find()) {
            String ref = m.group(1);
            if (ref.isEmpty() || ref.startsWith("#")
                    || ref.startsWith("javascript:") || ref.startsWith("mailto:")
                    || ref.startsWith("data:") || ref.startsWith("tel:")) continue;
            String absoluta = resolver(urlBase, ref);
            if (absoluta != null) resultado.add(absoluta);
        }
    }

    // Resuelve una URL relativa contra la base. Soporta /ruta, ./ruta, ../ruta y absolutas.
    private static String resolver(String urlBase, String ref) {
        try {
            URI base = new URI(urlBase);
            URI resuelta = base.resolve(ref);
            String s = resuelta.toString();
            int hash = s.indexOf('#');
            return hash == -1 ? s : s.substring(0, hash);
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean mismoHost(String url1, String url2) {
        try {
            return new URI(url1).getHost().equalsIgnoreCase(new URI(url2).getHost());
        } catch (Exception e) {
            return false;
        }
    }
}
